package com.pymentor.ai.ui.screens.voice

import androidx.activity.compose.BackHandler
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.VolumeOff
import androidx.compose.material.icons.automirrored.filled.VolumeUp
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.pymentor.ai.feature.tutor.ChatMessage
import com.pymentor.ai.prompts.AiAction
import com.pymentor.ai.ui.components.PyBadge
import com.pymentor.ai.ui.components.PyButton
import com.pymentor.ai.ui.components.PyMarkdownText
import com.pymentor.ai.ui.theme.*
import com.pymentor.ai.voice.api.VoiceState
import com.pymentor.ai.voice.pipeline.VoiceSessionUiState
import kotlinx.coroutines.launch
import kotlin.math.cos
import kotlin.math.sin

data class VoiceQuickAction(
    val label: String,
    val action: AiAction,
    val prompt: String
)

private val voiceQuickActions = listOf(
    VoiceQuickAction("Explain my code", AiAction.EXPLAIN, "Explain my current code simply."),
    VoiceQuickAction("Explain this lesson", AiAction.TEACH, "Explain this lesson."),
    VoiceQuickAction("Help with my task", AiAction.HINT, "Help me with my current task."),
    VoiceQuickAction("Debug my error", AiAction.DEBUG, "Why is my code not working?"),
    VoiceQuickAction("Give me a hint", AiAction.HINT, "Give me a hint for this exercise."),
    VoiceQuickAction("Quiz me", AiAction.QUIZ, "Quiz me on this lesson.")
)

@Composable
fun VoiceAssistantScreen(
    voiceUiState: VoiceSessionUiState,
    messages: List<ChatMessage>,
    activeLessonTitle: String?,
    activeModelName: String?,
    isOffline: Boolean,
    autoSpeakEnabled: Boolean = true,
    continuousModeEnabled: Boolean = false,
    speechSpeed: Float = 1.0f,
    onEnterSession: () -> Unit = {},
    onBack: () -> Unit,
    onSwitchToTextMode: () -> Unit,
    onStartListening: () -> Unit,
    onStopListening: () -> Unit,
    onInterruptAndListen: () -> Unit,
    onTogglePauseSpeaking: () -> Unit,
    onStopAll: () -> Unit,
    onEndSession: () -> Unit = onStopAll,
    onToggleMute: () -> Unit,
    onToggleAutoSpeak: () -> Unit = {},
    onToggleContinuousMode: () -> Unit = {},
    onCycleSpeechSpeed: () -> Unit = {},
    onReplayLast: () -> Unit = {},
    onClearHistory: () -> Unit,
    onQuickAction: (AiAction, String) -> Unit,
    onOpenVoiceModels: () -> Unit,
    onRetry: () -> Unit,
    modifier: Modifier = Modifier
) {
    LaunchedEffect(Unit) {
        onEnterSession()
    }

    BackHandler(enabled = true) {
        onEndSession()
        onBack()
    }

    val listState = rememberLazyListState()
    val coroutineScope = rememberCoroutineScope()
    var showMetrics by remember { mutableStateOf(false) }

    val visibleMessages = remember(messages) { messages.takeLast(30) }
    val isNearBottom by remember {
        derivedStateOf {
            val total = listState.layoutInfo.totalItemsCount
            if (total == 0) true
            else {
                val lastVisible = listState.layoutInfo.visibleItemsInfo.lastOrNull()?.index ?: 0
                lastVisible >= total - 2
            }
        }
    }

    LaunchedEffect(visibleMessages.size, visibleMessages.lastOrNull()?.content?.length) {
        if (visibleMessages.isNotEmpty() && isNearBottom) {
            listState.animateScrollToItem(visibleMessages.lastIndex)
        }
    }

    val stateLabel = when (voiceUiState.voiceState) {
        VoiceState.IDLE -> "Tap mic to talk to Jarvis"
        VoiceState.INITIALIZING -> "Initializing voice engines..."
        VoiceState.LISTENING -> "Listening..."
        VoiceState.PROCESSING -> "Transcribing your voice..."
        VoiceState.THINKING -> "Jarvis is thinking..."
        VoiceState.SPEAKING -> if (voiceUiState.isPausedSpeaking) "Speech paused" else "Jarvis is speaking..."
        VoiceState.INTERRUPTED -> "Interrupted — listening..."
        VoiceState.ERROR -> "Voice attention needed"
        VoiceState.SESSION_ENDED -> "Voice session ended"
    }

    val activeAmplitude = when (voiceUiState.voiceState) {
        VoiceState.LISTENING -> voiceUiState.micAmplitude
        VoiceState.SPEAKING -> if (voiceUiState.isPausedSpeaking) 0f else voiceUiState.speakerAmplitude
        else -> 0f
    }

    val canReplay = (voiceUiState.spokenResponse.isNotBlank() ||
        visibleMessages.any { it.sender != "user" && it.content.isNotBlank() }) &&
        voiceUiState.voiceState != VoiceState.LISTENING &&
        voiceUiState.voiceState != VoiceState.THINKING

    Column(
        modifier = modifier
            .fillMaxSize()
            .background(PyBackground)
    ) {
        // Header
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .background(PyBackgroundSecondary)
                .border(1.dp, PySurfaceBorderSubtle)
                .padding(horizontal = 8.dp, vertical = 6.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            IconButton(
                onClick = {
                    onEndSession()
                    onBack()
                },
                modifier = Modifier.size(40.dp)
            ) {
                Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back", tint = PyTextPrimary)
            }
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = "JARVIS VOICE",
                    style = PyTypography.headlineMedium,
                    color = PyTextPrimary
                )
                Text(
                    text = listOfNotNull(
                        activeLessonTitle?.let { "Lesson: $it" },
                        activeModelName ?: "Local Voice"
                    ).joinToString(" • "),
                    style = PyTypography.labelSmall,
                    color = PyTextSecondary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
            if (isOffline) {
                PyBadge(text = "OFFLINE", color = PyStatusWarning)
                Spacer(modifier = Modifier.width(4.dp))
            }
            IconButton(
                onClick = { showMetrics = !showMetrics },
                modifier = Modifier.size(36.dp)
            ) {
                Icon(
                    Icons.Default.Speed,
                    contentDescription = "Session Metrics",
                    tint = if (showMetrics) PySignalOrange else PyTextSecondary,
                    modifier = Modifier.size(18.dp)
                )
            }
            IconButton(
                onClick = {
                    onEndSession()
                    onSwitchToTextMode()
                },
                modifier = Modifier.size(36.dp)
            ) {
                Icon(
                    Icons.Default.ChatBubbleOutline,
                    contentDescription = "Text Mode",
                    tint = PyTextSecondary,
                    modifier = Modifier.size(18.dp)
                )
            }
            IconButton(
                onClick = onClearHistory,
                modifier = Modifier.size(36.dp)
            ) {
                Icon(
                    Icons.Default.DeleteOutline,
                    contentDescription = "Clear Conversation",
                    tint = PyTextSecondary,
                    modifier = Modifier.size(18.dp)
                )
            }
        }

        // Optional Debug Telemetry Banner
        val metrics = voiceUiState.lastMetrics
        if (showMetrics && metrics != null) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(PyCardBackground)
                    .border(1.dp, PySurfaceBorderSubtle)
                    .padding(10.dp)
            ) {
                Text(
                    text = metrics.toDebugReport(),
                    fontFamily = FontFamily.Monospace,
                    fontSize = 10.sp,
                    color = PyTextSecondary
                )
            }
        }

        // Compact Central Visualizer & State
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 14.dp, vertical = 8.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Box(
                modifier = Modifier.size(104.dp),
                contentAlignment = Alignment.Center
            ) {
                JarvisAmplitudeVisualizer(
                    voiceState = voiceUiState.voiceState,
                    amplitude = activeAmplitude,
                    accentColor = PySignalOrange,
                    modifier = Modifier.fillMaxSize()
                )
                IconButton(
                    onClick = {
                        when (voiceUiState.voiceState) {
                            VoiceState.IDLE, VoiceState.ERROR, VoiceState.SESSION_ENDED -> onStartListening()
                            VoiceState.LISTENING -> onStopListening()
                            VoiceState.SPEAKING, VoiceState.THINKING, VoiceState.PROCESSING -> onInterruptAndListen()
                            else -> onStopAll()
                        }
                    },
                    modifier = Modifier
                        .size(58.dp)
                        .clip(CircleShape)
                        .background(
                            when (voiceUiState.voiceState) {
                                VoiceState.LISTENING -> PySignalOrange
                                VoiceState.SPEAKING -> PySoftAmber
                                VoiceState.ERROR -> PyStatusError.copy(alpha = 0.25f)
                                else -> PyCardElevated
                            }
                        )
                        .border(
                            width = 1.5.dp,
                            color = if (voiceUiState.voiceState == VoiceState.LISTENING) PySignalOrange else PySurfaceBorder,
                            shape = CircleShape
                        )
                ) {
                    Icon(
                        imageVector = when (voiceUiState.voiceState) {
                            VoiceState.LISTENING -> Icons.Default.Stop
                            VoiceState.SPEAKING -> Icons.Default.Mic
                            VoiceState.THINKING, VoiceState.PROCESSING -> Icons.Default.GraphicEq
                            VoiceState.ERROR -> Icons.Default.Refresh
                            else -> Icons.Default.Mic
                        },
                        contentDescription = "Voice Action",
                        tint = if (voiceUiState.voiceState == VoiceState.LISTENING) PyOnAccent else PyTextPrimary,
                        modifier = Modifier.size(26.dp)
                    )
                }
            }

            Spacer(modifier = Modifier.height(4.dp))

            Text(
                text = stateLabel,
                style = PyTypography.titleMedium,
                color = if (voiceUiState.voiceState == VoiceState.ERROR) PyStatusError else PyTextPrimary,
                textAlign = TextAlign.Center
            )

            if (voiceUiState.liveTranscript.isNotBlank()) {
                Spacer(modifier = Modifier.height(2.dp))
                Text(
                    text = "\"${voiceUiState.liveTranscript}\"",
                    style = PyTypography.bodySmall,
                    color = PySignalOrange,
                    textAlign = TextAlign.Center,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )
            }

            // Missing model or error card
            val errMessage = voiceUiState.errorMessage
            if (voiceUiState.voiceState == VoiceState.ERROR && !errMessage.isNullOrBlank()) {
                Spacer(modifier = Modifier.height(8.dp))
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(10.dp))
                        .background(PyCardBackground)
                        .border(1.dp, PyStatusError.copy(alpha = 0.5f), RoundedCornerShape(10.dp))
                        .padding(10.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Text(
                        text = if (voiceUiState.isSttModelMissing) "Voice recognition model not installed" else errMessage,
                        style = PyTypography.bodySmall,
                        color = PyTextPrimary
                    )
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        if (voiceUiState.isSttModelMissing) {
                            PyButton(
                                text = "Download voice model",
                                onClick = onOpenVoiceModels,
                                isPrimary = true,
                                modifier = Modifier.weight(1f)
                            )
                            PyButton(
                                text = "Text mode",
                                onClick = onSwitchToTextMode,
                                isPrimary = false,
                                modifier = Modifier.weight(1f)
                            )
                        } else {
                            PyButton(
                                text = "Retry",
                                onClick = onRetry,
                                isPrimary = true,
                                modifier = Modifier.weight(1f)
                            )
                            PyButton(
                                text = "Dismiss",
                                onClick = onStopAll,
                                isPrimary = false,
                                modifier = Modifier.weight(1f)
                            )
                        }
                    }
                }
            }

            // Active speaking / thinking controls
            if (voiceUiState.voiceState == VoiceState.SPEAKING ||
                voiceUiState.voiceState == VoiceState.THINKING ||
                voiceUiState.voiceState == VoiceState.PROCESSING
            ) {
                Spacer(modifier = Modifier.height(6.dp))
                Row(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    PyButton(
                        text = "Interrupt & Speak",
                        onClick = onInterruptAndListen,
                        isPrimary = true
                    )
                    if (voiceUiState.voiceState == VoiceState.SPEAKING) {
                        PyButton(
                            text = if (voiceUiState.isPausedSpeaking) "Resume" else "Pause",
                            onClick = onTogglePauseSpeaking,
                            isPrimary = false
                        )
                    }
                    PyButton(
                        text = "Stop",
                        onClick = onStopAll,
                        isPrimary = false
                    )
                }
            }
        }

        // Speech Controls Strip (Auto-Speak, Continuous, Speed, Replay)
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState())
                .padding(horizontal = 14.dp, vertical = 2.dp),
            horizontalArrangement = Arrangement.spacedBy(6.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            VoiceControlChip(
                label = if (autoSpeakEnabled) "Auto-Speak: ON" else "Auto-Speak: OFF",
                active = autoSpeakEnabled,
                icon = if (autoSpeakEnabled) Icons.AutoMirrored.Filled.VolumeUp else Icons.AutoMirrored.Filled.VolumeOff,
                onClick = onToggleAutoSpeak
            )
            VoiceControlChip(
                label = if (continuousModeEnabled) "Continuous: ON" else "Continuous: OFF",
                active = continuousModeEnabled,
                icon = Icons.Default.Loop,
                onClick = onToggleContinuousMode
            )
            VoiceControlChip(
                label = "Speed ${String.format("%.2gx", speechSpeed)}",
                active = speechSpeed != 1.0f,
                icon = Icons.Default.Speed,
                onClick = onCycleSpeechSpeed
            )
            if (canReplay) {
                VoiceControlChip(
                    label = "Replay",
                    active = false,
                    icon = Icons.Default.Replay,
                    onClick = onReplayLast
                )
            }
        }

        // Code-aware Voice Quick Actions
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState())
                .padding(horizontal = 14.dp, vertical = 4.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            voiceQuickActions.forEach { qa ->
                Box(
                    modifier = Modifier
                        .clip(RoundedCornerShape(8.dp))
                        .background(PyCardBackground)
                        .border(1.dp, PySurfaceBorder, RoundedCornerShape(8.dp))
                        .clickable { onQuickAction(qa.action, qa.prompt) }
                        .padding(horizontal = 12.dp, vertical = 7.dp)
                ) {
                    Text(
                        text = qa.label,
                        fontFamily = FontFamily.Monospace,
                        fontSize = 11.sp,
                        color = PyTextPrimary
                    )
                }
            }
        }

        // Scrollable Conversation Transcript with Rendered Markdown
        Box(
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth()
        ) {
            LazyColumn(
                state = listState,
                modifier = Modifier.fillMaxSize(),
                contentPadding = PaddingValues(horizontal = 14.dp, vertical = 8.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                items(visibleMessages, key = { it.id }) { msg ->
                    val isUser = msg.sender == "user"
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(10.dp))
                            .background(if (isUser) PyCardElevated else PyCardBackground)
                            .border(
                                1.dp,
                                if (isUser) PySignalOrange.copy(alpha = 0.4f) else PySurfaceBorderSubtle,
                                RoundedCornerShape(10.dp)
                            )
                            .padding(10.dp)
                    ) {
                        Text(
                            text = if (isUser) "YOU" else "JARVIS",
                            fontFamily = FontFamily.Monospace,
                            fontSize = 10.sp,
                            fontWeight = FontWeight.Bold,
                            color = if (isUser) PyAccentText else PyStatusInfo
                        )
                        Spacer(modifier = Modifier.height(4.dp))
                        if (isUser) {
                            Text(
                                text = msg.content.ifBlank { "..." },
                                style = PyTypography.bodyMedium,
                                color = PyTextPrimary
                            )
                        } else {
                            PyMarkdownText(
                                markdown = msg.content.ifBlank { "..." },
                                modifier = Modifier.fillMaxWidth()
                            )
                        }
                    }
                }
            }

            if (!isNearBottom && visibleMessages.isNotEmpty()) {
                Row(
                    modifier = Modifier
                        .align(Alignment.BottomEnd)
                        .padding(12.dp)
                        .clip(RoundedCornerShape(16.dp))
                        .background(PyCardElevated)
                        .border(1.dp, PySignalOrange, RoundedCornerShape(16.dp))
                        .clickable {
                            coroutineScope.launch {
                                listState.animateScrollToItem(visibleMessages.lastIndex)
                            }
                        }
                        .padding(horizontal = 10.dp, vertical = 6.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    Icon(
                        Icons.Default.KeyboardArrowDown,
                        contentDescription = "Jump to latest",
                        tint = PySignalOrange,
                        modifier = Modifier.size(16.dp)
                    )
                    Text(
                        text = "Latest",
                        fontFamily = FontFamily.Monospace,
                        fontSize = 10.sp,
                        fontWeight = FontWeight.Bold,
                        color = PyTextPrimary
                    )
                }
            }
        }

        // Bottom Bar: Accurate Mic/Speaker Status + End Voice Session (edge-to-edge safe)
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .background(PyBackgroundSecondary)
                .border(1.dp, PySurfaceBorderSubtle)
                .navigationBarsPadding()
                .imePadding()
                .padding(horizontal = 14.dp, vertical = 10.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            val isRecording = voiceUiState.voiceState == VoiceState.LISTENING
            val isSpeaking = voiceUiState.voiceState == VoiceState.SPEAKING
            val statusLabel = when {
                voiceUiState.isMuted -> "Muted"
                isRecording -> "Mic Recording"
                isSpeaking -> "Speaking"
                else -> "Mic Ready"
            }
            val statusIcon = when {
                voiceUiState.isMuted -> Icons.AutoMirrored.Filled.VolumeOff
                isSpeaking -> Icons.AutoMirrored.Filled.VolumeUp
                else -> Icons.Default.Mic
            }
            val statusTint = when {
                voiceUiState.isMuted -> PyStatusError
                isRecording -> PySignalOrange
                isSpeaking -> PySoftAmber
                else -> PyTextSecondary
            }

            Row(
                modifier = Modifier
                    .clip(RoundedCornerShape(8.dp))
                    .background(
                        when {
                            voiceUiState.isMuted -> PyStatusError.copy(alpha = 0.16f)
                            isRecording -> PySignalOrange.copy(alpha = 0.16f)
                            else -> PyCardElevated
                        }
                    )
                    .border(
                        1.dp,
                        if (isRecording) PySignalOrange else PySurfaceBorder,
                        RoundedCornerShape(8.dp)
                    )
                    .clickable { onToggleMute() }
                    .padding(horizontal = 12.dp, vertical = 8.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Icon(
                    imageVector = statusIcon,
                    contentDescription = statusLabel,
                    tint = statusTint,
                    modifier = Modifier.size(16.dp)
                )
                Text(
                    text = statusLabel,
                    fontFamily = FontFamily.Monospace,
                    fontSize = 11.sp,
                    color = PyTextPrimary
                )
            }

            PyButton(
                text = "End Session",
                onClick = {
                    onEndSession()
                    onBack()
                },
                isPrimary = false
            )
        }
    }
}

@Composable
private fun VoiceControlChip(
    label: String,
    active: Boolean,
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    onClick: () -> Unit
) {
    Row(
        modifier = Modifier
            .clip(RoundedCornerShape(16.dp))
            .background(if (active) PyAccentContainer else PyCardBackground)
            .border(
                1.dp,
                if (active) PySignalOrange else PySurfaceBorderSubtle,
                RoundedCornerShape(16.dp)
            )
            .clickable(onClick = onClick)
            .padding(horizontal = 10.dp, vertical = 5.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(4.dp)
    ) {
        Icon(
            imageVector = icon,
            contentDescription = label,
            tint = if (active) PyAccentText else PyTextSecondary,
            modifier = Modifier.size(13.dp)
        )
        Text(
            text = label,
            fontFamily = FontFamily.Monospace,
            fontSize = 10.sp,
            fontWeight = if (active) FontWeight.Bold else FontWeight.Medium,
            color = if (active) PyAccentText else PyTextSecondary
        )
    }
}

@Composable
private fun JarvisAmplitudeVisualizer(
    voiceState: VoiceState,
    amplitude: Float,
    accentColor: Color,
    modifier: Modifier = Modifier
) {
    val isActivePulse = voiceState == VoiceState.LISTENING ||
        voiceState == VoiceState.THINKING ||
        voiceState == VoiceState.PROCESSING ||
        voiceState == VoiceState.SPEAKING

    val pulseTransition = rememberInfiniteTransition(label = "jarvisPulse")
    val pulseFraction by pulseTransition.animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 1000),
            repeatMode = RepeatMode.Reverse
        ),
        label = "pulseFraction"
    )

    val ringColor = when (voiceState) {
        VoiceState.LISTENING -> accentColor
        VoiceState.SPEAKING -> PySoftAmber
        VoiceState.THINKING, VoiceState.PROCESSING, VoiceState.INITIALIZING -> PyStatusInfo
        VoiceState.ERROR -> PyStatusError
        else -> PySurfaceBorder
    }

    Canvas(modifier = modifier) {
        val center = Offset(size.width / 2f, size.height / 2f)
        val baseRadius = size.minDimension * 0.31f
        val effectiveAmp = if (isActivePulse && amplitude < 0.05f) {
            0.12f + pulseFraction * 0.18f
        } else {
            amplitude.coerceIn(0f, 1f)
        }
        val dynamicBoost = effectiveAmp * (size.minDimension * 0.14f)

        drawCircle(
            color = ringColor.copy(alpha = 0.20f),
            radius = baseRadius + dynamicBoost + 10f,
            center = center,
            style = Stroke(width = 2.5f)
        )
        drawCircle(
            color = ringColor.copy(alpha = 0.55f),
            radius = baseRadius + dynamicBoost * 0.6f,
            center = center,
            style = Stroke(width = 3.5f)
        )

        val barCount = 24
        for (i in 0 until barCount) {
            val angle = (2.0 * Math.PI * i) / barCount
            val barLength = if (effectiveAmp > 0.02f) {
                4f + effectiveAmp * 16f * (0.6f + 0.4f * ((i % 3) / 2f))
            } else {
                3f
            }
            val startR = baseRadius + 3f
            val endR = startR + barLength
            val start = Offset(
                x = center.x + (startR * cos(angle)).toFloat(),
                y = center.y + (startR * sin(angle)).toFloat()
            )
            val end = Offset(
                x = center.x + (endR * cos(angle)).toFloat(),
                y = center.y + (endR * sin(angle)).toFloat()
            )
            drawLine(
                color = ringColor.copy(alpha = if (effectiveAmp > 0.02f) 0.85f else 0.30f),
                start = start,
                end = end,
                strokeWidth = 2.5f
            )
        }
    }
}
