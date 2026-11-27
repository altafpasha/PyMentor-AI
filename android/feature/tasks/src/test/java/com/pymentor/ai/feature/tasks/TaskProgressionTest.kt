package com.pymentor.ai.feature.tasks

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

        // Struggled with loops -> recommends loops review
        val weak = TaskProgressionManager.getRecommendedLesson(
            levels,
            setOf("L01", "L02"),
            failedTopics = mapOf("loops" to 3)
        )
        assertEquals("L16", weak!!.first.id)
        assertTrue(weak.second.contains("3 failed attempts"))
    }
}
