package com.example

import com.example.data.SmartToolsData
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class SmartToolsFilterTest {

    @Test
    fun categories_preserveUniqueOrderFromTemplates() {
        assertEquals(
            listOf("Quick Update", "Work", "Errands", "Personal"),
            SmartToolsData.categories,
        )
    }

    @Test
    fun filterTemplates_byCategoryAndQuery() {
        val all = SmartToolsData.filterTemplates(query = "", selectedCategory = null)
        assertEquals(SmartToolsData.templates.size, all.size)

        val work = SmartToolsData.filterTemplates(query = "", selectedCategory = "Work")
        assertTrue(work.isNotEmpty())
        assertTrue(work.all { it.category == "Work" })

        val delivery = SmartToolsData.filterTemplates(query = "RECEPTION", selectedCategory = null)
        assertEquals(listOf("tpl_delivery"), delivery.map { it.id })

        val combinedMismatch = SmartToolsData.filterTemplates(query = "meeting", selectedCategory = "Errands")
        assertTrue(combinedMismatch.isEmpty())
    }

    @Test
    fun filterQuickReplies_caseInsensitiveMatch() {
        val all = SmartToolsData.filterQuickReplies("   ")
        assertEquals(SmartToolsData.quickReplies.size, all.size)

        val matches = SmartToolsData.filterQuickReplies("15 MINUTES")
        assertEquals(listOf("Can we talk in 15 minutes?"), matches)

        val none = SmartToolsData.filterQuickReplies("xyznonexistent")
        assertTrue(none.isEmpty())
    }
}
