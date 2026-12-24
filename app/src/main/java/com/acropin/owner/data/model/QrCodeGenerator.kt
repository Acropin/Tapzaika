package com.acropin.owner.data.model

import java.nio.charset.StandardCharsets

/**
 * Pure-Kotlin ISO/IEC 18004 QR Code encoder (Byte mode, Error Correction Levels M and H, Versions 1..28).
 * Produces scannable QR matrices with zero third-party native or external dependencies.
 */
data class QrCodeMatrix(
    val version: Int,
    val size: Int,
    val modules: BooleanArray,
    val errorCorrectionLevel: QrErrorCorrectionLevel = QrErrorCorrectionLevel.H
) {
    operator fun get(x: Int, y: Int): Boolean = modules[y * size + x]

    override fun equals(other: Any?): Boolean {
        if (this === other) return true
        if (other !is QrCodeMatrix) return false
        return version == other.version &&
            size == other.size &&
            errorCorrectionLevel == other.errorCorrectionLevel &&
            modules.contentEquals(other.modules)
    }

    override fun hashCode(): Int {
        var result = version
        result = 31 * result + size
        result = 31 * result + errorCorrectionLevel.hashCode()
        result = 31 * result + modules.contentHashCode()
        return result
    }
}

enum class QrErrorCorrectionLevel(val formatBits: Int) {
    M(0b00),
    H(0b10)
}

object QrCodeGenerator {

    private data class VersionSpec(
        val version: Int,
        val totalCodewords: Int,
        val dataCodewords: Int,
        val ecCodewordsPerBlock: Int,
        val group1Blocks: Int,
        val group1DataCodewords: Int,
        val group2Blocks: Int,
        val group2DataCodewords: Int,
        val alignmentCenters: IntArray
    )

    // ISO/IEC 18004 Error Correction Level M specs for Versions 1..28
    private val VERSION_SPECS_M = listOf(
        VersionSpec(1, 26, 16, 10, 1, 16, 0, 0, intArrayOf()),
        VersionSpec(2, 44, 28, 16, 1, 28, 0, 0, intArrayOf(6, 18)),
        VersionSpec(3, 70, 44, 26, 1, 44, 0, 0, intArrayOf(6, 22)),
        VersionSpec(4, 100, 64, 18, 2, 32, 0, 0, intArrayOf(6, 26)),
        VersionSpec(5, 134, 86, 24, 2, 43, 0, 0, intArrayOf(6, 30)),
        VersionSpec(6, 172, 108, 16, 4, 27, 0, 0, intArrayOf(6, 34)),
        VersionSpec(7, 196, 124, 18, 4, 31, 0, 0, intArrayOf(6, 22, 38)),
        VersionSpec(8, 242, 154, 22, 2, 38, 2, 39, intArrayOf(6, 24, 42)),
        VersionSpec(9, 292, 182, 22, 3, 36, 2, 37, intArrayOf(6, 26, 46)),
        VersionSpec(10, 346, 216, 26, 4, 43, 1, 44, intArrayOf(6, 28, 50)),
        VersionSpec(11, 404, 254, 30, 1, 50, 4, 51, intArrayOf(6, 30, 54)),
        VersionSpec(12, 466, 290, 22, 6, 36, 2, 37, intArrayOf(6, 32, 58)),
        VersionSpec(13, 532, 334, 22, 8, 37, 1, 38, intArrayOf(6, 34, 62)),
        VersionSpec(14, 581, 365, 24, 4, 40, 5, 41, intArrayOf(6, 26, 46, 66)),
        VersionSpec(15, 655, 415, 24, 5, 41, 5, 42, intArrayOf(6, 26, 46, 70)),
        VersionSpec(16, 733, 453, 28, 7, 45, 3, 46, intArrayOf(6, 26, 50, 74)),
        VersionSpec(17, 815, 507, 28, 10, 46, 1, 47, intArrayOf(6, 30, 54, 78)),
        VersionSpec(18, 901, 563, 26, 9, 43, 4, 44, intArrayOf(6, 30, 56, 82)),
        VersionSpec(19, 991, 627, 26, 3, 44, 11, 45, intArrayOf(6, 30, 58, 86)),
        VersionSpec(20, 1085, 669, 26, 3, 41, 13, 42, intArrayOf(6, 34, 62, 90)),
        VersionSpec(21, 1156, 714, 26, 17, 42, 0, 0, intArrayOf(6, 28, 50, 72, 94)),
        VersionSpec(22, 1258, 782, 28, 17, 46, 0, 0, intArrayOf(6, 26, 50, 74, 98)),
        VersionSpec(23, 1364, 860, 28, 4, 47, 14, 48, intArrayOf(6, 30, 54, 78, 102)),
        VersionSpec(24, 1474, 914, 28, 6, 45, 14, 46, intArrayOf(6, 28, 54, 80, 106)),
        VersionSpec(25, 1588, 1000, 28, 8, 47, 13, 48, intArrayOf(6, 32, 58, 84, 110)),
        VersionSpec(26, 1706, 1062, 28, 19, 46, 4, 47, intArrayOf(6, 30, 58, 86, 114)),
        VersionSpec(27, 1828, 1128, 28, 22, 45, 3, 46, intArrayOf(6, 34, 62, 90, 118)),
        VersionSpec(28, 1921, 1193, 28, 3, 45, 23, 46, intArrayOf(6, 26, 50, 74, 98, 122))
    )

    // ISO/IEC 18004 Error Correction Level H (30% recovery) specs for Versions 1..28
    private val VERSION_SPECS_H = listOf(
        VersionSpec(1, 26, 9, 17, 1, 9, 0, 0, intArrayOf()),
        VersionSpec(2, 44, 16, 28, 1, 16, 0, 0, intArrayOf(6, 18)),
        VersionSpec(3, 70, 26, 22, 2, 13, 0, 0, intArrayOf(6, 22)),
        VersionSpec(4, 100, 36, 16, 4, 9, 0, 0, intArrayOf(6, 26)),
        VersionSpec(5, 134, 46, 22, 2, 11, 2, 12, intArrayOf(6, 30)),
        VersionSpec(6, 172, 60, 28, 4, 15, 0, 0, intArrayOf(6, 34)),
        VersionSpec(7, 196, 66, 26, 4, 13, 1, 14, intArrayOf(6, 22, 38)),
        VersionSpec(8, 242, 86, 26, 4, 14, 2, 15, intArrayOf(6, 24, 42)),
        VersionSpec(9, 292, 100, 24, 4, 12, 4, 13, intArrayOf(6, 26, 46)),
        VersionSpec(10, 346, 122, 28, 6, 15, 2, 16, intArrayOf(6, 28, 50)),
        VersionSpec(11, 404, 140, 24, 3, 12, 8, 13, intArrayOf(6, 30, 54)),
        VersionSpec(12, 466, 158, 28, 7, 14, 4, 15, intArrayOf(6, 32, 58)),
        VersionSpec(13, 532, 180, 22, 12, 11, 4, 12, intArrayOf(6, 34, 62)),
        VersionSpec(14, 581, 197, 24, 11, 12, 5, 13, intArrayOf(6, 26, 46, 66)),
        VersionSpec(15, 655, 223, 24, 11, 12, 7, 13, intArrayOf(6, 26, 46, 70)),
        VersionSpec(16, 733, 253, 30, 3, 15, 13, 16, intArrayOf(6, 26, 50, 74)),
        VersionSpec(17, 815, 283, 28, 2, 14, 17, 15, intArrayOf(6, 30, 54, 78)),
        VersionSpec(18, 901, 313, 28, 2, 14, 19, 15, intArrayOf(6, 30, 56, 82)),
        VersionSpec(19, 991, 341, 26, 9, 13, 16, 14, intArrayOf(6, 30, 58, 86)),
        VersionSpec(20, 1085, 385, 28, 15, 15, 10, 16, intArrayOf(6, 34, 62, 90)),
        VersionSpec(21, 1156, 406, 30, 19, 16, 6, 17, intArrayOf(6, 28, 50, 72, 94)),
        VersionSpec(22, 1258, 442, 24, 34, 13, 0, 0, intArrayOf(6, 26, 50, 74, 98)),
        VersionSpec(23, 1364, 464, 30, 16, 15, 14, 16, intArrayOf(6, 30, 54, 78, 102)),
        VersionSpec(24, 1474, 514, 30, 30, 16, 2, 17, intArrayOf(6, 28, 54, 80, 106)),
        VersionSpec(25, 1588, 538, 30, 22, 15, 13, 16, intArrayOf(6, 32, 58, 84, 110)),
        VersionSpec(26, 1706, 596, 30, 33, 16, 4, 17, intArrayOf(6, 30, 58, 86, 114)),
        VersionSpec(27, 1828, 628, 30, 12, 15, 28, 16, intArrayOf(6, 34, 62, 90, 118)),
        VersionSpec(28, 1921, 661, 30, 11, 15, 31, 16, intArrayOf(6, 26, 50, 74, 98, 122))
    )

    // Galois Field GF(256) with primitive polynomial 0x11D
    private val GF_EXP = IntArray(512)
    private val GF_LOG = IntArray(256)

    init {
        var value = 1
        for (i in 0 until 255) {
            GF_EXP[i] = value
            GF_LOG[value] = i
            value = value shl 1
            if ((value and 0x100) != 0) {
                value = value xor 0x11D
            }
        }
        for (i in 255 until 512) {
            GF_EXP[i] = GF_EXP[i - 255]
        }
    }

    fun encode(
        content: String,
        errorCorrectionLevel: QrErrorCorrectionLevel = QrErrorCorrectionLevel.H
    ): QrCodeMatrix {
        val rawBytes = content.toByteArray(StandardCharsets.UTF_8)
        val (spec, effectiveLevel) = selectVersion(rawBytes.size, errorCorrectionLevel)
        val allCodewords = buildFinalCodewords(rawBytes, spec)
        val size = 17 + 4 * spec.version

        val bestModules = buildBestMaskedMatrix(size, spec, allCodewords, effectiveLevel)
        return QrCodeMatrix(
            version = spec.version,
            size = size,
            modules = bestModules,
            errorCorrectionLevel = effectiveLevel
        )
    }

    private fun selectVersion(
        byteLength: Int,
        level: QrErrorCorrectionLevel
    ): Pair<VersionSpec, QrErrorCorrectionLevel> {
        val specs = when (level) {
            QrErrorCorrectionLevel.M -> VERSION_SPECS_M
            QrErrorCorrectionLevel.H -> VERSION_SPECS_H
        }
        for (spec in specs) {
            val countBits = if (spec.version < 10) 8 else 16
            val neededBits = 4 + countBits + byteLength * 8
            if (neededBits <= spec.dataCodewords * 8) {
                return spec to level
            }
        }
        // If payload is slightly longer than Level H max, gracefully fall back to Level M
        if (level == QrErrorCorrectionLevel.H) {
            for (spec in VERSION_SPECS_M) {
                val countBits = if (spec.version < 10) 8 else 16
                val neededBits = 4 + countBits + byteLength * 8
                if (neededBits <= spec.dataCodewords * 8) {
                    return spec to QrErrorCorrectionLevel.M
                }
            }
        }
        throw IllegalArgumentException("Payload too long for QR encoder (${byteLength} bytes)")
    }

    private fun buildFinalCodewords(rawBytes: ByteArray, spec: VersionSpec): IntArray {
        val totalDataBits = spec.dataCodewords * 8
        val bitBuffer = ArrayList<Int>(totalDataBits)

        fun appendBits(value: Int, bitCount: Int) {
            for (i in bitCount - 1 downTo 0) {
                bitBuffer.add((value ushr i) and 1)
            }
        }

        // Mode 0100 (Byte)
        appendBits(0b0100, 4)
        // Character count
        val countBits = if (spec.version < 10) 8 else 16
        appendBits(rawBytes.size, countBits)
        // Data bytes
        for (b in rawBytes) {
            appendBits(b.toInt() and 0xFF, 8)
        }

        // Terminator (up to 4 zeros)
        val terminatorBits = minOf(4, totalDataBits - bitBuffer.size)
        repeat(terminatorBits) { bitBuffer.add(0) }

        // Pad to byte boundary
        while (bitBuffer.size % 8 != 0) {
            bitBuffer.add(0)
        }

        // Pad codewords 0xEC, 0x11 alternating
        val padBytes = intArrayOf(0xEC, 0x11)
        var padIdx = 0
        while (bitBuffer.size < totalDataBits) {
            appendBits(padBytes[padIdx % 2], 8)
            padIdx++
        }

        val dataCodewords = IntArray(spec.dataCodewords) { i ->
            var byteVal = 0
            val base = i * 8
            for (bit in 0 until 8) {
                byteVal = (byteVal shl 1) or bitBuffer[base + bit]
            }
            byteVal
        }

        // Split into blocks and compute Reed-Solomon EC codewords
        val totalBlocks = spec.group1Blocks + spec.group2Blocks
        val dataBlocks = Array(totalBlocks) { IntArray(0) }
        val ecBlocks = Array(totalBlocks) { IntArray(0) }
        val generator = buildRsGenerator(spec.ecCodewordsPerBlock)

        var offset = 0
        for (b in 0 until totalBlocks) {
            val blockDataLen = if (b < spec.group1Blocks) {
                spec.group1DataCodewords
            } else {
                spec.group2DataCodewords
            }
            val blockData = dataCodewords.copyOfRange(offset, offset + blockDataLen)
            offset += blockDataLen
            dataBlocks[b] = blockData
            ecBlocks[b] = computeRsRemainder(blockData, generator)
        }

        // Interleave data and EC codewords
        val result = IntArray(spec.totalCodewords)
        var out = 0
        val maxDataBlockLen = maxOf(spec.group1DataCodewords, spec.group2DataCodewords)
        for (i in 0 until maxDataBlockLen) {
            for (b in 0 until totalBlocks) {
                if (i < dataBlocks[b].size) {
                    result[out++] = dataBlocks[b][i]
                }
            }
        }
        for (i in 0 until spec.ecCodewordsPerBlock) {
            for (b in 0 until totalBlocks) {
                result[out++] = ecBlocks[b][i]
            }
        }
        return result
    }

    private fun gfMultiply(a: Int, b: Int): Int {
        if (a == 0 || b == 0) return 0
        return GF_EXP[(GF_LOG[a] + GF_LOG[b]) % 255]
    }

    private fun buildRsGenerator(degree: Int): IntArray {
        var poly = intArrayOf(1)
        for (i in 0 until degree) {
            val next = IntArray(poly.size + 1)
            val root = GF_EXP[i]
            for (j in poly.indices) {
                next[j] = next[j] xor poly[j]
                next[j + 1] = next[j + 1] xor gfMultiply(poly[j], root)
            }
            poly = next
        }
        return poly
    }

    private fun computeRsRemainder(data: IntArray, generator: IntArray): IntArray {
        val ecLen = generator.size - 1
        val buffer = IntArray(data.size + ecLen)
        System.arraycopy(data, 0, buffer, 0, data.size)
        for (i in data.indices) {
            val factor = buffer[i]
            if (factor != 0) {
                for (j in generator.indices) {
                    buffer[i + j] = buffer[i + j] xor gfMultiply(generator[j], factor)
                }
            }
        }
        return buffer.copyOfRange(data.size, buffer.size)
    }

    private fun buildBestMaskedMatrix(
        size: Int,
        spec: VersionSpec,
        codewords: IntArray,
        errorCorrectionLevel: QrErrorCorrectionLevel
    ): BooleanArray {
        val baseModules = BooleanArray(size * size)
        val isFunction = BooleanArray(size * size)

        placeFunctionPatterns(size, spec, baseModules, isFunction)
        placeCodewords(size, codewords, baseModules, isFunction)

        var bestPenalty = Int.MAX_VALUE
        var bestResult = baseModules

        for (mask in 0 until 8) {
            val candidate = baseModules.copyOf()
            applyMask(size, mask, candidate, isFunction)
            placeFormatInfo(size, mask, errorCorrectionLevel, candidate)
            if (spec.version >= 7) {
                placeVersionInfo(size, spec.version, candidate)
            }
            val penalty = computePenaltyScore(size, candidate)
            if (penalty < bestPenalty) {
                bestPenalty = penalty
                bestResult = candidate
            }
        }
        return bestResult
    }

    private fun setFunction(
        size: Int,
        x: Int,
        y: Int,
        dark: Boolean,
        modules: BooleanArray,
        isFunction: BooleanArray
    ) {
        if (x in 0 until size && y in 0 until size) {
            val idx = y * size + x
            modules[idx] = dark
            isFunction[idx] = true
        }
    }

    private fun placeFunctionPatterns(
        size: Int,
        spec: VersionSpec,
        modules: BooleanArray,
        isFunction: BooleanArray
    ) {
        // Timing patterns
        for (i in 0 until size) {
            val dark = (i % 2) == 0
            setFunction(size, 6, i, dark, modules, isFunction)
            setFunction(size, i, 6, dark, modules, isFunction)
        }

        // Finder patterns + 1-module white separators
        placeFinderPattern(size, 3, 3, modules, isFunction)
        placeFinderPattern(size, size - 4, 3, modules, isFunction)
        placeFinderPattern(size, 3, size - 4, modules, isFunction)

        // Alignment patterns
        val centers = spec.alignmentCenters
        for (cy in centers) {
            for (cx in centers) {
                val overlapsFinder =
                    (cx <= 8 && cy <= 8) ||
                        (cx >= size - 9 && cy <= 8) ||
                        (cx <= 8 && cy >= size - 9)
                if (!overlapsFinder) {
                    placeAlignmentPattern(size, cx, cy, modules, isFunction)
                }
            }
        }

        // Dark module
        setFunction(size, 8, size - 8, true, modules, isFunction)

        // Reserve format info areas
        for (i in 0..8) {
            if (i != 6) {
                setFunction(size, 8, i, false, modules, isFunction)
                setFunction(size, i, 8, false, modules, isFunction)
            }
        }
        for (i in 0 until 8) {
            setFunction(size, size - 1 - i, 8, false, modules, isFunction)
            if (i < 7) {
                setFunction(size, 8, size - 1 - i, false, modules, isFunction)
            }
        }

        // Reserve version info areas for V7+
        if (spec.version >= 7) {
            for (i in 0 until 6) {
                for (j in 0 until 3) {
                    setFunction(size, size - 11 + j, i, false, modules, isFunction)
                    setFunction(size, i, size - 11 + j, false, modules, isFunction)
                }
            }
        }
    }

    private fun placeFinderPattern(
        size: Int,
        cx: Int,
        cy: Int,
        modules: BooleanArray,
        isFunction: BooleanArray
    ) {
        for (dy in -4..4) {
            for (dx in -4..4) {
                val dist = maxOf(kotlin.math.abs(dx), kotlin.math.abs(dy))
                val dark = dist != 2 && dist != 4
                setFunction(size, cx + dx, cy + dy, dark, modules, isFunction)
            }
        }
    }

    private fun placeAlignmentPattern(
        size: Int,
        cx: Int,
        cy: Int,
        modules: BooleanArray,
        isFunction: BooleanArray
    ) {
        for (dy in -2..2) {
            for (dx in -2..2) {
                val dist = maxOf(kotlin.math.abs(dx), kotlin.math.abs(dy))
                setFunction(size, cx + dx, cy + dy, dist != 1, modules, isFunction)
            }
        }
    }

    private fun placeCodewords(
        size: Int,
        codewords: IntArray,
        modules: BooleanArray,
        isFunction: BooleanArray
    ) {
        val totalBits = codewords.size * 8
        var bitIndex = 0
        var upward = true
        var right = size - 1

        while (right >= 1) {
            if (right == 6) {
                right -= 1
            }
            for (step in 0 until size) {
                val y = if (upward) size - 1 - step else step
                for (colOffset in 0..1) {
                    val x = right - colOffset
                    val idx = y * size + x
                    if (!isFunction[idx]) {
                        val dark = if (bitIndex < totalBits) {
                            val cw = codewords[bitIndex ushr 3]
                            ((cw ushr (7 - (bitIndex and 7))) and 1) == 1
                        } else {
                            false
                        }
                        modules[idx] = dark
                        bitIndex++
                    }
                }
            }
            upward = !upward
            right -= 2
        }
    }

    private fun applyMask(size: Int, mask: Int, modules: BooleanArray, isFunction: BooleanArray) {
        for (y in 0 until size) {
            for (x in 0 until size) {
                val idx = y * size + x
                if (isFunction[idx]) continue
                val invert = when (mask) {
                    0 -> (x + y) % 2 == 0
                    1 -> y % 2 == 0
                    2 -> x % 3 == 0
                    3 -> (x + y) % 3 == 0
                    4 -> ((y / 2) + (x / 3)) % 2 == 0
                    5 -> (x * y) % 2 + (x * y) % 3 == 0
                    6 -> (((x * y) % 2) + ((x * y) % 3)) % 2 == 0
                    7 -> (((x + y) % 2) + ((x * y) % 3)) % 2 == 0
                    else -> false
                }
                if (invert) {
                    modules[idx] = !modules[idx]
                }
            }
        }
    }

    private fun placeFormatInfo(
        size: Int,
        mask: Int,
        errorCorrectionLevel: QrErrorCorrectionLevel,
        modules: BooleanArray
    ) {
        val data = (errorCorrectionLevel.formatBits shl 3) or mask
        var rem = data
        repeat(10) {
            rem = (rem shl 1) xor (((rem ushr 9) and 1) * 0x537)
        }
        val bits = ((data shl 10) or rem) xor 0x5412

        for (i in 0..5) {
            modules[i * size + 8] = ((bits ushr i) and 1) == 1
        }
        modules[7 * size + 8] = ((bits ushr 6) and 1) == 1
        modules[8 * size + 8] = ((bits ushr 7) and 1) == 1
        modules[8 * size + 7] = ((bits ushr 8) and 1) == 1
        for (i in 9 until 15) {
            modules[8 * size + (14 - i)] = ((bits ushr i) and 1) == 1
        }

        for (i in 0 until 8) {
            modules[8 * size + (size - 1 - i)] = ((bits ushr i) and 1) == 1
        }
        for (i in 8 until 15) {
            modules[(size - 15 + i) * size + 8] = ((bits ushr i) and 1) == 1
        }
    }

    private fun placeVersionInfo(size: Int, version: Int, modules: BooleanArray) {
        var rem = version
        repeat(12) {
            rem = (rem shl 1) xor (((rem ushr 11) and 1) * 0x1F25)
        }
        val bits = (version shl 12) or rem

        for (i in 0 until 18) {
            val dark = ((bits ushr i) and 1) == 1
            val a = size - 11 + (i % 3)
            val b = i / 3
            modules[b * size + a] = dark
            modules[a * size + b] = dark
        }
    }

    private fun computePenaltyScore(size: Int, modules: BooleanArray): Int {
        var score = 0

        // Rule 1: 5+ consecutive same-color modules in rows/columns
        for (y in 0 until size) {
            var runColor = modules[y * size]
            var runLen = 1
            for (x in 1 until size) {
                val c = modules[y * size + x]
                if (c == runColor) {
                    runLen++
                } else {
                    if (runLen >= 5) score += 3 + (runLen - 5)
                    runColor = c
                    runLen = 1
                }
            }
            if (runLen >= 5) score += 3 + (runLen - 5)
        }
        for (x in 0 until size) {
            var runColor = modules[x]
            var runLen = 1
            for (y in 1 until size) {
                val c = modules[y * size + x]
                if (c == runColor) {
                    runLen++
                } else {
                    if (runLen >= 5) score += 3 + (runLen - 5)
                    runColor = c
                    runLen = 1
                }
            }
            if (runLen >= 5) score += 3 + (runLen - 5)
        }

        // Rule 2: 2x2 blocks of same color
        for (y in 0 until size - 1) {
            for (x in 0 until size - 1) {
                val c = modules[y * size + x]
                if (c == modules[y * size + x + 1] &&
                    c == modules[(y + 1) * size + x] &&
                    c == modules[(y + 1) * size + x + 1]
                ) {
                    score += 3
                }
            }
        }

        // Rule 3: Finder-like 1:1:3:1:1 patterns
        for (y in 0 until size) {
            for (x in 0..size - 11) {
                if (matchesFinderLikeHorizontal(size, x, y, modules)) score += 40
            }
        }
        for (x in 0 until size) {
            for (y in 0..size - 11) {
                if (matchesFinderLikeVertical(size, x, y, modules)) score += 40
            }
        }

        // Rule 4: Dark/light ratio balance
        var darkCount = 0
        for (m in modules) {
            if (m) darkCount++
        }
        val total = size * size
        val percent = (darkCount * 100) / total
        val prev5 = (percent / 5) * 5
        val next5 = prev5 + 5
        val dev = minOf(kotlin.math.abs(prev5 - 50) / 5, kotlin.math.abs(next5 - 50) / 5)
        score += dev * 10

        return score
    }

    private fun matchesFinderLikeHorizontal(size: Int, x: Int, y: Int, modules: BooleanArray): Boolean {
        val base = y * size + x
        val p1 = modules[base] && !modules[base + 1] && modules[base + 2] &&
            modules[base + 3] && modules[base + 4] && !modules[base + 5] && modules[base + 6] &&
            !modules[base + 7] && !modules[base + 8] && !modules[base + 9] && !modules[base + 10]
        val p2 = !modules[base] && !modules[base + 1] && !modules[base + 2] && !modules[base + 3] &&
            modules[base + 4] && !modules[base + 5] && modules[base + 6] &&
            modules[base + 7] && modules[base + 8] && !modules[base + 9] && modules[base + 10]
        return p1 || p2
    }

    private fun matchesFinderLikeVertical(size: Int, x: Int, y: Int, modules: BooleanArray): Boolean {
        fun at(dy: Int) = modules[(y + dy) * size + x]
        val p1 = at(0) && !at(1) && at(2) && at(3) && at(4) && !at(5) && at(6) &&
            !at(7) && !at(8) && !at(9) && !at(10)
        val p2 = !at(0) && !at(1) && !at(2) && !at(3) && at(4) && !at(5) && at(6) &&
            at(7) && at(8) && !at(9) && at(10)
        return p1 || p2
    }
}
