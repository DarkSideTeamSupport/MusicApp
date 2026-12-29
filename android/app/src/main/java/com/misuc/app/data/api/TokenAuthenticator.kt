package com.misuc.app.data.api

import com.google.gson.Gson
import com.misuc.app.BuildConfig
import com.misuc.app.data.local.SessionStore
import kotlinx.coroutines.runBlocking
import okhttp3.Authenticator
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import okhttp3.Response
import okhttp3.Route
import java.io.IOException
import java.util.concurrent.TimeUnit

/**
 * Обновляет истёкший access-токен через POST /auth/refresh и повторяет запрос.
 * Без этого любой авторизованный вызов (внешний поиск, скачивание, лайки)
 * падал с 401 через 15 минут после входа.
 */
class TokenAuthenticator(
    private val sessionStore: SessionStore,
) : Authenticator {
    private val gson = Gson()
    private val refreshClient = OkHttpClient.Builder()
        .connectTimeout(8, TimeUnit.SECONDS)
        .readTimeout(20, TimeUnit.SECONDS)
        .build()
    private val lock = Any()

    override fun authenticate(route: Route?, response: Response): Request? {
        if (attempts(response) > MAX_ATTEMPTS) return null
        val header = response.request.header("Authorization") ?: return null
        val failedToken = header.removePrefix("Bearer ").trim()

        val fresh = synchronized(lock) {
            val current = runBlocking { sessionStore.accessToken() }
            if (!current.isNullOrBlank() && current != failedToken) {
                current
            } else {
                refreshTokens()
            }
        }
        val token = fresh ?: return null
        return response.request.newBuilder()
            .header("Authorization", "Bearer $token")
            .build()
    }

    private fun refreshTokens(): String? {
        val refresh = runBlocking { sessionStore.refreshToken() }
        if (refresh.isNullOrBlank()) return null
        val payload = gson.toJson(mapOf("refresh_token" to refresh))
            .toRequestBody(JSON_MEDIA_TYPE)
        val request = Request.Builder()
            .url(BuildConfig.API_BASE_URL.trimEnd('/') + "/auth/refresh")
            .post(payload)
            .build()
        return try {
            refreshClient.newCall(request).execute().use { result ->
                if (result.code == 401 || result.code == 403) {
                    runBlocking { sessionStore.clear() }
                    return null
                }
                if (!result.isSuccessful) return null
                val body = result.body?.string().orEmpty()
                val pair = runCatching { gson.fromJson(body, TokenPairDto::class.java) }.getOrNull()
                    ?: return null
                runBlocking { sessionStore.saveTokens(pair.accessToken, pair.refreshToken) }
                pair.accessToken
            }
        } catch (error: IOException) {
            null
        }
    }

    private fun attempts(response: Response): Int {
        var count = 1
        var prior = response.priorResponse
        while (prior != null) {
            count += 1
            prior = prior.priorResponse
        }
        return count
    }

    private companion object {
        const val MAX_ATTEMPTS = 2
        val JSON_MEDIA_TYPE = "application/json; charset=utf-8".toMediaType()
    }
}
