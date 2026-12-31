package com.personalcontrol.center.feature.dashboard

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalDensity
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
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.res.painterResource
import com.personalcontrol.center.R
import com.personalcontrol.center.core.common.ServiceType
import com.personalcontrol.center.core.synchronization.SyncState
import java.time.Instant
import java.time.ZoneId
import java.time.ZoneOffset
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import coil3.compose.AsyncImage
import com.personalcontrol.center.core.design.*
import com.personalcontrol.center.domain.model.*
import com.personalcontrol.center.feature.lumihome.LumiCalendar
import com.personalcontrol.center.feature.lumihome.AgendaPalette
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.time.LocalDate
import java.time.YearMonth
import androidx.compose.runtime.saveable.rememberSaveable

@Composable
internal fun MesaDashboardContent(
    destination: MesaDestination,
    state: DashboardUiState,
    now: Long,
    battery: Int,
    online: Boolean,
    vm: DashboardViewModel,
    onCalendar: () -> Unit,
    onRedmine: (Int?) -> Unit,
    onReminders: () -> Unit,
    onSpotlight: () -> Unit,
    onEndOfDay: () -> Unit,
    highlightEndOfDay: Boolean,
) {
    val compactPhone = LocalConfiguration.current.smallestScreenWidthDp in 1..599
    val navigate = LocalMesaNavigate.current
    val indicators = rememberMesaChangeIndicators(state.snapshot)
    MesaFrame(destination, onSpotlight = onSpotlight, onEndOfDay = onEndOfDay,
        highlightEndOfDay = highlightEndOfDay, onDestinationSelected = {
            when (it) {
                MesaDestination.REDMINE -> indicators.markViewed(MesaIndicator.REDMINE)
                MesaDestination.AGENDA -> {
                    indicators.markViewed(MesaIndicator.CALENDAR)
                    indicators.markViewed(MesaIndicator.REMINDERS)
                }
                else -> Unit
            }
        }) {
        if (destination != MesaDestination.PLAYER && destination != MesaDestination.HOME) MesaStatus(now, battery, online)
        when (destination) {
            MesaDestination.PLAYER -> FullscreenPlayerPage(
                onEnterRestMode = vm::enterRestMode, playback = state.snapshot.spotify, nowMs = now,
                batteryPct = battery, isCharging = state.isCharging, isOnline = online, isIndustrial = false,
                onSelectPage = { navigate(MesaDestination.HOME) }, onSpotifyControl = vm::onSpotifyControlRequested,
                onOpenSpotifyApp = vm::openSpotifyApp, onOpenSpotlight = onSpotlight, showPageSwitcher = false,
            )
            MesaDestination.SPOTLIGHT -> Unit
            MesaDestination.AGENDA -> MesaAgenda(state, vm, onCalendar, onReminders)
            else -> {
                Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                    Row(Modifier.weight(1f), verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(5.dp)) {
                        state.weather?.let { weather ->
                            Icon(weatherIconFor(weather.conditionKind), weather.conditionLabel,
                                Modifier.size(17.dp), tint = MesaColors.Blue)
                            MesaText(weather.conditionLabel, 12, MesaColors.Blue)
                            MesaText("·  ${weather.tempC}°", 12, MesaColors.Amber)
                        }
                    }
                    Icon(if (online) Icons.Rounded.Wifi else Icons.Rounded.WifiOff, "Rede",
                        Modifier.size(17.dp), tint = if (online) MesaColors.Muted else MesaColors.Track)
                    Spacer(Modifier.width(6.dp))
                    Icon(if (state.isCharging) Icons.Rounded.BatteryChargingFull else Icons.Rounded.BatteryFull,
                        if (battery >= 0) "Bateria $battery%" else "Bateria", Modifier.size(17.dp), tint = MesaColors.Green)
                }
                Column {
                    MesaText(formatMesa(now, "HH:mm"), 50, bold = true)
                    MesaText(formatMesa(now, "EEE, d 'de' MMM").replaceFirstChar { it.titlecase(Locale.forLanguageTag("pt-BR")) },
                        13, MesaColors.Muted)
                }
                Spacer(Modifier.weight(1f))
                BoxWithConstraints(Modifier.fillMaxWidth()) {
                    val open = state.snapshot.redmineIssues.count { !it.statusName.contains("fech", true) }
                    val next = nextMesaEvent(state.snapshot.calendarEvents, now)
                    val password = findPasswordReminder(state.snapshot.reminders)
                    val calendarDate = next?.let {
                        Instant.ofEpochMilli(it.startTimeMs).atZone(if (it.isAllDay) ZoneOffset.UTC else ZoneId.systemDefault()).toLocalDate()
                    } ?: LocalDate.now()
                    val pending = state.snapshot.reminders.withoutPasswordList().filterNot { it.isCompleted }
                    val calendarSubtitle = next?.let {
                        if (it.isAllDay) "Dia todo" else formatMesa(it.startTimeMs, "dd/MM · HH:mm")
                    } ?: "Sem eventos"
                    val spacious = !compactPhone && maxWidth >= 600.dp
                    val rowGap = if (compactPhone) 8.dp else if (spacious) 12.dp else 10.dp
                    val shortcutHeight = if (compactPhone) 56.dp else if (spacious) 88.dp else 68.dp
                    val sideBySide = maxWidth >= 470.dp
                    val playerHeight = if (sideBySide) shortcutHeight * 2 + rowGap else if (compactPhone) 108.dp else 140.dp
                    if (sideBySide) {
                        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(rowGap)) {
                            MesaHomePlayer(state.snapshot.spotify, now, vm::onSpotifyControlRequested, vm::openSpotifyApp,
                                { navigate(MesaDestination.PLAYER) }, Modifier.weight(1.4f).height(playerHeight), spacious = spacious)
                            Column(Modifier.weight(2f), verticalArrangement = Arrangement.spacedBy(rowGap)) {
                                Row(horizontalArrangement = Arrangement.spacedBy(rowGap)) {
                                    MesaShortcut("Redmine", "$open abertas · %.1fh/%.0fh".format(state.snapshot.redmineLoggedTodayHours, state.snapshot.redmineDailyHoursGoal),
                                        Icons.Rounded.Assignment, Modifier.weight(1f), height = shortcutHeight, redmineLogo = true, hasUpdates = indicators.hasChanges(MesaIndicator.REDMINE)) {
                                        indicators.markViewed(MesaIndicator.REDMINE); onRedmine(null)
                                    }
                                    MesaShortcut(next?.title ?: "Agenda", calendarSubtitle,
                                        Icons.Rounded.CalendarMonth, Modifier.weight(1f), height = shortcutHeight, dateBadge = calendarDate, hasUpdates = indicators.hasChanges(MesaIndicator.CALENDAR)) {
                                        indicators.markViewed(MesaIndicator.CALENDAR)
                                        indicators.markViewed(MesaIndicator.REMINDERS)
                                        navigate(MesaDestination.AGENDA)
                                    }
                                }
                                Row(horizontalArrangement = Arrangement.spacedBy(rowGap)) {
                                    MesaShortcut("Senha Mestre", password?.title ?: "Sem senha", Icons.Rounded.Key,
                                        Modifier.weight(1f), height = shortcutHeight) { onReminders() }
                                    MesaShortcut("Lembretes", pending.firstOrNull()?.title ?: "Tudo concluído",
                                        if (pending.isEmpty()) Icons.Rounded.CheckCircle else Icons.Rounded.WarningAmber,
                                        Modifier.weight(1f), height = shortcutHeight, onAdd = vm::openQuickAddReminder, hasUpdates = indicators.hasChanges(MesaIndicator.REMINDERS)) {
                                        indicators.markViewed(MesaIndicator.CALENDAR)
                                        indicators.markViewed(MesaIndicator.REMINDERS)
                                        navigate(MesaDestination.AGENDA)
                                    }
                                }
                            }
                        }
                    } else {
                        Column(verticalArrangement = Arrangement.spacedBy(rowGap)) {
                            MesaHomePlayer(state.snapshot.spotify, now, vm::onSpotifyControlRequested, vm::openSpotifyApp,
                                { navigate(MesaDestination.PLAYER) }, Modifier.fillMaxWidth().height(playerHeight), spacious = false)
                            Row(horizontalArrangement = Arrangement.spacedBy(rowGap)) {
                                MesaShortcut("Redmine", "$open abertas", Icons.Rounded.Assignment, Modifier.weight(1f), height = shortcutHeight, redmineLogo = true, hasUpdates = indicators.hasChanges(MesaIndicator.REDMINE)) {
                                        indicators.markViewed(MesaIndicator.REDMINE); onRedmine(null)
                                    }
                                MesaShortcut(next?.title ?: "Agenda", calendarSubtitle, Icons.Rounded.CalendarMonth, Modifier.weight(1f), height = shortcutHeight, dateBadge = calendarDate, hasUpdates = indicators.hasChanges(MesaIndicator.CALENDAR)) {
                                        indicators.markViewed(MesaIndicator.CALENDAR)
                                        indicators.markViewed(MesaIndicator.REMINDERS)
                                        navigate(MesaDestination.AGENDA)
                                    }
                            }
                            Row(horizontalArrangement = Arrangement.spacedBy(rowGap)) {
                                MesaShortcut("Senha Mestre", password?.title ?: "Sem senha", Icons.Rounded.Key, Modifier.weight(1f), height = shortcutHeight) { onReminders() }
                                MesaShortcut("Lembretes", pending.firstOrNull()?.title ?: "Tudo concluído",
                                        if (pending.isEmpty()) Icons.Rounded.CheckCircle else Icons.Rounded.WarningAmber,
                                    Modifier.weight(1f), height = shortcutHeight, onAdd = vm::openQuickAddReminder, hasUpdates = indicators.hasChanges(MesaIndicator.REMINDERS)) {
                                        indicators.markViewed(MesaIndicator.CALENDAR)
                                        indicators.markViewed(MesaIndicator.REMINDERS)
                                        navigate(MesaDestination.AGENDA)
                                    }
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
internal fun MesaStatus(now: Long, battery: Int, online: Boolean, showTime: Boolean = true, alignStart: Boolean = false) {
    Row(Modifier.fillMaxWidth(), horizontalArrangement = if (alignStart) Arrangement.Start else Arrangement.End,
        verticalAlignment = Alignment.CenterVertically) {
        if (showTime) {
            MesaText(formatMesa(now, "HH:mm"), 12, MesaColors.Text)
            Spacer(Modifier.width(8.dp))
        }
        Icon(Icons.Rounded.Wifi, "Rede", Modifier.size(15.dp), tint = if (online) MesaColors.Muted else MesaColors.Track)
        Spacer(Modifier.width(6.dp))
        Icon(Icons.Rounded.BatteryFull, "Bateria", Modifier.size(15.dp), tint = MesaColors.Green)
        MesaText(if (battery >= 0) "$battery%" else "—", 12, MesaColors.Muted)
    }
}

@Composable
private fun MesaShortcut(title: String, subtitle: String, icon: ImageVector, modifier: Modifier,
                         height: Dp = 68.dp,
                         onAdd: (() -> Unit)? = null, redmineLogo: Boolean = false, dateBadge: LocalDate? = null,
                         hasUpdates: Boolean = false, onClick: () -> Unit) {
    val accent = MesaColors.Green
    val spacious = height >= 76.dp
    Row(modifier.height(height).drawWithContent {
        drawContent()
        if (hasUpdates) drawCircle(accent, radius = 4.dp.toPx(),
            center = Offset(size.width - 9.dp.toPx(), 9.dp.toPx()))
    }.clip(RoundedCornerShape(15.dp)).background(MesaColors.Panel)
        .border(1.dp, MesaColors.Border, RoundedCornerShape(15.dp)).clickable(onClick = onClick)
        .padding(horizontal = if (spacious) 14.dp else 10.dp, vertical = if (spacious) 12.dp else 9.dp),
        verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(if (spacious) 12.dp else 9.dp)) {
        val badgeCorner = RoundedCornerShape(if (spacious) 11.dp else 9.dp)
        Box(Modifier.size(if (spacious) 42.dp else 34.dp).clip(badgeCorner).background(MesaColors.Track)
            .border(0.6.dp, MesaColors.Border, badgeCorner), contentAlignment = Alignment.Center) {
            when {
                redmineLogo -> Icon(painterResource(R.drawable.ic_redmine_logo), "Redmine", Modifier.size(if (spacious) 26.dp else 21.dp), tint = Color.Unspecified)
                dateBadge != null -> Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    MesaText(dateBadge.format(java.time.format.DateTimeFormatter.ofPattern("EEE", Locale.forLanguageTag("pt-BR")))
                        .trimEnd('.').uppercase(Locale.forLanguageTag("pt-BR")), if (spacious) 9 else 8, MesaColors.Amber, true)
                    MesaText(dateBadge.dayOfMonth.toString(), if (spacious) 16 else 13, MesaColors.Text, true)
                }
                else -> Icon(icon, null, Modifier.size(if (spacious) 22.dp else 18.dp), tint = when (icon) {
                    Icons.Rounded.Key -> MesaColors.Amber
                    Icons.Rounded.CheckCircle -> MesaColors.Success
                    Icons.Rounded.WarningAmber -> MesaColors.Amber
                    else -> MesaColors.Muted
                })
            }
        }
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
            MesaText(title, if (spacious) 15 else 14, bold = true)
            MesaText(subtitle, if (spacious) 12 else 11, MesaColors.Muted)
        }
        if (onAdd != null) {
            Icon(Icons.Rounded.Add, "Novo lembrete", Modifier.size(if (spacious) 30.dp else 26.dp).clip(CircleShape)
                .background(MesaColors.Track).clickable(onClick = onAdd).padding(if (spacious) 6.dp else 5.dp), tint = MesaColors.Text)
        }
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun MesaHomePlayer(playback: SpotifyPlayback?, now: Long, control: (String) -> Unit,
                           openSpotify: () -> Unit, openPlayer: () -> Unit, modifier: Modifier,
                           spacious: Boolean = false) {
    val threshold = with(LocalDensity.current) { 48.dp.toPx() }
    val latestControl by rememberUpdatedState(control)
    var progressNow by remember(playback?.syncedAt, playback?.isPlaying) { mutableLongStateOf(now) }
    LaunchedEffect(playback?.syncedAt, playback?.isPlaying) {
        if (playback?.isPlaying == true) {
            while (true) {
                kotlinx.coroutines.delay(1_000L)
                progressNow = System.currentTimeMillis()
            }
        }
    }
    val toggle = { control(if (playback?.isPlaying == true) "pausar" else "tocar") }
    val controlBtnSize = if (spacious) 36.dp else 32.dp
    val controlIconSize = if (spacious) 20.dp else 18.dp
    Column(modifier.clip(RoundedCornerShape(15.dp)).background(MesaColors.Panel)
        .border(1.dp, MesaColors.Border, RoundedCornerShape(15.dp))
        .combinedClickable(onClick = toggle, onLongClick = openSpotify)
        .pointerInput(threshold) {
            var distance = 0f
            detectHorizontalDragGestures(
                onDragStart = { distance = 0f },
                onHorizontalDrag = { _, amount -> distance += amount },
                onDragEnd = {
                    if (distance > threshold) latestControl("faixa anterior")
                    else if (distance < -threshold) latestControl("próxima faixa")
                },
            )
        }.padding(if (spacious) 16.dp else 12.dp), verticalArrangement = Arrangement.SpaceBetween) {
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(if (spacious) 14.dp else 10.dp)) {
            MesaArtwork(playback, Modifier.size(if (spacious) 88.dp else 64.dp).combinedClickable(onClick = openPlayer, onLongClick = openSpotify))
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(if (spacious) 6.dp else 4.dp)) {
                MesaText(playback?.trackName ?: "Sem reprodução", if (spacious) 16 else 14, bold = true)
                MesaText(playback?.artistName ?: "Spotify", if (spacious) 13 else 12, MesaColors.Muted)
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(if (spacious) 10.dp else 8.dp)) {
                    MesaControl(Icons.Rounded.SkipPrevious, "Faixa anterior", buttonSize = controlBtnSize, iconSize = controlIconSize) { control("faixa anterior") }
                    MesaControl(if (playback?.isPlaying == true) Icons.Rounded.Pause else Icons.Rounded.PlayArrow,
                        if (playback?.isPlaying == true) "Pausar" else "Tocar", primary = true, buttonSize = controlBtnSize, iconSize = controlIconSize, onClick = toggle)
                    MesaControl(Icons.Rounded.SkipNext, "Próxima faixa", buttonSize = controlBtnSize, iconSize = controlIconSize) { control("próxima faixa") }
                }
            }
        }
        MesaProgress(playback, progressNow, barHeight = if (spacious) 6.dp else 5.dp)
    }
}

@Composable
private fun MesaArtwork(playback: SpotifyPlayback?, modifier: Modifier) {
    Box(modifier.clip(RoundedCornerShape(9.dp)).background(MesaColors.Track), contentAlignment = Alignment.Center) {
        val url = playback?.albumArtUrl?.takeIf { it.isNotBlank() }
        if (url != null) AsyncImage(url, "Capa do álbum", Modifier.fillMaxSize(), contentScale = ContentScale.Crop)
        else Icon(Icons.Rounded.MusicNote, null, Modifier.size(30.dp), tint = MesaColors.Green)
    }
}

@Composable
private fun MesaControls(playback: SpotifyPlayback?, control: (String) -> Unit) {
    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.Center, verticalAlignment = Alignment.CenterVertically) {
        MesaControl(Icons.Rounded.SkipPrevious, "Faixa anterior") { control("faixa anterior") }
        MesaControl(if (playback?.isPlaying == true) Icons.Rounded.Pause else Icons.Rounded.PlayArrow,
            if (playback?.isPlaying == true) "Pausar" else "Tocar", primary = true) {
            control(if (playback?.isPlaying == true) "pausar" else "tocar")
        }
        MesaControl(Icons.Rounded.SkipNext, "Próxima faixa") { control("próxima faixa") }
    }
}

@Composable
private fun MesaControl(icon: ImageVector, label: String, primary: Boolean = false,
                        buttonSize: Dp = 30.dp, iconSize: Dp = 17.dp, onClick: () -> Unit) {
    Box(Modifier.padding(horizontal = 3.dp).size(buttonSize).clip(CircleShape)
        .background(if (primary) MesaColors.Green else Color.Transparent).clickable(onClick = onClick),
        contentAlignment = Alignment.Center) {
        Icon(icon, label, Modifier.size(iconSize), tint = if (primary) MesaColors.OnGreen else MesaColors.Text)
    }
}

@Composable
private fun MesaProgress(playback: SpotifyPlayback?, now: Long, barHeight: Dp = 5.dp) {
    val duration = playback?.durationMs?.coerceAtLeast(1) ?: 1
    val elapsed = if (playback == null) 0 else (playback.progressMs +
        if (playback.isPlaying) (now - playback.syncedAt).coerceAtLeast(0) else 0).coerceIn(0, duration)
    Box(Modifier.fillMaxWidth().height(barHeight).clip(CircleShape).background(MesaColors.Track)) {
        Box(Modifier.fillMaxWidth((elapsed.toFloat() / duration).coerceIn(0f, 1f)).fillMaxHeight()
            .background(MesaColors.Green, CircleShape))
    }
}

@Composable
internal fun MesaPlayer(playback: SpotifyPlayback?, now: Long, control: (String) -> Unit) {
    Column(Modifier.fillMaxWidth().padding(horizontal = 10.dp, vertical = 8.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(15.dp)) {
            MesaArtwork(playback, Modifier.size(108.dp))
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(7.dp)) {
                MesaText(playback?.trackName ?: "Sem reprodução", 23, bold = true)
                MesaText(listOfNotNull(playback?.artistName, playback?.albumName?.takeIf { it.isNotBlank() })
                    .joinToString(" · ").ifBlank { "Spotify" }, 13, MesaColors.Muted)
                MesaProgress(playback, now)
            }
        }
        MesaControls(playback, control)
    }
}

@Composable
private fun MesaAgenda(state: DashboardUiState, vm: DashboardViewModel, onCalendar: () -> Unit, onReminders: () -> Unit) {
    LaunchedEffect(Unit) { vm.refreshCalendar() }
    val status = state.snapshot.syncStatuses[ServiceType.CALENDAR]?.state
    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        MesaText("Agenda & Lembretes", 19, bold = true, modifier = Modifier.weight(1f))
        when (status) {
            SyncState.SYNCING -> MesaText("Sincronizando…", 11, MesaColors.Muted)
            SyncState.ERROR -> MesaText(state.snapshot.syncStatuses[ServiceType.CALENDAR]?.lastError
                ?: "Falha na sincronização", 11, MesaColors.Amber, modifier = Modifier.weight(1f))
            SyncState.DISCONNECTED -> MesaText("Agenda desconectada", 11, MesaColors.Muted)
            else -> Unit
        }
        if (status != SyncState.SYNCING) MesaPill("Sincronizar", onClick = vm::refreshCalendar)
    }
    LumiCalendar(
        events = state.snapshot.calendarEvents,
        reminders = state.snapshot.reminders,
        palette = AgendaPalette(
            surface = MesaColors.Panel, card = MesaColors.Tile, border = MesaColors.Border,
            primary = MesaColors.Green, ink = MesaColors.OnGreen, text = MesaColors.Text, muted = MesaColors.Muted,
        ),
        onToggleReminder = vm::toggleReminder,
        onAddReminder = vm::openQuickAddReminder,
        onOpenCalendar = onCalendar,
        onOpenReminders = onReminders,
        showUpcoming = true,
    )
}

internal fun nextMesaEvent(events: List<CalendarEvent>, now: Long, zone: ZoneId = ZoneId.systemDefault()): CalendarEvent? {
    val appointment = events.filter { !it.isAllDay && it.endTimeMs > now }.minByOrNull { it.startTimeMs }
    if (appointment != null) return appointment
    val today = Instant.ofEpochMilli(now).atZone(zone).toLocalDate()
    return events.filter {
        it.isAllDay && Instant.ofEpochMilli(it.endTimeMs).atZone(ZoneOffset.UTC).toLocalDate().isAfter(today)
    }.minByOrNull { it.startTimeMs }
}

private fun formatMesa(ms: Long, pattern: String): String =
    SimpleDateFormat(pattern, Locale.forLanguageTag("pt-BR")).format(Date(ms))

private fun greetingFor(ms: Long): String = when (formatMesa(ms, "HH").toInt()) {
    in 5..11 -> "Bom dia"
    in 12..17 -> "Boa tarde"
    else -> "Boa noite"
}
