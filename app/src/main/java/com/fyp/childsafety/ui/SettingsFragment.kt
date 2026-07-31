package com.fyp.childsafety.ui

import android.content.Intent
import android.os.Bundle
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.Toast
import androidx.fragment.app.Fragment
import com.fyp.childsafety.databinding.FragmentSettingsBinding
import com.fyp.childsafety.utils.SharedPrefsHelper

class SettingsFragment : Fragment() {

    private var _binding: FragmentSettingsBinding? = null
    private val binding get() = _binding!!

    override fun onCreateView(
        inflater: LayoutInflater, container: ViewGroup?, savedInstanceState: Bundle?
    ): View {
        _binding = FragmentSettingsBinding.inflate(inflater, container, false)
        return binding.root
    }

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)

        loadSavedSettings()
        setupSaveButton()
    }

    private fun loadSavedSettings() {
        val ctx = requireContext()
        binding.etPhone.setText(SharedPrefsHelper.getParentPhone(ctx))
        binding.switchCamera.isChecked = SharedPrefsHelper.isCameraEnabled(ctx)
        binding.switchScreen.isChecked = SharedPrefsHelper.isScreenEnabled(ctx)
    }

    private fun setupSaveButton() {
        binding.btnSave.setOnClickListener {
            saveSettings()
        }

        binding.btnChangeRole.setOnClickListener {
            // Clear ALL saved data — full reset
            SharedPrefsHelper.setRole(this.requireContext(), "")
            SharedPrefsHelper.setFamilyId(this.requireContext(), "")
            SharedPrefsHelper.setPairingComplete(this.requireContext(), false)  // ADD THIS

            val intent = Intent(requireContext(), RoleSelectionActivity::class.java)
            intent.flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TASK
            startActivity(intent)
        }
    }

    private fun saveSettings() {
        val ctx   = requireContext()
        val phone = binding.etPhone.text?.toString()?.trim() ?: ""

        if (phone.isBlank()) {
            binding.tilPhone.error = "Please enter a phone number"
            return
        }
        binding.tilPhone.error = null

        SharedPrefsHelper.setParentPhone(ctx, phone)
        SharedPrefsHelper.setCameraEnabled(ctx, binding.switchCamera.isChecked)
        SharedPrefsHelper.setScreenEnabled(ctx, binding.switchScreen.isChecked)

        Toast.makeText(ctx, "Settings saved ✓", Toast.LENGTH_SHORT).show()
    }

    override fun onDestroyView() {
        super.onDestroyView()
        _binding = null
    }
}
