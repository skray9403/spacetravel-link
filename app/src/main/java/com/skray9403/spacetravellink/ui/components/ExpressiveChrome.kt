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
import androidx.compose.foundation.layout.BoxWithConstraints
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
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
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
import androidx.compose.material.icons.rounded.Equalizer
import androidx.compose.material.icons.rounded.Headphones
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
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
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import com.skray9403.spacetravellink.protocol.ConnectionStatus
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.min
import kotlin.math.sin

enum class RootTab(val label: String, val icon: ImageVector) {
    DEVICE("Device", Icons.Rounded.Headphones),
    PEQ("PEQ", Icons.Rounded.Equalizer),
    CONTROLS("Controls", Icons.Rounded.Tune),
}

data class DockSpec(
    val leftW: Float,
    val leftGap: Float,
    val centerW: Float,
    val rightGap: Float,
    val rightW: Float,
    val showTabs: Float,
    val showTitle: Float,
)

private val RootDockSpec = DockSpec(0f, 0f, 240f, 10f, 54f, 1f, 0f)
private val LabDockSpec = DockSpec(52f, 8f, 264f, 0f, 0f, 0f, 1f)

private fun lerp(a: Float, b: Float, t: Float): Float = a + (b - a) * t

private fun lerpDock(a: DockSpec, b: DockSpec, t: Float) = DockSpec(
    leftW = lerp(a.leftW, b.leftW, t),
    leftGap = lerp(a.leftGap, b.leftGap, t),
    centerW = lerp(a.centerW, b.centerW, t),
    rightGap = lerp(a.rightGap, b.rightGap, t),
    rightW = lerp(a.rightW, b.rightW, t),
    showTabs = lerp(a.showTabs, b.showTabs, t),
    showTitle = lerp(a.showTitle, b.showTitle, t),
)

/**
 * Floating Pill Top Chrome with live pulsing connection halo, expressive spinner,
 * and tactile spring-reactive refresh button.
 */
@Composable
fun FloatingPillTopChrome(
    status: ConnectionStatus,
    deviceName: String,
    isLabOpen: Boolean,
    isBusy: Boolean,
    onRefresh: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val haptics = LocalHapticFeedback.current
    val bg = MaterialTheme.colorScheme.surface
    val isConnected = status == ConnectionStatus.CONNECTED || status == ConnectionStatus.DEMO
    val isConnecting = status == ConnectionStatus.CONNECTING

    val dotColor by animateColorAsState(
        targetValue = when (status) {
            ConnectionStatus.CONNECTED -> MaterialTheme.colorScheme.secondary
            ConnectionStatus.DEMO -> MaterialTheme.colorScheme.tertiary
            ConnectionStatus.CONNECTING -> MaterialTheme.colorScheme.primary
            ConnectionStatus.DISCONNECTED -> MaterialTheme.colorScheme.outline
        },
        animationSpec = MaterialTheme.motionScheme.fastEffectsSpec(),
        label = "status_dot_color",
    )

    val infiniteTransition = rememberInfiniteTransition(label = "top_chrome_motion")
    val pulseScale by infiniteTransition.animateFloat(
        initialValue = 1f,
        targetValue = if (isConnected || isConnecting) 1.9f else 1f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = if (isConnecting) 750 else 1800),
            repeatMode = RepeatMode.Restart,
        ),
        label = "pulse_scale",
    )
    val pulseAlpha by infiniteTransition.animateFloat(
        initialValue = if (isConnected || isConnecting) 0.55f else 0f,
        targetValue = 0f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = if (isConnecting) 750 else 1800),
            repeatMode = RepeatMode.Restart,
        ),
        label = "pulse_alpha",
    )
    val spinAngle by infiniteTransition.animateFloat(
        initialValue = 0f,
        targetValue = 360f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 850, easing = LinearEasing),
            repeatMode = RepeatMode.Restart,
        ),
        label = "refresh_spin",
    )

    val refreshInteraction = remember { MutableInteractionSource() }
    val refreshPressed by refreshInteraction.collectIsPressedAsState()
    val refreshScale by animateFloatAsState(
        targetValue = if (refreshPressed) 0.88f else 1f,
        animationSpec = MaterialTheme.motionScheme.fastSpatialSpec(),
        label = "refresh_scale",
    )
    val refreshRadius by animateDpAsState(
        targetValue = if (refreshPressed) 14.dp else 22.dp,
        animationSpec = MaterialTheme.motionScheme.fastSpatialSpec(),
        label = "refresh_radius",
    )

    Box(
        modifier = modifier
            .fillMaxWidth()
            .background(
                Brush.verticalGradient(
                    0f to bg.copy(alpha = 0.96f),
                    0.72f to bg.copy(alpha = 0.72f),
                    1f to Color.Transparent,
                ),
            )
            .statusBarsPadding()
            .padding(horizontal = 16.dp, vertical = 10.dp),
    ) {
        AnimatedVisibility(
            visible = !isLabOpen,
            enter = fadeIn(MaterialTheme.motionScheme.fastEffectsSpec()) + scaleIn(
                initialScale = 0.92f,
                animationSpec = MaterialTheme.motionScheme.fastSpatialSpec(),
            ),
            exit = fadeOut(MaterialTheme.motionScheme.fastEffectsSpec()) + scaleOut(
                targetScale = 0.92f,
                animationSpec = MaterialTheme.motionScheme.fastSpatialSpec(),
            ),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Surface(
                    shape = CircleShape,
                    color = MaterialTheme.colorScheme.surfaceContainerHigh.copy(alpha = 0.94f),
                    tonalElevation = 4.dp,
                    shadowElevation = 6.dp,
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.45f)),
                    modifier = Modifier
                        .height(44.dp)
                        .animateContentSize(MaterialTheme.motionScheme.fastSpatialSpec()),
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 14.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(9.dp),
                    ) {
                        Box(contentAlignment = Alignment.Center, modifier = Modifier.size(14.dp)) {
                            if (isConnected || isConnecting) {
                                Box(
                                    modifier = Modifier
                                        .size(9.dp)
                                        .graphicsLayer {
                                            scaleX = pulseScale
                                            scaleY = pulseScale
                                            alpha = pulseAlpha
                                        }
                                        .clip(CircleShape)
                                        .background(dotColor),
                                )
                            }
                            Box(
                                modifier = Modifier
                                    .size(9.dp)
                                    .clip(CircleShape)
                                    .background(dotColor),
                            )
                        }
                        AnimatedContent(
                            targetState = deviceName,
                            transitionSpec = {
                                (fadeIn(tween(180)) + scaleIn(initialScale = 0.94f)) togetherWith fadeOut(tween(120))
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
                        Icon(
                            imageVector = when {
                                isConnecting -> Icons.Rounded.BluetoothSearching
                                isConnected -> Icons.Rounded.BluetoothConnected
                                else -> Icons.Rounded.BluetoothDisabled
                            },
                            contentDescription = null,
                            modifier = Modifier.size(16.dp),
                            tint = if (isConnected || isConnecting) {
                                MaterialTheme.colorScheme.primary
                            } else {
                                MaterialTheme.colorScheme.onSurfaceVariant
                            },
                        )
                    }
                }

                Surface(
                    onClick = {
                        haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                        onRefresh()
                    },
                    interactionSource = refreshInteraction,
                    shape = RoundedCornerShape(refreshRadius),
                    color = MaterialTheme.colorScheme.surfaceContainerHigh.copy(alpha = 0.94f),
                    tonalElevation = 4.dp,
                    shadowElevation = 6.dp,
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.45f)),
                    modifier = Modifier
                        .size(44.dp)
                        .graphicsLayer {
                            scaleX = refreshScale
                            scaleY = refreshScale
                        },
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(
                            Icons.Rounded.Refresh,
                            contentDescription = "Refresh device state",
                            modifier = Modifier
                                .size(20.dp)
                                .graphicsLayer {
                                    rotationZ = if (isBusy || isConnecting) spinAngle else 0f
                                },
                            tint = if (isBusy || isConnecting) {
                                MaterialTheme.colorScheme.primary
                            } else {
                                MaterialTheme.colorScheme.onSurface
                            },
                        )
                    }
                }
            }
        }
    }
}

/**
 * Persistent Zero-Sum 324dp 3-Capsule Morphing Bottom Dock coupled 1:1 with Predictive Back,
 * with tactile press-squash, active icon spring bounce, and haptic ticks.
 */
@Composable
fun MorphingBottomDock(
    selectedTab: RootTab,
    isLabOpen: Boolean,
    predictiveBackProgress: Float,
    onSelectTab: (RootTab) -> Unit,
    onOpenLab: () -> Unit,
    onBackFromLab: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val haptics = LocalHapticFeedback.current
    val bg = MaterialTheme.colorScheme.surface
    val target = if (isLabOpen) LabDockSpec else RootDockSpec
    val dockSpring = remember { spring<Float>(dampingRatio = 0.95f, stiffness = 920f) }

    val spec = if (isLabOpen && predictiveBackProgress > 0.001f) {
        lerpDock(LabDockSpec, RootDockSpec, predictiveBackProgress)
    } else {
        val leftW by animateFloatAsState(target.leftW, dockSpring, label = "leftW")
        val leftGap by animateFloatAsState(target.leftGap, dockSpring, label = "leftGap")
        val centerW by animateFloatAsState(target.centerW, dockSpring, label = "centerW")
        val rightGap by animateFloatAsState(target.rightGap, dockSpring, label = "rightGap")
        val rightW by animateFloatAsState(target.rightW, dockSpring, label = "rightW")
        val showTabs by animateFloatAsState(target.showTabs, dockSpring, label = "showTabs")
        val showTitle by animateFloatAsState(target.showTitle, dockSpring, label = "showTitle")
        DockSpec(leftW, leftGap, centerW, rightGap, rightW, showTabs, showTitle)
    }

    val tabIndexAnim by animateFloatAsState(
        targetValue = selectedTab.ordinal.toFloat(),
        animationSpec = MaterialTheme.motionScheme.fastSpatialSpec(),
        label = "tab_slide",
    )

    val leftInteraction = remember { MutableInteractionSource() }
    val leftPressed by leftInteraction.collectIsPressedAsState()
    val leftPressScale by animateFloatAsState(
        targetValue = if (leftPressed) 0.90f else 1f,
        animationSpec = MaterialTheme.motionScheme.fastSpatialSpec(),
        label = "left_press",
    )

    val rightInteraction = remember { MutableInteractionSource() }
    val rightPressed by rightInteraction.collectIsPressedAsState()
    val rightPressScale by animateFloatAsState(
        targetValue = if (rightPressed) 0.90f else 1f,
        animationSpec = MaterialTheme.motionScheme.fastSpatialSpec(),
        label = "right_press",
    )

    Box(
        modifier = modifier
            .fillMaxWidth()
            .background(
                Brush.verticalGradient(
                    0f to Color.Transparent,
                    0.45f to bg.copy(alpha = 0.80f),
                    1f to bg.copy(alpha = 0.98f),
                ),
            )
            .navigationBarsPadding()
            .padding(bottom = 10.dp, top = 22.dp),
        contentAlignment = Alignment.BottomCenter,
    ) {
        BoxWithConstraints(contentAlignment = Alignment.Center) {
            val scale = min(1f, (maxWidth.value - 22f) / 324f).coerceAtLeast(0.8f)
            Row(
                modifier = Modifier
                    .graphicsLayer {
                        scaleX = scale
                        scaleY = scale
                    }
                    .width(324.dp)
                    .height(54.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                // Left Capsule (Back button in Lab mode)
                if (spec.leftW > 0.5f) {
                    val leftAlpha = min(1f, spec.leftW / 22f)
                    Surface(
                        onClick = {
                            if (spec.leftW > 20f) {
                                haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                onBackFromLab()
                            }
                        },
                        interactionSource = leftInteraction,
                        shape = CircleShape,
                        color = MaterialTheme.colorScheme.surfaceContainerHigh,
                        tonalElevation = 6.dp,
                        shadowElevation = 8.dp,
                        border = if (spec.leftW >= 4f) BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f)) else null,
                        modifier = Modifier
                            .width(spec.leftW.dp)
                            .height(54.dp)
                            .alpha(leftAlpha)
                            .graphicsLayer {
                                scaleX = leftPressScale
                                scaleY = leftPressScale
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
                }

                if (spec.leftGap > 0.5f) Spacer(Modifier.width(spec.leftGap.dp))

                // Center Capsule (3 equal-slot Root Tabs OR bottom-docked Protocol Lab heading)
                Surface(
                    shape = CircleShape,
                    color = MaterialTheme.colorScheme.surfaceContainerHigh,
                    tonalElevation = 6.dp,
                    shadowElevation = 8.dp,
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f)),
                    modifier = Modifier
                        .width(spec.centerW.dp)
                        .height(54.dp),
                ) {
                    Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                        if (spec.showTabs > 0.02f) {
                            Row(
                                modifier = Modifier
                                    .fillMaxHeight()
                                    .padding(horizontal = 6.dp, vertical = 5.dp)
                                    .alpha(spec.showTabs)
                                    .animateContentSize(
                                        animationSpec = spring(
                                            dampingRatio = 0.80f,
                                            stiffness = Spring.StiffnessMediumLow,
                                        ),
                                    ),
                                horizontalArrangement = Arrangement.spacedBy(6.dp, Alignment.CenterHorizontally),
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
                                        targetValue = if (selected) 16.dp else 14.dp,
                                        animationSpec = spring(
                                            dampingRatio = 0.82f,
                                            stiffness = Spring.StiffnessMediumLow,
                                        ),
                                        label = "adns_tab_pad",
                                    )
                                    val iconScale by animateFloatAsState(
                                        targetValue = if (selected) 1.12f else 1.0f,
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
                                                ) + fadeIn(tween(150)),
                                                exit = shrinkHorizontally(
                                                    animationSpec = spring(
                                                        dampingRatio = 0.85f,
                                                        stiffness = Spring.StiffnessMedium,
                                                    ),
                                                ) + fadeOut(tween(100)),
                                            ) {
                                                Row(verticalAlignment = Alignment.CenterVertically) {
                                                    Spacer(Modifier.width(7.dp))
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

                        if (spec.showTitle > 0.02f) {
                            Row(
                                modifier = Modifier
                                    .fillMaxSize()
                                    .alpha(spec.showTitle),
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
                }

                if (spec.rightGap > 0.5f) Spacer(Modifier.width(spec.rightGap.dp))

                // Right Capsule (Protocol Lab trigger circle)
                if (spec.rightW > 0.5f) {
                    val rightAlpha = min(1f, spec.rightW / 22f)
                    Surface(
                        onClick = {
                            if (spec.rightW > 20f) {
                                haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                onOpenLab()
                            }
                        },
                        interactionSource = rightInteraction,
                        shape = CircleShape,
                        color = MaterialTheme.colorScheme.secondaryContainer,
                        tonalElevation = 6.dp,
                        shadowElevation = 8.dp,
                        border = if (spec.rightW >= 4f) BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.45f)) else null,
                        modifier = Modifier
                            .width(spec.rightW.dp)
                            .height(54.dp)
                            .alpha(rightAlpha)
                            .graphicsLayer {
                                scaleX = rightPressScale
                                scaleY = rightPressScale
                            },
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Icon(
                                Icons.Rounded.BugReport,
                                contentDescription = "Open GAIA Lab",
                                tint = MaterialTheme.colorScheme.onSecondaryContainer,
                            )
                        }
                    }
                }
            }
        }
    }
}

/**
 * Material 3 Expressive tactile shape-morphing toggle button:
 * - Connected outer/inner corner radii (when index & count are provided)
 * - Selected morphs into a full pill (26.dp) with animated checkmark pop-in
 * - Pressed squashes with fastSpatialSpec() spring scale (0.94f) + corner morph (10.dp) + haptics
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
        Row(
            modifier = Modifier.padding(horizontal = 12.dp),
            horizontalArrangement = Arrangement.Center,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            if (icon != null) {
                Icon(
                    imageVector = icon,
                    contentDescription = null,
                    modifier = Modifier.size(18.dp),
                    tint = contentColor,
                )
                Spacer(Modifier.width(6.dp))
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
                style = MaterialTheme.typography.labelLarge,
                fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                color = contentColor,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}

enum class ExpressiveButtonStyle { PRIMARY, TONAL, OUTLINED }

/**
 * Material 3 Expressive shape-morphing action button:
 * Pill at rest (26.dp) -> expressive squircle (14.dp) + 0.95f spring squash on press + haptics.
 */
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
        BorderStroke(1.2.dp, MaterialTheme.colorScheme.outline)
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

/**
 * Material 3 Expressive Switch with animated check/close icon inside the thumb + haptic feedback.
 */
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

/**
 * Subtle tonal protocol pill chip (replaces verbose raw hex subtitles).
 */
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

/**
 * Expressive animated battery card with spring count-up numerals, thick rounded bar,
 * and semantic low/mid/high color transition.
 */
@Composable
fun ExpressiveBatteryGauge(
    label: String,
    percent: Int?,
    modifier: Modifier = Modifier,
    subtitle: String? = null,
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
            percent <= 45 -> MaterialTheme.colorScheme.tertiary
            else -> MaterialTheme.colorScheme.primary
        },
        animationSpec = MaterialTheme.motionScheme.defaultEffectsSpec(),
        label = "bat_color",
    )
    val trackColor = MaterialTheme.colorScheme.surfaceContainerHighest

    Surface(
        shape = RoundedCornerShape(24.dp),
        color = MaterialTheme.colorScheme.surfaceContainerLow,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.55f)),
        tonalElevation = 2.dp,
        modifier = modifier,
    ) {
        Column(modifier = Modifier.padding(horizontal = 16.dp, vertical = 14.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.Bottom,
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = label,
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    if (subtitle != null) {
                        Text(
                            text = subtitle,
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.75f),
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

/**
 * Material 3 Expressive 12-petal scalloped organic shape badge that gently rotates & breathes
 * when connected, giving JBL Tune 520BT a tactile signature focal centerpiece.
 */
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

/**
 * Grouped Native Pixel Android 16/17 Pill-Row container (24.dp outer corners, 6.dp inner).
 */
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
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f)),
            tonalElevation = 2.dp,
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
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f)),
            tonalElevation = 2.dp,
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
