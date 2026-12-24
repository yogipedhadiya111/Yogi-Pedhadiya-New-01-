package com.example

import android.content.Context
import androidx.test.core.app.ApplicationProvider
import com.example.notifications.FestivalCalendar
import com.example.notifications.RetentionPolicy
import org.json.JSONObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.util.Calendar
import java.util.TimeZone

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class AnnualEngagementSystemTest {

    private fun loadRecords(): List<JSONObject> {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val raw = context.assets.open("greetings_database.json").bufferedReader().use { it.readText() }
        val root = JSONObject(raw)
        val arr = root.getJSONArray("records")
        return List(arr.length()) { idx -> arr.getJSONObject(idx) }
    }

    @Test
    fun greetingsDatabase_hasExactCountsUniqueContentAndScriptPurity() {
        val records = loadRecords()
        assertEquals("Expected 2,343 total templates across EN/HI/GU", 2343, records.size)

        val languages = listOf("en", "hi", "gu")
        val expectedCounts = mapOf(
            "MORNING" to 366,
            "NIGHT" to 366,
            "FESTIVAL_IN" to 19,
            "FESTIVAL_INTL" to 20,
            "FEATURE" to 10,
        )

        val ids = HashSet<String>()
        for (rec in records) {
            val id = rec.getString("id")
            assertTrue("Duplicate template id: $id", ids.add(id))
            assertTrue("Blank title for $id", rec.getString("title").isNotBlank())
            assertTrue("Blank message for $id", rec.getString("message").isNotBlank())
            assertTrue("Blank emoji for $id", rec.getString("emoji").isNotBlank())
        }

        for (lang in languages) {
            val langRecords = records.filter { it.getString("language") == lang }
            for ((cat, expected) in expectedCounts) {
                val subset = langRecords.filter { it.getString("category") == cat }
                assertEquals("Count mismatch for ($lang, $cat)", expected, subset.size)

                val uniqueTitles = subset.map { it.getString("title") }.toSet()
                val uniqueMessages = subset.map { it.getString("message") }.toSet()
                assertEquals("Duplicate titles in ($lang, $cat)", expected, uniqueTitles.size)
                assertEquals("Duplicate messages in ($lang, $cat)", expected, uniqueMessages.size)
            }

            // Leap year Feb 29 present in both MORNING and NIGHT
            assertTrue(
                "Missing Feb 29 MORNING for $lang",
                langRecords.any {
                    it.getString("category") == "MORNING" &&
                        it.getInt("month") == 2 &&
                        it.getInt("day") == 29
                },
            )
            assertTrue(
                "Missing Feb 29 NIGHT for $lang",
                langRecords.any {
                    it.getString("category") == "NIGHT" &&
                        it.getInt("month") == 2 &&
                        it.getInt("day") == 29
                },
            )

            // Script purity checks between Devanagari (hi) and Gujarati (gu)
            if (lang == "hi") {
                val gujaratiChars = langRecords.filter { rec ->
                    val text = rec.getString("title") + rec.getString("message") + rec.getString("occasionName")
                    text.any { it in '\u0A80'..'\u0AFF' }
                }
                assertTrue("Found Gujarati chars in Hindi templates: ${gujaratiChars.map { it.getString("id") }}", gujaratiChars.isEmpty())
            }
            if (lang == "gu") {
                val devanagariChars = langRecords.filter { rec ->
                    val text = rec.getString("title") + rec.getString("message") + rec.getString("occasionName")
                    text.any { it in '\u0900'..'\u097F' }
                }
                assertTrue("Found Devanagari chars in Gujarati templates: ${devanagariChars.map { it.getString("id") }}", devanagariChars.isEmpty())
            }
        }
    }

    @Test
    fun festivalCalendar_resolvesFixedAndMovableIndianFestivals2025To2030() {
        // Fixed Indian dates
        assertTrue(
            FestivalCalendar.findOccasionsForDate(2026, 1, 14, includeIndian = true, includeInternational = false)
                .any { it.idBase == "fest_makar_sankranti" },
        )
        assertTrue(
            FestivalCalendar.findOccasionsForDate(2026, 1, 26, includeIndian = true, includeInternational = false)
                .any { it.idBase == "fest_republic_day" },
        )
        assertTrue(
            FestivalCalendar.findOccasionsForDate(2026, 8, 15, includeIndian = true, includeInternational = false)
                .any { it.idBase == "fest_independence_day" },
        )

        // Movable Diwali across 2025..2030
        val expectedDiwali = mapOf(
            2025 to Pair(10, 20),
            2026 to Pair(11, 8),
            2027 to Pair(10, 29),
            2028 to Pair(10, 17),
            2029 to Pair(11, 5),
            2030 to Pair(10, 26),
        )
        expectedDiwali.forEach { (year, md) ->
            val found = FestivalCalendar.findOccasionsForDate(
                year = year,
                month = md.first,
                day = md.second,
                includeIndian = true,
                includeInternational = false,
            )
            assertTrue("Expected Diwali on $year-${md.first}-${md.second}", found.any { it.idBase == "fest_diwali" })
        }

        // Spot-check Holi, Eid al-Fitr, Navratri, Gujarati New Year
        assertTrue(
            FestivalCalendar.findOccasionsForDate(2026, 3, 4, true, false).any { it.idBase == "fest_holi" },
        )
        assertTrue(
            FestivalCalendar.findOccasionsForDate(2026, 3, 20, true, false).any { it.idBase == "fest_eid_fitr" },
        )
        assertTrue(
            FestivalCalendar.findOccasionsForDate(2026, 10, 11, true, false).any { it.idBase == "fest_navratri" },
        )
        assertTrue(
            FestivalCalendar.findOccasionsForDate(2026, 11, 10, true, false).any { it.idBase == "fest_gujarati_new_year" },
        )

        // Respects disabled Indian toggle
        assertTrue(
            FestivalCalendar.findOccasionsForDate(2026, 11, 8, includeIndian = false, includeInternational = false).isEmpty(),
        )
    }

    @Test
    fun festivalCalendar_resolvesFloatingInternationalDays() {
        // 2026 floating weekdays:
        // Mother's Day (2nd Sunday of May 2026) = May 10
        assertTrue(
            FestivalCalendar.findOccasionsForDate(2026, 5, 10, false, true).any { it.idBase == "intl_mothers_day" },
        )
        // Father's Day (3rd Sunday of June 2026) = June 21
        assertTrue(
            FestivalCalendar.findOccasionsForDate(2026, 6, 21, false, true).any { it.idBase == "intl_fathers_day" },
        )
        // Friendship Day (1st Sunday of August 2026) = August 2
        assertTrue(
            FestivalCalendar.findOccasionsForDate(2026, 8, 2, false, true).any { it.idBase == "intl_friendship_day" },
        )
        // World Smile Day (1st Friday of October 2026) = October 2
        assertTrue(
            FestivalCalendar.findOccasionsForDate(2026, 10, 2, false, true).any { it.idBase == "intl_world_smile_day" },
        )
        // Thanksgiving (4th Thursday of November 2026) = November 26
        assertTrue(
            FestivalCalendar.findOccasionsForDate(2026, 11, 26, false, true).any { it.idBase == "intl_thanksgiving" },
        )

        // Fixed New Year's Day & Christmas
        assertTrue(
            FestivalCalendar.findOccasionsForDate(2026, 1, 1, false, true).any { it.idBase == "intl_new_year" },
        )
        assertTrue(
            FestivalCalendar.findOccasionsForDate(2026, 12, 25, false, true).any { it.idBase == "intl_christmas_day" },
        )
    }

    @Test
    fun retentionPolicy_enforcesDailyCapForegroundQuietHoursAndDuplicatePrevention() {
        // Normal allowed case
        assertTrue(
            RetentionPolicy.canPostSlotNotification(
                slotPostedToday = false,
                totalPostedToday = 0,
                consecutiveIgnoredCount = 0,
                lastAnyPostedDayKey = 20261223,
                currentDayKey = 20261224,
                hourOfDay = 9,
                quietStartHour = 22,
                quietEndHour = 7,
                isAppInForeground = false,
                isNightSlot = false,
            ),
        )

        // Blocked when already posted this slot
        assertFalse(
            RetentionPolicy.canPostSlotNotification(
                slotPostedToday = true,
                totalPostedToday = 1,
                consecutiveIgnoredCount = 0,
                lastAnyPostedDayKey = 20261224,
                currentDayKey = 20261224,
                hourOfDay = 9,
                quietStartHour = 22,
                quietEndHour = 7,
                isAppInForeground = false,
                isNightSlot = false,
            ),
        )

        // Blocked at daily cap (2)
        assertFalse(
            RetentionPolicy.canPostSlotNotification(
                slotPostedToday = false,
                totalPostedToday = RetentionPolicy.MAX_DAILY_ENGAGEMENT_NOTIFICATIONS,
                consecutiveIgnoredCount = 0,
                lastAnyPostedDayKey = 20261224,
                currentDayKey = 20261224,
                hourOfDay = 21,
                quietStartHour = 22,
                quietEndHour = 7,
                isAppInForeground = false,
                isNightSlot = true,
            ),
        )

        // Blocked when foreground
        assertFalse(
            RetentionPolicy.canPostSlotNotification(
                slotPostedToday = false,
                totalPostedToday = 0,
                consecutiveIgnoredCount = 0,
                lastAnyPostedDayKey = 0,
                currentDayKey = 20261224,
                hourOfDay = 9,
                quietStartHour = 22,
                quietEndHour = 7,
                isAppInForeground = true,
                isNightSlot = false,
            ),
        )

        // Blocked during quiet hours
        assertFalse(
            RetentionPolicy.canPostSlotNotification(
                slotPostedToday = false,
                totalPostedToday = 0,
                consecutiveIgnoredCount = 0,
                lastAnyPostedDayKey = 0,
                currentDayKey = 20261224,
                hourOfDay = 23,
                quietStartHour = 22,
                quietEndHour = 7,
                isAppInForeground = false,
                isNightSlot = true,
            ),
        )

        // Backoff after 3+ consecutive dismissals: pauses night slot & limits morning to every other day
        assertFalse(
            RetentionPolicy.canPostSlotNotification(
                slotPostedToday = false,
                totalPostedToday = 0,
                consecutiveIgnoredCount = 3,
                lastAnyPostedDayKey = 20261222,
                currentDayKey = 20261224,
                hourOfDay = 21,
                quietStartHour = 22,
                quietEndHour = 7,
                isAppInForeground = false,
                isNightSlot = true,
            ),
        )
        assertFalse(
            RetentionPolicy.canPostSlotNotification(
                slotPostedToday = false,
                totalPostedToday = 0,
                consecutiveIgnoredCount = 3,
                lastAnyPostedDayKey = 20261223,
                currentDayKey = 20261224,
                hourOfDay = 8,
                quietStartHour = 22,
                quietEndHour = 7,
                isAppInForeground = false,
                isNightSlot = false,
            ),
        )
        assertTrue(
            RetentionPolicy.canPostSlotNotification(
                slotPostedToday = false,
                totalPostedToday = 0,
                consecutiveIgnoredCount = 3,
                lastAnyPostedDayKey = 20261222,
                currentDayKey = 20261224,
                hourOfDay = 8,
                quietStartHour = 22,
                quietEndHour = 7,
                isAppInForeground = false,
                isNightSlot = false,
            ),
        )
    }

    @Test
    fun retentionPolicy_substitutesFeatureTipsOnlyForInactiveUsersWithoutOccasion() {
        val dayMs = 24L * 60L * 60L * 1000L
        val now = 100L * dayMs

        // Inactive 4 days, no occasion, no recent feature tip -> true
        assertTrue(
            RetentionPolicy.shouldSubstituteWithFeatureReminder(
                featureEnabled = true,
                hasSpecialOccasionToday = false,
                nowMs = now,
                lastAppOpenMs = now - 4 * dayMs,
                lastFeaturePostedMs = 0L,
            ),
        )

        // Active user (opened 1 day ago) -> false
        assertFalse(
            RetentionPolicy.shouldSubstituteWithFeatureReminder(
                featureEnabled = true,
                hasSpecialOccasionToday = false,
                nowMs = now,
                lastAppOpenMs = now - 1 * dayMs,
                lastFeaturePostedMs = 0L,
            ),
        )

        // Festival / personal occasion takes priority -> false
        assertFalse(
            RetentionPolicy.shouldSubstituteWithFeatureReminder(
                featureEnabled = true,
                hasSpecialOccasionToday = true,
                nowMs = now,
                lastAppOpenMs = now - 5 * dayMs,
                lastFeaturePostedMs = 0L,
            ),
        )

        // Cooldown active (posted 2 days ago) -> false
        assertFalse(
            RetentionPolicy.shouldSubstituteWithFeatureReminder(
                featureEnabled = true,
                hasSpecialOccasionToday = false,
                nowMs = now,
                lastAppOpenMs = now - 5 * dayMs,
                lastFeaturePostedMs = now - 2 * dayMs,
            ),
        )
    }

    @Test
    fun retentionPolicy_computesLocalTimezoneDelayWithNextDayRollover() {
        val tz = TimeZone.getTimeZone("Asia/Kolkata")
        val cal = Calendar.getInstance(tz).apply {
            clear()
            set(2026, Calendar.DECEMBER, 24, 7, 30, 0)
        }
        val sameDayDelay = RetentionPolicy.computeDelayToNextLocalTimeMs(cal.timeInMillis, 8, 0, tz)
        assertEquals(30L * 60L * 1000L, sameDayDelay)

        cal.set(Calendar.HOUR_OF_DAY, 8)
        cal.set(Calendar.MINUTE, 30)
        val nextDayDelay = RetentionPolicy.computeDelayToNextLocalTimeMs(cal.timeInMillis, 8, 0, tz)
        assertEquals(23L * 60L * 60L * 1000L + 30L * 60L * 1000L, nextDayDelay)
    }
}
