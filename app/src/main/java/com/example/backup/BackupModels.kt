package com.example.backup

import java.security.MessageDigest
import java.util.Locale

enum class AutoBackupFrequency(val storageKey: String, val intervalHours: Long?) {
    OFF("off", null),
    DAILY("daily", 24L),
    WEEKLY("weekly", 24L * 7L),
    MONTHLY("monthly", 24L * 30L);

    companion object {
        fun fromKey(key: String?): AutoBackupFrequency =
            entries.firstOrNull { it.storageKey.equals(key, ignoreCase = true) } ?: OFF
    }
}

data class BackupMetadata(
    val fileId: String,
    val fileName: String,
    val createdAtMs: Long,
    val sizeBytes: Long,
    val smsCount: Int,
    val settingsIncluded: Boolean,
    val appVersion: String,
    val formatVersion: Int,
    val checksumSha256: String,
    val accountEmail: String,
)

data class SmsBackupRecord(
    val address: String,
    val body: String,
    val dateMs: Long,
    val type: Int,
    val read: Boolean,
    val threadId: String?,
)

data class BackupPayload(
    val formatVersion: Int,
    val createdAtMs: Long,
    val appVersion: String,
    val preferencesJson: String,
    val smsRecords: List<SmsBackupRecord>,
)

data class BackupPreview(
    val createdAtMs: Long,
    val sizeBytes: Long,
    val smsCount: Int,
    val settingsCount: Int,
    val sourceLabel: String,
    val fileId: String?,
    val isRemote: Boolean,
    val isLegacyPlaintext: Boolean,
    val checksumValid: Boolean,
)

data class RestoreResultSummary(
    val restoredSmsCount: Int,
    val skippedDuplicateSmsCount: Int,
    val restoredSettingsCount: Int,
    val roleRequiredForSms: Boolean,
)

sealed interface BackupError {
    data object Offline : BackupError
    data object SignedOut : BackupError
    data object PermissionDenied : BackupError
    data object QuotaExceeded : BackupError
    data object InvalidBackup : BackupError
    data object WrongPassphrase : BackupError
    data object OAuthNotConfigured : BackupError
    data object PassphraseRequired : BackupError
    data object RoleRequiredForSms : BackupError
    data class DriveApiError(val code: Int) : BackupError
    data class Unknown(val reasonCode: String) : BackupError
}

sealed interface BackupOperationState {
    data object Idle : BackupOperationState
    data class Working(val stepLabel: String, val progress: Float? = null) : BackupOperationState
    data class Success(val message: String) : BackupOperationState
    data class Error(val error: BackupError, val canRetry: Boolean) : BackupOperationState
}

enum class AutoBackupRunStatus(val code: String) {
    NEVER("never"),
    SUCCESS("success"),
    OFFLINE("offline"),
    SIGNED_OUT("signed_out"),
    QUOTA_EXCEEDED("quota_exceeded"),
    PASSPHRASE_MISSING("passphrase_missing"),
    PERMISSION_DENIED("permission_denied"),
    FAILED("failed");

    companion object {
        fun fromCode(code: String?): AutoBackupRunStatus =
            entries.firstOrNull { it.code == code } ?: NEVER
    }
}

data class BackupUiState(
    val connectedEmail: String? = null,
    val connectedDisplayName: String? = null,
    val isCheckingRemote: Boolean = false,
    val lastSuccessfulBackupMs: Long = 0L,
    val lastBackupSizeBytes: Long = 0L,
    val lastBackupSmsCount: Int = 0,
    val lastAutoBackupRunMs: Long = 0L,
    val lastAutoBackupStatus: AutoBackupRunStatus = AutoBackupRunStatus.NEVER,
    val autoBackupFrequency: AutoBackupFrequency = AutoBackupFrequency.OFF,
    val hasAutoBackupKeyStored: Boolean = false,
    val includeSmsInBackup: Boolean = true,
    val remoteBackup: BackupMetadata? = null,
    val operationState: BackupOperationState = BackupOperationState.Idle,
    val restorePreview: BackupPreview? = null,
    val pendingRetryAction: RetryAction? = null,
    val isDefaultSmsApp: Boolean = false,
    val hasReadSmsPermission: Boolean = false,
) {
    val isSignedIn: Boolean get() = !connectedEmail.isNullOrBlank()
    val isBusy: Boolean get() = operationState is BackupOperationState.Working || isCheckingRemote
    val canRestoreFromDrive: Boolean get() = BackupRules.canRestore(remoteBackup, isBusy, isSignedIn)
}

enum class RetryAction {
    BACKUP_NOW,
    REFRESH_REMOTE,
    DOWNLOAD_FOR_RESTORE,
    ENTER_PASSPHRASE,
}

fun BackupError.isRetryableDriveError(): Boolean = when (this) {
    BackupError.Offline -> true
    is BackupError.DriveApiError -> code == 429 || code in 500..504
    else -> false
}

object BackupRules {
    const val MIN_PASSPHRASE_LENGTH = 8
    const val MAX_BACKUP_FILE_BYTES = 50L * 1024L * 1024L // 50 MB safety cap
    const val DRIVE_BACKUP_FILE_NAME = "messaflow_backup_v2.mfenc"
    const val BACKUP_MIME_TYPE = "application/octet-stream"
    const val ENVELOPE_FORMAT = "messaflow_encrypted_backup"
    const val ENVELOPE_VERSION = 1
    const val PAYLOAD_FORMAT = "messaflow_backup_payload"
    const val PAYLOAD_VERSION = 2

    fun canRestore(remoteBackup: BackupMetadata?, isBusy: Boolean, isSignedIn: Boolean): Boolean {
        if (!isSignedIn || isBusy || remoteBackup == null) return false
        return remoteBackup.fileId.isNotBlank() &&
            remoteBackup.sizeBytes > 0L &&
            remoteBackup.createdAtMs > 0L &&
            remoteBackup.formatVersion in 1..PAYLOAD_VERSION
    }

    fun isValidPassphrase(passphrase: CharArray): Boolean =
        passphrase.size >= MIN_PASSPHRASE_LENGTH && passphrase.any { !it.isWhitespace() }

    /**
     * Normalizes an SMS address for duplicate matching across formats (e.g. spaces/hyphens).
     */
    fun normalizeSmsAddress(raw: String): String {
        val trimmed = raw.trim()
        if (trimmed.isEmpty()) return ""
        return if (trimmed.any { it.isLetter() }) {
            trimmed.uppercase(Locale.US).filterNot { it.isWhitespace() }
        } else {
            trimmed.filter { it.isDigit() || it == '+' }
        }
    }

    /**
     * Computes a deterministic SHA-256 fingerprint for an SMS message using normalized address,
     * exact timestamp, and message body. Used strictly on-device to skip duplicates during restore.
     */
    fun computeSmsFingerprint(address: String, dateMs: Long, body: String): String {
        val normalized = normalizeSmsAddress(address)
        val input = "$normalized|$dateMs|${body.trim()}"
        val digest = MessageDigest.getInstance("SHA-256").digest(input.toByteArray(Charsets.UTF_8))
        return digest.joinToString("") { "%02x".format(it) }
    }

    fun formatByteSize(bytes: Long): String {
        if (bytes <= 0L) return "0 B"
        val kb = 1024.0
        val mb = kb * 1024.0
        return when {
            bytes >= mb -> String.format(Locale.US, "%.2f MB", bytes / mb)
            bytes >= kb -> String.format(Locale.US, "%.1f KB", bytes / kb)
            else -> "$bytes B"
        }
    }

    /**
     * Counts restored metadata items from a legacy or v2 backup summary.
     */
    fun countTotalRestoredItems(summary: RestoreResultSummary): Int =
        summary.restoredSmsCount + summary.restoredSettingsCount
}
