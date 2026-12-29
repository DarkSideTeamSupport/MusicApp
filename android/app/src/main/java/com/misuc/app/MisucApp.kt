package com.misuc.app

import android.app.Application
import com.misuc.app.di.AppContainer

class MisucApp : Application() {
    lateinit var container: AppContainer
        private set

    override fun onCreate() {
        super.onCreate()
        container = AppContainer(this)
    }
}
