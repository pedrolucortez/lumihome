package com.personalcontrol.center.core.navigation

import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.navigation.NavHostController
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.toRoute
import com.personalcontrol.center.core.common.ServiceType
import com.personalcontrol.center.feature.codex.CodexDetailScreen
import com.personalcontrol.center.feature.dashboard.DashboardScreen
import com.personalcontrol.center.feature.dot.DotRecordsScreen
import com.personalcontrol.center.feature.muse.MuseAlertsScreen
import com.personalcontrol.center.feature.redmine.RedmineDetailScreen
import com.personalcontrol.center.feature.reminders.RemindersScreen
import com.personalcontrol.center.feature.settings.SettingsScreen
import com.personalcontrol.center.feature.spotify.SpotifyDetailScreen
import com.personalcontrol.center.feature.widgets.WidgetsOverviewScreen

@Composable
fun AppNavHost(
    navController: NavHostController,
    modifier: Modifier = Modifier,
) {
    NavHost(
        navController = navController,
        startDestination = AppDestination.Dashboard,
        modifier = modifier,
    ) {
        composable<AppDestination.Dashboard> {
            DashboardScreen(
                onOpenCodex = { navController.navigate(AppDestination.Codex) { launchSingleTop = true } },
                onOpenSpotify = { navController.navigate(AppDestination.Spotify) { launchSingleTop = true } },
                onOpenMuse = { navController.navigate(AppDestination.Muse) { launchSingleTop = true } },
                onOpenDot = { navController.navigate(AppDestination.Dot) { launchSingleTop = true } },
                onOpenRedmine = { issueId ->
                    navController.navigate(AppDestination.Redmine(issueId)) { launchSingleTop = true }
                },
                onOpenReminders = { navController.navigate(AppDestination.Reminders) { launchSingleTop = true } },
                onOpenWidgets = { navController.navigate(AppDestination.Widgets) { launchSingleTop = true } },
                onOpenSettings = { navController.navigate(AppDestination.Settings) { launchSingleTop = true } },
            )
        }
        composable<AppDestination.Widgets> {
            WidgetsOverviewScreen(
                onOpenServiceDetails = { service ->
                    val target = when (service) {
                        ServiceType.CODEX -> AppDestination.Codex
                        ServiceType.SPOTIFY -> AppDestination.Spotify
                        ServiceType.MUSE -> AppDestination.Muse
                        ServiceType.DOT -> AppDestination.Dot
                        ServiceType.REDMINE -> AppDestination.Redmine(null)
                        ServiceType.CALENDAR -> AppDestination.Settings
                        ServiceType.REMINDERS -> AppDestination.Reminders
                    }
                    navController.navigate(target) { launchSingleTop = true }
                },
                onOpenSettings = { navController.navigate(AppDestination.Settings) { launchSingleTop = true } },
                onBack = { navController.popBackStack() },
            )
        }
        composable<AppDestination.Codex> {
            CodexDetailScreen(onBack = { navController.popBackStack() })
        }
        composable<AppDestination.Spotify> {
            SpotifyDetailScreen(onBack = { navController.popBackStack() })
        }
        composable<AppDestination.Muse> {
            MuseAlertsScreen(
                onOpenSettings = { navController.navigate(AppDestination.Settings) { launchSingleTop = true } },
                onBack = { navController.popBackStack() },
            )
        }
        composable<AppDestination.Dot> {
            DotRecordsScreen(onBack = { navController.popBackStack() })
        }
        composable<AppDestination.Redmine> { backStackEntry ->
            val route = backStackEntry.toRoute<AppDestination.Redmine>()
            RedmineDetailScreen(
                initialIssueId = route.issueId,
                onOpenSettings = { navController.navigate(AppDestination.Settings) { launchSingleTop = true } },
                onBack = { navController.popBackStack() },
            )
        }
        composable<AppDestination.Reminders> {
            RemindersScreen(
                onOpenSettings = { navController.navigate(AppDestination.Settings) { launchSingleTop = true } },
                onBack = { navController.popBackStack() },
            )
        }
        composable<AppDestination.Settings> {
            SettingsScreen(onBack = { navController.popBackStack() })
        }
    }
}
