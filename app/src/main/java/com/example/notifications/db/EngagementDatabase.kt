package com.example.notifications.db

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase

@Database(
    entities = [
        EngagementTemplateEntity::class,
        PersonalOccasionEntity::class,
        EngagementLogEntity::class,
    ],
    version = 1,
    exportSchema = false,
)
abstract class EngagementDatabase : RoomDatabase() {
    abstract fun engagementDao(): EngagementDao

    companion object {
        private const val DB_NAME = "messaflow_engagement.db"

        @Volatile
        private var instance: EngagementDatabase? = null

        fun getInstance(context: Context): EngagementDatabase {
            return instance ?: synchronized(this) {
                instance ?: Room.databaseBuilder(
                    context.applicationContext,
                    EngagementDatabase::class.java,
                    DB_NAME,
                ).build().also { instance = it }
            }
        }
    }
}
