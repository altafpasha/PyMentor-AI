package com.pymentor.ai.core.model

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class LessonSyncHelperTest {

    @Test
    fun `resolveContextForLesson returns matching level lesson and tasks from single source of truth`() {
        val ctx = LessonSyncHelper.resolveContextForLesson("L03")
        assertNotNull(ctx)
        assertEquals("L03", ctx!!.lesson.id)
        assertTrue(ctx.level.lessons.any { it.id == "L03" })
        assertTrue(ctx.relatedTasks.isNotEmpty())
    }

    @Test
    fun `resolveContextForLesson returns null for unknown or blank lesson id`() {
        assertNull(LessonSyncHelper.resolveContextForLesson(null))
        assertNull(LessonSyncHelper.resolveContextForLesson(""))
        assertNull(LessonSyncHelper.resolveContextForLesson("L999"))
    }

    @Test
    fun `pickTargetTaskForLesson selects unlocked incomplete task for lesson level`() {
        val firstLevel = OfflineCurriculum.levels.first()
        val firstLesson = firstLevel.lessons.first()
        val target = LessonSyncHelper.pickTargetTaskForLesson(
            lessonId = firstLesson.id,
            completedTaskIds = emptySet()
        )
        assertNotNull(target)
        assertTrue(
            LessonSyncHelper.isTaskRelatedToLesson(
                task = target!!,
                lessonId = firstLesson.id
            )
        )
    }

    @Test
    fun `isTaskRelatedToLesson detects mismatch across different modules`() {
        val level1 = OfflineCurriculum.levels.first()
        val levelLast = OfflineCurriculum.levels.last()
        val level1Task = level1.tasks.first()
        val levelLastLesson = levelLast.lessons.first()
        assertFalse(
            LessonSyncHelper.isTaskRelatedToLesson(
                task = level1Task,
                lessonId = levelLastLesson.id
            )
        )
    }

    @Test
    fun `buildIdeStarterForLesson includes lesson id and title`() {
        val lesson = OfflineCurriculum.allLessons.first()
        val starter = LessonSyncHelper.buildIdeStarterForLesson(lesson)
        assertTrue(starter.contains("# Lesson ${lesson.id}: ${lesson.title}"))
    }
}
