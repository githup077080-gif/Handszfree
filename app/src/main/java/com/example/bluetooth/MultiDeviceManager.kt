package com.example.bluetooth

import android.annotation.SuppressLint
import android.bluetooth.BluetoothAdapter
import android.bluetooth.BluetoothLeAudio
import android.bluetooth.BluetoothStatusCodes
import android.os.Build
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

class MultiDeviceManager(
    private val stateMonitor: BluetoothStateMonitor,
    private val permissions: BluetoothPermissions
) {
    private val _selectedOutputIds = MutableStateFlow<Set<Int>>(emptySet())
    val selectedOutputIds: StateFlow<Set<Int>> = _selectedOutputIds.asStateFlow()

    @SuppressLint("MissingPermission")
    fun evaluateMultiOutputState(outputs: List<AudioOutputRoute>): MultiOutputState {
        val adapter = stateMonitor.adapter
        val leUnicast = checkLeAudioUnicast(adapter)
        val leBroadcast = checkLeAudioBroadcast(adapter)
        val broadcastAssistant = checkBroadcastAssistant(adapter)

        val leAudioConnectedDevices = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
            permissions.hasConnectPermission()
        ) {
            try {
                (stateMonitor.leAudioProxy as? BluetoothLeAudio)?.connectedDevices
                    ?.mapNotNull { stateMonitor.safeName(it) ?: stateMonitor.safeAddress(it) }
                    .orEmpty()
            } catch (_: Exception) {
                emptyList()
            }
        } else {
            emptyList()
        }

        val btOutputs = outputs.filter { it.isBluetooth }
        val broadcastSupported = leBroadcast == "Auracast Broadcast Ready"
        val multipleLeSinksActive = btOutputs.count { it.isLeAudio } >= 2
        val simultaneousSupported = broadcastSupported || multipleLeSinksActive

        val activeDefaults = outputs.filter { it.isActiveMediaOrComm }.map { it.id }.toSet()
        val currentSelection = if (simultaneousSupported) {
            _selectedOutputIds.value.ifEmpty { activeDefaults }
        } else {
            activeDefaults
        }
        _selectedOutputIds.value = currentSelection

        val explanation = when {
            broadcastSupported ->
                "Hardware & OS support LE Audio Auracast Broadcast. Multiple LE Audio receivers can join a shared broadcast stream when enabled in Android Media Output."
            multipleLeSinksActive ->
                "Multiple LE Audio sinks detected by OS AudioManager."
            Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU ->
                "This device routes standard A2DP media to a single active Bluetooth sink at a time. Multi-output selection is disabled because simultaneous playback is not supported on active classic A2DP links."
            else ->
                "Simultaneous multi-earbud audio playback requires Android 13+ LE Audio Broadcast (Auracast) hardware or OEM system Dual Audio."
        }

        return MultiOutputState(
            leAudioUnicastStatus = leUnicast,
            leAudioBroadcastStatus = leBroadcast,
            broadcastAssistantStatus = broadcastAssistant,
            simultaneousPlaybackSupported = simultaneousSupported,
            activeLeAudioGroupDevices = leAudioConnectedDevices,
            selectedOutputIds = currentSelection,
            explanation = explanation
        )
    }

    fun toggleOutputSelection(routeId: Int, multiOutputState: MultiOutputState): ConnectionActionResult {
        if (!multiOutputState.simultaneousPlaybackSupported) {
            return ConnectionActionResult.Failure(
                "Multi-output playback is unsupported on this active hardware/OS route. HEIS will not simulate multi-device playback."
            )
        }
        val next = _selectedOutputIds.value.toMutableSet()
        if (!next.add(routeId) && next.size > 1) {
            next.remove(routeId)
        }
        _selectedOutputIds.value = next
        return ConnectionActionResult.Success("Updated multi-output target selection (${next.size} selected).")
    }

    private fun checkLeAudioUnicast(adapter: BluetoothAdapter?): String {
        if (adapter == null) return "No Bluetooth Adapter"
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU) return "Requires Android 13+"
        return try {
            when (adapter.isLeAudioSupported) {
                BluetoothStatusCodes.FEATURE_SUPPORTED -> "Supported (OS & Radio)"
                BluetoothStatusCodes.FEATURE_NOT_SUPPORTED -> "Unsupported by Hardware"
                else -> "Unavailable / BT Off"
            }
        } catch (_: Exception) {
            "Unavailable"
        }
    }

    private fun checkLeAudioBroadcast(adapter: BluetoothAdapter?): String {
        if (adapter == null) return "No Bluetooth Adapter"
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU) return "Requires Android 13+"
        return try {
            when (adapter.isLeAudioBroadcastSourceSupported) {
                BluetoothStatusCodes.FEATURE_SUPPORTED -> "Auracast Broadcast Ready"
                BluetoothStatusCodes.FEATURE_NOT_SUPPORTED -> "Broadcast Not Supported"
                else -> "Unavailable / BT Off"
            }
        } catch (_: Exception) {
            "Unavailable"
        }
    }

    private fun checkBroadcastAssistant(adapter: BluetoothAdapter?): String {
        if (adapter == null) return "No Bluetooth Adapter"
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU) return "Requires Android 13+"
        return try {
            when (adapter.isLeAudioBroadcastAssistantSupported) {
                BluetoothStatusCodes.FEATURE_SUPPORTED -> "Assistant Supported"
                BluetoothStatusCodes.FEATURE_NOT_SUPPORTED -> "Not Supported"
                else -> "Unavailable / BT Off"
            }
        } catch (_: Exception) {
            "Unavailable"
        }
    }
}
