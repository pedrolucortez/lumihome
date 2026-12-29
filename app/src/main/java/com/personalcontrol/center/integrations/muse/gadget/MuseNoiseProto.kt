package com.personalcontrol.center.integrations.muse.gadget

import java.io.ByteArrayOutputStream
import java.security.SecureRandom

class ProtoError(message: String) : IllegalArgumentException(message)

/**
 * Minimal protobuf wire codec matching meta/muse-gadget-sdk `noise/_proto.py`,
 * `noise/framing.py`, and `noise/envelope.py`.
 */
object MuseNoiseProto {
    private const val WIRE_VARINT = 0
    private const val WIRE_FIXED64 = 1
    private const val WIRE_DELIMITED = 2
    private const val WIRE_FIXED32 = 5
    private const val MAX_FIELD_NUMBER = (1 shl 29) - 1
    private const val FIRST_RESERVED = 19000
    private const val LAST_RESERVED = 19999

    const val MAX_CHUNK_PAYLOAD = 65489
    const val MAX_PENDING_ASSEMBLIES = 16
    const val MAX_TOTAL_CHUNKS = 256
    const val MAX_ASSEMBLY_BYTES = 16 * 1024 * 1024
    const val ASSEMBLY_TTL_MS = 60_000L

    private val random = SecureRandom()

    fun randomInt64(): Long = random.nextLong()

    // -- Primitives -----------------------------------------------------------

    private fun validField(fieldNumber: Int): Boolean =
        fieldNumber in 1..MAX_FIELD_NUMBER && fieldNumber !in FIRST_RESERVED..LAST_RESERVED

    private fun writeVarint(out: ByteArrayOutputStream, raw: ULong) {
        var v = raw
        while (true) {
            val low = (v and 0x7FuL).toInt()
            v = v shr 7
            if (v != 0uL) {
                out.write(low or 0x80)
            } else {
                out.write(low)
                return
            }
        }
    }

    private fun writeKey(out: ByteArrayOutputStream, fieldNumber: Int, wireType: Int) {
        if (!validField(fieldNumber)) throw ProtoError("invalid field number: $fieldNumber")
        writeVarint(out, ((fieldNumber.toULong() shl 3) or wireType.toULong()))
    }

    private fun writeInt64(out: ByteArrayOutputStream, fieldNumber: Int, value: Long) {
        writeKey(out, fieldNumber, WIRE_VARINT)
        writeVarint(out, value.toULong())
    }

    private fun writeInt32(out: ByteArrayOutputStream, fieldNumber: Int, value: Int) {
        writeKey(out, fieldNumber, WIRE_VARINT)
        // Protobuf sign-extends negative int32 to 64-bit two's complement.
        writeVarint(out, value.toLong().toULong())
    }

    private fun writeUInt32(out: ByteArrayOutputStream, fieldNumber: Int, value: Int) {
        writeKey(out, fieldNumber, WIRE_VARINT)
        writeVarint(out, value.toUInt().toULong())
    }

    private fun writeBool(out: ByteArrayOutputStream, fieldNumber: Int, value: Boolean) {
        writeKey(out, fieldNumber, WIRE_VARINT)
        writeVarint(out, if (value) 1uL else 0uL)
    }

    private fun writeDelimited(out: ByteArrayOutputStream, fieldNumber: Int, payload: ByteArray) {
        writeKey(out, fieldNumber, WIRE_DELIMITED)
        writeVarint(out, payload.size.toULong())
        out.write(payload)
    }

    private fun writeString(out: ByteArrayOutputStream, fieldNumber: Int, value: String) {
        writeDelimited(out, fieldNumber, value.encodeToByteArray())
    }

    private fun readVarint(data: ByteArray, startOffset: Int): Pair<ULong, Int> {
        var value = 0uL
        var shift = 0
        var offset = startOffset
        for (i in 0 until 10) {
            if (offset >= data.size) throw ProtoError("truncated varint")
            val b = data[offset++].toInt() and 0xFF
            if (i == 9 && (b and 0xFE) != 0) throw ProtoError("malformed varint")
            value = value or ((b and 0x7F).toULong() shl shift)
            if ((b and 0x80) == 0) return value to offset
            shift += 7
        }
        throw ProtoError("malformed varint")
    }

    private fun readKey(data: ByteArray, offset: Int): Triple<Int, Int, Int> {
        val (raw, nextOffset) = readVarint(data, offset)
        val fieldNumber = (raw shr 3).toInt()
        val wireType = (raw and 0x07uL).toInt()
        if (!validField(fieldNumber)) throw ProtoError("invalid field number: $fieldNumber")
        if (wireType != WIRE_VARINT && wireType != WIRE_FIXED64 &&
            wireType != WIRE_DELIMITED && wireType != WIRE_FIXED32
        ) {
            throw ProtoError("invalid wire type: $wireType")
        }
        return Triple(fieldNumber, wireType, nextOffset)
    }

    private fun readDelimited(data: ByteArray, offset: Int): Pair<ByteArray, Int> {
        val (lengthRaw, dataStart) = readVarint(data, offset)
        if (lengthRaw > Int.MAX_VALUE.toULong()) throw ProtoError("delimited field too large")
        val end = dataStart + lengthRaw.toInt()
        if (end < dataStart || end > data.size) throw ProtoError("truncated delimited field")
        return data.copyOfRange(dataStart, end) to end
    }

    private fun skipField(data: ByteArray, offset: Int, wireType: Int): Int = when (wireType) {
        WIRE_VARINT -> readVarint(data, offset).second
        WIRE_FIXED64 -> (offset + 8).also { if (it > data.size) throw ProtoError("truncated fixed64") }
        WIRE_DELIMITED -> readDelimited(data, offset).second
        WIRE_FIXED32 -> (offset + 4).also { if (it > data.size) throw ProtoError("truncated fixed32") }
        else -> throw ProtoError("invalid wire type: $wireType")
    }

    private fun decodeUInt32(raw: ULong): Int {
        if (raw > 0xFFFFFFFFuL) throw ProtoError("uint32 out of range")
        return raw.toInt()
    }

    private fun decodeInt32(raw: ULong): Int {
        val signed = raw.toLong()
        if (signed < Int.MIN_VALUE.toLong() || signed > Int.MAX_VALUE.toLong()) {
            throw ProtoError("int32 out of range")
        }
        return signed.toInt()
    }

    // -- NoiseTransportFrame --------------------------------------------------

    fun encodeNoiseFrame(frame: NoiseTransportFrame): ByteArray {
        val out = ByteArrayOutputStream()
        if (frame.chunkId != 0L) writeInt64(out, 1, frame.chunkId)
        if (frame.chunkIndex != 0) writeUInt32(out, 2, frame.chunkIndex)
        if (frame.totalChunks != 0) writeUInt32(out, 3, frame.totalChunks)
        if (frame.payload.isNotEmpty()) writeDelimited(out, 4, frame.payload)
        return out.toByteArray()
    }

    fun decodeNoiseFrame(data: ByteArray): NoiseTransportFrame {
        var chunkId = 0L
        var chunkIndex = 0
        var totalChunks = 1
        var payload = ByteArray(0)
        var offset = 0
        while (offset < data.size) {
            val (field, wire, next) = readKey(data, offset)
            offset = next
            when (field) {
                1 -> {
                    if (wire != WIRE_VARINT) throw ProtoError("NoiseTransportFrame.chunk_id wrong wire")
                    val (raw, o) = readVarint(data, offset)
                    chunkId = raw.toLong()
                    offset = o
                }
                2 -> {
                    if (wire != WIRE_VARINT) throw ProtoError("NoiseTransportFrame.chunk_index wrong wire")
                    val (raw, o) = readVarint(data, offset)
                    chunkIndex = decodeUInt32(raw)
                    offset = o
                }
                3 -> {
                    if (wire != WIRE_VARINT) throw ProtoError("NoiseTransportFrame.total_chunks wrong wire")
                    val (raw, o) = readVarint(data, offset)
                    totalChunks = decodeUInt32(raw)
                    offset = o
                }
                4 -> {
                    if (wire != WIRE_DELIMITED) throw ProtoError("NoiseTransportFrame.payload wrong wire")
                    val (bytes, o) = readDelimited(data, offset)
                    payload = bytes
                    offset = o
                }
                else -> offset = skipField(data, offset, wire)
            }
        }
        return NoiseTransportFrame(chunkId, chunkIndex, totalChunks, payload)
    }

    fun encodeNoiseFrames(data: ByteArray, chunkId: Long? = null): List<ByteArray> {
        val selectedId = chunkId ?: randomInt64()
        val totalChunks = maxOf(1, (data.size + MAX_CHUNK_PAYLOAD - 1) / MAX_CHUNK_PAYLOAD)
        require(totalChunks <= MAX_TOTAL_CHUNKS) {
            "payload too large for noise framing (${data.size} bytes, $totalChunks chunks > $MAX_TOTAL_CHUNKS)"
        }
        if (data.isEmpty()) {
            return listOf(encodeNoiseFrame(NoiseTransportFrame(selectedId, 0, 1, ByteArray(0))))
        }
        return List(totalChunks) { index ->
            val start = index * MAX_CHUNK_PAYLOAD
            val end = minOf(start + MAX_CHUNK_PAYLOAD, data.size)
            encodeNoiseFrame(
                NoiseTransportFrame(
                    chunkId = selectedId,
                    chunkIndex = index,
                    totalChunks = totalChunks,
                    payload = data.copyOfRange(start, end),
                ),
            )
        }
    }

    // -- Envelope types -------------------------------------------------------

    fun encodeHeader(header: NoiseHeader): ByteArray {
        val out = ByteArrayOutputStream()
        if (header.key.isNotEmpty()) writeString(out, 1, header.key)
        if (header.value.isNotEmpty()) writeString(out, 2, header.value)
        return out.toByteArray()
    }

    fun decodeHeader(data: ByteArray): NoiseHeader {
        var key = ""
        var value = ""
        var offset = 0
        while (offset < data.size) {
            val (field, wire, next) = readKey(data, offset)
            offset = next
            when (field) {
                1 -> {
                    if (wire != WIRE_DELIMITED) throw ProtoError("Header.key wrong wire")
                    val (b, o) = readDelimited(data, offset)
                    key = b.decodeToString()
                    offset = o
                }
                2 -> {
                    if (wire != WIRE_DELIMITED) throw ProtoError("Header.value wrong wire")
                    val (b, o) = readDelimited(data, offset)
                    value = b.decodeToString()
                    offset = o
                }
                else -> offset = skipField(data, offset, wire)
            }
        }
        return NoiseHeader(key, value)
    }

    fun encodeApplicationRequest(req: ApplicationRequest): ByteArray {
        val out = ByteArrayOutputStream()
        if (req.verb.isNotEmpty()) writeString(out, 1, req.verb)
        if (req.path.isNotEmpty()) writeString(out, 2, req.path)
        for (h in req.headers) writeDelimited(out, 3, encodeHeader(h))
        if (req.body.isNotEmpty()) writeDelimited(out, 4, req.body)
        if (req.endBody) writeBool(out, 5, true)
        return out.toByteArray()
    }

    fun decodeApplicationRequest(data: ByteArray): ApplicationRequest {
        var verb = ""
        var path = ""
        val headers = mutableListOf<NoiseHeader>()
        var body = ByteArray(0)
        var endBody = false
        var offset = 0
        while (offset < data.size) {
            val (field, wire, next) = readKey(data, offset)
            offset = next
            when (field) {
                1 -> {
                    if (wire != WIRE_DELIMITED) throw ProtoError("ApplicationRequest.verb wrong wire")
                    val (b, o) = readDelimited(data, offset)
                    verb = b.decodeToString()
                    offset = o
                }
                2 -> {
                    if (wire != WIRE_DELIMITED) throw ProtoError("ApplicationRequest.path wrong wire")
                    val (b, o) = readDelimited(data, offset)
                    path = b.decodeToString()
                    offset = o
                }
                3 -> {
                    if (wire != WIRE_DELIMITED) throw ProtoError("ApplicationRequest.headers wrong wire")
                    val (b, o) = readDelimited(data, offset)
                    headers += decodeHeader(b)
                    offset = o
                }
                4 -> {
                    if (wire != WIRE_DELIMITED) throw ProtoError("ApplicationRequest.body wrong wire")
                    val (b, o) = readDelimited(data, offset)
                    body = b
                    offset = o
                }
                5 -> {
                    if (wire != WIRE_VARINT) throw ProtoError("ApplicationRequest.end_body wrong wire")
                    val (raw, o) = readVarint(data, offset)
                    endBody = raw != 0uL
                    offset = o
                }
                else -> offset = skipField(data, offset, wire)
            }
        }
        return ApplicationRequest(verb, path, headers, body, endBody)
    }

    fun encodeApplicationResponse(resp: ApplicationResponse): ByteArray {
        val out = ByteArrayOutputStream()
        if (resp.status != 0) writeInt32(out, 1, resp.status)
        for (h in resp.headers) writeDelimited(out, 2, encodeHeader(h))
        if (resp.body.isNotEmpty()) writeDelimited(out, 3, resp.body)
        if (resp.endBody) writeBool(out, 4, true)
        return out.toByteArray()
    }

    fun decodeApplicationResponse(data: ByteArray): ApplicationResponse {
        var status = 0
        val headers = mutableListOf<NoiseHeader>()
        var body = ByteArray(0)
        var endBody = false
        var offset = 0
        while (offset < data.size) {
            val (field, wire, next) = readKey(data, offset)
            offset = next
            when (field) {
                1 -> {
                    if (wire != WIRE_VARINT) throw ProtoError("ApplicationResponse.status wrong wire")
                    val (raw, o) = readVarint(data, offset)
                    status = decodeInt32(raw)
                    offset = o
                }
                2 -> {
                    if (wire != WIRE_DELIMITED) throw ProtoError("ApplicationResponse.headers wrong wire")
                    val (b, o) = readDelimited(data, offset)
                    headers += decodeHeader(b)
                    offset = o
                }
                3 -> {
                    if (wire != WIRE_DELIMITED) throw ProtoError("ApplicationResponse.body wrong wire")
                    val (b, o) = readDelimited(data, offset)
                    body = b
                    offset = o
                }
                4 -> {
                    if (wire != WIRE_VARINT) throw ProtoError("ApplicationResponse.end_body wrong wire")
                    val (raw, o) = readVarint(data, offset)
                    endBody = raw != 0uL
                    offset = o
                }
                else -> offset = skipField(data, offset, wire)
            }
        }
        return ApplicationResponse(status, headers, body, endBody)
    }

    fun encodeBodyChunk(chunk: BodyChunk): ByteArray {
        val out = ByteArrayOutputStream()
        if (chunk.data.isNotEmpty()) writeDelimited(out, 1, chunk.data)
        if (chunk.endBody) writeBool(out, 2, true)
        return out.toByteArray()
    }

    fun decodeBodyChunk(data: ByteArray): BodyChunk {
        var body = ByteArray(0)
        var endBody = false
        var offset = 0
        while (offset < data.size) {
            val (field, wire, next) = readKey(data, offset)
            offset = next
            when (field) {
                1 -> {
                    if (wire != WIRE_DELIMITED) throw ProtoError("BodyChunk.data wrong wire")
                    val (b, o) = readDelimited(data, offset)
                    body = b
                    offset = o
                }
                2 -> {
                    if (wire != WIRE_VARINT) throw ProtoError("BodyChunk.end_body wrong wire")
                    val (raw, o) = readVarint(data, offset)
                    endBody = raw != 0uL
                    offset = o
                }
                else -> offset = skipField(data, offset, wire)
            }
        }
        return BodyChunk(body, endBody)
    }

    fun encodeReset(reset: StreamReset): ByteArray {
        val out = ByteArrayOutputStream()
        if (reset.code != ResetCode.CODE_UNSPECIFIED) writeInt32(out, 1, reset.code.value)
        if (reset.reason.isNotEmpty()) writeString(out, 2, reset.reason)
        return out.toByteArray()
    }

    fun decodeReset(data: ByteArray): StreamReset {
        var code = ResetCode.CODE_UNSPECIFIED
        var reason = ""
        var offset = 0
        while (offset < data.size) {
            val (field, wire, next) = readKey(data, offset)
            offset = next
            when (field) {
                1 -> {
                    if (wire != WIRE_VARINT) throw ProtoError("Reset.code wrong wire")
                    val (raw, o) = readVarint(data, offset)
                    val codeVal = decodeInt32(raw)
                    code = ResetCode.fromValue(codeVal)
                    offset = o
                }
                2 -> {
                    if (wire != WIRE_DELIMITED) throw ProtoError("Reset.reason wrong wire")
                    val (b, o) = readDelimited(data, offset)
                    reason = b.decodeToString()
                    offset = o
                }
                else -> offset = skipField(data, offset, wire)
            }
        }
        return StreamReset(code, reason)
    }

    fun encodeServiceFrame(frame: ServiceFrame): ByteArray {
        val out = ByteArrayOutputStream()
        if (frame.streamId != 0L) writeInt64(out, 1, frame.streamId)
        when (val v = frame.value) {
            is ApplicationRequest -> writeDelimited(out, 2, encodeApplicationRequest(v))
            is ApplicationResponse -> writeDelimited(out, 3, encodeApplicationResponse(v))
            is BodyChunk -> writeDelimited(out, 4, encodeBodyChunk(v))
            is StreamReset -> writeDelimited(out, 5, encodeReset(v))
            null -> Unit
        }
        return out.toByteArray()
    }

    fun decodeServiceFrame(data: ByteArray): ServiceFrame {
        var streamId = 0L
        var value: ServiceFrameValue? = null
        var offset = 0
        while (offset < data.size) {
            val (field, wire, next) = readKey(data, offset)
            offset = next
            when (field) {
                1 -> {
                    if (wire != WIRE_VARINT) throw ProtoError("ServiceFrame.stream_id wrong wire")
                    val (raw, o) = readVarint(data, offset)
                    streamId = raw.toLong()
                    offset = o
                }
                2 -> {
                    if (wire != WIRE_DELIMITED) throw ProtoError("ServiceFrame.request wrong wire")
                    val (b, o) = readDelimited(data, offset)
                    value = decodeApplicationRequest(b)
                    offset = o
                }
                3 -> {
                    if (wire != WIRE_DELIMITED) throw ProtoError("ServiceFrame.response wrong wire")
                    val (b, o) = readDelimited(data, offset)
                    value = decodeApplicationResponse(b)
                    offset = o
                }
                4 -> {
                    if (wire != WIRE_DELIMITED) throw ProtoError("ServiceFrame.body_chunk wrong wire")
                    val (b, o) = readDelimited(data, offset)
                    value = decodeBodyChunk(b)
                    offset = o
                }
                5 -> {
                    if (wire != WIRE_DELIMITED) throw ProtoError("ServiceFrame.reset wrong wire")
                    val (b, o) = readDelimited(data, offset)
                    value = decodeReset(b)
                    offset = o
                }
                else -> offset = skipField(data, offset, wire)
            }
        }
        return ServiceFrame(streamId, value)
    }

    fun encodeServiceRequest(req: ServiceRequest): ByteArray {
        val out = ByteArrayOutputStream()
        if (req.service != MuseServiceType.DAEMON) writeVarint(out, ((1 shl 3) or WIRE_VARINT).toULong())
            .also { writeVarint(out, req.service.value.toULong()) }
        if (req.payload.isNotEmpty()) writeDelimited(out, 2, req.payload)
        return out.toByteArray()
    }

    fun decodeServiceRequest(data: ByteArray): ServiceRequest {
        var service = MuseServiceType.DAEMON
        var payload = ByteArray(0)
        var offset = 0
        while (offset < data.size) {
            val (field, wire, next) = readKey(data, offset)
            offset = next
            when (field) {
                1 -> {
                    if (wire != WIRE_VARINT) throw ProtoError("ServiceRequest.service wrong wire")
                    val (raw, o) = readVarint(data, offset)
                    service = MuseServiceType.fromValue(raw.toInt())
                    offset = o
                }
                2 -> {
                    if (wire != WIRE_DELIMITED) throw ProtoError("ServiceRequest.payload wrong wire")
                    val (b, o) = readDelimited(data, offset)
                    payload = b
                    offset = o
                }
                else -> offset = skipField(data, offset, wire)
            }
        }
        return ServiceRequest(service, payload)
    }

    fun encodeServiceResponse(resp: ServiceResponse): ByteArray {
        if (resp.payload.isEmpty()) return ByteArray(0)
        val out = ByteArrayOutputStream()
        writeDelimited(out, 1, resp.payload)
        return out.toByteArray()
    }

    fun decodeServiceResponse(data: ByteArray): ServiceResponse {
        var payload = ByteArray(0)
        var offset = 0
        while (offset < data.size) {
            val (field, wire, next) = readKey(data, offset)
            offset = next
            when (field) {
                1 -> {
                    if (wire != WIRE_DELIMITED) throw ProtoError("ServiceResponse.payload wrong wire")
                    val (b, o) = readDelimited(data, offset)
                    payload = b
                    offset = o
                }
                else -> offset = skipField(data, offset, wire)
            }
        }
        return ServiceResponse(payload)
    }
}

enum class MuseServiceType(val value: Int) {
    DAEMON(0),
    SENTINEL(1),
    VAULT(2),
    AUTHD(3),
    GADGET(6);

    companion object {
        fun fromValue(value: Int): MuseServiceType =
            entries.firstOrNull { it.value == value } ?: throw ProtoError("unknown service type: $value")
    }
}

enum class ResetCode(val value: Int) {
    CODE_UNSPECIFIED(0),
    CANCELLED(1),
    TIMEOUT(2),
    PROTOCOL_ERROR(3),
    REFUSED_STREAM(4),
    INTERNAL_ERROR(5),
    SERVICE_UNAVAILABLE(6);

    companion object {
        fun fromValue(value: Int): ResetCode =
            entries.firstOrNull { it.value == value } ?: throw ProtoError("unknown reset code: $value")
    }
}

data class NoiseTransportFrame(
    val chunkId: Long = 0L,
    val chunkIndex: Int = 0,
    val totalChunks: Int = 1,
    val payload: ByteArray = ByteArray(0),
)

data class NoiseHeader(val key: String = "", val value: String = "")

sealed interface ServiceFrameValue

data class ApplicationRequest(
    val verb: String = "",
    val path: String = "",
    val headers: List<NoiseHeader> = emptyList(),
    val body: ByteArray = ByteArray(0),
    val endBody: Boolean = false,
) : ServiceFrameValue

data class ApplicationResponse(
    val status: Int = 0,
    val headers: List<NoiseHeader> = emptyList(),
    val body: ByteArray = ByteArray(0),
    val endBody: Boolean = false,
) : ServiceFrameValue

data class BodyChunk(
    val data: ByteArray = ByteArray(0),
    val endBody: Boolean = false,
) : ServiceFrameValue

data class StreamReset(
    val code: ResetCode = ResetCode.CODE_UNSPECIFIED,
    val reason: String = "",
) : ServiceFrameValue

data class ServiceFrame(val streamId: Long = 0L, val value: ServiceFrameValue? = null)

data class ServiceRequest(val service: MuseServiceType = MuseServiceType.DAEMON, val payload: ByteArray = ByteArray(0))

data class ServiceResponse(val payload: ByteArray = ByteArray(0))

class NoiseFrameDecoder(private val clockMs: () -> Long = { System.currentTimeMillis() }) {
    private data class Assembly(
        val chunks: MutableMap<Int, ByteArray> = HashMap(),
        val total: Int,
        var totalBytes: Int = 0,
        val createdAtMs: Long,
    )

    private val pending = HashMap<Long, Assembly>()
    private var poisoned = false

    fun decode(frameBytes: ByteArray): ByteArray? {
        if (poisoned) throw NoiseProtocolError("NoiseFrameDecoder: poisoned after prior failure")
        try {
            val frame = MuseNoiseProto.decodeNoiseFrame(frameBytes)
            if (frame.totalChunks !in 1..MuseNoiseProto.MAX_TOTAL_CHUNKS) {
                throw ProtoError("invalid totalChunks: ${frame.totalChunks}")
            }
            if (frame.chunkIndex !in 0 until frame.totalChunks) {
                throw ProtoError("chunkIndex ${frame.chunkIndex} out of range [0, ${frame.totalChunks})")
            }
            if (frame.payload.size > MuseNoiseProto.MAX_CHUNK_PAYLOAD) {
                throw ProtoError("payload too large for noise frame (${frame.payload.size} bytes)")
            }
            evictExpired()
            var assembly = pending[frame.chunkId]
            if (assembly == null) {
                if (pending.size >= MuseNoiseProto.MAX_PENDING_ASSEMBLIES) {
                    throw ProtoError("too many pending noise frame assemblies")
                }
                assembly = Assembly(total = frame.totalChunks, createdAtMs = clockMs())
                pending[frame.chunkId] = assembly
            }
            if (assembly.total != frame.totalChunks) {
                pending.remove(frame.chunkId)
                throw ProtoError("inconsistent totalChunks for chunkId")
            }
            if (frame.chunkIndex in assembly.chunks) {
                pending.remove(frame.chunkId)
                throw ProtoError("duplicate chunkIndex ${frame.chunkIndex}")
            }
            assembly.totalBytes += frame.payload.size
            if (assembly.totalBytes > MuseNoiseProto.MAX_ASSEMBLY_BYTES) {
                pending.remove(frame.chunkId)
                throw ProtoError("assembly exceeded byte budget")
            }
            assembly.chunks[frame.chunkIndex] = frame.payload
            if (assembly.chunks.size < assembly.total) return null

            pending.remove(frame.chunkId)
            if (assembly.total == 1) return assembly.chunks[0]
            val out = ByteArrayOutputStream(assembly.totalBytes)
            for (i in 0 until assembly.total) out.write(assembly.chunks[i]!!)
            return out.toByteArray()
        } catch (t: Throwable) {
            poisoned = true
            throw t
        }
    }

    private fun evictExpired() {
        val now = clockMs()
        val iter = pending.entries.iterator()
        while (iter.hasNext()) {
            if (now - iter.next().value.createdAtMs > MuseNoiseProto.ASSEMBLY_TTL_MS) {
                iter.remove()
            }
        }
    }
}
