package com.misuc.app.data.local

import android.content.Context
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map

private val Context.settingsDataStore by preferencesDataStore(name = "misuc_settings")

data class AppSettings(
    val autoDownloadLikes: Boolean = false,
    val downloadWifiOnly: Boolean = true,
)

class SettingsStore(private val context: Context) {
    private val autoDownloadKey = booleanPreferencesKey("auto_download_likes")
    private val wifiOnlyKey = booleanPreferencesKey("download_wifi_only")

    val settings: Flow<AppSettings> = context.settingsDataStore.data.map { prefs ->
        AppSettings(
            autoDownloadLikes = prefs[autoDownloadKey] ?: false,
            downloadWifiOnly = prefs[wifiOnlyKey] ?: true,
        )
    }

    suspend fun snapshot(): AppSettings = settings.first()

    suspend fun setAutoDownloadLikes(enabled: Boolean) {
        context.settingsDataStore.edit { prefs -> prefs[autoDownloadKey] = enabled }
    }

    suspend fun setDownloadWifiOnly(enabled: Boolean) {
        context.settingsDataStore.edit { prefs -> prefs[wifiOnlyKey] = enabled }
    }
}
