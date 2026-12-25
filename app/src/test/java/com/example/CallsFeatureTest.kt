package com.example

import com.example.calls.CallDateBucket
import com.example.calls.CallDirection
import com.example.calls.CallLogItem
import com.example.calls.CallLogRepository
import com.example.calls.CallScreeningHelper
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config
import java.util.Calendar
import java.util.Locale
import java.util.TimeZone

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class CallsFeatureTest {

    private val utc = TimeZone.getTimeZone("UTC")

    private fun utcMillis(year: Int, monthZeroBased: Int, day: Int, hour: Int, minute: Int): Long {
        return Calendar.getInstance(utc).apply {
            set(year, monthZeroBased, day, hour, minute, 0)
            set(Calendar.MILLISECOND, 0)
        }.timeInMillis
    }

    @Test
    fun collapseRepeatedCalls_groupsConsecutiveSameCallerAndDay() {
        val now = utcMillis(2026, Calendar.DECEMBER, 25, 15, 0)
        val raw = listOf(
            CallLogItem("1", "Alex", "+15551234567", CallDirection.OUTGOING, utcMillis(2026, Calendar.DECEMBER, 25, 14, 0), hasContactName = true),
            CallLogItem("2", "Alex", "555-123-4567", CallDirection.INCOMING, utcMillis(2026, Calendar.DECEMBER, 25, 13, 30), hasContactName = true),
            CallLogItem("3", "Alex", "+15551234567", CallDirection.MISSED, utcMillis(2026, Calendar.DECEMBER, 25, 12, 0), hasContactName = true),
            CallLogItem("4", "Alex", "+15551234567", CallDirection.MISSED, utcMillis(2026, Calendar.DECEMBER, 25, 11, 0), hasContactName = true),
        )

        val collapsed = CallLogRepository.collapseRepeatedCalls(raw, nowMillis = now, timeZone = utc)
        assertEquals(2, collapsed.size)
        assertEquals(CallDirection.OUTGOING, collapsed[0].direction)
        assertEquals(2, collapsed[0].repeatedCount)
        assertEquals(CallDirection.MISSED, collapsed[1].direction)
        assertEquals(2, collapsed[1].repeatedCount)
    }

    @Test
    fun groupCallsByDate_ordersTodayYesterdayOlder() {
        val now = utcMillis(2026, Calendar.DECEMBER, 25, 15, 0)
        val entries = listOf(
            CallLogItem("old", "Sam", "+15550001111", CallDirection.OUTGOING, utcMillis(2026, Calendar.DECEMBER, 19, 10, 0), hasContactName = true),
            CallLogItem("yest", "Taylor", "+15550002222", CallDirection.MISSED, utcMillis(2026, Calendar.DECEMBER, 24, 19, 30), hasContactName = true),
            CallLogItem("today", "Jordan", "+15550003333", CallDirection.INCOMING, utcMillis(2026, Calendar.DECEMBER, 25, 9, 15), hasContactName = true),
        )

        val groups = CallLogRepository.groupCallsByDate(entries, nowMillis = now, timeZone = utc)
        assertEquals(
            listOf(CallDateBucket.TODAY, CallDateBucket.YESTERDAY, CallDateBucket.OLDER),
            groups.map { it.bucket },
        )
        assertEquals("today", groups[0].items.single().id)
        assertEquals("yest", groups[1].items.single().id)
        assertEquals("old", groups[2].items.single().id)
    }

    @Test
    fun filterCalls_matchesNameAndFormattedDigits() {
        val entries = listOf(
            CallLogItem("1", "Jordan Lee", "+1 (555) 234-5678", CallDirection.INCOMING, 1000L, hasContactName = true),
            CallLogItem("2", "+15559990000", "+15559990000", CallDirection.OUTGOING, 900L, hasContactName = false),
        )

        assertEquals(listOf("1"), CallLogRepository.filterCalls(entries, "jordan").map { it.id })
        assertEquals(listOf("1"), CallLogRepository.filterCalls(entries, "2345678").map { it.id })
        assertEquals(listOf("2"), CallLogRepository.filterCalls(entries, "9990").map { it.id })
        assertEquals(2, CallLogRepository.filterCalls(entries, "   ").size)
    }

    @Test
    fun formatCallTimestamp_formatsTodayWeekAndOlderProperly() {
        val now = utcMillis(2026, Calendar.DECEMBER, 25, 15, 0)
        val today = CallLogRepository.formatCallTimestamp(
            utcMillis(2026, Calendar.DECEMBER, 25, 9, 5),
            nowMillis = now,
            locale = Locale.US,
            timeZone = utc,
        )
        assertEquals("9:05 AM", today)

        val thisWeek = CallLogRepository.formatCallTimestamp(
            utcMillis(2026, Calendar.DECEMBER, 23, 8, 50),
            nowMillis = now,
            locale = Locale.US,
            timeZone = utc,
        )
        assertTrue(thisWeek.contains("Wed • 8:50 AM"))

        val older = CallLogRepository.formatCallTimestamp(
            utcMillis(2026, Calendar.DECEMBER, 14, 19, 41),
            nowMillis = now,
            locale = Locale.US,
            timeZone = utc,
        )
        assertEquals("Dec 14 • 7:41 PM", older)
    }

    @Test
    fun loadRecentCalls_returnsEmptyWithoutRoleAndPermission() {
        val context = RuntimeEnvironment.getApplication()
        assertFalse(CallScreeningHelper.canReadCallHistoryNow(context))
        val result = CallLogRepository.loadRecentCalls(context)
        assertTrue(result.isSuccess)
        assertTrue(result.getOrThrow().isEmpty())
    }
}
