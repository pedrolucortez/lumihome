package com.personalcontrol.center.feature.lumihome

import android.content.Context
import com.personalcontrol.center.core.security.SecureCredentialStore
import dagger.hilt.android.qualifiers.ApplicationContext
import io.ktor.client.HttpClient
import io.ktor.client.call.body
import io.ktor.client.plugins.websocket.webSocket
import io.ktor.client.request.bearerAuth
import io.ktor.client.request.get
import io.ktor.client.request.post
import io.ktor.client.request.setBody
import io.ktor.client.statement.bodyAsText
import io.ktor.http.ContentType
import io.ktor.http.contentType
import io.ktor.websocket.Frame
import io.ktor.websocket.readText
import androidx.datastore.preferences.core.stringPreferencesKey
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.updateAndGet
import kotlinx.coroutines.withTimeoutOrNull
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.floatOrNull
import kotlinx.serialization.json.intOrNull
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import kotlinx.serialization.json.put
import java.io.IOException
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
    @ApplicationContext context: Context,
) {
    private val urlKey = stringPreferencesKey("lumi_home_url")
    private val tokenKey = stringPreferencesKey("lumi_home_token")
    private val mutable = MutableStateFlow(HomeConnection())
    val state = mutable.asStateFlow()
    private val prefs = context.getSharedPreferences("lumi_home_ui", Context.MODE_PRIVATE)
    private val mutableConfig = MutableStateFlow(
        prefs.getString("home_config", null)
            ?.let { raw -> runCatching { json.decodeFromString<HomeConfig>(raw) }.getOrNull() } ?: HomeConfig(),
    )
    val config = mutableConfig.asStateFlow()

    fun updateConfig(change: (HomeConfig) -> HomeConfig) {
        val updated = mutableConfig.updateAndGet(change)
        prefs.edit().putString("home_config", json.encodeToString(updated)).apply()
    }

    suspend fun configure(url: String, token: String): Result<Unit> = runCatching {
        val normalized = homeBaseUrl(url)
        validateHomeUrl(normalized)
        val accessToken = token.trim().ifBlank {
            credentials.getSecret(tokenKey)?.takeIf { normalized == savedUrl() }
        }
        require(!accessToken.isNullOrBlank()) { "Informe o token de acesso para este endereço." }
        // Testa antes de gravar para não perder uma conexão que já funciona.
        val entities = fetchEntities(normalized, accessToken)
        credentials.putSecret(urlKey, normalized)
        credentials.putSecret(tokenKey, accessToken)
        mutable.value = HomeConnection(configured = true, connected = true, entities = entities)
    }

    suspend fun disconnect() {
        credentials.clearAll(urlKey, tokenKey)
        mutable.value = HomeConnection()
    }

    private suspend fun fetchEntities(url: String, token: String): List<HomeEntity> {
        validateHomeUrl(url)
        val response = try {
            http.get("$url/api/states") { bearerAuth(token) }
        } catch (e: IOException) {
            throw IOException("Não foi possível acessar o Home Assistant. Confira o endereço e a rede.", e)
        }
        when (response.status.value) {
            in 200..299 -> Unit
            401, 403 -> error("O Home Assistant recusou o token de acesso.")
            else -> error("Home Assistant: HTTP ${response.status.value}")
        }
        val states = runCatching { json.parseToJsonElement(response.bodyAsText()).jsonArray }
            .getOrElse { error("O endereço não respondeu como um Home Assistant.") }
        return states.mapNotNull { element ->
            runCatching {
                val obj = element.jsonObject
                HomeEntity(
                    obj.getValue("entity_id").jsonPrimitive.content,
                    obj.getValue("state").jsonPrimitive.content,
                    obj["attributes"]?.jsonObject ?: JsonObject(emptyMap()),
                )
            }.getOrNull()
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
            val entities = fetchEntities(url, token)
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
            validateHomeUrl(url)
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

    /** Pede ao Home Assistant o endereço HLS da câmera. O serviço só existe na API WebSocket. */
    suspend fun cameraStream(entityId: String): Result<String> = runCatching {
        require(entityId.matches(Regex("camera\\.[a-z0-9_]+")))
        val url = savedUrl()
        val token = credentials.getSecret(tokenKey) ?: error("Conecte o Home Assistant.")
        validateHomeUrl(url)
        val reply = withTimeoutOrNull(20_000) {
            var result: JsonObject? = null
            http.webSocket(homeSocketUrl(url)) {
                for (frame in incoming) {
                    if (frame !is Frame.Text) continue
                    val message = json.parseToJsonElement(frame.readText()).jsonObject
                    when (message["type"]?.jsonPrimitive?.content) {
                        "auth_required" -> send(Frame.Text(buildJsonObject {
                            put("type", "auth")
                            put("access_token", token)
                        }.toString()))
                        "auth_invalid" -> error("O Home Assistant recusou o token de acesso.")
                        "auth_ok" -> send(Frame.Text(buildJsonObject {
                            put("id", 1)
                            put("type", "camera/stream")
                            put("entity_id", entityId)
                            put("format", "hls")
                        }.toString()))
                        "result" -> if (message["id"]?.jsonPrimitive?.intOrNull == 1) {
                            result = message
                            break
                        }
                    }
                }
            }
            result
        } ?: error("O Home Assistant não respondeu ao pedido de vídeo.")
        homeStreamUrl(url, reply)
    }

    suspend fun cameraImage(entityId: String): ByteArray? = runCatching {
        require(entityId.matches(Regex("camera\\.[a-z0-9_]+")))
        val url = savedUrl()
        val token = credentials.getSecret(tokenKey) ?: return null
        validateHomeUrl(url)
        val response = http.get("$url/api/camera_proxy/$entityId") { bearerAuth(token) }
        if (response.status.value in 200..299) response.body<ByteArray>() else null
    }.getOrNull()
}
