package com.example.ui.components

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.HelpOutline
import androidx.compose.material.icons.outlined.Apps
import androidx.compose.material.icons.outlined.Archive
import androidx.compose.material.icons.outlined.Backup
import androidx.compose.material.icons.outlined.Block
import androidx.compose.material.icons.outlined.Brightness6
import androidx.compose.material.icons.outlined.MarkChatRead
import androidx.compose.material.icons.outlined.PhoneDisabled
import androidx.compose.material.icons.outlined.Schedule
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material.icons.outlined.Sms
import androidx.compose.material.icons.outlined.SportsEsports
import androidx.compose.material.icons.outlined.StarOutline
import androidx.compose.material.icons.outlined.Translate
import androidx.compose.material.icons.rounded.WorkspacePremium
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.RectangleShape
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.BuildConfig
import com.example.R
import com.example.model.AppScreen
import com.example.model.AppTab
import com.example.model.ThemeMode
import com.example.ui.theme.MessaFlowBlue
import com.example.ui.theme.MessaFlowIndigo

/**
 * Full-width swipe-enabled side navigation drawer sheet following MessaFlow's branding.
 * Uses a full-size [Surface] directly instead of `ModalDrawerSheet` so the drawer
 * bypasses Material 3's built-in 360.dp max-width cap and covers 100% of the screen
 * while keeping native `ModalNavigationDrawer` horizontal swipe gestures intact.
 */
@Composable
fun MessagesNavigationDrawerSheet(
    currentScreen: AppScreen,
    selectedTab: AppTab,
    @Suppress("UNUSED_PARAMETER") isCompactWidth: Boolean,
    onSelectMessages: () -> Unit,
    onSelectArchived: () -> Unit,
    onSelectScheduled: () -> Unit,
    onSelectStarred: () -> Unit,
    onSelectMarkAllRead: () -> Unit,
    onSelectBlockAndSpam: () -> Unit,
    onSelectBlockedNumbers: () -> Unit,
    onSelectThemeMode: () -> Unit,
    onSelectAppLanguage: () -> Unit,
    onSelectBackupRestore: () -> Unit,
    onSelectSettings: () -> Unit,
    onSelectRemoveAdsInfo: () -> Unit,
    onSelectPlayGame: () -> Unit,
    onSelectHelpFeedback: () -> Unit,
    onSelectRateApp: () -> Unit,
    onSelectMoreApps: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Surface(
        modifier = modifier
            .fillMaxSize()
            .testTag("navigation_drawer_sheet"),
        color = MaterialTheme.colorScheme.background,
        contentColor = MaterialTheme.colorScheme.onBackground,
        shape = RectangleShape,
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .statusBarsPadding()
                .navigationBarsPadding()
                .verticalScroll(rememberScrollState())
                .padding(bottom = 24.dp),
        ) {
            // App icon and app name header (no back arrow)
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(start = 20.dp, end = 20.dp, top = 20.dp, bottom = 18.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(16.dp),
            ) {
                Box(
                    modifier = Modifier
                        .size(52.dp)
                        .clip(RoundedCornerShape(14.dp))
                        .background(MessaFlowBlue),
                    contentAlignment = Alignment.Center,
                ) {
                    Image(
                        painter = painterResource(id = R.drawable.ic_messaflow_logo),
                        contentDescription = stringResource(R.string.app_name),
                        contentScale = ContentScale.Crop,
                        modifier = Modifier.size(52.dp),
                    )
                }
                Text(
                    text = stringResource(R.string.app_name),
                    style = MaterialTheme.typography.headlineMedium.copy(
                        fontWeight = FontWeight.Bold,
                        fontSize = 28.sp,
                    ),
                    color = MaterialTheme.colorScheme.onBackground,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }

            // Full-width Remove ADS premium promotion card
            RemoveAdsBannerCard(
                onClick = onSelectRemoveAdsInfo,
                modifier = Modifier.padding(horizontal = 16.dp, vertical = 4.dp),
            )

            Spacer(modifier = Modifier.height(10.dp))

            // Primary menu items in exact required order
            DrawerMenuRow(
                icon = Icons.Outlined.Sms,
                label = stringResource(R.string.drawer_messages),
                selected = currentScreen is AppScreen.Home && selectedTab == AppTab.INBOX,
                onClick = onSelectMessages,
                testTag = "drawer_item_messages",
            )
            DrawerDivider()
            DrawerMenuRow(
                icon = Icons.Outlined.Archive,
                label = stringResource(R.string.drawer_archived),
                selected = currentScreen is AppScreen.Archived,
                onClick = onSelectArchived,
                testTag = "drawer_item_archived",
            )
            DrawerDivider()
            DrawerMenuRow(
                icon = Icons.Outlined.Schedule,
                label = stringResource(R.string.drawer_scheduled),
                selected = currentScreen is AppScreen.Scheduled,
                onClick = onSelectScheduled,
                testTag = "drawer_item_scheduled",
            )
            DrawerDivider()
            DrawerMenuRow(
                icon = Icons.Outlined.StarOutline,
                label = stringResource(R.string.drawer_starred),
                selected = currentScreen is AppScreen.Starred,
                onClick = onSelectStarred,
                testTag = "drawer_item_starred",
            )
            DrawerDivider()
            DrawerMenuRow(
                icon = Icons.Outlined.MarkChatRead,
                label = stringResource(R.string.drawer_mark_all_read),
                selected = false,
                onClick = onSelectMarkAllRead,
                testTag = "drawer_item_mark_all_read",
            )
            DrawerDivider()
            DrawerMenuRow(
                icon = Icons.Outlined.Block,
                label = stringResource(R.string.drawer_block_and_spam),
                selected = currentScreen is AppScreen.BlockAndSpam,
                onClick = onSelectBlockAndSpam,
                testTag = "drawer_item_block_spam",
            )
            DrawerDivider()
            DrawerMenuRow(
                icon = Icons.Outlined.PhoneDisabled,
                label = stringResource(R.string.drawer_blocked_numbers),
                selected = currentScreen is AppScreen.BlockedNumbers,
                onClick = onSelectBlockedNumbers,
                testTag = "drawer_item_blocked_numbers",
            )
            DrawerDivider()
            DrawerMenuRow(
                icon = Icons.Outlined.Brightness6,
                label = stringResource(R.string.drawer_theme_mode),
                selected = currentScreen is AppScreen.ThemeMode,
                onClick = onSelectThemeMode,
                testTag = "drawer_item_theme_mode",
            )
            DrawerDivider()
            DrawerMenuRow(
                icon = Icons.Outlined.Translate,
                label = stringResource(R.string.drawer_app_language),
                selected = currentScreen is AppScreen.LanguageSettings,
                onClick = onSelectAppLanguage,
                testTag = "drawer_item_app_language",
            )
            DrawerDivider()
            DrawerMenuRow(
                icon = Icons.Outlined.Backup,
                label = stringResource(R.string.drawer_backup_restore),
                selected = currentScreen is AppScreen.BackupRestore,
                onClick = onSelectBackupRestore,
                testTag = "drawer_item_backup_restore",
            )
            DrawerDivider()
            DrawerMenuRow(
                icon = Icons.Outlined.Settings,
                label = stringResource(R.string.settings_title),
                selected = currentScreen is AppScreen.Settings,
                onClick = onSelectSettings,
                testTag = "drawer_item_settings",
            )

            // More Option section
            Spacer(modifier = Modifier.height(22.dp))
            Text(
                text = stringResource(R.string.drawer_more_options),
                style = MaterialTheme.typography.titleMedium.copy(
                    fontWeight = FontWeight.Medium,
                    fontSize = 16.sp,
                ),
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(horizontal = 20.dp, vertical = 12.dp),
            )

            DrawerMenuRow(
                icon = Icons.Outlined.SportsEsports,
                label = stringResource(R.string.menu_play_game),
                selected = false,
                showAdTag = true,
                onClick = onSelectPlayGame,
                testTag = "drawer_item_play_game",
            )
            DrawerDivider()
            DrawerMenuRow(
                icon = Icons.AutoMirrored.Outlined.HelpOutline,
                label = stringResource(R.string.drawer_help_feedback),
                selected = false,
                onClick = onSelectHelpFeedback,
                testTag = "drawer_item_help_feedback",
            )
            DrawerDivider()
            DrawerMenuRow(
                icon = Icons.Outlined.StarOutline,
                label = stringResource(R.string.menu_rate_us),
                selected = false,
                onClick = onSelectRateApp,
                testTag = "drawer_item_rate_app",
            )
            DrawerDivider()
            DrawerMenuRow(
                icon = Icons.Outlined.Apps,
                label = stringResource(R.string.menu_more_app_ad),
                selected = false,
                showAdTag = true,
                onClick = onSelectMoreApps,
                testTag = "drawer_item_more_app",
            )
        }
    }
}

@Composable
private fun RemoveAdsBannerCard(
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val gradient = Brush.horizontalGradient(
        colors = listOf(
            Color(0xFF0EA5E9),
            MessaFlowBlue,
            MessaFlowIndigo,
            Color(0xFF7C3AED),
        )
    )
    Box(
        modifier = modifier
            .fillMaxWidth()
            .heightIn(min = 78.dp)
            .testTag("drawer_remove_ads_banner")
            .clip(RoundedCornerShape(18.dp))
            .background(gradient)
            .clickable(onClick = onClick)
            .padding(horizontal = 16.dp, vertical = 16.dp),
        contentAlignment = Alignment.Center,
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            Box(
                modifier = Modifier
                    .size(46.dp)
                    .clip(CircleShape)
                    .background(Color(0xFFF59E0B)),
                contentAlignment = Alignment.Center,
            ) {
                Icon(
                    imageVector = Icons.Rounded.WorkspacePremium,
                    contentDescription = null,
                    tint = Color.White,
                    modifier = Modifier.size(26.dp),
                )
            }
            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(2.dp),
            ) {
                Text(
                    text = stringResource(R.string.remove_ads_banner_title),
                    color = Color.White,
                    style = MaterialTheme.typography.titleLarge.copy(
                        fontWeight = FontWeight.Bold,
                        fontSize = 18.sp,
                    ),
                    maxLines = 1,
                )
                Text(
                    text = stringResource(R.string.remove_ads_subtitle),
                    color = Color.White.copy(alpha = 0.94f),
                    style = MaterialTheme.typography.bodyMedium.copy(
                        fontSize = 13.5.sp,
                        lineHeight = 18.sp,
                    ),
                    softWrap = true,
                )
            }
            Surface(
                shape = RoundedCornerShape(22.dp),
                color = Color.White,
            ) {
                Text(
                    text = stringResource(R.string.menu_get_now),
                    color = MessaFlowBlue,
                    style = MaterialTheme.typography.labelLarge.copy(
                        fontSize = 14.sp,
                        fontWeight = FontWeight.Bold,
                    ),
                    maxLines = 1,
                    modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp),
                )
            }
        }
    }
}

@Composable
private fun DrawerMenuRow(
    icon: ImageVector,
    label: String,
    selected: Boolean,
    onClick: () -> Unit,
    testTag: String,
    showAdTag: Boolean = false,
) {
    val rowBg = if (selected) {
        MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.5f)
    } else {
        Color.Transparent
    }
    val tint = if (selected) {
        MaterialTheme.colorScheme.primary
    } else {
        MaterialTheme.colorScheme.onBackground
    }
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = 58.dp)
            .testTag(testTag)
            .semantics {
                this.selected = selected
                role = Role.Button
            }
            .background(rowBg)
            .clickable(onClick = onClick)
            .padding(horizontal = 20.dp, vertical = 17.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(18.dp),
    ) {
        Box(
            modifier = Modifier.size(30.dp),
            contentAlignment = Alignment.Center,
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = tint,
                modifier = Modifier.size(26.dp),
            )
        }
        Text(
            text = label,
            color = tint,
            style = MaterialTheme.typography.bodyLarge.copy(
                fontSize = 18.sp,
                fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Normal,
            ),
            maxLines = 2,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.weight(1f),
        )
        if (showAdTag) {
            Surface(
                shape = RoundedCornerShape(4.dp),
                color = MaterialTheme.colorScheme.surfaceContainerHigh,
            ) {
                Text(
                    text = stringResource(R.string.ad_label).uppercase(),
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    style = MaterialTheme.typography.labelSmall.copy(
                        fontSize = 10.sp,
                        fontWeight = FontWeight.Bold,
                    ),
                    maxLines = 1,
                    modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp),
                )
            }
        }
    }
}

@Composable
private fun DrawerDivider() {
    HorizontalDivider(
        color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.7f),
        thickness = 0.8.dp,
    )
}

@Composable
fun ThemeModePickerDialog(
    currentMode: ThemeMode,
    onSelect: (ThemeMode) -> Unit,
    onDismiss: () -> Unit,
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(R.string.drawer_theme_mode)) },
        text = {
            Column {
                ThemeMode.entries.forEach { mode ->
                    val label = when (mode) {
                        ThemeMode.SYSTEM -> stringResource(R.string.settings_theme_system)
                        ThemeMode.LIGHT -> stringResource(R.string.settings_theme_light)
                        ThemeMode.DARK -> stringResource(R.string.settings_theme_dark)
                    }
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(min = 48.dp)
                            .testTag("drawer_theme_option_${mode.name.lowercase()}")
                            .clickable { onSelect(mode) }
                            .padding(vertical = 8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        RadioButton(
                            selected = mode == currentMode,
                            onClick = { onSelect(mode) },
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
            TextButton(onClick = onDismiss) {
                Text(stringResource(R.string.close_action))
            }
        },
    )
}

@Composable
fun MarkAllReadConfirmDialog(
    unreadCount: Int,
    onConfirm: () -> Unit,
    onDismiss: () -> Unit,
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(R.string.mark_all_read_title)) },
        text = {
            Text(
                stringResource(R.string.mark_all_read_body, unreadCount)
            )
        },
        confirmButton = {
            Button(
                onClick = onConfirm,
                modifier = Modifier.testTag("confirm_mark_all_read_button"),
            ) {
                Text(stringResource(R.string.drawer_mark_all_read))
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
fun RemoveAdsInfoDialog(
    onDismiss: () -> Unit,
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(R.string.remove_ads_title)) },
        text = { Text(stringResource(R.string.remove_ads_unavailable_body)) },
        confirmButton = {
            TextButton(onClick = onDismiss) {
                Text(stringResource(R.string.close_action))
            }
        },
    )
}

@Composable
fun HelpAndFeedbackDialog(
    onShareFeedback: () -> Unit,
    onDismiss: () -> Unit,
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(R.string.drawer_help_feedback)) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(
                    text = stringResource(R.string.help_feedback_body),
                    style = MaterialTheme.typography.bodyMedium,
                )
                Text(
                    text = "${stringResource(R.string.app_version_label)} ${BuildConfig.VERSION_NAME}",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        },
        confirmButton = {
            Button(
                onClick = onShareFeedback,
                modifier = Modifier.testTag("send_feedback_button"),
            ) {
                Text(stringResource(R.string.send_feedback_action))
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text(stringResource(R.string.close_action))
            }
        },
    )
}
