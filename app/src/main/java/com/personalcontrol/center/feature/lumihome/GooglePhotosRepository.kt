package com.personalcontrol.center.feature.lumihome

import androidx.compose.ui.graphics.ImageBitmap
import androidx.datastore.preferences.core.stringPreferencesKey
import com.personalcontrol.center.core.security.SecureCredentialStore
import io.ktor.client.HttpClient
import io.ktor.client.engine.okhttp.OkHttp
import io.ktor.client.plugins.HttpTimeout
import io.ktor.client.request.*
import io.ktor.client.request.forms.submitForm
import io.ktor.client.statement.bodyAsBytes
import io.ktor.client.statement.bodyAsText
import io.ktor.http.Parameters
import io.ktor.http.contentType
import kotlinx.coroutines.*
import kotlinx.coroutines.flow.*
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.serialization.json.*
import java.net.URI
import java.net.URLEncoder
import java.util.UUID
import javax.inject.Inject
import javax.inject.Singleton

data class GooglePhotosState(
    val connected: Boolean = false,
    val busy: Boolean = false,
    val code: String? = null,
    val verificationUrl: String? = null,
    val settingsUrl: String? = null,
    val sources: List<String> = emptyList(),
    val sourcesSet: Boolean = false,
    val revision: Long = 0,
    val pollSeconds: Long = 10,
    val error: String? = null,
)

@Singleton
class GooglePhotosRepository @Inject constructor(
    private val credentials: SecureCredentialStore,
    private val json: Json,
) {
    // Photo URLs and OAuth data must never enter the shared HTTP request log.
    private val http = HttpClient(OkHttp) {
        install(HttpTimeout) {
            connectTimeoutMillis = 15_000
            requestTimeoutMillis = 20_000
            socketTimeoutMillis = 20_000
        }
    }
    private val client = stringPreferencesKey("photos_ambient_client")
    private val secret = stringPreferencesKey("photos_ambient_secret")
    private val refresh = stringPreferencesKey("photos_ambient_refresh")
    private val device = stringPreferencesKey("photos_ambient_device")
    private val request = stringPreferencesKey("photos_ambient_request")
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private val mutex = Mutex()
    private val urlsMutex = Mutex()
    private var cachedUrls = emptyList<String>()
    private var urlsDevice: String? = null
    private var urlsExpire = 0L
    private val images = object : android.util.LruCache<String, ImageBitmap>(24 * 1024 * 1024) {
        override fun sizeOf(key: String, value: ImageBitmap): Int = value.width * value.height * 4
    }
    private val mutable = MutableStateFlow(GooglePhotosState())
    val state = mutable.asStateFlow()
    private var authJob: Job? = null
    private var sourcePoll: Job? = null
    private var access = ""
    private var expires = 0L

    init { scope.launch {
        if (credentials.hasSecret(refresh)) {
            mutable.value = GooglePhotosState(connected = true)
            if (credentials.hasSecret(device)) runCatching { updateDevice() }.onFailure { report(it) }
        }
    } }

    fun reloadFromStorage() {
        access = ""
        expires = 0L
        scope.launch {
            if (credentials.hasSecret(refresh)) {
                mutable.value = GooglePhotosState(connected = true)
                if (credentials.hasSecret(device)) runCatching { updateDevice() }.onFailure { report(it) }
            } else {
                mutable.value = GooglePhotosState()
            }
        }
    }

    private fun encode(value: String) = URLEncoder.encode(value, "UTF-8")
    private fun JsonObject.str(key: String) = this[key]?.jsonPrimitive?.contentOrNull
    private fun parse(raw: String) = json.parseToJsonElement(raw).jsonObject
    private fun report(error: Throwable) {
        if (error is CancellationException) throw error
        mutable.update { it.copy(busy = false, error = error.message?.takeIf { it.length < 180 } ?: "Falha na conexão com Google Fotos.") }
    }
    private suspend fun form(url: String, fields: Map<String, String>): Pair<Int, JsonObject> {
        val response = http.submitForm(url, formParameters = Parameters.build { fields.forEach { (k, v) -> append(k, v) } })
        return response.status.value to parse(response.bodyAsText())
    }
    private fun tokenResult(status: Int, body: JsonObject) {
        if (status !in 200..299) error("Google OAuth: ${body.str("error") ?: "HTTP $status"}.")
    }
    private fun cacheAccess(body: JsonObject) {
        access = body.str("access_token") ?: error("Google não retornou acesso.")
        expires = System.currentTimeMillis() + ((body.str("expires_in")?.toLongOrNull() ?: 3600) - 60).coerceAtLeast(0) * 1000
    }
    private suspend fun accessToken(): String = mutex.withLock {
        if (access.isNotBlank() && System.currentTimeMillis() < expires) return@withLock access
        val id = credentials.getSecret(client) ?: error("Configure o cliente Google.")
        val key = credentials.getSecret(secret) ?: error("Configure o cliente Google.")
        val token = credentials.getSecret(refresh) ?: error("Conecte o Google Fotos.")
        val (status, body) = form("https://oauth2.googleapis.com/token", mapOf(
            "client_id" to id, "client_secret" to key, "refresh_token" to token, "grant_type" to "refresh_token"))
        tokenResult(status, body)
        cacheAccess(body)
        body.str("refresh_token")?.let { credentials.putSecret(refresh, it) }
        access
    }
    private suspend fun api(path: String, method: String = "GET", body: JsonObject? = null): JsonObject {
        val token = accessToken()
        val response = http.request("https://photosambient.googleapis.com/v1/$path") {
            this.method = io.ktor.http.HttpMethod.parse(method)
            bearerAuth(token)
            if (body != null) {
                contentType(io.ktor.http.ContentType.Application.Json)
                setBody(body.toString())
            }
        }
        if (response.status.value !in 200..299) {
            if (response.status.value == 403) error("Verifique a permissão da API Ambient no Google Cloud.")
            error("Google Fotos: HTTP ${response.status.value}.")
        }
        val raw = response.bodyAsText()
        return if (raw.isBlank()) buildJsonObject {} else parse(raw)
    }

    fun connect(rawId: String, rawSecret: String) {
        val id = rawId.trim()
        val key = rawSecret.trim()
        if (id.isBlank() || key.isBlank()) {
            mutable.update { it.copy(error = "Informe o ID e a chave do cliente OAuth.") }
            return
        }
        authJob?.cancel()
        authJob = scope.launch {
            mutable.update { it.copy(busy = true, error = null, code = null, verificationUrl = null) }
            try {
                val requestId = UUID.randomUUID().toString()
                val stateJson = buildJsonObject { put("requestId", requestId); put("displayName", "Lumi Home") }.toString()
                val response = http.post("https://oauth2.googleapis.com/device/code") {
                    contentType(io.ktor.http.ContentType.Application.Json)
                    setBody(buildJsonObject {
                        put("client_id", id)
                        put("scope", "profile https://www.googleapis.com/auth/photosambient.mediaitems")
                        put("state", stateJson)
                    }.toString())
                }
                val status = response.status.value
                val auth = parse(response.bodyAsText())
                tokenResult(status, auth)
                val code = auth.str("device_code") ?: error("Código de autorização ausente.")
                val userCode = auth.str("user_code") ?: error("Código de usuário ausente.")
                val url = auth.str("verification_url") ?: auth.str("verification_uri") ?: error("Link de autorização ausente.")
                require(isGoogleUrl(url)) { "Link de autorização inválido." }
                mutable.update { it.copy(busy = false, code = userCode, verificationUrl = url) }
                var interval = (auth.str("interval")?.toLongOrNull() ?: 5).coerceAtLeast(1)
                val deadline = System.currentTimeMillis() + (auth.str("expires_in")?.toLongOrNull() ?: 600) * 1000
                var authorized: JsonObject? = null
                while (System.currentTimeMillis() < deadline) {
                    delay(interval * 1000)
                    val (s, result) = form("https://oauth2.googleapis.com/token", mapOf(
                        "client_id" to id, "client_secret" to key, "device_code" to code,
                        "grant_type" to "urn:ietf:params:oauth:grant-type:device_code"))
                    when {
                        s in 200..299 -> { authorized = result; break }
                        result.str("error") == "authorization_pending" -> Unit
                        result.str("error") == "slow_down" -> interval += 5
                        else -> tokenResult(s, result)
                    }
                }
                val tokens = authorized ?: error("Código expirado. Conecte novamente.")
                val refreshToken = tokens.str("refresh_token") ?: error("Google não retornou acesso permanente. Autorize novamente.")
                credentials.putSecret(client, id)
                credentials.putSecret(secret, key)
                credentials.putSecret(refresh, refreshToken)
                credentials.putSecret(request, requestId)
                cacheAccess(tokens)
                mutable.value = GooglePhotosState(connected = true, busy = true)
                val created = api("devices?requestId=${encode(requestId)}", "POST", buildJsonObject { put("displayName", "Lumi Home") })
                saveDevice(created)
            } catch (e: Exception) { report(e) }
        }
    }

    private suspend fun saveDevice(obj: JsonObject) {
        val id = obj.str("id") ?: error("Google não retornou o identificador do dispositivo.")
        credentials.putSecret(device, id)
        credentials.clearAll(request)
        applyDevice(obj)
    }
    private fun applyDevice(obj: JsonObject) {
        val url = obj.str("settingsUri")?.takeIf(::isGoogleUrl)
        val sources = (obj["mediaSources"] as? JsonArray).orEmpty().mapNotNull {
            (it as? JsonObject)?.str("displayName")
        }
        val seconds = (obj["pollingConfig"] as? JsonObject)?.str("pollInterval")
            ?.removeSuffix("s")?.toDoubleOrNull()?.toLong()?.coerceAtLeast(5) ?: 10
        mutable.update { GooglePhotosState(connected = true, settingsUrl = url, sources = sources,
            sourcesSet = obj["mediaSourcesSet"]?.jsonPrimitive?.booleanOrNull == true,
            revision = it.revision + 1, pollSeconds = seconds) }
        if (!mutable.value.sourcesSet && sourcePoll?.isActive != true) {
            sourcePoll = scope.launch {
                while (isActive && mutable.value.connected && !mutable.value.sourcesSet) {
                    delay(mutable.value.pollSeconds.coerceIn(5, 300) * 1000)
                    runCatching { updateDevice() }
                }
            }
        }
    }
    private suspend fun updateDevice() {
        val id = credentials.getSecret(device)
        if (id != null) applyDevice(api("devices/${encode(id)}"))
    }
    fun sync() { scope.launch {
        mutable.update { it.copy(busy = true, error = null) }
        try {
            if (credentials.getSecret(device) == null && credentials.hasSecret(refresh)) {
                val requestId = credentials.getSecret(request) ?: error("Conecte novamente.")
                // A previous create may have succeeded without its response reaching us.
                runCatching { api("devices/${encode(requestId)}", "DELETE") }
                val created = api("devices?requestId=${encode(requestId)}", "POST", buildJsonObject { put("displayName", "Lumi Home") })
                saveDevice(created)
            } else {
                urlsMutex.withLock { urlsExpire = 0 }
                updateDevice()
            }
        } catch (e: Exception) { report(e) }
    } }
    fun cancelAuthorization() {
        authJob?.cancel()
        mutable.update { it.copy(busy = false, code = null, verificationUrl = null, error = null) }
    }
    fun disconnect() {
        authJob?.cancel()
        sourcePoll?.cancel()
        scope.launch {
            val id = credentials.getSecret(device)
            if (id != null) runCatching { api("devices/${encode(id)}", "DELETE") }
            credentials.clearAll(client, secret, refresh, device, request)
            mutex.withLock { access = ""; expires = 0 }
            urlsMutex.withLock { cachedUrls = emptyList(); urlsDevice = null; urlsExpire = 0 }
            images.evictAll()
            mutable.value = GooglePhotosState()
        }
    }

    private suspend fun mediaUrls(id: String): List<String> = urlsMutex.withLock {
        if (urlsDevice == id && System.currentTimeMillis() < urlsExpire) return@withLock cachedUrls
        val result = api("mediaItems?deviceId=${encode(id)}&pageSize=50")
        cachedUrls = (result["mediaItems"] as? JsonArray).orEmpty().mapNotNull { item ->
            val file = (item as? JsonObject)?.get("mediaFile") as? JsonObject
            file?.str("baseUrl")?.takeIf { file.str("mimeType")?.startsWith("image/") == true && isPhotoUrl(it) }
        }
        urlsDevice = id
        urlsExpire = System.currentTimeMillis() + 30 * 60 * 1000L
        cachedUrls
    }

    /** Called only while the Home photo tile is visible. Base URLs expire after 60 minutes. */
    fun frames(): Flow<ImageBitmap?> = flow {
        var index = 0
        while (currentCoroutineContext().isActive) {
            val id = credentials.getSecret(device)
            if (id == null) { emit(null); return@flow }
            val urls = try {
                mediaUrls(id)
            } catch (e: Exception) {
                if (e is CancellationException) throw e
                emit(null); delay(60_000); continue
            }
            if (urls.isEmpty()) { emit(null); delay(60_000); continue }
            val url = urls[index % urls.size]
            val frame = images.get(url) ?: try {
                val token = accessToken()
                val response = http.get("$url=w1280-h720") { bearerAuth(token) }
                if (response.status.value in 200..299) {
                    withContext(Dispatchers.Default) { decodeShot(response.bodyAsBytes()) }?.also { images.put(url, it) }
                } else null
            } catch (e: Exception) { if (e is CancellationException) throw e; null }
            if (frame != null) emit(frame)
            index = (index + 1) % urls.size
            delay(15_000)
        }
    }.flowOn(Dispatchers.IO)

    companion object {
        internal fun isGoogleUrl(raw: String): Boolean = runCatching {
            val u = URI(raw)
            u.scheme == "https" && u.userInfo == null && u.port in listOf(-1, 443) && (u.host == "google.com" || u.host?.endsWith(".google.com") == true)
        }.getOrDefault(false)
        internal fun isPhotoUrl(raw: String): Boolean = runCatching {
            val u = URI(raw)
            u.scheme == "https" && u.userInfo == null && u.port in listOf(-1, 443) && u.host?.endsWith(".googleusercontent.com") == true
        }.getOrDefault(false)
    }
}
