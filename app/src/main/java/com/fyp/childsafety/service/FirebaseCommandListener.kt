package com.fyp.childsafety.service

import android.content.Context
import android.content.Intent
import com.fyp.childsafety.utils.FirebaseConfig
import com.fyp.childsafety.utils.FirebaseHelper
import com.google.firebase.Firebase
import com.google.firebase.database.DataSnapshot
import com.google.firebase.database.DatabaseError
import com.google.firebase.database.ValueEventListener
import com.google.firebase.database.database

class FirebaseCommandListener(private val context: Context) {

    companion object {
        const val COMMANDS_PATH      = "commands"
        const val START_KEY          = "startStream"
        const val STOP_KEY           = "stopStream"
        const val START_SCREEN_KEY   = "startScreen"   // NEW
        const val STOP_SCREEN_KEY    = "stopScreen"    // NEW
    }

    private val db = FirebaseConfig.db

    fun startListening() {
        db.child(COMMANDS_PATH).addValueEventListener(object : ValueEventListener {

            override fun onDataChange(snapshot: DataSnapshot) {
                val shouldStart       = snapshot.child(START_KEY).getValue(Boolean::class.java)       ?: false
                val shouldStop        = snapshot.child(STOP_KEY).getValue(Boolean::class.java)        ?: false
                val shouldStartScreen = snapshot.child(START_SCREEN_KEY).getValue(Boolean::class.java) ?: false
                val shouldStopScreen  = snapshot.child(STOP_SCREEN_KEY).getValue(Boolean::class.java)  ?: false

                when {
                    shouldStart -> {
                        startLiveStream()
                        resetCommand(START_KEY)
                    }
                    shouldStop -> {
                        stopLiveStream()
                        resetCommand(STOP_KEY)
                    }
                    shouldStartScreen -> {
                        // Launch the permission dialog on child's phone
                        startScreenStream()
                        resetCommand(START_SCREEN_KEY)
                    }
                    shouldStopScreen -> {
                        stopScreenStream()
                        resetCommand(STOP_SCREEN_KEY)
                    }
                }
            }

            override fun onCancelled(error: DatabaseError) {}
        })
    }

    private fun startLiveStream() {
        val intent = Intent(context, LiveStreamService::class.java).apply {
            action = LiveStreamService.ACTION_START
        }
        context.startForegroundService(intent)
    }

    private fun stopLiveStream() {
        context.stopService(Intent(context, LiveStreamService::class.java))
    }

    private fun startScreenStream() {
        // Launch the transparent activity that shows the permission dialog
        val intent = Intent(context, com.fyp.childsafety.ui.ScreenCapturePermissionActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_NEW_TASK
        }
        context.startActivity(intent)
    }

    private fun stopScreenStream() {
        val intent = Intent(context, ScreenStreamService::class.java).apply {
            action = ScreenStreamService.ACTION_STOP
        }
        context.stopService(intent)
    }

    private fun resetCommand(key: String) {
        db.child(COMMANDS_PATH).child(key).setValue(false)
    }
}
