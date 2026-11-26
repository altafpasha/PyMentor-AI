package com.pymentor.ai.core.device

import android.app.ActivityManager
import android.content.Context
import android.content.pm.PackageManager
import android.os.BatteryManager
import android.os.Build
import android.os.Environment
import android.os.PowerManager
import android.os.StatFs
import com.pymentor.ai.core.model.DeviceProfile
import com.pymentor.ai.core.model.MemoryState
import com.pymentor.ai.core.model.ThermalState
import java.io.File

class HardwareScanner(private val context: Context) {

    fun scanFullProfile(): DeviceProfile {
        val memState = getMemoryState()
        val storage = getStorageInfo()
        val (vulkanSupported, vulkanVer) = checkVulkanSupport()
        val (cores, arch, isArm64, isNeon) = getCpuInfo()
        val thermal = getThermalState()
        val (batteryLevel, isCharging) = getBatteryInfo()

        val raw = DeviceProfile(
            deviceManufacturer = Build.MANUFACTURER ?: "Unknown",
            deviceModel = Build.MODEL ?: "Unknown",
            androidVersion = Build.VERSION.RELEASE ?: "Unknown",
            apiLevel = Build.VERSION.SDK_INT,
            cpuArchitecture = arch,
            cpuCores = cores,
            isArm64 = isArm64,
            isNeonSupported = isNeon,
            totalRamBytes = memState.totalRamBytes,
            availableRamBytes = memState.availableRamBytes,
            availableStorageBytes = storage.first,
            totalStorageBytes = storage.second,
            gpuName = if (vulkanSupported) "Vulkan Compatible GPU" else "Standard GPU",
            isVulkanSupported = vulkanSupported,
            vulkanVersion = vulkanVer,
            thermalState = thermal,
            batteryLevelPercent = batteryLevel,
            isCharging = isCharging
        )

        return PerformanceClassifier.enrichProfile(raw)
    }

    fun getMemoryState(): MemoryState {
        val actManager = context.getSystemService(Context.ACTIVITY_SERVICE) as? ActivityManager
        val memInfo = ActivityManager.MemoryInfo()
        actManager?.getMemoryInfo(memInfo)
        return MemoryState(
            totalRamBytes = memInfo.totalMem,
            availableRamBytes = memInfo.availMem,
            isLowMemory = memInfo.lowMemory,
            thresholdBytes = memInfo.threshold
        )
    }

    private fun getStorageInfo(): Pair<Long, Long> {
        return try {
            val stat = StatFs(Environment.getDataDirectory().path)
            val available = stat.availableBlocksLong * stat.blockSizeLong
            val total = stat.blockCountLong * stat.blockSizeLong
            Pair(available, total)
        } catch (_: Exception) {
            Pair(0L, 0L)
        }
    }

    private fun checkVulkanSupport(): Pair<Boolean, String> {
        val pm = context.packageManager
        val hasVulkan = pm.hasSystemFeature(PackageManager.FEATURE_VULKAN_HARDWARE_LEVEL, 0) ||
                pm.hasSystemFeature(PackageManager.FEATURE_VULKAN_HARDWARE_VERSION, 0x400000) // Vulkan 1.0
        val version = if (hasVulkan) "1.1+" else "None"
        return Pair(hasVulkan, version)
    }

    private fun getCpuInfo(): CpuDetails {
        val cores = Runtime.getRuntime().availableProcessors().coerceAtLeast(1)
        val arch = System.getProperty("os.arch") ?: "unknown"
        val isArm64 = arch.contains("aarch64", ignoreCase = true) || arch.contains("arm64", ignoreCase = true)
        var isNeon = isArm64 // ARM64 includes NEON by architectural mandate

        try {
            val cpuinfo = File("/proc/cpuinfo")
            if (cpuinfo.exists() && cpuinfo.canRead()) {
                val content = cpuinfo.readText()
                if (content.contains("neon", ignoreCase = true) || content.contains("asimd", ignoreCase = true)) {
                    isNeon = true
                }
            }
        } catch (_: Exception) {
            // Safe fallback
        }

        return CpuDetails(cores, arch, isArm64, isNeon)
    }

    fun getThermalState(): ThermalState {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            val powerManager = context.getSystemService(Context.POWER_SERVICE) as? PowerManager
            return when (powerManager?.currentThermalStatus) {
                PowerManager.THERMAL_STATUS_NONE -> ThermalState.NOMINAL
                PowerManager.THERMAL_STATUS_LIGHT -> ThermalState.FAIR
                PowerManager.THERMAL_STATUS_MODERATE -> ThermalState.SERIOUS
                PowerManager.THERMAL_STATUS_SEVERE -> ThermalState.CRITICAL
                PowerManager.THERMAL_STATUS_CRITICAL -> ThermalState.EMERGENCY
                PowerManager.THERMAL_STATUS_EMERGENCY -> ThermalState.EMERGENCY
                PowerManager.THERMAL_STATUS_SHUTDOWN -> ThermalState.SHUTDOWN
                else -> ThermalState.NOMINAL
            }
        }
        return ThermalState.NOMINAL
    }

    private fun getBatteryInfo(): Pair<Int, Boolean> {
        val batteryManager = context.getSystemService(Context.BATTERY_SERVICE) as? BatteryManager
        val level = batteryManager?.getIntProperty(BatteryManager.BATTERY_PROPERTY_CAPACITY) ?: -1
        val isCharging = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            batteryManager?.getIntProperty(BatteryManager.BATTERY_PROPERTY_STATUS) == BatteryManager.BATTERY_STATUS_CHARGING
        } else false
        return Pair(level, isCharging)
    }

    private data class CpuDetails(val cores: Int, val arch: String, val isArm64: Boolean, val isNeon: Boolean)
}
