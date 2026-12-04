package com.pymentor.ai.feature.tutor

import com.pymentor.ai.prompts.AiAction
import com.pymentor.ai.prompts.AiTutorContext
import com.pymentor.ai.prompts.PromptTemplates
import com.pymentor.ai.prompts.TutorMode
import com.pymentor.ai.runtime.AiInferenceEngine
import com.pymentor.ai.runtime.EngineConfig
import com.pymentor.ai.runtime.EngineState
import com.pymentor.ai.runtime.InferenceMetrics
import com.pymentor.ai.runtime.InferenceParams
import com.pymentor.ai.runtime.TokenChunk
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class AiIntelligenceOverhaulTest {

    private class RecordingFakeEngine(
        initialState: EngineState = EngineState.Ready,
        private val tokenDelayMs: Long = 0L
    ) : AiInferenceEngine {
        private val _state = MutableStateFlow(initialState)
        override val state: StateFlow<EngineState> = _state.asStateFlow()
        private val _lastMetrics = MutableStateFlow<InferenceMetrics?>(null)
        override val lastMetrics: StateFlow<InferenceMetrics?> = _lastMetrics.asStateFlow()

        val recordedPrompts = mutableListOf<String>()
        var cancelledCount = 0

        override suspend fun initialize(config: EngineConfig): Result<Unit> = Result.success(Unit)
        override suspend fun loadModel(modelPath: String, contextLength: Int): Result<Unit> = Result.success(Unit)
        override suspend fun unloadModel(): Result<Unit> = Result.success(Unit)

        override fun generateStream(prompt: String, params: InferenceParams): Flow<TokenChunk> = flow {
            recordedPrompts.add(prompt)
            val idx = recordedPrompts.size
            if (tokenDelayMs > 0) delay(tokenDelayMs)
            emit(TokenChunk("Response #$idx ", isFinished = false))
            if (tokenDelayMs > 0) delay(tokenDelayMs)
            emit(TokenChunk("done.", isFinished = true))
        }

        override suspend fun cancelGeneration() {
            cancelledCount++
        }
    }

    private fun baseContext(
        code: String = "x = 10\nprint(x)",
        fileName: String = "main.py",
        error: String? = null,
        taskTitle: String? = "Sum Two Numbers",
        taskReq: String? = "Add a = 12 and b = 8 and print 20."
    ) = AiTutorContext(
        lessonId = "L01",
        lessonTitle = "1. What is Python",
        moduleTitle = "Python Fundamentals",
        theoryContent = "Python is a high-level language.",
        fullCode = code,
        fileName = fileName,
        compilerErrors = error,
        terminalOutput = error,
        currentTaskTitle = taskTitle,
        currentTaskRequirements = taskReq,
        userLevel = "Beginner"
    )

    @Test
    fun `1 user says Hi gets natural greeting without editor or lesson context even in LEARN mode`() = runBlocking {
        val engine = RecordingFakeEngine()
        val scope = CoroutineScope(SupervisorJob() + Dispatchers.Default)
        val orchestrator = TutorOrchestrator(engine, scope, ioDispatcher = Dispatchers.Default)
        orchestrator.setMode(TutorMode.LEARN)

        orchestrator.sendContextualMessage("Hi", baseContext())
        delay(80)

        val prompt = engine.recordedPrompts.single()
        assertFalse("Greeting must not inject editor code", prompt.contains("x = 10"))
        assertFalse("Greeting must not inject lesson theory", prompt.contains("STRICT LESSON RELEVANCE RULE"))
        assertFalse("Greeting must not inject task context", prompt.contains("Sum Two Numbers"))
        assertTrue(prompt.contains("Respond warmly and naturally"))
    }

    @Test
    fun `2 user asks about variables gets Python question prompt without unrelated editor code`() = runBlocking {
        val engine = RecordingFakeEngine()
        val scope = CoroutineScope(SupervisorJob() + Dispatchers.Default)
        val orchestrator = TutorOrchestrator(engine, scope, ioDispatcher = Dispatchers.Default)

        orchestrator.sendContextualMessage("What is a variable?", baseContext(code = "secret_editor_var = 999"))
        delay(80)

        val prompt = engine.recordedPrompts.single()
        assertFalse("General Python question should not inject unrelated editor code", prompt.contains("secret_editor_var = 999"))
        assertTrue(prompt.contains("Level: Beginner"))
    }

    @Test
    fun `3 user requests code explanation injects current editor code`() = runBlocking {
        val engine = RecordingFakeEngine()
        val scope = CoroutineScope(SupervisorJob() + Dispatchers.Default)
        val orchestrator = TutorOrchestrator(engine, scope, ioDispatcher = Dispatchers.Default)

        orchestrator.sendContextualMessage("Explain my code", baseContext(code = "def square(n):\n    return n * n"))
        delay(80)

        val prompt = engine.recordedPrompts.single()
        assertTrue(prompt.contains("def square(n):"))
        assertTrue(prompt.contains("File: main.py"))
    }

    @Test
    fun `4 user requests debugging injects latest execution error and editor code`() = runBlocking {
        val engine = RecordingFakeEngine()
        val scope = CoroutineScope(SupervisorJob() + Dispatchers.Default)
        val orchestrator = TutorOrchestrator(engine, scope, ioDispatcher = Dispatchers.Default)

        orchestrator.sendContextualMessage(
            "Why am I getting this error?",
            baseContext(code = "print(unknown_var)", error = "NameError: name 'unknown_var' is not defined")
        )
        delay(80)

        val prompt = engine.recordedPrompts.single()
        assertTrue(prompt.contains("NameError: name 'unknown_var' is not defined"))
        assertTrue(prompt.contains("print(unknown_var)"))
    }

    @Test
    fun `5 user requests hint injects active task context`() = runBlocking {
        val engine = RecordingFakeEngine()
        val scope = CoroutineScope(SupervisorJob() + Dispatchers.Default)
        val orchestrator = TutorOrchestrator(engine, scope, ioDispatcher = Dispatchers.Default)

        orchestrator.sendContextualMessage("Give me a hint", baseContext())
        delay(80)

        val prompt = engine.recordedPrompts.single()
        assertTrue(prompt.contains("Sum Two Numbers"))
        assertTrue(prompt.contains("Add a = 12 and b = 8 and print 20."))
    }

    @Test
    fun `6 switching editor files updates prompt context`() = runBlocking {
        val engine = RecordingFakeEngine()
        val scope = CoroutineScope(SupervisorJob() + Dispatchers.Default)
        val orchestrator = TutorOrchestrator(engine, scope, ioDispatcher = Dispatchers.Default)

        orchestrator.sendContextualMessage("Explain my code", baseContext(code = "a = 1", fileName = "first.py"))
        delay(80)
        orchestrator.sendContextualMessage("Explain my code", baseContext(code = "b = 2", fileName = "second.py"))
        delay(80)

        assertEquals(2, engine.recordedPrompts.size)
        assertTrue(engine.recordedPrompts[0].contains("first.py"))
        assertTrue(engine.recordedPrompts[0].contains("a = 1"))
        assertTrue(engine.recordedPrompts[1].contains("second.py"))
        assertTrue(engine.recordedPrompts[1].contains("b = 2"))
        assertFalse(engine.recordedPrompts[1].contains("first.py"))
    }

    @Test
    fun `7 consecutive questions assign unique requestIds and prevent stale overwrite`() = runBlocking {
        val engine = RecordingFakeEngine(tokenDelayMs = 60L)
        val scope = CoroutineScope(SupervisorJob() + Dispatchers.Default)
        val orchestrator = TutorOrchestrator(engine, scope, ioDispatcher = Dispatchers.Default)

        orchestrator.sendContextualMessage("Explain my code", baseContext(code = "x = 1"))
        delay(15)
        orchestrator.sendContextualMessage("What is a list?", baseContext(code = "x = 1"))
        delay(200)

        val msgs = orchestrator.uiState.value.messages
        val assistantMsgs = msgs.filter { it.sender == "assistant" }
        assertEquals(2, assistantMsgs.size)
        assertNotEquals(assistantMsgs[0].requestId, assistantMsgs[1].requestId)
        assertTrue(assistantMsgs[1].content.contains("Response #2"))
        assertFalse(orchestrator.uiState.value.isGenerating)
    }

    @Test
    fun `8 cancelling generation stops response cleanly`() = runBlocking {
        val engine = RecordingFakeEngine(tokenDelayMs = 150L)
        val scope = CoroutineScope(SupervisorJob() + Dispatchers.Default)
        val orchestrator = TutorOrchestrator(engine, scope, ioDispatcher = Dispatchers.Default)

        orchestrator.sendContextualMessage("What is a loop?", baseContext())
        delay(30)
        assertTrue(orchestrator.uiState.value.isGenerating)

        orchestrator.stopGeneration()
        delay(50)

        assertFalse(orchestrator.uiState.value.isGenerating)
        assertTrue(engine.cancelledCount >= 1)
    }

    @Test
    fun `9 offline unloaded model reports clear error without fake response`() = runBlocking {
        val engine = RecordingFakeEngine(initialState = EngineState.Unloaded)
        val scope = CoroutineScope(SupervisorJob() + Dispatchers.Default)
        val orchestrator = TutorOrchestrator(engine, scope, ioDispatcher = Dispatchers.Default)

        orchestrator.sendContextualMessage("Hi", baseContext())

        assertTrue(engine.recordedPrompts.isEmpty())
        assertTrue(orchestrator.uiState.value.error?.contains("No local AI model loaded") == true)
        assertTrue(orchestrator.uiState.value.messages.isEmpty())
    }

    @Test
    fun `10 empty editor does not invent code`() {
        val prompt = PromptTemplates.buildActionPrompt(
            context = baseContext(code = "").copy(currentAction = AiAction.EXPLAIN),
            userMessage = "Explain my code"
        )
        assertTrue(prompt.contains("LIVE_EDITOR_CODE: <EMPTY>"))
        assertTrue(prompt.contains("Do NOT invent code"))
    }

    @Test
    fun `11 all 10 P4 conversation categories classify and route to expected context`() = runBlocking {
        val engine = RecordingFakeEngine()
        val scope = CoroutineScope(SupervisorJob() + Dispatchers.Default)
        val orchestrator = TutorOrchestrator(engine, scope, ioDispatcher = Dispatchers.Default)
        val ctx = baseContext(
            code = "nums = [1, 2]\nprint(nums[5])",
            error = "IndexError: list index out of range"
        )

        val queries = listOf(
            "Hi",
            "How are you?",
            "Tell me something interesting.",
            "I'm feeling frustrated with Python.",
            "What is a variable?",
            "Explain my current code.",
            "Give me a hint for my active task.",
            "Why is my code failing?",
            "Explain the difference between a list and tuple.",
            "Can you quiz me?"
        )

        queries.forEach { q ->
            orchestrator.sendContextualMessage(q, ctx)
            delay(40)
        }

        assertEquals(10, engine.recordedPrompts.size)
        // 1 & 2: Greetings / casual small talk have NO editor code or lesson override
        assertFalse(engine.recordedPrompts[0].contains("nums = [1, 2]"))
        assertFalse(engine.recordedPrompts[1].contains("nums = [1, 2]"))
        // 3: General interesting fact has NO editor code
        assertFalse(engine.recordedPrompts[2].contains("nums = [1, 2]"))
        // 4: Frustration / motivation has NO forced editor code
        assertFalse(engine.recordedPrompts[3].contains("nums = [1, 2]"))
        // 5: Python question has NO unrelated editor code
        assertFalse(engine.recordedPrompts[4].contains("nums = [1, 2]"))
        // 6: Explain current code injects editor code
        assertTrue(engine.recordedPrompts[5].contains("nums = [1, 2]"))
        // 7: Hint for active task injects task context
        assertTrue(engine.recordedPrompts[6].contains("Sum Two Numbers"))
        // 8: Why is my code failing injects execution error + editor code
        assertTrue(engine.recordedPrompts[7].contains("IndexError: list index out of range"))
        assertTrue(engine.recordedPrompts[7].contains("nums = [1, 2]"))
        // 9: List vs tuple Python question does NOT dump unrelated editor code
        assertFalse(engine.recordedPrompts[8].contains("nums = [1, 2]"))
        // 10: Quiz request routes to QUIZ
        assertTrue(engine.recordedPrompts[9].contains("[ACTION: QUIZ]"))
    }
}
