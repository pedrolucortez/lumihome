package com.personalcontrol.center.feature.dashboard

import com.personalcontrol.center.core.common.IdleModeController
import com.personalcontrol.center.core.common.PomodoroController
import com.personalcontrol.center.core.common.PomodoroPreset
import com.personalcontrol.center.core.common.PomodoroState
import com.personalcontrol.center.core.common.ServiceType
import com.personalcontrol.center.core.datastore.BrightnessMode
import com.personalcontrol.center.core.datastore.UserPreferences
import com.personalcontrol.center.core.datastore.UserPreferencesDataStore
import com.personalcontrol.center.core.synchronization.IntegrationSyncEngine
import com.personalcontrol.center.data.repository.DashboardRepository
import com.personalcontrol.center.data.repository.RedmineRepository
import com.personalcontrol.center.data.repository.ReminderRepository
import com.personalcontrol.center.domain.model.DashboardSnapshot
import com.personalcontrol.center.domain.model.RedmineIssue
import com.personalcontrol.center.domain.model.RedmineTimeActivity
import com.personalcontrol.center.domain.model.Reminder
import com.personalcontrol.center.domain.model.ReminderPriority
import com.personalcontrol.center.integrations.gmail.GmailAlertSnapshot
import com.personalcontrol.center.feature.redmine.PendingTimerStop
import com.personalcontrol.center.feature.redmine.RedmineTimerController
import com.personalcontrol.center.feature.redmine.RedmineTimerMath
import com.personalcontrol.center.feature.redmine.TimerTarget
import com.personalcontrol.center.feature.redmine.TimerToggleResult
import com.personalcontrol.center.integrations.gmail.GmailNotificationBridge
import com.personalcontrol.center.integrations.spotify.SpotifyApiClient
import com.personalcontrol.center.integrations.spotify.SpotifyControlAction
import com.personalcontrol.center.integrations.spotify.SpotifyLocalMediaBridge
import com.personalcontrol.center.integrations.weather.OpenMeteoWeatherClient
import com.personalcontrol.center.integrations.weather.WeatherSnapshot
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.ViewModel
import javax.inject.Inject

/**
 * Splits visible dashboard widgets evenly into two balanced rows in landscape
 * while preserving the exact canonical order specified by the user.
 */
object DashboardLayoutHelper {
    val CANONICAL_ORDER: List<ServiceType> = listOf(
        ServiceType.CODEX,
        ServiceType.SPOTIFY,
        ServiceType.MUSE,
        ServiceType.DOT,
        ServiceType.CALENDAR,
        ServiceType.REDMINE,
        ServiceType.REMINDERS,
    )

    fun partitionForLandscape(visible: Set<ServiceType>): Pair<List<ServiceType>, List<ServiceType>> {
        val ordered = CANONICAL_ORDER.filter { it in visible }
        return when {
            ordered.isEmpty() -> emptyList<ServiceType>() to emptyList()
            ordered.size == 7 -> ordered.take(4) to ordered.drop(4)
            ordered.size <= 3 -> ordered to emptyList()
            else -> {
                val topCount = (ordered.size + 1) / 2
                ordered.take(topCount) to ordered.drop(topCount)
            }
        }
    }
}

data class DashboardUiState(
    val snapshot: DashboardSnapshot = DashboardSnapshot(),
    val preferences: UserPreferences = UserPreferences(),
    val showQuickAddReminder: Boolean = false,
    val spotifyFeedbackMessage: String? = null,
    val gmailAlerts: GmailAlertSnapshot = GmailAlertSnapshot(),
    val weather: WeatherSnapshot? = null,
    val pomodoro: PomodoroState = PomodoroState(),
    val activeRedmineTimerIssueId: Int? = null,
    val activeRedmineTimerStartedMs: Long? = null,
    val pendingTimerStop: PendingTimerStop? = null,
    val quickLogRedmineIssue: RedmineIssue? = null,
    val redmineActivities: List<RedmineTimeActivity> = emptyList(),
    val isCharging: Boolean = false,
)

private data class DashboardExtras(
    val gmail: GmailAlertSnapshot,
    val weather: WeatherSnapshot?,
    val pomodoro: PomodoroState,
    val timer: Pair<Int, Long>?,
    val pendingTimerStop: PendingTimerStop?,
    val quickLogIssue: RedmineIssue?,
    val isCharging: Boolean,
    val redmineActivities: List<RedmineTimeActivity>,
)

@HiltViewModel
class DashboardViewModel @Inject constructor(
    dashboardRepository: DashboardRepository,
    private val reminderRepository: ReminderRepository,
    private val redmineRepository: RedmineRepository,
    private val preferencesDataStore: UserPreferencesDataStore,
    private val spotifyApiClient: SpotifyApiClient,
    private val spotifyLocalBridge: SpotifyLocalMediaBridge,
    private val gmailBridge: GmailNotificationBridge,
    private val weatherClient: OpenMeteoWeatherClient,
    private val pomodoroController: PomodoroController,
    private val idleModeController: IdleModeController,
    private val syncEngine: IntegrationSyncEngine,
    private val timerController: RedmineTimerController,
) : ViewModel() {

    private val _showQuickAddReminder = MutableStateFlow(false)
    private val _spotifyFeedback = MutableStateFlow<String?>(null)
    private val _quickLogIssue = MutableStateFlow<RedmineIssue?>(null)
    private val _redmineActivities = MutableStateFlow<List<RedmineTimeActivity>>(emptyList())

    private val extrasFlow = combine(
        combine(
            gmailBridge.state,
            weatherClient.state,
            pomodoroController.state,
        ) { gmail, weather, pomodoro -> Triple(gmail, weather, pomodoro) },
        combine(
            timerController.active.map { timer -> timer?.let { it.issueId to it.startedMs } },
            timerController.pendingStop,
            _quickLogIssue.asStateFlow(),
            idleModeController.isCharging,
            _redmineActivities.asStateFlow(),
        ) { timer, pendingStop, quickLog, charging, activities ->
            listOf(timer, pendingStop, quickLog, charging, activities)
        },
    ) { left, right ->
        @Suppress("UNCHECKED_CAST")
        DashboardExtras(
            gmail = left.first,
            weather = left.second,
            pomodoro = left.third,
            timer = right[0] as Pair<Int, Long>?,
            pendingTimerStop = right[1] as PendingTimerStop?,
            quickLogIssue = right[2] as RedmineIssue?,
            isCharging = right[3] as Boolean,
            redmineActivities = right[4] as List<RedmineTimeActivity>,
        )
    }

    val uiState: StateFlow<DashboardUiState> = combine(
        dashboardRepository.observeDashboard(),
        preferencesDataStore.preferences,
        _showQuickAddReminder.asStateFlow(),
        _spotifyFeedback.asStateFlow(),
        extrasFlow,
    ) { snapshot, prefs, showDialog, spotifyMsg, extras ->
        DashboardUiState(
            snapshot = snapshot,
            preferences = prefs,
            showQuickAddReminder = showDialog,
            spotifyFeedbackMessage = spotifyMsg,
            gmailAlerts = extras.gmail,
            weather = extras.weather,
            pomodoro = extras.pomodoro,
            activeRedmineTimerIssueId = extras.timer?.first,
            activeRedmineTimerStartedMs = extras.timer?.second,
            pendingTimerStop = extras.pendingTimerStop,
            quickLogRedmineIssue = extras.quickLogIssue,
            redmineActivities = extras.redmineActivities,
            isCharging = extras.isCharging,
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000L),
        initialValue = DashboardUiState(),
    )

    fun toggleReminder(reminder: Reminder) {
        viewModelScope.launch {
            reminderRepository.toggleCompleted(reminder.id, reminder.isCompleted)
        }
    }

    fun openQuickAddReminder() {
        _showQuickAddReminder.value = true
    }

    fun closeQuickAddReminder() {
        _showQuickAddReminder.value = false
    }

    fun addReminder(
        title: String,
        timeLabel: String,
        priority: ReminderPriority,
    ) {
        if (title.isBlank()) return
        viewModelScope.launch {
            reminderRepository.save(
                Reminder(
                    title = title,
                    dueTimeLabel = timeLabel.ifBlank { null },
                    priority = priority,
                ),
            )
            _showQuickAddReminder.value = false
        }
    }

    fun addVoiceReminder(spokenText: String) {
        val clean = spokenText.trim()
        if (clean.isEmpty()) return
        viewModelScope.launch {
            reminderRepository.save(
                Reminder(
                    title = clean,
                    description = "Criado por voz",
                    dueDateMs = System.currentTimeMillis(),
                    dueTimeLabel = "Hoje",
                    priority = ReminderPriority.MEDIUM,
                ),
            )
            _spotifyFeedback.value = "Lembrete criado: $clean"
        }
    }

    /** Captura universal do Spotlight: a primeira linha vira título e o restante, descrição. */
    fun addQuickCaptureReminder(text: String) {
        val (title, body) = SpotlightLogic.splitCapture(text) ?: return
        viewModelScope.launch {
            reminderRepository.save(
                Reminder(
                    title = title,
                    description = body,
                    priority = ReminderPriority.MEDIUM,
                ),
            )
            _spotifyFeedback.value = "Lembrete criado: ${title.take(80)}"
        }
    }

    fun quickChangeRedmineStatus(issue: RedmineIssue, targetKeywords: List<String>) {
        viewModelScope.launch(Dispatchers.IO) {
            redmineRepository.fetchStatuses()
                .onSuccess { statuses ->
                    val target = statuses.firstOrNull { (_, name) ->
                        targetKeywords.any { kw -> name.contains(kw, ignoreCase = true) }
                    }
                    if (target == null) {
                        _spotifyFeedback.value = "Status não encontrado no Redmine"
                        return@onSuccess
                    }
                    redmineRepository.updateStatus(issue.id, target.first, target.second, null)
                        .onSuccess {
                            _spotifyFeedback.value = "#${issue.id} \u2192 ${target.second}"
                            redmineRepository.syncIssues()
                        }
                        .onFailure { err ->
                            _spotifyFeedback.value = err.message ?: "Erro ao atualizar status"
                        }
                }
                .onFailure { err ->
                    _spotifyFeedback.value = err.message ?: "Erro ao buscar status"
                }
        }
    }

    fun deleteReminder(id: Long) {
        viewModelScope.launch {
            reminderRepository.delete(id)
        }
    }

    fun toggleEcoMode() {
        val currentEco = uiState.value.preferences.ecoModeEnabled
        viewModelScope.launch {
            if (currentEco) {
                preferencesDataStore.setStandByMode(true)
            } else {
                preferencesDataStore.setEcoMode(true)
            }
        }
    }

    fun cycleBrightnessMode() {
        val next = when (uiState.value.preferences.brightnessMode) {
            BrightnessMode.AUTO -> BrightnessMode.MANUAL
            BrightnessMode.MANUAL -> BrightnessMode.NIGHT_DIM
            BrightnessMode.NIGHT_DIM -> BrightnessMode.AUTO
        }
        viewModelScope.launch {
            preferencesDataStore.setBrightnessMode(next)
        }
    }

    fun enterRestMode() {
        idleModeController.enterIdleNow()
    }

    fun onSpotifyControlRequested(action: String) {
        viewModelScope.launch {
            val mapped = when (action) {
                "tocar" -> SpotifyControlAction.PLAY
                "pausar" -> SpotifyControlAction.PAUSE
                "próxima faixa" -> SpotifyControlAction.NEXT
                "faixa anterior" -> SpotifyControlAction.PREVIOUS
                else -> return@launch
            }
            // Prefer direct local playback on this device (works Free & Premium without API key)
            if (spotifyLocalBridge.hasActiveSession() || spotifyLocalBridge.hasNotificationAccess()) {
                spotifyLocalBridge.controlLocal(mapped)
                    .onSuccess { return@launch }
            }
            if (spotifyApiClient.isConfigured()) {
                spotifyApiClient.sendControl(mapped)
                    .onFailure { err ->
                        _spotifyFeedback.value = err.message ?: "Erro ao controlar Spotify"
                    }
                return@launch
            }
            // Fallback: dispatch media key directly without showing install errors or leaving the dashboard
            spotifyLocalBridge.controlLocal(mapped)
        }
    }

    fun openSpotifyApp() {
        if (!spotifyLocalBridge.openSpotifyApp()) {
            _spotifyFeedback.value = "Spotify não encontrado neste aparelho"
        }
    }

    fun clearSpotifyFeedback() {
        _spotifyFeedback.value = null
    }

    fun markGmailSeen() {
        gmailBridge.markAllSeen()
    }

    fun openGmailApp() {
        gmailBridge.openGmailApp()
    }

    fun markGmailItemRead(key: String) {
        if (gmailBridge.markEmailRead(key)) {
            _spotifyFeedback.value = "E-mail marcado como lido"
        }
    }

    fun archiveGmailItem(key: String) {
        if (gmailBridge.archiveEmail(key)) {
            _spotifyFeedback.value = "E-mail arquivado"
        }
    }

    fun clearAllGmailNotifications() {
        gmailBridge.clearAll()
    }

    fun setBrightnessMode(mode: BrightnessMode) {
        viewModelScope.launch {
            preferencesDataStore.setBrightnessMode(mode)
        }
    }

    fun setManualBrightness(value: Float) {
        viewModelScope.launch {
            preferencesDataStore.setBrightnessMode(BrightnessMode.MANUAL)
            preferencesDataStore.setManualBrightness(value)
        }
    }

    fun startPomodoroForRedmineIssue(issue: RedmineIssue) {
        _quickLogIssue.value = null
        pomodoroController.startFocusForIssue(issue.id, issue.subject)
        _spotifyFeedback.value = "Foco 25m iniciado em #${issue.id}"
        viewModelScope.launch(Dispatchers.IO) {
            redmineRepository.autoMoveToInProgressIfNew(issue.id)
        }
    }

    fun clearPomodoroLinkedIssue() = pomodoroController.clearLinkedIssue()

    fun confirmPomodoroLogHours() {
        val current = pomodoroController.state.value
        val issueId = current.linkedIssueId
        val hours = current.completedHoursToLog
        pomodoroController.dismissFinished()
        if (issueId != null && hours != null) {
            logRedmineHours(issueId, hours, "Ciclo Pomodoro")
        }
    }

    fun refreshWeather() {
        viewModelScope.launch(Dispatchers.IO) {
            weatherClient.refresh(force = true)
        }
    }

    fun togglePomodoro() = pomodoroController.toggleStartPause()

    fun selectPomodoroPreset(preset: PomodoroPreset) = pomodoroController.selectPreset(preset)

    fun resetPomodoro() = pomodoroController.reset()

    fun dismissPomodoroFinished() = pomodoroController.dismissFinished()

    fun openRedmineQuickLog(issue: RedmineIssue) {
        _quickLogIssue.value = issue
        if (_redmineActivities.value.isEmpty()) {
            viewModelScope.launch(Dispatchers.IO) {
                redmineRepository.fetchTimeEntryActivities()
                    .onSuccess { _redmineActivities.value = it }
            }
        }
    }

    fun closeRedmineQuickLog() {
        _quickLogIssue.value = null
    }

    /** ▶/⏹ no card da tarefa: liga o cronômetro, ou abre a confirmação para parar e registrar. */
    fun toggleRedmineTimer(issue: RedmineIssue) {
        _quickLogIssue.value = null
        viewModelScope.launch {
            when (timerController.toggle(TimerTarget(issue.id, issue.subject))) {
                TimerToggleResult.STARTED -> _spotifyFeedback.value = "Cronômetro iniciado em #${issue.id}"
                TimerToggleResult.STOP_REQUESTED, TimerToggleResult.SWITCH_REQUESTED -> ensureRedmineActivities()
            }
        }
    }

    fun confirmTimerStop(hours: Double, activityId: Int?) {
        val issueId = timerController.pendingStop.value?.timer?.issueId ?: return
        viewModelScope.launch(Dispatchers.IO) {
            timerController.confirmStop(hours, activityId)
                .onSuccess { _spotifyFeedback.value = "+${RedmineTimerMath.formatHours(hours)}h registradas em #$issueId" }
                .onFailure { err ->
                    _spotifyFeedback.value = (err.message ?: "Erro ao registrar horas no Redmine") +
                        " — o cronômetro continua ligado"
                }
        }
    }

    fun discardTimerStop() {
        viewModelScope.launch(Dispatchers.IO) {
            timerController.discardStop()
            _spotifyFeedback.value = "Cronômetro descartado"
        }
    }

    fun cancelTimerStop() = timerController.cancelStop()

    private fun ensureRedmineActivities() {
        if (_redmineActivities.value.isNotEmpty()) return
        viewModelScope.launch(Dispatchers.IO) {
            redmineRepository.fetchTimeEntryActivities().onSuccess { _redmineActivities.value = it }
        }
    }

    fun logRedmineHours(
        issueId: Int,
        hours: Double,
        comments: String = "Registrado pelo painel",
        activityId: Int? = null,
    ) {
        _quickLogIssue.value = null
        viewModelScope.launch(Dispatchers.IO) {
            redmineRepository.logTime(issueId, hours, comments, activityId)
                .onSuccess {
                    _spotifyFeedback.value = "+${hours}h registradas em #$issueId"
                }
                .onFailure { err ->
                    _spotifyFeedback.value = err.message ?: "Erro ao registrar horas no Redmine"
                }
        }
    }

    fun refreshCalendar() {
        viewModelScope.launch { syncEngine.syncService(ServiceType.CALENDAR) }
    }

    fun refreshAll() {
        viewModelScope.launch(Dispatchers.IO) {
            syncEngine.syncAllConnected()
        }
    }
}
