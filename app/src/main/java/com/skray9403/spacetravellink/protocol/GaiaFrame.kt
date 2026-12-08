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
    val payload: ByteArray = EMPTY_BYTES,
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
        if (payload.isNotEmpty()) payload.copyInto(out, destinationOffset = 8)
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
        val EMPTY_BYTES = ByteArray(0)

        fun command(
            featureId: Int,
            commandId: Int,
            payload: ByteArray = EMPTY_BYTES,
        ): GaiaFrame = GaiaFrame(
            featureId = featureId,
            packetType = GaiaConstants.TYPE_COMMAND,
            commandId = commandId,
            payload = payload,
        )
    }
}

/**
 * Incremental RFCOMM stream parser for GAIA v3 frames with a zero-copy fast path
 * when complete frames arrive without partial leftovers.
 */
class GaiaStreamParser {
    private val leftover = ByteArrayOutputStream(64)

    fun feed(chunk: ByteArray, length: Int = chunk.size, onFrame: (GaiaFrame) -> Unit) {
        val raw: ByteArray
        val size: Int
        if (leftover.size() == 0) {
            raw = chunk
            size = length
        } else {
            leftover.write(chunk, 0, length)
            raw = leftover.toByteArray()
            size = raw.size
            leftover.reset()
        }

        var offset = 0
        while (offset < size) {
            if (raw[offset] != GaiaConstants.SOF) {
                offset++
                continue
            }
            if (size - offset < 8) break

            val ver = raw[offset + 1]
            val flags = raw[offset + 2]
            val payloadLen = raw[offset + 3].toInt() and 0xFF
            val hasChecksum = (flags.toInt() and 0x01) != 0
            val totalLen = 8 + payloadLen + if (hasChecksum) 1 else 0
            if (size - offset < totalLen) break

            val vendorId = ((raw[offset + 4].toInt() and 0xFF) shl 8) or (raw[offset + 5].toInt() and 0xFF)
            val cmdWord = ((raw[offset + 6].toInt() and 0xFF) shl 8) or (raw[offset + 7].toInt() and 0xFF)
            val payload = if (payloadLen == 0) GaiaFrame.EMPTY_BYTES else raw.copyOfRange(offset + 8, offset + 8 + payloadLen)

            onFrame(
                GaiaFrame(
                    vendorId = vendorId,
                    featureId = (cmdWord ushr 9) and 0x7F,
                    packetType = (cmdWord ushr 7) and 0x03,
                    commandId = cmdWord and 0x7F,
                    payload = payload,
                    version = ver,
                    flags = flags,
                )
            )
            offset += totalLen
        }

        if (offset < size) {
            leftover.write(raw, offset, size - offset)
        }
    }
}

private val HEX_CHARS = "0123456789ABCDEF".toCharArray()

fun ByteArray.toHex(): String {
    if (isEmpty()) return ""
    val out = CharArray(size * 3 - 1)
    for (i in indices) {
        val v = this[i].toInt() and 0xFF
        val p = i * 3
        out[p] = HEX_CHARS[v ushr 4]
        out[p + 1] = HEX_CHARS[v and 0x0F]
        if (i + 1 < size) out[p + 2] = ' '
    }
    return String(out)
}

fun String.hexToByteArrayOrNull(): ByteArray? {
    val hex = StringBuilder(length)
    for (ch in this) {
        if (ch in '0'..'9' || ch in 'a'..'f' || ch in 'A'..'F') hex.append(ch)
    }
    if (hex.isEmpty()) return GaiaFrame.EMPTY_BYTES
    if (hex.length and 1 != 0) return null
    return ByteArray(hex.length / 2) { i ->
        ((Character.digit(hex[i * 2], 16) shl 4) or Character.digit(hex[i * 2 + 1], 16)).toByte()
    }
}
