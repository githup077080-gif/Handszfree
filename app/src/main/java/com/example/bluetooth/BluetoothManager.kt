package com.example.bluetooth

import android.annotation.SuppressLint
import android.bluetooth.BluetoothDevice
import android.content.Context
import android.os.Build
import com.example.data.local.BluetoothDeviceHistoryEntity
import com.example.data.local.BluetoothTelemetryEntity
import com.example.data.local.HendzfreeDao
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch

class BluetoothManager(
    context: Context,
    dao: HendzfreeDao
) {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Default)

    val permissions = BluetoothPermissions(context)
    val stateMonitor = BluetoothStateMonitor(context, permissions)
    val signalAnalyzer = BluetoothSignalAnalyzer()
    val batteryMonitor = BluetoothBatteryMonitor(context, permissions)
    val audioRouter = BluetoothAudioRouter(context)
    val codecAnalyzer = BluetoothCodecAnalyzer(permissions)
    val scanner = BluetoothScanner(stateMonitor, permissions, signalAnalyzer)
    val connector = BluetoothConnector(context, stateMonitor, permissions, batteryMonitor, signalAnalyzer)
    val multiDeviceManager = MultiDeviceManager(stateMonitor, permissions)
    val repository = BluetoothRepository(dao)

    private val _pairedAndConnected = MutableStateFlow<List<BluetoothAudioDevice>>(emptyList())
    val pairedAndConnected: StateFlow<List<BluetoothAudioDevice>> = _pairedAndConnected.asStateFlow()

    val nearbyDiscovered: StateFlow<List<BluetoothAudioDevice>> = scanner.discoveredDevices
    val scanState: StateFlow<BluetoothScanState> = scanner.scanState
    val adapterState: StateFlow<BluetoothAdapterState> = stateMonitor.adapterState
    val audioOutputs: StateFlow<List<AudioOutputRoute>> = audioRouter.outputs

    fun currentDeviceInfos(): List<BluetoothDeviceInfo> =
        (_pairedAndConnected.value + nearbyDiscovered.value)
            .distinctBy { it.address }
            .map { it.toDeviceInfo() }

    private val _permissionState = MutableStateFlow(permissions.getPermissionState())
    val permissionState: StateFlow<BluetoothPermissionState> = _permissionState.asStateFlow()

    private val _capabilityStatus = MutableStateFlow(buildCapabilityStatus())
    val capabilityStatus: StateFlow<HardwareCapabilityStatus> = _capabilityStatus.asStateFlow()

    val deviceHistory: Flow<List<BluetoothDeviceHistoryEntity>> = repository.deviceHistory
    val telemetryLogs: Flow<List<BluetoothTelemetryEntity>> = repository.telemetryLogs

    private var started = false

    init {
        scope.launch {
            stateMonitor.events.collect { event ->
                when (event) {
                    is BluetoothHardwareEvent.DeviceDiscoveredClassic -> {
                        scanner.onClassicDeviceFound(event.device, event.rssiDbm)
                    }
                    is BluetoothHardwareEvent.ClassicDiscoveryFinished -> {
                        scanner.onClassicDiscoveryFinished()
                    }
                    is BluetoothHardwareEvent.AclConnectionChanged -> {
                        refreshAll()
                        repository.logTelemetryEvent(
                            address = event.address,
                            name = event.name,
                            eventType = if (event.connected) "CONNECTED" else "DISCONNECTED",
                            detail = if (event.connected) "Bluetooth ACL connected" else "Bluetooth ACL disconnected"
                        )
                    }
                    is BluetoothHardwareEvent.BondStateChanged -> {
                        refreshAll()
                        repository.logTelemetryEvent(
                            address = event.address,
                            name = event.name,
                            eventType = "BOND_${BluetoothScanner.bondStateLabel(event.bondState).uppercase()}",
                            detail = "Bond state changed to ${BluetoothScanner.bondStateLabel(event.bondState)}"
                        )
                    }
                    is BluetoothHardwareEvent.AdapterStateChanged,
                    is BluetoothHardwareEvent.ProfileConnectionChanged,
                    is BluetoothHardwareEvent.ProfileProxiesUpdated -> {
                        refreshAll()
                    }
                    is BluetoothHardwareEvent.ClassicDiscoveryStarted -> Unit
                }
            }
        }

        scope.launch {
            batteryMonitor.batteryUpdates.collect { (address, reading) ->
                refreshAll()
                val deviceName = _pairedAndConnected.value.firstOrNull { it.address == address }?.name
                    ?: nearbyDiscovered.value.firstOrNull { it.address == address }?.name
                    ?: address
                repository.logTelemetryEvent(
                    address = address,
                    name = deviceName,
                    eventType = "BATTERY_UPDATE",
                    batteryPercent = reading.percent,
                    detail = "Source: ${reading.source.label}"
                )
            }
        }

        scope.launch {
            audioRouter.outputs.collect {
                _capabilityStatus.value = buildCapabilityStatus()
            }
        }

        scope.launch {
            scanner.discoveredDevices.collect { devices ->
                devices.take(15).forEach { dev ->
                    repository.recordDiscoveredOrPairedDevice(dev)
                }
            }
        }
    }

    fun startMonitoring() {
        if (!started) {
            stateMonitor.start()
            batteryMonitor.start()
            audioRouter.start()
            started = true
        }
        refreshAll()
    }

    fun stopMonitoring() {
        scanner.stopScan(markCompleted = false)
        connector.closeAll()
        stateMonitor.stop()
        batteryMonitor.stop()
        audioRouter.stop()
        started = false
    }

    fun requiredPermissions(): Array<String> = permissions.requiredRuntimePermissions()

    fun startNearbyScan(mode: BluetoothScanMode = BluetoothScanMode.AUTO_DUAL): Boolean {
        _permissionState.value = permissions.getPermissionState()
        return scanner.startScan(mode = mode)
    }

    fun stopNearbyScan() = scanner.stopScan(markCompleted = true)

    fun pairDevice(address: String): ConnectionActionResult = connector.initiatePairing(address)

    fun connectBleGatt(address: String): ConnectionActionResult {
        return connector.connectBleGatt(address) { _, _ -> refreshAll() }
    }

    fun disconnectBleGatt(address: String): ConnectionActionResult {
        val res = connector.disconnectBleGatt(address)
        refreshAll()
        return res
    }

    fun probeDeviceBattery(address: String) {
        val adapter = stateMonitor.adapter ?: return
        if (!permissions.hasConnectPermission()) return
        try {
            val remote = adapter.getRemoteDevice(address)
            batteryMonitor.probeBleBatteryService(remote) { reading ->
                if (reading is BatteryReading.Available) {
                    refreshAll()
                }
            }
        } catch (_: Exception) {
        }
    }

    fun openSystemBluetoothSettings() = connector.openSystemBluetoothSettings()

    fun selectCommunicationRoute(routeId: Int): ConnectionActionResult = audioRouter.selectCommunicationDevice(routeId)

    fun toggleMultiOutput(routeId: Int): ConnectionActionResult {
        val currentMulti = _capabilityStatus.value.multiOutputState
            ?: return ConnectionActionResult.Failure("Multi-output state unavailable.")
        val res = multiDeviceManager.toggleOutputSelection(routeId, currentMulti)
        _capabilityStatus.value = buildCapabilityStatus()
        return res
    }

    @SuppressLint("MissingPermission")
    fun refreshAll() {
        _permissionState.value = permissions.getPermissionState()
        val outputs = audioRouter.refreshRoutes()
        _capabilityStatus.value = buildCapabilityStatus(outputs)

        val btOutputs = outputs.filter { it.isBluetooth }
        val results = mutableListOf<BluetoothAudioDevice>()
        val adapter = stateMonitor.adapter

        if (permissions.hasConnectPermission() && adapter != null) {
            val bonded = try {
                adapter.bondedDevices.orEmpty()
            } catch (_: SecurityException) {
                emptySet()
            }

            bonded.forEach { device ->
                val address = stateMonitor.safeAddress(device)
                val name = stateMonitor.safeName(device) ?: "Bluetooth Device"
                val matchingAudioInfo = btOutputs.firstOrNull {
                    it.name.equals(name, ignoreCase = true) ||
                        (it.address.isNotBlank() && it.address.equals(address, ignoreCase = true))
                }
                val isConnected = stateMonitor.isDeviceConnectedViaProfiles(device) ||
                    matchingAudioInfo != null ||
                    connector.isGattConnected(address)
                val btClass = try { device.bluetoothClass } catch (_: SecurityException) { null }
                val majorClass = BluetoothScanner.describeDeviceClass(btClass)
                val isAudioCandidate = BluetoothScanner.isEarbudOrAudioClass(btClass) ||
                    BluetoothScanner.looksLikeEarbudsName(name) ||
                    isConnected

                if (isAudioCandidate) {
                    val batteryReading = batteryMonitor.getBatteryReading(address)
                    val batteryPct = (batteryReading as? BatteryReading.Available)?.percent
                    val signalTelemetry = signalAnalyzer.getLastTelemetry(address)
                    val isLeAudio = matchingAudioInfo?.isLeAudio == true ||
                        try {
                            Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
                                stateMonitor.leAudioProxy?.connectedDevices?.any {
                                    stateMonitor.safeAddress(it) == address
                                } == true
                        } catch (_: Exception) {
                            false
                        }

                    val entry = BluetoothAudioDevice(
                        id = address,
                        name = name,
                        address = address,
                        isConnected = isConnected,
                        isPaired = true,
                        isActiveAudioRoute = matchingAudioInfo?.isActiveMediaOrComm == true,
                        deviceTypeLabel = matchingAudioInfo?.typeLabel ?: majorClass,
                        rssiDbm = signalTelemetry.rssiDbm,
                        batteryPercent = batteryPct,
                        sampleRatesHz = matchingAudioInfo?.sampleRatesHz ?: emptyList(),
                        channelCounts = matchingAudioInfo?.channelCounts ?: emptyList(),
                        supportsLeAudio = isLeAudio,
                        majorDeviceClass = majorClass,
                        transportType = if (isLeAudio) BluetoothTransportType.LE_AUDIO else BluetoothTransportType.CLASSIC,
                        vendorHint = BluetoothScanner.detectVendorFromName(name),
                        batteryReading = batteryReading,
                        signalTelemetry = signalTelemetry,
                        bondStateLabel = "Paired",
                        isEarbudCandidate = true,
                        isGattConnected = connector.isGattConnected(address)
                    )
                    results.add(entry)
                }
            }
        }

        // Expose OS-level active Bluetooth AudioDeviceInfo outputs not already matched above
        btOutputs.forEach { route ->
            val alreadyPresent = results.any {
                it.name.equals(route.name, ignoreCase = true) ||
                    (route.address.isNotBlank() && it.address.equals(route.address, ignoreCase = true))
            }
            if (!alreadyPresent) {
                val syntheticAddr = route.address.ifBlank { "OS-Audio-${route.id}" }
                val batteryReading = batteryMonitor.getBatteryReading(syntheticAddr)
                results.add(
                    BluetoothAudioDevice(
                        id = route.id.toString(),
                        name = route.name,
                        address = syntheticAddr,
                        isConnected = true,
                        isPaired = true,
                        isActiveAudioRoute = route.isActiveMediaOrComm,
                        deviceTypeLabel = route.typeLabel,
                        rssiDbm = null,
                        batteryPercent = (batteryReading as? BatteryReading.Available)?.percent,
                        sampleRatesHz = route.sampleRatesHz,
                        channelCounts = route.channelCounts,
                        supportsLeAudio = route.isLeAudio,
                        majorDeviceClass = "Audio / Earbuds",
                        transportType = if (route.isLeAudio) BluetoothTransportType.LE_AUDIO else BluetoothTransportType.OS_AUDIO_ROUTE,
                        vendorHint = BluetoothScanner.detectVendorFromName(route.name),
                        batteryReading = batteryReading,
                        bondStateLabel = "OS Active Route",
                        isEarbudCandidate = true
                    )
                )
            }
        }

        val sorted = results.sortedWith(
            compareByDescending<BluetoothAudioDevice> { it.isActiveAudioRoute }
                .thenByDescending { it.isConnected }
                .thenBy { it.name }
        )
        _pairedAndConnected.value = sorted

        scope.launch {
            sorted.forEach { repository.recordDiscoveredOrPairedDevice(it) }
        }
    }

    private fun buildCapabilityStatus(
        outputs: List<AudioOutputRoute> = audioRouter.outputs.value
    ): HardwareCapabilityStatus {
        val permState = permissions.getPermissionState()
        val adapterState = stateMonitor.readAdapterState()
        val activeRoute = outputs.firstOrNull { it.isActiveMediaOrComm } ?: outputs.firstOrNull()
        val codecReport = codecAnalyzer.analyzeCodecs(stateMonitor.a2dpProxy, activeRoute)
        val multiState = multiDeviceManager.evaluateMultiOutputState(outputs)

        return HardwareCapabilityStatus(
            bluetoothEnabled = adapterState == BluetoothAdapterState.ON,
            hasConnectPermission = permState.hasConnectPermission,
            hasScanPermission = permState.hasScanPermission,
            activeRouteName = activeRoute?.name ?: "Device Speaker",
            activeRouteType = activeRoute?.typeLabel ?: "Built-in Speaker",
            activeSampleRateHz = activeRoute?.sampleRatesHz?.maxOrNull(),
            leAudioUnicastSupported = multiState.leAudioUnicastStatus,
            leAudioBroadcastSupported = multiState.leAudioBroadcastStatus,
            multiOutputNote = multiState.explanation,
            activeCodecHint = codecReport.activeCodecLabel,
            adapterState = adapterState,
            availableOutputs = outputs,
            codecReport = codecReport,
            multiOutputState = multiState
        )
    }
}
