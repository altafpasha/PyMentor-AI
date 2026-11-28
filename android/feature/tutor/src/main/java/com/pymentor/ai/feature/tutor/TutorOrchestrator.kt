package com.pymentor.ai.feature.tutor

import com.pymentor.ai.prompts.AiAction
import com.pymentor.ai.prompts.AiTutorContext
import com.pymentor.ai.prompts.PromptTemplates
import com.pymentor.ai.prompts.TutorMode
import com.pymentor.ai.runtime.AiInferenceEngine
import com.pymentor.ai.runtime.EngineState
import com.pymentor.ai.runtime.InferenceParams
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import java.util.UUID

data class ChatMessage(
    val id: String = UUID.randomUUID().toString(),
    val sender: String, // "user" or "assistant"
    val content: String,
    val isStreaming: Boolean = false,
    val timestamp: Long = System.currentTimeMillis()
)

data class TutorChatState(
    val currentMode: TutorMode = TutorMode.LEARN,
    val currentAction: AiAction = AiAction.CHAT,
    val currentLessonId: String? = null,
    val isQuizActive: Boolean = false,
    val lastSelectionHash: Int? = null,
    val messages: List<ChatMessage> = emptyList(),
    val draftInput: String = "",
    val isGenerating: Boolean = false,
    val hintLevel: Int = 1,
    val error: String? = null,
    val proactiveSuggestion: String? = null
)

class TutorOrchestrator(
    private val inferenceEngine: AiInferenceEngine,
    private val scope: CoroutineScope,
    private val ioDispatcher: CoroutineDispatcher = Dispatchers.IO,
    private val onPersistMessage: suspend (ChatMessage) -> Unit = {},
    private val onClearPersistedChat: suspend () -> Unit = {},
    private val onPersistMode: suspend (TutorMode) -> Unit = {}
) {

    private val _uiState = MutableStateFlow(TutorChatState())
    val uiState: StateFlow<TutorChatState> = _uiState.asStateFlow()

    private var currentStreamJob: Job? = null

    interface VoiceStreamListener {
        fun onToken(token: String)
        fun onCompleted(fullText: String)
        fun onError(message: String)
    }

    @Volatile
    private var voiceStreamListener: VoiceStreamListener? = null

    fun setVoiceStreamListener(listener: VoiceStreamListener?) {
        voiceStreamListener = listener
    }

    fun restoreHistory(messages: List<ChatMessage>, mode: TutorMode? = null) {
        _uiState.value = _uiState.value.copy(
            messages = messages.map { it.copy(isStreaming = false) },
            currentMode = mode ?: _uiState.value.currentMode,
            isGenerating = false
        )
    }

    fun setMode(mode: TutorMode) {
        _uiState.value = _uiState.value.copy(currentMode = mode, hintLevel = 1)
        scope.launch(ioDispatcher) { onPersistMode(mode) }
    }

    fun updateDraftInput(text: String) {
        _uiState.value = _uiState.value.copy(draftInput = text)
    }

    fun incrementHintLevel() {
        val current = _uiState.value.hintLevel
        _uiState.value = _uiState.value.copy(hintLevel = (current + 1).coerceAtMost(3))
    }

    fun resetHintLevel() {
        _uiState.value = _uiState.value.copy(hintLevel = 1)
    }

    fun exitQuiz() {
        _uiState.value = _uiState.value.copy(isQuizActive = false)
    }

    fun setProactiveSuggestion(suggestion: String?) {
        _uiState.value = _uiState.value.copy(proactiveSuggestion = suggestion)
    }

    fun dismissProactiveSuggestion() {
        _uiState.value = _uiState.value.copy(proactiveSuggestion = null)
    }

    fun sendContextualMessage(
        userText: String,
        context: AiTutorContext
    ) {
        val action = when (_uiState.value.currentMode) {
            TutorMode.EXPLAIN -> AiAction.EXPLAIN
            TutorMode.HINT -> AiAction.HINT
            TutorMode.DEBUG -> AiAction.DEBUG
            TutorMode.REVIEW -> AiAction.REVIEW
            TutorMode.QUIZ -> AiAction.QUIZ
            TutorMode.LEARN -> AiAction.TEACH
            else -> AiAction.CHAT
        }
        runIdeAction(action = action, userText = userText, context = context)
    }

    fun runIdeAction(
        action: AiAction,
        userText: String,
        context: AiTutorContext
    ) {
        val trimmed = userText.trim()
        if (trimmed.isEmpty() || _uiState.value.isGenerating) return

        if (inferenceEngine.state.value != EngineState.Ready) {
            val errMsg = "No local AI model loaded. Download or load a compatible model from Models to chat offline."
            _uiState.value = _uiState.value.copy(
                currentAction = action,
                error = errMsg
            )
            voiceStreamListener?.onError(errMsg)
            return
        }

        val lessonChanged = context.lessonId != _uiState.value.currentLessonId
        val selectionHash = (context.lessonId.orEmpty() + "|" + context.selectedCode.orEmpty() + "|" + context.fileName).hashCode()
        val nextHintLevel = if (!lessonChanged &&
            action == AiAction.HINT &&
            _uiState.value.currentAction == AiAction.HINT &&
            _uiState.value.lastSelectionHash == selectionHash
        ) {
            (_uiState.value.hintLevel + 1).coerceAtMost(3)
        } else {
            1
        }
        val nextQuizActive = when {
            lessonChanged && action != AiAction.QUIZ -> false
            action == AiAction.QUIZ -> true
            action == AiAction.CHAT -> _uiState.value.isQuizActive
            else -> false
        }
        val mappedMode = when (action) {
            AiAction.EXPLAIN -> TutorMode.EXPLAIN
            AiAction.HINT -> TutorMode.HINT
            AiAction.DEBUG -> TutorMode.DEBUG
            AiAction.TEACH -> TutorMode.LEARN
            AiAction.REVIEW -> TutorMode.REVIEW
            AiAction.QUIZ -> TutorMode.QUIZ
            AiAction.CHAT -> if (nextQuizActive) TutorMode.QUIZ else TutorMode.ASK
        }

        // Preserve active session conversation history (bounded to recent turns),
        // clearing only when switching lessons during explicit lesson-scoped actions.
        val isLessonScopedAction = action in setOf(AiAction.TEACH, AiAction.QUIZ)
        val priorHistory = if (lessonChanged && isLessonScopedAction) {
            emptyList()
        } else {
            _uiState.value.messages
                .filter { it.content.isNotBlank() }
                .takeLast(12)
                .map { it.sender to it.content }
        }

        val enrichedContext = context.copy(
            currentAction = action,
            conversationHistory = priorHistory
        )

        val userMsg = ChatMessage(sender = "user", content = trimmed)
        val assistantMsgId = UUID.randomUUID().toString()
        val initialAssistantMsg = ChatMessage(
            id = assistantMsgId,
            sender = "assistant",
            content = "",
            isStreaming = true
        )

        _uiState.value = _uiState.value.copy(
            currentMode = mappedMode,
            currentAction = action,
            currentLessonId = context.lessonId,
            isQuizActive = nextQuizActive,
            lastSelectionHash = selectionHash,
            hintLevel = nextHintLevel,
            messages = _uiState.value.messages + userMsg + initialAssistantMsg,
            draftInput = "",
            isGenerating = true,
            error = null
        )

        val prompt = PromptTemplates.buildActionPrompt(
            context = enrichedContext,
            userMessage = trimmed,
            hintLevel = nextHintLevel,
            isQuizActive = nextQuizActive
        )
        runCatching {
            android.util.Log.d(
                "PyMentorVoiceAI",
                "runIdeAction: action=$action mode=$mappedMode voice=${context.isVoiceSession} lesson=${context.lessonId}:${context.lessonTitle} history=${priorHistory.size} promptChars=${prompt.length} userMsg='${trimmed.take(120)}'"
            )
        }
        executePromptStream(prompt, userMsg, assistantMsgId)
    }

    fun sendMessage(
        userText: String,
        contextCode: String = "",
        fileName: String = "main.py",
        cursorLine: Int = 1,
        selectedCode: String = "",
        errorOutput: String = ""
    ) {
        val trimmed = userText.trim()
        if (trimmed.isEmpty() || _uiState.value.isGenerating) return

        if (inferenceEngine.state.value != EngineState.Ready) {
            _uiState.value = _uiState.value.copy(
                error = "No local AI model loaded. Download or load a compatible model from Models to chat offline."
            )
            return
        }

        // Capture prior conversation history BEFORE appending the new turn
        val priorHistory = _uiState.value.messages
            .filter { it.content.isNotBlank() }
            .map { it.sender to it.content }

        val userMsg = ChatMessage(sender = "user", content = trimmed)
        val assistantMsgId = UUID.randomUUID().toString()
        val initialAssistantMsg = ChatMessage(
            id = assistantMsgId,
            sender = "assistant",
            content = "",
            isStreaming = true
        )

        val updatedMessages = _uiState.value.messages + userMsg + initialAssistantMsg
        _uiState.value = _uiState.value.copy(
            messages = updatedMessages,
            draftInput = "",
            isGenerating = true,
            error = null
        )

        val prompt = PromptTemplates.buildPrompt(
            mode = _uiState.value.currentMode,
            userMessage = trimmed,
            contextCode = contextCode,
            hintLevel = _uiState.value.hintLevel,
            chatHistory = priorHistory,
            fileName = fileName,
            cursorLine = cursorLine,
            selectedCode = selectedCode,
            errorOutput = errorOutput
        )
        executePromptStream(prompt, userMsg, assistantMsgId)
    }

    private fun executePromptStream(
        prompt: String,
        userMsg: ChatMessage,
        assistantMsgId: String
    ) {
        currentStreamJob = scope.launch(ioDispatcher) {
            onPersistMessage(userMsg)
            val builder = StringBuilder()
            try {
                inferenceEngine.generateStream(prompt, InferenceParams()).collect { chunk ->
                    builder.append(chunk.token)
                    val currentContent = builder.toString()
                    voiceStreamListener?.onToken(chunk.token)
                    _uiState.value = _uiState.value.copy(
                        messages = _uiState.value.messages.map { msg ->
                            if (msg.id == assistantMsgId) {
                                msg.copy(content = currentContent, isStreaming = !chunk.isFinished)
                            } else msg
                        }
                    )
                }
                val finalAssistant = _uiState.value.messages.firstOrNull { it.id == assistantMsgId }
                if (finalAssistant != null && finalAssistant.content.isNotBlank()) {
                    runCatching {
                        android.util.Log.d(
                            "PyMentorVoiceAI",
                            "responseReceived: chars=${finalAssistant.content.length}"
                        )
                    }
                    onPersistMessage(finalAssistant.copy(isStreaming = false))
                    voiceStreamListener?.onCompleted(finalAssistant.content)
                } else {
                    voiceStreamListener?.onCompleted(builder.toString())
                }
            } catch (_: CancellationException) {
                // Normal cancellation via stopGeneration()
            } catch (e: Exception) {
                val errMsg = e.localizedMessage ?: "Generation interrupted"
                runCatching {
                    android.util.Log.e("PyMentorVoiceAI", "inferenceFailure: $errMsg", e)
                }
                voiceStreamListener?.onError(errMsg)
                _uiState.value = _uiState.value.copy(
                    error = errMsg,
                    isGenerating = false,
                    messages = _uiState.value.messages.map { msg ->
                        if (msg.id == assistantMsgId) msg.copy(isStreaming = false) else msg
                    }
                )
            } finally {
                _uiState.value = _uiState.value.copy(
                    isGenerating = false,
                    messages = _uiState.value.messages.map { msg ->
                        if (msg.id == assistantMsgId) msg.copy(isStreaming = false) else msg
                    }
                )
            }
        }
    }

    fun stopGeneration() {
        scope.launch {
            inferenceEngine.cancelGeneration()
            currentStreamJob?.cancel()
            _uiState.value = _uiState.value.copy(
                isGenerating = false,
                messages = _uiState.value.messages.map { it.copy(isStreaming = false) }
            )
        }
    }

    fun clearChat() {
        stopGeneration()
        _uiState.value = _uiState.value.copy(
            messages = emptyList(),
            hintLevel = 1,
            error = null
        )
        scope.launch(ioDispatcher) { onClearPersistedChat() }
    }
}
