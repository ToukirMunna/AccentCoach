package com.toukirstudio.accentcoach.domain.model

/**
 * Pure PCM audio container in normalized mono float samples (-1.0f..1.0f).
 */
data class AudioBuffer(
    val samples: FloatArray,
    val sampleRate: Int = DEFAULT_SAMPLE_RATE
) {
    val durationMs: Long
        get() = if (sampleRate <= 0) 0L else (samples.size.toLong() * 1000L) / sampleRate

    override fun equals(other: Any?): Boolean {
        if (this === other) return true
        if (other !is AudioBuffer) return false
        return sampleRate == other.sampleRate && samples.contentEquals(other.samples)
    }

    override fun hashCode(): Int = 31 * samples.contentHashCode() + sampleRate

    companion object {
        const val DEFAULT_SAMPLE_RATE = 16_000
    }
}

/**
 * Represents a sliced phrase span inside a longer recording.
 */
data class PhraseSpan(
    val startSample: Int,
    val endSample: Int,
    val sampleRate: Int
) {
    val startMs: Long get() = (startSample.toLong() * 1000L) / sampleRate
    val endMs: Long get() = (endSample.toLong() * 1000L) / sampleRate
    val durationMs: Long get() = (endMs - startMs).coerceAtLeast(0L)
}

/**
 * Saved reference clip metadata.
 */
data class Clip(
    val id: Long,
    val title: String,
    val sourceName: String,
    val filePath: String,
    val durationMs: Long,
    val waveformPeaks: List<Float>,
    val transcript: String = "",
    val attemptCount: Int = 0,
    val bestMelodyScore: Int? = null,
    val bestRhythmScore: Int? = null,
    val bestSoundScore: Int? = null,
    val createdAt: Long = System.currentTimeMillis()
)

/**
 * Saved shadowing attempt metadata.
 */
data class Attempt(
    val id: Long,
    val clipId: Long,
    val userFilePath: String,
    val transplantedFilePath: String? = null,
    val melodyScore: Int,
    val rhythmScore: Int,
    val soundScore: Int,
    val comparisonJson: String,
    val createdAt: Long = System.currentTimeMillis()
) {
    val overallScore: Int
        get() = ((melodyScore * 0.4f) + (rhythmScore * 0.35f) + (soundScore * 0.25f)).toInt()
}

/**
 * Shadowing ladder step guiding how the user practices each phrase.
 */
enum class ShadowMode {
    REPEAT,
    CHORUS,
    SHADOW
}

/**
 * Acoustic issue categories surfaced for mismatched regions.
 */
enum class IssueType {
    FLAT_PITCH,
    WRONG_CONTOUR,
    EVEN_TIMING,
    SOUND_DRIFT
}

/**
 * A specific time region where the user's speech diverged from the reference.
 */
data class MismatchSegment(
    val index: Int,
    val refStartMs: Long,
    val refEndMs: Long,
    val userStartMs: Long,
    val userEndMs: Long,
    val refStartFrac: Float,
    val refEndFrac: Float,
    val issueType: IssueType,
    val severity: Float
)

/**
 * Syllable-timing vs. stress-timing comparison summary.
 */
data class RhythmSummary(
    val refNpvi: Float,
    val userNpvi: Float,
    val refStressContrast: Float,
    val userStressContrast: Float,
    val speechRateRatio: Float
)

/**
 * Full speaker-independent acoustic comparison output (zero transcription).
 */
data class ComparisonResult(
    val melodyScore: Int,
    val rhythmScore: Int,
    val soundScore: Int,
    val frameHopMs: Float,
    val refDurationMs: Long,
    val userDurationMs: Long,
    val refPitchCurve: List<Float?>,
    val userPitchCurveAligned: List<Float?>,
    val refEnergyCurve: List<Float>,
    val userEnergyCurveAligned: List<Float>,
    val frameSoundError: List<Float>,
    val mismatches: List<MismatchSegment>,
    val rhythm: RhythmSummary,
    val isOffTarget: Boolean = false
) {
    val overallScore: Int
        get() = ((melodyScore * 0.4f) + (rhythmScore * 0.35f) + (soundScore * 0.25f)).toInt()
}

/**
 * Multimodal Gemini audio-to-audio coaching critique (optional deep check).
 */
data class AiCritique(
    val wordsMatched: Boolean,
    val detectedIssue: String,
    val accentScore: Int,
    val intonationScore: Int,
    val rhythmScore: Int,
    val soundScore: Int,
    val summary: String,
    val fixes: List<String>
)
