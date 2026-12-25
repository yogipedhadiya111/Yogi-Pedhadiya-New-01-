package com.example.analytics

import android.content.Context
import android.os.Bundle
import android.util.Log
import com.example.BuildConfig
import com.google.firebase.analytics.FirebaseAnalytics
import com.google.firebase.analytics.FirebaseAnalytics.ConsentStatus
import com.google.firebase.analytics.FirebaseAnalytics.ConsentType
import com.google.firebase.crashlytics.FirebaseCrashlytics

/**
 * Centralized, privacy-safe Firebase Analytics and Crashlytics helper for MessaFlow.
 *
 * Strict privacy guarantees:
 * - Never sends SMS content, OTPs, phone numbers, contact names, thread IDs, or call details.
 * - Does NOT manually log duplicate `ad_impression` revenue events (AdMob reports those
 *   automatically once linked to Firebase).
 * - Syncs ad consent signals (`AD_STORAGE`, `AD_USER_DATA`, `AD_PERSONALIZATION`) with
 *   Google UMP `canRequestAds()` so advertising identifiers/personalization stay denied
 *   until eligible consent is obtained.
 */
object AppAnalytics {

    private const val TAG = "AppAnalytics"

    // Custom event names (snake_case, <= 40 chars, Firebase compliant)
    const val EVENT_ONBOARDING_COMPLETE = "onboarding_complete"
    const val EVENT_DEFAULT_SMS_ROLE_GRANTED = "default_sms_role_granted"
    const val EVENT_MESSAGE_SCREEN_OPEN = "message_screen_open"
    const val EVENT_NOTIFICATION_PREFS_CHANGED = "notification_preferences_changed"

    // Non-PII parameter keys
    const val PARAM_LANGUAGE = "app_language"
    const val PARAM_SOURCE = "source"
    const val PARAM_PREF_CATEGORY = "pref_category"

    private var lastLoggedScreenName: String? = null

    fun updateAdConsent(context: Context, canRequestAds: Boolean) {
        val status = if (canRequestAds) ConsentStatus.GRANTED else ConsentStatus.DENIED
        runCatching {
            FirebaseAnalytics.getInstance(context.applicationContext).setConsent(
                mapOf(
                    ConsentType.ANALYTICS_STORAGE to ConsentStatus.GRANTED,
                    ConsentType.AD_STORAGE to status,
                    ConsentType.AD_USER_DATA to status,
                    ConsentType.AD_PERSONALIZATION to status,
                ),
            )
            if (BuildConfig.DEBUG) {
                Log.d(TAG, "Updated Firebase consent signals: canRequestAds=$canRequestAds")
            }
        }.onFailure { error ->
            if (BuildConfig.DEBUG) {
                Log.w(TAG, "Failed to update Firebase consent: ${error.javaClass.simpleName}")
            }
        }
    }

    fun logScreenView(context: Context, screenName: String, screenClass: String = "MainActivity") {
        val safeName = screenName.take(40)
        if (safeName.isBlank() || safeName == lastLoggedScreenName) return
        lastLoggedScreenName = safeName
        runCatching {
            val bundle = Bundle().apply {
                putString(FirebaseAnalytics.Param.SCREEN_NAME, safeName)
                putString(FirebaseAnalytics.Param.SCREEN_CLASS, screenClass.take(40))
            }
            FirebaseAnalytics.getInstance(context.applicationContext)
                .logEvent(FirebaseAnalytics.Event.SCREEN_VIEW, bundle)
            if (BuildConfig.DEBUG) {
                Log.d(TAG, "screen_view: $safeName")
            }
        }
    }

    fun logOnboardingComplete(context: Context, languageCode: String) {
        logCustomEvent(
            context = context,
            eventName = EVENT_ONBOARDING_COMPLETE,
            params = Bundle().apply {
                putString(PARAM_LANGUAGE, languageCode.lowercase().take(16))
            },
        )
    }

    fun logDefaultSmsRoleGranted(context: Context) {
        logCustomEvent(context, EVENT_DEFAULT_SMS_ROLE_GRANTED)
    }

    fun logMessageScreenOpen(context: Context, source: String) {
        logCustomEvent(
            context = context,
            eventName = EVENT_MESSAGE_SCREEN_OPEN,
            params = Bundle().apply {
                putString(PARAM_SOURCE, source.lowercase().take(24))
            },
        )
    }

    fun logNotificationPreferencesChanged(context: Context, category: String) {
        logCustomEvent(
            context = context,
            eventName = EVENT_NOTIFICATION_PREFS_CHANGED,
            params = Bundle().apply {
                putString(PARAM_PREF_CATEGORY, category.lowercase().take(32))
            },
        )
    }

    fun logCustomEvent(context: Context, eventName: String, params: Bundle? = null) {
        runCatching {
            FirebaseAnalytics.getInstance(context.applicationContext).logEvent(eventName, params)
            if (BuildConfig.DEBUG) {
                Log.d(TAG, "event: $eventName params=${params?.keySet()?.joinToString(",") ?: "none"}")
            }
        }
    }

    fun recordNonFatal(throwable: Throwable, contextTag: String) {
        runCatching {
            val crashlytics = FirebaseCrashlytics.getInstance()
            crashlytics.log("non_fatal:$contextTag")
            crashlytics.recordException(throwable)
        }
    }

    /**
     * Strictly debug-only Crashlytics test trigger.
     * Guaranteed no-op in release builds so production users can never be crashed.
     */
    fun triggerDebugTestCrash() {
        if (!BuildConfig.DEBUG) return
        runCatching {
            FirebaseCrashlytics.getInstance().log("debug_test_crash_triggered")
        }
        throw RuntimeException("MessaFlow debug-only Crashlytics test crash")
    }
}
