package com.fyp.childsafety.ui

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.os.Bundle
import android.widget.Toast
import androidx.appcompat.app.AppCompatActivity
import com.fyp.childsafety.databinding.ActivityChildSetupBinding
import com.fyp.childsafety.utils.FirebaseConfig
import com.fyp.childsafety.utils.SharedPrefsHelper
import com.google.firebase.Firebase
import com.google.firebase.database.database

class ChildSetupActivity : AppCompatActivity() {

    private lateinit var binding: ActivityChildSetupBinding
    private lateinit var familyCode: String

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        binding = ActivityChildSetupBinding.inflate(layoutInflater)
        setContentView(binding.root)

        // Get existing code OR generate new one — INSTANT, no network
        familyCode = getOrCreateCode()

        // Show immediately
        binding.tvFamilyCode.text = familyCode

        // Register with Firebase in background (doesn't block UI)
        registerWithFirebase()

        setupClicks()
    }

    private fun getOrCreateCode(): String {
        val existing = SharedPrefsHelper.getFamilyId(this)
        if (existing.isNotBlank()) return existing

        // Generate new code
        val chars = "ABCDEFGHJKLMNPQRSTUVWXYZ23456789"
        val p1 = (1..3).map { chars.random() }.joinToString("")
        val p2 = (1..3).map { chars.random() }.joinToString("")
        val code = "$p1-$p2"
        SharedPrefsHelper.setFamilyId(this, code)
        return code
    }

    private fun registerWithFirebase() {
        FirebaseConfig.db
            .child("families")
            .child(familyCode)
            .child("info")
            .setValue(mapOf(
                "childDevice" to "registered",
                "createdAt"   to System.currentTimeMillis()
            ))
            .addOnSuccessListener {
                // ✅ Written successfully
                SharedPrefsHelper.setPairingComplete(this, true)
                android.util.Log.d("ChildSetup", "Code registered: $familyCode")
            }
            .addOnFailureListener { e ->
                // ❌ Write failed — show user
                android.util.Log.e("ChildSetup", "Failed to register: ${e.message}")
                android.widget.Toast.makeText(
                    this,
                    "Could not connect to server. Check internet and try again.",
                    android.widget.Toast.LENGTH_LONG
                ).show()
            }
    }

    private fun setupClicks() {
        // Tap card to copy code
        binding.cardCode.setOnClickListener {
            val clipboard = getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
            clipboard.setPrimaryClip(ClipData.newPlainText("Family Code", familyCode))
            Toast.makeText(this, "✅ Code copied!", Toast.LENGTH_SHORT).show()
        }

        // Continue to dashboard
        binding.btnContinue.setOnClickListener {
            startActivity(Intent(this, MainActivity::class.java).apply {
                putExtra("role", "child")
            })
            finish()
        }
    }
}
