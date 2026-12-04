package com.pymentor.ai.feature.tasks

import com.pymentor.ai.core.model.OfflineCurriculum
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class SmartRecommendationEngineTest {

    private val levels = OfflineCurriculum.levels
    private val tasks = OfflineCurriculum.allTasks

    @Test
    fun freshUserRecommendsFirstLesson() {
        val rec = SmartRecommendationEngine.recommendNext(
            levels = levels,
            allTasks = tasks,
            completedLessonIds = emptySet(),
            completedTaskIds = emptySet(),
            currentLessonId = "L01",
            activeTaskId = tasks.first().id,
            activeTaskHasAttempts = false,
            weakTopics = emptyList()
        )
        assertEquals(RecommendationTarget.LEARN_LESSON, rec.target)
        assertEquals("L01", rec.lessonId)
        assertEquals("Start Learning", rec.actionLabel)
    }

    @Test
    fun returningUserWithUnfinishedLessonRecommendsContinue() {
        val rec = SmartRecommendationEngine.recommendNext(
            levels = levels,
            allTasks = tasks,
            completedLessonIds = setOf("L01"),
            completedTaskIds = emptySet(),
            currentLessonId = "L02",
            activeTaskId = tasks.first().id,
            activeTaskHasAttempts = false,
            weakTopics = emptyList()
        )
        assertEquals(RecommendationTarget.LEARN_LESSON, rec.target)
        assertEquals("L02", rec.lessonId)
        assertEquals("Continue Lesson", rec.actionLabel)
    }

    @Test
    fun activeTaskWithAttemptsTakesPriorityWhenCurrentLessonCompleted() {
        val rec = SmartRecommendationEngine.recommendNext(
            levels = levels,
            allTasks = tasks,
            completedLessonIds = setOf("L01"),
            completedTaskIds = emptySet(),
            currentLessonId = "L01",
            activeTaskId = tasks.first().id,
            activeTaskHasAttempts = true,
            weakTopics = emptyList()
        )
        assertEquals(RecommendationTarget.TASKS, rec.target)
        assertEquals(tasks.first().id, rec.taskId)
    }

    @Test
    fun weakTopicWithRepeatedFailuresTriggersReview() {
        val weakTopic = levels[1].topic
        val module1Completed = levels[0].lessons.map { it.id }.toSet()
        val rec = SmartRecommendationEngine.recommendNext(
            levels = levels,
            allTasks = tasks,
            completedLessonIds = module1Completed,
            completedTaskIds = emptySet(),
            currentLessonId = levels[0].lessons.last().id,
            activeTaskId = tasks.first().id,
            activeTaskHasAttempts = false,
            weakTopics = listOf(TopicWeakness(topic = weakTopic, failures = 3, attempts = 4))
        )
        assertEquals(RecommendationTarget.LEARN_LESSON, rec.target)
        assertTrue(rec.reason.contains("missed attempts"))
    }
}
