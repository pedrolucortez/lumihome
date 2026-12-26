package com.personalcontrol.center.feature.lumihome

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
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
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
private val panelGlass = Color(0xFF132522).copy(alpha = .76f)
private val panelEdge = Color.White.copy(alpha = .22f)
private val panelAmber = Color(0xFFFFAB19)
internal fun Modifier.panelCard(color: Color = panelGlass) =
    clip(panelShape).background(color).border(1.dp, panelEdge, panelShape)

@Composable
fun LumiCenterPanel(vm: LumiHomeViewModel, onModule: (String) -> Unit, onHome: () -> Unit) {
    LiveHome(vm)
    val connection by vm.connection.collectAsStateWithLifecycle()
    val config by vm.config.collectAsStateWithLifecycle()
    val weather by vm.weather.collectAsStateWithLifecycle()
    val snapshot by vm.snapshot.collectAsStateWithLifecycle()
    val orderedRooms = remember { listOf("Cozinha", "Sala", "Quarto", "Escritório") }
    var roomIndex by remember { mutableIntStateOf(0) }
    val room = orderedRooms[roomIndex]
    val roomDevices = remember(connection.entities, config, room) {
        roomEntities(connection.entities, room, config).filter { it.domain in setOf("light", "switch", "climate", "fan", "cover") }
    }
    val sensor = remember(connection.entities, room) {
        connection.entities.firstOrNull {
            it.domain == "sensor" && normalized(it.name + " " + it.id).contains(normalized(room)) &&
                it.attributes["device_class"]?.jsonPrimitive?.content == "temperature" && it.available
        }
    }
    val widgets = remember(connection.entities, config) {
        config.panelWidgets ?: automaticPanelWidgets(connection.entities, config)
    }
    val cameras = remember(connection.entities, vm) {
        val homeCameras = connection.entities.filter { it.domain == "camera" }.sortedBy { it.name }
            .map { PanelCameraSource(it.id, it.name, entity = it) }
        val tapo = vm.tapoCameras().map { PanelCameraSource("tapo:" + it.host, it.name, tapo = it) }
        homeCameras + tapo
    }
    Box(Modifier.fillMaxSize().clip(RoundedCornerShape(22.dp))) {
        BoxWithConstraints(Modifier.fillMaxSize().padding(12.dp)) {
            val landscape = maxWidth >= 600.dp && maxHeight >= 260.dp
            Column(Modifier.fillMaxSize(), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Box(Modifier.fillMaxWidth(), contentAlignment = Alignment.Center) {
                    WeatherPill(weather, { onModule("clima") }, Modifier.align(Alignment.CenterStart))
                    HomeTabs("painel", onPanel = {}, onTimer = { onModule("timer") }, onMusic = { onModule("musica") }, onHome = onHome)
                    SettingsAction(Modifier.align(Alignment.CenterEnd)) { onModule("config") }
                }
                if (landscape) {
                    Column(Modifier.fillMaxWidth().weight(1f), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Row(Modifier.fillMaxWidth().weight(2.05f), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            RoomOverview(room, sensor?.state, roomDevices, vm, Modifier.weight(2f).fillMaxHeight(),
                                previous = { roomIndex = (roomIndex + orderedRooms.size - 1) % orderedRooms.size },
                                next = { roomIndex = (roomIndex + 1) % orderedRooms.size }, open = { onModule("casa") })
                            Column(Modifier.weight(2f).fillMaxHeight(), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                Row(Modifier.fillMaxWidth().weight(1f), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                    ClockCard(Modifier.weight(1f).fillMaxHeight())
                                    PanelWeather(weather, Modifier.weight(1f).fillMaxHeight()) { onModule("clima") }
                                }
                                Row(Modifier.fillMaxWidth().weight(1f), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                    PanelCameraCarousel(cameras, vm, Modifier.weight(1f).fillMaxHeight()) { onModule("cameras") }
                                    PanelMusic(snapshot.spotify, vm, Modifier.weight(1f).fillMaxHeight()) { onModule("musica") }
                                }
                            }
                        }
                        Row(Modifier.fillMaxWidth().weight(1f), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            repeat(4) { index ->
                                PanelWidgetSlot(widgets.getOrNull(index), connection.entities, vm,
                                    Modifier.weight(1f).fillMaxHeight()) { onModule("config:painel") }
                            }
                        }
                    }
                } else {
                    Column(Modifier.fillMaxWidth().weight(1f).verticalScroll(rememberScrollState()),
                        verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        RoomOverview(room, sensor?.state, roomDevices, vm, Modifier.fillMaxWidth().height(190.dp),
                            previous = { roomIndex = (roomIndex + orderedRooms.size - 1) % orderedRooms.size },
                            next = { roomIndex = (roomIndex + 1) % orderedRooms.size }, open = { onModule("casa") })
                        Row(Modifier.fillMaxWidth().height(120.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            ClockCard(Modifier.weight(1f).fillMaxHeight())
                            PanelWeather(weather, Modifier.weight(1f).fillMaxHeight()) { onModule("clima") }
                        }
                        Row(Modifier.fillMaxWidth().height(120.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            PanelCameraCarousel(cameras, vm, Modifier.weight(1f).fillMaxHeight()) { onModule("cameras") }
                            PanelMusic(snapshot.spotify, vm, Modifier.weight(1f).fillMaxHeight()) { onModule("musica") }
                        }
                        repeat(4) { index ->
                            PanelWidgetSlot(widgets.getOrNull(index), connection.entities, vm,
                                Modifier.fillMaxWidth().height(90.dp)) { onModule("config:painel") }
                        }
                    }
                }
            }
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
private fun RoomOverview(room: String, temperature: String?, devices: List<HomeEntity>, vm: LumiHomeViewModel,
                         modifier: Modifier, previous: () -> Unit, next: () -> Unit, open: () -> Unit) {
    Box(modifier.panelCard(Color(0xFF416660).copy(alpha = .73f)).panelSwipe(previous, next)) {
        Column(Modifier.fillMaxSize().padding(10.dp), verticalArrangement = Arrangement.SpaceBetween) {
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                LumiLabel(room, 15, Color.White, true, Modifier.weight(1f).clickable(onClick = open))
                RoundAction(Icons.Rounded.ChevronLeft, "Ambiente anterior", previous)
                LumiLabel("  •  ", 12, Color.White)
                RoundAction(Icons.Rounded.ChevronRight, "Próximo ambiente", next)
            }
            Column(Modifier.align(Alignment.CenterHorizontally).clickable(onClick = open),
                horizontalAlignment = Alignment.CenterHorizontally) {
                LumiLabel(temperature?.toFloatOrNull()?.toInt()?.let { "$it°" } ?: "—°", 40, Color.White, true)
                LumiLabel(if (temperature == null) "Sensor indisponível" else "Sensor ambiente", 11, Color.White.copy(alpha = .8f))
            }
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(5.dp)) {
                devices.take(3).forEach { device ->
                    Box(Modifier.weight(1f)) { CompactDevice(device, vm) }
                }
                if (devices.isEmpty()) LumiLabel("Nenhum dispositivo neste ambiente", 12, Color.White)
            }
        }
    }
}

@Composable
private fun RoundAction(icon: ImageVector, label: String, action: () -> Unit) {
    Box(Modifier.size(26.dp).clip(CircleShape).background(Color.Black.copy(alpha = .24f))
        .clickable(onClick = action), contentAlignment = Alignment.Center) {
        Icon(icon, label, Modifier.size(17.dp), tint = Color.White)
    }
}

@Composable
private fun CompactDevice(device: HomeEntity, vm: LumiHomeViewModel) {
    val active = device.on || (device.domain == "climate" && device.available && device.state != "off")
    val ink = if (active) Color(0xFF182321) else Color.White
    Row(Modifier.fillMaxWidth().clip(RoundedCornerShape(9.dp))
        .background(if (active) Color.White.copy(alpha = .85f) else panelGlass)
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
    val active = device.on
    val ink = if (active) Color(0xFF182321) else Color.White
    Box(modifier.panelCard(if (active) Color.White.copy(alpha = .86f) else panelGlass)
        .clickable(enabled = device.available) {
            if (device.domain == "lock") vm.command("lock", if (device.state == "locked") "unlock" else "lock", device.id)
            else if (device.domain == "cover" || device.domain == "media_player")
                vm.command(device.domain, if (device.domain == "cover") {
                    if (device.state == "open" || device.state == "opening") "close_cover" else "open_cover"
                } else if (device.on) "turn_off" else "turn_on", device.id)
            else if (device.domain == "automation") vm.command("automation", "trigger", device.id)
            else vm.toggle(device)
        }, contentAlignment = Alignment.Center) {
        Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(3.dp)) {
            Icon(icon, null, Modifier.size(23.dp), tint = if (active) panelAmber else ink)
            LumiLabel(displayName, 13, ink, true)

        }
    }
}

@Composable
private fun ClockCard(modifier: Modifier) {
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
    Box(modifier.panelCard().padding(10.dp)) {
        LumiLabel("Hora local", 11, Color.White, modifier = Modifier.align(Alignment.TopStart))
        LumiLabel(time, 34, Color.White, true, Modifier.align(Alignment.Center))
        LumiLabel(date.replaceFirstChar { it.uppercase() }, 10, Color.White.copy(alpha = .75f), modifier = Modifier.align(Alignment.BottomStart))
        Icon(Icons.Rounded.Schedule, null, Modifier.align(Alignment.TopEnd).size(16.dp), tint = Color.White)
    }
}

@Composable
private fun PanelWeather(weather: WeatherSnapshot?, modifier: Modifier, open: () -> Unit) {
    Box(modifier.clip(panelShape).background(panelGlass).border(1.dp, panelEdge, panelShape)
        .clickable(onClick = open)) {
        WeatherWidgetBackdrop(weather)
        Box(Modifier.fillMaxSize().padding(10.dp)) {
            Column(Modifier.align(Alignment.TopStart)) {
                LumiLabel(weather?.city ?: "Clima", 13, Color.White, true)
                LumiLabel(weather?.conditionLabel ?: "Aguardando previsão", 10, Color.White)
            }
            Icon(weatherIcon(weather), null, Modifier.align(Alignment.TopEnd).size(22.dp), tint = panelAmber)
            LumiLabel(weather?.let { "${it.tempC}°" } ?: "—", 28, Color.White, true, Modifier.align(Alignment.BottomStart))
            LumiLabel("Máx ${weather?.maxTempC ?: "—"}° · Mín ${weather?.minTempC ?: "—"}°", 10, Color.White,
                modifier = Modifier.align(Alignment.BottomEnd))
        }
    }
}

@Composable
private fun PanelMusic(playback: SpotifyPlayback?, vm: LumiHomeViewModel, modifier: Modifier, open: () -> Unit) {
    BoxWithConstraints(modifier.panelCard().clickable(onClick = open).padding(7.dp)) {
        val showHeading = maxHeight >= 110.dp
        Column(Modifier.fillMaxSize(), verticalArrangement = Arrangement.SpaceBetween) {
            if (showHeading) LumiLabel("Controle", 10, Color.White)
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(5.dp)) {
                Box(Modifier.size(26.dp).clip(RoundedCornerShape(5.dp)).background(Color.White.copy(alpha = .13f)),
                    contentAlignment = Alignment.Center) {
                    val art = playback?.albumArtUrl
                    if (!art.isNullOrBlank()) AsyncImage(art, "Capa", Modifier.fillMaxSize(), contentScale = ContentScale.Crop)
                    else Icon(Icons.Rounded.MusicNote, null, Modifier.size(16.dp), tint = Color.White)
                }
                Column(Modifier.weight(1f)) {
                    androidx.compose.material3.Text(playback?.trackName ?: "Spotify", color = Color.White,
                        fontSize = 12.sp, maxLines = 1, overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis)
                    androidx.compose.material3.Text(playback?.artistName ?: "Sem reprodução", color = Color.White.copy(alpha = .75f),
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
