package com.example

import com.example.analytics.MetaAnalytics
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class MetaAnalyticsTest {

    @Test
    fun isValidClientToken_rejectsBlankAndPlaceholders() {
        assertFalse(MetaAnalytics.isValidClientToken(null))
        assertFalse(MetaAnalytics.isValidClientToken(""))
        assertFalse(MetaAnalytics.isValidClientToken("   "))
        assertFalse(MetaAnalytics.isValidClientToken("YOUR_META_CLIENT_TOKEN"))
        assertFalse(MetaAnalytics.isValidClientToken("your_meta_client_token"))
        assertFalse(MetaAnalytics.isValidClientToken("REPLACE_WITH_TOKEN"))
        assertFalse(MetaAnalytics.isValidClientToken("short"))
        assertTrue(MetaAnalytics.isValidClientToken("0123456789abcdef0123456789abcdef"))
    }

    @Test
    fun shouldLogPaidEvent_requiresTokenConsentRealAdAndValidValue() {
        assertTrue(
            MetaAnalytics.shouldLogPaidEvent(
                configured = true,
                consentGranted = true,
                isTestAd = false,
                valueMicros = 12_500L,
                currencyCode = "USD",
            ),
        )
        assertFalse(
            MetaAnalytics.shouldLogPaidEvent(
                configured = false,
                consentGranted = true,
                isTestAd = false,
                valueMicros = 12_500L,
                currencyCode = "USD",
            ),
        )
        assertFalse(
            MetaAnalytics.shouldLogPaidEvent(
                configured = true,
                consentGranted = false,
                isTestAd = false,
                valueMicros = 12_500L,
                currencyCode = "USD",
            ),
        )
        assertFalse(
            MetaAnalytics.shouldLogPaidEvent(
                configured = true,
                consentGranted = true,
                isTestAd = true,
                valueMicros = 12_500L,
                currencyCode = "USD",
            ),
        )
        assertFalse(
            MetaAnalytics.shouldLogPaidEvent(
                configured = true,
                consentGranted = true,
                isTestAd = false,
                valueMicros = -1L,
                currencyCode = "USD",
            ),
        )
        assertFalse(
            MetaAnalytics.shouldLogPaidEvent(
                configured = true,
                consentGranted = true,
                isTestAd = false,
                valueMicros = 10_000L,
                currencyCode = "",
            ),
        )
    }
}
