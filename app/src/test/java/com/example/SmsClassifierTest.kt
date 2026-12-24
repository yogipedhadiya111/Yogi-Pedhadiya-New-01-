package com.example

import com.example.model.MessageCategory
import com.example.sms.SmsClassifier
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Isolated synthetic unit tests for on-device [SmsClassifier].
 * Contains ONLY synthetic QA examples — never bundled in the release app.
 */
class SmsClassifierTest {

    // --- OTP tests ---

    @Test
    fun otp_standardFormat_extractsCode() {
        val result = SmsClassifier.classify(
            address = "AX-DEMOAUTH",
            body = "Your OTP is 482910 for logging into your account. Valid for 5 minutes."
        )
        assertEquals(MessageCategory.OTPS, result.category)
        assertEquals("482910", result.otpCode)
    }

    @Test
    fun otp_codeBeforeIsYourAppCode_extractsCode() {
        val result = SmsClassifier.classify(
            address = "55501234",
            body = "123456 is your ExampleApp code. Do not share it with anyone."
        )
        assertEquals(MessageCategory.OTPS, result.category)
        assertEquals("123456", result.otpCode)
    }

    @Test
    fun otp_punctuationDirectlyBeforeCode_extractsCode() {
        val result = SmsClassifier.classify(
            address = "JM-DEMOBK-S",
            body = "DO NOT SHARE OTP WITH ANYONE!739204"
        )
        assertEquals(MessageCategory.OTPS, result.category)
        assertEquals("739204", result.otpCode)
    }

    @Test
    fun otp_ignoresApplicationIdAfterFor_extractsActualOtp() {
        val result = SmsClassifier.classify(
            address = "JD-DEMO-S",
            body = "Your OTP (One Time Password) for 568461 is 904312. Do not share."
        )
        assertEquals(MessageCategory.OTPS, result.category)
        assertEquals("904312", result.otpCode)
    }

    @Test
    fun otp_withoutExtractableCode_returnsNullOtp() {
        val noCode = SmsClassifier.classify(
            address = "JD-DEMO-S",
            body = "Your verification code has been sent to your registered email address."
        )
        assertEquals(MessageCategory.OTPS, noCode.category)
        assertNull(noCode.otpCode)

        val idOnly = SmsClassifier.classify(
            address = "JD-DEMO-S",
            body = "Your OTP (One Time Password) for 568461 could not be displayed."
        )
        assertEquals(MessageCategory.OTPS, idOnly.category)
        assertNull(idOnly.otpCode)
    }

    @Test
    fun otp_ignoresRefAndCurrencyDistractors() {
        val result = SmsClassifier.classify(
            address = "VK-DEMO-S",
            body = "Ref: 998877. Approve payment of Rs. 2500.00 using 2FA login code: 654321."
        )
        assertEquals(MessageCategory.OTPS, result.category)
        assertEquals("654321", result.otpCode)
    }

    @Test
    fun otp_ignoresAmountAfterIsWhenNoOtpPresent() {
        val result = SmsClassifier.classify(
            address = "VK-DEMO-S",
            body = "Your transaction amount is 2500. Enter OTP to complete verification."
        )
        assertEquals(MessageCategory.OTPS, result.category)
        assertNull(result.otpCode)
    }

    // --- Transactions tests ---

    @Test
    fun transaction_cardDebitWithLastFour_notClassifiedAsOtp() {
        val result = SmsClassifier.classify(
            address = "AD-DEMOBK",
            body = "Rs. 1,250.00 has been debited from A/c XX4321 on 22-Dec at DemoMart. Avl Bal: Rs. 14,500.00."
        )
        assertEquals(MessageCategory.TRANSACTIONS, result.category)
        assertNull(result.otpCode)
    }

    @Test
    fun transaction_upiReceived_isTransactions() {
        val result = SmsClassifier.classify(
            address = "AX-DEMOUP",
            body = "Payment received! Rs 800 credited to your account via UPI Ref 435678901234."
        )
        assertEquals(MessageCategory.TRANSACTIONS, result.category)
    }

    @Test
    fun transaction_atmWithdrawal_isTransactions() {
        val result = SmsClassifier.classify(
            address = "VM-DEMOBK",
            body = "Rs 3,000 withdrawn at ATM using card ending 1122. Txn ID TXN998877."
        )
        assertEquals(MessageCategory.TRANSACTIONS, result.category)
    }

    @Test
    fun transaction_refundProcessed_isTransactions() {
        val result = SmsClassifier.classify(
            address = "BZ-DEMOSH",
            body = "Refund of Rs 649.00 for Order 882211 has been credited to your card ending 3344."
        )
        assertEquals(MessageCategory.TRANSACTIONS, result.category)
    }

    @Test
    fun transaction_billDueStatementWithAmount_isTransactions() {
        val result = SmsClassifier.classify(
            address = "JD-DEMOEL",
            body = "Your electricity bill of Rs 1,450.00 is generated and due on 28-Dec."
        )
        assertEquals(MessageCategory.TRANSACTIONS, result.category)
    }

    @Test
    fun transaction_mixedReceiptWithCashback_staysTransactions() {
        val result = SmsClassifier.classify(
            address = "AX-DEMOPAY",
            body = "Paid Rs 499 to DemoStore via UPI. You earned Rs 25 cashback on this payment."
        )
        assertEquals(MessageCategory.TRANSACTIONS, result.category)
    }

    // --- Offers tests ---

    @Test
    fun offer_promoCodeAndDiscount_notOtpOrTransaction() {
        val result = SmsClassifier.classify(
            address = "VM-DEMOSH",
            body = "Mega Sale! Flat 50% off on your next order. Use promo code SAVE50. Shop now!"
        )
        assertEquals(MessageCategory.OFFERS, result.category)
        assertNull(result.otpCode)
    }

    @Test
    fun offer_preApprovedLoanMentioningAccount_isOffersNotTransactions() {
        val result = SmsClassifier.classify(
            address = "VK-DEMOLN",
            body = "Congratulations! You are eligible for a pre-approved loan of Rs 5,00,000 for your account. Apply now! T&C apply."
        )
        assertEquals(MessageCategory.OFFERS, result.category)
    }

    @Test
    fun offer_cashbackCampaign_isOffers() {
        val result = SmsClassifier.classify(
            address = "BZ-DEMOPR",
            body = "Get up to Rs 100 cashback on your next order! Coupon DEMO100. Limited period offer."
        )
        assertEquals(MessageCategory.OFFERS, result.category)
    }

    @Test
    fun offer_billCashbackPromoWithoutReceipt_isOffers() {
        val result = SmsClassifier.classify(
            address = "AX-DEMOPR",
            body = "Pay your bill and get 10% cashback! Use code BILL10. T&C apply."
        )
        assertEquals(MessageCategory.OFFERS, result.category)
    }

    // --- Personal tests ---

    @Test
    fun personal_casualConversationFromPhone_isPersonal() {
        val result = SmsClassifier.classify(
            address = "+15550001111",
            body = "Hey, are we still meeting for lunch at 1?"
        )
        assertEquals(MessageCategory.PERSONAL, result.category)
    }

    @Test
    fun personal_outgoingReply_isPersonal() {
        val result = SmsClassifier.classify(
            address = "+15550002222",
            body = "On my way, see you in 10 mins.",
            isOutgoing = true
        )
        assertEquals(MessageCategory.PERSONAL, result.category)
    }

    @Test
    fun personal_casualMentionOfBill_staysPersonal() {
        val result = SmsClassifier.classify(
            address = "+15550003333",
            body = "Hey can you split the dinner bill tonight?"
        )
        assertEquals(MessageCategory.PERSONAL, result.category)
    }

    @Test
    fun personal_phoneNumberAloneDoesNotForcePersonal() {
        val ticket = SmsClassifier.classify(
            address = "+15550004444",
            body = "Your support ticket #4821 has been registered. Do not reply."
        )
        assertEquals(MessageCategory.OTHER, ticket.category)
    }

    @Test
    fun personal_bulkHeaderThankYou_notPersonal() {
        val result = SmsClassifier.classify(
            address = "JD-DEMOSV",
            body = "Thank you for contacting DemoCorp."
        )
        assertEquals(MessageCategory.OTHER, result.category)
    }

    // --- Other / Uncategorized tests ---

    @Test
    fun other_ambiguousServiceNotice_isOther() {
        val maintenance = SmsClassifier.classify(
            address = "AD-DEMOSV",
            body = "Scheduled maintenance window tonight from 2:00 AM to 4:00 AM."
        )
        assertEquals(MessageCategory.OTHER, maintenance.category)
        assertTrue(maintenance.isUncertain)
    }

    @Test
    fun other_blankOrSingleTokenFromShortCode_isOther() {
        val blank = SmsClassifier.classify(address = "56767", body = "   ")
        assertEquals(MessageCategory.OTHER, blank.category)

        val token = SmsClassifier.classify(address = "56767", body = "REF-8849")
        assertEquals(MessageCategory.OTHER, token.category)
    }

    @Test
    fun classifier_neverReturnsAllCategory() {
        val samples = listOf(
            "AX-DEMO" to "Your OTP is 112233",
            "AX-DEMO" to "Debited Rs 500 from A/c XX9900",
            "AX-DEMO" to "Flat 40% off! Sale ends tonight.",
            "+15550001111" to "Hi mom, reached home safely!",
            "AD-INFO" to "System notice: portal updated.",
        )
        samples.forEach { (addr, body) ->
            assertNotEquals(MessageCategory.ALL, SmsClassifier.classify(addr, body).category)
        }
    }
}
