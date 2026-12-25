package com.example.notifications

import android.content.Context
import android.os.Bundle
import com.example.analytics.AppAnalytics
import com.example.notifications.db.EngagementRepository
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch

/**
 * Privacy-safe engagement event recorder.
 * Stores anonymized counters locally in Room (zero SMS content, zero phone numbers,
 * zero recipient info) and forwards non-PII event metadata via [AppAnalytics].
 */
object EngagementAnalytics {

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    fun record(
        context: Context,
        eventType: String,
        category: String = "",
        notificationId: String = "",
    ) {
        val appContext = context.applicationContext
        scope.launch {
            runCatching {
                EngagementRepository(appContext).logEvent(eventType, category, notificationId)
            }
        }
        // AppAnalytics.logNotificationPreferencesChanged logs the canonical plural event to Firebase.
        if (eventType == EngagementRepository.EVENT_PREF_CHANGED) return
        val bundle = Bundle().apply {
            if (category.isNotBlank()) putString("notif_category", category.take(32))
            if (notificationId.isNotBlank()) putString("notif_id", notificationId.take(40))
        }
        AppAnalytics.logCustomEvent(appContext, eventType, bundle)
    }
}
