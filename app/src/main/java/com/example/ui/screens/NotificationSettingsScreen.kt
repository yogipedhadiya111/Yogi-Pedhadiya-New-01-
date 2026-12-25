package com.example.ui.screens

import android.Manifest
import android.app.DatePickerDialog
import android.app.TimePickerDialog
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
import androidx.compose.foundation.layout.heightIn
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
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material.icons.outlined.Cake
import androidx.compose.material.icons.outlined.Celebration
import androidx.compose.material.icons.outlined.DeleteOutline
import androidx.compose.material.icons.outlined.Insights
import androidx.compose.material.icons.outlined.Lightbulb
import androidx.compose.material.icons.outlined.NightsStay
import androidx.compose.material.icons.outlined.Notifications
import androidx.compose.material.icons.outlined.NotificationsOff
import androidx.compose.material.icons.outlined.Schedule
import androidx.compose.material.icons.outlined.Translate
import androidx.compose.material.icons.outlined.WbSunny
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Remove
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.model.AppPreferencesState
import com.example.notifications.NotificationHelper
import com.example.notifications.db.EngagementStats
import com.example.notifications.db.PersonalOccasionEntity
import kotlinx.coroutines.launch
import java.text.DateFormatSymbols
import java.util.Calendar
import java.util.Locale

@Composable
fun NotificationSettingsScreen(
    prefs: AppPreferencesState,
    personalOccasions: List<PersonalOccasionEntity>,
    stats: EngagementStats,
    onBack: () -> Unit,
    onQuickAccessToggled: (Boolean) -> Unit,
    onMorningToggled: (Boolean) -> Unit,
    onNightToggled: (Boolean) -> Unit,
    onFestivalToggled: (Boolean) -> Unit,
    onFeatureToggled: (Boolean) -> Unit,
    onMorningTimeChanged: (hour: Int, minute: Int) -> Unit,
    onNightTimeChanged: (hour: Int, minute: Int) -> Unit,
    onLanguageChanged: (String) -> Unit,
    onRegionalPrefsChanged: (indian: Boolean, intl: Boolean, personal: Boolean) -> Unit,
    onQuietHoursChanged: (startHour: Int, endHour: Int) -> Unit,
    onDisableAllEngagement: () -> Unit,
    onAddPersonalOccasion: (title: String, personName: String, month: Int, day: Int, type: String, note: String) -> Unit,
    onDeletePersonalOccasion: (Int) -> Unit,
    onShowMessage: (String) -> Unit,
    modifier: Modifier = Modifier,
) {
    BackHandler(onBack = onBack)
    val context = LocalContext.current
    val scope = rememberCoroutineScope()

    var pendingToggleAction by remember { mutableStateOf<(() -> Unit)?>(null) }
    var showLanguageDialog by remember { mutableStateOf(false) }
    var showQuietHoursDialog by remember { mutableStateOf(false) }
    var showAddOccasionDialog by remember { mutableStateOf(false) }

    val permissionNeededMsg = stringResource(R.string.settings_notif_permission_needed)
    val previewSentMsg = stringResource(R.string.notif_preview_sent)
    val disabledAllMsg = stringResource(R.string.notif_disabled_all_notice)

    val permissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission(),
    ) { granted ->
        val action = pendingToggleAction
        pendingToggleAction = null
        if (granted) {
            action?.invoke()
        } else {
            onShowMessage(permissionNeededMsg)
        }
    }

    fun requirePermissionThen(action: () -> Unit) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
            !NotificationHelper.hasNotificationPermission(context)
        ) {
            pendingToggleAction = action
            permissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
        } else {
            action()
        }
    }

    Column(
        modifier = modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
            .statusBarsPadding()
            .navigationBarsPadding()
            .testTag("notification_settings_screen"),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 4.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            IconButton(
                onClick = onBack,
                modifier = Modifier.testTag("notif_settings_back_button"),
            ) {
                Icon(
                    imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
                    contentDescription = stringResource(R.string.back_content_description),
                    tint = MaterialTheme.colorScheme.onSurface,
                )
            }
            Text(
                text = stringResource(R.string.notif_settings_title),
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
                // Quick Access & Master Disable Card
                NotifCard {
                    NotifSwitchRow(
                        icon = Icons.Outlined.Notifications,
                        title = stringResource(R.string.settings_quick_access_title),
                        subtitle = stringResource(R.string.settings_quick_access_subtitle),
                        checked = prefs.quickAccessNotificationEnabled,
                        onCheckedChange = { checked ->
                            if (checked) requirePermissionThen { onQuickAccessToggled(true) }
                            else onQuickAccessToggled(false)
                        },
                        testTag = "notif_quick_access_switch",
                    )
                    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                    Spacer(modifier = Modifier.height(10.dp))
                    OutlinedButton(
                        onClick = {
                            onDisableAllEngagement()
                            onShowMessage(disabledAllMsg)
                        },
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("notif_disable_all_button"),
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.NotificationsOff,
                            contentDescription = null,
                            modifier = Modifier.size(18.dp),
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(stringResource(R.string.notif_settings_disable_all))
                    }
                    Spacer(modifier = Modifier.height(4.dp))
                    Text(
                        text = stringResource(R.string.notif_settings_disable_all_sub),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }

                // Daily Greetings & Reminders
                NotifCard {
                    NotifSectionLabel(stringResource(R.string.notif_section_greetings))
                    Spacer(modifier = Modifier.height(6.dp))
                    NotifSwitchRow(
                        icon = Icons.Outlined.WbSunny,
                        title = stringResource(R.string.notif_morning_title),
                        subtitle = stringResource(R.string.notif_morning_sub),
                        checked = prefs.morningNotificationsEnabled,
                        onCheckedChange = { checked ->
                            if (checked) requirePermissionThen { onMorningToggled(true) }
                            else onMorningToggled(false)
                        },
                        testTag = "notif_morning_switch",
                    )
                    NotifClickableRow(
                        icon = Icons.Outlined.Schedule,
                        title = stringResource(R.string.notif_morning_time),
                        subtitle = formatTime(prefs.morningHour, prefs.morningMinute),
                        onClick = {
                            TimePickerDialog(
                                context,
                                { _, h, m -> onMorningTimeChanged(h, m) },
                                prefs.morningHour,
                                prefs.morningMinute,
                                false,
                            ).show()
                        },
                        testTag = "notif_morning_time_row",
                    )
                    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                    NotifSwitchRow(
                        icon = Icons.Outlined.NightsStay,
                        title = stringResource(R.string.notif_night_title),
                        subtitle = stringResource(R.string.notif_night_sub),
                        checked = prefs.nightNotificationsEnabled,
                        onCheckedChange = { checked ->
                            if (checked) requirePermissionThen { onNightToggled(true) }
                            else onNightToggled(false)
                        },
                        testTag = "notif_night_switch",
                    )
                    NotifClickableRow(
                        icon = Icons.Outlined.Schedule,
                        title = stringResource(R.string.notif_night_time),
                        subtitle = formatTime(prefs.nightHour, prefs.nightMinute),
                        onClick = {
                            TimePickerDialog(
                                context,
                                { _, h, m -> onNightTimeChanged(h, m) },
                                prefs.nightHour,
                                prefs.nightMinute,
                                false,
                            ).show()
                        },
                        testTag = "notif_night_time_row",
                    )
                    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                    NotifSwitchRow(
                        icon = Icons.Outlined.Celebration,
                        title = stringResource(R.string.notif_festival_title),
                        subtitle = stringResource(R.string.notif_festival_sub),
                        checked = prefs.festivalNotificationsEnabled,
                        onCheckedChange = { checked ->
                            if (checked) requirePermissionThen { onFestivalToggled(true) }
                            else onFestivalToggled(false)
                        },
                        testTag = "notif_festival_switch",
                    )
                    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                    NotifSwitchRow(
                        icon = Icons.Outlined.Lightbulb,
                        title = stringResource(R.string.notif_feature_title),
                        subtitle = stringResource(R.string.notif_feature_sub),
                        checked = prefs.featureNotificationsEnabled,
                        onCheckedChange = { checked ->
                            if (checked) requirePermissionThen { onFeatureToggled(true) }
                            else onFeatureToggled(false)
                        },
                        testTag = "notif_feature_switch",
                    )
                    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                    NotifClickableRow(
                        icon = Icons.Outlined.Schedule,
                        title = stringResource(R.string.settings_quiet_hours_title),
                        subtitle = stringResource(
                            R.string.settings_quiet_hours_summary,
                            prefs.quietHoursStartHour,
                            prefs.quietHoursEndHour,
                        ),
                        onClick = { showQuietHoursDialog = true },
                        testTag = "notif_quiet_hours_row",
                    )
                }

                // Language & Regional Festival Preferences
                NotifCard {
                    NotifSectionLabel(stringResource(R.string.notif_section_language_region))
                    Spacer(modifier = Modifier.height(6.dp))
                    NotifClickableRow(
                        icon = Icons.Outlined.Translate,
                        title = stringResource(R.string.notif_language_title),
                        subtitle = notificationLangLabel(prefs.notificationLanguage),
                        onClick = { showLanguageDialog = true },
                        testTag = "notif_language_row",
                    )
                    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                    NotifSwitchRow(
                        icon = Icons.Outlined.Celebration,
                        title = stringResource(R.string.notif_region_indian),
                        subtitle = stringResource(R.string.notif_region_indian_sub),
                        checked = prefs.includeIndianFestivals,
                        onCheckedChange = {
                            onRegionalPrefsChanged(it, prefs.includeInternationalDays, prefs.includePersonalOccasions)
                        },
                        testTag = "notif_region_indian_switch",
                    )
                    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                    NotifSwitchRow(
                        icon = Icons.Outlined.Celebration,
                        title = stringResource(R.string.notif_region_intl),
                        subtitle = stringResource(R.string.notif_region_intl_sub),
                        checked = prefs.includeInternationalDays,
                        onCheckedChange = {
                            onRegionalPrefsChanged(prefs.includeIndianFestivals, it, prefs.includePersonalOccasions)
                        },
                        testTag = "notif_region_intl_switch",
                    )
                    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                    NotifSwitchRow(
                        icon = Icons.Outlined.Cake,
                        title = stringResource(R.string.notif_region_personal),
                        subtitle = stringResource(R.string.notif_region_personal_sub),
                        checked = prefs.includePersonalOccasions,
                        onCheckedChange = {
                            onRegionalPrefsChanged(prefs.includeIndianFestivals, prefs.includeInternationalDays, it)
                        },
                        testTag = "notif_region_personal_switch",
                    )
                }

                // User-created Personal Occasions (Birthdays, Anniversaries, Custom)
                NotifCard {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween,
                    ) {
                        NotifSectionLabel(stringResource(R.string.notif_section_personal))
                        TextButton(
                            onClick = { showAddOccasionDialog = true },
                            modifier = Modifier.testTag("notif_add_occasion_button"),
                        ) {
                            Icon(
                                imageVector = Icons.Outlined.Add,
                                contentDescription = null,
                                modifier = Modifier.size(18.dp),
                            )
                            Spacer(modifier = Modifier.width(4.dp))
                            Text(stringResource(R.string.notif_add_occasion))
                        }
                    }
                    if (personalOccasions.isEmpty()) {
                        Text(
                            text = stringResource(R.string.notif_no_occasions),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.padding(vertical = 6.dp),
                        )
                    } else {
                        personalOccasions.forEachIndexed { idx, occ ->
                            if (idx > 0) HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(vertical = 8.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(10.dp),
                            ) {
                                Icon(
                                    imageVector = Icons.Outlined.Cake,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.primary,
                                )
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = occ.personName.ifBlank { occ.title },
                                        style = MaterialTheme.typography.titleSmall,
                                        color = MaterialTheme.colorScheme.onSurface,
                                    )
                                    val monthName = DateFormatSymbols(Locale.getDefault())
                                        .shortMonths.getOrNull(occ.month - 1).orEmpty()
                                    Text(
                                        text = "${occ.type.lowercase().replaceFirstChar { it.uppercase() }} · $monthName ${occ.day}",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    )
                                }
                                IconButton(
                                    onClick = { onDeletePersonalOccasion(occ.id) },
                                    modifier = Modifier.testTag("delete_occasion_${occ.id}"),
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

                // Live Preview & Local Anonymized Engagement Stats
                NotifCard {
                    NotifSectionLabel(stringResource(R.string.notif_section_stats))
                    Spacer(modifier = Modifier.height(8.dp))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                    ) {
                        StatChip("Scheduled", stats.scheduledCount.toString())
                        StatChip("Posted", stats.postedCount.toString())
                        StatChip("Opened", stats.openedCount.toString())
                        StatChip("Open %", "${stats.openRatePercent}%")
                    }
                    Spacer(modifier = Modifier.height(6.dp))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        StatChip("Composer", stats.composerOpenedCount.toString())
                        StatChip("Shared", stats.sharedCount.toString())
                        StatChip("Changes", stats.prefChangedCount.toString())
                    }
                    Spacer(modifier = Modifier.height(8.dp))
                    Row(
                        verticalAlignment = Alignment.Top,
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.Insights,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.size(16.dp).padding(top = 2.dp),
                        )
                        Text(
                            text = stringResource(R.string.notif_stats_privacy_note),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                    Spacer(modifier = Modifier.height(12.dp))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        OutlinedButton(
                            onClick = {
                                requirePermissionThen {
                                    scope.launch {
                                        if (NotificationHelper.postPreviewNotification(context, isNightSlot = false)) {
                                            onShowMessage(previewSentMsg)
                                        }
                                    }
                                }
                            },
                            modifier = Modifier
                                .weight(1f)
                                .testTag("notif_preview_morning_button"),
                        ) {
                            Text(stringResource(R.string.notif_preview_morning), maxLines = 1)
                        }
                        OutlinedButton(
                            onClick = {
                                requirePermissionThen {
                                    scope.launch {
                                        if (NotificationHelper.postPreviewNotification(context, isNightSlot = true)) {
                                            onShowMessage(previewSentMsg)
                                        }
                                    }
                                }
                            },
                            modifier = Modifier
                                .weight(1f)
                                .testTag("notif_preview_night_button"),
                        ) {
                            Text(stringResource(R.string.notif_preview_night), maxLines = 1)
                        }
                    }
                }

                Spacer(modifier = Modifier.height(16.dp))
            }
        }
    }

    if (showLanguageDialog) {
        val options = listOf("system", "en", "hi", "gu")
        AlertDialog(
            onDismissRequest = { showLanguageDialog = false },
            title = { Text(stringResource(R.string.notif_language_title)) },
            text = {
                Column {
                    options.forEach { code ->
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .heightIn(min = 48.dp)
                                .clickable {
                                    onLanguageChanged(code)
                                    showLanguageDialog = false
                                }
                                .padding(vertical = 8.dp)
                                .testTag("notif_lang_option_$code"),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            RadioButton(
                                selected = prefs.notificationLanguage == code,
                                onClick = {
                                    onLanguageChanged(code)
                                    showLanguageDialog = false
                                },
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(notificationLangLabel(code))
                        }
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = { showLanguageDialog = false }) {
                    Text(stringResource(R.string.close_action))
                }
            },
        )
    }

    if (showQuietHoursDialog) {
        var startDraft by remember(prefs.quietHoursStartHour) { mutableIntStateOf(prefs.quietHoursStartHour) }
        var endDraft by remember(prefs.quietHoursEndHour) { mutableIntStateOf(prefs.quietHoursEndHour) }
        AlertDialog(
            onDismissRequest = { showQuietHoursDialog = false },
            title = { Text(stringResource(R.string.settings_quiet_hours_title)) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    NotifHourStepper(
                        label = stringResource(R.string.settings_quiet_hours_start),
                        hour = startDraft,
                        onHourChange = { startDraft = it },
                    )
                    NotifHourStepper(
                        label = stringResource(R.string.settings_quiet_hours_end),
                        hour = endDraft,
                        onHourChange = { endDraft = it },
                    )
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        onQuietHoursChanged(startDraft, endDraft)
                        showQuietHoursDialog = false
                    },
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

    if (showAddOccasionDialog) {
        var name by remember { mutableStateOf("") }
        var note by remember { mutableStateOf("") }
        var type by remember { mutableStateOf("BIRTHDAY") }
        val cal = remember { Calendar.getInstance() }
        var month by remember { mutableIntStateOf(cal.get(Calendar.MONTH) + 1) }
        var day by remember { mutableIntStateOf(cal.get(Calendar.DAY_OF_MONTH)) }
        val monthName = DateFormatSymbols(Locale.getDefault()).shortMonths.getOrNull(month - 1).orEmpty()

        AlertDialog(
            onDismissRequest = { showAddOccasionDialog = false },
            title = { Text(stringResource(R.string.notif_add_occasion)) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        listOf(
                            "BIRTHDAY" to R.string.notif_type_birthday,
                            "ANNIVERSARY" to R.string.notif_type_anniversary,
                            "CUSTOM" to R.string.notif_type_custom,
                        ).forEach { (key, res) ->
                            FilterChip(
                                selected = type == key,
                                onClick = { type = key },
                                label = { Text(stringResource(res), maxLines = 1) },
                            )
                        }
                    }
                    OutlinedTextField(
                        value = name,
                        onValueChange = { if (it.length <= 40) name = it },
                        label = { Text(stringResource(R.string.notif_occasion_name_label)) },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth().testTag("occasion_name_input"),
                    )
                    OutlinedTextField(
                        value = note,
                        onValueChange = { if (it.length <= 140) note = it },
                        label = { Text(stringResource(R.string.notif_occasion_note_label)) },
                        maxLines = 3,
                        modifier = Modifier.fillMaxWidth().testTag("occasion_note_input"),
                    )
                    OutlinedButton(
                        onClick = {
                            DatePickerDialog(
                                context,
                                { _, _, m0, d ->
                                    month = m0 + 1
                                    day = d
                                },
                                cal.get(Calendar.YEAR),
                                month - 1,
                                day,
                            ).show()
                        },
                        modifier = Modifier.fillMaxWidth().testTag("occasion_pick_date_button"),
                    ) {
                        Text("${stringResource(R.string.notif_pick_date)}: $monthName $day")
                    }
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        val clean = name.trim()
                        if (clean.isNotEmpty()) {
                            onAddPersonalOccasion(clean, clean, month, day, type, note)
                            showAddOccasionDialog = false
                        }
                    },
                    enabled = name.isNotBlank(),
                    modifier = Modifier.testTag("occasion_save_button"),
                ) {
                    Text(stringResource(R.string.save_action))
                }
            },
            dismissButton = {
                TextButton(onClick = { showAddOccasionDialog = false }) {
                    Text(stringResource(R.string.cancel_action))
                }
            },
        )
    }
}

@Composable
private fun notificationLangLabel(code: String): String = when (code) {
    "en" -> stringResource(R.string.notif_lang_en)
    "hi" -> stringResource(R.string.notif_lang_hi)
    "gu" -> stringResource(R.string.notif_lang_gu)
    else -> stringResource(R.string.notif_lang_system)
}

private fun formatTime(hour24: Int, minute: Int): String {
    val amPm = if (hour24 >= 12) "PM" else "AM"
    val h12 = when (val h = hour24 % 12) {
        0 -> 12
        else -> h
    }
    return String.format(Locale.getDefault(), "%d:%02d %s", h12, minute, amPm)
}

@Composable
private fun NotifSectionLabel(text: String) {
    Text(
        text = text,
        style = MaterialTheme.typography.labelLarge,
        color = MaterialTheme.colorScheme.primary,
    )
}

@Composable
private fun NotifCard(content: @Composable () -> Unit) {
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
private fun NotifSwitchRow(
    icon: ImageVector,
    title: String,
    subtitle: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
    testTag: String,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 8.dp),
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
            Text(
                text = subtitle,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        Switch(
            checked = checked,
            onCheckedChange = onCheckedChange,
            modifier = Modifier.testTag(testTag),
        )
    }
}

@Composable
private fun NotifClickableRow(
    icon: ImageVector,
    title: String,
    subtitle: String,
    onClick: () -> Unit,
    testTag: String,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = 48.dp)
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
            Text(
                text = subtitle,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}

@Composable
private fun StatChip(label: String, value: String) {
    Surface(
        shape = RoundedCornerShape(10.dp),
        color = MaterialTheme.colorScheme.surfaceContainer,
    ) {
        Column(
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Text(
                text = value,
                style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                color = MaterialTheme.colorScheme.primary,
            )
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}

@Composable
private fun NotifHourStepper(
    label: String,
    hour: Int,
    onHourChange: (Int) -> Unit,
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween,
    ) {
        Text(text = label, style = MaterialTheme.typography.bodyLarge)
        Row(verticalAlignment = Alignment.CenterVertically) {
            IconButton(onClick = { onHourChange((hour + 23) % 24) }) {
                Icon(Icons.Rounded.Remove, contentDescription = "$label -1")
            }
            Text(
                text = String.format(Locale.getDefault(), "%02d:00", hour),
                style = MaterialTheme.typography.titleMedium,
                color = MaterialTheme.colorScheme.primary,
                modifier = Modifier.padding(horizontal = 6.dp),
            )
            IconButton(onClick = { onHourChange((hour + 1) % 24) }) {
                Icon(Icons.Rounded.Add, contentDescription = "$label +1")
            }
        }
    }
}
