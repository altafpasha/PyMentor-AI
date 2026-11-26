package com.pymentor.ai.feature.ide

import com.pymentor.ai.python.executor.ExecutionEvent
import com.pymentor.ai.python.executor.PythonExecutor
import kotlinx.coroutines.*
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import java.io.File

data class OpenFile(
    val name: String,
    val path: String,
    val content: String,
    val isModified: Boolean = false
)

data class AiDiffProposal(
    val originalCode: String,
    val proposedCode: String,
    val explanation: String
)

data class IdeUiState(
    val openFiles: List<OpenFile> = listOf(
        OpenFile("main.py", "main.py", "# PyMentor AI Mobile IDE\n\ndef greet(name: str) -> str:\n    return f\"Hello, {name}!\"\n\nprint(greet(\"Android Developer\"))\n")
    ),
    val activeFileIndex: Int = 0,
    val isRunning: Boolean = false,
    val terminalOutput: String = "",
    val exitCode: Int? = null,
    val activeDiffProposal: AiDiffProposal? = null
) {
    val activeFile: OpenFile?
        get() = openFiles.getOrNull(activeFileIndex)
}

class IdeViewModel(
    private val pythonExecutor: PythonExecutor,
    private val scope: CoroutineScope,
    private val ioDispatcher: CoroutineDispatcher = Dispatchers.IO
) {

    private val historyMap = mutableMapOf<String, EditorHistory>()
    private val _uiState = MutableStateFlow(IdeUiState())
    val uiState: StateFlow<IdeUiState> = _uiState.asStateFlow()

    private var executionJob: Job? = null

    init {
        val initialFile = _uiState.value.activeFile
        if (initialFile != null) {
            getHistory(initialFile.path).recordState(initialFile.content)
        }
    }

    private fun getHistory(path: String): EditorHistory {
        return historyMap.getOrPut(path) { EditorHistory() }
    }

    fun updateCode(newText: String) {
        val state = _uiState.value
        val idx = state.activeFileIndex
        val currentFile = state.activeFile ?: return

        getHistory(currentFile.path).recordState(newText)
        val updatedFiles = state.openFiles.toMutableList()
        updatedFiles[idx] = currentFile.copy(content = newText, isModified = true)

        _uiState.value = state.copy(openFiles = updatedFiles)
    }

    fun undo() {
        val currentFile = _uiState.value.activeFile ?: return
        val restored = getHistory(currentFile.path).undo(currentFile.content)
        if (restored != null) {
            updateCode(restored)
        }
    }

    fun redo() {
        val currentFile = _uiState.value.activeFile ?: return
        val redone = getHistory(currentFile.path).redo()
        if (redone != null) {
            updateCode(redone)
        }
    }

    fun runCode(workspaceDir: File) {
        val activeFile = _uiState.value.activeFile ?: return
        if (_uiState.value.isRunning) return

        _uiState.value = _uiState.value.copy(
            isRunning = true,
            terminalOutput = "> Running ${activeFile.name}...\n",
            exitCode = null
        )

        executionJob = scope.launch(ioDispatcher) {
            val builder = StringBuilder(_uiState.value.terminalOutput)
            pythonExecutor.executeScript(activeFile.content, workspaceDir).collect { event ->
                when (event) {
                    is ExecutionEvent.StdOut -> {
                        builder.append(event.line).append("\n")
                        _uiState.value = _uiState.value.copy(terminalOutput = builder.toString())
                    }
                    is ExecutionEvent.StdErr -> {
                        builder.append("stderr: ").append(event.line).append("\n")
                        _uiState.value = _uiState.value.copy(terminalOutput = builder.toString())
                    }
                    is ExecutionEvent.Completed -> {
                        builder.append("\nProcess completed with exit code ${event.exitCode} (${event.durationMs}ms)\n")
                        _uiState.value = _uiState.value.copy(
                            terminalOutput = builder.toString(),
                            isRunning = false,
                            exitCode = event.exitCode
                        )
                    }
                    is ExecutionEvent.Timeout -> {
                        builder.append("\n[ERROR] Execution timed out after ${event.timeoutSeconds}s\n")
                        _uiState.value = _uiState.value.copy(
                            terminalOutput = builder.toString(),
                            isRunning = false,
                            exitCode = -1
                        )
                    }
                    is ExecutionEvent.Cancelled -> {
                        builder.append("\n[INTERRUPTED] Execution stopped by user.\n")
                        _uiState.value = _uiState.value.copy(
                            terminalOutput = builder.toString(),
                            isRunning = false
                        )
                    }
                    is ExecutionEvent.Error -> {
                        builder.append("\n[SYSTEM ERROR] ${event.message}\n")
                        _uiState.value = _uiState.value.copy(
                            terminalOutput = builder.toString(),
                            isRunning = false,
                            exitCode = -1
                        )
                    }
                    else -> {}
                }
            }
        }
    }

    fun stopCode() {
        pythonExecutor.terminateActiveExecution()
        executionJob?.cancel()
        _uiState.value = _uiState.value.copy(isRunning = false)
    }

    fun proposeAiDiff(original: String, proposed: String, explanation: String) {
        _uiState.value = _uiState.value.copy(
            activeDiffProposal = AiDiffProposal(original, proposed, explanation)
        )
    }

    fun applyAiDiff() {
        val proposal = _uiState.value.activeDiffProposal ?: return
        updateCode(proposal.proposedCode)
        _uiState.value = _uiState.value.copy(activeDiffProposal = null)
    }

    fun rejectAiDiff() {
        _uiState.value = _uiState.value.copy(activeDiffProposal = null)
    }
}
