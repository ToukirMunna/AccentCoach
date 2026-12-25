package com.toukirstudio.accentcoach.di

import android.content.Context
import androidx.room.Room
import com.toukirstudio.accentcoach.data.local.AppDatabase
import com.toukirstudio.accentcoach.data.local.dao.AppConfigDao
import com.toukirstudio.accentcoach.data.preferences.ThemePreferences
import com.toukirstudio.accentcoach.data.preferences.ThemePreferencesImpl

/**
 * Manual dependency injection container.
 * Zero reflection, zero overhead, instant compilation.
 *
 * Wire your Room database, repositories, and ViewModel factories here.
 *
 * Usage:
 * ```
 * // In AccentCoachApplication:
 * val container = AppContainer(applicationContext)
 *
 * // In ViewModel factory:
 * val repository = (application as AccentCoachApplication).container.yourRepository
 * ```
 */
class AppContainer(private val context: Context) {

    // === Dispatchers ===
    val dispatchers: DispatcherProvider by lazy { DefaultDispatcherProvider() }

    // === Database ===
    val database: AppDatabase by lazy {
        Room.databaseBuilder(
            context,
            AppDatabase::class.java,
            "app_database"
        ).build()
    }

    // === DAOs ===
    val appConfigDao: AppConfigDao by lazy { database.appConfigDao() }

    // === Preferences ===
    val themePreferences: ThemePreferences by lazy {
        ThemePreferencesImpl(context, dispatchers)
    }

    // === Repositories ===
    // val yourRepository: YourRepository by lazy { YourRepositoryImpl(appConfigDao, dispatchers) }
}
