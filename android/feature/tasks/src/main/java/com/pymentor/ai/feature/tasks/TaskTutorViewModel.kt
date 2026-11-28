package com.pymentor.ai.feature.tasks

import android.util.Log
import com.pymentor.ai.core.model.TaskChallenge
import com.pymentor.ai.core.model.TaskEvaluationResult
import com.pymentor.ai.prompts.PromptTemplates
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

enum class SectionVisibility {
    EXPANDED,
    COLLAPSED,
    HIDDEN
}

enum class TaskTutorPanelState {
    HIDDEN,
    EXPANDED,
    COLLAPSED
}

enum class TaskTutorDisplayState {
    HIDDEN,
    EXPANDED,
    COLLAPSED,
    LOADING
}

enum class TaskTutorErrorKind {
    MODEL_UNLOADED,
    MODEL_LOADING,
    INFERENCE_FAILED,
    EMPTY_RESPONSE
}

data class TaskTutorUiState(
    val taskCardState: SectionVisibility = SectionVisibility.EXPANDED,
    val hintState: SectionVisibility = SectionVisibility.HIDDEN,
    val hintRevealed: Boolean = false,
    val hintUsageCount: Int = 0,
    val panelState: TaskTutorPanelState = TaskTutorPanelState.HIDDEN,
    val isLoading: Boolean = false,
    val responseText: String = "",
    val errorMessage: String? = null,
    val errorKind: TaskTutorErrorKind? = null,
    val lastTaskId: String? = null,
    val lastContextSignature: String? = null,
    val hintStep: Int = 1
) {
    val displayState: TaskTutorDisplayState
        get() = when {
            panelState == TaskTutorPanelState.HIDDEN -> TaskTutorDisplayState.HIDDEN
            panelState == TaskTutorPanelState.COLLAPSED -> TaskTutorDisplayState.COLLAPSED
            isLoading -> TaskTutorDisplayState.LOADING
            else -> TaskTutorDisplayState.EXPANDED
        }
}

class TaskTutorViewModel(
    private val inferenceEngine: AiInferenceEngine,
    private val scope: CoroutineScope,
    private val ioDispatcher: CoroutineDispatcher = Dispatchers.IO,
    private val logger: (String) -> Unit = { msg -> Log.d(TAG, msg) }
) {
    companion object {
        const val TAG = "PYMENTOR_TASK_TUTOR"
    }

    private val _uiState = MutableStateFlow(TaskTutorUiState())
    val uiState: StateFlow<TaskTutorUiState> = _uiState.asStateFlow()

    private var activeJob: Job? = null

    fun askAiTutor(
        task: TaskChallenge,
        userCode: String,
        evaluationResult: TaskEvaluationResult?,
        followUpQuestion: String? = null,
        forceRefresh: Boolean = false,
        lessonContext: String? = null
    ) {
        logger("ASK AI TUTOR clicked for task=${task.id}, followUp=${!followUpQuestion.isNullOrBlank()}")

        val current = _uiState.value
        if (current.isLoading) {
            logger("Duplicate ASK AI TUTOR request ignored while inference is running")
            if (current.panelState == TaskTutorPanelState.HIDDEN) {
                _uiState.value = current.copy(panelState = TaskTutorPanelState.EXPANDED)
            }
            return
        }

        val signature = buildSignature(task.id, userCode, evaluationResult)
        if (!forceRefresh &&
            followUpQuestion.isNullOrBlank() &&
            current.panelState == TaskTutorPanelState.HIDDEN &&
            current.responseText.isNotBlank() &&
            current.errorMessage == null &&
            current.lastContextSignature == signature
        ) {
            logger("Restoring cached AI Tutor response for task=${task.id}")
            _uiState.value = current.copy(panelState = TaskTutorPanelState.EXPANDED)
            return
        }

        val engineState = inferenceEngine.state.value
        logger("Model readiness check: $engineState")
        when (engineState) {
            is EngineState.Unloaded -> {
                logger("Model unloaded; showing actionable error")
                _uiState.value = current.copy(
                    panelState = TaskTutorPanelState.EXPANDED,
                    isLoading = false,
                    errorKind = TaskTutorErrorKind.MODEL_UNLOADED,
                    errorMessage = "Load a compatible local model to use AI Tutor."
                )
                return
            }
            is EngineState.Loading -> {
                logger("Model currently loading")
                _uiState.value = current.copy(
                    panelState = TaskTutorPanelState.EXPANDED,
                    isLoading = false,
                    errorKind = TaskTutorErrorKind.MODEL_LOADING,
                    errorMessage = "Your model is still loading. Try again shortly."
                )
                return
            }
            is EngineState.Error -> {
                logger("Model in error state: ${engineState.message}")
                _uiState.value = current.copy(
                    panelState = TaskTutorPanelState.EXPANDED,
                    isLoading = false,
                    errorKind = TaskTutorErrorKind.INFERENCE_FAILED,
                    errorMessage = "The local AI couldn't generate a response. Try again."
                )
                return
            }
            EngineState.Stopping -> {
                logger("Model is stopping previous generation")
                _uiState.value = current.copy(
                    panelState = TaskTutorPanelState.EXPANDED,
                    isLoading = false,
                    errorKind = TaskTutorErrorKind.MODEL_LOADING,
                    errorMessage = "Your previous response is finishing. Try again shortly."
                )
                return
            }
            EngineState.Ready, EngineState.Generating -> Unit
        }

        val prompt = PromptTemplates.buildTaskTutorPrompt(
            taskTitle = task.title,
            taskDifficulty = task.difficulty,
            taskTopic = task.topic,
            taskInstructions = task.instructions,
            userCode = userCode,
            testPassed = evaluationResult?.isPassed,
            expectedOutput = evaluationResult?.expectedOutput ?: task.expectedOutput,
            actualOutput = evaluationResult?.actualOutput ?: "",
            feedbackMessage = evaluationResult?.feedbackMessage ?: "",
            previousHints = task.hints.take(current.hintStep),
            followUpQuestion = followUpQuestion,
            lessonContext = lessonContext
        )
        logger("Task context constructed (promptChars=${prompt.length})")

        _uiState.value = current.copy(
            panelState = TaskTutorPanelState.EXPANDED,
            isLoading = true,
            responseText = "",
            errorMessage = null,
            errorKind = null,
            lastTaskId = task.id,
            lastContextSignature = signature
        )

        activeJob = scope.launch(ioDispatcher) {
            val builder = StringBuilder()
            try {
                logger("Inference started for task=${task.id}")
                inferenceEngine.generateStream(prompt, InferenceParams()).collect { chunk ->
                    builder.append(chunk.token)
                    val cleaned = stripReasoning(builder.toString())
                    _uiState.value = _uiState.value.copy(responseText = cleaned)
                }
                val finalResponse = stripReasoning(builder.toString()).trim()
                if (finalResponse.isEmpty()) {
                    logger("Inference completed with empty response")
                    _uiState.value = _uiState.value.copy(
                        isLoading = false,
                        errorKind = TaskTutorErrorKind.EMPTY_RESPONSE,
                        errorMessage = "The local AI couldn't generate a response. Try again."
                    )
                } else {
                    logger("Inference completed (${finalResponse.length} chars); UI state updated")
                    _uiState.value = _uiState.value.copy(
                        isLoading = false,
                        responseText = finalResponse,
                        errorMessage = null,
                        errorKind = null
                    )
                }
            } catch (_: CancellationException) {
                logger("Inference cancelled")
                _uiState.value = _uiState.value.copy(isLoading = false)
            } catch (e: Exception) {
                logger("Inference failed: ${e.message}")
                _uiState.value = _uiState.value.copy(
                    isLoading = false,
                    errorKind = TaskTutorErrorKind.INFERENCE_FAILED,
                    errorMessage = "The local AI couldn't generate a response. Try again."
                )
            }
        }
    }

    fun restorePersistedTaskState(
        taskId: String,
        hintRevealed: Boolean,
        hintUsageCount: Int,
        lastTutorResponse: String
    ) {
        _uiState.value = _uiState.value.copy(
            lastTaskId = taskId,
            hintRevealed = hintRevealed,
            hintUsageCount = hintUsageCount,
            responseText = lastTutorResponse
        )
    }

    fun toggleTaskCardCollapse() {
        val current = _uiState.value
        val next = when (current.taskCardState) {
            SectionVisibility.EXPANDED -> SectionVisibility.COLLAPSED
            SectionVisibility.COLLAPSED -> SectionVisibility.EXPANDED
            SectionVisibility.HIDDEN -> SectionVisibility.EXPANDED
        }
        _uiState.value = current.copy(taskCardState = next)
    }

    fun hideTaskCard() {
        _uiState.value = _uiState.value.copy(taskCardState = SectionVisibility.HIDDEN)
    }

    fun showTaskCard() {
        _uiState.value = _uiState.value.copy(taskCardState = SectionVisibility.EXPANDED)
    }

    fun showHint() {
        val current = _uiState.value
        val newUsageCount = if (current.hintRevealed) current.hintUsageCount else current.hintUsageCount + 1
        _uiState.value = current.copy(
            hintState = SectionVisibility.EXPANDED,
            hintRevealed = true,
            hintUsageCount = newUsageCount
        )
    }

    fun toggleHintCollapse() {
        val current = _uiState.value
        val next = when (current.hintState) {
            SectionVisibility.EXPANDED -> SectionVisibility.COLLAPSED
            SectionVisibility.COLLAPSED -> SectionVisibility.EXPANDED
            SectionVisibility.HIDDEN -> SectionVisibility.EXPANDED
        }
        _uiState.value = current.copy(hintState = next)
    }

    fun hideHint() {
        _uiState.value = _uiState.value.copy(hintState = SectionVisibility.HIDDEN)
    }

    fun enterEditorFocusMode() {
        val current = _uiState.value
        val nextTask = if (current.taskCardState == SectionVisibility.EXPANDED) SectionVisibility.COLLAPSED else current.taskCardState
        val nextHint = if (current.hintState == SectionVisibility.EXPANDED) SectionVisibility.COLLAPSED else current.hintState
        val nextTutor = if (current.panelState == TaskTutorPanelState.EXPANDED) TaskTutorPanelState.COLLAPSED else current.panelState
        if (nextTask != current.taskCardState || nextHint != current.hintState || nextTutor != current.panelState) {
            logger("Editor focused: auto-compacting expanded sections")
            _uiState.value = current.copy(
                taskCardState = nextTask,
                hintState = nextHint,
                panelState = nextTutor
            )
        }
    }

    fun toggleCollapse() {
        val current = _uiState.value
        val next = when (current.panelState) {
            TaskTutorPanelState.EXPANDED -> TaskTutorPanelState.COLLAPSED
            TaskTutorPanelState.COLLAPSED -> TaskTutorPanelState.EXPANDED
            TaskTutorPanelState.HIDDEN -> TaskTutorPanelState.HIDDEN
        }
        logger("Toggle collapse: ${current.panelState} -> $next")
        _uiState.value = current.copy(panelState = next)
    }

    fun expandCard() {
        if (_uiState.value.panelState != TaskTutorPanelState.EXPANDED) {
            logger("Expanding AI Tutor card from memory")
            _uiState.value = _uiState.value.copy(panelState = TaskTutorPanelState.EXPANDED)
        }
    }

    fun closeCard() {
        logger("Closing AI Tutor card (non-destructive; preserving response and task state)")
        _uiState.value = _uiState.value.copy(panelState = TaskTutorPanelState.HIDDEN)
    }

    fun cancelInference() {
        scope.launch {
            inferenceEngine.cancelGeneration()
            activeJob?.cancel()
            _uiState.value = _uiState.value.copy(isLoading = false)
        }
    }

    private fun buildSignature(
        taskId: String,
        userCode: String,
        evaluationResult: TaskEvaluationResult?
    ): String {
        val evalPart = evaluationResult?.let {
            "${it.isPassed}:${it.actualOutput}:${it.feedbackMessage}"
        } ?: "NOT_RUN"
        return "$taskId|${userCode.hashCode()}|$evalPart"
    }

    private fun stripReasoning(text: String): String {
        val closed = text.replace(Regex("<think>[\\s\\S]*?</think>"), "")
        val openIdx = closed.indexOf("<think>")
        return if (openIdx != -1) closed.substring(0, openIdx).trim() else closed.trim()
    }
}
