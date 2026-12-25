package com.toukirstudio.accentcoach.data.remote.gemini

import android.util.Base64
import com.toukirstudio.accentcoach.domain.model.AcousticTelemetry
import com.toukirstudio.accentcoach.domain.model.AiCritique
import com.toukirstudio.accentcoach.domain.model.WeakArea
import com.toukirstudio.accentcoach.domain.model.WordFeedback
import com.toukirstudio.accentcoach.domain.model.WordRating
import java.util.Locale
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.put
import kotlinx.serialization.json.putJsonArray
import kotlinx.serialization.json.putJsonObject

@Serializable
private data class WordFeedbackDto(
    val word: String = "",
    val rating: String = "GOOD",
    val heardAs: String = "",
    val americanTarget: String = "",
    val mouthTip: String = "",
    val weakArea: String = ""
)

@Serializable
private data class CritiqueDto(
    val wordsMatched: Boolean = false,
    val detectedIssue: String = "",
    val heardTranscript: String = "",
    val accentScore: Int = 0,
    val intonationScore: Int = 0,
    val rhythmScore: Int = 0,
    val soundScore: Int = 0,
    val summary: String = "",
    val fixes: List<String> = emptyList(),
    val wordFeedback: List<WordFeedbackDto> = emptyList(),
    val weakAreas: List<String> = emptyList(),
    val physicalDrills: List<String> = emptyList()
)

/**
 * Direct audio-to-audio General American accent critique via Gemini REST API.
 * Grounded with offline DSP telemetry and strict evidence-only word-level coaching.
 */
class GeminiCritiqueClient {

    private val json = Json { ignoreUnknownKeys = true }

    suspend fun critique(
        refWavBytes: ByteArray,
        userWavBytes: ByteArray,
        transcript: String,
        telemetry: AcousticTelemetry?,
        apiKeyOverride: String?
    ): AiCritique {
        val activeKey = GeminiRestTransport.resolveApiKey(apiKeyOverride)
        val payload = buildPayload(refWavBytes, userWavBytes, transcript, telemetry)
        val rawText = GeminiRestTransport.postWithFallback(activeKey, payload)
        return parseCritique(rawText)
    }

    internal fun buildPrompt(transcript: String, telemetry: AcousticTelemetry?): String {
        val allowedTags = WeakArea.entries.joinToString(", ") { it.key }
        val scriptHint = if (transcript.isNotBlank()) "Target script: \"$transcript\". " else ""
        val telemetryHint = telemetry?.let { t ->
            String.format(
                Locale.US,
                "Measured acoustic telemetry (use to anchor rhythm/pace): pace=%.2fx of reference, " +
                    "timing swing nPVI=%.0f vs ref %.0f, stress contrast=%.2f vs ref %.2f, " +
                    "DSP melody=%d%%, DSP rhythm=%d%%, offTargetFlag=%b. ",
                t.speechRateRatio, t.userNpvi, t.refNpvi,
                t.userStressContrast, t.refStressContrast,
                t.melodyScore, t.rhythmScore, t.isOffTarget
            )
        }.orEmpty()
        return buildString {
            append("You are a strict, realistic General American English accent coach. ")
            append("Audio 1 is the native General American reference. Audio 2 is the learner shadowing Audio 1. ")
            append(scriptHint)
            append(telemetryHint)
            append("STEP 1: Transcribe what Audio 2 actually says into heardTranscript and check if it matches Audio 1's English words. ")
            append("If Audio 2 is another language (e.g. Bengali), silence, gibberish, or unrelated words, set wordsMatched=false, scores 0-10, detectedIssue explaining what you heard, and empty wordFeedback/weakAreas. ")
            append("STEP 2 (Strict Evidence Rule): ONLY report mistakes you genuinely hear in Audio 2. Do NOT invent generic or stereotypical accent mistakes if they did not occur in this recording. ")
            append("Use simple respelling (e.g. 'WAH-ter' vs 'WAH-der', 'PHO-to-graphy' vs 'pho-TOG-raphy') instead of dense IPA. ")
            append("STEP 3: Evaluate EVERY word of the target script in order in wordFeedback with rating GOOD, CLOSE, or WEAK. ")
            append("For CLOSE or WEAK words, fill heardAs, americanTarget, a concrete physical mouthTip (tongue, lips, jaw, airflow), and weakArea from [$allowedTags]. ")
            append("Put the top 1-4 observed weak category keys in weakAreas, 2-4 specific word-quoted fixes in fixes, and 2-3 physical tongue/lip/jaw drills in physicalDrills. ")
            append("Respond strictly as JSON with keys: wordsMatched (bool), detectedIssue (string), heardTranscript (string), ")
            append("accentScore (0-100), intonationScore (0-100), rhythmScore (0-100), soundScore (0-100), summary (1-2 honest sentences), ")
            append("fixes (string[]), wordFeedback (array of {word, rating, heardAs, americanTarget, mouthTip, weakArea}), ")
            append("weakAreas (string[]), physicalDrills (string[]).")
        }
    }

    private fun buildPayload(
        refWav: ByteArray,
        userWav: ByteArray,
        transcript: String,
        telemetry: AcousticTelemetry?
    ): String {
        val refB64 = Base64.encodeToString(refWav, Base64.NO_WRAP)
        val userB64 = Base64.encodeToString(userWav, Base64.NO_WRAP)
        val prompt = buildPrompt(transcript, telemetry)
        return buildJsonObject {
            putJsonArray("contents") {
                add(buildJsonObject {
                    putJsonArray("parts") {
                        add(buildJsonObject { put("text", prompt) })
                        add(buildJsonObject {
                            putJsonObject("inline_data") {
                                put("mime_type", "audio/wav")
                                put("data", refB64)
                            }
                        })
                        add(buildJsonObject {
                            putJsonObject("inline_data") {
                                put("mime_type", "audio/wav")
                                put("data", userB64)
                            }
                        })
                    }
                })
            }
            putJsonObject("generationConfig") {
                put("temperature", 0.2)
                put("responseMimeType", "application/json")
            }
        }.toString()
    }

    internal fun parseCritique(rawText: String): AiCritique {
        val cleaned = rawText.removePrefix("```json").removePrefix("```").removeSuffix("```").trim()
        val dto = json.decodeFromString<CritiqueDto>(cleaned)
        val words = dto.wordFeedback
            .filter { it.word.isNotBlank() }
            .map { wf ->
                WordFeedback(
                    word = wf.word.trim(),
                    rating = WordRating.fromRaw(wf.rating),
                    heardAs = wf.heardAs.trim(),
                    americanTarget = wf.americanTarget.trim(),
                    mouthTip = wf.mouthTip.trim(),
                    weakArea = wf.weakArea.takeIf { it.isNotBlank() }?.let(WeakArea::fromRaw)
                )
            }
        val areas = (dto.weakAreas.mapNotNull(WeakArea::fromRaw) +
            words.filter { it.rating != WordRating.GOOD }.mapNotNull { it.weakArea })
            .distinct()
            .take(5)
        return AiCritique(
            wordsMatched = dto.wordsMatched,
            detectedIssue = dto.detectedIssue.trim(),
            heardTranscript = dto.heardTranscript.trim(),
            accentScore = dto.accentScore.coerceIn(0, 100),
            intonationScore = dto.intonationScore.coerceIn(0, 100),
            rhythmScore = dto.rhythmScore.coerceIn(0, 100),
            soundScore = dto.soundScore.coerceIn(0, 100),
            summary = dto.summary.trim(),
            fixes = dto.fixes.map { it.trim() }.filter { it.isNotEmpty() }.take(5),
            wordFeedback = words,
            weakAreas = areas,
            physicalDrills = dto.physicalDrills.map { it.trim() }.filter { it.isNotEmpty() }.take(4)
        )
    }
}
