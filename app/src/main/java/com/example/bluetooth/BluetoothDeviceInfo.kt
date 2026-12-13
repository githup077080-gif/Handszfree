package com.example.bluetooth

/**
 * Normalized hardware & capability snapshot for a discovered, paired, or connected
 * Bluetooth audio device, derived strictly from public Android APIs.
 */
data class BluetoothDeviceInfo(
    val id: String,
    val name: String,
    val address: String,
    val vendorHint: String,
    val deviceTypeLabel: String,
    val majorDeviceClass: String,
    val transportType: BluetoothTransportType,
    val isPaired: Boolean,
    val isConnected: Boolean,
    val isActiveAudioRoute: Boolean,
    val supportsLeAudio: Boolean,
    val batteryReading: BatteryReading,
    val signalTelemetry: SignalTelemetry,
    val sampleRatesHz: List<Int>,
    val channelCounts: List<Int>,
    val serviceUuids: List<String>,
    val isEarbudCandidate: Boolean
) {
    val isBatteryAvailable: Boolean
        get() = batteryReading is BatteryReading.Available

    val primaryBatteryPercent: Int?
        get() = (batteryReading as? BatteryReading.Available)?.percent

    val leftEarbudBatteryPercent: Int?
        get() = (batteryReading as? BatteryReading.Available)?.leftPercent

    val rightEarbudBatteryPercent: Int?
        get() = (batteryReading as? BatteryReading.Available)?.rightPercent

    val chargingCaseBatteryPercent: Int?
        get() = (batteryReading as? BatteryReading.Available)?.casePercent

    companion object {
        fun fromAudioDevice(device: BluetoothAudioDevice): BluetoothDeviceInfo = BluetoothDeviceInfo(
            id = device.id,
            name = device.name,
            address = device.address,
            vendorHint = device.vendorHint,
            deviceTypeLabel = device.deviceTypeLabel,
            majorDeviceClass = device.majorDeviceClass,
            transportType = device.transportType,
            isPaired = device.isPaired,
            isConnected = device.isConnected,
            isActiveAudioRoute = device.isActiveAudioRoute,
            supportsLeAudio = device.supportsLeAudio,
            batteryReading = device.batteryReading,
            signalTelemetry = device.signalTelemetry,
            sampleRatesHz = device.sampleRatesHz,
            channelCounts = device.channelCounts,
            serviceUuids = device.serviceUuids,
            isEarbudCandidate = device.isEarbudCandidate
        )
    }
}

fun BluetoothAudioDevice.toDeviceInfo(): BluetoothDeviceInfo =
    BluetoothDeviceInfo.fromAudioDevice(this)
