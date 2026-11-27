package com.pymentor.ai.voice.audio

import android.content.Context
import android.media.AudioAttributes
import android.media.AudioFocusRequest
import android.media.AudioFormat
import android.media.AudioManager
import android.media.AudioTrack
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.withContext
import java.util.concurrent.atomic.AtomicBoolean
import kotlin.math.abs
import kotlin.math.sqrt

class AudioPlaybackEngine(
    context: Context
) {
    private val audioManager = context.applicationContext.getSystemService(Context.AUDIO_SERVICE) as AudioManager

    @Volatile
    private var audioTrack: AudioTrack? = null
    private var focusRequest: AudioFocusRequest? = null
    private val stopRequested = AtomicBoolean(false)
    private val paused = AtomicBoolean(false)

    private val _isPlaying = MutableStateFlow(false)
    val isPlaying: StateFlow<Boolean> = _isPlaying.asStateFlow()

    private val _amplitude = MutableStateFlow(0f)
    val amplitude: StateFlow<Float> = _amplitude.asStateFlow()

    var onAudioFocusLost: (() -> Unit)? = null

    private val focusListener = AudioManager.OnAudioFocusChangeListener { change ->
        if (change == AudioManager.AUDIOFOCUS_LOSS ||
            change == AudioManager.AUDIOFOCUS_LOSS_TRANSIENT ||
            change == AudioManager.AUDIOFOCUS_LOSS_TRANSIENT_CAN_DUCK
        ) {
            onAudioFocusLost?.invoke()
        }
    }

    fun requestAudioFocus(): Boolean {
        val attrs = AudioAttributes.Builder()
            .setUsage(AudioAttributes.USAGE_ASSISTANT)
            .setContentType(AudioAttributes.CONTENT_TYPE_SPEECH)
            .build()
        val req = AudioFocusRequest.Builder(AudioManager.AUDIOFOCUS_GAIN_TRANSIENT_MAY_DUCK)
            .setAudioAttributes(attrs)
            .setOnAudioFocusChangeListener(focusListener)
            .build()
        focusRequest = req
        return audioManager.requestAudioFocus(req) == AudioManager.AUDIOFOCUS_REQUEST_GRANTED
    }

    fun abandonAudioFocus() {
        focusRequest?.let { req ->
            runCatching { audioManager.abandonAudioFocusRequest(req) }
        }
        focusRequest = null
    }

    suspend fun playSamples(
        samples: FloatArray,
        sampleRate: Int,
        pitchMultiplier: Float = 1.0f
    ): Long = withContext(Dispatchers.IO) {
        if (samples.isEmpty()) return@withContext 0L
        stopRequested.set(false)
        paused.set(false)
        requestAudioFocus()

        val effectiveRate = (sampleRate * pitchMultiplier.coerceIn(0.8f, 1.25f)).toInt()
        val minBuf = AudioTrack.getMinBufferSize(
            effectiveRate,
            AudioFormat.CHANNEL_OUT_MONO,
            AudioFormat.ENCODING_PCM_FLOAT
        ).coerceAtLeast(4096)

        val attrs = AudioAttributes.Builder()
            .setUsage(AudioAttributes.USAGE_ASSISTANT)
            .setContentType(AudioAttributes.CONTENT_TYPE_SPEECH)
            .build()
        val format = AudioFormat.Builder()
            .setSampleRate(effectiveRate)
            .setChannelMask(AudioFormat.CHANNEL_OUT_MONO)
            .setEncoding(AudioFormat.ENCODING_PCM_FLOAT)
            .build()

        val track = AudioTrack.Builder()
            .setAudioAttributes(attrs)
            .setAudioFormat(format)
            .setBufferSizeInBytes(minBuf * 2)
            .setTransferMode(AudioTrack.MODE_STREAM)
            .build()

        audioTrack = track
        _isPlaying.value = true
        val startMs = System.currentTimeMillis()

        try {
            track.play()
            val chunkSize = 1024
            var offset = 0
            while (offset < samples.size && !stopRequested.get()) {
                while (paused.get() && !stopRequested.get()) {
                    Thread.sleep(25)
                }
                if (stopRequested.get()) break

                val count = minOf(chunkSize, samples.size - offset)
                // Compute RMS for real waveform visualization
                var sumSq = 0.0
                for (i in offset until offset + count) {
                    val s = samples[i]
                    sumSq += s * s
                }
                val rms = sqrt(sumSq / count).toFloat()
                _amplitude.value = (rms * 3.5f).coerceIn(0f, 1f)

                val written = track.write(samples, offset, count, AudioTrack.WRITE_BLOCKING)
                if (written < 0) break
                offset += written
            }
        } catch (_: Throwable) {
            // Playback interrupted or stopped
        } finally {
            _amplitude.value = 0f
            _isPlaying.value = false
            runCatching {
                if (track.playState == AudioTrack.PLAYSTATE_PLAYING) {
                    track.pause()
                    track.flush()
                    track.stop()
                }
            }
            runCatching { track.release() }
            if (audioTrack === track) {
                audioTrack = null
            }
        }
        System.currentTimeMillis() - startMs
    }

    fun setPaused(pause: Boolean) {
        paused.set(pause)
        val track = audioTrack ?: return
        runCatching {
            if (pause && track.playState == AudioTrack.PLAYSTATE_PLAYING) {
                track.pause()
                _amplitude.value = 0f
            } else if (!pause && track.playState == AudioTrack.PLAYSTATE_PAUSED) {
                track.play()
            }
        }
    }

    fun stopImmediately() {
        stopRequested.set(true)
        paused.set(false)
        _amplitude.value = 0f
        _isPlaying.value = false
        val track = audioTrack
        if (track != null) {
            runCatching { track.pause() }
            runCatching { track.flush() }
            runCatching { track.stop() }
        }
    }

    fun release() {
        stopImmediately()
        abandonAudioFocus()
    }
}
