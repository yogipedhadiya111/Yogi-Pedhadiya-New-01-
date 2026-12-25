package com.example.calls

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/**
 * Manages Caller ID & Spam role eligibility, `READ_CALL_LOG` permission state,
 * search filtering, and live call history loading.
 *
 * Immediately clears all in-memory call history if role or permission is revoked.
 */
class CallsViewModel(application: Application) : AndroidViewModel(application) {

    private val _uiState = MutableStateFlow(CallsUiState())
    val uiState: StateFlow<CallsUiState> = _uiState.asStateFlow()

    private var roleDeclined = false
    private var permissionDeclined = false
    private var permissionPermanentlyDenied = false

    init {
        refreshAccessState()
    }

    fun refreshAccessState(triggerReloadIfReady: Boolean = true) {
        val context = getApplication<Application>()
        val roleSupported = CallScreeningHelper.isRoleApiSupported()
        val roleAvailable = CallScreeningHelper.isCallScreeningRoleAvailable(context)
        val hasScreeningRole = CallScreeningHelper.isCallScreeningRoleHeld(context)
        val hasDialerRole = CallScreeningHelper.isDialerRoleHeld(context)
        val isEligible = hasScreeningRole || hasDialerRole
        val hasPermission = CallScreeningHelper.hasReadCallLogPermission(context)

        val step = when {
            !isEligible && (!roleSupported || !roleAvailable) -> CallsSetupStep.UNSUPPORTED_SDK
            !isEligible && roleDeclined -> CallsSetupStep.ROLE_DECLINED
            !isEligible -> CallsSetupStep.NEEDS_ROLE
            hasPermission -> CallsSetupStep.READY
            permissionPermanentlyDenied -> CallsSetupStep.PERMISSION_PERMANENTLY_DENIED
            permissionDeclined -> CallsSetupStep.PERMISSION_DENIED
            else -> CallsSetupStep.NEEDS_PERMISSION
        }

        if (isEligible) {
            roleDeclined = false
        }
        if (hasPermission) {
            permissionDeclined = false
            permissionPermanentlyDenied = false
        }

        val wasReady = _uiState.value.setupStep == CallsSetupStep.READY
        val isNowReady = step == CallsSetupStep.READY

        _uiState.update { current ->
            if (!isNowReady) {
                // Immediately drop restricted call history from memory when role/permission is absent or revoked.
                current.copy(
                    setupStep = step,
                    hasCallScreeningRole = hasScreeningRole,
                    hasDialerRole = hasDialerRole,
                    hasReadCallLogPermission = hasPermission,
                    isLoading = false,
                    errorMessage = null,
                    allEntries = emptyList(),
                    groupedEntries = emptyList(),
                    hasLoadedOnce = false,
                )
            } else {
                current.copy(
                    setupStep = step,
                    hasCallScreeningRole = hasScreeningRole,
                    hasDialerRole = hasDialerRole,
                    hasReadCallLogPermission = hasPermission,
                )
            }
        }

        if (isNowReady && (triggerReloadIfReady || !wasReady)) {
            loadRecentCalls()
        }
    }

    fun onRoleResult() {
        val context = getApplication<Application>()
        val isEligible = CallScreeningHelper.isEligibleForCallLogAccess(context)
        roleDeclined = !isEligible
        refreshAccessState(triggerReloadIfReady = true)
    }

    fun onPermissionResult(granted: Boolean, canShowRationale: Boolean) {
        if (granted) {
            permissionDeclined = false
            permissionPermanentlyDenied = false
        } else {
            permissionDeclined = true
            permissionPermanentlyDenied = !canShowRationale
        }
        refreshAccessState(triggerReloadIfReady = granted)
    }

    fun updateSearchQuery(query: String) {
        _uiState.update { current ->
            val filtered = CallLogRepository.filterCalls(current.allEntries, query)
            current.copy(
                searchQuery = query,
                groupedEntries = CallLogRepository.groupCallsByDate(filtered),
            )
        }
    }

    fun loadRecentCalls() {
        val context = getApplication<Application>()
        if (!CallScreeningHelper.canReadCallHistoryNow(context)) {
            refreshAccessState(triggerReloadIfReady = false)
            return
        }

        _uiState.update { it.copy(isLoading = true, errorMessage = null) }
        viewModelScope.launch {
            val result = withContext(Dispatchers.IO) {
                CallLogRepository.loadRecentCalls(context)
            }
            if (!CallScreeningHelper.canReadCallHistoryNow(context)) {
                refreshAccessState(triggerReloadIfReady = false)
                return@launch
            }
            result.onSuccess { entries ->
                _uiState.update { current ->
                    val filtered = CallLogRepository.filterCalls(entries, current.searchQuery)
                    current.copy(
                        isLoading = false,
                        errorMessage = null,
                        allEntries = entries,
                        groupedEntries = CallLogRepository.groupCallsByDate(filtered),
                        hasLoadedOnce = true,
                    )
                }
            }.onFailure { error ->
                _uiState.update { current ->
                    current.copy(
                        isLoading = false,
                        errorMessage = error.localizedMessage,
                        hasLoadedOnce = true,
                    )
                }
            }
        }
    }
}
