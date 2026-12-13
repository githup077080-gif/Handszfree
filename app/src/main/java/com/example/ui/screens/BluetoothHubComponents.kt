package com.example.ui.screens

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.BatteryChargingFull
import androidx.compose.material.icons.filled.BluetoothConnected
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.Headphones
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.Link
import androidx.compose.material.icons.filled.LinkOff
import androidx.compose.material.icons.filled.Science
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.SettingsBluetooth
import androidx.compose.material.icons.filled.SignalCellularAlt
import androidx.compose.material.icons.filled.SpeakerGroup
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.AssistChip
import androidx.compose.material3.Checkbox
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import com.example.bluetooth.AudioOutputRoute
import com.example.bluetooth.BatteryReading
import com.example.bluetooth.BluetoothAudioDevice
import com.example.bluetooth.BluetoothCodecReport
import com.example.bluetooth.BluetoothTransportType
import com.example.bluetooth.MultiOutputState
import com.example.bluetooth.SignalQualityTier
import com.example.data.local.BluetoothDeviceHistoryEntity
import com.example.data.local.BluetoothTelemetryEntity
import com.example.ui.components.GlassCard
import com.example.ui.components.ProvenanceBadge
import com.example.ui.i18n.LocalHeisStrings
import com.example.ui.theme.AmberCaution
import com.example.ui.theme.EmeraldSignal
import java.text.DateFormat
import java.util.Date

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun BluetoothDeviceStage2Card(
    device: BluetoothAudioDevice,
    onIdentify: () -> Unit,
    onDiagnose: () -> Unit,
    onPair: () -> Unit,
    onConnectBleGatt: () -> Unit,
    onDisconnectBleGatt: () -> Unit,
    onProbeBattery: () -> Unit,
    onOpenDetails: () -> Unit,
    onForgetOrSettings: () -> Unit
) {
    val s = LocalHeisStrings.current
    GlassCard(
        highlighted = device.isActiveAudioRoute || device.isConnected,
        accentColor = if (device.isConnected) EmeraldSignal else MaterialTheme.colorScheme.primary
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Icon(
                imageVector = if (device.isConnected) Icons.Default.BluetoothConnected else Icons.Default.Headphones,
                contentDescription = null,
                tint = if (device.isConnected) EmeraldSignal else MaterialTheme.colorScheme.primary,
                modifier = Modifier.size(28.dp)
            )
            Spacer(modifier = Modifier.width(12.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(device.name, style = MaterialTheme.typography.titleMedium)
                Text(
                    text = "${device.deviceTypeLabel} · ${device.address}",
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                if (device.vendorHint != "Unknown Vendor") {
                    Text(
                        text = "${device.vendorHint} · ${device.transportType.label}",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.primary
                    )
                }
            }
            ProvenanceBadge(
                label = when {
                    device.isActiveAudioRoute -> "ACTIVE"
                    device.isConnected -> "CONNECTED"
                    device.isPaired -> "PAIRED"
                    else -> "DISCOVERED"
                },
                isVerified = device.isConnected || device.isActiveAudioRoute,
                isUnknown = !device.isPaired
            )
        }

        Spacer(modifier = Modifier.height(10.dp))
        FlowRow(
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            val batteryText = when (val br = device.batteryReading) {
                is BatteryReading.Available -> {
                    val components = listOfNotNull(
                        br.leftPercent?.let { "L:$it%" },
                        br.rightPercent?.let { "R:$it%" },
                        br.casePercent?.let { "C:$it%" }
                    ).joinToString(" ")
                    if (components.isNotEmpty()) {
                        "${s.batteryLabel}: ${br.percent}% ($components · ${br.source.label})"
                    } else {
                        "${s.batteryLabel}: ${br.percent}% (${br.source.label})"
                    }
                }
                is BatteryReading.Unavailable -> "${s.batteryLabel}: ${s.batteryUnavailable}"
            }
            AssistChip(
                onClick = onProbeBattery,
                leadingIcon = {
                    Icon(Icons.Default.BatteryChargingFull, contentDescription = null, modifier = Modifier.size(16.dp))
                },
                label = { Text(batteryText, style = MaterialTheme.typography.labelMedium) }
            )

            val signalText = device.signalTelemetry.rssiDbm?.let { rssi ->
                "${s.signalLabel}: $rssi dBm (${device.signalTelemetry.qualityTier.label})"
            } ?: "${s.signalLabel}: ${device.signalTelemetry.qualityTier.label}"

            AssistChip(
                onClick = {},
                enabled = false,
                leadingIcon = {
                    Icon(Icons.Default.SignalCellularAlt, contentDescription = null, modifier = Modifier.size(16.dp))
                },
                label = { Text(signalText, style = MaterialTheme.typography.labelMedium) }
            )

            AssistChip(
                onClick = {},
                enabled = false,
                label = { Text(device.transportType.label, style = MaterialTheme.typography.labelSmall) }
            )

            if (device.supportsLeAudio) {
                AssistChip(
                    onClick = {},
                    enabled = false,
                    label = { Text("LE Audio", style = MaterialTheme.typography.labelMedium) }
                )
            }
        }

        Spacer(modifier = Modifier.height(10.dp))
        FlowRow(
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            if (!device.isPaired) {
                FilledTonalButton(
                    onClick = onPair,
                    modifier = Modifier.testTag("pair_device_btn_${device.address}")
                ) {
                    Icon(Icons.Default.Link, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(s.pairAction)
                }
            }

            if (device.transportType != BluetoothTransportType.OS_AUDIO_ROUTE) {
                if (device.isGattConnected) {
                    OutlinedButton(onClick = onDisconnectBleGatt) {
                        Icon(Icons.Default.LinkOff, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("Close BLE")
                    }
                } else {
                    OutlinedButton(onClick = onConnectBleGatt) {
                        Icon(Icons.Default.Link, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(s.gattProbeAction)
                    }
                }
            }

            OutlinedButton(onClick = onOpenDetails) {
                Icon(Icons.Default.Info, contentDescription = null, modifier = Modifier.size(16.dp))
                Spacer(modifier = Modifier.width(6.dp))
                Text(s.detailsAction)
            }

            OutlinedButton(onClick = onForgetOrSettings) {
                Icon(Icons.Default.SettingsBluetooth, contentDescription = null, modifier = Modifier.size(16.dp))
                Spacer(modifier = Modifier.width(6.dp))
                Text(s.forgetSettingsAction)
            }

            FilledTonalButton(onClick = onIdentify) {
                Icon(Icons.Default.Search, contentDescription = null, modifier = Modifier.size(16.dp))
                Spacer(modifier = Modifier.width(6.dp))
                Text(s.identifyAction)
            }

            FilledTonalButton(onClick = onDiagnose) {
                Icon(Icons.Default.Science, contentDescription = null, modifier = Modifier.size(16.dp))
                Spacer(modifier = Modifier.width(6.dp))
                Text(s.labAction)
            }
        }
    }
}

@Composable
fun AudioOutputsAndMultiDeviceCard(
    outputs: List<AudioOutputRoute>,
    multiOutputState: MultiOutputState?,
    codecReport: BluetoothCodecReport?,
    onSelectCommRoute: (Int) -> Unit,
    onToggleMultiOutput: (Int) -> Unit,
    onOpenBtSettings: () -> Unit
) {
    val s = LocalHeisStrings.current
    GlassCard {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Icon(Icons.Default.SpeakerGroup, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
            Spacer(modifier = Modifier.width(8.dp))
            Text(s.availableAudioOutputs, style = MaterialTheme.typography.titleMedium)
        }
        Spacer(modifier = Modifier.height(8.dp))

        if (multiOutputState != null) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text("Simultaneous Multi-Output", style = MaterialTheme.typography.labelLarge)
                ProvenanceBadge(
                    label = if (multiOutputState.simultaneousPlaybackSupported) "SUPPORTED" else "SINGLE ROUTE",
                    isVerified = multiOutputState.simultaneousPlaybackSupported,
                    isUnknown = !multiOutputState.simultaneousPlaybackSupported
                )
            }
            Spacer(modifier = Modifier.height(4.dp))
            Text(
                text = multiOutputState.explanation,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Spacer(modifier = Modifier.height(8.dp))
        }

        if (outputs.isEmpty()) {
            Text(
                text = "No audio output routes reported by AudioManager.",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        } else {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                outputs.forEach { route ->
                    val isSelectedMulti = multiOutputState?.selectedOutputIds?.contains(route.id) == true
                    Surface(
                        shape = MaterialTheme.shapes.medium,
                        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 12.dp, vertical = 10.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            if (multiOutputState?.simultaneousPlaybackSupported == true) {
                                Checkbox(
                                    checked = isSelectedMulti,
                                    onCheckedChange = { onToggleMultiOutput(route.id) }
                                )
                            } else if (route.isActiveMediaOrComm) {
                                Icon(
                                    Icons.Default.CheckCircle,
                                    contentDescription = "Active output",
                                    tint = EmeraldSignal,
                                    modifier = Modifier.size(18.dp)
                                )
                                Spacer(modifier = Modifier.width(8.dp))
                            }

                            Column(modifier = Modifier.weight(1f)) {
                                Text(route.name, style = MaterialTheme.typography.titleSmall)
                                val rates = if (route.sampleRatesHz.isNotEmpty()) {
                                    route.sampleRatesHz.joinToString("/") { "${it / 1000}k" }
                                } else {
                                    "OS default"
                                }
                                Text(
                                    text = "${route.typeLabel} · $rates · ${route.encodings.take(3).joinToString()}",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }

                            if (route.isBluetooth && !route.isActiveMediaOrComm) {
                                TextButton(onClick = { onSelectCommRoute(route.id) }) {
                                    Text("Route")
                                }
                            }
                        }
                    }
                }
            }
        }

        if (codecReport != null) {
            Spacer(modifier = Modifier.height(12.dp))
            Text(s.supportedCodecsLabel, style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.primary)
            Spacer(modifier = Modifier.height(4.dp))
            if (codecReport.supportedA2dpCodecs.isNotEmpty()) {
                Text(
                    text = "OS A2DP Codecs: ${codecReport.supportedA2dpCodecs.joinToString(", ")}",
                    style = MaterialTheme.typography.bodySmall
                )
            }
            Text(
                text = codecReport.hardwareLimitationNote,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Spacer(modifier = Modifier.height(6.dp))
            OutlinedButton(onClick = onOpenBtSettings) {
                Icon(Icons.Default.SettingsBluetooth, contentDescription = null, modifier = Modifier.size(16.dp))
                Spacer(modifier = Modifier.width(6.dp))
                Text(s.openBtSettings)
            }
        }
    }
}

@Composable
fun BluetoothDeviceDetailsDialog(
    device: BluetoothAudioDevice,
    onDismiss: () -> Unit
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(device.name) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Text("Address: ${device.address}", style = MaterialTheme.typography.bodyMedium)
                Text("Vendor Hint: ${device.vendorHint}", style = MaterialTheme.typography.bodyMedium)
                Text("Transport: ${device.transportType.label}", style = MaterialTheme.typography.bodyMedium)
                Text("Device Type: ${device.deviceTypeLabel} (${device.majorDeviceClass})", style = MaterialTheme.typography.bodyMedium)
                Text("Bond / Link: ${device.bondStateLabel} · ${if (device.isConnected) "Connected" else "Disconnected"}", style = MaterialTheme.typography.bodyMedium)
                val batDetail = when (val br = device.batteryReading) {
                    is BatteryReading.Available -> {
                        val parts = listOfNotNull(
                            br.leftPercent?.let { "Left: $it%" },
                            br.rightPercent?.let { "Right: $it%" },
                            br.casePercent?.let { "Case: $it%" }
                        ).joinToString(" · ")
                        if (parts.isNotEmpty()) {
                            "${br.percent}% ($parts) via ${br.source.label}"
                        } else {
                            "${br.percent}% via ${br.source.label}"
                        }
                    }
                    is BatteryReading.Unavailable -> "Unavailable (profile not exposed by device/OS)"
                }
                Text("Battery: $batDetail", style = MaterialTheme.typography.bodyMedium)
                val rssiDetail = device.signalTelemetry.rssiDbm?.let {
                    "$it dBm (${device.signalTelemetry.qualityTier.label}) — ${device.signalTelemetry.proximityNote}"
                } ?: "Unavailable (${device.signalTelemetry.proximityNote})"
                Text("Signal RSSI: $rssiDetail", style = MaterialTheme.typography.bodyMedium)
                if (device.sampleRatesHz.isNotEmpty()) {
                    Text("Sample Rates: ${device.sampleRatesHz.joinToString { "$it Hz" }}", style = MaterialTheme.typography.bodySmall)
                }
                if (device.serviceUuids.isNotEmpty()) {
                    Text(
                        text = "BLE UUIDs: ${device.serviceUuids.take(4).joinToString { it.take(8) }}",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        },
        confirmButton = {
            TextButton(onClick = onDismiss) {
                Text("Close")
            }
        }
    )
}

@Composable
fun DeviceHistoryRowCard(
    entry: BluetoothDeviceHistoryEntity,
    onDelete: () -> Unit
) {
    val dateText = remember(entry.lastSeenAtMs) {
        DateFormat.getDateTimeInstance(DateFormat.SHORT, DateFormat.SHORT).format(Date(entry.lastSeenAtMs))
    }
    GlassCard(contentPadding = 12.dp) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(entry.name, style = MaterialTheme.typography.titleSmall)
                Text(
                    text = "${entry.address} · ${entry.transportType} · ${if (entry.isPaired) "Paired" else "Unpaired"}",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                val extras = listOfNotNull(
                    entry.lastBatteryPercent?.let { "Bat $it%" },
                    entry.lastRssiDbm?.let { "RSSI $it dBm" },
                    dateText
                ).joinToString(" · ")
                Text(extras, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.primary)
            }
            IconButton(onClick = onDelete) {
                Icon(Icons.Default.DeleteOutline, contentDescription = LocalHeisStrings.current.delete)
            }
        }
    }
}

@Composable
fun TelemetryEventRowCard(log: BluetoothTelemetryEntity) {
    val timeText = remember(log.timestampMs) {
        DateFormat.getTimeInstance(DateFormat.SHORT).format(Date(log.timestampMs))
    }
    Surface(
        shape = MaterialTheme.shapes.medium,
        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.35f),
        modifier = Modifier.fillMaxWidth()
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text("${log.eventType} · ${log.deviceName}", style = MaterialTheme.typography.labelMedium)
                Text(
                    text = log.detail.ifBlank { log.deviceAddress },
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            Text(timeText, style = MaterialTheme.typography.labelSmall, color = AmberCaution)
        }
    }
}
