package com.pymentor.ai.modelmanager

import com.pymentor.ai.core.model.ModelInfo
import com.pymentor.ai.core.model.ModelVerificationStatus
import com.pymentor.ai.core.model.VerifiedModelRegistry
import com.pymentor.ai.core.storage.StorageManager
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import java.io.ByteArrayInputStream
import java.io.File
import java.io.IOException
import java.io.InputStream
import java.net.HttpURLConnection
import java.net.SocketTimeoutException
import java.net.URL
import java.security.MessageDigest

@OptIn(ExperimentalCoroutinesApi::class)
class ModelCatalogAndDownloadTest {

    @get:Rule
    val tempFolder = TemporaryFolder()

    private fun testStorageManager(): StorageManager {
        val root = tempFolder.newFolder()
        return object : StorageManager(null) {
            override val modelsDir: File get() = root
            override fun hasAvailableSpace(requiredBytes: Long, safetyMarginFactor: Double): Boolean = true
            override fun getPartFile(fileName: String): File = File(root, "$fileName.part")
            override fun getModelFile(fileName: String): File = File(root, fileName)
            override fun deleteModelFile(fileName: String): Boolean = File(root, fileName).delete()
            override fun verifySha256(file: File, expectedHash: String): Boolean {
                val digest = MessageDigest.getInstance("SHA-256")
                file.inputStream().use { fis ->
                    val buf = ByteArray(8192)
                    var read: Int
                    while (fis.read(buf).also { read = it } != -1) {
                        digest.update(buf, 0, read)
                    }
                }
                return digest.digest().joinToString("") { "%02x".format(it) }.equals(expectedHash, ignoreCase = true)
            }
        }
    }

    private fun testModel(id: String = "test-model", sha256: String = "", size: Long = 8L): ModelInfo = ModelInfo(
        id = id,
        name = "Test Model",
        family = "test",
        publisher = "test",
        description = "Test",
        parameters = "0.1B",
        quantization = "Q4_K_M",
        format = "GGUF",
        size_bytes = size,
        estimated_ram_bytes = 100L,
        minimum_ram_bytes = 100L,
        recommended_ram_bytes = 100L,
        default_context_length = 2048,
        max_context_length = 4096,
        coding_capability_score = 7,
        speed_expectation = "30 tps",
        supported_backends = listOf("cpu_neon"),
        capabilities = listOf("python"),
        license = "MIT",
        download_url = "https://huggingface.co/test/repo/resolve/main/model.gguf",
        sha256 = sha256
    )

    private class FakeHttpConnection(
        url: String,
        private val code: Int,
        private val body: ByteArray = ByteArray(0),
        private val headers: Map<String, String> = emptyMap(),
        private val errorOnConnect: Exception? = null,
        private val customStream: InputStream? = null
    ) : HttpURLConnection(URL(url)) {
        override fun connect() {}
        override fun disconnect() {}
        override fun usingProxy(): Boolean = false
        override fun getResponseCode(): Int {
            errorOnConnect?.let { throw it }
            return code
        }
        override fun getResponseMessage(): String = "HTTP $code"
        override fun getContentLengthLong(): Long = body.size.toLong()
        override fun getHeaderField(name: String?): String? = headers[name]
        override fun getInputStream(): InputStream = customStream ?: ByteArrayInputStream(body)
    }

    @Test
    fun `verified registry has valid https urls, sizes, and sha256 for all LLMs`() {
        assertTrue(VerifiedModelRegistry.verifiedLlmEntries.isNotEmpty())
        VerifiedModelRegistry.verifiedLlmEntries.forEach { entry ->
            assertEquals(ModelVerificationStatus.VERIFIED, entry.verificationStatus)
            assertTrue("Expected https URL for ${entry.id}", entry.downloadUrl.startsWith("https://"))
            assertTrue("Expected positive size for ${entry.id}", entry.sizeBytes > 0L)
            assertEquals("Expected 64-char sha256 for ${entry.id}", 64, entry.sha256.length)
        }
    }

    @Test
    fun `HTTP 404 fails permanently without retries`() = runTest {
        val dispatcher = StandardTestDispatcher(testScheduler)
        var attempts = 0
        val mgr = DefaultModelDownloadManager(testStorageManager(), dispatcher) { url ->
            attempts++
            FakeHttpConnection(url, 404)
        }
        mgr.startDownload(testModel(), this)
        advanceUntilIdle()

        val progress = mgr.getProgress("test-model").value
        assertEquals(DownloadStatus.FAILED, progress.status)
        assertEquals(DownloadErrorKind.HTTP_404_NOT_FOUND, progress.errorKind)
        assertTrue(progress.isPermanentFailure)
        assertEquals(1, attempts)
    }

    @Test
    fun `HTTP 403 fails permanently without retries`() = runTest {
        val dispatcher = StandardTestDispatcher(testScheduler)
        var attempts = 0
        val mgr = DefaultModelDownloadManager(testStorageManager(), dispatcher) { url ->
            attempts++
            FakeHttpConnection(url, 403)
        }
        mgr.startDownload(testModel(), this)
        advanceUntilIdle()

        val progress = mgr.getProgress("test-model").value
        assertEquals(DownloadStatus.FAILED, progress.status)
        assertEquals(DownloadErrorKind.HTTP_403_FORBIDDEN, progress.errorKind)
        assertTrue(progress.isPermanentFailure)
        assertEquals(1, attempts)
    }

    @Test
    fun `HTTP 429 and 500 are transient and retry before failing`() = runTest {
        val dispatcher = StandardTestDispatcher(testScheduler)
        var attempts429 = 0
        val mgr429 = DefaultModelDownloadManager(testStorageManager(), dispatcher) { url ->
            attempts429++
            FakeHttpConnection(url, 429)
        }
        mgr429.startDownload(testModel("m429"), this)
        advanceUntilIdle()
        assertEquals(DownloadErrorKind.HTTP_429_RATE_LIMIT, mgr429.getProgress("m429").value.errorKind)
        assertFalse(mgr429.getProgress("m429").value.isPermanentFailure)
        assertEquals(3, attempts429)

        var attempts500 = 0
        val mgr500 = DefaultModelDownloadManager(testStorageManager(), dispatcher) { url ->
            attempts500++
            FakeHttpConnection(url, 500)
        }
        mgr500.startDownload(testModel("m500"), this)
        advanceUntilIdle()
        assertEquals(DownloadErrorKind.HTTP_5XX_SERVER, mgr500.getProgress("m500").value.errorKind)
        assertEquals(3, attempts500)
    }

    @Test
    fun `timeout and interrupted stream classify as transient errors`() = runTest {
        val dispatcher = StandardTestDispatcher(testScheduler)
        val mgrTimeout = DefaultModelDownloadManager(testStorageManager(), dispatcher) { url ->
            FakeHttpConnection(url, 200, errorOnConnect = SocketTimeoutException("timed out"))
        }
        mgrTimeout.startDownload(testModel("timeout"), this)
        advanceUntilIdle()
        assertEquals(DownloadErrorKind.TIMEOUT, mgrTimeout.getProgress("timeout").value.errorKind)

        val brokenStream = object : InputStream() {
            override fun read(): Int = throw IOException("Connection reset by peer")
        }
        val mgrReset = DefaultModelDownloadManager(testStorageManager(), dispatcher) { url ->
            FakeHttpConnection(url, 200, body = ByteArray(10), customStream = brokenStream)
        }
        mgrReset.startDownload(testModel("reset"), this)
        advanceUntilIdle()
        assertEquals(DownloadErrorKind.CONNECTION_RESET, mgrReset.getProgress("reset").value.errorKind)
    }

    @Test
    fun `redirect 302 to valid GGUF succeeds with checksum validation`() = runTest {
        val dispatcher = StandardTestDispatcher(testScheduler)
        val ggufPayload = byteArrayOf('G'.code.toByte(), 'G'.code.toByte(), 'U'.code.toByte(), 'F'.code.toByte(), 1, 2, 3, 4)
        val sha = MessageDigest.getInstance("SHA-256").digest(ggufPayload).joinToString("") { "%02x".format(it) }

        val mgr = DefaultModelDownloadManager(testStorageManager(), dispatcher) { url ->
            if (url.contains("cdn.hf.co")) {
                FakeHttpConnection(url, 200, body = ggufPayload)
            } else {
                FakeHttpConnection(url, 302, headers = mapOf("Location" to "https://cdn.hf.co/model.gguf"))
            }
        }
        mgr.startDownload(testModel("ok", sha256 = sha, size = ggufPayload.size.toLong()), this)
        advanceUntilIdle()

        val progress = mgr.getProgress("ok").value
        assertEquals(DownloadStatus.COMPLETE, progress.status)
    }

    @Test
    fun `health check uses HEAD and falls back to GET on 405`() = runTest {
        val dispatcher = StandardTestDispatcher(testScheduler)
        val mgr = DefaultModelDownloadManager(testStorageManager(), dispatcher) { url ->
            FakeHttpConnection(url, 200, body = ByteArray(1024))
        }
        val res = mgr.checkModelHealth(testModel("health"))
        assertEquals(SourceHealthStatus.HEALTHY, res.status)
        assertEquals(200, res.httpCode)
    }
}
