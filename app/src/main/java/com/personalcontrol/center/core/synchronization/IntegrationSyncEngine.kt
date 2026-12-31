package com.personalcontrol.center.core.synchronization

import com.personalcontrol.center.core.common.AppLogger
import com.personalcontrol.center.core.common.IdleModeController
import com.personalcontrol.center.core.common.ServiceType
import com.personalcontrol.center.core.common.WorkSchedule
import com.personalcontrol.center.core.database.SyncStatusDao
import com.personalcontrol.center.core.database.SyncStatusEntity
import com.personalcontrol.center.core.datastore.UserPreferencesDataStore
import com.personalcontrol.center.core.security.CredentialKeys
import com.personalcontrol.center.core.security.SecureCredentialStore
import com.personalcontrol.center.integrations.calendar.GoogleCalendarApiClient
import com.personalcontrol.center.integrations.calendar.LocalCalendarProvider
import com.personalcontrol.center.integrations.codex.OpenAiUsageApiClient
import com.personalcontrol.center.integrations.dot.DotBackendClient
import com.personalcontrol.center.integrations.muse.MuseWebhookClient
import com.personalcontrol.center.integrations.redmine.RedmineApiClient
import com.personalcontrol.center.integrations.reminders.MicrosoftTodoApiClient
import com.personalcontrol.center.integrations.spotify.SpotifyApiClient
import com.personalcontrol.center.integrations.spotify.SpotifyLocalMediaBridge
import com.personalcontrol.center.integrations.weather.OpenMeteoWeatherClient
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.supervisorScope
import kotlinx.coroutines.withContext
import java.util.concurrent.ConcurrentHashMap
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class IntegrationSyncEngine @Inject constructor(
    private val syncCoordinator: SyncCoordinator,
    private val syncStatusDao: SyncStatusDao,
    private val credentials: SecureCredentialStore,
    private val preferencesDataStore: UserPreferencesDataStore,
    private val codexClient: OpenAiUsageApiClient,
    private val spotifyClient: SpotifyApiClient,
    private val spotifyLocalBridge: SpotifyLocalMediaBridge,
    private val museClient: MuseWebhookClient,
    private val dotClient: DotBackendClient,
    private val calendarClient: GoogleCalendarApiClient,
    private val localCalendarProvider: LocalCalendarProvider,
    private val redmineClient: RedmineApiClient,
    private val microsoftTodoClient: MicrosoftTodoApiClient,
    private val weatherClient: OpenMeteoWeatherClient,
    private val idleModeController: IdleModeController,
    private val logger: AppLogger,
) {
    private val lastAttemptMs = ConcurrentHashMap<ServiceType, Long>()
    private val inFlight: MutableSet<ServiceType> = ConcurrentHashMap.newKeySet()

    suspend fun isConfigured(service: ServiceType): Boolean = when (service) {
        ServiceType.CODEX -> codexClient.isConfigured()
        ServiceType.SPOTIFY -> spotifyLocalBridge.hasNotificationAccess() || spotifyClient.isConfigured()
        ServiceType.MUSE -> museClient.isConfigured()
        ServiceType.DOT -> dotClient.isConfigured()
        ServiceType.CALENDAR -> localCalendarProvider.hasPermission() || calendarClient.isConfigured()
        ServiceType.REDMINE -> redmineClient.isConfigured()
        ServiceType.REMINDERS -> microsoftTodoClient.isConfigured()
    }

    suspend fun syncService(service: ServiceType): Result<Unit> = withContext(Dispatchers.IO) {
        if (!isConfigured(service)) {
            if (service == ServiceType.REMINDERS) {
                syncStatusDao.upsert(
                    SyncStatusEntity(
                        serviceType = service.name,
                        state = SyncState.SYNCED.name,
                        authState = "LOCAL",
                        lastSyncedAt = System.currentTimeMillis(),
                        nextSyncAt = null,
                        lastError = null,
                        updatedAt = System.currentTimeMillis(),
                    ),
                )
                return@withContext Result.success(Unit)
            }
            syncStatusDao.upsert(
                SyncStatusEntity(
                    serviceType = service.name,
                    state = SyncState.DISCONNECTED.name,
                    authState = "MISSING",
                    lastSyncedAt = null,
                    nextSyncAt = null,
                    lastError = null,
                    updatedAt = System.currentTimeMillis(),
                ),
            )
            return@withContext Result.success(Unit)
        }
        lastAttemptMs[service] = System.currentTimeMillis()
        var outcome: Result<Unit> = Result.success(Unit)
        syncCoordinator.runIsolated(
            service, authStateOverride = "CONNECTED", waitForRunning = service == ServiceType.CALENDAR,
        ) {
            outcome = when (service) {
                ServiceType.CODEX -> codexClient.syncUsage()
                ServiceType.SPOTIFY -> if (spotifyClient.isConfigured()) {
                    spotifyClient.syncPlayback()
                } else {
                    // Local MediaSession pushes live updates automatically via callback
                    Result.success(Unit)
                }
                ServiceType.MUSE -> museClient.syncAlerts()
                ServiceType.DOT -> dotClient.syncRecords()
                ServiceType.CALENDAR -> syncCalendar()
                ServiceType.REDMINE -> redmineClient.syncOpenIssues()
                ServiceType.REMINDERS -> microsoftTodoClient.syncTasks()
            }
            outcome
        }
        outcome
    }

    private suspend fun syncCalendar(): Result<Unit> {
        if (!localCalendarProvider.hasPermission()) return calendarClient.syncUpcomingEvents()
        val native = localCalendarProvider.syncUpcomingEvents()
        if (native.isSuccess) return native
        if (!calendarClient.isConfigured()) return native
        return calendarClient.syncUpcomingEvents()
    }

    suspend fun syncAllConnected() = withContext(Dispatchers.IO) {
        supervisorScope {
            ServiceType.entries.forEach { service ->
                launch {
                    if (isConfigured(service)) syncService(service)
                }
            }
            launch {
                weatherClient.refresh(force = true)
            }
        }
    }

    suspend fun testConnection(service: ServiceType): Result<String> = withContext(Dispatchers.IO) {
        if (service == ServiceType.REMINDERS && !microsoftTodoClient.isConfigured()) {
            return@withContext Result.success("Modo local Room ativo (conecte Microsoft To Do para Apple Reminders)")
        }
        val result = when (service) {
            ServiceType.CODEX -> codexClient.testConnection()
            ServiceType.SPOTIFY -> when {
                spotifyLocalBridge.hasNotificationAccess() && spotifyClient.isConfigured() ->
                    spotifyClient.testConnection().map { "Local ativo + $it" }
                spotifyLocalBridge.hasNotificationAccess() ->
                    Result.success("Spotify local ativo (Acesso às notificações)")
                else -> spotifyClient.testConnection()
            }
            ServiceType.MUSE -> museClient.testConnection()
            ServiceType.DOT -> dotClient.testConnection()
            ServiceType.CALENDAR -> if (localCalendarProvider.hasPermission()) {
                localCalendarProvider.fetchLocalCalendars()
                    .map { "Agenda nativa ativa • ${it.size} calendário(s) (grátis)" }
            } else {
                calendarClient.testConnection()
            }
            ServiceType.REDMINE -> redmineClient.testConnection()
            ServiceType.REMINDERS -> microsoftTodoClient.testConnection()
        }
        val now = System.currentTimeMillis()
        result.onSuccess { msg ->
            logger.info(service.shortName, "Teste OK: $msg")
            syncStatusDao.upsert(
                SyncStatusEntity(
                    serviceType = service.name,
                    state = SyncState.SYNCED.name,
                    authState = "CONNECTED",
                    lastSyncedAt = now,
                    nextSyncAt = null,
                    lastError = null,
                    updatedAt = now,
                ),
            )
        }.onFailure { err ->
            logger.error(service.shortName, "Teste falhou", err)
            syncStatusDao.upsert(
                SyncStatusEntity(
                    serviceType = service.name,
                    state = SyncState.ERROR.name,
                    authState = "CONNECTED",
                    lastSyncedAt = null,
                    nextSyncAt = null,
                    lastError = err.message ?: "Falha no teste",
                    updatedAt = now,
                ),
            )
        }
        result
    }

    suspend fun disconnect(service: ServiceType) {
        when (service) {
            ServiceType.CODEX -> credentials.clearAll(CredentialKeys.OPENAI_ADMIN_API_KEY)
            ServiceType.SPOTIFY -> credentials.clearAll(
                CredentialKeys.SPOTIFY_ACCESS_TOKEN,
                CredentialKeys.SPOTIFY_REFRESH_TOKEN,
            )
            ServiceType.CALENDAR -> credentials.clearAll(
                CredentialKeys.GOOGLE_ACCESS_TOKEN,
                CredentialKeys.GOOGLE_REFRESH_TOKEN,
            )
            ServiceType.REDMINE -> credentials.clearAll(
                CredentialKeys.REDMINE_BASE_URL,
                CredentialKeys.REDMINE_API_KEY,
            )
            ServiceType.MUSE -> credentials.clearAll(
                CredentialKeys.MUSE_META_API_KEY,
                CredentialKeys.MUSE_ENDPOINT_URL,
                CredentialKeys.MUSE_AUTH_TOKEN,
            )
            ServiceType.DOT -> credentials.clearAll(
                CredentialKeys.OPENAI_CHAT_API_KEY,
                CredentialKeys.DOT_ENDPOINT_URL,
                CredentialKeys.DOT_AUTH_TOKEN,
            )
            ServiceType.REMINDERS -> {
                credentials.clearAll(
                    CredentialKeys.MICROSOFT_ACCESS_TOKEN,
                    CredentialKeys.MICROSOFT_REFRESH_TOKEN,
                )
                syncStatusDao.upsert(
                    SyncStatusEntity(
                        serviceType = service.name,
                        state = SyncState.SYNCED.name,
                        authState = "LOCAL",
                        lastSyncedAt = System.currentTimeMillis(),
                        nextSyncAt = null,
                        lastError = null,
                        updatedAt = System.currentTimeMillis(),
                    ),
                )
                logger.info("Lembretes", "Microsoft To Do desconectado (voltou ao modo local)")
                return
            }
        }
        syncStatusDao.upsert(
            SyncStatusEntity(
                serviceType = service.name,
                state = SyncState.DISCONNECTED.name,
                authState = "MISSING",
                lastSyncedAt = null,
                nextSyncAt = null,
                lastError = null,
                updatedAt = System.currentTimeMillis(),
            ),
        )
        logger.info(service.shortName, "Credenciais removidas (cache local preservado)")
    }

    /**
     * Runs lightweight foreground polling ONLY while the Activity is STARTED.
     * In Eco Mode, slows down intervals (3x) and disables rapid Spotify polling.
     */
    suspend fun runForegroundPollingLoop() = withContext(Dispatchers.IO) {
        supervisorScope {
            while (true) {
                // Suspend ALL polling while in ultra-low-power Idle Standby screen
                if (idleModeController.isIdleLocked.value) {
                    delay(15_000L)
                    continue
                }

                val prefs = preferencesDataStore.preferences.first()
                val now = System.currentTimeMillis()
                val multiplier = if (prefs.ecoModeEnabled) 3L else 1L

                ServiceType.entries.forEach { service ->
                    if (prefs.ecoModeEnabled && service == ServiceType.SPOTIFY) return@forEach
                    val baseSec = prefs.syncIntervalsSeconds[service] ?: 0
                    if (service != ServiceType.REMINDERS && baseSec <= 0) return@forEach
                    // Always auto-sync Apple Reminders every 1 minute when connected
                    val intervalMs = if (service == ServiceType.REMINDERS) {
                        60_000L
                    } else if (service == ServiceType.REDMINE) {
                        // Redmine live board: 15s (45s in Eco). Heavy discovery is cached in the client.
                        // Outside work hours (auto Trabalho/Noite) slow down to 5 min.
                        when {
                            prefs.autoWorkNightModeEnabled &&
                                !WorkSchedule.isWorkTime(now, prefs.workStartHour, prefs.workEndHour) ->
                                REDMINE_OFF_HOURS_INTERVAL_MS
                            prefs.ecoModeEnabled -> REDMINE_ECO_INTERVAL_MS
                            else -> REDMINE_LIVE_INTERVAL_MS
                        }
                    } else {
                        baseSec * 1_000L * multiplier
                    }
                    val last = lastAttemptMs[service] ?: 0L
                    if (now - last >= intervalMs && inFlight.add(service)) {
                        launch {
                            try {
                                if (isConfigured(service)) {
                                    syncService(service)
                                }
                            } finally {
                                inFlight.remove(service)
                            }
                        }
                    }
                }
                launch { weatherClient.refresh(force = false) }
                delay(5_000L)
            }
        }
    }

    private companion object {
        const val REDMINE_LIVE_INTERVAL_MS = 15_000L
        const val REDMINE_ECO_INTERVAL_MS = 45_000L
        const val REDMINE_OFF_HOURS_INTERVAL_MS = 5 * 60_000L
    }
}
