package com.pymentor.ai.core.model

/**
 * Single source of truth for synchronizing active lesson context across
 * Learn, Tasks, Code (IDE), and AI Tutor modes using [OfflineCurriculum].
 */
data class LessonSyncContext(
    val lesson: Lesson,
    val level: CurriculumLevel,
    val relatedTasks: List<TaskChallenge>
)

object LessonSyncHelper {

    fun resolveContextForLesson(
        lessonId: String?,
        levels: List<CurriculumLevel> = OfflineCurriculum.levels,
        allTasks: List<TaskChallenge> = OfflineCurriculum.allTasks
    ): LessonSyncContext? {
        if (lessonId.isNullOrBlank()) return null
        val level = levels.firstOrNull { lvl -> lvl.lessons.any { it.id == lessonId } } ?: return null
        val lesson = level.lessons.firstOrNull { it.id == lessonId } ?: return null
        val related = resolveTasksForLevel(level, allTasks)
        return LessonSyncContext(lesson = lesson, level = level, relatedTasks = related)
    }

    fun resolveTasksForLevel(
        level: CurriculumLevel,
        allTasks: List<TaskChallenge> = OfflineCurriculum.allTasks
    ): List<TaskChallenge> {
        if (level.tasks.isNotEmpty()) return level.tasks
        val topicMatches = allTasks.filter { it.topic.equals(level.topic, ignoreCase = true) }
        if (topicMatches.isNotEmpty()) return topicMatches
        return allTasks.take(1)
    }

    fun resolveTaskForLesson(
        lessonId: String?,
        levels: List<CurriculumLevel> = OfflineCurriculum.levels,
        allTasks: List<TaskChallenge> = OfflineCurriculum.allTasks
    ): TaskChallenge? {
        if (lessonId.isNullOrBlank()) return null
        return allTasks.firstOrNull { it.lessonId == lessonId }
            ?: levels.flatMap { it.tasks }.firstOrNull { it.lessonId == lessonId }
    }

    fun pickTargetTaskForLesson(
        lessonId: String?,
        completedTaskIds: Set<String>,
        levels: List<CurriculumLevel> = OfflineCurriculum.levels,
        allTasks: List<TaskChallenge> = OfflineCurriculum.allTasks,
        isTaskUnlocked: (TaskChallenge) -> Boolean = { task ->
            val idx = allTasks.indexOfFirst { it.id == task.id }
            idx <= 0 || allTasks[idx - 1].id in completedTaskIds
        }
    ): TaskChallenge? {
        val exact = resolveTaskForLesson(lessonId, levels, allTasks)
        if (exact != null && isTaskUnlocked(exact)) return exact

        val ctx = resolveContextForLesson(lessonId, levels, allTasks) ?: return null
        val candidates = ctx.relatedTasks
        if (candidates.isEmpty()) return null

        val unlockedIncomplete = candidates.firstOrNull { task ->
            task.id !in completedTaskIds && isTaskUnlocked(task)
        }
        if (unlockedIncomplete != null) return unlockedIncomplete

        val anyUnlocked = candidates.firstOrNull { task -> isTaskUnlocked(task) }
        return anyUnlocked ?: candidates.first()
    }

    fun isTaskRelatedToLesson(
        task: TaskChallenge,
        lessonId: String?,
        levels: List<CurriculumLevel> = OfflineCurriculum.levels,
        allTasks: List<TaskChallenge> = OfflineCurriculum.allTasks
    ): Boolean {
        if (task.lessonId != null) {
            return task.lessonId == lessonId
        }
        val ctx = resolveContextForLesson(lessonId, levels, allTasks) ?: return false
        return ctx.relatedTasks.any { it.id == task.id } ||
            task.topic.equals(ctx.level.topic, ignoreCase = true)
    }

    fun buildIdeStarterForLesson(lesson: Lesson): String {
        val header = "# Lesson ${lesson.id}: ${lesson.title}"
        return if (lesson.codeExample.isNotBlank()) {
            "$header\n${lesson.codeExample}\n"
        } else {
            "$header\n# Practice: ${lesson.practicePrompt}\n"
        }
    }
}
