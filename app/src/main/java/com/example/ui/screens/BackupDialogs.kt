package com.example.ui.screens

import android.text.format.DateFormat
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Lock
import androidx.compose.material.icons.outlined.Visibility
import androidx.compose.material.icons.outlined.VisibilityOff
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.backup.BackupPreview
import com.example.backup.BackupRules
import java.util.Date

@Composable
fun BackupPassphraseDialog(
    title: String,
    subtitle: String,
    confirmLabel: String,
    requireConfirmation: Boolean,
    offerSaveForAutoBackup: Boolean,
    onConfirm: (passphrase: CharArray, saveForAutoBackup: Boolean) -> Unit,
    onDismiss: () -> Unit,
) {
    var passphrase by remember { mutableStateOf("") }
    var confirmText by remember { mutableStateOf("") }
    var showPassword by remember { mutableStateOf(false) }
    var saveForAuto by remember { mutableStateOf(offerSaveForAutoBackup) }

    val longEnough = passphrase.length >= BackupRules.MIN_PASSPHRASE_LENGTH && passphrase.any { !it.isWhitespace() }
    val matches = !requireConfirmation || passphrase == confirmText
    val canSubmit = longEnough && matches

    AlertDialog(
        onDismissRequest = onDismiss,
        icon = {
            Icon(
                imageVector = Icons.Outlined.Lock,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.primary,
            )
        },
        title = { Text(text = title, style = MaterialTheme.typography.titleLarge) },
        text = {
            Column(
                modifier = Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                OutlinedTextField(
                    value = passphrase,
                    onValueChange = { passphrase = it },
                    label = { Text(stringResource(R.string.backup_passphrase_label)) },
                    singleLine = true,
                    visualTransformation = if (showPassword) VisualTransformation.None else PasswordVisualTransformation(),
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password),
                    trailingIcon = {
                        IconButton(onClick = { showPassword = !showPassword }) {
                            Icon(
                                imageVector = if (showPassword) Icons.Outlined.VisibilityOff else Icons.Outlined.Visibility,
                                contentDescription = stringResource(R.string.backup_toggle_passphrase_visibility),
                            )
                        }
                    },
                    isError = passphrase.isNotEmpty() && !longEnough,
                    supportingText = {
                        if (passphrase.isNotEmpty() && !longEnough) {
                            Text(stringResource(R.string.backup_passphrase_min_length, BackupRules.MIN_PASSPHRASE_LENGTH))
                        }
                    },
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("backup_passphrase_input"),
                )
                if (requireConfirmation) {
                    OutlinedTextField(
                        value = confirmText,
                        onValueChange = { confirmText = it },
                        label = { Text(stringResource(R.string.backup_passphrase_confirm_label)) },
                        singleLine = true,
                        visualTransformation = if (showPassword) VisualTransformation.None else PasswordVisualTransformation(),
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password),
                        isError = confirmText.isNotEmpty() && !matches,
                        supportingText = {
                            if (confirmText.isNotEmpty() && !matches) {
                                Text(stringResource(R.string.backup_passphrase_mismatch))
                            }
                        },
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("backup_passphrase_confirm_input"),
                    )
                }
                if (offerSaveForAutoBackup) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Checkbox(
                            checked = saveForAuto,
                            onCheckedChange = { saveForAuto = it },
                            modifier = Modifier.testTag("backup_save_key_checkbox"),
                        )
                        Spacer(modifier = Modifier.width(4.dp))
                        Text(
                            text = stringResource(R.string.backup_save_key_for_auto_label),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    val chars = passphrase.toCharArray()
                    passphrase = ""
                    confirmText = ""
                    onConfirm(chars, saveForAuto)
                },
                enabled = canSubmit,
                modifier = Modifier.testTag("backup_passphrase_confirm_button"),
            ) {
                Text(confirmLabel)
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text(stringResource(R.string.cancel_action))
            }
        },
    )
}

@Composable
fun RestorePreviewConfirmDialog(
    preview: BackupPreview,
    isDefaultSmsApp: Boolean,
    hasReadSmsPermission: Boolean,
    onRequestDefaultSmsRole: () -> Unit,
    onConfirmRestore: (restoreSmsIfAllowed: Boolean) -> Unit,
    onDismiss: () -> Unit,
) {
    val dateText = remember(preview.createdAtMs) {
        DateFormat.format("MMM d, yyyy • hh:mm a", Date(preview.createdAtMs)).toString()
    }
    val sizeText = remember(preview.sizeBytes) { BackupRules.formatByteSize(preview.sizeBytes) }
    val smsRoleReady = isDefaultSmsApp && hasReadSmsPermission

    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Text(
                text = stringResource(R.string.backup_restore_confirm_title),
                style = MaterialTheme.typography.titleLarge,
            )
        },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text(
                    text = stringResource(R.string.backup_restore_confirm_body),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                Surface(
                    shape = MaterialTheme.shapes.medium,
                    color = MaterialTheme.colorScheme.surfaceContainerHigh,
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(12.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        PreviewInfoRow(stringResource(R.string.backup_preview_source), preview.sourceLabel)
                        PreviewInfoRow(stringResource(R.string.backup_preview_date), dateText)
                        PreviewInfoRow(stringResource(R.string.backup_preview_size), sizeText)
                        PreviewInfoRow(stringResource(R.string.backup_preview_sms), preview.smsCount.toString())
                        PreviewInfoRow(stringResource(R.string.backup_preview_settings), preview.settingsCount.toString())
                    }
                }
                if (preview.smsCount > 0 && !smsRoleReady) {
                    Surface(
                        shape = MaterialTheme.shapes.small,
                        color = MaterialTheme.colorScheme.errorContainer,
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 12.dp, vertical = 8.dp),
                            verticalArrangement = Arrangement.spacedBy(4.dp),
                        ) {
                            Text(
                                text = stringResource(R.string.backup_restore_role_needed),
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onErrorContainer,
                            )
                            TextButton(
                                onClick = onRequestDefaultSmsRole,
                                modifier = Modifier.testTag("backup_request_role_button"),
                            ) {
                                Text(stringResource(R.string.backup_set_default_sms_action))
                            }
                        }
                    }
                }
                Text(
                    text = stringResource(R.string.backup_restore_safe_merge_note),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.primary,
                    fontWeight = FontWeight.Medium,
                )
            }
        },
        confirmButton = {
            Button(
                onClick = { onConfirmRestore(smsRoleReady) },
                modifier = Modifier.testTag("backup_restore_confirm_button"),
            ) {
                Text(
                    if (preview.smsCount > 0 && !smsRoleReady) {
                        stringResource(R.string.backup_restore_settings_only_action)
                    } else {
                        stringResource(R.string.backup_restore_now_action)
                    }
                )
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text(stringResource(R.string.cancel_action))
            }
        },
    )
}

@Composable
private fun PreviewInfoRow(label: String, value: String) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        Text(
            text = value,
            style = MaterialTheme.typography.bodySmall.copy(fontWeight = FontWeight.SemiBold),
            color = MaterialTheme.colorScheme.onSurface,
        )
    }
}

@Composable
fun BackupConfirmActionDialog(
    title: String,
    body: String,
    confirmLabel: String,
    isDestructive: Boolean = false,
    onConfirm: () -> Unit,
    onDismiss: () -> Unit,
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(title, style = MaterialTheme.typography.titleLarge) },
        text = {
            Text(
                text = body,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        },
        confirmButton = {
            Button(
                onClick = onConfirm,
                colors = if (isDestructive) {
                    ButtonDefaults.buttonColors(
                        containerColor = MaterialTheme.colorScheme.error,
                        contentColor = MaterialTheme.colorScheme.onError,
                    )
                } else {
                    ButtonDefaults.buttonColors()
                },
                modifier = Modifier.testTag("backup_confirm_dialog_button"),
            ) {
                Text(confirmLabel)
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text(stringResource(R.string.cancel_action))
            }
        },
    )
}

@Composable
fun AutomaticBackupPickerDialog(
    selectedFrequency: com.example.backup.AutoBackupFrequency,
    lastRunLabel: String,
    hasSavedKey: Boolean,
    onSelectFrequency: (com.example.backup.AutoBackupFrequency) -> Unit,
    onClearSavedKey: () -> Unit,
    onDismiss: () -> Unit,
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Text(
                text = stringResource(R.string.backup_automatic_title),
                style = MaterialTheme.typography.titleLarge,
            )
        },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Text(
                    text = stringResource(R.string.backup_auto_constraints_note),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                com.example.backup.AutoBackupFrequency.entries.forEach { option ->
                    val label = when (option) {
                        com.example.backup.AutoBackupFrequency.OFF -> stringResource(R.string.backup_auto_off)
                        com.example.backup.AutoBackupFrequency.DAILY -> stringResource(R.string.backup_auto_daily)
                        com.example.backup.AutoBackupFrequency.WEEKLY -> stringResource(R.string.backup_auto_weekly)
                        com.example.backup.AutoBackupFrequency.MONTHLY -> stringResource(R.string.backup_auto_monthly)
                    }
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("auto_backup_option_${option.storageKey}"),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        androidx.compose.material3.RadioButton(
                            selected = selectedFrequency == option,
                            onClick = { onSelectFrequency(option) },
                        )
                        TextButton(
                            onClick = { onSelectFrequency(option) },
                            modifier = Modifier.fillMaxWidth(),
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.Start,
                            ) {
                                Text(
                                    text = label,
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = MaterialTheme.colorScheme.onSurface,
                                )
                            }
                        }
                    }
                }
                Text(
                    text = "${stringResource(R.string.backup_auto_last_run_label)}: $lastRunLabel",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                if (hasSavedKey) {
                    TextButton(
                        onClick = onClearSavedKey,
                        modifier = Modifier.testTag("backup_clear_auto_key_button"),
                    ) {
                        Text(stringResource(R.string.backup_clear_auto_key_action))
                    }
                }
            }
        },
        confirmButton = {
            TextButton(onClick = onDismiss) {
                Text(stringResource(R.string.done_button))
            }
        },
    )
}

@Composable
fun DriveAccountActionsDialog(
    email: String,
    hasRemoteBackup: Boolean,
    onSwitchAccount: () -> Unit,
    onRefreshBackup: () -> Unit,
    onDeleteBackup: () -> Unit,
    onDisconnect: () -> Unit,
    onDismiss: () -> Unit,
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Text(
                text = stringResource(R.string.backup_drive_account_title),
                style = MaterialTheme.typography.titleLarge,
            )
        },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(
                    text = email,
                    style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.Medium),
                    color = MaterialTheme.colorScheme.onSurface,
                )
                Text(
                    text = stringResource(R.string.backup_drive_scope_badge),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                androidx.compose.material3.OutlinedButton(
                    onClick = onSwitchAccount,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("backup_switch_account_button"),
                ) {
                    Text(stringResource(R.string.backup_switch_account_action))
                }
                androidx.compose.material3.OutlinedButton(
                    onClick = onRefreshBackup,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("backup_refresh_button"),
                ) {
                    Text(stringResource(R.string.backup_refresh_action))
                }
                if (hasRemoteBackup) {
                    TextButton(
                        onClick = onDeleteBackup,
                        colors = ButtonDefaults.textButtonColors(
                            contentColor = MaterialTheme.colorScheme.error,
                        ),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("backup_delete_cloud_button"),
                    ) {
                        Text(stringResource(R.string.backup_delete_cloud_action))
                    }
                }
                TextButton(
                    onClick = onDisconnect,
                    colors = ButtonDefaults.textButtonColors(
                        contentColor = MaterialTheme.colorScheme.error,
                    ),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("backup_disconnect_button"),
                ) {
                    Text(stringResource(R.string.backup_disconnect_action))
                }
            }
        },
        confirmButton = {
            TextButton(onClick = onDismiss) {
                Text(stringResource(R.string.cancel_action))
            }
        },
    )
}

