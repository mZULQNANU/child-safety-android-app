package com.fyp.childsafety.ui

import android.os.Bundle
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import androidx.fragment.app.Fragment
import androidx.lifecycle.lifecycleScope
import androidx.navigation.fragment.findNavController
import androidx.recyclerview.widget.LinearLayoutManager
import com.fyp.childsafety.R
import com.fyp.childsafety.database.AppDatabase
import com.fyp.childsafety.databinding.FragmentDashboardParentBinding
import com.fyp.childsafety.ui.adapters.LogsAdapter
import kotlinx.coroutines.launch

class ParentDashboardFragment : Fragment() {

    private var _binding: FragmentDashboardParentBinding? = null
    private val binding get() = _binding!!
    private lateinit var db: AppDatabase

    override fun onCreateView(
        inflater: LayoutInflater, container: ViewGroup?, savedInstanceState: Bundle?
    ): View {
        _binding = FragmentDashboardParentBinding.inflate(inflater, container, false)
        return binding.root
    }

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)
        db = AppDatabase.getInstance(requireContext())

        setupRecyclerView()
        loadLatestAlert()
        setupWatchLiveButton()
    }

    private fun setupRecyclerView() {
        val adapter = LogsAdapter(emptyList())
        binding.rvAlerts.apply {
            layoutManager = LinearLayoutManager(context)
            this.adapter = adapter
        }
        lifecycleScope.launch {
            db.riskLogDao().getRecentLogs().collect { logs ->
                adapter.updateLogs(logs)
            }
        }
    }

    private fun loadLatestAlert() {
        lifecycleScope.launch {
            db.riskLogDao().getRecentLogs().collect { logs ->
                val latest = logs.firstOrNull() ?: return@collect
                binding.tvAlertTitle.text = "${latest.riskLevel} Risk Detected"
                binding.tvAlertDetail.text =
                    "Trigger: ${latest.triggerType}  |  Confidence: ${(latest.confidence * 100).toInt()}%"
            }
        }
    }

    private fun setupWatchLiveButton() {
        binding.btnWatchLive.setOnClickListener {
            // Navigate to the live monitoring screen
            findNavController().navigate(R.id.action_parentDashboard_to_parentLive)
        }
    }

    override fun onDestroyView() {
        super.onDestroyView()
        _binding = null
    }
}