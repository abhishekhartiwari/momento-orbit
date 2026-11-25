package com.example.data.preferences

import android.content.Context
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.longPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

private val Context.dataStore by preferencesDataStore(name = "momento_orbit_prefs")

enum class ThemeMode(val label: String) {
    DARK("Dark Celestial"),
    LIGHT("Warm Daylight"),
    SYSTEM("System Default")
}

data class UserPreferencesState(
    val themeMode: ThemeMode = ThemeMode.DARK,
    val whatsappAutoRemind: Boolean = true,
    val pushNotificationsEnabled: Boolean = true,
    val defaultReminderHour: String = "09:00",
    val lastCloudSyncEpochMs: Long = 0L,
    val lastGoogleCalendarSyncEpochMs: Long = 0L
)

class ThemePreferences(private val context: Context) {

    private object Keys {
        val THEME_MODE = stringPreferencesKey("theme_mode")
        val WHATSAPP_AUTO_REMIND = booleanPreferencesKey("whatsapp_auto_remind")
        val PUSH_ENABLED = booleanPreferencesKey("push_notifications_enabled")
        val DEFAULT_REMINDER_HOUR = stringPreferencesKey("default_reminder_hour")
        val LAST_CLOUD_SYNC = longPreferencesKey("last_cloud_sync_epoch_ms")
        val LAST_GCAL_SYNC = longPreferencesKey("last_gcal_sync_epoch_ms")
    }

    val preferencesFlow: Flow<UserPreferencesState> = context.dataStore.data.map { prefs ->
        val modeStr = prefs[Keys.THEME_MODE] ?: ThemeMode.DARK.name
        val themeMode = ThemeMode.entries.firstOrNull { it.name == modeStr } ?: ThemeMode.DARK
        UserPreferencesState(
            themeMode = themeMode,
            whatsappAutoRemind = prefs[Keys.WHATSAPP_AUTO_REMIND] ?: true,
            pushNotificationsEnabled = prefs[Keys.PUSH_ENABLED] ?: true,
            defaultReminderHour = prefs[Keys.DEFAULT_REMINDER_HOUR] ?: "09:00",
            lastCloudSyncEpochMs = prefs[Keys.LAST_CLOUD_SYNC] ?: 0L,
            lastGoogleCalendarSyncEpochMs = prefs[Keys.LAST_GCAL_SYNC] ?: 0L
        )
    }

    suspend fun setThemeMode(mode: ThemeMode) {
        context.dataStore.edit { it[Keys.THEME_MODE] = mode.name }
    }

    suspend fun setWhatsappAutoRemind(enabled: Boolean) {
        context.dataStore.edit { it[Keys.WHATSAPP_AUTO_REMIND] = enabled }
    }

    suspend fun setPushNotificationsEnabled(enabled: Boolean) {
        context.dataStore.edit { it[Keys.PUSH_ENABLED] = enabled }
    }

    suspend fun recordCloudSyncTimestamp(epochMs: Long = System.currentTimeMillis()) {
        context.dataStore.edit { it[Keys.LAST_CLOUD_SYNC] = epochMs }
    }

    suspend fun recordGoogleCalendarSyncTimestamp(epochMs: Long = System.currentTimeMillis()) {
        context.dataStore.edit { it[Keys.LAST_GCAL_SYNC] = epochMs }
    }
}
