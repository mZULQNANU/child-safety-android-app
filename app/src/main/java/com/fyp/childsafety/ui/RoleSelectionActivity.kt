package com.fyp.childsafety.ui

import android.content.Intent
import android.os.Bundle
import android.view.animation.AnimationUtils
import androidx.appcompat.app.AppCompatActivity
import com.fyp.childsafety.databinding.ActivityRoleSelectionBinding
import com.fyp.childsafety.utils.SharedPrefsHelper

class RoleSelectionActivity : AppCompatActivity() {

    private lateinit var binding: ActivityRoleSelectionBinding

    companion object {
        const val ROLE_CHILD  = "child"
        const val ROLE_PARENT = "parent"
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        // NO checks here — SplashActivity already decided to send us here
        // Just show the cards

        binding = ActivityRoleSelectionBinding.inflate(layoutInflater)
        setContentView(binding.root)

        animateCards()
        setupClickListeners()
    }

    private fun animateCards() {
        val slideUp = AnimationUtils.loadAnimation(this, android.R.anim.slide_in_left)
        slideUp.duration = 400
        binding.cardChild.startAnimation(slideUp)
        binding.cardParent.postDelayed({
            binding.cardParent.startAnimation(slideUp)
        }, 150)
    }

    private fun setupClickListeners() {

        binding.cardChild.setOnClickListener {
            binding.cardChild.strokeWidth = 3
            binding.cardParent.strokeWidth = 0
            binding.cardChild.postDelayed({
                SharedPrefsHelper.setRole(this, ROLE_CHILD)
                startActivity(Intent(this, ChildSetupActivity::class.java))
                finish()
            }, 200)
        }

        binding.cardParent.setOnClickListener {
            binding.cardParent.strokeWidth = 3
            binding.cardChild.strokeWidth = 0
            binding.cardParent.postDelayed({
                SharedPrefsHelper.setRole(this, ROLE_PARENT)
                startActivity(Intent(this, ParentSetupActivity::class.java))
                finish()
            }, 200)
        }
    }
}