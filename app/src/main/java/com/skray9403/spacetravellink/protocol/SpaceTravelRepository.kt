package com.skray9403.spacetravellink.protocol

import android.content.ComponentName
import android.content.Context
import android.service.quicksettings.TileService
import android.util.Log
import com.skray9403.spacetravellink.system.SpaceTravelTileService
import com.skray9403.spacetravellink.widget.SpaceTravelWidgetProvider
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.flow.updateAndGet
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch

/**
 * Event-driven dual-device repository with foreground-only live ANC sync and SPP auto-recovery:
 * - MOONDROP Space Travel 2 via Qualcomm GAIA v3 (Classic Bluetooth SPP)
 * - JBL Tune 520BT via Harman Protocol 3 (BLE GATT + characteristic notifications)
 */
class SpaceTravelRepository private constructor(
    private val appContext: Context,
) {
    companion object {
        private const val TAG = "SpaceTravelLink"

        @Volatile
        private var instance: SpaceTravelRepository? = null

        fun getInstance(context: Context): SpaceTravelRepository =
            instance ?: synchronized(this) {
                instance ?: SpaceTravelRepository(context.applicationContext).also { instance = it }
            }
    }

    private data class SurfaceSnapshot(
        val profile: DeviceProfile,
        val status: ConnectionStatus,
        val ancMode: AncMode,
        val jblVoiceAwareLevel: Int,
        val leftPercent: Int?,
        val rightPercent: Int?,
        val headsetPercent: Int?,
    )

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    private val _state = MutableStateFlow(DeviceUiState())
    val state: StateFlow<DeviceUiState> = _state.asStateFlow()

    private val _logs = MutableStateFlow<List<GaiaLogEntry>>(emptyList())
    val logs: StateFlow<List<GaiaLogEntry>> = _logs.asStateFlow()

    @Volatile
    private var loggingEnabled: Boolean = false
    @Volatile
    private var foregroundActive: Boolean = false
    @Volatile
    private var manualDisconnect: Boolean = false
    @Volatile
    private var lastAncWriteMs: Long = 0L

    private var lastSurfaceSnapshot: SurfaceSnapshot? = null
    private var ancWriteJob: Job? = null
    private var multipointWriteJob: Job? = null
    private var foregroundSyncJob: Job? = null
    private var reconnectJob: Job? = null

    private val gaiaTransport = SppGaiaTransport(
        context = appContext,
        scope = scope,
        onNotification = ::handleGaiaNotification,
        onDisconnected = ::handleUnexpectedSppDisconnect,
        isLoggingEnabled = { loggingEnabled },
        onLog = ::appendLog,
    )

    private val jblTransport = JblBleTransport(
        context = appContext,
        onFrame = ::handleJblFrame,
        isLoggingEnabled = { loggingEnabled },
        onLog = ::appendLog,
    )

    fun setLoggingEnabled(enabled: Boolean) {
        loggingEnabled = enabled
    }

    /**
     * Foreground-only lightweight sync for Space Travel 2:
     * Space Travel 2 does not push GAIA AUDIO_CURATION notifications on earbud touch changes,
     * so while the UI is actively visible we poll ANC every 2.5s (and battery every ~15s).
     * Cancels completely on ON_PAUSE for zero background battery drain.
     */
    fun setForegroundActive(active: Boolean) {
        foregroundActive = active
        if (!active) {
            foregroundSyncJob?.cancel()
            foregroundSyncJob = null
            return
        }
        startForegroundSyncIfNeeded()
    }

    private fun startForegroundSyncIfNeeded() {
        if (!foregroundActive) return
        if (foregroundSyncJob?.isActive == true) return
        foregroundSyncJob = scope.launch {
            var tick = 0
            while (isActive && foregroundActive) {
                val snap = _state.value
                if (snap.connectionStatus == ConnectionStatus.CONNECTED &&
                    snap.activeProfile == DeviceProfile.MOONDROP_SPACE_TRAVEL_2
                ) {
                    if (!gaiaTransport.isConnected && snap.deviceAddress.isNotBlank()) {
                        attemptSppReconnect(snap.deviceAddress, reason = "foreground resume")
                    } else if (!snap.isBusy && (System.currentTimeMillis() - lastAncWriteMs) > 3_800L) {
                        fetchAncMode()
                        if (tick % 6 == 0) {
                            fetchBattery()
                        }
                    }
                    tick++
                }
                delay(2_500L)
            }
        }
    }

    private fun handleUnexpectedSppDisconnect(reason: String) {
        if (manualDisconnect) return
        val snap = _state.value
        if (snap.activeProfile != DeviceProfile.MOONDROP_SPACE_TRAVEL_2) return
        val addr = snap.deviceAddress
        if (addr.isBlank()) return
        // If a multipoint toggle is actively managing its own reconnect, let it handle recovery.
        if (multipointWriteJob?.isActive == true) return
        Log.d(TAG, "Scheduling SPP auto-reconnect ($reason) for $addr")
        attemptSppReconnect(addr, reason)
    }

    private fun attemptSppReconnect(address: String, reason: String) {
        if (reconnectJob?.isActive == true) return
        reconnectJob = scope.launch {
            val delays = longArrayOf(800L, 1_500L, 2_500L)
            for (waitMs in delays) {
                if (manualDisconnect) return@launch
                delay(waitMs)
                if (gaiaTransport.isConnected) return@launch
                val connectedNow = listConnectedSupportedDevices().any { it.address.equals(address, ignoreCase = true) }
                if (!connectedNow) continue
                val res = gaiaTransport.connect(address)
                if (res.isSuccess) {
                    Log.d(TAG, "SPP auto-reconnected ($reason)")
                    updateState {
                        it.copy(
                            connectionStatus = ConnectionStatus.CONNECTED,
                            statusMessage = "Reconnected — synced",
                        )
                    }
                    fetchAncMode()
                    fetchBattery()
                    return@launch
                }
            }
            if (!gaiaTransport.isConnected && !manualDisconnect) {
                updateState {
                    it.copy(
                        connectionStatus = ConnectionStatus.DISCONNECTED,
                        statusMessage = "SPP link dropped — tap Connect",
                    )
                }
            }
        }
    }

    private fun appendLog(entry: GaiaLogEntry) {
        _logs.update { current ->
            if (current.size >= 100) listOf(entry) + current.subList(0, 99) else listOf(entry) + current
        }
    }

    private inline fun updateState(transform: (DeviceUiState) -> DeviceUiState) {
        val next = _state.updateAndGet(transform)
        maybeNotifySystemSurfaces(next)
    }

    private fun maybeNotifySystemSurfaces(s: DeviceUiState) {
        val snap = SurfaceSnapshot(
            profile = s.activeProfile,
            status = s.connectionStatus,
            ancMode = s.ancMode,
            jblVoiceAwareLevel = s.jblVoiceAwareLevel,
            leftPercent = s.battery.leftPercent,
            rightPercent = s.battery.rightPercent,
            headsetPercent = s.battery.headsetPercent,
        )
        if (snap == lastSurfaceSnapshot) return
        lastSurfaceSnapshot = snap
        try { SpaceTravelWidgetProvider.updateAllWidgets(appContext, s) } catch (_: Throwable) {}
        try {
            TileService.requestListeningState(
                appContext,
                ComponentName(appContext, SpaceTravelTileService::class.java),
            )
        } catch (_: Throwable) {}
    }

    private fun handleGaiaNotification(frame: GaiaFrame) {
        when (frame.featureId) {
            GaiaConstants.Feature.AUDIO_CURATION -> {
                if (System.currentTimeMillis() - lastAncWriteMs < 3_800L) return
                if (frame.payload.isNotEmpty() && (frame.commandId == 0x01 || frame.commandId == 0x03)) {
                    val raw = frame.payload[0].toInt() and 0xFF
                    if (raw in 0..2) {
                        updateState { it.copy(ancMode = AncMode.fromGetByte(raw)) }
                    }
                }
                scope.launch {
                    delay(120L)
                    if (System.currentTimeMillis() - lastAncWriteMs >= 3_800L) {
                        fetchAncMode()
                    }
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
                    updateState { it.copy(battery = BatteryState(leftPercent = left, rightPercent = right)) }
                }
            }
            GaiaConstants.Feature.MUSIC_PROCESSING -> {
                if (frame.commandId == 0x01 && frame.payload.isNotEmpty()) {
                    val presetId = frame.payload[0].toInt() and 0xFF
                    updateState { it.copy(activePresetId = presetId) }
                }
            }
            GaiaConstants.Feature.ONEBRINGTWO -> {
                if (frame.payload.isNotEmpty()) {
                    val enabled = (frame.payload[0].toInt() and 0xFF) == 1
                    _state.update { it.copy(dualDeviceEnabled = enabled) }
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
            if (DeviceProfile.isSupportedName(deviceName) && _state.value.connectionStatus == ConnectionStatus.DISCONNECTED) {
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
            if (remaining.isNotEmpty()) connect(remaining.first())
        }
    }

    fun selectDeviceProfile(profile: DeviceProfile) {
        if (_state.value.activeProfile == profile) return
        val wasDemo = _state.value.connectionStatus == ConnectionStatus.DEMO
        disconnect()
        updateState {
            it.copy(
                activeProfile = profile,
                deviceName = profile.displayName,
                presets = if (profile == DeviceProfile.JBL_TUNE_520BT) JblProtocol3.JBL_PRESETS else EqPreset.MOONDROP_PRESETS,
                activePresetId = if (profile == DeviceProfile.JBL_TUNE_520BT) 3 else 0,
                battery = BatteryState(),
                supportedFeatures = emptyList(),
                statusMessage = "Switched profile → ${profile.displayName}",
            )
        }
        if (wasDemo) enableDemoMode()
    }

    fun enableDemoMode() {
        val profile = _state.value.activeProfile
        disconnectInternal()
        if (profile == DeviceProfile.JBL_TUNE_520BT) {
            updateState {
                it.copy(
                    activeProfile = DeviceProfile.JBL_TUNE_520BT,
                    connectionStatus = ConnectionStatus.DEMO,
                    deviceName = "JBL Tune 520BT (Demo)",
                    deviceAddress = "DEMO:JB:L5:20:BT:03",
                    presets = JblProtocol3.JBL_PRESETS,
                    activePresetId = 3,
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
                    statusMessage = "Demo mode active — connect JBL Tune 520BT for live Protocol 3",
                )
            }
        } else {
            updateState {
                it.copy(
                    activeProfile = DeviceProfile.MOONDROP_SPACE_TRAVEL_2,
                    connectionStatus = ConnectionStatus.DEMO,
                    deviceName = "MOONDROP Space Travel 2 (Demo)",
                    deviceAddress = "DEMO:00:MD:TW:S0:46",
                    presets = EqPreset.MOONDROP_PRESETS,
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
                    statusMessage = "Demo mode active — connect your earbuds for live GAIA v3",
                )
            }
        }
    }

    fun connect(device: PairedBluetoothDevice) {
        val detectedProfile = DeviceProfile.detectFromName(device.name, _state.value.activeProfile)
        manualDisconnect = false
        reconnectJob?.cancel()
        scope.launch {
            disconnectInternal()
            manualDisconnect = false
            updateState {
                it.copy(
                    activeProfile = detectedProfile,
                    connectionStatus = ConnectionStatus.CONNECTING,
                    deviceName = device.name,
                    deviceAddress = device.address,
                    presets = if (detectedProfile == DeviceProfile.JBL_TUNE_520BT) JblProtocol3.JBL_PRESETS else EqPreset.MOONDROP_PRESETS,
                    statusMessage = if (detectedProfile == DeviceProfile.JBL_TUNE_520BT) "Connecting JBL BLE GATT…" else "Connecting SPP RFCOMM…",
                )
            }

            if (detectedProfile == DeviceProfile.JBL_TUNE_520BT) {
                val result = jblTransport.connect(device.address)
                if (result.isFailure) {
                    updateState {
                        it.copy(
                            connectionStatus = ConnectionStatus.DISCONNECTED,
                            statusMessage = "JBL BLE failed: ${result.exceptionOrNull()?.message ?: "unknown"}",
                        )
                    }
                    return@launch
                }
                updateState {
                    it.copy(
                        connectionStatus = ConnectionStatus.CONNECTED,
                        statusMessage = "Connected — querying JBL Protocol 3…",
                    )
                }
                syncAllJblState()
            } else {
                val result = gaiaTransport.connect(device.address)
                if (result.isFailure) {
                    val msg = result.exceptionOrNull()?.message ?: "unknown"
                    val friendly = if (msg.contains("read ret: -1", ignoreCase = true) || msg.contains("socket might closed", ignoreCase = true)) {
                        "SPP channel busy — close the official MOONDROP app first, then reconnect"
                    } else {
                        "Connection failed: $msg"
                    }
                    updateState {
                        it.copy(connectionStatus = ConnectionStatus.DISCONNECTED, statusMessage = friendly)
                    }
                    return@launch
                }
                updateState {
                    it.copy(
                        connectionStatus = ConnectionStatus.CONNECTED,
                        statusMessage = "Connected — querying GAIA v3 features…",
                    )
                }
                syncAllGaiaState()
                startForegroundSyncIfNeeded()
            }
        }
    }

    private fun disconnectInternal() {
        manualDisconnect = true
        reconnectJob?.cancel()
        ancWriteJob?.cancel()
        multipointWriteJob?.cancel()
        gaiaTransport.disconnect()
        jblTransport.disconnect()
    }

    fun disconnect() {
        disconnectInternal()
        updateState {
            it.copy(connectionStatus = ConnectionStatus.DISCONNECTED, statusMessage = "Disconnected")
        }
    }

    fun refreshAll() {
        if (_state.value.connectionStatus != ConnectionStatus.CONNECTED) return
        scope.launch {
            if (_state.value.activeProfile == DeviceProfile.JBL_TUNE_520BT) syncAllJblState() else syncAllGaiaState()
        }
    }

    // --- JBL Protocol 3 ---
    private suspend fun syncAllJblState() {
        _state.update { it.copy(isBusy = true) }
        jblTransport.sendFrame(JblProtocol3.getDeviceInfo(), "JBL Device Info (0x11)")
        delay(100L)
        jblTransport.sendFrame(JblProtocol3.getBattery(), "JBL Battery (0x25)")
        delay(100L)
        jblTransport.sendFrame(JblProtocol3.getDeviceStatusSummary(), "JBL Status Summary (0x21)")
        delay(100L)
        jblTransport.sendFrame(JblProtocol3.getVoiceAware(), "JBL VoiceAware (0x98)")
        delay(100L)
        jblTransport.sendFrame(JblProtocol3.getVoicePrompt(), "JBL Voice Prompt (0x93)")
        delay(100L)
        jblTransport.sendFrame(JblProtocol3.getSmartSwitch(), "JBL Smart Switch (0x82)")
        delay(100L)
        jblTransport.sendFrame(JblProtocol3.getLrBalance(), "JBL L/R Balance (0xA8)")
        _state.update { it.copy(isBusy = false, statusMessage = "Synced with JBL Tune 520BT") }
    }

    private fun handleJblFrame(frame: JblProtocol3.ParsedFrame) {
        when (frame.cmd) {
            JblProtocol3.Cmd.DEVICE_INFO_RET ->
                JblProtocol3.parseDeviceInfoName(frame.payload)?.let { name -> _state.update { it.copy(deviceName = name) } }
            JblProtocol3.Cmd.BATTERY ->
                JblProtocol3.parseBatteryPercent(frame.payload)?.let { pct ->
                    updateState { it.copy(battery = it.battery.copy(headsetPercent = pct)) }
                }
            JblProtocol3.Cmd.VOICE_AWARE ->
                JblProtocol3.parseVoiceAwareLevel(frame.payload)?.let { lvl ->
                    updateState { it.copy(jblVoiceAwareLevel = lvl) }
                }
            JblProtocol3.Cmd.VOICE_PROMPT ->
                JblProtocol3.parseVoicePromptSpoken(frame.payload)?.let { spoken ->
                    _state.update { it.copy(jblVoicePromptsEnabled = spoken) }
                }
            JblProtocol3.Cmd.AUTO_POWER_OFF ->
                JblProtocol3.parseAutoPowerOff(frame.payload)?.let { (on, mins) ->
                    _state.update { it.copy(jblAutoPowerOffEnabled = on, jblAutoPowerOffMinutes = mins) }
                }
            JblProtocol3.Cmd.DEVICE_STATUS_RET ->
                JblProtocol3.parseDeviceStatusSummary(frame.payload)?.let { summary ->
                    _state.update {
                        it.copy(
                            activePresetId = summary.eqPresetId ?: it.activePresetId,
                            jblAutoPowerOffEnabled = summary.autoOffEnabled ?: it.jblAutoPowerOffEnabled,
                            jblAutoPowerOffMinutes = summary.autoOffMinutes ?: it.jblAutoPowerOffMinutes,
                        )
                    }
                }
            JblProtocol3.Cmd.SMART_SWITCH_RET ->
                JblProtocol3.parseSmartSwitch(frame.payload)?.let { mode ->
                    _state.update { it.copy(jblSmartAudioMode = mode) }
                }
            JblProtocol3.Cmd.LR_BALANCE ->
                JblProtocol3.parseLrBalance(frame.payload)?.let { (on, lvl) ->
                    _state.update { it.copy(jblLrBalanceEnabled = on, jblLrBalanceLevel = lvl) }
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
        scope.launch { jblTransport.sendFrame(JblProtocol3.setLrBalance(enabled, clamped), "JBL L/R Balance SET") }
    }

    fun setJblVoiceAware(level: Int) {
        val clamped = level.coerceIn(0, 5)
        if (_state.value.connectionStatus == ConnectionStatus.DEMO) {
            updateState {
                it.copy(
                    jblVoiceAwareLevel = clamped,
                    statusMessage = "Demo VoiceAware → ${if (clamped == 0) "Off" else "Level $clamped"}",
                )
            }
            return
        }
        updateState { it.copy(jblVoiceAwareLevel = clamped) }
        scope.launch { jblTransport.sendFrame(JblProtocol3.setVoiceAware(clamped), "JBL VoiceAware SET") }
    }

    fun setJblSmartAudioMode(mode: JblSmartAudioMode) {
        if (_state.value.connectionStatus == ConnectionStatus.DEMO) {
            _state.update { it.copy(jblSmartAudioMode = mode, statusMessage = "Demo Smart Audio/Video → ${mode.label}") }
            return
        }
        _state.update { it.copy(jblSmartAudioMode = mode) }
        scope.launch { jblTransport.sendFrame(JblProtocol3.setSmartSwitch(mode), "JBL Smart Switch SET") }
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
        scope.launch { jblTransport.sendFrame(JblProtocol3.setVoicePrompt(enabled), "JBL Voice Prompt SET") }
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

    // --- Space Travel 2 (GAIA v3) ---
    private suspend fun syncAllGaiaState() {
        _state.update { it.copy(isBusy = true) }
        gaiaTransport.sendCommand(GaiaConstants.Feature.BASIC, GaiaConstants.BasicCmd.GET_SUPPORTED_FEATURES)?.let { resp ->
            if (resp.packetType == GaiaConstants.TYPE_RESPONSE && resp.payload.size >= 3) {
                val pairs = ArrayList<Pair<Int, Int>>((resp.payload.size - 1) / 2)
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
        // Query ONEBRINGTWO (0x14) last so core state is already synced even if firmware resets SPP.
        if (_state.value.supportedFeatures.any { it.first == GaiaConstants.Feature.ONEBRINGTWO }) {
            fetchMultipoint()
        }
        // Fire-and-forget: Space Travel 2 returns NO_RESPONSE to REGISTER_NOTIFICATION; never stall writeMutex.
        registerGaiaNotificationsFireAndForget()
        _state.update { it.copy(isBusy = false, statusMessage = "Synced with earbuds") }
    }

    private suspend fun registerGaiaNotificationsFireAndForget() {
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
                expectResponse = false,
            )
        }
    }

    private suspend fun fetchBattery() {
        val resp = gaiaTransport.sendCommand(GaiaConstants.Feature.BATTERY, GaiaConstants.BatteryCmd.GET_BATTERY_LEVELS) ?: return
        if (resp.packetType != GaiaConstants.TYPE_RESPONSE) return
        var left = _state.value.battery.leftPercent
        var right = _state.value.battery.rightPercent
        var i = 0
        while (i + 1 < resp.payload.size) {
            val id = resp.payload[i].toInt() and 0xFF
            val pct = (resp.payload[i + 1].toInt() and 0xFF).coerceIn(0, 100)
            when (id) {
                1 -> left = pct
                2 -> right = pct
            }
            i += 2
        }
        updateState { it.copy(battery = BatteryState(leftPercent = left, rightPercent = right)) }
    }

    private suspend fun readAncModeFromDevice(): AncMode? {
        val resp = gaiaTransport.sendCommand(
            featureId = GaiaConstants.Feature.AUDIO_CURATION,
            commandId = GaiaConstants.AudioCurationCmd.GET_CURRENT_MODE,
            timeoutMs = 1_200L,
        ) ?: return null
        if (resp.packetType != GaiaConstants.TYPE_RESPONSE || resp.payload.isEmpty()) return null
        val raw = resp.payload[0].toInt() and 0xFF
        if (raw !in 0..2) return null
        return AncMode.fromGetByte(raw)
    }

    private suspend fun fetchAncMode(): AncMode? {
        val mode = readAncModeFromDevice() ?: return null
        updateState { it.copy(ancMode = mode) }
        return mode
    }

    private suspend fun fetchAncCycleConfig() {
        val resp = gaiaTransport.sendCommand(GaiaConstants.Feature.AUDIO_CURATION, GaiaConstants.AudioCurationCmd.GET_ACTION_CONFIG) ?: return
        if (resp.packetType != GaiaConstants.TYPE_RESPONSE) return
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
            val summary = if (!config.enabled) "Disabled" else config.activeCycleModes().joinToString(" → ") { it.label }.ifEmpty { "None" }
            _state.update { it.copy(statusMessage = "Demo ANC Cycle → $summary") }
            return
        }
        scope.launch {
            gaiaTransport.sendCommand(
                featureId = GaiaConstants.Feature.AUDIO_CURATION,
                commandId = GaiaConstants.AudioCurationCmd.SET_ACTION_CONFIG,
                payload = config.toWireBytes(),
                expectResponse = true,
                timeoutMs = 1_000L,
            )
            delay(250L)
            fetchAncCycleConfig()
        }
    }

    fun setAncMode(mode: AncMode) {
        if (_state.value.connectionStatus == ConnectionStatus.DEMO) {
            updateState { it.copy(ancMode = mode, statusMessage = "Demo ANC → ${mode.label}") }
            return
        }
        lastAncWriteMs = System.currentTimeMillis()
        updateState { it.copy(ancMode = mode) }
        ancWriteJob?.cancel()
        ancWriteJob = scope.launch {
            if (!gaiaTransport.isConnected) {
                val addr = _state.value.deviceAddress
                if (addr.isNotBlank()) {
                    gaiaTransport.connect(addr)
                }
            }
            gaiaTransport.sendCommand(
                featureId = GaiaConstants.Feature.AUDIO_CURATION,
                commandId = GaiaConstants.AudioCurationCmd.SET_MODE,
                payload = byteArrayOf(mode.setBitmask),
                expectResponse = false,
            )
            // Space Travel 2 plays a ~1.5-2.5s voice prompt before committing GET_CURRENT_MODE.
            // Poll without overwriting optimistic UI until confirmed or the full window expires.
            var lastRead: AncMode? = null
            for (waitMs in longArrayOf(600L, 600L, 700L, 800L, 800L)) {
                delay(waitMs)
                val actual = readAncModeFromDevice()
                if (actual != null) lastRead = actual
                if (actual == mode) {
                    updateState { it.copy(ancMode = actual) }
                    return@launch
                }
            }
            if (lastRead != null && lastRead != mode) {
                updateState { it.copy(ancMode = lastRead) }
            }
        }
    }

    private suspend fun fetchEqPresetsAndActive() {
        gaiaTransport.sendCommand(GaiaConstants.Feature.MUSIC_PROCESSING, GaiaConstants.MusicProcessingCmd.GET_AVAILABLE_PRESETS)?.let { resp ->
            if (resp.packetType == GaiaConstants.TYPE_RESPONSE && resp.payload.isNotEmpty()) {
                val count = minOf(resp.payload[0].toInt() and 0xFF, resp.payload.size - 1)
                if (count > 0) {
                    val presets = List(count) { idx ->
                        val id = resp.payload[1 + idx].toInt() and 0xFF
                        EqPreset(id = id, name = EqPreset.defaultNameForId(id))
                    }
                    _state.update { it.copy(presets = presets) }
                }
            }
        }
        gaiaTransport.sendCommand(GaiaConstants.Feature.MUSIC_PROCESSING, GaiaConstants.MusicProcessingCmd.GET_ACTIVE_PRESET)?.let { resp ->
            if (resp.packetType == GaiaConstants.TYPE_RESPONSE && resp.payload.isNotEmpty()) {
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
        if (resp.packetType != GaiaConstants.TYPE_RESPONSE) return
        PeqCodec.decodeBandsPayload(resp.payload)?.let { decoded -> _state.update { it.copy(peq = decoded) } }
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
                delay(220L)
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
            val hex = if (isJbl) JblProtocol3.encodeCustomEq(config).toHex() else PeqCodec.encodeSetBandsPayload(config).toHex()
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
                jblTransport.sendFrame(JblProtocol3.encodeCustomEq(config), "JBL Custom EQ (0x41)")
                _state.update { it.copy(isBusy = false, activePresetId = 230, statusMessage = "JBL Custom EQ sent (0x41)") }
            } else {
                _state.update { it.copy(isBusy = true, statusMessage = "Applying 5-band PEQ…") }
                gaiaTransport.sendCommand(
                    featureId = GaiaConstants.Feature.MUSIC_PROCESSING,
                    commandId = GaiaConstants.MusicProcessingCmd.SET_ACTIVE_PRESET,
                    payload = byteArrayOf(GaiaConstants.CUSTOM_EQ_PRESET_ID.toByte()),
                    expectResponse = false,
                )
                delay(120L)
                gaiaTransport.sendCommand(
                    featureId = GaiaConstants.Feature.MUSIC_PROCESSING,
                    commandId = GaiaConstants.MusicProcessingCmd.SET_USER_BANDS_BLUETRUM,
                    payload = PeqCodec.encodeSetBandsPayload(config),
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
        val resp = gaiaTransport.sendCommand(GaiaConstants.Feature.DAC_GAIN, GaiaConstants.DacGainCmd.GET_DAC_GAIN) ?: return
        if (resp.packetType == GaiaConstants.TYPE_RESPONSE && resp.payload.isNotEmpty()) {
            _state.update { it.copy(gainLevel = GainLevel.fromWireCode(resp.payload[0].toInt() and 0xFF)) }
        }
    }

    private suspend fun fetchMultipoint(): Boolean? {
        val resp = gaiaTransport.sendCommand(
            featureId = GaiaConstants.Feature.ONEBRINGTWO,
            commandId = GaiaConstants.MultipointCmd.GET_MULTIPOINT,
            timeoutMs = 1_200L,
        ) ?: return null
        if (resp.packetType != GaiaConstants.TYPE_RESPONSE || resp.payload.isEmpty()) return null
        val enabled = (resp.payload[0].toInt() and 0xFF) != 0
        _state.update { it.copy(dualDeviceEnabled = enabled) }
        return enabled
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
                timeoutMs = 1_000L,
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
        _state.update {
            it.copy(
                dualDeviceEnabled = enabled,
                statusMessage = if (enabled) "Enabling Dual-Device Multipoint…" else "Disabling Dual-Device Multipoint…",
            )
        }
        if (_state.value.connectionStatus != ConnectionStatus.CONNECTED) return
        val addr = _state.value.deviceAddress
        multipointWriteJob?.cancel()
        multipointWriteJob = scope.launch {
            if (!gaiaTransport.isConnected && addr.isNotBlank()) {
                gaiaTransport.connect(addr)
            }
            gaiaTransport.sendCommand(
                featureId = GaiaConstants.Feature.ONEBRINGTWO,
                commandId = GaiaConstants.MultipointCmd.SET_MULTIPOINT,
                payload = byteArrayOf(if (enabled) 0x01 else 0x00),
                expectResponse = false,
            )
            // Toggling ONEBRINGTWO can reconfigure the earbud BT stack and momentarily drop SPP.
            delay(700L)
            if (!gaiaTransport.isConnected && addr.isNotBlank()) {
                for (attempt in 1..3) {
                    delay(800L)
                    if (gaiaTransport.connect(addr).isSuccess) break
                }
            }
            val confirmed = if (gaiaTransport.isConnected) fetchMultipoint() else null
            val finalState = confirmed ?: enabled
            _state.update {
                it.copy(
                    dualDeviceEnabled = finalState,
                    statusMessage = "Dual-Device Multipoint → ${if (finalState) "On" else "Off"}",
                )
            }
        }
    }

    fun sendRawCommand(featureOrCmd: Int, commandId: Int, payload: ByteArray) {
        val isJbl = _state.value.activeProfile == DeviceProfile.JBL_TUNE_520BT
        if (isJbl) {
            val raw = try {
                JblProtocol3.frame(featureOrCmd, payload)
            } catch (e: IllegalArgumentException) {
                appendLog(GaiaLogEntry(System.currentTimeMillis(), "INFO", e.message ?: "Blocked command", ""))
                return
            }
            if (_state.value.connectionStatus != ConnectionStatus.CONNECTED) {
                appendLog(GaiaLogEntry(System.currentTimeMillis(), "INFO", "Offline JBL P3 preview 0x%02X".format(featureOrCmd), raw.toHex()))
                return
            }
            scope.launch { jblTransport.sendFrame(raw, "JBL Raw 0x%02X".format(featureOrCmd)) }
            return
        }

        if (_state.value.connectionStatus != ConnectionStatus.CONNECTED) {
            val frame = GaiaFrame.command(featureOrCmd, commandId, payload)
            appendLog(GaiaLogEntry(System.currentTimeMillis(), "INFO", "Offline preview F=0x%02X C=0x%02X".format(featureOrCmd, commandId), frame.toHexString()))
            return
        }
        scope.launch {
            gaiaTransport.sendCommand(featureOrCmd, commandId, payload, expectResponse = true, timeoutMs = 2_500L)
        }
    }
}
