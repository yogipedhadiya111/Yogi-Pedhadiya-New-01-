package com.example.notifications

import android.Manifest
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.graphics.BitmapFactory
import android.os.Build
import android.widget.RemoteViews
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import com.example.MainActivity
import com.example.R
import com.example.data.PreferencesStore
import com.example.model.AppLanguage
import com.example.notifications.db.EngagementRepository
import com.example.notifications.db.EngagementTemplateEntity
import com.example.notifications.db.PersonalOccasionEntity
import java.util.Calendar

data class EngagementTemplate(
    val titleRes: Int,
    val bodyRes: Int,
    val targetAction: String,
)

/**
 * Central manager for MessaFlow's notification systems:
 * 1. Optional Quick Access shortcut notification (RemoteViews, no foreground service).
 * 2. 365-Day Smart Engagement System backed by the offline Room database (EN/HI/GU):
 *    - Good Morning (366 unique incl. Feb 29)
 *    - Good Night (366 unique incl. Feb 29)
 *    - 19 Indian Festivals + 20 International & Relationship Days (multi-year accurate)
 *    - Personal Occasions (birthdays, anniversaries, user-created dates)
 *    - 10 Feature Engagement reminders (shown only when inactive, inside the 2/day cap)
 * Every greeting notification includes Send Wish, Share Greeting, and Open Messages actions.
 */
object NotificationHelper {

    const val CHANNEL_QUICK_ACCESS = "quick_access_channel"
    const val CHANNEL_MORNING = "morning_greeting_channel"
    const val CHANNEL_NIGHT = "night_greeting_channel"
    const val CHANNEL_FESTIVAL = "festival_greeting_channel"
    const val CHANNEL_ENGAGEMENT = "engagement_channel"

    const val NOTIF_ID_QUICK_ACCESS = 4101
    const val NOTIF_ID_ENGAGEMENT = 4201
    const val NOTIF_ID_MORNING = 4202
    const val NOTIF_ID_NIGHT = 4203

    const val EXTRA_NOTIFICATION_ACTION = "com.example.extra.NOTIFICATION_ACTION"
    const val EXTRA_GREETING_TEXT = "com.example.extra.GREETING_TEXT"
    const val EXTRA_NOTIFICATION_ID = "com.example.extra.NOTIFICATION_ID"
    const val EXTRA_NOTIFICATION_CATEGORY = "com.example.extra.NOTIFICATION_CATEGORY"

    const val ACTION_OPEN_INBOX = "open_inbox"
    const val ACTION_NEW_SMS = "new_sms"
    const val ACTION_OPEN_ARCHIVE = "open_archive"
    const val ACTION_OPEN_AI_CHAT = "open_ai_chat"
    const val ACTION_OPEN_SEARCH = "open_search"
    const val ACTION_OPEN_BACKUP = "open_backup"
    const val ACTION_OPEN_STARRED = "open_starred"
    const val ACTION_OPEN_SCHEDULED = "open_scheduled"
    const val ACTION_OPEN_THEME = "open_theme"
    const val ACTION_OPEN_SETTINGS = "open_settings"
    const val ACTION_OPEN_NOTIF_SETTINGS = "open_notif_settings"
    const val ACTION_SEND_WISH = "send_wish"
    const val ACTION_SHARE_GREETING = "share_greeting"

    private const val PREFS_NOTIF_META = "messaflow_notif_meta"
    private const val KEY_QA_DISMISSED = "quick_access_dismissed"
    private const val KEY_ENGAGEMENT_INDEX = "engagement_template_index"
    private const val KEY_ENGAGEMENT_LAST_POST_DAY = "engagement_last_post_day"
    private const val KEY_ENGAGEMENT_LAST_POST_MS = "engagement_last_post_ms"
    private const val KEY_MORNING_LAST_DAY = "morning_last_post_day"
    private const val KEY_NIGHT_LAST_DAY = "night_last_post_day"
    private const val KEY_DAILY_POST_DAY = "daily_total_post_day"
    private const val KEY_DAILY_POST_COUNT = "daily_total_post_count"
    private const val KEY_LAST_ANY_POST_DAY = "last_any_post_day"
    private const val KEY_LAST_FEATURE_POST_MS = "last_feature_post_ms"
    private const val KEY_LAST_APP_OPEN_MS = "last_app_open_ms"
    private const val KEY_CONSECUTIVE_IGNORED = "consecutive_ignored_count"
    private const val MIN_INTERVAL_MS = 20L * 60L * 60L * 1000L

    // Retained fallback list (used by unit tests & string compatibility)
    val engagementTemplates: List<EngagementTemplate> = listOf(
        EngagementTemplate(R.string.engagement_title_1, R.string.engagement_body_1, ACTION_OPEN_ARCHIVE),
        EngagementTemplate(R.string.engagement_title_2, R.string.engagement_body_2, ACTION_OPEN_SEARCH),
        EngagementTemplate(R.string.engagement_title_3, R.string.engagement_body_3, ACTION_OPEN_AI_CHAT),
        EngagementTemplate(R.string.engagement_title_4, R.string.engagement_body_4, ACTION_OPEN_INBOX),
        EngagementTemplate(R.string.engagement_title_5, R.string.engagement_body_5, ACTION_OPEN_BACKUP),
        EngagementTemplate(R.string.engagement_title_6, R.string.engagement_body_6, ACTION_OPEN_STARRED),
        EngagementTemplate(R.string.engagement_title_7, R.string.engagement_body_7, ACTION_OPEN_SCHEDULED),
        EngagementTemplate(R.string.engagement_title_8, R.string.engagement_body_8, ACTION_OPEN_THEME),
        EngagementTemplate(R.string.engagement_title_9, R.string.engagement_body_9, ACTION_OPEN_INBOX),
        EngagementTemplate(R.string.engagement_title_10, R.string.engagement_body_10, ACTION_OPEN_NOTIF_SETTINGS),
    )

    fun hasNotificationPermission(context: Context): Boolean {
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            ContextCompat.checkSelfPermission(
                context,
                Manifest.permission.POST_NOTIFICATIONS,
            ) == PackageManager.PERMISSION_GRANTED
        } else {
            NotificationManagerCompat.from(context).areNotificationsEnabled()
        }
    }

    fun ensureChannels(context: Context) {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.O) return
        val manager = context.getSystemService(NotificationManager::class.java) ?: return

        val quickAccessChannel = NotificationChannel(
            CHANNEL_QUICK_ACCESS,
            context.getString(R.string.qa_channel_name),
            NotificationManager.IMPORTANCE_LOW,
        ).apply {
            description = context.getString(R.string.qa_channel_description)
            setShowBadge(false)
            enableLights(false)
            enableVibration(false)
            setSound(null, null)
        }

        val morningChannel = NotificationChannel(
            CHANNEL_MORNING,
            context.getString(R.string.channel_morning_name),
            NotificationManager.IMPORTANCE_DEFAULT,
        ).apply {
            description = context.getString(R.string.channel_morning_desc)
            setShowBadge(false)
        }

        val nightChannel = NotificationChannel(
            CHANNEL_NIGHT,
            context.getString(R.string.channel_night_name),
            NotificationManager.IMPORTANCE_DEFAULT,
        ).apply {
            description = context.getString(R.string.channel_night_desc)
            setShowBadge(false)
        }

        val festivalChannel = NotificationChannel(
            CHANNEL_FESTIVAL,
            context.getString(R.string.channel_festival_name),
            NotificationManager.IMPORTANCE_DEFAULT,
        ).apply {
            description = context.getString(R.string.channel_festival_desc)
            setShowBadge(false)
        }

        val engagementChannel = NotificationChannel(
            CHANNEL_ENGAGEMENT,
            context.getString(R.string.engagement_channel_name),
            NotificationManager.IMPORTANCE_DEFAULT,
        ).apply {
            description = context.getString(R.string.engagement_channel_description)
            setShowBadge(false)
        }

        manager.createNotificationChannels(
            listOf(quickAccessChannel, morningChannel, nightChannel, festivalChannel, engagementChannel)
        )
    }

    private fun metaPrefs(context: Context) =
        context.getSharedPreferences(PREFS_NOTIF_META, Context.MODE_PRIVATE)

    fun isQuickAccessDismissed(context: Context): Boolean =
        metaPrefs(context).getBoolean(KEY_QA_DISMISSED, false)

    fun setQuickAccessDismissed(context: Context, dismissed: Boolean) {
        metaPrefs(context).edit().putBoolean(KEY_QA_DISMISSED, dismissed).apply()
    }

    fun recordAppOpened(context: Context) {
        metaPrefs(context).edit()
            .putLong(KEY_LAST_APP_OPEN_MS, System.currentTimeMillis())
            .apply()
    }

    fun recordNotificationOpened(context: Context, category: String, notificationId: String) {
        metaPrefs(context).edit()
            .putInt(KEY_CONSECUTIVE_IGNORED, 0)
            .putLong(KEY_LAST_APP_OPEN_MS, System.currentTimeMillis())
            .apply()
        EngagementAnalytics.record(
            context = context,
            eventType = EngagementRepository.EVENT_OPENED,
            category = category,
            notificationId = notificationId,
        )
    }

    fun recordNotificationDismissed(context: Context) {
        val prefs = metaPrefs(context)
        val next = prefs.getInt(KEY_CONSECUTIVE_IGNORED, 0) + 1
        prefs.edit().putInt(KEY_CONSECUTIVE_IGNORED, next).apply()
    }

    fun resolveNotificationLanguage(
        notificationLanguagePref: String,
        appLanguage: AppLanguage,
    ): String {
        return when (notificationLanguagePref) {
            "en", "hi", "gu" -> notificationLanguagePref
            else -> EngagementRepository.normalizeLang(appLanguage.code)
        }
    }

    fun showOrCancelQuickAccess(
        context: Context,
        enabled: Boolean,
        userToggledOn: Boolean = false,
    ) {
        if (!enabled) {
            setQuickAccessDismissed(context, false)
            cancelQuickAccess(context)
            return
        }
        if (userToggledOn) {
            setQuickAccessDismissed(context, false)
        }
        if (isQuickAccessDismissed(context)) return
        if (!hasNotificationPermission(context)) return

        ensureChannels(context)

        val collapsedViews = RemoteViews(
            context.packageName,
            R.layout.notification_quick_access_collapsed,
        ).also { attachQuickAccessClicks(context, it, requestOffset = 100) }

        val expandedViews = RemoteViews(
            context.packageName,
            R.layout.notification_quick_access_expanded,
        ).also { attachQuickAccessClicks(context, it, requestOffset = 200) }

        val dismissIntent = PendingIntent.getBroadcast(
            context,
            301,
            Intent(context, QuickAccessDismissReceiver::class.java),
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )

        val notification = NotificationCompat.Builder(context, CHANNEL_QUICK_ACCESS)
            .setSmallIcon(R.drawable.ic_notif_messaflow)
            .setContentTitle(context.getString(R.string.qa_notif_title))
            .setContentText(context.getString(R.string.qa_notif_subtitle))
            .setStyle(NotificationCompat.DecoratedCustomViewStyle())
            .setCustomContentView(collapsedViews)
            .setCustomBigContentView(expandedViews)
            .setContentIntent(createDeepLinkPendingIntent(context, ACTION_OPEN_INBOX, 300))
            .setDeleteIntent(dismissIntent)
            .setPriority(NotificationCompat.PRIORITY_LOW)
            .setVisibility(NotificationCompat.VISIBILITY_PUBLIC)
            .setOnlyAlertOnce(true)
            .setSilent(true)
            .setAutoCancel(false)
            .setOngoing(false)
            .build()

        try {
            NotificationManagerCompat.from(context).notify(NOTIF_ID_QUICK_ACCESS, notification)
        } catch (_: SecurityException) {
            // Permission revoked between check and notify.
        }
    }

    fun cancelQuickAccess(context: Context) {
        NotificationManagerCompat.from(context).cancel(NOTIF_ID_QUICK_ACCESS)
    }

    private fun attachQuickAccessClicks(
        context: Context,
        views: RemoteViews,
        requestOffset: Int,
    ) {
        views.setOnClickPendingIntent(
            R.id.btn_qa_inbox,
            createDeepLinkPendingIntent(context, ACTION_OPEN_INBOX, requestOffset + 1),
        )
        views.setOnClickPendingIntent(
            R.id.btn_qa_new_sms,
            createDeepLinkPendingIntent(context, ACTION_NEW_SMS, requestOffset + 2),
        )
        views.setOnClickPendingIntent(
            R.id.btn_qa_archive,
            createDeepLinkPendingIntent(context, ACTION_OPEN_ARCHIVE, requestOffset + 3),
        )
        views.setOnClickPendingIntent(
            R.id.btn_qa_ai,
            createDeepLinkPendingIntent(context, ACTION_OPEN_AI_CHAT, requestOffset + 4),
        )
    }

    private fun createDeepLinkPendingIntent(
        context: Context,
        action: String,
        requestCode: Int,
        greetingText: String? = null,
        notificationId: String? = null,
        category: String? = null,
    ): PendingIntent {
        val intent = Intent(context, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or
                Intent.FLAG_ACTIVITY_SINGLE_TOP or
                Intent.FLAG_ACTIVITY_CLEAR_TOP
            putExtra(EXTRA_NOTIFICATION_ACTION, action)
            if (!greetingText.isNullOrBlank()) putExtra(EXTRA_GREETING_TEXT, greetingText)
            if (!notificationId.isNullOrBlank()) putExtra(EXTRA_NOTIFICATION_ID, notificationId)
            if (!category.isNullOrBlank()) putExtra(EXTRA_NOTIFICATION_CATEGORY, category)
        }
        return PendingIntent.getActivity(
            context,
            requestCode,
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )
    }

    fun isInQuietHours(hourOfDay: Int, startHour: Int, endHour: Int): Boolean {
        val h = hourOfDay.coerceIn(0, 23)
        val start = startHour.coerceIn(0, 23)
        val end = endHour.coerceIn(0, 23)
        if (start == end) return false
        return if (start < end) {
            h in start until end
        } else {
            h >= start || h < end
        }
    }

    fun canPostDailyEngagement(
        currentDayKey: Int,
        lastPostedDayKey: Int,
        nowMs: Long,
        lastPostedMs: Long,
        hourOfDay: Int,
        quietStartHour: Int,
        quietEndHour: Int,
        isAppInForeground: Boolean,
    ): Boolean {
        if (isAppInForeground) return false
        if (isInQuietHours(hourOfDay, quietStartHour, quietEndHour)) return false
        if (currentDayKey == lastPostedDayKey) return false
        if (lastPostedMs > 0L && (nowMs - lastPostedMs) < MIN_INTERVAL_MS) return false
        return true
    }

    fun nextTemplateIndex(currentIndex: Int, totalCount: Int = engagementTemplates.size): Int {
        if (totalCount <= 0) return 0
        val safeCurrent = if (currentIndex < 0) 0 else currentIndex
        return (safeCurrent + 1) % totalCount
    }

    /**
     * Resolves and posts the appropriate notification for the Morning or Night slot:
     * Priority on Morning slot: Personal Occasion > Festival/International > Inactive Feature Tip > Daily Morning.
     * Priority on Night slot: Inactive Feature Tip (if morning didn't send one) > Daily Night.
     * Never exceeds 2 daily notifications and replaces (never stacks) on festivals.
     */
    suspend fun postScheduledSlotIfEligible(
        context: Context,
        isNightSlot: Boolean,
    ): Boolean {
        val prefs = PreferencesStore(context).load()
        val slotEnabled = if (isNightSlot) {
            prefs.nightNotificationsEnabled || (prefs.featureNotificationsEnabled && !prefs.morningNotificationsEnabled)
        } else {
            prefs.morningNotificationsEnabled ||
                prefs.festivalNotificationsEnabled ||
                prefs.featureNotificationsEnabled ||
                prefs.engagementNotificationsEnabled
        }
        if (!slotEnabled) return false
        if (!hasNotificationPermission(context)) return false

        val cal = Calendar.getInstance()
        val nowMs = cal.timeInMillis
        val year = cal.get(Calendar.YEAR)
        val month = cal.get(Calendar.MONTH) + 1
        val day = cal.get(Calendar.DAY_OF_MONTH)
        val hour = cal.get(Calendar.HOUR_OF_DAY)
        val dayKey = year * 1000 + cal.get(Calendar.DAY_OF_YEAR)

        val meta = metaPrefs(context)
        val slotKey = if (isNightSlot) KEY_NIGHT_LAST_DAY else KEY_MORNING_LAST_DAY
        val slotPostedToday = meta.getInt(slotKey, -1) == dayKey
        val totalPostedToday = if (meta.getInt(KEY_DAILY_POST_DAY, -1) == dayKey) {
            meta.getInt(KEY_DAILY_POST_COUNT, 0)
        } else {
            0
        }
        val consecutiveIgnored = meta.getInt(KEY_CONSECUTIVE_IGNORED, 0)
        val lastAnyDay = meta.getInt(KEY_LAST_ANY_POST_DAY, -1)

        if (!RetentionPolicy.canPostSlotNotification(
                slotPostedToday = slotPostedToday,
                totalPostedToday = totalPostedToday,
                consecutiveIgnoredCount = consecutiveIgnored,
                lastAnyPostedDayKey = lastAnyDay,
                currentDayKey = dayKey,
                hourOfDay = hour,
                quietStartHour = prefs.quietHoursStartHour,
                quietEndHour = prefs.quietHoursEndHour,
                isAppInForeground = AppLifecycleTracker.isInForeground,
                isNightSlot = isNightSlot,
            )
        ) {
            return false
        }

        val repo = EngagementRepository(context)
        val lang = resolveNotificationLanguage(prefs.notificationLanguage, prefs.language)
        val lastAppOpenMs = meta.getLong(KEY_LAST_APP_OPEN_MS, 0L)
        val lastFeatureMs = meta.getLong(KEY_LAST_FEATURE_POST_MS, 0L)

        // 1. Check Personal Occasions & Festivals (replaces regular Morning greeting!)
        var selected: EngagementTemplateEntity? = null
        var channelId = if (isNightSlot) CHANNEL_NIGHT else CHANNEL_MORNING
        var notifId = if (isNightSlot) NOTIF_ID_NIGHT else NOTIF_ID_MORNING
        var isFeatureTip = false

        if (!isNightSlot) {
            if (prefs.includePersonalOccasions) {
                val personalList = repo.getPersonalOccasionsForDate(month, day)
                if (personalList.isNotEmpty()) {
                    selected = buildPersonalOccasionTemplate(context, personalList.first(), lang)
                    channelId = CHANNEL_FESTIVAL
                }
            }
            if (selected == null && prefs.festivalNotificationsEnabled) {
                val festivals = FestivalCalendar.findOccasionsForDate(
                    year = year,
                    month = month,
                    day = day,
                    includeIndian = prefs.includeIndianFestivals,
                    includeInternational = prefs.includeInternationalDays,
                )
                if (festivals.isNotEmpty()) {
                    selected = repo.getTemplateById("${festivals.first().idBase}_$lang")
                        ?: repo.getTemplateById("${festivals.first().idBase}_en")
                    channelId = CHANNEL_FESTIVAL
                }
            }
        }

        // 2. Inactive user feature discovery reminder (replaces routine slot, never adds a 3rd alert)
        val featureEnabled = prefs.featureNotificationsEnabled || prefs.engagementNotificationsEnabled
        if (selected == null && RetentionPolicy.shouldSubstituteWithFeatureReminder(
                featureEnabled = featureEnabled,
                hasSpecialOccasionToday = false,
                nowMs = nowMs,
                lastAppOpenMs = lastAppOpenMs,
                lastFeaturePostedMs = lastFeatureMs,
            )
        ) {
            val features = repo.getFeatureTemplates(lang)
            if (features.isNotEmpty()) {
                val idx = meta.getInt(KEY_ENGAGEMENT_INDEX, 0).let {
                    if (it in features.indices) it else 0
                }
                selected = features[idx]
                channelId = CHANNEL_ENGAGEMENT
                notifId = NOTIF_ID_ENGAGEMENT
                isFeatureTip = true
                meta.edit().putInt(KEY_ENGAGEMENT_INDEX, nextTemplateIndex(idx, features.size)).apply()
            }
        }

        // 3. Regular 365/366-day Morning or Night greeting
        if (selected == null) {
            val allowRegular = if (isNightSlot) prefs.nightNotificationsEnabled else prefs.morningNotificationsEnabled
            if (!allowRegular) return false
            val category = if (isNightSlot) "NIGHT" else "MORNING"
            selected = repo.getDailyTemplate(category, lang, month, day)
        }

        val finalTemplate = selected ?: return false
        val posted = displayGreetingNotification(
            context = context,
            template = finalTemplate,
            channelId = channelId,
            notifId = notifId,
            requestBase = if (isNightSlot) 800 else 600,
        )
        if (posted) {
            val edit = meta.edit()
                .putInt(slotKey, dayKey)
                .putInt(KEY_DAILY_POST_DAY, dayKey)
                .putInt(KEY_DAILY_POST_COUNT, totalPostedToday + 1)
                .putInt(KEY_LAST_ANY_POST_DAY, dayKey)
            if (isFeatureTip) {
                edit.putLong(KEY_LAST_FEATURE_POST_MS, nowMs)
            }
            edit.apply()
            EngagementAnalytics.record(
                context = context,
                eventType = EngagementRepository.EVENT_POSTED,
                category = finalTemplate.category,
                notificationId = finalTemplate.id,
            )
        }
        return posted
    }

    /**
     * Posts an immediate preview notification from Notification Settings so users can verify
     * appearance in Light/Dark mode and test the Send Wish / Share Greeting / Open Messages actions.
     */
    suspend fun postPreviewNotification(context: Context, isNightSlot: Boolean): Boolean {
        if (!hasNotificationPermission(context)) return false
        val prefs = PreferencesStore(context).load()
        val lang = resolveNotificationLanguage(prefs.notificationLanguage, prefs.language)
        val cal = Calendar.getInstance()
        val month = cal.get(Calendar.MONTH) + 1
        val day = cal.get(Calendar.DAY_OF_MONTH)
        val repo = EngagementRepository(context)
        val template = repo.getDailyTemplate(
            category = if (isNightSlot) "NIGHT" else "MORNING",
            language = lang,
            month = month,
            day = day,
        ) ?: return false
        return displayGreetingNotification(
            context = context,
            template = template,
            channelId = if (isNightSlot) CHANNEL_NIGHT else CHANNEL_MORNING,
            notifId = if (isNightSlot) NOTIF_ID_NIGHT else NOTIF_ID_MORNING,
            requestBase = if (isNightSlot) 950 else 900,
        )
    }

    private fun buildPersonalOccasionTemplate(
        context: Context,
        occasion: PersonalOccasionEntity,
        lang: String,
    ): EngagementTemplateEntity {
        val name = occasion.personName.ifBlank { occasion.title }
        val (emoji, title, message) = when (occasion.type) {
            "BIRTHDAY" -> when (lang) {
                "hi" -> Triple("🎂", "$name का जन्मदिन है!", occasion.customNote.ifBlank { "जन्मदिन की ढेर सारी शुभकामनाएँ, $name! आपका दिन ख़ुशियों से भरा रहे।" })
                "gu" -> Triple("🎂", "$name નો જન્મદિવસ છે!", occasion.customNote.ifBlank { "જન્મદિવસની ખૂબ ખૂબ શુભેચ્છા, $name! તમારો દિવસ ખુશીઓથી ભરેલો રહે." })
                else -> Triple("🎂", "Happy Birthday to $name!", occasion.customNote.ifBlank { "Wishing $name a joyful birthday full of warmth, laughter, and bright memories!" })
            }
            "ANNIVERSARY" -> when (lang) {
                "hi" -> Triple("💐", "$name को सालगिरह मुबारक!", occasion.customNote.ifBlank { "शादी की सालगिरह की हार्दिक शुभकामनाएँ! आपका साथ यूँ ही सदा ख़ुशहाल रहे।" })
                "gu" -> Triple("💐", "$name ને લગ્નતિથિની શુભેચ્છા!", occasion.customNote.ifBlank { "લગ્નતિથિની હાર્દિક શુભેચ્છા! તમારો સાથ હંમેશા ખુશહાલ રહે." })
                else -> Triple("💐", "Happy Anniversary, $name!", occasion.customNote.ifBlank { "Wishing $name another wonderful year filled with love, care, and togetherness!" })
            }
            else -> when (lang) {
                "hi" -> Triple("🎉", occasion.title, occasion.customNote.ifBlank { "आज का ख़ास दिन मंगलमय हो! किसी अपने को प्यार भरा संदेश भेजें।" })
                "gu" -> Triple("🎉", occasion.title, occasion.customNote.ifBlank { "આજનો ખાસ દિવસ શુભ રહે! કોઈ પોતાના ને સ્નેહભર્યો સંદેશ મોકલો." })
                else -> Triple("🎉", occasion.title, occasion.customNote.ifBlank { "Celebrating ${occasion.title} today—send a thoughtful wish!" })
            }
        }
        return EngagementTemplateEntity(
            id = "personal_${occasion.id}",
            month = occasion.month,
            day = occasion.day,
            weekday = 0,
            category = "PERSONAL",
            title = title,
            message = message,
            emoji = emoji,
            occasionName = occasion.title,
            language = lang,
            destinationScreen = "SEND_WISH",
            priority = 40,
        )
    }

    private fun displayGreetingNotification(
        context: Context,
        template: EngagementTemplateEntity,
        channelId: String,
        notifId: Int,
        requestBase: Int,
    ): Boolean {
        ensureChannels(context)
        val displayTitle = if (template.emoji.isNotBlank()) {
            "${template.emoji} ${template.title}"
        } else {
            template.title
        }
        val shareText = "$displayTitle\n${template.message}"
        val contentAction = destinationToAction(template.destinationScreen)
        val largeIcon = runCatching {
            BitmapFactory.decodeResource(context.resources, R.drawable.ic_messaflow_logo)
        }.getOrNull()

        val dismissIntent = PendingIntent.getBroadcast(
            context,
            requestBase + 9,
            Intent(context, EngagementDismissReceiver::class.java),
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )

        val builder = NotificationCompat.Builder(context, channelId)
            .setSmallIcon(R.drawable.ic_notif_messaflow)
            .setContentTitle(displayTitle)
            .setContentText(template.message)
            .setStyle(NotificationCompat.BigTextStyle().bigText(template.message))
            .setContentIntent(
                createDeepLinkPendingIntent(
                    context = context,
                    action = contentAction,
                    requestCode = requestBase + 1,
                    greetingText = shareText,
                    notificationId = template.id,
                    category = template.category,
                )
            )
            .setDeleteIntent(dismissIntent)
            .setPriority(NotificationCompat.PRIORITY_DEFAULT)
            .setAutoCancel(true)
            .setOnlyAlertOnce(true)

        if (largeIcon != null) {
            builder.setLargeIcon(largeIcon)
        }

        // Action 1: Send Wish (opens existing SMS composer with greeting prefilled — user chooses recipient & confirms)
        builder.addAction(
            0,
            context.getString(R.string.notif_action_send_wish),
            createDeepLinkPendingIntent(
                context = context,
                action = ACTION_SEND_WISH,
                requestCode = requestBase + 2,
                greetingText = shareText,
                notificationId = template.id,
                category = template.category,
            ),
        )
        // Action 2: Share Greeting
        builder.addAction(
            0,
            context.getString(R.string.notif_action_share_greeting),
            createDeepLinkPendingIntent(
                context = context,
                action = ACTION_SHARE_GREETING,
                requestCode = requestBase + 3,
                greetingText = shareText,
                notificationId = template.id,
                category = template.category,
            ),
        )
        // Action 3: Open Messages
        builder.addAction(
            0,
            context.getString(R.string.notif_action_open_messages),
            createDeepLinkPendingIntent(
                context = context,
                action = ACTION_OPEN_INBOX,
                requestCode = requestBase + 4,
                notificationId = template.id,
                category = template.category,
            ),
        )

        return try {
            NotificationManagerCompat.from(context).notify(notifId, builder.build())
            true
        } catch (_: SecurityException) {
            false
        }
    }

    private fun destinationToAction(destination: String): String = when (destination) {
        "ARCHIVED" -> ACTION_OPEN_ARCHIVE
        "AI_CHAT" -> ACTION_OPEN_AI_CHAT
        "BACKUP" -> ACTION_OPEN_BACKUP
        "STARRED" -> ACTION_OPEN_STARRED
        "SCHEDULED" -> ACTION_OPEN_SCHEDULED
        "THEME" -> ACTION_OPEN_THEME
        "NOTIF_SETTINGS" -> ACTION_OPEN_NOTIF_SETTINGS
        "SEND_WISH" -> ACTION_SEND_WISH
        else -> ACTION_OPEN_INBOX
    }
}
