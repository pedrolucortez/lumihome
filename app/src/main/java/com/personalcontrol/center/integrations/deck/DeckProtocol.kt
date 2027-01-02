package com.personalcontrol.center.integrations.deck

import com.personalcontrol.center.integrations.muse.gadget.MusePairingCrypto
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.jsonPrimitive
import kotlinx.serialization.json.put
import java.io.DataInputStream
import java.io.DataOutputStream
import java.io.IOException
import java.io.InputStream
import java.io.OutputStream
import java.nio.ByteBuffer
import java.security.GeneralSecurityException
import java.security.KeyPair
import java.security.interfaces.ECPublicKey
import java.util.Base64
import javax.crypto.SecretKeyFactory
import javax.crypto.spec.PBEKeySpec

/**
 * Protocolo com o companion do Mac (integrations/mac-companion). Espelha DeckCrypto.swift:
 * P-256 efêmero + segredo compartilhado (chave do pareamento ou código), HKDF-SHA256 e AES-256-GCM
 * com um contador por direção. Mudou aqui, mude lá — os vetores dos testes são os mesmos.
 */
@Serializable
enum class DeckActionType {
    @SerialName("open_app") OPEN_APP,
    @SerialName("media_play_pause") PLAY_PAUSE,
    @SerialName("media_next") NEXT,
    @SerialName("media_previous") PREVIOUS,
    @SerialName("mute") MUTE,
    @SerialName("volume_up") VOLUME_UP,
    @SerialName("volume_down") VOLUME_DOWN,
    @SerialName("lock") LOCK,
    @SerialName("switch_app") SWITCH_APP,
    @SerialName("run_shortcut") RUN_SHORTCUT,
    @SerialName("open_chrome_tab") OPEN_CHROME_TAB,
    @SerialName("open_chrome_bookmark") OPEN_CHROME_BOOKMARK,
    @SerialName("locate_device") LOCATE_DEVICE,
    @SerialName("info") INFO,
}

@Serializable
data class DeckMacState(
    val volume: Int? = null,
    val muted: Boolean? = null,
    val front: String? = null,
    val running: List<String> = emptyList(),
    val time: String? = null,
    val battery: Int? = null,
)

@Serializable
data class DeckListItem(val id: String, val name: String, val icon: String? = null)

@Serializable
private data class ServerHello(
    val v: Int = 0,
    val eph: String = "",
    val mac: String = "",
    val name: String = "",
    val error: String? = null,
)

internal val DeckJson = Json { ignoreUnknownKeys = true; explicitNulls = false }

/** O Mac respondeu, mas não aceitou: "unknown_device" ou "pairing_closed". */
class DeckRefusedException(val reason: String) : IOException("Recusado: $reason")

/** A outra ponta não provou conhecer o segredo. */
class DeckAuthException : IOException("Credencial não confere")

internal class DeckChannel(private val sendKey: ByteArray, private val receiveKey: ByteArray) {
    private var sent = 0L
    private var received = 0L

    fun seal(plain: ByteArray): ByteArray =
        MusePairingCrypto.aesGcmEncrypt(sendKey, nonce(sent++), plain, EMPTY)

    fun open(sealed: ByteArray): ByteArray = try {
        MusePairingCrypto.aesGcmDecrypt(receiveKey, nonce(received), sealed, EMPTY).also { received++ }
    } catch (_: GeneralSecurityException) {
        throw DeckAuthException()
    }

    private fun nonce(counter: Long): ByteArray = ByteBuffer.allocate(12).putInt(0).putLong(counter).array()

    private companion object { val EMPTY = ByteArray(0) }
}

internal object DeckProtocol {
    const val DEFAULT_PORT = 47800
    private const val MAX_FRAME = 256 * 1024
    private const val PAIRING_ITERATIONS = 100_000
    private const val CODE_ALPHABET = "23456789ABCDEFGHJKLMNPQRSTUVWXYZ"
    const val CODE_LENGTH = 8

    fun normalizeCode(text: String): String = text.uppercase().filter { it in CODE_ALPHABET }

    fun pairingSecret(code: String, transcript: ByteArray): ByteArray =
        SecretKeyFactory.getInstance("PBKDF2WithHmacSHA256")
            .generateSecret(PBEKeySpec(normalizeCode(code).toCharArray(), transcript, PAIRING_ITERATIONS, 256))
            .encoded

    fun transcript(clientHello: ByteArray, serverHello: ByteArray): ByteArray = MusePairingCrypto.sha256(
        int32(clientHello.size), clientHello, int32(serverHello.size), serverHello,
    )

    fun clientChannel(
        keys: KeyPair,
        serverEphemeral: ByteArray,
        clientHello: ByteArray,
        serverHello: ByteArray,
        secret: (ByteArray) -> ByteArray,
    ): DeckChannel {
        val shared = MusePairingCrypto.p256Ecdh(
            keys.private, MusePairingCrypto.decodeUncompressedP256Point(serverEphemeral))
        val transcript = transcript(clientHello, serverHello)
        val material = shared + secret(transcript)
        fun key(direction: String) =
            MusePairingCrypto.hkdfSha256(material, transcript, "lumideck/1 $direction".encodeToByteArray(), 32)
        return DeckChannel(sendKey = key("c2s"), receiveKey = key("s2c"))
    }

    fun writeFrame(output: DataOutputStream, payload: ByteArray) {
        // Um único write evita dois pacotes por comando.
        output.write(int32(payload.size) + payload)
        output.flush()
    }

    fun readFrame(input: DataInputStream): ByteArray {
        val size = input.readInt()
        if (size !in 1..MAX_FRAME) throw IOException("Quadro inválido")
        return ByteArray(size).also(input::readFully)
    }

    private fun int32(value: Int): ByteArray = ByteBuffer.allocate(4).putInt(value).array()
}

/** Conexão já cifrada. Chamadas bloqueantes: use em Dispatchers.IO. */
internal class DeckLink private constructor(
    private val input: DataInputStream,
    private val output: DataOutputStream,
    private val channel: DeckChannel,
    val macId: String,
    val macName: String,
) {
    /** O contador do nonce e a ordem no fio precisam andar juntos. */
    @Synchronized
    fun send(message: JsonObject) =
        DeckProtocol.writeFrame(output, channel.seal(message.toString().encodeToByteArray()))

    fun receive(): JsonObject =
        DeckJson.parseToJsonElement(channel.open(DeckProtocol.readFrame(input)).decodeToString()) as? JsonObject
            ?: throw IOException("Mensagem inválida")

    companion object {
        fun open(
            input: InputStream,
            output: OutputStream,
            mode: String,
            deviceId: String,
            expectedMacId: String? = null,
            secret: (ByteArray) -> ByteArray,
        ): DeckLink {
            val dataIn = DataInputStream(input.buffered())
            val dataOut = DataOutputStream(output)
            val keys = MusePairingCrypto.generateP256KeyPair()
            val clientHello = buildJsonObject {
                put("v", 1)
                put("mode", mode)
                put("device", deviceId)
                put("eph", Base64.getEncoder().encodeToString(
                    MusePairingCrypto.encodeUncompressedP256Point(keys.public as ECPublicKey)))
            }.toString().encodeToByteArray()
            DeckProtocol.writeFrame(dataOut, clientHello)
            val serverBytes = DeckProtocol.readFrame(dataIn)
            val channel: DeckChannel
            val hello: ServerHello
            try {
                hello = DeckJson.decodeFromString(ServerHello.serializer(), serverBytes.decodeToString())
                hello.error?.let { throw DeckRefusedException(it) }
                if (hello.v != 1) throw IOException("Versão incompatível do Lumi Deck")
                if (expectedMacId != null && hello.mac != expectedMacId) throw IOException("Outro Mac neste endereço")
                channel = DeckProtocol.clientChannel(
                    keys, Base64.getDecoder().decode(hello.eph), clientHello, serverBytes, secret)
            } catch (error: IllegalArgumentException) { // inclui SerializationException
                throw IOException("Resposta inválida do Mac", error)
            } catch (error: GeneralSecurityException) {
                throw IOException("Resposta inválida do Mac", error)
            }
            return DeckLink(dataIn, dataOut, channel, hello.mac, hello.name)
        }
    }
}

internal fun JsonObject.string(key: String): String? = this[key]?.jsonPrimitive?.contentOrNull
