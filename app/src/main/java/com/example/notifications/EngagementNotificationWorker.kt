package com.example.notifications

import android.content.Context
import androidx.work.CoroutineWorker
import androidx.work.WorkerParameters
import com.example.data.PreferencesStore

/**
 * Executes either the Morning or Night local-time engagement notification slot,
 * then reschedules the next occurrence for the user's current time zone.
 */
class EngagementNotificationWorker(
    appContext: Context,
    params: WorkerParameters,
) : CoroutineWorker(appContext, params) {

    override suspend fun doWork(): Result {
        val slot = inputData.getString(KEY_SLOT) ?: SLOT_MORNING
        val isNight = slot == SLOT_NIGHT
        NotificationHelper.postScheduledSlotIfEligible(
            context = applicationContext,
            isNightSlot = isNight,
        )
        val prefs = PreferencesStore(applicationContext).load()
        EngagementScheduler.syncFromPreferences(applicationContext, prefs)
        return Result.success()
    }

    companion object {
        const val KEY_SLOT = "notif_slot"
        const val SLOT_MORNING = "morning"
        const val SLOT_NIGHT = "night"
    }
}
