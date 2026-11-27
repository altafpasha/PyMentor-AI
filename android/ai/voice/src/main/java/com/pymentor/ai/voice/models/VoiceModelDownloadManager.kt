package com.pymentor.ai.voice.models

import android.content.Context
import com.pymentor.ai.core.storage.StorageManager
import com.pymentor.ai.voice.api.VoiceModelDownloadProgress
import com.pymentor.ai.voice.api.VoiceModelInstallStatus
import com.pymentor.ai.voice.api.VoiceModelSpec
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import org.apache.commons.compress.archivers.tar.TarArchiveInputStream
import org.apache.commons.compress.compressors.bzip2.BZip2CompressorInputStream
import java.io.BufferedInputStream
import java.io.File
import java.io.FileInputStream
import java.io.FileOutputStream
import java.net.HttpURLConnection
import java.net.URL
import java.util.concurrent.ConcurrentHashMap

class VoiceModelDownloadManager(
    context: Context,
    private val storageManager: StorageManager,
    private val ioDispatcher: CoroutineDispatcher = Dispatchers.IO
) {
    val voiceModelsRoot: File = File(context.filesDir, "voice_models").apply { if (!exists()) mkdirs() }
    private val stagingDir: File = File(voiceModelsRoot, ".staging").apply { if (!exists()) mkdirs() }

    private val progressMap = ConcurrentHashMap<String, MutableStateFlow<VoiceModelDownloadProgress>>()
    private val activeJobs = ConcurrentHashMap<String, Job>()

    init {
        refreshInstalledStates()
    }

    fun refreshInstalledStates() {
        VoiceModelCatalog.allModels.forEach { spec ->
            val flow = progressMap.getOrPut(spec.id) {
                MutableStateFlow(VoiceModelDownloadProgress(spec.id))
            }
            if (activeJobs[spec.id]?.isActive == true) return@forEach

            val installedDir = getModelDir(spec.id)
            if (isValidInstalledModel(installedDir, spec)) {
                val installedBytes = directorySize(installedDir)
                flow.value = VoiceModelDownloadProgress(
                    modelId = spec.id,
                    status = VoiceModelInstallStatus.INSTALLED,
                    downloadedBytes = spec.downloadSizeBytes,
                    totalBytes = spec.downloadSizeBytes,
                    installedSizeBytes = installedBytes
                )
            } else {
                val partFile = getArchivePartFile(spec.id)
                val partialBytes = if (partFile.exists()) partFile.length() else 0L
                flow.value = VoiceModelDownloadProgress(
                    modelId = spec.id,
                    status = if (partialBytes > 0L) VoiceModelInstallStatus.PAUSED else VoiceModelInstallStatus.NOT_INSTALLED,
                    downloadedBytes = partialBytes,
                    totalBytes = spec.downloadSizeBytes,
                    installedSizeBytes = 0L
                )
            }
        }
    }

    fun getProgress(modelId: String): StateFlow<VoiceModelDownloadProgress> {
        return progressMap.getOrPut(modelId) {
            MutableStateFlow(VoiceModelDownloadProgress(modelId))
        }.asStateFlow()
    }

    fun getModelDir(modelId: String): File = File(voiceModelsRoot, modelId)

    fun isModelInstalled(spec: VoiceModelSpec): Boolean {
        return isValidInstalledModel(getModelDir(spec.id), spec)
    }

    fun getInstalledSizeBytes(modelId: String): Long {
        val dir = getModelDir(modelId)
        return if (dir.exists()) directorySize(dir) else 0L
    }

    fun startDownload(spec: VoiceModelSpec, scope: CoroutineScope) {
        val flow = progressMap.getOrPut(spec.id) {
            MutableStateFlow(VoiceModelDownloadProgress(spec.id))
        }
        if (activeJobs[spec.id]?.isActive == true) return

        val targetDir = getModelDir(spec.id)
        if (isValidInstalledModel(targetDir, spec)) {
            flow.value = VoiceModelDownloadProgress(
                modelId = spec.id,
                status = VoiceModelInstallStatus.INSTALLED,
                downloadedBytes = spec.downloadSizeBytes,
                totalBytes = spec.downloadSizeBytes,
                installedSizeBytes = directorySize(targetDir)
            )
            return
        }

        val neededBytes = spec.downloadSizeBytes + spec.estimatedInstalledSizeBytes
        if (!storageManager.hasAvailableSpace(neededBytes, safetyMarginFactor = 1.1)) {
            flow.value = flow.value.copy(
                status = VoiceModelInstallStatus.FAILED,
                errorMessage = "Insufficient storage space (need ~${neededBytes / (1024 * 1024)} MB free)."
            )
            return
        }

        val partFile = getArchivePartFile(spec.id)

        val job = scope.launch(ioDispatcher) {
            var connection: HttpURLConnection? = null
            try {
                flow.value = flow.value.copy(
                    status = VoiceModelInstallStatus.CONNECTING,
                    errorMessage = null
                )

                val existingBytes = if (partFile.exists()) partFile.length() else 0L
                var currentUrl = spec.downloadUrl
                var redirects = 0
                while (true) {
                    connection?.disconnect()
                    connection = (URL(currentUrl).openConnection() as HttpURLConnection).apply {
                        connectTimeout = 15_000
                        readTimeout = 30_000
                        instanceFollowRedirects = false
                        setRequestProperty("User-Agent", "PyMentorAI/1.0 (Android)")
                        if (existingBytes > 0L) {
                            setRequestProperty("Range", "bytes=$existingBytes-")
                        }
                    }
                    val code = connection.responseCode
                    if (code in listOf(301, 302, 303, 307, 308) && redirects < 6) {
                        val loc = connection.getHeaderField("Location") ?: break
                        currentUrl = URL(URL(currentUrl), loc).toString()
                        redirects++
                    } else {
                        break
                    }
                }

                val responseCode = connection!!.responseCode
                val isResuming = responseCode == HttpURLConnection.HTTP_PARTIAL
                val isOk = responseCode == HttpURLConnection.HTTP_OK
                if (!isResuming && !isOk) {
                    flow.value = flow.value.copy(
                        status = VoiceModelInstallStatus.FAILED,
                        errorMessage = "Download failed (HTTP $responseCode)."
                    )
                    return@launch
                }

                val contentLength = connection.contentLengthLong
                val totalBytes = when {
                    isResuming && contentLength > 0L -> existingBytes + contentLength
                    contentLength > 0L -> contentLength
                    else -> spec.downloadSizeBytes
                }

                val buffer = ByteArray(64 * 1024)
                var downloaded = if (isResuming) existingBytes else 0L
                var lastSpeedTime = System.currentTimeMillis()
                var bytesSinceLast = 0L
                var speed = 0L

                flow.value = VoiceModelDownloadProgress(
                    modelId = spec.id,
                    status = VoiceModelInstallStatus.DOWNLOADING,
                    downloadedBytes = downloaded,
                    totalBytes = totalBytes
                )

                FileOutputStream(partFile, isResuming).use { fos ->
                    connection.inputStream.use { input ->
                        var read: Int
                        while (input.read(buffer).also { read = it } != -1) {
                            ensureActive()
                            fos.write(buffer, 0, read)
                            downloaded += read
                            bytesSinceLast += read

                            val now = System.currentTimeMillis()
                            if (now - lastSpeedTime >= 800L) {
                                speed = (bytesSinceLast * 1000L) / (now - lastSpeedTime).coerceAtLeast(1L)
                                lastSpeedTime = now
                                bytesSinceLast = 0L
                                flow.value = VoiceModelDownloadProgress(
                                    modelId = spec.id,
                                    status = VoiceModelInstallStatus.DOWNLOADING,
                                    downloadedBytes = downloaded,
                                    totalBytes = totalBytes,
                                    speedBytesPerSec = speed
                                )
                            }
                        }
                    }
                }

                if (spec.sha256.isNotBlank() && !storageManager.verifySha256(partFile, spec.sha256)) {
                    partFile.delete()
                    flow.value = flow.value.copy(
                        status = VoiceModelInstallStatus.FAILED,
                        errorMessage = "Checksum verification failed (corrupted download)."
                    )
                    return@launch
                }

                flow.value = flow.value.copy(
                    status = VoiceModelInstallStatus.EXTRACTING,
                    downloadedBytes = totalBytes,
                    totalBytes = totalBytes,
                    speedBytesPerSec = 0L
                )

                val tempExtractDir = File(stagingDir, "${spec.id}_extract")
                if (tempExtractDir.exists()) tempExtractDir.deleteRecursively()
                tempExtractDir.mkdirs()

                extractTarBz2(partFile, tempExtractDir)

                if (!isValidInstalledModel(tempExtractDir, spec)) {
                    tempExtractDir.deleteRecursively()
                    flow.value = flow.value.copy(
                        status = VoiceModelInstallStatus.FAILED,
                        errorMessage = "Extracted archive is missing required model files."
                    )
                    return@launch
                }

                if (targetDir.exists()) targetDir.deleteRecursively()
                if (!tempExtractDir.renameTo(targetDir)) {
                    tempExtractDir.copyRecursively(targetDir, overwrite = true)
                    tempExtractDir.deleteRecursively()
                }
                partFile.delete()

                val installedBytes = directorySize(targetDir)
                flow.value = VoiceModelDownloadProgress(
                    modelId = spec.id,
                    status = VoiceModelInstallStatus.INSTALLED,
                    downloadedBytes = totalBytes,
                    totalBytes = totalBytes,
                    installedSizeBytes = installedBytes
                )
            } catch (ce: kotlinx.coroutines.CancellationException) {
                throw ce
            } catch (t: Throwable) {
                flow.value = flow.value.copy(
                    status = VoiceModelInstallStatus.FAILED,
                    errorMessage = t.localizedMessage ?: "Download failed."
                )
            } finally {
                connection?.disconnect()
                activeJobs.remove(spec.id)
            }
        }
        activeJobs[spec.id] = job
    }

    fun pauseDownload(modelId: String) {
        activeJobs.remove(modelId)?.cancel()
        val flow = progressMap[modelId] ?: return
        flow.value = flow.value.copy(
            status = VoiceModelInstallStatus.PAUSED,
            speedBytesPerSec = 0L
        )
    }

    fun cancelDownload(modelId: String) {
        activeJobs.remove(modelId)?.cancel()
        getArchivePartFile(modelId).delete()
        File(stagingDir, "${modelId}_extract").deleteRecursively()
        val spec = VoiceModelCatalog.findById(modelId)
        progressMap[modelId]?.value = VoiceModelDownloadProgress(
            modelId = modelId,
            status = VoiceModelInstallStatus.NOT_INSTALLED,
            totalBytes = spec?.downloadSizeBytes ?: 0L
        )
    }

    fun deleteModel(modelId: String): Boolean {
        cancelDownload(modelId)
        val dir = getModelDir(modelId)
        val deleted = if (dir.exists()) dir.deleteRecursively() else true
        val spec = VoiceModelCatalog.findById(modelId)
        progressMap[modelId]?.value = VoiceModelDownloadProgress(
            modelId = modelId,
            status = VoiceModelInstallStatus.NOT_INSTALLED,
            totalBytes = spec?.downloadSizeBytes ?: 0L
        )
        return deleted
    }

    private fun getArchivePartFile(modelId: String): File = File(stagingDir, "$modelId.tar.bz2.part")

    private fun extractTarBz2(archiveFile: File, destDir: File) {
        val canonicalDest = destDir.canonicalFile
        FileInputStream(archiveFile).use { fis ->
            BufferedInputStream(fis, 64 * 1024).use { bis ->
                BZip2CompressorInputStream(bis).use { bzIn ->
                    TarArchiveInputStream(bzIn).use { tarIn ->
                        var entry = tarIn.nextEntry
                        val buf = ByteArray(64 * 1024)
                        while (entry != null) {
                            val outFile = File(canonicalDest, entry.name)
                            val canonicalOut = outFile.canonicalFile
                            if (!canonicalOut.path.startsWith(canonicalDest.path + File.separator)) {
                                throw SecurityException("Blocked unsafe tar entry: ${entry.name}")
                            }
                            if (entry.isDirectory) {
                                canonicalOut.mkdirs()
                            } else {
                                canonicalOut.parentFile?.mkdirs()
                                FileOutputStream(canonicalOut).use { fos ->
                                    var len: Int
                                    while (tarIn.read(buf).also { len = it } != -1) {
                                        fos.write(buf, 0, len)
                                    }
                                }
                            }
                            entry = tarIn.nextEntry
                        }
                    }
                }
            }
        }
    }

    private fun isValidInstalledModel(dir: File, spec: VoiceModelSpec): Boolean {
        if (!dir.exists() || !dir.isDirectory) return false
        val files = dir.walkTopDown().filter { it.isFile && it.length() > 0L }.toList()
        val hasOnnx = files.any { it.name.endsWith(".onnx") }
        val hasTokens = files.any { it.name.endsWith("tokens.txt") }
        return hasOnnx && hasTokens
    }

    private fun directorySize(dir: File): Long {
        if (!dir.exists()) return 0L
        return dir.walkTopDown().filter { it.isFile }.sumOf { it.length() }
    }
}
