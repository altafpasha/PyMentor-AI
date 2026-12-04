package com.pymentor.ai.python

import android.content.Context
import com.chaquo.python.Python
import com.chaquo.python.android.AndroidPlatform
import com.pymentor.ai.python.executor.ExecutionEvent
import com.pymentor.ai.python.executor.PythonExecutor
import com.pymentor.ai.python.sandbox.AiExecutionGuard
import com.pymentor.ai.python.sandbox.SandboxGuard
import kotlinx.coroutines.*
import kotlinx.coroutines.channels.ProducerScope
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.channelFlow
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.flowOn
import java.io.File
import java.util.concurrent.LinkedBlockingQueue
import java.util.concurrent.atomic.AtomicBoolean
import java.util.concurrent.atomic.AtomicLong
import java.util.concurrent.atomic.AtomicReference

class AndroidPythonExecutor(
    private val context: Context,
    private val ioDispatcher: CoroutineDispatcher = Dispatchers.IO
) : PythonExecutor {

    internal sealed interface InputSignal {
        data class Line(val text: String) : InputSignal
        object Eof : InputSignal
        object Cancelled : InputSignal
        object TimedOut : InputSignal
    }

    /**
     * Public bridge object accessed by Chaquopy (`pymentor_runner.py`).
     * Methods are called on the Python worker thread.
     */
    class InteractiveBridge(
        private val scope: ProducerScope<ExecutionEvent>
    ) {
        internal val inputQueue = LinkedBlockingQueue<InputSignal>()
        internal val cancelled = AtomicBoolean(false)
        internal val timedOut = AtomicBoolean(false)
        internal val waitingForInput = AtomicBoolean(false)
        internal val activeElapsedMs = AtomicLong(0L)

        fun onStdout(text: String) {
            if (text.isNotEmpty() && !cancelled.get() && !timedOut.get()) {
                scope.trySend(ExecutionEvent.OutputChunk(text, isError = false))
            }
        }

        fun onStderr(text: String) {
            if (text.isNotEmpty() && !cancelled.get() && !timedOut.get()) {
                scope.trySend(ExecutionEvent.OutputChunk(text, isError = true))
            }
        }

        fun requestInput(prompt: String): String? {
            if (cancelled.get() || timedOut.get()) return null
            waitingForInput.set(true)
            scope.trySend(ExecutionEvent.WaitingForInput(prompt))
            return try {
                when (val signal = inputQueue.take()) {
                    is InputSignal.Line -> signal.text
                    is InputSignal.Eof -> null
                    is InputSignal.Cancelled -> null
                    is InputSignal.TimedOut -> null
                }
            } catch (_: InterruptedException) {
                null
            } finally {
                waitingForInput.set(false)
            }
        }

        fun isCancelled(): Boolean = cancelled.get()

        fun isTimedOut(): Boolean = timedOut.get()
    }

    private val currentSessionRef = AtomicReference<InteractiveBridge?>(null)

    private fun ensurePythonStarted() {
        if (!Python.isStarted()) {
            Python.start(AndroidPlatform(context.applicationContext))
        }
    }

    override fun executeScript(
        code: String,
        workspaceDir: File,
        timeoutSeconds: Long,
        isAiGenerated: Boolean,
        confirmedByUser: Boolean
    ): Flow<ExecutionEvent> = channelFlow {
        try {
            AiExecutionGuard.verifyExecutionPermission(isAiGenerated, confirmedByUser)
        } catch (se: SecurityException) {
            send(ExecutionEvent.Error(se.localizedMessage ?: "AI code security policy violation", se))
            return@channelFlow
        }

        val sanitized = try {
            SandboxGuard.sanitizeScriptContent(code)
        } catch (e: Exception) {
            send(ExecutionEvent.Error(e.localizedMessage ?: "Invalid script", e))
            return@channelFlow
        }

        if (!workspaceDir.exists()) workspaceDir.mkdirs()

        // Terminate any lingering previous session so input never leaks across runs.
        terminateActiveExecution()

        val session = InteractiveBridge(this)
        currentSessionRef.set(session)

        val startTime = System.currentTimeMillis()
        send(ExecutionEvent.Started)

        // Active-time watchdog: only counts running time, pauses while waiting for student input.
        val watchdogJob = launch(ioDispatcher) {
            val maxActiveMs = timeoutSeconds * 1000L
            while (isActive && !session.cancelled.get() && !session.timedOut.get()) {
                delay(100L)
                if (!session.waitingForInput.get()) {
                    val elapsed = session.activeElapsedMs.addAndGet(100L)
                    if (elapsed >= maxActiveMs) {
                        session.timedOut.set(true)
                        session.inputQueue.offer(InputSignal.TimedOut)
                        break
                    }
                }
            }
        }

        try {
            val exitCode = withContext(ioDispatcher) {
                ensurePythonStarted()
                val py = Python.getInstance()
                val runner = py.getModule("pymentor_runner")
                runner.callAttr("run_code_interactive", sanitized, workspaceDir.absolutePath, session).toInt()
            }

            watchdogJob.cancel()

            when {
                session.cancelled.get() -> send(ExecutionEvent.Cancelled)
                session.timedOut.get() -> send(ExecutionEvent.Timeout(timeoutSeconds))
                else -> {
                    val duration = System.currentTimeMillis() - startTime
                    send(ExecutionEvent.Completed(exitCode, duration))
                }
            }
        } catch (ce: CancellationException) {
            session.cancelled.set(true)
            session.inputQueue.offer(InputSignal.Cancelled)
            send(ExecutionEvent.Cancelled)
        } catch (e: Exception) {
            if (session.cancelled.get()) {
                send(ExecutionEvent.Cancelled)
            } else if (session.timedOut.get()) {
                send(ExecutionEvent.Timeout(timeoutSeconds))
            } else {
                send(ExecutionEvent.Error(e.localizedMessage ?: "Python runtime error", e))
            }
        } finally {
            watchdogJob.cancel()
            session.cancelled.set(true)
            session.inputQueue.clear()
            currentSessionRef.compareAndSet(session, null)
        }
    }.flowOn(ioDispatcher)

    override fun executeFile(
        file: File,
        workspaceDir: File,
        timeoutSeconds: Long
    ): Flow<ExecutionEvent> = flow {
        try {
            SandboxGuard.ensurePathInWorkspace(file, workspaceDir)
        } catch (se: SecurityException) {
            emit(ExecutionEvent.Error(se.localizedMessage ?: "Path traversal detected", se))
            return@flow
        }

        if (!file.exists()) {
            emit(ExecutionEvent.Error("File not found: ${file.name}"))
            return@flow
        }

        executeScript(file.readText(), workspaceDir, timeoutSeconds).collect {
            emit(it)
        }
    }.flowOn(ioDispatcher)

    override fun sendInput(input: String) {
        val session = currentSessionRef.get() ?: return
        if (!session.cancelled.get() && !session.timedOut.get()) {
            session.inputQueue.offer(InputSignal.Line(input))
        }
    }

    override fun sendEof() {
        val session = currentSessionRef.get() ?: return
        if (!session.cancelled.get() && !session.timedOut.get()) {
            session.inputQueue.offer(InputSignal.Eof)
        }
    }

    override fun terminateActiveExecution() {
        val session = currentSessionRef.getAndSet(null) ?: return
        session.cancelled.set(true)
        session.inputQueue.clear()
        session.inputQueue.offer(InputSignal.Cancelled)
    }
}
