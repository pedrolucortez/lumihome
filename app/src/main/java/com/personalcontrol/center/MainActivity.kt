package com.personalcontrol.center

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.os.BatteryManager
import android.os.Bundle
import android.os.SystemClock
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.setValue
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import com.personalcontrol.center.data.repository.DashboardRepository
import com.personalcontrol.center.domain.model.DashboardSnapshot
import com.personalcontrol.center.integrations.weather.OpenMeteoWeatherClient
import com.personalcontrol.center.integrations.spotify.SpotifyLocalMediaBridge
import com.personalcontrol.center.integrations.spotify.SpotifyControlAction
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.lifecycleScope
import androidx.lifecycle.repeatOnLifecycle
import androidx.navigation.compose.rememberNavController
import com.personalcontrol.center.core.common.AppLogger
import com.personalcontrol.center.core.common.DevicePowerController
import com.personalcontrol.center.core.common.HomeLauncherHelper
import com.personalcontrol.center.core.common.IdleModeController
import com.personalcontrol.center.core.common.ServiceType
import com.personalcontrol.center.core.datastore.UserPreferences
import com.personalcontrol.center.core.datastore.UserPreferencesDataStore
import com.personalcontrol.center.core.design.LocalRestWallpaper
import com.personalcontrol.center.core.design.rememberRestWallpaper
import com.personalcontrol.center.core.design.IdleStandbyOverlay
import com.personalcontrol.center.core.design.OledBurnInContainer
import com.personalcontrol.center.core.design.PersonalControlTheme
import com.personalcontrol.center.core.design.StandByColors
import com.personalcontrol.center.core.navigation.AppNavHost
import com.personalcontrol.center.core.security.OAuthCallbackManager
import com.personalcontrol.center.core.synchronization.IntegrationSyncEngine
import com.personalcontrol.center.feature.lumihome.SmartThingsClimateRepository
import com.personalcontrol.center.integrations.calendar.GoogleCalendarApiClient
import com.personalcontrol.center.integrations.reminders.MicrosoftTodoApiClient
import com.personalcontrol.center.integrations.spotify.SpotifyApiClient
import dagger.hilt.android.AndroidEntryPoint
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import java.time.LocalTime
import javax.inject.Inject

@AndroidEntryPoint
class MainActivity : ComponentActivity() {

    @Inject lateinit var preferencesDataStore: UserPreferencesDataStore
    @Inject lateinit var logger: AppLogger
    @Inject lateinit var syncEngine: IntegrationSyncEngine
    @Inject lateinit var oauthManager: OAuthCallbackManager
    @Inject lateinit var spotifyClient: SpotifyApiClient
    @Inject lateinit var calendarClient: GoogleCalendarApiClient
    @Inject lateinit var microsoftTodoClient: MicrosoftTodoApiClient
    @Inject lateinit var smartThingsRepository: SmartThingsClimateRepository
    @Inject lateinit var idleModeController: IdleModeController
    @Inject lateinit var dashboardRepository: DashboardRepository
    @Inject lateinit var weatherClient: OpenMeteoWeatherClient
    @Inject lateinit var spotifyLocalBridge: SpotifyLocalMediaBridge

    private val batteryPctState = mutableIntStateOf(-1)
    private val windowFocusNonce = mutableIntStateOf(0)
    private val homeIntentNonce = mutableIntStateOf(0)
    private var batteryReceiverRegistered = false

    private val batteryReceiver = object : BroadcastReceiver() {
        override fun onReceive(context: Context?, intent: Intent?) {
            handleBatteryIntent(intent)
        }
    }

    override fun onUserInteraction() {
        super.onUserInteraction()
        if (!idleModeController.isIdleLocked.value) {
            idleModeController.recordInteraction()
        }
    }

    override fun onResume() {
        super.onResume()
        windowFocusNonce.intValue += 1
        if (!idleModeController.isIdleLocked.value) {
            idleModeController.recordInteraction()
        }
    }

    override fun onWindowFocusChanged(hasFocus: Boolean) {
        super.onWindowFocusChanged(hasFocus)
        if (hasFocus) {
            windowFocusNonce.intValue += 1
        }
    }

    override fun onStart() {
        super.onStart()
        val filter = IntentFilter(Intent.ACTION_BATTERY_CHANGED)
        val sticky = runCatching { registerReceiver(batteryReceiver, filter) }.getOrNull()
        batteryReceiverRegistered = true
        handleBatteryIntent(sticky)
    }

    override fun onStop() {
        if (batteryReceiverRegistered) {
            runCatching { unregisterReceiver(batteryReceiver) }
            batteryReceiverRegistered = false
        }
        super.onStop()
    }

    private fun handleBatteryIntent(intent: Intent?) {
        if (intent == null) return
        val status = intent.getIntExtra(BatteryManager.EXTRA_STATUS, -1)
        val plugged = intent.getIntExtra(BatteryManager.EXTRA_PLUGGED, 0)
        val isCharging = plugged != 0 ||
            status == BatteryManager.BATTERY_STATUS_CHARGING ||
            status == BatteryManager.BATTERY_STATUS_FULL
        idleModeController.updateChargingState(isCharging)

        val level = intent.getIntExtra(BatteryManager.EXTRA_LEVEL, -1)
        val scale = intent.getIntExtra(BatteryManager.EXTRA_SCALE, -1)
        if (level >= 0 && scale > 0) {
            batteryPctState.intValue = ((level * 100f) / scale.toFloat()).toInt().coerceIn(0, 100)
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        enableEdgeToEdge()
        super.onCreate(savedInstanceState)

        handleOAuthIntent(intent)

        lifecycleScope.launch(Dispatchers.IO) {
            repeatOnLifecycle(Lifecycle.State.STARTED) {
                syncEngine.runForegroundPollingLoop()
            }
        }

        setContent {
            val prefs by preferencesDataStore.preferences.collectAsStateWithLifecycle(
                initialValue = UserPreferences(),
            )
            val isIdleLocked by idleModeController.isIdleLocked.collectAsStateWithLifecycle()
            val isCharging by idleModeController.isCharging.collectAsStateWithLifecycle()
            val allowScreenOffOnBattery by idleModeController.allowScreenOffOnBattery.collectAsStateWithLifecycle()
            val batteryPct = batteryPctState.intValue
            val restSnapshot by produceState<DashboardSnapshot?>(null, isIdleLocked) {
                if (isIdleLocked) {
                    dashboardRepository.observeDashboard().collect { value = it }
                }
            }
            val weather by weatherClient.state.collectAsStateWithLifecycle()
            val restLastTouch = remember { mutableLongStateOf(SystemClock.elapsedRealtime()) }
            val restDimStage = remember { mutableIntStateOf(0) }
            LaunchedEffect(isIdleLocked, prefs.oledBurnInProtection) {
                restDimStage.intValue = 0
                if (!isIdleLocked || !prefs.oledBurnInProtection) return@LaunchedEffect
                restLastTouch.longValue = SystemClock.elapsedRealtime()
                while (true) {
                    delay(15_000L)
                    val inactiveMs = SystemClock.elapsedRealtime() - restLastTouch.longValue
                    restDimStage.intValue = when {
                        inactiveMs >= 600_000L -> 3
                        inactiveMs >= 300_000L -> 2
                        inactiveMs >= 120_000L -> 1
                        else -> 0
                    }
                }
            }
            val restBrightness = when (if (prefs.oledBurnInProtection) restDimStage.intValue else 0) {
                1 -> 0.12f
                2 -> 0.06f
                3 -> 0.03f
                else -> 0.35f
            }
            val currentHour = remember { mutableIntStateOf(LocalTime.now().hour) }

            LaunchedEffect(prefs.idleTimeout) {
                while (true) {
                    currentHour.intValue = LocalTime.now().hour
                    idleModeController.checkIdleTimeout(
                        idleTimeoutMs = prefs.idleTimeout.durationMs,
                        batteryScreenOffMs = IdleModeController.BATTERY_SCREEN_OFF_MS,
                    )
                    delay(1_000L)
                }
            }

            LaunchedEffect(
                prefs.standByModeEnabled,
                prefs.ecoModeEnabled,
                prefs.brightnessMode,
                prefs.manualBrightness,
                prefs.nightBrightness,
                prefs.autoNightDimEnabled,
                prefs.lockLandscapeInStandBy,
                isIdleLocked,
                allowScreenOffOnBattery,
                restBrightness,
                prefs.oledBurnInProtection,
                currentHour.intValue,
                windowFocusNonce.intValue,
            ) {
                DevicePowerController.applyWindowPreferences(
                    activity = this@MainActivity,
                    preferences = prefs,
                    isIdleLocked = isIdleLocked,
                    allowScreenOffOnBattery = allowScreenOffOnBattery,
                    currentHour = currentHour.intValue,
                    idleBrightness = restBrightness,
                )
            }

            val panelScale by animateFloatAsState(
                targetValue = if (isIdleLocked) 0.96f else 1f,
                animationSpec = tween(durationMillis = 420, easing = FastOutSlowInEasing),
                label = "panelWakeScale",
            )
            val panelAlpha by animateFloatAsState(
                targetValue = if (isIdleLocked) 0.65f else 1f,
                animationSpec = tween(durationMillis = 420, easing = FastOutSlowInEasing),
                label = "panelWakeAlpha",
            )
            val animatingWake = isIdleLocked || panelScale != 1f || panelAlpha != 1f

            val restWallpaper = rememberRestWallpaper(prefs)
            CompositionLocalProvider(LocalRestWallpaper provides restWallpaper) {
            PersonalControlTheme(
                themeStyle = prefs.themeStyle,
                mesaAccent = prefs.mesaAccent,
                mesaWallpaper = prefs.mesaWallpaper,
                animationsEnabled = prefs.animationsEnabled && !prefs.ecoModeEnabled,
                uiScale = prefs.uiScale,
                oledProtectionEnabled = prefs.oledBurnInProtection,
            ) {
                val navController = rememberNavController()
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(Color.Black),
                ) {
                    OledBurnInContainer(
                        enabled = prefs.oledBurnInProtection && prefs.standByModeEnabled && !isIdleLocked,
                        modifier = Modifier
                            .fillMaxSize()
                            .background(StandByColors.BgPrimary)
                            .then(
                                if (animatingWake) {
                                    Modifier.graphicsLayer {
                                        scaleX = panelScale
                                        scaleY = panelScale
                                        alpha = panelAlpha
                                    }
                                } else {
                                    Modifier
                                },
                            )
                            .padding(horizontal = 8.dp, vertical = 6.dp),
                    ) {
                        AppNavHost(
                            navController = navController,
                            homeIntentNonce = homeIntentNonce.intValue,
                            modifier = Modifier.fillMaxSize(),
                        )
                    }

                    IdleStandbyOverlay(
                        visible = isIdleLocked,
                        background = restWallpaper,
                        displayMode = prefs.restDisplayMode,
                        timeSize = prefs.restTimeSize,
                        onDisplayModeChange = { mode ->
                            lifecycleScope.launch { preferencesDataStore.setRestDisplayMode(mode) }
                        },
                        protectOled = prefs.oledBurnInProtection,
                        onInteraction = {
                            restLastTouch.longValue = SystemClock.elapsedRealtime()
                            restDimStage.intValue = 0
                        },
                        isCharging = isCharging,
                        batteryPct = batteryPct,
                        weather = weather,
                        playback = restSnapshot?.spotify,
                        events = restSnapshot?.calendarEvents.orEmpty(),
                        onSpotifyControl = { command ->
                            val action = when (command) {
                                "pausar" -> SpotifyControlAction.PAUSE
                                "faixa anterior" -> SpotifyControlAction.PREVIOUS
                                "próxima faixa" -> SpotifyControlAction.NEXT
                                else -> SpotifyControlAction.PLAY
                            }
                            lifecycleScope.launch(Dispatchers.IO) {
                                val local = spotifyLocalBridge.controlLocal(action)
                                if (local.isFailure && spotifyClient.isConfigured()) spotifyClient.sendControl(action)
                            }
                        },
                        onWake = {
                            if (idleModeController.wakeUp()) {
                                lifecycleScope.launch(Dispatchers.IO) {
                                    syncEngine.syncAllConnected()
                                }
                            }
                        },
                        modifier = Modifier.fillMaxSize(),
                    )
                }
            }
            }
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        if (HomeLauncherHelper.isHomeIntent(intent)) {
            idleModeController.wakeUp()
            homeIntentNonce.intValue += 1
            windowFocusNonce.intValue += 1
        }
        handleOAuthIntent(intent)
    }

    private fun handleOAuthIntent(intent: Intent?) {
        val uri = intent?.data ?: return
        if (uri.scheme != "personalcontrol" || uri.host != "callback") return
        val code = uri.getQueryParameter("code") ?: run {
            logger.warn("OAuth", "Callback sem código de autorização (${uri.path})")
            return
        }
        val state = uri.getQueryParameter("state")
        val session = oauthManager.consumeSession(state) ?: run {
            logger.warn("OAuth", "Sessão PKCE expirada ou inválida (${uri.path})")
            return
        }
        oauthManager.onCallbackUri(uri)
        lifecycleScope.launch(Dispatchers.IO) {
            when (session.provider) {
                "spotify" -> spotifyClient.exchangeCode(code, session)
                    .onSuccess {
                        logger.info("Spotify", "Autenticado via OAuth PKCE")
                        syncEngine.testConnection(ServiceType.SPOTIFY)
                        syncEngine.syncService(ServiceType.SPOTIFY)
                    }
                    .onFailure { logger.error("Spotify", "Erro OAuth PKCE", it) }
                "google" -> calendarClient.exchangeCode(code, session)
                    .onSuccess {
                        logger.info("Agenda", "Google Calendar autenticado via OAuth PKCE")
                        syncEngine.testConnection(ServiceType.CALENDAR)
                        syncEngine.syncService(ServiceType.CALENDAR)
                    }
                    .onFailure { logger.error("Agenda", "Erro OAuth PKCE", it) }
                "microsoft" -> microsoftTodoClient.exchangeCode(code, session)
                    .onSuccess {
                        logger.info("Lembretes", "Microsoft To Do autenticado via OAuth PKCE")
                        syncEngine.testConnection(ServiceType.REMINDERS)
                        syncEngine.syncService(ServiceType.REMINDERS)
                    }
                    .onFailure { logger.error("Lembretes", "Erro OAuth PKCE", it) }
                "smartthings" -> smartThingsRepository.completeOAuthCallback(code, state)
                    .onSuccess {
                        logger.info("SmartThings", "Autenticado via OAuth 2.0 com renovação automática")
                    }
                    .onFailure { logger.error("SmartThings", "Erro OAuth 2.0", it) }
            }
        }
    }
}
