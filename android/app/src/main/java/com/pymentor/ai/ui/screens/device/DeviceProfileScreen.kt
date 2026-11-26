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
import androidx.compose.ui.unit.dp
import com.pymentor.ai.core.common.Formatters
import com.pymentor.ai.core.model.DeviceProfile
import com.pymentor.ai.core.model.PerformanceTier
import com.pymentor.ai.ui.components.PyBadge
import com.pymentor.ai.ui.components.PyCard
import com.pymentor.ai.ui.components.PyProgressBar
import com.pymentor.ai.ui.theme.*

@Composable
fun DeviceProfileScreen(
    profile: DeviceProfile,
    onBackClick: (() -> Unit)? = null
) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(PyBackground)
            .padding(16.dp)
            .verticalScroll(rememberScrollState())
    ) {
        // Header
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column {
                Text(
                    text = "Hardware Profiler",
                    style = PyTypography.headlineMedium,
                    color = PyTextPrimary
                )
                Text(
                    text = "Local device diagnostic & AI suitability",
                    style = PyTypography.bodyMedium,
                    color = PyTextSecondary
                )
            }
            val tierColor = when (profile.performanceTier) {
                PerformanceTier.ENTHUSIAST -> PyAccentPurple
                PerformanceTier.HIGH -> PyAccentGreen
                PerformanceTier.MEDIUM -> PyAccentBlue
                PerformanceTier.LOW -> PyAccentAmber
                PerformanceTier.ENTRY -> PyTextMuted
            }
            PyBadge(
                text = profile.performanceTier.label.uppercase(),
                color = tierColor
            )
        }

        Spacer(modifier = Modifier.height(16.dp))

        // Device Explanation Banner
        PyCard(modifier = Modifier.fillMaxWidth(), borderColor = PyAccentBlue.copy(alpha = 0.3f)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(Icons.Default.Speed, contentDescription = null, tint = PyAccentBlue)
                Spacer(modifier = Modifier.width(10.dp))
                Text(
                    text = "Tier: ${profile.performanceTier.label}",
                    style = PyTypography.titleMedium,
                    color = PyTextPrimary
                )
            }
            Spacer(modifier = Modifier.height(6.dp))
            Text(
                text = profile.tierExplanation,
                style = PyTypography.bodyMedium,
                color = PyTextSecondary
            )
        }

        Spacer(modifier = Modifier.height(16.dp))

        // Memory (RAM) Analysis
        val usedRam = (profile.totalRamBytes - profile.availableRamBytes).coerceAtLeast(0)
        val ramProgress = if (profile.totalRamBytes > 0) usedRam.toFloat() / profile.totalRamBytes.toFloat() else 0f
        PyCard(modifier = Modifier.fillMaxWidth()) {
            InfoRow(
                icon = Icons.Default.Memory,
                label = "Total RAM",
                value = Formatters.formatBytes(profile.totalRamBytes)
            )
            Spacer(modifier = Modifier.height(6.dp))
            PyProgressBar(progress = ramProgress)
            Spacer(modifier = Modifier.height(6.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Text(
                    text = "Available: ${Formatters.formatBytes(profile.availableRamBytes)}",
                    style = PyTypography.labelSmall,
                    color = PyTextSecondary
                )
                Text(
                    text = "Safe Model Headroom: ${Formatters.formatBytes(profile.safeModelMemoryHeadroomBytes)}",
                    style = PyTypography.labelSmall,
                    color = PyAccentGreen
                )
            }
        }

        Spacer(modifier = Modifier.height(12.dp))

        // CPU & Architecture
        PyCard(modifier = Modifier.fillMaxWidth()) {
            InfoRow(
                icon = Icons.Default.DeveloperBoard,
                label = "CPU Cores",
                value = "${profile.cpuCores} Cores (${profile.cpuArchitecture})"
            )
            Divider(modifier = Modifier.padding(vertical = 8.dp), color = PyBorderSubtle)
            InfoRow(
                icon = Icons.Default.Bolt,
                label = "ARM64 / NEON SIMD",
                value = if (profile.isNeonSupported) "Supported (Accelerated)" else "Unavailable"
            )
        }

        Spacer(modifier = Modifier.height(12.dp))

        // GPU & Vulkan
        PyCard(modifier = Modifier.fillMaxWidth()) {
            InfoRow(
                icon = Icons.Default.VideogameAsset,
                label = "Graphics / GPU",
                value = profile.gpuName
            )
            Divider(modifier = Modifier.padding(vertical = 8.dp), color = PyBorderSubtle)
            InfoRow(
                icon = Icons.Default.CheckCircle,
                label = "Vulkan API",
                value = if (profile.isVulkanSupported) "Supported (${profile.vulkanVersion})" else "Disabled (CPU Fallback)"
            )
        }

        Spacer(modifier = Modifier.height(12.dp))

        // Storage & Thermals
        PyCard(modifier = Modifier.fillMaxWidth()) {
            InfoRow(
                icon = Icons.Default.Storage,
                label = "Available Storage",
                value = "${Formatters.formatBytes(profile.availableStorageBytes)} free"
            )
            Divider(modifier = Modifier.padding(vertical = 8.dp), color = PyBorderSubtle)
            InfoRow(
                icon = Icons.Default.Thermostat,
                label = "Thermal Status",
                value = profile.thermalState.label
            )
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
            Icon(icon, contentDescription = null, tint = PyTextSecondary, modifier = Modifier.size(18.dp))
            Spacer(modifier = Modifier.width(8.dp))
            Text(text = label, style = PyTypography.bodyMedium, color = PyTextSecondary)
        }
        Text(text = value, style = PyTypography.titleMedium, color = PyTextPrimary)
    }
}
