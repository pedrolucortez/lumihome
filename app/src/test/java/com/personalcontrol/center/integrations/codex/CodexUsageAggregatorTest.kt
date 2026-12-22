package com.personalcontrol.center.integrations.codex

import com.personalcontrol.center.core.database.CodexExecutionEntity
import com.personalcontrol.center.core.database.CodexUsageEntity
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate
import java.time.ZoneId

class CodexUsageAggregatorTest {
    private val zone: ZoneId = ZoneId.of("America/Sao_Paulo")
    private val now = System.currentTimeMillis()
    private val startOfToday = LocalDate.now(zone).atStartOfDay(zone).toInstant().toEpochMilli()

    private fun exec(id: String, startedAt: Long, seconds: Int, input: Long?, output: Long?) = CodexExecutionEntity(
        id = id,
        sessionName = id,
        model = "gpt",
        startedAt = startedAt,
        durationSeconds = seconds,
        inputTokens = input,
        outputTokens = output,
        status = "Concluído",
        summary = "",
        sourceType = "LOCAL_JSONL",
        updatedAt = now,
    )

    private fun api(id: String, tokens: Long, cost: Double? = null) = CodexUsageEntity(
        id = id,
        periodType = id,
        usedMinutes = 0,
        limitMinutes = 0,
        tokensUsed = tokens,
        tokenLimit = 0,
        costUsd = cost,
        sourceType = "REAL_API",
        updatedAt = now,
    )

    private fun aggregate(
        executions: List<CodexExecutionEntity>,
        apiDaily: CodexUsageEntity? = null,
        apiWeekly: CodexUsageEntity? = null,
    ) = CodexUsageAggregator.aggregate(
        executions = executions,
        apiDaily = apiDaily,
        apiWeekly = apiWeekly,
        dailyLimitMinutes = 300,
        weeklyLimitMinutes = 2100,
        dailyTokenGoal = 500_000L,
        weeklyTokenGoal = 3_000_000L,
        nowMs = now,
        zone = zone,
    )

    @Test
    fun apiSyncKeepsImportedLocalMinutes() {
        val executions = listOf(
            exec("a", startOfToday + 60_000L, seconds = 90 * 60, input = 1_000, output = 500),
            exec("b", startOfToday - 2 * 86_400_000L, seconds = 30 * 60, input = 2_000, output = 0),
        )
        // API says zero tokens (ChatGPT-plan Codex never shows up in the org API).
        val rows = aggregate(executions, apiDaily = api(CODEX_API_DAILY_ID, 0), apiWeekly = api(CODEX_API_WEEKLY_ID, 0))

        val daily = rows.single { it.periodType == "DAILY" }
        val weekly = rows.single { it.periodType == "WEEKLY" }
        assertEquals(90, daily.usedMinutes)
        assertEquals(120, weekly.usedMinutes)
        assertEquals(1_500L, daily.tokensUsed)
        assertEquals(3_500L, weekly.tokensUsed)
        assertEquals("LOCAL_JSONL", daily.sourceType)
    }

    @Test
    fun overlappingTokensAreNotCountedTwice() {
        val executions = listOf(exec("a", startOfToday + 1_000L, seconds = 60, input = 800, output = 200))
        val rows = aggregate(
            executions,
            apiDaily = api(CODEX_API_DAILY_ID, 5_000, cost = 1.25),
            apiWeekly = api(CODEX_API_WEEKLY_ID, 9_000),
        )
        val daily = rows.single { it.periodType == "DAILY" }
        assertEquals(5_000L, daily.tokensUsed)
        assertEquals(1.25, daily.costUsd!!, 0.0)
        assertEquals(9_000L, rows.single { it.periodType == "WEEKLY" }.tokensUsed)
    }

    @Test
    fun apiOnlyReportsTokensAndNeverMinutes() {
        val rows = aggregate(
            emptyList(),
            apiDaily = api(CODEX_API_DAILY_ID, 1_234),
            apiWeekly = api(CODEX_API_WEEKLY_ID, 4_321),
        )
        val daily = rows.single { it.periodType == "DAILY" }
        assertEquals(0, daily.usedMinutes)
        assertEquals(1_234L, daily.tokensUsed)
        assertEquals("REAL_API", daily.sourceType)
        assertEquals(4_321L, rows.single { it.periodType == "WEEKLY" }.tokensUsed)
    }

    @Test
    fun nothingConnectedWritesNothing() {
        assertTrue(aggregate(emptyList()).isEmpty())
    }

    @Test
    fun missingTokenCountsInLocalSessionsStayZero() {
        val rows = aggregate(listOf(exec("a", startOfToday + 1_000L, seconds = 600, input = null, output = null)))
        val daily = rows.single { it.periodType == "DAILY" }
        assertEquals(10, daily.usedMinutes)
        assertEquals(0L, daily.tokensUsed)
        assertNull(daily.costUsd)
    }
}
