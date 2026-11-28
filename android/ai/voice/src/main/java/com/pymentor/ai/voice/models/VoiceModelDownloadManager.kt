package com.pymentor.ai.voice.models

import android.content.Context
import com.pymentor.ai.core.storage.StorageManager
import com.pymentor.ai.voice.api.VoiceComponentStatus
import com.pymentor.ai.voice.api.VoiceModelArchitecture
import com.pymentor.ai.voice.api.VoiceModelDownloadProgress
import com.pymentor.ai.voice.api.VoiceModelInstallStatus
import com.pymentor.ai.voice.api.VoiceModelSpec
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import org.apache.commons.compress.archivers.tar.TarArchiveInputStream
import org.apache.commons.compress.compressors.bzip2.BZip2CompressorInputStream
import java.io.BufferedInputStream
import java.io.File
import java.io.FileInputStream
import java.io.FileOutputStream
import java.io.IOException
import java.net.HttpURLConnection
import java.net.SocketTimeoutException
import java.net.URL
import java.net.UnknownHostException
import java.util.concurrent.ConcurrentHashMap

class VoiceModelDownloadManager(
    context: Context,
    private val storageManager: StorageManager,
    private val ioDispatcher: CoroutineDispatcher = Dispatchers.IO,
    private val urlConnectionFactory: (String) -> HttpURLConnection = { url ->
        URL(url).openConnection() as HttpURLConnection
    }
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
            val deps = inspectDependencies(installedDir, spec)
            if (deps.all { it.present }) {
                val installedBytes = directorySize(installedDir)
                flow.value = VoiceModelDownloadProgress(
                    modelId = spec.id,
                    status = VoiceModelInstallStatus.INSTALLED,
                    downloadedBytes = spec.downloadSizeBytes,
                    totalBytes = spec.downloadSizeBytes,
                    installedSizeBytes = installedBytes,
                    componentStatuses = deps
                )
            } else {
                val partFile = getArchivePartFile(spec.id)
                val partialBytes = if (partFile.exists()) partFile.length() else 0L
                flow.value = VoiceModelDownloadProgress(
                    modelId = spec.id,
                    status = if (partialBytes > 0L) VoiceModelInstallStatus.PAUSED else VoiceModelInstallStatus.NOT_INSTALLED,
                    downloadedBytes = partialBytes,
                    totalBytes = spec.downloadSizeBytes,
                    installedSizeBytes = 0L,
                    componentStatuses = deps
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
        val existingDeps = inspectDependencies(targetDir, spec)
        if (existingDeps.all { it.present }) {
            flow.value = VoiceModelDownloadProgress(
                modelId = spec.id,
                status = VoiceModelInstallStatus.INSTALLED,
                downloadedBytes = spec.downloadSizeBytes,
                totalBytes = spec.downloadSizeBytes,
                installedSizeBytes = directorySize(targetDir),
                componentStatuses = existingDeps
            )
            return
        }

        val neededBytes = spec.downloadSizeBytes + spec.estimatedInstalledSizeBytes
        if (!storageManager.hasAvailableSpace(neededBytes, safetyMarginFactor = 1.1)) {
            flow.value = flow.value.copy(
                status = VoiceModelInstallStatus.FAILED,
                errorMessage = "Insufficient storage space (need ~${neededBytes / (1024 * 1024)} MB free).",
                isPermanentFailure = true
            )
            return
        }

        val partFile = getArchivePartFile(spec.id)

        val job = scope.launch(ioDispatcher) {
            val maxRetries = 2
            var attempt = 0

            while (attempt <= maxRetries) {
                var connection: HttpURLConnection? = null
                try {
                    flow.value = flow.value.copy(
                        status = VoiceModelInstallStatus.CONNECTING,
                        errorMessage = null,
                        isPermanentFailure = false
                    )

                    var existingBytes = if (partFile.exists()) partFile.length() else 0L
                    var currentUrl = spec.downloadUrl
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
                            val loc = connection.getHeaderField("Location") ?: break
                            currentUrl = URL(URL(currentUrl), loc).toString()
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
                        val (permanent, msg) = classifyHttpError(responseCode)
                        if (!permanent && attempt < maxRetries) {
                            attempt++
                            delay(1000L * attempt)
                            continue
                        }
                        flow.value = flow.value.copy(
                            status = VoiceModelInstallStatus.FAILED,
                            errorMessage = msg,
                            isPermanentFailure = permanent
                        )
                        return@launch
                    }

                    val contentLength = connection!!.contentLengthLong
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

                    if (totalBytes > 0L && downloaded != totalBytes) {
                        partFile.delete()
                        flow.value = flow.value.copy(
                            status = VoiceModelInstallStatus.FAILED,
                            errorMessage = "Incomplete archive ($downloaded / $totalBytes bytes). Tap Retry.",
                            isPermanentFailure = false
                        )
                        return@launch
                    }

                    if (spec.sha256.isNotBlank() && !storageManager.verifySha256(partFile, spec.sha256)) {
                        partFile.delete()
                        flow.value = flow.value.copy(
                            status = VoiceModelInstallStatus.FAILED,
                            errorMessage = "Checksum verification failed (corrupted download).",
                            isPermanentFailure = false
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

                    val deps = inspectDependencies(tempExtractDir, spec)
                    if (!deps.all { it.present }) {
                        val missing = deps.filterNot { it.present }.joinToString(", ") { it.name }
                        tempExtractDir.deleteRecursively()
                        partFile.delete()
                        flow.value = flow.value.copy(
                            status = VoiceModelInstallStatus.FAILED,
                            errorMessage = "Extracted archive is missing required dependencies: $missing",
                            isPermanentFailure = true,
                            componentStatuses = deps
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
                    val verifiedDeps = inspectDependencies(targetDir, spec)
                    flow.value = VoiceModelDownloadProgress(
                        modelId = spec.id,
                        status = VoiceModelInstallStatus.INSTALLED,
                        downloadedBytes = totalBytes,
                        totalBytes = totalBytes,
                        installedSizeBytes = installedBytes,
                        componentStatuses = verifiedDeps
                    )
                    return@launch
                } catch (ce: kotlinx.coroutines.CancellationException) {
                    throw ce
                } catch (t: Throwable) {
                    val (permanent, msg) = classifyException(t)
                    if (!permanent && attempt < maxRetries) {
                        attempt++
                        delay(1000L * attempt)
                        continue
                    }
                    flow.value = flow.value.copy(
                        status = VoiceModelInstallStatus.FAILED,
                        errorMessage = msg,
                        isPermanentFailure = permanent
                    )
                    return@launch
                } finally {
                    connection?.disconnect()
                    if (attempt >= maxRetries || !isActive) {
                        activeJobs.remove(spec.id)
                    }
                }
            }
            activeJobs.remove(spec.id)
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

    suspend fun checkVoiceModelHealth(spec: VoiceModelSpec): Pair<Int?, String> = withContext(ioDispatcher) {
        var connection: HttpURLConnection? = null
        try {
            var currentUrl = spec.downloadUrl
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
                    if (method == "GET") setRequestProperty("Range", "bytes=0-0")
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
            if (code == HttpURLConnection.HTTP_OK || code == HttpURLConnection.HTTP_PARTIAL) {
                code to "Verified online source (HTTP $code)"
            } else {
                val (_, errMsg) = classifyHttpError(code)
                code to errMsg
            }
        } catch (t: Throwable) {
            val (_, errMsg) = classifyException(t)
            null to errMsg
        } finally {
            connection?.disconnect()
        }
    }

    fun inspectDependencies(dir: File, spec: VoiceModelSpec): List<VoiceComponentStatus> {
        if (!dir.exists() || !dir.isDirectory) {
            return when (spec.architecture) {
                VoiceModelArchitecture.MOONSHINE_V1, VoiceModelArchitecture.MOONSHINE_V2 -> listOf(
                    VoiceComponentStatus("Main encoder", false),
                    VoiceComponentStatus("Decoder", false),
                    VoiceComponentStatus("Vocabulary (tokens.txt)", false)
                )
                VoiceModelArchitecture.WHISPER -> listOf(
                    VoiceComponentStatus("Encoder", false),
                    VoiceComponentStatus("Decoder", false),
                    VoiceComponentStatus("Vocabulary (tokens.txt)", false)
                )
                VoiceModelArchitecture.PIPER_VITS -> listOf(
                    VoiceComponentStatus("Main model (.onnx)", false),
                    VoiceComponentStatus("Vocabulary (tokens.txt)", false),
                    VoiceComponentStatus("Phonemizer (espeak-ng-data)", false)
                )
                VoiceModelArchitecture.KITTEN, VoiceModelArchitecture.KOKORO -> listOf(
                    VoiceComponentStatus("Main model (.onnx)", false),
                    VoiceComponentStatus("Vocabulary (tokens.txt)", false),
                    VoiceComponentStatus("Speaker voices (voices.bin)", false),
                    VoiceComponentStatus("Phonemizer (espeak-ng-data)", false)
                )
            }
        }

        val files = dir.walkTopDown().filter { it.isFile && it.length() > 0L }.toList()
        fun File.isModelWeight(): Boolean =
            name.endsWith(".onnx", ignoreCase = true) || name.endsWith(".ort", ignoreCase = true)

        val hasTokens = files.any { it.name.endsWith("tokens.txt") }
        val hasOnnx = files.any { it.isModelWeight() }
        val hasEncoder = files.any { it.name.contains("encode", ignoreCase = true) && it.isModelWeight() }
        val hasDecoder = files.any { it.name.contains("decode", ignoreCase = true) && it.isModelWeight() }
        val hasVoices = files.any { it.name == "voices.bin" }
        val hasEspeak = dir.walkTopDown().any { it.isDirectory && it.name == "espeak-ng-data" } &&
            files.any { it.path.contains("espeak-ng-data") }

        return when (spec.architecture) {
            VoiceModelArchitecture.MOONSHINE_V1, VoiceModelArchitecture.MOONSHINE_V2 -> listOf(
                VoiceComponentStatus("Main encoder", hasEncoder),
                VoiceComponentStatus("Decoder", hasDecoder),
                VoiceComponentStatus("Vocabulary (tokens.txt)", hasTokens)
            )
            VoiceModelArchitecture.WHISPER -> listOf(
                VoiceComponentStatus("Encoder", hasEncoder),
                VoiceComponentStatus("Decoder", hasDecoder),
                VoiceComponentStatus("Vocabulary (tokens.txt)", hasTokens)
            )
            VoiceModelArchitecture.PIPER_VITS -> listOf(
                VoiceComponentStatus("Main model (.onnx)", hasOnnx),
                VoiceComponentStatus("Vocabulary (tokens.txt)", hasTokens),
                VoiceComponentStatus("Phonemizer (espeak-ng-data)", hasEspeak)
            )
            VoiceModelArchitecture.KITTEN, VoiceModelArchitecture.KOKORO -> listOf(
                VoiceComponentStatus("Main model (.onnx)", hasOnnx),
                VoiceComponentStatus("Vocabulary (tokens.txt)", hasTokens),
                VoiceComponentStatus("Speaker voices (voices.bin)", hasVoices),
                VoiceComponentStatus("Phonemizer (espeak-ng-data)", hasEspeak)
            )
        }
    }

    private fun isValidInstalledModel(dir: File, spec: VoiceModelSpec): Boolean {
        return inspectDependencies(dir, spec).all { it.present }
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

    private fun classifyHttpError(code: Int): Pair<Boolean, String> {
        return when (code) {
            HttpURLConnection.HTTP_NOT_FOUND -> true to "HTTP 404: Voice model archive not found."
            HttpURLConnection.HTTP_FORBIDDEN, HttpURLConnection.HTTP_UNAUTHORIZED -> true to "HTTP $code: Access denied by host."
            429 -> false to "HTTP 429: Rate limit reached. Retry shortly."
            in 500..599 -> false to "HTTP $code: Server error. Please retry."
            else -> false to "Download failed (HTTP $code)."
        }
    }

    private fun classifyException(t: Throwable): Pair<Boolean, String> {
        return when (t) {
            is SocketTimeoutException -> false to "Connection timed out."
            is UnknownHostException -> false to "No internet connection."
            is IOException -> false to "Network connection interrupted: ${t.localizedMessage ?: "reset"}"
            else -> false to (t.localizedMessage ?: "Download failed.")
        }
    }

    private fun directorySize(dir: File): Long {
        if (!dir.exists()) return 0L
        return dir.walkTopDown().filter { it.isFile }.sumOf { it.length() }
    }
}
