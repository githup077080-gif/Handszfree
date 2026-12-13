package com.example.data.cloud

import androidx.annotation.Keep
import com.google.firebase.Timestamp
import com.google.firebase.firestore.DocumentId
import com.google.firebase.firestore.IgnoreExtraProperties
import com.google.firebase.firestore.ServerTimestamp

@Keep
@IgnoreExtraProperties
data class CloudIdentifiedDevice(
    @DocumentId val id: String = "",
    val userId: String = "",
    val manufacturer: String = "",
    val model: String = "",
    val productFamily: String = "",
    val confidenceScore: Long = 0L,
    val dataSourceStatus: String = "",
    val verifiedCatalogMatch: Boolean = false,
    val bluetoothVersion: String = "",
    val codecsCsv: String = "",
    val drivers: String = "",
    val microphoneSpecs: String = "",
    val officialIpRating: String = "",
    val ipRatingVerified: Boolean = false,
    val countryOfManufacture: String = "",
    val estimatedPriceUsd: String = "",
    val gamingCapabilities: String = "",
    val authenticityScore: Long = 0L,
    val authenticityVerdict: String = "",
    val summary: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class CloudDiagnosticReport(
    @DocumentId val id: String = "",
    val userId: String = "",
    val deviceName: String = "",
    val leftChannelOk: Boolean = false,
    val rightChannelOk: Boolean = false,
    val stereoPhaseOk: Boolean = false,
    val micNoiseFloorDbfs: Double? = null,
    val measuredLatencyMs: Long? = null,
    val batteryPercent: Long? = null,
    val ipRatingOfficial: String = "",
    val aiSummary: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class CloudBatterySample(
    @DocumentId val id: String = "",
    val userId: String = "",
    val deviceName: String = "",
    val deviceAddress: String = "",
    val batteryPercent: Long = 0L,
    val recordedAtMs: Long = 0L,
    @ServerTimestamp val createdAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class CloudFrequencyPreset(
    @DocumentId val id: String = "",
    val userId: String = "",
    val name: String = "",
    val frequencyHz: Double = 440.0,
    val waveformName: String = "SINE",
    val balance: Double = 0.0,
    val phaseInverted: Boolean = false,
    val eqSubBassDb: Long = 0L,
    val eqBassDb: Long = 0L,
    val eqMidDb: Long = 0L,
    val eqPresenceDb: Long = 0L,
    val eqTrebleDb: Long = 0L,
    val bassBoostStrength: Long = 0L,
    val voiceEnhanceMb: Long = 0L,
    val gamingProfileId: String? = null,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)
