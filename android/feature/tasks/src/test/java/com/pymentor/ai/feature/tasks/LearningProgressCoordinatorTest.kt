package com.pymentor.ai.feature.tasks

import com.pymentor.ai.core.model.OfflineCurriculum
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class LearningProgressCoordinatorTest {

    @Test
    fun `lesson 1 to lesson 2 progression resets step to 0 and unlocks next lesson`() = runTest {
        val coordinator = LearningProgressCoordinator()

        assertTrue("L01" in coordinator.state.value.unlockedLessonIds)
        assertFalse("L02" in coordinator.state.value.unlockedLessonIds)

        // Advance sequentially through L01 sections
        assertTrue(coordinator.setLessonStep("L01", 1))
        assertTrue(coordinator.setLessonStep("L01", 2))
        assertTrue(coordinator.setLessonStep("L01", 3))
        assertEquals(3, coordinator.state.value.currentLessonStep)

        // Complete L01
        val completion = coordinator.completeLesson("L01", quizPassed = true, practiceCompleted = true)
        assertTrue(completion is LessonCompletionResult.Completed)
        val completed = completion as LessonCompletionResult.Completed
        assertEquals("L02", completed.nextLesson?.id)
        assertTrue("L01" in coordinator.state.value.completedLessonIds)
        assertTrue("L02" in coordinator.state.value.unlockedLessonIds)

        // Navigate to L02 -> must start at step 0, not step 3 or 4!
        val nextOpen = coordinator.goToNextLesson("L01")
        assertTrue(nextOpen is LessonOpenResult.Opened)
        val opened = nextOpen as LessonOpenResult.Opened
        assertEquals("L02", opened.lesson.id)
        assertEquals(0, opened.stepIndex)
        assertEquals("L02", coordinator.state.value.currentLessonId)
        assertEquals(0, coordinator.state.value.currentLessonStep)
    }

    @Test
    fun `sequential section completion prevents skipping ahead on incomplete lesson`() = runTest {
        val coordinator = LearningProgressCoordinator()

        // Cannot jump straight from step 0 to step 3 without completing 1 and 2
        assertFalse(coordinator.setLessonStep("L01", 3))
        assertEquals(0, coordinator.state.value.currentLessonStep)

        assertTrue(coordinator.setLessonStep("L01", 1))
        // Back navigation to step 0 does not mutate completed sections or lose progress
        assertTrue(coordinator.setLessonStep("L01", 0))
        assertTrue(0 in (coordinator.state.value.completedSectionsByLesson["L01"] ?: emptySet()))
    }

    @Test
    fun `incomplete quiz or practice blocks lesson completion`() = runTest {
        val coordinator = LearningProgressCoordinator()

        val failQuiz = coordinator.completeLesson("L01", quizPassed = false, practiceCompleted = true)
        assertTrue(failQuiz is LessonCompletionResult.ValidationFailed)
        assertFalse("L01" in coordinator.state.value.completedLessonIds)

        val failPractice = coordinator.completeLesson("L01", quizPassed = true, practiceCompleted = false)
        assertTrue(failPractice is LessonCompletionResult.ValidationFailed)
        assertFalse("L01" in coordinator.state.value.completedLessonIds)
    }

    @Test
    fun `locked lesson and locked module tasks cannot be opened or bypassed`() = runTest {
        val coordinator = LearningProgressCoordinator()

        val lockedLesson = coordinator.openLesson("L02")
        assertTrue(lockedLesson is LessonOpenResult.Locked)
        assertEquals("L01", (lockedLesson as LessonOpenResult.Locked).prerequisite?.id)
        assertEquals("L01", coordinator.state.value.currentLessonId)

        val lockedTask = coordinator.selectTask("TASK 002")
        assertTrue(lockedTask is TaskSelectResult.Locked)
        assertEquals("TASK 001", coordinator.state.value.currentTaskId)

        // Complete L01 and TASK 001 -> L02 and TASK 002 unlock
        coordinator.completeLesson("L01", quizPassed = true, practiceCompleted = true)
        coordinator.recordTaskCompletion("TASK 001", passed = true)
        val unlockedTask2 = coordinator.selectTask("TASK 002")
        assertTrue(unlockedTask2 is TaskSelectResult.Selected)
        assertEquals("TASK 002", coordinator.state.value.currentTaskId)
    }

    @Test
    fun `final lesson completion marks course completed with no next lesson`() = runTest {
        val allLessons = OfflineCurriculum.allLessons
        val allExceptLast = allLessons.dropLast(1).map { it.id }.toSet()
        val lastLesson = allLessons.last()

        val coordinator = LearningProgressCoordinator()
        coordinator.restore(
            completedLessonIds = allExceptLast,
            currentLessonId = lastLesson.id,
            currentLessonStep = 3,
            completedTaskIds = emptySet(),
            activeTaskId = null
        )

        val result = coordinator.completeLesson(lastLesson.id, quizPassed = true, practiceCompleted = true)
        assertTrue(result is LessonCompletionResult.Completed)
        assertNull((result as LessonCompletionResult.Completed).nextLesson)
        assertTrue(coordinator.state.value.isCourseCompleted)
    }

    @Test
    fun `resume after app restart restores exact position and blocks locked fallback`() = runTest {
        val coordinator = LearningProgressCoordinator()
        coordinator.restore(
            completedLessonIds = setOf("L01"),
            currentLessonId = "L02",
            currentLessonStep = 2,
            completedTaskIds = setOf("TASK 001"),
            activeTaskId = "TASK 002"
        )

        assertEquals("L02", coordinator.state.value.currentLessonId)
        assertEquals(2, coordinator.state.value.currentLessonStep)
        assertEquals("TASK 002", coordinator.state.value.currentTaskId)

        // Attempt to restore a locked lesson L10 -> falls back safely to unlocked L02
        coordinator.restore(
            completedLessonIds = setOf("L01"),
            currentLessonId = "L10",
            currentLessonStep = 4,
            completedTaskIds = emptySet(),
            activeTaskId = "TASK 005"
        )
        assertEquals("L02", coordinator.state.value.currentLessonId)
        assertEquals(0, coordinator.state.value.currentLessonStep)
        assertEquals("TASK 001", coordinator.state.value.currentTaskId)
    }

    @Test
    fun `persistence failure does not fake lesson completion`() = runTest {
        val failingPersistence = object : LearningProgressPersistence {
            override suspend fun saveCurrentLesson(lessonId: String, stepIndex: Int) {}
            override suspend fun saveLessonCompleted(lessonId: String, nextLessonId: String?) {
                throw IllegalStateException("Disk full")
            }
            override suspend fun saveActiveTask(taskId: String) {}
        }
        val coordinator = LearningProgressCoordinator(persistence = failingPersistence)

        val res = coordinator.completeLesson("L01", quizPassed = true, practiceCompleted = true)
        assertTrue(res is LessonCompletionResult.ValidationFailed)
        assertFalse("L01" in coordinator.state.value.completedLessonIds)
        assertNotNull(coordinator.state.value.persistenceError)
    }

    @Test
    fun `rapid concurrent taps are serialized safely without race conditions`() = runTest {
        val coordinator = LearningProgressCoordinator()
        val jobs = (1..10).map {
            async {
                coordinator.completeLesson("L01", quizPassed = true, practiceCompleted = true)
                coordinator.goToNextLesson("L01")
            }
        }
        jobs.awaitAll()

        assertTrue("L01" in coordinator.state.value.completedLessonIds)
        assertEquals("L02", coordinator.state.value.currentLessonId)
        assertEquals(0, coordinator.state.value.currentLessonStep)
    }

    @Test
    fun `smart recommendation never redirects to AI tutor when uncompleted lessons exist`() {
        val rec = SmartRecommendationEngine.recommendNext(
            levels = OfflineCurriculum.levels,
            allTasks = OfflineCurriculum.allTasks,
            completedLessonIds = setOf("L01"),
            completedTaskIds = emptySet(),
            currentLessonId = "L02",
            activeTaskId = "TASK 001",
            activeTaskHasAttempts = false,
            weakTopics = emptyList(),
            unfinishedMissionTitle = "Ask JARVIS 1 Question",
            unfinishedMissionType = "ASK_JARVIS"
        )
        assertEquals(RecommendationTarget.LEARN_LESSON, rec.target)
        assertEquals("L02", rec.lessonId)
    }

    @Test
    fun `account switching and curriculum updates preserve valid progress`() = runTest {
        val coordinator = LearningProgressCoordinator()
        coordinator.restore(
            completedLessonIds = setOf("L01", "L02"),
            currentLessonId = "L03",
            currentLessonStep = 1,
            completedTaskIds = setOf("TASK 001"),
            activeTaskId = "TASK 002",
            accountId = "student_a"
        )
        assertEquals("student_a", coordinator.state.value.accountId)

        // Switch to student_b
        coordinator.restore(
            completedLessonIds = emptySet(),
            currentLessonId = "L01",
            currentLessonStep = 0,
            completedTaskIds = emptySet(),
            activeTaskId = null,
            accountId = "student_b"
        )
        assertEquals("student_b", coordinator.state.value.accountId)
        assertTrue(coordinator.state.value.completedLessonIds.isEmpty())
        assertEquals("L01", coordinator.state.value.currentLessonId)

        // Curriculum update retains valid state
        coordinator.updateCurriculum(OfflineCurriculum.levels, OfflineCurriculum.allTasks)
        assertEquals("L01", coordinator.state.value.currentLessonId)
    }
}
