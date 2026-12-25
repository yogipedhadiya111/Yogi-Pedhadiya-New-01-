package com.example

import com.example.ads.AdConfig
import com.example.ads.AdPlacement
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class AdConfigTest {

    @Test
    fun productionUnitIds_matchVerifiedAdMobConfiguration() {
        assertEquals("ca-app-pub-6045802280980686~1840791040", AdConfig.APP_ID)
        assertEquals("ca-app-pub-6045802280980686/9217175039", AdPlacement.APP_OPEN.productionUnitId)
        assertEquals("ca-app-pub-6045802280980686/3964848353", AdPlacement.NATIVE_HOME_TOP.productionUnitId)
        assertEquals("ca-app-pub-6045802280980686/6264029432", AdPlacement.NATIVE_HOME_INLINE.productionUnitId)
        assertEquals("ca-app-pub-6045802280980686/6399440003", AdPlacement.BANNER_HOME_BOTTOM.productionUnitId)
        assertEquals("ca-app-pub-6045802280980686/4202998998", AdPlacement.NATIVE_PERSONAL_TOP.productionUnitId)
        assertEquals("ca-app-pub-6045802280980686/2889917326", AdPlacement.BANNER_ARCHIVED.productionUnitId)
        assertEquals("ca-app-pub-6045802280980686/3073750153", AdPlacement.BANNER_SCHEDULED.productionUnitId)
        assertEquals("ca-app-pub-6045802280980686/4643505205", AdPlacement.BANNER_STARRED.productionUnitId)
        assertEquals("ca-app-pub-6045802280980686/5549713561", AdPlacement.BANNER_BLOCKED.productionUnitId)
        assertEquals("ca-app-pub-6045802280980686/3330423535", AdPlacement.NATIVE_LANGUAGE_LARGE.productionUnitId)
        assertEquals("ca-app-pub-6045802280980686/8834031652", AdPlacement.INTERSTITIAL.productionUnitId)
        assertEquals("ca-app-pub-6045802280980686/5556674778", AdConfig.PROD_GENERIC_INLINE_BANNER)
        assertEquals(AdConfig.PROD_GENERIC_INLINE_BANNER, AdPlacement.BANNER_AI_CHAT.productionUnitId)
        assertEquals(AdConfig.TEST_BANNER, AdPlacement.BANNER_AI_CHAT.testUnitId)
    }

    @Test
    fun shouldUseTestAds_trueInDebugOrFlaggedBuilds() {
        assertTrue(AdConfig.shouldUseTestAds(admobTestAdsFlag = true, isDebuggable = false))
        assertTrue(AdConfig.shouldUseTestAds(admobTestAdsFlag = false, isDebuggable = true))
        assertTrue(AdConfig.shouldUseTestAds(admobTestAdsFlag = true, isDebuggable = true))
        assertFalse(AdConfig.shouldUseTestAds(admobTestAdsFlag = false, isDebuggable = false))
    }

    @Test
    fun inlineNativeInsertIndices_respectMinSizeSpacingAndCap() {
        assertEquals(emptyList<Int>(), AdConfig.inlineNativeInsertAfterIndices(0))
        assertEquals(emptyList<Int>(), AdConfig.inlineNativeInsertAfterIndices(7))
        assertEquals(emptyList<Int>(), AdConfig.inlineNativeInsertAfterIndices(8))
        assertEquals(listOf(7), AdConfig.inlineNativeInsertAfterIndices(9))
        assertEquals(listOf(7), AdConfig.inlineNativeInsertAfterIndices(16))
        assertEquals(listOf(7, 15), AdConfig.inlineNativeInsertAfterIndices(17))
        assertEquals(listOf(7, 15, 23), AdConfig.inlineNativeInsertAfterIndices(40))
    }

    @Test
    fun appOpenFrequencyCap_enforcesTwoPer24HoursAndCooldown() {
        val now = 1_700_000_000_000L
        val oneHour = 60L * 60L * 1000L

        assertTrue(AdConfig.canShowAppOpenFromHistory(emptyList(), 0L, now))
        assertFalse(AdConfig.canShowAppOpenFromHistory(listOf(now - 20_000L), now - 20_000L, now))
        assertTrue(AdConfig.canShowAppOpenFromHistory(listOf(now - oneHour), now - oneHour, now))
        assertFalse(
            AdConfig.canShowAppOpenFromHistory(
                listOf(now - 2 * oneHour, now - oneHour),
                now - oneHour,
                now,
            ),
        )
        // Older than 24h expires from rolling window
        val old = now - AdConfig.APP_OPEN_WINDOW_MS - 1_000L
        assertTrue(AdConfig.canShowAppOpenFromHistory(listOf(old, now - oneHour), now - oneHour, now))
        assertEquals(
            listOf(now - oneHour, now),
            AdConfig.recordAppOpenTimestamp(listOf(old, now - oneHour), now),
        )
    }

    @Test
    fun interstitial_isSafelyDisabledByPolicy() {
        val now = 1_700_000_000_000L
        assertFalse(AdConfig.INTERSTITIAL_TRIGGER_ENABLED)
        assertFalse(AdConfig.canShowInterstitialFromHistory(0L, 0L, now))
    }

    @Test
    fun paidEventHelpers_convertMicrosAndFormatDiagnosticsWithoutPii() {
        assertEquals(0.0, AdConfig.microsToCurrencyUnits(0L), 0.0000001)
        assertEquals(0.005, AdConfig.microsToCurrencyUnits(5_000L), 0.0000001)
        assertEquals(1.25, AdConfig.microsToCurrencyUnits(1_250_000L), 0.0000001)

        val formatted = AdConfig.formatPaidEventLog(
            adFormat = "BANNER_BANNER_HOME_BOTTOM",
            adUnitId = AdConfig.TEST_BANNER,
            valueMicros = 12_500L,
            currencyCode = "USD",
            precisionType = "PRECISE",
            adSource = "AdMob Network",
        )
        assertTrue(formatted.contains("format=BANNER_BANNER_HOME_BOTTOM"))
        assertTrue(formatted.contains("valueMicros=12500"))
        assertTrue(formatted.contains("value=0.012500"))
        assertTrue(formatted.contains("currency=USD"))
        assertTrue(formatted.contains("precision=PRECISE"))
        assertTrue(formatted.contains("source=AdMob Network"))
    }
}
