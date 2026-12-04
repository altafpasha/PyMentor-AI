package com.pymentor.ai.ui.screens.models

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.pymentor.ai.core.common.Formatters
import com.pymentor.ai.core.model.CompatibilityStatus
import com.pymentor.ai.core.model.ModelInfo
import com.pymentor.ai.core.model.ModelRecommendation
import com.pymentor.ai.modelmanager.DownloadProgress
import com.pymentor.ai.modelmanager.DownloadStatus
import com.pymentor.ai.ui.components.*
import com.pymentor.ai.ui.theme.*

@Composable
fun ModelCatalogScreen(
    recommendations: List<ModelRecommendation>,
    downloadProgressMap: Map<String, DownloadProgress> = emptyMap(),
    installedModelIds: Set<String> = emptySet(),
    activeModelId: String? = null,
    onDownloadClick: (ModelInfo) -> Unit,
    onPauseClick: (String) -> Unit = {},
    onLoadClick: (ModelInfo) -> Unit = {},
    modifier: Modifier = Modifier
) {
    Column(
        modifier = modifier
            .fillMaxSize()
            .background(PyBackground)
            .padding(16.dp)
    ) {
        Text(
            text = "LOCAL MODEL CATALOG",
            style = PyTypography.headlineMedium,
            color = PyTextPrimary
        )
        Text(
            text = "HARDWARE-VERIFIED OFFLINE MODELS",
            style = PyTypography.labelSmall,
            color = PyTextSecondary
        )

        Spacer(modifier = Modifier.height(16.dp))

        LazyColumn(
            contentPadding = PaddingValues(bottom = com.pymentor.ai.ui.components.LocalFloatingBottomNavHeight.current),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            items(recommendations, key = { it.model.id }) { rec ->
                val progress = downloadProgressMap[rec.model.id]
                val isInstalled = installedModelIds.contains(rec.model.id) ||
                    progress?.status == DownloadStatus.COMPLETE
                val isActive = activeModelId == rec.model.id

                ModelRecommendationCard(
                    recommendation = rec,
                    downloadProgress = progress,
                    isInstalled = isInstalled,
                    isActive = isActive,
                    onDownloadClick = { onDownloadClick(rec.model) },
                    onPauseClick = { onPauseClick(rec.model.id) },
                    onLoadClick = { onLoadClick(rec.model) }
                )
            }
        }
    }
}

@Composable
fun ModelRecommendationCard(
    recommendation: ModelRecommendation,
    downloadProgress: DownloadProgress?,
    isInstalled: Boolean,
    isActive: Boolean,
    onDownloadClick: () -> Unit,
    onPauseClick: () -> Unit,
    onLoadClick: () -> Unit
) {
    val model = recommendation.model
    val isRecommended = recommendation.status == CompatibilityStatus.RECOMMENDED
    val statusColor = when {
        isActive -> PyStatusSuccess
        isInstalled -> PyStatusSuccess
        recommendation.status == CompatibilityStatus.RECOMMENDED -> PySignalOrange
        recommendation.status == CompatibilityStatus.COMPATIBLE -> PyStatusSuccess
        recommendation.status == CompatibilityStatus.EXPERIMENTAL -> PyStatusWarning
        recommendation.status == CompatibilityStatus.NOT_RECOMMENDED -> PyStatusWarning
        else -> PyTextMuted
    }

    val isActionable = recommendation.status != CompatibilityStatus.UNSUPPORTED
    val isDownloading = downloadProgress?.status == DownloadStatus.DOWNLOADING ||
        downloadProgress?.status == DownloadStatus.CONNECTING ||
        downloadProgress?.status == DownloadStatus.VERIFYING

    InstrumentCard(
        modifier = Modifier.fillMaxWidth(),
        sectionTitle = "${model.parameters} · ${model.quantization} · ${Formatters.formatBytes(model.size_bytes)}",
        statusDotColor = statusColor,
        isStatusPulsing = isDownloading || isActive,
        borderColor = when {
            isActive -> PyStatusSuccess.copy(alpha = 0.7f)
            isRecommended -> PySignalOrange.copy(alpha = 0.6f)
            else -> PySurfaceBorder
        }
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = model.name.uppercase(),
                style = PyTypography.titleMedium,
                color = PyTextPrimary,
                modifier = Modifier.weight(1f)
            )
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
                if (model.capabilities.contains("reasoning") || model.capabilities.contains("chain_of_thought")) {
                    PyBadge(text = "REASONING", color = PySoftAmber)
                }
                PyBadge(
                    text = when {
                        isActive -> "ACTIVE"
                        isInstalled -> "DOWNLOADED"
                        else -> recommendation.status.label
                    },
                    color = statusColor
                )
            }
        }

        Spacer(modifier = Modifier.height(8.dp))
        Text(
            text = model.description,
            style = PyTypography.bodyMedium,
            color = PyTextSecondary
        )

        if (recommendation.reason.isNotEmpty() && !isInstalled) {
            Spacer(modifier = Modifier.height(8.dp))
            Text(
                text = recommendation.reason,
                style = PyTypography.labelSmall,
                color = if (isRecommended) PySignalOrange else PyTextSecondary
            )
        }

        // Live download progress bar
        if (downloadProgress != null && downloadProgress.status != DownloadStatus.IDLE && !isInstalled) {
            Spacer(modifier = Modifier.height(10.dp))
            PyProgressBar(progress = downloadProgress.progressFraction)
            Spacer(modifier = Modifier.height(4.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Text(
                    text = "${downloadProgress.status.name} · ${downloadProgress.progressPercent}% (${Formatters.formatBytes(downloadProgress.downloadedBytes)} / ${Formatters.formatBytes(downloadProgress.totalBytes)})",
                    style = PyTypography.labelSmall,
                    color = PyTextSecondary
                )
                if (downloadProgress.speedBytesPerSec > 0) {
                    Text(
                        text = Formatters.formatSpeed(downloadProgress.speedBytesPerSec),
                        style = PyTypography.labelSmall,
                        color = PySignalOrange
                    )
                }
            }
            val err = downloadProgress.errorMessage
            if (err != null) {
                Spacer(modifier = Modifier.height(4.dp))
                Text(text = err, style = PyTypography.labelSmall, color = PyStatusError)
            }
        }

        Spacer(modifier = Modifier.height(12.dp))

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = "REQ RAM: ${Formatters.formatBytes(model.minimum_ram_bytes)}",
                    fontFamily = FontFamily.Monospace,
                    fontSize = 10.sp,
                    color = PyTextSecondary
                )
                Text(
                    text = "EST: ${recommendation.estimatedSpeed}",
                    fontFamily = FontFamily.Monospace,
                    fontSize = 10.sp,
                    color = PySoftAmber
                )
            }
            Spacer(modifier = Modifier.width(12.dp))

            when {
                isActive -> PyBadge(text = "LOADED", color = PyStatusSuccess)
                isInstalled -> PyButton(
                    text = "Load Model",
                    onClick = onLoadClick,
                    icon = Icons.Default.PlayArrow,
                    isPrimary = true
                )
                isDownloading -> PyButton(
                    text = "Pause",
                    onClick = onPauseClick,
                    icon = Icons.Default.Pause,
                    isPrimary = false
                )
                downloadProgress?.status == DownloadStatus.PAUSED -> PyButton(
                    text = "Resume",
                    onClick = onDownloadClick,
                    icon = Icons.Default.PlayArrow,
                    isPrimary = true
                )
                else -> PyButton(
                    text = "Download",
                    onClick = onDownloadClick,
                    icon = Icons.Default.Download,
                    enabled = isActionable,
                    isPrimary = isRecommended
                )
            }
        }
    }
}
