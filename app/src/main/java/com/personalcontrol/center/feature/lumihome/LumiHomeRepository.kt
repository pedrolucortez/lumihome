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
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.delay
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.filterNotNull
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.shareIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.updateAndGet
import kotlinx.coroutines.withTimeoutOrNull
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.booleanOrNull
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.floatOrNull
import kotlinx.serialization.json.intOrNull
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import kotlinx.serialization.json.put
import java.io.File
import java.io.IOException
import javax.inject.Inject
import javax.inject.Singleton

private val domainServiceRegex = Regex("[a-z_]+")
private val entityIdRegex = Regex("[a-z_]+\\.[a-z0-9_]+")
private val cameraEntityRegex = Regex("camera\\.[a-z0-9_]+")

data class HomeEntity(val id: String, val state: String, val attributes: JsonObject) {
    val domain get() = id.substringBefore('.')
    val name get() = attributes["friendly_name"]?.jsonPrimitive?.content ?: id.substringAfter('.').replace('_', ' ')
    // Cenas e scripts nunca usados têm estado "unknown" e mesmo assim podem ser executados.
    val available get() = state != "unavailable" && (state != "unknown" || domain == "scene" || domain == "script")
    val on get() = state == "on" || state == "playing"
    val temperature get() = attributes["temperature"]?.jsonPrimitive?.floatOrNull
}

data class HomeConnection(
    val configured: Boolean = false,
    val connected: Boolean = false,
    val loading: Boolean = false,
    /** Mudanças chegam na hora pelo WebSocket. */
    val live: Boolean = false,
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
    private val layoutSnapshotFile = File(context.filesDir, "lumi_panel_layout.json")
    private val prettyJson = Json { ignoreUnknownKeys = true; encodeDefaults = true; prettyPrint = true }
    private val mutableConfig = MutableStateFlow(
        prefs.getString("home_config", null)
            ?.let { raw -> runCatching { json.decodeFromString<HomeConfig>(raw) }.getOrNull() } ?: HomeConfig(),
    )
    val config = mutableConfig.asStateFlow()

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Default)
    private val configWriteDispatcher = Dispatchers.IO.limitedParallelism(1)

    init {
        syncLayoutSnapshotFile()
    }

    fun layoutSnapshotPath(): String = layoutSnapshotFile.absolutePath

    fun syncLayoutSnapshotFile() {
        val cfg = mutableConfig.value
        val entities = mutable.value.entities
        scope.launch(Dispatchers.IO) {
            runCatching {
                val snapshot = PanelLayoutSnapshotBuilder.buildJson(
                    config = cfg,
                    entities = entities,
                    filePath = layoutSnapshotFile.absolutePath,
                    includeCatalog = true,
                )
                val tmp = File(layoutSnapshotFile.parentFile, "${layoutSnapshotFile.name}.tmp")
                tmp.writeText(prettyJson.encodeToString(JsonObject.serializer(), snapshot), Charsets.UTF_8)
                if (!tmp.renameTo(layoutSnapshotFile)) {
                    layoutSnapshotFile.writeText(tmp.readText(Charsets.UTF_8), Charsets.UTF_8)
                    tmp.delete()
                }
            }
        }
    }

    fun updateConfig(change: (HomeConfig) -> HomeConfig) {
        val updated = mutableConfig.updateAndGet(change)
        scope.launch(configWriteDispatcher) {
            prefs.edit().putString("home_config", json.encodeToString(updated)).apply()
        }
        syncLayoutSnapshotFile()
    }

    fun reloadFromStorage() {
        mutableConfig.value = prefs.getString("home_config", null)
            ?.let { raw -> runCatching { json.decodeFromString<HomeConfig>(raw) }.getOrNull() } ?: HomeConfig()
        syncLayoutSnapshotFile()
        credentialsVersion.update { it + 1 }
    }

    private val credentialsVersion = MutableStateFlow(0)
    private val socket = MutableStateFlow<HomeSocket?>(null)
    private val lock = Any()
    private var real: Map<String, HomeEntity> = emptyMap()
    private var expected: Map<String, String> = emptyMap()

    /** Mantém a conexão em tempo real enquanto alguma tela da casa estiver visível. */
    val live = flow<Unit> { credentialsVersion.collectLatest { keepConnected() } }
        .shareIn(scope, SharingStarted.WhileSubscribed(5_000))

    private suspend fun keepConnected() {
        var failures = 0
        while (true) {
            val url = savedUrl()
            val token = credentials.getSecret(tokenKey)
            if (url.isBlank() || token.isNullOrBlank()) {
                publish(emptyMap()) { HomeConnection() }
                return
            }
            mutable.update { it.copy(configured = true, loading = !it.connected) }
            try {
                runSocket(url, token) { failures = 0 }
            } catch (e: HomeAuthException) {
                // Insistir com um token recusado pode fazer o servidor bloquear o aparelho.
                mutable.value = HomeConnection(configured = true, error = e.message)
                return
            } catch (e: Exception) {
                currentCoroutineContext().ensureActive()
            }
            mutable.update { it.copy(live = false) }
            // Sem WebSocket, a consulta comum mantém o app funcionando.
            refresh()
            delay(minOf(30_000L, 1_000L shl minOf(failures++, 5)))
        }
    }

    private suspend fun runSocket(url: String, token: String, onReady: () -> Unit) {
        validateHomeUrl(url)
        http.webSocket(homeSocketUrl(url)) {
            val current = HomeSocket { send(Frame.Text(it)) }
            var subscription = 0
            try {
                for (frame in incoming) {
                    if (frame !is Frame.Text) continue
                    val message = json.parseToJsonElement(frame.readText()).jsonObject
                    val id = message["id"]?.jsonPrimitive?.intOrNull
                    when (message["type"]?.jsonPrimitive?.content) {
                        "auth_required" -> send(Frame.Text(buildJsonObject {
                            put("type", "auth")
                            put("access_token", token)
                        }.toString()))
                        "auth_invalid" -> throw HomeAuthException()
                        "auth_ok" -> {
                            subscription = current.post("subscribe_entities")
                            launch {
                                while (true) {
                                    delay(25_000)
                                    if (current.request("ping", timeoutMs = 10_000) == null) this@webSocket.cancel()
                                }
                            }
                        }
                        "event" -> if (id == subscription) {
                            val event = message["event"]?.jsonObject ?: continue
                            val first = socket.value !== current
                            publish(change = { applyEntityEvent(if (first) emptyMap() else it, event) },
                                confirmed = changedStates(event)) {
                                it.copy(configured = true, connected = true, loading = false, live = true, error = null)
                            }
                            if (first) {
                                socket.value = current
                                onReady()
                            }
                        }
                        "result", "pong" -> if (id != null) current.complete(id, message)
                    }
                }
            } finally {
                socket.compareAndSet(current, null)
                current.close()
            }
        }
    }

    private fun publish(entities: Map<String, HomeEntity>, connection: (HomeConnection) -> HomeConnection) =
        publish({ entities }, entities.keys, connection)

    private fun publish(change: (Map<String, HomeEntity>) -> Map<String, HomeEntity> = { it },
                        confirmed: Set<String> = emptySet(),
                        connection: (HomeConnection) -> HomeConnection = { it }) = synchronized(lock) {
        real = change(real)
        expected = expected - confirmed
        val shown = real.values.map { entity -> expected[entity.id]?.let { entity.copy(state = it) } ?: entity }
        mutable.value = connection(mutable.value).copy(entities = shown)
    }

    /** Mostra o resultado de ligar ou desligar na hora. Volta ao estado real se o servidor não confirmar. */
    private fun expect(service: String, ids: List<String>) {
        val state = when (service) { "turn_on" -> "on"; "turn_off" -> "off"; else -> return }
        val switchable = ids.filter { it.substringBefore('.') in setOf("light", "switch", "fan", "automation", "humidifier") }
        if (switchable.isEmpty()) return
        synchronized(lock) { expected = expected + switchable.associateWith { state } }
        publish()
        scope.launch {
            delay(6_000)
            publish(confirmed = switchable.toSet())
        }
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
        publish(entities.associateBy { it.id }) { HomeConnection(configured = true, connected = true) }
        credentialsVersion.update { it + 1 }
    }

    suspend fun disconnect() {
        credentials.clearAll(urlKey, tokenKey)
        publish(emptyMap()) { HomeConnection() }
        credentialsVersion.update { it + 1 }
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
            401, 403 -> throw HomeAuthException()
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
        mutable.update { it.copy(configured = true, loading = !it.connected) }
        return runCatching {
            val entities = fetchEntities(url, token)
            publish(entities.associateBy { it.id }) {
                it.copy(configured = true, connected = true, loading = false, error = null)
            }
        }.onFailure { failure ->
            currentCoroutineContext().ensureActive()
            mutable.update {
                it.copy(connected = false, loading = false, live = false, error = failure.message ?: "Falha na conexão.")
            }
        }
    }

    suspend fun service(domain: String, service: String, ids: List<String>,
                        extra: JsonObject = JsonObject(emptyMap())): Result<Unit> = runCatching {
        require(domain.matches(domainServiceRegex) && service.matches(domainServiceRegex))
        require(ids.isNotEmpty() && ids.all { it.matches(entityIdRegex) })
        expect(service, ids)
        val target = JsonArray(ids.map(::JsonPrimitive))
        val current = socket.value
        if (current == null) postService(domain, service, target, extra) else {
            // Sem repetir por HTTP em caso de demora: um comando de alternar seria executado duas vezes.
            val reply = current.request("call_service", buildJsonObject {
                put("domain", domain)
                put("service", service)
                put("service_data", extra)
                put("target", buildJsonObject { put("entity_id", target) })
            }) ?: error("O Home Assistant demorou para responder ao comando.")
            if (reply["success"]?.jsonPrimitive?.booleanOrNull != true) {
                val reason = (reply["error"] as? JsonObject)?.get("message")?.jsonPrimitive?.content
                error("Comando recusado" + reason?.let { ": $it" }.orEmpty())
            }
        }
    }.onFailure {
        currentCoroutineContext().ensureActive()
        publish(confirmed = ids.toSet())
    }

    private suspend fun postService(domain: String, service: String, target: JsonArray, extra: JsonObject) {
        val url = savedUrl()
        val token = credentials.getSecret(tokenKey) ?: error("Conecte o Home Assistant.")
        validateHomeUrl(url)
        val response = http.post("$url/api/services/$domain/$service") {
            bearerAuth(token)
            contentType(ContentType.Application.Json)
            setBody(buildJsonObject {
                put("entity_id", target)
                extra.forEach { (key, value) -> put(key, value) }
            }.toString())
        }
        check(response.status.value in 200..299) { "Comando recusado: HTTP ${response.status.value}" }
        refresh().getOrThrow()
    }

    /** Pede ao Home Assistant o endereço HLS da câmera pela conexão já aberta. */
    suspend fun cameraStream(entityId: String): Result<String> = runCatching {
        require(entityId.matches(cameraEntityRegex))
        val current = withTimeoutOrNull(10_000) { socket.filterNotNull().first() }
            ?: error("Sem conexão em tempo real com o Home Assistant.")
        val reply = current.request("camera/stream", buildJsonObject {
            put("entity_id", entityId)
            put("format", "hls")
        }) ?: error("O Home Assistant não respondeu ao pedido de vídeo.")
        homeStreamUrl(savedUrl(), reply)
    }.onFailure { currentCoroutineContext().ensureActive() }

    suspend fun cameraImage(entityId: String): ByteArray? = runCatching {
        require(entityId.matches(cameraEntityRegex))
        val url = savedUrl()
        val token = credentials.getSecret(tokenKey) ?: return null
        validateHomeUrl(url)
        val response = http.get("$url/api/camera_proxy/$entityId") { bearerAuth(token) }
        if (response.status.value in 200..299) response.body<ByteArray>() else null
    }.getOrNull()
}
