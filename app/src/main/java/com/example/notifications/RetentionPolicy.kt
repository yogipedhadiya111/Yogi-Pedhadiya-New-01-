package com.example.notifications

/**
 * Privacy-conscious retention & frequency rules.
 * Operates strictly on local app-open timestamps and notification interaction counts —
 * never reads private SMS contents, contacts, or phone numbers.
 */
object RetentionPolicy {

    const val MAX_DAILY_ENGAGEMENT_NOTIFICATIONS = 2
    private const val DAY_MS = 24L * 60L * 60L * 1000L
    private const val INACTIVE_THRESHOLD_MS = 3L * DAY_MS
    private const val FEATURE_COOLDOWN_MS = 3L * DAY_MS
    private const val IGNORED_BACKOFF_THRESHOLD = 3

    /**
     * Returns true if the user is considered inactive enough to receive a helpful
     * feature discovery tip instead of a routine greeting slot.
     */
    fun shouldSubstituteWithFeatureReminder(
        featureEnabled: Boolean,
        hasSpecialOccasionToday: Boolean,
        nowMs: Long,
        lastAppOpenMs: Long,
        lastFeaturePostedMs: Long,
    ): Boolean {
        if (!featureEnabled) return false
        if (hasSpecialOccasionToday) return false
        if (lastFeaturePostedMs > 0L && (nowMs - lastFeaturePostedMs) < FEATURE_COOLDOWN_MS) {
            return false
        }
        // If user has never recorded an open or has been away for 3+ days, allow a feature tip
        return lastAppOpenMs <= 0L || (nowMs - lastAppOpenMs) >= INACTIVE_THRESHOLD_MS
    }

    /**
     * Respects daily cap (max 2 total across Morning + Night + Feature),
     * backs off automatically when 3+ notifications are ignored in a row,
     * skips while app is in foreground, and honors quiet hours.
     */
    fun canPostSlotNotification(
        slotPostedToday: Boolean,
        totalPostedToday: Int,
        consecutiveIgnoredCount: Int,
        lastAnyPostedDayKey: Int,
        currentDayKey: Int,
        hourOfDay: Int,
        quietStartHour: Int,
        quietEndHour: Int,
        isAppInForeground: Boolean,
        isNightSlot: Boolean,
    ): Boolean {
        if (isAppInForeground) return false
        if (NotificationHelper.isInQuietHours(hourOfDay, quietStartHour, quietEndHour)) return false
        if (slotPostedToday) return false
        if (totalPostedToday >= MAX_DAILY_ENGAGEMENT_NOTIFICATIONS) return false

        // When repeatedly ignored (3+ times), pause night reminders and post at most every other day
        if (consecutiveIgnoredCount >= IGNORED_BACKOFF_THRESHOLD) {
            if (isNightSlot) return false
            if (lastAnyPostedDayKey > 0 && currentDayKey - lastAnyPostedDayKey < 2) return false
        }
        return true
    }

    /**
     * Computes delay in milliseconds until the next local occurrence of [hour]:[minute].
     */
    fun computeDelayToNextLocalTimeMs(
        nowMs: Long,
        hour: Int,
        minute: Int,
        timeZone: java.util.TimeZone = java.util.TimeZone.getDefault(),
    ): Long {
        val target = java.util.Calendar.getInstance(timeZone).apply {
            timeInMillis = nowMs
            set(java.util.Calendar.HOUR_OF_DAY, hour.coerceIn(0, 23))
            set(java.util.Calendar.MINUTE, minute.coerceIn(0, 59))
            set(java.util.Calendar.SECOND, 0)
            set(java.util.Calendar.MILLISECOND, 0)
            if (timeInMillis <= nowMs + 15_000L) {
                add(java.util.Calendar.DAY_OF_YEAR, 1)
            }
        }
        return (target.timeInMillis - nowMs).coerceAtLeast(15_000L)
    }
}
