package com.skray9403.spacetravellink.ui.screens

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
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.FileUpload
import androidx.compose.material.icons.rounded.RestartAlt
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ElevatedCard
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Slider
import androidx.compose.material3.Switch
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
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.unit.dp
import com.skray9403.spacetravellink.protocol.DeviceProfile
import com.skray9403.spacetravellink.protocol.DeviceUiState
import com.skray9403.spacetravellink.protocol.EqFilterType
import com.skray9403.spacetravellink.protocol.PeqBand
import com.skray9403.spacetravellink.protocol.PeqCodec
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

    val bands = state.peq.bands
    val selectedBand = bands.getOrNull(selectedBandIndex) ?: bands.first()

    LazyColumn(
        modifier = modifier.fillMaxSize().statusBarsPadding().navigationBarsPadding(),
        contentPadding = PaddingValues(top = 72.dp, bottom = 104.dp, start = 16.dp, end = 16.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        // Frequency Response Canvas
        item {
            ElevatedCard(
                shape = MaterialTheme.shapes.extraLarge,
                colors = CardDefaults.elevatedCardColors(
                    containerColor = MaterialTheme.colorScheme.surfaceContainer,
                ),
                modifier = Modifier.fillMaxWidth(),
            ) {
                Column(modifier = Modifier.padding(18.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text("5-Band Parametric EQ", style = MaterialTheme.typography.titleLarge)
                        Text(
                            text = "Pre ${"%.1f".format(state.peq.preGainDb)} dB",
                            style = MaterialTheme.typography.labelLarge,
                            color = MaterialTheme.colorScheme.primary,
                        )
                    }
                    Spacer(Modifier.height(12.dp))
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

        // Band Selector Chips
        item {
            LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                items(bands, key = { it.index }) { band ->
                    val freqLabel = if (band.frequencyHz >= 1000) {
                        "${"%.1f".format(band.frequencyHz / 1000f)}k"
                    } else {
                        "${band.frequencyHz}"
                    }
                    FilterChip(
                        selected = band.index == selectedBandIndex,
                        onClick = { selectedBandIndex = band.index },
                        label = { Text("B${band.index + 1} · $freqLabel · ${"%+.1f".format(band.gainDb)}dB") },
                    )
                }
            }
        }

        // Selected Band Controls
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
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text("Band ${selectedBand.index + 1} Parameters", style = MaterialTheme.typography.titleMedium)
                        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            EqFilterType.entries.forEach { ft ->
                                FilterChip(
                                    selected = selectedBand.filterType == ft,
                                    onClick = { onUpdateBand(selectedBand.index, null, null, null, ft) },
                                    label = { Text(ft.shortLabel) },
                                )
                            }
                        }
                    }

                    // Frequency (log slider 20..20000)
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

                    // Gain (-12..+12 dB)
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

                    // Q Factor (0.2..10.0)
                    LabeledSlider(
                        label = "Q Factor",
                        valueText = "%.3f".format(selectedBand.qFactor),
                        value = selectedBand.qFactor,
                        valueRange = 0.2f..10f,
                        onValueChange = { q ->
                            onUpdateBand(selectedBand.index, null, null, q, null)
                        },
                    )

                    // Auto Pre-Gain
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Column {
                            Text("Auto Pre-Gain", style = MaterialTheme.typography.titleSmall)
                            Text(
                                "Prevents clipping (-(peak + 0.2) dB)",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                        Switch(
                            checked = state.peq.autoPreGain,
                            onCheckedChange = onSetAutoPreGain,
                        )
                    }
                    if (!state.peq.autoPreGain) {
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

        // Actions: Apply / Reset / AutoEQ Import & Export
        item {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Button(
                    onClick = onApply,
                    enabled = !state.isBusy,
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Icon(Icons.Rounded.Check, contentDescription = null)
                    Spacer(Modifier.width(8.dp))
                    Text(if (state.activeProfile == DeviceProfile.JBL_TUNE_520BT) "Apply Custom EQ to JBL 520BT (P3 0x41)" else "Apply Custom PEQ to Earbuds (0x3F)")
                }
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    FilledTonalButton(
                        onClick = { showImportDialog = true },
                        modifier = Modifier.weight(1f),
                    ) {
                        Icon(Icons.Rounded.FileUpload, contentDescription = null)
                        Spacer(Modifier.width(6.dp))
                        Text("Import AutoEQ")
                    }
                    OutlinedButton(
                        onClick = { clipboard.setText(AnnotatedString(onExportAutoEq())) },
                        modifier = Modifier.weight(1f),
                    ) {
                        Icon(Icons.Rounded.ContentCopy, contentDescription = null)
                        Spacer(Modifier.width(6.dp))
                        Text("Copy APO")
                    }
                }
                OutlinedButton(
                    onClick = onResetFlat,
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Icon(Icons.Rounded.RestartAlt, contentDescription = null)
                    Spacer(Modifier.width(6.dp))
                    Text("Reset Flat (0 dB)")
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
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
            Text(label, style = MaterialTheme.typography.labelLarge)
            Text(valueText, style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.primary)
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
