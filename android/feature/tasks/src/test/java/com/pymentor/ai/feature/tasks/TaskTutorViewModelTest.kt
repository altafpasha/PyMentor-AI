package com.pymentor.ai.feature.tasks

import com.pymentor.ai.core.model.TaskChallenge
import com.pymentor.ai.core.model.TaskEvaluationResult
import com.pymentor.ai.runtime.AiInferenceEngine
import com.pymentor.ai.runtime.EngineConfig
import com.pymentor.ai.runtime.EngineState
import com.pymentor.ai.runtime.InferenceMetrics
import com.pymentor.ai.runtime.InferenceParams
import com.pymentor.ai.runtime.TokenChunk
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

@OptIn(ExperimentalCoroutinesApi::class)
class TaskTutorViewModelTest {

    private val sampleTask = TaskChallenge(
        id = "task-1",
        title = "Your First Output",
        topic = "Strings & Output",
        difficulty = "Easy",
        instructions = "Write a Python program that prints exactly \"Hello, PyMentor!\"",
        starterCode = "print(\"Hello, PyMentor\")",
        expectedOutput = "Hello, PyMentor!",
        hints = listOf("Check the punctuation at the end."),
        xp = 50
    )

    private val failedEval = TaskEvaluationResult(
        taskId = "task-1",
        isPassed = false,
        actualOutput = "Hello, PyMentor",
        expectedOutput = "Hello, PyMentor!",
        earnedXp = 0,
        feedbackMessage = "Output mismatch."
    )

    private class FakeEngine(
        initialState: EngineState = EngineState.Ready,
        private val tokens: List<String> = listOf("You're very close! ", "Check the end of your string."),
        private val delayMs: Long = 0L,
        private val throwError: Boolean = false
    ) : AiInferenceEngine {
        private val _state = MutableStateFlow(initialState)
        override val state: StateFlow<EngineState> = _state
        override val lastMetrics: StateFlow<InferenceMetrics?> = MutableStateFlow(null)

        var generateCallCount = 0
        var lastPrompt: String? = null

        override suspend fun initialize(config: EngineConfig): Result<Unit> = Result.success(Unit)
        override suspend fun loadModel(modelPath: String, contextLength: Int): Result<Unit> = Result.success(Unit)
        override suspend fun unloadModel(): Result<Unit> = Result.success(Unit)
        override suspend fun cancelGeneration() {}

        override fun generateStream(prompt: String, params: InferenceParams): Flow<TokenChunk> = flow {
            generateCallCount++
            lastPrompt = prompt
            if (throwError) throw RuntimeException("Native crash")
            tokens.forEachIndexed { index, tok ->
                if (delayMs > 0) delay(delayMs)
                emit(TokenChunk(token = tok, isFinished = index == tokens.lastIndex))
            }
        }
    }

    @Test
    fun `askAiTutor includes task code, expected output, and failed test output in prompt`() = runTest {
        val dispatcher = StandardTestDispatcher(testScheduler)
        val scope = TestScope(dispatcher)
        val engine = FakeEngine()
        val vm = TaskTutorViewModel(engine, scope, dispatcher, logger = {})

        vm.askAiTutor(sampleTask, "print(\"Hello, PyMentor\")", failedEval)
        scope.advanceUntilIdle()

        val prompt = engine.lastPrompt
        assertNotNull(prompt)
        assertTrue(prompt!!.contains("Your First Output"))
        assertTrue(prompt.contains("print(\"Hello, PyMentor\")"))
        assertTrue(prompt.contains("TEST RESULT: FAILED"))
        assertTrue(prompt.contains("Hello, PyMentor!"))
        assertTrue(prompt.contains("Hello, PyMentor"))
        assertEquals(TaskTutorPanelState.EXPANDED, vm.uiState.value.panelState)
        assertEquals("You're very close! Check the end of your string.", vm.uiState.value.responseText)
    }

    @Test
    fun `model unloaded and loading states show actionable error messages`() = runTest {
        val dispatcher = StandardTestDispatcher(testScheduler)
        val scope = TestScope(dispatcher)

        val unloadedVm = TaskTutorViewModel(FakeEngine(EngineState.Unloaded), scope, dispatcher, logger = {})
        unloadedVm.askAiTutor(sampleTask, sampleTask.starterCode, null)
        assertEquals(TaskTutorErrorKind.MODEL_UNLOADED, unloadedVm.uiState.value.errorKind)
        assertTrue(unloadedVm.uiState.value.errorMessage!!.contains("Load a compatible local model"))

        val loadingVm = TaskTutorViewModel(FakeEngine(EngineState.Loading), scope, dispatcher, logger = {})
        loadingVm.askAiTutor(sampleTask, sampleTask.starterCode, null)
        assertEquals(TaskTutorErrorKind.MODEL_LOADING, loadingVm.uiState.value.errorKind)
        assertTrue(loadingVm.uiState.value.errorMessage!!.contains("still loading"))
    }

    @Test
    fun `inference failure and empty response produce visible errors`() = runTest {
        val dispatcher = StandardTestDispatcher(testScheduler)
        val scope = TestScope(dispatcher)

        val failVm = TaskTutorViewModel(FakeEngine(throwError = true), scope, dispatcher, logger = {})
        failVm.askAiTutor(sampleTask, sampleTask.starterCode, null)
        scope.advanceUntilIdle()
        assertEquals(TaskTutorErrorKind.INFERENCE_FAILED, failVm.uiState.value.errorKind)

        val emptyVm = TaskTutorViewModel(FakeEngine(tokens = emptyList()), scope, dispatcher, logger = {})
        emptyVm.askAiTutor(sampleTask, sampleTask.starterCode, null)
        scope.advanceUntilIdle()
        assertEquals(TaskTutorErrorKind.EMPTY_RESPONSE, emptyVm.uiState.value.errorKind)
    }

    @Test
    fun `collapse, expand, close, and reopen preserve response without triggering new inference`() = runTest {
        val dispatcher = StandardTestDispatcher(testScheduler)
        val scope = TestScope(dispatcher)
        val engine = FakeEngine()
        val vm = TaskTutorViewModel(engine, scope, dispatcher, logger = {})

        vm.askAiTutor(sampleTask, sampleTask.starterCode, failedEval)
        scope.advanceUntilIdle()
        assertEquals(1, engine.generateCallCount)

        // Collapse
        vm.toggleCollapse()
        assertEquals(TaskTutorPanelState.COLLAPSED, vm.uiState.value.panelState)
        assertEquals(TaskTutorDisplayState.COLLAPSED, vm.uiState.value.displayState)

        // Expand does NOT trigger new inference
        vm.toggleCollapse()
        assertEquals(TaskTutorPanelState.EXPANDED, vm.uiState.value.panelState)
        assertEquals(1, engine.generateCallCount)

        // Close hides card without deleting response
        vm.closeCard()
        assertEquals(TaskTutorPanelState.HIDDEN, vm.uiState.value.panelState)
        assertEquals("You're very close! Check the end of your string.", vm.uiState.value.responseText)

        // Reopen restores previous response without regenerating
        vm.askAiTutor(sampleTask, sampleTask.starterCode, failedEval)
        assertEquals(TaskTutorPanelState.EXPANDED, vm.uiState.value.panelState)
        assertEquals(1, engine.generateCallCount)
        assertNull(vm.uiState.value.errorMessage)
    }

    @Test
    fun `duplicate taps ignored while loading, and loading can be collapsed without interrupting inference`() = runTest {
        val dispatcher = StandardTestDispatcher(testScheduler)
        val scope = TestScope(dispatcher)
        val engine = FakeEngine(delayMs = 50L)
        val vm = TaskTutorViewModel(engine, scope, dispatcher, logger = {})

        vm.askAiTutor(sampleTask, sampleTask.starterCode, failedEval)
        scope.testScheduler.runCurrent()
        assertTrue(vm.uiState.value.isLoading)
        assertEquals(TaskTutorDisplayState.LOADING, vm.uiState.value.displayState)

        // Duplicate tap
        vm.askAiTutor(sampleTask, sampleTask.starterCode, failedEval)
        assertEquals(1, engine.generateCallCount)

        // Collapse while loading
        vm.toggleCollapse()
        assertEquals(TaskTutorPanelState.COLLAPSED, vm.uiState.value.panelState)
        assertTrue(vm.uiState.value.isLoading)

        // Complete inference while collapsed
        scope.advanceUntilIdle()
        assertFalse(vm.uiState.value.isLoading)
        assertEquals("You're very close! Check the end of your string.", vm.uiState.value.responseText)
        assertEquals(TaskTutorPanelState.COLLAPSED, vm.uiState.value.panelState)

        // Expand shows completed response
        vm.expandCard()
        assertEquals(TaskTutorDisplayState.EXPANDED, vm.uiState.value.displayState)
        assertEquals(1, engine.generateCallCount)
    }

    @Test
    fun `task card, hint, and AI tutor states are independent and hint count does not increment on reopen`() = runTest {
        val dispatcher = StandardTestDispatcher(testScheduler)
        val scope = TestScope(dispatcher)
        val engine = FakeEngine()
        val vm = TaskTutorViewModel(engine, scope, dispatcher, logger = {})

        // Initial: task EXPANDED, hint HIDDEN, tutor HIDDEN
        assertEquals(SectionVisibility.EXPANDED, vm.uiState.value.taskCardState)
        assertEquals(SectionVisibility.HIDDEN, vm.uiState.value.hintState)

        // Collapse task does not change hint or tutor
        vm.toggleTaskCardCollapse()
        assertEquals(SectionVisibility.COLLAPSED, vm.uiState.value.taskCardState)
        assertEquals(SectionVisibility.HIDDEN, vm.uiState.value.hintState)

        // Show hint increments usage once; hiding and reopening must NOT increment again
        vm.showHint()
        assertEquals(SectionVisibility.EXPANDED, vm.uiState.value.hintState)
        assertEquals(1, vm.uiState.value.hintUsageCount)
        vm.hideHint()
        assertEquals(SectionVisibility.HIDDEN, vm.uiState.value.hintState)
        vm.showHint()
        assertEquals(SectionVisibility.EXPANDED, vm.uiState.value.hintState)
        assertEquals(1, vm.uiState.value.hintUsageCount)

        // Hide task and restore
        vm.hideTaskCard()
        assertEquals(SectionVisibility.HIDDEN, vm.uiState.value.taskCardState)
        assertEquals(SectionVisibility.EXPANDED, vm.uiState.value.hintState)
        vm.showTaskCard()
        assertEquals(SectionVisibility.EXPANDED, vm.uiState.value.taskCardState)
    }

    @Test
    fun `editor focus auto-compacts only expanded sections and preserves hidden sections and AI response`() = runTest {
        val dispatcher = StandardTestDispatcher(testScheduler)
        val scope = TestScope(dispatcher)
        val engine = FakeEngine()
        val vm = TaskTutorViewModel(engine, scope, dispatcher, logger = {})

        vm.showHint()
        vm.askAiTutor(sampleTask, sampleTask.starterCode, failedEval)
        scope.advanceUntilIdle()

        assertEquals(SectionVisibility.EXPANDED, vm.uiState.value.taskCardState)
        assertEquals(SectionVisibility.EXPANDED, vm.uiState.value.hintState)
        assertEquals(TaskTutorPanelState.EXPANDED, vm.uiState.value.panelState)

        vm.enterEditorFocusMode()

        assertEquals(SectionVisibility.COLLAPSED, vm.uiState.value.taskCardState)
        assertEquals(SectionVisibility.COLLAPSED, vm.uiState.value.hintState)
        assertEquals(TaskTutorPanelState.COLLAPSED, vm.uiState.value.panelState)
        assertEquals("You're very close! Check the end of your string.", vm.uiState.value.responseText)
    }
}
