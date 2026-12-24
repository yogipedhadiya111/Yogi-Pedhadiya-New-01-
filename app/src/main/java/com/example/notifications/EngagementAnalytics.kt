package com.example.notifications

import android.content.Context
import android.os.Bundle
import com.example.notifications.db.EngagementRepository
import com.google.firebase.analytics.FirebaseAnalytics
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch

/**
 * Privacy-safe engagement event recorder.
 * Always stores anonymized counters locally in Room (zero SMS content, zero phone numbers,
 * zero recipient info). Calls FirebaseAnalytics only as a non-PII event signal; actual cloud
 * collection continues to respect the manifest's `firebase_analytics_collection_enabled=false`.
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
        runCatching {
            val bundle = Bundle().apply {
                if (category.isNotBlank()) putString("notif_category", category)
                if (notificationId.isNotBlank()) putString("notif_id", notificationId)
            }
            FirebaseAnalytics.getInstance(appContext).logEvent(eventType, bundle)
        }
    }
}
