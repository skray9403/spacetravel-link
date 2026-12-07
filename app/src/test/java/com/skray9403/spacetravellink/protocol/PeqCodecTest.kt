package com.skray9403.spacetravellink.protocol

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Test

class PeqCodecTest {
    @Test
    fun encodeAndDecodeBluetrumPeqMatchesCapturedLayout() {
        val cfg = PeqConfiguration(
            preGainDb = -3.1f,
            autoPreGain = false,
            bands = listOf(
                PeqBand(0, 20, 0.7068f, EqFilterType.PEAKING, -2.5f),
                PeqBand(1, 200, 0.7068f, EqFilterType.PEAKING, 0f),
                PeqBand(2, 2000, 0.7068f, EqFilterType.PEAKING, 0f),
                PeqBand(3, 12000, 0.7068f, EqFilterType.PEAKING, 0f),
                PeqBand(4, 20000, 0.7068f, EqFilterType.PEAKING, 3.0f),
            ),
        )
        val encoded = PeqCodec.encodeSetBandsPayload(cfg)
        assertEquals(4 + 5 * 7, encoded.size)
        assertEquals("00 04 FF 46", encoded.copyOfRange(0, 4).toHex())

        val decoded = PeqCodec.decodeBandsPayload(encoded)
        assertNotNull(decoded)
        assertEquals(5, decoded!!.bands.size)
        assertEquals(20, decoded.bands[0].frequencyHz)
        assertEquals(-2.5f, decoded.bands[0].gainDb, 0.02f)
        assertEquals(3.0f, decoded.bands[4].gainDb, 0.02f)
    }

    @Test
    fun autoEqRoundTripPreservesBands() {
        val cfg = PeqConfiguration(
            preGainDb = -2.2f,
            autoPreGain = false,
            bands = listOf(
                PeqBand(0, 35, 0.71f, EqFilterType.LOW_SHELF, 2.0f),
                PeqBand(1, 250, 1.1f, EqFilterType.PEAKING, -1.5f),
                PeqBand(2, 2000, 1.4f, EqFilterType.PEAKING, 1.0f),
                PeqBand(3, 8000, 2.0f, EqFilterType.PEAKING, -2.0f),
                PeqBand(4, 15000, 0.71f, EqFilterType.HIGH_SHELF, 1.5f),
            ),
        )
        val text = PeqCodec.exportAutoEqText(cfg)
        val parsed = PeqCodec.parseAutoEqText(text)
        assertNotNull(parsed)
        assertEquals(35, parsed!!.bands[0].frequencyHz)
        assertEquals(EqFilterType.LOW_SHELF, parsed.bands[0].filterType)
        assertEquals(-1.5f, parsed.bands[1].gainDb, 0.05f)
    }
}
