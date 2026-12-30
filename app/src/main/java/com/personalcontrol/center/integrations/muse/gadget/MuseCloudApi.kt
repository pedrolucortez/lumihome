package com.personalcontrol.center.integrations.muse.gadget

import android.os.Build
import android.util.Log
import io.ktor.client.HttpClient
import io.ktor.client.engine.okhttp.OkHttp
import io.ktor.client.request.get
import io.ktor.client.request.header
import io.ktor.client.request.post
import io.ktor.client.request.setBody
import io.ktor.client.statement.bodyAsText
import io.ktor.http.ContentType
import io.ktor.http.HttpHeaders
import io.ktor.http.contentType
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.booleanOrNull
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.put
import java.util.concurrent.TimeUnit
import javax.inject.Inject
import javax.inject.Singleton

data class MuseVm(
    val vmUrl: String,
    val vmAuthToken: String,
    val vmName: String,
    val vmId: String,
    val isDefault: Boolean,
) {
    fun sessionId(): String {
        if (vmId.isNotEmpty()) return vmId
        val afterScheme = vmUrl.substringAfter("://", "")
        val label = afterScheme.substringBefore('.').substringBefore('/')
        return if (label.isNotEmpty() && VM_LABEL_REGEX.matches(label)) label else ""
    }

    companion object {
        private val VM_LABEL_REGEX = Regex("^[A-Za-z0-9-]+$")
    }
}

data class VmFetchResult(
    val vms: List<MuseVm>,
    val status: Int?,
    val errorDetail: String? = null,
)

data class RefreshedTokens(
    val accessToken: String,
    val refreshToken: String,
)

data class TokenRefreshResult(
    val tokens: RefreshedTokens?,
    val status: Int?,
    val errorDetail: String? = null,
) {
    fun mayHaveRotated(): Boolean {
        val code = status ?: return false
        if (code in 300..499 || code == 503) return false
        return code == NO_ANSWER || code >= 500
    }

    companion object {
        const val NO_ANSWER = 0
    }
}

/**
 * Muse Device REST API client matching meta/muse-gadget-sdk `muse_api.py`.
 * Never follows cross-origin redirects with bearer tokens.
 */
@Singleton
class MuseCloudApi @Inject constructor(
    private val json: Json,
) {
    private val client: HttpClient by lazy {
        HttpClient(OkHttp) {
            followRedirects = false
            engine {
                config {
                    connectTimeout(15, TimeUnit.SECONDS)
                    readTimeout(15, TimeUnit.SECONDS)
                    writeTimeout(15, TimeUnit.SECONDS)
                    followRedirects(false)
                    followSslRedirects(false)
                }
            }
        }
    }

    fun userAgent(): String = "musegadget/1.0.0 (Android ${Build.VERSION.RELEASE}; ${Build.MODEL}) LumiHomePanel"

    suspend fun fetchVms(accessToken: String, apiRoot: String = MuseServerHosts.DEFAULT_API_BASE): VmFetchResult =
        withContext(Dispatchers.IO) {
            val safeRoot = MuseServerHosts.resolveApiRoot(apiRoot)
            val response = try {
                client.get("$safeRoot/fetch_vms") {
                    header(HttpHeaders.Authorization, "Bearer $accessToken")
                    header("X-API-Version", "1.0.0")
                    header(HttpHeaders.UserAgent, userAgent())
                }
            } catch (_: Exception) {
                return@withContext VmFetchResult(emptyList(), null)
            }
            val code = response.status.value
            if (code !in 200..299) {
                val body = runCatching { response.bodyAsText() }.getOrDefault("")
                val detail = extractSafeErrorDetail(body)
                Log.w(TAG, "fetchVms HTTP $code${detail?.let { ": $it" }.orEmpty()}")
                return@withContext VmFetchResult(emptyList(), code, detail)
            }

            val root = runCatching { json.parseToJsonElement(response.bodyAsText()) as? JsonObject }.getOrNull()
                ?: return@withContext VmFetchResult(emptyList(), code)
            if (root.stringOrEmpty("error_title").isNotEmpty() || root.stringOrEmpty("backend_error_code").isNotEmpty()) {
                return@withContext VmFetchResult(emptyList(), code)
            }
            val list = root["vm_list"] as? JsonArray ?: return@withContext VmFetchResult(emptyList(), code)
            val vms = list.mapNotNull { el ->
                val obj = el as? JsonObject ?: return@mapNotNull null
                val vmUrl = obj.stringOrEmpty("vm_ws_url").ifEmpty { obj.stringOrEmpty("vm_url") }
                val vmToken = obj.stringOrEmpty("vm_auth_token")
                if (vmUrl.isEmpty() || vmToken.isEmpty()) return@mapNotNull null
                MuseVm(
                    vmUrl = vmUrl,
                    vmAuthToken = vmToken,
                    vmName = obj.stringOrEmpty("vm_name"),
                    vmId = obj.stringOrEmpty("vm_id"),
                    isDefault = (obj["default"] as? JsonPrimitive)?.booleanOrNull == true,
                )
            }
            VmFetchResult(vms, code)
        }

    suspend fun wakeVm(
        accessToken: String,
        vmId: String,
        apiRoot: String = MuseServerHosts.DEFAULT_API_BASE,
    ): Int? = withContext(Dispatchers.IO) {
        val safeRoot = MuseServerHosts.resolveApiRoot(apiRoot)
        runCatching {
            val response = client.post("$safeRoot/vm/wake") {
                header(HttpHeaders.Authorization, "Bearer $accessToken")
                header("X-API-Version", "1.0.0")
                header(HttpHeaders.UserAgent, userAgent())
                contentType(ContentType.Application.Json)
                setBody(buildJsonObject { put("vm_id", vmId) }.toString())
            }
            response.status.value
        }.getOrNull()
    }

    suspend fun refreshDeviceToken(
        refreshToken: String,
        deviceId: String,
        apiRoot: String = MuseServerHosts.DEFAULT_API_BASE,
        sdkToken: String? = null,
    ): TokenRefreshResult = withContext(Dispatchers.IO) {
        val safeRoot = MuseServerHosts.resolveApiRoot(apiRoot)
        val rawRefresh = normalizeRefreshToken(refreshToken)
        if (rawRefresh.isEmpty()) {
            Log.w(TAG, "refreshDeviceToken skipped: empty refresh token (deviceId=$deviceId)")
            return@withContext TokenRefreshResult(null, 401, "empty_refresh_token")
        }
        val body = buildJsonObject {
            put("device_id", deviceId)
            if (!sdkToken.isNullOrBlank()) put("sdk_token", sdkToken.trim())
        }.toString()

        val response = try {
            client.post("$safeRoot/device_token/refresh") {
                header(HttpHeaders.Authorization, "Bearer $REFRESH_PREFIX$rawRefresh")
                header("X-API-Version", "1.0.0")
                header(HttpHeaders.UserAgent, userAgent())
                contentType(ContentType.Application.Json)
                setBody(body)
            }
        } catch (_: Exception) {
            return@withContext TokenRefreshResult(null, null)
        }
        val code = response.status.value
        if (code !in 200..299) {
            val rawBody = runCatching { response.bodyAsText() }.getOrDefault("")
            val detail = extractSafeErrorDetail(rawBody)
            Log.w(
                TAG,
                "refreshDeviceToken HTTP $code (deviceId=$deviceId, sdkToken=${!sdkToken.isNullOrBlank()})${detail?.let { ": $it" }.orEmpty()}",
            )
            return@withContext TokenRefreshResult(null, code, detail)
        }

        val parsed = runCatching { json.parseToJsonElement(response.bodyAsText()) as? JsonObject }.getOrNull()
            ?: return@withContext TokenRefreshResult(null, TokenRefreshResult.NO_ANSWER)
        val payload = (parsed["payload"] as? JsonObject) ?: parsed
        val newAccess = payload.stringOrEmpty("access_token")
        val newRefresh = payload.stringOrEmpty("refresh_token")
        if (newAccess.isEmpty() || newRefresh.isEmpty() || newAccess == newRefresh) {
            Log.w(TAG, "refreshDeviceToken returned invalid or identical token pair")
            return@withContext TokenRefreshResult(null, TokenRefreshResult.NO_ANSWER, "invalid_token_pair")
        }
        TokenRefreshResult(RefreshedTokens(newAccess, newRefresh), 200)
    }

    private fun JsonObject.stringOrEmpty(key: String): String =
        (this[key] as? JsonPrimitive)?.contentOrNull.orEmpty()

    internal companion object {
        private const val TAG = "MuseCloudApi"
        private const val REFRESH_PREFIX = "hatch_refresh:"
        private const val MAX_ERROR_DETAIL_CHARS = 160
        private val errorJson = Json { ignoreUnknownKeys = true; isLenient = true }
        private val whitespaceRegex = Regex("\\s+")
        private val errorKeys = listOf("error_title", "backend_error_code", "error", "detail", "message")

        internal fun normalizeRefreshToken(refreshToken: String): String {
            var raw = refreshToken.trim()
            while (raw.startsWith(REFRESH_PREFIX)) {
                raw = raw.removePrefix(REFRESH_PREFIX)
            }
            return raw.trim()
        }

        internal fun extractSafeErrorDetail(rawBody: String): String? {
            val trimmed = rawBody.trim()
            if (trimmed.isEmpty()) return null
            val obj = runCatching { errorJson.parseToJsonElement(trimmed) as? JsonObject }.getOrNull()
            val candidate = if (obj != null) {
                errorKeys.mapNotNull { key ->
                    val primitive = obj[key] as? JsonPrimitive ?: return@mapNotNull null
                    val value = primitive.contentOrNull?.trim().orEmpty()
                    value.takeIf { it.isNotEmpty() }
                }.distinct().joinToString(" · ")
            } else {
                trimmed
            }
            val singleLine = candidate.replace(whitespaceRegex, " ").trim()
            if (singleLine.isEmpty()) return null
            return if (singleLine.length > MAX_ERROR_DETAIL_CHARS) {
                singleLine.take(MAX_ERROR_DETAIL_CHARS).trimEnd() + "…"
            } else {
                singleLine
            }
        }
    }
}
