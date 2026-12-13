package com.example.bluetooth

import android.annotation.SuppressLint
import android.bluetooth.BluetoothA2dp
import android.bluetooth.BluetoothAdapter
import android.bluetooth.BluetoothDevice
import android.bluetooth.BluetoothHeadset
import android.bluetooth.BluetoothLeAudio
import android.bluetooth.BluetoothManager as AndroidBluetoothManager
import android.bluetooth.BluetoothProfile
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.os.Build
import android.util.Log
import androidx.core.content.ContextCompat
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow

private const val TAG = "BtStateMonitor"

sealed interface BluetoothHardwareEvent {
    data class AdapterStateChanged(val state: BluetoothAdapterState) : BluetoothHardwareEvent
    data class DeviceDiscoveredClassic(val device: BluetoothDevice, val rssiDbm: Int?) : BluetoothHardwareEvent
    data object ClassicDiscoveryStarted : BluetoothHardwareEvent
    data object ClassicDiscoveryFinished : BluetoothHardwareEvent
    data class AclConnectionChanged(
        val address: String,
        val name: String,
        val connected: Boolean
    ) : BluetoothHardwareEvent
    data class BondStateChanged(
        val address: String,
        val name: String,
        val bondState: Int
    ) : BluetoothHardwareEvent
    data class ProfileConnectionChanged(val profileName: String, val address: String, val state: Int) : BluetoothHardwareEvent
    data class ProfileProxiesUpdated(val profile: Int) : BluetoothHardwareEvent
}

class BluetoothStateMonitor(
    context: Context,
    private val permissions: BluetoothPermissions
) {
    private val appContext = context.applicationContext
    private val androidBtManager = appContext.getSystemService(Context.BLUETOOTH_SERVICE) as? AndroidBluetoothManager
    val adapter: BluetoothAdapter? = androidBtManager?.adapter

    private val _adapterState = MutableStateFlow(readAdapterState())
    val adapterState: StateFlow<BluetoothAdapterState> = _adapterState.asStateFlow()

    private val _events = MutableSharedFlow<BluetoothHardwareEvent>(extraBufferCapacity = 64)
    val events: SharedFlow<BluetoothHardwareEvent> = _events.asSharedFlow()

    @Volatile
    var a2dpProxy: BluetoothA2dp? = null
        private set

    @Volatile
    var headsetProxy: BluetoothHeadset? = null
        private set

    @Volatile
    var leAudioProxy: BluetoothProfile? = null
        private set

    private var registered = false

    private val profileListener = object : BluetoothProfile.ServiceListener {
        override fun onServiceConnected(profile: Int, proxy: BluetoothProfile?) {
            when (profile) {
                BluetoothProfile.A2DP -> a2dpProxy = proxy as? BluetoothA2dp
                BluetoothProfile.HEADSET -> headsetProxy = proxy as? BluetoothHeadset
                else -> if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
                    profile == BluetoothProfile.LE_AUDIO
                ) {
                    leAudioProxy = proxy
                }
            }
            _events.tryEmit(BluetoothHardwareEvent.ProfileProxiesUpdated(profile))
        }

        override fun onServiceDisconnected(profile: Int) {
            when (profile) {
                BluetoothProfile.A2DP -> a2dpProxy = null
                BluetoothProfile.HEADSET -> headsetProxy = null
                else -> if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
                    profile == BluetoothProfile.LE_AUDIO
                ) {
                    leAudioProxy = null
                }
            }
            _events.tryEmit(BluetoothHardwareEvent.ProfileProxiesUpdated(profile))
        }
    }

    private val receiver = object : BroadcastReceiver() {
        @SuppressLint("MissingPermission")
        override fun onReceive(context: Context?, intent: Intent?) {
            val action = intent?.action ?: return
            when (action) {
                BluetoothAdapter.ACTION_STATE_CHANGED -> {
                    val state = readAdapterState(intent.getIntExtra(BluetoothAdapter.EXTRA_STATE, BluetoothAdapter.ERROR))
                    _adapterState.value = state
                    _events.tryEmit(BluetoothHardwareEvent.AdapterStateChanged(state))
                }
                BluetoothAdapter.ACTION_DISCOVERY_STARTED -> {
                    _events.tryEmit(BluetoothHardwareEvent.ClassicDiscoveryStarted)
                }
                BluetoothAdapter.ACTION_DISCOVERY_FINISHED -> {
                    _events.tryEmit(BluetoothHardwareEvent.ClassicDiscoveryFinished)
                }
                BluetoothDevice.ACTION_FOUND -> {
                    val dev = extractDevice(intent) ?: return
                    val rawRssi = intent.getShortExtra(BluetoothDevice.EXTRA_RSSI, Short.MIN_VALUE).toInt()
                    val rssi = if (rawRssi != Short.MIN_VALUE.toInt()) rawRssi else null
                    _events.tryEmit(BluetoothHardwareEvent.DeviceDiscoveredClassic(dev, rssi))
                }
                BluetoothDevice.ACTION_ACL_CONNECTED,
                BluetoothDevice.ACTION_ACL_DISCONNECTED -> {
                    val dev = extractDevice(intent) ?: return
                    val connected = action == BluetoothDevice.ACTION_ACL_CONNECTED
                    val address = safeAddress(dev)
                    val name = safeName(dev) ?: address
                    _events.tryEmit(BluetoothHardwareEvent.AclConnectionChanged(address, name, connected))
                }
                BluetoothDevice.ACTION_BOND_STATE_CHANGED -> {
                    val dev = extractDevice(intent) ?: return
                    val bondState = intent.getIntExtra(BluetoothDevice.EXTRA_BOND_STATE, BluetoothDevice.BOND_NONE)
                    val address = safeAddress(dev)
                    val name = safeName(dev) ?: address
                    _events.tryEmit(BluetoothHardwareEvent.BondStateChanged(address, name, bondState))
                }
                BluetoothA2dp.ACTION_CONNECTION_STATE_CHANGED,
                BluetoothHeadset.ACTION_CONNECTION_STATE_CHANGED -> {
                    val dev = extractDevice(intent) ?: return
                    val state = intent.getIntExtra(BluetoothProfile.EXTRA_STATE, BluetoothProfile.STATE_DISCONNECTED)
                    val profileName = if (action == BluetoothA2dp.ACTION_CONNECTION_STATE_CHANGED) "A2DP" else "HFP"
                    _events.tryEmit(BluetoothHardwareEvent.ProfileConnectionChanged(profileName, safeAddress(dev), state))
                }
                else -> {
                    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
                        action == BluetoothLeAudio.ACTION_LE_AUDIO_CONNECTION_STATE_CHANGED
                    ) {
                        val dev = extractDevice(intent) ?: return
                        val state = intent.getIntExtra(BluetoothProfile.EXTRA_STATE, BluetoothProfile.STATE_DISCONNECTED)
                        _events.tryEmit(BluetoothHardwareEvent.ProfileConnectionChanged("LE_AUDIO", safeAddress(dev), state))
                    }
                }
            }
        }
    }

    fun start() {
        _adapterState.value = readAdapterState()
        if (!registered) {
            val filter = IntentFilter().apply {
                addAction(BluetoothAdapter.ACTION_STATE_CHANGED)
                addAction(BluetoothAdapter.ACTION_DISCOVERY_STARTED)
                addAction(BluetoothAdapter.ACTION_DISCOVERY_FINISHED)
                addAction(BluetoothDevice.ACTION_FOUND)
                addAction(BluetoothDevice.ACTION_ACL_CONNECTED)
                addAction(BluetoothDevice.ACTION_ACL_DISCONNECTED)
                addAction(BluetoothDevice.ACTION_BOND_STATE_CHANGED)
                addAction(BluetoothA2dp.ACTION_CONNECTION_STATE_CHANGED)
                addAction(BluetoothHeadset.ACTION_CONNECTION_STATE_CHANGED)
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                    addAction(BluetoothLeAudio.ACTION_LE_AUDIO_CONNECTION_STATE_CHANGED)
                }
            }
            ContextCompat.registerReceiver(appContext, receiver, filter, ContextCompat.RECEIVER_EXPORTED)
            registered = true
        }
        try {
            adapter?.getProfileProxy(appContext, profileListener, BluetoothProfile.A2DP)
            adapter?.getProfileProxy(appContext, profileListener, BluetoothProfile.HEADSET)
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                adapter?.getProfileProxy(appContext, profileListener, BluetoothProfile.LE_AUDIO)
            }
        } catch (e: Exception) {
            Log.w(TAG, "Unable to attach profile proxies: ${e.message}")
        }
    }

    fun stop() {
        if (registered) {
            try {
                appContext.unregisterReceiver(receiver)
            } catch (_: Exception) {
            }
            registered = false
        }
        a2dpProxy?.let {
            try { adapter?.closeProfileProxy(BluetoothProfile.A2DP, it) } catch (_: Exception) {}
            a2dpProxy = null
        }
        headsetProxy?.let {
            try { adapter?.closeProfileProxy(BluetoothProfile.HEADSET, it) } catch (_: Exception) {}
            headsetProxy = null
        }
        leAudioProxy?.let {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                try { adapter?.closeProfileProxy(BluetoothProfile.LE_AUDIO, it) } catch (_: Exception) {}
            }
            leAudioProxy = null
        }
    }

    @SuppressLint("MissingPermission")
    fun isDeviceConnectedViaProfiles(device: BluetoothDevice): Boolean {
        if (!permissions.hasConnectPermission()) return false
        val addr = safeAddress(device)
        val a2dp = try {
            a2dpProxy?.connectedDevices?.any { safeAddress(it) == addr } == true
        } catch (_: Exception) { false }
        val hfp = try {
            headsetProxy?.connectedDevices?.any { safeAddress(it) == addr } == true
        } catch (_: Exception) { false }
        val leAudio = try {
            leAudioProxy?.connectedDevices?.any { safeAddress(it) == addr } == true
        } catch (_: Exception) { false }
        val gattServerConnected = try {
            androidBtManager?.getConnectedDevices(BluetoothProfile.GATT)
                ?.any { safeAddress(it) == addr } == true
        } catch (_: Exception) { false }
        return a2dp || hfp || leAudio || gattServerConnected
    }

    fun readAdapterState(rawState: Int? = null): BluetoothAdapterState {
        val currentAdapter = adapter ?: return BluetoothAdapterState.UNAVAILABLE
        val state = rawState ?: try {
            currentAdapter.state
        } catch (_: Exception) {
            BluetoothAdapter.STATE_OFF
        }
        return when (state) {
            BluetoothAdapter.STATE_ON -> BluetoothAdapterState.ON
            BluetoothAdapter.STATE_TURNING_ON -> BluetoothAdapterState.TURNING_ON
            BluetoothAdapter.STATE_TURNING_OFF -> BluetoothAdapterState.TURNING_OFF
            else -> BluetoothAdapterState.OFF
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

    @SuppressLint("MissingPermission")
    fun safeName(device: BluetoothDevice): String? {
        return try {
            if (permissions.hasConnectPermission()) device.name else null
        } catch (_: SecurityException) {
            null
        }
    }

    fun safeAddress(device: BluetoothDevice): String {
        return try {
            device.address ?: "Unavailable"
        } catch (_: SecurityException) {
            "Restricted"
        }
    }
}
