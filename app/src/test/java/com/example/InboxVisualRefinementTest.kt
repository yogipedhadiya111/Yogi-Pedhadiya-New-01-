package com.example

import com.example.ui.screens.formatUnreadBadgeCount
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File
import javax.xml.parsers.DocumentBuilderFactory

/**
 * Regression checks for the Inbox visual refinement and MessaFlow V3 compose FAB glyph.
 */
class InboxVisualRefinementTest {

    private fun projectFile(relativePath: String): File {
        val candidates = listOf(
            File(relativePath),
            File("../$relativePath"),
        )
        return candidates.firstOrNull { it.exists() }
            ?: error("Could not locate project file: $relativePath (cwd=${File(".").absolutePath})")
    }

    @Test
    fun composeGlyphV3_isStandaloneEvenOddWhiteBubbleWithTwoContours() {
        val file = projectFile("app/src/main/res/drawable/ic_compose_messaflow_v3.xml")
        val content = file.readText()

        assertFalse("Compose glyph must not use gradients", content.contains("<gradient", ignoreCase = true))
        assertFalse("Compose glyph must not embed bitmaps", content.contains("<bitmap", ignoreCase = true))
        assertFalse("Compose glyph must not contain cyan accent hex", Regex("#[0-9A-Fa-f]{0,2}00[BCEFbcef][0-9A-Fa-f]{2}|#[0-9A-Fa-f]{0,2}22[Dd][0-9A-Fa-f]{2}|#[0-9A-Fa-f]{0,2}06[Bb]6[Dd]4").containsMatchIn(content))

        val doc = DocumentBuilderFactory.newInstance().newDocumentBuilder().parse(file)
        val root = doc.documentElement
        assertEquals("vector", root.tagName)
        assertEquals("32dp", root.getAttribute("android:width"))
        assertEquals("32dp", root.getAttribute("android:height"))
        assertEquals("32", root.getAttribute("android:viewportWidth"))
        assertEquals("32", root.getAttribute("android:viewportHeight"))

        val paths = doc.getElementsByTagName("path")
        assertEquals("Standalone compose glyph should contain a single evenOdd path", 1, paths.length)
        val pathEl = paths.item(0) as org.w3c.dom.Element
        assertEquals("#FFFFFFFF", pathEl.getAttribute("android:fillColor"))
        assertEquals("evenOdd", pathEl.getAttribute("android:fillType"))

        val pathData = pathEl.getAttribute("android:pathData")
        val contourStarts = Regex("""\bM\s""").findAll(pathData).count()
        assertEquals("Expected bubble outer contour + M-wave inner cutout", 2, contourStarts)

        val coords = Regex("""(-?\d+(?:\.\d+)?),(-?\d+(?:\.\d+)?)""").findAll(pathData)
            .map { it.groupValues[1].toDouble() to it.groupValues[2].toDouble() }
            .toList()
        assertTrue("Path data must have coordinates", coords.isNotEmpty())
        val minX = coords.minOf { it.first }
        val maxX = coords.maxOf { it.first }
        val minY = coords.minOf { it.second }
        val maxY = coords.maxOf { it.second }
        assertTrue("Glyph must stay inside viewport horizontally: [$minX, $maxX]", minX >= 0.5 && maxX <= 31.5)
        assertTrue("Glyph must stay inside viewport vertically: [$minY, $maxY]", minY >= 0.5 && maxY <= 31.5)
        assertTrue("Glyph optical width should fill most of 32dp viewport: ${maxX - minX}", (maxX - minX) in 28.0..31.0)
    }

    @Test
    fun launcherV3AndNotificationIcons_remainIntact() {
        val launcherFg = projectFile("app/src/main/res/drawable/ic_launcher_foreground.xml").readText()
        assertTrue("Launcher V3 foreground must remain 108dp vector", launcherFg.contains("android:width=\"108dp\""))
        assertTrue("Launcher V3 foreground must keep evenOdd white bubble", launcherFg.contains("android:fillType=\"evenOdd\""))
        assertTrue("Launcher V3 foreground must keep white fill", launcherFg.contains("#FFFFFFFF"))

        val notifIcon = projectFile("app/src/main/res/drawable/ic_notif_messaflow.xml").readText()
        assertTrue("Notification icon must remain 24dp vector", notifIcon.contains("android:width=\"24dp\""))
        assertTrue("Notification icon must remain monochrome white", notifIcon.contains("#FFFFFFFF"))
    }

    @Test
    fun messagesApp_wiresBrandedComposeFabAndMeasuredInsets() {
        val content = projectFile("app/src/main/java/com/example/ui/screens/MessagesApp.kt").readText()

        assertTrue("Compose FAB must use ic_compose_messaflow_v3", content.contains("R.drawable.ic_compose_messaflow_v3"))
        assertTrue("Compose FAB icon must preserve cutout with Color.Unspecified", content.contains("tint = Color.Unspecified"))
        assertTrue("Compose FAB must use 18dp corner radius", content.contains("RoundedCornerShape(18.dp)"))
        assertTrue("Compose FAB must keep accessible contentDescription", content.contains("R.string.compose_new_message"))
        assertTrue("Compose FAB must keep compose_fab testTag", content.contains("testTag(\"compose_fab\")"))
        assertTrue("Compose FAB must adapt size on small phones", content.contains("val isSmallPhone = maxWidth < 360.dp"))
        assertTrue("InboxScreen must receive measured bottomOverlayPadding", content.contains("bottomOverlayPadding ="))
        assertFalse("Old generic ChatBubble icon should be removed from MessagesApp", content.contains("Icons.Rounded.ChatBubble"))
    }

    @Test
    fun inboxScreen_enforcesRowHierarchyDividersRtlAndNoReadContactsPermission() {
        val inbox = projectFile("app/src/main/java/com/example/ui/screens/InboxScreen.kt").readText()
        val manifest = projectFile("app/src/main/AndroidManifest.xml").readText()

        assertTrue("ConversationRow must use >=72dp flexible min height", inbox.contains(".heightIn(min = 72.dp)"))
        assertTrue("ConversationRow must use 44dp avatar", inbox.contains("size = 44.dp"))
        assertTrue("Sender/preview must preserve content-based RTL direction", inbox.contains("TextDirection.Content"))
        assertTrue("Timestamp must remain LTR", inbox.contains("TextDirection.Ltr"))
        assertTrue("Row dividers must be inset past avatar", inbox.contains("padding(start = 74.dp, end = 16.dp)"))
        assertTrue("Unread dot/badge must have test tags", inbox.contains("unread_badge_") && inbox.contains("unread_dot_"))
        assertTrue("Inbox header must expose optional Remove Ads action", inbox.contains("inbox_remove_ads_button"))
        assertTrue("InboxScreen must accept bottomOverlayPadding", inbox.contains("bottomOverlayPadding: Dp = 0.dp"))
        assertFalse("Must not request READ_CONTACTS permission", manifest.contains("android.permission.READ_CONTACTS"))
    }

    @Test
    fun formatUnreadBadgeCount_handlesSingleMultipleAndOverflow() {
        assertNull(formatUnreadBadgeCount(0))
        assertNull(formatUnreadBadgeCount(-3))
        assertNull(formatUnreadBadgeCount(1))
        assertEquals("2", formatUnreadBadgeCount(2))
        assertEquals("9", formatUnreadBadgeCount(9))
        assertEquals("99", formatUnreadBadgeCount(99))
        assertEquals("99+", formatUnreadBadgeCount(100))
        assertEquals("99+", formatUnreadBadgeCount(1250))
    }
}
