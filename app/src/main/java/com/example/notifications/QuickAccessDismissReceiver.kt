package com.example.notifications

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent

/**
 * Records that the user manually swiped away the Quick Access notification so we do
 * not forcefully re-post it until the user toggles it off and back on in Settings.
 */
class QuickAccessDismissReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent?) {
        NotificationHelper.setQuickAccessDismissed(context, true)
    }
}
