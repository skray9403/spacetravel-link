package com.skray9403.spacetravellink.protocol

import org.junit.Assert.assertEquals
import org.junit.Test

class GaiaFrameTest {
    @Test
    fun ancGetAndSetFramesMatchHardwareCapture() {
        val getAnc = GaiaFrame.command(
            featureId = GaiaConstants.Feature.AUDIO_CURATION,
            commandId = GaiaConstants.AudioCurationCmd.GET_CURRENT_MODE,
        )
        assertEquals("FF 03 00 00 00 1D 10 03", getAnc.toHexString())

        val setAncOn = GaiaFrame.command(
            featureId = GaiaConstants.Feature.AUDIO_CURATION,
            commandId = GaiaConstants.AudioCurationCmd.SET_MODE,
            payload = byteArrayOf(AncMode.ANC.setBitmask),
        )
        assertEquals("FF 03 00 01 00 1D 10 04 02", setAncOn.toHexString())
    }

    @Test
    fun multipointGetAndSetFramesMatchGaiaOneBringTwoSpec() {
        val getMp = GaiaFrame.command(
            featureId = GaiaConstants.Feature.ONEBRINGTWO,
            commandId = GaiaConstants.MultipointCmd.GET_MULTIPOINT,
        )
        assertEquals("FF 03 00 00 00 1D 28 01", getMp.toHexString())

        val setMpOn = GaiaFrame.command(
            featureId = GaiaConstants.Feature.ONEBRINGTWO,
            commandId = GaiaConstants.MultipointCmd.SET_MULTIPOINT,
            payload = byteArrayOf(0x01),
        )
        assertEquals("FF 03 00 01 00 1D 28 02 01", setMpOn.toHexString())
    }

    @Test
    fun streamParserHandlesV4ResponseFrame() {
        val parser = GaiaStreamParser()
        val raw = "FF 04 00 04 00 1D 1B 01 01 64 02 64".hexToByteArrayOrNull()!!
        val frames = mutableListOf<GaiaFrame>()
        parser.feed(raw) { frames.add(it) }
        assertEquals(1, frames.size)
        assertEquals(GaiaConstants.Feature.BATTERY, frames[0].featureId)
        assertEquals(GaiaConstants.TYPE_RESPONSE, frames[0].packetType)
        assertEquals(GaiaConstants.BatteryCmd.GET_BATTERY_LEVELS, frames[0].commandId)
        assertEquals("01 64 02 64", frames[0].payload.toHex())
    }
}
