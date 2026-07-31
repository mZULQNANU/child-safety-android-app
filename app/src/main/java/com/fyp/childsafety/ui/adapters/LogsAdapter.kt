package com.fyp.childsafety.ui.adapters

import android.graphics.Color
import android.text.format.DateFormat
import android.view.LayoutInflater
import android.view.ViewGroup
import androidx.recyclerview.widget.RecyclerView
import com.fyp.childsafety.databinding.ItemLogBinding
import com.fyp.childsafety.model.RiskLog

class LogsAdapter(
    private var logs: List<RiskLog>
) : RecyclerView.Adapter<LogsAdapter.ViewHolder>() {

    inner class ViewHolder(val binding: ItemLogBinding) : RecyclerView.ViewHolder(binding.root)

    override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): ViewHolder {
        val binding = ItemLogBinding.inflate(
            LayoutInflater.from(parent.context), parent, false
        )
        return ViewHolder(binding)
    }

    override fun onBindViewHolder(holder: ViewHolder, position: Int) {
        val log = logs[position]
        holder.binding.apply {

            // Risk level badge color
            val (textColor, bgColor, stripColor) = when (log.riskLevel) {
                "HIGH" -> Triple("#C62828", "#FFEBEE", "#C62828")
                "MEDIUM" -> Triple("#F57F17", "#FFFDE7", "#F57F17")
                else -> Triple("#2E7D32", "#E8F5E9", "#2E7D32")
            }

            tvLogRisk.text = log.riskLevel
            tvLogRisk.setTextColor(Color.parseColor(textColor))
            tvLogRisk.setBackgroundColor(Color.parseColor(bgColor))
            riskStrip.setBackgroundColor(Color.parseColor(stripColor))

            tvLogTrigger.text = log.triggerType
            tvConfidence.text = "${(log.confidence * 100).toInt()}%"
            tvLogTime.text = DateFormat.format("dd MMM, hh:mm a", log.timestamp).toString()
        }
    }

    override fun getItemCount() = logs.size

    fun updateLogs(newLogs: List<RiskLog>) {
        logs = newLogs
        notifyDataSetChanged()
    }
}