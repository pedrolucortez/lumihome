package com.personalcontrol.center.integrations.muse.gadget

import java.security.MessageDigest
import javax.crypto.AEADBadTagException
import javax.crypto.Cipher
import javax.crypto.Mac
import javax.crypto.spec.GCMParameterSpec
import javax.crypto.spec.SecretKeySpec

class NoiseProtocolError(message: String, cause: Throwable? = null) : RuntimeException(message, cause)

/**
 * Pure Kotlin port of meta/muse-gadget-sdk `noise/noise_xx.py`
 * (`Noise_XX_25519_AESGCM_SHA256`).
 */
object NoiseXx {
    val PROTOCOL_NAME: ByteArray = "Noise_XX_25519_AESGCM_SHA256".encodeToByteArray()
    const val DH_KEY_LEN = 32
    const val AEAD_TAG_LEN = 16
    const val MIN_MSG2_LEN = DH_KEY_LEN + (DH_KEY_LEN + AEAD_TAG_LEN) + AEAD_TAG_LEN
    const val MIN_MSG3_LEN = DH_KEY_LEN + AEAD_TAG_LEN + AEAD_TAG_LEN
    const val MAX_SAFE_NONCE: Long = (1L shl 53) - 1L

    fun buildNonceIv(nonce: Long): ByteArray {
        if (nonce < 0L) throw NoiseProtocolError("nonce outside uint64 range")
        return ByteArray(12).apply {
            var v = nonce
            for (i in 11 downTo 4) {
                this[i] = (v and 0xFFL).toByte()
                v = v ushr 8
            }
        }
    }

    internal fun hmacSha256(key: ByteArray, data: ByteArray): ByteArray {
        val mac = Mac.getInstance("HmacSHA256")
        mac.init(SecretKeySpec(key, "HmacSHA256"))
        return mac.doFinal(data)
    }

    internal fun hkdf2(chainingKey: ByteArray, ikm: ByteArray): Pair<ByteArray, ByteArray> {
        val tempKey = hmacSha256(chainingKey, ikm)
        val out1 = hmacSha256(tempKey, byteArrayOf(0x01))
        val out2 = hmacSha256(tempKey, out1 + byteArrayOf(0x02))
        return out1 to out2
    }

    internal fun sha256(a: ByteArray, b: ByteArray): ByteArray {
        val md = MessageDigest.getInstance("SHA-256")
        md.update(a)
        md.update(b)
        return md.digest()
    }
}

class CipherState {
    private val lock = Any()
    private var secretKey: SecretKeySpec? = null
    private var keyed = false
    private var nonce = 0L
    private var poisoned = false

    fun initializeKey(key: ByteArray) = synchronized(lock) {
        assertAlive()
        if (key.size != 32) throw NoiseProtocolError("CipherState: AES-GCM key must be 32 bytes")
        secretKey = SecretKeySpec(key.copyOf(), "AES")
        keyed = true
        nonce = 0L
    }

    fun hasKey(): Boolean = synchronized(lock) { keyed }

    fun encryptWithAd(ad: ByteArray, plaintext: ByteArray): ByteArray = synchronized(lock) {
        assertAlive()
        if (!keyed) return plaintext.copyOf()
        val n = nextNonce()
        try {
            val cipher = Cipher.getInstance("AES/GCM/NoPadding")
            cipher.init(Cipher.ENCRYPT_MODE, secretKey, GCMParameterSpec(NoiseXx.AEAD_TAG_LEN * 8, NoiseXx.buildNonceIv(n)))
            if (ad.isNotEmpty()) cipher.updateAAD(ad)
            cipher.doFinal(plaintext)
        } catch (e: Exception) {
            poisoned = true
            throw NoiseProtocolError("CipherState: encrypt failed", e)
        }
    }

    fun decryptWithAd(ad: ByteArray, ciphertext: ByteArray): ByteArray = synchronized(lock) {
        assertAlive()
        if (!keyed) return ciphertext.copyOf()
        val n = nextNonce()
        try {
            val cipher = Cipher.getInstance("AES/GCM/NoPadding")
            cipher.init(Cipher.DECRYPT_MODE, secretKey, GCMParameterSpec(NoiseXx.AEAD_TAG_LEN * 8, NoiseXx.buildNonceIv(n)))
            if (ad.isNotEmpty()) cipher.updateAAD(ad)
            cipher.doFinal(ciphertext)
        } catch (e: AEADBadTagException) {
            poisoned = true
            throw NoiseProtocolError("CipherState: decrypt failed", e)
        } catch (e: Exception) {
            poisoned = true
            throw NoiseProtocolError("CipherState: decrypt failed", e)
        }
    }

    private fun nextNonce(): Long {
        if (nonce >= NoiseXx.MAX_SAFE_NONCE) {
            poisoned = true
            throw NoiseProtocolError("CipherState: nonce exhausted")
        }
        return nonce++
    }

    private fun assertAlive() {
        if (poisoned) throw NoiseProtocolError("CipherState: poisoned after prior failure")
    }
}

private class SymmetricState {
    private var ck = ByteArray(32)
    private var h = ByteArray(32)
    private var cipher = CipherState()

    fun initialize() {
        val padded = ByteArray(32)
        NoiseXx.PROTOCOL_NAME.copyInto(padded, 0)
        h = padded
        ck = h.copyOf()
        mixHash(ByteArray(0))
    }

    fun mixHash(data: ByteArray) {
        h = NoiseXx.sha256(h, data)
    }

    fun mixKey(ikm: ByteArray) {
        val (newCk, tempK) = NoiseXx.hkdf2(ck, ikm)
        ck = newCk
        cipher = CipherState().apply { initializeKey(tempK) }
    }

    fun encryptAndHash(plaintext: ByteArray): ByteArray {
        val ct = cipher.encryptWithAd(h, plaintext)
        mixHash(ct)
        return ct
    }

    fun decryptAndHash(ciphertext: ByteArray): ByteArray {
        val pt = cipher.decryptWithAd(h, ciphertext)
        mixHash(ciphertext)
        return pt
    }

    fun split(): Pair<CipherState, CipherState> {
        val (k1, k2) = NoiseXx.hkdf2(ck, ByteArray(0))
        ck = ByteArray(32)
        h = ByteArray(32)
        val c1 = CipherState().apply { initializeKey(k1) }
        val c2 = CipherState().apply { initializeKey(k2) }
        return c1 to c2
    }

    fun handshakeHash(): ByteArray = h.copyOf()
}

private enum class NoisePhase { CREATED, INITIALIZED, MSG1_SENT, MSG2_READ, MSG3_SENT, SPLIT, DEAD }

private fun requirePhase(actual: NoisePhase, expected: NoisePhase, method: String) {
    if (actual == NoisePhase.DEAD) throw NoiseProtocolError("NoiseXX: $method called on dead handshake")
    if (actual != expected) {
        throw NoiseProtocolError("NoiseXX: $method called in wrong phase (expected $expected, got $actual)")
    }
}

class NoiseXXInitiator(
    private val keyGenerator: () -> X25519KeyPair = { X25519.generateKeyPair() },
) {
    private val ss = SymmetricState()
    private var e: X25519KeyPair? = null
    private var s: X25519KeyPair? = null
    private var re: ByteArray? = null
    private var rs: ByteArray? = null
    private var phase = NoisePhase.CREATED

    fun initialize() {
        requirePhase(phase, NoisePhase.CREATED, "initialize")
        ss.initialize()
        phase = NoisePhase.INITIALIZED
    }

    fun writeMessage1(): ByteArray {
        requirePhase(phase, NoisePhase.INITIALIZED, "writeMessage1")
        try {
            val eph = keyGenerator()
            e = eph
            ss.mixHash(eph.publicKey)
            val encPayload = ss.encryptAndHash(ByteArray(0))
            phase = NoisePhase.MSG1_SENT
            return eph.publicKey + encPayload
        } catch (t: Throwable) {
            phase = NoisePhase.DEAD
            throw t
        }
    }

    fun readMessage2(msg: ByteArray): ByteArray {
        requirePhase(phase, NoisePhase.MSG1_SENT, "readMessage2")
        if (msg.size < NoiseXx.MIN_MSG2_LEN) {
            phase = NoisePhase.DEAD
            throw NoiseProtocolError("NoiseXX: message 2 too short (${msg.size} < ${NoiseXx.MIN_MSG2_LEN})")
        }
        try {
            var offset = 0
            val remoteEph = msg.copyOfRange(offset, offset + NoiseXx.DH_KEY_LEN)
            re = remoteEph
            ss.mixHash(remoteEph)
            offset += NoiseXx.DH_KEY_LEN

            val localEph = e ?: throw NoiseProtocolError("NoiseXX: missing initiator ephemeral key")
            ss.mixKey(X25519.sharedSecret(localEph.privateKey, remoteEph))

            val remoteStatic = ss.decryptAndHash(
                msg.copyOfRange(offset, offset + NoiseXx.DH_KEY_LEN + NoiseXx.AEAD_TAG_LEN),
            )
            rs = remoteStatic
            offset += NoiseXx.DH_KEY_LEN + NoiseXx.AEAD_TAG_LEN

            ss.mixKey(X25519.sharedSecret(localEph.privateKey, remoteStatic))

            val payload = ss.decryptAndHash(msg.copyOfRange(offset, msg.size))
            phase = NoisePhase.MSG2_READ
            return payload
        } catch (t: Throwable) {
            phase = NoisePhase.DEAD
            throw t
        }
    }

    fun writeMessage3(): ByteArray {
        requirePhase(phase, NoisePhase.MSG2_READ, "writeMessage3")
        try {
            val localStatic = keyGenerator()
            s = localStatic
            val encS = ss.encryptAndHash(localStatic.publicKey)

            val remoteEph = re ?: throw NoiseProtocolError("NoiseXX: missing responder ephemeral key")
            ss.mixKey(X25519.sharedSecret(localStatic.privateKey, remoteEph))

            val encPayload = ss.encryptAndHash(ByteArray(0))
            phase = NoisePhase.MSG3_SENT
            return encS + encPayload
        } catch (t: Throwable) {
            phase = NoisePhase.DEAD
            throw t
        }
    }

    fun split(): Pair<CipherState, CipherState> {
        requirePhase(phase, NoisePhase.MSG3_SENT, "split")
        phase = NoisePhase.SPLIT
        val result = ss.split()
        e = null
        s = null
        re = null
        rs = null
        return result
    }

    fun destroy() {
        e = null
        s = null
        re = null
        rs = null
        phase = NoisePhase.DEAD
    }

    fun handshakeHash(): ByteArray = ss.handshakeHash()
    fun remoteStaticPublicKey(): ByteArray? = rs?.copyOf()
}

/** Responder used for local protocol verification tests. */
class NoiseXXResponder(
    private val payload: ByteArray = ByteArray(0),
    private val keyGenerator: () -> X25519KeyPair = { X25519.generateKeyPair() },
) {
    private val ss = SymmetricState()
    private var e: X25519KeyPair? = null
    private var s: X25519KeyPair? = null
    private var re: ByteArray? = null
    private var phase = NoisePhase.CREATED

    fun initialize() {
        requirePhase(phase, NoisePhase.CREATED, "initialize")
        ss.initialize()
        phase = NoisePhase.INITIALIZED
    }

    fun readMessage1AndWriteMessage2(msg1: ByteArray): ByteArray {
        requirePhase(phase, NoisePhase.INITIALIZED, "readMessage1AndWriteMessage2")
        if (msg1.size < NoiseXx.DH_KEY_LEN) {
            phase = NoisePhase.DEAD
            throw NoiseProtocolError("NoiseXX: message 1 too short (${msg1.size} < ${NoiseXx.DH_KEY_LEN})")
        }
        try {
            val remoteEph = msg1.copyOfRange(0, NoiseXx.DH_KEY_LEN)
            re = remoteEph
            ss.mixHash(remoteEph)
            ss.decryptAndHash(msg1.copyOfRange(NoiseXx.DH_KEY_LEN, msg1.size))

            val localEph = keyGenerator()
            e = localEph
            ss.mixHash(localEph.publicKey)
            ss.mixKey(X25519.sharedSecret(localEph.privateKey, remoteEph))

            val localStatic = keyGenerator()
            s = localStatic
            val encS = ss.encryptAndHash(localStatic.publicKey)
            ss.mixKey(X25519.sharedSecret(localStatic.privateKey, remoteEph))

            val encPayload = ss.encryptAndHash(payload)
            phase = NoisePhase.MSG2_READ
            return localEph.publicKey + encS + encPayload
        } catch (t: Throwable) {
            phase = NoisePhase.DEAD
            throw t
        }
    }

    fun readMessage3(msg3: ByteArray) {
        requirePhase(phase, NoisePhase.MSG2_READ, "readMessage3")
        if (msg3.size < NoiseXx.MIN_MSG3_LEN) {
            phase = NoisePhase.DEAD
            throw NoiseProtocolError("NoiseXX: message 3 too short (${msg3.size} < ${NoiseXx.MIN_MSG3_LEN})")
        }
        try {
            var offset = 0
            val rs = ss.decryptAndHash(msg3.copyOfRange(offset, offset + NoiseXx.DH_KEY_LEN + NoiseXx.AEAD_TAG_LEN))
            offset += NoiseXx.DH_KEY_LEN + NoiseXx.AEAD_TAG_LEN

            val localEph = e ?: throw NoiseProtocolError("NoiseXX: missing responder ephemeral key")
            ss.mixKey(X25519.sharedSecret(localEph.privateKey, rs))
            ss.decryptAndHash(msg3.copyOfRange(offset, msg3.size))
            phase = NoisePhase.MSG3_SENT
        } catch (t: Throwable) {
            phase = NoisePhase.DEAD
            throw t
        }
    }

    fun split(): Pair<CipherState, CipherState> {
        requirePhase(phase, NoisePhase.MSG3_SENT, "split")
        phase = NoisePhase.SPLIT
        val (c1, c2) = ss.split()
        e = null
        s = null
        re = null
        return c2 to c1
    }

    fun handshakeHash(): ByteArray = ss.handshakeHash()
}
