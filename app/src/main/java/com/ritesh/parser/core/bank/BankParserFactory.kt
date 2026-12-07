package com.ritesh.parser.core.bank

import com.ritesh.parser.core.CompiledPatterns
import com.ritesh.parser.core.ParsedBalanceUpdate
import com.ritesh.parser.core.ParsedTransaction
import com.ritesh.parser.core.TransactionType
import com.ritesh.parser.core.rules.AdditionalTransactionRulesRegistry

data class BankParserDiagnostic(
    val normalizedSender: String,
    val matchedParserName: String?,
    val usedGenericFallback: Boolean,
    val parsedTransaction: ParsedTransaction?,
    val parsedBalanceUpdate: ParsedBalanceUpdate?,
    val failureReason: String?
)

/**
 * Factory and router for Cashiro's `com.ritesh.parser.core.bank` parser suite.
 * Routes SMS sender IDs (including DLT headers like `AD-HDFCBK-S`, `VM-SBIINB`, `JX-ICICIB`)
 * and body patterns to the appropriate `BankParser`.
 */
object BankParserFactory {

    private val parsers: List<BankParser> = listOf(
        HDFCBankParser(),
        SBIBankParser(),
        ICICIBankParser(),
        AxisBankParser(),
        KotakBankParser(),
        IDFCFirstBankParser(),
        IndusIndBankParser(),
        YesBankParser(),
        PNBBankParser(),
        BankOfBarodaParser(),
        FederalBankParser(),
        CanaraBankParser(),
        UnionBankParser(),
        OneCardParser(),
        AmexBankParser(),
        PaytmBankParser(),
        AirtelPaymentsBankParser(),
        RBLBankParser(),
        AUBankParser(),
        BandhanBankParser(),
        IndianBankParser(),
        BankOfIndiaParser(),
        CentralBankParser(),
        UCOBankParser(),
        IOBBankParser(),
        HSBCBankParser(),
        StandardCharteredParser(),
        CitiBankParser(),
        DBSBankParser(),
        JupiterParser(),
        FiMoneyParser(),
        SliceParser(),
        SouthIndianBankParser(),
        KarurVysyaBankParser(),
        KarnatakaBankParser(),
        DOPBankParser(),
        IDBIBankParser(),
        BankOfMaharashtraParser(),
        EquitasBankParser(),
        CityUnionBankParser(),
        SaraswatBankParser(),
        JioPaymentsBankParser(),
        UjjivanBankParser(),
        PunjabSindBankParser(),
        TamilnadMercantileParser()
    )

    fun normalizeSender(sender: String): String {
        return sender.trim()
            .replace(CompiledPatterns.DLT_PREFIX_REGEX, "")
            .replace(CompiledPatterns.DLT_SUFFIX_REGEX, "")
            .uppercase()
    }

    private fun isLikelyPersonalPhoneNumber(sender: String): Boolean {
        val digitsOnly = sender.filter { it.isDigit() }
        return digitsOnly.length >= 10 && !sender.contains("-")
    }

    private fun hasStrongBankingBodySignals(smsBody: String): Boolean {
        val lower = smsBody.lowercase()
        val hasAccountOrCardOrUpi = listOf(
            "a/c", "acct", "account", "card ", "credit card", "debit card",
            "upi", "vpa", "neft", "imps", "rtgs", "bank"
        ).any { lower.contains(it) }
        val hasCurrencyOrAmount = CompiledPatterns.AMOUNT_PATTERNS.any { it.containsMatchIn(smsBody) }
        return hasAccountOrCardOrUpi && hasCurrencyOrAmount
    }

    private fun resolveSpecificParser(sender: String, smsBody: String): BankParser? {
        val cleanSender = normalizeSender(sender)
        val matchedBySender = parsers.firstOrNull { it.canHandle(cleanSender) || it.canHandle(sender) }
        if (matchedBySender != null) return matchedBySender

        // Do not match personal 10+ digit phone numbers unless sender matches a known bank parser
        if (isLikelyPersonalPhoneNumber(sender)) {
            return null
        }

        // Strict bank name matching when DLT sender ID is generic (e.g. VM-TXNSMS)
        val lowerBody = smsBody.lowercase()
        return when {
            lowerBody.contains("hdfc bank") || lowerBody.contains("hdfc card") || lowerBody.contains("hdfcbk") -> HDFCBankParser()
            lowerBody.contains("sbi ") || lowerBody.contains("state bank of india") || lowerBody.contains("sbi card") -> SBIBankParser()
            lowerBody.contains("icici bank") || lowerBody.contains("icici card") -> ICICIBankParser()
            lowerBody.contains("axis bank") || lowerBody.contains("axis card") -> AxisBankParser()
            lowerBody.contains("kotak bank") || lowerBody.contains("kotak mahindra") -> KotakBankParser()
            lowerBody.contains("idfc first") || lowerBody.contains("idfc bank") -> IDFCFirstBankParser()
            lowerBody.contains("indusind bank") -> IndusIndBankParser()
            lowerBody.contains("yes bank") -> YesBankParser()
            lowerBody.contains("pnb ") || lowerBody.contains("punjab national bank") -> PNBBankParser()
            lowerBody.contains("bank of baroda") -> BankOfBarodaParser()
            lowerBody.contains("federal bank") -> FederalBankParser()
            lowerBody.contains("canara bank") -> CanaraBankParser()
            lowerBody.contains("union bank") -> UnionBankParser()
            lowerBody.contains("onecard") -> OneCardParser()
            lowerBody.contains("american express") || lowerBody.contains("amex card") -> AmexBankParser()
            lowerBody.contains("paytm payments bank") -> PaytmBankParser()
            lowerBody.contains("airtel payments bank") -> AirtelPaymentsBankParser()
            lowerBody.contains("rbl bank") -> RBLBankParser()
            lowerBody.contains("au small finance") || lowerBody.contains("au bank") -> AUBankParser()
            lowerBody.contains("bandhan bank") -> BandhanBankParser()
            lowerBody.contains("indian bank") -> IndianBankParser()
            lowerBody.contains("bank of india") -> BankOfIndiaParser()
            lowerBody.contains("central bank of india") -> CentralBankParser()
            lowerBody.contains("uco bank") -> UCOBankParser()
            lowerBody.contains("indian overseas bank") -> IOBBankParser()
            lowerBody.contains("hsbc bank") || lowerBody.contains("hsbc card") -> HSBCBankParser()
            lowerBody.contains("standard chartered") -> StandardCharteredParser()
            lowerBody.contains("citibank") || lowerBody.contains("citi bank") -> CitiBankParser()
            lowerBody.contains("dbs bank") -> DBSBankParser()
            lowerBody.contains("south indian bank") -> SouthIndianBankParser()
            lowerBody.contains("karur vysya") -> KarurVysyaBankParser()
            lowerBody.contains("karnataka bank") -> KarnatakaBankParser()
            lowerBody.contains("idbi bank") -> IDBIBankParser()
            lowerBody.contains("bank of maharashtra") -> BankOfMaharashtraParser()
            lowerBody.contains("equitas") -> EquitasBankParser()
            lowerBody.contains("city union bank") -> CityUnionBankParser()
            lowerBody.contains("saraswat bank") -> SaraswatBankParser()
            lowerBody.contains("jio payments bank") -> JioPaymentsBankParser()
            lowerBody.contains("ujjivan") -> UjjivanBankParser()
            lowerBody.contains("punjab & sind") || lowerBody.contains("punjab and sind") -> PunjabSindBankParser()
            lowerBody.contains("tamilnad mercantile") -> TamilnadMercantileParser()
            else -> null
        }
    }

    fun getParser(sender: String, smsBody: String = ""): BankParser? {
        resolveSpecificParser(sender, smsBody)?.let { return it }

        // Strict DLT fallback for legitimate bank/UPI/card SMS from regional banks or new DLT headers
        if (sender.isNotBlank() &&
            !isLikelyPersonalPhoneNumber(sender) &&
            smsBody.isNotBlank() &&
            hasStrongBankingBodySignals(smsBody)
        ) {
            val cleanSender = normalizeSender(sender)
            val isDltSender = CompiledPatterns.DLT_PATTERNS.any { it.matches(sender.trim()) } ||
                cleanSender.any { it.isLetter() }
            if (isDltSender) {
                val label = cleanSender.takeIf { it.length in 3..12 && it.any { c -> c.isLetter() } } ?: "Bank"
                return GenericDLTBankParser(inferredBankLabel = label)
            }
        }
        return null
    }

    fun parseSms(
        smsBody: String,
        sender: String,
        timestamp: Long = System.currentTimeMillis()
    ): ParsedTransaction? {
        if (BankParser.isMandateOrBillReminderOrNonTransaction(smsBody)) {
            return null
        }
        if (!isLikelyPersonalPhoneNumber(sender)) {
            val cleanSender = normalizeSender(sender)
            AdditionalTransactionRulesRegistry.tryParse(
                smsBody = smsBody,
                sender = sender,
                normalizedSender = cleanSender,
                timestamp = timestamp
            )?.let { return it.transaction }
        }
        val parser = getParser(sender, smsBody) ?: return null
        return parser.parse(smsBody, sender, timestamp)
    }

    /**
     * Parses a balance-only bank SMS (such as HDFC Bank's daily available/total/closing balance SMS)
     * into a [ParsedBalanceUpdate] so account balances stay accurate without creating fake transactions.
     */
    fun parseBalanceSms(
        smsBody: String,
        sender: String,
        timestamp: Long = System.currentTimeMillis()
    ): ParsedBalanceUpdate? {
        if (BankParser.isMandateOrBillReminderOrNonTransaction(smsBody)) {
            return null
        }
        val parser = getParser(sender, smsBody) ?: return null
        return parser.parseBalanceUpdate(smsBody, sender, timestamp)
    }

    /**
     * Runs a full step-by-step parser diagnostic for the Test SMS Parser debugger so users can see
     * exactly which parser matched, what was extracted, or why the parser skipped the SMS.
     */
    fun diagnoseSms(
        smsBody: String,
        sender: String,
        timestamp: Long = System.currentTimeMillis()
    ): BankParserDiagnostic {
        val cleanSender = normalizeSender(sender)
        if (sender.isBlank() || smsBody.isBlank()) {
            return BankParserDiagnostic(
                normalizedSender = cleanSender,
                matchedParserName = null,
                usedGenericFallback = false,
                parsedTransaction = null,
                parsedBalanceUpdate = null,
                failureReason = "Enter both a Sender ID and SMS message body to test."
            )
        }

        val rejection = BankParser.diagnoseRejectionReason(smsBody)
        if (rejection != null) {
            return BankParserDiagnostic(
                normalizedSender = cleanSender,
                matchedParserName = resolveSpecificParser(sender, smsBody)?.bankName,
                usedGenericFallback = false,
                parsedTransaction = null,
                parsedBalanceUpdate = null,
                failureReason = rejection
            )
        }

        if (!isLikelyPersonalPhoneNumber(sender)) {
            AdditionalTransactionRulesRegistry.tryParse(
                smsBody = smsBody,
                sender = sender,
                normalizedSender = cleanSender,
                timestamp = timestamp
            )?.let { ruleMatch ->
                return BankParserDiagnostic(
                    normalizedSender = cleanSender,
                    matchedParserName = "${ruleMatch.transaction.bankName} (${ruleMatch.rule.displayName})",
                    usedGenericFallback = false,
                    parsedTransaction = ruleMatch.transaction,
                    parsedBalanceUpdate = null,
                    failureReason = null
                )
            }
        }

        val specificParser = resolveSpecificParser(sender, smsBody)
        val parser = specificParser ?: getParser(sender, smsBody)
        val usedFallback = specificParser == null && parser != null
        if (parser == null) {
            val reason = when {
                isLikelyPersonalPhoneNumber(sender) ->
                    "Sender \"$sender\" looks like a personal phone number (personal texts are ignored)."
                !CompiledPatterns.AMOUNT_PATTERNS.any { it.containsMatchIn(smsBody) } ->
                    "Sender \"$cleanSender\" is not a known bank header and no currency/transaction amount was found."
                else ->
                    "Sender \"$cleanSender\" did not match any known bank header and body lacks clear bank/account/card/UPI markers."
            }
            return BankParserDiagnostic(
                normalizedSender = cleanSender,
                matchedParserName = null,
                usedGenericFallback = false,
                parsedTransaction = null,
                parsedBalanceUpdate = null,
                failureReason = reason
            )
        }

        val parsedTx = parser.parse(smsBody, sender, timestamp)
        if (parsedTx != null) {
            return BankParserDiagnostic(
                normalizedSender = cleanSender,
                matchedParserName = parser.bankName,
                usedGenericFallback = usedFallback,
                parsedTransaction = parsedTx,
                parsedBalanceUpdate = null,
                failureReason = null
            )
        }

        val parsedBal = parser.parseBalanceUpdate(smsBody, sender, timestamp)
        if (parsedBal != null) {
            return BankParserDiagnostic(
                normalizedSender = cleanSender,
                matchedParserName = parser.bankName,
                usedGenericFallback = usedFallback,
                parsedTransaction = null,
                parsedBalanceUpdate = parsedBal,
                failureReason = "Detected as a balance-only alert (updates account balance to ${parsedBal.balance}, does not create a transaction)."
            )
        }

        val hasAmount = CompiledPatterns.AMOUNT_PATTERNS.any { it.containsMatchIn(smsBody) }
        val failureReason = if (!hasAmount) {
            "Matched ${parser.bankName} parser, but no valid transaction amount (Rs / INR / ₹) was found in the SMS."
        } else {
            "Matched ${parser.bankName} parser, but no debit/credit transaction keyword (debited, credited, spent, paid, withdrawn, sent, etc.) was found."
        }
        return BankParserDiagnostic(
            normalizedSender = cleanSender,
            matchedParserName = parser.bankName,
            usedGenericFallback = usedFallback,
            parsedTransaction = null,
            parsedBalanceUpdate = null,
            failureReason = failureReason
        )
    }

    fun inferCategory(parsed: ParsedTransaction): String {
        val haystack = "${parsed.merchant.orEmpty()} ${parsed.smsBody}".lowercase()
        if (parsed.type == TransactionType.INCOME) {
            return when {
                listOf("cashback", "cash back", "reward").any { haystack.contains(it) } -> "Cashback"
                listOf("salary", "payroll", "stipend").any { haystack.contains(it) } -> "Salary & Income"
                else -> "Income"
            }
        }
        if (parsed.type == TransactionType.INVESTMENT) return "Investments"

        return when {
            listOf("bigbasket", "blinkit", "zepto", "instamart", "dmart", "reliance fresh", "nature's basket", "grocery", "supermarket", "milk", "vegetables", "kirana", "jiomart", "ratnadeep", "more retail").any { haystack.contains(it) } -> "Groceries"
            listOf("zomato", "swiggy", "starbucks", "mcdonald", "kfc", "domino", "pizza", "cafe", "restaurant", "dining", "burger", "haldiram", "barbeque", "eatfit", "bakery", "coffee", "tea", "bistro", "biryani", "sweet").any { haystack.contains(it) } -> "Food & Dining"
            listOf("uber", "ola", "rapido", "irctc", "makemytrip", "indigo", "air india", "vistara", "akasa", "shell", "hpcl", "bpcl", "indian oil", "iocl", "petrol", "fuel", "metro", "fastag", "toll", "namma yatri", "redbus", "yatra", "parking").any { haystack.contains(it) } -> "Fuel & Travel"
            listOf("bescom", "electricity", "jio", "airtel", "vi ", "vodafone", "bsnl", "act fibernet", "tata play", "gas", "lpg", "indane", "bharatgas", "hp gas", "water bill", "broadband", "recharge", "billdesk", "utility", "bbps", "mseb", "tneb", "tpddl").any { haystack.contains(it) } -> "Bills & Utilities"
            listOf("rent", "nobroker", "society", "maintenance", "landlord", "housing", "mygate", "apnacomplex", "adda").any { haystack.contains(it) } -> "Rent & Housing"
            listOf("amazon", "flipkart", "myntra", "ajio", "nykaa", "meesho", "zara", "h&m", "decathlon", "croma", "reliance digital", "vijay sales", "ikea", "shopping", "tata cliq", "firstcry", "lenskart", "titan").any { haystack.contains(it) } -> "Shopping"
            listOf("apollo", "pharmeasy", "1mg", "medplus", "netmeds", "hospital", "clinic", "pharmacy", "doctor", "diagnostic", "cult.fit", "health", "medical", "dental", "lab", "practo").any { haystack.contains(it) } -> "Health & Fitness"
            listOf("netflix", "spotify", "prime video", "hotstar", "jiocinema", "bookmyshow", "pvr", "inox", "youtube", "sony liv", "zee5", "steam", "playstation", "apple.com/bill", "google play").any { haystack.contains(it) } -> "Entertainment"
            else -> "Unknown"
        }
    }

    fun inferPaymentMode(parsed: ParsedTransaction): String {
        val lower = parsed.smsBody.lowercase()
        val hasExplicitUpiSignal = lower.contains("by upi") ||
            lower.contains("via upi") ||
            lower.contains("upi/") ||
            lower.contains("upi:") ||
            lower.contains("upi ref") ||
            lower.contains("vpa") ||
            Regex("""\bupi\s+[0-9]{6,}""").containsMatchIn(lower)
        return when {
            hasExplicitUpiSignal -> "UPI"
            parsed.isFromCard || parsed.type == TransactionType.CREDIT -> "CARD"
            lower.contains("upi") -> "UPI"
            parsed.bankName.contains("Paytm", ignoreCase = true) || lower.contains("wallet") -> "WALLET"
            else -> "BANK"
        }
    }

    fun formatAccountDisplayName(parsed: ParsedTransaction): String {
        val suffix = parsed.accountNumber?.let { " ••$it" } ?: ""
        return if (parsed.isFromCard) {
            "${parsed.bankName} Card$suffix"
        } else {
            "${parsed.bankName}$suffix"
        }
    }

    fun formatBalanceAccountDisplayName(update: ParsedBalanceUpdate): String {
        val suffix = update.accountNumber?.let { " ••$it" } ?: ""
        return if (update.isFromCard) {
            "${update.bankName} Card$suffix"
        } else {
            "${update.bankName}$suffix"
        }
    }
}
