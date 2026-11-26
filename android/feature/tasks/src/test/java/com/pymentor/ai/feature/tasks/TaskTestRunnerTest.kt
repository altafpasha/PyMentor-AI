package com.pymentor.ai.feature.tasks

import com.pymentor.ai.core.model.TaskChallenge
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import java.io.File

class TaskTestRunnerTest {

    @get:Rule
    val tempFolder = TemporaryFolder()

    private lateinit var runner: TaskTestRunner
    private lateinit var workspace: File

    private val sampleTask = TaskChallenge(
        id = "task-hello",
        title = "Print Hello",
        topic = "basics",
        difficulty = "Easy",
        instructions = "Print Hello World",
        starterCode = "",
        expectedOutput = "Hello World",
        xp = 20
    )

    @Before
    fun setup() {
        runner = TaskTestRunner()
        workspace = tempFolder.newFolder("task_eval_workspace")
    }

    @Test
    fun `test correct code passes evaluation and awards XP`() = runTest {
        val userCode = "print('Hello World')"
        val result = runner.evaluateTask(sampleTask, userCode, workspace)

        assertTrue(result.isPassed)
        assertEquals(20, result.earnedXp)
        assertEquals("Hello World", result.actualOutput)
        assertTrue(result.feedbackMessage.contains("All test criteria passed"))
    }

    @Test
    fun `test incorrect code fails evaluation and awards 0 XP`() = runTest {
        val userCode = "print('Goodbye World')"
        val result = runner.evaluateTask(sampleTask, userCode, workspace)

        assertFalse(result.isPassed)
        assertEquals(0, result.earnedXp)
        assertTrue(result.feedbackMessage.contains("Output mismatch"))
    }

    @Test
    fun `test syntax error fails evaluation gracefully`() = runTest {
        val userCode = "print('Hello"
        val result = runner.evaluateTask(sampleTask, userCode, workspace)

        assertFalse(result.isPassed)
        assertEquals(0, result.earnedXp)
        assertTrue(result.feedbackMessage.contains("error"))
    }
}
