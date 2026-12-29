package id.neotica.forumpublisher.ui

import androidx.compose.runtime.Composable
import androidx.navigation.NavHostController
import androidx.navigation.NavType
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.rememberNavController
import androidx.navigation.navArgument
import id.neotica.forumpublisher.ui.composer.ComposerRoute
import id.neotica.forumpublisher.ui.home.HomeRoute
import id.neotica.forumpublisher.ui.settings.SettingsRoute

object Routes {
    const val HOME = "home"
    const val COMPOSER = "composer/{draftId}"
    const val SETTINGS = "settings"

    fun composer(draftId: Long): String = "composer/$draftId"
}

@Composable
fun AppNavHost(navController: NavHostController = rememberNavController()) {
    NavHost(navController = navController, startDestination = Routes.HOME) {
        composable(Routes.HOME) {
            HomeRoute(
                onNewDraft = { draftId -> navController.navigate(Routes.composer(draftId)) },
                onOpenDraft = { draftId -> navController.navigate(Routes.composer(draftId)) },
                onOpenSettings = { navController.navigate(Routes.SETTINGS) },
            )
        }
        composable(
            route = Routes.COMPOSER,
            arguments = listOf(navArgument("draftId") { type = NavType.LongType }),
        ) { backStackEntry ->
            val draftId = backStackEntry.arguments?.getLong("draftId") ?: -1L
            ComposerRoute(
                draftId = draftId,
                onBack = { navController.popBackStack() },
            )
        }
        composable(Routes.SETTINGS) {
            SettingsRoute(onBack = { navController.popBackStack() })
        }
    }
}
