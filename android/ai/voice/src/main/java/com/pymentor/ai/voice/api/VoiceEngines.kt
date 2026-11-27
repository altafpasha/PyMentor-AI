package com.pymentor.ai.voice.api

import java.io.File

interface VadEngine {
    val isInitialized: Boolean
    suspend fun initialize(config: VoiceConfig = VoiceConfig()): Result<Unit>
    fun acceptSamples(samples: FloatArray)
    fun isSpeechDetected(): Boolean
    fun hasSpeechSegment(): Boolean
    fun popSpeechSegment(): FloatArray?
    fun flush()
    fun reset()
    fun release()
}

interface SttEngine {
    val engineName: String
    val isLoaded: Boolean
    val activeModelId: String?
    suspend fun loadModel(modelDir: File, modelSpec: VoiceModelSpec): Result<Unit>
    suspend fun transcribe(samples: FloatArray, sampleRate: Int = 16000): Result<SttResult>
    suspend fun unload()
}

interface TtsEngine {
    val engineName: String
    val isLoaded: Boolean
    val activeModelId: String?
    val sampleRate: Int
    suspend fun loadModel(modelDir: File, modelSpec: VoiceModelSpec): Result<Unit>
    suspend fun synthesize(text: String, speakerId: Int = 0, speed: Float = 1.0f): Result<TtsAudio>
    suspend fun unload()
}
