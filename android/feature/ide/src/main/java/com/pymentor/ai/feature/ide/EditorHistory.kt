package com.pymentor.ai.feature.ide

import androidx.compose.ui.text.input.TextFieldValue
import java.util.ArrayDeque

class EditorHistory(
    private val maxHistory: Int = 100
) {
    private val undoStack = ArrayDeque<TextFieldValue>()
    private val redoStack = ArrayDeque<TextFieldValue>()

    fun recordState(value: TextFieldValue) {
        val currentTop = undoStack.peek()
        if (currentTop == null || currentTop.text != value.text) {
            undoStack.push(value)
            if (undoStack.size > maxHistory) {
                undoStack.removeLast()
            }
            redoStack.clear()
        }
    }

    fun canUndo(): Boolean = undoStack.size > 1

    fun canRedo(): Boolean = redoStack.isNotEmpty()

    fun undo(): TextFieldValue? {
        if (!canUndo()) return null
        val current = undoStack.pop()
        redoStack.push(current)
        return undoStack.peek()
    }

    fun redo(): TextFieldValue? {
        if (!canRedo()) return null
        val state = redoStack.pop()
        undoStack.push(state)
        return state
    }
}
