package com.pymentor.ai.python.executor

import com.pymentor.ai.python.sandbox.AiExecutionGuard
import com.pymentor.ai.python.sandbox.SandboxGuard
import kotlinx.coroutines.*
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.channelFlow
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.flowOn
import java.io.BufferedReader
import java.io.BufferedWriter
import java.io.File
import java.io.InputStreamReader
import java.io.OutputStreamWriter
import java.util.concurrent.TimeUnit
import java.util.concurrent.atomic.AtomicBoolean
import java.util.concurrent.atomic.AtomicReference

interface PythonExecutor {
    fun executeScript(
        code: String,
        workspaceDir: File,
        timeoutSeconds: Long = 10,
        isAiGenerated: Boolean = false,
        confirmedByUser: Boolean = false
    ): Flow<ExecutionEvent>

    fun executeFile(
        file: File,
        workspaceDir: File,
        timeoutSeconds: Long = 10
    ): Flow<ExecutionEvent>

    fun sendInput(input: String) {}

    fun sendEof() {}

    fun terminateActiveExecution()
}

class DefaultPythonExecutor(
    private val pythonExecutable: String = resolvePythonBinary(),
    private val ioDispatcher: CoroutineDispatcher = Dispatchers.IO
) : PythonExecutor {

    companion object {
        fun resolvePythonBinary(): String {
            val candidates = listOf(
                System.getenv("PYTHON_BIN"),
                "/opt/homebrew/bin/python3",
                "/usr/bin/python3",
                "python3",
                "python"
            )
            for (c in candidates) {
                if (!c.isNullOrBlank()) {
                    val f = File(c)
                    if (f.exists() && f.canExecute()) return c
                }
            }
            return "python3"
        }
    }

    private val currentProcessRef = AtomicReference<Process?>(null)
    private val currentStdinWriterRef = AtomicReference<BufferedWriter?>(null)
    private val isCancelled = AtomicBoolean(false)

    override fun executeScript(
        code: String,
        workspaceDir: File,
        timeoutSeconds: Long,
        isAiGenerated: Boolean,
        confirmedByUser: Boolean
    ): Flow<ExecutionEvent> = flow {
        // 1. Enforce AI safety policy
        try {
            AiExecutionGuard.verifyExecutionPermission(isAiGenerated, confirmedByUser)
        } catch (se: SecurityException) {
            emit(ExecutionEvent.Error(se.localizedMessage ?: "AI code security policy violation", se))
            return@flow
        }

        // 2. Validate script size
        val sanitized = try {
            SandboxGuard.sanitizeScriptContent(code)
        } catch (e: Exception) {
            emit(ExecutionEvent.Error(e.localizedMessage ?: "Invalid script", e))
            return@flow
        }

        if (!workspaceDir.exists()) workspaceDir.mkdirs()

        // Write to temporary runner file inside workspace
        val runnerFile = File(workspaceDir, ".pymentor_runner.py")
        try {
            runnerFile.writeText(sanitized)
            executeFile(runnerFile, workspaceDir, timeoutSeconds).collect {
                emit(it)
            }
        } finally {
            if (runnerFile.exists()) runnerFile.delete()
        }
    }.flowOn(ioDispatcher)

    override fun executeFile(
        file: File,
        workspaceDir: File,
        timeoutSeconds: Long
    ): Flow<ExecutionEvent> = channelFlow {
        // Ensure path remains inside workspace
        try {
            SandboxGuard.ensurePathInWorkspace(file, workspaceDir)
        } catch (se: SecurityException) {
            send(ExecutionEvent.Error(se.localizedMessage ?: "Path traversal detected", se))
            return@channelFlow
        }

        val startTime = System.currentTimeMillis()
        send(ExecutionEvent.Started)

        var process: Process? = null
        try {
            val pb = ProcessBuilder(pythonExecutable, "-u", file.name)
            pb.directory(workspaceDir)
            val env = pb.environment()
            env["PYTHONUNBUFFERED"] = "1"
            env["PYTHONDONTWRITEBYTECODE"] = "1"
            env["PYTHONIOENCODING"] = "utf-8"

            isCancelled.set(false)
            process = pb.start()
            currentProcessRef.set(process)
            currentStdinWriterRef.set(
                BufferedWriter(OutputStreamWriter(process!!.outputStream, Charsets.UTF_8))
            )

            val timedOut = AtomicBoolean(false)

            // Stdout reader
            val stdoutJob = launch(ioDispatcher) {
                try {
                    val reader = BufferedReader(InputStreamReader(process!!.inputStream, Charsets.UTF_8))
                    var line: String? = null
                    while (isActive && reader.readLine().also { line = it } != null) {
                        send(ExecutionEvent.StdOut(line!!))
                    }
                } catch (_: Exception) {
                    // Stream closed on process termination/cancellation
                }
            }

            // Stderr reader
            val stderrJob = launch(ioDispatcher) {
                try {
                    val reader = BufferedReader(InputStreamReader(process!!.errorStream, Charsets.UTF_8))
                    var line: String? = null
                    while (isActive && reader.readLine().also { line = it } != null) {
                        send(ExecutionEvent.StdErr(line!!))
                    }
                } catch (_: Exception) {
                    // Stream closed on process termination/cancellation
                }
            }

            // Timeout watchdog
            val watchdogJob = launch(ioDispatcher) {
                delay(timeoutSeconds * 1000)
                if (process!!.isAlive && !isCancelled.get()) {
                    timedOut.set(true)
                    process!!.destroyForcibly()
                    send(ExecutionEvent.Timeout(timeoutSeconds))
                }
            }

            // Wait for process exit or timeout
            val exited = withContext(ioDispatcher) {
                process!!.waitFor(timeoutSeconds, TimeUnit.SECONDS)
            }

            if (!exited && !isCancelled.get() && timedOut.compareAndSet(false, true)) {
                process!!.destroyForcibly()
                send(ExecutionEvent.Timeout(timeoutSeconds))
            }

            watchdogJob.cancel()
            stdoutJob.join()
            stderrJob.join()

            val duration = System.currentTimeMillis() - startTime
            if (isCancelled.get()) {
                send(ExecutionEvent.Cancelled)
            } else if (exited && !timedOut.get()) {
                val exitCode = process!!.exitValue()
                send(ExecutionEvent.Completed(exitCode, duration))
            }

        } catch (ce: CancellationException) {
            process?.destroyForcibly()
            send(ExecutionEvent.Cancelled)
        } catch (e: Exception) {
            send(ExecutionEvent.Error(e.localizedMessage ?: "Process execution failed", e))
        } finally {
            try { currentStdinWriterRef.getAndSet(null)?.close() } catch (_: Exception) {}
            process?.destroyForcibly()
            currentProcessRef.compareAndSet(process, null)
        }
    }.flowOn(ioDispatcher)

    override fun sendInput(input: String) {
        val writer = currentStdinWriterRef.get() ?: return
        try {
            synchronized(writer) {
                writer.write(input)
                writer.newLine()
                writer.flush()
            }
        } catch (_: Exception) {
        }
    }

    override fun sendEof() {
        val writer = currentStdinWriterRef.getAndSet(null) ?: return
        try {
            synchronized(writer) {
                writer.close()
            }
        } catch (_: Exception) {
        }
    }

    override fun terminateActiveExecution() {
        isCancelled.set(true)
        try { currentStdinWriterRef.getAndSet(null)?.close() } catch (_: Exception) {}
        val proc = currentProcessRef.getAndSet(null)
        proc?.destroyForcibly()
    }
}
