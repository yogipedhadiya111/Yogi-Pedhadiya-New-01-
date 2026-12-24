package com.example.ui.components

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.AutoAwesome
import androidx.compose.material.icons.outlined.Call
import androidx.compose.material.icons.outlined.CreditCard
import androidx.compose.material.icons.outlined.Inbox
import androidx.compose.material.icons.outlined.LocalOffer
import androidx.compose.material.icons.outlined.MailOutline
import androidx.compose.material.icons.outlined.Password
import androidx.compose.material.icons.outlined.PersonOutline
import androidx.compose.material.icons.rounded.Call
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Email
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material.icons.rounded.Person
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.NavigationRailItemDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.material3.ripple
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.R
import com.example.model.AppTab
import com.example.model.MessageCategory
import com.example.ui.theme.AvatarInitialInk
import com.example.ui.theme.AvatarPalette
import com.example.ui.theme.LocalMessagesExtraColors
import com.example.ui.theme.MessagesBlue
import com.example.ui.theme.PlusJakartaSans

@Composable
fun SenderAvatar(
    initial: String,
    colorIndex: Int,
    size: Dp = 46.dp,
    isPhoneNumberOnly: Boolean = false,
    modifier: Modifier = Modifier,
) {
    val bgColor = if (isPhoneNumberOnly) {
        Color(0xFFD6E6FF)
    } else {
        AvatarPalette[colorIndex.mod(AvatarPalette.size)]
    }
    Box(
        modifier = modifier
            .size(size)
            .clip(CircleShape)
            .background(bgColor),
        contentAlignment = Alignment.Center,
    ) {
        if (isPhoneNumberOnly) {
            Icon(
                imageVector = Icons.Rounded.Person,
                contentDescription = null,
                tint = MessagesBlue,
                modifier = Modifier.size((size.value * 0.54f).dp),
            )
        } else {
            Text(
                text = initial,
                color = AvatarInitialInk,
                style = MaterialTheme.typography.titleMedium.copy(
                    fontWeight = FontWeight.SemiBold,
                    fontSize = (size.value * 0.4f).sp,
                ),
                maxLines = 1,
            )
        }
    }
}

@Composable
fun CategoryChipsRow(
    selectedCategory: MessageCategory,
    categoryCounts: Map<MessageCategory, Int>,
    onCategorySelected: (MessageCategory) -> Unit,
    modifier: Modifier = Modifier,
) {
    val otherCount = categoryCounts[MessageCategory.OTHER] ?: 0
    val visibleCategories = remember(otherCount, selectedCategory) {
        MessageCategory.entries.filter { cat ->
            cat != MessageCategory.OTHER || otherCount > 0 || selectedCategory == MessageCategory.OTHER
        }
    }

    Row(
        modifier = modifier
            .fillMaxWidth()
            .horizontalScroll(rememberScrollState())
            .padding(horizontal = 16.dp, vertical = 2.dp),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        visibleCategories.forEach { category ->
            val isSelected = category == selectedCategory
            val bgColor by animateColorAsState(
                targetValue = if (isSelected) MaterialTheme.colorScheme.primary
                else MaterialTheme.colorScheme.surfaceContainer,
                animationSpec = spring(),
                label = "chip_bg",
            )
            val contentColor by animateColorAsState(
                targetValue = if (isSelected) Color.White
                else MaterialTheme.colorScheme.onSurface,
                animationSpec = spring(),
                label = "chip_fg",
            )
            val icon = categoryIcon(category)
            val labelText = stringResource(categoryLabelRes(category))
            val count = categoryCounts[category] ?: 0
            val showCount = isSelected && categoryCounts.isNotEmpty()

            Surface(
                modifier = Modifier
                    .testTag("category_chip_${category.name.lowercase()}")
                    .minimumInteractiveComponentSize()
                    .clip(RoundedCornerShape(22.dp))
                    .semantics {
                        selected = isSelected
                        role = Role.Tab
                    }
                    .clickable(
                        onClick = { onCategorySelected(category) },
                    ),
                shape = RoundedCornerShape(22.dp),
                color = bgColor,
                border = if (isSelected) null else BorderStroke(
                    width = 1.dp,
                    color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.7f),
                ),
            ) {
                Row(
                    modifier = Modifier.padding(
                        horizontal = if (icon == null) 14.dp else 12.dp,
                        vertical = 8.dp,
                    ),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    if (icon != null) {
                        Icon(
                            imageVector = icon,
                            contentDescription = null,
                            tint = contentColor,
                            modifier = Modifier.size(17.dp),
                        )
                    }
                    Text(
                        text = labelText,
                        color = contentColor,
                        style = MaterialTheme.typography.labelLarge.copy(
                            fontWeight = if (isSelected) FontWeight.SemiBold else FontWeight.Medium,
                        ),
                        maxLines = 1,
                    )
                    if (showCount) {
                        Surface(
                            shape = CircleShape,
                            color = Color.White,
                        ) {
                            Text(
                                text = count.toString(),
                                color = MaterialTheme.colorScheme.primary,
                                style = MaterialTheme.typography.labelSmall.copy(
                                    fontWeight = FontWeight.Bold,
                                ),
                                maxLines = 1,
                                modifier = Modifier
                                    .testTag("category_count_${category.name.lowercase()}")
                                    .padding(horizontal = 6.dp, vertical = 1.dp),
                            )
                        }
                    }
                }
            }
        }
    }
}

fun categoryLabelRes(category: MessageCategory): Int = when (category) {
    MessageCategory.ALL -> R.string.category_all
    MessageCategory.PERSONAL -> R.string.category_personal
    MessageCategory.TRANSACTIONS -> R.string.category_transactions
    MessageCategory.OTPS -> R.string.category_otps
    MessageCategory.OFFERS -> R.string.category_offers
    MessageCategory.OTHER -> R.string.category_other
}

fun categoryIcon(category: MessageCategory): ImageVector? = when (category) {
    MessageCategory.ALL -> null
    MessageCategory.PERSONAL -> Icons.Outlined.PersonOutline
    MessageCategory.TRANSACTIONS -> Icons.Outlined.CreditCard
    MessageCategory.OTPS -> Icons.Outlined.Password
    MessageCategory.OFFERS -> Icons.Outlined.LocalOffer
    MessageCategory.OTHER -> Icons.Outlined.Inbox
}

@Composable
fun ChangeCategoryDialog(
    currentCategory: MessageCategory,
    autoCategory: MessageCategory,
    isManualCategory: Boolean,
    onSelectCategory: (MessageCategory?) -> Unit,
    onDismiss: () -> Unit,
) {
    val assignable = remember {
        MessageCategory.entries.filter { it != MessageCategory.ALL }
    }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(R.string.change_category_title)) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                assignable.forEach { cat ->
                    val isCurrent = cat == currentCategory
                    val icon = categoryIcon(cat)
                    Surface(
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("pick_category_${cat.name.lowercase()}")
                            .minimumInteractiveComponentSize()
                            .clip(RoundedCornerShape(12.dp))
                            .clickable { onSelectCategory(cat) },
                        shape = RoundedCornerShape(12.dp),
                        color = if (isCurrent) {
                            MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.55f)
                        } else {
                            Color.Transparent
                        },
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 12.dp, vertical = 10.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(12.dp),
                        ) {
                            if (icon != null) {
                                Icon(
                                    imageVector = icon,
                                    contentDescription = null,
                                    tint = if (isCurrent) {
                                        MaterialTheme.colorScheme.primary
                                    } else {
                                        MaterialTheme.colorScheme.onSurfaceVariant
                                    },
                                    modifier = Modifier.size(20.dp),
                                )
                            }
                            Text(
                                text = stringResource(categoryLabelRes(cat)),
                                style = MaterialTheme.typography.bodyLarge,
                                color = MaterialTheme.colorScheme.onSurface,
                                modifier = Modifier.weight(1f),
                            )
                            if (isCurrent) {
                                Icon(
                                    imageVector = Icons.Rounded.Check,
                                    contentDescription = stringResource(R.string.selected_content_description),
                                    tint = MaterialTheme.colorScheme.primary,
                                    modifier = Modifier.size(20.dp),
                                )
                            }
                        }
                    }
                }
            }
        },
        confirmButton = {
            if (isManualCategory) {
                TextButton(
                    onClick = { onSelectCategory(null) },
                    modifier = Modifier.testTag("reset_category_auto_button"),
                ) {
                    val autoLabel = stringResource(categoryLabelRes(autoCategory))
                    Text("${stringResource(R.string.reset_to_auto_action)} ($autoLabel)")
                }
            } else {
                TextButton(onClick = onDismiss) {
                    Text(stringResource(R.string.close_action))
                }
            }
        },
        dismissButton = {
            if (isManualCategory) {
                TextButton(onClick = onDismiss) {
                    Text(stringResource(R.string.cancel_action))
                }
            }
        },
    )
}

/**
 * Floating rounded pill bottom navigation bar matching the reference screenshots.
 * Respects system navigation bar insets properly.
 */
@Composable
fun FloatingBottomNavBar(
    selectedTab: AppTab,
    onTabSelected: (AppTab) -> Unit,
    modifier: Modifier = Modifier,
    applyNavigationBarsPadding: Boolean = true,
) {
    val extraColors = LocalMessagesExtraColors.current
    Box(
        modifier = modifier
            .fillMaxWidth()
            .then(if (applyNavigationBarsPadding) Modifier.navigationBarsPadding() else Modifier)
            .padding(horizontal = 20.dp, vertical = 10.dp),
        contentAlignment = Alignment.Center,
    ) {
        Surface(
            modifier = Modifier
                .fillMaxWidth()
                .shadow(
                    elevation = if (extraColors.isDark) 10.dp else 6.dp,
                    shape = RoundedCornerShape(34.dp),
                    ambientColor = Color.Black.copy(alpha = 0.45f),
                    spotColor = Color.Black.copy(alpha = 0.45f),
                ),
            shape = RoundedCornerShape(34.dp),
            color = extraColors.floatingNavBar,
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 12.dp, vertical = 8.dp),
                horizontalArrangement = Arrangement.SpaceEvenly,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                FloatingNavItem(
                    label = stringResource(R.string.tab_inbox),
                    selected = selectedTab == AppTab.INBOX,
                    onClick = { onTabSelected(AppTab.INBOX) },
                    testTag = "nav_tab_inbox",
                    modifier = Modifier.weight(1f),
                    iconContent = { tint ->
                        Icon(
                            imageVector = if (selectedTab == AppTab.INBOX) {
                                Icons.Rounded.Email
                            } else {
                                Icons.Outlined.MailOutline
                            },
                            contentDescription = null,
                            tint = tint,
                            modifier = Modifier.size(23.dp),
                        )
                    },
                )
                FloatingNavItem(
                    label = stringResource(R.string.tab_ai_chat),
                    selected = selectedTab == AppTab.AI_CHAT,
                    onClick = { onTabSelected(AppTab.AI_CHAT) },
                    testTag = "nav_tab_ai_chat",
                    modifier = Modifier.weight(1f),
                    iconContent = { _ ->
                        AiBadgeIcon(selected = selectedTab == AppTab.AI_CHAT)
                    },
                )
                FloatingNavItem(
                    label = stringResource(R.string.tab_calls),
                    selected = selectedTab == AppTab.CALLS,
                    onClick = { onTabSelected(AppTab.CALLS) },
                    testTag = "nav_tab_calls",
                    modifier = Modifier.weight(1f),
                    iconContent = { tint ->
                        Icon(
                            imageVector = if (selectedTab == AppTab.CALLS) {
                                Icons.Rounded.Call
                            } else {
                                Icons.Outlined.Call
                            },
                            contentDescription = null,
                            tint = tint,
                            modifier = Modifier.size(23.dp),
                        )
                    },
                )
            }
        }
    }
}

@Composable
private fun FloatingNavItem(
    label: String,
    selected: Boolean,
    onClick: () -> Unit,
    testTag: String,
    modifier: Modifier = Modifier,
    iconContent: @Composable (Color) -> Unit,
) {
    val activeColor = MaterialTheme.colorScheme.secondary
    val inactiveColor = MaterialTheme.colorScheme.onSurfaceVariant
    val tint by animateColorAsState(
        targetValue = if (selected) activeColor else inactiveColor,
        animationSpec = spring(),
        label = "nav_tint",
    )
    Column(
        modifier = modifier
            .testTag(testTag)
            .minimumInteractiveComponentSize()
            .clip(RoundedCornerShape(22.dp))
            .semantics {
                this.selected = selected
                role = Role.Tab
                contentDescription = label
            }
            .clickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = ripple(bounded = true),
                onClick = onClick,
            )
            .padding(vertical = 6.dp, horizontal = 4.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(3.dp),
    ) {
        Box(
            modifier = Modifier.height(28.dp),
            contentAlignment = Alignment.Center,
        ) {
            iconContent(tint)
        }
        Text(
            text = label,
            color = tint,
            style = MaterialTheme.typography.labelSmall.copy(
                fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Medium,
            ),
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
    }
}

@Composable
fun AiBadgeIcon(selected: Boolean) {
    Box(contentAlignment = Alignment.Center) {
        Box(
            modifier = Modifier
                .size(28.dp)
                .clip(CircleShape)
                .background(if (selected) Color.White else MaterialTheme.colorScheme.onSurface.copy(alpha = 0.92f)),
            contentAlignment = Alignment.Center,
        ) {
            Text(
                text = "Ai",
                color = MessagesBlue,
                fontFamily = PlusJakartaSans,
                fontWeight = FontWeight.Bold,
                fontSize = 12.sp,
                letterSpacing = (-0.4).sp,
                maxLines = 1,
            )
        }
        Icon(
            imageVector = Icons.Outlined.AutoAwesome,
            contentDescription = null,
            tint = if (selected) MessagesBlue else MessagesBlue.copy(alpha = 0.85f),
            modifier = Modifier
                .size(10.dp)
                .align(Alignment.TopEnd)
                .offset(x = 2.dp, y = (-2).dp),
        )
    }
}

@Composable
fun SideNavigationRail(
    selectedTab: AppTab,
    onTabSelected: (AppTab) -> Unit,
    modifier: Modifier = Modifier,
) {
    NavigationRail(
        modifier = modifier,
        containerColor = MaterialTheme.colorScheme.surface,
    ) {
        Spacer(modifier = Modifier.height(16.dp))
        NavigationRailItem(
            selected = selectedTab == AppTab.INBOX,
            onClick = { onTabSelected(AppTab.INBOX) },
            icon = {
                Icon(
                    imageVector = if (selectedTab == AppTab.INBOX) Icons.Rounded.Email else Icons.Outlined.MailOutline,
                    contentDescription = stringResource(R.string.tab_inbox),
                )
            },
            label = { Text(stringResource(R.string.tab_inbox)) },
            colors = NavigationRailItemDefaults.colors(
                selectedIconColor = Color.White,
                selectedTextColor = MaterialTheme.colorScheme.secondary,
                indicatorColor = MaterialTheme.colorScheme.primary,
            ),
            modifier = Modifier.testTag("rail_tab_inbox"),
        )
        NavigationRailItem(
            selected = selectedTab == AppTab.AI_CHAT,
            onClick = { onTabSelected(AppTab.AI_CHAT) },
            icon = { AiBadgeIcon(selected = selectedTab == AppTab.AI_CHAT) },
            label = { Text(stringResource(R.string.tab_ai_chat)) },
            colors = NavigationRailItemDefaults.colors(
                selectedTextColor = MaterialTheme.colorScheme.secondary,
                indicatorColor = MaterialTheme.colorScheme.primaryContainer,
            ),
            modifier = Modifier.testTag("rail_tab_ai_chat"),
        )
        NavigationRailItem(
            selected = selectedTab == AppTab.CALLS,
            onClick = { onTabSelected(AppTab.CALLS) },
            icon = {
                Icon(
                    imageVector = if (selectedTab == AppTab.CALLS) Icons.Rounded.Call else Icons.Outlined.Call,
                    contentDescription = stringResource(R.string.tab_calls),
                )
            },
            label = { Text(stringResource(R.string.tab_calls)) },
            colors = NavigationRailItemDefaults.colors(
                selectedIconColor = Color.White,
                selectedTextColor = MaterialTheme.colorScheme.secondary,
                indicatorColor = MaterialTheme.colorScheme.primary,
            ),
            modifier = Modifier.testTag("rail_tab_calls"),
        )
    }
}

/**
 * Labelled, visually separated Ad placeholder card.
 * Never personalized from SMS/OTP/contact content and never placed near OTP copy or send/delete actions.
 */
@Composable
fun AdPlaceholderCard(
    unavailable: Boolean,
    modifier: Modifier = Modifier,
) {
    Surface(
        modifier = modifier
            .fillMaxWidth()
            .testTag("ad_placeholder_card"),
        shape = RoundedCornerShape(16.dp),
        color = MaterialTheme.colorScheme.surfaceContainerLow,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
    ) {
        if (unavailable) {
            Row(
                modifier = Modifier.padding(horizontal = 14.dp, vertical = 12.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                Icon(
                    imageVector = Icons.Rounded.Info,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.size(18.dp),
                )
                Text(
                    text = stringResource(R.string.ad_unavailable_label),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        } else {
            Row(
                modifier = Modifier.padding(horizontal = 14.dp, vertical = 12.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                Surface(
                    shape = RoundedCornerShape(6.dp),
                    color = MaterialTheme.colorScheme.surfaceContainerHigh,
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
                ) {
                    Text(
                        text = stringResource(R.string.ad_label),
                        style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp),
                    )
                }
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = stringResource(R.string.ad_placeholder_title),
                        style = MaterialTheme.typography.titleSmall,
                        color = MaterialTheme.colorScheme.onSurface,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                    Text(
                        text = stringResource(R.string.ad_placeholder_body),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }
        }
    }
}
