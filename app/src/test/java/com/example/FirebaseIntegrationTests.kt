package com.example

import android.content.Context
import android.content.Intent
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.example.ai.configureAppCheck
import com.example.audio.MicrophoneLabEngine
import com.example.audio.PrecisionAudioEngine
import com.example.auth.resolveWebClientId
import com.example.bluetooth.BluetoothManager
import com.example.data.cloud.FirebaseRuntime
import com.example.data.cloud.OperationType
import com.example.data.cloud.classifyFirestoreUserMessage
import com.example.data.cloud.handleFirestoreError
import com.example.data.local.HendzfreeDatabase
import com.example.data.local.PendingSyncOpEntity
import com.example.data.prefs.UserPreferencesRepository
import com.example.heis.HeisAiEngine
import com.example.ui.HendzfreeViewModel
import com.example.ui.i18n.AppLanguage
import com.example.ui.i18n.AppThemeMode
import com.example.ui.i18n.EnglishStrings
import com.example.ui.i18n.LocalHeisStrings
import com.example.ui.screens.OnboardingAuthScreen
import com.example.ui.theme.HendzfreeTheme
import com.google.firebase.FirebaseApp
import com.google.firebase.firestore.FirebaseFirestoreException
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.json.JSONObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.io.IOException

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class FirebaseIntegrationTests {

    @get:Rule
    val composeTestRule = createComposeRule()

    @Test
    fun `firebase runtime and app check fail safe when FirebaseApp is unavailable`() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        // Ensure calls never throw uncaught exceptions regardless of Robolectric FirebaseApp state
        val dbId = FirebaseRuntime.resolveFirestoreDatabaseId(context)
        assertEquals("ai-studio-android-hendzfre-c8f5ef83-1eca-40dd-a66d-ab20a355a16a", dbId)

        configureAppCheck(context, Intent())
        // Clean up any auto-initialized test apps safely or assert getAuthOrNull doesn't crash
        FirebaseRuntime.getAuthOrNull(context)
        FirebaseRuntime.getFirestoreOrNull(context)
        resolveWebClientId(context)
    }

    @Test
    fun `firestore error handler logs valid json even without initialized FirebaseApp and classifies errors`() {
        val err = FirebaseFirestoreException(
            "PERMISSION_DENIED: Missing or insufficient permissions.",
            FirebaseFirestoreException.Code.PERMISSION_DENIED
        )
        val jsonStr = handleFirestoreError(err, OperationType.WRITE, "users/u1/identified_devices/d1")
        val parsed = JSONObject(jsonStr)
        assertEquals("write", parsed.getString("operationType"))
        assertEquals("users/u1/identified_devices/d1", parsed.getString("path"))
        assertTrue(parsed.has("authInfo"))
        assertTrue(parsed.getString("error").contains("PERMISSION_DENIED"))

        val permMsg = classifyFirestoreUserMessage(err)
        assertTrue(permMsg.contains("permission", ignoreCase = true))

        val offlineErr = FirebaseFirestoreException(
            "Unavailable",
            FirebaseFirestoreException.Code.UNAVAILABLE
        )
        assertTrue(classifyFirestoreUserMessage(offlineErr).contains("Offline", ignoreCase = true))

        val quotaErr = FirebaseFirestoreException(
            "Quota exceeded for quota metric 'Free daily read units'",
            FirebaseFirestoreException.Code.RESOURCE_EXHAUSTED
        )
        assertTrue(classifyFirestoreUserMessage(quotaErr).contains("quota", ignoreCase = true))
    }

    @Test
    fun `heis ai engine parses fenced json safely and classifies network quota app check errors`() {
        val fenced = """
            ```json
            {"manufacturer":"Sony","model":"WF-1000XM5"}
            ```
        """.trimIndent()
        val obj = HeisAiEngine.parseJsonObjectSafe(fenced)
        assertEquals("Sony", obj.getString("manufacturer"))
        assertEquals("WF-1000XM5", obj.getString("model"))

        val uninitMsg = HeisAiEngine.mapAiExceptionMessage(
            IllegalStateException("Default FirebaseApp is not initialized in this process")
        )
        assertTrue(uninitMsg.contains("Firebase", ignoreCase = true))

        val networkMsg = HeisAiEngine.mapAiExceptionMessage(IOException("Unable to resolve host"))
        assertTrue(networkMsg.contains("Network", ignoreCase = true))
    }

    @Test
    fun `pending sync outbox and viewmodel local room operations work without cloud repo`() = runBlocking {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val db = Room.inMemoryDatabaseBuilder(context, HendzfreeDatabase::class.java)
            .allowMainThreadQueries()
            .build()
        try {
            val dao = db.dao()
            HendzfreeDatabase.seedDefaultPresets(dao)

            dao.upsertPendingSyncOp(
                PendingSyncOpEntity(
                    userId = "u_local",
                    collection = "frequency_presets",
                    docId = "pre_1",
                    operation = "UPSERT",
                    createdAtMs = 1000L
                )
            )
            val ops = dao.getPendingSyncOps("u_local")
            assertEquals(1, ops.size)
            dao.deletePendingSyncOp("u_local", "frequency_presets", "pre_1")
            assertTrue(dao.getPendingSyncOps("u_local").isEmpty())

            val vm = HendzfreeViewModel(
                currentUserId = "local_device_user",
                dao = dao,
                cloudRepo = null,
                bluetoothManager = BluetoothManager(context, dao),
                audioEngine = PrecisionAudioEngine(),
                micLabEngine = MicrophoneLabEngine(context),
                prefsRepo = UserPreferencesRepository(context)
            )
            vm.saveCurrentStudioPreset("Local Studio Curve")
            // Allow IO coroutine to persist
            val presets = dao.observeFrequencyPresets().first { list ->
                list.any { it.name == "Local Studio Curve" }
            }
            assertTrue(presets.any { it.name == "Local Studio Curve" && !it.builtIn })
            assertNotNull(FirebaseApp.getApps(context))
        } finally {
            db.close()
        }
    }

    @Test
    fun `onboarding auth screen shows local fallback only when firebase is unavailable`() {
        var continuedLocally = false
        composeTestRule.setContent {
            CompositionLocalProvider(LocalHeisStrings provides EnglishStrings) {
                HendzfreeTheme(darkTheme = true, language = AppLanguage.EN) {
                    OnboardingAuthScreen(
                        language = AppLanguage.EN,
                        themeMode = AppThemeMode.DARK,
                        onToggleLanguage = {},
                        onToggleTheme = {},
                        onAuthSuccess = {},
                        firebaseAvailable = false,
                        onContinueLocalOnly = { continuedLocally = true }
                    )
                }
            }
        }
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("firebase_unavailable_banner").performScrollTo().assertIsDisplayed()
        composeTestRule.onNodeWithTag("continue_local_mode_button").performScrollTo().performClick()
        assertTrue(continuedLocally)
    }

    @Test
    fun `onboarding auth screen hides local fallback when firebase is configured`() {
        composeTestRule.setContent {
            CompositionLocalProvider(LocalHeisStrings provides EnglishStrings) {
                HendzfreeTheme(darkTheme = true, language = AppLanguage.EN) {
                    OnboardingAuthScreen(
                        language = AppLanguage.EN,
                        themeMode = AppThemeMode.DARK,
                        onToggleLanguage = {},
                        onToggleTheme = {},
                        onAuthSuccess = {},
                        firebaseAvailable = true,
                        onContinueLocalOnly = null
                    )
                }
            }
        }
        composeTestRule.waitForIdle()
        val nodes = composeTestRule.onAllNodes(
            androidx.compose.ui.test.hasTestTag("continue_local_mode_button")
        ).fetchSemanticsNodes()
        assertFalse(nodes.isNotEmpty())
    }
}
