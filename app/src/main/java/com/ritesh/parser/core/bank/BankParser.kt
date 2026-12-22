package com.ritesh.parser.core.bank

import com.ritesh.parser.core.CompiledPatterns
import com.ritesh.parser.core.ParsedBalanceUpdate
import com.ritesh.parser.core.ParsedTransaction
import com.ritesh.parser.core.TransactionType
import com.ritesh.parser.core.rules.AdditionalTransactionRulesRegistry
import java.math.BigDecimal

/**
 * Base abstract class for all bank parsers following the Cashiro
 * `com.ritesh.parser.core.bank.BankParser` architecture.
 */
abstract class BankParser {

    abstract val bankName: String

    abstract fun canHandle(sender: String): Boolean

    open fun parse(
        smsBody: String,
        sender: String,
        timestamp: Long
    ): ParsedTransaction? {
        if (!isTransactionMessage(smsBody)) {
            return null
        }

        val amount = extractAmount(smsBody) ?: return null
        if (amount <= BigDecimal.ZERO) return null

        val type = extractTransactionType(smsBody) ?: return null
        val accountNumber = extractAccountNumber(smsBody)
        val balance = extractBalance(smsBody)
        val availableLimit = extractAvailableLimit(smsBody)
        val reference = extractReference(smsBody)
        val isCard = detectIsCard(smsBody)
        val rawMerchant = extractMerchant(smsBody, sender)
        val cleanedMerchant = rawMerchant?.let { cleanMerchantName(it) }?.takeIf { it.isNotBlank() }

        val finalType = if (type == TransactionType.EXPENSE && isCard) {
            TransactionType.CREDIT
        } else {
            type
        }

        val detectedCurrency = extractCurrency(smsBody)

        return ParsedTransaction(
            amount = amount,
            type = finalType,
            merchant = cleanedMerchant,
            reference = reference,
            accountNumber = accountNumber,
            balance = balance,
            creditLimit = availableLimit,
            smsBody = smsBody,
            sender = sender,
            timestamp = timestamp,
            bankName = bankName,
            isFromCard = isCard,
            currency = detectedCurrency
        )
    }

    /**
     * Parses daily/enquiry account balance SMS alerts (e.g., HDFC Bank daily available/total/closing
     * balance SMS) without creating a fake transaction.
     */
    open fun parseBalanceUpdate(
        smsBody: String,
        sender: String,
        timestamp: Long
    ): ParsedBalanceUpdate? {
        if (isMandateOrBillReminderOrNonTransaction(smsBody)) {
            return null
        }
        val lower = smsBody.lowercase()
        val hasBalanceIndicator = lower.contains("balance") ||
            Regex("""\b(?:avl\.?\s*bal|avail\.?\s*bal|clear\s*bal|closing\s*bal|total\s*bal|a/c\s*bal|bal\s+in\b|bal\s+for\b|bal\s+of\b|bal:)""").containsMatchIn(lower)
        if (!hasBalanceIndicator) {
            return null
        }
        val balanceWarningPhrases = listOf(
            "minimum balance", "min balance", "min bal", "min. bal",
            "average monthly balance", "average quarterly balance",
            "insufficient balance", "low balance", "maintain balance",
            "maintain a balance", "balance below", "falls below",
            "zero balance account", "open a zero balance"
        )
        if (balanceWarningPhrases.any { lower.contains(it) }) {
            return null
        }
        val balance = extractBalance(smsBody) ?: return null
        if (balance < BigDecimal.ZERO) return null
        val accountNumber = extractAccountNumber(smsBody)
        val availableLimit = extractAvailableLimit(smsBody)
        val isCard = detectIsCard(smsBody) && !lower.contains("a/c") && !lower.contains("account") && !lower.contains("acct")

        return ParsedBalanceUpdate(
            bankName = bankName,
            accountNumber = accountNumber,
            balance = balance,
            creditLimit = availableLimit,
            isFromCard = isCard,
            smsBody = smsBody,
            sender = sender,
            timestamp = timestamp
        )
    }

    protected open fun extractCurrency(message: String): String {
        return CompiledPatterns.extractAmountAndCurrency(message)?.second ?: "INR"
    }

    protected open fun extractAmount(message: String): BigDecimal? {
        CompiledPatterns.extractAmountAndCurrency(message)?.first?.let { return it }
        // Strip balance/limit clauses first so "Avl Bal Rs 50,000" is never picked ahead of the transaction amount
        val withoutBalanceClauses = message.replace(
            Regex(
                """(?:avl\.?\s*bal|available\s+bal|avail\.?\s*(?:bal|limit)|curr(?:ent)?\s+bal|clear\s+bal|updated\s+bal|closing\s+bal|total\s+avl|available\s+(?:credit\s+)?limit)[^.\n\r;]*""",
                RegexOption.IGNORE_CASE
            ),
            " "
        )
        for (candidateText in listOf(withoutBalanceClauses, message)) {
            for (pattern in CompiledPatterns.AMOUNT_PATTERNS) {
                val matches = pattern.findAll(candidateText)
                for (match in matches) {
                    val raw = match.groupValues[1].replace(",", "").trim()
                    val parsed = raw.toBigDecimalOrNull()
                    if (parsed != null && parsed > BigDecimal.ZERO) {
                        return parsed
                    }
                }
            }
        }
        return null
    }

    protected open fun extractTransactionType(message: String): TransactionType? {
        val lowerMessage = message.lowercase()

        val investmentKeywords = listOf(
            "mutual fund", "sip ", "zerodha", "groww", "kuvera", "upstox",
            "nps", "ppf", "folio", "nav ", "units allotted", "indmoney"
        )
        if (investmentKeywords.any { lowerMessage.contains(it) } &&
            (lowerMessage.contains("debited") || lowerMessage.contains("paid") || lowerMessage.contains("invested") || lowerMessage.contains("purchase") || lowerMessage.contains("allotted"))
        ) {
            return TransactionType.INVESTMENT
        }

        val expenseKeywords = listOf(
            "debited", "auto-debited", "auto debited", "spent", "paid", "withdrawn", "sent", "charged",
            "purchase", "deducted", "used at", "used for", "transferred to", "transferred from",
            "dr ", "dr.", "trf to", "txn of", "txn rs", "txn inr", "txn ₹", "transaction of", "payment of"
        )
        val incomeKeywords = listOf(
            "credited", "received", "deposited", "refund", "cashback",
            "salary", "cr ", "cr.", "credit to", "added to", "reversal",
            "reimbursement", "interest credited", "dividend"
        )

        val debitIndex = expenseKeywords
            .map { lowerMessage.indexOf(it) }
            .filter { it >= 0 }
            .minOrNull()

        val creditIndex = incomeKeywords
            .map { lowerMessage.indexOf(it) }
            .filter { it >= 0 }
            .minOrNull()

        // Handle "credited to <payee> and debited from your a/c" or "A/c debited ... <merchant> credited"
        if (debitIndex != null && creditIndex != null) {
            if (lowerMessage.contains("debited from") ||
                lowerMessage.contains("debited by") ||
                lowerMessage.contains("debited for") ||
                lowerMessage.contains("debited with") ||
                lowerMessage.contains("debited towards") ||
                lowerMessage.contains("is debited") ||
                lowerMessage.contains("has been debited") ||
                lowerMessage.contains("a/c debited") ||
                lowerMessage.contains("acct debited") ||
                lowerMessage.contains("sent rs") ||
                lowerMessage.contains("sent inr") ||
                lowerMessage.contains("spent on") ||
                lowerMessage.contains("paid rs") ||
                lowerMessage.contains("paid inr")
            ) {
                return TransactionType.EXPENSE
            }
            if (lowerMessage.contains("credited to your") ||
                lowerMessage.contains("credited to a/c") ||
                lowerMessage.contains("credited with") ||
                lowerMessage.contains("is credited") ||
                lowerMessage.contains("has been credited") ||
                lowerMessage.contains("a/c credited") ||
                lowerMessage.contains("received in") ||
                lowerMessage.contains("payment of") && lowerMessage.contains("received")
            ) {
                return TransactionType.INCOME
            }
            return if (debitIndex <= creditIndex) TransactionType.EXPENSE else TransactionType.INCOME
        }

        if (debitIndex != null) return TransactionType.EXPENSE
        if (creditIndex != null) return TransactionType.INCOME

        return null
    }

    /**
     * Removes trailing security disclaimers, fraud-reporting footers, helpline instructions,
     * OTP warnings, and balance clauses so they can never be mistaken for a merchant/payee name.
     */
    protected fun stripTrailingDisclaimers(message: String): String {
        var result = message
        // Truncate from the start of any trailing security/fraud/helpline disclaimer sentence
        val trailingFooterPattern = Regex(
            """(?:^|[.\n\r!;]|\s+-\s*)\s*(?:not\s+you\b|if\s+not\b|if\s+this\s+was\s+not\b|if\s+you\s+(?:have\s+)?not\b|if\s+unauthori[sz]ed\b|sms\s+block\b|to\s+(?:block|dispute|report|check|know|view|opt|stop|disable|manage|register|avail|prevent|avoid)\b|for\s+(?:dispute|any\s+query|queries|assistance|help|support)\b|call\s+(?:1800|1860|022|080|011|044|\+?91[\s\-]?[0-9]|[0-9]{7,})\b|(?:please\s+)?do\s+not\s+share\b|never\s+share\b|don'?t\s+share\b|forward\s+this\s+sms\b|warm\s+regards\b|thank\s+you\s+for\s+banking\b).*$""",
            setOf(RegexOption.IGNORE_CASE, RegexOption.DOT_MATCHES_ALL)
        )
        result = result.replace(trailingFooterPattern, "")

        // Also strip inline balance/limit clauses up to end of clause/line
        val inlineBalanceClause = Regex(
            """(?:[.\n\r;,]|\s+)\s*(?:avl\.?\s*bal|available\s+bal|avail\.?\s*(?:bal|limit)|curr(?:ent)?\s+bal|clear\s+bal|updated\s+bal|closing\s+bal|total\s+avl)[^.\n\r]*""",
            RegexOption.IGNORE_CASE
        )
        result = result.replace(inlineBalanceClause, "")
        return result.trim()
    }

    protected open fun extractMerchant(message: String, sender: String): String? {
        val sanitized = stripTrailingDisclaimers(message)
        if (sanitized.isBlank()) return null

        val txType = extractTransactionType(message)
        val patterns = buildList {
            // UPI/P2M/123456/MERCHANT or UPI-123456-MERCHANT
            add(
                Regex(
                    """(?:UPI|IMPS|NEFT|RTGS|POS)[/\-:](?:P2[AM][/\-:])?(?:[0-9]{6,16}[/\-:])?([A-Za-z0-9\s&._'\-]{2,35}?)(?:[/\-:]|\s+on\b|\s+ref\b|\.|$|\n)""",
                    RegexOption.IGNORE_CASE
                )
            )
            // trf to <Merchant> Refno
            add(
                Regex(
                    """\btrf\s+to\s+([A-Za-z0-9\s&._'\-@]{2,40}?)(?:\s+ref|\s+on\b|\s+upi\b|\.|$|\n)""",
                    RegexOption.IGNORE_CASE
                )
            )
            // ; <Merchant> credited
            add(
                Regex(
                    """;\s*([A-Za-z0-9\s&._'\-@]{2,40}?)\s+credited""",
                    RegexOption.IGNORE_CASE
                )
            )
            // Spent on Card at MERCHANT
            add(
                Regex(
                    """(?:spent|used|purchase|txn|transaction)\s+(?:on\s+.*?\s+)?at\s+([A-Za-z0-9\s&._'\-]{2,40}?)(?:\s+on\b|\s+for\b|\s+ref\b|\.\s|\.$|$|\n)""",
                    RegexOption.IGNORE_CASE
                )
            )
            // To / at / towards / VPA <Merchant>
            add(
                Regex(
                    """\b(?:to|at|towards|vpa|beneficiary|payee)\s+([A-Za-z0-9*._\-@\s&'/]{2,42}?)(?:\s+by\s+upi\b|\s+on\b|\s+ref\b|\s+upi\b|\s+avl\b|\s+bal\b|\s+via\b|\.\s|\.$|$|\n)""",
                    RegexOption.IGNORE_CASE
                )
            )
            // Credited by / from SENDER — strictly for INCOME/credit messages so "debited from A/c" or "by you" never matches
            if (txType == TransactionType.INCOME) {
                add(
                    Regex(
                        """(?:credited|received|deposited|trf|transfer(?:red)?)\b[^.\n\r]{0,35}?\b(?:from|by)\s+([A-Za-z0-9\s&._@\-]{2,40}?)(?:\s+on\b|\s+ref\b|\s+upi\b|\s+towards\b|\.\s|\.$|$|\n)""",
                        RegexOption.IGNORE_CASE
                    )
                )
            }
        }

        for (pattern in patterns) {
            for (match in pattern.findAll(sanitized)) {
                val candidate = cleanMerchantName(match.groupValues[1])
                if (isValidMerchantName(candidate)) {
                    return candidate
                }
            }
        }
        return null
    }

    protected open fun extractAccountNumber(message: String): String? {
        for (pattern in CompiledPatterns.ACCOUNT_PATTERNS) {
            val match = pattern.find(message)
            if (match != null) {
                val digits = match.groupValues[1].trim()
                if (digits.length in 3..4) {
                    return digits
                }
            }
        }
        return null
    }

    protected open fun extractBalance(message: String): BigDecimal? {
        for (pattern in CompiledPatterns.BALANCE_PATTERNS) {
            val match = pattern.find(message)
            if (match != null) {
                val raw = match.groupValues[1].replace(",", "").trim()
                return raw.toBigDecimalOrNull()
            }
        }
        return null
    }

    protected open fun extractAvailableLimit(message: String): BigDecimal? {
        for (pattern in CompiledPatterns.CREDIT_LIMIT_PATTERNS) {
            val match = pattern.find(message)
            if (match != null) {
                val raw = match.groupValues[1].replace(",", "").trim()
                return raw.toBigDecimalOrNull()
            }
        }
        return null
    }

    protected open fun extractReference(message: String): String? {
        for (pattern in CompiledPatterns.REFERENCE_PATTERNS) {
            val match = pattern.find(message)
            if (match != null) {
                return match.groupValues[1].trim()
            }
        }
        return null
    }

    protected open fun isTransactionMessage(message: String): Boolean {
        if (isMandateOrBillReminderOrNonTransaction(message)) {
            return false
        }

        // Strip non-transactional boilerplates ("ignore if already paid", HDFC "cheques/credits deposited are subject to clearing")
        val cleanedLower = message.lowercase()
            .replace("ignore if already paid", "")
            .replace("ignore if paid", "")
            .replace("if already paid", "")
            .replace(Regex("""(?:cheques?|chqs?|credits?|deposits?)\s+(?:deposited|in\s+a/c)\s+(?:are\s+)?subject\s+to\s+clearing"""), "")

        val transactionIndicators = listOf(
            "debited", "auto-debited", "auto debited", "credited", "spent", "paid", "withdrawn",
            "received", "deposited", "sent",
            "purchase", "refund", "deducted", "transferred", "trf to",
            "charged", "used at", "used for", "cashback",
            "txn of", "txn rs", "txn inr", "txn ₹", "transaction of", "payment of"
        )
        return transactionIndicators.any { cleanedLower.contains(it) }
    }

    companion object {
        private val PURE_OTP_PATTERNS = listOf(
            Regex("""\botp\s+(?:is|for|to)\b"""),
            Regex("""\bis\s+your\s+(?:otp|one\s+time\s+password|verification\s+code)\b"""),
            Regex("""\b(?:one\s+time\s+password|verification\s+code|auth\s+code)\s+(?:is|for)\b"""),
            Regex("""\buse\s+otp\b""")
        )

        /**
         * Strong phrases that always indicate a future/setup/failed/non-completed message,
         * even if debit/credit words appear elsewhere in the SMS.
         */
        private val STRICT_NON_TXN_PHRASES = listOf(
            "pre-debit", "pre debit", "will be debited", "shall be debited",
            "scheduled for debit", "going to be debited", "upcoming debit",
            "upcoming autopay", "upcoming emi", "approve mandate",
            "create mandate", "modify mandate", "revoke mandate",
            "mandate created", "mandate registered", "mandate approved",
            "mandate revoked", "mandate cancelled", "e-mandate registered",
            "si registration", "si created", "autopay setup",
            "autopay registered", "autopay registration", "autopay created",
            "autopay cancelled", "autopay revoked",
            "auto-debit setup", "auto-debit registered", "auto debit setup",
            "recurring payment setup", "recurring mandate",
            "requested money", "collect request", "has requested",
            "bill is generated", "bill generated", "statement is ready",
            "statement is generated", "statement generated",
            "minimum amount due", "min amount due", "min amt due", "min due",
            "minimum due", "total amount due", "total amt due", "total due",
            "bill is due", "bill due", "payment due", "payment is due",
            "amount due", "amt due", "is due on",
            "ensure sufficient balance", "maintain sufficient balance",
            "emi due", "transaction failed", "payment failed", "txn failed",
            "has failed", "was declined", "has been declined", "txn declined",
            "transaction declined", "card declined",
            "could not be processed", "was unsuccessful", "is unsuccessful"
        )

        /**
         * Soft non-transaction phrases that indicate a reminder/setup SMS UNLESS the message
         * explicitly states a completed debit/credit/spend already occurred (e.g. an actual
         * NACH/Mandate debit or a credit card spend with a "check statement for details" footer).
         */
        private val SOFT_NON_TXN_PHRASES = listOf(
            "mandate", "e-mandate", "emandate", "umn:", "umn ",
            "nach ", "e-nach", "enach", "standing instruction",
            "autopay active",
            "statement for", "stmt for", "e-statement", "estatement",
            "due on ", "due date", "due by ", "pay by ", "pay before", "payable by",
            "bill of rs", "bill for rs", "reminder", "kindly pay",
            "please pay", "to avoid late", "late payment",
            "ignore if already paid", "ignore if paid",
            "overdue"
        )

        private val COMPLETED_TXN_OVERRIDE_PHRASES = listOf(
            "has been debited", "is debited", "debited from", "debited by",
            "debited for", "debited with", "debited towards", "a/c debited", "acct debited",
            "auto-debited", "auto debited",
            "has been credited", "is credited", "credited to your", "credited to a/c",
            "credited with", "a/c credited",
            "spent on", "has been spent", "paid rs", "paid inr", "paid ₹",
            "sent rs", "sent inr", "txn rs", "txn inr", "txn ₹",
            "withdrawn from", "payment of rs", "payment of inr",
            "received towards", "received in your", "successfully paid"
        )

        fun hasCompletedTransactionSignal(lowerMessage: String): Boolean {
            return COMPLETED_TXN_OVERRIDE_PHRASES.any { lowerMessage.contains(it) }
        }

        fun diagnoseRejectionReason(message: String): String? {
            val lowerMessage = message.lowercase()
            val otpMatch = PURE_OTP_PATTERNS.firstOrNull { it.containsMatchIn(lowerMessage) }
            if (otpMatch != null) {
                return "Filtered as OTP / verification code"
            }
            val strictMatch = STRICT_NON_TXN_PHRASES.firstOrNull { lowerMessage.contains(it) }
            if (strictMatch != null) {
                return "Filtered as non-transaction / pre-debit / failed alert (matched \"$strictMatch\")"
            }
            if (!hasCompletedTransactionSignal(lowerMessage) &&
                !AdditionalTransactionRulesRegistry.matchesAnyBody(message)
            ) {
                val softMatch = SOFT_NON_TXN_PHRASES.firstOrNull { lowerMessage.contains(it) }
                if (softMatch != null) {
                    return "Filtered as bill reminder / mandate / statement notice (matched \"$softMatch\")"
                }
            }
            return null
        }

        fun isMandateOrBillReminderOrNonTransaction(message: String): Boolean {
            return diagnoseRejectionReason(message) != null
        }
    }

    protected open fun detectIsCard(message: String): Boolean {
        val lower = message.lowercase()
        val cardIndicators = listOf(
            "credit card", "debit card", "bank card ", "card ending", "card xx", "card x",
            "card no", "cc ", "spent on card", "avl limit", "available limit", "curr limit"
        )
        return cardIndicators.any { lower.contains(it) }
    }

    protected open fun cleanMerchantName(merchant: String): String {
        val stripped = stripTrailingDisclaimers(merchant).trim()
        // Preserve masked UPI VPAs like "*ky8k@pty" cleanly as "ky8k@pty"
        val maskedVpaMatch = Regex("""^\*([a-zA-Z0-9._\-]{2,32}@[a-zA-Z0-9._\-]{2,20})$""").matchEntire(stripped)
        if (maskedVpaMatch != null) {
            return maskedVpaMatch.groupValues[1].take(40)
        }

        var cleaned = stripped
            .replace(Regex("""@[a-zA-Z0-9._\-]+"""), "")
            .replace(Regex("""^(?:VPA|UPI|POS|IMPS|NEFT|RTGS|ACH|MMT|BY|TO|AT|FROM)[:/\-\s]+""", RegexOption.IGNORE_CASE), "")
            .replace(
                Regex(
                    """(?:\s+by\s+upi|\s+on|\s+ref|\s+upi|\s+avl|\s+bal|\s+not\s+you|\s+if\s+not|\s+call\s+[0-9]|\s+sms\s+block|\s+to\s+block|\s+to\s+dispute|\s+to\s+report|\s+do\s+not\s+share|\s+never\s+share).*$""",
                    RegexOption.IGNORE_CASE
                ),
                ""
            )
            .replace(Regex("""[^a-zA-Z0-9\s&'\-.]"""), " ")
            .replace(Regex("""\s+"""), " ")
            .trim()
            .trim('.', '-', '\'')
            .trim()

        val lowerCleaned = cleaned.lowercase()
        if (lowerCleaned in setOf(
                "your a c", "your account", "a c", "ac", "account", "acct",
                "you", "your", "me", "self", "bank", "upi", "imps", "neft"
            ) ||
            lowerCleaned.startsWith("a c ") ||
            lowerCleaned.startsWith("ac ") ||
            lowerCleaned.startsWith("acct ") ||
            lowerCleaned.startsWith("your a c") ||
            lowerCleaned.startsWith("your acct") ||
            lowerCleaned.startsWith("your account") ||
            Regex("""\b(?:a\s*c|acct|account|card)\s*(?:no\.?\s*)?[x*]*[0-9]{3,}\b""").containsMatchIn(lowerCleaned)
        ) {
            return ""
        }

        if (cleaned.length > 4 && cleaned == cleaned.uppercase()) {
            cleaned = cleaned.lowercase().split(" ").joinToString(" ") { word ->
                word.replaceFirstChar { it.uppercase() }
            }
        }
        return cleaned.take(40).trim()
    }

    protected fun isValidMerchantName(name: String): Boolean {
        if (name.length < 2) return false
        val lower = name.lowercase().trim()
        val invalidWords = setOf(
            "a/c", "ac", "account", "acct", "bank", "card", "upi",
            "rs", "inr", "bal", "balance", "sms", "block", "call", "you", "your",
            "debited", "credited", "date", "time", "ref", "refno", "info",
            "dispute", "report", "fraud", "customer", "helpline", "otp", "pin"
        )
        if (lower in invalidWords) return false

        // Reject disclaimer/action verb phrases or helpline fragments
        val invalidPrefixes = listOf(
            "block ", "dispute ", "report ", "call ", "sms ", "forward ",
            "click ", "visit ", "check ", "know ", "view ", "opt ", "stop ",
            "avoid ", "prevent ", "share ", "not you", "if not", "you ",
            "your ", "dear ", "helpline", "toll free", "customer care",
            "avl ", "available ", "ending ", "xx"
        )
        if (invalidPrefixes.any { lower.startsWith(it) }) return false

        val invalidSubstrings = listOf(
            "report fraud", "sms block", "block upi", "not done by you",
            "do not share", "never share", "debited from", "credited to",
            "call 1800", "call 1860", "avl bal", "available bal"
        )
        if (invalidSubstrings.any { lower.contains(it) }) return false

        // Reject 7+ consecutive digits (phone/helpline/reference numbers)
        if (Regex("""[0-9]{7,}""").containsMatchIn(lower)) return false
        if (!lower.any { it.isLetter() }) return false
        if (name.all { it.isDigit() || it == 'x' || it == 'X' || it == '*' || it == '.' || it == '-' }) return false
        return true
    }
}
