package com.personalcontrol.center.feature.lumihome

import androidx.activity.compose.BackHandler
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.*
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleEventEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import coil3.compose.AsyncImage
import com.personalcontrol.center.R
import com.personalcontrol.center.core.common.InstalledAppsHelper
import com.personalcontrol.center.core.design.UrbanistFamily
import com.personalcontrol.center.domain.model.SpotifyPlayback
import com.personalcontrol.center.integrations.weather.WeatherSnapshot
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.serialization.json.jsonPrimitive
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

private val panelShape = RoundedCornerShape(16.dp)
private val panelEdge = Color.White.copy(alpha = .22f)
private val panelAmber = Color(0xFFFFAB19)
internal fun Modifier.panelCard(color: Color) =
    clip(panelShape).background(color).border(1.dp, panelEdge, panelShape)

@Composable
fun LumiCenterPanel(
    vm: LumiHomeViewModel,
    onModule: (String) -> Unit,
    onHome: () -> Unit,
    tabId: String = "painel",
    onSelectTab: ((String) -> Unit)? = null,
    onEditingChanged: (Boolean) -> Unit = {},
) {
    LiveHome(vm)
    val connection by vm.connection.collectAsStateWithLifecycle()
    val config by vm.config.collectAsStateWithLifecycle()
    val weather by vm.weather.collectAsStateWithLifecycle()
    val snapshot by vm.snapshot.collectAsStateWithLifecycle()
    val routines by vm.routines.collectAsStateWithLifecycle()
    val message by vm.message.collectAsStateWithLifecycle()
    val haptic = LocalHapticFeedback.current

    var editing by rememberSaveable { mutableStateOf(false) }
    var showAddDialog by remember { mutableStateOf(false) }
    var showTabsDialog by remember { mutableStateOf(false) }
    var editingGroupTile by remember { mutableStateOf<PanelGridTile?>(null) }
    var editingIconTile by remember { mutableStateOf<PanelGridTile?>(null) }
    var stylingTile by remember { mutableStateOf<PanelGridTile?>(null) }
    var layoutBeforeEdit by remember { mutableStateOf<List<PanelGridTile>?>(null) }
    var tabsBeforeEdit by remember { mutableStateOf<List<LumiTabConfig>?>(null) }
    var customLayoutsBeforeEdit by remember { mutableStateOf<Map<String, List<PanelGridTile>>>(emptyMap()) }
    var hasEditSnapshot by remember { mutableStateOf(false) }

    fun startEditing() {
        layoutBeforeEdit = config.panelLayout
        tabsBeforeEdit = config.tabs
        customLayoutsBeforeEdit = config.customTabLayouts
        hasEditSnapshot = true
        editing = true
    }

    fun cancelEditing() {
        if (hasEditSnapshot) {
            vm.updateConfig {
                it.copy(
                    panelLayout = layoutBeforeEdit,
                    tabs = tabsBeforeEdit,
                    customTabLayouts = customLayoutsBeforeEdit,
                )
            }
        }
        hasEditSnapshot = false
        showAddDialog = false
        showTabsDialog = false
        editingGroupTile = null
        stylingTile = null
        editing = false
        vm.notify("Edição cancelada.")
    }

    fun finishEditing() {
        hasEditSnapshot = false
        showTabsDialog = false
        stylingTile = null
        editing = false
    }

    LaunchedEffect(editing) { onEditingChanged(editing) }
    DisposableEffect(Unit) { onDispose { onEditingChanged(false) } }
    BackHandler(enabled = editing) { finishEditing() }

    val orderedRooms = remember { listOf("Cozinha", "Sala", "Quarto", "Escritório") }
    var roomIndex by remember { mutableIntStateOf(0) }
    val room = orderedRooms[roomIndex]
    val roomDevices = remember(connection.entities, config, room) {
        roomEntities(connection.entities, room, config).filter { it.domain in setOf("light", "switch", "climate", "fan", "cover") }
    }
    val sensor = remember(connection.entities, room) {
        connection.entities.firstOrNull {
            it.domain == "sensor" && normalized(it.name + " " + it.id).contains(normalized(room)) &&
                it.attributes["device_class"]?.jsonPrimitive?.content == "temperature" && it.available && it.state.toFloatOrNull() != null
        }
    }
    val layoutTiles = remember(config.panelLayout, config.panelWidgets, connection.entities) {
        config.panelLayout ?: PanelGridLogic.defaultLayout(config, connection.entities)
    }
    val cameras = remember(connection.entities, vm) {
        val homeCameras = connection.entities.filter { it.domain == "camera" }.sortedBy { it.name }
            .map { PanelCameraSource(it.id, it.name, entity = it) }
        val tapo = vm.tapoCameras().map { PanelCameraSource("tapo:" + it.host, it.name, tapo = it) }
        homeCameras + tapo
    }

    fun saveLayout(next: List<PanelGridTile>) {
        vm.updateConfig { it.copy(panelLayout = next) }
    }

    @Composable
    fun RenderTile(tile: PanelGridTile, modifier: Modifier) {
        val styleKey = tile.resolvedStyleKey()
        TileStyleProvider(config, tile, styleKey) {
            when (tile.kind) {
                "room" -> RoomOverview(
                    room = room,
                    page = roomIndex,
                    pages = orderedRooms.size,
                    temperature = sensor?.state,
                    outsideTemperature = weather?.tempC,
                    devices = roomDevices,
                    vm = vm,
                    modifier = modifier,
                    previous = { roomIndex = (roomIndex + orderedRooms.size - 1) % orderedRooms.size },
                    next = { roomIndex = (roomIndex + 1) % orderedRooms.size },
                    open = { onModule("casa") },
                )
                "clock" -> ClockCard(modifier)
                "weather" -> PanelWeather(
                    weather,
                    !tile.useLiquidGlass && tile.cardStyle == null && "clima" !in config.panelCardOverrides,
                    modifier,
                ) { onModule("clima") }
                "camera" -> PanelCameraCarousel(cameras, vm, modifier) { onModule("cameras") }
                "music" -> PanelMusic(snapshot.spotify, vm, modifier) { onModule("musica") }
                else -> PanelWidgetSlot(
                    widget = tile.widget,
                    entities = connection.entities,
                    vm = vm,
                    modifier = modifier,
                    openSettings = { onModule("config:widgets") },
                    onOpenModule = onModule,
                    tileUid = tile.uid,
                )
            }
        }
    }

    Box(Modifier.fillMaxSize().clip(RoundedCornerShape(22.dp))) {
        BoxWithConstraints(Modifier.fillMaxSize().padding(12.dp)) {
            val landscape = maxWidth >= 600.dp && maxHeight >= 260.dp
            Column(Modifier.fillMaxSize(), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                if (editing) {
                    PanelEditTopBar(
                        freeCells = PanelGridLogic.freeCells(layoutTiles),
                        onAdd = { showAddDialog = true },
                        onReset = {
                            vm.updateConfig { it.copy(panelLayout = null) }
                            vm.notify("Layout restaurado para o padrão.")
                        },
                        onCancel = { cancelEditing() },
                        onDone = { finishEditing() },
                        onEditTabs = { showTabsDialog = true },
                    )
                } else {
                    LumiMainHeader(
                        selectedTab = tabId,
                        vm = vm,
                        onPanel = {},
                        onHome = onHome,
                        onTimer = { onModule("timer") },
                        onMusic = { onModule("musica") },
                        onWeather = { onModule("clima") },
                        onSettings = { onModule("config") },
                        onEdit = { startEditing() },
                        onSelectTab = onSelectTab,
                        onMuse = { onModule("muse") },
                    )
                }
                if (landscape) {
                    PanelEditableGrid(
                        tiles = layoutTiles,
                        editing = editing,
                        modifier = Modifier.fillMaxWidth().weight(1f),
                        onMove = { uid, col, row ->
                            val next = PanelGridLogic.moveTile(layoutTiles, uid, col, row)
                            if (next != layoutTiles) {
                                saveLayout(next)
                            } else {
                                vm.notify("Sem espaço para mover esse widget aí.")
                            }
                        },
                        onResize = { uid, cSpan, rSpan ->
                            val next = PanelGridLogic.resizeTile(layoutTiles, uid, cSpan, rSpan)
                            if (next != null) {
                                saveLayout(next)
                            } else {
                                vm.notify("Sem espaço para aumentar para ${cSpan}×${rSpan}.")
                            }
                        },
                        onCycleResize = { uid ->
                            val next = PanelGridLogic.cycleResizeTile(layoutTiles, uid)
                            if (next != null) {
                                saveLayout(next)
                            } else {
                                vm.notify("Sem espaço livre para redimensionar este widget.")
                            }
                        },
                        onRemove = { uid ->
                            saveLayout(PanelGridLogic.removeTile(layoutTiles, uid))
                        },
                        onEditTile = { target ->
                            if (target.widget?.type == "app_group") editingGroupTile = target
                            else editingIconTile = target
                        },
                        onStyleTile = { stylingTile = it },
                        tileContent = { tile, tileModifier -> RenderTile(tile, tileModifier) },
                    )
                } else {
                    val ordered = remember(layoutTiles) {
                        layoutTiles.sortedWith(compareBy({ it.row }, { it.col }))
                    }
                    Column(
                        Modifier.fillMaxWidth().weight(1f).verticalScroll(rememberScrollState()),
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        ordered.forEach { tile ->
                            Box(Modifier.fillMaxWidth().height((tile.rowSpan * 96).dp)) {
                                RenderTile(tile, Modifier.fillMaxSize())
                                if (editing) {
                                    PortraitTileEditOverlay(
                                        tile = tile,
                                        onRemove = { saveLayout(PanelGridLogic.removeTile(layoutTiles, tile.uid)) },
                                        onEditGroup = {
                                            if (tile.widget?.type == "app_group") editingGroupTile = tile
                                            else editingIconTile = tile
                                        },
                                        onStyle = { stylingTile = tile },
                                        onCycleResize = {
                                            val next = PanelGridLogic.cycleResizeTile(layoutTiles, tile.uid)
                                            if (next != null) saveLayout(next)
                                            else vm.notify("Sem espaço livre para redimensionar.")
                                        },
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
        if (showAddDialog) {
            PanelAddWidgetDialog(
                entities = connection.entities,
                routines = routines,
                onDismiss = { showAddDialog = false },
                onAdd = { kind, colSpan, rowSpan, styleKey, widget ->
                    val updated = PanelGridLogic.addTile(
                        tiles = layoutTiles,
                        kind = kind,
                        colSpan = colSpan,
                        rowSpan = rowSpan,
                        styleKey = styleKey,
                        widget = widget,
                    )
                    if (updated != null) {
                        saveLayout(updated)
                        showAddDialog = false
                    } else {
                        vm.notify("Sem espaço livre no Painel. Remova ou reduza um widget primeiro.")
                    }
                },
            )
        }
        editingGroupTile?.let { target ->
            AppGroupEditorDialog(
                initialPackages = InstalledAppsHelper.parseAppGroup(target.widget?.id.orEmpty()),
                initialLayout = target.widget?.layout,
                onDismiss = { editingGroupTile = null },
                onSave = { packages, layout ->
                    val encoded = InstalledAppsHelper.encodeAppGroup(packages)
                    val next = layoutTiles.map { t ->
                        if (t.uid == target.uid && t.widget != null) {
                            t.copy(widget = t.widget.copy(id = encoded, layout = layout))
                        } else t
                    }
                    saveLayout(next)
                    editingGroupTile = null
                    vm.notify("Apps do grupo atualizados.")
                },
            )
        }
        editingIconTile?.let { target ->
            val widget = target.widget
            if (widget != null) {
                val ent = if (widget.type == "entity") connection.entities.firstOrNull { it.id == widget.id } else null
                WidgetIconLabelEditorDialog(
                    isStatic = widget.type == "custom_static",
                    domain = ent?.domain,
                    initialIcon = widget.icon,
                    initialLabel = widget.displayName ?: ent?.name.orEmpty(),
                    initialEntityId = if (widget.type == "entity") widget.id else null,
                    entities = connection.entities,
                    onDismiss = { editingIconTile = null },
                    onSave = { iconKey, label, linkedEntityId ->
                        val next = layoutTiles.map { t ->
                            if (t.uid == target.uid && t.widget != null) {
                                val updatedWidget = if (linkedEntityId != null) {
                                    t.widget.copy(
                                        type = "entity",
                                        id = linkedEntityId,
                                        icon = iconKey,
                                        displayName = label,
                                    )
                                } else {
                                    t.widget.copy(
                                        type = "custom_static",
                                        id = "unlinked",
                                        icon = iconKey,
                                        displayName = label,
                                    )
                                }
                                t.copy(widget = updatedWidget)
                            } else t
                        }
                        saveLayout(next)
                        editingIconTile = null
                        vm.notify(if (linkedEntityId != null) "Dispositivo vinculado." else "Widget atualizado.")
                    },
                )
            }
        }
        stylingTile?.let { target ->
            val fallbackKey = target.styleKey ?: when (target.kind) {
                "room" -> "ambiente"
                "clock" -> "relogio"
                "weather" -> "clima"
                "camera" -> "cameras"
                "music" -> "musica"
                else -> "widget1"
            }
            val supportsBackdrop = target.kind in setOf("home_work", "home_casa", "home_weather", "weather")
            WidgetStyleDialog(
                initialStyle = target.cardStyle ?: config.cardStyle(fallbackKey),
                hasCustomStyle = target.cardStyle != null,
                supportsBackdropToggle = supportsBackdrop,
                initialUseLiquidGlass = target.useLiquidGlass,
                onUseLiquidGlass = {
                    saveLayout(layoutTiles.map {
                        if (it.uid == target.uid) it.copy(cardStyle = null, useLiquidGlass = true) else it
                    })
                    stylingTile = null
                    vm.notify("Widget configurado em Liquid Glass.")
                },
                onDismiss = { stylingTile = null },
                onResetDefault = {
                    saveLayout(layoutTiles.map {
                        if (it.uid == target.uid) it.copy(cardStyle = null, useLiquidGlass = false) else it
                    })
                    stylingTile = null
                    vm.notify("Aparência restaurada para o padrão.")
                },
                onSave = { newStyle ->
                    saveLayout(layoutTiles.map {
                        if (it.uid == target.uid) it.copy(cardStyle = newStyle, useLiquidGlass = true) else it
                    })
                    stylingTile = null
                    vm.notify("Aparência do widget atualizada.")
                },
            )
        }
        if (showTabsDialog) {
            PanelTabsEditorDialog(
                tabs = config.resolvedTabs(),
                onDismiss = { showTabsDialog = false },
                onUpdateTabs = { nextTabs -> vm.updateConfig { it.copy(tabs = nextTabs) } },
                onResetDefaults = {
                    vm.updateConfig { it.copy(tabs = null) }
                    vm.notify("Abas restauradas para o padrão.")
                },
            )
        }
        message?.let {
            LumiToast(it, Modifier.align(Alignment.BottomCenter)) { vm.clearMessage() }
        }
    }
}

internal fun deviceIcon(entity: HomeEntity): ImageVector = when (entity.domain) {
    "light" -> Icons.Rounded.Lightbulb
    "fan" -> Icons.Rounded.Air
    "climate" -> Icons.Rounded.Thermostat
    "cover" -> Icons.Rounded.Blinds
    "lock" -> Icons.Rounded.Lock
    else -> Icons.Rounded.Power
}

@Composable
private fun RoomOverview(room: String, page: Int, pages: Int, temperature: String?, outsideTemperature: Int?, devices: List<HomeEntity>, vm: LumiHomeViewModel,
                         modifier: Modifier, previous: () -> Unit, next: () -> Unit, open: () -> Unit) {
    val style = LocalCardStyle.current
    val ink = style.ink
    val climate = devices.filter { it.domain == "climate" }.let { list ->
        list.firstOrNull { it.available && it.ambient != null } ?: list.firstOrNull { it.available }
    }
    val measured = temperature?.toFloatOrNull()
    val estimated = if (room in setOf("Cozinha", "Sala") && measured == null && climate?.ambient == null) outsideTemperature else null
    Box(modifier.panelCard(style.background).panelSwipe(previous = previous, next = next)) {
        Column(Modifier.fillMaxSize().padding(10.dp), verticalArrangement = Arrangement.SpaceBetween) {
            Box(Modifier.fillMaxWidth().weight(1f)) {
                Row(
                    Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(5.dp),
                ) {
                    LumiLabel(room, 15, ink, true, Modifier.weight(1f).clickable(onClick = open))
                    RoundAction(Icons.Rounded.ChevronLeft, "Ambiente anterior", previous)
                    PageDots(page, pages, ink)
                    RoundAction(Icons.Rounded.ChevronRight, "Próximo ambiente", next)
                }
                // O arco usa também a altura do título, que fica livre no centro.
                if (climate != null) key(climate.id) {
                    ClimateDial(climate, measured ?: climate.ambient ?: estimated?.toFloat(), vm, estimated = estimated != null, modifier =
                        Modifier.align(Alignment.Center).fillMaxHeight())
                } else Column(Modifier.align(Alignment.Center).clickable(onClick = open),
                    horizontalAlignment = Alignment.CenterHorizontally) {
                    LumiLabel(degrees(measured ?: estimated?.toFloat()), 40, ink, true)
                    LumiLabel(when {
                        measured != null -> "Sensor ambiente"
                        estimated != null -> "Estimado"
                        else -> "Sensor indisponível"
                    }, 11, ink.copy(alpha = .8f))
                }
            }
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(5.dp)) {
                // O ar mostrado acima fica sempre entre os três: é aqui que ele liga e desliga.
                devices.sortedByDescending { it.id == climate?.id }.take(3).forEach { device ->
                    Box(Modifier.weight(1f)) { CompactDevice(device, vm) }
                }
                if (devices.isEmpty()) LumiLabel("Nenhum dispositivo neste ambiente", 12, ink)
            }
        }
    }
}

@Composable
private fun RoundAction(icon: ImageVector, label: String, action: () -> Unit) {
    val style = LocalCardStyle.current
    Box(Modifier.size(26.dp).clip(CircleShape).background(style.insetBackground)
        .clickable(onClick = action), contentAlignment = Alignment.Center) {
        Icon(icon, label, Modifier.size(17.dp), tint = style.ink)
    }
}

@Composable
private fun CompactDevice(device: HomeEntity, vm: LumiHomeViewModel) {
    val active = device.on || (device.domain == "climate" && device.available && device.state != "off")
    val style = LocalCardStyle.current
    val ink = if (active) style.activeInk else style.ink
    Row(Modifier.fillMaxWidth().clip(RoundedCornerShape(9.dp))
        .background(if (active) style.activeBackground else if (style.light) style.insetBackground else style.background)
        .clickable(enabled = device.available) { vm.toggle(device) }.padding(7.dp),
        verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
        Icon(deviceIcon(device), null, Modifier.size(16.dp), tint = if (active) panelAmber else ink)
        Column {
            LumiLabel(device.name, 11, ink, true)
            LumiLabel(if (!device.available) "Indisponível" else if (active) "Ligado" else "Desligado", 10, ink.copy(alpha = .75f))
        }
    }
}

@Composable
internal fun PanelDevice(
    device: HomeEntity, vm: LumiHomeViewModel, modifier: Modifier,
    icon: ImageVector = deviceIcon(device), displayName: String = device.name,
    iconKey: String = "automatico",
) {
    val scope = rememberCoroutineScope()
    var triggered by remember { mutableStateOf(false) }
    val isStatelessTrigger = device.domain in setOf("scene", "script", "automation")
    val isActive = when {
        device.domain == "lock" -> device.state == "unlocked"
        device.domain == "cover" -> device.state == "open" || device.state == "opening"
        isStatelessTrigger -> triggered
        else -> device.on || device.climateOn
    }
    var animToken by remember { mutableIntStateOf(0) }
    var animBurst by remember { mutableStateOf(false) }
    var prevActive by remember { mutableStateOf(isActive) }
    LaunchedEffect(isActive) {
        if (isActive != prevActive) {
            prevActive = isActive
            animToken += 1
        }
    }
    LaunchedEffect(animToken) {
        if (animToken > 0) {
            animBurst = true
            delay(3_000L)
            animBurst = false
        }
    }
    val style = LocalCardStyle.current
    val cardBg by animateColorAsState(
        targetValue = if (isActive) style.activeBackground else style.background,
        animationSpec = tween(durationMillis = 220),
        label = "deviceCardBg",
    )
    val ink by animateColorAsState(
        targetValue = if (isActive) style.activeInk else style.ink,
        animationSpec = tween(durationMillis = 220),
        label = "deviceCardInk",
    )
    val resolvedIcon = resolveSmartDeviceIconKey(iconKey, device.domain)

    BoxWithConstraints(
        modifier
            .panelCard(cardBg)
            .clickable(enabled = device.available) {
                animToken += 1
                when (device.domain) {
                    "lock" -> vm.command("lock", if (device.state == "locked") "unlock" else "lock", device.id)
                    "cover" -> vm.command(
                        "cover",
                        if (device.state == "open" || device.state == "opening") "close_cover" else "open_cover",
                        device.id,
                    )
                    "media_player" -> vm.command("media_player", if (device.on) "turn_off" else "turn_on", device.id)
                    "automation" -> {
                        vm.command("automation", "trigger", device.id)
                        scope.launch { triggered = true; delay(3_000L); triggered = false }
                    }
                    "scene", "script" -> {
                        vm.command(device.domain, "turn_on", device.id)
                        scope.launch { triggered = true; delay(3_000L); triggered = false }
                    }
                    else -> vm.toggle(device)
                }
            }
            .padding(10.dp),
        contentAlignment = Alignment.Center,
    ) {
        val showClimateStepper = device.domain == "climate" && isActive && maxWidth >= 145.dp && maxHeight >= 100.dp
        if (showClimateStepper) {
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(3.dp),
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(5.dp),
                ) {
                    SmartDeviceAnimatedIcon(
                        iconKey = resolvedIcon,
                        active = isActive,
                        animateMotion = animBurst,
                        color = ink,
                        backgroundColor = cardBg,
                        modifier = Modifier.size(20.dp),
                    )
                    Text(
                        text = displayName,
                        color = ink,
                        fontSize = 12.sp,
                        fontWeight = FontWeight.Bold,
                        maxLines = 1,
                        fontFamily = UrbanistFamily,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
                ClimateStepper(device, vm, ink, ink.copy(alpha = .12f))
                device.ambient?.let { LumiLabel("Ambiente ${degrees(it)}", 11, ink.copy(alpha = .8f)) }
            }
        } else {
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                SmartDeviceAnimatedIcon(
                    iconKey = resolvedIcon,
                    active = isActive,
                    animateMotion = animBurst,
                    color = ink,
                    backgroundColor = cardBg,
                    modifier = Modifier.size(38.dp),
                )
                Text(
                    text = displayName,
                    color = ink,
                    fontFamily = UrbanistFamily,
                    fontSize = 13.sp,
                    fontWeight = FontWeight.Bold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }
    }
}

@Composable
internal fun ClockCard(modifier: Modifier) {
    val timeFormat = remember { SimpleDateFormat("HH:mm", Locale.getDefault()) }
    val dateFormat = remember { SimpleDateFormat("EEEE, d 'de' MMMM", Locale.forLanguageTag("pt-BR")) }
    var instant by remember { mutableLongStateOf(System.currentTimeMillis()) }
    LaunchedEffect(Unit) {
        while (true) {
            instant = System.currentTimeMillis()
            delay(60_000L - System.currentTimeMillis() % 60_000L)
        }
    }
    val time = remember(instant) { timeFormat.format(Date(instant)) }
    val date = remember(instant) { dateFormat.format(Date(instant)) }
    val style = LocalCardStyle.current
    val ink = style.ink
    Box(modifier.panelCard(style.background).padding(10.dp)) {
        LumiLabel("Hora local", 11, ink, modifier = Modifier.align(Alignment.TopStart))
        LumiLabel(time, 34, ink, true, Modifier.align(Alignment.Center))
        LumiLabel(date.replaceFirstChar { it.uppercase() }, 10, ink.copy(alpha = .75f), modifier = Modifier.align(Alignment.BottomStart))
        Icon(Icons.Rounded.Schedule, null, Modifier.align(Alignment.TopEnd).size(16.dp), tint = ink)
    }
}

@Composable
private fun PanelWeather(weather: WeatherSnapshot?, picture: Boolean, modifier: Modifier, open: () -> Unit) {
    val style = LocalCardStyle.current
    val ink = if (picture) Color.White else style.ink
    Box(modifier.panelCard(style.background).clickable(onClick = open)) {
        if (picture) WeatherWidgetBackdrop(weather)
        Box(Modifier.fillMaxSize().padding(10.dp)) {
            Column(Modifier.align(Alignment.TopStart)) {
                LumiLabel(weather?.city ?: "Clima", 13, ink, true)
                LumiLabel(weather?.conditionLabel ?: "Aguardando previsão", 10, ink)
            }
            Icon(weatherIcon(weather), null, Modifier.align(Alignment.TopEnd).size(22.dp), tint = panelAmber)
            LumiLabel(weather?.let { "${it.tempC}°" } ?: "—", 28, ink, true, Modifier.align(Alignment.BottomStart))
            LumiLabel("Máx ${weather?.maxTempC ?: "—"}° · Mín ${weather?.minTempC ?: "—"}°", 10, ink,
                modifier = Modifier.align(Alignment.BottomEnd))
        }
    }
}

@Composable
private fun GlassMusicButton(
    icon: ImageVector,
    label: String,
    size: Dp,
    iconSize: Dp,
    primary: Boolean = false,
    onClick: () -> Unit,
) {
    val style = LocalCardStyle.current
    val fill = style.ink.copy(alpha = if (primary) 0.16f else 0.08f)
    val borderColor = style.ink.copy(alpha = if (primary) 0.58f else 0.28f)
    val borderWidth = if (primary) 1.5.dp else 1.dp
    Box(
        modifier = Modifier
            .size(size)
            .clip(CircleShape)
            .background(fill)
            .border(borderWidth, borderColor, CircleShape)
            .clickable(onClick = onClick),
        contentAlignment = Alignment.Center,
    ) {
        Icon(icon, label, Modifier.size(iconSize), tint = style.ink)
    }
}

@Composable
internal fun PanelMusic(playback: SpotifyPlayback?, vm: LumiHomeViewModel, modifier: Modifier, open: () -> Unit) {
    val style = LocalCardStyle.current
    val ink = style.ink
    var hasNotificationAccess by remember { mutableStateOf(vm.hasMediaNotificationAccess()) }
    LifecycleEventEffect(Lifecycle.Event.ON_RESUME) {
        hasNotificationAccess = vm.hasMediaNotificationAccess()
    }
    val title = playback?.trackName?.takeIf { it.isNotBlank() } ?: "Spotify"
    val artist = playback?.artistName?.takeIf { it.isNotBlank() }
    val subtitle = when {
        artist != null -> "$artist · Spotify"
        !hasNotificationAccess && playback == null -> null
        else -> "Sem reprodução"
    }
    val isPlaying = playback?.isPlaying == true

    BoxWithConstraints(modifier.panelCard(style.background).clickable(onClick = open)) {
        if (maxWidth >= 250.dp) {
            val compactHeight = maxHeight < 68.dp
            val artSize = (maxHeight - 20.dp).coerceIn(42.dp, 72.dp)
            val secondaryBtnSize = if (compactHeight) 32.dp else 36.dp
            val primaryBtnSize = if (compactHeight) 40.dp else 46.dp
            val secondaryIconSize = if (compactHeight) 18.dp else 20.dp
            val primaryIconSize = if (compactHeight) 22.dp else 24.dp

            Row(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(horizontal = 12.dp, vertical = 10.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                Box(
                    modifier = Modifier
                        .size(artSize)
                        .clip(RoundedCornerShape(12.dp))
                        .background(ink.copy(alpha = 0.12f))
                        .border(1.dp, ink.copy(alpha = 0.18f), RoundedCornerShape(12.dp)),
                    contentAlignment = Alignment.Center,
                ) {
                    val art = playback?.albumArtUrl
                    if (!art.isNullOrBlank()) {
                        AsyncImage(art, "Capa", Modifier.fillMaxSize(), contentScale = ContentScale.Crop)
                    } else {
                        Icon(Icons.Rounded.MusicNote, null, Modifier.size(artSize * 0.45f), tint = ink)
                    }
                }
                Column(
                    modifier = Modifier.weight(1f),
                    verticalArrangement = Arrangement.spacedBy(2.dp),
                ) {
                    Text(
                        text = title,
                        color = ink,
                        fontFamily = UrbanistFamily,
                        fontWeight = FontWeight.Bold,
                        fontSize = 16.sp,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                    if (subtitle == null) {
                        Text(
                            text = "Ativar acesso a notificações",
                            color = panelAmber,
                            fontFamily = UrbanistFamily,
                            fontSize = 12.sp,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.clickable { vm.openMediaNotificationAccessSettings() },
                        )
                    } else {
                        Text(
                            text = subtitle,
                            color = ink.copy(alpha = 0.75f),
                            fontFamily = UrbanistFamily,
                            fontSize = 12.sp,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                }
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    GlassMusicButton(
                        icon = Icons.Rounded.SkipPrevious,
                        label = "Anterior",
                        size = secondaryBtnSize,
                        iconSize = secondaryIconSize,
                    ) { vm.spotifyControl("faixa anterior") }
                    GlassMusicButton(
                        icon = if (isPlaying) Icons.Rounded.Pause else Icons.Rounded.PlayArrow,
                        label = "Reproduzir ou pausar",
                        size = primaryBtnSize,
                        iconSize = primaryIconSize,
                        primary = true,
                    ) { vm.spotifyControl(if (isPlaying) "pausar" else "tocar") }
                    GlassMusicButton(
                        icon = Icons.Rounded.SkipNext,
                        label = "Próxima",
                        size = secondaryBtnSize,
                        iconSize = secondaryIconSize,
                    ) { vm.spotifyControl("próxima faixa") }
                }
            }
        } else {
            Column(
                modifier = Modifier.fillMaxSize().padding(9.dp),
                verticalArrangement = Arrangement.SpaceBetween,
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(7.dp),
                ) {
                    Box(
                        modifier = Modifier
                            .size(34.dp)
                            .clip(RoundedCornerShape(8.dp))
                            .background(ink.copy(alpha = 0.12f))
                            .border(1.dp, ink.copy(alpha = 0.18f), RoundedCornerShape(8.dp)),
                        contentAlignment = Alignment.Center,
                    ) {
                        val art = playback?.albumArtUrl
                        if (!art.isNullOrBlank()) {
                            AsyncImage(art, "Capa", Modifier.fillMaxSize(), contentScale = ContentScale.Crop)
                        } else {
                            Icon(Icons.Rounded.MusicNote, null, Modifier.size(18.dp), tint = ink)
                        }
                    }
                    Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(1.dp)) {
                        Text(
                            text = title,
                            color = ink,
                            fontFamily = UrbanistFamily,
                            fontWeight = FontWeight.Bold,
                            fontSize = 13.sp,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                        if (subtitle == null) {
                            Text(
                                text = "Ativar acesso a notificações",
                                color = panelAmber,
                                fontFamily = UrbanistFamily,
                                fontSize = 10.sp,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.clickable { vm.openMediaNotificationAccessSettings() },
                            )
                        } else {
                            Text(
                                text = subtitle,
                                color = ink.copy(alpha = 0.75f),
                                fontFamily = UrbanistFamily,
                                fontSize = 10.sp,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }
                    }
                }
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceEvenly,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    GlassMusicButton(
                        icon = Icons.Rounded.SkipPrevious,
                        label = "Anterior",
                        size = 28.dp,
                        iconSize = 16.dp,
                    ) { vm.spotifyControl("faixa anterior") }
                    GlassMusicButton(
                        icon = if (isPlaying) Icons.Rounded.Pause else Icons.Rounded.PlayArrow,
                        label = "Reproduzir ou pausar",
                        size = 36.dp,
                        iconSize = 20.dp,
                        primary = true,
                    ) { vm.spotifyControl(if (isPlaying) "pausar" else "tocar") }
                    GlassMusicButton(
                        icon = Icons.Rounded.SkipNext,
                        label = "Próxima",
                        size = 28.dp,
                        iconSize = 16.dp,
                    ) { vm.spotifyControl("próxima faixa") }
                }
            }
        }
    }
}
