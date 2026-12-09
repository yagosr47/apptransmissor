package com.apptransmissor.app

import android.app.Application

class AppTransmissorApplication : Application() {

    override fun onCreate() {
        super.onCreate()
        ServiceLocator.initialize(this)
    }

    override fun onTerminate() {
        ServiceLocator.shutdown()
        super.onTerminate()
    }
}
