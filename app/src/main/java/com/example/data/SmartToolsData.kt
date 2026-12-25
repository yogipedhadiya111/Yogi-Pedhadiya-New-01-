package com.example.data

import com.example.model.SmartTemplate

/**
 * 100% local, privacy-first Smart Tools shown when on-device Gemini Nano is unavailable
 * and optional cloud Gemini testing is disabled.
 * Zero network calls, zero AI API costs, and zero access to SMS/OTP/contact/bank data.
 */
object SmartToolsData {

    val quickReplies: List<String> = listOf(
        "Thanks, got it!",
        "I'll call you back soon.",
        "On my way now.",
        "Can we talk in 15 minutes?",
        "Please send the details here.",
        "Sounds good, see you then!",
    )

    val templates: List<SmartTemplate> = listOf(
        SmartTemplate(
            id = "tpl_late",
            category = "Quick Update",
            title = "Running slightly late",
            body = "Hi, I'm running about 10 minutes late. I'll reach as soon as possible. Thanks for waiting!",
        ),
        SmartTemplate(
            id = "tpl_meeting",
            category = "Work",
            title = "Confirm meeting",
            body = "Hello, confirming our meeting as scheduled. Let me know if you need to adjust the time.",
        ),
        SmartTemplate(
            id = "tpl_reschedule",
            category = "Work",
            title = "Politely reschedule",
            body = "Hi, something urgent came up. Could we move our chat to tomorrow at a convenient time?",
        ),
        SmartTemplate(
            id = "tpl_delivery",
            category = "Errands",
            title = "Delivery instructions",
            body = "Please call when you arrive at the main gate. If I miss the call, kindly leave it at reception.",
        ),
        SmartTemplate(
            id = "tpl_followup",
            category = "Personal",
            title = "Friendly follow-up",
            body = "Hey! Just checking in on our plan. Let me know whenever you get a chance to reply.",
        ),
        SmartTemplate(
            id = "tpl_thanks",
            category = "Personal",
            title = "Thank you note",
            body = "Thank you so much for your help today — really appreciate it!",
        ),
    )

    val categories: List<String> = templates.map { it.category }.distinct()

    fun filterTemplates(
        query: String,
        selectedCategory: String?,
        source: List<SmartTemplate> = templates,
    ): List<SmartTemplate> {
        val needle = query.trim().lowercase()
        return source.filter { tpl ->
            val matchesCategory = selectedCategory == null || tpl.category == selectedCategory
            val matchesQuery = needle.isEmpty() ||
                tpl.title.lowercase().contains(needle) ||
                tpl.body.lowercase().contains(needle) ||
                tpl.category.lowercase().contains(needle)
            matchesCategory && matchesQuery
        }
    }

    fun filterQuickReplies(
        query: String,
        source: List<String> = quickReplies,
    ): List<String> {
        val needle = query.trim().lowercase()
        if (needle.isEmpty()) return source
        return source.filter { it.lowercase().contains(needle) }
    }
}
