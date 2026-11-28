package com.pymentor.ai.voice.engines

import android.content.Context
import android.media.AudioAttributes
import android.speech.tts.TextToSpeech
import android.speech.tts.UtteranceProgressListener
import android.util.Log
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.withTimeoutOrNull
import java.util.Locale
import java.util.UUID

class AndroidSystemTtsFallback(context: Context) {

    companion object {
        private const val TAG = "PyMentorVoice"
    }

    private val appContext = context.applicationContext
    private var tts: TextToSpeech? = null

    private val _isReady = MutableStateFlow(false)
    val isReady: StateFlow<Boolean> = _isReady.asStateFlow()

    private val _initError = MutableStateFlow<String?>(null)
    val initError: StateFlow<String?> = _initError.asStateFlow()

    @Volatile
    private var initDeferred = CompletableDeferred<Boolean>()

    @Volatile
    private var currentUtterance: CompletableDeferred<Result<Unit>>? = null

    @Volatile
    private var preferredLocale: Locale = Locale.US

    init {
        initializeEngine()
    }

    fun setLanguage(languageTag: String) {
        val locale = when (languageTag.lowercase()) {
            "en", "en-us" -> Locale.US
            "en-gb" -> Locale.UK
            "en-in" -> Locale("en", "IN")
            else -> Locale.forLanguageTag(languageTag).takeIf { it.language.isNotBlank() } ?: Locale.US
        }
        preferredLocale = locale
        tts?.let { applyLanguage(it, locale) }
    }

    fun reinitialize() {
        Log.d(TAG, "Reinitializing Android system TTS")
        release()
        initDeferred = CompletableDeferred()
        initializeEngine()
    }

    private fun initializeEngine() {
        _initError.value = null
        _isReady.value = false
        try {
            tts = TextToSpeech(appContext) { status ->
                if (status == TextToSpeech.SUCCESS) {
                    val engine = tts
                    if (engine == null) {
                        Log.e(TAG, "TTS init callback succeeded but engine reference is null")
                        _initError.value = "System TTS engine unavailable."
                        _isReady.value = false
                        initDeferred.complete(false)
                        return@TextToSpeech
                    }
                    engine.setAudioAttributes(
                        AudioAttributes.Builder()
                            .setUsage(AudioAttributes.USAGE_ASSISTANT)
                            .setContentType(AudioAttributes.CONTENT_TYPE_SPEECH)
                            .build()
                    )
                    val langOk = applyLanguage(engine, preferredLocale)
                    engine.setOnUtteranceProgressListener(object : UtteranceProgressListener() {
                        override fun onStart(utteranceId: String?) {
                            Log.d(TAG, "System TTS utterance started: $utteranceId")
                        }

                        override fun onDone(utteranceId: String?) {
                            Log.d(TAG, "System TTS utterance completed: $utteranceId")
                            currentUtterance?.complete(Result.success(Unit))
                        }

                        @Deprecated("Deprecated in Java")
                        override fun onError(utteranceId: String?) {
                            Log.e(TAG, "System TTS utterance error (legacy): $utteranceId")
                            currentUtterance?.complete(
                                Result.failure(IllegalStateException("System TTS playback failed."))
                            )
                        }

                        override fun onError(utteranceId: String?, errorCode: Int) {
                            Log.e(TAG, "System TTS utterance error ($errorCode): $utteranceId")
                            currentUtterance?.complete(
                                Result.failure(IllegalStateException("System TTS playback failed (code $errorCode)."))
                            )
                        }

                        override fun onStop(utteranceId: String?, interrupted: Boolean) {
                            Log.d(TAG, "System TTS utterance stopped (interrupted=$interrupted): $utteranceId")
                            currentUtterance?.complete(Result.success(Unit))
                        }
                    })
                    _isReady.value = langOk
                    Log.i(TAG, "System TTS initialized: ready=$langOk, locale=$preferredLocale")
                    initDeferred.complete(langOk)
                } else {
                    Log.e(TAG, "System TTS initialization failed with status=$status")
                    _initError.value = "Text-to-Speech engine failed to initialize (status $status)."
                    _isReady.value = false
                    initDeferred.complete(false)
                }
            }
        } catch (e: Exception) {
            Log.e(TAG, "Exception creating TextToSpeech", e)
            _initError.value = "Text-to-Speech unavailable: ${e.localizedMessage ?: "unknown error"}"
            _isReady.value = false
            initDeferred.complete(false)
        }
    }

    private fun applyLanguage(engine: TextToSpeech, locale: Locale): Boolean {
        val result = runCatching { engine.setLanguage(locale) }.getOrElse { TextToSpeech.LANG_NOT_SUPPORTED }
        Log.d(TAG, "TTS setLanguage($locale) -> $result")
        if (result == TextToSpeech.LANG_MISSING_DATA || result == TextToSpeech.LANG_NOT_SUPPORTED) {
            val fallbackRes = runCatching { engine.setLanguage(Locale.getDefault()) }.getOrElse { TextToSpeech.LANG_NOT_SUPPORTED }
            Log.w(TAG, "TTS locale $locale unsupported ($result); fallback Locale.getDefault() -> $fallbackRes")
            if (fallbackRes == TextToSpeech.LANG_MISSING_DATA || fallbackRes == TextToSpeech.LANG_NOT_SUPPORTED) {
                _initError.value = "TTS voice data for ${locale.displayLanguage} is not installed on this device."
                return false
            }
        }
        _initError.value = null
        return true
    }

    suspend fun ensureReady(timeoutMs: Long = 2500L): Boolean {
        if (_isReady.value && tts != null) return true
        if (tts == null) {
            reinitialize()
        }
        val ready = withTimeoutOrNull(timeoutMs) { initDeferred.await() } ?: false
        return ready && _isReady.value && tts != null
    }

    suspend fun speakBlocking(text: String, rate: Float = 1.0f, pitch: Float = 1.0f): Result<Unit> {
        if (text.isBlank()) return Result.success(Unit)
        if (!ensureReady()) {
            val msg = _initError.value ?: "System Text-to-Speech is not ready."
            Log.e(TAG, "speakBlocking aborted: $msg")
            return Result.failure(IllegalStateException(msg))
        }
        val engine = tts ?: return Result.failure(IllegalStateException("TTS engine not initialized."))

        val deferred = CompletableDeferred<Result<Unit>>()
        currentUtterance = deferred

        engine.setSpeechRate(rate.coerceIn(0.6f, 1.8f))
        engine.setPitch(pitch.coerceIn(0.7f, 1.4f))

        val utteranceId = UUID.randomUUID().toString()
        val status = engine.speak(text.take(1500), TextToSpeech.QUEUE_FLUSH, null, utteranceId)
        if (status != TextToSpeech.SUCCESS) {
            currentUtterance = null
            val err = IllegalStateException("System TTS speak() returned error ($status).")
            Log.e(TAG, err.message ?: "TTS speak error")
            return Result.failure(err)
        }

        return deferred.await()
    }

    fun stopImmediately() {
        currentUtterance?.complete(Result.success(Unit))
        currentUtterance = null
        runCatching { tts?.stop() }
    }

    fun release() {
        stopImmediately()
        runCatching { tts?.shutdown() }
        tts = null
        _isReady.value = false
        if (!initDeferred.isCompleted) {
            initDeferred.complete(false)
        }
    }
}
