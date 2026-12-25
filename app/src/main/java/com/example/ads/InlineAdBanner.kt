package com.example.ads

import android.content.pm.ApplicationInfo
import androidx.compose.foundation.layout.*
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.viewinterop.AndroidView
import com.google.android.libraries.ads.mobile.sdk.banner.*
import com.google.android.libraries.ads.mobile.sdk.common.AdLoadCallback
import com.google.android.libraries.ads.mobile.sdk.common.AdValue
import com.google.android.libraries.ads.mobile.sdk.common.LoadAdError

@Composable
fun InlineAdBanner(modifier: Modifier = Modifier) {
    if (!AdManager.adsReady) return
    BoxWithConstraints(modifier = modifier.fillMaxWidth()) {
        val context = LocalContext.current
        val adView = remember(context) { AdView(context) }
        var loaded by remember(adView) { mutableStateOf(false) }
        val width = maxWidth.value.toInt().coerceAtLeast(1)
        LaunchedEffect(adView, width) {
            val appContext = context.applicationContext
            val unitId = if (AdConfig.useTestAds(appContext)) {
                AdConfig.TEST_BANNER
            } else {
                AdConfig.PROD_GENERIC_INLINE_BANNER
            }
            val adSize = AdSize.getInlineAdaptiveBannerAdSize(width, 120)
            val request = BannerAdRequest.Builder(unitId, adSize).build()
            adView.loadAd(request, object : AdLoadCallback<BannerAd> {
                override fun onAdLoaded(ad: BannerAd) {
                    ad.adEventCallback = object : BannerAdEventCallback {
                        override fun onAdPaid(value: AdValue) {
                            AdDiagnostics.logPaidEvent(
                                context = appContext,
                                adFormat = "INLINE_BANNER",
                                adUnitId = ad.adUnitId,
                                adValue = value,
                                responseInfo = ad.getResponseInfo(),
                            )
                        }
                    }
                    AdDiagnostics.logAdLoaded(appContext, "INLINE_BANNER", unitId)
                    loaded = true
                }

                override fun onAdFailedToLoad(adError: LoadAdError) {
                    AdDiagnostics.logAdLoadFailure(appContext, "INLINE_BANNER", unitId, adError)
                    loaded = false
                }
            })
        }
        DisposableEffect(adView) { onDispose { adView.destroy() } }
        if (loaded) {
            Column {
                Text("Ad")
                AndroidView(factory = { adView }, modifier = Modifier.wrapContentSize())

            }
        }
    }
}