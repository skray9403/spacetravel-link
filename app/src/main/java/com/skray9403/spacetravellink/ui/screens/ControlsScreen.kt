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
import androidx.compose.material3.Slider
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.skray9403.spacetravellink.protocol.DeviceProfile
import com.skray9403.spacetravellink.protocol.DeviceUiState
import com.skray9403.spacetravellink.protocol.GainLevel
import com.skray9403.spacetravellink.protocol.JblSmartAudioMode
import com.skray9403.spacetravellink.ui.components.ExpressiveMorphToggle
import com.skray9403.spacetravellink.ui.components.ExpressivePillItem
import com.skray9403.spacetravellink.ui.components.ExpressivePillSection

@Composable
fun ControlsScreen(
    state: DeviceUiState,
    onSelectGain: (GainLevel) -> Unit,
    onToggleGameMode: (Boolean) -> Unit,
    onToggleDualDevice: (Boolean) -> Unit,
    onSelectJblSmartAudio: (JblSmartAudioMode) -> Unit,
    onToggleJblVoicePrompts: (Boolean) -> Unit,
    onSetJblAutoPowerOff: (Boolean, Int) -> Unit,
    onSetJblLrBalance: (Boolean, Int) -> Unit,
    modifier: Modifier = Modifier,
) {
    val isJbl = state.activeProfile == DeviceProfile.JBL_TUNE_520BT

    LazyColumn(
        modifier = modifier
            .fillMaxSize()
            .statusBarsPadding()
            .navigationBarsPadding(),
        contentPadding = PaddingValues(top = 72.dp, bottom = 104.dp, start = 16.dp, end = 16.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        if (isJbl) {
            item {
                ExpressivePillSection {
                    ExpressivePillItem(position = 0, totalCount = 1) {
                        Text("Smart Audio & Video Mode", style = MaterialTheme.typography.titleMedium)
                        Text(
                            "Harman P3 0x81 · Balance AAC bitrate vs 90ms low-latency video sync",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                        Spacer(Modifier.height(12.dp))
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                        ) {
                            JblSmartAudioMode.entries.forEach { mode ->
                                ExpressiveMorphToggle(
                                    selected = state.jblSmartAudioMode == mode,
                                    onClick = { onSelectJblSmartAudio(mode) },
                                    label = mode.label,
                                    modifier = Modifier.weight(1f),
                                )
                            }
                        }
                        Spacer(Modifier.height(6.dp))
                        Text(
                            "Active profile: ${state.jblSmartAudioMode.detail}",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
            }

            item {
                ExpressivePillSection {
                    ExpressivePillItem(position = 0, totalCount = 2) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween,
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text("Spoken Voice Prompts", style = MaterialTheme.typography.titleMedium)
                                Text(
                                    "Harman P3 0x93 · Spoken alerts instead of simple tones",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                            Switch(
                                checked = state.jblVoicePromptsEnabled,
                                onCheckedChange = onToggleJblVoicePrompts,
                            )
                        }
                    }

                    ExpressivePillItem(position = 1, totalCount = 2) {
                        Text("Auto Power Off", style = MaterialTheme.typography.titleMedium)
                        Text(
                            "Harman P3 0x33 · Save 57h battery when idle",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                        Spacer(Modifier.height(10.dp))
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                        ) {
                            val presets = listOf(0 to "Off", 30 to "30m", 60 to "1h", 120 to "2h")
                            presets.forEach { (mins, label) ->
                                val selected = if (mins == 0) {
                                    !state.jblAutoPowerOffEnabled
                                } else {
                                    state.jblAutoPowerOffEnabled && state.jblAutoPowerOffMinutes == mins
                                }
                                ExpressiveMorphToggle(
                                    selected = selected,
                                    onClick = {
                                        if (mins == 0) onSetJblAutoPowerOff(false, state.jblAutoPowerOffMinutes)
                                        else onSetJblAutoPowerOff(true, mins)
                                    },
                                    label = label,
                                    modifier = Modifier.weight(1f),
                                )
                            }
                        }
                    }
                }
            }

            item {
                ExpressivePillSection {
                    ExpressivePillItem(position = 0, totalCount = 1) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween,
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text("Left / Right Sound Balance", style = MaterialTheme.typography.titleMedium)
                                Text(
                                    "Harman P3 0xA8 · Shift stereo balance left or right",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                            Switch(
                                checked = state.jblLrBalanceEnabled,
                                onCheckedChange = { onSetJblLrBalance(it, state.jblLrBalanceLevel) },
                            )
                        }
                        Spacer(Modifier.height(8.dp))
                        val centered = state.jblLrBalanceLevel - 100
                        val balanceLabel = when {
                            centered < 0 -> "L ${-centered}"
                            centered > 0 -> "R +$centered"
                            else -> "Center (0)"
                        }
                        Slider(
                            value = state.jblLrBalanceLevel.toFloat(),
                            onValueChange = { onSetJblLrBalance(true, it.toInt()) },
                            valueRange = 0f..200f,
                            enabled = state.jblLrBalanceEnabled,
                        )
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                        ) {
                            Text("L", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            Text(balanceLabel, style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.primary)
                            Text("R", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                    }
                }
            }

            item {
                ExpressivePillSection {
                    ExpressivePillItem(position = 0, totalCount = 1) {
                        Text("JBL Tune 520BT Earcup Controls", style = MaterialTheme.typography.titleMedium)
                        Spacer(Modifier.height(8.dp))
                        Text(
                            """
                            • Center button (1×): Play / Pause / Answer call
                            • Center button (2×): Activate Google Assistant / Siri
                            • Volume + / − (hold 2s): Next / Previous track
                            • Power button (hold 2s): Power On / Off (BT 5.3 Multipoint)
                            """.trimIndent(),
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
            }
        } else {
            item {
                ExpressivePillSection {
                    ExpressivePillItem(position = 0, totalCount = 1) {
                        Text("Amplifier Gain", style = MaterialTheme.typography.titleMedium)
                        Text(
                            "GAIA 0x0F (GET 0x01 / SET 0x02) · Reversed index: 0=High, 1=Med, 2=Low",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                        Spacer(Modifier.height(12.dp))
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
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween,
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text("Low-Latency Game Mode", style = MaterialTheme.typography.titleMedium)
                                Text(
                                    "Hardware-only via quad-tap on earbuds (no GAIA wire opcode on Space Travel 2)",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                            Switch(
                                checked = state.gameModeEnabled,
                                onCheckedChange = onToggleGameMode,
                            )
                        }
                    }

                    ExpressivePillItem(position = 1, totalCount = 2) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween,
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text("Dual-Device Multipoint", style = MaterialTheme.typography.titleMedium)
                                Text(
                                    "Firmware-managed on Space Travel 2 v1.6.0 (sending GAIA 0x14 closes SPP)",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                            Switch(
                                checked = state.dualDeviceEnabled,
                                onCheckedChange = onToggleDualDevice,
                            )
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
}
