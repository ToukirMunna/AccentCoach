package com.toukirstudio.accentcoach.ui

import app.cash.turbine.test
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Test

/**
 * Baseline test demonstrating the coroutine & StateFlow testing pattern with Turbine.
 *
 * When creating a ViewModel for a feature, follow this structure:
 * 1. Inject a TestDispatcher or TestDispatcherProvider
 * 2. Collect StateFlow emissions inside runTest using turbine's .test { ... }
 * 3. Verify state transitions deterministically
 */
class ExampleViewModelTest {

    private sealed interface UiState {
        data object Loading : UiState
        data class Success(val count: Int) : UiState
    }

    @Test
    fun stateFlow_emitsInitialAndUpdatedStates_verifiedViaTurbine() = runTest {
        val stateFlow = MutableStateFlow<UiState>(UiState.Loading)

        stateFlow.asStateFlow().test {
            assertEquals(UiState.Loading, awaitItem())

            stateFlow.value = UiState.Success(count = 42)
            assertEquals(UiState.Success(count = 42), awaitItem())

            cancelAndIgnoreRemainingEvents()
        }
    }
}
