package com.pymentor.ai.voice.engines

import com.k2fsa.sherpa.onnx.FeatureConfig
import com.k2fsa.sherpa.onnx.OfflineModelConfig
import com.k2fsa.sherpa.onnx.OfflineMoonshineModelConfig
import com.k2fsa.sherpa.onnx.OfflineRecognizer
import com.k2fsa.sherpa.onnx.OfflineRecognizerConfig
import com.k2fsa.sherpa.onnx.OfflineWhisperModelConfig
import com.pymentor.ai.voice.api.SttEngine
import com.pymentor.ai.voice.api.SttResult
import com.pymentor.ai.voice.api.VoiceModelArchitecture
import com.pymentor.ai.voice.api.VoiceModelSpec
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import java.io.File

class SherpaSttEngine : SttEngine {

    override val engineName: String = "Sherpa-ONNX"

    private val mutex = Mutex()

    @Volatile
    private var recognizer: OfflineRecognizer? = null

    @Volatile
    override var activeModelId: String? = null
        private set

    override val isLoaded: Boolean
        get() = recognizer != null

    override suspend fun loadModel(modelDir: File, modelSpec: VoiceModelSpec): Result<Unit> =
        withContext(Dispatchers.IO) {
            mutex.withLock {
                runCatching {
                    recognizer?.release()
                    recognizer = null
                    activeModelId = null

                    require(modelDir.exists() && modelDir.isDirectory) {
                        "STT model directory not found: ${modelDir.absolutePath}"
                    }

                    val allFiles = modelDir.walkTopDown().filter { it.isFile }.toList()
                    val tokensFile = allFiles.firstOrNull { it.name == "tokens.txt" }
                        ?: allFiles.firstOrNull { it.name.endsWith("tokens.txt") }
                        ?: error("tokens.txt missing in ${modelDir.name}")

                    val threads = Runtime.getRuntime().availableProcessors().coerceIn(2, 4)

                    val modelConfig = when (modelSpec.architecture) {
                        VoiceModelArchitecture.MOONSHINE_V1,
                        VoiceModelArchitecture.MOONSHINE_V2 -> {
                            fun File.isModelWeight(): Boolean =
                                name.endsWith(".onnx", ignoreCase = true) || name.endsWith(".ort", ignoreCase = true)

                            val mergedDecoder = allFiles.firstOrNull {
                                it.name.contains("merged", ignoreCase = true) && it.isModelWeight()
                            }
                            val encoder = allFiles.firstOrNull {
                                it.name.contains("encode", ignoreCase = true) && it.isModelWeight()
                            } ?: error("Moonshine encoder model missing")

                            val moonshine = if (mergedDecoder != null) {
                                // Moonshine v2
                                OfflineMoonshineModelConfig(
                                    encoder = encoder.absolutePath,
                                    mergedDecoder = mergedDecoder.absolutePath
                                )
                            } else {
                                // Moonshine v1
                                val preprocessor = allFiles.firstOrNull {
                                    it.name.contains("preprocess", ignoreCase = true) && it.isModelWeight()
                                } ?: error("Moonshine preprocess model missing")
                                val uncached = allFiles.firstOrNull {
                                    it.name.contains("uncached", ignoreCase = true) && it.isModelWeight()
                                } ?: error("Moonshine uncached_decode model missing")
                                val cached = allFiles.firstOrNull {
                                    it.name.contains("cached", ignoreCase = true) && it.isModelWeight()
                                } ?: error("Moonshine cached_decode model missing")

                                OfflineMoonshineModelConfig(
                                    preprocessor = preprocessor.absolutePath,
                                    encoder = encoder.absolutePath,
                                    uncachedDecoder = uncached.absolutePath,
                                    cachedDecoder = cached.absolutePath
                                )
                            }

                            OfflineModelConfig(
                                moonshine = moonshine,
                                numThreads = threads,
                                provider = "cpu",
                                tokens = tokensFile.absolutePath,
                                debug = false
                            )
                        }

                        VoiceModelArchitecture.WHISPER -> {
                            val encoder = allFiles.firstOrNull {
                                it.name.contains("encoder", ignoreCase = true) && it.name.endsWith(".onnx")
                            } ?: error("Whisper encoder.onnx missing")
                            val decoder = allFiles.firstOrNull {
                                it.name.contains("decoder", ignoreCase = true) && it.name.endsWith(".onnx")
                            } ?: error("Whisper decoder.onnx missing")

                            OfflineModelConfig(
                                whisper = OfflineWhisperModelConfig(
                                    encoder = encoder.absolutePath,
                                    decoder = decoder.absolutePath,
                                    language = modelSpec.language.substringBefore("-"),
                                    task = "transcribe"
                                ),
                                numThreads = threads,
                                provider = "cpu",
                                tokens = tokensFile.absolutePath,
                                debug = false
                            )
                        }

                        else -> error("Unsupported STT architecture: ${modelSpec.architecture}")
                    }

                    val config = OfflineRecognizerConfig(
                        featConfig = FeatureConfig(sampleRate = 16000, featureDim = 80),
                        modelConfig = modelConfig,
                        decodingMethod = "greedy_search"
                    )

                    recognizer = OfflineRecognizer(assetManager = null, config = config)
                    activeModelId = modelSpec.id
                }
            }
        }

    override suspend fun transcribe(samples: FloatArray, sampleRate: Int): Result<SttResult> =
        withContext(Dispatchers.IO) {
            mutex.withLock {
                runCatching {
                    val rec = recognizer ?: error("STT engine is not loaded")
                    if (samples.isEmpty()) {
                        return@runCatching SttResult(text = "", durationMs = 0L)
                    }
                    val startMs = System.currentTimeMillis()
                    val stream = rec.createStream()
                    try {
                        stream.acceptWaveform(samples, sampleRate)
                        rec.decode(stream)
                        val result = rec.getResult(stream)
                        val elapsed = System.currentTimeMillis() - startMs
                        SttResult(
                            text = result.text.trim(),
                            durationMs = elapsed,
                            language = result.lang.ifBlank { "en" },
                            isPartial = false
                        )
                    } finally {
                        stream.release()
                    }
                }
            }
        }

    override suspend fun unload() = withContext(Dispatchers.IO) {
        mutex.withLock {
            runCatching { recognizer?.release() }
            recognizer = null
            activeModelId = null
        }
    }
}
