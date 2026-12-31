package com.personalcontrol.center.integrations.redmine

import com.personalcontrol.center.core.security.CredentialKeys
import com.personalcontrol.center.core.security.SecureCredentialStore
import io.ktor.client.HttpClient
import io.ktor.client.engine.okhttp.OkHttp
import io.ktor.client.plugins.HttpTimeout
import io.ktor.client.request.delete
import io.ktor.client.request.header
import io.ktor.client.request.preparePost
import io.ktor.client.request.setBody
import io.ktor.client.statement.HttpResponse
import io.ktor.client.statement.bodyAsChannel
import io.ktor.client.statement.bodyAsText
import io.ktor.http.ContentType
import io.ktor.http.HttpHeaders
import io.ktor.http.contentType
import io.ktor.http.isSuccess
import io.ktor.utils.io.readUTF8Line
import kotlinx.coroutines.withTimeoutOrNull
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.booleanOrNull
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.intOrNull
import kotlinx.serialization.json.put
import javax.inject.Inject
import javax.inject.Singleton

private const val DEMANDER_MCP = "https://mcp-interno.demander.com.br/mcp"
private const val MCP_PROTOCOL = "2025-03-26"
private const val MCP_SESSION = "Mcp-Session-Id"
private const val MCP_PROTOCOL_HEADER = "MCP-Protocol-Version"

internal data class WorkMovideskTicket(
    val id: Int,
    val title: String,
    val status: String,
    val context: String,
    val redmineId: Int?,
) {
    val url: String get() = "https://atendimento.demander.com.br/Ticket/Edit/$id"

    fun draftDescription(): String =
        "# Contextualização\nTicket Movidesk #$id · $url\n\n$context\n\n# O que fazer\n\n# O que é esperado\n\n# O que testar"
}

internal data class WorkSprintSuggestion(val projectId: Int, val versionId: Int, val parentId: Int)

@Singleton
class DemanderWorkMcp @Inject constructor(private val credentials: SecureCredentialStore) {
    private val responseJson = Json { ignoreUnknownKeys = true }
    private val http = HttpClient(OkHttp) {
        followRedirects = false
        install(HttpTimeout) {
            connectTimeoutMillis = 15_000
            requestTimeoutMillis = 70_000
            socketTimeoutMillis = 70_000
        }
    }

    suspend fun isConfigured() = credentials.hasSecret(CredentialKeys.DEMANDER_MCP_KEY)

    suspend fun saveKey(key: String) = credentials.putSecret(CredentialKeys.DEMANDER_MCP_KEY, key)

    internal suspend fun ticket(id: Int): Result<WorkMovideskTicket> = runCatching {
        val value = call("obter_ticket_completo", buildJsonObject { put("id_ticket", id) })
        val ticket = when (value) {
            is JsonArray -> value.filterIsInstance<JsonObject>().firstOrNull { it.number("id") == id }
            is JsonObject -> value.objectAt("ticket") ?: value.takeIf { it.number("id") == id }
            else -> null
        } ?: error("Ticket #$id não encontrado no Movidesk.")
        check(ticket.number("id") == id) { "O MCP retornou outro ticket." }
        val actions = (ticket["actions"] as? JsonArray).orEmpty().filterIsInstance<JsonObject>()
        val context = actions.sortedByDescending { it.string("createdDate") }.mapNotNull { it.string("description") }
            .map(::workPlainText).filter(String::isNotBlank).take(8).joinToString("\n\n").take(8_000)
        WorkMovideskTicket(id, ticket.string("subject").orEmpty(), ticket.string("status").orEmpty(), context,
            ticket.number("redmineIssueId")?.takeIf { it > 0 })
    }

    internal suspend fun linkTicket(ticket: WorkMovideskTicket, issueId: Int): Result<WorkMovideskTicket> = runCatching {
        val latest = ticket(ticket.id).getOrThrow()
        if (latest.redmineId == issueId) return@runCatching latest
        check(latest.redmineId == ticket.redmineId) { "O vínculo mudou no Movidesk. Consulte o ticket novamente." }
        val write = runCatching {
            call("vincular_ticket_redmine", buildJsonObject {
                put("id_ticket", ticket.id)
                put("id_tarefa_redmine", issueId)
            })
        }
        val updated = ticket(ticket.id).getOrNull()
        if (updated?.redmineId == issueId) return@runCatching updated
        write.getOrThrow()
        error("O Movidesk ainda não confirmou o vínculo. Consulte o ticket antes de tentar novamente.")
    }

    internal suspend fun suggestedSprint(): Result<WorkSprintSuggestion> = runCatching {
        val value = call("obter_tarefa_pai_sprint_atual", buildJsonObject {}) as? JsonObject
        val project = value?.number("project_id")
        val version = value?.objectAt("sprint")?.number("fixed_version_id")
        val parent = value?.number("parent_id")
        check(project != null && version != null && parent != null) { "O MCP não retornou um agrupador sugerido." }
        WorkSprintSuggestion(project, version, parent)
    }

    internal suspend fun issueHistory(issueId: Int): Result<RedmineIssueDto> = runCatching {
        val value = call("obter_tarefa_redmine_com_historico", buildJsonObject { put("id_tarefa", issueId) }) as? JsonObject
        val issue = value?.objectAt("issue") ?: error("O MCP não retornou a tarefa #$issueId.")
        val decoded = responseJson.decodeFromJsonElement(RedmineIssueDto.serializer(), issue)
        check(decoded.id == issueId) { "O MCP retornou outra tarefa." }
        decoded
    }

    private suspend fun call(tool: String, arguments: JsonObject): JsonElement {
        val key = credentials.getSecret(CredentialKeys.DEMANDER_MCP_KEY)
        check(!key.isNullOrBlank()) { "Configure sua chave do MCP técnico." }
        var session: String? = null
        var protocol = MCP_PROTOCOL
        try {
            val init = request(key, null, protocol, "initialize", 1, buildJsonObject {
                put("protocolVersion", MCP_PROTOCOL)
                put("capabilities", buildJsonObject {})
                put("clientInfo", buildJsonObject {
                    put("name", "LumiHome")
                    put("version", "1.0")
                })
            }) { response ->
                session = response.headers[MCP_SESSION]
                response.rpcResult(1)
            }
            protocol = init.string("protocolVersion") ?: MCP_PROTOCOL
            request(key, session, protocol, "notifications/initialized", null, null) { Unit }
            val result = request(key, session, protocol, "tools/call", 2, buildJsonObject {
                put("name", tool)
                put("arguments", arguments)
            }) { it.rpcResult(2) }
            check((result["isError"] as? JsonPrimitive)?.booleanOrNull != true) { "O MCP recusou a operação." }
            val structured = result["structuredContent"]
            val content = (result["content"] as? JsonArray).orEmpty().filterIsInstance<JsonObject>()
            val rawText = content.firstOrNull { it.string("type") == "text" }?.string("text")
            val payload = unwrapWorkPayload(structured ?: rawText?.let(::JsonPrimitive) ?: JsonPrimitive(""))
            val objectValue = payload as? JsonObject
            check(objectValue?.string("erro").isNullOrBlank()) { objectValue?.string("erro").orEmpty() }
            check((objectValue?.get("sucesso") as? JsonPrimitive)?.booleanOrNull != false) { "O MCP não concluiu a operação." }
            return payload
        } finally {
            val activeSession = session
            if (activeSession != null) withTimeoutOrNull(2_000) {
                runCatching {
                    http.delete(DEMANDER_MCP) {
                        header(HttpHeaders.Authorization, "Bearer $key")
                        header(MCP_SESSION, activeSession)
                        header(MCP_PROTOCOL_HEADER, protocol)
                    }
                }
            }
        }
    }

    private suspend fun <T> request(
        key: String, session: String?, protocol: String, method: String, id: Int?, params: JsonObject?,
        read: suspend (HttpResponse) -> T,
    ): T = http.preparePost(DEMANDER_MCP) {
        header(HttpHeaders.Accept, "application/json, text/event-stream")
        header(HttpHeaders.Authorization, "Bearer $key")
        if (session != null) header(MCP_SESSION, session)
        if (method != "initialize") header(MCP_PROTOCOL_HEADER, protocol)
        contentType(ContentType.Application.Json)
        setBody(buildJsonObject {
            put("jsonrpc", "2.0")
            id?.let { put("id", it) }
            put("method", method)
            params?.let { put("params", it) }
        }.toString())
    }.execute { response ->
        check(response.status.isSuccess()) { "MCP técnico HTTP ${response.status.value}." }
        read(response)
    }

    private suspend fun HttpResponse.rpcResult(id: Int): JsonObject {
        val type = headers[HttpHeaders.ContentType].orEmpty()
        val response = if (type.startsWith("text/event-stream")) {
            val channel = bodyAsChannel()
            val data = mutableListOf<String>()
            var matched: JsonObject? = null
            while (true) {
                val line = channel.readUTF8Line(1_048_576)
                if (line == null || line.isEmpty()) {
                    val message = runCatching { Json.parseToJsonElement(data.joinToString("\n")) as? JsonObject }.getOrNull()
                    data.clear()
                    if (message?.number("id") == id) {
                        matched = message
                        break
                    }
                    if (line == null) break
                } else if (line.startsWith("data:")) {
                    data.add(line.substringAfter(':').removePrefix(" "))
                }
            }
            matched
        } else {
            (Json.parseToJsonElement(bodyAsText()) as? JsonObject)?.takeIf { it.number("id") == id }
        } ?: error("Resposta inválida do MCP técnico.")
        if (response["error"] != null) error("O MCP técnico recusou a solicitação.")
        return response.objectAt("result") ?: error("O MCP técnico retornou uma resposta vazia.")
    }
}

internal fun unwrapWorkPayload(value: JsonElement): JsonElement = when (value) {
    is JsonObject -> if (value.size == 1 && value["result"] != null) unwrapWorkPayload(value.getValue("result")) else value
    is JsonPrimitive -> if (value.isString) runCatching { Json.parseToJsonElement(value.content) }
        .getOrNull()?.takeIf { it is JsonObject || it is JsonArray } ?: value else value
    else -> value
}

private fun JsonObject.objectAt(key: String) = get(key) as? JsonObject
private fun JsonObject.number(key: String) = (get(key) as? JsonPrimitive)?.intOrNull
private fun JsonObject.string(key: String) = (get(key) as? JsonPrimitive)?.let { if (it.isString) it.content else null }
private fun workPlainText(value: String) =
    android.text.Html.fromHtml(value, android.text.Html.FROM_HTML_MODE_LEGACY).toString().trim()
