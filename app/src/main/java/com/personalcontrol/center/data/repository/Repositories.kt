package com.personalcontrol.center.data.repository

import com.personalcontrol.center.core.common.AppLogger
import com.personalcontrol.center.core.common.ServiceType
import com.personalcontrol.center.core.database.CalendarDao
import com.personalcontrol.center.core.database.CodexDao
import com.personalcontrol.center.core.database.DotDao
import com.personalcontrol.center.core.database.MuseDao
import com.personalcontrol.center.core.database.RedmineDao
import com.personalcontrol.center.core.database.ReminderDao
import com.personalcontrol.center.core.database.ReminderEntity
import com.personalcontrol.center.core.database.SpotifyDao
import com.personalcontrol.center.core.database.SyncStatusDao
import com.personalcontrol.center.core.datastore.UserPreferencesDataStore
import com.personalcontrol.center.core.synchronization.SyncState
import com.personalcontrol.center.domain.model.CalendarEvent
import com.personalcontrol.center.domain.model.CodexDataSource
import com.personalcontrol.center.domain.model.CodexUsageSummary
import com.personalcontrol.center.domain.model.DashboardSnapshot
import com.personalcontrol.center.domain.model.DotRecord
import com.personalcontrol.center.domain.model.MuseAlert
import com.personalcontrol.center.domain.model.RedmineIssue
import com.personalcontrol.center.domain.model.Reminder
import com.personalcontrol.center.domain.model.ReminderPriority
import com.personalcontrol.center.domain.model.ServiceSyncStatus
import com.personalcontrol.center.domain.model.SpotifyPlayback
import com.personalcontrol.center.integrations.reminders.MicrosoftTodoApiClient
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.combine
import java.time.LocalDate
import java.time.ZoneId
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class DashboardRepository @Inject constructor(
    private val codexDao: CodexDao,
    private val spotifyDao: SpotifyDao,
    private val museDao: MuseDao,
    private val dotDao: DotDao,
    private val calendarDao: CalendarDao,
    private val redmineDao: RedmineDao,
    private val reminderDao: ReminderDao,
    private val syncStatusDao: SyncStatusDao,
    private val preferencesDataStore: UserPreferencesDataStore,
) {
    fun observeDashboard(): Flow<DashboardSnapshot> {
        val startOfTodayMs = LocalDate.now()
            .atStartOfDay(ZoneId.systemDefault())
            .toInstant()
            .toEpochMilli()

        val coreFlow = combine(
            codexDao.observeUsage(),
            spotifyDao.observePlayback(),
            museDao.observeAlerts(limit = 5),
            museDao.observeTotalCount(),
            museDao.observeUnreadCount(),
        ) { codexUsage, spotify, museAlerts, museTotal, museUnread ->
            CoreBundle(codexUsage, spotify, museAlerts, museTotal, museUnread)
        }

        val productivityFlow = combine(
            dotDao.observeRecords(limit = 5),
            dotDao.observeUnreadCount(),
            calendarDao.observeUpcoming(fromMs = startOfTodayMs - 3L * 86_400_000L, limit = 120),
            redmineDao.observeIssues(),
            reminderDao.observeAll(),
        ) { dotRecords, dotUnread, events, issues, reminders ->
            ProductivityBundle(dotRecords, dotUnread, events, issues, reminders)
        }

        return combine(
            coreFlow,
            productivityFlow,
            syncStatusDao.observeAll(),
            preferencesDataStore.preferences,
        ) { core, prod, syncEntities, prefs ->
            val daily = core.codexUsage.firstOrNull { it.periodType == "DAILY" }
            val weekly = core.codexUsage.firstOrNull { it.periodType == "WEEKLY" }
            val codexSource = when (daily?.sourceType ?: weekly?.sourceType) {
                "REAL_API" -> CodexDataSource.REAL_API
                "LOCAL_JSONL" -> CodexDataSource.LOCAL_JSONL
                "CONFIGURED" -> CodexDataSource.CONFIGURED
                else -> CodexDataSource.UNAVAILABLE
            }

            val statusMap = syncEntities.mapNotNull { entity ->
                val type = ServiceType.entries.firstOrNull { it.name == entity.serviceType }
                    ?: return@mapNotNull null
                val state = SyncState.entries.firstOrNull { it.name == entity.state }
                    ?: SyncState.DISCONNECTED
                type to ServiceSyncStatus(
                    service = type,
                    state = state,
                    authState = entity.authState,
                    lastSyncedAt = entity.lastSyncedAt,
                    lastError = entity.lastError,
                )
            }.toMap()

            DashboardSnapshot(
                codex = CodexUsageSummary(
                    dailyUsedMinutes = daily?.usedMinutes ?: 0,
                    dailyLimitMinutes = prefs.codexDailyLimitMinutes,
                    weeklyUsedMinutes = weekly?.usedMinutes ?: 0,
                    weeklyLimitMinutes = prefs.codexWeeklyLimitMinutes,
                    dailyTokensUsed = daily?.tokensUsed ?: 0L,
                    dailyTokenGoal = prefs.codexDailyTokenGoal,
                    weeklyTokensUsed = weekly?.tokensUsed ?: 0L,
                    weeklyTokenGoal = prefs.codexWeeklyTokenGoal,
                    dailyCostUsd = daily?.costUsd,
                    source = codexSource,
                    lastUpdatedMs = daily?.updatedAt ?: weekly?.updatedAt,
                ),
                spotify = core.spotify?.let {
                    SpotifyPlayback(
                        trackId = it.trackId,
                        trackName = it.trackName,
                        artistName = it.artistName,
                        albumName = it.albumName,
                        albumArtUrl = it.albumArtUrl,
                        durationMs = it.durationMs,
                        progressMs = it.progressMs,
                        isPlaying = it.isPlaying,
                        deviceName = it.deviceName,
                        deviceVolumePercent = it.deviceVolumePercent,
                        isPremiumAccount = it.isPremiumAccount,
                        syncedAt = it.syncedAt,
                    )
                },
                museAlerts = core.museAlerts.map {
                    MuseAlert(
                        id = it.id,
                        title = it.title,
                        preview = it.preview,
                        fullDescription = it.fullDescription,
                        category = it.category,
                        source = it.source,
                        sourceUrl = it.sourceUrl,
                        createdAt = it.createdAt,
                        isRead = it.isRead,
                    )
                },
                museTotalCount = core.museTotal,
                museUnreadCount = core.museUnread,
                dotRecords = prod.dotRecords.map {
                    DotRecord(
                        id = it.id,
                        title = it.title,
                        summary = it.summary,
                        transcript = it.transcript,
                        audioUrl = it.audioUrl,
                        audioDurationMs = it.audioDurationMs,
                        tags = it.tagsCsv.split(",").map(String::trim).filter(String::isNotEmpty),
                        createdAt = it.createdAt,
                        isRead = it.isRead,
                    )
                },
                dotUnreadCount = prod.dotUnread,
                calendarEvents = prod.events.map {
                    CalendarEvent(
                        id = it.id,
                        calendarName = it.calendarName,
                        title = it.title,
                        location = it.location,
                        meetingLink = it.meetingLink,
                        startTimeMs = it.startTimeMs,
                        endTimeMs = it.endTimeMs,
                        isAllDay = it.isAllDay,
                        isImportant = it.isImportant,
                    )
                },
                redmineIssues = prod.issues
                    .let { list ->
                        if (prefs.redmineOnlyMyIssues) list.filter { it.isAssignedToMe } else list
                    }
                    .map {
                        RedmineIssue(
                            id = it.id,
                            projectName = it.projectName,
                            subject = it.subject,
                            statusName = it.statusName,
                            priorityName = it.priorityName,
                            priorityWeight = it.priorityWeight,
                            assignedToName = it.assignedToName,
                            dueDateMs = it.dueDateMs,
                            doneRatio = it.doneRatio,
                            issueUrl = it.issueUrl,
                            versionName = it.versionName,
                            isAssignedToMe = it.isAssignedToMe,
                            hasUnreadActivity = it.hasUnreadActivity,
                            isWatchedByMe = it.isWatchedByMe,
                            projectId = it.projectId,
                        )
                    },
                redmineSprintName = prefs.redmineActiveSprintName,
                redmineSprintDueDate = prefs.redmineActiveSprintDueDate,
                redmineSprintClosedCount = prefs.redmineSprintClosedCount,
                redmineLoggedTodayHours = prefs.redmineLoggedTodayHours,
                redmineLoggedWeekHours = prefs.redmineLoggedWeekHours,
                redmineDailyHoursGoal = prefs.redmineDailyHoursGoal,
                reminders = prod.reminders.map { it.toDomain() },
                syncStatuses = statusMap,
            )
        }
    }

    private data class CoreBundle(
        val codexUsage: List<com.personalcontrol.center.core.database.CodexUsageEntity>,
        val spotify: com.personalcontrol.center.core.database.SpotifyPlaybackEntity?,
        val museAlerts: List<com.personalcontrol.center.core.database.MuseAlertEntity>,
        val museTotal: Int,
        val museUnread: Int,
    )

    private data class ProductivityBundle(
        val dotRecords: List<com.personalcontrol.center.core.database.DotRecordEntity>,
        val dotUnread: Int,
        val events: List<com.personalcontrol.center.core.database.CalendarEventEntity>,
        val issues: List<com.personalcontrol.center.core.database.RedmineIssueEntity>,
        val reminders: List<ReminderEntity>,
    )
}

@Singleton
class ReminderRepository @Inject constructor(
    private val reminderDao: ReminderDao,
    private val microsoftTodoClient: MicrosoftTodoApiClient,
    private val logger: AppLogger,
) {
    fun observeAll(): Flow<List<Reminder>> =
        reminderDao.observeAll().let { flow ->
            combine(flow) { array -> array[0].map { it.toDomain() } }
        }

    suspend fun save(reminder: Reminder): Long {
        val now = System.currentTimeMillis()
        val localId = reminderDao.upsert(
            ReminderEntity(
                id = reminder.id,
                title = reminder.title.trim(),
                description = reminder.description.trim(),
                dueDateMs = reminder.dueDateMs,
                dueTimeLabel = reminder.dueTimeLabel?.trim()?.takeIf(String::isNotEmpty),
                priority = reminder.priority.name,
                category = reminder.category.trim().ifEmpty { "Pessoal" },
                isCompleted = reminder.isCompleted,
                completedAt = if (reminder.isCompleted) now else null,
                createdAt = if (reminder.id == 0L) now else reminder.createdAt,
                updatedAt = now,
                remoteId = reminder.remoteId,
                remoteListId = reminder.remoteListId,
            ),
        )
        if (reminder.id == 0L && reminder.remoteId == null && microsoftTodoClient.isConfigured()) {
            microsoftTodoClient.createTask(
                title = reminder.title,
                description = reminder.description,
                priority = reminder.priority,
                dueDateMs = reminder.dueDateMs,
            ).onSuccess { (listId, taskId) ->
                reminderDao.attachRemoteIds(localId, taskId, listId, System.currentTimeMillis())
            }.onFailure { err ->
                logger.warn("Lembretes", "Criado localmente; falha ao enviar para Apple/MS: ${err.message}")
            }
        }
        return localId
    }

    suspend fun toggleCompleted(id: Long, currentlyCompleted: Boolean) {
        val now = System.currentTimeMillis()
        val next = !currentlyCompleted
        reminderDao.setCompleted(
            id = id,
            completed = next,
            completedAt = if (next) now else null,
            updatedAt = now,
        )
        val existing = reminderDao.getById(id)
        if (existing?.remoteId != null && existing.remoteListId != null && microsoftTodoClient.isConfigured()) {
            microsoftTodoClient.updateTaskCompleted(existing.remoteListId, existing.remoteId, next)
                .onFailure { err ->
                    logger.warn("Lembretes", "Alterado localmente; falha ao atualizar Apple/MS: ${err.message}")
                }
        }
    }

    suspend fun delete(id: Long) {
        val existing = reminderDao.getById(id)
        reminderDao.deleteById(id)
        if (existing?.remoteId != null && existing.remoteListId != null && microsoftTodoClient.isConfigured()) {
            microsoftTodoClient.deleteTask(existing.remoteListId, existing.remoteId)
                .onFailure { err ->
                    logger.warn("Lembretes", "Excluído localmente; falha ao excluir Apple/MS: ${err.message}")
                }
        }
    }

    suspend fun cleanupLegacySeedReminders() {
        reminderDao.deleteLocalByTitles(
            listOf(
                "Configurar integrações em Ajustes",
                "Revisar limites do Codex (5h / semanal)",
            ),
        )
    }
}

private fun ReminderEntity.toDomain(): Reminder = Reminder(
    id = id,
    title = title,
    description = description,
    dueDateMs = dueDateMs,
    dueTimeLabel = dueTimeLabel,
    priority = ReminderPriority.entries.firstOrNull { it.name == priority } ?: ReminderPriority.MEDIUM,
    category = category,
    isCompleted = isCompleted,
    createdAt = createdAt,
    remoteId = remoteId,
    remoteListId = remoteListId,
)
