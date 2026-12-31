package com.personalcontrol.center.integrations.gate

import android.util.Log
import com.personalcontrol.center.BuildConfig
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import java.util.Locale
import java.util.concurrent.TimeUnit
import javax.inject.Inject
import javax.inject.Singleton

/** Pure JVM helpers for Gate API request construction (unit-testable). */
object GateRequestConfig {
    private val ALLOWED_METHODS = setOf("GET", "POST", "PUT")

    fun formatAuthHeaderValue(token: String, prefix: String): String? {
        val cleanToken = token.trim()
        if (cleanToken.isEmpty()) return null
        val cleanPrefix = prefix.trim()
        return if (cleanPrefix.isNotEmpty()) "$cleanPrefix $cleanToken" else cleanToken
    }

    fun normalizeMethod(raw: String): String {
        val upper = raw.trim().uppercase(Locale.ROOT)
        return if (upper in ALLOWED_METHODS) upper else "POST"
    }
}

/**
 * Calls the gate-opening HTTP endpoint configured via `GATE_API_*` in `.env`.
 * Never logs tokens or Authorization headers.
 */
@Singleton
class GateApiClient @Inject constructor() {
    private val client: OkHttpClient by lazy {
        OkHttpClient.Builder()
            .connectTimeout(15, TimeUnit.SECONDS)
            .readTimeout(15, TimeUnit.SECONDS)
            .writeTimeout(15, TimeUnit.SECONDS)
            .build()
    }

    val isConfigured: Boolean
        get() = BuildConfig.GATE_API_URL.isNotBlank()

    suspend fun openGate(): Result<String> = withContext(Dispatchers.IO) {
        val url = BuildConfig.GATE_API_URL.trim()
        if (url.isEmpty()) {
            return@withContext Result.failure(IllegalStateException("API do portão não configurada no .env"))
        }
        val method = GateRequestConfig.normalizeMethod(BuildConfig.GATE_API_METHOD)
        val authHeaderName = BuildConfig.GATE_API_AUTH_HEADER.trim().ifEmpty { "Authorization" }
        val authHeaderValue = GateRequestConfig.formatAuthHeaderValue(
            token = BuildConfig.GATE_API_TOKEN,
            prefix = BuildConfig.GATE_API_AUTH_PREFIX,
        )
        val rawBody = BuildConfig.GATE_API_BODY.trim()

        runCatching {
            val requestBuilder = Request.Builder().url(url)
            if (authHeaderValue != null) {
                requestBuilder.header(authHeaderName, authHeaderValue)
            }
            when (method) {
                "GET" -> requestBuilder.get()
                else -> {
                    val body = if (rawBody.isNotEmpty()) {
                        rawBody.toRequestBody(JSON_MEDIA_TYPE)
                    } else {
                        ByteArray(0).toRequestBody(null)
                    }
                    requestBuilder.method(method, body)
                }
            }
            client.newCall(requestBuilder.build()).execute().use { response ->
                Log.i(TAG, "openGate HTTP ${response.code}")
                if (response.isSuccessful) {
                    "Portão acionado"
                } else {
                    error("Falha ao abrir portão (HTTP ${response.code})")
                }
            }
        }
    }

    companion object {
        private const val TAG = "GateApiClient"
        private val JSON_MEDIA_TYPE = "application/json; charset=utf-8".toMediaType()
    }
}
