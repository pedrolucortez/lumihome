package com.personalcontrol.center.feature.lumihome

import android.content.Context
import android.media.AudioManager
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.semantics.ProgressBarRangeInfo
import androidx.compose.ui.semantics.progressBarRangeInfo
import androidx.compose.ui.semantics.setProgress
import androidx.compose.ui.semantics.semantics
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.*
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.Slider
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.material3.Text
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleEventEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import coil3.compose.AsyncImage
import com.personalcontrol.center.R
import com.personalcontrol.center.domain.model.SpotifyPlayback
import com.personalcontrol.center.core.design.UrbanistFamily
import kotlinx.coroutines.delay
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.jsonPrimitive
import java.util.Locale

private val musicPill = RoundedCornerShape(50)

@Composable
internal fun LumiMusicScreen(vm: LumiHomeViewModel, onHome: () -> Unit, onModule: (String) -> Unit) {
    LiveHome(vm)
    val snapshot by vm.snapshot.collectAsStateWithLifecycle()
    val connection by vm.connection.collectAsStateWithLifecycle()
    val weather by vm.weather.collectAsStateWithLifecycle()
    val players = remember(connection.entities) { connection.entities.filter { it.domain == "media_player" }.sortedBy { it.name } }
    var selected by remember { mutableStateOf<String?>(null) }
    val player = players.firstOrNull { it.id == selected }
    val playback = snapshot.spotify
    var hasNotificationAccess by remember { mutableStateOf(vm.hasMediaNotificationAccess()) }
    LifecycleEventEffect(Lifecycle.Event.ON_RESUME) {
        hasNotificationAccess = vm.hasMediaNotificationAccess()
    }
    var sourceMenu by remember { mutableStateOf(false) }
    var volumeMenu by remember { mutableStateOf(false) }
    val context = LocalContext.current
    val audio = remember(context) { context.getSystemService(Context.AUDIO_SERVICE) as AudioManager }
    val maxVolume = remember(audio) { audio.getStreamMaxVolume(AudioManager.STREAM_MUSIC).coerceAtLeast(1) }
    var volume by remember { mutableFloatStateOf(audio.getStreamVolume(AudioManager.STREAM_MUSIC).toFloat()) }
    val playing = if (player != null) player.state == "playing" else playback?.isPlaying == true
    val title = player?.attributes?.get("media_title")?.jsonPrimitive?.contentOrNull ?: if (player == null) playback?.trackName else null
    val artist = player?.attributes?.get("media_artist")?.jsonPrimitive?.contentOrNull ?: if (player == null) playback?.artistName else null
    fun control(action: String) {
        if (player == null) vm.spotifyControl(action)
        else if (player.available) {
            val service = when (action) {
                "faixa anterior" -> "media_previous_track"
                "próxima faixa" -> "media_next_track"
                "pausar" -> "media_pause"
                else -> "media_play"
            }
            vm.command("media_player", service, player.id)
        }
    }
    Box(Modifier.fillMaxSize().clip(RoundedCornerShape(22.dp))) {
        Column(Modifier.fillMaxSize().padding(12.dp)) {
            LumiMainHeader(
                selectedTab = "musica",
                vm = vm,
                onPanel = { onModule("painel") },
                onHome = onHome,
                onTimer = { onModule("timer") },
                onMusic = {},
                onWeather = { onModule("clima") },
                onSettings = { onModule("config") },
            )
            Box(Modifier.fillMaxWidth().padding(top = 8.dp), contentAlignment = Alignment.Center) {
                Box(Modifier.align(Alignment.CenterStart).size(36.dp).clickable { vm.openSpotifyApp() },
                    contentAlignment = Alignment.Center) {
                    Icon(Icons.Rounded.MusicNote, "Abrir Spotify", Modifier.size(20.dp), tint = Color.White)
                }
                Box {
                    Box(Modifier.clip(musicPill).background(LumiSurface).border(1.dp, Color.White.copy(alpha = .2f), musicPill)
                        .clickable { sourceMenu = true }.padding(horizontal = 12.dp, vertical = 5.dp)) {
                        LumiLabel(player?.name ?: playback?.deviceName?.let { "Spotify · $it" } ?: "Spotify", 11, LumiText)
                    }
                    DropdownMenu(sourceMenu, { sourceMenu = false }) {
                        DropdownMenuItem(text = { Text("Spotify") }, onClick = { selected = null; sourceMenu = false })
                        players.forEach { item ->
                            DropdownMenuItem(text = { Text(item.name) }, onClick = { selected = item.id; sourceMenu = false })
                        }
                    }
                }
                Box(Modifier.align(Alignment.CenterEnd)) {
                    Box(Modifier.size(36.dp).clickable { volume = audio.getStreamVolume(AudioManager.STREAM_MUSIC).toFloat(); volumeMenu = true },
                        contentAlignment = Alignment.Center) {
                        Icon(Icons.Rounded.VolumeUp, "Volume do aparelho", Modifier.size(20.dp), tint = Color.White)
                    }
                    DropdownMenu(volumeMenu, { volumeMenu = false }) {
                        Column(Modifier.width(200.dp).padding(horizontal = 12.dp)) {
                            LumiLabel("Volume do aparelho", 12, Color.White)
                            Slider(volume, { volume = it }, onValueChangeFinished = {
                                audio.setStreamVolume(AudioManager.STREAM_MUSIC, volume.toInt(), 0)
                            }, valueRange = 0f..maxVolume.toFloat())
                        }
                    }
                }
            }
            BoxWithConstraints(Modifier.fillMaxWidth().weight(1f), contentAlignment = Alignment.Center) {
                val artSize = (maxHeight * .55f).coerceIn(64.dp, 180.dp)
                Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Box(Modifier.size(artSize).clip(RoundedCornerShape(10.dp)).background(LumiSurface),
                        contentAlignment = Alignment.Center) {
                        val art = playback?.albumArtUrl?.takeIf { player == null }
                        if (!art.isNullOrBlank()) AsyncImage(art, "Capa do álbum", Modifier.fillMaxSize(), contentScale = ContentScale.Crop)
                        else Icon(Icons.Rounded.MusicNote, null, Modifier.size(34.dp), tint = LumiText)
                    }
                    Text(title ?: "Sem reprodução", color = Color.White, fontFamily = UrbanistFamily,
                        fontSize = 16.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    if (!artist.isNullOrBlank()) Text(artist, color = Color.White.copy(alpha = .8f), fontFamily = UrbanistFamily,
                        fontSize = 12.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    if (!hasNotificationAccess && player == null) {
                        Spacer(Modifier.height(6.dp))
                        LumiChip("Ativar acesso a notificações", selected = true, icon = Icons.Rounded.NotificationsActive) {
                            vm.openMediaNotificationAccessSettings()
                        }
                    }
                }
            }
            Column(Modifier.align(Alignment.CenterHorizontally).widthIn(max = 320.dp).fillMaxWidth(),
                horizontalAlignment = Alignment.CenterHorizontally) {
                MusicProgress(if (player == null) playback else null, vm)
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    MusicControl(Icons.Rounded.SkipPrevious, "Faixa anterior") { control("faixa anterior") }
                    MusicControl(if (playing) Icons.Rounded.Pause else Icons.Rounded.PlayArrow,
                        if (playing) "Pausar" else "Tocar", primary = true) { control(if (playing) "pausar" else "tocar") }
                    MusicControl(Icons.Rounded.SkipNext, "Próxima faixa") { control("próxima faixa") }
                }
            }
        }
    }
}

@Composable
private fun MusicProgress(playback: SpotifyPlayback?, vm: LumiHomeViewModel) {
    var now by remember(playback?.syncedAt) { mutableLongStateOf(System.currentTimeMillis()) }
    LaunchedEffect(playback?.trackId, playback?.isPlaying, playback?.syncedAt) {
        val track = playback ?: return@LaunchedEffect
        while (track.isPlaying && now - track.syncedAt + track.progressMs < track.durationMs) {
            delay(1_000)
            now = System.currentTimeMillis()
        }
    }
    val duration = playback?.durationMs?.coerceAtLeast(0) ?: 0L
    val elapsed = if (playback != null) {
        (playback.progressMs + if (playback.isPlaying) (now - playback.syncedAt).coerceAtLeast(0) else 0L).coerceIn(0L, duration)
    } else 0L
    var seek by remember(playback?.trackId) { mutableStateOf<Float?>(null) }
    val fraction = seek ?: if (duration > 0) elapsed.toFloat() / duration else 0f
    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(4.dp)) {
        LumiLabel(musicTime((fraction * duration).toLong()), 10, Color.White)
        MusicSeekBar(fraction.coerceIn(0f, 1f), duration > 0, { seek = it }) {
            seek?.let { if (duration > 0) vm.seekSpotify((it * duration).toLong()) }
            seek = null
        }
        LumiLabel(if (duration > 0) "-" + musicTime(duration - elapsed) else "0:00", 10, Color.White)
    }
}

@Composable
private fun MusicSeekBar(value: Float, enabled: Boolean, onChange: (Float) -> Unit, onFinish: () -> Unit) {
    val change by rememberUpdatedState(onChange)
    val finish by rememberUpdatedState(onFinish)
    val current by rememberUpdatedState(value)
    Canvas(Modifier.fillMaxWidth().height(28.dp).pointerInput(enabled) {
        if (enabled) awaitEachGesture {
            val down = awaitFirstDown()
            fun fraction(x: Float) = (x / size.width.coerceAtLeast(1)).coerceIn(0f, 1f)
            change(fraction(down.position.x))
            down.consume()
            do {
                val event = awaitPointerEvent()
                val point = event.changes.firstOrNull { it.id == down.id } ?: break
                change(fraction(point.position.x))
                point.consume()
                if (!point.pressed) break
            } while (true)
            finish()
        }
    }.semantics {
        progressBarRangeInfo = ProgressBarRangeInfo(current, 0f..1f)
        if (enabled) setProgress { target -> change(target.coerceIn(0f, 1f)); finish(); true }
    }) {
        val y = size.height / 2f
        drawLine(Color.White.copy(alpha = .3f), Offset(0f, y), Offset(size.width, y), 2.dp.toPx())
        drawLine(Color.White, Offset(0f, y), Offset(size.width * value, y), 2.dp.toPx())
    }
}

@Composable
private fun MusicControl(icon: androidx.compose.ui.graphics.vector.ImageVector, label: String, primary: Boolean = false, action: () -> Unit) {
    Box(Modifier.size(if (primary) 42.dp else 36.dp).clip(CircleShape)
        .background(if (primary) LumiText else LumiSurface).clickable(onClick = action), contentAlignment = Alignment.Center) {
        Icon(icon, label, Modifier.size(if (primary) 24.dp else 20.dp), tint = if (primary) LocalCardStyle.current.activeInk else LumiText)
    }
}

private fun musicTime(ms: Long): String {
    val seconds = ms.coerceAtLeast(0) / 1000
    return String.format(Locale.ROOT, "%d:%02d", seconds / 60, seconds % 60)
}
