package com.toukirstudio.accentcoach.data.audio

import android.media.AudioAttributes
import android.media.MediaPlayer
import android.media.PlaybackParams
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch

/**
 * Playback engine supporting pitch-preserved speed control, looping,
 * segment playback (`startMs..endMs`), and A/B back-to-back comparison replay.
 */
class AudioPlayer {

    private val _playingTag = MutableStateFlow<String?>(null)
    val playingTag: StateFlow<String?> = _playingTag.asStateFlow()

    private val _progress = MutableStateFlow(0f)
    val progress: StateFlow<Float> = _progress.asStateFlow()

    private var player: MediaPlayer? = null
    private var monitorJob: Job? = null
    private var sequenceJob: Job? = null

    fun play(
        scope: CoroutineScope,
        path: String,
        tag: String,
        speed: Float = 1.0f,
        loop: Boolean = false,
        startMs: Long = 0L,
        endMs: Long? = null,
        onComplete: () -> Unit = {}
    ) {
        stop()
        startSingle(scope, path, tag, speed, loop, startMs, endMs, onComplete)
    }

    fun playAB(
        scope: CoroutineScope,
        refPath: String,
        refStartMs: Long,
        refEndMs: Long,
        userPath: String,
        userStartMs: Long,
        userEndMs: Long,
        speed: Float = 1.0f
    ) {
        stop()
        sequenceJob = scope.launch {
            playSegmentSuspend(scope, refPath, "ab_ref", speed, refStartMs, refEndMs)
            delay(260L)
            playSegmentSuspend(scope, userPath, "ab_user", speed, userStartMs, userEndMs)
            _playingTag.value = null
            _progress.value = 0f
        }
    }

    private suspend fun playSegmentSuspend(
        scope: CoroutineScope,
        path: String,
        tag: String,
        speed: Float,
        startMs: Long,
        endMs: Long
    ) {
        var finished = false
        startSingle(scope, path, tag, speed, loop = false, startMs = startMs, endMs = endMs) {
            finished = true
        }
        val maxWaitMs = (((endMs - startMs).coerceAtLeast(300L) / speed) + 800L).toLong()
        var elapsed = 0L
        while (!finished && elapsed < maxWaitMs) {
            delay(40L)
            elapsed += 40L
        }
        stopPlayerOnly()
    }

    private fun startSingle(
        scope: CoroutineScope,
        path: String,
        tag: String,
        speed: Float,
        loop: Boolean,
        startMs: Long,
        endMs: Long?,
        onComplete: () -> Unit
    ) {
        val mp = MediaPlayer()
        player = mp
        _playingTag.value = tag
        runCatching {
            mp.setAudioAttributes(
                AudioAttributes.Builder()
                    .setUsage(AudioAttributes.USAGE_MEDIA)
                    .setContentType(AudioAttributes.CONTENT_TYPE_SPEECH)
                    .build()
            )
            mp.setDataSource(path)
            mp.prepare()
            val clampedSpeed = speed.coerceIn(0.6f, 1.3f)
            mp.playbackParams = PlaybackParams().setSpeed(clampedSpeed).setPitch(1.0f)
            mp.isLooping = loop && endMs == null
            if (startMs > 0L) mp.seekTo(startMs.toInt())
            val totalDuration = mp.duration.coerceAtLeast(1)
            mp.setOnCompletionListener {
                if (!loop || endMs != null) {
                    _playingTag.value = null
                    _progress.value = 0f
                    onComplete()
                }
            }
            mp.start()
            monitorJob = scope.launch {
                while (player === mp && runCatching { mp.isPlaying }.getOrDefault(false)) {
                    val pos = runCatching { mp.currentPosition }.getOrDefault(0)
                    _progress.value = (pos.toFloat() / totalDuration).coerceIn(0f, 1f)
                    if (endMs != null && pos >= endMs) {
                        stopPlayerOnly()
                        _playingTag.value = null
                        _progress.value = 0f
                        onComplete()
                        break
                    }
                    delay(35L)
                }
            }
        }.onFailure {
            stopPlayerOnly()
            _playingTag.value = null
            _progress.value = 0f
            onComplete()
        }
    }

    fun stop() {
        sequenceJob?.cancel()
        sequenceJob = null
        stopPlayerOnly()
        _playingTag.value = null
        _progress.value = 0f
    }

    private fun stopPlayerOnly() {
        monitorJob?.cancel()
        monitorJob = null
        player?.let { mp ->
            runCatching { if (mp.isPlaying) mp.stop() }
            runCatching { mp.release() }
        }
        player = null
    }
}
