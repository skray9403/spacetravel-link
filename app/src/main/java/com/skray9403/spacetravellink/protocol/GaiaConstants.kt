package com.skray9403.spacetravellink.protocol

import java.util.UUID

/**
 * Hardware-verified Qualcomm GAIA v3 constants for MOONDROP Space Travel 2 (MD-TWS-046).
 */
object GaiaConstants {
    /** Standard Bluetooth Classic SPP (RFCOMM) UUID used by Space Travel 2. */
    val SPP_UUID: UUID = UUID.fromString("00001101-0000-1000-8000-00805F9B34FB")

    const val SOF: Byte = 0xFF.toByte()
    const val PROTOCOL_VERSION_REQUEST: Byte = 0x03
    const val PROTOCOL_VERSION_RESPONSE_V4: Byte = 0x04
    const val FLAGS_NONE: Byte = 0x00

    /** Qualcomm Technologies International vendor ID (29 decimal). */
    const val VENDOR_QTIL: Int = 0x001D

    // GAIA v3 packet types (bits 8..7 of command word)
    const val TYPE_COMMAND: Int = 0
    const val TYPE_NOTIFICATION: Int = 1
    const val TYPE_RESPONSE: Int = 2
    const val TYPE_ERROR: Int = 3

    // Features enumerated by MOONDROP Space Travel 2 (GET_SUPPORTED_FEATURES)
    object Feature {
        const val BASIC: Int = 0x00
        const val EARBUD: Int = 0x01
        const val MUSIC_PROCESSING: Int = 0x05
        const val AUDIO_CURATION: Int = 0x08
        const val BATTERY: Int = 0x0D
        const val VOICE: Int = 0x0E
        const val DAC_GAIN: Int = 0x0F
        const val CODEC_TYPE: Int = 0x10
        const val ONEBRINGTWO: Int = 0x14
        const val BT_ADDRESS: Int = 0x15

        fun label(id: Int): String = when (id) {
            BASIC -> "BASIC"
            EARBUD -> "EARBUD"
            MUSIC_PROCESSING -> "MUSIC_PROCESSING (EQ/PEQ)"
            AUDIO_CURATION -> "AUDIO_CURATION (ANC)"
            BATTERY -> "BATTERY"
            VOICE -> "VOICE"
            DAC_GAIN -> "DAC_GAIN"
            CODEC_TYPE -> "CODEC_TYPE"
            ONEBRINGTWO -> "ONEBRINGTWO (Dual-Device)"
            BT_ADDRESS -> "BT_ADDRESS"
            else -> "FEATURE_0x${id.toString(16).uppercase().padStart(2, '0')}"
        }
    }

    object BasicCmd {
        const val GET_API_VERSION: Int = 0x00
        const val GET_SUPPORTED_FEATURES: Int = 0x01
        const val REGISTER_NOTIFICATION: Int = 0x07
    }

    object BatteryCmd {
        const val GET_SUPPORTED_BATTERIES: Int = 0x00
        const val GET_BATTERY_LEVELS: Int = 0x01
    }

    object AudioCurationCmd {
        const val GET_MODES_COUNT: Int = 0x02
        const val GET_CURRENT_MODE: Int = 0x03
        const val SET_MODE: Int = 0x04
        const val GET_ACTION_CONFIG: Int = 0x29
        const val SET_ACTION_CONFIG: Int = 0x2A
    }

    object MusicProcessingCmd {
        const val GET_EQ_STATE: Int = 0x00
        const val GET_AVAILABLE_PRESETS: Int = 0x01
        const val GET_ACTIVE_PRESET: Int = 0x02
        const val SET_ACTIVE_PRESET: Int = 0x03
        const val GET_USER_BAND_COUNT: Int = 0x04
        const val GET_USER_BANDS: Int = 0x05
        const val SET_USER_BANDS_BLUETRUM: Int = 0x06
    }

    const val CUSTOM_EQ_PRESET_ID: Int = 0x3F

    object DacGainCmd {
        const val GET_DAC_GAIN = 0x01
        const val SET_DAC_GAIN = 0x02
    }

    object MultipointCmd {
        const val GET_MULTIPOINT = 0x01
        const val SET_MULTIPOINT = 0x02
    }
}
