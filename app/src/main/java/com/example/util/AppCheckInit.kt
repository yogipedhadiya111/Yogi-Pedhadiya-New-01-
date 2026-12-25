package com.example.util

import android.content.Context
import android.content.Intent
import android.util.Log

private const val TAG = "AppCheckInit"

/**
 * App Check initialization hook.
 * Firebase Analytics & Crashlytics are active via app/google-services.json (project yogi-messages-android);
 * App Check remains skipped because optional Cloud Gemini / Firebase AI Logic is disabled in this build.
 */
fun configureAppCheck(context: Context, intent: Intent?) {
    Log.i(TAG, "Firebase App Check skipped: Cloud Gemini / AI Logic is disabled for ${context.packageName}.")
}
