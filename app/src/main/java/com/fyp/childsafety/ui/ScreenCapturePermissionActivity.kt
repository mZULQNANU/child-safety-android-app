package com.fyp.childsafety.ui

import android.app.Activity
import android.content.Intent
import android.media.projection.MediaProjectionManager
import android.os.Bundle
import com.fyp.childsafety.service.ScreenStreamService

class ScreenCapturePermissionActivity : Activity() {

    companion object {
        private const val REQUEST_CODE = 200
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        // Show the system "Start recording?" dialog
        val projectionManager = getSystemService(MediaProjectionManager::class.java)
        startActivityForResult(
            projectionManager.createScreenCaptureIntent(),
            REQUEST_CODE
        )
    }

    override fun onActivityResult(requestCode: Int, resultCode: Int, data: Intent?) {
        super.onActivityResult(requestCode, resultCode, data)

        if (requestCode == REQUEST_CODE && resultCode == RESULT_OK && data != null) {
            // Permission granted — start the screen stream service
            val intent = Intent(this, ScreenStreamService::class.java).apply {
                action = ScreenStreamService.ACTION_START
                putExtra(ScreenStreamService.EXTRA_RESULT_CODE, resultCode)
                putExtra(ScreenStreamService.EXTRA_DATA, data)
            }
            startForegroundService(intent)
        }
        // Close this activity — it was only here to get the permission
        finish()
    }
}