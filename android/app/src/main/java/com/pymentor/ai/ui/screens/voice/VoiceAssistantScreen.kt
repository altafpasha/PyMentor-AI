package com.pymentor.ai.ui.screens.voice

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.LinearEasing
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
import androidx.compose.material.icons.automirrored.filled.MenuBook
import androidx.compose.material.icons.automirrored.filled.VolumeOff
import androidx.compose.material.icons.automirrored.filled.VolumeUp
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.pymentor.ai.feature.tutor.ChatMessage
import com.pymentor.ai.prompts.AiAction
import com.pymentor.ai.ui.components.PyButton
import com.pymentor.ai.ui.components.PyMarkdownText
import com.pymentor.ai.ui.theme.*
import com.pymentor.ai.voice.api.VoiceState
import com.pymentor.ai.voice.pipeline.VoiceSessionUiState
import kotlinx.coroutines.launch
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

data class VoiceQuickAction(
    val label: String,
    val action: AiAction,
    val prompt: String,
    val icon: ImageVector
)

private val voiceQuickActions = listOf(
    VoiceQuickAction("Explain my code", AiAction.EXPLAIN, "Explain my current code simply.", Icons.Default.Code),
    VoiceQuickAction("Explain this lesson", AiAction.TEACH, "Explain this lesson.", Icons.AutoMirrored.Filled.MenuBook),
    VoiceQuickAction("Help with task", AiAction.HINT, "Help me with my current task.", Icons.Default.Lightbulb),
    VoiceQuickAction("Debug error", AiAction.DEBUG, "Why is my code not working?", Icons.Default.BugReport),
    VoiceQuickAction("Quiz me", AiAction.QUIZ, "Quiz me on this lesson.", Icons.Default.Quiz)
)

@OptIn(ExperimentalMaterial3Api::class)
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
    onNewConversation: () -> Unit = onClearHistory,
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
    var showVoiceSettingsSheet by remember { mutableStateOf(false) }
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

    val stateTitle = when (voiceUiState.voiceState) {
        VoiceState.IDLE -> "Tap to talk"
        VoiceState.INITIALIZING -> "Starting voice..."
        VoiceState.LISTENING -> "Listening..."
        VoiceState.PROCESSING, VoiceState.THINKING -> "Thinking..."
        VoiceState.SPEAKING -> if (voiceUiState.isPausedSpeaking) "Paused" else "Jarvis is speaking"
        VoiceState.INTERRUPTED -> "Listening..."
        VoiceState.ERROR -> "Attention needed"
        VoiceState.SESSION_ENDED -> "Session ended"
    }

    val stateSubtitle = when (voiceUiState.voiceState) {
        VoiceState.IDLE -> if (visibleMessages.isEmpty()) "Ask anything about Python." else "Ready when you are."
        VoiceState.INITIALIZING -> "Preparing microphone & speech engine..."
        VoiceState.LISTENING -> "I'm listening..."
        VoiceState.PROCESSING -> "Transcribing your voice..."
        VoiceState.THINKING -> "Thinking about your question..."
        VoiceState.SPEAKING -> if (voiceUiState.isPausedSpeaking) "Tap Resume to continue." else "Explaining it to you..."
        VoiceState.INTERRUPTED -> "I'm listening..."
        VoiceState.ERROR -> "Something went wrong. Try again."
        VoiceState.SESSION_ENDED -> "Tap mic to start a new turn."
    }

    val activeAmplitude = when (voiceUiState.voiceState) {
        VoiceState.LISTENING -> voiceUiState.micAmplitude
        VoiceState.SPEAKING -> if (voiceUiState.isPausedSpeaking) 0f else voiceUiState.speakerAmplitude
        else -> 0f
    }

    val canReplay = (voiceUiState.spokenResponse.isNotBlank() ||
        visibleMessages.any { it.sender != "user" && it.content.isNotBlank() }) &&
        voiceUiState.voiceState != VoiceState.LISTENING &&
        voiceUiState.voiceState != VoiceState.THINKING &&
        voiceUiState.voiceState != VoiceState.PROCESSING

    Column(
        modifier = modifier
            .fillMaxSize()
            .background(PyBackground)
    ) {
        // A. Compact Top App Bar
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .background(PyBackgroundSecondary)
                .statusBarsPadding()
                .padding(horizontal = 8.dp, vertical = 6.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            IconButton(
                onClick = {
                    onEndSession()
                    onBack()
                },
                modifier = Modifier.size(44.dp)
            ) {
                Icon(
                    imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                    contentDescription = "Back",
                    tint = PyTextPrimary
                )
            }

            Column(
                modifier = Modifier
                    .weight(1f)
                    .padding(horizontal = 4.dp)
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Text(
                        text = "JARVIS",
                        style = PyTypography.headlineMedium.copy(fontSize = 16.sp),
                        color = PyTextPrimary,
                        maxLines = 1
                    )
                    if (isOffline) {
                        Box(
                            modifier = Modifier
                                .clip(RoundedCornerShape(4.dp))
                                .background(PyStatusWarning.copy(alpha = 0.16f))
                                .padding(horizontal = 5.dp, vertical = 1.dp)
                        ) {
                            Text(
                                text = "OFFLINE",
                                fontFamily = FontFamily.Monospace,
                                fontSize = 9.sp,
                                fontWeight = FontWeight.Bold,
                                color = PyStatusWarning
                            )
                        }
                    }
                }
                val subtitle = listOfNotNull(
                    activeLessonTitle?.takeIf { it.isNotBlank() },
                    activeModelName?.takeIf { it.isNotBlank() }
                ).joinToString(" • ").ifBlank { "Python Voice Tutor" }
                Text(
                    text = subtitle,
                    style = PyTypography.labelSmall,
                    color = PyTextSecondary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }

            IconButton(
                onClick = onNewConversation,
                modifier = Modifier.size(40.dp)
            ) {
                Icon(
                    imageVector = Icons.Default.AddComment,
                    contentDescription = "New Conversation",
                    tint = PyTextSecondary,
                    modifier = Modifier.size(20.dp)
                )
            }
            IconButton(
                onClick = {
                    onEndSession()
                    onSwitchToTextMode()
                },
                modifier = Modifier.size(40.dp)
            ) {
                Icon(
                    imageVector = Icons.Default.History,
                    contentDescription = "Conversation History",
                    tint = PyTextSecondary,
                    modifier = Modifier.size(20.dp)
                )
            }
            IconButton(
                onClick = onClearHistory,
                modifier = Modifier.size(40.dp)
            ) {
                Icon(
                    imageVector = Icons.Default.DeleteOutline,
                    contentDescription = "Clear Conversation",
                    tint = PyTextSecondary,
                    modifier = Modifier.size(20.dp)
                )
            }
            IconButton(
                onClick = { showVoiceSettingsSheet = true },
                modifier = Modifier.size(40.dp)
            ) {
                Icon(
                    imageVector = Icons.Default.Tune,
                    contentDescription = "Voice Settings",
                    tint = PySignalOrange,
                    modifier = Modifier.size(20.dp)
                )
            }
        }
        HorizontalDivider(color = PySurfaceBorderSubtle, thickness = 1.dp)

        // Optional Telemetry Banner (toggled from Voice Settings sheet)
        val metrics = voiceUiState.lastMetrics
        AnimatedVisibility(visible = showMetrics && metrics != null) {
            if (metrics != null) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(PyCardBackground)
                        .padding(horizontal = 14.dp, vertical = 8.dp)
                ) {
                    Text(
                        text = metrics.toDebugReport(),
                        fontFamily = FontFamily.Monospace,
                        fontSize = 10.sp,
                        color = PyTextSecondary
                    )
                }
            }
        }

        // B & C. Centered AI Voice Orb Visualizer + Contextual Status Text
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 10.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Box(
                modifier = Modifier.size(116.dp),
                contentAlignment = Alignment.Center
            ) {
                JarvisVoiceOrbVisualizer(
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
                        .size(64.dp)
                        .clip(CircleShape)
                        .background(
                            when (voiceUiState.voiceState) {
                                VoiceState.LISTENING, VoiceState.INTERRUPTED -> PySignalOrange
                                VoiceState.SPEAKING -> PySoftAmber
                                VoiceState.ERROR -> PyStatusError.copy(alpha = 0.22f)
                                else -> PyCardElevated
                            }
                        )
                        .border(
                            width = 1.5.dp,
                            color = when (voiceUiState.voiceState) {
                                VoiceState.LISTENING, VoiceState.INTERRUPTED -> PySignalOrange
                                VoiceState.ERROR -> PyStatusError
                                VoiceState.SPEAKING -> PySoftAmber
                                else -> PySurfaceBorder
                            },
                            shape = CircleShape
                        )
                ) {
                    Icon(
                        imageVector = when (voiceUiState.voiceState) {
                            VoiceState.LISTENING, VoiceState.INTERRUPTED -> Icons.Default.Stop
                            VoiceState.SPEAKING -> Icons.AutoMirrored.Filled.VolumeUp
                            VoiceState.THINKING, VoiceState.PROCESSING, VoiceState.INITIALIZING -> Icons.Default.GraphicEq
                            VoiceState.ERROR -> Icons.Default.Refresh
                            else -> Icons.Default.Mic
                        },
                        contentDescription = stateTitle,
                        tint = when (voiceUiState.voiceState) {
                            VoiceState.LISTENING, VoiceState.INTERRUPTED, VoiceState.SPEAKING -> PyOnAccent
                            VoiceState.ERROR -> PyStatusError
                            else -> PyTextPrimary
                        },
                        modifier = Modifier.size(28.dp)
                    )
                }
            }

            Spacer(modifier = Modifier.height(6.dp))

            Text(
                text = stateTitle,
                style = PyTypography.titleMedium,
                color = if (voiceUiState.voiceState == VoiceState.ERROR) PyStatusError else PyTextPrimary,
                textAlign = TextAlign.Center
            )
            Text(
                text = stateSubtitle,
                style = PyTypography.bodySmall,
                color = PyTextSecondary,
                textAlign = TextAlign.Center
            )

            if (voiceUiState.liveTranscript.isNotBlank()) {
                Spacer(modifier = Modifier.height(4.dp))
                Text(
                    text = "\"${voiceUiState.liveTranscript}\"",
                    style = PyTypography.bodySmall,
                    color = PyAccentText,
                    textAlign = TextAlign.Center,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )
            }

            // Error Card with Retry & Preserved Question
            val errMessage = voiceUiState.errorMessage
            if (voiceUiState.voiceState == VoiceState.ERROR && !errMessage.isNullOrBlank()) {
                Spacer(modifier = Modifier.height(10.dp))
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(12.dp))
                        .background(PyCardBackground)
                        .border(1.dp, PyStatusError.copy(alpha = 0.45f), RoundedCornerShape(12.dp))
                        .padding(12.dp),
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
                                text = "Download Voice Model",
                                onClick = onOpenVoiceModels,
                                isPrimary = true,
                                modifier = Modifier.weight(1f)
                            )
                            PyButton(
                                text = "Text Mode",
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

            // Contextual Speech / Thinking Controls
            if (voiceUiState.voiceState == VoiceState.SPEAKING ||
                voiceUiState.voiceState == VoiceState.THINKING ||
                voiceUiState.voiceState == VoiceState.PROCESSING
            ) {
                Spacer(modifier = Modifier.height(8.dp))
                Row(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    if (voiceUiState.voiceState == VoiceState.SPEAKING) {
                        SmallVoiceActionPill(
                            label = if (voiceUiState.isPausedSpeaking) "Resume" else "Pause",
                            icon = if (voiceUiState.isPausedSpeaking) Icons.Default.PlayArrow else Icons.Default.Pause,
                            onClick = onTogglePauseSpeaking
                        )
                    }
                    SmallVoiceActionPill(
                        label = "Stop Speaking",
                        icon = Icons.Default.Stop,
                        onClick = onStopAll
                    )
                }
            } else if (canReplay && voiceUiState.voiceState == VoiceState.IDLE) {
                Spacer(modifier = Modifier.height(6.dp))
                SmallVoiceActionPill(
                    label = "Replay Last",
                    icon = Icons.Default.Replay,
                    onClick = onReplayLast
                )
            }
        }

        // E. Horizontally Scrollable Compact Quick Actions
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState())
                .padding(horizontal = 14.dp, vertical = 4.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            voiceQuickActions.forEach { qa ->
                Row(
                    modifier = Modifier
                        .clip(RoundedCornerShape(20.dp))
                        .background(PyCardBackground)
                        .border(1.dp, PySurfaceBorderSubtle, RoundedCornerShape(20.dp))
                        .clickable { onQuickAction(qa.action, qa.prompt) }
                        .padding(horizontal = 12.dp, vertical = 8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Icon(
                        imageVector = qa.icon,
                        contentDescription = null,
                        tint = PySignalOrange,
                        modifier = Modifier.size(14.dp)
                    )
                    Text(
                        text = qa.label,
                        style = PyTypography.labelMedium,
                        color = PyTextPrimary,
                        maxLines = 1,
                        softWrap = false
                    )
                }
            }
        }

        // F & G. Modern Scrollable Conversation Area with Markdown & Code Blocks
        Box(
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth()
        ) {
            if (visibleMessages.isEmpty()) {
                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(horizontal = 24.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.Center
                ) {
                    Text(
                        text = "Start a voice conversation",
                        style = PyTypography.titleMedium,
                        color = PyTextPrimary
                    )
                    Spacer(modifier = Modifier.height(6.dp))
                    Text(
                        text = "Tap the microphone above or pick a quick action to ask about Python, your code, or the current lesson.",
                        style = PyTypography.bodyMedium,
                        color = PyTextSecondary,
                        textAlign = TextAlign.Center
                    )
                }
            } else {
                LazyColumn(
                    state = listState,
                    modifier = Modifier.fillMaxSize(),
                    contentPadding = PaddingValues(horizontal = 16.dp, vertical = 10.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    items(visibleMessages, key = { it.id }) { msg ->
                        val isUser = msg.sender == "user"
                        if (isUser) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.End
                            ) {
                                Box(
                                    modifier = Modifier
                                        .widthIn(max = 300.dp)
                                        .clip(
                                            RoundedCornerShape(
                                                topStart = 16.dp,
                                                topEnd = 16.dp,
                                                bottomStart = 16.dp,
                                                bottomEnd = 4.dp
                                            )
                                        )
                                        .background(PyAccentContainer)
                                        .padding(horizontal = 14.dp, vertical = 10.dp)
                                ) {
                                    Text(
                                        text = msg.content.ifBlank { "..." },
                                        style = PyTypography.bodyMedium,
                                        color = PyTextPrimary
                                    )
                                }
                            }
                        } else {
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(end = 12.dp)
                            ) {
                                Text(
                                    text = "JARVIS",
                                    fontFamily = FontFamily.Monospace,
                                    fontSize = 10.sp,
                                    fontWeight = FontWeight.Bold,
                                    letterSpacing = 0.8.sp,
                                    color = PyAccentText
                                )
                                Spacer(modifier = Modifier.height(4.dp))
                                PyMarkdownText(
                                    markdown = msg.content.ifBlank { "..." },
                                    modifier = Modifier.fillMaxWidth()
                                )
                            }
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
                        imageVector = Icons.Default.KeyboardArrowDown,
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

        // H. Fixed Bottom Controls (inset-safe, non-overlapping)
        HorizontalDivider(color = PySurfaceBorderSubtle, thickness = 1.dp)
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .background(PyBackgroundSecondary)
                .navigationBarsPadding()
                .imePadding()
                .padding(horizontal = 16.dp, vertical = 10.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            val isRecording = voiceUiState.voiceState == VoiceState.LISTENING
            val isSpeaking = voiceUiState.voiceState == VoiceState.SPEAKING

            Row(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                // Primary Mic / Status Button
                Row(
                    modifier = Modifier
                        .heightIn(min = 42.dp)
                        .clip(RoundedCornerShape(21.dp))
                        .background(
                            when {
                                voiceUiState.isMuted -> PyStatusError.copy(alpha = 0.16f)
                                isRecording -> PySignalOrange
                                isSpeaking -> PySoftAmber.copy(alpha = 0.18f)
                                else -> PyCardElevated
                            }
                        )
                        .border(
                            1.dp,
                            when {
                                voiceUiState.isMuted -> PyStatusError.copy(alpha = 0.5f)
                                isRecording -> PySignalOrange
                                else -> PySurfaceBorder
                            },
                            RoundedCornerShape(21.dp)
                        )
                        .clickable {
                            when (voiceUiState.voiceState) {
                                VoiceState.LISTENING -> onStopListening()
                                VoiceState.SPEAKING, VoiceState.THINKING, VoiceState.PROCESSING -> onInterruptAndListen()
                                else -> onStartListening()
                            }
                        }
                        .padding(horizontal = 14.dp, vertical = 8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Icon(
                        imageVector = when {
                            voiceUiState.isMuted -> Icons.Default.MicOff
                            isRecording -> Icons.Default.Stop
                            isSpeaking -> Icons.AutoMirrored.Filled.VolumeUp
                            else -> Icons.Default.Mic
                        },
                        contentDescription = "Microphone",
                        tint = if (isRecording) PyOnAccent else if (voiceUiState.isMuted) PyStatusError else PyTextPrimary,
                        modifier = Modifier.size(18.dp)
                    )
                    Text(
                        text = when {
                            voiceUiState.isMuted -> "Muted"
                            isRecording -> "Listening"
                            isSpeaking -> "Interrupt"
                            else -> "Tap to Talk"
                        },
                        style = PyTypography.labelMedium,
                        fontWeight = FontWeight.SemiBold,
                        color = if (isRecording) PyOnAccent else PyTextPrimary
                    )
                }

                // Mute Toggle Icon
                IconButton(
                    onClick = onToggleMute,
                    modifier = Modifier
                        .size(42.dp)
                        .clip(CircleShape)
                        .background(if (voiceUiState.isMuted) PyStatusError.copy(alpha = 0.16f) else PyCardBackground)
                ) {
                    Icon(
                        imageVector = if (voiceUiState.isMuted) Icons.Default.MicOff else Icons.Default.MicNone,
                        contentDescription = if (voiceUiState.isMuted) "Unmute Microphone" else "Mute Microphone",
                        tint = if (voiceUiState.isMuted) PyStatusError else PyTextSecondary,
                        modifier = Modifier.size(18.dp)
                    )
                }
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

    // D. Secondary Voice Controls Bottom Sheet
    if (showVoiceSettingsSheet) {
        ModalBottomSheet(
            onDismissRequest = { showVoiceSettingsSheet = false },
            containerColor = PyCardBackground,
            contentColor = PyTextPrimary
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .navigationBarsPadding()
                    .padding(horizontal = 20.dp, vertical = 8.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Text(
                    text = "Voice Tutor Settings",
                    style = PyTypography.headlineMedium,
                    color = PyTextPrimary
                )

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text("Auto-Speak Replies", style = PyTypography.titleMedium, color = PyTextPrimary)
                        Text("Read Jarvis responses aloud automatically", style = PyTypography.bodySmall, color = PyTextSecondary)
                    }
                    Switch(
                        checked = autoSpeakEnabled,
                        onCheckedChange = { onToggleAutoSpeak() },
                        colors = SwitchDefaults.colors(checkedThumbColor = PyOnAccent, checkedTrackColor = PySignalOrange)
                    )
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text("Continuous Conversation", style = PyTypography.titleMedium, color = PyTextPrimary)
                        Text("Listen again automatically after speaking", style = PyTypography.bodySmall, color = PyTextSecondary)
                    }
                    Switch(
                        checked = continuousModeEnabled,
                        onCheckedChange = { onToggleContinuousMode() },
                        colors = SwitchDefaults.colors(checkedThumbColor = PyOnAccent, checkedTrackColor = PySignalOrange)
                    )
                }

                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(10.dp))
                        .background(PyBackgroundSecondary)
                        .clickable { onCycleSpeechSpeed() }
                        .padding(horizontal = 14.dp, vertical = 12.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp), verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Default.Speed, contentDescription = null, tint = PySignalOrange)
                        Text("Speech Speed", style = PyTypography.titleMedium, color = PyTextPrimary)
                    }
                    Text(
                        text = "${String.format("%.2gx", speechSpeed)}",
                        style = PyTypography.labelLarge,
                        color = PyAccentText
                    )
                }

                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(10.dp))
                        .background(PyBackgroundSecondary)
                        .clickable {
                            showVoiceSettingsSheet = false
                            onOpenVoiceModels()
                        }
                        .padding(horizontal = 14.dp, vertical = 12.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp), verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Default.RecordVoiceOver, contentDescription = null, tint = PySignalOrange)
                        Text("Voice & Speech Models", style = PyTypography.titleMedium, color = PyTextPrimary)
                    }
                    Icon(Icons.Default.ChevronRight, contentDescription = null, tint = PyTextSecondary)
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    if (canReplay) {
                        PyButton(
                            text = "Replay",
                            onClick = {
                                showVoiceSettingsSheet = false
                                onReplayLast()
                            },
                            isPrimary = false,
                            modifier = Modifier.weight(1f)
                        )
                    }
                    PyButton(
                        text = if (showMetrics) "Hide Metrics" else "Show Metrics",
                        onClick = { showMetrics = !showMetrics },
                        isPrimary = false,
                        modifier = Modifier.weight(1f)
                    )
                }
                Spacer(modifier = Modifier.height(12.dp))
            }
        }
    }
}

@Composable
private fun SmallVoiceActionPill(
    label: String,
    icon: ImageVector,
    onClick: () -> Unit
) {
    Row(
        modifier = Modifier
            .clip(RoundedCornerShape(18.dp))
            .background(PyCardElevated)
            .border(1.dp, PySurfaceBorder, RoundedCornerShape(18.dp))
            .clickable(onClick = onClick)
            .padding(horizontal = 12.dp, vertical = 6.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        Icon(
            imageVector = icon,
            contentDescription = label,
            tint = PySignalOrange,
            modifier = Modifier.size(14.dp)
        )
        Text(
            text = label,
            style = PyTypography.labelMedium,
            color = PyTextPrimary
        )
    }
}

@Composable
private fun JarvisVoiceOrbVisualizer(
    voiceState: VoiceState,
    amplitude: Float,
    accentColor: Color,
    modifier: Modifier = Modifier
) {
    val isListening = voiceState == VoiceState.LISTENING || voiceState == VoiceState.INTERRUPTED
    val isSpeaking = voiceState == VoiceState.SPEAKING
    val isThinking = voiceState == VoiceState.THINKING || voiceState == VoiceState.PROCESSING || voiceState == VoiceState.INITIALIZING

    val transition = rememberInfiniteTransition(label = "jarvisOrb")
    val pulseFraction by transition.animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = if (isListening || isSpeaking) 750 else 1600),
            repeatMode = RepeatMode.Reverse
        ),
        label = "pulseFraction"
    )
    val rotationAngle by transition.animateFloat(
        initialValue = 0f,
        targetValue = 360f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 2400, easing = LinearEasing),
            repeatMode = RepeatMode.Restart
        ),
        label = "rotationAngle"
    )

    val ringColor = when {
        isListening -> accentColor
        isSpeaking -> PySoftAmber
        isThinking -> PyStatusInfo
        voiceState == VoiceState.ERROR -> PyStatusError
        else -> PySurfaceBorder
    }

    Canvas(modifier = modifier) {
        val center = Offset(size.width / 2f, size.height / 2f)
        val baseRadius = size.minDimension * 0.30f

        when {
            isListening || isSpeaking -> {
                val effectiveAmp = if (amplitude < 0.05f) 0.16f + pulseFraction * 0.22f else amplitude.coerceIn(0f, 1f)
                val boost = effectiveAmp * (size.minDimension * 0.15f)

                drawCircle(
                    brush = Brush.radialGradient(
                        colors = listOf(ringColor.copy(alpha = 0.22f), Color.Transparent),
                        center = center,
                        radius = baseRadius + boost + 18f
                    ),
                    radius = baseRadius + boost + 18f,
                    center = center
                )
                drawCircle(
                    color = ringColor.copy(alpha = 0.55f),
                    radius = baseRadius + boost * 0.5f,
                    center = center,
                    style = Stroke(width = 3f)
                )

                val barCount = 28
                for (i in 0 until barCount) {
                    val angle = (2.0 * PI * i) / barCount
                    val wave = 0.5f + 0.5f * sin(angle * 3.0 + pulseFraction * PI * 2.0).toFloat()
                    val barLen = 4f + effectiveAmp * 16f * wave
                    val startR = baseRadius + 4f
                    val endR = startR + barLen
                    drawLine(
                        color = ringColor.copy(alpha = 0.85f),
                        start = Offset(center.x + (startR * cos(angle)).toFloat(), center.y + (startR * sin(angle)).toFloat()),
                        end = Offset(center.x + (endR * cos(angle)).toFloat(), center.y + (endR * sin(angle)).toFloat()),
                        strokeWidth = 2.6f
                    )
                }
            }
            isThinking -> {
                val pulseRadius = baseRadius + 4f + pulseFraction * 8f
                drawCircle(
                    color = ringColor.copy(alpha = 0.25f),
                    radius = pulseRadius + 8f,
                    center = center,
                    style = Stroke(width = 2f)
                )
                drawArc(
                    color = ringColor,
                    startAngle = rotationAngle,
                    sweepAngle = 110f,
                    useCenter = false,
                    topLeft = Offset(center.x - pulseRadius, center.y - pulseRadius),
                    size = androidx.compose.ui.geometry.Size(pulseRadius * 2f, pulseRadius * 2f),
                    style = Stroke(width = 3.5f)
                )
            }
            voiceState == VoiceState.ERROR -> {
                drawCircle(
                    color = PyStatusError.copy(alpha = 0.45f),
                    radius = baseRadius + 6f,
                    center = center,
                    style = Stroke(width = 2.5f)
                )
            }
            else -> {
                // IDLE / SESSION_ENDED: calm, subtle pulse — never animate as Listening
                val calmRadius = baseRadius + 3f + pulseFraction * 4f
                drawCircle(
                    color = accentColor.copy(alpha = 0.14f + pulseFraction * 0.08f),
                    radius = calmRadius + 6f,
                    center = center,
                    style = Stroke(width = 1.8f)
                )
                drawCircle(
                    color = PySurfaceBorder.copy(alpha = 0.7f),
                    radius = baseRadius,
                    center = center,
                    style = Stroke(width = 2f)
                )
            }
        }
    }
}
