package com.pymentor.ai.ui.screens.settings

import android.app.TimePickerDialog
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.pymentor.ai.BuildConfig
import com.pymentor.ai.core.common.Formatters
import com.pymentor.ai.core.storage.UserPreferencesSnapshot
import com.pymentor.ai.ui.components.PyBadge
import com.pymentor.ai.ui.components.PyButton
import com.pymentor.ai.ui.components.pyOutlinedTextFieldColors
import com.pymentor.ai.ui.theme.*

@Composable
fun SettingsScreen(
    prefs: UserPreferencesSnapshot,
    offlineLessonsCount: Int,
    cacheSizeBytes: Long,
    isVoiceSupported: Boolean,
    hasNotificationPermission: Boolean,
    onBack: () -> Unit,
    onUpdatePrefs: ((UserPreferencesSnapshot) -> UserPreferencesSnapshot) -> Unit,
    onRequestNotificationPermission: () -> Unit,
    onClearChatHistory: () -> Unit,
    onClearCache: () -> Unit,
    onExportProgress: () -> Unit,
    onResetProgress: () -> Unit,
    onOpenModels: () -> Unit,
    onOpenVoiceModels: () -> Unit = {},
    onDeleteVoiceData: () -> Unit = {},
    onReopenOnboarding: () -> Unit = {},
    onOpenCertificates: () -> Unit = {},
    onOpenDeviceProfile: () -> Unit,
    modifier: Modifier = Modifier
) {
    BackHandler(enabled = true) { onBack() }

    val context = LocalContext.current
    var showResetConfirm by remember { mutableStateOf(false) }
    var showClearChatConfirm by remember { mutableStateOf(false) }
    var showAboutDialog by remember { mutableStateOf<String?>(null) }
    var statusMessage by remember { mutableStateOf<String?>(null) }

    var nameDraft by remember(prefs.userName) { mutableStateOf(prefs.userName) }
    var goalDraft by remember(prefs.learningGoal) { mutableStateOf(prefs.learningGoal) }

    Column(
        modifier = modifier
            .fillMaxSize()
            .background(PyBackground)
    ) {
        // Top Bar
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .background(PyBackgroundSecondary)
                .border(1.dp, PySurfaceBorderSubtle)
                .padding(horizontal = 8.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            IconButton(onClick = onBack, modifier = Modifier.size(48.dp)) {
                Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back", tint = PyTextPrimary)
            }
            Column(modifier = Modifier.weight(1f)) {
                Text(text = "SETTINGS", style = PyTypography.headlineMedium, color = PyTextPrimary)
                Text(text = "Profile, Learning, JARVIS & System", style = PyTypography.labelSmall, color = PyTextSecondary)
            }
        }

        if (!statusMessage.isNullOrBlank()) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(PyStatusSuccess.copy(alpha = 0.14f))
                    .padding(horizontal = 14.dp, vertical = 8.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Text(text = statusMessage!!, style = PyTypography.labelSmall, color = PyStatusSuccess)
                Text(
                    text = "DISMISS",
                    style = PyTypography.labelSmall,
                    color = PyTextSecondary,
                    modifier = Modifier.clickable { statusMessage = null }
                )
            }
        }

        Column(
            modifier = Modifier
                .weight(1f)
                .verticalScroll(rememberScrollState())
                .padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            // 1. PROFILE
            SettingsSection(title = "PROFILE") {
                OutlinedTextField(
                    value = nameDraft,
                    onValueChange = {
                        nameDraft = it
                        onUpdatePrefs { p -> p.copy(userName = it) }
                    },
                    label = { Text("Your Name") },
                    colors = pyOutlinedTextFieldColors(),
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                Spacer(modifier = Modifier.height(8.dp))
                OptionChipRow(
                    label = "Avatar",
                    options = listOf("TERMINAL", "PYTHON", "JARVIS", "ROCKET"),
                    selected = prefs.avatarId,
                    onSelect = { av -> onUpdatePrefs { it.copy(avatarId = av) } }
                )
                OptionChipRow(
                    label = "Learning Level",
                    options = listOf("Beginner", "Intermediate", "Advanced"),
                    selected = prefs.skillLevel,
                    onSelect = { lvl -> onUpdatePrefs { it.copy(skillLevel = lvl) } }
                )
                OutlinedTextField(
                    value = goalDraft,
                    onValueChange = {
                        goalDraft = it
                        onUpdatePrefs { p -> p.copy(learningGoal = it) }
                    },
                    label = { Text("Learning Goal") },
                    colors = pyOutlinedTextFieldColors(),
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
            }

            // 2. LEARNING PREFERENCES
            SettingsSection(title = "LEARNING PREFERENCES") {
                OptionChipRow(
                    label = "Daily Goal (Minutes)",
                    options = listOf("10", "15", "30", "45"),
                    selected = prefs.dailyGoalMinutes.toString(),
                    onSelect = { v -> onUpdatePrefs { it.copy(dailyGoalMinutes = v.toIntOrNull() ?: 15) } }
                )
                OptionChipRow(
                    label = "Daily Goal (XP)",
                    options = listOf("30", "50", "100", "150"),
                    selected = prefs.dailyGoalXp.toString(),
                    onSelect = { v -> onUpdatePrefs { it.copy(dailyGoalXp = v.toIntOrNull() ?: 50) } }
                )
                OptionChipRow(
                    label = "Explanation Depth",
                    options = listOf("Brief", "Balanced", "Deep"),
                    selected = prefs.explanationDepth,
                    onSelect = { v -> onUpdatePrefs { it.copy(explanationDepth = v) } }
                )
                OptionChipRow(
                    label = "Hint Difficulty",
                    options = listOf("Progressive", "Gentle", "Direct"),
                    selected = prefs.hintDifficulty,
                    onSelect = { v -> onUpdatePrefs { it.copy(hintDifficulty = v) } }
                )
                OptionChipRow(
                    label = "Practice Difficulty",
                    options = listOf("Adaptive", "Easy", "Medium", "Hard"),
                    selected = prefs.practiceDifficulty,
                    onSelect = { v -> onUpdatePrefs { it.copy(practiceDifficulty = v) } }
                )
                SettingsToggleRow(
                    title = "Auto-advance lessons",
                    subtitle = "Automatically suggest moving to the next lesson on completion",
                    checked = prefs.autoAdvanceLessons,
                    onCheckedChange = { c -> onUpdatePrefs { it.copy(autoAdvanceLessons = c) } }
                )
                SettingsToggleRow(
                    title = "Show code examples",
                    subtitle = "Display runnable Python examples inside lesson steps",
                    checked = prefs.showExamples,
                    onCheckedChange = { c -> onUpdatePrefs { it.copy(showExamples = c) } }
                )
            }

            // 3. AI MENTOR
            SettingsSection(title = "AI MENTOR (JARVIS)") {
                SettingsToggleRow(
                    title = "Voice input & speech",
                    subtitle = if (isVoiceSupported) "Enable microphone & spoken responses" else "Speech recognition unavailable on this device",
                    checked = prefs.voiceEnabled && isVoiceSupported,
                    enabled = isVoiceSupported,
                    onCheckedChange = { c -> onUpdatePrefs { it.copy(voiceEnabled = c) } }
                )
                SettingsToggleRow(
                    title = "Auto-play AI speech",
                    subtitle = "Automatically read JARVIS replies aloud",
                    checked = prefs.autoPlaySpeech,
                    enabled = prefs.voiceEnabled,
                    onCheckedChange = { c -> onUpdatePrefs { it.copy(autoPlaySpeech = c) } }
                )
                OptionChipRow(
                    label = "Speech Speed",
                    options = listOf("0.8x", "1.0x", "1.2x", "1.5x"),
                    selected = "${prefs.speechSpeed}x",
                    onSelect = { v ->
                        val spd = v.removeSuffix("x").toFloatOrNull() ?: 1.0f
                        onUpdatePrefs { it.copy(speechSpeed = spd) }
                    }
                )
                OptionChipRow(
                    label = "Speech Pitch",
                    options = listOf("0.9x", "1.0x", "1.1x"),
                    selected = "${prefs.speechPitch}x",
                    onSelect = { v ->
                        val p = v.removeSuffix("x").toFloatOrNull() ?: 1.0f
                        onUpdatePrefs { it.copy(speechPitch = p) }
                    }
                )
                OptionChipRow(
                    label = "Spoken Answer Length",
                    options = listOf("Brief", "Concise", "Detailed"),
                    selected = prefs.spokenAnswerLength,
                    onSelect = { v -> onUpdatePrefs { it.copy(spokenAnswerLength = v) } }
                )
                SettingsToggleRow(
                    title = "Auto-stop after silence",
                    subtitle = "Automatically finalize speech when you pause",
                    checked = prefs.autoStopAfterSilence,
                    enabled = prefs.voiceEnabled,
                    onCheckedChange = { c -> onUpdatePrefs { it.copy(autoStopAfterSilence = c) } }
                )
                SettingsToggleRow(
                    title = "Continuous conversation mode",
                    subtitle = "Automatically listen again after JARVIS finishes speaking",
                    checked = prefs.continuousVoiceMode,
                    enabled = prefs.voiceEnabled,
                    onCheckedChange = { c -> onUpdatePrefs { it.copy(continuousVoiceMode = c) } }
                )
                SettingsToggleRow(
                    title = "Push-to-talk",
                    subtitle = "Hold or tap to manually control microphone end-of-speech",
                    checked = prefs.pushToTalk,
                    enabled = prefs.voiceEnabled,
                    onCheckedChange = { c -> onUpdatePrefs { it.copy(pushToTalk = c) } }
                )
                SettingsToggleRow(
                    title = "Interrupt AI while speaking",
                    subtitle = "Stop JARVIS playback immediately when you tap the mic",
                    checked = prefs.interruptAiEnabled,
                    enabled = prefs.voiceEnabled,
                    onCheckedChange = { c -> onUpdatePrefs { it.copy(interruptAiEnabled = c) } }
                )
                SettingsToggleRow(
                    title = "System voice fallback",
                    subtitle = "Use Android system TTS if no local voice model is installed",
                    checked = prefs.useSystemVoiceFallback,
                    enabled = prefs.voiceEnabled,
                    onCheckedChange = { c -> onUpdatePrefs { it.copy(useSystemVoiceFallback = c) } }
                )
                OptionChipRow(
                    label = "Response Length",
                    options = listOf("Concise", "Balanced", "Detailed"),
                    selected = prefs.responseLength,
                    onSelect = { v -> onUpdatePrefs { it.copy(responseLength = v) } }
                )
                SettingsToggleRow(
                    title = "AI personalization",
                    subtitle = "Include your progress, level, and weak topics in AI context",
                    checked = prefs.aiPersonalization,
                    onCheckedChange = { c -> onUpdatePrefs { it.copy(aiPersonalization = c) } }
                )
                SettingsToggleRow(
                    title = "Proactive suggestions",
                    subtitle = "Show helpful tips after mistakes or lesson milestones",
                    checked = prefs.proactiveSuggestions,
                    onCheckedChange = { c -> onUpdatePrefs { it.copy(proactiveSuggestions = c) } }
                )
                Spacer(modifier = Modifier.height(6.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    PyButton(
                        text = "Voice Models (STT/TTS)",
                        onClick = onOpenVoiceModels,
                        isPrimary = true,
                        modifier = Modifier.weight(1f)
                    )
                    PyButton(
                        text = "Delete Voice Data",
                        onClick = {
                            onDeleteVoiceData()
                            statusMessage = "Downloaded voice models deleted."
                        },
                        isPrimary = false,
                        modifier = Modifier.weight(1f)
                    )
                }
                Spacer(modifier = Modifier.height(6.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    PyButton(
                        text = "Manage LLM Models",
                        onClick = onOpenModels,
                        isPrimary = false,
                        modifier = Modifier.weight(1f)
                    )
                    PyButton(
                        text = "Clear Chat",
                        onClick = { showClearChatConfirm = true },
                        isPrimary = false
                    )
                }
            }

            // 4. APPEARANCE
            SettingsSection(title = "APPEARANCE") {
                OptionChipRow(
                    label = "Theme",
                    options = listOf("DARK", "LIGHT", "SYSTEM"),
                    selected = prefs.themeMode,
                    onSelect = { v -> onUpdatePrefs { it.copy(themeMode = v) } }
                )
                OptionChipRow(
                    label = "Accent Color",
                    options = listOf("ORANGE", "AMBER", "BLUE", "GREEN"),
                    selected = prefs.accentColorKey,
                    onSelect = { v -> onUpdatePrefs { it.copy(accentColorKey = v) } }
                )
                OptionChipRow(
                    label = "App Text Size",
                    options = listOf("Small", "Normal", "Large"),
                    selected = when {
                        prefs.textScale < 0.95f -> "Small"
                        prefs.textScale > 1.05f -> "Large"
                        else -> "Normal"
                    },
                    onSelect = { v ->
                        val scale = when (v) {
                            "Small" -> 0.9f
                            "Large" -> 1.15f
                            else -> 1.0f
                        }
                        onUpdatePrefs { it.copy(textScale = scale) }
                    }
                )
                OptionChipRow(
                    label = "Editor Font Size",
                    options = listOf("12", "14", "16", "18"),
                    selected = prefs.editorFontSizeSp.toString(),
                    onSelect = { v -> onUpdatePrefs { it.copy(editorFontSizeSp = v.toIntOrNull() ?: 14) } }
                )
                SettingsToggleRow(
                    title = "Editor line numbers",
                    subtitle = "Show line numbers in the Python code editor",
                    checked = prefs.showLineNumbers,
                    onCheckedChange = { c -> onUpdatePrefs { it.copy(showLineNumbers = c) } }
                )
                SettingsToggleRow(
                    title = "Syntax highlighting",
                    subtitle = "Colorize Python keywords, strings, and comments",
                    checked = prefs.syntaxHighlighting,
                    onCheckedChange = { c -> onUpdatePrefs { it.copy(syntaxHighlighting = c) } }
                )
                SettingsToggleRow(
                    title = "Word wrapping",
                    subtitle = "Wrap long lines in the Python editor instead of scrolling horizontally",
                    checked = prefs.wordWrap,
                    onCheckedChange = { c -> onUpdatePrefs { it.copy(wordWrap = c) } }
                )
            }

            // 5. NOTIFICATIONS
            SettingsSection(title = "NOTIFICATIONS") {
                SettingsToggleRow(
                    title = "Daily learning reminder",
                    subtitle = if (hasNotificationPermission) "Notify daily at %02d:%02d".format(prefs.reminderHour, prefs.reminderMinute)
                    else "Tap to grant notification permission",
                    checked = prefs.reminderEnabled,
                    onCheckedChange = { enabled ->
                        if (enabled && !hasNotificationPermission) {
                            onRequestNotificationPermission()
                        }
                        onUpdatePrefs { it.copy(reminderEnabled = enabled) }
                    }
                )
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(8.dp))
                        .background(PyCardElevated)
                        .border(1.dp, PySurfaceBorderSubtle, RoundedCornerShape(8.dp))
                        .clickable {
                            TimePickerDialog(
                                context,
                                { _, h, m ->
                                    onUpdatePrefs { it.copy(reminderHour = h, reminderMinute = m) }
                                },
                                prefs.reminderHour,
                                prefs.reminderMinute,
                                false
                            ).show()
                        }
                        .padding(12.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text("Notification Time", style = PyTypography.bodyMedium, color = PyTextPrimary)
                    PyBadge(text = "%02d:%02d".format(prefs.reminderHour, prefs.reminderMinute), color = PySignalOrange)
                }
                SettingsToggleRow(
                    title = "Mission reminders",
                    subtitle = "Include daily mission status in reminders",
                    checked = prefs.missionRemindersEnabled,
                    onCheckedChange = { c -> onUpdatePrefs { it.copy(missionRemindersEnabled = c) } }
                )
                SettingsToggleRow(
                    title = "Streak reminders",
                    subtitle = "Remind before your learning streak resets",
                    checked = prefs.streakRemindersEnabled,
                    onCheckedChange = { c -> onUpdatePrefs { it.copy(streakRemindersEnabled = c) } }
                )
            }

            // 6. STORAGE & DATA
            SettingsSection(title = "STORAGE & DATA") {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text("Offline curriculum lessons", style = PyTypography.bodyMedium, color = PyTextSecondary)
                    Text("$offlineLessonsCount lessons", fontFamily = FontFamily.Monospace, fontSize = 12.sp, color = PyStatusSuccess)
                }
                Spacer(modifier = Modifier.height(6.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text("App cache size", style = PyTypography.bodyMedium, color = PyTextSecondary)
                    Text(Formatters.formatBytes(cacheSizeBytes), fontFamily = FontFamily.Monospace, fontSize = 12.sp, color = PyTextPrimary)
                }
                Spacer(modifier = Modifier.height(10.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    PyButton(
                        text = "Clear Cache",
                        onClick = {
                            onClearCache()
                            statusMessage = "Cache cleared."
                        },
                        isPrimary = false,
                        modifier = Modifier.weight(1f)
                    )
                    PyButton(
                        text = "Export Progress",
                        onClick = {
                            onExportProgress()
                            statusMessage = "Progress exported."
                        },
                        isPrimary = false,
                        modifier = Modifier.weight(1f)
                    )
                }
                Spacer(modifier = Modifier.height(8.dp))
                PyButton(
                    text = "Reset Learning Progress",
                    onClick = { showResetConfirm = true },
                    isPrimary = false,
                    modifier = Modifier.fillMaxWidth()
                )
            }

            // 7. ABOUT
            SettingsSection(title = "ABOUT") {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text("App Version", style = PyTypography.bodyMedium, color = PyTextSecondary)
                    Text("v${BuildConfig.VERSION_NAME}", fontFamily = FontFamily.Monospace, fontSize = 12.sp, color = PyTextPrimary)
                }
                Spacer(modifier = Modifier.height(8.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    PyButton(
                        text = "Device Hardware",
                        onClick = onOpenDeviceProfile,
                        isPrimary = false,
                        modifier = Modifier.weight(1f)
                    )
                    PyButton(
                        text = "Privacy",
                        onClick = {
                            showAboutDialog = "PyMentor AI runs 100% locally on your device. Your code, lessons, progress, and AI conversations stay private on-device with no cloud tracking."
                        },
                        isPrimary = false,
                        modifier = Modifier.weight(1f)
                    )
                }
                Spacer(modifier = Modifier.height(8.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    PyButton(
                        text = "Feedback / Bug",
                        onClick = {
                            showAboutDialog = "To report a bug or share feedback, open an issue on the PyMentor AI repository with your device tier and app version (v${BuildConfig.VERSION_NAME})."
                        },
                        isPrimary = false,
                        modifier = Modifier.weight(1f)
                    )
                    PyButton(
                        text = "About PyMentor",
                        onClick = {
                            showAboutDialog = "PyMentor AI is an offline-first Python learning companion combining a 37-lesson curriculum, interactive coding tasks, a local Python 3.12 runtime, and an on-device AI Mentor."
                        },
                        isPrimary = false,
                        modifier = Modifier.weight(1f)
                    )
                }
                Spacer(modifier = Modifier.height(8.dp))
                PyButton(
                    text = "My Certificates (CodeSec)",
                    onClick = onOpenCertificates,
                    isPrimary = false,
                    modifier = Modifier.fillMaxWidth()
                )
                Spacer(modifier = Modifier.height(8.dp))
                PyButton(
                    text = "Reopen Setup Guide",
                    onClick = onReopenOnboarding,
                    isPrimary = false,
                    modifier = Modifier.fillMaxWidth()
                )
            }

            Spacer(modifier = Modifier.height(16.dp + com.pymentor.ai.ui.components.LocalFloatingBottomNavHeight.current))
        }
    }

    if (showResetConfirm) {
        AlertDialog(
            onDismissRequest = { showResetConfirm = false },
            title = { Text("Reset Learning Progress?") },
            text = { Text("This will reset your completed lessons, task progress, daily missions, XP, and streak. Your saved Python project files will not be deleted.") },
            confirmButton = {
                TextButton(
                    onClick = {
                        showResetConfirm = false
                        onResetProgress()
                        statusMessage = "Learning progress reset."
                    }
                ) {
                    Text("Reset", color = PyStatusError)
                }
            },
            dismissButton = {
                TextButton(onClick = { showResetConfirm = false }) {
                    Text("Cancel")
                }
            }
        )
    }

    if (showClearChatConfirm) {
        AlertDialog(
            onDismissRequest = { showClearChatConfirm = false },
            title = { Text("Clear AI Conversation?") },
            text = { Text("This removes your saved JARVIS chat history on this device.") },
            confirmButton = {
                TextButton(
                    onClick = {
                        showClearChatConfirm = false
                        onClearChatHistory()
                        statusMessage = "AI conversation history cleared."
                    }
                ) {
                    Text("Clear", color = PySignalOrange)
                }
            },
            dismissButton = {
                TextButton(onClick = { showClearChatConfirm = false }) {
                    Text("Cancel")
                }
            }
        )
    }

    if (showAboutDialog != null) {
        AlertDialog(
            onDismissRequest = { showAboutDialog = null },
            title = { Text("PyMentor AI") },
            text = { Text(showAboutDialog!!) },
            confirmButton = {
                TextButton(onClick = { showAboutDialog = null }) {
                    Text("Close")
                }
            }
        )
    }
}

@Composable
private fun SettingsSection(
    title: String,
    content: @Composable ColumnScope.() -> Unit
) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(12.dp))
            .background(PyCardBackground)
            .border(1.dp, PySurfaceBorder, RoundedCornerShape(12.dp))
            .padding(14.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Text(
            text = title,
            style = PySectionHeaderStyle,
            color = PySignalOrange
        )
        content()
    }
}

@Composable
private fun SettingsToggleRow(
    title: String,
    subtitle: String,
    checked: Boolean,
    enabled: Boolean = true,
    onCheckedChange: (Boolean) -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 2.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Column(modifier = Modifier.weight(1f).padding(end = 12.dp)) {
            Text(text = title, style = PyTypography.bodyLarge, color = PyTextPrimary)
            Text(text = subtitle, style = PyTypography.bodyMedium, color = PyTextSecondary)
        }
        Switch(
            checked = checked,
            enabled = enabled,
            onCheckedChange = onCheckedChange,
            colors = SwitchDefaults.colors(
                checkedThumbColor = PyOnAccent,
                checkedTrackColor = PySignalOrange,
                uncheckedThumbColor = PyTextSecondary,
                uncheckedTrackColor = PyDisabledBackground,
                uncheckedBorderColor = PySurfaceBorder
            )
        )
    }
}

@Composable
private fun OptionChipRow(
    label: String,
    options: List<String>,
    selected: String,
    onSelect: (String) -> Unit
) {
    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
        Text(text = label, style = PyTypography.bodyMedium, color = PyTextSecondary)
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            options.forEach { option ->
                val isSelected = option.equals(selected, ignoreCase = true)
                Box(
                    modifier = Modifier
                        .clip(RoundedCornerShape(8.dp))
                        .background(if (isSelected) PySignalOrange else PyCardElevated)
                        .border(1.dp, if (isSelected) PySignalOrange else PySurfaceBorder, RoundedCornerShape(8.dp))
                        .clickable { onSelect(option) }
                        .padding(horizontal = 12.dp, vertical = 7.dp)
                ) {
                    Text(
                        text = option,
                        fontFamily = FontFamily.Monospace,
                        fontSize = 11.sp,
                        fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium,
                        color = if (isSelected) PyOnAccent else PyTextPrimary
                    )
                }
            }
        }
    }
}
