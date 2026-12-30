package com.personalcontrol.center.feature.lumihome

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.VolumeUp
import androidx.compose.material.icons.rounded.*
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.Slider
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleEventEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.personalcontrol.center.core.common.rememberMediaVolumeController
import com.personalcontrol.center.core.design.MusicPlayerStage
import com.personalcontrol.center.core.design.UrbanistFamily
import com.personalcontrol.center.integrations.spotify.TrackLyricsState
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.jsonPrimitive

private val musicPill = RoundedCornerShape(50)

@Composable
internal fun LumiMusicScreen(
    vm: LumiHomeViewModel,
    onHome: () -> Unit,
    onModule: (String) -> Unit,
    tabId: String = "musica",
    onSelectTab: ((String) -> Unit)? = null,
    onBack: (() -> Unit)? = null,
) {
    LiveHome(vm)
    val snapshot by vm.snapshot.collectAsStateWithLifecycle()
    val connection by vm.connection.collectAsStateWithLifecycle()
    val userPrefs by vm.userPrefs.collectAsStateWithLifecycle()
    val players = remember(connection.entities) {
        connection.entities.filter { it.domain == "media_player" }.sortedBy { it.name }
    }
    var selected by remember { mutableStateOf<String?>(null) }
    val player = players.firstOrNull { it.id == selected }
    val playback = snapshot.spotify
    val lyricsEnabled = userPrefs.restMusicLyricsEnabled && player == null

    val trackKey = playback?.let { "${it.trackName}|${it.artistName}|${it.albumName}|${it.durationMs}" }.orEmpty()
    val lyricsState by produceState<TrackLyricsState>(
        initialValue = TrackLyricsState.Idle,
        lyricsEnabled,
        trackKey,
    ) {
        val current = playback
        if (!lyricsEnabled || current == null || current.trackName.isBlank()) {
            value = TrackLyricsState.Idle
            return@produceState
        }
        value = TrackLyricsState.Loading
        value = vm.fetchLyrics(
            trackName = current.trackName,
            artistName = current.artistName,
            albumName = current.albumName,
            durationMs = current.durationMs,
        )
    }

    var hasNotificationAccess by remember { mutableStateOf(vm.hasMediaNotificationAccess()) }
    LifecycleEventEffect(Lifecycle.Event.ON_RESUME) {
        hasNotificationAccess = vm.hasMediaNotificationAccess()
    }
    var sourceMenu by remember { mutableStateOf(false) }
    var volumeMenu by remember { mutableStateOf(false) }
    val volumeController = rememberMediaVolumeController()

    val playingOverride = player?.let { it.state == "playing" }
    val titleOverride = player?.attributes?.get("media_title")?.jsonPrimitive?.contentOrNull
    val artistOverride = player?.attributes?.get("media_artist")?.jsonPrimitive?.contentOrNull
    val sourceLabel = player?.name ?: playback?.deviceName?.let { "Spotify · $it" } ?: "Spotify"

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
        Column(Modifier.fillMaxSize().padding(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            LumiMainHeader(
                selectedTab = tabId,
                vm = vm,
                onPanel = { onModule("painel") },
                onHome = onHome,
                onTimer = { onModule("timer") },
                onMusic = {},
                onWeather = { onModule("clima") },
                onSettings = { onModule("config") },
                onSelectTab = onSelectTab,
                onBack = onBack,
                onMuse = { onModule("muse") },
            )

            // Barra compacta: abrir Spotify, seletor de fonte, toggle Letra e volume
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                Box(
                    Modifier
                        .size(36.dp)
                        .clip(CircleShape)
                        .background(LumiSurface)
                        .border(1.dp, Color.White.copy(alpha = 0.2f), CircleShape)
                        .clickable { vm.openSpotifyApp() },
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(Icons.Rounded.MusicNote, "Abrir Spotify", Modifier.size(18.dp), tint = Color.White)
                }

                Box {
                    Box(
                        Modifier
                            .clip(musicPill)
                            .background(LumiSurface)
                            .border(1.dp, Color.White.copy(alpha = 0.22f), musicPill)
                            .clickable { sourceMenu = true }
                            .padding(horizontal = 14.dp, vertical = 6.dp),
                    ) {
                        LumiLabel(sourceLabel, 12, LumiText, true)
                    }
                    DropdownMenu(sourceMenu, { sourceMenu = false }) {
                        DropdownMenuItem(text = { Text("Spotify") }, onClick = { selected = null; sourceMenu = false })
                        players.forEach { item ->
                            DropdownMenuItem(text = { Text(item.name) }, onClick = { selected = item.id; sourceMenu = false })
                        }
                    }
                }

                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    if (player == null) {
                        LumiChip(
                            label = "Letra",
                            selected = userPrefs.restMusicLyricsEnabled,
                            icon = Icons.Rounded.Lyrics,
                        ) {
                            vm.setMusicLyricsEnabled(!userPrefs.restMusicLyricsEnabled)
                        }
                    }
                    Box {
                        Box(
                            Modifier
                                .size(36.dp)
                                .clip(CircleShape)
                                .background(LumiSurface)
                                .border(1.dp, Color.White.copy(alpha = 0.2f), CircleShape)
                                .clickable { volumeMenu = true },
                            contentAlignment = Alignment.Center,
                        ) {
                            Icon(Icons.AutoMirrored.Rounded.VolumeUp, "Volume do aparelho", Modifier.size(18.dp), tint = Color.White)
                        }
                        DropdownMenu(volumeMenu, { volumeMenu = false }) {
                            Column(Modifier.width(220.dp).padding(horizontal = 14.dp, vertical = 8.dp)) {
                                Row(
                                    Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically,
                                ) {
                                    LumiLabel("Volume do aparelho", 12, Color.White, true)
                                    Text(
                                        text = "${volumeController.percent}%",
                                        color = Color.White.copy(alpha = 0.8f),
                                        fontFamily = UrbanistFamily,
                                        fontSize = 11.sp,
                                        maxLines = 1,
                                        softWrap = false,
                                        textAlign = TextAlign.End,
                                        modifier = Modifier.widthIn(min = 42.dp),
                                    )
                                }
                                Slider(
                                    value = volumeController.volume,
                                    onValueChange = volumeController::onVolumeDrag,
                                    onValueChangeFinished = volumeController::onVolumeDragFinished,
                                    valueRange = 0f..volumeController.maxVolume.toFloat(),
                                )
                            }
                        }
                    }
                }
            }

            // Palco idêntico ao Modo Descanso Música, sem card ao redor
            MusicPlayerStage(
                playback = if (player == null) playback else null,
                lyricsEnabled = lyricsEnabled,
                lyricsState = lyricsState,
                onSpotifyControl = ::control,
                onSpotifySeek = { vm.seekSpotify(it) },
                modifier = Modifier.fillMaxWidth().weight(1f),
                startPaddingWithLyrics = 36.dp,
                topPaddingWithLyrics = 12.dp,
                startPaddingNoLyrics = 36.dp,
                topPaddingNoLyrics = 12.dp,
                sourceLabel = sourceLabel,
                titleOverride = titleOverride,
                artistOverride = artistOverride,
                isPlayingOverride = playingOverride,
                showSeekBar = player == null,
                extraBottomContent = if (!hasNotificationAccess && player == null) {
                    {
                        Spacer(Modifier.height(10.dp))
                        LumiChip(
                            label = "Ativar acesso a notificações",
                            selected = true,
                            icon = Icons.Rounded.NotificationsActive,
                        ) { vm.openMediaNotificationAccessSettings() }
                    }
                } else null,
            )
        }
    }
}
