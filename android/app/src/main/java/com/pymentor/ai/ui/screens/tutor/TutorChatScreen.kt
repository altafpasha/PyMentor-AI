package com.pymentor.ai.ui.screens.tutor

import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.pymentor.ai.feature.tutor.ChatMessage
import com.pymentor.ai.feature.tutor.TutorChatState
import com.pymentor.ai.prompts.TutorMode
import com.pymentor.ai.ui.components.PyBadge
import com.pymentor.ai.ui.components.PyButton
import com.pymentor.ai.ui.components.PyCard
import com.pymentor.ai.ui.components.PyCodeBlock
import com.pymentor.ai.ui.theme.*

@Composable
fun TutorChatScreen(
    state: TutorChatState,
    onSendMessage: (String) -> Unit,
    onModeChange: (TutorMode) -> Unit,
    onStopGeneration: () -> Unit,
    onClearChat: () -> Unit,
    onNextHint: () -> Unit,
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
        // Mode Selector Bar
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .background(PySurfaceDark)
                .horizontalScroll(rememberScrollState())
                .padding(horizontal = 12.dp, vertical = 8.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            TutorMode.values().forEach { mode ->
                val isSelected = state.currentMode == mode
                Box(
                    modifier = Modifier
                        .clip(RoundedCornerShape(8.dp))
                        .background(if (isSelected) PyAccentPurple else PySurfaceElevated)
                        .padding(horizontal = 12.dp, vertical = 6.dp)
                ) {
                    androidx.compose.foundation.text.ClickableText(
                        text = androidx.compose.ui.text.AnnotatedString(mode.title),
                        onClick = { onModeChange(mode) },
                        style = androidx.compose.ui.text.TextStyle(
                            color = if (isSelected) PyBackground else PyTextPrimary,
                            fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Normal,
                            fontSize = 13.sp
                        )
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
                MessageBubble(message = message)
            }
        }

        // Hint bar if in HINT mode
        if (state.currentMode == TutorMode.HINT) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(PySurfaceElevated)
                    .padding(horizontal = 16.dp, vertical = 6.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "Hint Level: ${state.hintLevel}/3",
                    style = PyTypography.labelSmall,
                    color = PyAccentAmber
                )
                if (state.hintLevel < 3) {
                    PyButton(
                        text = "Next Hint",
                        onClick = onNextHint,
                        modifier = Modifier.height(28.dp),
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
                    .background(PyAccentRed.copy(alpha = 0.2f))
                    .padding(8.dp)
            ) {
                Text(
                    text = chatError,
                    color = PyAccentRed,
                    style = PyTypography.labelSmall
                )
            }
        }

        // Bottom Input Area
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .background(PySurfaceDark)
                .padding(8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            TextField(
                value = inputText,
                onValueChange = { inputText = it },
                modifier = Modifier.weight(1f),
                placeholder = {
                    Text(
                        text = "Ask about Python or request help...",
                        style = PyTypography.bodyMedium,
                        color = PyTextMuted
                    )
                },
                colors = TextFieldDefaults.colors(
                    focusedContainerColor = PySurfaceElevated,
                    unfocusedContainerColor = PySurfaceElevated,
                    focusedTextColor = PyTextPrimary,
                    unfocusedTextColor = PyTextPrimary,
                    focusedIndicatorColor = Color.Transparent,
                    unfocusedIndicatorColor = Color.Transparent
                ),
                shape = RoundedCornerShape(8.dp),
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
                    icon = Icons.Default.Send,
                    enabled = inputText.isNotBlank()
                )
            }
        }
    }
}

@Composable
fun MessageBubble(message: ChatMessage) {
    val isUser = message.sender == "user"
    Column(
        modifier = Modifier.fillMaxWidth(),
        horizontalAlignment = if (isUser) Alignment.End else Alignment.Start
    ) {
        PyCard(
            modifier = Modifier.widthIn(max = 340.dp),
            backgroundColor = if (isUser) PySurfaceElevated else PySurfaceDark,
            borderColor = if (!isUser) PyAccentPurple.copy(alpha = 0.4f) else PyBorderSubtle
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = if (isUser) "You" else "PyMentor AI",
                    fontWeight = FontWeight.Bold,
                    fontSize = 12.sp,
                    color = if (isUser) PyTextSecondary else PyAccentPurple
                )
                if (message.isStreaming) {
                    PyBadge(text = "STREAMING...", color = PyAccentPurple)
                }
            }

            Spacer(modifier = Modifier.height(6.dp))

            // Text content
            Text(
                text = if (message.content.isEmpty() && message.isStreaming) "▋" else message.content,
                style = PyTypography.bodyLarge,
                color = PyTextPrimary
            )
        }
    }
}

@Composable
fun EmptyChatBanner(mode: TutorMode) {
    PyCard(modifier = Modifier.fillMaxWidth()) {
        Text(
            text = "Welcome to ${mode.title} Mode",
            style = PyTypography.titleMedium,
            color = PyTextPrimary
        )
        Spacer(modifier = Modifier.height(6.dp))
        Text(
            text = mode.promptDescription,
            style = PyTypography.bodyMedium,
            color = PyTextSecondary
        )
        Spacer(modifier = Modifier.height(12.dp))
        Text(
            text = "Tip: All answers are generated 100% offline using your local LLM.",
            style = PyTypography.labelSmall,
            color = PyAccentGreen
        )
    }
}
