package com.example.backup

import android.app.Application
import android.app.PendingIntent
import android.content.Intent
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.BuildConfig
import com.example.data.PreferencesStore
import com.example.sms.DefaultSmsHelper
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/**
 * Coordinates Google Drive appDataFolder backup, encrypted restore, account switching,
 * local SAF encrypted export/import, and WorkManager auto-backup scheduling.
 *
 * Strictly privacy-preserving: never sends SMS content, OTPs, phone numbers, or contact data
 * to Analytics, Crashlytics, AdMob, Meta, or AI services.
 */
class BackupViewModel(application: Application) : AndroidViewModel(application) {
    private val appContext = application.applicationContext
    private val backupPrefs = BackupPreferences(appContext)
    private val prefsStore = PreferencesStore(appContext)

    private val _uiState = MutableStateFlow(loadInitialState())
    val uiState: StateFlow<BackupUiState> = _uiState.asStateFlow()

    private val _resolutionIntents = MutableSharedFlow<PendingIntent>(extraBufferCapacity = 1)
    val resolutionIntents: SharedFlow<PendingIntent> = _resolutionIntents.asSharedFlow()

    private val _restoreCompleted = MutableSharedFlow<RestoreResultSummary>(extraBufferCapacity = 1)
    val restoreCompleted: SharedFlow<RestoreResultSummary> = _restoreCompleted.asSharedFlow()

    private var cachedAccessToken: String? = null
    private var pendingAuthAction: PendingAuthAction? = null
    private var pendingBackupPassphrase: CharArray? = null
    private var pendingSaveForAutoBackup: Boolean = false
    private var pendingRestoreRawEnvelope: String? = null
    private var pendingRestorePayload: BackupPayload? = null
    private var pendingRestorePreview: BackupPreview? = null

    private enum class PendingAuthAction {
        SIGN_IN_OR_SWITCH,
        REFRESH_REMOTE,
        BACKUP_NOW,
        DOWNLOAD_REMOTE,
        DELETE_REMOTE,
    }

    private fun loadInitialState(): BackupUiState = BackupUiState(
        connectedEmail = backupPrefs.loadConnectedEmail(),
        connectedDisplayName = backupPrefs.loadConnectedDisplayName(),
        lastSuccessfulBackupMs = backupPrefs.loadLastSuccessfulBackupMs(),
        lastBackupSizeBytes = backupPrefs.loadLastBackupSizeBytes(),
        lastBackupSmsCount = backupPrefs.loadLastBackupSmsCount(),
        lastAutoBackupRunMs = backupPrefs.loadLastAutoBackupRunMs(),
        lastAutoBackupStatus = backupPrefs.loadLastAutoBackupStatus(),
        autoBackupFrequency = backupPrefs.loadAutoBackupFrequency(),
        hasAutoBackupKeyStored = KeystorePassphraseVault.hasStoredPassphrase(appContext),
        includeSmsInBackup = backupPrefs.loadIncludeSmsInBackup(),
        remoteBackup = backupPrefs.loadRemoteMetadata(),
        isDefaultSmsApp = DefaultSmsHelper.isDefaultSmsApp(appContext),
        hasReadSmsPermission = DefaultSmsHelper.hasReadSmsPermission(appContext),
    )

    fun refreshEnvironmentState() {
        _uiState.update {
            it.copy(
                isDefaultSmsApp = DefaultSmsHelper.isDefaultSmsApp(appContext),
                hasReadSmsPermission = DefaultSmsHelper.hasReadSmsPermission(appContext),
                lastAutoBackupRunMs = backupPrefs.loadLastAutoBackupRunMs(),
                lastAutoBackupStatus = backupPrefs.loadLastAutoBackupStatus(),
                hasAutoBackupKeyStored = KeystorePassphraseVault.hasStoredPassphrase(appContext),
                autoBackupFrequency = backupPrefs.loadAutoBackupFrequency(),
            )
        }
        if (_uiState.value.isSignedIn && !_uiState.value.isBusy) {
            refreshRemoteBackupMetadata()
        }
    }

    fun setIncludeSmsInBackup(include: Boolean) {
        backupPrefs.saveIncludeSmsInBackup(include)
        _uiState.update { it.copy(includeSmsInBackup = include) }
    }

    fun clearStatusMessage() {
        if (_uiState.value.operationState !is BackupOperationState.Working) {
            _uiState.update { it.copy(operationState = BackupOperationState.Idle) }
        }
    }

    fun startSignInOrSwitchAccount() {
        viewModelScope.launch {
            pendingAuthAction = PendingAuthAction.SIGN_IN_OR_SWITCH
            _uiState.update {
                it.copy(
                    operationState = BackupOperationState.Working("Connecting Google account…"),
                    pendingRetryAction = null,
                )
            }
            val oldToken = cachedAccessToken
            if (!oldToken.isNullOrBlank()) {
                GoogleDriveBackupClient.clearCachedToken(appContext, oldToken)
                cachedAccessToken = null
            }
            when (val outcome = GoogleDriveBackupClient.requestDriveAuthorization(
                context = appContext,
                forceAccountPickerAndConsent = true,
            )) {
                is GoogleDriveBackupClient.AuthOutcome.Authorized -> {
                    handleAuthorizedToken(outcome.accessToken, isAccountSwitch = true)
                }
                is GoogleDriveBackupClient.AuthOutcome.NeedsResolution -> {
                    _resolutionIntents.tryEmit(outcome.pendingIntent)
                }
                is GoogleDriveBackupClient.AuthOutcome.Failed -> {
                    pendingAuthAction = null
                    _uiState.update {
                        it.copy(
                            operationState = BackupOperationState.Error(
                                outcome.error,
                                canRetry = outcome.error is BackupError.Offline,
                            )
                        )
                    }
                }
            }
        }
    }

    fun onAuthorizationActivityResult(resultOk: Boolean, data: Intent?) {
        val action = pendingAuthAction
        if (!resultOk) {
            pendingAuthAction = null
            clearPendingPassphrase()
            _uiState.update {
                it.copy(
                    isCheckingRemote = false,
                    operationState = BackupOperationState.Error(BackupError.PermissionDenied, canRetry = false),
                )
            }
            return
        }
        viewModelScope.launch {
            val tokenResult = GoogleDriveBackupClient.extractTokenFromIntent(appContext, data)
            tokenResult.fold(
                onSuccess = { token ->
                    when (action) {
                        PendingAuthAction.SIGN_IN_OR_SWITCH -> handleAuthorizedToken(token, isAccountSwitch = true)
                        PendingAuthAction.REFRESH_REMOTE -> handleAuthorizedToken(token, isAccountSwitch = false)
                        PendingAuthAction.BACKUP_NOW -> {
                            cachedAccessToken = token
                            pendingAuthAction = null
                            val pass = pendingBackupPassphrase
                            val saveKey = pendingSaveForAutoBackup
                            if (pass != null) {
                                executeDriveBackup(token, pass, saveKey)
                            } else {
                                _uiState.update { it.copy(operationState = BackupOperationState.Idle) }
                            }
                        }
                        PendingAuthAction.DOWNLOAD_REMOTE -> {
                            cachedAccessToken = token
                            pendingAuthAction = null
                            executeDownloadRemoteBackup(token)
                        }
                        PendingAuthAction.DELETE_REMOTE -> {
                            cachedAccessToken = token
                            pendingAuthAction = null
                            executeDeleteRemoteBackup(token)
                        }
                        null -> {
                            cachedAccessToken = token
                            _uiState.update { it.copy(operationState = BackupOperationState.Idle) }
                        }
                    }
                },
                onFailure = { ex ->
                    pendingAuthAction = null
                    clearPendingPassphrase()
                    val error = (ex as? BackupDriveException)?.backupError ?: BackupError.SignedOut
                    _uiState.update {
                        it.copy(
                            isCheckingRemote = false,
                            operationState = BackupOperationState.Error(error, canRetry = error is BackupError.Offline),
                        )
                    }
                },
            )
        }
    }

    private suspend fun handleAuthorizedToken(token: String, isAccountSwitch: Boolean) {
        pendingAuthAction = null
        cachedAccessToken = token
        val accountResult = GoogleDriveBackupClient.fetchAccountInfo(token)
        accountResult.fold(
            onSuccess = { info ->
                val previousEmail = backupPrefs.loadConnectedEmail()
                val switchedToDifferentAccount =
                    isAccountSwitch && !previousEmail.isNullOrBlank() &&
                        !previousEmail.equals(info.email, ignoreCase = true)
                if (switchedToDifferentAccount) {
                    pendingRestoreRawEnvelope = null
                    pendingRestorePayload = null
                    pendingRestorePreview = null
                    backupPrefs.clearAccountAndRemoteState()
                    KeystorePassphraseVault.clearPassphrase(appContext)
                    AutoBackupScheduler.applySchedule(appContext, AutoBackupFrequency.OFF)
                }
                backupPrefs.saveConnectedAccount(info.email, info.displayName)
                _uiState.update {
                    it.copy(
                        connectedEmail = info.email,
                        connectedDisplayName = info.displayName,
                        remoteBackup = if (switchedToDifferentAccount) null else it.remoteBackup,
                        lastSuccessfulBackupMs = if (switchedToDifferentAccount) 0L else it.lastSuccessfulBackupMs,
                        lastBackupSizeBytes = if (switchedToDifferentAccount) 0L else it.lastBackupSizeBytes,
                        lastBackupSmsCount = if (switchedToDifferentAccount) 0 else it.lastBackupSmsCount,
                        autoBackupFrequency = if (switchedToDifferentAccount) AutoBackupFrequency.OFF else it.autoBackupFrequency,
                        hasAutoBackupKeyStored = if (switchedToDifferentAccount) false else it.hasAutoBackupKeyStored,
                        restorePreview = if (switchedToDifferentAccount) null else it.restorePreview,
                        operationState = BackupOperationState.Idle,
                        pendingRetryAction = null,
                    )
                }
                fetchRemoteMetadataWithToken(token, info.email)
            },
            onFailure = { ex ->
                val err = (ex as? BackupDriveException)?.backupError ?: BackupError.SignedOut
                if (err is BackupError.SignedOut) {
                    GoogleDriveBackupClient.clearCachedToken(appContext, token)
                    cachedAccessToken = null
                }
                val retryable = err.isRetryableDriveError()
                _uiState.update {
                    it.copy(
                        operationState = BackupOperationState.Error(err, canRetry = retryable),
                        pendingRetryAction = if (retryable) RetryAction.REFRESH_REMOTE else null,
                    )
                }
            },
        )
    }

    fun refreshRemoteBackupMetadata() {
        val email = _uiState.value.connectedEmail ?: return
        viewModelScope.launch {
            _uiState.update { it.copy(isCheckingRemote = true, pendingRetryAction = null) }
            val token = obtainAccessToken(PendingAuthAction.REFRESH_REMOTE, email) ?: return@launch
            fetchRemoteMetadataWithToken(token, email)
        }
    }

    private suspend fun fetchRemoteMetadataWithToken(token: String, email: String) {
        _uiState.update { it.copy(isCheckingRemote = true) }
        val result = GoogleDriveBackupClient.listBackups(token, email)
        result.fold(
            onSuccess = { backups ->
                val latest = backups.firstOrNull()
                backupPrefs.saveRemoteMetadata(latest)
                _uiState.update {
                    it.copy(
                        isCheckingRemote = false,
                        remoteBackup = latest,
                        lastSuccessfulBackupMs = if (latest != null) latest.createdAtMs else it.lastSuccessfulBackupMs,
                        lastBackupSizeBytes = if (latest != null) latest.sizeBytes else it.lastBackupSizeBytes,
                        lastBackupSmsCount = if (latest != null) latest.smsCount else it.lastBackupSmsCount,
                    )
                }
            },
            onFailure = { ex ->
                val err = (ex as? BackupDriveException)?.backupError ?: BackupError.Offline
                if (err is BackupError.SignedOut) {
                    cachedAccessToken?.let { GoogleDriveBackupClient.clearCachedToken(appContext, it) }
                    cachedAccessToken = null
                }
                val retryable = err.isRetryableDriveError()
                _uiState.update {
                    it.copy(
                        isCheckingRemote = false,
                        operationState = BackupOperationState.Error(err, canRetry = retryable),
                        pendingRetryAction = if (retryable) RetryAction.REFRESH_REMOTE else null,
                    )
                }
            },
        )
    }

    fun startDriveBackup(passphrase: CharArray, saveForAutoBackup: Boolean) {
        if (!BackupRules.isValidPassphrase(passphrase)) {
            passphrase.fill('\u0000')
            _uiState.update {
                it.copy(operationState = BackupOperationState.Error(BackupError.PassphraseRequired, canRetry = false))
            }
            return
        }
        val email = _uiState.value.connectedEmail
        if (email.isNullOrBlank()) {
            passphrase.fill('\u0000')
            _uiState.update {
                it.copy(operationState = BackupOperationState.Error(BackupError.SignedOut, canRetry = false))
            }
            return
        }
        clearPendingPassphrase()
        pendingBackupPassphrase = passphrase.copyOf()
        pendingSaveForAutoBackup = saveForAutoBackup
        passphrase.fill('\u0000')

        viewModelScope.launch {
            _uiState.update {
                it.copy(
                    operationState = BackupOperationState.Working("Checking Google Drive authorization…", 0.1f),
                    pendingRetryAction = null,
                )
            }
            val token = obtainAccessToken(PendingAuthAction.BACKUP_NOW, email) ?: return@launch
            val savedPass = pendingBackupPassphrase ?: return@launch
            executeDriveBackup(token, savedPass, pendingSaveForAutoBackup)
        }
    }

    private suspend fun executeDriveBackup(
        accessToken: String,
        passphrase: CharArray,
        saveForAutoBackup: Boolean,
    ) {
        val email = _uiState.value.connectedEmail.orEmpty()
        try {
            val nowMs = System.currentTimeMillis()
            val includeSms = _uiState.value.includeSmsInBackup
            val canReadSms = DefaultSmsHelper.isDefaultSmsApp(appContext) &&
                DefaultSmsHelper.hasReadSmsPermission(appContext)

            val smsRecords = if (includeSms && canReadSms) {
                _uiState.update {
                    it.copy(operationState = BackupOperationState.Working("Reading device SMS messages…", 0.28f))
                }
                BackupSmsRepository.readAllSmsForBackup(appContext).getOrElse {
                    _uiState.update {
                        it.copy(
                            operationState = BackupOperationState.Error(BackupError.PermissionDenied, canRetry = false)
                        )
                    }
                    return
                }
            } else {
                emptyList()
            }

            _uiState.update {
                it.copy(operationState = BackupOperationState.Working("Encrypting backup with AES-256-GCM…", 0.55f))
            }
            val (encryptedJson, checksum) = withContext(Dispatchers.Default) {
                val payload = BackupPayload(
                    formatVersion = BackupRules.PAYLOAD_VERSION,
                    createdAtMs = nowMs,
                    appVersion = BuildConfig.VERSION_NAME,
                    preferencesJson = prefsStore.buildBackupJson(includeMessageSnapshot = false),
                    smsRecords = smsRecords,
                )
                val plaintextJson = BackupPayloadCodec.encodePayload(payload)
                val hash = BackupCrypto.sha256Hex(plaintextJson.toByteArray(Charsets.UTF_8))
                val encrypted = BackupCrypto.encrypt(
                    plaintextJson = plaintextJson,
                    passphrase = passphrase,
                    createdAtMs = nowMs,
                    smsCount = smsRecords.size,
                    settingsIncluded = true,
                    appVersion = BuildConfig.VERSION_NAME,
                )
                encrypted to hash
            }

            _uiState.update {
                it.copy(operationState = BackupOperationState.Working("Uploading encrypted backup to Drive…", 0.80f))
            }
            val uploadResult = GoogleDriveBackupClient.uploadEncryptedBackup(
                accessToken = accessToken,
                accountEmail = email,
                encryptedJson = encryptedJson,
                createdAtMs = nowMs,
                smsCount = smsRecords.size,
                settingsIncluded = true,
                appVersion = BuildConfig.VERSION_NAME,
                checksumSha256 = checksum,
            )

            uploadResult.fold(
                onSuccess = { metadata ->
                    backupPrefs.recordSuccessfulBackup(metadata)
                    var keySaved = KeystorePassphraseVault.hasStoredPassphrase(appContext)
                    var keySaveFailed = false
                    if (saveForAutoBackup) {
                        keySaved = KeystorePassphraseVault.storePassphrase(appContext, passphrase).isSuccess
                        keySaveFailed = !keySaved
                    }
                    val baseNote = if (includeSms && !canReadSms) {
                        "Backup saved (settings only — grant default SMS role to include SMS)."
                    } else {
                        "Encrypted backup saved to Google Drive (${metadata.smsCount} SMS, ${BackupRules.formatByteSize(metadata.sizeBytes)})."
                    }
                    val smsNote = if (keySaveFailed) {
                        "$baseNote Auto-backup key could not be saved on this device."
                    } else {
                        baseNote
                    }
                    _uiState.update {
                        it.copy(
                            remoteBackup = metadata,
                            lastSuccessfulBackupMs = metadata.createdAtMs,
                            lastBackupSizeBytes = metadata.sizeBytes,
                            lastBackupSmsCount = metadata.smsCount,
                            hasAutoBackupKeyStored = keySaved,
                            operationState = BackupOperationState.Success(smsNote),
                            pendingRetryAction = null,
                        )
                    }
                },
                onFailure = { ex ->
                    val err = (ex as? BackupDriveException)?.backupError ?: BackupError.Unknown("upload")
                    if (err is BackupError.SignedOut) {
                        GoogleDriveBackupClient.clearCachedToken(appContext, accessToken)
                        cachedAccessToken = null
                    }
                    val retryable = err.isRetryableDriveError()
                    _uiState.update {
                        it.copy(
                            operationState = BackupOperationState.Error(
                                err,
                                canRetry = retryable,
                            ),
                            pendingRetryAction = if (retryable) {
                                RetryAction.BACKUP_NOW
                            } else {
                                null
                            },
                        )
                    }
                },
            )
        } finally {
            clearPendingPassphrase()
        }
    }

    fun downloadRemoteBackupForRestore() {
        val email = _uiState.value.connectedEmail ?: return
        val remote = _uiState.value.remoteBackup ?: return
        if (!BackupRules.canRestore(remote, _uiState.value.isBusy, _uiState.value.isSignedIn)) return
        viewModelScope.launch {
            _uiState.update {
                it.copy(
                    operationState = BackupOperationState.Working("Downloading backup from Google Drive…", 0.35f),
                    pendingRetryAction = null,
                )
            }
            val token = obtainAccessToken(PendingAuthAction.DOWNLOAD_REMOTE, email) ?: return@launch
            executeDownloadRemoteBackup(token)
        }
    }

    private suspend fun executeDownloadRemoteBackup(accessToken: String) {
        val remote = _uiState.value.remoteBackup ?: run {
            _uiState.update { it.copy(operationState = BackupOperationState.Idle) }
            return
        }
        val downloadResult = GoogleDriveBackupClient.downloadBackup(accessToken, remote.fileId)
        downloadResult.fold(
            onSuccess = { raw ->
                if (!BackupCrypto.isEncryptedEnvelope(raw)) {
                    _uiState.update {
                        it.copy(operationState = BackupOperationState.Error(BackupError.InvalidBackup, canRetry = false))
                    }
                    return@fold
                }
                pendingRestoreRawEnvelope = raw
                _uiState.update { it.copy(operationState = BackupOperationState.Idle) }
                // Ask UI to prompt for passphrase to decrypt and preview before restoring.
                val header = BackupCrypto.parseHeader(raw).getOrNull()
                if (header == null) {
                    pendingRestoreRawEnvelope = null
                    _uiState.update {
                        it.copy(operationState = BackupOperationState.Error(BackupError.InvalidBackup, canRetry = false))
                    }
                    return@fold
                }
                pendingRestorePreview = BackupPreview(
                    createdAtMs = header.createdAtMs,
                    sizeBytes = raw.toByteArray(Charsets.UTF_8).size.toLong(),
                    smsCount = header.smsCount,
                    settingsCount = 0,
                    sourceLabel = "Google Drive",
                    fileId = remote.fileId,
                    isRemote = true,
                    isLegacyPlaintext = false,
                    checksumValid = true,
                )
                // Keep restorePreview null until passphrase verifies integrity.
            },
            onFailure = { ex ->
                val err = (ex as? BackupDriveException)?.backupError ?: BackupError.Offline
                if (err is BackupError.SignedOut) {
                    GoogleDriveBackupClient.clearCachedToken(appContext, accessToken)
                    cachedAccessToken = null
                }
                val isNotFound = err is BackupError.DriveApiError && err.code == 404
                if (isNotFound) {
                    backupPrefs.saveRemoteMetadata(null)
                }
                val retryable = err.isRetryableDriveError()
                _uiState.update {
                    it.copy(
                        remoteBackup = if (isNotFound) null else it.remoteBackup,
                        operationState = BackupOperationState.Error(err, canRetry = retryable),
                        pendingRetryAction = if (retryable) RetryAction.DOWNLOAD_FOR_RESTORE else null,
                    )
                }
            },
        )
    }

    fun hasPendingRemoteEnvelopeAwaitingPassphrase(): Boolean = pendingRestoreRawEnvelope != null

    fun cancelPendingRestore() {
        pendingRestoreRawEnvelope = null
        pendingRestorePayload = null
        pendingRestorePreview = null
        _uiState.update { state ->
            val op = state.operationState
            val clearError = op is BackupOperationState.Error &&
                (op.error is BackupError.WrongPassphrase || op.error is BackupError.InvalidBackup)
            state.copy(
                restorePreview = null,
                operationState = if (clearError) BackupOperationState.Idle else op,
                pendingRetryAction = if (state.pendingRetryAction == RetryAction.ENTER_PASSPHRASE) {
                    null
                } else {
                    state.pendingRetryAction
                },
            )
        }
    }

    fun decryptPendingBackupWithPassphrase(passphrase: CharArray) {
        val raw = pendingRestoreRawEnvelope ?: run {
            passphrase.fill('\u0000')
            return
        }
        viewModelScope.launch {
            _uiState.update {
                it.copy(
                    operationState = BackupOperationState.Working("Verifying integrity & decrypting…", 0.5f),
                    pendingRetryAction = null,
                )
            }
            val result = withContext(Dispatchers.Default) {
                try {
                    BackupCrypto.decrypt(raw, passphrase)
                } finally {
                    passphrase.fill('\u0000')
                }
            }
            result.fold(
                onSuccess = { (header, plaintextJson) ->
                    val payloadResult = BackupPayloadCodec.decodePayload(plaintextJson)
                    payloadResult.fold(
                        onSuccess = { payload ->
                            val preview = BackupPreview(
                                createdAtMs = header.createdAtMs,
                                sizeBytes = raw.toByteArray(Charsets.UTF_8).size.toLong(),
                                smsCount = payload.smsRecords.size,
                                settingsCount = BackupPayloadCodec.countSettingsItems(payload.preferencesJson),
                                sourceLabel = pendingRestorePreview?.sourceLabel ?: "Encrypted backup",
                                fileId = pendingRestorePreview?.fileId,
                                isRemote = pendingRestorePreview?.isRemote ?: true,
                                isLegacyPlaintext = false,
                                checksumValid = true,
                            )
                            pendingRestorePayload = payload
                            pendingRestoreRawEnvelope = null
                            _uiState.update {
                                it.copy(
                                    operationState = BackupOperationState.Idle,
                                    restorePreview = preview,
                                    pendingRetryAction = null,
                                )
                            }
                        },
                        onFailure = {
                            pendingRestoreRawEnvelope = null
                            pendingRestorePreview = null
                            _uiState.update {
                                it.copy(
                                    operationState = BackupOperationState.Error(BackupError.InvalidBackup, canRetry = false),
                                    pendingRetryAction = null,
                                )
                            }
                        },
                    )
                },
                onFailure = { ex ->
                    if (ex is WrongPassphraseException && pendingRestoreRawEnvelope != null) {
                        _uiState.update {
                            it.copy(
                                operationState = BackupOperationState.Error(
                                    BackupError.WrongPassphrase,
                                    canRetry = true,
                                ),
                                pendingRetryAction = RetryAction.ENTER_PASSPHRASE,
                            )
                        }
                    } else {
                        pendingRestoreRawEnvelope = null
                        pendingRestorePreview = null
                        _uiState.update {
                            it.copy(
                                operationState = BackupOperationState.Error(BackupError.InvalidBackup, canRetry = false),
                                pendingRetryAction = null,
                            )
                        }
                    }
                },
            )
        }
    }

    fun confirmAndExecuteRestore(restoreSmsIfAllowed: Boolean) {
        val payload = pendingRestorePayload ?: return
        viewModelScope.launch {
            _uiState.update {
                it.copy(
                    restorePreview = null,
                    operationState = BackupOperationState.Working("Restoring settings and messages safely…", 0.6f),
                )
            }
            val settingsResult = withContext(Dispatchers.IO) {
                prefsStore.mergeFromBackupJson(payload.preferencesJson)
            }
            val settingsFailed = settingsResult.isFailure
            val settingsCount = settingsResult.getOrNull()?.let { s ->
                1 + s.archivedCount + s.starredThreadsCount + s.starredMessagesCount +
                    s.blockedCount + s.overridesCount + s.scheduledCount
            } ?: 0

            var restoredSms = 0
            var skippedDupes = 0
            var failedSms = 0
            var smsReadError = false
            var roleRequired = false
            if (restoreSmsIfAllowed && payload.smsRecords.isNotEmpty()) {
                val eligible = DefaultSmsHelper.isDefaultSmsApp(appContext) &&
                    DefaultSmsHelper.hasReadSmsPermission(appContext)
                if (!eligible) {
                    roleRequired = true
                } else {
                    val smsResult = BackupSmsRepository.restoreSmsRecords(appContext, payload.smsRecords)
                    smsResult.onSuccess { res ->
                        restoredSms = res.insertedCount
                        skippedDupes = res.skippedDuplicateCount
                        failedSms = res.failedCount
                    }.onFailure { ex ->
                        if (ex is SecurityException) {
                            roleRequired = true
                        } else {
                            smsReadError = true
                            failedSms = payload.smsRecords.size
                        }
                    }
                }
            }

            pendingRestorePayload = null
            pendingRestorePreview = null
            val summary = RestoreResultSummary(
                restoredSmsCount = restoredSms,
                skippedDuplicateSmsCount = skippedDupes,
                restoredSettingsCount = settingsCount,
                roleRequiredForSms = roleRequired,
            )
            _restoreCompleted.tryEmit(summary)
            val msg = buildString {
                if (settingsFailed && smsReadError) {
                    append("Restore encountered errors: settings and SMS could not be applied.")
                } else {
                    append("Restore complete: ")
                    append("$restoredSms SMS added")
                    if (skippedDupes > 0) append(", $skippedDupes duplicates skipped")
                    if (failedSms > 0) append(", $failedSms SMS failed")
                    if (settingsFailed) {
                        append(", settings could not be merged.")
                    } else {
                        append(", $settingsCount settings merged.")
                    }
                    if (roleRequired) append(" Set MessaFlow as default SMS app to restore SMS text.")
                    if (smsReadError) append(" Some SMS records could not be written.")
                }
            }
            _uiState.update {
                it.copy(
                    operationState = if (settingsFailed && restoredSms == 0 && smsReadError) {
                        BackupOperationState.Error(BackupError.Unknown("restore"), canRetry = false)
                    } else {
                        BackupOperationState.Success(msg)
                    },
                )
            }
        }
    }

    fun inspectLocalBackupContent(raw: String) {
        if (raw.toByteArray(Charsets.UTF_8).size > BackupRules.MAX_BACKUP_FILE_BYTES) {
            _uiState.update {
                it.copy(operationState = BackupOperationState.Error(BackupError.InvalidBackup, canRetry = false))
            }
            return
        }
        if (BackupCrypto.isEncryptedEnvelope(raw)) {
            val header = BackupCrypto.parseHeader(raw).getOrNull()
            if (header == null) {
                _uiState.update {
                    it.copy(operationState = BackupOperationState.Error(BackupError.InvalidBackup, canRetry = false))
                }
                return
            }
            pendingRestoreRawEnvelope = raw
            pendingRestorePreview = BackupPreview(
                createdAtMs = header.createdAtMs,
                sizeBytes = raw.toByteArray(Charsets.UTF_8).size.toLong(),
                smsCount = header.smsCount,
                settingsCount = 0,
                sourceLabel = "Local encrypted file",
                fileId = null,
                isRemote = false,
                isLegacyPlaintext = false,
                checksumValid = true,
            )
            return
        }
        // Gracefully accept legacy v1 JSON local exports.
        val payload = BackupPayloadCodec.decodePayload(raw).getOrNull()
        if (payload == null) {
            _uiState.update {
                it.copy(operationState = BackupOperationState.Error(BackupError.InvalidBackup, canRetry = false))
            }
            return
        }
        pendingRestorePayload = payload
        _uiState.update {
            it.copy(
                restorePreview = BackupPreview(
                    createdAtMs = payload.createdAtMs,
                    sizeBytes = raw.toByteArray(Charsets.UTF_8).size.toLong(),
                    smsCount = payload.smsRecords.size,
                    settingsCount = BackupPayloadCodec.countSettingsItems(payload.preferencesJson),
                    sourceLabel = "Local JSON file",
                    fileId = null,
                    isRemote = false,
                    isLegacyPlaintext = true,
                    checksumValid = true,
                )
            )
        }
    }

    suspend fun buildEncryptedLocalExport(passphrase: CharArray): Result<String> {
        return try {
            if (!BackupRules.isValidPassphrase(passphrase)) {
                return Result.failure(IllegalArgumentException("Passphrase too short"))
            }
            val nowMs = System.currentTimeMillis()
            val includeSms = _uiState.value.includeSmsInBackup
            val smsRecords = if (includeSms &&
                DefaultSmsHelper.isDefaultSmsApp(appContext) &&
                DefaultSmsHelper.hasReadSmsPermission(appContext)
            ) {
                BackupSmsRepository.readAllSmsForBackup(appContext).getOrDefault(emptyList())
            } else {
                emptyList()
            }
            withContext(Dispatchers.Default) {
                val payload = BackupPayload(
                    formatVersion = BackupRules.PAYLOAD_VERSION,
                    createdAtMs = nowMs,
                    appVersion = BuildConfig.VERSION_NAME,
                    preferencesJson = prefsStore.buildBackupJson(includeMessageSnapshot = false),
                    smsRecords = smsRecords,
                )
                val plaintext = BackupPayloadCodec.encodePayload(payload)
                Result.success(
                    BackupCrypto.encrypt(
                        plaintextJson = plaintext,
                        passphrase = passphrase,
                        createdAtMs = nowMs,
                        smsCount = smsRecords.size,
                        settingsIncluded = true,
                        appVersion = BuildConfig.VERSION_NAME,
                    )
                )
            }
        } catch (e: Exception) {
            Result.failure(e)
        } finally {
            passphrase.fill('\u0000')
        }
    }

    fun deleteRemoteBackup() {
        val email = _uiState.value.connectedEmail ?: return
        val remote = _uiState.value.remoteBackup ?: return
        viewModelScope.launch {
            _uiState.update {
                it.copy(operationState = BackupOperationState.Working("Deleting backup from Google Drive…"))
            }
            val token = obtainAccessToken(PendingAuthAction.DELETE_REMOTE, email) ?: return@launch
            executeDeleteRemoteBackup(token, remote.fileId)
        }
    }

    private suspend fun executeDeleteRemoteBackup(accessToken: String, fileId: String? = null) {
        val targetId = fileId ?: _uiState.value.remoteBackup?.fileId ?: run {
            _uiState.update { it.copy(operationState = BackupOperationState.Idle) }
            return
        }
        val result = GoogleDriveBackupClient.deleteBackup(accessToken, targetId)
        result.fold(
            onSuccess = {
                backupPrefs.saveRemoteMetadata(null)
                _uiState.update {
                    it.copy(
                        remoteBackup = null,
                        operationState = BackupOperationState.Success("Cloud backup deleted from Google Drive."),
                    )
                }
            },
            onFailure = { ex ->
                val err = (ex as? BackupDriveException)?.backupError ?: BackupError.Offline
                if (err is BackupError.SignedOut) {
                    GoogleDriveBackupClient.clearCachedToken(appContext, accessToken)
                    cachedAccessToken = null
                }
                if (err is BackupError.DriveApiError && err.code == 404) {
                    backupPrefs.saveRemoteMetadata(null)
                    _uiState.update {
                        it.copy(
                            remoteBackup = null,
                            operationState = BackupOperationState.Success("Cloud backup was already removed from Google Drive."),
                        )
                    }
                } else {
                    _uiState.update {
                        it.copy(
                            operationState = BackupOperationState.Error(err, canRetry = err.isRetryableDriveError()),
                        )
                    }
                }
            },
        )
    }

    fun setAutoBackupFrequency(frequency: AutoBackupFrequency) {
        backupPrefs.saveAutoBackupFrequency(frequency)
        AutoBackupScheduler.applySchedule(appContext, frequency)
        if (frequency == AutoBackupFrequency.OFF) {
            KeystorePassphraseVault.clearPassphrase(appContext)
        }
        _uiState.update {
            it.copy(
                autoBackupFrequency = frequency,
                hasAutoBackupKeyStored = KeystorePassphraseVault.hasStoredPassphrase(appContext),
            )
        }
    }

    fun saveAutoBackupPassphrase(passphrase: CharArray) {
        if (!BackupRules.isValidPassphrase(passphrase)) {
            passphrase.fill('\u0000')
            _uiState.update {
                it.copy(operationState = BackupOperationState.Error(BackupError.PassphraseRequired, canRetry = false))
            }
            return
        }
        val stored = KeystorePassphraseVault.storePassphrase(appContext, passphrase).isSuccess
        passphrase.fill('\u0000')
        _uiState.update {
            it.copy(
                hasAutoBackupKeyStored = stored,
                operationState = if (stored) {
                    BackupOperationState.Success("Encryption key securely stored on this device for automatic backup.")
                } else {
                    BackupOperationState.Error(BackupError.Unknown("keystore"), canRetry = false)
                },
            )
        }
    }

    fun clearSavedAutoBackupKey() {
        KeystorePassphraseVault.clearPassphrase(appContext)
        backupPrefs.saveAutoBackupFrequency(AutoBackupFrequency.OFF)
        AutoBackupScheduler.applySchedule(appContext, AutoBackupFrequency.OFF)
        _uiState.update {
            it.copy(
                hasAutoBackupKeyStored = false,
                autoBackupFrequency = AutoBackupFrequency.OFF,
                operationState = BackupOperationState.Success("Saved auto-backup key cleared and schedule turned off."),
            )
        }
    }

    fun disconnectAccount() {
        val email = _uiState.value.connectedEmail
        val token = cachedAccessToken
        viewModelScope.launch {
            _uiState.update {
                it.copy(operationState = BackupOperationState.Working("Disconnecting Google Drive…"))
            }
            if (!token.isNullOrBlank()) {
                GoogleDriveBackupClient.clearCachedToken(appContext, token)
            }
            GoogleDriveBackupClient.revokeAccess(appContext, email)
            cachedAccessToken = null
            pendingAuthAction = null
            clearPendingPassphrase()
            pendingRestoreRawEnvelope = null
            pendingRestorePayload = null
            pendingRestorePreview = null
            backupPrefs.clearAccountAndRemoteState()
            KeystorePassphraseVault.clearPassphrase(appContext)
            AutoBackupScheduler.applySchedule(appContext, AutoBackupFrequency.OFF)
            _uiState.update {
                BackupUiState(
                    includeSmsInBackup = backupPrefs.loadIncludeSmsInBackup(),
                    isDefaultSmsApp = DefaultSmsHelper.isDefaultSmsApp(appContext),
                    hasReadSmsPermission = DefaultSmsHelper.hasReadSmsPermission(appContext),
                    operationState = BackupOperationState.Success("Google Drive disconnected. Your cloud backups remain untouched until you delete them."),
                )
            }
        }
    }

    private suspend fun obtainAccessToken(action: PendingAuthAction, email: String): String? {
        cachedAccessToken?.let { return it }
        pendingAuthAction = action
        return when (val outcome = GoogleDriveBackupClient.requestDriveAuthorization(
            context = appContext,
            forceAccountPickerAndConsent = false,
            targetEmail = email,
        )) {
            is GoogleDriveBackupClient.AuthOutcome.Authorized -> {
                pendingAuthAction = null
                cachedAccessToken = outcome.accessToken
                outcome.accessToken
            }
            is GoogleDriveBackupClient.AuthOutcome.NeedsResolution -> {
                _resolutionIntents.tryEmit(outcome.pendingIntent)
                null
            }
            is GoogleDriveBackupClient.AuthOutcome.Failed -> {
                pendingAuthAction = null
                _uiState.update {
                    it.copy(
                        isCheckingRemote = false,
                        operationState = BackupOperationState.Error(
                            outcome.error,
                            canRetry = outcome.error is BackupError.Offline,
                        ),
                    )
                }
                null
            }
        }
    }

    private fun clearPendingPassphrase() {
        pendingBackupPassphrase?.fill('\u0000')
        pendingBackupPassphrase = null
    }

    override fun onCleared() {
        clearPendingPassphrase()
        super.onCleared()
    }
}
