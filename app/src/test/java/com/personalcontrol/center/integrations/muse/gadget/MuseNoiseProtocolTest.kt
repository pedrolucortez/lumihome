package com.personalcontrol.center.integrations.muse.gadget

import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class MuseNoiseProtocolTest {

    @Test
    fun x25519MatchesRfc7748Vectors() {
        // RFC 7748 §6.1 Diffie-Hellman test vectors.
        val alicePriv = hex("77076d0a7318a57d3c16c17251b26645df4c2f87ebc0992ab177fba51db92c2a")
        val expectedAlicePub = hex("8520f0098930a754748b7ddcb43ef75a0dbf3a0d26381af4eba4a98eaa9b4e6a")
        val bobPriv = hex("5dab087e624a8a4b79e17f8b83800ee66f3bb1292618b6fd1c2f8b27ff88e0eb")
        val expectedBobPub = hex("de9edb7d7b7dc1b4d35b61c2ece435373f8343c85b78674dadfc7e146f882b4f")
        val expectedShared = hex("4a5d9d5ba4ce2de1728e3bf480350f25e07e21c947d19e3376f09b3c1e161742")

        assertArrayEquals(expectedAlicePub, X25519.publicFromPrivate(alicePriv))
        assertArrayEquals(expectedBobPub, X25519.publicFromPrivate(bobPriv))
        assertArrayEquals(expectedShared, X25519.sharedSecret(alicePriv, expectedBobPub))
        assertArrayEquals(expectedShared, X25519.sharedSecret(bobPriv, expectedAlicePub))
    }

    @Test(expected = NoiseProtocolError::class)
    fun x25519RejectsLowOrderPoint() {
        val kp = X25519.generateKeyPair()
        X25519.sharedSecret(kp.privateKey, X25519.LOW_ORDER_POINTS[1])
    }

    @Test
    fun noiseXxHandshakeAndBidirectionalTransport() {
        val initiator = NoiseXXInitiator()
        val responder = NoiseXXResponder(payload = "server-hello".encodeToByteArray())
        initiator.initialize()
        responder.initialize()

        val msg1 = initiator.writeMessage1()
        val msg2 = responder.readMessage1AndWriteMessage2(msg1)
        val serverPayload = initiator.readMessage2(msg2)
        assertEquals("server-hello", serverPayload.decodeToString())

        val msg3 = initiator.writeMessage3()
        responder.readMessage3(msg3)

        assertArrayEquals(initiator.handshakeHash(), responder.handshakeHash())

        val (iSend, iRecv) = initiator.split()
        val (rSend, rRecv) = responder.split()

        val c2s = iSend.encryptWithAd(ByteArray(0), "ping-from-panel".encodeToByteArray())
        assertEquals("ping-from-panel", rRecv.decryptWithAd(ByteArray(0), c2s).decodeToString())

        val s2c = rSend.encryptWithAd(ByteArray(0), "pong-from-muse".encodeToByteArray())
        assertEquals("pong-from-muse", iRecv.decryptWithAd(ByteArray(0), s2c).decodeToString())
    }

    @Test
    fun protoFramingAndNoiseTransportRoundTrip() {
        // Verify negative int64 chunk_id round-trips cleanly.
        val largePayload = ByteArray(MuseNoiseProto.MAX_CHUNK_PAYLOAD + 1234) { (it % 251).toByte() }
        val encodedFrames = MuseNoiseProto.encodeNoiseFrames(largePayload, chunkId = -9876543210123456L)
        assertEquals(2, encodedFrames.size)

        val decoder = NoiseFrameDecoder()
        assertNull(decoder.decode(encodedFrames[0]))
        val reassembled = decoder.decode(encodedFrames[1])
        assertArrayEquals(largePayload, reassembled)

        // Verify NoiseTransport request + response envelope round-trip.
        val initiator = NoiseXXInitiator()
        val responder = NoiseXXResponder()
        initiator.initialize()
        responder.initialize()
        val m1 = initiator.writeMessage1()
        val m2 = responder.readMessage1AndWriteMessage2(m1)
        initiator.readMessage2(m2)
        responder.readMessage3(initiator.writeMessage3())

        val (iSend, iRecv) = initiator.split()
        val (rSend, rRecv) = responder.split()

        val clientTransport = NoiseTransport(iSend, iRecv)
        val req = clientTransport.encryptHttpRequest(
            method = "POST",
            path = "/chat/stream",
            body = """{"message":"oi"}""".encodeToByteArray(),
            service = MuseServiceType.GADGET,
            headers = listOf(NoiseHeader("x-app-id", "musegadget")),
        )
        assertEquals(1L, req.streamId)
        assertEquals(1, req.frames.size)

        val plainFrame = rRecv.decryptWithAd(ByteArray(0), req.frames[0])
        val frame = MuseNoiseProto.decodeNoiseFrame(plainFrame)
        val decodedReq = MuseNoiseProto.decodeServiceRequest(frame.payload)
        assertEquals(MuseServiceType.GADGET, decodedReq.service)
        val serviceFrame = MuseNoiseProto.decodeServiceFrame(decodedReq.payload)
        assertEquals(1L, serviceFrame.streamId)
        val appReq = serviceFrame.value as ApplicationRequest
        assertEquals("POST", appReq.verb)
        assertEquals("/chat/stream", appReq.path)
        assertTrue(appReq.endBody)
        assertEquals("""{"message":"oi"}""", appReq.body.decodeToString())

        // Send ApplicationResponse back through NoiseTransport.
        val serverRespFrame = ServiceFrame(
            streamId = 1L,
            value = ApplicationResponse(status = 200, body = """{"ok":true}""".encodeToByteArray(), endBody = true),
        )
        val serverBytes = MuseNoiseProto.encodeServiceResponse(
            ServiceResponse(MuseNoiseProto.encodeServiceFrame(serverRespFrame)),
        )
        val serverNoise = MuseNoiseProto.encodeNoiseFrames(serverBytes, chunkId = -42L)
        val encryptedResp = rSend.encryptWithAd(ByteArray(0), serverNoise[0])
        val decryptedResp = clientTransport.decryptFrame(encryptedResp)
        assertNotNull(decryptedResp)
        assertEquals(1L, decryptedResp!!.streamId)
        val appResp = decryptedResp.value as ApplicationResponse
        assertEquals(200, appResp.status)
        assertEquals("""{"ok":true}""", appResp.body.decodeToString())
    }

    private fun hex(s: String): ByteArray {
        val out = ByteArray(s.length / 2)
        for (i in out.indices) {
            out[i] = s.substring(i * 2, i * 2 + 2).toInt(16).toByte()
        }
        return out
    }
}
