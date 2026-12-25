package com.example.ui.screens

import android.Manifest
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Call
import androidx.compose.material.icons.outlined.ErrorOutline
import androidx.compose.material.icons.outlined.SearchOff
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.core.app.ActivityCompat
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.example.R
import com.example.ads.AdManager
import com.example.calls.CallDateBucket
import com.example.calls.CallLogGroup
import com.example.calls.CallScreeningHelper
import com.example.calls.CallsSetupStep
import com.example.calls.CallsViewModel

@Composable
fun CallsScreen(
    onOpenMenu: () -> Unit,
    onOpenRemoveAds: () -> Unit,
    onShowMessage: (String) -> Unit,
    modifier: Modifier = Modifier,
    callsViewModel: CallsViewModel = viewModel(),
) {
    val uiState by callsViewModel.uiState.collectAsStateWithLifecycle()
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current
    val dialerUnavailableMsg = stringResource(R.string.dialer_unavailable)
    val roleUnavailableMsg = stringResource(R.string.calls_role_unavailable)

    val callLogPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission(),
    ) { granted ->
        AdManager.isSensitiveFlowActive = false
        val activity = AdManager.activityFrom(context)
        val canShowRationale = if (granted || activity == null) {
            true
        } else {
            ActivityCompat.shouldShowRequestPermissionRationale(
                activity,
                Manifest.permission.READ_CALL_LOG,
            )
        }
        callsViewModel.onPermissionResult(
            granted = granted,
            canShowRationale = canShowRationale,
        )
    }

    val roleRequestLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.StartActivityForResult(),
    ) {
        AdManager.isSensitiveFlowActive = false
        callsViewModel.onRoleResult()
    }

    // Re-verify role & permission every time user returns to the app; immediately clears data if revoked.
    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) {
                callsViewModel.refreshAccessState(triggerReloadIfReady = false)
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose {
            AdManager.isSensitiveFlowActive = false
            lifecycleOwner.lifecycle.removeObserver(observer)
        }
    }

    fun openDialer(number: String? = null) {
        val intent = CallScreeningHelper.createDialIntent(number)
        if (intent.resolveActivity(context.packageManager) != null) {
            context.startActivity(intent)
        } else {
            onShowMessage(dialerUnavailableMsg)
        }
    }

    fun launchRoleRequest() {
        val intent = CallScreeningHelper.createCallScreeningRoleIntent(context)
        if (intent != null) {
            AdManager.isSensitiveFlowActive = true
            runCatching {
                roleRequestLauncher.launch(intent)
            }.onFailure {
                AdManager.isSensitiveFlowActive = false
                onShowMessage(roleUnavailableMsg)
            }
        } else {
            if (CallScreeningHelper.isEligibleForCallLogAccess(context)) {
                callsViewModel.refreshAccessState(triggerReloadIfReady = false)
            } else {
                onShowMessage(roleUnavailableMsg)
            }
        }
    }

    fun launchCallLogPermissionRequest() {
        if (!CallScreeningHelper.isEligibleForCallLogAccess(context)) {
            callsViewModel.refreshAccessState(triggerReloadIfReady = false)
            return
        }
        AdManager.isSensitiveFlowActive = true
        runCatching {
            callLogPermissionLauncher.launch(Manifest.permission.READ_CALL_LOG)
        }.onFailure {
            AdManager.isSensitiveFlowActive = false
            onShowMessage(dialerUnavailableMsg)
        }
    }

    fun openAppSettings() {
        runCatching {
            context.startActivity(CallScreeningHelper.createAppDetailsSettingsIntent(context))
        }.onFailure {
            onShowMessage(dialerUnavailableMsg)
        }
    }

    Column(
        modifier = modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
            .statusBarsPadding()
            .testTag("calls_screen"),
    ) {
        CallsTopBar(
            query = uiState.searchQuery,
            searchEnabled = uiState.setupStep == CallsSetupStep.READY,
            showRemoveAds = !uiState.isPaidUser,
            onQueryChange = callsViewModel::updateSearchQuery,
            onOpenMenu = onOpenMenu,
            onOpenRemoveAds = onOpenRemoveAds,
        )

        when (uiState.setupStep) {
            CallsSetupStep.UNSUPPORTED_SDK -> {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .verticalScroll(rememberScrollState())
                        .navigationBarsPadding()
                        .padding(top = 24.dp, bottom = 128.dp),
                    contentAlignment = Alignment.Center,
                ) {
                    CallsPermissionPromptBody(
                        title = stringResource(R.string.calls_setup_title),
                        description = stringResource(R.string.calls_role_unsupported_description),
                        buttonLabel = stringResource(R.string.calls_open_dialer),
                        buttonTestTag = "calls_open_dialer_button",
                        onPrimaryClick = { openDialer() },
                    )
                }
            }

            CallsSetupStep.NEEDS_ROLE, CallsSetupStep.ROLE_DECLINED -> {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .verticalScroll(rememberScrollState())
                        .navigationBarsPadding()
                        .padding(top = 24.dp, bottom = 128.dp),
                    contentAlignment = Alignment.Center,
                ) {
                    CallsPermissionPromptBody(
                        title = stringResource(R.string.calls_setup_title),
                        description = if (uiState.setupStep == CallsSetupStep.ROLE_DECLINED) {
                            stringResource(R.string.calls_role_declined_description)
                        } else {
                            stringResource(R.string.calls_setup_description)
                        },
                        buttonLabel = stringResource(R.string.calls_set_as_default),
                        buttonTestTag = "calls_set_default_button",
                        onPrimaryClick = ::launchRoleRequest,
                        secondaryLabel = if (uiState.setupStep == CallsSetupStep.ROLE_DECLINED) {
                            stringResource(R.string.calls_open_dialer)
                        } else {
                            null
                        },
                        secondaryTestTag = "calls_open_dialer_secondary",
                        onSecondaryClick = if (uiState.setupStep == CallsSetupStep.ROLE_DECLINED) {
                            { openDialer() }
                        } else {
                            null
                        },
                    )
                }
            }

            CallsSetupStep.NEEDS_PERMISSION,
            CallsSetupStep.PERMISSION_DENIED,
            CallsSetupStep.PERMISSION_PERMANENTLY_DENIED,
            -> {
                val isPermanent = uiState.setupStep == CallsSetupStep.PERMISSION_PERMANENTLY_DENIED
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .verticalScroll(rememberScrollState())
                        .navigationBarsPadding()
                        .padding(top = 24.dp, bottom = 128.dp),
                    contentAlignment = Alignment.Center,
                ) {
                    CallsPermissionPromptBody(
                        title = stringResource(R.string.calls_permission_title),
                        description = when (uiState.setupStep) {
                            CallsSetupStep.PERMISSION_PERMANENTLY_DENIED ->
                                stringResource(R.string.calls_permission_permanent_description)
                            CallsSetupStep.PERMISSION_DENIED ->
                                stringResource(R.string.calls_permission_denied_description)
                            else ->
                                stringResource(R.string.calls_permission_description)
                        },
                        buttonLabel = if (isPermanent) {
                            stringResource(R.string.open_app_settings_action)
                        } else {
                            stringResource(R.string.calls_permission_allow)
                        },
                        buttonTestTag = "calls_allow_permission_button",
                        onPrimaryClick = {
                            if (isPermanent) openAppSettings() else launchCallLogPermissionRequest()
                        },
                        secondaryLabel = if (uiState.setupStep != CallsSetupStep.NEEDS_PERMISSION) {
                            stringResource(R.string.calls_open_dialer)
                        } else {
                            null
                        },
                        secondaryTestTag = "calls_open_dialer_secondary",
                        onSecondaryClick = if (uiState.setupStep != CallsSetupStep.NEEDS_PERMISSION) {
                            { openDialer() }
                        } else {
                            null
                        },
                    )
                }
            }

            CallsSetupStep.READY -> {
                RecentCallsContent(
                    isLoading = uiState.isLoading,
                    errorMessage = uiState.errorMessage,
                    searchQuery = uiState.searchQuery,
                    groups = uiState.groupedEntries,
                    hasLoadedOnce = uiState.hasLoadedOnce,
                    showPromotions = !uiState.isPaidUser,
                    onRetry = callsViewModel::loadRecentCalls,
                    onCallNumber = { number -> openDialer(number) },
                    onOpenRemoveAds = onOpenRemoveAds,
                )
            }
        }
    }
}

@Composable
private fun RecentCallsContent(
    isLoading: Boolean,
    errorMessage: String?,
    searchQuery: String,
    groups: List<CallLogGroup>,
    hasLoadedOnce: Boolean,
    showPromotions: Boolean,
    onRetry: () -> Unit,
    onCallNumber: (String) -> Unit,
    onOpenRemoveAds: () -> Unit,
) {
    when {
        isLoading && groups.isEmpty() -> {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(bottom = 112.dp)
                    .testTag("calls_loading_state"),
                contentAlignment = Alignment.Center,
            ) {
                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    CircularProgressIndicator(
                        color = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(32.dp),
                    )
                    Text(
                        text = stringResource(R.string.calls_loading_label),
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
        }

        errorMessage != null && groups.isEmpty() -> {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(horizontal = 32.dp, vertical = 24.dp)
                    .padding(bottom = 112.dp)
                    .testTag("calls_error_state"),
                contentAlignment = Alignment.Center,
            ) {
                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    Icon(
                        imageVector = Icons.Outlined.ErrorOutline,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.error,
                        modifier = Modifier.size(40.dp),
                    )
                    Text(
                        text = stringResource(R.string.calls_load_error_title),
                        style = MaterialTheme.typography.titleMedium,
                        color = MaterialTheme.colorScheme.onBackground,
                        textAlign = TextAlign.Center,
                    )
                    TextButton(
                        onClick = onRetry,
                        modifier = Modifier.testTag("calls_retry_button"),
                    ) {
                        Text(stringResource(R.string.retry_action))
                    }
                }
            }
        }

        hasLoadedOnce && groups.isEmpty() -> {
            val isSearching = searchQuery.isNotBlank()
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(horizontal = 32.dp, vertical = 24.dp)
                    .padding(bottom = 112.dp)
                    .testTag(if (isSearching) "calls_search_empty_state" else "calls_empty_state"),
                contentAlignment = Alignment.Center,
            ) {
                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    Icon(
                        imageVector = if (isSearching) Icons.Outlined.SearchOff else Icons.Outlined.Call,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.size(44.dp),
                    )
                    Text(
                        text = stringResource(
                            if (isSearching) R.string.calls_search_empty_title else R.string.calls_empty_title
                        ),
                        style = MaterialTheme.typography.titleMedium,
                        color = MaterialTheme.colorScheme.onBackground,
                        textAlign = TextAlign.Center,
                    )
                    Text(
                        text = stringResource(
                            if (isSearching) R.string.calls_search_empty_subtitle else R.string.calls_empty_subtitle
                        ),
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        textAlign = TextAlign.Center,
                    )
                }
            }
        }

        else -> {
            LazyColumn(
                modifier = Modifier
                    .fillMaxSize()
                    .navigationBarsPadding()
                    .testTag("recent_calls_list"),
                contentPadding = PaddingValues(top = 4.dp, bottom = 128.dp),
            ) {
                if (showPromotions && searchQuery.isBlank()) {
                    item(key = "calls_promo_top") {
                        CallsPremiumPromoCard(
                            accentIndex = 0,
                            onClick = onOpenRemoveAds,
                        )
                    }
                }

                var renderedCalls = 0
                var promoIndex = 1
                groups.forEach { group ->
                    item(key = "header_${group.bucket.name}") {
                        val headerText = when (group.bucket) {
                            CallDateBucket.TODAY -> stringResource(R.string.calls_group_today)
                            CallDateBucket.YESTERDAY -> stringResource(R.string.calls_group_yesterday)
                            CallDateBucket.OLDER -> stringResource(R.string.calls_group_older)
                        }
                        Text(
                            text = headerText,
                            style = MaterialTheme.typography.titleSmall.copy(
                                fontWeight = FontWeight.Medium,
                            ),
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 20.dp, vertical = 10.dp),
                        )
                    }

                    group.items.forEach { entry ->
                        renderedCalls++
                        item(key = "call_${entry.id}") {
                            CallLogRowItem(
                                item = entry,
                                onCallClick = { onCallNumber(entry.phoneNumber) },
                            )
                        }
                        if (showPromotions && searchQuery.isBlank() && renderedCalls % 6 == 0) {
                            val currentPromo = promoIndex++
                            item(key = "calls_promo_$currentPromo") {
                                CallsPremiumPromoCard(
                                    accentIndex = currentPromo,
                                    onClick = onOpenRemoveAds,
                                )
                            }
                        }
                    }
                }

                item(key = "calls_bottom_spacer") {
                    Spacer(modifier = Modifier.height(12.dp))
                }
            }
        }
    }
}
