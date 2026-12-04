package com.pymentor.ai.feature.ide

import com.pymentor.ai.python.executor.ExecutionEvent
import com.pymentor.ai.python.executor.ExecutionLifecycleState
import com.pymentor.ai.python.executor.PythonExecutor
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.channelFlow
import kotlinx.coroutines.flow.emptyFlow
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import java.io.File

@OptIn(ExperimentalCoroutinesApi::class)
class InteractiveTerminalTest {

    @get:Rule
    val tempFolder = TemporaryFolder()

    private class FakeInteractiveExecutor : PythonExecutor {
        private var inputChannel = Channel<String?>(Channel.UNLIMITED)
        var terminated = false
        val receivedInputs = mutableListOf<String>()

        override fun executeScript(
            code: String,
            workspaceDir: File,
            timeoutSeconds: Long,
            isAiGenerated: Boolean,
            confirmedByUser: Boolean
        ): Flow<ExecutionEvent> = channelFlow {
            terminated = false
            inputChannel = Channel(Channel.UNLIMITED)
            send(ExecutionEvent.Started)

            if (code.contains("syntax_error")) {
                send(ExecutionEvent.OutputChunk("SyntaxError: invalid syntax\n", isError = true))
                send(ExecutionEvent.Completed(exitCode = 1, durationMs = 5))
                return@channelFlow
            }

            send(ExecutionEvent.OutputChunk("Enter your name: ", isError = false))
            send(ExecutionEvent.WaitingForInput("Enter your name: "))
            val name = inputChannel.receive() ?: run {
                send(ExecutionEvent.Cancelled)
                return@channelFlow
            }

            send(ExecutionEvent.OutputChunk("How old are you? ", isError = false))
            send(ExecutionEvent.WaitingForInput("How old are you? "))
            val age = inputChannel.receive() ?: run {
                send(ExecutionEvent.Cancelled)
                return@channelFlow
            }

            send(ExecutionEvent.OutputChunk("Hello $name!\nYou are $age years old.\n", isError = false))
            send(ExecutionEvent.Completed(exitCode = 0, durationMs = 20))
        }

        override fun executeFile(file: File, workspaceDir: File, timeoutSeconds: Long): Flow<ExecutionEvent> = emptyFlow()

        override fun sendInput(input: String) {
            receivedInputs.add(input)
            inputChannel.trySend(input)
        }

        override fun sendEof() {
            inputChannel.trySend(null)
        }

        override fun terminateActiveExecution() {
            terminated = true
            inputChannel.trySend(null)
        }
    }

    @Test
    fun `interactive lifecycle transitions RUNNING to WAITING_FOR_INPUT to COMPLETED`() = runBlocking {
        val executor = FakeInteractiveExecutor()
        val scope = CoroutineScope(SupervisorJob() + Dispatchers.Default)
        val vm = IdeViewModel(executor, scope, ioDispatcher = Dispatchers.Default)
        val workspace = tempFolder.newFolder("ide_ws")

        assertEquals(ExecutionLifecycleState.IDLE, vm.uiState.value.executionState)

        vm.runCode(workspace)
        delay(100)
        assertEquals(ExecutionLifecycleState.WAITING_FOR_INPUT, vm.uiState.value.executionState)
        assertEquals("Enter your name: ", vm.uiState.value.inputPrompt)
        assertTrue(vm.uiState.value.isRunning)

        vm.submitTerminalInput("Altaf")
        delay(100)
        assertEquals(ExecutionLifecycleState.WAITING_FOR_INPUT, vm.uiState.value.executionState)
        assertEquals("How old are you? ", vm.uiState.value.inputPrompt)

        vm.submitTerminalInput("21")
        delay(100)
        assertEquals(ExecutionLifecycleState.COMPLETED, vm.uiState.value.executionState)
        assertFalse(vm.uiState.value.isRunning)
        assertEquals(0, vm.uiState.value.exitCode)
        assertEquals(listOf("Altaf", "21"), executor.receivedInputs)
        assertTrue(vm.uiState.value.terminalOutput.contains("Hello Altaf!"))
        assertTrue(vm.uiState.value.terminalEntries.any { it.type == TerminalEntryType.STDIN && it.text == "Altaf" })

        vm.clearTerminal()
        assertEquals(ExecutionLifecycleState.IDLE, vm.uiState.value.executionState)
        assertTrue(vm.uiState.value.terminalEntries.isEmpty())
    }

    @Test
    fun `stopCode transitions to STOPPED and errors transition to ERROR`() = runBlocking {
        val executor = FakeInteractiveExecutor()
        val scope = CoroutineScope(SupervisorJob() + Dispatchers.Default)
        val vm = IdeViewModel(executor, scope, ioDispatcher = Dispatchers.Default)
        val workspace = tempFolder.newFolder("ide_ws_2")

        vm.runCode(workspace)
        delay(100)
        assertEquals(ExecutionLifecycleState.WAITING_FOR_INPUT, vm.uiState.value.executionState)

        vm.stopCode()
        delay(50)
        assertEquals(ExecutionLifecycleState.STOPPED, vm.uiState.value.executionState)
        assertFalse(vm.uiState.value.isRunning)
        assertTrue(executor.terminated)

        vm.updateCode("syntax_error")
        vm.runCode(workspace)
        delay(100)
        assertEquals(ExecutionLifecycleState.ERROR, vm.uiState.value.executionState)
        assertEquals(1, vm.uiState.value.exitCode)
    }
}
