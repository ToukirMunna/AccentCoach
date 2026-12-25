package com.toukirstudio.accentcoach.ui

import app.cash.turbine.test
import com.toukirstudio.accentcoach.data.preferences.ThemeMode
import com.toukirstudio.accentcoach.data.preferences.ThemePreferences
import com.toukirstudio.accentcoach.ui.screens.MainViewModel
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Before
import org.junit.Test

@OptIn(ExperimentalCoroutinesApi::class)
class MainViewModelTest {

    private val testDispatcher = UnconfinedTestDispatcher()

    private class FakeThemePreferences : ThemePreferences {
        private val _themeMode = MutableStateFlow(ThemeMode.SYSTEM)
        override val themeMode: Flow<ThemeMode> = _themeMode.asStateFlow()

        override suspend fun setThemeMode(mode: ThemeMode) {
            _themeMode.value = mode
        }
    }

    @Before
    fun setUp() {
        Dispatchers.setMain(testDispatcher)
    }

    @After
    fun tearDown() {
        Dispatchers.resetMain()
    }

    @Test
    fun uiState_reflectsInitialTheme_andTransitionsOnSelection() = runTest {
        val fakePrefs = FakeThemePreferences()
        val viewModel = MainViewModel(fakePrefs)

        viewModel.uiState.test {
            assertEquals(ThemeMode.SYSTEM, awaitItem().themeMode)

            viewModel.onThemeSelected(ThemeMode.DARK)
            assertEquals(ThemeMode.DARK, awaitItem().themeMode)

            viewModel.onThemeSelected(ThemeMode.LIGHT)
            assertEquals(ThemeMode.LIGHT, awaitItem().themeMode)

            cancelAndIgnoreRemainingEvents()
        }
    }
}
