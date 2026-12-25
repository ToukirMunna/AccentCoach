package com.toukirstudio.accentcoach.domain.model

/**
 * Per-word accent closeness rating returned by Gemini audio critique.
 */
enum class WordRating {
    GOOD,
    CLOSE,
    WEAK;

    companion object {
        fun fromRaw(raw: String): WordRating = when (raw.trim().uppercase()) {
            "GOOD", "STRONG", "NATIVE", "PASS" -> GOOD
            "CLOSE", "FAIR", "ALMOST", "MINOR" -> CLOSE
            else -> WEAK
        }
    }
}

/**
 * Standardized General American accent feature categories tracked across attempts.
 */
enum class WeakArea(val key: String) {
    SCHWA_REDUCTION("SCHWA_REDUCTION"),
    FLAP_T("FLAP_T"),
    RHOTIC_R("RHOTIC_R"),
    VOWEL_CONTRAST("VOWEL_CONTRAST"),
    TH_SOUND("TH_SOUND"),
    V_VS_W("V_VS_W"),
    WORD_STRESS("WORD_STRESS"),
    INTONATION("INTONATION"),
    RHYTHM_TIMING("RHYTHM_TIMING"),
    LINKING("LINKING"),
    CONSONANT_CLUSTER("CONSONANT_CLUSTER"),
    ASPIRATION("ASPIRATION");

    companion object {
        fun fromRaw(raw: String): WeakArea? {
            val normalized = raw.trim().uppercase()
                .replace('-', '_')
                .replace(' ', '_')
            return entries.firstOrNull { it.key == normalized || it.name == normalized }
                ?: when {
                    "SCHWA" in normalized || "REDUCTION" in normalized -> SCHWA_REDUCTION
                    "FLAP" in normalized -> FLAP_T
                    "RHOTIC" in normalized || normalized == "R" -> RHOTIC_R
                    "VOWEL" in normalized -> VOWEL_CONTRAST
                    "TH" in normalized -> TH_SOUND
                    "V_W" in normalized || "V_VS_W" in normalized -> V_VS_W
                    "STRESS" in normalized -> WORD_STRESS
                    "INTONATION" in normalized || "PITCH" in normalized -> INTONATION
                    "RHYTHM" in normalized || "TIMING" in normalized -> RHYTHM_TIMING
                    "LINK" in normalized || "CONNECTED" in normalized -> LINKING
                    "CLUSTER" in normalized -> CONSONANT_CLUSTER
                    "ASPIRAT" in normalized -> ASPIRATION
                    else -> null
                }
        }
    }
}

/**
 * Word-level diagnostic feedback for interactive color-coded script review.
 */
data class WordFeedback(
    val word: String,
    val rating: WordRating,
    val heardAs: String = "",
    val americanTarget: String = "",
    val mouthTip: String = "",
    val weakArea: WeakArea? = null
)

/**
 * Measured offline DSP telemetry passed into Gemini so prosody feedback stays grounded.
 */
data class AcousticTelemetry(
    val melodyScore: Int,
    val rhythmScore: Int,
    val soundScore: Int,
    val speechRateRatio: Float,
    val userNpvi: Float,
    val refNpvi: Float,
    val userStressContrast: Float,
    val refStressContrast: Float,
    val isOffTarget: Boolean
)

/**
 * Multimodal Gemini audio-to-audio coaching critique with word-level and articulatory feedback.
 */
data class AiCritique(
    val wordsMatched: Boolean,
    val detectedIssue: String,
    val heardTranscript: String = "",
    val accentScore: Int,
    val intonationScore: Int,
    val rhythmScore: Int,
    val soundScore: Int,
    val summary: String,
    val fixes: List<String>,
    val wordFeedback: List<WordFeedback> = emptyList(),
    val weakAreas: List<WeakArea> = emptyList(),
    val physicalDrills: List<String> = emptyList()
)

/**
 * Cross-attempt aggregated weak-point summary surfaced in the Library dashboard.
 */
data class WeakPointStat(
    val area: WeakArea,
    val hitCount: Int,
    val recentExamples: List<String>
)
