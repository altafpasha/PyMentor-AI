package com.pymentor.ai.core.device

import com.pymentor.ai.core.model.DeviceProfile
import com.pymentor.ai.core.model.PerformanceTier

object PerformanceClassifier {

    /**
     * Computes an explainable performance tier based on hardware capabilities.
     * Considers: RAM, CPU cores, ARM64, NEON, Vulkan, and Storage.
     * Never relies solely on RAM.
     */
    fun classify(
        totalRamBytes: Long,
        cpuCores: Int,
        isArm64: Boolean,
        isNeon: Boolean,
        isVulkanSupported: Boolean,
        availableStorageBytes: Long
    ): Pair<PerformanceTier, String> {
        val ramGb = totalRamBytes.toDouble() / (1024.0 * 1024.0 * 1024.0)
        val storageGb = availableStorageBytes.toDouble() / (1024.0 * 1024.0 * 1024.0)

        // Non-ARM64 or severely constrained systems
        if (!isArm64 || cpuCores < 4 || ramGb < 3.0) {
            return Pair(
                PerformanceTier.ENTRY,
                "Device has limited RAM (${String.format("%.1f", ramGb)} GB) or fewer than 4 CPU cores. Suitable for standard Python execution and lightweight 0.5B models."
            )
        }

        // Enthusiast tier: 12GB+ RAM, 8+ cores, ARM64, NEON, Vulkan, ample storage
        if (ramGb >= 11.5 && cpuCores >= 8 && isNeon && isVulkanSupported && storageGb >= 15.0) {
            return Pair(
                PerformanceTier.ENTHUSIAST,
                "Flagship silicon detected (${String.format("%.1f", ramGb)} GB RAM, $cpuCores cores with NEON & Vulkan). Excellent for running 7B+ quantized models with rapid token generation."
            )
        }

        // High tier: 7.5GB+ RAM, 8 cores, ARM64, NEON
        if (ramGb >= 7.5 && cpuCores >= 8 && isNeon) {
            val vulkanNote = if (isVulkanSupported) " with Vulkan acceleration enabled" else " (CPU NEON optimized)"
            return Pair(
                PerformanceTier.HIGH,
                "High-performance device (${String.format("%.1f", ramGb)} GB RAM, $cpuCores cores$vulkanNote). Capable of running 3B to 7B models smoothly."
            )
        }

        // Medium tier: 5.5GB+ RAM, 6+ cores, ARM64
        if (ramGb >= 5.5 && cpuCores >= 6) {
            return Pair(
                PerformanceTier.MEDIUM,
                "Balanced mid-range setup (${String.format("%.1f", ramGb)} GB RAM, $cpuCores cores). Optimized for 1.5B to 3B coding models."
            )
        }

        // Low tier: 3.5GB - 5.5GB RAM or 4-6 cores
        return Pair(
            PerformanceTier.LOW,
            "Entry-to-mid setup (${String.format("%.1f", ramGb)} GB RAM, $cpuCores cores). Optimized for compact 0.5B to 1.1B models."
        )
    }

    fun enrichProfile(rawProfile: DeviceProfile): DeviceProfile {
        val (tier, explanation) = classify(
            totalRamBytes = rawProfile.totalRamBytes,
            cpuCores = rawProfile.cpuCores,
            isArm64 = rawProfile.isArm64,
            isNeon = rawProfile.isNeonSupported,
            isVulkanSupported = rawProfile.isVulkanSupported,
            availableStorageBytes = rawProfile.availableStorageBytes
        )
        return rawProfile.copy(
            performanceTier = tier,
            tierExplanation = explanation
        )
    }
}
