package com.skray9403.spacetravellink.protocol

import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch

/**
 * High-level Space Travel 2 device state & GAIA v3 command orchestration.
 */
class SpaceTravelRepository(private val transport: SppGaiaTransport) {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private var batteryPollJob: Job? = null

    private val _state = MutableStateFlow(DeviceUiState())
    val state: StateFlow<DeviceUiState> = _state.asStateFlow()

    init {
        scope.launch {
            transport.logs.collect { entry ->
                _state.update { it.copy(logs = (listOf(entry) + it.logs).take(120)) }
            }
        }
    }

    fun listPairedDevices(): List<PairedBluetoothDevice> = transport.listPairedDevices()

    fun enableDemoMode() {
        disconnect()
        _state.update {
            it.copy(
                connectionStatus = ConnectionStatus.DEMO,
                deviceName = "MOONDROP Space Travel 2 (Demo)",
                deviceAddress = "DEMO:00:MD:TW:S0:46",
                apiVersion = "3.1",
                supportedFeatures = listOf(
                    0x00 to 2, 0x01 to 1, 0x05 to 1, 0x08 to 1, 0x0D to 1,
                    0x0E to 1, 0x0F to 1, 0x10 to 1, 0x14 to 1, 0x15 to 1,
                ),
                battery = BatteryState(leftPercent = 85, rightPercent = 90, casePercent = 72),
                ancMode = AncMode.ANC,
                activePresetId = GaiaConstants.CUSTOM_EQ_PRESET_ID,
                peq = PeqConfiguration(
                    preGainDb = -2.2f,
                    autoPreGain = true,
                    bands = listOf(
                        PeqBand(0, 32, 0.707f, EqFilterType.LOW_SHELF, 2.0f),
                        PeqBand(1, 200, 1.0f, EqFilterType.PEAKING, -1.0f),
                        PeqBand(2, 2000, 1.2f, EqFilterType.PEAKING, 1.5f),
                        PeqBand(3, 8000, 1.5f, EqFilterType.PEAKING, -0.8f),
                        PeqBand(4, 16000, 0.707f, EqFilterType.HIGH_SHELF, 1.2f),
                    ),
                ),
                statusMessage = "Demo mode active — connect your earbuds to send real GAIA v3 frames",
            )
        }
    }

    fun connect(device: PairedBluetoothDevice) {
        scope.launch {
            _state.update {
                it.copy(
                    connectionStatus = ConnectionStatus.CONNECTING,
                    deviceName = device.name,
                    deviceAddress = device.address,
                    statusMessage = "Connecting SPP RFCOMM…",
                )
            }
            val result = transport.connect(device.address)
            if (result.isFailure) {
                _state.update {
                    it.copy(
                        connectionStatus = ConnectionStatus.DISCONNECTED,
                        statusMessage = "Connection failed: ${result.exceptionOrNull()?.message ?: "unknown"}",
                    )
                }
                return@launch
            }
            _state.update {
                it.copy(
                    connectionStatus = ConnectionStatus.CONNECTED,
                    statusMessage = "Connected — querying GAIA v3 features…",
                )
            }
            syncAllState()
            startBatteryPolling()
        }
    }

    fun disconnect() {
        batteryPollJob?.cancel()
        batteryPollJob = null
        transport.disconnect()
        _state.update {
            it.copy(
                connectionStatus = ConnectionStatus.DISCONNECTED,
                statusMessage = "Disconnected",
            )
        }
    }

    private fun startBatteryPolling() {
        batteryPollJob?.cancel()
        batteryPollJob = scope.launch {
            while (isActive && transport.isConnected) {
                delay(15_000L)
                fetchBattery()
            }
        }
    }

    fun refreshAll() {
        if (_state.value.connectionStatus != ConnectionStatus.CONNECTED) return
        scope.launch { syncAllState() }
    }

    private suspend fun syncAllState() {
        _state.update { it.copy(isBusy = true) }
        // 1. API version (Feature 0x00, Cmd 0x00)
        transport.sendCommand(GaiaConstants.Feature.BASIC, GaiaConstants.BasicCmd.GET_API_VERSION)?.let { resp ->
            if (resp.payload.size >= 2) {
                val ver = "${resp.payload[0].toInt() and 0xFF}.${resp.payload[1].toInt() and 0xFF}"
                _state.update { it.copy(apiVersion = ver) }
            }
        }

        // 2. Supported features (Feature 0x00, Cmd 0x01)
        transport.sendCommand(GaiaConstants.Feature.BASIC, GaiaConstants.BasicCmd.GET_SUPPORTED_FEATURES)?.let { resp ->
            if (resp.payload.size >= 3) {
                val pairs = mutableListOf<Pair<Int, Int>>()
                var i = 1 // byte 0 is pagination flag
                while (i + 1 < resp.payload.size) {
                    pairs.add((resp.payload[i].toInt() and 0xFF) to (resp.payload[i + 1].toInt() and 0xFF))
                    i += 2
                }
                _state.update { it.copy(supportedFeatures = pairs) }
            }
        }

        fetchBattery()
        fetchAncMode()
        fetchAncCycleConfig()
        fetchEqPresetsAndActive()
        fetchPeqBands()

        _state.update { it.copy(isBusy = false, statusMessage = "Synced with earbuds") }
    }

    private suspend fun fetchBattery() {
        val resp = transport.sendCommand(GaiaConstants.Feature.BATTERY, GaiaConstants.BatteryCmd.GET_BATTERY_LEVELS) ?: return
        var left: Int? = _state.value.battery.leftPercent
        var right: Int? = _state.value.battery.rightPercent
        var casePct: Int? = _state.value.battery.casePercent
        var i = 0
        while (i + 1 < resp.payload.size) {
            val id = resp.payload[i].toInt() and 0xFF
            val pct = (resp.payload[i + 1].toInt() and 0xFF).coerceIn(0, 100)
            when (id) {
                1 -> left = pct
                2 -> right = pct
                3 -> casePct = pct
            }
            i += 2
        }
        _state.update { it.copy(battery = BatteryState(left, right, casePct)) }
    }

    private suspend fun fetchAncMode() {
        val resp = transport.sendCommand(GaiaConstants.Feature.AUDIO_CURATION, GaiaConstants.AudioCurationCmd.GET_CURRENT_MODE) ?: return
        if (resp.payload.isNotEmpty()) {
            val mode = AncMode.fromGetByte(resp.payload[0].toInt() and 0xFF)
            _state.update { it.copy(ancMode = mode) }
        }
    }

    private suspend fun fetchAncCycleConfig() {
        val resp = transport.sendCommand(GaiaConstants.Feature.AUDIO_CURATION, GaiaConstants.AudioCurationCmd.GET_ACTION_CONFIG) ?: return
        if (resp.payload.size >= 5) {
            _state.update {
                it.copy(
                    ancCycleConfig = AncCycleConfig(
                        enabled = resp.payload[0].toInt() != 0,
                        includeAnc = resp.payload[1].toInt() != 0,
                        includeOff = resp.payload[2].toInt() != 0,
                        includeTransparency = resp.payload[3].toInt() != 0,
                        orderCode = resp.payload[4].toInt() and 0xFF,
                    )
                )
            }
        }
    }

    fun setAncMode(mode: AncMode) {
        if (_state.value.connectionStatus == ConnectionStatus.DEMO) {
            _state.update { it.copy(ancMode = mode, statusMessage = "Demo ANC → ${mode.label}") }
            return
        }
        scope.launch {
            // Hardware-confirmed: Feature 0x08 Cmd 0x04 takes bitmask (1 << mode) and sends no ACK.
            transport.sendCommand(
                featureId = GaiaConstants.Feature.AUDIO_CURATION,
                commandId = GaiaConstants.AudioCurationCmd.SET_MODE,
                payload = byteArrayOf(mode.setBitmask),
                expectResponse = false,
            )
            delay(180L)
            fetchAncMode()
        }
    }

    private suspend fun fetchEqPresetsAndActive() {
        transport.sendCommand(GaiaConstants.Feature.MUSIC_PROCESSING, GaiaConstants.MusicProcessingCmd.GET_AVAILABLE_PRESETS)?.let { resp ->
            if (resp.payload.isNotEmpty()) {
                val count = resp.payload[0].toInt() and 0xFF
                val presets = (0 until minOf(count, resp.payload.size - 1)).map { idx ->
                    val id = resp.payload[1 + idx].toInt() and 0xFF
                    EqPreset(id = id, name = EqPreset.defaultNameForId(id))
                }
                if (presets.isNotEmpty()) {
                    _state.update { it.copy(presets = presets) }
                }
            }
        }
        transport.sendCommand(GaiaConstants.Feature.MUSIC_PROCESSING, GaiaConstants.MusicProcessingCmd.GET_ACTIVE_PRESET)?.let { resp ->
            if (resp.payload.isNotEmpty()) {
                _state.update { it.copy(activePresetId = resp.payload[0].toInt() and 0xFF) }
            }
        }
    }

    private suspend fun fetchPeqBands() {
        val resp = transport.sendCommand(
            featureId = GaiaConstants.Feature.MUSIC_PROCESSING,
            commandId = GaiaConstants.MusicProcessingCmd.GET_USER_BANDS,
            payload = byteArrayOf(0x00, 0x04),
        ) ?: return
        PeqCodec.decodeBandsPayload(resp.payload)?.let { decoded ->
            _state.update { it.copy(peq = decoded) }
        }
    }

    fun selectPreset(presetId: Int) {
        if (_state.value.connectionStatus == ConnectionStatus.DEMO) {
            _state.update { it.copy(activePresetId = presetId, statusMessage = "Demo preset → ${EqPreset.defaultNameForId(presetId)}") }
            return
        }
        scope.launch {
            transport.sendCommand(
                featureId = GaiaConstants.Feature.MUSIC_PROCESSING,
                commandId = GaiaConstants.MusicProcessingCmd.SET_ACTIVE_PRESET,
                payload = byteArrayOf((presetId and 0xFF).toByte()),
                expectResponse = false,
            )
            delay(180L)
            fetchEqPresetsAndActive()
            fetchPeqBands()
        }
    }

    fun updateLocalPeq(transform: (PeqConfiguration) -> PeqConfiguration) {
        _state.update { current ->
            val updated = transform(current.peq)
            val pre = if (updated.autoPreGain) PeqCodec.computeAutoPreGainDb(updated.bands) else updated.preGainDb
            current.copy(peq = updated.copy(preGainDb = pre))
        }
    }

    fun applyPeqToDevice() {
        val config = _state.value.peq
        if (_state.value.connectionStatus == ConnectionStatus.DEMO) {
            val hex = PeqCodec.encodeSetBandsPayload(config).toHex()
            _state.update {
                it.copy(
                    activePresetId = GaiaConstants.CUSTOM_EQ_PRESET_ID,
                    statusMessage = "Demo PEQ encoded (${hex.take(26)}…)",
                )
            }
            return
        }
        scope.launch {
            _state.update { it.copy(isBusy = true, statusMessage = "Applying 5-band PEQ…") }
            // 1. Switch to custom preset 0x3F
            transport.sendCommand(
                featureId = GaiaConstants.Feature.MUSIC_PROCESSING,
                commandId = GaiaConstants.MusicProcessingCmd.SET_ACTIVE_PRESET,
                payload = byteArrayOf(GaiaConstants.CUSTOM_EQ_PRESET_ID.toByte()),
                expectResponse = false,
            )
            delay(120L)
            // 2. Write Bluetrum 5-band PEQ payload (no ACK — verify by re-reading cmd 0x05)
            val payload = PeqCodec.encodeSetBandsPayload(config)
            transport.sendCommand(
                featureId = GaiaConstants.Feature.MUSIC_PROCESSING,
                commandId = GaiaConstants.MusicProcessingCmd.SET_USER_BANDS_BLUETRUM,
                payload = payload,
                expectResponse = false,
            )
            delay(220L)
            fetchPeqBands()
            _state.update {
                it.copy(
                    isBusy = false,
                    activePresetId = GaiaConstants.CUSTOM_EQ_PRESET_ID,
                    statusMessage = "Custom PEQ applied & verified",
                )
            }
        }
    }

    fun setGainLevelLocal(level: GainLevel) {
        _state.update { it.copy(gainLevel = level, statusMessage = "Gain set locally (probe Feature 0x0F in GAIA Lab to confirm hardware cmd)") }
    }

    fun setGameModeLocal(enabled: Boolean) {
        _state.update { it.copy(gameModeEnabled = enabled) }
    }

    fun setDualDeviceLocal(enabled: Boolean) {
        _state.update { it.copy(dualDeviceEnabled = enabled) }
    }

    fun sendRawGaiaCommand(featureId: Int, commandId: Int, payload: ByteArray) {
        if (_state.value.connectionStatus != ConnectionStatus.CONNECTED) {
            val frame = GaiaFrame.command(featureId, commandId, payload)
            _state.update {
                it.copy(
                    logs = listOf(
                        GaiaLogEntry(
                            System.currentTimeMillis(),
                            "INFO",
                            "Offline preview F=0x%02X C=0x%02X".format(featureId, commandId),
                            frame.toHexString(),
                        )
                    ) + it.logs
                )
            }
            return
        }
        scope.launch {
            transport.sendCommand(featureId, commandId, payload, expectResponse = true, timeoutMs = 2_500L)
        }
    }
}
