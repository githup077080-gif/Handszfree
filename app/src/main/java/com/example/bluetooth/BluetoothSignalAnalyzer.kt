package com.example.bluetooth

import java.util.concurrent.ConcurrentHashMap

class BluetoothSignalAnalyzer {

    private val rssiByAddress = ConcurrentHashMap<String, SignalTelemetry>()

    fun recordRssi(address: String, rssiDbm: Int?, timestampMs: Long = System.currentTimeMillis()): SignalTelemetry {
        val telemetry = evaluateRssi(rssiDbm, timestampMs)
        if (rssiDbm != null) {
            rssiByAddress[address] = telemetry
        }
        return telemetry
    }

    fun getLastTelemetry(address: String): SignalTelemetry {
        return rssiByAddress[address] ?: evaluateRssi(null, null)
    }

    fun evaluateRssi(rssiDbm: Int?, timestampMs: Long? = System.currentTimeMillis()): SignalTelemetry {
        if (rssiDbm == null || rssiDbm > 20 || rssiDbm < -127) {
            return SignalTelemetry(
                rssiDbm = null,
                qualityTier = SignalQualityTier.UNAVAILABLE,
                proximityNote = "RSSI available only during active BLE/Classic discovery or active GATT connection",
                measuredAtMs = null
            )
        }
        val (tier, note) = when {
            rssiDbm >= -55 -> SignalQualityTier.EXCELLENT to "Very strong link (close proximity)"
            rssiDbm >= -70 -> SignalQualityTier.GOOD to "Stable link (near range)"
            rssiDbm >= -85 -> SignalQualityTier.FAIR to "Moderate attenuation / obstructions"
            else -> SignalQualityTier.WEAK to "Weak signal (far range or interference)"
        }
        return SignalTelemetry(
            rssiDbm = rssiDbm,
            qualityTier = tier,
            proximityNote = note,
            measuredAtMs = timestampMs
        )
    }
}
