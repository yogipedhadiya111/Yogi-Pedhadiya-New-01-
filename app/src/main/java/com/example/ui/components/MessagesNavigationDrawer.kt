package com.example.ui.components

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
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
import androidx.compose.material.icons.outlined.Archive
import androidx.compose.material.icons.outlined.Backup
import androidx.compose.material.icons.outlined.Block
import androidx.compose.material.icons.outlined.Brightness6
import androidx.compose.material.icons.outlined.HelpOutline
import androidx.compose.material.icons.outlined.MarkChatRead
import androidx.compose.material.icons.outlined.PhoneDisabled
import androidx.compose.material.icons.outlined.Schedule
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material.icons.outlined.Sms
import androidx.compose.material.icons.outlined.StarOutline
import androidx.compose.material.icons.outlined.Translate
import androidx.compose.material.icons.rounded.Sms
import androidx.compose.material.icons.rounded.WorkspacePremium
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalDrawerSheet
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
import com.example.model.ThemeMode
import com.example.ui.theme.MessagesBlue

/**
 * Full-height navigation drawer matching the dark charcoal reference screenshots.
 * Adapts width across compact phones (near full-screen) and larger screens.
 *
 * Play Game and More Apps are intentionally hidden because no real sponsored/ad
 * destinations are configured in this project.
 */
@Composable
fun MessagesNavigationDrawerSheet(
    currentScreen: AppScreen,
    archivedCount: Int,
    scheduledCount: Int,
    starredCount: Int,
    unreadCount: Int,
    blockedCount: Int,
    isCompactWidth: Boolean,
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
    onSelectHelpFeedback: () -> Unit,
    onSelectRateApp: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val sheetModifier = if (isCompactWidth) {
        modifier
            .fillMaxWidth(0.92f)
            .fillMaxHeight()
    } else {
        modifier
            .width(360.dp)
            .fillMaxHeight()
    }

    ModalDrawerSheet(
        modifier = sheetModifier,
        drawerContainerColor = MaterialTheme.colorScheme.background,
        drawerContentColor = MaterialTheme.colorScheme.onBackground,
        drawerShape = RoundedCornerShape(0.dp),
    ) {
        Column(
            modifier = Modifier
                .fillMaxHeight()
                .statusBarsPadding()
                .navigationBarsPadding()
                .verticalScroll(rememberScrollState())
                .padding(bottom = 16.dp),
        ) {
            // App icon + title header
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 20.dp, vertical = 18.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(14.dp),
            ) {
                Box(
                    modifier = Modifier
                        .size(44.dp)
                        .clip(RoundedCornerShape(12.dp))
                        .background(MessagesBlue),
                    contentAlignment = Alignment.Center,
                ) {
                    Image(
                        painter = painterResource(id = R.drawable.app_icon_foreground_1797958672940),
                        contentDescription = stringResource(R.string.app_name),
                        contentScale = ContentScale.Crop,
                        modifier = Modifier.size(44.dp),
                    )
                }
                Text(
                    text = stringResource(R.string.app_name),
                    style = MaterialTheme.typography.headlineSmall.copy(
                        fontWeight = FontWeight.Bold,
                    ),
                    color = MaterialTheme.colorScheme.onBackground,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }

            Spacer(modifier = Modifier.height(4.dp))

            // Primary menu items in exact requested order
            DrawerMenuRow(
                icon = if (currentScreen is AppScreen.Home) Icons.Rounded.Sms else Icons.Outlined.Sms,
                label = stringResource(R.string.drawer_messages),
                selected = currentScreen is AppScreen.Home,
                onClick = onSelectMessages,
                testTag = "drawer_item_messages",
            )
            DrawerDivider()
            DrawerMenuRow(
                icon = Icons.Outlined.Archive,
                label = stringResource(R.string.drawer_archived),
                selected = currentScreen is AppScreen.Archived,
                badgeCount = archivedCount,
                onClick = onSelectArchived,
                testTag = "drawer_item_archived",
            )
            DrawerDivider()
            DrawerMenuRow(
                icon = Icons.Outlined.Schedule,
                label = stringResource(R.string.drawer_scheduled),
                selected = currentScreen is AppScreen.Scheduled,
                badgeCount = scheduledCount,
                onClick = onSelectScheduled,
                testTag = "drawer_item_scheduled",
            )
            DrawerDivider()
            DrawerMenuRow(
                icon = Icons.Outlined.StarOutline,
                label = stringResource(R.string.drawer_starred),
                selected = currentScreen is AppScreen.Starred,
                badgeCount = starredCount,
                onClick = onSelectStarred,
                testTag = "drawer_item_starred",
            )
            DrawerDivider()
            DrawerMenuRow(
                icon = Icons.Outlined.MarkChatRead,
                label = stringResource(R.string.drawer_mark_all_read),
                selected = false,
                badgeCount = unreadCount,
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
                badgeCount = blockedCount,
                onClick = onSelectBlockedNumbers,
                testTag = "drawer_item_blocked_numbers",
            )
            DrawerDivider()
            DrawerMenuRow(
                icon = Icons.Outlined.Brightness6,
                label = stringResource(R.string.drawer_theme_mode),
                selected = false,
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

            // More Options section (Play Game & More Apps omitted — no real destinations configured)
            Spacer(modifier = Modifier.height(14.dp))
            Text(
                text = stringResource(R.string.drawer_more_options),
                style = MaterialTheme.typography.labelLarge,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(horizontal = 20.dp, vertical = 10.dp),
            )

            DrawerMenuRow(
                icon = Icons.Outlined.HelpOutline,
                label = stringResource(R.string.drawer_help_feedback),
                selected = false,
                onClick = onSelectHelpFeedback,
                testTag = "drawer_item_help_feedback",
            )
            DrawerDivider()
            DrawerMenuRow(
                icon = Icons.Outlined.StarOutline,
                label = stringResource(R.string.drawer_rate_app),
                selected = false,
                onClick = onSelectRateApp,
                testTag = "drawer_item_rate_app",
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
            Color(0xFF0A8CFF),
            Color(0xFF2F7CF6),
            Color(0xFF6B5CE7),
        )
    )
    Box(
        modifier = modifier
            .fillMaxWidth()
            .testTag("drawer_remove_ads_banner")
            .clip(RoundedCornerShape(16.dp))
            .background(gradient)
            .clickable(onClick = onClick)
            .padding(horizontal = 14.dp, vertical = 12.dp),
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Box(
                modifier = Modifier
                    .size(40.dp)
                    .clip(CircleShape)
                    .background(Color(0xFFF5B82E)),
                contentAlignment = Alignment.Center,
            ) {
                Icon(
                    imageVector = Icons.Rounded.WorkspacePremium,
                    contentDescription = null,
                    tint = Color.White,
                    modifier = Modifier.size(24.dp),
                )
            }
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = stringResource(R.string.remove_ads_title),
                    color = Color.White,
                    style = MaterialTheme.typography.titleMedium.copy(
                        fontWeight = FontWeight.Bold,
                        fontSize = 16.sp,
                    ),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                Text(
                    text = stringResource(R.string.remove_ads_subtitle),
                    color = Color.White.copy(alpha = 0.92f),
                    style = MaterialTheme.typography.bodySmall,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )
            }
            Surface(
                shape = RoundedCornerShape(20.dp),
                color = Color.White,
            ) {
                Text(
                    text = stringResource(R.string.remove_ads_unavailable_chip),
                    color = Color(0xFF1E5ED6),
                    style = MaterialTheme.typography.labelLarge.copy(
                        fontWeight = FontWeight.SemiBold,
                    ),
                    maxLines = 1,
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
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
    badgeCount: Int = 0,
) {
    val rowBg = if (selected) {
        MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.55f)
    } else {
        Color.Transparent
    }
    val tint = if (selected) {
        MaterialTheme.colorScheme.secondary
    } else {
        MaterialTheme.colorScheme.onBackground
    }
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .testTag(testTag)
            .semantics {
                this.selected = selected
                role = Role.Button
            }
            .background(rowBg)
            .clickable(onClick = onClick)
            .padding(horizontal = 20.dp, vertical = 15.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(18.dp),
    ) {
        Icon(
            imageVector = icon,
            contentDescription = null,
            tint = tint,
            modifier = Modifier.size(24.dp),
        )
        Text(
            text = label,
            color = tint,
            style = MaterialTheme.typography.bodyLarge.copy(
                fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Medium,
            ),
            maxLines = 2,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.weight(1f),
        )
        if (badgeCount > 0) {
            Surface(
                shape = RoundedCornerShape(12.dp),
                color = if (selected) {
                    MaterialTheme.colorScheme.primary.copy(alpha = 0.35f)
                } else {
                    MaterialTheme.colorScheme.surfaceContainerHigh
                },
            ) {
                Text(
                    text = badgeCount.toString(),
                    style = MaterialTheme.typography.labelSmall.copy(
                        fontWeight = FontWeight.SemiBold,
                    ),
                    color = if (selected) {
                        MaterialTheme.colorScheme.secondary
                    } else {
                        MaterialTheme.colorScheme.onSurfaceVariant
                    },
                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp),
                )
            }
        }
    }
}

@Composable
private fun DrawerDivider() {
    HorizontalDivider(
        color = MaterialTheme.colorScheme.outlineVariant,
        thickness = 0.75.dp,
        modifier = Modifier.padding(horizontal = 20.dp),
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
