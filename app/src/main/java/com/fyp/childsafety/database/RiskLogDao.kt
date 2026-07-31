package com.fyp.childsafety.database

import androidx.room.*
import com.fyp.childsafety.model.RiskLog
import kotlinx.coroutines.flow.Flow

@Dao
interface RiskLogDao {

    // Get all logs, newest first — returns a Flow so UI auto-updates
    @Query("SELECT * FROM risk_logs ORDER BY timestamp DESC")
    fun getAllLogs(): Flow<List<RiskLog>>

    // Get only logs with a specific risk level
    @Query("SELECT * FROM risk_logs WHERE riskLevel = :level ORDER BY timestamp DESC")
    fun getLogsByLevel(level: String): Flow<List<RiskLog>>

    // Get the 5 most recent logs (for dashboard)
    @Query("SELECT * FROM risk_logs ORDER BY timestamp DESC LIMIT 5")
    fun getRecentLogs(): Flow<List<RiskLog>>

    // Count today's alerts
    @Query("SELECT COUNT(*) FROM risk_logs WHERE timestamp > :startOfDay AND riskLevel != 'SAFE'")
    suspend fun countTodayAlerts(startOfDay: Long): Int

    // Insert a new log — returns the new row ID
    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insert(log: RiskLog): Long

    // Delete a single log
    @Delete
    suspend fun delete(log: RiskLog)

    // Delete all logs older than a given timestamp
    @Query("DELETE FROM risk_logs WHERE timestamp < :before")
    suspend fun deleteOlderThan(before: Long)
}