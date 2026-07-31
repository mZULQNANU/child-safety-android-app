package com.fyp.childsafety.database

import androidx.room.*
import com.fyp.childsafety.model.Recording
import kotlinx.coroutines.flow.Flow

@Dao
interface RecordingDao {

    // Get all recordings, newest first
    @Query("SELECT * FROM recordings ORDER BY timestamp DESC")
    fun getAllRecordings(): Flow<List<Recording>>

    // Get recordings by type
    @Query("SELECT * FROM recordings WHERE type = :type ORDER BY timestamp DESC")
    fun getRecordingsByType(type: String): Flow<List<Recording>>

    // Count total recordings
    @Query("SELECT COUNT(*) FROM recordings")
    suspend fun countAll(): Int

    // Insert a new recording
    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insert(recording: Recording): Long

    // Delete a recording
    @Delete
    suspend fun delete(recording: Recording)
}