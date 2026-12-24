package com.example.notifications

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import com.example.data.PreferencesStore

/**
 * Restores optional Quick Access notification (only if enabled AND not manually dismissed)
 * and reschedules Morning/Night engagement slots after reboot, app update, or time/timezone change.
 */
class BootCompletedReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent?) {
        val action = intent?.action ?: return
        if (action != Intent.ACTION_BOOT_COMPLETED &&
            action != Intent.ACTION_MY_PACKAGE_REPLACED &&
            action != Intent.ACTION_TIMEZONE_CHANGED &&
            action != Intent.ACTION_TIME_CHANGED
        ) {
            return
        }
        val prefs = PreferencesStore(context).load()
        if (action == Intent.ACTION_BOOT_COMPLETED || action == Intent.ACTION_MY_PACKAGE_REPLACED) {
            if (prefs.quickAccessNotificationEnabled && !NotificationHelper.isQuickAccessDismissed(context)) {
                NotificationHelper.showOrCancelQuickAccess(
                    context = context,
                    enabled = true,
                    userToggledOn = false,
                )
            }
        }
        EngagementScheduler.syncFromPreferences(context, prefs)
    }
}
