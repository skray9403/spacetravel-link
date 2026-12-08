package com.skray9403.spacetravellink.ui.screens

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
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
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Bluetooth
import androidx.compose.material.icons.rounded.BluetoothConnected
import androidx.compose.material.icons.rounded.BluetoothDisabled
import androidx.compose.material.icons.rounded.Earbuds
import androidx.compose.material.icons.rounded.GraphicEq
import androidx.compose.material.icons.rounded.Headphones
import androidx.compose.material.icons.rounded.Hearing
import androidx.compose.material.icons.rounded.NoiseAware
import androidx.compose.material.icons.rounded.NoiseControlOff
import androidx.compose.material.icons.rounded.RecordVoiceOver
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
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
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import com.skray9403.spacetravellink.R
import com.skray9403.spacetravellink.protocol.AncMode
import com.skray9403.spacetravellink.protocol.ConnectionStatus
import com.skray9403.spacetravellink.protocol.DeviceProfile
import com.skray9403.spacetravellink.protocol.DeviceUiState
import com.skray9403.spacetravellink.protocol.PairedBluetoothDevice
import com.skray9403.spacetravellink.ui.components.ExpressiveActionButton
import com.skray9403.spacetravellink.ui.components.ExpressiveBatteryGauge
import com.skray9403.spacetravellink.ui.components.ExpressiveButtonStyle
import com.skray9403.spacetravellink.ui.components.ExpressiveMorphToggle
import com.skray9403.spacetravellink.ui.components.ExpressivePillItem
import com.skray9403.spacetravellink.ui.components.ExpressivePillSection
import com.skray9403.spacetravellink.ui.components.ExpressiveTagChip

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
    val isConnected = state.connectionStatus == ConnectionStatus.CONNECTED
    val isConnecting = state.connectionStatus == ConnectionStatus.CONNECTING
    val isLiveOrDemo = isConnected || state.connectionStatus == ConnectionStatus.DEMO

    val spatialFloat = MaterialTheme.motionScheme.defaultSpatialSpec<Float>()
    val spatialOffset = MaterialTheme.motionScheme.defaultSpatialSpec<IntOffset>()
    val effectsFloat = MaterialTheme.motionScheme.fastEffectsSpec<Float>()

    val floatAnim = rememberInfiniteTransition(label = "hero_float")
    val heroFloatY by floatAnim.animateFloat(
        initialValue = -3.5f,
        targetValue = 3.5f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 2800),
            repeatMode = RepeatMode.Reverse,
        ),
        label = "hero_float_y",
    )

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
            // 1st-Party Google Open-Air Studio Product Hero Showcase
            item {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(top = 4.dp, bottom = 6.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                ) {
                    AnimatedContent(
                        targetState = state.activeProfile,
                        transitionSpec = {
                            (fadeIn(effectsFloat) +
                                scaleIn(initialScale = 0.92f, animationSpec = spatialFloat) +
                                slideInVertically(spatialOffset) { it / 12 }) togetherWith
                                (fadeOut(effectsFloat) +
                                    scaleOut(targetScale = 0.92f, animationSpec = spatialFloat) +
                                    slideOutVertically(spatialOffset) { -it / 12 })
                        },
                        label = "hero_product_showcase",
                    ) { profile ->
                        val profileIsJbl = profile == DeviceProfile.JBL_TUNE_520BT
                        Column(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalAlignment = Alignment.CenterHorizontally,
                        ) {
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(216.dp),
                                contentAlignment = Alignment.Center,
                            ) {
                                Image(
                                    painter = painterResource(
                                        if (profileIsJbl) R.drawable.hero_jbl_520bt else R.drawable.hero_st2_real,
                                    ),
                                    contentDescription = if (profileIsJbl) {
                                        "JBL Tune 520BT wireless on-ear headphones"
                                    } else {
                                        "MOONDROP Space Travel 2 earbuds and charging case"
                                    },
                                    contentScale = ContentScale.Fit,
                                    modifier = Modifier
                                        .fillMaxWidth(0.84f)
                                        .height(if (profileIsJbl) 208.dp else 196.dp)
                                        .graphicsLayer {
                                            translationY = if (isLiveOrDemo) heroFloatY else 0f
                                            alpha = if (isLiveOrDemo || isConnecting) 1f else 0.78f
                                        },
                                )
                            }

                            Spacer(Modifier.height(8.dp))

                            Text(
                                text = profile.displayName,
                                style = MaterialTheme.typography.headlineMedium.copy(fontWeight = FontWeight.SemiBold),
                                color = MaterialTheme.colorScheme.onSurface,
                                textAlign = TextAlign.Center,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.fillMaxWidth().padding(horizontal = 8.dp),
                            )
                        }
                    }

                    Spacer(Modifier.height(8.dp))

                    val statusBg by animateColorAsState(
                        targetValue = when (state.connectionStatus) {
                            ConnectionStatus.CONNECTED -> MaterialTheme.colorScheme.secondaryContainer
                            ConnectionStatus.DEMO -> MaterialTheme.colorScheme.tertiaryContainer
                            ConnectionStatus.CONNECTING -> MaterialTheme.colorScheme.primaryContainer
                            ConnectionStatus.DISCONNECTED -> MaterialTheme.colorScheme.surfaceContainerHigh
                        },
                        animationSpec = MaterialTheme.motionScheme.fastEffectsSpec(),
                        label = "status_pill_bg",
                    )
                    val statusFg by animateColorAsState(
                        targetValue = when (state.connectionStatus) {
                            ConnectionStatus.CONNECTED -> MaterialTheme.colorScheme.onSecondaryContainer
                            ConnectionStatus.DEMO -> MaterialTheme.colorScheme.onTertiaryContainer
                            ConnectionStatus.CONNECTING -> MaterialTheme.colorScheme.onPrimaryContainer
                            ConnectionStatus.DISCONNECTED -> MaterialTheme.colorScheme.onSurfaceVariant
                        },
                        animationSpec = MaterialTheme.motionScheme.fastEffectsSpec(),
                        label = "status_pill_fg",
                    )

                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        Surface(
                            shape = CircleShape,
                            color = statusBg,
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 14.dp, vertical = 6.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp),
                            ) {
                                if (isConnecting) {
                                    CircularProgressIndicator(
                                        modifier = Modifier.size(13.dp),
                                        strokeWidth = 2.dp,
                                        color = statusFg,
                                    )
                                }
                                Text(
                                    text = state.statusMessage
                                        ?: when (state.connectionStatus) {
                                            ConnectionStatus.CONNECTED -> "Connected"
                                            ConnectionStatus.CONNECTING -> "Connecting…"
                                            ConnectionStatus.DEMO -> "Demo Mode"
                                            ConnectionStatus.DISCONNECTED -> "Not connected"
                                        },
                                    style = MaterialTheme.typography.labelMedium,
                                    color = statusFg,
                                )
                            }
                        }

                        if (isConnected) {
                            Surface(
                                onClick = onDisconnect,
                                shape = CircleShape,
                                color = MaterialTheme.colorScheme.surfaceContainerHigh,
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(5.dp),
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.BluetoothDisabled,
                                        contentDescription = "Disconnect",
                                        modifier = Modifier.size(14.dp),
                                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                    )
                                    Text(
                                        text = "Disconnect",
                                        style = MaterialTheme.typography.labelMedium,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    )
                                }
                            }
                        }
                    }

                    if (!isConnected) {
                        Spacer(Modifier.height(14.dp))
                        ExpressiveActionButton(
                            onClick = { showPicker = true },
                            style = ExpressiveButtonStyle.PRIMARY,
                            enabled = !isConnecting,
                            modifier = Modifier.widthIn(min = 196.dp),
                        ) {
                            if (isConnecting) {
                                CircularProgressIndicator(
                                    modifier = Modifier.size(18.dp),
                                    strokeWidth = 2.dp,
                                    color = MaterialTheme.colorScheme.onPrimary,
                                )
                            } else {
                                Icon(Icons.Rounded.Bluetooth, contentDescription = null, modifier = Modifier.size(18.dp))
                            }
                            Spacer(Modifier.width(8.dp))
                            Text(
                                if (isConnecting) "Connecting…" else if (isJbl) "Connect JBL" else "Connect Earbuds",
                                style = MaterialTheme.typography.labelLarge,
                            )
                        }
                    }
                }
            }

            // Expressive Animated Battery Gauges
            item {
                AnimatedContent(
                    targetState = isJbl,
                    transitionSpec = {
                        (fadeIn(effectsFloat) + scaleIn(initialScale = 0.96f, animationSpec = spatialFloat)) togetherWith
                            (fadeOut(effectsFloat) + scaleOut(targetScale = 0.96f, animationSpec = spatialFloat))
                    },
                    label = "battery_layout",
                ) { jbl ->
                    if (jbl) {
                        ExpressiveBatteryGauge(
                            label = "Headset Battery",
                            subtitle = "57h rated · Bluetooth 5.3",
                            percent = state.battery.headsetPercent,
                            icon = Icons.Rounded.Headphones,
                            modifier = Modifier.fillMaxWidth(),
                        )
                    } else {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                        ) {
                            ExpressiveBatteryGauge("Left", state.battery.leftPercent, Modifier.weight(1f), icon = Icons.Rounded.Earbuds)
                            ExpressiveBatteryGauge("Right", state.battery.rightPercent, Modifier.weight(1f), icon = Icons.Rounded.Earbuds)
                        }
                    }
                }
            }

            // Primary Acoustic Control: VoiceAware (JBL) OR Noise Control (Space Travel 2)
            item {
                ExpressivePillSection {
                    ExpressivePillItem(position = 0, totalCount = 1) {
                        if (isJbl) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Icon(Icons.Rounded.RecordVoiceOver, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                                    Spacer(Modifier.width(8.dp))
                                    Text("VoiceAware Sidetone", style = MaterialTheme.typography.titleMedium)
                                }
                                ExpressiveTagChip("P3 0x98")
                            }
                            Spacer(Modifier.height(4.dp))
                            Text(
                                "Hear your own voice naturally during calls",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                            Spacer(Modifier.height(14.dp))
                            val levels = listOf(0 to "Off", 1 to "Low", 3 to "Mid", 5 to "High")
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(4.dp),
                            ) {
                                levels.forEachIndexed { idx, (lvl, label) ->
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
                                        connectedIndex = idx,
                                        connectedCount = levels.size,
                                        modifier = Modifier.weight(1f),
                                    )
                                }
                            }
                        } else {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Text("Noise Control", style = MaterialTheme.typography.titleMedium)
                                ExpressiveTagChip("GAIA 0x08")
                            }
                            Spacer(Modifier.height(4.dp))
                            Text(
                                "Wide-band Active Noise Cancellation & Transparency",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                            Spacer(Modifier.height(14.dp))
                            val modes = listOf(
                                Triple(AncMode.OFF, "Off", Icons.Rounded.NoiseControlOff),
                                Triple(AncMode.ANC, "ANC", Icons.Rounded.NoiseAware),
                                Triple(AncMode.TRANSPARENCY, "Transparency", Icons.Rounded.Hearing),
                            )
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(4.dp),
                            ) {
                                modes.forEachIndexed { idx, (mode, label, icon) ->
                                    ExpressiveMorphToggle(
                                        selected = state.ancMode == mode,
                                        onClick = { onSelectAnc(mode) },
                                        label = label,
                                        icon = icon,
                                        connectedIndex = idx,
                                        connectedCount = modes.size,
                                        modifier = Modifier.weight(1f),
                                    )
                                }
                            }
                        }
                    }
                }
            }

            // Sound Presets with spring-reactive checkmarks
            item {
                ExpressivePillSection {
                    ExpressivePillItem(position = 0, totalCount = 1) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Icon(Icons.Rounded.GraphicEq, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                                Spacer(Modifier.width(8.dp))
                                Text(
                                    if (isJbl) "JBL Pure Bass Presets" else "Sound Presets",
                                    style = MaterialTheme.typography.titleMedium,
                                )
                            }
                            ExpressiveTagChip(if (isJbl) "P3 0x40" else "EQ")
                        }
                        Spacer(Modifier.height(14.dp))
                        FlowRow(
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            state.presets.forEach { preset ->
                                ExpressiveMorphToggle(
                                    selected = state.activePresetId == preset.id,
                                    onClick = { onSelectPreset(preset.id) },
                                    label = preset.name,
                                    showSelectedCheck = true,
                                )
                            }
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
                    .padding(horizontal = 20.dp, vertical = 8.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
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
                        devices.forEachIndexed { idx, dev ->
                            val isRecognized = dev.name.contains("space travel", ignoreCase = true) ||
                                dev.name.contains("moondrop", ignoreCase = true) ||
                                dev.name.contains("jbl", ignoreCase = true) ||
                                dev.name.contains("520bt", ignoreCase = true)
                            ExpressivePillItem(
                                position = idx,
                                totalCount = devices.size,
                                containerColor = if (isRecognized) {
                                    MaterialTheme.colorScheme.primaryContainer
                                } else {
                                    MaterialTheme.colorScheme.surfaceContainerHigh
                                },
                                onClick = {
                                    showPicker = false
                                    onConnect(dev)
                                },
                            ) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                ) {
                                    Column {
                                        Text(
                                            dev.name,
                                            style = MaterialTheme.typography.titleMedium,
                                            fontWeight = if (isRecognized) FontWeight.Bold else FontWeight.Medium,
                                        )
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
