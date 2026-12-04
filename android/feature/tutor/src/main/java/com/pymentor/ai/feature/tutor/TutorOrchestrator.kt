package com.pymentor.ai.feature.tutor

import com.pymentor.ai.prompts.AiAction
import com.pymentor.ai.prompts.AiTutorContext
import com.pymentor.ai.prompts.ConversationIntent
import com.pymentor.ai.prompts.IntentClassifier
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
import java.util.concurrent.atomic.AtomicReference

data class ChatMessage(
    val id: String = UUID.randomUUID().toString(),
    val sender: String, // "user" or "assistant"
    val content: String,
    val isStreaming: Boolean = false,
    val timestamp: Long = System.currentTimeMillis(),
    val requestId: String = ""
)

data class TutorChatState(
    val currentMode: TutorMode = TutorMode.ASK,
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
    private val activeRequestIdRef = AtomicReference<String?>(null)

    @Volatile
    private var selectedModelName: String = "local-gguf"

    @Volatile
    private var activeInferenceEngineName: String = "MobileLLM-Native"

    private data class FailedTurnRequest(
        val action: AiAction,
        val userText: String,
        val context: AiTutorContext
    )

    @Volatile
    private var lastFailedRequest: FailedTurnRequest? = null

    fun setActiveModelInfo(modelName: String?, engineName: String = "MobileLLM-Native") {
        selectedModelName = modelName?.takeIf { it.isNotBlank() } ?: "none"
        activeInferenceEngineName = engineName
    }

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
        val intent = IntentClassifier.classify(
            userMessage = userText,
            mode = _uiState.value.currentMode,
            hasSelection = !context.selectedCode.isNullOrBlank(),
            hasError = !context.compilerErrors.isNullOrBlank()
        )
        val lower = userText.trim().lowercase()
        val wantsNewQuiz = lower.contains("quiz") || lower.contains("test me")
        val action = when (intent) {
            ConversationIntent.GREETING,
            ConversationIntent.GENERAL_QUESTION,
            ConversationIntent.PYTHON_QUESTION,
            ConversationIntent.CODE_GENERATION,
            ConversationIntent.CONTINUATION -> AiAction.CHAT
            ConversationIntent.CODE_EXPLANATION -> AiAction.EXPLAIN
            ConversationIntent.DEBUG -> AiAction.DEBUG
            ConversationIntent.HINT_REQUEST -> AiAction.HINT
            ConversationIntent.CODE_REVIEW -> AiAction.REVIEW
            ConversationIntent.QUIZ_REQUEST -> if (_uiState.value.isQuizActive && !wantsNewQuiz) AiAction.CHAT else AiAction.QUIZ
            ConversationIntent.UNCLEAR -> when (_uiState.value.currentMode) {
                TutorMode.EXPLAIN -> AiAction.EXPLAIN
                TutorMode.HINT -> AiAction.HINT
                TutorMode.DEBUG -> AiAction.DEBUG
                TutorMode.REVIEW -> AiAction.REVIEW
                TutorMode.QUIZ -> if (_uiState.value.isQuizActive && !wantsNewQuiz) AiAction.CHAT else AiAction.QUIZ
                else -> AiAction.CHAT
            }
        }
        runIdeAction(action = action, userText = userText, context = context)
    }

    fun regenerateLastResponse(context: AiTutorContext): Boolean {
        val msgs = _uiState.value.messages
        val lastUserIdx = msgs.indexOfLast { it.sender == "user" && it.content.isNotBlank() }
        if (lastUserIdx == -1) return false
        val lastUserMsg = msgs[lastUserIdx]
        cancelActiveStreamInternal()
        _uiState.value = _uiState.value.copy(
            messages = msgs.subList(0, lastUserIdx),
            isGenerating = false,
            error = null
        )
        sendContextualMessage(lastUserMsg.content, context)
        return true
    }

    private fun cancelActiveStreamInternal() {
        activeRequestIdRef.set(null)
        currentStreamJob?.cancel()
        currentStreamJob = null
        scope.launch { inferenceEngine.cancelGeneration() }
    }

    fun runIdeAction(
        action: AiAction,
        userText: String,
        context: AiTutorContext
    ) {
        val trimmed = userText.trim()
        if (trimmed.isEmpty()) return

        if (_uiState.value.isGenerating) {
            cancelActiveStreamInternal()
            _uiState.value = _uiState.value.copy(
                isGenerating = false,
                messages = _uiState.value.messages.map { it.copy(isStreaming = false) }
            )
        }

        val requestId = UUID.randomUUID().toString().take(8)
        activeRequestIdRef.set(requestId)

        if (inferenceEngine.state.value != EngineState.Ready) {
            val errMsg = "No local AI model loaded. Download or load a compatible model from Models to chat offline."
            lastFailedRequest = FailedTurnRequest(action, trimmed, context)
            logDiagnostics(
                requestId = requestId,
                userTranscript = trimmed,
                structured = PromptTemplates.buildStructuredRequest(context, trimmed),
                historyCount = _uiState.value.messages.count { it.content.isNotBlank() },
                payload = "",
                inferenceStartMs = 0L,
                inferenceEndMs = 0L,
                rawResponse = "",
                finalResponse = errMsg,
                responseSource = "ERROR_ENGINE_NOT_READY",
                fallbackTriggered = false
            )
            _uiState.value = _uiState.value.copy(
                currentAction = action,
                error = errMsg
            )
            voiceStreamListener?.onError(errMsg)
            return
        }

        lastFailedRequest = null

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
                .filter { it.content.isNotBlank() && (it.sender == "user" || it.sender == "assistant") }
                .takeLast(12)
                .map { it.sender to it.content }
        }

        val enrichedContext = context.copy(
            currentAction = action,
            conversationHistory = priorHistory
        )

        val userMsg = ChatMessage(sender = "user", content = trimmed, requestId = requestId)
        val assistantMsgId = UUID.randomUUID().toString()
        val initialAssistantMsg = ChatMessage(
            id = assistantMsgId,
            sender = "assistant",
            content = "",
            isStreaming = true,
            requestId = requestId
        )

        val boundedMessages = (_uiState.value.messages + userMsg + initialAssistantMsg).takeLast(100)
        _uiState.value = _uiState.value.copy(
            currentMode = mappedMode,
            currentAction = action,
            currentLessonId = context.lessonId,
            isQuizActive = nextQuizActive,
            lastSelectionHash = selectionHash,
            hintLevel = nextHintLevel,
            messages = boundedMessages,
            draftInput = "",
            isGenerating = true,
            error = null
        )

        val codeCtx = PromptTemplates.buildCodeAIContext(enrichedContext)
        runCatching {
            android.util.Log.d(
                "PyMentorCodeAI",
                buildString {
                    appendLine("AI_ACTION: ${codeCtx.action}")
                    appendLine("EDITOR_FILE: ${codeCtx.fileName}")
                    appendLine("LIVE_EDITOR_CODE:")
                    appendLine(codeCtx.selectedCode ?: codeCtx.userCode.ifBlank { "<EMPTY>" })
                    appendLine("LESSON_SAMPLE_CODE:")
                    appendLine(codeCtx.lessonSampleCode ?: "<NONE>")
                    appendLine("CONTEXT_SOURCE: ${codeCtx.contextSource}")
                    append("REQUEST_ID: $requestId")
                }
            )
        }
        val isAnsweringActiveQuiz = action == AiAction.CHAT && _uiState.value.isQuizActive
        val structured = PromptTemplates.buildStructuredRequest(
            context = enrichedContext,
            userMessage = trimmed,
            hintLevel = nextHintLevel,
            isQuizActive = isAnsweringActiveQuiz
        )
        val prompt = PromptTemplates.buildActionPrompt(
            context = enrichedContext,
            userMessage = trimmed,
            hintLevel = nextHintLevel,
            isQuizActive = isAnsweringActiveQuiz
        )
        executePromptStream(
            prompt = prompt,
            userMsg = userMsg,
            assistantMsgId = assistantMsgId,
            requestId = requestId,
            structured = structured,
            historyCount = priorHistory.size
        )
    }

    fun retryLastFailedRequest(): Boolean {
        val failed = lastFailedRequest ?: return false
        runIdeAction(failed.action, failed.userText, failed.context)
        return true
    }

    fun startNewConversation() {
        lastFailedRequest = null
        clearChat()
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

        val requestId = UUID.randomUUID().toString().take(8)
        activeRequestIdRef.set(requestId)

        val userMsg = ChatMessage(sender = "user", content = trimmed, requestId = requestId)
        val assistantMsgId = UUID.randomUUID().toString()
        val initialAssistantMsg = ChatMessage(
            id = assistantMsgId,
            sender = "assistant",
            content = "",
            isStreaming = true,
            requestId = requestId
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
        executePromptStream(
            prompt = prompt,
            userMsg = userMsg,
            assistantMsgId = assistantMsgId,
            requestId = requestId,
            structured = com.pymentor.ai.prompts.StructuredPromptRequest(
                systemInstructions = "TutorMode=${_uiState.value.currentMode}",
                userMessage = trimmed,
                editorCode = selectedCode.ifBlank { contextCode }.takeIf { it.isNotBlank() },
                conversationHistory = priorHistory.takeLast(12)
            ),
            historyCount = priorHistory.size
        )
    }

    private fun executePromptStream(
        prompt: String,
        userMsg: ChatMessage,
        assistantMsgId: String,
        requestId: String,
        structured: com.pymentor.ai.prompts.StructuredPromptRequest,
        historyCount: Int
    ) {
        currentStreamJob = scope.launch(ioDispatcher) {
            onPersistMessage(userMsg)
            val builder = StringBuilder()
            val inferenceStartMs = System.currentTimeMillis()
            try {
                inferenceEngine.generateStream(prompt, InferenceParams()).collect { chunk ->
                    if (activeRequestIdRef.get() != requestId) return@collect
                    builder.append(chunk.token)
                    val currentContent = builder.toString()
                    voiceStreamListener?.onToken(chunk.token)
                    _uiState.value = _uiState.value.copy(
                        messages = _uiState.value.messages.map { msg ->
                            if (msg.id == assistantMsgId && msg.requestId == requestId) {
                                msg.copy(content = currentContent, isStreaming = !chunk.isFinished)
                            } else msg
                        }
                    )
                }
                if (activeRequestIdRef.get() != requestId) return@launch
                val inferenceEndMs = System.currentTimeMillis()
                val rawResponse = builder.toString()
                val finalAssistant = _uiState.value.messages.firstOrNull { it.id == assistantMsgId }
                val finalDisplay = finalAssistant?.content?.takeIf { it.isNotBlank() } ?: rawResponse

                logDiagnostics(
                    requestId = requestId,
                    userTranscript = userMsg.content,
                    structured = structured,
                    historyCount = historyCount,
                    payload = prompt,
                    inferenceStartMs = inferenceStartMs,
                    inferenceEndMs = inferenceEndMs,
                    rawResponse = rawResponse,
                    finalResponse = finalDisplay,
                    responseSource = activeInferenceEngineName,
                    fallbackTriggered = false
                )

                if (finalDisplay.isNotBlank()) {
                    onPersistMessage((finalAssistant ?: ChatMessage(id = assistantMsgId, sender = "assistant", content = finalDisplay, requestId = requestId)).copy(isStreaming = false))
                    voiceStreamListener?.onCompleted(finalDisplay)
                } else {
                    val emptyErr = "AI model returned an empty response. Please try again."
                    _uiState.value = _uiState.value.copy(error = emptyErr)
                    voiceStreamListener?.onError(emptyErr)
                }
            } catch (_: CancellationException) {
                // Normal cancellation via stopGeneration() or superseded request
            } catch (e: Exception) {
                if (activeRequestIdRef.get() != requestId) return@launch
                val inferenceEndMs = System.currentTimeMillis()
                val errMsg = e.localizedMessage ?: "Generation interrupted"
                logDiagnostics(
                    requestId = requestId,
                    userTranscript = userMsg.content,
                    structured = structured,
                    historyCount = historyCount,
                    payload = prompt,
                    inferenceStartMs = inferenceStartMs,
                    inferenceEndMs = inferenceEndMs,
                    rawResponse = builder.toString(),
                    finalResponse = errMsg,
                    responseSource = "ERROR_EXCEPTION",
                    fallbackTriggered = false
                )
                voiceStreamListener?.onError(errMsg)
                _uiState.value = _uiState.value.copy(
                    error = errMsg,
                    isGenerating = false,
                    messages = _uiState.value.messages.map { msg ->
                        if (msg.id == assistantMsgId) msg.copy(isStreaming = false) else msg
                    }
                )
            } finally {
                if (activeRequestIdRef.compareAndSet(requestId, null)) {
                    _uiState.value = _uiState.value.copy(
                        isGenerating = false,
                        messages = _uiState.value.messages.map { msg ->
                            if (msg.id == assistantMsgId) msg.copy(isStreaming = false) else msg
                        }
                    )
                }
            }
        }
    }

    private fun logDiagnostics(
        requestId: String,
        userTranscript: String,
        structured: com.pymentor.ai.prompts.StructuredPromptRequest,
        historyCount: Int,
        payload: String,
        inferenceStartMs: Long,
        inferenceEndMs: Long,
        rawResponse: String,
        finalResponse: String,
        responseSource: String,
        fallbackTriggered: Boolean
    ) {
        runCatching {
            android.util.Log.d(
                "PyMentorVoiceAI",
                buildString {
                    appendLine("VOICE_REQUEST_ID=$requestId")
                    appendLine("USER_TRANSCRIPT=${userTranscript.take(200)}")
                    appendLine("SELECTED_MODEL=$selectedModelName")
                    appendLine("INFERENCE_ENGINE=$activeInferenceEngineName")
                    appendLine("SYSTEM_PROMPT=${structured.systemInstructions.take(160).replace('\n', ' ')}")
                    appendLine("LESSON_CONTEXT=${structured.currentLesson ?: "none"}")
                    appendLine("EDITOR_CONTEXT=${structured.editorCode?.take(120)?.replace('\n', ' ') ?: "none"}")
                    appendLine("CONVERSATION_HISTORY_COUNT=$historyCount")
                    appendLine("REQUEST_PAYLOAD_CHARS=${payload.length}")
                    appendLine("INFERENCE_START=$inferenceStartMs")
                    appendLine("INFERENCE_END=$inferenceEndMs")
                    appendLine("RAW_MODEL_RESPONSE=${rawResponse.take(200).replace('\n', ' ')}")
                    appendLine("FINAL_DISPLAY_RESPONSE=${finalResponse.take(200).replace('\n', ' ')}")
                    appendLine("RESPONSE_SOURCE=$responseSource")
                    append("FALLBACK_TRIGGERED=$fallbackTriggered")
                }
            )
        }
    }

    fun stopGeneration() {
        activeRequestIdRef.set(null)
        currentStreamJob?.cancel()
        currentStreamJob = null
        _uiState.value = _uiState.value.copy(
            isGenerating = false,
            messages = _uiState.value.messages.map { it.copy(isStreaming = false) }
        )
        scope.launch {
            inferenceEngine.cancelGeneration()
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
