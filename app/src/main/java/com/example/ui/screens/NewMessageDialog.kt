package com.example.ui.screens

import android.app.Activity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Contacts
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.util.createPhoneContactPickerIntent
import com.example.util.readPickedPhoneNumber

@Composable
fun NewMessageDialog(
    initialRecipient: String?,
    initialMessage: String? = null,
    onDismiss: () -> Unit,
    onCreate: (recipient: String, body: String) -> Unit,
    onShowMessage: (String) -> Unit = {},
) {
    val context = LocalContext.current
    var recipient by rememberSaveable { mutableStateOf(initialRecipient.orEmpty()) }
    var message by rememberSaveable { mutableStateOf(initialMessage.orEmpty()) }
    val pickerUnavailable = stringResource(R.string.pick_contact_unavailable)
    val pickerFailed = stringResource(R.string.pick_contact_failed)

    val contactPickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.StartActivityForResult(),
    ) { result ->
        if (result.resultCode == Activity.RESULT_OK) {
            val number = readPickedPhoneNumber(context, result.data?.data)
            if (!number.isNullOrBlank()) {
                recipient = number
            } else {
                onShowMessage(pickerFailed)
            }
        }
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(R.string.compose_new_message)) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Text(
                    text = stringResource(R.string.new_message_real_sms_hint),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(4.dp),
                ) {
                    OutlinedTextField(
                        value = recipient,
                        onValueChange = { recipient = it },
                        label = { Text(stringResource(R.string.calls_number_hint)) },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Phone),
                        singleLine = true,
                        modifier = Modifier
                            .weight(1f)
                            .testTag("new_message_recipient_input"),
                    )
                    IconButton(
                        onClick = {
                            try {
                                contactPickerLauncher.launch(createPhoneContactPickerIntent())
                            } catch (_: Exception) {
                                onShowMessage(pickerUnavailable)
                            }
                        },
                        modifier = Modifier.testTag("new_message_pick_contact_button"),
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.Contacts,
                            contentDescription = stringResource(R.string.pick_contact_cd),
                            tint = MaterialTheme.colorScheme.primary,
                        )
                    }
                }
                OutlinedTextField(
                    value = message,
                    onValueChange = { message = it },
                    label = { Text(stringResource(R.string.message_input_hint)) },
                    minLines = 2,
                    maxLines = 4,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("new_message_body_input"),
                )
            }
        },
        confirmButton = {
            Button(
                onClick = { onCreate(recipient, message) },
                enabled = recipient.isNotBlank(),
                modifier = Modifier.testTag("new_message_start_button"),
            ) {
                Text(stringResource(R.string.send_content_description))
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text(stringResource(R.string.cancel_action))
            }
        },
    )
}
