package com.example.data.local

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch

@Database(
    entities = [
        IdentifiedDeviceEntity::class,
        DiagnosticReportEntity::class,
        BatterySampleEntity::class,
        FrequencyPresetEntity::class,
        BluetoothDeviceHistoryEntity::class,
        BluetoothTelemetryEntity::class,
        PendingSyncOpEntity::class
    ],
    version = 3,
    exportSchema = false
)
abstract class HendzfreeDatabase : RoomDatabase() {
    abstract fun dao(): HendzfreeDao

    companion object {
        @Volatile
        private var INSTANCE: HendzfreeDatabase? = null

        val MIGRATION_1_2 = object : Migration(1, 2) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS bluetooth_device_history (
                        address TEXT NOT NULL PRIMARY KEY,
                        name TEXT NOT NULL,
                        deviceTypeLabel TEXT NOT NULL,
                        vendorHint TEXT NOT NULL,
                        transportType TEXT NOT NULL,
                        isPaired INTEGER NOT NULL,
                        lastConnected INTEGER NOT NULL,
                        lastRssiDbm INTEGER,
                        lastBatteryPercent INTEGER,
                        supportsLeAudio INTEGER NOT NULL,
                        lastSeenAtMs INTEGER NOT NULL,
                        lastConnectedAtMs INTEGER
                    )
                    """.trimIndent()
                )
                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS bluetooth_telemetry_logs (
                        id TEXT NOT NULL PRIMARY KEY,
                        deviceAddress TEXT NOT NULL,
                        deviceName TEXT NOT NULL,
                        eventType TEXT NOT NULL,
                        rssiDbm INTEGER,
                        batteryPercent INTEGER,
                        detail TEXT NOT NULL,
                        timestampMs INTEGER NOT NULL
                    )
                    """.trimIndent()
                )
            }
        }

        val MIGRATION_2_3 = object : Migration(2, 3) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS pending_sync_ops (
                        userId TEXT NOT NULL,
                        collection TEXT NOT NULL,
                        docId TEXT NOT NULL,
                        operation TEXT NOT NULL,
                        createdAtMs INTEGER NOT NULL,
                        PRIMARY KEY(userId, collection, docId)
                    )
                    """.trimIndent()
                )
            }
        }

        fun getInstance(context: Context): HendzfreeDatabase {
            return INSTANCE ?: synchronized(this) {
                INSTANCE ?: buildDatabase(context.applicationContext).also { INSTANCE = it }
            }
        }

        private fun buildDatabase(appContext: Context): HendzfreeDatabase {
            return Room.databaseBuilder(
                appContext,
                HendzfreeDatabase::class.java,
                "hendzfree_heis.db"
            )
                .addMigrations(MIGRATION_1_2, MIGRATION_2_3)
                .addCallback(object : Callback() {
                    override fun onCreate(db: SupportSQLiteDatabase) {
                        super.onCreate(db)
                        CoroutineScope(Dispatchers.IO).launch {
                            seedDefaultPresets(getInstance(appContext).dao())
                        }
                    }
                })
                .build()
        }

        suspend fun seedDefaultPresets(dao: HendzfreeDao) {
            val now = System.currentTimeMillis()
            val defaults = listOf(
                FrequencyPresetEntity(
                    id = "preset_ref_1khz",
                    name = "1000 Hz Reference Tone",
                    frequencyHz = 1000f,
                    waveformName = "SINE",
                    balance = 0f,
                    phaseInverted = false,
                    eqSubBassDb = 0, eqBassDb = 0, eqMidDb = 0, eqPresenceDb = 0, eqTrebleDb = 0,
                    bassBoostStrength = 0, voiceEnhanceMb = 0,
                    gamingProfileId = null, builtIn = true, createdAtMs = now
                ),
                FrequencyPresetEntity(
                    id = "preset_sub_bass_40hz",
                    name = "40 Hz Sub-Bass Excursion",
                    frequencyHz = 40f,
                    waveformName = "SINE",
                    balance = 0f,
                    phaseInverted = false,
                    eqSubBassDb = 3, eqBassDb = 1, eqMidDb = 0, eqPresenceDb = 0, eqTrebleDb = 0,
                    bassBoostStrength = 400, voiceEnhanceMb = 0,
                    gamingProfileId = null, builtIn = true, createdAtMs = now - 1000
                ),
                FrequencyPresetEntity(
                    id = "preset_treble_14khz",
                    name = "14 kHz High-Treble Check",
                    frequencyHz = 14000f,
                    waveformName = "SINE",
                    balance = 0f,
                    phaseInverted = false,
                    eqSubBassDb = 0, eqBassDb = 0, eqMidDb = 0, eqPresenceDb = 2, eqTrebleDb = 4,
                    bassBoostStrength = 0, voiceEnhanceMb = 0,
                    gamingProfileId = null, builtIn = true, createdAtMs = now - 2000
                ),
                FrequencyPresetEntity(
                    id = "preset_pink_cal",
                    name = "Pink Noise Burn-In / Seal",
                    frequencyHz = 440f,
                    waveformName = "PINK_NOISE",
                    balance = 0f,
                    phaseInverted = false,
                    eqSubBassDb = 0, eqBassDb = 0, eqMidDb = 0, eqPresenceDb = 0, eqTrebleDb = 0,
                    bassBoostStrength = 0, voiceEnhanceMb = 0,
                    gamingProfileId = null, builtIn = true, createdAtMs = now - 3000
                )
            )
            dao.upsertFrequencyPresets(defaults)
        }
    }
}
