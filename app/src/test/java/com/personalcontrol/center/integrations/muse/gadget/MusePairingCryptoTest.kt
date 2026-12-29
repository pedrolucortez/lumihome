package com.personalcontrol.center.integrations.muse.gadget

import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.put
import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.math.BigInteger
import java.security.AlgorithmParameters
import java.security.KeyFactory
import java.security.KeyPair
import java.security.interfaces.ECPrivateKey
import java.security.spec.ECGenParameterSpec
import java.security.spec.ECParameterSpec
import java.security.spec.ECPrivateKeySpec

class MusePairingCryptoTest {

    private data class Vector(
        val name: String,
        val nodeId: String,
        val policy: String,
        val expectedTranscriptHash: String,
        val expectedSessionSecretHex: String,
        val expectedMobileTxKeyHex: String,
        val expectedMobileRxKeyHex: String,
        val expectedSessionId: String,
        val expectedAad: String,
        val clientFinishedCiphertext: String,
        val clientFinishedTag: String,
    )

    // Official synthetic public vectors from meta/muse-gadget-sdk/linux/tests/vectors/link_pairing_v5.json
    private val mobilePubB64 = "BGsX0fLhLEJH-Lzm5WOkQPJ3A32BLeszoPShOUXYmMKWT-NC4v4af5uO5-tKfA-eFivOM1drMV7Oy7ZAaDe_UfU"
    private val devicePubB64 = "BHzyexiNA09-ilI4AwS1GsPAiWnid_IbNaYLSPxHZpl4B3dVENuO0EApPZrGn3Qw27p9reY86YIpngS3nSJ4c9E"
    private val mobileNonceB64 = "AAECAwQFBgcICQoLDA0ODw"
    private val deviceNonceB64 = "EBESExQVFhcYGRobHB0eHw"
    private val expectedEcdhHex = "7cf27b188d034f7e8a52380304b51ac3c08969e277f21b35a60b48fc47669978"

    private val vectors = listOf(
        Vector(
            name = "community_v5",
            nodeId = "homelink-000001",
            policy = "confirm_press",
            expectedTranscriptHash = "4JPG41T-py33iUwUikEuwGB9fRWtuCVZ487wR9rmf_0",
            expectedSessionSecretHex = "765930feefbf68342aad90474f513ae108ad4b2764c0e10e94ff492b7790a474",
            expectedMobileTxKeyHex = "ffe58d50a78cec08b78e220128da2f80913d66f865f24c14a4b21c00e2a96152",
            expectedMobileRxKeyHex = "2208c6d80caa35cd71a5d89ae5f1bf0856e01def5a5e23c82aba926847631e0c",
            expectedSessionId = "9ZhHd6Rbkqedw5ffaHFDBA",
            expectedAad = "hatch-link ble setup v1|9ZhHd6Rbkqedw5ffaHFDBA|m2d|0",
            clientFinishedCiphertext = "LO2pD7qlezotlO0Ouabt8DJxV9hOKXgbwZIOrDoxNh-MouF8",
            clientFinishedTag = "WLUUWnL6UoWRaJ5Wd5jXhw",
        ),
        Vector(
            name = "community_app_v5",
            nodeId = "homelink-000001",
            policy = "confirm_app",
            expectedTranscriptHash = "18Rs196tzddPGuj18pZ8rWObWYpwoDUIwocjnUASj_0",
            expectedSessionSecretHex = "560fa31813e6869852d75de6797b5a3221c2cfb5fddfefb87ceb7842d553e987",
            expectedMobileTxKeyHex = "ee25e7f1eb3c05cc8465634e5f634deed858862b1c4c35fa434dc926f7facaeb",
            expectedMobileRxKeyHex = "9abb2954b05e2f5f7112e9bfd41fd970602e27ed07453c1cff51f575de5d0b4e",
            expectedSessionId = "z0eNLGw5mczvD4a1F2ubSQ",
            expectedAad = "hatch-link ble setup v1|z0eNLGw5mczvD4a1F2ubSQ|m2d|0",
            clientFinishedCiphertext = "uwNX3KEkix5T6nWce3s2SKPPh-5E31x-UIHFSK6MpMUg562B",
            clientFinishedTag = "zT4kU6XK-rM7rvt3VEITLg",
        ),
        Vector(
            name = "community_gadget_v5",
            nodeId = "gadget-000001",
            policy = "confirm_press",
            expectedTranscriptHash = "2NckJ0IGsxPQ4g9th7FFUq1oIVXDozG6etaBUNs62CY",
            expectedSessionSecretHex = "617454eddf02eb84a27160d49e1435ac6fbfb6543fc1e505845f15a42801f249",
            expectedMobileTxKeyHex = "38426c2c353bcb039f76ea8d0a4ad41d629be901ef290a75098ab687713f1426",
            expectedMobileRxKeyHex = "945ad959696cdf1b5f6e70352ccf3684a8d3c09e2f165fb2ee77c8f0bca91e32",
            expectedSessionId = "4HPQsju8Cl8H-rU0oos3rw",
            expectedAad = "hatch-link ble setup v1|4HPQsju8Cl8H-rU0oos3rw|m2d|0",
            clientFinishedCiphertext = "bLVRZ2fU0Hc0Ba2sHkwIn3LFPqIkJxf1dQbSpmWDdYV2iq89",
            clientFinishedTag = "9Ifpr5gEbjdFkOvsRGpRfQ",
        ),
        Vector(
            name = "community_app_gadget_v5",
            nodeId = "gadget-000001",
            policy = "confirm_app",
            expectedTranscriptHash = "27SKEWpzZK00ZrQq6zUe1W2Idy3lOjJMFSKV6D4y2i4",
            expectedSessionSecretHex = "ae730c9593ce3c6abf776838bea4c6989a745d4a9a89c452e5d7f05d916a5446",
            expectedMobileTxKeyHex = "e033245f7ea3e1100cd630157578d84a4bb1c45464d79d60e7da06e5f3d1e06e",
            expectedMobileRxKeyHex = "65d2fb0eedf91d7c72527a97530fe96103ca85c4a3495bd944e74c31d548d8c2",
            expectedSessionId = "nvTyapSqQyZdB05npJn8Hw",
            expectedAad = "hatch-link ble setup v1|nvTyapSqQyZdB05npJn8Hw|m2d|0",
            clientFinishedCiphertext = "3M6fs3n6CsoKHYqTwICzefAmxtmWQpcxPDEscMbMsODAzADA",
            clientFinishedTag = "q9aJrjbfUkpsijVR5qLiaQ",
        ),
    )

    private val p256Params: ECParameterSpec by lazy {
        AlgorithmParameters.getInstance("EC").apply {
            init(ECGenParameterSpec("secp256r1"))
        }.getParameterSpec(ECParameterSpec::class.java)
    }

    private fun p256PrivateKey(scalar: Long): ECPrivateKey {
        val spec = ECPrivateKeySpec(BigInteger.valueOf(scalar), p256Params)
        return KeyFactory.getInstance("EC").generatePrivate(spec) as ECPrivateKey
    }

    @Test
    fun officialVectorsMatchByteForByte() {
        val mobilePub = MusePairingCrypto.decodeUncompressedP256Point(MusePairingCrypto.b64UrlDecode(mobilePubB64))
        val devicePub = MusePairingCrypto.decodeUncompressedP256Point(MusePairingCrypto.b64UrlDecode(devicePubB64))
        val mobileNonce = MusePairingCrypto.b64UrlDecode(mobileNonceB64)
        val deviceNonce = MusePairingCrypto.b64UrlDecode(deviceNonceB64)

        val ecdhFromDevice = MusePairingCrypto.p256Ecdh(p256PrivateKey(2L), mobilePub)
        val ecdhFromMobile = MusePairingCrypto.p256Ecdh(p256PrivateKey(1L), devicePub)
        assertEquals(expectedEcdhHex, ecdhFromDevice.toHex())
        assertEquals(expectedEcdhHex, ecdhFromMobile.toHex())

        for (v in vectors) {
            val transcript = MusePairingCrypto.buildTranscript(
                community = true,
                authEpoch = 0,
                policy = v.policy,
                deviceId = "hatch-link:02:00:00:00:00:01",
                nodeId = v.nodeId,
                mac = "02:00:00:00:00:01",
                firmwareVersion = "1.0.0",
                mobilePub = mobilePubB64,
                devicePub = devicePubB64,
                mobileNonce = mobileNonceB64,
                deviceNonce = deviceNonceB64,
            )
            val hash = MusePairingCrypto.sha256(transcript.encodeToByteArray())
            assertEquals("${v.name} transcript_hash", v.expectedTranscriptHash, MusePairingCrypto.b64UrlEncode(hash))

            val keys = MusePairingCrypto.deriveSessionKeys(ecdhFromDevice, mobileNonce, deviceNonce, hash)
            assertEquals("${v.name} session_secret", v.expectedSessionSecretHex, keys.sessionSecret.toHex())
            assertEquals("${v.name} mobile_tx", v.expectedMobileTxKeyHex, keys.mobileTxKey.toHex())
            assertEquals("${v.name} mobile_rx", v.expectedMobileRxKeyHex, keys.mobileRxKey.toHex())
            val sessionIdB64 = MusePairingCrypto.b64UrlEncode(keys.sessionId)
            assertEquals("${v.name} session_id", v.expectedSessionId, sessionIdB64)

            val aad = MusePairingCrypto.recordAad(sessionIdB64, MusePairingCrypto.DIR_TO_DEVICE, 0L)
            assertEquals("${v.name} aad", v.expectedAad, aad.decodeToString())

            val ct = MusePairingCrypto.b64UrlDecode(v.clientFinishedCiphertext)
            val tag = MusePairingCrypto.b64UrlDecode(v.clientFinishedTag)
            val plaintext = MusePairingCrypto.aesGcmDecrypt(
                key = keys.mobileTxKey,
                nonce = MusePairingCrypto.recordNonce(MusePairingCrypto.DIR_TO_DEVICE, 0L),
                ciphertextWithTag = ct + tag,
                aad = aad,
            )
            assertEquals("${v.name} client_finished", """{"action":"pairing_client_finished"}""", plaintext.decodeToString())
        }
    }

    @Test
    fun pairingSessionConfirmsCommunityAppVectorEndToEnd() {
        val deviceKp = KeyPair(
            MusePairingCrypto.decodeUncompressedP256Point(MusePairingCrypto.b64UrlDecode(devicePubB64)),
            p256PrivateKey(2L),
        )
        val vector = vectors.first { it.name == "community_app_gadget_v5" }
        val session = PairingSession(
            nodeId = "gadget-000001",
            deviceId = "hatch-link:02:00:00:00:00:01",
            mac = "02:00:00:00:00:01",
            firmwareVersion = "1.0.0",
            sdkToken = "mgst_" + "a".repeat(42) + "A",
            generateKeyPair = { deviceKp },
            randomBytes = { MusePairingCrypto.b64UrlDecode(deviceNonceB64) },
        )

        val ready = session.handleHello(buildJsonObject {
            put("action", "pairing_client_hello")
            put("version", 5)
            put("pairing_auth", "none")
            put("pairing_policy", "confirm_app")
            put("mobile_pub", mobilePubB64)
            put("mobile_nonce", mobileNonceB64)
        })
        assertEquals(vector.expectedSessionId, ready["session_id"]?.toString()?.trim('"'))
        assertEquals(vector.expectedTranscriptHash, ready["transcript_hash"]?.toString()?.trim('"'))

        val decrypted = session.decrypt(buildJsonObject {
            put("session_id", vector.expectedSessionId)
            put("counter", "0")
            put("ciphertext", vector.clientFinishedCiphertext)
            put("tag", vector.clientFinishedTag)
        })
        assertEquals("""{"action":"pairing_client_finished"}""", decrypted)

        val gen = session.handleClientFinished(buildJsonObject { put("action", "pairing_client_finished") })
        assertTrue(gen > 0)
        assertTrue(session.confirmed)

        val statusEnv = session.encryptStatus("pairing_confirmed", gen)
        assertNotNull(statusEnv)
    }

    @Test
    fun bleFramingChunksAndReassembles() {
        val original = ByteArray(512) { (it * 31).toByte() }
        val chunks = MuseBleFraming.encodeChunks(original, mtu = 23)
        assertTrue(chunks.size > 1)
        assertTrue(chunks.all { it.size <= 20 && it[0] == MuseBleFraming.CHUNK_MAGIC })

        val assembler = ChunkAssembler()
        var result: ByteArray? = null
        chunks.forEachIndexed { idx, pkt ->
            val out = assembler.feed(pkt)
            if (idx < chunks.lastIndex) assertNull(out) else result = out
        }
        assertArrayEquals(original, result)

        // Unchunked packet passes straight through.
        val raw = """{"action":"get_device_info"}""".encodeToByteArray()
        assertArrayEquals(raw, assembler.feed(raw))
    }

    @Test
    fun identityAndServerHostsRules() {
        val mac = MuseIdentity.generateMac { byteArrayOf(0xFF.toByte(), 0x12, 0x34, 0xAB.toByte(), 0xCD.toByte(), 0xEF.toByte()) }
        assertEquals("fe:12:34:ab:cd:ef", mac)
        val id = MuseIdentity(mac)
        assertEquals("gadget-abcdef", id.setupNodeId)
        assertEquals("hatch-link:fe:12:34:ab:cd:ef", id.deviceId)
        assertEquals("MuseGadgetABCDEF", id.bleName)

        assertTrue(MuseServerHosts.isApiAllowed("https://api.muse.ai"))
        assertTrue(MuseServerHosts.isApiAllowed("https://hatch-api.meta.ai"))
        assertTrue(MuseServerHosts.isApiAllowed(""))
        assertFalse(MuseServerHosts.isApiAllowed("https://evil.example"))
        assertTrue(MuseServerHosts.isNoiseAllowed("hatch.metaaivm.com"))
        assertFalse(MuseServerHosts.isNoiseAllowed("hatch.metaaivm.com.evil.example"))

        val validSdk = "mgst_" + "Ab09_-".repeat(7) + "A"
        assertTrue(MuseServerHosts.isValidSdkToken(validSdk))
        assertFalse(MuseServerHosts.isValidSdkToken("mgst_short"))
        assertFalse(MuseServerHosts.isValidSdkToken("wrong_" + "a".repeat(42) + "A"))
    }

    private fun ByteArray.toHex(): String = joinToString("") { "%02x".format(it.toInt() and 0xFF) }
}
