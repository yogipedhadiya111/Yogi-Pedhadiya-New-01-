package com.example.notifications.db

import androidx.room.Entity
import androidx.room.Index
import androidx.room.PrimaryKey

@Entity(
    tableName = "notification_templates",
    indices = [
        Index(value = ["category", "language", "month", "day"]),
    ],
)
data class EngagementTemplateEntity(
    @PrimaryKey val id: String,
    val month: Int,
    val day: Int,
    val weekday: Int,
    val category: String,
    val title: String,
    val message: String,
    val emoji: String,
    val occasionName: String,
    val language: String,
    val destinationScreen: String,
    val priority: Int,
)

@Entity(tableName = "personal_occasions")
data class PersonalOccasionEntity(
    @PrimaryKey(autoGenerate = true) val id: Int = 0,
    val title: String,
    val personName: String,
    val month: Int,
    val day: Int,
    val type: String, // BIRTHDAY, ANNIVERSARY, CUSTOM
    val customNote: String = "",
    val createdAtMs: Long = System.currentTimeMillis(),
)

@Entity(tableName = "engagement_events")
data class EngagementLogEntity(
    @PrimaryKey(autoGenerate = true) val id: Int = 0,
    val eventType: String,
    val category: String,
    val notificationId: String,
    val timestampMs: Long = System.currentTimeMillis(),
)

data class EngagementStats(
    val scheduledCount: Int = 0,
    val postedCount: Int = 0,
    val openedCount: Int = 0,
    val composerOpenedCount: Int = 0,
    val sharedCount: Int = 0,
    val prefChangedCount: Int = 0,
) {
    val openRatePercent: Int
        get() = if (postedCount <= 0) 0 else ((openedCount * 100f) / postedCount).toInt().coerceIn(0, 100)
}
