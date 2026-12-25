package com.example.ui.screens

import android.content.Intent
import android.graphics.Bitmap
import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.isImeVisible
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.Send
import androidx.compose.material.icons.outlined.AddPhotoAlternate
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.ContentPaste
import androidx.compose.material.icons.outlined.DeleteSweep
import androidx.compose.material.icons.outlined.ErrorOutline
import androidx.compose.material.icons.outlined.Image
import androidx.compose.material.icons.outlined.WarningAmber
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Shield
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.model.AiChatMessage
import com.example.model.AiEngineMode
import com.example.ui.theme.LocalMessagesExtraColors
import com.example.ui.theme.StatusSuccess
import com.example.ui.theme.StatusWarning
import com.example.util.loadScaledBitmapFromUri
import com.example.viewmodel.AiChatUiState
import com.example.viewmodel.AiSendState

private val SENSITIVE_OTP_PATTERN = Regex("\\b\\d{4,8}\\b")

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun AiChatScreen(
    uiState: AiChatUiState,
    cloudGeminiEnabled: Boolean,
    hasAcknowledgedPrivacy: Boolean,
    onAcknowledgePrivacy: () -> Unit,
    onEnableCloudGemini: () -> Unit,
    onDisableCloudGemini: () -> Unit,
    onRecheckOnDeviceAi: () -> Unit,
    onDownloadOnDeviceAi: () -> Unit,
    onSelectPhoto: (Uri?) -> Unit,
    onClearPhoto: () -> Unit,
    onCopySmartText: (String) -> Unit,
    onSendPrompt: (String) -> Unit,
    onClearChat: () -> Unit,
    isExpanded: Boolean = false,
    bottomOverlayPadding: Dp = 0.dp,
    onShareSmartText: ((String) -> Unit)? = null,
    modifier: Modifier = Modifier,
) {
    val context = LocalContext.current
    @Suppress("DEPRECATION")
    val clipboard = LocalClipboardManager.current

    var inputText by rememberSaveable { mutableStateOf("") }
    var pendingConsentText by remember { mutableStateOf<String?>(null) }
    var showSensitiveWarning by remember { mutableStateOf<String?>(null) }
    var showCloudOptInDialog by remember { mutableStateOf(false) }
    var previewBitmap by remember { mutableStateOf<Bitmap?>(null) }

    val imeVisible = WindowInsets.isImeVisible
    val navBarBottom = WindowInsets.navigationBars.asPaddingValues().calculateBottomPadding()
    val safeBottomPadding = when {
        imeVisible -> 16.dp
        isExpanded -> navBarBottom + 24.dp
        bottomOverlayPadding > 0.dp -> bottomOverlayPadding + 16.dp
        else -> navBarBottom + 116.dp
    }

    val listState = rememberLazyListState()
    val isSending = uiState.sendState is AiSendState.Loading
    val cloudLimitReached = uiState.activeEngine == AiEngineMode.OPTIONAL_CLOUD_GEMINI &&
        uiState.cloudPromptsUsed >= uiState.maxCloudPrompts

    val shareChooserTitle = stringResource(R.string.ai_share_chooser_title)
    val defaultShareAction: (String) -> Unit = remember(context, shareChooserTitle) {
        { text ->
            val sendIntent = Intent(Intent.ACTION_SEND).apply {
                type = "text/plain"
                putExtra(Intent.EXTRA_TEXT, text)
            }
            val chooser = Intent.createChooser(sendIntent, shareChooserTitle)
            runCatching { context.startActivity(chooser) }
        }
    }

    val photoPickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia(),
    ) { uri ->
        if (uri != null) onSelectPhoto(uri)
    }

    LaunchedEffect(uiState.selectedPhotoUri) {
        val uri = uiState.selectedPhotoUri
        previewBitmap = if (uri != null) {
            loadScaledBitmapFromUri(context, uri, maxDimensionPx = 220)
        } else {
            null
        }
    }

    val looksLikeOtpOrCode = remember(inputText) {
        val lower = inputText.lowercase()
        (lower.contains("otp") || lower.contains("code") || lower.contains("pin") ||
            lower.contains("account") || lower.contains("cvv")) &&
            SENSITIVE_OTP_PATTERN.containsMatchIn(inputText)
    }

    LaunchedEffect(uiState.messages.size, uiState.messages.lastOrNull()?.text?.length) {
        if (uiState.messages.isNotEmpty()) {
            listState.animateScrollToItem(uiState.messages.lastIndex)
        }
    }

    fun triggerSend(text: String) {
        val trimmed = text.trim()
        val hasPhoto = uiState.selectedPhotoUri != null
        if ((trimmed.isEmpty() && !hasPhoto) || isSending || cloudLimitReached) return

        // On-device Gemini Nano stays strictly local — no cloud consent dialog needed.
        if (uiState.activeEngine == AiEngineMode.OPTIONAL_CLOUD_GEMINI && !hasAcknowledgedPrivacy) {
            pendingConsentText = trimmed
            return
        }

        val lower = trimmed.lowercase()
        val sensitive = (lower.contains("otp") || lower.contains("pin") || lower.contains("cvv")) &&
            SENSITIVE_OTP_PATTERN.containsMatchIn(trimmed)
        if (sensitive && uiState.activeEngine == AiEngineMode.OPTIONAL_CLOUD_GEMINI) {
            showSensitiveWarning = trimmed
            return
        }

        inputText = ""
        onSendPrompt(trimmed)
    }

    Column(
        modifier = modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
            .statusBarsPadding()
            .imePadding(),
    ) {
        // Branded AI Chat Header
        AiChatHeader(
            activeEngine = uiState.activeEngine,
            cloudPromptsUsed = uiState.cloudPromptsUsed,
            maxCloudPrompts = uiState.maxCloudPrompts,
            hasMessages = uiState.messages.isNotEmpty(),
            onDisableCloudGemini = onDisableCloudGemini,
            onClearChat = onClearChat,
            modifier = Modifier
                .fillMaxWidth()
                .widthIn(max = 720.dp)
                .align(Alignment.CenterHorizontally)
                .padding(horizontal = 16.dp, vertical = 12.dp),
        )

        if (uiState.activeEngine == AiEngineMode.SMART_TOOLS) {
            AiSmartToolsSection(
                onDeviceStatus = uiState.onDeviceStatus,
                statusDetail = uiState.onDeviceStatusDetail,
                downloadProgressLabel = uiState.downloadProgressLabel,
                onRecheckOnDeviceAi = onRecheckOnDeviceAi,
                onDownloadOnDeviceAi = onDownloadOnDeviceAi,
                onCopySmartText = onCopySmartText,
                onShareSmartText = onShareSmartText ?: defaultShareAction,
                bottomPadding = safeBottomPadding,
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth(),
            )
        } else {
            // Active AI Chat (On-device Gemini Nano or optional Cloud Gemini test)
            ActiveEngineNoticeBanner(
                activeEngine = uiState.activeEngine,
                cloudPromptsUsed = uiState.cloudPromptsUsed,
                maxCloudPrompts = uiState.maxCloudPrompts,
                modifier = Modifier
                    .fillMaxWidth()
                    .widthIn(max = 720.dp)
                    .align(Alignment.CenterHorizontally)
                    .padding(horizontal = 16.dp),
            )

            if (uiState.messages.isEmpty()) {
                AiChatEmptyPromptState(
                    activeEngine = uiState.activeEngine,
                    supportsImageInput = uiState.supportsImageInput,
                    onPasteClick = {
                        val pasted = clipboard.getText()?.text.orEmpty()
                        if (pasted.isNotBlank()) inputText = pasted
                    },
                    onPickPhotoClick = {
                        photoPickerLauncher.launch(
                            PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                        )
                    },
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxWidth()
                        .widthIn(max = 520.dp)
                        .align(Alignment.CenterHorizontally),
                )
            } else {
                LazyColumn(
                    state = listState,
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxWidth()
                        .widthIn(max = 720.dp)
                        .align(Alignment.CenterHorizontally)
                        .testTag("ai_chat_messages_list"),
                    contentPadding = PaddingValues(horizontal = 16.dp, vertical = 14.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    items(items = uiState.messages, key = { it.id }) { message ->
                        AiMessageBubble(message = message)
                    }
                }
            }

            if (looksLikeOtpOrCode && uiState.activeEngine == AiEngineMode.OPTIONAL_CLOUD_GEMINI) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .widthIn(max = 720.dp)
                        .align(Alignment.CenterHorizontally)
                        .padding(horizontal = 20.dp, vertical = 4.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    Icon(
                        imageVector = Icons.Outlined.WarningAmber,
                        contentDescription = null,
                        tint = StatusWarning,
                        modifier = Modifier.size(16.dp),
                    )
                    Text(
                        text = stringResource(R.string.ai_otp_inline_warning),
                        style = MaterialTheme.typography.bodySmall,
                        color = StatusWarning,
                    )
                }
            }

            if (uiState.selectedPhotoUri != null) {
                AttachedPhotoChip(
                    bitmap = previewBitmap,
                    onRemove = onClearPhoto,
                    modifier = Modifier
                        .fillMaxWidth()
                        .widthIn(max = 720.dp)
                        .align(Alignment.CenterHorizontally)
                        .padding(horizontal = 16.dp, vertical = 4.dp),
                )
            }

            if (cloudLimitReached) {
                Text(
                    text = stringResource(
                        R.string.ai_cloud_limit_reached,
                        uiState.maxCloudPrompts,
                        uiState.maxCloudPrompts,
                    ),
                    style = MaterialTheme.typography.bodySmall,
                    color = StatusWarning,
                    modifier = Modifier
                        .widthIn(max = 720.dp)
                        .align(Alignment.CenterHorizontally)
                        .padding(horizontal = 20.dp, vertical = 4.dp),
                )
            }

            AiComposerBar(
                inputText = inputText,
                onInputChange = { inputText = it },
                supportsImageInput = uiState.supportsImageInput,
                hasSelectedPhoto = uiState.selectedPhotoUri != null,
                isSending = isSending,
                cloudLimitReached = cloudLimitReached,
                onPickPhoto = {
                    photoPickerLauncher.launch(
                        PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                    )
                },
                onSend = { triggerSend(inputText) },
                modifier = Modifier
                    .fillMaxWidth()
                    .widthIn(max = 720.dp)
                    .align(Alignment.CenterHorizontally)
                    .padding(horizontal = 16.dp)
                    .padding(top = 6.dp, bottom = safeBottomPadding),
            )
        }
    }

    if (showCloudOptInDialog) {
        CloudGeminiOptInDialog(
            maxPrompts = uiState.maxCloudPrompts,
            onConfirm = {
                showCloudOptInDialog = false
                onAcknowledgePrivacy()
                onEnableCloudGemini()
            },
            onDismiss = { showCloudOptInDialog = false },
        )
    }

    pendingConsentText?.let { pending ->
        AlertDialog(
            onDismissRequest = { pendingConsentText = null },
            icon = {
                Icon(
                    imageVector = Icons.Rounded.Shield,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.primary,
                )
            },
            title = { Text(stringResource(R.string.ai_consent_title)) },
            text = {
                Text(
                    text = stringResource(R.string.ai_consent_message),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            },
            confirmButton = {
                Button(
                    onClick = {
                        onAcknowledgePrivacy()
                        pendingConsentText = null
                        inputText = ""
                        onSendPrompt(pending)
                    },
                    modifier = Modifier.testTag("ai_consent_confirm_button"),
                ) {
                    Text(stringResource(R.string.ai_consent_confirm))
                }
            },
            dismissButton = {
                TextButton(onClick = { pendingConsentText = null }) {
                    Text(stringResource(R.string.cancel_action))
                }
            },
        )
    }

    showSensitiveWarning?.let { pending ->
        AlertDialog(
            onDismissRequest = { showSensitiveWarning = null },
            icon = {
                Icon(
                    imageVector = Icons.Outlined.WarningAmber,
                    contentDescription = null,
                    tint = StatusWarning,
                )
            },
            title = { Text(stringResource(R.string.ai_sensitive_title)) },
            text = {
                Text(
                    text = stringResource(R.string.ai_sensitive_body),
                    style = MaterialTheme.typography.bodyMedium,
                )
            },
            confirmButton = {
                Button(
                    onClick = { showSensitiveWarning = null },
                    modifier = Modifier.testTag("ai_sensitive_edit_button"),
                ) {
                    Text(stringResource(R.string.ai_sensitive_edit))
                }
            },
            dismissButton = {
                TextButton(
                    onClick = {
                        showSensitiveWarning = null
                        inputText = ""
                        onSendPrompt(pending)
                    },
                ) {
                    Text(stringResource(R.string.ai_sensitive_send_anyway))
                }
            },
        )
    }
}

@Composable
private fun AiChatHeader(
    activeEngine: AiEngineMode,
    cloudPromptsUsed: Int,
    maxCloudPrompts: Int,
    hasMessages: Boolean,
    onDisableCloudGemini: () -> Unit,
    onClearChat: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val (statusLabel, dotColor) = when (activeEngine) {
        AiEngineMode.ON_DEVICE_NANO -> stringResource(R.string.ai_status_on_device) to StatusSuccess
        AiEngineMode.SMART_TOOLS -> stringResource(R.string.ai_status_local_tools) to MaterialTheme.colorScheme.primary
        AiEngineMode.OPTIONAL_CLOUD_GEMINI ->
            stringResource(R.string.ai_status_cloud_test, cloudPromptsUsed, maxCloudPrompts) to StatusWarning
    }

    Row(
        modifier = modifier,
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Box(
            modifier = Modifier
                .size(40.dp)
                .clip(RoundedCornerShape(12.dp))
                .background(MaterialTheme.colorScheme.primaryContainer),
            contentAlignment = Alignment.Center,
        ) {
            Icon(
                imageVector = Icons.Rounded.AutoAwesome,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.primary,
                modifier = Modifier.size(22.dp),
            )
        }
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = stringResource(R.string.tab_ai_chat),
                style = MaterialTheme.typography.headlineSmall.copy(fontWeight = FontWeight.SemiBold),
                color = MaterialTheme.colorScheme.onSurface,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            Spacer(modifier = Modifier.height(2.dp))
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                Box(
                    modifier = Modifier
                        .size(7.dp)
                        .clip(CircleShape)
                        .background(dotColor),
                )
                Text(
                    text = statusLabel,
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }
        if (activeEngine == AiEngineMode.OPTIONAL_CLOUD_GEMINI) {
            TextButton(
                onClick = onDisableCloudGemini,
                modifier = Modifier
                    .heightIn(min = 48.dp)
                    .testTag("ai_disable_cloud_button"),
            ) {
                Text(stringResource(R.string.ai_turn_off))
            }
        }
        if (hasMessages) {
            IconButton(
                onClick = onClearChat,
                modifier = Modifier.testTag("ai_clear_chat_button"),
            ) {
                Icon(
                    imageVector = Icons.Outlined.DeleteSweep,
                    contentDescription = stringResource(R.string.ai_clear_chat),
                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
    }
}

@Composable
private fun ActiveEngineNoticeBanner(
    activeEngine: AiEngineMode,
    cloudPromptsUsed: Int,
    maxCloudPrompts: Int,
    modifier: Modifier = Modifier,
) {
    Surface(
        modifier = modifier,
        shape = RoundedCornerShape(14.dp),
        color = MaterialTheme.colorScheme.surfaceContainerLow,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
            verticalAlignment = Alignment.Top,
            horizontalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Icon(
                imageVector = Icons.Rounded.Shield,
                contentDescription = null,
                tint = if (activeEngine == AiEngineMode.ON_DEVICE_NANO) StatusSuccess else StatusWarning,
                modifier = Modifier.size(18.dp),
            )
            Text(
                text = if (activeEngine == AiEngineMode.ON_DEVICE_NANO) {
                    stringResource(R.string.ai_nano_privacy_notice)
                } else {
                    stringResource(R.string.ai_cloud_privacy_notice, cloudPromptsUsed, maxCloudPrompts)
                },
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}

@Composable
private fun AiChatEmptyPromptState(
    activeEngine: AiEngineMode,
    supportsImageInput: Boolean,
    onPasteClick: () -> Unit,
    onPickPhotoClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Column(
        modifier = modifier
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 28.dp, vertical = 16.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center,
    ) {
        Image(
            painter = painterResource(id = R.drawable.img_empty_ai_chat_1797958672642),
            contentDescription = stringResource(R.string.ai_empty_title),
            modifier = Modifier
                .size(132.dp)
                .clip(RoundedCornerShape(24.dp)),
            contentScale = ContentScale.Crop,
        )
        Spacer(modifier = Modifier.height(14.dp))
        Text(
            text = stringResource(
                if (activeEngine == AiEngineMode.ON_DEVICE_NANO) {
                    R.string.ai_empty_nano_title
                } else {
                    R.string.ai_empty_cloud_title
                }
            ),
            style = MaterialTheme.typography.titleLarge,
            color = MaterialTheme.colorScheme.onSurface,
            textAlign = TextAlign.Center,
        )
        Spacer(modifier = Modifier.height(6.dp))
        Text(
            text = stringResource(R.string.ai_empty_prompt_subtitle),
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            textAlign = TextAlign.Center,
        )
        Spacer(modifier = Modifier.height(14.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            OutlinedButton(
                onClick = onPasteClick,
                modifier = Modifier
                    .heightIn(min = 48.dp)
                    .testTag("ai_paste_clipboard_button"),
            ) {
                Icon(
                    imageVector = Icons.Outlined.ContentPaste,
                    contentDescription = null,
                    modifier = Modifier.size(18.dp),
                )
                Spacer(modifier = Modifier.width(6.dp))
                Text(stringResource(R.string.ai_paste_button))
            }
            if (supportsImageInput) {
                OutlinedButton(
                    onClick = onPickPhotoClick,
                    modifier = Modifier
                        .heightIn(min = 48.dp)
                        .testTag("ai_pick_photo_empty_button"),
                ) {
                    Icon(
                        imageVector = Icons.Outlined.AddPhotoAlternate,
                        contentDescription = null,
                        modifier = Modifier.size(18.dp),
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(stringResource(R.string.ai_one_photo))
                }
            }
        }
    }
}

@Composable
private fun AttachedPhotoChip(
    bitmap: Bitmap?,
    onRemove: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Surface(
        modifier = modifier,
        shape = RoundedCornerShape(14.dp),
        color = MaterialTheme.colorScheme.surfaceContainer,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            if (bitmap != null) {
                Image(
                    bitmap = bitmap.asImageBitmap(),
                    contentDescription = stringResource(R.string.ai_selected_photo_cd),
                    modifier = Modifier
                        .size(40.dp)
                        .clip(RoundedCornerShape(8.dp)),
                    contentScale = ContentScale.Crop,
                )
            } else {
                Icon(
                    imageVector = Icons.Outlined.Image,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.size(28.dp),
                )
            }
            Text(
                text = stringResource(R.string.ai_photo_attached_chip),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurface,
                modifier = Modifier.weight(1f),
            )
            IconButton(
                onClick = onRemove,
                modifier = Modifier.testTag("ai_remove_photo_button"),
            ) {
                Icon(
                    imageVector = Icons.Outlined.Close,
                    contentDescription = stringResource(R.string.ai_remove_photo_cd),
                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.size(18.dp),
                )
            }
        }
    }
}

@Composable
private fun AiComposerBar(
    inputText: String,
    onInputChange: (String) -> Unit,
    supportsImageInput: Boolean,
    hasSelectedPhoto: Boolean,
    isSending: Boolean,
    cloudLimitReached: Boolean,
    onPickPhoto: () -> Unit,
    onSend: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Row(
        modifier = modifier,
        verticalAlignment = Alignment.Bottom,
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        if (supportsImageInput) {
            IconButton(
                onClick = onPickPhoto,
                enabled = !isSending && !cloudLimitReached,
                modifier = Modifier
                    .size(48.dp)
                    .clip(CircleShape)
                    .background(MaterialTheme.colorScheme.surfaceContainer)
                    .testTag("ai_attach_photo_button"),
            ) {
                Icon(
                    imageVector = Icons.Outlined.AddPhotoAlternate,
                    contentDescription = stringResource(R.string.ai_attach_photo_cd),
                    tint = if (hasSelectedPhoto) {
                        MaterialTheme.colorScheme.primary
                    } else {
                        MaterialTheme.colorScheme.onSurfaceVariant
                    },
                    modifier = Modifier.size(22.dp),
                )
            }
        }

        Surface(
            modifier = Modifier
                .weight(1f)
                .heightIn(min = 48.dp),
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
                if (inputText.isEmpty()) {
                    Text(
                        text = stringResource(R.string.ai_input_hint),
                        style = MaterialTheme.typography.bodyLarge,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
                BasicTextField(
                    value = inputText,
                    onValueChange = onInputChange,
                    maxLines = 4,
                    enabled = !cloudLimitReached,
                    textStyle = MaterialTheme.typography.bodyLarge.copy(
                        color = MaterialTheme.colorScheme.onSurface,
                    ),
                    cursorBrush = SolidColor(MaterialTheme.colorScheme.primary),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("ai_chat_input"),
                )
            }
        }

        val canSend = (inputText.isNotBlank() || hasSelectedPhoto) && !isSending && !cloudLimitReached
        IconButton(
            onClick = onSend,
            enabled = canSend,
            modifier = Modifier
                .size(48.dp)
                .clip(CircleShape)
                .background(
                    if (canSend) MaterialTheme.colorScheme.primary
                    else MaterialTheme.colorScheme.surfaceContainerHigh
                )
                .testTag("ai_chat_send_button"),
        ) {
            if (isSending) {
                CircularProgressIndicator(
                    modifier = Modifier.size(18.dp),
                    strokeWidth = 2.dp,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            } else {
                Icon(
                    imageVector = Icons.AutoMirrored.Rounded.Send,
                    contentDescription = stringResource(R.string.send_content_description),
                    tint = if (canSend) {
                        MaterialTheme.colorScheme.onPrimary
                    } else {
                        MaterialTheme.colorScheme.onSurfaceVariant
                    },
                    modifier = Modifier.size(20.dp),
                )
            }
        }
    }
}

@Composable
fun CloudGeminiOptInDialog(
    maxPrompts: Int,
    onConfirm: () -> Unit,
    onDismiss: () -> Unit,
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        icon = {
            Icon(
                imageVector = Icons.Rounded.Shield,
                contentDescription = null,
                tint = StatusWarning,
            )
        },
        title = { Text(stringResource(R.string.ai_cloud_optin_title)) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(
                    text = stringResource(R.string.ai_consent_message),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                Text(
                    text = "${stringResource(R.string.ai_cloud_toggle_subtitle)} (Max: $maxPrompts)",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurface,
                )
            }
        },
        confirmButton = {
            Button(
                onClick = onConfirm,
                modifier = Modifier.testTag("confirm_enable_cloud_gemini_button"),
            ) {
                Text(stringResource(R.string.ai_cloud_optin_enable))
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
private fun AiMessageBubble(message: AiChatMessage) {
    val extraColors = LocalMessagesExtraColors.current
    val bgColor = when {
        message.isError -> MaterialTheme.colorScheme.errorContainer
        message.isFromUser -> extraColors.sentBubble
        else -> extraColors.receivedBubble
    }
    val textColor = when {
        message.isError -> MaterialTheme.colorScheme.onErrorContainer
        message.isFromUser -> extraColors.onSentBubble
        else -> extraColors.onReceivedBubble
    }

    Column(
        modifier = Modifier.fillMaxWidth(),
        horizontalAlignment = if (message.isFromUser) Alignment.End else Alignment.Start,
    ) {
        Surface(
            shape = RoundedCornerShape(
                topStart = 18.dp,
                topEnd = 18.dp,
                bottomStart = if (message.isFromUser) 18.dp else 4.dp,
                bottomEnd = if (message.isFromUser) 4.dp else 18.dp,
            ),
            color = bgColor,
            modifier = Modifier.widthIn(max = 310.dp),
        ) {
            Column(modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp)) {
                if (message.hasAttachedPhoto) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(4.dp),
                        modifier = Modifier.padding(bottom = 4.dp),
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.Image,
                            contentDescription = null,
                            tint = textColor.copy(alpha = 0.85f),
                            modifier = Modifier.size(14.dp),
                        )
                        Text(
                            text = stringResource(R.string.ai_photo_attached_badge),
                            style = MaterialTheme.typography.labelSmall,
                            color = textColor.copy(alpha = 0.85f),
                        )
                    }
                }
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    if (message.isError) {
                        Icon(
                            imageVector = Icons.Outlined.ErrorOutline,
                            contentDescription = null,
                            tint = textColor,
                            modifier = Modifier.size(18.dp),
                        )
                    }
                    if (message.isStreaming && message.text.isEmpty()) {
                        CircularProgressIndicator(
                            modifier = Modifier.size(16.dp),
                            strokeWidth = 2.dp,
                            color = MaterialTheme.colorScheme.primary,
                        )
                        Text(
                            text = stringResource(R.string.ai_thinking),
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    } else {
                        Text(
                            text = message.text,
                            style = MaterialTheme.typography.bodyLarge,
                            color = textColor,
                        )
                    }
                }
            }
        }
        if (!message.isFromUser && !message.engineLabel.isNullOrBlank()) {
            Text(
                text = message.engineLabel,
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp),
            )
        }
    }
}
