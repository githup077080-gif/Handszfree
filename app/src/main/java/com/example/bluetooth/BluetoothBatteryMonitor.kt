package com.example.bluetooth

import android.annotation.SuppressLint
import android.bluetooth.BluetoothDevice
import android.bluetooth.BluetoothGatt
import android.bluetooth.BluetoothGattCallback
import android.bluetooth.BluetoothGattCharacteristic
import android.bluetooth.BluetoothHeadset
import android.bluetooth.BluetoothProfile
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.os.Build
import android.util.Log
import androidx.core.content.ContextCompat
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.asSharedFlow
import java.util.UUID
import java.util.concurrent.ConcurrentHashMap

private const val TAG = "BtBatteryMonitor"
private const val ACTION_BATTERY_LEVEL_CHANGED = "android.bluetooth.device.action.BATTERY_LEVEL_CHANGED"
private const val EXTRA_BATTERY_LEVEL = "android.bluetooth.device.extra.BATTERY_LEVEL"

val BATTERY_SERVICE_UUID: UUID = UUID.fromString("0000180f-0000-1000-8000-00805f9b34fb")
val BATTERY_LEVEL_CHAR_UUID: UUID = UUID.fromString("00002a19-0000-1000-8000-00805f9b34fb")

class BluetoothBatteryMonitor(
    context: Context,
    private val permissions: BluetoothPermissions
) {
    private val appContext = context.applicationContext
    private val readingsByAddress = ConcurrentHashMap<String, BatteryReading.Available>()
    private val _batteryUpdates = MutableSharedFlow<Pair<String, BatteryReading.Available>>(extraBufferCapacity = 32)
    val batteryUpdates: SharedFlow<Pair<String, BatteryReading.Available>> = _batteryUpdates.asSharedFlow()

    private var registered = false

    private val batteryReceiver = object : BroadcastReceiver() {
        override fun onReceive(context: Context?, intent: Intent?) {
            val action = intent?.action ?: return
            when (action) {
                ACTION_BATTERY_LEVEL_CHANGED -> {
                    val device = extractDevice(intent) ?: return
                    val level = intent.getIntExtra(EXTRA_BATTERY_LEVEL, -1)
                    if (level in 0..100) {
                        recordReading(safeAddress(device), level, BatterySource.OS_BROADCAST)
                    }
                }
                BluetoothHeadset.ACTION_VENDOR_SPECIFIC_HEADSET_EVENT -> {
                    val device = extractDevice(intent) ?: return
                    val cmd = intent.getStringExtra(BluetoothHeadset.EXTRA_VENDOR_SPECIFIC_HEADSET_EVENT_CMD) ?: return
                    val args = intent.getSerializableExtra(BluetoothHeadset.EXTRA_VENDOR_SPECIFIC_HEADSET_EVENT_ARGS) as? Array<*>
                        ?: return
                    parseVendorBatteryEvent(cmd, args)?.let { pct ->
                        recordReading(safeAddress(device), pct, BatterySource.HFP_VENDOR_AT)
                    }
                }
            }
        }
    }

    fun start() {
        if (registered) return
        val filter = IntentFilter().apply {
            addAction(ACTION_BATTERY_LEVEL_CHANGED)
            addAction(BluetoothHeadset.ACTION_VENDOR_SPECIFIC_HEADSET_EVENT)
            addCategory(BluetoothHeadset.VENDOR_SPECIFIC_HEADSET_EVENT_COMPANY_ID_CATEGORY + ".76") // Apple
            addCategory(BluetoothHeadset.VENDOR_SPECIFIC_HEADSET_EVENT_COMPANY_ID_CATEGORY + ".85") // Plantronics
        }
        ContextCompat.registerReceiver(appContext, batteryReceiver, filter, ContextCompat.RECEIVER_EXPORTED)
        registered = true
    }

    fun stop() {
        if (!registered) return
        try {
            appContext.unregisterReceiver(batteryReceiver)
        } catch (_: Exception) {
        }
        registered = false
    }

    fun getBatteryReading(address: String): BatteryReading {
        return readingsByAddress[address] ?: BatteryReading.Unavailable
    }

    fun recordReading(
        address: String,
        percent: Int,
        source: BatterySource,
        leftPercent: Int? = null,
        rightPercent: Int? = null,
        casePercent: Int? = null
    ) {
        if (percent !in 0..100) return
        val existing = readingsByAddress[address]
        val reading = BatteryReading.Available(
            percent = percent,
            source = source,
            updatedAtMs = System.currentTimeMillis(),
            leftPercent = leftPercent?.takeIf { it in 0..100 } ?: existing?.leftPercent,
            rightPercent = rightPercent?.takeIf { it in 0..100 } ?: existing?.rightPercent,
            casePercent = casePercent?.takeIf { it in 0..100 } ?: existing?.casePercent
        )
        readingsByAddress[address] = reading
        _batteryUpdates.tryEmit(address to reading)
    }

    /**
     * Reads standard BLE Battery Service (0x180F / 0x2A19) via public BluetoothGatt API when supported by the earbuds.
     */
    @SuppressLint("MissingPermission")
    fun probeBleBatteryService(device: BluetoothDevice, onFinished: (BatteryReading) -> Unit) {
        if (!permissions.hasConnectPermission()) {
            onFinished(BatteryReading.Unavailable)
            return
        }
        try {
            device.connectGatt(
                appContext,
                false,
                object : BluetoothGattCallback() {
                    override fun onConnectionStateChange(gatt: BluetoothGatt, status: Int, newState: Int) {
                        if (newState == BluetoothProfile.STATE_CONNECTED && status == BluetoothGatt.GATT_SUCCESS) {
                            gatt.discoverServices()
                        } else if (newState == BluetoothProfile.STATE_DISCONNECTED) {
                            gatt.close()
                        }
                    }

                    override fun onServicesDiscovered(gatt: BluetoothGatt, status: Int) {
                        val batteryChar = gatt.getService(BATTERY_SERVICE_UUID)
                            ?.getCharacteristic(BATTERY_LEVEL_CHAR_UUID)
                        if (status == BluetoothGatt.GATT_SUCCESS && batteryChar != null) {
                            @Suppress("DEPRECATION")
                            gatt.readCharacteristic(batteryChar)
                        } else {
                            gatt.disconnect()
                            gatt.close()
                            onFinished(getBatteryReading(safeAddress(device)))
                        }
                    }

                    @Deprecated("Deprecated in API 33, retained for minSdk 24 compatibility")
                    override fun onCharacteristicRead(
                        gatt: BluetoothGatt,
                        characteristic: BluetoothGattCharacteristic,
                        status: Int
                    ) {
                        if (status == BluetoothGatt.GATT_SUCCESS && characteristic.uuid == BATTERY_LEVEL_CHAR_UUID) {
                            @Suppress("DEPRECATION")
                            val level = characteristic.getIntValue(BluetoothGattCharacteristic.FORMAT_UINT8, 0)
                            if (level != null && level in 0..100) {
                                recordReading(safeAddress(device), level, BatterySource.BLE_GATT_BAS)
                            }
                        }
                        gatt.disconnect()
                        gatt.close()
                        onFinished(getBatteryReading(safeAddress(device)))
                    }

                    override fun onCharacteristicRead(
                        gatt: BluetoothGatt,
                        characteristic: BluetoothGattCharacteristic,
                        value: ByteArray,
                        status: Int
                    ) {
                        if (status == BluetoothGatt.GATT_SUCCESS &&
                            characteristic.uuid == BATTERY_LEVEL_CHAR_UUID &&
                            value.isNotEmpty()
                        ) {
                            val level = value[0].toInt() and 0xFF
                            if (level in 0..100) {
                                recordReading(safeAddress(device), level, BatterySource.BLE_GATT_BAS)
                            }
                        }
                        gatt.disconnect()
                        gatt.close()
                        onFinished(getBatteryReading(safeAddress(device)))
                    }
                },
                BluetoothDevice.TRANSPORT_LE
            )
        } catch (e: Exception) {
            Log.w(TAG, "BLE GATT battery probe skipped: ${e.message}")
            onFinished(getBatteryReading(safeAddress(device)))
        }
    }

    internal fun parseVendorBatteryEvent(command: String, args: Array<*>): Int? {
        return try {
            when {
                // +IPHONEACCEV: count, key1, val1, ... where key==1 is battery level (0..9 -> 10%..100%)
                command.equals("+IPHONEACCEV", ignoreCase = true) && args.size >= 3 -> {
                    val numbers = args.mapNotNull { (it as? Number)?.toInt() ?: it?.toString()?.toIntOrNull() }
                    val count = numbers.firstOrNull() ?: 0
                    var i = 1
                    var result: Int? = null
                    repeat(count) {
                        if (i + 1 < numbers.size) {
                            val key = numbers[i]
                            val value = numbers[i + 1]
                            if (key == 1 && value in 0..9) {
                                result = ((value + 1) * 10).coerceIn(0, 100)
                            }
                            i += 2
                        }
                    }
                    result
                }
                // +XEVENT=BATTERY,<level>,<numLevels>,...
                command.equals("+XEVENT", ignoreCase = true) && args.size >= 3 -> {
                    val tag = args[0]?.toString() ?: return null
                    if (!tag.equals("BATTERY", ignoreCase = true)) return null
                    val level = (args[1] as? Number)?.toInt() ?: args[1]?.toString()?.toIntOrNull() ?: return null
                    val max = (args[2] as? Number)?.toInt() ?: args[2]?.toString()?.toIntOrNull() ?: 100
                    if (max > 0 && level in 0..max) ((level * 100f) / max).toInt().coerceIn(0, 100) else null
                }
                else -> null
            }
        } catch (_: Exception) {
            null
        }
    }

    private fun extractDevice(intent: Intent): BluetoothDevice? {
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            intent.getParcelableExtra(BluetoothDevice.EXTRA_DEVICE, BluetoothDevice::class.java)
        } else {
            @Suppress("DEPRECATION")
            intent.getParcelableExtra(BluetoothDevice.EXTRA_DEVICE)
        }
    }

    private fun safeAddress(device: BluetoothDevice): String {
        return try {
            device.address ?: "Unknown"
        } catch (_: SecurityException) {
            "Restricted"
        }
    }
}
