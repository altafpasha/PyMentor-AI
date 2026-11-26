package com.pymentor.ai.feature.tutor

import com.pymentor.ai.runtime.AiInferenceEngine
import com.pymentor.ai.runtime.EngineState
import com.pymentor.ai.runtime.InferenceParams
import com.pymentor.ai.prompts.PromptTemplates
import com.pymentor.ai.prompts.TutorMode
import kotlinx.coroutines.*
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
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
    val isGenerating: Boolean = false,
    val hintLevel: Int = 1,
    val error: String? = null
)

class TutorOrchestrator(
    private val inferenceEngine: AiInferenceEngine,
    private val scope: CoroutineScope,
    private val ioDispatcher: CoroutineDispatcher = Dispatchers.IO
) {

    private val _uiState = MutableStateFlow(TutorChatState())
    val uiState: StateFlow<TutorChatState> = _uiState.asStateFlow()

    private var currentStreamJob: Job? = null

    fun setMode(mode: TutorMode) {
        _uiState.value = _uiState.value.copy(currentMode = mode, hintLevel = 1)
    }

    fun incrementHintLevel() {
        val current = _uiState.value.hintLevel
        _uiState.value = _uiState.value.copy(hintLevel = (current + 1).coerceAtMost(3))
    }

    fun sendMessage(
        userText: String,
        contextCode: String = "",
        fileName: String = "main.py",
        cursorLine: Int = 1,
        selectedCode: String = "",
        errorOutput: String = ""
    ) {
        if (userText.isBlank()) return
        if (inferenceEngine.state.value != EngineState.Ready) {
            _uiState.value = _uiState.value.copy(error = "No local AI model loaded. Download or load a compatible model in the Models catalog.")
            return
        }

        val userMsg = ChatMessage(sender = "user", content = userText)
        val assistantMsgId = UUID.randomUUID().toString()
        val initialAssistantMsg = ChatMessage(id = assistantMsgId, sender = "assistant", content = "", isStreaming = true)

        val updatedMessages = _uiState.value.messages + userMsg + initialAssistantMsg
        _uiState.value = _uiState.value.copy(messages = updatedMessages, isGenerating = true, error = null)

        val historyPairs = _uiState.value.messages.map { it.sender to it.content }
        val prompt = PromptTemplates.buildPrompt(
            mode = _uiState.value.currentMode,
            userMessage = userText,
            contextCode = contextCode,
            hintLevel = _uiState.value.hintLevel,
            chatHistory = historyPairs,
            fileName = fileName,
            cursorLine = cursorLine,
            selectedCode = selectedCode,
            errorOutput = errorOutput
        )

        currentStreamJob = scope.launch(ioDispatcher) {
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
            } catch (e: Exception) {
                _uiState.value = _uiState.value.copy(
                    error = e.localizedMessage ?: "Generation interrupted",
                    isGenerating = false
                )
            } finally {
                _uiState.value = _uiState.value.copy(isGenerating = false)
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
        _uiState.value = _uiState.value.copy(messages = emptyList(), error = null)
    }
}
