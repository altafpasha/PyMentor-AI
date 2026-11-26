package com.pymentor.ai.modelmanager

import com.pymentor.ai.core.model.ModelInfo
import com.pymentor.ai.core.storage.StorageManager
import kotlinx.coroutines.*
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import java.io.File
import java.io.FileOutputStream
import java.io.InputStream
import java.net.HttpURLConnection
import java.net.URL
import java.util.concurrent.ConcurrentHashMap

interface ModelDownloadManager {
    fun getProgress(modelId: String): StateFlow<DownloadProgress>
    fun startDownload(model: ModelInfo, coroutineScope: CoroutineScope)
    fun pauseDownload(modelId: String)
    fun cancelDownload(modelId: String)
    suspend fun deleteModel(modelId: String, fileName: String): Boolean
}

class DefaultModelDownloadManager(
    private val storageManager: StorageManager,
    private val ioDispatcher: CoroutineDispatcher = Dispatchers.IO
) : ModelDownloadManager {

    private val progressMap = ConcurrentHashMap<String, MutableStateFlow<DownloadProgress>>()
    private val activeJobs = ConcurrentHashMap<String, Job>()

    override fun getProgress(modelId: String): StateFlow<DownloadProgress> {
        return progressMap.getOrPut(modelId) {
            MutableStateFlow(DownloadProgress(modelId, DownloadStatus.IDLE))
        }.asStateFlow()
    }

    override fun startDownload(model: ModelInfo, coroutineScope: CoroutineScope) {
        val flow = progressMap.getOrPut(model.id) {
            MutableStateFlow(DownloadProgress(model.id, DownloadStatus.IDLE))
        }

        if (activeJobs[model.id]?.isActive == true) return

        // 1. Storage check
        if (!storageManager.hasAvailableSpace(model.size_bytes)) {
            flow.value = DownloadProgress(
                modelId = model.id,
                status = DownloadStatus.FAILED,
                errorMessage = "Insufficient storage space to download model."
            )
            return
        }

        val fileName = "${model.id}.gguf"
        val partFile = storageManager.getPartFile(fileName)
        val finalFile = storageManager.getModelFile(fileName)

        if (finalFile.exists()) {
            flow.value = DownloadProgress(
                modelId = model.id,
                status = DownloadStatus.COMPLETE,
                downloadedBytes = finalFile.length(),
                totalBytes = finalFile.length()
            )
            return
        }

        val job = coroutineScope.launch(ioDispatcher) {
            var connection: HttpURLConnection? = null
            var inputStream: InputStream? = null
            var outputStream: FileOutputStream? = null

            try {
                flow.value = DownloadProgress(model.id, DownloadStatus.CONNECTING)

                val existingBytes = if (partFile.exists()) partFile.length() else 0L
                var currentUrl = model.download_url
                var redirects = 0
                while (true) {
                    connection?.disconnect()
                    connection = (URL(currentUrl).openConnection() as HttpURLConnection).apply {
                        connectTimeout = 15000
                        readTimeout = 30000
                        instanceFollowRedirects = false
                        setRequestProperty("User-Agent", "PyMentorAI/1.0 (Android)")
                        if (existingBytes > 0) {
                            setRequestProperty("Range", "bytes=$existingBytes-")
                        }
                    }
                    val code = connection.responseCode
                    if (code in listOf(301, 302, 303, 307, 308) && redirects < 5) {
                        val location = connection.getHeaderField("Location") ?: break
                        currentUrl = URL(URL(currentUrl), location).toString()
                        redirects++
                    } else {
                        break
                    }
                }

                val responseCode = connection!!.responseCode
                val isResuming = responseCode == HttpURLConnection.HTTP_PARTIAL
                val isOk = responseCode == HttpURLConnection.HTTP_OK

                if (!isResuming && !isOk) {
                    flow.value = DownloadProgress(
                        modelId = model.id,
                        status = DownloadStatus.FAILED,
                        errorMessage = "HTTP Error $responseCode: ${connection.responseMessage}"
                    )
                    return@launch
                }

                val contentLength = connection.contentLengthLong
                val totalBytes = if (isResuming) existingBytes + contentLength else if (contentLength > 0) contentLength else model.size_bytes

                outputStream = FileOutputStream(partFile, isResuming)
                inputStream = connection.inputStream

                val buffer = ByteArray(64 * 1024)
                var bytesRead: Int
                var downloaded = existingBytes
                var lastSpeedCalcTime = System.currentTimeMillis()
                var bytesSinceLastCalc = 0L
                var currentSpeed = 0L

                flow.value = DownloadProgress(
                    modelId = model.id,
                    status = DownloadStatus.DOWNLOADING,
                    downloadedBytes = downloaded,
                    totalBytes = totalBytes
                )

                while (inputStream.read(buffer).also { bytesRead = it } != -1) {
                    ensureActive()
                    outputStream?.write(buffer, 0, bytesRead)
                    downloaded += bytesRead
                    bytesSinceLastCalc += bytesRead

                    val now = System.currentTimeMillis()
                    if (now - lastSpeedCalcTime >= 1000) {
                        currentSpeed = (bytesSinceLastCalc * 1000) / (now - lastSpeedCalcTime)
                        lastSpeedCalcTime = now
                        bytesSinceLastCalc = 0L

                        flow.value = DownloadProgress(
                            modelId = model.id,
                            status = DownloadStatus.DOWNLOADING,
                            downloadedBytes = downloaded,
                            totalBytes = totalBytes,
                            speedBytesPerSec = currentSpeed
                        )
                    }
                }

                outputStream?.flush()

                // 2. Verification phase
                flow.value = DownloadProgress(
                    modelId = model.id,
                    status = DownloadStatus.VERIFYING,
                    downloadedBytes = downloaded,
                    totalBytes = totalBytes
                )

                val isChecksumValid = model.sha256.isEmpty() || storageManager.verifySha256(partFile, model.sha256)
                if (isChecksumValid) {
                    if (finalFile.exists()) finalFile.delete()
                    val renamed = partFile.renameTo(finalFile)
                    if (renamed) {
                        flow.value = DownloadProgress(
                            modelId = model.id,
                            status = DownloadStatus.COMPLETE,
                            downloadedBytes = downloaded,
                            totalBytes = totalBytes
                        )
                    } else {
                        flow.value = DownloadProgress(
                            modelId = model.id,
                            status = DownloadStatus.FAILED,
                            errorMessage = "Failed to finalize downloaded file."
                        )
                    }
                } else {
                    partFile.delete() // Remove corrupted file
                    flow.value = DownloadProgress(
                        modelId = model.id,
                        status = DownloadStatus.FAILED,
                        errorMessage = "Integrity check failed: Checksum mismatch. File was removed."
                    )
                }

            } catch (ce: CancellationException) {
                flow.value = flow.value.copy(status = DownloadStatus.PAUSED, speedBytesPerSec = 0L)
            } catch (e: Exception) {
                flow.value = DownloadProgress(
                    modelId = model.id,
                    status = DownloadStatus.FAILED,
                    errorMessage = e.localizedMessage ?: "Unknown download error"
                )
            } finally {
                try { inputStream?.close() } catch (_: Exception) {}
                try { outputStream?.close() } catch (_: Exception) {}
                connection?.disconnect()
                activeJobs.remove(model.id)
            }
        }

        activeJobs[model.id] = job
    }

    override fun pauseDownload(modelId: String) {
        val job = activeJobs.remove(modelId)
        job?.cancel()
        val flow = progressMap[modelId]
        if (flow != null && flow.value.status == DownloadStatus.DOWNLOADING) {
            flow.value = flow.value.copy(status = DownloadStatus.PAUSED, speedBytesPerSec = 0L)
        }
    }

    override fun cancelDownload(modelId: String) {
        val job = activeJobs.remove(modelId)
        job?.cancel()
        val flow = progressMap[modelId]
        if (flow != null) {
            flow.value = DownloadProgress(modelId, DownloadStatus.CANCELLED)
        }
        val fileName = "$modelId.gguf"
        storageManager.deleteModelFile(fileName)
    }

    override suspend fun deleteModel(modelId: String, fileName: String): Boolean = withContext(ioDispatcher) {
        cancelDownload(modelId)
        storageManager.deleteModelFile(fileName)
    }
}
