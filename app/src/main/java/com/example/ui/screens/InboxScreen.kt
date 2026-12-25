package com.example.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.Label
import androidx.compose.material.icons.outlined.Archive
import androidx.compose.material.icons.outlined.Block
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.ContentCopy
import androidx.compose.material.icons.outlined.DeleteOutline
import androidx.compose.material.icons.outlined.DoneAll
import androidx.compose.material.icons.outlined.ErrorOutline
import androidx.compose.material.icons.outlined.Menu
import androidx.compose.material.icons.outlined.PushPin
import androidx.compose.material.icons.outlined.SelectAll
import androidx.compose.material.icons.outlined.StarOutline
import androidx.compose.material.icons.rounded.AccountBalanceWallet
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Forum
import androidx.compose.material.icons.rounded.LocalOffer
import androidx.compose.material.icons.rounded.MoreVert
import androidx.compose.material.icons.rounded.Password
import androidx.compose.material.icons.rounded.PrivacyTip
import androidx.compose.material.icons.rounded.PushPin
import androidx.compose.material.icons.rounded.SearchOff
import androidx.compose.material.icons.rounded.Star
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.pulltorefresh.PullToRefreshBox
import androidx.compose.material3.SwipeToDismissBox
import androidx.compose.material3.SwipeToDismissBoxValue
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.material3.rememberSwipeToDismissBoxState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextDirection
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.R
import com.example.ads.AdConfig
import com.example.ads.AdPlacement
import com.example.ads.NativeAdCard
import com.example.ads.NativeAdStyle
import com.example.data.PreferencesStore
import com.example.model.Conversation
import com.example.model.InboxUiState
import com.example.model.MessageCategory
import com.example.model.SmsLoadState
import com.example.model.SwipeAction
import com.example.ui.components.AdPlaceholderCard
import com.example.ui.components.CategoryChipsRow
import com.example.ui.components.ChangeCategoryDialog
import com.example.ui.components.SenderAvatar
import com.example.ui.components.categoryLabelRes
import com.example.ui.theme.LocalMessagesExtraColors

@Composable
fun InboxScreen(
    uiState: InboxUiState,
    onOpenMenu: () -> Unit,
    onOpenSettings: () -> Unit,
    onSearchQueryChange: (String) -> Unit,
    onCategorySelected: (MessageCategory) -> Unit,
    onConversationClick: (String) -> Unit,
    onCopyOtp: (String) -> Unit,
    onChangeCategory: (String, MessageCategory?) -> Unit,
    onTogglePin: (String, Boolean) -> Unit,
    onToggleArchive: (String, Boolean) -> Unit,
    onToggleStar: (String, Boolean) -> Unit,
    onDeleteConversation: (String) -> Unit,
    onPinSelected: (List<String>, Boolean) -> Unit,
    onArchiveSelected: (List<String>) -> Unit,
    onStarSelected: (List<String>, Boolean) -> Unit,
    onMarkSelectedRead: (List<String>) -> Unit,
    onBlockSelected: (List<String>) -> Unit,
    onDeleteSelected: (List<String>, () -> Unit) -> Unit,
    onRetryLoadSms: () -> Unit,
    onSelectionModeChange: (Boolean) -> Unit = {},
    onOpenRemoveAds: (() -> Unit)? = null,
    bottomBannerLoaded: Boolean = false,
    isExpanded: Boolean = false,
    bottomOverlayPadding: Dp = 0.dp,
    modifier: Modifier = Modifier,
) {
    val haptics = LocalHapticFeedback.current
    val isDark = LocalMessagesExtraColors.current.isDark
    var pendingDeleteConversation by remember { mutableStateOf<Conversation?>(null) }
    var pendingCategoryConversation by remember { mutableStateOf<Conversation?>(null) }
    var showBulkDeleteDialog by remember { mutableStateOf(false) }
    var showBulkBlockDialog by remember { mutableStateOf(false) }
    var isPullRefreshing by remember { mutableStateOf(false) }
    var selectedIdsList by rememberSaveable { mutableStateOf(listOf<String>()) }

    LaunchedEffect(uiState.smsLoadState) {
        if (uiState.smsLoadState !is SmsLoadState.Loading) {
            isPullRefreshing = false
        }
    }

    val visibleInboxConversations = remember(
        uiState.conversations,
        uiState.blockedNumbers,
        uiState.preferences.hideBlockedFromInbox,
    ) {
        val blocked = uiState.blockedNumbers
        val hideBlocked = uiState.preferences.hideBlockedFromInbox
        uiState.conversations
            .filter { conv ->
                if (conv.isArchived) return@filter false
                if (hideBlocked && blocked.isNotEmpty()) {
                    val phoneKey = conv.phoneNumber?.let { PreferencesStore.normalizeBlockedKey(it) }.orEmpty()
                    val nameKey = PreferencesStore.normalizeBlockedKey(conv.senderName)
                    if ((phoneKey.isNotEmpty() && phoneKey in blocked) ||
                        (nameKey.isNotEmpty() && nameKey in blocked)
                    ) {
                        return@filter false
                    }
                }
                true
            }
            .sortedByDescending { it.isPinned }
    }

    val categoryCounts = remember(visibleInboxConversations) {
        val counts = MessageCategory.entries.associateWith { 0 }.toMutableMap()
        counts[MessageCategory.ALL] = visibleInboxConversations.size
        visibleInboxConversations.forEach { conv ->
            val cat = if (conv.category == MessageCategory.ALL) MessageCategory.OTHER else conv.category
            counts[cat] = (counts[cat] ?: 0) + 1
        }
        counts
    }

    val filteredConversations = remember(
        visibleInboxConversations,
        uiState.selectedCategory,
        uiState.searchQuery,
    ) {
        val query = uiState.searchQuery.trim()
        visibleInboxConversations.filter { conv ->
            val categoryMatch = uiState.selectedCategory == MessageCategory.ALL ||
                conv.category == uiState.selectedCategory
            val queryMatch = query.isEmpty() ||
                conv.senderName.contains(query, ignoreCase = true) ||
                conv.preview.contains(query, ignoreCase = true) ||
                (conv.phoneNumber?.contains(query, ignoreCase = true) == true) ||
                conv.messages.any { it.body.contains(query, ignoreCase = true) }
            categoryMatch && queryMatch
        }
    }

    // Keep selection pruned strictly to conversations currently visible in this list.
    val visibleIdSet = remember(filteredConversations) {
        filteredConversations.mapTo(mutableSetOf()) { it.id }
    }
    LaunchedEffect(visibleIdSet) {
        if (selectedIdsList.isNotEmpty()) {
            val pruned = selectedIdsList.filter { it in visibleIdSet }
            if (pruned.size != selectedIdsList.size) {
                selectedIdsList = pruned
            }
        }
    }

    val selectedIdSet = remember(selectedIdsList, visibleIdSet) {
        selectedIdsList.filterTo(mutableSetOf()) { it in visibleIdSet }
    }
    val selectedConversations = remember(filteredConversations, selectedIdSet) {
        filteredConversations.filter { it.id in selectedIdSet }
    }
    val isSelectionMode = selectedConversations.isNotEmpty()
    val allSelectedPinned = remember(selectedConversations) {
        selectedConversations.isNotEmpty() && selectedConversations.all { it.isPinned }
    }
    val allSelectedStarred = remember(selectedConversations) {
        selectedConversations.isNotEmpty() && selectedConversations.all { it.isStarred }
    }
    val hasUnreadSelected = remember(selectedConversations) {
        selectedConversations.any { it.unreadCount > 0 }
    }
    val allVisibleSelected = remember(selectedConversations, filteredConversations) {
        filteredConversations.isNotEmpty() && selectedConversations.size == filteredConversations.size
    }

    LaunchedEffect(isSelectionMode) {
        onSelectionModeChange(isSelectionMode)
    }
    DisposableEffect(Unit) {
        onDispose { onSelectionModeChange(false) }
    }

    BackHandler(enabled = isSelectionMode) {
        selectedIdsList = emptyList()
    }

    fun toggleSelection(conversationId: String) {
        selectedIdsList = if (conversationId in selectedIdSet) {
            selectedIdsList.filterNot { it == conversationId }
        } else {
            selectedIdsList + conversationId
        }
    }

    val showHomeTopNativeAd = !isSelectionMode &&
        uiState.selectedCategory == MessageCategory.ALL &&
        uiState.searchQuery.isBlank() &&
        uiState.smsLoadState is SmsLoadState.Loaded &&
        filteredConversations.isNotEmpty()

    val showPersonalTopNativeAd = !isSelectionMode &&
        uiState.selectedCategory == MessageCategory.PERSONAL &&
        uiState.searchQuery.isBlank() &&
        uiState.smsLoadState is SmsLoadState.Loaded &&
        filteredConversations.size >= AdConfig.PERSONAL_NATIVE_MIN_LIST_SIZE

    val showInlineNativeAds = !isSelectionMode &&
        uiState.selectedCategory == MessageCategory.ALL &&
        uiState.searchQuery.isBlank() &&
        uiState.smsLoadState is SmsLoadState.Loaded &&
        filteredConversations.size >= AdConfig.INLINE_NATIVE_MIN_LIST_SIZE

    val showNonOtpAd = !isSelectionMode &&
        uiState.selectedCategory != MessageCategory.OTPS &&
        uiState.searchQuery.isBlank() &&
        uiState.smsLoadState is SmsLoadState.Loaded

    Column(
        modifier = modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
            .statusBarsPadding(),
    ) {
        if (isSelectionMode) {
            SelectionTopBar(
                selectedCount = selectedConversations.size,
                totalCount = filteredConversations.size,
                allSelectedPinned = allSelectedPinned,
                allSelectedStarred = allSelectedStarred,
                hasUnreadSelected = hasUnreadSelected,
                allVisibleSelected = allVisibleSelected,
                onExitSelection = { selectedIdsList = emptyList() },
                onPinToggle = {
                    val targetPinned = !allSelectedPinned
                    val ids = selectedConversations.map { it.id }
                    onPinSelected(ids, targetPinned)
                    selectedIdsList = emptyList()
                },
                onArchive = {
                    val ids = selectedConversations.map { it.id }
                    onArchiveSelected(ids)
                    selectedIdsList = emptyList()
                },
                onRequestDelete = { showBulkDeleteDialog = true },
                onSelectAllToggle = {
                    selectedIdsList = if (allVisibleSelected) {
                        emptyList()
                    } else {
                        filteredConversations.map { it.id }
                    }
                },
                onMarkRead = {
                    val ids = selectedConversations.map { it.id }
                    onMarkSelectedRead(ids)
                    selectedIdsList = emptyList()
                },
                onStarToggle = {
                    val ids = selectedConversations.map { it.id }
                    onStarSelected(ids, !allSelectedStarred)
                    selectedIdsList = emptyList()
                },
                onBlockSenders = {
                    showBulkBlockDialog = true
                },
                onChangeCategory = {
                    selectedConversations.singleOrNull()?.let { target ->
                        pendingCategoryConversation = target
                    }
                },
            )
        } else {
            InboxTopBar(
                query = uiState.searchQuery,
                onQueryChange = onSearchQueryChange,
                onOpenMenu = onOpenMenu,
                onOpenRemoveAds = onOpenRemoveAds,
            )
        }

        Spacer(modifier = Modifier.height(4.dp))

        CategoryChipsRow(
            selectedCategory = uiState.selectedCategory,
            categoryCounts = categoryCounts,
            onCategorySelected = { category ->
                if (category != uiState.selectedCategory) {
                    selectedIdsList = emptyList()
                }
                onCategorySelected(category)
            },
        )

        Spacer(modifier = Modifier.height(6.dp))

        HorizontalDivider(
            thickness = 0.5.dp,
            color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.28f),
        )

        if (!isSelectionMode) {
            when (uiState.selectedCategory) {
                MessageCategory.OTPS -> CategoryHintStrip(
                    text = stringResource(R.string.otp_privacy_notice),
                    modifier = Modifier.padding(horizontal = 16.dp, vertical = 6.dp),
                )
                MessageCategory.TRANSACTIONS -> CategoryHintStrip(
                    text = stringResource(R.string.transaction_notice),
                    modifier = Modifier.padding(horizontal = 16.dp, vertical = 6.dp),
                )
                MessageCategory.OTHER -> CategoryHintStrip(
                    text = stringResource(R.string.other_category_notice),
                    modifier = Modifier.padding(horizontal = 16.dp, vertical = 6.dp),
                )
                else -> Unit
            }
        }

        when {
            uiState.smsLoadState is SmsLoadState.Loading -> {
                InboxLoadingSkeletonList(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxWidth()
                        .testTag("inbox_loading_state"),
                )
            }

            uiState.smsLoadState is SmsLoadState.Error -> {
                SmsErrorState(
                    errorDetail = uiState.smsLoadState.message,
                    onRetry = onRetryLoadSms,
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxWidth(),
                )
            }

            uiState.searchQuery.isNotBlank() && filteredConversations.isEmpty() -> {
                SearchEmptyState(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxWidth(),
                )
            }

            visibleInboxConversations.isEmpty() -> {
                RealInboxEmptyState(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxWidth(),
                )
            }

            filteredConversations.isEmpty() && uiState.selectedCategory == MessageCategory.OFFERS -> {
                OffersEmptyState(
                    showAd = showNonOtpAd,
                    adUnavailable = uiState.preferences.simulateAdUnavailable,
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxWidth(),
                )
            }

            filteredConversations.isEmpty() -> {
                GenericCategoryEmptyState(
                    category = uiState.selectedCategory,
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxWidth(),
                )
            }

            else -> {
                val navBottom = if (bottomBannerLoaded) 0.dp else WindowInsets.navigationBars.asPaddingValues().calculateBottomPadding()
                val listBottomPadding = when {
                    isSelectionMode -> navBottom + 96.dp
                    isExpanded -> navBottom + 98.dp
                    bottomOverlayPadding > 0.dp -> bottomOverlayPadding + 88.dp
                    else -> navBottom + 188.dp
                }
                val inlineAdAfterSet = remember(filteredConversations.size, showInlineNativeAds) {
                    if (showInlineNativeAds) {
                        AdConfig.inlineNativeInsertAfterIndices(filteredConversations.size).toSet()
                    } else {
                        emptySet()
                    }
                }
                @OptIn(ExperimentalMaterial3Api::class)
                PullToRefreshBox(
                    isRefreshing = isPullRefreshing,
                    onRefresh = {
                        isPullRefreshing = true
                        onRetryLoadSms()
                    },
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxWidth(),
                ) {
                    LazyColumn(
                        modifier = Modifier
                            .fillMaxSize()
                            .testTag("conversation_list"),
                        contentPadding = PaddingValues(
                            top = 4.dp,
                            bottom = listBottomPadding,
                        ),
                    ) {
                        if (showHomeTopNativeAd) {
                            item(key = "native_home_top") {
                                NativeAdCard(
                                    placement = AdPlacement.NATIVE_HOME_TOP,
                                    style = NativeAdStyle.COMPACT,
                                    cacheKey = "home_top",
                                    modifier = Modifier.padding(horizontal = 16.dp, vertical = 6.dp),
                                )
                            }
                        } else if (showPersonalTopNativeAd) {
                            item(key = "native_personal_top") {
                                NativeAdCard(
                                    placement = AdPlacement.NATIVE_PERSONAL_TOP,
                                    style = NativeAdStyle.COMPACT,
                                    cacheKey = "personal_top",
                                    modifier = Modifier.padding(horizontal = 16.dp, vertical = 6.dp),
                                )
                            }
                        }

                        itemsIndexed(
                            items = filteredConversations,
                            key = { _, item -> item.id },
                        ) { index, conversation ->
                            val isSelected = conversation.id in selectedIdSet
                            SwipeableConversationItem(
                                conversation = conversation,
                                swipeLeftAction = uiState.preferences.swipeLeftAction,
                                swipeRightAction = uiState.preferences.swipeRightAction,
                                enabled = !isSelectionMode,
                                onPerformAction = { action ->
                                    when (action) {
                                        SwipeAction.ARCHIVE -> onToggleArchive(conversation.id, true)
                                        SwipeAction.PIN -> onTogglePin(conversation.id, !conversation.isPinned)
                                        SwipeAction.DELETE -> pendingDeleteConversation = conversation
                                        SwipeAction.NONE -> Unit
                                    }
                                },
                            ) {
                                ConversationRow(
                                    conversation = conversation,
                                    isSelectionMode = isSelectionMode,
                                    isSelected = isSelected,
                                    showOtpCopyButton = !isSelectionMode &&
                                        conversation.category == MessageCategory.OTPS &&
                                        !conversation.otpCode.isNullOrBlank(),
                                    onClick = {
                                        if (isSelectionMode) {
                                            toggleSelection(conversation.id)
                                        } else {
                                            onConversationClick(conversation.id)
                                        }
                                    },
                                    onLongClick = {
                                        haptics.performHapticFeedback(HapticFeedbackType.LongPress)
                                        toggleSelection(conversation.id)
                                    },
                                    onCopyOtp = onCopyOtp,
                                )
                            }

                            if (index in inlineAdAfterSet) {
                                val slot = (index + 1) / AdConfig.INLINE_NATIVE_INTERVAL_ROWS
                                NativeAdCard(
                                    placement = AdPlacement.NATIVE_HOME_INLINE,
                                    style = NativeAdStyle.INLINE,
                                    cacheKey = "home_inline_$slot",
                                    modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp),
                                )
                            } else if (index < filteredConversations.lastIndex) {
                                HorizontalDivider(
                                    thickness = 0.5.dp,
                                    color = MaterialTheme.colorScheme.outlineVariant.copy(
                                        alpha = if (isDark) 0.28f else 0.45f,
                                    ),
                                    modifier = Modifier.padding(start = 74.dp, end = 16.dp),
                                )
                            }
                        }
                    }
                }
            }
        }
    }

    if (showBulkDeleteDialog && selectedConversations.isNotEmpty()) {
        val count = selectedConversations.size
        AlertDialog(
            onDismissRequest = { showBulkDeleteDialog = false },
            title = { Text(stringResource(R.string.delete_selected_title, count)) },
            text = { Text(stringResource(R.string.delete_selected_body)) },
            confirmButton = {
                Button(
                    onClick = {
                        val ids = selectedConversations.map { it.id }
                        showBulkDeleteDialog = false
                        onDeleteSelected(ids) {
                            selectedIdsList = emptyList()
                        }
                    },
                    colors = ButtonDefaults.buttonColors(
                        containerColor = MaterialTheme.colorScheme.error,
                    ),
                    modifier = Modifier.testTag("confirm_bulk_delete_button"),
                ) {
                    Text(stringResource(R.string.delete_action))
                }
            },
            dismissButton = {
                TextButton(onClick = { showBulkDeleteDialog = false }) {
                    Text(stringResource(R.string.cancel_action))
                }
            },
        )
    }

    if (showBulkBlockDialog && selectedConversations.isNotEmpty()) {
        val count = selectedConversations.size
        AlertDialog(
            onDismissRequest = { showBulkBlockDialog = false },
            title = { Text(stringResource(R.string.block_selected_confirm_title, count)) },
            text = { Text(stringResource(R.string.block_selected_confirm_body)) },
            confirmButton = {
                Button(
                    onClick = {
                        val ids = selectedConversations.map { it.id }
                        showBulkBlockDialog = false
                        onBlockSelected(ids)
                        selectedIdsList = emptyList()
                    },
                    colors = ButtonDefaults.buttonColors(
                        containerColor = MaterialTheme.colorScheme.error,
                    ),
                    modifier = Modifier.testTag("confirm_bulk_block_button"),
                ) {
                    Text(stringResource(R.string.block_action))
                }
            },
            dismissButton = {
                TextButton(onClick = { showBulkBlockDialog = false }) {
                    Text(stringResource(R.string.cancel_action))
                }
            },
        )
    }

    pendingDeleteConversation?.let { target ->
        AlertDialog(
            onDismissRequest = { pendingDeleteConversation = null },
            title = { Text(stringResource(R.string.delete_conversation_title)) },
            text = { Text(stringResource(R.string.delete_conversation_body)) },
            confirmButton = {
                Button(
                    onClick = {
                        onDeleteConversation(target.id)
                        pendingDeleteConversation = null
                    },
                    colors = ButtonDefaults.buttonColors(
                        containerColor = MaterialTheme.colorScheme.error,
                    ),
                    modifier = Modifier.testTag("confirm_delete_conversation_button"),
                ) {
                    Text(stringResource(R.string.delete_action))
                }
            },
            dismissButton = {
                TextButton(onClick = { pendingDeleteConversation = null }) {
                    Text(stringResource(R.string.cancel_action))
                }
            },
        )
    }

    pendingCategoryConversation?.let { target ->
        ChangeCategoryDialog(
            currentCategory = target.category,
            autoCategory = target.autoCategory,
            isManualCategory = target.isManualCategory,
            onSelectCategory = { newCategory ->
                onChangeCategory(target.id, newCategory)
                pendingCategoryConversation = null
                selectedIdsList = emptyList()
            },
            onDismiss = { pendingCategoryConversation = null },
        )
    }
}

@Composable
private fun SelectionTopBar(
    selectedCount: Int,
    totalCount: Int,
    allSelectedPinned: Boolean,
    allSelectedStarred: Boolean,
    hasUnreadSelected: Boolean,
    allVisibleSelected: Boolean,
    onExitSelection: () -> Unit,
    onPinToggle: () -> Unit,
    onArchive: () -> Unit,
    onRequestDelete: () -> Unit,
    onSelectAllToggle: () -> Unit,
    onMarkRead: () -> Unit,
    onStarToggle: () -> Unit,
    onBlockSenders: () -> Unit,
    onChangeCategory: () -> Unit,
) {
    var showOverflow by remember { mutableStateOf(false) }
    val accentBlue = MaterialTheme.colorScheme.primary
    val countCd = stringResource(R.string.selection_count_cd, selectedCount, totalCount)

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = 64.dp)
            .padding(horizontal = 4.dp, vertical = 4.dp)
            .testTag("selection_top_bar"),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        IconButton(
            onClick = onExitSelection,
            modifier = Modifier.testTag("selection_close_button"),
        ) {
            Icon(
                imageVector = Icons.Rounded.Close,
                contentDescription = stringResource(R.string.exit_selection_mode),
                tint = accentBlue,
                modifier = Modifier.size(26.dp),
            )
        }

        Spacer(modifier = Modifier.width(4.dp))

        Text(
            text = "$selectedCount/$totalCount",
            style = MaterialTheme.typography.titleLarge.copy(
                fontWeight = FontWeight.Medium,
            ),
            color = MaterialTheme.colorScheme.onSurface,
            maxLines = 1,
            softWrap = false,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier
                .weight(1f)
                .testTag("selection_count_text")
                .semantics { contentDescription = countCd },
        )

        IconButton(
            onClick = onPinToggle,
            modifier = Modifier.testTag("selection_pin_button"),
        ) {
            Icon(
                imageVector = if (allSelectedPinned) Icons.Rounded.PushPin else Icons.Outlined.PushPin,
                contentDescription = stringResource(
                    if (allSelectedPinned) R.string.unpin_selected_cd else R.string.pin_selected_cd
                ),
                tint = accentBlue,
                modifier = Modifier.size(24.dp),
            )
        }

        IconButton(
            onClick = onArchive,
            modifier = Modifier.testTag("selection_archive_button"),
        ) {
            Icon(
                imageVector = Icons.Outlined.Archive,
                contentDescription = stringResource(R.string.archive_selected_cd),
                tint = accentBlue,
                modifier = Modifier.size(24.dp),
            )
        }

        IconButton(
            onClick = onRequestDelete,
            modifier = Modifier.testTag("selection_delete_button"),
        ) {
            Icon(
                imageVector = Icons.Outlined.DeleteOutline,
                contentDescription = stringResource(R.string.delete_selected_cd),
                tint = accentBlue,
                modifier = Modifier.size(24.dp),
            )
        }

        Box {
            IconButton(
                onClick = { showOverflow = true },
                modifier = Modifier.testTag("selection_more_button"),
            ) {
                Icon(
                    imageVector = Icons.Rounded.MoreVert,
                    contentDescription = stringResource(R.string.selection_more_options_cd),
                    tint = accentBlue,
                    modifier = Modifier.size(24.dp),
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
                                if (allVisibleSelected) R.string.clear_selection_action
                                else R.string.select_all_action
                            )
                        )
                    },
                    leadingIcon = {
                        Icon(
                            imageVector = if (allVisibleSelected) Icons.Outlined.Close else Icons.Outlined.SelectAll,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.onSurface,
                        )
                    },
                    onClick = {
                        showOverflow = false
                        onSelectAllToggle()
                    },
                    modifier = Modifier.testTag("selection_menu_select_all"),
                )

                if (hasUnreadSelected) {
                    DropdownMenuItem(
                        text = { Text(stringResource(R.string.mark_selected_read_action)) },
                        leadingIcon = {
                            Icon(
                                imageVector = Icons.Outlined.DoneAll,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.onSurface,
                            )
                        },
                        onClick = {
                            showOverflow = false
                            onMarkRead()
                        },
                        modifier = Modifier.testTag("selection_menu_mark_read"),
                    )
                }

                DropdownMenuItem(
                    text = {
                        Text(
                            stringResource(
                                if (allSelectedStarred) R.string.unstar_selected_action
                                else R.string.star_selected_action
                            )
                        )
                    },
                    leadingIcon = {
                        Icon(
                            imageVector = if (allSelectedStarred) Icons.Rounded.Star else Icons.Outlined.StarOutline,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.onSurface,
                        )
                    },
                    onClick = {
                        showOverflow = false
                        onStarToggle()
                    },
                    modifier = Modifier.testTag("selection_menu_star"),
                )

                if (selectedCount == 1) {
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
                            onChangeCategory()
                        },
                        modifier = Modifier.testTag("selection_menu_change_category"),
                    )
                }

                DropdownMenuItem(
                    text = { Text(stringResource(R.string.block_selected_senders_action)) },
                    leadingIcon = {
                        Icon(
                            imageVector = Icons.Outlined.Block,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.onSurface,
                        )
                    },
                    onClick = {
                        showOverflow = false
                        onBlockSenders()
                    },
                    modifier = Modifier.testTag("selection_menu_block"),
                )
            }
        }
    }
}

@Composable
private fun InboxTopBar(
    query: String,
    onQueryChange: (String) -> Unit,
    onOpenMenu: () -> Unit,
    onOpenRemoveAds: (() -> Unit)? = null,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(
                start = 8.dp,
                end = if (onOpenRemoveAds != null) 8.dp else 16.dp,
                top = 8.dp,
                bottom = 6.dp,
            ),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        IconButton(
            onClick = onOpenMenu,
            modifier = Modifier.testTag("menu_button"),
        ) {
            Icon(
                imageVector = Icons.Outlined.Menu,
                contentDescription = stringResource(R.string.menu_content_description),
                tint = MaterialTheme.colorScheme.onSurface,
                modifier = Modifier.size(26.dp),
            )
        }

        Surface(
            modifier = Modifier
                .weight(1f)
                .height(48.dp),
            shape = RoundedCornerShape(24.dp),
            color = MaterialTheme.colorScheme.surfaceContainer,
            border = BorderStroke(0.8.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.45f)),
        ) {
            Row(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(start = 18.dp, end = 6.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Box(modifier = Modifier.weight(1f), contentAlignment = Alignment.CenterStart) {
                    if (query.isEmpty()) {
                        Text(
                            text = stringResource(R.string.search_messages_hint),
                            style = MaterialTheme.typography.bodyLarge,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                    BasicTextField(
                        value = query,
                        onValueChange = onQueryChange,
                        singleLine = true,
                        textStyle = MaterialTheme.typography.bodyLarge.copy(
                            color = MaterialTheme.colorScheme.onSurface,
                        ),
                        cursorBrush = SolidColor(MaterialTheme.colorScheme.primary),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("search_messages_input"),
                    )
                }
                if (query.isNotEmpty()) {
                    IconButton(
                        onClick = { onQueryChange("") },
                        modifier = Modifier.testTag("clear_search_button"),
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.Close,
                            contentDescription = stringResource(R.string.clear_search_content_description),
                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.size(20.dp),
                        )
                    }
                }
            }
        }

        if (onOpenRemoveAds != null) {
            val removeAdsCd = stringResource(R.string.remove_ads_title)
            IconButton(
                onClick = onOpenRemoveAds,
                modifier = Modifier
                    .testTag("inbox_remove_ads_button")
                    .semantics { contentDescription = removeAdsCd },
            ) {
                Surface(
                    shape = RoundedCornerShape(10.dp),
                    color = MaterialTheme.colorScheme.surfaceContainerHigh,
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                ) {
                    Text(
                        text = stringResource(R.string.ad_label).uppercase() + "S",
                        style = MaterialTheme.typography.labelSmall.copy(
                            fontSize = 10.sp,
                            fontWeight = FontWeight.Bold,
                            letterSpacing = 0.4.sp,
                        ),
                        color = MaterialTheme.colorScheme.onSurface,
                        maxLines = 1,
                        modifier = Modifier.padding(horizontal = 6.dp, vertical = 4.dp),
                    )
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun SwipeableConversationItem(
    conversation: Conversation,
    swipeLeftAction: SwipeAction,
    swipeRightAction: SwipeAction,
    enabled: Boolean,
    onPerformAction: (SwipeAction) -> Unit,
    content: @Composable () -> Unit,
) {
    val allowRight = enabled && swipeRightAction != SwipeAction.NONE
    val allowLeft = enabled && swipeLeftAction != SwipeAction.NONE
    if (!allowRight && !allowLeft) {
        content()
        return
    }

    val dismissState = rememberSwipeToDismissBoxState(
        confirmValueChange = { value ->
            when (value) {
                SwipeToDismissBoxValue.StartToEnd -> {
                    if (allowRight) {
                        onPerformAction(swipeRightAction)
                    }
                    false
                }
                SwipeToDismissBoxValue.EndToStart -> {
                    if (allowLeft) {
                        onPerformAction(swipeLeftAction)
                    }
                    false
                }
                SwipeToDismissBoxValue.Settled -> false
            }
        },
    )

    SwipeToDismissBox(
        state = dismissState,
        enableDismissFromStartToEnd = allowRight,
        enableDismissFromEndToStart = allowLeft,
        backgroundContent = {
            val dir = dismissState.dismissDirection
            val action = when (dir) {
                SwipeToDismissBoxValue.StartToEnd -> swipeRightAction
                SwipeToDismissBoxValue.EndToStart -> swipeLeftAction
                SwipeToDismissBoxValue.Settled -> SwipeAction.NONE
            }
            val bgColor = when (action) {
                SwipeAction.DELETE -> MaterialTheme.colorScheme.errorContainer
                SwipeAction.ARCHIVE -> MaterialTheme.colorScheme.primaryContainer
                SwipeAction.PIN -> MaterialTheme.colorScheme.secondaryContainer
                SwipeAction.NONE -> Color.Transparent
            }
            val iconTint = when (action) {
                SwipeAction.DELETE -> MaterialTheme.colorScheme.onErrorContainer
                SwipeAction.ARCHIVE -> MaterialTheme.colorScheme.onPrimaryContainer
                SwipeAction.PIN -> MaterialTheme.colorScheme.onSecondaryContainer
                SwipeAction.NONE -> Color.Transparent
            }
            val icon = when (action) {
                SwipeAction.DELETE -> Icons.Outlined.DeleteOutline
                SwipeAction.ARCHIVE -> Icons.Outlined.Archive
                SwipeAction.PIN -> if (conversation.isPinned) Icons.Rounded.PushPin else Icons.Outlined.PushPin
                SwipeAction.NONE -> null
            }
            val alignment = if (dir == SwipeToDismissBoxValue.StartToEnd) {
                Alignment.CenterStart
            } else {
                Alignment.CenterEnd
            }
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(bgColor)
                    .padding(horizontal = 24.dp),
                contentAlignment = alignment,
            ) {
                if (icon != null) {
                    Icon(
                        imageVector = icon,
                        contentDescription = null,
                        tint = iconTint,
                    )
                }
            }
        },
    ) {
        content()
    }
}

internal fun formatUnreadBadgeCount(unreadCount: Int): String? = when {
    unreadCount <= 1 -> null
    unreadCount > 99 -> "99+"
    else -> unreadCount.toString()
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun ConversationRow(
    conversation: Conversation,
    isSelectionMode: Boolean,
    isSelected: Boolean,
    showOtpCopyButton: Boolean,
    onClick: () -> Unit,
    onLongClick: () -> Unit,
    onCopyOtp: (String) -> Unit,
) {
    val isDark = LocalMessagesExtraColors.current.isDark
    val isPhoneOnly = remember(conversation.senderName) {
        conversation.senderName.none { it.isLetter() } &&
            conversation.senderName.count { it.isDigit() } >= 7
    }
    val rowBg by animateColorAsState(
        targetValue = if (isSelected) {
            MaterialTheme.colorScheme.primaryContainer.copy(alpha = if (isDark) 0.58f else 0.72f)
        } else {
            Color.Transparent
        },
        animationSpec = spring(),
        label = "row_select_bg",
    )
    val selectedStateLabel = stringResource(
        if (isSelected) R.string.selection_selected_state else R.string.selection_not_selected_state
    )

    Box(
        modifier = Modifier
            .fillMaxWidth()
            .background(rowBg),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .testTag("conversation_row_${conversation.id}")
                .semantics {
                    if (isSelectionMode) {
                        selected = isSelected
                        stateDescription = selectedStateLabel
                    }
                }
                .combinedClickable(
                    onClick = onClick,
                    onLongClick = onLongClick,
                )
                .heightIn(min = 72.dp)
                .padding(horizontal = 16.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            if (isSelected) {
                Box(
                    modifier = Modifier
                        .size(44.dp)
                        .clip(CircleShape)
                        .background(MaterialTheme.colorScheme.primary)
                        .testTag("selected_avatar_${conversation.id}"),
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Check,
                        contentDescription = selectedStateLabel,
                        tint = Color.White,
                        modifier = Modifier.size(24.dp),
                    )
                }
            } else {
                SenderAvatar(
                    initial = conversation.avatarInitial,
                    colorIndex = conversation.avatarColorIndex,
                    size = 44.dp,
                    isPhoneNumberOnly = isPhoneOnly,
                )
            }

            Spacer(modifier = Modifier.width(14.dp))

            Column(modifier = Modifier.weight(1f)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        text = conversation.senderName,
                        style = MaterialTheme.typography.titleMedium.copy(
                            fontWeight = if (conversation.unreadCount > 0) FontWeight.Bold else FontWeight.SemiBold,
                            textDirection = TextDirection.Content,
                        ),
                        color = MaterialTheme.colorScheme.onSurface,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f),
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    if (conversation.isPinned) {
                        Icon(
                            imageVector = Icons.Rounded.PushPin,
                            contentDescription = stringResource(R.string.pin_action),
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier
                                .size(14.dp)
                                .testTag("pinned_badge_${conversation.id}"),
                        )
                        Spacer(modifier = Modifier.width(4.dp))
                    }
                    if (conversation.isStarred) {
                        Icon(
                            imageVector = Icons.Rounded.Star,
                            contentDescription = stringResource(R.string.drawer_starred),
                            tint = MaterialTheme.colorScheme.secondary,
                            modifier = Modifier.size(14.dp),
                        )
                        Spacer(modifier = Modifier.width(4.dp))
                    }
                    Text(
                        text = conversation.timestampLabel,
                        style = MaterialTheme.typography.bodySmall.copy(
                            fontWeight = if (conversation.unreadCount > 0) FontWeight.SemiBold else FontWeight.Normal,
                            textDirection = TextDirection.Ltr,
                        ),
                        color = if (conversation.unreadCount > 0) {
                            MaterialTheme.colorScheme.primary
                        } else {
                            MaterialTheme.colorScheme.onSurfaceVariant
                        },
                        maxLines = 1,
                    )
                }

                Spacer(modifier = Modifier.height(3.dp))

                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        text = conversation.preview,
                        style = MaterialTheme.typography.bodyMedium.copy(
                            fontWeight = if (conversation.unreadCount > 0) FontWeight.Medium else FontWeight.Normal,
                            textDirection = TextDirection.Content,
                        ),
                        color = if (conversation.unreadCount > 0) {
                            MaterialTheme.colorScheme.onSurface.copy(alpha = 0.88f)
                        } else {
                            MaterialTheme.colorScheme.onSurfaceVariant
                        },
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f),
                    )
                    if (conversation.unreadCount > 0) {
                        Spacer(modifier = Modifier.width(10.dp))
                        val badgeText = formatUnreadBadgeCount(conversation.unreadCount)
                        if (badgeText != null) {
                            val unreadCd = stringResource(R.string.unread_messages_cd, conversation.unreadCount)
                            Box(
                                modifier = Modifier
                                    .heightIn(min = 20.dp)
                                    .widthIn(min = 20.dp)
                                    .clip(CircleShape)
                                    .background(MaterialTheme.colorScheme.primary)
                                    .padding(horizontal = 6.dp, vertical = 1.dp)
                                    .testTag("unread_badge_${conversation.id}")
                                    .semantics { contentDescription = unreadCd },
                                contentAlignment = Alignment.Center,
                            ) {
                                Text(
                                    text = badgeText,
                                    color = Color.White,
                                    style = MaterialTheme.typography.labelSmall.copy(
                                        fontSize = 11.sp,
                                        fontWeight = FontWeight.Bold,
                                    ),
                                    maxLines = 1,
                                    softWrap = false,
                                )
                            }
                        } else {
                            val unreadCd = stringResource(R.string.unread_message_cd)
                            Box(
                                modifier = Modifier
                                    .size(9.dp)
                                    .clip(CircleShape)
                                    .background(MaterialTheme.colorScheme.primary)
                                    .testTag("unread_dot_${conversation.id}")
                                    .semantics { contentDescription = unreadCd },
                            )
                        }
                    }
                }

                if (showOtpCopyButton && !conversation.otpCode.isNullOrBlank()) {
                    Spacer(modifier = Modifier.height(4.dp))
                    Row(
                        modifier = Modifier
                            .testTag("copy_otp_button_${conversation.id}")
                            .minimumInteractiveComponentSize()
                            .clip(RoundedCornerShape(10.dp))
                            .combinedClickable(
                                onClick = { onCopyOtp(conversation.otpCode) },
                            )
                            .padding(horizontal = 4.dp, vertical = 6.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.ContentCopy,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.secondary,
                            modifier = Modifier.size(16.dp),
                        )
                        Text(
                            text = stringResource(R.string.copy_otp),
                            style = MaterialTheme.typography.labelLarge,
                            color = MaterialTheme.colorScheme.secondary,
                        )
                    }
                }
                if (conversation.isManualCategory) {
                    Spacer(modifier = Modifier.height(2.dp))
                    Text(
                        text = "${stringResource(categoryLabelRes(conversation.category))} · ${stringResource(R.string.manual_category_badge)}",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.8f),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }
        }
    }
}

/**
 * Shown strictly while real on-device SMS conversations are loading.
 * Disappears immediately once loading finishes or fails.
 */
@Composable
private fun InboxLoadingSkeletonList(
    modifier: Modifier = Modifier,
) {
    val barColor = MaterialTheme.colorScheme.surfaceContainerHigh
    val loadingCd = stringResource(R.string.loading_sms_label)
    Column(
        modifier = modifier
            .padding(top = 8.dp)
            .semantics { contentDescription = loadingCd },
    ) {
        repeat(6) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = 72.dp)
                    .padding(horizontal = 16.dp, vertical = 12.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Box(
                    modifier = Modifier
                        .size(44.dp)
                        .clip(CircleShape)
                        .background(barColor),
                )
                Spacer(modifier = Modifier.width(14.dp))
                Column(
                    modifier = Modifier.weight(1f),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth(0.55f)
                            .height(14.dp)
                            .clip(RoundedCornerShape(4.dp))
                            .background(barColor),
                    )
                    Box(
                        modifier = Modifier
                            .fillMaxWidth(0.85f)
                            .height(12.dp)
                            .clip(RoundedCornerShape(4.dp))
                            .background(barColor.copy(alpha = 0.7f)),
                    )
                }
                Spacer(modifier = Modifier.width(12.dp))
                Box(
                    modifier = Modifier
                        .width(48.dp)
                        .height(18.dp)
                        .clip(RoundedCornerShape(6.dp))
                        .background(barColor),
                )
            }
        }
    }
}

@Composable
private fun CategoryHintStrip(
    text: String,
    modifier: Modifier = Modifier,
) {
    Surface(
        modifier = modifier.fillMaxWidth(),
        shape = RoundedCornerShape(12.dp),
        color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.45f),
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Icon(
                imageVector = Icons.Rounded.PrivacyTip,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.onPrimaryContainer,
                modifier = Modifier.size(16.dp),
            )
            Text(
                text = text,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onPrimaryContainer,
            )
        }
    }
}

@Composable
private fun SmsErrorState(
    errorDetail: String,
    onRetry: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Column(
        modifier = modifier
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 32.dp)
            .padding(bottom = 128.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center,
    ) {
        Icon(
            imageVector = Icons.Outlined.ErrorOutline,
            contentDescription = null,
            tint = MaterialTheme.colorScheme.error,
            modifier = Modifier.size(48.dp),
        )
        Spacer(modifier = Modifier.height(12.dp))
        Text(
            text = stringResource(R.string.sms_load_error_title),
            style = MaterialTheme.typography.titleLarge,
            color = MaterialTheme.colorScheme.onSurface,
            textAlign = TextAlign.Center,
        )
        Spacer(modifier = Modifier.height(6.dp))
        Text(
            text = errorDetail,
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            textAlign = TextAlign.Center,
        )
        Spacer(modifier = Modifier.height(18.dp))
        Button(
            onClick = onRetry,
            modifier = Modifier.testTag("sms_error_retry_button"),
        ) {
            Text(stringResource(R.string.retry_action))
        }
    }
}

@Composable
private fun OffersEmptyState(
    showAd: Boolean,
    adUnavailable: Boolean,
    modifier: Modifier = Modifier,
) {
    Column(
        modifier = modifier
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 24.dp)
            .padding(top = 16.dp, bottom = 128.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center,
    ) {
        Image(
            painter = painterResource(id = R.drawable.img_empty_offers_1797958675675),
            contentDescription = stringResource(R.string.empty_offers_message),
            modifier = Modifier
                .size(196.dp)
                .clip(RoundedCornerShape(24.dp)),
            contentScale = ContentScale.Crop,
        )
        Spacer(modifier = Modifier.height(12.dp))
        Text(
            text = stringResource(R.string.empty_offers_message),
            style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Normal),
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            textAlign = TextAlign.Center,
        )
        
    }
}

@Composable
private fun GenericCategoryEmptyState(
    category: MessageCategory,
    modifier: Modifier = Modifier,
) {
    val label = stringResource(categoryLabelRes(category))
    val icon = when (category) {
        MessageCategory.PERSONAL -> Icons.Rounded.Forum
        MessageCategory.TRANSACTIONS -> Icons.Rounded.AccountBalanceWallet
        MessageCategory.OTPS -> Icons.Rounded.Password
        MessageCategory.OFFERS -> Icons.Rounded.LocalOffer
        else -> Icons.Rounded.Forum
    }
    val subtitleRes = when (category) {
        MessageCategory.PERSONAL -> R.string.empty_personal_subtitle
        MessageCategory.TRANSACTIONS -> R.string.empty_transactions_subtitle
        MessageCategory.OTPS -> R.string.empty_otps_subtitle
        else -> R.string.empty_category_subtitle
    }
    Column(
        modifier = modifier
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 32.dp)
            .padding(bottom = 128.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center,
    ) {
        Box(
            modifier = Modifier
                .size(104.dp)
                .clip(CircleShape)
                .background(MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.7f)),
            contentAlignment = Alignment.Center,
        ) {
            Box(
                modifier = Modifier
                    .size(72.dp)
                    .clip(CircleShape)
                    .background(MaterialTheme.colorScheme.primary.copy(alpha = 0.18f)),
                contentAlignment = Alignment.Center,
            ) {
                Icon(
                    imageVector = icon,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.size(36.dp),
                )
            }
        }
        Spacer(modifier = Modifier.height(16.dp))
        Text(
            text = label,
            style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.SemiBold),
            color = MaterialTheme.colorScheme.onSurface,
            textAlign = TextAlign.Center,
        )
        Spacer(modifier = Modifier.height(8.dp))
        Text(
            text = stringResource(subtitleRes),
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            textAlign = TextAlign.Center,
        )
    }
}

@Composable
private fun SearchEmptyState(modifier: Modifier = Modifier) {
    Column(
        modifier = modifier
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 32.dp)
            .padding(bottom = 128.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center,
    ) {
        Icon(
            imageVector = Icons.Rounded.SearchOff,
            contentDescription = null,
            tint = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.size(48.dp),
        )
        Spacer(modifier = Modifier.height(12.dp))
        Text(
            text = stringResource(R.string.empty_search_title),
            style = MaterialTheme.typography.titleMedium,
            color = MaterialTheme.colorScheme.onSurface,
            textAlign = TextAlign.Center,
        )
        Spacer(modifier = Modifier.height(6.dp))
        Text(
            text = stringResource(R.string.empty_search_subtitle),
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            textAlign = TextAlign.Center,
        )
    }
}

@Composable
private fun RealInboxEmptyState(
    modifier: Modifier = Modifier,
) {
    Column(
        modifier = modifier
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 32.dp)
            .padding(bottom = 128.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center,
    ) {
        Image(
            painter = painterResource(id = R.drawable.img_empty_inbox_envelope),
            contentDescription = stringResource(R.string.empty_inbox_title),
            modifier = Modifier.size(140.dp),
            contentScale = ContentScale.Fit,
        )
        Spacer(modifier = Modifier.height(12.dp))
        Text(
            text = stringResource(R.string.empty_inbox_title),
            style = MaterialTheme.typography.titleLarge,
            color = MaterialTheme.colorScheme.onSurface,
            textAlign = TextAlign.Center,
        )
        Spacer(modifier = Modifier.height(8.dp))
        Text(
            text = stringResource(R.string.empty_inbox_subtitle),
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            textAlign = TextAlign.Center,
        )
    }
}
