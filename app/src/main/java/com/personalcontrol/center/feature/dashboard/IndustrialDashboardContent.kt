package com.personalcontrol.center.feature.dashboard

import android.app.Activity
import android.content.Context
import android.os.BatteryManager
import android.speech.RecognizerIntent
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.Send
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Battery5Bar
import androidx.compose.material.icons.rounded.BatteryChargingFull
import androidx.compose.material.icons.rounded.Checklist
import androidx.compose.material.icons.rounded.EditNote
import androidx.compose.material.icons.rounded.NightsStay
import androidx.compose.material.icons.rounded.WorkOutline
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.ExpandLess
import androidx.compose.material.icons.rounded.ExpandMore
import androidx.compose.material.icons.rounded.Mail
import androidx.compose.material.icons.rounded.Mic
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Schedule
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material.icons.rounded.SkipNext
import androidx.compose.material.icons.rounded.SkipPrevious
import androidx.compose.material.icons.rounded.Timer
import androidx.compose.material.icons.rounded.Videocam
import androidx.compose.material.icons.rounded.WifiOff
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.foundation.layout.widthIn
import androidx.compose.material3.Surface
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.compose.ui.window.Popup
import androidx.compose.ui.window.PopupProperties
import com.personalcontrol.center.R
import com.personalcontrol.center.core.common.ChatGptAppLauncher
import com.personalcontrol.center.core.common.MetaAiAppLauncher
import com.personalcontrol.center.core.common.PomodoroPreset
import com.personalcontrol.center.core.common.PomodoroState
import com.personalcontrol.center.core.common.ServiceType
import com.personalcontrol.center.core.common.TimeFormatters
import com.personalcontrol.center.core.datastore.BrightnessMode
import com.personalcontrol.center.core.design.AiAuraTheme
import com.personalcontrol.center.core.design.AiCenterModalDialog
import com.personalcontrol.center.core.design.GeistFamily
import com.personalcontrol.center.core.design.IndustrialColors
import com.personalcontrol.center.core.design.IndustrialScreenFrame
import com.personalcontrol.center.core.design.IndustrialTypography
import com.personalcontrol.center.core.design.IndustrialVinylArtwork
import com.personalcontrol.center.core.design.InstalledAppIcon
import com.personalcontrol.center.core.design.MetaAiRingIcon
import com.personalcontrol.center.core.design.SpaceGroteskFamily
import com.personalcontrol.center.core.design.SpaceMonoFamily
import com.personalcontrol.center.core.design.TripleConcentricActivityRings
import com.personalcontrol.center.core.design.extractAlbumAccentColor
import com.personalcontrol.center.domain.model.CalendarEvent
import com.personalcontrol.center.domain.model.CodexDataSource
import com.personalcontrol.center.domain.model.CodexUsageSummary
import com.personalcontrol.center.domain.model.RedmineIssue
import com.personalcontrol.center.domain.model.Reminder
import com.personalcontrol.center.domain.model.ReminderPriority
import com.personalcontrol.center.feature.reminders.ConfirmDeleteReminderDialog
import com.personalcontrol.center.feature.reminders.SwipeToDeleteReminderContainer
import com.personalcontrol.center.feature.reminders.buildVoiceReminderIntent
import com.personalcontrol.center.integrations.gmail.GmailAlertSnapshot
import com.personalcontrol.center.integrations.redmine.RedmineSprintResolver
import com.personalcontrol.center.integrations.weather.WeatherSnapshot
import kotlinx.coroutines.delay
import java.time.LocalDate
import java.util.Locale

@Composable
fun IndustrialDashboardContent(
    state: DashboardUiState,
    nowMs: Long,
    isOnline: Boolean,
    hasSyncError: Boolean,
    onOpenSettings: () -> Unit,
    onOpenCodex: () -> Unit,
    onOpenSpotifyApp: () -> Unit,
    onOpenCalendar: () -> Unit,
    onOpenMuse: () -> Unit,
    onOpenRedmine: (Int?) -> Unit,
    onOpenReminders: () -> Unit,
    onToggleReminder: (Reminder) -> Unit,
    onDeleteReminder: (Long) -> Unit,
    onOpenAddReminder: () -> Unit,
    onAddVoiceReminder: (String) -> Unit = {},
    onSpotifyControl: (String) -> Unit,
    onMarkGmailSeen: () -> Unit,
    onMarkGmailItemRead: (String) -> Unit,
    onArchiveGmailItem: (String) -> Unit,
    onClearAllGmail: () -> Unit = {},
    onOpenGmailApp: () -> Unit,
    onRefreshWeather: () -> Unit,
    onTogglePomodoro: () -> Unit,
    onSelectPomodoroPreset: (PomodoroPreset) -> Unit,
    onResetPomodoro: () -> Unit,
    onClearPomodoroLinkedIssue: () -> Unit,
    onOpenRedmineQuickLog: (RedmineIssue) -> Unit,
    onLongPressRedmineIssue: (RedmineIssue) -> Unit = {},
    onSetBrightnessMode: (BrightnessMode) -> Unit,
    onSetManualBrightness: (Float) -> Unit,
    activePage: StandByPage = StandByPage.DASHBOARD,
    onSelectPage: (StandByPage) -> Unit = {},
    hasScratchpadText: Boolean = false,
    showEndOfDayBanner: Boolean = false,
    activeFeedback: String? = null,
    isWorkTime: Boolean = true,
    onOpenScratchpad: () -> Unit = {},
    onOpenEndOfDay: () -> Unit = {},
    onDismissEndOfDayForToday: () -> Unit = {},
) {
    val context = LocalContext.current
    val haptics = LocalHapticFeedback.current
    val batteryPct = remember(nowMs / 30_000L) { readBatteryPercentage(context) }
    val todayEvents = remember(state.snapshot.calendarEvents, nowMs / 60_000L) {
        filterEventsForDate(state.snapshot.calendarEvents, LocalDate.now())
    }
    var dismissedMeetingId by remember { mutableStateOf<String?>(null) }
    val imminentMeeting = remember(state.snapshot.calendarEvents, nowMs) {
        findImminentMeeting(state.snapshot.calendarEvents, nowMs)
    }
    val reminderAuthState = state.snapshot.syncStatuses[ServiceType.REMINDERS]?.authState
    val isAppleSynced = reminderAuthState != null &&
        !reminderAuthState.equals("LOCAL", ignoreCase = true) &&
        !reminderAuthState.equals("MISSING", ignoreCase = true)
    val codexSummary = state.snapshot.codex
    val isCodexConnected = codexSummary.source != CodexDataSource.UNAVAILABLE
    val codexTokenProgress = if (codexSummary.dailyTokenGoal > 0L) {
        (codexSummary.dailyTokensUsed.toFloat() / codexSummary.dailyTokenGoal.toFloat()).coerceIn(0f, 1f)
    } else {
        0f
    }
    var showCodexMenu by remember { mutableStateOf(false) }
    var showGmailMenu by remember { mutableStateOf(false) }
    var showWeatherMenu by remember { mutableStateOf(false) }
    var showPomodoroMenu by remember { mutableStateOf(false) }
    var showBrightnessMenu by remember { mutableStateOf(false) }
    var showChatGptMenu by remember { mutableStateOf(false) }
    var showMuseMenu by remember { mutableStateOf(false) }
    var showAgendaModal by remember { mutableStateOf(false) }
    val gmailAlerts = state.gmailAlerts
    val weather = state.weather
    val pomodoro = state.pomodoro
    val density = LocalDensity.current
    val popupOffsetY = remember(density) { with(density) { 34.dp.roundToPx() } }

    IndustrialScreenFrame(contentPadding = 8.dp) {
        Box(modifier = Modifier.fillMaxSize()) {
            Column(modifier = Modifier.fillMaxSize()) {
                AnimatedVisibility(visible = activeFeedback != null) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(bottom = 6.dp)
                            .clip(RoundedCornerShape(10.dp))
                            .background(IndustrialColors.SurfaceActive)
                            .border(BorderStroke(1.dp, IndustrialColors.Orange), RoundedCornerShape(10.dp))
                            .padding(horizontal = 10.dp, vertical = 4.dp),
                    ) {
                        Text(
                            text = activeFeedback.orEmpty(),
                            style = IndustrialTypography.bodySm.copy(color = IndustrialColors.TextPrimary),
                        )
                    }
                }

                // 1. TOP BLOCK: Original Industrial Clock + Date / Weekday / Battery (UNTOUCHED)
                Column {
                    Box {
                        Text(
                            text = TimeFormatters.formatClock(nowMs),
                            style = IndustrialTypography.clockGiant.copy(
                                fontSize = 46.sp,
                                lineHeight = 48.sp,
                                letterSpacing = (-1.8).sp,
                            ),
                            maxLines = 1,
                            modifier = Modifier
                                .clip(RoundedCornerShape(8.dp))
                                .clickable {
                                    haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                    showCodexMenu = false
                                    showGmailMenu = false
                                    showWeatherMenu = false
                                    showPomodoroMenu = false
                                    showBrightnessMenu = !showBrightnessMenu
                                },
                        )
                        if (showBrightnessMenu) {
                            Popup(
                                alignment = Alignment.TopStart,
                                offset = IntOffset(0, with(density) { 52.dp.roundToPx() }),
                                onDismissRequest = { showBrightnessMenu = false },
                                properties = PopupProperties(focusable = true),
                            ) {
                                QuickBrightnessPopupCard(
                                    preferences = state.preferences,
                                    onSelectMode = onSetBrightnessMode,
                                    onManualChange = onSetManualBrightness,
                                    isIndustrial = true,
                                    modifier = Modifier
                                        .width(245.dp)
                                        .shadow(12.dp, RoundedCornerShape(14.dp)),
                                )
                            }
                        }
                    }
                    Spacer(modifier = Modifier.height(2.dp))
                    Row(
                        modifier = Modifier
                            .clip(RoundedCornerShape(6.dp))
                            .clickable(onClick = onOpenSettings)
                            .padding(vertical = 2.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        Text(
                            text = TimeFormatters.formatDotDate(nowMs),
                            style = IndustrialTypography.bodyMd.copy(
                                fontSize = 13.sp,
                                color = IndustrialColors.TextMuted,
                                fontFeatureSettings = "tnum",
                            ),
                        )
                        Text(
                            text = "${TimeFormatters.formatWeekdayShort(nowMs)} ·",
                            style = IndustrialTypography.bodySm.copy(
                                fontSize = 11.5.sp,
                                color = IndustrialColors.TextMuted,
                            ),
                        )
                        if (!isOnline) {
                            Icon(
                                imageVector = Icons.Rounded.WifiOff,
                                contentDescription = "Sem conexão",
                                tint = IndustrialColors.Danger,
                                modifier = Modifier.size(13.dp),
                            )
                        }
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(3.dp),
                        ) {
                            Icon(
                                imageVector = if (state.isCharging) Icons.Rounded.BatteryChargingFull else Icons.Rounded.Battery5Bar,
                                contentDescription = if (state.isCharging) "Carregando" else "Bateria",
                                tint = when {
                                    state.isCharging -> IndustrialColors.Green
                                    batteryPct in 1..20 -> IndustrialColors.Danger
                                    else -> IndustrialColors.TextMuted
                                },
                                modifier = Modifier.size(13.dp),
                            )
                            Text(
                                text = if (batteryPct >= 0) "$batteryPct%" else "—",
                                style = IndustrialTypography.monoSm.copy(
                                    fontSize = 11.sp,
                                    color = if (state.isCharging) IndustrialColors.Green else IndustrialColors.TextMuted,
                                ),
                            )
                        }
                        if (weather != null) {
                            Box {
                                Row(
                                    modifier = Modifier
                                        .clip(RoundedCornerShape(999.dp))
                                        .background(IndustrialColors.PillBg)
                                        .border(
                                            BorderStroke(1.dp, if (showWeatherMenu) IndustrialColors.Orange else IndustrialColors.ScreenBorder),
                                            RoundedCornerShape(999.dp),
                                        )
                                        .clickable {
                                            showCodexMenu = false
                                            showGmailMenu = false
                                            showPomodoroMenu = false
                                            showChatGptMenu = false
                                            showMuseMenu = false
                                            showWeatherMenu = !showWeatherMenu
                                        }
                                        .padding(horizontal = 7.dp, vertical = 2.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(4.dp),
                                ) {
                                    Icon(
                                        imageVector = weatherIconFor(weather.conditionKind),
                                        contentDescription = weather.conditionLabel,
                                        tint = IndustrialColors.Gold,
                                        modifier = Modifier.size(12.dp),
                                    )
                                    Text(
                                        text = "${weather.tempC}°",
                                        style = IndustrialTypography.monoSm.copy(
                                            fontSize = 10.5.sp,
                                            color = IndustrialColors.TextPrimary,
                                        ),
                                    )
                                }
                                if (showWeatherMenu) {
                                    Popup(
                                        alignment = Alignment.TopStart,
                                        offset = IntOffset(0, popupOffsetY),
                                        onDismissRequest = { showWeatherMenu = false },
                                        properties = PopupProperties(focusable = true),
                                    ) {
                                        IndustrialWeatherPopupCard(
                                            weather = weather,
                                            onRefresh = {
                                                onRefreshWeather()
                                                showWeatherMenu = false
                                            },
                                            modifier = Modifier
                                                .width(230.dp)
                                                .shadow(12.dp, RoundedCornerShape(14.dp)),
                                        )
                                    }
                                }
                            }
                        }
                    }
                }

                Spacer(modifier = Modifier.height(10.dp))

                // 2. MIDDLE BLOCK: Original Industrial Spotify horizontal widget (with tap/long-press/swipe)
                val playback = state.snapshot.spotify
                var playbackNowMs by remember(playback?.syncedAt, playback?.isPlaying) {
                    mutableLongStateOf(System.currentTimeMillis())
                }
                LaunchedEffect(playback?.isPlaying, playback?.syncedAt) {
                    if (playback?.isPlaying != true) return@LaunchedEffect
                    while (true) {
                        delay(1_000L)
                        playbackNowMs = System.currentTimeMillis()
                    }
                }
                val effectiveNowMs = if (playback?.isPlaying == true) playbackNowMs else nowMs
                val interpolatedMs = if (playback != null) {
                    val elapsed = if (playback.isPlaying) (effectiveNowMs - playback.syncedAt).coerceAtLeast(0L) else 0L
                    (playback.progressMs + elapsed).coerceIn(0L, playback.durationMs.coerceAtLeast(1L))
                } else {
                    0L
                }
                val swipeThresholdPx = remember(density) { with(density) { 48.dp.toPx() } }
                val rawAlbumAccent by produceState<Color?>(initialValue = null, playback?.albumArtUrl) {
                    value = extractAlbumAccentColor(playback?.albumArtUrl)
                }
                val adaptiveBorderColor by animateColorAsState(
                    targetValue = rawAlbumAccent?.copy(alpha = 0.42f) ?: IndustrialColors.SurfaceBorder,
                    animationSpec = tween(durationMillis = 450),
                    label = "industrialSpotifyBorder",
                )
                val adaptiveProgressColor by animateColorAsState(
                    targetValue = rawAlbumAccent ?: IndustrialColors.Orange,
                    animationSpec = tween(durationMillis = 450),
                    label = "industrialSpotifyProgress",
                )
                var swipeCue by remember { mutableStateOf<String?>(null) }
                LaunchedEffect(swipeCue) {
                    if (swipeCue != null) {
                        delay(650L)
                        swipeCue = null
                    }
                }
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                IndustrialDashboardCard(
                    modifier = Modifier
                        .weight(2f)
                        .border(BorderStroke(1.dp, adaptiveBorderColor), RoundedCornerShape(14.dp))
                        .pointerInput(swipeThresholdPx) {
                            var totalDrag = 0f
                            detectHorizontalDragGestures(
                                onDragStart = { totalDrag = 0f },
                                onHorizontalDrag = { _, dragAmount -> totalDrag += dragAmount },
                                onDragEnd = {
                                    if (totalDrag < -swipeThresholdPx) {
                                        haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                        swipeCue = "Próxima »"
                                        onSpotifyControl("próxima faixa")
                                    } else if (totalDrag > swipeThresholdPx) {
                                        haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                        swipeCue = "« Anterior"
                                        onSpotifyControl("faixa anterior")
                                    }
                                    totalDrag = 0f
                                },
                                onDragCancel = { totalDrag = 0f },
                            )
                        },
                    onClick = {
                        haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                        onSpotifyControl(if (playback?.isPlaying == true) "pausar" else "tocar")
                    },
                    onLongClick = {
                        haptics.performHapticFeedback(HapticFeedbackType.LongPress)
                        onOpenSpotifyApp()
                    },
                    contentPadding = 10.dp,
                ) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(44.dp),
                    ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .align(Alignment.CenterStart)
                            .padding(bottom = if (playback != null && playback.durationMs > 0L) 4.dp else 0.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        IndustrialVinylArtwork(
                            albumArtUrl = playback?.albumArtUrl,
                            contentDescription = playback?.albumName,
                            size = 40.dp,
                            cornerRadius = 9.dp,
                        )
                        Column(
                            modifier = Modifier.weight(1f),
                            verticalArrangement = Arrangement.spacedBy(1.dp),
                        ) {
                            Text(
                                text = playback?.trackName ?: "Nada em reprodução",
                                style = IndustrialTypography.titleMd.copy(fontSize = 13.sp),
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                            Text(
                                text = buildAnnotatedString {
                                    append(playback?.artistName ?: "Spotify local")
                                    append(" · ")
                                    withStyle(
                                        SpanStyle(
                                            color = if (playback?.isPlaying == true) {
                                                IndustrialColors.Orange
                                            } else {
                                                IndustrialColors.TextMuted
                                            },
                                            fontWeight = FontWeight.Medium,
                                        ),
                                    ) {
                                        append(
                                            when {
                                                playback?.isPlaying == true -> "Tocando"
                                                playback != null -> "Pausado"
                                                else -> "Offline"
                                            },
                                        )
                                    }
                                },
                                style = IndustrialTypography.bodySm.copy(fontSize = 10.sp),
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }
                        Text(
                            text = swipeCue ?: TimeFormatters.formatDurationMs(interpolatedMs),
                            style = IndustrialTypography.monoSm.copy(
                                fontSize = 9.5.sp,
                                color = if (swipeCue != null) adaptiveProgressColor else IndustrialColors.TextMuted,
                            ),
                        )
                        Icon(
                            imageVector = Icons.Rounded.SkipPrevious,
                            contentDescription = "Anterior",
                            tint = IndustrialColors.TextPrimary,
                            modifier = Modifier
                                .size(18.dp)
                                .clip(CircleShape)
                                .clickable { onSpotifyControl("faixa anterior") },
                        )
                        Box(
                            modifier = Modifier
                                .size(32.dp)
                                .clip(CircleShape)
                                .background(IndustrialColors.Orange)
                                .clickable {
                                    onSpotifyControl(if (playback?.isPlaying == true) "pausar" else "tocar")
                                },
                            contentAlignment = Alignment.Center,
                        ) {
                            Icon(
                                imageVector = if (playback?.isPlaying == true) Icons.Rounded.Pause else Icons.Rounded.PlayArrow,
                                contentDescription = if (playback?.isPlaying == true) "Pausar" else "Tocar",
                                tint = IndustrialColors.BgPure,
                                modifier = Modifier.size(18.dp),
                            )
                        }
                        Icon(
                            imageVector = Icons.Rounded.SkipNext,
                            contentDescription = "Próxima",
                            tint = IndustrialColors.TextPrimary,
                            modifier = Modifier
                                .size(18.dp)
                                .clip(CircleShape)
                                .clickable { onSpotifyControl("próxima faixa") },
                        )
                    }
                    if (playback != null && playback.durationMs > 0L) {
                        LinearProgressIndicator(
                            progress = { (interpolatedMs.toFloat() / playback.durationMs.toFloat()).coerceIn(0f, 1f) },
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(2.dp)
                                .align(Alignment.BottomStart)
                                .clip(CircleShape),
                            color = adaptiveProgressColor,
                            trackColor = IndustrialColors.Track,
                            gapSize = 0.dp,
                            drawStopIndicator = {},
                        )
                    }
                    }
                }
                IndustrialCompactAgendaCard(
                    events = state.snapshot.calendarEvents,
                    nowMs = nowMs,
                    onClick = { showAgendaModal = true },
                    onLongClick = onOpenCalendar,
                    modifier = Modifier.weight(1f),
                )
                }

                Spacer(modifier = Modifier.height(10.dp))

                AnimatedVisibility(visible = showEndOfDayBanner) {
                    EndOfDayPromptBanner(
                        loggedTodayHours = state.snapshot.redmineLoggedTodayHours,
                        dailyHoursGoal = state.snapshot.redmineDailyHoursGoal,
                        isIndustrial = true,
                        onOpenChecklist = onOpenEndOfDay,
                        onDismissForToday = onDismissEndOfDayForToday,
                        modifier = Modifier.padding(bottom = 8.dp),
                    )
                }

                AnimatedVisibility(visible = imminentMeeting != null && imminentMeeting.id != dismissedMeetingId) {
                    imminentMeeting?.let { meeting ->
                        ImminentMeetingBanner(
                            event = meeting,
                            nowMs = nowMs,
                            isIndustrial = true,
                            onJoin = { meeting.meetingLink?.let { openMeetingLink(context, it) } },
                            onDismiss = { dismissedMeetingId = meeting.id },
                            modifier = Modifier.padding(bottom = 8.dp),
                        )
                    }
                }

                // 3. BOTTOM BLOCK: Expanded Redmine (2f) + Lembretes (1f)
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .weight(1f),
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    IndustrialRedmineCard(
                        issues = state.snapshot.redmineIssues,
                        sprintName = state.snapshot.redmineSprintName,
                        sprintDueDate = state.snapshot.redmineSprintDueDate,
                        closedCount = state.snapshot.redmineSprintClosedCount,
                        loggedTodayHours = state.snapshot.redmineLoggedTodayHours,
                        dailyHoursGoal = state.snapshot.redmineDailyHoursGoal,
                        activeTimerIssueId = state.activeRedmineTimerIssueId,
                        activeTimerStartedMs = state.activeRedmineTimerStartedMs,
                        pomodoroIssueId = if (state.pomodoro.isRunning) state.pomodoro.linkedIssueId else null,
                        nowMs = nowMs,
                        onClick = { onOpenRedmine(null) },
                        onOpenIssue = { issueId -> onOpenRedmine(issueId) },
                        onLongPressIssue = onLongPressRedmineIssue,
                        onQuickLogClick = onOpenRedmineQuickLog,
                        modifier = Modifier
                            .weight(2f)
                            .fillMaxHeight(),
                    )
                    IndustrialRemindersCard(
                        reminders = state.snapshot.reminders,
                        isAppleSynced = isAppleSynced,
                        onCardClick = onOpenReminders,
                        onOpenSyncSettings = onOpenSettings,
                        onToggle = onToggleReminder,
                        onDelete = onDeleteReminder,
                        onAddClick = onOpenAddReminder,
                        onAddVoiceReminder = onAddVoiceReminder,
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxHeight(),
                    )
                }
            }

            // Top-right overlay: Page Switcher + Work/Night + VIP + Post-it + EOD + ChatGPT + Muse + Pomodoro + Gmail + Codex + Settings
            Row(
                modifier = Modifier.align(Alignment.TopEnd),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(5.dp),
            ) {
                if (state.preferences.autoWorkNightModeEnabled) {
                    Icon(
                        imageVector = if (isWorkTime) Icons.Rounded.WorkOutline else Icons.Rounded.NightsStay,
                        contentDescription = if (isWorkTime) "Modo Trabalho" else "Modo Noite",
                        tint = if (isWorkTime) IndustrialColors.Orange else IndustrialColors.Blue,
                        modifier = Modifier.size(13.dp),
                    )
                }
                StandByPageSwitcherPill(
                    activePage = activePage,
                    isIndustrial = true,
                    onSelectPage = onSelectPage,
                )
                Box {
                    Box(
                        modifier = Modifier
                            .size(26.dp)
                            .clip(CircleShape)
                            .background(IndustrialColors.PillBg)
                            .border(BorderStroke(1.dp, IndustrialColors.ScreenBorder), CircleShape)
                            .clickable {
                                haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                onOpenScratchpad()
                            },
                        contentAlignment = Alignment.Center,
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.EditNote,
                            contentDescription = "Post-it",
                            tint = if (hasScratchpadText) IndustrialColors.Gold else IndustrialColors.TextMuted,
                            modifier = Modifier.size(14.dp),
                        )
                    }
                    if (hasScratchpadText) {
                        Box(
                            modifier = Modifier
                                .align(Alignment.TopEnd)
                                .size(6.dp)
                                .clip(CircleShape)
                                .background(IndustrialColors.Gold),
                        )
                    }
                }
                Box(
                    modifier = Modifier
                        .size(26.dp)
                        .clip(CircleShape)
                        .background(if (showEndOfDayBanner) IndustrialColors.Gold.copy(alpha = 0.16f) else IndustrialColors.PillBg)
                        .border(
                            BorderStroke(1.dp, if (showEndOfDayBanner) IndustrialColors.Gold else IndustrialColors.ScreenBorder),
                            CircleShape,
                        )
                        .clickable {
                            haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                            onOpenEndOfDay()
                        },
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Checklist,
                        contentDescription = "Fechar dia",
                        tint = if (showEndOfDayBanner) IndustrialColors.Gold else IndustrialColors.TextMuted,
                        modifier = Modifier.size(13.dp),
                    )
                }
                Box(
                    modifier = Modifier
                        .size(28.dp)
                        .clip(CircleShape)
                        .background(IndustrialColors.PillBg)
                        .border(
                            BorderStroke(
                                1.dp,
                                if (showChatGptMenu) IndustrialColors.Green else IndustrialColors.ScreenBorder,
                            ),
                            CircleShape,
                        )
                        .combinedClickable(
                            onClick = {
                                showGmailMenu = false
                                showCodexMenu = false
                                showWeatherMenu = false
                                showPomodoroMenu = false
                                showMuseMenu = false
                                showChatGptMenu = true
                            },
                            onLongClick = { ChatGptAppLauncher.openApp(context) },
                        ),
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(
                        painter = painterResource(R.drawable.ic_brand_chatgpt),
                        contentDescription = "ChatGPT",
                        tint = if (showChatGptMenu) IndustrialColors.Green else IndustrialColors.TextPrimary,
                        modifier = Modifier.size(16.dp),
                    )
                }
                if (showChatGptMenu) {
                    IndustrialChatGptModalDialog(
                        onDismiss = { showChatGptMenu = false },
                        onSendPrompt = { text ->
                            showChatGptMenu = false
                            ChatGptAppLauncher.sendPrompt(context, text)
                        },
                        onOpenVoice = {
                            showChatGptMenu = false
                            ChatGptAppLauncher.openVoiceAssistant(context)
                        },
                        onOpenApp = {
                            showChatGptMenu = false
                            ChatGptAppLauncher.openApp(context)
                        },
                        onSummarizeDay = {
                            showChatGptMenu = false
                            val prompt = ChatGptAppLauncher.buildDailySummaryPrompt(
                                events = todayEvents,
                                issues = state.snapshot.redmineIssues,
                                reminders = state.snapshot.reminders,
                                weather = weather,
                                gmail = gmailAlerts,
                            )
                            ChatGptAppLauncher.sendPrompt(context, prompt)
                        },
                        onPrioritizeSprint = {
                            showChatGptMenu = false
                            ChatGptAppLauncher.sendPrompt(
                                context,
                                ChatGptAppLauncher.buildSprintPriorityPrompt(state.snapshot.redmineIssues),
                            )
                        },
                        onPrepNextMeeting = {
                            showChatGptMenu = false
                            ChatGptAppLauncher.sendPrompt(
                                context,
                                ChatGptAppLauncher.buildNextMeetingPrompt(todayEvents, nowMs),
                            )
                        },
                    )
                }
                // Muse quick button (real installed com.facebook.aura icon)
                Box(
                    modifier = Modifier
                        .size(28.dp)
                        .clip(CircleShape)
                        .background(IndustrialColors.PillBg)
                        .border(
                            BorderStroke(
                                1.dp,
                                if (showMuseMenu) AiAuraTheme.META_AI.accent else IndustrialColors.ScreenBorder,
                            ),
                            CircleShape,
                        )
                        .combinedClickable(
                            onClick = {
                                showGmailMenu = false
                                showCodexMenu = false
                                showWeatherMenu = false
                                showPomodoroMenu = false
                                showChatGptMenu = false
                                showMuseMenu = true
                            },
                            onLongClick = { MetaAiAppLauncher.openApp(context) },
                        ),
                    contentAlignment = Alignment.Center,
                ) {
                    InstalledAppIcon(
                        packageName = MetaAiAppLauncher.MUSE_PACKAGE,
                        contentDescription = "Muse",
                        modifier = Modifier.size(22.dp),
                        fallback = {
                            MetaAiRingIcon(
                                modifier = Modifier.size(16.dp),
                                strokeWidth = 2.1.dp,
                                active = showMuseMenu,
                            )
                        },
                    )
                }
                if (showMuseMenu) {
                    IndustrialMuseModalDialog(
                        onDismiss = { showMuseMenu = false },
                        onSendPrompt = { text ->
                            showMuseMenu = false
                            MetaAiAppLauncher.sendPrompt(context, text)
                        },
                        onOpenVoice = {
                            showMuseMenu = false
                            MetaAiAppLauncher.openVoiceAssistant(context)
                        },
                        onOpenApp = {
                            showMuseMenu = false
                            MetaAiAppLauncher.openApp(context)
                        },
                        onSummarizeDay = {
                            showMuseMenu = false
                            val prompt = ChatGptAppLauncher.buildDailySummaryPrompt(
                                events = todayEvents,
                                issues = state.snapshot.redmineIssues,
                                reminders = state.snapshot.reminders,
                                weather = weather,
                                gmail = gmailAlerts,
                            )
                            MetaAiAppLauncher.sendPrompt(context, prompt)
                        },
                        onPrioritizeSprint = {
                            showMuseMenu = false
                            MetaAiAppLauncher.sendPrompt(
                                context,
                                ChatGptAppLauncher.buildSprintPriorityPrompt(state.snapshot.redmineIssues),
                            )
                        },
                        onPrepNextMeeting = {
                            showMuseMenu = false
                            MetaAiAppLauncher.sendPrompt(
                                context,
                                ChatGptAppLauncher.buildNextMeetingPrompt(todayEvents, nowMs),
                            )
                        },
                    )
                }
                Box {
                    if (pomodoro.isRunning) {
                        Row(
                            modifier = Modifier
                                .height(28.dp)
                                .clip(RoundedCornerShape(999.dp))
                                .background(IndustrialColors.Orange.copy(alpha = 0.16f))
                                .border(BorderStroke(1.dp, IndustrialColors.Orange), RoundedCornerShape(999.dp))
                                .clickable {
                                    showGmailMenu = false
                                    showCodexMenu = false
                                    showWeatherMenu = false
                                    showChatGptMenu = false
                                    showMuseMenu = false
                                    showPomodoroMenu = !showPomodoroMenu
                                }
                                .padding(horizontal = 8.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(4.dp),
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Timer,
                                contentDescription = "Pomodoro",
                                tint = IndustrialColors.Orange,
                                modifier = Modifier.size(13.dp),
                            )
                            Text(
                                text = pomodoro.formatRemaining(),
                                fontFamily = SpaceMonoFamily,
                                fontSize = 10.sp,
                                fontWeight = FontWeight.Bold,
                                color = IndustrialColors.Orange,
                            )
                        }
                    } else {
                        Box(
                            modifier = Modifier
                                .size(28.dp)
                                .clip(CircleShape)
                                .background(IndustrialColors.PillBg)
                                .border(
                                    BorderStroke(1.dp, if (showPomodoroMenu) IndustrialColors.Orange else IndustrialColors.ScreenBorder),
                                    CircleShape,
                                )
                                .clickable {
                                    showGmailMenu = false
                                    showCodexMenu = false
                                    showWeatherMenu = false
                                    showChatGptMenu = false
                                    showMuseMenu = false
                                    showPomodoroMenu = !showPomodoroMenu
                                },
                            contentAlignment = Alignment.Center,
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Timer,
                                contentDescription = "Pomodoro",
                                tint = IndustrialColors.TextMuted,
                                modifier = Modifier.size(14.dp),
                            )
                        }
                    }
                    if (showPomodoroMenu) {
                        Popup(
                            alignment = Alignment.TopEnd,
                            offset = IntOffset(0, popupOffsetY),
                            onDismissRequest = { showPomodoroMenu = false },
                            properties = PopupProperties(focusable = true),
                        ) {
                            IndustrialPomodoroPopupCard(
                                pomodoro = pomodoro,
                                onSelectPreset = onSelectPomodoroPreset,
                                onToggle = {
                                    haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                    onTogglePomodoro()
                                },
                                onReset = {
                                    haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                    onResetPomodoro()
                                },
                                onClearLinkedIssue = onClearPomodoroLinkedIssue,
                                modifier = Modifier
                                    .width(235.dp)
                                    .shadow(12.dp, RoundedCornerShape(14.dp)),
                            )
                        }
                    }
                }
                Box {
                    Box(
                        modifier = Modifier
                            .size(28.dp)
                            .clip(CircleShape)
                            .background(IndustrialColors.PillBg)
                            .border(
                                BorderStroke(
                                    1.dp,
                                    if (showGmailMenu || gmailAlerts.hasNewUnseen) IndustrialColors.Danger else IndustrialColors.ScreenBorder,
                                ),
                                CircleShape,
                            )
                            .combinedClickable(
                                onClick = {
                                    showCodexMenu = false
                                    showChatGptMenu = false
                                    showMuseMenu = false
                                    showPomodoroMenu = false
                                    showWeatherMenu = false
                                    showGmailMenu = !showGmailMenu
                                    if (showGmailMenu) onMarkGmailSeen()
                                },
                                onLongClick = {
                                    haptics.performHapticFeedback(HapticFeedbackType.LongPress)
                                    showGmailMenu = false
                                    onClearAllGmail()
                                },
                            ),
                        contentAlignment = Alignment.Center,
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Mail,
                            contentDescription = "Gmail",
                            tint = if (gmailAlerts.unreadCount > 0) IndustrialColors.Danger else IndustrialColors.TextMuted,
                            modifier = Modifier.size(14.dp),
                        )
                    }
                    if (gmailAlerts.unreadCount > 0) {
                        Box(
                            modifier = Modifier
                                .align(Alignment.TopEnd)
                                .offset(x = 3.dp, y = (-3).dp)
                                .size(14.dp)
                                .clip(CircleShape)
                                .background(IndustrialColors.Danger),
                            contentAlignment = Alignment.Center,
                        ) {
                            Text(
                                text = if (gmailAlerts.unreadCount > 9) "9+" else gmailAlerts.unreadCount.toString(),
                                fontFamily = SpaceMonoFamily,
                                fontSize = 7.5.sp,
                                lineHeight = 8.sp,
                                fontWeight = FontWeight.Bold,
                                color = Color.White,
                            )
                        }
                    }
                    if (showGmailMenu) {
                        Popup(
                            alignment = Alignment.TopEnd,
                            offset = IntOffset(0, popupOffsetY),
                            onDismissRequest = { showGmailMenu = false },
                            properties = PopupProperties(focusable = true),
                        ) {
                            IndustrialGmailPopupCard(
                                gmailAlerts = gmailAlerts,
                                onOpenGmail = {
                                    showGmailMenu = false
                                    onOpenGmailApp()
                                },
                                onMarkRead = onMarkGmailItemRead,
                                onArchive = onArchiveGmailItem,
                                onClearAll = {
                                    showGmailMenu = false
                                    onClearAllGmail()
                                },
                                modifier = Modifier
                                    .width(292.dp)
                                    .heightIn(max = 225.dp)
                                    .shadow(12.dp, RoundedCornerShape(14.dp)),
                            )
                        }
                    }
                }
                Box {
                    Box(
                        modifier = Modifier
                            .size(28.dp)
                            .clip(CircleShape)
                            .background(IndustrialColors.PillBg)
                            .border(
                                BorderStroke(
                                    1.dp,
                                    if (showCodexMenu) IndustrialColors.Orange else IndustrialColors.ScreenBorder,
                                ),
                                CircleShape,
                            )
                            .clickable {
                                showGmailMenu = false
                                showChatGptMenu = false
                                showMuseMenu = false
                                showPomodoroMenu = false
                                showWeatherMenu = false
                                showCodexMenu = !showCodexMenu
                            },
                        contentAlignment = Alignment.Center,
                    ) {
                        TripleConcentricActivityRings(
                            outerProgress = if (isCodexConnected) codexSummary.dailyPercent.coerceAtLeast(0.28f) else 0.38f,
                            middleProgress = if (isCodexConnected) codexSummary.weeklyPercent.coerceAtLeast(0.24f) else 0.28f,
                            innerProgress = if (isCodexConnected) codexTokenProgress.coerceAtLeast(0.20f) else 0.20f,
                            outerColor = IndustrialColors.Orange,
                            middleColor = IndustrialColors.Gold,
                            innerColor = IndustrialColors.Blue,
                            strokeWidth = 2.2.dp,
                            ringGap = 1.1.dp,
                            trackColor = Color(0xFF424754),
                            modifier = Modifier.size(20.dp),
                        )
                    }
                    if (showCodexMenu) {
                        Popup(
                            alignment = Alignment.TopEnd,
                            offset = IntOffset(0, popupOffsetY),
                            onDismissRequest = { showCodexMenu = false },
                            properties = PopupProperties(focusable = true),
                        ) {
                            IndustrialCodexPopupCard(
                                summary = codexSummary,
                                onClick = {
                                    showCodexMenu = false
                                    onOpenCodex()
                                },
                                modifier = Modifier
                                    .width(270.dp)
                                    .height(155.dp)
                                    .shadow(12.dp, RoundedCornerShape(14.dp)),
                            )
                        }
                    }
                }

                Box {
                    Box(
                        modifier = Modifier
                            .size(28.dp)
                            .clip(CircleShape)
                            .background(IndustrialColors.PillBg)
                            .border(BorderStroke(1.dp, IndustrialColors.ScreenBorder), CircleShape)
                            .clickable(onClick = onOpenSettings),
                        contentAlignment = Alignment.Center,
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Settings,
                            contentDescription = "Configurações",
                            tint = IndustrialColors.TextMuted,
                            modifier = Modifier.size(15.dp),
                        )
                    }
                    if (hasSyncError) {
                        Box(
                            modifier = Modifier
                                .align(Alignment.TopEnd)
                                .size(7.dp)
                                .clip(CircleShape)
                                .background(IndustrialColors.Gold)
                                .border(BorderStroke(1.dp, IndustrialColors.BgPure), CircleShape),
                        )
                    }
                }
            }
        }
        if (showAgendaModal) {
            IndustrialAgendaModalDialog(
                events = state.snapshot.calendarEvents,
                nowMs = nowMs,
                onOpenCalendar = {
                    showAgendaModal = false
                    onOpenCalendar()
                },
                onDismiss = { showAgendaModal = false },
            )
        }
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun IndustrialDashboardCard(
    modifier: Modifier = Modifier,
    onClick: (() -> Unit)? = null,
    onLongClick: (() -> Unit)? = null,
    contentPadding: Dp = 12.dp,
    content: @Composable ColumnScope.() -> Unit,
) {
    val shape = RoundedCornerShape(14.dp)
    Column(
        modifier = modifier
            .clip(shape)
            .background(IndustrialColors.Surface)
            .border(BorderStroke(1.dp, IndustrialColors.SurfaceBorder), shape)
            .then(
                when {
                    onClick != null && onLongClick != null ->
                        Modifier.combinedClickable(onClick = onClick, onLongClick = onLongClick)
                    onClick != null -> Modifier.clickable(onClick = onClick)
                    onLongClick != null -> Modifier.combinedClickable(onClick = {}, onLongClick = onLongClick)
                    else -> Modifier
                },
            )
            .padding(contentPadding),
        content = content,
    )
}

/* CODEX POPUP */
@Composable
private fun IndustrialCodexPopupCard(
    summary: CodexUsageSummary,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val isConnected = summary.source != CodexDataSource.UNAVAILABLE
    val dailyPct = (summary.dailyPercent * 100f).toInt()
    val weeklyPct = (summary.weeklyPercent * 100f).toInt()
    val tokenProgress = if (summary.dailyTokenGoal > 0L) {
        (summary.dailyTokensUsed.toFloat() / summary.dailyTokenGoal.toFloat()).coerceIn(0f, 1f)
    } else {
        0f
    }

    IndustrialDashboardCard(modifier = modifier, onClick = onClick, contentPadding = 14.dp) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            Text(
                text = "CODEX",
                fontFamily = SpaceMonoFamily,
                fontSize = 11.5.sp,
                fontWeight = FontWeight.Bold,
                letterSpacing = 0.8.sp,
                color = IndustrialColors.TextPrimary,
            )
            Box(
                modifier = Modifier
                    .size(8.dp)
                    .clip(CircleShape)
                    .background(if (isConnected) IndustrialColors.Orange else IndustrialColors.TextDim),
            )
        }

        Spacer(modifier = Modifier.weight(1f))

        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            TripleConcentricActivityRings(
                outerProgress = if (isConnected) summary.dailyPercent.coerceAtLeast(0.08f) else 0.08f,
                middleProgress = if (isConnected) summary.weeklyPercent.coerceAtLeast(0.08f) else 0.06f,
                innerProgress = if (isConnected) tokenProgress.coerceAtLeast(0.05f) else 0.05f,
                outerColor = IndustrialColors.Orange,
                middleColor = IndustrialColors.Gold,
                innerColor = IndustrialColors.Blue,
                strokeWidth = 6.dp,
                ringGap = 2.5.dp,
                modifier = Modifier.size(72.dp),
            )

            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(5.dp),
            ) {
                IndustrialCodexMetricRow(
                    label = "LIM. ${TimeFormatters.formatMinutesAsHours(summary.dailyLimitMinutes)}",
                    value = if (isConnected) "$dailyPct%" else "—",
                    valueColor = IndustrialColors.Orange,
                )
                IndustrialCodexMetricRow(
                    label = "SEMANAL",
                    value = if (isConnected) "$weeklyPct%" else "—",
                    valueColor = IndustrialColors.Gold,
                )
                IndustrialCodexMetricRow(
                    label = "TOKENS",
                    value = if (isConnected) TimeFormatters.formatTokenCount(summary.dailyTokensUsed) else "—",
                    valueColor = IndustrialColors.Blue,
                )
            }
        }
    }
}

@Composable
private fun IndustrialCodexMetricRow(
    label: String,
    value: String,
    valueColor: Color,
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween,
    ) {
        Text(
            text = label,
            fontFamily = SpaceMonoFamily,
            fontSize = 11.sp,
            color = IndustrialColors.TextMuted,
            maxLines = 1,
        )
        Text(
            text = value,
            fontFamily = SpaceMonoFamily,
            fontSize = 11.sp,
            fontWeight = FontWeight.Bold,
            color = valueColor,
            style = IndustrialTypography.monoMd.copy(fontFeatureSettings = "tnum"),
            maxLines = 1,
        )
    }
}

@Composable
private fun IndustrialChatGptModalDialog(
    onDismiss: () -> Unit,
    onSendPrompt: (String) -> Unit,
    onOpenVoice: () -> Unit,
    onOpenApp: () -> Unit,
    onSummarizeDay: () -> Unit,
    onPrioritizeSprint: () -> Unit,
    onPrepNextMeeting: () -> Unit,
) {
    var prompt by remember { mutableStateOf("") }
    val voiceLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.StartActivityForResult(),
    ) { result ->
        if (result.resultCode == Activity.RESULT_OK) {
            val spoken = result.data
                ?.getStringArrayListExtra(RecognizerIntent.EXTRA_RESULTS)
                ?.firstOrNull()
            if (!spoken.isNullOrBlank()) {
                onSendPrompt(spoken)
            }
        }
    }

    AiCenterModalDialog(
        theme = AiAuraTheme.CHATGPT,
        backgroundColor = IndustrialColors.Surface,
        cornerRadius = 16.dp,
        onDismiss = onDismiss,
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(7.dp),
            ) {
                Icon(
                    painter = painterResource(R.drawable.ic_brand_chatgpt),
                    contentDescription = null,
                    tint = IndustrialColors.Green,
                    modifier = Modifier.size(16.dp),
                )
                Text(
                    text = "CHATGPT",
                    fontFamily = SpaceMonoFamily,
                    fontSize = 11.sp,
                    fontWeight = FontWeight.Bold,
                    letterSpacing = 0.8.sp,
                    color = IndustrialColors.TextPrimary,
                )
            }
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                Text(
                    text = "VOZ",
                    fontFamily = SpaceMonoFamily,
                    fontSize = 9.5.sp,
                    fontWeight = FontWeight.Bold,
                    color = IndustrialColors.Green,
                    modifier = Modifier
                        .clip(RoundedCornerShape(6.dp))
                        .background(IndustrialColors.Green.copy(alpha = 0.16f))
                        .clickable(onClick = onOpenVoice)
                        .padding(horizontal = 6.dp, vertical = 2.dp),
                )
                Text(
                    text = "ABRIR",
                    fontFamily = SpaceMonoFamily,
                    fontSize = 9.5.sp,
                    fontWeight = FontWeight.Bold,
                    color = IndustrialColors.Blue,
                    modifier = Modifier
                        .clip(RoundedCornerShape(6.dp))
                        .clickable(onClick = onOpenApp)
                        .padding(horizontal = 5.dp, vertical = 2.dp),
                )
            }
        }
        Spacer(modifier = Modifier.height(8.dp))
        OutlinedTextField(
            value = prompt,
            onValueChange = { prompt = it },
            placeholder = { Text("Pergunte algo...", fontFamily = GeistFamily, fontSize = 12.sp) },
            singleLine = true,
            keyboardOptions = KeyboardOptions(imeAction = ImeAction.Send),
            keyboardActions = KeyboardActions(onSend = { if (prompt.isNotBlank()) onSendPrompt(prompt) }),
            modifier = Modifier.fillMaxWidth(),
            trailingIcon = {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    IconButton(
                        onClick = {
                            runCatching { voiceLauncher.launch(ChatGptAppLauncher.buildVoicePromptIntent()) }
                                .onFailure { onOpenVoice() }
                        },
                        modifier = Modifier.size(28.dp),
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Mic,
                            contentDescription = "Ditar",
                            tint = IndustrialColors.Orange,
                            modifier = Modifier.size(15.dp),
                        )
                    }
                    IconButton(
                        onClick = { onSendPrompt(prompt) },
                        modifier = Modifier.size(28.dp),
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Rounded.Send,
                            contentDescription = "Enviar",
                            tint = if (prompt.isNotBlank()) IndustrialColors.TextPrimary else IndustrialColors.TextMuted,
                            modifier = Modifier.size(15.dp),
                        )
                    }
                }
            },
            colors = OutlinedTextFieldDefaults.colors(
                focusedBorderColor = IndustrialColors.Orange,
                unfocusedBorderColor = IndustrialColors.RowDivider,
                focusedTextColor = IndustrialColors.TextPrimary,
                unfocusedTextColor = IndustrialColors.TextPrimary,
                focusedPlaceholderColor = IndustrialColors.TextMuted,
                unfocusedPlaceholderColor = IndustrialColors.TextMuted,
            ),
        )
        Spacer(modifier = Modifier.height(8.dp))
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            listOf(
                "RESUMIR DIA" to onSummarizeDay,
                "SPRINT" to onPrioritizeSprint,
                "REUNIÃO" to onPrepNextMeeting,
            ).forEach { (label, action) ->
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .clip(RoundedCornerShape(10.dp))
                        .background(IndustrialColors.PillBg)
                        .border(BorderStroke(1.dp, IndustrialColors.RowDivider), RoundedCornerShape(10.dp))
                        .clickable(onClick = action)
                        .padding(horizontal = 4.dp, vertical = 7.dp),
                    contentAlignment = Alignment.Center,
                ) {
                    Text(
                        text = label,
                        fontFamily = SpaceMonoFamily,
                        fontSize = 9.5.sp,
                        fontWeight = FontWeight.Bold,
                        color = IndustrialColors.TextPrimary,
                        maxLines = 1,
                    )
                }
            }
        }
    }
}

@Composable
private fun IndustrialMuseModalDialog(
    onDismiss: () -> Unit,
    onSendPrompt: (String) -> Unit,
    onOpenVoice: () -> Unit,
    onOpenApp: () -> Unit,
    onSummarizeDay: () -> Unit,
    onPrioritizeSprint: () -> Unit,
    onPrepNextMeeting: () -> Unit,
) {
    var prompt by remember { mutableStateOf("") }
    val metaAccent = AiAuraTheme.META_AI.accent
    val voiceLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.StartActivityForResult(),
    ) { result ->
        if (result.resultCode == Activity.RESULT_OK) {
            val spoken = result.data
                ?.getStringArrayListExtra(RecognizerIntent.EXTRA_RESULTS)
                ?.firstOrNull()
            if (!spoken.isNullOrBlank()) {
                onSendPrompt(spoken)
            }
        }
    }

    AiCenterModalDialog(
        theme = AiAuraTheme.META_AI,
        backgroundColor = IndustrialColors.Surface,
        cornerRadius = 16.dp,
        onDismiss = onDismiss,
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(7.dp),
            ) {
                InstalledAppIcon(
                    packageName = MetaAiAppLauncher.MUSE_PACKAGE,
                    contentDescription = null,
                    modifier = Modifier.size(18.dp),
                    fallback = {
                        MetaAiRingIcon(
                            modifier = Modifier.size(15.dp),
                            strokeWidth = 2.1.dp,
                            active = true,
                        )
                    },
                )
                Text(
                    text = "MUSE",
                    fontFamily = SpaceMonoFamily,
                    fontSize = 11.sp,
                    fontWeight = FontWeight.Bold,
                    letterSpacing = 0.8.sp,
                    color = IndustrialColors.TextPrimary,
                )
            }
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                Text(
                    text = "VOZ",
                    fontFamily = SpaceMonoFamily,
                    fontSize = 9.5.sp,
                    fontWeight = FontWeight.Bold,
                    color = metaAccent,
                    modifier = Modifier
                        .clip(RoundedCornerShape(6.dp))
                        .background(metaAccent.copy(alpha = 0.16f))
                        .clickable(onClick = onOpenVoice)
                        .padding(horizontal = 6.dp, vertical = 2.dp),
                )
                Text(
                    text = "ABRIR",
                    fontFamily = SpaceMonoFamily,
                    fontSize = 9.5.sp,
                    fontWeight = FontWeight.Bold,
                    color = IndustrialColors.Blue,
                    modifier = Modifier
                        .clip(RoundedCornerShape(6.dp))
                        .clickable(onClick = onOpenApp)
                        .padding(horizontal = 5.dp, vertical = 2.dp),
                )
            }
        }
        Spacer(modifier = Modifier.height(8.dp))
        OutlinedTextField(
            value = prompt,
            onValueChange = { prompt = it },
            placeholder = { Text("Pergunte ao Muse...", fontFamily = GeistFamily, fontSize = 12.sp) },
            singleLine = true,
            keyboardOptions = KeyboardOptions(imeAction = ImeAction.Send),
            keyboardActions = KeyboardActions(onSend = { if (prompt.isNotBlank()) onSendPrompt(prompt) }),
            modifier = Modifier.fillMaxWidth(),
            trailingIcon = {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    IconButton(
                        onClick = {
                            runCatching { voiceLauncher.launch(MetaAiAppLauncher.buildVoicePromptIntent()) }
                                .onFailure { onOpenApp() }
                        },
                        modifier = Modifier.size(28.dp),
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Mic,
                            contentDescription = "Ditar",
                            tint = metaAccent,
                            modifier = Modifier.size(15.dp),
                        )
                    }
                    IconButton(
                        onClick = { onSendPrompt(prompt) },
                        modifier = Modifier.size(28.dp),
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Rounded.Send,
                            contentDescription = "Enviar",
                            tint = if (prompt.isNotBlank()) IndustrialColors.TextPrimary else IndustrialColors.TextMuted,
                            modifier = Modifier.size(15.dp),
                        )
                    }
                }
            },
            colors = OutlinedTextFieldDefaults.colors(
                focusedBorderColor = metaAccent,
                unfocusedBorderColor = IndustrialColors.RowDivider,
                focusedTextColor = IndustrialColors.TextPrimary,
                unfocusedTextColor = IndustrialColors.TextPrimary,
                focusedPlaceholderColor = IndustrialColors.TextMuted,
                unfocusedPlaceholderColor = IndustrialColors.TextMuted,
            ),
        )
        Spacer(modifier = Modifier.height(8.dp))
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            listOf(
                "RESUMIR DIA" to onSummarizeDay,
                "SPRINT" to onPrioritizeSprint,
                "REUNIÃO" to onPrepNextMeeting,
            ).forEach { (label, action) ->
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .clip(RoundedCornerShape(10.dp))
                        .background(IndustrialColors.PillBg)
                        .border(BorderStroke(1.dp, IndustrialColors.RowDivider), RoundedCornerShape(10.dp))
                        .clickable(onClick = action)
                        .padding(horizontal = 4.dp, vertical = 7.dp),
                    contentAlignment = Alignment.Center,
                ) {
                    Text(
                        text = label,
                        fontFamily = SpaceMonoFamily,
                        fontSize = 9.5.sp,
                        fontWeight = FontWeight.Bold,
                        color = IndustrialColors.TextPrimary,
                        maxLines = 1,
                    )
                }
            }
        }
    }
}

@Composable
private fun IndustrialWeatherPopupCard(
    weather: WeatherSnapshot,
    onRefresh: () -> Unit,
    modifier: Modifier = Modifier,
) {
    IndustrialDashboardCard(modifier = modifier, contentPadding = 12.dp) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                text = weather.city.uppercase(),
                fontFamily = SpaceMonoFamily,
                fontSize = 11.sp,
                fontWeight = FontWeight.Bold,
                letterSpacing = 0.8.sp,
                color = IndustrialColors.TextPrimary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f),
            )
            Icon(
                imageVector = Icons.Rounded.Refresh,
                contentDescription = "Atualizar clima",
                tint = IndustrialColors.TextMuted,
                modifier = Modifier
                    .size(16.dp)
                    .clip(CircleShape)
                    .clickable(onClick = onRefresh),
            )
        }
        Spacer(modifier = Modifier.height(6.dp))
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Icon(
                imageVector = weatherIconFor(weather.conditionKind),
                contentDescription = null,
                tint = IndustrialColors.Gold,
                modifier = Modifier.size(28.dp),
            )
            Column {
                Text(
                    text = "${weather.tempC}°C",
                    fontFamily = SpaceGroteskFamily,
                    fontSize = 24.sp,
                    fontWeight = FontWeight.Bold,
                    color = IndustrialColors.TextPrimary,
                )
                Text(
                    text = weather.conditionLabel,
                    fontFamily = GeistFamily,
                    fontSize = 11.sp,
                    color = IndustrialColors.TextMuted,
                )
            }
        }
        Spacer(modifier = Modifier.height(6.dp))
        Text(
            text = buildString {
                append("Sensação ${weather.feelsLikeC}°")
                if (weather.minTempC != null && weather.maxTempC != null) {
                    append(" · ${weather.minTempC}° / ${weather.maxTempC}°")
                }
            },
            fontFamily = SpaceMonoFamily,
            fontSize = 9.5.sp,
            color = IndustrialColors.TextMuted,
        )
    }
}

@Composable
private fun IndustrialPomodoroPopupCard(
    pomodoro: PomodoroState,
    onSelectPreset: (PomodoroPreset) -> Unit,
    onToggle: () -> Unit,
    onReset: () -> Unit,
    onClearLinkedIssue: () -> Unit,
    modifier: Modifier = Modifier,
) {
    IndustrialDashboardCard(modifier = modifier, contentPadding = 12.dp) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                text = "POMODORO",
                fontFamily = SpaceMonoFamily,
                fontSize = 11.sp,
                fontWeight = FontWeight.Bold,
                letterSpacing = 0.8.sp,
                color = IndustrialColors.TextPrimary,
            )
            Text(
                text = "${pomodoro.completedCount} feitos",
                fontFamily = SpaceMonoFamily,
                fontSize = 9.5.sp,
                color = IndustrialColors.Orange,
            )
        }
        if (pomodoro.linkedIssueId != null) {
            Spacer(modifier = Modifier.height(5.dp))
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(7.dp))
                    .background(IndustrialColors.Blue.copy(alpha = 0.14f))
                    .padding(horizontal = 7.dp, vertical = 3.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                Text(
                    text = "REDMINE #${pomodoro.linkedIssueId}",
                    fontFamily = SpaceMonoFamily,
                    fontSize = 9.5.sp,
                    fontWeight = FontWeight.Bold,
                    color = IndustrialColors.Blue,
                    maxLines = 1,
                )
                Icon(
                    imageVector = Icons.Rounded.Close,
                    contentDescription = "Desvincular",
                    tint = IndustrialColors.TextMuted,
                    modifier = Modifier
                        .size(13.dp)
                        .clickable(onClick = onClearLinkedIssue),
                )
            }
        }
        Spacer(modifier = Modifier.height(6.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            PomodoroPreset.entries.forEach { preset ->
                val selected = pomodoro.preset == preset
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .clip(RoundedCornerShape(8.dp))
                        .background(if (selected) IndustrialColors.Orange.copy(alpha = 0.18f) else IndustrialColors.PillBg)
                        .border(
                            BorderStroke(1.dp, if (selected) IndustrialColors.Orange else IndustrialColors.RowDivider),
                            RoundedCornerShape(8.dp),
                        )
                        .clickable { onSelectPreset(preset) }
                        .padding(vertical = 4.dp),
                    contentAlignment = Alignment.Center,
                ) {
                    Text(
                        text = preset.label,
                        fontFamily = SpaceMonoFamily,
                        fontSize = 10.sp,
                        fontWeight = if (selected) FontWeight.Bold else FontWeight.Normal,
                        color = if (selected) IndustrialColors.Orange else IndustrialColors.TextMuted,
                    )
                }
            }
        }
        Spacer(modifier = Modifier.height(8.dp))
        Text(
            text = pomodoro.formatRemaining(),
            fontFamily = SpaceGroteskFamily,
            fontSize = 34.sp,
            fontWeight = FontWeight.Bold,
            color = if (pomodoro.isRunning) IndustrialColors.Orange else IndustrialColors.TextPrimary,
            modifier = Modifier.align(Alignment.CenterHorizontally),
        )
        Spacer(modifier = Modifier.height(8.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
            Box(
                modifier = Modifier
                    .weight(1f)
                    .clip(RoundedCornerShape(10.dp))
                    .background(IndustrialColors.Orange)
                    .clickable(onClick = onToggle)
                    .padding(vertical = 6.dp),
                contentAlignment = Alignment.Center,
            ) {
                Text(
                    text = if (pomodoro.isRunning) "PAUSAR" else "INICIAR",
                    fontFamily = SpaceMonoFamily,
                    fontSize = 10.5.sp,
                    fontWeight = FontWeight.Bold,
                    color = IndustrialColors.BgPure,
                )
            }
            Box(
                modifier = Modifier
                    .clip(RoundedCornerShape(10.dp))
                    .background(IndustrialColors.PillBg)
                    .border(BorderStroke(1.dp, IndustrialColors.RowDivider), RoundedCornerShape(10.dp))
                    .clickable(onClick = onReset)
                    .padding(horizontal = 10.dp, vertical = 6.dp),
                contentAlignment = Alignment.Center,
            ) {
                Text(
                    text = "ZERAR",
                    fontFamily = SpaceMonoFamily,
                    fontSize = 10.sp,
                    color = IndustrialColors.TextMuted,
                )
            }
        }
    }
}

@Composable
private fun IndustrialGmailPopupCard(
    gmailAlerts: GmailAlertSnapshot,
    onOpenGmail: () -> Unit,
    onMarkRead: (String) -> Unit,
    onArchive: (String) -> Unit,
    onClearAll: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val tileShape = RoundedCornerShape(10.dp)
    IndustrialDashboardCard(modifier = modifier, contentPadding = 12.dp) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                Icon(
                    imageVector = Icons.Rounded.Mail,
                    contentDescription = null,
                    tint = IndustrialColors.Danger,
                    modifier = Modifier.size(14.dp),
                )
                Text(
                    text = "GMAIL",
                    fontFamily = SpaceMonoFamily,
                    fontSize = 11.5.sp,
                    fontWeight = FontWeight.Bold,
                    letterSpacing = 0.8.sp,
                    color = IndustrialColors.TextPrimary,
                )
                if (gmailAlerts.unreadCount > 0) {
                    Text(
                        text = "${gmailAlerts.unreadCount}",
                        fontFamily = SpaceMonoFamily,
                        fontSize = 10.5.sp,
                        fontWeight = FontWeight.Bold,
                        color = IndustrialColors.Danger,
                    )
                }
            }
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
                if (gmailAlerts.items.isNotEmpty()) {
                    Text(
                        text = "LIMPAR",
                        fontFamily = SpaceMonoFamily,
                        fontSize = 9.5.sp,
                        fontWeight = FontWeight.Bold,
                        color = IndustrialColors.Danger,
                        modifier = Modifier
                            .clip(RoundedCornerShape(6.dp))
                            .clickable(onClick = onClearAll)
                            .padding(horizontal = 6.dp, vertical = 2.dp),
                    )
                }
                Text(
                    text = "ABRIR",
                    fontFamily = SpaceMonoFamily,
                    fontSize = 10.sp,
                    fontWeight = FontWeight.Bold,
                    color = IndustrialColors.Blue,
                    modifier = Modifier
                        .clip(RoundedCornerShape(6.dp))
                        .clickable(onClick = onOpenGmail)
                        .padding(horizontal = 6.dp, vertical = 2.dp),
                )
            }
        }
        Spacer(modifier = Modifier.height(8.dp))
        if (!gmailAlerts.hasNotificationAccess) {
            Text(
                text = "Ative o acesso a notificações em Ajustes para ver novos e-mails.",
                fontFamily = GeistFamily,
                fontSize = 11.sp,
                color = IndustrialColors.TextMuted,
            )
        } else if (gmailAlerts.items.isEmpty()) {
            Text(
                text = "Nenhum novo e-mail",
                fontFamily = GeistFamily,
                fontSize = 11.5.sp,
                color = IndustrialColors.TextMuted,
            )
        } else {
            Column(
                modifier = Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                gmailAlerts.items.take(4).forEach { email ->
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(tileShape)
                            .background(IndustrialColors.PillBg)
                            .border(BorderStroke(1.dp, IndustrialColors.RowDivider), tileShape)
                            .clickable(onClick = onOpenGmail)
                            .padding(horizontal = 10.dp, vertical = 6.dp),
                        verticalArrangement = Arrangement.spacedBy(1.dp),
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Text(
                                text = email.sender,
                                fontFamily = GeistFamily,
                                fontSize = 11.5.sp,
                                fontWeight = FontWeight.SemiBold,
                                color = IndustrialColors.TextPrimary,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.weight(1f),
                            )
                            Text(
                                text = TimeFormatters.formatRelative(email.receivedAtMs),
                                fontFamily = SpaceMonoFamily,
                                fontSize = 9.sp,
                                color = IndustrialColors.TextMuted,
                            )
                        }
                        Text(
                            text = email.subject,
                            fontFamily = GeistFamily,
                            fontSize = 10.5.sp,
                            color = IndustrialColors.TextMuted,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                        if (email.canMarkRead || email.canArchive) {
                            Row(
                                horizontalArrangement = Arrangement.spacedBy(6.dp),
                                modifier = Modifier.padding(top = 3.dp),
                            ) {
                                if (email.canMarkRead) {
                                    Text(
                                        text = "LIDO",
                                        fontFamily = SpaceMonoFamily,
                                        fontSize = 9.sp,
                                        fontWeight = FontWeight.Bold,
                                        color = IndustrialColors.Green,
                                        modifier = Modifier
                                            .clip(RoundedCornerShape(5.dp))
                                            .background(IndustrialColors.Green.copy(alpha = 0.14f))
                                            .clickable { onMarkRead(email.key) }
                                            .padding(horizontal = 6.dp, vertical = 2.dp),
                                    )
                                }
                                if (email.canArchive) {
                                    Text(
                                        text = "ARQUIVAR",
                                        fontFamily = SpaceMonoFamily,
                                        fontSize = 9.sp,
                                        fontWeight = FontWeight.Bold,
                                        color = IndustrialColors.Gold,
                                        modifier = Modifier
                                            .clip(RoundedCornerShape(5.dp))
                                            .background(IndustrialColors.Gold.copy(alpha = 0.14f))
                                            .clickable { onArchive(email.key) }
                                            .padding(horizontal = 6.dp, vertical = 2.dp),
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

/* 1. AGENDA */
@Composable
private fun IndustrialAgendaCard(
    events: List<CalendarEvent>,
    nowMs: Long,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    var dayOffset by remember { mutableIntStateOf(0) }
    val today = remember(nowMs / 60_000L) { LocalDate.now() }
    val selectedDate = remember(today, dayOffset) { today.plusDays(dayOffset.toLong()) }
    val weekdayUpper = remember(selectedDate) { formatWeekdayUpper(selectedDate) }
    val dayEvents = remember(events, selectedDate) { filterEventsForDate(events, selectedDate) }
    val isToday = dayOffset == 0
    val tileShape = RoundedCornerShape(10.dp)
    val density = LocalDensity.current
    val haptics = LocalHapticFeedback.current
    val swipeThresholdPx = remember(density) { with(density) { 48.dp.toPx() } }
    val todayFinished = isToday && dayEvents.isNotEmpty() && dayEvents.none { !it.isAllDay && it.endTimeMs > nowMs }
    val tomorrowFirstEvent = remember(events, today, todayFinished) {
        if (todayFinished) filterEventsForDate(events, today.plusDays(1)).firstOrNull() else null
    }

    IndustrialDashboardCard(
        modifier = modifier.pointerInput(swipeThresholdPx) {
            var totalDrag = 0f
            detectHorizontalDragGestures(
                onDragStart = { totalDrag = 0f },
                onHorizontalDrag = { _, dragAmount -> totalDrag += dragAmount },
                onDragEnd = {
                    if (totalDrag < -swipeThresholdPx) {
                        haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                        dayOffset = (dayOffset + 1).coerceAtMost(30)
                    } else if (totalDrag > swipeThresholdPx) {
                        haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                        dayOffset = (dayOffset - 1).coerceAtLeast(-3)
                    }
                    totalDrag = 0f
                },
                onDragCancel = { totalDrag = 0f },
            )
        },
        onClick = onClick,
        onLongClick = {
            haptics.performHapticFeedback(HapticFeedbackType.LongPress)
            dayOffset = 0
        },
        contentPadding = 12.dp,
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.Top,
        ) {
            Column {
                Text(
                    text = weekdayUpper,
                    fontFamily = SpaceMonoFamily,
                    fontSize = 9.5.sp,
                    lineHeight = 11.sp,
                    fontWeight = FontWeight.Bold,
                    color = if (isToday) IndustrialColors.Orange else IndustrialColors.Blue,
                    letterSpacing = 0.8.sp,
                )
                Text(
                    text = TimeFormatters.formatDayNumber(selectedDate),
                    fontFamily = SpaceGroteskFamily,
                    fontSize = 28.sp,
                    lineHeight = 30.sp,
                    fontWeight = FontWeight.Bold,
                    color = IndustrialColors.TextPrimary,
                    style = IndustrialTypography.headlineLg.copy(fontFeatureSettings = "tnum"),
                )
            }
            Text(
                text = TimeFormatters.formatMonthFull(selectedDate),
                fontFamily = SpaceMonoFamily,
                fontSize = 10.5.sp,
                color = if (isToday) IndustrialColors.TextMuted else IndustrialColors.Blue,
            )
        }

        Spacer(modifier = Modifier.height(8.dp))

        if (dayEvents.isEmpty()) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f)
                    .clip(tileShape)
                    .background(IndustrialColors.PillBg)
                    .border(BorderStroke(1.dp, IndustrialColors.RowDivider), tileShape)
                    .padding(horizontal = 10.dp, vertical = 9.dp),
                contentAlignment = Alignment.CenterStart,
            ) {
                Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    Text(
                        text = if (events.isEmpty() && isToday) "Agenda desconectada" else "Sem compromissos neste dia",
                        fontFamily = GeistFamily,
                        fontSize = 11.5.sp,
                        lineHeight = 14.sp,
                        fontWeight = FontWeight.Medium,
                        color = IndustrialColors.TextPrimary,
                        maxLines = 1,
                    )
                    Text(
                        text = if (isToday) "Arraste p/ dias · toque p/ abrir" else "Segure p/ voltar a Hoje",
                        fontFamily = SpaceMonoFamily,
                        fontSize = 9.5.sp,
                        lineHeight = 12.sp,
                        color = IndustrialColors.TextMuted,
                        maxLines = 1,
                    )
                }
            }
        } else {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f)
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                val context = LocalContext.current
                dayEvents.forEach { event ->
                    val countdown = if (isToday) formatMeetingCountdown(event, nowMs) else null
                    val meetLink = event.meetingLink?.takeIf(String::isNotBlank)
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(tileShape)
                            .background(IndustrialColors.PillBg)
                            .border(BorderStroke(1.dp, IndustrialColors.RowDivider), tileShape)
                            .padding(horizontal = 10.dp, vertical = 8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        Column(
                            modifier = Modifier.weight(1f),
                            verticalArrangement = Arrangement.spacedBy(2.dp),
                        ) {
                            Text(
                                text = event.title,
                                fontFamily = GeistFamily,
                                fontSize = 11.5.sp,
                                lineHeight = 14.sp,
                                fontWeight = FontWeight.Medium,
                                color = IndustrialColors.TextPrimary,
                                maxLines = 2,
                                overflow = TextOverflow.Ellipsis,
                            )
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(5.dp),
                            ) {
                                Text(
                                    text = if (event.isAllDay) {
                                        "Dia inteiro"
                                    } else {
                                        "${TimeFormatters.formatClock(event.startTimeMs)} – ${TimeFormatters.formatClock(event.endTimeMs)}"
                                    },
                                    fontFamily = SpaceMonoFamily,
                                    fontSize = 9.5.sp,
                                    lineHeight = 12.sp,
                                    color = IndustrialColors.TextMuted,
                                    style = IndustrialTypography.monoSm.copy(fontFeatureSettings = "tnum"),
                                    maxLines = 1,
                                )
                                if (countdown != null) {
                                    Text(
                                        text = countdown.first,
                                        fontFamily = SpaceMonoFamily,
                                        fontSize = 9.sp,
                                        fontWeight = FontWeight.Bold,
                                        color = if (countdown.second) IndustrialColors.Orange else IndustrialColors.Gold,
                                    )
                                }
                            }
                        }
                        if (meetLink != null) {
                            Icon(
                                imageVector = Icons.Rounded.Videocam,
                                contentDescription = "Entrar na reunião",
                                tint = IndustrialColors.Green,
                                modifier = Modifier
                                    .size(22.dp)
                                    .clip(RoundedCornerShape(6.dp))
                                    .background(IndustrialColors.Green.copy(alpha = 0.16f))
                                    .clickable { openMeetingLink(context, meetLink) }
                                    .padding(3.dp),
                            )
                        }
                    }
                }
                if (tomorrowFirstEvent != null) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(tileShape)
                            .background(IndustrialColors.PillBg.copy(alpha = 0.55f))
                            .border(BorderStroke(0.8.dp, IndustrialColors.RowDivider), tileShape)
                            .padding(horizontal = 9.dp, vertical = 6.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        Text(
                            text = "AMANHÃ",
                            fontFamily = SpaceMonoFamily,
                            fontSize = 8.5.sp,
                            fontWeight = FontWeight.Bold,
                            color = IndustrialColors.Blue,
                        )
                        Text(
                            text = tomorrowFirstEvent.title,
                            fontFamily = GeistFamily,
                            fontSize = 10.5.sp,
                            color = IndustrialColors.TextMuted,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f),
                        )
                        Text(
                            text = if (tomorrowFirstEvent.isAllDay) "Dia todo" else TimeFormatters.formatClock(tomorrowFirstEvent.startTimeMs),
                            fontFamily = SpaceMonoFamily,
                            fontSize = 9.sp,
                            color = IndustrialColors.TextMuted,
                        )
                    }
                }
            }
        }
    }
}

/* 2. REDMINE */
@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun IndustrialRedmineCard(
    issues: List<RedmineIssue>,
    sprintName: String?,
    sprintDueDate: String?,
    closedCount: Int,
    loggedTodayHours: Double,
    dailyHoursGoal: Double,
    activeTimerIssueId: Int?,
    activeTimerStartedMs: Long?,
    pomodoroIssueId: Int?,
    nowMs: Long,
    onClick: () -> Unit,
    onOpenIssue: (Int) -> Unit,
    onLongPressIssue: (RedmineIssue) -> Unit,
    onQuickLogClick: (RedmineIssue) -> Unit,
    modifier: Modifier = Modifier,
) {
    val haptics = LocalHapticFeedback.current
    val inProgressCount = remember(issues) {
        issues.count {
            it.statusName.contains("andamento", ignoreCase = true) ||
                it.statusName.contains("progress", ignoreCase = true)
        }
    }
    val totalCount = issues.size + closedCount
    val sprintPct = if (totalCount > 0) ((closedCount * 100f) / totalCount).toInt().coerceIn(0, 100) else 0
    val daysLeft = remember(sprintDueDate) { RedmineSprintResolver.daysRemaining(sprintDueDate) }
    val shortSprint = remember(sprintName) { RedmineSprintResolver.shortSprintLabel(sprintName) }
    val hasUnread = remember(issues) { issues.any { it.hasUnreadActivity } }
    val hoursText = remember(loggedTodayHours, dailyHoursGoal) {
        String.format(Locale.US, "%.1fh/%.0fh", loggedTodayHours, dailyHoursGoal)
    }
    val focusId = activeTimerIssueId ?: pomodoroIssueId
    val sortedIssues = remember(issues, focusId) {
        issues.sortedWith(
            compareByDescending<RedmineIssue> { it.id == focusId }
                .thenByDescending { it.isAssignedToMe }
                .thenByDescending { it.priorityWeight }
                .thenBy { it.dueDateMs ?: Long.MAX_VALUE },
        ).take(8)
    }
    val tileShape = RoundedCornerShape(10.dp)

    IndustrialDashboardCard(modifier = modifier, onClick = onClick, contentPadding = 12.dp) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(5.dp),
            ) {
                Text(
                    text = "REDMINE",
                    fontFamily = SpaceMonoFamily,
                    fontSize = 11.sp,
                    fontWeight = FontWeight.Bold,
                    letterSpacing = 0.8.sp,
                    color = IndustrialColors.TextPrimary,
                )
                if (hasUnread) {
                    Box(
                        modifier = Modifier
                            .size(5.dp)
                            .clip(CircleShape)
                            .background(IndustrialColors.Blue),
                    )
                }
            }
            Text(
                text = hoursText,
                fontFamily = SpaceMonoFamily,
                fontSize = 9.5.sp,
                fontWeight = FontWeight.Bold,
                color = if (loggedTodayHours >= dailyHoursGoal) IndustrialColors.Green else IndustrialColors.Gold,
                style = IndustrialTypography.monoSm.copy(fontFeatureSettings = "tnum"),
            )
        }

        if (shortSprint != null || totalCount > 0) {
            Spacer(modifier = Modifier.height(5.dp))
            LinearProgressIndicator(
                progress = { (sprintPct / 100f).coerceIn(0f, 1f) },
                modifier = Modifier.fillMaxWidth().height(2.5.dp).clip(CircleShape),
                color = IndustrialColors.Green,
                trackColor = IndustrialColors.Track,
                gapSize = 0.dp,
                drawStopIndicator = {},
            )
            Spacer(modifier = Modifier.height(2.dp))
            Text(
                text = buildString {
                    if (shortSprint != null) append("$shortSprint · ")
                    append("$sprintPct%")
                    if (daysLeft != null) append(" · ${if (daysLeft >= 0) "${daysLeft}d" else "venc."}")
                },
                fontFamily = SpaceMonoFamily,
                fontSize = 8.5.sp,
                color = IndustrialColors.TextMuted,
                maxLines = 1,
            )
        }

        Spacer(modifier = Modifier.height(4.dp))

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            IndustrialRedmineStatTile(
                value = "${issues.size}",
                label = "ABERTAS",
                color = IndustrialColors.TextPrimary,
                modifier = Modifier.weight(1f),
            )
            IndustrialRedmineStatTile(
                value = "$inProgressCount",
                label = "ANDAM.",
                color = IndustrialColors.Orange,
                modifier = Modifier.weight(1f),
            )
            IndustrialRedmineStatTile(
                value = "$closedCount",
                label = "FECH.",
                color = IndustrialColors.Green,
                modifier = Modifier.weight(1f),
            )
        }

        Spacer(modifier = Modifier.height(6.dp))

        if (sortedIssues.isEmpty()) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f)
                    .clip(tileShape)
                    .background(IndustrialColors.PillBg)
                    .border(BorderStroke(1.dp, IndustrialColors.RowDivider), tileShape)
                    .padding(horizontal = 12.dp, vertical = 8.dp),
                contentAlignment = Alignment.CenterStart,
            ) {
                Text(
                    text = "Sem tarefas abertas na sprint",
                    fontFamily = GeistFamily,
                    fontSize = 11.5.sp,
                    color = IndustrialColors.TextMuted,
                    maxLines = 1,
                )
            }
        } else {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f)
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(5.dp),
            ) {
                sortedIssues.forEach { issue ->
                    val isUrgent = issue.priorityWeight >= 4
                    val timerActive = activeTimerIssueId == issue.id && activeTimerStartedMs != null
                    val isFocused = timerActive || issue.id == pomodoroIssueId
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(tileShape)
                            .background(IndustrialColors.PillBg)
                            .border(
                                BorderStroke(
                                    1.dp,
                                    when {
                                        timerActive -> IndustrialColors.Orange
                                        isFocused -> IndustrialColors.Blue
                                        else -> IndustrialColors.RowDivider
                                    },
                                ),
                                tileShape,
                            )
                            .combinedClickable(
                                onClick = { onOpenIssue(issue.id) },
                                onLongClick = {
                                    haptics.performHapticFeedback(HapticFeedbackType.LongPress)
                                    onLongPressIssue(issue)
                                },
                            )
                            .padding(horizontal = 11.dp, vertical = 5.5.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        Column(
                            modifier = Modifier.weight(1f),
                            verticalArrangement = Arrangement.spacedBy(2.dp),
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(5.dp),
                            ) {
                                if (issue.hasUnreadActivity) {
                                    Box(
                                        modifier = Modifier
                                            .size(5.dp)
                                            .clip(CircleShape)
                                            .background(IndustrialColors.Blue),
                                    )
                                }
                                Text(
                                    text = "#${issue.id} · ${issue.subject}",
                                    fontFamily = GeistFamily,
                                    fontSize = 12.sp,
                                    fontWeight = FontWeight.Medium,
                                    color = IndustrialColors.TextPrimary,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                            }
                            Text(
                                text = "${issue.statusName} · ${issue.priorityName}",
                                fontFamily = SpaceMonoFamily,
                                fontSize = 9.5.sp,
                                color = if (isUrgent) IndustrialColors.Orange else IndustrialColors.TextMuted,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }
                        Row(
                            modifier = Modifier
                                .clip(RoundedCornerShape(7.dp))
                                .background(
                                    if (timerActive) IndustrialColors.Orange.copy(alpha = 0.18f) else IndustrialColors.Surface,
                                )
                                .border(
                                    BorderStroke(1.dp, if (timerActive) IndustrialColors.Orange else IndustrialColors.ScreenBorder),
                                    RoundedCornerShape(7.dp),
                                )
                                .clickable { onQuickLogClick(issue) }
                                .padding(horizontal = 6.dp, vertical = 4.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(3.dp),
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Schedule,
                                contentDescription = "Apontar horas",
                                tint = if (timerActive) IndustrialColors.Orange else IndustrialColors.TextMuted,
                                modifier = Modifier.size(13.dp),
                            )
                            if (timerActive && activeTimerStartedMs != null) {
                                Text(
                                    text = formatTimerElapsed(activeTimerStartedMs, nowMs),
                                    fontFamily = SpaceMonoFamily,
                                    fontSize = 8.5.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = IndustrialColors.Orange,
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun IndustrialRedmineStatTile(
    value: String,
    label: String,
    color: Color,
    modifier: Modifier = Modifier,
) {
    val tileShape = RoundedCornerShape(8.dp)
    Column(
        modifier = modifier
            .clip(tileShape)
            .background(IndustrialColors.PillBg)
            .border(BorderStroke(1.dp, IndustrialColors.RowDivider), tileShape)
            .padding(vertical = 4.dp, horizontal = 4.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Text(
            text = value,
            fontFamily = SpaceGroteskFamily,
            fontSize = 14.5.sp,
            lineHeight = 16.sp,
            fontWeight = FontWeight.Bold,
            color = color,
            style = IndustrialTypography.headlineMd.copy(fontFeatureSettings = "tnum"),
        )
        Text(
            text = label,
            fontFamily = SpaceMonoFamily,
            fontSize = 8.5.sp,
            color = if (color == IndustrialColors.TextPrimary) IndustrialColors.TextMuted else color,
            maxLines = 1,
        )
    }
}

/* 3. LEMBRETES */
@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun IndustrialRemindersCard(
    reminders: List<Reminder>,
    isAppleSynced: Boolean,
    onCardClick: () -> Unit,
    onOpenSyncSettings: () -> Unit,
    onToggle: (Reminder) -> Unit,
    onDelete: (Long) -> Unit,
    onAddClick: () -> Unit,
    onAddVoiceReminder: (String) -> Unit,
    modifier: Modifier = Modifier,
) {
    val haptics = LocalHapticFeedback.current
    val voiceLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.StartActivityForResult(),
    ) { result ->
        if (result.resultCode == Activity.RESULT_OK) {
            val spoken = result.data
                ?.getStringArrayListExtra(RecognizerIntent.EXTRA_RESULTS)
                ?.firstOrNull()
            if (!spoken.isNullOrBlank()) {
                onAddVoiceReminder(spoken)
            }
        }
    }
    val pendingReminders = remember(reminders) {
        reminders.filter { !it.isCompleted }.sortedBy { it.priority.sortWeight }
    }
    val completedReminders = remember(reminders) {
        reminders.filter { it.isCompleted }.sortedBy { it.priority.sortWeight }
    }
    val completedCount = completedReminders.size
    val pendingCount = pendingReminders.size
    val completedRatio = if (reminders.isEmpty()) 0f else completedCount.toFloat() / reminders.size.toFloat()
    val tileShape = RoundedCornerShape(10.dp)
    var showCompleted by remember { mutableStateOf(false) }
    var pendingDeleteReminder by remember { mutableStateOf<Reminder?>(null) }

    pendingDeleteReminder?.let { reminder ->
        ConfirmDeleteReminderDialog(
            reminder = reminder,
            onConfirm = {
                onDelete(reminder.id)
                pendingDeleteReminder = null
            },
            onDismiss = { pendingDeleteReminder = null },
        )
    }

    IndustrialDashboardCard(modifier = modifier, onClick = onCardClick, contentPadding = 12.dp) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.Top,
        ) {
            Column(verticalArrangement = Arrangement.spacedBy(1.dp)) {
                Text(
                    text = "LEMBRETES",
                    fontFamily = SpaceMonoFamily,
                    fontSize = 11.sp,
                    lineHeight = 13.sp,
                    fontWeight = FontWeight.Bold,
                    letterSpacing = 0.8.sp,
                    color = IndustrialColors.TextPrimary,
                )
                Text(
                    text = if (isAppleSynced) "APPLE · SYNC" else "LOCAL · conectar",
                    fontFamily = SpaceMonoFamily,
                    fontSize = 8.5.sp,
                    lineHeight = 10.sp,
                    color = if (isAppleSynced) IndustrialColors.Green else IndustrialColors.TextDim,
                    modifier = if (isAppleSynced) {
                        Modifier
                    } else {
                        Modifier
                            .clip(RoundedCornerShape(4.dp))
                            .clickable(onClick = onOpenSyncSettings)
                    },
                )
            }

            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                Text(
                    text = "$pendingCount pend.",
                    fontFamily = SpaceMonoFamily,
                    fontSize = 9.5.sp,
                    fontWeight = FontWeight.Medium,
                    color = IndustrialColors.Gold,
                    style = IndustrialTypography.monoSm.copy(fontFeatureSettings = "tnum"),
                )
                Box(
                    modifier = Modifier
                        .size(22.dp)
                        .clip(CircleShape)
                        .background(IndustrialColors.PillBg)
                        .border(BorderStroke(1.dp, IndustrialColors.Gold.copy(alpha = 0.6f)), CircleShape)
                        .combinedClickable(
                            onClick = {
                                haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                onAddClick()
                            },
                            onLongClick = {
                                haptics.performHapticFeedback(HapticFeedbackType.LongPress)
                                runCatching { voiceLauncher.launch(buildVoiceReminderIntent()) }
                            },
                        ),
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Add,
                        contentDescription = "Novo lembrete",
                        tint = IndustrialColors.Gold,
                        modifier = Modifier.size(13.dp),
                    )
                }
            }
        }

        Spacer(modifier = Modifier.height(6.dp))

        LinearProgressIndicator(
            progress = { completedRatio },
            modifier = Modifier
                .fillMaxWidth()
                .height(2.5.dp)
                .clip(CircleShape),
            color = IndustrialColors.Gold,
            trackColor = IndustrialColors.Track,
            gapSize = 0.dp,
            drawStopIndicator = {},
        )

        Spacer(modifier = Modifier.height(8.dp))

        if (reminders.isEmpty()) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f)
                    .clip(tileShape)
                    .background(IndustrialColors.PillBg)
                    .border(BorderStroke(1.dp, IndustrialColors.RowDivider), tileShape)
                    .clickable(onClick = onAddClick)
                    .padding(horizontal = 10.dp),
                contentAlignment = Alignment.Center,
            ) {
                Text(
                    text = "+ Novo lembrete",
                    fontFamily = GeistFamily,
                    fontSize = 11.5.sp,
                    color = IndustrialColors.TextMuted,
                )
            }
        } else {
            val visibleItems = remember(pendingReminders, completedReminders, showCompleted) {
                if (showCompleted) pendingReminders + completedReminders else pendingReminders
            }
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f)
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                if (pendingReminders.isEmpty()) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(tileShape)
                            .background(IndustrialColors.PillBg.copy(alpha = 0.65f))
                            .border(BorderStroke(1.dp, IndustrialColors.RowDivider), tileShape)
                            .padding(horizontal = 10.dp, vertical = 8.dp),
                        contentAlignment = Alignment.CenterStart,
                    ) {
                        Text(
                            text = "Tudo concluído por aqui",
                            fontFamily = GeistFamily,
                            fontSize = 11.sp,
                            color = IndustrialColors.TextMuted,
                        )
                    }
                }
                visibleItems.forEach { reminder ->
                    if (completedReminders.isNotEmpty() && reminder == completedReminders.firstOrNull() && showCompleted) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(6.dp))
                                .clickable { showCompleted = false }
                                .padding(horizontal = 4.dp, vertical = 2.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween,
                        ) {
                            Text(
                                text = "$completedCount CONCLUÍDO(S)",
                                fontFamily = SpaceMonoFamily,
                                fontSize = 8.5.sp,
                                color = IndustrialColors.TextDim,
                            )
                            Icon(
                                imageVector = Icons.Rounded.ExpandLess,
                                contentDescription = "Ocultar concluídos",
                                tint = IndustrialColors.TextDim,
                                modifier = Modifier.size(14.dp),
                            )
                        }
                    }
                    val accentColor = when {
                        reminder.isCompleted -> IndustrialColors.TextDim.copy(alpha = 0.35f)
                        reminder.priority == ReminderPriority.URGENT -> IndustrialColors.Danger
                        reminder.priority == ReminderPriority.HIGH -> IndustrialColors.Orange
                        reminder.priority == ReminderPriority.MEDIUM -> IndustrialColors.Gold
                        else -> IndustrialColors.Blue
                    }
                    key(reminder.id) {
                        SwipeToDeleteReminderContainer(
                            shape = tileShape,
                            onRequestDelete = { pendingDeleteReminder = reminder },
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(tileShape)
                                    .background(IndustrialColors.PillBg)
                                    .border(BorderStroke(1.dp, IndustrialColors.RowDivider), tileShape)
                                    .clickable {
                                        haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                        onToggle(reminder)
                                    }
                                    .padding(horizontal = 8.dp, vertical = 7.dp),
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Box(
                                    modifier = Modifier
                                        .width(3.dp)
                                        .height(22.dp)
                                        .clip(RoundedCornerShape(2.dp))
                                        .background(accentColor),
                                )
                                Spacer(modifier = Modifier.width(8.dp))
                                Column(
                                    modifier = Modifier.weight(1f),
                                    verticalArrangement = Arrangement.spacedBy(1.dp),
                                ) {
                                    Text(
                                        text = reminder.title,
                                        fontFamily = GeistFamily,
                                        fontSize = 11.5.sp,
                                        lineHeight = 14.sp,
                                        fontWeight = FontWeight.Medium,
                                        color = if (reminder.isCompleted) IndustrialColors.TextDim else IndustrialColors.TextPrimary,
                                        textDecoration = if (reminder.isCompleted) TextDecoration.LineThrough else TextDecoration.None,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                    )
                                    Text(
                                        text = buildAnnotatedString {
                                            append(reminder.dueTimeLabel?.takeIf(String::isNotBlank) ?: "Hoje")
                                            if (!reminder.isCompleted && reminder.priority == ReminderPriority.URGENT) {
                                                withStyle(SpanStyle(color = IndustrialColors.Danger, fontWeight = FontWeight.Bold)) {
                                                    append(" · URGENTE")
                                                }
                                            } else if (!reminder.isCompleted && reminder.priority == ReminderPriority.HIGH) {
                                                withStyle(SpanStyle(color = IndustrialColors.Orange, fontWeight = FontWeight.Bold)) {
                                                    append(" · ALTA")
                                                }
                                            }
                                        },
                                        fontFamily = SpaceMonoFamily,
                                        fontSize = 9.sp,
                                        lineHeight = 11.sp,
                                        color = IndustrialColors.TextMuted,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                    )
                                }
                                Spacer(modifier = Modifier.width(6.dp))
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                                ) {
                                    if (reminder.isCompleted) {
                                        Icon(
                                            imageVector = Icons.Rounded.Close,
                                            contentDescription = "Remover lembrete",
                                            tint = IndustrialColors.TextDim,
                                            modifier = Modifier
                                                .size(16.dp)
                                                .clip(CircleShape)
                                                .clickable { pendingDeleteReminder = reminder }
                                                .padding(1.dp),
                                        )
                                    }
                                    Box(
                                        modifier = Modifier
                                            .size(20.dp)
                                            .clip(CircleShape)
                                            .background(if (reminder.isCompleted) IndustrialColors.Gold else Color.Transparent)
                                            .border(
                                                width = 1.4.dp,
                                                color = if (reminder.isCompleted) IndustrialColors.Gold else IndustrialColors.TextDim,
                                                shape = CircleShape,
                                            ),
                                        contentAlignment = Alignment.Center,
                                    ) {
                                        if (reminder.isCompleted) {
                                            Icon(
                                                imageVector = Icons.Rounded.Check,
                                                contentDescription = "Concluído",
                                                tint = IndustrialColors.BgPure,
                                                modifier = Modifier.size(12.dp),
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
                if (!showCompleted && completedReminders.isNotEmpty()) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(6.dp))
                            .clickable { showCompleted = true }
                            .padding(horizontal = 4.dp, vertical = 3.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween,
                    ) {
                        Text(
                            text = "$completedCount CONCLUÍDO(S)",
                            fontFamily = SpaceMonoFamily,
                            fontSize = 8.5.sp,
                            color = IndustrialColors.TextDim,
                        )
                        Icon(
                            imageVector = Icons.Rounded.ExpandMore,
                            contentDescription = "Mostrar concluídos",
                            tint = IndustrialColors.TextDim,
                            modifier = Modifier.size(14.dp),
                        )
                    }
                }
            }
        }
    }
}

private fun readBatteryPercentage(context: Context): Int =
    runCatching {
        val bm = context.getSystemService(Context.BATTERY_SERVICE) as BatteryManager
        bm.getIntProperty(BatteryManager.BATTERY_PROPERTY_CAPACITY)
    }.getOrDefault(-1)


internal data class CompactAgendaPreview(
    val event: CalendarEvent?,
    val isTomorrow: Boolean,
    val completedTodayCount: Int,
)

internal fun resolveCompactAgendaPreview(
    events: List<CalendarEvent>,
    nowMs: Long,
    today: LocalDate = LocalDate.now(),
): CompactAgendaPreview {
    val todayEvents = filterEventsForDate(events, today)
    val completedToday = todayEvents.count { !it.isAllDay && it.endTimeMs <= nowMs }
    val upcomingTimed = todayEvents.firstOrNull { !it.isAllDay && it.endTimeMs > nowMs }
    if (upcomingTimed != null) {
        return CompactAgendaPreview(upcomingTimed, isTomorrow = false, completedTodayCount = completedToday)
    }
    val allDayToday = todayEvents.firstOrNull { it.isAllDay }
    if (allDayToday != null) {
        return CompactAgendaPreview(allDayToday, isTomorrow = false, completedTodayCount = completedToday)
    }
    val tomorrowFirst = filterEventsForDate(events, today.plusDays(1)).firstOrNull()
    if (tomorrowFirst != null) {
        return CompactAgendaPreview(tomorrowFirst, isTomorrow = true, completedTodayCount = completedToday)
    }
    return CompactAgendaPreview(null, isTomorrow = false, completedTodayCount = completedToday)
}

/* COMPACT AGENDA (same line & height as Spotify in Industrial OLED) */
@Composable
private fun IndustrialCompactAgendaCard(
    events: List<CalendarEvent>,
    nowMs: Long,
    onClick: () -> Unit,
    onLongClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val today = remember(nowMs / 60_000L) { LocalDate.now() }
    val preview = remember(events, today, nowMs / 60_000L) {
        resolveCompactAgendaPreview(events, nowMs, today)
    }
    val shownEvent = preview.event
    val isTomorrow = preview.isTomorrow
    val countdown = remember(shownEvent, isTomorrow, nowMs) {
        if (shownEvent != null && !isTomorrow) formatMeetingCountdown(shownEvent, nowMs) else null
    }
    val dayShort = remember(today) { formatWeekdayUpper(today).take(3) }
    val dayNum = remember(today) { TimeFormatters.formatDayNumber(today) }

    IndustrialDashboardCard(
        modifier = modifier,
        onClick = onClick,
        onLongClick = onLongClick,
        contentPadding = 10.dp,
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .height(44.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(9.dp),
        ) {
            // Left date badge matching album artwork proportions
            Column(
                modifier = Modifier
                    .size(40.dp)
                    .clip(RoundedCornerShape(9.dp))
                    .background(IndustrialColors.PillBg)
                    .border(BorderStroke(1.dp, IndustrialColors.RowDivider), RoundedCornerShape(9.dp)),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.Center,
            ) {
                Text(
                    text = dayShort,
                    fontFamily = SpaceMonoFamily,
                    fontSize = 8.sp,
                    lineHeight = 9.sp,
                    fontWeight = FontWeight.Bold,
                    color = IndustrialColors.Orange,
                )
                Text(
                    text = dayNum,
                    fontFamily = SpaceGroteskFamily,
                    fontSize = 15.sp,
                    lineHeight = 16.sp,
                    fontWeight = FontWeight.Bold,
                    color = IndustrialColors.TextPrimary,
                )
            }
            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(1.dp),
            ) {
                Text(
                    text = when {
                        shownEvent != null -> shownEvent.title
                        preview.completedTodayCount > 0 -> "Livre resto do dia"
                        else -> "Sem eventos"
                    },
                    style = IndustrialTypography.titleMd.copy(fontSize = 12.5.sp),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                Text(
                    text = when {
                        shownEvent == null && preview.completedTodayCount > 0 -> "${preview.completedTodayCount} concluído(s) hoje"
                        shownEvent == null -> "Agenda livre"
                        isTomorrow -> "Amanhã · ${if (shownEvent.isAllDay) "Dia todo" else TimeFormatters.formatClock(shownEvent.startTimeMs)}"
                        countdown != null -> countdown.first
                        shownEvent.isAllDay -> "Dia todo"
                        else -> "${TimeFormatters.formatClock(shownEvent.startTimeMs)} – ${TimeFormatters.formatClock(shownEvent.endTimeMs)}"
                    },
                    fontFamily = SpaceMonoFamily,
                    fontSize = 9.5.sp,
                    color = when {
                        countdown?.second == true -> IndustrialColors.Orange
                        isTomorrow -> IndustrialColors.Blue
                        else -> IndustrialColors.TextMuted
                    },
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }
    }
}

@Composable
private fun IndustrialAgendaModalDialog(
    events: List<CalendarEvent>,
    nowMs: Long,
    onOpenCalendar: () -> Unit,
    onDismiss: () -> Unit,
) {
    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false),
    ) {
        Surface(
            shape = RoundedCornerShape(18.dp),
            color = IndustrialColors.Surface,
            border = BorderStroke(1.dp, IndustrialColors.SurfaceBorder),
            modifier = Modifier
                .fillMaxWidth(0.76f)
                .widthIn(max = 520.dp)
                .heightIn(max = 330.dp),
        ) {
            Column(
                modifier = Modifier.padding(10.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                    Text(
                        text = "AGENDA",
                        fontFamily = SpaceMonoFamily,
                        fontSize = 11.sp,
                        fontWeight = FontWeight.Bold,
                        letterSpacing = 0.8.sp,
                        color = IndustrialColors.Orange,
                        modifier = Modifier.padding(start = 4.dp),
                    )
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        Box(
                            modifier = Modifier
                                .clip(RoundedCornerShape(999.dp))
                                .background(IndustrialColors.PillBg)
                                .border(BorderStroke(1.dp, IndustrialColors.ScreenBorder), RoundedCornerShape(999.dp))
                                .clickable(onClick = onOpenCalendar)
                                .padding(horizontal = 10.dp, vertical = 4.dp),
                        ) {
                            Text(
                                text = "ABRIR APP",
                                fontFamily = SpaceMonoFamily,
                                fontSize = 9.5.sp,
                                fontWeight = FontWeight.Bold,
                                color = IndustrialColors.Blue,
                            )
                        }
                        IconButton(
                            onClick = onDismiss,
                            modifier = Modifier.size(26.dp),
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Close,
                                contentDescription = "Fechar",
                                tint = IndustrialColors.TextMuted,
                                modifier = Modifier.size(16.dp),
                            )
                        }
                    }
                }
                IndustrialAgendaCard(
                    events = events,
                    nowMs = nowMs,
                    onClick = onOpenCalendar,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(255.dp),
                )
            }
        }
    }
}
