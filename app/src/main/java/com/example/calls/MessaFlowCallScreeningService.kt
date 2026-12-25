package com.example.calls

import android.os.Build
import android.telecom.Call
import android.telecom.CallScreeningService
import com.example.data.PreferencesStore

/**
 * Functional Android [CallScreeningService] for `ROLE_CALL_SCREENING`.
 *
 * Privacy guarantee:
 * - Evaluates incoming numbers strictly on-device against the user's own local blocked list.
 * - Never logs phone numbers or caller details.
 * - Never transmits call metadata to analytics, ads, Crashlytics, Meta, or AI services.
 */
class MessaFlowCallScreeningService : CallScreeningService() {

    override fun onScreenCall(callDetails: Call.Details) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q &&
            callDetails.callDirection != Call.Details.DIRECTION_INCOMING
        ) {
            respondToCall(callDetails, CallResponse.Builder().build())
            return
        }

        val rawNumber = callDetails.handle?.schemeSpecificPart?.trim().orEmpty()
        if (rawNumber.isEmpty()) {
            respondToCall(callDetails, CallResponse.Builder().build())
            return
        }

        val isBlocked = runCatching {
            val store = PreferencesStore(applicationContext)
            val normalizedIncoming = PreferencesStore.normalizeBlockedKey(rawNumber)
            if (normalizedIncoming.isEmpty()) {
                false
            } else {
                val blockedSet = store.loadBlockedNumbers()
                normalizedIncoming in blockedSet || matchesTrailingDigits(normalizedIncoming, blockedSet)
            }
        }.getOrDefault(false)

        val response = if (isBlocked) {
            CallResponse.Builder()
                .setDisallowCall(true)
                .setRejectCall(true)
                .setSkipCallLog(false)
                .setSkipNotification(false)
                .build()
        } else {
            CallResponse.Builder().build()
        }

        respondToCall(callDetails, response)
    }

    private fun matchesTrailingDigits(incomingNormalized: String, blockedSet: Set<String>): Boolean {
        val incomingDigits = incomingNormalized.filter(Char::isDigit)
        if (incomingDigits.length < 7) return false
        return blockedSet.any { entry ->
            val blockedDigits = entry.filter(Char::isDigit)
            blockedDigits.length >= 7 &&
                (incomingDigits.endsWith(blockedDigits) || blockedDigits.endsWith(incomingDigits))
        }
    }
}
