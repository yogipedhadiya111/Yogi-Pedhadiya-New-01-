package com.example.ui.screens

import androidx.activity.compose.BackHandler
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
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.material.icons.Icons
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.combinedClickable
import androidx.compose.material.icons.automirrored.outlined.Label
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.Send
import androidx.compose.material.icons.outlined.Archive
import androidx.compose.material.icons.outlined.Block
import androidx.compose.material.icons.outlined.ContentCopy
import androidx.compose.material.icons.outlined.DeleteOutline
import androidx.compose.material.icons.outlined.ErrorOutline
import androidx.compose.material.icons.outlined.Schedule
import androidx.compose.material.icons.outlined.StarOutline
import androidx.compose.material.icons.outlined.Timer
import androidx.compose.material.icons.outlined.Unarchive
import androidx.compose.material.icons.rounded.MoreVert
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Star
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import kotlinx.coroutines.delay
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextDirection
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.foundation.text.ClickableText
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.Shield
import androidx.compose.material.icons.rounded.SportsEsports
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextDecoration
import android.content.Intent
import android.net.Uri
import android.text.format.DateFormat
import java.util.Calendar
import java.util.Date
import java.util.regex.Pattern
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.sp
import com.example.R
import com.example.ads.AdPlacement
import com.example.ads.NativeAdCard
import com.example.ads.NativeAdStyle
import com.example.model.ChatMessage
import com.example.model.Conversation
import com.example.model.DeliveryState
import com.example.model.MessageCategory
import com.example.ui.components.ChangeCategoryDialog
import com.example.ui.components.SenderAvatar
import com.example.ui.theme.LocalMessagesExtraColors
import com.example.ui.theme.MessaFlowBlue
import com.example.ui.theme.MessaFlowIndigo

@Composable
fun ConversationScreen(
    conversation: Conversation,
    isBlocked: Boolean,
    delayedSendSeconds: Int = 0,
    onBack: () -> Unit,
    onSendMessage: (String) -> Unit,
    onScheduleMessage: (recipient: String, body: String, timeMs: Long) -> Boolean = { _, _, _ -> false },
    onRetryMessage: (String) -> Unit,
    onCopyOtp: (String) -> Unit,
    onChangeCategory: (MessageCategory?) -> Unit,
    onToggleArchive: () -> Unit,
    onToggleStar: () -> Unit,
    onToggleBlock: () -> Unit,
    onToggleMessageStar: (String, Boolean) -> Unit,
    onDeleteConversation: () -> Unit,
    onOpenAiChat: () -> Unit = {},
    onShowMessage: (String) -> Unit = {},
    modifier: Modifier = Modifier,
) {
    BackHandler(onBack = onBack)

    val context = LocalContext.current
    var draftText by rememberSaveable { mutableStateOf("") }
    var showOverflow by remember { mutableStateOf(false) }
    var showDeleteConfirm by remember { mutableStateOf(false) }
    var showBlockConfirm by remember { mutableStateOf(false) }
    var showCategoryDialog by remember { mutableStateOf(false) }
    var showScheduleDialog by remember { mutableStateOf(false) }
    var showShortCodeInfoDialog by remember { mutableStateOf(false) }
    var showPlayGamesInfoDialog by remember { mutableStateOf(false) }
    var playGamesDismissed by rememberSaveable(conversation.id) { mutableStateOf(false) }
    var overrideShortCodeReply by rememberSaveable(conversation.id) { mutableStateOf(false) }
    var queuedMessageText by remember { mutableStateOf<String?>(null) }
    var remainingDelaySec by remember { mutableIntStateOf(0) }
    val listState = rememberLazyListState()
    val cancelledNotice = stringResource(R.string.delayed_send_cancelled)
    val scheduledSavedNotice = stringResource(R.string.schedule_saved_notice)
    val isShortCodeSender = remember(conversation.senderName, conversation.phoneNumber) {
        isNonReplyableShortCode(conversation.phoneNumber ?: conversation.senderName)
    }

    LaunchedEffect(queuedMessageText) {
        val pending = queuedMessageText ?: return@LaunchedEffect
        var secondsLeft = delayedSendSeconds.coerceAtLeast(1)
        remainingDelaySec = secondsLeft
        while (secondsLeft > 0) {
            delay(1000L)
            secondsLeft--
            remainingDelaySec = secondsLeft
        }
        queuedMessageText = null
        onSendMessage(pending)
    }

    LaunchedEffect(conversation.messages.size) {
        if (conversation.messages.isNotEmpty()) {
            listState.animateScrollToItem(conversation.messages.lastIndex)
        }
    }

    Column(
        modifier = modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
            .statusBarsPadding()
            .imePadding(),
    ) {
        // Top bar
        Surface(
            color = MaterialTheme.colorScheme.surface,
            tonalElevation = 1.dp,
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 4.dp, vertical = 8.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                IconButton(
                    onClick = onBack,
                    modifier = Modifier.testTag("conversation_back_button"),
                ) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
                        contentDescription = stringResource(R.string.back_content_description),
                        tint = MaterialTheme.colorScheme.onSurface,
                    )
                }

                SenderAvatar(
                    initial = conversation.avatarInitial,
                    colorIndex = conversation.avatarColorIndex,
                    size = 38.dp,
                )

                Spacer(modifier = Modifier.width(12.dp))

                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = conversation.senderName,
                        style = MaterialTheme.typography.titleMedium.copy(
                            textDirection = TextDirection.Content,
                        ),
                        color = MaterialTheme.colorScheme.onSurface,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                    if (!conversation.phoneNumber.isNullOrBlank() &&
                        conversation.phoneNumber != conversation.senderName
                    ) {
                        Text(
                            text = conversation.phoneNumber,
                            style = MaterialTheme.typography.bodySmall.copy(
                                textDirection = TextDirection.Ltr,
                            ),
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                }

                IconButton(
                    onClick = onOpenAiChat,
                    modifier = Modifier.testTag("conversation_ai_button"),
                ) {
                    Surface(
                        shape = CircleShape,
                        color = Color.Transparent,
                        border = BorderStroke(1.5.dp, MaterialTheme.colorScheme.onSurface),
                        modifier = Modifier.size(32.dp),
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Text(
                                text = "Ai",
                                style = MaterialTheme.typography.labelLarge.copy(
                                    fontWeight = FontWeight.Bold,
                                    fontSize = 13.sp,
                                ),
                                color = MaterialTheme.colorScheme.onSurface,
                            )
                        }
                    }
                }

                Box {
                    IconButton(
                        onClick = { showOverflow = true },
                        modifier = Modifier.testTag("conversation_overflow_button"),
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.MoreVert,
                            contentDescription = stringResource(R.string.more_options_content_description),
                            tint = MaterialTheme.colorScheme.onSurface,
                        )
                    }
                    DropdownMenu(
                        expanded = showOverflow,
                        onDismissRequest = { showOverflow = false },
                    ) {
                        DropdownMenuItem(
                            text = {
                                Text(
                                    stringResource(
                                        if (conversation.isStarred) R.string.unstar_action else R.string.star_action
                                    )
                                )
                            },
                            leadingIcon = {
                                Icon(
                                    imageVector = if (conversation.isStarred) Icons.Rounded.Star else Icons.Outlined.StarOutline,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.onSurface,
                                )
                            },
                            onClick = {
                                showOverflow = false
                                onToggleStar()
                            },
                        )
                        DropdownMenuItem(
                            text = {
                                Text(
                                    stringResource(
                                        if (conversation.isArchived) R.string.unarchive_action else R.string.archive_action
                                    )
                                )
                            },
                            leadingIcon = {
                                Icon(
                                    imageVector = if (conversation.isArchived) Icons.Outlined.Unarchive else Icons.Outlined.Archive,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.onSurface,
                                )
                            },
                            onClick = {
                                showOverflow = false
                                onToggleArchive()
                            },
                        )
                        if (!conversation.phoneNumber.isNullOrBlank()) {
                            DropdownMenuItem(
                                text = {
                                    Text(
                                        stringResource(
                                            if (isBlocked) R.string.unblock_action else R.string.block_action
                                        )
                                    )
                                },
                                leadingIcon = {
                                    Icon(
                                        imageVector = Icons.Outlined.Block,
                                        contentDescription = null,
                                        tint = MaterialTheme.colorScheme.onSurface,
                                    )
                                },
                                onClick = {
                                    showOverflow = false
                                    if (isBlocked) {
                                        onToggleBlock()
                                    } else {
                                        showBlockConfirm = true
                                    }
                                },
                            )
                        }
                        DropdownMenuItem(
                            text = { Text(stringResource(R.string.change_category_action)) },
                            leadingIcon = {
                                Icon(
                                    imageVector = Icons.AutoMirrored.Outlined.Label,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.onSurface,
                                )
                            },
                            onClick = {
                                showOverflow = false
                                showCategoryDialog = true
                            },
                            modifier = Modifier.testTag("detail_change_category_menu"),
                        )
                        DropdownMenuItem(
                            text = { Text(stringResource(R.string.delete_action)) },
                            leadingIcon = {
                                Icon(
                                    imageVector = Icons.Outlined.DeleteOutline,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.error,
                                )
                            },
                            onClick = {
                                showOverflow = false
                                showDeleteConfirm = true
                            },
                        )
                    }
                }
            }
        }

        // Category-specific honest notices
        if (conversation.category == MessageCategory.TRANSACTIONS) {
            Surface(
                color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.4f),
                modifier = Modifier.fillMaxWidth(),
            ) {
                Text(
                    text = stringResource(R.string.transaction_notice),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onPrimaryContainer,
                    modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp),
                )
            }
        } else if (conversation.category == MessageCategory.OTPS && !conversation.otpCode.isNullOrBlank()) {
            Surface(
                color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.4f),
                modifier = Modifier.fillMaxWidth(),
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                    Text(
                        text = stringResource(R.string.otp_privacy_notice),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onPrimaryContainer,
                        modifier = Modifier.weight(1f),
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    TextButton(
                        onClick = { onCopyOtp(conversation.otpCode) },
                        modifier = Modifier.testTag("detail_copy_otp_button"),
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.ContentCopy,
                            contentDescription = null,
                            modifier = Modifier.size(16.dp),
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(stringResource(R.string.copy_otp))
                    }
                }
            }
        }

        // Dismissible Play Games promotional banner matching Screenshot 3
        if (!playGamesDismissed) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(top = 10.dp, bottom = 6.dp),
                contentAlignment = Alignment.Center,
            ) {
                Box(contentAlignment = Alignment.TopEnd) {
                    Surface(
                        shape = RoundedCornerShape(24.dp),
                        color = MessaFlowBlue,
                        shadowElevation = 2.dp,
                        modifier = Modifier
                            .padding(top = 8.dp, end = 8.dp)
                            .clickable { showPlayGamesInfoDialog = true }
                            .testTag("chat_play_games_banner"),
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 16.dp, vertical = 9.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.SportsEsports,
                                contentDescription = null,
                                tint = Color.White,
                                modifier = Modifier.size(20.dp),
                            )
                            Text(
                                text = stringResource(R.string.chat_play_games),
                                style = MaterialTheme.typography.titleSmall.copy(
                                    fontWeight = FontWeight.Bold,
                                ),
                                color = Color.White,
                            )
                        }
                    }
                    Surface(
                        shape = CircleShape,
                        color = MessaFlowBlue,
                        border = BorderStroke(1.5.dp, MaterialTheme.colorScheme.background),
                        modifier = Modifier
                            .size(22.dp)
                            .clickable { playGamesDismissed = true }
                            .testTag("chat_play_games_dismiss"),
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Icon(
                                imageVector = Icons.Rounded.Close,
                                contentDescription = stringResource(R.string.close_action),
                                tint = Color.White,
                                modifier = Modifier.size(13.dp),
                            )
                        }
                    }
                }
            }
        }

        // Messages list with centered date separators
        LazyColumn(
            state = listState,
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth()
                .widthIn(max = 720.dp)
                .align(Alignment.CenterHorizontally)
                .testTag("conversation_messages_list"),
            contentPadding = PaddingValues(horizontal = 14.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            val messageItems = conversation.messages
            messageItems.forEachIndexed { index, msg ->
                val showDateHeader = index == 0 ||
                    !isSameCalendarDay(messageItems[index - 1].timestampMs, msg.timestampMs)
                if (showDateHeader) {
                    item(key = "date_${msg.id}") {
                        DateSeparatorLabel(timestampMs = msg.timestampMs)
                    }
                }
                item(key = msg.id) {
                    MessageBubble(
                        message = msg,
                        onRetry = { onRetryMessage(msg.id) },
                        onToggleStar = { onToggleMessageStar(msg.id, !msg.isStarred) },
                        onLinkClick = { target ->
                            try {
                                val intent = if (target.startsWith("tel:")) {
                                    Intent(Intent.ACTION_DIAL, Uri.parse(target))
                                } else {
                                    Intent(Intent.ACTION_VIEW, Uri.parse(target))
                                }
                                context.startActivity(intent)
                            } catch (_: Exception) {
                                onShowMessage(context.getString(R.string.link_open_unavailable))
                            }
                        },
                    )
                }
            }
        }

        // Compact Native Ad below conversation content, separated from messaging controls
        NativeAdCard(
            placement = AdPlacement.NATIVE_HOME_TOP,
            style = NativeAdStyle.COMPACT,
            cacheKey = "chat_compact_native",
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp, vertical = 6.dp),
        )

        // Accurate verified privacy/security notice card matching Screenshot 3
        Surface(
            color = MaterialTheme.colorScheme.surfaceContainerLow,
            shape = RoundedCornerShape(14.dp),
            border = BorderStroke(0.8.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.7f)),
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp, vertical = 6.dp)
                .testTag("chat_security_card"),
        ) {
            Row(
                modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Icon(
                        imageVector = Icons.Rounded.Shield,
                        contentDescription = null,
                        tint = MessaFlowBlue.copy(alpha = 0.22f),
                        modifier = Modifier.size(34.dp),
                    )
                    Icon(
                        imageVector = Icons.Rounded.Lock,
                        contentDescription = null,
                        tint = MessaFlowIndigo,
                        modifier = Modifier.size(16.dp),
                    )
                }
                Text(
                    text = stringResource(R.string.chat_security_verified_body),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.weight(1f),
                )
            }
        }

        // Delayed sending countdown banner (if user enabled delayed sending in Settings)
        if (queuedMessageText != null) {
            Surface(
                color = MaterialTheme.colorScheme.primaryContainer,
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("delayed_send_banner"),
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Icon(
                        imageVector = Icons.Outlined.Timer,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.onPrimaryContainer,
                        modifier = Modifier.size(18.dp),
                    )
                    Text(
                        text = stringResource(R.string.delayed_send_countdown, remainingDelaySec),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onPrimaryContainer,
                        modifier = Modifier.weight(1f),
                    )
                    TextButton(
                        onClick = {
                            val restored = queuedMessageText
                            queuedMessageText = null
                            if (!restored.isNullOrBlank() && draftText.isBlank()) {
                                draftText = restored
                            }
                            onShowMessage(cancelledNotice)
                        },
                        modifier = Modifier.testTag("cancel_delayed_send_button"),
                    ) {
                        Text(stringResource(R.string.cancel_action))
                    }
                }
            }
        }

        // Short-code reply restriction bar when applicable, or standard SMS compose bar
        if (isShortCodeSender && !overrideShortCodeReply) {
            Surface(
                color = MaterialTheme.colorScheme.surface,
                modifier = Modifier
                    .fillMaxWidth()
                    .navigationBarsPadding()
                    .testTag("short_code_restriction_bar"),
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                    Text(
                        text = stringResource(R.string.short_code_cant_reply),
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.weight(1f),
                    )
                    TextButton(
                        onClick = { showShortCodeInfoDialog = true },
                        modifier = Modifier.testTag("short_code_learn_more_button"),
                    ) {
                        Text(
                            text = stringResource(R.string.learn_more_action),
                            style = MaterialTheme.typography.labelLarge.copy(
                                fontWeight = FontWeight.SemiBold,
                            ),
                            color = MaterialTheme.colorScheme.onSurface,
                        )
                    }
                }
            }
        } else {
        // Compose bar (attach intentionally omitted because MMS attachment sending is not implemented)
        Surface(
            color = MaterialTheme.colorScheme.surface,
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
            modifier = Modifier
                .fillMaxWidth()
                .navigationBarsPadding(),
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .widthIn(max = 720.dp)
                    .padding(horizontal = 8.dp, vertical = 10.dp),
                verticalAlignment = Alignment.Bottom,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                IconButton(
                    onClick = { showScheduleDialog = true },
                    modifier = Modifier
                        .size(48.dp)
                        .testTag("compose_schedule_button"),
                ) {
                    Icon(
                        imageVector = Icons.Outlined.Schedule,
                        contentDescription = stringResource(R.string.schedule_from_conversation_cd),
                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.size(22.dp),
                    )
                }

                Surface(
                    modifier = Modifier.weight(1f),
                    shape = RoundedCornerShape(24.dp),
                    color = MaterialTheme.colorScheme.surfaceContainer,
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                ) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 16.dp, vertical = 13.dp),
                        contentAlignment = Alignment.CenterStart,
                    ) {
                        if (draftText.isEmpty()) {
                            Text(
                                text = stringResource(R.string.message_input_hint),
                                style = MaterialTheme.typography.bodyLarge,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                        BasicTextField(
                            value = draftText,
                            onValueChange = { draftText = it },
                            maxLines = 4,
                            textStyle = MaterialTheme.typography.bodyLarge.copy(
                                color = MaterialTheme.colorScheme.onSurface,
                                textDirection = TextDirection.Content,
                            ),
                            cursorBrush = SolidColor(MaterialTheme.colorScheme.primary),
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("message_compose_input"),
                        )
                    }
                }

                val canSend = draftText.isNotBlank() && queuedMessageText == null
                IconButton(
                    onClick = {
                        val toSend = draftText
                        draftText = ""
                        if (delayedSendSeconds > 0) {
                            queuedMessageText = toSend
                        } else {
                            onSendMessage(toSend)
                        }
                    },
                    enabled = canSend,
                    modifier = Modifier
                        .size(48.dp)
                        .clip(CircleShape)
                        .background(
                            if (canSend) MaterialTheme.colorScheme.primary
                            else MaterialTheme.colorScheme.surfaceContainerHigh
                        )
                        .testTag("message_send_button"),
                ) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Rounded.Send,
                        contentDescription = stringResource(R.string.send_content_description),
                        tint = if (canSend) Color.White
                        else MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.size(20.dp),
                    )
                }
            }
        }
        }
    }

    if (showDeleteConfirm) {
        AlertDialog(
            onDismissRequest = { showDeleteConfirm = false },
            title = { Text(stringResource(R.string.delete_conversation_title)) },
            text = { Text(stringResource(R.string.delete_conversation_body)) },
            confirmButton = {
                Button(
                    onClick = {
                        showDeleteConfirm = false
                        onDeleteConversation()
                    },
                    colors = ButtonDefaults.buttonColors(
                        containerColor = MaterialTheme.colorScheme.error,
                    ),
                    modifier = Modifier.testTag("detail_confirm_delete_button"),
                ) {
                    Text(stringResource(R.string.delete_action))
                }
            },
            dismissButton = {
                TextButton(onClick = { showDeleteConfirm = false }) {
                    Text(stringResource(R.string.cancel_action))
                }
            },
        )
    }

    if (showBlockConfirm) {
        AlertDialog(
            onDismissRequest = { showBlockConfirm = false },
            title = { Text(stringResource(R.string.block_confirm_title, conversation.senderName)) },
            text = { Text(stringResource(R.string.block_confirm_body)) },
            confirmButton = {
                Button(
                    onClick = {
                        showBlockConfirm = false
                        onToggleBlock()
                    },
                    colors = ButtonDefaults.buttonColors(
                        containerColor = MaterialTheme.colorScheme.error,
                    ),
                    modifier = Modifier.testTag("detail_confirm_block_button"),
                ) {
                    Text(stringResource(R.string.block_action))
                }
            },
            dismissButton = {
                TextButton(onClick = { showBlockConfirm = false }) {
                    Text(stringResource(R.string.cancel_action))
                }
            },
        )
    }

    if (showScheduleDialog) {
        CreateScheduledSmsDialog(
            initialRecipient = conversation.phoneNumber ?: conversation.senderName,
            initialBody = draftText,
            onDismiss = { showScheduleDialog = false },
            onSave = { recipient, body, timeMs ->
                if (onScheduleMessage(recipient, body, timeMs)) {
                    showScheduleDialog = false
                    draftText = ""
                    onShowMessage(scheduledSavedNotice)
                }
            },
            onShowMessage = onShowMessage,
        )
    }

    if (showCategoryDialog) {
        ChangeCategoryDialog(
            currentCategory = conversation.category,
            autoCategory = conversation.autoCategory,
            isManualCategory = conversation.isManualCategory,
            onSelectCategory = { newCategory ->
                showCategoryDialog = false
                onChangeCategory(newCategory)
            },
            onDismiss = { showCategoryDialog = false },
        )
    }

    if (showShortCodeInfoDialog) {
        AlertDialog(
            onDismissRequest = { showShortCodeInfoDialog = false },
            title = { Text(stringResource(R.string.short_code_cant_reply)) },
            text = { Text(stringResource(R.string.short_code_info_body)) },
            confirmButton = {
                TextButton(onClick = { showShortCodeInfoDialog = false }) {
                    Text(stringResource(R.string.close_action))
                }
            },
            dismissButton = {
                TextButton(
                    onClick = {
                        showShortCodeInfoDialog = false
                        overrideShortCodeReply = true
                    }
                ) {
                    Text(stringResource(R.string.reply_anyway_action))
                }
            },
        )
    }

    if (showPlayGamesInfoDialog) {
        AlertDialog(
            onDismissRequest = { showPlayGamesInfoDialog = false },
            title = { Text(stringResource(R.string.chat_play_games)) },
            text = { Text(stringResource(R.string.promo_destination_unconfigured)) },
            confirmButton = {
                TextButton(onClick = { showPlayGamesInfoDialog = false }) {
                    Text(stringResource(R.string.close_action))
                }
            },
        )
    }
}

@Suppress("DEPRECATION")
@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun MessageBubble(
    message: ChatMessage,
    onRetry: () -> Unit,
    onToggleStar: () -> Unit,
    onLinkClick: (String) -> Unit,
) {
    val extraColors = LocalMessagesExtraColors.current
    val isOutgoing = message.isOutgoing
    val bubbleColor = if (isOutgoing) extraColors.sentBubble else extraColors.receivedBubble
    val textColor = if (isOutgoing) extraColors.onSentBubble else extraColors.onReceivedBubble
    val linkColor = if (isOutgoing) Color(0xFFDBEAFE) else MessaFlowBlue
    val annotatedBody = remember(message.body, linkColor) {
        buildLinkifiedSmsText(message.body, linkColor)
    }
    var showMenu by remember { mutableStateOf(false) }

    Column(
        modifier = Modifier.fillMaxWidth(),
        horizontalAlignment = if (isOutgoing) Alignment.End else Alignment.Start,
    ) {
        Box {
            Surface(
                shape = RoundedCornerShape(
                    topStart = 16.dp,
                    topEnd = 16.dp,
                    bottomStart = if (isOutgoing) 16.dp else 4.dp,
                    bottomEnd = if (isOutgoing) 4.dp else 16.dp,
                ),
                color = bubbleColor,
                modifier = Modifier
                    .widthIn(max = 312.dp)
                    .combinedClickable(
                        onClick = {},
                        onLongClick = { showMenu = true },
                    ),
            ) {
                ClickableText(
                    text = annotatedBody,
                    style = MaterialTheme.typography.bodyLarge.copy(
                        color = textColor,
                        textDirection = TextDirection.Content,
                    ),
                    modifier = Modifier.padding(horizontal = 14.dp, vertical = 11.dp),
                    onClick = { offset ->
                        val urlMatch = annotatedBody.getStringAnnotations("URL", offset, offset).firstOrNull()
                        val telMatch = annotatedBody.getStringAnnotations("TEL", offset, offset).firstOrNull()
                        when {
                            urlMatch != null -> onLinkClick(urlMatch.item)
                            telMatch != null -> onLinkClick("tel:${telMatch.item}")
                        }
                    },
                )
            }
            DropdownMenu(
                expanded = showMenu,
                onDismissRequest = { showMenu = false },
            ) {
                DropdownMenuItem(
                    text = {
                        Text(
                            stringResource(
                                if (message.isStarred) R.string.unstar_action else R.string.star_action
                            )
                        )
                    },
                    leadingIcon = {
                        Icon(
                            imageVector = if (message.isStarred) Icons.Rounded.Star else Icons.Outlined.StarOutline,
                            contentDescription = null,
                        )
                    },
                    onClick = {
                        showMenu = false
                        onToggleStar()
                    },
                )
            }
        }

        Spacer(modifier = Modifier.height(3.dp))

        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp),
            modifier = Modifier.padding(horizontal = 4.dp),
        ) {
            if (message.isStarred) {
                Icon(
                    imageVector = Icons.Rounded.Star,
                    contentDescription = stringResource(R.string.drawer_starred),
                    tint = MaterialTheme.colorScheme.secondary,
                    modifier = Modifier.size(12.dp),
                )
            }
            Text(
                text = message.timestampLabel,
                style = MaterialTheme.typography.labelSmall.copy(
                    textDirection = TextDirection.Ltr,
                ),
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )

            when (message.deliveryState) {
                DeliveryState.SENDING -> {
                    CircularProgressIndicator(
                        modifier = Modifier.size(11.dp),
                        strokeWidth = 1.6.dp,
                        color = MaterialTheme.colorScheme.secondary,
                    )
                    Text(
                        text = stringResource(R.string.sending_label),
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.secondary,
                    )
                }

                DeliveryState.FAILED -> {
                    Icon(
                        imageVector = Icons.Outlined.ErrorOutline,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.error,
                        modifier = Modifier.size(14.dp),
                    )
                    Text(
                        text = stringResource(R.string.failed_label),
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.error,
                    )
                    TextButton(
                        onClick = onRetry,
                        contentPadding = PaddingValues(horizontal = 8.dp, vertical = 2.dp),
                        modifier = Modifier.testTag("retry_message_${message.id}"),
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Refresh,
                            contentDescription = null,
                            modifier = Modifier.size(14.dp),
                        )
                        Spacer(modifier = Modifier.width(3.dp))
                        Text(
                            text = stringResource(R.string.retry_action),
                            style = MaterialTheme.typography.labelSmall,
                        )
                    }
                }

                DeliveryState.SENT_SMS_SUBMITTED -> {
                    Text(
                        text = "· ${stringResource(R.string.sent_sms_label)}",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }

                DeliveryState.RECEIVED -> Unit
            }
        }
    }
}

@Composable
private fun DateSeparatorLabel(timestampMs: Long) {
    val label = remember(timestampMs) {
        if (timestampMs <= 0L) {
            ""
        } else {
            val today = Calendar.getInstance()
            val target = Calendar.getInstance().apply { timeInMillis = timestampMs }
            if (today.get(Calendar.YEAR) == target.get(Calendar.YEAR) &&
                today.get(Calendar.DAY_OF_YEAR) == target.get(Calendar.DAY_OF_YEAR)
            ) {
                "Today"
            } else {
                DateFormat.format("MMM d, h:mm a", Date(timestampMs)).toString()
            }
        }
    }
    if (label.isNotEmpty()) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelMedium.copy(
                fontWeight = FontWeight.Medium,
            ),
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            textAlign = TextAlign.Center,
            modifier = Modifier
                .fillMaxWidth()
                .padding(vertical = 8.dp),
        )
    }
}

private fun isSameCalendarDay(ts1: Long, ts2: Long): Boolean {
    if (ts1 <= 0L || ts2 <= 0L) return false
    val c1 = Calendar.getInstance().apply { timeInMillis = ts1 }
    val c2 = Calendar.getInstance().apply { timeInMillis = ts2 }
    return c1.get(Calendar.YEAR) == c2.get(Calendar.YEAR) &&
        c1.get(Calendar.DAY_OF_YEAR) == c2.get(Calendar.DAY_OF_YEAR)
}

internal fun isNonReplyableShortCode(address: String?): Boolean {
    if (address.isNullOrBlank()) return false
    val trimmed = address.trim()
    // Alphanumeric sender IDs (e.g. JX-620014-P, AX-KOTAKB-S) cannot receive SMS replies.
    if (trimmed.any { it.isLetter() }) return true
    return false
}

private val URL_PATTERN: Pattern = Pattern.compile(
    "(https?://[\\w\\-._~:/?#\\[\\]@!$&'()*+,;=%]+|www\\.[\\w\\-._~:/?#\\[\\]@!$&'()*+,;=%]+)",
    Pattern.CASE_INSENSITIVE,
)

private val PHONE_PATTERN: Pattern = Pattern.compile(
    "(?:\\+?\\d[\\d\\-\\s]{6,14}\\d)",
)

private fun buildLinkifiedSmsText(text: String, linkColor: Color): AnnotatedString {
    return buildAnnotatedString {
        append(text)
        val urlRanges = mutableListOf<IntRange>()
        val urlMatcher = URL_PATTERN.matcher(text)
        while (urlMatcher.find()) {
            val start = urlMatcher.start()
            val end = urlMatcher.end()
            urlRanges.add(start until end)
            val raw = urlMatcher.group().orEmpty()
            val normalizedUrl = if (raw.startsWith("http", ignoreCase = true)) raw else "https://$raw"
            addStyle(
                SpanStyle(color = linkColor, textDecoration = TextDecoration.Underline),
                start,
                end,
            )
            addStringAnnotation(tag = "URL", annotation = normalizedUrl, start = start, end = end)
        }
        val phoneMatcher = PHONE_PATTERN.matcher(text)
        while (phoneMatcher.find()) {
            val start = phoneMatcher.start()
            val end = phoneMatcher.end()
            val overlapsUrl = urlRanges.any { range -> start <= range.last && end > range.first }
            if (overlapsUrl) continue
            val digits = phoneMatcher.group().orEmpty().filter { it.isDigit() || it == '+' }
            if (digits.count { it.isDigit() } in 7..15) {
                addStyle(
                    SpanStyle(color = linkColor, textDecoration = TextDecoration.Underline),
                    start,
                    end,
                )
                addStringAnnotation(tag = "TEL", annotation = digits, start = start, end = end)
            }
        }
    }
}
