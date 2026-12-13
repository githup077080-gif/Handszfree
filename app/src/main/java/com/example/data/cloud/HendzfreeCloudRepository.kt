package com.example.data.cloud

import com.example.data.local.BatterySampleEntity
import com.example.data.local.DiagnosticReportEntity
import com.example.data.local.FrequencyPresetEntity
import com.example.data.local.IdentifiedDeviceEntity
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.firestore.DocumentReference
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.FirebaseFirestoreException
import com.google.firebase.firestore.Source
import com.google.firebase.firestore.snapshots
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.emitAll
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.tasks.await

class HendzfreeCloudRepository(
    private val db: FirebaseFirestore,
    private val auth: FirebaseAuth
) {
    private fun requireUserId(): String {
        return auth.currentUser?.uid?.takeIf { it.isNotBlank() }
            ?: throw IllegalStateException("User must be signed in with Google before accessing Firestore.")
    }

    private fun safeId(rawId: String): String =
        rawId.replace(Regex("[^a-zA-Z0-9_\\-]"), "_").take(120).ifBlank { "item_${System.currentTimeMillis()}" }

    private suspend fun documentExists(docRef: DocumentReference): Boolean {
        val cachedExists = try {
            docRef.get(Source.CACHE).await().exists()
        } catch (e: CancellationException) {
            throw e
        } catch (_: Exception) {
            false
        }
        if (cachedExists) return true
        return try {
            docRef.get(Source.SERVER).await().exists()
        } catch (e: CancellationException) {
            throw e
        } catch (_: Exception) {
            false
        }
    }

    fun observeIdentifiedDevices(userId: String): Flow<List<IdentifiedDeviceEntity>> = flow {
        require(userId.isNotBlank()) { "userId must not be blank" }
        val path = "users/$userId/identified_devices"
        emitAll(
            db.collection("users").document(userId).collection("identified_devices")
                .snapshots()
                .map { snapshot ->
                    snapshot.toObjects(
                        CloudIdentifiedDevice::class.java,
                        DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                    ).map { cloud ->
                        IdentifiedDeviceEntity(
                            id = cloud.id,
                            manufacturer = cloud.manufacturer,
                            model = cloud.model,
                            productFamily = cloud.productFamily,
                            confidenceScore = cloud.confidenceScore.toInt(),
                            dataSourceStatus = cloud.dataSourceStatus,
                            verifiedCatalogMatch = cloud.verifiedCatalogMatch,
                            bluetoothVersion = cloud.bluetoothVersion,
                            codecsCsv = cloud.codecsCsv,
                            drivers = cloud.drivers,
                            microphoneSpecs = cloud.microphoneSpecs,
                            officialIpRating = cloud.officialIpRating,
                            ipRatingVerified = cloud.ipRatingVerified,
                            countryOfManufacture = cloud.countryOfManufacture,
                            estimatedPriceUsd = cloud.estimatedPriceUsd,
                            gamingCapabilities = cloud.gamingCapabilities,
                            authenticityScore = cloud.authenticityScore.toInt(),
                            authenticityVerdict = cloud.authenticityVerdict,
                            summary = cloud.summary,
                            createdAtMs = cloud.createdAt?.toDate()?.time ?: 0L
                        )
                    }
                }
                .catch { error ->
                    val firestoreError = generateSequence(error) { it.cause }
                        .filterIsInstance<FirebaseFirestoreException>()
                        .firstOrNull()
                    if (firestoreError == null && error is CancellationException) throw error
                    val exceptionToLog = firestoreError ?: (error as? Exception)
                    if (exceptionToLog != null && auth.currentUser?.uid == userId) {
                        handleFirestoreError(exceptionToLog, OperationType.LIST, path)
                    }
                    throw error
                }
        )
    }

    fun observeDiagnosticReports(userId: String): Flow<List<DiagnosticReportEntity>> = flow {
        require(userId.isNotBlank()) { "userId must not be blank" }
        val path = "users/$userId/diagnostic_reports"
        emitAll(
            db.collection("users").document(userId).collection("diagnostic_reports")
                .snapshots()
                .map { snapshot ->
                    snapshot.toObjects(
                        CloudDiagnosticReport::class.java,
                        DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                    ).map { cloud ->
                        DiagnosticReportEntity(
                            id = cloud.id,
                            deviceName = cloud.deviceName,
                            leftChannelOk = cloud.leftChannelOk,
                            rightChannelOk = cloud.rightChannelOk,
                            stereoPhaseOk = cloud.stereoPhaseOk,
                            micNoiseFloorDbfs = cloud.micNoiseFloorDbfs?.toFloat(),
                            measuredLatencyMs = cloud.measuredLatencyMs?.toInt(),
                            batteryPercent = cloud.batteryPercent?.toInt(),
                            ipRatingOfficial = cloud.ipRatingOfficial,
                            aiSummary = cloud.aiSummary,
                            createdAtMs = cloud.createdAt?.toDate()?.time ?: 0L
                        )
                    }
                }
                .catch { error ->
                    val firestoreError = generateSequence(error) { it.cause }
                        .filterIsInstance<FirebaseFirestoreException>()
                        .firstOrNull()
                    if (firestoreError == null && error is CancellationException) throw error
                    val exceptionToLog = firestoreError ?: (error as? Exception)
                    if (exceptionToLog != null && auth.currentUser?.uid == userId) {
                        handleFirestoreError(exceptionToLog, OperationType.LIST, path)
                    }
                    throw error
                }
        )
    }

    fun observeBatterySamples(userId: String): Flow<List<BatterySampleEntity>> = flow {
        require(userId.isNotBlank()) { "userId must not be blank" }
        val path = "users/$userId/battery_samples"
        emitAll(
            db.collection("users").document(userId).collection("battery_samples")
                .snapshots()
                .map { snapshot ->
                    snapshot.toObjects(
                        CloudBatterySample::class.java,
                        DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                    ).map { cloud ->
                        BatterySampleEntity(
                            id = cloud.id,
                            deviceName = cloud.deviceName,
                            deviceAddress = cloud.deviceAddress,
                            batteryPercent = cloud.batteryPercent.toInt(),
                            timestampMs = cloud.recordedAtMs
                        )
                    }
                }
                .catch { error ->
                    val firestoreError = generateSequence(error) { it.cause }
                        .filterIsInstance<FirebaseFirestoreException>()
                        .firstOrNull()
                    if (firestoreError == null && error is CancellationException) throw error
                    val exceptionToLog = firestoreError ?: (error as? Exception)
                    if (exceptionToLog != null && auth.currentUser?.uid == userId) {
                        handleFirestoreError(exceptionToLog, OperationType.LIST, path)
                    }
                    throw error
                }
        )
    }

    fun observeFrequencyPresets(userId: String): Flow<List<FrequencyPresetEntity>> = flow {
        require(userId.isNotBlank()) { "userId must not be blank" }
        val path = "users/$userId/frequency_presets"
        emitAll(
            db.collection("users").document(userId).collection("frequency_presets")
                .snapshots()
                .map { snapshot ->
                    snapshot.toObjects(
                        CloudFrequencyPreset::class.java,
                        DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                    ).map { cloud ->
                        FrequencyPresetEntity(
                            id = cloud.id,
                            name = cloud.name,
                            frequencyHz = cloud.frequencyHz.toFloat(),
                            waveformName = cloud.waveformName,
                            balance = cloud.balance.toFloat(),
                            phaseInverted = cloud.phaseInverted,
                            eqSubBassDb = cloud.eqSubBassDb.toInt(),
                            eqBassDb = cloud.eqBassDb.toInt(),
                            eqMidDb = cloud.eqMidDb.toInt(),
                            eqPresenceDb = cloud.eqPresenceDb.toInt(),
                            eqTrebleDb = cloud.eqTrebleDb.toInt(),
                            bassBoostStrength = cloud.bassBoostStrength.toInt(),
                            voiceEnhanceMb = cloud.voiceEnhanceMb.toInt(),
                            gamingProfileId = cloud.gamingProfileId,
                            builtIn = false,
                            createdAtMs = cloud.createdAt?.toDate()?.time ?: 0L
                        )
                    }
                }
                .catch { error ->
                    val firestoreError = generateSequence(error) { it.cause }
                        .filterIsInstance<FirebaseFirestoreException>()
                        .firstOrNull()
                    if (firestoreError == null && error is CancellationException) throw error
                    val exceptionToLog = firestoreError ?: (error as? Exception)
                    if (exceptionToLog != null && auth.currentUser?.uid == userId) {
                        handleFirestoreError(exceptionToLog, OperationType.LIST, path)
                    }
                    throw error
                }
        )
    }

    suspend fun saveIdentifiedDevice(device: IdentifiedDeviceEntity): Result<Unit> {
        val docId = safeId(device.id)
        var docPath = "users/unauthenticated/identified_devices/$docId"
        var opType = OperationType.CREATE
        return try {
            val uid = requireUserId()
            val docRef = db.collection("users").document(uid).collection("identified_devices").document(docId)
            docPath = docRef.path

            val mutableFields = mapOf<String, Any>(
                "manufacturer" to device.manufacturer.take(120),
                "model" to device.model.take(160),
                "productFamily" to device.productFamily.take(120),
                "confidenceScore" to device.confidenceScore.coerceIn(0, 100).toLong(),
                "dataSourceStatus" to device.dataSourceStatus.take(80),
                "verifiedCatalogMatch" to device.verifiedCatalogMatch,
                "bluetoothVersion" to device.bluetoothVersion.take(80),
                "codecsCsv" to device.codecsCsv.take(200),
                "drivers" to device.drivers.take(300),
                "microphoneSpecs" to device.microphoneSpecs.take(300),
                "officialIpRating" to device.officialIpRating.take(160),
                "ipRatingVerified" to device.ipRatingVerified,
                "countryOfManufacture" to device.countryOfManufacture.take(120),
                "estimatedPriceUsd" to device.estimatedPriceUsd.take(120),
                "gamingCapabilities" to device.gamingCapabilities.take(350),
                "authenticityScore" to device.authenticityScore.coerceIn(0, 100).toLong(),
                "authenticityVerdict" to device.authenticityVerdict.take(400),
                "summary" to device.summary.take(1000),
                "updatedAt" to FieldValue.serverTimestamp()
            )

            if (documentExists(docRef)) {
                opType = OperationType.UPDATE
                docRef.update(mutableFields).await()
            } else {
                val createPayload = mutableFields + mapOf(
                    "userId" to uid,
                    "createdAt" to FieldValue.serverTimestamp()
                )
                docRef.set(createPayload).await()
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, opType, docPath)
            Result.failure(e)
        }
    }

    suspend fun deleteIdentifiedDevice(deviceId: String): Result<Unit> {
        val docId = safeId(deviceId)
        var docPath = "users/unauthenticated/identified_devices/$docId"
        return try {
            val uid = requireUserId()
            val docRef = db.collection("users").document(uid).collection("identified_devices").document(docId)
            docPath = docRef.path
            docRef.delete().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, docPath)
            Result.failure(e)
        }
    }

    suspend fun saveDiagnosticReport(report: DiagnosticReportEntity): Result<Unit> {
        val docId = safeId(report.id)
        var docPath = "users/unauthenticated/diagnostic_reports/$docId"
        var opType = OperationType.CREATE
        return try {
            val uid = requireUserId()
            val docRef = db.collection("users").document(uid).collection("diagnostic_reports").document(docId)
            docPath = docRef.path

            val baseFields = mapOf<String, Any?>(
                "deviceName" to report.deviceName.ifBlank { "Audio Device" }.take(160),
                "leftChannelOk" to report.leftChannelOk,
                "rightChannelOk" to report.rightChannelOk,
                "stereoPhaseOk" to report.stereoPhaseOk,
                "micNoiseFloorDbfs" to report.micNoiseFloorDbfs?.toDouble(),
                "measuredLatencyMs" to report.measuredLatencyMs?.toLong(),
                "batteryPercent" to report.batteryPercent?.toLong(),
                "ipRatingOfficial" to report.ipRatingOfficial.take(160),
                "aiSummary" to report.aiSummary.take(2000),
                "updatedAt" to FieldValue.serverTimestamp()
            )

            if (documentExists(docRef)) {
                opType = OperationType.UPDATE
                val updatePayload = baseFields.mapValues { (_, v) -> v ?: FieldValue.delete() }
                docRef.update(updatePayload).await()
            } else {
                val createPayload = baseFields.filterValues { it != null } + mapOf(
                    "userId" to uid,
                    "createdAt" to FieldValue.serverTimestamp()
                )
                docRef.set(createPayload).await()
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, opType, docPath)
            Result.failure(e)
        }
    }

    suspend fun saveBatterySample(sample: BatterySampleEntity): Result<Unit> {
        val docId = safeId(sample.id)
        var docPath = "users/unauthenticated/battery_samples/$docId"
        return try {
            val uid = requireUserId()
            val docRef = db.collection("users").document(uid).collection("battery_samples").document(docId)
            docPath = docRef.path
            // Battery telemetry samples are immutable in firestore.rules (allow update: if false).
            // Skip duplicate writes idempotently if the sample already exists.
            if (documentExists(docRef)) {
                return Result.success(Unit)
            }
            val payload = mapOf(
                "userId" to uid,
                "deviceName" to sample.deviceName.ifBlank { "Audio Device" }.take(160),
                "deviceAddress" to sample.deviceAddress.take(64),
                "batteryPercent" to sample.batteryPercent.coerceIn(0, 100).toLong(),
                "recordedAtMs" to sample.timestampMs.coerceAtLeast(1L),
                "createdAt" to FieldValue.serverTimestamp()
            )
            docRef.set(payload).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, docPath)
            Result.failure(e)
        }
    }

    suspend fun saveFrequencyPreset(preset: FrequencyPresetEntity): Result<Unit> {
        val docId = safeId(preset.id)
        var docPath = "users/unauthenticated/frequency_presets/$docId"
        var opType = OperationType.CREATE
        return try {
            val uid = requireUserId()
            val docRef = db.collection("users").document(uid).collection("frequency_presets").document(docId)
            docPath = docRef.path

            val baseFields = mapOf<String, Any?>(
                "name" to preset.name.ifBlank { "Custom Preset" }.take(100),
                "frequencyHz" to preset.frequencyHz.toDouble().coerceIn(20.0, 20000.0),
                "waveformName" to preset.waveformName.take(32),
                "balance" to preset.balance.toDouble().coerceIn(-1.0, 1.0),
                "phaseInverted" to preset.phaseInverted,
                "eqSubBassDb" to preset.eqSubBassDb.coerceIn(-6, 6).toLong(),
                "eqBassDb" to preset.eqBassDb.coerceIn(-6, 6).toLong(),
                "eqMidDb" to preset.eqMidDb.coerceIn(-6, 6).toLong(),
                "eqPresenceDb" to preset.eqPresenceDb.coerceIn(-6, 6).toLong(),
                "eqTrebleDb" to preset.eqTrebleDb.coerceIn(-6, 6).toLong(),
                "bassBoostStrength" to preset.bassBoostStrength.coerceIn(0, 1000).toLong(),
                "voiceEnhanceMb" to preset.voiceEnhanceMb.coerceIn(0, 1500).toLong(),
                "gamingProfileId" to preset.gamingProfileId?.take(64),
                "updatedAt" to FieldValue.serverTimestamp()
            )

            if (documentExists(docRef)) {
                opType = OperationType.UPDATE
                val updatePayload = baseFields.mapValues { (_, v) -> v ?: FieldValue.delete() }
                docRef.update(updatePayload).await()
            } else {
                val createPayload = baseFields.filterValues { it != null } + mapOf(
                    "userId" to uid,
                    "createdAt" to FieldValue.serverTimestamp()
                )
                docRef.set(createPayload).await()
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, opType, docPath)
            Result.failure(e)
        }
    }

    suspend fun deleteFrequencyPreset(presetId: String): Result<Unit> {
        val docId = safeId(presetId)
        var docPath = "users/unauthenticated/frequency_presets/$docId"
        return try {
            val uid = requireUserId()
            val docRef = db.collection("users").document(uid).collection("frequency_presets").document(docId)
            docPath = docRef.path
            docRef.delete().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, docPath)
            Result.failure(e)
        }
    }
}
