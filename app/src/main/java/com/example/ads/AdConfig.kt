package com.example.ads

import android.content.Context
import android.content.pm.ApplicationInfo
import com.example.BuildConfig

/**
 * Centralized Google AdMob configuration for MessaFlow: SMS & Calls.
 *
 * Uses official Google test ad unit IDs in debug builds or when
 * `-PadmobTestAds=true` is passed, and verified production unit IDs only
 * in non-debuggable release builds.
 *
 * Privacy guarantee: SMS text, OTPs, phone numbers, contacts, and call
 * data are never passed into any ad request, targeting keyword, or extra.
 */
enum class AdPlacement(
    val productionUnitId: String,
    val testUnitId: String,
) {
    APP_OPEN(
        productionUnitId = AdConfig.PROD_APP_OPEN,
        testUnitId = AdConfig.TEST_APP_OPEN,
    ),
    NATIVE_HOME_TOP(
        productionUnitId = AdConfig.PROD_NATIVE_HOME_TOP,
        testUnitId = AdConfig.TEST_NATIVE,
    ),
    NATIVE_HOME_INLINE(
        productionUnitId = AdConfig.PROD_NATIVE_HOME_INLINE,
        testUnitId = AdConfig.TEST_NATIVE,
    ),
    BANNER_HOME_BOTTOM(
        productionUnitId = AdConfig.PROD_BANNER_HOME_BOTTOM,
        testUnitId = AdConfig.TEST_BANNER,
    ),
    NATIVE_PERSONAL_TOP(
        productionUnitId = AdConfig.PROD_NATIVE_PERSONAL_TOP,
        testUnitId = AdConfig.TEST_NATIVE,
    ),
    BANNER_ARCHIVED(
        productionUnitId = AdConfig.PROD_BANNER_ARCHIVED,
        testUnitId = AdConfig.TEST_BANNER,
    ),
    BANNER_SCHEDULED(
        productionUnitId = AdConfig.PROD_BANNER_SCHEDULED,
        testUnitId = AdConfig.TEST_BANNER,
    ),
    BANNER_STARRED(
        productionUnitId = AdConfig.PROD_BANNER_STARRED,
        testUnitId = AdConfig.TEST_BANNER,
    ),
    BANNER_BLOCKED(
        productionUnitId = AdConfig.PROD_BANNER_BLOCKED,
        testUnitId = AdConfig.TEST_BANNER,
    ),
    /**
     * Inline adaptive banner for the AI Chat Smart Tools section.
     * Reuses the existing verified PROD_GENERIC_INLINE_BANNER unit ID until
     * a dedicated AI Chat ad unit is created in AdMob Console.
     */
    BANNER_AI_CHAT(
        productionUnitId = AdConfig.PROD_GENERIC_INLINE_BANNER,
        testUnitId = AdConfig.TEST_BANNER,
    ),
    NATIVE_LANGUAGE_LARGE(
        productionUnitId = AdConfig.PROD_NATIVE_LANGUAGE_LARGE,
        testUnitId = AdConfig.TEST_NATIVE,
    ),
    INTERSTITIAL(
        productionUnitId = AdConfig.PROD_INTERSTITIAL,
        testUnitId = AdConfig.TEST_INTERSTITIAL,
    ),
}

object AdConfig {
    const val APP_ID = "ca-app-pub-6045802280980686~1840791040"

    // Verified production AdMob unit IDs
    const val PROD_APP_OPEN = "ca-app-pub-6045802280980686/9217175039"
    const val PROD_NATIVE_HOME_TOP = "ca-app-pub-6045802280980686/3964848353"
    const val PROD_NATIVE_HOME_INLINE = "ca-app-pub-6045802280980686/6264029432"
    const val PROD_BANNER_HOME_BOTTOM = "ca-app-pub-6045802280980686/6399440003"
    const val PROD_NATIVE_PERSONAL_TOP = "ca-app-pub-6045802280980686/4202998998"
    const val PROD_BANNER_ARCHIVED = "ca-app-pub-6045802280980686/2889917326"
    const val PROD_BANNER_SCHEDULED = "ca-app-pub-6045802280980686/3073750153"
    const val PROD_BANNER_STARRED = "ca-app-pub-6045802280980686/4643505205"
    const val PROD_BANNER_BLOCKED = "ca-app-pub-6045802280980686/5549713561"
    const val PROD_NATIVE_LANGUAGE_LARGE = "ca-app-pub-6045802280980686/3330423535"
    const val PROD_INTERSTITIAL = "ca-app-pub-6045802280980686/8834031652"

    // Existing generic inline banner unit (kept unchanged inside InlineAdBanner.kt)
    const val PROD_GENERIC_INLINE_BANNER = "ca-app-pub-6045802280980686/5556674778"

    // Official Google AdMob test ad unit IDs
    const val TEST_APP_OPEN = "ca-app-pub-3940256099942544/9257395921"
    const val TEST_BANNER = "ca-app-pub-3940256099942544/9214589741"
    const val TEST_NATIVE = "ca-app-pub-3940256099942544/2247696110"
    const val TEST_INTERSTITIAL = "ca-app-pub-3940256099942544/1033173712"

    // Frequency & safety caps
    const val APP_OPEN_MAX_PER_24H = 2
    const val APP_OPEN_WINDOW_MS = 24L * 60L * 60L * 1000L
    const val APP_OPEN_EXPIRY_MS = 4L * 60L * 60L * 1000L
    const val INTERSTITIAL_MIN_INTERVAL_MS = 30L * 60L * 1000L
    const val FULLSCREEN_COOLDOWN_MS = 60L * 1000L

    // Inline native ad spacing rules
    const val INLINE_NATIVE_INTERVAL_ROWS = 8
    const val INLINE_NATIVE_MIN_LIST_SIZE = 8
    const val INLINE_NATIVE_MAX_SLOTS = 3
    const val PERSONAL_NATIVE_MIN_LIST_SIZE = 3

    // Local SharedPreferences storage for frequency capping (never stores SMS data)
    const val CAPS_PREFS_NAME = "messaflow_ad_caps"
    const val KEY_APP_OPEN_TIMESTAMPS = "app_open_timestamps"
    const val KEY_LAST_INTERSTITIAL_MS = "last_interstitial_ms"
    const val KEY_LAST_FULLSCREEN_MS = "last_fullscreen_ms"

    /**
     * Interstitials are intentionally left untriggered in this release because
     * MessaFlow's core actions (sending/reading SMS, OTP copy, opening dialer,
     * permissions, and startup) must never be interrupted, and no genuine
     * long-running post-task natural break exists yet.
     */
    const val INTERSTITIAL_TRIGGER_ENABLED = false

    fun shouldUseTestAds(admobTestAdsFlag: Boolean, isDebuggable: Boolean): Boolean {
        return admobTestAdsFlag || isDebuggable
    }

    fun useTestAds(context: Context): Boolean {
        val isDebuggable = (context.applicationInfo.flags and ApplicationInfo.FLAG_DEBUGGABLE) != 0
        return shouldUseTestAds(BuildConfig.ADMOB_TEST_ADS, isDebuggable)
    }

    fun unitId(context: Context, placement: AdPlacement): String {
        return if (useTestAds(context)) placement.testUnitId else placement.productionUnitId
    }

    /**
     * Computes which conversation indices should be followed by an inline native ad.
     * Guarantees at most 1 inline ad per 8 rows, none on short lists (< 8 rows),
     * and a strict upper cap so scrolling stays clean and uncluttered.
     */
    fun inlineNativeInsertAfterIndices(listSize: Int): List<Int> {
        if (listSize < INLINE_NATIVE_MIN_LIST_SIZE) return emptyList()
        val result = mutableListOf<Int>()
        var slot = 1
        while (slot <= INLINE_NATIVE_MAX_SLOTS) {
            val afterIndex = slot * INLINE_NATIVE_INTERVAL_ROWS - 1
            if (afterIndex >= listSize - 1) break
            result.add(afterIndex)
            slot++
        }
        return result
    }

    /**
     * Filters rolling 24-hour timestamps and checks whether an App Open impression is allowed.
     */
    fun canShowAppOpenFromHistory(
        timestampsMs: List<Long>,
        lastFullscreenMs: Long,
        nowMs: Long,
    ): Boolean {
        if (lastFullscreenMs > 0L && nowMs - lastFullscreenMs < FULLSCREEN_COOLDOWN_MS) {
            return false
        }
        val recentCount = timestampsMs.count { nowMs - it in 0L until APP_OPEN_WINDOW_MS }
        return recentCount < APP_OPEN_MAX_PER_24H
    }

    /**
     * Appends the current timestamp and prunes entries older than 24 hours.
     */
    fun recordAppOpenTimestamp(timestampsMs: List<Long>, nowMs: Long): List<Long> {
        return (timestampsMs.filter { nowMs - it in 0L until APP_OPEN_WINDOW_MS } + nowMs)
            .takeLast(APP_OPEN_MAX_PER_24H)
    }

    /**
     * Converts AdMob revenue micros (1,000,000 micros = 1 currency unit) to currency units.
     */
    fun microsToCurrencyUnits(valueMicros: Long): Double {
        return valueMicros / 1_000_000.0
    }

    /**
     * Formats an Impression-Level Ad Revenue paid event for debug-only diagnostics.
     * Contains zero SMS, contact, phone, or user-identifying data.
     */
    fun formatPaidEventLog(
        adFormat: String,
        adUnitId: String,
        valueMicros: Long,
        currencyCode: String,
        precisionType: String,
        adSource: String,
    ): String {
        val valueUnits = microsToCurrencyUnits(valueMicros)
        return "paid_event format=$adFormat unit=$adUnitId valueMicros=$valueMicros " +
            "value=${"%.6f".format(java.util.Locale.US, valueUnits)} currency=$currencyCode " +
            "precision=$precisionType source=$adSource"
    }

    /**
     * Checks whether an Interstitial impression satisfies both the 30-minute cap
     * and the shared fullscreen cooldown.
     */
    fun canShowInterstitialFromHistory(
        lastInterstitialMs: Long,
        lastFullscreenMs: Long,
        nowMs: Long,
    ): Boolean {
        if (!INTERSTITIAL_TRIGGER_ENABLED) return false
        if (lastFullscreenMs > 0L && nowMs - lastFullscreenMs < FULLSCREEN_COOLDOWN_MS) {
            return false
        }
        return lastInterstitialMs <= 0L || nowMs - lastInterstitialMs >= INTERSTITIAL_MIN_INTERVAL_MS
    }
}

/**
 * Debug-only AdMob diagnostic logger for load errors, show errors, and paid events.
 * Intentionally does NOT emit duplicate Firebase `ad_impression` events because AdMob
 * is linked to Firebase for automatic impression-level revenue reporting.
 */
object AdDiagnostics {
    private const val TAG = "MessaFlowAds"

    fun resolveAdSource(responseInfo: com.google.android.libraries.ads.mobile.sdk.common.ResponseInfo?): String {
        if (responseInfo == null) return "unknown"
        return responseInfo.loadedAdSourceResponseInfo?.name?.takeIf { it.isNotBlank() }
            ?: responseInfo.adapterClassName?.takeIf { it.isNotBlank() }
            ?: "unknown"
    }

    fun logPaidEvent(
        context: Context,
        adFormat: String,
        adUnitId: String,
        adValue: com.google.android.libraries.ads.mobile.sdk.common.AdValue,
        responseInfo: com.google.android.libraries.ads.mobile.sdk.common.ResponseInfo?,
    ) {
        val isTestAd = AdConfig.useTestAds(context)
        com.example.analytics.MetaAnalytics.logAdImpressionRevenue(
            context = context,
            adFormat = adFormat,
            adUnitId = adUnitId,
            valueMicros = adValue.valueMicros,
            currencyCode = adValue.currencyCode,
            responseId = responseInfo?.responseId,
            isTestAd = isTestAd,
        )
        if (!BuildConfig.DEBUG && !isTestAd) return
        val message = AdConfig.formatPaidEventLog(
            adFormat = adFormat,
            adUnitId = adUnitId,
            valueMicros = adValue.valueMicros,
            currencyCode = adValue.currencyCode,
            precisionType = adValue.precisionType.name,
            adSource = resolveAdSource(responseInfo),
        )
        android.util.Log.d(TAG, message)
    }

    fun logAdLoaded(context: Context, adFormat: String, adUnitId: String) {
        if (!BuildConfig.DEBUG && !AdConfig.useTestAds(context)) return
        android.util.Log.d(TAG, "ad_loaded format=$adFormat unit=$adUnitId testMode=${AdConfig.useTestAds(context)}")
    }

    fun logAdLoadFailure(
        context: Context,
        adFormat: String,
        adUnitId: String,
        error: com.google.android.libraries.ads.mobile.sdk.common.LoadAdError,
    ) {
        if (!BuildConfig.DEBUG && !AdConfig.useTestAds(context)) return
        android.util.Log.w(
            TAG,
            "ad_load_failed format=$adFormat unit=$adUnitId code=${error.code} " +
                "msg=${error.message} responseId=${error.responseInfo?.responseId ?: "none"}",
        )
    }

    fun logAdShowFailure(
        context: Context,
        adFormat: String,
        adUnitId: String,
        error: com.google.android.libraries.ads.mobile.sdk.common.FullScreenContentError,
    ) {
        if (!BuildConfig.DEBUG && !AdConfig.useTestAds(context)) return
        android.util.Log.w(
            TAG,
            "ad_show_failed format=$adFormat unit=$adUnitId code=${error.code} msg=${error.message}",
        )
    }

    fun logConsentState(context: Context, message: String) {
        if (!BuildConfig.DEBUG && !AdConfig.useTestAds(context)) return
        android.util.Log.d(TAG, "ump: $message")
    }
}

