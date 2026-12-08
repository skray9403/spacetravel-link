package com.skray9403.spacetravellink.system

import android.app.PendingIntent
import android.content.Intent
import android.os.Build
import android.service.quicksettings.Tile
import android.service.quicksettings.TileService
import com.skray9403.spacetravellink.MainActivity
import com.skray9403.spacetravellink.protocol.AncMode
import com.skray9403.spacetravellink.protocol.ConnectionStatus
import com.skray9403.spacetravellink.protocol.DeviceProfile
import com.skray9403.spacetravellink.protocol.SpaceTravelRepository

/**
 * 1st-party style Quick Settings Tile for instant 1-tap ANC cycling with zero background polling.
 */
class SpaceTravelTileService : TileService() {

    override fun onStartListening() {
        super.onStartListening()
        syncTileUi()
    }

    override fun onClick() {
        super.onClick()
        val repo = SpaceTravelRepository.getInstance(applicationContext)
        val state = repo.state.value

        if (state.connectionStatus == ConnectionStatus.CONNECTED || state.connectionStatus == ConnectionStatus.DEMO) {
            if (state.activeProfile == DeviceProfile.MOONDROP_SPACE_TRAVEL_2) {
                val cycle = state.ancCycleConfig.activeCycleModes().ifEmpty {
                    listOf(AncMode.ANC, AncMode.TRANSPARENCY, AncMode.OFF)
                }
                val currentIdx = cycle.indexOf(state.ancMode)
                val nextMode = cycle[(currentIdx + 1) % cycle.size]
                repo.setAncMode(nextMode)
                syncTileUi(overrideAnc = nextMode)
            } else {
                // JBL Tune 520BT: cycle VoiceAware Off -> Low -> Mid -> High -> Off
                val nextLevel = when (state.jblVoiceAwareLevel) {
                    0 -> 1
                    in 1..2 -> 3
                    in 3..4 -> 5
                    else -> 0
                }
                repo.setJblVoiceAware(nextLevel)
                syncTileUi()
            }
        } else {
            val active = repo.listConnectedSupportedDevices()
            if (active.isNotEmpty()) {
                repo.connect(active.first())
                syncTileUi()
            } else {
                val intent = Intent(applicationContext, MainActivity::class.java).apply {
                    addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                }
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
                    val pi = PendingIntent.getActivity(
                        applicationContext,
                        0,
                        intent,
                        PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
                    )
                    startActivityAndCollapse(pi)
                } else {
                    @Suppress("DEPRECATION")
                    startActivityAndCollapse(intent)
                }
            }
        }
    }

    private fun syncTileUi(overrideAnc: AncMode? = null) {
        val tile = qsTile ?: return
        val repo = SpaceTravelRepository.getInstance(applicationContext)
        val state = repo.state.value
        val connected = state.connectionStatus == ConnectionStatus.CONNECTED || state.connectionStatus == ConnectionStatus.DEMO

        if (!connected) {
            tile.state = Tile.STATE_INACTIVE
            tile.label = "Space Travel"
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                tile.subtitle = "Tap to connect"
            }
            tile.updateTile()
            return
        }

        if (state.activeProfile == DeviceProfile.MOONDROP_SPACE_TRAVEL_2) {
            val mode = overrideAnc ?: state.ancMode
            tile.state = if (mode == AncMode.OFF) Tile.STATE_INACTIVE else Tile.STATE_ACTIVE
            tile.label = "Noise Control"
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                val l = state.battery.leftPercent?.let { "L $it%" }
                val r = state.battery.rightPercent?.let { "R $it%" }
                val bat = listOfNotNull(l, r).joinToString(" ")
                tile.subtitle = if (bat.isNotEmpty()) "${mode.label} · $bat" else mode.label
            }
        } else {
            tile.state = if (state.jblVoiceAwareLevel > 0) Tile.STATE_ACTIVE else Tile.STATE_INACTIVE
            tile.label = "JBL 520BT"
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                val va = when (state.jblVoiceAwareLevel) {
                    0 -> "VoiceAware Off"
                    in 1..2 -> "VoiceAware Low"
                    in 3..4 -> "VoiceAware Mid"
                    else -> "VoiceAware High"
                }
                val bat = state.battery.headsetPercent?.let { "$it% · " } ?: ""
                tile.subtitle = "$bat$va"
            }
        }
        tile.updateTile()
    }
}
