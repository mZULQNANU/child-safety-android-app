package com.fyp.childsafety.ui

import android.os.Bundle
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import androidx.fragment.app.Fragment
import androidx.lifecycle.lifecycleScope
import androidx.recyclerview.widget.LinearLayoutManager
import com.fyp.childsafety.database.AppDatabase
import com.fyp.childsafety.databinding.FragmentRecordingsBinding
import com.fyp.childsafety.model.Recording
import com.fyp.childsafety.ui.adapters.RecordingsAdapter
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch
import java.io.File

class RecordingsFragment : Fragment() {

    private var _binding: FragmentRecordingsBinding? = null
    private val binding get() = _binding!!

    private lateinit var recordingsAdapter: RecordingsAdapter
    private lateinit var db: AppDatabase
    private var observeJob: Job? = null

    override fun onCreateView(
        inflater: LayoutInflater, container: ViewGroup?, savedInstanceState: Bundle?
    ): View {
        _binding = FragmentRecordingsBinding.inflate(inflater, container, false)
        return binding.root
    }

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)

        db = AppDatabase.getInstance(requireContext())

        setupRecyclerView()
        setupChipFilters()
        loadRecordings("ALL")
    }

    private fun setupRecyclerView() {
        recordingsAdapter = RecordingsAdapter(emptyList()) { recording ->
            deleteRecording(recording)
        }
        binding.rvRecordings.apply {
            layoutManager = LinearLayoutManager(context)
            adapter = recordingsAdapter
        }
    }

    private fun setupChipFilters() {
        binding.chipGroupRecordings.setOnCheckedStateChangeListener { _, checkedIds ->
            val filter = when {
                checkedIds.contains(binding.chipCamera.id) -> "camera"
                checkedIds.contains(binding.chipScreen.id) -> "screen"
                checkedIds.contains(binding.chipAudio.id)  -> "audio"
                else -> "ALL"
            }
            loadRecordings(filter)
        }
    }

    private fun loadRecordings(filter: String) {
        observeJob?.cancel()
        observeJob = lifecycleScope.launch {
            val flow = if (filter == "ALL")
                db.recordingDao().getAllRecordings()
            else
                db.recordingDao().getRecordingsByType(filter)

            flow.collect { recordings ->
                showRecordings(recordings)
            }
        }
    }

    private fun showRecordings(recordings: List<Recording>) {
        recordingsAdapter.updateRecordings(recordings)
        binding.rvRecordings.visibility = if (recordings.isEmpty()) View.GONE else View.VISIBLE
        binding.layoutEmptyRec.visibility = if (recordings.isEmpty()) View.VISIBLE else View.GONE
    }

    private fun deleteRecording(recording: Recording) {
        lifecycleScope.launch {
            // Delete the actual file from storage
            val file = File(recording.filePath)
            if (file.exists()) file.delete()

            // Remove from database
            db.recordingDao().delete(recording)
        }
    }

    override fun onDestroyView() {
        super.onDestroyView()
        _binding = null
    }
}