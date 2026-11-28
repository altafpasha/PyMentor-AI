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
enum class DownloadErrorKind(val isPermanent: Boolean) {
    NONE(false),
    HTTP_404_NOT_FOUND(true),
    HTTP_403_FORBIDDEN(true),
    HTTP_429_RATE_LIMIT(false),
    HTTP_5XX_SERVER(false),
    TIMEOUT(false),
    NO_INTERNET(false),
    CONNECTION_RESET(false),
    INSUFFICIENT_STORAGE(true),
    CORRUPTED_DOWNLOAD(false),
    CHECKSUM_MISMATCH(false),
    UNSUPPORTED_FORMAT(true),
    UNKNOWN(false)
}

@Serializable
enum class SourceHealthStatus {
    UNKNOWN,
    CHECKING,
    HEALTHY,
    UNAVAILABLE,
    INVALID_METADATA
}

@Serializable
data class ModelHealthCheckResult(
    val modelId: String,
    val status: SourceHealthStatus,
    val httpCode: Int? = null,
    val contentLength: Long? = null,
    val message: String? = null,
    val checkedAtMs: Long = 0L
)

@Serializable
data class DownloadProgress(
    val modelId: String,
    val status: DownloadStatus,
    val downloadedBytes: Long = 0L,
    val totalBytes: Long = 0L,
    val speedBytesPerSec: Long = 0L,
    val errorMessage: String? = null,
    val errorKind: DownloadErrorKind = DownloadErrorKind.NONE,
    val isPermanentFailure: Boolean = false
) {
    val progressFraction: Float
        get() = if (totalBytes > 0) (downloadedBytes.toFloat() / totalBytes.toFloat()).coerceIn(0f, 1f) else 0f

    val progressPercent: Int
        get() = (progressFraction * 100).toInt()
}
