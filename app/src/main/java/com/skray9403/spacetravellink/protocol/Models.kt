package com.skray9403.spacetravellink.protocol

import androidx.compose.runtime.Immutable

enum class DeviceProfile(val displayName: String, val shortLabel: String, val protocolLabel: String) {
    MOONDROP_SPACE_TRAVEL_2("MOONDROP Space Travel 2", "Space Travel 2", "GAIA v3 · SPP"),
    JBL_TUNE_520BT("JBL Tune 520BT", "JBL Tune 520BT", "Harman P3 · BLE GATT");

    companion object {
        fun isJblName(name: String): Boolean =
            name.contains("jbl", ignoreCase = true) ||
                name.contains("520bt", ignoreCase = true) ||
                name.contains("720bt", ignoreCase = true)

        fun isMoondropName(name: String): Boolean =
            name.contains("space travel", ignoreCase = true) ||
                name.contains("moondrop", ignoreCase = true)

        fun isSupportedName(name: String): Boolean = isMoondropName(name) || isJblName(name)

        fun detectFromName(name: String, fallback: DeviceProfile): DeviceProfile = when {
            isJblName(name) -> JBL_TUNE_520BT
            isMoondropName(name) -> MOONDROP_SPACE_TRAVEL_2
            else -> fallback
        }
    }
}

enum class JblSmartAudioMode(val label: String, val detail: String, val bitrate: Int, val bitpool: Int, val latencyMs: Int) {
    NORMAL("Normal", "197 kbps · 120 ms", 197, 46, 120),
    AUDIO("Audio", "256 kbps · 120 ms", 256, 46, 120),
    VIDEO("Video", "197 kbps · 90 ms", 197, 46, 90),
}

enum class AncMode(val getByte: Int, val setBitmask: Byte, val label: String) {
    OFF(getByte = 0x00, setBitmask = 0x01, label = "Off"),
    ANC(getByte = 0x01, setBitmask = 0x02, label = "ANC"),
    TRANSPARENCY(getByte = 0x02, setBitmask = 0x04, label = "Transparency");

    companion object {
        fun fromGetByte(value: Int): AncMode = entries.firstOrNull { it.getByte == value } ?: OFF
    }
}

enum class EqFilterType(val wireCode: Int, val shortLabel: String) {
    PEAKING(0, "PK"),
    LOW_SHELF(1, "LS"),
    HIGH_SHELF(2, "HS");

    companion object {
        fun fromWireCode(code: Int): EqFilterType = entries.firstOrNull { it.wireCode == code } ?: PEAKING
    }
}

@Immutable
data class PeqBand(
    val index: Int,
    val frequencyHz: Int,
    val qFactor: Float = 0.707f,
    val filterType: EqFilterType = EqFilterType.PEAKING,
    val gainDb: Float = 0f,
)

@Immutable
data class PeqConfiguration(
    val preGainDb: Float = 0f,
    val autoPreGain: Boolean = true,
    val bands: List<PeqBand> = DEFAULT_BANDS,
) {
    companion object {
        val DEFAULT_BANDS: List<PeqBand> = listOf(
            PeqBand(0, 20, 0.707f, EqFilterType.PEAKING, 0f),
            PeqBand(1, 200, 0.707f, EqFilterType.PEAKING, 0f),
            PeqBand(2, 2000, 0.707f, EqFilterType.PEAKING, 0f),
            PeqBand(3, 12000, 0.707f, EqFilterType.PEAKING, 0f),
            PeqBand(4, 20000, 0.707f, EqFilterType.PEAKING, 0f),
        )

        fun defaultBands(): List<PeqBand> = DEFAULT_BANDS
    }
}

@Immutable
data class EqPreset(
    val id: Int,
    val name: String,
    val isCustom: Boolean = (id == GaiaConstants.CUSTOM_EQ_PRESET_ID || id == 230),
) {
    companion object {
        val MOONDROP_PRESETS: List<EqPreset> = listOf(
            EqPreset(0, "Reference"),
            EqPreset(1, "Bass+"),
            EqPreset(2, "Bass-"),
            EqPreset(GaiaConstants.CUSTOM_EQ_PRESET_ID, "Custom PEQ", isCustom = true),
        )

        fun moondropPresets(): List<EqPreset> = MOONDROP_PRESETS

        fun defaultNameForId(id: Int): String = when (id) {
            0 -> "Reference"
            1 -> "Bass+"
            2 -> "Bass-"
            3 -> "Vocal"
            4 -> "Smooth"
            GaiaConstants.CUSTOM_EQ_PRESET_ID -> "Custom PEQ"
            else -> "Preset #$id"
        }
    }
}

@Immutable
data class BatteryState(
    val leftPercent: Int? = null,
    val rightPercent: Int? = null,
    val headsetPercent: Int? = null,
)

enum class AncCycleOrder(
    val wireCode: Int,
    val orderedModes: List<AncMode>,
) {
    ON_OFF_TP(0, listOf(AncMode.ANC, AncMode.OFF, AncMode.TRANSPARENCY)),
    OFF_ON_TP(1, listOf(AncMode.OFF, AncMode.ANC, AncMode.TRANSPARENCY)),
    TP_ON_OFF(2, listOf(AncMode.TRANSPARENCY, AncMode.ANC, AncMode.OFF)),
    ON_TP_OFF(3, listOf(AncMode.ANC, AncMode.TRANSPARENCY, AncMode.OFF)),
    OFF_TP_ON(4, listOf(AncMode.OFF, AncMode.TRANSPARENCY, AncMode.ANC)),
    TP_OFF_ON(5, listOf(AncMode.TRANSPARENCY, AncMode.OFF, AncMode.ANC));

    companion object {
        fun fromWireCode(code: Int): AncCycleOrder =
            entries.firstOrNull { it.wireCode == code } ?: ON_OFF_TP

        fun fromOrderedModes(modes: List<AncMode>): AncCycleOrder =
            entries.firstOrNull { it.orderedModes == modes } ?: ON_OFF_TP
    }
}

@Immutable
data class AncCycleConfig(
    val enabled: Boolean = true,
    val includeAnc: Boolean = true,
    val includeOff: Boolean = true,
    val includeTransparency: Boolean = true,
    val orderCode: Int = 0,
) {
    val order: AncCycleOrder
        get() = AncCycleOrder.fromWireCode(orderCode)

    fun isModeIncluded(mode: AncMode): Boolean = when (mode) {
        AncMode.ANC -> includeAnc
        AncMode.OFF -> includeOff
        AncMode.TRANSPARENCY -> includeTransparency
    }

    fun withModeIncluded(mode: AncMode, included: Boolean): AncCycleConfig = when (mode) {
        AncMode.ANC -> copy(includeAnc = included)
        AncMode.OFF -> copy(includeOff = included)
        AncMode.TRANSPARENCY -> copy(includeTransparency = included)
    }

    fun activeCycleModes(): List<AncMode> =
        order.orderedModes.filter { isModeIncluded(it) }

    fun toWireBytes(): ByteArray = byteArrayOf(
        if (enabled) 1 else 0,
        if (includeAnc) 1 else 0,
        if (includeOff) 1 else 0,
        if (includeTransparency) 1 else 0,
        order.wireCode.toByte(),
    )
}

enum class GainLevel(val wireCode: Int, val label: String) {
    LOW(2, "Low"),
    MEDIUM(1, "Medium"),
    HIGH(0, "High");

    companion object {
        fun fromWireCode(code: Int): GainLevel = entries.firstOrNull { it.wireCode == code } ?: MEDIUM
    }
}

@Immutable
data class PairedBluetoothDevice(
    val name: String,
    val address: String,
)

enum class ConnectionStatus {
    DISCONNECTED,
    CONNECTING,
    CONNECTED,
    DEMO,
}

@Immutable
data class GaiaLogEntry(
    val timestampMs: Long,
    val direction: String,
    val summary: String,
    val hex: String,
)

@Immutable
data class DeviceUiState(
    val activeProfile: DeviceProfile = DeviceProfile.MOONDROP_SPACE_TRAVEL_2,
    val connectionStatus: ConnectionStatus = ConnectionStatus.DISCONNECTED,
    val deviceName: String = DeviceProfile.MOONDROP_SPACE_TRAVEL_2.displayName,
    val deviceAddress: String = "",
    val connectedDevices: List<PairedBluetoothDevice> = emptyList(),
    val supportedFeatures: List<Pair<Int, Int>> = emptyList(),
    val battery: BatteryState = BatteryState(),
    val ancMode: AncMode = AncMode.OFF,
    val ancCycleConfig: AncCycleConfig = AncCycleConfig(),
    val presets: List<EqPreset> = EqPreset.MOONDROP_PRESETS,
    val activePresetId: Int = 0,
    val peq: PeqConfiguration = PeqConfiguration(),
    val gainLevel: GainLevel = GainLevel.MEDIUM,
    val gameModeEnabled: Boolean = false,
    val dualDeviceEnabled: Boolean = false,
    val jblVoiceAwareLevel: Int = 0,
    val jblSmartAudioMode: JblSmartAudioMode = JblSmartAudioMode.NORMAL,
    val jblVoicePromptsEnabled: Boolean = true,
    val jblAutoPowerOffEnabled: Boolean = true,
    val jblAutoPowerOffMinutes: Int = 30,
    val jblLrBalanceEnabled: Boolean = false,
    val jblLrBalanceLevel: Int = 100,
    val isBusy: Boolean = false,
    val statusMessage: String? = null,
)
