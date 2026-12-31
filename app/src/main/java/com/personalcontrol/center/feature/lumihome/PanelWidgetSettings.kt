package com.personalcontrol.center.feature.lumihome

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.Assignment
import androidx.compose.material.icons.automirrored.rounded.StickyNote2
import androidx.compose.material.icons.rounded.*
import androidx.compose.material3.Icon
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.personalcontrol.center.R
import com.personalcontrol.center.core.common.InstalledAppInfo
import com.personalcontrol.center.core.common.InstalledAppsHelper
import com.personalcontrol.center.core.common.YouTubeAppLauncher
import com.personalcontrol.center.core.common.rememberAppIcon
import com.personalcontrol.center.core.design.ServiceBrandIcons
import com.personalcontrol.center.core.design.UrbanistFamily
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.withContext

internal val youTubeBrandRed = Color(0xFFFF2D55)

private val widgetIcons = linkedMapOf(
    "automatico" to Icons.Rounded.AutoAwesome,
    "luz" to Icons.Rounded.Lightbulb,
    "energia" to Icons.Rounded.Power,
    "ventilador" to Icons.Rounded.Air,
    "temperatura" to Icons.Rounded.Thermostat,
    "persiana" to Icons.Rounded.Blinds,
    "cadeado" to Icons.Rounded.Lock,
    "música" to Icons.Rounded.MusicNote,
    "casa" to Icons.Rounded.Home,
    "sol" to Icons.Rounded.WbSunny,
    "rotina" to Icons.Rounded.CheckCircle,
    "horário" to Icons.Rounded.Schedule,
    "automação" to Icons.Rounded.Bolt,
    "cena" to Icons.Rounded.Movie,
    "youtube" to Icons.Rounded.SmartDisplay,
    "muse" to ServiceBrandIcons.Muse,
    "apps" to Icons.Rounded.Apps,
    "postit" to Icons.AutoMirrored.Rounded.StickyNote2,
    "redmine" to Icons.AutoMirrored.Rounded.Assignment,
    "event" to Icons.Rounded.Event,
    "reminders" to Icons.Rounded.Checklist,
    "controls" to Icons.Rounded.Tune,
    "rest" to Icons.Rounded.Bedtime,
    "quotes" to Icons.Rounded.CurrencyExchange,
    "battery" to Icons.Rounded.BatteryStd,
    "recipes" to Icons.Rounded.RestaurantMenu,
    "timer" to Icons.Rounded.Timer,
    "pomodoro" to Icons.Rounded.HourglassTop,
    "world_clock" to Icons.Rounded.Public,
    "home_summary" to Icons.Rounded.Dashboard,
    "water" to Icons.Rounded.WaterDrop,
    "quote" to Icons.Rounded.FormatQuote,
    "scenes" to Icons.Rounded.AutoAwesome,
    "climate_mini" to Icons.Rounded.AcUnit,
    "sensors" to Icons.Rounded.Sensors,
    "security" to Icons.Rounded.Shield,
    "photos" to Icons.Rounded.PhotoLibrary,
    "forecast" to Icons.Rounded.WbSunny,
    "habits" to Icons.Rounded.TaskAlt,
    "countdown" to Icons.Rounded.EventAvailable,
    "calendar_mini" to Icons.Rounded.CalendarMonth,
    "workday" to Icons.Rounded.WorkHistory,
    "redmine_log" to Icons.Rounded.Schedule,
    "muse_prompts" to Icons.Rounded.Mic,
    "spotify_fav" to Icons.Rounded.LibraryMusic,
    "news" to Icons.Rounded.Newspaper,
    "wifi_qr" to Icons.Rounded.QrCode2,
    "ambient_noise" to Icons.Rounded.GraphicEq,
    "brazil_radio" to Icons.Rounded.Radio,
    "gate" to Icons.Rounded.DoorFront,
    "muse_space" to Icons.Rounded.AutoAwesome,
)
private val widgetDomains = setOf(
    "light", "switch", "fan", "climate", "cover", "lock",
    "media_player", "scene", "script", "automation",
)

private data class WidgetChoice(
    val widget: PanelWidget,
    val name: String,
    val detail: String,
    val appPackage: String? = null,
)

private fun chosenIcon(widget: PanelWidget, fallback: ImageVector): ImageVector =
    if (widget.icon == "automatico") fallback else widgetIcons[widget.icon] ?: fallback

@Composable
private fun InstalledAppIconBox(
    packageName: String,
    size: Dp,
    tint: Color,
    cornerRadius: Dp = 8.dp,
) {
    val icon = rememberAppIcon(packageName)
    if (icon != null) {
        Image(
            bitmap = icon,
            contentDescription = packageName,
            modifier = Modifier.size(size).clip(RoundedCornerShape(cornerRadius)),
        )
    } else {
        Icon(
            Icons.Rounded.Apps,
            contentDescription = packageName,
            modifier = Modifier.size((size * 0.8f).coerceAtLeast(16.dp)),
            tint = tint,
        )
    }
}

@Composable
internal fun PanelWidgetSlot(
    widget: PanelWidget?,
    entities: List<HomeEntity>,
    vm: LumiHomeViewModel,
    modifier: Modifier,
    openSettings: () -> Unit,
    onOpenModule: (String) -> Unit = {},
    tileUid: String? = null,
) {
    when (widget?.type) {
        "app" -> AppShortcutSlot(widget, vm, modifier)
        "app_group" -> AppGroupSlot(widget, vm, modifier, openSettings)
        "muse" -> MuseShortcutSlot(widget, vm, modifier, onOpenModule)
        "youtube" -> YouTubeShortcutSlot(widget, vm, modifier)
        "postit" -> PostItWidget(vm, modifier)
        "redmine_summary" -> RedmineSummaryWidget(vm, modifier) { onOpenModule("redmine") }
        "next_event" -> NextEventWidget(vm, modifier) { onOpenModule("agenda") }
        "reminders_list" -> RemindersListWidget(vm, modifier) { onOpenModule("agenda") }
        "light_dimmer" -> LightDimmerWidget(
            entity = entities.firstOrNull { it.id == widget.id },
            fallbackLabel = widget.displayName?.takeIf { it.isNotBlank() } ?: widget.id,
            vm = vm,
            modifier = modifier,
        )
        "device_controls" -> DeviceControlsWidget(vm, modifier)
        "rest_shortcut" -> RestShortcutWidget(vm, modifier)
        "quotes" -> MarketQuotesWidget(vm, modifier)
        "battery_network" -> BatteryNetworkWidget(modifier)
        "recipes" -> RecipesWidget(vm, modifier) { onOpenModule("timer") }
        "timer_shortcut" -> TimerShortcutWidget(vm, modifier) { onOpenModule("timer") }
        "pomodoro_focus" -> PomodoroFocusWidget(vm, modifier) { onOpenModule("timer") }
        "world_clock" -> WorldClockWidget(modifier)
        "home_summary" -> HomeSummaryWidget(entities, vm, modifier) { onOpenModule("casa") }
        "water_tracker" -> WaterTrackerWidget(modifier)
        "daily_quote" -> DailyQuoteWidget(modifier)
        "quick_scenes" -> {
            val config by vm.config.collectAsStateWithLifecycle()
            QuickScenesWidget(config, entities, vm, modifier)
        }
        "climate_mini" -> ClimateMiniWidget(entities, vm, modifier)
        "sensor_monitor" -> SensorMonitorWidget(entities, modifier)
        "security_checklist" -> SecurityChecklistWidget(entities, vm, modifier) { onOpenModule("casa") }
        "photo_frame" -> PhotoFrameWidget(vm, modifier)
        "weather_forecast" -> WeatherForecastWidget(vm, modifier) { onOpenModule("clima") }
        "habit_tracker" -> HabitTrackerWidget(vm, modifier) { onOpenModule("rotinas") }
        "countdown" -> CountdownWidget(modifier)
        "mini_calendar" -> {
            val snapshot by vm.snapshot.collectAsStateWithLifecycle()
            MiniCalendarWidget(snapshot, modifier) { onOpenModule("agenda") }
        }
        "workday_clock" -> WorkdayClockWidget(modifier)
        "redmine_quick_log" -> {
            val snapshot by vm.snapshot.collectAsStateWithLifecycle()
            RedmineQuickLogWidget(snapshot, vm, modifier) { onOpenModule("redmine") }
        }
        "muse_prompts" -> MuseQuickPromptsWidget(vm, modifier) { onOpenModule("muse") }
        "spotify_favorites" -> SpotifyFavoritesWidget(vm, modifier)
        "news_headlines" -> NewsHeadlinesWidget(vm, modifier)
        "wifi_qr" -> WifiQrWidget(modifier)
        "ambient_noise" -> AmbientNoiseWidget(vm, modifier)
        "brazil_radio" -> BrazilRadioWidget(vm, modifier)
        "gate" -> GateOpenerWidget(vm, modifier)
        "muse_space" -> MuseSpaceWidget(vm, modifier) { onOpenModule("muse") }
        "custom_static" -> SimulatedDeviceSlot(widget, tileUid, modifier)
        "entity" -> EntityOrFallbackSlot(widget, entities, vm, modifier, openSettings)
        DEVICE_GROUP -> DeviceGroupSlot(widget, entities, vm, modifier)
        "routine" -> RoutineOrFallbackSlot(widget, vm, modifier, openSettings)
        else -> EmptyWidgetSlot(widget == null, modifier, openSettings)
    }
}

@Composable
private fun AppShortcutSlot(widget: PanelWidget, vm: LumiHomeViewModel, modifier: Modifier) {
    val context = LocalContext.current
    val style = LocalCardStyle.current
    val label = remember(widget.id, widget.displayName) {
        widget.displayName?.takeIf { it.isNotBlank() }
            ?: InstalledAppsHelper.loadAppLabel(context, widget.id)
            ?: widget.id.substringAfterLast('.')
    }
    Box(
        modifier.panelCard(style.background).clickable {
            if (!InstalledAppsHelper.launchApp(context, widget.id)) {
                vm.notify("$label não está instalado neste aparelho")
            }
        },
        contentAlignment = Alignment.Center,
    ) {
        Column(
            modifier = Modifier.padding(horizontal = 6.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(4.dp),
        ) {
            InstalledAppIconBox(widget.id, size = 34.dp, tint = style.ink, cornerRadius = 8.dp)
            LumiLabel(label, 12, style.ink, true)
        }
    }
}

@Composable
private fun AppGroupSlot(
    widget: PanelWidget,
    vm: LumiHomeViewModel,
    modifier: Modifier,
    openSettings: () -> Unit,
) {
    val context = LocalContext.current
    val style = LocalCardStyle.current
    val packages = remember(widget.id) { InstalledAppsHelper.parseAppGroup(widget.id) }
    val labels = remember(packages) {
        packages.associateWith { pkg ->
            InstalledAppsHelper.loadAppLabel(context, pkg) ?: pkg.substringAfterLast('.')
        }
    }
    fun openApp(pkg: String) {
        if (!InstalledAppsHelper.launchApp(context, pkg)) {
            vm.notify("${labels[pkg] ?: pkg} não está instalado neste aparelho")
        }
    }
    BoxWithConstraints(
        modifier.panelCard(style.background).padding(6.dp),
        contentAlignment = Alignment.Center,
    ) {
        val boxW = maxWidth
        val boxH = maxHeight
        when {
            packages.isEmpty() -> {
                Box(Modifier.fillMaxSize().clickable(onClick = openSettings), contentAlignment = Alignment.Center) {
                    LumiLabel("Grupo vazio", 12, style.ink)
                }
            }
            packages.size == 1 -> {
                val pkg = packages.first()
                Box(
                    Modifier.fillMaxSize().clip(RoundedCornerShape(10.dp)).clickable { openApp(pkg) },
                    contentAlignment = Alignment.Center,
                ) {
                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(4.dp),
                    ) {
                        InstalledAppIconBox(pkg, size = 34.dp, tint = style.ink, cornerRadius = 8.dp)
                        LumiLabel(labels[pkg] ?: pkg, 12, style.ink, true)
                    }
                }
            }
            packages.size == 2 && boxH > boxW * 1.3f -> {
                val iconSize = minOf(boxW * 0.56f, 40.dp).coerceAtLeast(22.dp)
                Column(
                    Modifier.fillMaxSize(),
                    verticalArrangement = Arrangement.spacedBy(6.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                ) {
                    packages.forEach { pkg ->
                        Box(
                            Modifier
                                .weight(1f)
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(12.dp))
                                .background(style.ink.copy(alpha = 0.08f))
                                .border(0.75.dp, style.ink.copy(alpha = 0.16f), RoundedCornerShape(12.dp))
                                .clickable { openApp(pkg) },
                            contentAlignment = Alignment.Center,
                        ) {
                            InstalledAppIconBox(pkg, size = iconSize, tint = style.ink, cornerRadius = 8.dp)
                        }
                    }
                }
            }
            packages.size == 2 -> {
                val iconSize = minOf((boxW - 18.dp) / 2f, boxH * 0.6f, 42.dp).coerceAtLeast(22.dp)
                Row(
                    Modifier.fillMaxSize(),
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    packages.forEach { pkg ->
                        Box(
                            Modifier
                                .weight(1f)
                                .fillMaxHeight()
                                .clip(RoundedCornerShape(12.dp))
                                .background(style.ink.copy(alpha = 0.08f))
                                .border(0.75.dp, style.ink.copy(alpha = 0.16f), RoundedCornerShape(12.dp))
                                .clickable { openApp(pkg) },
                            contentAlignment = Alignment.Center,
                        ) {
                            InstalledAppIconBox(pkg, size = iconSize, tint = style.ink, cornerRadius = 8.dp)
                        }
                    }
                }
            }
            widget.layout == "row" || (widget.layout == null && boxW >= boxH * 1.8f) -> {
                val spacing = 5.dp
                val cellW = (boxW - spacing * (packages.size - 1)) / packages.size
                val iconSize = (minOf(cellW, boxH) - 8.dp).coerceIn(18.dp, 46.dp)
                Row(
                    Modifier.fillMaxSize(),
                    horizontalArrangement = Arrangement.spacedBy(spacing),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    packages.forEach { pkg ->
                        Box(
                            Modifier
                                .weight(1f)
                                .fillMaxHeight()
                                .clip(RoundedCornerShape(12.dp))
                                .background(style.ink.copy(alpha = 0.08f))
                                .border(0.75.dp, style.ink.copy(alpha = 0.16f), RoundedCornerShape(12.dp))
                                .clickable { openApp(pkg) },
                            contentAlignment = Alignment.Center,
                        ) {
                            InstalledAppIconBox(pkg, size = iconSize, tint = style.ink, cornerRadius = 8.dp)
                        }
                    }
                }
            }
            else -> {
                val spacing = 5.dp
                val cellW = (boxW - spacing) / 2f
                val cellH = (boxH - spacing) / 2f
                val iconSize = (minOf(cellW, cellH) - 6.dp).coerceIn(20.dp, 46.dp)
                Column(Modifier.fillMaxSize(), verticalArrangement = Arrangement.spacedBy(spacing)) {
                    for (rowIndex in 0..1) {
                        Row(
                            Modifier.weight(1f).fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(spacing),
                        ) {
                            for (colIndex in 0..1) {
                                val pkg = packages.getOrNull(rowIndex * 2 + colIndex)
                                if (pkg != null) {
                                    Box(
                                        Modifier
                                            .weight(1f)
                                            .fillMaxHeight()
                                            .clip(RoundedCornerShape(12.dp))
                                            .background(style.ink.copy(alpha = 0.08f))
                                            .border(0.75.dp, style.ink.copy(alpha = 0.16f), RoundedCornerShape(12.dp))
                                            .clickable { openApp(pkg) },
                                        contentAlignment = Alignment.Center,
                                    ) {
                                        InstalledAppIconBox(
                                            pkg,
                                            size = iconSize,
                                            tint = style.ink,
                                            cornerRadius = 8.dp,
                                        )
                                    }
                                } else {
                                    Spacer(Modifier.weight(1f).fillMaxHeight())
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun MuseShortcutSlot(
    widget: PanelWidget,
    vm: LumiHomeViewModel,
    modifier: Modifier,
    onOpenModule: (String) -> Unit,
) {
    val museState by vm.museGadget.state.collectAsStateWithLifecycle()
    val style = LocalCardStyle.current
    val label = widget.displayName?.takeIf { it.isNotBlank() } ?: museState.museName ?: "Muse"
    val tint = if (museState.canChat) Color(0xFF34D399) else museAccentColor
    Box(
        modifier.panelCard(style.background).clickable { onOpenModule("muse") },
        contentAlignment = Alignment.Center,
    ) {
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(3.dp),
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(4.dp),
            ) {
                if (widget.icon == "automatico" || widget.icon == "muse") {
                    Icon(painterResource(R.drawable.ic_brand_muse), null, Modifier.size(25.dp), tint = Color.Unspecified)
                } else {
                    Icon(chosenIcon(widget, ServiceBrandIcons.Muse), null, Modifier.size(23.dp), tint = tint)
                }
                if (museState.canChat) {
                    Box(Modifier.size(7.dp).clip(androidx.compose.foundation.shape.CircleShape).background(Color(0xFF34D399)))
                }
            }
            LumiLabel(label, 13, style.ink, true)
        }
    }
}

@Composable
private fun YouTubeShortcutSlot(widget: PanelWidget, vm: LumiHomeViewModel, modifier: Modifier) {
    val context = LocalContext.current
    val style = LocalCardStyle.current
    val label = widget.displayName?.takeIf { it.isNotBlank() } ?: "YouTube"
    val tint = if (widget.icon == "automatico" || widget.icon == "youtube") youTubeBrandRed else style.ink
    Box(
        modifier.panelCard(style.background).clickable {
            if (!YouTubeAppLauncher.open(context)) {
                vm.notify("YouTube indisponível neste aparelho")
            }
        },
        contentAlignment = Alignment.Center,
    ) {
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(3.dp),
        ) {
            Icon(chosenIcon(widget, Icons.Rounded.SmartDisplay), null, Modifier.size(25.dp), tint = tint)
            LumiLabel(label, 13, style.ink, true)
        }
    }
}

@Composable
private fun SimulatedDeviceSlot(widget: PanelWidget, tileUid: String?, modifier: Modifier) {
    val style = LocalCardStyle.current
    val label = widget.displayName?.trim().orEmpty()
    val showIcon = widget.icon.isNotBlank() && widget.icon != "nenhum"
    val stateKey = tileUid ?: "${widget.id}_${widget.icon}_$label"
    var simulatedOn by rememberSaveable(stateKey) { mutableStateOf(false) }
    var animToken by remember { mutableIntStateOf(0) }
    var animBurst by remember { mutableStateOf(false) }

    LaunchedEffect(animToken) {
        if (animToken > 0) {
            animBurst = true
            delay(3_000L)
            animBurst = false
        }
    }

    val cardBg by animateColorAsState(
        targetValue = if (simulatedOn) style.activeBackground else style.background,
        animationSpec = tween(durationMillis = 220),
        label = "simDeviceCardBg",
    )
    val ink by animateColorAsState(
        targetValue = if (simulatedOn) style.activeInk else style.ink,
        animationSpec = tween(durationMillis = 220),
        label = "simDeviceCardInk",
    )

    Box(
        modifier = modifier
            .panelCard(cardBg)
            .clickable {
                simulatedOn = !simulatedOn
                animToken += 1
            }
            .padding(10.dp),
        contentAlignment = Alignment.Center,
    ) {
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            if (showIcon) {
                SmartDeviceAnimatedIcon(
                    iconKey = widget.icon,
                    active = simulatedOn,
                    animateMotion = animBurst,
                    color = ink,
                    backgroundColor = cardBg,
                    modifier = Modifier.size(38.dp),
                )
            }
            if (label.isNotEmpty()) {
                Text(
                    text = label,
                    color = ink,
                    fontFamily = UrbanistFamily,
                    fontSize = 13.sp,
                    fontWeight = androidx.compose.ui.text.font.FontWeight.Bold,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                    textAlign = androidx.compose.ui.text.style.TextAlign.Center,
                )
            }
        }
    }
}

@Composable
private fun EntityOrFallbackSlot(
    widget: PanelWidget,
    entities: List<HomeEntity>,
    vm: LumiHomeViewModel,
    modifier: Modifier,
    openSettings: () -> Unit,
) {
    val device = entities.firstOrNull { it.id == widget.id }
    if (device != null) {
        PanelDevice(
            device, vm, modifier, chosenIcon(widget, deviceIcon(device)),
            widget.displayName?.takeIf { it.isNotBlank() } ?: device.name,
            iconKey = widget.icon,
        )
    } else {
        EmptyWidgetSlot(isEmpty = false, modifier = modifier, openSettings = openSettings)
    }
}

@Composable
private fun RoutineOrFallbackSlot(
    widget: PanelWidget,
    vm: LumiHomeViewModel,
    modifier: Modifier,
    openSettings: () -> Unit,
) {
    val routines by vm.routines.collectAsStateWithLifecycle()
    val done by vm.routineDone.collectAsStateWithLifecycle()
    val profile = widget.id.substringBefore(':')
    val id = widget.id.substringAfter(':')
    val routine = routines[profile]?.firstOrNull { it.id == id }
    if (routine != null) {
        val completed = widget.id in done
        val style = LocalCardStyle.current
        Box(
            modifier.panelCard(if (completed) style.activeBackground else style.background)
                .clickable { vm.toggleRoutine(profile, id) },
            contentAlignment = Alignment.Center,
        ) {
            val ink = if (completed) style.activeInk else style.ink
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(3.dp),
            ) {
                Icon(chosenIcon(widget, Icons.Rounded.CheckCircle), null, Modifier.size(23.dp), tint = ink)
                LumiLabel(widget.displayName?.takeIf { it.isNotBlank() } ?: routine.name, 13, ink, true)
            }
        }
    } else {
        EmptyWidgetSlot(isEmpty = false, modifier = modifier, openSettings = openSettings)
    }
}

@Composable
private fun EmptyWidgetSlot(isEmpty: Boolean, modifier: Modifier, openSettings: () -> Unit) {
    val style = LocalCardStyle.current
    Box(modifier.panelCard(style.background).clickable(onClick = openSettings), contentAlignment = Alignment.Center) {
        LumiLabel(if (isEmpty) "Configurar widget" else "Item indisponível", 13, style.ink)
    }
}

@Composable
internal fun PanelWidgetSettings(vm: LumiHomeViewModel) {
    val context = LocalContext.current
    val config by vm.config.collectAsStateWithLifecycle()
    val connection by vm.connection.collectAsStateWithLifecycle()
    val routines by vm.routines.collectAsStateWithLifecycle()
    var installedApps by remember { mutableStateOf(InstalledAppsHelper.getCachedLaunchableApps().orEmpty()) }
    LaunchedEffect(Unit) {
        if (installedApps.isEmpty()) {
            installedApps = withContext(Dispatchers.IO) { InstalledAppsHelper.loadLaunchableApps(context) }
        }
    }

    var editing by rememberSaveable { mutableStateOf<Int?>(null) }
    val slots = config.panelWidgets ?: automaticPanelWidgets(connection.entities, config)
    val choices = remember(connection.entities, routines, installedApps) {
        val shortcutChoices = listOf(
            WidgetChoice(PanelWidget("youtube", "app", icon = "youtube"), "YouTube", "App oficial do YouTube"),
            WidgetChoice(PanelWidget("muse", "chat", icon = "muse"), "Muse", "Chat e assistente Meta Muse"),
            WidgetChoice(PanelWidget("muse_space", "default", icon = "muse_space"), "Espaço do Muse", "Tela livre para a Muse exibir qualquer conteúdo"),
            WidgetChoice(PanelWidget("postit", "default", icon = "postit"), "Recados / Post-it", "Anotações rápidas da casa"),
            WidgetChoice(PanelWidget("redmine_summary", "default", icon = "redmine"), "Resumo do Redmine", "Horas do dia e tarefas abertas"),
            WidgetChoice(PanelWidget("next_event", "default", icon = "event"), "Próximo evento", "Contagem regressiva da agenda"),
            WidgetChoice(PanelWidget("reminders_list", "default", icon = "reminders"), "Lista de Lembretes", "Compras e tarefas com checkbox"),
            WidgetChoice(PanelWidget("device_controls", "default", icon = "controls"), "Controles do tablet", "Brilho, volume e modo descanso"),
            WidgetChoice(PanelWidget("rest_shortcut", "default", icon = "rest"), "Modo descanso", "Entrar no descanso em 1 toque"),
            WidgetChoice(PanelWidget("quotes", "default", icon = "quotes"), "Cotações", "Dólar, Euro e Bitcoin"),
            WidgetChoice(PanelWidget("battery_network", "default", icon = "battery"), "Bateria e rede", "Status do tablet e Wi-Fi"),
            WidgetChoice(PanelWidget("recipes", "default", icon = "recipes"), "Receitas & TudoGostoso", "Receita do dia, busca e atalho TudoGostoso"),
            WidgetChoice(PanelWidget("timer_shortcut", "default", icon = "timer"), "Timer (atalho)", "Abre a tela de timer mesmo sem a aba"),
            WidgetChoice(PanelWidget("pomodoro_focus", "default", icon = "pomodoro"), "Foco / Pomodoro", "Ciclos de foco 25m/50m/5m com play e pausa"),
            WidgetChoice(PanelWidget("world_clock", "default", icon = "world_clock"), "Relógio Mundial", "Brasília, Lisboa, Nova York e Tóquio"),
            WidgetChoice(PanelWidget("home_summary", "default", icon = "home_summary"), "Resumo da Casa", "Luzes, clima, tomadas e fechaduras"),
            WidgetChoice(PanelWidget("water_tracker", "default", icon = "water"), "Hidratação / Água", "Meta diária de 2000 ml (8 copos)"),
            WidgetChoice(PanelWidget("daily_quote", "default", icon = "quote"), "Frase do Dia", "Citações inspiradoras com troca rápida"),
            WidgetChoice(PanelWidget("quick_scenes", "default", icon = "scenes"), "Cenas Rápidas", "Até 4 botões de cenas/atalhos da casa"),
            WidgetChoice(PanelWidget("climate_mini", "default", icon = "climate_mini"), "Mini-controle de AC", "Temperatura, energia e modos do ar-condicionado"),
            WidgetChoice(PanelWidget("sensor_monitor", "default", icon = "sensors"), "Monitor de Sensores", "Até 4 sensores do Home Assistant"),
            WidgetChoice(PanelWidget("security_checklist", "default", icon = "security"), "Antes de Sair", "Resumo de segurança e desligar tudo"),
            WidgetChoice(PanelWidget("photo_frame", "default", icon = "photos"), "Moldura de Fotos", "Slideshow de fotos selecionadas no dispositivo"),
            WidgetChoice(PanelWidget("weather_forecast", "default", icon = "forecast"), "Previsão Horas / 5 dias", "Chuva, temperaturas e ícones por período"),
            WidgetChoice(PanelWidget("habit_tracker", "default", icon = "habits"), "Rastreador de Hábitos", "Rotinas do dia com sequência (Pedro/Paulo)"),
            WidgetChoice(PanelWidget("countdown", "default", icon = "countdown"), "Contagem Regressiva", "Quantos dias faltam para um evento"),
            WidgetChoice(PanelWidget("mini_calendar", "default", icon = "calendar_mini"), "Calendário Mensal", "Grade compacta com eventos e lembretes"),
            WidgetChoice(PanelWidget("workday_clock", "default", icon = "workday"), "Ponto / Expediente", "Entrada, pausa, saída e meta do dia"),
            WidgetChoice(PanelWidget("redmine_quick_log", "default", icon = "redmine_log"), "Lançar Horas Redmine", "+30m, +1h e iniciar foco nas tarefas"),
            WidgetChoice(PanelWidget("muse_prompts", "default", icon = "muse_prompts"), "Prompts Rápidos Muse", "4 atalhos de perguntas para a Muse"),
            WidgetChoice(PanelWidget("spotify_favorites", "default", icon = "spotify_fav"), "Spotify Favoritos", "4 atalhos para playlists favoritas"),
            WidgetChoice(PanelWidget("news_headlines", "default", icon = "news"), "Notícias (RSS)", "Manchetes de G1, Tecnoblog e InfoMoney"),
            WidgetChoice(PanelWidget("wifi_qr", "default", icon = "wifi_qr"), "QR Code do Wi-Fi", "Compartilhe o Wi-Fi da casa com visitas"),
            WidgetChoice(PanelWidget("ambient_noise", "default", icon = "ambient_noise"), "Som Ambiente", "Boutique, spa, café, chuva, natureza e lareira (streams ao vivo)"),
            WidgetChoice(PanelWidget("brazil_radio", "default", icon = "brazil_radio"), "Rádio Brasil", "Emissoras brasileiras ao vivo (FM, notícias, MPB, sertanejo)"),
            WidgetChoice(PanelWidget("gate", "default", icon = "gate"), "Portão", "Abrir o portão com 1 toque"),
        )
        val dimmerChoices = connection.entities.filter { it.domain == "light" }.sortedBy { it.name }.map {
            WidgetChoice(
                widget = PanelWidget("light_dimmer", it.id, icon = "luz", displayName = it.name),
                name = "Dimmer: ${it.name}",
                detail = "light · ${it.id}",
            )
        }
        val appChoices = installedApps.map { app ->
            WidgetChoice(
                widget = PanelWidget("app", app.packageName, icon = "apps", displayName = app.label),
                name = app.label,
                detail = "App · ${app.packageName}",
                appPackage = app.packageName,
            )
        }
        val entityChoices = connection.entities.filter { it.domain in widgetDomains }.sortedBy { it.name }.map {
            WidgetChoice(PanelWidget("entity", it.id), it.name, it.domain + " · " + it.id)
        }
        val routineChoices = routines.toSortedMap().flatMap { (profile, list) ->
            list.map { WidgetChoice(PanelWidget("routine", "$profile:${it.id}"), it.name, "Rotina · $profile") }
        }
        shortcutChoices + dimmerChoices + appChoices + entityChoices + routineChoices
    }

    fun saveSlot(index: Int, widget: PanelWidget?) {
        vm.updateConfig { current ->
            val updated = (current.panelWidgets ?: automaticPanelWidgets(connection.entities, current)).toMutableList()
            while (updated.size < 4) updated.add(null)
            updated[index] = widget
            current.copy(panelWidgets = updated.take(4))
        }
    }

    LumiPanel {
        LumiLabel("Toque em um widget para trocar o conteúdo, o nome e o ícone.", 13, LumiMuted)
        repeat(4) { index ->
            val widget = slots.getOrNull(index)
            val name = when {
                widget == null -> "Vazio"
                widget.type == "app_group" -> {
                    val count = InstalledAppsHelper.parseAppGroup(widget.id).size
                    widget.displayName?.takeIf { it.isNotBlank() } ?: "Grupo de apps ($count/4)"
                }
                else -> widget.displayName?.takeIf { it.isNotBlank() }
                    ?: choices.firstOrNull { it.widget.type == widget.type && it.widget.id == widget.id }?.name
                    ?: widget.id
            }
            Row(
                Modifier.fillMaxWidth().clip(RoundedCornerShape(12.dp)).background(LumiCard)
                    .clickable { editing = index }.padding(12.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                if (widget?.type == "app") {
                    InstalledAppIconBox(widget.id, size = 24.dp, tint = LumiText, cornerRadius = 6.dp)
                } else {
                    Icon(
                        widget?.let { chosenIcon(it, Icons.Rounded.Dashboard) } ?: Icons.Rounded.Add,
                        null,
                        Modifier.size(22.dp),
                        tint = LumiText,
                    )
                }
                LumiLabel("Widget ${index + 1} · $name", 14, modifier = Modifier.weight(1f))
                LumiLabel("Editar", 12, LumiMuted)
            }
        }
        if (config.panelWidgets != null) LumiChip("Restaurar automático", icon = Icons.Rounded.Refresh) {
            vm.updateConfig { it.copy(panelWidgets = null) }
        }
        if (!connection.connected) LumiLabel("Conecte o Home Assistant em Conexões para selecionar dispositivos.", 12, LumiMuted)
    }

    editing?.let { index ->
        val initial = slots.getOrNull(index)
        var selected by remember(index) { mutableStateOf(initial) }
        var icon by remember(index) { mutableStateOf(initial?.icon ?: "automatico") }
        var query by remember(index) { mutableStateOf("") }
        var editingGroupApps by remember(index) { mutableStateOf(false) }
        val originalName = choices.firstOrNull { it.widget.type == initial?.type && it.widget.id == initial?.id }?.name
        var displayName by remember(index) { mutableStateOf(initial?.displayName ?: originalName.orEmpty()) }
        if (editingGroupApps && selected?.type == "app_group") {
            AppGroupEditorDialog(
                initialPackages = InstalledAppsHelper.parseAppGroup(selected?.id.orEmpty()),
                initialLayout = selected?.layout,
                onDismiss = { editingGroupApps = false },
                onSave = { packages, layout ->
                    val encoded = InstalledAppsHelper.encodeAppGroup(packages)
                    selected = selected?.copy(id = encoded, layout = layout)
                    editingGroupApps = false
                },
            )
        } else {
        LumiAlertDialog(
            onDismissRequest = { editing = null },
            title = { Text("Widget ${index + 1}") },
            text = {
                Column(Modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(
                        displayName,
                        { displayName = it },
                        label = { Text("Nome no painel") },
                        placeholder = { Text("Nome original") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth(),
                        enabled = selected != null,
                    )
                    Text("Deixe em branco para usar o nome original.", color = Color.LightGray)
                    if (selected?.type == "app_group") {
                        val count = InstalledAppsHelper.parseAppGroup(selected?.id.orEmpty()).size
                        LumiChip("Editar apps do grupo ($count/4)", icon = Icons.Rounded.Edit) {
                            editingGroupApps = true
                        }
                    }
                    Text("Ícone")
                    Row(
                        Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(5.dp),
                    ) {
                        widgetIcons.forEach { (key, vector) ->
                            Column(
                                Modifier.clip(RoundedCornerShape(8.dp))
                                    .background(if (icon == key) Color(0xFF416660) else LumiCard)
                                    .clickable { icon = key }.padding(7.dp),
                                horizontalAlignment = Alignment.CenterHorizontally,
                            ) {
                                Icon(vector, key, Modifier.size(20.dp), tint = Color.White)
                                Text(key, color = Color.White)
                            }
                        }
                    }
                    OutlinedTextField(query, { query = it }, label = { Text("Buscar dispositivo, rotina ou app") }, singleLine = true)
                    LazyColumn(
                        Modifier.fillMaxWidth().heightIn(max = 210.dp),
                        verticalArrangement = Arrangement.spacedBy(4.dp),
                    ) {
                        item {
                            Text(
                                "Vazio",
                                Modifier.fillMaxWidth().clickable { selected = null; displayName = "" }.padding(8.dp),
                                color = if (selected == null) Color(0xFF80CBC4) else Color.White,
                            )
                        }
                        items(choices.filter { it.name.contains(query, true) || it.detail.contains(query, true) }) { choice ->
                            val active = selected?.type == choice.widget.type && selected?.id == choice.widget.id
                            Row(
                                Modifier.fillMaxWidth().clickable {
                                    if (!active) {
                                        selected = choice.widget
                                        displayName = choice.name
                                        if (choice.widget.icon != "automatico") icon = choice.widget.icon
                                    }
                                }.padding(8.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                            ) {
                                if (choice.appPackage != null) {
                                    InstalledAppIconBox(choice.appPackage, size = 22.dp, tint = Color.White, cornerRadius = 5.dp)
                                }
                                Column {
                                    Text(choice.name, color = if (active) Color(0xFF80CBC4) else Color.White)
                                    Text(choice.detail, color = Color.LightGray)
                                }
                            }
                        }
                    }
                }
            },
            confirmButton = {
                LumiChip("Salvar") {
                    val sourceName = choices.firstOrNull {
                        it.widget.type == selected?.type && it.widget.id == selected?.id
                    }?.name
                    val alias = displayName.trim().takeIf { it.isNotEmpty() && it != sourceName }
                    saveSlot(index, selected?.copy(icon = icon, displayName = alias))
                    editing = null
                }
            },
            dismissButton = { LumiChip("Cancelar") { editing = null } },
        )
        }
    }
}
