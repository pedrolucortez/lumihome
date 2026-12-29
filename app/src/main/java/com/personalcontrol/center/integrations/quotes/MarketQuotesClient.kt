package com.personalcontrol.center.integrations.quotes

import io.ktor.client.HttpClient
import io.ktor.client.request.get
import io.ktor.client.statement.bodyAsText
import io.ktor.http.isSuccess
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import java.util.Locale
import javax.inject.Inject
import javax.inject.Singleton

data class MarketQuote(
    val code: String,
    val label: String,
    val bid: Double,
    val pctChange: Double,
)

data class MarketQuotesState(
    val quotes: List<MarketQuote> = emptyList(),
    val loading: Boolean = false,
    val updatedAtMs: Long = 0L,
    val error: String? = null,
)

object MarketQuotesParser {
    private val json = Json { ignoreUnknownKeys = true; isLenient = true }
    private val localeBr = Locale.forLanguageTag("pt-BR")

    private val orderedSpecs = listOf(
        Triple("USDBRL", "USD", "Dólar"),
        Triple("EURBRL", "EUR", "Euro"),
        Triple("BTCBRL", "BTC", "Bitcoin"),
    )

    fun parseResponse(rawJson: String): List<MarketQuote> = runCatching {
        val root = json.parseToJsonElement(rawJson).jsonObject
        orderedSpecs.mapNotNull { (key, code, label) ->
            val obj = root[key]?.jsonObject ?: return@mapNotNull null
            val bid = obj["bid"]?.jsonPrimitive?.content?.toDoubleOrNull() ?: return@mapNotNull null
            val pct = obj["pctChange"]?.jsonPrimitive?.content?.toDoubleOrNull() ?: 0.0
            MarketQuote(code = code, label = label, bid = bid, pctChange = pct)
        }
    }.getOrDefault(emptyList())

    fun formatBrl(code: String, value: Double): String = when {
        code == "BTC" && value >= 100_000.0 ->
            String.format(localeBr, "R$ %.0fk", value / 1_000.0)
        code == "BTC" && value >= 1_000.0 ->
            String.format(localeBr, "R$ %.1fk", value / 1_000.0)
        else -> String.format(localeBr, "R$ %.2f", value)
    }

    fun formatPct(pct: Double): String {
        val sign = if (pct > 0.0) "+" else ""
        return String.format(localeBr, "%s%.2f%%", sign, pct)
    }
}

/**
 * Fetches USD, EUR, and BTC exchange rates in BRL from AwesomeAPI (free, no API key required).
 */
@Singleton
class MarketQuotesClient @Inject constructor(
    private val httpClient: HttpClient,
) {
    private val _state = MutableStateFlow(MarketQuotesState())
    val state: StateFlow<MarketQuotesState> = _state.asStateFlow()

    suspend fun refresh(force: Boolean = false) {
        val current = _state.value
        val now = System.currentTimeMillis()
        if (current.loading) return
        if (!force && current.quotes.isNotEmpty() && now - current.updatedAtMs < CACHE_TTL_MS) return

        _state.value = current.copy(loading = true, error = null)
        runCatching {
            val response = httpClient.get(ENDPOINT)
            if (!response.status.isSuccess()) {
                error("HTTP ${response.status.value}")
            }
            val parsed = MarketQuotesParser.parseResponse(response.bodyAsText())
            if (parsed.isEmpty()) error("Resposta vazia")
            parsed
        }.onSuccess { list ->
            _state.value = MarketQuotesState(
                quotes = list,
                loading = false,
                updatedAtMs = System.currentTimeMillis(),
                error = null,
            )
        }.onFailure { err ->
            _state.value = current.copy(
                loading = false,
                error = err.message ?: "Sem conexão",
            )
        }
    }

    companion object {
        private const val ENDPOINT = "https://economia.awesomeapi.com.br/json/last/USD-BRL,EUR-BRL,BTC-BRL"
        private const val CACHE_TTL_MS = 5 * 60_000L
    }
}
