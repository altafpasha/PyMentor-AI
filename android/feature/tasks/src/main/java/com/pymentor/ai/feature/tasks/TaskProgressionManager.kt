package com.pymentor.ai.feature.tasks

import com.pymentor.ai.core.model.CurriculumLevel
import com.pymentor.ai.core.model.Lesson
import com.pymentor.ai.core.model.TaskChallenge

enum class TaskUnlockStatus {
    COMPLETED,
    UNLOCKED,
    LOCKED
}

data class TaskProgressionItem(
    val task: TaskChallenge,
    val status: TaskUnlockStatus,
    val lockReason: String? = null
)

object TaskProgressionManager {

    fun isLessonUnlocked(
        lessonId: String,
        levels: List<CurriculumLevel>,
        completedLessonIds: Set<String>
    ): Boolean {
        val allLessons = levels.flatMap { it.lessons }
        val index = allLessons.indexOfFirst { it.id == lessonId }
        if (index == -1) return false
        if (index == 0) return true
        if (lessonId in completedLessonIds) return true
        return allLessons[index - 1].id in completedLessonIds
    }

    fun getPrerequisiteLesson(
        lessonId: String,
        levels: List<CurriculumLevel>
    ): Lesson? {
        val allLessons = levels.flatMap { it.lessons }
        val index = allLessons.indexOfFirst { it.id == lessonId }
        if (index <= 0) return null
        return allLessons[index - 1]
    }

    fun getNextLesson(
        currentLessonId: String,
        levels: List<CurriculumLevel>
    ): Lesson? {
        val allLessons = levels.flatMap { it.lessons }
        val index = allLessons.indexOfFirst { it.id == currentLessonId }
        if (index == -1) return null
        return allLessons.getOrNull(index + 1)
    }

    fun isModuleUnlocked(
        level: CurriculumLevel,
        levels: List<CurriculumLevel>,
        completedLessonIds: Set<String>
    ): Boolean {
        val firstLesson = level.lessons.firstOrNull() ?: return true
        if (level.lessons.any { it.id in completedLessonIds }) return true
        return isLessonUnlocked(firstLesson.id, levels, completedLessonIds)
    }

    fun buildProgressionList(
        allTasks: List<TaskChallenge>,
        completedTaskIds: Set<String>,
        levels: List<CurriculumLevel> = emptyList(),
        completedLessonIds: Set<String> = emptySet()
    ): List<TaskProgressionItem> {
        return allTasks.mapIndexed { index, task ->
            val linkedLessonId = task.lessonId
            if (linkedLessonId != null && levels.isNotEmpty()) {
                val lessonUnlocked = isLessonUnlocked(linkedLessonId, levels, completedLessonIds)
                val status = when {
                    task.id in completedTaskIds -> TaskUnlockStatus.COMPLETED
                    lessonUnlocked -> TaskUnlockStatus.UNLOCKED
                    else -> TaskUnlockStatus.LOCKED
                }
                val lockReason = if (status == TaskUnlockStatus.LOCKED) {
                    val prereq = getPrerequisiteLesson(linkedLessonId, levels)
                    if (prereq != null) "Complete \"${prereq.title}\" in Learn to unlock" else "Complete previous lesson to unlock"
                } else null
                TaskProgressionItem(task = task, status = status, lockReason = lockReason)
            } else {
                val owningLevel = levels.firstOrNull { lvl -> lvl.tasks.any { it.id == task.id } }
                val moduleUnlocked = owningLevel == null || isModuleUnlocked(owningLevel, levels, completedLessonIds)
                val prevTaskDone = index == 0 || allTasks[index - 1].id in completedTaskIds

                val status = when {
                    task.id in completedTaskIds -> TaskUnlockStatus.COMPLETED
                    moduleUnlocked && prevTaskDone -> TaskUnlockStatus.UNLOCKED
                    else -> TaskUnlockStatus.LOCKED
                }
                val lockReason = when {
                    status != TaskUnlockStatus.LOCKED -> null
                    !moduleUnlocked && owningLevel != null -> {
                        val prereq = owningLevel.lessons.firstOrNull()?.let { getPrerequisiteLesson(it.id, levels) }
                        if (prereq != null) "Complete \"${prereq.title}\" in Learn to unlock" else "Complete previous module lessons to unlock"
                    }
                    index > 0 -> "Complete ${allTasks[index - 1].id} to unlock"
                    else -> null
                }
                TaskProgressionItem(task = task, status = status, lockReason = lockReason)
            }
        }
    }

    fun isTaskUnlocked(
        taskId: String,
        allTasks: List<TaskChallenge>,
        completedTaskIds: Set<String>
    ): Boolean {
        val index = allTasks.indexOfFirst { it.id == taskId }
        if (index == -1) return false
        if (index == 0) return true
        return taskId in completedTaskIds || allTasks[index - 1].id in completedTaskIds
    }

    fun isTaskUnlocked(
        taskId: String,
        allTasks: List<TaskChallenge>,
        completedTaskIds: Set<String>,
        levels: List<CurriculumLevel>,
        completedLessonIds: Set<String>
    ): Boolean {
        val index = allTasks.indexOfFirst { it.id == taskId }
        if (index == -1) return false
        if (taskId in completedTaskIds) return true
        val task = allTasks[index]
        if (task.lessonId != null && levels.isNotEmpty()) {
            return isLessonUnlocked(task.lessonId!!, levels, completedLessonIds)
        }
        val owningLevel = levels.firstOrNull { lvl -> lvl.tasks.any { it.id == taskId } }
        val moduleUnlocked = owningLevel == null || isModuleUnlocked(owningLevel, levels, completedLessonIds)
        if (!moduleUnlocked) return false
        if (index == 0) return true
        return allTasks[index - 1].id in completedTaskIds
    }

    fun getNextTask(
        currentTaskId: String,
        allTasks: List<TaskChallenge>
    ): TaskChallenge? {
        val index = allTasks.indexOfFirst { it.id == currentTaskId }
        if (index == -1) return null
        return allTasks.getOrNull(index + 1)
    }

    fun getRecommendedLesson(
        levels: List<CurriculumLevel>,
        completedLessonIds: Set<String>,
        failedTopics: Map<String, Int> = emptyMap()
    ): Pair<Lesson, String>? {
        val allLessons = levels.flatMap { it.lessons }
        if (allLessons.isEmpty()) return null

        // If user struggled on a topic (>= 2 failed attempts), recommend reviewing that topic's first lesson
        val weakTopic = failedTopics.entries
            .filter { it.value >= 2 }
            .maxByOrNull { it.value }
            ?.key
        if (weakTopic != null) {
            val weakLevel = levels.firstOrNull { it.topic == weakTopic }
            val reviewLesson = weakLevel?.lessons?.firstOrNull()
            if (reviewLesson != null && isLessonUnlocked(reviewLesson.id, levels, completedLessonIds)) {
                return reviewLesson to "Practice ${weakLevel.title.lowercase()} again — you had ${failedTopics[weakTopic]} failed attempts."
            }
        }

        val nextUncompleted = allLessons.firstOrNull { it.id !in completedLessonIds }
            ?: return allLessons.last() to "All lessons completed! Review any module or tackle coding tasks."
        val parentLevel = levels.firstOrNull { lvl -> lvl.lessons.any { it.id == nextUncompleted.id } }
        val reason = if (completedLessonIds.isEmpty()) {
            "Start your Python journey with ${nextUncompleted.title}."
        } else {
            "You're ready for ${parentLevel?.title ?: "the next lesson"}: ${nextUncompleted.title}."
        }
        return nextUncompleted to reason
    }
}
