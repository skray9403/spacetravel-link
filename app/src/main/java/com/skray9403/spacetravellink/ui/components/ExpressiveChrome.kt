package com.skray9403.spacetravellink.ui.components

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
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
import androidx.compose.material.icons.rounded.BugReport
import androidx.compose.material.icons.rounded.GraphicEq
import androidx.compose.material.icons.rounded.Headphones
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.util.lerp
import com.skray9403.spacetravellink.protocol.ConnectionStatus
import kotlin.math.min

enum class RootTab(val label: String, val icon: ImageVector) {
    DEVICE("Device", Icons.Rounded.Headphones),
    PEQ("PEQ", Icons.Rounded.GraphicEq),
    CONTROLS("Controls", Icons.Rounded.Tune),
}

@Immutable
data class DockSpec(
    val leftW: Float,
    val leftGap: Float,
    val centerW: Float,
    val rightGap: Float,
    val rightW: Float,
    val showTabs: Float,
    val showTitle: Float,
)

private val RootDockSpec = DockSpec(
    leftW = 0f,
    leftGap = 0f,
    centerW = 263f,
    rightGap = 9f,
    rightW = 52f,
    showTabs = 1f,
    showTitle = 0f,
)

private val LabDockSpec = DockSpec(
    leftW = 52f,
    leftGap = 8f,
    centerW = 264f,
    rightGap = 0f,
    rightW = 0f,
    showTabs = 0f,
    showTitle = 1f,
)

private fun lerpDock(a: DockSpec, b: DockSpec, t: Float): DockSpec = DockSpec(
    leftW = lerp(a.leftW, b.leftW, t),
    leftGap = lerp(a.leftGap, b.leftGap, t),
    centerW = lerp(a.centerW, b.centerW, t),
    rightGap = lerp(a.rightGap, b.rightGap, t),
    rightW = lerp(a.rightW, b.rightW, t),
    showTabs = lerp(a.showTabs, b.showTabs, t),
    showTitle = lerp(a.showTitle, b.showTitle, t),
)

/**
 * Floating Pill Top Chrome (zero solid TopAppBar slab) over a soft top gradient feather.
 */
@Composable
fun FloatingPillTopChrome(
    status: ConnectionStatus,
    deviceName: String,
    isLabOpen: Boolean,
    onRefresh: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val bg = MaterialTheme.colorScheme.surface
    Box(
        modifier = modifier
            .fillMaxWidth()
            .background(
                Brush.verticalGradient(
                    0f to bg.copy(alpha = 0.94f),
                    0.72f to bg.copy(alpha = 0.65f),
                    1f to Color.Transparent,
                )
            )
            .statusBarsPadding()
            .padding(horizontal = 16.dp, vertical = 10.dp),
    ) {
        if (!isLabOpen) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                val isConnected = status == ConnectionStatus.CONNECTED || status == ConnectionStatus.DEMO
                val dotColor by animateColorAsState(
                    targetValue = when (status) {
                        ConnectionStatus.CONNECTED -> MaterialTheme.colorScheme.secondary
                        ConnectionStatus.DEMO -> MaterialTheme.colorScheme.tertiary
                        ConnectionStatus.CONNECTING -> MaterialTheme.colorScheme.primary
                        ConnectionStatus.DISCONNECTED -> MaterialTheme.colorScheme.outline
                    },
                    label = "status_dot",
                )
                Surface(
                    shape = CircleShape,
                    color = MaterialTheme.colorScheme.surfaceContainerHigh.copy(alpha = 0.92f),
                    tonalElevation = 4.dp,
                    shadowElevation = 6.dp,
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.45f)),
                    modifier = Modifier.height(44.dp),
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
                        Text(
                            text = deviceName,
                            style = MaterialTheme.typography.labelLarge,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                        Icon(
                            imageVector = if (isConnected) Icons.Rounded.BluetoothConnected else Icons.Rounded.BluetoothDisabled,
                            contentDescription = null,
                            modifier = Modifier.size(16.dp),
                            tint = if (isConnected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }

                Surface(
                    onClick = onRefresh,
                    shape = CircleShape,
                    color = MaterialTheme.colorScheme.surfaceContainerHigh.copy(alpha = 0.92f),
                    tonalElevation = 4.dp,
                    shadowElevation = 6.dp,
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.45f)),
                    modifier = Modifier.size(44.dp),
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(
                            Icons.Rounded.Refresh,
                            contentDescription = "Refresh device state",
                            modifier = Modifier.size(20.dp),
                            tint = MaterialTheme.colorScheme.onSurface,
                        )
                    }
                }
            }
        }
    }
}

/**
 * Persistent Zero-Sum 324dp 3-Capsule Morphing Bottom Dock coupled 1:1 with Predictive Back.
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
        animationSpec = dockSpring,
        label = "tab_slide",
    )

    Box(
        modifier = modifier
            .fillMaxWidth()
            .background(
                Brush.verticalGradient(
                    0f to Color.Transparent,
                    0.45f to bg.copy(alpha = 0.78f),
                    1f to bg.copy(alpha = 0.98f),
                )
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
                    .height(52.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                // Left Capsule (Back button in GAIA Lab mode)
                if (spec.leftW > 0.5f) {
                    val leftAlpha = min(1f, spec.leftW / 22f)
                    Surface(
                        onClick = { if (spec.leftW > 20f) onBackFromLab() },
                        shape = CircleShape,
                        color = MaterialTheme.colorScheme.surfaceContainerHigh,
                        tonalElevation = 6.dp,
                        shadowElevation = 8.dp,
                        border = if (spec.leftW >= 4f) BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f)) else null,
                        modifier = Modifier
                            .width(spec.leftW.dp)
                            .height(52.dp)
                            .alpha(leftAlpha),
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

                // Center Capsule (3 equal-slot Root Tabs OR bottom-docked GAIA Lab heading)
                Surface(
                    shape = CircleShape,
                    color = MaterialTheme.colorScheme.surfaceContainerHigh,
                    tonalElevation = 6.dp,
                    shadowElevation = 8.dp,
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f)),
                    modifier = Modifier
                        .width(spec.centerW.dp)
                        .height(52.dp),
                ) {
                    Box(modifier = Modifier.fillMaxSize()) {
                        if (spec.showTabs > 0.02f) {
                            Box(
                                modifier = Modifier
                                    .fillMaxSize()
                                    .padding(4.dp)
                                    .alpha(spec.showTabs),
                            ) {
                                val slotW = (spec.centerW - 8f) / 3f
                                Box(
                                    modifier = Modifier
                                        .offset(x = (slotW * tabIndexAnim).dp)
                                        .width(slotW.dp)
                                        .fillMaxHeight()
                                        .clip(CircleShape)
                                        .background(MaterialTheme.colorScheme.primaryContainer),
                                )
                                Row(modifier = Modifier.fillMaxSize()) {
                                    RootTab.entries.forEach { tab ->
                                        val selected = tab == selectedTab
                                        val tint by animateColorAsState(
                                            targetValue = if (selected) {
                                                MaterialTheme.colorScheme.onPrimaryContainer
                                            } else {
                                                MaterialTheme.colorScheme.onSurfaceVariant
                                            },
                                            label = "tab_tint",
                                        )
                                        Row(
                                            modifier = Modifier
                                                .weight(1f)
                                                .fillMaxHeight()
                                                .clip(CircleShape)
                                                .clickable(
                                                    interactionSource = remember { MutableInteractionSource() },
                                                    indication = null,
                                                    onClick = { onSelectTab(tab) },
                                                ),
                                            horizontalArrangement = Arrangement.Center,
                                            verticalAlignment = Alignment.CenterVertically,
                                        ) {
                                            Icon(
                                                imageVector = tab.icon,
                                                contentDescription = tab.label,
                                                modifier = Modifier.size(18.dp),
                                                tint = tint,
                                            )
                                            Spacer(Modifier.width(5.dp))
                                            Text(
                                                text = tab.label,
                                                style = MaterialTheme.typography.labelMedium,
                                                color = tint,
                                                maxLines = 1,
                                            )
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
                                    text = "GAIA v3 Protocol Lab",
                                    style = MaterialTheme.typography.titleSmall,
                                    fontWeight = FontWeight.Bold,
                                    color = MaterialTheme.colorScheme.onSurface,
                                )
                            }
                        }
                    }
                }

                if (spec.rightGap > 0.5f) Spacer(Modifier.width(spec.rightGap.dp))

                // Right Capsule (GAIA Lab trigger circle)
                if (spec.rightW > 0.5f) {
                    val rightAlpha = min(1f, spec.rightW / 22f)
                    Surface(
                        onClick = { if (spec.rightW > 20f) onOpenLab() },
                        shape = CircleShape,
                        color = MaterialTheme.colorScheme.secondaryContainer,
                        tonalElevation = 6.dp,
                        shadowElevation = 8.dp,
                        border = if (spec.rightW >= 4f) BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.45f)) else null,
                        modifier = Modifier
                            .width(spec.rightW.dp)
                            .height(52.dp)
                            .alpha(rightAlpha),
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
 * Material 3 Expressive connected shape-morphing toggle button:
 * morphs corner radius smoothly from 12.dp (unselected) to full pill 26.dp (selected)
 * using MaterialTheme.motionScheme.fastSpatialSpec().
 */
@Composable
fun ExpressiveMorphToggle(
    selected: Boolean,
    onClick: () -> Unit,
    label: String,
    modifier: Modifier = Modifier,
    icon: ImageVector? = null,
) {
    val cornerRadius by animateDpAsState(
        targetValue = if (selected) 26.dp else 12.dp,
        animationSpec = MaterialTheme.motionScheme.fastSpatialSpec(),
        label = "morph_radius",
    )
    val containerColor by animateColorAsState(
        targetValue = if (selected) {
            MaterialTheme.colorScheme.primaryContainer
        } else {
            MaterialTheme.colorScheme.surfaceContainerHigh
        },
        animationSpec = MaterialTheme.motionScheme.fastEffectsSpec(),
        label = "morph_bg",
    )
    val contentColor by animateColorAsState(
        targetValue = if (selected) {
            MaterialTheme.colorScheme.onPrimaryContainer
        } else {
            MaterialTheme.colorScheme.onSurfaceVariant
        },
        animationSpec = MaterialTheme.motionScheme.fastEffectsSpec(),
        label = "morph_fg",
    )

    Surface(
        onClick = onClick,
        shape = RoundedCornerShape(cornerRadius),
        color = containerColor,
        modifier = modifier.height(46.dp),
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
            }
            Text(
                text = label,
                style = MaterialTheme.typography.labelLarge,
                color = contentColor,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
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
    content: @Composable ColumnScope.() -> Unit,
) {
    val topR = if (position == 0) 24.dp else 6.dp
    val botR = if (position == totalCount - 1) 24.dp else 6.dp
    Surface(
        modifier = modifier.fillMaxWidth(),
        shape = RoundedCornerShape(topStart = topR, topEnd = topR, bottomStart = botR, bottomEnd = botR),
        color = containerColor,
        tonalElevation = 1.dp,
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 18.dp, vertical = 16.dp),
            content = content,
        )
    }
}
