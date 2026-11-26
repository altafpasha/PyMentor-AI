package com.pymentor.ai.python

import android.content.Context
import com.chaquo.python.Python
import com.chaquo.python.android.AndroidPlatform
import com.pymentor.ai.python.executor.ExecutionEvent
import com.pymentor.ai.python.executor.PythonExecutor
import com.pymentor.ai.python.sandbox.AiExecutionGuard
import com.pymentor.ai.python.sandbox.SandboxGuard
import kotlinx.coroutines.*
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.flowOn
import java.io.File
import java.util.concurrent.atomic.AtomicBoolean

class AndroidPythonExecutor(
    private val context: Context,
    private val ioDispatcher: CoroutineDispatcher = Dispatchers.IO
) : PythonExecutor {

    private val isCancelled = AtomicBoolean(false)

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
    ): Flow<ExecutionEvent> = flow {
        try {
            AiExecutionGuard.verifyExecutionPermission(isAiGenerated, confirmedByUser)
        } catch (se: SecurityException) {
            emit(ExecutionEvent.Error(se.localizedMessage ?: "AI code security policy violation", se))
            return@flow
        }

        val sanitized = try {
            SandboxGuard.sanitizeScriptContent(code)
        } catch (e: Exception) {
            emit(ExecutionEvent.Error(e.localizedMessage ?: "Invalid script", e))
            return@flow
        }

        if (!workspaceDir.exists()) workspaceDir.mkdirs()

        isCancelled.set(false)
        val startTime = System.currentTimeMillis()
        emit(ExecutionEvent.Started)

        try {
            val result = withTimeoutOrNull(timeoutSeconds * 1000L) {
                withContext(ioDispatcher) {
                    ensurePythonStarted()
                    val py = Python.getInstance()
                    val runner = py.getModule("pymentor_runner")
                    val tuple = runner.callAttr("run_code", sanitized, workspaceDir.absolutePath)
                    val elements = tuple.asList()
                    val stdout = elements.getOrNull(0)?.toString() ?: ""
                    val stderr = elements.getOrNull(1)?.toString() ?: ""
                    val exitCode = elements.getOrNull(2)?.toInt() ?: 0
                    Triple(stdout, stderr, exitCode)
                }
            }

            if (isCancelled.get()) {
                emit(ExecutionEvent.Cancelled)
                return@flow
            }

            if (result == null) {
                emit(ExecutionEvent.Timeout(timeoutSeconds))
                return@flow
            }

            val (stdout, stderr, exitCode) = result
            if (stdout.isNotEmpty()) {
                stdout.lines().forEach { line ->
                    if (line.isNotEmpty()) emit(ExecutionEvent.StdOut(line))
                }
            }
            if (stderr.isNotEmpty()) {
                stderr.lines().forEach { line ->
                    if (line.isNotEmpty()) emit(ExecutionEvent.StdErr(line))
                }
            }

            val duration = System.currentTimeMillis() - startTime
            emit(ExecutionEvent.Completed(exitCode, duration))
        } catch (ce: CancellationException) {
            emit(ExecutionEvent.Cancelled)
        } catch (e: Exception) {
            emit(ExecutionEvent.Error(e.localizedMessage ?: "Python runtime error", e))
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

    override fun terminateActiveExecution() {
        isCancelled.set(true)
    }
}
