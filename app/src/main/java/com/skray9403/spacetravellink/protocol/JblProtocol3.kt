package com.skray9403.spacetravellink.protocol

import java.nio.ByteBuffer
import java.nio.ByteOrder
import java.util.UUID

/**
 * Clean-room Harman / JBL Protocol 3 codec for JBL Tune 520BT & 720BT over BLE GATT.
 */
object JblProtocol3 {
    const val HEADER: Int = 0xAA

    val UUID_SERVICE: UUID = UUID.fromString("65786365-6c70-6f69-6e74-2e636f6d0000")
    val UUID_CHAR_01: UUID = UUID.fromString("65786365-6c70-6f69-6e74-2e636f6d0001")
    val UUID_CHAR_02: UUID = UUID.fromString("65786365-6c70-6f69-6e74-2e636f6d0002")
    val UUID_CHAR_03: UUID = UUID.fromString("65786365-6c70-6f69-6e74-2e636f6d0003")
    val UUID_CCCD: UUID = UUID.fromString("00002902-0000-1000-8000-00805f9b34fb")

    object Cmd {
        const val DEVICE_INFO_GET = 0x11
        const val DEVICE_INFO_RET = 0x12
        const val DEVICE_STATUS_GET = 0x21
        const val DEVICE_STATUS_RET = 0x22
        const val BATTERY = 0x25
        const val AUTO_POWER_OFF = 0x33
        const val EQ_PRESET_SET = 0x40
        const val CUSTOM_EQ_SET = 0x41
        const val SMART_SWITCH_SET = 0x81
        const val SMART_SWITCH_GET = 0x82
        const val SMART_SWITCH_RET = 0x83
        const val VOICE_PROMPT = 0x93
        const val FACTORY_RESET_BLOCKED = 0x95
        const val VOICE_AWARE = 0x98
        const val LR_BALANCE = 0xA8
    }

    private val VALUES = intArrayOf(
        0, 1, 2, 3, 4, 5, 6, 7, 8, 9, 10, 11, 12, 13, 14, 15,
        0xFD, 0xFE, 0xFF, 16, 17, 18, 19,
    )

    val JBL_PRESETS: List<EqPreset> = listOf(
        EqPreset(0, "Off"),
        EqPreset(1, "Jazz"),
        EqPreset(2, "Vocal"),
        EqPreset(3, "Bass"),
        EqPreset(8, "Extreme Bass"),
        EqPreset(19, "Club"),
        EqPreset(20, "Studio"),
        EqPreset(230, "Custom EQ", isCustom = true),
    )

    private fun mapValue(v: Int): Int = if (v in VALUES.indices) VALUES[v] else (v and 0xFF)

    class ParsedFrame(val cmd: Int, val payload: ByteArray)

    fun frame(cmd: Int, payload: ByteArray = GaiaFrame.EMPTY_BYTES): ByteArray {
        require(cmd != Cmd.FACTORY_RESET_BLOCKED) { "Destructive JBL command 0x95 is blocked" }
        require(payload.size <= 0xFF) { "Payload exceeds 255 bytes" }
        val out = ByteArray(3 + payload.size)
        out[0] = HEADER.toByte()
        out[1] = (cmd and 0xFF).toByte()
        out[2] = (payload.size and 0xFF).toByte()
        if (payload.isNotEmpty()) payload.copyInto(out, 3)
        return out
    }

    private fun frame3(cmd: Int, payload: ByteArray, chunkSize: Int = 79): ByteArray {
        require(cmd != Cmd.FACTORY_RESET_BLOCKED) { "Destructive JBL command 0x95 is blocked" }
        require(payload.size <= 0xFF) { "Payload exceeds 255 bytes" }
        val packetCount = ((payload.size + chunkSize - 1) / chunkSize).coerceAtLeast(1)
        val out = ByteArray(4 + payload.size)
        out[0] = HEADER.toByte()
        out[1] = (cmd and 0xFF).toByte()
        out[2] = (payload.size and 0xFF).toByte()
        out[3] = (packetCount and 0xFF).toByte()
        payload.copyInto(out, 4)
        return out
    }

    fun parse(bytes: ByteArray): ParsedFrame? {
        if (bytes.size < 3 || (bytes[0].toInt() and 0xFF) != HEADER) return null
        val cmd = bytes[1].toInt() and 0xFF
        val len1 = bytes[2].toInt() and 0xFF
        if (3 + len1 == bytes.size) return ParsedFrame(cmd, bytes.copyOfRange(3, bytes.size))
        if (bytes.size >= 4) {
            val len2 = len1 or ((bytes[3].toInt() and 0xFF) shl 8)
            if (4 + len2 == bytes.size) return ParsedFrame(cmd, bytes.copyOfRange(4, bytes.size))
        }
        return ParsedFrame(cmd, bytes.copyOfRange(3, bytes.size))
    }

    fun getDeviceInfo(): ByteArray = frame(Cmd.DEVICE_INFO_GET)
    fun getDeviceStatusSummary(): ByteArray = frame(Cmd.DEVICE_STATUS_GET, byteArrayOf(0x30))
    fun getBattery(): ByteArray = frame(Cmd.BATTERY, byteArrayOf(0x00))
    fun setEqPreset(presetId: Int): ByteArray = frame(Cmd.EQ_PRESET_SET, byteArrayOf((presetId and 0xFF).toByte()))
    fun getVoiceAware(): ByteArray = frame(Cmd.VOICE_AWARE, byteArrayOf(0x01))
    fun setVoiceAware(level: Int): ByteArray =
        frame(Cmd.VOICE_AWARE, byteArrayOf(0x00, mapValue(level.coerceIn(0, 5)).toByte()))
    fun getVoicePrompt(): ByteArray = frame(Cmd.VOICE_PROMPT, byteArrayOf(0x04))
    fun setVoicePrompt(spokenEnabled: Boolean): ByteArray =
        frame(Cmd.VOICE_PROMPT, byteArrayOf(0x03, if (spokenEnabled) 0x01 else 0x00))
    fun setAutoPowerOff(enabled: Boolean, minutes: Int): ByteArray =
        frame(Cmd.AUTO_POWER_OFF, byteArrayOf((((if (enabled) 1 else 0) shl 7) or (minutes.coerceIn(1, 127) and 0x7F)).toByte()))
    fun getLrBalance(): ByteArray = frame(Cmd.LR_BALANCE, byteArrayOf(0x01))
    fun setLrBalance(enabled: Boolean, level: Int): ByteArray =
        frame(Cmd.LR_BALANCE, byteArrayOf(0x00, 0x01, if (enabled) 0x01 else 0x00, 0x02, (level.coerceIn(0, 200) and 0xFF).toByte()))
    fun getSmartSwitch(): ByteArray = frame(Cmd.SMART_SWITCH_GET)

    fun setSmartSwitch(mode: JblSmartAudioMode): ByteArray {
        val b = mode.bitrate
        val s = mode.bitpool
        val l = mode.latencyMs
        return frame(
            Cmd.SMART_SWITCH_SET,
            byteArrayOf(
                (b and 0xFF).toByte(), ((b shr 8) and 0xFF).toByte(),
                (s and 0xFF).toByte(), ((s shr 8) and 0xFF).toByte(),
                (l and 0xFF).toByte(), ((l shr 8) and 0xFF).toByte(),
                0xFF.toByte(), 0xFF.toByte(),
            ),
        )
    }

    fun encodeCustomEq(config: PeqConfiguration, profileIndex: Int = 4, category: Int = 4): ByteArray {
        val bands = config.bands.take(15)
        val buf = ByteBuffer.allocate(19 + bands.size * 16).order(ByteOrder.LITTLE_ENDIAN)
        buf.put((profileIndex and 0xFF).toByte())
        buf.put(mapValue(category).toByte())
        buf.putFloat(0f)
        buf.put(0x00.toByte())
        buf.putFloat(config.preGainDb)
        buf.putFloat(config.preGainDb)
        buf.putInt(bands.size)
        for (band in bands) {
            val jblType = when (band.filterType) {
                EqFilterType.PEAKING -> 1
                EqFilterType.LOW_SHELF -> 2
                EqFilterType.HIGH_SHELF -> 3
            }
            buf.putInt(jblType)
            buf.putFloat(band.gainDb)
            buf.putFloat(band.frequencyHz.toFloat())
            buf.putFloat(band.qFactor)
        }
        return frame3(Cmd.CUSTOM_EQ_SET, buf.array())
    }

    class DeviceStatusSummary(
        val autoOffEnabled: Boolean? = null,
        val autoOffMinutes: Int? = null,
        val eqPresetId: Int? = null,
    )

    private fun skipSubOffset(p: ByteArray): Int =
        if (p.size > 1 && ((p[0].toInt() and 0xFF) == 0x02 || (p[0].toInt() and 0xFF) == 0x03)) 1 else 0

    fun parseDeviceStatusSummary(payload: ByteArray): DeviceStatusSummary? {
        if (payload.size < 2) return null
        return when (payload[0].toInt() and 0xFF) {
            0x30 -> {
                if (payload.size < 5) return null
                val autoByte = payload[3].toInt() and 0xFF
                DeviceStatusSummary(
                    autoOffEnabled = if (autoByte != 0xFF) (autoByte and 0x80) != 0 else null,
                    autoOffMinutes = if (autoByte != 0xFF) (autoByte and 0x7F) else null,
                    eqPresetId = payload[4].toInt() and 0xFF,
                )
            }
            0x33 -> {
                if (payload.size == 2) {
                    val b = payload[1].toInt() and 0xFF
                    DeviceStatusSummary(autoOffEnabled = (b and 0x80) != 0, autoOffMinutes = b and 0x7F)
                } else {
                    val on = (payload[1].toInt() and 0xFF) != 0
                    val mins = (payload[2].toInt() and 0xFF) or
                        (if (payload.size >= 4) ((payload[3].toInt() and 0xFF) shl 8) else 0)
                    DeviceStatusSummary(autoOffEnabled = on, autoOffMinutes = mins)
                }
            }
            0x34 -> DeviceStatusSummary(eqPresetId = payload[1].toInt() and 0xFF)
            else -> null
        }
    }

    fun parseSmartSwitch(payload: ByteArray): JblSmartAudioMode? {
        val off = skipSubOffset(payload)
        if (payload.size - off < 6) return null
        val aac = (payload[off].toInt() and 0xFF) or ((payload[off + 1].toInt() and 0xFF) shl 8)
        val lat = (payload[off + 4].toInt() and 0xFF) or ((payload[off + 5].toInt() and 0xFF) shl 8)
        return when {
            lat in 1..95 -> JblSmartAudioMode.VIDEO
            aac >= 240 -> JblSmartAudioMode.AUDIO
            else -> JblSmartAudioMode.NORMAL
        }
    }

    fun parseLrBalance(payload: ByteArray): Pair<Boolean, Int>? {
        var i = skipSubOffset(payload)
        var on: Boolean? = null
        var lvl: Int? = null
        while (i + 1 < payload.size) {
            when (payload[i].toInt() and 0xFF) {
                1 -> on = (payload[i + 1].toInt() and 0xFF) != 0
                2 -> lvl = (payload[i + 1].toInt() and 0xFF)
            }
            i += 2
        }
        return if (on == null && lvl == null) null else (on ?: false) to (lvl ?: 100)
    }

    fun parseBatteryPercent(payload: ByteArray): Int? {
        val start = skipSubOffset(payload) + 1
        for (i in start until payload.size) {
            val v = payload[i].toInt() and 0xFF
            if (v in 1..100) return v
        }
        return null
    }

    fun parseVoiceAwareLevel(payload: ByteArray): Int? {
        if (payload.size < 2) return null
        val level = payload[1].toInt() and 0xFF
        val on = if (payload.size >= 3) (payload[2].toInt() and 0xFF) != 0 else level != 0
        return if (on) level.coerceIn(0, 5) else 0
    }

    fun parseVoicePromptSpoken(payload: ByteArray): Boolean? =
        if (payload.size >= 2 && (payload[0].toInt() and 0xFF) == 5) (payload[1].toInt() and 0xFF) == 1 else null

    fun parseAutoPowerOff(payload: ByteArray): Pair<Boolean, Int>? {
        val off = skipSubOffset(payload)
        if (off >= payload.size) return null
        val b = payload.last().toInt() and 0xFF
        return ((b and 0x80) != 0) to (b and 0x7F)
    }

    fun parseDeviceInfoName(payload: ByteArray): String? {
        if (payload.size < 16) return null
        val sb = StringBuilder(16)
        for (i in 0 until 16) {
            val c = payload[i].toInt() and 0xFF
            if (c in 32..126) sb.append(c.toChar())
        }
        return sb.toString().trim().ifEmpty { null }
    }

    fun jblPresets(): List<EqPreset> = JBL_PRESETS

    fun presetNameForId(id: Int): String = when (id) {
        0 -> "Off"
        1 -> "Jazz"
        2 -> "Vocal"
        3 -> "Bass"
        8 -> "Extreme Bass"
        19 -> "Club"
        20 -> "Studio"
        230 -> "Custom EQ"
        else -> "JBL Preset #$id"
    }
}
