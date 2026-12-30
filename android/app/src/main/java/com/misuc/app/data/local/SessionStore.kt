package com.misuc.app.data.local

import android.content.Context
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map

private val Context.sessionDataStore by preferencesDataStore(name = "misuc_session")

class SessionStore(private val context: Context) {
    private val accessKey = stringPreferencesKey("access_token")
    private val refreshKey = stringPreferencesKey("refresh_token")
    private val nameKey = stringPreferencesKey("display_name")
    private val emailKey = stringPreferencesKey("email")

    val displayName: Flow<String?> = context.sessionDataStore.data.map { it[nameKey] }

    suspend fun accessToken(): String? = context.sessionDataStore.data.first()[accessKey]

    suspend fun currentEmail(): String? = context.sessionDataStore.data.first()[emailKey]

    suspend fun refreshToken(): String? = context.sessionDataStore.data.first()[refreshKey]

    suspend fun saveTokens(access: String, refresh: String) {
        context.sessionDataStore.edit { prefs ->
            prefs[accessKey] = access
            prefs[refreshKey] = refresh
        }
    }

    suspend fun saveProfile(email: String, displayName: String) {
        context.sessionDataStore.edit { prefs ->
            prefs[emailKey] = email
            prefs[nameKey] = displayName
        }
    }

    suspend fun clear() {
        context.sessionDataStore.edit { it.clear() }
    }
}
