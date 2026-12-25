package com.toukirstudio.accentcoach

import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.test.platform.app.InstrumentationRegistry
import com.toukirstudio.accentcoach.ui.screens.MainScreen
import com.toukirstudio.accentcoach.ui.theme.AccentCoachTheme
import org.junit.Rule
import org.junit.Test

/**
 * Instrumentation test for [MainScreen].
 *
 * Validates that the Compose UI test pipeline works and the
 * baseline screen renders correctly on a real device or emulator.
 *
 * Run via: gradlew.bat connectedDebugAndroidTest
 */
class MainScreenTest {

    @get:Rule
    val composeTestRule = createComposeRule()

    @Test
    fun mainScreen_displaysWelcomeTitle() {
        val targetContext = InstrumentationRegistry.getInstrumentation().targetContext
        val expectedTitle = targetContext.getString(R.string.welcome_title)

        composeTestRule.setContent {
            AccentCoachTheme {
                MainScreen()
            }
        }
        composeTestRule.onNodeWithText(expectedTitle).assertIsDisplayed()
    }
}
