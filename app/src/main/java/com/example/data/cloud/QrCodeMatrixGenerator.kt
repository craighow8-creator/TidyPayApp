package com.example.data.cloud

/**
 * Minimal, zero-dependency ISO/IEC 18004 QR Code matrix generator for
 * UTF-8 invite payloads (Version 2-L up to 32 bytes, Version 3-L up to 53 bytes,
 * Version 4-L up to 78 bytes).
 * Renders genuine scannable QR codes locally without external network APIs or extra libraries.
 */
object QrCodeMatrixGenerator {
    private data class QrVersionSpec(
        val version: Int,
        val size: Int,
        val dataCodewords: Int,
        val eccCodewords: Int,
        val maxBytePayload: Int,
        val alignmentCoord: Int
    )

    private val VERSION_2 = QrVersionSpec(
        version = 2,
        size = 25,
        dataCodewords = 34,
        eccCodewords = 10,
        maxBytePayload = 32,
        alignmentCoord = 18
    )
    private val VERSION_3 = QrVersionSpec(
        version = 3,
        size = 29,
        dataCodewords = 55,
        eccCodewords = 15,
        maxBytePayload = 53,
        alignmentCoord = 22
    )
    private val VERSION_4 = QrVersionSpec(
        version = 4,
        size = 33,
        dataCodewords = 80,
        eccCodewords = 20,
        maxBytePayload = 78,
        alignmentCoord = 26
    )

    // GF(256) log / antilog tables with primitive polynomial 0x11D
    private val expTable = IntArray(512)
    private val logTable = IntArray(256)

    init {
        var x = 1
        for (i in 0 until 255) {
            expTable[i] = x
            logTable[x] = i
            x = x shl 1
            if (x and 0x100 != 0) x = x xor 0x11D
        }
        for (i in 255 until 512) expTable[i] = expTable[i - 255]
    }

    private fun gfMul(a: Int, b: Int): Int =
        if (a == 0 || b == 0) 0 else expTable[logTable[a] + logTable[b]]

    private fun rsGeneratorPoly(degree: Int): IntArray {
        var poly = intArrayOf(1)
        for (i in 0 until degree) {
            val next = IntArray(poly.size + 1)
            val root = expTable[i]
            for (j in poly.indices) {
                next[j] = next[j] xor poly[j]
                next[j + 1] = next[j + 1] xor gfMul(poly[j], root)
            }
            poly = next
        }
        return poly
    }

    private fun rsEncode(data: IntArray, eccCount: Int): IntArray {
        val gen = rsGeneratorPoly(eccCount)
        val rem = IntArray(eccCount)
        for (b in data) {
            val factor = b xor rem[0]
            for (i in 0 until eccCount - 1) rem[i] = rem[i + 1]
            rem[eccCount - 1] = 0
            if (factor != 0) {
                for (i in 0 until eccCount) {
                    rem[i] = rem[i] xor gfMul(gen[i + 1], factor)
                }
            }
        }
        return rem
    }

    fun encode(payload: String): Array<BooleanArray> {
        val bytes = payload.toByteArray(Charsets.UTF_8)
        val spec = when {
            bytes.size <= VERSION_2.maxBytePayload -> VERSION_2
            bytes.size <= VERSION_3.maxBytePayload -> VERSION_3
            bytes.size <= VERSION_4.maxBytePayload -> VERSION_4
            else -> throw IllegalArgumentException(
                "QR payload length (${bytes.size} bytes) exceeds Version 4-L max (${VERSION_4.maxBytePayload} bytes)."
            )
        }
        val size = spec.size
        val dataCodewords = spec.dataCodewords
        val eccCodewords = spec.eccCodewords

        // Build bit buffer (Byte mode = 0100, length 8 bits, data, terminator, padding)
        val bits = StringBuilder(dataCodewords * 8)
        bits.append("0100")
        bits.append(bytes.size.toString(2).padStart(8, '0'))
        for (b in bytes) bits.append((b.toInt() and 0xFF).toString(2).padStart(8, '0'))
        val maxBits = dataCodewords * 8
        repeat(minOf(4, maxBits - bits.length)) { bits.append('0') }
        while (bits.length % 8 != 0) bits.append('0')
        val padBytes = arrayOf("11101100", "00010001")
        var padIdx = 0
        while (bits.length < maxBits) {
            bits.append(padBytes[padIdx % 2])
            padIdx++
        }

        val dataCw = IntArray(dataCodewords) { i ->
            bits.substring(i * 8, (i + 1) * 8).toInt(2)
        }
        val eccCw = rsEncode(dataCw, eccCodewords)
        val allCw = IntArray(dataCodewords + eccCodewords)
        dataCw.copyInto(allCw, 0)
        eccCw.copyInto(allCw, dataCodewords)

        // Versions 2, 3, and 4 all require 7 remainder bits after total codewords
        val stream = BooleanArray(allCw.size * 8 + 7)
        var sIdx = 0
        for (cw in allCw) {
            for (bit in 7 downTo 0) stream[sIdx++] = ((cw ushr bit) and 1) != 0
        }

        val modules = Array(size) { BooleanArray(size) }
        val isFunc = Array(size) { BooleanArray(size) }

        fun setFunc(r: Int, c: Int, dark: Boolean) {
            if (r in 0 until size && c in 0 until size) {
                modules[r][c] = dark
                isFunc[r][c] = true
            }
        }

        fun drawFinder(top: Int, left: Int) {
            for (dr in -1..7) {
                for (dc in -1..7) {
                    val dark = dr in 0..6 && dc in 0..6 && (
                        dr == 0 || dr == 6 || dc == 0 || dc == 6 || (dr in 2..4 && dc in 2..4)
                    )
                    setFunc(top + dr, left + dc, dark)
                }
            }
        }

        drawFinder(0, 0)
        drawFinder(0, size - 7)
        drawFinder(size - 7, 0)

        // Timing patterns
        for (i in 8 until size - 8) {
            setFunc(6, i, i % 2 == 0)
            setFunc(i, 6, i % 2 == 0)
        }

        // Single alignment pattern at (size - 7, size - 7) for Versions 2, 3, and 4
        val align = spec.alignmentCoord
        for (dr in -2..2) {
            for (dc in -2..2) {
                val dark = maxOf(kotlin.math.abs(dr), kotlin.math.abs(dc)) != 1
                setFunc(align + dr, align + dc, dark)
            }
        }

        // Reserve format info modules + dark module
        for (i in 0..8) {
            if (!isFunc[8][i]) setFunc(8, i, false)
            if (!isFunc[i][8]) setFunc(i, 8, false)
        }
        for (i in 0..7) {
            setFunc(8, size - 1 - i, false)
            if (i < 7) setFunc(size - 1 - i, 8, false)
        }
        setFunc(size - 8, 8, true) // Dark module

        // Place data bits in zig-zag columns with mask pattern 0: (r + c) % 2 == 0
        var bitPtr = 0
        var col = size - 1
        var upward = true
        while (col > 0) {
            if (col == 6) col--
            for (step in 0 until size) {
                val r = if (upward) size - 1 - step else step
                for (dc in 0..1) {
                    val c = col - dc
                    if (!isFunc[r][c]) {
                        val rawBit = if (bitPtr < stream.size) stream[bitPtr++] else false
                        modules[r][c] = rawBit xor (((r + c) and 1) == 0)
                    }
                }
            }
            col -= 2
            upward = !upward
        }

        // Format info for ECC Level L (01) + Mask 0 (000) -> BCH + mask 0x5412 = 0x77C4 (111011111000100)
        val formatBits = 0x77C4
        for (i in 0..5) setFunc(8, i, ((formatBits ushr (14 - i)) and 1) != 0)
        setFunc(8, 7, ((formatBits ushr 8) and 1) != 0)
        setFunc(8, 8, ((formatBits ushr 7) and 1) != 0)
        setFunc(7, 8, ((formatBits ushr 6) and 1) != 0)
        for (i in 0..5) setFunc(5 - i, 8, ((formatBits ushr (5 - i)) and 1) != 0)

        for (i in 0..6) setFunc(size - 1 - i, 8, ((formatBits ushr (14 - i)) and 1) != 0)
        for (i in 0..7) setFunc(8, size - 8 + i, ((formatBits ushr (7 - i)) and 1) != 0)

        return modules
    }
}
