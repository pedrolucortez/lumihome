package com.personalcontrol.center.integrations.dot

import android.content.Context
import com.personalcontrol.center.core.database.DotDao
import com.personalcontrol.center.core.database.DotRecordEntity
import com.personalcontrol.center.core.datastore.UserPreferencesDataStore
import com.personalcontrol.center.core.security.CredentialKeys
import com.personalcontrol.center.core.security.SecureCredentialStore
import com.personalcontrol.center.integrations.common.ChatCompletionParser
import com.personalcontrol.center.integrations.common.ChatCompletionRequest
import com.personalcontrol.center.integrations.common.ChatMessageDto
import com.personalcontrol.center.integrations.common.OpenAiSpeechRequest
import dagger.hilt.android.qualifiers.ApplicationContext
import io.ktor.client.HttpClient
import io.ktor.client.request.get
import io.ktor.client.request.header
import io.ktor.client.request.post
import io.ktor.client.request.setBody
import io.ktor.client.statement.bodyAsText
import io.ktor.client.statement.readRawBytes
import io.ktor.http.ContentType
import io.ktor.http.HttpHeaders
import io.ktor.http.contentType
import io.ktor.http.isSuccess
import kotlinx.coroutines.flow.first
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.booleanOrNull
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.jsonPrimitive
import kotlinx.serialization.json.longOrNull
import java.io.File
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class DotBackendClient @Inject constructor(
    @ApplicationContext private val appContext: Context,
    private val httpClient: HttpClient,
    private val credentials: SecureCredentialStore,
    private val dotDao: DotDao,
    private val preferencesDataStore: UserPreferencesDataStore,
) {
    private val json = Json { ignoreUnknownKeys = true; isLenient = true }

    companion object {
        const val OPENAI_API_BASE = "https://api.openai.com/v1"
        val AVAILABLE_MODELS = listOf("gpt-4o-mini", "gpt-4o", "gpt-4.1-mini")
        const val ADMIN_KEY_ERROR =
            "Chaves sk-admin só funcionam no Codex (Usage). Gere uma Project API Key (sk-proj-...) em platform.openai.com/api-keys"
    }

    suspend fun isOpenAiChatConfigured(): Boolean = credentials.hasSecret(CredentialKeys.OPENAI_CHAT_API_KEY)

    suspend fun isConfigured(): Boolean =
        isOpenAiChatConfigured() || credentials.hasSecret(CredentialKeys.DOT_ENDPOINT_URL)

    suspend fun testConnection(): Result<String> = runCatching {
        val chatKey = credentials.getSecret(CredentialKeys.OPENAI_CHAT_API_KEY)
        if (!chatKey.isNullOrBlank()) {
            if (chatKey.startsWith("sk-admin-")) error(ADMIN_KEY_ERROR)
            val response = httpClient.get("$OPENAI_API_BASE/models") {
                header(HttpHeaders.Authorization, "Bearer $chatKey")
            }
            if (!response.status.isSuccess()) {
                val msg = ChatCompletionParser.extractErrorMessage(response.bodyAsText())
                    ?: "HTTP ${response.status.value}"
                error("OpenAI ChatGPT API: $msg")
            }
            return@runCatching "OpenAI ChatGPT API conectada (HTTP ${response.status.value})"
        }

        val url = credentials.getSecret(CredentialKeys.DOT_ENDPOINT_URL)
            ?: error("Configure a OpenAI Project API Key (sk-proj-...) ou o endpoint Dot em Ajustes → Muse & Dot")
        val token = credentials.getSecret(CredentialKeys.DOT_AUTH_TOKEN)
        val response = httpClient.get(url) {
            if (!token.isNullOrBlank()) header(HttpHeaders.Authorization, "Bearer $token")
        }
        if (!response.status.isSuccess()) error("Dot endpoint HTTP ${response.status.value}")
        "Backend Dot acessível (HTTP ${response.status.value})"
    }

    suspend fun sendChatMessage(
        prompt: String,
        history: List<Pair<String, String>> = emptyList(),
    ): Result<DotRecordEntity> = runCatching {
        val cleanPrompt = prompt.trim()
        require(cleanPrompt.isNotEmpty()) { "Digite ou dite uma mensagem para o Dot" }
        val apiKey = requireOpenAiChatKey()
        val model = preferencesDataStore.preferences.first().dotModel

        val messages = buildList {
            add(
                ChatMessageDto(
                    role = "system",
                    content = "Você é o Dot, assistente ChatGPT por voz e texto no Personal Control Center. Responda de forma clara, concisa e útil em português.",
                ),
            )
            history.takeLast(6).forEach { (role, text) ->
                add(ChatMessageDto(role = role, content = text))
            }
            add(ChatMessageDto(role = "user", content = cleanPrompt))
        }

        val response = httpClient.post("$OPENAI_API_BASE/chat/completions") {
            header(HttpHeaders.Authorization, "Bearer $apiKey")
            contentType(ContentType.Application.Json)
            setBody(
                ChatCompletionRequest(
                    model = model,
                    messages = messages,
                ),
            )
        }
        val rawBody = response.bodyAsText()
        if (!response.status.isSuccess()) {
            val errMsg = ChatCompletionParser.extractErrorMessage(rawBody)
                ?: "OpenAI API HTTP ${response.status.value}"
            error(errMsg)
        }
        val reply = ChatCompletionParser.extractReplyText(rawBody)
            ?: error("O Dot não retornou texto na resposta")

        val now = System.currentTimeMillis()
        val entity = DotRecordEntity(
            id = "dot_$now",
            title = cleanPrompt.take(64),
            summary = reply.take(220),
            transcript = "Você: $cleanPrompt\n\nDot: $reply",
            audioUrl = null,
            audioDurationMs = null,
            tagsCsv = model,
            createdAt = now,
            isRead = false,
            updatedAt = now,
        )
        dotDao.upsertRecords(listOf(entity))
        entity
    }

    suspend fun synthesizeSpeech(recordId: String, text: String): Result<String> = runCatching {
        val cleanText = text.trim().take(4096)
        require(cleanText.isNotEmpty()) { "Sem texto para converter em áudio" }
        val apiKey = requireOpenAiChatKey()

        val response = httpClient.post("$OPENAI_API_BASE/audio/speech") {
            header(HttpHeaders.Authorization, "Bearer $apiKey")
            contentType(ContentType.Application.Json)
            setBody(OpenAiSpeechRequest(input = cleanText))
        }
        if (!response.status.isSuccess()) {
            val errMsg = ChatCompletionParser.extractErrorMessage(response.bodyAsText())
                ?: "OpenAI TTS HTTP ${response.status.value}"
            error(errMsg)
        }
        val audioBytes = response.readRawBytes()
        val audioDir = File(appContext.cacheDir, "dot_audio").apply { mkdirs() }
        val file = File(audioDir, "dot_${recordId.hashCode().toUInt()}.mp3")
        file.writeBytes(audioBytes)
        val uriString = file.toURI().toString()
        dotDao.setAudioUrl(recordId, uriString, System.currentTimeMillis())
        uriString
    }

    suspend fun syncRecords(): Result<Unit> = runCatching {
        val url = credentials.getSecret(CredentialKeys.DOT_ENDPOINT_URL)
        if (url.isNullOrBlank()) {
            if (isOpenAiChatConfigured()) return@runCatching
            error("Endpoint Dot não configurado")
        }
        val token = credentials.getSecret(CredentialKeys.DOT_AUTH_TOKEN)
        val response = httpClient.get(url) {
            if (!token.isNullOrBlank()) header(HttpHeaders.Authorization, "Bearer $token")
        }
        if (!response.status.isSuccess()) error("Dot endpoint HTTP ${response.status.value}")
        val root = json.parseToJsonElement(response.bodyAsText())
        val arr = when (root) {
            is JsonArray -> root
            is JsonObject -> root["records"] as? JsonArray ?: JsonArray(emptyList())
            else -> JsonArray(emptyList())
        }
        val now = System.currentTimeMillis()
        val entities = arr.mapNotNull { el ->
            val obj = el as? JsonObject ?: return@mapNotNull null
            val id = obj["id"]?.jsonPrimitive?.contentOrNull ?: return@mapNotNull null
            val summary = obj["summary"]?.jsonPrimitive?.contentOrNull.orEmpty()
            DotRecordEntity(
                id = id,
                title = obj["title"]?.jsonPrimitive?.contentOrNull ?: "Registro Dot",
                summary = summary,
                transcript = obj["transcript"]?.jsonPrimitive?.contentOrNull ?: summary,
                audioUrl = obj["audio_url"]?.jsonPrimitive?.contentOrNull?.takeIf(String::isNotBlank),
                audioDurationMs = obj["audio_duration_ms"]?.jsonPrimitive?.longOrNull,
                tagsCsv = obj["tags"]?.jsonPrimitive?.contentOrNull.orEmpty(),
                createdAt = obj["created_at"]?.jsonPrimitive?.longOrNull ?: now,
                isRead = obj["is_read"]?.jsonPrimitive?.booleanOrNull ?: false,
                updatedAt = now,
            )
        }
        dotDao.upsertRecords(entities)
    }

    private suspend fun requireOpenAiChatKey(): String {
        val apiKey = credentials.getSecret(CredentialKeys.OPENAI_CHAT_API_KEY)
            ?.takeIf(String::isNotBlank)
            ?: error("Configure uma OpenAI Project API Key (sk-proj-...) em Ajustes → Muse & Dot")
        if (apiKey.startsWith("sk-admin-")) error(ADMIN_KEY_ERROR)
        return apiKey
    }
}
