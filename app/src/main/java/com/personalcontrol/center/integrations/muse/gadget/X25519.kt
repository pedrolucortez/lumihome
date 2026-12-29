package com.personalcontrol.center.integrations.muse.gadget

import java.math.BigInteger
import java.security.MessageDigest
import java.security.SecureRandom

data class X25519KeyPair(
    val privateKey: ByteArray,
    val publicKey: ByteArray,
)

/**
 * Pure Kotlin RFC 7748 X25519 implementation so Noise XX works identically on
 * Android API 31+ and JVM unit tests (JCA X25519 requires API 33+).
 */
object X25519 {
    const val KEY_LEN = 32

    private val P: BigInteger = BigInteger.ONE.shiftLeft(255).subtract(BigInteger.valueOf(19))
    private val P_MINUS_2: BigInteger = P.subtract(BigInteger.valueOf(2))
    private val A24: BigInteger = BigInteger.valueOf(121665)
    private val BASE_POINT = ByteArray(32).apply { this[0] = 9 }
    private val ALL_ZEROS_32 = ByteArray(32)

    val LOW_ORDER_POINTS: List<ByteArray> = listOf(
        ByteArray(32),
        ByteArray(32).apply { this[0] = 1 },
        hex("e0eb7a7c3b41b8ae1656e3faf19fc46ada098deb9c32b1fd866205165f49b800"),
        hex("5f9c95bca3508c24b1d0b1559c83ef5b04445cc4581c8e86d8224eddd09f1157"),
        hex("ecffffffffffffffffffffffffffffffffffffffffffffffffffffffffffff7f"),
        hex("edffffffffffffffffffffffffffffffffffffffffffffffffffffffffffff7f"),
        hex("eeffffffffffffffffffffffffffffffffffffffffffffffffffffffffffff7f"),
    )

    fun generateKeyPair(random: SecureRandom = SecureRandom()): X25519KeyPair {
        val priv = ByteArray(KEY_LEN).also(random::nextBytes)
        val clamped = clampScalar(priv)
        val pub = scalarMult(clamped, BASE_POINT)
        return X25519KeyPair(privateKey = clamped, publicKey = pub)
    }

    fun publicFromPrivate(privateKey: ByteArray): ByteArray {
        require(privateKey.size == KEY_LEN) { "X25519 private key must be 32 bytes" }
        return scalarMult(privateKey, BASE_POINT)
    }

    fun sharedSecret(privateKey: ByteArray, peerPublicKey: ByteArray): ByteArray {
        require(privateKey.size == KEY_LEN) { "X25519 private key must be 32 bytes" }
        require(peerPublicKey.size == KEY_LEN) { "X25519 public key must be 32 bytes" }
        for (lowOrder in LOW_ORDER_POINTS) {
            if (MessageDigest.isEqual(peerPublicKey, lowOrder)) {
                throw NoiseProtocolError("x25519: rejected low-order public key")
            }
        }
        val shared = scalarMult(privateKey, peerPublicKey)
        if (MessageDigest.isEqual(shared, ALL_ZEROS_32)) {
            throw NoiseProtocolError("x25519: DH produced all-zeros output")
        }
        return shared
    }

    /** Raw RFC 7748 X25519(k, u) without rejecting low-order points (useful for RFC test vectors). */
    fun scalarMult(scalar: ByteArray, uCoordinate: ByteArray): ByteArray {
        require(scalar.size == KEY_LEN && uCoordinate.size == KEY_LEN) {
            "X25519 inputs must be 32 bytes"
        }
        val kBytes = clampScalar(scalar)
        val uBytes = uCoordinate.copyOf()
        // RFC 7748 §5: mask the most significant bit of u.
        uBytes[31] = (uBytes[31].toInt() and 0x7F).toByte()

        val k = decodeLittleEndian(kBytes)
        val x1 = decodeLittleEndian(uBytes).mod(P)
        var x2 = BigInteger.ONE
        var z2 = BigInteger.ZERO
        var x3 = x1
        var z3 = BigInteger.ONE
        var swap = 0

        for (t in 254 downTo 0) {
            val kt = if (k.testBit(t)) 1 else 0
            swap = swap xor kt
            if (swap != 0) {
                val tx = x2; x2 = x3; x3 = tx
                val tz = z2; z2 = z3; z3 = tz
            }
            swap = kt

            val a = x2.add(z2).mod(P)
            val aa = a.multiply(a).mod(P)
            val b = x2.subtract(z2).mod(P)
            val bb = b.multiply(b).mod(P)
            val e = aa.subtract(bb).mod(P)
            val c = x3.add(z3).mod(P)
            val d = x3.subtract(z3).mod(P)
            val da = d.multiply(a).mod(P)
            val cb = c.multiply(b).mod(P)
            val daPlusCb = da.add(cb).mod(P)
            val daMinusCb = da.subtract(cb).mod(P)
            x3 = daPlusCb.multiply(daPlusCb).mod(P)
            z3 = x1.multiply(daMinusCb.multiply(daMinusCb).mod(P)).mod(P)
            x2 = aa.multiply(bb).mod(P)
            z2 = e.multiply(aa.add(A24.multiply(e)).mod(P)).mod(P)
        }
        if (swap != 0) {
            val tx = x2; x2 = x3; x3 = tx
            val tz = z2; z2 = z3; z3 = tz
        }
        val res = x2.multiply(z2.modPow(P_MINUS_2, P)).mod(P)
        return encodeLittleEndian32(res)
    }

    private fun clampScalar(input: ByteArray): ByteArray = input.copyOf().also {
        it[0] = (it[0].toInt() and 248).toByte()
        it[31] = ((it[31].toInt() and 127) or 64).toByte()
    }

    private fun decodeLittleEndian(bytes: ByteArray): BigInteger {
        val be = ByteArray(bytes.size)
        for (i in bytes.indices) be[i] = bytes[bytes.size - 1 - i]
        return BigInteger(1, be)
    }

    private fun encodeLittleEndian32(value: BigInteger): ByteArray {
        val out = ByteArray(KEY_LEN)
        val be = value.toByteArray()
        var src = be.size - 1
        var dst = 0
        while (src >= 0 && dst < KEY_LEN) {
            out[dst++] = be[src--]
        }
        return out
    }

    private fun hex(s: String): ByteArray {
        val out = ByteArray(s.length / 2)
        for (i in out.indices) {
            out[i] = s.substring(i * 2, i * 2 + 2).toInt(16).toByte()
        }
        return out
    }
}
