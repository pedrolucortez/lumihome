package com.personalcontrol.center.integrations.codex

import com.personalcontrol.center.core.database.CodexExecutionEntity
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import kotlinx.serialization.json.longOrNull
import java.time.Instant

/**
 * Parses documented Codex CLI local session logs (`rollout-*.jsonl`).
 * Strictly keeps duration (from real timestamps) and token counts (from real token
 * usage payloads) separate — never estimates tokens from time or vice-versa.
 */
object CodexJsonlParser {
    private val json = Json { ignoreUnknownKeys = true; isLenient = true }

    fun parseSession(
        fileName: String,
        content: String,
        nowMs: Long = System.currentTimeMillis(),
    ): CodexExecutionEntity? {
        val lines = content.lineSequence().map(String::trim).filter(String::isNotEmpty)
        var firstTimestampMs: Long? = null
        var lastTimestampMs: Long? = null
        var model: String? = null
        var sessionName: String? = null
        var summary: String? = null
        var inputTokens: Long? = null
        var outputTokens: Long? = null
        var hasError = false
        var validLines = 0

        for (line in lines) {
            val obj = runCatching { json.parseToJsonElement(line).jsonObject }.getOrNull() ?: continue
            validLines++

            val ts = obj["timestamp"]?.jsonPrimitive?.contentOrNull?.let(::parseTimestampMs)
            if (ts != null) {
                if (firstTimestampMs == null || ts < firstTimestampMs) firstTimestampMs = ts
                if (lastTimestampMs == null || ts > lastTimestampMs) lastTimestampMs = ts
            }

            val type = obj["type"]?.jsonPrimitive?.contentOrNull.orEmpty()
            val payload = obj["payload"] as? JsonObject

            if (model == null) {
                model = payload?.get("model")?.jsonPrimitive?.contentOrNull
                    ?: obj["model"]?.jsonPrimitive?.contentOrNull
            }

            if (type.contains("error", ignoreCase = true) ||
                payload?.get("status")?.jsonPrimitive?.contentOrNull.equals("error", ignoreCase = true)
            ) {
                hasError = true
            }

            if (sessionName == null && (type == "session_meta" || type == "response_item")) {
                val role = payload?.get("role")?.jsonPrimitive?.contentOrNull
                val text = extractText(payload)
                if (role == "user" && !text.isNullOrBlank()) {
                    sessionName = text.replace("\n", " ").take(64)
                }
            }

            if (type == "response_item" || type == "event_msg") {
                val role = payload?.get("role")?.jsonPrimitive?.contentOrNull
                val msg = extractText(payload)
                if ((role == "assistant" || msg != null) && !msg.isNullOrBlank()) {
                    summary = msg.replace("\n", " ").take(180)
                }
            }

            // Strictly read token usage only when explicitly present in JSON payload
            val usageObj = payload?.get("info")?.let { it as? JsonObject }
                ?.get("total_token_usage")?.let { it as? JsonObject }
                ?: payload?.get("usage")?.let { it as? JsonObject }
                ?: obj["usage"]?.let { it as? JsonObject }

            if (usageObj != null) {
                val inTok = usageObj["input_tokens"]?.jsonPrimitive?.longOrNull
                    ?: usageObj["prompt_tokens"]?.jsonPrimitive?.longOrNull
                val outTok = usageObj["output_tokens"]?.jsonPrimitive?.longOrNull
                    ?: usageObj["completion_tokens"]?.jsonPrimitive?.longOrNull
                if (inTok != null) inputTokens = maxOf(inputTokens ?: 0L, inTok)
                if (outTok != null) outputTokens = maxOf(outputTokens ?: 0L, outTok)
            }
        }

        if (validLines == 0) return null

        val startedAt = firstTimestampMs ?: nowMs
        val durationSeconds = if (firstTimestampMs != null && lastTimestampMs != null && lastTimestampMs >= firstTimestampMs) {
            ((lastTimestampMs - firstTimestampMs) / 1000L).toInt()
        } else {
            0
        }

        val cleanName = fileName.substringAfterLast('/').substringAfterLast('\\')
            .removeSuffix(".jsonl")
            .ifBlank { "sessao_$startedAt" }

        return CodexExecutionEntity(
            id = "jsonl_${cleanName}_${startedAt}",
            sessionName = sessionName ?: cleanName,
            model = model ?: "Desconhecido",
            startedAt = startedAt,
            durationSeconds = durationSeconds,
            inputTokens = inputTokens,
            outputTokens = outputTokens,
            status = when {
                hasError -> "Erro"
                lastTimestampMs != null -> "Concluído"
                else -> "Registrado"
            },
            summary = summary ?: "Sessão importada de $cleanName ($validLines eventos).",
            sourceType = "LOCAL_JSONL",
            updatedAt = nowMs,
        )
    }

    private fun extractText(payload: JsonObject?): String? {
        if (payload == null) return null
        payload["message"]?.jsonPrimitive?.contentOrNull?.let { return it }
        payload["text"]?.jsonPrimitive?.contentOrNull?.let { return it }
        payload["content"]?.let { contentEl ->
            if (contentEl is kotlinx.serialization.json.JsonArray) {
                return contentEl.firstOrNull()
                    ?.let { it as? JsonObject }
                    ?.get("text")?.jsonPrimitive?.contentOrNull
            }
            return runCatching { contentEl.jsonPrimitive.contentOrNull }.getOrNull()
        }
        return null
    }

    private fun parseTimestampMs(raw: String): Long? =
        raw.toLongOrNull()?.let { if (it < 10_000_000_000L) it * 1000L else it }
            ?: runCatching { Instant.parse(raw).toEpochMilli() }.getOrNull()
}
