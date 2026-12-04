package com.pymentor.ai.feature.tasks

import com.pymentor.ai.core.model.CurriculumLevel
import com.pymentor.ai.core.model.Lesson
import com.pymentor.ai.core.model.OfflineCurriculum
import com.pymentor.ai.core.model.TaskChallenge
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock

data class LearningProgressState(
    val accountId: String = "default",
    val currentCourseId: String = "python_mastery",
    val currentLessonId: String = "L01",
    val currentLessonStep: Int = 0,
    val currentTaskId: String = "TASK 001",
    val completedLessonIds: Set<String> = emptySet(),
    val completedSectionsByLesson: Map<String, Set<Int>> = emptyMap(),
    val completedTaskIds: Set<String> = emptySet(),
    val unlockedLessonIds: Set<String> = setOf("L01"),
    val unlockedTaskIds: Set<String> = setOf("TASK 001"),
    val isCourseCompleted: Boolean = false,
    val persistenceError: String? = null
)

sealed class LessonOpenResult {
    data class Opened(val lesson: Lesson, val stepIndex: Int) : LessonOpenResult()
    data class Locked(val lesson: Lesson, val prerequisite: Lesson?) : LessonOpenResult()
    data object NotFound : LessonOpenResult()
}

sealed class LessonCompletionResult {
    data class Completed(val lesson: Lesson, val nextLesson: Lesson?) : LessonCompletionResult()
    data class ValidationFailed(val reason: String) : LessonCompletionResult()
    data object NotFound : LessonCompletionResult()
}

sealed class TaskSelectResult {
    data class Selected(val task: TaskChallenge) : TaskSelectResult()
    data class Locked(val task: TaskChallenge, val reason: String) : TaskSelectResult()
    data object NotFound : TaskSelectResult()
}

interface LearningProgressPersistence {
    suspend fun saveCurrentLesson(lessonId: String, stepIndex: Int)
    suspend fun saveLessonCompleted(lessonId: String, nextLessonId: String?)
    suspend fun saveActiveTask(taskId: String)
}

object NoOpLearningProgressPersistence : LearningProgressPersistence {
    override suspend fun saveCurrentLesson(lessonId: String, stepIndex: Int) {}
    override suspend fun saveLessonCompleted(lessonId: String, nextLessonId: String?) {}
    override suspend fun saveActiveTask(taskId: String) {}
}

/**
 * Single authoritative source of truth for course, module, lesson, section, and task progress.
 * All mutations are serialized via [mutex] to prevent race conditions from rapid taps or async saves.
 */
class LearningProgressCoordinator(
    private var levels: List<CurriculumLevel> = OfflineCurriculum.levels,
    private var allTasks: List<TaskChallenge> = OfflineCurriculum.allTasks,
    private val persistence: LearningProgressPersistence = NoOpLearningProgressPersistence
) {
    private val mutex = Mutex()

    private val _state = MutableStateFlow(
        computeDerivedState(
            LearningProgressState(
                currentLessonId = levels.flatMap { it.lessons }.firstOrNull()?.id ?: "L01",
                currentTaskId = allTasks.firstOrNull()?.id ?: "TASK 001"
            )
        )
    )
    val state: StateFlow<LearningProgressState> = _state.asStateFlow()

    suspend fun restore(
        completedLessonIds: Set<String>,
        currentLessonId: String,
        currentLessonStep: Int,
        completedTaskIds: Set<String>,
        activeTaskId: String?,
        accountId: String = "default"
    ) = mutex.withLock {
        val allLessons = levels.flatMap { it.lessons }
        val validCompletedLessons = completedLessonIds.filter { id -> allLessons.any { it.id == id } }.toSet()
        val validCompletedTasks = completedTaskIds.filter { id -> allTasks.any { it.id == id } }.toSet()

        val candidateLesson = allLessons.firstOrNull { it.id == currentLessonId }
            ?.takeIf { TaskProgressionManager.isLessonUnlocked(it.id, levels, validCompletedLessons) }
            ?: allLessons.firstOrNull { it.id !in validCompletedLessons && TaskProgressionManager.isLessonUnlocked(it.id, levels, validCompletedLessons) }
            ?: allLessons.firstOrNull()

        val resolvedLessonId = candidateLesson?.id ?: "L01"
        val resolvedStep = if (resolvedLessonId == currentLessonId) {
            currentLessonStep.coerceIn(0, 4)
        } else {
            0
        }

        val candidateTask = activeTaskId?.let { id -> allTasks.firstOrNull { it.id == id } }
            ?.takeIf {
                TaskProgressionManager.isTaskUnlocked(
                    it.id,
                    allTasks,
                    validCompletedTasks,
                    levels,
                    validCompletedLessons
                )
            }
            ?: allTasks.firstOrNull()

        val restoredSections = if (resolvedStep > 0) {
            mapOf(resolvedLessonId to (0 until resolvedStep).toSet())
        } else {
            emptyMap()
        }

        _state.value = computeDerivedState(
            LearningProgressState(
                accountId = accountId,
                currentLessonId = resolvedLessonId,
                currentLessonStep = resolvedStep,
                currentTaskId = candidateTask?.id ?: "TASK 001",
                completedLessonIds = validCompletedLessons,
                completedSectionsByLesson = restoredSections,
                completedTaskIds = validCompletedTasks
            )
        )
    }

    suspend fun updateCurriculum(
        newLevels: List<CurriculumLevel>,
        newTasks: List<TaskChallenge>
    ) = mutex.withLock {
        levels = newLevels
        allTasks = newTasks
        val cur = _state.value
        val allLessons = newLevels.flatMap { it.lessons }
        val resolvedLesson = allLessons.firstOrNull { it.id == cur.currentLessonId }
            ?.takeIf { TaskProgressionManager.isLessonUnlocked(it.id, newLevels, cur.completedLessonIds) }
            ?: allLessons.firstOrNull { it.id !in cur.completedLessonIds && TaskProgressionManager.isLessonUnlocked(it.id, newLevels, cur.completedLessonIds) }
            ?: allLessons.firstOrNull()
        val resolvedTask = newTasks.firstOrNull { it.id == cur.currentTaskId }
            ?.takeIf { TaskProgressionManager.isTaskUnlocked(it.id, newTasks, cur.completedTaskIds, newLevels, cur.completedLessonIds) }
            ?: newTasks.firstOrNull()

        _state.value = computeDerivedState(
            cur.copy(
                currentLessonId = resolvedLesson?.id ?: cur.currentLessonId,
                currentLessonStep = if (resolvedLesson?.id == cur.currentLessonId) cur.currentLessonStep else 0,
                currentTaskId = resolvedTask?.id ?: cur.currentTaskId
            )
        )
    }

    suspend fun openLesson(
        lessonId: String,
        requestedStep: Int? = null
    ): LessonOpenResult = mutex.withLock {
        val allLessons = levels.flatMap { it.lessons }
        val target = allLessons.firstOrNull { it.id == lessonId } ?: return@withLock LessonOpenResult.NotFound
        val cur = _state.value

        if (!TaskProgressionManager.isLessonUnlocked(lessonId, levels, cur.completedLessonIds)) {
            val prereq = TaskProgressionManager.getPrerequisiteLesson(lessonId, levels)
            return@withLock LessonOpenResult.Locked(target, prereq)
        }

        // Switching to a different lesson ALWAYS starts at step 0 unless a valid step was explicitly requested.
        val resolvedStep = when {
            requestedStep != null -> requestedStep.coerceIn(0, 4)
            cur.currentLessonId == lessonId -> cur.currentLessonStep.coerceIn(0, 4)
            else -> 0
        }

        val updated = cur.copy(
            currentLessonId = lessonId,
            currentLessonStep = resolvedStep,
            persistenceError = null
        )
        val persistErr = runPersistence { persistence.saveCurrentLesson(lessonId, resolvedStep) }
        _state.value = computeDerivedState(updated.copy(persistenceError = persistErr))
        LessonOpenResult.Opened(target, resolvedStep)
    }

    suspend fun setLessonStep(
        lessonId: String,
        stepIndex: Int
    ): Boolean = mutex.withLock {
        val cur = _state.value
        val clamped = stepIndex.coerceIn(0, 4)
        val completedForLesson = cur.completedSectionsByLesson[lessonId] ?: emptySet()
        val highestReached = maxOf(
            if (cur.currentLessonId == lessonId) cur.currentLessonStep else 0,
            completedForLesson.maxOrNull() ?: 0
        )
        val maxAllowed = if (lessonId in cur.completedLessonIds) {
            4
        } else {
            (highestReached + 1).coerceAtMost(4)
        }

        if (clamped > maxAllowed) {
            return@withLock false
        }

        val updatedSections = if (clamped > 0) {
            cur.completedSectionsByLesson + (lessonId to (completedForLesson + (0 until clamped).toSet()))
        } else {
            cur.completedSectionsByLesson
        }

        val updated = cur.copy(
            currentLessonId = lessonId,
            currentLessonStep = clamped,
            completedSectionsByLesson = updatedSections,
            persistenceError = null
        )
        val persistErr = runPersistence { persistence.saveCurrentLesson(lessonId, clamped) }
        _state.value = computeDerivedState(updated.copy(persistenceError = persistErr))
        true
    }

    suspend fun completeLesson(
        lessonId: String,
        quizPassed: Boolean,
        practiceCompleted: Boolean
    ): LessonCompletionResult = mutex.withLock {
        val allLessons = levels.flatMap { it.lessons }
        val lesson = allLessons.firstOrNull { it.id == lessonId } ?: return@withLock LessonCompletionResult.NotFound
        val cur = _state.value

        if (lessonId !in cur.completedLessonIds) {
            if (lesson.quizQuestion.isNotBlank() && lesson.quizOptions.isNotEmpty() && !quizPassed) {
                return@withLock LessonCompletionResult.ValidationFailed("Complete the knowledge check before finishing this lesson.")
            }
            if (!practiceCompleted) {
                return@withLock LessonCompletionResult.ValidationFailed("Complete the practice step before finishing this lesson.")
            }
        }

        val nextLesson = TaskProgressionManager.getNextLesson(lessonId, levels)
        val updatedCompleted = cur.completedLessonIds + lessonId
        val updatedSections = cur.completedSectionsByLesson + (lessonId to setOf(0, 1, 2, 3, 4))

        val persistErr = runPersistence {
            persistence.saveLessonCompleted(lessonId, nextLesson?.id)
        }
        if (persistErr != null) {
            // Do not fake completion if persistence failed
            _state.value = cur.copy(persistenceError = persistErr)
            return@withLock LessonCompletionResult.ValidationFailed("Could not save progress: $persistErr")
        }

        _state.value = computeDerivedState(
            cur.copy(
                completedLessonIds = updatedCompleted,
                completedSectionsByLesson = updatedSections,
                persistenceError = null
            )
        )
        LessonCompletionResult.Completed(lesson = lesson, nextLesson = nextLesson)
    }

    suspend fun goToNextLesson(fromLessonId: String): LessonOpenResult = mutex.withLock {
        val nextLesson = TaskProgressionManager.getNextLesson(fromLessonId, levels)
            ?: return@withLock LessonOpenResult.NotFound
        val cur = _state.value
        if (!TaskProgressionManager.isLessonUnlocked(nextLesson.id, levels, cur.completedLessonIds)) {
            val prereq = TaskProgressionManager.getPrerequisiteLesson(nextLesson.id, levels)
            return@withLock LessonOpenResult.Locked(nextLesson, prereq)
        }
        val persistErr = runPersistence { persistence.saveCurrentLesson(nextLesson.id, 0) }
        _state.value = computeDerivedState(
            cur.copy(
                currentLessonId = nextLesson.id,
                currentLessonStep = 0,
                persistenceError = persistErr
            )
        )
        LessonOpenResult.Opened(nextLesson, 0)
    }

    suspend fun selectTask(taskId: String): TaskSelectResult = mutex.withLock {
        val task = allTasks.firstOrNull { it.id == taskId } ?: return@withLock TaskSelectResult.NotFound
        val cur = _state.value
        if (!TaskProgressionManager.isTaskUnlocked(taskId, allTasks, cur.completedTaskIds, levels, cur.completedLessonIds)) {
            val item = TaskProgressionManager.buildProgressionList(allTasks, cur.completedTaskIds, levels, cur.completedLessonIds)
                .firstOrNull { it.task.id == taskId }
            return@withLock TaskSelectResult.Locked(
                task,
                item?.lockReason ?: "Complete prerequisite lessons and tasks first."
            )
        }
        val persistErr = runPersistence { persistence.saveActiveTask(taskId) }
        _state.value = computeDerivedState(
            cur.copy(currentTaskId = taskId, persistenceError = persistErr)
        )
        TaskSelectResult.Selected(task)
    }

    suspend fun recordTaskCompletion(taskId: String, passed: Boolean) = mutex.withLock {
        if (!passed) return@withLock
        val cur = _state.value
        if (taskId in cur.completedTaskIds) return@withLock
        _state.value = computeDerivedState(
            cur.copy(completedTaskIds = cur.completedTaskIds + taskId)
        )
    }

    suspend fun resetProgress(accountId: String = _state.value.accountId) = mutex.withLock {
        val firstLessonId = levels.flatMap { it.lessons }.firstOrNull()?.id ?: "L01"
        val firstTaskId = allTasks.firstOrNull()?.id ?: "TASK 001"
        _state.value = computeDerivedState(
            LearningProgressState(
                accountId = accountId,
                currentLessonId = firstLessonId,
                currentLessonStep = 0,
                currentTaskId = firstTaskId
            )
        )
    }

    private suspend fun runPersistence(block: suspend () -> Unit): String? {
        return try {
            block()
            null
        } catch (e: Exception) {
            e.localizedMessage ?: "Persistence error"
        }
    }

    private fun computeDerivedState(raw: LearningProgressState): LearningProgressState {
        val allLessons = levels.flatMap { it.lessons }
        val unlockedLessons = allLessons
            .filter { TaskProgressionManager.isLessonUnlocked(it.id, levels, raw.completedLessonIds) }
            .map { it.id }
            .toSet()
        val unlockedTasks = allTasks
            .filter {
                TaskProgressionManager.isTaskUnlocked(
                    it.id,
                    allTasks,
                    raw.completedTaskIds,
                    levels,
                    raw.completedLessonIds
                )
            }
            .map { it.id }
            .toSet()
        val courseDone = allLessons.isNotEmpty() && allLessons.all { it.id in raw.completedLessonIds }
        return raw.copy(
            unlockedLessonIds = unlockedLessons,
            unlockedTaskIds = unlockedTasks,
            isCourseCompleted = courseDone
        )
    }
}
