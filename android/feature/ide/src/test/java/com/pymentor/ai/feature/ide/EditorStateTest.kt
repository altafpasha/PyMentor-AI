package com.pymentor.ai.feature.ide

import androidx.compose.ui.text.TextRange
import androidx.compose.ui.text.input.TextFieldValue
import com.pymentor.ai.python.executor.ExecutionEvent
import com.pymentor.ai.python.executor.PythonExecutor
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.emptyFlow
import kotlinx.coroutines.test.TestScope
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import java.io.File

class EditorStateTest {

    private class NoOpExecutor : PythonExecutor {
        override fun executeScript(
            code: String,
            workspaceDir: File,
            timeoutSeconds: Long,
            isAiGenerated: Boolean,
            confirmedByUser: Boolean
        ): Flow<ExecutionEvent> = emptyFlow()

        override fun executeFile(file: File, workspaceDir: File, timeoutSeconds: Long): Flow<ExecutionEvent> = emptyFlow()
        override fun terminateActiveExecution() {}
    }

    private lateinit var viewModel: IdeViewModel

    @Before
    fun setup() {
        viewModel = IdeViewModel(NoOpExecutor(), TestScope())
    }

    @Test
    fun `test shortcut inserts on line 7 instead of appending to line 8`() {
        val sevenLines = "line1\nline2\nline3\nline4\nline5\nline6\nif x\nline8"
        val cursorAfterX = sevenLines.indexOf("if x") + 4
        viewModel.onTextFieldValueChange(TextFieldValue(sevenLines, TextRange(cursorAfterX)))

        viewModel.insertShortcut(":")

        val result = viewModel.uiState.value.activeFile!!.textFieldValue
        assertEquals("line1\nline2\nline3\nline4\nline5\nline6\nif x:\nline8", result.text)
        assertEquals(TextRange(cursorAfterX + 1), result.selection)
        assertEquals(7, viewModel.uiState.value.cursorLineNumber)
    }

    @Test
    fun `test insert at beginning, middle, end, and empty line`() {
        // Beginning
        viewModel.onTextFieldValueChange(TextFieldValue("hello", TextRange(0)))
        viewModel.insertShortcut("#")
        assertEquals("#hello", viewModel.uiState.value.activeFile!!.content)
        assertEquals(TextRange(1), viewModel.uiState.value.activeFile!!.textFieldValue.selection)

        // Middle
        viewModel.onTextFieldValueChange(TextFieldValue("ab", TextRange(1)))
        viewModel.insertShortcut("=")
        assertEquals("a=b", viewModel.uiState.value.activeFile!!.content)
        assertEquals(TextRange(2), viewModel.uiState.value.activeFile!!.textFieldValue.selection)

        // End
        viewModel.onTextFieldValueChange(TextFieldValue("x", TextRange(1)))
        viewModel.insertShortcut(":")
        assertEquals("x:", viewModel.uiState.value.activeFile!!.content)

        // Empty line
        viewModel.onTextFieldValueChange(TextFieldValue("a\n\nb", TextRange(2)))
        viewModel.insertShortcut("Tab")
        assertEquals("a\n    \nb", viewModel.uiState.value.activeFile!!.content)
        assertEquals(TextRange(6), viewModel.uiState.value.activeFile!!.textFieldValue.selection)
    }

    @Test
    fun `test smart paired insertion places cursor inside`() {
        viewModel.onTextFieldValueChange(TextFieldValue("print", TextRange(5)))
        viewModel.insertShortcut("(")

        var tfv = viewModel.uiState.value.activeFile!!.textFieldValue
        assertEquals("print()", tfv.text)
        assertEquals(TextRange(6), tfv.selection)

        // Consecutive paired quote inside parens
        viewModel.insertShortcut("\"")
        tfv = viewModel.uiState.value.activeFile!!.textFieldValue
        assertEquals("print(\"\")", tfv.text)
        assertEquals(TextRange(7), tfv.selection)
    }

    @Test
    fun `test brackets, braces, and single quotes pairing`() {
        viewModel.onTextFieldValueChange(TextFieldValue("", TextRange(0)))
        viewModel.insertShortcut("[")
        assertEquals("[]", viewModel.uiState.value.activeFile!!.content)
        assertEquals(TextRange(1), viewModel.uiState.value.activeFile!!.textFieldValue.selection)

        viewModel.onTextFieldValueChange(TextFieldValue("", TextRange(0)))
        viewModel.insertShortcut("{")
        assertEquals("{}", viewModel.uiState.value.activeFile!!.content)
        assertEquals(TextRange(1), viewModel.uiState.value.activeFile!!.textFieldValue.selection)

        viewModel.onTextFieldValueChange(TextFieldValue("", TextRange(0)))
        viewModel.insertShortcut("'")
        assertEquals("''", viewModel.uiState.value.activeFile!!.content)
        assertEquals(TextRange(1), viewModel.uiState.value.activeFile!!.textFieldValue.selection)
    }

    @Test
    fun `test autoPair disabled inserts single character`() {
        viewModel.toggleAutoPair()
        assertFalse(viewModel.uiState.value.autoPairEnabled)
        viewModel.onTextFieldValueChange(TextFieldValue("print", TextRange(5)))
        viewModel.insertShortcut("(")
        assertEquals("print(", viewModel.uiState.value.activeFile!!.content)
        assertEquals(TextRange(6), viewModel.uiState.value.activeFile!!.textFieldValue.selection)
    }

    @Test
    fun `test selection replacement and paired wrapping`() {
        // Non-paired symbol replaces selection
        viewModel.onTextFieldValueChange(TextFieldValue("a + b", TextRange(2, 3)))
        viewModel.insertShortcut("*")
        assertEquals("a * b", viewModel.uiState.value.activeFile!!.content)
        assertEquals(TextRange(3), viewModel.uiState.value.activeFile!!.textFieldValue.selection)

        // Paired symbol wraps selection
        viewModel.onTextFieldValueChange(TextFieldValue("name", TextRange(0, 4)))
        viewModel.insertShortcut("\"")
        assertEquals("\"name\"", viewModel.uiState.value.activeFile!!.content)
        assertEquals(TextRange(1, 5), viewModel.uiState.value.activeFile!!.textFieldValue.selection)
    }

    @Test
    fun `test multi-line Tab indent and Dedent`() {
        val code = "a = 1\nb = 2"
        viewModel.onTextFieldValueChange(TextFieldValue(code, TextRange(0, code.length)))
        viewModel.insertShortcut("Tab")
        assertEquals("    a = 1\n    b = 2", viewModel.uiState.value.activeFile!!.content)

        viewModel.insertShortcut("Dedent")
        assertEquals("a = 1\nb = 2", viewModel.uiState.value.activeFile!!.content)
    }

    @Test
    fun `test auto-indentation on newline after colon`() {
        val before = TextFieldValue("if x:", TextRange(5))
        viewModel.onTextFieldValueChange(before)
        val afterEnter = TextFieldValue("if x:\n", TextRange(6))
        viewModel.onTextFieldValueChange(afterEnter)

        val tfv = viewModel.uiState.value.activeFile!!.textFieldValue
        assertEquals("if x:\n    ", tfv.text)
        assertEquals(TextRange(10), tfv.selection)
    }

    @Test
    fun `test undo and redo restore text and cursor`() {
        viewModel.onTextFieldValueChange(TextFieldValue("x = 1", TextRange(5)))
        viewModel.insertShortcut("+")
        assertEquals("x = 1+", viewModel.uiState.value.activeFile!!.content)
        assertTrue(viewModel.canUndo())

        viewModel.undo()
        assertEquals("x = 1", viewModel.uiState.value.activeFile!!.content)
        assertEquals(TextRange(5), viewModel.uiState.value.activeFile!!.textFieldValue.selection)
        assertTrue(viewModel.canRedo())

        viewModel.redo()
        assertEquals("x = 1+", viewModel.uiState.value.activeFile!!.content)
        assertEquals(TextRange(6), viewModel.uiState.value.activeFile!!.textFieldValue.selection)
    }
}
