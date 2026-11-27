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
    val status: TaskUnlockStatus
)

object TaskProgressionManager {

    fun buildProgressionList(
        allTasks: List<TaskChallenge>,
        completedTaskIds: Set<String>
    ): List<TaskProgressionItem> {
        return allTasks.mapIndexed { index, task ->
            val status = when {
                task.id in completedTaskIds -> TaskUnlockStatus.COMPLETED
                index == 0 || allTasks[index - 1].id in completedTaskIds -> TaskUnlockStatus.UNLOCKED
                else -> TaskUnlockStatus.LOCKED
            }
            TaskProgressionItem(task = task, status = status)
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
            if (reviewLesson != null) {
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
