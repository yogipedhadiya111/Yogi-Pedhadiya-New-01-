package com.example.ads

import android.content.Context
import android.graphics.Typeface
import android.graphics.drawable.GradientDrawable
import android.os.Handler
import android.os.Looper
import android.text.TextUtils
import android.util.TypedValue
import android.view.Gravity
import android.view.View
import android.view.ViewGroup
import android.widget.Button
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.TextView
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.isImeVisible
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.wrapContentHeight
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.HorizontalDivider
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
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import com.example.R
import com.google.android.libraries.ads.mobile.sdk.banner.AdSize
import com.google.android.libraries.ads.mobile.sdk.banner.AdView
import com.google.android.libraries.ads.mobile.sdk.banner.BannerAd
import com.google.android.libraries.ads.mobile.sdk.banner.BannerAdEventCallback
import com.google.android.libraries.ads.mobile.sdk.banner.BannerAdRequest
import com.google.android.libraries.ads.mobile.sdk.common.AdChoicesPlacement
import com.google.android.libraries.ads.mobile.sdk.common.AdChoicesView
import com.google.android.libraries.ads.mobile.sdk.common.AdLoadCallback
import com.google.android.libraries.ads.mobile.sdk.common.AdValue
import com.google.android.libraries.ads.mobile.sdk.common.LoadAdError
import com.google.android.libraries.ads.mobile.sdk.nativead.MediaView
import com.google.android.libraries.ads.mobile.sdk.nativead.NativeAd
import com.google.android.libraries.ads.mobile.sdk.nativead.NativeAdEventCallback
import com.google.android.libraries.ads.mobile.sdk.nativead.NativeAdLoader
import com.google.android.libraries.ads.mobile.sdk.nativead.NativeAdLoaderCallback
import com.google.android.libraries.ads.mobile.sdk.nativead.NativeAdRequest
import com.google.android.libraries.ads.mobile.sdk.nativead.NativeAdView

enum class NativeAdStyle {
    COMPACT,
    INLINE,
    LARGE,
}

/**
 * Process-scoped cache so switching Inbox tabs or recomposing a LazyColumn
 * reuses already-loaded native ads instead of firing duplicate requests.
 */
object NativeAdCache {
    private val ads = mutableMapOf<String, NativeAd>()
    private val inFlight = mutableSetOf<String>()
    private val failed = mutableSetOf<String>()
    private val listeners = mutableMapOf<String, MutableList<(NativeAd?) -> Unit>>()
    private val mainHandler = Handler(Looper.getMainLooper())

    fun get(cacheKey: String): NativeAd? = ads[cacheKey]

    fun hasFailed(cacheKey: String): Boolean = cacheKey in failed

    fun loadOrReuse(
        context: Context,
        placement: AdPlacement,
        cacheKey: String,
        onResult: (NativeAd?) -> Unit,
    ) {
        ads[cacheKey]?.let {
            onResult(it)
            return
        }
        if (cacheKey in failed) {
            onResult(null)
            return
        }
        listeners.getOrPut(cacheKey) { mutableListOf() }.add(onResult)
        if (cacheKey in inFlight) return

        inFlight.add(cacheKey)
        val unitId = AdConfig.unitId(context, placement)
        val request = NativeAdRequest.Builder(
            unitId,
            listOf(NativeAd.NativeAdType.NATIVE),
        )
            .setAdChoicesPlacement(AdChoicesPlacement.TOP_RIGHT)
            .build()

        val appContext = context.applicationContext
        NativeAdLoader.load(
            request,
            object : NativeAdLoaderCallback {
                override fun onNativeAdLoaded(nativeAd: NativeAd) {
                    nativeAd.adEventCallback = object : NativeAdEventCallback {
                        override fun onAdPaid(value: AdValue) {
                            AdDiagnostics.logPaidEvent(
                                context = appContext,
                                adFormat = "NATIVE_${placement.name}",
                                adUnitId = nativeAd.adUnitId,
                                adValue = value,
                                responseInfo = nativeAd.getResponseInfo(),
                            )
                        }
                    }
                    mainHandler.post {
                        inFlight.remove(cacheKey)
                        failed.remove(cacheKey)
                        ads.put(cacheKey, nativeAd)?.destroy()
                        AdDiagnostics.logAdLoaded(appContext, "NATIVE_${placement.name}", unitId)
                        val pending = listeners.remove(cacheKey).orEmpty()
                        pending.forEach { it(nativeAd) }
                    }
                }

                override fun onAdFailedToLoad(adError: LoadAdError) {
                    mainHandler.post {
                        inFlight.remove(cacheKey)
                        failed.add(cacheKey)
                        AdDiagnostics.logAdLoadFailure(appContext, "NATIVE_${placement.name}", unitId, adError)
                        val pending = listeners.remove(cacheKey).orEmpty()
                        pending.forEach { it(null) }
                    }
                }
            },
        )
    }

    fun clearAll() {
        ads.values.forEach { it.destroy() }
        ads.clear()
        inFlight.clear()
        failed.clear()
        listeners.clear()
    }
}

/**
 * Anchored adaptive banner rendered in its own reserved layout area.
 * Automatically hides when consent is not ready, [visible] is false,
 * the software keyboard (IME) is open, or loading fails.
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun AnchoredAdaptiveBanner(
    placement: AdPlacement,
    modifier: Modifier = Modifier,
    visible: Boolean = true,
    showTopDivider: Boolean = true,
    reserveWhileLoading: Boolean = false,
    onLoadedChange: (Boolean) -> Unit = {},
    onLoadFailed: () -> Unit = {},
) {
    val imeVisible = WindowInsets.isImeVisible
    val shouldShowSlot = AdManager.adsReady && visible && !imeVisible
    if (!shouldShowSlot) {
        LaunchedEffect(shouldShowSlot) { onLoadedChange(false) }
        return
    }

    val adLabel = stringResource(R.string.ad_label)
    BoxWithConstraints(
        modifier = modifier
            .fillMaxWidth()
            .testTag("banner_slot_${placement.name.lowercase()}"),
        contentAlignment = Alignment.Center,
    ) {
        val context = LocalContext.current
        val widthDp = maxWidth.value.toInt().coerceAtLeast(320)
        val reservedHeightDp = remember(context, widthDp) {
            runCatching {
                AdSize.getCurrentOrientationAnchoredAdaptiveBannerAdSize(context, widthDp)
                    .height
                    .coerceAtLeast(50)
            }.getOrDefault(60)
        }
        val adView = remember(context, placement) { AdView(context) }
        var loaded by remember(adView) { mutableStateOf(false) }
        var failed by remember(adView) { mutableStateOf(false) }

        LaunchedEffect(adView, widthDp, placement) {
            val unitId = AdConfig.unitId(context, placement)
            val adSize = AdSize.getCurrentOrientationAnchoredAdaptiveBannerAdSize(context, widthDp)
            val request = BannerAdRequest.Builder(unitId, adSize).build()
            val appContext = context.applicationContext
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
                        AdDiagnostics.logAdLoaded(appContext, "BANNER_${placement.name}", unitId)
                        failed = false
                        loaded = true
                        onLoadedChange(true)
                    }

                    override fun onAdFailedToLoad(adError: LoadAdError) {
                        AdDiagnostics.logAdLoadFailure(appContext, "BANNER_${placement.name}", unitId, adError)
                        loaded = false
                        failed = true
                        onLoadedChange(false)
                        onLoadFailed()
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
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(MaterialTheme.colorScheme.surface)
                    .semantics { contentDescription = adLabel },
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                if (showTopDivider) {
                    HorizontalDivider(
                        thickness = 0.5.dp,
                        color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f),
                    )
                }
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = reservedHeightDp.dp)
                        .padding(vertical = 2.dp),
                    contentAlignment = Alignment.Center,
                ) {
                    AndroidView(
                        factory = { adView },
                        modifier = Modifier.wrapContentHeight(),
                    )
                }
            }
        } else if (reserveWhileLoading && !failed) {
            // Reserve the exact adaptive banner height while actively loading so bottom nav never jumps.
            // Collapses immediately if loading fails (no-fill/offline) or ads are disabled.
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = reservedHeightDp.dp)
                    .background(MaterialTheme.colorScheme.surface)
                    .padding(vertical = 2.dp),
            )
        }
    }
}

/**
 * Policy-compliant MessaFlow Native Ad card using the Google Mobile Ads Next-Gen SDK.
 * Displays clear "Ad" badge, AdChoices icon, headline, body/advertiser, optional media
 * (for LARGE), and a MessaFlow blue CTA button. Collapses cleanly on failure.
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun NativeAdCard(
    placement: AdPlacement,
    style: NativeAdStyle,
    cacheKey: String,
    modifier: Modifier = Modifier,
) {
    val imeVisible = WindowInsets.isImeVisible
    if (!AdManager.adsReady || imeVisible) return

    val context = LocalContext.current
    var nativeAd by remember(cacheKey) { mutableStateOf(NativeAdCache.get(cacheKey)) }
    val adBadgeText = stringResource(R.string.ad_label)

    LaunchedEffect(cacheKey, placement, AdManager.adsReady) {
        if (nativeAd == null && !NativeAdCache.hasFailed(cacheKey)) {
            NativeAdCache.loadOrReuse(context, placement, cacheKey) { loaded ->
                nativeAd = loaded
            }
        }
    }

    val currentAd = nativeAd ?: return

    val surfaceColor = MaterialTheme.colorScheme.surfaceContainerLow
    val outlineColor = MaterialTheme.colorScheme.outlineVariant
    val primaryColor = MaterialTheme.colorScheme.primary
    val onPrimaryColor = MaterialTheme.colorScheme.onPrimary
    val onSurfaceColor = MaterialTheme.colorScheme.onSurface
    val onSurfaceVariantColor = MaterialTheme.colorScheme.onSurfaceVariant
    val badgeBgColor = MaterialTheme.colorScheme.primaryContainer
    val badgeTextColor = MaterialTheme.colorScheme.onPrimaryContainer

    Surface(
        modifier = modifier
            .fillMaxWidth()
            .testTag("native_ad_card_${placement.name.lowercase()}"),
        shape = RoundedCornerShape(if (style == NativeAdStyle.LARGE) 20.dp else 16.dp),
        color = surfaceColor,
        border = BorderStroke(1.dp, outlineColor.copy(alpha = 0.7f)),
    ) {
        AndroidView(
            modifier = Modifier
                .fillMaxWidth()
                .wrapContentHeight(),
            factory = { ctx ->
                buildNativeAdView(
                    context = ctx,
                    nativeAd = currentAd,
                    style = style,
                    adBadgeText = adBadgeText,
                    headlineColor = onSurfaceColor.toArgb(),
                    bodyColor = onSurfaceVariantColor.toArgb(),
                    ctaBgColor = primaryColor.toArgb(),
                    ctaTextColor = onPrimaryColor.toArgb(),
                    badgeBgColor = badgeBgColor.toArgb(),
                    badgeTextColor = badgeTextColor.toArgb(),
                )
            },
            update = { adView ->
                // Only detach on dispose; NativeAd instance stays owned by NativeAdCache.
                adView.tag = cacheKey
            },
            onRelease = { adView ->
                adView.removeAllViews()
            },
        )
    }
}

private fun dp(context: Context, value: Float): Int {
    return TypedValue.applyDimension(
        TypedValue.COMPLEX_UNIT_DIP,
        value,
        context.resources.displayMetrics,
    ).toInt()
}

private fun buildNativeAdView(
    context: Context,
    nativeAd: NativeAd,
    style: NativeAdStyle,
    adBadgeText: String,
    headlineColor: Int,
    bodyColor: Int,
    ctaBgColor: Int,
    ctaTextColor: Int,
    badgeBgColor: Int,
    badgeTextColor: Int,
): NativeAdView {
    val adView = NativeAdView(context)
    val outerPadH = dp(context, if (style == NativeAdStyle.LARGE) 14f else 12f)
    val outerPadV = dp(context, if (style == NativeAdStyle.LARGE) 12f else 10f)

    val root = LinearLayout(context).apply {
        orientation = LinearLayout.VERTICAL
        setPadding(outerPadH, outerPadV, outerPadH, outerPadV)
        layoutParams = ViewGroup.LayoutParams(
            ViewGroup.LayoutParams.MATCH_PARENT,
            ViewGroup.LayoutParams.WRAP_CONTENT,
        )
    }

    // Header row: "Ad" badge + Advertiser + AdChoicesView
    val badgeRow = LinearLayout(context).apply {
        orientation = LinearLayout.HORIZONTAL
        gravity = Gravity.CENTER_VERTICAL
        layoutParams = LinearLayout.LayoutParams(
            LinearLayout.LayoutParams.MATCH_PARENT,
            LinearLayout.LayoutParams.WRAP_CONTENT,
        )
    }

    val badge = TextView(context).apply {
        text = adBadgeText
        setTextSize(TypedValue.COMPLEX_UNIT_SP, 10f)
        setTypeface(typeface, Typeface.BOLD)
        setTextColor(badgeTextColor)
        setPadding(dp(context, 6f), dp(context, 2f), dp(context, 6f), dp(context, 2f))
        background = GradientDrawable().apply {
            setColor(badgeBgColor)
            cornerRadius = dp(context, 6f).toFloat()
        }
    }
    badgeRow.addView(badge)

    val advertiserView = TextView(context).apply {
        text = nativeAd.advertiser.orEmpty()
        setTextSize(TypedValue.COMPLEX_UNIT_SP, 11f)
        setTextColor(bodyColor)
        maxLines = 1
        ellipsize = TextUtils.TruncateAt.END
        visibility = if (!nativeAd.advertiser.isNullOrBlank()) View.VISIBLE else View.GONE
        layoutParams = LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f).apply {
            marginStart = dp(context, 8f)
        }
    }
    badgeRow.addView(advertiserView)

    val adChoicesView = AdChoicesView(context).apply {
        layoutParams = LinearLayout.LayoutParams(
            LinearLayout.LayoutParams.WRAP_CONTENT,
            LinearLayout.LayoutParams.WRAP_CONTENT,
        )
    }
    badgeRow.addView(adChoicesView)
    root.addView(badgeRow)

    // Content row: Icon + Headline/Body (+ optional inline CTA)
    val contentRow = LinearLayout(context).apply {
        orientation = LinearLayout.HORIZONTAL
        gravity = Gravity.CENTER_VERTICAL
        layoutParams = LinearLayout.LayoutParams(
            LinearLayout.LayoutParams.MATCH_PARENT,
            LinearLayout.LayoutParams.WRAP_CONTENT,
        ).apply {
            topMargin = dp(context, 8f)
        }
    }

    val iconSize = dp(context, if (style == NativeAdStyle.LARGE) 44f else 40f)
    val iconView = ImageView(context).apply {
        scaleType = ImageView.ScaleType.CENTER_CROP
        val drawable = nativeAd.icon?.drawable
        if (drawable != null) {
            setImageDrawable(drawable)
            visibility = View.VISIBLE
        } else {
            visibility = View.GONE
        }
        layoutParams = LinearLayout.LayoutParams(iconSize, iconSize).apply {
            marginEnd = dp(context, 10f)
        }
    }
    contentRow.addView(iconView)

    val textCol = LinearLayout(context).apply {
        orientation = LinearLayout.VERTICAL
        layoutParams = LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f)
    }

    val headlineView = TextView(context).apply {
        text = nativeAd.headline.orEmpty()
        setTextSize(TypedValue.COMPLEX_UNIT_SP, if (style == NativeAdStyle.LARGE) 15f else 14f)
        setTypeface(typeface, Typeface.BOLD)
        setTextColor(headlineColor)
        maxLines = if (style == NativeAdStyle.LARGE) 2 else 1
        ellipsize = TextUtils.TruncateAt.END
    }
    textCol.addView(headlineView)

    val bodyView = TextView(context).apply {
        text = nativeAd.body.orEmpty()
        setTextSize(TypedValue.COMPLEX_UNIT_SP, 12f)
        setTextColor(bodyColor)
        maxLines = if (style == NativeAdStyle.LARGE) 2 else 1
        ellipsize = TextUtils.TruncateAt.END
        visibility = if (!nativeAd.body.isNullOrBlank()) View.VISIBLE else View.GONE
        layoutParams = LinearLayout.LayoutParams(
            LinearLayout.LayoutParams.MATCH_PARENT,
            LinearLayout.LayoutParams.WRAP_CONTENT,
        ).apply {
            topMargin = dp(context, 2f)
        }
    }
    textCol.addView(bodyView)
    contentRow.addView(textCol)

    val ctaText = nativeAd.callToAction
    val ctaButton = Button(context).apply {
        text = ctaText.orEmpty()
        isAllCaps = false
        setTextSize(TypedValue.COMPLEX_UNIT_SP, 12f)
        setTypeface(typeface, Typeface.BOLD)
        setTextColor(ctaTextColor)
        minHeight = dp(context, 36f)
        minimumHeight = dp(context, 36f)
        minWidth = dp(context, 64f)
        minimumWidth = dp(context, 64f)
        setPadding(dp(context, 14f), dp(context, 6f), dp(context, 14f), dp(context, 6f))
        background = GradientDrawable().apply {
            setColor(ctaBgColor)
            cornerRadius = dp(context, 18f).toFloat()
        }
        visibility = if (!ctaText.isNullOrBlank()) View.VISIBLE else View.GONE
    }

    if (style != NativeAdStyle.LARGE) {
        ctaButton.layoutParams = LinearLayout.LayoutParams(
            LinearLayout.LayoutParams.WRAP_CONTENT,
            LinearLayout.LayoutParams.WRAP_CONTENT,
        ).apply {
            marginStart = dp(context, 10f)
        }
        contentRow.addView(ctaButton)
    }
    root.addView(contentRow)

    var mediaView: MediaView? = null
    if (style == NativeAdStyle.LARGE) {
        val hasMedia = nativeAd.mediaContent.hasVideoContent ||
            nativeAd.mediaContent.mainImage != null ||
            nativeAd.image?.drawable != null
        if (hasMedia) {
            val mv = MediaView(context).apply {
                mediaContent = nativeAd.mediaContent
                imageScaleType = ImageView.ScaleType.CENTER_CROP
                layoutParams = LinearLayout.LayoutParams(
                    LinearLayout.LayoutParams.MATCH_PARENT,
                    dp(context, 140f),
                ).apply {
                    topMargin = dp(context, 10f)
                }
            }
            mediaView = mv
            root.addView(mv)
        }
        ctaButton.layoutParams = LinearLayout.LayoutParams(
            LinearLayout.LayoutParams.MATCH_PARENT,
            dp(context, 42f),
        ).apply {
            topMargin = dp(context, 10f)
        }
        root.addView(ctaButton)
    }

    adView.addView(root)
    adView.headlineView = headlineView
    adView.bodyView = bodyView
    adView.advertiserView = advertiserView
    adView.iconView = iconView
    adView.callToActionView = ctaButton
    adView.adChoicesView = adChoicesView
    adView.registerNativeAd(nativeAd, mediaView)
    return adView
}
