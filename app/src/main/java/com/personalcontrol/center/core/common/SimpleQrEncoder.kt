package com.personalcontrol.center.core.common

/**
 * Pure Kotlin ISO/IEC 18004 QR Code encoder (Byte mode, EC Level L, Versions 1..8)
 * with zero external dependencies.
 */
class QrMatrix(val size: Int, val modules: BooleanArray) {
    fun get(x: Int, y: Int): Boolean = modules[y * size + x]
}

object SimpleQrEncoder {
    private data class VersionSpec(
        val version: Int,
        val size: Int,
        val dataCodewords: Int,
        val ecPerBlock: Int,
        val blockCount: Int,
        val alignment: IntArray,
        val remainderBits: Int,
    )

    // ISO/IEC 18004 Table 9 for Error Correction Level L (Versions 1..8)
    private val versions = arrayOf(
        VersionSpec(1, 21, 19, 7, 1, intArrayOf(), 0),
        VersionSpec(2, 25, 34, 10, 1, intArrayOf(6, 18), 7),
        VersionSpec(3, 29, 55, 15, 1, intArrayOf(6, 22), 7),
        VersionSpec(4, 33, 80, 20, 1, intArrayOf(6, 26), 7),
        VersionSpec(5, 37, 108, 26, 1, intArrayOf(6, 30), 7),
        VersionSpec(6, 41, 136, 18, 2, intArrayOf(6, 34), 7),
        VersionSpec(7, 45, 156, 20, 2, intArrayOf(6, 22, 38), 0),
        VersionSpec(8, 49, 194, 24, 2, intArrayOf(6, 24, 42), 0),
    )

    private val gfExp = IntArray(512)
    private val gfLog = IntArray(256)

    init {
        var value = 1
        for (i in 0 until 255) {
            gfExp[i] = value
            gfLog[value] = i
            value = value shl 1
            if (value >= 256) value = value xor 0x11D
        }
        for (i in 255 until 512) gfExp[i] = gfExp[i - 255]
    }

    private fun gfMul(a: Int, b: Int): Int =
        if (a == 0 || b == 0) 0 else gfExp[gfLog[a] + gfLog[b]]

    private fun escapeWifiField(raw: String): String = buildString {
        for (ch in raw) {
            if (ch == '\\' || ch == ';' || ch == ',' || ch == ':' || ch == '"') {
                append('\\')
            }
            append(ch)
        }
    }

    fun formatWifiPayload(ssid: String, password: String, security: String = "WPA"): String {
        val sec = when (security.uppercase()) {
            "WEP" -> "WEP"
            "NOPASS", "OPEN", "NONE" -> "nopass"
            else -> "WPA"
        }
        val escapedSsid = escapeWifiField(ssid)
        val escapedPass = if (sec == "nopass") "" else escapeWifiField(password)
        return "WIFI:T:$sec;S:$escapedSsid;P:$escapedPass;;"
    }

    fun encode(text: String): QrMatrix {
        val payload = text.toByteArray(Charsets.UTF_8)
        val spec = versions.firstOrNull { payload.size <= it.dataCodewords - 2 }
            ?: throw IllegalArgumentException("QR payload too long (${payload.size} bytes; max 192)")

        // 1. Build byte-mode data codeword stream
        val bits = BitBuffer()
        bits.append(0b0100, 4) // Byte mode indicator
        bits.append(payload.size, 8) // Character count (V1..V9 uses 8 bits)
        for (b in payload) bits.append(b.toInt() and 0xFF, 8)

        val capacityBits = spec.dataCodewords * 8
        val terminatorLen = minOf(4, capacityBits - bits.length)
        if (terminatorLen > 0) bits.append(0, terminatorLen)
        while (bits.length % 8 != 0) bits.append(0, 1)

        val dataBytes = IntArray(spec.dataCodewords)
        val writtenBytes = bits.length / 8
        for (i in 0 until writtenBytes) dataBytes[i] = bits.byteAt(i)
        var padIndex = 0
        for (i in writtenBytes until spec.dataCodewords) {
            dataBytes[i] = if (padIndex % 2 == 0) 0xEC else 0x11
            padIndex++
        }

        // 2. Split into blocks & compute Reed-Solomon EC codewords
        val blockSize = spec.dataCodewords / spec.blockCount
        val dataBlocks = Array(spec.blockCount) { blockIdx ->
            IntArray(blockSize) { i -> dataBytes[blockIdx * blockSize + i] }
        }
        val ecBlocks = Array(spec.blockCount) { blockIdx ->
            computeEcCodewords(dataBlocks[blockIdx], spec.ecPerBlock)
        }

        // 3. Interleave data and EC codewords
        val finalBits = BitBuffer()
        for (i in 0 until blockSize) {
            for (b in 0 until spec.blockCount) finalBits.append(dataBlocks[b][i], 8)
        }
        for (i in 0 until spec.ecPerBlock) {
            for (b in 0 until spec.blockCount) finalBits.append(ecBlocks[b][i], 8)
        }
        repeat(spec.remainderBits) { finalBits.append(0, 1) }

        // 4. Construct module grid and function patterns
        val size = spec.size
        val modules = BooleanArray(size * size)
        val isFunction = BooleanArray(size * size)

        fun setModule(x: Int, y: Int, dark: Boolean, func: Boolean = true) {
            if (x in 0 until size && y in 0 until size) {
                modules[y * size + x] = dark
                if (func) isFunction[y * size + x] = true
            }
        }

        fun drawFinder(left: Int, top: Int) {
            for (dy in -1..7) {
                for (dx in -1..7) {
                    val x = left + dx
                    val y = top + dy
                    if (x !in 0 until size || y !in 0 until size) continue
                    val inOuter = dx in 0..6 && dy in 0..6
                    val dark = inOuter && (
                        dx == 0 || dx == 6 || dy == 0 || dy == 6 ||
                            (dx in 2..4 && dy in 2..4)
                        )
                    setModule(x, y, dark, func = true)
                }
            }
        }

        drawFinder(0, 0)
        drawFinder(size - 7, 0)
        drawFinder(0, size - 7)

        // Timing patterns
        for (i in 8 until size - 8) {
            val dark = (i % 2 == 0)
            setModule(i, 6, dark, func = true)
            setModule(6, i, dark, func = true)
        }

        // Alignment patterns (V2..V8)
        val coords = spec.alignment
        for (ay in coords) {
            for (ax in coords) {
                val overlapsFinder =
                    (ax == 6 && ay == 6) ||
                        (ax == 6 && ay == size - 7) ||
                        (ax == size - 7 && ay == 6)
                if (overlapsFinder) continue
                for (dy in -2..2) {
                    for (dx in -2..2) {
                        val dist = maxOf(kotlin.math.abs(dx), kotlin.math.abs(dy))
                        setModule(ax + dx, ay + dy, dist != 1, func = true)
                    }
                }
            }
        }

        // Reserve format info areas
        for (i in 0..8) {
            if (i != 6) {
                setModule(i, 8, false, func = true)
                setModule(8, i, false, func = true)
            }
        }
        for (i in 0..7) {
            setModule(size - 1 - i, 8, false, func = true)
            setModule(8, size - 1 - i, false, func = true)
        }
        // Dark module
        setModule(8, 4 * spec.version + 9, true, func = true)

        // Version info (V7..V8)
        if (spec.version >= 7) {
            val verBits = computeVersionBits(spec.version)
            for (i in 0 until 18) {
                val bit = ((verBits shr i) and 1) == 1
                val a = size - 11 + (i % 3)
                val b = i / 3
                setModule(a, b, bit, func = true)
                setModule(b, a, bit, func = true)
            }
        }

        // 5. Place data bits in standard zigzag pattern
        var bitIdx = 0
        var upward = true
        var col = size - 1
        while (col > 0) {
            if (col == 6) col-- // Skip vertical timing column
            for (step in 0 until size) {
                val row = if (upward) size - 1 - step else step
                for (dx in 0..1) {
                    val x = col - dx
                    val idx = row * size + x
                    if (!isFunction[idx]) {
                        val dark = if (bitIdx < finalBits.length) finalBits.bitAt(bitIdx++) else false
                        // Mask pattern 0: (row + x) % 2 == 0
                        modules[idx] = if ((row + x) % 2 == 0) !dark else dark
                    }
                }
            }
            upward = !upward
            col -= 2
        }

        // 6. Write 15-bit BCH format info for EC Level L (01) + Mask 0 (000)
        val formatBits = computeFormatBits(ecLevelBits = 0b01, maskPattern = 0)
        for (i in 0..5) setModule(8, i, ((formatBits shr i) and 1) == 1, func = true)
        setModule(8, 7, ((formatBits shr 6) and 1) == 1, func = true)
        setModule(8, 8, ((formatBits shr 7) and 1) == 1, func = true)
        setModule(7, 8, ((formatBits shr 8) and 1) == 1, func = true)
        for (i in 9..14) setModule(14 - i, 8, ((formatBits shr i) and 1) == 1, func = true)

        for (i in 0..7) setModule(size - 1 - i, 8, ((formatBits shr i) and 1) == 1, func = true)
        for (i in 8..14) setModule(8, size - 15 + i, ((formatBits shr i) and 1) == 1, func = true)

        return QrMatrix(size, modules)
    }

    private fun computeFormatBits(ecLevelBits: Int, maskPattern: Int): Int {
        val data = (ecLevelBits shl 3) or maskPattern
        var rem = data
        repeat(10) { rem = (rem shl 1) xor (((rem ushr 9) and 1) * 0x537) }
        return ((data shl 10) or rem) xor 0x5412
    }

    private fun computeVersionBits(version: Int): Int {
        var rem = version
        repeat(12) { rem = (rem shl 1) xor (((rem ushr 11) and 1) * 0x1F25) }
        return (version shl 12) or rem
    }

    private fun generatorPoly(degree: Int): IntArray {
        var poly = intArrayOf(1)
        for (i in 0 until degree) {
            val next = IntArray(poly.size + 1)
            val root = gfExp[i]
            for (j in poly.indices) {
                next[j] = next[j] xor poly[j]
                next[j + 1] = next[j + 1] xor gfMul(poly[j], root)
            }
            poly = next
        }
        return poly
    }

    private fun computeEcCodewords(data: IntArray, ecCount: Int): IntArray {
        val gen = generatorPoly(ecCount)
        val result = IntArray(ecCount)
        for (b in data) {
            val factor = b xor result[0]
            System.arraycopy(result, 1, result, 0, ecCount - 1)
            result[ecCount - 1] = 0
            if (factor != 0) {
                for (i in 0 until ecCount) {
                    result[i] = result[i] xor gfMul(gen[i + 1], factor)
                }
            }
        }
        return result
    }

    private class BitBuffer {
        private val bits = ArrayList<Boolean>(512)
        val length: Int get() = bits.size

        fun append(value: Int, count: Int) {
            for (i in count - 1 downTo 0) {
                bits.add(((value ushr i) and 1) == 1)
            }
        }

        fun bitAt(index: Int): Boolean = bits[index]

        fun byteAt(byteIndex: Int): Int {
            var out = 0
            for (i in 0 until 8) {
                out = (out shl 1) or if (bits[byteIndex * 8 + i]) 1 else 0
            }
            return out
        }
    }
}
