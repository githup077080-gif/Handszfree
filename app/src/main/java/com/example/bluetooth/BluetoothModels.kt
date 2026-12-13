package com.example.bluetooth

enum class BluetoothAdapterState(val label: String) {
    ON("Enabled"),
    OFF("Disabled"),
    TURNING_ON("Turning On..."),
    TURNING_OFF("Turning Off..."),
    UNAVAILABLE("No Bluetooth Hardware")
}

enum class BluetoothTransportType(val label: String) {
    CLASSIC("Classic BR/EDR"),
    BLE("BLE"),
    DUAL("Dual (Classic + BLE)"),
    LE_AUDIO("LE Audio"),
    OS_AUDIO_ROUTE("OS Audio Route")
}

enum class BluetoothScanMode(val labelEn: String, val labelFa: String) {
    AUTO_DUAL("BLE + Classic", "بلوتوث کم‌مصرف + کلاسیک"),
    BLE_ONLY("BLE Only", "فقط BLE"),
    CLASSIC_ONLY("Classic Only", "فقط کلاسیک")
}

sealed interface BluetoothScanState {
    data object Idle : BluetoothScanState
    data class Scanning(
        val mode: BluetoothScanMode,
        val activePhase: String,
        val progress: Float,
        val elapsedSeconds: Int,
        val totalSeconds: Int
    ) : BluetoothScanState
    data class Completed(val foundCount: Int, val timedOut: Boolean) : BluetoothScanState
    data class Error(val message: String) : BluetoothScanState
}

enum class BatterySource(val label: String) {
    UNAVAILABLE("Unavailable"),
    OS_BROADCAST("OS Battery Intent"),
    HFP_VENDOR_AT("HFP Vendor AT"),
    BLE_GATT_BAS("BLE Battery Service (0x180F)")
}

sealed interface BatteryReading {
    data object Unavailable : BatteryReading
    data class Available(
        val percent: Int, // 0..100 (0 is real 0%, never used for Unavailable)
        val source: BatterySource,
        val updatedAtMs: Long,
        val leftPercent: Int? = null,
        val rightPercent: Int? = null,
        val casePercent: Int? = null
    ) : BatteryReading {
        val hasComponentLevels: Boolean
            get() = leftPercent != null || rightPercent != null || casePercent != null
    }
}

enum class SignalQualityTier(val label: String) {
    EXCELLENT("Excellent"),
    GOOD("Good"),
    FAIR("Fair"),
    WEAK("Weak"),
    UNAVAILABLE("No Active Signal")
}

data class SignalTelemetry(
    val rssiDbm: Int?,
    val qualityTier: SignalQualityTier,
    val proximityNote: String,
    val measuredAtMs: Long?
)

data class BluetoothAudioDevice(
    val id: String,
    val name: String,
    val address: String,
    val isConnected: Boolean,
    val isPaired: Boolean,
    val isActiveAudioRoute: Boolean,
    val deviceTypeLabel: String,
    val rssiDbm: Int?,
    val batteryPercent: Int?,
    val sampleRatesHz: List<Int>,
    val channelCounts: List<Int>,
    val supportsLeAudio: Boolean,
    val majorDeviceClass: String,
    val transportType: BluetoothTransportType = BluetoothTransportType.CLASSIC,
    val vendorHint: String = "Unknown Vendor",
    val batteryReading: BatteryReading = BatteryReading.Unavailable,
    val signalTelemetry: SignalTelemetry = SignalTelemetry(
        rssiDbm = null,
        qualityTier = SignalQualityTier.UNAVAILABLE,
        proximityNote = "Run BLE/Classic scan or GATT link to sample RSSI",
        measuredAtMs = null
    ),
    val serviceUuids: List<String> = emptyList(),
    val bondStateLabel: String = if (isPaired) "Paired" else "Unpaired",
    val isEarbudCandidate: Boolean = true,
    val isGattConnected: Boolean = false
)

data class AudioOutputRoute(
    val id: Int,
    val name: String,
    val typeLabel: String,
    val address: String,
    val sampleRatesHz: List<Int>,
    val channelCounts: List<Int>,
    val encodings: List<String>,
    val isBluetooth: Boolean,
    val isLeAudio: Boolean,
    val isActiveMediaOrComm: Boolean
)

data class BluetoothCodecReport(
    val activeCodecLabel: String,
    val supportedA2dpCodecs: List<String>,
    val routeEncodings: List<String>,
    val leAudioLc3Capable: Boolean,
    val hardwareLimitationNote: String
)

data class MultiOutputState(
    val leAudioUnicastStatus: String,
    val leAudioBroadcastStatus: String,
    val broadcastAssistantStatus: String,
    val simultaneousPlaybackSupported: Boolean,
    val activeLeAudioGroupDevices: List<String>,
    val selectedOutputIds: Set<Int>,
    val explanation: String
)

data class BluetoothPermissionState(
    val sdkInt: Int,
    val hasConnectPermission: Boolean,
    val hasScanPermission: Boolean,
    val requiresLocationForScan: Boolean,
    val isLocationEnabled: Boolean,
    val missingPermissions: List<String>
) {
    val allRequiredGranted: Boolean
        get() = hasConnectPermission && hasScanPermission && (!requiresLocationForScan || isLocationEnabled)
}

sealed interface ConnectionActionResult {
    data class Success(val message: String) : ConnectionActionResult
    data class RequiresSystemSettings(val message: String) : ConnectionActionResult
    data class Failure(val message: String) : ConnectionActionResult
}

data class HardwareCapabilityStatus(
    val bluetoothEnabled: Boolean,
    val hasConnectPermission: Boolean,
    val hasScanPermission: Boolean,
    val activeRouteName: String,
    val activeRouteType: String,
    val activeSampleRateHz: Int?,
    val leAudioUnicastSupported: String,
    val leAudioBroadcastSupported: String,
    val multiOutputNote: String,
    val activeCodecHint: String,
    val adapterState: BluetoothAdapterState = BluetoothAdapterState.OFF,
    val availableOutputs: List<AudioOutputRoute> = emptyList(),
    val codecReport: BluetoothCodecReport? = null,
    val multiOutputState: MultiOutputState? = null
)
