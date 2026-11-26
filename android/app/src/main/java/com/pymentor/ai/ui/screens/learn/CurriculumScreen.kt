package com.pymentor.ai.ui.screens.learn

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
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
import com.pymentor.ai.core.model.CurriculumLevel
import com.pymentor.ai.ui.components.PyBadge
import com.pymentor.ai.ui.components.PyCard
import com.pymentor.ai.ui.theme.*

@Composable
fun CurriculumScreen(
    levels: List<CurriculumLevel>,
    onSelectLevel: (Int) -> Unit,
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
                    text = "Python Curriculum",
                    style = PyTypography.headlineMedium,
                    color = PyTextPrimary
                )
                Text(
                    text = "15 levels from Hello World to complete projects",
                    style = PyTypography.bodyMedium,
                    color = PyTextSecondary
                )
            }
            PyBadge(text = "100% OFFLINE", color = PyAccentGreen)
        }

        Spacer(modifier = Modifier.height(16.dp))

        LazyColumn(verticalArrangement = Arrangement.spacedBy(10.dp)) {
            items(levels, key = { it.level }) { level ->
                LevelItemCard(
                    level = level,
                    onClick = { onSelectLevel(level.level) }
                )
            }
        }
    }
}

@Composable
fun LevelItemCard(
    level: CurriculumLevel,
    onClick: () -> Unit
) {
    PyCard(
        modifier = Modifier.fillMaxWidth(),
        onClick = onClick
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.weight(1f)) {
                PyBadge(text = "L${level.level}", color = PyAccentBlue)
                Spacer(modifier = Modifier.width(12.dp))
                Column {
                    Text(
                        text = level.title,
                        style = PyTypography.titleMedium,
                        color = PyTextPrimary
                    )
                    Text(
                        text = level.description,
                        style = PyTypography.bodyMedium,
                        color = PyTextSecondary,
                        fontSize = 12.sp,
                        maxLines = 2
                    )
                }
            }
            Icon(Icons.Default.ChevronRight, contentDescription = null, tint = PyTextMuted)
        }
    }
}
