package com.pymentor.ai.voice.api

import kotlinx.serialization.Serializable

enum class VoiceState {
    IDLE,
    INITIALIZING,
    LISTENING,
    PROCESSING,
    THINKING,
    SPEAKING,
    INTERRUPTED,
    ERROR,
    SESSION_ENDED
}

enum class SpokenLengthMode(val label: String, val maxSentences: Int) {
    BRIEF("Brief", 2),
    CONCISE("Concise", 4),
    DETAILED("Detailed", 7)
}

data class VoiceConfig(
    val vadThreshold: Float = 0.50f,
    val vadMinSpeechDurationSec: Float = 0.25f,
    val vadMinSilenceDurationSec: Float = 0.85f,
    val vadMaxSpeechDurationSec: Float = 30.0f,
    val silenceTimeoutMs: Long = 1200L,
    val sampleRate: Int = 16000,
    val speechRate: Float = 1.0f,
    val speechPitch: Float = 1.0f,
    val autoStopAfterSilence: Boolean = true,
    val continuousMode: Boolean = false,
    val pushToTalk: Boolean = false,
    val interruptAiOnSpeak: Boolean = true,
    val spokenLengthMode: SpokenLengthMode = SpokenLengthMode.CONCISE,
    val language: String = "en"
)

data class SttResult(
    val text: String,
    val durationMs: Long,
    val language: String = "en",
    val isPartial: Boolean = false
)

data class TtsAudio(
    val samples: FloatArray,
    val sampleRate: Int,
    val generationTimeMs: Long
) {
    override fun equals(other: Any?): Boolean {
        if (this === other) return true
        if (other !is TtsAudio) return false
        return samples.contentEquals(other.samples) &&
            sampleRate == other.sampleRate &&
            generationTimeMs == other.generationTimeMs
    }

    override fun hashCode(): Int {
        var result = samples.contentHashCode()
        result = 31 * result + sampleRate
        result = 31 * result + generationTimeMs.hashCode()
        return result
    }
}

data class VoiceMetrics(
    val sessionId: String = "",
    val modelLoadMs: Long = 0L,
    val audioCaptureMs: Long = 0L,
    val vadProcessingMs: Long = 0L,
    val sttProcessingMs: Long = 0L,
    val sttLatencyMs: Long = 0L,
    val aiFirstTokenMs: Long = 0L,
    val aiTotalResponseMs: Long = 0L,
    val ttsFirstAudioMs: Long = 0L,
    val ttsGenerationMs: Long = 0L,
    val audioPlaybackMs: Long = 0L,
    val peakMemoryBytes: Long = 0L,
    val totalSessionDurationMs: Long = 0L,
    val sttEngineName: String = "none",
    val ttsEngineName: String = "none"
) {
    fun toDebugReport(): String = buildString {
        appendLine("=== PyMentor Voice Session Metrics ===")
        appendLine("Session: $sessionId")
        appendLine("Engines: STT=$sttEngineName | TTS=$ttsEngineName")
        appendLine("Model load: ${modelLoadMs}ms")
        appendLine("Audio capture: ${audioCaptureMs}ms | VAD: ${vadProcessingMs}ms")
        appendLine("STT processing: ${sttProcessingMs}ms (latency: ${sttLatencyMs}ms)")
        appendLine("AI first token: ${aiFirstTokenMs}ms | total: ${aiTotalResponseMs}ms")
        appendLine("TTS first audio: ${ttsFirstAudioMs}ms | generation: ${ttsGenerationMs}ms")
        appendLine("Playback: ${audioPlaybackMs}ms | Session total: ${totalSessionDurationMs}ms")
        appendLine("Peak JVM/Native heap: ${peakMemoryBytes / (1024 * 1024)} MB")
    }
}

@Serializable
enum class VoiceModelType {
    STT,
    TTS
}

@Serializable
enum class VoiceModelArchitecture {
    MOONSHINE_V1,
    MOONSHINE_V2,
    WHISPER,
    PIPER_VITS,
    KITTEN,
    KOKORO
}

@Serializable
data class VoiceModelSpec(
    val id: String,
    val name: String,
    val type: VoiceModelType,
    val architecture: VoiceModelArchitecture,
    val language: String,
    val downloadSizeBytes: Long,
    val estimatedInstalledSizeBytes: Long,
    val estimatedRamBytes: Long,
    val qualityLabel: String,
    val license: String,
    val downloadUrl: String,
    val sha256: String = "",
    val repository: String = "k2-fsa/sherpa-onnx",
    val version: String = "1.0",
    val verificationStatus: String = "VERIFIED",
    val isDefaultRecommended: Boolean = false,
    val description: String = ""
)

enum class VoiceModelInstallStatus {
    NOT_INSTALLED,
    CONNECTING,
    DOWNLOADING,
    PAUSED,
    EXTRACTING,
    INSTALLED,
    FAILED
}

data class VoiceComponentStatus(
    val name: String,
    val present: Boolean
)

data class VoiceModelDownloadProgress(
    val modelId: String,
    val status: VoiceModelInstallStatus = VoiceModelInstallStatus.NOT_INSTALLED,
    val downloadedBytes: Long = 0L,
    val totalBytes: Long = 0L,
    val speedBytesPerSec: Long = 0L,
    val installedSizeBytes: Long = 0L,
    val errorMessage: String? = null,
    val isPermanentFailure: Boolean = false,
    val componentStatuses: List<VoiceComponentStatus> = emptyList()
) {
    val progressFraction: Float
        get() = if (totalBytes > 0L) (downloadedBytes.toFloat() / totalBytes).coerceIn(0f, 1f) else 0f
}
