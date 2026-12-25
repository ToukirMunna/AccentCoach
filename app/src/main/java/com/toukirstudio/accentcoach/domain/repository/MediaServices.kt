package com.toukirstudio.accentcoach.domain.repository

import com.toukirstudio.accentcoach.domain.model.AcousticTelemetry
import com.toukirstudio.accentcoach.domain.model.AiCritique
import com.toukirstudio.accentcoach.domain.model.AudioBuffer
import com.toukirstudio.accentcoach.domain.model.TtsSpeakingStyle
import com.toukirstudio.accentcoach.domain.model.WeakArea
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.flow.StateFlow

/**
 * Result of importing an audio file (possibly auto-sliced into 3-15s phrases).
 */
data class ImportOutcome(
    val sourceName: String,
    val createdClipIds: List<Long>,
    val slicedCount: Int
)

/**
 * Android-free boundary for importing, decoding, and auto-slicing reference audio.
 */
interface ClipImporter {
    suspend fun importFromUri(uriString: String, fallbackTitle: String): ImportOutcome
    suspend fun saveRecordedReference(buffer: AudioBuffer, title: String, sourceLabel: String): Long
}

/**
 * Android-free boundary for audio capture, storage, and playback.
 */
interface PracticeAudioGateway {
    val playingTag: StateFlow<String?>
    val playbackProgress: StateFlow<Float>
    val isRecording: StateFlow<Boolean>
    val micAmplitude: StateFlow<Float>

    fun play(
        scope: CoroutineScope,
        path: String,
        tag: String,
        speed: Float,
        loop: Boolean,
        startMs: Long = 0L,
        endMs: Long? = null,
        onComplete: () -> Unit = {}
    )

    fun playAB(
        scope: CoroutineScope,
        refPath: String,
        refStartMs: Long,
        refEndMs: Long,
        userPath: String,
        userStartMs: Long,
        userEndMs: Long,
        speed: Float
    )

    fun stopPlayback()
    fun startRecording(scope: CoroutineScope): Boolean
    suspend fun stopRecording(): AudioBuffer
    fun release()

    suspend fun readAudio(path: String): AudioBuffer
    suspend fun saveUserTake(buffer: AudioBuffer): String
    suspend fun saveTransplanted(buffer: AudioBuffer): String
}

/**
 * Android-free boundary for generating reference shadow clips via Gemini Live TTS.
 */
interface TtsClipGenerator {
    suspend fun generateClip(
        text: String,
        voiceName: String,
        modelId: String,
        style: TtsSpeakingStyle,
        sourceLabel: String
    ): Long
}

/**
 * Android-free boundary for optional Gemini multimodal audio-to-audio critique.
 */
interface AccentCritiqueGateway {
    suspend fun critique(
        refPath: String,
        userPath: String,
        transcript: String,
        telemetry: AcousticTelemetry? = null
    ): AiCritique
}

/**
 * Android-free boundary for generating targeted American English practice sentences for a weak area.
 */
interface WeakPointDrillGateway {
    suspend fun generateDrillText(area: WeakArea, recentExamples: List<String>): String
}
