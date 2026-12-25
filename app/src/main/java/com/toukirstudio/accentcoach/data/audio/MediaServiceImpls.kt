package com.toukirstudio.accentcoach.data.audio

import android.net.Uri
import com.toukirstudio.accentcoach.di.DispatcherProvider
import com.toukirstudio.accentcoach.domain.engine.AudioPrep
import com.toukirstudio.accentcoach.domain.engine.PhraseSlicer
import com.toukirstudio.accentcoach.domain.model.AudioBuffer
import com.toukirstudio.accentcoach.domain.repository.ClipImporter
import com.toukirstudio.accentcoach.domain.repository.ClipRepository
import com.toukirstudio.accentcoach.domain.repository.ImportOutcome
import com.toukirstudio.accentcoach.domain.repository.PracticeAudioGateway
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.withContext

class ClipImporterImpl(
    private val decoder: AudioDecoder,
    private val fileStore: ClipFileStore,
    private val clipRepository: ClipRepository,
    private val dispatchers: DispatcherProvider
) : ClipImporter {

    override suspend fun importFromUri(uriString: String, fallbackTitle: String): ImportOutcome =
        withContext(dispatchers.default) {
            val uri = Uri.parse(uriString)
            val sourceName = fileStore.resolveDisplayName(uri, fallbackTitle)
            val raw = decoder.decode(uri)
            val normalized = AudioBuffer(AudioPrep.normalizePeak(raw.samples), raw.sampleRate)
            val spans = PhraseSlicer.slice(normalized)
                .ifEmpty { error("No usable speech detected in selected audio") }

            val createdIds = ArrayList<Long>(spans.size)
            spans.forEachIndexed { idx, span ->
                val sliceSamples = normalized.samples.copyOfRange(span.startSample, span.endSample)
                val trimmed = AudioPrep.trimSilence(AudioBuffer(sliceSamples, normalized.sampleRate))
                val path = fileStore.saveClip(trimmed)
                val peaks = AudioPrep.downsamplePeaks(trimmed.samples, buckets = 48)
                val title = if (spans.size == 1) sourceName else "$sourceName #${idx + 1}"
                val id = clipRepository.addClip(
                    title = title,
                    sourceName = sourceName,
                    filePath = path,
                    durationMs = trimmed.durationMs,
                    waveformPeaks = peaks
                )
                createdIds.add(id)
            }
            ImportOutcome(sourceName, createdIds, spans.size)
        }

    override suspend fun saveRecordedReference(
        buffer: AudioBuffer,
        title: String,
        sourceLabel: String
    ): Long = withContext(dispatchers.default) {
        val cleaned = AudioPrep.trimSilence(
            AudioBuffer(AudioPrep.normalizePeak(buffer.samples), buffer.sampleRate)
        )
        require(cleaned.durationMs >= 400L) { "Recording is too short" }
        val path = fileStore.saveClip(cleaned)
        val peaks = AudioPrep.downsamplePeaks(cleaned.samples, buckets = 48)
        clipRepository.addClip(
            title = title,
            sourceName = sourceLabel,
            filePath = path,
            durationMs = cleaned.durationMs,
            waveformPeaks = peaks
        )
    }
}

class PracticeAudioGatewayImpl(
    private val player: AudioPlayer,
    private val recorder: AudioRecorder,
    private val fileStore: ClipFileStore
) : PracticeAudioGateway {

    override val playingTag: StateFlow<String?> = player.playingTag
    override val playbackProgress: StateFlow<Float> = player.progress
    override val isRecording: StateFlow<Boolean> = recorder.isRecording
    override val micAmplitude: StateFlow<Float> = recorder.amplitude

    override fun play(
        scope: CoroutineScope,
        path: String,
        tag: String,
        speed: Float,
        loop: Boolean,
        startMs: Long,
        endMs: Long?,
        onComplete: () -> Unit
    ) = player.play(scope, path, tag, speed, loop, startMs, endMs, onComplete)

    override fun playAB(
        scope: CoroutineScope,
        refPath: String,
        refStartMs: Long,
        refEndMs: Long,
        userPath: String,
        userStartMs: Long,
        userEndMs: Long,
        speed: Float
    ) = player.playAB(scope, refPath, refStartMs, refEndMs, userPath, userStartMs, userEndMs, speed)

    override fun stopPlayback() = player.stop()

    override fun startRecording(scope: CoroutineScope): Boolean = recorder.start(scope)

    override suspend fun stopRecording(): AudioBuffer = recorder.stop()

    override fun release() {
        player.stop()
        recorder.release()
    }

    override suspend fun readAudio(path: String): AudioBuffer = fileStore.readWav(path)

    override suspend fun saveUserTake(buffer: AudioBuffer): String = fileStore.saveUserTake(buffer)

    override suspend fun saveTransplanted(buffer: AudioBuffer): String =
        fileStore.saveTransplanted(buffer)
}
