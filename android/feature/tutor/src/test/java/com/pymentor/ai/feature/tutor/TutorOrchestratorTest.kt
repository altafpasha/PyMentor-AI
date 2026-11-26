package com.pymentor.ai.feature.tutor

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
}
