package com.personalcontrol.center.core.navigation

import androidx.activity.compose.BackHandler
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.runtime.SideEffect
import androidx.navigation.NavBackStackEntry
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.ui.graphics.graphicsLayer
import androidx.navigation.compose.currentBackStackEntryAsState
import com.personalcontrol.center.core.design.LocalReducedMotion
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import com.personalcontrol.center.feature.lumihome.LumiWallpaper
import androidx.compose.ui.unit.dp
import androidx.compose.animation.EnterTransition
import androidx.compose.animation.ExitTransition
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import com.personalcontrol.center.core.design.LocalAnimationsEnabled
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.personalcontrol.center.feature.lumihome.LumiHomeViewModel
import com.personalcontrol.center.feature.lumihome.LumiCenterPanel
import com.personalcontrol.center.feature.lumihome.LumiHomeScreen
import com.personalcontrol.center.feature.lumihome.LumiPrimaryPagerScreen
import com.personalcontrol.center.feature.lumihome.LumiStyledScreen
import com.personalcontrol.center.feature.lumihome.LumiModuleScreen
import com.personalcontrol.center.feature.lumihome.MuseScreenCardOverlay
import com.personalcontrol.center.feature.lumihome.resolvedTabs
import com.personalcontrol.center.feature.lumihome.LumiStartupDestination
import androidx.compose.ui.Modifier
import androidx.navigation.NavDestination.Companion.hasRoute
import androidx.navigation.NavHostController
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.toRoute
import com.personalcontrol.center.core.common.ServiceType
import com.personalcontrol.center.feature.codex.CodexDetailScreen
import com.personalcontrol.center.feature.dashboard.DashboardScreen
import com.personalcontrol.center.feature.deck.StreamDeckScreen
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
    homeIntentNonce: Int = 0,
    externalModuleRequest: Pair<String, Int>? = null,
    modifier: Modifier = Modifier,
) {
    val lumi: LumiHomeViewModel = hiltViewModel()
    var primaryPage by rememberSaveable { mutableIntStateOf(0) }
    var primaryPageNonce by rememberSaveable { mutableIntStateOf(0) }
    val animations = LocalAnimationsEnabled.current && !LocalReducedMotion.current
    val currentEntry by navController.currentBackStackEntryAsState()
    val lastEntry = remember { arrayOfNulls<NavBackStackEntry>(1) }
    val depthMotion = remember(currentEntry?.id) {
        val from = lastEntry[0]
        val to = currentEntry
        from != null && to != null && isLumi(from) && isLumi(to) &&
            (primaryIndex(from) == null || primaryIndex(to) == null)
    }
    SideEffect { lastEntry[0] = currentEntry }
    val wallpaperAlpha by animateFloatAsState(
        targetValue = if (currentEntry == null || currentEntry?.let(::isLumi) == true) 1f else 0f,
        animationSpec = tween(if (animations) 420 else 150, easing = LumiSpringCurve),
        label = "Lumi wallpaper visibility",
    )
    fun tabIndexFor(target: String): Int? {
        val tabs = lumi.config.value.resolvedTabs()
        val idx = if (target.startsWith("tab:")) {
            val id = target.removePrefix("tab:")
            tabs.indexOfFirst { it.id == id }
        } else {
            tabs.indexOfFirst { it.kind == target }
        }
        return idx.takeIf { it >= 0 }
    }
    fun goPrimaryTab(page: Int) {
        val maxIdx = (lumi.config.value.resolvedTabs().size - 1).coerceAtLeast(0)
        primaryPage = page.coerceIn(0, maxIdx)
        primaryPageNonce += 1
        if (navController.currentDestination?.hasRoute<AppDestination.LumiPanel>() == true) return
        if (!navController.popBackStack<AppDestination.LumiPanel>(inclusive = false)) {
            navController.navigate(AppDestination.LumiPanel) { launchSingleTop = true }
        }
    }
    fun goHome() = goPrimaryTab(tabIndexFor("inicio") ?: tabIndexFor("painel") ?: 0)
    fun goPanel() = goPrimaryTab(tabIndexFor("painel") ?: 0)
    fun goStartupDestination() {
        when (lumi.config.value.startupDestination) {
            LumiStartupDestination.LUMI_HOME -> goPanel()
            LumiStartupDestination.WORK -> {
                navController.navigate(AppDestination.Dashboard) {
                    popUpTo<AppDestination.LumiPanel> { inclusive = false }
                    launchSingleTop = true
                }
            }
        }
    }
    var startupHandled by rememberSaveable { androidx.compose.runtime.mutableStateOf(false) }
    LaunchedEffect(homeIntentNonce) {
        if (!startupHandled) {
            startupHandled = true
            goStartupDestination()
        } else if (homeIntentNonce > 0) {
            goStartupDestination()
        }
    }
    fun goModule(module: String) {
        if (module.startsWith("tab:")) {
            tabIndexFor(module)?.let { goPrimaryTab(it); return }
            goPanel()
            return
        }
        when (module) {
            "painel", "inicio", "timer", "musica" -> {
                val tabIdx = tabIndexFor(module)
                if (tabIdx != null) {
                    goPrimaryTab(tabIdx)
                    return
                }
                // Se a aba Timer/Música foi excluída, abre como tela avulsa via LumiModule!
                if (module == "painel" || module == "inicio") {
                    goPrimaryTab(0)
                    return
                }
            }
            "trabalho" -> {
                navController.navigate(AppDestination.Dashboard) { launchSingleTop = true }
                return
            }
            "redmine" -> {
                navController.navigate(AppDestination.Dashboard) { launchSingleTop = true }
                navController.navigate(AppDestination.Redmine(null)) { launchSingleTop = true }
                return
            }
        }
        val current = navController.currentBackStackEntry?.let {
            runCatching { it.toRoute<AppDestination.LumiModule>().module }.getOrNull()
        }
        val houseSections = setOf("casa", "automacoes", "cameras", "rotinas")
        navController.navigate(AppDestination.LumiModule(module)) {
            if (current?.substringBefore(':') in houseSections && module.substringBefore(':') in houseSections) {
                navController.currentDestination?.id?.let { id -> popUpTo(id) { inclusive = true } }
            }
            launchSingleTop = true
        }
    }
    LaunchedEffect(externalModuleRequest?.second) {
        val target = externalModuleRequest?.first ?: return@LaunchedEffect
        if (target == "stopwatch") {
            lumi.tools.showStopwatchMode()
            goModule("timer")
        } else {
            goModule(target)
        }
    }
    androidx.compose.runtime.CompositionLocalProvider(
        com.personalcontrol.center.core.design.LocalOpenLumiHome provides {
            goPanel()
        },
        com.personalcontrol.center.core.design.LocalMesaNavigate provides { destination ->
            val target: AppDestination = when (destination) {
                com.personalcontrol.center.core.design.MesaDestination.HOME -> AppDestination.Dashboard
                com.personalcontrol.center.core.design.MesaDestination.REDMINE -> AppDestination.Redmine(null)
                com.personalcontrol.center.core.design.MesaDestination.SETTINGS -> AppDestination.Settings
                com.personalcontrol.center.core.design.MesaDestination.DECK -> AppDestination.MesaPage("DECK")
                else -> AppDestination.MesaPage(destination.name)
            }
            if (destination == com.personalcontrol.center.core.design.MesaDestination.SPOTLIGHT) {
                navController.navigate(target) { launchSingleTop = true }
                        return@provides
            }
            navController.navigate(if (destination == com.personalcontrol.center.core.design.MesaDestination.REDMINE ||
                destination == com.personalcontrol.center.core.design.MesaDestination.SETTINGS) AppDestination.Dashboard else target) {
                popUpTo<AppDestination.LumiPanel> { inclusive = false }
                launchSingleTop = true
            }
            if (destination == com.personalcontrol.center.core.design.MesaDestination.REDMINE ||
                destination == com.personalcontrol.center.core.design.MesaDestination.SETTINGS) {
                navController.navigate(target) { launchSingleTop = true }
            }
            }
    ) {
    Box(Modifier.fillMaxSize()) {
    Box(Modifier.fillMaxSize().graphicsLayer { alpha = wallpaperAlpha }.clip(RoundedCornerShape(22.dp))) {
        LumiWallpaper(lumi)
        Box(Modifier.fillMaxSize().background(Color.Black.copy(alpha = .17f)))
    }
    NavHost(
        navController = navController,
        startDestination = AppDestination.LumiPanel,
        modifier = modifier,
        enterTransition = { lumiEnter(initialState, targetState, animations) },
        exitTransition = { lumiExit(initialState, targetState, animations) },
        popEnterTransition = { lumiEnter(initialState, targetState, animations) },
        popExitTransition = { lumiExit(initialState, targetState, animations) },
    ) {
        composable<AppDestination.LumiPanel> {
            BackHandler(enabled = true) { /* Mantém o painel aberto como tela inicial. */ }
            LumiMotionLayer(depth = depthMotion, motion = animations) {
                LumiStyledScreen(lumi) {
                    LumiPrimaryPagerScreen(
                        vm = lumi,
                        targetPage = primaryPage,
                        pageRequestNonce = primaryPageNonce,
                        onPageSettled = { primaryPage = it },
                        onModule = ::goModule,
                        onWork = { navController.navigate(AppDestination.Dashboard) { launchSingleTop = true } },
                    )
                }
            }
        }
        composable<AppDestination.LumiHome> {
            LumiMotionLayer(depth = depthMotion, motion = animations) {
                LumiStyledScreen(lumi) { LumiHomeScreen(lumi, onModule = ::goModule, onWork = {
                    navController.navigate(AppDestination.Dashboard) { launchSingleTop = true }
                }) }
            }
        }
        composable<AppDestination.LumiModule> { entry ->
            val route = entry.toRoute<AppDestination.LumiModule>()
            LumiMotionLayer(depth = depthMotion, motion = animations) {
            LumiStyledScreen(lumi) { LumiModuleScreen(
                module = route.module, viewModel = lumi,
                onHome = ::goHome, onModule = ::goModule,
                onBack = { if (!navController.popBackStack()) goHome() },
                onAppSettings = { navController.navigate(AppDestination.Settings) { launchSingleTop = true } },
            ) }
            }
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
        composable<AppDestination.MesaPage> { entry ->
            val destination = runCatching {
                com.personalcontrol.center.core.design.MesaDestination.valueOf(entry.toRoute<AppDestination.MesaPage>().destination)
            }.getOrDefault(com.personalcontrol.center.core.design.MesaDestination.HOME)
            DashboardScreen(
                initialMesaDestination = destination,
                onDismissSpotlightPage = {
                    if (navController.currentBackStackEntry?.id == entry.id) navController.popBackStack()
                },
                onOpenCodex = { navController.navigate(AppDestination.Codex) { launchSingleTop = true } },
                onOpenSpotify = { navController.navigate(AppDestination.Spotify) { launchSingleTop = true } },
                onOpenMuse = { navController.navigate(AppDestination.Muse) { launchSingleTop = true } },
                onOpenDot = { navController.navigate(AppDestination.Dot) { launchSingleTop = true } },
                onOpenRedmine = { navController.navigate(AppDestination.Redmine(it)) { launchSingleTop = true } },
                onOpenReminders = { navController.navigate(AppDestination.Reminders) { launchSingleTop = true } },
                onOpenWidgets = { navController.navigate(AppDestination.Widgets) { launchSingleTop = true } },
                onOpenSettings = { navController.navigate(AppDestination.Settings) { launchSingleTop = true } },
            )
        }
        composable<AppDestination.StreamDeck> {
            androidx.compose.runtime.LaunchedEffect(Unit) {
                navController.navigate(AppDestination.MesaPage("DECK")) {
                    popUpTo<AppDestination.StreamDeck> { inclusive = true }
                }
            }
        }
        composable<AppDestination.Widgets> {
            com.personalcontrol.center.core.design.MesaAuxiliaryFrame {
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
        }
        composable<AppDestination.Codex> {
            com.personalcontrol.center.core.design.MesaAuxiliaryFrame {
                CodexDetailScreen(onBack = { navController.popBackStack() })
            }
        }
        composable<AppDestination.Spotify> {
            SpotifyDetailScreen(onBack = { navController.popBackStack() })
        }
        composable<AppDestination.Muse> {
            com.personalcontrol.center.core.design.MesaAuxiliaryFrame {
            MuseAlertsScreen(
                onOpenSettings = { navController.navigate(AppDestination.Settings) { launchSingleTop = true } },
                onBack = { navController.popBackStack() },
            )
            }
        }
        composable<AppDestination.Dot> {
            com.personalcontrol.center.core.design.MesaAuxiliaryFrame {
                DotRecordsScreen(onBack = { navController.popBackStack() })
            }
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
    val museState by lumi.museGadget.state.collectAsStateWithLifecycle()
    museState.activeCard?.takeIf { !it.fullscreen }?.let { card ->
        MuseScreenCardOverlay(
            card = card,
            onButton = { id, label -> lumi.museGadget.pressCardButton(id, label) },
            onDismiss = { lumi.museGadget.dismissCard() },
        )
    }
    }
    }
}
