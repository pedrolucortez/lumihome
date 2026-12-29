package com.personalcontrol.center.feature.lumihome

import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import kotlinx.serialization.json.longOrNull
import java.net.URI
import java.net.URLDecoder
import java.net.URLEncoder
import java.util.Base64

enum class SmartThingsAuthMode { NONE, OAUTH, LEGACY_PAT }

@Serializable
data class SmartThingsOAuthConfig(
    val clientId: String,
    val clientSecret: String,
    val redirectUri: String = SmartThingsOAuth.DEFAULT_REDIRECT_URI,
)

@Serializable
data class SmartThingsOAuthTokens(
    val accessToken: String,
    val refreshToken: String,
    val expiresAtMs: Long,
    val lastRefreshedAtMs: Long,
    val refreshCount: Int = 0,
    val scope: String = SmartThingsOAuth.DEFAULT_SCOPES,
)

class SmartThingsPermanentAuthException(
    val errorCode: String?,
    message: String,
) : IllegalStateException(message)

class SmartThingsApiPlanException(
    val status: Int,
    message: String,
) : IllegalStateException(message)

class SmartThingsTransientAuthException(
    message: String,
    cause: Throwable? = null,
) : IllegalStateException(message, cause)

class SmartThingsUnauthorizedException(
    message: String = "Token SmartThings expirado ou inválido.",
) : IllegalStateException(message)

class SmartThingsBusyException :
    IllegalStateException("O SmartThings recebeu consultas demais. Aguarde um minuto; não é preciso trocar o token.")

object SmartThingsOAuth {
    const val AUTHORIZE_URL = "https://api.smartthings.com/oauth/authorize"
    const val TOKEN_URL = "https://api.smartthings.com/oauth/token"
    const val DEFAULT_SCOPES = "r:devices:* x:devices:*"
    const val DEFAULT_REDIRECT_URI = "https://httpbin.org/get"
    const val DEEP_LINK_REDIRECT_URI = "personalcontrol://callback/smartthings"
    const val REFRESH_MARGIN_MS = 60L * 60L * 1000L // 1h antes de expirar
    private const val DEFAULT_EXPIRES_IN_SECONDS = 86_400L

    private val permanentOAuthErrors = setOf(
        "invalid_grant",
        "invalid_client",
        "unauthorized_client",
        "access_denied",
    )

    private val planKeywords = listOf(
        "plan",
        "quota",
        "subscription",
        "developer",
        "country",
        "billing",
        "tier",
        "payment",
    )

    fun validateRedirectUri(raw: String): String {
        val clean = raw.trim().ifBlank { DEFAULT_REDIRECT_URI }
        if (clean == DEEP_LINK_REDIRECT_URI) return clean
        val uri = runCatching { URI(clean) }.getOrNull()
            ?: throw IllegalArgumentException("Redirect URI inválida.")
        val scheme = uri.scheme?.lowercase().orEmpty()
        val host = uri.host?.lowercase().orEmpty()
        val isHttps = scheme == "https" && host.isNotBlank()
        val isLocalHttp = scheme == "http" && (host == "localhost" || host == "127.0.0.1")
        require(isHttps || isLocalHttp) {
            "Use uma Redirect URI HTTPS, http://localhost ou $DEEP_LINK_REDIRECT_URI."
        }
        return clean
    }

    fun buildAuthorizeUrl(
        clientId: String,
        redirectUri: String,
        state: String,
        scope: String = DEFAULT_SCOPES,
    ): String {
        val enc = { value: String -> URLEncoder.encode(value, Charsets.UTF_8.name()) }
        return "$AUTHORIZE_URL" +
            "?client_id=${enc(clientId.trim())}" +
            "&response_type=code" +
            "&redirect_uri=${enc(validateRedirectUri(redirectUri))}" +
            "&scope=${enc(scope.trim())}" +
            "&state=${enc(state)}"
    }

    fun basicAuthHeader(clientId: String, clientSecret: String): String {
        val raw = "${clientId.trim()}:${clientSecret.trim()}"
        val encoded = Base64.getEncoder().encodeToString(raw.toByteArray(Charsets.UTF_8))
        return "Basic $encoded"
    }

    fun needsProactiveRefresh(tokens: SmartThingsOAuthTokens, nowMs: Long): Boolean {
        val ttl = (tokens.expiresAtMs - tokens.lastRefreshedAtMs).coerceAtLeast(0L)
        val margin = minOf(REFRESH_MARGIN_MS, maxOf(30_000L, ttl / 4L))
        return nowMs >= tokens.expiresAtMs - margin
    }

    fun parseAuthorizationInput(raw: String): Result<Pair<String, String?>> = runCatching {
        val trimmed = raw.trim()
        require(trimmed.isNotBlank()) { "Cole a URL de retorno ou o código (code) retornado pelo login Samsung." }

        if (trimmed.startsWith("{")) {
            val obj = runCatching { Json.parseToJsonElement(trimmed).jsonObject }.getOrNull()
                ?: error("JSON inválido. Cole a URL completa ou apenas o código (code).")
            val args = obj["args"] as? JsonObject
            val err = (args?.get("error") ?: obj["error"])?.jsonPrimitive?.contentOrNull
            if (!err.isNullOrBlank()) {
                val desc = (args?.get("error_description") ?: obj["error_description"])?.jsonPrimitive?.contentOrNull
                error("Autorização SmartThings recusada ($err)${desc?.let { ": $it" } ?: "."}")
            }
            val code = (args?.get("code") ?: obj["code"])?.jsonPrimitive?.contentOrNull?.trim()
                ?: error("Campo 'code' não encontrado no JSON colado.")
            val state = (args?.get("state") ?: obj["state"])?.jsonPrimitive?.contentOrNull?.trim()
            return@runCatching code to state
        }

        if (trimmed.contains("://") || trimmed.contains("?")) {
            val queryPart = if (trimmed.contains("?")) {
                trimmed.substringAfter("?").substringBefore("#")
            } else {
                trimmed.substringAfter("#", "")
            }
            val params = parseQueryParams(queryPart)
            val err = params["error"]
            if (!err.isNullOrBlank()) {
                val desc = params["error_description"]
                error("Autorização SmartThings recusada ($err)${desc?.let { ": $it" } ?: "."}")
            }
            val code = params["code"]?.trim()
                ?: error("Parâmetro 'code' não encontrado na URL de retorno.")
            val state = params["state"]?.trim()?.takeIf { it.isNotBlank() }
            return@runCatching code to state
        }

        require(!trimmed.any(Char::isWhitespace)) {
            "Código inválido. Cole a URL completa de retorno ou somente o código (code) sem espaços."
        }
        trimmed to null
    }

    fun parseTokenResponse(
        status: Int,
        body: String,
        previousRefreshToken: String? = null,
        previousRefreshCount: Int = 0,
        nowMs: Long = System.currentTimeMillis(),
        json: Json = Json { ignoreUnknownKeys = true },
    ): Result<SmartThingsOAuthTokens> {
        val obj = runCatching { json.parseToJsonElement(body).jsonObject }.getOrNull()
        if (status in 200..299) {
            val accessToken = obj?.get("access_token")?.jsonPrimitive?.contentOrNull?.trim()
            if (accessToken.isNullOrBlank()) {
                return Result.failure(SmartThingsTransientAuthException("Resposta OAuth sem access_token."))
            }
            val refreshToken = obj["refresh_token"]?.jsonPrimitive?.contentOrNull?.trim()
                ?.takeIf { it.isNotBlank() }
                ?: previousRefreshToken
                ?: return Result.failure(
                    SmartThingsPermanentAuthException(
                        errorCode = "missing_refresh_token",
                        message = "SmartThings não retornou refresh_token. Verifique os escopos e tente reconectar.",
                    ),
                )
            val expiresInSeconds = obj["expires_in"]?.jsonPrimitive?.longOrNull?.takeIf { it > 0 }
                ?: DEFAULT_EXPIRES_IN_SECONDS
            val scope = obj["scope"]?.jsonPrimitive?.contentOrNull?.trim()?.takeIf { it.isNotBlank() }
                ?: DEFAULT_SCOPES
            return Result.success(
                SmartThingsOAuthTokens(
                    accessToken = accessToken,
                    refreshToken = refreshToken,
                    expiresAtMs = nowMs + expiresInSeconds * 1000L,
                    lastRefreshedAtMs = nowMs,
                    refreshCount = if (previousRefreshToken != null) previousRefreshCount + 1 else 0,
                    scope = scope,
                ),
            )
        }

        val errCode = obj?.get("error")?.jsonPrimitive?.contentOrNull?.trim()
        val errDesc = (obj?.get("error_description") ?: obj?.get("message"))?.jsonPrimitive?.contentOrNull?.trim()
        val snippet = sanitizeMessage(errDesc ?: body.take(180))
        val lowerCombined = "$errCode $snippet".lowercase()

        if (status == 402 || (status == 403 && containsPlanKeyword(lowerCombined)) || containsPlanKeyword(lowerCombined)) {
            return Result.failure(
                SmartThingsApiPlanException(
                    status = status,
                    message = "Bloqueio de plano/quota da API SmartThings (HTTP $status): $snippet",
                ),
            )
        }
        if (status == 429 || status >= 500) {
            return Result.failure(
                SmartThingsTransientAuthException("Falha temporária ao renovar token SmartThings (HTTP $status): $snippet"),
            )
        }
        if (errCode in permanentOAuthErrors || status == 400 || status == 401) {
            val detail = when (errCode) {
                "invalid_grant" -> "Sessão SmartThings expirada ou refresh token revogado. Faça login novamente."
                "invalid_client", "unauthorized_client" -> "Client ID ou Client Secret inválidos no app OAuth-In da SmartThings."
                "access_denied" -> "Autorização recusada na conta Samsung."
                else -> "Falha de autenticação SmartThings (HTTP $status${errCode?.let { " · $it" } ?: ""}): $snippet"
            }
            return Result.failure(SmartThingsPermanentAuthException(errCode, detail))
        }
        return Result.failure(
            SmartThingsTransientAuthException("Erro inesperado no OAuth SmartThings (HTTP $status): $snippet"),
        )
    }

    fun classifyApiError(status: Int, body: String): Exception {
        val snippet = sanitizeMessage(body.take(180))
        val lower = snippet.lowercase()
        return when {
            status == 401 -> SmartThingsUnauthorizedException()
            status == 429 -> SmartThingsBusyException()
            status == 402 || (status == 403 && containsPlanKeyword(lower)) ->
                SmartThingsApiPlanException(
                    status = status,
                    message = "SmartThings exige plano/quota de API (HTTP $status): $snippet",
                )
            status == 403 -> IllegalStateException("O token não tem permissão para estes dispositivos (HTTP 403).")
            else -> IllegalStateException("SmartThings: HTTP $status.")
        }
    }

    private fun containsPlanKeyword(lower: String): Boolean =
        planKeywords.any { lower.contains(it) }

    private fun parseQueryParams(query: String): Map<String, String> =
        query.split("&").mapNotNull { pair ->
            if (pair.isBlank()) return@mapNotNull null
            val key = URLDecoder.decode(pair.substringBefore("="), Charsets.UTF_8.name())
            val value = if (pair.contains("=")) {
                URLDecoder.decode(pair.substringAfter("="), Charsets.UTF_8.name())
            } else ""
            key to value
        }.toMap()

    private fun sanitizeMessage(raw: String): String =
        raw.replace(Regex("[\\r\\n]+"), " ")
            .replace(Regex("(?i)(access_token|refresh_token|client_secret|authorization)[\"=:\\s]+[^\\s&,}\"]+"), "$1=[oculto]")
            .trim()
            .ifBlank { "sem detalhes" }
}

/**
 * Coordinates single-flight OAuth 2.0 refresh token rotation so concurrent requests
 * never spend the single-use SmartThings refresh_token twice.
 */
class SmartThingsTokenManager(
    private val loadConfig: suspend () -> SmartThingsOAuthConfig?,
    private val loadTokens: suspend () -> SmartThingsOAuthTokens?,
    private val saveTokens: suspend (SmartThingsOAuthTokens) -> Unit,
    private val exchangeRefresh: suspend (SmartThingsOAuthConfig, SmartThingsOAuthTokens) -> Result<SmartThingsOAuthTokens>,
    private val nowMs: () -> Long = { System.currentTimeMillis() },
) {
    private val refreshMutex = Mutex()

    suspend fun getValidAccessToken(
        forceRefresh: Boolean = false,
        failedToken: String? = null,
    ): String {
        if (!forceRefresh) {
            val cached = loadTokens()
            if (cached != null && !SmartThingsOAuth.needsProactiveRefresh(cached, nowMs())) {
                return cached.accessToken
            }
        }

        return refreshMutex.withLock {
            val current = loadTokens()
                ?: throw SmartThingsPermanentAuthException(
                    errorCode = "not_configured",
                    message = "OAuth SmartThings não configurado. Faça login pela conta Samsung.",
                )
            val now = nowMs()
            val rotatedByAnotherCaller = failedToken != null &&
                current.accessToken != failedToken &&
                !SmartThingsOAuth.needsProactiveRefresh(current, now)
            if (rotatedByAnotherCaller || (!forceRefresh && !SmartThingsOAuth.needsProactiveRefresh(current, now))) {
                return@withLock current.accessToken
            }

            val config = loadConfig()
                ?: throw SmartThingsPermanentAuthException(
                    errorCode = "missing_config",
                    message = "Configuração OAuth SmartThings ausente (Client ID / Client Secret).",
                )
            val refreshed = exchangeRefresh(config, current).getOrElse { throw it }
            saveTokens(refreshed)
            refreshed.accessToken
        }
    }
}
