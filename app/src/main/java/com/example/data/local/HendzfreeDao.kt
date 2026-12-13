package com.example.data.local

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import kotlinx.coroutines.flow.Flow

@Dao
interface HendzfreeDao {

    @Query("SELECT * FROM identified_devices ORDER BY createdAtMs DESC")
    fun observeIdentifiedDevices(): Flow<List<IdentifiedDeviceEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertIdentifiedDevice(device: IdentifiedDeviceEntity)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertIdentifiedDevices(devices: List<IdentifiedDeviceEntity>)

    @Query("DELETE FROM identified_devices WHERE id = :id")
    suspend fun deleteIdentifiedDevice(id: String)

    @Query("SELECT * FROM diagnostic_reports ORDER BY createdAtMs DESC")
    fun observeDiagnosticReports(): Flow<List<DiagnosticReportEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertDiagnosticReport(report: DiagnosticReportEntity)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertDiagnosticReports(reports: List<DiagnosticReportEntity>)

    @Query("DELETE FROM diagnostic_reports WHERE id = :id")
    suspend fun deleteDiagnosticReport(id: String)

    @Query("SELECT * FROM battery_samples ORDER BY timestampMs ASC")
    fun observeBatterySamples(): Flow<List<BatterySampleEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertBatterySample(sample: BatterySampleEntity)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertBatterySamples(samples: List<BatterySampleEntity>)

    @Query("SELECT * FROM frequency_presets ORDER BY builtIn DESC, createdAtMs DESC")
    fun observeFrequencyPresets(): Flow<List<FrequencyPresetEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertFrequencyPreset(preset: FrequencyPresetEntity)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertFrequencyPresets(presets: List<FrequencyPresetEntity>)

    @Query("DELETE FROM frequency_presets WHERE id = :id AND builtIn = 0")
    suspend fun deleteCustomPreset(id: String)

    @Query("SELECT * FROM bluetooth_device_history ORDER BY lastSeenAtMs DESC")
    fun observeBluetoothDeviceHistory(): Flow<List<BluetoothDeviceHistoryEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertBluetoothDeviceHistory(entry: BluetoothDeviceHistoryEntity)

    @Query("DELETE FROM bluetooth_device_history WHERE address = :address")
    suspend fun deleteBluetoothDeviceHistory(address: String)

    @Query("SELECT * FROM bluetooth_telemetry_logs ORDER BY timestampMs DESC LIMIT 100")
    fun observeBluetoothTelemetryLogs(): Flow<List<BluetoothTelemetryEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertBluetoothTelemetryLog(log: BluetoothTelemetryEntity)
}
