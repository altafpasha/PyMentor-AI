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
}
