package com.fyp.childsafety

import android.app.Application
import android.app.NotificationChannel
import android.app.NotificationManager
import android.os.Build
import com.google.firebase.Firebase
import com.google.firebase.database.database

class ChildSafetyApp : Application() {

    companion object {
        const val MONITORING_CHANNEL_ID = "monitoring_channel"
        const val ALERT_CHANNEL_ID      = "alert_channel"
    }

    override fun onCreate() {
        super.onCreate()

        // ── Enable offline persistence with correct URL ──
        Firebase.database(
            "https://childsafety-app-default-rtdb.asia-southeast1.firebasedatabase.app"
        ).setPersistenceEnabled(true)

        createNotificationChannels()
    }

    private fun createNotificationChannels() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val manager = getSystemService(NotificationManager::class.java)

            val monitoringChannel = NotificationChannel(
                MONITORING_CHANNEL_ID,
                "Child Safety Monitoring",
                NotificationManager.IMPORTANCE_LOW
            ).apply {
                description = "Shown while monitoring is active"
                setShowBadge(false)
            }

            val alertChannel = NotificationChannel(
                ALERT_CHANNEL_ID,
                "Safety Alerts",
                NotificationManager.IMPORTANCE_HIGH
            ).apply {
                description = "Alerts when a threat is detected"
                enableVibration(true)
            }

            manager.createNotificationChannel(monitoringChannel)
            manager.createNotificationChannel(alertChannel)
        }
    }
}