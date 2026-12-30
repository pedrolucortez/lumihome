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
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.repeatOnLifecycle
import com.personalcontrol.center.R
import com.personalcontrol.center.core.design.UrbanistFamily
import com.personalcontrol.center.domain.model.CalendarEvent
import com.personalcontrol.center.domain.model.SpotifyPlayback
import com.personalcontrol.center.feature.dashboard.PanelSpotifyCard
import kotlinx.coroutines.delay
import java.text.Normalizer
import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Date
import java.util.Locale

private val homeSideTimeFormatter: DateTimeFormatter = DateTimeFormatter.ofPattern("HH:mm")


internal val rooms = listOf("Sala", "Quarto", "Cozinha", "Escritório")
internal val roomImages = listOf(R.drawable.lumi_room_1, R.drawable.lumi_room_2, R.drawable.lumi_room_3, R.drawable.lumi_room_4)
internal val cameraImages = listOf(R.drawable.lumi_camera_1, R.drawable.lumi_camera_2, R.drawable.lumi_camera_3, R.drawable.lumi_camera_4)
private val accents = Regex("\\p{M}+")
internal fun normalized(s: String) = Normalizer.normalize(s.lowercase(Locale.ROOT), Normalizer.Form.NFD)
    .replace(accents, "")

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
            .clickable(onClick = onClick).height(36.dp).padding(horizontal = 11.dp),
        verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(5.dp),
    ) {
        if (icon != null) Icon(icon, null, Modifier.size(15.dp), tint = if (selected) LumiInk else LumiPrimary)
        LumiLabel(label, 12, if (selected) LumiInk else LumiText, true)
    }
}

@Composable
internal fun LiveHome(viewModel: LumiHomeViewModel) {
    val owner = LocalLifecycleOwner.current
    LaunchedEffect(viewModel, owner) {
        owner.lifecycle.repeatOnLifecycle(Lifecycle.State.STARTED) { viewModel.live.collect {} }
    }
    val message by viewModel.message.collectAsStateWithLifecycle()
    LaunchedEffect(message) {
        if (message != null) { delay(5_000); viewModel.clearMessage() }
    }
}

@Composable
internal fun currentTime(): Long {
    var now by remember { mutableLongStateOf(System.currentTimeMillis()) }
    LaunchedEffect(Unit) {
        while (true) {
            val current = System.currentTimeMillis()
            now = current
            // Align to the next exact minute boundary instead of arbitrary polling.
            delay((60_000L - current % 60_000L).coerceAtLeast(1_000L))
        }
    }
    return now
}

@Composable
private fun RoomGrid(connection: HomeConnection, vm: LumiHomeViewModel, onModule: (String) -> Unit, modifier: Modifier) {
    val config by vm.config.collectAsStateWithLifecycle()
    val byRoom = remember(connection.entities, config.rooms) {
        rooms.associateWith { room -> roomEntities(connection.entities, room, config).filter { it.available } }
    }
    Column(modifier, verticalArrangement = Arrangement.spacedBy(8.dp)) {
        rooms.chunked(2).forEachIndexed { rowIndex, row ->
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                row.forEachIndexed { col, room ->
                    val entities = byRoom[room].orEmpty()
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
                                    else vm.switchAll(controllable, on = active == 0)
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
                val time = if (event.isAllDay) {
                    "Dia todo"
                } else {
                    Instant.ofEpochMilli(event.startTimeMs).atZone(ZoneId.systemDefault()).format(homeSideTimeFormatter)
                }
                LumiLabel(time + "  " + event.title, 12, LumiText, modifier = Modifier.fillMaxWidth()
                    .clip(RoundedCornerShape(18.dp)).background(LumiCard).clickable { onModule("agenda") }.padding(8.dp))
            }
        }
        PanelSpotifyCard(playback, currentTime(), onControl = vm::spotifyControl,
            onOpenSpotifyApp = vm::openSpotifyApp, modifier = Modifier.fillMaxWidth())
    }
}
