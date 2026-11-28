package com.pymentor.ai.ui.screens.home

import androidx.compose.animation.animateContentSize
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowForward
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.pymentor.ai.core.database.DailyMissionEntity
import com.pymentor.ai.core.database.MissionTypes
import com.pymentor.ai.core.model.CertificationLevel
import com.pymentor.ai.core.model.LevelCertificationProgress
import com.pymentor.ai.feature.tasks.LearningRecommendation
import com.pymentor.ai.feature.tasks.RecommendationTarget
import com.pymentor.ai.runtime.EngineState
import com.pymentor.ai.ui.components.PyBadge
import com.pymentor.ai.ui.components.PyButton
import com.pymentor.ai.ui.components.PyMentorLogoMark
import com.pymentor.ai.ui.navigation.Screen
import com.pymentor.ai.ui.theme.*
import java.util.Calendar

data class HomeDashboardState(
    val userName: String = "",
    val skillLevel: String = "Beginner",
    val courseTitle: String = "Python Mastery",
    val currentModuleTitle: String = "Introduction to Python",
    val currentLessonId: String = "L01",
    val currentLessonTitle: String = "Hello, Python!",
    val currentLessonStep: Int = 0,
    val totalLessonSteps: Int = 5,
    val hasStartedLearning: Boolean = false,
    val lessonsCompleted: Int = 0,
    val totalLessons: Int = 37,
    val dailyXp: Int = 0,
    val dailyGoalXp: Int = 50,
    val minutesLearnedToday: Int = 0,
    val dailyGoalMinutes: Int = 15,
    val streakDays: Int = 1,
    val missionsCompletedToday: Int = 0,
    val dailyMissions: List<DailyMissionEntity> = emptyList(),
    val recommendation: LearningRecommendation? = null,
    val aiMentorAdvice: String = "Ready to continue your Python session.",
    val activeModelName: String? = null,
    val engineState: EngineState = EngineState.Unloaded,
    val isVoiceSupported: Boolean = false,
    val voiceEnabled: Boolean = true,
    val showUnlockVoiceCard: Boolean = false,
    val certificationProgress: List<LevelCertificationProgress> = emptyList(),
    val proactiveMessage: String? = null
)

@Composable
fun HomeDashboardScreen(
    state: HomeDashboardState,
    onContinueLearning: (lessonId: String, stepIndex: Int) -> Unit,
    onNavigate: (String) -> Unit,
    onOpenRecommendation: (LearningRecommendation) -> Unit,
    onOpenMission: (DailyMissionEntity) -> Unit,
    onOpenAiVoice: () -> Unit,
    onDismissProactive: () -> Unit = {},
    onOpenVoiceModels: () -> Unit = {},
    onDismissUnlockVoice: () -> Unit = {},
    onOpenCertificates: () -> Unit = {},
    modifier: Modifier = Modifier
) {
    val greeting = remember {
        val hour = Calendar.getInstance().get(Calendar.HOUR_OF_DAY)
        when (hour) {
            in 5..11 -> "Good morning"
            in 12..16 -> "Good afternoon"
            else -> "Good evening"
        }
    }

    Column(
        modifier = modifier
            .fillMaxSize()
            .background(PyBackground)
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 16.dp, vertical = 14.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        // A. Greeting Header + Settings Shortcut
        GreetingHeader(
            greeting = greeting,
            userName = state.userName,
            skillLevel = state.skillLevel,
            isModelReady = state.engineState == EngineState.Ready,
            onOpenSettings = { onNavigate(Screen.Settings.route) }
        )

        // Optional Proactive JARVIS Tip (restrained, dismissible)
        if (!state.proactiveMessage.isNullOrBlank()) {
            ProactiveBanner(
                message = state.proactiveMessage,
                onAskAi = { onNavigate(Screen.AI.route) },
                onDismiss = onDismissProactive
            )
        }

        // B. Continue Learning Card (Most Prominent)
        ContinueLearningCard(
            state = state,
            onContinue = { onContinueLearning(state.currentLessonId, state.currentLessonStep) }
        )

        // C. Daily Learning Progress
        DailyProgressStrip(state = state)

        // D. Daily Missions (3 personalized tasks)
        DailyMissionsSection(
            missions = state.dailyMissions,
            onOpenMission = onOpenMission
        )

        // E. Compact AI Mentor Card
        AiMentorCompactCard(
            state = state,
            onOpenChat = { onNavigate(Screen.AI.route) },
            onStartVoice = onOpenAiVoice
        )

        if (state.showUnlockVoiceCard) {
            UnlockVoiceBanner(
                onDownloadModels = onOpenVoiceModels,
                onDismiss = onDismissUnlockVoice
            )
        }

        // F. Recommended Next Activity (Exactly 1 clear recommendation)
        state.recommendation?.let { rec ->
            RecommendedActivityCard(
                recommendation = rec,
                onAction = { onOpenRecommendation(rec) }
            )
        }

        // G. Python Certification Progression
        if (state.certificationProgress.isNotEmpty()) {
            CertificationProgressionCard(
                levels = state.certificationProgress,
                onOpenCertificates = onOpenCertificates
            )
        }

        Spacer(modifier = Modifier.height(8.dp + com.pymentor.ai.ui.components.LocalFloatingBottomNavHeight.current))
    }
}

@Composable
private fun GreetingHeader(
    greeting: String,
    userName: String,
    skillLevel: String,
    isModelReady: Boolean,
    onOpenSettings: () -> Unit
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier.weight(1f)
        ) {
            PyMentorLogoMark(size = 38.dp)
            Spacer(modifier = Modifier.width(12.dp))
            Column {
                val title = if (userName.isNotBlank()) "$greeting, ${userName.trim()}" else greeting
                Text(
                    text = title,
                    style = PyTypography.headlineMedium.copy(fontFamily = FontFamily.SansSerif),
                    color = PyTextPrimary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Spacer(modifier = Modifier.height(2.dp))
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Text(
                        text = skillLevel.uppercase(),
                        fontFamily = FontFamily.Monospace,
                        fontSize = 10.sp,
                        letterSpacing = 0.8.sp,
                        color = PyAccentText
                    )
                    Text("·", color = PyTextMuted, fontSize = 11.sp)
                    Text(
                        text = if (isModelReady) "JARVIS READY" else "OFFLINE MODE",
                        fontFamily = FontFamily.Monospace,
                        fontSize = 10.sp,
                        letterSpacing = 0.8.sp,
                        color = if (isModelReady) PyStatusSuccess else PyTextSecondary
                    )
                }
            }
        }

        IconButton(
            onClick = onOpenSettings,
            modifier = Modifier
                .size(48.dp)
                .clip(CircleShape)
                .background(PyCardBackground)
                .border(1.dp, PySurfaceBorder, CircleShape)
        ) {
            Icon(
                imageVector = Icons.Default.Settings,
                contentDescription = "Settings",
                tint = PyTextPrimary,
                modifier = Modifier.size(22.dp)
            )
        }
    }
}

@Composable
private fun ProactiveBanner(
    message: String,
    onAskAi: () -> Unit,
    onDismiss: () -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(12.dp))
            .background(PyCardElevated)
            .border(1.dp, PySignalOrange.copy(alpha = 0.45f), RoundedCornerShape(12.dp))
            .clickable(onClick = onAskAi)
            .padding(horizontal = 12.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Icon(
            imageVector = Icons.Default.AutoAwesome,
            contentDescription = null,
            tint = PySignalOrange,
            modifier = Modifier.size(18.dp)
        )
        Spacer(modifier = Modifier.width(10.dp))
        Text(
            text = message,
            style = PyTypography.bodyMedium,
            color = PyTextPrimary,
            modifier = Modifier.weight(1f),
            maxLines = 2,
            overflow = TextOverflow.Ellipsis
        )
        IconButton(onClick = onDismiss, modifier = Modifier.size(32.dp)) {
            Icon(
                imageVector = Icons.Default.Close,
                contentDescription = "Dismiss",
                tint = PyTextMuted,
                modifier = Modifier.size(16.dp)
            )
        }
    }
}

@Composable
private fun ContinueLearningCard(
    state: HomeDashboardState,
    onContinue: () -> Unit
) {
    val totalLessons = state.totalLessons.coerceAtLeast(1)
    val courseProgress = (state.lessonsCompleted.toFloat() / totalLessons.toFloat()).coerceIn(0f, 1f)
    val stepIndex = state.currentLessonStep.coerceIn(0, state.totalLessonSteps - 1)
    val lessonProgress = if (state.hasStartedLearning) {
        ((stepIndex + 1).toFloat() / state.totalLessonSteps.toFloat()).coerceIn(0f, 1f)
    } else 0f
    val stepNames = listOf("Concept", "Example", "Check", "Practice", "Done")
    val stepLabel = stepNames.getOrElse(stepIndex) { "Concept" }

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(14.dp))
            .background(PyCardBackground)
            .border(1.5.dp, PySignalOrange.copy(alpha = 0.65f), RoundedCornerShape(14.dp))
            .padding(16.dp)
            .animateContentSize()
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = state.courseTitle.uppercase(),
                style = PySectionHeaderStyle,
                color = PyAccentText
            )
            PyBadge(
                text = "${state.lessonsCompleted}/${state.totalLessons} LESSONS",
                color = PyAccentText,
                backgroundColor = PyAccentContainer
            )
        }

        Spacer(modifier = Modifier.height(8.dp))

        Text(
            text = state.currentModuleTitle,
            style = PyTypography.labelMedium,
            color = PyTextSecondary,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
        Spacer(modifier = Modifier.height(2.dp))
        Text(
            text = state.currentLessonTitle,
            style = PyTypography.headlineMedium.copy(fontFamily = FontFamily.SansSerif),
            color = PyTextPrimary,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis
        )

        Spacer(modifier = Modifier.height(12.dp))

        // Lesson step progress
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Text(
                text = if (state.hasStartedLearning) "Lesson Step: $stepLabel (${stepIndex + 1}/${state.totalLessonSteps})" else "Start your Python journey.",
                style = PyTypography.labelSmall,
                color = PyTextSecondary
            )
            Text(
                text = "Course ${(courseProgress * 100).toInt()}%",
                style = PyTypography.labelSmall,
                color = PyTextSecondary
            )
        }
        Spacer(modifier = Modifier.height(6.dp))
        LinearProgressIndicator(
            progress = { if (state.hasStartedLearning) lessonProgress else courseProgress },
            modifier = Modifier
                .fillMaxWidth()
                .height(6.dp)
                .clip(RoundedCornerShape(3.dp)),
            color = PySignalOrange,
            trackColor = PySurfaceBorder
        )

        Spacer(modifier = Modifier.height(14.dp))

        PyButton(
            text = if (state.hasStartedLearning) "Continue Learning" else "START YOUR FIRST LESSON",
            onClick = onContinue,
            icon = Icons.Default.PlayArrow,
            modifier = Modifier.fillMaxWidth()
        )
    }
}

@Composable
private fun DailyProgressStrip(state: HomeDashboardState) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(12.dp))
            .background(PyCardBackground)
            .border(1.dp, PySurfaceBorder, RoundedCornerShape(12.dp))
            .padding(14.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = "TODAY'S PROGRESS",
                style = PySectionHeaderStyle,
                color = PyTextSecondary
            )
            Text(
                text = "GOAL: ${state.dailyGoalXp} XP · ${state.dailyGoalMinutes} MIN",
                style = PyTypography.labelSmall,
                color = PyTextMuted
            )
        }

        Spacer(modifier = Modifier.height(10.dp))

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            DailyStatTile(
                label = "DAILY XP",
                value = "${state.dailyXp}/${state.dailyGoalXp}",
                accent = PyAccentText,
                modifier = Modifier.weight(1f)
            )
            DailyStatTile(
                label = "STREAK",
                value = "${state.streakDays}D",
                accent = PyAccentText,
                modifier = Modifier.weight(1f)
            )
            DailyStatTile(
                label = "MINUTES",
                value = "${state.minutesLearnedToday}m",
                accent = PyStatusInfo,
                modifier = Modifier.weight(1f)
            )
            DailyStatTile(
                label = "MISSIONS",
                value = "${state.missionsCompletedToday}/${state.dailyMissions.size.coerceAtLeast(3)}",
                accent = PyStatusSuccess,
                modifier = Modifier.weight(1f)
            )
        }
    }
}

@Composable
private fun DailyStatTile(
    label: String,
    value: String,
    accent: androidx.compose.ui.graphics.Color,
    modifier: Modifier = Modifier
) {
    Column(
        modifier = modifier
            .clip(RoundedCornerShape(8.dp))
            .background(PyCardElevated)
            .border(1.dp, PySurfaceBorderSubtle, RoundedCornerShape(8.dp))
            .padding(horizontal = 8.dp, vertical = 10.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Text(
            text = value,
            fontFamily = FontFamily.Monospace,
            fontWeight = FontWeight.Bold,
            fontSize = 14.sp,
            color = accent,
            maxLines = 1
        )
        Spacer(modifier = Modifier.height(2.dp))
        Text(
            text = label,
            fontFamily = FontFamily.Monospace,
            fontSize = 9.sp,
            color = PyTextSecondary,
            maxLines = 1
        )
    }
}

@Composable
private fun DailyMissionsSection(
    missions: List<DailyMissionEntity>,
    onOpenMission: (DailyMissionEntity) -> Unit
) {
    if (missions.isEmpty()) return

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(12.dp))
            .background(PyCardBackground)
            .border(1.dp, PySurfaceBorder, RoundedCornerShape(12.dp))
            .padding(14.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = "DAILY MISSIONS",
                style = PySectionHeaderStyle,
                color = PyTextSecondary
            )
            val doneCount = missions.count { it.isCompleted }
            Text(
                text = "$doneCount/${missions.size} COMPLETE",
                style = PyTypography.labelSmall,
                color = if (doneCount == missions.size) PyStatusSuccess else PyAccentText
            )
        }

        missions.forEach { mission ->
            val progressFrac = (mission.progress.toFloat() / mission.target.coerceAtLeast(1).toFloat()).coerceIn(0f, 1f)
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(10.dp))
                    .background(PyCardElevated)
                    .border(
                        1.dp,
                        if (mission.isCompleted) PyStatusSuccess.copy(alpha = 0.5f) else PySurfaceBorderSubtle,
                        RoundedCornerShape(10.dp)
                    )
                    .clickable(enabled = !mission.isCompleted) { onOpenMission(mission) }
                    .padding(12.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Icon(
                    imageVector = if (mission.isCompleted) Icons.Default.CheckCircle else missionIcon(mission.type),
                    contentDescription = null,
                    tint = if (mission.isCompleted) PyStatusSuccess else PySignalOrange,
                    modifier = Modifier.size(20.dp)
                )
                Spacer(modifier = Modifier.width(10.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = mission.title,
                            style = PyTypography.titleMedium,
                            color = if (mission.isCompleted) PyTextSecondary else PyTextPrimary,
                            modifier = Modifier.weight(1f),
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        PyBadge(
                            text = if (mission.isCompleted) "DONE" else "+${mission.xpReward} XP",
                            color = if (mission.isCompleted) PyStatusSuccess else PyAccentText,
                            backgroundColor = if (mission.isCompleted) PyStatusSuccess.copy(alpha = 0.16f) else PyAccentContainer
                        )
                    }
                    Spacer(modifier = Modifier.height(2.dp))
                    Text(
                        text = mission.description,
                        style = PyTypography.bodyMedium,
                        color = PyTextSecondary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Spacer(modifier = Modifier.height(6.dp))
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        LinearProgressIndicator(
                            progress = { progressFrac },
                            modifier = Modifier
                                .weight(1f)
                                .height(4.dp)
                                .clip(RoundedCornerShape(2.dp)),
                            color = if (mission.isCompleted) PyStatusSuccess else PySignalOrange,
                            trackColor = PySurfaceBorder
                        )
                        Text(
                            text = "${mission.progress}/${mission.target}",
                            style = PyTypography.labelSmall,
                            color = PyTextSecondary
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun AiMentorCompactCard(
    state: HomeDashboardState,
    onOpenChat: () -> Unit,
    onStartVoice: () -> Unit
) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(12.dp))
            .background(PyCardBackground)
            .border(1.dp, PySurfaceBorder, RoundedCornerShape(12.dp))
            .padding(14.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(
                    imageVector = Icons.Default.Psychology,
                    contentDescription = null,
                    tint = PySignalOrange,
                    modifier = Modifier.size(18.dp)
                )
                Spacer(modifier = Modifier.width(8.dp))
                Text(
                    text = "JARVIS AI MENTOR",
                    style = PySectionHeaderStyle,
                    color = PyTextPrimary
                )
            }
            Text(
                text = (state.activeModelName ?: "CONTEXT READY").uppercase(),
                style = PyTypography.labelSmall,
                color = if (state.engineState == EngineState.Ready) PyStatusSuccess else PyTextSecondary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }

        Spacer(modifier = Modifier.height(8.dp))

        Text(
            text = state.aiMentorAdvice,
            style = PyTypography.bodyMedium,
            color = PyTextSecondary,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis
        )

        Spacer(modifier = Modifier.height(12.dp))

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            PyButton(
                text = "Ask JARVIS",
                onClick = onOpenChat,
                icon = Icons.AutoMirrored.Filled.ArrowForward,
                isPrimary = false,
                modifier = Modifier.weight(1f)
            )
            if (state.isVoiceSupported && state.voiceEnabled) {
                PyButton(
                    text = "Voice",
                    onClick = onStartVoice,
                    icon = Icons.Default.Mic,
                    isPrimary = true
                )
            }
        }
    }
}

@Composable
private fun RecommendedActivityCard(
    recommendation: LearningRecommendation,
    onAction: () -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(12.dp))
            .background(PyCardBackground)
            .border(1.dp, PySurfaceBorder, RoundedCornerShape(12.dp))
            .clickable(onClick = onAction)
            .padding(14.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = "RECOMMENDED NEXT",
                style = PySectionHeaderStyle,
                color = PyAccentText
            )
            Spacer(modifier = Modifier.height(4.dp))
            Text(
                text = recommendation.title,
                style = PyTypography.titleMedium,
                color = PyTextPrimary
            )
            Spacer(modifier = Modifier.height(2.dp))
            Text(
                text = recommendation.reason,
                style = PyTypography.bodyMedium,
                color = PyTextSecondary,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis
            )
        }
        Spacer(modifier = Modifier.width(10.dp))
        PyButton(
            text = recommendation.actionLabel,
            onClick = onAction,
            isPrimary = false
        )
    }
}

@Composable
private fun CertificationProgressionCard(
    levels: List<LevelCertificationProgress>,
    onOpenCertificates: () -> Unit
) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(12.dp))
            .background(PyCardBackground)
            .border(1.dp, PySurfaceBorder, RoundedCornerShape(12.dp))
            .clickable(onClick = onOpenCertificates)
            .padding(14.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                Icon(Icons.Default.WorkspacePremium, contentDescription = null, tint = PyAccentText, modifier = Modifier.size(18.dp))
                Text("PYTHON CERTIFICATION", style = PySectionHeaderStyle, color = PyAccentText)
            }
            Text(
                text = "${levels.count { it.isEarned }}/3 EARNED",
                fontFamily = FontFamily.Monospace,
                fontSize = 11.sp,
                fontWeight = FontWeight.Bold,
                color = PyTextSecondary
            )
        }

        Text(
            text = "Beginner → Intermediate → Advanced",
            style = PyTypography.bodyMedium,
            color = PyTextSecondary
        )

        levels.forEach { prog ->
            val statusText = when {
                prog.isEarned -> "EARNED (${prog.assessmentScore ?: 80}%)"
                !prog.prerequisiteMet -> "LOCKED"
                else -> "${(prog.progressFraction * 100).toInt()}%"
            }
            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text(
                        text = prog.level.tierName,
                        style = PyTypography.labelMedium,
                        color = PyTextPrimary
                    )
                    Text(
                        text = statusText,
                        fontFamily = FontFamily.Monospace,
                        fontSize = 11.sp,
                        color = if (prog.isEarned) PyStatusSuccess else PyTextSecondary
                    )
                }
                LinearProgressIndicator(
                    progress = { prog.progressFraction },
                    modifier = Modifier.fillMaxWidth().height(5.dp).clip(RoundedCornerShape(3.dp)),
                    color = if (prog.isEarned) PyStatusSuccess else PySignalOrange,
                    trackColor = PySurfaceBorder
                )
            }
        }

        PyButton(
            text = "View Certificates",
            onClick = onOpenCertificates,
            isPrimary = false,
            modifier = Modifier.fillMaxWidth()
        )
    }
}

@Composable
private fun UnlockVoiceBanner(
    onDownloadModels: () -> Unit,
    onDismiss: () -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(12.dp))
            .background(PyCardBackground)
            .border(1.dp, PySurfaceBorder, RoundedCornerShape(12.dp))
            .padding(12.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        Icon(Icons.Default.RecordVoiceOver, contentDescription = null, tint = PyAccentText, modifier = Modifier.size(20.dp))
        Column(modifier = Modifier.weight(1f)) {
            Text("Unlock AI Voice", style = PyTypography.titleMedium, color = PyTextPrimary)
            Text("Download offline speech models to talk with JARVIS.", style = PyTypography.bodyMedium, color = PyTextSecondary)
        }
        PyButton(text = "Download models", onClick = onDownloadModels, isPrimary = false)
        IconButton(onClick = onDismiss, modifier = Modifier.size(28.dp)) {
            Icon(Icons.Default.Close, contentDescription = "Dismiss", tint = PyTextMuted, modifier = Modifier.size(15.dp))
        }
    }
}

private fun missionIcon(type: String) = when (type) {
    MissionTypes.COMPLETE_LESSON -> Icons.Default.School
    MissionTypes.COMPLETE_TASKS -> Icons.Default.CheckCircleOutline
    MissionTypes.RUN_IDE -> Icons.Default.Code
    MissionTypes.ASK_AI -> Icons.Default.Psychology
    MissionTypes.REVIEW_WEAK_TOPIC -> Icons.Default.Refresh
    MissionTypes.COMPLETE_QUIZ -> Icons.Default.Quiz
    else -> Icons.Default.Star
}
