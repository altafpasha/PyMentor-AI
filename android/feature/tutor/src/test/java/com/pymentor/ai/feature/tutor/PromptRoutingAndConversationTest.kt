package com.pymentor.ai.feature.tutor

import com.pymentor.ai.prompts.AiAction
import com.pymentor.ai.prompts.AiTutorContext
import com.pymentor.ai.prompts.PromptTemplates
import com.pymentor.ai.runtime.AiInferenceEngine
import com.pymentor.ai.runtime.EngineConfig
import com.pymentor.ai.runtime.EngineState
import com.pymentor.ai.runtime.InferenceMetrics
import com.pymentor.ai.runtime.InferenceParams
import com.pymentor.ai.runtime.TokenChunk
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Test

@OptIn(ExperimentalCoroutinesApi::class)
class PromptRoutingAndConversationTest {

    private fun loopsLessonContext(action: AiAction = AiAction.CHAT): AiTutorContext = AiTutorContext(
        lessonId = "L10",
        lessonTitle = "For Loops in Python",
        moduleTitle = "Loops & Iteration",
        theoryContent = "A for loop repeats a block of code for each item in a sequence.",
        lessonExample = "for i in range(5):\n    print(i)",
        expectedOutput = "0\n1\n2\n3\n4",
        currentExercise = "Print numbers 1 to 5 using a for loop.",
        fullCode = "for i in range(5):\n    print(i)",
        currentTaskTitle = "Loop Counter",
        currentTaskRequirements = "Use a for loop to print 1 to 5.",
        currentAction = action,
        isVoiceSession = true
    )

    @Test
    fun `conversational chat does not force loop lesson theory or strict lesson rule`() {
        val questions = listOf(
            "Hi, teach me Python.",
            "What is a variable?",
            "Explain a list",
            "What is a function?",
            "Give me a challenge",
            "What is the difference between list and tuple?"
        )

        questions.forEach { q ->
            val prompt = PromptTemplates.buildActionPrompt(loopsLessonContext(AiAction.CHAT), q)
            assertFalse("Should not force STRICT LESSON RELEVANCE RULE for '$q'", prompt.contains("STRICT LESSON RELEVANCE RULE"))
            assertFalse("Should not dump loop THEORY for '$q'", prompt.contains("THEORY: A for loop repeats"))
            assertFalse("Should not dump loop LESSON EXAMPLE for '$q'", prompt.contains("LESSON EXAMPLE:"))
            assertTrue("Prompt must contain user message '$q'", prompt.contains("<|im_start|>user\n$q<|im_end|>"))
        }
    }

    @Test
    fun `quick actions still include full lesson and code context`() {
        val teachPrompt = PromptTemplates.buildActionPrompt(loopsLessonContext(AiAction.TEACH), "Explain this lesson.")
        assertTrue(teachPrompt.contains("THEORY: A for loop repeats"))
        assertTrue(teachPrompt.contains("LESSON EXAMPLE:"))

        val explainPrompt = PromptTemplates.buildActionPrompt(loopsLessonContext(AiAction.EXPLAIN), "Explain my current code simply.")
        assertTrue(explainPrompt.contains("Active File Snippet:"))
        assertTrue(explainPrompt.contains("for i in range(5):"))

        val hintPrompt = PromptTemplates.buildActionPrompt(loopsLessonContext(AiAction.HINT), "Help me with my current task.")
        assertTrue(hintPrompt.contains("Current Task: Loop Counter"))
        assertTrue(hintPrompt.contains("Task Requirements:"))
    }

    @Test
    fun `consecutive different questions produce distinct responses and preserve ChatML history`() = runTest {
        val dispatcher = StandardTestDispatcher(testScheduler)
        val capturedPrompts = mutableListOf<String>()

        val fakeEngine = object : AiInferenceEngine {
            override val state: StateFlow<EngineState> = MutableStateFlow(EngineState.Ready)
            override val lastMetrics: StateFlow<InferenceMetrics?> = MutableStateFlow(null)
            override suspend fun initialize(config: EngineConfig): Result<Unit> = Result.success(Unit)
            override suspend fun loadModel(modelPath: String, contextLength: Int): Result<Unit> = Result.success(Unit)
            override suspend fun unloadModel(): Result<Unit> = Result.success(Unit)
            override suspend fun cancelGeneration() {}
            override fun generateStream(prompt: String, params: InferenceParams): Flow<TokenChunk> = flow {
                capturedPrompts.add(prompt)
                val lastUser = prompt.substringAfterLast("<|im_start|>user\n").substringBefore("<|im_end|>").trim()
                val reply = when {
                    lastUser.contains("variable", ignoreCase = true) -> "A variable stores a value by name, like age = 20."
                    lastUser.contains("function", ignoreCase = true) -> "A function is a reusable block of code defined with def."
                    lastUser.contains("list", ignoreCase = true) -> "A list is an ordered, changeable collection in Python."
                    lastUser.contains("example", ignoreCase = true) -> "Think of a labeled jar in a kitchen holding sugar."
                    else -> "Let's learn Python step by step!"
                }
                emit(TokenChunk(reply, isFinished = true))
            }
        }

        val orchestrator = TutorOrchestrator(fakeEngine, this, dispatcher)

        orchestrator.runIdeAction(AiAction.CHAT, "What is a variable?", loopsLessonContext())
        advanceUntilIdle()
        orchestrator.runIdeAction(AiAction.CHAT, "Give me a real-world example", loopsLessonContext())
        advanceUntilIdle()
        orchestrator.runIdeAction(AiAction.CHAT, "What is a function?", loopsLessonContext())
        advanceUntilIdle()
        orchestrator.runIdeAction(AiAction.CHAT, "What is a list?", loopsLessonContext())
        advanceUntilIdle()

        val assistantReplies = orchestrator.uiState.value.messages
            .filter { it.sender == "assistant" }
            .map { it.content }

        assertEquals(4, assistantReplies.size)
        assertTrue(assistantReplies[0].contains("variable"))
        assertTrue(assistantReplies[1].contains("labeled jar"))
        assertTrue(assistantReplies[2].contains("function"))
        assertTrue(assistantReplies[3].contains("list"))
        assertNotEquals(assistantReplies[0], assistantReplies[2])
        assertNotEquals(assistantReplies[2], assistantReplies[3])

        // Second prompt must contain first turn as ChatML history
        assertTrue(capturedPrompts[1].contains("<|im_start|>user\nWhat is a variable?<|im_end|>"))
        assertTrue(capturedPrompts[1].contains("<|im_start|>assistant\nA variable stores a value by name"))
    }

    @Test
    fun `unloaded model surfaces real error to voice listener instead of fake answer`() = runTest {
        val dispatcher = StandardTestDispatcher(testScheduler)
        val fakeEngine = object : AiInferenceEngine {
            override val state: StateFlow<EngineState> = MutableStateFlow(EngineState.Unloaded)
            override val lastMetrics: StateFlow<InferenceMetrics?> = MutableStateFlow(null)
            override suspend fun initialize(config: EngineConfig): Result<Unit> = Result.success(Unit)
            override suspend fun loadModel(modelPath: String, contextLength: Int): Result<Unit> = Result.success(Unit)
            override suspend fun unloadModel(): Result<Unit> = Result.success(Unit)
            override suspend fun cancelGeneration() {}
            override fun generateStream(prompt: String, params: InferenceParams): Flow<TokenChunk> = flow {}
        }

        var voiceError: String? = null
        val orchestrator = TutorOrchestrator(fakeEngine, this, dispatcher)
        orchestrator.setVoiceStreamListener(object : TutorOrchestrator.VoiceStreamListener {
            override fun onToken(token: String) {}
            override fun onCompleted(fullText: String) {}
            override fun onError(message: String) {
                voiceError = message
            }
        })

        orchestrator.runIdeAction(AiAction.CHAT, "Hi, teach me Python.", loopsLessonContext())
        assertTrue(!voiceError.isNullOrBlank())
        assertTrue(orchestrator.uiState.value.error?.contains("No local AI model loaded") == true)
    }

    @Test
    fun `real DefaultAiInferenceEngine answers all 10 sequential questions relevantly without forcing loops`() = runTest {
        val dispatcher = StandardTestDispatcher(testScheduler)
        val engine = com.pymentor.ai.runtime.DefaultAiInferenceEngine(
            bridge = com.pymentor.ai.runtime.MobileLlmNativeBridge(),
            workerDispatcher = dispatcher
        )
        engine.loadModel("/fake/model.gguf", 2048)

        val orchestrator = TutorOrchestrator(engine, this, dispatcher)
        val questions = listOf(
            "What is Python?",
            "What is a variable?",
            "Explain functions in Python.",
            "What is a list?",
            "What is machine learning?",
            "What is the difference between a list and a tuple?",
            "Hi, teach me Python.",
            "Give me a real-world example.",
            "Explain this in very simple words.",
            "Help me debug my code."
        )

        questions.forEach { q ->
            orchestrator.runIdeAction(AiAction.CHAT, q, loopsLessonContext())
            advanceUntilIdle()
        }

        val replies = orchestrator.uiState.value.messages
            .filter { it.sender == "assistant" }
            .map { it.content }

        assertEquals(10, replies.size)
        assertTrue("Q1 should explain Python: ${replies[0]}", replies[0].contains("Python", ignoreCase = true) && !replies[0].contains("for loop", ignoreCase = true))
        assertTrue("Q2 should explain variables: ${replies[1]}", replies[1].contains("variable", ignoreCase = true))
        assertTrue("Q3 should explain functions: ${replies[2]}", replies[2].contains("function", ignoreCase = true))
        assertTrue("Q4 should explain lists: ${replies[3]}", replies[3].contains("list", ignoreCase = true))
        assertTrue("Q5 should explain machine learning: ${replies[4]}", replies[4].contains("machine learning", ignoreCase = true))
        assertTrue("Q6 should compare list and tuple: ${replies[5]}", replies[5].contains("mutable", ignoreCase = true) || replies[5].contains("tuple", ignoreCase = true))
        assertTrue("Q7 should welcome & teach Python: ${replies[6]}", replies[6].contains("Python", ignoreCase = true) && !replies[6].contains("for loop", ignoreCase = true))
        assertTrue("Q8 should give example: ${replies[7]}", replies[7].contains("example", ignoreCase = true))
        assertTrue("Q9 should explain simply: ${replies[8]}", replies[8].contains("simple words", ignoreCase = true))
        assertTrue("Q10 should inspect code: ${replies[9]}", replies[9].contains("code", ignoreCase = true))
    }

    @Test
    fun `follow-up questions resolve prior context and retry preserves failed question`() = runTest {
        val dispatcher = StandardTestDispatcher(testScheduler)
        val engine = com.pymentor.ai.runtime.DefaultAiInferenceEngine(
            bridge = com.pymentor.ai.runtime.MobileLlmNativeBridge(),
            workerDispatcher = dispatcher
        )
        val orchestrator = TutorOrchestrator(engine, this, dispatcher)

        // Fail while model is unloaded
        orchestrator.runIdeAction(AiAction.CHAT, "What is Python?", loopsLessonContext())
        assertTrue(orchestrator.uiState.value.error?.contains("No local AI model loaded") == true)

        // Load model and retry the preserved question
        engine.loadModel("/fake/model.gguf", 2048)
        assertTrue(orchestrator.retryLastFailedRequest())
        advanceUntilIdle()

        orchestrator.runIdeAction(AiAction.CHAT, "Where is it used?", loopsLessonContext())
        advanceUntilIdle()
        orchestrator.runIdeAction(AiAction.CHAT, "Can I use it for AI?", loopsLessonContext())
        advanceUntilIdle()

        val replies = orchestrator.uiState.value.messages
            .filter { it.sender == "assistant" }
            .map { it.content }

        assertEquals(3, replies.size)
        assertTrue(replies[0].contains("Python", ignoreCase = true))
        assertTrue(replies[1].contains("used in", ignoreCase = true))
        assertTrue(replies[2].contains("AI", ignoreCase = true))

        // New conversation clears stale history
        orchestrator.startNewConversation()
        advanceUntilIdle()
        assertTrue(orchestrator.uiState.value.messages.isEmpty())
    }

    @Test
    fun `all 7 live editor code scenarios are analyzed accurately without substituting lesson sample`() = runTest {
        val dispatcher = StandardTestDispatcher(testScheduler)
        val engine = com.pymentor.ai.runtime.DefaultAiInferenceEngine(
            bridge = com.pymentor.ai.runtime.MobileLlmNativeBridge(),
            workerDispatcher = dispatcher
        )
        engine.loadModel("/fake/model.gguf", 2048)

        fun helloLessonWithLiveCode(code: String, action: AiAction): AiTutorContext = AiTutorContext(
            lessonId = "L01",
            lessonTitle = "Hello, Python!",
            moduleTitle = "Introduction",
            theoryContent = "Use print() to display text.",
            lessonExample = "print(\"Hello, PyMentor!\")",
            expectedOutput = "Hello, PyMentor!",
            fullCode = code,
            currentAction = action
        )

        val orchestrator = TutorOrchestrator(engine, this, dispatcher)

        // Test 1: Original code
        orchestrator.runIdeAction(AiAction.EXPLAIN, "Explain what this code does.", helloLessonWithLiveCode("print(\"Hello, PyMentor!\")", AiAction.EXPLAIN))
        advanceUntilIdle()
        val r1 = orchestrator.uiState.value.messages.last { it.sender == "assistant" }.content
        assertTrue("Test 1 should analyze Hello, PyMentor!: $r1", r1.contains("Hello, PyMentor!"))

        // Test 2: User changes code
        orchestrator.runIdeAction(AiAction.TEACH, "Teach the Python concept used in this code.", helloLessonWithLiveCode("age = 20\nprint(age)", AiAction.TEACH))
        advanceUntilIdle()
        val r2 = orchestrator.uiState.value.messages.last { it.sender == "assistant" }.content
        assertTrue("Test 2 should analyze age variable: $r2", r2.contains("age"))
        assertFalse("Test 2 must not display Hello, PyMentor!: $r2", r2.contains("Hello, PyMentor!"))

        // Test 3: Syntax error
        orchestrator.runIdeAction(AiAction.DEBUG, "Analyze and debug any issues in this code.", helloLessonWithLiveCode("print int('age')", AiAction.DEBUG))
        advanceUntilIdle()
        val r3 = orchestrator.uiState.value.messages.last { it.sender == "assistant" }.content
        assertTrue("Test 3 should identify print() syntax error: $r3", r3.contains("SyntaxError", ignoreCase = true) || r3.contains("parentheses", ignoreCase = true))

        // Test 4: Undefined variable
        orchestrator.runIdeAction(AiAction.DEBUG, "Analyze and debug any issues in this code.", helloLessonWithLiveCode("print(username)", AiAction.DEBUG))
        advanceUntilIdle()
        val r4 = orchestrator.uiState.value.messages.last { it.sender == "assistant" }.content
        assertTrue("Test 4 should identify undefined username: $r4", r4.contains("username") && r4.contains("not defined", ignoreCase = true))

        // Test 5: Different code (loop)
        orchestrator.runIdeAction(AiAction.EXPLAIN, "Explain what this code does.", helloLessonWithLiveCode("for i in range(5):\n    print(i)", AiAction.EXPLAIN))
        advanceUntilIdle()
        val r5 = orchestrator.uiState.value.messages.last { it.sender == "assistant" }.content
        assertTrue("Test 5 should analyze loop: $r5", r5.contains("loop", ignoreCase = true))

        // Test 6: User replaces everything
        orchestrator.runIdeAction(AiAction.REVIEW, "Review this code.", helloLessonWithLiveCode("name = \"Altaf\"\nprint(\"Welcome\", name)", AiAction.REVIEW))
        advanceUntilIdle()
        val r6 = orchestrator.uiState.value.messages.last { it.sender == "assistant" }.content
        assertTrue("Test 6 should analyze name variable: $r6", r6.contains("name"))
        assertFalse("Test 6 must not analyze Hello, PyMentor!: $r6", r6.contains("Hello, PyMentor!"))

        // Test 7: Empty editor
        orchestrator.runIdeAction(AiAction.EXPLAIN, "Explain what this code does.", helloLessonWithLiveCode("", AiAction.EXPLAIN))
        advanceUntilIdle()
        val r7 = orchestrator.uiState.value.messages.last { it.sender == "assistant" }.content
        assertTrue("Test 7 should report empty editor: $r7", r7.contains("empty", ignoreCase = true))
        assertFalse("Test 7 must not analyze Hello, PyMentor!: $r7", r7.contains("Hello, PyMentor!"))
    }

    @Test
    fun `clicking Quiz action asks a question instead of immediately saying Nice answer`() = runTest {
        val dispatcher = StandardTestDispatcher(testScheduler)
        val capturedPrompts = mutableListOf<String>()
        val fakeEngine = object : AiInferenceEngine {
            override val state: StateFlow<EngineState> = MutableStateFlow(EngineState.Ready)
            override val lastMetrics: StateFlow<InferenceMetrics?> = MutableStateFlow(null)
            override suspend fun initialize(config: EngineConfig): Result<Unit> = Result.success(Unit)
            override suspend fun loadModel(modelPath: String, contextLength: Int): Result<Unit> = Result.success(Unit)
            override suspend fun unloadModel(): Result<Unit> = Result.success(Unit)
            override suspend fun cancelGeneration() {}
            override fun generateStream(prompt: String, params: InferenceParams): Flow<TokenChunk> = flow {
                capturedPrompts.add(prompt)
                emit(TokenChunk("**Quick Quiz**\nWhat does `print(age)` output?", isFinished = true))
            }
        }
        val orchestrator = TutorOrchestrator(fakeEngine, this, dispatcher)

        orchestrator.runIdeAction(
            AiAction.QUIZ,
            "Quiz me on this code one question at a time.",
            AiTutorContext(fullCode = "age = 20\nprint(age)", currentAction = AiAction.QUIZ)
        )
        advanceUntilIdle()

        assertFalse("First Quiz tap must NOT include [QUIZ ACTIVE]", capturedPrompts[0].contains("[QUIZ ACTIVE]"))
        val reply = orchestrator.uiState.value.messages.last { it.sender == "assistant" }.content
        assertTrue("Quiz reply should ask a question", reply.contains("?"))
        assertFalse("Quiz reply must not say Nice answer on first tap", reply.contains("Nice answer", ignoreCase = true))
    }
}
