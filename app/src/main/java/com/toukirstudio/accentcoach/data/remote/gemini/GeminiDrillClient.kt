package com.toukirstudio.accentcoach.data.remote.gemini

import com.toukirstudio.accentcoach.domain.model.WeakArea
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.put
import kotlinx.serialization.json.putJsonArray
import kotlinx.serialization.json.putJsonObject

/**
 * Generates short, natural General American English drill sentences targeting a specific [WeakArea].
 */
class GeminiDrillClient {

    suspend fun generateDrillSentence(
        area: WeakArea,
        recentExamples: List<String>,
        apiKeyOverride: String?
    ): String {
        val activeKey = GeminiRestTransport.resolveApiKey(apiKeyOverride)
        val exampleHint = if (recentExamples.isNotEmpty()) {
            "Include or contrast words similar to: ${recentExamples.joinToString(", ")}. "
        } else {
            ""
        }
        val prompt = buildString {
            append("Write ONE natural, everyday General American English sentence (11 to 17 words) ")
            append("specifically designed to practice: ${areaDescription(area)}. ")
            append(exampleHint)
            append("Make it sound like real spoken American conversation, not a tongue twister. ")
            append("Output ONLY the plain English sentence with no quotes, labels, or explanations.")
        }
        val payload = buildJsonObject {
            putJsonArray("contents") {
                add(buildJsonObject {
                    putJsonArray("parts") {
                        add(buildJsonObject { put("text", prompt) })
                    }
                })
            }
            putJsonObject("generationConfig") {
                put("temperature", 0.7)
            }
        }.toString()

        val raw = GeminiRestTransport.postWithFallback(activeKey, payload)
        return raw.trim().trim('"', '\'', ' ').replace(Regex("\\s+"), " ")
    }

    private fun areaDescription(area: WeakArea): String = when (area) {
        WeakArea.SCHWA_REDUCTION -> "unstressed vowel reduction to schwa (reduced function words like to, for, of, and, the, a)"
        WeakArea.FLAP_T -> "American flap /t/ between vowels (like water, better, city, little, matter, meeting)"
        WeakArea.RHOTIC_R -> "clear American rhotic /r/ after vowels (like car, hard, morning, work, better, more)"
        WeakArea.VOWEL_CONTRAST -> "tense vs lax American vowel contrasts (like ship/sheep, cat/cut, hot/bought)"
        WeakArea.TH_SOUND -> "voiced and voiceless dental fricatives /th/ (like think, through, this, brother, weather)"
        WeakArea.V_VS_W -> "clear /v/ vs /w/ contrast (like very, well, movie, weekend, voice, warm)"
        WeakArea.WORD_STRESS -> "multi-syllable American word stress and unstressed syllable compression (like photography, comfortable, schedule)"
        WeakArea.INTONATION -> "natural General American pitch rises, pitch peaks on focus words, and falling endings"
        WeakArea.RHYTHM_TIMING -> "stress-timed American rhythm contrasting long stressed beats with fast reduced function words"
        WeakArea.LINKING -> "connected speech linking across word boundaries (like grab a, pick it up, going to)"
        WeakArea.CONSONANT_CLUSTER -> "clean English consonant clusters without inserting extra vowels (like street, next, film, world)"
        WeakArea.ASPIRATION -> "crisp aspirated initial /p, t, k/ stops (like paper, coffee, table, time)"
    }
}
