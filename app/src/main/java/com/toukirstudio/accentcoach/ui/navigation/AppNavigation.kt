package com.toukirstudio.accentcoach.ui.navigation

import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.navigation.NavHostController
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.rememberNavController
import androidx.navigation.toRoute
import com.toukirstudio.accentcoach.ui.library.LibraryScreen
import com.toukirstudio.accentcoach.ui.practice.PracticeScreen
import com.toukirstudio.accentcoach.ui.settings.SettingsScreen
import kotlinx.serialization.Serializable

@Serializable
data object LibraryRoute

@Serializable
data class PracticeRoute(val clipId: Long)

@Serializable
data object SettingsRoute

@Composable
fun AppNavigation(
    modifier: Modifier = Modifier,
    navController: NavHostController = rememberNavController()
) {
    NavHost(
        navController = navController,
        startDestination = LibraryRoute,
        modifier = modifier
    ) {
        composable<LibraryRoute> {
            LibraryScreen(
                onOpenClip = { clipId -> navController.navigate(PracticeRoute(clipId)) },
                onOpenSettings = { navController.navigate(SettingsRoute) }
            )
        }
        composable<PracticeRoute> { backStackEntry ->
            val route: PracticeRoute = backStackEntry.toRoute()
            PracticeScreen(
                clipId = route.clipId,
                onBack = { navController.popBackStack() }
            )
        }
        composable<SettingsRoute> {
            SettingsScreen(onBack = { navController.popBackStack() })
        }
    }
}
