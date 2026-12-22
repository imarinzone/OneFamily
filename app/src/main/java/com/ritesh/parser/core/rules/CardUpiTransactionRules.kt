package com.ritesh.parser.core.rules

import com.ritesh.parser.core.CompiledPatterns
import com.ritesh.parser.core.ParsedTransaction
import com.ritesh.parser.core.TransactionType
import java.math.BigDecimal

/**
 * Parses RuPay Credit Card / Bank Card UPI transaction alerts that begin with `Txn Rs.<amount>`
 * followed by `On <Bank> Card <XXXX>`, `At <Merchant/Masked VPA>`, and `by UPI <Ref>`.
 *
 * Example supported format:
 * ```
 * Txn Rs.300.00
 * On HDFC Bank Card 5589
 * At *ky8k@pty
 * by UPI 042364139744
 * On 06-12
 * Not You?
 * Call 18002586161/SMS BLOCK CC 5589 to 7308080808
 * ```
 */
object CardUpiTxnRule : AdditionalTransactionRule {

    override val ruleId: String = "card_upi_txn"

    override val displayName: String = "Card UPI Transaction Rule"

    override val sample: AdditionalRuleSample = AdditionalRuleSample(
        label = "HDFC Card UPI",
        sender = "AD-HDFCBK-S",
        body = "Txn Rs.300.00\nOn HDFC Bank Card 5589\nAt *ky8k@pty \nby UPI 042364139744\nOn 06-12\nNot You?\nCall 18002586161/SMS BLOCK CC 5589 to 7308080808"
    )

    private val TXN_AMOUNT_REGEX = Regex(
        """\btxn\s+(?:Rs\.?|INR\.?|₹)\s*([0-9,]+(?:\.[0-9]{1,2})?)""",
        RegexOption.IGNORE_CASE
    )
    private val ON_CARD_REGEX = Regex(
        """\bon\s+([A-Za-z\s]{2,30}?)\s*(?:bank\s+)?(?:credit\s+|debit\s+)?card\s*(?:no\.?|ending)?\s*[xX*•\-]*\s*([0-9]{3,4})\b""",
        RegexOption.IGNORE_CASE
    )
    private val AT_MERCHANT_REGEX = Regex(
        """(?:^|\n|\s)at\s+([A-Za-z0-9*._\-@\s&'/]{2,45}?)(?=\s*\n|\s+by\s+upi\b|\s+on\b|\s+not\s+you\b|$)""",
        RegexOption.IGNORE_CASE
    )
    private val BY_UPI_REF_REGEX = Regex(
        """\b(?:by|via)\s+upi[\s:/\-]+([0-9]{6,18})\b""",
        RegexOption.IGNORE_CASE
    )

    override fun matchesBody(smsBody: String): Boolean {
        return TXN_AMOUNT_REGEX.containsMatchIn(smsBody) &&
            ON_CARD_REGEX.containsMatchIn(smsBody) &&
            BY_UPI_REF_REGEX.containsMatchIn(smsBody)
    }

    override fun parse(
        smsBody: String,
        sender: String,
        normalizedSender: String,
        timestamp: Long
    ): ParsedTransaction? {
        if (!matches(smsBody, normalizedSender)) return null

        val amount = TXN_AMOUNT_REGEX.find(smsBody)?.groupValues?.getOrNull(1)
            ?.replace(",", "")
            ?.trim()
            ?.toBigDecimalOrNull()
            ?.takeIf { it > BigDecimal.ZERO }
            ?: return null

        val cardMatch = ON_CARD_REGEX.find(smsBody)
        val accountNumber = cardMatch?.groupValues?.getOrNull(2)?.trim()?.takeIf { it.length in 3..4 }
        val bankHint = cardMatch?.groupValues?.getOrNull(1)?.trim().orEmpty()
        val bankName = AdditionalTransactionRulesRegistry.resolveBankName(
            text = "$bankHint $smsBody",
            normalizedSender = normalizedSender
        )

        val rawMerchant = AT_MERCHANT_REGEX.find(smsBody)?.groupValues?.getOrNull(1)?.trim().orEmpty()
        val cleanedMerchant = cleanMerchantOrVpa(rawMerchant)

        val reference = BY_UPI_REF_REGEX.find(smsBody)?.groupValues?.getOrNull(1)?.trim()
            ?: CompiledPatterns.REFERENCE_PATTERNS.firstNotNullOfOrNull { it.find(smsBody)?.groupValues?.getOrNull(1)?.trim() }

        val detectedCurrency = CompiledPatterns.extractAmountAndCurrency(smsBody)?.second ?: "INR"

        return ParsedTransaction(
            amount = amount,
            type = TransactionType.CREDIT,
            merchant = cleanedMerchant,
            reference = reference,
            accountNumber = accountNumber,
            balance = null,
            creditLimit = null,
            smsBody = smsBody,
            sender = sender,
            timestamp = timestamp,
            bankName = bankName,
            isFromCard = true,
            currency = detectedCurrency
        )
    }

    private fun cleanMerchantOrVpa(raw: String): String? {
        val trimmed = raw.trim().trim('.', '-', ',', ';')
        if (trimmed.length < 2) return null
        val maskedVpa = Regex("""^\*([A-Za-z0-9._\-]{2,32}@[A-Za-z0-9._\-]{2,20})$""").matchEntire(trimmed)
        if (maskedVpa != null) {
            return maskedVpa.groupValues[1].take(40)
        }
        return trimmed.take(40)
    }
}
