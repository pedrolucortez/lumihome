package com.personalcontrol.center.core.update

import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.intOrNull
import kotlinx.serialization.json.jsonPrimitive
import kotlinx.serialization.json.longOrNull
import java.net.URI
import java.net.URLEncoder
import java.nio.charset.StandardCharsets
import java.security.MessageDigest
import java.time.Instant
import java.time.ZoneOffset
import java.time.format.DateTimeFormatter
import javax.crypto.Mac
import javax.crypto.spec.SecretKeySpec

data class S3Config(
    val endpoint: String,
    val region: String,
    val bucket: String,
    val prefix: String,
    val accessKey: String,
    val secretKey: String,
) {
    val isConfigured: Boolean
        get() = endpoint.isNotBlank() &&
            bucket.isNotBlank() &&
            accessKey.isNotBlank() &&
            secretKey.isNotBlank()
}

data class SignedS3Request(
    val url: String,
    val headers: Map<String, String>,
)

/** Pure-JVM AWS Signature Version 4 signer for path-style S3/MinIO GET requests. */
object S3SigV4Signer {
    const val EMPTY_PAYLOAD_SHA256 = "e3b0c44298fc1c149afbf4c8996fb92427ae41e4649b934ca495991b7852b855"
    private val AMZ_DATE_FORMATTER: DateTimeFormatter =
        DateTimeFormatter.ofPattern("yyyyMMdd'T'HHmmss'Z'").withZone(ZoneOffset.UTC)
    private val DATE_STAMP_FORMATTER: DateTimeFormatter =
        DateTimeFormatter.ofPattern("yyyyMMdd").withZone(ZoneOffset.UTC)

    fun resolveObjectKey(prefix: String, relativeKey: String): String {
        val cleanPrefix = prefix.trim().trimStart('/')
        val normalizedPrefix = when {
            cleanPrefix.isEmpty() -> ""
            cleanPrefix.endsWith("/") -> cleanPrefix
            else -> "$cleanPrefix/"
        }
        val cleanKey = relativeKey.trim().trimStart('/')
        if (normalizedPrefix.isEmpty() || cleanKey.startsWith(normalizedPrefix)) {
            return cleanKey
        }
        return "$normalizedPrefix$cleanKey"
    }

    fun signGet(
        config: S3Config,
        objectKey: String,
        nowUtc: Instant = Instant.now(),
    ): SignedS3Request {
        val endpoint = config.endpoint.trim().trimEnd('/')
        val bucket = config.bucket.trim().trim('/')
        val key = objectKey.trim().trimStart('/')
        val region = config.region.trim().ifEmpty { "us-east-1" }

        val fullPathSegments = listOf(bucket) + key.split('/').filter { it.isNotEmpty() }
        val encodedPath = "/" + fullPathSegments.joinToString("/") { encodePathSegment(it) }
        val url = "$endpoint$encodedPath"

        val uri = URI(endpoint)
        val defaultPort = if (uri.scheme.equals("https", ignoreCase = true)) 443 else 80
        val hostHeader = if (uri.port >= 0 && uri.port != defaultPort) {
            "${uri.host}:${uri.port}"
        } else {
            uri.host
        }

        val amzDate = AMZ_DATE_FORMATTER.format(nowUtc)
        val dateStamp = DATE_STAMP_FORMATTER.format(nowUtc)

        val canonicalHeaders = buildString {
            append("host:").append(hostHeader).append('\n')
            append("x-amz-content-sha256:").append(EMPTY_PAYLOAD_SHA256).append('\n')
            append("x-amz-date:").append(amzDate).append('\n')
        }
        val signedHeaders = "host;x-amz-content-sha256;x-amz-date"
        val canonicalRequest = buildString {
            append("GET\n")
            append(encodedPath).append('\n')
            append('\n') // empty canonical query string
            append(canonicalHeaders).append('\n')
            append(signedHeaders).append('\n')
            append(EMPTY_PAYLOAD_SHA256)
        }

        val credentialScope = "$dateStamp/$region/s3/aws4_request"
        val stringToSign = buildString {
            append("AWS4-HMAC-SHA256\n")
            append(amzDate).append('\n')
            append(credentialScope).append('\n')
            append(sha256Hex(canonicalRequest.toByteArray(StandardCharsets.UTF_8)))
        }

        val signingKey = deriveSigningKey(config.secretKey, dateStamp, region, "s3")
        val signature = hmacSha256(signingKey, stringToSign).toHex()

        val authorization = "AWS4-HMAC-SHA256 " +
            "Credential=${config.accessKey}/$credentialScope, " +
            "SignedHeaders=$signedHeaders, " +
            "Signature=$signature"

        return SignedS3Request(
            url = url,
            headers = mapOf(
                "Authorization" to authorization,
                "x-amz-date" to amzDate,
                "x-amz-content-sha256" to EMPTY_PAYLOAD_SHA256,
            ),
        )
    }

    private fun encodePathSegment(segment: String): String =
        URLEncoder.encode(segment, StandardCharsets.UTF_8.name())
            .replace("+", "%20")
            .replace("%7E", "~")

    private fun deriveSigningKey(secretKey: String, dateStamp: String, region: String, service: String): ByteArray {
        val kSecret = "AWS4$secretKey".toByteArray(StandardCharsets.UTF_8)
        val kDate = hmacSha256(kSecret, dateStamp)
        val kRegion = hmacSha256(kDate, region)
        val kService = hmacSha256(kRegion, service)
        return hmacSha256(kService, "aws4_request")
    }

    private fun hmacSha256(key: ByteArray, data: String): ByteArray {
        val mac = Mac.getInstance("HmacSHA256")
        mac.init(SecretKeySpec(key, "HmacSHA256"))
        return mac.doFinal(data.toByteArray(StandardCharsets.UTF_8))
    }

    fun sha256Hex(bytes: ByteArray): String =
        MessageDigest.getInstance("SHA-256").digest(bytes).toHex()

    private fun ByteArray.toHex(): String =
        joinToString("") { "%02x".format(it.toInt() and 0xFF) }
}

data class AppReleaseManifest(
    val versionCode: Int,
    val versionName: String,
    val apkKey: String,
    val sha256: String = "",
    val sizeBytes: Long = 0L,
    val publishedAt: String = "",
    val releaseNotes: String = "",
)

/** R8-safe manifest parser using JsonElement tree (no reflection). */
object AppUpdateManifestParser {
    private val json = Json { ignoreUnknownKeys = true; isLenient = true }

    fun parse(rawJson: String): AppReleaseManifest? = runCatching {
        val obj = json.parseToJsonElement(rawJson) as? JsonObject ?: return@runCatching null
        val versionCode = (obj["versionCode"] ?: obj["version_code"])?.jsonPrimitive?.intOrNull ?: 0
        val versionName = (obj["versionName"] ?: obj["version_name"])?.jsonPrimitive?.contentOrNull?.trim().orEmpty()
        val apkKey = (obj["apkKey"] ?: obj["apk_key"])?.jsonPrimitive?.contentOrNull?.trim().orEmpty()
        if (versionCode <= 0 || versionName.isEmpty() || apkKey.isEmpty()) return@runCatching null
        AppReleaseManifest(
            versionCode = versionCode,
            versionName = versionName,
            apkKey = apkKey,
            sha256 = obj["sha256"]?.jsonPrimitive?.contentOrNull?.trim()?.lowercase().orEmpty(),
            sizeBytes = (obj["sizeBytes"] ?: obj["size_bytes"])?.jsonPrimitive?.longOrNull ?: 0L,
            publishedAt = (obj["publishedAt"] ?: obj["published_at"])?.jsonPrimitive?.contentOrNull?.trim().orEmpty(),
            releaseNotes = (obj["releaseNotes"] ?: obj["release_notes"])?.jsonPrimitive?.contentOrNull?.trim().orEmpty(),
        )
    }.getOrNull()

    fun isNewer(manifest: AppReleaseManifest, currentVersionCode: Int): Boolean =
        manifest.versionCode > currentVersionCode

    fun sha256Hex(bytes: ByteArray): String = S3SigV4Signer.sha256Hex(bytes)
}
