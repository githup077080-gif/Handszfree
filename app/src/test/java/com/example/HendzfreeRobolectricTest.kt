package com.example

import android.content.Context
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.unit.LayoutDirection
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.example.bluetooth.BluetoothManager
import com.example.data.local.HendzfreeDatabase
import com.example.data.local.IdentifiedDeviceEntity
import com.example.ui.i18n.AppLanguage
import com.example.ui.i18n.AppThemeMode
import com.example.ui.i18n.LocalHeisStrings
import com.example.ui.i18n.PersianStrings
import com.example.ui.i18n.rememberHeisStrings
import com.example.ui.screens.OnboardingAuthScreen
import com.example.ui.theme.HendzfreeTheme
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class HendzfreeRobolectricTest {

    @get:Rule
    val composeTestRule = createComposeRule()

    @Test
    fun `onboarding auth screen renders Google Sign-In and switches EN LTR to FA RTL`() {
        var lang by mutableStateOf(AppLanguage.EN)
        var theme by mutableStateOf(AppThemeMode.DARK)

        composeTestRule.setContent {
            val strings = rememberHeisStrings(lang)
            CompositionLocalProvider(
                LocalLayoutDirection provides lang.layoutDirection,
                LocalHeisStrings provides strings
            ) {
                HendzfreeTheme(darkTheme = theme == AppThemeMode.DARK, language = lang) {
                    OnboardingAuthScreen(
                        language = lang,
                        themeMode = theme,
                        onToggleLanguage = {
                            lang = if (lang == AppLanguage.EN) AppLanguage.FA else AppLanguage.EN
                        },
                        onToggleTheme = {
                            theme = if (theme == AppThemeMode.DARK) AppThemeMode.LIGHT else AppThemeMode.DARK
                        },
                        onAuthSuccess = {}
                    )
                }
            }
        }

        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("auth_language_toggle").assertIsDisplayed()
        composeTestRule.onNodeWithTag("auth_theme_toggle").assertIsDisplayed()
        composeTestRule.onNodeWithTag("google_sign_in_button").performScrollTo().assertIsDisplayed()

        // Switch to Persian RTL
        composeTestRule.onNodeWithTag("auth_language_toggle").performScrollTo().performClick()
        composeTestRule.waitForIdle()
        assertEquals(AppLanguage.FA, lang)
        assertEquals(LayoutDirection.Rtl, lang.layoutDirection)
        composeTestRule.onNodeWithText(PersianStrings.signInGoogle).performScrollTo().assertIsDisplayed()

        // Switch theme to Light
        composeTestRule.onNodeWithTag("auth_theme_toggle").performScrollTo().performClick()
        composeTestRule.waitForIdle()
        assertEquals(AppThemeMode.LIGHT, theme)
    }

    @Test
    fun `room database seeds presets and persists identified earbuds`() = runBlocking {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val db = Room.inMemoryDatabaseBuilder(context, HendzfreeDatabase::class.java)
            .allowMainThreadQueries()
            .build()
        try {
            val dao = db.dao()
            HendzfreeDatabase.seedDefaultPresets(dao)
            val presets = dao.observeFrequencyPresets().first()
            assertTrue(presets.size >= 4)

            val entity = IdentifiedDeviceEntity(
                id = "dev_test_xm5",
                manufacturer = "Sony",
                model = "WF-1000XM5",
                productFamily = "1000X Series",
                confidenceScore = 95,
                dataSourceStatus = "HYBRID_CATALOG_AND_AI",
                verifiedCatalogMatch = true,
                bluetoothVersion = "Bluetooth 5.3",
                codecsCsv = "LDAC, AAC, SBC",
                drivers = "8.4mm Dynamic Driver X",
                microphoneSpecs = "3 mics + bone conduction",
                officialIpRating = "IPX4",
                ipRatingVerified = true,
                countryOfManufacture = "Malaysia / China",
                estimatedPriceUsd = "$299 MSRP",
                gamingCapabilities = "LC3 / LDAC",
                authenticityScore = 90,
                authenticityVerdict = "Consistent",
                summary = "Verified flagship",
                createdAtMs = 1_700_000_000_000L
            )
            dao.upsertIdentifiedDevice(entity)
            val saved = dao.observeIdentifiedDevices().first()
            assertEquals(1, saved.size)
            assertEquals("Sony", saved[0].manufacturer)
        } finally {
            db.close()
        }
    }

    @Test
    fun `bluetooth manager safely evaluates capabilities on SDK 36`() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val db = Room.inMemoryDatabaseBuilder(context, HendzfreeDatabase::class.java)
            .allowMainThreadQueries()
            .build()
        try {
            val manager = BluetoothManager(context, db.dao())
            manager.refreshAll()
            val status = manager.capabilityStatus.value
            assertTrue(status.activeRouteName.isNotBlank())
            assertTrue(manager.requiredPermissions().isNotEmpty())
        } finally {
            db.close()
        }
    }
}
