package com.toukirstudio.accentcoach.data.remote.gemini

import com.toukirstudio.accentcoach.BuildConfig
import java.io.BufferedReader
import java.io.InputStreamReader
import java.net.HttpURLConnection
import java.net.URL
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive

/**
 * Shared zero-dependency REST transport for Gemini `generateContent` endpoints.
 */
internal object GeminiRestTransport {

    private const val PRIMARY_MODEL = "gemini-2.5-flash"
    private const val FALLBACK_MODEL = "gemini-3.1-flash-lite-preview"
    private const val BASE_URL = "https://generativelanguage.googleapis.com/v1beta/models"

    private val json = Json { ignoreUnknownKeys = true }

    fun resolveApiKey(apiKeyOverride: String?): String =
        apiKeyOverride?.trim()?.takeIf { it.isNotEmpty() }
            ?: BuildConfig.GEMINI_API_KEY.trim().takeIf { it.isNotEmpty() }
            ?: throw IllegalStateException(
                "Missing Gemini API key. Add GEMINI_API_KEY in local.properties or Settings."
            )

    fun postWithFallback(apiKey: String, payload: String): String =
        try {
            postGenerateContent(PRIMARY_MODEL, apiKey, payload)
        } catch (ex: HttpStatusException) {
            if (ex.code == 404) {
                postGenerateContent(FALLBACK_MODEL, apiKey, payload)
            } else {
                throw ex
            }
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
                    json.parseToJsonElement(body).jsonObject["error"]
                        ?.jsonObject?.get("message")?.jsonPrimitive?.content
                }.getOrNull() ?: "HTTP $code"
                throw HttpStatusException(code, msg)
            }
            extractText(body) ?: error("Gemini returned an empty response")
        } finally {
            conn.disconnect()
        }
    }

    private fun extractText(rawJson: String): String? {
        val root = runCatching { json.parseToJsonElement(rawJson).jsonObject }.getOrNull() ?: return null
        val parts = root["candidates"]?.jsonArray?.firstOrNull()
            ?.jsonObject?.get("content")?.jsonObject?.get("parts")?.jsonArray ?: return null
        return parts.mapNotNull { (it as? JsonObject)?.get("text")?.jsonPrimitive?.content }
            .joinToString("").trim().ifBlank { null }
    }

    private class HttpStatusException(val code: Int, message: String) : IllegalStateException(message)
}
