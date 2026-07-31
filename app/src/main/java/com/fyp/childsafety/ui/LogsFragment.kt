package com.fyp.childsafety.ui

import android.os.Bundle
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import androidx.fragment.app.Fragment
import androidx.lifecycle.lifecycleScope
import androidx.recyclerview.widget.LinearLayoutManager
import com.fyp.childsafety.database.AppDatabase
import com.fyp.childsafety.databinding.FragmentLogsBinding
import com.fyp.childsafety.model.RiskLog
import com.fyp.childsafety.ui.adapters.LogsAdapter
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch

class LogsFragment : Fragment() {

    private var _binding: FragmentLogsBinding? = null
    private val binding get() = _binding!!

    private lateinit var logsAdapter: LogsAdapter
    private lateinit var db: AppDatabase
    private var observeJob: Job? = null

    override fun onCreateView(
        inflater: LayoutInflater, container: ViewGroup?, savedInstanceState: Bundle?
    ): View {
        _binding = FragmentLogsBinding.inflate(inflater, container, false)
        return binding.root
    }

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)

        db = AppDatabase.getInstance(requireContext())

        setupRecyclerView()
        setupChipFilters()
        loadLogs("ALL")
    }

    private fun setupRecyclerView() {
        logsAdapter = LogsAdapter(emptyList())
        binding.rvLogs.apply {
            layoutManager = LinearLayoutManager(context)
            adapter = logsAdapter
        }
    }

    private fun setupChipFilters() {
        binding.chipGroup.setOnCheckedStateChangeListener { _, checkedIds ->
            val filter = when {
                checkedIds.contains(binding.chipHigh.id)   -> "HIGH"
                checkedIds.contains(binding.chipMedium.id) -> "MEDIUM"
                checkedIds.contains(binding.chipSafe.id)   -> "SAFE"
                else -> "ALL"
            }
            loadLogs(filter)
        }
    }

    private fun loadLogs(filter: String) {
        observeJob?.cancel()
        observeJob = lifecycleScope.launch {
            val flow = if (filter == "ALL")
                db.riskLogDao().getAllLogs()
            else
                db.riskLogDao().getLogsByLevel(filter)

            flow.collect { logs ->
                showLogs(logs)
            }
        }
    }

    private fun showLogs(logs: List<RiskLog>) {
        logsAdapter.updateLogs(logs)
        binding.rvLogs.visibility = if (logs.isEmpty()) View.GONE else View.VISIBLE
        binding.layoutEmpty.visibility = if (logs.isEmpty()) View.VISIBLE else View.GONE
    }

    override fun onDestroyView() {
        super.onDestroyView()
        _binding = null
    }
}