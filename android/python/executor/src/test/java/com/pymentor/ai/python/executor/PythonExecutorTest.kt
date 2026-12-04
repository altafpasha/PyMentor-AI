package com.pymentor.ai.python.executor

import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.toList
import kotlinx.coroutines.launch
import kotlinx.coroutines.runBlocking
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
    fun `test executeScript captures stdout output`() = runBlocking {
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
    fun `test executeScript captures syntax error in stderr`() = runBlocking {
        val invalidScript = "def syntax_err(\n    return 42"
        val events = executor.executeScript(invalidScript, workspace, timeoutSeconds = 5).toList()

        val stderrLines = events.filterIsInstance<ExecutionEvent.StdErr>().map { it.line }
        assertTrue(stderrLines.any { it.contains("SyntaxError") })

        val completed = events.filterIsInstance<ExecutionEvent.Completed>().firstOrNull()
        assertTrue(completed != null)
        assertTrue(completed!!.exitCode != 0)
    }

    @Test
    fun `test executeScript timeout watchdog terminates infinite loop`() = runBlocking {
        val infiniteScript = "import time\nwhile True:\n    time.sleep(0.1)"
        // Set short timeout of 1 second
        val events = executor.executeScript(infiniteScript, workspace, timeoutSeconds = 1).toList()

        val timeoutEvent = events.filterIsInstance<ExecutionEvent.Timeout>().firstOrNull()
        assertTrue(timeoutEvent != null)
        assertEquals(1L, timeoutEvent!!.timeoutSeconds)
    }

    @Test
    fun `test executeScript rejects unconfirmed AI code`() = runBlocking {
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

    @Test
    fun `test interactive single, multiple, math, space, empty, loop, unicode inputs and EOF`() = runBlocking {
        // Test 1: Single input
        run {
            val script = """
                name = input("Enter your name: ")
                print("Hello", name)
            """.trimIndent()
            val events = mutableListOf<ExecutionEvent>()
            val job = launch {
                executor.executeScript(script, workspace, timeoutSeconds = 5).collect { events.add(it) }
            }
            delay(200)
            executor.sendInput("Altaf")
            job.join()
            val out = events.filterIsInstance<ExecutionEvent.StdOut>().joinToString("\n") { it.line }
            assertTrue("Expected 'Hello Altaf' in '$out'", out.contains("Hello Altaf"))
        }

        // Test 2 & 3: Multiple inputs + math calculation
        run {
            val script = """
                a = int(input("First number: "))
                b = int(input("Second number: "))
                print("Sum:", a + b)
            """.trimIndent()
            val events = mutableListOf<ExecutionEvent>()
            val job = launch {
                executor.executeScript(script, workspace, timeoutSeconds = 5).collect { events.add(it) }
            }
            delay(200)
            executor.sendInput("17")
            delay(100)
            executor.sendInput("25")
            job.join()
            val out = events.filterIsInstance<ExecutionEvent.StdOut>().joinToString("\n") { it.line }
            assertTrue("Expected 'Sum: 42' in '$out'", out.contains("Sum: 42"))
        }

        // Test 4 & 5 & Unicode: Spaces, empty input, Indian languages
        run {
            val script = """
                city = input("City: ")
                empty_val = input("Empty: ")
                greeting = input("Greeting: ")
                print("City:", city)
                print("Empty:", repr(empty_val))
                print("Greeting:", greeting)
            """.trimIndent()
            val events = mutableListOf<ExecutionEvent>()
            val job = launch {
                executor.executeScript(script, workspace, timeoutSeconds = 5).collect { events.add(it) }
            }
            delay(200)
            executor.sendInput("New Delhi")
            delay(100)
            executor.sendInput("")
            delay(100)
            executor.sendInput("नमस्ते PyMentor")
            job.join()
            val out = events.filterIsInstance<ExecutionEvent.StdOut>().joinToString("\n") { it.line }
            assertTrue(out.contains("City: New Delhi"))
            assertTrue(out.contains("Empty: ''"))
            assertTrue(out.contains("Greeting: नमस्ते PyMentor"))
        }

        // Test 6: Multiple sequential prompts in loop
        run {
            val script = """
                for i in range(3):
                    ans = input(f"Enter value {i + 1}: ")
                    print("Received:", ans)
            """.trimIndent()
            val events = mutableListOf<ExecutionEvent>()
            val job = launch {
                executor.executeScript(script, workspace, timeoutSeconds = 5).collect { events.add(it) }
            }
            delay(200)
            executor.sendInput("one")
            delay(100)
            executor.sendInput("two")
            delay(100)
            executor.sendInput("three")
            job.join()
            val out = events.filterIsInstance<ExecutionEvent.StdOut>().joinToString("\n") { it.line }
            assertTrue(out.contains("Received: one"))
            assertTrue(out.contains("Received: two"))
            assertTrue(out.contains("Received: three"))
        }

        // Test 7: EOF handling
        run {
            val script = """
                try:
                    x = input("Prompt: ")
                    print("Got:", x)
                except EOFError:
                    print("EOF_CAUGHT")
            """.trimIndent()
            val events = mutableListOf<ExecutionEvent>()
            val job = launch {
                executor.executeScript(script, workspace, timeoutSeconds = 5).collect { events.add(it) }
            }
            delay(200)
            executor.sendEof()
            job.join()
            val out = events.filterIsInstance<ExecutionEvent.StdOut>().joinToString("\n") { it.line }
            assertTrue("Expected EOF_CAUGHT in '$out'", out.contains("EOF_CAUGHT"))
        }

        // Test 9: Long-running program stopped via terminateActiveExecution
        run {
            val script = "import time\nwhile True:\n    time.sleep(0.05)"
            val events = mutableListOf<ExecutionEvent>()
            val job = launch {
                executor.executeScript(script, workspace, timeoutSeconds = 10).collect { events.add(it) }
            }
            delay(250)
            executor.terminateActiveExecution()
            job.join()
            assertTrue(events.any { it is ExecutionEvent.Cancelled })
        }
    }
}
