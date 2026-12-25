package com.personalcontrol.center.feature.dashboard

import android.net.Uri
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.gestures.detectVerticalDragGestures
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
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
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Battery5Bar
import androidx.compose.material.icons.rounded.BatteryChargingFull
import androidx.compose.material.icons.rounded.CalendarToday
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.MusicNote
import androidx.compose.material.icons.rounded.NightsStay
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.RestartAlt
import androidx.compose.material.icons.rounded.SkipNext
import androidx.compose.material.icons.rounded.SkipPrevious
import androidx.compose.material.icons.rounded.Timer
import androidx.compose.material.icons.rounded.Videocam
import androidx.compose.material.icons.rounded.Wifi
import androidx.compose.material.icons.rounded.WifiOff
import androidx.compose.material.icons.rounded.WorkOutline
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil3.compose.AsyncImage
import com.personalcontrol.center.core.common.PomodoroPreset
import com.personalcontrol.center.core.common.PomodoroState
import com.personalcontrol.center.core.common.TimeFormatters
import com.personalcontrol.center.core.design.IndustrialColors
import com.personalcontrol.center.core.design.SpaceGroteskFamily
import com.personalcontrol.center.core.design.SpaceMonoFamily
import com.personalcontrol.center.core.design.StandByTypography
import com.personalcontrol.center.core.design.extractAlbumAccentColor
import com.personalcontrol.center.domain.model.CalendarEvent
import com.personalcontrol.center.domain.model.RedmineIssue
import com.personalcontrol.center.domain.model.SpotifyPlayback
import com.personalcontrol.center.integrations.weather.WeatherSnapshot
import kotlinx.coroutines.delay
import java.io.File

enum class StandByPage(val label: String) {
    DASHBOARD("Painel"),
    PLAYER("Player"),
    FOCUS("Foco"),
}

@Composable
fun StandByPageSwitcherPill(
    onEnterRestMode: () -> Unit,
    activePage: StandByPage,
    isIndustrial: Boolean,
    onSelectPage: (StandByPage) -> Unit,
    modifier: Modifier = Modifier,
) {
    val haptics = LocalHapticFeedback.current
    val density = LocalDensity.current
    val restThreshold = with(density) { 40.dp.toPx() }
    val enterRest by rememberUpdatedState(onEnterRestMode)
    val bg = if (isIndustrial) IndustrialColors.PillBg else Color(0xFF252627)
    val border = if (isIndustrial) IndustrialColors.ScreenBorder else Color(0xFF353637)
    val activeBg = if (isIndustrial) IndustrialColors.Orange else Color(0xFF00E65A)
    val textMuted = if (isIndustrial) IndustrialColors.TextMuted else Color(0xFF9A9CA6)

    Row(
        modifier = modifier
            .height(26.dp)
            .clip(RoundedCornerShape(999.dp))
            .background(bg)
            .border(BorderStroke(0.9.dp, border), RoundedCornerShape(999.dp))
            .pointerInput(restThreshold) {
                var distance = 0f
                detectVerticalDragGestures(
                    onDragStart = { distance = 0f },
                    onVerticalDrag = { change, amount ->
                        change.consume()
                        distance += amount
                    },
                    onDragEnd = {
                        if (distance >= restThreshold) {
                            haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                            enterRest()
                        }
                    },
                    onDragCancel = { distance = 0f },
                )
            }
            .padding(2.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(2.dp),
    ) {
        StandByPage.entries.forEach { page ->
            val selected = page == activePage
            Box(
                modifier = Modifier
                    .fillMaxHeight()
                    .clip(RoundedCornerShape(999.dp))
                    .background(if (selected) activeBg else Color.Transparent)
                    .clickable {
                        if (!selected) {
                            haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                            onSelectPage(page)
                        }
                    }
                    .padding(horizontal = 9.dp),
                contentAlignment = Alignment.Center,
            ) {
                Text(
                    text = page.label,
                    fontSize = 10.sp,
                    fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                    color = if (selected) Color.Black else textMuted,
                    maxLines = 1,
                )
            }
        }
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
fun FullscreenPlayerPage(
    onEnterRestMode: () -> Unit,
    playback: SpotifyPlayback?,
    nowMs: Long,
    batteryPct: Int,
    isCharging: Boolean,
    isOnline: Boolean,
    isIndustrial: Boolean,
    onSelectPage: (StandByPage) -> Unit,
    onSpotifyControl: (String) -> Unit,
    onOpenSpotifyApp: () -> Unit,
    onOpenSpotlight: () -> Unit = {},
    modifier: Modifier = Modifier,
    showPageSwitcher: Boolean = true,
) {
    val haptics = LocalHapticFeedback.current
    val density = LocalDensity.current
    val swipeThresholdPx = remember(density) { with(density) { 72.dp.toPx() } }
    val clockSpotlightSwipe = rememberSpotlightSwipeModifier(onOpenSpotlight)

    var liveNowMs by remember(playback?.syncedAt, playback?.isPlaying) {
        mutableLongStateOf(System.currentTimeMillis())
    }
    LaunchedEffect(playback?.isPlaying, playback?.syncedAt) {
        if (playback?.isPlaying != true) return@LaunchedEffect
        while (true) {
            delay(1_000L)
            liveNowMs = System.currentTimeMillis()
        }
    }
    val effectiveNow = if (playback?.isPlaying == true) liveNowMs else nowMs
    val durationMs = playback?.durationMs?.coerceAtLeast(1L) ?: 1L
    val progressMs = if (playback != null) {
        val elapsed = if (playback.isPlaying) (effectiveNow - playback.syncedAt).coerceAtLeast(0L) else 0L
        (playback.progressMs + elapsed).coerceIn(0L, durationMs)
    } else {
        0L
    }
    val progressFraction = (progressMs.toFloat() / durationMs.toFloat()).coerceIn(0f, 1f)

    val rawAccent by produceState<Color?>(initialValue = null, playback?.albumArtUrl) {
        value = extractAlbumAccentColor(playback?.albumArtUrl)
    }
    val defaultAccent = if (isIndustrial) IndustrialColors.Orange else Color(0xFF1DB954)
    val accent by animateColorAsState(
        targetValue = rawAccent ?: defaultAccent,
        animationSpec = tween(durationMillis = 550),
        label = "playerAmbientAccent",
    )

    val artModel: Any? = remember(playback?.albumArtUrl) {
        playback?.albumArtUrl?.takeIf(String::isNotBlank)?.let { raw ->
            if (raw.startsWith("file://", ignoreCase = true)) {
                Uri.parse(raw).path?.let(::File) ?: raw
            } else {
                raw
            }
        }
    }

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(Color.Black)
            .background(
                Brush.radialGradient(
                    colors = listOf(accent.copy(alpha = 0.24f), Color.Black),
                    radius = 900f,
                ),
            )
            .pointerInput(swipeThresholdPx) {
                var totalDrag = 0f
                detectHorizontalDragGestures(
                    onDragStart = { totalDrag = 0f },
                    onHorizontalDrag = { _, delta -> totalDrag += delta },
                    onDragEnd = {
                        if (totalDrag > swipeThresholdPx) {
                            haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                            onSelectPage(StandByPage.DASHBOARD)
                        }
                        totalDrag = 0f
                    },
                    onDragCancel = { totalDrag = 0f },
                )
            }
            .padding(horizontal = 16.dp, vertical = 10.dp),
    ) {
        Column(modifier = Modifier.fillMaxSize()) {
            // Top bar
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Text(
                        text = TimeFormatters.formatClock(nowMs),
                        fontSize = 18.sp,
                        fontWeight = FontWeight.Bold,
                        color = Color(0xFFF5F5F7),
                        style = StandByTypography.titleMedium.copy(fontFeatureSettings = "tnum"),
                        modifier = Modifier.then(clockSpotlightSwipe),
                    )
                    Text(
                        text = TimeFormatters.formatShortDate(nowMs),
                        fontSize = 11.5.sp,
                        color = Color(0xFF9A9CA6),
                    )
                }
                if (showPageSwitcher) {
                StandByPageSwitcherPill(
                    onEnterRestMode = onEnterRestMode,
                    activePage = StandByPage.PLAYER,
                    isIndustrial = isIndustrial,
                    onSelectPage = onSelectPage,
                )
                }
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    Icon(
                        imageVector = if (isOnline) Icons.Rounded.Wifi else Icons.Rounded.WifiOff,
                        contentDescription = null,
                        tint = if (isOnline) Color(0xFFC8CAD0) else Color(0xFFF05252),
                        modifier = Modifier.size(14.dp),
                    )
                    Icon(
                        imageVector = if (isCharging) Icons.Rounded.BatteryChargingFull else Icons.Rounded.Battery5Bar,
                        contentDescription = null,
                        tint = if (isCharging) Color(0xFF5BD15F) else Color(0xFFC8CAD0),
                        modifier = Modifier.size(14.dp),
                    )
                }
            }

            Spacer(modifier = Modifier.weight(1f))

            // Main 2-column player body
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 18.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(28.dp),
            ) {
                Box(
                    modifier = Modifier
                        .size(196.dp)
                        .clip(RoundedCornerShape(24.dp))
                        .background(Color(0xFF14161B))
                        .border(BorderStroke(1.dp, accent.copy(alpha = 0.45f)), RoundedCornerShape(24.dp))
                        .combinedClickable(
                            onClick = {
                                haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                onSpotifyControl(if (playback?.isPlaying == true) "pausar" else "tocar")
                            },
                            onLongClick = {
                                haptics.performHapticFeedback(HapticFeedbackType.LongPress)
                                onOpenSpotifyApp()
                            },
                        ),
                    contentAlignment = Alignment.Center,
                ) {
                    if (artModel != null) {
                        AsyncImage(
                            model = artModel,
                            contentDescription = playback?.albumName,
                            contentScale = ContentScale.Crop,
                            modifier = Modifier.fillMaxSize(),
                        )
                    } else {
                        Icon(
                            imageVector = Icons.Rounded.MusicNote,
                            contentDescription = null,
                            tint = accent.copy(alpha = 0.7f),
                            modifier = Modifier.size(72.dp),
                        )
                    }
                }

                Column(
                    modifier = Modifier.weight(1f),
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        Text(
                            text = playback?.trackName ?: "Nada em reprodução",
                            fontSize = 24.sp,
                            lineHeight = 28.sp,
                            fontWeight = FontWeight.Bold,
                            color = Color(0xFFF5F5F7),
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis,
                        )
                        Text(
                            text = listOfNotNull(
                                playback?.artistName?.takeIf { it.isNotBlank() },
                                playback?.albumName?.takeIf { it.isNotBlank() },
                            ).joinToString(" · ").ifBlank { "Toque para abrir o Spotify ou iniciar reprodução" },
                            fontSize = 14.sp,
                            color = Color(0xFFB4B7C2),
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }

                    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        LinearProgressIndicator(
                            progress = { progressFraction },
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(6.dp)
                                .clip(CircleShape),
                            color = accent,
                            trackColor = Color(0xFF2B2E36),
                            gapSize = 0.dp,
                            drawStopIndicator = {},
                        )
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                        ) {
                            Text(
                                text = TimeFormatters.formatDurationMs(progressMs),
                                fontFamily = SpaceMonoFamily,
                                fontSize = 11.5.sp,
                                color = Color(0xFFB4B7C2),
                            )
                            Text(
                                text = if (playback != null && playback.durationMs > 0L) {
                                    TimeFormatters.formatDurationMs(playback.durationMs)
                                } else {
                                    "--:--"
                                },
                                fontFamily = SpaceMonoFamily,
                                fontSize = 11.5.sp,
                                color = Color(0xFF9A9CA6),
                            )
                        }
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(22.dp, Alignment.CenterHorizontally),
                    ) {
                        Box(
                            modifier = Modifier
                                .size(48.dp)
                                .clip(CircleShape)
                                .background(Color(0xFF1A1D24))
                                .border(BorderStroke(0.9.dp, Color(0xFF2D3038)), CircleShape)
                                .clickable {
                                    haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                    onSpotifyControl("faixa anterior")
                                },
                            contentAlignment = Alignment.Center,
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.SkipPrevious,
                                contentDescription = "Anterior",
                                tint = Color(0xFFF5F5F7),
                                modifier = Modifier.size(28.dp),
                            )
                        }
                        Box(
                            modifier = Modifier
                                .size(62.dp)
                                .clip(CircleShape)
                                .background(accent)
                                .clickable {
                                    haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                    onSpotifyControl(if (playback?.isPlaying == true) "pausar" else "tocar")
                                },
                            contentAlignment = Alignment.Center,
                        ) {
                            Icon(
                                imageVector = if (playback?.isPlaying == true) Icons.Rounded.Pause else Icons.Rounded.PlayArrow,
                                contentDescription = if (playback?.isPlaying == true) "Pausar" else "Tocar",
                                tint = Color.Black,
                                modifier = Modifier.size(34.dp),
                            )
                        }
                        Box(
                            modifier = Modifier
                                .size(48.dp)
                                .clip(CircleShape)
                                .background(Color(0xFF1A1D24))
                                .border(BorderStroke(0.9.dp, Color(0xFF2D3038)), CircleShape)
                                .clickable {
                                    haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                    onSpotifyControl("próxima faixa")
                                },
                            contentAlignment = Alignment.Center,
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.SkipNext,
                                contentDescription = "Próxima",
                                tint = Color(0xFFF5F5F7),
                                modifier = Modifier.size(28.dp),
                            )
                        }
                    }
                }
            }

            Spacer(modifier = Modifier.weight(1f))
        }
    }
}

@Composable
fun FullscreenFocusPage(
    onEnterRestMode: () -> Unit,
    nowMs: Long,
    batteryPct: Int,
    isCharging: Boolean,
    isWorkTime: Boolean,
    isIndustrial: Boolean,
    weather: WeatherSnapshot?,
    pomodoro: PomodoroState,
    activeRedmineTimerIssue: RedmineIssue?,
    activeRedmineTimerStartedMs: Long?,
    todayEvents: List<CalendarEvent>,
    onSelectPage: (StandByPage) -> Unit,
    onTogglePomodoro: () -> Unit,
    onSelectPomodoroPreset: (PomodoroPreset) -> Unit,
    onResetPomodoro: () -> Unit,
    onClearPomodoroLinkedIssue: () -> Unit,
    onStopAndLogRedmineTimer: (RedmineIssue) -> Unit,
    onOpenSpotlight: () -> Unit = {},
    modifier: Modifier = Modifier,
) {
    val context = LocalContext.current
    val haptics = LocalHapticFeedback.current
    val density = LocalDensity.current
    val swipeThresholdPx = remember(density) { with(density) { 72.dp.toPx() } }
    val clockSpotlightSwipe = rememberSpotlightSwipeModifier(onOpenSpotlight)

    val accent = if (isIndustrial) IndustrialColors.Orange else Color(0xFF5BD15F)
    val surface = if (isIndustrial) IndustrialColors.Surface else Color(0xFF14161B)
    val border = if (isIndustrial) IndustrialColors.SurfaceBorder else Color(0xFF272930)
    val nextEvent = remember(todayEvents, nowMs) {
        todayEvents
            .filter { !it.isAllDay && it.endTimeMs > nowMs }
            .minByOrNull { it.startTimeMs }
    }
    val nextCountdown = remember(nextEvent, nowMs) {
        nextEvent?.let { formatMeetingCountdown(it, nowMs) }
    }

    Column(
        modifier = modifier
            .fillMaxSize()
            .background(Color.Black)
            .pointerInput(swipeThresholdPx) {
                var totalDrag = 0f
                detectHorizontalDragGestures(
                    onDragStart = { totalDrag = 0f },
                    onHorizontalDrag = { _, delta -> totalDrag += delta },
                    onDragEnd = {
                        if (totalDrag < -swipeThresholdPx) {
                            haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                            onSelectPage(StandByPage.DASHBOARD)
                        }
                        totalDrag = 0f
                    },
                    onDragCancel = { totalDrag = 0f },
                )
            }
            .padding(horizontal = 16.dp, vertical = 10.dp),
        verticalArrangement = Arrangement.SpaceBetween,
    ) {
        // Top row
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(5.dp),
                modifier = Modifier
                    .clip(RoundedCornerShape(999.dp))
                    .background(Color(0xFF1A1D24))
                    .border(BorderStroke(0.8.dp, border), RoundedCornerShape(999.dp))
                    .padding(horizontal = 9.dp, vertical = 4.dp),
            ) {
                Icon(
                    imageVector = if (isWorkTime) Icons.Rounded.WorkOutline else Icons.Rounded.NightsStay,
                    contentDescription = null,
                    tint = if (isWorkTime) accent else Color(0xFF5CC8FF),
                    modifier = Modifier.size(13.dp),
                )
                Text(
                    text = if (isWorkTime) "Trabalho" else "Noite",
                    fontSize = 10.5.sp,
                    fontWeight = FontWeight.SemiBold,
                    color = Color(0xFFF5F5F7),
                )
            }
            StandByPageSwitcherPill(
                onEnterRestMode = onEnterRestMode,
                activePage = StandByPage.FOCUS,
                isIndustrial = isIndustrial,
                onSelectPage = onSelectPage,
            )
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(4.dp),
            ) {
                Icon(
                    imageVector = if (isCharging) Icons.Rounded.BatteryChargingFull else Icons.Rounded.Battery5Bar,
                    contentDescription = null,
                    tint = if (isCharging) Color(0xFF5BD15F) else Color(0xFFC8CAD0),
                    modifier = Modifier.size(14.dp),
                )
            }
        }

        // Center 2-column layout: Giant clock + Pomodoro / Redmine Timer Card
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .weight(1f)
                .padding(vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(24.dp),
        ) {
            Column(
                modifier = Modifier
                    .weight(1f)
                    .then(clockSpotlightSwipe),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(4.dp),
            ) {
                Text(
                    text = TimeFormatters.formatClock(nowMs),
                    fontSize = 78.sp,
                    lineHeight = 82.sp,
                    fontWeight = FontWeight.Bold,
                    fontFamily = if (isIndustrial) SpaceGroteskFamily else null,
                    color = Color(0xFFF5F5F7),
                    style = StandByTypography.titleLarge.copy(
                        fontFeatureSettings = "tnum",
                        letterSpacing = (-2.5).sp,
                    ),
                )
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Text(
                        text = TimeFormatters.formatShortDate(nowMs),
                        fontSize = 14.sp,
                        color = Color(0xFF9A9CA6),
                    )
                    if (weather != null) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(4.dp),
                        ) {
                            Icon(
                                imageVector = weatherIconFor(weather.conditionKind),
                                contentDescription = null,
                                tint = Color(0xFFF59E0B),
                                modifier = Modifier.size(14.dp),
                            )
                            Text(
                                text = "${weather.tempC}°",
                                fontSize = 13.sp,
                                color = Color(0xFFC8CAD0),
                                fontFamily = SpaceMonoFamily,
                            )
                        }
                    }
                }
            }

            Column(
                modifier = Modifier
                    .weight(1f)
                    .clip(RoundedCornerShape(22.dp))
                    .background(surface)
                    .border(BorderStroke(1.dp, if (pomodoro.isRunning) accent.copy(alpha = 0.6f) else border), RoundedCornerShape(22.dp))
                    .padding(horizontal = 18.dp, vertical = 14.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Timer,
                        contentDescription = null,
                        tint = accent,
                        modifier = Modifier.size(16.dp),
                    )
                    Text(
                        text = if (pomodoro.isRunning) "FOCO ATIVO" else "POMODORO",
                        fontSize = 11.sp,
                        fontWeight = FontWeight.Bold,
                        color = accent,
                        letterSpacing = 1.sp,
                    )
                }

                Text(
                    text = pomodoro.formatRemaining(),
                    fontFamily = SpaceMonoFamily,
                    fontSize = 44.sp,
                    lineHeight = 46.sp,
                    fontWeight = FontWeight.Bold,
                    color = Color(0xFFF5F5F7),
                )

                if (pomodoro.linkedIssueId != null) {
                    Row(
                        modifier = Modifier
                            .clip(RoundedCornerShape(999.dp))
                            .background(Color(0xFF1E2027))
                            .padding(horizontal = 10.dp, vertical = 3.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(5.dp),
                    ) {
                        Text(
                            text = "#${pomodoro.linkedIssueId} · ${pomodoro.linkedIssueSubject.orEmpty()}",
                            fontSize = 10.5.sp,
                            color = accent,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f, fill = false),
                        )
                        Icon(
                            imageVector = Icons.Rounded.Close,
                            contentDescription = "Desvincular",
                            tint = Color(0xFF9A9CA6),
                            modifier = Modifier
                                .size(13.dp)
                                .clickable(onClick = onClearPomodoroLinkedIssue),
                        )
                    }
                }

                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    PomodoroPreset.entries.forEach { preset ->
                        val selected = pomodoro.preset == preset
                        Box(
                            modifier = Modifier
                                .clip(RoundedCornerShape(999.dp))
                                .background(if (selected) accent.copy(alpha = 0.2f) else Color(0xFF1E2027))
                                .border(
                                    BorderStroke(0.8.dp, if (selected) accent else border),
                                    RoundedCornerShape(999.dp),
                                )
                                .clickable { onSelectPomodoroPreset(preset) }
                                .padding(horizontal = 10.dp, vertical = 4.dp),
                        ) {
                            Text(
                                text = preset.label,
                                fontFamily = SpaceMonoFamily,
                                fontSize = 10.5.sp,
                                color = if (selected) accent else Color(0xFFC8CAD0),
                            )
                        }
                    }
                }

                Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    Row(
                        modifier = Modifier
                            .clip(RoundedCornerShape(999.dp))
                            .background(accent)
                            .clickable {
                                haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                onTogglePomodoro()
                            }
                            .padding(horizontal = 18.dp, vertical = 8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(5.dp),
                    ) {
                        Icon(
                            imageVector = if (pomodoro.isRunning) Icons.Rounded.Pause else Icons.Rounded.PlayArrow,
                            contentDescription = null,
                            tint = Color.Black,
                            modifier = Modifier.size(18.dp),
                        )
                        Text(
                            text = if (pomodoro.isRunning) "Pausar" else "Iniciar",
                            fontSize = 12.sp,
                            fontWeight = FontWeight.Bold,
                            color = Color.Black,
                        )
                    }
                    Box(
                        modifier = Modifier
                            .size(34.dp)
                            .clip(CircleShape)
                            .background(Color(0xFF1E2027))
                            .border(BorderStroke(0.8.dp, border), CircleShape)
                            .clickable {
                                haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                onResetPomodoro()
                            },
                        contentAlignment = Alignment.Center,
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.RestartAlt,
                            contentDescription = "Reiniciar",
                            tint = Color(0xFFC8CAD0),
                            modifier = Modifier.size(18.dp),
                        )
                    }
                }

                if (activeRedmineTimerIssue != null && activeRedmineTimerStartedMs != null) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(10.dp))
                            .background(Color(0xFF1E2027))
                            .border(BorderStroke(0.8.dp, Color(0xFFF59E0B).copy(alpha = 0.5f)), RoundedCornerShape(10.dp))
                            .padding(horizontal = 10.dp, vertical = 6.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        Text(
                            text = "#${activeRedmineTimerIssue.id} · ${formatTimerElapsed(activeRedmineTimerStartedMs, nowMs)}",
                            fontFamily = SpaceMonoFamily,
                            fontSize = 10.5.sp,
                            color = Color(0xFFF59E0B),
                            modifier = Modifier.weight(1f),
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                        Box(
                            modifier = Modifier
                                .clip(RoundedCornerShape(999.dp))
                                .background(Color(0xFFF59E0B))
                                .clickable { onStopAndLogRedmineTimer(activeRedmineTimerIssue) }
                                .padding(horizontal = 8.dp, vertical = 3.dp),
                        ) {
                            Text("Parar & registrar", fontSize = 9.5.sp, fontWeight = FontWeight.Bold, color = Color.Black)
                        }
                    }
                }
            }
        }

        // Bottom strip: next meeting countdown
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .height(38.dp)
                .clip(RoundedCornerShape(12.dp))
                .background(surface)
                .border(BorderStroke(0.8.dp, border), RoundedCornerShape(12.dp))
                .padding(horizontal = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Icon(
                imageVector = Icons.Rounded.CalendarToday,
                contentDescription = null,
                tint = Color(0xFF5CC8FF),
                modifier = Modifier.size(14.dp),
            )
            if (nextEvent != null) {
                Text(
                    text = "${TimeFormatters.formatClock(nextEvent.startTimeMs)} · ${nextEvent.title}",
                    fontSize = 12.sp,
                    fontWeight = FontWeight.Medium,
                    color = Color(0xFFF5F5F7),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f),
                )
                if (nextCountdown != null) {
                    Text(
                        text = nextCountdown.first,
                        fontFamily = SpaceMonoFamily,
                        fontSize = 11.sp,
                        color = if (nextCountdown.second) Color(0xFFF59E0B) else Color(0xFF5CC8FF),
                    )
                }
                nextEvent.meetingLink?.let { link ->
                    Row(
                        modifier = Modifier
                            .clip(RoundedCornerShape(999.dp))
                            .background(Color(0xFF5CC8FF))
                            .clickable { openMeetingLink(context, link) }
                            .padding(horizontal = 10.dp, vertical = 4.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(4.dp),
                    ) {
                        Icon(Icons.Rounded.Videocam, contentDescription = null, tint = Color.Black, modifier = Modifier.size(13.dp))
                        Text("Entrar", fontSize = 10.5.sp, fontWeight = FontWeight.Bold, color = Color.Black)
                    }
                }
            } else {
                Text(
                    text = "Sem próximas reuniões hoje",
                    fontSize = 12.sp,
                    color = Color(0xFF9A9CA6),
                )
            }
        }
    }
}
