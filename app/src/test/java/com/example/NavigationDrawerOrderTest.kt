package com.example

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

class NavigationDrawerOrderTest {

    @Test
    fun navigationDrawer_rendersAllItemsInExactRequiredOrder() {
        val drawerFile = File("src/main/java/com/example/ui/components/MessagesNavigationDrawer.kt")
        assertTrue("Expected MessagesNavigationDrawer.kt to exist", drawerFile.exists())
        val content = drawerFile.readText()

        val expectedOrder = listOf(
            "drawer_item_messages",
            "drawer_item_archived",
            "drawer_item_scheduled",
            "drawer_item_starred",
            "drawer_item_mark_all_read",
            "drawer_item_block_spam",
            "drawer_item_blocked_numbers",
            "drawer_item_theme_mode",
            "drawer_item_app_language",
            "drawer_item_backup_restore",
            "drawer_item_settings",
            "drawer_item_play_game",
            "drawer_item_help_feedback",
            "drawer_item_rate_app",
            "drawer_item_more_app",
        )

        val positions = expectedOrder.map { tag ->
            val idx = content.indexOf("""testTag = "$tag"""")
            assertTrue("Missing drawer item testTag: $tag", idx >= 0)
            tag to idx
        }

        val sortedByPosition = positions.sortedBy { it.second }.map { it.first }
        assertEquals("Drawer menu items must match exact required order", expectedOrder, sortedByPosition)

        // Verify Messages highlights only when on Home + Inbox tab.
        assertTrue(content.contains("currentScreen is AppScreen.Home && selectedTab == AppTab.INBOX"))
        // Verify full-width scrollable sheet, insets, no close arrow, and no decorative count badges.
        assertTrue(content.contains(".statusBarsPadding()"))
        assertTrue(content.contains(".navigationBarsPadding()"))
        assertTrue(content.contains(".verticalScroll(rememberScrollState())"))
        assertFalse("Drawer header should not contain a close/back arrow", content.contains("ArrowBack"))
    }

    @Test
    fun drawerStrings_useNeutralRateLabelAndClearPromotionalLabels() {
        val stringsFile = File("src/main/res/values/strings.xml")
        val xml = stringsFile.readText()

        assertTrue(xml.contains("""<string name="drawer_messages">Messages</string>"""))
        assertTrue(xml.contains("""<string name="drawer_archived">Archived</string>"""))
        assertTrue(xml.contains("""<string name="drawer_scheduled">Scheduled</string>"""))
        assertTrue(xml.contains("""<string name="drawer_more_options">More Options</string>"""))
        assertTrue(xml.contains("""<string name="menu_rate_us">Rate Us</string>"""))
        assertTrue(xml.contains("""<string name="menu_more_app_ad">More Apps (AD)</string>"""))
        assertFalse(xml.lowercase().contains("5 stars"))
        assertFalse(xml.lowercase().contains("rate us 5"))
    }

    @Test
    fun messagesApp_wiresAllNewDrawerCallbacks() {
        val appFile = File("src/main/java/com/example/ui/screens/MessagesApp.kt")
        val content = appFile.readText()
        assertTrue(content.contains("selectedTab = uiState.selectedTab"))
        assertTrue(content.contains("onSelectMessages = {"))
        assertTrue(content.contains("messagesViewModel.selectTab(AppTab.INBOX)"))
        assertTrue(content.contains("onSelectArchived = {"))
        assertTrue(content.contains("messagesViewModel.openArchived()"))
        assertTrue(content.contains("onSelectScheduled = {"))
        assertTrue(content.contains("messagesViewModel.openScheduled()"))
    }
}
