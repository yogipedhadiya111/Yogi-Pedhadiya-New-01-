package com.example.backup

import android.content.Context

/**
 * Stores strictly non-sensitive backup metadata and user-selected schedule preferences.
 * Never stores OAuth access tokens, SMS content, phone numbers, or plaintext passphrases.
 */
class BackupPreferences(context: Context) {
    private val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)

    fun loadConnectedEmail(): String? = prefs.getString(KEY_ACCOUNT_EMAIL, null)?.takeIf { it.isNotBlank() }

    fun loadConnectedDisplayName(): String? =
        prefs.getString(KEY_ACCOUNT_DISPLAY_NAME, null)?.takeIf { it.isNotBlank() }

    fun saveConnectedAccount(email: String, displayName: String?) {
        prefs.edit()
            .putString(KEY_ACCOUNT_EMAIL, email.trim())
            .putString(KEY_ACCOUNT_DISPLAY_NAME, displayName?.trim().orEmpty())
            .apply()
    }

    fun loadAutoBackupFrequency(): AutoBackupFrequency =
        AutoBackupFrequency.fromKey(prefs.getString(KEY_AUTO_FREQUENCY, AutoBackupFrequency.OFF.storageKey))

    fun saveAutoBackupFrequency(frequency: AutoBackupFrequency) {
        prefs.edit()
            .putString(KEY_AUTO_FREQUENCY, frequency.storageKey)
            .apply()
    }

    fun loadIncludeSmsInBackup(): Boolean = prefs.getBoolean(KEY_INCLUDE_SMS, true)

    fun saveIncludeSmsInBackup(include: Boolean) {
        prefs.edit().putBoolean(KEY_INCLUDE_SMS, include).apply()
    }

    fun loadLastSuccessfulBackupMs(): Long = prefs.getLong(KEY_LAST_SUCCESS_MS, 0L)
    fun loadLastBackupSizeBytes(): Long = prefs.getLong(KEY_LAST_SIZE_BYTES, 0L)
    fun loadLastBackupSmsCount(): Int = prefs.getInt(KEY_LAST_SMS_COUNT, 0)

    fun recordSuccessfulBackup(metadata: BackupMetadata) {
        prefs.edit()
            .putLong(KEY_LAST_SUCCESS_MS, metadata.createdAtMs)
            .putLong(KEY_LAST_SIZE_BYTES, metadata.sizeBytes)
            .putInt(KEY_LAST_SMS_COUNT, metadata.smsCount)
            .apply()
        saveRemoteMetadata(metadata)
    }

    fun loadLastAutoBackupRunMs(): Long = prefs.getLong(KEY_LAST_AUTO_RUN_MS, 0L)

    fun loadLastAutoBackupStatus(): AutoBackupRunStatus =
        AutoBackupRunStatus.fromCode(prefs.getString(KEY_LAST_AUTO_STATUS, AutoBackupRunStatus.NEVER.code))

    fun recordAutoBackupRun(runAtMs: Long, status: AutoBackupRunStatus) {
        prefs.edit()
            .putLong(KEY_LAST_AUTO_RUN_MS, runAtMs)
            .putString(KEY_LAST_AUTO_STATUS, status.code)
            .apply()
    }

    fun saveRemoteMetadata(metadata: BackupMetadata?) {
        val editor = prefs.edit()
        if (metadata == null) {
            editor
                .remove(KEY_REMOTE_FILE_ID)
                .remove(KEY_REMOTE_FILE_NAME)
                .remove(KEY_REMOTE_CREATED_MS)
                .remove(KEY_REMOTE_SIZE_BYTES)
                .remove(KEY_REMOTE_SMS_COUNT)
                .remove(KEY_REMOTE_SETTINGS_INCLUDED)
                .remove(KEY_REMOTE_APP_VERSION)
                .remove(KEY_REMOTE_FORMAT_VERSION)
                .remove(KEY_REMOTE_CHECKSUM)
                .remove(KEY_REMOTE_ACCOUNT_EMAIL)
        } else {
            editor
                .putString(KEY_REMOTE_FILE_ID, metadata.fileId)
                .putString(KEY_REMOTE_FILE_NAME, metadata.fileName)
                .putLong(KEY_REMOTE_CREATED_MS, metadata.createdAtMs)
                .putLong(KEY_REMOTE_SIZE_BYTES, metadata.sizeBytes)
                .putInt(KEY_REMOTE_SMS_COUNT, metadata.smsCount)
                .putBoolean(KEY_REMOTE_SETTINGS_INCLUDED, metadata.settingsIncluded)
                .putString(KEY_REMOTE_APP_VERSION, metadata.appVersion)
                .putInt(KEY_REMOTE_FORMAT_VERSION, metadata.formatVersion)
                .putString(KEY_REMOTE_CHECKSUM, metadata.checksumSha256)
                .putString(KEY_REMOTE_ACCOUNT_EMAIL, metadata.accountEmail)
        }
        editor.apply()
    }

    fun loadRemoteMetadata(): BackupMetadata? {
        val fileId = prefs.getString(KEY_REMOTE_FILE_ID, null)?.takeIf { it.isNotBlank() } ?: return null
        val createdAtMs = prefs.getLong(KEY_REMOTE_CREATED_MS, 0L)
        val sizeBytes = prefs.getLong(KEY_REMOTE_SIZE_BYTES, 0L)
        if (createdAtMs <= 0L || sizeBytes <= 0L) return null
        return BackupMetadata(
            fileId = fileId,
            fileName = prefs.getString(KEY_REMOTE_FILE_NAME, BackupRules.DRIVE_BACKUP_FILE_NAME)
                ?: BackupRules.DRIVE_BACKUP_FILE_NAME,
            createdAtMs = createdAtMs,
            sizeBytes = sizeBytes,
            smsCount = prefs.getInt(KEY_REMOTE_SMS_COUNT, 0),
            settingsIncluded = prefs.getBoolean(KEY_REMOTE_SETTINGS_INCLUDED, true),
            appVersion = prefs.getString(KEY_REMOTE_APP_VERSION, "").orEmpty(),
            formatVersion = prefs.getInt(KEY_REMOTE_FORMAT_VERSION, BackupRules.PAYLOAD_VERSION),
            checksumSha256 = prefs.getString(KEY_REMOTE_CHECKSUM, "").orEmpty(),
            accountEmail = prefs.getString(KEY_REMOTE_ACCOUNT_EMAIL, "").orEmpty(),
        )
    }

    fun clearAccountAndRemoteState() {
        prefs.edit()
            .remove(KEY_ACCOUNT_EMAIL)
            .remove(KEY_ACCOUNT_DISPLAY_NAME)
            .remove(KEY_LAST_SUCCESS_MS)
            .remove(KEY_LAST_SIZE_BYTES)
            .remove(KEY_LAST_SMS_COUNT)
            .remove(KEY_REMOTE_FILE_ID)
            .remove(KEY_REMOTE_FILE_NAME)
            .remove(KEY_REMOTE_CREATED_MS)
            .remove(KEY_REMOTE_SIZE_BYTES)
            .remove(KEY_REMOTE_SMS_COUNT)
            .remove(KEY_REMOTE_SETTINGS_INCLUDED)
            .remove(KEY_REMOTE_APP_VERSION)
            .remove(KEY_REMOTE_FORMAT_VERSION)
            .remove(KEY_REMOTE_CHECKSUM)
            .remove(KEY_REMOTE_ACCOUNT_EMAIL)
            .putString(KEY_AUTO_FREQUENCY, AutoBackupFrequency.OFF.storageKey)
            .apply()
    }

    companion object {
        private const val PREFS_NAME = "messaflow_backup_meta"
        private const val KEY_ACCOUNT_EMAIL = "connected_account_email"
        private const val KEY_ACCOUNT_DISPLAY_NAME = "connected_account_display_name"
        private const val KEY_AUTO_FREQUENCY = "auto_backup_frequency"
        private const val KEY_INCLUDE_SMS = "include_sms_in_backup"
        private const val KEY_LAST_SUCCESS_MS = "last_successful_backup_ms"
        private const val KEY_LAST_SIZE_BYTES = "last_backup_size_bytes"
        private const val KEY_LAST_SMS_COUNT = "last_backup_sms_count"
        private const val KEY_LAST_AUTO_RUN_MS = "last_auto_backup_run_ms"
        private const val KEY_LAST_AUTO_STATUS = "last_auto_backup_status"
        private const val KEY_REMOTE_FILE_ID = "remote_file_id"
        private const val KEY_REMOTE_FILE_NAME = "remote_file_name"
        private const val KEY_REMOTE_CREATED_MS = "remote_created_at_ms"
        private const val KEY_REMOTE_SIZE_BYTES = "remote_size_bytes"
        private const val KEY_REMOTE_SMS_COUNT = "remote_sms_count"
        private const val KEY_REMOTE_SETTINGS_INCLUDED = "remote_settings_included"
        private const val KEY_REMOTE_APP_VERSION = "remote_app_version"
        private const val KEY_REMOTE_FORMAT_VERSION = "remote_format_version"
        private const val KEY_REMOTE_CHECKSUM = "remote_checksum_sha256"
        private const val KEY_REMOTE_ACCOUNT_EMAIL = "remote_account_email"
    }
}
