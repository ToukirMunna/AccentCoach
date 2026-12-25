package com.toukirstudio.accentcoach.data.audio

import android.annotation.SuppressLint
import android.media.AudioFormat
import android.media.AudioRecord
import android.media.MediaRecorder
import com.toukirstudio.accentcoach.di.DispatcherProvider
import com.toukirstudio.accentcoach.domain.model.AudioBuffer
import kotlin.math.sqrt
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/**
 * Low-overhead 16 kHz mono PCM recorder backed by [AudioRecord] with live RMS level.
 */
class AudioRecorder(private val dispatchers: DispatcherProvider) {

    private val _amplitude = MutableStateFlow(0f)
    val amplitude: StateFlow<Float> = _amplitude.asStateFlow()

    private val _isRecording = MutableStateFlow(false)
    val isRecording: StateFlow<Boolean> = _isRecording.asStateFlow()

    private var recordJob: Job? = null
    private var activeRecorder: AudioRecord? = null
    private val captured = ArrayList<Short>(AudioBuffer.DEFAULT_SAMPLE_RATE * 10)
    private val lock = Any()

    @SuppressLint("MissingPermission")
    fun start(scope: CoroutineScope): Boolean {
        if (_isRecording.value) return false
        val sr = AudioBuffer.DEFAULT_SAMPLE_RATE
        val minBuf = AudioRecord.getMinBufferSize(
            sr,
            AudioFormat.CHANNEL_IN_MONO,
            AudioFormat.ENCODING_PCM_16BIT
        ).coerceAtLeast(sr / 2)

        val recorder = runCatching {
            AudioRecord(
                MediaRecorder.AudioSource.VOICE_RECOGNITION,
                sr,
                AudioFormat.CHANNEL_IN_MONO,
                AudioFormat.ENCODING_PCM_16BIT,
                minBuf * 2
            )
        }.getOrNull() ?: return false

        if (recorder.state != AudioRecord.STATE_INITIALIZED) {
            recorder.release()
            return false
        }

        synchronized(lock) { captured.clear() }
        activeRecorder = recorder
        _isRecording.value = true
        recorder.startRecording()

        val chunk = ShortArray(1024)
        recordJob = scope.launch(dispatchers.io) {
            try {
                while (isActive && _isRecording.value) {
                    val read = recorder.read(chunk, 0, chunk.size)
                    if (read > 0) {
                        var sumSq = 0.0
                        synchronized(lock) {
                            for (i in 0 until read) {
                                val s = chunk[i]
                                captured.add(s)
                                val norm = s / 32768.0
                                sumSq += norm * norm
                            }
                        }
                        val rms = sqrt(sumSq / read).toFloat()
                        _amplitude.value = (rms * 4.5f).coerceIn(0f, 1f)
                    }
                }
            } finally {
                _amplitude.value = 0f
            }
        }
        return true
    }

    suspend fun stop(): AudioBuffer = withContext(dispatchers.io) {
        _isRecording.value = false
        recordJob?.join()
        recordJob = null
        activeRecorder?.let { rec ->
            runCatching { rec.stop() }
            rec.release()
        }
        activeRecorder = null
        _amplitude.value = 0f

        val floats = synchronized(lock) {
            FloatArray(captured.size) { i -> (captured[i] / 32768f).coerceIn(-1f, 1f) }
        }
        AudioBuffer(floats, AudioBuffer.DEFAULT_SAMPLE_RATE)
    }

    fun release() {
        _isRecording.value = false
        recordJob?.cancel()
        recordJob = null
        activeRecorder?.let { rec ->
            runCatching { rec.stop() }
            rec.release()
        }
        activeRecorder = null
        _amplitude.value = 0f
    }
}
