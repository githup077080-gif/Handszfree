package com.example.bluetooth

import com.example.data.local.BatterySampleEntity
import com.example.data.local.BluetoothDeviceHistoryEntity
import com.example.data.local.BluetoothTelemetryEntity
import com.example.data.local.HendzfreeDao
import kotlinx.coroutines.flow.Flow
import java.util.UUID

class BluetoothRepository(
    private val dao: HendzfreeDao
) {
    val deviceHistory: Flow<List<BluetoothDeviceHistoryEntity>> = dao.observeBluetoothDeviceHistory()
    val telemetryLogs: Flow<List<BluetoothTelemetryEntity>> = dao.observeBluetoothTelemetryLogs()

    suspend fun recordDiscoveredOrPairedDevice(device: BluetoothAudioDevice) {
        val now = System.currentTimeMillis()
        dao.upsertBluetoothDeviceHistory(
            BluetoothDeviceHistoryEntity(
                address = device.address,
                name = device.name,
                deviceTypeLabel = device.deviceTypeLabel,
                vendorHint = device.vendorHint,
                transportType = device.transportType.label,
                isPaired = device.isPaired,
                lastConnected = device.isConnected,
                lastRssiDbm = device.rssiDbm,
                lastBatteryPercent = device.batteryPercent,
                supportsLeAudio = device.supportsLeAudio,
                lastSeenAtMs = now,
                lastConnectedAtMs = if (device.isConnected) now else null
            )
        )
    }

    suspend fun logTelemetryEvent(
        address: String,
        name: String,
        eventType: String,
        rssiDbm: Int? = null,
        batteryPercent: Int? = null,
        detail: String = ""
    ) {
        val now = System.currentTimeMillis()
        dao.insertBluetoothTelemetryLog(
            BluetoothTelemetryEntity(
                id = "btlog_${UUID.randomUUID().toString().take(12)}",
                deviceAddress = address,
                deviceName = name,
                eventType = eventType,
                rssiDbm = rssiDbm,
                batteryPercent = batteryPercent,
                detail = detail,
                timestampMs = now
            )
        )
        if (batteryPercent != null && batteryPercent in 0..100) {
            dao.upsertBatterySample(
                BatterySampleEntity(
                    id = "bat_${UUID.randomUUID().toString().take(12)}",
                    deviceName = name,
                    deviceAddress = address,
                    batteryPercent = batteryPercent,
                    timestampMs = now
                )
            )
        }
    }

    suspend fun removeDeviceHistory(address: String) {
        dao.deleteBluetoothDeviceHistory(address)
    }
}
