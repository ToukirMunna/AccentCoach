package com.toukirstudio.accentcoach.domain.model

/**
 * Supported Gemini Live models ported from MasterMCQ.
 */
enum class GeminiTtsModel(val modelId: String, val displayName: String) {
    GEMINI_3_8_LIVE("gemini-3.8-live", "Gemini 3.8 Live"),
    GEMINI_4_LIVE("gemini-4-live", "Gemini 4 Live");

    companion object {
        const val DEFAULT_MODEL_ID = "gemini-3.8-live"

        fun fromId(id: String?): GeminiTtsModel =
            entries.firstOrNull { it.modelId.equals(id, ignoreCase = true) } ?: GEMINI_3_8_LIVE
    }
}

/**
 * Prebuilt Gemini Live voices supported for generating American English shadow clips.
 */
enum class GeminiTtsVoice(val voiceName: String, val styleLabel: String) {
    PUCK("Puck", "Upbeat & lively"),
    ZEPHYR("Zephyr", "Bright & clear"),
    CHARON("Charon", "Calm & informative"),
    KORE("Kore", "Strong & firm"),
    FENRIR("Fenrir", "Energetic"),
    LEDA("Leda", "Youthful"),
    ORUS("Orus", "Calm & firm"),
    AOEDE("Aoede", "Smooth & engaging");

    companion object {
        const val DEFAULT_VOICE_NAME = "Charon"

        fun fromName(name: String?): GeminiTtsVoice =
            entries.firstOrNull { it.voiceName.equals(name, ignoreCase = true) } ?: CHARON
    }
}

/**
 * Speaking delivery preset for the verbatim General American system instruction.
 */
enum class TtsSpeakingStyle {
    NATURAL,
    SLOW_CLEAR,
    EXPRESSIVE
}
