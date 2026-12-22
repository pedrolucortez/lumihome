package com.personalcontrol.center.data.repository

import com.personalcontrol.center.core.common.ServiceType
import com.personalcontrol.center.core.database.CodexDao
import com.personalcontrol.center.core.database.CodexUsageEntity
import com.personalcontrol.center.core.database.DotDao
import com.personalcontrol.center.core.database.MuseDao
import com.personalcontrol.center.core.database.SyncStatusDao
import com.personalcontrol.center.core.database.WidgetConfigDao
import com.personalcontrol.center.core.datastore.UserPreferencesDataStore
import com.personalcontrol.center.core.synchronization.SyncState
import com.personalcontrol.center.domain.model.CodexDataSource
import com.personalcontrol.center.domain.model.CodexExecution
import com.personalcontrol.center.domain.model.CodexUsageSummary
import com.personalcontrol.center.domain.model.DotRecord
import com.personalcontrol.center.domain.model.MuseAlert
import com.personalcontrol.center.domain.model.ServiceSyncStatus
import com.personalcontrol.center.domain.model.WidgetOverviewItem
import com.personalcontrol.center.integrations.codex.CodexJsonlParser
import com.personalcontrol.center.integrations.dot.ChatGptExportParser
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import java.time.LocalDate
import java.time.ZoneId
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class WidgetOverviewRepository @Inject constructor(
    private val preferencesDataStore: UserPreferencesDataStore,
    private val widgetConfigDao: WidgetConfigDao,
    private val syncStatusDao: SyncStatusDao,
) {
    fun observeWidgets(): Flow<List<WidgetOverviewItem>> = combine(
        preferencesDataStore.preferences,
        syncStatusDao.observeAll(),
    ) { prefs, syncEntities ->
        val syncMap = syncEntities.associateBy { it.serviceType }
        ServiceType.entries.sortedBy { it.defaultOrder }.map { service ->
            val sync = syncMap[service.name]
            val state = sync?.state?.let { saved ->
                SyncState.entries.firstOrNull { it.name == saved }
            } ?: if (service.isLocalOnly) SyncState.SYNCED else SyncState.DISCONNECTED
            WidgetOverviewItem(
                service = service,
                isVisible = service in prefs.visibleWidgets,
                syncStatus = ServiceSyncStatus(
                    service = service,
                    state = state,
                    authState = sync?.authState ?: if (service.isLocalOnly) "LOCAL" else "MISSING",
                    lastSyncedAt = sync?.lastSyncedAt,
                    lastError = sync?.lastError,
                ),
            )
        }
    }

    /**
     * Toggles widget visibility in DataStore and Room metadata WITHOUT disconnecting
     * the underlying integration or deleting any cached data.
     */
    suspend fun setWidgetVisible(service: ServiceType, visible: Boolean) {
        preferencesDataStore.setWidgetVisible(service, visible)
        widgetConfigDao.setVisible(service.name, visible, System.currentTimeMillis())
    }
}

@Singleton
class CodexRepository @Inject constructor(
    private val codexDao: CodexDao,
    private val preferencesDataStore: UserPreferencesDataStore,
) {
    fun observeSummary(): Flow<CodexUsageSummary> = combine(
        codexDao.observeUsage(),
        preferencesDataStore.preferences,
    ) { usageEntities, prefs ->
        val daily = usageEntities.firstOrNull { it.periodType == "DAILY" }
        val weekly = usageEntities.firstOrNull { it.periodType == "WEEKLY" }
        val source = when (daily?.sourceType ?: weekly?.sourceType) {
            "REAL_API" -> CodexDataSource.REAL_API
            "LOCAL_JSONL" -> CodexDataSource.LOCAL_JSONL
            "CONFIGURED" -> CodexDataSource.CONFIGURED
            else -> CodexDataSource.UNAVAILABLE
        }
        CodexUsageSummary(
            dailyUsedMinutes = daily?.usedMinutes ?: 0,
            dailyLimitMinutes = prefs.codexDailyLimitMinutes,
            weeklyUsedMinutes = weekly?.usedMinutes ?: 0,
            weeklyLimitMinutes = prefs.codexWeeklyLimitMinutes,
            dailyTokensUsed = daily?.tokensUsed ?: 0L,
            dailyTokenGoal = prefs.codexDailyTokenGoal,
            weeklyTokensUsed = weekly?.tokensUsed ?: 0L,
            weeklyTokenGoal = prefs.codexWeeklyTokenGoal,
            dailyCostUsd = daily?.costUsd,
            source = source,
            lastUpdatedMs = daily?.updatedAt ?: weekly?.updatedAt,
        )
    }

    fun observeExecutions(): Flow<List<CodexExecution>> =
        codexDao.observeExecutions(limit = 100).map { entities ->
            entities.map { entity ->
                CodexExecution(
                    id = entity.id,
                    sessionName = entity.sessionName,
                    model = entity.model,
                    startedAt = entity.startedAt,
                    durationSeconds = entity.durationSeconds,
                    inputTokens = entity.inputTokens,
                    outputTokens = entity.outputTokens,
                    status = entity.status,
                    summary = entity.summary,
                    sourceType = when (entity.sourceType) {
                        "REAL_API" -> CodexDataSource.REAL_API
                        "LOCAL_JSONL" -> CodexDataSource.LOCAL_JSONL
                        else -> CodexDataSource.CONFIGURED
                    },
                )
            }
        }

    suspend fun updateLimits(dailyMinutes: Int, weeklyMinutes: Int) {
        preferencesDataStore.setCodexLimits(dailyMinutes, weeklyMinutes)
    }

    suspend fun importJsonlSession(fileName: String, content: String): Result<Int> = runCatching {
        val parsed = CodexJsonlParser.parseSession(fileName, content)
            ?: error("Nenhum evento válido encontrado em $fileName.")
        codexDao.upsertExecutions(listOf(parsed))
        recalculateLocalAggregates()
        1
    }

    private suspend fun recalculateLocalAggregates() {
        val executions = codexDao.observeExecutions(limit = 500).first()
        val now = System.currentTimeMillis()
        val zone = ZoneId.systemDefault()
        val startOfToday = LocalDate.now(zone).atStartOfDay(zone).toInstant().toEpochMilli()
        val startOfWeek = LocalDate.now(zone).minusDays(6).atStartOfDay(zone).toInstant().toEpochMilli()
        val prefs = preferencesDataStore.preferences.first()

        val dailyExecs = executions.filter { it.startedAt >= startOfToday }
        val weeklyExecs = executions.filter { it.startedAt >= startOfWeek }

        val dailyMinutes = dailyExecs.sumOf { it.durationSeconds } / 60
        val weeklyMinutes = weeklyExecs.sumOf { it.durationSeconds } / 60
        val dailyTokens = dailyExecs.sumOf { (it.inputTokens ?: 0L) + (it.outputTokens ?: 0L) }
        val weeklyTokens = weeklyExecs.sumOf { (it.inputTokens ?: 0L) + (it.outputTokens ?: 0L) }

        codexDao.upsertUsage(
            listOf(
                CodexUsageEntity(
                    id = "DAILY",
                    periodType = "DAILY",
                    usedMinutes = dailyMinutes,
                    limitMinutes = prefs.codexDailyLimitMinutes,
                    tokensUsed = dailyTokens,
                    tokenLimit = prefs.codexDailyTokenGoal,
                    costUsd = null,
                    sourceType = "LOCAL_JSONL",
                    updatedAt = now,
                ),
                CodexUsageEntity(
                    id = "WEEKLY",
                    periodType = "WEEKLY",
                    usedMinutes = weeklyMinutes,
                    limitMinutes = prefs.codexWeeklyLimitMinutes,
                    tokensUsed = weeklyTokens,
                    tokenLimit = prefs.codexWeeklyTokenGoal,
                    costUsd = null,
                    sourceType = "LOCAL_JSONL",
                    updatedAt = now,
                ),
            ),
        )
    }
}

@Singleton
class MuseRepository @Inject constructor(
    private val museDao: MuseDao,
) {
    fun observeAlerts(): Flow<List<MuseAlert>> = museDao.observeAlerts(limit = 200).map { list ->
        list.map {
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
        }
    }

    suspend fun setRead(id: String, isRead: Boolean) {
        museDao.setRead(id, isRead, System.currentTimeMillis())
    }

    suspend fun markAllRead(unreadIds: List<String>) {
        val now = System.currentTimeMillis()
        unreadIds.forEach { museDao.setRead(it, true, now) }
    }
}

@Singleton
class DotRepository @Inject constructor(
    private val dotDao: DotDao,
) {
    fun observeRecords(): Flow<List<DotRecord>> = dotDao.observeRecords(limit = 200).map { list ->
        list.map {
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
        }
    }

    suspend fun setRead(id: String, isRead: Boolean) {
        dotDao.setRead(id, isRead, System.currentTimeMillis())
    }

    suspend fun importChatGptExport(content: String): Result<Int> = runCatching {
        val records = ChatGptExportParser.parseConversationsJson(content)
        if (records.isEmpty()) error("Nenhuma conversa válida encontrada no arquivo JSON.")
        dotDao.upsertRecords(records)
        records.size
    }
}
