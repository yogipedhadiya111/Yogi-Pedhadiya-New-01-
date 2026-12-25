package com.example.backup

import android.content.Context
import androidx.work.BackoffPolicy
import androidx.work.Constraints
import androidx.work.CoroutineWorker
import androidx.work.ExistingPeriodicWorkPolicy
import androidx.work.NetworkType
import androidx.work.PeriodicWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.WorkerParameters
import com.example.BuildConfig
import com.example.data.PreferencesStore
import com.example.sms.DefaultSmsHelper
import java.util.concurrent.TimeUnit

/**
 * Schedules opt-in periodic encrypted Google Drive backups via WorkManager.
 * Defaults to OFF until the user explicitly chooses Daily, Weekly, or Monthly.
 */
object AutoBackupScheduler {
    const val UNIQUE_WORK_NAME = "messaflow_auto_backup_periodic"

    fun applySchedule(context: Context, frequency: AutoBackupFrequency) {
        val workManager = WorkManager.getInstance(context)
        val intervalHours = frequency.intervalHours
        if (intervalHours == null) {
            workManager.cancelUniqueWork(UNIQUE_WORK_NAME)
            return
        }
        val constraints = Constraints.Builder()
            .setRequiredNetworkType(NetworkType.CONNECTED)
            .setRequiresBatteryNotLow(true)
            .build()
        val request = PeriodicWorkRequestBuilder<AutoBackupWorker>(
            intervalHours,
            TimeUnit.HOURS,
        )
            .setConstraints(constraints)
            .setBackoffCriteria(BackoffPolicy.EXPONENTIAL, 15, TimeUnit.MINUTES)
            .build()
        workManager.enqueueUniquePeriodicWork(
            UNIQUE_WORK_NAME,
            ExistingPeriodicWorkPolicy.UPDATE,
            request,
        )
    }
}

class AutoBackupWorker(
    appContext: Context,
    params: WorkerParameters,
) : CoroutineWorker(appContext, params) {

    override suspend fun doWork(): Result {
        val nowMs = System.currentTimeMillis()
        val backupPrefs = BackupPreferences(applicationContext)
        val frequency = backupPrefs.loadAutoBackupFrequency()
        if (frequency == AutoBackupFrequency.OFF) {
            return Result.success()
        }

        val email = backupPrefs.loadConnectedEmail()
        if (email.isNullOrBlank()) {
            backupPrefs.recordAutoBackupRun(nowMs, AutoBackupRunStatus.SIGNED_OUT)
            return Result.failure()
        }

        val passphrase = KeystorePassphraseVault.loadPassphrase(applicationContext)
        if (passphrase == null || !BackupRules.isValidPassphrase(passphrase)) {
            passphrase?.fill('\u0000')
            backupPrefs.recordAutoBackupRun(nowMs, AutoBackupRunStatus.PASSPHRASE_MISSING)
            return Result.failure()
        }

        return try {
            val authOutcome = GoogleDriveBackupClient.requestDriveAuthorization(
                context = applicationContext,
                forceAccountPickerAndConsent = false,
                targetEmail = email,
            )
            val accessToken = when (authOutcome) {
                is GoogleDriveBackupClient.AuthOutcome.Authorized -> authOutcome.accessToken
                is GoogleDriveBackupClient.AuthOutcome.NeedsResolution -> {
                    backupPrefs.recordAutoBackupRun(nowMs, AutoBackupRunStatus.SIGNED_OUT)
                    return Result.failure()
                }
                is GoogleDriveBackupClient.AuthOutcome.Failed -> {
                    return handleFailure(backupPrefs, nowMs, authOutcome.error)
                }
            }

            val prefsStore = PreferencesStore(applicationContext)
            val includeSms = backupPrefs.loadIncludeSmsInBackup()
            val smsRecords = if (includeSms &&
                DefaultSmsHelper.isDefaultSmsApp(applicationContext) &&
                DefaultSmsHelper.hasReadSmsPermission(applicationContext)
            ) {
                BackupSmsRepository.readAllSmsForBackup(applicationContext).getOrElse {
                    backupPrefs.recordAutoBackupRun(nowMs, AutoBackupRunStatus.PERMISSION_DENIED)
                    return Result.failure()
                }
            } else {
                emptyList()
            }

            val payload = BackupPayload(
                formatVersion = BackupRules.PAYLOAD_VERSION,
                createdAtMs = nowMs,
                appVersion = BuildConfig.VERSION_NAME,
                preferencesJson = prefsStore.buildBackupJson(includeMessageSnapshot = false),
                smsRecords = smsRecords,
            )
            val plaintextJson = BackupPayloadCodec.encodePayload(payload)
            val checksum = BackupCrypto.sha256Hex(plaintextJson.toByteArray(Charsets.UTF_8))
            val encrypted = BackupCrypto.encrypt(
                plaintextJson = plaintextJson,
                passphrase = passphrase,
                createdAtMs = nowMs,
                smsCount = smsRecords.size,
                settingsIncluded = true,
                appVersion = BuildConfig.VERSION_NAME,
            )

            if (isStopped) {
                return Result.retry()
            }

            var uploadResult = GoogleDriveBackupClient.uploadEncryptedBackup(
                accessToken = accessToken,
                accountEmail = email,
                encryptedJson = encrypted,
                createdAtMs = nowMs,
                smsCount = smsRecords.size,
                settingsIncluded = true,
                appVersion = BuildConfig.VERSION_NAME,
                checksumSha256 = checksum,
            )

            // Retry once with refreshed token on HTTP 401.
            val err = (uploadResult.exceptionOrNull() as? BackupDriveException)?.backupError
            if (err is BackupError.SignedOut && !isStopped) {
                GoogleDriveBackupClient.clearCachedToken(applicationContext, accessToken)
                val retryAuth = GoogleDriveBackupClient.requestDriveAuthorization(
                    context = applicationContext,
                    forceAccountPickerAndConsent = false,
                    targetEmail = email,
                )
                if (retryAuth is GoogleDriveBackupClient.AuthOutcome.Authorized) {
                    uploadResult = GoogleDriveBackupClient.uploadEncryptedBackup(
                        accessToken = retryAuth.accessToken,
                        accountEmail = email,
                        encryptedJson = encrypted,
                        createdAtMs = nowMs,
                        smsCount = smsRecords.size,
                        settingsIncluded = true,
                        appVersion = BuildConfig.VERSION_NAME,
                        checksumSha256 = checksum,
                    )
                }
            }

            uploadResult.fold(
                onSuccess = { metadata ->
                    backupPrefs.recordSuccessfulBackup(metadata)
                    backupPrefs.recordAutoBackupRun(nowMs, AutoBackupRunStatus.SUCCESS)
                    Result.success()
                },
                onFailure = { ex ->
                    val mapped = (ex as? BackupDriveException)?.backupError ?: BackupError.Unknown("worker")
                    handleFailure(backupPrefs, nowMs, mapped)
                },
            )
        } catch (_: Exception) {
            backupPrefs.recordAutoBackupRun(nowMs, AutoBackupRunStatus.FAILED)
            Result.failure()
        } finally {
            passphrase.fill('\u0000')
        }
    }

    private fun handleFailure(
        backupPrefs: BackupPreferences,
        nowMs: Long,
        error: BackupError,
    ): Result {
        return when {
            error.isRetryableDriveError() -> {
                backupPrefs.recordAutoBackupRun(
                    nowMs,
                    if (error is BackupError.Offline) AutoBackupRunStatus.OFFLINE else AutoBackupRunStatus.FAILED,
                )
                Result.retry()
            }
            error is BackupError.SignedOut || error is BackupError.OAuthNotConfigured -> {
                backupPrefs.recordAutoBackupRun(nowMs, AutoBackupRunStatus.SIGNED_OUT)
                Result.failure()
            }
            error is BackupError.QuotaExceeded -> {
                backupPrefs.recordAutoBackupRun(nowMs, AutoBackupRunStatus.QUOTA_EXCEEDED)
                Result.failure()
            }
            error is BackupError.PermissionDenied -> {
                backupPrefs.recordAutoBackupRun(nowMs, AutoBackupRunStatus.PERMISSION_DENIED)
                Result.failure()
            }
            else -> {
                backupPrefs.recordAutoBackupRun(nowMs, AutoBackupRunStatus.FAILED)
                Result.failure()
            }
        }
    }
}
