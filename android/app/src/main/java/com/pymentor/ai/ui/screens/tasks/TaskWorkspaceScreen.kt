package com.pymentor.ai.ui.screens.tasks

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.pymentor.ai.core.model.TaskChallenge
import com.pymentor.ai.core.model.TaskEvaluationResult
import com.pymentor.ai.ui.components.*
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
    val isPassed = evaluationResult?.isPassed == true

    Column(
        modifier = modifier
            .fillMaxSize()
            .background(PyBackground)
    ) {
        // Technical Task Header Card
        InstrumentCard(
            modifier = Modifier
                .fillMaxWidth()
                .padding(12.dp),
            sectionNumber = task.id.uppercase(),
            sectionTitle = "PYTHON / ${task.topic.uppercase()}",
            statusDotColor = if (isPassed) PyStatusSuccess else PySignalOrange
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = task.title.uppercase(),
                    style = PyTypography.titleMedium,
                    color = PyTextPrimary,
                    modifier = Modifier.weight(1f)
                )
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    PyBadge(text = "XP: ${task.xp}", color = PySoftAmber)
                    PyBadge(text = task.difficulty.uppercase(), color = PyStatusInfo)
                }
            }

            Spacer(modifier = Modifier.height(6.dp))
            Text(
                text = "STATUS: ${if (isPassed) "COMPLETED" else "NOT COMPLETED"}",
                fontFamily = FontFamily.Monospace,
                fontSize = 10.sp,
                color = if (isPassed) PyStatusSuccess else PyTextMuted
            )

            Spacer(modifier = Modifier.height(8.dp))
            Text(
                text = task.instructions,
                style = PyTypography.bodyMedium,
                color = PyTextPrimary
            )

            if (task.hints.isNotEmpty()) {
                Spacer(modifier = Modifier.height(10.dp))
                PyButton(
                    text = if (showHint) "Hide Hint" else "Show Hint (${task.hints.size})",
                    onClick = { showHint = !showHint },
                    icon = Icons.Default.Lightbulb,
                    isPrimary = false,
                    modifier = Modifier.height(34.dp)
                )
                if (showHint) {
                    Spacer(modifier = Modifier.height(8.dp))
                    Text(
                        text = "HINT: ${task.hints.first()}",
                        style = PyTypography.labelSmall,
                        color = PySoftAmber
                    )
                }
            }
        }

        // Editor Surface
        Box(
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth()
                .background(PyBackground)
                .border(1.dp, PySurfaceBorderSubtle)
                .padding(12.dp)
        ) {
            BasicTextField(
                value = userCode,
                onValueChange = onCodeChange,
                textStyle = PyCodeStyle,
                cursorBrush = SolidColor(PySignalOrange),
                modifier = Modifier
                    .fillMaxSize()
                    .verticalScroll(rememberScrollState())
            )
        }

        PySymbolKeyboardBar(
            onSymbolClick = { sym ->
                val addition = if (sym == "Tab") "    " else sym
                onCodeChange(userCode + addition)
            }
        )

        if (evaluationResult != null) {
            InstrumentCard(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(10.dp),
                sectionTitle = if (evaluationResult.isPassed) "VERIFICATION · PASSED (+${evaluationResult.earnedXp} XP)" else "VERIFICATION · FAILED",
                statusDotColor = if (evaluationResult.isPassed) PyStatusSuccess else PyStatusError,
                borderColor = if (evaluationResult.isPassed) PyStatusSuccess.copy(alpha = 0.6f) else PyStatusError.copy(alpha = 0.6f)
            ) {
                Text(
                    text = evaluationResult.feedbackMessage,
                    style = PyTypography.bodyMedium,
                    color = PyTextPrimary
                )
            }
        }

        // Action Footer
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .background(PyBackgroundSecondary)
                .border(1.dp, PySurfaceBorderSubtle)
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
