package com.personalcontrol.center.integrations.deck

import com.personalcontrol.center.integrations.muse.gadget.MusePairingCrypto
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.put
import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertThrows
import org.junit.Assume.assumeTrue
import org.junit.Test
import java.math.BigInteger
import java.net.Socket
import java.security.KeyFactory
import java.security.KeyPair
import java.security.interfaces.ECPublicKey
import java.security.spec.ECPrivateKeySpec
import java.util.UUID

class DeckProtocolTest {
    private fun hex(text: String) = text.chunked(2).map { it.toInt(16).toByte() }.toByteArray()
    private fun ByteArray.hex() = joinToString("") { "%02x".format(it) }

    private val tabletPublic = hex("04dad0b65394221cf9b051e1feca5787d098dfe637fc90b9ef945d0c3772581180" +
        "5271a0461cdb8252d61f1c456fa3e59ab1f45b33accf5f58389e0577b8990bb3")
    private val macPublic = hex("04d12dfb5289c8d4f81208b70270398c342296970a0bccb74c736fc7554494bf63" +
        "56fbf3ca366cc23e8157854c13c58d6aac23f046ada30f8353e74f33039872ab")

    /** Chaves da RFC 5903; os mesmos valores estão em DeckCoreTests.swift. */
    private fun channel(code: String = "ABCD-EFGH"): DeckChannel {
        val public = MusePairingCrypto.decodeUncompressedP256Point(tabletPublic)
        val private = KeyFactory.getInstance("EC").generatePrivate(ECPrivateKeySpec(
            BigInteger("c88f01f510d9ac3f70a292daa2316de544e9aab8afe84049c62a9c57862d1433", 16),
            (public as ECPublicKey).params))
        return DeckProtocol.clientChannel(KeyPair(public, private), macPublic,
            "client-hello".encodeToByteArray(), "server-hello".encodeToByteArray()) { DeckProtocol.pairingSecret(code, it) }
    }

    @Test
    fun `vetores compartilhados com o Mac`() {
        assertEquals(TABLET_SEALED, channel().seal("ola".encodeToByteArray()).hex())
        assertArrayEquals("ola".encodeToByteArray(), channel().open(hex(MAC_SEALED)))
    }

    @Test
    fun `codigo errado e mensagem repetida sao recusados`() {
        assertThrows(DeckAuthException::class.java) { channel("ABCD-EFGJ").open(hex(MAC_SEALED)) }
        val channel = channel()
        channel.open(hex(MAC_SEALED))
        assertThrows(DeckAuthException::class.java) { channel.open(hex(MAC_SEALED)) }
    }

    @Test
    fun `espera entre tentativas cresce e para em 15 segundos`() {
        assertEquals(listOf(1_000L, 2_000L, 4_000L, 8_000L, 15_000L, 15_000L), (1..6).map(DeckClient::retryDelayMs))
    }

    /** Roda só com o deck-dev-server aberto: DECK_DEV_SERVER=host:porta:codigo. */
    @Test
    fun `pareia e comanda o servidor Swift`() {
        val (host, port, code) = (System.getenv("DECK_DEV_SERVER") ?: "").split(":").takeIf { it.size == 3 }
            ?: return assumeTrue("sem DECK_DEV_SERVER", false)
        val device = UUID.randomUUID().toString()
        fun <T> open(mode: String, secret: (ByteArray) -> ByteArray, use: (DeckLink) -> T): T =
            Socket(host, port.toInt()).use { socket ->
                socket.soTimeout = 10_000
                use(DeckLink.open(socket.getInputStream(), socket.getOutputStream(), mode, device, secret = secret))
            }

        assertThrows(DeckRefusedException::class.java) { open("session", { ByteArray(32) }) {} }
        assertThrows(java.io.EOFException::class.java) {
            open("pair", { DeckProtocol.pairingSecret("22222222", it) }) {
                it.send(buildJsonObject { put("t", "pair") })
                it.receive()
            }
        }
        val key = open("pair", { DeckProtocol.pairingSecret(code, it) }) {
            it.send(buildJsonObject { put("t", "pair"); put("name", "Teste") })
            java.util.Base64.getDecoder().decode(it.receive().string("key"))
        }
        assertEquals(32, key.size)
        open("session", { key }) {
            it.send(buildJsonObject { put("t", "hello") })
            assertEquals("state", it.receive().string("t"))
            it.send(buildJsonObject { put("t", "cmd"); put("id", 1); put("action", "format_disk") })
            assertEquals("false", it.receive().string("ok"))
            it.send(buildJsonObject { put("t", "cmd"); put("id", 2); put("action", "volume_up") })
            assertEquals("true", it.receive().string("ok"))
            assertEquals("state", it.receive().string("t"))
        }
        assertThrows(DeckAuthException::class.java.superclass as Class<out Throwable>) {
            open("session", { ByteArray(32) }) {
                it.send(buildJsonObject { put("t", "hello") })
                it.receive()
            }
        }
    }

    private companion object {
        const val MAC_SEALED = "a47f16bcff21ac0fb968ac9ddabce23d269d95"
        const val TABLET_SEALED = "9acbb3bcda87c279bbbe6765f15c1d0c790c8d"
    }
}
