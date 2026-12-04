package com.pymentor.ai.feature.ide

import androidx.compose.ui.text.TextRange
import androidx.compose.ui.text.input.TextFieldValue
import com.pymentor.ai.python.executor.ExecutionEvent
import com.pymentor.ai.python.executor.ExecutionLifecycleState
import com.pymentor.ai.python.executor.PythonExecutor
import kotlinx.coroutines.*
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import java.io.File

data class OpenFile(
    val name: String,
    val path: String,
    val textFieldValue: TextFieldValue,
    val isModified: Boolean = false
) {
    val content: String get() = textFieldValue.text
}

enum class TerminalEntryType {
    SYSTEM,
    STDOUT,
    STDIN,
    STDERR
}

data class TerminalEntry(
    val id: Long,
    val text: String,
    val type: TerminalEntryType
)

data class AiDiffProposal(
    val originalCode: String,
    val proposedCode: String,
    val explanation: String
)

data class IdeUiState(
    val openFiles: List<OpenFile> = listOf(
        OpenFile(
            name = "main.py",
            path = "main.py",
            textFieldValue = TextFieldValue(
                text = "# PyMentor AI Mobile IDE\n\ndef greet(name: str) -> str:\n    return f\"Hello, {name}!\"\n\nprint(greet(\"Android Developer\"))\n",
                selection = TextRange(0)
            )
        )
    ),
    val activeFileIndex: Int = 0,
    val isRunning: Boolean = false,
    val executionState: ExecutionLifecycleState = ExecutionLifecycleState.IDLE,
    val terminalOutput: String = "",
    val terminalEntries: List<TerminalEntry> = emptyList(),
    val inputPrompt: String = "",
    val exitCode: Int? = null,
    val activeDiffProposal: AiDiffProposal? = null,
    val autoPairEnabled: Boolean = true,
    val indentSize: Int = 4,
    val searchQuery: String = "",
    val replaceQuery: String = ""
) {
    val isWaitingForInput: Boolean
        get() = executionState == ExecutionLifecycleState.WAITING_FOR_INPUT
    val activeFile: OpenFile?
        get() = openFiles.getOrNull(activeFileIndex)

    val selectedText: String
        get() {
            val tfv = activeFile?.textFieldValue ?: return ""
            val min = tfv.selection.min.coerceIn(0, tfv.text.length)
            val max = tfv.selection.max.coerceIn(0, tfv.text.length)
            return if (max > min) tfv.text.substring(min, max) else ""
        }

    val cursorLineNumber: Int
        get() {
            val tfv = activeFile?.textFieldValue ?: return 1
            val cursor = tfv.selection.start.coerceIn(0, tfv.text.length)
            return tfv.text.substring(0, cursor).count { it == '\n' } + 1
        }
}

class IdeViewModel(
    private val pythonExecutor: PythonExecutor,
    private val scope: CoroutineScope,
    private val ioDispatcher: CoroutineDispatcher = Dispatchers.IO,
    private val onPersistFile: suspend (path: String, content: String) -> Unit = { _, _ -> },
    private val onPersistTerminal: suspend (fileName: String, output: String, exitCode: Int?) -> Unit = { _, _, _ -> },
    private val onPersistAutoPair: suspend (Boolean) -> Unit = {}
) {

    private val historyMap = mutableMapOf<String, EditorHistory>()
    private val _uiState = MutableStateFlow(IdeUiState())
    val uiState: StateFlow<IdeUiState> = _uiState.asStateFlow()

    private var executionJob: Job? = null
    private var autosaveJob: Job? = null
    private var nextEntryId: Long = 1L

    init {
        val initialFile = _uiState.value.activeFile
        if (initialFile != null) {
            getHistory(initialFile.path).recordState(initialFile.textFieldValue)
        }
    }

    private fun getHistory(path: String): EditorHistory {
        return historyMap.getOrPut(path) { EditorHistory() }
    }

    /**
     * Authoritative update for BasicTextField(value = TextFieldValue, onValueChange = ...).
     * Handles auto-indentation when user presses Enter.
     */
    fun onTextFieldValueChange(newValue: TextFieldValue) {
        val state = _uiState.value
        val idx = state.activeFileIndex
        val currentFile = state.activeFile ?: return
        val oldValue = currentFile.textFieldValue

        // Auto-indentation on Enter: if a single '\n' was just inserted at cursor
        val finalValue = applyAutoIndentIfNewline(oldValue, newValue, state.indentSize)

        val textChanged = finalValue.text != oldValue.text
        if (textChanged) {
            getHistory(currentFile.path).recordState(finalValue)
        }

        val updatedFiles = state.openFiles.toMutableList()
        updatedFiles[idx] = currentFile.copy(
            textFieldValue = finalValue,
            isModified = currentFile.isModified || textChanged
        )
        _uiState.value = state.copy(openFiles = updatedFiles)
        if (textChanged) {
            scheduleAutosave(currentFile.path, finalValue.text)
        }
    }

    fun restorePersistedState(
        openFiles: List<OpenFile>,
        activeIndex: Int = 0,
        terminalOutput: String = "",
        exitCode: Int? = null,
        autoPairEnabled: Boolean = true
    ) {
        if (openFiles.isEmpty()) return
        historyMap.clear()
        openFiles.forEach { file ->
            getHistory(file.path).recordState(file.textFieldValue)
        }
        val restoredEntries = if (terminalOutput.isNotBlank()) {
            listOf(TerminalEntry(id = nextEntryId++, text = terminalOutput, type = TerminalEntryType.STDOUT))
        } else {
            emptyList()
        }
        _uiState.value = _uiState.value.copy(
            openFiles = openFiles,
            activeFileIndex = activeIndex.coerceIn(0, openFiles.lastIndex),
            isRunning = false,
            executionState = ExecutionLifecycleState.IDLE,
            terminalOutput = terminalOutput,
            terminalEntries = restoredEntries,
            inputPrompt = "",
            exitCode = exitCode,
            autoPairEnabled = autoPairEnabled
        )
    }

    private fun scheduleAutosave(path: String, content: String) {
        autosaveJob?.cancel()
        autosaveJob = scope.launch(ioDispatcher) {
            delay(400)
            onPersistFile(path, content)
            markFileSaved(path)
        }
    }

    fun getCurrentEditorCode(): String = _uiState.value.activeFile?.content ?: ""

    fun getCurrentSelectedCode(): String = _uiState.value.selectedText

    fun getCurrentFileName(): String = _uiState.value.activeFile?.name ?: "main.py"

    fun getCurrentCursorLine(): Int = _uiState.value.cursorLineNumber

    fun getCurrentTerminalOutput(): String = _uiState.value.terminalOutput

    fun getCurrentExitCode(): Int? = _uiState.value.exitCode

    fun flushPendingSave() {
        autosaveJob?.cancel()
        val file = _uiState.value.activeFile ?: return
        scope.launch(ioDispatcher) {
            onPersistFile(file.path, file.content)
            markFileSaved(file.path)
        }
    }

    private fun markFileSaved(path: String) {
        val state = _uiState.value
        val updated = state.openFiles.map { if (it.path == path) it.copy(isModified = false) else it }
        _uiState.value = state.copy(openFiles = updated)
    }

    /**
     * Replaces full text programmatically (e.g. applying AI diff or loading file).
     */
    fun updateCode(newText: String) {
        val current = _uiState.value.activeFile?.textFieldValue
        val newCursor = newText.length
        onTextFieldValueChange(
            TextFieldValue(
                text = newText,
                selection = TextRange(newCursor),
                composition = current?.composition
            )
        )
    }

    /**
     * Inserts a programming shortcut at the EXACT current cursor/selection of the latest state.
     * Supports smart paired insertion, wrapping selected text, Tab/Indent/Dedent.
     */
    fun insertShortcut(symbol: String) {
        val state = _uiState.value
        val currentFile = state.activeFile ?: return
        val tfv = currentFile.textFieldValue
        val text = tfv.text
        val selStart = tfv.selection.min.coerceIn(0, text.length)
        val selEnd = tfv.selection.max.coerceIn(0, text.length)
        val hasSelection = selEnd > selStart
        val indentUnit = " ".repeat(state.indentSize)

        when (symbol) {
            "Tab", "Indent" -> {
                if (hasSelection) {
                    val (updatedText, newRange) = indentSelectedLines(text, selStart, selEnd, indentUnit)
                    commitEdit(TextFieldValue(updatedText, newRange))
                } else {
                    val updated = text.substring(0, selStart) + indentUnit + text.substring(selEnd)
                    val newPos = selStart + indentUnit.length
                    commitEdit(TextFieldValue(updated, TextRange(newPos)))
                }
            }
            "Dedent" -> {
                val (updatedText, newRange) = dedentLines(text, selStart, selEnd, state.indentSize)
                commitEdit(TextFieldValue(updatedText, newRange))
            }
            "(", "[", "{", "\"", "'" -> {
                val closing = when (symbol) {
                    "(" -> ")"
                    "[" -> "]"
                    "{" -> "}"
                    "\"" -> "\""
                    "'" -> "'"
                    else -> ""
                }
                if (state.autoPairEnabled && closing.isNotEmpty()) {
                    if (hasSelection) {
                        val selected = text.substring(selStart, selEnd)
                        val wrapped = "$symbol$selected$closing"
                        val updated = text.substring(0, selStart) + wrapped + text.substring(selEnd)
                        commitEdit(TextFieldValue(updated, TextRange(selStart + 1, selEnd + 1)))
                    } else {
                        val updated = text.substring(0, selStart) + symbol + closing + text.substring(selEnd)
                        commitEdit(TextFieldValue(updated, TextRange(selStart + 1)))
                    }
                } else {
                    val updated = text.substring(0, selStart) + symbol + text.substring(selEnd)
                    commitEdit(TextFieldValue(updated, TextRange(selStart + symbol.length)))
                }
            }
            else -> {
                val updated = text.substring(0, selStart) + symbol + text.substring(selEnd)
                val newPos = selStart + symbol.length
                commitEdit(TextFieldValue(updated, TextRange(newPos)))
            }
        }
    }

    fun toggleAutoPair() {
        val next = !_uiState.value.autoPairEnabled
        _uiState.value = _uiState.value.copy(autoPairEnabled = next)
        scope.launch(ioDispatcher) { onPersistAutoPair(next) }
    }

    fun updateSearchQuery(query: String) {
        _uiState.value = _uiState.value.copy(searchQuery = query)
    }

    fun updateReplaceQuery(query: String) {
        _uiState.value = _uiState.value.copy(replaceQuery = query)
    }

    fun replaceNext() {
        val state = _uiState.value
        val query = state.searchQuery
        if (query.isEmpty()) return
        val tfv = state.activeFile?.textFieldValue ?: return
        val startFrom = tfv.selection.max.coerceIn(0, tfv.text.length)
        var matchIdx = tfv.text.indexOf(query, startFrom)
        if (matchIdx == -1 && startFrom > 0) {
            matchIdx = tfv.text.indexOf(query, 0)
        }
        if (matchIdx != -1) {
            val updated = tfv.text.substring(0, matchIdx) + state.replaceQuery + tfv.text.substring(matchIdx + query.length)
            val newCursor = matchIdx + state.replaceQuery.length
            commitEdit(TextFieldValue(updated, TextRange(newCursor)))
        }
    }

    private fun commitEdit(newTfv: TextFieldValue) {
        val state = _uiState.value
        val idx = state.activeFileIndex
        val currentFile = state.activeFile ?: return
        getHistory(currentFile.path).recordState(newTfv)
        val updatedFiles = state.openFiles.toMutableList()
        updatedFiles[idx] = currentFile.copy(textFieldValue = newTfv, isModified = true)
        _uiState.value = state.copy(openFiles = updatedFiles)
        scheduleAutosave(currentFile.path, newTfv.text)
    }

    fun canUndo(): Boolean {
        val path = _uiState.value.activeFile?.path ?: return false
        return getHistory(path).canUndo()
    }

    fun canRedo(): Boolean {
        val path = _uiState.value.activeFile?.path ?: return false
        return getHistory(path).canRedo()
    }

    fun undo() {
        val state = _uiState.value
        val idx = state.activeFileIndex
        val currentFile = state.activeFile ?: return
        val restored = getHistory(currentFile.path).undo() ?: return
        val updatedFiles = state.openFiles.toMutableList()
        updatedFiles[idx] = currentFile.copy(textFieldValue = restored, isModified = true)
        _uiState.value = state.copy(openFiles = updatedFiles)
        scheduleAutosave(currentFile.path, restored.text)
    }

    fun redo() {
        val state = _uiState.value
        val idx = state.activeFileIndex
        val currentFile = state.activeFile ?: return
        val redone = getHistory(currentFile.path).redo() ?: return
        val updatedFiles = state.openFiles.toMutableList()
        updatedFiles[idx] = currentFile.copy(textFieldValue = redone, isModified = true)
        _uiState.value = state.copy(openFiles = updatedFiles)
        scheduleAutosave(currentFile.path, redone.text)
    }

    private fun applyAutoIndentIfNewline(
        oldValue: TextFieldValue,
        newValue: TextFieldValue,
        indentSize: Int
    ): TextFieldValue {
        if (newValue.text.length != oldValue.text.length + 1) return newValue
        val cursor = newValue.selection.start
        if (!newValue.selection.collapsed || cursor <= 0 || cursor > newValue.text.length) return newValue
        if (newValue.text[cursor - 1] != '\n') return newValue

        // Find the line immediately before '\n'
        val lineStart = newValue.text.lastIndexOf('\n', cursor - 2) + 1
        val prevLine = newValue.text.substring(lineStart, cursor - 1)
        val leadingSpaces = prevLine.takeWhile { it == ' ' }.length
        val extraIndent = if (prevLine.trimEnd().endsWith(":")) indentSize else 0
        val indent = " ".repeat(leadingSpaces + extraIndent)
        if (indent.isEmpty()) return newValue

        val updatedText = newValue.text.substring(0, cursor) + indent + newValue.text.substring(cursor)
        return newValue.copy(
            text = updatedText,
            selection = TextRange(cursor + indent.length)
        )
    }

    private fun indentSelectedLines(
        text: String,
        selStart: Int,
        selEnd: Int,
        indentUnit: String
    ): Pair<String, TextRange> {
        val blockStart = text.lastIndexOf('\n', (selStart - 1).coerceAtLeast(0)) + 1
        val blockEnd = text.indexOf('\n', selEnd).let { if (it == -1) text.length else it }
        val block = text.substring(blockStart, blockEnd)
        val lines = block.split('\n')
        val indented = lines.joinToString("\n") { "$indentUnit$it" }
        val updated = text.substring(0, blockStart) + indented + text.substring(blockEnd)
        val addedTotal = lines.size * indentUnit.length
        return updated to TextRange(selStart + indentUnit.length, selEnd + addedTotal)
    }

    private fun dedentLines(
        text: String,
        selStart: Int,
        selEnd: Int,
        indentSize: Int
    ): Pair<String, TextRange> {
        val blockStart = text.lastIndexOf('\n', (selStart - 1).coerceAtLeast(0)) + 1
        val blockEnd = text.indexOf('\n', selEnd).let { if (it == -1) text.length else it }
        val block = text.substring(blockStart, blockEnd)
        val lines = block.split('\n')
        var firstLineRemoved = 0
        var totalRemoved = 0
        val dedented = lines.mapIndexed { idx, line ->
            val spaces = line.takeWhile { it == ' ' }.length.coerceAtMost(indentSize)
            if (idx == 0) firstLineRemoved = spaces
            totalRemoved += spaces
            line.drop(spaces)
        }.joinToString("\n")
        val updated = text.substring(0, blockStart) + dedented + text.substring(blockEnd)
        val newStart = (selStart - firstLineRemoved).coerceAtLeast(blockStart)
        val newEnd = (selEnd - totalRemoved).coerceAtLeast(newStart)
        return updated to TextRange(newStart, newEnd)
    }

    @Synchronized
    private fun appendTerminalEntry(type: TerminalEntryType, rawText: String) {
        if (rawText.isEmpty() && type != TerminalEntryType.STDIN) return
        val state = _uiState.value
        val currentEntries = state.terminalEntries.toMutableList()

        val canCoalesce = (type == TerminalEntryType.STDOUT || type == TerminalEntryType.STDERR) &&
            currentEntries.isNotEmpty() &&
            currentEntries.last().type == type &&
            !currentEntries.last().text.endsWith("\n")

        if (canCoalesce) {
            val last = currentEntries.last()
            currentEntries[currentEntries.lastIndex] = last.copy(text = last.text + rawText)
        } else {
            currentEntries.add(TerminalEntry(id = nextEntryId++, text = rawText, type = type))
        }

        val plainAddition = when (type) {
            TerminalEntryType.STDIN -> "» $rawText\n"
            TerminalEntryType.STDERR -> if (rawText.startsWith("stderr:")) rawText else rawText
            else -> rawText
        }

        _uiState.value = state.copy(
            terminalEntries = currentEntries,
            terminalOutput = state.terminalOutput + plainAddition
        )
    }

    fun runCode(workspaceDir: File) {
        val activeFile = _uiState.value.activeFile ?: return
        if (_uiState.value.isRunning) return
        flushPendingSave()

        val header = if (_uiState.value.terminalEntries.isNotEmpty()) {
            "\n> Running ${activeFile.name}...\n"
        } else {
            "> Running ${activeFile.name}...\n"
        }

        _uiState.value = _uiState.value.copy(
            isRunning = true,
            executionState = ExecutionLifecycleState.RUNNING,
            inputPrompt = "",
            exitCode = null
        )
        appendTerminalEntry(TerminalEntryType.SYSTEM, header)

        executionJob = scope.launch(ioDispatcher) {
            pythonExecutor.executeScript(activeFile.content, workspaceDir).collect { event ->
                when (event) {
                    is ExecutionEvent.Started -> {
                        _uiState.value = _uiState.value.copy(
                            executionState = ExecutionLifecycleState.RUNNING
                        )
                    }
                    is ExecutionEvent.OutputChunk -> {
                        val entryType = if (event.isError) TerminalEntryType.STDERR else TerminalEntryType.STDOUT
                        appendTerminalEntry(entryType, event.text)
                    }
                    is ExecutionEvent.StdOut -> {
                        appendTerminalEntry(TerminalEntryType.STDOUT, event.line + "\n")
                    }
                    is ExecutionEvent.StdErr -> {
                        appendTerminalEntry(TerminalEntryType.STDERR, event.line + "\n")
                    }
                    is ExecutionEvent.WaitingForInput -> {
                        _uiState.value = _uiState.value.copy(
                            executionState = ExecutionLifecycleState.WAITING_FOR_INPUT,
                            inputPrompt = event.prompt
                        )
                    }
                    is ExecutionEvent.Completed -> {
                        appendTerminalEntry(
                            TerminalEntryType.SYSTEM,
                            "\nProcess completed with exit code ${event.exitCode} (${event.durationMs}ms)\n"
                        )
                        val finalState = if (event.exitCode == 0) {
                            ExecutionLifecycleState.COMPLETED
                        } else {
                            ExecutionLifecycleState.ERROR
                        }
                        val out = _uiState.value.terminalOutput
                        _uiState.value = _uiState.value.copy(
                            isRunning = false,
                            executionState = finalState,
                            inputPrompt = "",
                            exitCode = event.exitCode
                        )
                        onPersistTerminal(activeFile.name, out, event.exitCode)
                    }
                    is ExecutionEvent.Timeout -> {
                        appendTerminalEntry(
                            TerminalEntryType.SYSTEM,
                            "\n[ERROR] Execution timed out after ${event.timeoutSeconds}s\n"
                        )
                        val out = _uiState.value.terminalOutput
                        _uiState.value = _uiState.value.copy(
                            isRunning = false,
                            executionState = ExecutionLifecycleState.ERROR,
                            inputPrompt = "",
                            exitCode = -1
                        )
                        onPersistTerminal(activeFile.name, out, -1)
                    }
                    is ExecutionEvent.Cancelled -> {
                        if (_uiState.value.executionState != ExecutionLifecycleState.STOPPED) {
                            appendTerminalEntry(
                                TerminalEntryType.SYSTEM,
                                "\n[STOPPED] Execution stopped by user.\n"
                            )
                        }
                        _uiState.value = _uiState.value.copy(
                            isRunning = false,
                            executionState = ExecutionLifecycleState.STOPPED,
                            inputPrompt = ""
                        )
                    }
                    is ExecutionEvent.Error -> {
                        appendTerminalEntry(
                            TerminalEntryType.SYSTEM,
                            "\n[SYSTEM ERROR] ${event.message}\n"
                        )
                        _uiState.value = _uiState.value.copy(
                            isRunning = false,
                            executionState = ExecutionLifecycleState.ERROR,
                            inputPrompt = "",
                            exitCode = -1
                        )
                    }
                }
            }
        }
    }

    fun submitTerminalInput(input: String) {
        val state = _uiState.value
        if (!state.isRunning) return
        appendTerminalEntry(TerminalEntryType.STDIN, input)
        _uiState.value = _uiState.value.copy(
            executionState = ExecutionLifecycleState.RUNNING,
            inputPrompt = ""
        )
        pythonExecutor.sendInput(input)
    }

    fun sendTerminalEof() {
        val state = _uiState.value
        if (!state.isRunning) return
        appendTerminalEntry(TerminalEntryType.SYSTEM, "\n[EOF] End of input sent.\n")
        _uiState.value = _uiState.value.copy(
            executionState = ExecutionLifecycleState.RUNNING,
            inputPrompt = ""
        )
        pythonExecutor.sendEof()
    }

    fun clearTerminal() {
        val isRunning = _uiState.value.isRunning
        _uiState.value = _uiState.value.copy(
            terminalEntries = emptyList(),
            terminalOutput = "",
            inputPrompt = if (isRunning) _uiState.value.inputPrompt else "",
            exitCode = if (isRunning) _uiState.value.exitCode else null,
            executionState = if (isRunning) _uiState.value.executionState else ExecutionLifecycleState.IDLE
        )
    }

    fun restartCode(workspaceDir: File) {
        if (_uiState.value.isRunning) {
            stopCode()
        }
        runCode(workspaceDir)
    }

    fun stopCode() {
        pythonExecutor.terminateActiveExecution()
        executionJob?.cancel()
        if (_uiState.value.isRunning) {
            appendTerminalEntry(TerminalEntryType.SYSTEM, "\n[STOPPED] Execution stopped by user.\n")
        }
        _uiState.value = _uiState.value.copy(
            isRunning = false,
            executionState = ExecutionLifecycleState.STOPPED,
            inputPrompt = ""
        )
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
