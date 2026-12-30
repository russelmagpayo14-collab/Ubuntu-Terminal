package com.local.ubuntu

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.Service
import android.content.Intent

class KeepAliveService : Service() {
    override fun onCreate() {
        super.onCreate()
        getSystemService(NotificationManager::class.java).createNotificationChannel(
            NotificationChannel("term", "Terminal", NotificationManager.IMPORTANCE_LOW),
        )
        val notification = Notification.Builder(this, "term")
            .setSmallIcon(android.R.drawable.stat_notify_sync_noanim)
            .setContentTitle("Ubuntu Terminal is running")
            .build()
        startForeground(1, notification)
    }

    override fun onBind(intent: Intent?) = null
}
