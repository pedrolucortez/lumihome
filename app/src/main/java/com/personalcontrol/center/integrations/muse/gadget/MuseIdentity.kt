package com.personalcontrol.center.integrations.muse.gadget

import kotlinx.serialization.Serializable
import java.security.SecureRandom

/**
 * Stable gadget identity matching meta/muse-gadget-sdk `identity.py`.
 * Uses a random locally-administered unicast MAC persisted in SecureCredentialStore.
 */
data class MuseIdentity(
    val mac: String,
    val pairedNodeId: String? = null,
) {
    val suffix: String
        get() = mac.replace(":", "").takeLast(6).lowercase()

    val setupNodeId: String
        get() = "$NODE_ID_PREFIX$suffix"

    val nodeId: String
        get() = pairedNodeId?.takeIf { NODE_ID_REGEX.matches(it) } ?: setupNodeId

    val deviceId: String
        get() = "hatch-link:$mac"

    val bleName: String
        get() = "$BLE_NAME_PREFIX${suffix.uppercase()}"

    fun forPairing(pairing: MusePairingData?): MuseIdentity =
        copy(pairedNodeId = pairing?.nodeId?.takeIf { NODE_ID_REGEX.matches(it) })

    companion object {
        const val NODE_ID_PREFIX = "gadget-"
        const val BLE_NAME_PREFIX = "MuseGadget"
        const val VM_ID_MAX = 64

        val MAC_REGEX = Regex("^[0-9a-f]{2}(:[0-9a-f]{2}){5}$")
        val NODE_ID_REGEX = Regex("^[a-z0-9][a-z0-9_-]{0,63}$")

        fun generateMac(randomBytes: (Int) -> ByteArray = defaultRandomBytes): String {
            val octets = randomBytes(6).copyOf()
            require(octets.size == 6) { "Expected 6 random bytes for MAC" }
            // Unicast, locally administered.
            octets[0] = ((octets[0].toInt() and 0xFC) or 0x02).toByte()
            return octets.joinToString(":") { "%02x".format(it.toInt() and 0xFF) }
        }

        fun normalizePreferredVmId(value: String?): String {
            if (value.isNullOrEmpty() || value.length > VM_ID_MAX) return ""
            return if (value.all { it in '!'..'~' }) value else ""
        }

        private val defaultRandom = SecureRandom()
        private val defaultRandomBytes: (Int) -> ByteArray = { count ->
            ByteArray(count).also(defaultRandom::nextBytes)
        }
    }
}

@Serializable
data class MusePairingData(
    val accessToken: String,
    val refreshToken: String,
    val nodeId: String,
    val username: String = "",
    val apiUrl: String = "",
    val apiUrlV2: String = "",
    val noiseHost: String = "",
    val preferredVmId: String = "",
    val refreshedAtMs: Long = 0L,
)
