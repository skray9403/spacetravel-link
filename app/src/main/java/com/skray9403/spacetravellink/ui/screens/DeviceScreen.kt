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
import androidx.compose.material.icons.rounded.Hearing
import androidx.compose.material.icons.rounded.NoiseAware
import androidx.compose.material.icons.rounded.NoiseControlOff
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
    onConnect: (PairedBluetoothDevice) -> Unit,
    onDisconnect: () -> Unit,
    onEnableDemo: () -> Unit,
    onRefresh: () -> Unit,
    onSelectAnc: (AncMode) -> Unit,
    onSelectPreset: (Int) -> Unit,
    modifier: Modifier = Modifier,
) {
    var showPicker by remember { mutableStateOf(false) }

    LazyColumn(
        modifier = modifier
            .fillMaxSize()
            .statusBarsPadding()
            .navigationBarsPadding(),
        contentPadding = PaddingValues(top = 72.dp, bottom = 104.dp, start = 16.dp, end = 16.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp),
    ) {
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
                        Image(
                            painter = painterResource(R.drawable.hero_st2_open),
                            contentDescription = "Space Travel 2 earbuds and charging case",
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(156.dp),
                        )
                        Spacer(Modifier.height(6.dp))
                        Text(
                            text = "MOONDROP Space Travel 2",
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
                            FilledTonalButton(
                                onClick = onRefresh,
                                shape = CircleShape,
                                modifier = Modifier.weight(1f),
                            ) {
                                Text("Sync State")
                            }
                        } else {
                            Button(
                                onClick = { showPicker = true },
                                shape = CircleShape,
                                modifier = Modifier.weight(1.3f),
                            ) {
                                Icon(Icons.Rounded.Bluetooth, contentDescription = null, modifier = Modifier.size(18.dp))
                                Spacer(Modifier.width(6.dp))
                                Text("Connect Earbuds")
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
        }

        // Expressive Battery Pill Row
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                BatteryPill(label = "Left", percent = state.battery.leftPercent, modifier = Modifier.weight(1f))
                BatteryPill(label = "Right", percent = state.battery.rightPercent, modifier = Modifier.weight(1f))
                BatteryPill(label = "Case", percent = state.battery.casePercent, modifier = Modifier.weight(1f))
            }
        }

        // Noise Control — M3 Expressive Shape-Morphing Connected Pill Group
        item {
            ExpressivePillSection {
                ExpressivePillItem(position = 0, totalCount = 1) {
                    Text("Noise Control", style = MaterialTheme.typography.titleMedium)
                    Text(
                        "GAIA Feature 0x08 · Wide-band ANC & Transparency",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    Spacer(Modifier.height(14.dp))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        AncMode.entries.forEach { mode ->
                            ExpressiveMorphToggle(
                                selected = state.ancMode == mode,
                                onClick = { onSelectAnc(mode) },
                                label = mode.label,
                                icon = when (mode) {
                                    AncMode.OFF -> Icons.Rounded.NoiseControlOff
                                    AncMode.ANC -> Icons.Rounded.NoiseAware
                                    AncMode.TRANSPARENCY -> Icons.Rounded.Hearing
                                },
                                modifier = Modifier.weight(1f),
                            )
                        }
                    }
                }
            }
        }

        // Sound Presets — Shape-Morphing Expressive Flow Pills
        item {
            ExpressivePillSection {
                ExpressivePillItem(position = 0, totalCount = 1) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Rounded.GraphicEq, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                        Spacer(Modifier.width(8.dp))
                        Text("Sound Presets", style = MaterialTheme.typography.titleMedium)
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
                Text("Select Paired Space Travel 2", style = MaterialTheme.typography.titleLarge)
                if (devices.isEmpty()) {
                    Text(
                        "No paired Bluetooth devices found. Pair your Space Travel 2 in Android Bluetooth settings and grant Nearby Devices permission.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                } else {
                    ExpressivePillSection {
                        devices.forEachIndexed { idx, dev ->
                            val isSt2 = dev.name.contains("space travel", ignoreCase = true) ||
                                dev.name.contains("moondrop", ignoreCase = true)
                            Surface(
                                onClick = {
                                    showPicker = false
                                    onConnect(dev)
                                },
                                shape = MaterialTheme.shapes.large,
                                color = if (isSt2) {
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
                                    if (isSt2) {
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
        animationSpec = MaterialTheme.motionScheme.defaultSpatialSpec(),
        label = "battery_progress",
    )
    Surface(
        modifier = modifier,
        shape = MaterialTheme.shapes.large,
        color = MaterialTheme.colorScheme.surfaceContainerLow,
        tonalElevation = 1.dp,
    ) {
        Column(modifier = Modifier.padding(14.dp)) {
            Text(
                label,
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Spacer(Modifier.height(4.dp))
            Text(
                text = percent?.let { "$it%" } ?: "—",
                style = MaterialTheme.typography.titleLarge,
                fontWeight = FontWeight.Bold,
            )
            Spacer(Modifier.height(8.dp))
            LinearProgressIndicator(
                progress = { animatedProgress },
                modifier = Modifier
                    .fillMaxWidth()
                    .height(8.dp),
                strokeCap = StrokeCap.Round,
            )
        }
    }
}
