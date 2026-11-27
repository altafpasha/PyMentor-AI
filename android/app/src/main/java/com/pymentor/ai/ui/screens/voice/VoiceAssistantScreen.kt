package com.pymentor.ai.ui.screens.voice

import androidx.activity.compose.BackHandler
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
import com.pymentor.ai.ui.theme.*
import com.pymentor.ai.voice.api.VoiceState
import com.pymentor.ai.voice.pipeline.VoiceSessionUiState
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
    onBack: () -> Unit,
    onSwitchToTextMode: () -> Unit,
    onStartListening: () -> Unit,
    onStopListening: () -> Unit,
    onInterruptAndListen: () -> Unit,
    onTogglePauseSpeaking: () -> Unit,
    onStopAll: () -> Unit,
    onToggleMute: () -> Unit,
    onClearHistory: () -> Unit,
    onQuickAction: (AiAction, String) -> Unit,
    onOpenVoiceModels: () -> Unit,
    onRetry: () -> Unit,
    modifier: Modifier = Modifier
) {
    BackHandler(enabled = true) { onBack() }

    val listState = rememberLazyListState()
    var showMetrics by remember { mutableStateOf(false) }

    LaunchedEffect(messages.size) {
        if (messages.isNotEmpty()) {
            listState.animateScrollToItem(messages.size - 1)
        }
    }

    val stateLabel = when (voiceUiState.voiceState) {
        VoiceState.IDLE -> "Talk to your AI mentor"
        VoiceState.INITIALIZING -> "Initializing voice engines..."
        VoiceState.LISTENING -> "Listening..."
        VoiceState.PROCESSING -> "Understanding your question..."
        VoiceState.THINKING -> "Your AI mentor is thinking..."
        VoiceState.SPEAKING -> if (voiceUiState.isPausedSpeaking) "Paused" else "JARVIS is speaking..."
        VoiceState.INTERRUPTED -> "Interrupted — listening..."
        VoiceState.ERROR -> "Voice attention needed"
    }

    val activeAmplitude = when (voiceUiState.voiceState) {
        VoiceState.LISTENING -> voiceUiState.micAmplitude
        VoiceState.SPEAKING -> if (voiceUiState.isPausedSpeaking) 0f else voiceUiState.speakerAmplitude
        else -> 0f
    }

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
                .padding(horizontal = 8.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            IconButton(onClick = onBack, modifier = Modifier.size(44.dp)) {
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
                Spacer(modifier = Modifier.width(6.dp))
            }
            IconButton(
                onClick = { showMetrics = !showMetrics },
                modifier = Modifier.size(40.dp)
            ) {
                Icon(
                    Icons.Default.Speed,
                    contentDescription = "Session Metrics",
                    tint = if (showMetrics) PySignalOrange else PyTextSecondary,
                    modifier = Modifier.size(18.dp)
                )
            }
            IconButton(
                onClick = onSwitchToTextMode,
                modifier = Modifier.size(40.dp)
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
                modifier = Modifier.size(40.dp)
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

        // Central Visualizer & State
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 14.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Box(
                modifier = Modifier.size(148.dp),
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
                            VoiceState.IDLE, VoiceState.ERROR -> onStartListening()
                            VoiceState.LISTENING -> onStopListening()
                            VoiceState.SPEAKING, VoiceState.THINKING -> onInterruptAndListen()
                            else -> onStopAll()
                        }
                    },
                    modifier = Modifier
                        .size(72.dp)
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
                            VoiceState.SPEAKING, VoiceState.THINKING -> Icons.Default.Mic
                            VoiceState.ERROR -> Icons.Default.Refresh
                            else -> Icons.Default.Mic
                        },
                        contentDescription = "Voice Action",
                        tint = if (voiceUiState.voiceState == VoiceState.LISTENING) PyOnAccent else PyTextPrimary,
                        modifier = Modifier.size(30.dp)
                    )
                }
            }

            Spacer(modifier = Modifier.height(8.dp))

            Text(
                text = stateLabel,
                style = PyTypography.titleMedium,
                color = if (voiceUiState.voiceState == VoiceState.ERROR) PyStatusError else PyTextPrimary,
                textAlign = TextAlign.Center
            )

            if (voiceUiState.liveTranscript.isNotBlank()) {
                Spacer(modifier = Modifier.height(4.dp))
                Text(
                    text = "\"${voiceUiState.liveTranscript}\"",
                    style = PyTypography.bodyMedium,
                    color = PySignalOrange,
                    textAlign = TextAlign.Center,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )
            }

            if (voiceUiState.usingSystemTtsFallback && voiceUiState.voiceState == VoiceState.SPEAKING) {
                Spacer(modifier = Modifier.height(4.dp))
                PyBadge(text = "SYSTEM VOICE FALLBACK", color = PyStatusInfo)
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
                        .padding(12.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Text(
                        text = if (voiceUiState.isSttModelMissing) "Voice model not installed" else errMessage,
                        style = PyTypography.bodyMedium,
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
                                text = "Use text mode",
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

            // Speaking / Thinking controls
            if (voiceUiState.voiceState == VoiceState.SPEAKING ||
                voiceUiState.voiceState == VoiceState.THINKING
            ) {
                Spacer(modifier = Modifier.height(10.dp))
                Row(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    PyButton(
                        text = "Interrupt",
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
            } else if (voiceUiState.voiceState == VoiceState.IDLE) {
                Spacer(modifier = Modifier.height(8.dp))
                PyButton(
                    text = "Start talking",
                    onClick = onStartListening,
                    isPrimary = true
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

        // Conversation Transcript
        LazyColumn(
            state = listState,
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth()
                .padding(horizontal = 14.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            items(messages.takeLast(20), key = { it.id }) { msg ->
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
                    Spacer(modifier = Modifier.height(3.dp))
                    Text(
                        text = msg.content.ifBlank { "..." },
                        style = PyTypography.bodyMedium,
                        color = PyTextPrimary
                    )
                }
            }
        }

        // Bottom Bar: Mute, End Voice Session
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .background(PyBackgroundSecondary)
                .border(1.dp, PySurfaceBorderSubtle)
                .padding(horizontal = 16.dp, vertical = 10.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Row(
                modifier = Modifier
                    .clip(RoundedCornerShape(8.dp))
                    .background(if (voiceUiState.isMuted) PyStatusError.copy(alpha = 0.16f) else PyCardElevated)
                    .border(1.dp, PySurfaceBorder, RoundedCornerShape(8.dp))
                    .clickable { onToggleMute() }
                    .padding(horizontal = 12.dp, vertical = 8.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Icon(
                    imageVector = if (voiceUiState.isMuted) Icons.AutoMirrored.Filled.VolumeOff else Icons.Default.Mic,
                    contentDescription = "Mute",
                    tint = if (voiceUiState.isMuted) PyStatusError else PyTextPrimary,
                    modifier = Modifier.size(16.dp)
                )
                Text(
                    text = if (voiceUiState.isMuted) "Muted" else "Mic Active",
                    fontFamily = FontFamily.Monospace,
                    fontSize = 11.sp,
                    color = PyTextPrimary
                )
            }

            PyButton(
                text = "End Session",
                onClick = {
                    onStopAll()
                    onBack()
                },
                isPrimary = false
            )
        }
    }
}

@Composable
private fun JarvisAmplitudeVisualizer(
    voiceState: VoiceState,
    amplitude: Float,
    accentColor: Color,
    modifier: Modifier = Modifier
) {
    val ringColor = when (voiceState) {
        VoiceState.LISTENING -> accentColor
        VoiceState.SPEAKING -> PySoftAmber
        VoiceState.THINKING, VoiceState.PROCESSING, VoiceState.INITIALIZING -> PyStatusInfo
        VoiceState.ERROR -> PyStatusError
        else -> PySurfaceBorder
    }

    Canvas(modifier = modifier) {
        val center = Offset(size.width / 2f, size.height / 2f)
        val baseRadius = size.minDimension * 0.30f
        val dynamicBoost = amplitude.coerceIn(0f, 1f) * (size.minDimension * 0.16f)

        drawCircle(
            color = ringColor.copy(alpha = 0.20f),
            radius = baseRadius + dynamicBoost + 14f,
            center = center,
            style = Stroke(width = 3f)
        )
        drawCircle(
            color = ringColor.copy(alpha = 0.55f),
            radius = baseRadius + dynamicBoost * 0.6f,
            center = center,
            style = Stroke(width = 4f)
        )

        // Radial audio bars driven by real audio RMS amplitude
        val barCount = 24
        for (i in 0 until barCount) {
            val angle = (2.0 * Math.PI * i) / barCount
            val barLength = if (amplitude > 0.01f) {
                6f + amplitude * 24f * (0.6f + 0.4f * ((i % 3) / 2f))
            } else {
                4f
            }
            val startR = baseRadius + 4f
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
                color = ringColor.copy(alpha = if (amplitude > 0.01f) 0.85f else 0.30f),
                start = start,
                end = end,
                strokeWidth = 3f
            )
        }
    }
}
