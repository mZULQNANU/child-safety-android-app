package com.fyp.childsafety.model

import androidx.room.Entity
import androidx.room.PrimaryKey

@Entity(tableName = "risk_logs")
data class RiskLog(
    @PrimaryKey(autoGenerate = true)
    val id: Int = 0,
    val timestamp: Long = System.currentTimeMillis(),
    val riskLevel: String,        // "SAFE", "MEDIUM", "HIGH"
    val triggerType: String,      // "cry", "scream", "aggressive", "manual"
    val confidence: Float = 0f,   // 0.0 to 1.0
    val recordingPath: String? = null
)