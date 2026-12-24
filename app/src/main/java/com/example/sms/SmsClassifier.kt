package com.example.sms

import com.example.model.MessageCategory

/**
 * Result of classifying a single SMS message strictly on-device.
 * Never logs, uploads, or mutates original message content.
 */
data class SmsClassification(
    val category: MessageCategory,
    val otpCode: String? = null,
    val isUncertain: Boolean = false,
)

/**
 * Pure-Kotlin, local-only SMS categorization engine.
 *
 * Assigns exactly one primary category from:
 * [MessageCategory.OTPS], [MessageCategory.TRANSACTIONS], [MessageCategory.OFFERS],
 * [MessageCategory.PERSONAL], or [MessageCategory.OTHER].
 *
 * Design principles:
 * - Zero network, analytics, logging, or AI calls.
 * - Never modifies or deletes original SMS text.
 * - Prefers [MessageCategory.OTHER] over guessing when signals are ambiguous.
 * - Does not classify as [MessageCategory.PERSONAL] solely from a numeric sender.
 */
object SmsClassifier {

    // --- Sender helpers ---

    private fun isAlphanumericHeader(address: String): Boolean {
        val trimmed = address.trim()
        if (trimmed.isEmpty() || trimmed.equals("Unknown", ignoreCase = true)) return false
        return trimmed.any { it.isLetter() }
    }

    private fun isShortCode(address: String): Boolean {
        val trimmed = address.trim()
        if (trimmed.startsWith("+")) return false
        val digitsOnly = trimmed.filter { it.isDigit() }
        return digitsOnly.isNotEmpty() &&
            trimmed.all { it.isDigit() || it == '-' || it == ' ' } &&
            digitsOnly.length in 3..8
    }

    private fun isStandardPhoneNumber(address: String): Boolean {
        val trimmed = address.trim()
        if (trimmed.isEmpty() || trimmed.any { it.isLetter() }) return false
        val digitsOnly = trimmed.filter { it.isDigit() }
        if (trimmed.startsWith("+")) {
            return digitsOnly.length in 7..15
        }
        return digitsOnly.length in 9..15
    }

    // --- OTP patterns ---

    private val strongOtpKeywordRegex = Regex(
        pattern = """\b(?:otp|one[- ]?time[- ]?(?:password|passcode|pin|code)|verification\s+code|verify\s+code|login\s+code|sign[- ]?in\s+code|auth(?:entication)?\s+code|security\s+code|2fa|mfa|two[- ]?factor|passcode|reset\s+code|access\s+code|activation\s+code|secret\s+code|confirmation\s+code)\b""",
        option = RegexOption.IGNORE_CASE,
    )

    private val codeIsYourAuthRegex = Regex(
        pattern = """(?<![0-9])([0-9]{4,8})\s+is\s+(?:your|the)\s+(?:[A-Za-z0-9._-]+\s+){0,3}(?:otp|code|pin|passcode|password)\b""",
        option = RegexOption.IGNORE_CASE,
    )

    private val doNotShareAuthRegex = Regex(
        pattern = """\b(?:do\s+not\s+share|don'?t\s+share|never\s+share)\b.{0,35}\b(?:otp|code|pin|passcode|password)\b|\b(?:otp|code|pin|passcode)\b.{0,35}\b(?:do\s+not\s+share|don'?t\s+share|never\s+share)\b""",
        options = setOf(RegexOption.IGNORE_CASE, RegexOption.DOT_MATCHES_ALL),
    )

    private val confirmIdentityRegex = Regex(
        pattern = """\b(?:confirm|verify)\s+(?:your\s+)?(?:identity|login|sign[- ]?in|phone(?:\s+number)?|mobile(?:\s+number)?|account|email)\b""",
        option = RegexOption.IGNORE_CASE,
    )

    private val otpValidityRegex = Regex(
        pattern = """\b(?:valid|expires?)\s+(?:for|in)\s+\d+\s*(?:min|mins|minute|minutes|sec|secs|second|seconds|hr|hrs)\b""",
        option = RegexOption.IGNORE_CASE,
    )

    private val promoCodeOnlyRegex = Regex(
        pattern = """\b(?:promo|coupon|discount|offer|voucher|referral)\s+code\b""",
        option = RegexOption.IGNORE_CASE,
    )

    // Code extraction patterns in strict confidence order
    private val boundOtpCodeRegex = Regex(
        pattern = """(?:otp|one[- ]?time[- ]?(?:password|passcode|pin|code)|verification\s+code|verify\s+code|login\s+code|sign[- ]?in\s+code|security\s+code|auth(?:entication)?\s+code|passcode|reset\s+code|access\s+code|activation\s+code|secret\s+code|confirmation\s+code|2fa\s+code|mfa\s+code)\s*(?:\([^)]{1,30}\))?\s*(?:is|=|:|-|–)\s*([0-9]{4,8})(?![0-9])""",
        option = RegexOption.IGNORE_CASE,
    )

    private val isBoundCodeRegex = Regex(
        pattern = """\bis\s*[:\-–=]?\s*([0-9]{4,8})(?![0-9])""",
        option = RegexOption.IGNORE_CASE,
    )

    private val enterOrUseCodeRegex = Regex(
        pattern = """\b(?:use|enter|input|type)\s+(?:the\s+|this\s+)?(?:otp|code|pin|passcode)?\s*[:\-–=]?\s*([0-9]{4,8})(?![0-9])""",
        option = RegexOption.IGNORE_CASE,
    )

    private val doNotShareAdjacentCodeRegex = Regex(
        pattern = """\b(?:do\s+not\s+share|don'?t\s+share|never\s+share)[^0-9]{0,40}[!:\-=]\s*([0-9]{4,8})(?![0-9])""",
        options = setOf(RegexOption.IGNORE_CASE, RegexOption.DOT_MATCHES_ALL),
    )

    private val otpWordBeforeCodeRegex = Regex(
        pattern = """\b(?:otp|passcode|pin|code)\s*(?:\([^)]{1,30}\))?\s*[:\-–=]?\s+([0-9]{4,8})(?![0-9])""",
        option = RegexOption.IGNORE_CASE,
    )

    private val codeWordAfterCodeRegex = Regex(
        pattern = """(?<![0-9])([0-9]{4,8})\s+(?:is\s+(?:your|the)\b|otp\b|passcode\b|verification\s+code\b)""",
        option = RegexOption.IGNORE_CASE,
    )

    // Distractors masked before OTP extraction
    private val currencyMaskRegex = Regex(
        pattern = """(?:rs\.?|inr|usd|eur|gbp|aed|₹|\$|€|£)\s*[0-9][0-9,]*(?:\.[0-9]{1,2})?|[0-9][0-9,]*(?:\.[0-9]{1,2})?\s*(?:rs\.?|inr|usd|eur|gbp|aed)\b""",
        option = RegexOption.IGNORE_CASE,
    )
    private val maskedAccountMaskRegex = Regex(
        pattern = """(?:card|a/?c|acct|account|wallet)\s*(?:no\.?\s*)?(?:ending(?:\s+(?:in|with))?\s+)?[*xX]*[0-9]{3,8}\b|[xX*]{2,}[0-9]{3,6}\b""",
        option = RegexOption.IGNORE_CASE,
    )
    private val referenceMaskRegex = Regex(
        pattern = """\b(?:ref|txn|utr|order|app|application|ticket|request|case|invoice|bill|id)\s*(?:no\.?|id|#|:)?\s*[0-9]{4,14}\b""",
        option = RegexOption.IGNORE_CASE,
    )
    private val dateMaskRegex = Regex(
        pattern = """\b[0-9]{1,2}[/\-][0-9]{1,2}[/\-][0-9]{2,4}\b|\b[0-9]{4}[/\-][0-9]{1,2}[/\-][0-9]{1,2}\b"""
    )
    private val timeMaskRegex = Regex(
        pattern = """\b[0-9]{1,2}:[0-9]{2}(?::[0-9]{2})?\s*(?:am|pm)?\b""",
        option = RegexOption.IGNORE_CASE,
    )
    private val forIdMaskRegex = Regex(
        pattern = """\bfor\s+(?:id\s+|no\.?\s*|#\s*)?[0-9]{4,14}\b""",
        option = RegexOption.IGNORE_CASE,
    )
    private val phoneLikeMaskRegex = Regex(
        pattern = """\+?[0-9]{9,15}"""
    )
    private val amountLabelMaskRegex = Regex(
        pattern = """\b(?:amount|amt|balance|bal|total|limit|fee|fees|charge|charges|due|emi|price|cost|bill|salary|value|sum)\s*(?:is|of|:|=|-)?\s*[0-9][0-9,]*(?:\.[0-9]{1,2})?\b""",
        option = RegexOption.IGNORE_CASE,
    )

    // --- Transaction patterns ---

    private val amountRegex = Regex(
        pattern = """(?:rs\.?|inr|usd|eur|gbp|aed|₹|\$|€|£)\s*[0-9][0-9,]*(?:\.[0-9]{1,2})?|[0-9][0-9,]*(?:\.[0-9]{1,2})?\s*(?:rs\.?|inr|usd|eur|gbp|aed)\b""",
        option = RegexOption.IGNORE_CASE,
    )

    private val completedTxnVerbRegex = Regex(
        pattern = """\b(?:debited|credited|withdrawn|deposited|transferred|deducted|charged|refunded|reversed|settled|spent|paid|sent|received)\b|\bpayment\s+(?:of\b|received\b|successful\b|failed\b|declined\b|processed\b|completed\b)|\bpurchase\s+of\b|\bbill\s+paid\b|\bauto[- ]?debit(?:ed)?\b|\btxn\s+(?:successful|completed|failed|declined)\b|\btransaction\s+(?:successful|completed|failed|declined)\b""",
        option = RegexOption.IGNORE_CASE,
    )

    private val futureOrConditionalPromoMoneyRegex = Regex(
        pattern = """\b(?:get|earn|win|claim|receive|avail|enjoy|save|unlock)\s+(?:up\s+to\s+|flat\s+|extra\s+)?(?:rs\.?|inr|usd|eur|gbp|aed|₹|\$|€|£)\s*[0-9][0-9,]*(?:\.[0-9]{1,2})?\s*(?:cashback|off|discount|bonus|reward|voucher|loan|credit)?\b""",
        option = RegexOption.IGNORE_CASE,
    )

    private val strongBankRailRegex = Regex(
        pattern = """\b(?:a/?c|acct|account)\s*(?:no\.?\s*)?(?:ending(?:\s+(?:in|with))?\s*[*xX]*[0-9]{2,}|[*xX]{1,}[0-9]{2,}|[0-9]{3,})|\bcard\s*(?:no\.?\s*)?(?:ending(?:\s+(?:in|with))?\s*[*xX]*[0-9]{2,}|[*xX]{1,}[0-9]{2,})|\bupi(?:\s*ref|\s*id|\s*txn)?\b|\bimps\b|\bneft\b|\brtgs\b|\batm\b|\bpos\b|\butr\b|\btxn\s*(?:id|no|ref)\b|\btransaction\s*(?:id|no|ref)\b|\bref(?:erence)?\s*(?:no\.?|id|#)\s*[a-z0-9]{4,}|\bavl\.?\s*bal(?:ance)?\b|\bavailable\s+balance\b|\bbal(?:ance)?\s*[:\-]?\s*(?:rs\.?|inr|usd|₹|\$|\d)|\bemi\s+(?:debited|paid|deducted|received|due)\b|\bsalary\s+credited\b""",
        option = RegexOption.IGNORE_CASE,
    )

    private val billStatementRegex = Regex(
        pattern = """\b(?:bill|invoice|statement|emi)\s+(?:of|for|amount|is\s+generated|is\s+due|due\s+on|generated)\b|\b(?:bill|payment)\s+(?:due|reminder)\b""",
        option = RegexOption.IGNORE_CASE,
    )

    // --- Offer / Promotion patterns ---

    private val strongOfferRegex = Regex(
        pattern = """\b(?:flat\s+)?[0-9]{1,3}\s*%\s*off\b|\bflat\s+(?:rs\.?|inr|₹|\$|usd)\s*[0-9,]+\s*off\b|\bup\s*to\s+[0-9]{1,3}\s*%\s*(?:off|discount|cashback)\b|\bup\s*to\s+(?:rs\.?|inr|₹|\$|usd)\s*[0-9,]+\s*(?:off|discount|cashback|bonus|reward|loan)?\b|\bcoupon\b|\bpromo\s*code\b|\bvoucher\b|\bmega\s+sale\b|\bflash\s+sale\b|\bclearance\s+sale\b|\bbig\s+sale\b|\bfestive\s+sale\b|\bsale\s+(?:is\s+)?live\b|\bsale\s+ends\b|\bbogo\b|\bbuy\s+\d+\s+get\s+\d+\b|\bpre[- ]?approved\b|\bloan\s+offer\b|\binstant\s+(?:personal\s+)?loan\b|\bpersonal\s+loan\b|\bcredit\s+card\s+offer\b|\beligible\s+for\b|\bapply\s+now\b|\bclaim\s+(?:now|your|free)\b|\bshop\s+now\b|\border\s+now\b|\bbook\s+now\b|\bbuy\s+now\b|\bupgrade\s+(?:now|to)\b|\blimited\s+(?:time|period)\b|\bexclusive\s+offer\b|\bspecial\s+offer\b|\bavail\s+(?:now|offer|discount|up\s+to)\b|\bfree\s+delivery\b|\bfree\s+shipping\b|\bfree\s+gift\b|\bdeal\s+of\s+the\s+day\b|\bhurry\b|\bt\s*&\s*c\s*apply\b|\breply\s+stop\b|\bunsubscribe\b|\bopt[- ]?out\b|\bon\s+your\s+next\s+(?:order|purchase|ride|booking|bill)\b|\buse\s+code\b""",
        option = RegexOption.IGNORE_CASE,
    )

    private val generalOfferRegex = Regex(
        pattern = """\b(?:offer|offers|discount|discounts|cashback|sale|deal|deals|reward\s+points|win\s+(?:up\s+to|cash|prizes|rewards)|save\s+(?:rs\.?|inr|₹|\$|[0-9]+%)|extra\s+[0-9]+%\s*off)\b""",
        option = RegexOption.IGNORE_CASE,
    )

    private val completedReceiptAnchorRegex = Regex(
        pattern = """\b(?:is|has\s+been|was)\s+(?:debited|credited|withdrawn|deposited|transferred|deducted|charged|refunded|reversed|settled|paid|processed|received|sent)\b|\byou\s+(?:paid|sent|spent|received|withdrew|transferred|deposited)\b|\b(?:debited|credited|withdrawn|deducted|refunded)\s+(?:from|to|by|with|in)\b|\b(?:paid|sent|spent)\s+(?:rs\.?|inr|usd|eur|gbp|aed|₹|\$|€|£)\s*[0-9]|\breceived\s+(?:rs\.?|inr|usd|eur|gbp|aed|₹|\$|€|£)\s*[0-9]|\bpayment\s+of\s+(?:rs\.?|inr|usd|eur|gbp|aed|₹|\$|€|£)\s*[0-9].{0,30}\b(?:received|successful|completed|done|processed)\b|\bbill\s+paid\b|\btransaction\s+receipt\b|\bsalary\s+credited\b|\b(?:rs\.?|inr|usd|eur|gbp|aed|₹|\$|€|£)\s*[0-9][0-9,]*(?:\.[0-9]{1,2})?\s+(?:has\s+been\s+|is\s+|was\s+)?(?:debited|credited|withdrawn|deposited|transferred|deducted|charged|refunded|paid|received|sent|spent)\b""",
        options = setOf(RegexOption.IGNORE_CASE, RegexOption.DOT_MATCHES_ALL),
    )

    // --- Automated / service boilerplate (prevents forcing into PERSONAL) ---

    private val automatedBoilerplateRegex = Regex(
        pattern = """\b(?:do\s+not\s+reply|no[- ]?reply|auto[- ]?generated|reference\s*(?:no\.?|id|#)|ticket\s*#|request\s*#|case\s*#|complaint\s*#|scheduled\s+maintenance|maintenance\s+(?:window|tonight|activity)|downtime|has\s+been\s+(?:registered|submitted|updated|resolved|logged|approved|dispatched|shipped|cancelled)|out\s+for\s+delivery|tracking\s+(?:id|no|link)|shipment|parcel|customer\s+care|helpline|support\s+portal|terms\s+(?:and\s+conditions\s+)?apply|unsubscribe|reply\s+stop|alert:|notice:|reminder:)\b|https?://|\bbit\.ly/|\btinyurl\.com/""",
        option = RegexOption.IGNORE_CASE,
    )

    // --- Personal conversational cues ---

    private val personalCueRegex = Regex(
        pattern = """\b(?:hi|hey|hello|heya|yo|gm|gn|good\s+(?:morning|afternoon|evening|night)|mom|dad|mama|papa|bro|sis|brother|sister|babe|honey|love\s+you|miss\s+you|thanks|thank\s+you|thx|ty|sorry|please|pls|plz|ok|okay|okey|yup|yep|yeah|yes|nope|nah|sure|cool|great|awesome|sounds\s+good|call\s+me|text\s+me|ping\s+me|reach(?:ed)?|on\s+my\s+way|omw|running\s+late|see\s+you|ttyl|where\s+are\s+you|how\s+are\s+you|what\s+time|are\s+you|can\s+you|could\s+you|did\s+you|will\s+you|let\s+me\s+know|lmk|got\s+it|meet\s+me|pick\s+up|home|lunch|dinner|breakfast|coffee|tonight|tomorrow|weekend|happy\s+birthday|congrats|congratulations|safe\s+travels|take\s+care)\b""",
        option = RegexOption.IGNORE_CASE,
    )

    private val firstSecondPersonRegex = Regex(
        pattern = """\b(?:i'm|i\s+am|i'll|i\s+will|i've|we're|we\s+are|you're|you\s+are|my|me|mine|you|your)\b""",
        option = RegexOption.IGNORE_CASE,
    )

    fun classify(address: String, body: String, isOutgoing: Boolean = false): SmsClassification {
        val text = body.trim()
        if (text.isEmpty()) {
            return if (isOutgoing && isStandardPhoneNumber(address)) {
                SmsClassification(MessageCategory.PERSONAL)
            } else {
                SmsClassification(MessageCategory.OTHER, isUncertain = true)
            }
        }

        val isHeader = isAlphanumericHeader(address)
        val isShort = isShortCode(address)
        val isPhone = isStandardPhoneNumber(address)

        // 1. Evaluate OTP intent strictly
        val hasStrongOtp = strongOtpKeywordRegex.containsMatchIn(text)
        val hasCodeIsYourAuth = codeIsYourAuthRegex.containsMatchIn(text)
        val hasDoNotShareAuth = doNotShareAuthRegex.containsMatchIn(text)
        val hasConfirmIdentity = confirmIdentityRegex.containsMatchIn(text)
        val hasOtpValidity = otpValidityRegex.containsMatchIn(text)
        val isPromoCodeOnly = promoCodeOnlyRegex.containsMatchIn(text) && !hasStrongOtp && !hasDoNotShareAuth
        val extractedOtp = extractOtpCode(text)

        val isOtpMessage = !isPromoCodeOnly && (
            hasStrongOtp ||
                hasCodeIsYourAuth ||
                hasDoNotShareAuth ||
                (hasConfirmIdentity && extractedOtp != null) ||
                (hasOtpValidity && extractedOtp != null && Regex("""\bcode\b""", RegexOption.IGNORE_CASE).containsMatchIn(text))
            )

        // Guard: completed bank alert referencing "card ending 1234" without auth wording is NOT an OTP.
        val hasCompletedReceipt = completedReceiptAnchorRegex.containsMatchIn(text) &&
            !isConditionalPromoOnly(text)

        if (isOtpMessage && !(hasCompletedReceipt && !hasStrongOtp && !hasDoNotShareAuth && !hasCodeIsYourAuth)) {
            return SmsClassification(
                category = MessageCategory.OTPS,
                otpCode = extractedOtp,
                isUncertain = false,
            )
        }

        // 2. Evaluate Transactions vs Offers
        val hasAmount = amountRegex.containsMatchIn(text)
        val hasCompletedTxnVerb = completedTxnVerbRegex.containsMatchIn(text)
        val hasBankRail = strongBankRailRegex.containsMatchIn(text)
        val hasBillStatement = billStatementRegex.containsMatchIn(text)
        val hasStrongOffer = strongOfferRegex.containsMatchIn(text)
        val hasGeneralOffer = generalOfferRegex.containsMatchIn(text)
        val hasFuturePromoMoney = futureOrConditionalPromoMoneyRegex.containsMatchIn(text)

        // Real completed receipt wins over secondary cashback/offer text.
        // Example: "Paid Rs 499 to Store via UPI. Earned Rs 25 cashback." -> TRANSACTIONS
        if (hasCompletedReceipt && (hasAmount || hasBankRail)) {
            return SmsClassification(MessageCategory.TRANSACTIONS)
        }

        // Strong promotional/loan/marketing signals without a completed receipt -> OFFERS
        // Example: "Pre-approved loan of Rs 5,00,000 for your account! Apply now." -> OFFERS
        if (hasStrongOffer || (hasFuturePromoMoney && !hasBankRail)) {
            return SmsClassification(MessageCategory.OFFERS)
        }

        // Transaction: clear completed bank/payment verb with amount or rail, OR bill statement with amount.
        val isTransactionCandidate =
            (hasCompletedTxnVerb && hasBankRail && (hasAmount || !hasGeneralOffer)) ||
                (hasCompletedTxnVerb && hasAmount && !hasGeneralOffer && (isHeader || isShort || hasBankRail)) ||
                (hasBillStatement && hasAmount && !hasGeneralOffer)

        if (isTransactionCandidate) {
            return SmsClassification(MessageCategory.TRANSACTIONS)
        }

        // General offer keywords without completed transaction evidence (mostly service/header senders or clear promo wording)
        if (hasGeneralOffer && !hasBankRail && (isHeader || isShort || isPromoCodeOnly || hasAmount)) {
            return SmsClassification(MessageCategory.OFFERS)
        }

        // 3. Evaluate Personal (only when message purpose looks conversational — NEVER from sender alone)
        val hasBoilerplate = automatedBoilerplateRegex.containsMatchIn(text)
        val hasPersonalCue = personalCueRegex.containsMatchIn(text)
        val hasFirstSecondPerson = firstSecondPersonRegex.containsMatchIn(text)

        if (!isHeader && !isShort && !hasBoilerplate && !hasBankRail && !hasStrongOffer && !hasGeneralOffer) {
            val isHumanQuestion = text.contains("?") && !Regex("""\b(?:click|apply|visit|call\s+1800|toll\s*free)\b""", RegexOption.IGNORE_CASE).containsMatchIn(text)
            if (isOutgoing && (isPhone || address.equals("Unknown", ignoreCase = true))) {
                return SmsClassification(MessageCategory.PERSONAL)
            }
            if (hasPersonalCue) {
                return SmsClassification(MessageCategory.PERSONAL)
            }
            if (isPhone && hasFirstSecondPerson && (isHumanQuestion || text.length in 6..180)) {
                return SmsClassification(MessageCategory.PERSONAL)
            }
        }

        // 4. Ambiguous / unclear / service notices -> Other / Uncategorized
        return SmsClassification(
            category = MessageCategory.OTHER,
            otpCode = null,
            isUncertain = true,
        )
    }

    /**
     * Extracts a clearly detected 4–8 digit numeric OTP code from [body].
     * Returns null if no code is clearly bound to verification/OTP context.
     * Never grabs currency amounts, dates, times, masked card endings, or reference IDs.
     */
    fun extractOtpCode(body: String): String? {
        if (body.isBlank()) return null
        val masked = maskNonOtpNumbers(body)

        // 1. "<otp/verification keyword> ... is/: 123456"
        boundOtpCodeRegex.find(masked)?.groupValues?.getOrNull(1)?.let { return it }

        // 2. "123456 is your <app> code"
        codeIsYourAuthRegex.find(masked)?.groupValues?.getOrNull(1)?.let { return it }

        // 3. "123456 OTP/passcode"
        codeWordAfterCodeRegex.find(masked)?.groupValues?.getOrNull(1)?.let { return it }

        val hasAuthContext = strongOtpKeywordRegex.containsMatchIn(body) ||
            doNotShareAuthRegex.containsMatchIn(body)

        if (!hasAuthContext) return null

        // 4. "DO NOT SHARE OTP WITH ANYONE!123456"
        doNotShareAdjacentCodeRegex.find(masked)?.groupValues?.getOrNull(1)?.let { return it }

        // 5. "Your OTP (...) for ... is 123456"
        isBoundCodeRegex.find(masked)?.groupValues?.getOrNull(1)?.let { return it }

        // 6. "Use/Enter 123456"
        enterOrUseCodeRegex.find(masked)?.groupValues?.getOrNull(1)?.let { return it }

        // 7. "OTP 123456" (strictly not "for 123456", already masked)
        otpWordBeforeCodeRegex.find(masked)?.groupValues?.getOrNull(1)?.let { candidate ->
            if (!looksLikeYear(candidate)) return candidate
        }

        return null
    }

    private fun isConditionalPromoOnly(text: String): Boolean {
        val hasFuturePromo = futureOrConditionalPromoMoneyRegex.containsMatchIn(text)
        val hasStrictBankDebitCredit = Regex(
            pattern = """\b(?:debited|credited|withdrawn|deducted|transferred|deposited|refunded|charged)\b""",
            option = RegexOption.IGNORE_CASE,
        ).containsMatchIn(text)
        return hasFuturePromo && !hasStrictBankDebitCredit
    }

    private fun maskNonOtpNumbers(text: String): String {
        val chars = text.toCharArray()
        fun maskMatch(match: MatchResult) {
            for (i in match.range) {
                chars[i] = ' '
            }
        }
        currencyMaskRegex.findAll(text).forEach(::maskMatch)
        amountLabelMaskRegex.findAll(text).forEach(::maskMatch)
        maskedAccountMaskRegex.findAll(text).forEach(::maskMatch)
        referenceMaskRegex.findAll(text).forEach(::maskMatch)
        dateMaskRegex.findAll(text).forEach(::maskMatch)
        timeMaskRegex.findAll(text).forEach(::maskMatch)
        forIdMaskRegex.findAll(text).forEach(::maskMatch)
        phoneLikeMaskRegex.findAll(text).forEach(::maskMatch)
        return String(chars)
    }

    private fun looksLikeYear(digits: String): Boolean {
        if (digits.length != 4) return false
        val value = digits.toIntOrNull() ?: return false
        return value in 1990..2035
    }
}
