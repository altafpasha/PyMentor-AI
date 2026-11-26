package com.pymentor.ai.benchmark

import com.pymentor.ai.ai.runtime.AiInferenceEngine
import com.pymentor.ai.ai.runtime.InferenceParams
import com.pymentor.ai.core.model.ThermalState
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.toList
import kotlinx.coroutines.withContext
import kotlinx.serialization.Serializable

@Serializable
enum class BenchmarkMode(val title: String, val prompt: String, val maxTokens: Int) {
    QUICK("Quick Benchmark", "Explain Python list comprehensions in 2 sentences.", 64),
    STANDARD("Standard Benchmark", "Write a Python function to check if a string is a palindrome with full test cases.", 256),
    EXTENDED("Extended Benchmark", "Generate a complete Python CLI task manager class with JSON persistence and error handling.", 512)
}

@Serializable
data class BenchmarkResult(
    val mode: BenchmarkMode,
    val modelPath: String,
    val loadDurationMs: Double,
    val timeToFirstTokenMs: Double,
    val tokensPerSecond: Double,
    val totalTokens: Int,
    val totalDurationMs: Double,
    val initialThermalState: ThermalState = ThermalState.NOMINAL,
    val finalThermalState: ThermalState = ThermalState.NOMINAL,
    val timestamp: Long = System.currentTimeMillis()
)

class BenchmarkEngine(
    private val inferenceEngine: AiInferenceEngine
) {

    suspend fun runBenchmark(
        mode: BenchmarkMode,
        modelPath: String,
        currentThermal: ThermalState = ThermalState.NOMINAL
    ): BenchmarkResult = withContext(Dispatchers.Default) {
        val loadStart = System.currentTimeMillis()
        inferenceEngine.loadModel(modelPath)
        val loadDuration = (System.currentTimeMillis() - loadStart).toDouble()

        val params = InferenceParams(maxTokens = mode.maxTokens)
        val chunks = inferenceEngine.generateStream(mode.prompt, params).toList()

        val metrics = inferenceEngine.lastMetrics.value
        val ttft = metrics?.timeToFirstTokenMs ?: 0.0
        val tps = metrics?.tokensPerSecond ?: 0.0
        val totalTokens = metrics?.totalTokens ?: chunks.size
        val duration = metrics?.totalDurationMs ?: 0.0

        BenchmarkResult(
            mode = mode,
            modelPath = modelPath,
            loadDurationMs = loadDuration,
            timeToFirstTokenMs = ttft,
            tokensPerSecond = tps,
            totalTokens = totalTokens,
            totalDurationMs = duration,
            initialThermalState = currentThermal,
            finalThermalState = currentThermal
        )
    }
}
