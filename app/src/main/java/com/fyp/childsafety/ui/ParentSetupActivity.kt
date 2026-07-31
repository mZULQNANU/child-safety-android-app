package com.fyp.childsafety.ui

import android.content.Intent
import android.os.Bundle
import android.view.View
import android.widget.Toast
import androidx.appcompat.app.AppCompatActivity
import com.fyp.childsafety.databinding.ActivityParentSetupBinding
import com.fyp.childsafety.utils.SharedPrefsHelper
import com.google.firebase.Firebase
import com.google.firebase.database.DataSnapshot
import com.google.firebase.database.DatabaseError
import com.google.firebase.database.ValueEventListener
import com.google.firebase.database.database

class ParentSetupActivity : AppCompatActivity() {

    private lateinit var binding: ActivityParentSetupBinding

    // ── FIX: Use your exact Firebase database URL ──
    private val db = Firebase.database(
        "https://childsafety-app-default-rtdb.asia-southeast1.firebasedatabase.app"
    ).reference
    // ───────────────────────────────────────────────

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        binding = ActivityParentSetupBinding.inflate(layoutInflater)
        setContentView(binding.root)

        setupConnectButton()
    }

    private fun setupConnectButton() {
        binding.btnConnect.setOnClickListener {
            val raw  = binding.etCode.text?.toString()?.trim() ?: ""
            val code = formatCode(raw)

            if (code.length < 7) {
                binding.tilCode.error = "Enter the 7-character code  e.g. A7X-29K"
                return@setOnClickListener
            }

            binding.tilCode.error = null
            checkCodeInFirebase(code)
        }
    }

    // Auto-format: "A7X29K" → "A7X-29K"
    private fun formatCode(input: String): String {
        val clean = input.uppercase().replace("-", "").replace(" ", "")
        return if (clean.length >= 6) {
            "${clean.take(3)}-${clean.drop(3).take(3)}"
        } else {
            input.uppercase()
        }
    }

    private fun checkCodeInFirebase(code: String) {
        binding.layoutLoading.visibility = View.VISIBLE
        binding.btnConnect.isEnabled     = false

        db.child("families")
            .child(code)
            .child("info")
            .addListenerForSingleValueEvent(object : ValueEventListener {

                override fun onDataChange(snapshot: DataSnapshot) {
                    binding.layoutLoading.visibility = View.GONE
                    binding.btnConnect.isEnabled     = true

                    if (snapshot.exists()) {
                        // ✅ Code found — pairing successful
                        SharedPrefsHelper.setFamilyId(this@ParentSetupActivity, code)
                        SharedPrefsHelper.setPairingComplete(this@ParentSetupActivity, true)

                        Toast.makeText(
                            this@ParentSetupActivity,
                            "✅ Connected to child's device!",
                            Toast.LENGTH_SHORT
                        ).show()

                        startActivity(
                            Intent(this@ParentSetupActivity, MainActivity::class.java).apply {
                                putExtra("role", "parent")
                            }
                        )
                        finish()

                    } else {
                        // ❌ Code not found in Firebase
                        binding.tilCode.error =
                            "Code not found. Check the code on the child's phone."
                    }
                }

                override fun onCancelled(error: DatabaseError) {
                    binding.layoutLoading.visibility = View.GONE
                    binding.btnConnect.isEnabled     = true
                    binding.tilCode.error =
                        "No internet. Connect to internet and try again."
                    android.util.Log.e("ParentSetup", "Firebase error: ${error.message}")
                }
            })
    }
}
