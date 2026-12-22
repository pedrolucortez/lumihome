package com.personalcontrol.center.integrations.muse

import com.personalcontrol.center.core.common.NotificationTonePlayer
import com.personalcontrol.center.core.common.SoundEvent
import com.personalcontrol.center.core.database.MuseAlertEntity
import com.personalcontrol.center.core.database.MuseDao
import com.personalcontrol.center.core.datastore.UserPreferencesDataStore
import com.personalcontrol.center.core.security.CredentialKeys
import com.personalcontrol.center.core.security.SecureCredentialStore
import com.personalcontrol.center.integrations.common.ChatCompletionParser
import com.personalcontrol.center.integrations.common.ChatCompletionRequest
import com.personalcontrol.center.integrations.common.ChatMessageDto
import io.ktor.client.HttpClient
import io.ktor.client.request.get
import io.ktor.client.request.header
import io.ktor.client.request.post
import io.ktor.client.request.setBody
import io.ktor.client.statement.bodyAsText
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
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class MuseWebhookClient @Inject constructor(
    private val httpClient: HttpClient,
    private val credentials: SecureCredentialStore,
    private val museDao: MuseDao,
    private val preferencesDataStore: UserPreferencesDataStore,
    private val tones: NotificationTonePlayer,
) {
    private val json = Json { ignoreUnknownKeys = true; isLenient = true }

    companion object {
        const val META_API_BASE = "https://api.meta.ai/v1"
        val AVAILABLE_MODELS = listOf("muse-spark-1.3", "muse-ember-1.1", "muse-wonder-1.0")
    }

    suspend fun isMetaAiConfigured(): Boolean = credentials.hasSecret(CredentialKeys.MUSE_META_API_KEY)

    suspend fun isConfigured(): Boolean =
        isMetaAiConfigured() || credentials.hasSecret(CredentialKeys.MUSE_ENDPOINT_URL)

    suspend fun testConnection(): Result<String> = runCatching {
        val metaKey = credentials.getSecret(CredentialKeys.MUSE_META_API_KEY)
        if (!metaKey.isNullOrBlank()) {
            val prefs = preferencesDataStore.preferences.first()
            val modelsResp = httpClient.get("$META_API_BASE/models") {
                header(HttpHeaders.Authorization, "Bearer $metaKey")
            }
            if (modelsResp.status.isSuccess()) {
                return@runCatching "Meta Muse API conectada (HTTP ${modelsResp.status.value})"
            }
            if (modelsResp.status.value == 404 || modelsResp.status.value == 405) {
                val pingResp = httpClient.post("$META_API_BASE/chat/completions") {
                    header(HttpHeaders.Authorization, "Bearer $metaKey")
                    contentType(ContentType.Application.Json)
                    setBody(
                        ChatCompletionRequest(
                            model = prefs.museModel,
                            messages = listOf(ChatMessageDto(role = "user", content = "ping")),
                            maxTokens = 8,
                        ),
                    )
                }
                if (pingResp.status.isSuccess()) {
                    return@runCatching "Meta Muse API conectada (${prefs.museModel})"
                }
                val errBody = pingResp.bodyAsText()
                val msg = ChatCompletionParser.extractErrorMessage(errBody) ?: "HTTP ${pingResp.status.value}"
                error("Meta Muse API: $msg")
            }
            val errBody = modelsResp.bodyAsText()
            val msg = ChatCompletionParser.extractErrorMessage(errBody) ?: "HTTP ${modelsResp.status.value}"
            error("Meta Muse API: $msg")
        }

        val url = credentials.getSecret(CredentialKeys.MUSE_ENDPOINT_URL)
            ?: error("Configure a Meta Model API Key (dev.meta.ai) ou o endpoint webhook em Ajustes → Muse & Dot")
        val token = credentials.getSecret(CredentialKeys.MUSE_AUTH_TOKEN)
        val response = httpClient.get(url) {
            if (!token.isNullOrBlank()) header(HttpHeaders.Authorization, "Bearer $token")
        }
        if (!response.status.isSuccess()) error("Muse endpoint HTTP ${response.status.value}")
        "Endpoint Muse acessível (HTTP ${response.status.value})"
    }

    suspend fun sendChatMessage(
        prompt: String,
        history: List<Pair<String, String>> = emptyList(),
    ): Result<MuseAlertEntity> = runCatching {
        val cleanPrompt = prompt.trim()
        require(cleanPrompt.isNotEmpty()) { "Digite uma mensagem para a Muse" }
        val apiKey = credentials.getSecret(CredentialKeys.MUSE_META_API_KEY)
            ?.takeIf(String::isNotBlank)
            ?: error("Configure a Meta Model API Key (dev.meta.ai) em Ajustes → Muse & Dot")
        val prefs = preferencesDataStore.preferences.first()
        val model = prefs.museModel

        val messages = buildList {
            add(
                ChatMessageDto(
                    role = "system",
                    content = "Você é a Muse, assistente de IA da Meta no Personal Control Center. Responda de forma clara, direta e útil em português.",
                ),
            )
            history.takeLast(8).forEach { (role, text) ->
                add(ChatMessageDto(role = role, content = text))
            }
            add(ChatMessageDto(role = "user", content = cleanPrompt))
        }

        val response = httpClient.post("$META_API_BASE/chat/completions") {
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
                ?: "Meta Muse API HTTP ${response.status.value}"
            error(errMsg)
        }
        val reply = ChatCompletionParser.extractReplyText(rawBody)
            ?: error("A Muse não retornou texto na resposta")

        val now = System.currentTimeMillis()
        val userEntity = MuseAlertEntity(
            id = "muse_u_$now",
            title = cleanPrompt.take(64),
            preview = cleanPrompt.take(140),
            fullDescription = cleanPrompt,
            category = "CHAT",
            source = "Você",
            sourceUrl = null,
            metadataJson = null,
            createdAt = now,
            isRead = true,
            updatedAt = now,
        )
        val assistantEntity = MuseAlertEntity(
            id = "muse_a_${now + 1}",
            title = cleanPrompt.take(64),
            preview = reply.take(140),
            fullDescription = reply,
            category = model,
            source = "Muse · $model",
            sourceUrl = null,
            metadataJson = null,
            createdAt = now + 1,
            isRead = false,
            updatedAt = now + 1,
        )
        museDao.upsertAlerts(listOf(userEntity, assistantEntity))
        assistantEntity
    }

    suspend fun syncAlerts(): Result<Unit> = runCatching {
        val url = credentials.getSecret(CredentialKeys.MUSE_ENDPOINT_URL)
        if (url.isNullOrBlank()) {
            // Meta Model API is on-demand chat, no polling needed
            if (isMetaAiConfigured()) return@runCatching
            error("Endpoint Muse não configurado")
        }
        val token = credentials.getSecret(CredentialKeys.MUSE_AUTH_TOKEN)
        val response = httpClient.get(url) {
            if (!token.isNullOrBlank()) header(HttpHeaders.Authorization, "Bearer $token")
        }
        if (!response.status.isSuccess()) error("Muse endpoint HTTP ${response.status.value}")
        val raw = response.bodyAsText()
        val root = json.parseToJsonElement(raw)
        val arr = when (root) {
            is JsonArray -> root
            is JsonObject -> root["alerts"] as? JsonArray ?: JsonArray(emptyList())
            else -> JsonArray(emptyList())
        }
        val now = System.currentTimeMillis()
        val entities = arr.mapNotNull { el ->
            val obj = el as? JsonObject ?: return@mapNotNull null
            val id = obj["id"]?.jsonPrimitive?.contentOrNull ?: return@mapNotNull null
            val title = obj["title"]?.jsonPrimitive?.contentOrNull ?: "Alerta Muse"
            val preview = obj["preview"]?.jsonPrimitive?.contentOrNull
                ?: obj["description"]?.jsonPrimitive?.contentOrNull.orEmpty()
            MuseAlertEntity(
                id = id,
                title = title,
                preview = preview.take(140),
                fullDescription = obj["description"]?.jsonPrimitive?.contentOrNull ?: preview,
                category = obj["category"]?.jsonPrimitive?.contentOrNull ?: "Evento",
                source = obj["source"]?.jsonPrimitive?.contentOrNull ?: "Webhook",
                sourceUrl = obj["source_url"]?.jsonPrimitive?.contentOrNull,
                metadataJson = obj["metadata"]?.toString(),
                createdAt = obj["created_at"]?.jsonPrimitive?.longOrNull ?: now,
                isRead = obj["is_read"]?.jsonPrimitive?.booleanOrNull ?: false,
                updatedAt = now,
            )
        }
        // O primeiro sync (sem alertas locais ainda) fica quieto: tudo pareceria "novo".
        val knownIds = museDao.observeAlerts(limit = 500).first().mapTo(HashSet()) { it.id }
        museDao.upsertAlerts(entities)
        if (knownIds.isNotEmpty() && entities.any { it.id !in knownIds && !it.isRead }) {
            tones.play(SoundEvent.MUSE_ALERT)
        }
    }
}
