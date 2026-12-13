package com.example.data.local

import androidx.room.Entity
import androidx.room.PrimaryKey

@Entity(tableName = "identified_devices")
data class IdentifiedDeviceEntity(
    @PrimaryKey val id: String,
    val manufacturer: String,
    val model: String,
    val productFamily: String,
    val confidenceScore: Int,
    val dataSourceStatus: String,
    val verifiedCatalogMatch: Boolean,
    val bluetoothVersion: String,
    val codecsCsv: String,
    val drivers: String,
    val microphoneSpecs: String,
    val officialIpRating: String,
    val ipRatingVerified: Boolean,
    val countryOfManufacture: String,
    val estimatedPriceUsd: String,
    val gamingCapabilities: String,
    val authenticityScore: Int,
    val authenticityVerdict: String,
    val summary: String,
    val createdAtMs: Long
)

@Entity(tableName = "diagnostic_reports")
data class DiagnosticReportEntity(
    @PrimaryKey val id: String,
    val deviceName: String,
    val leftChannelOk: Boolean,
    val rightChannelOk: Boolean,
    val stereoPhaseOk: Boolean,
    val micNoiseFloorDbfs: Float?,
    val measuredLatencyMs: Int?,
    val batteryPercent: Int?,
    val ipRatingOfficial: String,
    val aiSummary: String,
    val createdAtMs: Long
)

@Entity(tableName = "battery_samples")
data class BatterySampleEntity(
    @PrimaryKey val id: String,
    val deviceName: String,
    val deviceAddress: String,
    val batteryPercent: Int,
    val timestampMs: Long
)

@Entity(tableName = "frequency_presets")
data class FrequencyPresetEntity(
    @PrimaryKey val id: String,
    val name: String,
    val frequencyHz: Float,
    val waveformName: String,
    val balance: Float,
    val phaseInverted: Boolean,
    val eqSubBassDb: Int,
    val eqBassDb: Int,
    val eqMidDb: Int,
    val eqPresenceDb: Int,
    val eqTrebleDb: Int,
    val bassBoostStrength: Int,
    val voiceEnhanceMb: Int,
    val gamingProfileId: String?,
    val builtIn: Boolean,
    val createdAtMs: Long
)

@Entity(tableName = "bluetooth_device_history")
data class BluetoothDeviceHistoryEntity(
    @PrimaryKey val address: String,
    val name: String,
    val deviceTypeLabel: String,
    val vendorHint: String,
    val transportType: String,
    val isPaired: Boolean,
    val lastConnected: Boolean,
    val lastRssiDbm: Int?,
    val lastBatteryPercent: Int?,
    val supportsLeAudio: Boolean,
    val lastSeenAtMs: Long,
    val lastConnectedAtMs: Long?
)

@Entity(tableName = "bluetooth_telemetry_logs")
data class BluetoothTelemetryEntity(
    @PrimaryKey val id: String,
    val deviceAddress: String,
    val deviceName: String,
    val eventType: String,
    val rssiDbm: Int?,
    val batteryPercent: Int?,
    val detail: String,
    val timestampMs: Long
)

@Entity(
    tableName = "pending_sync_ops",
    primaryKeys = ["userId", "collection", "docId"]
)
data class PendingSyncOpEntity(
    val userId: String,
    val collection: String,
    val docId: String,
    val operation: String,
    val createdAtMs: Long
)
