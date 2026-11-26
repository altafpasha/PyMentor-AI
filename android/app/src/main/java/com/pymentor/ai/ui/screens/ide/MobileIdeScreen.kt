package com.pymentor.ai.ui.screens.ide

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Redo
import androidx.compose.material.icons.automirrored.filled.Undo
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.OffsetMapping
import androidx.compose.ui.text.input.TextFieldValue
import androidx.compose.ui.text.input.TransformedText
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.pymentor.ai.feature.ide.IdeUiState
import com.pymentor.ai.feature.ide.PythonSyntaxHighlighter
import com.pymentor.ai.feature.tutor.TutorChatState
import com.pymentor.ai.prompts.TutorMode
import com.pymentor.ai.ui.components.*
import com.pymentor.ai.ui.theme.*

private enum class IdeBottomTab(val label: String) {
    OUTPUT("OUTPUT"),
    TERMINAL("TERMINAL"),
    PROBLEMS("PROBLEMS"),
    AI("AI")
}

@Composable
fun MobileIdeScreen(
    state: IdeUiState,
    tutorState: TutorChatState = TutorChatState(),
    isModelReady: Boolean = false,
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
    onApplyAiDiff: () -> Unit,
    onRejectAiDiff: () -> Unit,
    onProposeAiDiff: (String, String, String) -> Unit = { _, _, _ -> },
    onAskAiMentor: (TutorMode, String) -> Unit = { _, _ -> },
    onOpenFiles: (() -> Unit)? = null,
    modifier: Modifier = Modifier
) {
    var showBottomPanel by remember { mutableStateOf(false) }
    var showSearchBar by remember { mutableStateOf(false) }
    var activeTab by remember { mutableStateOf(IdeBottomTab.TERMINAL) }
    val editorFocusRequester = remember { FocusRequester() }
    val clipboard = LocalClipboardManager.current

    Column(
        modifier = modifier
            .fillMaxSize()
            .background(PyBackground)
    ) {
        // Compact Industrial IDE Toolbar
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .background(PyBackgroundSecondary)
                .border(1.dp, PySurfaceBorderSubtle)
                .padding(horizontal = 10.dp, vertical = 8.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Row(
                modifier = Modifier
                    .weight(1f)
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                state.openFiles.forEachIndexed { index, file ->
                    val isSelected = index == state.activeFileIndex
                    Box(
                        modifier = Modifier
                            .clip(RoundedCornerShape(8.dp))
                            .background(if (isSelected) PyCardElevated else PyCardBackground)
                            .border(
                                1.dp,
                                if (isSelected) PySignalOrange else PySurfaceBorder,
                                RoundedCornerShape(8.dp)
                            )
                            .padding(horizontal = 10.dp, vertical = 6.dp)
                    ) {
                        Text(
                            text = file.name.uppercase() + (if (file.isModified) " *" else ""),
                            fontFamily = FontFamily.Monospace,
                            color = if (isSelected) PyTextPrimary else PyTextSecondary,
                            fontWeight = FontWeight.SemiBold,
                            fontSize = 11.sp
                        )
                    }
                }
            }

            Row(
                horizontalArrangement = Arrangement.spacedBy(2.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                IconButton(onClick = onUndo, modifier = Modifier.size(32.dp)) {
                    Icon(Icons.AutoMirrored.Filled.Undo, contentDescription = "Undo", tint = PyTextSecondary, modifier = Modifier.size(18.dp))
                }
                IconButton(onClick = onRedo, modifier = Modifier.size(32.dp)) {
                    Icon(Icons.AutoMirrored.Filled.Redo, contentDescription = "Redo", tint = PyTextSecondary, modifier = Modifier.size(18.dp))
                }
                IconButton(onClick = { showSearchBar = !showSearchBar }, modifier = Modifier.size(32.dp)) {
                    Icon(Icons.Default.Search, contentDescription = "Find & Replace", tint = if (showSearchBar) PySignalOrange else PyTextSecondary, modifier = Modifier.size(18.dp))
                }
                if (onOpenFiles != null) {
                    IconButton(onClick = onOpenFiles, modifier = Modifier.size(32.dp)) {
                        Icon(Icons.Default.FolderOpen, contentDescription = "Files", tint = PyTextSecondary, modifier = Modifier.size(18.dp))
                    }
                }
                IconButton(
                    onClick = {
                        activeTab = IdeBottomTab.AI
                        showBottomPanel = true
                    },
                    modifier = Modifier.size(32.dp)
                ) {
                    Icon(
                        Icons.Default.Psychology,
                        contentDescription = "AI Mentor",
                        tint = if (showBottomPanel && activeTab == IdeBottomTab.AI) PySignalOrange else PySoftAmber,
                        modifier = Modifier.size(18.dp)
                    )
                }
                IconButton(
                    onClick = { showBottomPanel = !showBottomPanel },
                    modifier = Modifier.size(32.dp)
                ) {
                    Icon(
                        Icons.Default.Terminal,
                        contentDescription = "Terminal",
                        tint = if (showBottomPanel && activeTab != IdeBottomTab.AI) PySignalOrange else PyTextSecondary,
                        modifier = Modifier.size(18.dp)
                    )
                }
                if (state.isRunning) {
                    PyButton(
                        text = "Stop",
                        onClick = onStopCode,
                        isDestructive = true,
                        icon = Icons.Default.Stop,
                        modifier = Modifier.height(34.dp)
                    )
                } else {
                    PyButton(
                        text = "Run",
                        onClick = {
                            showBottomPanel = true
                            activeTab = IdeBottomTab.TERMINAL
                            onRunCode()
                        },
                        icon = Icons.Default.PlayArrow,
                        modifier = Modifier.height(34.dp)
                    )
                }
            }
        }

        // Collapsible Find & Replace Bar
        if (showSearchBar) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(PyCardBackground)
                    .border(1.dp, PySurfaceBorderSubtle)
                    .padding(horizontal = 10.dp, vertical = 6.dp),
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                OutlinedTextField(
                    value = state.searchQuery,
                    onValueChange = onSearchQueryChange,
                    placeholder = { Text("Find...", fontSize = 11.sp, color = PyTextMuted) },
                    singleLine = true,
                    textStyle = PyCodeStyle.copy(fontSize = 12.sp),
                    modifier = Modifier.weight(1f)
                )
                OutlinedTextField(
                    value = state.replaceQuery,
                    onValueChange = onReplaceQueryChange,
                    placeholder = { Text("Replace...", fontSize = 11.sp, color = PyTextMuted) },
                    singleLine = true,
                    textStyle = PyCodeStyle.copy(fontSize = 12.sp),
                    modifier = Modifier.weight(1f)
                )
                PyButton(text = "Replace", onClick = onReplaceNext, isPrimary = false, modifier = Modifier.height(36.dp))
            }
        }

        // Authoritative Single-Source-of-Truth Code Editor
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
                    .horizontalScroll(rememberScrollState())
                    .padding(10.dp)
            ) {
                Column(
                    modifier = Modifier.padding(end = 12.dp),
                    horizontalAlignment = Alignment.End
                ) {
                    lines.indices.forEach { idx ->
                        val isCurrentLine = (idx + 1) == state.cursorLineNumber
                        Text(
                            text = "${idx + 1}",
                            color = if (isCurrentLine) PySignalOrange else PyTextMuted,
                            fontFamily = FontFamily.Monospace,
                            fontWeight = if (isCurrentLine) FontWeight.Bold else FontWeight.Normal,
                            fontSize = 12.sp,
                            lineHeight = 19.sp
                        )
                    }
                }

                Box(
                    modifier = Modifier
                        .width(1.dp)
                        .fillMaxHeight()
                        .background(PySurfaceBorderSubtle)
                )
                Spacer(modifier = Modifier.width(12.dp))

                BasicTextField(
                    value = activeTfv,
                    onValueChange = onTextFieldValueChange,
                    textStyle = PyCodeStyle.copy(color = PyTextPrimary),
                    cursorBrush = SolidColor(PySignalOrange),
                    modifier = Modifier
                        .widthIn(min = 600.dp)
                        .focusRequester(editorFocusRequester),
                    visualTransformation = {
                        TransformedText(
                            PythonSyntaxHighlighter.highlight(it.text),
                            OffsetMapping.Identity
                        )
                    }
                )
            }
        }

        // Smart Python Programming Toolbar (inserts at exact cursor & retains editor focus)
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

        // Collapsible Bottom Panel (OUTPUT, TERMINAL, PROBLEMS, AI)
        if (showBottomPanel || state.isRunning) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(PyBackgroundSecondary)
                    .border(1.dp, PySurfaceBorder)
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 10.dp, vertical = 6.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                        IdeBottomTab.values().forEach { tab ->
                            val selected = activeTab == tab
                            Column(
                                modifier = Modifier
                                    .clickable { activeTab = tab }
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
                                            .width(24.dp)
                                            .height(2.dp)
                                            .background(PySignalOrange)
                                    )
                                }
                            }
                        }
                    }

                    IconButton(
                        onClick = { showBottomPanel = false },
                        modifier = Modifier.size(26.dp)
                    ) {
                        Icon(Icons.Default.KeyboardArrowDown, contentDescription = "Collapse", tint = PyTextSecondary)
                    }
                }

                if (activeTab == IdeBottomTab.AI) {
                    InlineIdeAiMentorPanel(
                        fileName = state.activeFile?.name ?: "main.py",
                        cursorLine = state.cursorLineNumber,
                        selectedCode = state.selectedText,
                        hasErrors = state.terminalOutput.contains("Error") || (state.exitCode != null && state.exitCode != 0),
                        isModelReady = isModelReady,
                        tutorState = tutorState,
                        onQuickAction = onAskAiMentor,
                        onCopyCode = { code -> clipboard.setText(AnnotatedString(code)) },
                        onInsertAtCursor = { code ->
                            onInsertShortcut(code)
                            editorFocusRequester.requestFocus()
                        },
                        onPreviewDiff = { proposed ->
                            onProposeAiDiff(activeTfv.text, proposed, "AI Mentor proposed code change (review before applying)")
                        }
                    )
                } else {
                    val filteredOutput = when (activeTab) {
                        IdeBottomTab.PROBLEMS -> state.terminalOutput.lines()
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
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(175.dp)
                            .padding(horizontal = 8.dp, vertical = 4.dp)
                    )
                }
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
    hasErrors: Boolean,
    isModelReady: Boolean,
    tutorState: TutorChatState,
    onQuickAction: (TutorMode, String) -> Unit,
    onCopyCode: (String) -> Unit,
    onInsertAtCursor: (String) -> Unit,
    onPreviewDiff: (String) -> Unit
) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .height(220.dp)
            .padding(horizontal = 10.dp, vertical = 4.dp)
    ) {
        // Status strip
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = "AI MENTOR · ${tutorState.currentMode.title.uppercase()} · $fileName:$cursorLine",
                fontFamily = FontFamily.Monospace,
                fontSize = 10.sp,
                color = PyTextSecondary
            )
            PyBadge(
                text = if (isModelReady) "LOCAL MODEL: ACTIVE" else "MODEL: UNLOADED",
                color = if (isModelReady) PyStatusSuccess else PyTextMuted
            )
        }

        Spacer(modifier = Modifier.height(6.dp))

        // Quick Action Chips
        val quickActions = listOf(
            Triple("Explain my code", TutorMode.EXPLAIN, "Explain what this code does line by line."),
            Triple("Give me a hint", TutorMode.HINT, "Give me a hint without showing the full answer."),
            Triple("Help debug", TutorMode.DEBUG, "Help me diagnose any bug or error in my code."),
            Triple("Teach concept", TutorMode.LEARN, "Teach the main Python concept used here."),
            Triple("Review my code", TutorMode.REVIEW, "Review my code for readability and improvements."),
            Triple("Quiz me", TutorMode.QUIZ, "Ask me a short question about my code.")
        )
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            quickActions.forEach { (label, mode, prompt) ->
                Box(
                    modifier = Modifier
                        .clip(RoundedCornerShape(6.dp))
                        .background(PyCardElevated)
                        .border(
                            1.dp,
                            if (hasErrors && mode == TutorMode.DEBUG) PySignalOrange else PySurfaceBorder,
                            RoundedCornerShape(6.dp)
                        )
                        .clickable { onQuickAction(mode, prompt) }
                        .padding(horizontal = 10.dp, vertical = 6.dp)
                ) {
                    Text(
                        text = label.uppercase(),
                        fontFamily = FontFamily.Monospace,
                        fontSize = 10.sp,
                        color = if (hasErrors && mode == TutorMode.DEBUG) PySignalOrange else PyTextPrimary
                    )
                }
            }
        }

        Spacer(modifier = Modifier.height(6.dp))

        // Latest AI response or unloaded notice
        Box(
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth()
                .clip(RoundedCornerShape(8.dp))
                .background(PyCardBackground)
                .border(1.dp, PySurfaceBorderSubtle, RoundedCornerShape(8.dp))
                .padding(8.dp)
                .verticalScroll(rememberScrollState())
        ) {
            val err = tutorState.error
            val lastAssistant = tutorState.messages.lastOrNull { it.sender == "assistant" }
            when {
                !isModelReady -> {
                    Text(
                        text = "Local AI model not loaded. Download or load a compatible model in HOME -> MODELS to enable offline mentoring.",
                        style = PyTypography.bodyMedium,
                        color = PyTextSecondary
                    )
                }
                err != null -> {
                    Text(text = err, style = PyTypography.labelSmall, color = PyStatusError)
                }
                lastAssistant == null -> {
                    Text(
                        text = if (selectedCode.isNotBlank()) "Selected ${selectedCode.length} chars. Tap an action above to learn or debug."
                        else "Tap a quick action above to get offline mentoring for $fileName (line $cursorLine).",
                        style = PyTypography.bodyMedium,
                        color = PyTextSecondary
                    )
                }
                else -> {
                    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Text(
                            text = lastAssistant.content.replace(Regex("<think>[\\s\\S]*?</think>"), "").trim(),
                            style = PyTypography.bodyMedium,
                            color = PyTextPrimary
                        )
                        val codeMatch = Regex("```(?:python)?\\n([\\s\\S]*?)```").find(lastAssistant.content)
                        if (codeMatch != null) {
                            val snippet = codeMatch.groupValues[1].trim()
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                TextButton(onClick = { onCopyCode(snippet) }) {
                                    Text("COPY", fontFamily = FontFamily.Monospace, fontSize = 10.sp, color = PyTextSecondary)
                                }
                                TextButton(onClick = { onInsertAtCursor(snippet) }) {
                                    Text("INSERT", fontFamily = FontFamily.Monospace, fontSize = 10.sp, color = PySignalOrange)
                                }
                                TextButton(onClick = { onPreviewDiff(snippet) }) {
                                    Text("PREVIEW", fontFamily = FontFamily.Monospace, fontSize = 10.sp, color = PySoftAmber)
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}
