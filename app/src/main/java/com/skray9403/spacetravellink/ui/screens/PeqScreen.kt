package com.skray9403.spacetravellink.ui.screens

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.Canvas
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
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.FileUpload
import androidx.compose.material.icons.rounded.RestartAlt
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import android.widget.Toast
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.skray9403.spacetravellink.protocol.DeviceProfile
import com.skray9403.spacetravellink.protocol.DeviceUiState
import com.skray9403.spacetravellink.protocol.EqFilterType
import com.skray9403.spacetravellink.protocol.PeqBand
import com.skray9403.spacetravellink.protocol.PeqCodec
import com.skray9403.spacetravellink.ui.components.ExpressiveActionButton
import com.skray9403.spacetravellink.ui.components.ExpressiveButtonStyle
import com.skray9403.spacetravellink.ui.components.ExpressiveMorphToggle
import com.skray9403.spacetravellink.ui.components.ExpressivePillItem
import com.skray9403.spacetravellink.ui.components.ExpressivePillSection
import com.skray9403.spacetravellink.ui.components.ExpressiveSwitch
import kotlin.math.exp
import kotlin.math.ln

@Composable
fun PeqScreen(
    state: DeviceUiState,
    onUpdateBand: (Int, Int?, Float?, Float?, EqFilterType?) -> Unit,
    onSetAutoPreGain: (Boolean) -> Unit,
    onSetManualPreGain: (Float) -> Unit,
    onResetFlat: () -> Unit,
    onImportAutoEq: (String) -> Boolean,
    onExportAutoEq: () -> String,
    onApply: () -> Unit,
    modifier: Modifier = Modifier,
) {
    var selectedBandIndex by remember { mutableIntStateOf(0) }
    var showImportDialog by remember { mutableStateOf(false) }
    var importText by remember { mutableStateOf("") }
    val clipboard = LocalClipboardManager.current
    val context = LocalContext.current

    val bands = state.peq.bands
    val selectedBand = bands.getOrNull(selectedBandIndex) ?: bands.first()

    LazyColumn(
        modifier = modifier
            .fillMaxSize()
            .statusBarsPadding()
            .navigationBarsPadding(),
        contentPadding = PaddingValues(top = 74.dp, bottom = 108.dp, start = 16.dp, end = 16.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        // Frequency Response Canvas Card
        item {
            ExpressivePillSection {
                ExpressivePillItem(
                    position = 0,
                    totalCount = 1,
                    containerColor = MaterialTheme.colorScheme.surfaceContainer,
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text("5-Band Parametric EQ", style = MaterialTheme.typography.titleLarge)
                        Surface(
                            shape = CircleShape,
                            color = MaterialTheme.colorScheme.primaryContainer,
                        ) {
                            Text(
                                text = "Pre ${"%.1f".format(state.peq.preGainDb)} dB",
                                style = MaterialTheme.typography.labelMedium,
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.onPrimaryContainer,
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
                            )
                        }
                    }
                    Spacer(Modifier.height(14.dp))
                    PeqResponseGraph(
                        bands = bands,
                        selectedBandIndex = selectedBandIndex,
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(190.dp),
                    )
                    Spacer(Modifier.height(8.dp))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                    ) {
                        listOf("20 Hz", "100 Hz", "1 kHz", "5 kHz", "20 kHz").forEach {
                            Text(it, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                    }
                }
            }
        }

        // Reactive Shape-Morphing Band Selector Pills
        item {
            LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                items(bands, key = { it.index }) { band ->
                    val freqLabel = if (band.frequencyHz >= 1000) {
                        "${"%.1f".format(band.frequencyHz / 1000f)}k"
                    } else {
                        "${band.frequencyHz}"
                    }
                    ExpressiveMorphToggle(
                        selected = band.index == selectedBandIndex,
                        onClick = { selectedBandIndex = band.index },
                        label = "B${band.index + 1} · $freqLabel · ${"%+.1f".format(band.gainDb)}dB",
                    )
                }
            }
        }

        // Selected Band Parameters (Expressive grouped pill card)
        item {
            ExpressivePillSection {
                ExpressivePillItem(position = 0, totalCount = 2) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        val titleFade = MaterialTheme.motionScheme.fastEffectsSpec<Float>()
                        AnimatedContent(
                            targetState = selectedBand.index + 1,
                            transitionSpec = { fadeIn(titleFade) togetherWith fadeOut(titleFade) },
                            label = "band_title",
                        ) { bandNum ->
                            Text("Band $bandNum Parameters", style = MaterialTheme.typography.titleMedium)
                        }
                        Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                            EqFilterType.entries.forEachIndexed { idx, ft ->
                                ExpressiveMorphToggle(
                                    selected = selectedBand.filterType == ft,
                                    onClick = { onUpdateBand(selectedBand.index, null, null, null, ft) },
                                    label = ft.shortLabel,
                                    connectedIndex = idx,
                                    connectedCount = EqFilterType.entries.size,
                                )
                            }
                        }
                    }

                    Spacer(Modifier.height(14.dp))
                    val logMin = ln(20f)
                    val logMax = ln(20_000f)
                    val freqNorm = ((ln(selectedBand.frequencyHz.toFloat()) - logMin) / (logMax - logMin)).coerceIn(0f, 1f)
                    LabeledSlider(
                        label = "Frequency",
                        valueText = "${selectedBand.frequencyHz} Hz",
                        value = freqNorm,
                        valueRange = 0f..1f,
                        onValueChange = { norm ->
                            val hz = exp(logMin + norm * (logMax - logMin)).toInt().coerceIn(20, 20_000)
                            onUpdateBand(selectedBand.index, hz, null, null, null)
                        },
                    )
                    Spacer(Modifier.height(8.dp))
                    LabeledSlider(
                        label = "Gain",
                        valueText = "${"%+.1f".format(selectedBand.gainDb)} dB",
                        value = selectedBand.gainDb,
                        valueRange = -12f..12f,
                        onValueChange = { g ->
                            val snapped = (g * 10f).toInt() / 10f
                            onUpdateBand(selectedBand.index, null, snapped, null, null)
                        },
                    )
                    Spacer(Modifier.height(8.dp))
                    LabeledSlider(
                        label = "Q Factor",
                        valueText = "%.3f".format(selectedBand.qFactor),
                        value = selectedBand.qFactor,
                        valueRange = 0.2f..10f,
                        onValueChange = { q ->
                            onUpdateBand(selectedBand.index, null, null, q, null)
                        },
                    )
                }

                ExpressivePillItem(
                    position = 1,
                    totalCount = 2,
                    onClick = { onSetAutoPreGain(!state.peq.autoPreGain) },
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Column(modifier = Modifier.weight(1f).padding(end = 12.dp)) {
                            Text("Auto Pre-Gain", style = MaterialTheme.typography.titleMedium)
                            Text(
                                "Prevents clipping (-(peak + 0.2) dB)",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                        ExpressiveSwitch(
                            checked = state.peq.autoPreGain,
                            onCheckedChange = onSetAutoPreGain,
                        )
                    }
                    AnimatedVisibility(
                        visible = !state.peq.autoPreGain,
                        enter = expandVertically(MaterialTheme.motionScheme.defaultSpatialSpec()) +
                            fadeIn(MaterialTheme.motionScheme.fastEffectsSpec()),
                        exit = shrinkVertically(MaterialTheme.motionScheme.defaultSpatialSpec()) +
                            fadeOut(MaterialTheme.motionScheme.fastEffectsSpec()),
                    ) {
                        Column {
                            Spacer(Modifier.height(10.dp))
                            LabeledSlider(
                                label = "Manual Pre-Gain",
                                valueText = "${"%+.1f".format(state.peq.preGainDb)} dB",
                                value = state.peq.preGainDb,
                                valueRange = -12f..0f,
                                onValueChange = { onSetManualPreGain((it * 10f).toInt() / 10f) },
                            )
                        }
                    }
                }
            }
        }

        // Reactive Expressive Action Buttons
        item {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                ExpressiveActionButton(
                    onClick = onApply,
                    style = ExpressiveButtonStyle.PRIMARY,
                    enabled = !state.isBusy,
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Icon(Icons.Rounded.Check, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(8.dp))
                    Text(
                        if (state.activeProfile == DeviceProfile.JBL_TUNE_520BT) {
                            "Apply Custom EQ to JBL 520BT"
                        } else {
                            "Apply Custom PEQ to Earbuds"
                        },
                        style = MaterialTheme.typography.labelLarge,
                    )
                }
                ExpressiveActionButton(
                    onClick = {
                        val clip = clipboard.getText()?.text.orEmpty()
                        if (clip.contains("Filter", ignoreCase = true) && onImportAutoEq(clip)) {
                            Toast.makeText(context, "Imported full EQ from SquigNative clipboard!", Toast.LENGTH_SHORT).show()
                        } else {
                            val launch = context.packageManager.getLaunchIntentForPackage("dev.squignative.app")
                            if (launch != null) {
                                Toast.makeText(context, "Opening SquigNative — tap Copy or Send to SpaceTravel Link", Toast.LENGTH_SHORT).show()
                                context.startActivity(launch)
                            } else {
                                showImportDialog = true
                            }
                        }
                    },
                    style = ExpressiveButtonStyle.TONAL,
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Icon(Icons.Rounded.FileUpload, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(8.dp))
                    Text("1-Click Import from SquigNative", style = MaterialTheme.typography.labelLarge)
                }
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    ExpressiveActionButton(
                        onClick = { showImportDialog = true },
                        style = ExpressiveButtonStyle.OUTLINED,
                        modifier = Modifier.weight(1f),
                    ) {
                        Icon(Icons.Rounded.FileUpload, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("Paste APO", style = MaterialTheme.typography.labelLarge)
                    }
                    ExpressiveActionButton(
                        onClick = { clipboard.setText(AnnotatedString(onExportAutoEq())) },
                        style = ExpressiveButtonStyle.OUTLINED,
                        modifier = Modifier.weight(1f),
                    ) {
                        Icon(Icons.Rounded.ContentCopy, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("Copy APO", style = MaterialTheme.typography.labelLarge)
                    }
                }
                ExpressiveActionButton(
                    onClick = onResetFlat,
                    style = ExpressiveButtonStyle.OUTLINED,
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Icon(Icons.Rounded.RestartAlt, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(6.dp))
                    Text("Reset Flat (0 dB)", style = MaterialTheme.typography.labelLarge)
                }
            }
        }
    }

    if (showImportDialog) {
        AlertDialog(
            onDismissRequest = { showImportDialog = false },
            title = { Text("Paste AutoEQ / Squiglink Filters") },
            text = {
                OutlinedTextField(
                    value = importText,
                    onValueChange = { importText = it },
                    placeholder = { Text("Filter 1: ON PK Fc 100 Hz Gain +2.5 dB Q 1.0") },
                    minLines = 5,
                    maxLines = 8,
                    modifier = Modifier.fillMaxWidth(),
                )
            },
            confirmButton = {
                Button(onClick = {
                    if (onImportAutoEq(importText)) {
                        showImportDialog = false
                        importText = ""
                    }
                }) {
                    Text("Import")
                }
            },
            dismissButton = {
                TextButton(onClick = { showImportDialog = false }) { Text("Cancel") }
            },
        )
    }
}

@Composable
private fun LabeledSlider(
    label: String,
    valueText: String,
    value: Float,
    valueRange: ClosedFloatingPointRange<Float>,
    onValueChange: (Float) -> Unit,
) {
    Column {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(label, style = MaterialTheme.typography.labelLarge)
            Surface(
                shape = CircleShape,
                color = MaterialTheme.colorScheme.surfaceContainerHigh,
            ) {
                Text(
                    text = valueText,
                    style = MaterialTheme.typography.labelMedium,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 3.dp),
                )
            }
        }
        Slider(value = value, onValueChange = onValueChange, valueRange = valueRange)
    }
}

@Composable
private fun PeqResponseGraph(
    bands: List<PeqBand>,
    selectedBandIndex: Int,
    modifier: Modifier = Modifier,
) {
    val curveColor = MaterialTheme.colorScheme.primary
    val nodeColor = MaterialTheme.colorScheme.secondary
    val gridColor = MaterialTheme.colorScheme.outlineVariant
    val freqs = remember { PeqCodec.logFrequencies(120) }

    Canvas(modifier = modifier) {
        val w = size.width
        val h = size.height
        val minLog = ln(20.0)
        val maxLog = ln(20_000.0)

        fun freqToX(f: Double): Float = (((ln(f) - minLog) / (maxLog - minLog)) * w).toFloat()
        fun dbToY(db: Double): Float = (h * 0.5 - (db / 15.0) * (h * 0.45)).toFloat().coerceIn(4f, h - 4f)

        // Horizontal dB lines (-12, -6, 0, +6, +12)
        listOf(-12.0, -6.0, 0.0, 6.0, 12.0).forEach { db ->
            val y = dbToY(db)
            drawLine(
                color = if (db == 0.0) gridColor else gridColor.copy(alpha = 0.45f),
                start = Offset(0f, y),
                end = Offset(w, y),
                strokeWidth = if (db == 0.0) 2.5f else 1f,
            )
        }

        // Vertical log decade lines
        listOf(50.0, 100.0, 500.0, 1000.0, 5000.0, 10_000.0).forEach { f ->
            val x = freqToX(f)
            drawLine(color = gridColor.copy(alpha = 0.35f), start = Offset(x, 0f), end = Offset(x, h), strokeWidth = 1f)
        }

        // Combined RBJ biquad curve
        val path = Path()
        freqs.forEachIndexed { idx, f ->
            val x = freqToX(f)
            val y = dbToY(PeqCodec.evaluateResponseDb(bands, f))
            if (idx == 0) path.moveTo(x, y) else path.lineTo(x, y)
        }
        drawPath(path = path, color = curveColor, style = Stroke(width = 5f, cap = StrokeCap.Round))

        // Band nodes
        bands.forEach { b ->
            val cx = freqToX(b.frequencyHz.toDouble())
            val cy = dbToY(b.gainDb.toDouble())
            val isSelected = b.index == selectedBandIndex
            drawCircle(
                color = if (isSelected) curveColor else nodeColor,
                radius = if (isSelected) 11f else 7f,
                center = Offset(cx, cy),
            )
        }
    }
}
