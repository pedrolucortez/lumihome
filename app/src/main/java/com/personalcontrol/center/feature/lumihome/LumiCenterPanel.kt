package com.personalcontrol.center.feature.lumihome

import androidx.activity.compose.BackHandler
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
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import coil3.compose.AsyncImage
import com.personalcontrol.center.R
import com.personalcontrol.center.domain.model.SpotifyPlayback
import com.personalcontrol.center.integrations.weather.WeatherSnapshot
import kotlinx.coroutines.delay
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
fun LumiCenterPanel(vm: LumiHomeViewModel, onModule: (String) -> Unit, onHome: () -> Unit) {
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
    BackHandler(enabled = editing) { editing = false }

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
        val styleKey = tile.styleKey ?: when (tile.kind) {
            "room" -> "ambiente"
            "clock" -> "relogio"
            "weather" -> "clima"
            "camera" -> "cameras"
            "music" -> "musica"
            else -> "widget1"
        }
        when (tile.kind) {
            "room" -> StyledCard(config, styleKey) {
                RoomOverview(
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
            }
            "clock" -> StyledCard(config, styleKey) { ClockCard(modifier) }
            "weather" -> StyledCard(config, styleKey) {
                PanelWeather(weather, "clima" !in config.panelCardOverrides, modifier) { onModule("clima") }
            }
            "camera" -> PanelCameraCarousel(cameras, vm, modifier) { onModule("cameras") }
            "music" -> StyledCard(config, styleKey) {
                PanelMusic(snapshot.spotify, vm, modifier) { onModule("musica") }
            }
            else -> StyledCard(config, styleKey) {
                PanelWidgetSlot(
                    widget = tile.widget,
                    entities = connection.entities,
                    vm = vm,
                    modifier = modifier,
                    openSettings = { onModule("config:widgets") },
                    onOpenModule = onModule,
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
                        onDone = { editing = false },
                    )
                } else {
                    Box(Modifier.fillMaxWidth(), contentAlignment = Alignment.Center) {
                        WeatherPill(weather, { onModule("clima") }, Modifier.align(Alignment.CenterStart), showRange = true)
                        HomeTabs("painel", onPanel = {}, onTimer = { onModule("timer") }, onMusic = { onModule("musica") }, onHome = onHome)
                        SettingsAction(
                            modifier = Modifier.align(Alignment.CenterEnd),
                            onLongClick = {
                                haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                                editing = true
                            },
                            onClick = { onModule("config") },
                        )
                    }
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
                                    Box(
                                        modifier = Modifier
                                            .align(Alignment.TopStart)
                                            .padding(4.dp)
                                            .size(28.dp)
                                            .clip(CircleShape)
                                            .background(Color(0xE6343838))
                                            .border(1.dp, Color.White.copy(alpha = 0.45f), CircleShape)
                                            .clickable { saveLayout(PanelGridLogic.removeTile(layoutTiles, tile.uid)) },
                                        contentAlignment = Alignment.Center,
                                    ) {
                                        Icon(Icons.Rounded.Remove, "Remover widget", Modifier.size(16.dp), tint = Color.White)
                                    }
                                    Box(
                                        modifier = Modifier
                                            .align(Alignment.BottomEnd)
                                            .padding(4.dp)
                                            .clip(CircleShape)
                                            .background(Color(0xE61B2322))
                                            .border(1.dp, Color.White.copy(alpha = 0.45f), CircleShape)
                                            .clickable {
                                                val next = PanelGridLogic.cycleResizeTile(layoutTiles, tile.uid)
                                                if (next != null) saveLayout(next)
                                                else vm.notify("Sem espaço livre para redimensionar.")
                                            }
                                            .padding(horizontal = 8.dp, vertical = 4.dp),
                                    ) {
                                        LumiLabel("${tile.colSpan}×${tile.rowSpan}", 11, Color.White, true)
                                    }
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
    Box(modifier.panelCard(style.background).panelSwipe(previous, next)) {
        Column(Modifier.fillMaxSize().padding(10.dp), verticalArrangement = Arrangement.SpaceBetween) {
            Box(Modifier.fillMaxWidth().weight(1f)) {
                Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                    LumiLabel(room, 15, ink, true, Modifier.weight(1f).clickable(onClick = open))
                    PageDots(page, pages, ink)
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
) {
    val active = device.on || device.climateOn
    val style = LocalCardStyle.current
    val ink = if (active) style.activeInk else style.ink
    Box(modifier.panelCard(if (active) style.activeBackground else style.background)
        .clickable(enabled = device.available) {
            if (device.domain == "lock") vm.command("lock", if (device.state == "locked") "unlock" else "lock", device.id)
            else if (device.domain == "cover" || device.domain == "media_player")
                vm.command(device.domain, if (device.domain == "cover") {
                    if (device.state == "open" || device.state == "opening") "close_cover" else "open_cover"
                } else if (device.on) "turn_off" else "turn_on", device.id)
            else if (device.domain == "automation") vm.command("automation", "trigger", device.id)
            else vm.toggle(device)
        }, contentAlignment = Alignment.Center) {
        if (device.domain == "climate") Column(Modifier.padding(horizontal = 6.dp),
            horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                Icon(icon, null, Modifier.size(15.dp), tint = if (active) panelAmber else ink)
                androidx.compose.material3.Text(displayName, color = ink, fontSize = 12.sp, maxLines = 1,
                    fontFamily = com.personalcontrol.center.core.design.UrbanistFamily,
                    overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis)
            }
            if (active) ClimateStepper(device, vm, ink, ink.copy(alpha = .12f))
            else LumiLabel(if (device.available) "Desligado" else "Indisponível", 16, ink, true)
            device.ambient?.let { LumiLabel("Ambiente ${degrees(it)}", 11, ink.copy(alpha = .8f)) }
        } else Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(3.dp)) {
            Icon(icon, null, Modifier.size(23.dp), tint = if (active) panelAmber else ink)
            LumiLabel(displayName, 13, ink, true)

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
internal fun PanelMusic(playback: SpotifyPlayback?, vm: LumiHomeViewModel, modifier: Modifier, open: () -> Unit) {
    val style = LocalCardStyle.current
    val ink = style.ink
    BoxWithConstraints(modifier.panelCard(style.background).clickable(onClick = open).padding(7.dp)) {
        val showHeading = maxHeight >= 110.dp
        Column(Modifier.fillMaxSize(), verticalArrangement = Arrangement.SpaceBetween) {
            if (showHeading) LumiLabel("Controle", 10, ink)
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(5.dp)) {
                Box(Modifier.size(26.dp).clip(RoundedCornerShape(5.dp)).background(ink.copy(alpha = .13f)),
                    contentAlignment = Alignment.Center) {
                    val art = playback?.albumArtUrl
                    if (!art.isNullOrBlank()) AsyncImage(art, "Capa", Modifier.fillMaxSize(), contentScale = ContentScale.Crop)
                    else Icon(Icons.Rounded.MusicNote, null, Modifier.size(16.dp), tint = ink)
                }
                Column(Modifier.weight(1f)) {
                    androidx.compose.material3.Text(playback?.trackName ?: "Spotify", color = ink,
                        fontSize = 12.sp, maxLines = 1, overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis)
                    androidx.compose.material3.Text(playback?.artistName ?: "Sem reprodução", color = ink.copy(alpha = .75f),
                        fontSize = 10.sp, maxLines = 1, overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis)
                }
            }
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceEvenly, verticalAlignment = Alignment.CenterVertically) {
                RoundAction(Icons.Rounded.SkipPrevious, "Anterior") { vm.spotifyControl("faixa anterior") }
                RoundAction(if (playback?.isPlaying == true) Icons.Rounded.Pause else Icons.Rounded.PlayArrow, "Reproduzir ou pausar") {
                    vm.spotifyControl(if (playback?.isPlaying == true) "pausar" else "tocar")
                }
                RoundAction(Icons.Rounded.SkipNext, "Próxima") { vm.spotifyControl("próxima faixa") }
            }
        }
    }
}
