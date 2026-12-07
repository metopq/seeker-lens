package com.seekerlens.app

import android.app.Application
import com.seekerlens.app.alerts.AlertNotificationHelper
import dagger.hilt.android.HiltAndroidApp

@HiltAndroidApp
class SeekerLensApp : Application() {
    override fun onCreate() {
        super.onCreate()
        AlertNotificationHelper.ensureNotificationChannel(this)
    }
}
