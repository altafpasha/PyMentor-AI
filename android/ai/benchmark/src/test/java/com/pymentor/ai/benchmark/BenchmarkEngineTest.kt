package com.pymentor.ai.benchmark

import com.pymentor.ai.ai.runtime.DefaultAiInferenceEngine
import com.pymentor.ai.ai.runtime.MobileLlmNativeBridge
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test

class BenchmarkEngineTest {

    private lateinit var bridge: MobileLlmNativeBridge
    private lateinit var engine: DefaultAiInferenceEngine
    private lateinit var benchmarkEngine: BenchmarkEngine

    @Before
    fun setup() {
        bridge = MobileLlmNativeBridge()
        engine = DefaultAiInferenceEngine(bridge)
        benchmarkEngine = BenchmarkEngine(engine)
    }

    @Test
    fun `test run quick benchmark measures TTFT and TPS`() = runTest {
        val result = benchmarkEngine.runBenchmark(
            mode = BenchmarkMode.QUICK,
            modelPath = "/path/to/test_model.gguf"
        )

        assertEquals(BenchmarkMode.QUICK, result.mode)
        assertTrue(result.loadDurationMs >= 0.0)
        assertTrue(result.totalTokens > 0)
        assertTrue(result.tokensPerSecond >= 0.0)
        assertTrue(result.timeToFirstTokenMs >= 0.0)
    }
}
