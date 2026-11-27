package com.pymentor.ai.voice.audio

import android.Manifest
import android.annotation.SuppressLint
import android.content.Context
import android.content.pm.PackageManager
import android.media.AudioFormat
import android.media.AudioRecord
import android.media.MediaRecorder
import androidx.core.content.ContextCompat
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlin.math.sqrt

class AudioCaptureEngine(
    private val context: Context,
    private val sampleRate: Int = 16000,
    private val ioDispatcher: CoroutineDispatcher = Dispatchers.IO
) {
    private var audioRecord: AudioRecord? = null
    private var captureJob: Job? = null

    private val _isCapturing = MutableStateFlow(false)
    val isCapturing: StateFlow<Boolean> = _isCapturing.asStateFlow()

    private val _amplitude = MutableStateFlow(0f)
    val amplitude: StateFlow<Float> = _amplitude.asStateFlow()

    fun hasRecordPermission(): Boolean {
        return ContextCompat.checkSelfPermission(
            context,
            Manifest.permission.RECORD_AUDIO
        ) == PackageManager.PERMISSION_GRANTED
    }

    @SuppressLint("MissingPermission")
    fun startCapture(
        scope: CoroutineScope,
        onSamples: (FloatArray) -> Unit,
        onError: (String) -> Unit
    ): Boolean {
        if (!hasRecordPermission()) {
            onError("Microphone permission is required for voice input.")
            return false
        }
        if (_isCapturing.value) return true

        val minBufBytes = AudioRecord.getMinBufferSize(
            sampleRate,
            AudioFormat.CHANNEL_IN_MONO,
            AudioFormat.ENCODING_PCM_16BIT
        )
        if (minBufBytes <= 0) {
            onError("Microphone audio hardware is unavailable on this device.")
            return false
        }

        // 512-sample frames (~32ms at 16kHz) align cleanly with Silero VAD window size (512)
        val frameSamples = 512
        val bufferBytes = maxOf(minBufBytes * 2, frameSamples * 2 * 4)

        val recorder = try {
            AudioRecord(
                MediaRecorder.AudioSource.VOICE_COMMUNICATION,
                sampleRate,
                AudioFormat.CHANNEL_IN_MONO,
                AudioFormat.ENCODING_PCM_16BIT,
                bufferBytes
            )
        } catch (_: Throwable) {
            null
        } ?: run {
            onError("Failed to initialize microphone AudioRecord.")
            return false
        }

        if (recorder.state != AudioRecord.STATE_INITIALIZED) {
            runCatching { recorder.release() }
            onError("Microphone AudioRecord failed to initialize.")
            return false
        }

        audioRecord = recorder
        _isCapturing.value = true

        captureJob = scope.launch(ioDispatcher) {
            val shortBuf = ShortArray(frameSamples)
            val floatBuf = FloatArray(frameSamples)
            try {
                recorder.startRecording()
                while (isActive && _isCapturing.value) {
                    val read = recorder.read(shortBuf, 0, frameSamples)
                    if (read > 0) {
                        var sumSq = 0.0
                        val out = if (read == frameSamples) floatBuf else FloatArray(read)
                        for (i in 0 until read) {
                            val f = shortBuf[i] / 32768.0f
                            out[i] = f
                            sumSq += f * f
                        }
                        val rms = sqrt(sumSq / read).toFloat()
                        _amplitude.value = (rms * 4.5f).coerceIn(0f, 1f)
                        onSamples(out.copyOf())
                    } else if (read < 0) {
                        onError("Microphone read error ($read).")
                        break
                    }
                }
            } catch (t: Throwable) {
                if (isActive) {
                    onError("Microphone capture interrupted: ${t.localizedMessage ?: "unknown"}")
                }
            } finally {
                _amplitude.value = 0f
                _isCapturing.value = false
                runCatching {
                    if (recorder.recordingState == AudioRecord.RECORDSTATE_RECORDING) {
                        recorder.stop()
                    }
                }
                runCatching { recorder.release() }
                if (audioRecord === recorder) {
                    audioRecord = null
                }
            }
        }
        return true
    }

    fun stopCapture() {
        _isCapturing.value = false
        _amplitude.value = 0f
        captureJob?.cancel()
        captureJob = null
        val recorder = audioRecord
        audioRecord = null
        if (recorder != null) {
            runCatching {
                if (recorder.recordingState == AudioRecord.RECORDSTATE_RECORDING) {
                    recorder.stop()
                }
            }
            runCatching { recorder.release() }
        }
    }

    fun release() {
        stopCapture()
    }
}
