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
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Bluetooth
import androidx.compose.material.icons.rounded.BluetoothConnected
import androidx.compose.material.icons.rounded.GraphicEq
import androidx.compose.material.icons.rounded.Hearing
import androidx.compose.material.icons.rounded.NoiseControlOff
import androidx.compose.material.icons.rounded.NoiseAware
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material3.AssistChip
import androidx.compose.material3.Button
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ElevatedCard
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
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
        modifier = modifier.fillMaxSize(),
        contentPadding = PaddingValues(horizontal = 20.dp, vertical = 16.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        // Hero Device Card
        item {
            ElevatedCard(
                shape = MaterialTheme.shapes.extraLarge,
                colors = CardDefaults.elevatedCardColors(
                    containerColor = MaterialTheme.colorScheme.surfaceContainer,
                ),
                modifier = Modifier.fillMaxWidth(),
            ) {
                Column(
                    modifier = Modifier.padding(20.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = state.deviceName,
                                style = MaterialTheme.typography.titleLarge,
                            )
                            Text(
                                text = when (state.connectionStatus) {
                                    ConnectionStatus.CONNECTED -> "GAIA v${state.apiVersion} · SPP Connected"
                                    ConnectionStatus.CONNECTING -> "Connecting RFCOMM…"
                                    ConnectionStatus.DEMO -> "Demo Mode · GAIA v${state.apiVersion}"
                                    ConnectionStatus.DISCONNECTED -> "Not connected"
                                },
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                        if (state.connectionStatus == ConnectionStatus.CONNECTED) {
                            IconButton(onClick = onRefresh) {
                                Icon(Icons.Rounded.Refresh, contentDescription = "Refresh device state")
                            }
                        }
                    }

                    Spacer(Modifier.height(12.dp))
                    Image(
                        painter = painterResource(id = R.drawable.hero_st2_open),
                        contentDescription = "Space Travel 2 earbuds and charging case",
                        modifier = Modifier.height(148.dp),
                    )
                    Spacer(Modifier.height(12.dp))

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        if (state.connectionStatus == ConnectionStatus.CONNECTED || state.connectionStatus == ConnectionStatus.DEMO) {
                            OutlinedButton(
                                onClick = onDisconnect,
                                modifier = Modifier.weight(1f),
                            ) {
                                Text("Disconnect")
                            }
                            FilledTonalButton(
                                onClick = { showPicker = true },
                                modifier = Modifier.weight(1f),
                            ) {
                                Icon(Icons.Rounded.BluetoothConnected, contentDescription = null, modifier = Modifier.size(18.dp))
                                Spacer(Modifier.width(6.dp))
                                Text("Switch")
                            }
                        } else {
                            Button(
                                onClick = { showPicker = true },
                                modifier = Modifier.weight(1f),
                            ) {
                                Icon(Icons.Rounded.Bluetooth, contentDescription = null, modifier = Modifier.size(18.dp))
                                Spacer(Modifier.width(6.dp))
                                Text("Connect")
                            }
                            FilledTonalButton(
                                onClick = onEnableDemo,
                                modifier = Modifier.weight(1f),
                            ) {
                                Text("Try Demo")
                            }
                        }
                    }
                }
            }
        }

        // Battery Row
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                BatteryCard("Left", state.battery.leftPercent, Modifier.weight(1f))
                BatteryCard("Right", state.battery.rightPercent, Modifier.weight(1f))
                BatteryCard("Case", state.battery.casePercent, Modifier.weight(1f))
            }
        }

        // ANC Mode Selector (Feature 0x08 Cmd 0x04)
        item {
            ElevatedCard(
                shape = MaterialTheme.shapes.large,
                colors = CardDefaults.elevatedCardColors(
                    containerColor = MaterialTheme.colorScheme.surfaceContainerLow,
                ),
                modifier = Modifier.fillMaxWidth(),
            ) {
                Column(modifier = Modifier.padding(18.dp)) {
                    Text("Noise Control", style = MaterialTheme.typography.titleMedium)
                    Spacer(Modifier.height(4.dp))
                    Text(
                        "GAIA Feature 0x08 · Wide-band ANC & Transparency",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    Spacer(Modifier.height(14.dp))
                    SingleChoiceSegmentedButtonRow(modifier = Modifier.fillMaxWidth()) {
                        AncMode.entries.forEachIndexed { index, mode ->
                            SegmentedButton(
                                selected = state.ancMode == mode,
                                onClick = { onSelectAnc(mode) },
                                shape = SegmentedButtonDefaults.itemShape(index, AncMode.entries.size),
                                icon = {
                                    Icon(
                                        imageVector = when (mode) {
                                            AncMode.OFF -> Icons.Rounded.NoiseControlOff
                                            AncMode.ANC -> Icons.Rounded.NoiseAware
                                            AncMode.TRANSPARENCY -> Icons.Rounded.Hearing
                                        },
                                        contentDescription = null,
                                        modifier = Modifier.size(18.dp),
                                    )
                                },
                            ) {
                                Text(mode.label, maxLines = 1)
                            }
                        }
                    }
                }
            }
        }

        // Quick EQ Presets (Feature 0x05 Cmd 0x01 / 0x03)
        item {
            ElevatedCard(
                shape = MaterialTheme.shapes.large,
                colors = CardDefaults.elevatedCardColors(
                    containerColor = MaterialTheme.colorScheme.surfaceContainerLow,
                ),
                modifier = Modifier.fillMaxWidth(),
            ) {
                Column(modifier = Modifier.padding(18.dp)) {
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
                            FilterChip(
                                selected = state.activePresetId == preset.id,
                                onClick = { onSelectPreset(preset.id) },
                                label = { Text(preset.name) },
                            )
                        }
                    }
                }
            }
        }

        state.statusMessage?.let { msg ->
            item {
                Surface(
                    shape = MaterialTheme.shapes.medium,
                    color = MaterialTheme.colorScheme.surfaceContainerHigh,
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Text(
                        text = msg,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(horizontal = 16.dp, vertical = 12.dp),
                    )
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
                        "No paired Bluetooth devices found. Pair your Space Travel 2 in Android Settings first, or use Demo Mode.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                } else {
                    devices.forEach { dev ->
                        Surface(
                            onClick = {
                                showPicker = false
                                onConnect(dev)
                            },
                            shape = MaterialTheme.shapes.medium,
                            color = MaterialTheme.colorScheme.surfaceContainerHigh,
                            modifier = Modifier.fillMaxWidth(),
                        ) {
                            Row(
                                modifier = Modifier.padding(16.dp),
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Icon(Icons.Rounded.Bluetooth, contentDescription = null)
                                Spacer(Modifier.width(12.dp))
                                Column {
                                    Text(dev.name, style = MaterialTheme.typography.titleMedium)
                                    Text(dev.address, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                }
                            }
                        }
                    }
                }
                AssistChip(
                    onClick = {
                        showPicker = false
                        onEnableDemo()
                    },
                    label = { Text("Continue in Demo Mode") },
                )
                Spacer(Modifier.height(20.dp))
            }
        }
    }
}

@Composable
private fun BatteryCard(label: String, percent: Int?, modifier: Modifier = Modifier) {
    val animatedProgress by animateFloatAsState(
        targetValue = (percent ?: 0) / 100f,
        animationSpec = MaterialTheme.motionScheme.defaultSpatialSpec(),
        label = "battery_$label",
    )
    Surface(
        shape = MaterialTheme.shapes.large,
        color = MaterialTheme.colorScheme.surfaceContainerLow,
        modifier = modifier,
    ) {
        Column(modifier = Modifier.padding(14.dp)) {
            Text(label, style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
            Spacer(Modifier.height(4.dp))
            Text(
                text = percent?.let { "$it%" } ?: "—",
                style = MaterialTheme.typography.titleLarge,
                fontWeight = FontWeight.Bold,
            )
            Spacer(Modifier.height(8.dp))
            LinearProgressIndicator(
                progress = { animatedProgress },
                modifier = Modifier.fillMaxWidth().height(6.dp),
                strokeCap = StrokeCap.Round,
            )
        }
    }
}
