package com.example.ads

import android.os.Handler
import android.os.Looper
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.isImeVisible
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.wrapContentHeight
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import com.example.R
import com.google.android.libraries.ads.mobile.sdk.banner.AdSize
import com.google.android.libraries.ads.mobile.sdk.banner.AdView
import com.google.android.libraries.ads.mobile.sdk.banner.BannerAd
import com.google.android.libraries.ads.mobile.sdk.banner.BannerAdEventCallback
import com.google.android.libraries.ads.mobile.sdk.banner.BannerAdRequest
import com.google.android.libraries.ads.mobile.sdk.common.AdLoadCallback
import com.google.android.libraries.ads.mobile.sdk.common.AdValue
import com.google.android.libraries.ads.mobile.sdk.common.LoadAdError

/**
 * Policy-compliant inline adaptive banner slot styled for MessaFlow surfaces.
 *
 * Automatically hides when consent is not ready, [visible] is false, the software
 * keyboard (IME) is open, the resolved ad unit ID is blank, or loading fails/no-fills.
 * Reserves a subtle compact frame only while actively loading to avoid jarring layout jumps.
 *
 * Privacy guarantee: zero SMS text, OTPs, prompts, search terms, or contact info are
 * ever attached to the ad request.
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun InlineAdBanner(
    modifier: Modifier = Modifier,
    placement: AdPlacement = AdPlacement.BANNER_AI_CHAT,
    visible: Boolean = true,
    reserveWhileLoading: Boolean = true,
    maxBannerHeightDp: Int = 100,
    testTag: String = "ai_chat_inline_ad_slot",
    onLoadedChange: (Boolean) -> Unit = {},
) {
    val imeVisible = WindowInsets.isImeVisible
    val context = LocalContext.current
    val resolvedUnitId = remember(context, placement) {
        AdConfig.unitId(context, placement)
    }
    val shouldShowSlot = AdManager.adsReady && visible && !imeVisible && resolvedUnitId.isNotBlank()
    if (!shouldShowSlot) {
        LaunchedEffect(shouldShowSlot) { onLoadedChange(false) }
        return
    }

    val adLabel = stringResource(R.string.ad_label)
    val mainHandler = remember { Handler(Looper.getMainLooper()) }

    BoxWithConstraints(
        modifier = modifier
            .fillMaxWidth()
            .testTag(testTag),
        contentAlignment = Alignment.Center,
    ) {
        // Reserve inner card padding (8dp each side) while keeping banner width >= 288dp on narrow phones.
        val innerHorizontalPaddingDp = if (maxWidth >= 352.dp) 12 else 6
        val bannerWidthDp = (maxWidth.value.toInt() - innerHorizontalPaddingDp * 2)
            .coerceAtLeast(250)
            .coerceAtMost(728)

        val adView = remember(context, placement, resolvedUnitId) { AdView(context) }
        var loaded by remember(adView) { mutableStateOf(false) }
        var failed by remember(adView) { mutableStateOf(false) }

        LaunchedEffect(adView, bannerWidthDp, resolvedUnitId, maxBannerHeightDp) {
            val appContext = context.applicationContext
            val adSize = AdSize.getInlineAdaptiveBannerAdSize(bannerWidthDp, maxBannerHeightDp)
            val request = BannerAdRequest.Builder(resolvedUnitId, adSize).build()
            adView.loadAd(
                request,
                object : AdLoadCallback<BannerAd> {
                    override fun onAdLoaded(ad: BannerAd) {
                        ad.adEventCallback = object : BannerAdEventCallback {
                            override fun onAdPaid(value: AdValue) {
                                AdDiagnostics.logPaidEvent(
                                    context = appContext,
                                    adFormat = "BANNER_${placement.name}",
                                    adUnitId = ad.adUnitId,
                                    adValue = value,
                                    responseInfo = ad.getResponseInfo(),
                                )
                            }
                        }
                        AdDiagnostics.logAdLoaded(appContext, "BANNER_${placement.name}", resolvedUnitId)
                        mainHandler.post {
                            failed = false
                            loaded = true
                            onLoadedChange(true)
                        }
                    }

                    override fun onAdFailedToLoad(adError: LoadAdError) {
                        AdDiagnostics.logAdLoadFailure(appContext, "BANNER_${placement.name}", resolvedUnitId, adError)
                        mainHandler.post {
                            loaded = false
                            failed = true
                            onLoadedChange(false)
                        }
                    }
                },
            )
        }

        DisposableEffect(adView) {
            onDispose {
                onLoadedChange(false)
                adView.destroy()
            }
        }

        if (loaded) {
            Surface(
                modifier = Modifier
                    .fillMaxWidth()
                    .semantics { contentDescription = adLabel },
                shape = RoundedCornerShape(16.dp),
                color = MaterialTheme.colorScheme.surfaceContainerLow,
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.7f)),
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(
                            horizontal = innerHorizontalPaddingDp.dp,
                            vertical = 8.dp,
                        ),
                    verticalArrangement = Arrangement.spacedBy(6.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.Start,
                    ) {
                        Text(
                            text = adLabel,
                            style = MaterialTheme.typography.labelSmall.copy(
                                fontSize = 10.sp,
                                fontWeight = FontWeight.SemiBold,
                            ),
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier
                                .clip(RoundedCornerShape(4.dp))
                                .background(MaterialTheme.colorScheme.surfaceContainerHigh)
                                .padding(horizontal = 6.dp, vertical = 1.dp),
                        )
                    }
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .wrapContentHeight(),
                        contentAlignment = Alignment.Center,
                    ) {
                        AndroidView(
                            factory = { adView },
                            modifier = Modifier.wrapContentHeight(),
                        )
                    }
                }
            }
        } else if (reserveWhileLoading && !failed) {
            // Subtle reserved space prevents scroll jumps while loading; collapses immediately on failure.
            Surface(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = 76.dp),
                shape = RoundedCornerShape(16.dp),
                color = MaterialTheme.colorScheme.surfaceContainerLow.copy(alpha = 0.55f),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.45f)),
            ) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 12.dp, vertical = 8.dp),
                    contentAlignment = Alignment.TopStart,
                ) {
                    Text(
                        text = adLabel,
                        style = MaterialTheme.typography.labelSmall.copy(
                            fontSize = 10.sp,
                            fontWeight = FontWeight.Medium,
                        ),
                        color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.7f),
                        modifier = Modifier
                            .clip(RoundedCornerShape(4.dp))
                            .background(MaterialTheme.colorScheme.surfaceContainerHigh.copy(alpha = 0.6f))
                            .padding(horizontal = 6.dp, vertical = 1.dp),
                    )
                }
            }
        }
    }
}