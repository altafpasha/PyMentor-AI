package com.pymentor.ai.feature.tasks

import com.pymentor.ai.core.model.CurriculumLevel
import com.pymentor.ai.core.model.Lesson
import com.pymentor.ai.core.model.TaskChallenge

enum class RecommendationTarget {
    LEARN_LESSON,
    TASKS,
    IDE,
    AI_MENTOR
}

data class LearningRecommendation(
    val title: String,
    val reason: String,
    val actionLabel: String,
    val target: RecommendationTarget,
    val lessonId: String? = null,
    val taskId: String? = null
)

data class TopicWeakness(
    val topic: String,
    val failures: Int,
    val attempts: Int
)

object SmartRecommendationEngine {

    /**
     * Offline-first deterministic recommendation engine following priority:
     * 1. Continue unfinished active lesson
     * 2. Finish an active coding task with recent attempts
     * 3. Review concept/topic with repeated mistakes
     * 4. Complete an in-progress daily mission
     * 5. Start next uncompleted lesson
     * 6. Tackle next unlocked coding challenge
     */
    fun recommendNext(
        levels: List<CurriculumLevel>,
        allTasks: List<TaskChallenge>,
        completedLessonIds: Set<String>,
        completedTaskIds: Set<String>,
        currentLessonId: String,
        activeTaskId: String,
        activeTaskHasAttempts: Boolean,
        weakTopics: List<TopicWeakness>,
        unfinishedMissionTitle: String? = null,
        unfinishedMissionType: String? = null
    ): LearningRecommendation {
        val allLessons = levels.flatMap { it.lessons }

        // 1. Continue unfinished active lesson (if user started beyond L01 or has not finished current)
        val currentLesson: Lesson? = allLessons.firstOrNull { it.id == currentLessonId }
        if (currentLesson != null && currentLesson.id !in completedLessonIds && completedLessonIds.isNotEmpty()) {
            val moduleTitle = levels.firstOrNull { l -> l.lessons.any { it.id == currentLesson.id } }?.title ?: "Python"
            return LearningRecommendation(
                title = "Continue ${currentLesson.title}",
                reason = "Pick up where you left off in $moduleTitle.",
                actionLabel = "Continue Lesson",
                target = RecommendationTarget.LEARN_LESSON,
                lessonId = currentLesson.id
            )
        }

        // 2. Finish an active task that has attempts/drafts
        val activeTask = allTasks.firstOrNull { it.id == activeTaskId }
        if (activeTask != null && activeTask.id !in completedTaskIds && activeTaskHasAttempts) {
            return LearningRecommendation(
                title = "Finish ${activeTask.title}",
                reason = "You already started this ${activeTask.difficulty.lowercase()} challenge — test your solution.",
                actionLabel = "Open Task",
                target = RecommendationTarget.TASKS,
                taskId = activeTask.id
            )
        }

        // 3. Review concepts with repeated mistakes
        val weakest = weakTopics
            .filter { it.failures >= 2 }
            .maxByOrNull { it.failures }
        if (weakest != null) {
            val weakLevel = levels.firstOrNull { it.topic.equals(weakest.topic, ignoreCase = true) }
            val reviewLesson = weakLevel?.lessons?.firstOrNull()
            if (reviewLesson != null && TaskProgressionManager.isLessonUnlocked(reviewLesson.id, levels, completedLessonIds)) {
                return LearningRecommendation(
                    title = "Practice ${weakLevel.title}",
                    reason = "You had ${weakest.failures} missed attempts in ${weakest.topic}. A quick review will lock it in.",
                    actionLabel = "Review Topic",
                    target = RecommendationTarget.LEARN_LESSON,
                    lessonId = reviewLesson.id
                )
            }
        }

        // 4. Next uncompleted unlocked lesson (prioritized over generic AI missions)
        val nextLesson = allLessons.firstOrNull {
            it.id !in completedLessonIds && TaskProgressionManager.isLessonUnlocked(it.id, levels, completedLessonIds)
        }
        if (nextLesson != null) {
            val parent = levels.firstOrNull { l -> l.lessons.any { it.id == nextLesson.id } }
            val reason = if (completedLessonIds.isEmpty()) {
                "Start your Python journey with your first 5-minute lesson."
            } else {
                "Next up in ${parent?.title ?: "your path"}."
            }
            return LearningRecommendation(
                title = nextLesson.title,
                reason = reason,
                actionLabel = if (completedLessonIds.isEmpty()) "Start Learning" else "Next Lesson",
                target = RecommendationTarget.LEARN_LESSON,
                lessonId = nextLesson.id
            )
        }

        // 5. Complete an in-progress daily mission
        if (!unfinishedMissionTitle.isNullOrBlank() && !unfinishedMissionType.isNullOrBlank()) {
            val missionTarget = when (unfinishedMissionType) {
                "COMPLETE_LESSON", "COMPLETE_QUIZ", "REVIEW_WEAK_TOPIC" -> RecommendationTarget.LEARN_LESSON
                "COMPLETE_TASKS" -> RecommendationTarget.TASKS
                "RUN_IDE" -> RecommendationTarget.IDE
                "AI_QUERY" -> RecommendationTarget.AI_MENTOR
                else -> RecommendationTarget.LEARN_LESSON
            }
            return LearningRecommendation(
                title = unfinishedMissionTitle,
                reason = "Complete today's mission to earn bonus XP and keep your streak going.",
                actionLabel = "Go to Mission",
                target = missionTarget
            )
        }

        // 6. Next unlocked coding challenge
        val nextTask = allTasks.firstOrNull {
            it.id !in completedTaskIds && TaskProgressionManager.isTaskUnlocked(
                it.id,
                allTasks,
                completedTaskIds,
                levels,
                completedLessonIds
            )
        }
        if (nextTask != null) {
            return LearningRecommendation(
                title = "Challenge: ${nextTask.title}",
                reason = "All lessons done — test your skills on this ${nextTask.difficulty.lowercase()} coding task.",
                actionLabel = "Solve Task",
                target = RecommendationTarget.TASKS,
                taskId = nextTask.id
            )
        }

        return LearningRecommendation(
            title = "Build in the Python IDE",
            reason = "All curriculum lessons and tasks are complete. Experiment with your own Python project.",
            actionLabel = "Open IDE",
            target = RecommendationTarget.IDE
        )
    }
}
