package com.tcc.soundidentifier.ui.navigation

import androidx.compose.runtime.Composable
import androidx.navigation.NavHostController
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import com.tcc.soundidentifier.ui.screens.PermissionsScreen
import com.tcc.soundidentifier.ui.screens.RecorderScreen
import com.tcc.soundidentifier.ui.screens.SettingsScreen

sealed class Screen(val route: String) {
    data object Permissions : Screen("permissions")
    data object Recorder : Screen("recorder")
    data object Settings : Screen("settings")
}

@Composable
fun AppNavigation(navController: NavHostController) {
    NavHost(
        navController = navController,
        startDestination = Screen.Permissions.route
    ) {
        composable(Screen.Permissions.route) {
            PermissionsScreen(
                onNavigateToRecorder = {
                    navController.navigate(Screen.Recorder.route) {
                        popUpTo(Screen.Permissions.route) { inclusive = true }
                    }
                }
            )
        }

        composable(Screen.Recorder.route) {
            RecorderScreen(
                onNavigateToSettings = {
                    navController.navigate(Screen.Settings.route)
                }
            )
        }

        composable(Screen.Settings.route) {
            SettingsScreen(onBackStackNavigation = { navController.popBackStack() })
        }
    }
} 