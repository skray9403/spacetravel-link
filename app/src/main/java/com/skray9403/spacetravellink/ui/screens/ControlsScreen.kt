package com.skray9403.spacetravellink.ui.screens

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Hearing
import androidx.compose.material.icons.rounded.KeyboardArrowDown
import androidx.compose.material.icons.rounded.KeyboardArrowUp
import androidx.compose.material.icons.rounded.NoiseAware
import androidx.compose.material.icons.rounded.NoiseControlOff
import androidx.compose.material.icons.rounded.NotificationsActive
import androidx.compose.material.icons.rounded.Stop
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.pulltorefresh.PullToRefreshBox
import androidx.compose.material3.pulltorefresh.PullToRefreshDefaults
import androidx.compose.material3.pulltorefresh.rememberPullToRefreshState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.skray9403.spacetravellink.audio.FinderChannel
import com.skray9403.spacetravellink.protocol.AncCycleConfig
import com.skray9403.spacetravellink.protocol.AncCycleOrder
import com.skray9403.spacetravellink.protocol.AncMode
import com.skray9403.spacetravellink.protocol.DeviceProfile
import com.skray9403.spacetravellink.protocol.DeviceUiState
import com.skray9403.spacetravellink.protocol.GainLevel
import com.skray9403.spacetravellink.protocol.JblSmartAudioMode
import com.skray9403.spacetravellink.ui.components.ExpressiveActionButton
import com.skray9403.spacetravellink.ui.components.ExpressiveButtonStyle
import com.skray9403.spacetravellink.ui.components.ExpressiveMorphToggle
import com.skray9403.spacetravellink.ui.components.ExpressivePillItem
import com.skray9403.spacetravellink.ui.components.ExpressivePillSection
import com.skray9403.spacetravellink.ui.components.ExpressiveSwitch
import com.skray9403.spacetravellink.ui.components.ExpressiveTagChip

@Composable
fun ControlsScreen(
    state: DeviceUiState,
    isRinging: Boolean,
    finderChannel: FinderChannel,
    onStartRinging: (FinderChannel) -> Unit,
    onStopRinging: () -> Unit,
    onSelectGain: (GainLevel) -> Unit,
    onUpdateAncCycleConfig: (AncCycleConfig) -> Unit,
    onToggleGameMode: (Boolean) -> Unit,
    onToggleDualDevice: (Boolean) -> Unit,
    onSelectJblSmartAudio: (JblSmartAudioMode) -> Unit,
    onToggleJblVoicePrompts: (Boolean) -> Unit,
    onSetJblAutoPowerOff: (Boolean, Int) -> Unit,
    onSetJblLrBalance: (Boolean, Int) -> Unit,
    onRefresh: () -> Unit = {},
    modifier: Modifier = Modifier,
) {
    val isJbl = state.activeProfile == DeviceProfile.JBL_TUNE_520BT
    val haptics = LocalHapticFeedback.current

    val pullState = rememberPullToRefreshState()
    PullToRefreshBox(
        isRefreshing = state.isBusy,
        onRefresh = onRefresh,
        state = pullState,
        indicator = {
            PullToRefreshDefaults.LoadingIndicator(
                state = pullState,
                isRefreshing = state.isBusy,
                modifier = Modifier
                    .align(Alignment.TopCenter)
                    .statusBarsPadding()
                    .padding(top = 64.dp),
            )
        },
        modifier = modifier.fillMaxSize(),
    ) {
    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .statusBarsPadding()
            .navigationBarsPadding(),
        contentPadding = PaddingValues(top = 74.dp, bottom = 108.dp, start = 16.dp, end = 16.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        if (isJbl) {
            item {
                ExpressivePillSection {
                    ExpressivePillItem(position = 0, totalCount = 1) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Text("Smart Audio & Video", style = MaterialTheme.typography.titleMedium)
                            ExpressiveTagChip("P3 0x81")
                        }
                        Spacer(Modifier.height(4.dp))
                        Text(
                            "Balance higher AAC bitrate against 90 ms low-latency video sync",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                        Spacer(Modifier.height(14.dp))
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(4.dp),
                        ) {
                            JblSmartAudioMode.entries.forEachIndexed { idx, mode ->
                                ExpressiveMorphToggle(
                                    selected = state.jblSmartAudioMode == mode,
                                    onClick = { onSelectJblSmartAudio(mode) },
                                    label = mode.label,
                                    connectedIndex = idx,
                                    connectedCount = JblSmartAudioMode.entries.size,
                                    modifier = Modifier.weight(1f),
                                )
                            }
                        }
                        Spacer(Modifier.height(10.dp))
                        val detailFade = MaterialTheme.motionScheme.fastEffectsSpec<Float>()
                        AnimatedContent(
                            targetState = state.jblSmartAudioMode.detail,
                            transitionSpec = { fadeIn(detailFade) togetherWith fadeOut(detailFade) },
                            label = "smart_audio_detail",
                        ) { detail ->
                            Surface(
                                shape = CircleShape,
                                color = MaterialTheme.colorScheme.surfaceContainerHigh,
                            ) {
                                Text(
                                    text = "Active profile · $detail",
                                    style = MaterialTheme.typography.labelMedium,
                                    color = MaterialTheme.colorScheme.primary,
                                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 5.dp),
                                )
                            }
                        }
                    }
                }
            }

            item {
                ExpressivePillSection {
                    ExpressivePillItem(
                        position = 0,
                        totalCount = 2,
                        onClick = { onToggleJblVoicePrompts(!state.jblVoicePromptsEnabled) },
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween,
                        ) {
                            Column(modifier = Modifier.weight(1f).padding(end = 12.dp)) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                                ) {
                                    Text("Spoken Voice Prompts", style = MaterialTheme.typography.titleMedium)
                                    ExpressiveTagChip("P3 0x93")
                                }
                                Spacer(Modifier.height(2.dp))
                                Text(
                                    "Spoken alerts instead of simple tones",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                            ExpressiveSwitch(
                                checked = state.jblVoicePromptsEnabled,
                                onCheckedChange = onToggleJblVoicePrompts,
                            )
                        }
                    }

                    ExpressivePillItem(position = 1, totalCount = 2) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Text("Auto Power Off", style = MaterialTheme.typography.titleMedium)
                            ExpressiveTagChip("P3 0x33")
                        }
                        Spacer(Modifier.height(4.dp))
                        Text(
                            "Preserve 57h battery automatically when idle",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                        Spacer(Modifier.height(14.dp))
                        val presets = listOf(0 to "Off", 30 to "30m", 60 to "1h", 120 to "2h")
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(4.dp),
                        ) {
                            presets.forEachIndexed { idx, (mins, label) ->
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
                                    connectedIndex = idx,
                                    connectedCount = presets.size,
                                    modifier = Modifier.weight(1f),
                                )
                            }
                        }
                    }
                }
            }

            item {
                ExpressivePillSection {
                    ExpressivePillItem(
                        position = 0,
                        totalCount = 1,
                        onClick = { onSetJblLrBalance(!state.jblLrBalanceEnabled, state.jblLrBalanceLevel) },
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween,
                        ) {
                            Column(modifier = Modifier.weight(1f).padding(end = 12.dp)) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                                ) {
                                    Text("Left / Right Balance", style = MaterialTheme.typography.titleMedium)
                                    ExpressiveTagChip("P3 0xA8")
                                }
                                Spacer(Modifier.height(2.dp))
                                Text(
                                    "Shift stereo balance toward left or right earcup",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                            ExpressiveSwitch(
                                checked = state.jblLrBalanceEnabled,
                                onCheckedChange = { onSetJblLrBalance(it, state.jblLrBalanceLevel) },
                            )
                        }

                        Spacer(Modifier.height(10.dp))
                        val centered = state.jblLrBalanceLevel - 100
                        val balanceLabel = when {
                            centered < 0 -> "L ${-centered}"
                            centered > 0 -> "R +$centered"
                            else -> "Center (0)"
                        }
                        Slider(
                            value = state.jblLrBalanceLevel.toFloat(),
                            onValueChange = { raw ->
                                val next = raw.toInt().coerceIn(0, 200)
                                if (next == 100 && state.jblLrBalanceLevel != 100) {
                                    haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                }
                                onSetJblLrBalance(true, next)
                            },
                            valueRange = 0f..200f,
                            enabled = state.jblLrBalanceEnabled,
                        )
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Text("L", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            Surface(
                                shape = CircleShape,
                                color = MaterialTheme.colorScheme.primaryContainer,
                            ) {
                                Text(
                                    text = balanceLabel,
                                    style = MaterialTheme.typography.labelMedium,
                                    fontWeight = FontWeight.Bold,
                                    color = MaterialTheme.colorScheme.onPrimaryContainer,
                                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 4.dp),
                                )
                            }
                            Text("R", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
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
                val cfg = state.ancCycleConfig
                val orderedModes = cfg.order.orderedModes
                val activeModes = cfg.activeCycleModes()
                val detailFade = MaterialTheme.motionScheme.fastEffectsSpec<Float>()

                ExpressivePillSection {
                    ExpressivePillItem(
                        position = 0,
                        totalCount = if (cfg.enabled) 2 else 1,
                        onClick = { onUpdateAncCycleConfig(cfg.copy(enabled = !cfg.enabled)) },
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween,
                        ) {
                            Column(modifier = Modifier.weight(1f).padding(end = 12.dp)) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                                ) {
                                    Text("Mode Switch Cycle", style = MaterialTheme.typography.titleMedium)
                                    ExpressiveTagChip("GAIA 0x2A")
                                }
                                Spacer(Modifier.height(2.dp))
                                Text(
                                    "Enable/disable modes & set long-press switching hierarchy",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                            ExpressiveSwitch(
                                checked = cfg.enabled,
                                onCheckedChange = { onUpdateAncCycleConfig(cfg.copy(enabled = it)) },
                            )
                        }
                    }

                    AnimatedVisibility(
                        visible = cfg.enabled,
                        enter = expandVertically(MaterialTheme.motionScheme.defaultSpatialSpec()) +
                            fadeIn(MaterialTheme.motionScheme.fastEffectsSpec()),
                        exit = shrinkVertically(MaterialTheme.motionScheme.defaultSpatialSpec()) +
                            fadeOut(MaterialTheme.motionScheme.fastEffectsSpec()),
                    ) {
                        ExpressivePillItem(position = 1, totalCount = 2) {
                            AnimatedContent(
                                targetState = if (activeModes.size >= 2) {
                                    "Cycle · " + activeModes.joinToString(" → ") { it.label }
                                } else {
                                    "Enable at least 2 modes to cycle"
                                },
                                transitionSpec = { fadeIn(detailFade) togetherWith fadeOut(detailFade) },
                                label = "anc_cycle_preview",
                            ) { previewText ->
                                Surface(
                                    shape = CircleShape,
                                    color = if (activeModes.size >= 2) {
                                        MaterialTheme.colorScheme.primaryContainer
                                    } else {
                                        MaterialTheme.colorScheme.errorContainer
                                    },
                                ) {
                                    Text(
                                        text = previewText,
                                        style = MaterialTheme.typography.labelMedium,
                                        fontWeight = FontWeight.SemiBold,
                                        color = if (activeModes.size >= 2) {
                                            MaterialTheme.colorScheme.onPrimaryContainer
                                        } else {
                                            MaterialTheme.colorScheme.onErrorContainer
                                        },
                                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 5.dp),
                                    )
                                }
                            }

                            Spacer(Modifier.height(12.dp))

                            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                orderedModes.forEachIndexed { idx, mode ->
                                    val included = cfg.isModeIncluded(mode)
                                    val modeIcon = when (mode) {
                                        AncMode.ANC -> Icons.Rounded.NoiseAware
                                        AncMode.OFF -> Icons.Rounded.NoiseControlOff
                                        AncMode.TRANSPARENCY -> Icons.Rounded.Hearing
                                    }
                                    Surface(
                                        shape = RoundedCornerShape(18.dp),
                                        color = if (included) {
                                            MaterialTheme.colorScheme.surfaceContainerHigh
                                        } else {
                                            MaterialTheme.colorScheme.surfaceContainerLowest
                                        },
                                        modifier = Modifier.fillMaxWidth(),
                                    ) {
                                        Row(
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .padding(horizontal = 12.dp, vertical = 8.dp),
                                            verticalAlignment = Alignment.CenterVertically,
                                        ) {
                                            Surface(
                                                shape = CircleShape,
                                                color = if (included) {
                                                    MaterialTheme.colorScheme.primary
                                                } else {
                                                    MaterialTheme.colorScheme.surfaceContainerHighest
                                                },
                                                modifier = Modifier.size(26.dp),
                                            ) {
                                                Box(contentAlignment = Alignment.Center) {
                                                    Text(
                                                        text = "${idx + 1}",
                                                        style = MaterialTheme.typography.labelMedium,
                                                        fontWeight = FontWeight.Bold,
                                                        color = if (included) {
                                                            MaterialTheme.colorScheme.onPrimary
                                                        } else {
                                                            MaterialTheme.colorScheme.onSurfaceVariant
                                                        },
                                                    )
                                                }
                                            }
                                            Spacer(Modifier.width(10.dp))
                                            Icon(
                                                imageVector = modeIcon,
                                                contentDescription = null,
                                                tint = if (included) {
                                                    MaterialTheme.colorScheme.primary
                                                } else {
                                                    MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.55f)
                                                },
                                                modifier = Modifier.size(20.dp),
                                            )
                                            Spacer(Modifier.width(8.dp))
                                            Text(
                                                text = if (mode == AncMode.OFF) "Normal (Off)" else mode.label,
                                                style = MaterialTheme.typography.titleSmall,
                                                fontWeight = if (included) FontWeight.SemiBold else FontWeight.Normal,
                                                color = if (included) {
                                                    MaterialTheme.colorScheme.onSurface
                                                } else {
                                                    MaterialTheme.colorScheme.onSurfaceVariant
                                                },
                                                modifier = Modifier.weight(1f),
                                            )
                                            IconButton(
                                                onClick = {
                                                    if (idx > 0) {
                                                        haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                                        val swapped = orderedModes.toMutableList().apply {
                                                            val tmp = this[idx - 1]
                                                            this[idx - 1] = this[idx]
                                                            this[idx] = tmp
                                                        }
                                                        val newOrder = AncCycleOrder.fromOrderedModes(swapped)
                                                        onUpdateAncCycleConfig(cfg.copy(orderCode = newOrder.wireCode))
                                                    }
                                                },
                                                enabled = idx > 0,
                                                modifier = Modifier.size(34.dp),
                                            ) {
                                                Icon(
                                                    imageVector = Icons.Rounded.KeyboardArrowUp,
                                                    contentDescription = "Move up",
                                                    modifier = Modifier.size(20.dp),
                                                )
                                            }
                                            IconButton(
                                                onClick = {
                                                    if (idx < orderedModes.lastIndex) {
                                                        haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                                        val swapped = orderedModes.toMutableList().apply {
                                                            val tmp = this[idx + 1]
                                                            this[idx + 1] = this[idx]
                                                            this[idx] = tmp
                                                        }
                                                        val newOrder = AncCycleOrder.fromOrderedModes(swapped)
                                                        onUpdateAncCycleConfig(cfg.copy(orderCode = newOrder.wireCode))
                                                    }
                                                },
                                                enabled = idx < orderedModes.lastIndex,
                                                modifier = Modifier.size(34.dp),
                                            ) {
                                                Icon(
                                                    imageVector = Icons.Rounded.KeyboardArrowDown,
                                                    contentDescription = "Move down",
                                                    modifier = Modifier.size(20.dp),
                                                )
                                            }
                                            Spacer(Modifier.width(4.dp))
                                            ExpressiveSwitch(
                                                checked = included,
                                                onCheckedChange = { checked ->
                                                    val next = cfg.withModeIncluded(mode, checked)
                                                    if (next.activeCycleModes().isNotEmpty()) {
                                                        onUpdateAncCycleConfig(next)
                                                    }
                                                },
                                            )
                                        }
                                    }
                                }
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
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Text("Amplifier Gain", style = MaterialTheme.typography.titleMedium)
                            ExpressiveTagChip("GAIA 0x0F")
                        }
                        Spacer(Modifier.height(4.dp))
                        Text(
                            "Adjust internal DAC output headroom for Space Travel 2",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                        Spacer(Modifier.height(14.dp))
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(4.dp),
                        ) {
                            GainLevel.entries.forEachIndexed { idx, level ->
                                ExpressiveMorphToggle(
                                    selected = state.gainLevel == level,
                                    onClick = { onSelectGain(level) },
                                    label = level.label,
                                    connectedIndex = idx,
                                    connectedCount = GainLevel.entries.size,
                                    modifier = Modifier.weight(1f),
                                )
                            }
                        }
                    }
                }
            }

            item {
                ExpressivePillSection {
                    ExpressivePillItem(
                        position = 0,
                        totalCount = 2,
                        onClick = { onToggleGameMode(!state.gameModeEnabled) },
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween,
                        ) {
                            Column(modifier = Modifier.weight(1f).padding(end = 12.dp)) {
                                Text("Low-Latency Game Mode", style = MaterialTheme.typography.titleMedium)
                                Spacer(Modifier.height(2.dp))
                                Text(
                                    "Quad-tap earbuds on hardware (no GAIA wire opcode)",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                            ExpressiveSwitch(
                                checked = state.gameModeEnabled,
                                onCheckedChange = onToggleGameMode,
                            )
                        }
                    }

                    ExpressivePillItem(
                        position = 1,
                        totalCount = 2,
                        onClick = { onToggleDualDevice(!state.dualDeviceEnabled) },
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween,
                        ) {
                            Column(modifier = Modifier.weight(1f).padding(end = 12.dp)) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                                ) {
                                    Text("Dual-Device Multipoint", style = MaterialTheme.typography.titleMedium)
                                    ExpressiveTagChip("GAIA 0x14")
                                }
                                Spacer(Modifier.height(2.dp))
                                Text(
                                    "Stay connected to two Bluetooth audio sources simultaneously",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                            ExpressiveSwitch(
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
                            • Single tap (L/R): Play / Pause / Answer call
                            • Double tap (L/R): Previous / Next track
                            • Hold 1s (L/R): ${if (state.ancCycleConfig.enabled) "Cycle " + state.ancCycleConfig.activeCycleModes().joinToString(" → ") { it.label }.ifEmpty { "None" } else "Mode switch disabled"}
                            • Quadruple tap (L/R): Toggle Low-Latency Game Mode
                            """.trimIndent(),
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
            }
        }

        // Zero-idle-overhead Find My Earbuds / Headphones stereo locator chirp
        item {
            var selectedChannel by remember(finderChannel) { mutableStateOf(finderChannel) }
            ExpressivePillSection {
                ExpressivePillItem(position = 0, totalCount = 1) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(
                                imageVector = Icons.Rounded.NotificationsActive,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.primary,
                            )
                            Spacer(Modifier.width(8.dp))
                            Text(
                                text = if (isJbl) "Find My Headphones" else "Find My Earbuds",
                                style = MaterialTheme.typography.titleMedium,
                            )
                        }
                        ExpressiveTagChip("Audio")
                    }
                    Spacer(Modifier.height(4.dp))
                    Text(
                        text = if (isJbl) {
                            "Plays a gentle escalating chirp through your connected headphones"
                        } else {
                            "Ring Left, Right, or Both earbuds with an escalating locator chirp"
                        },
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    if (!isJbl) {
                        Spacer(Modifier.height(12.dp))
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(4.dp),
                        ) {
                            FinderChannel.entries.forEachIndexed { idx, ch ->
                                ExpressiveMorphToggle(
                                    selected = selectedChannel == ch,
                                    onClick = {
                                        selectedChannel = ch
                                        if (isRinging) onStartRinging(ch)
                                    },
                                    label = ch.label,
                                    connectedIndex = idx,
                                    connectedCount = FinderChannel.entries.size,
                                    modifier = Modifier.weight(1f),
                                )
                            }
                        }
                    }
                    Spacer(Modifier.height(12.dp))
                    ExpressiveActionButton(
                        onClick = {
                            if (isRinging) {
                                onStopRinging()
                            } else {
                                onStartRinging(if (isJbl) FinderChannel.BOTH else selectedChannel)
                            }
                        },
                        style = if (isRinging) ExpressiveButtonStyle.TONAL else ExpressiveButtonStyle.PRIMARY,
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Icon(
                            imageVector = if (isRinging) Icons.Rounded.Stop else Icons.Rounded.NotificationsActive,
                            contentDescription = null,
                            modifier = Modifier.size(18.dp),
                        )
                        Spacer(Modifier.width(8.dp))
                        Text(
                            text = if (isRinging) {
                                "Stop Ringing"
                            } else if (isJbl) {
                                "Ring Headphones"
                            } else {
                                when (selectedChannel) {
                                    FinderChannel.LEFT -> "Ring Left Earbud"
                                    FinderChannel.RIGHT -> "Ring Right Earbud"
                                    FinderChannel.BOTH -> "Ring Both Earbuds"
                                }
                            },
                            style = MaterialTheme.typography.labelLarge,
                        )
                    }
                }
            }
        }
    }
}
}
