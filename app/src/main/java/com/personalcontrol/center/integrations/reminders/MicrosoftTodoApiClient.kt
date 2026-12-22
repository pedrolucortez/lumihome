package com.personalcontrol.center.integrations.reminders

import com.personalcontrol.center.core.common.AppLogger
import com.personalcontrol.center.core.common.TimeFormatters
import com.personalcontrol.center.core.database.ReminderDao
import com.personalcontrol.center.core.database.ReminderEntity
import com.personalcontrol.center.core.datastore.UserPreferencesDataStore
import com.personalcontrol.center.core.security.CredentialKeys
import com.personalcontrol.center.core.security.OAuthCallbackManager
import com.personalcontrol.center.core.security.PendingOAuthSession
import com.personalcontrol.center.core.security.PkceHelper
import com.personalcontrol.center.core.security.SecureCredentialStore
import com.personalcontrol.center.domain.model.ReminderPriority
import io.ktor.client.HttpClient
import io.ktor.client.call.body
import io.ktor.client.request.delete
import io.ktor.client.request.forms.submitForm
import io.ktor.client.request.get
import io.ktor.client.request.header
import io.ktor.client.request.parameter
import io.ktor.client.request.patch
import io.ktor.client.request.post
import io.ktor.client.request.setBody
import io.ktor.client.statement.bodyAsText
import io.ktor.http.ContentType
import io.ktor.http.HttpHeaders
import io.ktor.http.HttpStatusCode
import io.ktor.http.Parameters
import io.ktor.http.contentType
import io.ktor.http.encodeURLPathPart
import io.ktor.http.encodeURLQueryComponent
import io.ktor.http.isSuccess
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.withContext
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import java.time.Instant
import java.time.LocalDateTime
import java.time.ZoneOffset
import javax.inject.Inject
import javax.inject.Singleton

data class MicrosoftTodoList(
    val id: String,
    val displayName: String,
    val isDefault: Boolean,
)

@Serializable
private data class MicrosoftTokenResponse(
    @SerialName("access_token") val accessToken: String,
    @SerialName("refresh_token") val refreshToken: String? = null,
)

@Serializable
private data class MicrosoftMeResponse(
    val displayName: String? = null,
    val userPrincipalName: String? = null,
)

@Serializable
private data class TodoListsResponse(val value: List<TodoListDto> = emptyList())

@Serializable
private data class TodoListDto(
    val id: String,
    val displayName: String,
    val wellknownListName: String? = null,
)

@Serializable
data class TodoDateTimeDto(
    val dateTime: String? = null,
    val timeZone: String? = null,
)

@Serializable
data class TodoBodyDto(
    val content: String? = null,
    val contentType: String? = null,
)

@Serializable
data class MicrosoftTodoTaskDto(
    val id: String,
    val title: String,
    val status: String = "notStarted",
    val importance: String = "normal",
    val body: TodoBodyDto? = null,
    val dueDateTime: TodoDateTimeDto? = null,
    val createdDateTime: String? = null,
)

@Serializable
private data class TodoTasksResponse(val value: List<MicrosoftTodoTaskDto> = emptyList())

@Serializable
private data class CreateTodoTaskRequest(
    val title: String,
    val importance: String,
    val body: TodoBodyDto? = null,
    val dueDateTime: TodoDateTimeDto? = null,
)

@Serializable
private data class UpdateTodoStatusRequest(
    val status: String,
)

object MicrosoftTodoMapper {
    fun toPriority(importance: String): ReminderPriority = when (importance.lowercase()) {
        "high" -> ReminderPriority.HIGH
        "low" -> ReminderPriority.LOW
        else -> ReminderPriority.MEDIUM
    }

    fun toGraphImportance(priority: ReminderPriority): String = when (priority) {
        ReminderPriority.URGENT, ReminderPriority.HIGH -> "high"
        ReminderPriority.LOW -> "low"
        ReminderPriority.MEDIUM -> "normal"
    }

    fun parseGraphDateTimeMs(dateTime: TodoDateTimeDto?): Long? {
        val raw = dateTime?.dateTime?.trim()?.takeIf(String::isNotEmpty) ?: return null
        return runCatching { Instant.parse(raw).toEpochMilli() }.getOrNull()
            ?: runCatching {
                val truncated = raw.substringBefore(".")
                LocalDateTime.parse(truncated).toInstant(ZoneOffset.UTC).toEpochMilli()
            }.getOrNull()
    }

    fun toEntity(
        dto: MicrosoftTodoTaskDto,
        listId: String,
        listName: String,
        existingLocalId: Long = 0L,
        nowMs: Long = System.currentTimeMillis(),
    ): ReminderEntity {
        val dueMs = parseGraphDateTimeMs(dto.dueDateTime)
        val completed = dto.status.equals("completed", ignoreCase = true)
        val createdMs = dto.createdDateTime?.let {
            runCatching { Instant.parse(it).toEpochMilli() }.getOrNull()
        } ?: nowMs
        return ReminderEntity(
            id = existingLocalId,
            title = dto.title.trim(),
            description = dto.body?.content?.trim().orEmpty(),
            dueDateMs = dueMs,
            dueTimeLabel = dueMs?.let(TimeFormatters::formatShortDate),
            priority = toPriority(dto.importance).name,
            category = listName.ifBlank { "Apple/MS" },
            isCompleted = completed,
            completedAt = if (completed) nowMs else null,
            createdAt = createdMs,
            updatedAt = nowMs,
            remoteId = dto.id,
            remoteListId = listId,
        )
    }
}

/**
 * Bidirectional sync with Apple Reminders via Microsoft To Do (Microsoft Graph API v1.0).
 * Users enable Outlook/Microsoft account in iOS Settings -> Reminders, allowing iPhone,
 * Siri, and this Android control center to stay in sync without scraping iCloud.
 */
@Singleton
class MicrosoftTodoApiClient @Inject constructor(
    private val httpClient: HttpClient,
    private val credentials: SecureCredentialStore,
    private val oauthManager: OAuthCallbackManager,
    private val reminderDao: ReminderDao,
    private val preferencesDataStore: UserPreferencesDataStore,
    private val logger: AppLogger,
) {
    suspend fun isConfigured(): Boolean =
        credentials.hasSecret(CredentialKeys.MICROSOFT_ACCESS_TOKEN)

    suspend fun buildAuthorizeUrl(clientId: String): String {
        val cleanId = clientId.trim()
        credentials.putSecret(CredentialKeys.MICROSOFT_CLIENT_ID, cleanId)
        val pkce = PkceHelper.generate()
        oauthManager.registerSession(
            state = pkce.state,
            session = PendingOAuthSession(
                provider = "microsoft",
                clientId = cleanId,
                codeVerifier = pkce.codeVerifier,
                redirectUri = OAuthCallbackManager.MICROSOFT_REDIRECT_URI,
            ),
        )
        return "https://login.microsoftonline.com/common/oauth2/v2.0/authorize" +
            "?client_id=${cleanId.encodeURLQueryComponent()}" +
            "&response_type=code" +
            "&redirect_uri=${OAuthCallbackManager.MICROSOFT_REDIRECT_URI.encodeURLQueryComponent()}" +
            "&response_mode=query" +
            "&scope=${SCOPES.encodeURLQueryComponent()}" +
            "&code_challenge_method=S256" +
            "&code_challenge=${pkce.codeChallenge.encodeURLQueryComponent()}" +
            "&state=${pkce.state.encodeURLQueryComponent()}" +
            "&prompt=select_account"
    }

    suspend fun exchangeCode(code: String, session: PendingOAuthSession): Result<Unit> =
        withContext(Dispatchers.IO) {
            runCatching {
                val response = httpClient.submitForm(
                    url = "https://login.microsoftonline.com/common/oauth2/v2.0/token",
                    formParameters = Parameters.build {
                        append("grant_type", "authorization_code")
                        append("code", code)
                        append("redirect_uri", session.redirectUri)
                        append("client_id", session.clientId)
                        append("code_verifier", session.codeVerifier)
                        append("scope", SCOPES)
                    },
                )
                if (!response.status.isSuccess()) {
                    error("Microsoft OAuth HTTP ${response.status.value}: ${response.bodyAsText().take(120)}")
                }
                val token = response.body<MicrosoftTokenResponse>()
                credentials.putSecret(CredentialKeys.MICROSOFT_ACCESS_TOKEN, token.accessToken)
                token.refreshToken?.let { credentials.putSecret(CredentialKeys.MICROSOFT_REFRESH_TOKEN, it) }
                Unit
            }
        }

    private suspend fun refreshAccessToken(): Boolean {
        val clientId = credentials.getSecret(CredentialKeys.MICROSOFT_CLIENT_ID) ?: return false
        val refreshToken = credentials.getSecret(CredentialKeys.MICROSOFT_REFRESH_TOKEN) ?: return false
        val response = runCatching {
            httpClient.submitForm(
                url = "https://login.microsoftonline.com/common/oauth2/v2.0/token",
                formParameters = Parameters.build {
                    append("grant_type", "refresh_token")
                    append("refresh_token", refreshToken)
                    append("client_id", clientId)
                    append("scope", SCOPES)
                },
            )
        }.getOrNull() ?: return false
        if (!response.status.isSuccess()) return false
        val token = runCatching { response.body<MicrosoftTokenResponse>() }.getOrNull() ?: return false
        credentials.putSecret(CredentialKeys.MICROSOFT_ACCESS_TOKEN, token.accessToken)
        token.refreshToken?.let { credentials.putSecret(CredentialKeys.MICROSOFT_REFRESH_TOKEN, it) }
        return true
    }

    suspend fun testConnection(): Result<String> = withContext(Dispatchers.IO) {
        runCatching {
            val meResp = authorizedGet("https://graph.microsoft.com/v1.0/me")
            if (!meResp.status.isSuccess()) error("Microsoft Graph HTTP ${meResp.status.value}")
            val me = meResp.body<MicrosoftMeResponse>()
            val lists = fetchLists().getOrThrow()
            val name = me.displayName ?: me.userPrincipalName ?: "Conta Microsoft"
            "Conectado: $name • ${lists.size} lista(s)"
        }
    }

    suspend fun fetchLists(): Result<List<MicrosoftTodoList>> = withContext(Dispatchers.IO) {
        runCatching {
            val response = authorizedGet("https://graph.microsoft.com/v1.0/me/todo/lists")
            if (!response.status.isSuccess()) error("To Do lists HTTP ${response.status.value}")
            response.body<TodoListsResponse>().value.map {
                MicrosoftTodoList(
                    id = it.id,
                    displayName = it.displayName,
                    isDefault = it.wellknownListName.equals("defaultList", ignoreCase = true),
                )
            }
        }
    }

    suspend fun resolveTargetList(): Result<MicrosoftTodoList> = withContext(Dispatchers.IO) {
        runCatching {
            val lists = fetchLists().getOrThrow()
            if (lists.isEmpty()) error("Nenhuma lista encontrada no Microsoft To Do.")
            val savedId = preferencesDataStore.preferences.first().selectedTodoListId
            lists.firstOrNull { it.id == savedId }
                ?: lists.firstOrNull { it.isDefault }
                ?: lists.first()
        }
    }

    suspend fun syncTasks(): Result<Unit> = withContext(Dispatchers.IO) {
        runCatching {
            val lists = fetchLists().getOrThrow()
            if (lists.isEmpty()) error("Nenhuma lista encontrada no Microsoft To Do.")
            val savedId = preferencesDataStore.preferences.first().selectedTodoListId
            val selectedList = lists.firstOrNull { it.id == savedId }
            val targetLists = if (selectedList == null) {
                lists
            } else {
                lists.filter { it.id == selectedList.id || it.displayName.equals("senha", ignoreCase = true) }
            }

            val now = System.currentTimeMillis()
            var totalTasks = 0
            targetLists.forEach { list ->
                runCatching {
                    val response = authorizedGet(
                        url = "https://graph.microsoft.com/v1.0/me/todo/lists/${list.id.encodeURLPathPart()}/tasks",
                        params = mapOf("\$top" to "100"),
                    )
                    if (!response.status.isSuccess()) error("To Do tasks HTTP ${response.status.value}")
                    val remoteTasks = response.body<TodoTasksResponse>().value
                    val remoteIds = remoteTasks.mapTo(HashSet()) { it.id }
                    remoteTasks.forEach { dto ->
                        val existing = reminderDao.findByRemoteId(dto.id)
                        val entity = MicrosoftTodoMapper.toEntity(
                            dto = dto,
                            listId = list.id,
                            listName = list.displayName,
                            existingLocalId = existing?.id ?: 0L,
                            nowMs = now,
                        )
                        reminderDao.upsert(entity)
                        totalTasks++
                    }
                    // Propagate deletions made on iPhone / Outlook To Do
                    reminderDao.findRemoteByListId(list.id).forEach { localItem ->
                        if (localItem.remoteId !in remoteIds) {
                            reminderDao.deleteById(localItem.id)
                        }
                    }
                }.onFailure { err ->
                    logger.warn("Lembretes", "Falha ao ler lista '${list.displayName}': ${err.message}")
                }
            }
            logger.info("Lembretes", "MS To Do sincronizado: $totalTasks tarefa(s) em ${targetLists.size} lista(s)")
        }
    }

    suspend fun createTask(
        title: String,
        description: String,
        priority: ReminderPriority,
        dueDateMs: Long?,
    ): Result<Pair<String, String>> = withContext(Dispatchers.IO) {
        runCatching {
            val list = resolveTargetList().getOrThrow()
            val token = validToken()
            val dueDto = dueDateMs?.let {
                TodoDateTimeDto(
                    dateTime = Instant.ofEpochMilli(it).toString(),
                    timeZone = "UTC",
                )
            }
            val body = CreateTodoTaskRequest(
                title = title.trim(),
                importance = MicrosoftTodoMapper.toGraphImportance(priority),
                body = description.trim().takeIf(String::isNotEmpty)?.let { TodoBodyDto(it, "text") },
                dueDateTime = dueDto,
            )
            var response = httpClient.post(
                "https://graph.microsoft.com/v1.0/me/todo/lists/${list.id.encodeURLPathPart()}/tasks",
            ) {
                header(HttpHeaders.Authorization, "Bearer $token")
                contentType(ContentType.Application.Json)
                setBody(body)
            }
            if (response.status == HttpStatusCode.Unauthorized && refreshAccessToken()) {
                response = httpClient.post(
                    "https://graph.microsoft.com/v1.0/me/todo/lists/${list.id.encodeURLPathPart()}/tasks",
                ) {
                    header(HttpHeaders.Authorization, "Bearer ${validToken()}")
                    contentType(ContentType.Application.Json)
                    setBody(body)
                }
            }
            if (!response.status.isSuccess()) error("Erro ao criar tarefa MS To Do HTTP ${response.status.value}")
            val created = response.body<MicrosoftTodoTaskDto>()
            list.id to created.id
        }
    }

    suspend fun updateTaskCompleted(listId: String, taskId: String, completed: Boolean): Result<Unit> =
        withContext(Dispatchers.IO) {
            runCatching {
                val url = "https://graph.microsoft.com/v1.0/me/todo/lists/${listId.encodeURLPathPart()}/tasks/${taskId.encodeURLPathPart()}"
                val payload = UpdateTodoStatusRequest(status = if (completed) "completed" else "notStarted")
                var response = httpClient.patch(url) {
                    header(HttpHeaders.Authorization, "Bearer ${validToken()}")
                    contentType(ContentType.Application.Json)
                    setBody(payload)
                }
                if (response.status == HttpStatusCode.Unauthorized && refreshAccessToken()) {
                    response = httpClient.patch(url) {
                        header(HttpHeaders.Authorization, "Bearer ${validToken()}")
                        contentType(ContentType.Application.Json)
                        setBody(payload)
                    }
                }
                if (!response.status.isSuccess()) error("Erro ao atualizar tarefa MS To Do HTTP ${response.status.value}")
            }
        }

    suspend fun deleteTask(listId: String, taskId: String): Result<Unit> =
        withContext(Dispatchers.IO) {
            runCatching {
                val url = "https://graph.microsoft.com/v1.0/me/todo/lists/${listId.encodeURLPathPart()}/tasks/${taskId.encodeURLPathPart()}"
                var response = httpClient.delete(url) {
                    header(HttpHeaders.Authorization, "Bearer ${validToken()}")
                }
                if (response.status == HttpStatusCode.Unauthorized && refreshAccessToken()) {
                    response = httpClient.delete(url) {
                        header(HttpHeaders.Authorization, "Bearer ${validToken()}")
                    }
                }
                if (!response.status.isSuccess() && response.status != HttpStatusCode.NotFound) {
                    error("Erro ao excluir tarefa MS To Do HTTP ${response.status.value}")
                }
            }
        }

    private suspend fun authorizedGet(url: String, params: Map<String, String> = emptyMap()) =
        httpClient.get(url) {
            header(HttpHeaders.Authorization, "Bearer ${validToken()}")
            params.forEach { (k, v) -> parameter(k, v) }
        }.let { initial ->
            if (initial.status == HttpStatusCode.Unauthorized && refreshAccessToken()) {
                httpClient.get(url) {
                    header(HttpHeaders.Authorization, "Bearer ${validToken()}")
                    params.forEach { (k, v) -> parameter(k, v) }
                }
            } else {
                initial
            }
        }

    private suspend fun validToken(): String =
        credentials.getSecret(CredentialKeys.MICROSOFT_ACCESS_TOKEN)
            ?: error("Conta Microsoft To Do não conectada")

    companion object {
        private const val SCOPES = "Tasks.ReadWrite User.Read offline_access"
    }
}
