package com.personalcontrol.center.feature.lumihome

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.MusicNote
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.SkipNext
import androidx.compose.material.icons.rounded.SkipPrevious
import androidx.compose.material3.Icon
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.runtime.*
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
import java.util.Locale

private val PlayerGreen = Color(0xFF1ED760)

@Composable
fun LumiMusicPlayer(playback: SpotifyPlayback?, players: List<HomeEntity>, vm: LumiHomeViewModel) {
    var now by remember { mutableLongStateOf(System.currentTimeMillis()) }
    LaunchedEffect(playback?.trackId, playback?.isPlaying) {
        now = System.currentTimeMillis()
        while (playback?.isPlaying == true) { delay(1_000); now = System.currentTimeMillis() }
    }
    val duration = playback?.durationMs?.coerceAtLeast(0) ?: 0
    val progress = if (playback != null) {
        (playback.progressMs + if (playback.isPlaying) (now - playback.syncedAt).coerceAtLeast(0) else 0)
            .coerceIn(0, duration)
    } else 0L
    var seek by remember(playback?.trackId) { mutableStateOf<Float?>(null) }
    val fraction = seek ?: if (duration > 0) progress.toFloat() / duration else 0f
    Column(Modifier.fillMaxWidth().clip(RoundedCornerShape(20.dp))
        .background(Brush.verticalGradient(listOf(Color(0xFF214630), Color(0xFF101814))))
        .border(1.dp, LumiBorder, RoundedCornerShape(20.dp)).padding(12.dp),
        verticalArrangement = Arrangement.spacedBy(4.dp)) {
        BoxWithConstraints(Modifier.fillMaxWidth()) {
            val wide = maxWidth >= 340.dp
            val art: @Composable () -> Unit = {
                Box(Modifier.size(68.dp).clip(RoundedCornerShape(10.dp)).background(Color(0xFF263A2E)),
                    contentAlignment = Alignment.Center) {
                    val url = playback?.albumArtUrl
                    if (!url.isNullOrBlank()) AsyncImage(url, "Capa do álbum", Modifier.fillMaxSize(), contentScale = ContentScale.Crop)
                    else Icon(Icons.Rounded.MusicNote, null, Modifier.size(30.dp), tint = PlayerGreen)
                }
            }
            val controls: @Composable () -> Unit = {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                    CompactPlayerButton(Icons.Rounded.SkipPrevious, "Faixa anterior") { vm.spotify(SpotifyControlAction.PREVIOUS) }
                    Box(Modifier.size(38.dp).clip(CircleShape).background(PlayerGreen).clickable {
                        vm.spotify(if (playback?.isPlaying == true) SpotifyControlAction.PAUSE else SpotifyControlAction.PLAY)
                    }, contentAlignment = Alignment.Center) {
                        Icon(if (playback?.isPlaying == true) Icons.Rounded.Pause else Icons.Rounded.PlayArrow,
                            if (playback?.isPlaying == true) "Pausar" else "Tocar", Modifier.size(24.dp), tint = Color.Black)
                    }
                    CompactPlayerButton(Icons.Rounded.SkipNext, "Próxima faixa") { vm.spotify(SpotifyControlAction.NEXT) }
                }
            }
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                art()
                Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    LumiLabel("Spotify", 11, PlayerGreen, true)
                    LumiLabel(playback?.trackName ?: "Sem reprodução", 17, Color.White, true)
                    if (!playback?.artistName.isNullOrBlank()) LumiLabel(playback?.artistName.orEmpty(), 13, LumiMuted)
                }
                if (wide) controls()
            }
            if (!wide) Box(Modifier.fillMaxWidth().padding(top = 6.dp), contentAlignment = Alignment.Center) { controls() }
        }
        Slider(value = fraction.coerceIn(0f, 1f), onValueChange = { seek = it },
            onValueChangeFinished = {
                seek?.let { if (duration > 0) vm.seekSpotify((it * duration).toLong()) }
                seek = null
            }, enabled = duration > 0, modifier = Modifier.fillMaxWidth().height(24.dp),
            colors = SliderDefaults.colors(thumbColor = PlayerGreen, activeTrackColor = PlayerGreen,
                inactiveTrackColor = Color(0xFF46534A)))
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
            LumiLabel(compactTime((fraction * duration).toLong()), 10, LumiMuted)
            LumiLabel(compactTime(duration), 10, LumiMuted)
        }
    }
}

@Composable
private fun CompactPlayerButton(icon: ImageVector, description: String, onClick: () -> Unit) {
    Box(Modifier.size(32.dp).clip(CircleShape).clickable(onClick = onClick), contentAlignment = Alignment.Center) {
        Icon(icon, description, Modifier.size(21.dp), tint = Color.White)
    }
}

private fun compactTime(ms: Long): String {
    val seconds = ms.coerceAtLeast(0) / 1_000
    return String.format(Locale.ROOT, "%d:%02d", seconds / 60, seconds % 60)
}
