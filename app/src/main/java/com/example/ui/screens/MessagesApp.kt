package com.example.ui.screens

import android.Manifest
import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.os.PersistableBundle
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.Crossfade
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.isImeVisible
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.DrawerValue
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.FloatingActionButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalNavigationDrawer
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberDrawerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.BuildConfig
import com.example.R
import com.example.ads.AdManager
import com.example.ads.AdPlacement
import com.example.ads.AnchoredAdaptiveBanner
import com.example.data.PreferencesStore
import com.example.model.AppScreen
import com.example.model.AppTab
import com.example.model.MessageCategory
import com.example.model.OnboardingStep
import com.example.sms.DefaultSmsHelper
import com.example.ui.components.FloatingBottomNavBar
import com.example.ui.components.HelpAndFeedbackDialog
import com.example.ui.components.MarkAllReadConfirmDialog
import com.example.ui.components.MessagesNavigationDrawerSheet
import com.example.ui.components.RemoveAdsInfoDialog
import com.example.ui.components.SideNavigationRail
import androidx.lifecycle.viewmodel.compose.viewModel
import com.example.backup.BackupViewModel
import com.example.viewmodel.AiChatViewModel
import com.example.viewmodel.MessagesViewModel
import kotlinx.coroutines.launch

@Composable
fun MessagesApp(
    messagesViewModel: MessagesViewModel,
    aiChatViewModel: AiChatViewModel,
) {
    val uiState by messagesViewModel.uiState.collectAsStateWithLifecycle()
    val aiUiState by aiChatViewModel.uiState.collectAsStateWithLifecycle()
    val personalOccasions by messagesViewModel.personalOccasions.collectAsStateWithLifecycle()
    val engagementStats by messagesViewModel.engagementStats.collectAsStateWithLifecycle()
    val backupViewModel: BackupViewModel = viewModel()
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current
    LaunchedEffect(uiState.onboardingStep) {
        if (uiState.onboardingStep == OnboardingStep.DONE) {
            AdManager.activityFrom(context)?.let { AdManager.requestConsent(it) }
        }
    }
    LaunchedEffect(uiState.onboardingStep, uiState.screen, uiState.selectedTab) {
        val screenName = when (uiState.onboardingStep) {
            OnboardingStep.SPLASH -> "splash"
            OnboardingStep.WELCOME -> "welcome"
            OnboardingStep.DEFAULT_SMS_SETUP ->
                if (uiState.screen is AppScreen.LanguageSettings) "language_settings" else "default_sms_setup"
            OnboardingStep.LANGUAGE_SELECTION -> "language_onboarding"
            OnboardingStep.DONE -> when (uiState.screen) {
                is AppScreen.Home -> when (uiState.selectedTab) {
                    AppTab.INBOX -> "inbox"
                    AppTab.AI_CHAT -> "ai_chat"
                    AppTab.CALLS -> "calls"
                }
                is AppScreen.ConversationDetail -> "conversation_detail"
                is AppScreen.Archived -> "archived"
                is AppScreen.Scheduled -> "scheduled"
                is AppScreen.Starred -> "starred"
                is AppScreen.BlockAndSpam -> "block_and_spam"
                is AppScreen.BlockedNumbers -> "blocked_numbers"
                is AppScreen.BackupRestore -> "backup_restore"
                is AppScreen.Menu -> "menu"
                is AppScreen.ThemeMode -> "theme_mode"
                is AppScreen.Settings -> "settings"
                is AppScreen.NotificationSettings -> "notification_settings"
                is AppScreen.LanguageSettings -> "language_settings"
            }
        }
        com.example.analytics.AppAnalytics.logScreenView(context, screenName)
    }
    val scope = rememberCoroutineScope()
    val snackbarHostState = remember { SnackbarHostState() }

    var showMarkAllReadDialog by remember { mutableStateOf(false) }
    var showRemoveAdsDialog by remember { mutableStateOf(false) }
    var showHelpFeedbackDialog by remember { mutableStateOf(false) }
    var showPromoInfoTitleRes by remember { mutableStateOf<Int?>(null) }
    var isInboxSelectionMode by remember { mutableStateOf(false) }
    var homeBannerLoaded by remember { mutableStateOf(false) }
    var homeBannerFailed by remember { mutableStateOf(false) }
    var floatingNavBarHeightPx by remember { mutableIntStateOf(0) }
    val drawerState = rememberDrawerState(initialValue = DrawerValue.Closed)

    val isEligibleForAppOpen by rememberUpdatedState(
        uiState.onboardingStep == OnboardingStep.DONE &&
            uiState.screen is AppScreen.Home &&
            uiState.selectedTab == AppTab.INBOX &&
            !isInboxSelectionMode &&
            !drawerState.isOpen &&
            !uiState.showNewMessageDialog,
    )

    DisposableEffect(lifecycleOwner) {
        var returnedFromBackground = false
        var wasStoppedForAd = false
        val observer = LifecycleEventObserver { _, event ->
            when (event) {
                Lifecycle.Event.ON_STOP -> {
                    wasStoppedForAd = AdManager.isFullscreenAdShowing
                    if (!wasStoppedForAd) {
                        returnedFromBackground = true
                    }
                }
                Lifecycle.Event.ON_RESUME -> {
                    if (returnedFromBackground && !wasStoppedForAd && isEligibleForAppOpen) {
                        returnedFromBackground = false
                        val activity = AdManager.activityFrom(context)
                        activity?.window?.decorView?.post {
                            if (!activity.isFinishing && !activity.isDestroyed && isEligibleForAppOpen) {
                                AdManager.maybeShowAppOpen(activity, isEligible = true)
                            }
                        }
                    } else {
                        returnedFromBackground = false
                        wasStoppedForAd = false
                    }
                }
                else -> Unit
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }

    LaunchedEffect(uiState.preferences.cloudGeminiEnabled) {
        aiChatViewModel.syncCloudGeminiEnabled(uiState.preferences.cloudGeminiEnabled)
    }

    val otpCopiedText = stringResource(R.string.otp_copied_confirmation)
    val copiedLocallyText = stringResource(R.string.copied_locally_confirmation)
    val roleUnavailableText = stringResource(R.string.default_sms_declined_body)
    val deletedNoticeText = stringResource(R.string.conversation_deleted_notice)
    val deleteFailedText = stringResource(R.string.conversation_delete_failed)
    val cloudEnabledText = stringResource(R.string.ai_cloud_enabled_notice)
    val cloudDisabledText = stringResource(R.string.ai_cloud_disabled_notice)
    val noUnreadText = stringResource(R.string.mark_all_read_none)
    val markedReadFailedText = stringResource(R.string.mark_all_read_failed)
    val storeUnavailableText = stringResource(R.string.rate_app_unavailable)
    val feedbackChooserTitle = stringResource(R.string.send_feedback_action)
    val archivedNoticeText = stringResource(R.string.conversation_archived_notice)
    val unarchivedNoticeText = stringResource(R.string.conversation_unarchived_notice)
    val blockedNoticeText = stringResource(R.string.sender_blocked_notice)
    val unblockedNoticeText = stringResource(R.string.sender_unblocked_notice)
    val scheduledSentText = stringResource(R.string.scheduled_sent_notice)
    val scheduledSendFailedText = stringResource(R.string.scheduled_send_failed)

    fun showToastMessage(msg: String) {
        scope.launch {
            snackbarHostState.showSnackbar(msg)
        }
    }

    val smsPermissionsLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestMultiplePermissions(),
    ) {
        messagesViewModel.refreshDefaultSmsState(fromRoleResult = true)
    }

    val smsRoleLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.StartActivityForResult(),
    ) {
        val isDefault = DefaultSmsHelper.isDefaultSmsApp(context)
        val hasRead = DefaultSmsHelper.hasReadSmsPermission(context)
        val hasSend = DefaultSmsHelper.hasSendSmsPermission(context)
        if (isDefault && (!hasRead || !hasSend)) {
            smsPermissionsLauncher.launch(
                arrayOf(Manifest.permission.READ_SMS, Manifest.permission.SEND_SMS),
            )
        } else {
            messagesViewModel.refreshDefaultSmsState(fromRoleResult = true)
        }
    }

    fun launchRealDefaultSmsFlow() {
        val isDefault = DefaultSmsHelper.isDefaultSmsApp(context)
        val hasRead = DefaultSmsHelper.hasReadSmsPermission(context)
        val hasSend = DefaultSmsHelper.hasSendSmsPermission(context)
        if (!isDefault) {
            val intent = DefaultSmsHelper.createRoleRequestIntent(context)
            if (intent != null) {
                smsRoleLauncher.launch(intent)
            } else {
                messagesViewModel.onRoleOrPermissionDeclined()
                showToastMessage(roleUnavailableText)
            }
        } else if (!hasRead || !hasSend) {
            smsPermissionsLauncher.launch(
                arrayOf(Manifest.permission.READ_SMS, Manifest.permission.SEND_SMS),
            )
        } else {
            messagesViewModel.refreshDefaultSmsState()
        }
    }

    fun copyTextLocally(text: String, confirmation: String, sensitive: Boolean = false) {
        val clipboard = context.getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager
        if (clipboard != null) {
            val clip = ClipData.newPlainText(if (sensitive) "OTP" else "Message", text)
            if (sensitive && Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                clip.description.extras = PersistableBundle().apply {
                    putBoolean("android.content.extra.IS_SENSITIVE", true)
                }
            }
            clipboard.setPrimaryClip(clip)
            showToastMessage(confirmation)
        }
    }

    fun copyOtpLocally(code: String) = copyTextLocally(code, otpCopiedText, sensitive = true)

    fun handleDeleteConversation(conversationId: String) {
        messagesViewModel.deleteConversation(conversationId) { success ->
            showToastMessage(if (success) deletedNoticeText else deleteFailedText)
        }
    }

    fun openNeutralRateApp() {
        val pkg = context.packageName
        val marketIntent = Intent(Intent.ACTION_VIEW, Uri.parse("market://details?id=$pkg"))
        val webIntent = Intent(Intent.ACTION_VIEW, Uri.parse("https://play.google.com/store/apps/details?id=$pkg"))
        try {
            context.startActivity(marketIntent)
        } catch (_: Exception) {
            try {
                context.startActivity(webIntent)
            } catch (_: Exception) {
                showToastMessage(storeUnavailableText)
            }
        }
    }

    fun shareFeedbackDraft() {
        val info = "Messages feedback\nApp version: ${BuildConfig.VERSION_NAME}\nAndroid SDK: ${Build.VERSION.SDK_INT}\n"
        val intent = Intent(Intent.ACTION_SEND).apply {
            type = "text/plain"
            putExtra(Intent.EXTRA_SUBJECT, "Messages App Feedback")
            putExtra(Intent.EXTRA_TEXT, info)
        }
        try {
            context.startActivity(Intent.createChooser(intent, feedbackChooserTitle))
        } catch (_: Exception) {
            showToastMessage(storeUnavailableText)
        }
    }

    val totalUnreadCount = remember(uiState.conversations) {
        uiState.conversations.sumOf { it.unreadCount }
    }
    val archivedCount = remember(uiState.conversations) {
        uiState.conversations.count { it.isArchived }
    }
    val starredCount = remember(uiState.conversations) {
        uiState.conversations.count { it.isStarred } +
            uiState.conversations.sumOf { conv -> conv.messages.count { it.isStarred } }
    }

    @OptIn(ExperimentalLayoutApi::class)
    val imeVisible = WindowInsets.isImeVisible
    BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
        val isExpanded = maxWidth >= 840.dp
        val isSmallPhone = maxWidth < 360.dp
        val measuredNavBarHeightDp = with(LocalDensity.current) { floatingNavBarHeightPx.toDp() }
        val canShowHomeBottomBanner = !isExpanded &&
            !isInboxSelectionMode &&
            !imeVisible &&
            maxHeight >= 640.dp &&
            uiState.selectedTab == AppTab.INBOX &&
            uiState.selectedCategory != MessageCategory.PERSONAL

        val showStableHomeBannerSlot = canShowHomeBottomBanner && AdManager.adsReady && !homeBannerFailed

        LaunchedEffect(canShowHomeBottomBanner, AdManager.adsReady) {
            if (!canShowHomeBottomBanner || !AdManager.adsReady) {
                homeBannerLoaded = false
                homeBannerFailed = false
            }
        }

        Box(modifier = Modifier.fillMaxSize()) {
            when (uiState.onboardingStep) {
                OnboardingStep.SPLASH -> {
                    SplashScreen(
                        onFinished = messagesViewModel::finishSplash,
                    )
                }

                OnboardingStep.WELCOME -> {
                    WelcomeScreen(
                        onContinue = messagesViewModel::continueFromWelcome,
                    )
                }

                OnboardingStep.DEFAULT_SMS_SETUP -> {
                    if (uiState.screen is AppScreen.LanguageSettings) {
                        LanguageSelectionScreen(
                            selectedLanguage = uiState.preferences.language,
                            onLanguageSelected = messagesViewModel::updateLanguage,
                            onDone = messagesViewModel::navigateHome,
                            onBack = messagesViewModel::navigateHome,
                        )
                    } else {
                        DefaultSmsSetupScreen(
                            roleDeclined = uiState.roleDeclined,
                            onRequestSystemRole = ::launchRealDefaultSmsFlow,
                            onOpenLanguage = messagesViewModel::openLanguageSettings,
                        )
                    }
                }

                OnboardingStep.LANGUAGE_SELECTION -> {
                    LanguageSelectionScreen(
                        selectedLanguage = uiState.preferences.language,
                        onLanguageSelected = messagesViewModel::updateLanguage,
                        onDone = messagesViewModel::completeLanguageOnboarding,
                    )
                }

                OnboardingStep.DONE -> {
                    LaunchedEffect(uiState.screen) {
                        if (uiState.screen is AppScreen.Menu) {
                            messagesViewModel.navigateHome()
                            drawerState.open()
                        }
                    }

                    BackHandler(enabled = drawerState.isOpen) {
                        scope.launch { drawerState.close() }
                    }

                    ModalNavigationDrawer(
                        drawerState = drawerState,
                        gesturesEnabled = uiState.screen is AppScreen.Home && !isInboxSelectionMode,
                        drawerContent = {
                            MessagesNavigationDrawerSheet(
                                currentScreen = uiState.screen,
                                selectedTab = uiState.selectedTab,
                                isCompactWidth = !isExpanded,
                                onSelectMessages = {
                                    scope.launch { drawerState.close() }
                                    messagesViewModel.selectTab(AppTab.INBOX)
                                    messagesViewModel.navigateHome()
                                },
                                onSelectArchived = {
                                    scope.launch { drawerState.close() }
                                    messagesViewModel.openArchived()
                                },
                                onSelectScheduled = {
                                    scope.launch { drawerState.close() }
                                    messagesViewModel.openScheduled()
                                },
                                onSelectStarred = {
                                    scope.launch { drawerState.close() }
                                    messagesViewModel.openStarred()
                                },
                                onSelectMarkAllRead = {
                                    scope.launch { drawerState.close() }
                                    if (totalUnreadCount == 0) {
                                        showToastMessage(noUnreadText)
                                    } else {
                                        showMarkAllReadDialog = true
                                    }
                                },
                                onSelectBlockAndSpam = {
                                    scope.launch { drawerState.close() }
                                    messagesViewModel.openBlockAndSpam()
                                },
                                onSelectBlockedNumbers = {
                                    scope.launch { drawerState.close() }
                                    messagesViewModel.openBlockedNumbers()
                                },
                                onSelectThemeMode = {
                                    scope.launch { drawerState.close() }
                                    messagesViewModel.openThemeMode()
                                },
                                onSelectAppLanguage = {
                                    scope.launch { drawerState.close() }
                                    messagesViewModel.openLanguageSettings()
                                },
                                onSelectBackupRestore = {
                                    scope.launch { drawerState.close() }
                                    messagesViewModel.openBackupRestore()
                                },
                                onSelectSettings = {
                                    scope.launch { drawerState.close() }
                                    messagesViewModel.openSettings()
                                },
                                onSelectRemoveAdsInfo = {
                                    scope.launch { drawerState.close() }
                                    showRemoveAdsDialog = true
                                },
                                onSelectPlayGame = {
                                    scope.launch { drawerState.close() }
                                    showPromoInfoTitleRes = R.string.menu_play_game
                                },
                                onSelectHelpFeedback = {
                                    scope.launch { drawerState.close() }
                                    showHelpFeedbackDialog = true
                                },
                                onSelectRateApp = {
                                    scope.launch { drawerState.close() }
                                    openNeutralRateApp()
                                },
                                onSelectMoreApps = {
                                    scope.launch { drawerState.close() }
                                    showPromoInfoTitleRes = R.string.menu_more_app_ad
                                },
                            )
                        },
                    ) {
                        Crossfade(
                            targetState = uiState.screen,
                            label = "screen_transition",
                        ) { screen ->
                            when (screen) {
                                is AppScreen.Home -> {
                                    Column(modifier = Modifier.fillMaxSize()) {
                                        Row(modifier = Modifier.weight(1f)) {
                                            if (isExpanded) {
                                                SideNavigationRail(
                                                    selectedTab = uiState.selectedTab,
                                                    onTabSelected = messagesViewModel::selectTab,
                                                )
                                            }

                                            Box(modifier = Modifier.weight(1f)) {
                                                when (uiState.selectedTab) {
                                                    AppTab.INBOX -> InboxScreen(
                                                        uiState = uiState,
                                                        onOpenMenu = { scope.launch { drawerState.open() } },
                                                        onOpenSettings = messagesViewModel::openSettings,
                                                    onSearchQueryChange = messagesViewModel::updateSearchQuery,
                                                    onCategorySelected = messagesViewModel::selectCategory,
                                                    onConversationClick = messagesViewModel::openConversation,
                                                    onCopyOtp = ::copyOtpLocally,
                                                    onChangeCategory = messagesViewModel::setConversationCategory,
                                                    onTogglePin = { id, pin ->
                                                        messagesViewModel.setConversationPinned(id, pin)
                                                        showToastMessage(
                                                            context.getString(
                                                                if (pin) R.string.pinned_notice else R.string.unpinned_notice,
                                                                1,
                                                            )
                                                        )
                                                    },
                                                    onToggleArchive = { id, archive ->
                                                        messagesViewModel.setConversationArchived(id, archive)
                                                        showToastMessage(
                                                            if (archive) archivedNoticeText else unarchivedNoticeText
                                                        )
                                                    },
                                                    onToggleStar = messagesViewModel::setConversationStarred,
                                                    onDeleteConversation = ::handleDeleteConversation,
                                                    onPinSelected = { ids, pin ->
                                                        messagesViewModel.setConversationsPinned(ids, pin)
                                                        showToastMessage(
                                                            context.getString(
                                                                if (pin) R.string.pinned_notice else R.string.unpinned_notice,
                                                                ids.size,
                                                            )
                                                        )
                                                    },
                                                    onArchiveSelected = { ids ->
                                                        messagesViewModel.setConversationsArchived(ids, true)
                                                        showToastMessage(
                                                            context.getString(R.string.archived_multiple_notice, ids.size)
                                                        )
                                                    },
                                                    onStarSelected = { ids, star ->
                                                        messagesViewModel.setConversationsStarred(ids, star)
                                                        showToastMessage(
                                                            context.getString(
                                                                if (star) R.string.starred_multiple_notice else R.string.unstarred_multiple_notice,
                                                                ids.size,
                                                            )
                                                        )
                                                    },
                                                    onMarkSelectedRead = { ids ->
                                                        messagesViewModel.markConversationsAsRead(ids) { result ->
                                                            result.onSuccess { count ->
                                                                showToastMessage(
                                                                    context.getString(R.string.marked_selected_read_notice, count)
                                                                )
                                                            }.onFailure {
                                                                showToastMessage(
                                                                    context.getString(R.string.marked_selected_read_failed)
                                                                )
                                                            }
                                                        }
                                                    },
                                                    onBlockSelected = { ids ->
                                                        val blockedCount = messagesViewModel.blockConversations(ids)
                                                        showToastMessage(
                                                            context.getString(R.string.blocked_multiple_notice, blockedCount)
                                                        )
                                                    },
                                                    onDeleteSelected = { ids, onComplete ->
                                                        messagesViewModel.deleteConversations(ids) { deleted, failed, error ->
                                                            onComplete()
                                                            if (failed == 0) {
                                                                showToastMessage(
                                                                    context.getString(R.string.deleted_multiple_notice, deleted)
                                                                )
                                                            } else {
                                                                val reason = error ?: context.getString(R.string.delete_permission_error)
                                                                showToastMessage(
                                                                    context.getString(R.string.deleted_partial_notice, deleted, failed, reason)
                                                                )
                                                            }
                                                        }
                                                    },
                                                    onRetryLoadSms = messagesViewModel::loadRealSms,
                                                    onSelectionModeChange = { active -> isInboxSelectionMode = active },
                                                    onOpenRemoveAds = { showRemoveAdsDialog = true },
                                                    bottomBannerLoaded = homeBannerLoaded,
                                                    isExpanded = isExpanded,
                                                    bottomOverlayPadding = if (!isExpanded && !isInboxSelectionMode) {
                                                        measuredNavBarHeightDp
                                                    } else {
                                                        0.dp
                                                    },
                                                )

                                                AppTab.AI_CHAT -> AiChatScreen(
                                                    uiState = aiUiState,
                                                    cloudGeminiEnabled = uiState.preferences.cloudGeminiEnabled,
                                                    hasAcknowledgedPrivacy = uiState.preferences.hasAcknowledgedAiPrivacy,
                                                    onAcknowledgePrivacy = messagesViewModel::acknowledgeAiPrivacy,
                                                    onEnableCloudGemini = {
                                                        messagesViewModel.setCloudGeminiEnabled(true)
                                                        showToastMessage(cloudEnabledText)
                                                    },
                                                    onDisableCloudGemini = {
                                                        messagesViewModel.setCloudGeminiEnabled(false)
                                                        showToastMessage(cloudDisabledText)
                                                    },
                                                    onRecheckOnDeviceAi = aiChatViewModel::checkOnDeviceAvailability,
                                                    onDownloadOnDeviceAi = aiChatViewModel::downloadGeminiNano,
                                                    onSelectPhoto = aiChatViewModel::selectSinglePhoto,
                                                    onClearPhoto = aiChatViewModel::clearSelectedPhoto,
                                                    onCopySmartText = { text ->
                                                        copyTextLocally(text, copiedLocallyText, sensitive = false)
                                                    },
                                                    onSendPrompt = aiChatViewModel::sendPrompt,
                                                    onClearChat = aiChatViewModel::clearChat,
                                                    isExpanded = isExpanded,
                                                    bottomOverlayPadding = with(LocalDensity.current) {
                                                        floatingNavBarHeightPx.toDp()
                                                    },
                                                )

                                                AppTab.CALLS -> CallsScreen(
                                                    onOpenMenu = { scope.launch { drawerState.open() } },
                                                    onOpenRemoveAds = { showRemoveAdsDialog = true },
                                                    onShowMessage = ::showToastMessage,
                                                )
                                            }

                                                if (uiState.selectedTab == AppTab.INBOX) {
                                                    val fabSize = if (isSmallPhone) 56.dp else 58.dp
                                                    val fabGlyphSize = if (isSmallPhone) 28.dp else 30.dp
                                                    val hasMeasuredNavBar = !isExpanded &&
                                                        !isInboxSelectionMode &&
                                                        measuredNavBarHeightDp > 0.dp
                                                    val applyFabNavInset = !showStableHomeBannerSlot && !hasMeasuredNavBar
                                                    val fabBottomPadding = when {
                                                        isExpanded || isInboxSelectionMode -> 24.dp
                                                        hasMeasuredNavBar -> measuredNavBarHeightDp + 14.dp
                                                        else -> 96.dp
                                                    }
                                                    FloatingActionButton(
                                                        onClick = { messagesViewModel.openNewMessageDialog() },
                                                        shape = RoundedCornerShape(18.dp),
                                                        containerColor = MaterialTheme.colorScheme.primary,
                                                        contentColor = Color.White,
                                                        elevation = FloatingActionButtonDefaults.elevation(
                                                            defaultElevation = 6.dp,
                                                        ),
                                                        modifier = Modifier
                                                            .align(Alignment.BottomEnd)
                                                            .then(if (applyFabNavInset) Modifier.navigationBarsPadding() else Modifier)
                                                            .padding(
                                                                end = 20.dp,
                                                                bottom = fabBottomPadding,
                                                            )
                                                            .size(fabSize)
                                                            .testTag("compose_fab"),
                                                    ) {
                                                        Icon(
                                                            painter = painterResource(id = R.drawable.ic_compose_messaflow_v3),
                                                            contentDescription = stringResource(R.string.compose_new_message),
                                                            tint = Color.Unspecified,
                                                            modifier = Modifier.size(fabGlyphSize),
                                                        )
                                                    }
                                                }

                                                val hideBottomNavForAiIme = imeVisible && uiState.selectedTab == AppTab.AI_CHAT
                                                if (!isExpanded && !isInboxSelectionMode && !hideBottomNavForAiIme) {
                                                    FloatingBottomNavBar(
                                                        selectedTab = uiState.selectedTab,
                                                        onTabSelected = messagesViewModel::selectTab,
                                                        applyNavigationBarsPadding = !showStableHomeBannerSlot,
                                                        modifier = Modifier
                                                            .align(Alignment.BottomCenter)
                                                            .onSizeChanged { size ->
                                                                floatingNavBarHeightPx = size.height
                                                            },
                                                    )
                                                }
                                            }
                                        }

                                        if (canShowHomeBottomBanner) {
                                            AnchoredAdaptiveBanner(
                                                placement = AdPlacement.BANNER_HOME_BOTTOM,
                                                visible = true,
                                                reserveWhileLoading = true,
                                                onLoadedChange = {
                                                    homeBannerLoaded = it
                                                    if (it) homeBannerFailed = false
                                                },
                                                onLoadFailed = { homeBannerFailed = true },
                                                modifier = Modifier
                                                    .fillMaxWidth()
                                                    .background(MaterialTheme.colorScheme.surface)
                                                    .then(if (showStableHomeBannerSlot) Modifier.navigationBarsPadding() else Modifier),
                                            )
                                        }
                                    }
                                }

                                is AppScreen.ConversationDetail -> {
                                    val conv = uiState.conversations.firstOrNull { it.id == screen.conversationId }
                                    if (conv != null) {
                                        val isBlocked = remember(conv, uiState.blockedNumbers) {
                                            messagesViewModel.isConversationBlocked(conv)
                                        }
                                        ConversationScreen(
                                            conversation = conv,
                                            isBlocked = isBlocked,
                                            delayedSendSeconds = uiState.preferences.delayedSendSeconds,
                                            onBack = messagesViewModel::navigateHome,
                                            onSendMessage = { body -> messagesViewModel.sendMessage(conv.id, body) },
                                            onScheduleMessage = messagesViewModel::scheduleSms,
                                            onRetryMessage = { msgId -> messagesViewModel.retryMessage(conv.id, msgId) },
                                            onCopyOtp = ::copyOtpLocally,
                                            onChangeCategory = { cat -> messagesViewModel.setConversationCategory(conv.id, cat) },
                                            onToggleArchive = {
                                                val next = !conv.isArchived
                                                messagesViewModel.setConversationArchived(conv.id, next)
                                                showToastMessage(
                                                    if (next) archivedNoticeText else unarchivedNoticeText
                                                )
                                            },
                                            onToggleStar = {
                                                messagesViewModel.setConversationStarred(conv.id, !conv.isStarred)
                                            },
                                            onToggleBlock = {
                                                val targetNumber = conv.phoneNumber ?: conv.senderName
                                                val nextBlock = !isBlocked
                                                messagesViewModel.setNumberBlocked(targetNumber, nextBlock)
                                                showToastMessage(
                                                    if (nextBlock) blockedNoticeText else unblockedNoticeText
                                                )
                                            },
                                            onToggleMessageStar = { msgId, starred ->
                                                messagesViewModel.setMessageStarred(conv.id, msgId, starred)
                                            },
                                            onDeleteConversation = { handleDeleteConversation(conv.id) },
                                            onOpenAiChat = { messagesViewModel.selectTab(AppTab.AI_CHAT) },
                                            onShowMessage = ::showToastMessage,
                                        )
                                    } else {
                                        messagesViewModel.navigateHome()
                                    }
                                }

                                is AppScreen.Archived -> {
                                    val archivedList = remember(uiState.conversations) {
                                        uiState.conversations.filter { it.isArchived }
                                    }
                                    ArchivedScreen(
                                        conversations = archivedList,
                                        onBack = messagesViewModel::navigateHome,
                                        onOpenConversation = messagesViewModel::openConversation,
                                        onUnarchive = { id ->
                                            messagesViewModel.setConversationArchived(id, false)
                                            showToastMessage(unarchivedNoticeText)
                                        },
                                    )
                                }

                                is AppScreen.Scheduled -> {
                                    ScheduledScreen(
                                        scheduledMessages = uiState.scheduledMessages,
                                        onBack = messagesViewModel::navigateHome,
                                        onSchedule = messagesViewModel::scheduleSms,
                                        onSendNow = { id ->
                                            messagesViewModel.sendScheduledSmsNow(id) { result ->
                                                showToastMessage(
                                                    if (result.isSuccess) scheduledSentText else scheduledSendFailedText
                                                )
                                            }
                                        },
                                        onDelete = messagesViewModel::deleteScheduledSms,
                                        onShowMessage = ::showToastMessage,
                                    )
                                }

                                is AppScreen.Starred -> {
                                    StarredScreen(
                                        conversations = uiState.conversations,
                                        onBack = messagesViewModel::navigateHome,
                                        onOpenConversation = messagesViewModel::openConversation,
                                        onUnstarConversation = { id ->
                                            messagesViewModel.setConversationStarred(id, false)
                                        },
                                        onUnstarMessage = { convId, msgId ->
                                            messagesViewModel.setMessageStarred(convId, msgId, false)
                                        },
                                    )
                                }

                                is AppScreen.BlockAndSpam -> {
                                    val blockedList = remember(uiState.conversations, uiState.blockedNumbers) {
                                        val blocked = uiState.blockedNumbers
                                        uiState.conversations.filter { conv ->
                                            val phoneKey = conv.phoneNumber?.let { PreferencesStore.normalizeBlockedKey(it) }.orEmpty()
                                            val nameKey = PreferencesStore.normalizeBlockedKey(conv.senderName)
                                            (phoneKey.isNotEmpty() && phoneKey in blocked) ||
                                                (nameKey.isNotEmpty() && nameKey in blocked)
                                        }
                                    }
                                    BlockAndSpamScreen(
                                        blockedConversations = blockedList,
                                        hideBlockedFromInbox = uiState.preferences.hideBlockedFromInbox,
                                        blockedCount = uiState.blockedNumbers.size,
                                        onToggleHideBlocked = messagesViewModel::setHideBlockedFromInbox,
                                        onOpenBlockedNumbers = messagesViewModel::openBlockedNumbers,
                                        onOpenConversation = messagesViewModel::openConversation,
                                        onUnblockSender = { conv ->
                                            val key = conv.phoneNumber ?: conv.senderName
                                            messagesViewModel.setNumberBlocked(key, false)
                                            showToastMessage(unblockedNoticeText)
                                        },
                                        onBack = messagesViewModel::navigateHome,
                                    )
                                }

                                is AppScreen.BlockedNumbers -> {
                                    BlockedNumbersScreen(
                                        blockedNumbers = uiState.blockedNumbers,
                                        onAddBlocked = { number ->
                                            messagesViewModel.setNumberBlocked(number, true)
                                            showToastMessage(blockedNoticeText)
                                        },
                                        onRemoveBlocked = { number ->
                                            messagesViewModel.setNumberBlocked(number, false)
                                            showToastMessage(unblockedNoticeText)
                                        },
                                        onBack = messagesViewModel::openBlockAndSpam,
                                    )
                                }

                                is AppScreen.BackupRestore -> {
                                    BackupRestoreScreen(
                                        backupViewModel = backupViewModel,
                                        onBack = messagesViewModel::navigateHome,
                                        onRequestDefaultSmsRole = ::launchRealDefaultSmsFlow,
                                        onRestoreCompleted = messagesViewModel::reloadAfterBackupRestore,
                                        onShowMessage = ::showToastMessage,
                                    )
                                }

                                is AppScreen.Menu -> {
                                    MenuScreen(
                                        archivedCount = archivedCount,
                                        scheduledCount = uiState.scheduledMessages.size,
                                        starredCount = starredCount,
                                        unreadCount = totalUnreadCount,
                                        blockedCount = uiState.blockedNumbers.size,
                                        onBack = messagesViewModel::navigateHome,
                                        onSelectMessages = {
                                            messagesViewModel.selectTab(AppTab.INBOX)
                                            messagesViewModel.navigateHome()
                                        },
                                        onSelectArchived = messagesViewModel::openArchived,
                                        onSelectScheduled = messagesViewModel::openScheduled,
                                        onSelectStarred = messagesViewModel::openStarred,
                                        onSelectMarkAllRead = {
                                            if (totalUnreadCount == 0) {
                                                showToastMessage(noUnreadText)
                                            } else {
                                                showMarkAllReadDialog = true
                                            }
                                        },
                                        onSelectBlockAndSpam = messagesViewModel::openBlockAndSpam,
                                        onSelectBlockedNumbers = messagesViewModel::openBlockedNumbers,
                                        onSelectThemeMode = messagesViewModel::openThemeMode,
                                        onSelectAppLanguage = messagesViewModel::openLanguageSettings,
                                        onSelectBackupRestore = messagesViewModel::openBackupRestore,
                                        onSelectSettings = messagesViewModel::openSettings,
                                        onSelectRemoveAds = { showRemoveAdsDialog = true },
                                        onSelectHelpFeedback = { showHelpFeedbackDialog = true },
                                        onSelectRateApp = ::openNeutralRateApp,
                                    )
                                }

                                is AppScreen.ThemeMode -> {
                                    ThemeModeScreen(
                                        currentMode = uiState.preferences.themeMode,
                                        onSelectMode = messagesViewModel::updateThemeMode,
                                        onBack = messagesViewModel::navigateHome,
                                    )
                                }

                                is AppScreen.Settings -> {
                                    SettingsScreen(
                                        uiState = uiState,
                                        aiUiState = aiUiState,
                                        onBack = messagesViewModel::navigateHome,
                                        onThemeModeSelected = messagesViewModel::updateThemeMode,
                                        onOpenThemeModeScreen = messagesViewModel::openThemeMode,
                                        onFontSizeSelected = messagesViewModel::updateFontSize,
                                        onUseSystemFontChanged = messagesViewModel::setUseSystemFont,
                                        onNotificationsToggled = messagesViewModel::setNotificationsEnabled,
                                        onQuickAccessNotificationToggled = messagesViewModel::setQuickAccessNotificationEnabled,
                                        onEngagementNotificationsToggled = messagesViewModel::setEngagementNotificationsEnabled,
                                        onQuietHoursChanged = messagesViewModel::setQuietHours,
                                        onOpenNotificationSettings = messagesViewModel::openNotificationSettings,
                                        onDelayedSendSelected = messagesViewModel::setDelayedSendSeconds,
                                        onSwipeLeftSelected = messagesViewModel::setSwipeLeftAction,
                                        onSwipeRightSelected = messagesViewModel::setSwipeRightAction,
                                        onSignatureChanged = messagesViewModel::setSignatureText,
                                        onSyncMessages = messagesViewModel::loadRealSms,
                                        onOpenBackupRestore = messagesViewModel::openBackupRestore,
                                        onRequestDefaultSmsRole = ::launchRealDefaultSmsFlow,
                                        onRecheckOnDeviceAi = aiChatViewModel::checkOnDeviceAvailability,
                                        onShowAdPlaceholderChange = messagesViewModel::setShowAdPlaceholder,
                                        onSimulateAdUnavailableChange = messagesViewModel::setSimulateAdUnavailable,
                                        onOpenLanguageSettings = messagesViewModel::openLanguageSettings,
                                        onOpenHelpFeedback = { showHelpFeedbackDialog = true },
                                        onShowMessage = ::showToastMessage,
                                    )
                                }

                                is AppScreen.NotificationSettings -> {
                                    NotificationSettingsScreen(
                                        prefs = uiState.preferences,
                                        personalOccasions = personalOccasions,
                                        stats = engagementStats,
                                        onBack = messagesViewModel::openSettings,
                                        onQuickAccessToggled = messagesViewModel::setQuickAccessNotificationEnabled,
                                        onMorningToggled = messagesViewModel::setMorningNotificationsEnabled,
                                        onNightToggled = messagesViewModel::setNightNotificationsEnabled,
                                        onFestivalToggled = messagesViewModel::setFestivalNotificationsEnabled,
                                        onFeatureToggled = messagesViewModel::setFeatureNotificationsEnabled,
                                        onMorningTimeChanged = messagesViewModel::setMorningTime,
                                        onNightTimeChanged = messagesViewModel::setNightTime,
                                        onLanguageChanged = messagesViewModel::setNotificationLanguage,
                                        onRegionalPrefsChanged = messagesViewModel::setRegionalFestivalPrefs,
                                        onQuietHoursChanged = messagesViewModel::setQuietHours,
                                        onDisableAllEngagement = messagesViewModel::disableAllEngagementNotifications,
                                        onAddPersonalOccasion = messagesViewModel::addPersonalOccasion,
                                        onDeletePersonalOccasion = messagesViewModel::deletePersonalOccasion,
                                        onShowMessage = ::showToastMessage,
                                    )
                                }

                                is AppScreen.LanguageSettings -> {
                                    LanguageSelectionScreen(
                                        selectedLanguage = uiState.preferences.language,
                                        onLanguageSelected = messagesViewModel::updateLanguage,
                                        onDone = messagesViewModel::navigateHome,
                                        onBack = messagesViewModel::navigateHome,
                                    )
                                }
                            }
                        }
                    }
                }
            }

            // Snackbar positioned cleanly above floating bottom bar and docked banner when on Home
            SnackbarHost(
                hostState = snackbarHostState,
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .navigationBarsPadding()
                    .padding(
                        bottom = if (uiState.onboardingStep == OnboardingStep.DONE && uiState.screen is AppScreen.Home) {
                            if (homeBannerLoaded) 156.dp else 96.dp
                        } else {
                            16.dp
                        }
                    ),
            )
        }
    }

    if (showMarkAllReadDialog) {
        MarkAllReadConfirmDialog(
            unreadCount = totalUnreadCount,
            onConfirm = {
                showMarkAllReadDialog = false
                messagesViewModel.markAllAsRead { result ->
                    result.onSuccess { count ->
                        showToastMessage(context.getString(R.string.mark_all_read_success, count))
                    }.onFailure {
                        showToastMessage(markedReadFailedText)
                    }
                }
            },
            onDismiss = { showMarkAllReadDialog = false },
        )
    }

    if (showRemoveAdsDialog) {
        RemoveAdsInfoDialog(onDismiss = { showRemoveAdsDialog = false })
    }

    if (showHelpFeedbackDialog) {
        HelpAndFeedbackDialog(
            onShareFeedback = {
                showHelpFeedbackDialog = false
                shareFeedbackDraft()
            },
            onDismiss = { showHelpFeedbackDialog = false },
        )
    }

    showPromoInfoTitleRes?.let { titleRes ->
        AlertDialog(
            onDismissRequest = { showPromoInfoTitleRes = null },
            title = { Text(stringResource(titleRes)) },
            text = { Text(stringResource(R.string.promo_destination_unconfigured)) },
            confirmButton = {
                TextButton(onClick = { showPromoInfoTitleRes = null }) {
                    Text(stringResource(R.string.close_action))
                }
            },
        )
    }

    if (uiState.showNewMessageDialog && uiState.onboardingStep == OnboardingStep.DONE) {
        NewMessageDialog(
            initialRecipient = uiState.pendingRecipientNumber,
            initialMessage = uiState.pendingMessageBody,
            onDismiss = messagesViewModel::dismissNewMessageDialog,
            onCreate = messagesViewModel::createNewConversation,
            onShowMessage = ::showToastMessage,
        )
    }
}
