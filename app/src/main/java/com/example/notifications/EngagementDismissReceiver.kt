package com.example.notifications

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent

/**
 * Tracks dismissed engagement notifications so the retention policy can automatically
 * reduce notification frequency when alerts are repeatedly ignored.
 */
class EngagementDismissReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent?) {
        NotificationHelper.recordNotificationDismissed(context)
    }
}
