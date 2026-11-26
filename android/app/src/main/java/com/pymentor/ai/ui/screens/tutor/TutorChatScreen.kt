package com.pymentor.ai.ui.screens.tutor

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Send
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.pymentor.ai.feature.tutor.ChatMessage
import com.pymentor.ai.feature.tutor.TutorChatState
import com.pymentor.ai.prompts.TutorMode
import com.pymentor.ai.ui.components.*
import com.pymentor.ai.ui.theme.*

@Composable
fun TutorChatScreen(
    state: TutorChatState,
    activeModelName: String? = null,
    isModelReady: Boolean = false,
    onSendMessage: (String) -> Unit,
    onModeChange: (TutorMode) -> Unit,
    onStopGeneration: () -> Unit,
    onClearChat: () -> Unit,
    onNextHint: () -> Unit,
    onInsertCodeToIde: ((String) -> Unit)? = null,
    modifier: Modifier = Modifier
) {
    var inputText by remember { mutableStateOf("") }
    val listState = rememberLazyListState()

    LaunchedEffect(state.messages.size) {
        if (state.messages.isNotEmpty()) {
            listState.animateScrollToItem(state.messages.size - 1)
        }
    }

    Column(
        modifier = modifier
            .fillMaxSize()
            .background(PyBackground)
    ) {
        // Technical AI Chat Header
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .background(PyBackgroundSecondary)
                .border(1.dp, PySurfaceBorderSubtle)
                .padding(horizontal = 16.dp, vertical = 12.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column {
                    Text(
                        text = "LOCAL AI",
                        style = PyTypography.headlineMedium,
                        color = PyTextPrimary
                    )
                    Text(
                        text = "MODEL: ${(activeModelName ?: "NONE LOADED").uppercase()}",
                        style = PyTypography.labelSmall,
                        color = PyTextSecondary
                    )
                }
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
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
                    PulsingStatusDot(color = statusColor, isPulsing = state.isGenerating || isModelReady)
                    Text(
                        text = "STATUS: $statusLabel",
                        fontFamily = FontFamily.Monospace,
                        fontSize = 10.sp,
                        color = statusColor
                    )
                    if (state.messages.isNotEmpty()) {
                        IconButton(onClick = onClearChat, modifier = Modifier.size(32.dp)) {
                            Icon(Icons.Default.DeleteSweep, contentDescription = "Clear Chat", tint = PyTextSecondary)
                        }
                    }
                }
            }

            if (state.isGenerating) {
                Spacer(modifier = Modifier.height(6.dp))
                SignalWave(isActive = true)
            }
        }

        // Mode Selector Bar
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .background(PyBackground)
                .horizontalScroll(rememberScrollState())
                .padding(horizontal = 12.dp, vertical = 8.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            TutorMode.values().forEach { mode ->
                val isSelected = state.currentMode == mode
                Box(
                    modifier = Modifier
                        .clip(RoundedCornerShape(8.dp))
                        .background(if (isSelected) PySignalOrange else PyCardBackground)
                        .border(1.dp, if (isSelected) PySignalOrange else PySurfaceBorder, RoundedCornerShape(8.dp))
                        .clickable { onModeChange(mode) }
                        .padding(horizontal = 12.dp, vertical = 6.dp)
                ) {
                    Text(
                        text = mode.title.uppercase(),
                        fontFamily = FontFamily.Monospace,
                        color = if (isSelected) PyBackground else PyTextPrimary,
                        fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium,
                        fontSize = 11.sp,
                        letterSpacing = 0.6.sp
                    )
                }
            }
        }

        // Messages List
        LazyColumn(
            state = listState,
            modifier = Modifier
                .weight(1f)
                .padding(horizontal = 16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
            contentPadding = PaddingValues(vertical = 12.dp)
        ) {
            if (state.messages.isEmpty()) {
                item {
                    EmptyChatBanner(mode = state.currentMode)
                }
            }

            items(state.messages, key = { it.id }) { message ->
                MessageBubble(
                    message = message,
                    onInsertCode = onInsertCodeToIde
                )
            }
        }

        // Hint bar if in HINT mode
        if (state.currentMode == TutorMode.HINT) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(PyCardElevated)
                    .padding(horizontal = 16.dp, vertical = 6.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "HINT LEVEL: ${state.hintLevel} / 3",
                    style = PyTypography.labelSmall,
                    color = PySoftAmber
                )
                if (state.hintLevel < 3) {
                    PyButton(
                        text = "Next Hint",
                        onClick = onNextHint,
                        modifier = Modifier.height(30.dp),
                        isPrimary = false
                    )
                }
            }
        }

        // Error Banner
        val chatError = state.error
        if (chatError != null) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(PyStatusError.copy(alpha = 0.16f))
                    .padding(10.dp)
            ) {
                Text(
                    text = chatError,
                    color = PyStatusError,
                    style = PyTypography.labelSmall
                )
            }
        }

        // Bottom Input Area
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .background(PyBackgroundSecondary)
                .border(1.dp, PySurfaceBorderSubtle)
                .padding(10.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            TextField(
                value = inputText,
                onValueChange = { inputText = it },
                modifier = Modifier.weight(1f),
                placeholder = {
                    Text(
                        text = "Ask local AI about Python...",
                        style = PyTypography.bodyMedium,
                        color = PyTextMuted
                    )
                },
                colors = TextFieldDefaults.colors(
                    focusedContainerColor = PyCardBackground,
                    unfocusedContainerColor = PyCardBackground,
                    focusedTextColor = PyTextPrimary,
                    unfocusedTextColor = PyTextPrimary,
                    focusedIndicatorColor = PySignalOrange,
                    unfocusedIndicatorColor = Color.Transparent,
                    cursorColor = PySignalOrange
                ),
                shape = RoundedCornerShape(10.dp),
                maxLines = 4
            )

            Spacer(modifier = Modifier.width(8.dp))

            if (state.isGenerating) {
                PyButton(
                    text = "Stop",
                    onClick = onStopGeneration,
                    isDestructive = true,
                    icon = Icons.Default.Stop
                )
            } else {
                PyButton(
                    text = "Send",
                    onClick = {
                        if (inputText.isNotBlank()) {
                            onSendMessage(inputText)
                            inputText = ""
                        }
                    },
                    icon = Icons.AutoMirrored.Filled.Send,
                    enabled = inputText.isNotBlank()
                )
            }
        }
    }
}

@Composable
fun MessageBubble(
    message: ChatMessage,
    onInsertCode: ((String) -> Unit)? = null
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
                    .widthIn(max = 320.dp)
                    .clip(RoundedCornerShape(14.dp))
                    .background(PyCardElevated)
                    .border(1.dp, PySurfaceBorder, RoundedCornerShape(14.dp))
                    .padding(12.dp)
            ) {
                Text(
                    text = message.content,
                    style = PyTypography.bodyLarge,
                    color = PyTextPrimary
                )
            }
        } else {
            InstrumentCard(
                modifier = Modifier.fillMaxWidth(),
                sectionTitle = if (message.isStreaming) "AI RESPONSE · GENERATING" else "AI RESPONSE · COMPLETED",
                statusDotColor = if (message.isStreaming) PySignalOrange else PyStatusSuccess,
                isStatusPulsing = message.isStreaming
            ) {
                val segments = parseMarkdownCodeBlocks(message.content)
                if (segments.isEmpty() && message.isStreaming) {
                    Text(text = "THINKING...", style = PyTypography.labelSmall, color = PySignalOrange)
                } else {
                    segments.forEach { segment ->
                        if (segment.isCode) {
                            Spacer(modifier = Modifier.height(8.dp))
                            PyCodeBlock(code = segment.text)
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(top = 4.dp),
                                horizontalArrangement = Arrangement.End,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                TextButton(onClick = { clipboard.setText(AnnotatedString(segment.text)) }) {
                                    Icon(Icons.Default.ContentCopy, contentDescription = null, modifier = Modifier.size(14.dp), tint = PyTextSecondary)
                                    Spacer(modifier = Modifier.width(4.dp))
                                    Text("COPY", fontFamily = FontFamily.Monospace, fontSize = 10.sp, color = PyTextSecondary)
                                }
                                if (onInsertCode != null) {
                                    TextButton(onClick = { onInsertCode(segment.text) }) {
                                        Icon(Icons.Default.Code, contentDescription = null, modifier = Modifier.size(14.dp), tint = PySignalOrange)
                                        Spacer(modifier = Modifier.width(4.dp))
                                        Text("INSERT TO IDE", fontFamily = FontFamily.Monospace, fontSize = 10.sp, color = PySignalOrange)
                                    }
                                }
                            }
                            Spacer(modifier = Modifier.height(4.dp))
                        } else if (segment.text.isNotBlank()) {
                            Text(
                                text = segment.text.trim(),
                                style = PyTypography.bodyLarge,
                                color = PyTextPrimary
                            )
                        }
                    }
                }
            }
        }
    }
}

private data class MessageSegment(val text: String, val isCode: Boolean)

private fun parseMarkdownCodeBlocks(content: String): List<MessageSegment> {
    if (content.isEmpty()) return emptyList()
    val result = mutableListOf<MessageSegment>()
    val regex = Regex("```(?:python)?\\n([\\s\\S]*?)```")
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
    InstrumentCard(
        sectionNumber = "AI",
        sectionTitle = "${mode.title.uppercase()} MODE",
        statusDotColor = PySignalOrange
    ) {
        Text(
            text = mode.promptDescription,
            style = PyTypography.bodyMedium,
            color = PyTextPrimary
        )
        Spacer(modifier = Modifier.height(10.dp))
        Text(
            text = "● ALL INFERENCE EXECUTES 100% LOCALLY ON DEVICE",
            style = PyTypography.labelSmall,
            color = PyStatusSuccess
        )
    }
}
