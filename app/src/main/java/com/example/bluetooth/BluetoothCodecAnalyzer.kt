package com.example.bluetooth

import android.annotation.SuppressLint
import android.bluetooth.BluetoothA2dp
import android.os.Build

class BluetoothCodecAnalyzer(
    private val permissions: BluetoothPermissions
) {
    @SuppressLint("MissingPermission")
    fun analyzeCodecs(
        a2dpProxy: BluetoothA2dp?,
        activeRoute: AudioOutputRoute?
    ): BluetoothCodecReport {
        val supportedA2dpCodecs = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.VANILLA_ICE_CREAM &&
            a2dpProxy != null &&
            permissions.hasConnectPermission()
        ) {
            try {
                a2dpProxy.supportedCodecTypes.map { it.codecName }.distinct()
            } catch (_: Exception) {
                emptyList()
            }
        } else {
            emptyList()
        }

        val encodings = activeRoute?.encodings.orEmpty()
        val maxRateKhz = activeRoute?.sampleRatesHz?.maxOrNull()?.let { "${it / 1000.0} kHz" }

        val activeCodecLabel = when {
            activeRoute == null -> "No Active Output"
            activeRoute.isLeAudio -> "LC3 / LE Audio (${maxRateKhz ?: "48 kHz"})"
            activeRoute.typeLabel == "Bluetooth A2DP" ->
                "A2DP (${maxRateKhz ?: "Standard"}; HAL-negotiated)"
            activeRoute.typeLabel == "Bluetooth SCO" -> "HFP / SCO Voice (8–16 kHz)"
            else -> "Direct ${activeRoute.typeLabel} (${maxRateKhz ?: "48 kHz"})"
        }

        val hardwareNote =
            "Bluetooth RF TX power, active A2DP codec negotiation, and chipset latency are controlled by Android Bluetooth HAL & earbud firmware and cannot be bypassed or boosted by apps."

        return BluetoothCodecReport(
            activeCodecLabel = activeCodecLabel,
            supportedA2dpCodecs = supportedA2dpCodecs,
            routeEncodings = encodings,
            leAudioLc3Capable = activeRoute?.isLeAudio == true,
            hardwareLimitationNote = hardwareNote
        )
    }
}
