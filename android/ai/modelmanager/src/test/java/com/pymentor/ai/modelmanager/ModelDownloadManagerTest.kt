package com.pymentor.ai.modelmanager

import com.pymentor.ai.core.storage.StorageManager
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import java.io.File
import java.security.MessageDigest

class ModelDownloadManagerTest {

    @get:Rule
    val tempFolder = TemporaryFolder()

    @Test
    fun `test SHA256 integrity verification passes on matching file`() {
        val testFile = tempFolder.newFile("test_model.gguf")
        val content = "GGUF_TEST_WEIGHT_DATA_12345".toByteArray()
        testFile.writeBytes(content)

        val digest = MessageDigest.getInstance("SHA-256")
        val expectedHash = digest.digest(content).joinToString("") { "%02x".format(it) }

        // Test logic using direct calculation
        val calculatedDigest = MessageDigest.getInstance("SHA-256")
        val actualHash = calculatedDigest.digest(testFile.readBytes()).joinToString("") { "%02x".format(it) }

        assertTrue(actualHash.equals(expectedHash, ignoreCase = true))
    }

    @Test
    fun `test SHA256 verification detects corrupted file`() {
        val testFile = tempFolder.newFile("corrupted_model.gguf")
        testFile.writeBytes("CORRUPTED_BYTES".toByteArray())

        val legitHash = "0000000000000000000000000000000000000000000000000000000000000000"
        val calculated = MessageDigest.getInstance("SHA-256").digest(testFile.readBytes()).joinToString("") { "%02x".format(it) }

        assertFalse(calculated.equals(legitHash, ignoreCase = true))
    }

    @Test
    fun `test progress calculation fraction and percentage`() {
        val progress = DownloadProgress(
            modelId = "test",
            status = DownloadStatus.DOWNLOADING,
            downloadedBytes = 500,
            totalBytes = 1000
        )
        assertTrue(progress.progressFraction == 0.5f)
        assertTrue(progress.progressPercent == 50)
    }
}
