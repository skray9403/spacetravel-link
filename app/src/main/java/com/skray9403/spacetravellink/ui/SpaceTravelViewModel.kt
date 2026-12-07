package com.skray9403.spacetravellink.ui

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import com.skray9403.spacetravellink.protocol.AncMode
import com.skray9403.spacetravellink.protocol.DeviceUiState
import com.skray9403.spacetravellink.protocol.EqFilterType
import com.skray9403.spacetravellink.protocol.GainLevel
import com.skray9403.spacetravellink.protocol.PairedBluetoothDevice
import com.skray9403.spacetravellink.protocol.PeqCodec
import com.skray9403.spacetravellink.protocol.PeqConfiguration
import com.skray9403.spacetravellink.protocol.SpaceTravelRepository
import com.skray9403.spacetravellink.protocol.SppGaiaTransport
import kotlinx.coroutines.flow.StateFlow

class SpaceTravelViewModel(application: Application) : AndroidViewModel(application) {
    private val transport = SppGaiaTransport(application.applicationContext)
    private val repository = SpaceTravelRepository(transport)

    val uiState: StateFlow<DeviceUiState> = repository.state

    fun pairedDevices(): List<PairedBluetoothDevice> = repository.listPairedDevices()
    fun connect(device: PairedBluetoothDevice) = repository.connect(device)
    fun disconnect() = repository.disconnect()
    fun enableDemoMode() = repository.enableDemoMode()
    fun refreshAll() = repository.refreshAll()
    fun setAncMode(mode: AncMode) = repository.setAncMode(mode)
    fun selectPreset(id: Int) = repository.selectPreset(id)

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

    fun setAutoPreGain(enabled: Boolean) {
        repository.updateLocalPeq { it.copy(autoPreGain = enabled) }
    }

    fun setManualPreGain(db: Float) {
        repository.updateLocalPeq { it.copy(autoPreGain = false, preGainDb = db) }
    }

    fun resetPeqFlat() {
        repository.updateLocalPeq { PeqConfiguration(autoPreGain = true) }
    }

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
        repository.sendRawGaiaCommand(featureId, commandId, payload)

    override fun onCleared() {
        repository.disconnect()
        super.onCleared()
    }
}
