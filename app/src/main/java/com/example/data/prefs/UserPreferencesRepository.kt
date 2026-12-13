package com.example.data.prefs

import android.content.Context
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.example.ui.i18n.AppLanguage
import com.example.ui.i18n.AppThemeMode
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

private val Context.dataStore by preferencesDataStore(name = "hendzfree_prefs")

data class UserSettings(
    val language: AppLanguage = AppLanguage.EN,
    val themeMode: AppThemeMode = AppThemeMode.DARK,
    val volumeSafetyLock: Boolean = true
)

class UserPreferencesRepository(private val context: Context) {
    private val appContext = context.applicationContext

    private object Keys {
        val LANGUAGE = stringPreferencesKey("language")
        val THEME_MODE = stringPreferencesKey("theme_mode")
        val VOLUME_SAFETY_LOCK = booleanPreferencesKey("volume_safety_lock")
    }

    val settings: Flow<UserSettings> = appContext.dataStore.data.map { prefs ->
        val lang = AppLanguage.entries.firstOrNull { it.code == prefs[Keys.LANGUAGE] } ?: AppLanguage.EN
        val theme = AppThemeMode.entries.firstOrNull { it.code == prefs[Keys.THEME_MODE] } ?: AppThemeMode.DARK
        val safetyLock = prefs[Keys.VOLUME_SAFETY_LOCK] ?: true
        UserSettings(
            language = lang,
            themeMode = theme,
            volumeSafetyLock = safetyLock
        )
    }

    suspend fun setLanguage(language: AppLanguage) {
        appContext.dataStore.edit { it[Keys.LANGUAGE] = language.code }
    }

    suspend fun setThemeMode(mode: AppThemeMode) {
        appContext.dataStore.edit { it[Keys.THEME_MODE] = mode.code }
    }

    suspend fun setVolumeSafetyLock(enabled: Boolean) {
        appContext.dataStore.edit { it[Keys.VOLUME_SAFETY_LOCK] = enabled }
    }
}
