package com.example.util

import android.content.Context
import android.content.Intent
import android.util.Log

private const val TAG = "AppCheckInit"

/**
 * No-op placeholder while Firebase is not configured for applicationId com.yogipedhadiya.sms.messages.
 * Restore Firebase App Check initialization once a matching app/google-services.json is added
 * and the google-services plugin / Firebase dependencies are re-enabled.
 */
fun configureAppCheck(context: Context, intent: Intent?) {
    Log.i(TAG, "Firebase App Check skipped: Firebase is not configured for ${context.packageName}.")
}
