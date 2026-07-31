package com.fyp.childsafety.utils

import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.telephony.SmsManager
import androidx.core.app.NotificationCompat
import com.fyp.childsafety.ChildSafetyApp
import com.fyp.childsafety.R
import com.fyp.childsafety.ui.MainActivity
import java.text.SimpleDateFormat
import java.util.*

object AlertHelper {

    // Show an in-app alert notification
    fun showAlertNotification(context: Context, riskLevel: String, triggerType: String) {
        val intent = Intent(context, MainActivity::class.java)
        val pendingIntent = PendingIntent.getActivity(
            context, 0, intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val (title, message, color) = when (riskLevel) {
            "HIGH" -> Triple(
                "⚠️ HIGH RISK DETECTED",
                "Threat: $triggerType — Tap to view",
                android.graphics.Color.parseColor("#C62828")
            )
            "MEDIUM" -> Triple(
                "⚡ Medium Risk Detected",
                "Possible $triggerType detected",
                android.graphics.Color.parseColor("#F57F17")
            )
            else -> Triple(
                "ℹ️ Safety Event",
                "Monitoring event recorded",
                android.graphics.Color.parseColor("#1565C0")
            )
        }

        val notification = NotificationCompat.Builder(context, ChildSafetyApp.ALERT_CHANNEL_ID)
            .setSmallIcon(android.R.drawable.ic_dialog_alert)
            .setContentTitle(title)
            .setContentText(message)
            .setColor(color)
            .setPriority(NotificationCompat.PRIORITY_HIGH)
            .setAutoCancel(true)
            .setContentIntent(pendingIntent)
            .build()

        val manager = context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
        manager.notify(System.currentTimeMillis().toInt(), notification)
    }

    // Send SMS to parent
    fun sendSmsAlert(context: Context, riskLevel: String, triggerType: String) {
        val phone = SharedPrefsHelper.getParentPhone(context)
        if (phone.isBlank()) return

        val time = SimpleDateFormat("dd MMM, hh:mm a", Locale.getDefault()).format(Date())
        val message = "CHILD SAFETY ALERT\nRisk: $riskLevel\nTrigger: $triggerType\nTime: $time\nCheck the app."

        try {
            val smsManager = SmsManager.getDefault()
            smsManager.sendTextMessage(phone, null, message, null, null)
        } catch (e: Exception) {
            e.printStackTrace()
        }
    }
}