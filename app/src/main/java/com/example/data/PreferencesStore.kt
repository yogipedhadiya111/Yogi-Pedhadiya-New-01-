package com.example.data

import android.content.Context
import com.example.model.AppFontSize
import com.example.model.AppLanguage
import com.example.model.AppPreferencesState
import com.example.model.MessageCategory
import com.example.model.ScheduledSms
import com.example.model.SwipeAction
import com.example.model.ThemeMode
import org.json.JSONArray
import org.json.JSONObject

class PreferencesStore(context: Context) {
    private val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)

    fun load(): AppPreferencesState {
        val themeName = prefs.getString(KEY_THEME_MODE, ThemeMode.LIGHT.name)
        val themeMode = ThemeMode.entries.firstOrNull { it.name == themeName } ?: ThemeMode.LIGHT
        val langCode = prefs.getString(KEY_LANGUAGE, AppLanguage.SYSTEM.code)
        val language = AppLanguage.entries.firstOrNull { it.code == langCode } ?: AppLanguage.SYSTEM
        val fontName = prefs.getString(KEY_FONT_SIZE, AppFontSize.NORMAL.name)
        val fontSize = AppFontSize.entries.firstOrNull { it.name == fontName } ?: AppFontSize.NORMAL
        val swipeLeftName = prefs.getString(KEY_SWIPE_LEFT, SwipeAction.ARCHIVE.name)
        val swipeLeft = SwipeAction.entries.firstOrNull { it.name == swipeLeftName } ?: SwipeAction.ARCHIVE
        val swipeRightName = prefs.getString(KEY_SWIPE_RIGHT, SwipeAction.PIN.name)
        val swipeRight = SwipeAction.entries.firstOrNull { it.name == swipeRightName } ?: SwipeAction.PIN
        val delayedSec = prefs.getInt(KEY_DELAYED_SEND_SEC, 0).let { if (it in ALLOWED_DELAY_SECONDS) it else 0 }
        return AppPreferencesState(
            themeMode = themeMode,
            language = language,
            notificationsEnabled = prefs.getBoolean(KEY_NOTIFICATIONS, false),
            onboardingCompleted = prefs.getBoolean(KEY_ONBOARDING_COMPLETED, false),
            showAdPlaceholder = false,
            simulateAdUnavailable = false,
            hasAcknowledgedAiPrivacy = prefs.getBoolean(KEY_AI_PRIVACY_ACK, false),
            cloudGeminiEnabled = false,
            hideBlockedFromInbox = prefs.getBoolean(KEY_HIDE_BLOCKED, true),
            fontSize = fontSize,
            useSystemFont = prefs.getBoolean(KEY_USE_SYSTEM_FONT, false),
            delayedSendSeconds = delayedSec,
            swipeLeftAction = swipeLeft,
            swipeRightAction = swipeRight,
            signatureText = prefs.getString(KEY_SIGNATURE_TEXT, "").orEmpty(),
            quickAccessNotificationEnabled = prefs.getBoolean(KEY_QUICK_ACCESS_NOTIF, false),
            engagementNotificationsEnabled = prefs.getBoolean(KEY_ENGAGEMENT_NOTIF, false),
            morningNotificationsEnabled = prefs.getBoolean(KEY_MORNING_NOTIF, false),
            nightNotificationsEnabled = prefs.getBoolean(KEY_NIGHT_NOTIF, false),
            festivalNotificationsEnabled = prefs.getBoolean(KEY_FESTIVAL_NOTIF, false),
            featureNotificationsEnabled = prefs.getBoolean(KEY_FEATURE_NOTIF, prefs.getBoolean(KEY_ENGAGEMENT_NOTIF, false)),
            morningHour = prefs.getInt(KEY_MORNING_HOUR, 8).coerceIn(0, 23),
            morningMinute = prefs.getInt(KEY_MORNING_MIN, 0).coerceIn(0, 59),
            nightHour = prefs.getInt(KEY_NIGHT_HOUR, 21).coerceIn(0, 23),
            nightMinute = prefs.getInt(KEY_NIGHT_MIN, 0).coerceIn(0, 59),
            notificationLanguage = prefs.getString(KEY_NOTIF_LANG, "system").orEmpty().ifBlank { "system" },
            includeIndianFestivals = prefs.getBoolean(KEY_INCLUDE_INDIAN, true),
            includeInternationalDays = prefs.getBoolean(KEY_INCLUDE_INTL, true),
            includePersonalOccasions = prefs.getBoolean(KEY_INCLUDE_PERSONAL, true),
            quietHoursStartHour = prefs.getInt(KEY_QUIET_START_HOUR, 22).coerceIn(0, 23),
            quietHoursEndHour = prefs.getInt(KEY_QUIET_END_HOUR, 8).coerceIn(0, 23),
        )
    }

    fun save(state: AppPreferencesState) {
        prefs.edit()
            .putString(KEY_THEME_MODE, state.themeMode.name)
            .putString(KEY_LANGUAGE, state.language.code)
            .putBoolean(KEY_NOTIFICATIONS, state.notificationsEnabled)
            .putBoolean(KEY_ONBOARDING_COMPLETED, state.onboardingCompleted)
            .putBoolean(KEY_SHOW_AD, state.showAdPlaceholder)
            .putBoolean(KEY_SIM_AD_UNAVAILABLE, state.simulateAdUnavailable)
            .putBoolean(KEY_AI_PRIVACY_ACK, state.hasAcknowledgedAiPrivacy)
            .putBoolean(KEY_CLOUD_GEMINI_ENABLED, false)
            .putBoolean(KEY_HIDE_BLOCKED, state.hideBlockedFromInbox)
            .putString(KEY_FONT_SIZE, state.fontSize.name)
            .putBoolean(KEY_USE_SYSTEM_FONT, state.useSystemFont)
            .putInt(KEY_DELAYED_SEND_SEC, if (state.delayedSendSeconds in ALLOWED_DELAY_SECONDS) state.delayedSendSeconds else 0)
            .putString(KEY_SWIPE_LEFT, state.swipeLeftAction.name)
            .putString(KEY_SWIPE_RIGHT, state.swipeRightAction.name)
            .putString(KEY_SIGNATURE_TEXT, state.signatureText)
            .putBoolean(KEY_QUICK_ACCESS_NOTIF, state.quickAccessNotificationEnabled)
            .putBoolean(KEY_ENGAGEMENT_NOTIF, state.engagementNotificationsEnabled)
            .putBoolean(KEY_MORNING_NOTIF, state.morningNotificationsEnabled)
            .putBoolean(KEY_NIGHT_NOTIF, state.nightNotificationsEnabled)
            .putBoolean(KEY_FESTIVAL_NOTIF, state.festivalNotificationsEnabled)
            .putBoolean(KEY_FEATURE_NOTIF, state.featureNotificationsEnabled)
            .putInt(KEY_MORNING_HOUR, state.morningHour.coerceIn(0, 23))
            .putInt(KEY_MORNING_MIN, state.morningMinute.coerceIn(0, 59))
            .putInt(KEY_NIGHT_HOUR, state.nightHour.coerceIn(0, 23))
            .putInt(KEY_NIGHT_MIN, state.nightMinute.coerceIn(0, 59))
            .putString(KEY_NOTIF_LANG, state.notificationLanguage)
            .putBoolean(KEY_INCLUDE_INDIAN, state.includeIndianFestivals)
            .putBoolean(KEY_INCLUDE_INTL, state.includeInternationalDays)
            .putBoolean(KEY_INCLUDE_PERSONAL, state.includePersonalOccasions)
            .putInt(KEY_QUIET_START_HOUR, state.quietHoursStartHour.coerceIn(0, 23))
            .putInt(KEY_QUIET_END_HOUR, state.quietHoursEndHour.coerceIn(0, 23))
            .apply()
    }

    /**
     * Loads strictly local manual category overrides keyed by SMS threadId.
     * Stores only opaque thread IDs and category enum names — never SMS text or phone numbers.
     */
    fun loadCategoryOverrides(): Map<String, MessageCategory> {
        val raw = prefs.getString(KEY_CATEGORY_OVERRIDES, null) ?: return emptyMap()
        return try {
            val json = JSONObject(raw)
            val result = mutableMapOf<String, MessageCategory>()
            val keys = json.keys()
            while (keys.hasNext()) {
                val threadId = keys.next()
                val name = json.optString(threadId, "")
                val cat = MessageCategory.entries.firstOrNull {
                    it.name == name && it != MessageCategory.ALL
                }
                if (cat != null) {
                    result[threadId] = cat
                }
            }
            result
        } catch (_: Exception) {
            emptyMap()
        }
    }

    fun saveCategoryOverride(threadId: String, category: MessageCategory?) {
        if (category == MessageCategory.ALL) return
        val current = loadCategoryOverrides().toMutableMap()
        if (category == null) {
            current.remove(threadId)
        } else {
            current[threadId] = category
        }
        persistCategoryOverrides(current)
    }

    fun removeCategoryOverride(threadId: String) {
        saveCategoryOverride(threadId, null)
    }

    private fun persistCategoryOverrides(overrides: Map<String, MessageCategory>) {
        val json = JSONObject()
        overrides.forEach { (threadId, category) ->
            if (category != MessageCategory.ALL) {
                json.put(threadId, category.name)
            }
        }
        prefs.edit().putString(KEY_CATEGORY_OVERRIDES, json.toString()).apply()
    }

    // --- Pin metadata (local only; never deletes or alters original SMS) ---

    fun loadPinnedThreadIds(): Set<String> =
        prefs.getStringSet(KEY_PINNED_THREADS, emptySet())?.toSet() ?: emptySet()

    fun setThreadPinned(threadId: String, pinned: Boolean) {
        setThreadsPinned(listOf(threadId), pinned)
    }

    fun setThreadsPinned(threadIds: Collection<String>, pinned: Boolean) {
        val next = loadPinnedThreadIds().toMutableSet()
        if (pinned) next.addAll(threadIds) else next.removeAll(threadIds.toSet())
        prefs.edit().putStringSet(KEY_PINNED_THREADS, next).apply()
    }

    // --- Archive metadata (local only; never deletes or alters original SMS) ---

    fun loadArchivedThreadIds(): Set<String> =
        prefs.getStringSet(KEY_ARCHIVED_THREADS, emptySet())?.toSet() ?: emptySet()

    fun setThreadArchived(threadId: String, archived: Boolean) {
        setThreadsArchived(listOf(threadId), archived)
    }

    fun setThreadsArchived(threadIds: Collection<String>, archived: Boolean) {
        val next = loadArchivedThreadIds().toMutableSet()
        if (archived) next.addAll(threadIds) else next.removeAll(threadIds.toSet())
        prefs.edit().putStringSet(KEY_ARCHIVED_THREADS, next).apply()
    }

    // --- Starred metadata (local only) ---

    fun loadStarredThreadIds(): Set<String> =
        prefs.getStringSet(KEY_STARRED_THREADS, emptySet())?.toSet() ?: emptySet()

    fun setThreadStarred(threadId: String, starred: Boolean) {
        setThreadsStarred(listOf(threadId), starred)
    }

    fun setThreadsStarred(threadIds: Collection<String>, starred: Boolean) {
        val next = loadStarredThreadIds().toMutableSet()
        if (starred) next.addAll(threadIds) else next.removeAll(threadIds.toSet())
        prefs.edit().putStringSet(KEY_STARRED_THREADS, next).apply()
    }

    fun loadStarredMessageIds(): Set<String> =
        prefs.getStringSet(KEY_STARRED_MESSAGES, emptySet())?.toSet() ?: emptySet()

    fun setMessageStarred(messageId: String, starred: Boolean) {
        val next = loadStarredMessageIds().toMutableSet()
        if (starred) next.add(messageId) else next.remove(messageId)
        prefs.edit().putStringSet(KEY_STARRED_MESSAGES, next).apply()
    }

    // --- Blocked numbers list (local only; never deletes original SMS) ---

    fun loadBlockedNumbers(): Set<String> =
        prefs.getStringSet(KEY_BLOCKED_NUMBERS, emptySet())?.toSet() ?: emptySet()

    fun setNumberBlocked(number: String, blocked: Boolean) {
        val normalized = normalizeBlockedKey(number)
        if (normalized.isEmpty()) return
        val next = loadBlockedNumbers().toMutableSet()
        if (blocked) next.add(normalized) else next.remove(normalized)
        prefs.edit().putStringSet(KEY_BLOCKED_NUMBERS, next).apply()
    }

    // --- Locally scheduled SMS items (never seeded/faked) ---

    fun loadScheduledMessages(): List<ScheduledSms> {
        val raw = prefs.getString(KEY_SCHEDULED_SMS, null) ?: return emptyList()
        return try {
            val arr = JSONArray(raw)
            val result = mutableListOf<ScheduledSms>()
            for (i in 0 until arr.length()) {
                val obj = arr.optJSONObject(i) ?: continue
                val id = obj.optString("id", "").takeIf { it.isNotBlank() } ?: continue
                val recipient = obj.optString("recipient", "").takeIf { it.isNotBlank() } ?: continue
                val body = obj.optString("body", "").takeIf { it.isNotBlank() } ?: continue
                val scheduledTimeMs = obj.optLong("scheduledTimeMs", 0L)
                val createdAtMs = obj.optLong("createdAtMs", 0L)
                result.add(ScheduledSms(id, recipient, body, scheduledTimeMs, createdAtMs))
            }
            result.sortedBy { it.scheduledTimeMs }
        } catch (_: Exception) {
            emptyList()
        }
    }

    fun saveScheduledMessages(items: List<ScheduledSms>) {
        val arr = JSONArray()
        items.forEach { item ->
            arr.put(
                JSONObject().apply {
                    put("id", item.id)
                    put("recipient", item.recipient)
                    put("body", item.body)
                    put("scheduledTimeMs", item.scheduledTimeMs)
                    put("createdAtMs", item.createdAtMs)
                }
            )
        }
        prefs.edit().putString(KEY_SCHEDULED_SMS, arr.toString()).apply()
    }

    // --- Explicit user-initiated local backup/restore (SAF JSON) ---

    fun buildBackupJson(includeMessageSnapshot: Boolean, snapshotJson: JSONArray? = null): String {
        val prefsState = load()
        val overridesJson = JSONObject()
        loadCategoryOverrides().forEach { (k, v) -> overridesJson.put(k, v.name) }

        val root = JSONObject().apply {
            put("format", "messages_local_backup")
            put("version", 1)
            put("exportedAtMs", System.currentTimeMillis())
            put("preferences", JSONObject().apply {
                put("themeMode", prefsState.themeMode.name)
                put("language", prefsState.language.code)
                put("hideBlockedFromInbox", prefsState.hideBlockedFromInbox)
                put("fontSize", prefsState.fontSize.name)
                put("useSystemFont", prefsState.useSystemFont)
                put("delayedSendSeconds", prefsState.delayedSendSeconds)
                put("swipeLeftAction", prefsState.swipeLeftAction.name)
                put("swipeRightAction", prefsState.swipeRightAction.name)
                put("signatureText", prefsState.signatureText)
                put("quickAccessNotificationEnabled", prefsState.quickAccessNotificationEnabled)
                put("engagementNotificationsEnabled", prefsState.engagementNotificationsEnabled)
                put("morningNotificationsEnabled", prefsState.morningNotificationsEnabled)
                put("nightNotificationsEnabled", prefsState.nightNotificationsEnabled)
                put("festivalNotificationsEnabled", prefsState.festivalNotificationsEnabled)
                put("featureNotificationsEnabled", prefsState.featureNotificationsEnabled)
                put("morningHour", prefsState.morningHour)
                put("morningMinute", prefsState.morningMinute)
                put("nightHour", prefsState.nightHour)
                put("nightMinute", prefsState.nightMinute)
                put("notificationLanguage", prefsState.notificationLanguage)
                put("includeIndianFestivals", prefsState.includeIndianFestivals)
                put("includeInternationalDays", prefsState.includeInternationalDays)
                put("includePersonalOccasions", prefsState.includePersonalOccasions)
                put("quietHoursStartHour", prefsState.quietHoursStartHour)
                put("quietHoursEndHour", prefsState.quietHoursEndHour)
            })
            put("pinnedThreadIds", JSONArray(loadPinnedThreadIds().toList()))
            put("archivedThreadIds", JSONArray(loadArchivedThreadIds().toList()))
            put("starredThreadIds", JSONArray(loadStarredThreadIds().toList()))
            put("starredMessageIds", JSONArray(loadStarredMessageIds().toList()))
            put("blockedNumbers", JSONArray(loadBlockedNumbers().toList()))
            put("categoryOverrides", overridesJson)
            put("scheduledMessages", JSONArray().apply {
                loadScheduledMessages().forEach { item ->
                    put(
                        JSONObject().apply {
                            put("id", item.id)
                            put("recipient", item.recipient)
                            put("body", item.body)
                            put("scheduledTimeMs", item.scheduledTimeMs)
                            put("createdAtMs", item.createdAtMs)
                        }
                    )
                }
            })
            if (includeMessageSnapshot && snapshotJson != null) {
                put("smsSnapshot", snapshotJson)
            }
        }
        return root.toString(2)
    }

    data class BackupImportSummary(
        val archivedCount: Int,
        val starredThreadsCount: Int,
        val starredMessagesCount: Int,
        val blockedCount: Int,
        val overridesCount: Int,
        val scheduledCount: Int,
        val snapshotSmsCount: Int,
    )

    fun restoreFromBackupJson(rawJson: String): Result<BackupImportSummary> {
        return try {
            val root = JSONObject(rawJson)
            if (root.optString("format") != "messages_local_backup") {
                return Result.failure(IllegalArgumentException("Unrecognized backup file format."))
            }

            root.optJSONObject("preferences")?.let { p ->
                val cur = load()
                val theme = ThemeMode.entries.firstOrNull { it.name == p.optString("themeMode") } ?: cur.themeMode
                val lang = AppLanguage.entries.firstOrNull { it.code == p.optString("language") } ?: cur.language
                val hideBlocked = p.optBoolean("hideBlockedFromInbox", cur.hideBlockedFromInbox)
                val font = AppFontSize.entries.firstOrNull { it.name == p.optString("fontSize") } ?: cur.fontSize
                val useSysFont = p.optBoolean("useSystemFont", cur.useSystemFont)
                val delay = p.optInt("delayedSendSeconds", cur.delayedSendSeconds)
                    .let { if (it in ALLOWED_DELAY_SECONDS) it else cur.delayedSendSeconds }
                val swipeLeft = SwipeAction.entries.firstOrNull { it.name == p.optString("swipeLeftAction") } ?: cur.swipeLeftAction
                val swipeRight = SwipeAction.entries.firstOrNull { it.name == p.optString("swipeRightAction") } ?: cur.swipeRightAction
                val sig = if (p.has("signatureText")) p.optString("signatureText", "") else cur.signatureText
                val quickAccess = p.optBoolean("quickAccessNotificationEnabled", cur.quickAccessNotificationEnabled)
                val engagement = p.optBoolean("engagementNotificationsEnabled", cur.engagementNotificationsEnabled)
                val morning = p.optBoolean("morningNotificationsEnabled", cur.morningNotificationsEnabled)
                val night = p.optBoolean("nightNotificationsEnabled", cur.nightNotificationsEnabled)
                val festival = p.optBoolean("festivalNotificationsEnabled", cur.festivalNotificationsEnabled)
                val feature = p.optBoolean("featureNotificationsEnabled", cur.featureNotificationsEnabled)
                val mHour = p.optInt("morningHour", cur.morningHour).coerceIn(0, 23)
                val mMin = p.optInt("morningMinute", cur.morningMinute).coerceIn(0, 59)
                val nHour = p.optInt("nightHour", cur.nightHour).coerceIn(0, 23)
                val nMin = p.optInt("nightMinute", cur.nightMinute).coerceIn(0, 59)
                val nLang = p.optString("notificationLanguage", cur.notificationLanguage).ifBlank { "system" }
                val incIn = p.optBoolean("includeIndianFestivals", cur.includeIndianFestivals)
                val incIntl = p.optBoolean("includeInternationalDays", cur.includeInternationalDays)
                val incPersonal = p.optBoolean("includePersonalOccasions", cur.includePersonalOccasions)
                val quietStart = p.optInt("quietHoursStartHour", cur.quietHoursStartHour).coerceIn(0, 23)
                val quietEnd = p.optInt("quietHoursEndHour", cur.quietHoursEndHour).coerceIn(0, 23)
                save(
                    cur.copy(
                        themeMode = theme,
                        language = lang,
                        hideBlockedFromInbox = hideBlocked,
                        fontSize = font,
                        useSystemFont = useSysFont,
                        delayedSendSeconds = delay,
                        swipeLeftAction = swipeLeft,
                        swipeRightAction = swipeRight,
                        signatureText = sig,
                        quickAccessNotificationEnabled = quickAccess,
                        engagementNotificationsEnabled = engagement,
                        morningNotificationsEnabled = morning,
                        nightNotificationsEnabled = night,
                        festivalNotificationsEnabled = festival,
                        featureNotificationsEnabled = feature,
                        morningHour = mHour,
                        morningMinute = mMin,
                        nightHour = nHour,
                        nightMinute = nMin,
                        notificationLanguage = nLang,
                        includeIndianFestivals = incIn,
                        includeInternationalDays = incIntl,
                        includePersonalOccasions = incPersonal,
                        quietHoursStartHour = quietStart,
                        quietHoursEndHour = quietEnd,
                    )
                )
            }

            val pinned = if (root.has("pinnedThreadIds")) {
                jsonArrayToStringSet(root.optJSONArray("pinnedThreadIds"))
            } else {
                loadPinnedThreadIds()
            }
            val archived = jsonArrayToStringSet(root.optJSONArray("archivedThreadIds"))
            val starredThreads = jsonArrayToStringSet(root.optJSONArray("starredThreadIds"))
            val starredMessages = jsonArrayToStringSet(root.optJSONArray("starredMessageIds"))
            val blocked = jsonArrayToStringSet(root.optJSONArray("blockedNumbers"))
                .map(::normalizeBlockedKey)
                .filter { it.isNotEmpty() }
                .toSet()

            prefs.edit()
                .putStringSet(KEY_PINNED_THREADS, pinned)
                .putStringSet(KEY_ARCHIVED_THREADS, archived)
                .putStringSet(KEY_STARRED_THREADS, starredThreads)
                .putStringSet(KEY_STARRED_MESSAGES, starredMessages)
                .putStringSet(KEY_BLOCKED_NUMBERS, blocked)
                .apply()

            val overrides = mutableMapOf<String, MessageCategory>()
            root.optJSONObject("categoryOverrides")?.let { obj ->
                val keys = obj.keys()
                while (keys.hasNext()) {
                    val k = keys.next()
                    val cat = MessageCategory.entries.firstOrNull {
                        it.name == obj.optString(k) && it != MessageCategory.ALL
                    }
                    if (cat != null) overrides[k] = cat
                }
            }
            persistCategoryOverrides(overrides)

            val scheduled = mutableListOf<ScheduledSms>()
            root.optJSONArray("scheduledMessages")?.let { arr ->
                for (i in 0 until arr.length()) {
                    val obj = arr.optJSONObject(i) ?: continue
                    val id = obj.optString("id").takeIf { it.isNotBlank() } ?: continue
                    val recipient = obj.optString("recipient").takeIf { it.isNotBlank() } ?: continue
                    val body = obj.optString("body").takeIf { it.isNotBlank() } ?: continue
                    scheduled.add(
                        ScheduledSms(
                            id = id,
                            recipient = recipient,
                            body = body,
                            scheduledTimeMs = obj.optLong("scheduledTimeMs", 0L),
                            createdAtMs = obj.optLong("createdAtMs", 0L),
                        )
                    )
                }
            }
            saveScheduledMessages(scheduled)

            val snapshotCount = root.optJSONArray("smsSnapshot")?.length() ?: 0
            Result.success(
                BackupImportSummary(
                    archivedCount = archived.size,
                    starredThreadsCount = starredThreads.size,
                    starredMessagesCount = starredMessages.size,
                    blockedCount = blocked.size,
                    overridesCount = overrides.size,
                    scheduledCount = scheduled.size,
                    snapshotSmsCount = snapshotCount,
                )
            )
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    /**
     * Merges supported settings and local organization metadata from a validated backup JSON
     * without silently deleting existing pinned, archived, starred, blocked, or scheduled items.
     */
    fun mergeFromBackupJson(rawJson: String): Result<BackupImportSummary> {
        return try {
            val root = JSONObject(rawJson)
            if (root.optString("format") != "messages_local_backup") {
                return Result.failure(IllegalArgumentException("Unrecognized backup file format."))
            }

            root.optJSONObject("preferences")?.let { p ->
                val cur = load()
                val theme = ThemeMode.entries.firstOrNull { it.name == p.optString("themeMode") } ?: cur.themeMode
                val lang = AppLanguage.entries.firstOrNull { it.code == p.optString("language") } ?: cur.language
                val hideBlocked = p.optBoolean("hideBlockedFromInbox", cur.hideBlockedFromInbox)
                val font = AppFontSize.entries.firstOrNull { it.name == p.optString("fontSize") } ?: cur.fontSize
                val useSysFont = p.optBoolean("useSystemFont", cur.useSystemFont)
                val delay = p.optInt("delayedSendSeconds", cur.delayedSendSeconds)
                    .let { if (it in ALLOWED_DELAY_SECONDS) it else cur.delayedSendSeconds }
                val swipeLeft = SwipeAction.entries.firstOrNull { it.name == p.optString("swipeLeftAction") } ?: cur.swipeLeftAction
                val swipeRight = SwipeAction.entries.firstOrNull { it.name == p.optString("swipeRightAction") } ?: cur.swipeRightAction
                val sig = if (p.has("signatureText")) p.optString("signatureText", "") else cur.signatureText
                val quickAccess = p.optBoolean("quickAccessNotificationEnabled", cur.quickAccessNotificationEnabled)
                val engagement = p.optBoolean("engagementNotificationsEnabled", cur.engagementNotificationsEnabled)
                val morning = p.optBoolean("morningNotificationsEnabled", cur.morningNotificationsEnabled)
                val night = p.optBoolean("nightNotificationsEnabled", cur.nightNotificationsEnabled)
                val festival = p.optBoolean("festivalNotificationsEnabled", cur.festivalNotificationsEnabled)
                val feature = p.optBoolean("featureNotificationsEnabled", cur.featureNotificationsEnabled)
                val mHour = p.optInt("morningHour", cur.morningHour).coerceIn(0, 23)
                val mMin = p.optInt("morningMinute", cur.morningMinute).coerceIn(0, 59)
                val nHour = p.optInt("nightHour", cur.nightHour).coerceIn(0, 23)
                val nMin = p.optInt("nightMinute", cur.nightMinute).coerceIn(0, 59)
                val nLang = p.optString("notificationLanguage", cur.notificationLanguage).ifBlank { "system" }
                val incIn = p.optBoolean("includeIndianFestivals", cur.includeIndianFestivals)
                val incIntl = p.optBoolean("includeInternationalDays", cur.includeInternationalDays)
                val incPersonal = p.optBoolean("includePersonalOccasions", cur.includePersonalOccasions)
                val quietStart = p.optInt("quietHoursStartHour", cur.quietHoursStartHour).coerceIn(0, 23)
                val quietEnd = p.optInt("quietHoursEndHour", cur.quietHoursEndHour).coerceIn(0, 23)
                save(
                    cur.copy(
                        themeMode = theme,
                        language = lang,
                        hideBlockedFromInbox = hideBlocked,
                        fontSize = font,
                        useSystemFont = useSysFont,
                        delayedSendSeconds = delay,
                        swipeLeftAction = swipeLeft,
                        swipeRightAction = swipeRight,
                        signatureText = sig,
                        quickAccessNotificationEnabled = quickAccess,
                        engagementNotificationsEnabled = engagement,
                        morningNotificationsEnabled = morning,
                        nightNotificationsEnabled = night,
                        festivalNotificationsEnabled = festival,
                        featureNotificationsEnabled = feature,
                        morningHour = mHour,
                        morningMinute = mMin,
                        nightHour = nHour,
                        nightMinute = nMin,
                        notificationLanguage = nLang,
                        includeIndianFestivals = incIn,
                        includeInternationalDays = incIntl,
                        includePersonalOccasions = incPersonal,
                        quietHoursStartHour = quietStart,
                        quietHoursEndHour = quietEnd,
                    )
                )
            }

            val pinned = loadPinnedThreadIds() + jsonArrayToStringSet(root.optJSONArray("pinnedThreadIds"))
            val archived = loadArchivedThreadIds() + jsonArrayToStringSet(root.optJSONArray("archivedThreadIds"))
            val starredThreads = loadStarredThreadIds() + jsonArrayToStringSet(root.optJSONArray("starredThreadIds"))
            val starredMessages = loadStarredMessageIds() + jsonArrayToStringSet(root.optJSONArray("starredMessageIds"))
            val incomingBlocked = jsonArrayToStringSet(root.optJSONArray("blockedNumbers"))
                .map(::normalizeBlockedKey)
                .filter { it.isNotEmpty() }
                .toSet()
            val blocked = loadBlockedNumbers() + incomingBlocked

            prefs.edit()
                .putStringSet(KEY_PINNED_THREADS, pinned)
                .putStringSet(KEY_ARCHIVED_THREADS, archived)
                .putStringSet(KEY_STARRED_THREADS, starredThreads)
                .putStringSet(KEY_STARRED_MESSAGES, starredMessages)
                .putStringSet(KEY_BLOCKED_NUMBERS, blocked)
                .apply()

            val overrides = loadCategoryOverrides().toMutableMap()
            var importedOverrides = 0
            root.optJSONObject("categoryOverrides")?.let { obj ->
                val keys = obj.keys()
                while (keys.hasNext()) {
                    val k = keys.next()
                    val cat = MessageCategory.entries.firstOrNull {
                        it.name == obj.optString(k) && it != MessageCategory.ALL
                    }
                    if (cat != null) {
                        overrides[k] = cat
                        importedOverrides++
                    }
                }
            }
            persistCategoryOverrides(overrides)

            val existingScheduledById = loadScheduledMessages().associateBy { it.id }.toMutableMap()
            var importedScheduled = 0
            root.optJSONArray("scheduledMessages")?.let { arr ->
                for (i in 0 until arr.length()) {
                    val obj = arr.optJSONObject(i) ?: continue
                    val id = obj.optString("id").takeIf { it.isNotBlank() } ?: continue
                    val recipient = obj.optString("recipient").takeIf { it.isNotBlank() } ?: continue
                    val body = obj.optString("body").takeIf { it.isNotBlank() } ?: continue
                    if (!existingScheduledById.containsKey(id)) {
                        existingScheduledById[id] = ScheduledSms(
                            id = id,
                            recipient = recipient,
                            body = body,
                            scheduledTimeMs = obj.optLong("scheduledTimeMs", 0L),
                            createdAtMs = obj.optLong("createdAtMs", 0L),
                        )
                        importedScheduled++
                    }
                }
            }
            saveScheduledMessages(existingScheduledById.values.toList().sortedBy { it.scheduledTimeMs })

            val snapshotCount = root.optJSONArray("smsSnapshot")?.length() ?: 0
            Result.success(
                BackupImportSummary(
                    archivedCount = jsonArrayToStringSet(root.optJSONArray("archivedThreadIds")).size,
                    starredThreadsCount = jsonArrayToStringSet(root.optJSONArray("starredThreadIds")).size,
                    starredMessagesCount = jsonArrayToStringSet(root.optJSONArray("starredMessageIds")).size,
                    blockedCount = incomingBlocked.size,
                    overridesCount = importedOverrides,
                    scheduledCount = importedScheduled,
                    snapshotSmsCount = snapshotCount,
                )
            )
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    private fun jsonArrayToStringSet(arr: JSONArray?): Set<String> {
        if (arr == null) return emptySet()
        val set = mutableSetOf<String>()
        for (i in 0 until arr.length()) {
            val s = arr.optString(i, "")
            if (s.isNotBlank()) set.add(s)
        }
        return set
    }

    fun cleanupThreadMetadata(threadId: String) {
        removeCategoryOverride(threadId)
        setThreadPinned(threadId, false)
        setThreadArchived(threadId, false)
        setThreadStarred(threadId, false)
    }

    companion object {
        fun normalizeBlockedKey(raw: String): String {
            val trimmed = raw.trim()
            if (trimmed.isEmpty()) return ""
            return if (trimmed.any { it.isLetter() }) {
                trimmed.uppercase()
            } else {
                trimmed.filter { it.isDigit() || it == '+' }
            }
        }

        private const val PREFS_NAME = "messages_local_prefs"
        private const val KEY_THEME_MODE = "theme_mode"
        private const val KEY_LANGUAGE = "app_language"
        private const val KEY_NOTIFICATIONS = "notifications_enabled"
        private const val KEY_ONBOARDING_COMPLETED = "onboarding_completed"
        private const val KEY_SHOW_AD = "show_ad_placeholder"
        private const val KEY_SIM_AD_UNAVAILABLE = "sim_ad_unavailable"
        private const val KEY_AI_PRIVACY_ACK = "ai_privacy_ack"
        private const val KEY_CLOUD_GEMINI_ENABLED = "cloud_gemini_enabled"
        private const val KEY_HIDE_BLOCKED = "hide_blocked_from_inbox"
        private const val KEY_CATEGORY_OVERRIDES = "category_overrides"
        private const val KEY_PINNED_THREADS = "pinned_thread_ids"
        private const val KEY_ARCHIVED_THREADS = "archived_thread_ids"
        private const val KEY_STARRED_THREADS = "starred_thread_ids"
        private const val KEY_STARRED_MESSAGES = "starred_message_ids"
        private const val KEY_BLOCKED_NUMBERS = "blocked_numbers"
        private val ALLOWED_DELAY_SECONDS = setOf(0, 3, 5, 10)
        private const val KEY_FONT_SIZE = "app_font_size"
        private const val KEY_USE_SYSTEM_FONT = "use_system_font"
        private const val KEY_DELAYED_SEND_SEC = "delayed_send_seconds"
        private const val KEY_SWIPE_LEFT = "swipe_left_action"
        private const val KEY_SWIPE_RIGHT = "swipe_right_action"
        private const val KEY_SIGNATURE_TEXT = "signature_text"
        private const val KEY_SCHEDULED_SMS = "scheduled_sms_items"
        private const val KEY_QUICK_ACCESS_NOTIF = "quick_access_notif_enabled"
        private const val KEY_ENGAGEMENT_NOTIF = "engagement_notif_enabled"
        private const val KEY_MORNING_NOTIF = "morning_notif_enabled"
        private const val KEY_NIGHT_NOTIF = "night_notif_enabled"
        private const val KEY_FESTIVAL_NOTIF = "festival_notif_enabled"
        private const val KEY_FEATURE_NOTIF = "feature_notif_enabled"
        private const val KEY_MORNING_HOUR = "morning_notif_hour"
        private const val KEY_MORNING_MIN = "morning_notif_minute"
        private const val KEY_NIGHT_HOUR = "night_notif_hour"
        private const val KEY_NIGHT_MIN = "night_notif_minute"
        private const val KEY_NOTIF_LANG = "notif_language"
        private const val KEY_INCLUDE_INDIAN = "notif_include_indian"
        private const val KEY_INCLUDE_INTL = "notif_include_intl"
        private const val KEY_INCLUDE_PERSONAL = "notif_include_personal"
        private const val KEY_QUIET_START_HOUR = "quiet_hours_start_hour"
        private const val KEY_QUIET_END_HOUR = "quiet_hours_end_hour"
    }
}
