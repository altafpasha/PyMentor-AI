package com.pymentor.ai.modelmanager

import com.pymentor.ai.core.common.Formatters
import com.pymentor.ai.core.model.CompatibilityStatus
import com.pymentor.ai.core.model.DeviceProfile
import com.pymentor.ai.core.model.ModelInfo
import com.pymentor.ai.core.model.ModelRecommendation

object RecommendationEngine {

    /**
     * Evaluates a model against a device's hardware profile.
     * Enforces strict OS memory headroom (minimum 2.5GB reserved).
     */
    fun evaluate(profile: DeviceProfile, model: ModelInfo): ModelRecommendation {
        val safeHeadroom = profile.safeModelMemoryHeadroomBytes
        val storageRemaining = profile.availableStorageBytes - (model.size_bytes * 1.3).toLong()

        // Hard checks: Storage and Architecture
        if (storageRemaining < 0) {
            return ModelRecommendation(
                model = model,
                status = CompatibilityStatus.UNSUPPORTED,
                reason = "Insufficient disk space. Requires at least ${Formatters.formatBytes((model.size_bytes * 1.3).toLong())}.",
                suggestedContextLength = model.default_context_length,
                estimatedSpeed = "N/A",
                memoryHeadroomRemainingBytes = 0L
            )
        }

        if (!profile.isArm64) {
            return ModelRecommendation(
                model = model,
                status = CompatibilityStatus.UNSUPPORTED,
                reason = "Device CPU is not 64-bit (ARM64 required for mobile LLM inference).",
                suggestedContextLength = model.default_context_length,
                estimatedSpeed = "N/A",
                memoryHeadroomRemainingBytes = 0L
            )
        }

        // Severe RAM limitation: Model RAM exceeds total device RAM or exceeds safe headroom by large margin
        if (model.estimated_ram_bytes > profile.totalRamBytes || model.minimum_ram_bytes > profile.totalRamBytes) {
            return ModelRecommendation(
                model = model,
                status = CompatibilityStatus.UNSUPPORTED,
                reason = "Requires at least ${Formatters.formatBytes(model.minimum_ram_bytes)} RAM. Device has ${Formatters.formatBytes(profile.totalRamBytes)}.",
                suggestedContextLength = model.default_context_length,
                estimatedSpeed = "Unsupported",
                memoryHeadroomRemainingBytes = 0L
            )
        }

        val remainingAfterModel = safeHeadroom - model.estimated_ram_bytes

        // High memory pressure / Tight margin
        if (remainingAfterModel < 0) {
            return ModelRecommendation(
                model = model,
                status = CompatibilityStatus.NOT_RECOMMENDED,
                reason = "Model memory (${Formatters.formatBytes(model.estimated_ram_bytes)}) exceeds safe available headroom. May cause Android to kill the app.",
                suggestedContextLength = 1024,
                estimatedSpeed = "Slow (high risk of swapping)",
                memoryHeadroomRemainingBytes = 0L
            )
        }

        // Recommend ideal sweet spot model based on coding capability and comfortable headroom
        val isSweetSpot = remainingAfterModel >= 800L * 1024L * 1024L && model.coding_capability_score >= 8
        val status = if (isSweetSpot) {
            CompatibilityStatus.RECOMMENDED
        } else if (remainingAfterModel >= 400L * 1024L * 1024L) {
            CompatibilityStatus.COMPATIBLE
        } else {
            CompatibilityStatus.EXPERIMENTAL
        }

        val speed = if (model.supported_backends.contains("vulkan") && profile.isVulkanSupported) {
            "${model.speed_expectation} [GPU Accelerated]"
        } else {
            "${model.speed_expectation} [NEON CPU]"
        }

        val reason = when (status) {
            CompatibilityStatus.RECOMMENDED -> "Optimal choice for your hardware. Excellent balance of coding accuracy and fast generation with ${Formatters.formatBytes(remainingAfterModel)} headroom."
            CompatibilityStatus.COMPATIBLE -> "Fully compatible with stable inference. Leaves ${Formatters.formatBytes(remainingAfterModel)} memory headroom."
            CompatibilityStatus.EXPERIMENTAL -> "Runs with tighter margins. Recommend keeping context window to ${model.default_context_length} tokens."
            else -> ""
        }

        return ModelRecommendation(
            model = model,
            status = status,
            reason = reason,
            suggestedContextLength = model.default_context_length,
            estimatedSpeed = speed,
            memoryHeadroomRemainingBytes = remainingAfterModel
        )
    }

    fun rankRecommendations(
        profile: DeviceProfile,
        models: List<ModelInfo>
    ): List<ModelRecommendation> {
        return models.map { evaluate(profile, it) }
            .sortedWith(
                compareBy<ModelRecommendation> {
                    when (it.status) {
                        CompatibilityStatus.RECOMMENDED -> 0
                        CompatibilityStatus.COMPATIBLE -> 1
                        CompatibilityStatus.EXPERIMENTAL -> 2
                        CompatibilityStatus.NOT_RECOMMENDED -> 3
                        CompatibilityStatus.UNSUPPORTED -> 4
                    }
                }.thenByDescending { it.model.coding_capability_score }
            )
    }
}
