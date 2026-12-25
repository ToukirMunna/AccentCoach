package com.toukirstudio.accentcoach.data.repository

import com.toukirstudio.accentcoach.domain.model.AiCritique
import com.toukirstudio.accentcoach.domain.model.WeakArea
import com.toukirstudio.accentcoach.domain.model.WordFeedback
import com.toukirstudio.accentcoach.domain.model.WordRating
import kotlinx.serialization.Serializable
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json

@Serializable
private data class PersistedWordDto(
    val word: String = "",
    val rating: String = "GOOD",
    val heardAs: String = "",
    val americanTarget: String = "",
    val mouthTip: String = "",
    val weakArea: String = ""
)

@Serializable
private data class PersistedCritiqueDto(
    val wordsMatched: Boolean = false,
    val detectedIssue: String = "",
    val heardTranscript: String = "",
    val accentScore: Int = 0,
    val intonationScore: Int = 0,
    val rhythmScore: Int = 0,
    val soundScore: Int = 0,
    val summary: String = "",
    val fixes: List<String> = emptyList(),
    val wordFeedback: List<PersistedWordDto> = emptyList(),
    val weakAreas: List<String> = emptyList(),
    val physicalDrills: List<String> = emptyList()
)

/**
 * Pure-Kotlin JSON serializer for persisting structured [AiCritique] payloads in Room.
 */
object AiCritiqueSerializer {

    private val json = Json { ignoreUnknownKeys = true }

    fun encode(critique: AiCritique): String {
        val dto = PersistedCritiqueDto(
            wordsMatched = critique.wordsMatched,
            detectedIssue = critique.detectedIssue,
            heardTranscript = critique.heardTranscript,
            accentScore = critique.accentScore,
            intonationScore = critique.intonationScore,
            rhythmScore = critique.rhythmScore,
            soundScore = critique.soundScore,
            summary = critique.summary,
            fixes = critique.fixes,
            wordFeedback = critique.wordFeedback.map { wf ->
                PersistedWordDto(
                    word = wf.word,
                    rating = wf.rating.name,
                    heardAs = wf.heardAs,
                    americanTarget = wf.americanTarget,
                    mouthTip = wf.mouthTip,
                    weakArea = wf.weakArea?.key.orEmpty()
                )
            },
            weakAreas = critique.weakAreas.map { it.key },
            physicalDrills = critique.physicalDrills
        )
        return json.encodeToString(dto)
    }

    fun decode(raw: String?): AiCritique? {
        if (raw.isNullOrBlank()) return null
        return runCatching {
            val dto = json.decodeFromString<PersistedCritiqueDto>(raw)
            AiCritique(
                wordsMatched = dto.wordsMatched,
                detectedIssue = dto.detectedIssue,
                heardTranscript = dto.heardTranscript,
                accentScore = dto.accentScore.coerceIn(0, 100),
                intonationScore = dto.intonationScore.coerceIn(0, 100),
                rhythmScore = dto.rhythmScore.coerceIn(0, 100),
                soundScore = dto.soundScore.coerceIn(0, 100),
                summary = dto.summary,
                fixes = dto.fixes,
                wordFeedback = dto.wordFeedback
                    .filter { it.word.isNotBlank() }
                    .map { wf ->
                        WordFeedback(
                            word = wf.word,
                            rating = WordRating.fromRaw(wf.rating),
                            heardAs = wf.heardAs,
                            americanTarget = wf.americanTarget,
                            mouthTip = wf.mouthTip,
                            weakArea = wf.weakArea.takeIf { it.isNotBlank() }?.let(WeakArea::fromRaw)
                        )
                    },
                weakAreas = dto.weakAreas.mapNotNull(WeakArea::fromRaw).distinct(),
                physicalDrills = dto.physicalDrills
            )
        }.getOrNull()
    }
}
