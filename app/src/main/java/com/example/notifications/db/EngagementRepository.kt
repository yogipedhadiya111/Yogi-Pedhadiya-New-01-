package com.example.notifications.db

import android.content.Context
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import org.json.JSONObject

class EngagementRepository(context: Context) {
    private val appContext = context.applicationContext
    private val dao = EngagementDatabase.getInstance(appContext).engagementDao()

    val personalOccasions: Flow<List<PersonalOccasionEntity>> = dao.observePersonalOccasions()

    val statsFlow: Flow<EngagementStats> = dao.observeAllEvents().map { events ->
        var scheduled = 0
        var posted = 0
        var opened = 0
        var composerOpened = 0
        var shared = 0
        var prefChanged = 0
        events.forEach { ev ->
            when (ev.eventType) {
                EVENT_SCHEDULED -> scheduled++
                EVENT_POSTED -> posted++
                EVENT_OPENED -> opened++
                EVENT_COMPOSER_OPENED -> composerOpened++
                EVENT_SHARED -> shared++
                EVENT_PREF_CHANGED -> prefChanged++
            }
        }
        EngagementStats(
            scheduledCount = scheduled,
            postedCount = posted,
            openedCount = opened,
            composerOpenedCount = composerOpened,
            sharedCount = shared,
            prefChangedCount = prefChanged,
        )
    }

    suspend fun ensureSeeded() {
        seedMutex.withLock {
            withContext(Dispatchers.IO) {
                val existing = dao.getTemplateCount()
                if (existing >= EXPECTED_TEMPLATE_COUNT) return@withContext
                val raw = appContext.assets.open(ASSET_FILE).bufferedReader().use { it.readText() }
                val root = JSONObject(raw)
                val arr = root.getJSONArray("records")
                val batch = ArrayList<EngagementTemplateEntity>(arr.length())
                for (i in 0 until arr.length()) {
                    val o = arr.getJSONObject(i)
                    batch.add(
                        EngagementTemplateEntity(
                            id = o.getString("id"),
                            month = o.getInt("month"),
                            day = o.getInt("day"),
                            weekday = o.optInt("weekday", 0),
                            category = o.getString("category"),
                            title = o.getString("title"),
                            message = o.getString("message"),
                            emoji = o.optString("emoji", ""),
                            occasionName = o.optString("occasionName", ""),
                            language = o.getString("language"),
                            destinationScreen = o.optString("destinationScreen", "INBOX"),
                            priority = o.optInt("priority", 10),
                        )
                    )
                }
                dao.insertTemplates(batch)
            }
        }
    }

    suspend fun getTemplateCount(): Int = withContext(Dispatchers.IO) {
        ensureSeeded()
        dao.getTemplateCount()
    }

    suspend fun getDailyTemplate(
        category: String,
        language: String,
        month: Int,
        day: Int,
    ): EngagementTemplateEntity? = withContext(Dispatchers.IO) {
        ensureSeeded()
        val lang = normalizeLang(language)
        dao.getDailyTemplate(category, lang, month, day)
            ?: dao.getDailyTemplate(category, "en", month, day)
    }

    suspend fun getTemplateById(id: String): EngagementTemplateEntity? = withContext(Dispatchers.IO) {
        ensureSeeded()
        dao.getTemplateById(id)
    }

    suspend fun getFeatureTemplates(language: String): List<EngagementTemplateEntity> = withContext(Dispatchers.IO) {
        ensureSeeded()
        val lang = normalizeLang(language)
        dao.getFeatureTemplates(lang).ifEmpty { dao.getFeatureTemplates("en") }
    }

    suspend fun getPersonalOccasionsForDate(month: Int, day: Int): List<PersonalOccasionEntity> =
        withContext(Dispatchers.IO) {
            dao.getPersonalOccasionsForDate(month, day)
        }

    suspend fun addPersonalOccasion(
        title: String,
        personName: String,
        month: Int,
        day: Int,
        type: String,
        customNote: String = "",
    ) = withContext(Dispatchers.IO) {
        dao.insertPersonalOccasion(
            PersonalOccasionEntity(
                title = title.trim(),
                personName = personName.trim(),
                month = month.coerceIn(1, 12),
                day = day.coerceIn(1, 31),
                type = type,
                customNote = customNote.trim(),
            )
        )
    }

    suspend fun deletePersonalOccasion(id: Int) = withContext(Dispatchers.IO) {
        dao.deletePersonalOccasion(id)
    }

    suspend fun logEvent(
        eventType: String,
        category: String,
        notificationId: String = "",
    ) = withContext(Dispatchers.IO) {
        dao.insertEvent(
            EngagementLogEntity(
                eventType = eventType,
                category = category,
                notificationId = notificationId,
                timestampMs = System.currentTimeMillis(),
            )
        )
        // Retain only the last 90 days of local anonymized stats
        val cutoff = System.currentTimeMillis() - (90L * 24L * 60L * 60L * 1000L)
        dao.pruneOldEvents(cutoff)
    }

    companion object {
        const val ASSET_FILE = "greetings_database.json"
        const val EXPECTED_TEMPLATE_COUNT = 2343

        const val EVENT_SCHEDULED = "notification_scheduled"
        const val EVENT_POSTED = "notification_posted"
        const val EVENT_OPENED = "notification_opened"
        const val EVENT_COMPOSER_OPENED = "greeting_composer_opened"
        const val EVENT_SHARED = "greeting_shared"
        const val EVENT_PREF_CHANGED = "notification_preference_changed"

        private val seedMutex = Mutex()

        fun normalizeLang(raw: String): String {
            return when {
                raw.startsWith("hi", ignoreCase = true) -> "hi"
                raw.startsWith("gu", ignoreCase = true) -> "gu"
                else -> "en"
            }
        }
    }
}
