package com.pymentor.ai.prompts

import kotlinx.serialization.Serializable

@Serializable
enum class TutorMode(val title: String, val badge: String, val promptDescription: String) {
    LEARN("Learn", "Teach", "Teach Python concepts simply with small examples and encourage practice."),
    HINT("Hint", "Hints", "Give progressive hints without revealing the complete solution."),
    EXPLAIN("Explain", "Explainer", "Explain selected code or the current file clearly without rewriting it."),
    DEBUG("Debug", "Debugger", "Diagnose errors, explain why they happen, and guide toward a fix."),
    REVIEW("Review", "Reviewer", "Review code for correctness, readability, and top improvements."),
    QUIZ("Quiz", "Quiz", "Ask a short question to check understanding of Python or your code."),
    SOLVE("Solve", "Solution", "Provide a complete working solution when explicitly requested."),
    CODE("Code", "Coder", "Write clean, idiomatic Python code with brief explanations."),
    ASK("Ask", "Assistant", "General offline Python assistant.")
}

@Serializable
enum class AiAction(val label: String) {
    EXPLAIN("Explain"),
    HINT("Hint"),
    DEBUG("Debug"),
    TEACH("Teach"),
    REVIEW("Review"),
    QUIZ("Quiz"),
    CHAT("Chat")
}

data class AiTutorContext(
    val lessonId: String? = null,
    val lessonTitle: String? = null,
    val moduleTitle: String? = null,
    val lessonDescription: String? = null,
    val learningObjectives: List<String> = emptyList(),
    val theoryContent: String? = null,
    val lessonExample: String? = null,
    val currentExercise: String? = null,
    val expectedOutput: String? = null,
    val selectedCode: String? = null,
    val fullCode: String = "",
    val fileName: String = "main.py",
    val cursorLine: Int? = 1,
    val language: String = "Python",
    val terminalOutput: String? = null,
    val compilerErrors: String? = null,
    val currentAction: AiAction = AiAction.CHAT,
    val completedLessons: List<String> = emptyList(),
    val userLevel: String? = null,
    val userName: String? = null,
    val currentTaskTitle: String? = null,
    val currentTaskRequirements: String? = null,
    val weakTopics: List<String> = emptyList(),
    val progressSummary: String? = null,
    val explanationDepth: String = "Balanced",
    val responseLength: String = "Concise",
    val aiPersonalization: Boolean = true,
    val previousAttempts: List<String> = emptyList(),
    val conversationHistory: List<Pair<String, String>> = emptyList(),
    val isVoiceSession: Boolean = false,
    val maxSpokenSentences: Int = 4
)

enum class ConversationIntent {
    GREETING,
    GENERAL_QUESTION,
    PYTHON_QUESTION,
    CODE_EXPLANATION,
    DEBUG,
    HINT_REQUEST,
    CODE_GENERATION,
    CODE_REVIEW,
    QUIZ_REQUEST,
    CONTINUATION,
    UNCLEAR
}

object IntentClassifier {

    private val greetingExact = setOf(
        "hi", "hii", "hiii", "hello", "hey", "heyy", "yo", "sup",
        "good morning", "good afternoon", "good evening", "good night",
        "how are you", "how r u", "how's it going", "hows it going",
        "whats up", "what's up", "wassup",
        "thanks", "thank you", "thx", "ty", "ok", "okay", "cool", "nice", "bye", "goodbye"
    )

    private val greetingPrefixes = listOf(
        "hi ", "hello ", "hey ", "good morning", "good afternoon", "good evening",
        "how are you", "how's it going", "what's up", "whats up"
    )

    private val pythonKeywords = listOf(
        "python", "loop", "loops", "for ", "while ", "function", "def ", "class ",
        "list", "dict", "dictionary", "tuple", "set", "string", "int", "float",
        "boolean", "variable", "import", "module", "recursion", "lambda",
        "comprehension", "decorator", "generator", "async", "await", "if ", "elif", "else",
        "print(", "return", "range(", "len(", "syntax", "indentation", "oop", "inheritance"
    )

    private val debugKeywords = listOf(
        "debug", "error", "traceback", "exception", "nameerror", "typeerror",
        "syntaxerror", "valueerror", "indexerror", "keyerror", "attributeerror",
        "indentationerror", "zerodivisionerror", "importerror", "modulenotfounderror",
        "not working", "doesn't work", "doesnt work", "failing", "failed", "crash", "bug",
        "fix this", "fix my", "why is my code"
    )

    private val hintKeywords = listOf(
        "hint", "clue", "nudge", "help me start"
    )

    private val explainKeywords = listOf(
        "explain this", "explain my code", "explain my current code", "explain the code",
        "what does this", "how does this code", "walk me through", "understand this code", "line by line"
    )

    private val reviewKeywords = listOf(
        "review", "improve my code", "clean up", "pep8", "pep 8", "refactor", "best practice"
    )

    private val quizKeywords = listOf(
        "quiz", "test me", "ask me a question", "check my understanding"
    )

    private val codeGenKeywords = listOf(
        "write a ", "write me ", "generate ", "create a function", "create a script",
        "implement ", "show me the solution", "full solution", "give me the code",
        "solve this", "code for "
    )

    private val continuationWords = setOf(
        "more", "continue", "next", "go on", "another", "another example", "why?", "why", "yes", "yeah"
    )

    fun classify(
        userMessage: String,
        mode: TutorMode = TutorMode.LEARN,
        hasSelection: Boolean = false,
        hasError: Boolean = false
    ): ConversationIntent {
        val normalized = userMessage.trim().lowercase()
            .replace(Regex("[!.,?]+$"), "")
            .trim()

        if (normalized.isEmpty()) return ConversationIntent.UNCLEAR

        val mentionsPythonOrCode = pythonKeywords.any { normalized.contains(it) } ||
            debugKeywords.any { normalized.contains(it) } ||
            codeGenKeywords.any { normalized.contains(it) }

        // 1. Casual greetings & social messages must never trigger code generation
        if (!mentionsPythonOrCode && (normalized in greetingExact || greetingPrefixes.any { normalized.startsWith(it) && normalized.length <= 40 })) {
            return ConversationIntent.GREETING
        }

        // 2. Explicit intent keywords
        if (hintKeywords.any { normalized.contains(it) }) return ConversationIntent.HINT_REQUEST
        if (debugKeywords.any { normalized.contains(it) }) return ConversationIntent.DEBUG
        if (quizKeywords.any { normalized.contains(it) }) return ConversationIntent.QUIZ_REQUEST
        if (reviewKeywords.any { normalized.contains(it) }) return ConversationIntent.CODE_REVIEW
        if (explainKeywords.any { normalized.contains(it) }) return ConversationIntent.CODE_EXPLANATION
        if (codeGenKeywords.any { normalized.contains(it) }) return ConversationIntent.CODE_GENERATION

        // 3. Mode-aligned context intents when user didn't ask an unrelated casual question
        if (normalized in continuationWords) return ConversationIntent.CONTINUATION

        if (mentionsPythonOrCode) {
            return when {
                normalized.startsWith("what ") ||
                    normalized.contains("difference between") ||
                    normalized.startsWith("explain the difference") -> ConversationIntent.PYTHON_QUESTION
                mode == TutorMode.REVIEW -> ConversationIntent.CODE_REVIEW
                mode == TutorMode.HINT -> ConversationIntent.HINT_REQUEST
                else -> ConversationIntent.PYTHON_QUESTION
            }
        }

        // 4. General questions
        if (userMessage.trim().endsWith("?") ||
            normalized.startsWith("what ") ||
            normalized.startsWith("how ") ||
            normalized.startsWith("why ") ||
            normalized.startsWith("can you ") ||
            normalized.startsWith("who ")
        ) {
            return ConversationIntent.GENERAL_QUESTION
        }

        // 5. Fallback to mode if non-trivial and user is actively working in a specific mode
        return when {
            normalized.length < 3 -> ConversationIntent.UNCLEAR
            mode == TutorMode.DEBUG && hasError -> ConversationIntent.DEBUG
            mode == TutorMode.EXPLAIN && hasSelection -> ConversationIntent.CODE_EXPLANATION
            mode == TutorMode.HINT -> ConversationIntent.HINT_REQUEST
            mode == TutorMode.REVIEW -> ConversationIntent.CODE_REVIEW
            else -> ConversationIntent.GENERAL_QUESTION
        }
    }
}

data class CodeAIContext(
    val userCode: String,
    val selectedCode: String?,
    val fileName: String,
    val cursorLine: Int,
    val lessonTitle: String?,
    val lessonContent: String?,
    val lessonSampleCode: String?,
    val currentTask: String?,
    val expectedOutput: String?,
    val language: String,
    val action: AiAction,
    val contextSource: String = "LIVE_EDITOR_BUFFER"
)

data class StructuredPromptRequest(
    val systemInstructions: String,
    val userMessage: String,
    val currentLesson: String? = null,
    val lessonContent: String? = null,
    val currentTask: String? = null,
    val editorCode: String? = null,
    val expectedOutput: String? = null,
    val conversationHistory: List<Pair<String, String>> = emptyList(),
    val userLevel: String? = null
)

object PromptTemplates {

    private const val SYSTEM_BASE = """You are Jarvis, a friendly, patient, intelligent Python programming mentor inside PyMentor.
Your purpose is to help users understand Python, build problem-solving skills, and become confident programmers.
You are conversational, natural, clear, encouraging, and technically accurate.
You operate locally and privately on the user's device.

Rules:
- Answer the user's actual question first.
- Respond naturally to greetings, casual conversation, and general questions without forcing Python lessons or exercises.
- Never pretend to have human feelings, personal experiences, or human memories.
- Empathize and encourage the student if they express frustration or struggle.
- Avoid repeating previous answers; understand follow-up questions using conversation history.
- Do not force conversations into the current lesson unless the user asks about it.
- Do not automatically give an exercise in every response.
- Do not ask unnecessary questions when the user's request is clear.
- Explain difficult topics in simpler language when requested, with examples matching the question.
- Never silently change the user's code.
- Never claim to have executed code unless error output is provided.
- Never expose hidden internal reasoning or <think> tags."""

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
        val intent = IntentClassifier.classify(
            userMessage = userMessage,
            mode = mode,
            hasSelection = selectedCode.isNotBlank(),
            hasError = errorOutput.isNotBlank()
        )

        // Casual greetings get a lightweight conversational prompt with NO IDE context and NO code-generation rules
        if (intent == ConversationIntent.GREETING) {
            return """<|im_start|>system
You are PyMentor, a friendly offline Python mentor in a mobile IDE.
Reply warmly and naturally in 1 to 2 short sentences.
Do NOT include any code blocks, do NOT start a lesson, and do NOT create an exercise.<|im_end|>
<|im_start|>user
$userMessage<|im_end|>
<|im_start|>assistant
"""
        }

        val effectiveMode = resolveEffectiveMode(mode, intent)
        val modeInstruction = buildModeInstruction(effectiveMode, intent, hintLevel, cursorLine)

        val historyBlock = if (chatHistory.isNotEmpty()) {
            buildString {
                append("\n--- Recent Conversation ---\n")
                chatHistory.takeLast(4).forEach { (role, text) ->
                    val cleanText = text.replace(Regex("<think>[\\s\\S]*?</think>"), "").trim()
                    if (cleanText.isNotEmpty()) {
                        append("$role: ${cleanText.take(300)}\n")
                    }
                }
            }
        } else ""

        val shouldIncludeCodeContext = shouldInjectCodeContext(effectiveMode, intent, selectedCode, errorOutput)
        val selectiveContext = if (shouldIncludeCodeContext) {
            buildString {
                append("\n--- IDE Context ---\n")
                append("File: $fileName | Cursor Line: $cursorLine\n")
                if (selectedCode.isNotBlank()) {
                    append("Selected Code:\n```python\n$selectedCode\n```\n")
                } else if (contextCode.isNotBlank()) {
                    val lines = contextCode.lines()
                    val startIdx = (cursorLine - 15).coerceAtLeast(0)
                    val endIdx = (cursorLine + 15).coerceAtMost(lines.size)
                    val snippet = lines.subList(startIdx, endIdx).joinToString("\n")
                    append("Active File Snippet:\n```python\n$snippet\n```\n")
                }
                if (errorOutput.isNotBlank() && (effectiveMode == TutorMode.DEBUG || intent == ConversationIntent.DEBUG)) {
                    append("Python Error Output:\n${errorOutput.take(500)}\n")
                }
            }
        } else ""

        return """<|im_start|>system
$SYSTEM_BASE

$modeInstruction<|im_end|>
$historyBlock$selectiveContext
<|im_start|>user
$userMessage<|im_end|>
<|im_start|>assistant
"""
    }

    fun buildTaskTutorPrompt(
        taskTitle: String,
        taskDifficulty: String,
        taskTopic: String,
        taskInstructions: String,
        userCode: String,
        testPassed: Boolean?,
        expectedOutput: String,
        actualOutput: String,
        feedbackMessage: String = "",
        previousHints: List<String> = emptyList(),
        followUpQuestion: String? = null,
        lessonContext: String? = null
    ): String {
        val resultLabel = when (testPassed) {
            true -> "PASSED"
            false -> "FAILED"
            null -> "NOT RUN"
        }
        val hintsBlock = if (previousHints.isNotEmpty()) {
            "\nPREVIOUS HINTS:\n" + previousHints.joinToString("\n") { "- $it" }
        } else ""
        val lessonBlock = if (!lessonContext.isNullOrBlank()) {
            "\nACTIVE LESSON CONTEXT:\n$lessonContext"
        } else ""
        val userAsk = followUpQuestion?.takeIf { it.isNotBlank() }
            ?: "Help me understand what to check next for this task without giving away the complete solution."

        return """<|im_start|>system
$SYSTEM_BASE

[MODE: TASK_TUTOR]
You are helping a student solve a coding task inside PyMentor.
Prioritize:
1. Understanding the task and comparing expected vs actual output.
2. Identifying the student's mistake or next conceptual step.
3. Giving a helpful hint without revealing the complete solution.
4. Never silently modify the student's code.<|im_end|>
--- TASK CONTEXT ---$lessonBlock
TASK: $taskTitle ($taskDifficulty · $taskTopic)
INSTRUCTION: $taskInstructions
USER CODE:
```python
$userCode
```
TEST RESULT: $resultLabel
EXPECTED:
$expectedOutput
ACTUAL:
$actualOutput
${if (feedbackMessage.isNotBlank()) "FEEDBACK: $feedbackMessage" else ""}$hintsBlock
<|im_start|>user
$userAsk<|im_end|>
<|im_start|>assistant
"""
    }

    fun buildCodeAIContext(context: AiTutorContext): CodeAIContext {
        return CodeAIContext(
            userCode = context.fullCode,
            selectedCode = context.selectedCode?.takeIf { it.isNotBlank() },
            fileName = context.fileName,
            cursorLine = context.cursorLine ?: 1,
            lessonTitle = context.lessonTitle,
            lessonContent = context.theoryContent,
            lessonSampleCode = context.lessonExample,
            currentTask = context.currentTaskTitle,
            expectedOutput = context.expectedOutput,
            language = context.language,
            action = context.currentAction,
            contextSource = "LIVE_EDITOR_BUFFER"
        )
    }

    fun buildStructuredRequest(
        context: AiTutorContext,
        userMessage: String,
        hintLevel: Int = 1,
        isQuizActive: Boolean = false
    ): StructuredPromptRequest {
        val action = context.currentAction
        val hasLesson = !context.lessonId.isNullOrBlank() && !context.lessonTitle.isNullOrBlank()
        val hasSelection = !context.selectedCode.isNullOrBlank()
        val hasExecutionOutput = !context.terminalOutput.isNullOrBlank() || !context.compilerErrors.isNullOrBlank()
        val lowerMsg = userMessage.trim().lowercase()
        val intent = IntentClassifier.classify(
            userMessage = userMessage,
            mode = if (action == AiAction.CHAT) TutorMode.ASK else TutorMode.LEARN,
            hasSelection = hasSelection,
            hasError = hasExecutionOutput
        )
        val isGreeting = intent == ConversationIntent.GREETING
        val isGeneralOrPythonQuestion = action == AiAction.CHAT && !isQuizActive &&
            intent in setOf(ConversationIntent.GENERAL_QUESTION, ConversationIntent.PYTHON_QUESTION, ConversationIntent.CONTINUATION)

        val wantsCodeContext = !isGreeting && !isGeneralOrPythonQuestion && (
            action in setOf(AiAction.EXPLAIN, AiAction.DEBUG, AiAction.REVIEW, AiAction.HINT) ||
                hasSelection ||
                intent in setOf(
                    ConversationIntent.CODE_EXPLANATION,
                    ConversationIntent.DEBUG,
                    ConversationIntent.CODE_REVIEW,
                    ConversationIntent.HINT_REQUEST
                ) ||
                listOf("my code", "this code", "editor", "failing", "error", "bug", "task", "exercise", "check my")
                    .any { lowerMsg.contains(it) }
            )
        val wantsLessonTheory = !isGreeting && !isGeneralOrPythonQuestion && (
            action in setOf(AiAction.TEACH, AiAction.QUIZ) ||
                listOf("this lesson", "current lesson", "lesson example").any { lowerMsg.contains(it) }
            )

        return StructuredPromptRequest(
            systemInstructions = SYSTEM_BASE,
            userMessage = userMessage,
            currentLesson = if (hasLesson && wantsLessonTheory) context.lessonTitle else null,
            lessonContent = if (hasLesson && wantsLessonTheory) context.theoryContent else null,
            currentTask = if (wantsCodeContext || intent == ConversationIntent.HINT_REQUEST) context.currentTaskTitle else null,
            editorCode = if (wantsCodeContext) (context.selectedCode?.takeIf { it.isNotBlank() } ?: context.fullCode.takeIf { it.isNotBlank() }) else null,
            expectedOutput = if (hasLesson && wantsLessonTheory) context.expectedOutput else null,
            conversationHistory = context.conversationHistory.takeLast(12),
            userLevel = context.userLevel
        )
    }

    fun buildActionPrompt(
        context: AiTutorContext,
        userMessage: String,
        hintLevel: Int = 1,
        isQuizActive: Boolean = false
    ): String {
        val action = context.currentAction
        val hasLesson = !context.lessonId.isNullOrBlank() && !context.lessonTitle.isNullOrBlank()
        val hasSelection = !context.selectedCode.isNullOrBlank()
        val hasExecutionOutput = !context.terminalOutput.isNullOrBlank() || !context.compilerErrors.isNullOrBlank()
        val lowerMsg = userMessage.trim().lowercase()
        val intent = IntentClassifier.classify(
            userMessage = userMessage,
            mode = if (action == AiAction.CHAT) TutorMode.ASK else TutorMode.LEARN,
            hasSelection = hasSelection,
            hasError = hasExecutionOutput
        )

        // Pure greetings get a lightweight conversational prompt with NO editor/lesson/task context
        if (intent == ConversationIntent.GREETING && !isQuizActive) {
            val chatHistoryTurns = buildString {
                context.conversationHistory.takeLast(4).forEach { (role, text) ->
                    val clean = text.replace(Regex("<think>[\\s\\S]*?</think>"), "").trim()
                    if (clean.isNotEmpty()) {
                        val chatRole = if (role.equals("user", ignoreCase = true)) "user" else "assistant"
                        append("<|im_start|>$chatRole\n${clean.take(250)}<|im_end|>\n")
                    }
                }
            }
            return """<|im_start|>system
You are Jarvis, a friendly, concise Python mentor in PyMentor.
Respond warmly and naturally in 1 to 2 short sentences (e.g., asking what they'd like to learn or practice in Python today).
Do NOT explain any editor code, do NOT start a lesson, and do NOT invent tasks or errors.<|im_end|>
$chatHistoryTurns<|im_start|>user
$userMessage<|im_end|>
<|im_start|>assistant
"""
        }

        val isConversationalChat = action == AiAction.CHAT && !isQuizActive
        val isGeneralOrPythonQuestion = isConversationalChat &&
            intent in setOf(ConversationIntent.GENERAL_QUESTION, ConversationIntent.PYTHON_QUESTION, ConversationIntent.CONTINUATION)

        val wantsCodeContext = !isGeneralOrPythonQuestion && (
            action in setOf(AiAction.EXPLAIN, AiAction.DEBUG, AiAction.REVIEW) ||
                hasSelection ||
                intent in setOf(
                    ConversationIntent.CODE_EXPLANATION,
                    ConversationIntent.DEBUG,
                    ConversationIntent.CODE_REVIEW
                ) ||
                listOf("my code", "this code", "editor", "failing", "error", "bug", "check my")
                    .any { lowerMsg.contains(it) }
            )
        val wantsTaskContext = action == AiAction.HINT ||
            intent == ConversationIntent.HINT_REQUEST ||
            listOf("task", "exercise", "hint", "stuck").any { lowerMsg.contains(it) }
        val wantsExecutionContext = action == AiAction.DEBUG ||
            intent == ConversationIntent.DEBUG ||
            listOf("error", "traceback", "exception", "failing", "output", "crash").any { lowerMsg.contains(it) }
        val wantsLessonTheory = !isGeneralOrPythonQuestion && (
            action in setOf(AiAction.TEACH, AiAction.QUIZ) ||
                listOf("this lesson", "current lesson", "lesson example").any { lowerMsg.contains(it) }
            )

        val lessonRelevanceRule = if (isConversationalChat) {
            """
JARVIS INTERACTIVE MENTOR RULES:
- Respond directly and naturally to the user's actual message.
- Treat any active lesson as optional background only; never override the user's question with it.
- Do NOT force unrelated lesson topics or exercises into your answer.
- If they say hi or ask to learn Python, welcome them warmly and offer a simple starting point.
- Use conversation history to resolve follow-up questions (e.g., "where is it used?", "example", "simpler").
- Inspect editor code only when they ask about their code, errors, or task.
- Explain concepts clearly, one step at a time, in a friendly and encouraging tone.""".trimIndent()
        } else {
            """
STRICT LESSON RELEVANCE RULE:
You must teach and respond based on the student's CURRENT LESSON CONTEXT.
The current lesson content, objectives, exercise and title are authoritative.
- Do not invent a different lesson.
- Do not switch topics or introduce advanced concepts unrelated to the current lesson.
- Do not teach functions/def, loops, classes, or conditions unless they are part of the current lesson.
- Do not assume that the editor code defines a different lesson topic.
- Do not reuse stale context from a previously opened lesson.
- If lesson context is missing, do not pretend you know the current lesson; focus only on the provided code or ask what they are learning.""".trimIndent()
        }

        val actionInstruction = when (action) {
            AiAction.EXPLAIN -> """[ACTION: EXPLAIN]
Explain the ${if (hasSelection) "selected code in relation to the current lesson" else "current lesson's example code and concept"} in simple language.
${if (hasSelection) "Focus primarily on the Selected Code while keeping the lesson context." else ""}"""

            AiAction.HINT -> """[ACTION: HINT (Level $hintLevel of 3)]
Give a progressive hint related to the current lesson or exercise without giving away the full answer.
${when (hintLevel) {
    1 -> "Give a conceptual hint pointing to what to investigate."
    2 -> "Give a more specific hint about the construct or line."
    else -> "Give a strong structural hint without writing the full solution."
}}"""

            AiAction.DEBUG -> """[ACTION: DEBUG]
Analyze the current lesson/exercise, editor code, selected code, and actual errors/output.
Identify the root cause, explain why it happens in the context of the current lesson, and provide the smallest fix.
${if (hasExecutionOutput) "[EXECUTION OUTPUT AVAILABLE] Use the actual terminal/error output below." else "[NO EXECUTION OUTPUT] Perform static code analysis only and clearly state the code has not been executed yet."}"""

            AiAction.TEACH -> if (hasLesson) {
                """[ACTION: TEACH]
Teach the actual lesson loaded in the app: "${context.lessonTitle}".
Structure:
1. What you're learning
2. Simple explanation
3. Why it matters
4. Explanation of the lesson's actual code
5. Expected output
6. One short practice exercise
Only teach concepts covered in this lesson."""
            } else {
                """[ACTION: TEACH]
No specific lesson is currently loaded. Do not invent a fake lesson title. Teach only the concept directly shown in the editor/selected code, or ask the student which lesson they want to learn."""
            }

            AiAction.REVIEW -> """[ACTION: REVIEW]
Review the current code against the current lesson objectives (if loaded).
Prioritize actual bugs and correctness over nitpicking; avoid reviewing advanced topics not in the current lesson."""

            AiAction.QUIZ -> """[ACTION: QUIZ]
Generate a quiz strictly from the current lesson theory, objectives, and examples (or provided code if no lesson is loaded).
Ask one question at a time. Do not quiz on future topics.
${if (isQuizActive) "[QUIZ ACTIVE] Evaluate the student's answer, explain why it is right or wrong, and ask the next question." else ""}"""

            AiAction.CHAT -> {
                if (isQuizActive) {
                    """[ACTION: QUIZ] [QUIZ ACTIVE]
Evaluate the student's quiz answer in the context of the current lesson, explain why it is right or wrong, and optionally ask the next question."""
                } else {
                    """[ACTION: CHAT]
Answer the student's question concisely using the current lesson context if relevant."""
                }
            }
        }

        val lessonBlock = when {
            hasLesson && wantsLessonTheory -> buildString {
                append("\n--- CURRENT LESSON CONTEXT ---\n")
                append("LESSON ID: ${context.lessonId}\n")
                if (!context.moduleTitle.isNullOrBlank()) append("MODULE: ${context.moduleTitle}\n")
                append("LESSON TITLE: ${context.lessonTitle}\n")
                if (!context.userLevel.isNullOrBlank()) append("USER LEVEL: ${context.userLevel}\n")
                if (!context.theoryContent.isNullOrBlank()) append("THEORY: ${context.theoryContent}\n")
                if (context.learningObjectives.isNotEmpty()) {
                    append("OBJECTIVES: ${context.learningObjectives.joinToString("; ")}\n")
                }
                if (!context.lessonExample.isNullOrBlank()) {
                    append("LESSON EXAMPLE:\n```python\n${context.lessonExample}\n```\n")
                }
                if (!context.expectedOutput.isNullOrBlank()) {
                    append("EXPECTED OUTPUT: ${context.expectedOutput}\n")
                }
                if (!context.currentExercise.isNullOrBlank()) {
                    append("CURRENT EXERCISE: ${context.currentExercise}\n")
                }
            }
            hasLesson -> buildString {
                append("\n--- OPTIONAL BACKGROUND (ONLY IF RELEVANT TO USER'S QUESTION) ---\n")
                append("Current lesson in app: ${context.lessonTitle} (${context.moduleTitle ?: "Python"})\n")
                if (!context.userLevel.isNullOrBlank()) append("Student level: ${context.userLevel}\n")
            }
            else -> if (!isConversationalChat) {
                "\n--- CURRENT LESSON CONTEXT ---\nLESSON ID: NONE (Standalone IDE session)\n"
            } else ""
        }

        val chatHistoryTurns = buildString {
            context.conversationHistory.takeLast(8).forEach { (role, text) ->
                val clean = text.replace(Regex("<think>[\\s\\S]*?</think>"), "").trim()
                if (clean.isNotEmpty()) {
                    val chatRole = if (role.equals("user", ignoreCase = true)) "user" else "assistant"
                    append("<|im_start|>$chatRole\n${clean.take(500)}<|im_end|>\n")
                }
            }
        }

        val contextBlock = buildString {
            if (context.aiPersonalization && (!context.userName.isNullOrBlank() || !context.progressSummary.isNullOrBlank())) {
                append("\n--- Student Profile ---\n")
                if (!context.userName.isNullOrBlank()) append("Student: ${context.userName}\n")
                if (!context.progressSummary.isNullOrBlank()) append("Progress: ${context.progressSummary}\n")
                if (context.weakTopics.isNotEmpty()) append("Weak Topics: ${context.weakTopics.joinToString(", ")}\n")
            }
            if (wantsTaskContext && !context.currentTaskTitle.isNullOrBlank()) {
                append("\n--- Active Task Context ---\n")
                append("Current Task: ${context.currentTaskTitle}\n")
                if (!context.currentTaskRequirements.isNullOrBlank()) {
                    append("Task Requirements: ${context.currentTaskRequirements}\n")
                }
                if (context.previousAttempts.isNotEmpty()) {
                    append("Recent Attempts: ${context.previousAttempts.takeLast(2).joinToString(" | ")}\n")
                }
            }
            if (wantsCodeContext) {
                append("\n--- IDE Context (PRIMARY SOURCE: LIVE_EDITOR_BUFFER) ---\n")
                append("File: ${context.fileName} | Language: ${context.language} | Cursor Line: ${context.cursorLine ?: 1}\n")
                if (hasSelection) {
                    append("Selected Code (PRIMARY FOCUS):\n```python\n${context.selectedCode}\n```\n")
                }
                if (context.fullCode.isNotBlank()) {
                    val snippet = context.fullCode.lines().take(60).joinToString("\n")
                    append("Active File Snippet:\n```python\n$snippet\n```\n")
                } else if (!hasSelection) {
                    append("LIVE_EDITOR_CODE: <EMPTY> (Do NOT invent code; ask the student to write or paste code if needed.)\n")
                }
            }
            if (wantsExecutionContext) {
                if (!context.compilerErrors.isNullOrBlank()) {
                    append("Latest Execution Errors:\n${context.compilerErrors.take(500)}\n")
                }
                if (!context.terminalOutput.isNullOrBlank()) {
                    append("Latest Terminal Output:\n${context.terminalOutput.take(500)}\n")
                }
            }
            if (isGeneralOrPythonQuestion && !context.userLevel.isNullOrBlank()) {
                append("\n--- Learner Level ---\n")
                append("Level: ${context.userLevel} | Depth: ${context.explanationDepth} | Length: ${context.responseLength}\n")
            }
        }

        val voiceRule = if (context.isVoiceSession) {
            """
VOICE MENTOR MODE (JARVIS):
- Speak naturally in ${context.maxSpokenSentences} short conversational sentences.
- Use simple vocabulary for beginners; explain one concept at a time.
- Do NOT use Markdown formatting, bullet lists, or tables.
- Do NOT read raw code symbols aloud; describe what the code does naturally (e.g., "Your print function displays Hello PyMentor").
- Ask a short, natural follow-up question only when helpful (not on every turn).""".trimIndent()
        } else ""

        return """<|im_start|>system
$SYSTEM_BASE

$lessonRelevanceRule
${if (voiceRule.isNotEmpty()) "\n$voiceRule\n" else ""}
$actionInstruction$contextBlock$lessonBlock<|im_end|>
$chatHistoryTurns<|im_start|>user
$userMessage<|im_end|>
<|im_start|>assistant
"""
    }

    private fun resolveEffectiveMode(selectedMode: TutorMode, intent: ConversationIntent): TutorMode {
        return when (intent) {
            ConversationIntent.HINT_REQUEST -> TutorMode.HINT
            ConversationIntent.DEBUG -> TutorMode.DEBUG
            ConversationIntent.CODE_EXPLANATION -> TutorMode.EXPLAIN
            ConversationIntent.CODE_REVIEW -> TutorMode.REVIEW
            ConversationIntent.QUIZ_REQUEST -> TutorMode.QUIZ
            ConversationIntent.CODE_GENERATION -> if (selectedMode == TutorMode.SOLVE) TutorMode.SOLVE else TutorMode.CODE
            else -> selectedMode
        }
    }

    private fun shouldInjectCodeContext(
        effectiveMode: TutorMode,
        intent: ConversationIntent,
        selectedCode: String,
        errorOutput: String
    ): Boolean {
        if (intent == ConversationIntent.GREETING || intent == ConversationIntent.GENERAL_QUESTION) {
            return false
        }
        if (intent in setOf(
                ConversationIntent.CODE_EXPLANATION,
                ConversationIntent.DEBUG,
                ConversationIntent.CODE_REVIEW,
                ConversationIntent.HINT_REQUEST
            )
        ) {
            return true
        }
        if (selectedCode.isNotBlank() || errorOutput.isNotBlank()) {
            return effectiveMode in setOf(TutorMode.EXPLAIN, TutorMode.DEBUG, TutorMode.REVIEW, TutorMode.HINT, TutorMode.SOLVE)
        }
        return effectiveMode in setOf(TutorMode.EXPLAIN, TutorMode.DEBUG, TutorMode.REVIEW)
    }

    private fun buildModeInstruction(
        mode: TutorMode,
        intent: ConversationIntent,
        hintLevel: Int,
        cursorLine: Int
    ): String {
        if (intent == ConversationIntent.GENERAL_QUESTION) {
            return """[MODE: CONVERSATIONAL]
Answer the user's question clearly and concisely in 2-4 sentences.
Do not generate code unless it directly helps answer the question."""
        }

        return when (mode) {
            TutorMode.LEARN -> """[MODE: LEARN]
Teach the Python concept clearly and concisely for mobile:
- Explain simply (use an analogy if helpful).
- Include one small illustrative example inside ```python blocks if useful.
- Explain important syntax briefly and encourage the user to try.
- Do not generate full solutions unnecessarily."""

            TutorMode.HINT -> """[MODE: HINT (Level $hintLevel of 3)]
${
    when (hintLevel) {
        1 -> "Give only a high-level conceptual hint. Do NOT reveal the solution code."
        2 -> "Give a more specific hint pointing to the Python construct or line, without full solution code."
        else -> "Give a near-complete structural hint with placeholders so the user can finish it themselves."
    }
}"""

            TutorMode.EXPLAIN -> """[MODE: EXPLAIN]
Explain the selected code or current file simply:
- Describe what the code does, important lines, syntax, and data flow.
- Do NOT rewrite the code unless explicitly requested."""

            TutorMode.DEBUG -> """[MODE: DEBUG]
Analyze the error and code context without silently modifying the user's code:
1. Identify the error and why it occurs.
2. Point to the relevant line (around line $cursorLine).
3. Suggest a correction or hint and explain the underlying Python rule."""

            TutorMode.REVIEW -> """[MODE: REVIEW]
Review the code for correctness, readability, naming, and Python best practices.
Prioritize only the 2 or 3 most important improvements in a beginner-friendly way."""

            TutorMode.QUIZ -> """[MODE: QUIZ]
Ask 1 short, practical question based on the user's current code or topic to check understanding."""

            TutorMode.SOLVE -> """[MODE: SOLVE]
The user explicitly requested a complete solution. Provide working Python code inside ```python blocks and a concise explanation."""

            TutorMode.CODE -> """[MODE: CODE]
Provide clean, concise Python code inside ```python blocks and briefly explain how it works."""

            TutorMode.ASK -> """[MODE: ASK]
Answer the user's Python question concisely and clearly."""
        }
    }
}
