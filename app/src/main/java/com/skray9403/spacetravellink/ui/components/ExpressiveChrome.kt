package com.skray9403.spacetravellink.ui.components

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.animateContentSize
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.animateIntAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandHorizontally
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.shrinkHorizontally
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.wrapContentWidth
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.BluetoothConnected
import androidx.compose.material.icons.rounded.BluetoothDisabled
import androidx.compose.material.icons.rounded.BluetoothSearching
import androidx.compose.material.icons.rounded.BugReport
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Earbuds
import androidx.compose.material.icons.rounded.Equalizer
import androidx.compose.material.icons.rounded.Headphones
import androidx.compose.material.icons.rounded.KeyboardArrowDown
import androidx.compose.material.icons.rounded.Science
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import com.skray9403.spacetravellink.protocol.ConnectionStatus
import com.skray9403.spacetravellink.protocol.DeviceProfile
import com.skray9403.spacetravellink.protocol.PairedBluetoothDevice
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.min
import kotlin.math.sin

enum class RootTab(val label: String, val icon: ImageVector) {
    DEVICE("Device", Icons.Rounded.Headphones),
    PEQ("PEQ", Icons.Rounded.Equalizer),
    CONTROLS("Controls", Icons.Rounded.Tune),
}

/**
 * 100% Solid Material 3 Expressive Top Chrome:
 * - Top-left pill: Active device badge + dropdown selector when switching between connected/paired headphones
 * - Top-right pill: Protocol Lab launcher (replaces refresh button now handled by Pull-to-Refresh)
 */
@Composable
fun FloatingPillTopChrome(
    status: ConnectionStatus,
    activeProfile: DeviceProfile,
    deviceName: String,
    deviceAddress: String,
    connectedDevices: List<PairedBluetoothDevice>,
    isLabOpen: Boolean,
    onSelectDevice: (PairedBluetoothDevice) -> Unit,
    onSelectProfile: (DeviceProfile) -> Unit,
    onEnableDemo: () -> Unit,
    onOpenLab: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val haptics = LocalHapticFeedback.current
    val bg = MaterialTheme.colorScheme.surface
    val isConnected = status == ConnectionStatus.CONNECTED || status == ConnectionStatus.DEMO
    val isConnecting = status == ConnectionStatus.CONNECTING
    var dropdownExpanded by remember { mutableStateOf(false) }

    val hasMultipleConnected = connectedDevices.size > 1
    val dotColor by animateColorAsState(
        targetValue = when (status) {
            ConnectionStatus.CONNECTED -> MaterialTheme.colorScheme.primary
            ConnectionStatus.DEMO -> MaterialTheme.colorScheme.tertiary
            ConnectionStatus.CONNECTING -> MaterialTheme.colorScheme.secondary
            ConnectionStatus.DISCONNECTED -> MaterialTheme.colorScheme.outline
        },
        animationSpec = MaterialTheme.motionScheme.fastEffectsSpec(),
        label = "status_dot_color",
    )

    val chevronRot by animateFloatAsState(
        targetValue = if (dropdownExpanded) 180f else 0f,
        animationSpec = MaterialTheme.motionScheme.fastSpatialSpec(),
        label = "chevron_rot",
    )

    val pillInteraction = remember { MutableInteractionSource() }
    val pillPressed by pillInteraction.collectIsPressedAsState()
    val pillScale by animateFloatAsState(
        targetValue = if (pillPressed) 0.95f else 1f,
        animationSpec = MaterialTheme.motionScheme.fastSpatialSpec(),
        label = "top_pill_scale",
    )

    val labInteraction = remember { MutableInteractionSource() }
    val labPressed by labInteraction.collectIsPressedAsState()
    val labScale by animateFloatAsState(
        targetValue = if (labPressed) 0.90f else 1f,
        animationSpec = MaterialTheme.motionScheme.fastSpatialSpec(),
        label = "lab_btn_scale",
    )
    val labRadius by animateDpAsState(
        targetValue = if (labPressed) 14.dp else 22.dp,
        animationSpec = MaterialTheme.motionScheme.fastSpatialSpec(),
        label = "lab_btn_radius",
    )

    Box(
        modifier = modifier
            .fillMaxWidth()
            .background(
                Brush.verticalGradient(
                    0f to bg,
                    0.75f to bg.copy(alpha = 0.85f),
                    1f to Color.Transparent,
                ),
            )
            .statusBarsPadding()
            .padding(horizontal = 16.dp, vertical = 10.dp),
    ) {
        AnimatedVisibility(
            visible = !isLabOpen,
            enter = fadeIn(MaterialTheme.motionScheme.fastEffectsSpec()) + scaleIn(
                initialScale = 0.94f,
                animationSpec = MaterialTheme.motionScheme.fastSpatialSpec(),
            ),
            exit = fadeOut(MaterialTheme.motionScheme.fastEffectsSpec()) + scaleOut(
                targetScale = 0.94f,
                animationSpec = MaterialTheme.motionScheme.fastSpatialSpec(),
            ),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Box {
                    Surface(
                        onClick = {
                            haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                            dropdownExpanded = true
                        },
                        interactionSource = pillInteraction,
                        shape = CircleShape,
                        color = MaterialTheme.colorScheme.surfaceContainerHigh,
                        modifier = Modifier
                            .height(44.dp)
                            .graphicsLayer {
                                scaleX = pillScale
                                scaleY = pillScale
                            }
                            .animateContentSize(MaterialTheme.motionScheme.fastSpatialSpec()),
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 14.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(9.dp)
                                    .clip(CircleShape)
                                    .background(dotColor),
                            )
                            AnimatedContent(
                                targetState = deviceName,
                                transitionSpec = {
                                    fadeIn(tween(160)) togetherWith fadeOut(tween(100))
                                },
                                label = "top_device_name",
                            ) { name ->
                                Text(
                                    text = name,
                                    style = MaterialTheme.typography.labelLarge,
                                    color = MaterialTheme.colorScheme.onSurface,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                            }
                            if (hasMultipleConnected) {
                                Surface(
                                    shape = CircleShape,
                                    color = MaterialTheme.colorScheme.primaryContainer,
                                ) {
                                    Text(
                                        text = "${connectedDevices.size}",
                                        style = MaterialTheme.typography.labelSmall,
                                        fontWeight = FontWeight.Bold,
                                        color = MaterialTheme.colorScheme.onPrimaryContainer,
                                        modifier = Modifier.padding(horizontal = 6.dp, vertical = 1.dp),
                                    )
                                }
                            }
                            Icon(
                                imageVector = Icons.Rounded.KeyboardArrowDown,
                                contentDescription = "Switch device",
                                modifier = Modifier
                                    .size(18.dp)
                                    .graphicsLayer { rotationZ = chevronRot },
                                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                    }

                    DropdownMenu(
                        expanded = dropdownExpanded,
                        onDismissRequest = { dropdownExpanded = false },
                        shape = RoundedCornerShape(20.dp),
                        containerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
                    ) {
                        if (connectedDevices.isNotEmpty()) {
                            Text(
                                text = if (connectedDevices.size > 1) "Connected Headphones" else "Connected",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.padding(horizontal = 16.dp, vertical = 6.dp),
                            )
                            connectedDevices.forEach { dev ->
                                val isActive = dev.address == deviceAddress && status == ConnectionStatus.CONNECTED
                                val isJblDev = dev.name.contains("jbl", ignoreCase = true) || dev.name.contains("520bt", ignoreCase = true)
                                DropdownMenuItem(
                                    text = {
                                        Text(
                                            text = dev.name,
                                            fontWeight = if (isActive) FontWeight.Bold else FontWeight.Medium,
                                        )
                                    },
                                    leadingIcon = {
                                        Icon(
                                            imageVector = if (isJblDev) Icons.Rounded.Headphones else Icons.Rounded.Earbuds,
                                            contentDescription = null,
                                            tint = if (isActive) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
                                        )
                                    },
                                    trailingIcon = if (isActive) {
                                        { Icon(Icons.Rounded.Check, contentDescription = null, tint = MaterialTheme.colorScheme.primary) }
                                    } else null,
                                    onClick = {
                                        dropdownExpanded = false
                                        onSelectDevice(dev)
                                    },
                                )
                            }
                            HorizontalDivider(
                                modifier = Modifier.padding(vertical = 4.dp),
                                color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.4f),
                            )
                        }
                        Text(
                            text = "Device Profiles",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.padding(horizontal = 16.dp, vertical = 6.dp),
                        )
                        DeviceProfile.entries.forEach { profile ->
                            val isSelected = profile == activeProfile
                            DropdownMenuItem(
                                text = {
                                    Text(
                                        text = profile.displayName,
                                        fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Normal,
                                    )
                                },
                                leadingIcon = {
                                    Icon(
                                        imageVector = if (profile == DeviceProfile.JBL_TUNE_520BT) Icons.Rounded.Headphones else Icons.Rounded.Earbuds,
                                        contentDescription = null,
                                    )
                                },
                                trailingIcon = if (isSelected) {
                                    { Icon(Icons.Rounded.Check, contentDescription = null, tint = MaterialTheme.colorScheme.primary) }
                                } else null,
                                onClick = {
                                    dropdownExpanded = false
                                    onSelectProfile(profile)
                                },
                            )
                        }
                        HorizontalDivider(
                            modifier = Modifier.padding(vertical = 4.dp),
                            color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.4f),
                        )
                        DropdownMenuItem(
                            text = {
                                Text(
                                    text = "Preview Demo Mode",
                                    fontWeight = if (status == ConnectionStatus.DEMO) FontWeight.Bold else FontWeight.Normal,
                                )
                            },
                            leadingIcon = {
                                Icon(
                                    imageVector = Icons.Rounded.Science,
                                    contentDescription = null,
                                    tint = if (status == ConnectionStatus.DEMO) MaterialTheme.colorScheme.tertiary else MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            },
                            trailingIcon = if (status == ConnectionStatus.DEMO) {
                                { Icon(Icons.Rounded.Check, contentDescription = null, tint = MaterialTheme.colorScheme.tertiary) }
                            } else null,
                            onClick = {
                                dropdownExpanded = false
                                onEnableDemo()
                            },
                        )
                    }
                }

                // Protocol Lab button (in place of Refresh)
                Surface(
                    onClick = {
                        haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                        onOpenLab()
                    },
                    interactionSource = labInteraction,
                    shape = RoundedCornerShape(labRadius),
                    color = MaterialTheme.colorScheme.secondaryContainer,
                    modifier = Modifier
                        .size(44.dp)
                        .graphicsLayer {
                            scaleX = labScale
                            scaleY = labScale
                        },
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(
                            Icons.Rounded.BugReport,
                            contentDescription = "Open Protocol Lab",
                            modifier = Modifier.size(20.dp),
                            tint = MaterialTheme.colorScheme.onSecondaryContainer,
                        )
                    }
                }
            }
        }
    }
}

/**
 * Tight, Symmetrical ADNS-style Material 3 Expressive Floating Dock:
 * - Pure wrapContentWidth() with identical 6.dp padding on all 4 sides (vertical == horizontal)
 * - Unselected items are compact icon-only circles; selected item expands with bouncy spring physics
 * - Morphs cleanly into [Back | Protocol Lab] when Protocol Lab is open
 */
@Composable
fun MorphingBottomDock(
    selectedTab: RootTab,
    isLabOpen: Boolean,
    predictiveBackProgress: Float,
    onSelectTab: (RootTab) -> Unit,
    onBackFromLab: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val haptics = LocalHapticFeedback.current
    val bg = MaterialTheme.colorScheme.surface

    val backInteraction = remember { MutableInteractionSource() }
    val backPressed by backInteraction.collectIsPressedAsState()
    val backScale by animateFloatAsState(
        targetValue = if (backPressed) 0.90f else 1f,
        animationSpec = MaterialTheme.motionScheme.fastSpatialSpec(),
        label = "back_press",
    )

    Box(
        modifier = modifier
            .fillMaxWidth()
            .background(
                Brush.verticalGradient(
                    0f to Color.Transparent,
                    0.48f to bg.copy(alpha = 0.86f),
                    1f to bg,
                ),
            )
            .navigationBarsPadding()
            .padding(bottom = 12.dp, top = 20.dp),
        contentAlignment = Alignment.BottomCenter,
    ) {
        val dockFade = MaterialTheme.motionScheme.fastEffectsSpec<Float>()
        val dockScale = MaterialTheme.motionScheme.fastSpatialSpec<Float>()

        AnimatedContent(
            targetState = isLabOpen,
            transitionSpec = {
                (fadeIn(dockFade) + scaleIn(initialScale = 0.92f, animationSpec = dockScale)) togetherWith
                    (fadeOut(dockFade) + scaleOut(targetScale = 0.92f, animationSpec = dockScale))
            },
            label = "dock_mode",
        ) { labOpen ->
            if (labOpen) {
                Row(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.graphicsLayer {
                        val p = predictiveBackProgress
                        scaleX = 1f - p * 0.06f
                        scaleY = 1f - p * 0.06f
                    },
                ) {
                    Surface(
                        onClick = {
                            haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                            onBackFromLab()
                        },
                        interactionSource = backInteraction,
                        shape = CircleShape,
                        color = MaterialTheme.colorScheme.surfaceContainerHigh,
                        tonalElevation = 3.dp,
                        shadowElevation = 6.dp,
                        modifier = Modifier
                            .size(54.dp)
                            .graphicsLayer {
                                scaleX = backScale
                                scaleY = backScale
                            },
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Icon(
                                Icons.AutoMirrored.Rounded.ArrowBack,
                                contentDescription = "Back",
                                tint = MaterialTheme.colorScheme.onSurface,
                            )
                        }
                    }

                    Surface(
                        shape = CircleShape,
                        color = MaterialTheme.colorScheme.surfaceContainerHigh,
                        tonalElevation = 3.dp,
                        shadowElevation = 6.dp,
                        modifier = Modifier.height(54.dp),
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 22.dp),
                            horizontalArrangement = Arrangement.Center,
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Icon(
                                Icons.Rounded.BugReport,
                                contentDescription = null,
                                modifier = Modifier.size(18.dp),
                                tint = MaterialTheme.colorScheme.primary,
                            )
                            Spacer(Modifier.width(8.dp))
                            Text(
                                text = "Protocol Lab",
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.onSurface,
                            )
                        }
                    }
                }
            } else {
                // Symmetrical, wrap-content ADNS-inspired M3 Expressive floating dock (6.dp equal inset on all 4 sides)
                Surface(
                    shape = CircleShape,
                    color = MaterialTheme.colorScheme.surfaceContainerHigh,
                    tonalElevation = 4.dp,
                    shadowElevation = 8.dp,
                    modifier = Modifier
                        .wrapContentWidth()
                        .height(56.dp),
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxHeight()
                            .padding(6.dp)
                            .animateContentSize(
                                animationSpec = spring(
                                    dampingRatio = 0.80f,
                                    stiffness = Spring.StiffnessMediumLow,
                                ),
                            ),
                        horizontalArrangement = Arrangement.spacedBy(4.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        RootTab.entries.forEach { tab ->
                            val selected = tab == selectedTab
                            val tabInteraction = remember { MutableInteractionSource() }
                            val tabPressed by tabInteraction.collectIsPressedAsState()

                            val activeBg by animateColorAsState(
                                targetValue = if (selected) {
                                    MaterialTheme.colorScheme.primary
                                } else {
                                    Color.Transparent
                                },
                                animationSpec = spring(
                                    dampingRatio = 0.82f,
                                    stiffness = Spring.StiffnessMediumLow,
                                ),
                                label = "adns_tab_bg",
                            )
                            val activeFg by animateColorAsState(
                                targetValue = if (selected) {
                                    MaterialTheme.colorScheme.onPrimary
                                } else {
                                    MaterialTheme.colorScheme.onSurfaceVariant
                                },
                                animationSpec = spring(
                                    dampingRatio = 0.82f,
                                    stiffness = Spring.StiffnessMediumLow,
                                ),
                                label = "adns_tab_fg",
                            )
                            val itemPadH by animateDpAsState(
                                targetValue = if (selected) 16.dp else 13.dp,
                                animationSpec = spring(
                                    dampingRatio = 0.82f,
                                    stiffness = Spring.StiffnessMediumLow,
                                ),
                                label = "adns_tab_pad",
                            )
                            val iconScale by animateFloatAsState(
                                targetValue = if (selected) 1.10f else 1.0f,
                                animationSpec = spring(
                                    dampingRatio = 0.68f,
                                    stiffness = Spring.StiffnessMediumLow,
                                ),
                                label = "adns_icon_bounce",
                            )
                            val pressScale by animateFloatAsState(
                                targetValue = if (tabPressed) 0.92f else 1f,
                                animationSpec = spring(
                                    dampingRatio = 0.78f,
                                    stiffness = Spring.StiffnessHigh,
                                ),
                                label = "adns_press",
                            )

                            Box(
                                modifier = Modifier
                                    .fillMaxHeight()
                                    .graphicsLayer {
                                        scaleX = pressScale
                                        scaleY = pressScale
                                    }
                                    .clip(CircleShape)
                                    .background(activeBg)
                                    .clickable(
                                        interactionSource = tabInteraction,
                                        indication = null,
                                        onClick = {
                                            if (!selected) {
                                                haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                                onSelectTab(tab)
                                            }
                                        },
                                    )
                                    .padding(horizontal = itemPadH),
                                contentAlignment = Alignment.Center,
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.Center,
                                ) {
                                    Icon(
                                        imageVector = tab.icon,
                                        contentDescription = tab.label,
                                        modifier = Modifier
                                            .size(20.dp)
                                            .graphicsLayer {
                                                scaleX = iconScale
                                                scaleY = iconScale
                                            },
                                        tint = activeFg,
                                    )
                                    AnimatedVisibility(
                                        visible = selected,
                                        enter = expandHorizontally(
                                            animationSpec = spring(
                                                dampingRatio = 0.78f,
                                                stiffness = Spring.StiffnessMediumLow,
                                            ),
                                        ) + fadeIn(tween(140)),
                                        exit = shrinkHorizontally(
                                            animationSpec = spring(
                                                dampingRatio = 0.85f,
                                                stiffness = Spring.StiffnessMedium,
                                            ),
                                        ) + fadeOut(tween(90)),
                                    ) {
                                        Row(verticalAlignment = Alignment.CenterVertically) {
                                            Spacer(Modifier.width(6.dp))
                                            Text(
                                                text = tab.label,
                                                style = MaterialTheme.typography.labelLarge,
                                                fontWeight = FontWeight.Bold,
                                                color = activeFg,
                                                maxLines = 1,
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

/**
 * 100% Solid Material 3 Expressive connected shape-morphing toggle button.
 */
@Composable
fun ExpressiveMorphToggle(
    selected: Boolean,
    onClick: () -> Unit,
    label: String,
    modifier: Modifier = Modifier,
    icon: ImageVector? = null,
    showSelectedCheck: Boolean = false,
    connectedIndex: Int = -1,
    connectedCount: Int = 0,
) {
    val haptics = LocalHapticFeedback.current
    val interactionSource = remember { MutableInteractionSource() }
    val pressed by interactionSource.collectIsPressedAsState()

    val isConnected = connectedIndex in 0 until connectedCount && connectedCount > 1
    val isFirst = connectedIndex == 0
    val isLast = connectedIndex == connectedCount - 1

    val restStartR = when {
        selected -> 26.dp
        isConnected && isFirst -> 24.dp
        isConnected -> 8.dp
        else -> 14.dp
    }
    val restEndR = when {
        selected -> 26.dp
        isConnected && isLast -> 24.dp
        isConnected -> 8.dp
        else -> 14.dp
    }

    val startRadius by animateDpAsState(
        targetValue = if (pressed) 10.dp else restStartR,
        animationSpec = MaterialTheme.motionScheme.fastSpatialSpec(),
        label = "morph_start_r",
    )
    val endRadius by animateDpAsState(
        targetValue = if (pressed) 10.dp else restEndR,
        animationSpec = MaterialTheme.motionScheme.fastSpatialSpec(),
        label = "morph_end_r",
    )
    val pressScale by animateFloatAsState(
        targetValue = if (pressed) 0.94f else 1f,
        animationSpec = MaterialTheme.motionScheme.fastSpatialSpec(),
        label = "morph_scale",
    )
    val containerColor by animateColorAsState(
        targetValue = if (selected) {
            MaterialTheme.colorScheme.primary
        } else {
            MaterialTheme.colorScheme.surfaceContainerHigh
        },
        animationSpec = MaterialTheme.motionScheme.fastEffectsSpec(),
        label = "morph_bg",
    )
    val contentColor by animateColorAsState(
        targetValue = if (selected) {
            MaterialTheme.colorScheme.onPrimary
        } else {
            MaterialTheme.colorScheme.onSurface
        },
        animationSpec = MaterialTheme.motionScheme.fastEffectsSpec(),
        label = "morph_fg",
    )

    Surface(
        onClick = {
            haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
            onClick()
        },
        interactionSource = interactionSource,
        shape = RoundedCornerShape(
            topStart = startRadius,
            bottomStart = startRadius,
            topEnd = endRadius,
            bottomEnd = endRadius,
        ),
        color = containerColor,
        modifier = modifier
            .height(48.dp)
            .graphicsLayer {
                scaleX = pressScale
                scaleY = pressScale
            },
    ) {
        val compact = isConnected && connectedCount >= 3 && icon != null
        Row(
            modifier = Modifier.padding(horizontal = if (compact) 6.dp else 12.dp),
            horizontalArrangement = Arrangement.Center,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            if (icon != null) {
                Icon(
                    imageVector = icon,
                    contentDescription = null,
                    modifier = Modifier.size(if (compact) 15.dp else 18.dp),
                    tint = contentColor,
                )
                Spacer(Modifier.width(if (compact) 4.dp else 6.dp))
            } else if (showSelectedCheck) {
                AnimatedVisibility(
                    visible = selected,
                    enter = expandHorizontally(MaterialTheme.motionScheme.fastSpatialSpec()) +
                        fadeIn(MaterialTheme.motionScheme.fastEffectsSpec()),
                    exit = shrinkHorizontally(MaterialTheme.motionScheme.fastSpatialSpec()) +
                        fadeOut(MaterialTheme.motionScheme.fastEffectsSpec()),
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(
                            imageVector = Icons.Rounded.Check,
                            contentDescription = null,
                            modifier = Modifier.size(16.dp),
                            tint = contentColor,
                        )
                        Spacer(Modifier.width(5.dp))
                    }
                }
            }
            Text(
                text = label,
                style = if (compact) MaterialTheme.typography.labelMedium else MaterialTheme.typography.labelLarge,
                fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                color = contentColor,
                maxLines = 1,
                softWrap = false,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}

enum class ExpressiveButtonStyle { PRIMARY, TONAL, OUTLINED }

@Composable
fun ExpressiveActionButton(
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    style: ExpressiveButtonStyle = ExpressiveButtonStyle.PRIMARY,
    enabled: Boolean = true,
    content: @Composable RowScope.() -> Unit,
) {
    val haptics = LocalHapticFeedback.current
    val interactionSource = remember { MutableInteractionSource() }
    val pressed by interactionSource.collectIsPressedAsState()

    val radius by animateDpAsState(
        targetValue = if (pressed) 14.dp else 26.dp,
        animationSpec = MaterialTheme.motionScheme.fastSpatialSpec(),
        label = "btn_radius",
    )
    val scale by animateFloatAsState(
        targetValue = if (pressed) 0.95f else 1f,
        animationSpec = MaterialTheme.motionScheme.fastSpatialSpec(),
        label = "btn_scale",
    )
    val containerColor = when (style) {
        ExpressiveButtonStyle.PRIMARY -> MaterialTheme.colorScheme.primary
        ExpressiveButtonStyle.TONAL -> MaterialTheme.colorScheme.secondaryContainer
        ExpressiveButtonStyle.OUTLINED -> Color.Transparent
    }
    val contentColor = when (style) {
        ExpressiveButtonStyle.PRIMARY -> MaterialTheme.colorScheme.onPrimary
        ExpressiveButtonStyle.TONAL -> MaterialTheme.colorScheme.onSecondaryContainer
        ExpressiveButtonStyle.OUTLINED -> MaterialTheme.colorScheme.primary
    }
    val border = if (style == ExpressiveButtonStyle.OUTLINED) {
        BorderStroke(1.dp, MaterialTheme.colorScheme.outline)
    } else null

    Surface(
        onClick = {
            haptics.performHapticFeedback(HapticFeedbackType.LongPress)
            onClick()
        },
        enabled = enabled,
        interactionSource = interactionSource,
        shape = RoundedCornerShape(radius),
        color = if (enabled) containerColor else containerColor.copy(alpha = 0.45f),
        contentColor = if (enabled) contentColor else contentColor.copy(alpha = 0.55f),
        border = border,
        modifier = modifier
            .height(50.dp)
            .graphicsLayer {
                scaleX = scale
                scaleY = scale
            },
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 18.dp),
            horizontalArrangement = Arrangement.Center,
            verticalAlignment = Alignment.CenterVertically,
            content = content,
        )
    }
}

@Composable
fun ExpressiveSwitch(
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
    modifier: Modifier = Modifier,
) {
    val haptics = LocalHapticFeedback.current
    Switch(
        checked = checked,
        onCheckedChange = {
            haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
            onCheckedChange(it)
        },
        modifier = modifier,
        thumbContent = {
            Icon(
                imageVector = if (checked) Icons.Rounded.Check else Icons.Rounded.Close,
                contentDescription = null,
                modifier = Modifier.size(SwitchDefaults.IconSize),
            )
        },
    )
}

@Composable
fun ExpressiveTagChip(
    text: String,
    modifier: Modifier = Modifier,
) {
    Surface(
        shape = CircleShape,
        color = MaterialTheme.colorScheme.surfaceContainerHighest,
        modifier = modifier,
    ) {
        Text(
            text = text,
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
        )
    }
}

@Composable
fun ExpressiveBatteryGauge(
    label: String,
    percent: Int?,
    modifier: Modifier = Modifier,
    subtitle: String? = null,
    icon: ImageVector? = null,
) {
    val animatedPct by animateIntAsState(
        targetValue = percent ?: 0,
        animationSpec = MaterialTheme.motionScheme.defaultEffectsSpec(),
        label = "bat_num",
    )
    val animatedFill by animateFloatAsState(
        targetValue = ((percent ?: 0) / 100f).coerceIn(0f, 1f),
        animationSpec = MaterialTheme.motionScheme.defaultSpatialSpec(),
        label = "bat_fill",
    )
    val barColor by animateColorAsState(
        targetValue = when {
            percent == null -> MaterialTheme.colorScheme.outlineVariant
            percent <= 20 -> MaterialTheme.colorScheme.error
            else -> MaterialTheme.colorScheme.primary
        },
        animationSpec = MaterialTheme.motionScheme.defaultEffectsSpec(),
        label = "bat_color",
    )
    val trackColor = MaterialTheme.colorScheme.surfaceContainerHighest

    Surface(
        shape = RoundedCornerShape(24.dp),
        color = MaterialTheme.colorScheme.surfaceContainerLow,
        modifier = modifier,
    ) {
        Column(modifier = Modifier.padding(horizontal = 18.dp, vertical = 15.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.Bottom,
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        if (icon != null) {
                            Icon(
                                imageVector = icon,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.size(16.dp),
                            )
                        }
                        Text(
                            text = label,
                            style = MaterialTheme.typography.labelLarge,
                            color = MaterialTheme.colorScheme.onSurface,
                        )
                    }
                    if (subtitle != null) {
                        Text(
                            text = subtitle,
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
                Text(
                    text = if (percent != null) "$animatedPct%" else "—",
                    style = MaterialTheme.typography.headlineMedium.copy(fontWeight = FontWeight.ExtraBold),
                    color = if (percent != null) MaterialTheme.colorScheme.onSurface else MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            Spacer(Modifier.height(10.dp))
            Canvas(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(10.dp),
            ) {
                val r = CornerRadius(size.height / 2f, size.height / 2f)
                drawRoundRect(color = trackColor, size = size, cornerRadius = r)
                val fillW = (size.width * animatedFill).coerceAtLeast(if (percent != null && percent > 0) size.height else 0f)
                if (fillW > 0f) {
                    drawRoundRect(
                        color = barColor,
                        size = Size(fillW, size.height),
                        cornerRadius = r,
                    )
                }
            }
        }
    }
}

@Composable
fun ExpressiveScallopedBadge(
    icon: ImageVector,
    contentDescription: String,
    isActive: Boolean,
    modifier: Modifier = Modifier,
) {
    val containerColor by animateColorAsState(
        targetValue = if (isActive) {
            MaterialTheme.colorScheme.primaryContainer
        } else {
            MaterialTheme.colorScheme.surfaceContainerHighest
        },
        animationSpec = MaterialTheme.motionScheme.defaultEffectsSpec(),
        label = "badge_bg",
    )
    val iconColor by animateColorAsState(
        targetValue = if (isActive) {
            MaterialTheme.colorScheme.onPrimaryContainer
        } else {
            MaterialTheme.colorScheme.onSurfaceVariant
        },
        animationSpec = MaterialTheme.motionScheme.defaultEffectsSpec(),
        label = "badge_fg",
    )

    val infinite = rememberInfiniteTransition(label = "scallop_motion")
    val rotation by infinite.animateFloat(
        initialValue = 0f,
        targetValue = 360f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 28_000, easing = LinearEasing),
            repeatMode = RepeatMode.Restart,
        ),
        label = "scallop_rot",
    )
    val breathe by infinite.animateFloat(
        initialValue = 0.97f,
        targetValue = 1.03f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 2400),
            repeatMode = RepeatMode.Reverse,
        ),
        label = "scallop_breathe",
    )

    Box(
        contentAlignment = Alignment.Center,
        modifier = modifier.size(124.dp),
    ) {
        Canvas(
            modifier = Modifier
                .fillMaxSize()
                .graphicsLayer {
                    rotationZ = if (isActive) rotation else 0f
                    scaleX = if (isActive) breathe else 1f
                    scaleY = if (isActive) breathe else 1f
                },
        ) {
            val cx = size.width / 2f
            val cy = size.height / 2f
            val baseR = min(cx, cy) * 0.88f
            val amp = baseR * 0.085f
            val petals = 10
            val steps = 120
            val path = Path()
            for (i in 0..steps) {
                val theta = (2.0 * PI * i) / steps
                val r = baseR + amp * sin(petals * theta).toFloat()
                val x = cx + r * cos(theta).toFloat()
                val y = cy + r * sin(theta).toFloat()
                if (i == 0) path.moveTo(x, y) else path.lineTo(x, y)
            }
            path.close()
            drawPath(path, color = containerColor)
        }
        Icon(
            imageVector = icon,
            contentDescription = contentDescription,
            tint = iconColor,
            modifier = Modifier.size(52.dp),
        )
    }
}

@Composable
fun ExpressivePillSection(
    modifier: Modifier = Modifier,
    content: @Composable ColumnScope.() -> Unit,
) {
    Column(
        modifier = modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(3.dp),
        content = content,
    )
}

@Composable
fun ExpressivePillItem(
    position: Int,
    totalCount: Int,
    modifier: Modifier = Modifier,
    containerColor: Color = MaterialTheme.colorScheme.surfaceContainerLow,
    onClick: (() -> Unit)? = null,
    content: @Composable ColumnScope.() -> Unit,
) {
    val haptics = LocalHapticFeedback.current
    val interactionSource = remember { MutableInteractionSource() }
    val pressed by interactionSource.collectIsPressedAsState()
    val scale by animateFloatAsState(
        targetValue = if (onClick != null && pressed) 0.985f else 1f,
        animationSpec = MaterialTheme.motionScheme.fastSpatialSpec(),
        label = "pill_item_scale",
    )
    val topR = if (position == 0) 24.dp else 6.dp
    val botR = if (position == totalCount - 1) 24.dp else 6.dp
    val shape = RoundedCornerShape(topStart = topR, topEnd = topR, bottomStart = botR, bottomEnd = botR)
    val sizeSpec = MaterialTheme.motionScheme.defaultSpatialSpec<IntSize>()

    if (onClick != null) {
        Surface(
            onClick = {
                haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                onClick()
            },
            interactionSource = interactionSource,
            modifier = modifier
                .fillMaxWidth()
                .graphicsLayer {
                    scaleX = scale
                    scaleY = scale
                }
                .animateContentSize(animationSpec = sizeSpec),
            shape = shape,
            color = containerColor,
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 18.dp, vertical = 16.dp),
                content = content,
            )
        }
    } else {
        Surface(
            modifier = modifier
                .fillMaxWidth()
                .animateContentSize(animationSpec = sizeSpec),
            shape = shape,
            color = containerColor,
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 18.dp, vertical = 16.dp),
                content = content,
            )
        }
    }
}
