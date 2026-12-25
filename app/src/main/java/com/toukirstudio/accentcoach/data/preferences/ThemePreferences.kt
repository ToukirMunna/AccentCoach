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
 * Contract for managing user theme preferences.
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
    }

    override val themeMode: Flow<ThemeMode> = context.themeDataStore.data
        .catch { exception ->
            if (exception is IOException) {
                emit(emptyPreferences())
            } else {
                throw exception
            }
        }
        .map { preferences ->
            val stored = preferences[Keys.THEME_MODE]
            when (stored) {
                ThemeMode.LIGHT.name -> ThemeMode.LIGHT
                ThemeMode.DARK.name -> ThemeMode.DARK
                else -> ThemeMode.SYSTEM
            }
        }
        .flowOn(dispatchers.io)

    override val dynamicColor: Flow<Boolean> = context.themeDataStore.data
        .catch { exception ->
            if (exception is IOException) emit(emptyPreferences()) else throw exception
        }
        .map { preferences -> preferences[Keys.DYNAMIC_COLOR] ?: false }
        .flowOn(dispatchers.io)

    override val defaultPlaybackSpeed: Flow<Float> = context.themeDataStore.data
        .catch { exception ->
            if (exception is IOException) emit(emptyPreferences()) else throw exception
        }
        .map { preferences -> preferences[Keys.DEFAULT_SPEED] ?: 1.0f }
        .flowOn(dispatchers.io)

    override suspend fun setThemeMode(mode: ThemeMode) {
        withContext(dispatchers.io) {
            context.themeDataStore.edit { preferences ->
                preferences[Keys.THEME_MODE] = mode.name
            }
        }
    }

    override suspend fun setDynamicColor(enabled: Boolean) {
        withContext(dispatchers.io) {
            context.themeDataStore.edit { preferences ->
                preferences[Keys.DYNAMIC_COLOR] = enabled
            }
        }
    }

    override suspend fun setDefaultPlaybackSpeed(speed: Float) {
        withContext(dispatchers.io) {
            context.themeDataStore.edit { preferences ->
                preferences[Keys.DEFAULT_SPEED] = speed.coerceIn(0.6f, 1.25f)
            }
        }
    }
}
