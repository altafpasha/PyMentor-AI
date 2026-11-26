package com.pymentor.ai.core.device

import com.pymentor.ai.core.model.PerformanceTier
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class PerformanceClassifierTest {

    private val gb = 1024L * 1024L * 1024L

    @Test
    fun `test classify low-end device without ARM64 produces ENTRY tier`() {
        val (tier, explanation) = PerformanceClassifier.classify(
            totalRamBytes = 2 * gb,
            cpuCores = 4,
            isArm64 = false,
            isNeon = false,
            isVulkanSupported = false,
            availableStorageBytes = 10 * gb
        )
        assertEquals(PerformanceTier.ENTRY, tier)
        assertTrue(explanation.contains("limited RAM"))
    }

    @Test
    fun `test classify mid-range device with 6GB RAM produces MEDIUM tier`() {
        val (tier, explanation) = PerformanceClassifier.classify(
            totalRamBytes = 6 * gb,
            cpuCores = 8,
            isArm64 = true,
            isNeon = true,
            isVulkanSupported = true,
            availableStorageBytes = 32 * gb
        )
        assertEquals(PerformanceTier.MEDIUM, tier)
        assertTrue(explanation.contains("Balanced mid-range setup"))
    }

    @Test
    fun `test classify high-end device with 8GB RAM produces HIGH tier`() {
        val (tier, explanation) = PerformanceClassifier.classify(
            totalRamBytes = 8 * gb,
            cpuCores = 8,
            isArm64 = true,
            isNeon = true,
            isVulkanSupported = true,
            availableStorageBytes = 64 * gb
        )
        assertEquals(PerformanceTier.HIGH, tier)
        assertTrue(explanation.contains("High-performance device"))
    }

    @Test
    fun `test classify enthusiast device with 12GB RAM and Vulkan produces ENTHUSIAST tier`() {
        val (tier, explanation) = PerformanceClassifier.classify(
            totalRamBytes = 12 * gb,
            cpuCores = 8,
            isArm64 = true,
            isNeon = true,
            isVulkanSupported = true,
            availableStorageBytes = 128 * gb
        )
        assertEquals(PerformanceTier.ENTHUSIAST, tier)
        assertTrue(explanation.contains("Flagship silicon detected"))
    }

    @Test
    fun `test classify 4GB RAM device produces LOW tier`() {
        val (tier, explanation) = PerformanceClassifier.classify(
            totalRamBytes = 4 * gb,
            cpuCores = 8,
            isArm64 = true,
            isNeon = true,
            isVulkanSupported = true,
            availableStorageBytes = 20 * gb
        )
        assertEquals(PerformanceTier.LOW, tier)
        assertTrue(explanation.contains("Entry-to-mid setup"))
    }
}
