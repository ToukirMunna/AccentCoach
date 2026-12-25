package com.toukirstudio.accentcoach.data

import com.toukirstudio.accentcoach.data.remote.gemini.GeminiCritiqueClient
import com.toukirstudio.accentcoach.data.repository.AiCritiqueSerializer
import com.toukirstudio.accentcoach.domain.model.AcousticTelemetry
import com.toukirstudio.accentcoach.domain.model.AiCritique
import com.toukirstudio.accentcoach.domain.model.WeakArea
import com.toukirstudio.accentcoach.domain.model.WordFeedback
import com.toukirstudio.accentcoach.domain.model.WordRating
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class AiCritiqueSerializerAndParserTest {

    @Test
    fun serializer_roundTripsFullStructuredCritique() {
        val original = AiCritique(
            wordsMatched = true,
            detectedIssue = "",
            heardTranscript = "I want a glass of water",
            accentScore = 76,
            intonationScore = 72,
            rhythmScore = 70,
            soundScore = 81,
            summary = "Clear delivery with a hard T in water.",
            fixes = listOf("Soften the /t/ in 'water' to a quick flap."),
            wordFeedback = listOf(
                WordFeedback("I", WordRating.GOOD),
                WordFeedback("water", WordRating.WEAK, "WAH-ter", "WAH-der", "Tap tongue ridge once", WeakArea.FLAP_T)
            ),
            weakAreas = listOf(WeakArea.FLAP_T, WeakArea.SCHWA_REDUCTION),
            physicalDrills = listOf("Say 'ladder' and 'water' back to back.")
        )

        val decoded = AiCritiqueSerializer.decode(AiCritiqueSerializer.encode(original))
        assertNotNull(decoded)
        assertEquals(original, decoded)
        assertNull(AiCritiqueSerializer.decode(null))
        assertNull(AiCritiqueSerializer.decode("not valid json"))
    }

    @Test
    fun geminiParser_parsesFencedJsonAndDerivesWeakAreas() {
        val raw = """
            ```json
            {
              "wordsMatched": true,
              "detectedIssue": "",
              "heardTranscript": "grab a cup of coffee",
              "accentScore": 105,
              "intonationScore": 78,
              "rhythmScore": 66,
              "soundScore": 74,
              "summary": "Good pace, reduce 'of' more.",
              "fixes": ["Reduce 'of' to a quick uhv."],
              "wordFeedback": [
                {"word": "grab", "rating": "GOOD", "heardAs": "", "americanTarget": "", "mouthTip": "", "weakArea": ""},
                {"word": "of", "rating": "WEAK", "heardAs": "off", "americanTarget": "uhv", "mouthTip": "Relax jaw and keep it ultra short", "weakArea": "schwa"}
              ],
              "weakAreas": ["rhythm-timing"],
              "physicalDrills": ["Link 'cup-uhv-coffee' in one breath."]
            }
            ```
        """.trimIndent()

        val client = GeminiCritiqueClient()
        val parsed = client.parseCritique(raw)
        assertTrue(parsed.wordsMatched)
        assertEquals(100, parsed.accentScore)
        assertEquals(2, parsed.wordFeedback.size)
        assertEquals(WordRating.WEAK, parsed.wordFeedback[1].rating)
        assertEquals(WeakArea.SCHWA_REDUCTION, parsed.wordFeedback[1].weakArea)
        assertTrue(WeakArea.RHYTHM_TIMING in parsed.weakAreas)
        assertTrue(WeakArea.SCHWA_REDUCTION in parsed.weakAreas)
        assertEquals(1, parsed.physicalDrills.size)
    }

    @Test
    fun buildPrompt_includesAcousticTelemetryAndEvidenceRule() {
        val telemetry = AcousticTelemetry(
            melodyScore = 74,
            rhythmScore = 62,
            soundScore = 68,
            speechRateRatio = 1.12f,
            userNpvi = 38f,
            refNpvi = 58f,
            userStressContrast = 0.34f,
            refStressContrast = 0.61f,
            isOffTarget = false
        )
        val prompt = GeminiCritiqueClient().buildPrompt("I need a glass of water.", telemetry)
        assertTrue(prompt.contains("pace=1.12x"))
        assertTrue(prompt.contains("nPVI=38 vs ref 58"))
        assertTrue(prompt.contains("Strict Evidence Rule"))
        assertTrue(prompt.contains("FLAP_T"))
    }
}
