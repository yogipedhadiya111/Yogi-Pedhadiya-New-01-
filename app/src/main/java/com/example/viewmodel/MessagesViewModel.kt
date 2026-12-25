package com.example.viewmodel

import android.app.Application
import android.text.format.DateFormat
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.analytics.AppAnalytics
import com.example.data.PreferencesStore
import com.example.model.AppFontSize
import com.example.model.AppLanguage
import com.example.model.AppPreferencesState
import com.example.model.AppScreen
import com.example.model.AppTab
import com.example.model.ChatMessage
import com.example.model.Conversation
import com.example.model.DeliveryState
import com.example.model.InboxUiState
import com.example.model.MessageCategory
import com.example.model.OnboardingStep
import com.example.model.ScheduledSms
import com.example.model.SmsLoadState
import com.example.model.SwipeAction
import com.example.model.ThemeMode
import com.example.notifications.EngagementAnalytics
import com.example.notifications.EngagementScheduler
import com.example.notifications.NotificationHelper
import com.example.notifications.db.EngagementRepository
import com.example.notifications.db.EngagementStats
import com.example.notifications.db.PersonalOccasionEntity
import com.example.sms.DefaultSmsHelper
import com.example.sms.RealSmsReadResult
import com.example.sms.SmsClassifier
import org.json.JSONArray
import org.json.JSONObject
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import java.util.Date
import java.util.UUID

class MessagesViewModel(application: Application) : AndroidViewModel(application) {

    private val prefsStore = PreferencesStore(application)
    private val engagementRepo = EngagementRepository(application)
    private val _uiState = MutableStateFlow(
        InboxUiState(
            conversations = emptyList(),
            scheduledMessages = prefsStore.loadScheduledMessages(),
            blockedNumbers = prefsStore.loadBlockedNumbers(),
            preferences = prefsStore.load(),
            isDefaultSmsApp = DefaultSmsHelper.isDefaultSmsApp(application),
            hasSmsReadPermission = DefaultSmsHelper.hasReadSmsPermission(application),
            hasSmsSendPermission = DefaultSmsHelper.hasSendSmsPermission(application),
            onboardingStep = OnboardingStep.SPLASH,
        )
    )
    val uiState: StateFlow<InboxUiState> = _uiState.asStateFlow()

    val personalOccasions: StateFlow<List<PersonalOccasionEntity>> =
        engagementRepo.personalOccasions.stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5000),
            initialValue = emptyList(),
        )

    val engagementStats: StateFlow<EngagementStats> =
        engagementRepo.statsFlow.stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5000),
            initialValue = EngagementStats(),
        )

    private var pendingNotificationAction: String? = null
    private var pendingGreetingText: String? = null

    init {
        viewModelScope.launch {
            runCatching { engagementRepo.ensureSeeded() }
        }
    }

    fun finishSplash() {
        val ctx = getApplication<Application>()
        val isDefault = DefaultSmsHelper.isDefaultSmsApp(ctx)
        val hasRead = DefaultSmsHelper.hasReadSmsPermission(ctx)
        val hasSend = DefaultSmsHelper.hasSendSmsPermission(ctx)
        val prefs = _uiState.value.preferences

        val nextStep = when {
            !prefs.onboardingCompleted -> OnboardingStep.WELCOME
            !isDefault || !hasRead -> OnboardingStep.DEFAULT_SMS_SETUP
            else -> OnboardingStep.DONE
        }
        _uiState.update {
            it.copy(
                isDefaultSmsApp = isDefault,
                hasSmsReadPermission = hasRead,
                hasSmsSendPermission = hasSend,
                onboardingStep = nextStep,
            )
        }
        if (nextStep == OnboardingStep.DONE) {
            loadRealSms()
            consumePendingNotificationAction()
        }
    }

    fun continueFromWelcome() {
        val ctx = getApplication<Application>()
        val isDefault = DefaultSmsHelper.isDefaultSmsApp(ctx)
        val hasRead = DefaultSmsHelper.hasReadSmsPermission(ctx)
        _uiState.update {
            it.copy(
                isDefaultSmsApp = isDefault,
                hasSmsReadPermission = hasRead,
                hasSmsSendPermission = DefaultSmsHelper.hasSendSmsPermission(ctx),
                onboardingStep = if (isDefault && hasRead) {
                    OnboardingStep.LANGUAGE_SELECTION
                } else {
                    OnboardingStep.DEFAULT_SMS_SETUP
                },
            )
        }
    }

    fun refreshDefaultSmsState(fromRoleResult: Boolean = false) {
        val ctx = getApplication<Application>()
        val wasEligible = _uiState.value.isDefaultSmsApp && _uiState.value.hasSmsReadPermission
        val isDefault = DefaultSmsHelper.isDefaultSmsApp(ctx)
        val hasRead = DefaultSmsHelper.hasReadSmsPermission(ctx)
        val hasSend = DefaultSmsHelper.hasSendSmsPermission(ctx)

        _uiState.update { current ->
            val declinedNow = fromRoleResult && (!isDefault || !hasRead)
            val nextStep = when {
                current.onboardingStep == OnboardingStep.DEFAULT_SMS_SETUP && isDefault && hasRead -> {
                    if (!current.preferences.onboardingCompleted) {
                        OnboardingStep.LANGUAGE_SELECTION
                    } else {
                        OnboardingStep.DONE
                    }
                }
                current.onboardingStep == OnboardingStep.DONE && (!isDefault || !hasRead) -> {
                    // Immediately stop accessing SMS if role/permission revoked.
                    OnboardingStep.DEFAULT_SMS_SETUP
                }
                else -> current.onboardingStep
            }
            val clearedConversations = if (!isDefault || !hasRead) emptyList() else current.conversations
            current.copy(
                isDefaultSmsApp = isDefault,
                hasSmsReadPermission = hasRead,
                hasSmsSendPermission = hasSend,
                roleDeclined = if (isDefault && hasRead) false else (current.roleDeclined || declinedNow),
                onboardingStep = nextStep,
                conversations = clearedConversations,
                smsLoadState = if (!isDefault || !hasRead) SmsLoadState.Idle else current.smsLoadState,
                screen = if (!isDefault || !hasRead) AppScreen.Home else current.screen,
            )
        }

        if (fromRoleResult && !wasEligible && isDefault && hasRead) {
            AppAnalytics.logDefaultSmsRoleGranted(ctx)
        }

        if (isDefault && hasRead && _uiState.value.onboardingStep == OnboardingStep.DONE) {
            loadRealSms()
            consumePendingNotificationAction()
        }
    }

    fun completeLanguageOnboarding() {
        val ctx = getApplication<Application>()
        updatePrefs { it.copy(onboardingCompleted = true) }
        _uiState.update { it.copy(onboardingStep = OnboardingStep.DONE, screen = AppScreen.Home) }
        AppAnalytics.logOnboardingComplete(ctx, _uiState.value.preferences.language.name)
        loadRealSms()
        consumePendingNotificationAction()
    }

    fun loadRealSms() {
        val ctx = getApplication<Application>()
        if (!DefaultSmsHelper.isDefaultSmsApp(ctx) || !DefaultSmsHelper.hasReadSmsPermission(ctx)) {
            _uiState.update {
                it.copy(
                    conversations = emptyList(),
                    smsLoadState = SmsLoadState.Idle,
                    isDefaultSmsApp = DefaultSmsHelper.isDefaultSmsApp(ctx),
                    hasSmsReadPermission = DefaultSmsHelper.hasReadSmsPermission(ctx),
                )
            }
            return
        }

        _uiState.update { it.copy(smsLoadState = SmsLoadState.Loading) }
        viewModelScope.launch {
            val overrides = prefsStore.loadCategoryOverrides()
            val archived = prefsStore.loadArchivedThreadIds()
            val pinned = prefsStore.loadPinnedThreadIds()
            val starredThreads = prefsStore.loadStarredThreadIds()
            val starredMessages = prefsStore.loadStarredMessageIds()
            val blocked = prefsStore.loadBlockedNumbers()
            val scheduled = prefsStore.loadScheduledMessages()
            when (
                val result = DefaultSmsHelper.readLocalConversations(
                    context = ctx,
                    categoryOverrides = overrides,
                    archivedThreadIds = archived,
                    starredThreadIds = starredThreads,
                    starredMessageIds = starredMessages,
                    pinnedThreadIds = pinned,
                )
            ) {
                is RealSmsReadResult.Success -> {
                    _uiState.update {
                        it.copy(
                            conversations = result.conversations,
                            blockedNumbers = blocked,
                            scheduledMessages = scheduled,
                            smsLoadState = SmsLoadState.Loaded,
                        )
                    }
                }

                RealSmsReadResult.NotAuthorized -> {
                    _uiState.update {
                        it.copy(
                            conversations = emptyList(),
                            smsLoadState = SmsLoadState.Idle,
                            onboardingStep = OnboardingStep.DEFAULT_SMS_SETUP,
                            isDefaultSmsApp = DefaultSmsHelper.isDefaultSmsApp(ctx),
                            hasSmsReadPermission = DefaultSmsHelper.hasReadSmsPermission(ctx),
                        )
                    }
                }

                is RealSmsReadResult.Failure -> {
                    _uiState.update {
                        it.copy(
                            conversations = emptyList(),
                            smsLoadState = SmsLoadState.Error(result.errorMessage),
                        )
                    }
                }
            }
        }
    }

    fun onRoleOrPermissionDeclined() {
        _uiState.update { it.copy(roleDeclined = true) }
    }

    fun selectTab(tab: AppTab) {
        _uiState.update { it.copy(selectedTab = tab, screen = AppScreen.Home) }
    }

    fun selectCategory(category: MessageCategory) {
        _uiState.update { it.copy(selectedCategory = category) }
    }

    /**
     * Manually overrides a conversation's primary category locally on-device.
     * Pass [category] = null to reset back to the automatic local classification.
     * Never modifies or uploads original SMS content.
     */
    fun setConversationCategory(conversationId: String, category: MessageCategory?) {
        if (category == MessageCategory.ALL) return
        val target = _uiState.value.conversations.firstOrNull { it.id == conversationId } ?: return
        prefsStore.saveCategoryOverride(target.threadId, category)
        _uiState.update { state ->
            state.copy(
                conversations = state.conversations.map { conv ->
                    if (conv.id == conversationId) {
                        val effective = category ?: conv.autoCategory
                        val otpCode = if (effective == MessageCategory.OTPS) {
                            conv.otpCode ?: SmsClassifier.extractOtpCode(
                                conv.messages.lastOrNull()?.body ?: conv.preview
                            )
                        } else {
                            null
                        }
                        conv.copy(
                            category = effective,
                            isManualCategory = category != null,
                            otpCode = otpCode,
                        )
                    } else {
                        conv
                    }
                },
            )
        }
    }

    fun updateSearchQuery(query: String) {
        _uiState.update { it.copy(searchQuery = query) }
    }

    fun openConversation(conversationId: String) {
        AppAnalytics.logMessageScreenOpen(getApplication<Application>(), source = "thread")
        _uiState.update { state ->
            state.copy(screen = AppScreen.ConversationDetail(conversationId))
        }
    }

    fun openSettings() {
        _uiState.update { it.copy(screen = AppScreen.Settings) }
    }

    fun openLanguageSettings() {
        _uiState.update { it.copy(screen = AppScreen.LanguageSettings) }
    }

    fun openArchived() {
        _uiState.update { it.copy(screen = AppScreen.Archived) }
    }

    fun openScheduled() {
        _uiState.update {
            it.copy(
                scheduledMessages = prefsStore.loadScheduledMessages(),
                screen = AppScreen.Scheduled,
            )
        }
    }

    fun openStarred() {
        _uiState.update { it.copy(screen = AppScreen.Starred) }
    }

    fun openBlockAndSpam() {
        _uiState.update {
            it.copy(
                blockedNumbers = prefsStore.loadBlockedNumbers(),
                screen = AppScreen.BlockAndSpam,
            )
        }
    }

    fun openBlockedNumbers() {
        _uiState.update {
            it.copy(
                blockedNumbers = prefsStore.loadBlockedNumbers(),
                screen = AppScreen.BlockedNumbers,
            )
        }
    }

    fun openBackupRestore() {
        _uiState.update { it.copy(screen = AppScreen.BackupRestore) }
    }

    fun openMenu() {
        _uiState.update { it.copy(screen = AppScreen.Menu) }
    }

    fun openThemeMode() {
        _uiState.update { it.copy(screen = AppScreen.ThemeMode) }
    }

    fun openNotificationSettings() {
        _uiState.update { it.copy(screen = AppScreen.NotificationSettings) }
    }

    fun navigateHome() {
        _uiState.update { it.copy(screen = AppScreen.Home) }
    }

    fun handleNotificationAction(action: String?, greetingText: String? = null) {
        if (action.isNullOrBlank()) return
        if (_uiState.value.onboardingStep != OnboardingStep.DONE) {
            pendingNotificationAction = action
            pendingGreetingText = greetingText
            return
        }
        applyNotificationAction(action, greetingText)
    }

    private fun consumePendingNotificationAction() {
        val action = pendingNotificationAction ?: return
        val greeting = pendingGreetingText
        pendingNotificationAction = null
        pendingGreetingText = null
        applyNotificationAction(action, greeting)
    }

    private fun applyNotificationAction(action: String, greetingText: String?) {
        val ctx = getApplication<Application>()
        when (action) {
            NotificationHelper.ACTION_OPEN_INBOX -> {
                _uiState.update {
                    it.copy(
                        selectedTab = AppTab.INBOX,
                        screen = AppScreen.Home,
                    )
                }
            }
            NotificationHelper.ACTION_NEW_SMS -> {
                _uiState.update {
                    it.copy(
                        selectedTab = AppTab.INBOX,
                        screen = AppScreen.Home,
                        showNewMessageDialog = true,
                        pendingMessageBody = null,
                    )
                }
            }
            NotificationHelper.ACTION_SEND_WISH -> {
                EngagementAnalytics.record(
                    context = ctx,
                    eventType = EngagementRepository.EVENT_COMPOSER_OPENED,
                    category = "GREETING",
                )
                _uiState.update {
                    it.copy(
                        selectedTab = AppTab.INBOX,
                        screen = AppScreen.Home,
                        showNewMessageDialog = true,
                        pendingRecipientNumber = null,
                        pendingMessageBody = greetingText,
                    )
                }
            }
            NotificationHelper.ACTION_OPEN_ARCHIVE -> openArchived()
            NotificationHelper.ACTION_OPEN_AI_CHAT -> selectTab(AppTab.AI_CHAT)
            NotificationHelper.ACTION_OPEN_SEARCH -> {
                _uiState.update {
                    it.copy(
                        selectedTab = AppTab.INBOX,
                        selectedCategory = MessageCategory.ALL,
                        screen = AppScreen.Home,
                    )
                }
            }
            NotificationHelper.ACTION_OPEN_BACKUP -> openBackupRestore()
            NotificationHelper.ACTION_OPEN_STARRED -> openStarred()
            NotificationHelper.ACTION_OPEN_SCHEDULED -> openScheduled()
            NotificationHelper.ACTION_OPEN_THEME -> openThemeMode()
            NotificationHelper.ACTION_OPEN_SETTINGS -> openSettings()
            NotificationHelper.ACTION_OPEN_NOTIF_SETTINGS -> openNotificationSettings()
        }
    }

    fun setConversationPinned(conversationId: String, pinned: Boolean) {
        setConversationsPinned(listOf(conversationId), pinned)
    }

    fun setConversationsPinned(conversationIds: Collection<String>, pinned: Boolean) {
        val idSet = conversationIds.toSet()
        if (idSet.isEmpty()) return
        val threadIds = _uiState.value.conversations
            .filter { it.id in idSet }
            .map { it.threadId }
        if (threadIds.isEmpty()) return
        prefsStore.setThreadsPinned(threadIds, pinned)
        _uiState.update { state ->
            state.copy(
                conversations = state.conversations
                    .map { conv ->
                        if (conv.id in idSet) conv.copy(isPinned = pinned) else conv
                    }
                    .sortedWith(
                        compareByDescending<Conversation> { it.isPinned }
                            .thenByDescending { conv -> conv.messages.maxOfOrNull { it.timestampMs } ?: 0L }
                    ),
            )
        }
    }

    fun setConversationArchived(conversationId: String, archived: Boolean) {
        setConversationsArchived(listOf(conversationId), archived)
    }

    fun setConversationsArchived(conversationIds: Collection<String>, archived: Boolean) {
        val idSet = conversationIds.toSet()
        if (idSet.isEmpty()) return
        val threadIds = _uiState.value.conversations
            .filter { it.id in idSet }
            .map { it.threadId }
        if (threadIds.isEmpty()) return
        prefsStore.setThreadsArchived(threadIds, archived)
        _uiState.update { state ->
            state.copy(
                conversations = state.conversations.map { conv ->
                    if (conv.id in idSet) conv.copy(isArchived = archived) else conv
                },
            )
        }
    }

    fun setConversationStarred(conversationId: String, starred: Boolean) {
        setConversationsStarred(listOf(conversationId), starred)
    }

    fun setConversationsStarred(conversationIds: Collection<String>, starred: Boolean) {
        val idSet = conversationIds.toSet()
        if (idSet.isEmpty()) return
        val threadIds = _uiState.value.conversations
            .filter { it.id in idSet }
            .map { it.threadId }
        if (threadIds.isEmpty()) return
        prefsStore.setThreadsStarred(threadIds, starred)
        _uiState.update { state ->
            state.copy(
                conversations = state.conversations.map { conv ->
                    if (conv.id in idSet) conv.copy(isStarred = starred) else conv
                },
            )
        }
    }

    fun blockConversations(conversationIds: Collection<String>): Int {
        val idSet = conversationIds.toSet()
        val targets = _uiState.value.conversations.filter { it.id in idSet }
        var added = 0
        targets.forEach { conv ->
            val key = conv.phoneNumber?.takeIf { it.isNotBlank() } ?: conv.senderName
            if (setNumberBlocked(key, true)) added++
        }
        return added
    }

    fun markConversationsAsRead(
        conversationIds: Collection<String>,
        onResult: (Result<Int>) -> Unit,
    ) {
        val idSet = conversationIds.toSet()
        val threadIds = _uiState.value.conversations
            .filter { it.id in idSet }
            .map { it.threadId }
        if (threadIds.isEmpty()) {
            onResult(Result.success(0))
            return
        }
        val ctx = getApplication<Application>()
        viewModelScope.launch {
            val result = DefaultSmsHelper.markThreadsAsRead(ctx, threadIds)
            if (result.isSuccess) {
                _uiState.update { state ->
                    state.copy(
                        conversations = state.conversations.map { conv ->
                            if (conv.id in idSet) conv.copy(unreadCount = 0) else conv
                        },
                    )
                }
            }
            onResult(result)
        }
    }

    fun setMessageStarred(conversationId: String, messageId: String, starred: Boolean) {
        prefsStore.setMessageStarred(messageId, starred)
        _uiState.update { state ->
            state.copy(
                conversations = state.conversations.map { conv ->
                    if (conv.id == conversationId) {
                        conv.copy(
                            messages = conv.messages.map { msg ->
                                if (msg.id == messageId) msg.copy(isStarred = starred) else msg
                            },
                        )
                    } else {
                        conv
                    }
                },
            )
        }
    }

    fun setNumberBlocked(number: String, blocked: Boolean): Boolean {
        val normalized = PreferencesStore.normalizeBlockedKey(number)
        if (normalized.isEmpty()) return false
        prefsStore.setNumberBlocked(normalized, blocked)
        _uiState.update { state ->
            val updated = state.blockedNumbers.toMutableSet()
            if (blocked) updated.add(normalized) else updated.remove(normalized)
            state.copy(blockedNumbers = updated)
        }
        return true
    }

    fun isConversationBlocked(conversation: Conversation): Boolean {
        val blocked = _uiState.value.blockedNumbers
        if (blocked.isEmpty()) return false
        val phoneKey = conversation.phoneNumber?.let { PreferencesStore.normalizeBlockedKey(it) }.orEmpty()
        val nameKey = PreferencesStore.normalizeBlockedKey(conversation.senderName)
        return (phoneKey.isNotEmpty() && phoneKey in blocked) ||
            (nameKey.isNotEmpty() && nameKey in blocked)
    }

    fun setHideBlockedFromInbox(hide: Boolean) = updatePrefs {
        it.copy(hideBlockedFromInbox = hide)
    }

    fun markAllAsRead(onResult: (Result<Int>) -> Unit) {
        val ctx = getApplication<Application>()
        viewModelScope.launch {
            val result = DefaultSmsHelper.markAllAsRead(ctx)
            if (result.isSuccess) {
                _uiState.update { state ->
                    state.copy(
                        conversations = state.conversations.map { it.copy(unreadCount = 0) },
                    )
                }
            }
            onResult(result)
        }
    }

    fun scheduleSms(recipient: String, body: String, scheduledTimeMs: Long): Boolean {
        val cleanRecipient = recipient.trim()
        val cleanBody = body.trim()
        if (cleanRecipient.isEmpty() || cleanBody.isEmpty()) return false
        val item = ScheduledSms(
            id = "sched_${UUID.randomUUID()}",
            recipient = cleanRecipient,
            body = cleanBody,
            scheduledTimeMs = scheduledTimeMs,
            createdAtMs = System.currentTimeMillis(),
        )
        val next = (_uiState.value.scheduledMessages + item).sortedBy { it.scheduledTimeMs }
        prefsStore.saveScheduledMessages(next)
        _uiState.update { it.copy(scheduledMessages = next) }
        return true
    }

    fun deleteScheduledSms(id: String) {
        val next = _uiState.value.scheduledMessages.filterNot { it.id == id }
        prefsStore.saveScheduledMessages(next)
        _uiState.update { it.copy(scheduledMessages = next) }
    }

    fun sendScheduledSmsNow(id: String, onResult: (Result<Unit>) -> Unit) {
        val item = _uiState.value.scheduledMessages.firstOrNull { it.id == id } ?: return
        val ctx = getApplication<Application>()
        viewModelScope.launch {
            val result = DefaultSmsHelper.sendRealSms(ctx, item.recipient, item.body)
            if (result.isSuccess) {
                deleteScheduledSms(id)
                loadRealSms()
            }
            onResult(result)
        }
    }

    fun buildBackupJson(includeMessageSnapshot: Boolean): String {
        val snapshot = if (includeMessageSnapshot) {
            JSONArray().apply {
                _uiState.value.conversations.forEach { conv ->
                    conv.messages.forEach { msg ->
                        put(
                            JSONObject().apply {
                                put("threadId", conv.threadId)
                                put("sender", conv.senderName)
                                put("body", msg.body)
                                put("timestampMs", msg.timestampMs)
                                put("isOutgoing", msg.isOutgoing)
                            }
                        )
                    }
                }
            }
        } else {
            null
        }
        return prefsStore.buildBackupJson(includeMessageSnapshot, snapshot)
    }

    fun restoreBackupJson(rawJson: String): Result<PreferencesStore.BackupImportSummary> {
        val result = prefsStore.restoreFromBackupJson(rawJson)
        if (result.isSuccess) {
            reloadAfterBackupRestore()
        }
        return result
    }

    fun reloadAfterBackupRestore() {
        _uiState.update {
            it.copy(
                preferences = prefsStore.load(),
                blockedNumbers = prefsStore.loadBlockedNumbers(),
                scheduledMessages = prefsStore.loadScheduledMessages(),
            )
        }
        loadRealSms()
    }

    fun openNewMessageDialog(prefillRecipient: String? = null) {
        _uiState.update {
            it.copy(
                showNewMessageDialog = true,
                pendingRecipientNumber = prefillRecipient,
            )
        }
    }

    fun dismissNewMessageDialog() {
        _uiState.update {
            it.copy(
                showNewMessageDialog = false,
                pendingRecipientNumber = null,
                pendingMessageBody = null,
            )
        }
    }

    fun createNewConversation(recipientNumber: String, initialMessage: String) {
        val cleanRecipient = recipientNumber.trim()
        val cleanBody = initialMessage.trim()
        if (cleanRecipient.isEmpty()) return

        val existing = _uiState.value.conversations.firstOrNull {
            it.phoneNumber == cleanRecipient ||
                it.senderName.equals(cleanRecipient, ignoreCase = true)
        }
        dismissNewMessageDialog()

        if (existing != null) {
            openConversation(existing.id)
            if (cleanBody.isNotEmpty()) {
                sendMessage(existing.id, cleanBody)
            }
            return
        }

        val nowMs = System.currentTimeMillis()
        val nowLabel = currentTimeLabel()
        val newId = "new_${UUID.randomUUID()}"
        val newConv = Conversation(
            id = newId,
            threadId = newId,
            senderName = cleanRecipient,
            phoneNumber = cleanRecipient,
            category = MessageCategory.PERSONAL,
            preview = cleanBody,
            timestampLabel = nowLabel,
            avatarColorIndex = _uiState.value.conversations.size % 5,
            messages = emptyList(),
        )
        _uiState.update { state ->
            state.copy(
                conversations = listOf(newConv) + state.conversations,
                selectedTab = AppTab.INBOX,
                screen = AppScreen.ConversationDetail(newId),
            )
        }
        if (cleanBody.isNotEmpty()) {
            sendMessage(newId, cleanBody)
        }
    }

    fun sendMessage(conversationId: String, text: String) {
        val trimmed = text.trim()
        if (trimmed.isEmpty()) return
        val sig = _uiState.value.preferences.signatureText.trim()
        val body = if (sig.isNotEmpty() && !trimmed.endsWith(sig)) {
            "$trimmed\n\n$sig"
        } else {
            trimmed
        }

        val messageId = "msg_${UUID.randomUUID()}"
        val nowMs = System.currentTimeMillis()
        val timestamp = currentTimeLabel()
        val outgoing = ChatMessage(
            id = messageId,
            body = body,
            timestampLabel = timestamp,
            timestampMs = nowMs,
            isOutgoing = true,
            deliveryState = DeliveryState.SENDING,
        )

        _uiState.update { state ->
            state.copy(
                conversations = state.conversations.map { conv ->
                    if (conv.id == conversationId) {
                        conv.copy(
                            preview = body,
                            timestampLabel = timestamp,
                            messages = conv.messages + outgoing,
                        )
                    } else {
                        conv
                    }
                },
            )
        }

        dispatchRealSms(conversationId, messageId, body)
    }

    fun retryMessage(conversationId: String, messageId: String) {
        val body = _uiState.value.conversations
            .firstOrNull { it.id == conversationId }
            ?.messages
            ?.firstOrNull { it.id == messageId }
            ?.body ?: return

        updateMessageDeliveryState(conversationId, messageId, DeliveryState.SENDING)
        dispatchRealSms(conversationId, messageId, body)
    }

    private fun dispatchRealSms(
        conversationId: String,
        messageId: String,
        body: String,
    ) {
        val conversation = _uiState.value.conversations.firstOrNull { it.id == conversationId } ?: return
        val recipient = conversation.phoneNumber
        val ctx = getApplication<Application>()

        if (recipient.isNullOrBlank()) {
            updateMessageDeliveryState(conversationId, messageId, DeliveryState.FAILED)
            return
        }

        viewModelScope.launch {
            val result = DefaultSmsHelper.sendRealSms(ctx, recipient, body)
            updateMessageDeliveryState(
                conversationId = conversationId,
                messageId = messageId,
                newState = if (result.isSuccess) DeliveryState.SENT_SMS_SUBMITTED else DeliveryState.FAILED,
            )
            if (result.isSuccess) {
                loadRealSms()
            }
        }
    }

    private fun updateMessageDeliveryState(
        conversationId: String,
        messageId: String,
        newState: DeliveryState,
    ) {
        _uiState.update { state ->
            state.copy(
                conversations = state.conversations.map { conv ->
                    if (conv.id == conversationId) {
                        conv.copy(
                            messages = conv.messages.map { msg ->
                                if (msg.id == messageId) msg.copy(deliveryState = newState) else msg
                            },
                        )
                    } else {
                        conv
                    }
                },
            )
        }
    }

    fun deleteConversation(conversationId: String, onResult: (Boolean) -> Unit) {
        deleteConversations(listOf(conversationId)) { deleted, _, _ ->
            onResult(deleted > 0)
        }
    }

    fun deleteConversations(
        conversationIds: Collection<String>,
        onResult: (deletedCount: Int, failedCount: Int, errorMessage: String?) -> Unit,
    ) {
        val idSet = conversationIds.toSet()
        val targets = _uiState.value.conversations.filter { it.id in idSet }
        if (targets.isEmpty()) {
            onResult(0, 0, null)
            return
        }
        val ctx = getApplication<Application>()

        viewModelScope.launch {
            val deletedIds = mutableSetOf<String>()
            var failedCount = 0
            var firstError: String? = null
            for (conv in targets) {
                val result = if (conv.threadId.startsWith("new_")) {
                    Result.success(Unit)
                } else {
                    DefaultSmsHelper.deleteThread(ctx, conv.threadId)
                }
                if (result.isSuccess) {
                    prefsStore.cleanupThreadMetadata(conv.threadId)
                    deletedIds.add(conv.id)
                } else {
                    failedCount++
                    if (firstError == null) {
                        firstError = result.exceptionOrNull()?.localizedMessage
                    }
                }
            }
            if (deletedIds.isNotEmpty()) {
                _uiState.update { state ->
                    state.copy(
                        conversations = state.conversations.filterNot { it.id in deletedIds },
                        screen = if (state.screen is AppScreen.ConversationDetail &&
                            state.screen.conversationId in deletedIds
                        ) {
                            AppScreen.Home
                        } else {
                            state.screen
                        },
                    )
                }
            }
            onResult(deletedIds.size, failedCount, firstError)
        }
    }

    fun updateThemeMode(mode: ThemeMode) = updatePrefs { it.copy(themeMode = mode) }

    fun updateLanguage(language: AppLanguage) = updatePrefs { it.copy(language = language) }

    fun setNotificationsEnabled(enabled: Boolean) = updatePrefs { it.copy(notificationsEnabled = enabled) }

    fun setQuickAccessNotificationEnabled(enabled: Boolean) {
        val ctx = getApplication<Application>()
        updatePrefs { it.copy(quickAccessNotificationEnabled = enabled) }
        NotificationHelper.showOrCancelQuickAccess(
            context = ctx,
            enabled = enabled,
            userToggledOn = enabled,
        )
        AppAnalytics.logNotificationPreferencesChanged(ctx, "QUICK_ACCESS")
    }

    fun setEngagementNotificationsEnabled(enabled: Boolean) {
        val ctx = getApplication<Application>()
        updatePrefs { it.copy(engagementNotificationsEnabled = enabled, featureNotificationsEnabled = enabled) }
        EngagementScheduler.syncFromPreferences(ctx, _uiState.value.preferences)
        EngagementAnalytics.record(ctx, EngagementRepository.EVENT_PREF_CHANGED, "FEATURE")
        AppAnalytics.logNotificationPreferencesChanged(ctx, "FEATURE")
    }

    fun setMorningNotificationsEnabled(enabled: Boolean) = updateEngagementPref("MORNING") {
        it.copy(morningNotificationsEnabled = enabled)
    }

    fun setNightNotificationsEnabled(enabled: Boolean) = updateEngagementPref("NIGHT") {
        it.copy(nightNotificationsEnabled = enabled)
    }

    fun setFestivalNotificationsEnabled(enabled: Boolean) = updateEngagementPref("FESTIVAL") {
        it.copy(festivalNotificationsEnabled = enabled)
    }

    fun setFeatureNotificationsEnabled(enabled: Boolean) = updateEngagementPref("FEATURE") {
        it.copy(featureNotificationsEnabled = enabled, engagementNotificationsEnabled = enabled)
    }

    fun setMorningTime(hour: Int, minute: Int) = updateEngagementPref("MORNING_TIME") {
        it.copy(morningHour = hour.coerceIn(0, 23), morningMinute = minute.coerceIn(0, 59))
    }

    fun setNightTime(hour: Int, minute: Int) = updateEngagementPref("NIGHT_TIME") {
        it.copy(nightHour = hour.coerceIn(0, 23), nightMinute = minute.coerceIn(0, 59))
    }

    fun setNotificationLanguage(langCode: String) = updateEngagementPref("LANGUAGE") {
        it.copy(notificationLanguage = langCode)
    }

    fun setRegionalFestivalPrefs(indian: Boolean, intl: Boolean, personal: Boolean) =
        updateEngagementPref("REGION") {
            it.copy(
                includeIndianFestivals = indian,
                includeInternationalDays = intl,
                includePersonalOccasions = personal,
            )
        }

    fun disableAllEngagementNotifications() {
        val ctx = getApplication<Application>()
        updatePrefs {
            it.copy(
                engagementNotificationsEnabled = false,
                morningNotificationsEnabled = false,
                nightNotificationsEnabled = false,
                festivalNotificationsEnabled = false,
                featureNotificationsEnabled = false,
            )
        }
        EngagementScheduler.cancelAll(ctx)
        EngagementAnalytics.record(ctx, EngagementRepository.EVENT_PREF_CHANGED, "DISABLE_ALL")
        AppAnalytics.logNotificationPreferencesChanged(ctx, "DISABLE_ALL")
    }

    fun addPersonalOccasion(
        title: String,
        personName: String,
        month: Int,
        day: Int,
        type: String,
        note: String,
    ) {
        viewModelScope.launch {
            engagementRepo.addPersonalOccasion(title, personName, month, day, type, note)
        }
    }

    fun deletePersonalOccasion(id: Int) {
        viewModelScope.launch {
            engagementRepo.deletePersonalOccasion(id)
        }
    }

    private fun updateEngagementPref(
        category: String,
        transform: (AppPreferencesState) -> AppPreferencesState,
    ) {
        val ctx = getApplication<Application>()
        updatePrefs(transform)
        EngagementScheduler.syncFromPreferences(ctx, _uiState.value.preferences)
        EngagementAnalytics.record(ctx, EngagementRepository.EVENT_PREF_CHANGED, category)
        AppAnalytics.logNotificationPreferencesChanged(ctx, category)
    }

    fun setQuietHours(startHour: Int, endHour: Int) {
        val ctx = getApplication<Application>()
        updatePrefs {
            it.copy(
                quietHoursStartHour = startHour.coerceIn(0, 23),
                quietHoursEndHour = endHour.coerceIn(0, 23),
            )
        }
        EngagementAnalytics.record(ctx, EngagementRepository.EVENT_PREF_CHANGED, "QUIET_HOURS")
        AppAnalytics.logNotificationPreferencesChanged(ctx, "QUIET_HOURS")
    }

    fun setShowAdPlaceholder(show: Boolean) = updatePrefs { it.copy(showAdPlaceholder = show) }

    fun setSimulateAdUnavailable(unavailable: Boolean) = updatePrefs {
        it.copy(simulateAdUnavailable = unavailable)
    }

    fun updateFontSize(fontSize: AppFontSize) = updatePrefs { it.copy(fontSize = fontSize) }

    fun setUseSystemFont(useSystem: Boolean) = updatePrefs { it.copy(useSystemFont = useSystem) }

    fun setDelayedSendSeconds(seconds: Int) = updatePrefs {
        it.copy(delayedSendSeconds = if (seconds in setOf(0, 3, 5, 10)) seconds else 0)
    }

    fun setSwipeLeftAction(action: SwipeAction) = updatePrefs { it.copy(swipeLeftAction = action) }

    fun setSwipeRightAction(action: SwipeAction) = updatePrefs { it.copy(swipeRightAction = action) }

    fun setSignatureText(signature: String) = updatePrefs { it.copy(signatureText = signature.trim()) }

    fun acknowledgeAiPrivacy() = updatePrefs { it.copy(hasAcknowledgedAiPrivacy = true) }

    fun setCloudGeminiEnabled(@Suppress("UNUSED_PARAMETER") enabled: Boolean) = updatePrefs {
        // Cloud Gemini / Firebase AI Logic is intentionally disabled in this build.
        it.copy(cloudGeminiEnabled = false)
    }

    private fun updatePrefs(transform: (AppPreferencesState) -> AppPreferencesState) {
        _uiState.update { state ->
            val next = transform(state.preferences)
            prefsStore.save(next)
            state.copy(preferences = next)
        }
    }

    private fun currentTimeLabel(): String =
        DateFormat.format("hh:mm a", Date()).toString()
}
