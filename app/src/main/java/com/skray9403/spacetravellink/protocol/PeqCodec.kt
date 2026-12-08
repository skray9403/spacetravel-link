package com.skray9403.spacetravellink.protocol

import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.ln
import kotlin.math.log10
import kotlin.math.pow
import kotlin.math.sin
import kotlin.math.sqrt

/**
 * Exact 7-byte big-endian PEQ band framing used by MOONDROP Space Travel 2 (Bluetrum path)
 * plus standard RBJ Audio EQ Cookbook biquad frequency response evaluation.
 */
object PeqCodec {
    private const val SAMPLE_RATE = 48_000.0

    fun computeAutoPreGainDb(bands: List<PeqBand>): Float {
        val peak = bands.maxOfOrNull { it.gainDb } ?: 0f
        return if (peak > 0f) -(peak + 0.2f) else 0f
    }

    /**
     * Encodes Feature 0x05 Cmd 0x06 payload:
     *   [startBand u8][endBand u8][preGain*60 i16 BE] + N * [freq u16 BE][Q*4096 u16 BE][type u8][gain*60 i16 BE]
     */
    fun encodeSetBandsPayload(config: PeqConfiguration): ByteArray {
        val bands = config.bands
        require(bands.isNotEmpty()) { "PEQ bands cannot be empty" }
        val preGainDb = if (config.autoPreGain) computeAutoPreGainDb(bands) else config.preGainDb
        val preGainRaw = (preGainDb * 60f).toInt().coerceIn(-32768, 32767)

        val out = ByteArray(4 + bands.size * 7)
        out[0] = 0
        out[1] = (bands.size - 1).toByte()
        out[2] = ((preGainRaw ushr 8) and 0xFF).toByte()
        out[3] = (preGainRaw and 0xFF).toByte()

        bands.forEachIndexed { idx, band ->
            val off = 4 + idx * 7
            val freq = band.frequencyHz.coerceIn(20, 20_000)
            val qRaw = (band.qFactor * 4096f).toInt().coerceIn(1, 65535)
            val gainRaw = (band.gainDb * 60f).toInt().coerceIn(-32768, 32767)
            out[off] = ((freq ushr 8) and 0xFF).toByte()
            out[off + 1] = (freq and 0xFF).toByte()
            out[off + 2] = ((qRaw ushr 8) and 0xFF).toByte()
            out[off + 3] = (qRaw and 0xFF).toByte()
            out[off + 4] = (band.filterType.wireCode and 0xFF).toByte()
            out[off + 5] = ((gainRaw ushr 8) and 0xFF).toByte()
            out[off + 6] = (gainRaw and 0xFF).toByte()
        }
        return out
    }

    /**
     * Decodes Feature 0x05 Cmd 0x05 response payload.
     */
    fun decodeBandsPayload(payload: ByteArray): PeqConfiguration? {
        if (payload.size < 4 + 7) return null
        val start = payload[0].toInt() and 0xFF
        val preGainRaw = ((payload[2].toInt() shl 8) or (payload[3].toInt() and 0xFF)).toShort().toInt()
        val count = (payload.size - 4) / 7
        val bands = (0 until count).map { i ->
            val off = 4 + i * 7
            val freq = ((payload[off].toInt() and 0xFF) shl 8) or (payload[off + 1].toInt() and 0xFF)
            val qRaw = ((payload[off + 2].toInt() and 0xFF) shl 8) or (payload[off + 3].toInt() and 0xFF)
            val type = EqFilterType.fromWireCode(payload[off + 4].toInt() and 0xFF)
            val gainRaw = ((payload[off + 5].toInt() shl 8) or (payload[off + 6].toInt() and 0xFF)).toShort().toInt()
            PeqBand(
                index = start + i,
                frequencyHz = freq.coerceIn(20, 20_000),
                qFactor = (qRaw / 4096f).coerceIn(0.1f, 12f),
                filterType = type,
                gainDb = (gainRaw / 60f).coerceIn(-12f, 12f),
            )
        }
        return PeqConfiguration(
            preGainDb = preGainRaw / 60f,
            autoPreGain = false,
            bands = bands,
        )
    }

    /**
     * Evaluates combined dB response at [freqHz] using RBJ biquad transfer functions.
     */
    fun evaluateResponseDb(bands: List<PeqBand>, freqHz: Double, preGainDb: Double = 0.0): Double {
        var totalDb = preGainDb
        val w = 2.0 * PI * freqHz / SAMPLE_RATE
        val cosW = cos(w)
        val sinW = sin(w)
        val cos2W = cos(2.0 * w)
        val sin2W = sin(2.0 * w)

        for (band in bands) {
            if (kotlin.math.abs(band.gainDb) < 0.01f) continue
            val f0 = band.frequencyHz.toDouble().coerceIn(20.0, SAMPLE_RATE / 2.0 - 100.0)
            val q = band.qFactor.toDouble().coerceAtLeast(0.1)
            val a = 10.0.pow(band.gainDb.toDouble() / 40.0)
            val w0 = 2.0 * PI * f0 / SAMPLE_RATE
            val cosW0 = cos(w0)
            val sinW0 = sin(w0)
            val alpha = sinW0 / (2.0 * q)

            val b0: Double
            val b1: Double
            val b2: Double
            val a0: Double
            val a1: Double
            val a2: Double

            when (band.filterType) {
                EqFilterType.PEAKING -> {
                    b0 = 1.0 + alpha * a
                    b1 = -2.0 * cosW0
                    b2 = 1.0 - alpha * a
                    a0 = 1.0 + alpha / a
                    a1 = -2.0 * cosW0
                    a2 = 1.0 - alpha / a
                }
                EqFilterType.LOW_SHELF -> {
                    val s = 2.0 * sqrt(a) * alpha
                    b0 = a * ((a + 1.0) - (a - 1.0) * cosW0 + s)
                    b1 = 2.0 * a * ((a - 1.0) - (a + 1.0) * cosW0)
                    b2 = a * ((a + 1.0) - (a - 1.0) * cosW0 - s)
                    a0 = (a + 1.0) + (a - 1.0) * cosW0 + s
                    a1 = -2.0 * ((a - 1.0) + (a + 1.0) * cosW0)
                    a2 = (a + 1.0) + (a - 1.0) * cosW0 - s
                }
                EqFilterType.HIGH_SHELF -> {
                    val s = 2.0 * sqrt(a) * alpha
                    b0 = a * ((a + 1.0) + (a - 1.0) * cosW0 + s)
                    b1 = -2.0 * a * ((a - 1.0) + (a + 1.0) * cosW0)
                    b2 = a * ((a + 1.0) + (a - 1.0) * cosW0 - s)
                    a0 = (a + 1.0) - (a - 1.0) * cosW0 + s
                    a1 = 2.0 * ((a - 1.0) - (a + 1.0) * cosW0)
                    a2 = (a + 1.0) - (a - 1.0) * cosW0 - s
                }
            }

            val numRe = b0 + b1 * cosW + b2 * cos2W
            val numIm = -(b1 * sinW + b2 * sin2W)
            val denRe = a0 + a1 * cosW + a2 * cos2W
            val denIm = -(a1 * sinW + a2 * sin2W)
            val magSq = (numRe * numRe + numIm * numIm) / (denRe * denRe + denIm * denIm).coerceAtLeast(1e-18)
            totalDb += 10.0 * log10(magSq.coerceAtLeast(1e-12))
        }
        return totalDb
    }

    /** Generates log-spaced frequencies between 20 Hz and 20,000 Hz for Compose Canvas plotting. */
    fun logFrequencies(steps: Int = 128): DoubleArray {
        val minLog = ln(20.0)
        val maxLog = ln(20_000.0)
        return DoubleArray(steps) { i ->
            kotlin.math.exp(minLog + (maxLog - minLog) * i / (steps - 1))
        }
    }

    /** Exports bands to standard EqualizerAPO / AutoEQ / Squiglink text format. */
    fun exportAutoEqText(config: PeqConfiguration): String = buildString {
        val pre = if (config.autoPreGain) computeAutoPreGainDb(config.bands) else config.preGainDb
        appendLine("Preamp: ${"%.1f".format(pre)} dB")
        config.bands.forEachIndexed { idx, b ->
            val typeStr = when (b.filterType) {
                EqFilterType.PEAKING -> "PK"
                EqFilterType.LOW_SHELF -> "LSC"
                EqFilterType.HIGH_SHELF -> "HSC"
            }
            appendLine(
                "Filter ${idx + 1}: ON $typeStr Fc ${b.frequencyHz} Hz Gain ${"%.1f".format(b.gainDb)} dB Q ${"%.3f".format(b.qFactor)}"
            )
        }
    }

    /** Parses up to 5 bands from standard AutoEQ / EqualizerAPO text. */
    fun parseAutoEqText(text: String): PeqConfiguration? {
        val filterRegex = Regex(
            """Filter\s+\d+:\s+ON\s+(PK|LSC|LSQ|LS|HSC|HSQ|HS)\s+Fc\s+(\d+(?:\.\d+)?)\s*Hz\s+Gain\s+([+-]?\d+(?:\.\d+)?)\s*dB\s+Q\s+(\d+(?:\.\d+)?)""",
            RegexOption.IGNORE_CASE,
        )
        val preampRegex = Regex("""Preamp:\s*([+-]?\d+(?:\.\d+)?)\s*dB""", RegexOption.IGNORE_CASE)
        val parsed = filterRegex.findAll(text).take(5).mapIndexed { idx, m ->
            val type = when (m.groupValues[1].uppercase()) {
                "LSC", "LSQ", "LS" -> EqFilterType.LOW_SHELF
                "HSC", "HSQ", "HS" -> EqFilterType.HIGH_SHELF
                else -> EqFilterType.PEAKING
            }
            PeqBand(
                index = idx,
                frequencyHz = m.groupValues[2].toFloat().toInt().coerceIn(20, 20_000),
                gainDb = m.groupValues[3].toFloat().coerceIn(-12f, 12f),
                qFactor = m.groupValues[4].toFloat().coerceIn(0.1f, 12f),
                filterType = type,
            )
        }.toList()
        if (parsed.isEmpty()) return null
        val padded = parsed + PeqConfiguration.defaultBands().drop(parsed.size)
        val pre = preampRegex.find(text)?.groupValues?.get(1)?.toFloatOrNull()
        return PeqConfiguration(
            preGainDb = pre ?: computeAutoPreGainDb(padded),
            autoPreGain = pre == null,
            bands = padded.take(5),
        )
    }
}
