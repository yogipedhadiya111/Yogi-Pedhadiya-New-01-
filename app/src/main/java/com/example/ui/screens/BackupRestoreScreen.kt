package com.example.ui.screens

import android.app.Activity
import android.text.format.DateFormat
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.IntentSenderRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.outlined.AddToDrive
import androidx.compose.material.icons.outlined.CalendarMonth
import androidx.compose.material.icons.outlined.CloudUpload
import androidx.compose.material.icons.outlined.Restore
import androidx.compose.material.icons.rounded.ChevronRight
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.R
import com.example.ads.AdManager
import com.example.ads.AdPlacement
import com.example.ads.AnchoredAdaptiveBanner
import com.example.backup.AutoBackupFrequency
import com.example.backup.AutoBackupRunStatus
import com.example.backup.BackupError
import com.example.backup.BackupOperationState
import com.example.backup.BackupRules
import com.example.backup.BackupViewModel
import com.example.backup.RetryAction
import com.google.android.libraries.ads.mobile.sdk.banner.AdSize
import java.util.Date

private enum class PassphraseDialogMode {
    NONE,
    BACKUP_NOW,
    AUTO_BACKUP_KEY,
    RESTORE_DECRYPT,
}

@Composable
fun BackupRestoreScreen(
    backupViewModel: BackupViewModel,
    onBack: () -> Unit,
    onRequestDefaultSmsRole: () -> Unit,
    onRestoreCompleted: () -> Unit,
    onShowMessage: (String) -> Unit,
    modifier: Modifier = Modifier,
) {
    BackHandler(onBack = onBack)
    val context = LocalContext.current
    val uiState by backupViewModel.uiState.collectAsStateWithLifecycle()

    var passphraseDialogMode by remember { mutableStateOf(PassphraseDialogMode.NONE) }
    var showAutoBackupDialog by remember { mutableStateOf(false) }
    var showAccountActionsDialog by remember { mutableStateOf(false) }
    var showDeleteCloudConfirm by remember { mutableStateOf(false) }
    var showDisconnectConfirm by remember { mutableStateOf(false) }
    var backupBannerFailed by remember(AdManager.adsReady) { mutableStateOf(false) }

    // Prevent fullscreen App Open / Interstitial interruptions during sign-in, backup, or restore.
    // The bottom anchored adaptive banner remains live and consent-gated below.
    DisposableEffect(Unit) {
        AdManager.isSensitiveFlowActive = true
        backupViewModel.refreshEnvironmentState()
        onDispose {
            AdManager.isSensitiveFlowActive = false
        }
    }

    val authResolutionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.StartIntentSenderForResult(),
    ) { result ->
        backupViewModel.onAuthorizationActivityResult(
            resultOk = result.resultCode == Activity.RESULT_OK,
            data = result.data,
        )
    }

    LaunchedEffect(Unit) {
        backupViewModel.resolutionIntents.collect { pendingIntent ->
            runCatching {
                authResolutionLauncher.launch(IntentSenderRequest.Builder(pendingIntent).build())
            }.onFailure {
                backupViewModel.onAuthorizationActivityResult(resultOk = false, data = null)
            }
        }
    }

    LaunchedEffect(Unit) {
        backupViewModel.restoreCompleted.collect {
            onRestoreCompleted()
        }
    }

    LaunchedEffect(uiState.operationState) {
        val state = uiState.operationState
        if (state is BackupOperationState.Success) {
            onShowMessage(state.message)
        }
        if (state is BackupOperationState.Idle &&
            backupViewModel.hasPendingRemoteEnvelopeAwaitingPassphrase() &&
            passphraseDialogMode == PassphraseDialogMode.NONE
        ) {
            passphraseDialogMode = PassphraseDialogMode.RESTORE_DECRYPT
        }
    }

    val neverText = stringResource(R.string.backup_value_never)
    val lastBackupValue = remember(uiState.lastSuccessfulBackupMs, neverText) {
        if (uiState.lastSuccessfulBackupMs > 0L) {
            DateFormat.format("MMM d, yyyy • hh:mm a", Date(uiState.lastSuccessfulBackupMs)).toString()
        } else {
            neverText
        }
    }
    val totalSizeValue = remember(uiState.lastBackupSizeBytes, neverText) {
        if (uiState.lastBackupSizeBytes > 0L) {
            BackupRules.formatByteSize(uiState.lastBackupSizeBytes)
        } else {
            neverText
        }
    }
    val remoteSubtitle = remember(uiState.remoteBackup) {
        val remote = uiState.remoteBackup
        if (remote != null) {
            val formattedDate = DateFormat.format("MMM d, hh:mm a", Date(remote.createdAtMs)).toString()
            "$formattedDate • ${BackupRules.formatByteSize(remote.sizeBytes)}"
        } else {
            null
        }
    }
    val autoFrequencyLabel = frequencyLabel(uiState.autoBackupFrequency)
    val autoLastRunLabel = if (uiState.lastAutoBackupRunMs > 0L) {
        "${DateFormat.format("MMM d, hh:mm a", Date(uiState.lastAutoBackupRunMs))} • ${autoStatusText(uiState.lastAutoBackupStatus)}"
    } else {
        neverText
    }

    Column(
        modifier = modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
            .navigationBarsPadding(),
    ) {
        // Top Bar — matches reference: back arrow + "Backup And Restore"
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .statusBarsPadding()
                .padding(horizontal = 4.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            IconButton(
                onClick = onBack,
                modifier = Modifier.testTag("backup_restore_back_button"),
            ) {
                Icon(
                    imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
                    contentDescription = stringResource(R.string.back_content_description),
                    tint = MaterialTheme.colorScheme.onBackground,
                )
            }
            Spacer(modifier = Modifier.width(4.dp))
            Text(
                text = stringResource(R.string.backup_screen_title),
                style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.SemiBold),
                color = MaterialTheme.colorScheme.onBackground,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }

        // Scrollable 4-card body matching the reference screen order & visual hierarchy
        Column(
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 16.dp, vertical = 10.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .widthIn(max = 600.dp),
                verticalArrangement = Arrangement.spacedBy(16.dp),
            ) {
                // Card 1: Backup summary card
                Surface(
                    shape = RoundedCornerShape(20.dp),
                    color = MaterialTheme.colorScheme.surfaceContainerLow,
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 18.dp, vertical = 20.dp),
                        verticalAlignment = Alignment.Top,
                        horizontalArrangement = Arrangement.spacedBy(14.dp),
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.CloudUpload,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier
                                .padding(top = 2.dp)
                                .size(22.dp),
                        )
                        Column(
                            modifier = Modifier.weight(1f),
                            verticalArrangement = Arrangement.spacedBy(10.dp),
                        ) {
                            Text(
                                text = stringResource(R.string.backup_intro_description),
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                            Spacer(modifier = Modifier.height(2.dp))
                            Text(
                                text = stringResource(R.string.backup_last_backup_line, lastBackupValue),
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurface,
                            )
                            Text(
                                text = stringResource(R.string.backup_total_size_line, totalSizeValue),
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurface,
                            )
                            Spacer(modifier = Modifier.height(4.dp))
                            Button(
                                onClick = {
                                    if (!uiState.isSignedIn) {
                                        backupViewModel.startSignInOrSwitchAccount()
                                    } else {
                                        passphraseDialogMode = PassphraseDialogMode.BACKUP_NOW
                                    }
                                },
                                enabled = !uiState.isBusy,
                                shape = RoundedCornerShape(12.dp),
                                colors = ButtonDefaults.buttonColors(
                                    containerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
                                    contentColor = MaterialTheme.colorScheme.onSurface,
                                    disabledContainerColor = MaterialTheme.colorScheme.surfaceContainer,
                                    disabledContentColor = MaterialTheme.colorScheme.onSurfaceVariant,
                                ),
                                contentPadding = PaddingValues(horizontal = 28.dp, vertical = 12.dp),
                                modifier = Modifier
                                    .heightIn(min = 48.dp)
                                    .testTag("backup_now_button"),
                            ) {
                                if (uiState.operationState is BackupOperationState.Working) {
                                    CircularProgressIndicator(
                                        modifier = Modifier.size(16.dp),
                                        strokeWidth = 2.dp,
                                        color = MaterialTheme.colorScheme.onSurface,
                                    )
                                    Spacer(modifier = Modifier.width(8.dp))
                                }
                                Text(
                                    text = stringResource(R.string.backup_short_action),
                                    style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.SemiBold),
                                )
                            }

                            AnimatedVisibility(visible = uiState.operationState is BackupOperationState.Working) {
                                val working = uiState.operationState as? BackupOperationState.Working
                                if (working != null) {
                                    Column(
                                        modifier = Modifier.fillMaxWidth(),
                                        verticalArrangement = Arrangement.spacedBy(4.dp),
                                    ) {
                                        if (working.progress != null) {
                                            LinearProgressIndicator(
                                                progress = { working.progress },
                                                modifier = Modifier.fillMaxWidth(),
                                            )
                                        } else {
                                            LinearProgressIndicator(modifier = Modifier.fillMaxWidth())
                                        }
                                        Text(
                                            text = working.stepLabel,
                                            style = MaterialTheme.typography.bodySmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        )
                                    }
                                }
                            }

                            AnimatedVisibility(visible = uiState.operationState is BackupOperationState.Error) {
                                val errState = uiState.operationState as? BackupOperationState.Error
                                if (errState != null) {
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        verticalAlignment = Alignment.CenterVertically,
                                    ) {
                                        Text(
                                            text = backupErrorText(errState.error),
                                            style = MaterialTheme.typography.bodySmall,
                                            color = MaterialTheme.colorScheme.error,
                                            modifier = Modifier.weight(1f),
                                        )
                                        if (errState.canRetry) {
                                            TextButton(
                                                onClick = {
                                                    when (uiState.pendingRetryAction) {
                                                        RetryAction.BACKUP_NOW -> passphraseDialogMode = PassphraseDialogMode.BACKUP_NOW
                                                        RetryAction.DOWNLOAD_FOR_RESTORE -> backupViewModel.downloadRemoteBackupForRestore()
                                                        else -> backupViewModel.refreshRemoteBackupMetadata()
                                                    }
                                                },
                                                modifier = Modifier.testTag("backup_retry_button"),
                                            ) {
                                                Text(stringResource(R.string.backup_retry_action))
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }
                }

                // Card 2: Google Drive account
                BackupOptionRowCard(
                    icon = Icons.Outlined.AddToDrive,
                    title = stringResource(R.string.backup_drive_account_title),
                    subtitle = uiState.connectedEmail ?: stringResource(R.string.backup_select_account_subtitle),
                    enabled = !uiState.isBusy,
                    showChevron = true,
                    onClick = {
                        if (uiState.isSignedIn) {
                            showAccountActionsDialog = true
                        } else {
                            backupViewModel.startSignInOrSwitchAccount()
                        }
                    },
                    testTag = "backup_google_account_row",
                )

                // Card 3: Restore (strictly disabled until a valid backup exists)
                BackupOptionRowCard(
                    icon = Icons.Outlined.Restore,
                    title = stringResource(R.string.backup_restore_short_title),
                    subtitle = remoteSubtitle ?: stringResource(R.string.backup_select_backup_subtitle),
                    enabled = uiState.canRestoreFromDrive,
                    showChevron = uiState.canRestoreFromDrive,
                    onClick = backupViewModel::downloadRemoteBackupForRestore,
                    testTag = "backup_restore_drive_row",
                )

                // Card 4: Automatic Backup
                BackupOptionRowCard(
                    icon = Icons.Outlined.CalendarMonth,
                    title = stringResource(R.string.backup_automatic_title),
                    subtitle = autoFrequencyLabel,
                    enabled = !uiState.isBusy,
                    showChevron = true,
                    onClick = { showAutoBackupDialog = true },
                    testTag = "backup_automatic_row",
                )
            }
        }

        // Stable bottom AdMob anchored adaptive banner area above the Android navigation bar.
        // Live creative is supplied exclusively by AdMob (test ads in debug, production in release).
        if (AdManager.adsReady && !backupBannerFailed) {
            BoxWithConstraints(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(MaterialTheme.colorScheme.background),
                contentAlignment = Alignment.BottomCenter,
            ) {
                val widthDp = maxWidth.value.toInt().coerceAtLeast(320)
                val reservedHeightDp = remember(context, widthDp) {
                    runCatching {
                        AdSize.getCurrentOrientationAnchoredAdaptiveBannerAdSize(context, widthDp)
                            .height
                            .coerceAtLeast(50)
                    }.getOrDefault(60)
                }
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = reservedHeightDp.dp)
                        .padding(top = 8.dp),
                    contentAlignment = Alignment.BottomCenter,
                ) {
                    AnchoredAdaptiveBanner(
                        placement = AdPlacement.BANNER_HOME_BOTTOM,
                        showTopDivider = true,
                        onLoadedChange = { loaded -> if (loaded) backupBannerFailed = false },
                        onLoadFailed = { backupBannerFailed = true },
                    )
                }
            }
        }
    }

    // --- Dialogs ---

    if (showAutoBackupDialog) {
        AutomaticBackupPickerDialog(
            selectedFrequency = uiState.autoBackupFrequency,
            lastRunLabel = autoLastRunLabel,
            hasSavedKey = uiState.hasAutoBackupKeyStored,
            onSelectFrequency = { option ->
                backupViewModel.setAutoBackupFrequency(option)
                if (option != AutoBackupFrequency.OFF && !uiState.hasAutoBackupKeyStored) {
                    showAutoBackupDialog = false
                    passphraseDialogMode = PassphraseDialogMode.AUTO_BACKUP_KEY
                }
            },
            onClearSavedKey = backupViewModel::clearSavedAutoBackupKey,
            onDismiss = { showAutoBackupDialog = false },
        )
    }

    if (showAccountActionsDialog && uiState.isSignedIn) {
        DriveAccountActionsDialog(
            email = uiState.connectedEmail.orEmpty(),
            hasRemoteBackup = uiState.remoteBackup != null,
            onSwitchAccount = {
                showAccountActionsDialog = false
                backupViewModel.startSignInOrSwitchAccount()
            },
            onRefreshBackup = {
                showAccountActionsDialog = false
                backupViewModel.refreshRemoteBackupMetadata()
            },
            onDeleteBackup = {
                showAccountActionsDialog = false
                showDeleteCloudConfirm = true
            },
            onDisconnect = {
                showAccountActionsDialog = false
                showDisconnectConfirm = true
            },
            onDismiss = { showAccountActionsDialog = false },
        )
    }

    when (passphraseDialogMode) {
        PassphraseDialogMode.BACKUP_NOW -> BackupPassphraseDialog(
            title = stringResource(R.string.backup_set_passphrase_title),
            subtitle = stringResource(R.string.backup_set_passphrase_body),
            confirmLabel = stringResource(R.string.backup_short_action),
            requireConfirmation = true,
            offerSaveForAutoBackup = true,
            onConfirm = { chars, saveKey ->
                passphraseDialogMode = PassphraseDialogMode.NONE
                backupViewModel.startDriveBackup(chars, saveKey)
            },
            onDismiss = { passphraseDialogMode = PassphraseDialogMode.NONE },
        )

        PassphraseDialogMode.AUTO_BACKUP_KEY -> BackupPassphraseDialog(
            title = stringResource(R.string.backup_auto_key_title),
            subtitle = stringResource(R.string.backup_auto_key_body),
            confirmLabel = stringResource(R.string.backup_save_key_action),
            requireConfirmation = true,
            offerSaveForAutoBackup = false,
            onConfirm = { chars, _ ->
                passphraseDialogMode = PassphraseDialogMode.NONE
                backupViewModel.saveAutoBackupPassphrase(chars)
            },
            onDismiss = {
                passphraseDialogMode = PassphraseDialogMode.NONE
                if (!uiState.hasAutoBackupKeyStored) {
                    backupViewModel.setAutoBackupFrequency(AutoBackupFrequency.OFF)
                }
            },
        )

        PassphraseDialogMode.RESTORE_DECRYPT -> BackupPassphraseDialog(
            title = stringResource(R.string.backup_enter_passphrase_title),
            subtitle = stringResource(R.string.backup_enter_passphrase_body),
            confirmLabel = stringResource(R.string.backup_verify_and_preview_action),
            requireConfirmation = false,
            offerSaveForAutoBackup = false,
            onConfirm = { chars, _ ->
                passphraseDialogMode = PassphraseDialogMode.NONE
                backupViewModel.decryptPendingBackupWithPassphrase(chars)
            },
            onDismiss = {
                passphraseDialogMode = PassphraseDialogMode.NONE
                backupViewModel.cancelPendingRestore()
            },
        )

        PassphraseDialogMode.NONE -> Unit
    }

    uiState.restorePreview?.let { preview ->
        RestorePreviewConfirmDialog(
            preview = preview,
            isDefaultSmsApp = uiState.isDefaultSmsApp,
            hasReadSmsPermission = uiState.hasReadSmsPermission,
            onRequestDefaultSmsRole = onRequestDefaultSmsRole,
            onConfirmRestore = { restoreSms ->
                backupViewModel.confirmAndExecuteRestore(restoreSms)
            },
            onDismiss = backupViewModel::cancelPendingRestore,
        )
    }

    if (showDeleteCloudConfirm) {
        BackupConfirmActionDialog(
            title = stringResource(R.string.backup_delete_cloud_confirm_title),
            body = stringResource(R.string.backup_delete_cloud_confirm_body),
            confirmLabel = stringResource(R.string.delete_action),
            isDestructive = true,
            onConfirm = {
                showDeleteCloudConfirm = false
                backupViewModel.deleteRemoteBackup()
            },
            onDismiss = { showDeleteCloudConfirm = false },
        )
    }

    if (showDisconnectConfirm) {
        BackupConfirmActionDialog(
            title = stringResource(R.string.backup_disconnect_confirm_title),
            body = stringResource(R.string.backup_disconnect_confirm_body),
            confirmLabel = stringResource(R.string.backup_disconnect_action),
            isDestructive = true,
            onConfirm = {
                showDisconnectConfirm = false
                backupViewModel.disconnectAccount()
            },
            onDismiss = { showDisconnectConfirm = false },
        )
    }
}

@Composable
private fun BackupOptionRowCard(
    icon: ImageVector,
    title: String,
    subtitle: String,
    enabled: Boolean,
    showChevron: Boolean,
    onClick: () -> Unit,
    testTag: String,
) {
    val isDark = com.example.ui.theme.LocalMessagesExtraColors.current.isDark
    val contentAlpha = if (enabled) 1f else if (isDark) 0.45f else 0.58f
    Surface(
        shape = RoundedCornerShape(20.dp),
        color = MaterialTheme.colorScheme.surfaceContainerLow,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = 76.dp)
            .clickable(enabled = enabled, onClick = onClick)
            .testTag(testTag),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 18.dp, vertical = 16.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = contentAlpha),
                modifier = Modifier.size(24.dp),
            )
            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(2.dp),
            ) {
                Text(
                    text = title,
                    style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Medium),
                    color = MaterialTheme.colorScheme.onSurface.copy(alpha = contentAlpha),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = contentAlpha),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
            if (showChevron) {
                Icon(
                    imageVector = Icons.Rounded.ChevronRight,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.size(24.dp),
                )
            }
        }
    }
}

@Composable
private fun frequencyLabel(frequency: AutoBackupFrequency): String = when (frequency) {
    AutoBackupFrequency.OFF -> stringResource(R.string.backup_auto_off)
    AutoBackupFrequency.DAILY -> stringResource(R.string.backup_auto_daily)
    AutoBackupFrequency.WEEKLY -> stringResource(R.string.backup_auto_weekly)
    AutoBackupFrequency.MONTHLY -> stringResource(R.string.backup_auto_monthly)
}

@Composable
private fun autoStatusText(status: AutoBackupRunStatus): String = when (status) {
    AutoBackupRunStatus.NEVER -> stringResource(R.string.backup_value_never)
    AutoBackupRunStatus.SUCCESS -> stringResource(R.string.backup_auto_status_success)
    AutoBackupRunStatus.OFFLINE -> stringResource(R.string.backup_error_offline)
    AutoBackupRunStatus.SIGNED_OUT -> stringResource(R.string.backup_error_signed_out)
    AutoBackupRunStatus.QUOTA_EXCEEDED -> stringResource(R.string.backup_error_quota)
    AutoBackupRunStatus.PASSPHRASE_MISSING -> stringResource(R.string.backup_auto_status_key_missing)
    AutoBackupRunStatus.PERMISSION_DENIED -> stringResource(R.string.backup_error_permission_denied)
    AutoBackupRunStatus.FAILED -> stringResource(R.string.backup_auto_status_failed)
}

@Composable
private fun backupErrorText(error: BackupError): String = when (error) {
    BackupError.Offline -> stringResource(R.string.backup_error_offline)
    BackupError.SignedOut -> stringResource(R.string.backup_error_signed_out)
    BackupError.PermissionDenied -> stringResource(R.string.backup_error_permission_denied)
    BackupError.QuotaExceeded -> stringResource(R.string.backup_error_quota)
    BackupError.InvalidBackup -> stringResource(R.string.backup_restore_failed)
    BackupError.WrongPassphrase -> stringResource(R.string.backup_error_wrong_passphrase)
    BackupError.OAuthNotConfigured -> stringResource(R.string.backup_error_oauth_not_configured)
    BackupError.PassphraseRequired -> stringResource(R.string.backup_passphrase_min_length, BackupRules.MIN_PASSPHRASE_LENGTH)
    BackupError.RoleRequiredForSms -> stringResource(R.string.backup_restore_role_needed)
    is BackupError.DriveApiError -> stringResource(R.string.backup_error_drive_api, error.code)
    is BackupError.Unknown -> stringResource(R.string.backup_error_generic)
}
