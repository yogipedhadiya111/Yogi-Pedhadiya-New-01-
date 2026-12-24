package com.example.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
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
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.outlined.Apps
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
import androidx.compose.material.icons.outlined.SportsEsports
import androidx.compose.material.icons.outlined.StarOutline
import androidx.compose.material.icons.outlined.Translate
import androidx.compose.material.icons.rounded.WorkspacePremium
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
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
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.R
import com.example.ui.theme.MessaFlowBlue
import com.example.ui.theme.MessaFlowIndigo

/**
 * Full-screen Menu screen redesigned to match Screenshot 1.
 * Retains every existing functional menu action and adds the clearly labelled
 * promotional entries (Remove Ads, Play Game, More App) with honest details dialogs
 * until external store/game/billing destinations are configured.
 */
@Composable
fun MenuScreen(
    archivedCount: Int,
    scheduledCount: Int,
    starredCount: Int,
    unreadCount: Int,
    blockedCount: Int,
    onBack: () -> Unit,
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
    onSelectRemoveAds: () -> Unit,
    onSelectHelpFeedback: () -> Unit,
    onSelectRateApp: () -> Unit,
    modifier: Modifier = Modifier,
) {
    BackHandler(onBack = onBack)
    var showPromoInfoTitleRes by remember { mutableStateOf<Int?>(null) }

    Column(
        modifier = modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
            .statusBarsPadding()
            .navigationBarsPadding()
            .verticalScroll(rememberScrollState())
            .padding(bottom = 20.dp)
            .testTag("full_menu_screen"),
    ) {
        // Header: App logo + Messages title + subtle back action
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(start = 20.dp, end = 12.dp, top = 16.dp, bottom = 14.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Box(
                modifier = Modifier
                    .size(46.dp)
                    .clip(RoundedCornerShape(13.dp))
                    .background(MessaFlowBlue),
                contentAlignment = Alignment.Center,
            ) {
                Image(
                    painter = painterResource(id = R.drawable.ic_messaflow_logo),
                    contentDescription = stringResource(R.string.app_name),
                    contentScale = ContentScale.Crop,
                    modifier = Modifier.size(46.dp),
                )
            }
            Spacer(modifier = Modifier.width(14.dp))
            Text(
                text = stringResource(R.string.app_name),
                style = MaterialTheme.typography.headlineSmall.copy(
                    fontWeight = FontWeight.Bold,
                    fontSize = 24.sp,
                ),
                color = MaterialTheme.colorScheme.onBackground,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f),
            )
            IconButton(
                onClick = onBack,
                modifier = Modifier.testTag("menu_back_button"),
            ) {
                Icon(
                    imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
                    contentDescription = stringResource(R.string.back_content_description),
                    tint = MaterialTheme.colorScheme.onBackground,
                )
            }
        }

        // Remove ADS gradient banner with Get Now pill button
        RemoveAdsGradientBanner(
            onClick = onSelectRemoveAds,
            modifier = Modifier.padding(horizontal = 16.dp, vertical = 6.dp),
        )

        Spacer(modifier = Modifier.height(6.dp))

        // Functional menu items with full-width dividers
        MenuRow(
            icon = Icons.Outlined.Sms,
            label = stringResource(R.string.drawer_messages),
            onClick = onSelectMessages,
            testTag = "menu_item_messages",
        )
        FullWidthMenuDivider()
        MenuRow(
            icon = Icons.Outlined.Archive,
            label = stringResource(R.string.drawer_archived),
            badgeCount = archivedCount,
            onClick = onSelectArchived,
            testTag = "menu_item_archived",
        )
        FullWidthMenuDivider()
        MenuRow(
            icon = Icons.Outlined.Schedule,
            label = stringResource(R.string.drawer_scheduled),
            badgeCount = scheduledCount,
            onClick = onSelectScheduled,
            testTag = "menu_item_scheduled",
        )
        FullWidthMenuDivider()
        MenuRow(
            icon = Icons.Outlined.StarOutline,
            label = stringResource(R.string.drawer_starred),
            badgeCount = starredCount,
            onClick = onSelectStarred,
            testTag = "menu_item_starred",
        )
        FullWidthMenuDivider()
        MenuRow(
            icon = Icons.Outlined.MarkChatRead,
            label = stringResource(R.string.drawer_mark_all_read),
            badgeCount = unreadCount,
            onClick = onSelectMarkAllRead,
            testTag = "menu_item_mark_all_read",
        )
        FullWidthMenuDivider()
        MenuRow(
            icon = Icons.Outlined.Block,
            label = stringResource(R.string.drawer_block_and_spam),
            onClick = onSelectBlockAndSpam,
            testTag = "menu_item_block_spam",
        )
        FullWidthMenuDivider()
        MenuRow(
            icon = Icons.Outlined.PhoneDisabled,
            label = stringResource(R.string.drawer_blocked_numbers),
            badgeCount = blockedCount,
            onClick = onSelectBlockedNumbers,
            testTag = "menu_item_blocked_numbers",
        )
        FullWidthMenuDivider()
        MenuRow(
            icon = Icons.Outlined.Brightness6,
            label = stringResource(R.string.drawer_theme_mode),
            onClick = onSelectThemeMode,
            testTag = "menu_item_theme_mode",
        )
        FullWidthMenuDivider()
        MenuRow(
            icon = Icons.Outlined.Translate,
            label = stringResource(R.string.drawer_app_language),
            onClick = onSelectAppLanguage,
            testTag = "menu_item_app_language",
        )
        FullWidthMenuDivider()
        MenuRow(
            icon = Icons.Outlined.Backup,
            label = stringResource(R.string.drawer_backup_restore),
            onClick = onSelectBackupRestore,
            testTag = "menu_item_backup_restore",
        )
        FullWidthMenuDivider()
        MenuRow(
            icon = Icons.Outlined.Settings,
            label = stringResource(R.string.settings_title),
            showAccentDot = true,
            onClick = onSelectSettings,
            testTag = "menu_item_settings",
        )

        Spacer(modifier = Modifier.height(18.dp))

        Text(
            text = stringResource(R.string.drawer_more_options),
            style = MaterialTheme.typography.titleMedium.copy(
                fontWeight = FontWeight.Medium,
            ),
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.padding(horizontal = 20.dp, vertical = 10.dp),
        )

        // Play Game (promotional, clearly labelled with Ad badge + Try Now pill)
        MenuRow(
            icon = Icons.Outlined.SportsEsports,
            label = stringResource(R.string.menu_play_game),
            showAdBadge = true,
            trailingPill = stringResource(R.string.menu_try_now),
            onClick = { showPromoInfoTitleRes = R.string.menu_play_game },
            testTag = "menu_item_play_game",
        )
        FullWidthMenuDivider()
        MenuRow(
            icon = Icons.Outlined.HelpOutline,
            label = stringResource(R.string.drawer_help_feedback),
            onClick = onSelectHelpFeedback,
            testTag = "menu_item_help_feedback",
        )
        FullWidthMenuDivider()
        MenuRow(
            icon = Icons.Outlined.StarOutline,
            label = stringResource(R.string.menu_rate_us),
            onClick = onSelectRateApp,
            testTag = "menu_item_rate_app",
        )
        FullWidthMenuDivider()
        MenuRow(
            icon = Icons.Outlined.Apps,
            label = stringResource(R.string.menu_more_app_ad),
            showAdBadge = true,
            onClick = { showPromoInfoTitleRes = R.string.menu_more_app_ad },
            testTag = "menu_item_more_app",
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
}

@Composable
private fun RemoveAdsGradientBanner(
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
            .clip(RoundedCornerShape(16.dp))
            .background(gradient)
            .clickable(onClick = onClick)
            .padding(horizontal = 14.dp, vertical = 14.dp)
            .testTag("menu_remove_ads_banner"),
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Box(
                modifier = Modifier
                    .size(42.dp)
                    .clip(CircleShape)
                    .background(Color(0xFFF59E0B)),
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
                    text = stringResource(R.string.remove_ads_banner_title),
                    color = Color.White,
                    style = MaterialTheme.typography.titleMedium.copy(
                        fontWeight = FontWeight.Bold,
                        fontSize = 17.sp,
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
                shape = RoundedCornerShape(22.dp),
                color = Color.White,
            ) {
                Text(
                    text = stringResource(R.string.menu_get_now),
                    color = MessaFlowBlue,
                    style = MaterialTheme.typography.labelLarge.copy(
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
private fun MenuRow(
    icon: ImageVector,
    label: String,
    onClick: () -> Unit,
    testTag: String,
    badgeCount: Int = 0,
    showAdBadge: Boolean = false,
    showAccentDot: Boolean = false,
    trailingPill: String? = null,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .testTag(testTag)
            .semantics { role = Role.Button }
            .clickable(onClick = onClick)
            .padding(horizontal = 20.dp, vertical = 16.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(modifier = Modifier.size(28.dp), contentAlignment = Alignment.Center) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.onBackground,
                modifier = Modifier.size(24.dp),
            )
            if (showAccentDot) {
                Box(
                    modifier = Modifier
                        .align(Alignment.TopEnd)
                        .offset(x = 2.dp, y = (-2).dp)
                        .size(8.dp)
                        .clip(CircleShape)
                        .background(Color(0xFFEF4444)),
                )
            }
            if (showAdBadge) {
                Surface(
                    shape = RoundedCornerShape(3.dp),
                    color = MaterialTheme.colorScheme.onBackground,
                    modifier = Modifier
                        .align(Alignment.BottomEnd)
                        .offset(x = 4.dp, y = 2.dp),
                ) {
                    Text(
                        text = stringResource(R.string.ad_label),
                        color = MaterialTheme.colorScheme.background,
                        style = MaterialTheme.typography.labelSmall.copy(
                            fontSize = 8.sp,
                            fontWeight = FontWeight.Bold,
                        ),
                        modifier = Modifier.padding(horizontal = 3.dp, vertical = 0.5.dp),
                    )
                }
            }
        }
        Spacer(modifier = Modifier.width(18.dp))
        Text(
            text = label,
            style = MaterialTheme.typography.bodyLarge.copy(
                fontWeight = FontWeight.Normal,
                fontSize = 17.sp,
            ),
            color = MaterialTheme.colorScheme.onBackground,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
        if (!trailingPill.isNullOrBlank()) {
            Spacer(modifier = Modifier.width(12.dp))
            Surface(
                shape = RoundedCornerShape(14.dp),
                color = Color(0xFF16A34A).copy(alpha = 0.08f),
                border = BorderStroke(1.dp, Color(0xFF16A34A).copy(alpha = 0.55f)),
            ) {
                Text(
                    text = trailingPill,
                    color = Color(0xFF15803D),
                    style = MaterialTheme.typography.labelMedium.copy(
                        fontWeight = FontWeight.Medium,
                    ),
                    maxLines = 1,
                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
                )
            }
        }
        Spacer(modifier = Modifier.weight(1f))
        if (badgeCount > 0) {
            Surface(
                shape = RoundedCornerShape(12.dp),
                color = MaterialTheme.colorScheme.surfaceContainerHigh,
            ) {
                Text(
                    text = badgeCount.toString(),
                    style = MaterialTheme.typography.labelSmall.copy(
                        fontWeight = FontWeight.SemiBold,
                    ),
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp),
                )
            }
        }
    }
}

@Composable
private fun FullWidthMenuDivider() {
    HorizontalDivider(
        color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.7f),
        thickness = 0.75.dp,
    )
}
