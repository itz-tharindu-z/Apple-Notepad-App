package com.example.data.preferences

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

private val Context.dataStore: DataStore<Preferences> by preferencesDataStore(name = "notepad_settings")

enum class ThemeMode {
    SYSTEM,
    LIGHT,
    DARK
}

data class AppSettings(
    val themeMode: ThemeMode = ThemeMode.SYSTEM,
    val requireBiometricForLocked: Boolean = true,
    val autoLockOnBackground: Boolean = true
)

class SettingsDataStore(private val context: Context) {
    private object Keys {
        val THEME_MODE = stringPreferencesKey("theme_mode")
        val REQUIRE_BIOMETRIC = booleanPreferencesKey("require_biometric_for_locked")
        val AUTO_LOCK_BACKGROUND = booleanPreferencesKey("auto_lock_on_background")
    }

    val settingsFlow: Flow<AppSettings> = context.dataStore.data.map { prefs ->
        val themeStr = prefs[Keys.THEME_MODE] ?: ThemeMode.SYSTEM.name
        val theme = runCatching { ThemeMode.valueOf(themeStr) }.getOrDefault(ThemeMode.SYSTEM)
        AppSettings(
            themeMode = theme,
            requireBiometricForLocked = prefs[Keys.REQUIRE_BIOMETRIC] ?: true,
            autoLockOnBackground = prefs[Keys.AUTO_LOCK_BACKGROUND] ?: true
        )
    }

    suspend fun setThemeMode(mode: ThemeMode) {
        context.dataStore.edit { prefs ->
            prefs[Keys.THEME_MODE] = mode.name
        }
    }

    suspend fun setRequireBiometricForLocked(required: Boolean) {
        context.dataStore.edit { prefs ->
            prefs[Keys.REQUIRE_BIOMETRIC] = required
        }
    }

    suspend fun setAutoLockOnBackground(enabled: Boolean) {
        context.dataStore.edit { prefs ->
            prefs[Keys.AUTO_LOCK_BACKGROUND] = enabled
        }
    }
}
