package com.pymentor.ai.voice.engines

import android.content.Context
import com.k2fsa.sherpa.onnx.SileroVadModelConfig
import com.k2fsa.sherpa.onnx.Vad
import com.k2fsa.sherpa.onnx.VadModelConfig
import com.pymentor.ai.voice.api.VadEngine
import com.pymentor.ai.voice.api.VoiceConfig
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

class SileroVadEngine(
    private val context: Context,
    private val assetModelName: String = "silero_vad.int8.onnx"
) : VadEngine {

    @Volatile
    private var vad: Vad? = null

    override val isInitialized: Boolean
        get() = vad != null

    override suspend fun initialize(config: VoiceConfig): Result<Unit> = withContext(Dispatchers.IO) {
        runCatching {
            vad?.release()
            val sileroConfig = SileroVadModelConfig(
                model = assetModelName,
                threshold = config.vadThreshold.coerceIn(0.1f, 0.95f),
                minSilenceDuration = config.vadMinSilenceDurationSec.coerceIn(0.25f, 3.0f),
                minSpeechDuration = config.vadMinSpeechDurationSec.coerceIn(0.1f, 2.0f),
                windowSize = 512,
                maxSpeechDuration = config.vadMaxSpeechDurationSec.coerceIn(5.0f, 60.0f)
            )
            val vadConfig = VadModelConfig(
                sileroVadModelConfig = sileroConfig,
                sampleRate = config.sampleRate,
                numThreads = 1,
                provider = "cpu",
                debug = false
            )
            vad = Vad(assetManager = context.assets, config = vadConfig)
        }
    }

    override fun acceptSamples(samples: FloatArray) {
        vad?.acceptWaveform(samples)
    }

    override fun isSpeechDetected(): Boolean {
        return vad?.isSpeechDetected() ?: false
    }

    override fun hasSpeechSegment(): Boolean {
        val instance = vad ?: return false
        return !instance.empty()
    }

    override fun popSpeechSegment(): FloatArray? {
        val instance = vad ?: return null
        if (instance.empty()) return null
        val segment = instance.front()
        instance.pop()
        return segment.samples
    }

    override fun flush() {
        vad?.flush()
    }

    override fun reset() {
        vad?.reset()
        vad?.clear()
    }

    override fun release() {
        runCatching { vad?.release() }
        vad = null
    }
}
