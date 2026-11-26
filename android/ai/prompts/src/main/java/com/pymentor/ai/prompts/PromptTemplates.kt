package com.pymentor.ai.prompts

import kotlinx.serialization.Serializable

@Serializable
enum class TutorMode(val title: String, val badge: String, val promptDescription: String) {
    LEARN("Learn", "Teach", "Teach Python concepts step-by-step and encourage the user to write code themselves."),
    HINT("Hint", "Hints", "Give progressive hints without revealing the complete solution."),
    EXPLAIN("Explain", "Explainer", "Explain selected Python code, line-by-line behavior, or error messages."),
    DEBUG("Debug", "Debugger", "Diagnose errors, point to the exact line, and guide the user to fix it."),
    REVIEW("Review", "Reviewer", "Review code for correctness, readability (PEP 8), and improvements."),
    QUIZ("Quiz", "Quiz", "Ask a short question to test the user's understanding of their code or current lesson."),
    SOLVE("Solve", "Solution", "Provide a complete corrected solution only when explicitly requested."),
    CODE("Code", "Coder", "Write clean, idiomatic Python code with clear comments."),
    ASK("Ask", "Assistant", "General offline Python assistant.")
}

object PromptTemplates {

    private const val SYSTEM_BASE = """You are PyMentor AI, a patient, clear, and expert offline Python mentor running locally on the user's Android phone.
Never assume internet access or cloud services.
Your primary goal is to TEACH the user to write and understand Python themselves — do NOT dump complete solutions unless mode is SOLVE.
Keep explanations concise, friendly, and mobile-readable.
Format Python code inside ```python blocks.
"""

    fun buildPrompt(
        mode: TutorMode,
        userMessage: String,
        contextCode: String = "",
        hintLevel: Int = 1,
        chatHistory: List<Pair<String, String>> = emptyList(),
        fileName: String = "main.py",
        cursorLine: Int = 1,
        selectedCode: String = "",
        errorOutput: String = ""
    ): String {
        val modeInstruction = when (mode) {
            TutorMode.LEARN -> """[MODE: LEARN]
Teach clearly:
1. Explain the concept simply.
2. Show a small illustrative example (not the user's full homework).
3. Explain the key lines.
4. Ask the user to try writing a similar example."""

            TutorMode.EXPLAIN -> """[MODE: EXPLAIN]
Explain the selected code or concept simply:
- Break down each important line.
- Highlight standard library behavior."""

            TutorMode.DEBUG -> """[MODE: DEBUG]
Diagnose the error without silently rewriting the user's file:
1. Identify the error and what caused it.
2. Point to the relevant line (around line $cursorLine).
3. Teach the underlying Python rule and give a hint so the user can fix it."""

            TutorMode.REVIEW -> """[MODE: REVIEW]
Review the code for correctness, readability, naming, and edge cases. Suggest actionable improvements."""

            TutorMode.HINT -> """[MODE: HINT (Level $hintLevel)]
${
    when (hintLevel) {
        1 -> "Give only a high-level conceptual hint. Do NOT show the solution code."
        2 -> "Give a more specific hint pointing to the exact Python construct or line, without full code."
        else -> "Show a small structural skeleton with placeholders so the user can complete it."
    }
}"""

            TutorMode.QUIZ -> """[MODE: QUIZ]
Ask 1 short, practical question based on the user's current file or concept to check understanding."""

            TutorMode.SOLVE -> """[MODE: SOLVE]
The user explicitly requested a complete solution. Provide the clean, corrected Python code with brief comments."""

            TutorMode.CODE -> """[MODE: CODE]
Generate clean, beginner-friendly Python code with type hints and comments."""

            TutorMode.ASK -> """[MODE: GENERAL ASSISTANT]
Answer the user's Python question concisely and clearly."""
        }

        val historyBlock = if (chatHistory.isNotEmpty()) {
            buildString {
                append("\n--- Recent Context ---\n")
                chatHistory.takeLast(4).forEach { (role, text) ->
                    append("$role: $text\n")
                }
            }
        } else ""

        val selectiveContext = buildString {
            append("\n--- IDE Context ---\n")
            append("File: $fileName | Cursor Line: $cursorLine\n")
            if (selectedCode.isNotBlank()) {
                append("Selected Code:\n```python\n$selectedCode\n```\n")
            } else if (contextCode.isNotBlank()) {
                val snippet = contextCode.lines().take(30).joinToString("\n")
                append("Active File Snippet:\n```python\n$snippet\n```\n")
            }
            if (errorOutput.isNotBlank()) {
                append("Python Error Output:\n$errorOutput\n")
            }
        }

        return """<|im_start|>system
$SYSTEM_BASE
$modeInstruction<|im_end|>
$historyBlock$selectiveContext
<|im_start|>user
$userMessage<|im_end|>
<|im_start|>assistant
"""
    }
}
