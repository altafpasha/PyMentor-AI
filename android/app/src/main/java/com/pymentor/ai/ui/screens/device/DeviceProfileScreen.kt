package com.pymentor.ai.ui.screens.device

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.pymentor.ai.core.common.Formatters
import com.pymentor.ai.core.model.DeviceProfile
import com.pymentor.ai.core.model.PerformanceTier
import com.pymentor.ai.ui.components.*
import com.pymentor.ai.ui.theme.*

@Composable
fun DeviceProfileScreen(
    profile: DeviceProfile,
    onBackClick: (() -> Unit)? = null
) {
    val tierColor = when (profile.performanceTier) {
        PerformanceTier.ENTHUSIAST -> PySignalOrange
        PerformanceTier.HIGH -> PyStatusSuccess
        PerformanceTier.MEDIUM -> PySoftAmber
        PerformanceTier.LOW -> PyStatusWarning
        PerformanceTier.ENTRY -> PyTextMuted
    }

    val usedRam = (profile.totalRamBytes - profile.availableRamBytes).coerceAtLeast(0)
    val ramProgress = if (profile.totalRamBytes > 0) usedRam.toFloat() / profile.totalRamBytes.toFloat() else 0f

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(PyBackground)
            .padding(16.dp)
            .verticalScroll(rememberScrollState()),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column {
                Text(
                    text = "HARDWARE PROFILER",
                    style = PyTypography.headlineMedium,
                    color = PyTextPrimary
                )
                Text(
                    text = "${profile.deviceManufacturer.uppercase()} ${profile.deviceModel.uppercase()}",
                    style = PyTypography.labelSmall,
                    color = PyTextSecondary
                )
            }
            PyBadge(
                text = "TIER: ${profile.performanceTier.label}",
                color = tierColor
            )
        }

        InstrumentCard(
            sectionNumber = "01",
            sectionTitle = "CLASSIFICATION",
            statusDotColor = tierColor
        ) {
            Text(
                text = profile.tierExplanation,
                style = PyTypography.bodyMedium,
                color = PyTextPrimary
            )
        }

        InstrumentCard(
            sectionNumber = "02",
            sectionTitle = "MEMORY TELEMETRY",
            statusDotColor = PySignalOrange
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                DotRing(
                    progress = ramProgress,
                    centerValue = "${(ramProgress * 100).toInt()}%",
                    centerLabel = "RAM USED"
                )
                Spacer(modifier = Modifier.width(16.dp))
                Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    InfoRow(Icons.Default.Memory, "TOTAL RAM", Formatters.formatBytes(profile.totalRamBytes))
                    InfoRow(Icons.Default.CheckCircle, "AVAILABLE", Formatters.formatBytes(profile.availableRamBytes))
                    InfoRow(Icons.Default.Shield, "SAFE HEADROOM", Formatters.formatBytes(profile.safeModelMemoryHeadroomBytes))
                }
            }
        }

        InstrumentCard(
            sectionNumber = "03",
            sectionTitle = "COMPUTE & SILICON",
            statusDotColor = if (profile.isNeonSupported) PyStatusSuccess else PyTextMuted
        ) {
            InfoRow(Icons.Default.DeveloperBoard, "CPU CORES", "${profile.cpuCores} CORES (${profile.cpuArchitecture})")
            HorizontalDivider(modifier = Modifier.padding(vertical = 8.dp), color = PySurfaceBorderSubtle)
            InfoRow(Icons.Default.Bolt, "ARM64 / NEON", if (profile.isNeonSupported) "ACCELERATED" else "UNAVAILABLE")
            HorizontalDivider(modifier = Modifier.padding(vertical = 8.dp), color = PySurfaceBorderSubtle)
            InfoRow(Icons.Default.VideogameAsset, "GPU", profile.gpuName)
            HorizontalDivider(modifier = Modifier.padding(vertical = 8.dp), color = PySurfaceBorderSubtle)
            InfoRow(Icons.Default.Layers, "VULKAN API", if (profile.isVulkanSupported) "SUPPORTED (${profile.vulkanVersion})" else "CPU FALLBACK")
        }

        InstrumentCard(
            sectionNumber = "04",
            sectionTitle = "STORAGE & THERMALS",
            statusDotColor = PyStatusInfo
        ) {
            val storageUsedFrac = if (profile.totalStorageBytes > 0) {
                ((profile.totalStorageBytes - profile.availableStorageBytes).toFloat() / profile.totalStorageBytes.toFloat()).coerceIn(0f, 1f)
            } else 0f
            DotGrid(fillFraction = storageUsedFrac, columns = 12, rows = 2)
            Spacer(modifier = Modifier.height(10.dp))
            InfoRow(Icons.Default.Storage, "FREE STORAGE", Formatters.formatBytes(profile.availableStorageBytes))
            HorizontalDivider(modifier = Modifier.padding(vertical = 8.dp), color = PySurfaceBorderSubtle)
            InfoRow(Icons.Default.Thermostat, "THERMAL STATE", profile.thermalState.label.uppercase())
        }
    }
}

@Composable
private fun InfoRow(
    icon: ImageVector,
    label: String,
    value: String
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Icon(icon, contentDescription = null, tint = PyTextMuted, modifier = Modifier.size(16.dp))
            Spacer(modifier = Modifier.width(8.dp))
            Text(
                text = label,
                fontFamily = FontFamily.Monospace,
                fontSize = 10.sp,
                color = PyTextSecondary
            )
        }
        Text(
            text = value,
            fontFamily = FontFamily.Monospace,
            fontSize = 11.sp,
            color = PyTextPrimary
        )
    }
}
