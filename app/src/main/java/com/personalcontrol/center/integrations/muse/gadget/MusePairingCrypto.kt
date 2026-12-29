package com.personalcontrol.center.integrations.muse.gadget

import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.booleanOrNull
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.doubleOrNull
import kotlinx.serialization.json.jsonPrimitive
import kotlinx.serialization.json.put
import java.math.BigInteger
import java.security.AlgorithmParameters
import java.security.KeyFactory
import java.security.KeyPair
import java.security.KeyPairGenerator
import java.security.MessageDigest
import java.security.PrivateKey
import java.security.SecureRandom
import java.security.interfaces.ECPublicKey
import java.security.spec.ECGenParameterSpec
import java.security.spec.ECParameterSpec
import java.security.spec.ECPoint
import java.security.spec.ECPublicKeySpec
import java.util.Base64
import javax.crypto.Cipher
import javax.crypto.KeyAgreement
import javax.crypto.Mac
import javax.crypto.spec.GCMParameterSpec
import javax.crypto.spec.SecretKeySpec

class PairingError(val status: String) : Exception(status)

enum class PairingState {
    IDLE,
    WAIT_CLIENT_FINISHED,
    READY,
    PROVISIONING,
}

data class PairingSessionKeys(
    val mobileTxKey: ByteArray,
    val mobileRxKey: ByteArray,
    val sessionId: ByteArray,
    val sessionSecret: ByteArray,
)

/**
 * Pure Kotlin port of meta/muse-gadget-sdk `pairing.py` (protocol v5, community mode).
 */
object MusePairingCrypto {
    const val PAIRING_VERSION = 5
    const val PAIRING_MODEL = "hatch_link"
    const val PAIRING_SUITE = "p256-hkdf-sha256-aes-gcm-v1"
    const val POLICY_BUTTON = "confirm_press"
    const val POLICY_APP = "confirm_app"
    const val AUTH_COMMUNITY = "none"
    const val BUTTON_CONFIRM_TIMEOUT_S = 60

    const val RECORD_LABEL = "hatch-link ble setup v1"
    val SESSION_ID_LABEL = "hatch-link session id v1".encodeToByteArray()

    const val CLIENT_FINISHED_TIMEOUT_MS = 60_000L
    const val CONFIRMED_TIMEOUT_MS = 120_000L
    const val PROVISIONING_TIMEOUT_MS = 120_000L

    const val ERROR_INVALID_HELLO = "error_pairing_invalid_hello"
    const val ERROR_DECRYPT = "error_pairing_decrypt"

    const val P256_POINT_BYTES = 65
    const val NONCE_BYTES = 16
    const val SESSION_ID_BYTES = 16
    const val TAG_BYTES = 16
    const val MAX_B64_CHARS = 4096
    const val MAX_CIPHERTEXT_B64_CHARS = 16384

    const val DIR_TO_DEVICE = 0
    const val DIR_FROM_DEVICE = 1

    private val B64URL_REGEX = Regex("^[A-Za-z0-9_-]+$")
    private val DECIMAL_REGEX = Regex("^[0-9]+$")
    private val MAX_UINT64 = BigInteger.ONE.shiftLeft(64)

    private val p256Params: ECParameterSpec by lazy {
        val params = AlgorithmParameters.getInstance("EC")
        params.init(ECGenParameterSpec("secp256r1"))
        params.getParameterSpec(ECParameterSpec::class.java)
    }

    fun b64UrlEncode(data: ByteArray): String =
        Base64.getUrlEncoder().withoutPadding().encodeToString(data)

    fun b64UrlDecode(text: String?, maxChars: Int = MAX_B64_CHARS): ByteArray {
        require(!text.isNullOrEmpty() && text.length <= maxChars) { "invalid base64url length" }
        require(text.length % 4 != 1 && B64URL_REGEX.matches(text)) { "invalid base64url" }
        val padding = "=".repeat((4 - (text.length % 4)) % 4)
        return Base64.getUrlDecoder().decode(text + padding)
    }

    fun parseCounter(text: String?): Long {
        require(!text.isNullOrEmpty() && DECIMAL_REGEX.matches(text)) { "invalid counter" }
        val value = BigInteger(text)
        require(value < MAX_UINT64) { "counter overflow" }
        return value.toLong()
    }

    fun encodeUncompressedP256Point(publicKey: ECPublicKey): ByteArray {
        val x = bigIntToFixed32(publicKey.w.affineX)
        val y = bigIntToFixed32(publicKey.w.affineY)
        return ByteArray(P256_POINT_BYTES).apply {
            this[0] = 0x04
            x.copyInto(this, 1)
            y.copyInto(this, 33)
        }
    }

    fun decodeUncompressedP256Point(bytes: ByteArray): ECPublicKey {
        require(bytes.size == P256_POINT_BYTES && bytes[0] == 0x04.toByte()) {
            "invalid uncompressed P-256 point"
        }
        val x = BigInteger(1, bytes.copyOfRange(1, 33))
        val y = BigInteger(1, bytes.copyOfRange(33, 65))
        val spec = ECPublicKeySpec(ECPoint(x, y), p256Params)
        return KeyFactory.getInstance("EC").generatePublic(spec) as ECPublicKey
    }

    fun generateP256KeyPair(): KeyPair {
        val gen = KeyPairGenerator.getInstance("EC")
        gen.initialize(ECGenParameterSpec("secp256r1"))
        return gen.generateKeyPair()
    }

    fun p256Ecdh(privateKey: PrivateKey, peerPublic: ECPublicKey): ByteArray {
        val agreement = KeyAgreement.getInstance("ECDH")
        agreement.init(privateKey)
        agreement.doPhase(peerPublic, true)
        val raw = agreement.generateSecret()
        return normalizeTo32Bytes(raw)
    }

    fun sha256(vararg parts: ByteArray): ByteArray {
        val md = MessageDigest.getInstance("SHA-256")
        parts.forEach(md::update)
        return md.digest()
    }

    fun hmacSha256(key: ByteArray, data: ByteArray): ByteArray {
        val mac = Mac.getInstance("HmacSHA256")
        mac.init(SecretKeySpec(key, "HmacSHA256"))
        return mac.doFinal(data)
    }

    fun hkdfSha256Extract(salt: ByteArray, ikm: ByteArray): ByteArray {
        val actualSalt = if (salt.isEmpty()) ByteArray(32) else salt
        return hmacSha256(actualSalt, ikm)
    }

    fun hkdfSha256Expand(prk: ByteArray, info: ByteArray, length: Int): ByteArray {
        require(length in 0..(255 * 32)) { "invalid HKDF output length" }
        val result = ByteArray(length)
        var t = ByteArray(0)
        var offset = 0
        var counter = 1
        while (offset < length) {
            val mac = Mac.getInstance("HmacSHA256")
            mac.init(SecretKeySpec(prk, "HmacSHA256"))
            mac.update(t)
            mac.update(info)
            mac.update(counter.toByte())
            t = mac.doFinal()
            val copyLen = minOf(t.size, length - offset)
            t.copyInto(result, offset, 0, copyLen)
            offset += copyLen
            counter++
        }
        return result
    }

    fun hkdfSha256(ikm: ByteArray, salt: ByteArray, info: ByteArray, length: Int): ByteArray =
        hkdfSha256Expand(hkdfSha256Extract(salt, ikm), info, length)

    fun buildTranscript(
        community: Boolean,
        authEpoch: Int,
        policy: String,
        deviceId: String,
        nodeId: String,
        mac: String,
        firmwareVersion: String,
        mobilePub: String,
        devicePub: String,
        mobileNonce: String,
        deviceNonce: String,
    ): String {
        val isButton = policy == POLICY_BUTTON
        require(isButton || (community && policy == POLICY_APP)) {
            "unsupported pairing policy: $policy"
        }
        require(if (community) authEpoch == 0 else authEpoch > 0) {
            "invalid auth epoch: $authEpoch"
        }
        val fields = listOf(deviceId, nodeId, mac, firmwareVersion, mobilePub, devicePub, mobileNonce, deviceNonce)
        require(fields.all { it.isNotEmpty() }) { "transcript fields must be non-empty" }
        val auth = if (community) AUTH_COMMUNITY else "fleet_ecdsa_p256_v1"
        val timeout = if (isButton) BUTTON_CONFIRM_TIMEOUT_S else 0
        return listOf(
            "hatch-link-pairing-v$PAIRING_VERSION",
            "version=$PAIRING_VERSION",
            "initiator_role=mobile",
            "responder_role=link",
            "device_id=$deviceId",
            "node_id=$nodeId",
            "mac=$mac",
            "model=$PAIRING_MODEL",
            "firmware_version=$firmwareVersion",
            "selected_cipher_suite=$PAIRING_SUITE",
            "pairing_auth=$auth",
            "pairing_auth_epoch=$authEpoch",
            "pairing_policy=$policy",
            "confirm_timeout_seconds=$timeout",
            "mobile_pub=$mobilePub",
            "device_pub=$devicePub",
            "mobile_nonce=$mobileNonce",
            "device_nonce=$deviceNonce",
        ).joinToString("\n")
    }

    fun deriveSessionKeys(
        ecdhSecret: ByteArray,
        mobileNonce: ByteArray,
        deviceNonce: ByteArray,
        transcriptHash: ByteArray,
    ): PairingSessionKeys {
        val salt = sha256(mobileNonce, deviceNonce, transcriptHash)
        val sessionSecret = hkdfSha256(
            ikm = ecdhSecret,
            salt = salt,
            info = RECORD_LABEL.encodeToByteArray(),
            length = 32,
        )
        val mobileTx = hkdfSha256Expand(sessionSecret, "mobile->device".encodeToByteArray(), 32)
        val mobileRx = hkdfSha256Expand(sessionSecret, "device->mobile".encodeToByteArray(), 32)
        val sessionId = sha256(SESSION_ID_LABEL, transcriptHash, ecdhSecret).copyOf(SESSION_ID_BYTES)
        return PairingSessionKeys(
            mobileTxKey = mobileTx,
            mobileRxKey = mobileRx,
            sessionId = sessionId,
            sessionSecret = sessionSecret,
        )
    }

    fun recordNonce(direction: Int, counter: Long): ByteArray = ByteArray(12).apply {
        this[0] = direction.toByte()
        this[1] = 0
        this[2] = 0
        this[3] = 0
        var v = counter
        for (i in 11 downTo 4) {
            this[i] = (v and 0xFFL).toByte()
            v = v ushr 8
        }
    }

    fun recordAad(sessionIdB64: String, direction: Int, counter: Long): ByteArray {
        val arrow = if (direction == DIR_TO_DEVICE) "m2d" else "d2m"
        val counterStr = java.lang.Long.toUnsignedString(counter)
        return "$RECORD_LABEL|$sessionIdB64|$arrow|$counterStr".encodeToByteArray()
    }

    internal fun aesGcmEncrypt(key: ByteArray, nonce: ByteArray, plaintext: ByteArray, aad: ByteArray): ByteArray {
        val cipher = Cipher.getInstance("AES/GCM/NoPadding")
        cipher.init(Cipher.ENCRYPT_MODE, SecretKeySpec(key, "AES"), GCMParameterSpec(TAG_BYTES * 8, nonce))
        cipher.updateAAD(aad)
        return cipher.doFinal(plaintext)
    }

    internal fun aesGcmDecrypt(key: ByteArray, nonce: ByteArray, ciphertextWithTag: ByteArray, aad: ByteArray): ByteArray {
        val cipher = Cipher.getInstance("AES/GCM/NoPadding")
        cipher.init(Cipher.DECRYPT_MODE, SecretKeySpec(key, "AES"), GCMParameterSpec(TAG_BYTES * 8, nonce))
        cipher.updateAAD(aad)
        return cipher.doFinal(ciphertextWithTag)
    }

    internal fun bigIntToFixed32(value: BigInteger): ByteArray = normalizeTo32Bytes(value.toByteArray())

    private fun normalizeTo32Bytes(raw: ByteArray): ByteArray {
        if (raw.size == 32) return raw
        if (raw.size > 32) {
            val offset = raw.size - 32
            for (i in 0 until offset) {
                require(raw[i] == 0.toByte()) { "P-256 coordinate/secret exceeds 32 bytes" }
            }
            return raw.copyOfRange(offset, raw.size)
        }
        return ByteArray(32).also { out ->
            raw.copyInto(out, destinationOffset = 32 - raw.size)
        }
    }
}

/**
 * Thread-safe device-side BLE pairing state machine matching `pairing.py`.
 */
class PairingSession(
    private val nodeId: String,
    private val deviceId: String,
    private val mac: String,
    private val firmwareVersion: String,
    private val sdkToken: String? = null,
    private val clockMs: () -> Long = { System.currentTimeMillis() },
    private val generateKeyPair: () -> KeyPair = MusePairingCrypto::generateP256KeyPair,
    private val randomBytes: (Int) -> ByteArray = defaultRandomBytes,
) {
    private val lock = Any()
    private var generation = 0
    private var state = PairingState.IDLE
    private var deadlineMs = 0L
    private var rxKey: ByteArray? = null
    private var txKey: ByteArray? = null
    private var sessionIdB64 = ""
    private var rxCounter = 0L
    private var txCounter = 0L

    fun deviceInfoFields(): JsonObject = buildJsonObject {
        put("device_id", deviceId)
        put("mac", mac)
        put("model", MusePairingCrypto.PAIRING_MODEL)
        put("pairing_protocol", MusePairingCrypto.PAIRING_VERSION)
        put("pairing_auth", MusePairingCrypto.AUTH_COMMUNITY)
        put("pairing_auth_epoch", 0)
        put("pairing_policy", MusePairingCrypto.POLICY_APP)
    }

    val currentState: PairingState
        get() = synchronized(lock) {
            expireLocked()
            state
        }

    val confirmed: Boolean
        get() = currentState.let { it == PairingState.READY || it == PairingState.PROVISIONING }

    fun isCurrent(gen: Int): Boolean = synchronized(lock) {
        gen != 0 && gen == generation
    }

    fun reset() = synchronized(lock) {
        resetLocked()
    }

    fun handleHello(message: JsonObject): JsonObject {
        val versionPrimitive = message["version"] as? JsonPrimitive
        val isBool = versionPrimitive?.booleanOrNull != null
        val version = versionPrimitive?.doubleOrNull
        val pairingAuth = (message["pairing_auth"] as? JsonPrimitive)?.takeIf { it.isString }?.contentOrNull
        val pairingPolicy = (message["pairing_policy"] as? JsonPrimitive)?.takeIf { it.isString }?.contentOrNull
        if (isBool || version != MusePairingCrypto.PAIRING_VERSION.toDouble() ||
            pairingAuth != MusePairingCrypto.AUTH_COMMUNITY ||
            pairingPolicy != MusePairingCrypto.POLICY_APP
        ) {
            throw PairingError(MusePairingCrypto.ERROR_INVALID_HELLO)
        }

        synchronized(lock) {
            resetLocked()
            val mobilePubB64 = (message["mobile_pub"] as? JsonPrimitive)?.takeIf { it.isString }?.contentOrNull
            val mobileNonceB64 = (message["mobile_nonce"] as? JsonPrimitive)?.takeIf { it.isString }?.contentOrNull

            val (mobilePubBytes, mobileNonce, peerKey) = try {
                val pub = MusePairingCrypto.b64UrlDecode(mobilePubB64)
                val nonce = MusePairingCrypto.b64UrlDecode(mobileNonceB64)
                require(pub.size == MusePairingCrypto.P256_POINT_BYTES && pub[0] == 0x04.toByte())
                require(nonce.size == MusePairingCrypto.NONCE_BYTES)
                Triple(pub, nonce, MusePairingCrypto.decodeUncompressedP256Point(pub))
            } catch (_: Exception) {
                resetLocked()
                throw PairingError(MusePairingCrypto.ERROR_INVALID_HELLO)
            }

            val deviceKp = generateKeyPair()
            val devicePubBytes = MusePairingCrypto.encodeUncompressedP256Point(deviceKp.public as ECPublicKey)
            val deviceNonce = randomBytes(MusePairingCrypto.NONCE_BYTES)
            val fw = firmwareVersion.ifEmpty { "unknown" }

            val transcript = MusePairingCrypto.buildTranscript(
                community = true,
                authEpoch = 0,
                policy = MusePairingCrypto.POLICY_APP,
                deviceId = deviceId,
                nodeId = nodeId,
                mac = mac,
                firmwareVersion = fw,
                mobilePub = MusePairingCrypto.b64UrlEncode(mobilePubBytes),
                devicePub = MusePairingCrypto.b64UrlEncode(devicePubBytes),
                mobileNonce = MusePairingCrypto.b64UrlEncode(mobileNonce),
                deviceNonce = MusePairingCrypto.b64UrlEncode(deviceNonce),
            )
            val transcriptHash = MusePairingCrypto.sha256(transcript.encodeToByteArray())
            val ecdhSecret = MusePairingCrypto.p256Ecdh(deviceKp.private, peerKey)
            val keys = MusePairingCrypto.deriveSessionKeys(ecdhSecret, mobileNonce, deviceNonce, transcriptHash)

            rxKey = keys.mobileTxKey
            txKey = keys.mobileRxKey
            sessionIdB64 = MusePairingCrypto.b64UrlEncode(keys.sessionId)
            rxCounter = 0L
            txCounter = 0L
            state = PairingState.WAIT_CLIENT_FINISHED
            deadlineMs = clockMs() + MusePairingCrypto.CLIENT_FINISHED_TIMEOUT_MS

            return buildJsonObject {
                put("type", "pairing_ready")
                put("version", MusePairingCrypto.PAIRING_VERSION)
                put("device_id", deviceId)
                put("node_id", nodeId)
                put("mac", mac)
                put("model", MusePairingCrypto.PAIRING_MODEL)
                put("firmware_version", fw)
                put("pairing_auth", MusePairingCrypto.AUTH_COMMUNITY)
                put("pairing_auth_epoch", 0)
                put("pairing_policy", MusePairingCrypto.POLICY_APP)
                put("device_pub", MusePairingCrypto.b64UrlEncode(devicePubBytes))
                put("device_nonce", MusePairingCrypto.b64UrlEncode(deviceNonce))
                put("transcript_hash", MusePairingCrypto.b64UrlEncode(transcriptHash))
                put("session_id", sessionIdB64)
            }
        }
    }

    fun decrypt(envelope: JsonObject): String = synchronized(lock) {
        if (expireLocked() || state == PairingState.IDLE) {
            resetLocked()
            throw PairingError(MusePairingCrypto.ERROR_DECRYPT)
        }
        try {
            val envSession = (envelope["session_id"] as? JsonPrimitive)?.takeIf { it.isString }?.contentOrNull
            require(envSession == sessionIdB64) { "wrong session" }
            val counterStr = (envelope["counter"] as? JsonPrimitive)?.takeIf { it.isString }?.contentOrNull
            val counter = MusePairingCrypto.parseCounter(counterStr)
            require(counter == rxCounter) { "unexpected counter" }
            val ctB64 = (envelope["ciphertext"] as? JsonPrimitive)?.takeIf { it.isString }?.contentOrNull
            val tagB64 = (envelope["tag"] as? JsonPrimitive)?.takeIf { it.isString }?.contentOrNull
            val ciphertext = MusePairingCrypto.b64UrlDecode(ctB64, MusePairingCrypto.MAX_CIPHERTEXT_B64_CHARS)
            val tag = MusePairingCrypto.b64UrlDecode(tagB64)
            require(tag.size == MusePairingCrypto.TAG_BYTES) { "invalid tag length" }

            val key = rxKey ?: error("missing rx key")
            val combined = ByteArray(ciphertext.size + tag.size)
            ciphertext.copyInto(combined, 0)
            tag.copyInto(combined, ciphertext.size)
            val plaintext = MusePairingCrypto.aesGcmDecrypt(
                key = key,
                nonce = MusePairingCrypto.recordNonce(MusePairingCrypto.DIR_TO_DEVICE, counter),
                ciphertextWithTag = combined,
                aad = MusePairingCrypto.recordAad(sessionIdB64, MusePairingCrypto.DIR_TO_DEVICE, counter),
            )
            rxCounter++
            plaintext.decodeToString()
        } catch (_: Exception) {
            resetLocked()
            throw PairingError(MusePairingCrypto.ERROR_DECRYPT)
        }
    }

    fun handleClientFinished(command: JsonObject): Int = synchronized(lock) {
        val action = (command["action"] as? JsonPrimitive)?.takeIf { it.isString }?.contentOrNull
        val ok = command.size == 1 &&
            action == "pairing_client_finished" &&
            !expireLocked() &&
            state == PairingState.WAIT_CLIENT_FINISHED &&
            rxCounter == 1L
        if (!ok) {
            resetLocked()
            return 0
        }
        generation++
        state = PairingState.READY
        deadlineMs = clockMs() + MusePairingCrypto.CONFIRMED_TIMEOUT_MS
        generation
    }

    fun markProvisioning(): Int = synchronized(lock) {
        if (!expireLocked() && state == PairingState.READY) {
            generation++
            state = PairingState.PROVISIONING
            deadlineMs = clockMs() + MusePairingCrypto.PROVISIONING_TIMEOUT_MS
        }
        if (state == PairingState.PROVISIONING) generation else 0
    }

    fun extendProvisioning(gen: Int): Boolean = synchronized(lock) {
        val valid = isProvisioningLocked(gen)
        if (valid) {
            deadlineMs = clockMs() + MusePairingCrypto.PROVISIONING_TIMEOUT_MS
        }
        valid
    }

    fun commitProvisioning(gen: Int, commit: () -> Boolean): Boolean = synchronized(lock) {
        isProvisioningLocked(gen) && commit()
    }

    fun encryptJson(plaintext: String, gen: Int = 0): JsonObject? = synchronized(lock) {
        if ((gen != 0 && gen != generation) || expireLocked() || state == PairingState.IDLE) {
            return null
        }
        val key = txKey ?: return null
        val counter = txCounter
        val sealed = MusePairingCrypto.aesGcmEncrypt(
            key = key,
            nonce = MusePairingCrypto.recordNonce(MusePairingCrypto.DIR_FROM_DEVICE, counter),
            plaintext = plaintext.encodeToByteArray(),
            aad = MusePairingCrypto.recordAad(sessionIdB64, MusePairingCrypto.DIR_FROM_DEVICE, counter),
        )
        txCounter++
        val ctLen = sealed.size - MusePairingCrypto.TAG_BYTES
        buildJsonObject {
            put("type", "pairing_encrypted")
            put("session_id", sessionIdB64)
            put("counter", java.lang.Long.toUnsignedString(counter))
            put("ciphertext", MusePairingCrypto.b64UrlEncode(sealed.copyOfRange(0, ctLen)))
            put("tag", MusePairingCrypto.b64UrlEncode(sealed.copyOfRange(ctLen, sealed.size)))
        }
    }

    fun encryptStatus(status: String, gen: Int = 0): JsonObject? {
        val obj = buildJsonObject {
            put("type", "status")
            put("status", status)
            if (!sdkToken.isNullOrBlank() && status == "pairing_confirmed") {
                put("sdk_token", sdkToken)
            }
        }
        return encryptJson(obj.toString(), gen)
    }

    private fun isProvisioningLocked(gen: Int): Boolean =
        gen != 0 && gen == generation && !expireLocked() && state == PairingState.PROVISIONING

    private fun resetLocked() {
        generation++
        clearLocked()
    }

    private fun clearLocked() {
        state = PairingState.IDLE
        deadlineMs = 0L
        rxKey = null
        txKey = null
        sessionIdB64 = ""
        rxCounter = 0L
        txCounter = 0L
    }

    private fun expireLocked(): Boolean {
        if (state == PairingState.IDLE || clockMs() <= deadlineMs) return false
        clearLocked()
        return true
    }

    companion object {
        private val defaultRandom = SecureRandom()
        private val defaultRandomBytes: (Int) -> ByteArray = { n ->
            ByteArray(n).also(defaultRandom::nextBytes)
        }
    }
}
