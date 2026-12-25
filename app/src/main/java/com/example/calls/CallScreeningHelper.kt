package com.example.calls

import android.Manifest
import android.app.role.RoleManager
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.provider.Settings
import androidx.core.content.ContextCompat

/**
 * Helper for genuine Android Caller ID & Spam role (`ROLE_CALL_SCREENING`)
 * and policy-gated `READ_CALL_LOG` permission checks.
 *
 * Caller screening role alone does not grant call-log access; both role eligibility
 * AND explicit user runtime permission approval are required before reading `CallLog.Calls`.
 */
object CallScreeningHelper {

    fun isRoleApiSupported(): Boolean = Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q

    fun isCallScreeningRoleAvailable(context: Context): Boolean {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.Q) return false
        val roleManager = context.getSystemService(RoleManager::class.java) ?: return false
        return roleManager.isRoleAvailable(RoleManager.ROLE_CALL_SCREENING)
    }

    fun isCallScreeningRoleHeld(context: Context): Boolean {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.Q) return false
        val roleManager = context.getSystemService(RoleManager::class.java) ?: return false
        return roleManager.isRoleHeld(RoleManager.ROLE_CALL_SCREENING)
    }

    fun isDialerRoleHeld(context: Context): Boolean {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.Q) return false
        val roleManager = context.getSystemService(RoleManager::class.java) ?: return false
        return roleManager.isRoleHeld(RoleManager.ROLE_DIALER)
    }

    /**
     * Eligible to explain and request `READ_CALL_LOG` only when the user has explicitly
     * granted MessaFlow either the Caller ID & Spam role or Default Dialer role.
     * Note: Google Play production release also requires an approved Permissions Declaration Form.
     */
    fun isEligibleForCallLogAccess(context: Context): Boolean {
        return isCallScreeningRoleHeld(context) || isDialerRoleHeld(context)
    }

    fun hasReadCallLogPermission(context: Context): Boolean {
        return ContextCompat.checkSelfPermission(
            context,
            Manifest.permission.READ_CALL_LOG,
        ) == PackageManager.PERMISSION_GRANTED
    }

    fun canReadCallHistoryNow(context: Context): Boolean {
        return isEligibleForCallLogAccess(context) && hasReadCallLogPermission(context)
    }

    fun createCallScreeningRoleIntent(context: Context): Intent? {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.Q) return null
        val roleManager = context.getSystemService(RoleManager::class.java) ?: return null
        if (!roleManager.isRoleAvailable(RoleManager.ROLE_CALL_SCREENING)) return null
        return if (!roleManager.isRoleHeld(RoleManager.ROLE_CALL_SCREENING)) {
            roleManager.createRequestRoleIntent(RoleManager.ROLE_CALL_SCREENING)
        } else {
            null
        }
    }

    fun createAppDetailsSettingsIntent(context: Context): Intent {
        return Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS).apply {
            data = Uri.fromParts("package", context.packageName, null)
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
    }

    fun createDialIntent(phoneNumber: String? = null): Intent {
        val trimmed = phoneNumber?.trim().orEmpty()
        return if (trimmed.isNotEmpty()) {
            Intent(Intent.ACTION_DIAL, Uri.fromParts("tel", trimmed, null))
        } else {
            Intent(Intent.ACTION_DIAL)
        }
    }
}
