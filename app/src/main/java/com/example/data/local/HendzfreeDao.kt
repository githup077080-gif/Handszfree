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

    @Query("SELECT * FROM identified_devices WHERE id = :id LIMIT 1")
    suspend fun getIdentifiedDeviceById(id: String): IdentifiedDeviceEntity?

    @Query("SELECT id FROM identified_devices")
    suspend fun getIdentifiedDeviceIds(): List<String>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertIdentifiedDevice(device: IdentifiedDeviceEntity)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertIdentifiedDevices(devices: List<IdentifiedDeviceEntity>)

    @Query("DELETE FROM identified_devices WHERE id = :id")
    suspend fun deleteIdentifiedDevice(id: String)

    @Query("SELECT * FROM diagnostic_reports ORDER BY createdAtMs DESC")
    fun observeDiagnosticReports(): Flow<List<DiagnosticReportEntity>>

    @Query("SELECT * FROM diagnostic_reports WHERE id = :id LIMIT 1")
    suspend fun getDiagnosticReportById(id: String): DiagnosticReportEntity?

    @Query("SELECT id FROM diagnostic_reports")
    suspend fun getDiagnosticReportIds(): List<String>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertDiagnosticReport(report: DiagnosticReportEntity)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertDiagnosticReports(reports: List<DiagnosticReportEntity>)

    @Query("DELETE FROM diagnostic_reports WHERE id = :id")
    suspend fun deleteDiagnosticReport(id: String)

    @Query("SELECT * FROM battery_samples ORDER BY timestampMs ASC")
    fun observeBatterySamples(): Flow<List<BatterySampleEntity>>

    @Query("SELECT * FROM battery_samples WHERE id = :id LIMIT 1")
    suspend fun getBatterySampleById(id: String): BatterySampleEntity?

    @Query("SELECT id FROM battery_samples")
    suspend fun getBatterySampleIds(): List<String>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertBatterySample(sample: BatterySampleEntity)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertBatterySamples(samples: List<BatterySampleEntity>)

    @Query("DELETE FROM battery_samples WHERE id = :id")
    suspend fun deleteBatterySample(id: String)

    @Query("SELECT * FROM frequency_presets ORDER BY builtIn DESC, createdAtMs DESC")
    fun observeFrequencyPresets(): Flow<List<FrequencyPresetEntity>>

    @Query("SELECT * FROM frequency_presets WHERE id = :id LIMIT 1")
    suspend fun getFrequencyPresetById(id: String): FrequencyPresetEntity?

    @Query("SELECT id FROM frequency_presets WHERE builtIn = 0")
    suspend fun getCustomFrequencyPresetIds(): List<String>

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

    @Query("SELECT * FROM pending_sync_ops WHERE userId = :userId ORDER BY createdAtMs ASC")
    suspend fun getPendingSyncOps(userId: String): List<PendingSyncOpEntity>

    @Query("SELECT * FROM pending_sync_ops WHERE userId = :userId AND collection = :collection")
    suspend fun getPendingSyncOpsForCollection(userId: String, collection: String): List<PendingSyncOpEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertPendingSyncOp(op: PendingSyncOpEntity)

    @Query("DELETE FROM pending_sync_ops WHERE userId = :userId AND collection = :collection AND docId = :docId")
    suspend fun deletePendingSyncOp(userId: String, collection: String, docId: String)
}
