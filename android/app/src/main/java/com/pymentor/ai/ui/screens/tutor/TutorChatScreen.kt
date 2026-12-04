package com.pymentor.ai.ui.screens.tutor

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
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
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.pymentor.ai.feature.ide.PythonSyntaxHighlighter
import com.pymentor.ai.feature.tutor.ChatMessage
import com.pymentor.ai.feature.tutor.TutorChatState
import com.pymentor.ai.prompts.TutorMode
import com.pymentor.ai.ui.components.*
import com.pymentor.ai.ui.theme.*
import com.pymentor.ai.voice.VoiceUiState

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun TutorChatScreen(
    state: TutorChatState,
    activeModelName: String? = null,
    isModelReady: Boolean = false,
    contextSummary: String = "",
    voiceState: VoiceUiState = VoiceUiState(),
    voiceEnabled: Boolean = true,
    onSendMessage: (String) -> Unit,
    onDraftChange: (String) -> Unit = {},
    onModeChange: (TutorMode) -> Unit,
    onStopGeneration: () -> Unit,
    onClearChat: () -> Unit,
    onRegenerate: (() -> Unit)? = null,
    onNextHint: () -> Unit,
    onToggleVoiceInput: () -> Unit = {},
    onOpenVoiceAssistant: () -> Unit = {},
    onStopSpeaking: () -> Unit = {},
    onSpeakText: (String) -> Unit = {},
    onDismissProactive: () -> Unit = {},
    onInsertCodeToIde: ((String) -> Unit)? = null,
    modifier: Modifier = Modifier
) {
    val listState = rememberLazyListState()
    var localDraft by remember(state.draftInput) { mutableStateOf(state.draftInput) }
    var showClearConfirm by remember { mutableStateOf(false) }
    var expandContext by remember { mutableStateOf(false) }
    var expandModelName by remember { mutableStateOf(false) }
    var showAllQuickActions by remember { mutableStateOf(false) }
    val isImeVisible = WindowInsets.isImeVisible
    val isNearBottom by remember {
        derivedStateOf {
            val total = listState.layoutInfo.totalItemsCount
            if (total == 0) true
            else {
                val lastVisible = listState.layoutInfo.visibleItemsInfo.lastOrNull()?.index ?: 0
                lastVisible >= (total - 2).coerceAtLeast(0)
            }
        }
    }

    LaunchedEffect(state.messages.size, isImeVisible) {
        if (state.messages.isNotEmpty()) {
            listState.animateScrollToItem(state.messages.size - 1)
        }
    }

    LaunchedEffect(state.messages.lastOrNull()?.content?.length) {
        if (state.messages.isNotEmpty() && isNearBottom) {
            listState.scrollToItem(state.messages.size - 1)
        }
    }

    if (showClearConfirm) {
        AlertDialog(
            containerColor = PyCardBackground,
            onDismissRequest = { showClearConfirm = false },
            title = {
                Text("Clear conversation?", style = PyTypography.headlineMedium, color = PyTextPrimary)
            },
            text = {
                Text(
                    "This will clear the current chat history and start a fresh session.",
                    style = PyTypography.bodyMedium,
                    color = PyTextSecondary
                )
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        showClearConfirm = false
                        onClearChat()
                    }
                ) {
                    Text("Clear", color = PyStatusError, fontWeight = FontWeight.Bold)
                }
            },
            dismissButton = {
                TextButton(onClick = { showClearConfirm = false }) {
                    Text("Cancel", color = PyTextSecondary)
                }
            }
        )
    }

    val displayedModes = remember {
        listOf(
            TutorMode.LEARN,
            TutorMode.HINT,
            TutorMode.EXPLAIN,
            TutorMode.DEBUG,
            TutorMode.REVIEW,
            TutorMode.QUIZ,
            TutorMode.SOLVE,
            TutorMode.ASK
        )
    }

    Column(
        modifier = modifier
            .fillMaxSize()
            .background(PyBackground)
    ) {
        // Responsive 2-Row Technical AI Chat Header (zero horizontal clipping on narrow displays)
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .background(PyBackgroundSecondary)
                .border(1.dp, PySurfaceBorderSubtle)
                .padding(horizontal = 14.dp, vertical = 10.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "JARVIS AI MENTOR",
                    style = PyTypography.headlineMedium,
                    color = PyTextPrimary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f)
                )
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    if (voiceEnabled) {
                        Box(
                            modifier = Modifier
                                .clip(RoundedCornerShape(6.dp))
                                .background(PyAccentContainer)
                                .border(1.dp, PyAccentText.copy(alpha = 0.5f), RoundedCornerShape(6.dp))
                                .clickable { onOpenVoiceAssistant() }
                                .padding(horizontal = 10.dp, vertical = 6.dp)
                        ) {
                            Text(
                                text = "VOICE",
                                fontFamily = FontFamily.Monospace,
                                fontSize = 10.sp,
                                fontWeight = FontWeight.Bold,
                                color = PyAccentText
                            )
                        }
                    }
                    if (voiceState.isSpeaking) {
                        IconButton(onClick = onStopSpeaking, modifier = Modifier.size(34.dp)) {
                            Icon(
                                Icons.Default.VolumeOff,
                                contentDescription = "Stop speaking",
                                tint = PySignalOrange,
                                modifier = Modifier.size(18.dp)
                            )
                        }
                    }
                    if (state.messages.isNotEmpty()) {
                        IconButton(onClick = { showClearConfirm = true }, modifier = Modifier.size(34.dp)) {
                            Icon(
                                Icons.Default.DeleteSweep,
                                contentDescription = "New Conversation",
                                tint = PyTextSecondary,
                                modifier = Modifier.size(18.dp)
                            )
                        }
                    }
                }
            }

            val statusLabel = when {
                state.isGenerating -> "GENERATING"
                isModelReady -> "OFFLINE READY"
                else -> "UNLOADED"
            }
            val statusColor = when {
                state.isGenerating -> PySignalOrange
                isModelReady -> PyStatusSuccess
                else -> PyTextMuted
            }
            FlowRow(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                Text(
                    text = (activeModelName ?: "NO MODEL LOADED").uppercase(),
                    style = PyTypography.labelSmall,
                    color = PyTextSecondary,
                    maxLines = if (expandModelName) 3 else 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier
                        .weight(1f, fill = false)
                        .clickable { expandModelName = !expandModelName }
                )
                Spacer(modifier = Modifier.width(8.dp))
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    PulsingStatusDot(color = statusColor, isPulsing = state.isGenerating || isModelReady)
                    Text(
                        text = statusLabel,
                        fontFamily = FontFamily.Monospace,
                        fontSize = 10.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = statusColor
                    )
                }
            }

            if (state.isGenerating) {
                SignalWave(isActive = true)
            }
        }

        // Compact Mode Selector Bar
        LazyRow(
            modifier = Modifier
                .fillMaxWidth()
                .background(PyBackground)
                .padding(vertical = 7.dp),
            contentPadding = PaddingValues(horizontal = 12.dp),
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            items(displayedModes, key = { it.name }) { mode ->
                val isSelected = state.currentMode == mode
                Box(
                    modifier = Modifier
                        .height(30.dp)
                        .clip(RoundedCornerShape(7.dp))
                        .background(if (isSelected) PySignalOrange else PyCardBackground)
                        .border(
                            1.dp,
                            if (isSelected) PySignalOrange else PySurfaceBorder,
                            RoundedCornerShape(7.dp)
                        )
                        .clickable { onModeChange(mode) }
                        .padding(horizontal = 11.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = mode.title.uppercase(),
                        fontFamily = FontFamily.Monospace,
                        color = if (isSelected) PyOnAccent else PyTextPrimary,
                        fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium,
                        fontSize = 11.sp,
                        letterSpacing = 0.5.sp
                    )
                }
            }
        }

        // Context Awareness Strip (wraps up to 2 lines, tap to view full text)
        if (contextSummary.isNotBlank()) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 12.dp, vertical = 2.dp)
                    .clip(RoundedCornerShape(8.dp))
                    .background(PyCardElevated)
                    .border(1.dp, PySurfaceBorderSubtle, RoundedCornerShape(8.dp))
                    .clickable { expandContext = !expandContext }
                    .padding(horizontal = 10.dp, vertical = 6.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Icon(
                    Icons.Default.Memory,
                    contentDescription = null,
                    tint = PySignalOrange,
                    modifier = Modifier.size(14.dp)
                )
                Text(
                    text = contextSummary,
                    fontFamily = FontFamily.Monospace,
                    fontSize = 10.sp,
                    lineHeight = 14.sp,
                    color = PyTextSecondary,
                    maxLines = if (expandContext) 6 else 2,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f)
                )
                Icon(
                    imageVector = if (expandContext) Icons.Default.ExpandLess else Icons.Default.ExpandMore,
                    contentDescription = if (expandContext) "Collapse context" else "Expand context",
                    tint = PyTextMuted,
                    modifier = Modifier.size(14.dp)
                )
            }
        }

        // Proactive JARVIS Suggestion Banner
        val proactive = state.proactiveSuggestion
        if (!proactive.isNullOrBlank()) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 12.dp, vertical = 4.dp)
                    .clip(RoundedCornerShape(8.dp))
                    .background(PyCardElevated)
                    .border(1.dp, PySignalOrange.copy(alpha = 0.5f), RoundedCornerShape(8.dp))
                    .clickable {
                        onDismissProactive()
                        onSendMessage(proactive)
                    }
                    .padding(horizontal = 10.dp, vertical = 7.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Icon(Icons.Default.AutoAwesome, contentDescription = null, tint = PySignalOrange, modifier = Modifier.size(15.dp))
                Spacer(modifier = Modifier.width(8.dp))
                Text(
                    text = proactive,
                    style = PyTypography.bodyMedium,
                    color = PyTextPrimary,
                    modifier = Modifier.weight(1f),
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )
                IconButton(onClick = onDismissProactive, modifier = Modifier.size(28.dp)) {
                    Icon(Icons.Default.Close, contentDescription = "Dismiss", tint = PyTextMuted, modifier = Modifier.size(14.dp))
                }
            }
        }

        // Quick JARVIS Capability Chips (scrollable row with expand-all FlowRow option)
        val quickActions = remember {
            listOf(
                Triple("Explain Code", TutorMode.EXPLAIN, "Explain my current code step-by-step."),
                Triple("Debug Error", TutorMode.DEBUG, "Help me debug my current code or error."),
                Triple("Give Hint", TutorMode.HINT, "Give me a progressive hint for what I'm working on."),
                Triple("Quiz Me", TutorMode.QUIZ, "Ask me a short quiz question on my current lesson."),
                Triple("Summarize Progress", TutorMode.ASK, "Summarize my learning progress and suggest what to focus on next.")
            )
        }
        Column(modifier = Modifier.fillMaxWidth().padding(vertical = 3.dp)) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 12.dp, vertical = 2.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "QUICK ACTIONS",
                    fontFamily = FontFamily.Monospace,
                    fontSize = 9.sp,
                    fontWeight = FontWeight.Bold,
                    color = PyTextMuted,
                    letterSpacing = 0.8.sp
                )
                Text(
                    text = if (showAllQuickActions) "LESS ▴" else "ALL ▾",
                    fontFamily = FontFamily.Monospace,
                    fontSize = 9.sp,
                    fontWeight = FontWeight.Bold,
                    color = PyAccentText,
                    modifier = Modifier
                        .clip(RoundedCornerShape(4.dp))
                        .clickable { showAllQuickActions = !showAllQuickActions }
                        .padding(horizontal = 6.dp, vertical = 2.dp)
                )
            }
            if (showAllQuickActions) {
                FlowRow(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 12.dp, vertical = 2.dp),
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    quickActions.forEach { (label, mode, prompt) ->
                        val chipEnabled = !state.isGenerating
                        Box(
                            modifier = Modifier
                                .clip(RoundedCornerShape(6.dp))
                                .background(if (chipEnabled) PyAccentContainer else PyDisabledBackground)
                                .border(
                                    1.dp,
                                    if (chipEnabled) PyAccentText.copy(alpha = 0.40f) else PyDisabledBorder,
                                    RoundedCornerShape(6.dp)
                                )
                                .clickable(enabled = chipEnabled) {
                                    onModeChange(mode)
                                    onSendMessage(prompt)
                                }
                                .padding(horizontal = 10.dp, vertical = 6.dp)
                        ) {
                            Text(
                                text = label,
                                fontFamily = FontFamily.Monospace,
                                fontSize = 10.sp,
                                fontWeight = FontWeight.SemiBold,
                                color = if (chipEnabled) PyAccentText else PyDisabledText
                            )
                        }
                    }
                }
            } else {
                LazyRow(
                    modifier = Modifier.fillMaxWidth(),
                    contentPadding = PaddingValues(horizontal = 12.dp),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    items(quickActions, key = { it.first }) { (label, mode, prompt) ->
                        val chipEnabled = !state.isGenerating
                        Box(
                            modifier = Modifier
                                .clip(RoundedCornerShape(6.dp))
                                .background(if (chipEnabled) PyAccentContainer else PyDisabledBackground)
                                .border(
                                    1.dp,
                                    if (chipEnabled) PyAccentText.copy(alpha = 0.40f) else PyDisabledBorder,
                                    RoundedCornerShape(6.dp)
                                )
                                .clickable(enabled = chipEnabled) {
                                    onModeChange(mode)
                                    onSendMessage(prompt)
                                }
                                .padding(horizontal = 10.dp, vertical = 6.dp)
                        ) {
                            Text(
                                text = label,
                                fontFamily = FontFamily.Monospace,
                                fontSize = 10.sp,
                                fontWeight = FontWeight.SemiBold,
                                color = if (chipEnabled) PyAccentText else PyDisabledText
                            )
                        }
                    }
                }
            }
        }

        // Unloaded Model Notice (compact)
        if (!isModelReady) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 12.dp, vertical = 4.dp)
                    .clip(RoundedCornerShape(8.dp))
                    .background(PyCardBackground)
                    .border(1.dp, PySurfaceBorder, RoundedCornerShape(8.dp))
                    .padding(horizontal = 10.dp, vertical = 8.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Icon(
                    Icons.Default.Info,
                    contentDescription = null,
                    tint = PySoftAmber,
                    modifier = Modifier.size(16.dp)
                )
                Text(
                    text = "No local model loaded. Download or load a compatible model from Models to chat offline.",
                    fontFamily = FontFamily.Monospace,
                    fontSize = 11.sp,
                    lineHeight = 15.sp,
                    color = PyTextSecondary
                )
            }
        }

        // Messages List
        val distinctMessages = remember(state.messages) { state.messages.distinctBy { it.id } }
        val lastAssistantId = distinctMessages.lastOrNull { it.sender == "assistant" }?.id
        LazyColumn(
            state = listState,
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth(),
            verticalArrangement = Arrangement.spacedBy(10.dp),
            contentPadding = PaddingValues(horizontal = 12.dp, vertical = 10.dp)
        ) {
            if (state.messages.isEmpty()) {
                item {
                    EmptyChatBanner(mode = state.currentMode)
                }
            }

            items(distinctMessages, key = { it.id }) { message ->
                MessageBubble(
                    message = message,
                    onInsertCode = onInsertCodeToIde,
                    onExplainCode = { code ->
                        onModeChange(TutorMode.EXPLAIN)
                        onSendMessage("Explain this code:\n```python\n$code\n```")
                    },
                    onRegenerate = if (message.id == lastAssistantId && !state.isGenerating) onRegenerate else null
                )
            }
        }

        // Compact Hint Progression Bar (only in HINT mode)
        if (state.currentMode == TutorMode.HINT) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(PyCardElevated)
                    .padding(horizontal = 12.dp, vertical = 5.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "HINT LEVEL: ${state.hintLevel} / 3",
                    fontFamily = FontFamily.Monospace,
                    fontSize = 10.sp,
                    color = PySoftAmber
                )
                if (state.hintLevel < 3) {
                    Text(
                        text = "NEXT HINT ->",
                        fontFamily = FontFamily.Monospace,
                        fontSize = 10.sp,
                        fontWeight = FontWeight.Bold,
                        color = PySignalOrange,
                        modifier = Modifier
                            .clip(RoundedCornerShape(4.dp))
                            .clickable { onNextHint() }
                            .padding(horizontal = 6.dp, vertical = 3.dp)
                    )
                }
            }
        }

        // Error Banner & Voice Status
        val chatError = voiceState.error ?: state.error
        if (chatError != null) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(PyStatusError.copy(alpha = 0.16f))
                    .padding(horizontal = 12.dp, vertical = 7.dp)
            ) {
                Text(
                    text = chatError,
                    color = PyStatusError,
                    style = PyTypography.labelSmall
                )
            }
        }

        if (voiceState.isListening) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(PySignalOrange.copy(alpha = 0.14f))
                    .padding(horizontal = 12.dp, vertical = 6.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                PulsingStatusDot(color = PySignalOrange, isPulsing = true)
                Text(
                    text = voiceState.partialTranscript.ifBlank { "Listening... Speak your Python question" },
                    style = PyTypography.bodyMedium,
                    color = PyTextPrimary,
                    modifier = Modifier.weight(1f),
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }

        // Compact Multiline Chat Input Bar
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .background(PyBackgroundSecondary)
                .border(1.dp, PySurfaceBorderSubtle)
                .padding(
                    start = 10.dp,
                    top = 7.dp,
                    end = 10.dp,
                    bottom = if (isImeVisible) 7.dp else 7.dp + com.pymentor.ai.ui.components.LocalFloatingBottomNavHeight.current
                ),
            verticalAlignment = Alignment.Bottom,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            if (voiceEnabled && voiceState.isRecognitionAvailable) {
                Box(
                    modifier = Modifier
                        .size(38.dp)
                        .clip(RoundedCornerShape(10.dp))
                        .background(if (voiceState.isListening) PySignalOrange else PyCardBackground)
                        .border(1.dp, if (voiceState.isListening) PySignalOrange else PySurfaceBorder, RoundedCornerShape(10.dp))
                        .clickable { onToggleVoiceInput() },
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = if (voiceState.isListening) Icons.Default.MicOff else Icons.Default.Mic,
                        contentDescription = if (voiceState.isListening) "Stop listening" else "Voice input",
                        tint = if (voiceState.isListening) PyOnAccent else PyTextPrimary,
                        modifier = Modifier.size(18.dp)
                    )
                }
            }
            Box(
                modifier = Modifier
                    .weight(1f)
                    .heightIn(min = 38.dp, max = 110.dp)
                    .clip(RoundedCornerShape(10.dp))
                    .background(PyInputBackground)
                    .border(1.dp, PyInputBorder, RoundedCornerShape(10.dp))
                    .padding(horizontal = 12.dp, vertical = 9.dp),
                contentAlignment = Alignment.CenterStart
            ) {
                if (localDraft.isEmpty()) {
                    Text(
                        text = "Ask PyMentor about Python...",
                        style = PyTypography.bodyMedium,
                        color = PyTextMuted
                    )
                }
                BasicTextField(
                    value = localDraft,
                    onValueChange = {
                        localDraft = it
                        onDraftChange(it)
                    },
                    textStyle = PyTypography.bodyMedium.copy(color = PyTextPrimary),
                    cursorBrush = SolidColor(PySignalOrange),
                    maxLines = 4,
                    keyboardOptions = KeyboardOptions(imeAction = ImeAction.Send),
                    keyboardActions = KeyboardActions(
                        onSend = {
                            if (!state.isGenerating && localDraft.isNotBlank()) {
                                val toSend = localDraft
                                localDraft = ""
                                onDraftChange("")
                                onSendMessage(toSend)
                            }
                        }
                    ),
                    modifier = Modifier.fillMaxWidth()
                )
            }

            if (state.isGenerating) {
                Box(
                    modifier = Modifier
                        .size(38.dp)
                        .clip(RoundedCornerShape(10.dp))
                        .background(PyStatusError)
                        .clickable { onStopGeneration() },
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        Icons.Default.Stop,
                        contentDescription = "Stop",
                        tint = androidx.compose.ui.graphics.Color.White,
                        modifier = Modifier.size(18.dp)
                    )
                }
            } else {
                val canSend = localDraft.isNotBlank()
                Box(
                    modifier = Modifier
                        .size(38.dp)
                        .clip(RoundedCornerShape(10.dp))
                        .background(if (canSend) PySignalOrange else PyDisabledBackground)
                        .border(1.dp, if (canSend) PySignalOrange else PyDisabledBorder, RoundedCornerShape(10.dp))
                        .clickable(enabled = canSend) {
                            val toSend = localDraft
                            localDraft = ""
                            onDraftChange("")
                            onSendMessage(toSend)
                        },
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        Icons.AutoMirrored.Filled.Send,
                        contentDescription = "Send",
                        tint = if (canSend) PyOnAccent else PyDisabledText,
                        modifier = Modifier.size(17.dp)
                    )
                }
            }
        }
    }
}

@Composable
fun MessageBubble(
    message: ChatMessage,
    onInsertCode: ((String) -> Unit)? = null,
    onExplainCode: ((String) -> Unit)? = null,
    onRegenerate: (() -> Unit)? = null
) {
    val isUser = message.sender == "user"
    val clipboard = LocalClipboardManager.current

    Column(
        modifier = Modifier.fillMaxWidth(),
        horizontalAlignment = if (isUser) Alignment.End else Alignment.Start
    ) {
        if (isUser) {
            Box(
                modifier = Modifier
                    .widthIn(max = 310.dp)
                    .clip(RoundedCornerShape(14.dp))
                    .background(PyCardElevated)
                    .border(1.dp, PySurfaceBorder, RoundedCornerShape(14.dp))
                    .padding(horizontal = 13.dp, vertical = 9.dp)
            ) {
                Text(
                    text = message.content,
                    style = PyTypography.bodyMedium,
                    color = PyTextPrimary
                )
            }
        } else {
            val cleanAnswer = remember(message.content) {
                stripHiddenReasoning(message.content)
            }

            Column(
                modifier = Modifier
                    .fillMaxWidth(0.95f)
                    .clip(RoundedCornerShape(12.dp))
                    .background(PyCardBackground)
                    .border(1.dp, PySurfaceBorderSubtle, RoundedCornerShape(12.dp))
                    .padding(11.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                if (cleanAnswer.isBlank() && message.isStreaming) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        PulsingStatusDot(color = PySignalOrange, isPulsing = true, size = 6.dp)
                        Text(
                            text = "Thinking...",
                            fontFamily = FontFamily.Monospace,
                            fontSize = 11.sp,
                            color = PySignalOrange
                        )
                    }
                } else {
                    val segments = remember(cleanAnswer) { parseMarkdownCodeBlocks(cleanAnswer) }
                    segments.forEach { segment ->
                        if (segment.isCode) {
                            if (segment.text.isNotBlank()) {
                                ExpandableChatCodeBlock(
                                    code = segment.text,
                                    onCopy = { clipboard.setText(AnnotatedString(segment.text)) },
                                    onInsert = onInsertCode?.let { cb -> { cb(segment.text) } },
                                    onExplain = onExplainCode?.let { cb -> { cb(segment.text) } }
                                )
                            }
                        } else if (segment.text.isNotBlank()) {
                            Text(
                                text = formatInlineMarkdown(segment.text.trim()),
                                style = PyTypography.bodyMedium.copy(lineHeight = 20.sp),
                                color = PyTextPrimary
                            )
                        }
                    }
                    if (!message.isStreaming && cleanAnswer.isNotBlank()) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(top = 4.dp),
                            horizontalArrangement = Arrangement.spacedBy(12.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Row(
                                modifier = Modifier
                                    .clip(RoundedCornerShape(4.dp))
                                    .clickable { clipboard.setText(AnnotatedString(cleanAnswer)) }
                                    .padding(horizontal = 4.dp, vertical = 2.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(4.dp)
                            ) {
                                Icon(Icons.Default.ContentCopy, contentDescription = "Copy response", tint = PyTextMuted, modifier = Modifier.size(12.dp))
                                Text("COPY", fontFamily = FontFamily.Monospace, fontSize = 9.sp, color = PyTextMuted)
                            }
                            if (onRegenerate != null) {
                                Row(
                                    modifier = Modifier
                                        .clip(RoundedCornerShape(4.dp))
                                        .clickable { onRegenerate() }
                                        .padding(horizontal = 4.dp, vertical = 2.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                                ) {
                                    Icon(Icons.Default.Refresh, contentDescription = "Regenerate", tint = PyAccentText, modifier = Modifier.size(12.dp))
                                    Text("REGENERATE", fontFamily = FontFamily.Monospace, fontSize = 9.sp, fontWeight = FontWeight.Bold, color = PyAccentText)
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun ExpandableChatCodeBlock(
    code: String,
    onCopy: () -> Unit,
    onInsert: (() -> Unit)? = null,
    onExplain: (() -> Unit)? = null
) {
    val lines = remember(code) { code.lines() }
    val isLong = lines.size > 8
    var expanded by remember { mutableStateOf(!isLong) }
    val visibleLines = if (expanded) lines else lines.take(6)

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(9.dp))
            .background(PyBackgroundSecondary)
            .border(1.dp, PySurfaceBorder, RoundedCornerShape(9.dp))
    ) {
        // Compact Code Header
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .background(PyCardElevated)
                .padding(horizontal = 8.dp, vertical = 4.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = "PYTHON",
                fontFamily = FontFamily.Monospace,
                fontSize = 9.sp,
                fontWeight = FontWeight.Bold,
                color = PyTextMuted,
                letterSpacing = 0.8.sp
            )
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp), verticalAlignment = Alignment.CenterVertically) {
                Text(
                    text = "COPY",
                    fontFamily = FontFamily.Monospace,
                    fontSize = 10.sp,
                    color = PyTextSecondary,
                    modifier = Modifier.clickable { onCopy() }
                )
                if (onInsert != null) {
                    Text(
                        text = "INSERT",
                        fontFamily = FontFamily.Monospace,
                        fontSize = 10.sp,
                        fontWeight = FontWeight.Bold,
                        color = PyAccentText,
                        modifier = Modifier.clickable { onInsert() }
                    )
                }
                if (onExplain != null) {
                    Text(
                        text = "EXPLAIN",
                        fontFamily = FontFamily.Monospace,
                        fontSize = 10.sp,
                        color = PyAccentText,
                        modifier = Modifier.clickable { onExplain() }
                    )
                }
            }
        }

        // Syntax-highlighted horizontally scrollable code with line numbers
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(8.dp)
        ) {
            Column(
                modifier = Modifier.padding(end = 8.dp),
                horizontalAlignment = Alignment.End
            ) {
                visibleLines.indices.forEach { idx ->
                    Text(
                        text = "${idx + 1}",
                        color = PyTextMuted,
                        fontFamily = FontFamily.Monospace,
                        fontSize = 11.sp,
                        lineHeight = 17.sp
                    )
                }
            }
            Box(
                modifier = Modifier
                    .width(1.dp)
                    .height((visibleLines.size * 17).dp)
                    .background(PySurfaceBorderSubtle)
            )
            Spacer(modifier = Modifier.width(8.dp))
            Box(
                modifier = Modifier
                    .weight(1f)
                    .horizontalScroll(rememberScrollState())
            ) {
                val visibleCode = visibleLines.joinToString("\n")
                Text(
                    text = PythonSyntaxHighlighter.highlight(visibleCode),
                    fontFamily = FontFamily.Monospace,
                    fontSize = 12.sp,
                    lineHeight = 17.sp
                )
            }
        }

        if (isLong) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable { expanded = !expanded }
                    .background(PyCardElevated.copy(alpha = 0.6f))
                    .padding(vertical = 4.dp),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    text = if (expanded) "COLLAPSE" else "SHOW ALL ${lines.size} LINES",
                    fontFamily = FontFamily.Monospace,
                    fontSize = 9.sp,
                    color = PyAccentText
                )
            }
        }
    }
}

private fun stripHiddenReasoning(content: String): String {
    val closedRemoved = content.replace(Regex("<think>[\\s\\S]*?</think>"), "")
    val openIdx = closedRemoved.indexOf("<think>")
    return if (openIdx != -1) {
        closedRemoved.substring(0, openIdx).trim()
    } else {
        closedRemoved.trim()
    }
}

private fun formatInlineMarkdown(text: String): AnnotatedString {
    val builder = AnnotatedString.Builder()
    var i = 0
    while (i < text.length) {
        if (text[i] == '`') {
            val end = text.indexOf('`', i + 1)
            if (end != -1) {
                val codeSpan = text.substring(i + 1, end)
                val startOffset = builder.length
                builder.append(codeSpan)
                builder.addStyle(
                    SpanStyle(
                        fontFamily = FontFamily.Monospace,
                        color = PyAccentText,
                        background = PyBackgroundSecondary
                    ),
                    startOffset,
                    builder.length
                )
                i = end + 1
                continue
            }
        }
        if (i + 1 < text.length && text[i] == '*' && text[i + 1] == '*') {
            val end = text.indexOf("**", i + 2)
            if (end != -1) {
                val boldSpan = text.substring(i + 2, end)
                val startOffset = builder.length
                builder.append(boldSpan)
                builder.addStyle(
                    SpanStyle(
                        fontWeight = FontWeight.Bold,
                        color = PyTextPrimary
                    ),
                    startOffset,
                    builder.length
                )
                i = end + 2
                continue
            }
        }
        builder.append(text[i])
        i++
    }
    return builder.toAnnotatedString()
}

private data class MessageSegment(val text: String, val isCode: Boolean)

private fun parseMarkdownCodeBlocks(content: String): List<MessageSegment> {
    if (content.isEmpty()) return emptyList()
    val result = mutableListOf<MessageSegment>()
    val regex = Regex("```(?:python)?\\s*\\n([\\s\\S]*?)```")
    var lastIndex = 0
    regex.findAll(content).forEach { match ->
        if (match.range.first > lastIndex) {
            result.add(MessageSegment(content.substring(lastIndex, match.range.first), isCode = false))
        }
        result.add(MessageSegment(match.groupValues[1].trimEnd(), isCode = true))
        lastIndex = match.range.last + 1
    }
    if (lastIndex < content.length) {
        result.add(MessageSegment(content.substring(lastIndex), isCode = false))
    }
    return result
}

@Composable
fun EmptyChatBanner(mode: TutorMode) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(10.dp))
            .background(PyCardBackground)
            .border(1.dp, PySurfaceBorderSubtle, RoundedCornerShape(10.dp))
            .padding(12.dp),
        verticalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        Text(
            text = "${mode.title.uppercase()} MODE",
            fontFamily = FontFamily.Monospace,
            fontSize = 11.sp,
            fontWeight = FontWeight.Bold,
            color = PySignalOrange
        )
        Text(
            text = mode.promptDescription,
            style = PyTypography.bodyMedium,
            color = PyTextPrimary
        )
        Text(
            text = "● 100% OFFLINE LOCAL INFERENCE",
            fontFamily = FontFamily.Monospace,
            fontSize = 10.sp,
            color = PyStatusSuccess
        )
    }
}
