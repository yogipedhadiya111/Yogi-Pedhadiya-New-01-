package com.example.ads

import com.google.android.libraries.ads.mobile.sdk.initialization.InitializationConfig
import android.app.Activity
import android.os.Handler
import android.os.Looper
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import com.google.android.libraries.ads.mobile.sdk.MobileAds
import com.google.android.ump.ConsentRequestParameters
import com.google.android.ump.UserMessagingPlatform
import com.google.android.ump.ConsentInformation

object AdManager {
    var adsReady by mutableStateOf(false)
    var privacyOptionsRequired by mutableStateOf(false)
    private var sdkStarted = false
    private var sdkInitialized = false
    private var consentFlowActive = false
    private var consentReady = false
    private val mainHandler = Handler(Looper.getMainLooper())
    fun activityFrom(context: android.content.Context): Activity? { var current = context; while (current is android.content.ContextWrapper) { if (current is Activity) return current; val base = current.baseContext; if (base === current) break; current = base }; return current as? Activity }

    fun requestConsent(activity: Activity) {
        if (consentFlowActive) return
        consentFlowActive = true
        consentReady = false
        adsReady = false
        val consent = UserMessagingPlatform.getConsentInformation(activity)
        consent.requestConsentInfoUpdate(activity, ConsentRequestParameters.Builder().build(), { onConsentUpdated(activity) }, { consentFlowActive = false; adsReady = false })

    }

    private fun onConsentUpdated(activity: Activity) {
        val consent = UserMessagingPlatform.getConsentInformation(activity)
        privacyOptionsRequired = consent.privacyOptionsRequirementStatus == ConsentInformation.PrivacyOptionsRequirementStatus.REQUIRED
        UserMessagingPlatform.loadAndShowConsentFormIfRequired(activity) { error ->
            consentFlowActive = false
            if (error == null && consent.canRequestAds()) startSdk(activity)
        }
    }

    fun showPrivacyOptions(activity: Activity) {
        if (consentFlowActive) return
        consentFlowActive = true
        consentReady = false
        adsReady = false
        UserMessagingPlatform.showPrivacyOptionsForm(activity) { error -> consentFlowActive = false; if (error == null && UserMessagingPlatform.getConsentInformation(activity).canRequestAds()) startSdk(activity) }

    }

    private fun startSdk(activity: Activity) {
        consentReady = true
        if (sdkStarted) {
            adsReady = sdkInitialized
            return

        }
        sdkStarted = true
        val context = activity.applicationContext
        Thread { MobileAds.initialize(context, InitializationConfig.Builder("ca-app-pub-6045802280980686~1840791040").build()) { mainHandler.post { sdkInitialized = true; adsReady = consentReady && !consentFlowActive } } }.start()

    }
}