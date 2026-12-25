package com.toukirstudio.accentcoach.data.audio

import com.toukirstudio.accentcoach.data.preferences.ThemePreferences
import com.toukirstudio.accentcoach.data.remote.gemini.GeminiLiveAudioClient
import com.toukirstudio.accentcoach.di.DispatcherProvider
import com.toukirstudio.accentcoach.domain.engine.AudioPrep
import com.toukirstudio.accentcoach.domain.engine.WavCodec
import com.toukirstudio.accentcoach.domain.model.AudioBuffer
import com.toukirstudio.accentcoach.domain.model.TtsSpeakingStyle
import com.toukirstudio.accentcoach.domain.repository.ClipRepository
import com.toukirstudio.accentcoach.domain.repository.TtsClipGenerator
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.withContext

/**
 * Synthesizes realistic General American English speech via Gemini Live WebSocket,
 * converts 24 kHz PCM16 LE -> 16 kHz mono WAV, stores it locally, and saves a [Clip].
 */
class GeminiClipGenerator(
    private val geminiClient: GeminiLiveAudioClient,
    private val themePreferences: ThemePreferences,
    private val fileStore: ClipFileStore,
    private val clipRepository: ClipRepository,
    private val dispatchers: DispatcherProvider
) : TtsClipGenerator {

    override suspend fun generateClip(
        text: String,
        voiceName: String,
        modelId: String,
        style: TtsSpeakingStyle,
        sourceLabel: String
    ): Long = withContext(dispatchers.io) {
        val cleanText = text.trim()
        require(cleanText.isNotEmpty()) { "Text cannot be empty" }

        val keyOverride = themePreferences.geminiApiKeyOverride.first()
        val pcm24kBytes = geminiClient.synthesizePcm24k(
            text = cleanText,
            modelName = modelId,
            voiceName = voiceName,
            style = style,
            apiKeyOverride = keyOverride
        )
        require(pcm24kBytes.size >= 4) { "Gemini returned empty audio" }

        val samples16k = withContext(dispatchers.default) {
            val float24k = pcm16LeBytesToFloats(pcm24kBytes)
            WavCodec.resampleLinear(
                samples = float24k,
                fromRate = GeminiLiveAudioClient.OUTPUT_SAMPLE_RATE,
                toRate = AudioBuffer.DEFAULT_SAMPLE_RATE
            )
        }
        val cleaned = AudioPrep.trimSilence(
            AudioBuffer(AudioPrep.normalizePeak(samples16k), AudioBuffer.DEFAULT_SAMPLE_RATE)
        )
        val path = fileStore.saveClip(cleaned)
        val peaks = AudioPrep.downsamplePeaks(cleaned.samples, buckets = 48)
        val shortTitle = buildClipTitle(cleanText)

        clipRepository.addClip(
            title = shortTitle,
            sourceName = "$sourceLabel ($voiceName)",
            filePath = path,
            durationMs = cleaned.durationMs,
            waveformPeaks = peaks,
            transcript = cleanText
        )
    }

    private fun pcm16LeBytesToFloats(bytes: ByteArray): FloatArray {
        val sampleCount = bytes.size / 2
        val out = FloatArray(sampleCount)
        for (i in 0 until sampleCount) {
            val lo = bytes[i * 2].toInt() and 0xFF
            val hi = bytes[i * 2 + 1].toInt()
            val sample = (hi shl 8) or lo
            out[i] = (sample / 32768f).coerceIn(-1f, 1f)
        }
        return out
    }

    private fun buildClipTitle(text: String): String {
        val singleLine = text.replace(Regex("\\s+"), " ").trim()
        return if (singleLine.length <= 42) singleLine else singleLine.take(39).trimEnd() + "…"
    }
}
