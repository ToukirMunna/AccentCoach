package com.toukirstudio.accentcoach.data.preferences

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.emptyPreferences
import androidx.datastore.preferences.core.floatPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.toukirstudio.accentcoach.di.DispatcherProvider
import com.toukirstudio.accentcoach.domain.model.GeminiTtsModel
import com.toukirstudio.accentcoach.domain.model.GeminiTtsVoice
import java.io.IOException
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.withContext

private val Context.themeDataStore: DataStore<Preferences> by preferencesDataStore(
    name = "theme_preferences"
)

/**
 * Supported UI theme modes.
 */
enum class ThemeMode {
    SYSTEM,
    LIGHT,
    DARK
}

/**
 * Contract for managing user theme and coaching preferences.
 */
interface ThemePreferences {
    val themeMode: Flow<ThemeMode>
    suspend fun setThemeMode(mode: ThemeMode)

    val dynamicColor: Flow<Boolean>
        get() = flowOf(false)

    suspend fun setDynamicColor(enabled: Boolean) {}

    val defaultPlaybackSpeed: Flow<Float>
        get() = flowOf(1.0f)

    suspend fun setDefaultPlaybackSpeed(speed: Float) {}

    val geminiVoiceName: Flow<String>
        get() = flowOf(GeminiTtsVoice.DEFAULT_VOICE_NAME)

    suspend fun setGeminiVoiceName(voiceName: String) {}

    val geminiModelId: Flow<String>
        get() = flowOf(GeminiTtsModel.DEFAULT_MODEL_ID)

    suspend fun setGeminiModelId(modelId: String) {}

    val geminiApiKeyOverride: Flow<String>
        get() = flowOf("")

    suspend fun setGeminiApiKeyOverride(apiKey: String) {}

    val autoAiCritique: Flow<Boolean>
        get() = flowOf(false)

    suspend fun setAutoAiCritique(enabled: Boolean) {}
}

/**
 * DataStore-backed implementation of [ThemePreferences].
 */
class ThemePreferencesImpl(
    private val context: Context,
    private val dispatchers: DispatcherProvider
) : ThemePreferences {

    private object Keys {
        val THEME_MODE = stringPreferencesKey("theme_mode")
        val DYNAMIC_COLOR = booleanPreferencesKey("dynamic_color")
        val DEFAULT_SPEED = floatPreferencesKey("default_playback_speed")
        val GEMINI_VOICE = stringPreferencesKey("gemini_voice_name")
        val GEMINI_MODEL = stringPreferencesKey("gemini_model_id")
        val GEMINI_API_KEY_OVERRIDE = stringPreferencesKey("gemini_api_key_override")
        val AUTO_AI_CRITIQUE = booleanPreferencesKey("auto_ai_critique")
    }

    private fun <T> readPref(mapper: (Preferences) -> T): Flow<T> =
        context.themeDataStore.data
            .catch { ex -> if (ex is IOException) emit(emptyPreferences()) else throw ex }
            .map(mapper)
            .flowOn(dispatchers.io)

    override val themeMode: Flow<ThemeMode> = readPref { prefs ->
        when (prefs[Keys.THEME_MODE]) {
            ThemeMode.LIGHT.name -> ThemeMode.LIGHT
            ThemeMode.DARK.name -> ThemeMode.DARK
            else -> ThemeMode.SYSTEM
        }
    }

    override val dynamicColor: Flow<Boolean> = readPref { it[Keys.DYNAMIC_COLOR] ?: false }

    override val defaultPlaybackSpeed: Flow<Float> = readPref { it[Keys.DEFAULT_SPEED] ?: 1.0f }

    override val geminiVoiceName: Flow<String> = readPref {
        it[Keys.GEMINI_VOICE] ?: GeminiTtsVoice.DEFAULT_VOICE_NAME
    }

    override val geminiModelId: Flow<String> = readPref {
        it[Keys.GEMINI_MODEL] ?: GeminiTtsModel.DEFAULT_MODEL_ID
    }

    override val geminiApiKeyOverride: Flow<String> = readPref {
        it[Keys.GEMINI_API_KEY_OVERRIDE] ?: ""
    }

    override val autoAiCritique: Flow<Boolean> = readPref { it[Keys.AUTO_AI_CRITIQUE] ?: false }

    override suspend fun setThemeMode(mode: ThemeMode) = editPref { it[Keys.THEME_MODE] = mode.name }

    override suspend fun setDynamicColor(enabled: Boolean) = editPref { it[Keys.DYNAMIC_COLOR] = enabled }

    override suspend fun setDefaultPlaybackSpeed(speed: Float) =
        editPref { it[Keys.DEFAULT_SPEED] = speed.coerceIn(0.6f, 1.25f) }

    override suspend fun setGeminiVoiceName(voiceName: String) =
        editPref { it[Keys.GEMINI_VOICE] = voiceName }

    override suspend fun setGeminiModelId(modelId: String) =
        editPref { it[Keys.GEMINI_MODEL] = modelId }

    override suspend fun setGeminiApiKeyOverride(apiKey: String) =
        editPref { it[Keys.GEMINI_API_KEY_OVERRIDE] = apiKey.trim() }

    override suspend fun setAutoAiCritique(enabled: Boolean) =
        editPref { it[Keys.AUTO_AI_CRITIQUE] = enabled }

    private suspend fun editPref(block: (androidx.datastore.preferences.core.MutablePreferences) -> Unit) {
        withContext(dispatchers.io) {
            context.themeDataStore.edit(block)
        }
    }
}
