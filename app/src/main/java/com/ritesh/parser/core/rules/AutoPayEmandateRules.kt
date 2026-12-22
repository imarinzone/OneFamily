package com.ritesh.parser.core.rules

import com.ritesh.parser.core.CompiledPatterns
import com.ritesh.parser.core.ParsedTransaction
import com.ritesh.parser.core.TransactionType
import java.math.BigDecimal

/**
 * Parses completed AutoPay / E-Mandate execution alerts (e.g., HDFC Bank Credit Card / Bank
 * AutoPay E-Mandate Success notifications) while strictly ignoring setup, upcoming, pre-debit,
 * cancelled, or failed mandate notices.
 *
 * Example supported format:
 * ```
 * AutoPay (E-mandate) Success!
 * For Rentomojo
 * Txn Amt:INR4579.00
 * Dt:03/12/2026
 * Via:HDFC Bank CC 2112
 * Mandate ID: YTeaxVQ4j4
 * For queries/block+reissue, Call 18002586161/SMS BLOCK CC 2112 to 7308080808
 * ```
 */
object AutoPayEmandateSuccessRule : AdditionalTransactionRule {

    override val ruleId: String = "autopay_emandate_success"

    override val displayName: String = "AutoPay E-Mandate Success Rule"

    override val sample: AdditionalRuleSample = AdditionalRuleSample(
        label = "HDFC AutoPay",
        sender = "AD-HDFCBK-S",
        body = "AutoPay (E-mandate) Success!\nFor Rentomojo\nTxn Amt:INR4579.00\nDt:03/12/2026\nVia:HDFC Bank CC 2112\nMandate ID: YTeaxVQ4j4\nFor queries/block+reissue, Call 18002586161/SMS BLOCK CC 2112 to 7308080808"
    )

    private val NEGATIVE_GUARD_PHRASES = listOf(
        "failed", "declined", "unsuccessful", "could not be processed",
        "pre-debit", "pre debit", "will be debited", "shall be debited",
        "upcoming", "scheduled", "reminder",
        "registered", "registration", "created", "approved",
        "cancelled", "canceled", "revoked", "paused", "modified", "setup"
    )

    private val AUTOPAY_SUCCESS_REGEX = Regex(
        """autopay\s*(?:\([^)]*\))?\s*success(?:ful(?:ly)?)?!""",
        RegexOption.IGNORE_CASE
    )
    private val AUTOPAY_SUCCESS_FALLBACK_REGEX = Regex(
        """\b(?:autopay|e-?mandate)\b.*\bsuccess(?:ful(?:ly)?)?\b""",
        setOf(RegexOption.IGNORE_CASE, RegexOption.DOT_MATCHES_ALL)
    )
    private val TXN_AMT_REGEX = Regex(
        """txn\s*amt\s*[:\-]?\s*(?:Rs\.?|INR\.?|₹)?\s*([0-9,]+(?:\.[0-9]{1,2})?)""",
        RegexOption.IGNORE_CASE
    )
    private val FOR_MERCHANT_LINE_REGEX = Regex(
        """(?:^|\n)\s*for\s+([^\n\r]{2,60})""",
        RegexOption.IGNORE_CASE
    )
    private val VIA_LINE_REGEX = Regex(
        """(?:^|\n)\s*via\s*[:\-]?\s*([^\n\r]{2,80})""",
        RegexOption.IGNORE_CASE
    )
    private val MANDATE_ID_REGEX = Regex(
        """mandate\s*id\s*[:\-]?\s*([A-Za-z0-9_\-]{4,32})""",
        RegexOption.IGNORE_CASE
    )
    private val CARD_OR_ACCOUNT_DIGITS_REGEX = Regex(
        """(?:cc|dc|credit\s*card|debit\s*card|card|a/c|acct|account)\s*(?:no\.?|ending|#)?\s*[xX*•\-]*\s*([0-9]{3,4})\b""",
        RegexOption.IGNORE_CASE
    )

    private val IGNORED_FOR_PREFIXES = listOf(
        "queries", "query", "dispute", "help", "assistance", "support",
        "details", "more info", "any query", "blocking", "block"
    )

    override fun matchesBody(smsBody: String): Boolean {
        val lower = smsBody.lowercase()
        if (NEGATIVE_GUARD_PHRASES.any { lower.contains(it) }) {
            return false
        }
        val hasSuccessHeader = AUTOPAY_SUCCESS_REGEX.containsMatchIn(smsBody) ||
            (AUTOPAY_SUCCESS_FALLBACK_REGEX.containsMatchIn(smsBody) &&
                (TXN_AMT_REGEX.containsMatchIn(smsBody) || CompiledPatterns.AMOUNT_PATTERNS.any { it.containsMatchIn(smsBody) }))
        return hasSuccessHeader
    }

    override fun parse(
        smsBody: String,
        sender: String,
        normalizedSender: String,
        timestamp: Long
    ): ParsedTransaction? {
        if (!matches(smsBody, normalizedSender)) return null

        val amount = extractAmount(smsBody) ?: return null
        if (amount <= BigDecimal.ZERO) return null

        val viaClause = VIA_LINE_REGEX.find(smsBody)?.groupValues?.getOrNull(1)?.trim().orEmpty()
        val bankName = AdditionalTransactionRulesRegistry.resolveBankName(
            text = viaClause.ifBlank { smsBody },
            normalizedSender = normalizedSender
        )
        val isFromCard = detectCardFromViaOrBody(viaClause, smsBody)
        val accountNumber = extractAccountDigits(viaClause)
            ?: extractAccountDigits(smsBody)
        val merchant = extractForMerchant(smsBody)
        val reference = MANDATE_ID_REGEX.find(smsBody)?.groupValues?.getOrNull(1)?.trim()
            ?: CompiledPatterns.REFERENCE_PATTERNS.firstNotNullOfOrNull { it.find(smsBody)?.groupValues?.getOrNull(1)?.trim() }

        val detectedCurrency = CompiledPatterns.extractAmountAndCurrency(smsBody)?.second ?: "INR"

        return ParsedTransaction(
            amount = amount,
            type = if (isFromCard) TransactionType.CREDIT else TransactionType.EXPENSE,
            merchant = merchant,
            reference = reference,
            accountNumber = accountNumber,
            balance = null,
            creditLimit = null,
            smsBody = smsBody,
            sender = sender,
            timestamp = timestamp,
            bankName = bankName,
            isFromCard = isFromCard,
            currency = detectedCurrency
        )
    }

    private fun extractAmount(smsBody: String): BigDecimal? {
        TXN_AMT_REGEX.find(smsBody)?.groupValues?.getOrNull(1)
            ?.replace(",", "")
            ?.trim()
            ?.toBigDecimalOrNull()
            ?.takeIf { it > BigDecimal.ZERO }
            ?.let { return it }

        for (pattern in CompiledPatterns.AMOUNT_PATTERNS) {
            val parsed = pattern.find(smsBody)?.groupValues?.getOrNull(1)
                ?.replace(",", "")
                ?.trim()
                ?.toBigDecimalOrNull()
            if (parsed != null && parsed > BigDecimal.ZERO) {
                return parsed
            }
        }
        return null
    }

    private fun extractForMerchant(smsBody: String): String? {
        for (match in FOR_MERCHANT_LINE_REGEX.findAll(smsBody)) {
            val candidate = match.groupValues[1]
                .substringBefore("Txn Amt", missingDelimiterValue = match.groupValues[1])
                .trim()
                .trim('.', ',', ';', ':', '-', '/')
            val lower = candidate.lowercase()
            if (candidate.length < 2) continue
            if (IGNORED_FOR_PREFIXES.any { lower.startsWith(it) }) continue
            if (lower.contains("call 1800") || lower.contains("sms block")) continue
            return candidate.take(40)
        }
        return null
    }

    private fun detectCardFromViaOrBody(viaClause: String, smsBody: String): Boolean {
        val target = (viaClause.ifBlank { smsBody }).lowercase()
        val hasAccountMarker = target.contains("a/c") || target.contains("acct") || target.contains("account")
        val hasCardMarker = Regex("""\b(?:cc|dc|credit\s*card|debit\s*card|card)\b""").containsMatchIn(target)
        return hasCardMarker && !hasAccountMarker
    }

    private fun extractAccountDigits(text: String): String? {
        if (text.isBlank()) return null
        CARD_OR_ACCOUNT_DIGITS_REGEX.find(text)?.groupValues?.getOrNull(1)?.trim()?.let { digits ->
            if (digits.length in 3..4) return digits
        }
        for (pattern in CompiledPatterns.ACCOUNT_PATTERNS) {
            val digits = pattern.find(text)?.groupValues?.getOrNull(1)?.trim()
            if (digits != null && digits.length in 3..4) return digits
        }
        return null
    }
}
