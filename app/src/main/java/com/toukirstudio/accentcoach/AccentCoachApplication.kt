package com.toukirstudio.accentcoach

import android.app.Application
import com.toukirstudio.accentcoach.di.AppContainer

/**
 * Application-level singleton that hosts the DI container.
 *
 * Registered in AndroidManifest.xml via android:name=".AccentCoachApplication".
 * Access from any Activity or ViewModel:
 * ```
 * val container = (application as AccentCoachApplication).container
 * ```
 */
class AccentCoachApplication : Application() {

    lateinit var container: AppContainer
        private set

    override fun onCreate() {
        super.onCreate()
        container = AppContainer(applicationContext)
    }
}
