package com.fyp.childsafety.utils

import android.content.Context
import android.content.SharedPreferences

object SharedPrefsHelper {

    private const val PREFS_NAME = "child_safety_prefs"
// Add these inside the SharedPrefsHelper object:

    // This flag is ONLY set to true after Firebase pairing succeeds
// Even if SharedPrefs survive uninstall, Firebase won't have the old code
    fun setPairingComplete(context: Context, complete: Boolean) =
        prefs(context).edit().putBoolean("pairing_complete", complete).apply()

    fun isPairingComplete(context: Context): Boolean =
        prefs(context).getBoolean("pairing_complete", false)
    // Save which role this device has: "child" or "parent"
    fun setRole(context: Context, role: String) =
        prefs(context).edit().putString("user_role", role).apply()

    fun getRole(context: Context): String =
        prefs(context).getString("user_role", "") ?: ""

    private fun prefs(context: Context): SharedPreferences =
        context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)

    // Parent phone number
    fun setParentPhone(context: Context, phone: String) =
        prefs(context).edit().putString("parent_phone", phone).apply()

    fun getParentPhone(context: Context): String =
        prefs(context).getString("parent_phone", "") ?: ""

    // Camera recording toggle
    fun setCameraEnabled(context: Context, enabled: Boolean) =
        prefs(context).edit().putBoolean("camera_enabled", enabled).apply()

    fun isCameraEnabled(context: Context): Boolean =
        prefs(context).getBoolean("camera_enabled", true)

    // Screen recording toggle
    fun setScreenEnabled(context: Context, enabled: Boolean) =
        prefs(context).edit().putBoolean("screen_enabled", enabled).apply()

    fun isScreenEnabled(context: Context): Boolean =
        prefs(context).getBoolean("screen_enabled", false)

    // Monitoring state
    fun setMonitoringActive(context: Context, active: Boolean) =
        prefs(context).edit().putBoolean("monitoring_active", active).apply()

    fun isMonitoringActive(context: Context): Boolean =
        prefs(context).getBoolean("monitoring_active", false)

    // Monitoring start time (for uptime calculation)
    fun setMonitoringStartTime(context: Context, time: Long) =
        prefs(context).edit().putLong("monitoring_start", time).apply()

    fun getMonitoringStartTime(context: Context): Long =
        prefs(context).getLong("monitoring_start", 0L)

    // Save the unique family code
    fun setFamilyId(context: Context, id: String) =
        prefs(context).edit().putString("family_id", id).apply()

    // Get the saved family code
    fun getFamilyId(context: Context): String =
        prefs(context).getString("family_id", "") ?: ""
}