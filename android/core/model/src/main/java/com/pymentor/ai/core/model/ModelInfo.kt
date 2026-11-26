package com.pymentor.ai.core.model

import kotlinx.serialization.Serializable

@Serializable
enum class CompatibilityStatus(val label: String) {
    RECOMMENDED("Recommended"),
    COMPATIBLE("Compatible"),
    EXPERIMENTAL("Experimental"),
    NOT_RECOMMENDED("Not Recommended"),
    UNSUPPORTED("Unsupported")
}

@Serializable
data class ModelInfo(
    val id: String,
    val name: String,
    val family: String,
    val publisher: String,
    val description: String,
    val parameters: String,
    val quantization: String,
    val format: String,
    val size_bytes: Long,
    val estimated_ram_bytes: Long,
    val minimum_ram_bytes: Long,
    val recommended_ram_bytes: Long,
    val default_context_length: Int,
    val max_context_length: Int,
    val coding_capability_score: Int,
    val speed_expectation: String,
    val supported_backends: List<String>,
    val capabilities: List<String>,
    val license: String,
    val download_url: String,
    val sha256: String
)

@Serializable
data class ModelRecommendation(
    val model: ModelInfo,
    val status: CompatibilityStatus,
    val reason: String,
    val suggestedContextLength: Int,
    val estimatedSpeed: String,
    val memoryHeadroomRemainingBytes: Long
)
