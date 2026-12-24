package com.example.notifications

import java.util.Calendar

data class FestivalMatch(
    val idBase: String,
    val occasionName: String,
    val isIndian: Boolean,
)

/**
 * Year-aware calendar resolver for Indian Festivals (fixed + multi-year movable lunar/solar dates)
 * and International & Relationship Days (fixed + floating weekday rules like Mother's Day).
 */
object FestivalCalendar {

    private data class MonthDay(val month: Int, val day: Int)

    // Verified movable Indian festival dates per calendar year (2025..2030)
    private val MOVABLE_INDIAN_BY_YEAR: Map<Int, Map<String, MonthDay>> = mapOf(
        2025 to mapOf(
            "fest_maha_shivaratri" to MonthDay(2, 26),
            "fest_holi" to MonthDay(3, 14),
            "fest_eid_fitr" to MonthDay(3, 31),
            "fest_ram_navami" to MonthDay(4, 6),
            "fest_hanuman_jayanti" to MonthDay(4, 12),
            "fest_eid_adha" to MonthDay(6, 7),
            "fest_raksha_bandhan" to MonthDay(8, 9),
            "fest_janmashtami" to MonthDay(8, 16),
            "fest_ganesh_chaturthi" to MonthDay(8, 27),
            "fest_navratri" to MonthDay(9, 22),
            "fest_dussehra" to MonthDay(10, 2),
            "fest_dhanteras" to MonthDay(10, 18),
            "fest_diwali" to MonthDay(10, 20),
            "fest_gujarati_new_year" to MonthDay(10, 22),
            "fest_bhai_dooj" to MonthDay(10, 23),
            "fest_guru_nanak_jayanti" to MonthDay(11, 5),
        ),
        2026 to mapOf(
            "fest_maha_shivaratri" to MonthDay(2, 15),
            "fest_holi" to MonthDay(3, 4),
            "fest_eid_fitr" to MonthDay(3, 20),
            "fest_ram_navami" to MonthDay(3, 26),
            "fest_hanuman_jayanti" to MonthDay(4, 2),
            "fest_eid_adha" to MonthDay(5, 27),
            "fest_raksha_bandhan" to MonthDay(8, 28),
            "fest_janmashtami" to MonthDay(9, 4),
            "fest_ganesh_chaturthi" to MonthDay(9, 14),
            "fest_navratri" to MonthDay(10, 11),
            "fest_dussehra" to MonthDay(10, 20),
            "fest_dhanteras" to MonthDay(11, 6),
            "fest_diwali" to MonthDay(11, 8),
            "fest_gujarati_new_year" to MonthDay(11, 10),
            "fest_bhai_dooj" to MonthDay(11, 11),
            "fest_guru_nanak_jayanti" to MonthDay(11, 24),
        ),
        2027 to mapOf(
            "fest_maha_shivaratri" to MonthDay(3, 6),
            "fest_holi" to MonthDay(3, 22),
            "fest_eid_fitr" to MonthDay(3, 10),
            "fest_ram_navami" to MonthDay(4, 15),
            "fest_hanuman_jayanti" to MonthDay(4, 20),
            "fest_eid_adha" to MonthDay(5, 17),
            "fest_raksha_bandhan" to MonthDay(8, 17),
            "fest_janmashtami" to MonthDay(8, 25),
            "fest_ganesh_chaturthi" to MonthDay(9, 4),
            "fest_navratri" to MonthDay(9, 30),
            "fest_dussehra" to MonthDay(10, 9),
            "fest_dhanteras" to MonthDay(10, 27),
            "fest_diwali" to MonthDay(10, 29),
            "fest_gujarati_new_year" to MonthDay(10, 30),
            "fest_bhai_dooj" to MonthDay(10, 31),
            "fest_guru_nanak_jayanti" to MonthDay(11, 14),
        ),
        2028 to mapOf(
            "fest_maha_shivaratri" to MonthDay(2, 23),
            "fest_holi" to MonthDay(3, 11),
            "fest_eid_fitr" to MonthDay(2, 27),
            "fest_ram_navami" to MonthDay(4, 3),
            "fest_hanuman_jayanti" to MonthDay(4, 9),
            "fest_eid_adha" to MonthDay(5, 5),
            "fest_raksha_bandhan" to MonthDay(8, 5),
            "fest_janmashtami" to MonthDay(8, 13),
            "fest_ganesh_chaturthi" to MonthDay(8, 23),
            "fest_navratri" to MonthDay(9, 19),
            "fest_dussehra" to MonthDay(9, 28),
            "fest_dhanteras" to MonthDay(10, 15),
            "fest_diwali" to MonthDay(10, 17),
            "fest_gujarati_new_year" to MonthDay(10, 18),
            "fest_bhai_dooj" to MonthDay(10, 19),
            "fest_guru_nanak_jayanti" to MonthDay(11, 2),
        ),
        2029 to mapOf(
            "fest_maha_shivaratri" to MonthDay(2, 11),
            "fest_holi" to MonthDay(3, 1),
            "fest_eid_fitr" to MonthDay(2, 15),
            "fest_ram_navami" to MonthDay(3, 23),
            "fest_hanuman_jayanti" to MonthDay(3, 29),
            "fest_eid_adha" to MonthDay(4, 24),
            "fest_raksha_bandhan" to MonthDay(8, 24),
            "fest_janmashtami" to MonthDay(9, 1),
            "fest_ganesh_chaturthi" to MonthDay(9, 11),
            "fest_navratri" to MonthDay(10, 8),
            "fest_dussehra" to MonthDay(10, 17),
            "fest_dhanteras" to MonthDay(11, 3),
            "fest_diwali" to MonthDay(11, 5),
            "fest_gujarati_new_year" to MonthDay(11, 6),
            "fest_bhai_dooj" to MonthDay(11, 7),
            "fest_guru_nanak_jayanti" to MonthDay(11, 21),
        ),
        2030 to mapOf(
            "fest_maha_shivaratri" to MonthDay(3, 2),
            "fest_holi" to MonthDay(3, 19),
            "fest_eid_fitr" to MonthDay(2, 5),
            "fest_ram_navami" to MonthDay(4, 11),
            "fest_hanuman_jayanti" to MonthDay(4, 17),
            "fest_eid_adha" to MonthDay(4, 14),
            "fest_raksha_bandhan" to MonthDay(8, 13),
            "fest_janmashtami" to MonthDay(8, 21),
            "fest_ganesh_chaturthi" to MonthDay(9, 1),
            "fest_navratri" to MonthDay(9, 27),
            "fest_dussehra" to MonthDay(10, 6),
            "fest_dhanteras" to MonthDay(10, 24),
            "fest_diwali" to MonthDay(10, 26),
            "fest_gujarati_new_year" to MonthDay(10, 27),
            "fest_bhai_dooj" to MonthDay(10, 28),
            "fest_guru_nanak_jayanti" to MonthDay(11, 10),
        ),
    )

    private val DISPLAY_NAMES: Map<String, String> = mapOf(
        "fest_makar_sankranti" to "Makar Sankranti",
        "fest_republic_day" to "Republic Day",
        "fest_maha_shivaratri" to "Maha Shivaratri",
        "fest_holi" to "Holi",
        "fest_ram_navami" to "Ram Navami",
        "fest_hanuman_jayanti" to "Hanuman Jayanti",
        "fest_eid_fitr" to "Eid al-Fitr",
        "fest_eid_adha" to "Eid al-Adha",
        "fest_raksha_bandhan" to "Raksha Bandhan",
        "fest_independence_day" to "Independence Day",
        "fest_janmashtami" to "Janmashtami",
        "fest_ganesh_chaturthi" to "Ganesh Chaturthi",
        "fest_navratri" to "Navratri",
        "fest_dussehra" to "Dussehra",
        "fest_dhanteras" to "Dhanteras",
        "fest_diwali" to "Diwali",
        "fest_gujarati_new_year" to "Gujarati New Year",
        "fest_bhai_dooj" to "Bhai Dooj",
        "fest_guru_nanak_jayanti" to "Guru Nanak Jayanti",
        "intl_new_year" to "New Year's Day",
        "intl_rose_day" to "Rose Day",
        "intl_propose_day" to "Propose Day",
        "intl_chocolate_day" to "Chocolate Day",
        "intl_teddy_day" to "Teddy Day",
        "intl_promise_day" to "Promise Day",
        "intl_hug_day" to "Hug Day",
        "intl_kiss_day" to "Kiss Day",
        "intl_valentines_day" to "Valentine's Day",
        "intl_womens_day" to "International Women's Day",
        "intl_mothers_day" to "Mother's Day",
        "intl_fathers_day" to "Father's Day",
        "intl_friendship_day" to "Friendship Day",
        "intl_teachers_day" to "Teachers' Day",
        "intl_world_smile_day" to "World Smile Day",
        "intl_childrens_day" to "Children's Day",
        "intl_thanksgiving" to "Thanksgiving",
        "intl_christmas_eve" to "Christmas Eve",
        "intl_christmas_day" to "Christmas Day",
        "intl_new_years_eve" to "New Year's Eve",
    )

    fun findOccasionsForDate(
        year: Int,
        month: Int, // 1..12
        day: Int,   // 1..31
        includeIndian: Boolean,
        includeInternational: Boolean,
    ): List<FestivalMatch> {
        val matches = mutableListOf<FestivalMatch>()
        val today = MonthDay(month, day)

        if (includeIndian) {
            if (month == 1 && day == 14) matches.add(match("fest_makar_sankranti", true))
            if (month == 1 && day == 26) matches.add(match("fest_republic_day", true))
            if (month == 8 && day == 15) matches.add(match("fest_independence_day", true))

            MOVABLE_INDIAN_BY_YEAR[year]?.forEach { (id, md) ->
                if (md == today) {
                    matches.add(match(id, true))
                }
            }
        }

        if (includeInternational) {
            when (today) {
                MonthDay(1, 1) -> matches.add(match("intl_new_year", false))
                MonthDay(2, 7) -> matches.add(match("intl_rose_day", false))
                MonthDay(2, 8) -> matches.add(match("intl_propose_day", false))
                MonthDay(2, 9) -> matches.add(match("intl_chocolate_day", false))
                MonthDay(2, 10) -> matches.add(match("intl_teddy_day", false))
                MonthDay(2, 11) -> matches.add(match("intl_promise_day", false))
                MonthDay(2, 12) -> matches.add(match("intl_hug_day", false))
                MonthDay(2, 13) -> matches.add(match("intl_kiss_day", false))
                MonthDay(2, 14) -> matches.add(match("intl_valentines_day", false))
                MonthDay(3, 8) -> matches.add(match("intl_womens_day", false))
                MonthDay(9, 5) -> matches.add(match("intl_teachers_day", false))
                MonthDay(11, 14) -> matches.add(match("intl_childrens_day", false))
                MonthDay(12, 24) -> matches.add(match("intl_christmas_eve", false))
                MonthDay(12, 25) -> matches.add(match("intl_christmas_day", false))
                MonthDay(12, 31) -> matches.add(match("intl_new_years_eve", false))
            }

            if (month == 5 && day == nthWeekdayOfMonth(year, 5, Calendar.SUNDAY, 2)) {
                matches.add(match("intl_mothers_day", false))
            }
            if (month == 6 && day == nthWeekdayOfMonth(year, 6, Calendar.SUNDAY, 3)) {
                matches.add(match("intl_fathers_day", false))
            }
            if (month == 8 && day == nthWeekdayOfMonth(year, 8, Calendar.SUNDAY, 1)) {
                matches.add(match("intl_friendship_day", false))
            }
            if (month == 10 && day == nthWeekdayOfMonth(year, 10, Calendar.FRIDAY, 1)) {
                matches.add(match("intl_world_smile_day", false))
            }
            if (month == 11 && day == nthWeekdayOfMonth(year, 11, Calendar.THURSDAY, 4)) {
                matches.add(match("intl_thanksgiving", false))
            }
        }

        return matches
    }

    /**
     * Returns the day-of-month (1..31) for the [occurrence]-th [dayOfWeek] in [year]/[month1Based].
     */
    fun nthWeekdayOfMonth(year: Int, month1Based: Int, dayOfWeek: Int, occurrence: Int): Int {
        val cal = Calendar.getInstance().apply {
            clear()
            set(year, month1Based - 1, 1)
        }
        val firstDow = cal.get(Calendar.DAY_OF_WEEK)
        val delta = (dayOfWeek - firstDow + 7) % 7
        return 1 + delta + (occurrence - 1) * 7
    }

    private fun match(idBase: String, isIndian: Boolean): FestivalMatch =
        FestivalMatch(
            idBase = idBase,
            occasionName = DISPLAY_NAMES[idBase] ?: idBase,
            isIndian = isIndian,
        )
}
