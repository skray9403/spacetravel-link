package com.skray9403.spacetravellink.protocol

import java.io.ByteArrayOutputStream

/**
 * Qualcomm GAIA v3 packet over RFCOMM/SPP:
 *   [0]    0xFF (SOF)
 *   [1]    version (0x03 request, 0x03 or 0x04 response)
 *   [2]    flags (0x00; bit 0 = checksum present)
 *   [3]    payload length (excludes 4-byte vendor+cmd header)
 *   [4..5] vendor ID (u16 BE, 0x001D)
 *   [6..7] command word (u16 BE): (feature << 9) | (type << 7) | cmdId
 *   [8..]  payload bytes
 */
data class GaiaFrame(
    val vendorId: Int = GaiaConstants.VENDOR_QTIL,
    val featureId: Int,
    val packetType: Int,
    val commandId: Int,
    val payload: ByteArray = ByteArray(0),
    val version: Byte = GaiaConstants.PROTOCOL_VERSION_REQUEST,
    val flags: Byte = GaiaConstants.FLAGS_NONE,
) {
    val commandWord: Int
        get() = ((featureId and 0x7F) shl 9) or ((packetType and 0x03) shl 7) or (commandId and 0x7F)

    fun toRfcommBytes(): ByteArray {
        require(payload.size <= 255) { "RFCOMM GAIA payload exceeds 255 bytes: ${payload.size}" }
        val out = ByteArray(8 + payload.size)
        out[0] = GaiaConstants.SOF
        out[1] = version
        out[2] = flags
        out[3] = (payload.size and 0xFF).toByte()
        out[4] = ((vendorId ushr 8) and 0xFF).toByte()
        out[5] = (vendorId and 0xFF).toByte()
        val cw = commandWord
        out[6] = ((cw ushr 8) and 0xFF).toByte()
        out[7] = (cw and 0xFF).toByte()
        payload.copyInto(out, destinationOffset = 8)
        return out
    }

    fun toHexString(): String = toRfcommBytes().toHex()

    override fun equals(other: Any?): Boolean {
        if (this === other) return true
        if (other !is GaiaFrame) return false
        return vendorId == other.vendorId &&
            featureId == other.featureId &&
            packetType == other.packetType &&
            commandId == other.commandId &&
            payload.contentEquals(other.payload)
    }

    override fun hashCode(): Int {
        var result = vendorId
        result = 31 * result + featureId
        result = 31 * result + packetType
        result = 31 * result + commandId
        result = 31 * result + payload.contentHashCode()
        return result
    }

    companion object {
        fun command(
            featureId: Int,
            commandId: Int,
            payload: ByteArray = ByteArray(0),
        ): GaiaFrame = GaiaFrame(
            featureId = featureId,
            packetType = GaiaConstants.TYPE_COMMAND,
            commandId = commandId,
            payload = payload,
        )

        fun decodeCommandWord(word: Int): Triple<Int, Int, Int> {
            val feature = (word ushr 9) and 0x7F
            val type = (word ushr 7) and 0x03
            val cmd = word and 0x7F
            return Triple(feature, type, cmd)
        }
    }
}

/**
 * Incremental RFCOMM stream parser for GAIA v3 frames (handles v3/v4 headers and optional checksum).
 */
class GaiaStreamParser {
    private val buffer = ByteArrayOutputStream()

    fun feed(chunk: ByteArray, length: Int = chunk.size): List<GaiaFrame> {
        buffer.write(chunk, 0, length)
        val raw = buffer.toByteArray()
        val frames = mutableListOf<GaiaFrame>()
        var offset = 0

        while (offset < raw.size) {
            if (raw[offset] != GaiaConstants.SOF) {
                offset++
                continue
            }
            if (raw.size - offset < 8) break

            val ver = raw[offset + 1]
            val flags = raw[offset + 2]
            val payloadLen = raw[offset + 3].toInt() and 0xFF
            val hasChecksum = (flags.toInt() and 0x01) != 0
            val totalLen = 8 + payloadLen + if (hasChecksum) 1 else 0
            if (raw.size - offset < totalLen) break

            val vendorId = ((raw[offset + 4].toInt() and 0xFF) shl 8) or (raw[offset + 5].toInt() and 0xFF)
            val cmdWord = ((raw[offset + 6].toInt() and 0xFF) shl 8) or (raw[offset + 7].toInt() and 0xFF)
            val (feature, type, cmd) = GaiaFrame.decodeCommandWord(cmdWord)
            val payload = raw.copyOfRange(offset + 8, offset + 8 + payloadLen)

            frames.add(
                GaiaFrame(
                    vendorId = vendorId,
                    featureId = feature,
                    packetType = type,
                    commandId = cmd,
                    payload = payload,
                    version = ver,
                    flags = flags,
                )
            )
            offset += totalLen
        }

        buffer.reset()
        if (offset < raw.size) {
            buffer.write(raw, offset, raw.size - offset)
        }
        return frames
    }
}

fun ByteArray.toHex(): String = joinToString(" ") { "%02X".format(it) }

fun String.hexToByteArrayOrNull(): ByteArray? {
    val clean = replace(Regex("[^0-9a-fA-F]"), "")
    if (clean.isEmpty()) return ByteArray(0)
    if (clean.length % 2 != 0) return null
    return ByteArray(clean.length / 2) { i ->
        clean.substring(i * 2, i * 2 + 2).toInt(16).toByte()
    }
}
