package com.versedaily.app

import android.app.Application
import com.versedaily.app.notify.NotificationHelper

class VerseDailyApp : Application() {
    lateinit var container: AppContainer
        private set

    override fun onCreate() {
        super.onCreate()
        container = AppContainer(this)
        NotificationHelper.createChannel(this)
    }
}
