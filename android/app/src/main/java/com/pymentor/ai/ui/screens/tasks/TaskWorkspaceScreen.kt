package com.pymentor.ai.ui.screens.tasks

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.pymentor.ai.core.model.TaskChallenge
import com.pymentor.ai.core.model.TaskEvaluationResult
import com.pymentor.ai.ui.components.PyBadge
import com.pymentor.ai.ui.components.PyButton
import com.pymentor.ai.ui.components.PyCard
import com.pymentor.ai.ui.components.PySymbolKeyboardBar
import com.pymentor.ai.ui.theme.*

@Composable
fun TaskWorkspaceScreen(
    task: TaskChallenge,
    userCode: String,
    onCodeChange: (String) -> Unit,
    onRunTests: () -> Unit,
    isRunningTests: Boolean,
    evaluationResult: TaskEvaluationResult?,
    onRequestHint: () -> Unit,
    modifier: Modifier = Modifier
) {
    var showHint by remember { mutableStateOf(false) }

    Column(
        modifier = modifier
            .fillMaxSize()
            .background(PyBackground)
    ) {
        // Task Header & Instructions
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .background(PySurfaceDark)
                .padding(16.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = task.title,
                    style = PyTypography.titleMedium,
                    color = PyTextPrimary
                )
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    PyBadge(text = "${task.xp} XP", color = PyAccentAmber)
                    PyBadge(text = task.difficulty.uppercase(), color = PyAccentBlue)
                }
            }

            Spacer(modifier = Modifier.height(6.dp))
            Text(
                text = task.instructions,
                style = PyTypography.bodyMedium,
                color = PyTextSecondary
            )

            // Hints toggle
            if (task.hints.isNotEmpty()) {
                Spacer(modifier = Modifier.height(8.dp))
                Row(verticalAlignment = Alignment.CenterVertically) {
                    PyButton(
                        text = if (showHint) "Hide Hint" else "Show Hint (${task.hints.size})",
                        onClick = { showHint = !showHint },
                        icon = Icons.Default.Lightbulb,
                        isPrimary = false,
                        modifier = Modifier.height(30.dp)
                    )
                }
                if (showHint) {
                    Spacer(modifier = Modifier.height(6.dp))
                    Text(
                        text = "💡 " + task.hints.first(),
                        style = PyTypography.labelSmall,
                        color = PyAccentAmber
                    )
                }
            }
        }

        // Editor Section
        Box(
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth()
                .padding(8.dp)
        ) {
            BasicTextField(
                value = userCode,
                onValueChange = onCodeChange,
                textStyle = PyCodeStyle,
                cursorBrush = SolidColor(PyAccentBlue),
                modifier = Modifier
                    .fillMaxSize()
                    .verticalScroll(rememberScrollState())
            )
        }

        // Programming keyboard symbols toolbar
        PySymbolKeyboardBar(
            onSymbolClick = { sym ->
                val addition = if (sym == "Tab") "    " else sym
                onCodeChange(userCode + addition)
            }
        )

        // Evaluation Result banner
        if (evaluationResult != null) {
            val isPassed = evaluationResult.isPassed
            PyCard(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(8.dp),
                borderColor = if (isPassed) PyAccentGreen else PyAccentRed
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(
                        if (isPassed) Icons.Default.CheckCircle else Icons.Default.Cancel,
                        contentDescription = null,
                        tint = if (isPassed) PyAccentGreen else PyAccentRed
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        text = if (isPassed) "PASSED (+${evaluationResult.earnedXp} XP)" else "TEST FAILED",
                        fontWeight = androidx.compose.ui.text.font.FontWeight.Bold,
                        color = if (isPassed) PyAccentGreen else PyAccentRed
                    )
                }
                Spacer(modifier = Modifier.height(4.dp))
                Text(
                    text = evaluationResult.feedbackMessage,
                    style = PyTypography.bodyMedium,
                    color = PyTextSecondary
                )
            }
        }

        // Action Footer
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .background(PySurfaceDark)
                .padding(12.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            PyButton(
                text = "Ask AI Tutor",
                onClick = onRequestHint,
                icon = Icons.Default.Psychology,
                isPrimary = false
            )
            PyButton(
                text = if (isRunningTests) "Testing..." else "Run Tests",
                onClick = onRunTests,
                icon = Icons.Default.Check,
                enabled = !isRunningTests,
                isPrimary = true
            )
        }
    }
}
