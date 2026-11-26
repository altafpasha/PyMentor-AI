package com.pymentor.ai.python.executor

import kotlinx.coroutines.*
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.asSharedFlow
import java.io.BufferedReader
import java.io.BufferedWriter
import java.io.File
import java.io.InputStreamReader
import java.io.OutputStreamWriter

class PythonReplSession(
    private val workspaceDir: File,
    private val pythonExecutable: String = DefaultPythonExecutor.resolvePythonBinary(),
    private val ioDispatcher: CoroutineDispatcher = Dispatchers.IO
) {

    private var process: Process? = null
    private var writer: BufferedWriter? = null
    private var isRunning = false

    private val _outputFlow = MutableSharedFlow<String>(replay = 50)
    val outputFlow: SharedFlow<String> = _outputFlow.asSharedFlow()

    fun start(scope: CoroutineScope) {
        if (isRunning) return
        if (!workspaceDir.exists()) workspaceDir.mkdirs()

        scope.launch(ioDispatcher) {
            try {
                val pb = ProcessBuilder(pythonExecutable, "-i", "-u", "-q")
                pb.directory(workspaceDir)
                process = pb.start()
                isRunning = true

                writer = BufferedWriter(OutputStreamWriter(process!!.outputStream))

                // Reader
                launch {
                    val reader = BufferedReader(InputStreamReader(process!!.inputStream))
                    var line: String? = null
                    while (isRunning && reader.readLine().also { line = it } != null) {
                        _outputFlow.emit(line!!)
                    }
                }

                // Error reader
                launch {
                    val errReader = BufferedReader(InputStreamReader(process!!.errorStream))
                    var line: String? = null
                    while (isRunning && errReader.readLine().also { line = it } != null) {
                        _outputFlow.emit(line!!)
                    }
                }

                _outputFlow.emit("Python REPL Initialized. Ready for input.")
            } catch (e: Exception) {
                _outputFlow.emit("Error initializing REPL: ${e.localizedMessage}")
                stop()
            }
        }
    }

    fun sendCommand(command: String, scope: CoroutineScope) {
        scope.launch(ioDispatcher) {
            try {
                writer?.write(command)
                writer?.newLine()
                writer?.flush()
            } catch (e: Exception) {
                _outputFlow.emit("REPL Write Error: ${e.localizedMessage}")
            }
        }
    }

    fun stop() {
        isRunning = false
        try { writer?.close() } catch (_: Exception) {}
        process?.destroyForcibly()
        process = null
        writer = null
    }
}
