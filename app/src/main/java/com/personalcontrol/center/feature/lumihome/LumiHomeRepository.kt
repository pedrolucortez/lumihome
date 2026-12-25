package com.personalcontrol.center.feature.lumihome

import com.personalcontrol.center.core.security.SecureCredentialStore
import io.ktor.client.HttpClient
import io.ktor.client.call.body
import io.ktor.client.request.bearerAuth
import io.ktor.client.request.get
import io.ktor.client.request.post
import io.ktor.client.request.setBody
import io.ktor.client.statement.bodyAsText
import io.ktor.http.ContentType
import io.ktor.http.contentType
import androidx.datastore.preferences.core.stringPreferencesKey
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.floatOrNull
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import kotlinx.serialization.json.put
import java.net.URI
import javax.inject.Inject
import javax.inject.Singleton

data class HomeEntity(val id: String, val state: String, val attributes: JsonObject) {
    val domain get() = id.substringBefore('.')
    val name get() = attributes["friendly_name"]?.jsonPrimitive?.content ?: id.substringAfter('.').replace('_', ' ')
    val available get() = state != "unavailable" && state != "unknown"
    val on get() = state == "on" || state == "playing"
    val temperature get() = attributes["temperature"]?.jsonPrimitive?.floatOrNull
}

data class HomeConnection(
    val configured: Boolean = false,
    val connected: Boolean = false,
    val loading: Boolean = false,
    val entities: List<HomeEntity> = emptyList(),
    val error: String? = null,
)

@Singleton
class LumiHomeRepository @Inject constructor(
    private val http: HttpClient,
    private val credentials: SecureCredentialStore,
    private val json: Json,
) {
    private val urlKey = stringPreferencesKey("lumi_home_url")
    private val tokenKey = stringPreferencesKey("lumi_home_token")
    private val mutable = MutableStateFlow(HomeConnection())
    val state = mutable.asStateFlow()

    suspend fun configure(url: String, token: String): Result<Unit> = runCatching {
        val normalized = url.trim().trimEnd('/')
        validateUrl(normalized)
        require(token.isNotBlank() || (normalized == savedUrl() && credentials.hasSecret(tokenKey))) {
            "Informe o token de acesso para este endereço."
        }
        credentials.putSecret(urlKey, normalized)
        if (token.isNotBlank()) credentials.putSecret(tokenKey, token)
        mutable.value = HomeConnection(configured = true)
        refresh().getOrThrow()
    }

    suspend fun disconnect() {
        credentials.clearAll(urlKey, tokenKey)
        mutable.value = HomeConnection()
    }

    private fun validateUrl(url: String) {
        val uri = URI(url)
        val host = uri.host?.lowercase() ?: error("Endereço inválido.")
        val octets = host.split('.').mapNotNull { it.toIntOrNull() }
        val privateIp = octets.size == 4 && octets.all { it in 0..255 } && (
            octets[0] == 10 || octets[0] == 127 ||
                (octets[0] == 192 && octets[1] == 168) ||
                (octets[0] == 172 && octets[1] in 16..31)
            )
        val local = host == "localhost" || host.endsWith(".local") || privateIp
        require(uri.userInfo == null && uri.query == null && uri.fragment == null &&
            (uri.scheme == "https" || (uri.scheme == "http" && local))) {
            "Use HTTPS ou HTTP em um endereço local."
        }
    }

    suspend fun savedUrl(): String = credentials.getSecret(urlKey).orEmpty()

    suspend fun refresh(): Result<Unit> {
        val url = credentials.getSecret(urlKey)
        val token = credentials.getSecret(tokenKey)
        if (url.isNullOrBlank() || token.isNullOrBlank()) {
            mutable.value = HomeConnection()
            return Result.success(Unit)
        }
        mutable.value = mutable.value.copy(configured = true, loading = true, error = null)
        return runCatching {
            validateUrl(url)
            val response = http.get("$url/api/states") { bearerAuth(token) }
            check(response.status.value in 200..299) { "Home Assistant: HTTP ${response.status.value}" }
            val entities = json.parseToJsonElement(response.bodyAsText()).jsonArray.mapNotNull { element ->
                runCatching {
                    val obj = element.jsonObject
                    HomeEntity(
                        obj.getValue("entity_id").jsonPrimitive.content,
                        obj.getValue("state").jsonPrimitive.content,
                        obj["attributes"]?.jsonObject ?: JsonObject(emptyMap()),
                    )
                }.getOrNull()
            }
            mutable.value = HomeConnection(configured = true, connected = true, entities = entities)
        }.onFailure {
            mutable.value = HomeConnection(configured = true, error = it.message ?: "Falha na conexão.")
        }
    }

    suspend fun service(domain: String, service: String, entityId: String, extra: JsonObject = JsonObject(emptyMap())): Result<Unit> =
        runCatching {
            require(domain.matches(Regex("[a-z_]+")) && service.matches(Regex("[a-z_]+")))
            require(entityId.matches(Regex("[a-z_]+\\.[a-z0-9_]+")))
            val url = savedUrl()
            val token = credentials.getSecret(tokenKey) ?: error("Conecte o Home Assistant.")
            validateUrl(url)
            val response = http.post("$url/api/services/$domain/$service") {
                bearerAuth(token)
                contentType(ContentType.Application.Json)
                setBody(buildJsonObject {
                    put("entity_id", entityId)
                    extra.forEach { (key, value) -> put(key, value) }
                }.toString())
            }
            check(response.status.value in 200..299) { "Comando recusado: HTTP ${response.status.value}" }
            refresh().getOrThrow()
        }

    suspend fun cameraImage(entityId: String): ByteArray? = runCatching {
        require(entityId.matches(Regex("camera\\.[a-z0-9_]+")))
        val url = savedUrl()
        val token = credentials.getSecret(tokenKey) ?: return null
        validateUrl(url)
        val response = http.get("$url/api/camera_proxy/$entityId") { bearerAuth(token) }
        if (response.status.value in 200..299) response.body<ByteArray>() else null
    }.getOrNull()
}
