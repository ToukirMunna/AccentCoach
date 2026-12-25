package com.toukirstudio.accentcoach.di

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewmodel.CreationExtras
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.toukirstudio.accentcoach.AccentCoachApplication

/**
 * Resolves the application [AppContainer] from [CreationExtras].
 */
val CreationExtras.appContainer: AppContainer
    get() {
        val app = this[ViewModelProvider.AndroidViewModelFactory.APPLICATION_KEY] as? AccentCoachApplication
            ?: error("Application is not an instance of AccentCoachApplication")
        return app.container
    }

/**
 * Constructs a single [ViewModel] factory using [CreationExtras] and [AppContainer].
 *
 * Usage in @Composable:
 * ```kotlin
 * val viewModel: MyViewModel = viewModel(
 *     factory = appViewModelFactory {
 *         MyViewModel(appContainer.dispatchers)
 *     }
 * )
 * ```
 */
inline fun <reified VM : ViewModel> appViewModelFactory(
    crossinline creator: CreationExtras.() -> VM
): ViewModelProvider.Factory = viewModelFactory {
    initializer {
        creator()
    }
}
