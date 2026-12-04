package com.pymentor.ai.python.executor

enum class ExecutionLifecycleState {
    IDLE,
    RUNNING,
    WAITING_FOR_INPUT,
    COMPLETED,
    ERROR,
    STOPPED
}

sealed interface ExecutionEvent {
    object Started : ExecutionEvent
    data class StdOut(val line: String) : ExecutionEvent
    data class StdErr(val line: String) : ExecutionEvent
    data class OutputChunk(val text: String, val isError: Boolean = false) : ExecutionEvent
    data class WaitingForInput(val prompt: String = "") : ExecutionEvent
    data class Completed(val exitCode: Int, val durationMs: Long) : ExecutionEvent
    data class Timeout(val timeoutSeconds: Long) : ExecutionEvent
    object Cancelled : ExecutionEvent
    data class Error(val message: String, val throwable: Throwable? = null) : ExecutionEvent
}
