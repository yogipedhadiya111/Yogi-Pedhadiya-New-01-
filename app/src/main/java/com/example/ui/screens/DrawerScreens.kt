package com.example.ui.screens

import android.app.Activity
import android.app.DatePickerDialog
import android.app.TimePickerDialog
import android.text.format.DateFormat
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.Send
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material.icons.outlined.Archive
import androidx.compose.material.icons.outlined.Backup
import androidx.compose.material.icons.outlined.Block
import androidx.compose.material.icons.outlined.CloudOff
import androidx.compose.material.icons.outlined.Contacts
import androidx.compose.material.icons.outlined.DeleteOutline
import androidx.compose.material.icons.outlined.Download
import androidx.compose.material.icons.outlined.PhoneDisabled
import androidx.compose.material.icons.outlined.Restore
import androidx.compose.material.icons.outlined.Schedule
import androidx.compose.material.icons.outlined.StarOutline
import androidx.compose.material.icons.outlined.Unarchive
import androidx.compose.material.icons.rounded.Star
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextDirection
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.ads.AdPlacement
import com.example.ads.AnchoredAdaptiveBanner
import com.example.data.PreferencesStore
import com.example.model.Conversation
import com.example.model.ScheduledSms
import com.example.ui.components.SenderAvatar
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.util.Calendar
import java.util.Date

@Composable
private fun DrawerSubScreenTopBar(
    title: String,
    onBack: () -> Unit,
    testTag: String,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .statusBarsPadding()
            .padding(horizontal = 4.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        IconButton(
            onClick = onBack,
            modifier = Modifier.testTag(testTag),
        ) {
            Icon(
                imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
                contentDescription = stringResource(R.string.back_content_description),
                tint = MaterialTheme.colorScheme.onSurface,
            )
        }
        Text(
            text = title,
            style = MaterialTheme.typography.titleLarge,
            color = MaterialTheme.colorScheme.onSurface,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
    }
}

@Composable
private fun DrawerEmptyState(
    icon: ImageVector,
    title: String,
    subtitle: String,
    modifier: Modifier = Modifier,
) {
    Column(
        modifier = modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 32.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center,
    ) {
        Icon(
            imageVector = icon,
            contentDescription = null,
            tint = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.size(52.dp),
        )
        Spacer(modifier = Modifier.height(14.dp))
        Text(
            text = title,
            style = MaterialTheme.typography.titleLarge,
            color = MaterialTheme.colorScheme.onSurface,
            textAlign = TextAlign.Center,
        )
        Spacer(modifier = Modifier.height(8.dp))
        Text(
            text = subtitle,
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            textAlign = TextAlign.Center,
        )
    }
}

@Composable
fun ArchivedScreen(
    conversations: List<Conversation>,
    onBack: () -> Unit,
    onOpenConversation: (String) -> Unit,
    onUnarchive: (String) -> Unit,
    modifier: Modifier = Modifier,
) {
    BackHandler(onBack = onBack)

    Column(
        modifier = modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
            .navigationBarsPadding(),
    ) {
        DrawerSubScreenTopBar(
            title = stringResource(R.string.drawer_archived),
            onBack = onBack,
            testTag = "archived_back_button",
        )
        Surface(
            color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.4f),
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 6.dp),
            shape = RoundedCornerShape(12.dp),
        ) {
            Text(
                text = stringResource(R.string.archived_local_note),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onPrimaryContainer,
                modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
            )
        }
        if (conversations.isEmpty()) {
            DrawerEmptyState(
                icon = Icons.Outlined.Archive,
                title = stringResource(R.string.archived_empty_title),
                subtitle = stringResource(R.string.archived_empty_subtitle),
                modifier = Modifier.weight(1f),
            )
        } else {
            LazyColumn(
                modifier = Modifier.weight(1f),
                contentPadding = PaddingValues(vertical = 8.dp),
            ) {
                items(conversations, key = { it.id }) { conv ->
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable { onOpenConversation(conv.id) }
                            .padding(horizontal = 16.dp, vertical = 12.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                    ) {
                        SenderAvatar(conv.avatarInitial, conv.avatarColorIndex, size = 44.dp)
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = conv.senderName,
                                style = MaterialTheme.typography.titleMedium.copy(
                                    textDirection = TextDirection.Content,
                                ),
                                color = MaterialTheme.colorScheme.onSurface,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                            Text(
                                text = conv.preview,
                                style = MaterialTheme.typography.bodySmall.copy(
                                    textDirection = TextDirection.Content,
                                ),
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }
                        IconButton(
                            onClick = { onUnarchive(conv.id) },
                            modifier = Modifier.testTag("unarchive_${conv.id}"),
                        ) {
                            Icon(
                                imageVector = Icons.Outlined.Unarchive,
                                contentDescription = stringResource(R.string.unarchive_action),
                                tint = MaterialTheme.colorScheme.secondary,
                            )
                        }
                    }
                    HorizontalDivider(
                        color = MaterialTheme.colorScheme.outlineVariant,
                        modifier = Modifier.padding(horizontal = 16.dp),
                    )
                }
            }
        }
        AnchoredAdaptiveBanner(
            placement = AdPlacement.BANNER_ARCHIVED,
            modifier = Modifier.fillMaxWidth(),
        )
    }
}

@Composable
fun ScheduledScreen(
    scheduledMessages: List<ScheduledSms>,
    onBack: () -> Unit,
    onSchedule: (recipient: String, body: String, timeMs: Long) -> Boolean,
    onSendNow: (String) -> Unit,
    onDelete: (String) -> Unit,
    onShowMessage: (String) -> Unit = {},
    modifier: Modifier = Modifier,
) {
    BackHandler(onBack = onBack)
    var showCreateDialog by remember { mutableStateOf(false) }
    var pendingDeleteItem by remember { mutableStateOf<ScheduledSms?>(null) }
    val savedNotice = stringResource(R.string.schedule_saved_notice)

    var scheduledBannerLoaded by remember { mutableStateOf(false) }

    Scaffold(
        modifier = modifier.fillMaxSize(),
        containerColor = MaterialTheme.colorScheme.background,
        bottomBar = {
            AnchoredAdaptiveBanner(
                placement = AdPlacement.BANNER_SCHEDULED,
                visible = !showCreateDialog,
                onLoadedChange = { scheduledBannerLoaded = it },
                modifier = Modifier
                    .fillMaxWidth()
                    .background(MaterialTheme.colorScheme.surface)
                    .then(if (scheduledBannerLoaded) Modifier.navigationBarsPadding() else Modifier),
            )
        },
        floatingActionButton = {
            FloatingActionButton(
                onClick = { showCreateDialog = true },
                containerColor = MaterialTheme.colorScheme.primary,
                contentColor = Color.White,
                modifier = Modifier
                    .then(if (scheduledBannerLoaded) Modifier else Modifier.navigationBarsPadding())
                    .testTag("add_scheduled_sms_fab"),
            ) {
                Icon(
                    imageVector = Icons.Outlined.Add,
                    contentDescription = stringResource(R.string.schedule_new_action),
                )
            }
        },
    ) { innerPadding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(bottom = innerPadding.calculateBottomPadding()),
        ) {
            DrawerSubScreenTopBar(
                title = stringResource(R.string.drawer_scheduled),
                onBack = onBack,
                testTag = "scheduled_back_button",
            )
            Surface(
                color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.4f),
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 6.dp),
                shape = RoundedCornerShape(12.dp),
            ) {
                Text(
                    text = stringResource(R.string.scheduled_limitation_note),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onPrimaryContainer,
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                )
            }

            if (scheduledMessages.isEmpty()) {
                DrawerEmptyState(
                    icon = Icons.Outlined.Schedule,
                    title = stringResource(R.string.scheduled_empty_title),
                    subtitle = stringResource(R.string.scheduled_empty_subtitle),
                    modifier = Modifier.weight(1f),
                )
            } else {
                LazyColumn(
                    modifier = Modifier.weight(1f),
                    contentPadding = PaddingValues(horizontal = 16.dp, vertical = 8.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    items(scheduledMessages, key = { it.id }) { item ->
                        val isDue = item.scheduledTimeMs <= System.currentTimeMillis()
                        val timeText = remember(item.scheduledTimeMs) {
                            DateFormat.format("dd MMM yyyy, hh:mm a", Date(item.scheduledTimeMs)).toString()
                        }
                        Surface(
                            shape = RoundedCornerShape(16.dp),
                            color = MaterialTheme.colorScheme.surfaceContainerLow,
                            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                            modifier = Modifier.fillMaxWidth(),
                        ) {
                            Column(modifier = Modifier.padding(14.dp)) {
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Text(
                                        text = item.recipient,
                                        style = MaterialTheme.typography.titleMedium.copy(
                                            textDirection = TextDirection.Ltr,
                                        ),
                                        color = MaterialTheme.colorScheme.onSurface,
                                        modifier = Modifier.weight(1f),
                                    )
                                    Text(
                                        text = if (isDue) stringResource(R.string.scheduled_due_label) else timeText,
                                        style = MaterialTheme.typography.labelSmall,
                                        color = if (isDue) {
                                            MaterialTheme.colorScheme.secondary
                                        } else {
                                            MaterialTheme.colorScheme.onSurfaceVariant
                                        },
                                    )
                                }
                                if (isDue) {
                                    Text(
                                        text = timeText,
                                        style = MaterialTheme.typography.labelSmall.copy(
                                            textDirection = TextDirection.Ltr,
                                        ),
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    )
                                }
                                Spacer(modifier = Modifier.height(6.dp))
                                Text(
                                    text = item.body,
                                    style = MaterialTheme.typography.bodyMedium.copy(
                                        textDirection = TextDirection.Content,
                                    ),
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                                Spacer(modifier = Modifier.height(8.dp))
                                Row(
                                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                                    modifier = Modifier.fillMaxWidth(),
                                ) {
                                    OutlinedButton(
                                        onClick = { onSendNow(item.id) },
                                        modifier = Modifier.weight(1f),
                                    ) {
                                        Icon(
                                            imageVector = Icons.AutoMirrored.Rounded.Send,
                                            contentDescription = null,
                                            modifier = Modifier.size(16.dp),
                                        )
                                        Spacer(modifier = Modifier.width(6.dp))
                                        Text(stringResource(R.string.send_now_action))
                                    }
                                    IconButton(
                                        onClick = { pendingDeleteItem = item },
                                        modifier = Modifier.testTag("delete_scheduled_${item.id}"),
                                    ) {
                                        Icon(
                                            imageVector = Icons.Outlined.DeleteOutline,
                                            contentDescription = stringResource(R.string.delete_action),
                                            tint = MaterialTheme.colorScheme.error,
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    if (showCreateDialog) {
        CreateScheduledSmsDialog(
            onDismiss = { showCreateDialog = false },
            onSave = { recipient, body, timeMs ->
                if (onSchedule(recipient, body, timeMs)) {
                    showCreateDialog = false
                    onShowMessage(savedNotice)
                }
            },
            onShowMessage = onShowMessage,
        )
    }

    pendingDeleteItem?.let { target ->
        AlertDialog(
            onDismissRequest = { pendingDeleteItem = null },
            title = { Text(stringResource(R.string.schedule_delete_title)) },
            text = { Text(stringResource(R.string.schedule_delete_body)) },
            confirmButton = {
                Button(
                    onClick = {
                        onDelete(target.id)
                        pendingDeleteItem = null
                    },
                    colors = ButtonDefaults.buttonColors(
                        containerColor = MaterialTheme.colorScheme.error,
                    ),
                    modifier = Modifier.testTag("confirm_delete_scheduled_button"),
                ) {
                    Text(stringResource(R.string.delete_action))
                }
            },
            dismissButton = {
                TextButton(onClick = { pendingDeleteItem = null }) {
                    Text(stringResource(R.string.cancel_action))
                }
            },
        )
    }
}

@Composable
fun CreateScheduledSmsDialog(
    initialRecipient: String = "",
    initialBody: String = "",
    onDismiss: () -> Unit,
    onSave: (String, String, Long) -> Unit,
    onShowMessage: (String) -> Unit = {},
) {
    val context = LocalContext.current
    var recipient by remember { mutableStateOf(initialRecipient) }
    var body by remember { mutableStateOf(initialBody) }
    var scheduledMs by remember {
        mutableLongStateOf(System.currentTimeMillis() + 60 * 60 * 1000L)
    }
    var showConfirmStep by remember { mutableStateOf(false) }

    val pickerUnavailable = stringResource(R.string.pick_contact_unavailable)
    val pickerFailed = stringResource(R.string.pick_contact_failed)
    val formattedDate = remember(scheduledMs) {
        DateFormat.format("dd MMM yyyy, hh:mm a", Date(scheduledMs)).toString()
    }

    val contactPickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.StartActivityForResult(),
    ) { result ->
        if (result.resultCode == Activity.RESULT_OK) {
            val number = com.example.util.readPickedPhoneNumber(context, result.data?.data)
            if (!number.isNullOrBlank()) {
                recipient = number
            } else {
                onShowMessage(pickerFailed)
            }
        }
    }

    fun pickDateTime() {
        val cal = Calendar.getInstance().apply { timeInMillis = scheduledMs }
        DatePickerDialog(
            context,
            { _, year, month, day ->
                val timeCal = Calendar.getInstance().apply { timeInMillis = scheduledMs }
                TimePickerDialog(
                    context,
                    { _, hour, minute ->
                        val next = Calendar.getInstance().apply {
                            set(year, month, day, hour, minute, 0)
                            set(Calendar.MILLISECOND, 0)
                        }
                        scheduledMs = next.timeInMillis
                    },
                    timeCal.get(Calendar.HOUR_OF_DAY),
                    timeCal.get(Calendar.MINUTE),
                    false,
                ).show()
            },
            cal.get(Calendar.YEAR),
            cal.get(Calendar.MONTH),
            cal.get(Calendar.DAY_OF_MONTH),
        ).show()
    }

    if (showConfirmStep) {
        AlertDialog(
            onDismissRequest = { showConfirmStep = false },
            title = { Text(stringResource(R.string.schedule_confirm_title)) },
            text = {
                Text(
                    text = stringResource(
                        R.string.schedule_confirm_body,
                        recipient.trim(),
                        formattedDate,
                        body.trim(),
                    ),
                    style = MaterialTheme.typography.bodyMedium,
                )
            },
            confirmButton = {
                Button(
                    onClick = {
                        showConfirmStep = false
                        onSave(recipient.trim(), body.trim(), scheduledMs)
                    },
                    modifier = Modifier.testTag("confirm_save_scheduled_button"),
                ) {
                    Text(stringResource(R.string.schedule_confirm_save))
                }
            },
            dismissButton = {
                TextButton(onClick = { showConfirmStep = false }) {
                    Text(stringResource(R.string.cancel_action))
                }
            },
        )
    } else {
        AlertDialog(
            onDismissRequest = onDismiss,
            title = { Text(stringResource(R.string.schedule_new_action)) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(4.dp),
                    ) {
                        OutlinedTextField(
                            value = recipient,
                            onValueChange = { recipient = it },
                            label = { Text(stringResource(R.string.recipient_number_label)) },
                            singleLine = true,
                            modifier = Modifier
                                .weight(1f)
                                .testTag("schedule_recipient_input"),
                        )
                        IconButton(
                            onClick = {
                                try {
                                    contactPickerLauncher.launch(com.example.util.createPhoneContactPickerIntent())
                                } catch (_: Exception) {
                                    onShowMessage(pickerUnavailable)
                                }
                            },
                            modifier = Modifier.testTag("schedule_pick_contact_button"),
                        ) {
                            Icon(
                                imageVector = Icons.Outlined.Contacts,
                                contentDescription = stringResource(R.string.pick_contact_cd),
                                tint = MaterialTheme.colorScheme.primary,
                            )
                        }
                    }
                    OutlinedTextField(
                        value = body,
                        onValueChange = { body = it },
                        label = { Text(stringResource(R.string.message_input_hint)) },
                        minLines = 2,
                        maxLines = 4,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("schedule_body_input"),
                    )
                    OutlinedButton(
                        onClick = ::pickDateTime,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("schedule_pick_datetime_button"),
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.Schedule,
                            contentDescription = null,
                            modifier = Modifier.size(18.dp),
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(formattedDate)
                    }
                }
            },
            confirmButton = {
                Button(
                    onClick = { showConfirmStep = true },
                    enabled = recipient.isNotBlank() && body.isNotBlank(),
                    modifier = Modifier.testTag("schedule_save_next_button"),
                ) {
                    Text(stringResource(R.string.save_action))
                }
            },
            dismissButton = {
                TextButton(onClick = onDismiss) {
                    Text(stringResource(R.string.cancel_action))
                }
            },
        )
    }
}

@Composable
fun StarredScreen(
    conversations: List<Conversation>,
    onBack: () -> Unit,
    onOpenConversation: (String) -> Unit,
    onUnstarConversation: (String) -> Unit,
    onUnstarMessage: (conversationId: String, messageId: String) -> Unit,
    modifier: Modifier = Modifier,
) {
    BackHandler(onBack = onBack)

    val starredConversations = remember(conversations) {
        conversations.filter { it.isStarred }
    }
    val starredMessages = remember(conversations) {
        conversations.flatMap { conv ->
            conv.messages.filter { it.isStarred }.map { msg -> conv to msg }
        }.sortedByDescending { it.second.timestampMs }
    }

    Column(
        modifier = modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
            .navigationBarsPadding(),
    ) {
        DrawerSubScreenTopBar(
            title = stringResource(R.string.drawer_starred),
            onBack = onBack,
            testTag = "starred_back_button",
        )
        if (starredConversations.isEmpty() && starredMessages.isEmpty()) {
            DrawerEmptyState(
                icon = Icons.Outlined.StarOutline,
                title = stringResource(R.string.starred_empty_title),
                subtitle = stringResource(R.string.starred_empty_subtitle),
                modifier = Modifier.weight(1f),
            )
        } else {
            LazyColumn(
                modifier = Modifier.weight(1f),
                contentPadding = PaddingValues(vertical = 8.dp),
            ) {
                if (starredConversations.isNotEmpty()) {
                    item {
                        Text(
                            text = stringResource(R.string.starred_conversations_header),
                            style = MaterialTheme.typography.labelLarge,
                            color = MaterialTheme.colorScheme.secondary,
                            modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp),
                        )
                    }
                    items(starredConversations, key = { "sc_${it.id}" }) { conv ->
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable { onOpenConversation(conv.id) }
                                .padding(horizontal = 16.dp, vertical = 10.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(12.dp),
                        ) {
                            SenderAvatar(conv.avatarInitial, conv.avatarColorIndex, size = 42.dp)
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = conv.senderName,
                                    style = MaterialTheme.typography.titleMedium.copy(
                                        textDirection = TextDirection.Content,
                                    ),
                                    color = MaterialTheme.colorScheme.onSurface,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                                Text(
                                    text = conv.preview,
                                    style = MaterialTheme.typography.bodySmall.copy(
                                        textDirection = TextDirection.Content,
                                    ),
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                            }
                            IconButton(onClick = { onUnstarConversation(conv.id) }) {
                                Icon(
                                    imageVector = Icons.Rounded.Star,
                                    contentDescription = stringResource(R.string.unstar_action),
                                    tint = MaterialTheme.colorScheme.secondary,
                                )
                            }
                        }
                        HorizontalDivider(
                            color = MaterialTheme.colorScheme.outlineVariant,
                            modifier = Modifier.padding(horizontal = 16.dp),
                        )
                    }
                }

                if (starredMessages.isNotEmpty()) {
                    item {
                        Text(
                            text = stringResource(R.string.starred_messages_header),
                            style = MaterialTheme.typography.labelLarge,
                            color = MaterialTheme.colorScheme.secondary,
                            modifier = Modifier.padding(horizontal = 16.dp, vertical = 10.dp),
                        )
                    }
                    items(starredMessages, key = { "sm_${it.second.id}" }) { (conv, msg) ->
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable { onOpenConversation(conv.id) }
                                .padding(horizontal = 16.dp, vertical = 10.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(12.dp),
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Text(
                                        text = conv.senderName,
                                        style = MaterialTheme.typography.labelLarge.copy(
                                            textDirection = TextDirection.Content,
                                        ),
                                        color = MaterialTheme.colorScheme.onSurface,
                                        modifier = Modifier.weight(1f),
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                    )
                                    Text(
                                        text = msg.timestampLabel,
                                        style = MaterialTheme.typography.labelSmall.copy(
                                            textDirection = TextDirection.Ltr,
                                        ),
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    )
                                }
                                Spacer(modifier = Modifier.height(4.dp))
                                Text(
                                    text = msg.body,
                                    style = MaterialTheme.typography.bodyMedium.copy(
                                        textDirection = TextDirection.Content,
                                    ),
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    maxLines = 3,
                                    overflow = TextOverflow.Ellipsis,
                                )
                            }
                            IconButton(onClick = { onUnstarMessage(conv.id, msg.id) }) {
                                Icon(
                                    imageVector = Icons.Rounded.Star,
                                    contentDescription = stringResource(R.string.unstar_action),
                                    tint = MaterialTheme.colorScheme.secondary,
                                )
                            }
                        }
                        HorizontalDivider(
                            color = MaterialTheme.colorScheme.outlineVariant,
                            modifier = Modifier.padding(horizontal = 16.dp),
                        )
                    }
                }
            }
        }
        AnchoredAdaptiveBanner(
            placement = AdPlacement.BANNER_STARRED,
            modifier = Modifier.fillMaxWidth(),
        )
    }
}

@Composable
fun BlockAndSpamScreen(
    blockedConversations: List<Conversation>,
    hideBlockedFromInbox: Boolean,
    blockedCount: Int,
    onToggleHideBlocked: (Boolean) -> Unit,
    onOpenBlockedNumbers: () -> Unit,
    onOpenConversation: (String) -> Unit,
    onUnblockSender: (Conversation) -> Unit,
    onBack: () -> Unit,
    modifier: Modifier = Modifier,
) {
    BackHandler(onBack = onBack)

    Column(
        modifier = modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
            .navigationBarsPadding(),
    ) {
        DrawerSubScreenTopBar(
            title = stringResource(R.string.drawer_block_and_spam),
            onBack = onBack,
            testTag = "block_spam_back_button",
        )
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Surface(
                shape = RoundedCornerShape(16.dp),
                color = MaterialTheme.colorScheme.surfaceContainerLow,
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                modifier = Modifier.fillMaxWidth(),
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(14.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = stringResource(R.string.hide_blocked_toggle_title),
                            style = MaterialTheme.typography.titleSmall,
                            color = MaterialTheme.colorScheme.onSurface,
                        )
                        Text(
                            text = stringResource(R.string.hide_blocked_toggle_subtitle),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                    Switch(
                        checked = hideBlockedFromInbox,
                        onCheckedChange = onToggleHideBlocked,
                    )
                }
            }
            OutlinedButton(
                onClick = onOpenBlockedNumbers,
                modifier = Modifier.fillMaxWidth(),
            ) {
                Icon(
                    imageVector = Icons.Outlined.PhoneDisabled,
                    contentDescription = null,
                    modifier = Modifier.size(18.dp),
                )
                Spacer(modifier = Modifier.width(8.dp))
                Text("${stringResource(R.string.drawer_blocked_numbers)} ($blockedCount)")
            }
        }

        if (blockedConversations.isEmpty()) {
            DrawerEmptyState(
                icon = Icons.Outlined.Block,
                title = stringResource(R.string.block_spam_empty_title),
                subtitle = stringResource(R.string.block_spam_empty_subtitle),
                modifier = Modifier.weight(1f),
            )
        } else {
            LazyColumn(
                modifier = Modifier.weight(1f),
                contentPadding = PaddingValues(vertical = 8.dp),
            ) {
                items(blockedConversations, key = { it.id }) { conv ->
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable { onOpenConversation(conv.id) }
                            .padding(horizontal = 16.dp, vertical = 12.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                    ) {
                        SenderAvatar(conv.avatarInitial, conv.avatarColorIndex, size = 42.dp)
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = conv.senderName,
                                style = MaterialTheme.typography.titleMedium.copy(
                                    textDirection = TextDirection.Content,
                                ),
                                color = MaterialTheme.colorScheme.onSurface,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                            Text(
                                text = conv.preview,
                                style = MaterialTheme.typography.bodySmall.copy(
                                    textDirection = TextDirection.Content,
                                ),
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }
                        TextButton(onClick = { onUnblockSender(conv) }) {
                            Text(stringResource(R.string.unblock_action))
                        }
                    }
                    HorizontalDivider(
                        color = MaterialTheme.colorScheme.outlineVariant,
                        modifier = Modifier.padding(horizontal = 16.dp),
                    )
                }
            }
        }
        Spacer(modifier = Modifier.height(6.dp))
        AnchoredAdaptiveBanner(
            placement = AdPlacement.BANNER_BLOCKED,
            modifier = Modifier.fillMaxWidth(),
        )
    }
}

@Composable
fun BlockedNumbersScreen(
    blockedNumbers: Set<String>,
    onAddBlocked: (String) -> Unit,
    onRemoveBlocked: (String) -> Unit,
    onBack: () -> Unit,
    modifier: Modifier = Modifier,
) {
    BackHandler(onBack = onBack)
    var showAddDialog by remember { mutableStateOf(false) }
    val sorted = remember(blockedNumbers) { blockedNumbers.sorted() }

    var blockedBannerLoaded by remember { mutableStateOf(false) }

    Scaffold(
        modifier = modifier.fillMaxSize(),
        containerColor = MaterialTheme.colorScheme.background,
        bottomBar = {
            AnchoredAdaptiveBanner(
                placement = AdPlacement.BANNER_BLOCKED,
                visible = !showAddDialog,
                onLoadedChange = { blockedBannerLoaded = it },
                modifier = Modifier
                    .fillMaxWidth()
                    .background(MaterialTheme.colorScheme.surface)
                    .then(if (blockedBannerLoaded) Modifier.navigationBarsPadding() else Modifier),
            )
        },
        floatingActionButton = {
            FloatingActionButton(
                onClick = { showAddDialog = true },
                containerColor = MaterialTheme.colorScheme.primary,
                contentColor = Color.White,
                modifier = Modifier
                    .then(if (blockedBannerLoaded) Modifier else Modifier.navigationBarsPadding())
                    .testTag("add_blocked_number_fab"),
            ) {
                Icon(
                    imageVector = Icons.Outlined.Add,
                    contentDescription = stringResource(R.string.add_blocked_number_title),
                )
            }
        },
    ) { innerPadding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(bottom = innerPadding.calculateBottomPadding()),
        ) {
            DrawerSubScreenTopBar(
                title = stringResource(R.string.drawer_blocked_numbers),
                onBack = onBack,
                testTag = "blocked_numbers_back_button",
            )
            if (sorted.isEmpty()) {
                DrawerEmptyState(
                    icon = Icons.Outlined.PhoneDisabled,
                    title = stringResource(R.string.blocked_numbers_empty_title),
                    subtitle = stringResource(R.string.blocked_numbers_empty_subtitle),
                    modifier = Modifier.weight(1f),
                )
            } else {
                LazyColumn(
                    modifier = Modifier.weight(1f),
                    contentPadding = PaddingValues(vertical = 8.dp),
                ) {
                    items(sorted, key = { it }) { number ->
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 20.dp, vertical = 12.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Icon(
                                imageVector = Icons.Outlined.PhoneDisabled,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.size(20.dp),
                            )
                            Spacer(modifier = Modifier.width(14.dp))
                            Text(
                                text = number,
                                style = MaterialTheme.typography.bodyLarge.copy(
                                    textDirection = TextDirection.Ltr,
                                ),
                                color = MaterialTheme.colorScheme.onSurface,
                                modifier = Modifier.weight(1f),
                            )
                            TextButton(onClick = { onRemoveBlocked(number) }) {
                                Text(stringResource(R.string.unblock_action))
                            }
                        }
                        HorizontalDivider(
                            color = MaterialTheme.colorScheme.outlineVariant,
                            modifier = Modifier.padding(horizontal = 20.dp),
                        )
                    }
                }
            }
        }
    }

    if (showAddDialog) {
        var input by remember { mutableStateOf("") }
        AlertDialog(
            onDismissRequest = { showAddDialog = false },
            title = { Text(stringResource(R.string.add_blocked_number_title)) },
            text = {
                OutlinedTextField(
                    value = input,
                    onValueChange = { input = it },
                    label = { Text(stringResource(R.string.blocked_number_input_hint)) },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                )
            },
            confirmButton = {
                Button(
                    onClick = {
                        onAddBlocked(input)
                        showAddDialog = false
                    },
                    enabled = PreferencesStore.normalizeBlockedKey(input).isNotEmpty(),
                ) {
                    Text(stringResource(R.string.block_action))
                }
            },
            dismissButton = {
                TextButton(onClick = { showAddDialog = false }) {
                    Text(stringResource(R.string.cancel_action))
                }
            },
        )
    }
}

@Composable
fun BackupRestoreScreen(
    onBack: () -> Unit,
    onBuildBackupJson: (includeMessageSnapshot: Boolean) -> String,
    onRestoreBackupJson: (String) -> Result<PreferencesStore.BackupImportSummary>,
    onShowMessage: (String) -> Unit,
    modifier: Modifier = Modifier,
) {
    BackHandler(onBack = onBack)
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var includeSmsSnapshot by remember { mutableStateOf(false) }
    var lastStatus by remember { mutableStateOf<String?>(null) }

    val exportSuccessText = stringResource(R.string.backup_export_success)
    val exportFailedText = stringResource(R.string.backup_export_failed)
    val restoreFailedText = stringResource(R.string.backup_restore_failed)

    val createDocumentLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument("application/json"),
    ) { uri ->
        if (uri == null) return@rememberLauncherForActivityResult
        scope.launch {
            val result = withContext(Dispatchers.IO) {
                try {
                    val json = onBuildBackupJson(includeSmsSnapshot)
                    context.contentResolver.openOutputStream(uri)?.use { out ->
                        out.write(json.toByteArray(Charsets.UTF_8))
                    } ?: error("Output stream unavailable")
                    Result.success(Unit)
                } catch (e: Exception) {
                    Result.failure(e)
                }
            }
            val message = if (result.isSuccess) exportSuccessText else exportFailedText
            lastStatus = message
            onShowMessage(message)
        }
    }

    val openDocumentLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument(),
    ) { uri ->
        if (uri == null) return@rememberLauncherForActivityResult
        scope.launch {
            val rawResult = withContext(Dispatchers.IO) {
                try {
                    val content = context.contentResolver.openInputStream(uri)?.use { input ->
                        input.readBytes().toString(Charsets.UTF_8)
                    } ?: error("Input stream unavailable")
                    Result.success(content)
                } catch (e: Exception) {
                    Result.failure(e)
                }
            }
            rawResult.onSuccess { raw ->
                val importResult = onRestoreBackupJson(raw)
                importResult.onSuccess { summary ->
                    val msg = context.getString(
                        R.string.backup_restore_success,
                        summary.archivedCount + summary.starredThreadsCount + summary.starredMessagesCount +
                            summary.blockedCount + summary.overridesCount + summary.scheduledCount,
                    )
                    lastStatus = msg
                    onShowMessage(msg)
                }.onFailure {
                    lastStatus = restoreFailedText
                    onShowMessage(restoreFailedText)
                }
            }.onFailure {
                lastStatus = restoreFailedText
                onShowMessage(restoreFailedText)
            }
        }
    }

    Column(
        modifier = modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
            .navigationBarsPadding(),
    ) {
        DrawerSubScreenTopBar(
            title = stringResource(R.string.drawer_backup_restore),
            onBack = onBack,
            testTag = "backup_restore_back_button",
        )
        Column(
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 16.dp, vertical = 12.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .widthIn(max = 600.dp),
                verticalArrangement = Arrangement.spacedBy(16.dp),
            ) {
                Surface(
                    shape = RoundedCornerShape(18.dp),
                    color = MaterialTheme.colorScheme.surfaceContainerLow,
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                ) {
                    Column(
                        modifier = Modifier.padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                        ) {
                            Icon(
                                imageVector = Icons.Outlined.CloudOff,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                            Text(
                                text = stringResource(R.string.backup_cloud_unavailable_title),
                                style = MaterialTheme.typography.titleMedium,
                                color = MaterialTheme.colorScheme.onSurface,
                            )
                        }
                        Text(
                            text = stringResource(R.string.backup_cloud_unavailable_body),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }

                Surface(
                    shape = RoundedCornerShape(18.dp),
                    color = MaterialTheme.colorScheme.surfaceContainerLow,
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                ) {
                    Column(
                        modifier = Modifier.padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                        ) {
                            Icon(
                                imageVector = Icons.Outlined.Backup,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.primary,
                            )
                            Text(
                                text = stringResource(R.string.backup_privacy_title),
                                style = MaterialTheme.typography.titleMedium,
                                color = MaterialTheme.colorScheme.onSurface,
                            )
                        }
                        Text(
                            text = stringResource(R.string.backup_privacy_body),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }

                Surface(
                    shape = RoundedCornerShape(18.dp),
                    color = MaterialTheme.colorScheme.surfaceContainerLow,
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                ) {
                    Column(
                        modifier = Modifier.padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp),
                    ) {
                        Text(
                            text = stringResource(R.string.backup_export_title),
                            style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.SemiBold),
                            color = MaterialTheme.colorScheme.onSurface,
                        )
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = stringResource(R.string.backup_include_sms_title),
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = MaterialTheme.colorScheme.onSurface,
                                )
                                Text(
                                    text = stringResource(R.string.backup_include_sms_subtitle),
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                            Switch(
                                checked = includeSmsSnapshot,
                                onCheckedChange = { includeSmsSnapshot = it },
                            )
                        }
                        Button(
                            onClick = {
                                val fileName = "messages_backup_${System.currentTimeMillis()}.json"
                                createDocumentLauncher.launch(fileName)
                            },
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("backup_export_button"),
                        ) {
                            Icon(
                                imageVector = Icons.Outlined.Download,
                                contentDescription = null,
                                modifier = Modifier.size(18.dp),
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(stringResource(R.string.backup_choose_export_location))
                        }
                    }
                }

                Surface(
                    shape = RoundedCornerShape(18.dp),
                    color = MaterialTheme.colorScheme.surfaceContainerLow,
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                ) {
                    Column(
                        modifier = Modifier.padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        Text(
                            text = stringResource(R.string.backup_restore_title),
                            style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.SemiBold),
                            color = MaterialTheme.colorScheme.onSurface,
                        )
                        Text(
                            text = stringResource(R.string.backup_restore_note),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                        OutlinedButton(
                            onClick = {
                                openDocumentLauncher.launch(arrayOf("application/json", "text/plain", "*/*"))
                            },
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("backup_restore_button"),
                        ) {
                            Icon(
                                imageVector = Icons.Outlined.Restore,
                                contentDescription = null,
                                modifier = Modifier.size(18.dp),
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(stringResource(R.string.backup_choose_restore_file))
                        }
                    }
                }

                lastStatus?.let { status ->
                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.45f),
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Text(
                            text = status,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onPrimaryContainer,
                            modifier = Modifier.padding(12.dp),
                        )
                    }
                }
            }
        }
    }
}
