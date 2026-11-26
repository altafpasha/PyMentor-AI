package com.pymentor.ai.python.executor

import kotlinx.coroutines.flow.toList
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import java.io.File

class PythonExecutorTest {

    @get:Rule
    val tempFolder = TemporaryFolder()

    private lateinit var executor: PythonExecutor
    private lateinit var workspace: File

    @Before
    fun setup() {
        executor = DefaultPythonExecutor()
        workspace = tempFolder.newFolder("test_workspace")
    }

    @Test
    fun `test executeScript captures stdout output`() = runTest {
        val script = "print('Hello from Python Execution Service')\nprint(40 + 2)"
        val events = executor.executeScript(script, workspace, timeoutSeconds = 5).toList()

        val stdoutLines = events.filterIsInstance<ExecutionEvent.StdOut>().map { it.line }
        assertTrue(stdoutLines.contains("Hello from Python Execution Service"))
        assertTrue(stdoutLines.contains("42"))

        val completed = events.filterIsInstance<ExecutionEvent.Completed>().firstOrNull()
        assertTrue(completed != null)
        assertEquals(0, completed!!.exitCode)
    }

    @Test
    fun `test executeScript captures syntax error in stderr`() = runTest {
        val invalidScript = "def syntax_err(\n    return 42"
        val events = executor.executeScript(invalidScript, workspace, timeoutSeconds = 5).toList()

        val stderrLines = events.filterIsInstance<ExecutionEvent.StdErr>().map { it.line }
        assertTrue(stderrLines.any { it.contains("SyntaxError") })

        val completed = events.filterIsInstance<ExecutionEvent.Completed>().firstOrNull()
        assertTrue(completed != null)
        assertTrue(completed!!.exitCode != 0)
    }

    @Test
    fun `test executeScript timeout watchdog terminates infinite loop`() = runTest {
        val infiniteScript = "import time\nwhile True:\n    time.sleep(0.1)"
        // Set short timeout of 1 second
        val events = executor.executeScript(infiniteScript, workspace, timeoutSeconds = 1).toList()

        val timeoutEvent = events.filterIsInstance<ExecutionEvent.Timeout>().firstOrNull()
        assertTrue(timeoutEvent != null)
        assertEquals(1L, timeoutEvent!!.timeoutSeconds)
    }

    @Test
    fun `test executeScript rejects unconfirmed AI code`() = runTest {
        val aiCode = "print('AI code')"
        val events = executor.executeScript(
            code = aiCode,
            workspaceDir = workspace,
            timeoutSeconds = 5,
            isAiGenerated = true,
            confirmedByUser = false
        ).toList()

        val errorEvent = events.filterIsInstance<ExecutionEvent.Error>().firstOrNull()
        assertTrue(errorEvent != null)
        assertTrue(errorEvent!!.message.contains("Security Policy Violation"))
    }
}
