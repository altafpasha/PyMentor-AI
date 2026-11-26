package com.pymentor.ai.ui.screens.tasks

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Send
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.pymentor.ai.core.model.TaskChallenge
import com.pymentor.ai.core.model.TaskEvaluationResult
import com.pymentor.ai.feature.tasks.TaskTutorErrorKind
import com.pymentor.ai.feature.tasks.TaskTutorPanelState
import com.pymentor.ai.feature.tasks.TaskTutorUiState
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
    tutorState: TaskTutorUiState = TaskTutorUiState(),
    onRequestHint: () -> Unit,
    onAskAnotherQuestion: (String) -> Unit = {},
    onToggleTutorCollapse: () -> Unit = {},
    onCloseTutor: () -> Unit = {},
    onOpenModels: () -> Unit = {},
    modifier: Modifier = Modifier
) {
    var showHint by remember { mutableStateOf(false) }
    val isPassed = evaluationResult?.isPassed == true
    val clipboard = LocalClipboardManager.current

    Column(
        modifier = modifier
            .fillMaxSize()
            .background(PyBackground)
    ) {
        // Compact Technical Task Header Card
        InstrumentCard(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 10.dp, vertical = 8.dp),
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
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f)
                )
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    PyBadge(text = "XP: ${task.xp}", color = PySoftAmber)
                    PyBadge(text = task.difficulty.uppercase(), color = PyStatusInfo)
                }
            }

            Spacer(modifier = Modifier.height(4.dp))
            Text(
                text = "STATUS: ${if (isPassed) "COMPLETED" else "NOT COMPLETED"}",
                fontFamily = FontFamily.Monospace,
                fontSize = 10.sp,
                color = if (isPassed) PyStatusSuccess else PyTextMuted
            )

            Spacer(modifier = Modifier.height(6.dp))
            Text(
                text = task.instructions,
                style = PyTypography.bodyMedium,
                color = PyTextPrimary
            )

            if (task.hints.isNotEmpty()) {
                Spacer(modifier = Modifier.height(8.dp))
                PyButton(
                    text = if (showHint) "Hide Hint" else "Show Hint (${task.hints.size})",
                    onClick = { showHint = !showHint },
                    icon = Icons.Default.Lightbulb,
                    isPrimary = false,
                    modifier = Modifier.height(32.dp)
                )
                if (showHint) {
                    Spacer(modifier = Modifier.height(6.dp))
                    Text(
                        text = "HINT: ${task.hints.first()}",
                        style = PyTypography.labelSmall,
                        color = PySoftAmber
                    )
                }
            }
        }

        // Collapsible & Dismissible AI Tutor Card
        if (tutorState.panelState != TaskTutorPanelState.HIDDEN) {
            CollapsibleTaskTutorCard(
                task = task,
                evaluationResult = evaluationResult,
                tutorState = tutorState,
                onToggleCollapse = onToggleTutorCollapse,
                onClose = onCloseTutor,
                onCopy = { text -> clipboard.setText(AnnotatedString(text)) },
                onAskAnother = onAskAnotherQuestion,
                onRetry = onRequestHint,
                onOpenModels = onOpenModels,
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 10.dp, vertical = 4.dp)
            )
        }

        // Editor Surface
        Box(
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth()
                .background(PyBackground)
                .border(1.dp, PySurfaceBorderSubtle)
                .padding(10.dp)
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
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(PyCardBackground)
                    .border(
                        1.dp,
                        if (evaluationResult.isPassed) PyStatusSuccess.copy(alpha = 0.6f) else PyStatusError.copy(alpha = 0.6f)
                    )
                    .padding(horizontal = 12.dp, vertical = 8.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                PulsingStatusDot(
                    color = if (evaluationResult.isPassed) PyStatusSuccess else PyStatusError,
                    isPulsing = false,
                    size = 7.dp
                )
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = if (evaluationResult.isPassed) "PASSED (+${evaluationResult.earnedXp} XP)" else "FAILED",
                        fontFamily = FontFamily.Monospace,
                        fontSize = 10.sp,
                        fontWeight = FontWeight.Bold,
                        color = if (evaluationResult.isPassed) PyStatusSuccess else PyStatusError
                    )
                    Text(
                        text = evaluationResult.feedbackMessage,
                        style = PyTypography.bodyMedium,
                        color = PyTextPrimary,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
        }

        // Action Footer
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .background(PyBackgroundSecondary)
                .border(1.dp, PySurfaceBorderSubtle)
                .padding(horizontal = 12.dp, vertical = 8.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            PyButton(
                text = if (tutorState.isLoading) "Thinking..." else "Ask AI Tutor",
                onClick = onRequestHint,
                icon = Icons.Default.Psychology,
                enabled = !tutorState.isLoading,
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

@Composable
private fun CollapsibleTaskTutorCard(
    task: TaskChallenge,
    evaluationResult: TaskEvaluationResult?,
    tutorState: TaskTutorUiState,
    onToggleCollapse: () -> Unit,
    onClose: () -> Unit,
    onCopy: (String) -> Unit,
    onAskAnother: (String) -> Unit,
    onRetry: () -> Unit,
    onOpenModels: () -> Unit,
    modifier: Modifier = Modifier
) {
    val isCollapsed = tutorState.panelState == TaskTutorPanelState.COLLAPSED
    var followUpText by remember { mutableStateOf("") }

    val statusText = when {
        tutorState.isLoading -> "THINKING"
        tutorState.errorMessage != null -> "ERROR"
        tutorState.responseText.isNotBlank() -> "HINT READY"
        else -> "READY"
    }
    val statusColor = when {
        tutorState.isLoading -> PySignalOrange
        tutorState.errorMessage != null -> PyStatusError
        else -> PyStatusSuccess
    }

    Column(
        modifier = modifier
            .clip(RoundedCornerShape(10.dp))
            .background(PyCardBackground)
            .border(1.dp, PySurfaceBorder, RoundedCornerShape(10.dp))
            .padding(horizontal = 10.dp, vertical = 6.dp)
    ) {
        // Compact Header Row (always shown when card is visible)
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                modifier = Modifier
                    .weight(1f)
                    .clickable { onToggleCollapse() }
            ) {
                if (tutorState.isLoading) {
                    CircularProgressIndicator(
                        modifier = Modifier.size(12.dp),
                        strokeWidth = 1.8.dp,
                        color = PySignalOrange
                    )
                } else {
                    PulsingStatusDot(color = statusColor, isPulsing = false, size = 6.dp)
                }
                Text(
                    text = "AI TUTOR · $statusText",
                    fontFamily = FontFamily.Monospace,
                    fontSize = 10.sp,
                    fontWeight = FontWeight.Bold,
                    color = statusColor,
                    letterSpacing = 0.6.sp,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }

            Row(
                horizontalArrangement = Arrangement.spacedBy(2.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                val collapseDescription = if (isCollapsed) "Expand AI Tutor" else "Collapse AI Tutor"
                IconButton(
                    onClick = onToggleCollapse,
                    modifier = Modifier
                        .size(36.dp)
                        .semantics { contentDescription = collapseDescription }
                ) {
                    Icon(
                        imageVector = if (isCollapsed) Icons.Default.ExpandMore else Icons.Default.ExpandLess,
                        contentDescription = collapseDescription,
                        tint = PyTextSecondary,
                        modifier = Modifier.size(18.dp)
                    )
                }

                IconButton(
                    onClick = onClose,
                    modifier = Modifier
                        .size(36.dp)
                        .semantics { contentDescription = "Close AI Tutor" }
                ) {
                    Icon(
                        imageVector = Icons.Default.Close,
                        contentDescription = "Close AI Tutor",
                        tint = PyTextSecondary,
                        modifier = Modifier.size(16.dp)
                    )
                }
            }
        }

        // Collapsed 1-line preview (minimal vertical space)
        if (isCollapsed && tutorState.responseText.isNotBlank()) {
            Text(
                text = tutorState.responseText.replace("\n", " "),
                style = PyTypography.bodyMedium,
                fontSize = 12.sp,
                color = PyTextSecondary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable { onToggleCollapse() }
                    .padding(bottom = 2.dp)
            )
        }

        // Expanded Body
        AnimatedVisibility(visible = !isCollapsed) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(top = 4.dp, bottom = 4.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                // Task Context strip
                val evalLabel = when (evaluationResult?.isPassed) {
                    true -> "PASSED"
                    false -> "FAILED"
                    null -> "NOT RUN"
                }
                Text(
                    text = "TASK CONTEXT · ${task.title.uppercase()} · $evalLabel",
                    fontFamily = FontFamily.Monospace,
                    fontSize = 9.sp,
                    color = PyTextMuted,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )

                when {
                    tutorState.isLoading && tutorState.responseText.isBlank() -> {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            modifier = Modifier.padding(vertical = 4.dp)
                        ) {
                            Text(
                                text = "AI TUTOR IS THINKING...",
                                fontFamily = FontFamily.Monospace,
                                fontSize = 11.sp,
                                color = PySignalOrange
                            )
                        }
                    }

                    tutorState.errorMessage != null -> {
                        Text(
                            text = tutorState.errorMessage!!,
                            style = PyTypography.bodyMedium,
                            color = PyStatusError
                        )
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            if (tutorState.errorKind == TaskTutorErrorKind.MODEL_UNLOADED) {
                                TextButton(onClick = onOpenModels) {
                                    Text(
                                        "OPEN MODELS",
                                        fontFamily = FontFamily.Monospace,
                                        fontSize = 10.sp,
                                        fontWeight = FontWeight.Bold,
                                        color = PySignalOrange
                                    )
                                }
                            }
                            TextButton(onClick = onRetry) {
                                Text(
                                    "RETRY",
                                    fontFamily = FontFamily.Monospace,
                                    fontSize = 10.sp,
                                    color = PySoftAmber
                                )
                            }
                        }
                    }

                    tutorState.responseText.isNotBlank() -> {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .heightIn(max = 150.dp)
                                .verticalScroll(rememberScrollState())
                        ) {
                            Text(
                                text = tutorState.responseText,
                                style = PyTypography.bodyMedium.copy(lineHeight = 19.sp),
                                color = PyTextPrimary
                            )
                        }

                        // Compact actions row
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                                Text(
                                    text = "COPY",
                                    fontFamily = FontFamily.Monospace,
                                    fontSize = 10.sp,
                                    color = PyTextSecondary,
                                    modifier = Modifier
                                        .clickable { onCopy(tutorState.responseText) }
                                        .padding(vertical = 3.dp)
                                )
                                Text(
                                    text = "RETURN TO TASK",
                                    fontFamily = FontFamily.Monospace,
                                    fontSize = 10.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = PySoftAmber,
                                    modifier = Modifier
                                        .clickable { onClose() }
                                        .padding(vertical = 3.dp)
                                )
                            }
                        }

                        // Compact follow-up input
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(34.dp)
                                .clip(RoundedCornerShape(7.dp))
                                .background(PyBackgroundSecondary)
                                .border(1.dp, PySurfaceBorderSubtle, RoundedCornerShape(7.dp))
                                .padding(horizontal = 8.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Box(modifier = Modifier.weight(1f)) {
                                if (followUpText.isEmpty()) {
                                    Text(
                                        text = "Ask another question...",
                                        fontFamily = FontFamily.Monospace,
                                        fontSize = 11.sp,
                                        color = PyTextMuted
                                    )
                                }
                                BasicTextField(
                                    value = followUpText,
                                    onValueChange = { followUpText = it },
                                    singleLine = true,
                                    textStyle = PyCodeStyle.copy(fontSize = 12.sp, color = PyTextPrimary),
                                    cursorBrush = SolidColor(PySignalOrange),
                                    keyboardOptions = KeyboardOptions(imeAction = ImeAction.Send),
                                    keyboardActions = KeyboardActions(
                                        onSend = {
                                            val q = followUpText.trim()
                                            if (q.isNotEmpty() && !tutorState.isLoading) {
                                                followUpText = ""
                                                onAskAnother(q)
                                            }
                                        }
                                    ),
                                    modifier = Modifier.fillMaxWidth()
                                )
                            }
                            IconButton(
                                onClick = {
                                    val q = followUpText.trim()
                                    if (q.isNotEmpty() && !tutorState.isLoading) {
                                        followUpText = ""
                                        onAskAnother(q)
                                    }
                                },
                                modifier = Modifier.size(26.dp)
                            ) {
                                Icon(
                                    Icons.AutoMirrored.Filled.Send,
                                    contentDescription = "Ask follow-up question",
                                    tint = if (followUpText.isNotBlank()) PySignalOrange else PyTextMuted,
                                    modifier = Modifier.size(14.dp)
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}
