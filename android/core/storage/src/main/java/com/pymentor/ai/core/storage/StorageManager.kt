package com.pymentor.ai.core.storage

import android.content.Context
import android.os.Environment
import android.os.StatFs
import java.io.File
import java.io.FileInputStream
import java.io.FileOutputStream
import java.io.InputStream
import java.security.MessageDigest

open class StorageManager(private val context: Context?) {

    open val modelsDir: File
        get() = File(context!!.filesDir, "models").apply { if (!exists()) mkdirs() }

    val projectsDir: File
        get() = File(context!!.filesDir, "projects").apply { if (!exists()) mkdirs() }

    fun getDefaultProjectDir(): File =
        File(projectsDir, "default").apply { if (!exists()) mkdirs() }

    /**
     * Atomically writes text to [file] via a `.tmp` staging file so crashes never corrupt user code.
     */
    fun writeTextAtomic(file: File, content: String) {
        file.parentFile?.let { if (!it.exists()) it.mkdirs() }
        val tempFile = File(file.parentFile, "${file.name}.tmp")
        FileOutputStream(tempFile).use { fos ->
            fos.write(content.toByteArray(Charsets.UTF_8))
            fos.fd.sync()
        }
        if (file.exists() && !file.delete()) {
            // If delete fails on some filesystems, renameTo may still overwrite
        }
        if (!tempFile.renameTo(file)) {
            file.writeText(content, Charsets.UTF_8)
            tempFile.delete()
        }
    }

    /**
     * Safely reads text from [file], recovering from `.tmp` if an atomic write was interrupted.
     */
    fun readTextSafe(file: File): String? {
        val tempFile = File(file.parentFile, "${file.name}.tmp")
        if (!file.exists() && tempFile.exists()) {
            tempFile.renameTo(file)
        }
        if (!file.exists() || !file.canRead()) return null
        return runCatching { file.readText(Charsets.UTF_8) }.getOrNull()
    }

    open fun getModelFile(fileName: String): File {
        return File(modelsDir, fileName)
    }

    open fun getPartFile(fileName: String): File {
        return File(modelsDir, "$fileName.part")
    }

    fun getAvailableStorageBytes(): Long {
        return try {
            val stat = StatFs(context!!.filesDir.path)
            stat.availableBlocksLong * stat.blockSizeLong
        } catch (_: Exception) {
            0L
        }
    }

    open fun hasAvailableSpace(requiredBytes: Long, safetyMarginFactor: Double = 1.2): Boolean {
        val needed = (requiredBytes * safetyMarginFactor).toLong()
        return getAvailableStorageBytes() >= needed
    }

    open fun verifySha256(file: File, expectedHash: String): Boolean {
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

    open fun deleteModelFile(fileName: String): Boolean {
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
