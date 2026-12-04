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
import androidx.compose.ui.unit.dp
import com.pymentor.ai.core.common.Formatters
import com.pymentor.ai.core.database.LocalModelEntity
import com.pymentor.ai.modelmanager.DownloadProgress
import com.pymentor.ai.modelmanager.DownloadStatus
import com.pymentor.ai.ui.components.*
import com.pymentor.ai.ui.theme.*

@Composable
fun ModelManagerScreen(
    installedModels: List<LocalModelEntity>,
    activeDownloads: Map<String, DownloadProgress>,
    onSetActiveModel: (String) -> Unit,
    onDeleteModel: (String) -> Unit,
    onPauseDownload: (String) -> Unit,
    onResumeDownload: (String) -> Unit,
    onNavigateToCatalog: () -> Unit,
    modifier: Modifier = Modifier
) {
    Column(
        modifier = modifier
            .fillMaxSize()
            .background(PyBackground)
            .padding(16.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column {
                Text(
                    text = "MODEL MANAGER",
                    style = PyTypography.headlineMedium,
                    color = PyTextPrimary
                )
                Text(
                    text = "LOCAL STORAGE & ACTIVE ENGINE",
                    style = PyTypography.labelSmall,
                    color = PyTextSecondary
                )
            }
            PyButton(
                text = "Catalog",
                onClick = onNavigateToCatalog,
                icon = Icons.Default.Add
            )
        }

        Spacer(modifier = Modifier.height(16.dp))

        if (installedModels.isEmpty() && activeDownloads.isEmpty()) {
            InstrumentCard(
                modifier = Modifier.fillMaxWidth(),
                sectionTitle = "NO MODELS INSTALLED",
                statusDotColor = PyTextMuted
            ) {
                Text(
                    text = "Browse the hardware-aware catalog to download an offline GGUF model.",
                    style = PyTypography.bodyMedium,
                    color = PyTextSecondary
                )
                Spacer(modifier = Modifier.height(12.dp))
                PyButton(
                    text = "Browse Catalog",
                    onClick = onNavigateToCatalog,
                    icon = Icons.Default.Explore
                )
            }
        } else {
            LazyColumn(
                contentPadding = PaddingValues(bottom = com.pymentor.ai.ui.components.LocalFloatingBottomNavHeight.current),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                items(activeDownloads.values.toList(), key = { it.modelId }) { download ->
                    DownloadProgressCard(
                        download = download,
                        onPause = { onPauseDownload(download.modelId) },
                        onResume = { onResumeDownload(download.modelId) }
                    )
                }

                items(installedModels, key = { it.id }) { model ->
                    InstalledModelCard(
                        model = model,
                        onSetActive = { onSetActiveModel(model.id) },
                        onDelete = { onDeleteModel(model.id) }
                    )
                }
            }
        }
    }
}

@Composable
fun DownloadProgressCard(
    download: DownloadProgress,
    onPause: () -> Unit,
    onResume: () -> Unit
) {
    val isDownloading = download.status == DownloadStatus.DOWNLOADING
    InstrumentCard(
        modifier = Modifier.fillMaxWidth(),
        sectionTitle = "DOWNLOAD · ${download.status.name}",
        statusDotColor = if (isDownloading) PySignalOrange else PySoftAmber,
        isStatusPulsing = isDownloading
    ) {
        Text(
            text = download.modelId.uppercase(),
            style = PyTypography.titleMedium,
            color = PyTextPrimary
        )

        Spacer(modifier = Modifier.height(8.dp))
        PyProgressBar(progress = download.progressFraction)
        Spacer(modifier = Modifier.height(6.dp))

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Text(
                text = "${Formatters.formatBytes(download.downloadedBytes)} / ${Formatters.formatBytes(download.totalBytes)} (${download.progressPercent}%)",
                style = PyTypography.labelSmall,
                color = PyTextSecondary
            )
            Text(
                text = Formatters.formatSpeed(download.speedBytesPerSec),
                style = PyTypography.labelSmall,
                color = PySignalOrange
            )
        }

        val errorMsg = download.errorMessage
        if (errorMsg != null) {
            Spacer(modifier = Modifier.height(6.dp))
            Text(
                text = errorMsg,
                style = PyTypography.labelSmall,
                color = PyStatusError
            )
        }

        Spacer(modifier = Modifier.height(10.dp))
        Row(horizontalArrangement = Arrangement.End, modifier = Modifier.fillMaxWidth()) {
            if (isDownloading) {
                PyButton(text = "Pause", onClick = onPause, isPrimary = false)
            } else if (download.status == DownloadStatus.PAUSED) {
                PyButton(text = "Resume", onClick = onResume, isPrimary = true)
            }
        }
    }
}

@Composable
fun InstalledModelCard(
    model: LocalModelEntity,
    onSetActive: () -> Unit,
    onDelete: () -> Unit
) {
    InstrumentCard(
        modifier = Modifier.fillMaxWidth(),
        sectionTitle = if (model.isActive) "DOWNLOADED · ACTIVE" else "DOWNLOADED",
        statusDotColor = if (model.isActive) PySignalOrange else PyStatusSuccess,
        borderColor = if (model.isActive) PySignalOrange.copy(alpha = 0.6f) else PySurfaceBorder
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column {
                Text(
                    text = model.name.uppercase(),
                    style = PyTypography.titleMedium,
                    color = PyTextPrimary
                )
                Text(
                    text = Formatters.formatBytes(model.totalSizeBytes),
                    style = PyTypography.labelSmall,
                    color = PyTextSecondary
                )
            }
            if (model.isActive) {
                PyBadge(text = "ACTIVE", color = PySignalOrange)
            }
        }

        Spacer(modifier = Modifier.height(12.dp))

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            PyButton(
                text = "Delete",
                onClick = onDelete,
                isDestructive = true,
                isPrimary = false
            )
            if (!model.isActive) {
                PyButton(
                    text = "Activate",
                    onClick = onSetActive,
                    isPrimary = true
                )
            }
        }
    }
}
