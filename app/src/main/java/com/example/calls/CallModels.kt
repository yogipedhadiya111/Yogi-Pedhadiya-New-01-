package com.example.calls

enum class CallDirection {
    INCOMING,
    OUTGOING,
    MISSED,
    REJECTED,
    BLOCKED,
    VOICEMAIL,
    UNKNOWN;

    val isMissedOrRejected: Boolean
        get() = this == MISSED || this == REJECTED || this == BLOCKED
}

enum class CallDateBucket {
    TODAY,
    YESTERDAY,
    OLDER,
}

data class CallLogItem(
    val id: String,
    val displayName: String,
    val phoneNumber: String,
    val direction: CallDirection,
    val timestampMillis: Long,
    val durationSeconds: Long = 0L,
    val repeatedCount: Int = 1,
    val hasContactName: Boolean = false,
)

data class CallLogGroup(
    val bucket: CallDateBucket,
    val items: List<CallLogItem>,
)

enum class CallsSetupStep {
    UNSUPPORTED_SDK,
    NEEDS_ROLE,
    ROLE_DECLINED,
    NEEDS_PERMISSION,
    PERMISSION_DENIED,
    PERMISSION_PERMANENTLY_DENIED,
    READY,
}

data class CallsUiState(
    val setupStep: CallsSetupStep = CallsSetupStep.NEEDS_ROLE,
    val hasCallScreeningRole: Boolean = false,
    val hasDialerRole: Boolean = false,
    val hasReadCallLogPermission: Boolean = false,
    val isLoading: Boolean = false,
    val errorMessage: String? = null,
    val searchQuery: String = "",
    val allEntries: List<CallLogItem> = emptyList(),
    val groupedEntries: List<CallLogGroup> = emptyList(),
    val isPaidUser: Boolean = false,
    val hasLoadedOnce: Boolean = false,
)
