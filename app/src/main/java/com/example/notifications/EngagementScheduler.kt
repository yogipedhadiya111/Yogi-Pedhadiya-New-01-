package com.example.notifications

import android.content.Context
import androidx.work.Data
import androidx.work.ExistingWorkPolicy
import androidx.work.OneTimeWorkRequestBuilder
import androidx.work.WorkManager
import com.example.data.PreferencesStore
import com.example.model.AppPreferencesState
import com.example.notifications.db.EngagementRepository
import java.util.concurrent.TimeUnit

/**
 * Battery-efficient WorkManager scheduler using separate unique OneTimeWorkRequests
 * for Morning and Night slots computed accurately in the user's local timezone.
 * Automatically handles daylight saving, timezone changes, leap years, and reboot recovery.
 */
object EngagementScheduler {
    private const val LEGACY_UNIQUE_WORK_NAME = "messaflow_daily_engagement_tips"
    private const val MORNING_WORK_NAME = "messaflow_morning_engagement"
    private const val NIGHT_WORK_NAME = "messaflow_night_engagement"

    fun sync(context: Context, @Suppress("UNUSED_PARAMETER") enabled: Boolean) {
        val prefs = PreferencesStore(context).load()
        syncFromPreferences(context, prefs)
    }

    fun syncFromPreferences(context: Context, prefs: AppPreferencesState) {
        val wm = WorkManager.getInstance(context)
        wm.cancelUniqueWork(LEGACY_UNIQUE_WORK_NAME)

        val anyMorningType = prefs.morningNotificationsEnabled ||
            prefs.festivalNotificationsEnabled ||
            prefs.featureNotificationsEnabled ||
            prefs.engagementNotificationsEnabled
        if (anyMorningType) {
            scheduleSlot(
                context = context,
                workManager = wm,
                workName = MORNING_WORK_NAME,
                slot = EngagementNotificationWorker.SLOT_MORNING,
                hour = prefs.morningHour,
                minute = prefs.morningMinute,
            )
        } else {
            wm.cancelUniqueWork(MORNING_WORK_NAME)
        }

        val anyNightType = prefs.nightNotificationsEnabled ||
            (prefs.featureNotificationsEnabled && !prefs.morningNotificationsEnabled)
        if (anyNightType) {
            scheduleSlot(
                context = context,
                workManager = wm,
                workName = NIGHT_WORK_NAME,
                slot = EngagementNotificationWorker.SLOT_NIGHT,
                hour = prefs.nightHour,
                minute = prefs.nightMinute,
            )
        } else {
            wm.cancelUniqueWork(NIGHT_WORK_NAME)
        }
    }

    fun cancelAll(context: Context) {
        val wm = WorkManager.getInstance(context)
        wm.cancelUniqueWork(LEGACY_UNIQUE_WORK_NAME)
        wm.cancelUniqueWork(MORNING_WORK_NAME)
        wm.cancelUniqueWork(NIGHT_WORK_NAME)
    }

    private fun scheduleSlot(
        context: Context,
        workManager: WorkManager,
        workName: String,
        slot: String,
        hour: Int,
        minute: Int,
    ) {
        val delayMs = RetentionPolicy.computeDelayToNextLocalTimeMs(
            nowMs = System.currentTimeMillis(),
            hour = hour,
            minute = minute,
        )
        val input = Data.Builder()
            .putString(EngagementNotificationWorker.KEY_SLOT, slot)
            .build()
        val request = OneTimeWorkRequestBuilder<EngagementNotificationWorker>()
            .setInitialDelay(delayMs, TimeUnit.MILLISECONDS)
            .setInputData(input)
            .build()
        workManager.enqueueUniqueWork(
            workName,
            ExistingWorkPolicy.REPLACE,
            request,
        )
        EngagementAnalytics.record(
            context = context,
            eventType = EngagementRepository.EVENT_SCHEDULED,
            category = slot.uppercase(),
        )
    }
}
