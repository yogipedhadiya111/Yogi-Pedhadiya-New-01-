package com.example.ui.screens

import android.Manifest
import android.os.Build
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.outlined.AutoAwesome
import androidx.compose.material.icons.outlined.AutoDelete
import androidx.compose.material.icons.outlined.Backup
import androidx.compose.material.icons.outlined.ChatBubbleOutline
import androidx.compose.material.icons.outlined.Description
import androidx.compose.material.icons.outlined.DoneAll
import androidx.compose.material.icons.outlined.Draw
import androidx.compose.material.icons.outlined.FontDownload
import androidx.compose.material.icons.outlined.FormatSize
import androidx.compose.material.icons.outlined.HelpOutline
import androidx.compose.material.icons.outlined.Info
import androidx.compose.material.icons.outlined.Mms
import androidx.compose.material.icons.outlined.Notifications
import androidx.compose.material.icons.outlined.Palette
import androidx.compose.material.icons.outlined.Policy
import androidx.compose.material.icons.outlined.Schedule
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material.icons.outlined.Sms
import androidx.compose.material.icons.outlined.Swipe
import androidx.compose.material.icons.outlined.Sync
import androidx.compose.material.icons.outlined.Timer
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Remove
import androidx.compose.material.icons.rounded.Translate
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.RadioButton
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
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
import androidx.compose.ui.unit.dp
import com.example.BuildConfig
import com.example.R
import com.example.model.AppFontSize
import com.example.model.AppLanguage
import com.example.model.InboxUiState
import com.example.model.OnDeviceAiStatus
import com.example.model.SwipeAction
import com.example.model.ThemeMode
import com.example.notifications.NotificationHelper
import com.example.util.openPrivacyPolicy
import com.example.util.openAppDetailsSettings
import com.example.viewmodel.AiChatUiState

@Composable
fun SettingsScreen(
    uiState: InboxUiState,
    aiUiState: AiChatUiState,
    onBack: () -> Unit,
    onThemeModeSelected: (ThemeMode) -> Unit,
    onOpenThemeModeScreen: () -> Unit = {},
    onFontSizeSelected: (AppFontSize) -> Unit,
    onUseSystemFontChanged: (Boolean) -> Unit,
    onNotificationsToggled: (Boolean) -> Unit,
    onQuickAccessNotificationToggled: (Boolean) -> Unit = {},
    onEngagementNotificationsToggled: (Boolean) -> Unit = {},
    onQuietHoursChanged: (startHour: Int, endHour: Int) -> Unit = { _, _ -> },
    onOpenNotificationSettings: () -> Unit = {},
    onDelayedSendSelected: (Int) -> Unit,
    onSwipeLeftSelected: (SwipeAction) -> Unit,
    onSwipeRightSelected: (SwipeAction) -> Unit,
    onSignatureChanged: (String) -> Unit,
    onSyncMessages: () -> Unit,
    onOpenBackupRestore: () -> Unit,
    onRequestDefaultSmsRole: () -> Unit,
    onRecheckOnDeviceAi: () -> Unit,
    onShowAdPlaceholderChange: (Boolean) -> Unit,
    onSimulateAdUnavailableChange: (Boolean) -> Unit,
    onOpenLanguageSettings: () -> Unit,
    onOpenHelpFeedback: () -> Unit,
    onShowMessage: (String) -> Unit,
    modifier: Modifier = Modifier,
) {
    BackHandler(onBack = onBack)
    val context = LocalContext.current
    val prefs = uiState.preferences

    var showPrivacyDialog by remember { mutableStateOf(false) }
    var showTermsDialog by remember { mutableStateOf(false) }
    var showAboutDialog by remember { mutableStateOf(false) }
    var showFontSizeDialog by remember { mutableStateOf(false) }
    var showDelayedSendDialog by remember { mutableStateOf(false) }
    var showSwipeDialog by remember { mutableStateOf(false) }
    var showSignatureDialog by remember { mutableStateOf(false) }
    var showQuietHoursDialog by remember { mutableStateOf(false) }
    var showTestCrashDialog by remember { mutableStateOf(false) }
    var pendingNotifToggle by remember { mutableStateOf<String?>(null) }

    val notifPermissionNeededMsg = stringResource(R.string.settings_notif_permission_needed)
    val notifPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission(),
    ) { granted ->
        val pending = pendingNotifToggle
        pendingNotifToggle = null
        if (granted) {
            when (pending) {
                "quick_access" -> onQuickAccessNotificationToggled(true)
                "engagement" -> onEngagementNotificationsToggled(true)
            }
        } else {
            onShowMessage(notifPermissionNeededMsg)
        }
    }

    fun requestNotifPermissionOrRun(tag: String, onPermitted: () -> Unit) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
            !NotificationHelper.hasNotificationPermission(context)
        ) {
            pendingNotifToggle = tag
            notifPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
        } else {
            onPermitted()
        }
    }

    val syncStartedNotice = stringResource(R.string.settings_sync_started)

    Column(
        modifier = modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
            .statusBarsPadding()
            .navigationBarsPadding(),
    ) {
        // Top bar
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 4.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            IconButton(
                onClick = onBack,
                modifier = Modifier.testTag("settings_back_button"),
            ) {
                Icon(
                    imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
                    contentDescription = stringResource(R.string.back_content_description),
                    tint = MaterialTheme.colorScheme.onSurface,
                )
            }
            Text(
                text = stringResource(R.string.settings_title),
                style = MaterialTheme.typography.titleLarge,
                color = MaterialTheme.colorScheme.onSurface,
            )
        }

        Column(
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 16.dp, vertical = 8.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .widthIn(max = 620.dp),
                verticalArrangement = Arrangement.spacedBy(16.dp),
            ) {
                // Default SMS Role status card
                SettingsCard {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.Sms,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(24.dp),
                        )
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = stringResource(R.string.settings_default_sms_title),
                                style = MaterialTheme.typography.titleMedium,
                                color = MaterialTheme.colorScheme.onSurface,
                            )
                            Text(
                                text = if (uiState.isDefaultSmsApp) {
                                    stringResource(R.string.settings_default_sms_granted)
                                } else {
                                    stringResource(R.string.settings_default_sms_not_granted)
                                },
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                    }
                    if (!uiState.isDefaultSmsApp || !uiState.hasSmsReadPermission) {
                        Spacer(modifier = Modifier.height(12.dp))
                        Button(
                            onClick = onRequestDefaultSmsRole,
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("settings_set_default_sms_button"),
                        ) {
                            Text(stringResource(R.string.settings_set_default_sms))
                        }
                        Spacer(modifier = Modifier.height(6.dp))
                        TextButton(
                            onClick = { openAppDetailsSettings(context) },
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("settings_open_app_settings_button"),
                        ) {
                            Icon(
                                imageVector = Icons.Outlined.Settings,
                                contentDescription = null,
                                modifier = Modifier.size(16.dp),
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(stringResource(R.string.open_app_settings_action))
                        }
                    }
                }

                // Appearance section: Theme (Day/Night/System), Font size, Use system font
                SettingsCard {
                    SectionLabel(stringResource(R.string.settings_section_appearance))
                    Spacer(modifier = Modifier.height(10.dp))
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable(onClick = onOpenThemeModeScreen)
                            .testTag("settings_open_theme_mode_screen"),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.Palette,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.secondary,
                        )
                        Text(
                            text = stringResource(R.string.settings_theme),
                            style = MaterialTheme.typography.titleMedium,
                            color = MaterialTheme.colorScheme.onSurface,
                        )
                    }
                    Spacer(modifier = Modifier.height(10.dp))
                    SingleChoiceSegmentedButtonRow(modifier = Modifier.fillMaxWidth()) {
                        ThemeMode.entries.forEachIndexed { index, mode ->
                            SegmentedButton(
                                selected = prefs.themeMode == mode,
                                onClick = { onThemeModeSelected(mode) },
                                shape = SegmentedButtonDefaults.itemShape(
                                    index = index,
                                    count = ThemeMode.entries.size,
                                ),
                                modifier = Modifier.testTag("theme_option_${mode.name.lowercase()}"),
                            ) {
                                Text(
                                    text = when (mode) {
                                        ThemeMode.DARK -> stringResource(R.string.settings_theme_dark)
                                        ThemeMode.LIGHT -> stringResource(R.string.settings_theme_light)
                                        ThemeMode.SYSTEM -> stringResource(R.string.settings_theme_system)
                                    },
                                    maxLines = 1,
                                )
                            }
                        }
                    }
                    Spacer(modifier = Modifier.height(12.dp))
                    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                    SettingsClickableRow(
                        icon = Icons.Outlined.FormatSize,
                        title = stringResource(R.string.settings_font_size),
                        subtitle = fontSizeLabel(prefs.fontSize),
                        onClick = { showFontSizeDialog = true },
                        testTag = "settings_font_size_row",
                    )
                    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(vertical = 8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.FontDownload,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.secondary,
                        )
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = stringResource(R.string.settings_use_system_font),
                                style = MaterialTheme.typography.titleSmall,
                                color = MaterialTheme.colorScheme.onSurface,
                            )
                            Text(
                                text = stringResource(R.string.settings_use_system_font_subtitle),
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                        Switch(
                            checked = prefs.useSystemFont,
                            onCheckedChange = onUseSystemFontChanged,
                            modifier = Modifier.testTag("settings_system_font_switch"),
                        )
                    }
                }

                // Notifications section (Quick Access shortcuts & Daily Tips — no foreground service)
                SettingsCard {
                    SectionLabel(stringResource(R.string.settings_notifications))
                    Spacer(modifier = Modifier.height(6.dp))
                    val qaDismissed = remember(prefs.quickAccessNotificationEnabled) {
                        NotificationHelper.isQuickAccessDismissed(context)
                    }
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(vertical = 8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.Notifications,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.secondary,
                        )
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = stringResource(R.string.settings_quick_access_title),
                                style = MaterialTheme.typography.titleSmall,
                                color = MaterialTheme.colorScheme.onSurface,
                            )
                            Text(
                                text = if (prefs.quickAccessNotificationEnabled && qaDismissed) {
                                    stringResource(R.string.settings_quick_access_dismissed_note)
                                } else {
                                    stringResource(R.string.settings_quick_access_subtitle)
                                },
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                        Switch(
                            checked = prefs.quickAccessNotificationEnabled,
                            onCheckedChange = { checked ->
                                if (checked) {
                                    requestNotifPermissionOrRun("quick_access") {
                                        onQuickAccessNotificationToggled(true)
                                    }
                                } else {
                                    onQuickAccessNotificationToggled(false)
                                }
                            },
                            modifier = Modifier.testTag("settings_quick_access_switch"),
                        )
                    }
                    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(vertical = 8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.Notifications,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.secondary,
                        )
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = stringResource(R.string.settings_engagement_title),
                                style = MaterialTheme.typography.titleSmall,
                                color = MaterialTheme.colorScheme.onSurface,
                            )
                            Text(
                                text = stringResource(R.string.settings_engagement_subtitle),
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                        Switch(
                            checked = prefs.engagementNotificationsEnabled,
                            onCheckedChange = { checked ->
                                if (checked) {
                                    requestNotifPermissionOrRun("engagement") {
                                        onEngagementNotificationsToggled(true)
                                    }
                                } else {
                                    onEngagementNotificationsToggled(false)
                                }
                            },
                            modifier = Modifier.testTag("settings_engagement_switch"),
                        )
                    }
                    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                    SettingsClickableRow(
                        icon = Icons.Outlined.Schedule,
                        title = stringResource(R.string.settings_quiet_hours_title),
                        subtitle = stringResource(
                            R.string.settings_quiet_hours_summary,
                            prefs.quietHoursStartHour,
                            prefs.quietHoursEndHour,
                        ),
                        onClick = { showQuietHoursDialog = true },
                        testTag = "settings_quiet_hours_row",
                    )
                    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                    SettingsClickableRow(
                        icon = Icons.Outlined.Notifications,
                        title = stringResource(R.string.notif_settings_title),
                        subtitle = stringResource(R.string.notif_settings_subtitle),
                        onClick = onOpenNotificationSettings,
                        testTag = "settings_open_notification_settings_row",
                    )
                    Spacer(modifier = Modifier.height(6.dp))
                    Text(
                        text = stringResource(R.string.settings_notif_incoming_note),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }

                // Messaging section
                SettingsCard {
                    SectionLabel(stringResource(R.string.settings_section_messaging))
                    Spacer(modifier = Modifier.height(6.dp))
                    val lang = prefs.language
                    val langLabel = if (lang == AppLanguage.SYSTEM) {
                        stringResource(R.string.language_system_default)
                    } else {
                        "${lang.displayName} (${lang.nativeName})"
                    }
                    SettingsClickableRow(
                        icon = Icons.Rounded.Translate,
                        title = stringResource(R.string.language_setting_label),
                        subtitle = langLabel,
                        onClick = onOpenLanguageSettings,
                        testTag = "settings_language_row",
                    )
                    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                    SettingsClickableRow(
                        icon = Icons.Outlined.Timer,
                        title = stringResource(R.string.settings_delayed_sending),
                        subtitle = if (prefs.delayedSendSeconds == 0) {
                            stringResource(R.string.settings_delayed_off)
                        } else {
                            stringResource(R.string.settings_delayed_seconds, prefs.delayedSendSeconds)
                        },
                        onClick = { showDelayedSendDialog = true },
                        testTag = "settings_delayed_send_row",
                    )
                    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                    SettingsClickableRow(
                        icon = Icons.Outlined.Swipe,
                        title = stringResource(R.string.settings_swipe_actions),
                        subtitle = "${stringResource(R.string.settings_swipe_left)}: ${swipeActionLabel(prefs.swipeLeftAction)} · ${stringResource(R.string.settings_swipe_right)}: ${swipeActionLabel(prefs.swipeRightAction)}",
                        onClick = { showSwipeDialog = true },
                        testTag = "settings_swipe_actions_row",
                    )
                    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                    SettingsClickableRow(
                        icon = Icons.Outlined.Draw,
                        title = stringResource(R.string.settings_signature),
                        subtitle = if (prefs.signatureText.isBlank()) {
                            stringResource(R.string.settings_signature_none)
                        } else {
                            prefs.signatureText
                        },
                        onClick = { showSignatureDialog = true },
                        testTag = "settings_signature_row",
                    )
                    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                    SettingsClickableRow(
                        icon = Icons.Outlined.Sync,
                        title = stringResource(R.string.settings_sync_messages),
                        subtitle = stringResource(R.string.settings_sync_messages_subtitle),
                        onClick = {
                            onSyncMessages()
                            onShowMessage(syncStartedNotice)
                        },
                        testTag = "settings_sync_messages_row",
                    )
                    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                    SettingsClickableRow(
                        icon = Icons.Outlined.Backup,
                        title = stringResource(R.string.drawer_backup_restore),
                        subtitle = stringResource(R.string.settings_backup_restore_subtitle),
                        onClick = onOpenBackupRestore,
                        testTag = "settings_backup_restore_row",
                    )
                }

                // On-device AI status (no paid/cloud Gemini configured)
                SettingsCard {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.AutoAwesome,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.secondary,
                        )
                        Text(
                            text = stringResource(R.string.settings_ai_local_title),
                            style = MaterialTheme.typography.titleMedium,
                            color = MaterialTheme.colorScheme.onSurface,
                        )
                    }
                    Spacer(modifier = Modifier.height(6.dp))
                    Text(
                        text = "${stringResource(R.string.ai_nano_label)}: ${
                            when (aiUiState.onDeviceStatus) {
                                OnDeviceAiStatus.AVAILABLE -> stringResource(R.string.ai_nano_available)
                                OnDeviceAiStatus.DOWNLOADABLE -> stringResource(R.string.ai_nano_downloadable)
                                OnDeviceAiStatus.DOWNLOADING -> stringResource(R.string.ai_nano_downloading)
                                OnDeviceAiStatus.CHECKING -> stringResource(R.string.ai_nano_checking)
                                OnDeviceAiStatus.UNAVAILABLE -> stringResource(R.string.ai_nano_unavailable)
                            }
                        }",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    Spacer(modifier = Modifier.height(4.dp))
                    Text(
                        text = stringResource(R.string.settings_ai_local_note),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    Spacer(modifier = Modifier.height(10.dp))
                    OutlinedButton(
                        onClick = onRecheckOnDeviceAi,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("settings_recheck_nano_button"),
                    ) {
                        Text(stringResource(R.string.ai_recheck_button))
                    }
                }

                // Honest Platform & Feature Status (no fake non-working toggles)
                SettingsCard {
                    SectionLabel(stringResource(R.string.settings_section_status))
                    Spacer(modifier = Modifier.height(6.dp))
                    SettingsStatusRow(
                        icon = Icons.Outlined.ChatBubbleOutline,
                        title = stringResource(R.string.settings_bubbles_title),
                        status = stringResource(R.string.settings_bubbles_status),
                    )
                    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                    SettingsStatusRow(
                        icon = Icons.Outlined.DoneAll,
                        title = stringResource(R.string.settings_delivery_title),
                        status = stringResource(R.string.settings_delivery_status),
                    )
                    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                    SettingsStatusRow(
                        icon = Icons.Outlined.AutoDelete,
                        title = stringResource(R.string.settings_auto_delete_title),
                        status = stringResource(R.string.settings_auto_delete_status),
                    )
                    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                    SettingsStatusRow(
                        icon = Icons.Outlined.Mms,
                        title = stringResource(R.string.settings_mms_compress_title),
                        status = stringResource(R.string.settings_mms_compress_status),
                    )
                }

                // Help, Legal & About
                SettingsCard {
                    SectionLabel(stringResource(R.string.settings_section_about))
                    Spacer(modifier = Modifier.height(4.dp))
                    SettingsClickableRow(
                        icon = Icons.Outlined.HelpOutline,
                        title = stringResource(R.string.drawer_help_feedback),
                        subtitle = null,
                        onClick = onOpenHelpFeedback,
                        testTag = "settings_support_row",
                    )
                    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                    SettingsClickableRow(
                        icon = Icons.Outlined.Description,
                        title = stringResource(R.string.terms_and_conditions),
                        subtitle = null,
                        onClick = { showTermsDialog = true },
                        testTag = "settings_terms_row",
                    )
                    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                    SettingsClickableRow(
                        icon = Icons.Outlined.Policy,
                        title = stringResource(R.string.privacy_policy),
                        subtitle = stringResource(R.string.privacy_policy_open_link),
                        onClick = { showPrivacyDialog = true },
                        testTag = "settings_privacy_policy_row",
                    )
                    if (com.example.ads.AdManager.privacyOptionsRequired) {
                        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                        SettingsClickableRow(
                            icon = Icons.Outlined.Policy,
                            title = stringResource(R.string.settings_ad_privacy_options),
                            subtitle = stringResource(R.string.settings_ad_privacy_options_subtitle),
                            onClick = {
                                com.example.ads.AdManager.activityFrom(context)?.let {
                                    com.example.ads.AdManager.showPrivacyOptions(it)
                                }
                            },
                            testTag = "settings_ad_privacy_row",
                        )
                    }
                    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                    SettingsClickableRow(
                        icon = Icons.Outlined.Info,
                        title = stringResource(R.string.about_messages_title),
                        subtitle = "${stringResource(R.string.app_version_label)} ${BuildConfig.VERSION_NAME}",
                        onClick = { showAboutDialog = true },
                        testTag = "settings_about_row",
                    )
                    if (BuildConfig.DEBUG) {
                        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                        SettingsClickableRow(
                            icon = Icons.Outlined.Info,
                            title = stringResource(R.string.debug_crashlytics_test_title),
                            subtitle = stringResource(R.string.debug_crashlytics_test_subtitle),
                            onClick = { showTestCrashDialog = true },
                            testTag = "settings_debug_crash_test_row",
                        )
                    }
                }

                Spacer(modifier = Modifier.height(16.dp))
            }
        }
    }

    if (BuildConfig.DEBUG && showTestCrashDialog) {
        AlertDialog(
            onDismissRequest = { showTestCrashDialog = false },
            title = { Text(stringResource(R.string.debug_crashlytics_test_title)) },
            text = { Text(stringResource(R.string.debug_crashlytics_test_confirm)) },
            confirmButton = {
                Button(
                    onClick = {
                        showTestCrashDialog = false
                        com.example.analytics.AppAnalytics.triggerDebugTestCrash()
                    },
                    modifier = Modifier.testTag("settings_debug_crash_confirm_button"),
                ) {
                    Text(stringResource(R.string.debug_crashlytics_test_action))
                }
            },
            dismissButton = {
                TextButton(onClick = { showTestCrashDialog = false }) {
                    Text(stringResource(R.string.cancel_action))
                }
            },
        )
    }

    if (showFontSizeDialog) {
        AlertDialog(
            onDismissRequest = { showFontSizeDialog = false },
            title = { Text(stringResource(R.string.settings_font_size)) },
            text = {
                Column {
                    AppFontSize.entries.forEach { option ->
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable {
                                    onFontSizeSelected(option)
                                    showFontSizeDialog = false
                                }
                                .padding(vertical = 8.dp)
                                .testTag("font_size_option_${option.name.lowercase()}"),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            RadioButton(
                                selected = prefs.fontSize == option,
                                onClick = {
                                    onFontSizeSelected(option)
                                    showFontSizeDialog = false
                                },
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(
                                text = fontSizeLabel(option),
                                style = MaterialTheme.typography.bodyLarge,
                                color = MaterialTheme.colorScheme.onSurface,
                            )
                        }
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = { showFontSizeDialog = false }) {
                    Text(stringResource(R.string.close_action))
                }
            },
        )
    }

    if (showDelayedSendDialog) {
        val options = listOf(0, 3, 5, 10)
        AlertDialog(
            onDismissRequest = { showDelayedSendDialog = false },
            title = { Text(stringResource(R.string.settings_delayed_sending)) },
            text = {
                Column {
                    options.forEach { seconds ->
                        val label = if (seconds == 0) {
                            stringResource(R.string.settings_delayed_off)
                        } else {
                            stringResource(R.string.settings_delayed_seconds, seconds)
                        }
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable {
                                    onDelayedSendSelected(seconds)
                                    showDelayedSendDialog = false
                                }
                                .padding(vertical = 8.dp)
                                .testTag("delayed_send_option_$seconds"),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            RadioButton(
                                selected = prefs.delayedSendSeconds == seconds,
                                onClick = {
                                    onDelayedSendSelected(seconds)
                                    showDelayedSendDialog = false
                                },
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(
                                text = label,
                                style = MaterialTheme.typography.bodyLarge,
                                color = MaterialTheme.colorScheme.onSurface,
                            )
                        }
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = { showDelayedSendDialog = false }) {
                    Text(stringResource(R.string.close_action))
                }
            },
        )
    }

    if (showSwipeDialog) {
        AlertDialog(
            onDismissRequest = { showSwipeDialog = false },
            title = { Text(stringResource(R.string.settings_swipe_actions)) },
            text = {
                Column(
                    modifier = Modifier.verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Text(
                        text = stringResource(R.string.settings_swipe_left),
                        style = MaterialTheme.typography.titleSmall,
                        color = MaterialTheme.colorScheme.primary,
                    )
                    SwipeAction.entries.forEach { action ->
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable { onSwipeLeftSelected(action) }
                                .padding(vertical = 4.dp)
                                .testTag("swipe_left_option_${action.name.lowercase()}"),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            RadioButton(
                                selected = prefs.swipeLeftAction == action,
                                onClick = { onSwipeLeftSelected(action) },
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(swipeActionLabel(action), style = MaterialTheme.typography.bodyMedium)
                        }
                    }
                    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                    Text(
                        text = stringResource(R.string.settings_swipe_right),
                        style = MaterialTheme.typography.titleSmall,
                        color = MaterialTheme.colorScheme.primary,
                    )
                    SwipeAction.entries.forEach { action ->
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable { onSwipeRightSelected(action) }
                                .padding(vertical = 4.dp)
                                .testTag("swipe_right_option_${action.name.lowercase()}"),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            RadioButton(
                                selected = prefs.swipeRightAction == action,
                                onClick = { onSwipeRightSelected(action) },
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(swipeActionLabel(action), style = MaterialTheme.typography.bodyMedium)
                        }
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = { showSwipeDialog = false }) {
                    Text(stringResource(R.string.done_button))
                }
            },
        )
    }

    if (showSignatureDialog) {
        var draftSig by remember(prefs.signatureText) { mutableStateOf(prefs.signatureText) }
        AlertDialog(
            onDismissRequest = { showSignatureDialog = false },
            title = { Text(stringResource(R.string.settings_signature)) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        text = stringResource(R.string.settings_signature_dialog_hint),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    OutlinedTextField(
                        value = draftSig,
                        onValueChange = { if (it.length <= 120) draftSig = it },
                        label = { Text(stringResource(R.string.settings_signature_hint)) },
                        maxLines = 3,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("settings_signature_input"),
                    )
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        onSignatureChanged(draftSig)
                        showSignatureDialog = false
                    },
                    modifier = Modifier.testTag("settings_signature_save_button"),
                ) {
                    Text(stringResource(R.string.save_action))
                }
            },
            dismissButton = {
                TextButton(onClick = { showSignatureDialog = false }) {
                    Text(stringResource(R.string.cancel_action))
                }
            },
        )
    }

    if (showTermsDialog) {
        AlertDialog(
            onDismissRequest = { showTermsDialog = false },
            title = { Text(stringResource(R.string.terms_and_conditions)) },
            text = { Text(stringResource(R.string.terms_body)) },
            confirmButton = {
                TextButton(onClick = { showTermsDialog = false }) {
                    Text(stringResource(R.string.close_action))
                }
            },
        )
    }

    if (showPrivacyDialog) {
        AlertDialog(
            onDismissRequest = { showPrivacyDialog = false },
            title = { Text(stringResource(R.string.privacy_policy)) },
            text = {
                Column(
                    modifier = Modifier.verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    Text(stringResource(R.string.privacy_policy_body))
                }
            },
            confirmButton = {
                Button(
                    onClick = { openPrivacyPolicy(context, onShowMessage) },
                    modifier = Modifier.testTag("settings_open_privacy_url_button"),
                ) {
                    Text(stringResource(R.string.privacy_policy_open_link))
                }
            },
            dismissButton = {
                TextButton(onClick = { showPrivacyDialog = false }) {
                    Text(stringResource(R.string.close_action))
                }
            },
        )
    }

    if (showAboutDialog) {
        AlertDialog(
            onDismissRequest = { showAboutDialog = false },
            title = { Text(stringResource(R.string.about_messages_title)) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        text = stringResource(R.string.app_name),
                        style = MaterialTheme.typography.titleMedium,
                        color = MaterialTheme.colorScheme.onSurface,
                    )
                    Text(
                        text = "${stringResource(R.string.app_version_label)}: ${BuildConfig.VERSION_NAME}",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    Text(
                        text = "${stringResource(R.string.about_messages_package)}: ${BuildConfig.APPLICATION_ID}",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    Text(
                        text = stringResource(R.string.about_messages_privacy),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            },
            confirmButton = {
                TextButton(onClick = { showAboutDialog = false }) {
                    Text(stringResource(R.string.close_action))
                }
            },
        )
    }

    if (showQuietHoursDialog) {
        var startDraft by remember(prefs.quietHoursStartHour) { mutableStateOf(prefs.quietHoursStartHour) }
        var endDraft by remember(prefs.quietHoursEndHour) { mutableStateOf(prefs.quietHoursEndHour) }
        AlertDialog(
            onDismissRequest = { showQuietHoursDialog = false },
            title = { Text(stringResource(R.string.settings_quiet_hours_title)) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    HourStepperRow(
                        label = stringResource(R.string.settings_quiet_hours_start),
                        hour = startDraft,
                        onHourChange = { startDraft = it },
                        testTagPrefix = "quiet_start",
                    )
                    HourStepperRow(
                        label = stringResource(R.string.settings_quiet_hours_end),
                        hour = endDraft,
                        onHourChange = { endDraft = it },
                        testTagPrefix = "quiet_end",
                    )
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        onQuietHoursChanged(startDraft, endDraft)
                        showQuietHoursDialog = false
                    },
                    modifier = Modifier.testTag("quiet_hours_save_button"),
                ) {
                    Text(stringResource(R.string.save_action))
                }
            },
            dismissButton = {
                TextButton(onClick = { showQuietHoursDialog = false }) {
                    Text(stringResource(R.string.cancel_action))
                }
            },
        )
    }
}

@Composable
private fun HourStepperRow(
    label: String,
    hour: Int,
    onHourChange: (Int) -> Unit,
    testTagPrefix: String,
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween,
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.bodyLarge,
            color = MaterialTheme.colorScheme.onSurface,
        )
        Row(verticalAlignment = Alignment.CenterVertically) {
            IconButton(
                onClick = { onHourChange((hour + 23) % 24) },
                modifier = Modifier.testTag("${testTagPrefix}_dec"),
            ) {
                Icon(
                    imageVector = Icons.Rounded.Remove,
                    contentDescription = "$label -1",
                )
            }
            Text(
                text = String.format("%02d:00", hour),
                style = MaterialTheme.typography.titleMedium,
                color = MaterialTheme.colorScheme.primary,
                modifier = Modifier.padding(horizontal = 6.dp),
            )
            IconButton(
                onClick = { onHourChange((hour + 1) % 24) },
                modifier = Modifier.testTag("${testTagPrefix}_inc"),
            ) {
                Icon(
                    imageVector = Icons.Rounded.Add,
                    contentDescription = "$label +1",
                )
            }
        }
    }
}

@Composable
private fun fontSizeLabel(size: AppFontSize): String = when (size) {
    AppFontSize.SMALL -> stringResource(R.string.font_size_small)
    AppFontSize.NORMAL -> stringResource(R.string.font_size_normal)
    AppFontSize.LARGE -> stringResource(R.string.font_size_large)
    AppFontSize.EXTRA_LARGE -> stringResource(R.string.font_size_extra_large)
}

@Composable
private fun swipeActionLabel(action: SwipeAction): String = when (action) {
    SwipeAction.NONE -> stringResource(R.string.swipe_action_none)
    SwipeAction.ARCHIVE -> stringResource(R.string.swipe_action_archive)
    SwipeAction.PIN -> stringResource(R.string.swipe_action_pin)
    SwipeAction.DELETE -> stringResource(R.string.swipe_action_delete)
}

@Composable
private fun SectionLabel(text: String) {
    Text(
        text = text,
        style = MaterialTheme.typography.labelLarge,
        color = MaterialTheme.colorScheme.primary,
    )
}

@Composable
private fun SettingsCard(content: @Composable () -> Unit) {
    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(18.dp),
        color = MaterialTheme.colorScheme.surfaceContainerLow,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
    ) {
        Column(modifier = Modifier.padding(16.dp)) {
            content()
        }
    }
}

@Composable
private fun SettingsClickableRow(
    icon: ImageVector,
    title: String,
    subtitle: String?,
    onClick: () -> Unit,
    testTag: String,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .padding(vertical = 10.dp)
            .testTag(testTag),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Icon(
            imageVector = icon,
            contentDescription = null,
            tint = MaterialTheme.colorScheme.secondary,
        )
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = title,
                style = MaterialTheme.typography.titleSmall,
                color = MaterialTheme.colorScheme.onSurface,
            )
            if (!subtitle.isNullOrBlank()) {
                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
    }
}

@Composable
private fun SettingsStatusRow(
    icon: ImageVector,
    title: String,
    status: String,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 10.dp),
        verticalAlignment = Alignment.Top,
        horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Icon(
            imageVector = icon,
            contentDescription = null,
            tint = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.padding(top = 2.dp),
        )
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = title,
                style = MaterialTheme.typography.titleSmall,
                color = MaterialTheme.colorScheme.onSurface,
            )
            Text(
                text = status,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}

@Composable
private fun SettingsToggleRow(
    label: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
    testTag: String,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurface,
            modifier = Modifier.weight(1f),
        )
        Switch(
            checked = checked,
            onCheckedChange = onCheckedChange,
            modifier = Modifier.testTag(testTag),
        )
    }
}
