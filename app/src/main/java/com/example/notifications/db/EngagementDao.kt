package com.example.notifications.db

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import kotlinx.coroutines.flow.Flow

@Dao
interface EngagementDao {

    @Query("SELECT COUNT(*) FROM notification_templates")
    suspend fun getTemplateCount(): Int

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertTemplates(templates: List<EngagementTemplateEntity>)

    @Query(
        "SELECT * FROM notification_templates " +
            "WHERE category = :category AND language = :language AND month = :month AND day = :day " +
            "LIMIT 1"
    )
    suspend fun getDailyTemplate(
        category: String,
        language: String,
        month: Int,
        day: Int,
    ): EngagementTemplateEntity?

    @Query(
        "SELECT * FROM notification_templates " +
            "WHERE id = :id LIMIT 1"
    )
    suspend fun getTemplateById(id: String): EngagementTemplateEntity?

    @Query(
        "SELECT * FROM notification_templates " +
            "WHERE category = 'FEATURE' AND language = :language " +
            "ORDER BY id ASC"
    )
    suspend fun getFeatureTemplates(language: String): List<EngagementTemplateEntity>

    // Personal occasions
    @Query("SELECT * FROM personal_occasions ORDER BY month ASC, day ASC, personName ASC")
    fun observePersonalOccasions(): Flow<List<PersonalOccasionEntity>>

    @Query("SELECT * FROM personal_occasions WHERE month = :month AND day = :day ORDER BY id ASC")
    suspend fun getPersonalOccasionsForDate(month: Int, day: Int): List<PersonalOccasionEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertPersonalOccasion(occasion: PersonalOccasionEntity)

    @Query("DELETE FROM personal_occasions WHERE id = :id")
    suspend fun deletePersonalOccasion(id: Int)

    // Privacy-safe engagement event logs (never stores SMS text, phone numbers, or recipient names)
    @Insert
    suspend fun insertEvent(event: EngagementLogEntity)

    @Query("SELECT COUNT(*) FROM engagement_events WHERE eventType = :type")
    fun observeEventCount(type: String): Flow<Int>

    @Query("SELECT * FROM engagement_events")
    fun observeAllEvents(): Flow<List<EngagementLogEntity>>

    @Query("DELETE FROM engagement_events WHERE timestampMs < :cutoffMs")
    suspend fun pruneOldEvents(cutoffMs: Long)
}
