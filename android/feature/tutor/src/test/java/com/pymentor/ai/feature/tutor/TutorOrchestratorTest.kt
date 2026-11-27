package com.pymentor.ai.feature.tutor

import com.pymentor.ai.prompts.AiAction
import com.pymentor.ai.prompts.AiTutorContext
import com.pymentor.ai.prompts.TutorMode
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
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

@OptIn(ExperimentalCoroutinesApi::class)
class TutorOrchestratorTest {

    private class FakeInferenceEngine(
        initialState: EngineState = EngineState.Ready,
        private val responseTokens: List<String> = listOf("Hey! ", "Ready to learn Python?")
    ) : AiInferenceEngine {
        private val _state = MutableStateFlow(initialState)
        override val state: StateFlow<EngineState> = _state
        override val lastMetrics: StateFlow<InferenceMetrics?> = MutableStateFlow(null)
        var lastPrompt: String? = null

        override suspend fun initialize(config: EngineConfig): Result<Unit> = Result.success(Unit)
        override suspend fun loadModel(modelPath: String, contextLength: Int): Result<Unit> {
            _state.value = EngineState.Ready
            return Result.success(Unit)
        }

        override fun generateStream(prompt: String, params: InferenceParams): Flow<TokenChunk> {
            lastPrompt = prompt
            val chunks = responseTokens.mapIndexed { idx, token ->
                TokenChunk(token = token, isFinished = idx == responseTokens.lastIndex)
            }
            return flowOf(*chunks.toTypedArray())
        }

        override suspend fun cancelGeneration() {}
        override suspend fun unloadModel(): Result<Unit> {
            _state.value = EngineState.Unloaded
            return Result.success(Unit)
        }
    }

    @Test
    fun `unloaded model sets compact error without emitting fake AI message`() = runTest {
        val engine = FakeInferenceEngine(initialState = EngineState.Unloaded)
        val orchestrator = TutorOrchestrator(engine, this, StandardTestDispatcher(testScheduler))

        orchestrator.sendMessage("hi")
        advanceUntilIdle()

        assertTrue(orchestrator.uiState.value.messages.isEmpty())
        assertNotNull(orchestrator.uiState.value.error)
    }

    @Test
    fun `switching modes preserves draftInput and resets hintLevel`() = runTest {
        val engine = FakeInferenceEngine()
        val orchestrator = TutorOrchestrator(engine, this, StandardTestDispatcher(testScheduler))

        orchestrator.updateDraftInput("What is a tuple?")
        orchestrator.setMode(TutorMode.HINT)
        orchestrator.incrementHintLevel()
        assertEquals(2, orchestrator.uiState.value.hintLevel)

        orchestrator.setMode(TutorMode.EXPLAIN)
        assertEquals(1, orchestrator.uiState.value.hintLevel)
        assertEquals("What is a tuple?", orchestrator.uiState.value.draftInput)
    }

    @Test
    fun `sendMessage streams response cleanly without duplicating user message in prompt`() = runTest {
        val dispatcher = StandardTestDispatcher(testScheduler)
        val scope = TestScope(dispatcher)
        val engine = FakeInferenceEngine()
        val orchestrator = TutorOrchestrator(engine, scope, dispatcher)

        orchestrator.sendMessage("hi")
        scope.advanceUntilIdle()

        val state = orchestrator.uiState.value
        assertEquals(2, state.messages.size)
        assertEquals("user", state.messages[0].sender)
        assertEquals("hi", state.messages[0].content)
        assertEquals("assistant", state.messages[1].sender)
        assertEquals("Hey! Ready to learn Python?", state.messages[1].content)
        assertNull(state.error)
        assertNotNull(engine.lastPrompt)
        assertTrue(engine.lastPrompt!!.contains("Do NOT include any code blocks"))
    }

    @Test
    fun `clearChat empties messages and resets hintLevel`() = runTest {
        val dispatcher = StandardTestDispatcher(testScheduler)
        val scope = TestScope(dispatcher)
        val engine = FakeInferenceEngine()
        val orchestrator = TutorOrchestrator(engine, scope, dispatcher)

        orchestrator.setMode(TutorMode.HINT)
        orchestrator.incrementHintLevel()
        orchestrator.sendMessage("Give me a hint")
        scope.advanceUntilIdle()

        orchestrator.clearChat()
        scope.advanceUntilIdle()

        assertTrue(orchestrator.uiState.value.messages.isEmpty())
        assertEquals(1, orchestrator.uiState.value.hintLevel)
    }

    @Test
    fun `runIdeAction routes EXPLAIN, HINT, DEBUG, TEACH, REVIEW, QUIZ with selection awareness`() = runTest {
        val dispatcher = StandardTestDispatcher(testScheduler)
        val scope = TestScope(dispatcher)
        val engine = FakeInferenceEngine()
        val orchestrator = TutorOrchestrator(engine, scope, dispatcher)

        // 1. EXPLAIN with selection includes Selected Code (PRIMARY FOCUS)
        val selContext = AiTutorContext(
            selectedCode = "for i in range(3):\n    print(i)",
            fullCode = "x = 1\nfor i in range(3):\n    print(i)",
            fileName = "main.py",
            cursorLine = 2,
            terminalOutput = null,
            compilerErrors = null,
            currentAction = AiAction.EXPLAIN
        )
        orchestrator.runIdeAction(AiAction.EXPLAIN, "Explain this code", selContext)
        scope.advanceUntilIdle()
        assertTrue(engine.lastPrompt!!.contains("[ACTION: EXPLAIN]"))
        assertTrue(engine.lastPrompt!!.contains("Selected Code (PRIMARY FOCUS):"))

        // 2. DEBUG without execution output uses static analysis
        orchestrator.runIdeAction(AiAction.DEBUG, "Debug", selContext.copy(selectedCode = null, currentAction = AiAction.DEBUG))
        scope.advanceUntilIdle()
        assertTrue(engine.lastPrompt!!.contains("[ACTION: DEBUG]"))
        assertTrue(engine.lastPrompt!!.contains("[NO EXECUTION OUTPUT]"))

        // 3. DEBUG with error output includes actual error
        orchestrator.runIdeAction(
            AiAction.DEBUG,
            "Debug",
            selContext.copy(terminalOutput = "NameError: name 'y' is not defined", compilerErrors = "NameError: name 'y' is not defined")
        )
        scope.advanceUntilIdle()
        assertTrue(engine.lastPrompt!!.contains("[EXECUTION OUTPUT AVAILABLE]"))
        assertTrue(engine.lastPrompt!!.contains("NameError: name 'y' is not defined"))

        // 4. Progressive HINT increments for same selection and resets when selection changes
        orchestrator.runIdeAction(AiAction.HINT, "Hint", selContext)
        scope.advanceUntilIdle()
        assertEquals(1, orchestrator.uiState.value.hintLevel)
        orchestrator.runIdeAction(AiAction.HINT, "Hint", selContext)
        scope.advanceUntilIdle()
        assertEquals(2, orchestrator.uiState.value.hintLevel)
        orchestrator.runIdeAction(AiAction.HINT, "Hint", selContext.copy(selectedCode = "x = 1"))
        scope.advanceUntilIdle()
        assertEquals(1, orchestrator.uiState.value.hintLevel)

        // 5. TEACH and REVIEW distinct prompts
        orchestrator.runIdeAction(AiAction.TEACH, "Teach", selContext)
        scope.advanceUntilIdle()
        assertTrue(engine.lastPrompt!!.contains("[ACTION: TEACH]"))

        orchestrator.runIdeAction(AiAction.REVIEW, "Review", selContext)
        scope.advanceUntilIdle()
        assertTrue(engine.lastPrompt!!.contains("[ACTION: REVIEW]"))

        // 6. QUIZ activates quiz state, preserves it for CHAT answer, and exits cleanly
        orchestrator.runIdeAction(AiAction.QUIZ, "Quiz me", selContext)
        scope.advanceUntilIdle()
        assertTrue(orchestrator.uiState.value.isQuizActive)
        orchestrator.runIdeAction(AiAction.CHAT, "My answer", selContext)
        scope.advanceUntilIdle()
        assertTrue(orchestrator.uiState.value.isQuizActive)
        assertTrue(engine.lastPrompt!!.contains("[QUIZ ACTIVE]"))
        orchestrator.exitQuiz()
        assertEquals(false, orchestrator.uiState.value.isQuizActive)
    }
}
