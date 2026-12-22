package com.personalcontrol.center.integrations.common

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive

@Serializable
data class ChatMessageDto(
    val role: String,
    val content: String,
)

@Serializable
data class ChatCompletionRequest(
    val model: String,
    val messages: List<ChatMessageDto>,
    @SerialName("max_tokens") val maxTokens: Int? = null,
)

@Serializable
data class OpenAiSpeechRequest(
    val model: String = "tts-1",
    val voice: String = "alloy",
    val input: String,
    @SerialName("response_format") val responseFormat: String = "mp3",
)

object ChatCompletionParser {
    private val json = Json { ignoreUnknownKeys = true; isLenient = true }

    fun extractReplyText(rawJson: String): String? = runCatching {
        val root = json.parseToJsonElement(rawJson) as? JsonObject ?: return null

        // Standard OpenAI / Meta Model API /v1/chat/completions
        val firstChoice = (root["choices"] as? JsonArray)?.firstOrNull() as? JsonObject
        val messageContent = (firstChoice?.get("message") as? JsonObject)?.get("content")
        when (messageContent) {
            is JsonPrimitive -> messageContent.contentOrNull?.takeIf(String::isNotBlank)?.let { return it }
            is JsonArray -> {
                val joined = messageContent.mapNotNull { part ->
                    (part as? JsonObject)?.get("text")?.jsonPrimitive?.contentOrNull
                }.joinToString("").trim()
                if (joined.isNotBlank()) return joined
            }
            else -> Unit
        }

        // OpenAI / Meta Responses API (/v1/responses)
        root["output_text"]?.jsonPrimitive?.contentOrNull?.takeIf(String::isNotBlank)?.let { return it }
        val outputArr = root["output"] as? JsonArray
        if (outputArr != null) {
            val collected = buildString {
                outputArr.forEach { item ->
                    val contentArr = (item as? JsonObject)?.get("content") as? JsonArray
                    contentArr?.forEach { block ->
                        val text = (block as? JsonObject)?.get("text")?.jsonPrimitive?.contentOrNull
                        if (!text.isNullOrBlank()) append(text)
                    }
                }
            }.trim()
            if (collected.isNotBlank()) return collected
        }
        null
    }.getOrNull()

    fun extractErrorMessage(rawJson: String): String? = runCatching {
        val root = json.parseToJsonElement(rawJson) as? JsonObject ?: return null
        val errorEl = root["error"] ?: return null
        when (errorEl) {
            is JsonObject -> errorEl["message"]?.jsonPrimitive?.contentOrNull
            is JsonPrimitive -> errorEl.contentOrNull
            else -> null
        }?.takeIf(String::isNotBlank)
    }.getOrNull()
}
