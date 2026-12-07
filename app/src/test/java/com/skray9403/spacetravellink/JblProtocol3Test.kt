package com.skray9403.spacetravellink

import com.skray9403.spacetravellink.protocol.EqFilterType
import com.skray9403.spacetravellink.protocol.JblProtocol3
import com.skray9403.spacetravellink.protocol.JblSmartAudioMode
import com.skray9403.spacetravellink.protocol.PeqBand
import com.skray9403.spacetravellink.protocol.PeqConfiguration
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertThrows
import org.junit.Assert.assertTrue
import org.junit.Test

class JblProtocol3Test {
    @Test
    fun standardFrameRoundTrip() {
        val raw = JblProtocol3.setVoiceAware(3)
        assertEquals(0xAA, raw[0].toInt() and 0xFF)
        assertEquals(JblProtocol3.Cmd.VOICE_AWARE, raw[1].toInt() and 0xFF)
        assertEquals(2, raw[2].toInt() and 0xFF)
        val parsed = JblProtocol3.parse(raw)
        assertNotNull(parsed)
        assertEquals(JblProtocol3.Cmd.VOICE_AWARE, parsed!!.cmd)
        assertEquals(3, parsed.payload[1].toInt() and 0xFF)
    }

    @Test
    fun batteryAndAutoPowerOffParsing() {
        // Real 0x25 payload pattern from Protocol 3 headset: sub 0x02, type 0x01, 0x00, 0x00, 0x50 (80%)
        val pct = JblProtocol3.parseBatteryPercent(byteArrayOf(0x02, 0x01, 0x00, 0x00, 0x50, 0x50, 0xFF.toByte()))
        assertEquals(80, pct)

        val autoOffFrame = JblProtocol3.setAutoPowerOff(enabled = true, minutes = 30)
        val parsed = JblProtocol3.parse(autoOffFrame)!!
        val (on, mins) = JblProtocol3.parseAutoPowerOff(parsed.payload)!!
        assertTrue(on)
        assertEquals(30, mins)

        val disabled = JblProtocol3.parse(JblProtocol3.setAutoPowerOff(false, 60))!!
        val (on2, mins2) = JblProtocol3.parseAutoPowerOff(disabled.payload)!!
        assertFalse(on2)
        assertEquals(60, mins2)
    }

    @Test
    fun customEqFrameAndSmartSwitchEncoding() {
        val eq = PeqConfiguration(
            preGainDb = -1.5f,
            bands = listOf(
                PeqBand(0, 60, 0.707f, EqFilterType.LOW_SHELF, 2.5f),
                PeqBand(1, 1000, 1.0f, EqFilterType.PEAKING, -1.0f),
            ),
        )
        val encoded = JblProtocol3.encodeCustomEq(eq)
        assertEquals(0xAA, encoded[0].toInt() and 0xFF)
        assertEquals(JblProtocol3.Cmd.CUSTOM_EQ_SET, encoded[1].toInt() and 0xFF)
        assertEquals(4 + 19 + 2 * 16, encoded.size)

        val video = JblProtocol3.setSmartSwitch(JblSmartAudioMode.VIDEO)
        assertEquals(JblProtocol3.Cmd.SMART_SWITCH_SET, video[1].toInt() and 0xFF)
        assertEquals(8, video[2].toInt() and 0xFF)
    }

    @Test
    fun blocksDestructiveFactoryReset() {
        assertThrows(IllegalArgumentException::class.java) {
            JblProtocol3.frame(JblProtocol3.Cmd.FACTORY_RESET_BLOCKED)
        }
    }
}
