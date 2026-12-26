package com.devsocio.devsocio

import android.app.Application
import com.devsocio.devsocio.data.AppContainer

class DevSocioApp : Application() {
    lateinit var container: AppContainer
        private set

    override fun onCreate() {
        super.onCreate()
        container = AppContainer(this)
    }
}
