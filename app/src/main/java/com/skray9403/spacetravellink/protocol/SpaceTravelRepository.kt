package com.skray9403.spacetravellink.protocol

import android.content.ComponentName
import android.content.Context
import android.service.quicksettings.TileService
import com.skray9403.spacetravellink.system.SpaceTravelTileService
import com.skray9403.spacetravellink.widget.SpaceTravelWidgetProvider
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map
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
 * Unified dual-device repository:
 * - MOONDROP Space Travel 2 via Qualcomm GAIA v3 (Classic Bluetooth SPP)
 * - JBL Tune 520BT via Harman Protocol 3 (BLE GATT)
 */
class SpaceTravelRepository(
    private val gaiaTransport: SppGaiaTransport,
    private val jblTransport: JblBleTransport,
    private val appContext: Context? = null,
) {
    companion object {
        @Volatile
        private var instance: SpaceTravelRepository? = null

        fun getInstance(context: Context): SpaceTravelRepository {
            return instance ?: synchronized(this) {
                instance ?: run {
                    val appCtx = context.applicationContext
                    SpaceTravelRepository(
                        gaiaTransport = SppGaiaTransport(appCtx),
                        jblTransport = JblBleTransport(appCtx),
                        appContext = appCtx,
                    ).also { instance = it }
                }
            }
        }
    }
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private var batteryPollJob: Job? = null

    private val _state = MutableStateFlow(DeviceUiState())
    val state: StateFlow<DeviceUiState> = _state.asStateFlow()

    init {
        scope.launch {
            gaiaTransport.logs.collect { entry ->
                _state.update { it.copy(logs = (listOf(entry) + it.logs).take(120)) }
            }
        }
        scope.launch {
            jblTransport.logs.collect { entry ->
                _state.update { it.copy(logs = (listOf(entry) + it.logs).take(120)) }
            }
        }
        scope.launch {
            jblTransport.frames.collect { frame ->
                handleJblFrame(frame)
            }
        }
        scope.launch {
            gaiaTransport.incomingFrames.collect { frame ->
                if (frame.packetType == GaiaConstants.TYPE_NOTIFICATION) {
                    handleGaiaNotification(frame)
                }
            }
        }
        if (appContext != null) {
            scope.launch {
                _state
                    .map { s ->
                        listOf(
                            s.activeProfile,
                            s.connectionStatus,
                            s.ancMode,
                            s.jblVoiceAwareLevel,
                            s.battery.leftPercent,
                            s.battery.rightPercent,
                            s.battery.headsetPercent,
                        )
                    }
                    .distinctUntilChanged()
                    .collect {
                        notifySystemSurfaces(_state.value)
                    }
            }
        }
    }

    private fun notifySystemSurfaces(current: DeviceUiState) {
        val ctx = appContext ?: return
        try {
            SpaceTravelWidgetProvider.updateAllWidgets(ctx, current)
        } catch (_: Throwable) {
        }
        try {
            TileService.requestListeningState(
                ctx,
                ComponentName(ctx, SpaceTravelTileService::class.java),
            )
        } catch (_: Throwable) {
        }
    }

    private fun handleGaiaNotification(frame: GaiaFrame) {
        when (frame.featureId) {
            GaiaConstants.Feature.AUDIO_CURATION -> {
                if (frame.payload.isNotEmpty() && (frame.commandId == 0x01 || frame.commandId == 0x03)) {
                    val raw = frame.payload[0].toInt() and 0xFF
                    if (raw in 0..2) {
                        _state.update { it.copy(ancMode = AncMode.fromGetByte(raw)) }
                    }
                }
                // Confirm exact mode via single lightweight readback (zero idle polling)
                scope.launch {
                    delay(60L)
                    fetchAncMode()
                }
            }
            GaiaConstants.Feature.BATTERY -> {
                if (frame.payload.size >= 2) {
                    var left = _state.value.battery.leftPercent
                    var right = _state.value.battery.rightPercent
                    var i = 0
                    while (i + 1 < frame.payload.size) {
                        val id = frame.payload[i].toInt() and 0xFF
                        val pct = (frame.payload[i + 1].toInt() and 0xFF).coerceIn(0, 100)
                        when (id) {
                            1 -> left = pct
                            2 -> right = pct
                        }
                        i += 2
                    }
                    _state.update { it.copy(battery = BatteryState(left, right, null)) }
                }
            }
            GaiaConstants.Feature.MUSIC_PROCESSING -> {
                if (frame.commandId == 0x01 && frame.payload.isNotEmpty()) {
                    val presetId = frame.payload[0].toInt() and 0xFF
                    _state.update { it.copy(activePresetId = presetId) }
                }
            }
        }
    }

    fun listPairedDevices(): List<PairedBluetoothDevice> = gaiaTransport.listPairedDevices()

    fun listConnectedSupportedDevices(): List<PairedBluetoothDevice> = gaiaTransport.listConnectedSupportedDevices()

    fun refreshConnectedDevices(autoConnectIfIdle: Boolean = false) {
        val active = listConnectedSupportedDevices()
        _state.update { it.copy(connectedDevices = active) }
        if (autoConnectIfIdle && _state.value.connectionStatus == ConnectionStatus.DISCONNECTED && active.isNotEmpty()) {
            connect(active.first())
        }
    }

    fun onBluetoothAclChanged(deviceName: String?, deviceAddress: String?, connected: Boolean) {
        val active = listConnectedSupportedDevices()
        _state.update { it.copy(connectedDevices = active) }
        if (connected && deviceAddress != null && deviceName != null) {
            val isSupported = deviceName.contains("space travel", ignoreCase = true) ||
                deviceName.contains("moondrop", ignoreCase = true) ||
                deviceName.contains("jbl", ignoreCase = true) ||
                deviceName.contains("520bt", ignoreCase = true) ||
                deviceName.contains("720bt", ignoreCase = true)
            if (isSupported && _state.value.connectionStatus == ConnectionStatus.DISCONNECTED) {
                scope.launch {
                    delay(900L)
                    if (_state.value.connectionStatus == ConnectionStatus.DISCONNECTED) {
                        connect(PairedBluetoothDevice(name = deviceName, address = deviceAddress))
                    }
                }
            }
        } else if (!connected && deviceAddress != null && deviceAddress == _state.value.deviceAddress) {
            disconnect()
            val remaining = listConnectedSupportedDevices()
            if (remaining.isNotEmpty()) {
                connect(remaining.first())
            }
        }
    }



    fun selectDeviceProfile(profile: DeviceProfile) {
        if (_state.value.activeProfile == profile) return
        val wasDemo = _state.value.connectionStatus == ConnectionStatus.DEMO
        disconnect()
        _state.update {
            it.copy(
                activeProfile = profile,
                deviceName = profile.displayName,
                presets = if (profile == DeviceProfile.JBL_TUNE_520BT) {
                    JblProtocol3.jblPresets()
                } else {
                    EqPreset.moondropPresets()
                },
                activePresetId = if (profile == DeviceProfile.JBL_TUNE_520BT) 3 else 0,
                battery = BatteryState(),
                supportedFeatures = emptyList(),
                statusMessage = "Switched profile → ${profile.displayName}",
            )
        }
        if (wasDemo) {
            enableDemoMode()
        }
    }

    fun enableDemoMode() {
        val profile = _state.value.activeProfile
        disconnect()
        if (profile == DeviceProfile.JBL_TUNE_520BT) {
            _state.update {
                it.copy(
                    activeProfile = DeviceProfile.JBL_TUNE_520BT,
                    connectionStatus = ConnectionStatus.DEMO,
                    deviceName = "JBL Tune 520BT (Demo)",
                    deviceAddress = "DEMO:JB:L5:20:BT:03",
                    apiVersion = "Harman P3",
                    presets = JblProtocol3.jblPresets(),
                    activePresetId = 3, // Bass
                    battery = BatteryState(headsetPercent = 88),
                    jblVoiceAwareLevel = 2,
                    jblSmartAudioMode = JblSmartAudioMode.AUDIO,
                    jblVoicePromptsEnabled = true,
                    jblAutoPowerOffEnabled = true,
                    jblAutoPowerOffMinutes = 30,
                    peq = PeqConfiguration(
                        preGainDb = -2.0f,
                        autoPreGain = true,
                        bands = listOf(
                            PeqBand(0, 60, 0.707f, EqFilterType.LOW_SHELF, 2.0f),
                            PeqBand(1, 250, 1.0f, EqFilterType.PEAKING, -1.2f),
                            PeqBand(2, 1000, 1.0f, EqFilterType.PEAKING, 0.5f),
                            PeqBand(3, 4000, 1.2f, EqFilterType.PEAKING, 1.5f),
                            PeqBand(4, 12000, 0.707f, EqFilterType.HIGH_SHELF, 1.0f),
                        ),
                    ),
                    statusMessage = "Demo mode active — connect JBL Tune 520BT for live Protocol 3 BLE GATT",
                )
            }
        } else {
            _state.update {
                it.copy(
                    activeProfile = DeviceProfile.MOONDROP_SPACE_TRAVEL_2,
                    connectionStatus = ConnectionStatus.DEMO,
                    deviceName = "MOONDROP Space Travel 2 (Demo)",
                    deviceAddress = "DEMO:00:MD:TW:S0:46",
                    apiVersion = "3.1",
                    presets = EqPreset.moondropPresets(),
                    supportedFeatures = listOf(
                        0x00 to 2, 0x01 to 1, 0x05 to 1, 0x08 to 1, 0x0D to 1,
                        0x0E to 1, 0x0F to 1, 0x10 to 1, 0x14 to 1, 0x15 to 1,
                    ),
                    battery = BatteryState(leftPercent = 85, rightPercent = 90),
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
    }

    fun connect(device: PairedBluetoothDevice) {
        val detectedProfile = when {
            device.name.contains("jbl", ignoreCase = true) ||
                device.name.contains("520bt", ignoreCase = true) ||
                device.name.contains("720bt", ignoreCase = true) -> DeviceProfile.JBL_TUNE_520BT
            device.name.contains("space travel", ignoreCase = true) ||
                device.name.contains("moondrop", ignoreCase = true) -> DeviceProfile.MOONDROP_SPACE_TRAVEL_2
            else -> _state.value.activeProfile
        }

        scope.launch {
            disconnectInternal()
            _state.update {
                it.copy(
                    activeProfile = detectedProfile,
                    connectionStatus = ConnectionStatus.CONNECTING,
                    deviceName = device.name,
                    deviceAddress = device.address,
                    presets = if (detectedProfile == DeviceProfile.JBL_TUNE_520BT) {
                        JblProtocol3.jblPresets()
                    } else {
                        EqPreset.moondropPresets()
                    },
                    statusMessage = if (detectedProfile == DeviceProfile.JBL_TUNE_520BT) {
                        "Connecting JBL BLE GATT…"
                    } else {
                        "Connecting SPP RFCOMM…"
                    },
                )
            }

            if (detectedProfile == DeviceProfile.JBL_TUNE_520BT) {
                val result = jblTransport.connect(device.address)
                if (result.isFailure) {
                    _state.update {
                        it.copy(
                            connectionStatus = ConnectionStatus.DISCONNECTED,
                            statusMessage = "JBL BLE failed: ${result.exceptionOrNull()?.message ?: "unknown"}",
                        )
                    }
                    return@launch
                }
                _state.update {
                    it.copy(
                        connectionStatus = ConnectionStatus.CONNECTED,
                        apiVersion = "Harman P3",
                        statusMessage = "Connected — querying JBL Protocol 3…",
                    )
                }
                syncAllJblState()
                startBatteryPolling()
            } else {
                val result = gaiaTransport.connect(device.address)
                if (result.isFailure) {
                    _state.update {
                        it.copy(
                            connectionStatus = ConnectionStatus.DISCONNECTED,
                            statusMessage = run {
                            val msg = result.exceptionOrNull()?.message ?: "unknown"
                            if (msg.contains("read ret: -1", ignoreCase = true) || msg.contains("socket might closed", ignoreCase = true)) {
                                "SPP channel busy — close the official MOONDROP app first, then reconnect"
                            } else {
                                "Connection failed: $msg"
                            }
                        },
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
                syncAllGaiaState()
                startBatteryPolling()
            }
        }
    }

    private fun disconnectInternal() {
        batteryPollJob?.cancel()
        batteryPollJob = null
        gaiaTransport.disconnect()
        jblTransport.disconnect()
    }

    fun disconnect() {
        disconnectInternal()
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
            while (isActive) {
                delay(15_000L)
                if (_state.value.activeProfile == DeviceProfile.JBL_TUNE_520BT) {
                    if (!jblTransport.isConnected) break
                    jblTransport.sendFrame(JblProtocol3.getBattery(), "JBL Battery GET")
                } else {
                    if (!gaiaTransport.isConnected) break
                    fetchBattery()
                }
            }
        }
    }

    fun refreshAll() {
        if (_state.value.connectionStatus != ConnectionStatus.CONNECTED) return
        scope.launch {
            if (_state.value.activeProfile == DeviceProfile.JBL_TUNE_520BT) {
                syncAllJblState()
            } else {
                syncAllGaiaState()
            }
        }
    }

    // --- JBL Protocol 3 sync & handlers ---
    private suspend fun syncAllJblState() {
        _state.update { it.copy(isBusy = true) }
        jblTransport.sendFrame(JblProtocol3.getDeviceInfo(), "JBL Device Info (0x11)")
        delay(120L)
        jblTransport.sendFrame(JblProtocol3.getBattery(), "JBL Battery (0x25)")
        delay(120L)
        jblTransport.sendFrame(JblProtocol3.getDeviceStatusSummary(), "JBL Status Summary (0x21)")
        delay(120L)
        jblTransport.sendFrame(JblProtocol3.getVoiceAware(), "JBL VoiceAware (0x98)")
        delay(120L)
        jblTransport.sendFrame(JblProtocol3.getVoicePrompt(), "JBL Voice Prompt (0x93)")
        delay(120L)
        jblTransport.sendFrame(JblProtocol3.getSmartSwitch(), "JBL Smart Switch (0x82)")
        delay(120L)
        jblTransport.sendFrame(JblProtocol3.getLrBalance(), "JBL L/R Balance (0xA8)")
        _state.update { it.copy(isBusy = false, statusMessage = "Synced with JBL Tune 520BT") }
    }

    private fun handleJblFrame(frame: JblProtocol3.ParsedFrame) {
        when (frame.cmd) {
            JblProtocol3.Cmd.DEVICE_INFO_RET -> {
                JblProtocol3.parseDeviceInfoName(frame.payload)?.let { name ->
                    _state.update { it.copy(deviceName = name) }
                }
            }
            JblProtocol3.Cmd.BATTERY -> {
                JblProtocol3.parseBatteryPercent(frame.payload)?.let { pct ->
                    _state.update { it.copy(battery = it.battery.copy(headsetPercent = pct)) }
                }
            }
            JblProtocol3.Cmd.VOICE_AWARE -> {
                JblProtocol3.parseVoiceAwareLevel(frame.payload)?.let { lvl ->
                    _state.update { it.copy(jblVoiceAwareLevel = lvl) }
                }
            }
            JblProtocol3.Cmd.VOICE_PROMPT -> {
                JblProtocol3.parseVoicePromptSpoken(frame.payload)?.let { spoken ->
                    _state.update { it.copy(jblVoicePromptsEnabled = spoken) }
                }
            }
            JblProtocol3.Cmd.AUTO_POWER_OFF -> {
                JblProtocol3.parseAutoPowerOff(frame.payload)?.let { (on, mins) ->
                    _state.update { it.copy(jblAutoPowerOffEnabled = on, jblAutoPowerOffMinutes = mins) }
                }
            }
            JblProtocol3.Cmd.DEVICE_STATUS_RET -> {
                JblProtocol3.parseDeviceStatusSummary(frame.payload)?.let { summary ->
                    _state.update {
                        it.copy(
                            activePresetId = summary.eqPresetId ?: it.activePresetId,
                            jblAutoPowerOffEnabled = summary.autoOffEnabled ?: it.jblAutoPowerOffEnabled,
                            jblAutoPowerOffMinutes = summary.autoOffMinutes ?: it.jblAutoPowerOffMinutes,
                        )
                    }
                }
            }
            JblProtocol3.Cmd.SMART_SWITCH_RET -> {
                JblProtocol3.parseSmartSwitch(frame.payload)?.let { mode ->
                    _state.update { it.copy(jblSmartAudioMode = mode) }
                }
            }
            JblProtocol3.Cmd.LR_BALANCE -> {
                JblProtocol3.parseLrBalance(frame.payload)?.let { (on, lvl) ->
                    _state.update { it.copy(jblLrBalanceEnabled = on, jblLrBalanceLevel = lvl) }
                }
            }
        }
    }

    fun setJblLrBalance(enabled: Boolean, level: Int) {
        val clamped = level.coerceIn(0, 200)
        if (_state.value.connectionStatus == ConnectionStatus.DEMO) {
            _state.update {
                it.copy(
                    jblLrBalanceEnabled = enabled,
                    jblLrBalanceLevel = clamped,
                    statusMessage = "Demo L/R Balance → ${if (enabled) "${clamped - 100}" else "Off"}",
                )
            }
            return
        }
        _state.update { it.copy(jblLrBalanceEnabled = enabled, jblLrBalanceLevel = clamped) }
        scope.launch {
            jblTransport.sendFrame(JblProtocol3.setLrBalance(enabled, clamped), "JBL L/R Balance SET ($enabled, $clamped)")
        }
    }

    fun setJblVoiceAware(level: Int) {
        val clamped = level.coerceIn(0, 5)
        if (_state.value.connectionStatus == ConnectionStatus.DEMO) {
            _state.update {
                it.copy(
                    jblVoiceAwareLevel = clamped,
                    statusMessage = "Demo VoiceAware → ${if (clamped == 0) "Off" else "Level $clamped"}",
                )
            }
            return
        }
        _state.update { it.copy(jblVoiceAwareLevel = clamped) }
        scope.launch {
            jblTransport.sendFrame(JblProtocol3.setVoiceAware(clamped), "JBL VoiceAware SET ($clamped)")
        }
    }

    fun setJblSmartAudioMode(mode: JblSmartAudioMode) {
        if (_state.value.connectionStatus == ConnectionStatus.DEMO) {
            _state.update {
                it.copy(
                    jblSmartAudioMode = mode,
                    statusMessage = "Demo Smart Audio/Video → ${mode.label} (${mode.detail})",
                )
            }
            return
        }
        _state.update { it.copy(jblSmartAudioMode = mode) }
        scope.launch {
            jblTransport.sendFrame(JblProtocol3.setSmartSwitch(mode), "JBL Smart Switch SET (${mode.label})")
        }
    }

    fun setJblVoicePrompts(enabled: Boolean) {
        if (_state.value.connectionStatus == ConnectionStatus.DEMO) {
            _state.update {
                it.copy(
                    jblVoicePromptsEnabled = enabled,
                    statusMessage = "Demo Voice Prompts → ${if (enabled) "Spoken" else "Tones only"}",
                )
            }
            return
        }
        _state.update { it.copy(jblVoicePromptsEnabled = enabled) }
        scope.launch {
            jblTransport.sendFrame(JblProtocol3.setVoicePrompt(enabled), "JBL Voice Prompt SET ($enabled)")
        }
    }

    fun setJblAutoPowerOff(enabled: Boolean, minutes: Int) {
        val clampedMins = minutes.coerceIn(1, 127)
        if (_state.value.connectionStatus == ConnectionStatus.DEMO) {
            _state.update {
                it.copy(
                    jblAutoPowerOffEnabled = enabled,
                    jblAutoPowerOffMinutes = clampedMins,
                    statusMessage = if (enabled) "Demo Auto Power Off → $clampedMins min" else "Demo Auto Power Off → Off",
                )
            }
            return
        }
        _state.update { it.copy(jblAutoPowerOffEnabled = enabled, jblAutoPowerOffMinutes = clampedMins) }
        scope.launch {
            jblTransport.sendFrame(JblProtocol3.setAutoPowerOff(enabled, clampedMins), "JBL Auto Power Off SET")
            delay(250L)
            jblTransport.sendFrame(JblProtocol3.getDeviceStatusSummary(), "JBL Status Readback (0x21)")
        }
    }

    // --- Space Travel 2 (GAIA v3) sync ---
    private suspend fun syncAllGaiaState() {
        _state.update { it.copy(isBusy = true) }
        gaiaTransport.sendCommand(GaiaConstants.Feature.BASIC, GaiaConstants.BasicCmd.GET_API_VERSION)?.let { resp ->
            if (resp.payload.size >= 2) {
                val ver = "${resp.payload[0].toInt() and 0xFF}.${resp.payload[1].toInt() and 0xFF}"
                _state.update { it.copy(apiVersion = ver) }
            }
        }

        gaiaTransport.sendCommand(GaiaConstants.Feature.BASIC, GaiaConstants.BasicCmd.GET_SUPPORTED_FEATURES)?.let { resp ->
            if (resp.payload.size >= 3) {
                val pairs = mutableListOf<Pair<Int, Int>>()
                var i = 1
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
        fetchDacGain()
        registerGaiaNotifications()

        _state.update { it.copy(isBusy = false, statusMessage = "Synced with earbuds") }
    }

    private suspend fun registerGaiaNotifications() {
        val features = intArrayOf(
            GaiaConstants.Feature.AUDIO_CURATION,
            GaiaConstants.Feature.BATTERY,
            GaiaConstants.Feature.MUSIC_PROCESSING,
        )
        for (feat in features) {
            gaiaTransport.sendCommand(
                featureId = GaiaConstants.Feature.BASIC,
                commandId = GaiaConstants.BasicCmd.REGISTER_NOTIFICATION,
                payload = byteArrayOf(feat.toByte()),
                expectResponse = true,
                timeoutMs = 600L,
            )
        }
    }

    private suspend fun fetchBattery() {
        val resp = gaiaTransport.sendCommand(GaiaConstants.Feature.BATTERY, GaiaConstants.BatteryCmd.GET_BATTERY_LEVELS) ?: return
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
        val resp = gaiaTransport.sendCommand(GaiaConstants.Feature.AUDIO_CURATION, GaiaConstants.AudioCurationCmd.GET_CURRENT_MODE) ?: return
        if (resp.payload.isNotEmpty()) {
            val mode = AncMode.fromGetByte(resp.payload[0].toInt() and 0xFF)
            _state.update { it.copy(ancMode = mode) }
        }
    }

    private suspend fun fetchAncCycleConfig() {
        val resp = gaiaTransport.sendCommand(GaiaConstants.Feature.AUDIO_CURATION, GaiaConstants.AudioCurationCmd.GET_ACTION_CONFIG) ?: return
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

    fun setAncCycleConfig(config: AncCycleConfig) {
        _state.update { it.copy(ancCycleConfig = config) }
        if (_state.value.connectionStatus == ConnectionStatus.DEMO) {
            val summary = if (!config.enabled) {
                "Disabled"
            } else {
                config.activeCycleModes().joinToString(" → ") { it.label }.ifEmpty { "None" }
            }
            _state.update { it.copy(statusMessage = "Demo ANC Cycle → $summary") }
            return
        }
        scope.launch {
            gaiaTransport.sendCommand(
                featureId = GaiaConstants.Feature.AUDIO_CURATION,
                commandId = GaiaConstants.AudioCurationCmd.SET_ACTION_CONFIG,
                payload = config.toWireBytes(),
                expectResponse = true,
            )
            delay(180L)
            fetchAncCycleConfig()
        }
    }

    fun setAncMode(mode: AncMode) {
        if (_state.value.connectionStatus == ConnectionStatus.DEMO) {
            _state.update { it.copy(ancMode = mode, statusMessage = "Demo ANC → ${mode.label}") }
            return
        }
        scope.launch {
            gaiaTransport.sendCommand(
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
        gaiaTransport.sendCommand(GaiaConstants.Feature.MUSIC_PROCESSING, GaiaConstants.MusicProcessingCmd.GET_AVAILABLE_PRESETS)?.let { resp ->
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
        gaiaTransport.sendCommand(GaiaConstants.Feature.MUSIC_PROCESSING, GaiaConstants.MusicProcessingCmd.GET_ACTIVE_PRESET)?.let { resp ->
            if (resp.payload.isNotEmpty()) {
                _state.update { it.copy(activePresetId = resp.payload[0].toInt() and 0xFF) }
            }
        }
    }

    private suspend fun fetchPeqBands() {
        val resp = gaiaTransport.sendCommand(
            featureId = GaiaConstants.Feature.MUSIC_PROCESSING,
            commandId = GaiaConstants.MusicProcessingCmd.GET_USER_BANDS,
            payload = byteArrayOf(0x00, 0x04),
        ) ?: return
        PeqCodec.decodeBandsPayload(resp.payload)?.let { decoded ->
            _state.update { it.copy(peq = decoded) }
        }
    }

    fun selectPreset(presetId: Int) {
        val isJbl = _state.value.activeProfile == DeviceProfile.JBL_TUNE_520BT
        if (_state.value.connectionStatus == ConnectionStatus.DEMO) {
            val label = if (isJbl) JblProtocol3.presetNameForId(presetId) else EqPreset.defaultNameForId(presetId)
            _state.update { it.copy(activePresetId = presetId, statusMessage = "Demo preset → $label") }
            return
        }
        scope.launch {
            if (isJbl) {
                _state.update { it.copy(activePresetId = presetId) }
                jblTransport.sendFrame(JblProtocol3.setEqPreset(presetId), "JBL EQ Preset ($presetId)")
            } else {
                gaiaTransport.sendCommand(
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
        val isJbl = _state.value.activeProfile == DeviceProfile.JBL_TUNE_520BT
        if (_state.value.connectionStatus == ConnectionStatus.DEMO) {
            val hex = if (isJbl) {
                JblProtocol3.encodeCustomEq(config).toHex()
            } else {
                PeqCodec.encodeSetBandsPayload(config).toHex()
            }
            _state.update {
                it.copy(
                    activePresetId = if (isJbl) 230 else GaiaConstants.CUSTOM_EQ_PRESET_ID,
                    statusMessage = "Demo ${if (isJbl) "JBL P3 0x41" else "GAIA 0x3F"} encoded (${hex.take(26)}…)",
                )
            }
            return
        }
        scope.launch {
            if (isJbl) {
                _state.update { it.copy(isBusy = true, statusMessage = "Applying Custom EQ to JBL Tune 520BT…") }
                val frame = JblProtocol3.encodeCustomEq(config)
                jblTransport.sendFrame(frame, "JBL Custom EQ (0x41)")
                _state.update {
                    it.copy(
                        isBusy = false,
                        activePresetId = 230,
                        statusMessage = "JBL Custom EQ sent (0x41)",
                    )
                }
            } else {
                _state.update { it.copy(isBusy = true, statusMessage = "Applying 5-band PEQ…") }
                gaiaTransport.sendCommand(
                    featureId = GaiaConstants.Feature.MUSIC_PROCESSING,
                    commandId = GaiaConstants.MusicProcessingCmd.SET_ACTIVE_PRESET,
                    payload = byteArrayOf(GaiaConstants.CUSTOM_EQ_PRESET_ID.toByte()),
                    expectResponse = false,
                )
                delay(120L)
                val payload = PeqCodec.encodeSetBandsPayload(config)
                gaiaTransport.sendCommand(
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
    }

    private suspend fun fetchDacGain() {
        val resp = gaiaTransport.sendCommand(
            featureId = GaiaConstants.Feature.DAC_GAIN,
            commandId = GaiaConstants.DacGainCmd.GET_DAC_GAIN,
        ) ?: return
        if (resp.payload.isNotEmpty()) {
            val level = GainLevel.fromWireCode(resp.payload[0].toInt() and 0xFF)
            _state.update { it.copy(gainLevel = level) }
        }
    }

    private suspend fun fetchMultipoint() {
        val resp = gaiaTransport.sendCommand(
            featureId = GaiaConstants.Feature.ONEBRINGTWO,
            commandId = GaiaConstants.MultipointCmd.GET_MULTIPOINT,
        ) ?: return
        if (resp.payload.isNotEmpty()) {
            val enabled = (resp.payload[0].toInt() and 0xFF) != 0
            _state.update { it.copy(dualDeviceEnabled = enabled) }
        }
    }

    fun setGainLevelLocal(level: GainLevel) {
        if (_state.value.connectionStatus == ConnectionStatus.DEMO) {
            _state.update { it.copy(gainLevel = level, statusMessage = "Demo DAC Gain → ${level.label}") }
            return
        }
        _state.update { it.copy(gainLevel = level) }
        if (_state.value.connectionStatus != ConnectionStatus.CONNECTED) return
        scope.launch {
            gaiaTransport.sendCommand(
                featureId = GaiaConstants.Feature.DAC_GAIN,
                commandId = GaiaConstants.DacGainCmd.SET_DAC_GAIN,
                payload = byteArrayOf(level.wireCode.toByte()),
                expectResponse = true,
            )
            delay(150L)
            fetchDacGain()
            _state.update { it.copy(statusMessage = "DAC Gain → ${it.gainLevel.label}") }
        }
    }

    fun setGameModeLocal(enabled: Boolean) {
        _state.update { it.copy(gameModeEnabled = enabled) }
    }

    fun setDualDeviceLocal(enabled: Boolean) {
        if (_state.value.connectionStatus == ConnectionStatus.DEMO) {
            _state.update {
                it.copy(
                    dualDeviceEnabled = enabled,
                    statusMessage = "Demo Multipoint → ${if (enabled) "On" else "Off"}",
                )
            }
            return
        }
        _state.update { it.copy(dualDeviceEnabled = enabled) }
        _state.update {
            it.copy(statusMessage = "Space Travel 2 v1.6.0 manages multipoint in firmware (0x14 drops SPP)")
        }
    }

    fun sendRawCommand(featureOrCmd: Int, commandId: Int, payload: ByteArray) {
        val isJbl = _state.value.activeProfile == DeviceProfile.JBL_TUNE_520BT
        if (isJbl) {
            val raw = try {
                JblProtocol3.frame(featureOrCmd, payload)
            } catch (e: IllegalArgumentException) {
                _state.update {
                    it.copy(
                        logs = listOf(
                            GaiaLogEntry(System.currentTimeMillis(), "INFO", e.message ?: "Blocked command", "")
                        ) + it.logs
                    )
                }
                return
            }
            if (_state.value.connectionStatus != ConnectionStatus.CONNECTED) {
                _state.update {
                    it.copy(
                        logs = listOf(
                            GaiaLogEntry(
                                System.currentTimeMillis(),
                                "INFO",
                                "Offline JBL P3 preview 0x%02X".format(featureOrCmd),
                                raw.toHex(),
                            )
                        ) + it.logs
                    )
                }
                return
            }
            scope.launch {
                jblTransport.sendFrame(raw, "JBL Raw 0x%02X".format(featureOrCmd))
            }
            return
        }

        if (_state.value.connectionStatus != ConnectionStatus.CONNECTED) {
            val frame = GaiaFrame.command(featureOrCmd, commandId, payload)
            _state.update {
                it.copy(
                    logs = listOf(
                        GaiaLogEntry(
                            System.currentTimeMillis(),
                            "INFO",
                            "Offline preview F=0x%02X C=0x%02X".format(featureOrCmd, commandId),
                            frame.toHexString(),
                        )
                    ) + it.logs
                )
            }
            return
        }
        scope.launch {
            gaiaTransport.sendCommand(featureOrCmd, commandId, payload, expectResponse = true, timeoutMs = 2_500L)
        }
    }
}
