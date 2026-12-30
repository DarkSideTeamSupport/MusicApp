package com.misuc.app.data.local

import android.content.Context
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.misuc.app.data.model.Track
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import org.json.JSONArray
import org.json.JSONObject

private val Context.settingsDataStore by preferencesDataStore(name = "misuc_settings")

data class AppSettings(
    val autoDownloadLikes: Boolean = false,
    val downloadWifiOnly: Boolean = true,
    val dislikedTracks: List<Track> = emptyList(),
)

class SettingsStore(private val context: Context) {
    private val autoDownloadKey = booleanPreferencesKey("auto_download_likes")
    private val wifiOnlyKey = booleanPreferencesKey("download_wifi_only")
    private val dislikedKey = stringPreferencesKey("disliked_tracks_json")

    val settings: Flow<AppSettings> = context.settingsDataStore.data.map { prefs ->
        AppSettings(
            autoDownloadLikes = prefs[autoDownloadKey] ?: false,
            downloadWifiOnly = prefs[wifiOnlyKey] ?: true,
            dislikedTracks = decodeTracks(prefs[dislikedKey].orEmpty()),
        )
    }

    suspend fun snapshot(): AppSettings = settings.first()

    suspend fun setAutoDownloadLikes(enabled: Boolean) {
        context.settingsDataStore.edit { prefs -> prefs[autoDownloadKey] = enabled }
    }

    suspend fun setDownloadWifiOnly(enabled: Boolean) {
        context.settingsDataStore.edit { prefs -> prefs[wifiOnlyKey] = enabled }
    }

    suspend fun setDislikedTracks(tracks: List<Track>) {
        context.settingsDataStore.edit { prefs -> prefs[dislikedKey] = encodeTracks(tracks) }
    }

    private fun encodeTracks(tracks: List<Track>): String {
        val array = JSONArray()
        tracks.forEach { track ->
            array.put(
                JSONObject()
                    .put("id", track.id)
                    .put("title", track.title)
                    .put("artistId", track.artistId)
                    .put("artistName", track.artistName)
                    .put("albumId", track.albumId)
                    .put("durationSec", track.durationSec)
                    .put("likesCount", track.likesCount)
                    .put("playsCount", track.playsCount),
            )
        }
        return array.toString()
    }

    private fun decodeTracks(raw: String): List<Track> {
        if (raw.isBlank()) return emptyList()
        return runCatching {
            val array = JSONArray(raw)
            buildList {
                for (index in 0 until array.length()) {
                    val item = array.getJSONObject(index)
                    add(
                        Track(
                            id = item.optString("id"),
                            title = item.optString("title"),
                            artistId = item.optString("artistId"),
                            artistName = item.optString("artistName"),
                            albumId = item.optString("albumId").takeIf { it.isNotBlank() && it != "null" },
                            durationSec = item.optInt("durationSec"),
                            likesCount = item.optInt("likesCount"),
                            playsCount = item.optInt("playsCount"),
                        ),
                    )
                }
            }.filter { it.id.isNotBlank() }
        }.getOrDefault(emptyList())
    }
}
