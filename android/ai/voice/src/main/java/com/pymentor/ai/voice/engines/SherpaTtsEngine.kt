package com.pymentor.ai.voice.engines

import com.k2fsa.sherpa.onnx.OfflineTts
import com.k2fsa.sherpa.onnx.OfflineTtsConfig
import com.k2fsa.sherpa.onnx.OfflineTtsKittenModelConfig
import com.k2fsa.sherpa.onnx.OfflineTtsKokoroModelConfig
import com.k2fsa.sherpa.onnx.OfflineTtsModelConfig
import com.k2fsa.sherpa.onnx.OfflineTtsVitsModelConfig
import com.pymentor.ai.voice.api.TtsAudio
import com.pymentor.ai.voice.api.TtsEngine
import com.pymentor.ai.voice.api.VoiceModelArchitecture
import com.pymentor.ai.voice.api.VoiceModelSpec
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import java.io.File

class SherpaTtsEngine : TtsEngine {

    override val engineName: String = "Sherpa-ONNX TTS"

    private val mutex = Mutex()

    @Volatile
    private var tts: OfflineTts? = null

    @Volatile
    override var activeModelId: String? = null
        private set

    override val isLoaded: Boolean
        get() = tts != null

    override val sampleRate: Int
        get() = tts?.sampleRate() ?: 22050

    override suspend fun loadModel(modelDir: File, modelSpec: VoiceModelSpec): Result<Unit> =
        withContext(Dispatchers.IO) {
            mutex.withLock {
                runCatching {
                    tts?.release()
                    tts = null
                    activeModelId = null

                    require(modelDir.exists() && modelDir.isDirectory) {
                        "TTS model directory not found: ${modelDir.absolutePath}"
                    }

                    val allFiles = modelDir.walkTopDown().filter { it.isFile }.toList()
                    val allDirs = modelDir.walkTopDown().filter { it.isDirectory }.toList()

                    val onnxModel = allFiles.firstOrNull { it.name.endsWith(".onnx") }
                        ?: error("TTS .onnx model file missing in ${modelDir.name}")
                    val tokensFile = allFiles.firstOrNull { it.name == "tokens.txt" }
                        ?: error("tokens.txt missing in ${modelDir.name}")
                    val espeakDataDir = allDirs.firstOrNull { it.name == "espeak-ng-data" }?.absolutePath.orEmpty()
                    val lexiconFile = allFiles.firstOrNull {
                        it.name.startsWith("lexicon") && it.name.endsWith(".txt")
                    }?.absolutePath.orEmpty()
                    val voicesBin = allFiles.firstOrNull { it.name == "voices.bin" }?.absolutePath.orEmpty()

                    val threads = Runtime.getRuntime().availableProcessors().coerceIn(2, 4)

                    val modelConfig = when (modelSpec.architecture) {
                        VoiceModelArchitecture.PIPER_VITS -> {
                            OfflineTtsModelConfig(
                                vits = OfflineTtsVitsModelConfig(
                                    model = onnxModel.absolutePath,
                                    lexicon = lexiconFile,
                                    tokens = tokensFile.absolutePath,
                                    dataDir = espeakDataDir
                                ),
                                numThreads = threads,
                                debug = false,
                                provider = "cpu"
                            )
                        }

                        VoiceModelArchitecture.KITTEN -> {
                            require(voicesBin.isNotEmpty()) { "voices.bin missing for Kitten TTS" }
                            OfflineTtsModelConfig(
                                kitten = OfflineTtsKittenModelConfig(
                                    model = onnxModel.absolutePath,
                                    voices = voicesBin,
                                    tokens = tokensFile.absolutePath,
                                    dataDir = espeakDataDir,
                                    lexicon = lexiconFile
                                ),
                                numThreads = threads,
                                debug = false,
                                provider = "cpu"
                            )
                        }

                        VoiceModelArchitecture.KOKORO -> {
                            require(voicesBin.isNotEmpty()) { "voices.bin missing for Kokoro TTS" }
                            OfflineTtsModelConfig(
                                kokoro = OfflineTtsKokoroModelConfig(
                                    model = onnxModel.absolutePath,
                                    voices = voicesBin,
                                    tokens = tokensFile.absolutePath,
                                    dataDir = espeakDataDir,
                                    lexicon = lexiconFile,
                                    lang = "en-us"
                                ),
                                numThreads = threads,
                                debug = false,
                                provider = "cpu"
                            )
                        }

                        else -> error("Unsupported TTS architecture: ${modelSpec.architecture}")
                    }

                    val config = OfflineTtsConfig(
                        model = modelConfig,
                        maxNumSentences = 1
                    )
                    tts = OfflineTts(assetManager = null, config = config)
                    activeModelId = modelSpec.id
                }
            }
        }

    override suspend fun synthesize(text: String, speakerId: Int, speed: Float): Result<TtsAudio> =
        withContext(Dispatchers.IO) {
            mutex.withLock {
                runCatching {
                    val engine = tts ?: error("TTS engine is not loaded")
                    val clean = text.trim()
                    if (clean.isEmpty()) {
                        return@runCatching TtsAudio(FloatArray(0), engine.sampleRate(), 0L)
                    }
                    val startMs = System.currentTimeMillis()
                    val safeSid = if (engine.numSpeakers() > 0) speakerId.coerceIn(0, engine.numSpeakers() - 1) else 0
                    val audio = engine.generate(clean, safeSid, speed.coerceIn(0.6f, 1.8f))
                    val elapsed = System.currentTimeMillis() - startMs
                    TtsAudio(
                        samples = audio.samples,
                        sampleRate = audio.sampleRate,
                        generationTimeMs = elapsed
                    )
                }
            }
        }

    override suspend fun unload() = withContext(Dispatchers.IO) {
        mutex.withLock {
            runCatching { tts?.release() }
            tts = null
            activeModelId = null
        }
    }
}
