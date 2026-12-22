package com.personalcontrol.center.integrations.codex

import com.personalcontrol.center.core.database.CodexDao
import com.personalcontrol.center.core.database.CodexExecutionEntity
import com.personalcontrol.center.core.database.CodexUsageEntity
import com.personalcontrol.center.core.datastore.UserPreferencesDataStore
import kotlinx.coroutines.flow.first
import java.time.LocalDate
import java.time.ZoneId
import javax.inject.Inject
import javax.inject.Singleton

/** Rows holding the raw OpenAI API snapshot. They are not read by the UI (periodType != DAILY/WEEKLY). */
const val CODEX_API_DAILY_ID = "API_DAILY"
const val CODEX_API_WEEKLY_ID = "API_WEEKLY"

/**
 * Builds the DAILY/WEEKLY rows the widgets read from the two real sources:
 *  - the OpenAI Admin Usage API (tokens + cost, never minutes), and
 *  - Codex CLI `rollout-*.jsonl` sessions imported locally (minutes + tokens).
 *
 * Before this class each source wrote the same DAILY/WEEKLY rows on its own, so every API
 * sync (every few minutes) replaced the imported minutes/tokens with zeros.
 */
object CodexUsageAggregator {
    fun aggregate(
        executions: List<CodexExecutionEntity>,
        apiDaily: CodexUsageEntity?,
        apiWeekly: CodexUsageEntity?,
        dailyLimitMinutes: Int,
        weeklyLimitMinutes: Int,
        dailyTokenGoal: Long,
        weeklyTokenGoal: Long,
        nowMs: Long,
        zone: ZoneId = ZoneId.systemDefault(),
    ): List<CodexUsageEntity> {
        val hasLocal = executions.isNotEmpty()
        if (!hasLocal && apiDaily == null && apiWeekly == null) return emptyList()

        val today = LocalDate.now(zone)
        val startOfToday = today.atStartOfDay(zone).toInstant().toEpochMilli()
        val startOfWeek = today.minusDays(6).atStartOfDay(zone).toInstant().toEpochMilli()

        val dailyExecs = executions.filter { it.startedAt >= startOfToday }
        val weeklyExecs = executions.filter { it.startedAt >= startOfWeek }

        fun tokensOf(list: List<CodexExecutionEntity>) =
            list.sumOf { (it.inputTokens ?: 0L) + (it.outputTokens ?: 0L) }

        // Both sources measure real tokens; when they overlap (CLI using an API key) the larger
        // value is kept instead of adding them twice.
        val dailyTokens = maxOf(apiDaily?.tokensUsed ?: 0L, tokensOf(dailyExecs))
        val weeklyTokens = maxOf(apiWeekly?.tokensUsed ?: 0L, tokensOf(weeklyExecs))
        val source = if (hasLocal) "LOCAL_JSONL" else "REAL_API"

        return listOf(
            CodexUsageEntity(
                id = "DAILY",
                periodType = "DAILY",
                usedMinutes = dailyExecs.sumOf { it.durationSeconds } / 60,
                limitMinutes = dailyLimitMinutes,
                tokensUsed = dailyTokens,
                tokenLimit = dailyTokenGoal,
                costUsd = apiDaily?.costUsd,
                sourceType = source,
                updatedAt = nowMs,
            ),
            CodexUsageEntity(
                id = "WEEKLY",
                periodType = "WEEKLY",
                usedMinutes = weeklyExecs.sumOf { it.durationSeconds } / 60,
                limitMinutes = weeklyLimitMinutes,
                tokensUsed = weeklyTokens,
                tokenLimit = weeklyTokenGoal,
                costUsd = null,
                sourceType = source,
                updatedAt = nowMs,
            ),
        )
    }
}

/** Recomputes DAILY/WEEKLY from whatever is stored; call after any source writes new data. */
@Singleton
class CodexUsageRecalculator @Inject constructor(
    private val codexDao: CodexDao,
    private val preferencesDataStore: UserPreferencesDataStore,
) {
    suspend fun recalculate() {
        val executions = codexDao.observeExecutions(limit = 500).first()
        val stored = codexDao.observeUsage().first()
        val prefs = preferencesDataStore.preferences.first()
        val rows = CodexUsageAggregator.aggregate(
            executions = executions,
            apiDaily = stored.firstOrNull { it.id == CODEX_API_DAILY_ID },
            apiWeekly = stored.firstOrNull { it.id == CODEX_API_WEEKLY_ID },
            dailyLimitMinutes = prefs.codexDailyLimitMinutes,
            weeklyLimitMinutes = prefs.codexWeeklyLimitMinutes,
            dailyTokenGoal = prefs.codexDailyTokenGoal,
            weeklyTokenGoal = prefs.codexWeeklyTokenGoal,
            nowMs = System.currentTimeMillis(),
        )
        if (rows.isNotEmpty()) codexDao.upsertUsage(rows)
    }
}
