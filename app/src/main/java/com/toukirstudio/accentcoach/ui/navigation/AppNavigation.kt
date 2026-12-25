package com.toukirstudio.accentcoach.ui.navigation

import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.navigation.NavHostController
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.rememberNavController
import com.toukirstudio.accentcoach.ui.screens.MainScreen
import kotlinx.serialization.Serializable

/**
 * Top-level navigation destinations.
 *
 * Define type-safe routes using @Serializable objects or data classes:
 *
 * Simple screen:
 * ```kotlin
 * @Serializable
 * data object MainRoute
 * ```
 *
 * Screen with arguments:
 * ```kotlin
 * @Serializable
 * data class DetailRoute(val itemId: String)
 * ```
 */
@Serializable
data object MainRoute

// Example parameterized destination:
// @Serializable
// data class DetailRoute(val id: String)

@Composable
fun AppNavigation(
    modifier: Modifier = Modifier,
    navController: NavHostController = rememberNavController()
) {
    NavHost(
        navController = navController,
        startDestination = MainRoute,
        modifier = modifier
    ) {
        composable<MainRoute> {
            MainScreen()
        }
        // composable<DetailRoute> { backStackEntry ->
        //     val route: DetailRoute = backStackEntry.toRoute()
        //     DetailScreen(id = route.id, onNavigateBack = { navController.popBackStack() })
        // }
    }
}
