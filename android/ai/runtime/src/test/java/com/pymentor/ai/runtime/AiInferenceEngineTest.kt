package com.pymentor.ai.runtime

import kotlinx.coroutines.flow.toList
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test

class AiInferenceEngineTest {

    private lateinit var bridge: MobileLlmNativeBridge
    private lateinit var engine: AiInferenceEngine

    @Before
    fun setup() {
        bridge = MobileLlmNativeBridge()
        engine = DefaultAiInferenceEngine(bridge)
    }

    @Test
    fun `test initial state is Unloaded`() {
        assertEquals(EngineState.Unloaded, engine.state.value)
    }

    @Test
    fun `test loading model transitions to Ready state`() = runTest {
        val loadResult = engine.loadModel("/path/to/model.gguf", 2048)
        assertTrue(loadResult.isSuccess)
        assertEquals(EngineState.Ready, engine.state.value)
    }

    @Test
    fun `test unload transitions back to Unloaded`() = runTest {
        engine.loadModel("/path/to/model.gguf", 2048)
        assertEquals(EngineState.Ready, engine.state.value)

        val unloadResult = engine.unloadModel()
        assertTrue(unloadResult.isSuccess)
        assertEquals(EngineState.Unloaded, engine.state.value)
    }

    @Test
    fun `test streaming generation emits tokens and finishes in Ready state`() = runTest {
        engine.loadModel("/path/to/model.gguf", 2048)

        val chunks = engine.generateStream("Explain while loops").toList()

        assertTrue(chunks.isNotEmpty())
        assertTrue(chunks.any { it.token.contains("Python") })
        assertTrue(chunks.last().isFinished)
        assertEquals(EngineState.Ready, engine.state.value)

        // Verify metrics
        val metrics = engine.lastMetrics.value
        assertTrue(metrics != null)
        assertTrue(metrics!!.totalTokens > 0)
    }

    @Test
    fun `test generate without loading model fails with IllegalStateException`() = runTest {
        try {
            engine.generateStream("Test").toList()
            assertTrue("Expected exception when model not loaded", false)
        } catch (e: IllegalStateException) {
            assertTrue(e.message!!.contains("Model is not ready"))
        }
    }
}
