package com.example.bluetooth

import android.annotation.SuppressLint
import android.bluetooth.BluetoothDevice
import android.bluetooth.BluetoothGatt
import android.bluetooth.BluetoothGattCallback
import android.bluetooth.BluetoothProfile
import android.content.Context
import android.content.Intent
import android.provider.Settings
import java.util.concurrent.ConcurrentHashMap

class BluetoothConnector(
    context: Context,
    private val stateMonitor: BluetoothStateMonitor,
    private val permissions: BluetoothPermissions,
    private val batteryMonitor: BluetoothBatteryMonitor,
    private val signalAnalyzer: BluetoothSignalAnalyzer
) {
    private val appContext = context.applicationContext
    private val activeGattSessions = ConcurrentHashMap<String, BluetoothGatt>()

    @SuppressLint("MissingPermission")
    fun initiatePairing(address: String): ConnectionActionResult {
        if (!permissions.hasConnectPermission()) {
            return ConnectionActionResult.Failure("Grant Bluetooth Connect permission before pairing.")
        }
        val adapter = stateMonitor.adapter
            ?: return ConnectionActionResult.Failure("Bluetooth adapter unavailable.")
        if (!adapter.isEnabled) {
            return ConnectionActionResult.Failure("Enable Bluetooth before pairing.")
        }
        val device = try {
            adapter.getRemoteDevice(address)
        } catch (_: IllegalArgumentException) {
            return ConnectionActionResult.Failure("Cannot pair: device address ($address) is not a valid Bluetooth MAC.")
        }
        return try {
            when (device.bondState) {
                BluetoothDevice.BOND_BONDED ->
                    ConnectionActionResult.Success("Device is already paired in Android Bluetooth.")
                BluetoothDevice.BOND_BONDING ->
                    ConnectionActionResult.Success("Pairing is already in progress.")
                else -> {
                    val started = device.createBond()
                    if (started) {
                        ConnectionActionResult.Success("System pairing initiated. Confirm pairing dialog if prompted.")
                    } else {
                        ConnectionActionResult.RequiresSystemSettings(
                            "Device declined direct app bonding; complete pairing in Android Bluetooth Settings."
                        )
                    }
                }
            }
        } catch (e: SecurityException) {
            ConnectionActionResult.Failure("Pairing blocked by OS permission: ${e.message}")
        }
    }

    @SuppressLint("MissingPermission")
    fun connectBleGatt(
        address: String,
        onStateUpdated: (address: String, gattConnected: Boolean) -> Unit
    ): ConnectionActionResult {
        if (!permissions.hasConnectPermission()) {
            return ConnectionActionResult.Failure("Grant Bluetooth Connect permission first.")
        }
        val adapter = stateMonitor.adapter
            ?: return ConnectionActionResult.Failure("Bluetooth adapter unavailable.")
        val device = try {
            adapter.getRemoteDevice(address)
        } catch (_: IllegalArgumentException) {
            return ConnectionActionResult.RequiresSystemSettings(
                "Audio profile connections for this route are managed in Android Bluetooth Settings."
            )
        }

        // Disconnect any previous GATT session for this address
        activeGattSessions.remove(address)?.let {
            try { it.disconnect(); it.close() } catch (_: Exception) {}
        }

        return try {
            val gatt = device.connectGatt(
                appContext,
                false,
                object : BluetoothGattCallback() {
                    override fun onConnectionStateChange(g: BluetoothGatt, status: Int, newState: Int) {
                        if (newState == BluetoothProfile.STATE_CONNECTED) {
                            activeGattSessions[address] = g
                            onStateUpdated(address, true)
                            g.readRemoteRssi()
                            g.discoverServices()
                        } else if (newState == BluetoothProfile.STATE_DISCONNECTED) {
                            activeGattSessions.remove(address)
                            g.close()
                            onStateUpdated(address, false)
                        }
                    }

                    override fun onReadRemoteRssi(g: BluetoothGatt, rssi: Int, status: Int) {
                        if (status == BluetoothGatt.GATT_SUCCESS) {
                            signalAnalyzer.recordRssi(address, rssi)
                            onStateUpdated(address, true)
                        }
                    }

                    override fun onServicesDiscovered(g: BluetoothGatt, status: Int) {
                        if (status == BluetoothGatt.GATT_SUCCESS) {
                            val batteryChar = g.getService(BATTERY_SERVICE_UUID)
                                ?.getCharacteristic(BATTERY_LEVEL_CHAR_UUID)
                            if (batteryChar != null) {
                                @Suppress("DEPRECATION")
                                g.readCharacteristic(batteryChar)
                            }
                        }
                    }

                    @Deprecated("Deprecated in API 33, retained for minSdk 24 compatibility")
                    override fun onCharacteristicRead(
                        g: BluetoothGatt,
                        characteristic: android.bluetooth.BluetoothGattCharacteristic,
                        status: Int
                    ) {
                        if (status == BluetoothGatt.GATT_SUCCESS &&
                            characteristic.uuid == BATTERY_LEVEL_CHAR_UUID
                        ) {
                            @Suppress("DEPRECATION")
                            val pct = characteristic.getIntValue(
                                android.bluetooth.BluetoothGattCharacteristic.FORMAT_UINT8, 0
                            )
                            if (pct != null && pct in 0..100) {
                                batteryMonitor.recordReading(address, pct, BatterySource.BLE_GATT_BAS)
                                onStateUpdated(address, true)
                            }
                        }
                    }

                    override fun onCharacteristicRead(
                        g: BluetoothGatt,
                        characteristic: android.bluetooth.BluetoothGattCharacteristic,
                        value: ByteArray,
                        status: Int
                    ) {
                        if (status == BluetoothGatt.GATT_SUCCESS &&
                            characteristic.uuid == BATTERY_LEVEL_CHAR_UUID &&
                            value.isNotEmpty()
                        ) {
                            val pct = value[0].toInt() and 0xFF
                            if (pct in 0..100) {
                                batteryMonitor.recordReading(address, pct, BatterySource.BLE_GATT_BAS)
                                onStateUpdated(address, true)
                            }
                        }
                    }
                },
                BluetoothDevice.TRANSPORT_LE
            )
            if (gatt != null) {
                activeGattSessions[address] = gatt
                ConnectionActionResult.Success(
                    "BLE GATT link requested. Note: A2DP/HFP media audio connects via Android Bluetooth Settings."
                )
            } else {
                ConnectionActionResult.RequiresSystemSettings(
                    "Open Android Bluetooth Settings to connect audio profiles."
                )
            }
        } catch (e: SecurityException) {
            ConnectionActionResult.Failure("GATT connect blocked: ${e.message}")
        }
    }

    @SuppressLint("MissingPermission")
    fun disconnectBleGatt(address: String): ConnectionActionResult {
        val existing = activeGattSessions.remove(address)
        return if (existing != null) {
            try {
                existing.disconnect()
                existing.close()
            } catch (_: Exception) {
            }
            ConnectionActionResult.Success("Closed app BLE GATT session for $address.")
        } else {
            ConnectionActionResult.RequiresSystemSettings(
                "Android reserves system A2DP/HFP audio disconnect & Forget actions for Android Bluetooth Settings (no unsupported hidden APIs used)."
            )
        }
    }

    fun isGattConnected(address: String): Boolean = activeGattSessions.containsKey(address)

    fun openSystemBluetoothSettings() {
        val intent = Intent(Settings.ACTION_BLUETOOTH_SETTINGS).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        appContext.startActivity(intent)
    }

    fun requestForgetDeviceInfo(): ConnectionActionResult {
        return ConnectionActionResult.RequiresSystemSettings(
            "Android does not expose a public unpair/forget API to third-party apps (removeBond is restricted). Opening Bluetooth Settings to unpair safely."
        )
    }

    @SuppressLint("MissingPermission")
    fun closeAll() {
        activeGattSessions.values.forEach { gatt ->
            try {
                gatt.disconnect()
                gatt.close()
            } catch (_: Exception) {
            }
        }
        activeGattSessions.clear()
    }
}
