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
import androidx.compose.ui.unit.sp
import com.pymentor.ai.core.common.Formatters
import com.pymentor.ai.core.model.CompatibilityStatus
import com.pymentor.ai.core.model.ModelRecommendation
import com.pymentor.ai.ui.components.PyBadge
import com.pymentor.ai.ui.components.PyButton
import com.pymentor.ai.ui.components.PyCard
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
            text = "Local Model Catalog",
            style = PyTypography.headlineMedium,
            color = PyTextPrimary
        )
        Text(
            text = "AI models tailored to your phone's memory & compute headroom",
            style = PyTypography.bodyMedium,
            color = PyTextSecondary
        )

        Spacer(modifier = Modifier.height(16.dp))

        LazyColumn(
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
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
    val statusColor = when (recommendation.status) {
        CompatibilityStatus.RECOMMENDED -> PyAccentGreen
        CompatibilityStatus.COMPATIBLE -> PyAccentBlue
        CompatibilityStatus.EXPERIMENTAL -> PyAccentAmber
        CompatibilityStatus.NOT_RECOMMENDED -> PyAccentRed
        CompatibilityStatus.UNSUPPORTED -> PyTextMuted
    }

    val isActionable = recommendation.status != CompatibilityStatus.UNSUPPORTED &&
            recommendation.status != CompatibilityStatus.NOT_RECOMMENDED

    PyCard(
        modifier = Modifier.fillMaxWidth(),
        borderColor = if (recommendation.status == CompatibilityStatus.RECOMMENDED) PyAccentGreen.copy(alpha = 0.5f) else PyBorderSubtle
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = model.name,
                    style = PyTypography.titleMedium,
                    color = PyTextPrimary
                )
                Text(
                    text = "${model.parameters} · ${model.quantization} · ${Formatters.formatBytes(model.size_bytes)}",
                    style = PyTypography.labelSmall,
                    color = PyTextSecondary
                )
            }
            PyBadge(
                text = recommendation.status.label.uppercase(),
                color = statusColor
            )
        }

        Spacer(modifier = Modifier.height(8.dp))

        Text(
            text = model.description,
            style = PyTypography.bodyMedium,
            color = PyTextSecondary,
            fontSize = 13.sp
        )

        Spacer(modifier = Modifier.height(8.dp))

        // Reason pill
        if (recommendation.reason.isNotEmpty()) {
            Text(
                text = recommendation.reason,
                style = PyTypography.labelSmall,
                color = if (recommendation.status == CompatibilityStatus.RECOMMENDED) PyAccentGreen else PyTextSecondary
            )
            Spacer(modifier = Modifier.height(12.dp))
        }

        // Specs row
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column {
                Text(
                    text = "Speed: ${recommendation.estimatedSpeed}",
                    style = PyTypography.labelSmall,
                    color = PyTextSecondary
                )
                Text(
                    text = "Coding Score: ${model.coding_capability_score}/10",
                    style = PyTypography.labelSmall,
                    color = PyAccentPurple
                )
            }

            PyButton(
                text = "Download",
                onClick = onDownloadClick,
                icon = Icons.Default.Download,
                enabled = isActionable,
                isPrimary = recommendation.status == CompatibilityStatus.RECOMMENDED
            )
        }
    }
}
