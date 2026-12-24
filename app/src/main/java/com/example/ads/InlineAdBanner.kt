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
            val unitId = if (com.example.BuildConfig.ADMOB_TEST_ADS || (context.applicationInfo.flags and ApplicationInfo.FLAG_DEBUGGABLE) != 0) "ca-app-pub-3940256099942544/9214589741" else "ca-app-pub-6045802280980686/5556674778"
            val adSize = AdSize.getInlineAdaptiveBannerAdSize(width, 120)
            val request = BannerAdRequest.Builder(unitId, adSize).build()
            adView.loadAd(request, object : AdLoadCallback<BannerAd> {
                override fun onAdLoaded(ad: BannerAd) { loaded = true }
                override fun onAdFailedToLoad(adError: LoadAdError) { loaded = false }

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