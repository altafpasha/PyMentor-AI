package com.pymentor.ai.runtime

import kotlinx.serialization.Serializable

sealed interface EngineState {
    object Unloaded : EngineState
    object Loading : EngineState
    object Ready : EngineState
    object Generating : EngineState
    object Stopping : EngineState
    data class Error(val message: String, val throwable: Throwable? = null) : EngineState
}

@Serializable
enum class InferenceBackend {
    CPU_NEON,
    VULKAN
}

@Serializable
data class EngineConfig(
    val cpuThreads: Int = 4,
    val contextLength: Int = 2048,
    val backend: InferenceBackend = InferenceBackend.CPU_NEON
)

@Serializable
data class InferenceParams(
    val maxTokens: Int = 512,
    val temperature: Float = 0.7f,
    val topP: Float = 0.9f
)

data class TokenChunk(
    val token: String,
    val isFinished: Boolean
)

@Serializable
data class InferenceMetrics(
    val loadDurationMs: Double = 0.0,
    val timeToFirstTokenMs: Double = 0.0,
    val tokensPerSecond: Double = 0.0,
    val totalTokens: Int = 0,
    val totalDurationMs: Double = 0.0
)
