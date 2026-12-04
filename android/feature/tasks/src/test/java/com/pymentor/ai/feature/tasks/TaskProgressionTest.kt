package com.pymentor.ai.feature.tasks

import com.pymentor.ai.core.model.LessonSyncHelper
import com.pymentor.ai.core.model.OfflineCurriculum
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class TaskProgressionTest {

    @Test
    fun `curriculum has 6 modules, 37 lessons, and sequential tasks`() {
        assertEquals(6, OfflineCurriculum.levels.size)
        assertEquals(37, OfflineCurriculum.allLessons.size)
        assertTrue(OfflineCurriculum.allTasks.size >= 12)
        assertEquals("TASK 001", OfflineCurriculum.allTasks[0].id)
        assertEquals("TASK 002", OfflineCurriculum.allTasks[1].id)
    }

    @Test
    fun `completing Task 1 unlocks Task 2, and completing Task 2 unlocks Task 3`() {
        val tasks = OfflineCurriculum.allTasks

        // Initial state: Task 1 unlocked, Task 2 & 3 locked
        assertTrue(TaskProgressionManager.isTaskUnlocked("TASK 001", tasks, emptySet()))
        assertFalse(TaskProgressionManager.isTaskUnlocked("TASK 002", tasks, emptySet()))
        assertFalse(TaskProgressionManager.isTaskUnlocked("TASK 003", tasks, emptySet()))

        // Complete Task 1 -> Task 2 unlocks, Task 3 stays locked
        val afterTask1 = setOf("TASK 001")
        assertTrue(TaskProgressionManager.isTaskUnlocked("TASK 002", tasks, afterTask1))
        assertFalse(TaskProgressionManager.isTaskUnlocked("TASK 003", tasks, afterTask1))
        assertEquals("TASK 002", TaskProgressionManager.getNextTask("TASK 001", tasks)?.id)

        // Complete Task 2 -> Task 3 unlocks
        val afterTask2 = setOf("TASK 001", "TASK 002")
        assertTrue(TaskProgressionManager.isTaskUnlocked("TASK 003", tasks, afterTask2))
        assertEquals("TASK 003", TaskProgressionManager.getNextTask("TASK 002", tasks)?.id)

        // Last task has no next task
        assertNull(TaskProgressionManager.getNextTask(tasks.last().id, tasks))
    }

    @Test
    fun `smart recommendation adapts to completed lessons and failed topics`() {
        val levels = OfflineCurriculum.levels

        // Fresh user -> L01
        val fresh = TaskProgressionManager.getRecommendedLesson(levels, emptySet())
        assertNotNull(fresh)
        assertEquals("L01", fresh!!.first.id)

        // After L01 -> L02
        val second = TaskProgressionManager.getRecommendedLesson(levels, setOf("L01"))
        assertEquals("L02", second!!.first.id)

        // Struggled with loops after unlocking module -> recommends loops review
        val upToL15 = OfflineCurriculum.allLessons.takeWhile { it.id != "L16" }.map { it.id }.toSet()
        val weak = TaskProgressionManager.getRecommendedLesson(
            levels,
            upToL15,
            failedTopics = mapOf("loops" to 3)
        )
        assertEquals("L16", weak!!.first.id)
        assertTrue(weak.second.contains("3 failed attempts"))
    }

    @Test
    fun `sequential lesson progression unlocks one lesson at a time and keeps completed lessons accessible`() {
        val levels = OfflineCurriculum.levels
        val allLessons = OfflineCurriculum.allLessons

        // 1. First lesson unlocked by default; subsequent lessons locked
        assertTrue(TaskProgressionManager.isLessonUnlocked("L01", levels, emptySet()))
        assertFalse(TaskProgressionManager.isLessonUnlocked("L02", levels, emptySet()))
        assertFalse(TaskProgressionManager.isLessonUnlocked("L16", levels, emptySet()))

        // 2. Completing L01 unlocks L02, keeps L01 accessible, leaves L03 locked
        val afterL01 = setOf("L01")
        assertTrue(TaskProgressionManager.isLessonUnlocked("L01", levels, afterL01))
        assertTrue(TaskProgressionManager.isLessonUnlocked("L02", levels, afterL01))
        assertFalse(TaskProgressionManager.isLessonUnlocked("L03", levels, afterL01))
        assertEquals("L02", TaskProgressionManager.getNextLesson("L01", levels)?.id)
        assertEquals("L01", TaskProgressionManager.getPrerequisiteLesson("L02", levels)?.id)

        // 3. Final lesson has no next lesson (triggers course completion)
        val lastLesson = allLessons.last()
        assertNull(TaskProgressionManager.getNextLesson(lastLesson.id, levels))
    }

    @Test
    fun `tasks belonging to locked lessons cannot be started until prerequisite lessons are completed`() {
        val levels = OfflineCurriculum.levels
        val tasks = OfflineCurriculum.allTasks
        val module2Task = levels[1].tasks.first()

        // Even if module 1 tasks are marked completed, module 2 task remains locked until module 2's first lesson is unlocked
        val module1TaskIds = levels[0].tasks.map { it.id }.toSet()
        assertFalse(
            TaskProgressionManager.isTaskUnlocked(
                taskId = module2Task.id,
                allTasks = tasks,
                completedTaskIds = module1TaskIds,
                levels = levels,
                completedLessonIds = emptySet()
            )
        )

        val progression = TaskProgressionManager.buildProgressionList(
            allTasks = tasks,
            completedTaskIds = module1TaskIds,
            levels = levels,
            completedLessonIds = emptySet()
        )
        val mod2Item = progression.first { it.task.id == module2Task.id }
        assertEquals(TaskUnlockStatus.LOCKED, mod2Item.status)
        assertNotNull(mod2Item.lockReason)

        // Once all lessons of module 1 are completed, module 2's first lesson and its task unlock
        val module1LessonIds = levels[0].lessons.map { it.id }.toSet()
        assertTrue(
            TaskProgressionManager.isTaskUnlocked(
                taskId = module2Task.id,
                allTasks = tasks,
                completedTaskIds = module1TaskIds,
                levels = levels,
                completedLessonIds = module1LessonIds
            )
        )
    }

    @Test
    fun `every lesson resolves to its own unique task`() {
        val levels = OfflineCurriculum.levels
        val lessons = OfflineCurriculum.allLessons
        val tasks = OfflineCurriculum.allTasks

        assertEquals(lessons.size, tasks.size)

        val lesson2Task = LessonSyncHelper.resolveTaskForLesson("L02", levels, tasks)
        assertNotNull(lesson2Task)
        assertEquals("TASK 002", lesson2Task!!.id)
        assertEquals("L02", lesson2Task.lessonId)

        val resolvedIds = lessons.map { lesson ->
            val resolved = LessonSyncHelper.resolveTaskForLesson(lesson.id, levels, tasks)
            assertNotNull("Expected task for ${lesson.id}", resolved)
            assertEquals(lesson.id, resolved!!.lessonId)
            resolved.id
        }
        assertEquals(lessons.size, resolvedIds.toSet().size)
    }
}
