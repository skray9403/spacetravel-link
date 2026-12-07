package com.skray9403.spacetravellink.protocol

import androidx.compose.runtime.Immutable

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
    val bands: List<PeqBand> = defaultBands(),
) {
    companion object {
        fun defaultBands(): List<PeqBand> = listOf(
            PeqBand(0, 20, 0.707f, EqFilterType.PEAKING, 0f),
            PeqBand(1, 200, 0.707f, EqFilterType.PEAKING, 0f),
            PeqBand(2, 2000, 0.707f, EqFilterType.PEAKING, 0f),
            PeqBand(3, 12000, 0.707f, EqFilterType.PEAKING, 0f),
            PeqBand(4, 20000, 0.707f, EqFilterType.PEAKING, 0f),
        )
    }
}

@Immutable
data class EqPreset(
    val id: Int,
    val name: String,
    val isCustom: Boolean = (id == GaiaConstants.CUSTOM_EQ_PRESET_ID),
) {
    companion object {
        fun defaultNameForId(id: Int): String = when (id) {
            0 -> "Reference"
            1 -> "Basshead"
            2 -> "Monitor"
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
    val casePercent: Int? = null,
)

@Immutable
data class AncCycleConfig(
    val enabled: Boolean = true,
    val includeAnc: Boolean = true,
    val includeOff: Boolean = true,
    val includeTransparency: Boolean = true,
    val orderCode: Int = 0,
)

enum class GainLevel(val label: String) {
    LOW("Low"),
    MEDIUM("Medium"),
    HIGH("High"),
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
    val direction: String, // "TX" or "RX" or "INFO"
    val summary: String,
    val hex: String,
)

@Immutable
data class DeviceUiState(
    val connectionStatus: ConnectionStatus = ConnectionStatus.DISCONNECTED,
    val deviceName: String = "MOONDROP Space Travel 2",
    val deviceAddress: String = "",
    val apiVersion: String = "—",
    val supportedFeatures: List<Pair<Int, Int>> = emptyList(),
    val battery: BatteryState = BatteryState(),
    val ancMode: AncMode = AncMode.OFF,
    val ancCycleConfig: AncCycleConfig = AncCycleConfig(),
    val presets: List<EqPreset> = listOf(
        EqPreset(0, "Reference"),
        EqPreset(1, "Basshead"),
        EqPreset(2, "Monitor"),
        EqPreset(3, "Vocal"),
        EqPreset(4, "Smooth"),
        EqPreset(GaiaConstants.CUSTOM_EQ_PRESET_ID, "Custom PEQ", isCustom = true),
    ),
    val activePresetId: Int = 0,
    val peq: PeqConfiguration = PeqConfiguration(),
    val gainLevel: GainLevel = GainLevel.MEDIUM,
    val gameModeEnabled: Boolean = false,
    val dualDeviceEnabled: Boolean = false,
    val isBusy: Boolean = false,
    val statusMessage: String? = null,
    val logs: List<GaiaLogEntry> = emptyList(),
)
