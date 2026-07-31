package com.fyp.childsafety.ui

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.graphics.Color
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import androidx.core.content.ContextCompat
import androidx.fragment.app.Fragment
import androidx.lifecycle.lifecycleScope
import androidx.recyclerview.widget.LinearLayoutManager
import com.fyp.childsafety.database.AppDatabase
import com.fyp.childsafety.databinding.FragmentDashboardBinding
import com.fyp.childsafety.service.AudioMonitorService
import com.fyp.childsafety.ui.adapters.LogsAdapter
import com.fyp.childsafety.utils.SharedPrefsHelper
import kotlinx.coroutines.launch
import java.util.concurrent.TimeUnit

class DashboardFragment : Fragment() {

    private var _binding: FragmentDashboardBinding? = null
    private val binding get() = _binding!!

    private lateinit var logsAdapter: LogsAdapter
    private lateinit var db: AppDatabase

    // Uptime timer
    private val handler = Handler(Looper.getMainLooper())
    private val uptimeRunnable = object : Runnable {
        override fun run() {
            updateUptime()
            handler.postDelayed(this, 60_000) // update every minute
        }
    }

    // Listen for risk-detected broadcasts from AudioMonitorService
    private val riskReceiver = object : BroadcastReceiver() {
        override fun onReceive(context: Context, intent: Intent) {
            val level   = intent.getStringExtra(AudioMonitorService.EXTRA_RISK_LEVEL)  ?: "SAFE"
            val trigger = intent.getStringExtra(AudioMonitorService.EXTRA_TRIGGER)     ?: ""
            updateRiskCard(level, trigger)
        }
    }

    override fun onCreateView(
        inflater: LayoutInflater, container: ViewGroup?, savedInstanceState: Bundle?
    ): View {
        _binding = FragmentDashboardBinding.inflate(inflater, container, false)
        return binding.root
    }

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)

        db = AppDatabase.getInstance(requireContext())

        setupRecyclerView()
        setupMonitoringSwitch()
        loadStats()
        observeRecentLogs()
    }

    private fun setupRecyclerView() {
        logsAdapter = LogsAdapter(emptyList())
        binding.rvRecentLogs.apply {
            layoutManager = LinearLayoutManager(context)
            adapter = logsAdapter
        }
    }

    private fun setupMonitoringSwitch() {
        // Restore saved state
        val isActive = SharedPrefsHelper.isMonitoringActive(requireContext())
        binding.switchMonitoring.isChecked = isActive
        updateMonitoringUI(isActive)

        binding.switchMonitoring.setOnCheckedChangeListener { _, isChecked ->
            if (isChecked) {
                startMonitoring()
            } else {
                stopMonitoring()
            }
        }
    }

    private fun startMonitoring() {
        val ctx = requireContext()
        val intent = Intent(ctx, AudioMonitorService::class.java).apply {
            action = AudioMonitorService.ACTION_START
        }
        ctx.startForegroundService(intent)
        SharedPrefsHelper.setMonitoringActive(ctx, true)
        SharedPrefsHelper.setMonitoringStartTime(ctx, System.currentTimeMillis())
        updateMonitoringUI(true)
        handler.post(uptimeRunnable)
    }

    private fun stopMonitoring() {
        val ctx = requireContext()
        val intent = Intent(ctx, AudioMonitorService::class.java).apply {
            action = AudioMonitorService.ACTION_STOP
        }
        ctx.stopService(intent)
        SharedPrefsHelper.setMonitoringActive(ctx, false)
        updateMonitoringUI(false)
        handler.removeCallbacks(uptimeRunnable)
        binding.tvUptime.text = "0m"
        updateRiskCard("SAFE", "")
    }

    private fun updateMonitoringUI(active: Boolean) {
        if (active) {
            binding.tvStatusTitle.text = "Monitoring Active"
            binding.tvStatusSubtitle.text = "Listening for threats…"
            binding.pulseDot.visibility = View.VISIBLE
        } else {
            binding.tvStatusTitle.text = "Monitoring Off"
            binding.tvStatusSubtitle.text = "Toggle to start monitoring"
            binding.pulseDot.visibility = View.GONE
        }
    }

    private fun updateRiskCard(level: String, trigger: String) {
        val (text, emoji, textColor, bgColor) = when (level) {
            "HIGH" -> listOf("HIGH RISK", "🚨", "#C62828", "#FFEBEE")
            "MEDIUM" -> listOf("MEDIUM RISK", "⚡", "#F57F17", "#FFFDE7")
            else -> listOf("SAFE", "✅", "#2E7D32", "#E8F5E9")
        }
        binding.tvRiskLevel.text = text
        binding.tvRiskEmoji.text = emoji
        binding.tvRiskLevel.setTextColor(Color.parseColor(textColor))
        binding.tvRiskDescription.setTextColor(Color.parseColor(textColor))
        binding.tvRiskDescription.text = if (trigger.isBlank()) "No threats detected" else "Detected: $trigger"
        binding.cardRisk.setCardBackgroundColor(Color.parseColor(bgColor))
    }

    private fun loadStats() {
        lifecycleScope.launch {
            // Count today's alerts
            val startOfDay = getStartOfToday()
            val alertCount = db.riskLogDao().countTodayAlerts(startOfDay)
            binding.tvAlertCount.text = alertCount.toString()

            // Count recordings
            val recCount = db.recordingDao().countAll()
            binding.tvRecordingCount.text = recCount.toString()
        }
        updateUptime()
    }

    private fun observeRecentLogs() {
        lifecycleScope.launch {
            db.riskLogDao().getRecentLogs().collect { logs ->
                logsAdapter.updateLogs(logs)
                binding.tvNoActivity.visibility = if (logs.isEmpty()) View.VISIBLE else View.GONE
            }
        }
    }

    private fun updateUptime() {
        val startTime = SharedPrefsHelper.getMonitoringStartTime(requireContext())
        if (startTime == 0L) {
            binding.tvUptime.text = "0m"
            return
        }
        val elapsedMs = System.currentTimeMillis() - startTime
        val hours = TimeUnit.MILLISECONDS.toHours(elapsedMs)
        val minutes = TimeUnit.MILLISECONDS.toMinutes(elapsedMs) % 60
        binding.tvUptime.text = if (hours > 0) "${hours}h ${minutes}m" else "${minutes}m"
    }

    private fun getStartOfToday(): Long {
        val cal = java.util.Calendar.getInstance()
        cal.set(java.util.Calendar.HOUR_OF_DAY, 0)
        cal.set(java.util.Calendar.MINUTE, 0)
        cal.set(java.util.Calendar.SECOND, 0)
        cal.set(java.util.Calendar.MILLISECOND, 0)
        return cal.timeInMillis
    }

    override fun onResume() {
        super.onResume()
        // Register broadcast receiver to get live updates
        // On Android 14+, we MUST specify the RECEIVER_EXPORTED or RECEIVER_NOT_EXPORTED flag
        ContextCompat.registerReceiver(
            requireContext(),
            riskReceiver,
            IntentFilter(AudioMonitorService.ACTION_RISK_DETECTED),
            ContextCompat.RECEIVER_NOT_EXPORTED
        )
        loadStats()
        if (SharedPrefsHelper.isMonitoringActive(requireContext())) {
            handler.post(uptimeRunnable)
        }
    }

    override fun onPause() {
        super.onPause()
        requireContext().unregisterReceiver(riskReceiver)
        handler.removeCallbacks(uptimeRunnable)
    }

    override fun onDestroyView() {
        super.onDestroyView()
        _binding = null
    }
}
