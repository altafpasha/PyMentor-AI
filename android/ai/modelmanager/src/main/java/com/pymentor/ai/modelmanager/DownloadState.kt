package com.pymentor.ai.modelmanager

import kotlinx.serialization.Serializable

@Serializable
enum class DownloadStatus {
    IDLE,
    QUEUED,
    CONNECTING,
    DOWNLOADING,
    PAUSED,
    VERIFYING,
    COMPLETE,
    FAILED,
    CANCELLED
}

@Serializable
data class DownloadProgress(
    val modelId: String,
    val status: DownloadStatus,
    val downloadedBytes: Long = 0L,
    val totalBytes: Long = 0L,
    val speedBytesPerSec: Long = 0L,
    val errorMessage: String? = null
) {
    val progressFraction: Float
        get() = if (totalBytes > 0) (downloadedBytes.toFloat() / totalBytes.toFloat()).coerceIn(0f, 1f) else 0f

    val progressPercent: Int
        get() = (progressFraction * 100).toInt()
}
