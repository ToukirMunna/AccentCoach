package com.toukirstudio.accentcoach.data.remote.gemini

import android.util.Base64
import com.toukirstudio.accentcoach.BuildConfig
import com.toukirstudio.accentcoach.domain.model.AiCritique
import java.io.BufferedReader
import java.io.InputStreamReader
import java.net.HttpURLConnection
import java.net.URL
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import kotlinx.serialization.json.put
import kotlinx.serialization.json.putJsonArray
import kotlinx.serialization.json.putJsonObject

@Serializable
private data class CritiqueDto(
    val wordsMatched: Boolean = false,
    val detectedIssue: String = "",
    val accentScore: Int = 0,
    val intonationScore: Int = 0,
    val rhythmScore: Int = 0,
    val soundScore: Int = 0,
    val summary: String = "",
    val fixes: List<String> = emptyList()
)

/**
 * Direct audio-to-audio General American accent critique via Gemini REST API.
 * Compares Reference WAV vs. User WAV using inline base64 data (zero extra deps).
 */
class GeminiCritiqueClient {

    private val json = Json { ignoreUnknownKeys = true }

    suspend fun critique(
        refWavBytes: ByteArray,
        userWavBytes: ByteArray,
        transcript: String,
        apiKeyOverride: String?
    ): AiCritique {
        val activeKey = apiKeyOverride?.trim()?.takeIf { it.isNotEmpty() }
            ?: BuildConfig.GEMINI_API_KEY.trim().takeIf { it.isNotEmpty() }
            ?: throw IllegalStateException("Missing Gemini API key. Add GEMINI_API_KEY in local.properties or Settings.")

        val payload = buildPayload(refWavBytes, userWavBytes, transcript)
        val rawText = try {
            postGenerateContent(PRIMARY_MODEL, activeKey, payload)
        } catch (ex: HttpStatusException) {
            if (ex.code == 404) {
                postGenerateContent(FALLBACK_MODEL, activeKey, payload)
            } else {
                throw ex
            }
        }
        return parseCritique(rawText)
    }

    private fun postGenerateContent(model: String, apiKey: String, payload: String): String {
        val endpoint = "$BASE_URL/$model:generateContent?key=$apiKey"
        val conn = (URL(endpoint).openConnection() as HttpURLConnection).apply {
            requestMethod = "POST"
            connectTimeout = 20_000
            readTimeout = 45_000
            doOutput = true
            setRequestProperty("Content-Type", "application/json; charset=UTF-8")
        }
        return try {
            conn.outputStream.use { it.write(payload.toByteArray(Charsets.UTF_8)) }
            val code = conn.responseCode
            val stream = if (code in 200..299) conn.inputStream else conn.errorStream
            val body = stream?.use {
                BufferedReader(InputStreamReader(it, Charsets.UTF_8)).readText()
            }.orEmpty()
            if (code !in 200..299) {
                val msg = runCatching {
                    json.parseToJsonElement(body).jsonObject["error"]?.jsonObject?.get("message")?.jsonPrimitive?.content
                }.getOrNull() ?: "HTTP $code"
                throw HttpStatusException(code, msg)
            }
            extractText(body) ?: error("Gemini returned an empty critique")
        } finally {
            conn.disconnect()
        }
    }

    private fun buildPayload(refWav: ByteArray, userWav: ByteArray, transcript: String): String {
        val refB64 = Base64.encodeToString(refWav, Base64.NO_WRAP)
        val userB64 = Base64.encodeToString(userWav, Base64.NO_WRAP)
        val scriptHint = if (transcript.isNotBlank()) "Target script: \"$transcript\". " else ""
        val prompt = buildString {
            append("You are a strict General American English accent coach. ")
            append("Audio 1 is the target reference speaker. Audio 2 is the learner shadowing Audio 1. ")
            append(scriptHint)
            append("First check if Audio 2 actually speaks the same English words/sentence as Audio 1. ")
            append("If Audio 2 is in another language (e.g. Bengali), silence, gibberish, or totally different words, set wordsMatched=false and set all scores between 0 and 10 with detectedIssue explaining what was heard. ")
            append("Otherwise evaluate strictly on American English accent closeness: flap /t/, rhotic /r/, /v/ vs /w/, /th/, vowel reduction/schwa, stress-timing, and intonation melody. ")
            append("Keep summary to 1-2 short honest sentences and fixes to 2-4 concrete actionable bullet strings. ")
            append("Respond strictly as JSON with keys: wordsMatched (boolean), detectedIssue (string), accentScore (0-100 int), intonationScore (0-100 int), rhythmScore (0-100 int), soundScore (0-100 int), summary (string), fixes (string array).")
        }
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

    private fun extractText(rawJson: String): String? {
        val root = runCatching { json.parseToJsonElement(rawJson).jsonObject }.getOrNull() ?: return null
        val parts = root["candidates"]?.jsonArray?.firstOrNull()
            ?.jsonObject?.get("content")?.jsonObject?.get("parts")?.jsonArray ?: return null
        return parts.mapNotNull { (it as? JsonObject)?.get("text")?.jsonPrimitive?.content }
            .joinToString("").trim().ifBlank { null }
    }

    private fun parseCritique(rawText: String): AiCritique {
        val cleaned = rawText.removePrefix("```json").removePrefix("```").removeSuffix("```").trim()
        val dto = json.decodeFromString<CritiqueDto>(cleaned)
        return AiCritique(
            wordsMatched = dto.wordsMatched,
            detectedIssue = dto.detectedIssue.trim(),
            accentScore = dto.accentScore.coerceIn(0, 100),
            intonationScore = dto.intonationScore.coerceIn(0, 100),
            rhythmScore = dto.rhythmScore.coerceIn(0, 100),
            soundScore = dto.soundScore.coerceIn(0, 100),
            summary = dto.summary.trim(),
            fixes = dto.fixes.map { it.trim() }.filter { it.isNotEmpty() }.take(5)
        )
    }

    private class HttpStatusException(val code: Int, message: String) : IllegalStateException(message)

    companion object {
        private const val PRIMARY_MODEL = "gemini-2.5-flash"
        private const val FALLBACK_MODEL = "gemini-3.1-flash-lite-preview"
        private const val BASE_URL = "https://generativelanguage.googleapis.com/v1beta/models"
    }
}
