package com.personalcontrol.center.integrations.muse.gadget

/**
 * Chunked BLE framing matching meta/muse-gadget-sdk `ble_framing.py`.
 *
 * Packet layout: `0xFE`, `chunkIndex`, `totalChunks`, `fragment`.
 * A packet shorter than 3 bytes or not starting with `0xFE` is a complete unchunked message.
 */
object MuseBleFraming {
    const val CHUNK_MAGIC: Byte = 0xFE.toByte()
    const val HEADER_BYTES: Int = 3
    const val MAX_PACKET_BYTES: Int = 160
    const val MAX_CHUNKS: Int = 255
    const val MAX_MESSAGE_BYTES: Int = 8192
    const val DEFAULT_ATT_MTU: Int = 23

    fun encodeChunks(data: ByteArray, mtu: Int = DEFAULT_ATT_MTU): List<ByteArray> {
        val notifyMax = minOf(if (mtu > 3) mtu - 3 else 20, MAX_PACKET_BYTES)
        val usable = notifyMax - HEADER_BYTES
        require(usable > 0) { "ATT MTU too small: $mtu" }

        val fragments = if (data.isEmpty()) {
            listOf(ByteArray(0))
        } else {
            val out = mutableListOf<ByteArray>()
            var offset = 0
            while (offset < data.size) {
                val end = minOf(offset + usable, data.size)
                out += data.copyOfRange(offset, end)
                offset = end
            }
            out
        }

        require(fragments.size <= MAX_CHUNKS) {
            "Message needs ${fragments.size} chunks (max $MAX_CHUNKS)"
        }
        val total = fragments.size
        return fragments.mapIndexed { index, fragment ->
            ByteArray(HEADER_BYTES + fragment.size).apply {
                this[0] = CHUNK_MAGIC
                this[1] = index.toByte()
                this[2] = total.toByte()
                fragment.copyInto(this, destinationOffset = HEADER_BYTES)
            }
        }
    }
}

class ChunkAssembler(private val maxBytes: Int = MuseBleFraming.MAX_MESSAGE_BYTES) {
    private val buffer = ArrayList<Byte>(256)
    private var total: Int = 0
    private var nextIndex: Int = 0

    fun reset() {
        buffer.clear()
        total = 0
        nextIndex = 0
    }

    fun feed(packet: ByteArray): ByteArray? {
        if (packet.size < MuseBleFraming.HEADER_BYTES || packet[0] != MuseBleFraming.CHUNK_MAGIC) {
            return packet.copyOf()
        }
        val index = packet[1].toInt() and 0xFF
        val packetTotal = packet[2].toInt() and 0xFF
        if (packetTotal == 0) {
            reset()
            return null
        }
        if (index == 0 || packetTotal != total) {
            reset()
            total = packetTotal
        }
        if (index != nextIndex || index >= total) {
            reset()
            return null
        }
        val fragmentSize = packet.size - MuseBleFraming.HEADER_BYTES
        if (buffer.size + fragmentSize > maxBytes) {
            reset()
            return null
        }
        for (i in MuseBleFraming.HEADER_BYTES until packet.size) {
            buffer.add(packet[i])
        }
        nextIndex = index + 1
        if (nextIndex < total) {
            return null
        }
        val message = ByteArray(buffer.size)
        for (i in buffer.indices) {
            message[i] = buffer[i]
        }
        reset()
        return message
    }
}
