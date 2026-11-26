package com.pymentor.ai.feature.ide

import java.util.ArrayDeque

class EditorHistory(
    private val maxHistory: Int = 50
) {
    private val undoStack = ArrayDeque<String>()
    private val redoStack = ArrayDeque<String>()

    fun recordState(text: String) {
        if (undoStack.isEmpty() || undoStack.peek() != text) {
            undoStack.push(text)
            if (undoStack.size > maxHistory) {
                undoStack.removeLast()
            }
            redoStack.clear()
        }
    }

    fun canUndo(): Boolean = undoStack.size > 1

    fun canRedo(): Boolean = redoStack.isNotEmpty()

    fun undo(currentText: String): String? {
        if (!canUndo()) return null
        val current = undoStack.pop()
        redoStack.push(current)
        return undoStack.peek()
    }

    fun redo(): String? {
        if (!canRedo()) return null
        val state = redoStack.pop()
        undoStack.push(state)
        return state
    }
}
