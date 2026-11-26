package com.pymentor.ai.core.model

import kotlinx.serialization.Serializable

@Serializable
enum class PerformanceTier(val label: String, val description: String) {
    ENTRY("Entry", "Capable of basic Python tasks and lightweight code generation."),
    LOW("Low", "Suitable for 0.5B - 1B models and interactive coding exercises."),
    MEDIUM("Medium", "Suitable for 1B - 3B quantized models with solid tutoring speed."),
    HIGH("High", "Capable of running 3B - 7B models with fast inference and deep reasoning."),
    ENTHUSIAST("Enthusiast", "Top-tier mobile silicon; handles 7B+ models and heavy local workloads.")
}

@Serializable
enum class ThermalState(val label: String) {
    NOMINAL("Nominal (Cool)"),
    FAIR("Fair"),
    SERIOUS("Serious (Warm)"),
    CRITICAL("Critical (Hot)"),
    EMERGENCY("Emergency"),
    SHUTDOWN("Shutdown"),
    UNKNOWN("Unknown")
}

@Serializable
data class MemoryState(
    val totalRamBytes: Long,
    val availableRamBytes: Long,
    val isLowMemory: Boolean,
    val thresholdBytes: Long
) {
    val usedRamBytes: Long get() = (totalRamBytes - availableRamBytes).coerceAtLeast(0)
    val usagePercentage: Float get() = if (totalRamBytes > 0) (usedRamBytes.toFloat() / totalRamBytes.toFloat()) else 0f
}

@Serializable
data class DeviceProfile(
    val deviceManufacturer: String,
    val deviceModel: String,
    val androidVersion: String,
    val apiLevel: Int,
    val cpuArchitecture: String,
    val cpuCores: Int,
    val cpuFrequencyMhz: Long = 0,
    val isArm64: Boolean,
    val isNeonSupported: Boolean,
    val totalRamBytes: Long,
    val availableRamBytes: Long,
    val availableStorageBytes: Long,
    val totalStorageBytes: Long,
    val gpuName: String,
    val isVulkanSupported: Boolean,
    val vulkanVersion: String = "None",
    val thermalState: ThermalState = ThermalState.NOMINAL,
    val batteryLevelPercent: Int = -1,
    val isCharging: Boolean = false,
    val performanceTier: PerformanceTier = PerformanceTier.ENTRY,
    val tierExplanation: String = ""
) {
    val safeModelMemoryHeadroomBytes: Long
        get() {
            // availableRamBytes already excludes kernel/OS base; reserve 30% (512MB..1.2GB) for UI + Python runtime
            val minReserve = 512L * 1024L * 1024L
            val maxReserve = 1200L * 1024L * 1024L
            val dynamicReserve = (availableRamBytes * 0.30).toLong().coerceIn(minReserve, maxReserve)
            return (availableRamBytes - dynamicReserve).coerceAtLeast(0L)
        }
}
