package com.pymentor.ai.ui.screens.learn

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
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
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.pymentor.ai.core.model.CurriculumLevel
import com.pymentor.ai.core.model.Lesson
import com.pymentor.ai.core.model.TaskChallenge
import com.pymentor.ai.feature.tasks.TaskProgressionManager
import com.pymentor.ai.ui.components.*
import com.pymentor.ai.ui.theme.*

private enum class LessonStep(val label: String) {
    CONCEPT("1. Concept"),
    EXAMPLE("2. Example"),
    UNDERSTAND("3. Check"),
    PRACTICE("4. Practice"),
    COMPLETE("5. Done")
}

@Composable
fun CurriculumScreen(
    levels: List<CurriculumLevel>,
    completedLessonIds: Set<String> = emptySet(),
    completedTaskIds: Set<String> = emptySet(),
    currentLessonId: String = "L01",
    currentLessonStep: Int = 0,
    requestedLessonId: String? = null,
    requestedStepIndex: Int = 0,
    onConsumeRequestedLesson: () -> Unit = {},
    totalXp: Int = 0,
    streakDays: Int = 1,
    recommendedLesson: Pair<Lesson, String>? = null,
    showExamples: Boolean = true,
    onSelectLevel: (Int) -> Unit = {},
    selectedLevelId: Int? = null,
    selectedLessonId: String? = null,
    onSelectLevelId: ((Int?) -> Unit)? = null,
    onSelectLessonId: ((String?) -> Unit)? = null,
    onOpenLesson: (Lesson) -> Unit = {},
    onStepChanged: (Lesson, Int) -> Unit = { _, _ -> },
    onQuizAnswered: (CurriculumLevel, Boolean) -> Unit = { _, _ -> },
    onCompleteLesson: (Lesson, Lesson?) -> Unit = { _, _ -> },
    onTryCodeInIde: (Lesson, CurriculumLevel) -> Unit = { _, _ -> },
    onTryTask: ((TaskChallenge) -> Unit)? = null,
    modifier: Modifier = Modifier
) {
    val allLessons = remember(levels) { levels.flatMap { it.lessons } }
    val allTasks = remember(levels) { levels.flatMap { it.tasks } }
    var localLevelId by remember { mutableStateOf<Int?>(null) }
    var localLessonId by remember { mutableStateOf<String?>(null) }
    var showCourseCompletion by remember { mutableStateOf(false) }
    var lockNotice by remember { mutableStateOf<String?>(null) }
    val effectiveLevelId = if (onSelectLevelId != null) selectedLevelId else localLevelId
    val effectiveLessonId = if (onSelectLessonId != null) selectedLessonId else localLessonId
    val setActiveLevel: (CurriculumLevel?) -> Unit = { lvl ->
        val id = lvl?.level
        if (onSelectLevelId != null) onSelectLevelId(id) else localLevelId = id
    }
    val setActiveLesson: (Lesson?) -> Unit = { lesson ->
        val id = lesson?.id
        if (onSelectLessonId != null) onSelectLessonId(id) else localLessonId = id
    }
    val activeLevel = levels.firstOrNull { it.level == effectiveLevelId }
    val activeLesson = allLessons.firstOrNull { it.id == effectiveLessonId }
    var activeInitialStep by remember { mutableIntStateOf(0) }

    val tryOpenLesson: (Lesson, Int) -> Unit = { target, stepIdx ->
        if (TaskProgressionManager.isLessonUnlocked(target.id, levels, completedLessonIds)) {
            lockNotice = null
            showCourseCompletion = false
            activeInitialStep = stepIdx.coerceIn(0, LessonStep.values().lastIndex)
            setActiveLesson(target)
            setActiveLevel(levels.firstOrNull { lvl -> lvl.lessons.any { it.id == target.id } })
            onOpenLesson(target)
        } else {
            val prereq = TaskProgressionManager.getPrerequisiteLesson(target.id, levels)
            lockNotice = if (prereq != null) {
                "Complete \"${prereq.title}\" first to unlock \"${target.title}\"."
            } else {
                "Complete the previous lesson first to unlock \"${target.title}\"."
            }
        }
    }

    LaunchedEffect(requestedLessonId, requestedStepIndex, completedLessonIds) {
        if (requestedLessonId != null) {
            val target = allLessons.firstOrNull { it.id == requestedLessonId }
            if (target != null) {
                tryOpenLesson(target, requestedStepIndex)
            }
            onConsumeRequestedLesson()
        }
    }

    if (showCourseCompletion) {
        CourseCompletionView(
            totalLessons = allLessons.size,
            completedLessons = completedLessonIds.size,
            totalXp = totalXp,
            onReviewModules = {
                showCourseCompletion = false
                setActiveLesson(null)
                setActiveLevel(null)
            },
            onOpenTasks = {
                showCourseCompletion = false
                val unlockedTask = allTasks.firstOrNull {
                    TaskProgressionManager.isTaskUnlocked(it.id, allTasks, completedTaskIds, levels, completedLessonIds)
                }
                if (unlockedTask != null) onTryTask?.invoke(unlockedTask)
            }
        )
        return
    }

    val selectedLesson = activeLesson
    val parentLevel = activeLevel ?: levels.firstOrNull { lvl ->
        selectedLesson != null && lvl.lessons.any { it.id == selectedLesson.id }
    }

    if (selectedLesson != null && parentLevel != null &&
        TaskProgressionManager.isLessonUnlocked(selectedLesson.id, levels, completedLessonIds)
    ) {
        val nextLesson = TaskProgressionManager.getNextLesson(selectedLesson.id, levels)
        val initialStep = if (selectedLesson.id == currentLessonId) {
            maxOf(activeInitialStep, currentLessonStep).coerceIn(0, LessonStep.values().lastIndex)
        } else {
            activeInitialStep
        }
        InteractiveLessonFlow(
            level = parentLevel,
            lesson = selectedLesson,
            initialStepIndex = initialStep,
            isCompleted = selectedLesson.id in completedLessonIds,
            nextLesson = nextLesson,
            showExamples = showExamples,
            onBack = { setActiveLesson(null) },
            onStepChanged = { stepIdx -> onStepChanged(selectedLesson, stepIdx) },
            onQuizAnswered = { isCorrect -> onQuizAnswered(parentLevel, isCorrect) },
            onTryCodeInIde = { onTryCodeInIde(selectedLesson, parentLevel) },
            onOpenModuleTask = {
                val task = com.pymentor.ai.core.model.LessonSyncHelper.resolveTaskForLesson(
                    lessonId = selectedLesson.id,
                    levels = levels,
                    allTasks = allTasks
                )
                if (task != null) {
                    onTryTask?.invoke(task)
                }
            },
            onCompleteLesson = { onCompleteLesson(selectedLesson, nextLesson) },
            onNextLesson = {
                if (nextLesson != null) {
                    activeInitialStep = 0
                    setActiveLesson(nextLesson)
                    setActiveLevel(levels.firstOrNull { lvl -> lvl.lessons.any { it.id == nextLesson.id } })
                    onOpenLesson(nextLesson)
                } else {
                    setActiveLesson(null)
                    setActiveLevel(null)
                    showCourseCompletion = true
                }
            }
        )
        return
    }

    val selectedLevel = activeLevel
    if (selectedLevel != null) {
        ModuleLessonsView(
            level = selectedLevel,
            allLevels = levels,
            allTasks = allTasks,
            completedLessonIds = completedLessonIds,
            completedTaskIds = completedTaskIds,
            lockNotice = lockNotice,
            onDismissLockNotice = { lockNotice = null },
            onBack = { setActiveLevel(null) },
            onSelectLesson = { lesson -> tryOpenLesson(lesson, 0) },
            onTryTask = { task ->
                if (TaskProgressionManager.isTaskUnlocked(task.id, allTasks, completedTaskIds, levels, completedLessonIds)) {
                    lockNotice = null
                    onTryTask?.invoke(task)
                } else {
                    val prereq = selectedLevel.lessons.firstOrNull()?.let { TaskProgressionManager.getPrerequisiteLesson(it.id, levels) }
                    lockNotice = if (prereq != null) {
                        "Complete \"${prereq.title}\" and previous tasks to unlock ${task.id}."
                    } else {
                        "Complete previous lessons and tasks to unlock ${task.id}."
                    }
                }
            }
        )
        return
    }

    val totalLessons = allLessons.size.coerceAtLeast(1)
    val completedCount = completedLessonIds.size.coerceAtMost(totalLessons)
    val hasStarted = completedCount > 0 || currentLessonId != "L01"
    val resumeLesson = allLessons.firstOrNull {
        it.id == currentLessonId && TaskProgressionManager.isLessonUnlocked(it.id, levels, completedLessonIds)
    } ?: allLessons.firstOrNull {
        it.id !in completedLessonIds && TaskProgressionManager.isLessonUnlocked(it.id, levels, completedLessonIds)
    } ?: allLessons.firstOrNull()

    LazyColumn(
        modifier = modifier
            .fillMaxSize()
            .background(PyBackground),
        contentPadding = PaddingValues(
            start = 14.dp,
            top = 14.dp,
            end = 14.dp,
            bottom = 14.dp + com.pymentor.ai.ui.components.LocalFloatingBottomNavHeight.current
        ),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        // Header
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "LEARN PYTHON",
                        style = PyTypography.headlineMedium,
                        color = PyTextPrimary
                    )
                    Text(
                        text = "Your journey from beginner to confident Python programmer.",
                        style = PyTypography.bodyMedium,
                        color = PyTextSecondary
                    )
                }
                Spacer(modifier = Modifier.width(8.dp))
                PyBadge(text = "OFFLINE", color = PyStatusSuccess)
            }
        }

        // Progress + Motivation Card
        item {
            val completedModulesCount = levels.count { lvl ->
                lvl.lessons.isNotEmpty() && lvl.lessons.all { it.id in completedLessonIds }
            }
            InstrumentCard(
                sectionNumber = "01",
                sectionTitle = "LEARNING PROGRESS",
                statusDotColor = PySignalOrange
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column {
                        Text(
                            text = "$completedCount / $totalLessons LESSONS",
                            fontFamily = FontFamily.Monospace,
                            fontSize = 12.sp,
                            fontWeight = FontWeight.Bold,
                            color = PyTextPrimary
                        )
                        Spacer(modifier = Modifier.height(2.dp))
                        Text(
                            text = "$completedModulesCount / ${levels.size} MODULES COMPLETED",
                            fontFamily = FontFamily.Monospace,
                            fontSize = 10.sp,
                            color = PyTextSecondary
                        )
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        PyBadge(text = "$totalXp XP", color = PySoftAmber)
                        PyBadge(text = "${streakDays}D STREAK", color = PyStatusInfo)
                    }
                }
                Spacer(modifier = Modifier.height(8.dp))
                LinearProgressIndicator(
                    progress = { completedCount.toFloat() / totalLessons.toFloat() },
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(6.dp)
                        .clip(RoundedCornerShape(3.dp)),
                    color = PySignalOrange,
                    trackColor = PySurfaceBorder
                )
                Spacer(modifier = Modifier.height(10.dp))
                if (resumeLesson != null) {
                    PyButton(
                        text = if (hasStarted) "Continue Learning" else "Start Learning",
                        onClick = { tryOpenLesson(resumeLesson, 0) },
                        icon = Icons.Default.PlayArrow,
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            }
        }

        // Smart Recommendation Card
        if (recommendedLesson != null) {
            val (recLesson, recReason) = recommendedLesson
            item {
                InstrumentCard(
                    sectionNumber = "02",
                    sectionTitle = "RECOMMENDED NEXT",
                    statusDotColor = PySoftAmber,
                    onClick = { tryOpenLesson(recLesson, 0) }
                ) {
                    Text(
                        text = recLesson.title,
                        style = PyTypography.titleMedium,
                        color = PyTextPrimary
                    )
                    Spacer(modifier = Modifier.height(4.dp))
                    Text(
                        text = recReason,
                        style = PyTypography.bodyMedium,
                        color = PyTextSecondary
                    )
                }
            }
        }

        // Roadmap Header
        item {
            Text(
                text = "LEARNING ROADMAP · ${levels.size} MODULES",
                style = PySectionHeaderStyle,
                color = PyTextSecondary,
                modifier = Modifier.padding(top = 4.dp)
            )
        }

        // Module Cards
        items(levels, key = { it.level }) { level ->
            val modLessons = level.lessons
            val modDone = modLessons.count { it.id in completedLessonIds }
            val isCompleted = modLessons.isNotEmpty() && modDone == modLessons.size
            val isModuleUnlocked = TaskProgressionManager.isModuleUnlocked(level, levels, completedLessonIds)
            val tierColor = when (level.difficultyTier) {
                "Intermediate" -> PyStatusInfo
                "Advanced" -> PySoftAmber
                else -> PyStatusSuccess
            }
            InstrumentCard(
                sectionNumber = level.level.toString().padStart(2, '0'),
                sectionTitle = "${level.difficultyTier.uppercase()} · $modDone/${modLessons.size} LESSONS",
                statusDotColor = when {
                    isCompleted -> PyStatusSuccess
                    !isModuleUnlocked -> PyTextMuted
                    else -> tierColor
                },
                onClick = {
                    onSelectLevel(level.level)
                    setActiveLevel(level)
                }
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = level.title,
                            style = PyTypography.titleMedium,
                            color = if (isModuleUnlocked) PyTextPrimary else PyTextSecondary
                        )
                        Spacer(modifier = Modifier.height(3.dp))
                        Text(
                            text = level.description,
                            style = PyTypography.bodyMedium,
                            color = PyTextSecondary,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                    Spacer(modifier = Modifier.width(8.dp))
                    if (isCompleted) {
                        PyBadge(text = "COMPLETED", color = PyStatusSuccess)
                        Spacer(modifier = Modifier.width(4.dp))
                    } else if (!isModuleUnlocked) {
                        PyBadge(text = "LOCKED", color = PyTextMuted)
                        Spacer(modifier = Modifier.width(4.dp))
                    }
                    Icon(
                        if (!isModuleUnlocked) Icons.Default.Lock else Icons.Default.ChevronRight,
                        contentDescription = null,
                        tint = PyTextMuted
                    )
                }
            }
        }
    }
}

@Composable
private fun ModuleLessonsView(
    level: CurriculumLevel,
    allLevels: List<CurriculumLevel>,
    allTasks: List<TaskChallenge>,
    completedLessonIds: Set<String>,
    completedTaskIds: Set<String>,
    lockNotice: String? = null,
    onDismissLockNotice: () -> Unit = {},
    onBack: () -> Unit,
    onSelectLesson: (Lesson) -> Unit,
    onTryTask: (TaskChallenge) -> Unit
) {
    BackHandler(enabled = true) { onBack() }
    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(PyBackground)
            .padding(14.dp)
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            IconButton(onClick = onBack) {
                Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back", tint = PyTextPrimary)
            }
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = "MODULE ${level.level.toString().padStart(2, '0')} · ${level.difficultyTier.uppercase()}",
                    style = PySectionHeaderStyle,
                    color = PySignalOrange
                )
                Text(
                    text = level.title,
                    style = PyTypography.headlineMedium,
                    color = PyTextPrimary
                )
            }
        }

        if (!lockNotice.isNullOrBlank()) {
            Spacer(modifier = Modifier.height(6.dp))
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(8.dp))
                    .background(PyCardElevated)
                    .border(1.dp, PySoftAmber.copy(alpha = 0.6f), RoundedCornerShape(8.dp))
                    .padding(horizontal = 10.dp, vertical = 8.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Icon(Icons.Default.Lock, contentDescription = null, tint = PySoftAmber, modifier = Modifier.size(16.dp))
                Text(
                    text = lockNotice,
                    style = PyTypography.bodySmall,
                    color = PyTextPrimary,
                    modifier = Modifier.weight(1f)
                )
                Icon(
                    Icons.Default.Close,
                    contentDescription = "Dismiss",
                    tint = PyTextMuted,
                    modifier = Modifier
                        .size(16.dp)
                        .clickable { onDismissLockNotice() }
                )
            }
        }

        Spacer(modifier = Modifier.height(10.dp))

        LazyColumn(
            contentPadding = PaddingValues(bottom = com.pymentor.ai.ui.components.LocalFloatingBottomNavHeight.current),
            verticalArrangement = Arrangement.spacedBy(8.dp),
            modifier = Modifier.weight(1f)
        ) {
            items(level.lessons, key = { it.id }) { lesson ->
                val done = lesson.id in completedLessonIds
                val unlocked = TaskProgressionManager.isLessonUnlocked(lesson.id, allLevels, completedLessonIds)
                val prereq = if (!unlocked) TaskProgressionManager.getPrerequisiteLesson(lesson.id, allLevels) else null
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(10.dp))
                        .background(if (unlocked) PyCardBackground else PyBackgroundSecondary)
                        .border(
                            1.dp,
                            when {
                                done -> PyStatusSuccess.copy(alpha = 0.5f)
                                !unlocked -> PySurfaceBorderSubtle
                                else -> PySurfaceBorder
                            },
                            RoundedCornerShape(10.dp)
                        )
                        .clickable { onSelectLesson(lesson) }
                        .padding(12.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = lesson.title,
                            style = PyTypography.titleMedium,
                            color = if (unlocked) PyTextPrimary else PyTextMuted
                        )
                        Spacer(modifier = Modifier.height(2.dp))
                        Text(
                            text = if (prereq != null) "Locked · Complete \"${prereq.title}\" to unlock" else lesson.content,
                            style = PyTypography.bodyMedium,
                            color = if (unlocked) PyTextSecondary else PyTextMuted,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                    Spacer(modifier = Modifier.width(8.dp))
                    Icon(
                        when {
                            done -> Icons.Default.CheckCircle
                            !unlocked -> Icons.Default.Lock
                            else -> Icons.Default.ChevronRight
                        },
                        contentDescription = if (!unlocked) "Locked" else null,
                        tint = when {
                            done -> PyStatusSuccess
                            !unlocked -> PyTextMuted
                            else -> PyTextMuted
                        }
                    )
                }
            }

            if (level.tasks.isNotEmpty()) {
                item {
                    Spacer(modifier = Modifier.height(8.dp))
                    Text(
                        text = "MODULE PRACTICE TASKS",
                        style = PySectionHeaderStyle,
                        color = PySoftAmber
                    )
                }
                items(level.tasks, key = { it.id }) { task ->
                    val done = task.id in completedTaskIds
                    val taskUnlocked = TaskProgressionManager.isTaskUnlocked(
                        task.id,
                        allTasks,
                        completedTaskIds,
                        allLevels,
                        completedLessonIds
                    )
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(10.dp))
                            .background(if (taskUnlocked) PyCardElevated else PyBackgroundSecondary)
                            .border(1.dp, if (taskUnlocked) PySurfaceBorder else PySurfaceBorderSubtle, RoundedCornerShape(10.dp))
                            .clickable { onTryTask(task) }
                            .padding(12.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "${task.id} · ${task.title}",
                                fontFamily = FontFamily.Monospace,
                                fontSize = 12.sp,
                                fontWeight = FontWeight.Bold,
                                color = when {
                                    done -> PyStatusSuccess
                                    !taskUnlocked -> PyTextMuted
                                    else -> PySignalOrange
                                }
                            )
                            Text(
                                text = if (taskUnlocked) task.instructions else "Locked · Complete prerequisite lessons & tasks first",
                                style = PyTypography.bodyMedium,
                                color = if (taskUnlocked) PyTextSecondary else PyTextMuted,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                        if (!taskUnlocked) {
                            Icon(Icons.Default.Lock, contentDescription = "Locked", tint = PyTextMuted, modifier = Modifier.size(16.dp))
                        } else {
                            PyBadge(text = "${task.xp} XP", color = PySoftAmber)
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun InteractiveLessonFlow(
    level: CurriculumLevel,
    lesson: Lesson,
    initialStepIndex: Int = 0,
    isCompleted: Boolean,
    nextLesson: Lesson?,
    showExamples: Boolean = true,
    onBack: () -> Unit,
    onStepChanged: (Int) -> Unit = {},
    onQuizAnswered: (Boolean) -> Unit = {},
    onTryCodeInIde: () -> Unit,
    onOpenModuleTask: () -> Unit,
    onCompleteLesson: () -> Unit,
    onNextLesson: () -> Unit
) {
    val steps = LessonStep.values()
    var step by remember(lesson.id) {
        mutableStateOf(steps.getOrElse(initialStepIndex.coerceIn(0, steps.lastIndex)) { LessonStep.CONCEPT })
    }
    var showMistakes by remember(lesson.id) { mutableStateOf(false) }
    var selectedQuizOption by remember(lesson.id) { mutableStateOf<Int?>(null) }
    var quizReported by remember(lesson.id) { mutableStateOf(false) }
    var practiceCompleted by remember(lesson.id) { mutableStateOf(isCompleted) }
    var validationMessage by remember(lesson.id, step) { mutableStateOf<String?>(null) }

    LaunchedEffect(step, lesson.id) {
        onStepChanged(step.ordinal)
    }

    BackHandler(enabled = true) { onBack() }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(PyBackground)
            .padding(
                start = 14.dp,
                top = 14.dp,
                end = 14.dp,
                bottom = 14.dp + com.pymentor.ai.ui.components.LocalFloatingBottomNavHeight.current
            )
    ) {
        // Header
        Row(verticalAlignment = Alignment.CenterVertically) {
            IconButton(onClick = onBack, modifier = Modifier.size(36.dp)) {
                Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back", tint = PyTextPrimary)
            }
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = "${level.title.uppercase()} · ${lesson.id}",
                    fontFamily = FontFamily.Monospace,
                    fontSize = 10.sp,
                    color = PySignalOrange
                )
                Text(
                    text = lesson.title,
                    style = PyTypography.titleMedium,
                    color = PyTextPrimary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
            if (isCompleted) {
                PyBadge(text = "DONE", color = PyStatusSuccess)
            }
        }

        Spacer(modifier = Modifier.height(8.dp))

        // Step Progress Bar
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            LessonStep.values().forEach { s ->
                val active = s == step
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .clip(RoundedCornerShape(6.dp))
                        .background(if (active) PySignalOrange else PyCardBackground)
                        .border(1.dp, if (active) PySignalOrange else PySurfaceBorder, RoundedCornerShape(6.dp))
                        .clickable { step = s }
                        .padding(vertical = 6.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = s.label,
                        fontFamily = FontFamily.Monospace,
                        fontSize = 9.sp,
                        fontWeight = if (active) FontWeight.Bold else FontWeight.Medium,
                        color = if (active) PyOnAccent else PyTextSecondary,
                        maxLines = 1
                    )
                }
            }
        }

        Spacer(modifier = Modifier.height(12.dp))

        // Step Body
        Column(
            modifier = Modifier
                .weight(1f)
                .verticalScroll(rememberScrollState()),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            when (step) {
                LessonStep.CONCEPT -> {
                    InstrumentCard(sectionTitle = "CONCEPT", statusDotColor = PySignalOrange) {
                        Text(text = lesson.content, style = PyTypography.bodyLarge, color = PyTextPrimary)
                        if (lesson.whyItMatters.isNotBlank()) {
                            Spacer(modifier = Modifier.height(10.dp))
                            Text(text = "WHY IT MATTERS", style = PySectionHeaderStyle, color = PySoftAmber)
                            Spacer(modifier = Modifier.height(4.dp))
                            Text(text = lesson.whyItMatters, style = PyTypography.bodyMedium, color = PyTextSecondary)
                        }
                        if (lesson.syntax.isNotBlank()) {
                            Spacer(modifier = Modifier.height(10.dp))
                            Text(text = "SYNTAX", style = PySectionHeaderStyle, color = PyTextMuted)
                            Spacer(modifier = Modifier.height(4.dp))
                            PyCodeBlock(code = lesson.syntax)
                        }
                    }

                    if (lesson.commonMistakes.isNotBlank()) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(10.dp))
                                .background(PyCardBackground)
                                .border(1.dp, PySurfaceBorder, RoundedCornerShape(10.dp))
                                .clickable { showMistakes = !showMistakes }
                                .padding(12.dp)
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text("COMMON MISTAKES", style = PySectionHeaderStyle, color = PyStatusError)
                                Icon(
                                    if (showMistakes) Icons.Default.ExpandLess else Icons.Default.ExpandMore,
                                    contentDescription = null,
                                    tint = PyTextSecondary
                                )
                            }
                            AnimatedVisibility(visible = showMistakes) {
                                Text(
                                    text = lesson.commonMistakes,
                                    style = PyTypography.bodyMedium,
                                    color = PyTextPrimary,
                                    modifier = Modifier.padding(top = 6.dp)
                                )
                            }
                        }
                    }
                }

                LessonStep.EXAMPLE -> {
                    InstrumentCard(sectionTitle = "RUNNABLE EXAMPLE", statusDotColor = PySoftAmber) {
                        if (showExamples && lesson.codeExample.isNotBlank()) {
                            PyCodeBlock(code = lesson.codeExample)
                        } else if (!showExamples) {
                            Text(
                                text = "Code examples are hidden in Learning Preferences. Enable 'Show Examples' in Settings or try it in the IDE.",
                                style = PyTypography.bodyMedium,
                                color = PyTextSecondary
                            )
                        }
                        if (lesson.expectedOutput.isNotBlank()) {
                            Spacer(modifier = Modifier.height(10.dp))
                            Text(text = "EXPECTED OUTPUT", style = PySectionHeaderStyle, color = PyStatusSuccess)
                            Spacer(modifier = Modifier.height(4.dp))
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(8.dp))
                                    .background(PyTerminalSurface)
                                    .border(1.dp, PySurfaceBorderSubtle, RoundedCornerShape(8.dp))
                                    .padding(10.dp)
                            ) {
                                Text(
                                    text = lesson.expectedOutput,
                                    fontFamily = FontFamily.Monospace,
                                    fontSize = 12.sp,
                                    color = PyStatusSuccess
                                )
                            }
                        }
                        Spacer(modifier = Modifier.height(10.dp))
                        PyButton(
                            text = "Try This Code in IDE",
                            onClick = onTryCodeInIde,
                            icon = Icons.Default.Code,
                            isPrimary = false,
                            modifier = Modifier.fillMaxWidth()
                        )
                    }
                }

                LessonStep.UNDERSTAND -> {
                    InstrumentCard(sectionTitle = "LINE-BY-LINE EXPLANATION", statusDotColor = PyStatusInfo) {
                        Text(
                            text = lesson.explanation.ifBlank { lesson.content },
                            style = PyTypography.bodyLarge,
                            color = PyTextPrimary
                        )
                    }

                    if (lesson.quizQuestion.isNotBlank() && lesson.quizOptions.isNotEmpty()) {
                        InstrumentCard(sectionTitle = "KNOWLEDGE CHECK", statusDotColor = PySignalOrange) {
                            Text(text = lesson.quizQuestion, style = PyTypography.titleMedium, color = PyTextPrimary)
                            Spacer(modifier = Modifier.height(8.dp))
                            lesson.quizOptions.forEachIndexed { idx, opt ->
                                val picked = selectedQuizOption == idx
                                val isCorrect = idx == lesson.quizAnswerIndex
                                val borderColor = when {
                                    !picked -> PySurfaceBorder
                                    isCorrect -> PyStatusSuccess
                                    else -> PyStatusError
                                }
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(vertical = 3.dp)
                                        .clip(RoundedCornerShape(8.dp))
                                        .background(PyCardElevated)
                                        .border(1.dp, borderColor, RoundedCornerShape(8.dp))
                                        .clickable {
                                            selectedQuizOption = idx
                                            if (!quizReported || isCorrect) {
                                                quizReported = true
                                                onQuizAnswered(isCorrect)
                                            }
                                        }
                                        .padding(10.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Text(
                                        text = opt,
                                        style = PyTypography.bodyMedium,
                                        color = PyTextPrimary,
                                        modifier = Modifier.weight(1f)
                                    )
                                    if (picked) {
                                        Icon(
                                            if (isCorrect) Icons.Default.CheckCircle else Icons.Default.Cancel,
                                            contentDescription = null,
                                            tint = if (isCorrect) PyStatusSuccess else PyStatusError,
                                            modifier = Modifier.size(18.dp)
                                        )
                                    }
                                }
                            }
                        }
                    }
                }

                LessonStep.PRACTICE -> {
                    InstrumentCard(sectionTitle = "HANDS-ON PRACTICE", statusDotColor = PySignalOrange) {
                        Text(
                            text = lesson.practicePrompt.ifBlank { "Open the IDE or module task to practice this concept." },
                            style = PyTypography.bodyLarge,
                            color = PyTextPrimary
                        )
                        Spacer(modifier = Modifier.height(12.dp))
                        PyButton(
                            text = "Try This Code in IDE",
                            onClick = {
                                practiceCompleted = true
                                validationMessage = null
                                onTryCodeInIde()
                            },
                            icon = Icons.Default.Code,
                            isPrimary = false,
                            modifier = Modifier.fillMaxWidth()
                        )
                        if (level.tasks.isNotEmpty()) {
                            Spacer(modifier = Modifier.height(8.dp))
                            PyButton(
                                text = "Open Coding Task",
                                onClick = {
                                    practiceCompleted = true
                                    validationMessage = null
                                    onOpenModuleTask()
                                },
                                icon = Icons.Default.Check,
                                isPrimary = false,
                                modifier = Modifier.fillMaxWidth()
                            )
                        }
                        Spacer(modifier = Modifier.height(10.dp))
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(8.dp))
                                .background(if (practiceCompleted) PyStatusSuccess.copy(alpha = 0.14f) else PyCardElevated)
                                .border(
                                    1.dp,
                                    if (practiceCompleted) PyStatusSuccess else PySurfaceBorder,
                                    RoundedCornerShape(8.dp)
                                )
                                .clickable {
                                    practiceCompleted = !practiceCompleted
                                    validationMessage = null
                                }
                                .padding(horizontal = 12.dp, vertical = 10.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Icon(
                                if (practiceCompleted) Icons.Default.CheckCircle else Icons.Default.RadioButtonUnchecked,
                                contentDescription = null,
                                tint = if (practiceCompleted) PyStatusSuccess else PyTextMuted,
                                modifier = Modifier.size(18.dp)
                            )
                            Text(
                                text = if (practiceCompleted) "Practice completed" else "Mark practice as done",
                                style = PyTypography.bodyMedium,
                                color = if (practiceCompleted) PyStatusSuccess else PyTextPrimary
                            )
                        }
                    }
                }

                LessonStep.COMPLETE -> {
                    InstrumentCard(sectionTitle = "LESSON COMPLETE", statusDotColor = PyStatusSuccess) {
                        Text(
                            text = "You learned ${lesson.title}!",
                            style = PyTypography.titleMedium,
                            color = PyStatusSuccess
                        )
                        Spacer(modifier = Modifier.height(6.dp))
                        Text(
                            text = "Concept: ${lesson.content}",
                            style = PyTypography.bodyMedium,
                            color = PyTextSecondary
                        )
                        if (nextLesson != null) {
                            Spacer(modifier = Modifier.height(10.dp))
                            Text(
                                text = "NEXT UP: ${nextLesson.title}",
                                fontFamily = FontFamily.Monospace,
                                fontSize = 11.sp,
                                color = PySoftAmber
                            )
                        } else {
                            Spacer(modifier = Modifier.height(10.dp))
                            Text(
                                text = "FINAL LESSON COMPLETED — TAP FINISH COURSE",
                                fontFamily = FontFamily.Monospace,
                                fontSize = 11.sp,
                                color = PyStatusSuccess
                            )
                        }
                    }
                }
            }
            Spacer(modifier = Modifier.height(8.dp))
        }

        if (!validationMessage.isNullOrBlank()) {
            Spacer(modifier = Modifier.height(4.dp))
            Text(
                text = validationMessage!!,
                style = PyTypography.labelSmall,
                color = PySoftAmber
            )
        }

        Spacer(modifier = Modifier.height(10.dp))

        // Step Navigation Footer
        val hasQuiz = lesson.quizQuestion.isNotBlank() && lesson.quizOptions.isNotEmpty()
        val quizSatisfied = isCompleted || !hasQuiz || selectedQuizOption == lesson.quizAnswerIndex
        val practiceSatisfied = isCompleted || practiceCompleted

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            val idx = steps.indexOf(step)
            if (idx > 0) {
                PyButton(
                    text = "Previous",
                    onClick = {
                        validationMessage = null
                        step = steps[idx - 1]
                    },
                    isPrimary = false
                )
            } else {
                Spacer(modifier = Modifier.width(1.dp))
            }

            when (step) {
                LessonStep.PRACTICE -> {
                    PyButton(
                        text = "Complete Lesson",
                        onClick = {
                            if (practiceSatisfied) {
                                validationMessage = null
                                onCompleteLesson()
                                step = LessonStep.COMPLETE
                            } else {
                                validationMessage = "Practice in the IDE/Task or mark practice as done before completing."
                            }
                        },
                        icon = Icons.Default.Check
                    )
                }
                LessonStep.COMPLETE -> {
                    PyButton(
                        text = if (nextLesson != null) "Next Lesson" else "Finish Course",
                        onClick = {
                            validationMessage = null
                            onNextLesson()
                        },
                        icon = Icons.Default.PlayArrow
                    )
                }
                LessonStep.UNDERSTAND -> {
                    PyButton(
                        text = "Next",
                        onClick = {
                            if (quizSatisfied) {
                                validationMessage = null
                                step = steps[idx + 1]
                            } else {
                                validationMessage = "Select the correct knowledge check answer to continue."
                            }
                        },
                        icon = Icons.Default.PlayArrow
                    )
                }
                else -> {
                    PyButton(
                        text = "Next",
                        onClick = {
                            validationMessage = null
                            step = steps[idx + 1]
                        },
                        icon = Icons.Default.PlayArrow
                    )
                }
            }
        }
    }
}

@Composable
private fun CourseCompletionView(
    totalLessons: Int,
    completedLessons: Int,
    totalXp: Int,
    onReviewModules: () -> Unit,
    onOpenTasks: () -> Unit
) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(PyBackground)
            .padding(
                start = 18.dp,
                top = 24.dp,
                end = 18.dp,
                bottom = 18.dp + com.pymentor.ai.ui.components.LocalFloatingBottomNavHeight.current
            ),
        verticalArrangement = Arrangement.Center,
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Icon(
            imageVector = Icons.Default.WorkspacePremium,
            contentDescription = "Course Completed",
            tint = PySignalOrange,
            modifier = Modifier.size(64.dp)
        )
        Spacer(modifier = Modifier.height(14.dp))
        Text(
            text = "COURSE COMPLETED!",
            style = PyTypography.headlineMedium,
            color = PyStatusSuccess
        )
        Spacer(modifier = Modifier.height(8.dp))
        Text(
            text = "You completed $completedLessons of $totalLessons Python lessons and earned $totalXp XP.",
            style = PyTypography.bodyLarge,
            color = PyTextPrimary
        )
        Spacer(modifier = Modifier.height(20.dp))
        PyButton(
            text = "Review Modules",
            onClick = onReviewModules,
            icon = Icons.Default.School,
            modifier = Modifier.fillMaxWidth()
        )
        Spacer(modifier = Modifier.height(10.dp))
        PyButton(
            text = "Practice Coding Tasks",
            onClick = onOpenTasks,
            icon = Icons.Default.Code,
            isPrimary = false,
            modifier = Modifier.fillMaxWidth()
        )
    }
}
