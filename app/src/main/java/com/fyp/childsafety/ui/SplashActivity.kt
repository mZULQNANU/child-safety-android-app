package com.fyp.childsafety.ui

import android.content.Intent
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.view.View
import androidx.appcompat.app.AppCompatActivity
import com.fyp.childsafety.databinding.ActivitySplashBinding
import com.fyp.childsafety.utils.SharedPrefsHelper
import com.google.firebase.Firebase
import com.google.firebase.database.DataSnapshot
import com.google.firebase.database.DatabaseError
import com.google.firebase.database.ValueEventListener
import com.google.firebase.database.database

class SplashActivity : AppCompatActivity() {

    private lateinit var binding: ActivitySplashBinding
    private val handler = Handler(Looper.getMainLooper())
    private var navigated = false

    // ── FIX: Use your exact Firebase database URL ──────────────────────────
    private val db = Firebase.database(
        "https://childsafety-app-default-rtdb.asia-southeast1.firebasedatabase.app"
    ).reference
    // ────────────────────────────────────────────────────────────────────────

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        binding = ActivitySplashBinding.inflate(layoutInflater)
        setContentView(binding.root)

        // Retry button — shown if stuck
        binding.btnRetry.setOnClickListener {
            binding.btnRetry.visibility = View.GONE
            navigated = false
            handler.postDelayed({ checkAndRoute() }, 500)
        }

        // Show retry button after 6 seconds if still stuck
        handler.postDelayed({
            if (!navigated && !isFinishing) {
                binding.btnRetry.visibility = View.VISIBLE
                updateStatus("Taking too long? Tap retry")
            }
        }, 6000)

        // Short delay then route
        handler.postDelayed({ checkAndRoute() }, 1200)
    }

    private fun checkAndRoute() {
        val role     = SharedPrefsHelper.getRole(this)
        val familyId = SharedPrefsHelper.getFamilyId(this)

        when {
            // No role → fresh install → show role selection
            role.isBlank() -> {
                updateStatus("Welcome!")
                handler.postDelayed({ goTo(RoleSelectionActivity::class.java) }, 600)
            }

            // Role saved but no familyId → setup interrupted
            familyId.isBlank() -> {
                updateStatus("Completing setup…")
                handler.postDelayed({ goToSetupForRole(role) }, 600)
            }

            // Both saved → verify with Firebase (max 4 seconds)
            else -> {
                updateStatus("Checking connection…")
                verifyWithTimeout(role, familyId)
            }
        }
    }

    private fun verifyWithTimeout(role: String, familyId: String) {
        var done = false

        // Timeout — if Firebase doesn't respond in 4 seconds
        val timeout = Runnable {
            if (!done && !isFinishing) {
                done = true
                updateStatus("Could not verify. Please reconnect.")
                clearPairingData()
                SharedPrefsHelper.setRole(this, role) // keep role
                handler.postDelayed({ goToSetupForRole(role) }, 1000)
            }
        }
        handler.postDelayed(timeout, 4000)

        // Firebase check with correct URL
        db.child("families")
            .child(familyId)
            .child("info")
            .addListenerForSingleValueEvent(object : ValueEventListener {

                override fun onDataChange(snapshot: DataSnapshot) {
                    if (done || isFinishing) return
                    done = true
                    handler.removeCallbacks(timeout)

                    if (snapshot.exists()) {
                        // ✅ Pairing verified
                        SharedPrefsHelper.setPairingComplete(this@SplashActivity, true)
                        updateStatus("Connected ✓")
                        handler.postDelayed({ goToMainForRole(role) }, 500)
                    } else {
                        // ❌ Code not in Firebase — re-pair
                        updateStatus("Not paired. Please set up again.")
                        clearPairingData()
                        SharedPrefsHelper.setRole(this@SplashActivity, role)
                        handler.postDelayed({ goToSetupForRole(role) }, 1000)
                    }
                }

                override fun onCancelled(error: DatabaseError) {
                    if (done || isFinishing) return
                    done = true
                    handler.removeCallbacks(timeout)
                    // No internet → go offline with saved data
                    updateStatus("Offline — continuing…")
                    handler.postDelayed({ goToMainForRole(role) }, 800)
                }
            })
    }

    private fun goToSetupForRole(role: String) {
        val dest = if (role == "child") ChildSetupActivity::class.java
        else ParentSetupActivity::class.java
        goTo(dest)
    }

    private fun goToMainForRole(role: String) {
        if (navigated || isFinishing) return
        navigated = true
        startActivity(Intent(this, MainActivity::class.java).apply {
            putExtra("role", role)
        })
        finish()
    }

    private fun <T> goTo(cls: Class<T>) {
        if (navigated || isFinishing) return
        navigated = true
        startActivity(Intent(this, cls))
        finish()
    }

    private fun clearPairingData() {
        SharedPrefsHelper.setFamilyId(this, "")
        SharedPrefsHelper.setPairingComplete(this, false)
    }

    private fun updateStatus(message: String) {
        runOnUiThread {
            if (!isFinishing) binding.tvStatus.text = message
        }
    }

    override fun onDestroy() {
        super.onDestroy()
        handler.removeCallbacksAndMessages(null)
    }
}
