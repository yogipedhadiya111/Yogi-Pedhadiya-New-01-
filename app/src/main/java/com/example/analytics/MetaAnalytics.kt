package com.example.analytics

import android.app.Application
import android.content.Context
import android.os.Bundle
import android.util.Log
import com.example.BuildConfig
import com.example.R
import com.facebook.FacebookSdk
import com.facebook.LoggingBehavior
import com.facebook.appevents.AppEventsConstants
import com.facebook.appevents.AppEventsLogger
import java.util.Collections

/**
 * Consent-aware Meta (Facebook) Android SDK helper for MessaFlow: SMS & Calls.
 *
 * Strict privacy & security guarantees:
 * - Never sends SMS content, contacts, phone numbers, OTPs, thread IDs, or call details.
 * - Keeps AutoInit, AutoLogAppEvents, and AdvertiserIDCollection disabled until BOTH:
 *   1. A real Meta Client Token is configured (via AI Studio Secrets / resource injection).
 *   2. Google UMP consent allows ad tracking (`canRequestAds == true`).
 * - Logs AdMob impression-level revenue via the official Meta `EVENT_NAME_AD_IMPRESSION` event,
 *   deduplicated by impression key so each paid impression is reported at most once.
 * - Never sends test-ad paid events to Meta production revenue metrics.
 * - Does not touch or duplicate Firebase Analytics `ad_impression` reporting.
 */
object MetaAnalytics {

    private const val TAG = "MessaFlowMeta"
    private const val MAX_DEDUPE_ENTRIES = 500

    private var hasConsent = false
    private var appActivatedForSession = false

    private val seenImpressionKeys: MutableSet<String> = Collections.synchronizedSet(
        Collections.newSetFromMap(
            object : LinkedHashMap<String, Boolean>(MAX_DEDUPE_ENTRIES, 0.75f, true) {
                override fun removeEldestEntry(eldest: MutableMap.MutableEntry<String, Boolean>?): Boolean {
                    return size > MAX_DEDUPE_ENTRIES
                }
            },
        ),
    )

    /**
     * Basic sanity check rejecting blank/placeholder values.
     * Note: Format alone cannot distinguish a Meta Client Token from a Meta App Secret;
     * callers must ensure META_CLIENT_TOKEN holds only the Client Token from Meta App Settings -> Advanced -> Security.
     */
    fun isValidClientToken(token: String?): Boolean {
        val cleaned = token?.trim().orEmpty()
        if (cleaned.isEmpty()) return false
        if (cleaned.equals("YOUR_META_CLIENT_TOKEN", ignoreCase = true)) return false
        if (cleaned.startsWith("REPLACE_WITH_", ignoreCase = true)) return false
        return cleaned.length >= 16
    }

    private fun resolveClientToken(context: Context): String? {
        val fromBuildConfig = runCatching { BuildConfig.META_CLIENT_TOKEN }.getOrNull()
        if (isValidClientToken(fromBuildConfig)) return fromBuildConfig?.trim()
        val fromRes = runCatching { context.getString(R.string.facebook_client_token) }.getOrNull()
        if (isValidClientToken(fromRes)) return fromRes?.trim()
        return null
    }

    fun isConfigured(context: Context): Boolean = resolveClientToken(context) != null

    /**
     * Pure decision helper (unit-testable) for whether an AdMob paid event
     * should be forwarded to Meta `EVENT_NAME_AD_IMPRESSION`.
     */
    fun shouldLogPaidEvent(
        configured: Boolean,
        consentGranted: Boolean,
        isTestAd: Boolean,
        valueMicros: Long,
        currencyCode: String,
    ): Boolean {
        if (!configured || !consentGranted || isTestAd) return false
        if (valueMicros < 0L) return false
        return currencyCode.isNotBlank()
    }

    /**
     * Updates Meta SDK consent flags based on Google UMP `canRequestAds()`.
     * Initializes the SDK only when consent is granted AND a real Client Token is present.
     */
    fun updateConsentAndInit(context: Context, canRequestAds: Boolean) {
        val appContext = context.applicationContext
        hasConsent = canRequestAds

        val clientToken = resolveClientToken(appContext)
        if (clientToken == null) {
            if (BuildConfig.DEBUG) {
                Log.w(
                    TAG,
                    "Meta SDK skipped: META_CLIENT_TOKEN is not configured yet. " +
                        "Set it in the AI Studio Secrets panel (never commit real tokens).",
                )
            }
            return
        }

        runCatching {
            val appId = appContext.getString(R.string.facebook_app_id)
            FacebookSdk.setApplicationId(appId)
            FacebookSdk.setClientToken(clientToken)

            if (canRequestAds) {
                FacebookSdk.setAutoInitEnabled(true)
                FacebookSdk.setAutoLogAppEventsEnabled(true)
                FacebookSdk.setAdvertiserIDCollectionEnabled(true)
                if (BuildConfig.DEBUG) {
                    FacebookSdk.setIsDebugEnabled(true)
                    FacebookSdk.addLoggingBehavior(LoggingBehavior.APP_EVENTS)
                }
                if (!FacebookSdk.isFullyInitialized()) {
                    FacebookSdk.fullyInitialize()
                }
                if (!FacebookSdk.isInitialized()) {
                    @Suppress("DEPRECATION")
                    FacebookSdk.sdkInitialize(appContext)
                }
                (appContext as? Application)?.let { app ->
                    activateAppIfEligible(app)
                }
                if (BuildConfig.DEBUG) {
                    Log.d(TAG, "Meta SDK initialized with consent granted (appId=$appId).")
                }
            } else {
                FacebookSdk.setAutoLogAppEventsEnabled(false)
                FacebookSdk.setAdvertiserIDCollectionEnabled(false)
                if (BuildConfig.DEBUG) {
                    Log.d(TAG, "Meta SDK tracking paused: UMP consent not granted.")
                }
            }
        }.onFailure { error ->
            if (BuildConfig.DEBUG) {
                Log.w(TAG, "Meta SDK init error: ${error.javaClass.simpleName}")
            }
        }
    }

    /**
     * Tracks app install / launch via Meta's official `activateApp` once per foreground session,
     * strictly gated behind consent and valid Client Token.
     */
    fun activateAppIfEligible(application: Application) {
        if (!hasConsent || !isConfigured(application) || appActivatedForSession) return
        runCatching {
            if (!FacebookSdk.isFullyInitialized()) return
            AppEventsLogger.activateApp(application)
            appActivatedForSession = true
            if (BuildConfig.DEBUG) {
                Log.d(TAG, "Meta activateApp logged for app launch.")
            }
        }
    }

    /**
     * Resets per-session activation guard when the app leaves the foreground.
     */
    fun onAppStopped() {
        appActivatedForSession = false
    }

    /**
     * Forwards an AdMob paid event to Meta using the official `EVENT_NAME_AD_IMPRESSION` event.
     * Deduplicated per impression key, skipped for test ads, and strictly consent-gated.
     */
    fun logAdImpressionRevenue(
        context: Context,
        adFormat: String,
        adUnitId: String,
        valueMicros: Long,
        currencyCode: String,
        responseId: String?,
        isTestAd: Boolean,
    ) {
        val appContext = context.applicationContext
        val configured = isConfigured(appContext)
        if (!shouldLogPaidEvent(configured, hasConsent, isTestAd, valueMicros, currencyCode)) {
            if (BuildConfig.DEBUG) {
                Log.d(
                    TAG,
                    "meta_ad_revenue_skipped format=$adFormat configured=$configured " +
                        "consent=$hasConsent testAd=$isTestAd valueMicros=$valueMicros currency=$currencyCode",
                )
            }
            return
        }

        val dedupeKey = if (!responseId.isNullOrBlank()) {
            "$adFormat|$adUnitId|$responseId"
        } else {
            "$adFormat|$adUnitId|$valueMicros|$currencyCode"
        }
        if (!seenImpressionKeys.add(dedupeKey)) {
            if (BuildConfig.DEBUG) {
                Log.d(TAG, "meta_ad_revenue_duplicate_ignored key=$dedupeKey")
            }
            return
        }

        val valueUnits = valueMicros / 1_000_000.0
        runCatching {
            if (!FacebookSdk.isFullyInitialized()) return
            val logger = AppEventsLogger.newLogger(appContext)
            val params = Bundle().apply {
                putString(AppEventsConstants.EVENT_PARAM_CURRENCY, currencyCode)
                putString(AppEventsConstants.EVENT_PARAM_AD_TYPE, adFormat.take(32))
            }
            logger.logEvent(
                AppEventsConstants.EVENT_NAME_AD_IMPRESSION,
                valueUnits,
                params,
            )
            if (BuildConfig.DEBUG) {
                Log.d(
                    TAG,
                    "meta_ad_impression_logged format=$adFormat value=$valueUnits currency=$currencyCode",
                )
            }
        }.onFailure { error ->
            if (BuildConfig.DEBUG) {
                Log.w(TAG, "Failed to log Meta ad impression: ${error.javaClass.simpleName}")
            }
        }
    }
}
