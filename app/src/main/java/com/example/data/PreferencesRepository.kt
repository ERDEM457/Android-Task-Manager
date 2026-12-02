package com.example.data

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.longPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.example.model.ThemePreference
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

private val Context.dataStore: DataStore<Preferences> by preferencesDataStore(name = "task_monitor_prefs")

data class UserPreferences(
    val samplingIntervalMs: Long = 1000L,
    val showSystemApps: Boolean = false,
    val themePreference: ThemePreference = ThemePreference.DARK,
)

class PreferencesRepository(private val context: Context) {

    private object Keys {
        val SAMPLING_INTERVAL_MS = longPreferencesKey("sampling_interval_ms")
        val SHOW_SYSTEM_APPS = booleanPreferencesKey("show_system_apps")
        val THEME_PREFERENCE = stringPreferencesKey("theme_preference")
    }

    val preferencesFlow: Flow<UserPreferences> = context.dataStore.data.map { prefs ->
        val interval = prefs[Keys.SAMPLING_INTERVAL_MS] ?: 1000L
        val showSystem = prefs[Keys.SHOW_SYSTEM_APPS] ?: false
        val themeName = prefs[Keys.THEME_PREFERENCE] ?: ThemePreference.DARK.name
        val theme = runCatching { ThemePreference.valueOf(themeName) }.getOrDefault(ThemePreference.DARK)
        UserPreferences(
            samplingIntervalMs = interval.coerceIn(500L, 5000L),
            showSystemApps = showSystem,
            themePreference = theme,
        )
    }

    suspend fun setSamplingIntervalMs(intervalMs: Long) {
        context.dataStore.edit { prefs ->
            prefs[Keys.SAMPLING_INTERVAL_MS] = intervalMs
        }
    }

    suspend fun setShowSystemApps(show: Boolean) {
        context.dataStore.edit { prefs ->
            prefs[Keys.SHOW_SYSTEM_APPS] = show
        }
    }

    suspend fun setThemePreference(theme: ThemePreference) {
        context.dataStore.edit { prefs ->
            prefs[Keys.THEME_PREFERENCE] = theme.name
        }
    }
}
