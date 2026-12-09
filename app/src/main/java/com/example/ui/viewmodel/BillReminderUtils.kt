package com.example.ui.viewmodel

import com.example.data.model.BillReminder
import com.example.data.model.ExpenseCategories
import com.example.data.model.ExpenseTransaction
import java.util.Calendar
import java.util.Locale
import kotlin.math.abs

data class BillTransactionMatch(
    val transaction: ExpenseTransaction,
    val score: Int,
    val isExactAmount: Boolean,
    val matchReason: String
)

object BillReminderMatcher {
    private val NOISE_WORDS = setOf(
        "bill", "bills", "monthly", "payment", "payments", "pay", "paid",
        "autopay", "auto", "upi", "neft", "imps", "rtgs", "card", "bank",
        "for", "the", "and", "from", "via", "online", "utilities", "utility",
        "fee", "fees", "charge", "charges", "plan", "pack", "subscription",
        "reminder", "due", "rs", "inr"
    )

    fun currentCycleKey(referenceMillis: Long = System.currentTimeMillis()): String {
        val cal = Calendar.getInstance().apply { timeInMillis = referenceMillis }
        val year = cal.get(Calendar.YEAR)
        val month = cal.get(Calendar.MONTH) + 1
        return String.format(Locale.US, "%04d-%02d", year, month)
    }

    fun cycleWindowMillis(referenceMillis: Long = System.currentTimeMillis()): Pair<Long, Long> {
        val startCal = Calendar.getInstance().apply {
            timeInMillis = referenceMillis
            set(Calendar.DAY_OF_MONTH, 1)
            set(Calendar.HOUR_OF_DAY, 0)
            set(Calendar.MINUTE, 0)
            set(Calendar.SECOND, 0)
            set(Calendar.MILLISECOND, 0)
            // Allow matching early bill payments made up to 10 days before the 1st of the cycle month
            add(Calendar.DAY_OF_MONTH, -10)
        }
        val endCal = Calendar.getInstance().apply {
            timeInMillis = referenceMillis
            set(Calendar.DAY_OF_MONTH, getActualMaximum(Calendar.DAY_OF_MONTH))
            set(Calendar.HOUR_OF_DAY, 23)
            set(Calendar.MINUTE, 59)
            set(Calendar.SECOND, 59)
            set(Calendar.MILLISECOND, 999)
            add(Calendar.DAY_OF_MONTH, 5)
        }
        return startCal.timeInMillis to endCal.timeInMillis
    }

    fun isInCurrentCycleMonth(timestampMillis: Long, referenceMillis: Long = System.currentTimeMillis()): Boolean {
        val txCal = Calendar.getInstance().apply { timeInMillis = timestampMillis }
        val refCal = Calendar.getInstance().apply { timeInMillis = referenceMillis }
        return txCal.get(Calendar.YEAR) == refCal.get(Calendar.YEAR) &&
            txCal.get(Calendar.MONTH) == refCal.get(Calendar.MONTH)
    }

    private fun normalizeText(raw: String): String {
        return raw.lowercase(Locale.US)
            .replace(Regex("[^a-z0-9]+"), " ")
            .trim()
            .replace(Regex("\\s+"), " ")
    }

    private fun extractTokens(raw: String): Set<String> {
        val allTokens = normalizeText(raw)
            .split(" ")
            .filter { it.length >= 3 }
        val meaningful = allTokens.filter { it !in NOISE_WORDS }.toSet()
        return meaningful.ifEmpty { allTokens.toSet() }
    }

    fun evaluateMatch(
        bill: BillReminder,
        tx: ExpenseTransaction,
        referenceMillis: Long = System.currentTimeMillis()
    ): BillTransactionMatch? {
        if (tx.type.equals("INCOME", ignoreCase = true) || ExpenseCategories.isIncomeCategory(tx.category)) {
            return null
        }
        val (windowStart, windowEnd) = cycleWindowMillis(referenceMillis)
        if (tx.transactionDateMillis < windowStart || tx.transactionDateMillis > windowEnd) {
            return null
        }

        val amountScore: Int
        val exactAmount: Boolean
        if (bill.amount > 0.0) {
            val diff = abs(tx.amount - bill.amount)
            when {
                diff <= 0.01 -> {
                    amountScore = 60
                    exactAmount = true
                }
                diff <= 1.0 || (bill.amount >= 100.0 && diff / bill.amount <= 0.01) -> {
                    amountScore = 45
                    exactAmount = false
                }
                else -> return null
            }
        } else {
            amountScore = 10
            exactAmount = false
        }

        val merchantScore = computeMerchantMatchScore(bill, tx)
        if (merchantScore <= 0) return null

        val inSameMonthBonus = if (isInCurrentCycleMonth(tx.transactionDateMillis, referenceMillis)) 10 else 0
        val totalScore = amountScore + merchantScore + inSameMonthBonus
        val reason = when {
            bill.amount > 0.0 && exactAmount -> "Exact amount & merchant match"
            bill.amount > 0.0 -> "Amount & merchant match"
            else -> "Merchant match"
        }
        return BillTransactionMatch(
            transaction = tx,
            score = totalScore,
            isExactAmount = exactAmount,
            matchReason = reason
        )
    }

    private fun computeMerchantMatchScore(bill: BillReminder, tx: ExpenseTransaction): Int {
        val billLabels = listOf(bill.merchantName, bill.title)
            .map { normalizeText(it) }
            .filter { it.isNotBlank() }
            .distinct()
        if (billLabels.isEmpty()) return 0

        val txTitleNorm = normalizeText(tx.title)
        val txSecondaryNorm = normalizeText("${tx.title} ${tx.accountName} ${tx.notes}")
        if (txTitleNorm.isBlank() && txSecondaryNorm.isBlank()) return 0

        var bestScore = 0
        for (billNorm in billLabels) {
            if (billNorm.length >= 3 && txTitleNorm == billNorm) {
                bestScore = maxOf(bestScore, 55)
                continue
            }
            if (billNorm.length >= 3 && txTitleNorm.length >= 3 &&
                (txTitleNorm.contains(billNorm) || billNorm.contains(txTitleNorm))
            ) {
                bestScore = maxOf(bestScore, 45)
                continue
            }

            val billTokens = extractTokens(billNorm)
            val txTitleTokens = extractTokens(txTitleNorm)
            val txAllTokens = extractTokens(txSecondaryNorm)
            if (billTokens.isEmpty() || txAllTokens.isEmpty()) continue

            var matchedTitleTokens = 0
            var matchedAnyTokens = 0
            for (bt in billTokens) {
                val titleHit = txTitleTokens.any { tt ->
                    tt == bt || (bt.length >= 4 && tt.length >= 4 && (tt.startsWith(bt) || bt.startsWith(tt)))
                }
                if (titleHit) {
                    matchedTitleTokens++
                    matchedAnyTokens++
                } else {
                    val secondaryHit = txAllTokens.any { tt ->
                        tt == bt || (bt.length >= 4 && tt.length >= 4 && (tt.startsWith(bt) || bt.startsWith(tt)))
                    }
                    if (secondaryHit) matchedAnyTokens++
                }
            }

            if (matchedTitleTokens > 0) {
                val tokenScore = (32 + (matchedTitleTokens - 1) * 8).coerceAtMost(48)
                bestScore = maxOf(bestScore, tokenScore)
            } else if (matchedAnyTokens > 0 && bill.amount > 0.0) {
                // Only accept notes/account secondary match when amount is also explicitly matched
                bestScore = maxOf(bestScore, 24)
            }
        }
        return bestScore
    }

    fun findMatchingTransactionsForBill(
        bill: BillReminder,
        expenses: List<ExpenseTransaction>,
        alreadyLinkedTransactionIds: Set<String> = emptySet(),
        referenceMillis: Long = System.currentTimeMillis()
    ): List<BillTransactionMatch> {
        return expenses.asSequence()
            .filter { tx -> tx.id.isBlank() || tx.id !in alreadyLinkedTransactionIds }
            .mapNotNull { tx -> evaluateMatch(bill, tx, referenceMillis) }
            .sortedWith(
                compareByDescending<BillTransactionMatch> { it.score }
                    .thenByDescending { it.transaction.transactionDateMillis }
            )
            .toList()
    }

    fun findRecentCycleCandidatesForBill(
        bill: BillReminder,
        expenses: List<ExpenseTransaction>,
        excludeTransactionIds: Set<String>,
        referenceMillis: Long = System.currentTimeMillis()
    ): List<ExpenseTransaction> {
        val (windowStart, windowEnd) = cycleWindowMillis(referenceMillis)
        return expenses.asSequence()
            .filter { tx ->
                !tx.type.equals("INCOME", ignoreCase = true) &&
                    !ExpenseCategories.isIncomeCategory(tx.category) &&
                    tx.id !in excludeTransactionIds &&
                    tx.transactionDateMillis in windowStart..windowEnd
            }
            .sortedWith(
                compareByDescending<ExpenseTransaction> {
                    val merchantBonus = if (computeMerchantMatchScore(bill, it) > 0) 2 else 0
                    val amountBonus = if (bill.amount > 0.0 && abs(it.amount - bill.amount) <= 1.0) 1 else 0
                    merchantBonus + amountBonus
                }.thenByDescending { it.transactionDateMillis }
            )
            .take(15)
            .toList()
    }

    fun findMatchingUnpaidBillForTransaction(
        tx: ExpenseTransaction,
        reminders: List<BillReminder>,
        referenceMillis: Long = System.currentTimeMillis()
    ): BillReminder? {
        val cycleKey = currentCycleKey(referenceMillis)
        return reminders.asSequence()
            .filter { !it.isPaidForCycle(cycleKey) }
            .mapNotNull { reminder ->
                evaluateMatch(reminder, tx, referenceMillis)?.let { match -> reminder to match.score }
            }
            .maxByOrNull { it.second }
            ?.first
    }

    fun matchesSavedBillTitleOrMerchant(
        tx: ExpenseTransaction,
        reminders: List<BillReminder>
    ): Boolean {
        val txNorm = normalizeText(tx.title)
        if (txNorm.isBlank()) return false
        return reminders.any { r ->
            if (r.linkedTransactionId.isNotBlank() && r.linkedTransactionId == tx.id) return@any true
            val titleNorm = normalizeText(r.title)
            val merchantNorm = normalizeText(r.merchantName)
            titleNorm == txNorm ||
                (merchantNorm.isNotBlank() && merchantNorm == txNorm) ||
                (computeMerchantMatchScore(r, tx) >= 40 && (r.amount <= 0.0 || abs(r.amount - tx.amount) <= 1.0))
        }
    }
}
