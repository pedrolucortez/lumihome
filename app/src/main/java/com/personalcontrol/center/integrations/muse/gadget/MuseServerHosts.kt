package com.personalcontrol.center.integrations.muse.gadget

import java.net.Inet6Address
import java.net.URI

/**
 * Allowed Muse API and Noise ingress hosts matching meta/muse-gadget-sdk `server_hosts.py`.
 */
object MuseServerHosts {
    const val DEFAULT_API_BASE = "https://api.muse.ai"
    const val DEFAULT_NOISE_HOST = "hatch.metaaivm.com"

    val ALLOWED_API_URLS: Set<String> = setOf(
        "https://api.muse.ai",
        "https://hatch-api.meta.ai",
    )

    val ALLOWED_NOISE_HOSTS: Set<String> = setOf(
        DEFAULT_NOISE_HOST,
    )

    val SDK_TOKEN_REGEX = Regex("^mgst_[A-Za-z0-9_-]{42}[AEIMQUYcgkosw048]$")

    private val DEFAULT_PORTS = mapOf(
        "http" to 80,
        "ws" to 80,
        "https" to 443,
        "wss" to 443,
    )

    fun isValidSdkToken(token: String?): Boolean =
        !token.isNullOrBlank() && SDK_TOKEN_REGEX.matches(token.trim())

    fun isApiAllowed(url: String?): Boolean {
        if (url.isNullOrEmpty()) return true
        return url in ALLOWED_API_URLS
    }

    fun isNoiseAllowed(host: String?): Boolean {
        if (host.isNullOrEmpty()) return true
        return host in ALLOWED_NOISE_HOSTS
    }

    fun resolveApiRoot(apiUrlV2: String?): String {
        val candidate = if (isApiAllowed(apiUrlV2)) apiUrlV2.orEmpty() else ""
        return (candidate.ifEmpty { DEFAULT_API_BASE }).trimEnd('/')
    }

    fun resolveNoiseHost(saved: String?): String {
        if (!isNoiseAllowed(saved)) return DEFAULT_NOISE_HOST
        return saved.takeUnless { it.isNullOrEmpty() } ?: DEFAULT_NOISE_HOST
    }

    fun isSameOrigin(url: String, target: String): Boolean {
        val a = extractOrigin(url) ?: return false
        val b = extractOrigin(target) ?: return false
        return a == b
    }

    private fun extractOrigin(raw: String): Triple<String, String, Int>? = runCatching {
        val uri = URI(raw)
        val scheme = uri.scheme?.lowercase() ?: return null
        val defaultPort = DEFAULT_PORTS[scheme] ?: return null
        if (uri.userInfo != null) return null
        val rawHost = uri.host ?: return null
        val host = if (rawHost.startsWith("[") && rawHost.endsWith("]")) {
            Inet6Address.getByName(rawHost.substring(1, rawHost.length - 1)).hostAddress ?: return null
        } else {
            rawHost.lowercase()
        }
        val port = if (uri.port >= 0) uri.port else defaultPort
        Triple(scheme, host, port)
    }.getOrNull()
}
