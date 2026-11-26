# Phase 1 — Root Cause Investigation: Editor Shortcut Insertion Bug

## Symptom
When the user places the cursor on line 7 (or any line before the end of the file) in `MobileIdeScreen` and taps a programming shortcut on `PySymbolKeyboardBar` (such as `:`, `(`, `Tab`, `=`), the character is inserted on line 8 (the end of the file) instead of at the active cursor position.

## Root Cause Analysis

1. **Missing Cursor/Selection State in Single Source of Truth (`IdeUiState` / `OpenFile`):**
   - `OpenFile` only stored `content: String` and lacked `TextRange` selection / cursor offset and IME composition state.
   - `MobileIdeScreen` passed `value = codeText` (`String` overload) to `BasicTextField` instead of `TextFieldValue`.

2. **Blind Append in Shortcut Handler (`MobileIdeScreen.kt`):**
   - Because `TextFieldValue` was not tracked, `PySymbolKeyboardBar.onSymbolClick` executed:
     ```kotlin
     onCodeChange(codeText + addition)
     ```
   - This unconditionally appended every shortcut to the end of `codeText` (after the trailing newline, i.e. line 8), completely ignoring the user's cursor and selection range.

3. **Undo/Redo Stack Corruption (`IdeViewModel.kt`):**
   - `undo()` and `redo()` delegated to `updateCode(restored)`, which called `history.recordState(restored)`. That pushed the undone state back onto `undoStack` and cleared `redoStack`, breaking redo and failing to restore cursor position.

4. **Missing Focus Retention on Toolbar Tap:**
   - Tapping toolbar chips did not explicitly preserve/request `FocusRequester` on the `BasicTextField`.

## Resolution Architecture
- Promote `TextFieldValue` (text, `selection: TextRange`, `composition: TextRange?`) to be the **single authoritative state** inside `OpenFile` / `IdeViewModel`.
- Implement all editing operations (`insertShortcut`, `applyTextFieldChange`, `indent`/`dedent`, `autoIndentOnNewline`, `undo`, `redo`, `insertAtCursor`, `applyDiff`) directly in `IdeViewModel` against the latest `StateFlow` `TextFieldValue`.
- Store `TextFieldValue` snapshots in `EditorHistory` and bypass `recordState()` during `undo()`/`redo()`.
