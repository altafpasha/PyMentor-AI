package com.pymentor.ai.voice.engines

import android.content.Context
import android.speech.tts.TextToSpeech
import android.speech.tts.UtteranceProgressListener
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import java.util.Locale
import java.util.UUID

class AndroidSystemTtsFallback(context: Context) {

    private var tts: TextToSpeech? = null
    private val _isReady = MutableStateFlow(false)
    val isReady: StateFlow<Boolean> = _isReady.asStateFlow()

    @Volatile
    private var currentUtterance: CompletableDeferred<Unit>? = null

    init {
        tts = TextToSpeech(context.applicationContext) { status ->
            val ok = status == TextToSpeech.SUCCESS
            if (ok) {
                tts?.language = Locale.US
                tts?.setOnUtteranceProgressListener(object : UtteranceProgressListener() {
                    override fun onStart(utteranceId: String?) {}
                    override fun onDone(utteranceId: String?) {
                        currentUtterance?.complete(Unit)
                    }

                    @Deprecated("Deprecated in Java")
                    override fun onError(utteranceId: String?) {
                        currentUtterance?.complete(Unit)
                    }
                })
            }
            _isReady.value = ok
        }
    }

    suspend fun speakBlocking(text: String, rate: Float = 1.0f, pitch: Float = 1.0f) {
        val engine = tts ?: return
        if (!_isReady.value || text.isBlank()) return
        val deferred = CompletableDeferred<Unit>()
        currentUtterance = deferred
        engine.setSpeechRate(rate.coerceIn(0.6f, 1.8f))
        engine.setPitch(pitch.coerceIn(0.7f, 1.4f))
        engine.speak(text.take(1500), TextToSpeech.QUEUE_FLUSH, null, UUID.randomUUID().toString())
        deferred.await()
    }

    fun stopImmediately() {
        currentUtterance?.complete(Unit)
        currentUtterance = null
        runCatching { tts?.stop() }
    }

    fun release() {
        stopImmediately()
        runCatching { tts?.shutdown() }
        tts = null
        _isReady.value = false
    }
}
