package com.toukirstudio.accentcoach.data.remote.gemini

import android.util.Base64
import com.toukirstudio.accentcoach.BuildConfig
import com.toukirstudio.accentcoach.domain.model.TtsSpeakingStyle
import java.io.ByteArrayOutputStream
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.withTimeout
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.booleanOrNull
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import kotlinx.serialization.json.put
import kotlinx.serialization.json.putJsonArray
import kotlinx.serialization.json.putJsonObject

/**
 * Generates verbatim General American English TTS audio via Gemini Live WebSocket
 * (`BidiGenerateContent`), ported from MasterMCQ.
 * Returns raw 24 kHz, 16-bit signed little-endian mono PCM bytes.
 */
class GeminiLiveAudioClient {

    private val json = Json { ignoreUnknownKeys = true }

    suspend fun synthesizePcm24k(
        text: String,
        modelName: String,
        voiceName: String,
        style: TtsSpeakingStyle,
        apiKeyOverride: String? = null
    ): ByteArray {
        val activeKey = apiKeyOverride?.trim()?.takeIf { it.isNotEmpty() }
            ?: BuildConfig.GEMINI_API_KEY.trim().takeIf { it.isNotEmpty() }
            ?: throw IllegalStateException("Missing Gemini API key. Add GEMINI_API_KEY in local.properties or Settings.")
        val normalizedModel = if (modelName.startsWith("models/")) modelName else "models/$modelName"
        val setupSignal = CompletableDeferred<Unit>()
        val turnSignal = CompletableDeferred<Unit>()
        val audioOut = ByteArrayOutputStream()
        var clientRef: Rfc6455WebSocketClient? = null

        val client = Rfc6455WebSocketClient(
            onOpen = {
                val setupPayload = buildSetupPayload(normalizedModel, voiceName, instructionFor(style))
                clientRef?.sendText(setupPayload)
            },
            onTextMessage = { message ->
                handleServerMessage(message, setupSignal, turnSignal, audioOut)
            },
            onClosed = { code, reason ->
                val ex = IllegalStateException("Connection closed ($code): $reason")
                if (!setupSignal.isCompleted) setupSignal.completeExceptionally(ex)
                if (!turnSignal.isCompleted) turnSignal.completeExceptionally(ex)
            },
            onFailure = { err ->
                if (!setupSignal.isCompleted) setupSignal.completeExceptionally(err)
                if (!turnSignal.isCompleted) turnSignal.completeExceptionally(err)
            }
        )
        clientRef = client

        return try {
            withTimeout(45_000L) {
                client.connect("$WS_BASE_URL?key=$activeKey")
                setupSignal.await()
                client.sendText(buildTurnPayload(text))
                turnSignal.await()
                audioOut.toByteArray()
            }
        } finally {
            client.close()
        }
    }

    private fun buildSetupPayload(
        model: String,
        voiceName: String,
        systemInstruction: String
    ): String = buildJsonObject {
        putJsonObject("setup") {
            put("model", model)
            putJsonObject("generationConfig") {
                putJsonArray("responseModalities") { add(JsonPrimitive("AUDIO")) }
                putJsonObject("speechConfig") {
                    putJsonObject("voiceConfig") {
                        putJsonObject("prebuiltVoiceConfig") { put("voiceName", voiceName) }
                    }
                }
            }
            putJsonObject("systemInstruction") {
                putJsonArray("parts") {
                    add(buildJsonObject { put("text", systemInstruction) })
                }
            }
        }
    }.toString()

    private fun buildTurnPayload(text: String): String = buildJsonObject {
        putJsonObject("clientContent") {
            putJsonArray("turns") {
                add(buildJsonObject {
                    put("role", "user")
                    putJsonArray("parts") {
                        add(buildJsonObject { put("text", text) })
                    }
                })
            }
            put("turnComplete", true)
        }
    }.toString()

    private fun handleServerMessage(
        rawJson: String,
        setupSignal: CompletableDeferred<Unit>,
        turnSignal: CompletableDeferred<Unit>,
        audioOut: ByteArrayOutputStream
    ) {
        val root = runCatching { json.parseToJsonElement(rawJson).jsonObject }.getOrNull() ?: return

        root["error"]?.let { errorObj ->
            val msg = (errorObj as? JsonObject)?.get("message")?.jsonPrimitive?.content
                ?: errorObj.toString()
            val ex = IllegalStateException(msg)
            if (!setupSignal.isCompleted) setupSignal.completeExceptionally(ex)
            if (!turnSignal.isCompleted) turnSignal.completeExceptionally(ex)
            return
        }

        if (root.containsKey("setupComplete") && !setupSignal.isCompleted) {
            setupSignal.complete(Unit)
        }

        val serverContent = root["serverContent"] as? JsonObject ?: return
        val parts = (serverContent["modelTurn"] as? JsonObject)?.get("parts") as? JsonArray
        parts?.forEach { element ->
            val inlineData = (element as? JsonObject)?.get("inlineData") as? JsonObject ?: return@forEach
            val b64 = inlineData["data"]?.jsonPrimitive?.content ?: return@forEach
            if (b64.isNotEmpty()) {
                val pcmBytes = Base64.decode(b64, Base64.DEFAULT)
                synchronized(audioOut) { audioOut.write(pcmBytes) }
            }
        }

        if (serverContent["turnComplete"]?.jsonPrimitive?.booleanOrNull == true && !turnSignal.isCompleted) {
            turnSignal.complete(Unit)
        }
    }

    private fun instructionFor(style: TtsSpeakingStyle): String = when (style) {
        TtsSpeakingStyle.NATURAL ->
            "You are a strict verbatim text-to-speech reader with a natural, clear General American English accent, authentic stress-timing, natural reductions, and conversational intonation. Speak ONLY the exact input text from start to finish. Never add greetings, commentary, explanations, or extra words."
        TtsSpeakingStyle.SLOW_CLEAR ->
            "You are a strict verbatim text-to-speech reader speaking slowly and clearly in a General American English accent for accent shadowing practice. Keep natural word stress and vowel reductions while articulating crisply. Speak ONLY the exact input text from start to finish. Never add greetings or commentary."
        TtsSpeakingStyle.EXPRESSIVE ->
            "You are a strict verbatim text-to-speech reader with an expressive, dynamic General American English podcast accent, rich pitch contour, and clear sentence stress. Speak ONLY the exact input text from start to finish. Never add greetings, commentary, or extra words."
    }

    companion object {
        const val OUTPUT_SAMPLE_RATE = 24_000
        private const val WS_BASE_URL =
            "wss://generativelanguage.googleapis.com/ws/google.ai.generativelanguage.v1beta.GenerativeService.BidiGenerateContent"
    }
}
