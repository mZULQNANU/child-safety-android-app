package com.fyp.childsafety.database

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase
import com.fyp.childsafety.model.Recording
import com.fyp.childsafety.model.RiskLog

@Database(
    entities = [RiskLog::class, Recording::class],
    version = 1,
    exportSchema = false
)
abstract class AppDatabase : RoomDatabase() {

    abstract fun riskLogDao(): RiskLogDao
    abstract fun recordingDao(): RecordingDao

    companion object {
        @Volatile
        private var INSTANCE: AppDatabase? = null

        fun getInstance(context: Context): AppDatabase {
            return INSTANCE ?: synchronized(this) {
                val instance = Room.databaseBuilder(
                    context.applicationContext,
                    AppDatabase::class.java,
                    "child_safety_database"
                ).build()
                INSTANCE = instance
                instance
            }
        }
    }
}