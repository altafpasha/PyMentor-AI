package com.pymentor.ai.voice.pipeline

import android.app.ActivityManager
import android.content.Context
import android.util.Log
import com.pymentor.ai.voice.api.SttEngine
import com.pymentor.ai.voice.api.TtsEngine
import com.pymentor.ai.voice.api.VadEngine
import com.pymentor.ai.voice.api.VoiceConfig
import com.pymentor.ai.voice.api.VoiceMetrics
import com.pymentor.ai.voice.api.VoiceModelType
import com.pymentor.ai.voice.api.VoiceState
import com.pymentor.ai.voice.audio.AudioCaptureEngine
import com.pymentor.ai.voice.audio.AudioPlaybackEngine
import com.pymentor.ai.voice.engines.AndroidSystemTtsFallback
import com.pymentor.ai.voice.models.VoiceModelCatalog
import com.pymentor.ai.voice.models.VoiceModelDownloadManager
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.launchIn
import kotlinx.coroutines.flow.onEach
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.util.UUID

data class VoiceSessionUiState(
    val voiceState: VoiceState = VoiceState.IDLE,
    val isMuted: Boolean = false,
    val isPausedSpeaking: Boolean = false,
    val micAmplitude: Float = 0f,
    val speakerAmplitude: Float = 0f,
    val liveTranscript: String = "",
    val displayResponse: String = "",
    val spokenResponse: String = "",
    val errorMessage: String? = null,
    val isSttModelMissing: Boolean = false,
    val isTtsModelMissing: Boolean = false,
    val usingSystemTtsFallback: Boolean = false,
    val activeSttModelId: String? = null,
    val activeTtsModelId: String? = null,
    val lastMetrics: VoiceMetrics? = null
)

class VoiceSessionManager(
    private val context: Context,
    private val scope: CoroutineScope,
    private val vadEngine: VadEngine,
    private val sttEngine: SttEngine,
    private val ttsEngine: TtsEngine,
    private val downloadManager: VoiceModelDownloadManager,
    private val captureEngine: AudioCaptureEngine = AudioCaptureEngine(context),
    private val playbackEngine: AudioPlaybackEngine = AudioPlaybackEngine(context),
    private val systemTtsFallback: AndroidSystemTtsFallback = AndroidSystemTtsFallback(context),
    private val onLocalCommand: (LocalVoiceCommand) -> Boolean = { false },
    private val onSubmitTranscript: (String) -> Unit = {},
    private val onCancelAiGeneration: () -> Unit = {}
) {
    companion object {
        const val TAG = "PyMentorVoice"
    }

    private val _uiState = MutableStateFlow(VoiceSessionUiState())
    val uiState: StateFlow<VoiceSessionUiState> = _uiState.asStateFlow()

    private var config = VoiceConfig()
    private var selectedSttModelId: String = VoiceModelCatalog.sttModels.first().id
    private var selectedTtsModelId: String = VoiceModelCatalog.ttsModels.first().id
    private var useSystemTtsFallbackWhenMissing: Boolean = true

    private var sentenceChunker = SentenceChunker(config.spokenLengthMode.maxSentences)
    private var ttsQueue = Channel<String>(Channel.UNLIMITED)
    private var ttsWorkerJob: Job? = null
    private var silenceMonitorJob: Job? = null

    private var speechDetectedInTurn = false
    private var lastSpeechTimestampMs = 0L
    private var lastSpokenResponseText = ""

    // Metrics tracking
    private var sessionId = ""
    private var sessionStartMs = 0L
    private var modelLoadMs = 0L
    private var captureStartMs = 0L
    private var captureDurationMs = 0L
    private var sttDurationMs = 0L
    private var aiStartMs = 0L
    private var aiFirstTokenMs = 0L
    private var aiTotalMs = 0L
    private var ttsFirstAudioMs = 0L
    private var ttsGenTotalMs = 0L
    private var playbackTotalMs = 0L

    init {
        captureEngine.amplitude.onEach { amp ->
            _uiState.value = _uiState.value.copy(micAmplitude = amp)
        }.launchIn(scope)

        playbackEngine.amplitude.onEach { amp ->
            _uiState.value = _uiState.value.copy(speakerAmplitude = amp)
        }.launchIn(scope)

        playbackEngine.onAudioFocusLost = {
            if (_uiState.value.voiceState == VoiceState.SPEAKING) {
                stopSpeakingOnly()
            }
        }
    }

    fun updateConfig(newConfig: VoiceConfig) {
        config = newConfig
        sentenceChunker = SentenceChunker(newConfig.spokenLengthMode.maxSentences)
        systemTtsFallback.setLanguage(newConfig.language)
    }

    fun setActiveModels(sttModelId: String?, ttsModelId: String?) {
        if (!sttModelId.isNullOrBlank()) selectedSttModelId = sttModelId
        if (!ttsModelId.isNullOrBlank()) selectedTtsModelId = ttsModelId
    }

    fun setUseSystemTtsFallback(enabled: Boolean) {
        useSystemTtsFallbackWhenMissing = enabled
    }

    fun hasRecordPermission(): Boolean = captureEngine.hasRecordPermission()

    fun toggleMute() {
        val nextMuted = !_uiState.value.isMuted
        _uiState.value = _uiState.value.copy(isMuted = nextMuted)
        if (nextMuted && _uiState.value.voiceState == VoiceState.LISTENING) {
            stopAll()
        }
    }

    fun startListening() {
        Log.d(TAG, "startListening requested (state=${_uiState.value.voiceState}, muted=${_uiState.value.isMuted})")
        if (_uiState.value.voiceState == VoiceState.INITIALIZING ||
            _uiState.value.voiceState == VoiceState.LISTENING
        ) {
            return
        }
        if (_uiState.value.isMuted) {
            _uiState.value = _uiState.value.copy(errorMessage = "Microphone is muted. Unmute to talk.")
            return
        }
        val hasPerm = captureEngine.hasRecordPermission()
        Log.d(TAG, "Microphone permission granted=$hasPerm")
        if (!hasPerm) {
            _uiState.value = _uiState.value.copy(
                voiceState = VoiceState.ERROR,
                errorMessage = "Microphone permission is required for voice input."
            )
            return
        }

        // Interrupt AI / TTS immediately if active
        if (_uiState.value.voiceState == VoiceState.SPEAKING ||
            _uiState.value.voiceState == VoiceState.THINKING ||
            _uiState.value.voiceState == VoiceState.PROCESSING
        ) {
            interruptPlaybackAndAi()
        }

        scope.launch {
            _uiState.value = _uiState.value.copy(
                voiceState = VoiceState.INITIALIZING,
                errorMessage = null,
                isSttModelMissing = false
            )

            sessionId = UUID.randomUUID().toString().take(8)
            sessionStartMs = System.currentTimeMillis()
            val loadStart = System.currentTimeMillis()

            // 1. Initialize Silero VAD
            if (!vadEngine.isInitialized) {
                val vadRes = vadEngine.initialize(config)
                if (vadRes.isFailure) {
                    _uiState.value = _uiState.value.copy(
                        voiceState = VoiceState.ERROR,
                        errorMessage = "VAD initialization failed: ${vadRes.exceptionOrNull()?.localizedMessage}"
                    )
                    return@launch
                }
            } else {
                vadEngine.reset()
            }

            // 2. Ensure active STT model is installed & loaded
            val sttSpec = VoiceModelCatalog.findById(selectedSttModelId)
                ?: VoiceModelCatalog.sttModels.first()
            if (!downloadManager.isModelInstalled(sttSpec)) {
                _uiState.value = _uiState.value.copy(
                    voiceState = VoiceState.ERROR,
                    isSttModelMissing = true,
                    errorMessage = "Voice recognition model not installed. Download ${sttSpec.name} in Settings > Voice Models."
                )
                return@launch
            }

            if (isLowMemoryDevice()) {
                // Unload TTS while STT is active on low-RAM devices
                ttsEngine.unload()
            }

            if (!sttEngine.isLoaded || sttEngine.activeModelId != sttSpec.id) {
                val loadRes = sttEngine.loadModel(downloadManager.getModelDir(sttSpec.id), sttSpec)
                if (loadRes.isFailure) {
                    _uiState.value = _uiState.value.copy(
                        voiceState = VoiceState.ERROR,
                        errorMessage = "Failed to load STT model: ${loadRes.exceptionOrNull()?.localizedMessage}"
                    )
                    return@launch
                }
            }
            modelLoadMs = System.currentTimeMillis() - loadStart

            // 3. Start AudioRecord capture
            speechDetectedInTurn = false
            lastSpeechTimestampMs = System.currentTimeMillis()
            captureStartMs = System.currentTimeMillis()

            val started = captureEngine.startCapture(
                scope = scope,
                onSamples = { frame ->
                    vadEngine.acceptSamples(frame)
                    if (vadEngine.isSpeechDetected()) {
                        speechDetectedInTurn = true
                        lastSpeechTimestampMs = System.currentTimeMillis()
                    }
                    if (config.autoStopAfterSilence && vadEngine.hasSpeechSegment()) {
                        val segment = vadEngine.popSpeechSegment()
                        if (segment != null && segment.isNotEmpty()) {
                            scope.launch { processCapturedSpeech(segment) }
                        }
                    }
                },
                onError = { err ->
                    _uiState.value = _uiState.value.copy(
                        voiceState = VoiceState.ERROR,
                        errorMessage = err
                    )
                }
            )

            if (started) {
                _uiState.value = _uiState.value.copy(
                    voiceState = VoiceState.LISTENING,
                    liveTranscript = "",
                    activeSttModelId = sttSpec.id
                )
                startSilenceWatchdog()
            }
        }
    }

    private fun startSilenceWatchdog() {
        silenceMonitorJob?.cancel()
        if (!config.autoStopAfterSilence) return
        silenceMonitorJob = scope.launch {
            while (_uiState.value.voiceState == VoiceState.LISTENING) {
                delay(150L)
                val now = System.currentTimeMillis()
                if (speechDetectedInTurn && (now - lastSpeechTimestampMs) >= config.silenceTimeoutMs) {
                    stopListeningAndProcess()
                    break
                }
            }
        }
    }

    fun stopListeningAndProcess() {
        if (_uiState.value.voiceState != VoiceState.LISTENING) return
        silenceMonitorJob?.cancel()
        captureEngine.stopCapture()
        captureDurationMs = System.currentTimeMillis() - captureStartMs

        vadEngine.flush()
        val segment = vadEngine.popSpeechSegment()
        if (segment != null && segment.isNotEmpty()) {
            scope.launch { processCapturedSpeech(segment) }
        } else {
            _uiState.value = _uiState.value.copy(
                voiceState = VoiceState.IDLE,
                liveTranscript = ""
            )
        }
    }

    private suspend fun processCapturedSpeech(samples: FloatArray) {
        if (_uiState.value.voiceState == VoiceState.PROCESSING ||
            _uiState.value.voiceState == VoiceState.THINKING
        ) {
            return
        }
        silenceMonitorJob?.cancel()
        captureEngine.stopCapture()
        captureDurationMs = System.currentTimeMillis() - captureStartMs

        _uiState.value = _uiState.value.copy(
            voiceState = VoiceState.PROCESSING,
            errorMessage = null
        )

        val sttRes = sttEngine.transcribe(samples, config.sampleRate)
        if (sttRes.isFailure) {
            _uiState.value = _uiState.value.copy(
                voiceState = VoiceState.ERROR,
                errorMessage = "Speech recognition failed: ${sttRes.exceptionOrNull()?.localizedMessage}"
            )
            return
        }

        val result = sttRes.getOrThrow()
        sttDurationMs = result.durationMs
        val transcript = result.text.trim()
        Log.i(TAG, "Speech recognition result received (length=${transcript.length}, durationMs=$sttDurationMs)")
        if (transcript.isEmpty()) {
            _uiState.value = _uiState.value.copy(
                voiceState = VoiceState.IDLE,
                liveTranscript = ""
            )
            return
        }

        _uiState.value = _uiState.value.copy(liveTranscript = transcript)
        handleRecognizedTranscript(transcript)
    }

    fun prepareExternalAiTurn(label: String) {
        if (_uiState.value.voiceState == VoiceState.SPEAKING ||
            _uiState.value.voiceState == VoiceState.THINKING
        ) {
            interruptPlaybackAndAi()
        }
        aiStartMs = System.currentTimeMillis()
        aiFirstTokenMs = 0L
        aiTotalMs = 0L
        ttsFirstAudioMs = 0L
        ttsGenTotalMs = 0L
        playbackTotalMs = 0L
        sentenceChunker.reset()
        prepareTtsWorker()
        _uiState.value = _uiState.value.copy(
            voiceState = VoiceState.THINKING,
            liveTranscript = label,
            displayResponse = "",
            spokenResponse = "",
            errorMessage = null
        )
    }

    fun handleRecognizedTranscript(transcript: String) {
        val cmd = LocalVoiceCommandRouter.match(transcript)
        if (cmd != null) {
            when (cmd) {
                LocalVoiceCommand.STOP_SPEAKING -> {
                    stopAll()
                    return
                }
                LocalVoiceCommand.REPEAT_LAST -> {
                    if (lastSpokenResponseText.isNotBlank()) {
                        speakText(lastSpokenResponseText)
                        return
                    }
                }
                else -> {
                    if (onLocalCommand(cmd)) {
                        _uiState.value = _uiState.value.copy(voiceState = VoiceState.IDLE)
                        return
                    }
                }
            }
        }

        // Submit to PyMentor AI Agent
        aiStartMs = System.currentTimeMillis()
        aiFirstTokenMs = 0L
        aiTotalMs = 0L
        ttsFirstAudioMs = 0L
        ttsGenTotalMs = 0L
        playbackTotalMs = 0L

        sentenceChunker.reset()
        prepareTtsWorker()

        _uiState.value = _uiState.value.copy(
            voiceState = VoiceState.THINKING,
            displayResponse = "",
            spokenResponse = "",
            errorMessage = null
        )
        onSubmitTranscript(transcript)
    }

    fun onAiToken(token: String) {
        if (_uiState.value.voiceState != VoiceState.THINKING &&
            _uiState.value.voiceState != VoiceState.SPEAKING
        ) {
            return
        }
        if (aiFirstTokenMs == 0L && token.isNotEmpty()) {
            aiFirstTokenMs = System.currentTimeMillis() - aiStartMs
        }
        val updatedDisplay = _uiState.value.displayResponse + token
        _uiState.value = _uiState.value.copy(displayResponse = updatedDisplay)
    }

    fun onAiCompleted(fullText: String, autoSpeak: Boolean = true) {
        aiTotalMs = if (aiStartMs > 0L) System.currentTimeMillis() - aiStartMs else 0L
        Log.i(TAG, "AI response completed (chars=${fullText.length}, autoSpeak=$autoSpeak, totalMs=$aiTotalMs)")

        val spoken = SpeechSanitizer.sanitizeForSpeech(
            fullText,
            maxSentences = config.spokenLengthMode.maxSentences
        )
        lastSpokenResponseText = spoken
        _uiState.value = _uiState.value.copy(
            displayResponse = fullText,
            spokenResponse = spoken
        )

        if (!autoSpeak || spoken.isBlank()) {
            ttsQueue.close()
            _uiState.value = _uiState.value.copy(voiceState = VoiceState.IDLE)
            publishMetrics()
            return
        }

        // Ensure microphone capture is stopped before speaking to avoid feedback loops
        silenceMonitorJob?.cancel()
        captureEngine.stopCapture()

        if (ttsWorkerJob == null || ttsWorkerJob?.isActive != true) {
            prepareTtsWorker()
        }
        val sentences = SpeechSanitizer.splitIntoSentences(spoken)
        Log.d(TAG, "Enqueuing ${sentences.size} cleaned sentences for TTS playback")
        sentences.forEach { ttsQueue.trySend(it) }
        ttsQueue.close()
    }

    fun onAiError(message: String) {
        Log.e(TAG, "AI error: $message")
        ttsQueue.close()
        ttsWorkerJob?.cancel()
        _uiState.value = _uiState.value.copy(
            voiceState = VoiceState.ERROR,
            errorMessage = message
        )
    }

    fun replayLastResponse() {
        val text = lastSpokenResponseText.ifBlank { _uiState.value.displayResponse }
        if (text.isBlank()) return
        Log.d(TAG, "Replaying last AI response")
        speakText(text)
    }

    fun speakText(text: String) {
        val clean = SpeechSanitizer.sanitizeForSpeech(text, maxSentences = config.spokenLengthMode.maxSentences)
        if (clean.isBlank()) return
        lastSpokenResponseText = clean
        silenceMonitorJob?.cancel()
        captureEngine.stopCapture()
        stopSpeakingOnly()
        prepareTtsWorker()
        _uiState.value = _uiState.value.copy(
            voiceState = VoiceState.SPEAKING,
            spokenResponse = clean,
            errorMessage = null
        )
        SpeechSanitizer.splitIntoSentences(clean).forEach { ttsQueue.trySend(it) }
        ttsQueue.close()
    }

    private fun prepareTtsWorker() {
        ttsWorkerJob?.cancel()
        ttsQueue.close()
        ttsQueue = Channel(Channel.UNLIMITED)

        ttsWorkerJob = scope.launch {
            val ttsSpec = VoiceModelCatalog.findById(selectedTtsModelId)
                ?: VoiceModelCatalog.ttsModels.first()
            val localInstalled = downloadManager.isModelInstalled(ttsSpec)

            if (localInstalled && isLowMemoryDevice()) {
                sttEngine.unload()
            }

            var useLocalTts = false
            if (localInstalled) {
                if (!ttsEngine.isLoaded || ttsEngine.activeModelId != ttsSpec.id) {
                    val res = ttsEngine.loadModel(downloadManager.getModelDir(ttsSpec.id), ttsSpec)
                    useLocalTts = res.isSuccess
                } else {
                    useLocalTts = true
                }
            }

            val fallbackActive = !useLocalTts && useSystemTtsFallbackWhenMissing
            _uiState.value = _uiState.value.copy(
                isTtsModelMissing = !localInstalled,
                usingSystemTtsFallback = fallbackActive,
                activeTtsModelId = if (useLocalTts) ttsSpec.id else null
            )

            if (!useLocalTts && !fallbackActive) {
                Log.e(TAG, "No local TTS model loaded and system TTS fallback disabled")
                _uiState.value = _uiState.value.copy(
                    voiceState = VoiceState.ERROR,
                    errorMessage = "No voice output model installed. Enable System Voice Fallback or download a TTS model."
                )
                return@launch
            }

            try {
                for (sentence in ttsQueue) {
                    if (sentence.isBlank()) continue
                    _uiState.value = _uiState.value.copy(voiceState = VoiceState.SPEAKING)
                    Log.d(TAG, "TTS speak start (local=$useLocalTts, chars=${sentence.length})")

                    if (useLocalTts) {
                        val audioRes = ttsEngine.synthesize(sentence, speed = config.speechRate)
                        val audio = audioRes.getOrNull()
                        if (audio != null && audio.samples.isNotEmpty()) {
                            if (ttsFirstAudioMs == 0L && aiStartMs > 0L) {
                                ttsFirstAudioMs = System.currentTimeMillis() - aiStartMs
                            }
                            ttsGenTotalMs += audio.generationTimeMs
                            playbackTotalMs += playbackEngine.playSamples(
                                samples = audio.samples,
                                sampleRate = audio.sampleRate,
                                pitchMultiplier = config.speechPitch
                            )
                        } else if (fallbackActive) {
                            playbackEngine.requestAudioFocus()
                            val res = try {
                                systemTtsFallback.speakBlocking(sentence, config.speechRate, config.speechPitch)
                            } finally {
                                playbackEngine.abandonAudioFocus()
                            }
                            if (res.isFailure) {
                                throw res.exceptionOrNull() ?: IllegalStateException("TTS playback failed.")
                            }
                        }
                    } else if (fallbackActive) {
                        if (ttsFirstAudioMs == 0L && aiStartMs > 0L) {
                            ttsFirstAudioMs = System.currentTimeMillis() - aiStartMs
                        }
                        val t0 = System.currentTimeMillis()
                        playbackEngine.requestAudioFocus()
                        val res = try {
                            systemTtsFallback.speakBlocking(sentence, config.speechRate, config.speechPitch)
                        } finally {
                            playbackEngine.abandonAudioFocus()
                        }
                        if (res.isFailure) {
                            throw res.exceptionOrNull() ?: IllegalStateException("System TTS playback failed.")
                        }
                        playbackTotalMs += System.currentTimeMillis() - t0
                    }
                }

                Log.i(TAG, "TTS speak completed (playbackTotalMs=$playbackTotalMs)")
                publishMetrics()
                if (_uiState.value.voiceState == VoiceState.SPEAKING ||
                    _uiState.value.voiceState == VoiceState.THINKING
                ) {
                    if (config.continuousMode && !_uiState.value.isMuted) {
                        delay(350L)
                        startListening()
                    } else {
                        _uiState.value = _uiState.value.copy(voiceState = VoiceState.IDLE)
                    }
                }
            } catch (_: CancellationException) {
                Log.d(TAG, "TTS worker cancelled cleanly (interrupted/stopped)")
            } catch (e: Exception) {
                Log.e(TAG, "TTS playback error: ${e.localizedMessage}", e)
                _uiState.value = _uiState.value.copy(
                    voiceState = VoiceState.ERROR,
                    errorMessage = e.localizedMessage ?: "Text-to-Speech failed to play audio."
                )
            }
        }
    }

    fun togglePauseSpeaking() {
        val next = !_uiState.value.isPausedSpeaking
        _uiState.value = _uiState.value.copy(isPausedSpeaking = next)
        playbackEngine.setPaused(next)
    }

    fun interruptAndListen() {
        interruptPlaybackAndAi()
        _uiState.value = _uiState.value.copy(voiceState = VoiceState.INTERRUPTED)
        startListening()
    }

    private fun interruptPlaybackAndAi() {
        onCancelAiGeneration()
        stopSpeakingOnly()
        sentenceChunker.reset()
    }

    fun stopSpeakingOnly() {
        ttsWorkerJob?.cancel()
        ttsWorkerJob = null
        ttsQueue.close()
        playbackEngine.stopImmediately()
        playbackEngine.abandonAudioFocus()
        systemTtsFallback.stopImmediately()
        _uiState.value = _uiState.value.copy(isPausedSpeaking = false)
    }

    fun stopAll() {
        Log.d(TAG, "stopAll called")
        silenceMonitorJob?.cancel()
        captureEngine.stopCapture()
        interruptPlaybackAndAi()
        _uiState.value = _uiState.value.copy(
            voiceState = VoiceState.IDLE,
            micAmplitude = 0f,
            speakerAmplitude = 0f,
            isPausedSpeaking = false
        )
    }

    fun endSession() {
        Log.i(TAG, "Session terminated by user")
        silenceMonitorJob?.cancel()
        captureEngine.stopCapture()
        interruptPlaybackAndAi()
        _uiState.value = _uiState.value.copy(
            voiceState = VoiceState.SESSION_ENDED,
            micAmplitude = 0f,
            speakerAmplitude = 0f,
            isPausedSpeaking = false,
            liveTranscript = "",
            errorMessage = null
        )
    }

    fun resetSessionIfEnded() {
        if (_uiState.value.voiceState == VoiceState.SESSION_ENDED) {
            _uiState.value = _uiState.value.copy(
                voiceState = VoiceState.IDLE,
                errorMessage = null
            )
        }
    }

    fun clearError() {
        systemTtsFallback.reinitialize()
        _uiState.value = _uiState.value.copy(
            errorMessage = null,
            voiceState = if (_uiState.value.voiceState == VoiceState.ERROR) VoiceState.IDLE else _uiState.value.voiceState
        )
    }

    fun onAppBackgrounded() {
        if (_uiState.value.voiceState != VoiceState.IDLE) {
            stopAll()
        }
    }

    fun release() {
        stopAll()
        captureEngine.release()
        playbackEngine.release()
        systemTtsFallback.release()
        vadEngine.release()
        scope.launch(Dispatchers.IO) {
            sttEngine.unload()
            ttsEngine.unload()
        }
    }

    private fun isLowMemoryDevice(): Boolean {
        val am = context.getSystemService(Context.ACTIVITY_SERVICE) as? ActivityManager ?: return false
        val info = ActivityManager.MemoryInfo()
        am.getMemoryInfo(info)
        return info.lowMemory || info.availMem < 400L * 1024L * 1024L
    }

    private fun publishMetrics() {
        val runtime = Runtime.getRuntime()
        val usedHeap = runtime.totalMemory() - runtime.freeMemory()
        val metrics = VoiceMetrics(
            sessionId = sessionId,
            modelLoadMs = modelLoadMs,
            audioCaptureMs = captureDurationMs,
            sttProcessingMs = sttDurationMs,
            sttLatencyMs = sttDurationMs,
            aiFirstTokenMs = aiFirstTokenMs,
            aiTotalResponseMs = aiTotalMs,
            ttsFirstAudioMs = ttsFirstAudioMs,
            ttsGenerationMs = ttsGenTotalMs,
            audioPlaybackMs = playbackTotalMs,
            peakMemoryBytes = usedHeap,
            totalSessionDurationMs = if (sessionStartMs > 0L) System.currentTimeMillis() - sessionStartMs else 0L,
            sttEngineName = sttEngine.activeModelId ?: "none",
            ttsEngineName = ttsEngine.activeModelId ?: if (_uiState.value.usingSystemTtsFallback) "android-tts" else "none"
        )
        _uiState.value = _uiState.value.copy(lastMetrics = metrics)
    }
}
