package com.toukirstudio.accentcoach.ui.settings

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.toukirstudio.accentcoach.data.preferences.ThemeMode
import com.toukirstudio.accentcoach.data.preferences.ThemePreferences
import com.toukirstudio.accentcoach.domain.model.GeminiTtsModel
import com.toukirstudio.accentcoach.domain.model.GeminiTtsVoice
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

data class SettingsUiState(
    val themeMode: ThemeMode = ThemeMode.SYSTEM,
    val dynamicColor: Boolean = false,
    val defaultPlaybackSpeed: Float = 1.0f,
    val geminiVoiceName: String = GeminiTtsVoice.DEFAULT_VOICE_NAME,
    val geminiModelId: String = GeminiTtsModel.DEFAULT_MODEL_ID,
    val geminiApiKeyOverride: String = "",
    val autoAiCritique: Boolean = false,
    val apiKeySavedNotice: Boolean = false
)

class SettingsViewModel(
    private val themePreferences: ThemePreferences
) : ViewModel() {

    private val apiKeySaved = MutableStateFlow(false)

    val uiState: StateFlow<SettingsUiState> = combine(
        combine(
            themePreferences.themeMode,
            themePreferences.dynamicColor,
            themePreferences.defaultPlaybackSpeed
        ) { mode, dynamic, speed -> Triple(mode, dynamic, speed) },
        combine(
            themePreferences.geminiVoiceName,
            themePreferences.geminiModelId,
            themePreferences.geminiApiKeyOverride
        ) { voice, model, key -> Triple(voice, model, key) },
        combine(
            themePreferences.autoAiCritique,
            apiKeySaved
        ) { autoCritique, saved -> autoCritique to saved }
    ) { appearance, gemini, extras ->
        SettingsUiState(
            themeMode = appearance.first,
            dynamicColor = appearance.second,
            defaultPlaybackSpeed = appearance.third,
            geminiVoiceName = gemini.first,
            geminiModelId = gemini.second,
            geminiApiKeyOverride = gemini.third,
            autoAiCritique = extras.first,
            apiKeySavedNotice = extras.second
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000L),
        initialValue = SettingsUiState()
    )

    fun onThemeSelected(mode: ThemeMode) {
        viewModelScope.launch { themePreferences.setThemeMode(mode) }
    }

    fun onDynamicColorToggled(enabled: Boolean) {
        viewModelScope.launch { themePreferences.setDynamicColor(enabled) }
    }

    fun onDefaultSpeedSelected(speed: Float) {
        viewModelScope.launch { themePreferences.setDefaultPlaybackSpeed(speed) }
    }

    fun onGeminiVoiceSelected(voiceName: String) {
        viewModelScope.launch { themePreferences.setGeminiVoiceName(voiceName) }
    }

    fun onGeminiModelSelected(modelId: String) {
        viewModelScope.launch { themePreferences.setGeminiModelId(modelId) }
    }

    fun onAutoAiCritiqueToggled(enabled: Boolean) {
        viewModelScope.launch { themePreferences.setAutoAiCritique(enabled) }
    }

    fun onGeminiApiKeySaved(apiKey: String) {
        viewModelScope.launch {
            themePreferences.setGeminiApiKeyOverride(apiKey)
            apiKeySaved.value = true
        }
    }

    fun clearApiKeySavedNotice() {
        apiKeySaved.value = false
    }
}
