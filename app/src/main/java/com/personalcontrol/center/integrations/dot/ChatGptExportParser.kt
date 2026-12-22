package com.personalcontrol.center.integrations.dot

import com.personalcontrol.center.core.database.DotRecordEntity
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.doubleOrNull
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive

/**
 * Parses official ChatGPT account export files (`conversations.json`).
 * Never fabricates audio URLs — sets `audioUrl = null` and `audioDurationMs = null`
 * so the Media3 player stays hidden when no audio exists.
 */
object ChatGptExportParser {
    private val json = Json { ignoreUnknownKeys = true; isLenient = true }

    fun parseConversationsJson(
        content: String,
        nowMs: Long = System.currentTimeMillis(),
        maxRecords: Int = 100,
    ): List<DotRecordEntity> {
        val array = json.parseToJsonElement(content).jsonArray
        return array.take(maxRecords).mapNotNull { element ->
            val obj = element as? JsonObject ?: return@mapNotNull null
            val id = obj["id"]?.jsonPrimitive?.contentOrNull
                ?: obj["conversation_id"]?.jsonPrimitive?.contentOrNull
                ?: return@mapNotNull null
            val title = obj["title"]?.jsonPrimitive?.contentOrNull?.takeIf(String::isNotBlank)
                ?: "Conversa ChatGPT"
            val createdEpochSec = obj["create_time"]?.jsonPrimitive?.doubleOrNull
                ?: obj["update_time"]?.jsonPrimitive?.doubleOrNull
            val createdAtMs = createdEpochSec?.let { (it * 1000.0).toLong() } ?: nowMs

            val mapping = obj["mapping"] as? JsonObject
            val turns = mutableListOf<Pair<String, String>>()
            if (mapping != null) {
                for ((_, nodeEl) in mapping) {
                    val node = nodeEl as? JsonObject ?: continue
                    val message = node["message"] as? JsonObject ?: continue
                    val authorRole = (message["author"] as? JsonObject)
                        ?.get("role")?.jsonPrimitive?.contentOrNull ?: continue
                    if (authorRole != "user" && authorRole != "assistant") continue
                    val parts = (message["content"] as? JsonObject)?.get("parts") as? JsonArray ?: continue
                    val text = parts.mapNotNull { part ->
                        runCatching { part.jsonPrimitive.contentOrNull }.getOrNull()
                    }.joinToString("\n").trim()
                    if (text.isNotEmpty()) {
                        turns.add(authorRole to text)
                    }
                }
            }

            if (turns.isEmpty()) return@mapNotNull null

            val firstAssistant = turns.firstOrNull { it.first == "assistant" }?.second
                ?: turns.first().second
            val summary = firstAssistant.replace("\n", " ").take(180)
            val transcript = turns.joinToString("\n\n") { (role, text) ->
                val label = if (role == "user") "Você" else "ChatGPT"
                "$label: $text"
            }

            DotRecordEntity(
                id = "cgpt_$id",
                title = title,
                summary = summary,
                transcript = transcript,
                audioUrl = null,
                audioDurationMs = null,
                tagsCsv = "ChatGPT,Exportação",
                createdAt = createdAtMs,
                isRead = false,
                updatedAt = nowMs,
            )
        }
    }
}
