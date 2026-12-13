package com.example.bluetooth

import android.annotation.SuppressLint
import android.bluetooth.BluetoothAdapter
import android.bluetooth.BluetoothClass
import android.bluetooth.BluetoothDevice
import android.bluetooth.le.BluetoothLeScanner
import android.bluetooth.le.ScanCallback
import android.bluetooth.le.ScanResult
import android.bluetooth.le.ScanSettings
import android.os.Build
import android.util.Log
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import java.util.concurrent.ConcurrentHashMap

private const val TAG = "BtScanner"

class BluetoothScanner(
    private val stateMonitor: BluetoothStateMonitor,
    private val permissions: BluetoothPermissions,
    private val signalAnalyzer: BluetoothSignalAnalyzer
) {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Default)

    private val _scanState = MutableStateFlow<BluetoothScanState>(BluetoothScanState.Idle)
    val scanState: StateFlow<BluetoothScanState> = _scanState.asStateFlow()

    private val _discoveredDevices = MutableStateFlow<List<BluetoothAudioDevice>>(emptyList())
    val discoveredDevices: StateFlow<List<BluetoothAudioDevice>> = _discoveredDevices.asStateFlow()

    private val deviceMap = ConcurrentHashMap<String, BluetoothAudioDevice>()
    private var scanJob: Job? = null
    private var bleScanningActive = false

    private val bleScanCallback = object : ScanCallback() {
        @SuppressLint("MissingPermission")
        override fun onScanResult(callbackType: Int, result: ScanResult) {
            handleBleResult(result)
        }

        override fun onBatchScanResults(results: MutableList<ScanResult>) {
            results.forEach { handleBleResult(it) }
        }

        override fun onScanFailed(errorCode: Int) {
            bleScanningActive = false
            val msg = when (errorCode) {
                SCAN_FAILED_ALREADY_STARTED -> "BLE scan already active"
                SCAN_FAILED_APPLICATION_REGISTRATION_FAILED -> "BLE scanner registration failed"
                SCAN_FAILED_FEATURE_UNSUPPORTED -> "BLE scanning unsupported on this device"
                SCAN_FAILED_INTERNAL_ERROR -> "Bluetooth HAL internal error during BLE scan"
                else -> "BLE scan failed (code $errorCode)"
            }
            Log.w(TAG, msg)
            _scanState.value = BluetoothScanState.Error(msg)
        }
    }

    fun onClassicDeviceFound(device: BluetoothDevice, rssiDbm: Int?) {
        if (!permissions.hasScanPermission()) return
        val address = stateMonitor.safeAddress(device)
        val rawName = stateMonitor.safeName(device)
        val displayName = rawName ?: "Bluetooth Device ($address)"
        val btClass = try { device.bluetoothClass } catch (_: SecurityException) { null }
        val majorClass = describeDeviceClass(btClass)
        val bondState = safeBondState(device)
        val telemetry = signalAnalyzer.recordRssi(address, rssiDbm)
        val existing = deviceMap[address]

        val entry = BluetoothAudioDevice(
            id = address,
            name = rawName ?: existing?.name ?: displayName,
            address = address,
            isConnected = stateMonitor.isDeviceConnectedViaProfiles(device),
            isPaired = bondState == BluetoothDevice.BOND_BONDED,
            isActiveAudioRoute = existing?.isActiveAudioRoute == true,
            deviceTypeLabel = majorClass,
            rssiDbm = telemetry.rssiDbm ?: existing?.rssiDbm,
            batteryPercent = existing?.batteryPercent,
            sampleRatesHz = existing?.sampleRatesHz ?: emptyList(),
            channelCounts = existing?.channelCounts ?: emptyList(),
            supportsLeAudio = existing?.supportsLeAudio ?: false,
            majorDeviceClass = majorClass,
            transportType = if (existing?.transportType == BluetoothTransportType.BLE) {
                BluetoothTransportType.DUAL
            } else {
                BluetoothTransportType.CLASSIC
            },
            vendorHint = detectVendorFromName(displayName).takeIf { it != "Unknown Vendor" }
                ?: existing?.vendorHint
                ?: "Unknown Vendor",
            signalTelemetry = telemetry,
            serviceUuids = existing?.serviceUuids ?: emptyList(),
            bondStateLabel = bondStateLabel(bondState),
            isEarbudCandidate = isEarbudOrAudioClass(btClass) || looksLikeEarbudsName(displayName)
        )
        deviceMap[address] = entry
        emitSortedDevices()
    }

    fun onClassicDiscoveryFinished() {
        val current = _scanState.value
        if (current is BluetoothScanState.Scanning && current.activePhase.contains("Classic", ignoreCase = true)) {
            if (!bleScanningActive && scanJob?.isActive != true) {
                _scanState.value = BluetoothScanState.Completed(
                    foundCount = deviceMap.size,
                    timedOut = false
                )
            }
        }
    }

    @SuppressLint("MissingPermission")
    fun startScan(mode: BluetoothScanMode = BluetoothScanMode.AUTO_DUAL, timeoutSeconds: Int = 12): Boolean {
        val adapter = stateMonitor.adapter
        if (adapter == null) {
            _scanState.value = BluetoothScanState.Error("No Bluetooth hardware adapter present on this device.")
            return false
        }
        if (!adapter.isEnabled) {
            _scanState.value = BluetoothScanState.Error("Bluetooth is turned off. Enable Bluetooth to scan.")
            return false
        }
        val permState = permissions.getPermissionState()
        if (!permState.hasScanPermission) {
            _scanState.value = BluetoothScanState.Error("Bluetooth scan permission is required before scanning.")
            return false
        }
        if (permState.requiresLocationForScan && !permState.isLocationEnabled) {
            _scanState.value = BluetoothScanState.Error("Enable Android Location Services to scan Bluetooth devices on Android 11 and below.")
            return false
        }

        stopScan(markCompleted = false)
        deviceMap.clear()
        _discoveredDevices.value = emptyList()

        val clampedTimeout = timeoutSeconds.coerceIn(6, 20)
        scanJob = scope.launch {
            when (mode) {
                BluetoothScanMode.BLE_ONLY -> runBlePhase(adapter, mode, clampedTimeout, 0, clampedTimeout)
                BluetoothScanMode.CLASSIC_ONLY -> runClassicPhase(adapter, mode, clampedTimeout, 0, clampedTimeout)
                BluetoothScanMode.AUTO_DUAL -> {
                    val bleSeconds = clampedTimeout / 2
                    val classicSeconds = clampedTimeout - bleSeconds
                    runBlePhase(adapter, mode, bleSeconds, 0, clampedTimeout)
                    if (_scanState.value !is BluetoothScanState.Error) {
                        runClassicPhase(adapter, mode, classicSeconds, bleSeconds, clampedTimeout)
                    }
                }
            }
            if (_scanState.value is BluetoothScanState.Scanning) {
                _scanState.value = BluetoothScanState.Completed(
                    foundCount = deviceMap.size,
                    timedOut = true
                )
            }
        }
        return true
    }

    @SuppressLint("MissingPermission")
    fun stopScan(markCompleted: Boolean = true) {
        scanJob?.cancel()
        scanJob = null
        stopBleInternal()
        stopClassicInternal()
        if (markCompleted && _scanState.value is BluetoothScanState.Scanning) {
            _scanState.value = BluetoothScanState.Completed(
                foundCount = deviceMap.size,
                timedOut = false
            )
        } else if (!markCompleted) {
            _scanState.value = BluetoothScanState.Idle
        }
    }

    @SuppressLint("MissingPermission")
    private suspend fun runBlePhase(
        adapter: BluetoothAdapter,
        mode: BluetoothScanMode,
        durationSeconds: Int,
        elapsedOffset: Int,
        totalSeconds: Int
    ) {
        val scanner: BluetoothLeScanner? = try {
            adapter.bluetoothLeScanner
        } catch (_: Exception) {
            null
        }
        if (scanner == null) {
            if (mode == BluetoothScanMode.BLE_ONLY) {
                _scanState.value = BluetoothScanState.Error("BLE scanner unavailable while Bluetooth is disabled or unsupported.")
            }
            return
        }

        try {
            val settings = ScanSettings.Builder()
                .setScanMode(ScanSettings.SCAN_MODE_LOW_LATENCY)
                .build()
            bleScanningActive = true
            scanner.startScan(null, settings, bleScanCallback)
            for (sec in 1..durationSeconds) {
                val totalElapsed = elapsedOffset + sec
                _scanState.value = BluetoothScanState.Scanning(
                    mode = mode,
                    activePhase = "BLE Scan (LE / Fast Pair / RSSI)",
                    progress = (totalElapsed.toFloat() / totalSeconds).coerceIn(0f, 1f),
                    elapsedSeconds = totalElapsed,
                    totalSeconds = totalSeconds
                )
                delay(1000L)
            }
        } catch (e: SecurityException) {
            _scanState.value = BluetoothScanState.Error("BLE scan permission denied: ${e.message}")
        } finally {
            stopBleInternal()
        }
    }

    @SuppressLint("MissingPermission")
    private suspend fun runClassicPhase(
        adapter: BluetoothAdapter,
        mode: BluetoothScanMode,
        durationSeconds: Int,
        elapsedOffset: Int,
        totalSeconds: Int
    ) {
        try {
            if (adapter.isDiscovering) {
                adapter.cancelDiscovery()
            }
            val started = adapter.startDiscovery()
            if (!started && mode == BluetoothScanMode.CLASSIC_ONLY) {
                _scanState.value = BluetoothScanState.Error("Classic Bluetooth inquiry failed to start.")
                return
            }
            for (sec in 1..durationSeconds) {
                val totalElapsed = elapsedOffset + sec
                _scanState.value = BluetoothScanState.Scanning(
                    mode = mode,
                    activePhase = "Classic BR/EDR Inquiry",
                    progress = (totalElapsed.toFloat() / totalSeconds).coerceIn(0f, 1f),
                    elapsedSeconds = totalElapsed,
                    totalSeconds = totalSeconds
                )
                delay(1000L)
            }
        } catch (e: SecurityException) {
            _scanState.value = BluetoothScanState.Error("Classic discovery permission denied: ${e.message}")
        } finally {
            stopClassicInternal()
        }
    }

    @SuppressLint("MissingPermission")
    private fun stopBleInternal() {
        if (!bleScanningActive) return
        bleScanningActive = false
        try {
            if (permissions.hasScanPermission()) {
                stateMonitor.adapter?.bluetoothLeScanner?.stopScan(bleScanCallback)
            }
        } catch (_: Exception) {
        }
    }

    @SuppressLint("MissingPermission")
    private fun stopClassicInternal() {
        try {
            if (permissions.hasScanPermission() && stateMonitor.adapter?.isDiscovering == true) {
                stateMonitor.adapter.cancelDiscovery()
            }
        } catch (_: Exception) {
        }
    }

    @SuppressLint("MissingPermission")
    private fun handleBleResult(result: ScanResult) {
        val device = result.device ?: return
        val address = stateMonitor.safeAddress(device)
        val record = result.scanRecord
        val recordName = record?.deviceName?.takeIf { it.isNotBlank() }
        val devName = stateMonitor.safeName(device)?.takeIf { it.isNotBlank() }
        val name = devName ?: recordName ?: "BLE Peripheral ($address)"

        val serviceUuidStrings = record?.serviceUuids?.map { it.uuid.toString().uppercase() }.orEmpty()
        val hasLeAudioService = serviceUuidStrings.any {
            it.startsWith("0000184E") || // ASCS
                it.startsWith("0000184F") || // BASS
                it.startsWith("00001850") || // PACS
                it.startsWith("00001853")    // TMAP
        }
        val hasFastPair = serviceUuidStrings.any { it.startsWith("0000FE2C") }

        val manufacturerVendor = detectVendorFromManufacturerData(record)
        val vendorHint = manufacturerVendor
            ?: detectVendorFromName(name)

        val btClass = try { device.bluetoothClass } catch (_: SecurityException) { null }
        val majorClass = describeDeviceClass(btClass)
        val bondState = safeBondState(device)
        val telemetry = signalAnalyzer.recordRssi(address, result.rssi)
        val existing = deviceMap[address]

        val isEarbudCandidate = hasLeAudioService ||
            hasFastPair ||
            isEarbudOrAudioClass(btClass) ||
            looksLikeEarbudsName(name) ||
            manufacturerVendor != null

        val entry = BluetoothAudioDevice(
            id = address,
            name = if (name.startsWith("BLE Peripheral") && existing != null) existing.name else name,
            address = address,
            isConnected = stateMonitor.isDeviceConnectedViaProfiles(device),
            isPaired = bondState == BluetoothDevice.BOND_BONDED,
            isActiveAudioRoute = existing?.isActiveAudioRoute == true,
            deviceTypeLabel = when {
                hasLeAudioService -> "LE Audio Earbuds / Sink"
                hasFastPair -> "Fast Pair Audio Accessory"
                majorClass != "Bluetooth Peripheral" -> majorClass
                else -> "BLE Audio / Accessory"
            },
            rssiDbm = telemetry.rssiDbm,
            batteryPercent = existing?.batteryPercent,
            sampleRatesHz = existing?.sampleRatesHz ?: emptyList(),
            channelCounts = existing?.channelCounts ?: emptyList(),
            supportsLeAudio = hasLeAudioService || (existing?.supportsLeAudio == true),
            majorDeviceClass = majorClass,
            transportType = when {
                hasLeAudioService -> BluetoothTransportType.LE_AUDIO
                existing?.transportType == BluetoothTransportType.CLASSIC -> BluetoothTransportType.DUAL
                else -> BluetoothTransportType.BLE
            },
            vendorHint = vendorHint,
            signalTelemetry = telemetry,
            serviceUuids = (serviceUuidStrings + (existing?.serviceUuids.orEmpty())).distinct(),
            bondStateLabel = bondStateLabel(bondState),
            isEarbudCandidate = isEarbudCandidate
        )
        deviceMap[address] = entry
        emitSortedDevices()
    }

    private fun emitSortedDevices() {
        _discoveredDevices.value = deviceMap.values.sortedWith(
            compareByDescending<BluetoothAudioDevice> { it.isEarbudCandidate }
                .thenByDescending { it.rssiDbm ?: Int.MIN_VALUE }
                .thenBy { it.name }
        )
    }

    @SuppressLint("MissingPermission")
    private fun safeBondState(device: BluetoothDevice): Int {
        return try {
            if (permissions.hasConnectPermission()) device.bondState else BluetoothDevice.BOND_NONE
        } catch (_: SecurityException) {
            BluetoothDevice.BOND_NONE
        }
    }

    companion object {
        fun describeDeviceClass(btClass: BluetoothClass?): String {
            if (btClass == null) return "Bluetooth Peripheral"
            return when (btClass.majorDeviceClass) {
                BluetoothClass.Device.Major.AUDIO_VIDEO -> "Audio / Earbuds"
                BluetoothClass.Device.Major.WEARABLE -> "Wearable Audio"
                BluetoothClass.Device.Major.PHONE -> "Phone"
                BluetoothClass.Device.Major.COMPUTER -> "Computer"
                else -> "Bluetooth Peripheral"
            }
        }

        fun isEarbudOrAudioClass(btClass: BluetoothClass?): Boolean {
            if (btClass == null) return false
            return btClass.majorDeviceClass == BluetoothClass.Device.Major.AUDIO_VIDEO ||
                btClass.majorDeviceClass == BluetoothClass.Device.Major.WEARABLE
        }

        fun looksLikeEarbudsName(name: String): Boolean {
            val lower = name.lowercase()
            return listOf(
                "buds", "airpods", "pod", "ear", "tws", "wf-", "wh-", "qc",
                "headphone", "headset", "audio", "freebuds", "soundcore", "liberty",
                "momentum", "jabra", "beats", "bose", "sony", "ank", "redmi"
            ).any { it in lower }
        }

        fun detectVendorFromName(name: String): String {
            val lower = name.lowercase()
            return when {
                "airpods" in lower || "beats" in lower -> "Apple / Beats"
                "galaxy buds" in lower || "buds" in lower && "samsung" in lower -> "Samsung"
                "wf-" in lower || "wh-" in lower || "sony" in lower -> "Sony"
                "bose" in lower || "quietcomfort" in lower -> "Bose"
                "sennheiser" in lower || "momentum" in lower -> "Sennheiser"
                "soundcore" in lower || "liberty" in lower -> "Anker Soundcore"
                "nothing" in lower || "ear (" in lower -> "Nothing"
                "redmi" in lower || "xiaomi" in lower -> "Xiaomi"
                "freebuds" in lower || "huawei" in lower -> "Huawei"
                "jabra" in lower -> "Jabra"
                else -> "Unknown Vendor"
            }
        }

        private fun detectVendorFromManufacturerData(record: android.bluetooth.le.ScanRecord?): String? {
            val mfg = record?.manufacturerSpecificData ?: return null
            if (mfg.size() == 0) return null
            for (i in 0 until mfg.size()) {
                return when (mfg.keyAt(i)) {
                    0x004C -> "Apple (BLE Continuity / Audio)"
                    0x0075 -> "Samsung Electronics"
                    0x012D -> "Sony Corporation"
                    0x009E -> "Bose Corporation"
                    0x00E0 -> "Google"
                    0x038F -> "Xiaomi"
                    0x027D -> "Huawei"
                    0x0067 -> "GN Audio / Jabra"
                    0x0499 -> "Razer / Audio Partner"
                    else -> continue
                }
            }
            return null
        }

        fun bondStateLabel(bondState: Int): String = when (bondState) {
            BluetoothDevice.BOND_BONDED -> "Paired"
            BluetoothDevice.BOND_BONDING -> "Pairing..."
            else -> "Unpaired"
        }
    }
}
