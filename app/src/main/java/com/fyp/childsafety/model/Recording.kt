package com.fyp.childsafety.model

import androidx.room.Entity
import androidx.room.PrimaryKey

@Entity(tableName = "recordings")
data class Recording(
    @PrimaryKey(autoGenerate = true)
    val id: Int = 0,
    val filePath: String,
    val type: String,             // "camera", "screen", "audio"
    val durationSeconds: Long = 0,
    val linkedLogId: Int = -1,
    val timestamp: Long = System.currentTimeMillis()
)