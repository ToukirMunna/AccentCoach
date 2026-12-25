package com.toukirstudio.accentcoach.ui

import app.cash.turbine.test
import com.toukirstudio.accentcoach.data.preferences.ThemeMode
import com.toukirstudio.accentcoach.data.preferences.ThemePreferences
import com.toukirstudio.accentcoach.ui.settings.SettingsViewModel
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
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test

@OptIn(ExperimentalCoroutinesApi::class)
class SettingsViewModelTest {

    private val testDispatcher = UnconfinedTestDispatcher()

    private class FakeSettingsPrefs : ThemePreferences {
        private val _mode = MutableStateFlow(ThemeMode.SYSTEM)
        private val _dynamic = MutableStateFlow(false)
        private val _speed = MutableStateFlow(1.0f)

        override val themeMode: Flow<ThemeMode> = _mode.asStateFlow()
        override val dynamicColor: Flow<Boolean> = _dynamic.asStateFlow()
        override val defaultPlaybackSpeed: Flow<Float> = _speed.asStateFlow()

        override suspend fun setThemeMode(mode: ThemeMode) { _mode.value = mode }
        override suspend fun setDynamicColor(enabled: Boolean) { _dynamic.value = enabled }
        override suspend fun setDefaultPlaybackSpeed(speed: Float) { _speed.value = speed }
    }

    @Before
    fun setUp() { Dispatchers.setMain(testDispatcher) }

    @After
    fun tearDown() { Dispatchers.resetMain() }

    @Test
    fun settingsViewModel_updatesThemeMonetAndSpeed() = runTest {
        val vm = SettingsViewModel(FakeSettingsPrefs())
        vm.uiState.test {
            val initial = awaitItem()
            assertEquals(ThemeMode.SYSTEM, initial.themeMode)
            assertFalse(initial.dynamicColor)
            assertEquals(1.0f, initial.defaultPlaybackSpeed, 0.001f)

            vm.onThemeSelected(ThemeMode.DARK)
            assertEquals(ThemeMode.DARK, awaitItem().themeMode)

            vm.onDynamicColorToggled(true)
            assertTrue(awaitItem().dynamicColor)

            vm.onDefaultSpeedSelected(0.75f)
            assertEquals(0.75f, awaitItem().defaultPlaybackSpeed, 0.001f)

            cancelAndIgnoreRemainingEvents()
        }
    }
}
