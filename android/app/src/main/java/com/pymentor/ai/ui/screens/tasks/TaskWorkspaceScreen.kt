package com.pymentor.ai.ui.screens.tasks

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.relocation.BringIntoViewRequester
import androidx.compose.foundation.relocation.bringIntoViewRequester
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
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.TextRange
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.OffsetMapping
import androidx.compose.ui.text.input.TextFieldValue
import androidx.compose.ui.text.input.TransformedText
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.pymentor.ai.core.model.TaskChallenge
import com.pymentor.ai.core.model.TaskEvaluationResult
import com.pymentor.ai.feature.ide.PythonSyntaxHighlighter
import com.pymentor.ai.feature.tasks.SectionVisibility
import com.pymentor.ai.feature.tasks.TaskProgressionItem
import com.pymentor.ai.feature.tasks.TaskTutorErrorKind
import com.pymentor.ai.feature.tasks.TaskTutorPanelState
import com.pymentor.ai.feature.tasks.TaskTutorUiState
import com.pymentor.ai.feature.tasks.TaskUnlockStatus
import com.pymentor.ai.ui.components.*
import com.pymentor.ai.ui.theme.*
import kotlinx.coroutines.launch

@OptIn(ExperimentalLayoutApi::class, ExperimentalFoundationApi::class)
@Composable
fun TaskWorkspaceScreen(
    task: TaskChallenge,
    userCode: String,
    onCodeChange: (String) -> Unit,
    onRunTests: () -> Unit,
    isRunningTests: Boolean,
    evaluationResult: TaskEvaluationResult?,
    progressionItems: List<TaskProgressionItem> = emptyList(),
    nextUnlockedTask: TaskChallenge? = null,
    onSelectTask: (TaskChallenge) -> Unit = {},
    onNextTask: () -> Unit = {},
    tutorState: TaskTutorUiState = TaskTutorUiState(),
    onRequestHint: () -> Unit,
    onAskAnotherQuestion: (String) -> Unit = {},
    onToggleTutorCollapse: () -> Unit = {},
    onCloseTutor: () -> Unit = {},
    onToggleTaskCollapse: () -> Unit = {},
    onHideTask: () -> Unit = {},
    onShowTask: () -> Unit = {},
    onShowHint: () -> Unit = {},
    onToggleHintCollapse: () -> Unit = {},
    onHideHint: () -> Unit = {},
    onEditorFocused: () -> Unit = {},
    onOpenModels: () -> Unit = {},
    activeLessonLabel: String? = null,
    onOpenActiveLesson: (() -> Unit)? = null,
    nextLessonLabel: String? = null,
    onContinueToNextLesson: (() -> Unit)? = null,
    modifier: Modifier = Modifier
) {
    val isPassed = evaluationResult?.isPassed == true
    val clipboard = LocalClipboardManager.current
    val focusManager = LocalFocusManager.current
    val keyboardController = LocalSoftwareKeyboardController.current
    val outerScrollState = rememberScrollState()
    val editorFocusRequester = remember { FocusRequester() }
    val editorBringIntoViewRequester = remember { BringIntoViewRequester() }
    val coroutineScope = rememberCoroutineScope()

    LaunchedEffect(evaluationResult) {
        if (evaluationResult != null) {
            outerScrollState.animateScrollTo(outerScrollState.maxValue)
        }
    }

    var codeTfv by remember(task.id) { mutableStateOf(TextFieldValue(userCode)) }
    LaunchedEffect(userCode) {
        if (codeTfv.text != userCode) {
            val clampedCursor = codeTfv.selection.end.coerceIn(0, userCode.length)
            codeTfv = TextFieldValue(userCode, TextRange(clampedCursor))
        }
    }

    var autoPairEnabled by remember { mutableStateOf(true) }
    var aiInputFocused by remember { mutableStateOf(false) }

    val isImeVisible = WindowInsets.isImeVisible
    var wasImeVisible by remember { mutableStateOf(isImeVisible) }

    // Auto-compact expanded sections and scroll editor into view when keyboard opens for coding
    LaunchedEffect(isImeVisible) {
        if (isImeVisible && !wasImeVisible && !aiInputFocused) {
            onEditorFocused()
            editorBringIntoViewRequester.bringIntoView()
        }
        wasImeVisible = isImeVisible
    }

    Column(
        modifier = modifier
            .fillMaxSize()
            .background(PyBackground)
    ) {
        // Vertically Scrollable Task Workspace (no nested verticalScroll conflicts)
        Column(
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth()
                .verticalScroll(outerScrollState)
                .padding(horizontal = 10.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            if (!activeLessonLabel.isNullOrBlank() && !isImeVisible) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(6.dp))
                        .background(PyCardBackground)
                        .border(1.dp, PySurfaceBorderSubtle, RoundedCornerShape(6.dp))
                        .then(
                            if (onOpenActiveLesson != null) Modifier.clickable { onOpenActiveLesson() }
                            else Modifier
                        )
                        .padding(horizontal = 10.dp, vertical = 6.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "LESSON: $activeLessonLabel",
                        fontFamily = FontFamily.Monospace,
                        fontSize = 11.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = PyAccentText,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f)
                    )
                    if (onOpenActiveLesson != null) {
                        Text(
                            text = "VIEW",
                            fontFamily = FontFamily.Monospace,
                            fontSize = 10.sp,
                            fontWeight = FontWeight.Bold,
                            color = PyTextSecondary
                        )
                    }
                }
            }
            // Task Progress Indicator + Previous / Next Navigation
            if (progressionItems.isNotEmpty() && !isImeVisible) {
                var lockedNotice by remember(task.id) { mutableStateOf<String?>(null) }
                val currentIdx = progressionItems.indexOfFirst { it.task.id == task.id }.coerceAtLeast(0)
                val completedCount = progressionItems.count { it.status == TaskUnlockStatus.COMPLETED }
                val prevItem = progressionItems.getOrNull(currentIdx - 1)
                val nextItem = progressionItems.getOrNull(currentIdx + 1)

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "TASK ${currentIdx + 1} OF ${progressionItems.size} · $completedCount COMPLETED",
                        fontFamily = FontFamily.Monospace,
                        fontSize = 10.sp,
                        fontWeight = FontWeight.Bold,
                        color = PyTextSecondary
                    )
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        if (prevItem != null) {
                            Text(
                                text = "← PREV",
                                fontFamily = FontFamily.Monospace,
                                fontSize = 10.sp,
                                fontWeight = FontWeight.Bold,
                                color = PyAccentText,
                                modifier = Modifier
                                    .clip(RoundedCornerShape(4.dp))
                                    .background(PyCardBackground)
                                    .border(1.dp, PySurfaceBorder, RoundedCornerShape(4.dp))
                                    .clickable {
                                        lockedNotice = null
                                        onSelectTask(prevItem.task)
                                    }
                                    .padding(horizontal = 7.dp, vertical = 3.dp)
                            )
                        }
                        if (nextItem != null) {
                            val nextLocked = nextItem.status == TaskUnlockStatus.LOCKED
                            Text(
                                text = if (nextLocked) "NEXT 🔒" else "NEXT →",
                                fontFamily = FontFamily.Monospace,
                                fontSize = 10.sp,
                                fontWeight = FontWeight.Bold,
                                color = if (nextLocked) PyTextMuted else PyAccentText,
                                modifier = Modifier
                                    .clip(RoundedCornerShape(4.dp))
                                    .background(PyCardBackground)
                                    .border(1.dp, PySurfaceBorder, RoundedCornerShape(4.dp))
                                    .clickable {
                                        if (nextLocked) {
                                            lockedNotice = nextItem.lockReason
                                                ?: "Complete the current lesson and task to unlock ${nextItem.task.id}."
                                        } else {
                                            lockedNotice = null
                                            onSelectTask(nextItem.task)
                                        }
                                    }
                                    .padding(horizontal = 7.dp, vertical = 3.dp)
                            )
                        }
                    }
                }
                LinearProgressIndicator(
                    progress = { (completedCount.toFloat() / progressionItems.size.coerceAtLeast(1)).coerceIn(0f, 1f) },
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(3.dp)
                        .clip(RoundedCornerShape(2.dp)),
                    color = PySignalOrange,
                    trackColor = PySurfaceBorderSubtle
                )

                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    progressionItems.forEach { item ->
                        val isCurrent = item.task.id == task.id
                        val isLocked = item.status == TaskUnlockStatus.LOCKED
                        val isDone = item.status == TaskUnlockStatus.COMPLETED
                        val borderColor = when {
                            isCurrent -> PySignalOrange
                            isDone -> PyStatusSuccess.copy(alpha = 0.6f)
                            else -> PySurfaceBorder
                        }
                        Row(
                            modifier = Modifier
                                .height(28.dp)
                                .clip(RoundedCornerShape(6.dp))
                                .background(if (isCurrent) PyCardElevated else PyCardBackground)
                                .border(1.dp, borderColor, RoundedCornerShape(6.dp))
                                .clickable {
                                    if (isLocked) {
                                        lockedNotice = item.lockReason ?: "Complete the previous lesson and task to unlock ${item.task.id}."
                                    } else {
                                        lockedNotice = null
                                        onSelectTask(item.task)
                                    }
                                }
                                .padding(horizontal = 8.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            Text(
                                text = item.task.id,
                                fontFamily = FontFamily.Monospace,
                                fontSize = 10.sp,
                                fontWeight = if (isCurrent) FontWeight.Bold else FontWeight.Medium,
                                color = when {
                                    isLocked -> PyTextMuted
                                    isDone -> PyStatusSuccess
                                    isCurrent -> PySignalOrange
                                    else -> PyTextPrimary
                                }
                            )
                            if (isDone) {
                                Icon(Icons.Default.Check, contentDescription = "Completed", tint = PyStatusSuccess, modifier = Modifier.size(11.dp))
                            } else if (isLocked) {
                                Icon(Icons.Default.Lock, contentDescription = "Locked", tint = PyTextMuted, modifier = Modifier.size(11.dp))
                            }
                        }
                    }
                }
                if (lockedNotice != null) {
                    Text(
                        text = lockedNotice!!,
                        style = PyTypography.labelSmall,
                        color = PySoftAmber,
                        modifier = Modifier.padding(top = 4.dp)
                    )
                }
            }

            // Compact Restore Strip for any hidden sections
            val showTaskRestore = tutorState.taskCardState == SectionVisibility.HIDDEN
            val showHintRestore = task.hints.isNotEmpty() &&
                tutorState.hintState == SectionVisibility.HIDDEN &&
                tutorState.taskCardState != SectionVisibility.EXPANDED
            val showTutorRestore = tutorState.panelState == TaskTutorPanelState.HIDDEN && tutorState.responseText.isNotBlank()
            if (showTaskRestore || showHintRestore || showTutorRestore) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    if (showTaskRestore) {
                        RestoreChip(
                            label = "SHOW TASK",
                            contentDesc = "Show task",
                            onClick = onShowTask
                        )
                    }
                    if (showHintRestore) {
                        RestoreChip(
                            label = if (tutorState.hintRevealed) "SHOW HINT" else "SHOW HINT (${task.hints.size})",
                            contentDesc = "Show hint",
                            onClick = onShowHint
                        )
                    }
                    if (showTutorRestore) {
                        RestoreChip(
                            label = "ASK AI TUTOR",
                            contentDesc = "Show AI Tutor",
                            onClick = onRequestHint,
                            accent = true
                        )
                    }
                }
            }

            // 1. Independent Task Card (EXPANDED / COLLAPSED / HIDDEN)
            if (tutorState.taskCardState != SectionVisibility.HIDDEN) {
                CollapsibleTaskInfoCard(
                    task = task,
                    isPassed = isPassed,
                    visibility = tutorState.taskCardState,
                    hintState = tutorState.hintState,
                    onToggleCollapse = onToggleTaskCollapse,
                    onHide = onHideTask,
                    onShowHint = onShowHint
                )
            }

            // 2. Independent Hint Section (EXPANDED / COLLAPSED / HIDDEN)
            if (task.hints.isNotEmpty() && tutorState.hintState != SectionVisibility.HIDDEN) {
                CollapsibleHintCard(
                    hintText = task.hints.first(),
                    visibility = tutorState.hintState,
                    usageCount = tutorState.hintUsageCount,
                    onToggleCollapse = onToggleHintCollapse,
                    onHide = onHideHint
                )
            }

            // 3. Independent AI Tutor Card (EXPANDED / COLLAPSED / HIDDEN)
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
                    onInputFocusChanged = { focused -> aiInputFocused = focused }
                )
            }

            // 4. Primary Python Code Editor (with BringIntoView, line numbers, syntax highlighting)
            val lines = codeTfv.text.lines()
            val cursorPos = codeTfv.selection.start.coerceIn(0, codeTfv.text.length)
            val cursorLine = codeTfv.text.substring(0, cursorPos).count { it == '\n' } + 1

            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = if (isImeVisible) 180.dp else 220.dp)
                    .bringIntoViewRequester(editorBringIntoViewRequester)
                    .clip(RoundedCornerShape(10.dp))
                    .background(PyBackgroundSecondary)
                    .border(1.dp, PySurfaceBorder, RoundedCornerShape(10.dp))
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(PyCardElevated)
                        .padding(horizontal = 10.dp, vertical = 5.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Text(
                            text = "SOLUTION.PY · LN $cursorLine",
                            fontFamily = FontFamily.Monospace,
                            fontSize = 10.sp,
                            fontWeight = FontWeight.SemiBold,
                            color = PyTextSecondary
                        )
                        if (evaluationResult != null) {
                            PyBadge(
                                text = if (evaluationResult.isPassed) "PASSED +${evaluationResult.earnedXp} XP" else "FAILED",
                                color = if (evaluationResult.isPassed) PyStatusSuccess else PyStatusError
                            )
                        }
                    }
                    if (isImeVisible) {
                        Row(
                            modifier = Modifier
                                .clip(RoundedCornerShape(5.dp))
                                .background(PySignalOrange)
                                .clickable(enabled = !isRunningTests) {
                                    focusManager.clearFocus()
                                    keyboardController?.hide()
                                    onRunTests()
                                }
                                .padding(horizontal = 8.dp, vertical = 3.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(3.dp)
                        ) {
                            Icon(
                                Icons.Default.PlayArrow,
                                contentDescription = "Run Tests",
                                tint = PyTextPrimary,
                                modifier = Modifier.size(13.dp)
                            )
                            Text(
                                text = if (isRunningTests) "..." else "RUN",
                                fontFamily = FontFamily.Monospace,
                                fontSize = 10.sp,
                                fontWeight = FontWeight.Bold,
                                color = PyTextPrimary
                            )
                        }
                    }
                }

                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = if (isImeVisible) 150.dp else 190.dp)
                        .padding(10.dp)
                ) {
                    Column(
                        modifier = Modifier.padding(end = 10.dp),
                        horizontalAlignment = Alignment.End
                    ) {
                        lines.indices.forEach { idx ->
                            val isCurrent = (idx + 1) == cursorLine
                            Text(
                                text = "${idx + 1}",
                                color = if (isCurrent) PySignalOrange else PyTextMuted,
                                fontFamily = FontFamily.Monospace,
                                fontWeight = if (isCurrent) FontWeight.Bold else FontWeight.Normal,
                                fontSize = 12.sp,
                                lineHeight = 19.sp
                            )
                        }
                    }
                    Box(
                        modifier = Modifier
                            .width(1.dp)
                            .height((lines.size.coerceAtLeast(1) * 19).dp)
                            .background(PySurfaceBorderSubtle)
                    )
                    Spacer(modifier = Modifier.width(10.dp))
                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .horizontalScroll(rememberScrollState())
                    ) {
                        BasicTextField(
                            value = codeTfv,
                            onValueChange = { next ->
                                codeTfv = next
                                if (next.text != userCode) {
                                    onCodeChange(next.text)
                                }
                            },
                            textStyle = PyCodeStyle.copy(color = PyTextPrimary),
                            cursorBrush = SolidColor(PySignalOrange),
                            visualTransformation = {
                                TransformedText(
                                    PythonSyntaxHighlighter.highlight(it.text),
                                    OffsetMapping.Identity
                                )
                            },
                            modifier = Modifier
                                .widthIn(min = 500.dp)
                                .defaultMinSize(minHeight = 160.dp)
                                .focusRequester(editorFocusRequester)
                                .onFocusChanged { focusState ->
                                    if (focusState.isFocused) {
                                        aiInputFocused = false
                                        onEditorFocused()
                                        coroutineScope.launch {
                                            editorBringIntoViewRequester.bringIntoView()
                                        }
                                    }
                                }
                        )
                    }
                }
            }

            // 5. Verification / Test Output Card
            if (evaluationResult != null) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(10.dp))
                        .background(PyCardBackground)
                        .border(
                            1.dp,
                            if (evaluationResult.isPassed) PyStatusSuccess.copy(alpha = 0.6f) else PyStatusError.copy(alpha = 0.6f),
                            RoundedCornerShape(10.dp)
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
                            text = if (evaluationResult.isPassed) {
                                "TASK COMPLETED! (+${evaluationResult.earnedXp} XP)"
                            } else {
                                "TESTS FAILED"
                            },
                            fontFamily = FontFamily.Monospace,
                            fontSize = 11.sp,
                            fontWeight = FontWeight.Bold,
                            color = if (evaluationResult.isPassed) PyStatusSuccess else PyStatusError
                        )
                        Spacer(modifier = Modifier.height(2.dp))
                        Text(
                            text = evaluationResult.feedbackMessage,
                            style = PyTypography.bodyMedium,
                            color = PyTextPrimary
                        )
                        if (evaluationResult.actualOutput.isNotBlank() || !evaluationResult.isPassed) {
                            Spacer(modifier = Modifier.height(6.dp))
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(6.dp))
                                    .background(PyTerminalSurface)
                                    .border(1.dp, PySurfaceBorderSubtle, RoundedCornerShape(6.dp))
                                    .padding(8.dp),
                                verticalArrangement = Arrangement.spacedBy(2.dp)
                            ) {
                                Text(
                                    text = "OUTPUT: ${evaluationResult.actualOutput.ifBlank { "(empty)" }}",
                                    fontFamily = FontFamily.Monospace,
                                    fontSize = 11.sp,
                                    color = if (evaluationResult.isPassed) PyStatusSuccess else PyStatusError
                                )
                                if (!evaluationResult.isPassed && evaluationResult.expectedOutput.isNotBlank()) {
                                    Text(
                                        text = "EXPECTED: ${evaluationResult.expectedOutput}",
                                        fontFamily = FontFamily.Monospace,
                                        fontSize = 11.sp,
                                        color = PyTextSecondary
                                    )
                                }
                            }
                        }
                        if (evaluationResult.isPassed && (onContinueToNextLesson != null || nextUnlockedTask != null)) {
                            Spacer(modifier = Modifier.height(6.dp))
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                if (onContinueToNextLesson != null && !nextLessonLabel.isNullOrBlank()) {
                                    Row(
                                        modifier = Modifier
                                            .clip(RoundedCornerShape(6.dp))
                                            .background(PySignalOrange)
                                            .clickable { onContinueToNextLesson() }
                                            .padding(horizontal = 10.dp, vertical = 6.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                                    ) {
                                        Text(
                                            text = nextLessonLabel,
                                            fontFamily = FontFamily.Monospace,
                                            fontSize = 10.sp,
                                            fontWeight = FontWeight.Bold,
                                            color = PyOnAccent,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                        Icon(Icons.Default.PlayArrow, contentDescription = null, tint = PyOnAccent, modifier = Modifier.size(14.dp))
                                    }
                                }
                                if (nextUnlockedTask != null) {
                                    val usePrimary = onContinueToNextLesson == null || nextLessonLabel.isNullOrBlank()
                                    Row(
                                        modifier = Modifier
                                            .clip(RoundedCornerShape(6.dp))
                                            .background(if (usePrimary) PySignalOrange else PyCardElevated)
                                            .border(
                                                1.dp,
                                                if (usePrimary) PySignalOrange else PySurfaceBorder,
                                                RoundedCornerShape(6.dp)
                                            )
                                            .clickable { onNextTask() }
                                            .padding(horizontal = 10.dp, vertical = 6.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                                    ) {
                                        Text(
                                            text = "NEXT TASK: ${nextUnlockedTask.id}",
                                            fontFamily = FontFamily.Monospace,
                                            fontSize = 10.sp,
                                            fontWeight = FontWeight.Bold,
                                            color = if (usePrimary) PyOnAccent else PyTextPrimary
                                        )
                                        Icon(
                                            Icons.Default.PlayArrow,
                                            contentDescription = null,
                                            tint = if (usePrimary) PyOnAccent else PyTextPrimary,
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

        // Compact Programming Shortcut Toolbar (always docked directly above keyboard when open)
        PySymbolKeyboardBar(
            autoPairEnabled = autoPairEnabled,
            onToggleAutoPair = {
                autoPairEnabled = !autoPairEnabled
                editorFocusRequester.requestFocus()
            },
            onSymbolClick = { symbol ->
                val updated = applyTaskShortcut(codeTfv, symbol, autoPairEnabled)
                codeTfv = updated
                if (updated.text != userCode) {
                    onCodeChange(updated.text)
                }
                editorFocusRequester.requestFocus()
            }
        )

        // Action Footer (hidden while keyboard is open so editor & shortcut bar have maximum viewport)
        if (!isImeVisible) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(PyBackgroundSecondary)
                    .border(1.dp, PySurfaceBorderSubtle)
                    .padding(
                        start = 12.dp,
                        top = 8.dp,
                        end = 12.dp,
                        bottom = 8.dp + com.pymentor.ai.ui.components.LocalFloatingBottomNavHeight.current
                    ),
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
}

@Composable
private fun RestoreChip(
    label: String,
    contentDesc: String,
    onClick: () -> Unit,
    accent: Boolean = false
) {
    Box(
        modifier = Modifier
            .height(30.dp)
            .clip(RoundedCornerShape(7.dp))
            .background(PyCardElevated)
            .border(1.dp, if (accent) PySignalOrange else PySurfaceBorder, RoundedCornerShape(7.dp))
            .clickable { onClick() }
            .semantics { contentDescription = contentDesc }
            .padding(horizontal = 10.dp),
        contentAlignment = Alignment.Center
    ) {
        Text(
            text = label,
            fontFamily = FontFamily.Monospace,
            fontSize = 10.sp,
            fontWeight = FontWeight.Bold,
            color = if (accent) PySignalOrange else PyTextPrimary
        )
    }
}

@Composable
private fun CollapsibleTaskInfoCard(
    task: TaskChallenge,
    isPassed: Boolean,
    visibility: SectionVisibility,
    hintState: SectionVisibility,
    onToggleCollapse: () -> Unit,
    onHide: () -> Unit,
    onShowHint: () -> Unit
) {
    val isCollapsed = visibility == SectionVisibility.COLLAPSED
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(10.dp))
            .background(PyCardBackground)
            .border(1.dp, PySurfaceBorder, RoundedCornerShape(10.dp))
            .padding(horizontal = 10.dp, vertical = 7.dp)
    ) {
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
                PulsingStatusDot(
                    color = if (isPassed) PyStatusSuccess else PySignalOrange,
                    isPulsing = false,
                    size = 6.dp
                )
                Text(
                    text = if (isCollapsed) {
                        "${task.id.uppercase()} · ${task.title.uppercase()}"
                    } else {
                        "${task.id.uppercase()} / ${task.topic.uppercase()}"
                    },
                    fontFamily = FontFamily.Monospace,
                    fontSize = 10.sp,
                    fontWeight = FontWeight.Bold,
                    color = PyTextSecondary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }

            Row(
                horizontalArrangement = Arrangement.spacedBy(2.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                if (isCollapsed) {
                    PyBadge(text = "${task.xp} XP", color = PySoftAmber)
                }
                val taskCollapseDesc = if (isCollapsed) "Expand task" else "Collapse task"
                IconButton(
                    onClick = onToggleCollapse,
                    modifier = Modifier
                        .size(36.dp)
                        .semantics { contentDescription = taskCollapseDesc }
                ) {
                    Icon(
                        imageVector = if (isCollapsed) Icons.Default.ExpandMore else Icons.Default.ExpandLess,
                        contentDescription = taskCollapseDesc,
                        tint = PyTextSecondary,
                        modifier = Modifier.size(18.dp)
                    )
                }
                IconButton(
                    onClick = onHide,
                    modifier = Modifier
                        .size(36.dp)
                        .semantics { contentDescription = "Hide task" }
                ) {
                    Icon(
                        imageVector = Icons.Default.Close,
                        contentDescription = "Hide task",
                        tint = PyTextSecondary,
                        modifier = Modifier.size(16.dp)
                    )
                }
            }
        }

        AnimatedVisibility(visible = !isCollapsed) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(top = 4.dp, bottom = 2.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Text(
                    text = task.title,
                    style = PyTypography.titleMedium.copy(lineHeight = 22.sp),
                    fontWeight = FontWeight.Bold,
                    color = PyTextPrimary,
                    maxLines = 3,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.fillMaxWidth()
                )
                @OptIn(ExperimentalLayoutApi::class)
                FlowRow(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    PyBadge(text = "XP: ${task.xp}", color = PySoftAmber)
                    PyBadge(text = task.difficulty.uppercase(), color = PyStatusInfo)
                    PyBadge(
                        text = if (isPassed) "COMPLETED" else "NOT COMPLETED",
                        color = if (isPassed) PyStatusSuccess else PyTextMuted
                    )
                }
                Text(
                    text = task.instructions,
                    style = PyTypography.bodyMedium,
                    color = PyTextPrimary
                )
                if (task.hints.isNotEmpty() && hintState == SectionVisibility.HIDDEN) {
                    Row(
                        modifier = Modifier
                            .height(30.dp)
                            .clip(RoundedCornerShape(7.dp))
                            .background(PyCardElevated)
                            .border(1.dp, PySurfaceBorder, RoundedCornerShape(7.dp))
                            .clickable { onShowHint() }
                            .semantics { contentDescription = "Show hint" }
                            .padding(horizontal = 10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(5.dp)
                    ) {
                        Icon(
                            Icons.Default.Lightbulb,
                            contentDescription = null,
                            tint = PySoftAmber,
                            modifier = Modifier.size(14.dp)
                        )
                        Text(
                            text = "SHOW HINT (${task.hints.size})",
                            fontFamily = FontFamily.Monospace,
                            fontSize = 10.sp,
                            fontWeight = FontWeight.Bold,
                            color = PyTextPrimary
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun CollapsibleHintCard(
    hintText: String,
    visibility: SectionVisibility,
    usageCount: Int,
    onToggleCollapse: () -> Unit,
    onHide: () -> Unit
) {
    val isCollapsed = visibility == SectionVisibility.COLLAPSED
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(10.dp))
            .background(PyCardBackground)
            .border(1.dp, PySoftAmber.copy(alpha = 0.45f), RoundedCornerShape(10.dp))
            .padding(horizontal = 10.dp, vertical = 6.dp)
    ) {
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
                Icon(
                    Icons.Default.Lightbulb,
                    contentDescription = null,
                    tint = PySoftAmber,
                    modifier = Modifier.size(14.dp)
                )
                Text(
                    text = if (usageCount > 0) "HINT 01 · REVEALED ($usageCount)" else "HINT 01 · AVAILABLE",
                    fontFamily = FontFamily.Monospace,
                    fontSize = 10.sp,
                    fontWeight = FontWeight.Bold,
                    color = PySoftAmber,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
            Row(
                horizontalArrangement = Arrangement.spacedBy(2.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                val hintCollapseDesc = if (isCollapsed) "Expand hint" else "Collapse hint"
                IconButton(
                    onClick = onToggleCollapse,
                    modifier = Modifier
                        .size(36.dp)
                        .semantics { contentDescription = hintCollapseDesc }
                ) {
                    Icon(
                        imageVector = if (isCollapsed) Icons.Default.ExpandMore else Icons.Default.ExpandLess,
                        contentDescription = hintCollapseDesc,
                        tint = PyTextSecondary,
                        modifier = Modifier.size(18.dp)
                    )
                }
                IconButton(
                    onClick = onHide,
                    modifier = Modifier
                        .size(36.dp)
                        .semantics { contentDescription = "Hide hint" }
                ) {
                    Icon(
                        imageVector = Icons.Default.Close,
                        contentDescription = "Hide hint",
                        tint = PyTextSecondary,
                        modifier = Modifier.size(16.dp)
                    )
                }
            }
        }

        AnimatedVisibility(visible = !isCollapsed) {
            Text(
                text = hintText,
                style = PyTypography.bodyMedium,
                color = PySoftAmber,
                modifier = Modifier.padding(top = 4.dp, bottom = 4.dp)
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
    onInputFocusChanged: (Boolean) -> Unit,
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
            .fillMaxWidth()
            .clip(RoundedCornerShape(10.dp))
            .background(PyCardBackground)
            .border(1.dp, PySurfaceBorder, RoundedCornerShape(10.dp))
            .padding(horizontal = 10.dp, vertical = 6.dp)
    ) {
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

        AnimatedVisibility(visible = !isCollapsed) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(top = 4.dp, bottom = 4.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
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
                        Text(
                            text = "AI TUTOR IS THINKING...",
                            fontFamily = FontFamily.Monospace,
                            fontSize = 11.sp,
                            color = PySignalOrange,
                            modifier = Modifier.padding(vertical = 4.dp)
                        )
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
                        Text(
                            text = tutorState.responseText,
                            style = PyTypography.bodyMedium.copy(lineHeight = 19.sp),
                            color = PyTextPrimary
                        )

                        Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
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
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .onFocusChanged { onInputFocusChanged(it.isFocused) }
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

private fun applyTaskShortcut(
    tfv: TextFieldValue,
    symbol: String,
    autoPairEnabled: Boolean
): TextFieldValue {
    val text = tfv.text
    val start = tfv.selection.min.coerceIn(0, text.length)
    val end = tfv.selection.max.coerceIn(0, text.length)

    if (symbol == "Indent") {
        val lineStart = text.lastIndexOf('\n', (start - 1).coerceAtLeast(0)).let { if (it == -1) 0 else it + 1 }
        val newText = text.substring(0, lineStart) + "    " + text.substring(lineStart)
        return TextFieldValue(newText, TextRange(start + 4, end + 4))
    }
    if (symbol == "Dedent") {
        val lineStart = text.lastIndexOf('\n', (start - 1).coerceAtLeast(0)).let { if (it == -1) 0 else it + 1 }
        var spaces = 0
        while (spaces < 4 && lineStart + spaces < text.length && text[lineStart + spaces] == ' ') {
            spaces++
        }
        if (spaces == 0) return tfv
        val newText = text.removeRange(lineStart, lineStart + spaces)
        return TextFieldValue(newText, TextRange((start - spaces).coerceAtLeast(lineStart), (end - spaces).coerceAtLeast(lineStart)))
    }

    val insertText = when {
        symbol == "Tab" -> "    "
        autoPairEnabled && symbol == "(" -> "()"
        autoPairEnabled && symbol == "[" -> "[]"
        autoPairEnabled && symbol == "{" -> "{}"
        autoPairEnabled && symbol == "\"" -> "\"\""
        autoPairEnabled && symbol == "'" -> "''"
        else -> symbol
    }
    val cursorOffset = when {
        autoPairEnabled && symbol in listOf("(", "[", "{", "\"", "'") -> start + 1
        else -> start + insertText.length
    }
    val newText = text.replaceRange(start, end, insertText)
    return TextFieldValue(newText, TextRange(cursorOffset))
}
