package com.misuc.app.di

import android.content.Context
import com.misuc.app.BuildConfig
import com.misuc.app.data.api.AuthInterceptor
import com.misuc.app.data.api.MisucApi
import com.misuc.app.data.api.TokenAuthenticator
import com.misuc.app.data.local.OfflineStore
import com.misuc.app.data.local.SessionStore
import com.misuc.app.data.local.SettingsStore
import com.misuc.app.data.repo.MusicRepository
import com.misuc.app.player.PlayerController
import okhttp3.OkHttpClient
import okhttp3.logging.HttpLoggingInterceptor
import retrofit2.Retrofit
import retrofit2.converter.gson.GsonConverterFactory
import java.util.concurrent.TimeUnit

class AppContainer(context: Context) {
    val sessionStore = SessionStore(context.applicationContext)
    val settingsStore = SettingsStore(context.applicationContext)
    val offlineStore = OfflineStore(context.applicationContext)
    val player = PlayerController(context.applicationContext)

    private val client = OkHttpClient.Builder()
        .connectTimeout(8, TimeUnit.SECONDS)
        .readTimeout(15, TimeUnit.SECONDS)
        .followRedirects(true)
        .addInterceptor(AuthInterceptor(sessionStore))
        .authenticator(TokenAuthenticator(sessionStore))
        .addInterceptor(
            HttpLoggingInterceptor().apply { level = HttpLoggingInterceptor.Level.BASIC },
        )
        .build()

    private val uploadClient = OkHttpClient.Builder()
        .connectTimeout(20, TimeUnit.SECONDS)
        .writeTimeout(120, TimeUnit.SECONDS)
        .readTimeout(60, TimeUnit.SECONDS)
        .build()

    private val downloadClient = OkHttpClient.Builder()
        .connectTimeout(20, TimeUnit.SECONDS)
        .readTimeout(120, TimeUnit.SECONDS)
        .followRedirects(true)
        .build()

    private val api = Retrofit.Builder()
        .baseUrl(BuildConfig.API_BASE_URL)
        .client(client)
        .addConverterFactory(GsonConverterFactory.create())
        .build()
        .create(MisucApi::class.java)

    val repository = MusicRepository(
        api = api,
        sessionStore = sessionStore,
        resolver = context.applicationContext.contentResolver,
        uploadClient = uploadClient,
        downloadClient = downloadClient,
        settingsStore = settingsStore,
        offlineStore = offlineStore,
    )
}
