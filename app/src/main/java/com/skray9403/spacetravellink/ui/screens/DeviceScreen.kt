package com.skray9403.spacetravellink.ui.screens

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Bluetooth
import androidx.compose.material.icons.rounded.BluetoothConnected
import androidx.compose.material.icons.rounded.GraphicEq
import androidx.compose.material.icons.rounded.Headphones
import androidx.compose.material.icons.rounded.Hearing
import androidx.compose.material.icons.rounded.NoiseAware
import androidx.compose.material.icons.rounded.NoiseControlOff
import androidx.compose.material.icons.rounded.RecordVoiceOver
import androidx.compose.material3.Button
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.skray9403.spacetravellink.R
import com.skray9403.spacetravellink.protocol.AncMode
import com.skray9403.spacetravellink.protocol.ConnectionStatus
import com.skray9403.spacetravellink.protocol.DeviceProfile
import com.skray9403.spacetravellink.protocol.DeviceUiState
import com.skray9403.spacetravellink.protocol.PairedBluetoothDevice
import com.skray9403.spacetravellink.ui.components.ExpressiveMorphToggle
import com.skray9403.spacetravellink.ui.components.ExpressivePillItem
import com.skray9403.spacetravellink.ui.components.ExpressivePillSection

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun DeviceScreen(
    state: DeviceUiState,
    pairedDevicesProvider: () -> List<PairedBluetoothDevice>,
    onSelectProfile: (DeviceProfile) -> Unit,
    onConnect: (PairedBluetoothDevice) -> Unit,
    onDisconnect: () -> Unit,
    onEnableDemo: () -> Unit,
    onRefresh: () -> Unit,
    onSelectAnc: (AncMode) -> Unit,
    onSelectJblVoiceAware: (Int) -> Unit,
    onSelectPreset: (Int) -> Unit,
    modifier: Modifier = Modifier,
) {
    var showPicker by remember { mutableStateOf(false) }
    val isJbl = state.activeProfile == DeviceProfile.JBL_TUNE_520BT

    LazyColumn(
        modifier = modifier
            .fillMaxSize()
            .statusBarsPadding()
            .navigationBarsPadding(),
        contentPadding = PaddingValues(top = 72.dp, bottom = 104.dp, start = 16.dp, end = 16.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        // Device Profile Switcher
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                DeviceProfile.entries.forEach { profile ->
                    ExpressiveMorphToggle(
                        selected = state.activeProfile == profile,
                        onClick = { onSelectProfile(profile) },
                        label = profile.shortLabel,
                        modifier = Modifier.weight(1f),
                    )
                }
            }
        }

        // Hero Device Showcase (grouped expressive pill section)
        item {
            ExpressivePillSection {
                ExpressivePillItem(
                    position = 0,
                    totalCount = 2,
                    containerColor = MaterialTheme.colorScheme.surfaceContainer,
                ) {
                    Column(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalAlignment = Alignment.CenterHorizontally,
                    ) {
                        if (isJbl) {
                            Surface(
                                shape = CircleShape,
                                color = MaterialTheme.colorScheme.primaryContainer,
                                modifier = Modifier.size(112.dp),
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.Headphones,
                                    contentDescription = "JBL Tune 520BT wireless on-ear headphones",
                                    tint = MaterialTheme.colorScheme.onPrimaryContainer,
                                    modifier = Modifier.padding(26.dp),
                                )
                            }
                            Spacer(Modifier.height(12.dp))
                        } else {
                            Image(
                                painter = painterResource(R.drawable.hero_st2_open),
                                contentDescription = "Space Travel 2 earbuds and charging case",
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(156.dp),
                            )
                            Spacer(Modifier.height(6.dp))
                        }
                        Text(
                            text = state.activeProfile.displayName,
                            style = MaterialTheme.typography.headlineMedium,
                        )
                        Spacer(Modifier.height(2.dp))
                        Text(
                            text = state.statusMessage ?: state.connectionStatus.name.lowercase().replaceFirstChar { it.uppercase() },
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }

                ExpressivePillItem(
                    position = 1,
                    totalCount = 2,
                    containerColor = MaterialTheme.colorScheme.surfaceContainerLow,
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        if (state.connectionStatus == ConnectionStatus.CONNECTED) {
                            OutlinedButton(
                                onClick = onDisconnect,
                                shape = CircleShape,
                                modifier = Modifier.weight(1f),
                            ) {
                                Text("Disconnect")
                            }
                        } else {
                            Button(
                                onClick = { showPicker = true },
                                shape = CircleShape,
                                modifier = Modifier.weight(1.3f),
                            ) {
                                Icon(Icons.Rounded.Bluetooth, contentDescription = null, modifier = Modifier.size(18.dp))
                                Spacer(Modifier.width(6.dp))
                                Text(if (isJbl) "Connect JBL" else "Connect Earbuds")
                            }
                        }
                        FilledTonalButton(
                            onClick = onEnableDemo,
                            shape = CircleShape,
                            modifier = Modifier.weight(1f),
                        ) {
                            Text("Demo Mode")
                        }
                    }
                }
            }
        }

        // Battery Row
        item {
            if (isJbl) {
                BatteryPill(
                    label = "Headset Battery · 57h rated (BT 5.3)",
                    percent = state.battery.headsetPercent,
                    modifier = Modifier.fillMaxWidth(),
                )
            } else {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    BatteryPill("Left", state.battery.leftPercent, Modifier.weight(1f))
                    BatteryPill("Right", state.battery.rightPercent, Modifier.weight(1f))
                    BatteryPill("Case", state.battery.casePercent, Modifier.weight(1f))
                }
            }
        }

        // Primary Acoustic Control: ANC (Space Travel 2) OR VoiceAware (JBL Tune 520BT)
        item {
            ExpressivePillSection {
                ExpressivePillItem(position = 0, totalCount = 1) {
                    if (isJbl) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(Icons.Rounded.RecordVoiceOver, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                            Spacer(Modifier.width(8.dp))
                            Text("VoiceAware Sidetone", style = MaterialTheme.typography.titleMedium)
                        }
                        Text(
                            "Harman P3 0x98 · Hear your own voice during calls (passive on-ear, no ANC)",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                        Spacer(Modifier.height(12.dp))
                        val levels = listOf(0 to "Off", 1 to "Low", 3 to "Mid", 5 to "High")
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                        ) {
                            levels.forEach { (lvl, label) ->
                                val active = when (lvl) {
                                    0 -> state.jblVoiceAwareLevel == 0
                                    1 -> state.jblVoiceAwareLevel in 1..2
                                    3 -> state.jblVoiceAwareLevel in 3..4
                                    else -> state.jblVoiceAwareLevel >= 5
                                }
                                ExpressiveMorphToggle(
                                    selected = active,
                                    onClick = { onSelectJblVoiceAware(lvl) },
                                    label = label,
                                    modifier = Modifier.weight(1f),
                                )
                            }
                        }
                    } else {
                        Text("Noise Control", style = MaterialTheme.typography.titleMedium)
                        Text(
                            "GAIA Feature 0x08 · Wide-band ANC & Transparency",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                        Spacer(Modifier.height(12.dp))
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                        ) {
                            val modes = listOf(
                                Triple(AncMode.OFF, "Off", Icons.Rounded.NoiseControlOff),
                                Triple(AncMode.ANC, "ANC", Icons.Rounded.NoiseAware),
                                Triple(AncMode.TRANSPARENCY, "Transparency", Icons.Rounded.Hearing),
                            )
                            modes.forEach { (mode, label, icon) ->
                                ExpressiveMorphToggle(
                                    selected = state.ancMode == mode,
                                    onClick = { onSelectAnc(mode) },
                                    label = label,
                                    icon = icon,
                                    modifier = Modifier.weight(1f),
                                )
                            }
                        }
                    }
                }
            }
        }

        // Sound Presets (Expressive shape-morphing connected pills)
        item {
            ExpressivePillSection {
                ExpressivePillItem(position = 0, totalCount = 1) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Rounded.GraphicEq, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                        Spacer(Modifier.width(8.dp))
                        Text(
                            if (isJbl) "JBL Pure Bass Presets (0x40)" else "Sound Presets",
                            style = MaterialTheme.typography.titleMedium,
                        )
                    }
                    Spacer(Modifier.height(12.dp))
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        state.presets.forEach { preset ->
                            ExpressiveMorphToggle(
                                selected = state.activePresetId == preset.id,
                                onClick = { onSelectPreset(preset.id) },
                                label = preset.name,
                            )
                        }
                    }
                }
            }
        }
    }

    if (showPicker) {
        val devices = remember(showPicker) { pairedDevicesProvider() }
        ModalBottomSheet(onDismissRequest = { showPicker = false }) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 20.dp, vertical = 12.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                Text(
                    if (isJbl) "Select Paired JBL Tune 520BT" else "Select Paired Space Travel 2",
                    style = MaterialTheme.typography.titleLarge,
                )
                if (devices.isEmpty()) {
                    Text(
                        "No paired Bluetooth devices found. Pair your headphones in Android Bluetooth settings and grant Nearby Devices permission.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                } else {
                    ExpressivePillSection {
                        devices.forEach { dev ->
                            val isRecognized = dev.name.contains("space travel", ignoreCase = true) ||
                                dev.name.contains("moondrop", ignoreCase = true) ||
                                dev.name.contains("jbl", ignoreCase = true) ||
                                dev.name.contains("520bt", ignoreCase = true)
                            Surface(
                                onClick = {
                                    showPicker = false
                                    onConnect(dev)
                                },
                                shape = MaterialTheme.shapes.large,
                                color = if (isRecognized) {
                                    MaterialTheme.colorScheme.primaryContainer
                                } else {
                                    MaterialTheme.colorScheme.surfaceContainerHigh
                                },
                                modifier = Modifier.fillMaxWidth(),
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 16.dp, vertical = 14.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                ) {
                                    Column {
                                        Text(dev.name, style = MaterialTheme.typography.titleMedium)
                                        Text(
                                            dev.address,
                                            style = MaterialTheme.typography.bodySmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        )
                                    }
                                    if (isRecognized) {
                                        Icon(Icons.Rounded.BluetoothConnected, contentDescription = null)
                                    }
                                }
                            }
                        }
                    }
                }
                Spacer(Modifier.height(24.dp))
            }
        }
    }
}

@Composable
private fun BatteryPill(label: String, percent: Int?, modifier: Modifier = Modifier) {
    val animatedProgress by animateFloatAsState(
        targetValue = (percent ?: 0) / 100f,
        label = "battery_progress",
    )
    Surface(
        shape = MaterialTheme.shapes.large,
        color = MaterialTheme.colorScheme.surfaceContainerLow,
        modifier = modifier,
    ) {
        Column(modifier = Modifier.padding(horizontal = 14.dp, vertical = 12.dp)) {
            Text(label, style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
            Spacer(Modifier.height(4.dp))
            Text(
                text = percent?.let { "$it%" } ?: "—",
                style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold),
            )
            Spacer(Modifier.height(8.dp))
            LinearProgressIndicator(
                progress = { animatedProgress },
                strokeCap = StrokeCap.Round,
                modifier = Modifier.fillMaxWidth().height(6.dp),
            )
        }
    }
}
