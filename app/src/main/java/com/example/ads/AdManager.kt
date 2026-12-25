package com.example.ads

import android.app.Activity
import android.content.Context
import android.content.ContextWrapper
import android.os.Handler
import android.os.Looper
import java.lang.ref.WeakReference
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import com.example.analytics.AppAnalytics
import com.example.analytics.MetaAnalytics
import com.google.android.libraries.ads.mobile.sdk.MobileAds
import com.google.android.libraries.ads.mobile.sdk.appopen.AppOpenAd
import com.google.android.libraries.ads.mobile.sdk.appopen.AppOpenAdEventCallback
import com.google.android.libraries.ads.mobile.sdk.common.AdLoadCallback
import com.google.android.libraries.ads.mobile.sdk.common.AdRequest
import com.google.android.libraries.ads.mobile.sdk.common.AdValue
import com.google.android.libraries.ads.mobile.sdk.common.FullScreenContentError
import com.google.android.libraries.ads.mobile.sdk.common.LoadAdError
import com.google.android.libraries.ads.mobile.sdk.initialization.InitializationConfig
import com.google.android.libraries.ads.mobile.sdk.interstitial.InterstitialAd
import com.google.android.libraries.ads.mobile.sdk.interstitial.InterstitialAdEventCallback
import com.google.android.ump.ConsentInformation
import com.google.android.ump.ConsentRequestParameters
import com.google.android.ump.UserMessagingPlatform

/**
 * Manages Google UMP consent, Mobile Ads Next-Gen SDK initialization,
 * frequency-capped App Open ads, and ready-but-gated Interstitial support.
 *
 * No SMS text, OTPs, phone numbers, contacts, or call data are ever read by
 * or shared with AdManager. Core SMS features remain usable even when consent
 * or ad loading fails or the device is offline.
 */
object AdManager {
    var adsReady by mutableStateOf(false)
        private set

    var privacyOptionsRequired by mutableStateOf(false)
        private set

    var isFullscreenAdShowing by mutableStateOf(false)
        private set

    /**
     * Suppresses all fullscreen ads (App Open / Interstitial) during sensitive user flows
     * such as Google Drive sign-in, backup, restore, or confirmation dialogs.
     */
    var isSensitiveFlowActive by mutableStateOf(false)

    private var sdkStarted = false
    private var sdkInitialized = false
    private var consentFlowActive = false
    private var consentReady = false

    private var cachedAppOpenAd: AppOpenAd? = null
    private var appOpenLoadTimeMs: Long = 0L
    private var isLoadingAppOpen = false

    private var cachedInterstitialAd: InterstitialAd? = null
    private var isLoadingInterstitial = false

    private val mainHandler = Handler(Looper.getMainLooper())

    fun activityFrom(context: Context): Activity? {
        var current: Context = context
        while (current is ContextWrapper) {
            if (current is Activity) return current
            val base = current.baseContext
            if (base === current) break
            current = base
        }
        return current as? Activity
    }

    fun requestConsent(activity: Activity) {
        if (consentFlowActive) return
        consentFlowActive = true
        val consent = UserMessagingPlatform.getConsentInformation(activity)
        // Allow previously granted consent to initialize ads promptly even if offline.
        if (consent.canRequestAds()) {
            AppAnalytics.updateAdConsent(activity.applicationContext, canRequestAds = true)
            MetaAnalytics.updateConsentAndInit(activity.applicationContext, canRequestAds = true)
            startSdk(activity)
        }
        consent.requestConsentInfoUpdate(
            activity,
            ConsentRequestParameters.Builder().build(),
            { onConsentUpdated(activity) },
            { error ->
                consentFlowActive = false
                AdDiagnostics.logConsentState(activity, "update_failed code=${error.errorCode} msg=${error.message}")
                val canRequest = consent.canRequestAds()
                AppAnalytics.updateAdConsent(activity.applicationContext, canRequestAds = canRequest)
                MetaAnalytics.updateConsentAndInit(activity.applicationContext, canRequestAds = canRequest)
                if (canRequest) {
                    startSdk(activity)
                } else {
                    adsReady = false
                }
            },
        )
    }

    private fun onConsentUpdated(activity: Activity) {
        val consent = UserMessagingPlatform.getConsentInformation(activity)
        privacyOptionsRequired = consent.privacyOptionsRequirementStatus ==
            ConsentInformation.PrivacyOptionsRequirementStatus.REQUIRED
        UserMessagingPlatform.loadAndShowConsentFormIfRequired(activity) { error ->
            consentFlowActive = false
            val canRequest = consent.canRequestAds()
            AppAnalytics.updateAdConsent(activity.applicationContext, canRequestAds = canRequest)
            MetaAnalytics.updateConsentAndInit(activity.applicationContext, canRequestAds = canRequest)
            if (error != null) {
                AdDiagnostics.logConsentState(activity, "form_error code=${error.errorCode} msg=${error.message}")
            }
            if (error == null && canRequest) {
                startSdk(activity)
            } else if (!canRequest) {
                consentReady = false
                adsReady = false
            }
        }
    }

    fun showPrivacyOptions(activity: Activity) {
        if (consentFlowActive) return
        consentFlowActive = true
        consentReady = false
        adsReady = false
        UserMessagingPlatform.showPrivacyOptionsForm(activity) { error ->
            consentFlowActive = false
            val consent = UserMessagingPlatform.getConsentInformation(activity)
            privacyOptionsRequired = consent.privacyOptionsRequirementStatus ==
                ConsentInformation.PrivacyOptionsRequirementStatus.REQUIRED
            val canRequest = consent.canRequestAds()
            AppAnalytics.updateAdConsent(activity.applicationContext, canRequestAds = canRequest)
            MetaAnalytics.updateConsentAndInit(activity.applicationContext, canRequestAds = canRequest)
            if (error != null) {
                AdDiagnostics.logConsentState(activity, "privacy_options_error code=${error.errorCode} msg=${error.message}")
            }
            if (error == null && canRequest) {
                startSdk(activity)
            }
        }
    }

    private fun startSdk(activity: Activity) {
        consentReady = true
        if (sdkStarted) {
            adsReady = sdkInitialized && !consentFlowActive
            if (adsReady) {
                preloadAppOpen(activity.applicationContext)
            }
            return
        }
        sdkStarted = true
        val appContext = activity.applicationContext
        Thread {
            MobileAds.initialize(
                appContext,
                InitializationConfig.Builder(AdConfig.APP_ID).build(),
            ) {
                mainHandler.post {
                    sdkInitialized = true
                    adsReady = consentReady && !consentFlowActive
                    if (adsReady) {
                        preloadAppOpen(appContext)
                    }
                }
            }
        }.start()
    }

    // ------------------------------------------------------------------
    // App Open Ad (max 2 impressions per 24 hours, persisted locally)
    // ------------------------------------------------------------------

    fun canShowAppOpen(context: Context, nowMs: Long = System.currentTimeMillis()): Boolean {
        if (!adsReady || isFullscreenAdShowing || consentFlowActive || isSensitiveFlowActive) return false
        val prefs = context.getSharedPreferences(AdConfig.CAPS_PREFS_NAME, Context.MODE_PRIVATE)
        val timestamps = parseTimestamps(prefs.getString(AdConfig.KEY_APP_OPEN_TIMESTAMPS, ""))
        val lastFullscreen = prefs.getLong(AdConfig.KEY_LAST_FULLSCREEN_MS, 0L)
        return AdConfig.canShowAppOpenFromHistory(timestamps, lastFullscreen, nowMs)
    }

    private fun recordAppOpenShown(context: Context, nowMs: Long = System.currentTimeMillis()) {
        val prefs = context.getSharedPreferences(AdConfig.CAPS_PREFS_NAME, Context.MODE_PRIVATE)
        val existing = parseTimestamps(prefs.getString(AdConfig.KEY_APP_OPEN_TIMESTAMPS, ""))
        val updated = AdConfig.recordAppOpenTimestamp(existing, nowMs)
        prefs.edit()
            .putString(AdConfig.KEY_APP_OPEN_TIMESTAMPS, updated.joinToString(","))
            .putLong(AdConfig.KEY_LAST_FULLSCREEN_MS, nowMs)
            .apply()
    }

    fun preloadAppOpen(context: Context) {
        if (!adsReady || isLoadingAppOpen) return
        val existing = cachedAppOpenAd
        if (existing != null && !isAppOpenExpired()) return
        if (existing != null) {
            cachedAppOpenAd = null
            existing.destroy()
        }
        val appContext = context.applicationContext
        val unitId = AdConfig.unitId(appContext, AdPlacement.APP_OPEN)
        isLoadingAppOpen = true
        AppOpenAd.load(
            AdRequest.Builder(unitId).build(),
            object : AdLoadCallback<AppOpenAd> {
                override fun onAdLoaded(ad: AppOpenAd) {
                    mainHandler.post {
                        isLoadingAppOpen = false
                        cachedAppOpenAd = ad
                        appOpenLoadTimeMs = System.currentTimeMillis()
                        AdDiagnostics.logAdLoaded(appContext, "APP_OPEN", unitId)
                    }
                }

                override fun onAdFailedToLoad(adError: LoadAdError) {
                    mainHandler.post {
                        isLoadingAppOpen = false
                        AdDiagnostics.logAdLoadFailure(appContext, "APP_OPEN", unitId, adError)
                    }
                }
            },
        )
    }

    private fun isAppOpenExpired(nowMs: Long = System.currentTimeMillis()): Boolean {
        return appOpenLoadTimeMs <= 0L || nowMs - appOpenLoadTimeMs >= AdConfig.APP_OPEN_EXPIRY_MS
    }

    /**
     * Shows a cached App Open ad only when [isEligible] is true (e.g., returning
     * to the main Inbox after onboarding/role setup, never during SMS composition,
     * OTP access, calls, onboarding, permissions, or back-to-back fullscreen ads).
     */
    fun maybeShowAppOpen(activity: Activity, isEligible: Boolean) {
        if (!isEligible || activity.isFinishing || activity.isDestroyed) return
        if (!canShowAppOpen(activity)) {
            if (adsReady) preloadAppOpen(activity.applicationContext)
            return
        }
        val ad = cachedAppOpenAd
        if (ad == null || isAppOpenExpired()) {
            cachedAppOpenAd = null
            ad?.destroy()
            preloadAppOpen(activity.applicationContext)
            return
        }
        cachedAppOpenAd = null
        isFullscreenAdShowing = true
        val appContext = activity.applicationContext
        val activityRef = WeakReference(activity)
        var finished = false
        fun finishFullscreen(preloadNext: Boolean) {
            if (finished) return
            finished = true
            isFullscreenAdShowing = false
            // Defer destroy slightly so AdActivity finishes tearing down before releasing resources.
            mainHandler.postDelayed({ ad.destroy() }, 500L)
            if (preloadNext) {
                preloadAppOpen(appContext)
            }
        }
        ad.adEventCallback = object : AppOpenAdEventCallback {
            override fun onAdShowedFullScreenContent() {
                mainHandler.post {
                    recordAppOpenShown(appContext)
                }
            }

            override fun onAdDismissedFullScreenContent() {
                mainHandler.post {
                    finishFullscreen(preloadNext = true)
                }
            }

            override fun onAdFailedToShowFullScreenContent(fullScreenContentError: FullScreenContentError) {
                mainHandler.post {
                    AdDiagnostics.logAdShowFailure(appContext, "APP_OPEN", ad.adUnitId, fullScreenContentError)
                    finishFullscreen(preloadNext = true)
                }
            }

            override fun onAdPaid(value: AdValue) {
                AdDiagnostics.logPaidEvent(
                    context = appContext,
                    adFormat = "APP_OPEN",
                    adUnitId = ad.adUnitId,
                    adValue = value,
                    responseInfo = ad.getResponseInfo(),
                )
            }
        }
        val target = activityRef.get()
        if (target == null || target.isFinishing || target.isDestroyed) {
            finishFullscreen(preloadNext = true)
            return
        }
        try {
            ad.show(target)
        } catch (_: Exception) {
            finishFullscreen(preloadNext = true)
        }
    }

    // ------------------------------------------------------------------
    // Interstitial (wired & capped at 1 / 30 min; trigger disabled by policy)
    // ------------------------------------------------------------------

    fun canShowInterstitial(context: Context, nowMs: Long = System.currentTimeMillis()): Boolean {
        if (!AdConfig.INTERSTITIAL_TRIGGER_ENABLED) return false
        if (!adsReady || isFullscreenAdShowing || consentFlowActive || isSensitiveFlowActive) return false
        val prefs = context.getSharedPreferences(AdConfig.CAPS_PREFS_NAME, Context.MODE_PRIVATE)
        val lastInterstitial = prefs.getLong(AdConfig.KEY_LAST_INTERSTITIAL_MS, 0L)
        val lastFullscreen = prefs.getLong(AdConfig.KEY_LAST_FULLSCREEN_MS, 0L)
        return AdConfig.canShowInterstitialFromHistory(lastInterstitial, lastFullscreen, nowMs)
    }

    private fun recordInterstitialShown(context: Context, nowMs: Long = System.currentTimeMillis()) {
        val prefs = context.getSharedPreferences(AdConfig.CAPS_PREFS_NAME, Context.MODE_PRIVATE)
        prefs.edit()
            .putLong(AdConfig.KEY_LAST_INTERSTITIAL_MS, nowMs)
            .putLong(AdConfig.KEY_LAST_FULLSCREEN_MS, nowMs)
            .apply()
    }

    fun preloadInterstitial(context: Context) {
        if (!AdConfig.INTERSTITIAL_TRIGGER_ENABLED) return
        if (!adsReady || isLoadingInterstitial || cachedInterstitialAd != null) return
        val appContext = context.applicationContext
        val unitId = AdConfig.unitId(appContext, AdPlacement.INTERSTITIAL)
        isLoadingInterstitial = true
        InterstitialAd.load(
            AdRequest.Builder(unitId).build(),
            object : AdLoadCallback<InterstitialAd> {
                override fun onAdLoaded(ad: InterstitialAd) {
                    mainHandler.post {
                        isLoadingInterstitial = false
                        cachedInterstitialAd = ad
                        AdDiagnostics.logAdLoaded(appContext, "INTERSTITIAL", unitId)
                    }
                }

                override fun onAdFailedToLoad(adError: LoadAdError) {
                    mainHandler.post {
                        isLoadingInterstitial = false
                        AdDiagnostics.logAdLoadFailure(appContext, "INTERSTITIAL", unitId, adError)
                    }
                }
            },
        )
    }

    @Suppress("unused")
    fun maybeShowInterstitial(activity: Activity, isNaturalBreak: Boolean) {
        if (!isNaturalBreak || !canShowInterstitial(activity)) return
        val ad = cachedInterstitialAd ?: return
        cachedInterstitialAd = null
        isFullscreenAdShowing = true
        ad.adEventCallback = object : InterstitialAdEventCallback {
            override fun onAdShowedFullScreenContent() {
                mainHandler.post { recordInterstitialShown(activity.applicationContext) }
            }

            override fun onAdDismissedFullScreenContent() {
                mainHandler.post {
                    isFullscreenAdShowing = false
                    ad.destroy()
                }
            }

            override fun onAdFailedToShowFullScreenContent(fullScreenContentError: FullScreenContentError) {
                mainHandler.post {
                    AdDiagnostics.logAdShowFailure(
                        activity.applicationContext,
                        "INTERSTITIAL",
                        ad.adUnitId,
                        fullScreenContentError,
                    )
                    isFullscreenAdShowing = false
                    ad.destroy()
                }
            }

            override fun onAdPaid(value: AdValue) {
                AdDiagnostics.logPaidEvent(
                    context = activity.applicationContext,
                    adFormat = "INTERSTITIAL",
                    adUnitId = ad.adUnitId,
                    adValue = value,
                    responseInfo = ad.getResponseInfo(),
                )
            }
        }
        try {
            ad.show(activity)
        } catch (_: Exception) {
            isFullscreenAdShowing = false
            ad.destroy()
        }
    }

    private fun parseTimestamps(raw: String?): List<Long> {
        if (raw.isNullOrBlank()) return emptyList()
        return raw.split(",").mapNotNull { it.trim().toLongOrNull() }
    }
}