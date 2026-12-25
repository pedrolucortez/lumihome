package com.personalcontrol.center.feature.lumihome

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.horizontalScroll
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
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import coil3.compose.AsyncImage
import com.personalcontrol.center.R
import com.personalcontrol.center.core.design.UrbanistFamily
import com.personalcontrol.center.domain.model.CalendarEvent
import com.personalcontrol.center.domain.model.SpotifyPlayback
import com.personalcontrol.center.integrations.spotify.SpotifyControlAction
import kotlinx.coroutines.delay
import java.text.Normalizer
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

internal val LumiBg = Color.Black
internal val LumiSurface = Color(0xFF181B25)
internal val LumiCard = Color(0xFF1C1F29)
internal val LumiBorder = Color(0xFF32343F)
internal val LumiPrimary = Color(0xFFADC6FF)
internal val LumiInk = Color(0xFF002E6A)
internal val LumiText = Color(0xFFE0E2EF)
internal val LumiMuted = Color(0xFFC9C4D8)

private data class MenuItem(val id: String, val label: String, val icon: ImageVector)
private val menu = listOf(
    MenuItem("inicio", "Início", Icons.Rounded.Home),
    MenuItem("casa", "Casa", Icons.Rounded.Devices),
    MenuItem("automacoes", "Automações", Icons.Rounded.Bolt),
    MenuItem("cameras", "Câmeras", Icons.Rounded.Videocam),
    MenuItem("agenda", "Agenda", Icons.Rounded.CalendarMonth),
    MenuItem("trabalho", "Trabalho", Icons.Rounded.WorkOutline),
    MenuItem("musica", "Música", Icons.Rounded.MusicNote),
    MenuItem("saude", "Saúde", Icons.Rounded.FitnessCenter),
    MenuItem("rotinas", "Rotinas", Icons.Rounded.Autorenew),
    MenuItem("config", "Config", Icons.Rounded.Settings),
)
internal val rooms = listOf("Sala", "Quarto", "Cozinha", "Escritório")
internal val roomImages = listOf(R.drawable.lumi_room_1, R.drawable.lumi_room_2, R.drawable.lumi_room_3, R.drawable.lumi_room_4)
internal val cameraImages = listOf(R.drawable.lumi_camera_1, R.drawable.lumi_camera_2, R.drawable.lumi_camera_3, R.drawable.lumi_camera_4)
internal val quickScenes = listOf("Cheguei em casa", "Modo foco", "Academia", "Hora de dormir", "Sair de casa")
internal fun normalized(s: String) = Normalizer.normalize(s.lowercase(Locale.ROOT), Normalizer.Form.NFD)
    .replace(Regex("\\p{M}+"), "")

@Composable
internal fun LumiLabel(text: String, size: Int = 13, color: Color = LumiText, bold: Boolean = false, modifier: Modifier = Modifier) {
    Text(text, modifier = modifier, fontFamily = UrbanistFamily, fontSize = size.sp,
        fontWeight = if (bold) FontWeight.SemiBold else FontWeight.Medium, color = color,
        maxLines = 2, overflow = TextOverflow.Ellipsis)
}

@Composable
internal fun LumiChip(label: String, selected: Boolean = false, icon: ImageVector? = null, onClick: () -> Unit) {
    Row(
        Modifier.clip(RoundedCornerShape(30.dp)).background(if (selected) LumiPrimary else LumiCard)
            .border(1.dp, if (selected) LumiPrimary else LumiBorder, RoundedCornerShape(30.dp))
            .clickable(onClick = onClick).padding(horizontal = 11.dp, vertical = 7.dp),
        verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(5.dp),
    ) {
        if (icon != null) Icon(icon, null, Modifier.size(15.dp), tint = if (selected) LumiInk else LumiPrimary)
        LumiLabel(label, 12, if (selected) LumiInk else LumiText, true)
    }
}

@Composable
fun LumiDrawer(open: Boolean, onClose: () -> Unit, onHome: () -> Unit, onModule: (String) -> Unit, onPanel: () -> Unit) {
    AnimatedVisibility(open, enter = fadeIn(tween(180)), exit = fadeOut(tween(160))) {
        Box(Modifier.fillMaxSize().background(Color.Black.copy(alpha = 0.55f)).clickable { onClose() })
    }
    AnimatedVisibility(open, enter = slideInHorizontally(tween(230)) { -it }, exit = slideOutHorizontally(tween(200)) { -it }) {
        Column(
            Modifier.fillMaxHeight().width(210.dp).background(LumiSurface)
                .pointerInput(Unit) {
                    var dx = 0f
                    detectHorizontalDragGestures(
                        onDragStart = { dx = 0f },
                        onHorizontalDrag = { _, amount -> dx += amount },
                        onDragEnd = { if (dx < -60.dp.toPx()) onClose() },
                    )
                }.verticalScroll(rememberScrollState()).padding(9.dp),
            verticalArrangement = Arrangement.spacedBy(3.dp),
        ) {
            Row(
                Modifier.clip(RoundedCornerShape(30.dp)).background(LumiPrimary)
                    .clickable { onModule("voz") }.padding(horizontal = 11.dp, vertical = 7.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(5.dp),
            ) {
                Image(painterResource(R.drawable.lume_app_icon_1798169763642), null,
                    Modifier.size(20.dp).clip(CircleShape), contentScale = ContentScale.Crop)
                LumiLabel("Lumi", 12, LumiInk, true)
            }
            Spacer(Modifier.height(5.dp))
            menu.forEach { item ->
                Row(
                    Modifier.fillMaxWidth().clip(RoundedCornerShape(10.dp))
                        .background(if (item.id == "inicio") LumiPrimary.copy(alpha = 0.14f) else Color.Transparent)
                        .clickable {
                            when (item.id) {
                                "inicio" -> onHome()
                                "trabalho" -> onPanel()
                                else -> onModule(item.id)
                            }
                        }.padding(horizontal = 9.dp, vertical = 7.dp),
                    verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(9.dp),
                ) {
                    Icon(item.icon, null, Modifier.size(17.dp), tint = if (item.id == "inicio") LumiPrimary else LumiMuted)
                    LumiLabel(item.label, 13, if (item.id == "inicio") LumiPrimary else LumiMuted, modifier = Modifier.weight(1f))
                }
            }
        }
    }
}

@Composable
internal fun LiveHome(viewModel: LumiHomeViewModel) {
    val connection by viewModel.connection.collectAsStateWithLifecycle()
    val config by viewModel.config.collectAsStateWithLifecycle()
    LaunchedEffect(connection.configured, config.refreshSeconds) {
        while (connection.configured) { delay(config.refreshSeconds.coerceAtLeast(5) * 1_000L); viewModel.refresh() }
    }
}

@Composable
internal fun currentTime(): Long {
    var now by remember { mutableLongStateOf(System.currentTimeMillis()) }
    LaunchedEffect(Unit) { while (true) { delay(30_000); now = System.currentTimeMillis() } }
    return now
}

@Composable
internal fun LumiMenuButton(onMenu: () -> Unit) {
    Box(Modifier.size(36.dp).clip(CircleShape).background(LumiSurface).clickable(onClick = onMenu),
        contentAlignment = Alignment.Center) {
        Icon(Icons.Rounded.Menu, "Abrir menu lateral", Modifier.size(21.dp), tint = LumiPrimary)
    }
}

@Composable
fun LumiHomeScreen(viewModel: LumiHomeViewModel, onMenu: () -> Unit, onModule: (String) -> Unit) {
    LiveHome(viewModel)
    val connection by viewModel.connection.collectAsStateWithLifecycle()
    val snapshot by viewModel.snapshot.collectAsStateWithLifecycle()
    val weather by viewModel.weather.collectAsStateWithLifecycle()
    val now = currentTime()
    val locale = Locale.forLanguageTag("pt-BR")
    val hour = remember(now) { java.util.Calendar.getInstance().apply { timeInMillis = now }.get(java.util.Calendar.HOUR_OF_DAY) }
    val greeting = when (hour) { in 5..11 -> "Bom dia"; in 12..17 -> "Boa tarde"; else -> "Boa noite" }
    val date = remember(now) { SimpleDateFormat("HH:mm • EEE, d MMM", locale).format(Date(now)).replace(".", "") }
    val humidity = connection.entities.firstOrNull { it.domain == "sensor" && it.name.contains("Sala", true) &&
        it.attributes["device_class"]?.toString()?.contains("humidity") == true }
    val endOfDay = remember(now / 60_000) {
        java.time.LocalDate.now().plusDays(1).atStartOfDay(java.time.ZoneId.systemDefault()).toInstant().toEpochMilli()
    }
    val events = snapshot.calendarEvents.filter { it.endTimeMs > now && it.startTimeMs < endOfDay }
        .sortedBy { it.startTimeMs }.take(3)
    val message by viewModel.message.collectAsStateWithLifecycle()
    Box(Modifier.fillMaxSize().background(LumiBg)) {
        Column(Modifier.fillMaxSize().padding(12.dp),
            verticalArrangement = Arrangement.spacedBy(9.dp)) {
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                LumiMenuButton(onMenu)
                Column(Modifier.weight(1f)) {
                    LumiLabel(greeting, 21, bold = true)
                    LumiLabel(listOfNotNull(date, weather?.let { "Clima " + it.tempC + "°C" },
                        humidity?.let { "Sala " + it.state + "%" }).joinToString(" • "), 12, LumiMuted)
                }
                Box(Modifier.size(36.dp).clip(CircleShape).background(LumiSurface).clickable { onModule("config") },
                    contentAlignment = Alignment.Center) {
                    Icon(Icons.Rounded.Settings, "Configurações", Modifier.size(19.dp), tint = LumiPrimary)
                }
            }
            Column(
                Modifier.fillMaxWidth().weight(1f).verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(9.dp),
            ) {
            Row(Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(7.dp)) {
                quickScenes.forEachIndexed { index, scene ->
                    val icon = listOf(Icons.Rounded.Home, Icons.Rounded.CenterFocusStrong, Icons.Rounded.FitnessCenter,
                        Icons.Rounded.Bedtime, Icons.Rounded.DoorFront)[index]
                    LumiChip(scene, selected = index == 0, icon = icon) { viewModel.scene(scene) }
                }
            }
            BoxWithConstraints(Modifier.fillMaxWidth()) {
                if (maxWidth >= 650.dp) {
                    Row(horizontalArrangement = Arrangement.spacedBy(9.dp)) {
                        RoomGrid(connection, viewModel, onModule, Modifier.weight(7f))
                        HomeSide(events, snapshot.spotify, viewModel, onModule, Modifier.weight(5f))
                    }
                } else {
                    Column(verticalArrangement = Arrangement.spacedBy(9.dp)) {
                        RoomGrid(connection, viewModel, onModule, Modifier.fillMaxWidth())
                        HomeSide(events, snapshot.spotify, viewModel, onModule, Modifier.fillMaxWidth())
                    }
                }
            }
            if (!connection.connected) {
                LumiChip(if (connection.configured) "Reconectar à casa" else "Conectar Home Assistant",
                    icon = Icons.Rounded.Link) { onModule("config") }
            }
            }
        }
        message?.let {
            Box(Modifier.align(Alignment.BottomCenter).padding(12.dp).clip(RoundedCornerShape(14.dp))
                .background(LumiCard).clickable { viewModel.clearMessage() }.padding(12.dp)) { LumiLabel(it) }
        }
    }
}

@Composable
private fun RoomGrid(connection: HomeConnection, vm: LumiHomeViewModel, onModule: (String) -> Unit, modifier: Modifier) {
    val config by vm.config.collectAsStateWithLifecycle()
    Column(modifier, verticalArrangement = Arrangement.spacedBy(8.dp)) {
        rooms.chunked(2).forEachIndexed { rowIndex, row ->
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                row.forEachIndexed { col, room ->
                    val entities = roomEntities(connection.entities, room, config).filter { it.available }
                    val active = entities.count { it.on }
                    Box(Modifier.weight(1f).height(128.dp).clip(RoundedCornerShape(23.dp))
                        .background(LumiCard).border(1.dp, LumiBorder, RoundedCornerShape(23.dp))
                        .clickable { onModule("casa:" + room) }) {
                        Image(painterResource(roomImages[rowIndex * 2 + col]), null, Modifier.fillMaxSize(), contentScale = ContentScale.Crop)
                        Box(Modifier.fillMaxSize().background(Brush.verticalGradient(
                            listOf(Color.Black.copy(alpha = 0.15f), Color.Black.copy(alpha = 0.86f)))))
                        Row(Modifier.align(Alignment.BottomCenter).fillMaxWidth().padding(10.dp),
                            verticalAlignment = Alignment.Bottom, horizontalArrangement = Arrangement.SpaceBetween) {
                            Column(Modifier.weight(1f)) {
                                LumiLabel(room, 16, bold = true)
                                LumiLabel(if (!connection.connected) "Sem conexão" else if (entities.isEmpty()) "Sem dispositivos"
                                    else "$active ativos · " + entities.size + " disp.", 11, LumiMuted)
                            }
                            Box(Modifier.size(32.dp).clip(CircleShape).background(if (active > 0) LumiPrimary else LumiCard)
                                .clickable {
                                    val controllable = entities.filter { it.domain in setOf("light", "switch", "fan") }
                                    if (controllable.isEmpty()) vm.notify("Nenhuma luz ou tomada conectada em " + room)
                                    else controllable.forEach { vm.command(it.domain, if (active > 0) "turn_off" else "turn_on", it.id) }
                                }, contentAlignment = Alignment.Center) {
                                Icon(Icons.Rounded.PowerSettingsNew, "Alternar " + room, Modifier.size(18.dp),
                                    tint = if (active > 0) LumiInk else LumiText)
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun HomeSide(events: List<CalendarEvent>, playback: SpotifyPlayback?, vm: LumiHomeViewModel,
                     onModule: (String) -> Unit, modifier: Modifier) {
    Column(modifier, verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Column(Modifier.fillMaxWidth().clip(RoundedCornerShape(23.dp)).background(LumiSurface)
            .border(1.dp, LumiBorder, RoundedCornerShape(23.dp)).padding(12.dp),
            verticalArrangement = Arrangement.spacedBy(7.dp)) {
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                LumiLabel("Agenda de hoje", 16, bold = true)
                LumiLabel("Ver tudo", 11, LumiPrimary, modifier = Modifier.clickable { onModule("agenda") })
            }
            if (events.isEmpty()) LumiLabel("Nenhum compromisso próximo", 12, LumiMuted)
            events.forEach { event ->
                val time = if (event.isAllDay) "Dia todo" else SimpleDateFormat("HH:mm", Locale.getDefault()).format(Date(event.startTimeMs))
                LumiLabel(time + "  " + event.title, 12, LumiText, modifier = Modifier.fillMaxWidth()
                    .clip(RoundedCornerShape(18.dp)).background(LumiCard).clickable { onModule("agenda") }.padding(8.dp))
            }
        }
        HomeSpotifyCard(playback, vm) { onModule("musica") }
    }
}

@Composable
private fun HomeSpotifyCard(playback: SpotifyPlayback?, vm: LumiHomeViewModel, onOpen: () -> Unit) {
    val playing = playback?.isPlaying == true
    Row(
        Modifier.fillMaxWidth().clip(RoundedCornerShape(22.dp)).background(LumiSurface)
            .border(1.dp, LumiBorder, RoundedCornerShape(22.dp))
            .pointerInput(vm) {
                var total = 0f
                detectHorizontalDragGestures(
                    onDragStart = { total = 0f },
                    onHorizontalDrag = { _, delta -> total += delta },
                    onDragEnd = {
                        if (kotlin.math.abs(total) >= 48.dp.toPx()) {
                            vm.spotify(if (total < 0) SpotifyControlAction.NEXT else SpotifyControlAction.PREVIOUS)
                        }
                        total = 0f
                    },
                    onDragCancel = { total = 0f },
                )
            }
            .clickable { vm.spotify(if (playing) SpotifyControlAction.PAUSE else SpotifyControlAction.PLAY) }
            .padding(10.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(9.dp),
    ) {
        Box(Modifier.size(46.dp).clip(RoundedCornerShape(7.dp)).background(LumiCard),
            contentAlignment = Alignment.Center) {
            val art = playback?.albumArtUrl?.takeIf { it.isNotBlank() }
            if (art != null) AsyncImage(art, "Capa do álbum", Modifier.fillMaxSize(), contentScale = ContentScale.Crop)
            else Icon(Icons.Rounded.MusicNote, null, Modifier.size(24.dp), tint = LumiPrimary)
        }
        Column(Modifier.weight(1f)) {
            LumiLabel(playback?.trackName ?: "Sem reprodução", 14, bold = true)
            LumiLabel(playback?.artistName?.takeIf { it.isNotBlank() } ?: "Spotify", 11, LumiMuted)
        }
        Box(Modifier.size(28.dp).clip(CircleShape).clickable(onClick = onOpen),
            contentAlignment = Alignment.Center) {
            Icon(Icons.Rounded.OpenInNew, "Abrir Música", Modifier.size(15.dp), tint = LumiMuted)
        }
        Box(Modifier.size(32.dp).clip(CircleShape).background(LumiPrimary), contentAlignment = Alignment.Center) {
            Icon(if (playing) Icons.Rounded.Pause else Icons.Rounded.PlayArrow,
                if (playing) "Pausar" else "Tocar", Modifier.size(18.dp), tint = LumiInk)
        }
    }
}
