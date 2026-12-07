package com.skray9403.spacetravellink.ui.screens

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.skray9403.spacetravellink.protocol.DeviceUiState
import com.skray9403.spacetravellink.protocol.GainLevel
import com.skray9403.spacetravellink.ui.components.ExpressiveMorphToggle
import com.skray9403.spacetravellink.ui.components.ExpressivePillItem
import com.skray9403.spacetravellink.ui.components.ExpressivePillSection

@Composable
fun ControlsScreen(
    state: DeviceUiState,
    onSelectGain: (GainLevel) -> Unit,
    onToggleGameMode: (Boolean) -> Unit,
    onToggleDualDevice: (Boolean) -> Unit,
    modifier: Modifier = Modifier,
) {
    LazyColumn(
        modifier = modifier
            .fillMaxSize()
            .statusBarsPadding()
            .navigationBarsPadding(),
        contentPadding = PaddingValues(top = 72.dp, bottom = 104.dp, start = 16.dp, end = 16.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        item {
            ExpressivePillSection {
                ExpressivePillItem(position = 0, totalCount = 1) {
                    Text("Amplifier Gain", style = MaterialTheme.typography.titleMedium)
                    Text(
                        "GAIA Feature 0x0F · Use High Gain with heavy subtractive PEQ",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    Spacer(Modifier.height(14.dp))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        GainLevel.entries.forEach { level ->
                            ExpressiveMorphToggle(
                                selected = state.gainLevel == level,
                                onClick = { onSelectGain(level) },
                                label = level.label,
                                modifier = Modifier.weight(1f),
                            )
                        }
                    }
                }
            }
        }

        item {
            ExpressivePillSection {
                ExpressivePillItem(position = 0, totalCount = 2) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text("Low-Latency Game Mode", style = MaterialTheme.typography.titleMedium)
                            Text(
                                "55ms low-latency link (quad-tap or GAIA 0x0F)",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                        Switch(checked = state.gameModeEnabled, onCheckedChange = onToggleGameMode)
                    }
                }

                ExpressivePillItem(position = 1, totalCount = 2) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text("Dual-Device Multipoint", style = MaterialTheme.typography.titleMedium)
                            Text(
                                "Stay paired to phone + laptop simultaneously",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                        Switch(checked = state.dualDeviceEnabled, onCheckedChange = onToggleDualDevice)
                    }
                }
            }
        }

        item {
            ExpressivePillSection {
                ExpressivePillItem(position = 0, totalCount = 1) {
                    Text("Space Travel 2 Touch Gestures", style = MaterialTheme.typography.titleMedium)
                    Spacer(Modifier.height(8.dp))
                    Text(
                        """
                        • Single tap: Play / Pause
                        • Double tap: Next / Previous track
                        • Long press (1s): Cycle ANC / Transparency / Off
                        • Quad tap: Toggle 55ms Game Mode
                        """.trimIndent(),
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
        }
    }
}
