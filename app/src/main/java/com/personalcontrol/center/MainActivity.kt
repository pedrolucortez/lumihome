package com.personalcontrol.center

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.graphics.BitmapFactory
import android.os.BatteryManager
import android.os.Bundle
import android.os.SystemClock
import android.util.Base64
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.ui.draw.clip
import androidx.compose.ui.unit.sp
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
import com.personalcontrol.center.integrations.spotify.SpotifyLyricsClient
import com.personalcontrol.center.integrations.spotify.SpotifyControlAction
import com.personalcontrol.center.integrations.spotify.TrackLyricsState
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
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
import com.personalcontrol.center.core.datastore.BrightnessMode
import com.personalcontrol.center.core.datastore.RestDisplayMode
import com.personalcontrol.center.core.datastore.UserPreferences
import com.personalcontrol.center.core.datastore.UserPreferencesDataStore
import com.personalcontrol.center.core.design.LocalRestWallpaper
import com.personalcontrol.center.core.design.RestQuickDevice
import com.personalcontrol.center.core.design.rememberRestWallpaper
import com.personalcontrol.center.core.design.IdleStandbyOverlay
import com.personalcontrol.center.core.design.OledBurnInContainer
import com.personalcontrol.center.core.design.PersonalControlTheme
import com.personalcontrol.center.core.design.StandByColors
import com.personalcontrol.center.core.navigation.AppDestination
import com.personalcontrol.center.core.navigation.AppNavHost
import com.personalcontrol.center.core.security.OAuthCallbackManager
import com.personalcontrol.center.core.synchronization.IntegrationSyncEngine
import com.personalcontrol.center.feature.lumihome.LumiHomeRepository
import com.personalcontrol.center.feature.lumihome.SmartThingsClimateRepository
import com.personalcontrol.center.feature.lumihome.climateOn
import com.personalcontrol.center.integrations.calendar.GoogleCalendarApiClient
import com.personalcontrol.center.integrations.muse.gadget.MuseGadgetManager
import com.personalcontrol.center.integrations.reminders.MicrosoftTodoApiClient
import com.personalcontrol.center.integrations.spotify.SpotifyApiClient
import dagger.hilt.android.AndroidEntryPoint
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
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
    @Inject lateinit var lumiHomeRepository: LumiHomeRepository
    @Inject lateinit var smartThingsRepository: SmartThingsClimateRepository
    @Inject lateinit var idleModeController: IdleModeController
    @Inject lateinit var dashboardRepository: DashboardRepository
    @Inject lateinit var weatherClient: OpenMeteoWeatherClient
    @Inject lateinit var spotifyLocalBridge: SpotifyLocalMediaBridge
    @Inject lateinit var spotifyLyricsClient: SpotifyLyricsClient
    @Inject lateinit var museGadgetManager: MuseGadgetManager
    @Inject lateinit var brazilRadioPlayer: com.personalcontrol.center.core.common.BrazilRadioPlayer
    @Inject lateinit var appUpdateManager: com.personalcontrol.center.core.update.AppUpdateManager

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
            status == BatteryManager.BATTERY_STATUS_CHARGING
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
            val homeState by lumiHomeRepository.state.collectAsStateWithLifecycle()
            val stState by smartThingsRepository.state.collectAsStateWithLifecycle()
            val allRestEntities = remember(homeState.entities, stState.entities) {
                homeState.entities + stState.entities
            }
            val quickDevices = remember(allRestEntities) {
                val lights = allRestEntities
                    .filter { it.domain in setOf("light", "switch") && it.available }
                    .sortedWith(compareByDescending<com.personalcontrol.center.feature.lumihome.HomeEntity> { it.on }.thenBy { it.name })
                    .take(2)
                val climates = allRestEntities
                    .filter { it.domain == "climate" && it.available }
                    .sortedWith(compareByDescending<com.personalcontrol.center.feature.lumihome.HomeEntity> { it.climateOn }.thenBy { it.name })
                    .take(2)
                (lights + climates).map { entity ->
                    RestQuickDevice(
                        id = entity.id,
                        name = entity.name,
                        domain = entity.domain,
                        isOn = if (entity.domain == "climate") entity.climateOn else entity.on,
                        available = entity.available,
                    )
                }
            }
            val restProfilePhoto by produceState<ImageBitmap?>(initialValue = null, isIdleLocked) {
                value = withContext(Dispatchers.IO) {
                    val b64 = getSharedPreferences("lumi_home_ui", Context.MODE_PRIVATE)
                        .getString("profile_avatar_b64", null)
                        ?.takeIf { it.isNotBlank() }
                    b64?.let { encoded ->
                        runCatching {
                            val bytes = Base64.decode(encoded, Base64.DEFAULT)
                            BitmapFactory.decodeByteArray(bytes, 0, bytes.size)?.asImageBitmap()
                        }.getOrNull()
                    }
                }
            }
            val restLastTouch = remember { mutableLongStateOf(SystemClock.elapsedRealtime()) }
            val restDimStage = remember { mutableIntStateOf(0) }
            val restBrightnessOverride = remember { androidx.compose.runtime.mutableStateOf<Float?>(null) }
            LaunchedEffect(isIdleLocked, prefs.oledBurnInProtection) {
                restDimStage.intValue = 0
                if (!isIdleLocked) restBrightnessOverride.value = null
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
            val restBrightness = restBrightnessOverride.value
                ?: if (prefs.autoNightDimEnabled) prefs.nightBrightness
                else when (if (prefs.oledBurnInProtection) restDimStage.intValue else 0) {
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
                prefs.lockLandscapeInStandBy,
                isCharging,
                allowScreenOffOnBattery,
                windowFocusNonce.intValue,
            ) {
                DevicePowerController.applyWindowChrome(
                    activity = this@MainActivity,
                    preferences = prefs,
                    allowScreenOffOnBattery = allowScreenOffOnBattery,
                    isCharging = isCharging,
                )
            }

            val hasManualRestBrightness = restBrightnessOverride.value != null
            LaunchedEffect(
                prefs.brightnessMode,
                prefs.manualBrightness,
                prefs.nightBrightness,
                prefs.autoNightDimEnabled,
                isIdleLocked,
                restBrightness,
                hasManualRestBrightness,
                currentHour.intValue,
            ) {
                val targetBrightness = DevicePowerController.resolveTargetBrightness(
                    preferences = prefs,
                    isIdleLocked = isIdleLocked,
                    currentHour = currentHour.intValue,
                    idleBrightness = restBrightness,
                    hasManualIdleOverride = hasManualRestBrightness,
                )
                DevicePowerController.applyWindowBrightness(this@MainActivity, targetBrightness)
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
            val museState by museGadgetManager.state.collectAsStateWithLifecycle()
            val restRadioState by brazilRadioPlayer.state.collectAsStateWithLifecycle()
            val updateState by appUpdateManager.state.collectAsStateWithLifecycle()
            LaunchedEffect(isIdleLocked, prefs.restDisplayMode) {
                museGadgetManager.updateStandbyState(isIdleLocked, prefs.restDisplayMode.name.lowercase())
            }
            val restTrack = restSnapshot?.spotify
            val restLyricsKey = restTrack?.let { "${it.trackName}|${it.artistName}|${it.albumName}|${it.durationMs}" }.orEmpty()
            val restLyricsState by produceState<TrackLyricsState>(
                initialValue = TrackLyricsState.Idle,
                isIdleLocked,
                prefs.restDisplayMode,
                prefs.restMusicLyricsEnabled,
                restLyricsKey,
            ) {
                val track = restTrack
                if (
                    isIdleLocked &&
                    prefs.restDisplayMode == RestDisplayMode.MUSIC &&
                    prefs.restMusicLyricsEnabled &&
                    track != null &&
                    track.trackName.isNotBlank()
                ) {
                    value = TrackLyricsState.Loading
                    value = spotifyLyricsClient.fetchLyrics(
                        trackName = track.trackName,
                        artistName = track.artistName,
                        albumName = track.albumName,
                        durationMs = track.durationMs,
                    )
                } else {
                    value = TrackLyricsState.Idle
                }
            }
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
                val museNavRequest = remember { androidx.compose.runtime.mutableStateOf<Pair<String, Int>?>(null) }
                LaunchedEffect(Unit) {
                    var nonce = 0
                    museGadgetManager.navigationEvents.collect { target ->
                        if (idleModeController.wakeUp()) {
                            lifecycleScope.launch(Dispatchers.IO) { syncEngine.syncAllConnected() }
                        }
                        nonce += 1
                        museNavRequest.value = target to nonce
                    }
                }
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
                            externalModuleRequest = museNavRequest.value,
                            modifier = Modifier.fillMaxSize(),
                        )
                    }

                    IdleStandbyOverlay(
                        visible = isIdleLocked,
                        background = restWallpaper,
                        displayMode = prefs.restDisplayMode,
                        clockStyle = prefs.restClockStyle,
                        analogClockColor = prefs.restAnalogClockColor,
                        clockFont = prefs.restClockFont,
                        clockScale = prefs.restClockScale,
                        clockWeight = prefs.restClockWeight,
                        onClockStyleChange = { style ->
                            lifecycleScope.launch { preferencesDataStore.setRestClockStyle(style) }
                        },
                        onAnalogClockColorChange = { color ->
                            lifecycleScope.launch { preferencesDataStore.setRestAnalogClockColor(color) }
                        },
                        onClockFontChange = { font ->
                            lifecycleScope.launch { preferencesDataStore.setRestClockFont(font) }
                        },
                        onClockScaleChange = { scale ->
                            lifecycleScope.launch { preferencesDataStore.setRestClockScale(scale) }
                        },
                        onClockWeightChange = { weight ->
                            lifecycleScope.launch { preferencesDataStore.setRestClockWeight(weight) }
                        },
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
                        radioState = restRadioState,
                        onRadioToggle = { brazilRadioPlayer.togglePlayPause() },
                        onRadioPrevious = { brazilRadioPlayer.previousStation() },
                        onRadioNext = { brazilRadioPlayer.nextStation() },
                        lyricsEnabled = prefs.restMusicLyricsEnabled,
                        lyricsState = restLyricsState,
                        onToggleLyrics = { enabled ->
                            lifecycleScope.launch {
                                preferencesDataStore.setRestMusicLyricsEnabled(enabled)
                            }
                        },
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
                        onSpotifySeek = { positionMs ->
                            lifecycleScope.launch(Dispatchers.IO) {
                                val local = spotifyLocalBridge.seekTo(positionMs)
                                if (local.isFailure && spotifyClient.isConfigured()) {
                                    spotifyClient.seekTo(positionMs)
                                }
                            }
                        },
                        onOpenSpotifyApp = { spotifyLocalBridge.openSpotifyApp() },
                        onWake = {
                            if (idleModeController.wakeUp()) {
                                lifecycleScope.launch(Dispatchers.IO) {
                                    syncEngine.syncAllConnected()
                                }
                            }
                        },
                        profilePhoto = restProfilePhoto,
                        museState = museState,
                        onMuseCardButton = { id, label -> museGadgetManager.pressCardButton(id, label) },
                        onMuseDismissCard = { museGadgetManager.dismissCard() },
                        onMuseDismissReplyCard = { museGadgetManager.dismissReplyCard() },
                        onSendMuseMessage = { text -> museGadgetManager.sendChat(text) },
                        onSendMuseVoice = { wav, durationMs -> museGadgetManager.sendVoiceNote(wav, durationMs) },
                        onOpenMuseChat = {
                            if (idleModeController.wakeUp()) {
                                lifecycleScope.launch(Dispatchers.IO) { syncEngine.syncAllConnected() }
                            }
                            navController.navigate(AppDestination.LumiModule("muse")) { launchSingleTop = true }
                        },
                        quickDevices = quickDevices,
                        brightness = restBrightnessOverride.value ?: prefs.manualBrightness,
                        nightModeEnabled = prefs.autoNightDimEnabled,
                        onSelectBackground = { bg ->
                            lifecycleScope.launch { preferencesDataStore.setRestBackground(bg) }
                        },
                        onToggleDevice = { quick ->
                            val entity = allRestEntities.firstOrNull { it.id == quick.id }
                            if (entity != null) {
                                val targetService = if (quick.isOn) "turn_off" else "turn_on"
                                lifecycleScope.launch(Dispatchers.IO) {
                                    if (stState.entities.any { it.id == entity.id }) {
                                        smartThingsRepository.command(entity, targetService, kotlinx.serialization.json.JsonObject(emptyMap()))
                                    } else {
                                        lumiHomeRepository.service(entity.domain, targetService, listOf(entity.id))
                                    }
                                }
                            }
                        },
                        onBrightnessPreview = { value ->
                            val clamped = value.coerceIn(0.05f, 1f)
                            restBrightnessOverride.value = clamped
                            restLastTouch.longValue = SystemClock.elapsedRealtime()
                            restDimStage.intValue = 0
                            DevicePowerController.applyWindowBrightness(this@MainActivity, clamped)
                        },
                        onBrightnessCommit = { value ->
                            val clamped = value.coerceIn(0.05f, 1f)
                            restBrightnessOverride.value = clamped
                            restLastTouch.longValue = SystemClock.elapsedRealtime()
                            restDimStage.intValue = 0
                            lifecycleScope.launch {
                                preferencesDataStore.setManualBrightnessWithMode(clamped)
                            }
                        },
                        onNightModeToggle = { enabled ->
                            restBrightnessOverride.value = null
                            lifecycleScope.launch {
                                preferencesDataStore.setAutoNightDim(enabled)
                            }
                        },
                        onNavigateModule = { module ->
                            if (idleModeController.wakeUp()) {
                                lifecycleScope.launch(Dispatchers.IO) { syncEngine.syncAllConnected() }
                            }
                            when (module) {
                                "painel" -> navController.navigate(AppDestination.LumiPanel) { launchSingleTop = true }
                                else -> navController.navigate(AppDestination.LumiModule(module)) { launchSingleTop = true }
                            }
                        },
                        modifier = Modifier.fillMaxSize(),
                    )

                    if (!isIdleLocked && updateState.showBanner) {
                        val rel = updateState.availableRelease
                        val bannerText = when (updateState.status) {
                            com.personalcontrol.center.core.update.AppUpdateStatus.DOWNLOADING ->
                                "Baixando v${rel?.versionName.orEmpty()} (${(updateState.downloadProgress * 100).toInt()}%)…"
                            com.personalcontrol.center.core.update.AppUpdateStatus.VERIFYING ->
                                "Verificando atualização…"
                            com.personalcontrol.center.core.update.AppUpdateStatus.NEEDS_PERMISSION ->
                                "Permita instalar atualizações para concluir v${rel?.versionName.orEmpty()}"
                            com.personalcontrol.center.core.update.AppUpdateStatus.READY_TO_INSTALL ->
                                "Atualização v${rel?.versionName.orEmpty()} pronta para instalar"
                            else -> "Nova versão v${rel?.versionName.orEmpty()} disponível"
                        }
                        val actionLabel = when (updateState.status) {
                            com.personalcontrol.center.core.update.AppUpdateStatus.NEEDS_PERMISSION -> "Permitir"
                            com.personalcontrol.center.core.update.AppUpdateStatus.AVAILABLE,
                            com.personalcontrol.center.core.update.AppUpdateStatus.READY_TO_INSTALL -> "Instalar"
                            else -> null
                        }
                        androidx.compose.foundation.layout.Row(
                            modifier = Modifier
                                .align(androidx.compose.ui.Alignment.TopCenter)
                                .padding(top = 12.dp, start = 16.dp, end = 16.dp)
                                .clip(androidx.compose.foundation.shape.RoundedCornerShape(50))
                                .background(Color(0xD9102024))
                                .border(
                                    1.dp,
                                    Color(0xFF80CBC4).copy(alpha = 0.55f),
                                    androidx.compose.foundation.shape.RoundedCornerShape(50),
                                )
                                .padding(horizontal = 14.dp, vertical = 8.dp),
                            verticalAlignment = androidx.compose.ui.Alignment.CenterVertically,
                            horizontalArrangement = androidx.compose.foundation.layout.Arrangement.spacedBy(10.dp),
                        ) {
                            androidx.compose.material3.Text(
                                text = bannerText,
                                color = Color(0xFFF4F6F7),
                                fontSize = 12.sp,
                                fontWeight = androidx.compose.ui.text.font.FontWeight.SemiBold,
                            )
                            if (actionLabel != null) {
                                androidx.compose.material3.Text(
                                    text = actionLabel,
                                    color = Color(0xFF0A1618),
                                    fontSize = 12.sp,
                                    fontWeight = androidx.compose.ui.text.font.FontWeight.Bold,
                                    modifier = Modifier
                                        .clip(androidx.compose.foundation.shape.RoundedCornerShape(50))
                                        .background(Color(0xFF80CBC4))
                                        .clickable {
                                            if (updateState.status == com.personalcontrol.center.core.update.AppUpdateStatus.NEEDS_PERMISSION) {
                                                appUpdateManager.openInstallPermissionSettings()
                                            } else {
                                                appUpdateManager.installAvailableAsync()
                                            }
                                        }
                                        .padding(horizontal = 12.dp, vertical = 4.dp),
                                )
                            }
                            androidx.compose.material3.Text(
                                text = "✕",
                                color = Color(0xFFBAC8C6),
                                fontSize = 13.sp,
                                modifier = Modifier
                                    .clickable { appUpdateManager.dismissBanner() }
                                    .padding(horizontal = 4.dp),
                            )
                        }
                    }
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
