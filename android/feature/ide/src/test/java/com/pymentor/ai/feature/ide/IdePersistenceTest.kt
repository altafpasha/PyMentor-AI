package com.pymentor.ai.feature.ide

import androidx.compose.ui.text.TextRange
import androidx.compose.ui.text.input.TextFieldValue
import com.pymentor.ai.python.executor.ExecutionEvent
import com.pymentor.ai.python.executor.PythonExecutor
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.advanceTimeBy
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

@OptIn(ExperimentalCoroutinesApi::class)
class IdePersistenceTest {

    private class NoOpExecutor : PythonExecutor {
        override fun executeScript(
            code: String,
            workspaceDir: File,
            timeoutSeconds: Long,
            isAiGenerated: Boolean,
            confirmedByUser: Boolean
        ): Flow<ExecutionEvent> =
            flowOf(
                ExecutionEvent.StdOut("Hello"),
                ExecutionEvent.Completed(exitCode = 0, durationMs = 10)
            )

        override fun executeFile(file: File, workspaceDir: File, timeoutSeconds: Long): Flow<ExecutionEvent> =
            flowOf(ExecutionEvent.Completed(exitCode = 0, durationMs = 10))

        override fun terminateActiveExecution() {}
    }

    @Test
    fun `debounced autosave and flushPendingSave persist latest code`() = runTest {
        val dispatcher = StandardTestDispatcher(testScheduler)
        val scope = TestScope(dispatcher)
        val saved = mutableMapOf<String, String>()

        val vm = IdeViewModel(
            pythonExecutor = NoOpExecutor(),
            scope = scope,
            ioDispatcher = dispatcher,
            onPersistFile = { path, content -> saved[path] = content }
        )

        vm.onTextFieldValueChange(TextFieldValue("print('persisted')", TextRange(18)))
        // Before debounce window finishes, nothing written yet
        scope.advanceTimeBy(200)
        assertTrue(saved.isEmpty())

        // After debounce window finishes, saved!
        scope.advanceTimeBy(300)
        assertEquals("print('persisted')", saved["main.py"])

        // Immediate flushPendingSave writes without waiting
        vm.onTextFieldValueChange(TextFieldValue("x = 42", TextRange(6)))
        vm.flushPendingSave()
        scope.advanceUntilIdle()
        assertEquals("x = 42", saved["main.py"])
        assertFalse(vm.uiState.value.activeFile!!.isModified)
    }

    @Test
    fun `restorePersistedState restores code, terminal output, and autoPair without running state`() = runTest {
        val dispatcher = StandardTestDispatcher(testScheduler)
        val scope = TestScope(dispatcher)
        val vm = IdeViewModel(NoOpExecutor(), scope, dispatcher)

        vm.restorePersistedState(
            openFiles = listOf(OpenFile("main.py", "main.py", TextFieldValue("a = 1\nprint(a)"))),
            terminalOutput = "1\n",
            exitCode = 0,
            autoPairEnabled = false
        )

        val state = vm.uiState.value
        assertEquals("a = 1\nprint(a)", state.activeFile?.content)
        assertEquals("1\n", state.terminalOutput)
        assertEquals(0, state.exitCode)
        assertFalse(state.isRunning)
        assertFalse(state.autoPairEnabled)
    }
}
