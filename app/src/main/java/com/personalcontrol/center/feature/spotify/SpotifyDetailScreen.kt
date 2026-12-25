package com.personalcontrol.center.feature.spotify

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.OpenInNew
import androidx.compose.material.icons.rounded.Favorite
import androidx.compose.material.icons.rounded.FavoriteBorder
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Repeat
import androidx.compose.material.icons.rounded.SkipNext
import androidx.compose.material.icons.rounded.SkipPrevious
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.personalcontrol.center.core.common.TimeFormatters
import com.personalcontrol.center.core.design.IndustrialColors
import com.personalcontrol.center.core.design.IndustrialDetailHeader
import com.personalcontrol.center.core.design.IndustrialLedEqualizer
import com.personalcontrol.center.core.design.IndustrialPillButton
import com.personalcontrol.center.core.design.IndustrialScreenFrame
import com.personalcontrol.center.core.design.IndustrialTypography
import com.personalcontrol.center.core.design.IndustrialVinylArtwork
import com.personalcontrol.center.core.design.ServiceBrandIcons
import com.personalcontrol.center.integrations.spotify.SpotifyControlAction
import kotlinx.coroutines.delay

@Composable
fun SpotifyDetailScreen(
    onBack: () -> Unit,
    viewModel: SpotifyDetailViewModel = hiltViewModel(),
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val playback = state.playback
    var nowMs by remember { mutableLongStateOf(System.currentTimeMillis()) }
    var favoriteLocal by remember { mutableStateOf(false) }

    LaunchedEffect(Unit) {
        while (true) {
            delay(500L)
            nowMs = System.currentTimeMillis()
        }
    }
    LaunchedEffect(state.feedbackMessage) {
        if (state.feedbackMessage != null) {
            delay(2_800L)
            viewModel.clearFeedback()
        }
    }

    val interpolatedMs = if (playback != null) {
        val elapsed = if (playback.isPlaying) (nowMs - playback.syncedAt).coerceAtLeast(0L) else 0L
        (playback.progressMs + elapsed).coerceIn(0L, playback.durationMs.coerceAtLeast(1L))
    } else {
        0L
    }
    val progress = if (playback != null && playback.durationMs > 0L) {
        (interpolatedMs.toFloat() / playback.durationMs.toFloat()).coerceIn(0f, 1f)
    } else {
        0f
    }

    if (com.personalcontrol.center.core.design.LocalAppThemeStyle.current ==
        com.personalcontrol.center.core.datastore.AppThemeStyle.MESA) {
        com.personalcontrol.center.core.design.MesaFrame(com.personalcontrol.center.core.design.MesaDestination.PLAYER) {
            com.personalcontrol.center.feature.dashboard.MesaPlayer(playback, nowMs) { action ->
                when (action) {
                    "tocar" -> viewModel.control(com.personalcontrol.center.integrations.spotify.SpotifyControlAction.PLAY)
                    "pausar" -> viewModel.control(com.personalcontrol.center.integrations.spotify.SpotifyControlAction.PAUSE)
                    "próxima faixa" -> viewModel.control(com.personalcontrol.center.integrations.spotify.SpotifyControlAction.NEXT)
                    "faixa anterior" -> viewModel.control(com.personalcontrol.center.integrations.spotify.SpotifyControlAction.PREVIOUS)
                }
            }
            com.personalcontrol.center.core.design.MesaPill("Voltar", onClick = onBack)
            com.personalcontrol.center.core.design.MesaPill("Abrir Spotify", onClick = viewModel::openSpotifyApp)
            state.feedbackMessage?.let { com.personalcontrol.center.core.design.MesaText(it, 12) }
        }
        return
    }
    IndustrialScreenFrame {
        IndustrialDetailHeader(
            onBack = onBack,
            leadingIcon = ServiceBrandIcons.Spotify,
            leadingIconTint = IndustrialColors.Orange,
            title = "SPOTIFY · MONITOR",
            trailing = {
                Text(
                    text = when {
                        playback?.isPlaying == true -> "TOCANDO"
                        playback != null -> "PAUSADO"
                        else -> "OFFLINE"
                    },
                    style = IndustrialTypography.monoSm.copy(
                        color = if (playback?.isPlaying == true) IndustrialColors.Orange else IndustrialColors.TextMuted,
                        fontWeight = FontWeight.Bold,
                    ),
                )
                IndustrialPillButton(
                    label = "Abrir Spotify",
                    icon = Icons.AutoMirrored.Rounded.OpenInNew,
                    onClick = viewModel::openSpotifyApp,
                )
            },
        )

        AnimatedVisibility(visible = state.feedbackMessage != null) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(bottom = 6.dp)
                    .clip(RoundedCornerShape(10.dp))
                    .background(IndustrialColors.SurfaceActive)
                    .border(BorderStroke(1.dp, IndustrialColors.Orange), RoundedCornerShape(10.dp))
                    .padding(horizontal = 10.dp, vertical = 5.dp),
            ) {
                Text(
                    text = state.feedbackMessage.orEmpty(),
                    style = IndustrialTypography.bodySm.copy(color = IndustrialColors.TextPrimary),
                )
            }
        }

        // Center split 7/12 + 5/12
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .weight(1f),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(20.dp),
        ) {
            Column(
                modifier = Modifier
                    .weight(0.58f)
                    .fillMaxHeight(),
                verticalArrangement = Arrangement.Center,
            ) {
                IndustrialLedEqualizer(
                    isPlaying = playback?.isPlaying == true,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(104.dp),
                )
                Spacer(modifier = Modifier.height(16.dp))
                Text(
                    text = playback?.trackName ?: "Nada em reprodução",
                    style = IndustrialTypography.headlineLg.copy(fontSize = 26.sp, lineHeight = 30.sp),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                Spacer(modifier = Modifier.height(4.dp))
                Text(
                    text = if (playback != null) {
                        val suffix = playback.albumName.takeIf(String::isNotBlank)?.let { " · $it" } ?: ""
                        "${playback.artistName}$suffix"
                    } else {
                        "Toque em play ou abra o Spotify neste aparelho"
                    },
                    style = IndustrialTypography.bodyMd.copy(color = IndustrialColors.TextMuted),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }

            Box(
                modifier = Modifier
                    .weight(0.42f)
                    .fillMaxHeight(),
                contentAlignment = Alignment.CenterEnd,
            ) {
                IndustrialVinylArtwork(
                    albumArtUrl = playback?.albumArtUrl,
                    contentDescription = playback?.albumName,
                    size = 166.dp,
                    cornerRadius = 18.dp,
                )
            }
        }

        Spacer(modifier = Modifier.height(10.dp))

        // Progress bar + timestamps
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Text(
                text = TimeFormatters.formatDurationMs(interpolatedMs),
                style = IndustrialTypography.monoSm.copy(color = IndustrialColors.TextMuted),
            )
            LinearProgressIndicator(
                progress = { progress },
                modifier = Modifier
                    .weight(1f)
                    .height(4.dp)
                    .clip(CircleShape),
                color = IndustrialColors.Orange,
                trackColor = IndustrialColors.Track,
                gapSize = 0.dp,
                drawStopIndicator = {},
            )
            Text(
                text = TimeFormatters.formatDurationMs(playback?.durationMs ?: 0L),
                style = IndustrialTypography.monoSm.copy(color = IndustrialColors.TextMuted),
            )
        }

        Spacer(modifier = Modifier.height(10.dp))

        // Bottom transport controls
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            Box(
                modifier = Modifier
                    .size(34.dp)
                    .clip(CircleShape)
                    .background(IndustrialColors.PillBg)
                    .border(BorderStroke(1.dp, IndustrialColors.ScreenBorder), CircleShape)
                    .clickable { favoriteLocal = !favoriteLocal },
                contentAlignment = Alignment.Center,
            ) {
                Icon(
                    imageVector = if (favoriteLocal) Icons.Rounded.Favorite else Icons.Rounded.FavoriteBorder,
                    contentDescription = "Favoritar",
                    tint = if (favoriteLocal) IndustrialColors.Orange else IndustrialColors.TextMuted,
                    modifier = Modifier.size(16.dp),
                )
            }

            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(16.dp),
            ) {
                Box(
                    modifier = Modifier
                        .size(38.dp)
                        .clip(CircleShape)
                        .background(IndustrialColors.PillBg)
                        .border(BorderStroke(1.dp, IndustrialColors.ScreenBorder), CircleShape)
                        .clickable { viewModel.control(SpotifyControlAction.PREVIOUS) },
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(
                        imageVector = Icons.Rounded.SkipPrevious,
                        contentDescription = "Anterior",
                        tint = IndustrialColors.TextPrimary,
                        modifier = Modifier.size(20.dp),
                    )
                }

                // White circular primary play/pause button
                Box(
                    modifier = Modifier
                        .size(50.dp)
                        .clip(CircleShape)
                        .background(IndustrialColors.TextPrimary)
                        .clickable {
                            val action = if (playback?.isPlaying == true) {
                                SpotifyControlAction.PAUSE
                            } else {
                                SpotifyControlAction.PLAY
                            }
                            viewModel.control(action)
                        },
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(
                        imageVector = if (playback?.isPlaying == true) Icons.Rounded.Pause else Icons.Rounded.PlayArrow,
                        contentDescription = if (playback?.isPlaying == true) "Pausar" else "Tocar",
                        tint = IndustrialColors.BgPure,
                        modifier = Modifier.size(26.dp),
                    )
                }

                Box(
                    modifier = Modifier
                        .size(38.dp)
                        .clip(CircleShape)
                        .background(IndustrialColors.PillBg)
                        .border(BorderStroke(1.dp, IndustrialColors.ScreenBorder), CircleShape)
                        .clickable { viewModel.control(SpotifyControlAction.NEXT) },
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(
                        imageVector = Icons.Rounded.SkipNext,
                        contentDescription = "Próxima",
                        tint = IndustrialColors.TextPrimary,
                        modifier = Modifier.size(20.dp),
                    )
                }
            }

            Box(
                modifier = Modifier
                    .size(34.dp)
                    .clip(CircleShape)
                    .background(IndustrialColors.PillBg)
                    .border(BorderStroke(1.dp, IndustrialColors.ScreenBorder), CircleShape)
                    .clickable(onClick = viewModel::openSpotifyApp),
                contentAlignment = Alignment.Center,
            ) {
                Icon(
                    imageVector = Icons.Rounded.Repeat,
                    contentDescription = "Repetir",
                    tint = IndustrialColors.Orange,
                    modifier = Modifier.size(16.dp),
                )
            }
        }
    }
}
