package com.skray9403.spacetravellink.protocol

import java.nio.ByteBuffer
import java.nio.ByteOrder
import java.util.UUID

/**
 * Clean-room Harman / JBL Protocol 3 codec for JBL Tune 520BT & 720BT over BLE GATT.
 *
 * Frame formats:
 * - Standard 1-byte length: `AA <cmd> <len> <payload...>`
 * - Multi-packet Custom EQ (0x41): `AA <cmd> <len> <packetCount> <payload...>`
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
        const val CUSTOM_EQ_GET = 0x42
        const val CUSTOM_EQ_RET = 0x43
        const val SMART_SWITCH_SET = 0x81
        const val SMART_SWITCH_GET = 0x82
        const val SMART_SWITCH_RET = 0x83
        const val VOICE_PROMPT = 0x93
        const val SERIAL_NUMBER = 0x94
        const val FACTORY_RESET_BLOCKED = 0x95
        const val VOICE_AWARE = 0x98
        const val LR_BALANCE = 0xA8
    }

    val BLOCKED_CMDS: Set<Int> = setOf(Cmd.FACTORY_RESET_BLOCKED)

    // Harman CmdBase.values lookup table
    private val VALUES = intArrayOf(
        0, 1, 2, 3, 4, 5, 6, 7, 8, 9, 10, 11, 12, 13, 14, 15,
        0xFD, 0xFE, 0xFF, 16, 17, 18, 19,
    )

    fun mapValue(v: Int): Int = if (v in VALUES.indices) VALUES[v] else (v and 0xFF)

    data class ParsedFrame(
        val cmd: Int,
        val payload: ByteArray,
    )

    /** Builds standard `AA <cmd> <len> <payload>` frame. */
    fun frame(cmd: Int, payload: ByteArray = ByteArray(0)): ByteArray {
        require(cmd !in BLOCKED_CMDS) { "Destructive JBL command 0x%02X is blocked".format(cmd) }
        require(payload.size <= 0xFF) { "Payload exceeds 255 bytes" }
        val out = ByteArray(3 + payload.size)
        out[0] = HEADER.toByte()
        out[1] = (cmd and 0xFF).toByte()
        out[2] = (payload.size and 0xFF).toByte()
        payload.copyInto(out, 3)
        return out
    }

    /** Builds multi-packet `AA <cmd> <len> <packetCount> <payload>` frame (used by Custom EQ 0x41). */
    fun frame3(cmd: Int, payload: ByteArray, chunkSize: Int = 79): ByteArray {
        require(cmd !in BLOCKED_CMDS) { "Destructive JBL command 0x%02X is blocked".format(cmd) }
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
        if (3 + len1 == bytes.size) {
            return ParsedFrame(cmd, bytes.copyOfRange(3, bytes.size))
        }
        if (bytes.size >= 4) {
            val len2 = len1 or ((bytes[3].toInt() and 0xFF) shl 8)
            if (4 + len2 == bytes.size) {
                return ParsedFrame(cmd, bytes.copyOfRange(4, bytes.size))
            }
        }
        if (3 + 1 + len1 == bytes.size) {
            return ParsedFrame(cmd, bytes.copyOfRange(3, bytes.size))
        }
        return ParsedFrame(cmd, bytes.copyOfRange(3, bytes.size))
    }

    // --- High-level command builders ---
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

    fun setAutoPowerOff(enabled: Boolean, minutes: Int): ByteArray {
        val packed = ((if (enabled) 1 else 0) shl 7) or (minutes.coerceIn(1, 127) and 0x7F)
        return frame(Cmd.AUTO_POWER_OFF, byteArrayOf(packed.toByte()))
    }

    fun getLrBalance(): ByteArray = frame(Cmd.LR_BALANCE, byteArrayOf(0x01))
    fun setLrBalance(enabled: Boolean, level: Int): ByteArray =
        frame(Cmd.LR_BALANCE, byteArrayOf(0x00, 0x01, if (enabled) 0x01 else 0x00, 0x02, (level.coerceIn(0, 200) and 0xFF).toByte()))

    data class DeviceStatusSummary(
        val autoOffEnabled: Boolean? = null,
        val autoOffMinutes: Int? = null,
        val eqPresetId: Int? = null,
    )

    fun parseDeviceStatusSummary(payload: ByteArray): DeviceStatusSummary? {
        if (payload.isEmpty()) return null
        val type = payload[0].toInt() and 0xFF
        val d = payload.copyOfRange(1, payload.size)
        return when (type) {
            0x30 -> {
                if (d.size < 4) return null
                val autoByte = d[2].toInt() and 0xFF
                val autoOn = if (autoByte != 0xFF) (autoByte and 0x80) != 0 else null
                val autoMins = if (autoByte != 0xFF) (autoByte and 0x7F) else null
                val eqId = d[3].toInt() and 0xFF
                DeviceStatusSummary(autoOffEnabled = autoOn, autoOffMinutes = autoMins, eqPresetId = eqId)
            }
            0x33 -> {
                if (d.isEmpty()) return null
                if (d.size == 1) {
                    val b = d[0].toInt() and 0xFF
                    DeviceStatusSummary(autoOffEnabled = (b and 0x80) != 0, autoOffMinutes = b and 0x7F)
                } else {
                    val on = (d[0].toInt() and 0xFF) != 0
                    val mins = (d[1].toInt() and 0xFF) or (if (d.size >= 3) ((d[2].toInt() and 0xFF) shl 8) else 0)
                    DeviceStatusSummary(autoOffEnabled = on, autoOffMinutes = mins)
                }
            }
            0x34 -> {
                if (d.isEmpty()) return null
                DeviceStatusSummary(eqPresetId = d[0].toInt() and 0xFF)
            }
            else -> null
        }
    }

    fun parseSmartSwitch(payload: ByteArray): JblSmartAudioMode? {
        val d = skipSub(payload)
        if (d.size < 6) return null
        val aac = (d[0].toInt() and 0xFF) or ((d[1].toInt() and 0xFF) shl 8)
        val lat = (d[4].toInt() and 0xFF) or ((d[5].toInt() and 0xFF) shl 8)
        return when {
            lat in 1..95 -> JblSmartAudioMode.VIDEO
            aac >= 240 -> JblSmartAudioMode.AUDIO
            else -> JblSmartAudioMode.NORMAL
        }
    }

    fun parseLrBalance(payload: ByteArray): Pair<Boolean, Int>? {
        val d = skipSub(payload)
        var on: Boolean? = null
        var lvl: Int? = null
        var i = 0
        while (i + 1 < d.size) {
            when (d[i].toInt() and 0xFF) {
                1 -> on = (d[i + 1].toInt() and 0xFF) != 0
                2 -> lvl = (d[i + 1].toInt() and 0xFF)
            }
            i += 2
        }
        if (on == null && lvl == null) return null
        return (on ?: false) to (lvl ?: 100)
    }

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
        buf.putFloat(0f) // calibration
        buf.put(0x00.toByte()) // sampleRate index
        buf.putFloat(config.preGainDb) // leftGain
        buf.putFloat(config.preGainDb) // rightGain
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

    // --- Response decoders ---
    private fun skipSub(p: ByteArray): ByteArray =
        if (p.size > 1 && ((p[0].toInt() and 0xFF) == 0x02 || (p[0].toInt() and 0xFF) == 0x03)) {
            p.copyOfRange(1, p.size)
        } else {
            p
        }

    fun parseBatteryPercent(payload: ByteArray): Int? {
        val d = skipSub(payload)
        if (d.size < 2) return null
        for (i in 1 until d.size) {
            val v = d[i].toInt() and 0xFF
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

    fun parseVoicePromptSpoken(payload: ByteArray): Boolean? {
        if (payload.size < 2) return null
        val sub = payload[0].toInt() and 0xFF
        return if (sub == 5) (payload[1].toInt() and 0xFF) == 1 else null
    }

    fun parseAutoPowerOff(payload: ByteArray): Pair<Boolean, Int>? {
        val d = skipSub(payload)
        if (d.isEmpty()) return null
        val b = d.last().toInt() and 0xFF
        return ((b and 0x80) != 0) to (b and 0x7F)
    }

    fun parseDeviceInfoName(payload: ByteArray): String? {
        if (payload.size < 16) return null
        return payload.copyOfRange(0, 16)
            .filter { it in 32..126 }
            .map { it.toInt().toChar() }
            .joinToString("")
            .trim()
            .ifEmpty { null }
    }

    fun jblPresets(): List<EqPreset> = listOf(
        EqPreset(0, "Off"),
        EqPreset(1, "Jazz"),
        EqPreset(2, "Vocal"),
        EqPreset(3, "Bass"),
        EqPreset(8, "Extreme Bass"),
        EqPreset(19, "Club"),
        EqPreset(20, "Studio"),
        EqPreset(230, "Custom EQ", isCustom = true),
    )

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
