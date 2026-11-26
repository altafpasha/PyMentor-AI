package com.pymentor.ai.ui.screens.learn

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.pymentor.ai.core.model.CurriculumLevel
import com.pymentor.ai.ui.components.*
import com.pymentor.ai.ui.theme.*

@Composable
fun CurriculumScreen(
    levels: List<CurriculumLevel>,
    completedLevelCount: Int = 0,
    onSelectLevel: (Int) -> Unit,
    onTryTask: ((Int) -> Unit)? = null,
    modifier: Modifier = Modifier
) {
    var activeLevel by remember { mutableStateOf<CurriculumLevel?>(null) }

    val selected = activeLevel
    if (selected != null) {
        LessonDetailView(
            level = selected,
            onBack = { activeLevel = null },
            onTryExercise = {
                onTryTask?.invoke(selected.level)
                activeLevel = null
            }
        )
        return
    }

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
                    text = "PYTHON CURRICULUM",
                    style = PyTypography.headlineMedium,
                    color = PyTextPrimary
                )
                Text(
                    text = "15 OFFLINE LEARNING MODULES",
                    style = PyTypography.labelSmall,
                    color = PyTextSecondary
                )
            }
            PyBadge(text = "100% OFFLINE", color = PyStatusSuccess)
        }

        Spacer(modifier = Modifier.height(12.dp))
        ProgressDots(
            totalSteps = 8,
            completedSteps = completedLevelCount.coerceIn(0, 8)
        )
        Spacer(modifier = Modifier.height(16.dp))

        LazyColumn(verticalArrangement = Arrangement.spacedBy(12.dp)) {
            items(levels, key = { it.level }) { level ->
                LevelItemCard(
                    level = level,
                    isCompleted = level.level <= completedLevelCount,
                    onClick = {
                        onSelectLevel(level.level)
                        activeLevel = level
                    }
                )
            }
        }
    }
}

@Composable
fun LevelItemCard(
    level: CurriculumLevel,
    isCompleted: Boolean = false,
    onClick: () -> Unit
) {
    InstrumentCard(
        sectionNumber = level.level.toString().padStart(2, '0'),
        sectionTitle = level.topic.uppercase(),
        statusDotColor = if (isCompleted) PyStatusSuccess else PySignalOrange,
        onClick = onClick
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = level.title,
                    style = PyTypography.titleMedium,
                    color = PyTextPrimary
                )
                Spacer(modifier = Modifier.height(4.dp))
                Text(
                    text = level.description,
                    style = PyTypography.bodyMedium,
                    color = PyTextSecondary,
                    maxLines = 2
                )
            }
            Spacer(modifier = Modifier.width(8.dp))
            Icon(Icons.Default.ChevronRight, contentDescription = null, tint = PyTextMuted)
        }
    }
}

@Composable
private fun LessonDetailView(
    level: CurriculumLevel,
    onBack: () -> Unit,
    onTryExercise: () -> Unit
) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(PyBackground)
            .verticalScroll(rememberScrollState())
            .padding(16.dp)
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            IconButton(onClick = onBack) {
                Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back", tint = PyTextPrimary)
            }
            Spacer(modifier = Modifier.width(4.dp))
            Column {
                Text(
                    text = "LEVEL ${level.level.toString().padStart(2, '0')} / ${level.topic.uppercase()}",
                    style = PySectionHeaderStyle,
                    color = PySignalOrange
                )
                Text(
                    text = level.title,
                    style = PyTypography.headlineMedium,
                    color = PyTextPrimary
                )
            }
        }

        Spacer(modifier = Modifier.height(16.dp))

        if (level.lessons.isEmpty()) {
            Text(
                text = level.description,
                style = PyTypography.bodyLarge,
                color = PyTextPrimary
            )
        } else {
            level.lessons.forEach { lesson ->
                Text(
                    text = lesson.title,
                    style = PyTypography.titleMedium,
                    color = PyTextPrimary
                )
                Spacer(modifier = Modifier.height(8.dp))
                Text(
                    text = lesson.content,
                    style = PyTypography.bodyLarge,
                    color = PyTextSecondary
                )
                if (lesson.codeExample.isNotBlank()) {
                    Spacer(modifier = Modifier.height(14.dp))
                    Text(
                        text = "CODE EXAMPLE",
                        style = PySectionHeaderStyle,
                        color = PyTextMuted
                    )
                    Spacer(modifier = Modifier.height(6.dp))
                    PyCodeBlock(code = lesson.codeExample)
                }
                Spacer(modifier = Modifier.height(20.dp))
            }
        }

        if (level.tasks.isNotEmpty()) {
            PyButton(
                text = "Start Level Exercise",
                onClick = onTryExercise,
                icon = Icons.Default.Code,
                modifier = Modifier.fillMaxWidth()
            )
        }
    }
}
