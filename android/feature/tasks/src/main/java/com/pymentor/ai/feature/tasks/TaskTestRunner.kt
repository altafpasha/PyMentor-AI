package com.pymentor.ai.feature.tasks

import com.pymentor.ai.core.model.TaskChallenge
import com.pymentor.ai.core.model.TaskEvaluationResult
import com.pymentor.ai.python.executor.DefaultPythonExecutor
import com.pymentor.ai.python.executor.ExecutionEvent
import com.pymentor.ai.python.executor.PythonExecutor
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.toList
import kotlinx.coroutines.withContext
import java.io.File

class TaskTestRunner(
    private val pythonExecutor: PythonExecutor = DefaultPythonExecutor()
) {

    suspend fun evaluateTask(
        task: TaskChallenge,
        userCode: String,
        workspaceDir: File
    ): TaskEvaluationResult = withContext(Dispatchers.IO) {
        val events = pythonExecutor.executeScript(
            code = userCode,
            workspaceDir = workspaceDir,
            timeoutSeconds = 5
        ).toList()

        val stdoutBuilder = StringBuilder()
        val stderrBuilder = StringBuilder()
        var exitCode = -1

        events.forEach { event ->
            when (event) {
                is ExecutionEvent.StdOut -> stdoutBuilder.append(event.line).append("\n")
                is ExecutionEvent.StdErr -> stderrBuilder.append(event.line).append("\n")
                is ExecutionEvent.OutputChunk -> {
                    if (event.isError) stderrBuilder.append(event.text) else stdoutBuilder.append(event.text)
                }
                is ExecutionEvent.Completed -> exitCode = event.exitCode
                is ExecutionEvent.Timeout -> {
                    return@withContext TaskEvaluationResult(
                        taskId = task.id,
                        isPassed = false,
                        actualOutput = "Execution Timed Out",
                        expectedOutput = task.expectedOutput,
                        earnedXp = 0,
                        feedbackMessage = "Your solution ran for too long (exceeded 5s). Check for infinite loops."
                    )
                }
                is ExecutionEvent.Error -> {
                    return@withContext TaskEvaluationResult(
                        taskId = task.id,
                        isPassed = false,
                        actualOutput = event.message,
                        expectedOutput = task.expectedOutput,
                        earnedXp = 0,
                        feedbackMessage = "Execution error: ${event.message}"
                    )
                }
                else -> {}
            }
        }

        val actualOutput = stdoutBuilder.toString().trim()
        val stderrOutput = stderrBuilder.toString().trim()

        if (exitCode != 0) {
            return@withContext TaskEvaluationResult(
                taskId = task.id,
                isPassed = false,
                actualOutput = stderrOutput.ifEmpty { actualOutput },
                expectedOutput = task.expectedOutput,
                earnedXp = 0,
                feedbackMessage = "Code encountered an error (exit code $exitCode)."
            )
        }

        // Compare expected output
        val expected = task.expectedOutput.trim()
        val passed = if (expected.isNotEmpty()) {
            actualOutput.contains(expected) || actualOutput == expected
        } else {
            true
        }

        val feedback = if (passed) {
            "Great job! All test criteria passed."
        } else {
            "Output mismatch. Expected '$expected' but received '$actualOutput'."
        }

        TaskEvaluationResult(
            taskId = task.id,
            isPassed = passed,
            actualOutput = actualOutput,
            expectedOutput = expected,
            earnedXp = if (passed) task.xp else 0,
            feedbackMessage = feedback
        )
    }
}
