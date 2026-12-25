package com.personalcontrol.center.feature.lumihome

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.MusicNote
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.SkipNext
import androidx.compose.material.icons.rounded.SkipPrevious
import androidx.compose.material.icons.rounded.VolumeUp
import androidx.compose.material3.Icon
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.unit.dp
import coil3.compose.AsyncImage
import com.personalcontrol.center.domain.model.SpotifyPlayback
import com.personalcontrol.center.integrations.spotify.SpotifyControlAction
import kotlinx.coroutines.delay
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.floatOrNull
import kotlinx.serialization.json.jsonPrimitive
import kotlinx.serialization.json.put
import java.util.Locale

private val PlayerGreen = Color(0xFF1ED760)
private val PlayerDark = Color(0xFF101814)

@Composable
fun LumiMusicPlayer(playback: SpotifyPlayback?, players: List<HomeEntity>, vm: LumiHomeViewModel) {
    var source by rememberSaveable { mutableStateOf("spotify") }
    val device = players.firstOrNull { it.id == source }
    LaunchedEffect(players, source) {
        if (source != "spotify" && device == null) source = "spotify"
    }
    val isPlaying = if (source == "spotify") playback?.isPlaying == true else device?.state == "playing"
    val title = if (source == "spotify") playback?.trackName ?: "Sem reprodução"
        else device?.attributes?.get("media_title")?.jsonPrimitive?.content ?: device?.name.orEmpty()
    val artist = if (source == "spotify") playback?.artistName.orEmpty()
        else device?.attributes?.get("media_artist")?.jsonPrimitive?.content.orEmpty()
    val duration = if (source == "spotify") playback?.durationMs?.coerceAtLeast(0) ?: 0 else 0
    var now by remember { mutableLongStateOf(System.currentTimeMillis()) }
    LaunchedEffect(playback?.trackId, playback?.isPlaying) {
        now = System.currentTimeMillis()
        while (playback?.isPlaying == true) { delay(1_000); now = System.currentTimeMillis() }
    }
    val progress = if (source == "spotify" && playback != null && duration > 0) {
        (playback.progressMs + if (playback.isPlaying) (now - playback.syncedAt).coerceAtLeast(0) else 0)
            .coerceIn(0, duration)
    } else 0L
    var seekFraction by remember(source, playback?.trackId) { mutableStateOf<Float?>(null) }
    var volume by remember(device?.id, device?.attributes) {
        mutableStateOf(device?.attributes?.get("volume_level")?.jsonPrimitive?.floatOrNull)
    }

    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        LumiLabel("Ambiente de reprodução", 15, bold = true)
        Row(Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(7.dp)) {
            LumiChip("Spotify", selected = source == "spotify", icon = Icons.Rounded.MusicNote) { source = "spotify" }
            players.sortedBy { it.name }.forEach { player ->
                LumiChip(player.name, selected = source == player.id) { source = player.id }
            }
        }
        Column(
            Modifier.fillMaxWidth().clip(RoundedCornerShape(24.dp))
                .background(Brush.verticalGradient(listOf(Color(0xFF214630), PlayerDark, Color(0xFF101111))))
                .border(1.dp, LumiBorder, RoundedCornerShape(24.dp)).padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            BoxWithConstraints(Modifier.fillMaxWidth()) {
                val wide = maxWidth >= 480.dp
                val artSize = if (wide) 180.dp else minOf(maxWidth, 230.dp)
                val art: @Composable () -> Unit = {
                    Box(Modifier.size(artSize).clip(RoundedCornerShape(14.dp))
                        .background(Color(0xFF263A2E)), contentAlignment = Alignment.Center) {
                        val artUrl = if (source == "spotify") playback?.albumArtUrl else null
                        if (!artUrl.isNullOrBlank()) {
                            AsyncImage(artUrl, contentDescription = "Capa do álbum",
                                modifier = Modifier.fillMaxSize(), contentScale = ContentScale.Crop)
                        } else Icon(Icons.Rounded.MusicNote, "Sem capa", Modifier.size(54.dp), tint = PlayerGreen)
                    }
                }
                val details: @Composable () -> Unit = {
                    Column(verticalArrangement = Arrangement.spacedBy(7.dp)) {
                        LumiLabel(if (source == "spotify") "TOCANDO NO SPOTIFY" else device?.name.orEmpty().uppercase(Locale.ROOT),
                            11, PlayerGreen, true)
                        LumiLabel(title, 24, Color.White, true)
                        if (artist.isNotBlank()) LumiLabel(artist, 15, LumiMuted)
                        if (source == "spotify" && playback != null && playback.albumName.isNotBlank()) {
                            LumiLabel(playback.albumName, 12, LumiMuted)
                        }
                    }
                }
                if (wide) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(18.dp)) {
                        art()
                        Box(Modifier.weight(1f)) { details() }
                    }
                } else {
                    Column(Modifier.fillMaxWidth(), horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(12.dp)) { art(); details() }
                }
            }
            if (source == "spotify") {
                val fraction = seekFraction ?: if (duration > 0) progress.toFloat() / duration else 0f
                Slider(
                    value = fraction.coerceIn(0f, 1f),
                    onValueChange = { seekFraction = it },
                    onValueChangeFinished = {
                        val target = seekFraction
                        if (target != null && duration > 0) vm.seekSpotify((target * duration).toLong())
                        seekFraction = null
                    },
                    enabled = duration > 0,
                    colors = SliderDefaults.colors(thumbColor = PlayerGreen, activeTrackColor = PlayerGreen,
                        inactiveTrackColor = Color(0xFF46534A)),
                    modifier = Modifier.fillMaxWidth(),
                )
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                    LumiLabel(formatPlayerTime((fraction * duration).toLong()), 11, LumiMuted)
                    LumiLabel(formatPlayerTime(duration), 11, LumiMuted)
                }
            }
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(24.dp, Alignment.CenterHorizontally),
                verticalAlignment = Alignment.CenterVertically) {
                PlayerButton(Icons.Rounded.SkipPrevious, "Faixa anterior") {
                    if (source == "spotify") vm.spotify(SpotifyControlAction.PREVIOUS)
                    else device?.let { vm.command("media_player", "media_previous_track", it.id) }
                }
                Box(Modifier.size(56.dp).clip(CircleShape).background(PlayerGreen).clickable {
                    if (source == "spotify") vm.spotify(if (isPlaying) SpotifyControlAction.PAUSE else SpotifyControlAction.PLAY)
                    else device?.let { vm.command("media_player", "media_play_pause", it.id) }
                }, contentAlignment = Alignment.Center) {
                    Icon(if (isPlaying) Icons.Rounded.Pause else Icons.Rounded.PlayArrow,
                        if (isPlaying) "Pausar" else "Tocar", Modifier.size(30.dp), tint = Color.Black)
                }
                PlayerButton(Icons.Rounded.SkipNext, "Próxima faixa") {
                    if (source == "spotify") vm.spotify(SpotifyControlAction.NEXT)
                    else device?.let { vm.command("media_player", "media_next_track", it.id) }
                }
            }
            if (device != null) {
                val currentVolume = volume
                if (currentVolume != null) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Rounded.VolumeUp, "Volume", Modifier.size(20.dp), tint = LumiMuted)
                        Slider(value = currentVolume.coerceIn(0f, 1f), onValueChange = { volume = it },
                            onValueChangeFinished = {
                                volume?.let { level ->
                                    vm.command("media_player", "volume_set", device.id,
                                        buildJsonObject { put("volume_level", level) })
                                }
                            }, modifier = Modifier.weight(1f),
                            colors = SliderDefaults.colors(thumbColor = PlayerGreen, activeTrackColor = PlayerGreen))
                    }
                }
            }
        }
    }
}

@Composable
private fun PlayerButton(icon: ImageVector, description: String, onClick: () -> Unit) {
    Box(Modifier.size(44.dp).clip(CircleShape).clickable(onClick = onClick), contentAlignment = Alignment.Center) {
        Icon(icon, description, Modifier.size(25.dp), tint = Color.White)
    }
}

private fun formatPlayerTime(ms: Long): String {
    val seconds = ms.coerceAtLeast(0) / 1_000
    return String.format(Locale.ROOT, "%d:%02d", seconds / 60, seconds % 60)
}
