package com.example.bluetooth

import android.content.Context
import android.media.AudioDeviceCallback
import android.media.AudioDeviceInfo
import android.media.AudioFormat
import android.media.AudioManager
import android.os.Build
import android.os.Handler
import android.os.Looper
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

class BluetoothAudioRouter(context: Context) {
    private val appContext = context.applicationContext
    private val audioManager = appContext.getSystemService(Context.AUDIO_SERVICE) as? AudioManager

    private val _outputs = MutableStateFlow<List<AudioOutputRoute>>(emptyList())
    val outputs: StateFlow<List<AudioOutputRoute>> = _outputs.asStateFlow()

    private val _activeRoute = MutableStateFlow<AudioOutputRoute?>(null)
    val activeRoute: StateFlow<AudioOutputRoute?> = _activeRoute.asStateFlow()

    private var registered = false

    private val audioDeviceCallback = object : AudioDeviceCallback() {
        override fun onAudioDevicesAdded(addedDevices: Array<out AudioDeviceInfo>?) {
            refreshRoutes()
        }

        override fun onAudioDevicesRemoved(removedDevices: Array<out AudioDeviceInfo>?) {
            refreshRoutes()
        }
    }

    private var commListener: Any? = null

    fun start() {
        if (!registered) {
            audioManager?.registerAudioDeviceCallback(audioDeviceCallback, Handler(Looper.getMainLooper()))
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S && audioManager != null) {
                val listener = AudioManager.OnCommunicationDeviceChangedListener {
                    refreshRoutes()
                }
                commListener = listener
                audioManager.addOnCommunicationDeviceChangedListener(appContext.mainExecutor, listener)
            }
            registered = true
        }
        refreshRoutes()
    }

    fun stop() {
        if (!registered) return
        try {
            audioManager?.unregisterAudioDeviceCallback(audioDeviceCallback)
        } catch (_: Exception) {
        }
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S && audioManager != null) {
            (commListener as? AudioManager.OnCommunicationDeviceChangedListener)?.let {
                try {
                    audioManager.removeOnCommunicationDeviceChangedListener(it)
                } catch (_: Exception) {
                }
            }
            commListener = null
        }
        registered = false
    }

    fun refreshRoutes(): List<AudioOutputRoute> {
        val rawDevices = audioManager?.getDevices(AudioManager.GET_DEVICES_OUTPUTS).orEmpty()
        val commDeviceId = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            try { audioManager?.communicationDevice?.id } catch (_: Exception) { null }
        } else null

        val preferredId = commDeviceId ?: selectPreferredOutputId(rawDevices)

        val mapped = rawDevices.map { info ->
            val isBt = isBluetoothOutputType(info.type)
            val isLe = Build.VERSION.SDK_INT >= Build.VERSION_CODES.S &&
                (info.type == AudioDeviceInfo.TYPE_BLE_HEADSET ||
                    info.type == AudioDeviceInfo.TYPE_BLE_SPEAKER ||
                    (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
                        info.type == AudioDeviceInfo.TYPE_BLE_BROADCAST))
            val addr = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) info.address.orEmpty() else ""
            AudioOutputRoute(
                id = info.id,
                name = info.productName?.toString()?.takeIf { it.isNotBlank() } ?: describeAudioType(info.type),
                typeLabel = describeAudioType(info.type),
                address = addr,
                sampleRatesHz = info.sampleRates.toList(),
                channelCounts = info.channelCounts.toList(),
                encodings = info.encodings.map { describeEncoding(it) }.distinct(),
                isBluetooth = isBt,
                isLeAudio = isLe,
                isActiveMediaOrComm = info.id == preferredId
            )
        }

        _outputs.value = mapped
        _activeRoute.value = mapped.firstOrNull { it.isActiveMediaOrComm } ?: mapped.firstOrNull()
        return mapped
    }

    fun selectCommunicationDevice(routeId: Int): ConnectionActionResult {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.S) {
            return ConnectionActionResult.RequiresSystemSettings(
                "Programmatic communication device routing requires Android 12+."
            )
        }
        val am = audioManager ?: return ConnectionActionResult.Failure("AudioManager unavailable")
        val target = am.availableCommunicationDevices.firstOrNull { it.id == routeId }
            ?: return ConnectionActionResult.RequiresSystemSettings(
                "Selected output is media-only or managed by Android Media Output switcher."
            )
        val ok = try {
            am.setCommunicationDevice(target)
        } catch (_: Exception) {
            false
        }
        refreshRoutes()
        return if (ok) {
            ConnectionActionResult.Success("Communication audio routed to ${target.productName ?: describeAudioType(target.type)}.")
        } else {
            ConnectionActionResult.Failure("System declined communication device switch.")
        }
    }

    fun clearCommunicationDevice() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            try {
                audioManager?.clearCommunicationDevice()
                refreshRoutes()
            } catch (_: Exception) {
            }
        }
    }

    private fun selectPreferredOutputId(outputs: Array<out AudioDeviceInfo>): Int? {
        val preferred = outputs.firstOrNull {
            it.type == AudioDeviceInfo.TYPE_BLUETOOTH_A2DP ||
                (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S && it.type == AudioDeviceInfo.TYPE_BLE_HEADSET) ||
                it.type == AudioDeviceInfo.TYPE_BLUETOOTH_SCO ||
                it.type == AudioDeviceInfo.TYPE_WIRED_HEADSET ||
                it.type == AudioDeviceInfo.TYPE_WIRED_HEADPHONES ||
                it.type == AudioDeviceInfo.TYPE_USB_HEADSET
        } ?: outputs.firstOrNull { it.type == AudioDeviceInfo.TYPE_BUILTIN_SPEAKER }
            ?: outputs.firstOrNull()
        return preferred?.id
    }

    companion object {
        fun isBluetoothOutputType(type: Int): Boolean {
            return type == AudioDeviceInfo.TYPE_BLUETOOTH_A2DP ||
                type == AudioDeviceInfo.TYPE_BLUETOOTH_SCO ||
                (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S &&
                    (type == AudioDeviceInfo.TYPE_BLE_HEADSET || type == AudioDeviceInfo.TYPE_BLE_SPEAKER)) ||
                (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
                    type == AudioDeviceInfo.TYPE_BLE_BROADCAST)
        }

        fun describeAudioType(type: Int): String {
            return when {
                type == AudioDeviceInfo.TYPE_BLUETOOTH_A2DP -> "Bluetooth A2DP"
                type == AudioDeviceInfo.TYPE_BLUETOOTH_SCO -> "Bluetooth SCO"
                Build.VERSION.SDK_INT >= Build.VERSION_CODES.S &&
                    type == AudioDeviceInfo.TYPE_BLE_HEADSET -> "BLE Audio Headset"
                Build.VERSION.SDK_INT >= Build.VERSION_CODES.S &&
                    type == AudioDeviceInfo.TYPE_BLE_SPEAKER -> "BLE Audio Speaker"
                Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
                    type == AudioDeviceInfo.TYPE_BLE_BROADCAST -> "LE Audio Broadcast"
                type == AudioDeviceInfo.TYPE_WIRED_HEADSET -> "Wired Headset"
                type == AudioDeviceInfo.TYPE_WIRED_HEADPHONES -> "Wired Headphones"
                type == AudioDeviceInfo.TYPE_USB_HEADSET -> "USB-C Audio"
                type == AudioDeviceInfo.TYPE_BUILTIN_SPEAKER -> "Built-in Speaker"
                else -> "Audio Output"
            }
        }

        fun describeEncoding(encoding: Int): String {
            return when (encoding) {
                AudioFormat.ENCODING_PCM_16BIT -> "PCM 16-bit"
                AudioFormat.ENCODING_PCM_8BIT -> "PCM 8-bit"
                AudioFormat.ENCODING_PCM_FLOAT -> "PCM Float"
                AudioFormat.ENCODING_PCM_24BIT_PACKED -> "PCM 24-bit"
                AudioFormat.ENCODING_PCM_32BIT -> "PCM 32-bit"
                AudioFormat.ENCODING_AAC_LC -> "AAC-LC"
                AudioFormat.ENCODING_AAC_HE_V1 -> "HE-AAC"
                AudioFormat.ENCODING_MP3 -> "MP3"
                AudioFormat.ENCODING_OPUS -> "Opus"
                else -> "Format #$encoding"
            }
        }
    }
}
