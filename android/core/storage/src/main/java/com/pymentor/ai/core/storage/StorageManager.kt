package com.pymentor.ai.core.storage

import android.content.Context
import android.os.Environment
import android.os.StatFs
import java.io.File
import java.io.FileInputStream
import java.io.FileOutputStream
import java.io.InputStream
import java.security.MessageDigest

class StorageManager(private val context: Context) {

    val modelsDir: File
        get() = File(context.filesDir, "models").apply { if (!exists()) mkdirs() }

    val projectsDir: File
        get() = File(context.filesDir, "projects").apply { if (!exists()) mkdirs() }

    fun getModelFile(fileName: String): File {
        return File(modelsDir, fileName)
    }

    fun getPartFile(fileName: String): File {
        return File(modelsDir, "$fileName.part")
    }

    fun getAvailableStorageBytes(): Long {
        return try {
            val stat = StatFs(context.filesDir.path)
            stat.availableBlocksLong * stat.blockSizeLong
        } catch (_: Exception) {
            0L
        }
    }

    fun hasAvailableSpace(requiredBytes: Long, safetyMarginFactor: Double = 1.2): Boolean {
        val needed = (requiredBytes * safetyMarginFactor).toLong()
        return getAvailableStorageBytes() >= needed
    }

    fun verifySha256(file: File, expectedHash: String): Boolean {
        if (!file.exists() || !file.canRead()) return false
        return try {
            val digest = MessageDigest.getInstance("SHA-256")
            val buffer = ByteArray(64 * 1024)
            FileInputStream(file).use { fis ->
                var bytesRead: Int
                while (fis.read(buffer).also { bytesRead = it } != -1) {
                    digest.update(buffer, 0, bytesRead)
                }
            }
            val calculatedHash = digest.digest().joinToString("") { "%02x".format(it) }
            calculatedHash.equals(expectedHash.trim(), ignoreCase = true)
        } catch (_: Exception) {
            false
        }
    }

    fun deleteModelFile(fileName: String): Boolean {
        val primary = getModelFile(fileName)
        val part = getPartFile(fileName)
        var deleted = true
        if (primary.exists()) deleted = primary.delete() && deleted
        if (part.exists()) deleted = part.delete() && deleted
        return deleted
    }

    fun importModel(sourceStream: InputStream, targetFileName: String): File {
        val target = getModelFile(targetFileName)
        val temp = getPartFile(targetFileName)
        FileOutputStream(temp).use { fos ->
            val buf = ByteArray(64 * 1024)
            var len: Int
            while (sourceStream.read(buf).also { len = it } != -1) {
                fos.write(buf, 0, len)
            }
        }
        if (target.exists()) target.delete()
        temp.renameTo(target)
        return target
    }
}
