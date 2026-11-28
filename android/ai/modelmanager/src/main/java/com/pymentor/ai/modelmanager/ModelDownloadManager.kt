package com.pymentor.ai.modelmanager

import com.pymentor.ai.core.model.ModelInfo
import com.pymentor.ai.core.storage.StorageManager
import kotlinx.coroutines.*
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import java.io.File
import java.io.FileInputStream
import java.io.FileOutputStream
import java.io.IOException
import java.io.InputStream
import java.net.HttpURLConnection
import java.net.SocketTimeoutException
import java.net.URL
import java.net.UnknownHostException
import java.util.concurrent.ConcurrentHashMap

interface ModelDownloadManager {
    fun getProgress(modelId: String): StateFlow<DownloadProgress>
    fun startDownload(model: ModelInfo, coroutineScope: CoroutineScope)
    fun pauseDownload(modelId: String)
    fun cancelDownload(modelId: String)
    suspend fun deleteModel(modelId: String, fileName: String): Boolean
    suspend fun checkModelHealth(model: ModelInfo): ModelHealthCheckResult
}

class DefaultModelDownloadManager(
    private val storageManager: StorageManager,
    private val ioDispatcher: CoroutineDispatcher = Dispatchers.IO,
    private val urlConnectionFactory: (String) -> HttpURLConnection = { url ->
        URL(url).openConnection() as HttpURLConnection
    }
) : ModelDownloadManager {

    private val progressMap = ConcurrentHashMap<String, MutableStateFlow<DownloadProgress>>()
    private val activeJobs = ConcurrentHashMap<String, Job>()
    private val healthCache = ConcurrentHashMap<String, ModelHealthCheckResult>()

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

        if (model.download_url.isBlank() || !model.download_url.startsWith("https://")) {
            flow.value = DownloadProgress(
                modelId = model.id,
                status = DownloadStatus.FAILED,
                errorMessage = "Invalid or unverified model download URL.",
                errorKind = DownloadErrorKind.UNSUPPORTED_FORMAT,
                isPermanentFailure = true
            )
            return
        }

        if (!storageManager.hasAvailableSpace(model.size_bytes)) {
            flow.value = DownloadProgress(
                modelId = model.id,
                status = DownloadStatus.FAILED,
                errorMessage = "Insufficient storage space to download model.",
                errorKind = DownloadErrorKind.INSUFFICIENT_STORAGE,
                isPermanentFailure = true
            )
            return
        }

        val fileName = "${model.id}.gguf"
        val partFile = storageManager.getPartFile(fileName)
        val finalFile = storageManager.getModelFile(fileName)

        if (finalFile.exists() && isValidGgufHeader(finalFile)) {
            flow.value = DownloadProgress(
                modelId = model.id,
                status = DownloadStatus.COMPLETE,
                downloadedBytes = finalFile.length(),
                totalBytes = finalFile.length()
            )
            return
        }

        val job = coroutineScope.launch(ioDispatcher) {
            val maxRetries = 2
            var attempt = 0

            while (attempt <= maxRetries) {
                var connection: HttpURLConnection? = null
                var inputStream: InputStream? = null
                var outputStream: FileOutputStream? = null

                try {
                    flow.value = DownloadProgress(model.id, DownloadStatus.CONNECTING)

                    var existingBytes = if (partFile.exists()) partFile.length() else 0L
                    var currentUrl = model.download_url
                    var redirects = 0
                    var responseCode = 0

                    while (true) {
                        connection?.disconnect()
                        connection = urlConnectionFactory(currentUrl).apply {
                            connectTimeout = 15_000
                            readTimeout = 30_000
                            instanceFollowRedirects = false
                            setRequestProperty("User-Agent", "PyMentorAI/1.0 (Android)")
                            if (existingBytes > 0L) {
                                setRequestProperty("Range", "bytes=$existingBytes-")
                            }
                        }
                        responseCode = connection.responseCode
                        if (responseCode in listOf(301, 302, 303, 307, 308) && redirects < 6) {
                            val location = connection.getHeaderField("Location") ?: break
                            currentUrl = URL(URL(currentUrl), location).toString()
                            redirects++
                        } else if (responseCode == 416 && existingBytes > 0L) {
                            partFile.delete()
                            existingBytes = 0L
                            redirects++
                        } else {
                            break
                        }
                    }

                    val isResuming = responseCode == HttpURLConnection.HTTP_PARTIAL
                    val isOk = responseCode == HttpURLConnection.HTTP_OK

                    if (!isResuming && !isOk) {
                        val (kind, message) = classifyHttpError(responseCode, connection?.responseMessage)
                        if (!kind.isPermanent && attempt < maxRetries) {
                            attempt++
                            delay(1000L * attempt)
                            continue
                        }
                        flow.value = DownloadProgress(
                            modelId = model.id,
                            status = DownloadStatus.FAILED,
                            errorMessage = message,
                            errorKind = kind,
                            isPermanentFailure = kind.isPermanent
                        )
                        return@launch
                    }

                    val contentLength = connection!!.contentLengthLong
                    val totalBytes = when {
                        isResuming && contentLength > 0L -> existingBytes + contentLength
                        contentLength > 0L -> contentLength
                        else -> model.size_bytes
                    }

                    outputStream = FileOutputStream(partFile, isResuming)
                    inputStream = connection.inputStream

                    val buffer = ByteArray(64 * 1024)
                    var bytesRead: Int
                    var downloaded = if (isResuming) existingBytes else 0L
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
                        outputStream.write(buffer, 0, bytesRead)
                        downloaded += bytesRead
                        bytesSinceLastCalc += bytesRead

                        val now = System.currentTimeMillis()
                        if (now - lastSpeedCalcTime >= 1000L) {
                            currentSpeed = (bytesSinceLastCalc * 1000L) / (now - lastSpeedCalcTime).coerceAtLeast(1L)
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
                    outputStream.flush()
                    outputStream.close()
                    outputStream = null

                    // Verification phase
                    flow.value = DownloadProgress(
                        modelId = model.id,
                        status = DownloadStatus.VERIFYING,
                        downloadedBytes = downloaded,
                        totalBytes = totalBytes
                    )

                    if (totalBytes > 0L && downloaded != totalBytes) {
                        partFile.delete()
                        flow.value = DownloadProgress(
                            modelId = model.id,
                            status = DownloadStatus.FAILED,
                            errorMessage = "Incomplete download ($downloaded / $totalBytes bytes). Tap Retry.",
                            errorKind = DownloadErrorKind.CORRUPTED_DOWNLOAD,
                            isPermanentFailure = false
                        )
                        return@launch
                    }

                    if (!isValidGgufHeader(partFile)) {
                        partFile.delete()
                        flow.value = DownloadProgress(
                            modelId = model.id,
                            status = DownloadStatus.FAILED,
                            errorMessage = "Downloaded file is not a valid GGUF model.",
                            errorKind = DownloadErrorKind.UNSUPPORTED_FORMAT,
                            isPermanentFailure = true
                        )
                        return@launch
                    }

                    val isChecksumValid = model.sha256.isBlank() || storageManager.verifySha256(partFile, model.sha256)
                    if (!isChecksumValid) {
                        partFile.delete()
                        flow.value = DownloadProgress(
                            modelId = model.id,
                            status = DownloadStatus.FAILED,
                            errorMessage = "Integrity check failed: SHA-256 mismatch. Corrupted file removed.",
                            errorKind = DownloadErrorKind.CHECKSUM_MISMATCH,
                            isPermanentFailure = false
                        )
                        return@launch
                    }

                    if (finalFile.exists()) finalFile.delete()
                    val moved = partFile.renameTo(finalFile) || run {
                        partFile.copyTo(finalFile, overwrite = true)
                        partFile.delete()
                        true
                    }
                    if (moved) {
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
                            errorMessage = "Failed to finalize downloaded file.",
                            errorKind = DownloadErrorKind.UNKNOWN,
                            isPermanentFailure = false
                        )
                    }
                    return@launch
                } catch (ce: CancellationException) {
                    flow.value = flow.value.copy(status = DownloadStatus.PAUSED, speedBytesPerSec = 0L)
                    throw ce
                } catch (e: Exception) {
                    val (kind, message) = classifyException(e)
                    if (!kind.isPermanent && attempt < maxRetries) {
                        attempt++
                        delay(1000L * attempt)
                        continue
                    }
                    flow.value = DownloadProgress(
                        modelId = model.id,
                        status = DownloadStatus.FAILED,
                        errorMessage = message,
                        errorKind = kind,
                        isPermanentFailure = kind.isPermanent
                    )
                    return@launch
                } finally {
                    try { inputStream?.close() } catch (_: Exception) {}
                    try { outputStream?.close() } catch (_: Exception) {}
                    connection?.disconnect()
                    if (attempt >= maxRetries || !isActive) {
                        activeJobs.remove(model.id)
                    }
                }
            }
            activeJobs.remove(model.id)
        }

        activeJobs[model.id] = job
    }

    override fun pauseDownload(modelId: String) {
        val job = activeJobs.remove(modelId)
        job?.cancel()
        val flow = progressMap[modelId]
        if (flow != null && (flow.value.status == DownloadStatus.DOWNLOADING || flow.value.status == DownloadStatus.CONNECTING)) {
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
        storageManager.getPartFile(fileName).delete()
        storageManager.deleteModelFile(fileName)
    }

    override suspend fun deleteModel(modelId: String, fileName: String): Boolean = withContext(ioDispatcher) {
        cancelDownload(modelId)
        storageManager.getPartFile(fileName).delete()
        storageManager.deleteModelFile(fileName)
    }

    override suspend fun checkModelHealth(model: ModelInfo): ModelHealthCheckResult = withContext(ioDispatcher) {
        val cached = healthCache[model.id]
        val now = System.currentTimeMillis()
        if (cached != null && (now - cached.checkedAtMs) < 5 * 60_000L) {
            return@withContext cached
        }
        var connection: HttpURLConnection? = null
        val result = try {
            var currentUrl = model.download_url
            var redirects = 0
            var code = 0
            var method = "HEAD"

            while (true) {
                connection?.disconnect()
                connection = urlConnectionFactory(currentUrl).apply {
                    requestMethod = method
                    connectTimeout = 10_000
                    readTimeout = 10_000
                    instanceFollowRedirects = false
                    setRequestProperty("User-Agent", "PyMentorAI/1.0 (Android)")
                    if (method == "GET") {
                        setRequestProperty("Range", "bytes=0-0")
                    }
                }
                code = connection.responseCode
                if (code == 405 && method == "HEAD") {
                    method = "GET"
                    continue
                }
                if (code in listOf(301, 302, 303, 307, 308) && redirects < 6) {
                    val loc = connection.getHeaderField("Location") ?: break
                    currentUrl = URL(URL(currentUrl), loc).toString()
                    redirects++
                } else {
                    break
                }
            }

            val len = connection?.contentLengthLong?.takeIf { it > 0L }
            if (code == HttpURLConnection.HTTP_OK || code == HttpURLConnection.HTTP_PARTIAL) {
                ModelHealthCheckResult(
                    modelId = model.id,
                    status = SourceHealthStatus.HEALTHY,
                    httpCode = code,
                    contentLength = len,
                    message = "Verified online source (HTTP $code)",
                    checkedAtMs = now
                )
            } else {
                val (_, errMsg) = classifyHttpError(code, connection?.responseMessage)
                ModelHealthCheckResult(
                    modelId = model.id,
                    status = SourceHealthStatus.UNAVAILABLE,
                    httpCode = code,
                    message = errMsg,
                    checkedAtMs = now
                )
            }
        } catch (e: Exception) {
            val (_, errMsg) = classifyException(e)
            ModelHealthCheckResult(
                modelId = model.id,
                status = SourceHealthStatus.UNAVAILABLE,
                message = errMsg,
                checkedAtMs = now
            )
        } finally {
            connection?.disconnect()
        }
        healthCache[model.id] = result
        result
    }

    private fun isValidGgufHeader(file: File): Boolean {
        if (!file.exists() || file.length() < 4L) return false
        return runCatching {
            FileInputStream(file).use { fis ->
                val magic = ByteArray(4)
                if (fis.read(magic) != 4) return@use false
                magic[0] == 'G'.code.toByte() &&
                    magic[1] == 'G'.code.toByte() &&
                    magic[2] == 'U'.code.toByte() &&
                    magic[3] == 'F'.code.toByte()
            }
        }.getOrDefault(false)
    }

    private fun classifyHttpError(code: Int, reason: String?): Pair<DownloadErrorKind, String> {
        return when (code) {
            HttpURLConnection.HTTP_NOT_FOUND ->
                DownloadErrorKind.HTTP_404_NOT_FOUND to "HTTP 404: Model file not found at repository source."
            HttpURLConnection.HTTP_FORBIDDEN, HttpURLConnection.HTTP_UNAUTHORIZED ->
                DownloadErrorKind.HTTP_403_FORBIDDEN to "HTTP $code: Access denied by model host."
            429 ->
                DownloadErrorKind.HTTP_429_RATE_LIMIT to "HTTP 429: Rate limit reached. Please retry shortly."
            in 500..599 ->
                DownloadErrorKind.HTTP_5XX_SERVER to "HTTP $code: Remote server error. Please retry."
            else ->
                DownloadErrorKind.UNKNOWN to "HTTP Error $code: ${reason ?: "Download failed"}"
        }
    }

    private fun classifyException(e: Exception): Pair<DownloadErrorKind, String> {
        return when (e) {
            is SocketTimeoutException ->
                DownloadErrorKind.TIMEOUT to "Connection timed out while downloading model."
            is UnknownHostException ->
                DownloadErrorKind.NO_INTERNET to "No internet connection or DNS unavailable."
            is IOException ->
                DownloadErrorKind.CONNECTION_RESET to "Network connection interrupted: ${e.localizedMessage ?: "reset"}"
            else ->
                DownloadErrorKind.UNKNOWN to (e.localizedMessage ?: "Unknown download error")
        }
    }
}
