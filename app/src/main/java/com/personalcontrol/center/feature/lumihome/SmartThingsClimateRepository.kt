package com.personalcontrol.center.feature.lumihome

import androidx.datastore.preferences.core.stringPreferencesKey
import com.personalcontrol.center.core.security.CredentialKeys
import com.personalcontrol.center.core.security.OAuthCallbackManager
import com.personalcontrol.center.core.security.PendingOAuthSession
import com.personalcontrol.center.core.security.PkceHelper
import com.personalcontrol.center.core.security.SecureCredentialStore
import io.ktor.client.HttpClient
import io.ktor.client.request.*
import io.ktor.client.request.forms.submitForm
import io.ktor.client.statement.bodyAsText
import io.ktor.http.ContentType
import io.ktor.http.HttpHeaders
import io.ktor.http.Parameters
import io.ktor.http.contentType
import kotlinx.coroutines.*
import kotlinx.coroutines.flow.*
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.*
import java.io.IOException
import javax.inject.Inject
import javax.inject.Singleton

data class SmartThingsClimateState(
    val configured: Boolean = false,
    val loading: Boolean = false,
    val entities: List<HomeEntity> = emptyList(),
    val error: String? = null,
    val authMode: SmartThingsAuthMode = SmartThingsAuthMode.NONE,
    val tokenExpiresAtMs: Long? = null,
    val lastRefreshedAtMs: Long? = null,
    val refreshCount: Int = 0,
    val needsReauth: Boolean = false,
    val savedClientId: String = "",
    val savedRedirectUri: String = SmartThingsOAuth.DEFAULT_REDIRECT_URI,
    val hasSavedClientSecret: Boolean = false,
)

private val smartThingsDeviceIdRegex = Regex("[a-zA-Z0-9-]+")

private data class PendingSmartThingsOAuth(
    val state: String,
    val config: SmartThingsOAuthConfig,
)

/** SmartThings cloud devices exposed as climate entities for the Lumi Home controls. */
@Singleton
class SmartThingsClimateRepository @Inject constructor(
    private val http: HttpClient,
    private val credentials: SecureCredentialStore,
    private val json: Json,
    private val oauthManager: OAuthCallbackManager,
) {
    private val tokenKey = stringPreferencesKey("lumi_smartthings_token")
    private val mutable = MutableStateFlow(SmartThingsClimateState())
    val state = mutable.asStateFlow()
    private val version = MutableStateFlow(0)
    private val mutex = Mutex()
    @Volatile private var loadedAt = 0L
    @Volatile private var pendingOAuth: PendingSmartThingsOAuth? = null

    private val tokenManager = SmartThingsTokenManager(
        loadConfig = { loadOAuthConfig() },
        loadTokens = { loadOAuthTokens() },
        saveTokens = { saveOAuthTokens(it) },
        exchangeRefresh = { config, current -> exchangeRefreshToken(config, current) },
    )

    val live: Flow<Unit> = flow {
        version.collectLatest {
            val mode = resolveAuthMode()
            if (mode == SmartThingsAuthMode.NONE) {
                val cfg = loadOAuthConfig()
                mutable.value = SmartThingsClimateState(
                    savedClientId = cfg?.clientId.orEmpty(),
                    savedRedirectUri = cfg?.redirectUri ?: SmartThingsOAuth.DEFAULT_REDIRECT_URI,
                    hasSavedClientSecret = !cfg?.clientSecret.isNullOrBlank(),
                )
            } else {
                syncAuthMetadata(mode)
                // Trocar de tela não deve repetir uma consulta recente: a Samsung limita os pedidos.
                val age = android.os.SystemClock.elapsedRealtime() - loadedAt
                if (loadedAt > 0 && age < 15_000) {
                    mutable.update { it.copy(configured = true, authMode = mode) }
                    delay(30_000 - age)
                }
                while (currentCoroutineContext().isActive) {
                    refresh()
                    delay(30_000)
                }
            }
        }
    }

    /** Configures a legacy 24h Personal Access Token (fallback). */
    suspend fun configure(raw: String): Result<Unit> = runCatching {
        val token = raw.trim().ifBlank { credentials.getSecret(tokenKey).orEmpty() }
        require(token.isNotBlank()) { "Informe o token do SmartThings." }
        val entities = loadDevices(token)
        credentials.putSecret(tokenKey, token)
        loadedAt = android.os.SystemClock.elapsedRealtime()
        val cfg = loadOAuthConfig()
        mutable.value = SmartThingsClimateState(
            configured = true,
            entities = entities,
            authMode = SmartThingsAuthMode.LEGACY_PAT,
            savedClientId = cfg?.clientId.orEmpty(),
            savedRedirectUri = cfg?.redirectUri ?: SmartThingsOAuth.DEFAULT_REDIRECT_URI,
            hasSavedClientSecret = !cfg?.clientSecret.isNullOrBlank(),
        )
        version.update { it + 1 }
    }

    /**
     * Starts the OAuth 2.0 Authorization Code flow without erasing any existing legacy PAT
     * until the new OAuth connection is verified.
     */
    suspend fun beginOAuth(
        clientId: String,
        clientSecret: String,
        redirectUri: String,
    ): Result<String> = runCatching {
        val cleanId = clientId.trim()
        val existingConfig = loadOAuthConfig()
        val cleanSecret = clientSecret.trim().ifBlank {
            if (existingConfig?.clientId == cleanId) existingConfig.clientSecret else ""
        }
        require(cleanId.isNotBlank()) { "Informe o Client ID do app OAuth-In da SmartThings." }
        require(cleanSecret.isNotBlank()) { "Informe o Client Secret do app OAuth-In da SmartThings." }
        val cleanRedirect = SmartThingsOAuth.validateRedirectUri(redirectUri)
        val config = SmartThingsOAuthConfig(
            clientId = cleanId,
            clientSecret = cleanSecret,
            redirectUri = cleanRedirect,
        )
        val pkce = PkceHelper.generate()
        pendingOAuth = PendingSmartThingsOAuth(state = pkce.state, config = config)
        oauthManager.registerSession(
            state = pkce.state,
            session = PendingOAuthSession(
                provider = "smartthings",
                clientId = cleanId,
                codeVerifier = "",
                redirectUri = cleanRedirect,
            ),
        )
        SmartThingsOAuth.buildAuthorizeUrl(
            clientId = cleanId,
            redirectUri = cleanRedirect,
            state = pkce.state,
        )
    }

    /** Completes OAuth from a pasted callback URL, httpbin JSON response, or raw code. */
    suspend fun completeOAuth(rawCodeOrUrl: String): Result<Unit> = runCatching {
        val pending = pendingOAuth
            ?: error("Inicie primeiro o passo 1 (Abrir login Samsung).")
        val (code, returnedState) = SmartThingsOAuth.parseAuthorizationInput(rawCodeOrUrl).getOrThrow()
        if (!returnedState.isNullOrBlank() && returnedState != pending.state) {
            error("Parâmetro state não confere. Clique em 'Abrir login Samsung' e tente novamente.")
        }
        finishOAuthExchange(code, pending).getOrThrow()
    }

    /** Completes OAuth automatically when intercepted by Android deep link callback. */
    suspend fun completeOAuthCallback(code: String, state: String?): Result<Unit> = runCatching {
        val pending = pendingOAuth
            ?: error("Nenhuma sessão OAuth SmartThings pendente.")
        if (!state.isNullOrBlank() && state != pending.state) {
            error("Sessão OAuth SmartThings inválida.")
        }
        finishOAuthExchange(code, pending).getOrThrow()
    }

    private suspend fun finishOAuthExchange(
        code: String,
        pending: PendingSmartThingsOAuth,
    ): Result<Unit> = runCatching {
        val tokens = exchangeAuthorizationCode(pending.config, code).getOrThrow()
        // Valida os dispositivos ANTES de substituir ou remover o PAT legado.
        val entities = loadDevices(tokens.accessToken)
        saveOAuthConfig(pending.config)
        saveOAuthTokens(tokens)
        credentials.clearAll(tokenKey)
        pendingOAuth = null
        loadedAt = android.os.SystemClock.elapsedRealtime()
        mutable.value = SmartThingsClimateState(
            configured = true,
            entities = entities,
            authMode = SmartThingsAuthMode.OAUTH,
            tokenExpiresAtMs = tokens.expiresAtMs,
            lastRefreshedAtMs = tokens.lastRefreshedAtMs,
            refreshCount = tokens.refreshCount,
            needsReauth = false,
            savedClientId = pending.config.clientId,
            savedRedirectUri = pending.config.redirectUri,
            hasSavedClientSecret = true,
        )
        version.update { it + 1 }
    }.onFailure { error ->
        if (error is SmartThingsApiPlanException || error is SmartThingsPermanentAuthException) {
            mutable.update { it.copy(error = error.message) }
        }
    }

    /** Refreshes the OAuth access token proactively if close to expiring (called by WorkManager). */
    suspend fun refreshTokenIfDue(): Result<Unit> = runCatching {
        if (loadOAuthTokens() == null) return@runCatching
        tokenManager.getValidAccessToken(forceRefresh = false)
        syncAuthMetadata(SmartThingsAuthMode.OAUTH)
    }.onFailure { error ->
        currentCoroutineContext().ensureActive()
        applyErrorState(error)
    }

    /** Forces one refresh token rotation right now to verify OAuth auto-renewal end-to-end. */
    suspend fun forceRefreshToken(): Result<Unit> = runCatching {
        if (loadOAuthTokens() == null) {
            error("SmartThings não está autenticado via OAuth 2.0.")
        }
        tokenManager.getValidAccessToken(forceRefresh = true)
        syncAuthMetadata(SmartThingsAuthMode.OAUTH)
        refresh().getOrThrow()
    }.onFailure { error ->
        currentCoroutineContext().ensureActive()
        applyErrorState(error)
    }

    suspend fun disconnect() {
        pendingOAuth = null
        credentials.clearAll(
            tokenKey,
            CredentialKeys.SMARTTHINGS_OAUTH_CONFIG,
            CredentialKeys.SMARTTHINGS_OAUTH_TOKENS,
        )
        loadedAt = 0
        version.update { it + 1 }
        mutable.value = SmartThingsClimateState()
    }

    fun reloadFromStorage() {
        loadedAt = 0
        version.update { it + 1 }
    }

    suspend fun refresh(): Result<Unit> = mutex.withLock {
        val mode = resolveAuthMode()
        if (mode == SmartThingsAuthMode.NONE) {
            return@withLock Result.failure(IllegalStateException("Conecte o SmartThings."))
        }
        mutable.update { it.copy(configured = true, authMode = mode, loading = it.entities.isEmpty()) }
        runCatching {
            val entities = executeWithAuth(mode) { token -> loadDevices(token) }
            loadedAt = android.os.SystemClock.elapsedRealtime()
            val tokens = if (mode == SmartThingsAuthMode.OAUTH) loadOAuthTokens() else null
            val cfg = loadOAuthConfig()
            mutable.value = SmartThingsClimateState(
                configured = true,
                entities = entities,
                authMode = mode,
                tokenExpiresAtMs = tokens?.expiresAtMs,
                lastRefreshedAtMs = tokens?.lastRefreshedAtMs,
                refreshCount = tokens?.refreshCount ?: 0,
                needsReauth = false,
                savedClientId = cfg?.clientId.orEmpty(),
                savedRedirectUri = cfg?.redirectUri ?: SmartThingsOAuth.DEFAULT_REDIRECT_URI,
                hasSavedClientSecret = !cfg?.clientSecret.isNullOrBlank(),
            )
        }.onFailure { error ->
            currentCoroutineContext().ensureActive()
            applyErrorState(error)
        }
    }

    private suspend fun <T> executeWithAuth(
        mode: SmartThingsAuthMode,
        block: suspend (token: String) -> T,
    ): T {
        if (mode == SmartThingsAuthMode.LEGACY_PAT) {
            val pat = credentials.getSecret(tokenKey)
                ?: throw SmartThingsPermanentAuthException("not_configured", "Conecte o SmartThings.")
            return block(pat)
        }
        val firstToken = tokenManager.getValidAccessToken(forceRefresh = false)
        return try {
            block(firstToken)
        } catch (_: SmartThingsUnauthorizedException) {
            val rotatedToken = tokenManager.getValidAccessToken(
                forceRefresh = true,
                failedToken = firstToken,
            )
            block(rotatedToken)
        }
    }

    private suspend fun applyErrorState(error: Throwable) {
        val permanent = error is SmartThingsPermanentAuthException
        val cfg = loadOAuthConfig()
        val tokens = loadOAuthTokens()
        mutable.update {
            it.copy(
                loading = false,
                error = error.message ?: "Falha no SmartThings.",
                needsReauth = if (permanent) true else it.needsReauth,
                tokenExpiresAtMs = tokens?.expiresAtMs ?: it.tokenExpiresAtMs,
                lastRefreshedAtMs = tokens?.lastRefreshedAtMs ?: it.lastRefreshedAtMs,
                refreshCount = tokens?.refreshCount ?: it.refreshCount,
                savedClientId = cfg?.clientId ?: it.savedClientId,
                savedRedirectUri = cfg?.redirectUri ?: it.savedRedirectUri,
                hasSavedClientSecret = !cfg?.clientSecret.isNullOrBlank(),
            )
        }
    }

    private suspend fun syncAuthMetadata(mode: SmartThingsAuthMode) {
        val cfg = loadOAuthConfig()
        val tokens = if (mode == SmartThingsAuthMode.OAUTH) loadOAuthTokens() else null
        mutable.update {
            it.copy(
                configured = mode != SmartThingsAuthMode.NONE,
                authMode = mode,
                tokenExpiresAtMs = tokens?.expiresAtMs,
                lastRefreshedAtMs = tokens?.lastRefreshedAtMs,
                refreshCount = tokens?.refreshCount ?: 0,
                savedClientId = cfg?.clientId.orEmpty(),
                savedRedirectUri = cfg?.redirectUri ?: SmartThingsOAuth.DEFAULT_REDIRECT_URI,
                hasSavedClientSecret = !cfg?.clientSecret.isNullOrBlank(),
            )
        }
    }

    private suspend fun resolveAuthMode(): SmartThingsAuthMode = when {
        loadOAuthTokens() != null -> SmartThingsAuthMode.OAUTH
        !credentials.getSecret(tokenKey).isNullOrBlank() -> SmartThingsAuthMode.LEGACY_PAT
        else -> SmartThingsAuthMode.NONE
    }

    private suspend fun loadOAuthConfig(): SmartThingsOAuthConfig? {
        val raw = credentials.getSecret(CredentialKeys.SMARTTHINGS_OAUTH_CONFIG) ?: return null
        return runCatching { json.decodeFromString<SmartThingsOAuthConfig>(raw) }.getOrNull()
    }

    private suspend fun saveOAuthConfig(config: SmartThingsOAuthConfig) {
        credentials.putSecret(CredentialKeys.SMARTTHINGS_OAUTH_CONFIG, json.encodeToString(config))
    }

    private suspend fun loadOAuthTokens(): SmartThingsOAuthTokens? {
        val raw = credentials.getSecret(CredentialKeys.SMARTTHINGS_OAUTH_TOKENS) ?: return null
        return runCatching { json.decodeFromString<SmartThingsOAuthTokens>(raw) }.getOrNull()
    }

    private suspend fun saveOAuthTokens(tokens: SmartThingsOAuthTokens) {
        credentials.putSecret(CredentialKeys.SMARTTHINGS_OAUTH_TOKENS, json.encodeToString(tokens))
    }

    private suspend fun exchangeAuthorizationCode(
        config: SmartThingsOAuthConfig,
        code: String,
    ): Result<SmartThingsOAuthTokens> = runCatching {
        val response = http.submitForm(
            url = SmartThingsOAuth.TOKEN_URL,
            formParameters = Parameters.build {
                append("grant_type", "authorization_code")
                append("client_id", config.clientId)
                append("code", code)
                append("redirect_uri", config.redirectUri)
            },
        ) {
            header(HttpHeaders.Authorization, SmartThingsOAuth.basicAuthHeader(config.clientId, config.clientSecret))
        }
        SmartThingsOAuth.parseTokenResponse(
            status = response.status.value,
            body = response.bodyAsText(),
            json = json,
        ).getOrThrow()
    }.recoverCatching { err ->
        when (err) {
            is SmartThingsPermanentAuthException,
            is SmartThingsApiPlanException,
            is SmartThingsTransientAuthException,
            -> throw err
            is IOException -> throw SmartThingsTransientAuthException("Sem conexão com a SmartThings para autenticar.", err)
            else -> throw err
        }
    }

    private suspend fun exchangeRefreshToken(
        config: SmartThingsOAuthConfig,
        current: SmartThingsOAuthTokens,
    ): Result<SmartThingsOAuthTokens> = runCatching {
        val response = http.submitForm(
            url = SmartThingsOAuth.TOKEN_URL,
            formParameters = Parameters.build {
                append("grant_type", "refresh_token")
                append("client_id", config.clientId)
                append("refresh_token", current.refreshToken)
            },
        ) {
            header(HttpHeaders.Authorization, SmartThingsOAuth.basicAuthHeader(config.clientId, config.clientSecret))
        }
        SmartThingsOAuth.parseTokenResponse(
            status = response.status.value,
            body = response.bodyAsText(),
            previousRefreshToken = current.refreshToken,
            previousRefreshCount = current.refreshCount,
            json = json,
        ).getOrThrow()
    }.recoverCatching { err ->
        when (err) {
            is SmartThingsPermanentAuthException,
            is SmartThingsApiPlanException,
            is SmartThingsTransientAuthException,
            -> throw err
            is IOException -> throw SmartThingsTransientAuthException(
                "Sem conexão com a SmartThings para renovar o token. Mantendo sessão salva.",
                err,
            )
            else -> throw err
        }
    }

    private suspend fun get(path: String, token: String): JsonObject {
        val response = http.get(BASE + path) { bearerAuth(token) }
        val body = response.bodyAsText()
        checkStatus(response.status.value, body)
        return json.parseToJsonElement(body).jsonObject
    }

    private fun checkStatus(status: Int, body: String) {
        if (status !in 200..299) {
            throw SmartThingsOAuth.classifyApiError(status, body)
        }
    }

    private suspend fun loadDevices(token: String): List<HomeEntity> {
        val known = mutable.value.entities.associateBy { it.id }
        val devices = mutableListOf<JsonObject>()
        var page = "/devices"
        val visited = mutableSetOf<String>()
        while (visited.add(page)) {
            val result = get(page, token)
            result["items"]?.jsonArray?.mapNotNullTo(devices) { it as? JsonObject }
            val next = result["_links"]?.jsonObject?.get("next")?.jsonObject?.get("href")?.jsonPrimitive?.contentOrNull
            if (next.isNullOrBlank()) break
            val uri = java.net.URI(next)
            if (uri.host != null && uri.host != "api.smartthings.com") break
            val path = uri.rawPath.orEmpty().removePrefix("/v1")
            if (!path.startsWith("/devices")) break
            page = path + (uri.rawQuery?.let { "?$it" } ?: "")
        }
        return coroutineScope {
            val permits = kotlinx.coroutines.sync.Semaphore(4)
            devices.filter { device ->
                val caps = device["components"]?.jsonArray.orEmpty().flatMap { component ->
                    component.jsonObject["capabilities"]?.jsonArray.orEmpty().mapNotNull {
                        it.jsonObject["id"]?.jsonPrimitive?.contentOrNull
                    }
                }
                caps.any { it in setOf("airConditionerMode", "airConditionerFanMode", "thermostatCoolingSetpoint") }
            }.map { device ->
                async {
                    permits.acquire()
                    try {
                        val id = device["deviceId"]?.jsonPrimitive?.contentOrNull ?: return@async null
                        if (!id.matches(smartThingsDeviceIdRegex)) return@async null
                        val entityId = "climate.smartthings_" + id.lowercase().replace('-', '_')
                        val answer = runCatching { get("/devices/$id/status", token) }
                        currentCoroutineContext().ensureActive()
                        // Uma falha passageira mantém o último estado em vez de marcar como indisponível.
                        val problem = answer.exceptionOrNull()
                        if (problem is SmartThingsUnauthorizedException || problem is SmartThingsApiPlanException) {
                            throw problem
                        }
                        if (problem is SmartThingsBusyException || problem is IOException) {
                            known[entityId]?.let { return@async it }
                        }
                        val status = answer.getOrNull()
                        val main = status?.get("components")?.jsonObject?.get("main")?.jsonObject
                        fun value(cap: String, attr: String): JsonPrimitive? =
                            (main?.get(cap) as? JsonObject)?.get(attr)?.let { it as? JsonObject }
                                ?.get("value") as? JsonPrimitive
                        fun arrayValue(cap: String, attr: String): List<String> =
                            ((main?.get(cap) as? JsonObject)?.get(attr)?.let { it as? JsonObject }
                                ?.get("value") as? JsonArray)?.mapNotNull {
                                (it as? JsonPrimitive)?.contentOrNull?.takeIf(String::isNotBlank)
                            }.orEmpty()
                        fun normalizeMode(raw: String): String = if (raw == "wind") "fan_only" else raw
                        val power = value("switch", "switch")?.contentOrNull
                        val mode = value("airConditionerMode", "airConditionerMode")?.contentOrNull?.let(::normalizeMode)
                        val supportedModes = arrayValue("airConditionerMode", "supportedAcModes")
                            .map(::normalizeMode)
                            .let { list -> if (list.isEmpty()) list else (listOf("off") + list).distinct() }
                        val fanMode = value("airConditionerFanMode", "fanMode")?.contentOrNull
                        val supportedFanModes = arrayValue("airConditionerFanMode", "supportedAcFanModes")
                        val swingMode = value("fanOscillationMode", "fanOscillationMode")?.contentOrNull
                        val supportedSwingModes = arrayValue("fanOscillationMode", "supportedFanOscillationModes")
                        val setpoint = value("thermostatCoolingSetpoint", "coolingSetpoint")?.floatOrNull
                            ?: value("thermostatSetpoint", "thermostatSetpoint")?.floatOrNull
                        val name = device["label"]?.jsonPrimitive?.contentOrNull
                            ?: device["name"]?.jsonPrimitive?.contentOrNull ?: id
                        HomeEntity(
                            entityId,
                            if (status == null) "unavailable" else if (power == "off" || mode == "off") "off" else mode ?: "cool",
                            buildJsonObject {
                                put("friendly_name", name)
                                put("smartthings_id", id)
                                if (setpoint != null) put("temperature", setpoint)
                                value("temperatureMeasurement", "temperature")?.floatOrNull?.let { put("current_temperature", it) }
                                if (supportedModes.isNotEmpty()) {
                                    put("hvac_modes", buildJsonArray { supportedModes.forEach { add(JsonPrimitive(it)) } })
                                }
                                if (!fanMode.isNullOrBlank()) put("fan_mode", fanMode)
                                if (supportedFanModes.isNotEmpty()) {
                                    put("fan_modes", buildJsonArray { supportedFanModes.forEach { add(JsonPrimitive(it)) } })
                                }
                                if (!swingMode.isNullOrBlank()) put("swing_mode", swingMode)
                                if (supportedSwingModes.isNotEmpty()) {
                                    put("swing_modes", buildJsonArray { supportedSwingModes.forEach { add(JsonPrimitive(it)) } })
                                }
                            },
                        )
                    } finally { permits.release() }
                }
            }.awaitAll().filterNotNull()
        }
    }

    suspend fun command(entity: HomeEntity, service: String, extra: JsonObject): Result<Unit> = runCatching {
        val mode = resolveAuthMode()
        if (mode == SmartThingsAuthMode.NONE) error("Conecte o SmartThings.")
        val id = entity.attributes["smartthings_id"]?.jsonPrimitive?.contentOrNull ?: error("Aparelho não encontrado.")
        require(id.matches(smartThingsDeviceIdRegex))
        var expectedOn: Boolean? = null
        val commands = buildJsonArray {
            fun addCommand(capability: String, command: String, args: JsonArray = JsonArray(emptyList())) {
                add(buildJsonObject {
                    put("component", "main")
                    put("capability", capability)
                    put("command", command)
                    put("arguments", args)
                })
            }
            when (service) {
                "turn_on" -> {
                    expectedOn = true
                    addCommand("switch", "on")
                }
                "turn_off" -> {
                    expectedOn = false
                    addCommand("switch", "off")
                }
                "set_temperature" -> {
                    val temp = extra["temperature"]?.jsonPrimitive?.floatOrNull ?: error("Temperatura inválida.")
                    require(temp in 10f..35f)
                    addCommand("thermostatCoolingSetpoint", "setCoolingSetpoint", buildJsonArray { add(JsonPrimitive(temp)) })
                }
                "set_hvac_mode" -> {
                    val hvacMode = extra["hvac_mode"]?.jsonPrimitive?.contentOrNull ?: error("Modo inválido.")
                    if (hvacMode == "off") {
                        expectedOn = false
                        addCommand("switch", "off")
                    } else {
                        expectedOn = true
                        if (!entity.climateOn) addCommand("switch", "on")
                        val stMode = if (hvacMode == "fan_only") "wind" else hvacMode
                        addCommand("airConditionerMode", "setAirConditionerMode", buildJsonArray { add(JsonPrimitive(stMode)) })
                    }
                }
                "set_fan_mode" -> {
                    val fanMode = extra["fan_mode"]?.jsonPrimitive?.contentOrNull ?: error("Ventilação inválida.")
                    addCommand("airConditionerFanMode", "setFanMode", buildJsonArray { add(JsonPrimitive(fanMode)) })
                }
                "set_swing_mode" -> {
                    val swingMode = extra["swing_mode"]?.jsonPrimitive?.contentOrNull ?: error("Oscilação inválida.")
                    addCommand("fanOscillationMode", "setFanOscillationMode", buildJsonArray { add(JsonPrimitive(swingMode)) })
                }
                else -> error("Comando SmartThings não suportado.")
            }
        }
        val payload = buildJsonObject { put("commands", commands) }.toString()
        executeWithAuth(mode) { token ->
            val response = http.post(BASE + "/devices/$id/commands") {
                bearerAuth(token)
                contentType(ContentType.Application.Json)
                setBody(payload)
            }
            checkStatus(response.status.value, response.bodyAsText())
        }
        delay(800)
        // O comando já foi aceito. Uma falha só na releitura aparece no estado da conexão.
        refresh()
        // A nuvem pode demorar a refletir o liga/desliga. Confere mais uma vez antes da próxima consulta.
        if (expectedOn != null) {
            val on = mutable.value.entities.firstOrNull { it.id == entity.id }?.climateOn
            if (on != expectedOn) { delay(3_000); refresh() }
        }
        Unit
    }.onFailure { error ->
        if (error is SmartThingsPermanentAuthException || error is SmartThingsApiPlanException) {
            applyErrorState(error)
        }
    }

    companion object { private const val BASE = "https://api.smartthings.com/v1" }
}
