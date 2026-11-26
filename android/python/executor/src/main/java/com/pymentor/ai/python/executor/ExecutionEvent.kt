package com.pymentor.ai.python.executor

import kotlinx.serialization.Serializable

sealed interface ExecutionEvent {
    object Started : ExecutionEvent
    data class StdOut(val line: String) : ExecutionEvent
    data class StdErr(val line: String) : ExecutionEvent
    data class Completed(val exitCode: Int, val durationMs: Long) : ExecutionEvent
    data class Timeout(val timeoutSeconds: Long) : ExecutionEvent
    object Cancelled : ExecutionEvent
    data class Error(val message: String, val throwable: Throwable? = null) : ExecutionEvent
}
