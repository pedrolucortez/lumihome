package com.personalcontrol.center.integrations.muse.gadget

import android.util.Log
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.launch
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.buildJsonArray
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.put

data class MuseProvisionCredentials(
    val accessToken: String,
    val refreshToken: String,
    val username: String,
    val apiUrl: String,
    val apiUrlV2: String,
    val noiseHost: String,
    val preferredVmId: String,
)

class MuseProvisionFailed(val status: String) : Exception(status)

/**
 * Pure Kotlin port of meta/muse-gadget-sdk `ble_setup.py`.
 */
class MuseBleSetupController(
    private val pairing: PairingSession,
    private val identity: MuseIdentity,
    private val version: String,
    private val transport: MuseBleTransport,
    private val isOnline: () -> Boolean,
    private val onProgress: (String) -> Unit,
    private val onProvision: suspend (MuseProvisionCredentials, commit: (() -> Boolean) -> Boolean) -> Unit,
    private val onComplete: () -> Unit,
) {
    private val json = Json { ignoreUnknownKeys = true; explicitNulls = false }
    private val assembler = ChunkAssembler()
    private val inbox = Channel<ByteArray>(capacity = Channel.UNLIMITED)
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private val txLock = Any()
    private val stateLock = Any()
    private var plaintextBlocked = false
    private var provisioning = false

    fun start() {
        scope.launch {
            for (message in inbox) {
                try {
                    handleMessage(message, decrypted = false)
                } catch (e: Exception) {
                    Log.w(TAG, "setup command failed: ${e.javaClass.simpleName}")
                }
            }
        }
    }

    fun stop() {
        inbox.close()
        scope.cancel()
    }

    fun onWrite(packet: ByteArray) {
        val reassembled = assembler.feed(packet) ?: return
        inbox.trySend(reassembled)
    }

    fun onDisconnect() {
        assembler.reset()
        synchronized(stateLock) {
            plaintextBlocked = false
        }
        pairing.reset()
        onProgress("Aguardando app Muse (${identity.bleName})…")
    }

    private fun handleMessage(raw: ByteArray, decrypted: Boolean) {
        val command = runCatching {
            json.parseToJsonElement(raw.decodeToString()) as? JsonObject
        }.getOrNull()
        if (command == null) {
            sendStatus("error_invalid_command")
            return
        }
        val action = command.stringField("action")
        val blocked = synchronized(stateLock) { plaintextBlocked }

        when {
            !decrypted && action == "pairing_client_hello" -> handleHello(command)
            !decrypted && action == "pairing_encrypted" -> handleRecord(command)
            action == "get_device_info" -> sendJson(deviceInfo())
            !decrypted && blocked -> Log.w(TAG, "plaintext ignored after pairing started: $action")
            !decrypted && action in SENSITIVE_ACTIONS -> sendStatus("error_encryption_required")
            decrypted && action == "pairing_client_finished" -> handleClientFinished(command)
            decrypted && action in SENSITIVE_ACTIONS && !pairing.confirmed ->
                sendStatus("error_pairing_confirm_required")
            decrypted && action == "wifi_scan" -> handleWifiScan()
            decrypted && action == "provision_v2" -> handleProvision(command)
            else -> sendStatus("error_unknown_action")
        }
    }

    private fun deviceInfo(): JsonObject {
        val pairingFields = pairing.deviceInfoFields()
        return buildJsonObject {
            put("type", "device_info")
            put("node_id", identity.setupNodeId)
            put("version", version)
            pairingFields.forEach { (k, v) -> put(k, v) }
            put("build_sha", "")
            put("network_ready", isOnline())
        }
    }

    private fun handleHello(command: JsonObject) {
        val ready = try {
            pairing.handleHello(command)
        } catch (err: PairingError) {
            sendStatus(err.status)
            return
        }
        synchronized(stateLock) { plaintextBlocked = true }
        onProgress("Handshake criptografado iniciado…")
        sendJson(ready)
    }

    private fun handleRecord(envelope: JsonObject) {
        val plaintext = try {
            pairing.decrypt(envelope)
        } catch (err: PairingError) {
            sendStatus(err.status)
            transport.disconnect(DISCONNECT_AFTER_ERROR_MS)
            return
        }
        handleMessage(plaintext.encodeToByteArray(), decrypted = true)
    }

    private fun handleClientFinished(command: JsonObject) {
        val generation = pairing.handleClientFinished(command)
        if (generation == 0) {
            sendStatus("error_pairing_decrypt")
            transport.disconnect(DISCONNECT_AFTER_ERROR_MS)
            return
        }
        onProgress("Conexão segura confirmada. Aguardando credenciais…")
        sendStatus("pairing_confirmed", generation)
    }

    private fun handleWifiScan() {
        val online = isOnline()
        val payload = buildJsonObject {
            put("type", "wifi_scan_result")
            put("networks", buildJsonArray {
                if (online) {
                    add(
                        buildJsonObject {
                            put("ssid", "Wi-Fi Conectado")
                            put("rssi", -50)
                            put("security", "WPA2")
                            put("connected", true)
                        },
                    )
                }
            })
        }
        sendEncryptedJson(payload)
    }

    private fun handleProvision(command: JsonObject) {
        val ssid = command["ssid"]
        val password = command["password"]
        val accessToken = command.stringField("access_token")
        val refreshToken = command.stringField("refresh_token")
        val tokenType = command.stringField("token_type")

        if (ssid !is JsonPrimitive || !ssid.isString ||
            password !is JsonPrimitive || !password.isString ||
            accessToken.isEmpty() || refreshToken.isEmpty() || tokenType != "device"
        ) {
            sendStatus("error_missing_credentials")
            return
        }

        val apiUrl = command.stringField("api_url")
        val apiUrlV2 = command.stringField("api_url_v2")
        val noiseHost = command.stringField("noise_host")
        if (!MuseServerHosts.isApiAllowed(apiUrl) ||
            !MuseServerHosts.isApiAllowed(apiUrlV2) ||
            !MuseServerHosts.isNoiseAllowed(noiseHost)
        ) {
            sendStatus("error_invalid_host")
            return
        }

        var generation = 0
        val refusal: String? = synchronized(stateLock) {
            if (provisioning) {
                "error_operation_in_progress"
            } else {
                generation = pairing.markProvisioning()
                if (generation == 0) {
                    "error_pairing_confirm_required"
                } else {
                    provisioning = true
                    null
                }
            }
        }
        if (refusal != null) {
            sendStatus(refusal)
            return
        }

        val creds = MuseProvisionCredentials(
            accessToken = accessToken,
            refreshToken = refreshToken,
            username = command.stringField("username"),
            apiUrl = apiUrl,
            apiUrlV2 = apiUrlV2,
            noiseHost = noiseHost,
            preferredVmId = MuseIdentity.normalizePreferredVmId(command.stringField("preferred_vm_id")),
        )

        scope.launch {
            runProvision(creds, generation)
        }
    }

    private suspend fun runProvision(creds: MuseProvisionCredentials, generation: Int) {
        try {
            onProgress("Verificando rede…")
            sendStatus("wifi_connecting", generation)
            if (!isOnline()) {
                pairing.extendProvisioning(generation)
                sendStatus("wifi_failed", generation)
                onProgress("Sem internet no painel. Conecte ao Wi-Fi e tente novamente.")
                return
            }
            sendStatus("wifi_connected", generation)
            onProgress("Validando conta Muse…")

            try {
                onProvision(creds) { save -> pairing.commitProvisioning(generation, save) }
            } catch (err: MuseProvisionFailed) {
                sendStatus(err.status, generation)
                transport.disconnect(500L)
                onProgress("Falha no pareamento: ${err.status}")
                return
            }
            sendStatus("auth_ok", generation)
            onProgress("Pareamento concluído!")
            onComplete()
        } finally {
            synchronized(stateLock) { provisioning = false }
        }
    }

    private fun sendStatus(status: String, generation: Int = 0) {
        synchronized(txLock) {
            val envelope = pairing.encryptStatus(status, generation)
            if (envelope != null) {
                sendLocked(envelope.toString())
                return
            }
            val blocked = synchronized(stateLock) { plaintextBlocked }
            if (generation != 0 || blocked || status !in PLAINTEXT_STATUSES) return
            transport.sendPackets(listOf(status.encodeToByteArray()))
        }
    }

    private fun sendJson(obj: JsonObject) {
        synchronized(txLock) {
            sendLocked(obj.toString())
        }
    }

    private fun sendEncryptedJson(obj: JsonObject, generation: Int = 0) {
        synchronized(txLock) {
            val envelope = pairing.encryptJson(obj.toString(), generation) ?: return
            sendLocked(envelope.toString())
        }
    }

    private fun sendLocked(text: String) {
        val packets = MuseBleFraming.encodeChunks(text.encodeToByteArray(), transport.currentMtu())
        transport.sendPackets(packets)
    }

    private fun JsonObject.stringField(key: String): String =
        (this[key] as? JsonPrimitive)?.takeIf { it.isString }?.contentOrNull.orEmpty()

    companion object {
        private const val TAG = "MuseBleSetup"
        private const val DISCONNECT_AFTER_ERROR_MS = 300L
        private val SENSITIVE_ACTIONS = setOf(
            "provision", "provision_v2", "wifi_scan", "ota", "device.ota",
            "unpair", "set_wifi", "set_auth",
        )
        private val PLAINTEXT_STATUSES = setOf(
            "error_encryption_required",
            "error_pairing_invalid_hello",
            "error_pairing_unavailable",
            "error_pairing_decrypt",
        )
    }
}
