package com.skray9403.spacetravellink.ui.screens

import androidx.compose.foundation.layout.Arrangement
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
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.AssistChip
import androidx.compose.material3.Button
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ElevatedCard
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.unit.dp
import com.skray9403.spacetravellink.protocol.DeviceProfile
import com.skray9403.spacetravellink.protocol.DeviceUiState
import com.skray9403.spacetravellink.protocol.GaiaConstants
import com.skray9403.spacetravellink.protocol.GaiaLogEntry
import com.skray9403.spacetravellink.protocol.hexToByteArrayOrNull

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun GaiaDebugScreen(
    state: DeviceUiState,
    logs: List<GaiaLogEntry>,
    onSendRaw: (Int, Int, ByteArray) -> Unit,
    modifier: Modifier = Modifier,
) {
    var featureHex by remember { mutableStateOf("0F") }
    var cmdHex by remember { mutableStateOf("01") }
    var payloadHex by remember { mutableStateOf("") }

    LazyColumn(
        modifier = modifier.fillMaxSize().statusBarsPadding().navigationBarsPadding(),
        contentPadding = PaddingValues(top = 24.dp, bottom = 104.dp, start = 16.dp, end = 16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        item {
            ElevatedCard(
                shape = MaterialTheme.shapes.large,
                colors = CardDefaults.elevatedCardColors(
                    containerColor = MaterialTheme.colorScheme.surfaceContainerLow,
                ),
                modifier = Modifier.fillMaxWidth(),
            ) {
                Column(modifier = Modifier.padding(18.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    Text(if (state.activeProfile == DeviceProfile.JBL_TUNE_520BT) "JBL Protocol 3 Raw Probe" else "GAIA v3 Raw Probe", style = MaterialTheme.typography.titleMedium)
                    Text(
                        if (state.activeProfile == DeviceProfile.JBL_TUNE_520BT) "Send Harman Protocol 3 frames (AA <cmd> <len> <payload>) over BLE GATT. Enter cmd in the first box; factory reset (0x95) is permanently blocked." else "Send any GAIA v3 command frame directly to verify DAC_GAIN (0x0F), ONEBRINGTWO (0x14), or VOICE (0x0E) on your earbuds.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        OutlinedTextField(
                            value = featureHex,
                            onValueChange = { featureHex = it.take(2) },
                            label = { Text("Feature (hex)") },
                            singleLine = true,
                            modifier = Modifier.weight(1f),
                        )
                        OutlinedTextField(
                            value = cmdHex,
                            onValueChange = { cmdHex = it.take(2) },
                            label = { Text("Cmd (hex)") },
                            singleLine = true,
                            modifier = Modifier.weight(1f),
                        )
                    }
                    OutlinedTextField(
                        value = payloadHex,
                        onValueChange = { payloadHex = it },
                        label = { Text("Payload (hex bytes, optional)") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth(),
                    )
                    Button(
                        onClick = {
                            val f = featureHex.toIntOrNull(16) ?: return@Button
                            val c = cmdHex.toIntOrNull(16) ?: return@Button
                            val p = payloadHex.hexToByteArrayOrNull() ?: return@Button
                            onSendRaw(f, c, p)
                        },
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Text(if (state.activeProfile == DeviceProfile.JBL_TUNE_520BT) "Send JBL P3 Frame" else "Send GAIA v3 Frame")
                    }
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        AssistChip(onClick = { onSendRaw(0x00, 0x01, ByteArray(0)) }, label = { Text("Features") })
                        AssistChip(onClick = { onSendRaw(0x0D, 0x01, ByteArray(0)) }, label = { Text("Battery") })
                        AssistChip(onClick = { onSendRaw(0x08, 0x03, ByteArray(0)) }, label = { Text("ANC Get") })
                        AssistChip(onClick = { onSendRaw(0x05, 0x05, byteArrayOf(0, 4)) }, label = { Text("PEQ Get") })
                        AssistChip(onClick = { onSendRaw(0x0F, 0x01, ByteArray(0)) }, label = { Text("Probe 0x0F") })
                        AssistChip(onClick = { onSendRaw(0x14, 0x01, ByteArray(0)) }, label = { Text("Probe 0x14") })
                    }
                }
            }
        }

        if (state.supportedFeatures.isNotEmpty()) {
            item {
                Surface(
                    shape = MaterialTheme.shapes.medium,
                    color = MaterialTheme.colorScheme.surfaceContainer,
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        Text("Enumerated Features (${state.supportedFeatures.size})", style = MaterialTheme.typography.titleSmall)
                        state.supportedFeatures.forEach { (id, ver) ->
                            Text(
                                text = "0x%02X · %s (v%d)".format(id, GaiaConstants.Feature.label(id), ver),
                                style = MaterialTheme.typography.bodySmall,
                                fontFamily = FontFamily.Monospace,
                            )
                        }
                    }
                }
            }
        }

        item {
            Text("Packet Trace (${logs.size})", style = MaterialTheme.typography.titleMedium)
        }

        items(logs) { log ->
            Surface(
                shape = MaterialTheme.shapes.small,
                color = MaterialTheme.colorScheme.surfaceContainerLow,
                modifier = Modifier.fillMaxWidth(),
            ) {
                Column(modifier = Modifier.padding(12.dp)) {
                    Text(
                        text = "[${log.direction}] ${log.summary}",
                        style = MaterialTheme.typography.labelMedium,
                        color = if (log.direction == "TX") MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.secondary,
                    )
                    if (log.hex.isNotEmpty()) {
                        Spacer(Modifier.height(4.dp))
                        Text(
                            text = log.hex,
                            style = MaterialTheme.typography.bodySmall,
                            fontFamily = FontFamily.Monospace,
                        )
                    }
                }
            }
        }
    }
}
