package com.skray9403.spacetravellink.ui

import android.annotation.SuppressLint
import android.app.Application
import android.bluetooth.BluetoothDevice
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.os.Build
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.skray9403.spacetravellink.audio.EarbudFinderPlayer
import com.skray9403.spacetravellink.audio.FinderChannel
import com.skray9403.spacetravellink.protocol.AncCycleConfig
import com.skray9403.spacetravellink.protocol.AncMode
import com.skray9403.spacetravellink.protocol.DeviceProfile
import com.skray9403.spacetravellink.protocol.DeviceUiState
import com.skray9403.spacetravellink.protocol.EqFilterType
import com.skray9403.spacetravellink.protocol.GaiaLogEntry
import com.skray9403.spacetravellink.protocol.GainLevel
import com.skray9403.spacetravellink.protocol.JblSmartAudioMode
import com.skray9403.spacetravellink.protocol.PairedBluetoothDevice
import com.skray9403.spacetravellink.protocol.PeqCodec
import com.skray9403.spacetravellink.protocol.PeqConfiguration
import com.skray9403.spacetravellink.protocol.SpaceTravelRepository
import kotlinx.coroutines.flow.StateFlow

class SpaceTravelViewModel(application: Application) : AndroidViewModel(application) {
    private val appContext = application.applicationContext
    private val repository = SpaceTravelRepository.getInstance(appContext)
    private val finderPlayer = EarbudFinderPlayer()

    val uiState: StateFlow<DeviceUiState> = repository.state
    val logs: StateFlow<List<GaiaLogEntry>> = repository.logs
    val isRinging: StateFlow<Boolean> = finderPlayer.isRinging
    val finderChannel: StateFlow<FinderChannel> = finderPlayer.activeChannel

    private val aclReceiver = object : BroadcastReceiver() {
        @SuppressLint("MissingPermission")
        override fun onReceive(context: Context?, intent: Intent?) {
            val action = intent?.action ?: return
            val device: BluetoothDevice? = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                intent.getParcelableExtra(BluetoothDevice.EXTRA_DEVICE, BluetoothDevice::class.java)
            } else {
                @Suppress("DEPRECATION")
                intent.getParcelableExtra(BluetoothDevice.EXTRA_DEVICE)
            }
            val name = try { device?.name } catch (_: Exception) { null }
            val address = device?.address
            when (action) {
                BluetoothDevice.ACTION_ACL_CONNECTED -> repository.onBluetoothAclChanged(name, address, connected = true)
                BluetoothDevice.ACTION_ACL_DISCONNECTED -> repository.onBluetoothAclChanged(name, address, connected = false)
            }
        }
    }

    init {
        val filter = IntentFilter().apply {
            addAction(BluetoothDevice.ACTION_ACL_CONNECTED)
            addAction(BluetoothDevice.ACTION_ACL_DISCONNECTED)
        }
        try {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                appContext.registerReceiver(aclReceiver, filter, Context.RECEIVER_EXPORTED)
            } else {
                appContext.registerReceiver(aclReceiver, filter)
            }
        } catch (_: Exception) {}
        autoDetectAndConnect()
    }

    fun setLoggingEnabled(enabled: Boolean) = repository.setLoggingEnabled(enabled)
    fun setForegroundActive(active: Boolean) = repository.setForegroundActive(active)
    fun autoDetectAndConnect() = repository.refreshConnectedDevices(autoConnectIfIdle = true)
    fun pairedDevices(): List<PairedBluetoothDevice> = repository.listPairedDevices()
    fun selectProfile(profile: DeviceProfile) = repository.selectDeviceProfile(profile)
    fun connect(device: PairedBluetoothDevice) = repository.connect(device)
    fun disconnect() = repository.disconnect()
    fun enableDemoMode() = repository.enableDemoMode()
    fun refreshAll() {
        repository.refreshConnectedDevices(autoConnectIfIdle = true)
        repository.refreshAll()
    }
    fun setAncMode(mode: AncMode) = repository.setAncMode(mode)
    fun setAncCycleConfig(config: AncCycleConfig) = repository.setAncCycleConfig(config)
    fun selectPreset(id: Int) = repository.selectPreset(id)

    fun setJblVoiceAware(level: Int) = repository.setJblVoiceAware(level)
    fun setJblSmartAudioMode(mode: JblSmartAudioMode) = repository.setJblSmartAudioMode(mode)
    fun setJblVoicePrompts(enabled: Boolean) = repository.setJblVoicePrompts(enabled)
    fun setJblAutoPowerOff(enabled: Boolean, minutes: Int) = repository.setJblAutoPowerOff(enabled, minutes)
    fun setJblLrBalance(enabled: Boolean, level: Int) = repository.setJblLrBalance(enabled, level)

    fun updateBand(index: Int, freqHz: Int? = null, gainDb: Float? = null, qFactor: Float? = null, type: EqFilterType? = null) {
        repository.updateLocalPeq { cfg ->
            cfg.copy(
                bands = cfg.bands.map { band ->
                    if (band.index != index) band
                    else band.copy(
                        frequencyHz = freqHz ?: band.frequencyHz,
                        gainDb = gainDb ?: band.gainDb,
                        qFactor = qFactor ?: band.qFactor,
                        filterType = type ?: band.filterType,
                    )
                }
            )
        }
    }

    fun setAutoPreGain(enabled: Boolean) = repository.updateLocalPeq { it.copy(autoPreGain = enabled) }
    fun setManualPreGain(db: Float) = repository.updateLocalPeq { it.copy(autoPreGain = false, preGainDb = db) }
    fun resetPeqFlat() = repository.updateLocalPeq { PeqConfiguration(autoPreGain = true) }

    fun importAutoEq(text: String): Boolean {
        val parsed = PeqCodec.parseAutoEqText(text) ?: return false
        repository.updateLocalPeq { parsed }
        return true
    }

    fun exportAutoEq(): String = PeqCodec.exportAutoEqText(uiState.value.peq)
    fun applyPeqToDevice() = repository.applyPeqToDevice()

    fun setGainLevel(level: GainLevel) = repository.setGainLevelLocal(level)
    fun setGameMode(enabled: Boolean) = repository.setGameModeLocal(enabled)
    fun setDualDevice(enabled: Boolean) = repository.setDualDeviceLocal(enabled)
    fun sendRawGaia(featureId: Int, commandId: Int, payload: ByteArray) =
        repository.sendRawCommand(featureId, commandId, payload)

    fun startRinging(channel: FinderChannel) = finderPlayer.start(viewModelScope, channel)
    fun stopRinging() = finderPlayer.stop()

    override fun onCleared() {
        finderPlayer.stop()
        repository.setForegroundActive(false)
        repository.setLoggingEnabled(false)
        try { appContext.unregisterReceiver(aclReceiver) } catch (_: Exception) {}
        super.onCleared()
    }
}
