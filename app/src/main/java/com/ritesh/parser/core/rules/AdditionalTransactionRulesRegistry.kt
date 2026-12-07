package com.ritesh.parser.core.rules

/**
 * Central registry for all additional / custom SMS transaction rules in
 * `com.ritesh.parser.core.rules`.
 *
 * To support a new transaction SMS format without modifying core bank parsers:
 * 1. Add a new rule implementing [AdditionalTransactionRule] in `com.ritesh.parser.core.rules`.
 * 2. Append it to [rules] below.
 *
 * All registered rules automatically:
 * - Bypass generic soft/mandate filters in `BankParser.diagnoseRejectionReason`
 * - Run in `BankParserFactory.parseSms` and `BankParserFactory.diagnoseSms`
 * - Surface their sample SMS inside the Test SMS Parse dialog
 */
object AdditionalTransactionRulesRegistry {

    val rules: List<AdditionalTransactionRule> = listOf(
        AutoPayEmandateSuccessRule,
        CardUpiTxnRule
    )

    val samples: List<AdditionalRuleSample>
        get() = rules.mapNotNull { it.sample }

    fun matchesAnyBody(smsBody: String): Boolean {
        if (smsBody.isBlank()) return false
        return rules.any { it.matchesBody(smsBody) }
    }

    fun tryParse(
        smsBody: String,
        sender: String,
        normalizedSender: String,
        timestamp: Long
    ): AdditionalRuleMatch? {
        if (smsBody.isBlank()) return null
        for (rule in rules) {
            if (rule.matches(smsBody, normalizedSender)) {
                val parsed = rule.parse(smsBody, sender, normalizedSender, timestamp)
                if (parsed != null) {
                    return AdditionalRuleMatch(rule = rule, transaction = parsed)
                }
            }
        }
        return null
    }

    /**
     * Resolves a canonical Indian bank display name from body text (`Via:` / `On:` clause)
     * or normalized DLT sender ID (e.g., `HDFCBK` -> `"HDFC Bank"`).
     */
    fun resolveBankName(text: String, normalizedSender: String): String {
        val haystack = "${text.lowercase()} ${normalizedSender.lowercase()}"
        return when {
            haystack.contains("hdfc") -> "HDFC Bank"
            haystack.contains("icici") -> "ICICI Bank"
            haystack.contains("sbi") || haystack.contains("state bank") -> "SBI"
            haystack.contains("axis") -> "Axis Bank"
            haystack.contains("kotak") -> "Kotak Bank"
            haystack.contains("idfc") -> "IDFC First Bank"
            haystack.contains("indusind") || haystack.contains("indus") -> "IndusInd Bank"
            haystack.contains("yes bank") || haystack.contains("yesbnk") -> "Yes Bank"
            haystack.contains("pnb") || haystack.contains("punjab national") -> "PNB"
            haystack.contains("baroda") || haystack.contains("bob") -> "Bank of Baroda"
            haystack.contains("federal") || haystack.contains("fedbnk") -> "Federal Bank"
            haystack.contains("canara") -> "Canara Bank"
            haystack.contains("union bank") -> "Union Bank"
            haystack.contains("onecard") -> "OneCard"
            haystack.contains("amex") || haystack.contains("american express") -> "Amex"
            haystack.contains("rbl") -> "RBL Bank"
            haystack.contains("au bank") || haystack.contains("aubank") -> "AU Small Finance Bank"
            haystack.contains("hsbc") -> "HSBC"
            haystack.contains("standard chartered") || haystack.contains("scbank") -> "Standard Chartered"
            haystack.contains("citi") -> "Citi Bank"
            haystack.contains("dbs") -> "DBS Bank"
            haystack.contains("paytm") -> "Paytm Payments Bank"
            haystack.contains("airtel") -> "Airtel Payments Bank"
            normalizedSender.length in 3..12 && normalizedSender.any { it.isLetter() } -> normalizedSender
            else -> "Bank"
        }
    }
}
