package com.fyp.childsafety.ui.adapters

import android.text.format.DateFormat
import android.view.LayoutInflater
import android.view.ViewGroup
import androidx.recyclerview.widget.RecyclerView
import com.fyp.childsafety.databinding.ItemRecordingBinding
import com.fyp.childsafety.model.Recording

class RecordingsAdapter(
    private var recordings: List<Recording>,
    private val onDelete: (Recording) -> Unit
) : RecyclerView.Adapter<RecordingsAdapter.ViewHolder>() {

    inner class ViewHolder(val binding: ItemRecordingBinding) : RecyclerView.ViewHolder(binding.root)

    override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): ViewHolder {
        val binding = ItemRecordingBinding.inflate(
            LayoutInflater.from(parent.context), parent, false
        )
        return ViewHolder(binding)
    }

    override fun onBindViewHolder(holder: ViewHolder, position: Int) {
        val rec = recordings[position]
        holder.binding.apply {

            // Set icon and label based on type
            val (icon, label) = when (rec.type) {
                "camera" -> Pair("🎥", "Camera Recording")
                "screen" -> Pair("🖥️", "Screen Recording")
                "audio"  -> Pair("🎙️", "Audio Recording")
                else     -> Pair("📁", "Recording")
            }

            tvRecIcon.text = icon
            tvRecType.text = label
            tvRecTime.text = DateFormat.format("dd MMM, hh:mm a", rec.timestamp).toString()

            val mins = rec.durationSeconds / 60
            val secs = rec.durationSeconds % 60
            tvRecDuration.text = "Duration: ${mins}m ${secs}s"

            btnDelete.setOnClickListener { onDelete(rec) }
        }
    }

    override fun getItemCount() = recordings.size

    fun updateRecordings(newRecordings: List<Recording>) {
        recordings = newRecordings
        notifyDataSetChanged()
    }
}