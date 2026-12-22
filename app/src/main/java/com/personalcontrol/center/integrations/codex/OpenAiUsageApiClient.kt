package com.personalcontrol.center.integrations.codex

import com.personalcontrol.center.core.database.CodexDao
import com.personalcontrol.center.core.database.CodexUsageEntity
import com.personalcontrol.center.core.datastore.UserPreferencesDataStore
import com.personalcontrol.center.core.security.CredentialKeys
import com.personalcontrol.center.core.security.SecureCredentialStore
import io.ktor.client.HttpClient
import io.ktor.client.call.body
import io.ktor.client.request.get
import io.ktor.client.request.header
import io.ktor.client.request.parameter
import io.ktor.http.HttpHeaders
import io.ktor.http.HttpStatusCode
import io.ktor.http.isSuccess
import kotlinx.coroutines.flow.first
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneOffset
import javax.inject.Inject
import javax.inject.Singleton

@Serializable
private data class OpenAiUsageResult(
    @SerialName("input_tokens") val inputTokens: Long = 0L,
    @SerialName("output_tokens") val outputTokens: Long = 0L,
)

@Serializable
private data class OpenAiUsageBucket(
    @SerialName("start_time") val startTime: Long = 0L,
    val results: List<OpenAiUsageResult> = emptyList(),
)

@Serializable
private data class OpenAiUsageResponse(val data: List<OpenAiUsageBucket> = emptyList())

@Serializable
private data class OpenAiCostAmount(val value: Double = 0.0)

@Serializable
private data class OpenAiCostResult(val amount: OpenAiCostAmount? = null)

@Serializable
private data class OpenAiCostBucket(
    @SerialName("start_time") val startTime: Long = 0L,
    val results: List<OpenAiCostResult> = emptyList(),
)

@Serializable
private data class OpenAiCostsResponse(val data: List<OpenAiCostBucket> = emptyList())

/**
 * Fetches real organization token consumption and costs from the official OpenAI
 * Admin Usage/Costs API. Does NOT estimate subscription 5h/weekly time quotas
 * (which are not exposed via public API).
 */
@Singleton
class OpenAiUsageApiClient @Inject constructor(
    private val httpClient: HttpClient,
    private val credentials: SecureCredentialStore,
    private val codexDao: CodexDao,
    private val preferencesDataStore: UserPreferencesDataStore,
    private val recalculator: CodexUsageRecalculator,
) {
    suspend fun isConfigured(): Boolean = credentials.hasSecret(CredentialKeys.OPENAI_ADMIN_API_KEY)

    suspend fun testConnection(): Result<String> = runCatching {
        val apiKey = requireKey()
        val startEpoch = Instant.now().minusSeconds(86_400L).epochSecond
        val response = httpClient.get("https://api.openai.com/v1/organization/usage/completions") {
            header(HttpHeaders.Authorization, "Bearer $apiKey")
            parameter("start_time", startEpoch)
            parameter("bucket_width", "1d")
        }
        when (response.status) {
            HttpStatusCode.Forbidden -> error("Chave sem permissão Admin (use OpenAI Admin Key).")
            HttpStatusCode.Unauthorized -> error("Chave OpenAI inválida.")
            else -> if (!response.status.isSuccess()) error("OpenAI HTTP ${response.status.value}")
        }
        "OpenAI Usage API conectada"
    }

    suspend fun syncUsage(): Result<Unit> = runCatching {
        val apiKey = requireKey()
        val startOfWeek = LocalDate.now(ZoneOffset.UTC).minusDays(6).atStartOfDay().toEpochSecond(ZoneOffset.UTC)
        val startOfToday = LocalDate.now(ZoneOffset.UTC).atStartOfDay().toEpochSecond(ZoneOffset.UTC)

        val usageResp = httpClient.get("https://api.openai.com/v1/organization/usage/completions") {
            header(HttpHeaders.Authorization, "Bearer $apiKey")
            parameter("start_time", startOfWeek)
            parameter("bucket_width", "1d")
        }
        if (!usageResp.status.isSuccess()) error("OpenAI Usage HTTP ${usageResp.status.value}")
        val buckets = usageResp.body<OpenAiUsageResponse>().data
        val weeklyTokens = buckets.sumOf { b -> b.results.sumOf { it.inputTokens + it.outputTokens } }
        val dailyTokens = buckets.filter { it.startTime >= startOfToday }
            .sumOf { b -> b.results.sumOf { it.inputTokens + it.outputTokens } }

        val dailyCost = runCatching {
            val costResp = httpClient.get("https://api.openai.com/v1/organization/costs") {
                header(HttpHeaders.Authorization, "Bearer $apiKey")
                parameter("start_time", startOfToday)
                parameter("bucket_width", "1d")
            }
            if (costResp.status.isSuccess()) {
                costResp.body<OpenAiCostsResponse>().data.sumOf { b -> b.results.sumOf { it.amount?.value ?: 0.0 } }
            } else {
                null
            }
        }.getOrNull()

        val prefs = preferencesDataStore.preferences.first()
        val now = System.currentTimeMillis()
        // Raw API snapshot only. Minutes are never fabricated from tokens (usedMinutes = 0) and the
        // DAILY/WEEKLY rows the widgets read are rebuilt below, merged with imported local sessions
        // so this sync no longer overwrites them with zeros.
        codexDao.upsertUsage(
            listOf(
                CodexUsageEntity(
                    id = CODEX_API_DAILY_ID,
                    periodType = CODEX_API_DAILY_ID,
                    usedMinutes = 0,
                    limitMinutes = prefs.codexDailyLimitMinutes,
                    tokensUsed = dailyTokens,
                    tokenLimit = prefs.codexDailyTokenGoal,
                    costUsd = dailyCost,
                    sourceType = "REAL_API",
                    updatedAt = now,
                ),
                CodexUsageEntity(
                    id = CODEX_API_WEEKLY_ID,
                    periodType = CODEX_API_WEEKLY_ID,
                    usedMinutes = 0,
                    limitMinutes = prefs.codexWeeklyLimitMinutes,
                    tokensUsed = weeklyTokens,
                    tokenLimit = prefs.codexWeeklyTokenGoal,
                    costUsd = null,
                    sourceType = "REAL_API",
                    updatedAt = now,
                ),
            ),
        )
        recalculator.recalculate()
    }

    private suspend fun requireKey(): String =
        credentials.getSecret(CredentialKeys.OPENAI_ADMIN_API_KEY)
            ?: error("Chave OpenAI Admin não configurada")
}
