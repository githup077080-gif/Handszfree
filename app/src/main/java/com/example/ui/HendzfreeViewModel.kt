package com.example.ui

import android.graphics.Bitmap
import android.util.Log
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.audio.MicLabState
import com.example.audio.MicrophoneLabEngine
import com.example.audio.PrecisionAudioEngine
import com.example.audio.SignalWaveform
import com.example.audio.StereoRoute
import com.example.audio.StudioAudioState
import com.example.bluetooth.AudioOutputRoute
import com.example.bluetooth.BluetoothAdapterState
import com.example.bluetooth.BluetoothAudioDevice
import com.example.bluetooth.BluetoothManager
import com.example.bluetooth.BluetoothPermissionState
import com.example.bluetooth.BluetoothScanMode
import com.example.bluetooth.BluetoothScanState
import com.example.bluetooth.ConnectionActionResult
import com.example.bluetooth.HardwareCapabilityStatus
import com.example.data.cloud.HendzfreeCloudRepository
import com.example.data.cloud.classifyFirestoreUserMessage
import com.example.data.cloud.extractFirestoreException
import com.example.data.local.BatterySampleEntity
import com.example.data.local.BluetoothDeviceHistoryEntity
import com.example.data.local.BluetoothTelemetryEntity
import com.example.data.local.DiagnosticReportEntity
import com.example.data.local.FrequencyPresetEntity
import com.example.data.local.HendzfreeDao
import com.example.data.local.IdentifiedDeviceEntity
import com.example.data.local.PendingSyncOpEntity
import com.example.data.prefs.UserPreferencesRepository
import com.example.data.prefs.UserSettings
import com.example.heis.BatteryHealthAssessment
import com.example.heis.ComparisonResult
import com.example.heis.GamingAudioProfile
import com.example.heis.HeisAiEngine
import com.example.heis.HeisIdentificationResult
import com.example.heis.ProductKnowledgeEngine
import com.example.ui.i18n.AppLanguage
import com.example.ui.i18n.AppThemeMode
import com.google.firebase.firestore.FirebaseFirestoreException
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import java.util.UUID

private const val TAG = "HendzfreeVM"

private const val COL_IDENTIFIED_DEVICES = "identified_devices"
private const val COL_DIAGNOSTIC_REPORTS = "diagnostic_reports"
private const val COL_BATTERY_SAMPLES = "battery_samples"
private const val COL_FREQUENCY_PRESETS = "frequency_presets"
private const val OP_UPSERT = "UPSERT"
private const val OP_DELETE = "DELETE"

sealed interface AiTaskState<out T> {
    data object Idle : AiTaskState<Nothing>
    data object Loading : AiTaskState<Nothing>
    data class Success<T>(val data: T) : AiTaskState<T>
    data class Error(val message: String) : AiTaskState<Nothing>
}

data class LabDiagnosticSessionState(
    val selectedDeviceName: String = "",
    val leftChannelOk: Boolean = false,
    val rightChannelOk: Boolean = false,
    val stereoPhaseOk: Boolean = false,
    val measuredLatencyMs: Int? = null,
    val isLatencyRunning: Boolean = false,
    val latencyBeepPromptActive: Boolean = false,
    val latencyStepIndex: Int = 0,
    val latencyTotalSteps: Int = 5,
    val officialIpRating: String = "Not checked",
    val ipRatingVerified: Boolean = false,
    val ipLookupDetail: String = ""
)

class HendzfreeViewModel(
    private val currentUserId: String,
    private val dao: HendzfreeDao,
    private val cloudRepo: HendzfreeCloudRepository?,
    private val bluetoothManager: BluetoothManager,
    private val audioEngine: PrecisionAudioEngine,
    private val micLabEngine: MicrophoneLabEngine,
    private val prefsRepo: UserPreferencesRepository
) : ViewModel() {

    val userSettings: StateFlow<UserSettings> = prefsRepo.settings
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), UserSettings())

    val pairedAndConnectedDevices: StateFlow<List<BluetoothAudioDevice>> = bluetoothManager.pairedAndConnected
    val nearbyDevices: StateFlow<List<BluetoothAudioDevice>> = bluetoothManager.nearbyDiscovered
    val scanState: StateFlow<BluetoothScanState> = bluetoothManager.scanState
    val isScanningNearby: StateFlow<Boolean> = scanState
        .map { it is BluetoothScanState.Scanning }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), false)

    val adapterState: StateFlow<BluetoothAdapterState> = bluetoothManager.adapterState
    val permissionState: StateFlow<BluetoothPermissionState> = bluetoothManager.permissionState
    val hardwareCapabilities: StateFlow<HardwareCapabilityStatus> = bluetoothManager.capabilityStatus
    val audioOutputs: StateFlow<List<AudioOutputRoute>> = bluetoothManager.audioOutputs

    val bluetoothDeviceHistory: StateFlow<List<BluetoothDeviceHistoryEntity>> = bluetoothManager.deviceHistory
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), emptyList())
    val bluetoothTelemetryLogs: StateFlow<List<BluetoothTelemetryEntity>> = bluetoothManager.telemetryLogs
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), emptyList())

    private val _selectedScanMode = MutableStateFlow(BluetoothScanMode.AUTO_DUAL)
    val selectedScanMode: StateFlow<BluetoothScanMode> = _selectedScanMode.asStateFlow()

    private val _btActionFeedback = MutableStateFlow<ConnectionActionResult?>(null)
    val btActionFeedback: StateFlow<ConnectionActionResult?> = _btActionFeedback.asStateFlow()

    val studioAudioState: StateFlow<StudioAudioState> = audioEngine.state
    val micLabState: StateFlow<MicLabState> = micLabEngine.state

    val savedIdentifiedDevices: StateFlow<List<IdentifiedDeviceEntity>> = dao.observeIdentifiedDevices()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), emptyList())

    val diagnosticReports: StateFlow<List<DiagnosticReportEntity>> = dao.observeDiagnosticReports()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), emptyList())

    val batterySamples: StateFlow<List<BatterySampleEntity>> = dao.observeBatterySamples()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), emptyList())

    val batteryAssessment: StateFlow<BatteryHealthAssessment> = batterySamples
        .map { samples -> HeisAiEngine.evaluateBatteryHistory(samples) }
        .stateIn(
            viewModelScope,
            SharingStarted.WhileSubscribed(5000L),
            HeisAiEngine.evaluateBatteryHistory(emptyList())
        )

    val frequencyPresets: StateFlow<List<FrequencyPresetEntity>> = dao.observeFrequencyPresets()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), emptyList())

    private val _identificationState = MutableStateFlow<AiTaskState<HeisIdentificationResult>>(AiTaskState.Idle)
    val identificationState: StateFlow<AiTaskState<HeisIdentificationResult>> = _identificationState.asStateFlow()

    private val _deviceSavedFlag = MutableStateFlow(false)
    val deviceSavedFlag: StateFlow<Boolean> = _deviceSavedFlag.asStateFlow()

    private val _comparisonState = MutableStateFlow<AiTaskState<ComparisonResult>>(AiTaskState.Idle)
    val comparisonState: StateFlow<AiTaskState<ComparisonResult>> = _comparisonState.asStateFlow()

    private val _labAiAdviceState = MutableStateFlow<AiTaskState<String>>(AiTaskState.Idle)
    val labAiAdviceState: StateFlow<AiTaskState<String>> = _labAiAdviceState.asStateFlow()

    private val _labState = MutableStateFlow(LabDiagnosticSessionState())
    val labState: StateFlow<LabDiagnosticSessionState> = _labState.asStateFlow()

    private val _cloudSyncError = MutableStateFlow<String?>(null)
    val cloudSyncError: StateFlow<String?> = _cloudSyncError.asStateFlow()

    private val _prefillIdentifyQuery = MutableStateFlow("")
    val prefillIdentifyQuery: StateFlow<String> = _prefillIdentifyQuery.asStateFlow()

    private var latencyJob: Job? = null
    private var lastBeepEmitMs: Long = 0L
    private val collectedLatencies = mutableListOf<Int>()

    private val syncMutex = Mutex()
    private val lastSeenCloudIds = mutableMapOf<String, Set<String>>()

    init {
        bluetoothManager.startMonitoring()
        if (cloudRepo != null) {
            viewModelScope.launch { flushPendingCloudSync() }
            startCloudListeners(cloudRepo)
        }
        viewModelScope.launch {
            prefsRepo.settings.collect { settings ->
                audioEngine.setVolumeSafetyLock(settings.volumeSafetyLock)
            }
        }
    }

    private fun startCloudListeners(repo: HendzfreeCloudRepository) {
        viewModelScope.launch {
            repo.observeIdentifiedDevices(currentUserId)
                .catch { handleStreamError(COL_IDENTIFIED_DEVICES, it) }
                .collect { items ->
                    reconcileCollectionSnapshot(
                        collection = COL_IDENTIFIED_DEVICES,
                        cloudIds = items.map { it.id }.toSet(),
                        applyUpserts = { pendingUpserts, pendingDeletes ->
                            val toUpsert = items.filter { it.id !in pendingDeletes && it.id !in pendingUpserts }
                            if (toUpsert.isNotEmpty()) dao.upsertIdentifiedDevices(toUpsert)
                        },
                        deleteLocalById = { id -> dao.deleteIdentifiedDevice(id) }
                    )
                }
        }
        viewModelScope.launch {
            repo.observeDiagnosticReports(currentUserId)
                .catch { handleStreamError(COL_DIAGNOSTIC_REPORTS, it) }
                .collect { items ->
                    reconcileCollectionSnapshot(
                        collection = COL_DIAGNOSTIC_REPORTS,
                        cloudIds = items.map { it.id }.toSet(),
                        applyUpserts = { pendingUpserts, pendingDeletes ->
                            val toUpsert = items.filter { it.id !in pendingDeletes && it.id !in pendingUpserts }
                            if (toUpsert.isNotEmpty()) dao.upsertDiagnosticReports(toUpsert)
                        },
                        deleteLocalById = { id -> dao.deleteDiagnosticReport(id) }
                    )
                }
        }
        viewModelScope.launch {
            repo.observeBatterySamples(currentUserId)
                .catch { handleStreamError(COL_BATTERY_SAMPLES, it) }
                .collect { items ->
                    reconcileCollectionSnapshot(
                        collection = COL_BATTERY_SAMPLES,
                        cloudIds = items.map { it.id }.toSet(),
                        applyUpserts = { pendingUpserts, pendingDeletes ->
                            val toUpsert = items.filter { it.id !in pendingDeletes && it.id !in pendingUpserts }
                            if (toUpsert.isNotEmpty()) dao.upsertBatterySamples(toUpsert)
                        },
                        deleteLocalById = { id -> dao.deleteBatterySample(id) }
                    )
                }
        }
        viewModelScope.launch {
            repo.observeFrequencyPresets(currentUserId)
                .catch { handleStreamError(COL_FREQUENCY_PRESETS, it) }
                .collect { items ->
                    reconcileCollectionSnapshot(
                        collection = COL_FREQUENCY_PRESETS,
                        cloudIds = items.map { it.id }.toSet(),
                        applyUpserts = { pendingUpserts, pendingDeletes ->
                            val toUpsert = items.filter { it.id !in pendingDeletes && it.id !in pendingUpserts && !it.builtIn }
                            if (toUpsert.isNotEmpty()) dao.upsertFrequencyPresets(toUpsert)
                        },
                        deleteLocalById = { id -> dao.deleteCustomPreset(id) }
                    )
                }
        }
    }

    private suspend fun reconcileCollectionSnapshot(
        collection: String,
        cloudIds: Set<String>,
        applyUpserts: suspend (pendingUpserts: Set<String>, pendingDeletes: Set<String>) -> Unit,
        deleteLocalById: suspend (String) -> Unit
    ) {
        val pendingOps = dao.getPendingSyncOpsForCollection(currentUserId, collection)
        val pendingDeletes = pendingOps.filter { it.operation == OP_DELETE }.map { it.docId }.toSet()
        val pendingUpserts = pendingOps.filter { it.operation == OP_UPSERT }.map { it.docId }.toSet()

        applyUpserts(pendingUpserts, pendingDeletes)

        val previousCloudIds = lastSeenCloudIds[collection]
        if (previousCloudIds != null) {
            val removedInCloud = (previousCloudIds - cloudIds) - pendingUpserts
            removedInCloud.forEach { deleteLocalById(it) }
        }
        lastSeenCloudIds[collection] = cloudIds

        if (pendingOps.isNotEmpty()) {
            viewModelScope.launch { flushPendingCloudSync() }
        }
    }

    suspend fun flushPendingCloudSync() {
        val repo = cloudRepo ?: return
        syncMutex.withLock {
            val ops = dao.getPendingSyncOps(currentUserId)
            for (op in ops) {
                val res = when (op.collection) {
                    COL_IDENTIFIED_DEVICES -> when (op.operation) {
                        OP_UPSERT -> dao.getIdentifiedDeviceById(op.docId)?.let { repo.saveIdentifiedDevice(it) } ?: Result.success(Unit)
                        OP_DELETE -> repo.deleteIdentifiedDevice(op.docId)
                        else -> Result.success(Unit)
                    }
                    COL_DIAGNOSTIC_REPORTS -> when (op.operation) {
                        OP_UPSERT -> dao.getDiagnosticReportById(op.docId)?.let { repo.saveDiagnosticReport(it) } ?: Result.success(Unit)
                        else -> Result.success(Unit)
                    }
                    COL_BATTERY_SAMPLES -> when (op.operation) {
                        OP_UPSERT -> dao.getBatterySampleById(op.docId)?.let { repo.saveBatterySample(it) } ?: Result.success(Unit)
                        else -> Result.success(Unit)
                    }
                    COL_FREQUENCY_PRESETS -> when (op.operation) {
                        OP_UPSERT -> dao.getFrequencyPresetById(op.docId)?.let { repo.saveFrequencyPreset(it) } ?: Result.success(Unit)
                        OP_DELETE -> repo.deleteFrequencyPreset(op.docId)
                        else -> Result.success(Unit)
                    }
                    else -> Result.success(Unit)
                }
                if (res.isSuccess) {
                    dao.deletePendingSyncOp(op.userId, op.collection, op.docId)
                } else {
                    val err = res.exceptionOrNull()
                    if (err != null && extractFirestoreException(err)?.code == FirebaseFirestoreException.Code.UNAVAILABLE) {
                        // Offline: retain pending outbox items and stop retrying in a tight loop.
                        break
                    }
                }
            }
        }
    }

    private suspend fun syncUpsertWithOutbox(
        collection: String,
        docId: String,
        cloudAction: suspend (HendzfreeCloudRepository) -> Result<Unit>
    ) {
        val repo = cloudRepo ?: return
        val op = PendingSyncOpEntity(
            userId = currentUserId,
            collection = collection,
            docId = docId,
            operation = OP_UPSERT,
            createdAtMs = System.currentTimeMillis()
        )
        dao.upsertPendingSyncOp(op)
        val res = cloudAction(repo)
        if (res.isSuccess) {
            dao.deletePendingSyncOp(currentUserId, collection, docId)
        } else {
            res.exceptionOrNull()?.let { reportCloudError(it) }
        }
    }

    private suspend fun syncDeleteWithOutbox(
        collection: String,
        docId: String,
        cloudAction: suspend (HendzfreeCloudRepository) -> Result<Unit>
    ) {
        val repo = cloudRepo ?: return
        val op = PendingSyncOpEntity(
            userId = currentUserId,
            collection = collection,
            docId = docId,
            operation = OP_DELETE,
            createdAtMs = System.currentTimeMillis()
        )
        dao.upsertPendingSyncOp(op)
        val res = cloudAction(repo)
        if (res.isSuccess) {
            dao.deletePendingSyncOp(currentUserId, collection, docId)
        } else {
            res.exceptionOrNull()?.let { reportCloudError(it) }
        }
    }

    private fun reportCloudError(error: Throwable) {
        _cloudSyncError.value = classifyFirestoreUserMessage(error)
    }

    private fun handleStreamError(collection: String, error: Throwable) {
        val firestoreError = extractFirestoreException(error)
        if (firestoreError == null && error is CancellationException) throw error
        val rootError = firestoreError ?: error
        Log.w(TAG, "Cloud sync stream error on $collection", rootError)
        _cloudSyncError.value = classifyFirestoreUserMessage(rootError)
    }

    fun dismissSyncError() {
        _cloudSyncError.value = null
    }

    // --- Preferences ---
    fun toggleLanguage() {
        viewModelScope.launch {
            val next = if (userSettings.value.language == AppLanguage.EN) AppLanguage.FA else AppLanguage.EN
            prefsRepo.setLanguage(next)
        }
    }

    fun toggleTheme() {
        viewModelScope.launch {
            val next = if (userSettings.value.themeMode == AppThemeMode.DARK) AppThemeMode.LIGHT else AppThemeMode.DARK
            prefsRepo.setThemeMode(next)
        }
    }

    fun setVolumeSafetyLock(locked: Boolean) {
        viewModelScope.launch {
            prefsRepo.setVolumeSafetyLock(locked)
            audioEngine.setVolumeSafetyLock(locked)
        }
    }

    // --- Bluetooth Hub & Stage 2 Engine ---
    fun refreshBluetoothHardware() {
        bluetoothManager.refreshAll()
    }

    fun setScanMode(mode: BluetoothScanMode) {
        _selectedScanMode.value = mode
    }

    fun startNearbyBluetoothScan(): Boolean = bluetoothManager.startNearbyScan(_selectedScanMode.value)

    fun stopNearbyBluetoothScan() {
        bluetoothManager.stopNearbyScan()
    }

    fun pairBluetoothDevice(address: String) {
        _btActionFeedback.value = bluetoothManager.pairDevice(address)
    }

    fun connectBleGatt(address: String) {
        _btActionFeedback.value = bluetoothManager.connectBleGatt(address)
    }

    fun disconnectBleGatt(address: String) {
        _btActionFeedback.value = bluetoothManager.disconnectBleGatt(address)
    }

    fun probeDeviceBattery(address: String) {
        bluetoothManager.probeDeviceBattery(address)
    }

    fun requestForgetOrSystemManage() {
        _btActionFeedback.value = bluetoothManager.connector.requestForgetDeviceInfo()
    }

    fun openSystemBluetoothSettings() {
        bluetoothManager.openSystemBluetoothSettings()
    }

    fun selectCommunicationRoute(routeId: Int) {
        _btActionFeedback.value = bluetoothManager.selectCommunicationRoute(routeId)
    }

    fun toggleMultiOutputRoute(routeId: Int) {
        _btActionFeedback.value = bluetoothManager.toggleMultiOutput(routeId)
    }

    fun clearBtActionFeedback() {
        _btActionFeedback.value = null
    }

    fun deleteDeviceHistory(address: String) {
        viewModelScope.launch {
            bluetoothManager.repository.removeDeviceHistory(address)
        }
    }

    fun prepareIdentifyFromDevice(device: BluetoothAudioDevice) {
        _prefillIdentifyQuery.value = device.name
    }

    fun prepareLabFromDevice(device: BluetoothAudioDevice) {
        _labState.update { it.copy(selectedDeviceName = device.name) }
    }

    // --- HEIS AI Identification ---
    fun identifyEarbuds(bitmap: Bitmap?, queryText: String, activeDevice: BluetoothAudioDevice?) {
        if (bitmap == null && queryText.isBlank() && activeDevice == null) {
            _identificationState.value = AiTaskState.Error("Provide a photo, model clue, or select an active Bluetooth device.")
            return
        }
        viewModelScope.launch {
            _identificationState.value = AiTaskState.Loading
            _deviceSavedFlag.value = false
            try {
                val result = HeisAiEngine.identifyHardware(bitmap, queryText, activeDevice)
                _identificationState.value = AiTaskState.Success(result)
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.e(TAG, "HEIS identification failed", e)
                _identificationState.value = AiTaskState.Error(
                    e.localizedMessage ?: "HEIS hardware identification failed."
                )
            }
        }
    }

    fun saveCurrentIdentificationToLocker() {
        if (_deviceSavedFlag.value) return
        val current = (_identificationState.value as? AiTaskState.Success)?.data ?: return
        _deviceSavedFlag.value = true
        viewModelScope.launch {
            val entity = IdentifiedDeviceEntity(
                id = "dev_${UUID.randomUUID().toString().take(12)}",
                manufacturer = current.manufacturer,
                model = current.model,
                productFamily = current.productFamily,
                confidenceScore = current.confidenceScore,
                dataSourceStatus = current.dataSourceStatus.name,
                verifiedCatalogMatch = current.isVerifiedCatalogMatch,
                bluetoothVersion = current.bluetoothVersion,
                codecsCsv = current.codecs.joinToString(", "),
                drivers = current.drivers,
                microphoneSpecs = current.microphoneSpecs,
                officialIpRating = current.officialIpRating,
                ipRatingVerified = current.ipRatingVerified,
                countryOfManufacture = current.countryOfManufacture,
                estimatedPriceUsd = current.estimatedPriceUsd,
                gamingCapabilities = current.gamingCapabilities,
                authenticityScore = current.authenticityScore,
                authenticityVerdict = current.authenticityVerdict,
                summary = current.verifiedSummary + if (current.estimatedSummary.isNotBlank()) " ${current.estimatedSummary}" else "",
                createdAtMs = System.currentTimeMillis()
            )
            dao.upsertIdentifiedDevice(entity)
            syncUpsertWithOutbox(COL_IDENTIFIED_DEVICES, entity.id) { repo ->
                repo.saveIdentifiedDevice(entity)
            }
        }
    }

    fun deleteIdentifiedDevice(deviceId: String) {
        viewModelScope.launch {
            dao.deleteIdentifiedDevice(deviceId)
            syncDeleteWithOutbox(COL_IDENTIFIED_DEVICES, deviceId) { repo ->
                repo.deleteIdentifiedDevice(deviceId)
            }
        }
    }

    fun compareDevices(deviceAId: String, deviceBId: String) {
        val allOptions = buildComparisonOptions()
        val a = allOptions.firstOrNull { it.first == deviceAId } ?: return
        val b = allOptions.firstOrNull { it.first == deviceBId } ?: return
        viewModelScope.launch {
            _comparisonState.value = AiTaskState.Loading
            try {
                val result = HeisAiEngine.compareCatalogOrSavedDevices(
                    deviceASummary = a.third,
                    deviceBSummary = b.third,
                    deviceAName = a.second,
                    deviceBName = b.second
                )
                _comparisonState.value = AiTaskState.Success(result)
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.e(TAG, "Comparison failed", e)
                _comparisonState.value = AiTaskState.Error(e.localizedMessage ?: "Comparison failed.")
            }
        }
    }

    fun buildComparisonOptions(): List<Triple<String, String, String>> {
        val saved = savedIdentifiedDevices.value.map {
            Triple(
                "saved_${it.id}",
                "${it.manufacturer} ${it.model}",
                "BT: ${it.bluetoothVersion}, Codecs: ${it.codecsCsv}, Drivers: ${it.drivers}, IP: ${it.officialIpRating}, Gaming: ${it.gamingCapabilities}"
            )
        }
        val catalog = ProductKnowledgeEngine.verifiedCatalog.map {
            Triple(
                "cat_${it.catalogId}",
                "${it.manufacturer} ${it.model}",
                "BT: ${it.bluetoothVersion}, Codecs: ${it.codecs.joinToString()}, Drivers: ${it.drivers}, IP: ${it.officialIpRating}, Gaming: ${it.gamingCapabilities}, Price: ${it.estimatedMsrpUsd}"
            )
        }
        return saved + catalog
    }

    // --- Diagnostic Laboratory ---
    fun setLabDeviceName(name: String) {
        _labState.update { it.copy(selectedDeviceName = name) }
    }

    fun recordRealBatterySample(device: BluetoothAudioDevice?) {
        val pct = device?.batteryPercent ?: return
        viewModelScope.launch {
            val sample = BatterySampleEntity(
                id = "bat_${UUID.randomUUID().toString().take(12)}",
                deviceName = device.name,
                deviceAddress = device.address,
                batteryPercent = pct,
                timestampMs = System.currentTimeMillis()
            )
            dao.upsertBatterySample(sample)
            syncUpsertWithOutbox(COL_BATTERY_SAMPLES, sample.id) { repo ->
                repo.saveBatterySample(sample)
            }
        }
    }

    fun playLabChannelTest(channel: StereoRoute, freqHz: Float, invertedPhase: Boolean = false) {
        audioEngine.playDiagnosticTone(freqHz, channel, invertedPhase, durationMs = 700L)
        _labState.update {
            when {
                invertedPhase -> it
                channel == StereoRoute.LEFT -> it.copy(leftChannelOk = true)
                channel == StereoRoute.RIGHT -> it.copy(rightChannelOk = true)
                else -> it.copy(stereoPhaseOk = true)
            }
        }
    }

    fun startMicCapture() {
        micLabEngine.startMicCapture(maxSeconds = 4)
    }

    fun stopMicCapture() {
        micLabEngine.stopMicCapture()
    }

    fun playMicLoopback() {
        micLabEngine.playLoopback()
    }

    fun startLatencyTapTest() {
        latencyJob?.cancel()
        collectedLatencies.clear()
        _labState.update {
            it.copy(
                isLatencyRunning = true,
                latencyBeepPromptActive = false,
                latencyStepIndex = 0,
                measuredLatencyMs = null
            )
        }
        latencyJob = viewModelScope.launch {
            for (step in 1..5) {
                _labState.update { it.copy(latencyStepIndex = step, latencyBeepPromptActive = false) }
                delay((900L..1600L).random())
                lastBeepEmitMs = System.currentTimeMillis()
                audioEngine.playDiagnosticTone(1200f, StereoRoute.BOTH, false, 120L)
                _labState.update { it.copy(latencyBeepPromptActive = true) }
                var waited = 0L
                while (waited < 1500L && _labState.value.latencyBeepPromptActive) {
                    delay(25L)
                    waited += 25L
                }
            }
            val avg = if (collectedLatencies.isNotEmpty()) collectedLatencies.average().toInt() else null
            _labState.update {
                it.copy(
                    isLatencyRunning = false,
                    latencyBeepPromptActive = false,
                    measuredLatencyMs = avg
                )
            }
        }
    }

    fun registerLatencyTap() {
        if (!_labState.value.latencyBeepPromptActive) return
        val delta = (System.currentTimeMillis() - lastBeepEmitMs).toInt().coerceIn(20, 1500)
        collectedLatencies.add(delta)
        _labState.update { it.copy(latencyBeepPromptActive = false) }
    }

    fun lookupOfficialIpRating(deviceName: String) {
        val target = deviceName.ifBlank { hardwareCapabilities.value.activeRouteName }
        viewModelScope.launch {
            _labAiAdviceState.value = AiTaskState.Loading
            try {
                val (rating, verified, detail) = HeisAiEngine.lookupOfficialIpRating(target)
                _labState.update {
                    it.copy(
                        officialIpRating = rating,
                        ipRatingVerified = verified,
                        ipLookupDetail = detail
                    )
                }
                _labAiAdviceState.value = AiTaskState.Idle
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.e(TAG, "IP lookup failed", e)
                _labAiAdviceState.value = AiTaskState.Error(e.localizedMessage ?: "IP rating lookup failed.")
            }
        }
    }

    fun saveAndAnalyzeDiagnosticReport(activeDevice: BluetoothAudioDevice?) {
        val currentLab = _labState.value
        val deviceName = currentLab.selectedDeviceName.ifBlank {
            activeDevice?.name ?: hardwareCapabilities.value.activeRouteName
        }
        val micDbfs = micLabState.value.rmsDbfs.takeIf { it > -89f }
        val report = DiagnosticReportEntity(
            id = "rep_${UUID.randomUUID().toString().take(12)}",
            deviceName = deviceName,
            leftChannelOk = currentLab.leftChannelOk,
            rightChannelOk = currentLab.rightChannelOk,
            stereoPhaseOk = currentLab.stereoPhaseOk,
            micNoiseFloorDbfs = micDbfs,
            measuredLatencyMs = currentLab.measuredLatencyMs,
            batteryPercent = activeDevice?.batteryPercent,
            ipRatingOfficial = currentLab.officialIpRating,
            aiSummary = "",
            createdAtMs = System.currentTimeMillis()
        )
        viewModelScope.launch {
            _labAiAdviceState.value = AiTaskState.Loading
            try {
                val summary = HeisAiEngine.analyzeDiagnosticReport(report, userSettings.value.language.code)
                val finalReport = report.copy(aiSummary = summary)
                dao.upsertDiagnosticReport(finalReport)
                syncUpsertWithOutbox(COL_DIAGNOSTIC_REPORTS, finalReport.id) { repo ->
                    repo.saveDiagnosticReport(finalReport)
                }
                _labAiAdviceState.value = AiTaskState.Success(summary)
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.e(TAG, "Diagnostic analysis failed", e)
                dao.upsertDiagnosticReport(report)
                syncUpsertWithOutbox(COL_DIAGNOSTIC_REPORTS, report.id) { repo ->
                    repo.saveDiagnosticReport(report)
                }
                _labAiAdviceState.value = AiTaskState.Error(e.localizedMessage ?: "AI diagnostic analysis failed.")
            }
        }
    }

    // --- Frequency Studio & Gaming Audio ---
    fun setFrequency(hz: Float) = audioEngine.setFrequency(hz)
    fun setWaveform(waveform: SignalWaveform) = audioEngine.setWaveform(waveform)
    fun setStereoRoute(route: StereoRoute) = audioEngine.setStereoRoute(route)
    fun setBalance(balance: Float) = audioEngine.setBalance(balance)
    fun setGain(gain: Float) = audioEngine.setGain(gain)
    fun setPhaseInverted(inverted: Boolean) = audioEngine.setPhaseInverted(inverted)
    fun togglePlayback() {
        if (audioEngine.state.value.isPlaying) audioEngine.stopSignal() else audioEngine.startSignal()
    }
    fun toggleSweep() {
        if (audioEngine.state.value.isSweeping) audioEngine.stopSignal() else audioEngine.startSweep()
    }
    fun startWaterEjection() = audioEngine.startWaterEjectionPulse()
    fun stopAudioStudio() = audioEngine.stopSignal()
    fun setEqBand(band: Int, db: Int) = audioEngine.setEqBand(band, db)
    fun setBassBoost(strength: Int) = audioEngine.setBassBoost(strength)
    fun setVoiceEnhancement(gainMb: Int) = audioEngine.setVoiceEnhancement(gainMb)

    fun applyGamingProfile(profile: GamingAudioProfile) {
        audioEngine.applyGamingProfile(
            profileId = profile.id,
            eqBandsDb = profile.eqBandOffsetsDb,
            bassStrength = profile.bassBoostStrength,
            voiceMb = profile.voiceEnhancementGainMb
        )
        audioEngine.setFrequency(profile.focusFrequencyHz)
    }

    fun playPositionalCue(route: StereoRoute) {
        val freq = when (route) {
            StereoRoute.LEFT -> 1800f
            StereoRoute.BOTH -> 2600f
            StereoRoute.RIGHT -> 3400f
        }
        audioEngine.playDiagnosticTone(freq, route, false, 350L)
    }

    fun applyPreset(preset: FrequencyPresetEntity) {
        audioEngine.setFrequency(preset.frequencyHz)
        SignalWaveform.entries.firstOrNull { it.name == preset.waveformName }?.let {
            audioEngine.setWaveform(it)
        }
        audioEngine.setBalance(preset.balance)
        audioEngine.setPhaseInverted(preset.phaseInverted)
        audioEngine.applyGamingProfile(
            profileId = preset.gamingProfileId ?: preset.id,
            eqBandsDb = listOf(
                preset.eqSubBassDb,
                preset.eqBassDb,
                preset.eqMidDb,
                preset.eqPresenceDb,
                preset.eqTrebleDb
            ),
            bassStrength = preset.bassBoostStrength,
            voiceMb = preset.voiceEnhanceMb
        )
    }

    fun saveCurrentStudioPreset(name: String) {
        val cleanName = name.trim().take(100)
        if (cleanName.isBlank()) return
        val st = audioEngine.state.value
        val preset = FrequencyPresetEntity(
            id = "pre_${UUID.randomUUID().toString().take(12)}",
            name = cleanName,
            frequencyHz = st.frequencyHz,
            waveformName = st.waveform.name,
            balance = st.balance,
            phaseInverted = st.phaseInverted,
            eqSubBassDb = st.eqBandsDb.getOrElse(0) { 0 },
            eqBassDb = st.eqBandsDb.getOrElse(1) { 0 },
            eqMidDb = st.eqBandsDb.getOrElse(2) { 0 },
            eqPresenceDb = st.eqBandsDb.getOrElse(3) { 0 },
            eqTrebleDb = st.eqBandsDb.getOrElse(4) { 0 },
            bassBoostStrength = st.bassBoostStrength,
            voiceEnhanceMb = st.voiceEnhanceMb,
            gamingProfileId = st.activeProfileId,
            builtIn = false,
            createdAtMs = System.currentTimeMillis()
        )
        viewModelScope.launch {
            dao.upsertFrequencyPreset(preset)
            syncUpsertWithOutbox(COL_FREQUENCY_PRESETS, preset.id) { repo ->
                repo.saveFrequencyPreset(preset)
            }
        }
    }

    fun deleteCustomPreset(presetId: String) {
        viewModelScope.launch {
            dao.deleteCustomPreset(presetId)
            syncDeleteWithOutbox(COL_FREQUENCY_PRESETS, presetId) { repo ->
                repo.deleteFrequencyPreset(presetId)
            }
        }
    }

    override fun onCleared() {
        super.onCleared()
        latencyJob?.cancel()
        bluetoothManager.stopMonitoring()
        audioEngine.release()
        micLabEngine.release()
    }
}
