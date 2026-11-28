package com.pymentor.ai.ui.screens.models

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.pymentor.ai.core.common.Formatters
import com.pymentor.ai.ui.components.PyBadge
import com.pymentor.ai.ui.components.PyButton
import com.pymentor.ai.ui.theme.*
import com.pymentor.ai.voice.api.VoiceModelDownloadProgress
import com.pymentor.ai.voice.api.VoiceModelInstallStatus
import com.pymentor.ai.voice.api.VoiceModelSpec
import com.pymentor.ai.voice.api.VoiceModelType
import com.pymentor.ai.voice.models.VoiceModelCatalog
import com.pymentor.ai.voice.models.VoiceModelDownloadManager

@Composable
fun VoiceModelsScreen(
    downloadManager: VoiceModelDownloadManager,
    activeSttModelId: String,
    activeTtsModelId: String,
    availableStorageBytes: Long,
    onBack: () -> Unit,
    onDownload: (VoiceModelSpec) -> Unit,
    onPause: (String) -> Unit,
    onCancel: (String) -> Unit,
    onDelete: (String) -> Unit,
    onActivateStt: (VoiceModelSpec) -> Unit,
    onActivateTts: (VoiceModelSpec) -> Unit,
    modifier: Modifier = Modifier
) {
    BackHandler(enabled = true) { onBack() }

    Column(
        modifier = modifier
            .fillMaxSize()
            .background(PyBackground)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .background(PyBackgroundSecondary)
                .border(1.dp, PySurfaceBorderSubtle)
                .padding(horizontal = 8.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            IconButton(onClick = onBack, modifier = Modifier.size(48.dp)) {
                Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back", tint = PyTextPrimary)
            }
            Column(modifier = Modifier.weight(1f)) {
                Text(text = "VOICE MODELS", style = PyTypography.headlineMedium, color = PyTextPrimary)
                Text(
                    text = "Offline STT & Neural TTS • Free: ${Formatters.formatBytes(availableStorageBytes)}",
                    style = PyTypography.labelSmall,
                    color = PyTextSecondary
                )
            }
        }

        LazyColumn(
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth()
                .padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            item {
                Text(
                    text = "SPEECH RECOGNITION (STT)",
                    style = PySectionHeaderStyle,
                    color = PySignalOrange
                )
            }
            items(VoiceModelCatalog.sttModels, key = { it.id }) { spec ->
                val progress by downloadManager.getProgress(spec.id).collectAsState()
                VoiceModelCard(
                    spec = spec,
                    progress = progress,
                    isActive = spec.id == activeSttModelId,
                    onDownload = { onDownload(spec) },
                    onPause = { onPause(spec.id) },
                    onCancel = { onCancel(spec.id) },
                    onDelete = { onDelete(spec.id) },
                    onActivate = { onActivateStt(spec) }
                )
            }

            item {
                Spacer(modifier = Modifier.height(6.dp))
                Text(
                    text = "SPEECH GENERATION (TTS)",
                    style = PySectionHeaderStyle,
                    color = PySignalOrange
                )
            }
            items(VoiceModelCatalog.ttsModels, key = { it.id }) { spec ->
                val progress by downloadManager.getProgress(spec.id).collectAsState()
                VoiceModelCard(
                    spec = spec,
                    progress = progress,
                    isActive = spec.id == activeTtsModelId,
                    onDownload = { onDownload(spec) },
                    onPause = { onPause(spec.id) },
                    onCancel = { onCancel(spec.id) },
                    onDelete = { onDelete(spec.id) },
                    onActivate = { onActivateTts(spec) }
                )
            }

            item { Spacer(modifier = Modifier.height(12.dp)) }
        }
    }
}

@Composable
private fun VoiceModelCard(
    spec: VoiceModelSpec,
    progress: VoiceModelDownloadProgress,
    isActive: Boolean,
    onDownload: () -> Unit,
    onPause: () -> Unit,
    onCancel: () -> Unit,
    onDelete: () -> Unit,
    onActivate: () -> Unit
) {
    val isInstalled = progress.status == VoiceModelInstallStatus.INSTALLED
    val isBusy = progress.status == VoiceModelInstallStatus.CONNECTING ||
        progress.status == VoiceModelInstallStatus.DOWNLOADING ||
        progress.status == VoiceModelInstallStatus.EXTRACTING

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(12.dp))
            .background(PyCardBackground)
            .border(
                1.dp,
                if (isActive && isInstalled) PySignalOrange else PySurfaceBorder,
                RoundedCornerShape(12.dp)
            )
            .padding(14.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(text = spec.name, style = PyTypography.titleMedium, color = PyTextPrimary)
                Text(
                    text = "${spec.type.name} • ${spec.language.uppercase()} • ${spec.license}",
                    fontFamily = FontFamily.Monospace,
                    fontSize = 11.sp,
                    color = PyTextSecondary
                )
            }
            if (isActive && isInstalled) {
                PyBadge(text = "READY • ACTIVE", color = PySignalOrange)
            } else if (isInstalled) {
                PyBadge(text = "READY", color = PyStatusSuccess)
            } else if (spec.verificationStatus == "VERIFIED") {
                PyBadge(text = "VERIFIED", color = PyStatusInfo)
            }
        }

        Text(text = spec.description, style = PyTypography.bodyMedium, color = PyTextSecondary)
        Text(
            text = "Source: ${spec.repository} • v${spec.version}",
            fontFamily = FontFamily.Monospace,
            fontSize = 10.sp,
            color = PyTextMuted
        )

        if (progress.componentStatuses.isNotEmpty() && (isInstalled || progress.status == VoiceModelInstallStatus.FAILED)) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(8.dp))
                    .background(PyBackgroundSecondary)
                    .border(1.dp, PySurfaceBorderSubtle, RoundedCornerShape(8.dp))
                    .padding(8.dp),
                verticalArrangement = Arrangement.spacedBy(2.dp)
            ) {
                progress.componentStatuses.forEach { comp ->
                    Text(
                        text = "${if (comp.present) "✓" else "✗"} ${comp.name}",
                        fontFamily = FontFamily.Monospace,
                        fontSize = 10.sp,
                        color = if (comp.present) PyStatusSuccess else PyStatusError
                    )
                }
            }
        }

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Text(
                text = "Download: ${Formatters.formatBytes(spec.downloadSizeBytes)}",
                fontFamily = FontFamily.Monospace,
                fontSize = 11.sp,
                color = PyTextMuted
            )
            Text(
                text = if (isInstalled && progress.installedSizeBytes > 0L) {
                    "Installed: ${Formatters.formatBytes(progress.installedSizeBytes)}"
                } else {
                    "Quality: ${spec.qualityLabel}"
                },
                fontFamily = FontFamily.Monospace,
                fontSize = 11.sp,
                color = if (isInstalled) PyStatusSuccess else PyTextMuted
            )
        }

        if (isBusy || progress.status == VoiceModelInstallStatus.PAUSED) {
            LinearProgressIndicator(
                progress = { progress.progressFraction },
                modifier = Modifier
                    .fillMaxWidth()
                    .height(6.dp)
                    .clip(RoundedCornerShape(3.dp)),
                color = PySignalOrange,
                trackColor = PyCardElevated
            )
            val statusText = when (progress.status) {
                VoiceModelInstallStatus.CONNECTING -> "Connecting..."
                VoiceModelInstallStatus.EXTRACTING -> "Extracting & verifying..."
                VoiceModelInstallStatus.PAUSED -> "Paused (${(progress.progressFraction * 100).toInt()}%)"
                else -> "${(progress.progressFraction * 100).toInt()}% • ${Formatters.formatBytes(progress.speedBytesPerSec)}/s"
            }
            Text(
                text = statusText,
                fontFamily = FontFamily.Monospace,
                fontSize = 11.sp,
                color = PySignalOrange
            )
        }

        if (progress.status == VoiceModelInstallStatus.FAILED && !progress.errorMessage.isNullOrBlank()) {
            val tag = if (progress.isPermanentFailure) "Permanent error" else "Temporary error (retryable)"
            Text(
                text = "[$tag] ${progress.errorMessage!!}",
                style = PyTypography.bodyMedium,
                color = PyStatusError
            )
        }

        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            when (progress.status) {
                VoiceModelInstallStatus.NOT_INSTALLED -> {
                    PyButton(
                        text = "Download",
                        onClick = onDownload,
                        isPrimary = true,
                        modifier = Modifier.weight(1f)
                    )
                }
                VoiceModelInstallStatus.FAILED -> {
                    PyButton(
                        text = "Retry",
                        onClick = onDownload,
                        isPrimary = true,
                        modifier = Modifier.weight(1f)
                    )
                    PyButton(
                        text = "Cancel",
                        onClick = onCancel,
                        isPrimary = false,
                        modifier = Modifier.weight(1f)
                    )
                }
                VoiceModelInstallStatus.CONNECTING,
                VoiceModelInstallStatus.DOWNLOADING -> {
                    PyButton(
                        text = "Pause",
                        onClick = onPause,
                        isPrimary = false,
                        modifier = Modifier.weight(1f)
                    )
                    PyButton(
                        text = "Cancel",
                        onClick = onCancel,
                        isPrimary = false,
                        modifier = Modifier.weight(1f)
                    )
                }
                VoiceModelInstallStatus.EXTRACTING -> {
                    PyButton(
                        text = "Installing...",
                        onClick = {},
                        isPrimary = false,
                        enabled = false,
                        modifier = Modifier.weight(1f)
                    )
                }
                VoiceModelInstallStatus.PAUSED -> {
                    PyButton(
                        text = "Resume",
                        onClick = onDownload,
                        isPrimary = true,
                        modifier = Modifier.weight(1f)
                    )
                    PyButton(
                        text = "Cancel",
                        onClick = onCancel,
                        isPrimary = false,
                        modifier = Modifier.weight(1f)
                    )
                }
                VoiceModelInstallStatus.INSTALLED -> {
                    if (!isActive) {
                        PyButton(
                            text = "Activate",
                            onClick = onActivate,
                            isPrimary = true,
                            modifier = Modifier.weight(1f)
                        )
                    } else {
                        PyButton(
                            text = "Active",
                            onClick = {},
                            isPrimary = false,
                            enabled = false,
                            modifier = Modifier.weight(1f)
                        )
                    }
                    PyButton(
                        text = "Delete",
                        onClick = onDelete,
                        isPrimary = false,
                        modifier = Modifier.weight(1f)
                    )
                }
            }
        }
    }
}
