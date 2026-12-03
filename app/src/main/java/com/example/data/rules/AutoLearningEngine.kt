package com.example.data.rules

import com.example.data.model.ExpenseCategories
import com.example.data.model.ExpenseTransaction
import com.example.data.model.FinancialAccount
import java.util.Locale
import kotlin.math.abs

/**
 * A deterministic, user-inspectable rule learned from past category or exclusion edits (or created
 * manually in Settings -> Learned Rules). Zero AI/LLM involved.
 */
data class LearnedMerchantRule(
    val id: String = "",
    val merchantKey: String = "",
    val matchTokens: List<String> = emptyList(),
    val displayName: String = "",
    val sampleTitle: String = "",
    val learnedCategory: String = "",
    val autoExclude: Boolean = false,
    val explicitExcludeOverride: Boolean = false,
    val isEnabled: Boolean = true,
    val isUserCreated: Boolean = false,
    val hitCount: Int = 0,
    val updatedAtMillis: Long = System.currentTimeMillis()
)

/**
 * User-configurable toggles for the deterministic on-device auto-learning & refund suggestion engine.
 */
data class AutoLearningSettings(
    val autoCategorizeEnabled: Boolean = true,
    val autoExcludeMerchantsEnabled: Boolean = true,
    val autoExcludeSelfTransfersEnabled: Boolean = true,
    val autoExcludeCardBillsEnabled: Boolean = true,
    val autoExcludeWalletTopUpsEnabled: Boolean = true,
    val refundSuggestionsEnabled: Boolean = true,
    val customExcludeKeywords: List<String> = emptyList(),
    val dismissedRefundTransactionIds: Set<String> = emptySet()
)

/**
 * Deterministic outcome produced when evaluating an incoming SMS or new manual receipt.
 */
data class RuleEvaluationResult(
    val resolvedCategory: String,
    val shouldExclude: Boolean,
    val matchedRule: LearnedMerchantRule? = null,
    val appliedCategoryFromRule: Boolean = false,
    val appliedExcludeFromRule: Boolean = false,
    val exclusionReason: String? = null
)

/**
 * A candidate original Expense ranked as a likely target for an incoming Refund / Cashback credit.
 */
data class RefundMatchCandidate(
    val expense: ExpenseTransaction,
    val score: Int,
    val matchReasons: List<String>
)

/**
 * Actionable suggestion asking the user to confirm linking a Refund / Cashback credit to an Expense.
 */
data class RefundLinkSuggestion(
    val refundTransaction: ExpenseTransaction,
    val isExplicitRefundKeyword: Boolean,
    val candidates: List<RefundMatchCandidate>
) {
    val topCandidate: RefundMatchCandidate?
        get() = candidates.firstOrNull()
}

/**
 * Deterministic merchant normalizer & token extractor.
 * Strips noisy UPI/NEFT/IMPS/POS prefixes, long UTR/reference numbers, masked card/account tails,
 * and generic corporate suffixes so variants like `UPI/SWIGGY*BANGALORE/98212` and `Swiggy Instamart`
 * map reliably to shared brand fingerprints.
 */
object MerchantFingerprinter {

    private val PREFIX_REGEX = Regex(
        pattern = "^(?:upi|imps|neft|rtgs|pos|atw|ecom|ach|bil|mmt|vin|vps|ips|inb|mb|paytm|gpay|phonepe)[\\s/\\-:*]+",
        option = RegexOption.IGNORE_CASE
    )
    private val MASKED_ACCOUNT_REGEX = Regex(
        pattern = "(?:a/c|ac|acct|card|xx+|x{2,}|•{2,}|\\*{2,})\\s*\\d{2,6}",
        option = RegexOption.IGNORE_CASE
    )
    private val LONG_DIGITS_REGEX = Regex("\\b\\d{4,}\\b")
    private val UPI_HANDLE_SUFFIX_REGEX = Regex("@[a-z0-9._\\-]+", RegexOption.IGNORE_CASE)
    private val NON_ALNUM_REGEX = Regex("[^a-z0-9\\s]+")
    private val MULTISPACE_REGEX = Regex("\\s+")

    private val NOISE_TOKENS = setOf(
        "upi", "imps", "neft", "rtgs", "pos", "ecom", "ach", "bil", "mmt", "vin", "vps", "ips",
        "pvt", "ltd", "limited", "private", "llp", "inc", "corp", "india", "ind",
        "pay", "payments", "payment", "online", "store", "stores", "services", "service",
        "solutions", "enterprises", "enterprise", "merchant", "traders", "trading",
        "billdesk", "razorpay", "payu", "cashfree", "ccavenue", "juspay", "stripe", "bharatpe",
        "from", "to", "via", "ref", "utr", "txn", "txnid", "order", "id", "no", "num",
        "debited", "credited", "debit", "credit", "paid", "sent", "received", "transfer",
        "bank", "card", "account", "acct", "inr", "rs", "usd", "eur", "gbp", "com", "www"
    )

    private val GENERIC_KEYS: Set<String> by lazy {
        setOf(
            "unknown", "expense", "income", "transaction", "payment", "transfer",
            "upi", "bank", "card", "wallet", "cash", "debit", "credit", "purchase", "order"
        ) + ExpenseCategories.ALL.map { it.lowercase(Locale.US) }.toSet()
    }

    fun normalizeMerchantKey(rawTitle: String): String {
        var cleaned = rawTitle.trim().lowercase(Locale.US)
        if (cleaned.isBlank()) return ""

        // Strip repeated banking rail prefixes (e.g., "UPI/PAYTM/SWIGGY")
        repeat(3) {
            cleaned = PREFIX_REGEX.replaceFirst(cleaned, "")
        }
        cleaned = MASKED_ACCOUNT_REGEX.replace(cleaned, " ")
        cleaned = UPI_HANDLE_SUFFIX_REGEX.replace(cleaned, " ")
        cleaned = LONG_DIGITS_REGEX.replace(cleaned, " ")
        cleaned = NON_ALNUM_REGEX.replace(cleaned, " ")
        cleaned = MULTISPACE_REGEX.replace(cleaned, " ").trim()

        val filteredTokens = cleaned.split(" ")
            .filter { token -> token.length >= 2 && token !in NOISE_TOKENS && !token.all { it.isDigit() } }

        val result = if (filteredTokens.isNotEmpty()) {
            filteredTokens.take(4).joinToString(" ")
        } else {
            cleaned.split(" ")
                .filter { it.length >= 2 && !it.all { ch -> ch.isDigit() } }
                .take(3)
                .joinToString(" ")
        }
        return result.trim().take(80)
    }

    fun extractSignificantTokens(rawTitle: String): List<String> {
        val key = normalizeMerchantKey(rawTitle)
        if (key.isBlank()) return emptyList()
        return key.split(" ")
            .map { it.trim() }
            .filter { it.length >= 3 && it !in NOISE_TOKENS }
            .distinct()
            .take(6)
    }

    fun isGenericMerchantKey(merchantKey: String): Boolean {
        val clean = merchantKey.trim().lowercase(Locale.US)
        if (clean.length < 2) return true
        return clean in GENERIC_KEYS
    }

    fun displayLabel(rawTitle: String): String {
        val key = normalizeMerchantKey(rawTitle)
        if (key.isBlank()) return rawTitle.trim().take(60)
        return key.split(" ")
            .filter { it.isNotBlank() }
            .joinToString(" ") { part ->
                part.replaceFirstChar { ch ->
                    if (ch.isLowerCase()) ch.titlecase(Locale.US) else ch.toString()
                }
            }
            .take(60)
    }

    /**
     * Computes deterministic token similarity score in [0.0, 1.0] between two merchant names/rules.
     */
    fun tokenOverlapScore(tokensA: List<String>, tokensB: List<String>): Double {
        if (tokensA.isEmpty() || tokensB.isEmpty()) return 0.0
        val setA = tokensA.toSet()
        val setB = tokensB.toSet()
        val exactIntersection = setA.intersect(setB).size
        if (exactIntersection > 0) {
            val minSize = minOf(setA.size, setB.size).toDouble()
            val containment = exactIntersection / minSize
            val unionSize = setA.union(setB).size.toDouble()
            val jaccard = exactIntersection / unionSize
            // Reward strong containment (e.g., rule "swiggy" matching "swiggy instamart")
            return maxOf(jaccard, containment * 0.85)
        }
        // Prefix stem match for single-brand variants (e.g., "zomato" vs "zomatopay", min len 4)
        val prefixHits = setA.count { a ->
            a.length >= 4 && setB.any { b ->
                b.length >= 4 && (a.startsWith(b) || b.startsWith(a))
            }
        }
        if (prefixHits > 0) {
            val minSize = minOf(setA.size, setB.size).toDouble()
            return (prefixHits / minSize) * 0.75
        }
        return 0.0
    }
}

/**
 * Pure on-device, zero-AI rule evaluation & cashback/refund spend matching engine.
 */
object AutoLearningEngine {

    private const val REFUND_LOOKBACK_DAYS = 30L
    private const val DAY_MILLIS = 86_400_000L
    private const val POSTING_TOLERANCE_MILLIS = DAY_MILLIS // +1 day tolerance for bank posting skew

    private val CREDIT_CARD_BILL_PATTERNS = listOf(
        "credit card bill", "credit card pay", "cc bill", "card bill pay", "card payment",
        "autopay cc", "billdesk cc", "cred club", "cred.club", "cred pay", "cred app",
        "amex bill", "hdfc card pay", "icici card pay", "sbi card pay", "axis card pay",
        "kotak card pay", "idfc card pay", "rbl card pay", "indusind card pay",
        "card repayment", "creditcard"
    )

    private val SELF_TRANSFER_PATTERNS = listOf(
        "self transfer", "self trf", "own account", "own a/c", "to self", "from self",
        "internal transfer", "sweep transfer", "auto sweep", "linked a/c", "linked account",
        "imps self", "neft self", "upi self", "account transfer", "fund transfer self",
        "savings transfer"
    )

    private val WALLET_TOPUP_PATTERNS = listOf(
        "add money to wallet", "wallet load", "wallet topup", "wallet top up", "wallet top-up",
        "load wallet", "amazon pay load", "amazon pay add money", "paytm wallet add",
        "phonepe wallet", "mobikwik wallet", "fastag recharge self", "wallet reload"
    )

    private val REFUND_CASHBACK_KEYWORDS = listOf(
        "refund", "refunded", "cashback", "cash back", "cash-back", "reversal", "reversed",
        "returned", "return credit", "cbk", "reward credit", "reward cashback", "chargeback",
        "cancelled", "canceled", "credit back", "claim credit", "supercoin cashback",
        "instant cashback", "promo credit"
    )

    private val TRANSFER_ACTION_HINTS = listOf(
        "transfer", "trf", "imps", "neft", "rtgs", "upi", "sent to", "paid to", "credited to"
    )

    /**
     * Finds the best enabled [LearnedMerchantRule] for [rawTitle] using exact canonical key first,
     * then deterministic token-overlap scoring (>= 0.70).
     */
    fun matchMerchantRule(
        rawTitle: String,
        rules: List<LearnedMerchantRule>
    ): LearnedMerchantRule? {
        val enabledRules = rules.filter { it.isEnabled }
        if (enabledRules.isEmpty()) return null

        val key = MerchantFingerprinter.normalizeMerchantKey(rawTitle)
        if (key.isBlank()) return null

        // Tier 1: Exact normalized merchant key match
        val exact = enabledRules
            .filter { it.merchantKey.equals(key, ignoreCase = true) }
            .maxWithOrNull(compareBy<LearnedMerchantRule> { it.hitCount }.thenBy { it.updatedAtMillis })
        if (exact != null) return exact

        // Tier 2: Deterministic token overlap / brand stem containment
        val incomingTokens = MerchantFingerprinter.extractSignificantTokens(rawTitle)
        if (incomingTokens.isEmpty()) return null

        var bestRule: LearnedMerchantRule? = null
        var bestScore = 0.0

        for (rule in enabledRules) {
            val ruleTokens = rule.matchTokens.ifEmpty {
                MerchantFingerprinter.extractSignificantTokens(rule.merchantKey.ifBlank { rule.displayName })
            }
            if (ruleTokens.isEmpty()) continue

            val score = MerchantFingerprinter.tokenOverlapScore(incomingTokens, ruleTokens)
            val meetsThreshold = if (ruleTokens.size == 1 && ruleTokens.first().length >= 4) {
                score >= 0.72
            } else {
                score >= 0.68
            }
            if (meetsThreshold) {
                val isBetter = score > bestScore + 0.01 ||
                    (abs(score - bestScore) <= 0.01 &&
                        ((bestRule == null) ||
                            rule.hitCount > bestRule.hitCount ||
                            (rule.hitCount == bestRule.hitCount && rule.updatedAtMillis > bestRule.updatedAtMillis)))
                if (isBetter) {
                    bestScore = score
                    bestRule = rule
                }
            }
        }
        return bestRule
    }

    /**
     * Checks whether a transaction matches built-in self-transfer, credit card bill payment,
     * wallet top-up, own-account last-4 digit transfer, or user-defined custom exclude keywords.
     * Returns a short human-readable reason when matched, or null otherwise.
     */
    fun detectSelfTransferExclusion(
        title: String,
        notes: String = "",
        rawSmsBody: String = "",
        accountName: String = "",
        userAccounts: List<FinancialAccount> = emptyList(),
        settings: AutoLearningSettings = AutoLearningSettings()
    ): String? {
        val combinedText = buildString {
            append(title)
            if (notes.isNotBlank()) {
                append(' ')
                append(notes)
            }
            if (rawSmsBody.isNotBlank()) {
                append(' ')
                append(rawSmsBody)
            }
        }.lowercase(Locale.US)

        if (combinedText.isBlank()) return null

        // 1. User custom exclusion keywords (highest specificity)
        for (keyword in settings.customExcludeKeywords) {
            val clean = keyword.trim().lowercase(Locale.US)
            if (clean.length >= 2 && combinedText.contains(clean)) {
                return "Custom keyword: ${keyword.trim()}"
            }
        }

        // 2. Credit card bill payments
        if (settings.autoExcludeCardBillsEnabled) {
            val titleLower = title.trim().lowercase(Locale.US)
            val isCredExact = titleLower == "cred" || titleLower.startsWith("cred ") || titleLower.contains(" cred ")
            if (isCredExact || CREDIT_CARD_BILL_PATTERNS.any { combinedText.contains(it) }) {
                return "Credit card bill payment"
            }
        }

        // 3. Own-account / self transfers
        if (settings.autoExcludeSelfTransfersEnabled) {
            if (SELF_TRANSFER_PATTERNS.any { combinedText.contains(it) }) {
                return "Self-transfer pattern"
            }
            // Detect transfer referencing another saved account's last 4 digits belonging to the user
            val hasTransferHint = TRANSFER_ACTION_HINTS.any { combinedText.contains(it) }
            if (hasTransferHint && userAccounts.size >= 2) {
                val sourceDigits = Regex("\\d{4}").findAll(accountName).map { it.value }.toSet()
                val otherOwnDigits = userAccounts
                    .map { it.lastFourDigits.filter(Char::isDigit).takeLast(4) }
                    .filter { it.length == 4 && it !in sourceDigits }
                    .distinct()
                val hitDigits = otherOwnDigits.firstOrNull { digits ->
                    val pattern = Regex("(?:xx|x|•|\\*|a/c|ac|acct|card|to|from)\\s*$digits\\b", RegexOption.IGNORE_CASE)
                    pattern.containsMatchIn(combinedText) || title.contains(digits)
                }
                if (hitDigits != null) {
                    return "Transfer to own account ••$hitDigits"
                }
            }
        }

        // 4. Wallet self top-ups
        if (settings.autoExcludeWalletTopUpsEnabled) {
            if (WALLET_TOPUP_PATTERNS.any { combinedText.contains(it) }) {
                return "Wallet top-up pattern"
            }
        }

        return null
    }

    /**
     * Evaluates an incoming transaction (SMS or manual draft) against learned merchant rules and
     * self-transfer exclusion heuristics.
     */
    fun evaluateIncomingTransaction(
        title: String,
        type: String,
        fallbackCategory: String,
        notes: String = "",
        rawSmsBody: String = "",
        accountName: String = "",
        rules: List<LearnedMerchantRule>,
        userAccounts: List<FinancialAccount>,
        settings: AutoLearningSettings
    ): RuleEvaluationResult {
        val matchedRule = matchMerchantRule(title, rules)
        val isIncome = type.equals("INCOME", ignoreCase = true)

        var resolvedCategory = ExpenseCategories.normalizeCategory(fallbackCategory)
        var appliedCategoryFromRule = false

        if (settings.autoCategorizeEnabled && matchedRule != null && matchedRule.learnedCategory.isNotBlank()) {
            val candidateCat = ExpenseCategories.normalizeCategory(matchedRule.learnedCategory)
            val ruleCatIsIncome = ExpenseCategories.isIncomeCategory(candidateCat)
            val isSelfTransfer = ExpenseCategories.isSelfTransferCategory(candidateCat)
            // Keep income vs expense polarity compatible so an expense rule doesn't override a refund credit,
            // while allowing Self Transfer to apply to either debit or credit legs.
            if (isIncome == ruleCatIsIncome || isSelfTransfer) {
                resolvedCategory = candidateCat
                appliedCategoryFromRule = true
            }
        }

        var shouldExclude = false
        var appliedExcludeFromRule = false
        var exclusionReason: String? = null

        val ruleExplicitlyIncluded = matchedRule != null &&
            matchedRule.explicitExcludeOverride &&
            !matchedRule.autoExclude

        if (settings.autoExcludeMerchantsEnabled && matchedRule != null && matchedRule.autoExclude) {
            shouldExclude = true
            appliedExcludeFromRule = true
            exclusionReason = "Learned rule: ${matchedRule.displayName.ifBlank { matchedRule.merchantKey }}"
        } else if (!ruleExplicitlyIncluded) {
            val selfTransferReason = detectSelfTransferExclusion(
                title = title,
                notes = notes,
                rawSmsBody = rawSmsBody,
                accountName = accountName,
                userAccounts = userAccounts,
                settings = settings
            )
            if (selfTransferReason != null) {
                shouldExclude = true
                exclusionReason = selfTransferReason
                if (!appliedCategoryFromRule && resolvedCategory.equals("Unknown", ignoreCase = true)) {
                    resolvedCategory = "Self Transfer"
                }
            } else if (ExpenseCategories.isSelfTransferCategory(resolvedCategory)) {
                shouldExclude = true
                exclusionReason = "Self Transfer category"
            }
        }

        return RuleEvaluationResult(
            resolvedCategory = resolvedCategory,
            shouldExclude = shouldExclude,
            matchedRule = matchedRule,
            appliedCategoryFromRule = appliedCategoryFromRule,
            appliedExcludeFromRule = appliedExcludeFromRule,
            exclusionReason = exclusionReason
        )
    }

    /**
     * Returns true when a credit/income transaction contains explicit cashback or refund wording.
     */
    fun hasExplicitRefundOrCashbackSignal(
        tx: ExpenseTransaction,
        rawSmsBody: String = ""
    ): Boolean {
        val normCat = ExpenseCategories.normalizeCategory(tx.category)
        if (normCat.equals("Cashback", ignoreCase = true) || normCat.equals("Refund", ignoreCase = true)) {
            return true
        }
        val combined = "${tx.title} ${tx.notes} $rawSmsBody".lowercase(Locale.US)
        return REFUND_CASHBACK_KEYWORDS.any { combined.contains(it) }
    }

    /**
     * Scores and ranks candidate original expenses for a given credit/refund transaction.
     * Used both for automatic suggestions (30-day lookback) and manual Link Refund sheet search.
     */
    fun rankRefundCandidatesForCredit(
        creditTx: ExpenseTransaction,
        allExpenses: List<ExpenseTransaction>,
        rawSmsBody: String = "",
        lookbackDays: Long = REFUND_LOOKBACK_DAYS,
        includeLowConfidence: Boolean = false
    ): List<RefundMatchCandidate> {
        val creditKey = MerchantFingerprinter.normalizeMerchantKey(creditTx.title)
        val creditTokens = MerchantFingerprinter.extractSignificantTokens(creditTx.title)
        val isExplicitKeyword = hasExplicitRefundOrCashbackSignal(creditTx, rawSmsBody)
        val creditAccNorm = creditTx.accountName.trim().lowercase(Locale.US)
        val creditLast4 = Regex("\\d{4}").find(creditTx.accountName)?.value.orEmpty()

        val lookbackMillis = lookbackDays * DAY_MILLIS
        val minDate = creditTx.transactionDateMillis - lookbackMillis
        val maxDate = creditTx.transactionDateMillis + POSTING_TOLERANCE_MILLIS

        val eligibleExpenses = allExpenses.filter { exp ->
            exp.id != creditTx.id &&
                !exp.type.equals("INCOME", ignoreCase = true) &&
                !ExpenseCategories.isIncomeCategory(exp.category) &&
                !exp.isExcludedFromExpense &&
                exp.refundOfTransactionId.isBlank() &&
                creditTx.id !in exp.linkedRefundIds &&
                (exp.amount - exp.refundedAmount) > 0.01 &&
                (includeLowConfidence || exp.transactionDateMillis in minDate..maxDate)
        }

        val scored = mutableListOf<RefundMatchCandidate>()
        for (exp in eligibleExpenses) {
            val remaining = (exp.amount - exp.refundedAmount).coerceAtLeast(0.0)
            if (creditTx.amount > remaining + 1.0) continue

            var score = 0
            val reasons = mutableListOf<String>()

            // 1. Merchant similarity (up to 45 pts)
            val expKey = MerchantFingerprinter.normalizeMerchantKey(exp.title)
            val expTokens = MerchantFingerprinter.extractSignificantTokens(exp.title)
            val exactMerchant = creditKey.isNotBlank() &&
                expKey.isNotBlank() &&
                !MerchantFingerprinter.isGenericMerchantKey(creditKey) &&
                creditKey == expKey
            val tokenScore = if (!exactMerchant) {
                MerchantFingerprinter.tokenOverlapScore(creditTokens, expTokens)
            } else {
                1.0
            }
            // Also check if raw SMS body explicitly mentions the expense's brand token
            val smsMentionsExpBrand = !exactMerchant && tokenScore < 0.5 && rawSmsBody.isNotBlank() &&
                expTokens.any { token -> token.length >= 4 && rawSmsBody.contains(token, ignoreCase = true) }

            when {
                exactMerchant -> {
                    score += 45
                    reasons.add("Same merchant")
                }
                tokenScore >= 0.5 -> {
                    score += 32
                    reasons.add("Similar merchant")
                }
                smsMentionsExpBrand -> {
                    score += 24
                    reasons.add("Merchant in SMS")
                }
            }

            // 2. Amount relationship (up to 35 pts)
            val exactAmount = abs(remaining - creditTx.amount) <= 1.0 || abs(exp.amount - creditTx.amount) <= 1.0
            if (exactAmount) {
                score += 35
                reasons.add("Exact amount")
            } else if (creditTx.amount < remaining) {
                val ratio = creditTx.amount / exp.amount.coerceAtLeast(1.0)
                if (isExplicitKeyword && ratio in 0.005..0.35) {
                    score += 22
                    reasons.add("Cashback fit")
                } else {
                    score += 16
                    reasons.add("Partial refund")
                }
            }

            // 3. Recency proximity (up to 15 pts)
            val diffDays = ((creditTx.transactionDateMillis - exp.transactionDateMillis) / DAY_MILLIS).toInt()
            when {
                diffDays in -1..0 -> {
                    score += 15
                    reasons.add("Same day")
                }
                diffDays in 1..3 -> {
                    score += 15
                    reasons.add("${diffDays}d ago")
                }
                diffDays in 4..10 -> {
                    score += 10
                    reasons.add("${diffDays}d ago")
                }
                diffDays in 11..30 -> {
                    score += 5
                    reasons.add("${diffDays}d ago")
                }
            }

            // 4. Same account / card (10 pts)
            val expAccNorm = exp.accountName.trim().lowercase(Locale.US)
            val expLast4 = Regex("\\d{4}").find(exp.accountName)?.value.orEmpty()
            val sameAccount = (creditAccNorm.isNotBlank() && creditAccNorm == expAccNorm) ||
                (creditLast4.isNotBlank() && creditLast4 == expLast4)
            if (sameAccount) {
                score += 10
                reasons.add("Same account")
            }

            val minThreshold = when {
                includeLowConfidence -> 0
                isExplicitKeyword -> 35
                else -> 58 // Without refund/cashback keyword, require strong merchant + amount/recency fit
            }

            if (score >= minThreshold) {
                scored.add(
                    RefundMatchCandidate(
                        expense = exp,
                        score = score.coerceAtMost(100),
                        matchReasons = reasons.take(3)
                    )
                )
            }
        }

        return scored
            .sortedWith(
                compareByDescending<RefundMatchCandidate> { it.score }
                    .thenByDescending { it.expense.transactionDateMillis }
            )
            .take(if (includeLowConfidence) 25 else 5)
    }

    /**
     * Scans active transactions for unlinked cashback / refund credits and produces ranked
     * confirmation suggestions. Never auto-links without user confirmation.
     */
    fun findRefundSuggestions(
        allScopedTransactions: List<ExpenseTransaction>,
        settings: AutoLearningSettings,
        rawSmsLookup: (ExpenseTransaction) -> String = { "" }
    ): List<RefundLinkSuggestion> {
        if (!settings.refundSuggestionsEnabled) return emptyList()

        val unlinkedCredits = allScopedTransactions
            .filter { tx ->
                (tx.type.equals("INCOME", ignoreCase = true) || ExpenseCategories.isIncomeCategory(tx.category)) &&
                    tx.refundOfTransactionId.isBlank() &&
                    tx.id !in settings.dismissedRefundTransactionIds &&
                    !tx.isExcludedFromExpense
            }
            .sortedByDescending { it.transactionDateMillis }
            .take(40)

        if (unlinkedCredits.isEmpty()) return emptyList()

        val expenses = allScopedTransactions.filter { tx ->
            !tx.type.equals("INCOME", ignoreCase = true) &&
                !ExpenseCategories.isIncomeCategory(tx.category) &&
                !tx.isExcludedFromExpense
        }
        if (expenses.isEmpty()) return emptyList()

        return buildList {
            for (credit in unlinkedCredits) {
                val rawBody = rawSmsLookup(credit)
                val isExplicit = hasExplicitRefundOrCashbackSignal(credit, rawBody)
                val candidates = rankRefundCandidatesForCredit(
                    creditTx = credit,
                    allExpenses = expenses,
                    rawSmsBody = rawBody,
                    lookbackDays = REFUND_LOOKBACK_DAYS,
                    includeLowConfidence = false
                )
                if (candidates.isNotEmpty()) {
                    add(
                        RefundLinkSuggestion(
                            refundTransaction = credit,
                            isExplicitRefundKeyword = isExplicit,
                            candidates = candidates
                        )
                    )
                }
            }
        }
    }
}
