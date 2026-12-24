package com.example

import com.example.notifications.NotificationHelper
import com.example.ui.screens.isNonReplyableShortCode
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class NotificationsAndUiLogicTest {

    @Test
    fun shortCodeDetection_flagsAlphanumericSenderIds() {
        assertTrue(isNonReplyableShortCode("JX-620014-P"))
        assertTrue(isNonReplyableShortCode("AX-KOTAKB-S"))
        assertTrue(isNonReplyableShortCode("AD-AIRBIL-S"))
        assertTrue(isNonReplyableShortCode("INFO"))
    }

    @Test
    fun shortCodeDetection_allowsNumericPhoneNumbers() {
        assertFalse(isNonReplyableShortCode("+919876543210"))
        assertFalse(isNonReplyableShortCode("9876543210"))
        assertFalse(isNonReplyableShortCode("57273200"))
        assertFalse(isNonReplyableShortCode(null))
        assertFalse(isNonReplyableShortCode("   "))
    }

    @Test
    fun quietHours_handlesMidnightWrapAround() {
        assertTrue(NotificationHelper.isInQuietHours(22, 22, 8))
        assertTrue(NotificationHelper.isInQuietHours(23, 22, 8))
        assertTrue(NotificationHelper.isInQuietHours(0, 22, 8))
        assertTrue(NotificationHelper.isInQuietHours(7, 22, 8))
        assertFalse(NotificationHelper.isInQuietHours(8, 22, 8))
        assertFalse(NotificationHelper.isInQuietHours(14, 22, 8))
        assertFalse(NotificationHelper.isInQuietHours(21, 22, 8))
    }

    @Test
    fun quietHours_handlesSameDayRangeAndDisabled() {
        assertTrue(NotificationHelper.isInQuietHours(10, 9, 17))
        assertTrue(NotificationHelper.isInQuietHours(16, 9, 17))
        assertFalse(NotificationHelper.isInQuietHours(17, 9, 17))
        assertFalse(NotificationHelper.isInQuietHours(8, 9, 17))
        assertFalse(NotificationHelper.isInQuietHours(12, 8, 8))
    }

    @Test
    fun engagementEligibility_enforcesForegroundQuietHoursAndDailyCap() {
        val day1 = 2026358
        val day2 = 2026359
        val hourMs = 60L * 60L * 1000L
        val lastMs = 1_000_000_000L

        assertTrue(
            NotificationHelper.canPostDailyEngagement(
                currentDayKey = day2,
                lastPostedDayKey = day1,
                nowMs = lastMs + 24 * hourMs,
                lastPostedMs = lastMs,
                hourOfDay = 11,
                quietStartHour = 22,
                quietEndHour = 8,
                isAppInForeground = false,
            )
        )
        assertFalse(
            NotificationHelper.canPostDailyEngagement(
                currentDayKey = day2,
                lastPostedDayKey = day1,
                nowMs = lastMs + 24 * hourMs,
                lastPostedMs = lastMs,
                hourOfDay = 11,
                quietStartHour = 22,
                quietEndHour = 8,
                isAppInForeground = true,
            )
        )
        assertFalse(
            NotificationHelper.canPostDailyEngagement(
                currentDayKey = day2,
                lastPostedDayKey = day1,
                nowMs = lastMs + 24 * hourMs,
                lastPostedMs = lastMs,
                hourOfDay = 23,
                quietStartHour = 22,
                quietEndHour = 8,
                isAppInForeground = false,
            )
        )
        assertFalse(
            NotificationHelper.canPostDailyEngagement(
                currentDayKey = day1,
                lastPostedDayKey = day1,
                nowMs = lastMs + 24 * hourMs,
                lastPostedMs = lastMs,
                hourOfDay = 11,
                quietStartHour = 22,
                quietEndHour = 8,
                isAppInForeground = false,
            )
        )
        assertFalse(
            NotificationHelper.canPostDailyEngagement(
                currentDayKey = day2,
                lastPostedDayKey = day1,
                nowMs = lastMs + 10 * hourMs,
                lastPostedMs = lastMs,
                hourOfDay = 11,
                quietStartHour = 22,
                quietEndHour = 8,
                isAppInForeground = false,
            )
        )
    }

    @Test
    fun engagementTemplates_hasTenEntriesAndRotatesCleanly() {
        assertEquals(10, NotificationHelper.engagementTemplates.size)
        assertEquals(1, NotificationHelper.nextTemplateIndex(0))
        assertEquals(9, NotificationHelper.nextTemplateIndex(8))
        assertEquals(0, NotificationHelper.nextTemplateIndex(9))
        assertEquals(1, NotificationHelper.nextTemplateIndex(-1))
    }
}
