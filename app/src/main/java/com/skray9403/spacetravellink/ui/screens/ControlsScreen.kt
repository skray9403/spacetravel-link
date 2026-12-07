package com.skray9403.spacetravellink.ui.screens

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ElevatedCard
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.skray9403.spacetravellink.protocol.DeviceUiState
import com.skray9403.spacetravellink.protocol.GainLevel

@Composable
fun ControlsScreen(
    state: DeviceUiState,
    onSelectGain: (GainLevel) -> Unit,
    onToggleGameMode: (Boolean) -> Unit,
    onToggleDualDevice: (Boolean) -> Unit,
    modifier: Modifier = Modifier,
) {
    LazyColumn(
        modifier = modifier.fillMaxSize(),
        contentPadding = PaddingValues(horizontal = 20.dp, vertical = 16.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        // DAC Gain (Feature 0x0F)
        item {
            ElevatedCard(
                shape = MaterialTheme.shapes.large,
                colors = CardDefaults.elevatedCardColors(
                    containerColor = MaterialTheme.colorScheme.surfaceContainerLow,
                ),
                modifier = Modifier.fillMaxWidth(),
            ) {
                Column(modifier = Modifier.padding(18.dp)) {
                    Text("Amplifier Gain", style = MaterialTheme.typography.titleMedium)
                    Text(
                        "GAIA Feature 0x0F · Use High Gain when applying heavy subtractive PEQ",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    Spacer(Modifier.height(12.dp))
                    SingleChoiceSegmentedButtonRow(modifier = Modifier.fillMaxWidth()) {
                        GainLevel.entries.forEachIndexed { idx, level ->
                            SegmentedButton(
                                selected = state.gainLevel == level,
                                onClick = { onSelectGain(level) },
                                shape = SegmentedButtonDefaults.itemShape(idx, GainLevel.entries.size),
                            ) {
                                Text(level.label)
                            }
                        }
                    }
                }
            }
        }

        // Low-Latency Game Mode & Dual-Device (ONEBRINGTWO 0x14)
        item {
            ElevatedCard(
                shape = MaterialTheme.shapes.large,
                colors = CardDefaults.elevatedCardColors(
                    containerColor = MaterialTheme.colorScheme.surfaceContainerLow,
                ),
                modifier = Modifier.fillMaxWidth(),
            ) {
                Column(
                    modifier = Modifier.padding(18.dp),
                    verticalArrangement = Arrangement.spacedBy(16.dp),
                ) {
                    ToggleRow(
                        title = "55 ms Game Mode",
                        subtitle = "Low-latency wireless mode (also 4x tap faceplate)",
                        checked = state.gameModeEnabled,
                        onCheckedChange = onToggleGameMode,
                    )
                    ToggleRow(
                        title = "Dual-Device Connectivity",
                        subtitle = "GAIA Feature 0x14 (ONEBRINGTWO) multipoint switching",
                        checked = state.dualDeviceEnabled,
                        onCheckedChange = onToggleDualDevice,
                    )
                }
            }
        }

        // ANC Cycle Order readout (Feature 0x08 Cmd 0x29)
        item {
            ElevatedCard(
                shape = MaterialTheme.shapes.large,
                colors = CardDefaults.elevatedCardColors(
                    containerColor = MaterialTheme.colorScheme.surfaceContainerLow,
                ),
                modifier = Modifier.fillMaxWidth(),
            ) {
                Column(modifier = Modifier.padding(18.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text("Touch ANC Cycle Config (0x08 / 0x29)", style = MaterialTheme.typography.titleMedium)
                    val cfg = state.ancCycleConfig
                    Text(
                        "Enabled: ${cfg.enabled} · ANC: ${cfg.includeAnc} · Off: ${cfg.includeOff} · Transparency: ${cfg.includeTransparency}",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
        }
    }
}

@Composable
private fun ToggleRow(
    title: String,
    subtitle: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(modifier = Modifier.weight(1f).padding(end = 12.dp)) {
            Text(title, style = MaterialTheme.typography.titleSmall)
            Text(subtitle, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        Switch(checked = checked, onCheckedChange = onCheckedChange)
    }
}
