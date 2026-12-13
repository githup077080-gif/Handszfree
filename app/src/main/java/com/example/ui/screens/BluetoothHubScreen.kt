package com.example.ui.screens

import android.content.Intent
import android.provider.Settings
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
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
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.BluetoothSearching
import androidx.compose.material.icons.filled.Bluetooth
import androidx.compose.material.icons.filled.BluetoothDisabled
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.LocationOn
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.SettingsBluetooth
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.R
import com.example.bluetooth.BluetoothAdapterState
import com.example.bluetooth.BluetoothAudioDevice
import com.example.bluetooth.BluetoothManager
import com.example.bluetooth.BluetoothScanMode
import com.example.bluetooth.BluetoothScanState
import com.example.bluetooth.ConnectionActionResult
import com.example.data.local.IdentifiedDeviceEntity
import com.example.ui.HendzfreeViewModel
import com.example.ui.components.GlassCard
import com.example.ui.components.ProvenanceBadge
import com.example.ui.components.SectionHeader
import com.example.ui.i18n.AppLanguage
import com.example.ui.i18n.LocalHeisStrings
import com.example.ui.theme.AmberCaution

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun BluetoothHubScreen(
    viewModel: HendzfreeViewModel,
    bluetoothManager: BluetoothManager,
    onNavigateIdentify: () -> Unit,
    onNavigateLab: () -> Unit,
    modifier: Modifier = Modifier
) {
    val s = LocalHeisStrings.current
    val context = LocalContext.current
    val settings by viewModel.userSettings.collectAsStateWithLifecycle()
    val pairedDevices by viewModel.pairedAndConnectedDevices.collectAsStateWithLifecycle()
    val nearbyDevices by viewModel.nearbyDevices.collectAsStateWithLifecycle()
    val scanState by viewModel.scanState.collectAsStateWithLifecycle()
    val selectedScanMode by viewModel.selectedScanMode.collectAsStateWithLifecycle()
    val adapterState by viewModel.adapterState.collectAsStateWithLifecycle()
    val permissionState by viewModel.permissionState.collectAsStateWithLifecycle()
    val capabilities by viewModel.hardwareCapabilities.collectAsStateWithLifecycle()
    val audioOutputs by viewModel.audioOutputs.collectAsStateWithLifecycle()
    val actionFeedback by viewModel.btActionFeedback.collectAsStateWithLifecycle()
    val deviceHistory by viewModel.bluetoothDeviceHistory.collectAsStateWithLifecycle()
    val telemetryLogs by viewModel.bluetoothTelemetryLogs.collectAsStateWithLifecycle()
    val lockerDevices by viewModel.savedIdentifiedDevices.collectAsStateWithLifecycle()

    var inspectedDevice by remember { mutableStateOf<BluetoothAudioDevice?>(null) }

    val btPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestMultiplePermissions()
    ) {
        viewModel.refreshBluetoothHardware()
    }

    val isScanning = scanState is BluetoothScanState.Scanning

    Box(modifier = modifier.fillMaxSize(), contentAlignment = Alignment.TopCenter) {
        LazyColumn(
            modifier = Modifier
                .widthIn(max = 760.dp)
                .fillMaxSize(),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            item {
                GlassCard(highlighted = true, contentPadding = 0.dp) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(145.dp)
                    ) {
                        Image(
                            painter = painterResource(id = R.drawable.img_acoustic_lab_hero_1797132005146),
                            contentDescription = s.hubHeaderSubtitle,
                            modifier = Modifier
                                .fillMaxSize()
                                .clip(MaterialTheme.shapes.large),
                            contentScale = ContentScale.Crop
                        )
                        Box(
                            modifier = Modifier
                                .fillMaxSize()
                                .background(
                                    Brush.verticalGradient(
                                        listOf(Color(0x44070B12), Color(0xE6070B12))
                                    )
                                )
                        )
                        Column(
                            modifier = Modifier
                                .align(Alignment.BottomStart)
                                .padding(16.dp)
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    text = s.activeAudioRoute.uppercase(),
                                    style = MaterialTheme.typography.labelMedium,
                                    color = MaterialTheme.colorScheme.primary
                                )
                                ProvenanceBadge(
                                    label = if (adapterState == BluetoothAdapterState.ON) "BT ON" else s.btAdapterOffBadge,
                                    isVerified = adapterState == BluetoothAdapterState.ON,
                                    isUnknown = adapterState != BluetoothAdapterState.ON
                                )
                            }
                            Spacer(modifier = Modifier.height(2.dp))
                            Text(
                                text = capabilities.activeRouteName,
                                style = MaterialTheme.typography.headlineSmall,
                                color = Color.White
                            )
                            Text(
                                text = "${capabilities.activeRouteType} · ${capabilities.activeCodecHint}",
                                style = MaterialTheme.typography.bodyMedium,
                                color = Color(0xFFCBD5E1)
                            )
                        }
                    }
                    Column(
                        modifier = Modifier.padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Text(s.leAudioStatus, style = MaterialTheme.typography.labelLarge)
                            Text(
                                text = capabilities.leAudioUnicastSupported,
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.primary
                            )
                        }
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Text("Auracast Broadcast", style = MaterialTheme.typography.bodyMedium)
                            Text(
                                text = capabilities.leAudioBroadcastSupported,
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }
            }

            if (adapterState != BluetoothAdapterState.ON) {
                item {
                    GlassCard(accentColor = AmberCaution, highlighted = true) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(Icons.Default.BluetoothDisabled, contentDescription = null, tint = AmberCaution)
                            Spacer(modifier = Modifier.width(10.dp))
                            Text(s.btDisabledTitle, style = MaterialTheme.typography.titleMedium)
                        }
                        Spacer(modifier = Modifier.height(6.dp))
                        Text(
                            text = "${s.btDisabledDesc} (${adapterState.label})",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Spacer(modifier = Modifier.height(10.dp))
                        OutlinedButton(onClick = { viewModel.openSystemBluetoothSettings() }) {
                            Icon(Icons.Default.SettingsBluetooth, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(s.openBtSettings)
                        }
                    }
                }
            }

            if (!permissionState.hasConnectPermission || !permissionState.hasScanPermission) {
                item {
                    GlassCard(accentColor = MaterialTheme.colorScheme.secondary, highlighted = true) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(Icons.Default.Bluetooth, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                            Spacer(modifier = Modifier.width(10.dp))
                            Text(s.btPermissionsCardTitle, style = MaterialTheme.typography.titleMedium)
                        }
                        Spacer(modifier = Modifier.height(6.dp))
                        Text(
                            text = s.btPermissionsCardDesc,
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Spacer(modifier = Modifier.height(10.dp))
                        Button(
                            onClick = { btPermissionLauncher.launch(bluetoothManager.requiredPermissions()) },
                            modifier = Modifier.testTag("grant_bluetooth_permission_btn")
                        ) {
                            Text(s.grantPermissions)
                        }
                    }
                }
            }

            if (permissionState.requiresLocationForScan && !permissionState.isLocationEnabled) {
                item {
                    GlassCard(accentColor = AmberCaution) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(Icons.Default.LocationOn, contentDescription = null, tint = AmberCaution)
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(s.locationRequiredDesc, style = MaterialTheme.typography.bodyMedium)
                        }
                        Spacer(modifier = Modifier.height(8.dp))
                        OutlinedButton(
                            onClick = {
                                context.startActivity(
                                    Intent(Settings.ACTION_LOCATION_SOURCE_SETTINGS).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                                )
                            }
                        ) {
                            Text("Location Settings")
                        }
                    }
                }
            }

            item {
                AnimatedVisibility(visible = actionFeedback != null) {
                    val fb = actionFeedback
                    if (fb != null) {
                        val (bg, fg, msg, showSettings) = when (fb) {
                            is ConnectionActionResult.Success ->
                                Quadruple(MaterialTheme.colorScheme.primaryContainer, MaterialTheme.colorScheme.onPrimaryContainer, fb.message, false)
                            is ConnectionActionResult.RequiresSystemSettings ->
                                Quadruple(MaterialTheme.colorScheme.secondaryContainer, MaterialTheme.colorScheme.onSecondaryContainer, fb.message, true)
                            is ConnectionActionResult.Failure ->
                                Quadruple(MaterialTheme.colorScheme.errorContainer, MaterialTheme.colorScheme.onErrorContainer, fb.message, false)
                        }
                        Surface(
                            shape = MaterialTheme.shapes.medium,
                            color = bg,
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Row(
                                modifier = Modifier.padding(12.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(msg, color = fg, style = MaterialTheme.typography.bodySmall, modifier = Modifier.weight(1f))
                                if (showSettings) {
                                    TextButton(onClick = { viewModel.openSystemBluetoothSettings() }) {
                                        Text(s.openBtSettings)
                                    }
                                }
                                IconButton(onClick = { viewModel.clearBtActionFeedback() }) {
                                    Icon(Icons.Default.Close, contentDescription = "Dismiss", tint = fg)
                                }
                            }
                        }
                    }
                }
            }

            // Discovery Mode & Scan Controls
            item {
                GlassCard {
                    Text(s.scanModeLabel, style = MaterialTheme.typography.labelLarge)
                    Spacer(modifier = Modifier.height(6.dp))
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        BluetoothScanMode.entries.forEach { mode ->
                            FilterChip(
                                selected = selectedScanMode == mode,
                                onClick = { viewModel.setScanMode(mode) },
                                enabled = !isScanning,
                                label = {
                                    Text(if (settings.language == AppLanguage.FA) mode.labelFa else mode.labelEn)
                                }
                            )
                        }
                    }
                    Spacer(modifier = Modifier.height(10.dp))
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Button(
                            onClick = {
                                if (isScanning) {
                                    viewModel.stopNearbyBluetoothScan()
                                } else if (!permissionState.hasScanPermission) {
                                    btPermissionLauncher.launch(bluetoothManager.requiredPermissions())
                                } else {
                                    viewModel.startNearbyBluetoothScan()
                                }
                            },
                            modifier = Modifier.testTag("scan_nearby_button")
                        ) {
                            if (isScanning) {
                                CircularProgressIndicator(
                                    modifier = Modifier.size(16.dp),
                                    strokeWidth = 2.dp,
                                    color = MaterialTheme.colorScheme.onPrimary
                                )
                                Spacer(modifier = Modifier.width(8.dp))
                                Text(s.stopScan)
                            } else {
                                Icon(Icons.AutoMirrored.Filled.BluetoothSearching, contentDescription = null, modifier = Modifier.size(18.dp))
                                Spacer(modifier = Modifier.width(8.dp))
                                Text(s.scanNearby)
                            }
                        }

                        FilledTonalButton(
                            onClick = { viewModel.refreshBluetoothHardware() },
                            modifier = Modifier.testTag("refresh_bt_button")
                        ) {
                            Icon(Icons.Default.Refresh, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(modifier = Modifier.width(6.dp))
                            Text("Sync")
                        }

                        OutlinedButton(
                            onClick = { viewModel.openSystemBluetoothSettings() },
                            modifier = Modifier.testTag("open_bt_settings_button")
                        ) {
                            Icon(Icons.Default.SettingsBluetooth, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(s.openBtSettings)
                        }
                    }

                    when (val st = scanState) {
                        is BluetoothScanState.Scanning -> {
                            Spacer(modifier = Modifier.height(10.dp))
                            LinearProgressIndicator(
                                progress = { st.progress },
                                modifier = Modifier.fillMaxWidth()
                            )
                            Spacer(modifier = Modifier.height(4.dp))
                            Text(
                                text = "${st.activePhase} · ${st.elapsedSeconds}s / ${st.totalSeconds}s",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.primary
                            )
                        }
                        is BluetoothScanState.Completed -> {
                            Spacer(modifier = Modifier.height(8.dp))
                            Text(
                                text = if (st.timedOut) {
                                    "Scan timed out (${st.foundCount} devices discovered)."
                                } else {
                                    "Scan stopped (${st.foundCount} devices discovered)."
                                },
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        is BluetoothScanState.Error -> {
                            Spacer(modifier = Modifier.height(8.dp))
                            Text(
                                text = st.message,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.error
                            )
                        }
                        is BluetoothScanState.Idle -> Unit
                    }
                }
            }

            item { SectionHeader(title = s.connectedAndPaired) }

            if (pairedDevices.isEmpty()) {
                item {
                    GlassCard {
                        Text(
                            text = s.noConnectedDevices,
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            } else {
                items(pairedDevices, key = { it.id }) { device ->
                    BluetoothDeviceStage2Card(
                        device = device,
                        onIdentify = {
                            viewModel.prepareIdentifyFromDevice(device)
                            onNavigateIdentify()
                        },
                        onDiagnose = {
                            viewModel.prepareLabFromDevice(device)
                            onNavigateLab()
                        },
                        onPair = { viewModel.pairBluetoothDevice(device.address) },
                        onConnectBleGatt = { viewModel.connectBleGatt(device.address) },
                        onDisconnectBleGatt = { viewModel.disconnectBleGatt(device.address) },
                        onProbeBattery = { viewModel.probeDeviceBattery(device.address) },
                        onOpenDetails = { inspectedDevice = device },
                        onForgetOrSettings = { viewModel.requestForgetOrSystemManage() }
                    )
                }
            }

            item {
                SectionHeader(
                    title = s.nearbyDevices,
                    subtitle = if (isScanning) s.scanningNearby else null
                )
            }

            if (nearbyDevices.isEmpty()) {
                item {
                    GlassCard {
                        Text(
                            text = s.noNearbyDevices,
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            } else {
                items(nearbyDevices, key = { "nearby_${it.id}" }) { device ->
                    BluetoothDeviceStage2Card(
                        device = device,
                        onIdentify = {
                            viewModel.prepareIdentifyFromDevice(device)
                            onNavigateIdentify()
                        },
                        onDiagnose = {
                            viewModel.prepareLabFromDevice(device)
                            onNavigateLab()
                        },
                        onPair = { viewModel.pairBluetoothDevice(device.address) },
                        onConnectBleGatt = { viewModel.connectBleGatt(device.address) },
                        onDisconnectBleGatt = { viewModel.disconnectBleGatt(device.address) },
                        onProbeBattery = { viewModel.probeDeviceBattery(device.address) },
                        onOpenDetails = { inspectedDevice = device },
                        onForgetOrSettings = { viewModel.requestForgetOrSystemManage() }
                    )
                }
            }

            item {
                AudioOutputsAndMultiDeviceCard(
                    outputs = audioOutputs,
                    multiOutputState = capabilities.multiOutputState,
                    codecReport = capabilities.codecReport,
                    onSelectCommRoute = { viewModel.selectCommunicationRoute(it) },
                    onToggleMultiOutput = { viewModel.toggleMultiOutputRoute(it) },
                    onOpenBtSettings = { viewModel.openSystemBluetoothSettings() }
                )
            }

            item { SectionHeader(title = s.deviceHistoryTitle) }

            if (deviceHistory.isEmpty()) {
                item {
                    GlassCard {
                        Text(
                            text = s.emptyDeviceHistory,
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            } else {
                items(deviceHistory.take(8), key = { "hist_${it.address}" }) { entry ->
                    DeviceHistoryRowCard(
                        entry = entry,
                        onDelete = { viewModel.deleteDeviceHistory(entry.address) }
                    )
                }
            }

            if (telemetryLogs.isNotEmpty()) {
                item { SectionHeader(title = s.telemetryLogsTitle) }
                items(telemetryLogs.take(6), key = { it.id }) { log ->
                    TelemetryEventRowCard(log = log)
                }
            }

            item { SectionHeader(title = s.savedLocker) }

            if (lockerDevices.isEmpty()) {
                item {
                    GlassCard {
                        Text(
                            text = s.emptyLocker,
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            } else {
                items(lockerDevices, key = { it.id }) { saved ->
                    SavedDeviceLockerCard(
                        device = saved,
                        onDelete = { viewModel.deleteIdentifiedDevice(saved.id) }
                    )
                }
            }
        }
    }

    inspectedDevice?.let { dev ->
        BluetoothDeviceDetailsDialog(
            device = dev,
            onDismiss = { inspectedDevice = null }
        )
    }
}

private data class Quadruple<A, B, C, D>(val first: A, val second: B, val third: C, val fourth: D)

@Composable
private fun SavedDeviceLockerCard(
    device: IdentifiedDeviceEntity,
    onDelete: () -> Unit
) {
    GlassCard {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text("${device.manufacturer} ${device.model}", style = MaterialTheme.typography.titleMedium)
                Text(
                    text = "${device.bluetoothVersion} · ${device.officialIpRating}",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Spacer(modifier = Modifier.height(4.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    ProvenanceBadge(
                        label = if (device.verifiedCatalogMatch) "VERIFIED (${device.confidenceScore}%)" else "ESTIMATED (${device.confidenceScore}%)",
                        isVerified = device.verifiedCatalogMatch
                    )
                    ProvenanceBadge(
                        label = "AUTH ${device.authenticityScore}%",
                        isVerified = device.authenticityScore >= 75,
                        isUnknown = device.authenticityScore < 55
                    )
                }
            }
            IconButton(onClick = onDelete) {
                Icon(Icons.Default.DeleteOutline, contentDescription = LocalHeisStrings.current.delete)
            }
        }
    }
}
