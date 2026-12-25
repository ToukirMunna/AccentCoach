package com.toukirstudio.accentcoach.domain

import com.toukirstudio.accentcoach.domain.engine.WeakPointAggregator
import com.toukirstudio.accentcoach.domain.model.AiCritique
import com.toukirstudio.accentcoach.domain.model.WeakArea
import com.toukirstudio.accentcoach.domain.model.WordFeedback
import com.toukirstudio.accentcoach.domain.model.WordRating
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class WeakPointAggregatorTest {

    private fun sampleCritique(
        matched: Boolean = true,
        areas: List<WeakArea> = emptyList(),
        words: List<WordFeedback> = emptyList()
    ) = AiCritique(
        wordsMatched = matched,
        detectedIssue = "",
        accentScore = 72,
        intonationScore = 70,
        rhythmScore = 68,
        soundScore = 74,
        summary = "Solid try.",
        fixes = emptyList(),
        wordFeedback = words,
        weakAreas = areas
    )

    @Test
    fun aggregate_ranksRecurringAreasAndIgnoresUnmatchedTakes() {
        val c1 = sampleCritique(
            matched = true,
            areas = listOf(WeakArea.FLAP_T),
            words = listOf(
                WordFeedback("water,", WordRating.WEAK, "WAH-ter", "WAH-der", "Tap tongue", WeakArea.FLAP_T),
                WordFeedback("car", WordRating.CLOSE, "cah", "cahr", "Curl r", WeakArea.RHOTIC_R)
            )
        )
        val c2 = sampleCritique(
            matched = true,
            areas = listOf(WeakArea.FLAP_T, WeakArea.SCHWA_REDUCTION),
            words = listOf(
                WordFeedback("better!", WordRating.WEAK, "BEH-ter", "BEH-der", "Tap tongue", WeakArea.FLAP_T),
                WordFeedback("to", WordRating.GOOD, "", "", "", WeakArea.SCHWA_REDUCTION)
            )
        )
        val cOffTarget = sampleCritique(
            matched = false,
            areas = listOf(WeakArea.TH_SOUND, WeakArea.RHOTIC_R)
        )

        val stats = WeakPointAggregator.aggregate(listOf(c1, c2, cOffTarget), maxItems = 4)
        assertEquals(3, stats.size)
        assertEquals(WeakArea.FLAP_T, stats[0].area)
        assertEquals(2, stats[0].hitCount)
        assertEquals(listOf("water", "better"), stats[0].recentExamples)
        assertTrue(stats.none { it.area == WeakArea.TH_SOUND })
    }

    @Test
    fun aggregate_emptyListReturnsEmpty() {
        assertTrue(WeakPointAggregator.aggregate(emptyList()).isEmpty())
    }
}
