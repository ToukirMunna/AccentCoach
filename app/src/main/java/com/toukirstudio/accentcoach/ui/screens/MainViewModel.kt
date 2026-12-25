package com.toukirstudio.accentcoach.ui.screens

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.toukirstudio.accentcoach.data.preferences.ThemeMode
import com.toukirstudio.accentcoach.data.preferences.ThemePreferences
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

/**
 * Immutable UI state for [MainScreen].
 */
data class MainUiState(
    val themeMode: ThemeMode = ThemeMode.SYSTEM
)

/**
 * ViewModel managing [MainScreen] state and theme transitions.
 */
class MainViewModel(
    private val themePreferences: ThemePreferences
) : ViewModel() {

    val uiState: StateFlow<MainUiState> = themePreferences.themeMode
        .map { mode -> MainUiState(themeMode = mode) }
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5_000L),
            initialValue = MainUiState()
        )

    fun onThemeSelected(mode: ThemeMode) {
        viewModelScope.launch {
            themePreferences.setThemeMode(mode)
        }
    }
}
