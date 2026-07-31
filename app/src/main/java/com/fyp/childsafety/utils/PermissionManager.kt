package com.fyp.childsafety.utils

import android.Manifest
import android.app.Activity
import android.content.pm.PackageManager
import android.os.Build
import androidx.core.app.ActivityCompat
import androidx.core.content.ContextCompat

class PermissionManager(private val activity: Activity) {

    companion object {
        const val REQUEST_CODE = 1001
    }

    // List of all permissions the app needs
    private val requiredPermissions: Array<String> get() {
        val permissions = mutableListOf(
            Manifest.permission.RECORD_AUDIO,
            Manifest.permission.CAMERA,
            Manifest.permission.SEND_SMS
        )
        // POST_NOTIFICATIONS only needed on Android 13+
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            permissions.add(Manifest.permission.POST_NOTIFICATIONS)
        }
        return permissions.toTypedArray()
    }

    // Check if a single permission is granted
    fun isGranted(permission: String): Boolean {
        return ContextCompat.checkSelfPermission(
            activity, permission
        ) == PackageManager.PERMISSION_GRANTED
    }

    // Check if ALL required permissions are granted
    fun allGranted(): Boolean {
        return requiredPermissions.all { isGranted(it) }
    }

    // Request any missing permissions
    fun requestAll() {
        val missing = requiredPermissions.filter { !isGranted(it) }
        if (missing.isNotEmpty()) {
            ActivityCompat.requestPermissions(
                activity,
                missing.toTypedArray(),
                REQUEST_CODE
            )
        }
    }

    // Call this from onRequestPermissionsResult in your Activity
    fun handleResult(
        requestCode: Int,
        permissions: Array<out String>,
        grantResults: IntArray,
        onAllGranted: () -> Unit,
        onDenied: (List<String>) -> Unit
    ) {
        if (requestCode == REQUEST_CODE) {
            val denied = permissions.filterIndexed { i, _ ->
                grantResults[i] != PackageManager.PERMISSION_GRANTED
            }
            if (denied.isEmpty()) onAllGranted() else onDenied(denied)
        }
    }
}