package com.personalcontrol.center.core.navigation

import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import com.personalcontrol.center.feature.lumihome.LumiHomeViewModel
import com.personalcontrol.center.feature.lumihome.LumiHomeScreen
import com.personalcontrol.center.feature.lumihome.LumiModuleScreen
import com.personalcontrol.center.feature.lumihome.LumiDrawer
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
    val lumi: LumiHomeViewModel = hiltViewModel()
    var drawerOpen by remember { mutableStateOf(false) }
    val density = LocalDensity.current
    val edge = with(density) { 48.dp.toPx() }
    val swipe = with(density) { 72.dp.toPx() }
    fun goHome() {
        navController.navigate(AppDestination.LumiHome) {
            popUpTo<AppDestination.LumiHome> { inclusive = false }
            launchSingleTop = true
        }
        drawerOpen = false
    }
    fun goModule(module: String) {
        navController.navigate(AppDestination.LumiModule(module)) {
            popUpTo<AppDestination.LumiHome> { inclusive = false }
            launchSingleTop = true
        }
        drawerOpen = false
    }
    Box(Modifier.fillMaxSize().pointerInput(drawerOpen, edge, swipe) {
        if (drawerOpen) return@pointerInput
        awaitEachGesture {
            val down = awaitFirstDown(requireUnconsumed = false, pass = PointerEventPass.Initial)
            if (down.position.x > edge) return@awaitEachGesture
            val start = down.position
            while (true) {
                val event = awaitPointerEvent(PointerEventPass.Initial)
                val change = event.changes.firstOrNull { it.id == down.id } ?: break
                val delta = change.position - start
                if (delta.x > swipe && kotlin.math.abs(delta.y) < delta.x * 0.6f) {
                    drawerOpen = true
                    break
                }
                if (!change.pressed) break
            }
        }
    }) {
    NavHost(
        navController = navController,
        startDestination = AppDestination.LumiHome,
        modifier = modifier,
    ) {
        composable<AppDestination.LumiHome> {
            LumiHomeScreen(lumi, onMenu = { drawerOpen = true }, onModule = ::goModule)
        }
        composable<AppDestination.LumiModule> { entry ->
            val route = entry.toRoute<AppDestination.LumiModule>()
            LumiModuleScreen(
                module = route.module, viewModel = lumi, onMenu = { drawerOpen = true },
                onHome = ::goHome, onModule = ::goModule,
                onAppSettings = { navController.navigate(AppDestination.Settings) { launchSingleTop = true } },
                onPanel = {
                    navController.navigate(AppDestination.Dashboard) { launchSingleTop = true }
                    drawerOpen = false
                },
                onRedmine = { navController.navigate(AppDestination.Redmine(null)) { launchSingleTop = true } },
            )
        }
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
    LumiDrawer(
        open = drawerOpen,
        onClose = { drawerOpen = false },
        onHome = ::goHome,
        onModule = ::goModule,
        onPanel = {
            navController.navigate(AppDestination.Dashboard) { launchSingleTop = true }
            drawerOpen = false
        },
    )
    }
}
