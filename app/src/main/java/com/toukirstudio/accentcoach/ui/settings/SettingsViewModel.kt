package com.toukirstudio.accentcoach.ui.settings

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.toukirstudio.accentcoach.data.preferences.ThemeMode
import com.toukirstudio.accentcoach.data.preferences.ThemePreferences
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

data class SettingsUiState(
    val themeMode: ThemeMode = ThemeMode.SYSTEM,
    val dynamicColor: Boolean = false,
    val defaultPlaybackSpeed: Float = 1.0f
)

class SettingsViewModel(
    private val themePreferences: ThemePreferences
) : ViewModel() {

    val uiState: StateFlow<SettingsUiState> = combine(
        themePreferences.themeMode,
        themePreferences.dynamicColor,
        themePreferences.defaultPlaybackSpeed
    ) { mode, dynamic, speed ->
        SettingsUiState(
            themeMode = mode,
            dynamicColor = dynamic,
            defaultPlaybackSpeed = speed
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
}
