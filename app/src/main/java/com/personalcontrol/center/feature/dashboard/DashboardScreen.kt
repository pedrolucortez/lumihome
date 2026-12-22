package com.personalcontrol.center.feature.dashboard

import android.app.Activity
import android.content.Context
import android.content.Intent
import android.net.ConnectivityManager
import android.net.NetworkCapabilities
import android.net.Uri
import android.os.BatteryManager
import android.provider.CalendarContract
import android.speech.RecognizerIntent
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.togetherWith
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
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
import androidx.compose.material.icons.rounded.AcUnit
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Battery5Bar
import androidx.compose.material.icons.rounded.BatteryChargingFull
import androidx.compose.material.icons.rounded.Brightness6
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Checklist
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Cloud
import androidx.compose.material.icons.rounded.EditNote
import androidx.compose.material.icons.rounded.ExpandLess
import androidx.compose.material.icons.rounded.ExpandMore
import androidx.compose.material.icons.rounded.FilterDrama
import androidx.compose.material.icons.rounded.Grain
import androidx.compose.material.icons.rounded.Mail
import androidx.compose.material.icons.rounded.Mic
import androidx.compose.material.icons.rounded.NightsStay
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Schedule
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material.icons.rounded.SkipNext
import androidx.compose.material.icons.rounded.SkipPrevious
import androidx.compose.material.icons.rounded.Thunderstorm
import androidx.compose.material.icons.rounded.Timer
import androidx.compose.material.icons.rounded.Videocam
import androidx.compose.material.icons.rounded.WbCloudy
import androidx.compose.material.icons.rounded.WbSunny
import androidx.compose.material.icons.rounded.Wifi
import androidx.compose.material.icons.rounded.WifiOff
import androidx.compose.material.icons.rounded.WorkOutline
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.foundation.layout.widthIn
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.compose.ui.window.Popup
import androidx.compose.ui.window.PopupProperties
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import coil3.compose.AsyncImage
import com.personalcontrol.center.R
import com.personalcontrol.center.core.common.ChatGptAppLauncher
import com.personalcontrol.center.core.common.MetaAiAppLauncher
import com.personalcontrol.center.core.common.PomodoroPreset
import com.personalcontrol.center.core.common.PomodoroState
import com.personalcontrol.center.core.common.ServiceType
import com.personalcontrol.center.core.common.TimeFormatters
import com.personalcontrol.center.core.common.WorkSchedule
import com.personalcontrol.center.core.synchronization.SyncState
import com.personalcontrol.center.core.datastore.AppThemeStyle
import com.personalcontrol.center.core.datastore.BrightnessMode
import com.personalcontrol.center.core.datastore.UserPreferences
import com.personalcontrol.center.core.design.AiAuraTheme
import com.personalcontrol.center.core.design.AiCenterModalDialog
import com.personalcontrol.center.core.design.InstalledAppIcon
import com.personalcontrol.center.core.design.LocalAppThemeStyle
import com.personalcontrol.center.core.design.MetaAiRingIcon
import com.personalcontrol.center.core.design.StandByColors
import com.personalcontrol.center.core.design.StandByTypography
import com.personalcontrol.center.core.design.TripleConcentricActivityRings
import com.personalcontrol.center.core.design.extractAlbumAccentColor
import com.personalcontrol.center.domain.model.CalendarEvent
import com.personalcontrol.center.domain.model.CodexDataSource
import com.personalcontrol.center.domain.model.CodexUsageSummary
import com.personalcontrol.center.domain.model.RedmineIssue
import com.personalcontrol.center.domain.model.RedmineTimeActivity
import com.personalcontrol.center.domain.model.Reminder
import com.personalcontrol.center.domain.model.ReminderPriority
import com.personalcontrol.center.domain.model.ServiceSyncStatus
import com.personalcontrol.center.domain.model.SpotifyPlayback
import com.personalcontrol.center.feature.redmine.RedmineActivityChipsRow
import com.personalcontrol.center.feature.reminders.ConfirmDeleteReminderDialog
import com.personalcontrol.center.feature.reminders.SwipeToDeleteReminderContainer
import com.personalcontrol.center.feature.reminders.buildVoiceReminderIntent
import com.personalcontrol.center.integrations.gmail.GmailAlertSnapshot
import com.personalcontrol.center.integrations.redmine.RedmineSprintResolver
import com.personalcontrol.center.integrations.weather.WeatherConditionKind
import com.personalcontrol.center.integrations.weather.WeatherSnapshot
import kotlinx.coroutines.delay
import java.io.File
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.time.ZoneOffset
import java.time.format.TextStyle
import java.util.Locale

private object ClassicPalette {
    val Bg = Color(0xFF000000)
    val Card = Color(0xFF14161B)
    val CardBorder = Color(0xFF272930)
    val Tile = Color(0xFF1E2027)
    val TileBorder = Color(0xFF2D3038)
    val Track = Color(0xFF2A2D35)
    val TextPrimary = Color(0xFFF5F5F7)
    val TextSecondary = Color(0xFF9A9CA6)
    val TextTopMeta = Color(0xFFC8CAD0)
    val Green = Color(0xFF5BD15F)
    val Blue = Color(0xFF5CC8FF)
    val Coral = Color(0xFFF05264)
    val Red = Color(0xFFF05252)
    val Amber = Color(0xFFF59E0B)
    val GmailRed = Color(0xFFEA4335)
    val RingMuted = Color(0xFF52555E)
}

internal fun findTodaysPasswordReminder(reminders: List<Reminder>, nowMs: Long): Reminder? {
    val zone = ZoneId.systemDefault()
    val today = Instant.ofEpochMilli(nowMs).atZone(zone).toLocalDate()
    return reminders.asSequence()
        .filter { it.remoteId != null }
        .filter { it.category.equals("senha", ignoreCase = true) }
        .filter { !it.isCompleted }
        .filter { Instant.ofEpochMilli(it.dueDateMs ?: it.createdAt).atZone(zone).toLocalDate() == today }
        .maxByOrNull { it.createdAt }
}

internal fun filterEventsForDate(
    events: List<CalendarEvent>,
    date: LocalDate,
): List<CalendarEvent> {
    val zone = ZoneId.systemDefault()
    val dayStartMs = date.atStartOfDay(zone).toInstant().toEpochMilli()
    val dayEndMs = date.plusDays(1).atStartOfDay(zone).toInstant().toEpochMilli()
    return events.filter { event ->
        if (event.isAllDay) {
            val startDate = Instant.ofEpochMilli(event.startTimeMs).atZone(ZoneOffset.UTC).toLocalDate()
            val endDateInclusive = Instant.ofEpochMilli((event.endTimeMs - 1L).coerceAtLeast(event.startTimeMs))
                .atZone(ZoneOffset.UTC)
                .toLocalDate()
            !date.isBefore(startDate) && !date.isAfter(endDateInclusive)
        } else {
            event.startTimeMs < dayEndMs && event.endTimeMs > dayStartMs
        }
    }
}

internal fun formatWeekdayUpper(date: LocalDate): String =
    date.dayOfWeek
        .getDisplayName(TextStyle.FULL, Locale.forLanguageTag("pt-BR"))
        .substringBefore("-feira")
        .uppercase()

internal fun weatherIconFor(kind: WeatherConditionKind): ImageVector = when (kind) {
    WeatherConditionKind.CLEAR_DAY -> Icons.Rounded.WbSunny
    WeatherConditionKind.CLEAR_NIGHT -> Icons.Rounded.NightsStay
    WeatherConditionKind.PARTLY_CLOUDY -> Icons.Rounded.WbCloudy
    WeatherConditionKind.CLOUDY -> Icons.Rounded.Cloud
    WeatherConditionKind.FOG -> Icons.Rounded.FilterDrama
    WeatherConditionKind.RAIN -> Icons.Rounded.Grain
    WeatherConditionKind.STORM -> Icons.Rounded.Thunderstorm
    WeatherConditionKind.SNOW -> Icons.Rounded.AcUnit
}

internal fun formatMeetingCountdown(event: CalendarEvent, nowMs: Long): Pair<String, Boolean>? {
    if (event.isAllDay) return null
    if (nowMs in event.startTimeMs..event.endTimeMs) return "AGORA" to true
    val diffMin = (event.startTimeMs - nowMs) / 60_000L
    if (diffMin in 0..60) {
        val label = if (diffMin <= 0) "AGORA" else "em ${diffMin}m"
        return label to (diffMin <= 15)
    }
    return null
}

internal fun openMeetingLink(context: Context, url: String) {
    runCatching {
        val intent = Intent(Intent.ACTION_VIEW, Uri.parse(url)).apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        context.startActivity(intent)
    }
}

internal fun formatTimerElapsed(startedMs: Long, nowMs: Long): String {
    val totalMin = ((nowMs - startedMs).coerceAtLeast(0L) / 60_000L).toInt()
    return if (totalMin >= 60) "${totalMin / 60}h%02dm".format(totalMin % 60) else "${totalMin}m"
}

internal fun findImminentMeeting(events: List<CalendarEvent>, nowMs: Long): CalendarEvent? =
    events
        .filter { !it.isAllDay && !it.meetingLink.isNullOrBlank() }
        .filter { (it.startTimeMs - nowMs) in -120_000L..300_000L }
        .minByOrNull { it.startTimeMs }

internal fun isNetworkAvailable(context: Context): Boolean = runCatching {
    val cm = context.getSystemService(Context.CONNECTIVITY_SERVICE) as ConnectivityManager
    val net = cm.activeNetwork ?: return@runCatching false
    val caps = cm.getNetworkCapabilities(net) ?: return@runCatching false
    caps.hasCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET)
}.getOrDefault(true)

internal fun hasAnySyncError(statuses: Map<ServiceType, ServiceSyncStatus>): Boolean =
    statuses.values.any { it.state == SyncState.ERROR }

@Composable
fun DashboardScreen(
    onOpenCodex: () -> Unit,
    onOpenSpotify: () -> Unit,
    onOpenMuse: () -> Unit,
    onOpenDot: () -> Unit,
    onOpenRedmine: (Int?) -> Unit,
    onOpenReminders: () -> Unit,
    onOpenWidgets: () -> Unit,
    onOpenSettings: () -> Unit,
    viewModel: DashboardViewModel = hiltViewModel(),
    extrasViewModel: StandByExtrasViewModel = hiltViewModel(),
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val extrasState by extrasViewModel.uiState.collectAsStateWithLifecycle()
    val scratchpadText by extrasViewModel.scratchpad.collectAsStateWithLifecycle()
    val context = LocalContext.current
    var activePage by rememberSaveable { mutableStateOf(StandByPage.DASHBOARD) }
    var showScratchpad by remember { mutableStateOf(false) }
    var showEndOfDay by remember { mutableStateOf(false) }
    var quickActionsRedmineIssue by remember { mutableStateOf<RedmineIssue?>(null) }
    var showClassicAgendaModal by remember { mutableStateOf(false) }

    var nowMs by remember { mutableLongStateOf(System.currentTimeMillis()) }
    LaunchedEffect(Unit) {
        while (true) {
            val msToNextMinute = (60_000L - (nowMs % 60_000L)).coerceAtLeast(1_000L)
            delay(msToNextMinute)
            nowMs = System.currentTimeMillis()
        }
    }

    LaunchedEffect(state.spotifyFeedbackMessage) {
        if (state.spotifyFeedbackMessage != null) {
            delay(2_800L)
            viewModel.clearSpotifyFeedback()
        }
    }
    LaunchedEffect(extrasState.feedback) {
        if (extrasState.feedback != null) {
            delay(2_800L)
            extrasViewModel.clearFeedback()
        }
    }
    val activeFeedback = state.spotifyFeedbackMessage ?: extrasState.feedback

    val isIndustrial = LocalAppThemeStyle.current == AppThemeStyle.INDUSTRIAL_OLED
    val hasSyncError = remember(state.snapshot.syncStatuses) { hasAnySyncError(state.snapshot.syncStatuses) }
    val isOnline = remember(nowMs / 30_000L) { isNetworkAvailable(context) }
    val batteryPctShared = remember(nowMs / 30_000L) { readClassicBatteryPercentage(context) }
    val todayEventsShared = remember(state.snapshot.calendarEvents, nowMs / 60_000L) {
        filterEventsForDate(state.snapshot.calendarEvents, LocalDate.now())
    }
    val tomorrowEvents = remember(state.snapshot.calendarEvents, nowMs / 60_000L) {
        filterEventsForDate(state.snapshot.calendarEvents, LocalDate.now().plusDays(1))
    }
    val isWorkTime = remember(nowMs / 60_000L, state.preferences.workStartHour, state.preferences.workEndHour) {
        WorkSchedule.isWorkTime(nowMs, state.preferences.workStartHour, state.preferences.workEndHour)
    }
    val showEndOfDayBanner = remember(
        nowMs / 60_000L,
        state.preferences.endOfDayHour,
        state.preferences.endOfDayMinute,
        state.preferences.endOfDayDismissedDate,
    ) {
        WorkSchedule.isEndOfDayWindow(
            nowMs,
            state.preferences.endOfDayHour,
            state.preferences.endOfDayMinute,
        ) && state.preferences.endOfDayDismissedDate != LocalDate.now().toString()
    }
    val activeTimerIssue = remember(state.activeRedmineTimerIssueId, state.snapshot.redmineIssues) {
        state.activeRedmineTimerIssueId?.let { id -> state.snapshot.redmineIssues.firstOrNull { it.id == id } }
    }

    AnimatedContent(
        targetState = activePage,
        transitionSpec = {
            val forward = targetState.ordinal >= initialState.ordinal
            (slideInHorizontally(tween(260)) { if (forward) it else -it } + fadeIn(tween(220))) togetherWith
                (slideOutHorizontally(tween(260)) { if (forward) -it else it } + fadeOut(tween(180)))
        },
        label = "standByPageTransition",
        modifier = Modifier.fillMaxSize(),
    ) { page ->
    when (page) {
        StandByPage.PLAYER -> FullscreenPlayerPage(
            playback = state.snapshot.spotify,
            nowMs = nowMs,
            batteryPct = batteryPctShared,
            isCharging = state.isCharging,
            isOnline = isOnline,
            isIndustrial = isIndustrial,
            onSelectPage = { activePage = it },
            onSpotifyControl = viewModel::onSpotifyControlRequested,
            onOpenSpotifyApp = viewModel::openSpotifyApp,
        )
        StandByPage.FOCUS -> FullscreenFocusPage(
            nowMs = nowMs,
            batteryPct = batteryPctShared,
            isCharging = state.isCharging,
            isWorkTime = isWorkTime,
            isIndustrial = isIndustrial,
            weather = state.weather,
            pomodoro = state.pomodoro,
            activeRedmineTimerIssue = activeTimerIssue,
            activeRedmineTimerStartedMs = state.activeRedmineTimerStartedMs,
            todayEvents = todayEventsShared,
            onSelectPage = { activePage = it },
            onTogglePomodoro = viewModel::togglePomodoro,
            onSelectPomodoroPreset = viewModel::selectPomodoroPreset,
            onResetPomodoro = viewModel::resetPomodoro,
            onClearPomodoroLinkedIssue = viewModel::clearPomodoroLinkedIssue,
            onStopAndLogRedmineTimer = viewModel::toggleRedmineTimer,
        )
        StandByPage.DASHBOARD -> {
    if (isIndustrial) {
        IndustrialDashboardContent(
            state = state,
            nowMs = nowMs,
            isOnline = isOnline,
            hasSyncError = hasSyncError,
            onOpenSettings = onOpenSettings,
            onOpenCodex = onOpenCodex,
            onOpenSpotifyApp = viewModel::openSpotifyApp,
            onOpenCalendar = { openCalendarApp(context) },
            onOpenMuse = onOpenMuse,
            onOpenRedmine = onOpenRedmine,
            onOpenReminders = onOpenReminders,
            onToggleReminder = viewModel::toggleReminder,
            onDeleteReminder = viewModel::deleteReminder,
            onOpenAddReminder = viewModel::openQuickAddReminder,
            onAddVoiceReminder = viewModel::addVoiceReminder,
            onSpotifyControl = viewModel::onSpotifyControlRequested,
            onMarkGmailSeen = viewModel::markGmailSeen,
            onMarkGmailItemRead = viewModel::markGmailItemRead,
            onArchiveGmailItem = viewModel::archiveGmailItem,
            onClearAllGmail = viewModel::clearAllGmailNotifications,
            onOpenGmailApp = viewModel::openGmailApp,
            onRefreshWeather = viewModel::refreshWeather,
            onTogglePomodoro = viewModel::togglePomodoro,
            onSelectPomodoroPreset = viewModel::selectPomodoroPreset,
            onResetPomodoro = viewModel::resetPomodoro,
            onClearPomodoroLinkedIssue = viewModel::clearPomodoroLinkedIssue,
            onOpenRedmineQuickLog = viewModel::openRedmineQuickLog,
            onLongPressRedmineIssue = { quickActionsRedmineIssue = it },
            onSetBrightnessMode = viewModel::setBrightnessMode,
            onSetManualBrightness = viewModel::setManualBrightness,
            activePage = activePage,
            onSelectPage = { activePage = it },
            hasScratchpadText = scratchpadText.isNotBlank(),
            showEndOfDayBanner = showEndOfDayBanner,
            activeFeedback = activeFeedback,
            isWorkTime = isWorkTime,
            onOpenScratchpad = { showScratchpad = true },
            onOpenEndOfDay = { showEndOfDay = true },
            onDismissEndOfDayForToday = extrasViewModel::dismissEndOfDayForToday,
        )
    } else {

    val batteryPct = remember(nowMs / 30_000L) { readClassicBatteryPercentage(context) }
    var dismissedMeetingId by remember { mutableStateOf<String?>(null) }
    val imminentMeeting = remember(state.snapshot.calendarEvents, nowMs) {
        findImminentMeeting(state.snapshot.calendarEvents, nowMs)
    }
    val todayEvents = remember(state.snapshot.calendarEvents, nowMs / 60_000L) {
        filterEventsForDate(state.snapshot.calendarEvents, LocalDate.now())
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(ClassicPalette.Bg),
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        ClassicTopBar(
            nowMs = nowMs,
            batteryPct = batteryPct,
            isCharging = state.isCharging,
            isOnline = isOnline,
            hasSyncError = hasSyncError,
            preferences = state.preferences,
            codexSummary = state.snapshot.codex,
            gmailAlerts = state.gmailAlerts,
            weather = state.weather,
            pomodoro = state.pomodoro,
            todayEvents = todayEvents,
            redmineIssues = state.snapshot.redmineIssues,
            reminders = state.snapshot.reminders,
            onRefreshWeather = viewModel::refreshWeather,
            onTogglePomodoro = viewModel::togglePomodoro,
            onSelectPomodoroPreset = viewModel::selectPomodoroPreset,
            onResetPomodoro = viewModel::resetPomodoro,
            onClearPomodoroLinkedIssue = viewModel::clearPomodoroLinkedIssue,
            onSetBrightnessMode = viewModel::setBrightnessMode,
            onSetManualBrightness = viewModel::setManualBrightness,
            onMarkGmailSeen = viewModel::markGmailSeen,
            onMarkGmailItemRead = viewModel::markGmailItemRead,
            onArchiveGmailItem = viewModel::archiveGmailItem,
            onClearAllGmail = viewModel::clearAllGmailNotifications,
            onOpenGmailApp = viewModel::openGmailApp,
            onOpenCodex = onOpenCodex,
            onRefresh = viewModel::refreshAll,
            onOpenSettings = onOpenSettings,
            activePage = activePage,
            onSelectPage = { activePage = it },
            isWorkTime = isWorkTime,
            hasScratchpadText = scratchpadText.isNotBlank(),
            highlightEndOfDay = showEndOfDayBanner,
            onOpenScratchpad = { showScratchpad = true },
            onOpenEndOfDay = { showEndOfDay = true },
        )

        AnimatedVisibility(visible = showEndOfDayBanner) {
            EndOfDayPromptBanner(
                loggedTodayHours = state.snapshot.redmineLoggedTodayHours,
                dailyHoursGoal = state.snapshot.redmineDailyHoursGoal,
                isIndustrial = false,
                onOpenChecklist = { showEndOfDay = true },
                onDismissForToday = extrasViewModel::dismissEndOfDayForToday,
            )
        }

        AnimatedVisibility(visible = imminentMeeting != null && imminentMeeting.id != dismissedMeetingId) {
            imminentMeeting?.let { meeting ->
                ImminentMeetingBanner(
                    event = meeting,
                    nowMs = nowMs,
                    isIndustrial = false,
                    onJoin = { meeting.meetingLink?.let { openMeetingLink(context, it) } },
                    onDismiss = { dismissedMeetingId = meeting.id },
                )
            }
        }

        AnimatedVisibility(visible = activeFeedback != null) {
            Surface(
                shape = RoundedCornerShape(10.dp),
                color = ClassicPalette.Green.copy(alpha = 0.14f),
                border = BorderStroke(0.6.dp, ClassicPalette.Green.copy(alpha = 0.35f)),
                modifier = Modifier.fillMaxWidth(),
            ) {
                Text(
                    text = activeFeedback.orEmpty(),
                    style = StandByTypography.labelMedium,
                    color = ClassicPalette.TextPrimary,
                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
                )
            }
        }

        // Top row: Spotify (2f) + Compact Agenda (1f) at identical 72.dp height
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(10.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            ClassicCompactSpotifyCard(
                playback = state.snapshot.spotify,
                nowMs = nowMs,
                onControl = viewModel::onSpotifyControlRequested,
                onOpenSpotifyApp = viewModel::openSpotifyApp,
                modifier = Modifier
                    .weight(2f)
                    .height(72.dp),
            )
            val passwordReminder = remember(state.snapshot.reminders, nowMs / 60_000L) {
                findTodaysPasswordReminder(state.snapshot.reminders, nowMs)
            }
            Column(
                modifier = Modifier
                    .weight(1f)
                    .height(72.dp)
                    .clip(RoundedCornerShape(14.dp))
                    .background(ClassicPalette.Tile)
                    .border(1.dp, ClassicPalette.TileBorder, RoundedCornerShape(14.dp))
                    .padding(10.dp),
                verticalArrangement = Arrangement.Center,
            ) {
                Text(
                    text = "SENHA",
                    fontFamily = SpaceMonoFamily,
                    fontSize = 10.sp,
                    color = ClassicPalette.TextSecondary,
                )
                Text(
                    text = passwordReminder?.title ?: "Sem senha",
                    fontFamily = SpaceMonoFamily,
                    fontSize = 14.sp,
                    fontWeight = FontWeight.Bold,
                    color = ClassicPalette.TextPrimary,
                )
            }
            ClassicCompactAgendaCard(
                events = state.snapshot.calendarEvents,
                nowMs = nowMs,
                onClick = { showClassicAgendaModal = true },
                onLongClick = { openCalendarApp(context) },
                modifier = Modifier
                    .weight(1f)
                    .height(72.dp),
            )
        }

        // Bottom row: Expanded Redmine (2f) + Lembretes (1f)
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .weight(1f),
            horizontalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            ClassicRedmineCard(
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
                onLongPressIssue = { quickActionsRedmineIssue = it },
                onQuickLogClick = viewModel::openRedmineQuickLog,
                modifier = Modifier
                    .weight(2f)
                    .fillMaxHeight(),
            )
            ClassicRemindersCard(
                reminders = state.snapshot.reminders,
                onCardClick = onOpenReminders,
                onToggle = viewModel::toggleReminder,
                onDelete = viewModel::deleteReminder,
                onAddClick = viewModel::openQuickAddReminder,
                onAddVoiceReminder = viewModel::addVoiceReminder,
                modifier = Modifier
                    .weight(1f)
                    .fillMaxHeight(),
            )
        }
    }

    }
        }
    }
    }

    if (state.showQuickAddReminder) {
        QuickAddReminderDialog(
            onDismiss = viewModel::closeQuickAddReminder,
            onConfirm = viewModel::addReminder,
        )
    }
    state.quickLogRedmineIssue?.let { issue ->
        RedmineQuickLogDialog(
            issue = issue,
            activities = state.redmineActivities,
            isTimerRunning = state.activeRedmineTimerIssueId == issue.id,
            timerStartedMs = state.activeRedmineTimerStartedMs,
            nowMs = nowMs,
            onDismiss = viewModel::closeRedmineQuickLog,
            onToggleTimer = { viewModel.toggleRedmineTimer(issue) },
            onStartPomodoroFocus = { viewModel.startPomodoroForRedmineIssue(issue) },
            onQuickLog = { hours, activityId -> viewModel.logRedmineHours(issue.id, hours, activityId = activityId) },
        )
    }
    if (state.pomodoro.justFinished && state.pomodoro.linkedIssueId != null && state.pomodoro.completedHoursToLog != null) {
        PomodoroRedmineCompleteDialog(
            pomodoro = state.pomodoro,
            onConfirmLog = viewModel::confirmPomodoroLogHours,
            onDismiss = viewModel::dismissPomodoroFinished,
        )
    }
    quickActionsRedmineIssue?.let { issue ->
        RedmineTaskQuickActionsDialog(
            issue = issue,
            isIndustrial = isIndustrial,
            onMoveToInProgress = { viewModel.quickChangeRedmineStatus(issue, listOf("andamento", "progress")) },
            onMarkResolved = { viewModel.quickChangeRedmineStatus(issue, listOf("resolvid", "conclu", "fechad", "closed", "done")) },
            onStartPomodoro = { viewModel.startPomodoroForRedmineIssue(issue) },
            onOpenQuickLog = { viewModel.openRedmineQuickLog(issue) },
            onOpenDetail = { onOpenRedmine(issue.id) },
            onDismiss = { quickActionsRedmineIssue = null },
        )
    }
    if (showClassicAgendaModal) {
        ClassicAgendaModalDialog(
            events = state.snapshot.calendarEvents,
            nowMs = nowMs,
            onOpenCalendar = {
                showClassicAgendaModal = false
                openCalendarApp(context)
            },
            onDismiss = { showClassicAgendaModal = false },
        )
    }
    if (showScratchpad) {
        ScratchpadModalDialog(
            text = scratchpadText,
            isIndustrial = isIndustrial,
            hasRedmineIssues = state.snapshot.redmineIssues.isNotEmpty(),
            onTextChange = extrasViewModel::updateScratchpad,
            onAppendVoice = extrasViewModel::appendScratchpad,
            onClear = extrasViewModel::clearScratchpad,
            onConvertToReminder = extrasViewModel::scratchpadToReminder,
            onConvertToRedmine = { extrasViewModel.scratchpadToRedmine(state.snapshot.redmineIssues) },
            onDismiss = { showScratchpad = false },
        )
    }
    if (showEndOfDay) {
        EndOfDayChecklistDialog(
            redmineIssues = state.snapshot.redmineIssues,
            loggedTodayHours = state.snapshot.redmineLoggedTodayHours,
            dailyHoursGoal = state.snapshot.redmineDailyHoursGoal,
            reminders = state.snapshot.reminders,
            tomorrowEvents = tomorrowEvents,
            isIndustrial = isIndustrial,
            onQuickLogRemaining = { issueId, hours ->
                viewModel.logRedmineHours(issueId, hours, "Fechamento do dia")
            },
            onOpenRedmine = { onOpenRedmine(null) },
            onOpenReminders = onOpenReminders,
            onDismissForToday = extrasViewModel::dismissEndOfDayForToday,
            onDismiss = { showEndOfDay = false },
        )
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun ClassicTopBar(
    nowMs: Long,
    batteryPct: Int,
    isCharging: Boolean,
    isOnline: Boolean,
    hasSyncError: Boolean,
    preferences: UserPreferences,
    codexSummary: CodexUsageSummary,
    gmailAlerts: GmailAlertSnapshot,
    weather: WeatherSnapshot?,
    pomodoro: PomodoroState,
    todayEvents: List<CalendarEvent>,
    redmineIssues: List<RedmineIssue>,
    reminders: List<Reminder>,
    onRefreshWeather: () -> Unit,
    onTogglePomodoro: () -> Unit,
    onSelectPomodoroPreset: (PomodoroPreset) -> Unit,
    onResetPomodoro: () -> Unit,
    onClearPomodoroLinkedIssue: () -> Unit,
    onSetBrightnessMode: (BrightnessMode) -> Unit,
    onSetManualBrightness: (Float) -> Unit,
    onMarkGmailSeen: () -> Unit,
    onMarkGmailItemRead: (String) -> Unit,
    onArchiveGmailItem: (String) -> Unit,
    onClearAllGmail: () -> Unit,
    onOpenGmailApp: () -> Unit,
    onOpenCodex: () -> Unit,
    onRefresh: () -> Unit,
    onOpenSettings: () -> Unit,
    activePage: StandByPage,
    onSelectPage: (StandByPage) -> Unit,
    isWorkTime: Boolean,
    hasScratchpadText: Boolean,
    highlightEndOfDay: Boolean,
    onOpenScratchpad: () -> Unit,
    onOpenEndOfDay: () -> Unit,
) {
    val context = LocalContext.current
    val haptics = LocalHapticFeedback.current
    var showCodexMenu by remember { mutableStateOf(false) }
    var showGmailMenu by remember { mutableStateOf(false) }
    var showWeatherMenu by remember { mutableStateOf(false) }
    var showPomodoroMenu by remember { mutableStateOf(false) }
    var showBrightnessMenu by remember { mutableStateOf(false) }
    var showChatGptMenu by remember { mutableStateOf(false) }
    var showMuseMenu by remember { mutableStateOf(false) }
    val density = LocalDensity.current
    val popupOffsetY = remember(density) { with(density) { 36.dp.roundToPx() } }
    val isCodexConnected = codexSummary.source != CodexDataSource.UNAVAILABLE
    val codexTokenProgress = if (codexSummary.dailyTokenGoal > 0L) {
        (codexSummary.dailyTokensUsed.toFloat() / codexSummary.dailyTokenGoal.toFloat()).coerceIn(0f, 1f)
    } else {
        0f
    }

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .height(34.dp)
            .padding(horizontal = 2.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween,
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            Box {
                Text(
                    text = TimeFormatters.formatClock(nowMs),
                    fontSize = 22.sp,
                    fontWeight = FontWeight.Bold,
                    color = ClassicPalette.TextPrimary,
                    style = StandByTypography.titleMedium.copy(fontFeatureSettings = "tnum"),
                    modifier = Modifier
                        .clip(RoundedCornerShape(8.dp))
                        .clickable {
                            haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                            showCodexMenu = false
                            showGmailMenu = false
                            showWeatherMenu = false
                            showPomodoroMenu = false
                            showBrightnessMenu = !showBrightnessMenu
                        }
                        .padding(horizontal = 3.dp, vertical = 1.dp),
                )
                if (showBrightnessMenu) {
                    Popup(
                        alignment = Alignment.TopStart,
                        offset = IntOffset(0, popupOffsetY),
                        onDismissRequest = { showBrightnessMenu = false },
                        properties = PopupProperties(focusable = true),
                    ) {
                        QuickBrightnessPopupCard(
                            preferences = preferences,
                            onSelectMode = onSetBrightnessMode,
                            onManualChange = onSetManualBrightness,
                            isIndustrial = false,
                            modifier = Modifier
                                .width(245.dp)
                                .shadow(12.dp, RoundedCornerShape(18.dp)),
                        )
                    }
                }
            }
            Text(
                text = TimeFormatters.formatShortDate(nowMs),
                fontSize = 11.5.sp,
                color = ClassicPalette.TextSecondary,
            )
            if (preferences.autoWorkNightModeEnabled) {
                Icon(
                    imageVector = if (isWorkTime) Icons.Rounded.WorkOutline else Icons.Rounded.NightsStay,
                    contentDescription = if (isWorkTime) "Modo Trabalho" else "Modo Noite",
                    tint = if (isWorkTime) ClassicPalette.Green else ClassicPalette.Blue,
                    modifier = Modifier.size(13.dp),
                )
            }
            if (weather != null) {
                Box {
                    Row(
                        modifier = Modifier
                            .clip(RoundedCornerShape(999.dp))
                            .background(ClassicPalette.Tile)
                            .border(
                                BorderStroke(1.dp, if (showWeatherMenu) ClassicPalette.Blue else ClassicPalette.TileBorder),
                                RoundedCornerShape(999.dp),
                            )
                            .clickable {
                                showCodexMenu = false
                                showGmailMenu = false
                                showPomodoroMenu = false
                                showBrightnessMenu = false
                                showChatGptMenu = false
                                showMuseMenu = false
                                showWeatherMenu = !showWeatherMenu
                            }
                            .padding(horizontal = 8.dp, vertical = 3.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(4.dp),
                    ) {
                        Icon(
                            imageVector = weatherIconFor(weather.conditionKind),
                            contentDescription = weather.conditionLabel,
                            tint = ClassicPalette.Amber,
                            modifier = Modifier.size(13.dp),
                        )
                        Text(
                            text = "${weather.tempC}°",
                            fontSize = 11.5.sp,
                            fontWeight = FontWeight.Medium,
                            color = ClassicPalette.TextPrimary,
                            style = StandByTypography.labelMedium.copy(fontFeatureSettings = "tnum"),
                        )
                    }
                    if (showWeatherMenu) {
                        Popup(
                            alignment = Alignment.TopStart,
                            offset = IntOffset(0, popupOffsetY),
                            onDismissRequest = { showWeatherMenu = false },
                            properties = PopupProperties(focusable = true),
                        ) {
                            ClassicWeatherPopupCard(
                                weather = weather,
                                onRefresh = {
                                    onRefreshWeather()
                                    showWeatherMenu = false
                                },
                                modifier = Modifier
                                    .width(230.dp)
                                    .shadow(12.dp, RoundedCornerShape(18.dp)),
                            )
                        }
                    }
                }
            }
        }

        StandByPageSwitcherPill(
            activePage = activePage,
            isIndustrial = false,
            onSelectPage = onSelectPage,
        )

        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(4.dp),
        ) {
            Icon(
                imageVector = if (isOnline) Icons.Rounded.Wifi else Icons.Rounded.WifiOff,
                contentDescription = if (isOnline) "Wi-Fi conectado" else "Sem conexão",
                tint = if (isOnline) ClassicPalette.TextTopMeta else ClassicPalette.Red,
                modifier = Modifier.size(15.dp),
            )
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(3.dp),
            ) {
                Icon(
                    imageVector = if (isCharging) Icons.Rounded.BatteryChargingFull else Icons.Rounded.Battery5Bar,
                    contentDescription = if (isCharging) "Carregando" else "Bateria",
                    tint = when {
                        isCharging -> ClassicPalette.Green
                        batteryPct in 1..20 -> ClassicPalette.Red
                        else -> ClassicPalette.TextTopMeta
                    },
                    modifier = Modifier.size(14.dp),
                )
            }
            // Quick Scratchpad / Post-it button
            Box {
                Box(
                    modifier = Modifier
                        .size(26.dp)
                        .clip(CircleShape)
                        .background(ClassicPalette.Tile)
                        .border(BorderStroke(1.dp, ClassicPalette.TileBorder), CircleShape)
                        .clickable {
                            haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                            onOpenScratchpad()
                        },
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(
                        imageVector = Icons.Rounded.EditNote,
                        contentDescription = "Post-it",
                        tint = if (hasScratchpadText) ClassicPalette.Amber else ClassicPalette.TextTopMeta,
                        modifier = Modifier.size(15.dp),
                    )
                }
                if (hasScratchpadText) {
                    Box(
                        modifier = Modifier
                            .align(Alignment.TopEnd)
                            .size(6.dp)
                            .clip(CircleShape)
                            .background(ClassicPalette.Amber),
                    )
                }
            }
            // End-of-day checklist button
            Box(
                modifier = Modifier
                    .size(26.dp)
                    .clip(CircleShape)
                    .background(if (highlightEndOfDay) ClassicPalette.Amber.copy(alpha = 0.16f) else ClassicPalette.Tile)
                    .border(
                        BorderStroke(1.dp, if (highlightEndOfDay) ClassicPalette.Amber else ClassicPalette.TileBorder),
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
                    tint = if (highlightEndOfDay) ClassicPalette.Amber else ClassicPalette.TextTopMeta,
                    modifier = Modifier.size(14.dp),
                )
            }
            // ChatGPT quick button (official OpenAI icon + centered modal)
            Box(
                modifier = Modifier
                    .size(28.dp)
                    .clip(CircleShape)
                    .background(ClassicPalette.Tile)
                    .border(
                        BorderStroke(
                            1.dp,
                            if (showChatGptMenu) Color(0xFF10A37F) else ClassicPalette.TileBorder,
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
                    tint = if (showChatGptMenu) Color(0xFF10A37F) else ClassicPalette.TextPrimary,
                    modifier = Modifier.size(16.dp),
                )
            }
            if (showChatGptMenu) {
                ClassicChatGptModalDialog(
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
                        ChatGptAppLauncher.sendPrompt(
                            context,
                            ChatGptAppLauncher.buildDailySummaryPrompt(
                                events = todayEvents,
                                issues = redmineIssues,
                                reminders = reminders,
                                weather = weather,
                                gmail = gmailAlerts,
                            ),
                        )
                    },
                    onPrioritizeSprint = {
                        showChatGptMenu = false
                        ChatGptAppLauncher.sendPrompt(
                            context,
                            ChatGptAppLauncher.buildSprintPriorityPrompt(redmineIssues),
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
            // Muse quick button (real installed com.facebook.aura icon + centered modal)
            Box(
                modifier = Modifier
                    .size(28.dp)
                    .clip(CircleShape)
                    .background(ClassicPalette.Tile)
                    .border(
                        BorderStroke(
                            1.dp,
                            if (showMuseMenu) AiAuraTheme.META_AI.accent else ClassicPalette.TileBorder,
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
                ClassicMuseModalDialog(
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
                        MetaAiAppLauncher.sendPrompt(
                            context,
                            ChatGptAppLauncher.buildDailySummaryPrompt(
                                events = todayEvents,
                                issues = redmineIssues,
                                reminders = reminders,
                                weather = weather,
                                gmail = gmailAlerts,
                            ),
                        )
                    },
                    onPrioritizeSprint = {
                        showMuseMenu = false
                        MetaAiAppLauncher.sendPrompt(
                            context,
                            ChatGptAppLauncher.buildSprintPriorityPrompt(redmineIssues),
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
                            .background(ClassicPalette.Green.copy(alpha = 0.16f))
                            .border(BorderStroke(1.dp, ClassicPalette.Green), RoundedCornerShape(999.dp))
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
                            tint = ClassicPalette.Green,
                            modifier = Modifier.size(13.dp),
                        )
                        Text(
                            text = pomodoro.formatRemaining(),
                            fontSize = 10.5.sp,
                            fontWeight = FontWeight.Bold,
                            color = ClassicPalette.Green,
                            style = StandByTypography.labelMedium.copy(fontFeatureSettings = "tnum"),
                        )
                    }
                } else {
                    Box(
                        modifier = Modifier
                            .size(28.dp)
                            .clip(CircleShape)
                            .background(ClassicPalette.Tile)
                            .border(
                                BorderStroke(1.dp, if (showPomodoroMenu) ClassicPalette.Green else ClassicPalette.TileBorder),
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
                            tint = ClassicPalette.TextTopMeta,
                            modifier = Modifier.size(15.dp),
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
                        ClassicPomodoroPopupCard(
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
                                .shadow(12.dp, RoundedCornerShape(18.dp)),
                        )
                    }
                }
            }
            Box {
                Box(
                    modifier = Modifier
                        .size(28.dp)
                        .clip(CircleShape)
                        .background(ClassicPalette.Tile)
                        .border(
                            BorderStroke(
                                1.dp,
                                ClassicPalette.TileBorder,
                            ),
                            CircleShape,
                        )
                        .combinedClickable(
                            onClick = {
                                showCodexMenu = false
                                showWeatherMenu = false
                                showPomodoroMenu = false
                                showChatGptMenu = false
                                showMuseMenu = false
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
                        tint = ClassicPalette.TextTopMeta,
                        modifier = Modifier.size(15.dp),
                    )
                }
                if (showGmailMenu) {
                    Popup(
                        alignment = Alignment.TopEnd,
                        offset = IntOffset(0, popupOffsetY),
                        onDismissRequest = { showGmailMenu = false },
                        properties = PopupProperties(focusable = true),
                    ) {
                        ClassicGmailPopupCard(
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
                                .shadow(12.dp, RoundedCornerShape(20.dp)),
                        )
                    }
                }
            }
            Box {
                Box(
                    modifier = Modifier
                        .size(28.dp)
                        .clip(CircleShape)
                        .background(ClassicPalette.Tile)
                        .border(
                            BorderStroke(
                                1.dp,
                                if (showCodexMenu) ClassicPalette.Green else ClassicPalette.TileBorder,
                            ),
                            CircleShape,
                        )
                        .clickable {
                            showGmailMenu = false
                            showWeatherMenu = false
                            showPomodoroMenu = false
                            showChatGptMenu = false
                            showMuseMenu = false
                            showCodexMenu = !showCodexMenu
                        },
                    contentAlignment = Alignment.Center,
                ) {
                    TripleConcentricActivityRings(
                        outerProgress = if (isCodexConnected) codexSummary.dailyPercent.coerceAtLeast(0.28f) else 0.38f,
                        middleProgress = if (isCodexConnected) codexSummary.weeklyPercent.coerceAtLeast(0.24f) else 0.28f,
                        innerProgress = if (isCodexConnected) codexTokenProgress.coerceAtLeast(0.20f) else 0.20f,
                        outerColor = ClassicPalette.Green,
                        middleColor = ClassicPalette.Blue,
                        innerColor = ClassicPalette.Coral,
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
                        ClassicCodexCard(
                            summary = codexSummary,
                            onClick = {
                                showCodexMenu = false
                                onOpenCodex()
                            },
                            modifier = Modifier
                                .width(270.dp)
                                .height(155.dp)
                                .shadow(12.dp, RoundedCornerShape(20.dp)),
                        )
                    }
                }
            }
            Box {
                ClassicCircleIconButton(
                    icon = Icons.Rounded.Refresh,
                    contentDescription = "Atualizar",
                    onClick = {
                        haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                        onRefresh()
                    },
                )
                if (hasSyncError) {
                    Box(
                        modifier = Modifier
                            .align(Alignment.TopEnd)
                            .size(7.dp)
                            .clip(CircleShape)
                            .background(ClassicPalette.Amber)
                            .border(BorderStroke(1.dp, ClassicPalette.Bg), CircleShape),
                    )
                }
            }
            ClassicCircleIconButton(
                icon = Icons.Rounded.Settings,
                contentDescription = "Configurações",
                onClick = onOpenSettings,
            )
        }
    }
}

@Composable
private fun ClassicCircleIconButton(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    contentDescription: String,
    onClick: () -> Unit,
) {
    Box(
        modifier = Modifier
            .size(26.dp)
            .clip(CircleShape)
            .background(ClassicPalette.Tile)
            .border(BorderStroke(1.dp, ClassicPalette.TileBorder), CircleShape)
            .clickable(onClick = onClick),
        contentAlignment = Alignment.Center,
    ) {
        Icon(
            imageVector = icon,
            contentDescription = contentDescription,
            tint = ClassicPalette.TextPrimary,
            modifier = Modifier.size(15.dp),
        )
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun ClassicCard(
    modifier: Modifier = Modifier,
    onClick: (() -> Unit)? = null,
    onLongClick: (() -> Unit)? = null,
    contentPadding: Dp = 14.dp,
    content: @Composable ColumnScope.() -> Unit,
) {
    val shape = RoundedCornerShape(20.dp)
    Column(
        modifier = modifier
            .clip(shape)
            .background(ClassicPalette.Card)
            .border(BorderStroke(1.dp, ClassicPalette.CardBorder), shape)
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

/* 1. CODEX */
@Composable
private fun ClassicCodexCard(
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

    ClassicCard(modifier = modifier, onClick = onClick) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            Text(
                text = "Codex",
                fontSize = 15.sp,
                fontWeight = FontWeight.SemiBold,
                color = ClassicPalette.TextPrimary,
            )
            Box(
                modifier = Modifier
                    .size(8.dp)
                    .clip(CircleShape)
                    .background(if (isConnected) ClassicPalette.Green else ClassicPalette.RingMuted),
            )
        }

        Spacer(modifier = Modifier.weight(1f))

        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            TripleConcentricActivityRings(
                outerProgress = if (isConnected) summary.dailyPercent else 0.08f,
                middleProgress = if (isConnected) summary.weeklyPercent else 0.06f,
                innerProgress = if (isConnected) tokenProgress else 0.05f,
                outerColor = ClassicPalette.Green,
                middleColor = ClassicPalette.Blue,
                innerColor = ClassicPalette.Coral,
                strokeWidth = 6.dp,
                ringGap = 2.5.dp,
                modifier = Modifier.size(72.dp),
            )

            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(5.dp),
            ) {
                ClassicCodexMetricRow(
                    label = "Lim. ${TimeFormatters.formatMinutesAsHours(summary.dailyLimitMinutes)}",
                    value = if (isConnected) "$dailyPct%" else "—",
                    valueColor = ClassicPalette.Green,
                )
                ClassicCodexMetricRow(
                    label = "Semanal",
                    value = if (isConnected) "$weeklyPct%" else "—",
                    valueColor = ClassicPalette.Blue,
                )
                ClassicCodexMetricRow(
                    label = "Tokens",
                    value = if (isConnected) TimeFormatters.formatTokenCount(summary.dailyTokensUsed) else "—",
                    valueColor = ClassicPalette.Coral,
                )
            }
        }
    }
}

@Composable
private fun ClassicCodexMetricRow(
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
            fontSize = 11.5.sp,
            color = ClassicPalette.TextSecondary,
            maxLines = 1,
        )
        Text(
            text = value,
            fontSize = 11.5.sp,
            fontWeight = FontWeight.SemiBold,
            color = valueColor,
            style = StandByTypography.labelMedium.copy(fontFeatureSettings = "tnum"),
            maxLines = 1,
        )
    }
}

@Composable
private fun ClassicChatGptModalDialog(
    onDismiss: () -> Unit,
    onSendPrompt: (String) -> Unit,
    onOpenVoice: () -> Unit,
    onOpenApp: () -> Unit,
    onSummarizeDay: () -> Unit,
    onPrioritizeSprint: () -> Unit,
    onPrepNextMeeting: () -> Unit,
) {
    var prompt by remember { mutableStateOf("") }
    val gptGreen = Color(0xFF10A37F)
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
        backgroundColor = ClassicPalette.Card,
        cornerRadius = 20.dp,
        onDismiss = onDismiss,
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Icon(
                    painter = painterResource(R.drawable.ic_brand_chatgpt),
                    contentDescription = null,
                    tint = gptGreen,
                    modifier = Modifier.size(19.dp),
                )
                Text(
                    text = "ChatGPT",
                    fontSize = 15.sp,
                    fontWeight = FontWeight.SemiBold,
                    color = ClassicPalette.TextPrimary,
                )
            }
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                Text(
                    text = "Voz",
                    fontSize = 10.5.sp,
                    fontWeight = FontWeight.SemiBold,
                    color = gptGreen,
                    modifier = Modifier
                        .clip(RoundedCornerShape(6.dp))
                        .background(gptGreen.copy(alpha = 0.16f))
                        .clickable(onClick = onOpenVoice)
                        .padding(horizontal = 7.dp, vertical = 2.dp),
                )
                Text(
                    text = "Abrir",
                    fontSize = 11.sp,
                    fontWeight = FontWeight.SemiBold,
                    color = ClassicPalette.Blue,
                    modifier = Modifier
                        .clip(RoundedCornerShape(6.dp))
                        .clickable(onClick = onOpenApp)
                        .padding(horizontal = 6.dp, vertical = 2.dp),
                )
            }
        }
        Spacer(modifier = Modifier.height(8.dp))
        OutlinedTextField(
            value = prompt,
            onValueChange = { prompt = it },
            placeholder = { Text("Pergunte algo...", fontSize = 12.sp) },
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
                            tint = gptGreen,
                            modifier = Modifier.size(16.dp),
                        )
                    }
                    IconButton(
                        onClick = { onSendPrompt(prompt) },
                        modifier = Modifier.size(28.dp),
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Rounded.Send,
                            contentDescription = "Enviar",
                            tint = if (prompt.isNotBlank()) ClassicPalette.TextPrimary else ClassicPalette.TextSecondary,
                            modifier = Modifier.size(16.dp),
                        )
                    }
                }
            },
            colors = OutlinedTextFieldDefaults.colors(
                focusedBorderColor = gptGreen,
                unfocusedBorderColor = ClassicPalette.TileBorder,
                focusedTextColor = ClassicPalette.TextPrimary,
                unfocusedTextColor = ClassicPalette.TextPrimary,
                focusedPlaceholderColor = ClassicPalette.TextSecondary,
                unfocusedPlaceholderColor = ClassicPalette.TextSecondary,
            ),
        )
        Spacer(modifier = Modifier.height(8.dp))
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            listOf(
                "Resumir dia" to onSummarizeDay,
                "Priorizar sprint" to onPrioritizeSprint,
                "Próx. reunião" to onPrepNextMeeting,
            ).forEach { (label, action) ->
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .clip(RoundedCornerShape(10.dp))
                        .background(ClassicPalette.Tile)
                        .border(BorderStroke(1.dp, ClassicPalette.TileBorder), RoundedCornerShape(10.dp))
                        .clickable(onClick = action)
                        .padding(horizontal = 4.dp, vertical = 7.dp),
                    contentAlignment = Alignment.Center,
                ) {
                    Text(
                        text = label,
                        fontSize = 10.5.sp,
                        fontWeight = FontWeight.Medium,
                        color = ClassicPalette.TextPrimary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }
        }
    }
}

@Composable
private fun ClassicMuseModalDialog(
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
        backgroundColor = ClassicPalette.Card,
        cornerRadius = 20.dp,
        onDismiss = onDismiss,
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                InstalledAppIcon(
                    packageName = MetaAiAppLauncher.MUSE_PACKAGE,
                    contentDescription = null,
                    modifier = Modifier.size(20.dp),
                    fallback = {
                        MetaAiRingIcon(
                            modifier = Modifier.size(16.dp),
                            strokeWidth = 2.2.dp,
                            active = true,
                        )
                    },
                )
                Text(
                    text = "Muse",
                    fontSize = 15.sp,
                    fontWeight = FontWeight.SemiBold,
                    color = ClassicPalette.TextPrimary,
                )
            }
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                Text(
                    text = "Voz",
                    fontSize = 10.5.sp,
                    fontWeight = FontWeight.SemiBold,
                    color = metaAccent,
                    modifier = Modifier
                        .clip(RoundedCornerShape(6.dp))
                        .background(metaAccent.copy(alpha = 0.16f))
                        .clickable(onClick = onOpenVoice)
                        .padding(horizontal = 7.dp, vertical = 2.dp),
                )
                Text(
                    text = "Abrir",
                    fontSize = 11.sp,
                    fontWeight = FontWeight.SemiBold,
                    color = ClassicPalette.Blue,
                    modifier = Modifier
                        .clip(RoundedCornerShape(6.dp))
                        .clickable(onClick = onOpenApp)
                        .padding(horizontal = 6.dp, vertical = 2.dp),
                )
            }
        }
        Spacer(modifier = Modifier.height(8.dp))
        OutlinedTextField(
            value = prompt,
            onValueChange = { prompt = it },
            placeholder = { Text("Pergunte ao Muse...", fontSize = 12.sp) },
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
                            modifier = Modifier.size(16.dp),
                        )
                    }
                    IconButton(
                        onClick = { onSendPrompt(prompt) },
                        modifier = Modifier.size(28.dp),
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Rounded.Send,
                            contentDescription = "Enviar",
                            tint = if (prompt.isNotBlank()) ClassicPalette.TextPrimary else ClassicPalette.TextSecondary,
                            modifier = Modifier.size(16.dp),
                        )
                    }
                }
            },
            colors = OutlinedTextFieldDefaults.colors(
                focusedBorderColor = metaAccent,
                unfocusedBorderColor = ClassicPalette.TileBorder,
                focusedTextColor = ClassicPalette.TextPrimary,
                unfocusedTextColor = ClassicPalette.TextPrimary,
                focusedPlaceholderColor = ClassicPalette.TextSecondary,
                unfocusedPlaceholderColor = ClassicPalette.TextSecondary,
            ),
        )
        Spacer(modifier = Modifier.height(8.dp))
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            listOf(
                "Resumir dia" to onSummarizeDay,
                "Priorizar sprint" to onPrioritizeSprint,
                "Próx. reunião" to onPrepNextMeeting,
            ).forEach { (label, action) ->
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .clip(RoundedCornerShape(10.dp))
                        .background(ClassicPalette.Tile)
                        .border(BorderStroke(1.dp, ClassicPalette.TileBorder), RoundedCornerShape(10.dp))
                        .clickable(onClick = action)
                        .padding(horizontal = 4.dp, vertical = 7.dp),
                    contentAlignment = Alignment.Center,
                ) {
                    Text(
                        text = label,
                        fontSize = 10.5.sp,
                        fontWeight = FontWeight.Medium,
                        color = ClassicPalette.TextPrimary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }
        }
    }
}

@Composable
private fun ClassicWeatherPopupCard(
    weather: WeatherSnapshot,
    onRefresh: () -> Unit,
    modifier: Modifier = Modifier,
) {
    ClassicCard(modifier = modifier, contentPadding = 12.dp) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                text = weather.city,
                fontSize = 13.5.sp,
                fontWeight = FontWeight.SemiBold,
                color = ClassicPalette.TextPrimary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f),
            )
            Icon(
                imageVector = Icons.Rounded.Refresh,
                contentDescription = "Atualizar clima",
                tint = ClassicPalette.TextSecondary,
                modifier = Modifier
                    .size(18.dp)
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
                tint = ClassicPalette.Amber,
                modifier = Modifier.size(30.dp),
            )
            Column {
                Text(
                    text = "${weather.tempC}°C",
                    fontSize = 24.sp,
                    fontWeight = FontWeight.Bold,
                    color = ClassicPalette.TextPrimary,
                )
                Text(
                    text = weather.conditionLabel,
                    fontSize = 11.sp,
                    color = ClassicPalette.TextSecondary,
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
            fontSize = 10.5.sp,
            color = ClassicPalette.TextSecondary,
        )
    }
}

@Composable
private fun ClassicPomodoroPopupCard(
    pomodoro: PomodoroState,
    onSelectPreset: (PomodoroPreset) -> Unit,
    onToggle: () -> Unit,
    onReset: () -> Unit,
    onClearLinkedIssue: () -> Unit,
    modifier: Modifier = Modifier,
) {
    ClassicCard(modifier = modifier, contentPadding = 12.dp) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                text = "Pomodoro",
                fontSize = 14.sp,
                fontWeight = FontWeight.SemiBold,
                color = ClassicPalette.TextPrimary,
            )
            Text(
                text = "${pomodoro.completedCount} feitos",
                fontSize = 10.sp,
                color = ClassicPalette.Green,
            )
        }
        if (pomodoro.linkedIssueId != null) {
            Spacer(modifier = Modifier.height(5.dp))
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(7.dp))
                    .background(ClassicPalette.Blue.copy(alpha = 0.14f))
                    .padding(horizontal = 7.dp, vertical = 3.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                Text(
                    text = "Redmine #${pomodoro.linkedIssueId}",
                    fontSize = 10.sp,
                    fontWeight = FontWeight.SemiBold,
                    color = ClassicPalette.Blue,
                    maxLines = 1,
                )
                Icon(
                    imageVector = Icons.Rounded.Close,
                    contentDescription = "Desvincular",
                    tint = ClassicPalette.TextSecondary,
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
                        .background(if (selected) ClassicPalette.Green.copy(alpha = 0.2f) else ClassicPalette.Tile)
                        .border(
                            BorderStroke(1.dp, if (selected) ClassicPalette.Green else ClassicPalette.TileBorder),
                            RoundedCornerShape(8.dp),
                        )
                        .clickable { onSelectPreset(preset) }
                        .padding(vertical = 4.dp),
                    contentAlignment = Alignment.Center,
                ) {
                    Text(
                        text = preset.label,
                        fontSize = 10.5.sp,
                        fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                        color = if (selected) ClassicPalette.Green else ClassicPalette.TextSecondary,
                    )
                }
            }
        }
        Spacer(modifier = Modifier.height(8.dp))
        Text(
            text = pomodoro.formatRemaining(),
            fontSize = 34.sp,
            fontWeight = FontWeight.Bold,
            color = if (pomodoro.isRunning) ClassicPalette.Green else ClassicPalette.TextPrimary,
            style = StandByTypography.headlineSmall.copy(fontFeatureSettings = "tnum"),
            modifier = Modifier.align(Alignment.CenterHorizontally),
        )
        Spacer(modifier = Modifier.height(8.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
            Box(
                modifier = Modifier
                    .weight(1f)
                    .clip(RoundedCornerShape(10.dp))
                    .background(ClassicPalette.Green)
                    .clickable(onClick = onToggle)
                    .padding(vertical = 6.dp),
                contentAlignment = Alignment.Center,
            ) {
                Text(
                    text = if (pomodoro.isRunning) "Pausar" else "Iniciar",
                    fontSize = 12.sp,
                    fontWeight = FontWeight.Bold,
                    color = ClassicPalette.Bg,
                )
            }
            Box(
                modifier = Modifier
                    .clip(RoundedCornerShape(10.dp))
                    .background(ClassicPalette.Tile)
                    .clickable(onClick = onReset)
                    .padding(horizontal = 12.dp, vertical = 6.dp),
                contentAlignment = Alignment.Center,
            ) {
                Text(
                    text = "Zerar",
                    fontSize = 12.sp,
                    color = ClassicPalette.TextSecondary,
                )
            }
        }
    }
}

@Composable
private fun ClassicGmailPopupCard(
    gmailAlerts: GmailAlertSnapshot,
    onOpenGmail: () -> Unit,
    onMarkRead: (String) -> Unit,
    onArchive: (String) -> Unit,
    onClearAll: () -> Unit,
    modifier: Modifier = Modifier,
) {
    ClassicCard(modifier = modifier, contentPadding = 12.dp) {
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
                    tint = ClassicPalette.GmailRed,
                    modifier = Modifier.size(16.dp),
                )
                Text(
                    text = "Gmail",
                    fontSize = 14.sp,
                    fontWeight = FontWeight.SemiBold,
                    color = ClassicPalette.TextPrimary,
                )
                if (gmailAlerts.unreadCount > 0) {
                    Text(
                        text = "${gmailAlerts.unreadCount}",
                        fontSize = 11.sp,
                        fontWeight = FontWeight.Bold,
                        color = ClassicPalette.GmailRed,
                    )
                }
            }
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
                if (gmailAlerts.items.isNotEmpty()) {
                    Text(
                        text = "Limpar",
                        fontSize = 11.sp,
                        fontWeight = FontWeight.Medium,
                        color = ClassicPalette.GmailRed,
                        modifier = Modifier
                            .clip(RoundedCornerShape(6.dp))
                            .clickable(onClick = onClearAll)
                            .padding(horizontal = 6.dp, vertical = 2.dp),
                    )
                }
                Text(
                    text = "Abrir",
                    fontSize = 11.5.sp,
                    fontWeight = FontWeight.SemiBold,
                    color = ClassicPalette.Blue,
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
                fontSize = 11.sp,
                color = ClassicPalette.TextSecondary,
            )
        } else if (gmailAlerts.items.isEmpty()) {
            Text(
                text = "Nenhum novo e-mail",
                fontSize = 11.5.sp,
                color = ClassicPalette.TextSecondary,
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
                            .clip(RoundedCornerShape(10.dp))
                            .background(ClassicPalette.Tile)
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
                                fontSize = 11.5.sp,
                                fontWeight = FontWeight.SemiBold,
                                color = ClassicPalette.TextPrimary,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.weight(1f),
                            )
                            Text(
                                text = TimeFormatters.formatRelative(email.receivedAtMs),
                                fontSize = 9.5.sp,
                                color = ClassicPalette.TextSecondary,
                            )
                        }
                        Text(
                            text = email.subject,
                            fontSize = 10.5.sp,
                            color = ClassicPalette.TextSecondary,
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
                                        text = "Lido",
                                        fontSize = 9.5.sp,
                                        fontWeight = FontWeight.SemiBold,
                                        color = ClassicPalette.Green,
                                        modifier = Modifier
                                            .clip(RoundedCornerShape(5.dp))
                                            .background(ClassicPalette.Green.copy(alpha = 0.14f))
                                            .clickable { onMarkRead(email.key) }
                                            .padding(horizontal = 6.dp, vertical = 2.dp),
                                    )
                                }
                                if (email.canArchive) {
                                    Text(
                                        text = "Arquivar",
                                        fontSize = 9.5.sp,
                                        fontWeight = FontWeight.SemiBold,
                                        color = ClassicPalette.Amber,
                                        modifier = Modifier
                                            .clip(RoundedCornerShape(5.dp))
                                            .background(ClassicPalette.Amber.copy(alpha = 0.14f))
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

/* 2. COMPACT SPOTIFY */
@Composable
private fun ClassicCompactSpotifyCard(
    playback: SpotifyPlayback?,
    nowMs: Long,
    onControl: (String) -> Unit,
    onOpenSpotifyApp: () -> Unit,
    modifier: Modifier = Modifier,
) {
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
    val progress = if (playback != null && playback.durationMs > 0L) {
        (interpolatedMs.toFloat() / playback.durationMs.toFloat()).coerceIn(0f, 1f)
    } else {
        0f
    }
    val artModel: Any? = remember(playback?.albumArtUrl) {
        playback?.albumArtUrl?.takeIf(String::isNotBlank)?.let { raw ->
            if (raw.startsWith("file://", ignoreCase = true)) {
                Uri.parse(raw).path?.let(::File) ?: raw
            } else {
                raw
            }
        }
    }
    val density = LocalDensity.current
    val haptics = LocalHapticFeedback.current
    val swipeThresholdPx = remember(density) { with(density) { 48.dp.toPx() } }
    val rawAlbumAccent by produceState<Color?>(initialValue = null, playback?.albumArtUrl) {
        value = extractAlbumAccentColor(playback?.albumArtUrl)
    }
    val accentColor by animateColorAsState(
        targetValue = rawAlbumAccent ?: ClassicPalette.Green,
        animationSpec = tween(durationMillis = 450),
        label = "spotifyAdaptiveAccent",
    )
    val cardBorderColor by animateColorAsState(
        targetValue = rawAlbumAccent?.copy(alpha = 0.36f) ?: ClassicPalette.CardBorder,
        animationSpec = tween(durationMillis = 450),
        label = "spotifyCardBorder",
    )
    var swipeCue by remember { mutableStateOf<String?>(null) }
    LaunchedEffect(swipeCue) {
        if (swipeCue != null) {
            delay(650L)
            swipeCue = null
        }
    }

    ClassicCard(
        modifier = modifier
            .border(BorderStroke(1.dp, cardBorderColor), RoundedCornerShape(20.dp))
            .pointerInput(swipeThresholdPx) {
                var totalDrag = 0f
                detectHorizontalDragGestures(
                    onDragStart = { totalDrag = 0f },
                    onHorizontalDrag = { _, dragAmount -> totalDrag += dragAmount },
                    onDragEnd = {
                        if (totalDrag < -swipeThresholdPx) {
                            haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                            swipeCue = "Próxima »"
                            onControl("próxima faixa")
                        } else if (totalDrag > swipeThresholdPx) {
                            haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                            swipeCue = "« Anterior"
                            onControl("faixa anterior")
                        }
                        totalDrag = 0f
                    },
                    onDragCancel = { totalDrag = 0f },
                )
            },
        onClick = {
            haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
            onControl(if (playback?.isPlaying == true) "pausar" else "tocar")
        },
        onLongClick = {
            haptics.performHapticFeedback(HapticFeedbackType.LongPress)
            onOpenSpotifyApp()
        },
        contentPadding = 10.dp,
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .height(42.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Box(
                modifier = Modifier
                    .size(40.dp)
                    .clip(RoundedCornerShape(9.dp))
                    .border(BorderStroke(0.6.dp, ClassicPalette.TileBorder), RoundedCornerShape(9.dp)),
                contentAlignment = Alignment.Center,
            ) {
                Canvas(modifier = Modifier.fillMaxSize()) {
                    drawRect(
                        brush = Brush.radialGradient(
                            colors = listOf(Color(0xFF2F5E85), Color(0xFF1F2B44), Color(0xFF18222B)),
                            center = center,
                            radius = size.maxDimension * 0.8f,
                        ),
                    )
                    drawCircle(
                        color = Color(0xFF5BD15F).copy(alpha = 0.25f),
                        radius = size.minDimension * 0.34f,
                        style = Stroke(width = 1.dp.toPx()),
                    )
                    drawCircle(
                        color = Color(0xFF5CC8FF).copy(alpha = 0.35f),
                        radius = size.minDimension * 0.20f,
                        style = Stroke(width = 1.dp.toPx()),
                    )
                    drawCircle(
                        color = Color(0xFF5BD15F).copy(alpha = 0.7f),
                        radius = size.minDimension * 0.08f,
                    )
                }
                if (artModel != null) {
                    AsyncImage(
                        model = artModel,
                        contentDescription = playback?.albumName,
                        contentScale = ContentScale.Crop,
                        modifier = Modifier.fillMaxSize(),
                    )
                }
            }

            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(1.dp),
            ) {
                Text(
                    text = playback?.trackName ?: "Nada em reprodução",
                    fontSize = 13.5.sp,
                    fontWeight = FontWeight.SemiBold,
                    color = ClassicPalette.TextPrimary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                Text(
                    text = playback?.artistName ?: "Spotify local",
                    fontSize = 10.5.sp,
                    color = ClassicPalette.TextSecondary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }

            Text(
                text = swipeCue ?: if (playback != null) TimeFormatters.formatDurationMs(interpolatedMs) else "0:00",
                fontSize = 10.sp,
                color = if (swipeCue != null) accentColor else ClassicPalette.TextSecondary,
                style = StandByTypography.labelSmall.copy(fontFeatureSettings = "tnum"),
            )

            Box(
                modifier = Modifier
                    .size(26.dp)
                    .clip(CircleShape)
                    .background(ClassicPalette.Tile)
                    .clickable { onControl("faixa anterior") },
                contentAlignment = Alignment.Center,
            ) {
                Icon(
                    imageVector = Icons.Rounded.SkipPrevious,
                    contentDescription = "Faixa anterior",
                    tint = ClassicPalette.TextPrimary,
                    modifier = Modifier.size(15.dp),
                )
            }

            Box(
                modifier = Modifier
                    .size(34.dp)
                    .clip(CircleShape)
                    .background(ClassicPalette.Green)
                    .clickable { onControl(if (playback?.isPlaying == true) "pausar" else "tocar") },
                contentAlignment = Alignment.Center,
            ) {
                Icon(
                    imageVector = if (playback?.isPlaying == true) Icons.Rounded.Pause else Icons.Rounded.PlayArrow,
                    contentDescription = "Play/Pause",
                    tint = ClassicPalette.Bg,
                    modifier = Modifier.size(19.dp),
                )
            }

            Box(
                modifier = Modifier
                    .size(26.dp)
                    .clip(CircleShape)
                    .background(ClassicPalette.Tile)
                    .clickable { onControl("próxima faixa") },
                contentAlignment = Alignment.Center,
            ) {
                Icon(
                    imageVector = Icons.Rounded.SkipNext,
                    contentDescription = "Próxima faixa",
                    tint = ClassicPalette.TextPrimary,
                    modifier = Modifier.size(15.dp),
                )
            }
        }

        Spacer(modifier = Modifier.height(6.dp))

        LinearProgressIndicator(
            progress = { progress },
            modifier = Modifier
                .fillMaxWidth()
                .height(2.5.dp)
                .clip(CircleShape),
            color = accentColor,
            trackColor = ClassicPalette.Track,
            gapSize = 0.dp,
            drawStopIndicator = {},
        )
    }
}

/* 3. AGENDA */
@Composable
private fun ClassicAgendaCard(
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
    val density = LocalDensity.current
    val haptics = LocalHapticFeedback.current
    val swipeThresholdPx = remember(density) { with(density) { 48.dp.toPx() } }
    val todayFinished = isToday && dayEvents.isNotEmpty() && dayEvents.none { !it.isAllDay && it.endTimeMs > nowMs }
    val tomorrowFirstEvent = remember(events, today, todayFinished) {
        if (todayFinished) filterEventsForDate(events, today.plusDays(1)).firstOrNull() else null
    }

    ClassicCard(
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
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.Top,
        ) {
            Column {
                Text(
                    text = weekdayUpper,
                    fontSize = 10.5.sp,
                    fontWeight = FontWeight.Bold,
                    color = if (isToday) ClassicPalette.Red else ClassicPalette.Blue,
                    letterSpacing = 0.5.sp,
                )
                Text(
                    text = TimeFormatters.formatDayNumber(selectedDate),
                    fontSize = 28.sp,
                    lineHeight = 30.sp,
                    fontWeight = FontWeight.Bold,
                    color = ClassicPalette.TextPrimary,
                    style = StandByTypography.headlineSmall.copy(fontFeatureSettings = "tnum"),
                )
            }
            Text(
                text = TimeFormatters.formatMonthFull(selectedDate),
                fontSize = 12.sp,
                color = if (isToday) ClassicPalette.TextSecondary else ClassicPalette.Blue,
            )
        }

        Spacer(modifier = Modifier.height(8.dp))

        if (dayEvents.isEmpty()) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f)
                    .clip(RoundedCornerShape(11.dp))
                    .background(ClassicPalette.Tile)
                    .padding(horizontal = 11.dp, vertical = 9.dp),
                contentAlignment = Alignment.CenterStart,
            ) {
                Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    Text(
                        text = if (events.isEmpty() && isToday) "Agenda desconectada" else "Sem compromissos neste dia",
                        fontSize = 12.sp,
                        fontWeight = FontWeight.Medium,
                        color = ClassicPalette.TextPrimary,
                        maxLines = 1,
                    )
                    Text(
                        text = if (isToday) "Arraste p/ dias · toque p/ abrir" else "Segure p/ voltar a Hoje",
                        fontSize = 10.sp,
                        color = ClassicPalette.TextSecondary,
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
                            .clip(RoundedCornerShape(11.dp))
                            .background(ClassicPalette.Tile)
                            .padding(horizontal = 11.dp, vertical = 7.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        Column(
                            modifier = Modifier.weight(1f),
                            verticalArrangement = Arrangement.spacedBy(1.dp),
                        ) {
                            Text(
                                text = event.title,
                                fontSize = 12.sp,
                                fontWeight = FontWeight.Medium,
                                color = ClassicPalette.TextPrimary,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp),
                            ) {
                                Text(
                                    text = if (event.isAllDay) {
                                        "Dia inteiro"
                                    } else {
                                        "${TimeFormatters.formatClock(event.startTimeMs)} – ${TimeFormatters.formatClock(event.endTimeMs)}"
                                    },
                                    fontSize = 10.sp,
                                    color = ClassicPalette.TextSecondary,
                                    style = StandByTypography.labelSmall.copy(fontFeatureSettings = "tnum"),
                                    maxLines = 1,
                                )
                                if (countdown != null) {
                                    Text(
                                        text = countdown.first,
                                        fontSize = 9.5.sp,
                                        fontWeight = FontWeight.Bold,
                                        color = if (countdown.second) ClassicPalette.Red else ClassicPalette.Amber,
                                    )
                                }
                            }
                        }
                        if (meetLink != null) {
                            Row(
                                modifier = Modifier
                                    .clip(RoundedCornerShape(8.dp))
                                    .background(ClassicPalette.Green.copy(alpha = 0.2f))
                                    .clickable { openMeetingLink(context, meetLink) }
                                    .padding(horizontal = 7.dp, vertical = 4.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(3.dp),
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.Videocam,
                                    contentDescription = "Entrar na reunião",
                                    tint = ClassicPalette.Green,
                                    modifier = Modifier.size(12.dp),
                                )
                                Text(
                                    text = "Entrar",
                                    fontSize = 9.5.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = ClassicPalette.Green,
                                )
                            }
                        }
                    }
                }
                if (tomorrowFirstEvent != null) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(10.dp))
                            .background(ClassicPalette.Tile.copy(alpha = 0.55f))
                            .border(BorderStroke(0.6.dp, ClassicPalette.TileBorder), RoundedCornerShape(10.dp))
                            .padding(horizontal = 11.dp, vertical = 6.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        Text(
                            text = "AMANHÃ",
                            fontSize = 9.sp,
                            fontWeight = FontWeight.Bold,
                            color = ClassicPalette.Blue,
                            letterSpacing = 0.5.sp,
                        )
                        Text(
                            text = tomorrowFirstEvent.title,
                            fontSize = 11.sp,
                            color = ClassicPalette.TextSecondary,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f),
                        )
                        Text(
                            text = if (tomorrowFirstEvent.isAllDay) "Dia todo" else TimeFormatters.formatClock(tomorrowFirstEvent.startTimeMs),
                            fontSize = 10.sp,
                            color = ClassicPalette.TextSecondary,
                            style = StandByTypography.labelSmall.copy(fontFeatureSettings = "tnum"),
                        )
                    }
                }
            }
        }
    }
}

/* 4. REDMINE */
@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun ClassicRedmineCard(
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
        ).take(6)
    }

    ClassicCard(modifier = modifier, onClick = onClick, contentPadding = 11.dp) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                Text(
                    text = "Redmine",
                    fontSize = 15.sp,
                    fontWeight = FontWeight.SemiBold,
                    color = ClassicPalette.TextPrimary,
                )
                if (hasUnread) {
                    Box(
                        modifier = Modifier
                            .size(6.dp)
                            .clip(CircleShape)
                            .background(ClassicPalette.Blue),
                    )
                }
            }
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                Box(
                    modifier = Modifier
                        .clip(RoundedCornerShape(6.dp))
                        .background(
                            if (loggedTodayHours >= dailyHoursGoal) ClassicPalette.Green.copy(alpha = 0.16f)
                            else ClassicPalette.Amber.copy(alpha = 0.14f),
                        )
                        .padding(horizontal = 6.dp, vertical = 2.dp),
                ) {
                    Text(
                        text = hoursText,
                        fontSize = 10.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = if (loggedTodayHours >= dailyHoursGoal) ClassicPalette.Green else ClassicPalette.Amber,
                        style = StandByTypography.labelSmall.copy(fontFeatureSettings = "tnum"),
                    )
                }
                Text(
                    text = "$totalCount total",
                    fontSize = 11.sp,
                    color = ClassicPalette.TextSecondary,
                    style = StandByTypography.labelMedium.copy(fontFeatureSettings = "tnum"),
                )
            }
        }

        if (shortSprint != null || totalCount > 0) {
            Spacer(modifier = Modifier.height(4.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                LinearProgressIndicator(
                    progress = { (sprintPct / 100f).coerceIn(0f, 1f) },
                    modifier = Modifier.weight(1f).height(2.5.dp).clip(CircleShape),
                    color = ClassicPalette.Green,
                    trackColor = ClassicPalette.Track,
                    gapSize = 0.dp,
                    drawStopIndicator = {},
                )
                Text(
                    text = buildString {
                        if (shortSprint != null) append("$shortSprint · ")
                        append("$sprintPct%")
                        if (daysLeft != null) append(" · ${if (daysLeft >= 0) "${daysLeft}d" else "venc."}")
                    },
                    fontSize = 9.5.sp,
                    color = ClassicPalette.TextSecondary,
                    maxLines = 1,
                )
            }
        }

        Spacer(modifier = Modifier.height(6.dp))

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            ClassicRedmineStatTile(
                value = "${issues.size}",
                label = "Abertas",
                color = ClassicPalette.TextPrimary,
                modifier = Modifier.weight(1f),
            )
            ClassicRedmineStatTile(
                value = "$inProgressCount",
                label = "Andam.",
                color = ClassicPalette.Red,
                modifier = Modifier.weight(1f),
            )
            ClassicRedmineStatTile(
                value = "$closedCount",
                label = "Fechadas",
                color = ClassicPalette.Green,
                modifier = Modifier.weight(1f),
            )
        }

        Spacer(modifier = Modifier.height(8.dp))

        if (sortedIssues.isEmpty()) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f)
                    .clip(RoundedCornerShape(11.dp))
                    .background(ClassicPalette.Tile)
                    .padding(horizontal = 11.dp, vertical = 8.dp),
                contentAlignment = Alignment.CenterStart,
            ) {
                Text(
                    text = "Sem tarefas abertas na sprint",
                    fontSize = 12.sp,
                    color = ClassicPalette.TextSecondary,
                    maxLines = 1,
                )
            }
        } else {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f)
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                sortedIssues.forEach { issue ->
                    val isUrgent = issue.priorityWeight >= 4
                    val timerActive = activeTimerIssueId == issue.id && activeTimerStartedMs != null
                    val isFocused = timerActive || issue.id == pomodoroIssueId
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(11.dp))
                            .background(ClassicPalette.Tile)
                            .then(
                                if (isFocused) {
                                    Modifier.border(
                                        BorderStroke(1.dp, if (timerActive) ClassicPalette.Red else ClassicPalette.Blue),
                                        RoundedCornerShape(11.dp),
                                    )
                                } else {
                                    Modifier
                                },
                            )
                            .combinedClickable(
                                onClick = { onOpenIssue(issue.id) },
                                onLongClick = {
                                    haptics.performHapticFeedback(HapticFeedbackType.LongPress)
                                    onLongPressIssue(issue)
                                },
                            )
                            .padding(horizontal = 11.dp, vertical = 7.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        Column(
                            modifier = Modifier.weight(1f),
                            verticalArrangement = Arrangement.spacedBy(2.dp),
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(4.dp),
                            ) {
                                if (issue.hasUnreadActivity) {
                                    Box(
                                        modifier = Modifier
                                            .size(5.dp)
                                            .clip(CircleShape)
                                            .background(ClassicPalette.Blue),
                                    )
                                }
                                Text(
                                    text = "#${issue.id} · ${issue.subject}",
                                    fontSize = 12.sp,
                                    fontWeight = FontWeight.Medium,
                                    color = ClassicPalette.TextPrimary,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                            }
                            Text(
                                text = "${issue.statusName} · ${issue.priorityName}",
                                fontSize = 10.sp,
                                color = if (isUrgent) ClassicPalette.Red else ClassicPalette.TextSecondary,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }
                        Row(
                            modifier = Modifier
                                .clip(RoundedCornerShape(8.dp))
                                .background(
                                    if (timerActive) ClassicPalette.Red.copy(alpha = 0.18f) else ClassicPalette.Card,
                                )
                                .border(
                                    BorderStroke(
                                        0.8.dp,
                                        if (timerActive) ClassicPalette.Red else ClassicPalette.TileBorder,
                                    ),
                                    RoundedCornerShape(8.dp),
                                )
                                .clickable { onQuickLogClick(issue) }
                                .padding(horizontal = 6.dp, vertical = 4.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(3.dp),
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Schedule,
                                contentDescription = "Apontar horas",
                                tint = if (timerActive) ClassicPalette.Red else ClassicPalette.TextSecondary,
                                modifier = Modifier.size(13.dp),
                            )
                            if (timerActive && activeTimerStartedMs != null) {
                                Text(
                                    text = formatTimerElapsed(activeTimerStartedMs, nowMs),
                                    fontSize = 9.5.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = ClassicPalette.Red,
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
private fun ClassicRedmineStatTile(
    value: String,
    label: String,
    color: Color,
    modifier: Modifier = Modifier,
) {
    Column(
        modifier = modifier
            .clip(RoundedCornerShape(11.dp))
            .background(ClassicPalette.Tile)
            .padding(vertical = 5.dp, horizontal = 6.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Text(
            text = value,
            fontSize = 17.sp,
            lineHeight = 19.sp,
            fontWeight = FontWeight.Bold,
            color = color,
            style = StandByTypography.titleMedium.copy(fontFeatureSettings = "tnum"),
        )
        Text(
            text = label,
            fontSize = 10.sp,
            color = if (color == ClassicPalette.TextPrimary) ClassicPalette.TextSecondary else color,
            maxLines = 1,
        )
    }
}

/* 5. LEMBRETES */
@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun ClassicRemindersCard(
    reminders: List<Reminder>,
    onCardClick: () -> Unit,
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
    val pendingCount = pendingReminders.size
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

    ClassicCard(modifier = modifier, onClick = onCardClick, contentPadding = 11.dp) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                text = "Lembretes",
                fontSize = 15.sp,
                fontWeight = FontWeight.SemiBold,
                color = ClassicPalette.TextPrimary,
            )
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(7.dp),
            ) {
                Text(
                    text = "$pendingCount pendentes",
                    fontSize = 11.sp,
                    fontWeight = FontWeight.Medium,
                    color = if (pendingCount > 0) ClassicPalette.Amber else ClassicPalette.TextSecondary,
                )
                Box(
                    modifier = Modifier
                        .size(22.dp)
                        .clip(CircleShape)
                        .background(ClassicPalette.Tile)
                        .border(BorderStroke(1.dp, ClassicPalette.Amber.copy(alpha = 0.65f)), CircleShape)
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
                        tint = ClassicPalette.Amber,
                        modifier = Modifier.size(14.dp),
                    )
                }
            }
        }

        Spacer(modifier = Modifier.height(6.dp))

        if (reminders.isEmpty()) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f)
                    .clip(RoundedCornerShape(11.dp))
                    .background(ClassicPalette.Tile)
                    .clickable(onClick = onAddClick)
                    .padding(horizontal = 12.dp),
                contentAlignment = Alignment.CenterStart,
            ) {
                Text(
                    text = "Toque em + para criar um lembrete",
                    fontSize = 12.sp,
                    color = ClassicPalette.TextSecondary,
                )
            }
        } else {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f)
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(7.dp),
            ) {
                if (pendingReminders.isEmpty()) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(11.dp))
                            .background(ClassicPalette.Tile.copy(alpha = 0.65f))
                            .padding(horizontal = 12.dp, vertical = 10.dp),
                        contentAlignment = Alignment.CenterStart,
                    ) {
                        Text(
                            text = "Tudo concluído por aqui",
                            fontSize = 12.sp,
                            color = ClassicPalette.TextSecondary,
                        )
                    }
                }
                pendingReminders.forEach { reminder ->
                    key(reminder.id) {
                        SwipeToDeleteReminderContainer(
                            shape = RoundedCornerShape(11.dp),
                            onRequestDelete = { pendingDeleteReminder = reminder },
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(11.dp))
                                    .background(ClassicPalette.Tile)
                                    .clickable {
                                        haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                        onToggle(reminder)
                                    }
                                    .padding(horizontal = 12.dp, vertical = 8.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween,
                            ) {
                                Column(
                                    modifier = Modifier.weight(1f),
                                    verticalArrangement = Arrangement.spacedBy(0.dp),
                                ) {
                                    Text(
                                        text = reminder.title,
                                        fontSize = 12.sp,
                                        fontWeight = FontWeight.Medium,
                                        color = ClassicPalette.TextPrimary,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                    )
                                    Text(
                                        text = reminder.dueTimeLabel?.takeIf(String::isNotBlank) ?: "Hoje",
                                        fontSize = 10.sp,
                                        color = ClassicPalette.TextSecondary,
                                        maxLines = 1,
                                    )
                                }
                                Spacer(modifier = Modifier.width(10.dp))
                                Box(
                                    modifier = Modifier
                                        .size(22.dp)
                                        .clip(CircleShape)
                                        .border(width = 1.4.dp, color = Color(0xFF565B66), shape = CircleShape),
                                )
                            }
                        }
                    }
                }
                if (completedReminders.isNotEmpty()) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(8.dp))
                            .clickable { showCompleted = !showCompleted }
                            .padding(horizontal = 4.dp, vertical = 3.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween,
                    ) {
                        Text(
                            text = if (completedReminders.size == 1) "1 concluído" else "${completedReminders.size} concluídos",
                            fontSize = 10.5.sp,
                            fontWeight = FontWeight.Medium,
                            color = ClassicPalette.TextSecondary,
                        )
                        Icon(
                            imageVector = if (showCompleted) Icons.Rounded.ExpandLess else Icons.Rounded.ExpandMore,
                            contentDescription = null,
                            tint = ClassicPalette.TextSecondary,
                            modifier = Modifier.size(16.dp),
                        )
                    }
                    if (showCompleted) {
                        completedReminders.forEach { reminder ->
                            key(reminder.id) {
                                SwipeToDeleteReminderContainer(
                                    shape = RoundedCornerShape(11.dp),
                                    onRequestDelete = { pendingDeleteReminder = reminder },
                                ) {
                                    Row(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .clip(RoundedCornerShape(11.dp))
                                            .background(ClassicPalette.Tile.copy(alpha = 0.7f))
                                            .clickable {
                                                haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                                onToggle(reminder)
                                            }
                                            .padding(horizontal = 12.dp, vertical = 7.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                    ) {
                                        Column(modifier = Modifier.weight(1f)) {
                                            Text(
                                                text = reminder.title,
                                                fontSize = 11.5.sp,
                                                color = ClassicPalette.TextSecondary,
                                                textDecoration = TextDecoration.LineThrough,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis,
                                            )
                                            Text(
                                                text = reminder.dueTimeLabel?.takeIf(String::isNotBlank) ?: "Hoje",
                                                fontSize = 9.5.sp,
                                                color = ClassicPalette.TextSecondary,
                                                maxLines = 1,
                                            )
                                        }
                                        Spacer(modifier = Modifier.width(10.dp))
                                        Box(
                                            modifier = Modifier
                                                .size(20.dp)
                                                .clip(CircleShape)
                                                .background(ClassicPalette.Green),
                                            contentAlignment = Alignment.Center,
                                        ) {
                                            Icon(
                                                imageVector = Icons.Rounded.Check,
                                                contentDescription = "Concluído",
                                                tint = ClassicPalette.Bg,
                                                modifier = Modifier.size(12.dp),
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
    }
}

private fun openCalendarApp(context: Context) {
    val timeUri = CalendarContract.CONTENT_URI.buildUpon()
        .appendPath("time")
        .appendPath(System.currentTimeMillis().toString())
        .build()
    val viewIntent = Intent(Intent.ACTION_VIEW, timeUri).apply {
        addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
    }
    val launched = runCatching { context.startActivity(viewIntent) }.isSuccess
    if (!launched) {
        runCatching {
            val fallback = Intent.makeMainSelectorActivity(
                Intent.ACTION_MAIN,
                Intent.CATEGORY_APP_CALENDAR,
            ).apply {
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            context.startActivity(fallback)
        }
    }
}

private fun readClassicBatteryPercentage(context: Context): Int =
    runCatching {
        val bm = context.getSystemService(Context.BATTERY_SERVICE) as BatteryManager
        bm.getIntProperty(BatteryManager.BATTERY_PROPERTY_CAPACITY)
    }.getOrDefault(-1)

@Composable
internal fun RedmineQuickLogDialog(
    issue: RedmineIssue,
    activities: List<RedmineTimeActivity>,
    isTimerRunning: Boolean,
    timerStartedMs: Long?,
    nowMs: Long,
    onDismiss: () -> Unit,
    onToggleTimer: () -> Unit,
    onStartPomodoroFocus: () -> Unit,
    onQuickLog: (Double, Int?) -> Unit,
) {
    val haptics = LocalHapticFeedback.current
    var selectedActivityId by remember(activities) {
        mutableStateOf(activities.firstOrNull { it.isDefault }?.id ?: activities.firstOrNull()?.id)
    }
    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = ClassicPalette.Card,
        titleContentColor = ClassicPalette.TextPrimary,
        textContentColor = ClassicPalette.TextSecondary,
        title = {
            Text(
                text = "Apontar horas · #${issue.id}",
                style = StandByTypography.titleMedium,
            )
        },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text(
                    text = issue.subject,
                    fontSize = 12.sp,
                    color = ClassicPalette.TextSecondary,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )
                Button(
                    onClick = {
                        haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                        onToggleTimer()
                    },
                    colors = ButtonDefaults.buttonColors(
                        containerColor = if (isTimerRunning) ClassicPalette.Red else ClassicPalette.Green,
                        contentColor = ClassicPalette.Bg,
                    ),
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Icon(
                        imageVector = if (isTimerRunning) Icons.Rounded.Pause else Icons.Rounded.PlayArrow,
                        contentDescription = null,
                        modifier = Modifier.size(16.dp),
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(
                        text = if (isTimerRunning && timerStartedMs != null) {
                            "Parar e registrar (${formatTimerElapsed(timerStartedMs, nowMs)})"
                        } else {
                            "Iniciar cronômetro"
                        },
                        fontWeight = FontWeight.Bold,
                    )
                }
                OutlinedButton(
                    onClick = {
                        haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                        onStartPomodoroFocus()
                    },
                    border = BorderStroke(1.dp, ClassicPalette.Blue.copy(alpha = 0.6f)),
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Timer,
                        contentDescription = null,
                        tint = ClassicPalette.Blue,
                        modifier = Modifier.size(16.dp),
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(
                        text = "Foco Pomodoro (25m)",
                        color = ClassicPalette.Blue,
                        fontWeight = FontWeight.SemiBold,
                    )
                }
                if (activities.isNotEmpty()) {
                    RedmineActivityChipsRow(
                        activities = activities,
                        selectedActivityId = selectedActivityId,
                        accent = ClassicPalette.Amber,
                        onSelect = { selectedActivityId = it },
                    )
                }
                Text(
                    text = "Ou registrar agora:",
                    fontSize = 11.sp,
                    color = ClassicPalette.TextSecondary,
                )
                Row(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    listOf(0.5, 1.0, 2.0).forEach { hours ->
                        Box(
                            modifier = Modifier
                                .weight(1f)
                                .clip(RoundedCornerShape(10.dp))
                                .background(ClassicPalette.Tile)
                                .border(BorderStroke(1.dp, ClassicPalette.TileBorder), RoundedCornerShape(10.dp))
                                .clickable { onQuickLog(hours, selectedActivityId) }
                                .padding(vertical = 8.dp),
                            contentAlignment = Alignment.Center,
                        ) {
                            Text(
                                text = "+${if (hours == 0.5) "0.5" else hours.toInt()}h",
                                fontSize = 12.sp,
                                fontWeight = FontWeight.Bold,
                                color = ClassicPalette.TextPrimary,
                            )
                        }
                    }
                }
            }
        },
        confirmButton = {},
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("Fechar", color = ClassicPalette.TextSecondary)
            }
        },
    )
}

@Composable
internal fun ImminentMeetingBanner(
    event: CalendarEvent,
    nowMs: Long,
    isIndustrial: Boolean,
    onJoin: () -> Unit,
    onDismiss: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val diffMin = ((event.startTimeMs - nowMs) / 60_000L).toInt()
    val label = when {
        diffMin <= 0 -> "Reunião agora · ${event.title}"
        else -> "Reunião em ${diffMin}m · ${event.title}"
    }
    val shape = RoundedCornerShape(if (isIndustrial) 10.dp else 12.dp)
    val accent = if (isIndustrial) Color(0xFF4ADE80) else ClassicPalette.Green
    Row(
        modifier = modifier
            .fillMaxWidth()
            .clip(shape)
            .background(accent.copy(alpha = 0.14f))
            .border(BorderStroke(0.9.dp, accent.copy(alpha = 0.55f)), shape)
            .padding(horizontal = 10.dp, vertical = 6.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        Icon(
            imageVector = Icons.Rounded.Videocam,
            contentDescription = null,
            tint = accent,
            modifier = Modifier.size(15.dp),
        )
        Text(
            text = label,
            fontSize = 11.5.sp,
            fontWeight = FontWeight.SemiBold,
            color = ClassicPalette.TextPrimary,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.weight(1f),
        )
        Box(
            modifier = Modifier
                .clip(RoundedCornerShape(7.dp))
                .background(accent)
                .clickable(onClick = onJoin)
                .padding(horizontal = 9.dp, vertical = 3.dp),
        ) {
            Text(
                text = "Entrar",
                fontSize = 10.5.sp,
                fontWeight = FontWeight.Bold,
                color = Color.Black,
            )
        }
        Icon(
            imageVector = Icons.Rounded.Close,
            contentDescription = "Dispensar",
            tint = ClassicPalette.TextSecondary,
            modifier = Modifier
                .size(16.dp)
                .clickable(onClick = onDismiss),
        )
    }
}

@Composable
internal fun QuickBrightnessPopupCard(
    preferences: UserPreferences,
    onSelectMode: (BrightnessMode) -> Unit,
    onManualChange: (Float) -> Unit,
    isIndustrial: Boolean,
    modifier: Modifier = Modifier,
) {
    val shape = RoundedCornerShape(if (isIndustrial) 14.dp else 18.dp)
    val accent = if (isIndustrial) Color(0xFFFF8C42) else ClassicPalette.Amber
    Column(
        modifier = modifier
            .clip(shape)
            .background(ClassicPalette.Card)
            .border(BorderStroke(1.dp, ClassicPalette.CardBorder), shape)
            .padding(12.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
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
                    imageVector = Icons.Rounded.Brightness6,
                    contentDescription = null,
                    tint = accent,
                    modifier = Modifier.size(15.dp),
                )
                Text(
                    text = "Brilho rápido",
                    fontSize = 13.sp,
                    fontWeight = FontWeight.SemiBold,
                    color = ClassicPalette.TextPrimary,
                )
            }
            Text(
                text = "${(preferences.manualBrightness * 100).toInt()}%",
                fontSize = 11.sp,
                color = ClassicPalette.TextSecondary,
                style = StandByTypography.labelSmall.copy(fontFeatureSettings = "tnum"),
            )
        }
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            listOf(
                BrightnessMode.AUTO to "Auto",
                BrightnessMode.MANUAL to "Manual",
                BrightnessMode.NIGHT_DIM to "Noturno",
            ).forEach { (mode, label) ->
                val selected = preferences.brightnessMode == mode
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .clip(RoundedCornerShape(8.dp))
                        .background(if (selected) accent.copy(alpha = 0.2f) else ClassicPalette.Tile)
                        .border(
                            BorderStroke(1.dp, if (selected) accent else ClassicPalette.TileBorder),
                            RoundedCornerShape(8.dp),
                        )
                        .clickable { onSelectMode(mode) }
                        .padding(vertical = 5.dp),
                    contentAlignment = Alignment.Center,
                ) {
                    Text(
                        text = label,
                        fontSize = 10.5.sp,
                        fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                        color = if (selected) accent else ClassicPalette.TextSecondary,
                    )
                }
            }
        }
        Slider(
            value = preferences.manualBrightness.coerceIn(0.05f, 1f),
            onValueChange = onManualChange,
            valueRange = 0.05f..1f,
            colors = SliderDefaults.colors(
                thumbColor = accent,
                activeTrackColor = accent,
                inactiveTrackColor = ClassicPalette.Track,
            ),
        )
    }
}

@Composable
internal fun PomodoroRedmineCompleteDialog(
    pomodoro: PomodoroState,
    onConfirmLog: () -> Unit,
    onDismiss: () -> Unit,
) {
    val issueId = pomodoro.linkedIssueId ?: return
    val hours = pomodoro.completedHoursToLog ?: 0.5
    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = ClassicPalette.Card,
        titleContentColor = ClassicPalette.TextPrimary,
        textContentColor = ClassicPalette.TextSecondary,
        title = {
            Text(
                text = "Pomodoro concluído",
                style = StandByTypography.titleMedium,
            )
        },
        text = {
            Text(
                text = "Registrar +${if (hours == 0.5) "0.5" else hours.toInt()}h na tarefa #$issueId${pomodoro.linkedIssueSubject?.let { " ($it)" }.orEmpty()}?",
                fontSize = 13.sp,
            )
        },
        confirmButton = {
            Button(
                onClick = onConfirmLog,
                colors = ButtonDefaults.buttonColors(
                    containerColor = ClassicPalette.Green,
                    contentColor = ClassicPalette.Bg,
                ),
            ) {
                Text("Registrar", fontWeight = FontWeight.Bold)
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("Agora não", color = ClassicPalette.TextSecondary)
            }
        },
    )
}

@Composable
private fun QuickAddReminderDialog(
    onDismiss: () -> Unit,
    onConfirm: (title: String, timeLabel: String, priority: ReminderPriority) -> Unit,
) {
    var title by remember { mutableStateOf("") }
    var timeLabel by remember { mutableStateOf("Hoje") }
    var priority by remember { mutableStateOf(ReminderPriority.MEDIUM) }
    var voiceError by remember { mutableStateOf<String?>(null) }

    val voiceLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.StartActivityForResult(),
    ) { result ->
        if (result.resultCode == Activity.RESULT_OK) {
            val spoken = result.data
                ?.getStringArrayListExtra(RecognizerIntent.EXTRA_RESULTS)
                ?.firstOrNull()
            if (!spoken.isNullOrBlank()) {
                title = spoken
                voiceError = null
            }
        }
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = StandByColors.SurfacePrimary,
        titleContentColor = StandByColors.TextPrimary,
        textContentColor = StandByColors.TextSecondary,
        title = { Text("Novo lembrete", style = StandByTypography.titleMedium) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedTextField(
                    value = title,
                    onValueChange = { title = it },
                    label = { Text("Título") },
                    singleLine = true,
                    trailingIcon = {
                        IconButton(
                            onClick = {
                                runCatching { voiceLauncher.launch(buildVoiceReminderIntent()) }
                                    .onFailure { voiceError = "Reconhecimento de voz indisponível" }
                            },
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Mic,
                                contentDescription = "Ditar lembrete por voz",
                                tint = StandByColors.RemindersAccent,
                            )
                        }
                    },
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedBorderColor = StandByColors.RemindersAccent,
                        unfocusedBorderColor = StandByColors.BorderSubtle,
                        focusedTextColor = StandByColors.TextPrimary,
                        unfocusedTextColor = StandByColors.TextPrimary,
                        focusedLabelColor = StandByColors.RemindersAccent,
                        unfocusedLabelColor = StandByColors.TextSecondary,
                    ),
                )
                if (voiceError != null) {
                    Text(
                        text = voiceError.orEmpty(),
                        fontSize = 10.sp,
                        color = StandByColors.Danger,
                    )
                }
                OutlinedTextField(
                    value = timeLabel,
                    onValueChange = { timeLabel = it },
                    label = { Text("Horário / Prazo (ex: 18:00)") },
                    singleLine = true,
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedBorderColor = StandByColors.RemindersAccent,
                        unfocusedBorderColor = StandByColors.BorderSubtle,
                        focusedTextColor = StandByColors.TextPrimary,
                        unfocusedTextColor = StandByColors.TextPrimary,
                        focusedLabelColor = StandByColors.RemindersAccent,
                        unfocusedLabelColor = StandByColors.TextSecondary,
                    ),
                )
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    ReminderPriority.entries.forEach { option ->
                        val selected = option == priority
                        Surface(
                            shape = RoundedCornerShape(8.dp),
                            color = if (selected) StandByColors.RemindersAccent.copy(alpha = 0.2f) else StandByColors.SurfaceSecondary,
                            border = BorderStroke(
                                0.8.dp,
                                if (selected) StandByColors.RemindersAccent else StandByColors.BorderSubtle,
                            ),
                            modifier = Modifier
                                .clip(RoundedCornerShape(8.dp))
                                .clickable { priority = option },
                        ) {
                            Text(
                                text = option.label,
                                fontSize = 9.5.sp,
                                color = if (selected) StandByColors.RemindersAccent else StandByColors.TextSecondary,
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                            )
                        }
                    }
                }
            }
        },
        confirmButton = {
            Button(
                onClick = { onConfirm(title, timeLabel, priority) },
                enabled = title.isNotBlank(),
                colors = ButtonDefaults.buttonColors(
                    containerColor = StandByColors.RemindersAccent,
                    contentColor = StandByColors.BgPrimary,
                ),
            ) {
                Text("Salvar")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("Cancelar", color = StandByColors.TextSecondary)
            }
        },
    )
}


/* COMPACT AGENDA (Classic StandBy — same row & 72.dp height as Spotify) */
@Composable
private fun ClassicCompactAgendaCard(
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

    ClassicCard(
        modifier = modifier,
        onClick = onClick,
        onLongClick = onLongClick,
        contentPadding = 10.dp,
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .fillMaxHeight(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(9.dp),
        ) {
            Column(
                modifier = Modifier
                    .size(44.dp)
                    .clip(RoundedCornerShape(11.dp))
                    .background(ClassicPalette.Tile)
                    .border(BorderStroke(0.8.dp, ClassicPalette.TileBorder), RoundedCornerShape(11.dp)),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.Center,
            ) {
                Text(
                    text = dayShort,
                    fontSize = 8.5.sp,
                    lineHeight = 9.5.sp,
                    fontWeight = FontWeight.Bold,
                    color = ClassicPalette.Red,
                    letterSpacing = 0.4.sp,
                )
                Text(
                    text = dayNum,
                    fontSize = 16.sp,
                    lineHeight = 17.sp,
                    fontWeight = FontWeight.Bold,
                    color = ClassicPalette.TextPrimary,
                    style = StandByTypography.titleMedium.copy(fontFeatureSettings = "tnum"),
                )
            }
            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(2.dp),
            ) {
                Text(
                    text = when {
                        shownEvent != null -> shownEvent.title
                        preview.completedTodayCount > 0 -> "Livre resto do dia"
                        else -> "Sem eventos"
                    },
                    fontSize = 13.sp,
                    fontWeight = FontWeight.SemiBold,
                    color = ClassicPalette.TextPrimary,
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
                    fontSize = 10.5.sp,
                    color = when {
                        countdown?.second == true -> ClassicPalette.Amber
                        isTomorrow -> ClassicPalette.Blue
                        else -> ClassicPalette.TextSecondary
                    },
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }
    }
}

@Composable
private fun ClassicAgendaModalDialog(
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
            shape = RoundedCornerShape(22.dp),
            color = ClassicPalette.Card,
            border = BorderStroke(1.dp, ClassicPalette.CardBorder),
            modifier = Modifier
                .fillMaxWidth(0.76f)
                .widthIn(max = 520.dp)
                .heightIn(max = 335.dp),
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
                        text = "Agenda",
                        fontSize = 14.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = ClassicPalette.Red,
                        modifier = Modifier.padding(start = 4.dp),
                    )
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        Box(
                            modifier = Modifier
                                .clip(RoundedCornerShape(999.dp))
                                .background(ClassicPalette.Tile)
                                .border(BorderStroke(0.8.dp, ClassicPalette.TileBorder), RoundedCornerShape(999.dp))
                                .clickable(onClick = onOpenCalendar)
                                .padding(horizontal = 10.dp, vertical = 4.dp),
                        ) {
                            Text(
                                text = "Abrir app",
                                fontSize = 10.5.sp,
                                fontWeight = FontWeight.SemiBold,
                                color = ClassicPalette.Blue,
                            )
                        }
                        IconButton(
                            onClick = onDismiss,
                            modifier = Modifier.size(26.dp),
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Close,
                                contentDescription = "Fechar",
                                tint = ClassicPalette.TextSecondary,
                                modifier = Modifier.size(16.dp),
                            )
                        }
                    }
                }
                ClassicAgendaCard(
                    events = events,
                    nowMs = nowMs,
                    onClick = onOpenCalendar,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(260.dp),
                )
            }
        }
    }
}
