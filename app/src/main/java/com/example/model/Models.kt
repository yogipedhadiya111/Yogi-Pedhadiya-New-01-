package com.example.model

enum class MessageCategory {
    ALL,
    PERSONAL,
    TRANSACTIONS,
    OTPS,
    OFFERS,
    OTHER,
}

enum class DeliveryState {
    RECEIVED,
    SENDING,
    SENT_SMS_SUBMITTED,
    FAILED,
}

data class ChatMessage(
    val id: String,
    val body: String,
    val timestampLabel: String,
    val timestampMs: Long,
    val isOutgoing: Boolean,
    val deliveryState: DeliveryState = if (isOutgoing) DeliveryState.SENT_SMS_SUBMITTED else DeliveryState.RECEIVED,
    val isStarred: Boolean = false,
)

data class Conversation(
    val id: String,
    val threadId: String,
    val senderName: String,
    val phoneNumber: String?,
    val category: MessageCategory,
    val preview: String,
    val timestampLabel: String,
    val avatarColorIndex: Int,
    val messages: List<ChatMessage>,
    val otpCode: String? = null,
    val unreadCount: Int = 0,
    val autoCategory: MessageCategory = category,
    val isManualCategory: Boolean = false,
    val isArchived: Boolean = false,
    val isStarred: Boolean = false,
    val isPinned: Boolean = false,
) {
    val avatarInitial: String
        get() = senderName.trim().firstOrNull { it.isLetterOrDigit() }?.uppercaseChar()?.toString() ?: "?"
}

data class ScheduledSms(
    val id: String,
    val recipient: String,
    val body: String,
    val scheduledTimeMs: Long,
    val createdAtMs: Long,
)

data class AiChatMessage(
    val id: String,
    val text: String,
    val isFromUser: Boolean,
    val isStreaming: Boolean = false,
    val isError: Boolean = false,
    val hasAttachedPhoto: Boolean = false,
    val engineLabel: String? = null,
)

enum class OnDeviceAiStatus {
    CHECKING,
    AVAILABLE,
    DOWNLOADABLE,
    DOWNLOADING,
    UNAVAILABLE,
}

enum class AiEngineMode {
    ON_DEVICE_NANO,
    SMART_TOOLS,
    OPTIONAL_CLOUD_GEMINI,
}

data class SmartTemplate(
    val id: String,
    val category: String,
    val title: String,
    val body: String,
)

enum class AppTab {
    INBOX,
    AI_CHAT,
    CALLS,
}

enum class ThemeMode {
    DARK,
    LIGHT,
    SYSTEM,
}

enum class AppFontSize(val scale: Float) {
    SMALL(0.90f),
    NORMAL(1.00f),
    LARGE(1.12f),
    EXTRA_LARGE(1.24f),
}

enum class SwipeAction {
    NONE,
    ARCHIVE,
    PIN,
    DELETE,
}

enum class AppLanguage(
    val code: String,
    val badge: String,
    val displayName: String,
    val nativeName: String,
    val isRtl: Boolean = false,
) {
    SYSTEM("system", "S", "System Default", "", false),
    ARABIC("ar", "ع", "Arabic", "العربية", true),
    ASSAMESE("as", "অ", "Assamese", "অসমীয়া", false),
    BENGALI("bn", "ব", "Bengali", "বাংলা", false),
    CHINESE_SIMPLIFIED("zh-Hans", "简", "Chinese (Simplified)", "中文", false),
    CHINESE_TRADITIONAL("zh-Hant", "繁", "Chinese (Traditional)", "繁體中文", false),
    DUTCH("nl", "N", "Dutch", "Nederlands", false),
    ENGLISH("en", "E", "English", "English", false),
    FRENCH("fr", "F", "French", "Français", false),
    GERMAN("de", "D", "German", "Deutsch", false),
    GUJARATI("gu", "અ", "Gujarati", "ગુજરાતી", false),
    HINDI("hi", "अ", "Hindi", "हिन्दी", false),
    INDONESIAN("id", "I", "Indonesian", "Bahasa Indonesia", false),
    ITALIAN("it", "I", "Italian", "Italiano", false),
    JAPANESE("ja", "あ", "Japanese", "日本語", false),
    KANNADA("kn", "ಅ", "Kannada", "ಕನ್ನಡ", false),
    KOREAN("ko", "한", "Korean", "한국어", false),
    MALAYALAM("ml", "അ", "Malayalam", "മലയാളം", false),
    MARATHI("mr", "म", "Marathi", "मराठी", false),
    ODIA("or", "ଅ", "Odia", "ଓଡ଼ିଆ", false),
    PUNJABI("pa", "ਅ", "Punjabi", "ਪੰਜਾਬੀ", false),
    PORTUGUESE_BR("pt-BR", "P", "Portuguese (Brazil)", "Português", false),
    RUSSIAN("ru", "Р", "Russian", "Русский", false),
    SPANISH("es", "E", "Spanish", "Español", false),
    TAMIL("ta", "அ", "Tamil", "தமிழ்", false),
    TELUGU("te", "అ", "Telugu", "తెలుగు", false),
    THAI("th", "ท", "Thai", "ไทย", false),
    TURKISH("tr", "T", "Turkish", "Türkçe", false),
    URDU("ur", "ا", "Urdu", "اردو", true),
    VIETNAMESE("vi", "V", "Vietnamese", "Tiếng Việt", false),
}

enum class OnboardingStep {
    SPLASH,
    WELCOME,
    DEFAULT_SMS_SETUP,
    LANGUAGE_SELECTION,
    DONE,
}

sealed interface AppScreen {
    data object Home : AppScreen
    data object Menu : AppScreen
    data object ThemeMode : AppScreen
    data class ConversationDetail(val conversationId: String) : AppScreen
    data object Archived : AppScreen
    data object Scheduled : AppScreen
    data object Starred : AppScreen
    data object BlockAndSpam : AppScreen
    data object BlockedNumbers : AppScreen
    data object BackupRestore : AppScreen
    data object Settings : AppScreen
    data object NotificationSettings : AppScreen
    data object LanguageSettings : AppScreen
}

sealed interface SmsLoadState {
    data object Idle : SmsLoadState
    data object Loading : SmsLoadState
    data object Loaded : SmsLoadState
    data class Error(val message: String) : SmsLoadState
}

data class AppPreferencesState(
    val themeMode: ThemeMode = ThemeMode.LIGHT,
    val language: AppLanguage = AppLanguage.SYSTEM,
    val notificationsEnabled: Boolean = false,
    val onboardingCompleted: Boolean = false,
    val showAdPlaceholder: Boolean = false,
    val simulateAdUnavailable: Boolean = false,
    val hasAcknowledgedAiPrivacy: Boolean = false,
    val cloudGeminiEnabled: Boolean = false,
    val hideBlockedFromInbox: Boolean = true,
    val fontSize: AppFontSize = AppFontSize.NORMAL,
    val useSystemFont: Boolean = false,
    val delayedSendSeconds: Int = 0,
    val swipeLeftAction: SwipeAction = SwipeAction.ARCHIVE,
    val swipeRightAction: SwipeAction = SwipeAction.PIN,
    val signatureText: String = "",
    val quickAccessNotificationEnabled: Boolean = false,
    val engagementNotificationsEnabled: Boolean = false,
    val morningNotificationsEnabled: Boolean = false,
    val nightNotificationsEnabled: Boolean = false,
    val festivalNotificationsEnabled: Boolean = false,
    val featureNotificationsEnabled: Boolean = false,
    val morningHour: Int = 8,
    val morningMinute: Int = 0,
    val nightHour: Int = 21,
    val nightMinute: Int = 0,
    val notificationLanguage: String = "system",
    val includeIndianFestivals: Boolean = true,
    val includeInternationalDays: Boolean = true,
    val includePersonalOccasions: Boolean = true,
    val quietHoursStartHour: Int = 22,
    val quietHoursEndHour: Int = 8,
)

data class InboxUiState(
    val onboardingStep: OnboardingStep = OnboardingStep.SPLASH,
    val selectedTab: AppTab = AppTab.INBOX,
    val selectedCategory: MessageCategory = MessageCategory.ALL,
    val searchQuery: String = "",
    val conversations: List<Conversation> = emptyList(),
    val scheduledMessages: List<ScheduledSms> = emptyList(),
    val blockedNumbers: Set<String> = emptySet(),
    val smsLoadState: SmsLoadState = SmsLoadState.Idle,
    val isDefaultSmsApp: Boolean = false,
    val hasSmsReadPermission: Boolean = false,
    val hasSmsSendPermission: Boolean = false,
    val roleDeclined: Boolean = false,
    val preferences: AppPreferencesState = AppPreferencesState(),
    val showNewMessageDialog: Boolean = false,
    val pendingRecipientNumber: String? = null,
    val pendingMessageBody: String? = null,
    val screen: AppScreen = AppScreen.Home,
)
