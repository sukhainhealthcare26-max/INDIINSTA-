package com.example

import android.app.Application
import com.example.data.local.AppDatabase

class InstagramApplication : Application() {

    companion object {
        lateinit var instance: InstagramApplication
            private set

        val database: AppDatabase by lazy {
            AppDatabase.getInstance(instance)
        }
    }

    override fun onCreate() {
        super.onCreate()
        instance = this
        com.example.notification.NotificationHelper.createNotificationChannels(this)
        runCatching {
            com.example.notification.NotificationHelper.syncFcmTopicSubscriptions(this)
        }
    }
}
