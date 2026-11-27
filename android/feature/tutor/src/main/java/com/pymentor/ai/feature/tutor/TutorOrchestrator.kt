package com.pymentor.ai.feature.tutor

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
    val messages: List<ChatMessage> = emptyList(),
    val draftInput: String = "",
    val isGenerating: Boolean = false,
    val hintLevel: Int = 1,
    val error: String? = null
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

        currentStreamJob = scope.launch(ioDispatcher) {
            onPersistMessage(userMsg)
            val builder = StringBuilder()
            try {
                inferenceEngine.generateStream(prompt, InferenceParams()).collect { chunk ->
                    builder.append(chunk.token)
                    val currentContent = builder.toString()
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
                    onPersistMessage(finalAssistant.copy(isStreaming = false))
                }
            } catch (_: CancellationException) {
                // Normal cancellation via stopGeneration()
            } catch (e: Exception) {
                _uiState.value = _uiState.value.copy(
                    error = e.localizedMessage ?: "Generation interrupted",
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
