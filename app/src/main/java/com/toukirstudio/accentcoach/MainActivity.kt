package com.toukirstudio.accentcoach

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.runtime.getValue
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.toukirstudio.accentcoach.data.preferences.ThemeMode
import com.toukirstudio.accentcoach.ui.navigation.AppNavigation
import com.toukirstudio.accentcoach.ui.theme.AccentCoachTheme

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        val themePreferences = (application as AccentCoachApplication).container.themePreferences

        setContent {
            val themeMode by themePreferences.themeMode.collectAsStateWithLifecycle(
                initialValue = ThemeMode.SYSTEM
            )
            val dynamicColor by themePreferences.dynamicColor.collectAsStateWithLifecycle(
                initialValue = false
            )
            val isDark = when (themeMode) {
                ThemeMode.SYSTEM -> isSystemInDarkTheme()
                ThemeMode.LIGHT -> false
                ThemeMode.DARK -> true
            }

            AccentCoachTheme(darkTheme = isDark, dynamicColor = dynamicColor) {
                AppNavigation()
            }
        }
    }
}
