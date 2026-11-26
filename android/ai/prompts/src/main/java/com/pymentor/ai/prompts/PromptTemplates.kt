package com.pymentor.ai.prompts

import kotlinx.serialization.Serializable

@Serializable
enum class TutorMode(val title: String, val badge: String, val promptDescription: String) {
    LEARN("Learn", "Tutor", "Teach Python step-by-step with simple explanations and examples."),
    EXPLAIN("Explain", "Explainer", "Explain selected Python code, built-in functions, or error messages."),
    DEBUG("Debug", "Debugger", "Find bugs, explain why they occur, and guide the user to fix them."),
    CODE("Code", "Coder", "Write clean, idiomatic Python code with clear comments."),
    REVIEW("Review", "Reviewer", "Review code for clarity, style (PEP 8), and efficiency."),
    HINT("Hint", "Hints", "Provide incremental hints without giving away the full solution immediately."),
    ASK("Ask", "Assistant", "General offline Python assistant.")
}

object PromptTemplates {

    private const val SYSTEM_BASE = """You are PyMentor AI, a patient, clear, and expert offline Python tutor running locally on the user's Android phone.
Never assume internet access or cloud services.
Keep explanations concise, friendly, and structured.
Format all Python code inside standard markdown code blocks with ```python.
"""

    fun buildPrompt(
        mode: TutorMode,
        userMessage: String,
        contextCode: String = "",
        hintLevel: Int = 1,
        chatHistory: List<Pair<String, String>> = emptyList()
    ): String {
        val modeInstruction = when (mode) {
            TutorMode.LEARN -> """[MODE: LEARN]
Break down the concept into 3 digestible parts:
1. What it is (simple analogy).
2. Code example.
3. How to use it."""

            TutorMode.EXPLAIN -> """[MODE: EXPLAIN]
Explain the following code or concept thoroughly but simply:
- Break down lines that may be confusing.
- Highlight standard library behavior."""

            TutorMode.DEBUG -> """[MODE: DEBUG]
Analyze the provided code and identify the bug or error:
1. State what went wrong.
2. Explain the root cause.
3. Show the corrected code with comments."""

            TutorMode.CODE -> """[MODE: CODE]
Generate clean, beginner-friendly Python code that satisfies the request.
Include type hints and docstrings."""

            TutorMode.REVIEW -> """[MODE: REVIEW]
Review the code for:
- Correctness and edge cases.
- PEP 8 readability and Pythonic idioms.
- Constructive suggestions for improvement."""

            TutorMode.HINT -> """[MODE: HINT (Level $hintLevel)]
${
    when (hintLevel) {
        1 -> "Give only a high-level conceptual hint. Do NOT show the solution code."
        2 -> "Give a more specific hint pointing to the exact Python function or construct needed, without full code."
        else -> "Show the structural skeleton or solution guidance with explanations."
    }
}"""

            TutorMode.ASK -> """[MODE: GENERAL ASSISTANT]
Answer the user's Python question directly and clearly."""
        }

        val historyBlock = if (chatHistory.isNotEmpty()) {
            buildString {
                append("\n--- Conversation Context ---\n")
                chatHistory.takeLast(4).forEach { (role, text) ->
                    append("$role: $text\n")
                }
            }
        } else ""

        val codeContextBlock = if (contextCode.isNotBlank()) {
            "\n--- User's Current Code Context ---\n```python\n$contextCode\n```\n"
        } else ""

        return """<|im_start|>system
$SYSTEM_BASE
$modeInstruction<|im_end|>
$historyBlock$codeContextBlock
<|im_start|>user
$userMessage<|im_end|>
<|im_start|>assistant
"""
    }
}
