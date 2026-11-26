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
import com.pymentor.ai.core.model.ModelRecommendation
import com.pymentor.ai.ui.components.*
import com.pymentor.ai.ui.theme.*

@Composable
fun ModelCatalogScreen(
    recommendations: List<ModelRecommendation>,
    onDownloadClick: (String) -> Unit,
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

        LazyColumn(verticalArrangement = Arrangement.spacedBy(12.dp)) {
            items(recommendations, key = { it.model.id }) { rec ->
                ModelRecommendationCard(
                    recommendation = rec,
                    onDownloadClick = { onDownloadClick(rec.model.id) }
                )
            }
        }
    }
}

@Composable
fun ModelRecommendationCard(
    recommendation: ModelRecommendation,
    onDownloadClick: () -> Unit
) {
    val model = recommendation.model
    val isRecommended = recommendation.status == CompatibilityStatus.RECOMMENDED
    val statusColor = when (recommendation.status) {
        CompatibilityStatus.RECOMMENDED -> PySignalOrange
        CompatibilityStatus.COMPATIBLE -> PyStatusSuccess
        CompatibilityStatus.EXPERIMENTAL -> PyStatusWarning
        CompatibilityStatus.NOT_RECOMMENDED -> PyStatusError
        CompatibilityStatus.UNSUPPORTED -> PyTextMuted
    }

    val isActionable = recommendation.status != CompatibilityStatus.UNSUPPORTED &&
            recommendation.status != CompatibilityStatus.NOT_RECOMMENDED

    InstrumentCard(
        modifier = Modifier.fillMaxWidth(),
        sectionTitle = "${model.parameters} · ${model.quantization} · ${Formatters.formatBytes(model.size_bytes)}",
        statusDotColor = statusColor,
        borderColor = if (isRecommended) PySignalOrange.copy(alpha = 0.6f) else PySurfaceBorder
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
            PyBadge(
                text = recommendation.status.label,
                color = statusColor
            )
        }

        Spacer(modifier = Modifier.height(8.dp))
        Text(
            text = model.description,
            style = PyTypography.bodyMedium,
            color = PyTextSecondary
        )

        if (recommendation.reason.isNotEmpty()) {
            Spacer(modifier = Modifier.height(8.dp))
            Text(
                text = recommendation.reason,
                style = PyTypography.labelSmall,
                color = if (isRecommended) PySignalOrange else PyTextSecondary
            )
        }

        Spacer(modifier = Modifier.height(12.dp))

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column {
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

            PyButton(
                text = "Download",
                onClick = onDownloadClick,
                icon = Icons.Default.Download,
                enabled = isActionable,
                isPrimary = isRecommended
            )
        }
    }
}
