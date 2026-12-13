package com.example

import android.Manifest
import android.content.Context
import android.os.Build
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.ui.Modifier
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.example.ui.i18n.AppLanguage
import com.example.ui.i18n.EnglishStrings
import com.example.ui.i18n.LocalHeisStrings
import com.example.ui.screens.AudioOutputsAndMultiDeviceCard
import com.example.ui.screens.BluetoothDeviceStage2Card
import com.example.ui.theme.HendzfreeTheme
import com.example.bluetooth.AudioOutputRoute
import com.example.bluetooth.BatteryReading
import com.example.bluetooth.BatterySource
import com.example.bluetooth.BluetoothAudioDevice
import com.example.bluetooth.BluetoothBatteryMonitor
import com.example.bluetooth.BluetoothCodecAnalyzer
import com.example.bluetooth.BluetoothCodecReport
import com.example.bluetooth.BluetoothManager
import com.example.bluetooth.BluetoothPermissions
import com.example.bluetooth.BluetoothRepository
import com.example.bluetooth.BluetoothScanner
import com.example.bluetooth.BluetoothSignalAnalyzer
import com.example.bluetooth.BluetoothStateMonitor
import com.example.bluetooth.BluetoothTransportType
import com.example.bluetooth.ConnectionActionResult
import com.example.bluetooth.MultiDeviceManager
import com.example.bluetooth.MultiOutputState
import com.example.bluetooth.SignalQualityTier
import com.example.bluetooth.toDeviceInfo
import com.example.data.local.HendzfreeDatabase
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class BluetoothStage2Tests {

    @get:Rule
    val composeTestRule = createComposeRule()

    @Test
    fun `permissions adapt properly across Android 11 and Android 12+`() {
        val context = ApplicationProvider.getApplicationContext<Context>()

        val legacyPerms = BluetoothPermissions(context) { Build.VERSION_CODES.R }
        assertTrue(legacyPerms.requiresLocationServiceForScan())
        assertArrayEquals(
            arrayOf(Manifest.permission.ACCESS_FINE_LOCATION),
            legacyPerms.requiredRuntimePermissions()
        )

        val modernPerms = BluetoothPermissions(context) { Build.VERSION_CODES.TIRAMISU }
        assertFalse(modernPerms.requiresLocationServiceForScan())
        assertArrayEquals(
            arrayOf(Manifest.permission.BLUETOOTH_CONNECT, Manifest.permission.BLUETOOTH_SCAN),
            modernPerms.requiredRuntimePermissions()
        )
    }

    @Test
    fun `battery monitor distinguishes unavailable from real zero percent and parses HFP AT events`() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val perms = BluetoothPermissions(context)
        val monitor = BluetoothBatteryMonitor(context, perms)

        // Unknown address must return Unavailable, never 0%
        assertTrue(monitor.getBatteryReading("00:11:22:33:44:55") is BatteryReading.Unavailable)

        // Real 0% must remain Available(0)
        monitor.recordReading("AA:BB:CC:DD:EE:FF", 0, BatterySource.BLE_GATT_BAS)
        val zeroReading = monitor.getBatteryReading("AA:BB:CC:DD:EE:FF")
        assertTrue(zeroReading is BatteryReading.Available)
        assertEquals(0, (zeroReading as BatteryReading.Available).percent)

        // Parse +IPHONEACCEV (1 pair: key=1 battery, value=6 -> 70%)
        val iphonePct = monitor.parseVendorBatteryEvent("+IPHONEACCEV", arrayOf(1, 1, 6))
        assertEquals(70, iphonePct)

        // Parse +XEVENT=BATTERY,3,5 -> 60%
        val xeventPct = monitor.parseVendorBatteryEvent("+XEVENT", arrayOf<Any>("BATTERY", 3, 5))
        assertEquals(60, xeventPct)
    }

    @Test
    fun `signal analyzer classifies valid RSSI and rejects out-of-range values`() {
        val analyzer = BluetoothSignalAnalyzer()
        val unavailable = analyzer.evaluateRssi(null)
        assertEquals(SignalQualityTier.UNAVAILABLE, unavailable.qualityTier)
        assertNull(unavailable.rssiDbm)

        val invalid = analyzer.evaluateRssi(-200)
        assertEquals(SignalQualityTier.UNAVAILABLE, invalid.qualityTier)

        val excellent = analyzer.evaluateRssi(-48)
        assertEquals(SignalQualityTier.EXCELLENT, excellent.qualityTier)

        val fair = analyzer.evaluateRssi(-78)
        assertEquals(SignalQualityTier.FAIR, fair.qualityTier)
    }

    @Test
    fun `multi device manager refuses fake multi-output simulation when unsupported`() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val perms = BluetoothPermissions(context)
        val stateMonitor = BluetoothStateMonitor(context, perms)
        val multiManager = MultiDeviceManager(stateMonitor, perms)

        val unsupportedState = MultiOutputState(
            leAudioUnicastStatus = "Unsupported by Hardware",
            leAudioBroadcastStatus = "Broadcast Not Supported",
            broadcastAssistantStatus = "Not Supported",
            simultaneousPlaybackSupported = false,
            activeLeAudioGroupDevices = emptyList(),
            selectedOutputIds = setOf(1),
            explanation = "Single A2DP route"
        )

        val res = multiManager.toggleOutputSelection(2, unsupportedState)
        assertTrue(res is ConnectionActionResult.Failure)

        val supportedState = unsupportedState.copy(simultaneousPlaybackSupported = true)
        val okRes = multiManager.toggleOutputSelection(2, supportedState)
        assertTrue(okRes is ConnectionActionResult.Success)
    }

    @Test
    fun `scanner metadata helpers detect earbud vendors cleanly`() {
        assertEquals("Sony", BluetoothScanner.detectVendorFromName("WF-1000XM5"))
        assertEquals("Apple / Beats", BluetoothScanner.detectVendorFromName("AirPods Pro"))
        assertTrue(BluetoothScanner.looksLikeEarbudsName("Galaxy Buds3 Pro"))
        assertFalse(BluetoothScanner.looksLikeEarbudsName("HP OfficeJet Printer"))
    }

    @Test
    fun `codec analyzer attaches hardware latency and RF transparency note`() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val analyzer = BluetoothCodecAnalyzer(BluetoothPermissions(context))
        val route = AudioOutputRoute(
            id = 10,
            name = "WF-1000XM5",
            typeLabel = "Bluetooth A2DP",
            address = "11:22:33:44:55:66",
            sampleRatesHz = listOf(48000, 96000),
            channelCounts = listOf(2),
            encodings = listOf("PCM 16-bit"),
            isBluetooth = true,
            isLeAudio = false,
            isActiveMediaOrComm = true
        )
        val report = analyzer.analyzeCodecs(null, route)
        assertTrue(report.activeCodecLabel.contains("96.0 kHz"))
        assertTrue(report.hardwareLimitationNote.contains("cannot be bypassed or boosted"))
    }

    @Test
    fun `bluetooth repository persists device history and telemetry events in Room`() = runBlocking {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val db = Room.inMemoryDatabaseBuilder(context, HendzfreeDatabase::class.java)
            .allowMainThreadQueries()
            .build()
        try {
            val repo = BluetoothRepository(db.dao())
            val dev = BluetoothAudioDevice(
                id = "AA:BB:CC:11:22:33",
                name = "Nothing Ear (a)",
                address = "AA:BB:CC:11:22:33",
                isConnected = true,
                isPaired = true,
                isActiveAudioRoute = true,
                deviceTypeLabel = "Bluetooth A2DP",
                rssiDbm = -58,
                batteryPercent = 85,
                sampleRatesHz = listOf(48000),
                channelCounts = listOf(2),
                supportsLeAudio = false,
                majorDeviceClass = "Audio / Earbuds",
                transportType = BluetoothTransportType.DUAL,
                vendorHint = "Nothing"
            )
            repo.recordDiscoveredOrPairedDevice(dev)
            repo.logTelemetryEvent(
                address = dev.address,
                name = dev.name,
                eventType = "CONNECTED",
                rssiDbm = -58,
                batteryPercent = 85,
                detail = "A2DP + GATT connected"
            )

            val history = repo.deviceHistory.first()
            val logs = repo.telemetryLogs.first()
            val batSamples = db.dao().observeBatterySamples().first()

            assertEquals(1, history.size)
            assertEquals("Nothing Ear (a)", history[0].name)
            assertEquals(1, logs.size)
            assertEquals("CONNECTED", logs[0].eventType)
            assertEquals(1, batSamples.size)
            assertEquals(85, batSamples[0].batteryPercent)
        } finally {
            db.close()
        }
    }

    @Test
    fun `bluetooth manager handles scan rejection cleanly when Bluetooth is off or unpermitted`() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val db = Room.inMemoryDatabaseBuilder(context, HendzfreeDatabase::class.java)
            .allowMainThreadQueries()
            .build()
        try {
            val mgr = BluetoothManager(context, db.dao())
            mgr.refreshAll()
            val started = mgr.startNearbyScan()
            assertFalse(started)
        } finally {
            db.close()
        }
    }

    @Test
    fun `stage 2 UI renders unavailable battery distinctly from 0 percent and shows single-route multi-output state`() {
        val unavailableDev = BluetoothAudioDevice(
            id = "00:11:22:33:44:55",
            name = "Pixel Buds Test",
            address = "00:11:22:33:44:55",
            isConnected = true,
            isPaired = true,
            isActiveAudioRoute = true,
            deviceTypeLabel = "Bluetooth A2DP",
            rssiDbm = null,
            batteryPercent = null,
            sampleRatesHz = listOf(48000),
            channelCounts = listOf(2),
            supportsLeAudio = false,
            majorDeviceClass = "Audio / Earbuds",
            batteryReading = BatteryReading.Unavailable
        )
        val multiState = MultiOutputState(
            leAudioUnicastStatus = "Unsupported by Hardware",
            leAudioBroadcastStatus = "Broadcast Not Supported",
            broadcastAssistantStatus = "Not Supported",
            simultaneousPlaybackSupported = false,
            activeLeAudioGroupDevices = emptyList(),
            selectedOutputIds = setOf(1),
            explanation = "Single active A2DP route on this hardware."
        )
        var pairClicked = false

        composeTestRule.setContent {
            CompositionLocalProvider(LocalHeisStrings provides EnglishStrings) {
                HendzfreeTheme(darkTheme = true, language = AppLanguage.EN) {
                    androidx.compose.foundation.layout.Column(
                        modifier = Modifier.verticalScroll(rememberScrollState())
                    ) {
                        BluetoothDeviceStage2Card(
                            device = unavailableDev,
                            onIdentify = {},
                            onDiagnose = {},
                            onPair = { pairClicked = true },
                            onConnectBleGatt = {},
                            onDisconnectBleGatt = {},
                            onProbeBattery = {},
                            onOpenDetails = {},
                            onForgetOrSettings = {}
                        )
                        AudioOutputsAndMultiDeviceCard(
                            outputs = listOf(
                                AudioOutputRoute(
                                    id = 1,
                                    name = "Pixel Buds Test",
                                    typeLabel = "Bluetooth A2DP",
                                    address = "00:11:22:33:44:55",
                                    sampleRatesHz = listOf(48000),
                                    channelCounts = listOf(2),
                                    encodings = listOf("PCM 16-bit"),
                                    isBluetooth = true,
                                    isLeAudio = false,
                                    isActiveMediaOrComm = true
                                )
                            ),
                            multiOutputState = multiState,
                            codecReport = BluetoothCodecReport(
                                activeCodecLabel = "A2DP (48.0 kHz)",
                                supportedA2dpCodecs = listOf("SBC", "AAC"),
                                routeEncodings = listOf("PCM 16-bit"),
                                leAudioLc3Capable = false,
                                hardwareLimitationNote = "Hardware HAL controls RF power and codec latency."
                            ),
                            onSelectCommRoute = {},
                            onToggleMultiOutput = {},
                            onOpenBtSettings = {}
                        )
                    }
                }
            }
        }

        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithText("Bluetooth A2DP · 00:11:22:33:44:55").performScrollTo().assertIsDisplayed()
        composeTestRule.onNodeWithText("Battery: Unsupported by OS/Device").performScrollTo().assertIsDisplayed()
        composeTestRule.onNodeWithText("SINGLE ROUTE").performScrollTo().assertIsDisplayed()
        assertFalse(pairClicked)
    }

    @Test
    fun `bluetoothDeviceInfo maps normalized metadata and L R Case battery telemetry`() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val perms = BluetoothPermissions(context)
        val monitor = BluetoothBatteryMonitor(context, perms)

        monitor.recordReading(
            address = "11:22:33:44:55:77",
            percent = 88,
            source = BatterySource.HFP_VENDOR_AT,
            leftPercent = 90,
            rightPercent = 85,
            casePercent = 60
        )
        val reading = monitor.getBatteryReading("11:22:33:44:55:77") as BatteryReading.Available
        assertTrue(reading.hasComponentLevels)

        val audioDev = BluetoothAudioDevice(
            id = "11:22:33:44:55:77",
            name = "WF-1000XM5",
            address = "11:22:33:44:55:77",
            isConnected = true,
            isPaired = true,
            isActiveAudioRoute = true,
            deviceTypeLabel = "Bluetooth A2DP",
            rssiDbm = -52,
            batteryPercent = reading.percent,
            sampleRatesHz = listOf(48000, 96000),
            channelCounts = listOf(2),
            supportsLeAudio = true,
            majorDeviceClass = "Audio / Earbuds",
            transportType = BluetoothTransportType.LE_AUDIO,
            vendorHint = "Sony",
            batteryReading = reading
        )
        val info = audioDev.toDeviceInfo()
        assertTrue(info.isBatteryAvailable)
        assertEquals(88, info.primaryBatteryPercent)
        assertEquals(90, info.leftEarbudBatteryPercent)
        assertEquals(85, info.rightEarbudBatteryPercent)
        assertEquals(60, info.chargingCaseBatteryPercent)

        composeTestRule.setContent {
            CompositionLocalProvider(LocalHeisStrings provides EnglishStrings) {
                HendzfreeTheme(darkTheme = true, language = AppLanguage.EN) {
                    BluetoothDeviceStage2Card(
                        device = audioDev,
                        onIdentify = {},
                        onDiagnose = {},
                        onPair = {},
                        onConnectBleGatt = {},
                        onDisconnectBleGatt = {},
                        onProbeBattery = {},
                        onOpenDetails = {},
                        onForgetOrSettings = {}
                    )
                }
            }
        }
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithText("Battery: 88% (L:90% R:85% C:60% · HFP Vendor AT)").assertIsDisplayed()
    }
}
