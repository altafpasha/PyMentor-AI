package com.pymentor.ai.ui.screens.ide

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Redo
import androidx.compose.material.icons.automirrored.filled.Send
import androidx.compose.material.icons.automirrored.filled.Undo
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
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.OffsetMapping
import androidx.compose.ui.text.input.TextFieldValue
import androidx.compose.ui.text.input.TransformedText
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.pymentor.ai.feature.ide.IdeUiState
import com.pymentor.ai.feature.ide.PythonSyntaxHighlighter
import com.pymentor.ai.feature.tutor.TutorChatState
import com.pymentor.ai.prompts.AiAction
import com.pymentor.ai.prompts.TutorMode
import com.pymentor.ai.ui.components.*
import com.pymentor.ai.ui.theme.*

private enum class IdeWorkspacePanel(val label: String) {
    NONE(""),
    OUTPUT("OUTPUT"),
    TERMINAL("TERMINAL"),
    PROBLEMS("PROBLEMS"),
    AI("AI")
}

private val workspaceTabs = listOf(
    IdeWorkspacePanel.OUTPUT,
    IdeWorkspacePanel.TERMINAL,
    IdeWorkspacePanel.PROBLEMS,
    IdeWorkspacePanel.AI
)

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun MobileIdeScreen(
    state: IdeUiState,
    tutorState: TutorChatState = TutorChatState(),
    isModelReady: Boolean = false,
    editorFontSizeSp: Int = 14,
    showLineNumbers: Boolean = true,
    syntaxHighlighting: Boolean = true,
    wordWrap: Boolean = false,
    onTextFieldValueChange: (TextFieldValue) -> Unit,
    onInsertShortcut: (String) -> Unit,
    onToggleAutoPair: () -> Unit = {},
    onUndo: () -> Unit,
    onRedo: () -> Unit,
    onSearchQueryChange: (String) -> Unit = {},
    onReplaceQueryChange: (String) -> Unit = {},
    onReplaceNext: () -> Unit = {},
    onRunCode: () -> Unit,
    onStopCode: () -> Unit,
    onRestartCode: () -> Unit = {},
    onSubmitTerminalInput: (String) -> Unit = {},
    onSendTerminalEof: () -> Unit = {},
    onClearTerminal: () -> Unit = {},
    onApplyAiDiff: () -> Unit,
    onRejectAiDiff: () -> Unit,
    onProposeAiDiff: (String, String, String) -> Unit = { _, _, _ -> },
    onAskAiMentor: (TutorMode, String) -> Unit = { _, _ -> },
    onRunAiAction: ((AiAction, String) -> Unit)? = null,
    onStopAiGeneration: () -> Unit = {},
    onExitQuiz: () -> Unit = {},
    onOpenFiles: (() -> Unit)? = null,
    activeLessonLabel: String? = null,
    onOpenActiveLesson: (() -> Unit)? = null,
    modifier: Modifier = Modifier
) {
    var activePanel by remember { mutableStateOf(IdeWorkspacePanel.NONE) }
    var isPanelExpanded by remember { mutableStateOf(false) }
    var showSearchBar by remember { mutableStateOf(false) }
    var showOverflowMenu by remember { mutableStateOf(false) }
    var aiInputFocused by remember { mutableStateOf(false) }
    var terminalInputFocused by remember { mutableStateOf(false) }

    val isImeVisible = WindowInsets.isImeVisible
    var wasImeVisible by remember { mutableStateOf(isImeVisible) }

    // Auto-collapse bottom workspace when the keyboard opens for coding (not terminal/AI input)
    LaunchedEffect(isImeVisible) {
        if (isImeVisible && !wasImeVisible && !aiInputFocused && !terminalInputFocused) {
            activePanel = IdeWorkspacePanel.NONE
        }
        if (!isImeVisible) {
            terminalInputFocused = false
        }
        wasImeVisible = isImeVisible
    }

    // Automatically surface TERMINAL when code execution starts or waits for input
    LaunchedEffect(state.isRunning, state.isWaitingForInput) {
        if ((state.isRunning || state.isWaitingForInput) && activePanel == IdeWorkspacePanel.NONE) {
            activePanel = IdeWorkspacePanel.TERMINAL
        }
    }

    val editorFocusRequester = remember { FocusRequester() }
    val clipboard = LocalClipboardManager.current

    Column(
        modifier = modifier
            .fillMaxSize()
            .background(PyBackground)
            .padding(
                bottom = if (isImeVisible) 0.dp else com.pymentor.ai.ui.components.LocalFloatingBottomNavHeight.current
            )
    ) {
        // Compact Editor-First Top Toolbar
        if (!activeLessonLabel.isNullOrBlank() && !isImeVisible) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(PyBackgroundSecondary)
                    .border(1.dp, PySurfaceBorderSubtle)
                    .then(
                        if (onOpenActiveLesson != null) Modifier.clickable { onOpenActiveLesson() }
                        else Modifier
                    )
                    .padding(horizontal = 10.dp, vertical = 4.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "LESSON: $activeLessonLabel",
                    fontFamily = FontFamily.Monospace,
                    fontSize = 10.sp,
                    fontWeight = FontWeight.SemiBold,
                    color = PyAccentText,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f)
                )
                if (onOpenActiveLesson != null) {
                    Text(
                        text = "OPEN LESSON",
                        fontFamily = FontFamily.Monospace,
                        fontSize = 10.sp,
                        fontWeight = FontWeight.Bold,
                        color = PyTextSecondary
                    )
                }
            }
        }
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .background(PyBackgroundSecondary)
                .border(1.dp, PySurfaceBorderSubtle)
                .padding(horizontal = 8.dp, vertical = 5.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Row(
                modifier = Modifier
                    .weight(1f)
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                state.openFiles.forEachIndexed { index, file ->
                    val isSelected = index == state.activeFileIndex
                    Box(
                        modifier = Modifier
                            .clip(RoundedCornerShape(6.dp))
                            .background(if (isSelected) PyCardElevated else PyCardBackground)
                            .border(
                                1.dp,
                                if (isSelected) PySignalOrange else PySurfaceBorder,
                                RoundedCornerShape(6.dp)
                            )
                            .padding(horizontal = 8.dp, vertical = 4.dp)
                    ) {
                        Text(
                            text = file.name.uppercase() + (if (file.isModified) " *" else ""),
                            fontFamily = FontFamily.Monospace,
                            color = if (isSelected) PyTextPrimary else PyTextSecondary,
                            fontWeight = FontWeight.SemiBold,
                            fontSize = 10.sp,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
            }

            Row(
                horizontalArrangement = Arrangement.spacedBy(2.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                IconButton(onClick = onUndo, modifier = Modifier.size(30.dp)) {
                    Icon(
                        Icons.AutoMirrored.Filled.Undo,
                        contentDescription = "Undo",
                        tint = PyTextSecondary,
                        modifier = Modifier.size(17.dp)
                    )
                }
                IconButton(onClick = onRedo, modifier = Modifier.size(30.dp)) {
                    Icon(
                        Icons.AutoMirrored.Filled.Redo,
                        contentDescription = "Redo",
                        tint = PyTextSecondary,
                        modifier = Modifier.size(17.dp)
                    )
                }
                IconButton(onClick = { showSearchBar = !showSearchBar }, modifier = Modifier.size(30.dp)) {
                    Icon(
                        Icons.Default.Search,
                        contentDescription = "Find & Replace",
                        tint = if (showSearchBar) PySignalOrange else PyTextSecondary,
                        modifier = Modifier.size(17.dp)
                    )
                }
                IconButton(
                    onClick = {
                        activePanel = if (activePanel == IdeWorkspacePanel.AI) {
                            IdeWorkspacePanel.NONE
                        } else {
                            IdeWorkspacePanel.AI
                        }
                    },
                    modifier = Modifier.size(30.dp)
                ) {
                    Icon(
                        Icons.Default.Psychology,
                        contentDescription = "AI Mentor",
                        tint = if (activePanel == IdeWorkspacePanel.AI) PySignalOrange else PySoftAmber,
                        modifier = Modifier.size(17.dp)
                    )
                }
                Box {
                    IconButton(onClick = { showOverflowMenu = true }, modifier = Modifier.size(30.dp)) {
                        Icon(
                            Icons.Default.MoreVert,
                            contentDescription = "More Actions",
                            tint = PyTextSecondary,
                            modifier = Modifier.size(17.dp)
                        )
                    }
                    DropdownMenu(
                        expanded = showOverflowMenu,
                        onDismissRequest = { showOverflowMenu = false },
                        containerColor = PyCardElevated
                    ) {
                        if (onOpenFiles != null) {
                            DropdownMenuItem(
                                text = {
                                    Text("FILES", fontFamily = FontFamily.Monospace, fontSize = 11.sp, color = PyTextPrimary)
                                },
                                leadingIcon = {
                                    Icon(Icons.Default.FolderOpen, contentDescription = null, tint = PyTextSecondary, modifier = Modifier.size(16.dp))
                                },
                                onClick = {
                                    showOverflowMenu = false
                                    onOpenFiles()
                                }
                            )
                        }
                        DropdownMenuItem(
                            text = {
                                Text(
                                    "AUTO-PAIR: ${if (state.autoPairEnabled) "ON" else "OFF"}",
                                    fontFamily = FontFamily.Monospace,
                                    fontSize = 11.sp,
                                    color = if (state.autoPairEnabled) PySignalOrange else PyTextPrimary
                                )
                            },
                            leadingIcon = {
                                Icon(Icons.Default.Code, contentDescription = null, tint = PyTextSecondary, modifier = Modifier.size(16.dp))
                            },
                            onClick = {
                                showOverflowMenu = false
                                onToggleAutoPair()
                            }
                        )
                        DropdownMenuItem(
                            text = {
                                Text("TERMINAL", fontFamily = FontFamily.Monospace, fontSize = 11.sp, color = PyTextPrimary)
                            },
                            leadingIcon = {
                                Icon(Icons.Default.Terminal, contentDescription = null, tint = PyTextSecondary, modifier = Modifier.size(16.dp))
                            },
                            onClick = {
                                showOverflowMenu = false
                                activePanel = if (activePanel == IdeWorkspacePanel.TERMINAL) IdeWorkspacePanel.NONE else IdeWorkspacePanel.TERMINAL
                            }
                        )
                    }
                }
                Spacer(modifier = Modifier.width(2.dp))
                val runBg = if (state.isRunning) PyStatusError else PySignalOrange
                Row(
                    modifier = Modifier
                        .height(30.dp)
                        .clip(RoundedCornerShape(7.dp))
                        .background(runBg)
                        .clickable {
                            if (state.isRunning) {
                                onStopCode()
                            } else {
                                activePanel = IdeWorkspacePanel.TERMINAL
                                onRunCode()
                            }
                        }
                        .padding(horizontal = 10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    Icon(
                        if (state.isRunning) Icons.Default.Stop else Icons.Default.PlayArrow,
                        contentDescription = if (state.isRunning) "Stop" else "Run",
                        tint = PyTextPrimary,
                        modifier = Modifier.size(15.dp)
                    )
                    Text(
                        text = if (state.isRunning) "STOP" else "RUN",
                        fontFamily = FontFamily.Monospace,
                        fontWeight = FontWeight.Bold,
                        fontSize = 11.sp,
                        color = PyTextPrimary,
                        letterSpacing = 0.6.sp
                    )
                }
            }
        }

        // Collapsible Find & Replace Bar
        AnimatedVisibility(visible = showSearchBar) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(PyCardBackground)
                    .border(1.dp, PySurfaceBorderSubtle)
                    .padding(horizontal = 8.dp, vertical = 5.dp),
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                OutlinedTextField(
                    value = state.searchQuery,
                    onValueChange = onSearchQueryChange,
                    placeholder = { Text("Find...", fontSize = 11.sp, color = PyTextMuted) },
                    colors = pyOutlinedTextFieldColors(),
                    singleLine = true,
                    textStyle = PyCodeStyle.copy(fontSize = 12.sp),
                    modifier = Modifier.weight(1f)
                )
                OutlinedTextField(
                    value = state.replaceQuery,
                    onValueChange = onReplaceQueryChange,
                    placeholder = { Text("Replace...", fontSize = 11.sp, color = PyTextMuted) },
                    colors = pyOutlinedTextFieldColors(),
                    singleLine = true,
                    textStyle = PyCodeStyle.copy(fontSize = 12.sp),
                    modifier = Modifier.weight(1f)
                )
                PyButton(text = "Replace", onClick = onReplaceNext, isPrimary = false, modifier = Modifier.height(34.dp))
            }
        }

        // Primary Authoritative Single-Source-of-Truth Code Editor
        val activeTfv = state.activeFile?.textFieldValue ?: TextFieldValue("")
        val lines = activeTfv.text.lines()

        Box(
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth()
                .background(PyBackground)
        ) {
            Row(
                modifier = Modifier
                    .fillMaxSize()
                    .verticalScroll(rememberScrollState())
                    .padding(horizontal = 8.dp, vertical = 8.dp)
            ) {
                val codeFontSize = editorFontSizeSp.coerceIn(11, 22).sp
                val codeLineHeight = (editorFontSizeSp.coerceIn(11, 22) + 6).sp

                if (showLineNumbers) {
                    Column(
                        modifier = Modifier.padding(end = 10.dp),
                        horizontalAlignment = Alignment.End
                    ) {
                        lines.indices.forEach { idx ->
                            val isCurrentLine = (idx + 1) == state.cursorLineNumber
                            Text(
                                text = "${idx + 1}",
                                color = if (isCurrentLine) PySignalOrange else PyTextMuted,
                                fontFamily = FontFamily.Monospace,
                                fontWeight = if (isCurrentLine) FontWeight.Bold else FontWeight.Normal,
                                fontSize = (editorFontSizeSp.coerceIn(11, 22) - 1).sp,
                                lineHeight = codeLineHeight
                            )
                        }
                    }

                    Box(
                        modifier = Modifier
                            .width(1.dp)
                            .fillMaxHeight()
                            .background(PySurfaceBorderSubtle)
                    )
                    Spacer(modifier = Modifier.width(10.dp))
                }

                Box(
                    modifier = if (wordWrap) {
                        Modifier.weight(1f)
                    } else {
                        Modifier
                            .weight(1f)
                            .horizontalScroll(rememberScrollState())
                    }
                ) {
                    BasicTextField(
                        value = activeTfv,
                        onValueChange = onTextFieldValueChange,
                        textStyle = PyCodeStyle.copy(
                            color = PyTextPrimary,
                            fontSize = codeFontSize,
                            lineHeight = codeLineHeight
                        ),
                        cursorBrush = SolidColor(PySignalOrange),
                        modifier = (if (wordWrap) Modifier.fillMaxWidth() else Modifier.widthIn(min = 600.dp))
                            .focusRequester(editorFocusRequester)
                            .onFocusChanged { focusState ->
                                if (focusState.isFocused) {
                                    aiInputFocused = false
                                    terminalInputFocused = false
                                    if (isImeVisible && activePanel != IdeWorkspacePanel.NONE) {
                                        activePanel = IdeWorkspacePanel.NONE
                                    }
                                }
                            },
                        visualTransformation = {
                            if (syntaxHighlighting) {
                                TransformedText(
                                    PythonSyntaxHighlighter.highlight(it.text),
                                    OffsetMapping.Identity
                                )
                            } else {
                                TransformedText(
                                    AnnotatedString(it.text),
                                    OffsetMapping.Identity
                                )
                            }
                        }
                    )
                }
            }
        }

        // Compact Programming Shortcut Toolbar (sits directly above keyboard when IME is open)
        PySymbolKeyboardBar(
            autoPairEnabled = state.autoPairEnabled,
            onToggleAutoPair = {
                onToggleAutoPair()
                editorFocusRequester.requestFocus()
            },
            onSymbolClick = { symbol ->
                onInsertShortcut(symbol)
                editorFocusRequester.requestFocus()
            }
        )

        // Collapsible Bottom Workspace:
        // - When collapsed & keyboard closed: minimal 32.dp tab strip (OUTPUT | TERMINAL | PROBLEMS | AI)
        // - When open: compact proportional panel with expand/collapse controls
        if (activePanel != IdeWorkspacePanel.NONE) {
            val panelMaxHeight = when {
                isPanelExpanded -> 340.dp
                activePanel == IdeWorkspacePanel.TERMINAL || activePanel == IdeWorkspacePanel.OUTPUT -> 240.dp
                else -> 190.dp
            }
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = 120.dp, max = panelMaxHeight)
                    .background(PyBackgroundSecondary)
                    .border(1.dp, PySurfaceBorder)
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 8.dp, vertical = 4.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        workspaceTabs.forEach { tab ->
                            val selected = activePanel == tab
                            Column(
                                modifier = Modifier
                                    .clickable { activePanel = tab }
                                    .padding(horizontal = 4.dp, vertical = 2.dp),
                                horizontalAlignment = Alignment.CenterHorizontally
                            ) {
                                Text(
                                    text = tab.label,
                                    fontFamily = FontFamily.Monospace,
                                    fontSize = 10.sp,
                                    fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                                    color = if (selected) PySignalOrange else PyTextSecondary,
                                    letterSpacing = 0.8.sp
                                )
                                if (selected) {
                                    Spacer(modifier = Modifier.height(2.dp))
                                    Box(
                                        modifier = Modifier
                                            .width(22.dp)
                                            .height(2.dp)
                                            .background(PySignalOrange)
                                    )
                                }
                            }
                        }
                    }

                    Row(
                        horizontalArrangement = Arrangement.spacedBy(4.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        IconButton(
                            onClick = { isPanelExpanded = !isPanelExpanded },
                            modifier = Modifier.size(26.dp)
                        ) {
                            Icon(
                                if (isPanelExpanded) Icons.Default.KeyboardArrowDown else Icons.Default.KeyboardArrowUp,
                                contentDescription = if (isPanelExpanded) "Compact Panel" else "Expand Panel",
                                tint = PyTextSecondary,
                                modifier = Modifier.size(18.dp)
                            )
                        }
                        IconButton(
                            onClick = {
                                activePanel = IdeWorkspacePanel.NONE
                                aiInputFocused = false
                            },
                            modifier = Modifier.size(26.dp)
                        ) {
                            Icon(
                                Icons.Default.Close,
                                contentDescription = "Collapse Panel",
                                tint = PyTextSecondary,
                                modifier = Modifier.size(16.dp)
                            )
                        }
                    }
                }

                when (activePanel) {
                    IdeWorkspacePanel.AI -> {
                        InlineIdeAiMentorPanel(
                            fileName = state.activeFile?.name ?: "main.py",
                            cursorLine = state.cursorLineNumber,
                            selectedCode = state.selectedText,
                            liveCode = activeTfv.text,
                            activeLessonLabel = activeLessonLabel,
                            activeModelName = if (isModelReady) "Local Model" else "None",
                            hasErrors = state.terminalOutput.contains("Error") || (state.exitCode != null && state.exitCode != 0),
                            isModelReady = isModelReady,
                            tutorState = tutorState,
                            onRunAction = { action, prompt ->
                                if (onRunAiAction != null) {
                                    onRunAiAction(action, prompt)
                                } else {
                                    val fallbackMode = when (action) {
                                        AiAction.EXPLAIN -> TutorMode.EXPLAIN
                                        AiAction.HINT -> TutorMode.HINT
                                        AiAction.DEBUG -> TutorMode.DEBUG
                                        AiAction.TEACH -> TutorMode.LEARN
                                        AiAction.REVIEW -> TutorMode.REVIEW
                                        AiAction.QUIZ -> TutorMode.QUIZ
                                        AiAction.CHAT -> TutorMode.LEARN
                                    }
                                    onAskAiMentor(fallbackMode, prompt)
                                }
                            },
                            onStopGeneration = onStopAiGeneration,
                            onExitQuiz = onExitQuiz,
                            onCopyCode = { code -> clipboard.setText(AnnotatedString(code)) },
                            onInsertAtCursor = { code ->
                                onInsertShortcut(code)
                                editorFocusRequester.requestFocus()
                            },
                            onPreviewDiff = { proposed ->
                                onProposeAiDiff(activeTfv.text, proposed, "AI Mentor proposed code change (review before applying)")
                            },
                            onInputFocusChanged = { focused -> aiInputFocused = focused },
                            modifier = Modifier
                                .fillMaxWidth()
                                .weight(1f)
                        )
                    }

                    IdeWorkspacePanel.OUTPUT,
                    IdeWorkspacePanel.TERMINAL,
                    IdeWorkspacePanel.PROBLEMS -> {
                        val filteredOutput = when (activePanel) {
                            IdeWorkspacePanel.PROBLEMS -> state.terminalOutput.lines()
                                .filter { it.contains("stderr:") || it.contains("Error") || it.contains("[ERROR]") || it.contains("line ") }
                                .joinToString("\n")
                                .ifBlank { "No problems detected." }
                            else -> state.terminalOutput
                        }

                        PyTerminalConsole(
                            output = filteredOutput,
                            onStopExecution = onStopCode,
                            isRunning = state.isRunning,
                            exitCode = state.exitCode,
                            entries = if (activePanel == IdeWorkspacePanel.PROBLEMS) emptyList() else state.terminalEntries,
                            executionState = state.executionState,
                            inputPrompt = state.inputPrompt,
                            interactive = activePanel != IdeWorkspacePanel.PROBLEMS,
                            onSubmitInput = onSubmitTerminalInput,
                            onSendEof = onSendTerminalEof,
                            onClearTerminal = onClearTerminal,
                            onRestartExecution = onRestartCode,
                            onInputFocusChanged = { focused -> terminalInputFocused = focused },
                            modifier = Modifier
                                .fillMaxWidth()
                                .weight(1f)
                                .padding(horizontal = 8.dp, vertical = 4.dp)
                        )
                    }

                    IdeWorkspacePanel.NONE -> Unit
                }
            }
        } else if (!isImeVisible) {
            // Minimal Collapsed Bottom Workspace Strip (when keyboard is closed)
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(32.dp)
                    .background(PyBackgroundSecondary)
                    .border(1.dp, PySurfaceBorderSubtle)
                    .padding(horizontal = 10.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(horizontalArrangement = Arrangement.spacedBy(14.dp)) {
                    workspaceTabs.forEach { tab ->
                        Text(
                            text = tab.label,
                            fontFamily = FontFamily.Monospace,
                            fontSize = 10.sp,
                            fontWeight = FontWeight.Medium,
                            color = if (tab == IdeWorkspacePanel.AI) PySoftAmber else PyTextSecondary,
                            letterSpacing = 0.8.sp,
                            modifier = Modifier
                                .clickable { activePanel = tab }
                                .padding(vertical = 4.dp)
                        )
                    }
                }
                Icon(
                    Icons.Default.KeyboardArrowUp,
                    contentDescription = "Open Workspace Panel",
                    tint = PyTextMuted,
                    modifier = Modifier
                        .size(18.dp)
                        .clickable { activePanel = IdeWorkspacePanel.TERMINAL }
                )
            }
        }

        // AI Diff Review Preview Modal (never silently overwrites user code)
        val diffProposal = state.activeDiffProposal
        if (diffProposal != null) {
            AlertDialog(
                containerColor = PyCardBackground,
                onDismissRequest = onRejectAiDiff,
                title = { Text("AI DIFF PREVIEW", style = PyTypography.headlineMedium) },
                text = {
                    Column(modifier = Modifier.verticalScroll(rememberScrollState())) {
                        Text(
                            text = diffProposal.explanation,
                            style = PyTypography.bodyMedium,
                            color = PyTextPrimary
                        )
                        Spacer(modifier = Modifier.height(8.dp))
                        PyBadge(text = "PROPOSED CODE", color = PySignalOrange)
                        Spacer(modifier = Modifier.height(6.dp))
                        PyCodeBlock(code = diffProposal.proposedCode)
                    }
                },
                confirmButton = {
                    PyButton(text = "Apply", onClick = onApplyAiDiff)
                },
                dismissButton = {
                    PyButton(text = "Reject", onClick = onRejectAiDiff, isPrimary = false)
                }
            )
        }
    }
}

@Composable
private fun InlineIdeAiMentorPanel(
    fileName: String,
    cursorLine: Int,
    selectedCode: String,
    liveCode: String,
    activeLessonLabel: String?,
    activeModelName: String?,
    hasErrors: Boolean,
    isModelReady: Boolean,
    tutorState: TutorChatState,
    onRunAction: (AiAction, String) -> Unit,
    onStopGeneration: () -> Unit,
    onExitQuiz: () -> Unit,
    onCopyCode: (String) -> Unit,
    onInsertAtCursor: (String) -> Unit,
    onPreviewDiff: (String) -> Unit,
    onInputFocusChanged: (Boolean) -> Unit,
    modifier: Modifier = Modifier
) {
    var customPrompt by remember { mutableStateOf("") }
    var lastRequestedAction by remember { mutableStateOf<Pair<AiAction, String>?>(null) }
    var showContextPreview by remember { mutableStateOf(false) }

    val triggerAction: (AiAction, String) -> Unit = { action, prompt ->
        if (!tutorState.isGenerating) {
            lastRequestedAction = action to prompt
            onRunAction(action, prompt)
        }
    }

    Column(
        modifier = modifier.padding(horizontal = 8.dp, vertical = 4.dp)
    ) {
        // Compact Status Strip with Selection Awareness & Loading/Stop
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                modifier = Modifier.weight(1f)
            ) {
                Text(
                    text = if (selectedCode.isNotBlank()) {
                        "SEL ${selectedCode.lines().size}L · ${tutorState.currentAction.label.uppercase()}"
                    } else {
                        "$fileName:$cursorLine · ${tutorState.currentAction.label.uppercase()}"
                    },
                    fontFamily = FontFamily.Monospace,
                    fontSize = 10.sp,
                    fontWeight = if (selectedCode.isNotBlank()) FontWeight.Bold else FontWeight.Normal,
                    color = if (selectedCode.isNotBlank()) PySignalOrange else PyTextSecondary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                if (tutorState.isQuizActive) {
                    Text(
                        text = "EXIT QUIZ",
                        fontFamily = FontFamily.Monospace,
                        fontSize = 9.sp,
                        fontWeight = FontWeight.Bold,
                        color = PySoftAmber,
                        modifier = Modifier
                            .clip(RoundedCornerShape(4.dp))
                            .background(PyCardElevated)
                            .clickable { onExitQuiz() }
                            .padding(horizontal = 5.dp, vertical = 2.dp)
                    )
                }
            }
            Spacer(modifier = Modifier.width(6.dp))
            if (tutorState.isGenerating) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    CircularProgressIndicator(
                        modifier = Modifier.size(12.dp),
                        strokeWidth = 1.8.dp,
                        color = PySignalOrange
                    )
                    Text(
                        text = "STOP",
                        fontFamily = FontFamily.Monospace,
                        fontSize = 9.sp,
                        fontWeight = FontWeight.Bold,
                        color = PyStatusError,
                        modifier = Modifier
                            .clip(RoundedCornerShape(4.dp))
                            .background(PyStatusError.copy(alpha = 0.16f))
                            .clickable { onStopGeneration() }
                            .padding(horizontal = 6.dp, vertical = 2.dp)
                    )
                }
            } else {
                Row(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "CTX",
                        fontFamily = FontFamily.Monospace,
                        fontSize = 9.sp,
                        fontWeight = FontWeight.Bold,
                        color = if (showContextPreview) PySignalOrange else PyTextSecondary,
                        modifier = Modifier
                            .clip(RoundedCornerShape(4.dp))
                            .background(if (showContextPreview) PySignalOrange.copy(alpha = 0.16f) else PyCardElevated)
                            .border(
                                1.dp,
                                if (showContextPreview) PySignalOrange else PySurfaceBorder,
                                RoundedCornerShape(4.dp)
                            )
                            .clickable { showContextPreview = !showContextPreview }
                            .padding(horizontal = 6.dp, vertical = 2.dp)
                    )
                    PyBadge(
                        text = if (isModelReady) "READY" else "UNLOADED",
                        color = if (isModelReady) PyStatusSuccess else PyTextMuted
                    )
                }
            }
        }

        if (showContextPreview) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(top = 4.dp)
                    .clip(RoundedCornerShape(6.dp))
                    .background(PyCardBackground)
                    .border(1.dp, PySurfaceBorderSubtle, RoundedCornerShape(6.dp))
                    .padding(6.dp),
                verticalArrangement = Arrangement.spacedBy(2.dp)
            ) {
                Text(
                    text = "AI CONTEXT · $fileName (line $cursorLine) · ${tutorState.currentAction} · ${activeModelName ?: "None"}",
                    fontFamily = FontFamily.Monospace,
                    fontSize = 9.sp,
                    fontWeight = FontWeight.Bold,
                    color = PyAccentText,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                if (!activeLessonLabel.isNullOrBlank()) {
                    Text(
                        text = "Lesson: $activeLessonLabel",
                        fontFamily = FontFamily.Monospace,
                        fontSize = 9.sp,
                        color = PyTextSecondary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                Text(
                    text = "Live Code: ${selectedCode.ifBlank { liveCode }.ifBlank { "<EMPTY>" }}",
                    fontFamily = FontFamily.Monospace,
                    fontSize = 9.sp,
                    color = PyTextPrimary,
                    maxLines = 3,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }

        Spacer(modifier = Modifier.height(4.dp))

        // Scrollable LazyRow Quick Action Chips (disabled during generation to prevent duplicates)
        val quickActions = remember {
            listOf(
                Triple("Explain", AiAction.EXPLAIN, "Explain what this code does."),
                Triple("Hint", AiAction.HINT, "Give me the next helpful hint."),
                Triple("Debug", AiAction.DEBUG, "Analyze and debug any issues in this code."),
                Triple("Teach", AiAction.TEACH, "Teach the Python concept used in this code."),
                Triple("Review", AiAction.REVIEW, "Review this code for bugs and improvements."),
                Triple("Quiz", AiAction.QUIZ, "Quiz me on this code one question at a time.")
            )
        }

        LazyRow(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            items(quickActions) { (label, action, prompt) ->
                val isSelectedAction = tutorState.currentAction == action && tutorState.isGenerating
                val highlight = isSelectedAction || (hasErrors && action == AiAction.DEBUG)
                Box(
                    modifier = Modifier
                        .clip(RoundedCornerShape(6.dp))
                        .background(if (isSelectedAction) PySignalOrange.copy(alpha = 0.16f) else PyCardElevated)
                        .border(
                            1.dp,
                            if (highlight) PySignalOrange else PySurfaceBorder,
                            RoundedCornerShape(6.dp)
                        )
                        .clickable(enabled = !tutorState.isGenerating) { triggerAction(action, prompt) }
                        .padding(horizontal = 10.dp, vertical = 4.dp)
                ) {
                    Text(
                        text = label.uppercase(),
                        fontFamily = FontFamily.Monospace,
                        fontSize = 10.sp,
                        fontWeight = FontWeight.Medium,
                        color = when {
                            tutorState.isGenerating && !isSelectedAction -> PyTextMuted
                            highlight -> PySignalOrange
                            else -> PyTextPrimary
                        }
                    )
                }
            }
        }

        Spacer(modifier = Modifier.height(4.dp))

        // Compact AI Response / Unloaded Notice with Markdown Rendering
        Box(
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth()
                .clip(RoundedCornerShape(6.dp))
                .background(PyCardBackground)
                .border(1.dp, PySurfaceBorderSubtle, RoundedCornerShape(6.dp))
                .padding(8.dp)
                .verticalScroll(rememberScrollState())
        ) {
            val err = tutorState.error
            val lastAssistant = tutorState.messages.lastOrNull { it.sender == "assistant" }
            when {
                !isModelReady -> {
                    Text(
                        text = "LOCAL MODEL NOT READY — Download or load a compatible model from the Models screen to enable offline mentoring.",
                        fontFamily = FontFamily.Monospace,
                        fontSize = 11.sp,
                        lineHeight = 15.sp,
                        color = PyTextSecondary
                    )
                }
                err != null -> {
                    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Text(text = err, style = PyTypography.labelSmall, color = PyStatusError)
                        val retryTarget = lastRequestedAction
                        if (retryTarget != null) {
                            Text(
                                text = "RETRY",
                                fontFamily = FontFamily.Monospace,
                                fontSize = 10.sp,
                                fontWeight = FontWeight.Bold,
                                color = PySignalOrange,
                                modifier = Modifier
                                    .clip(RoundedCornerShape(4.dp))
                                    .background(PyCardElevated)
                                    .clickable { triggerAction(retryTarget.first, retryTarget.second) }
                                    .padding(horizontal = 8.dp, vertical = 3.dp)
                            )
                        }
                    }
                }
                lastAssistant == null -> {
                    Text(
                        text = if (selectedCode.isNotBlank()) "Highlighted ${selectedCode.length} chars. Tap an action above to analyze your selection."
                        else "Tap a quick action above or ask below about $fileName (line $cursorLine).",
                        style = PyTypography.bodyMedium,
                        color = PyTextSecondary
                    )
                }
                else -> {
                    val clean = lastAssistant.content.replace(Regex("<think>[\\s\\S]*?</think>"), "").trim()
                    if (clean.isEmpty() && tutorState.isGenerating) {
                        Text(
                            text = "Thinking...",
                            fontFamily = FontFamily.Monospace,
                            fontSize = 11.sp,
                            color = PySignalOrange
                        )
                    } else {
                        IdeMarkdownResponse(
                            markdown = clean,
                            onCopyCode = onCopyCode,
                            onInsertAtCursor = onInsertAtCursor,
                            onPreviewDiff = onPreviewDiff
                        )
                    }
                }
            }
        }

        // Compact Prompt Input inside AI panel
        if (isModelReady) {
            Spacer(modifier = Modifier.height(4.dp))
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(34.dp)
                    .clip(RoundedCornerShape(6.dp))
                    .background(PyCardBackground)
                    .border(1.dp, PySurfaceBorder, RoundedCornerShape(6.dp))
                    .padding(horizontal = 8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Box(modifier = Modifier.weight(1f)) {
                    if (customPrompt.isEmpty()) {
                        Text(
                            text = if (tutorState.isQuizActive) "Type your quiz answer..." else "Ask AI Mentor about ${if (selectedCode.isNotBlank()) "selection" else fileName}...",
                            fontFamily = FontFamily.Monospace,
                            fontSize = 11.sp,
                            color = PyTextMuted
                        )
                    }
                    BasicTextField(
                        value = customPrompt,
                        onValueChange = { customPrompt = it },
                        singleLine = true,
                        textStyle = PyCodeStyle.copy(fontSize = 12.sp, color = PyTextPrimary),
                        cursorBrush = SolidColor(PySignalOrange),
                        keyboardOptions = KeyboardOptions(imeAction = ImeAction.Send),
                        keyboardActions = KeyboardActions(
                            onSend = {
                                val trimmed = customPrompt.trim()
                                if (trimmed.isNotEmpty() && !tutorState.isGenerating) {
                                    customPrompt = ""
                                    triggerAction(AiAction.CHAT, trimmed)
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
                        val trimmed = customPrompt.trim()
                        if (trimmed.isNotEmpty() && !tutorState.isGenerating) {
                            customPrompt = ""
                            triggerAction(AiAction.CHAT, trimmed)
                        }
                    },
                    enabled = !tutorState.isGenerating && customPrompt.isNotBlank(),
                    modifier = Modifier.size(26.dp)
                ) {
                    Icon(
                        Icons.AutoMirrored.Filled.Send,
                        contentDescription = "Send to AI Mentor",
                        tint = if (customPrompt.isNotBlank() && !tutorState.isGenerating) PySignalOrange else PyTextMuted,
                        modifier = Modifier.size(15.dp)
                    )
                }
            }
        }
    }
}

@Composable
private fun IdeMarkdownResponse(
    markdown: String,
    onCopyCode: (String) -> Unit,
    onInsertAtCursor: (String) -> Unit,
    onPreviewDiff: (String) -> Unit
) {
    val codeRegex = remember { Regex("```(?:python)?\\s*\\n([\\s\\S]*?)```") }
    val segments = remember(markdown) {
        val list = mutableListOf<Pair<Boolean, String>>()
        var last = 0
        codeRegex.findAll(markdown).forEach { m ->
            if (m.range.first > last) {
                list.add(false to markdown.substring(last, m.range.first))
            }
            list.add(true to m.groupValues[1].trimEnd())
            last = m.range.last + 1
        }
        if (last < markdown.length) {
            list.add(false to markdown.substring(last))
        }
        list
    }

    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
        segments.forEach { (isCode, chunk) ->
            if (isCode && chunk.isNotBlank()) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(7.dp))
                        .background(PyBackgroundSecondary)
                        .border(1.dp, PySurfaceBorder, RoundedCornerShape(7.dp))
                ) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState())
                            .padding(8.dp)
                    ) {
                        Text(
                            text = PythonSyntaxHighlighter.highlight(chunk),
                            fontFamily = FontFamily.Monospace,
                            fontSize = 11.sp,
                            lineHeight = 16.sp
                        )
                    }
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .background(PyCardElevated)
                            .padding(horizontal = 8.dp, vertical = 3.dp),
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Text(
                            text = "COPY",
                            fontFamily = FontFamily.Monospace,
                            fontSize = 9.sp,
                            fontWeight = FontWeight.Bold,
                            color = PyTextSecondary,
                            modifier = Modifier.clickable { onCopyCode(chunk) }
                        )
                        Text(
                            text = "INSERT",
                            fontFamily = FontFamily.Monospace,
                            fontSize = 9.sp,
                            fontWeight = FontWeight.Bold,
                            color = PySignalOrange,
                            modifier = Modifier.clickable { onInsertAtCursor(chunk) }
                        )
                        Text(
                            text = "PREVIEW",
                            fontFamily = FontFamily.Monospace,
                            fontSize = 9.sp,
                            fontWeight = FontWeight.Bold,
                            color = PySoftAmber,
                            modifier = Modifier.clickable { onPreviewDiff(chunk) }
                        )
                    }
                }
            } else if (chunk.isNotBlank()) {
                Text(
                    text = renderIdeMarkdownText(chunk.trim()),
                    style = PyTypography.bodyMedium.copy(lineHeight = 18.sp),
                    color = PyTextPrimary
                )
            }
        }
    }
}

private fun renderIdeMarkdownText(raw: String): AnnotatedString {
    val lines = raw.lines().map { line ->
        val trimmed = line.trimStart()
        when {
            trimmed.startsWith("### ") -> "**${trimmed.removePrefix("### ")}**"
            trimmed.startsWith("## ") -> "**${trimmed.removePrefix("## ")}**"
            trimmed.startsWith("# ") -> "**${trimmed.removePrefix("# ")}**"
            trimmed.startsWith("- ") -> "• ${trimmed.removePrefix("- ")}"
            trimmed.startsWith("* ") -> "• ${trimmed.removePrefix("* ")}"
            else -> line
        }
    }.joinToString("\n")

    val builder = AnnotatedString.Builder()
    var i = 0
    while (i < lines.length) {
        if (lines[i] == '`') {
            val end = lines.indexOf('`', i + 1)
            if (end != -1) {
                val startOffset = builder.length
                builder.append(lines.substring(i + 1, end))
                builder.addStyle(
                    SpanStyle(fontFamily = FontFamily.Monospace, color = PyAccentText, background = PyBackgroundSecondary),
                    startOffset,
                    builder.length
                )
                i = end + 1
                continue
            }
        }
        if (i + 1 < lines.length && lines[i] == '*' && lines[i + 1] == '*') {
            val end = lines.indexOf("**", i + 2)
            if (end != -1) {
                val startOffset = builder.length
                builder.append(lines.substring(i + 2, end))
                builder.addStyle(
                    SpanStyle(fontWeight = FontWeight.Bold, color = PyTextPrimary),
                    startOffset,
                    builder.length
                )
                i = end + 2
                continue
            }
        }
        if (lines[i] == '*') {
            val end = lines.indexOf('*', i + 1)
            if (end != -1 && end > i + 1) {
                val startOffset = builder.length
                builder.append(lines.substring(i + 1, end))
                builder.addStyle(
                    SpanStyle(fontStyle = FontStyle.Italic, color = PyTextSecondary),
                    startOffset,
                    builder.length
                )
                i = end + 1
                continue
            }
        }
        builder.append(lines[i])
        i++
    }
    return builder.toAnnotatedString()
}
