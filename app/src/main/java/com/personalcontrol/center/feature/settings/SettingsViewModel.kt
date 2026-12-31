package com.personalcontrol.center.feature.settings

import android.content.Context
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.personalcontrol.center.core.common.AppLogger
import com.personalcontrol.center.core.common.IdleModeController
import com.personalcontrol.center.core.common.LogEntry
import com.personalcontrol.center.core.common.NotificationTonePlayer
import com.personalcontrol.center.core.common.ServiceType
import com.personalcontrol.center.core.common.SoundEvent
import com.personalcontrol.center.core.common.TonePreset
import com.personalcontrol.center.core.database.SyncStatusDao
import com.personalcontrol.center.core.datastore.AppThemeStyle
import com.personalcontrol.center.core.datastore.BrightnessMode
import com.personalcontrol.center.core.datastore.UiScale
import com.personalcontrol.center.core.datastore.UserPreferences
import com.personalcontrol.center.core.datastore.UserPreferencesDataStore
import com.personalcontrol.center.core.security.CredentialKeys
import com.personalcontrol.center.core.security.OAuthCallbackManager
import com.personalcontrol.center.core.security.SecureCredentialStore
import com.personalcontrol.center.core.synchronization.IntegrationSyncEngine
import com.personalcontrol.center.core.synchronization.SyncState
import com.personalcontrol.center.domain.model.ServiceSyncStatus
import com.personalcontrol.center.integrations.calendar.GoogleCalendarApiClient
import com.personalcontrol.center.integrations.calendar.LocalCalendarProvider
import com.personalcontrol.center.integrations.redmine.RedmineApiClient
import com.personalcontrol.center.integrations.reminders.MicrosoftTodoApiClient
import com.personalcontrol.center.integrations.spotify.SpotifyApiClient
import com.personalcontrol.center.integrations.spotify.SpotifyLocalMediaBridge
import com.personalcontrol.center.workers.SyncWorkScheduler
import dagger.hilt.android.lifecycle.HiltViewModel
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import javax.inject.Inject

enum class SettingsCategory(val label: String) {
    SYNC("Sincronização"),
    APPEARANCE("Aparência"),
    SOUNDS("Sons"),
    WIDGETS("Widgets"),
    HOME_ASSISTANT("Home Assistant"),
    CODEX("Codex"),
    SPOTIFY("Spotify"),
    CALENDAR("Agenda"),
    REDMINE("Redmine"),
    REMINDERS("Lembretes"),
    MUSE_DOT("Muse & Dot"),
    SYSTEM("Sistema"),
}

data class CredentialDrafts(
    val openAiKey: String = "",
    val spotifyClientId: String = "",
    val googleClientId: String = "",
    val redmineUrl: String = "",
    val redmineKey: String = "",
    val museMetaApiKey: String = "",
    val museUrl: String = "",
    val museToken: String = "",
    val dotOpenAiApiKey: String = "",
    val dotUrl: String = "",
    val dotToken: String = "",
    val microsoftClientId: String = "",
)

data class SettingsUiState(
    val selectedCategory: SettingsCategory = SettingsCategory.SYNC,
    val preferences: UserPreferences = UserPreferences(),
    val syncStatuses: List<ServiceSyncStatus> = emptyList(),
    val logs: List<LogEntry> = emptyList(),
    val availableCalendars: List<Pair<String, String>> = emptyList(),
    val availableTodoLists: List<Pair<String, String>> = emptyList(),
    val availableRedmineSprints: List<Pair<Int, String>> = emptyList(),
    val hasCalendarPermission: Boolean = false,
    val hasNotificationAccess: Boolean = false,
    val feedbackMessage: String? = null,
    val drafts: CredentialDrafts = CredentialDrafts(),
)

@HiltViewModel
class SettingsViewModel @Inject constructor(
    @ApplicationContext private val appContext: Context,
    private val preferencesDataStore: UserPreferencesDataStore,
    private val credentials: SecureCredentialStore,
    private val syncStatusDao: SyncStatusDao,
    private val syncEngine: IntegrationSyncEngine,
    private val spotifyClient: SpotifyApiClient,
    private val spotifyLocalBridge: SpotifyLocalMediaBridge,
    private val calendarClient: GoogleCalendarApiClient,
    private val localCalendarProvider: LocalCalendarProvider,
    private val redmineClient: RedmineApiClient,
    private val microsoftTodoClient: MicrosoftTodoApiClient,
    private val oauthManager: OAuthCallbackManager,
    private val idleModeController: IdleModeController,
    private val logger: AppLogger,
    private val tonePlayer: NotificationTonePlayer,
) : ViewModel() {

    fun triggerIdleStandbyTest() {
        idleModeController.enterIdleNow()
    }

    private val _category = MutableStateFlow(SettingsCategory.SYNC)
    private val _calendars = MutableStateFlow<List<Pair<String, String>>>(emptyList())
    private val _todoLists = MutableStateFlow<List<Pair<String, String>>>(emptyList())
    private val _redmineSprints = MutableStateFlow<List<Pair<Int, String>>>(emptyList())
    private val _feedback = MutableStateFlow<String?>(null)
    private val _drafts = MutableStateFlow(CredentialDrafts())
    private val _permissionsTick = MutableStateFlow(0)

    init {
        viewModelScope.launch {
            _drafts.value = CredentialDrafts(
                openAiKey = credentials.getSecret(CredentialKeys.OPENAI_ADMIN_API_KEY).orEmpty(),
                spotifyClientId = credentials.getSecret(CredentialKeys.SPOTIFY_CLIENT_ID).orEmpty(),
                googleClientId = credentials.getSecret(CredentialKeys.GOOGLE_CLIENT_ID).orEmpty(),
                redmineUrl = credentials.getSecret(CredentialKeys.REDMINE_BASE_URL).orEmpty(),
                redmineKey = credentials.getSecret(CredentialKeys.REDMINE_API_KEY).orEmpty(),
                museMetaApiKey = credentials.getSecret(CredentialKeys.MUSE_META_API_KEY).orEmpty(),
                museUrl = credentials.getSecret(CredentialKeys.MUSE_ENDPOINT_URL).orEmpty(),
                museToken = credentials.getSecret(CredentialKeys.MUSE_AUTH_TOKEN).orEmpty(),
                dotOpenAiApiKey = credentials.getSecret(CredentialKeys.OPENAI_CHAT_API_KEY).orEmpty(),
                dotUrl = credentials.getSecret(CredentialKeys.DOT_ENDPOINT_URL).orEmpty(),
                dotToken = credentials.getSecret(CredentialKeys.DOT_AUTH_TOKEN).orEmpty(),
                microsoftClientId = credentials.getSecret(CredentialKeys.MICROSOFT_CLIENT_ID).orEmpty(),
            )
            if (localCalendarProvider.hasPermission()) {
                localCalendarProvider.fetchLocalCalendars().onSuccess { _calendars.value = it }
            }
        }
    }

    val uiState: StateFlow<SettingsUiState> = combine(
        _category.asStateFlow(),
        preferencesDataStore.preferences,
        syncStatusDao.observeAll(),
        combine(logger.entries, _permissionsTick.asStateFlow()) { l, _ -> l },
        combine(
            _calendars.asStateFlow(),
            _todoLists.asStateFlow(),
            _redmineSprints.asStateFlow(),
            _feedback.asStateFlow(),
            _drafts.asStateFlow(),
        ) { c, t, s, f, d -> ListsAndDrafts(c, t, s, f, d) },
    ) { category, prefs, syncEntities, logs, extra ->
        val map = syncEntities.associateBy { it.serviceType }
        val statuses = ServiceType.entries.sortedBy { it.defaultOrder }.map { service ->
            val entity = map[service.name]
            ServiceSyncStatus(
                service = service,
                state = entity?.state?.let { s -> SyncState.entries.firstOrNull { it.name == s } }
                    ?: if (service.isLocalOnly) SyncState.SYNCED else SyncState.DISCONNECTED,
                authState = entity?.authState ?: if (service.isLocalOnly) "LOCAL" else "MISSING",
                lastSyncedAt = entity?.lastSyncedAt,
                lastError = entity?.lastError,
            )
        }
        SettingsUiState(
            selectedCategory = category,
            preferences = prefs,
            syncStatuses = statuses,
            logs = logs,
            availableCalendars = extra.calendars,
            availableTodoLists = extra.todoLists,
            availableRedmineSprints = extra.redmineSprints,
            hasCalendarPermission = localCalendarProvider.hasPermission(),
            hasNotificationAccess = spotifyLocalBridge.hasNotificationAccess(),
            feedbackMessage = extra.feedback,
            drafts = extra.drafts,
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000L),
        initialValue = SettingsUiState(),
    )

    private data class ListsAndDrafts(
        val calendars: List<Pair<String, String>>,
        val todoLists: List<Pair<String, String>>,
        val redmineSprints: List<Pair<Int, String>>,
        val feedback: String?,
        val drafts: CredentialDrafts,
    )

    fun selectCategory(category: SettingsCategory) { _category.value = category }
    fun clearFeedback() { _feedback.value = null }
    fun updateDrafts(transform: (CredentialDrafts) -> CredentialDrafts) {
        _drafts.value = transform(_drafts.value)
    }

    /* Appearance & Power */
    fun setMesaWallpaper(wallpaper: com.personalcontrol.center.core.datastore.MesaWallpaper) =
        viewModelScope.launch { preferencesDataStore.setMesaWallpaper(wallpaper) }
    fun setMesaAccent(accent: com.personalcontrol.center.core.datastore.MesaAccent) =
        viewModelScope.launch { preferencesDataStore.setMesaAccent(accent) }
    fun setThemeStyle(style: AppThemeStyle) = viewModelScope.launch { preferencesDataStore.setThemeStyle(style) }
    fun setIdleTimeout(timeout: com.personalcontrol.center.core.datastore.IdleTimeout) =
        viewModelScope.launch { preferencesDataStore.setIdleTimeout(timeout) }
    fun setRestDisplayMode(mode: com.personalcontrol.center.core.datastore.RestDisplayMode) =
        viewModelScope.launch { preferencesDataStore.setRestDisplayMode(mode) }
    fun setRestClockStyle(style: com.personalcontrol.center.core.datastore.RestClockStyle) =
        viewModelScope.launch { preferencesDataStore.setRestClockStyle(style) }
    fun setRestAnalogClockColor(color: com.personalcontrol.center.core.datastore.RestAnalogClockColor) =
        viewModelScope.launch { preferencesDataStore.setRestAnalogClockColor(color) }
    fun setRestClockFont(font: com.personalcontrol.center.core.datastore.RestClockFont) =
        viewModelScope.launch { preferencesDataStore.setRestClockFont(font) }
    fun setRestClockScale(scale: com.personalcontrol.center.core.datastore.RestClockScale) =
        viewModelScope.launch { preferencesDataStore.setRestClockScale(scale) }
    fun setRestClockWeight(weight: com.personalcontrol.center.core.datastore.RestClockWeight) =
        viewModelScope.launch { preferencesDataStore.setRestClockWeight(weight) }
    fun setRestMusicLyricsEnabled(enabled: Boolean) =
        viewModelScope.launch { preferencesDataStore.setRestMusicLyricsEnabled(enabled) }
    fun setRestTimeSize(size: com.personalcontrol.center.core.datastore.RestTimeSize) =
        viewModelScope.launch { preferencesDataStore.setRestTimeSize(size) }
    fun setRestRandomEnabled(enabled: Boolean) =
        viewModelScope.launch { preferencesDataStore.setRestRandomEnabled(enabled) }
    fun setRestChangeInterval(interval: com.personalcontrol.center.core.datastore.RestChangeInterval) =
        viewModelScope.launch { preferencesDataStore.setRestChangeInterval(interval) }
    fun setRestRandomBackgrounds(backgrounds: Set<com.personalcontrol.center.core.datastore.RestBackground>) =
        viewModelScope.launch { preferencesDataStore.setRestRandomBackgrounds(backgrounds) }
    fun setRestBackground(background: com.personalcontrol.center.core.datastore.RestBackground) =
        viewModelScope.launch { preferencesDataStore.setRestBackground(background) }
    fun setStandByMode(enabled: Boolean) = viewModelScope.launch { preferencesDataStore.setStandByMode(enabled) }
    fun setEcoMode(enabled: Boolean) = viewModelScope.launch {
        preferencesDataStore.setEcoMode(enabled)
        SyncWorkScheduler.scheduleAll(appContext, uiState.value.preferences.allowMobileDataSync, enabled)
    }
    fun setOledProtection(enabled: Boolean) = viewModelScope.launch { preferencesDataStore.setOledProtection(enabled) }
    fun setAutoNightDim(enabled: Boolean) = viewModelScope.launch { preferencesDataStore.setAutoNightDim(enabled) }
    fun setAnimationsEnabled(enabled: Boolean) = viewModelScope.launch { preferencesDataStore.setAnimationsEnabled(enabled) }
    fun setLockLandscape(enabled: Boolean) = viewModelScope.launch { preferencesDataStore.setLockLandscape(enabled) }
    fun setUiScale(scale: UiScale) = viewModelScope.launch { preferencesDataStore.setUiScale(scale) }
    fun setBrightnessMode(mode: BrightnessMode) = viewModelScope.launch { preferencesDataStore.setBrightnessMode(mode) }
    fun setManualBrightness(value: Float) = viewModelScope.launch { preferencesDataStore.setManualBrightness(value) }
    fun setNightBrightness(value: Float) = viewModelScope.launch { preferencesDataStore.setNightBrightness(value) }
    fun setNightStartHour(hour: Int) = viewModelScope.launch { preferencesDataStore.setNightStartHour(hour) }
    fun setNightEndHour(hour: Int) = viewModelScope.launch { preferencesDataStore.setNightEndHour(hour) }
    fun setAllowMobileDataSync(enabled: Boolean) = viewModelScope.launch {
        preferencesDataStore.setAllowMobileDataSync(enabled)
        SyncWorkScheduler.scheduleAll(appContext, enabled, uiState.value.preferences.ecoModeEnabled)
    }

    /* Sons */
    fun setSoundTone(event: SoundEvent, tone: TonePreset) = viewModelScope.launch {
        preferencesDataStore.setSoundTone(event, tone)
        tonePlayer.preview(tone)
    }

    fun previewTone(tone: TonePreset) = tonePlayer.preview(tone)

    /* Widgets */
    fun setWidgetVisible(service: ServiceType, visible: Boolean) = viewModelScope.launch {
        preferencesDataStore.setWidgetVisible(service, visible)
    }

    fun setSyncInterval(service: ServiceType, seconds: Int) = viewModelScope.launch {
        preferencesDataStore.setSyncInterval(service, seconds)
    }

    /* Sync Actions */
    fun syncAll() = viewModelScope.launch {
        _feedback.value = "Sincronizando serviços conectados…"
        syncEngine.syncAllConnected()
        _feedback.value = "Sincronização concluída"
    }

    fun syncOne(service: ServiceType) = viewModelScope.launch {
        syncEngine.syncService(service)
            .onSuccess { _feedback.value = "${service.shortName}: atualizado" }
            .onFailure { _feedback.value = "${service.shortName}: ${it.message}" }
    }

    fun testOne(service: ServiceType) = viewModelScope.launch {
        syncEngine.testConnection(service)
            .onSuccess { _feedback.value = "${service.shortName}: $it" }
            .onFailure { _feedback.value = "${service.shortName}: ${it.message}" }
    }

    fun disconnect(service: ServiceType) = viewModelScope.launch {
        syncEngine.disconnect(service)
        _feedback.value = "${service.shortName} desconectado"
    }

    /* Save Credentials */
    fun saveOpenAiAndTest() = viewModelScope.launch {
        credentials.putSecret(CredentialKeys.OPENAI_ADMIN_API_KEY, _drafts.value.openAiKey)
        testOne(ServiceType.CODEX)
    }

    fun saveCodexLimits(dailyMinutes: Int, weeklyMinutes: Int) = viewModelScope.launch {
        preferencesDataStore.setCodexLimits(dailyMinutes, weeklyMinutes)
        _feedback.value = "Limites do Codex salvos"
    }

    fun startSpotifyOAuth(context: Context) = viewModelScope.launch {
        val clientId = _drafts.value.spotifyClientId.trim()
        if (clientId.isEmpty()) {
            _feedback.value = "Informe o Client ID do Spotify"
            return@launch
        }
        val url = spotifyClient.buildAuthorizeUrl(clientId)
        oauthManager.openAuthUrl(context, url)
        _feedback.value = "Abrindo login Spotify OAuth PKCE…"
    }

    fun startGoogleOAuth(context: Context) = viewModelScope.launch {
        val clientId = _drafts.value.googleClientId.trim()
        if (clientId.isEmpty()) {
            _feedback.value = "Informe o OAuth Client ID do Google"
            return@launch
        }
        val url = calendarClient.buildAuthorizeUrl(clientId)
        oauthManager.openAuthUrl(context, url)
        _feedback.value = "Abrindo login Google OAuth PKCE…"
    }

    fun loadCalendars() = viewModelScope.launch {
        if (localCalendarProvider.hasPermission()) {
            localCalendarProvider.fetchLocalCalendars()
                .onSuccess { _calendars.value = it; _feedback.value = "${it.size} calendário(s) nativo(s) encontrado(s)" }
                .onFailure { _feedback.value = it.message ?: "Erro ao listar agenda nativa" }
        } else {
            calendarClient.fetchCalendarList()
                .onSuccess { _calendars.value = it; _feedback.value = "${it.size} calendário(s) carregado(s)" }
                .onFailure { _feedback.value = it.message ?: "Erro ao listar calendários" }
        }
    }

    fun onCalendarPermissionResult(granted: Boolean) {
        _permissionsTick.value++
        if (granted) {
            viewModelScope.launch {
                localCalendarProvider.fetchLocalCalendars().onSuccess { _calendars.value = it }
                syncEngine.syncService(ServiceType.CALENDAR)
                    .onSuccess { _feedback.value = "Agenda sincronizada." }
                    .onFailure { _feedback.value = it.message ?: "Erro ao sincronizar agenda." }
            }
        } else {
            _feedback.value = "Permissão de Agenda negada"
        }
    }

    fun refreshPermissionStates() {
        _permissionsTick.value++
    }

    fun openSpotifyApp() {
        if (!spotifyLocalBridge.openSpotifyApp()) {
            _feedback.value = "Spotify não encontrado neste aparelho"
        }
    }

    fun toggleCalendarId(id: String) = viewModelScope.launch {
        preferencesDataStore.toggleSelectedCalendarId(id)
        syncEngine.syncService(ServiceType.CALENDAR)
            .onFailure { _feedback.value = it.message ?: "Erro ao sincronizar agenda." }
    }

    fun saveRedmineAndTest() = viewModelScope.launch {
        credentials.putSecret(CredentialKeys.REDMINE_BASE_URL, _drafts.value.redmineUrl)
        credentials.putSecret(CredentialKeys.REDMINE_API_KEY, _drafts.value.redmineKey)
        testOne(ServiceType.REDMINE)
    }

    fun loadRedmineSprints() = viewModelScope.launch {
        redmineClient.fetchOpenSprints()
            .onSuccess { list ->
                _redmineSprints.value = list.map { it.id to it.name }
                _feedback.value = "${list.size} sprint(s) aberta(s) encontrada(s)"
            }
            .onFailure { _feedback.value = it.message ?: "Erro ao listar sprints do Redmine" }
    }

    fun selectRedmineSprint(versionId: Int?) = viewModelScope.launch {
        preferencesDataStore.setRedmineSelectedVersionId(versionId)
        _feedback.value = if (versionId == null) {
            "Sprint definida para detecção automática"
        } else {
            "Sprint #$versionId selecionada"
        }
        syncOne(ServiceType.REDMINE)
    }

    fun setRedmineOnlyMyIssues(onlyMine: Boolean) = viewModelScope.launch {
        preferencesDataStore.setRedmineOnlyMyIssues(onlyMine)
        syncOne(ServiceType.REDMINE)
    }

    fun saveMuseAndTest() = viewModelScope.launch {
        credentials.putSecret(CredentialKeys.MUSE_META_API_KEY, _drafts.value.museMetaApiKey)
        credentials.putSecret(CredentialKeys.MUSE_ENDPOINT_URL, _drafts.value.museUrl)
        credentials.putSecret(CredentialKeys.MUSE_AUTH_TOKEN, _drafts.value.museToken)
        testOne(ServiceType.MUSE)
    }

    fun setMuseModel(model: String) = viewModelScope.launch {
        preferencesDataStore.setMuseModel(model)
        _feedback.value = "Modelo Muse: $model"
    }

    fun saveDotAndTest() = viewModelScope.launch {
        credentials.putSecret(CredentialKeys.OPENAI_CHAT_API_KEY, _drafts.value.dotOpenAiApiKey)
        credentials.putSecret(CredentialKeys.DOT_ENDPOINT_URL, _drafts.value.dotUrl)
        credentials.putSecret(CredentialKeys.DOT_AUTH_TOKEN, _drafts.value.dotToken)
        testOne(ServiceType.DOT)
    }

    fun setDotModel(model: String) = viewModelScope.launch {
        preferencesDataStore.setDotModel(model)
        _feedback.value = "Modelo Dot: $model"
    }

    fun startMicrosoftOAuth(context: Context) = viewModelScope.launch {
        val clientId = _drafts.value.microsoftClientId.trim()
        if (clientId.isEmpty()) {
            _feedback.value = "Informe o Application (Client) ID da Microsoft"
            return@launch
        }
        val url = microsoftTodoClient.buildAuthorizeUrl(clientId)
        oauthManager.openAuthUrl(context, url)
        _feedback.value = "Abrindo login Microsoft To Do (Apple Reminders)…"
    }

    fun loadTodoLists() = viewModelScope.launch {
        microsoftTodoClient.fetchLists()
            .onSuccess { list ->
                _todoLists.value = list.map { it.id to it.displayName }
                _feedback.value = "${list.size} lista(s) carregada(s)"
            }
            .onFailure { _feedback.value = it.message ?: "Erro ao listar Microsoft To Do" }
    }

    fun selectTodoList(listId: String?) = viewModelScope.launch {
        preferencesDataStore.setSelectedTodoListId(listId)
        _feedback.value = if (listId == null) "Sincronizando todas as listas" else "Lista de lembretes selecionada"
        syncOne(ServiceType.REMINDERS)
    }

    fun clearLogs() = logger.clear()

    fun setAutoWorkNightMode(enabled: Boolean) = viewModelScope.launch {
        preferencesDataStore.setAutoWorkNightMode(enabled)
    }

    fun setEndOfDayTime(hour: Int, minute: Int) = viewModelScope.launch {
        preferencesDataStore.setEndOfDayTime(hour, minute)
        _feedback.value = "Lembrete Fechar dia: %02d:%02d".format(hour, minute)
    }
}
