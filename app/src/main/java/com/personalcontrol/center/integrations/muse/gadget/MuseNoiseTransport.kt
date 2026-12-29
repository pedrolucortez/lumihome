package com.personalcontrol.center.integrations.muse.gadget

data class EncryptedFrames(
    val streamId: Long,
    val frames: List<ByteArray>,
)

data class DecryptedFrame(
    val streamId: Long,
    val value: ServiceFrameValue,
)

/**
 * Pure Kotlin port of meta/muse-gadget-sdk `noise/transport.py`.
 */
class NoiseTransport(
    private val send: CipherState,
    private val recv: CipherState,
) {
    private val decoder = NoiseFrameDecoder()
    private var nextStreamId = 1L
    private var dead = false

    fun encryptHttpRequest(
        method: String,
        path: String,
        body: ByteArray = ByteArray(0),
        service: MuseServiceType = MuseServiceType.DAEMON,
        headers: List<NoiseHeader> = emptyList(),
    ): EncryptedFrames = sendApplicationRequest(method, path, body, service, headers, endBody = true)

    fun startStreamRequest(
        method: String,
        path: String,
        service: MuseServiceType = MuseServiceType.DAEMON,
        headers: List<NoiseHeader> = emptyList(),
    ): EncryptedFrames = sendApplicationRequest(method, path, ByteArray(0), service, headers, endBody = false)

    fun encryptBodyChunk(
        streamId: Long,
        data: ByteArray,
        service: MuseServiceType = MuseServiceType.DAEMON,
        endBody: Boolean = false,
    ): List<ByteArray> {
        assertAlive()
        return try {
            encryptRequest(service, ServiceFrame(streamId, BodyChunk(data, endBody)))
        } catch (t: Throwable) {
            dead = true
            throw t
        }
    }

    fun encryptReset(
        streamId: Long,
        service: MuseServiceType = MuseServiceType.DAEMON,
        reason: String = "",
        code: ResetCode = ResetCode.CANCELLED,
    ): List<ByteArray> {
        assertAlive()
        return try {
            encryptRequest(service, ServiceFrame(streamId, StreamReset(code, reason)))
        } catch (t: Throwable) {
            dead = true
            throw t
        }
    }

    fun decryptFrame(ciphertext: ByteArray): DecryptedFrame? {
        assertAlive()
        return try {
            val plainFrame = recv.decryptWithAd(EMPTY_AD, ciphertext)
            val reassembled = decoder.decode(plainFrame) ?: return null
            val response = MuseNoiseProto.decodeServiceResponse(reassembled)
            if (response.payload.isEmpty()) throw NoiseProtocolError("empty ServiceResponse payload")
            val frame = MuseNoiseProto.decodeServiceFrame(response.payload)
            val value = frame.value ?: return null
            if (value is ApplicationRequest) {
                throw NoiseProtocolError("NoiseTransport: unexpected request frame from server")
            }
            DecryptedFrame(frame.streamId, value)
        } catch (t: Throwable) {
            dead = true
            throw t
        }
    }

    private fun sendApplicationRequest(
        method: String,
        path: String,
        body: ByteArray,
        service: MuseServiceType,
        headers: List<NoiseHeader>,
        endBody: Boolean,
    ): EncryptedFrames {
        assertAlive()
        return try {
            val streamId = nextStreamId++
            val frame = ServiceFrame(streamId, ApplicationRequest(method, path, headers, body, endBody))
            EncryptedFrames(streamId, encryptRequest(service, frame))
        } catch (t: Throwable) {
            dead = true
            throw t
        }
    }

    private fun encryptRequest(service: MuseServiceType, frame: ServiceFrame): List<ByteArray> {
        val frameBytes = MuseNoiseProto.encodeServiceFrame(frame)
        val reqBytes = MuseNoiseProto.encodeServiceRequest(ServiceRequest(service, frameBytes))
        val protoFrames = MuseNoiseProto.encodeNoiseFrames(reqBytes)
        return protoFrames.map { send.encryptWithAd(EMPTY_AD, it) }
    }

    private fun assertAlive() {
        if (dead) throw NoiseProtocolError("NoiseTransport: dead after prior failure")
    }

    companion object {
        private val EMPTY_AD = ByteArray(0)
    }
}
