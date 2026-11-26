package com.pymentor.ai.modelmanager

import com.pymentor.ai.core.model.CompatibilityStatus
import com.pymentor.ai.core.model.DeviceProfile
import com.pymentor.ai.core.model.ModelInfo
import com.pymentor.ai.core.model.PerformanceTier
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class RecommendationEngineTest {

    private val gb = 1024L * 1024L * 1024L

    private val qwen05B = ModelInfo(
        id = "qwen2.5-coder-0.5b",
        name = "Qwen 2.5 Coder 0.5B",
        family = "qwen",
        publisher = "Qwen",
        description = "Lightweight",
        parameters = "0.5B",
        quantization = "Q4_K_M",
        format = "GGUF",
        size_bytes = 390 * 1024 * 1024L,
        estimated_ram_bytes = 700 * 1024 * 1024L,
        minimum_ram_bytes = 2500 * 1024 * 1024L,
        recommended_ram_bytes = 3500 * 1024 * 1024L,
        default_context_length = 2048,
        max_context_length = 8192,
        coding_capability_score = 7,
        speed_expectation = "Fast",
        supported_backends = listOf("cpu_neon"),
        capabilities = listOf("python"),
        license = "Apache-2.0",
        download_url = "https://example.com/0.5b",
        sha256 = "abc"
    )

    private val qwen15B = ModelInfo(
        id = "qwen2.5-coder-1.5b",
        name = "Qwen 2.5 Coder 1.5B",
        family = "qwen",
        publisher = "Qwen",
        description = "Ideal Python tutor",
        parameters = "1.5B",
        quantization = "Q4_K_M",
        format = "GGUF",
        size_bytes = 980 * 1024 * 1024L,
        estimated_ram_bytes = 1600 * 1024 * 1024L,
        minimum_ram_bytes = 4500 * 1024 * 1024L,
        recommended_ram_bytes = 6000 * 1024 * 1024L,
        default_context_length = 4096,
        max_context_length = 16384,
        coding_capability_score = 9,
        speed_expectation = "Moderate-Fast",
        supported_backends = listOf("cpu_neon", "vulkan"),
        capabilities = listOf("python", "debugging"),
        license = "Apache-2.0",
        download_url = "https://example.com/1.5b",
        sha256 = "def"
    )

    private val qwen7B = ModelInfo(
        id = "qwen2.5-coder-7b",
        name = "Qwen 2.5 Coder 7B",
        family = "qwen",
        publisher = "Qwen",
        description = "Heavy model",
        parameters = "7B",
        quantization = "Q4_K_M",
        format = "GGUF",
        size_bytes = 4400 * 1024 * 1024L,
        estimated_ram_bytes = 6200 * 1024 * 1024L,
        minimum_ram_bytes = 11500 * 1024 * 1024L,
        recommended_ram_bytes = 14000 * 1024 * 1024L,
        default_context_length = 4096,
        max_context_length = 32768,
        coding_capability_score = 10,
        speed_expectation = "Heavy",
        supported_backends = listOf("cpu_neon", "vulkan"),
        capabilities = listOf("python", "advanced"),
        license = "Apache-2.0",
        download_url = "https://example.com/7b",
        sha256 = "ghi"
    )

    private fun createDevice(totalRamGb: Double, availRamGb: Double, isArm64: Boolean = true, storageGb: Double = 50.0): DeviceProfile {
        return DeviceProfile(
            deviceManufacturer = "Google",
            deviceModel = "Pixel",
            androidVersion = "15",
            apiLevel = 35,
            cpuArchitecture = "aarch64",
            cpuCores = 8,
            isArm64 = isArm64,
            isNeonSupported = true,
            totalRamBytes = (totalRamGb * gb).toLong(),
            availableRamBytes = (availRamGb * gb).toLong(),
            availableStorageBytes = (storageGb * gb).toLong(),
            totalStorageBytes = 128 * gb,
            gpuName = "Mali-G715",
            isVulkanSupported = true,
            performanceTier = PerformanceTier.HIGH
        )
    }

    @Test
    fun `test 4GB device recommends 0_5B and flags 7B as unsupported`() {
        val device = createDevice(totalRamGb = 4.0, availRamGb = 3.5)
        val rec05 = RecommendationEngine.evaluate(device, qwen05B)
        val rec7 = RecommendationEngine.evaluate(device, qwen7B)

        // 4GB RAM has safe headroom = 3.5GB - 2.5GB OS reserve = 1.0GB
        // 0.5B requires ~700MB, leaving ~324MB headroom (supported as Experimental or Compatible)
        assertTrue(
            rec05.status == CompatibilityStatus.RECOMMENDED ||
            rec05.status == CompatibilityStatus.COMPATIBLE ||
            rec05.status == CompatibilityStatus.EXPERIMENTAL
        )
        assertEquals(CompatibilityStatus.UNSUPPORTED, rec7.status)
    }

    @Test
    fun `test 8GB device recommends 1_5B with high coding score`() {
        val device = createDevice(totalRamGb = 8.0, availRamGb = 5.5)
        val rec15 = RecommendationEngine.evaluate(device, qwen15B)

        // 5.5GB avail - 2.5GB OS reserve = 3.0GB headroom
        // 1.5B requires 1.6GB -> 1.4GB remaining headroom (>800MB) -> RECOMMENDED
        assertEquals(CompatibilityStatus.RECOMMENDED, rec15.status)
        assertTrue(rec15.reason.contains("Optimal choice"))
    }

    @Test
    fun `test device with insufficient storage marks model as unsupported`() {
        val device = createDevice(totalRamGb = 8.0, availRamGb = 5.5, storageGb = 0.5)
        val rec15 = RecommendationEngine.evaluate(device, qwen15B)

        assertEquals(CompatibilityStatus.UNSUPPORTED, rec15.status)
        assertTrue(rec15.reason.contains("Insufficient disk space"))
    }
}
