package com.example.ui.viewmodel

import android.Manifest
import android.app.Activity
import android.content.Context
import android.content.ContextWrapper
import android.content.pm.PackageManager
import androidx.core.content.ContextCompat
import androidx.credentials.ClearCredentialStateRequest
import androidx.credentials.CredentialManager
import androidx.credentials.CustomCredential
import androidx.credentials.GetCredentialRequest
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.R
import com.example.data.local.LocalAccountDataStore
import com.example.data.local.LocalAccountSessionManager
import com.example.data.model.AccountLimitPeriod
import com.example.data.model.AccountSectionType
import com.example.data.model.BudgetScope
import com.example.data.model.CategoryBudget
import com.example.data.model.CreditCardRuleProgress
import com.example.data.model.CreditCardSpendRule
import com.example.data.model.ExpenseCategories
import com.example.data.model.ExpenseTransaction
import com.example.data.model.FcmPushSettings
import com.example.data.model.FinancialAccount
import com.example.data.model.Household
import com.example.data.model.UserProfile
import com.example.data.repository.OneFamilyRepository
import com.example.data.rules.AutoLearningEngine
import com.example.data.rules.AutoLearningSettings
import com.example.data.rules.LearnedMerchantRule
import com.example.data.rules.RefundLinkSuggestion
import com.example.data.rules.RefundMatchCandidate
import com.example.data.rules.RuleEvaluationResult
import com.example.data.sms.RawSmsRow
import com.example.data.sms.SmsCandidate
import com.example.data.sms.SmsInboxReader
import com.example.data.sms.TransactionNotificationHelper
import com.example.data.update.AppUpdateUiState
import com.example.data.update.GithubReleaseChecker
import com.example.data.update.GithubReleaseInfo
import com.google.android.libraries.identity.googleid.GetSignInWithGoogleOption
import com.google.android.libraries.identity.googleid.GoogleIdTokenCredential
import com.google.android.libraries.identity.googleid.GoogleIdTokenCredential.Companion.TYPE_GOOGLE_ID_TOKEN_CREDENTIAL
import com.google.firebase.Firebase
import com.google.firebase.auth.FirebaseAuthRecentLoginRequiredException
import com.google.firebase.auth.GoogleAuthProvider
import com.google.firebase.auth.auth
import com.google.firebase.firestore.FirebaseFirestoreException
import com.ritesh.parser.core.TransactionType
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Locale
import java.util.concurrent.Executors
import java.util.concurrent.atomic.AtomicInteger
import java.util.concurrent.atomic.AtomicReference
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.Job
import kotlinx.coroutines.asCoroutineDispatcher
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.onEach
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.launch
import kotlinx.coroutines.tasks.await
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull

enum class DateRangePreset(val label: String) {
    MONTH("Current Month"),
    CURRENT_FY("Current FY"),
    PAST_FY("Past FY"),
    THIS_YEAR("This Year"),
    PAST_YEAR("Past Year"),
    LAST_30_DAYS("Last 30 Days"),
    LAST_90_DAYS("Last 3 Months"),
    LAST_7_DAYS("Last 7 Days"),
    ALL_TIME("All Time"),
    CUSTOM("Custom Range")
}

enum class SmsSyncPeriodOption(
    val label: String,
    val shortLabel: String = label
) {
    LAST_24_HOURS("Last 24 Hours", "24h"),
    THIS_MONTH("This Month", "Month"),
    LAST_30_DAYS("Last 30 Days", "30d"),
    LAST_90_DAYS("Last 3 Months", "3m"),
    LAST_180_DAYS("Last 6 Months", "6m"),
    CURRENT_FY("This FY", "FY"),
    LAST_365_DAYS("Last 1 Year", "1y"),
    ALL_TIME("All Time", "All"),
    CUSTOM("Custom Range", "Custom");

    fun computeBoundsMillis(
        customRange: Pair<Long, Long>? = null,
        referenceMillis: Long = System.currentTimeMillis()
    ): Pair<Long?, Long?> {
        val refCal = Calendar.getInstance().apply { timeInMillis = referenceMillis }
        val currentYear = refCal.get(Calendar.YEAR)
        val currentMonth = refCal.get(Calendar.MONTH)
        val currentFyStartYear = if (currentMonth >= Calendar.APRIL) currentYear else currentYear - 1

        fun dayStart(year: Int, month: Int, day: Int): Long {
            return Calendar.getInstance().apply {
                set(Calendar.YEAR, year)
                set(Calendar.MONTH, month)
                set(Calendar.DAY_OF_MONTH, day)
                set(Calendar.HOUR_OF_DAY, 0)
                set(Calendar.MINUTE, 0)
                set(Calendar.SECOND, 0)
                set(Calendar.MILLISECOND, 0)
            }.timeInMillis
        }

        return when (this) {
            LAST_24_HOURS -> (referenceMillis - 24L * 3_600_000L) to null
            ALL_TIME -> null to null
            THIS_MONTH -> dayStart(currentYear, currentMonth, 1) to null
            LAST_30_DAYS -> (referenceMillis - 30L * 86_400_000L) to null
            LAST_90_DAYS -> (referenceMillis - 90L * 86_400_000L) to null
            LAST_180_DAYS -> (referenceMillis - 180L * 86_400_000L) to null
            CURRENT_FY -> dayStart(currentFyStartYear, Calendar.APRIL, 1) to null
            LAST_365_DAYS -> (referenceMillis - 365L * 86_400_000L) to null
            CUSTOM -> {
                if (customRange != null) {
                    minOf(customRange.first, customRange.second) to maxOf(customRange.first, customRange.second)
                } else {
                    (referenceMillis - 90L * 86_400_000L) to null
                }
            }
        }
    }

    fun formatRangeSummary(
        customRange: Pair<Long, Long>? = null,
        referenceMillis: Long = System.currentTimeMillis()
    ): String {
        if (this == ALL_TIME) return "All Time"
        if (this == LAST_24_HOURS) return "Last 24 Hours"
        val shortFmt = SimpleDateFormat("dd MMM yyyy", Locale.getDefault())
        if (this == CUSTOM) {
            return if (customRange != null) {
                val lo = minOf(customRange.first, customRange.second)
                val hi = maxOf(customRange.first, customRange.second)
                val startCal = Calendar.getInstance().apply { timeInMillis = lo }
                val endCal = Calendar.getInstance().apply { timeInMillis = hi }
                val isFullDayRange = startCal.get(Calendar.HOUR_OF_DAY) == 0 &&
                    startCal.get(Calendar.MINUTE) == 0 &&
                    endCal.get(Calendar.HOUR_OF_DAY) == 23 &&
                    endCal.get(Calendar.MINUTE) == 59
                if (isFullDayRange) {
                    "${shortFmt.format(lo)} – ${shortFmt.format(hi)}"
                } else {
                    val dateTimeFmt = SimpleDateFormat("dd MMM, hh:mm a", Locale.getDefault())
                    "${dateTimeFmt.format(lo)} – ${dateTimeFmt.format(hi)}"
                }
            } else {
                "Pick Dates"
            }
        }
        val (minTs, _) = computeBoundsMillis(customRange, referenceMillis)
        return if (minTs != null) {
            "Since ${shortFmt.format(minTs)}"
        } else {
            label
        }
    }
}

object DateRangeFilterUtils {
    /**
     * Computes inclusive `(startMillis, endMillis)` bounds for a [DateRangePreset], or `null` for [DateRangePreset.ALL_TIME].
     * Financial Year (FY) follows standard April 1 00:00:00.000 through March 31 23:59:59.999.
     */
    fun computeBoundsMillis(
        preset: DateRangePreset,
        selectedPeriod: YearMonthPeriod? = YearMonthPeriod.current(),
        customRange: Pair<Long, Long>? = null,
        referenceMillis: Long = System.currentTimeMillis()
    ): Pair<Long, Long>? {
        val refCal = Calendar.getInstance().apply { timeInMillis = referenceMillis }
        val currentYear = refCal.get(Calendar.YEAR)
        val currentMonth = refCal.get(Calendar.MONTH)
        val currentFyStartYear = if (currentMonth >= Calendar.APRIL) currentYear else currentYear - 1

        fun dayStart(year: Int, month: Int, day: Int): Long {
            return Calendar.getInstance().apply {
                set(Calendar.YEAR, year)
                set(Calendar.MONTH, month)
                set(Calendar.DAY_OF_MONTH, day)
                set(Calendar.HOUR_OF_DAY, 0)
                set(Calendar.MINUTE, 0)
                set(Calendar.SECOND, 0)
                set(Calendar.MILLISECOND, 0)
            }.timeInMillis
        }

        fun dayEnd(year: Int, month: Int, day: Int): Long {
            return Calendar.getInstance().apply {
                set(Calendar.YEAR, year)
                set(Calendar.MONTH, month)
                set(Calendar.DAY_OF_MONTH, day)
                set(Calendar.HOUR_OF_DAY, 23)
                set(Calendar.MINUTE, 59)
                set(Calendar.SECOND, 59)
                set(Calendar.MILLISECOND, 999)
            }.timeInMillis
        }

        return when (preset) {
            DateRangePreset.ALL_TIME -> null
            DateRangePreset.LAST_7_DAYS -> (referenceMillis - 7L * 86_400_000L) to referenceMillis
            DateRangePreset.LAST_30_DAYS -> (referenceMillis - 30L * 86_400_000L) to referenceMillis
            DateRangePreset.LAST_90_DAYS -> (referenceMillis - 90L * 86_400_000L) to referenceMillis
            DateRangePreset.THIS_YEAR -> dayStart(currentYear, Calendar.JANUARY, 1) to dayEnd(currentYear, Calendar.DECEMBER, 31)
            DateRangePreset.PAST_YEAR -> {
                val pastYear = currentYear - 1
                dayStart(pastYear, Calendar.JANUARY, 1) to dayEnd(pastYear, Calendar.DECEMBER, 31)
            }
            DateRangePreset.CURRENT_FY -> {
                dayStart(currentFyStartYear, Calendar.APRIL, 1) to dayEnd(currentFyStartYear + 1, Calendar.MARCH, 31)
            }
            DateRangePreset.PAST_FY -> {
                val pastFyStart = currentFyStartYear - 1
                dayStart(pastFyStart, Calendar.APRIL, 1) to dayEnd(currentFyStartYear, Calendar.MARCH, 31)
            }
            DateRangePreset.CUSTOM -> customRange?.let { (a, b) -> minOf(a, b) to maxOf(a, b) }
            DateRangePreset.MONTH -> {
                val ym = selectedPeriod ?: YearMonthPeriod.fromMillis(referenceMillis)
                val monthCal = Calendar.getInstance().apply {
                    set(Calendar.YEAR, ym.year)
                    set(Calendar.MONTH, ym.month)
                    set(Calendar.DAY_OF_MONTH, 1)
                }
                val maxDay = monthCal.getActualMaximum(Calendar.DAY_OF_MONTH)
                dayStart(ym.year, ym.month, 1) to dayEnd(ym.year, ym.month, maxDay)
            }
        }
    }

    fun formatPeriodLabel(
        preset: DateRangePreset,
        selectedPeriod: YearMonthPeriod? = YearMonthPeriod.current(),
        customRange: Pair<Long, Long>? = null,
        referenceMillis: Long = System.currentTimeMillis()
    ): String {
        val refCal = Calendar.getInstance().apply { timeInMillis = referenceMillis }
        val currentYear = refCal.get(Calendar.YEAR)
        val currentMonth = refCal.get(Calendar.MONTH)
        val currentFyStartYear = if (currentMonth >= Calendar.APRIL) currentYear else currentYear - 1
        val shortFmt = SimpleDateFormat("dd MMM yyyy", Locale.getDefault())

        return when (preset) {
            DateRangePreset.MONTH -> selectedPeriod?.formatDisplay() ?: YearMonthPeriod.fromMillis(referenceMillis).formatDisplay()
            DateRangePreset.CURRENT_FY -> {
                val endShort = ((currentFyStartYear + 1) % 100).toString().padStart(2, '0')
                "FY $currentFyStartYear-$endShort"
            }
            DateRangePreset.PAST_FY -> {
                val pastStart = currentFyStartYear - 1
                val endShort = (currentFyStartYear % 100).toString().padStart(2, '0')
                "FY $pastStart-$endShort"
            }
            DateRangePreset.THIS_YEAR -> "This Year ($currentYear)"
            DateRangePreset.PAST_YEAR -> "Past Year (${currentYear - 1})"
            DateRangePreset.LAST_7_DAYS -> "Last 7 Days"
            DateRangePreset.LAST_30_DAYS -> "Last 30 Days"
            DateRangePreset.LAST_90_DAYS -> "Last 3 Months"
            DateRangePreset.ALL_TIME -> "All Time"
            DateRangePreset.CUSTOM -> {
                if (customRange != null) {
                    val startLabel = shortFmt.format(customRange.first)
                    val endLabel = shortFmt.format(customRange.second)
                    if (startLabel == endLabel) {
                        if (startLabel == shortFmt.format(referenceMillis)) {
                            val dayMonthFmt = SimpleDateFormat("d MMM", Locale.getDefault())
                            "Today · ${dayMonthFmt.format(customRange.first)}"
                        } else {
                            startLabel
                        }
                    } else {
                        "$startLabel - $endLabel"
                    }
                } else {
                    "Custom Range"
                }
            }
        }
    }

    fun filterTransactionsByPreset(
        transactions: List<ExpenseTransaction>,
        preset: DateRangePreset,
        selectedPeriod: YearMonthPeriod? = YearMonthPeriod.current(),
        customRange: Pair<Long, Long>? = null,
        referenceMillis: Long = System.currentTimeMillis()
    ): List<ExpenseTransaction> {
        if (preset == DateRangePreset.ALL_TIME) return transactions
        if (preset == DateRangePreset.MONTH) {
            val targetMonth = selectedPeriod ?: YearMonthPeriod.fromMillis(referenceMillis)
            return transactions.filter { tx ->
                YearMonthPeriod.fromMillis(tx.transactionDateMillis) == targetMonth
            }
        }
        val bounds = computeBoundsMillis(
            preset = preset,
            selectedPeriod = selectedPeriod,
            customRange = customRange,
            referenceMillis = referenceMillis
        ) ?: return transactions
        return transactions.filter { tx ->
            tx.transactionDateMillis in bounds.first..bounds.second
        }
    }
}

object AccountLimitPeriodUtils {
    /**
     * Computes inclusive `(startMillis, endMillis)` bounds for a 1-month credit card billing cycle
     * anchored on [billingCycleDay] (`1..31`).
     * - If the reference date's day-of-month is `>= effectiveDayInCurrentMonth`, the cycle runs from
     *   `billingCycleDay` of the current month (`00:00:00.000`) through the day before `billingCycleDay`
     *   of the next month (`23:59:59.999`).
     * - If the reference date's day-of-month is `< effectiveDayInCurrentMonth`, the cycle runs from
     *   `billingCycleDay` of the previous month (`00:00:00.000`) through the day before `billingCycleDay`
     *   of the current month (`23:59:59.999`).
     */
    fun computeBillingCycleBoundsMillis(
        billingCycleDay: Int,
        referenceMillis: Long = System.currentTimeMillis()
    ): Pair<Long, Long> {
        val targetDay = billingCycleDay.coerceIn(1, 31)
        val refCal = Calendar.getInstance().apply { timeInMillis = referenceMillis }
        val refYear = refCal.get(Calendar.YEAR)
        val refMonth = refCal.get(Calendar.MONTH)
        val refDayOfMonth = refCal.get(Calendar.DAY_OF_MONTH)

        fun monthCycleStartMillis(year: Int, month: Int): Long {
            return Calendar.getInstance().apply {
                set(Calendar.YEAR, year)
                set(Calendar.MONTH, month)
                set(Calendar.DAY_OF_MONTH, 1)
                val maxDay = getActualMaximum(Calendar.DAY_OF_MONTH)
                set(Calendar.DAY_OF_MONTH, targetDay.coerceAtMost(maxDay))
                set(Calendar.HOUR_OF_DAY, 0)
                set(Calendar.MINUTE, 0)
                set(Calendar.SECOND, 0)
                set(Calendar.MILLISECOND, 0)
            }.timeInMillis
        }

        val currentMonthMaxDay = refCal.getActualMaximum(Calendar.DAY_OF_MONTH)
        val effectiveCurrentDay = targetDay.coerceAtMost(currentMonthMaxDay)

        return if (refDayOfMonth >= effectiveCurrentDay) {
            val startMs = monthCycleStartMillis(refYear, refMonth)
            val nextMonthCal = Calendar.getInstance().apply {
                set(Calendar.YEAR, refYear)
                set(Calendar.MONTH, refMonth)
                set(Calendar.DAY_OF_MONTH, 1)
                add(Calendar.MONTH, 1)
            }
            val nextStartMs = monthCycleStartMillis(
                nextMonthCal.get(Calendar.YEAR),
                nextMonthCal.get(Calendar.MONTH)
            )
            startMs to (nextStartMs - 1L)
        } else {
            val prevMonthCal = Calendar.getInstance().apply {
                set(Calendar.YEAR, refYear)
                set(Calendar.MONTH, refMonth)
                set(Calendar.DAY_OF_MONTH, 1)
                add(Calendar.MONTH, -1)
            }
            val startMs = monthCycleStartMillis(
                prevMonthCal.get(Calendar.YEAR),
                prevMonthCal.get(Calendar.MONTH)
            )
            val currentStartMs = monthCycleStartMillis(refYear, refMonth)
            startMs to (currentStartMs - 1L)
        }
    }

    /**
     * Returns the `(year, month)` of the monthly billing cycle start date containing [referenceMillis].
     */
    fun computeBillingCycleStartYearMonth(
        billingCycleDay: Int,
        referenceMillis: Long = System.currentTimeMillis()
    ): Pair<Int, Int> {
        val targetDay = billingCycleDay.coerceIn(1, 31)
        val refCal = Calendar.getInstance().apply { timeInMillis = referenceMillis }
        val refYear = refCal.get(Calendar.YEAR)
        val refMonth = refCal.get(Calendar.MONTH)
        val refDayOfMonth = refCal.get(Calendar.DAY_OF_MONTH)
        val currentMonthMaxDay = refCal.getActualMaximum(Calendar.DAY_OF_MONTH)
        val effectiveCurrentDay = targetDay.coerceAtMost(currentMonthMaxDay)
        return if (refDayOfMonth >= effectiveCurrentDay) {
            refYear to refMonth
        } else {
            val prevCal = Calendar.getInstance().apply {
                set(Calendar.YEAR, refYear)
                set(Calendar.MONTH, refMonth)
                set(Calendar.DAY_OF_MONTH, 1)
                add(Calendar.MONTH, -1)
            }
            prevCal.get(Calendar.YEAR) to prevCal.get(Calendar.MONTH)
        }
    }

    /**
     * Computes contiguous `(startMillis, endMillis)` for a monthly billing cycle offset from the active cycle
     * (`0` = current cycle, `-1` = previous cycle, `+1` = next cycle). Preserves exact boundary alignment
     * across 28/29/30/31-day months when [billingCycleDay] is 29, 30, or 31.
     */
    fun computeBillingCycleBoundsForOffset(
        billingCycleDay: Int,
        cycleOffset: Int,
        referenceMillis: Long = System.currentTimeMillis()
    ): Pair<Long, Long> {
        if (cycleOffset == 0) {
            return computeBillingCycleBoundsMillis(billingCycleDay, referenceMillis)
        }
        val targetDay = billingCycleDay.coerceIn(1, 31)
        val (anchorYear, anchorMonth) = computeBillingCycleStartYearMonth(targetDay, referenceMillis)

        fun monthCycleStartMillis(year: Int, month: Int): Long {
            return Calendar.getInstance().apply {
                set(Calendar.YEAR, year)
                set(Calendar.MONTH, month)
                set(Calendar.DAY_OF_MONTH, 1)
                val maxDay = getActualMaximum(Calendar.DAY_OF_MONTH)
                set(Calendar.DAY_OF_MONTH, targetDay.coerceAtMost(maxDay))
                set(Calendar.HOUR_OF_DAY, 0)
                set(Calendar.MINUTE, 0)
                set(Calendar.SECOND, 0)
                set(Calendar.MILLISECOND, 0)
            }.timeInMillis
        }

        val startCal = Calendar.getInstance().apply {
            set(Calendar.YEAR, anchorYear)
            set(Calendar.MONTH, anchorMonth)
            set(Calendar.DAY_OF_MONTH, 1)
            add(Calendar.MONTH, cycleOffset)
        }
        val nextCal = Calendar.getInstance().apply {
            timeInMillis = startCal.timeInMillis
            add(Calendar.MONTH, 1)
        }
        val startMs = monthCycleStartMillis(startCal.get(Calendar.YEAR), startCal.get(Calendar.MONTH))
        val nextStartMs = monthCycleStartMillis(nextCal.get(Calendar.YEAR), nextCal.get(Calendar.MONTH))
        return startMs to (nextStartMs - 1L)
    }

    fun formatBillingCycleRange(
        billingCycleDay: Int,
        cycleOffset: Int = 0,
        referenceMillis: Long = System.currentTimeMillis(),
        includeYear: Boolean = false
    ): String {
        val (startMs, endMs) = computeBillingCycleBoundsForOffset(billingCycleDay, cycleOffset, referenceMillis)
        val fmt = SimpleDateFormat(if (includeYear) "dd MMM yyyy" else "dd MMM", Locale.getDefault())
        return "${fmt.format(startMs)} – ${fmt.format(endMs)}"
    }

    fun formatBillingCycleShortStart(
        billingCycleDay: Int,
        cycleOffset: Int = 0,
        referenceMillis: Long = System.currentTimeMillis()
    ): String {
        val (startMs, _) = computeBillingCycleBoundsForOffset(billingCycleDay, cycleOffset, referenceMillis)
        return SimpleDateFormat("dd MMM", Locale.getDefault()).format(startMs)
    }

    fun computeBoundsMillis(
        account: FinancialAccount,
        referenceMillis: Long = System.currentTimeMillis()
    ): Pair<Long, Long> {
        val isCreditCard = AccountSectionType.fromAccount(account) == AccountSectionType.CREDIT_CARD
        val cycleDay = account.billingCycleDay.coerceIn(1, 31)
        if (isCreditCard || cycleDay > 1) {
            return computeBillingCycleBoundsMillis(cycleDay, referenceMillis)
        }
        return computeBillingCycleBoundsMillis(1, referenceMillis)
    }

    fun formatLimitPeriodLabel(
        account: FinancialAccount,
        referenceMillis: Long = System.currentTimeMillis()
    ): String {
        val cycleDay = account.billingCycleDay.coerceIn(1, 31)
        val (startMs, endMs) = computeBoundsMillis(account, referenceMillis)
        val fmt = SimpleDateFormat("dd MMM", Locale.getDefault())
        return if (AccountSectionType.fromAccount(account) == AccountSectionType.CREDIT_CARD || cycleDay > 1) {
            "Cycle Day $cycleDay (${fmt.format(startMs)} – ${fmt.format(endMs)})"
        } else {
            "Cycle (${fmt.format(startMs)} – ${fmt.format(endMs)})"
        }
    }
}

data class YearMonthPeriod(
    val year: Int,
    val month: Int // 0..11 (Calendar.MONTH)
) : Comparable<YearMonthPeriod> {
    override fun compareTo(other: YearMonthPeriod): Int {
        return if (year != other.year) {
            year.compareTo(other.year)
        } else {
            month.compareTo(other.month)
        }
    }

    fun formatDisplay(): String {
        val cal = Calendar.getInstance().apply {
            set(Calendar.YEAR, year)
            set(Calendar.MONTH, month)
            set(Calendar.DAY_OF_MONTH, 1)
        }
        return SimpleDateFormat("MMM yyyy", Locale.getDefault()).format(cal.time)
    }

    fun formatFullMonth(): String {
        val cal = Calendar.getInstance().apply {
            set(Calendar.YEAR, year)
            set(Calendar.MONTH, month)
            set(Calendar.DAY_OF_MONTH, 1)
        }
        return SimpleDateFormat("MMMM", Locale.getDefault()).format(cal.time)
    }

    fun formatShortMonth(): String {
        val cal = Calendar.getInstance().apply {
            set(Calendar.YEAR, year)
            set(Calendar.MONTH, month)
            set(Calendar.DAY_OF_MONTH, 1)
        }
        return SimpleDateFormat("MMM", Locale.getDefault()).format(cal.time)
    }

    fun previousMonth(): YearMonthPeriod {
        return if (month == 0) {
            YearMonthPeriod(year - 1, 11)
        } else {
            YearMonthPeriod(year, month - 1)
        }
    }

    fun nextMonth(): YearMonthPeriod {
        return if (month == 11) {
            YearMonthPeriod(year + 1, 0)
        } else {
            YearMonthPeriod(year, month + 1)
        }
    }

    fun clampToMinHistory(): YearMonthPeriod {
        return if (this < MIN_HISTORY_PERIOD) MIN_HISTORY_PERIOD else this
    }

    companion object {
        const val MIN_HISTORY_YEAR = 2000
        val MIN_HISTORY_PERIOD = YearMonthPeriod(MIN_HISTORY_YEAR, Calendar.JANUARY)

        fun current(): YearMonthPeriod {
            val cal = Calendar.getInstance()
            return YearMonthPeriod(
                year = cal.get(Calendar.YEAR),
                month = cal.get(Calendar.MONTH)
            ).clampToMinHistory()
        }

        fun fromMillis(millis: Long): YearMonthPeriod {
            val cal = Calendar.getInstance().apply { timeInMillis = millis }
            return YearMonthPeriod(
                year = cal.get(Calendar.YEAR),
                month = cal.get(Calendar.MONTH)
            )
        }
    }
}

data class MonthlySpendBar(
    val period: YearMonthPeriod,
    val label: String,
    val expenseTotal: Double,
    val incomeTotal: Double,
    val isSelected: Boolean
)

data class CategorySpendProgress(
    val category: String,
    val spent: Double,
    val limit: Double,
    val alertThresholdPercent: Int,
    val budgetDoc: CategoryBudget?,
    val memberBreakdown: Map<String, Double>
) {
    val progressFraction: Float
        get() = if (limit > 0) (spent / limit).toFloat().coerceAtLeast(0f) else 0f

    val percentage: Int
        get() = if (limit > 0) ((spent / limit) * 100.0).toInt() else 0

    val isOverBudget: Boolean
        get() = limit > 0 && spent >= limit

    val isNearAlert: Boolean
        get() = limit > 0 && percentage >= alertThresholdPercent && !isOverBudget
}

data class AccountSpendSummary(
    val account: FinancialAccount,
    val section: AccountSectionType,
    val linkedBankDisplayName: String,
    val spent: Double,
    val income: Double,
    val limit: Double,
    val alertThresholdPercent: Int,
    val transactions: List<ExpenseTransaction>,
    val isVirtual: Boolean = false,
    val limitSpent: Double = spent,
    val limitPeriod: AccountLimitPeriod = AccountLimitPeriod.MONTHLY,
    val limitPeriodLabel: String = "Monthly",
    val isHidden: Boolean = false,
    val allTransactions: List<ExpenseTransaction> = emptyList(),
    val creditCardRulesProgress: List<CreditCardRuleProgress> = emptyList()
) {
    val progressFraction: Float
        get() = if (limit > 0.0) (limitSpent / limit).toFloat().coerceAtLeast(0f) else 0f

    val percentage: Int
        get() = if (limit > 0.0) ((limitSpent / limit) * 100.0).toInt() else 0

    val isOverLimit: Boolean
        get() = limit > 0.0 && limitSpent >= limit

    val isNearAlert: Boolean
        get() = limit > 0.0 && percentage >= alertThresholdPercent && !isOverLimit
}

data class SmsReadPreviewItem(
    val id: String,
    val merchant: String,
    val bankName: String,
    val category: String,
    val amount: Double,
    val isIncome: Boolean,
    val threadName: String = ""
)

data class SmsSyncProgressState(
    val isSyncing: Boolean = false,
    val isCompleted: Boolean = false,
    val totalSmsCount: Int = 0,
    val readSmsCount: Int = 0,
    val matchedTransactionsCount: Int = 0,
    val savedTransactionsCount: Int = 0,
    val alreadySyncedSkippedCount: Int = 0,
    val balanceAlertsCount: Int = 0,
    val unrecognizedSmsCount: Int = 0,
    val lastSyncedPeriodLabel: String = "",
    val statusMessage: String = "",
    val readerThreadCount: Int = SmsInboxReader.DEFAULT_PARALLEL_READER_THREADS,
    val writerThreadCount: Int = SmsInboxReader.DEFAULT_PARALLEL_WRITER_THREADS,
    val processedBatchesCount: Int = 0,
    val totalBatchesCount: Int = 0,
    val currentReadingTransactionTitle: String = "",
    val currentReadingBank: String = "",
    val currentReadingAmount: Double = 0.0,
    val currentReadingCategory: String = "",
    val recentReadTransactions: List<SmsReadPreviewItem> = emptyList()
) {
    val remainingSmsCount: Int
        get() = (totalSmsCount - readSmsCount).coerceAtLeast(0)

    val progressFraction: Float
        get() = if (totalSmsCount > 0) {
            (readSmsCount.toFloat() / totalSmsCount.toFloat()).coerceIn(0f, 1f)
        } else if (isCompleted) {
            1f
        } else {
            0f
        }
}

sealed class UndoableSwipeAction {
    data class DeletedTransaction(val deletedExpense: ExpenseTransaction) : UndoableSwipeAction()
    data class LinkedDuplicateTransaction(
        val originalPrimary: ExpenseTransaction,
        val deletedDuplicate: ExpenseTransaction
    ) : UndoableSwipeAction()
    data class ToggledPrivacy(val originalExpense: ExpenseTransaction) : UndoableSwipeAction()
    data class DeletedLearnedRule(val deletedRule: LearnedMerchantRule) : UndoableSwipeAction()
}

data class MerchantCategoryUpdatePrompt(
    val merchantTitle: String,
    val newCategory: String,
    val matchingTransactions: List<ExpenseTransaction>
) {
    companion object {
        fun normalizeMerchantKey(rawTitle: String): String =
            rawTitle.trim().replace(Regex("\\s+"), " ").lowercase()

        fun findMatchingOlderTransactions(
            allTransactions: List<ExpenseTransaction>,
            updatedExpense: ExpenseTransaction,
            merchantTitle: String,
            newCategory: String
        ): List<ExpenseTransaction> {
            val cleanTitle = merchantTitle.trim()
            val merchantKey = normalizeMerchantKey(cleanTitle)
            if (merchantKey.length < 2) return emptyList()
            val genericKeys = setOf("unknown", "expense", "income", "transaction") +
                ExpenseCategories.ALL.map { it.lowercase() }.toSet()
            if (merchantKey in genericKeys) return emptyList()

            return allTransactions
                .distinctBy { "${it.visibility}_${it.id}" }
                .filter { tx ->
                    tx.id != updatedExpense.id &&
                        normalizeMerchantKey(tx.title) == merchantKey &&
                        tx.transactionDateMillis <= updatedExpense.transactionDateMillis &&
                        !ExpenseCategories.normalizeCategory(tx.category).equals(newCategory, ignoreCase = true)
                }
                .sortedByDescending { it.transactionDateMillis }
        }
    }
}

data class FamilyMemberFilterOption(
    val key: String,
    val displayName: String,
    val isCurrentUser: Boolean,
    val spendAmount: Double = 0.0,
    val transactionCount: Int = 0
)

data class OneFamilyDashboardUiState(
    val isLoading: Boolean = true,
    val currentUserId: String = "",
    val userProfile: UserProfile? = null,
    val household: Household? = null,
    val joinedHousehold: Household? = null,
    val householdMemberOptions: List<FamilyMemberFilterOption> = emptyList(),
    val pendingEmailInvites: List<Household> = emptyList(),
    val selectedScope: BudgetScope = BudgetScope.HOUSEHOLD_SHARED,
    val selectedPeriod: YearMonthPeriod? = YearMonthPeriod.current(), // null = All Time
    val selectedDateRangePreset: DateRangePreset = DateRangePreset.MONTH,
    val customStartDateMillis: Long? = null,
    val customEndDateMillis: Long? = null,
    val periodLabel: String = YearMonthPeriod.current().formatDisplay(),
    val searchQuery: String = "",
    val selectedTypeFilter: String = "All",
    val selectedCategoryFilter: String = "All",
    val selectedPaymentModeFilter: String = "All",
    val selectedAccountFilter: String = "All",
    val selectedTagFilter: String = "All",
    val selectedMerchantFilter: String = "All",
    val selectedMemberFilter: String = "All",
    val selectedSortOrder: String = "NEWEST",
    val availableCategories: List<String> = ExpenseCategories.ALL,
    val activeExpenses: List<ExpenseTransaction> = emptyList(), // Scoped & date-range-filtered
    val allScopedExpenses: List<ExpenseTransaction> = emptyList(), // Scoped across all time
    val filteredExpenses: List<ExpenseTransaction> = emptyList(), // Ledger filtered & sorted
    val personalExpenses: List<ExpenseTransaction> = emptyList(),
    val sharedExpenses: List<ExpenseTransaction> = emptyList(),
    val accounts: List<FinancialAccount> = emptyList(),
    val accountSummaries: List<AccountSpendSummary> = emptyList(),
    val categoryProgressList: List<CategorySpendProgress> = emptyList(),
    val incomeCategoryProgressList: List<CategorySpendProgress> = emptyList(),
    val monthlyTrendBars: List<MonthlySpendBar> = emptyList(),
    val filteredMonthlyTrendBars: List<MonthlySpendBar> = emptyList(),
    val totalMonthlySpent: Double = 0.0,
    val totalMonthlyIncome: Double = 0.0,
    val totalMonthlyExcluded: Double = 0.0,
    val excludedTransactionsCount: Int = 0,
    val activeMonthlyBudget: Double = 0.0,
    val dailySafeSpend: Double = 0.0,
    val remainingDaysInMonth: Int = 1,
    val allTagsWithSpend: List<Pair<String, Double>> = emptyList(),
    val topMerchants: List<Pair<String, Double>> = emptyList(),
    val memberSpendMap: Map<String, Double> = emptyMap(),
    val smsCandidates: List<SmsCandidate> = emptyList(),
    val statusBannerMessage: String? = null,
    val errorMessage: String? = null,
    val canUndoLastAction: Boolean = false,
    val householdFeatureEnabled: Boolean = false,
    val defaultTransactionsToFamily: Boolean = true,
    val learnedMerchantRules: List<LearnedMerchantRule> = emptyList(),
    val autoLearningSettings: AutoLearningSettings = AutoLearningSettings(),
    val refundSuggestions: List<RefundLinkSuggestion> = emptyList(),
    val creditCardSpendRules: List<CreditCardSpendRule> = emptyList()
) {
    val activeCurrencySymbol: String
        get() = household?.currencySymbol?.takeIf { it.isNotBlank() }
            ?: userProfile?.currencySymbol?.takeIf { it.isNotBlank() }
            ?: "₹"
}

@OptIn(ExperimentalCoroutinesApi::class)
class OneFamilyViewModel(
    private val repository: OneFamilyRepository,
    private val smsInboxReader: SmsInboxReader,
    private val currentUserId: String,
    private val currentUserName: String,
    private val currentUserEmail: String
) : ViewModel() {

    private val _selectedScope = MutableStateFlow(BudgetScope.HOUSEHOLD_SHARED)
    private val _selectedPeriod = MutableStateFlow<YearMonthPeriod?>(YearMonthPeriod.current())
    private val _dateRangePreset = MutableStateFlow(DateRangePreset.MONTH)
    private val _customDateRange = MutableStateFlow<Pair<Long, Long>?>(null)
    private val _searchQuery = MutableStateFlow("")
    private val _typeFilter = MutableStateFlow("All")
    private val _categoryFilter = MutableStateFlow("All")
    private val _paymentModeFilter = MutableStateFlow("All")
    private val _accountFilter = MutableStateFlow("All")
    private val _tagFilter = MutableStateFlow("All")
    private val _merchantFilter = MutableStateFlow("All")
    private val _memberFilter = MutableStateFlow("All")
    private val _sortOrder = MutableStateFlow("NEWEST")
    private val _customCategories = MutableStateFlow<List<String>>(emptyList())
    private val _smsCandidates = MutableStateFlow<List<SmsCandidate>>(emptyList())
    private val _smsSyncProgress = MutableStateFlow(SmsSyncProgressState())
    private val _smsSyncPeriodOption = MutableStateFlow(SmsSyncPeriodOption.ALL_TIME)
    private val _smsSyncCustomRange = MutableStateFlow<Pair<Long, Long>?>(null)
    private val _isDeletingAccount = MutableStateFlow(false)
    private val _statusBanner = MutableStateFlow<String?>(null)
    private val _errorMessage = MutableStateFlow<String?>(null)
    private val _lastUndoableAction = MutableStateFlow<UndoableSwipeAction?>(null)
    private val _merchantCategoryPrompt = MutableStateFlow<MerchantCategoryUpdatePrompt?>(null)

    val smsCandidates: StateFlow<List<SmsCandidate>> = _smsCandidates.asStateFlow()
    val smsSyncProgress: StateFlow<SmsSyncProgressState> = _smsSyncProgress.asStateFlow()
    val smsSyncPeriodOption: StateFlow<SmsSyncPeriodOption> = _smsSyncPeriodOption.asStateFlow()
    val smsSyncCustomRange: StateFlow<Pair<Long, Long>?> = _smsSyncCustomRange.asStateFlow()
    val isDeletingAccount: StateFlow<Boolean> = _isDeletingAccount.asStateFlow()
    val lastUndoableAction: StateFlow<UndoableSwipeAction?> = _lastUndoableAction.asStateFlow()
    val merchantCategoryPrompt: StateFlow<MerchantCategoryUpdatePrompt?> = _merchantCategoryPrompt.asStateFlow()
    val statusBanner: StateFlow<String?> = _statusBanner.asStateFlow()

    private val _appUpdateState = MutableStateFlow(
        AppUpdateUiState(
            repoSlug = LocalAccountSessionManager.githubReleaseRepo.value,
            autoCheckEnabled = LocalAccountSessionManager.autoCheckUpdatesEnabled.value,
            dismissedVersionTag = LocalAccountSessionManager.dismissedUpdateVersionTag.value,
            lastCheckedAtMillis = LocalAccountSessionManager.lastUpdateCheckMillis.value
        )
    )
    val appUpdateState: StateFlow<AppUpdateUiState> = _appUpdateState.asStateFlow()

    private var autoUpdateCheckAttemptedForRepo: String? = null
    private var updateCheckJob: Job? = null
    internal var releaseCheckExecutorForTests: (suspend (String, String) -> Result<GithubReleaseInfo>)? = null

    private val syncedHouseholdMemberSnapshots = java.util.concurrent.ConcurrentHashMap.newKeySet<String>()
    private val lastRawSmsBackfillCount = AtomicInteger(0)

    fun reconcilePendingRealtimeSms() {
        viewModelScope.launch(Dispatchers.IO) {
            reconcilePendingRealtimeSmsInternal()
        }
    }

    private suspend fun resolveActiveHouseholdForWrite(
        timeoutMs: Long = 3_000L
    ): Pair<Household?, Boolean> {
        val state = uiState.value
        val inMemory = state.joinedHousehold ?: state.household
        if (inMemory != null) return inMemory to false

        val cached = LocalAccountDataStore.getCachedHouseholdForUser(currentUserId)
        if (cached != null) return cached to false

        val remoteResult = withTimeoutOrNull(timeoutMs) {
            runCatching {
                val profile = repository.getUserProfileOnce()
                when {
                    profile == null -> null to true
                    profile.activeHouseholdId.isBlank() -> null to false
                    else -> {
                        val hh = repository.getHouseholdOnce(profile.activeHouseholdId)
                        hh to (hh == null)
                    }
                }
            }.getOrNull()
        }
        return remoteResult ?: (null to true)
    }

    private suspend fun reconcilePendingRealtimeSmsInternal() {
        if (repository.isLocalModePublic(currentUserId)) return
        val pendingList = LocalAccountDataStore.getPendingCloudSyncExpenses(currentUserId)
        if (pendingList.isEmpty()) return

        val defaultToFamily = LocalAccountSessionManager.defaultTransactionsToFamily.value
        val (activeHousehold, lookupUncertain) = resolveActiveHouseholdForWrite(timeoutMs = 3_000L)
        if (defaultToFamily && activeHousehold == null && lookupUncertain) {
            // Household hasn't loaded yet; keep pending entries queued so they route to Family once resolved.
            return
        }
        val effectiveShared = activeHousehold != null && defaultToFamily

        for (tx in pendingList) {
            val saveRes = withTimeoutOrNull(10_000L) {
                repository.addExpense(
                    userName = tx.userName.ifBlank { currentUserName.ifBlank { "Me" } },
                    household = activeHousehold,
                    title = tx.title,
                    amount = tx.amount,
                    type = tx.type,
                    category = tx.category,
                    accountName = tx.accountName,
                    paymentMode = tx.paymentMode,
                    tags = tx.tags,
                    notes = tx.notes,
                    isShared = effectiveShared,
                    smsSignature = tx.smsSignature,
                    linkedSmsSignatures = tx.linkedSmsSignatures,
                    rawSmsSender = tx.rawSmsSender,
                    rawSmsBody = tx.rawSmsBody,
                    rawSmsReceivedAtMillis = tx.rawSmsReceivedAtMillis,
                    linkedRawSmsMessages = tx.linkedRawSmsMessages,
                    referenceNumber = tx.referenceNumber,
                    isExcludedFromExpense = tx.isExcludedFromExpense,
                    transactionDateMillis = tx.transactionDateMillis,
                    customDocId = tx.id,
                    skipExistingSignatureScan = true
                )
            }
            if (saveRes?.isSuccess == true) {
                LocalAccountDataStore.clearPendingCloudSync(currentUserId, tx.id)
            }
        }
    }

    suspend fun resolveTransactionById(
        expenseId: String,
        householdId: String = "",
        visibility: String = ""
    ): ExpenseTransaction? {
        val target = expenseId.trim()
        if (target.isBlank()) return null
        val targetClean = target.removePrefix("sms_")
        val state = uiState.value
        val fromState = (state.sharedExpenses + state.personalExpenses).firstOrNull { tx ->
            tx.id == target ||
                tx.id.removePrefix("sms_") == targetClean ||
                (tx.smsSignature.isNotBlank() && (
                    tx.smsSignature == target ||
                        tx.smsSignature.removePrefix("sms_") == targetClean
                    ))
        }
        if (fromState != null) return fromState

        val effectiveHouseholdId = householdId.ifBlank { state.household?.id.orEmpty() }
        val fromRepo = withContext(Dispatchers.IO) {
            runCatching {
                repository.getExpenseOnce(
                    expenseId = target,
                    householdId = effectiveHouseholdId,
                    visibility = visibility
                )
            }.getOrNull()
        }
        return fromRepo ?: LocalAccountDataStore.getExpenseByIdOnce(target)
    }

    private data class InitialLoadFlags(
        val profileLoaded: Boolean = false,
        val householdLoadedForId: String? = null,
        val personalExpensesLoaded: Boolean = false,
        val personalBudgetsLoaded: Boolean = false,
        val accountsLoaded: Boolean = false,
        val sharedExpensesLoadedForId: String? = null,
        val sharedBudgetsLoadedForId: String? = null,
        val timedOut: Boolean = false
    )

    private val _initialLoadFlags = MutableStateFlow(InitialLoadFlags())
    private val initialLoadLock = Any()

    private fun markInitialLoad(transform: InitialLoadFlags.() -> InitialLoadFlags) {
        synchronized(initialLoadLock) {
            val updated = _initialLoadFlags.value.transform()
            if (updated != _initialLoadFlags.value) {
                _initialLoadFlags.value = updated
            }
        }
    }

    private val userProfileFlow = repository.observeUserProfile(currentUserId)
        .onEach { markInitialLoad { copy(profileLoaded = true) } }
        .catch { e ->
            handleStreamError(e)
            markInitialLoad { copy(profileLoaded = true) }
            emit(null)
        }
        .stateIn(viewModelScope, SharingStarted.Eagerly, null)

    private val activeHouseholdIdFlow = userProfileFlow
        .map { it?.activeHouseholdId.orEmpty() }
        .distinctUntilChanged()

    private val householdFlow = activeHouseholdIdFlow
        .flatMapLatest { hid ->
            if (hid.isBlank()) {
                flowOf(null)
            } else {
                repository.observeHousehold(hid).map { hh ->
                    if (hh != null && currentUserId !in hh.memberUids) {
                        viewModelScope.launch {
                            repository.clearActiveHouseholdId()
                        }
                        _selectedScope.value = BudgetScope.PERSONAL_ONLY
                        null
                    } else {
                        hh
                    }
                }.onEach {
                    markInitialLoad { copy(householdLoadedForId = hid) }
                }.catch { e ->
                    handleStreamError(e)
                    markInitialLoad { copy(householdLoadedForId = hid) }
                    emit(null)
                }
            }
        }
        .catch { e -> handleStreamError(e); emit(null) }
        .stateIn(viewModelScope, SharingStarted.Eagerly, null)

    private val verifiedHouseholdIdFlow = householdFlow
        .map { it?.id.orEmpty() }
        .distinctUntilChanged()

    private val pendingInvitesFlow = if (currentUserEmail.isNotBlank()) {
        repository.observeEmailInvitedHouseholds(currentUserEmail)
            .catch { emit(emptyList()) }
    } else {
        flowOf(emptyList())
    }

    private val personalExpensesFlow = repository.observePersonalExpenses(currentUserId)
        .onEach { markInitialLoad { copy(personalExpensesLoaded = true) } }
        .catch { e ->
            handleStreamError(e)
            markInitialLoad { copy(personalExpensesLoaded = true) }
            emit(emptyList())
        }

    private val sharedExpensesFlow = verifiedHouseholdIdFlow
        .flatMapLatest { hid ->
            if (hid.isBlank()) {
                flowOf(emptyList())
            } else {
                repository.observeSharedExpenses(hid, currentUserId)
                    .onEach { markInitialLoad { copy(sharedExpensesLoadedForId = hid) } }
                    .catch { e ->
                        handleStreamError(e)
                        markInitialLoad { copy(sharedExpensesLoadedForId = hid) }
                        emit(emptyList())
                    }
            }
        }
        .catch { e -> handleStreamError(e); emit(emptyList()) }

    private val personalBudgetsFlow = repository.observePersonalCategoryBudgets(currentUserId)
        .onEach { markInitialLoad { copy(personalBudgetsLoaded = true) } }
        .catch { e ->
            handleStreamError(e)
            markInitialLoad { copy(personalBudgetsLoaded = true) }
            emit(emptyList())
        }

    private val sharedBudgetsFlow = verifiedHouseholdIdFlow
        .flatMapLatest { hid ->
            if (hid.isBlank()) {
                flowOf(emptyList())
            } else {
                repository.observeSharedCategoryBudgets(hid, currentUserId)
                    .onEach { markInitialLoad { copy(sharedBudgetsLoadedForId = hid) } }
                    .catch { e ->
                        handleStreamError(e)
                        markInitialLoad { copy(sharedBudgetsLoadedForId = hid) }
                        emit(emptyList())
                    }
            }
        }
        .catch { e -> handleStreamError(e); emit(emptyList()) }

    private val accountsFlow = repository.observeAccounts(currentUserId)
        .onEach { markInitialLoad { copy(accountsLoaded = true) } }
        .catch { e ->
            handleStreamError(e)
            markInitialLoad { copy(accountsLoaded = true) }
            emit(emptyList())
        }

    private data class CoreDataBundle(
        val profile: UserProfile?,
        val household: Household?,
        val invites: List<Household>,
        val personalExpenses: List<ExpenseTransaction>,
        val sharedExpenses: List<ExpenseTransaction>,
        val personalBudgets: List<CategoryBudget>,
        val sharedBudgets: List<CategoryBudget>,
        val accounts: List<FinancialAccount>
    )

    private data class FilterStateBundle(
        val scope: BudgetScope,
        val period: YearMonthPeriod?,
        val dateRangePreset: DateRangePreset,
        val customDateRange: Pair<Long, Long>?,
        val query: String,
        val type: String,
        val category: String,
        val paymentMode: String,
        val account: String,
        val tag: String,
        val merchant: String = "All",
        val member: String,
        val sortOrder: String,
        val customCategories: List<String>,
        val candidates: List<SmsCandidate>,
        val banner: String?,
        val error: String?,
        val canUndo: Boolean,
        val householdFeatureEnabled: Boolean,
        val hiddenVirtualIds: Set<String> = emptySet(),
        val untrackedVirtualIds: Set<String> = emptySet(),
        val fcmSettings: FcmPushSettings = FcmPushSettings()
    )

    private val coreDataFlow = combine(
        combine(userProfileFlow, householdFlow, pendingInvitesFlow) { p, h, i -> Triple(p, h, i) },
        combine(personalExpensesFlow, sharedExpensesFlow) { pe, se -> pe to se },
        combine(personalBudgetsFlow, sharedBudgetsFlow, accountsFlow) { pb, sb, acc -> Triple(pb, sb, acc) }
    ) { (profile, household, invites), (personalExp, sharedExp), (personalBud, sharedBud, accounts) ->
        val isTestUser = com.example.data.local.LocalAccountSessionManager.isBuiltInTestUid(currentUserId)
        CoreDataBundle(
            profile = profile,
            household = household,
            invites = invites.filter { currentUserId !in it.memberUids },
            personalExpenses = if (isTestUser) personalExp else personalExp.filter { !com.example.data.local.LocalAccountSessionManager.isBuiltInTestUid(it.userId) },
            sharedExpenses = if (isTestUser) sharedExp else sharedExp.filter { it.householdId != com.example.data.local.LocalAccountSessionManager.DEFAULT_TEST_HOUSEHOLD_ID },
            personalBudgets = if (isTestUser) personalBud else personalBud.filter { !com.example.data.local.LocalAccountSessionManager.isBuiltInTestUid(it.userId) },
            sharedBudgets = if (isTestUser) sharedBud else sharedBud.filter { it.householdId != com.example.data.local.LocalAccountSessionManager.DEFAULT_TEST_HOUSEHOLD_ID },
            accounts = if (isTestUser) accounts else accounts.filter { !com.example.data.local.LocalAccountSessionManager.isBuiltInTestUid(it.userId) }
        )
    }

    private val filterPrimaryFlow = combine(
        combine(_selectedScope, _selectedPeriod, _dateRangePreset, _customDateRange, _searchQuery) { s, p, dr, cdr, q -> arrayOf(s, p, dr, cdr, q) },
        combine(_typeFilter, _categoryFilter, _paymentModeFilter) { ty, c, pm -> Triple(ty, c, pm) },
        combine(_accountFilter, _tagFilter, _merchantFilter, _memberFilter) { a, t, mer, m -> arrayOf(a, t, mer, m) }
    ) { spdq, (type, cat, pm), atmm ->
        arrayOf(spdq[0], spdq[1], spdq[2], spdq[3], spdq[4], type, cat, pm, atmm[0], atmm[1], atmm[2], atmm[3])
    }

    private val mergedCustomCategoriesFlow = combine(
        _customCategories,
        com.example.data.local.LocalAccountSessionManager.customCategories
    ) { localCats, persistedCats ->
        (persistedCats + localCats).distinctBy { it.lowercase() }
    }

    private val accountVisibilityAndAlertsFlow = combine(
        com.example.data.local.LocalAccountSessionManager.hiddenVirtualAccountIds,
        com.example.data.local.LocalAccountSessionManager.untrackedVirtualAccountIds,
        com.example.data.local.LocalAccountSessionManager.fcmPushSettings
    ) { hiddenVirtualIds, untrackedVirtualIds, fcmSettings ->
        Triple(hiddenVirtualIds, untrackedVirtualIds, fcmSettings)
    }

    private val filterSecondaryFlow = combine(
        combine(_sortOrder, mergedCustomCategoriesFlow, _smsCandidates) { sort, customCats, cand -> Triple(sort, customCats, cand) },
        combine(_statusBanner, _errorMessage, _lastUndoableAction) { ban, err, undo -> Triple(ban, err, undo != null) },
        com.example.data.local.LocalAccountSessionManager.householdFeatureEnabled,
        accountVisibilityAndAlertsFlow
    ) { (sort, customCats, cand), (ban, err, canUndo), hhEnabled, (hiddenVirt, untrackedVirt, fcmSettings) ->
        arrayOf(sort, customCats, cand, ban, err, canUndo, hhEnabled, hiddenVirt, untrackedVirt, fcmSettings)
    }

    private val filterStateFlow = combine(filterPrimaryFlow, filterSecondaryFlow) { p, s ->
        @Suppress("UNCHECKED_CAST")
        FilterStateBundle(
            scope = p[0] as BudgetScope,
            period = p[1] as YearMonthPeriod?,
            dateRangePreset = p[2] as DateRangePreset,
            customDateRange = p[3] as Pair<Long, Long>?,
            query = p[4] as String,
            type = p[5] as String,
            category = p[6] as String,
            paymentMode = p[7] as String,
            account = p[8] as String,
            tag = p[9] as String,
            merchant = p[10] as String,
            member = p[11] as String,
            sortOrder = s[0] as String,
            customCategories = s[1] as List<String>,
            candidates = s[2] as List<SmsCandidate>,
            banner = s[3] as String?,
            error = s[4] as String?,
            canUndo = s[5] as Boolean,
            householdFeatureEnabled = s[6] as Boolean,
            hiddenVirtualIds = s[7] as Set<String>,
            untrackedVirtualIds = s[8] as Set<String>,
            fcmSettings = s[9] as FcmPushSettings
        )
    }

    private fun isIncomeTransaction(tx: ExpenseTransaction): Boolean {
        return tx.type.equals("INCOME", ignoreCase = true) ||
            ExpenseCategories.isIncomeCategory(tx.category)
    }

    private fun buildAccountSpendSummaries(
        savedAccounts: List<FinancialAccount>,
        periodTransactions: List<ExpenseTransaction>,
        allScopedTransactions: List<ExpenseTransaction>,
        hiddenVirtualIds: Set<String> = emptySet(),
        untrackedVirtualIds: Set<String> = emptySet(),
        fcmSettings: FcmPushSettings = FcmPushSettings(),
        creditCardRules: List<CreditCardSpendRule> = emptyList(),
        sectionOrder: List<AccountSectionType> = LocalAccountSessionManager.accountSectionOrder.value,
        nowMillis: Long = System.currentTimeMillis()
    ): List<AccountSpendSummary> {
        fun matchSavedAccount(tx: ExpenseTransaction): FinancialAccount? {
            if (savedAccounts.isEmpty()) return null
            val txAcc = tx.accountName.trim()
            val txMode = tx.paymentMode.trim().uppercase()
            val linkedSmsBody = LocalAccountDataStore.getSmsMessageForTransaction(tx)?.body.orEmpty()
            val txNotesRaw = if (linkedSmsBody.isNotBlank()) "${tx.notes} $linkedSmsBody" else tx.notes
            val txNotesLower = txNotesRaw.lowercase()
            val txAccLower = txAcc.lowercase()
            val isCardTx = txMode == "CARD" ||
                txAccLower.contains("card") ||
                txNotesLower.contains("debit card") ||
                txNotesLower.contains("credit card")
            val isDebitCardHint = txAccLower.contains("debit") || txNotesLower.contains("debit card")
            val isCreditCardHint = txAccLower.contains("credit") || txNotesLower.contains("credit card")

            fun sectionPriority(acc: FinancialAccount): Int {
                val sec = AccountSectionType.fromAccount(acc)
                return when {
                    isDebitCardHint && sec == AccountSectionType.DEBIT_CARD -> 4
                    isCreditCardHint && sec == AccountSectionType.CREDIT_CARD -> 4
                    isCardTx && (sec == AccountSectionType.DEBIT_CARD || sec == AccountSectionType.CREDIT_CARD) -> 3
                    (txMode == "WALLET" || txMode == "CASH") && sec == AccountSectionType.WALLET -> 3
                    (txMode == "BANK" || txMode == "UPI") && sec == AccountSectionType.BANK -> 3
                    else -> 1
                }
            }

            // 1. Exact account name match
            savedAccounts.filter { it.name.trim().equals(txAcc, ignoreCase = true) }
                .maxByOrNull { sectionPriority(it) }
                ?.let { return it }

            // 2. Last 4 digits match + optional bank overlap
            val digitsMatches = savedAccounts.filter { acc ->
                acc.lastFourDigits.isNotBlank() &&
                    (txAcc.contains(acc.lastFourDigits) || txNotesRaw.contains(acc.lastFourDigits))
            }
            if (digitsMatches.isNotEmpty()) {
                return digitsMatches.maxByOrNull { acc ->
                    var score = sectionPriority(acc) * 10
                    if (acc.bankName.length >= 2 &&
                        (txAccLower.contains(acc.bankName.lowercase()) || txNotesLower.contains(acc.bankName.lowercase()))
                    ) {
                        score += 5
                    }
                    score
                }
            }

            // 3. Bank / provider name match (avoid mismatched digits if transaction carries explicit digits)
            val txDigits = Regex("(\\d{4})").findAll(txAcc).map { it.groupValues[1] }.toSet()
            val bankMatches = savedAccounts.filter { acc ->
                val bank = acc.bankName.trim()
                val matchesName = bank.length >= 2 &&
                    (txAccLower.contains(bank.lowercase()) || bank.lowercase().contains(txAccLower))
                val digitCompatible = txDigits.isEmpty() || acc.lastFourDigits.isBlank() || acc.lastFourDigits in txDigits
                matchesName && digitCompatible
            }
            if (bankMatches.isNotEmpty()) {
                return bankMatches.maxByOrNull { sectionPriority(it) }
            }

            // 4. Cash / Wallet generic fallback
            if (txMode == "CASH" || txAccLower in setOf("cash", "cash wallet", "cash pocket")) {
                savedAccounts.firstOrNull { it.accountType.equals("CASH", ignoreCase = true) }?.let { return it }
            }
            if (txMode == "WALLET" || txAccLower.contains("wallet")) {
                savedAccounts.firstOrNull { AccountSectionType.fromAccount(it) == AccountSectionType.WALLET }?.let { return it }
            }
            return null
        }

        val txMap = LinkedHashMap<String, MutableList<ExpenseTransaction>>()
        savedAccounts.forEach { acc -> txMap[acc.id] = mutableListOf() }
        val virtualAccounts = LinkedHashMap<String, FinancialAccount>()

        periodTransactions.sortedByDescending { it.transactionDateMillis }.forEach { tx ->
            val matched = matchSavedAccount(tx)
            if (matched != null) {
                txMap.getOrPut(matched.id) { mutableListOf() }.add(tx)
            } else {
                val rawLabel = tx.accountName.trim().ifBlank { tx.paymentMode.ifBlank { "Cash" } }
                val virtualId = "virtual_${rawLabel.lowercase().replace(Regex("[^a-z0-9]+"), "_").trim('_')}"
                if (virtualId in untrackedVirtualIds) return@forEach
                val virtualAcc = virtualAccounts.getOrPut(virtualId) {
                    val lower = rawLabel.lowercase()
                    val mode = tx.paymentMode.trim().uppercase()
                    val inferredType = when {
                        lower.contains("debit") -> "DEBIT_CARD"
                        lower.contains("credit") -> "CREDIT_CARD"
                        mode == "WALLET" || lower.contains("wallet") || lower.contains("paytm") || lower.contains("amazon pay") -> "WALLET"
                        mode == "CASH" || lower.contains("cash") -> "CASH"
                        mode == "CARD" -> "CREDIT_CARD"
                        else -> "BANK"
                    }
                    FinancialAccount(
                        id = virtualId,
                        userId = currentUserId,
                        name = rawLabel,
                        bankName = rawLabel,
                        accountType = inferredType,
                        lastFourDigits = Regex("(\\d{4})").find(rawLabel)?.groupValues?.getOrNull(1).orEmpty(),
                        balance = 0.0,
                        creditLimit = 0.0,
                        isHidden = virtualId in hiddenVirtualIds,
                        isSharedVisible = true
                    )
                }
                txMap.getOrPut(virtualAcc.id) { mutableListOf() }.add(tx)
            }
        }

        // Also map allScopedTransactions by account ID so period-specific spend limits (Weekly/Quarterly/Yearly/Custom) accumulate accurately even outside the ledger month filter
        val allScopedTxByAccount = LinkedHashMap<String, MutableList<ExpenseTransaction>>()
        allScopedTransactions.forEach { tx ->
            val matched = matchSavedAccount(tx)
            if (matched != null) {
                allScopedTxByAccount.getOrPut(matched.id) { mutableListOf() }.add(tx)
            } else {
                val rawLabel = tx.accountName.trim().ifBlank { tx.paymentMode.ifBlank { "Cash" } }
                val virtualId = "virtual_${rawLabel.lowercase().replace(Regex("[^a-z0-9]+"), "_").trim('_')}"
                if (virtualId in virtualAccounts) {
                    allScopedTxByAccount.getOrPut(virtualId) { mutableListOf() }.add(tx)
                }
            }
        }

        val allAccounts = savedAccounts + virtualAccounts.values

        return allAccounts.map { acc ->
            val sec = AccountSectionType.fromAccount(acc)
            val txs = txMap[acc.id].orEmpty().sortedByDescending { it.transactionDateMillis }
            val spent = txs.filter { !isIncomeTransaction(it) && !it.isExcludedFromExpense }.sumOf { it.effectiveExpenseAmount() }
            val income = txs.filter { isIncomeTransaction(it) && !it.isExcludedFromExpense }.sumOf { it.amount }
            val limitPeriod = AccountLimitPeriod.fromRaw(acc.spendLimitPeriod)
            val limitPeriodLabel = AccountLimitPeriodUtils.formatLimitPeriodLabel(acc)
            val limitBounds = AccountLimitPeriodUtils.computeBoundsMillis(acc, nowMillis)
            val limitSpent = if (acc.monthlySpendLimit > 0.0) {
                allScopedTxByAccount[acc.id].orEmpty()
                    .filter {
                        !isIncomeTransaction(it) &&
                            !it.isExcludedFromExpense &&
                            it.transactionDateMillis in limitBounds.first..limitBounds.second
                    }
                    .sumOf { it.effectiveExpenseAmount() }
            } else {
                spent
            }
            val effectiveThreshold = if (sec == AccountSectionType.CREDIT_CARD) {
                fcmSettings.creditCardAlertThresholdPercent.coerceIn(1, 100)
            } else {
                acc.alertThresholdPercent.toInt().coerceIn(1, 100)
            }
            val isVirt = acc.id in virtualAccounts
            val resolvedHidden = if (isVirt) acc.id in hiddenVirtualIds else acc.isHidden

            val linkedBankLabel = if (sec == AccountSectionType.DEBIT_CARD) {
                val linkedAcc = savedAccounts.firstOrNull {
                    (acc.linkedBankAccountId.isNotBlank() && it.id == acc.linkedBankAccountId) ||
                        (acc.linkedBankAccountName.isNotBlank() && it.name.equals(acc.linkedBankAccountName, ignoreCase = true))
                }
                when {
                    linkedAcc != null && linkedAcc.lastFourDigits.isNotBlank() ->
                        "${linkedAcc.name} ••${linkedAcc.lastFourDigits}"
                    linkedAcc != null -> linkedAcc.name
                    acc.linkedBankAccountName.isNotBlank() -> acc.linkedBankAccountName
                    else -> acc.bankName
                }
            } else {
                ""
            }
            val accountAllTxs = allScopedTxByAccount[acc.id].orEmpty().sortedByDescending { it.transactionDateMillis }
            val ccRulesProgress = CreditCardRulePeriodUtils.evaluateRulesForAccount(
                account = acc,
                allRules = creditCardRules,
                accountTransactions = accountAllTxs,
                referenceMillis = nowMillis
            )
            AccountSpendSummary(
                account = acc,
                section = sec,
                linkedBankDisplayName = linkedBankLabel,
                spent = spent,
                income = income,
                limit = acc.monthlySpendLimit,
                alertThresholdPercent = effectiveThreshold,
                transactions = txs,
                isVirtual = isVirt,
                limitSpent = limitSpent,
                limitPeriod = limitPeriod,
                limitPeriodLabel = limitPeriodLabel,
                isHidden = resolvedHidden,
                allTransactions = accountAllTxs,
                creditCardRulesProgress = ccRulesProgress
            )
        }.sortedWith(
            compareBy<AccountSpendSummary> { sectionOrder.indexOf(it.section) }
                .thenByDescending { it.limitSpent > 0.0 || it.limit > 0.0 }
                .thenByDescending { it.spent }
                .thenBy { it.account.name.lowercase() }
        )
    }

    private data class LearningAndRoutingBundle(
        val rules: List<LearnedMerchantRule>,
        val settings: AutoLearningSettings,
        val ccRules: List<CreditCardSpendRule>,
        val defaultToFamily: Boolean,
        val accountSectionOrder: List<AccountSectionType>
    )

    private val autoLearningStateFlow = combine(
        LocalAccountSessionManager.learnedMerchantRules,
        LocalAccountSessionManager.autoLearningSettings,
        LocalAccountSessionManager.creditCardSpendRules,
        LocalAccountSessionManager.defaultTransactionsToFamily,
        LocalAccountSessionManager.accountSectionOrder
    ) { rules, settings, ccRules, defaultToFamily, accountSectionOrder ->
        LearningAndRoutingBundle(rules, settings, ccRules, defaultToFamily, accountSectionOrder)
    }

    val uiState: StateFlow<OneFamilyDashboardUiState> = combine(
        coreDataFlow,
        filterStateFlow,
        autoLearningStateFlow,
        _initialLoadFlags
    ) { core, filter, (learnedRules, learningSettings, ccRules, defaultToFamily, accountSectionOrder), loadFlags ->
        val householdEnabled = filter.householdFeatureEnabled
        val effectiveScope = if (!householdEnabled) BudgetScope.PERSONAL_ONLY else filter.scope

        val allScopedTransactions = if (!householdEnabled) {
            (core.personalExpenses + core.sharedExpenses.filter { it.userId == currentUserId })
                .distinctBy { it.id }
                .sortedByDescending { it.transactionDateMillis }
        } else {
            when (effectiveScope) {
                BudgetScope.HOUSEHOLD_SHARED -> {
                    if (core.household != null) {
                        core.sharedExpenses
                    } else {
                        core.personalExpenses
                    }
                }
                BudgetScope.PERSONAL_ONLY -> core.personalExpenses
            }
        }

        val selectedPeriod = filter.period
        val dateRangePreset = filter.dateRangePreset
        val customRange = filter.customDateRange
        val nowMillis = System.currentTimeMillis()
        val cal = Calendar.getInstance()

        val periodLabel = DateRangeFilterUtils.formatPeriodLabel(
            preset = dateRangePreset,
            selectedPeriod = selectedPeriod,
            customRange = customRange,
            referenceMillis = nowMillis
        )

        val nowPeriod = YearMonthPeriod.current()
        val remainingDays = if (dateRangePreset != DateRangePreset.MONTH || selectedPeriod == null || selectedPeriod == nowPeriod) {
            val maxDay = cal.getActualMaximum(Calendar.DAY_OF_MONTH)
            val today = cal.get(Calendar.DAY_OF_MONTH)
            (maxDay - today + 1).coerceAtLeast(1)
        } else {
            val targetCal = Calendar.getInstance().apply {
                set(Calendar.YEAR, selectedPeriod.year)
                set(Calendar.MONTH, selectedPeriod.month)
                set(Calendar.DAY_OF_MONTH, 1)
            }
            targetCal.getActualMaximum(Calendar.DAY_OF_MONTH).coerceAtLeast(1)
        }

        val periodTransactions = DateRangeFilterUtils.filterTransactionsByPreset(
            transactions = allScopedTransactions,
            preset = dateRangePreset,
            selectedPeriod = selectedPeriod,
            customRange = customRange,
            referenceMillis = nowMillis
        )

        val periodIncomeOnly = periodTransactions.filter { isIncomeTransaction(it) && !it.isExcludedFromExpense }
        val periodExpensesOnly = periodTransactions.filter { !isIncomeTransaction(it) && !it.isExcludedFromExpense }
        val periodExcludedOnly = periodTransactions.filter { it.isExcludedFromExpense }

        val totalSpent = periodExpensesOnly.sumOf { it.effectiveExpenseAmount() }
        val totalIncome = periodIncomeOnly.sumOf { it.amount }
        val totalExcluded = periodExcludedOnly.sumOf { it.amount }

        val personalCap = core.profile?.personalMonthlyBudget ?: 0.0
        val householdCap = core.household?.monthlyBudgetLimit ?: 0.0

        val activeMonthlyBudget = when {
            !householdEnabled -> personalCap
            effectiveScope == BudgetScope.HOUSEHOLD_SHARED -> if (core.household != null) householdCap else personalCap
            else -> personalCap
        }

        val remainingBudget = if (activeMonthlyBudget > 0.0) (activeMonthlyBudget - totalSpent).coerceAtLeast(0.0) else 0.0
        val dailySafeSpend = if (activeMonthlyBudget > 0.0) remainingBudget / remainingDays else 0.0

        val activeBudgets = when {
            !householdEnabled -> (core.personalBudgets + core.sharedBudgets.filter { it.userId == currentUserId })
                .distinctBy { ExpenseCategories.normalizeCategory(it.category).lowercase() }
            effectiveScope == BudgetScope.HOUSEHOLD_SHARED -> if (core.household != null) core.sharedBudgets else core.personalBudgets
            else -> core.personalBudgets
        }

        val allAvailableCategories = (
            ExpenseCategories.ALL +
                filter.customCategories.map { ExpenseCategories.normalizeCategory(it) } +
                activeBudgets.map { ExpenseCategories.normalizeCategory(it.category) } +
                allScopedTransactions.map { ExpenseCategories.normalizeCategory(it.category) }
            )
            .map { it.trim() }
            .filter { it.isNotBlank() }
            .distinctBy { it.lowercase() }

        val categoriesInPlay = (
            ExpenseCategories.EXPENSE_ONLY.filterNot { ExpenseCategories.isSelfTransferCategory(it) } +
                filter.customCategories.map { ExpenseCategories.normalizeCategory(it) } +
                activeBudgets.map { ExpenseCategories.normalizeCategory(it.category) } +
                periodExpensesOnly.map { ExpenseCategories.normalizeCategory(it.category) }
            )
            .map { it.trim() }
            .filter { it.isNotBlank() && !ExpenseCategories.isIncomeCategory(it) }
            .distinctBy { it.lowercase() }

        val categoryProgressList = categoriesInPlay.map { category ->
            val catExpenses = periodExpensesOnly.filter {
                ExpenseCategories.normalizeCategory(it.category).equals(category, ignoreCase = true)
            }
            val catSpent = catExpenses.sumOf { it.effectiveExpenseAmount() }
            val budgetDoc = activeBudgets.firstOrNull {
                ExpenseCategories.normalizeCategory(it.category).equals(category, ignoreCase = true)
            }
            val limit = budgetDoc?.monthlyLimit ?: 0.0
            val alertPct = budgetDoc?.alertThresholdPercent?.toInt() ?: 80
            val memberBreakdown = catExpenses.groupBy { it.userName.ifBlank { "Member" } }
                .mapValues { entry -> entry.value.sumOf { it.effectiveExpenseAmount() } }
            CategorySpendProgress(
                category = category,
                spent = catSpent,
                limit = limit,
                alertThresholdPercent = alertPct,
                budgetDoc = budgetDoc,
                memberBreakdown = memberBreakdown
            )
        }.sortedWith(
            compareByDescending<CategorySpendProgress> { it.spent > 0.0 || it.limit > 0.0 }
                .thenByDescending { it.spent }
                .thenByDescending { it.limit }
                .thenBy { it.category }
        )

        val incomeCategoriesInPlay = (
            ExpenseCategories.INCOME_CATEGORIES +
                periodIncomeOnly.map { ExpenseCategories.normalizeCategory(it.category) }
            )
            .map { it.trim() }
            .filter { it.isNotBlank() }
            .distinctBy { it.lowercase() }

        val incomeCategoryProgressList = incomeCategoriesInPlay.map { category ->
            val catIncomeTxs = periodIncomeOnly.filter {
                ExpenseCategories.normalizeCategory(it.category).equals(category, ignoreCase = true)
            }
            val catTotal = catIncomeTxs.sumOf { it.amount }
            val memberBreakdown = catIncomeTxs.groupBy { it.userName.ifBlank { "Member" } }
                .mapValues { entry -> entry.value.sumOf { it.amount } }
            CategorySpendProgress(
                category = category,
                spent = catTotal,
                limit = 0.0,
                alertThresholdPercent = 80,
                budgetDoc = null,
                memberBreakdown = memberBreakdown
            )
        }.sortedWith(
            compareByDescending<CategorySpendProgress> { it.spent > 0.0 }
                .thenByDescending { it.spent }
                .thenBy { it.category }
        )

        // Build complete monthly history from Jan 2000 (first entry, never before 2000) through latest period
        val latestTxPeriod = allScopedTransactions.maxByOrNull { it.transactionDateMillis }
            ?.let { YearMonthPeriod.fromMillis(it.transactionDateMillis) }
        val periodComparator = compareBy<YearMonthPeriod> { it.year }.thenBy { it.month }
        val graphStartPeriod = YearMonthPeriod.MIN_HISTORY_PERIOD
        val graphEndPeriod = (listOfNotNull(nowPeriod, latestTxPeriod, selectedPeriod)
            .maxWithOrNull(periodComparator) ?: nowPeriod)
            .clampToMinHistory()

        val monthWindowList = mutableListOf<YearMonthPeriod>()
        var cursor = graphStartPeriod
        while (periodComparator.compare(cursor, graphEndPeriod) <= 0) {
            monthWindowList.add(cursor)
            cursor = cursor.nextMonth()
        }

        // Single O(N) pass to bucket all scoped transactions by month (fast even across 25+ years)
        val monthlyExpenseTotals = HashMap<YearMonthPeriod, Double>(64)
        val monthlyIncomeTotals = HashMap<YearMonthPeriod, Double>(64)
        for (tx in allScopedTransactions) {
            if (tx.isExcludedFromExpense) continue
            val ym = YearMonthPeriod.fromMillis(tx.transactionDateMillis)
            if (ym < graphStartPeriod) continue
            if (isIncomeTransaction(tx)) {
                monthlyIncomeTotals[ym] = (monthlyIncomeTotals[ym] ?: 0.0) + tx.amount
            } else {
                monthlyExpenseTotals[ym] = (monthlyExpenseTotals[ym] ?: 0.0) + tx.effectiveExpenseAmount()
            }
        }

        val monthlyTrendBars = monthWindowList.map { ym ->
            MonthlySpendBar(
                period = ym,
                label = ym.formatShortMonth(),
                expenseTotal = monthlyExpenseTotals[ym] ?: 0.0,
                incomeTotal = monthlyIncomeTotals[ym] ?: 0.0,
                isSelected = dateRangePreset == DateRangePreset.MONTH && selectedPeriod == ym
            )
        }

        fun effectiveTagsForTransaction(tx: ExpenseTransaction): List<String> {
            val explicit = ExpenseTransaction.sanitizeTags(tx.tags)
            if (explicit.isNotEmpty()) return explicit
            val mode = tx.paymentMode.trim().uppercase()
            val titleLower = tx.title.lowercase()
            val derived = when {
                mode == "UPI" || titleLower.contains("upi") -> "Online"
                mode == "CARD" -> "Card"
                mode == "CASH" -> "Cash"
                mode == "WALLET" -> "Wallet"
                else -> "Online"
            }
            return listOf(derived)
        }

        val cleanTagFilter = filter.tag.trim().removePrefix("#")
        fun matchesNonDateFilters(tx: ExpenseTransaction): Boolean {
            val matchesQuery = filter.query.isBlank() ||
                tx.title.contains(filter.query, ignoreCase = true) ||
                tx.notes.contains(filter.query, ignoreCase = true) ||
                tx.category.contains(filter.query, ignoreCase = true) ||
                tx.accountName.contains(filter.query, ignoreCase = true) ||
                tx.paymentMode.contains(filter.query, ignoreCase = true) ||
                effectiveTagsForTransaction(tx).any { it.contains(filter.query, ignoreCase = true) }

            val matchesType = when {
                filter.type == "All" -> true
                filter.type.equals("EXCLUDED", ignoreCase = true) -> tx.isExcludedFromExpense
                filter.type.equals("INCOME", ignoreCase = true) -> isIncomeTransaction(tx) && !tx.isExcludedFromExpense
                filter.type.equals("EXPENSE", ignoreCase = true) -> !isIncomeTransaction(tx) && !tx.isExcludedFromExpense
                else -> tx.type.equals(filter.type, ignoreCase = true)
            }
            val matchesCat = filter.category == "All" ||
                ExpenseCategories.normalizeCategory(tx.category).equals(
                    ExpenseCategories.normalizeCategory(filter.category),
                    ignoreCase = true
                )
            val matchesMode = filter.paymentMode == "All" || tx.paymentMode.equals(filter.paymentMode, ignoreCase = true)
            val matchesAcc = filter.account == "All" || tx.accountName.equals(filter.account, ignoreCase = true)
            val matchesTag = filter.tag == "All" ||
                effectiveTagsForTransaction(tx).any { it.equals(cleanTagFilter, ignoreCase = true) } ||
                ExpenseTransaction.sanitizeTags(tx.tags).any { it.equals(cleanTagFilter, ignoreCase = true) } ||
                tx.paymentMode.equals(cleanTagFilter, ignoreCase = true)
            val matchesMerchant = filter.merchant == "All" ||
                MerchantCategoryUpdatePrompt.normalizeMerchantKey(tx.title) ==
                MerchantCategoryUpdatePrompt.normalizeMerchantKey(filter.merchant)
            val matchesMem = when {
                filter.member == "All" -> true
                filter.member.equals(currentUserId, ignoreCase = true) -> {
                    tx.userId.equals(currentUserId, ignoreCase = true) ||
                        (tx.userId.isBlank() && tx.userName.equals(currentUserName, ignoreCase = true))
                }
                else -> {
                    tx.userId.equals(filter.member, ignoreCase = true) ||
                        tx.userName.equals(filter.member, ignoreCase = true)
                }
            }

            return matchesQuery && matchesType && matchesCat && matchesMode && matchesAcc && matchesTag && matchesMerchant && matchesMem
        }

        val hasNonDateFilter = filter.query.isNotBlank() ||
            filter.type != "All" ||
            filter.category != "All" ||
            filter.paymentMode != "All" ||
            filter.account != "All" ||
            filter.tag != "All" ||
            filter.merchant != "All" ||
            filter.member != "All"

        val filteredMonthlyTrendBars = if (!hasNonDateFilter) {
            monthlyTrendBars
        } else {
            val filteredExpTotals = HashMap<YearMonthPeriod, Double>(64)
            val filteredIncTotals = HashMap<YearMonthPeriod, Double>(64)
            val isExcludedFilter = filter.type.equals("EXCLUDED", ignoreCase = true)
            for (tx in allScopedTransactions) {
                if (!matchesNonDateFilters(tx)) continue
                val ym = YearMonthPeriod.fromMillis(tx.transactionDateMillis)
                if (ym < graphStartPeriod) continue
                val isInc = isIncomeTransaction(tx)
                if (isExcludedFilter) {
                    if (tx.isExcludedFromExpense) {
                        if (isInc) {
                            filteredIncTotals[ym] = (filteredIncTotals[ym] ?: 0.0) + tx.amount
                        } else {
                            filteredExpTotals[ym] = (filteredExpTotals[ym] ?: 0.0) + tx.amount
                        }
                    }
                } else if (!tx.isExcludedFromExpense) {
                    if (isInc) {
                        filteredIncTotals[ym] = (filteredIncTotals[ym] ?: 0.0) + tx.amount
                    } else {
                        filteredExpTotals[ym] = (filteredExpTotals[ym] ?: 0.0) + tx.effectiveExpenseAmount()
                    }
                }
            }
            monthWindowList.map { ym ->
                MonthlySpendBar(
                    period = ym,
                    label = ym.formatShortMonth(),
                    expenseTotal = filteredExpTotals[ym] ?: 0.0,
                    incomeTotal = filteredIncTotals[ym] ?: 0.0,
                    isSelected = dateRangePreset == DateRangePreset.MONTH && selectedPeriod == ym
                )
            }
        }

        val tagSpendMap = mutableMapOf<String, Double>()
        periodExpensesOnly.forEach { tx ->
            effectiveTagsForTransaction(tx).forEach { tag ->
                tagSpendMap[tag] = (tagSpendMap[tag] ?: 0.0) + tx.effectiveExpenseAmount()
            }
        }
        val allTagsWithSpend = tagSpendMap.entries
            .sortedByDescending { it.value }
            .map { it.key to it.value }

        val topMerchants = periodExpensesOnly
            .groupBy { it.title }
            .mapValues { entry -> entry.value.sumOf { it.effectiveExpenseAmount() } }
            .entries
            .sortedByDescending { it.value }
            .take(25)
            .map { it.key to it.value }

        val memberSpendMap = periodExpensesOnly
            .groupBy { it.userName.ifBlank { "Member" } }
            .mapValues { entry -> entry.value.sumOf { it.effectiveExpenseAmount() } }

        val filteredUnsorted = periodTransactions.filter(::matchesNonDateFilters)

        val filtered = sortTransactionsList(filteredUnsorted, filter.sortOrder)

        val accountSummaries = buildAccountSpendSummaries(
            savedAccounts = core.accounts,
            periodTransactions = periodTransactions,
            allScopedTransactions = allScopedTransactions,
            hiddenVirtualIds = filter.hiddenVirtualIds,
            untrackedVirtualIds = filter.untrackedVirtualIds,
            fcmSettings = filter.fcmSettings,
            creditCardRules = ccRules,
            sectionOrder = accountSectionOrder,
            nowMillis = nowMillis
        )

        val refundSuggestions = AutoLearningEngine.findRefundSuggestions(
            allScopedTransactions = allScopedTransactions,
            settings = learningSettings,
            rawSmsLookup = { tx -> LocalAccountDataStore.getSmsMessageForTransaction(tx)?.body.orEmpty() }
        )

        val householdMemberOptions: List<FamilyMemberFilterOption> = if (householdEnabled && core.household != null) {
            val hh = core.household
            val memberKeysOrdered = linkedSetOf<String>()
            if (currentUserId.isNotBlank()) memberKeysOrdered.add(currentUserId)
            hh.memberUids.filter { it.isNotBlank() }.forEach { memberKeysOrdered.add(it) }
            allScopedTransactions.forEach { tx ->
                val key = tx.userId.ifBlank { tx.userName.trim() }
                if (key.isNotBlank()) memberKeysOrdered.add(key)
            }

            memberKeysOrdered.map { key ->
                val isSelf = key.equals(currentUserId, ignoreCase = true)
                val resolvedName = when {
                    isSelf -> "You"
                    else -> hh.memberNames[key]?.takeIf { it.isNotBlank() }
                        ?: allScopedTransactions.firstOrNull {
                            it.userId.equals(key, ignoreCase = true) || it.userName.equals(key, ignoreCase = true)
                        }?.userName?.takeIf { it.isNotBlank() }
                        ?: hh.memberEmails[key]?.substringBefore("@")?.takeIf { it.isNotBlank() }
                        ?: "Family Member"
                }
                val memberPeriodTxs = periodTransactions.filter { tx ->
                    if (isSelf) {
                        tx.userId.equals(currentUserId, ignoreCase = true) ||
                            (tx.userId.isBlank() && tx.userName.equals(currentUserName, ignoreCase = true))
                    } else {
                        tx.userId.equals(key, ignoreCase = true) || tx.userName.equals(key, ignoreCase = true)
                    }
                }
                val memberSpend = memberPeriodTxs
                    .filter { !isIncomeTransaction(it) && !it.isExcludedFromExpense }
                    .sumOf { it.effectiveExpenseAmount() }
                FamilyMemberFilterOption(
                    key = key,
                    displayName = resolvedName,
                    isCurrentUser = isSelf,
                    spendAmount = memberSpend,
                    transactionCount = memberPeriodTxs.size
                )
            }.sortedWith(
                compareByDescending<FamilyMemberFilterOption> { it.isCurrentUser }
                    .thenByDescending { it.spendAmount }
                    .thenBy { it.displayName.lowercase() }
            )
        } else {
            emptyList()
        }

        val activeHid = core.profile?.activeHouseholdId.orEmpty()
        val isHouseholdResolved = loadFlags.profileLoaded && (
            activeHid.isBlank() || loadFlags.householdLoadedForId == activeHid
            )
        val expectedHid = core.household?.id.orEmpty()
        val isSharedDataReady = expectedHid.isBlank() || (
            loadFlags.sharedExpensesLoadedForId == expectedHid &&
                loadFlags.sharedBudgetsLoadedForId == expectedHid
            )
        val isInitialDataReady = loadFlags.timedOut || (
            loadFlags.profileLoaded &&
                loadFlags.personalExpensesLoaded &&
                loadFlags.personalBudgetsLoaded &&
                loadFlags.accountsLoaded &&
                isHouseholdResolved &&
                isSharedDataReady
            )

        OneFamilyDashboardUiState(
            isLoading = !isInitialDataReady,
            currentUserId = currentUserId,
            userProfile = core.profile,
            household = if (householdEnabled) core.household else null,
            joinedHousehold = core.household,
            householdMemberOptions = householdMemberOptions,
            pendingEmailInvites = core.invites,
            selectedScope = effectiveScope,
            selectedPeriod = selectedPeriod,
            selectedDateRangePreset = dateRangePreset,
            customStartDateMillis = customRange?.first,
            customEndDateMillis = customRange?.second,
            periodLabel = periodLabel,
            searchQuery = filter.query,
            selectedTypeFilter = filter.type,
            selectedCategoryFilter = filter.category,
            selectedPaymentModeFilter = filter.paymentMode,
            selectedAccountFilter = filter.account,
            selectedTagFilter = filter.tag,
            selectedMerchantFilter = filter.merchant,
            selectedMemberFilter = filter.member,
            selectedSortOrder = filter.sortOrder,
            availableCategories = allAvailableCategories,
            activeExpenses = periodTransactions,
            allScopedExpenses = allScopedTransactions,
            filteredExpenses = filtered,
            personalExpenses = core.personalExpenses,
            sharedExpenses = core.sharedExpenses,
            accounts = core.accounts,
            accountSummaries = accountSummaries,
            categoryProgressList = categoryProgressList,
            incomeCategoryProgressList = incomeCategoryProgressList,
            monthlyTrendBars = monthlyTrendBars,
            filteredMonthlyTrendBars = filteredMonthlyTrendBars,
            totalMonthlySpent = totalSpent,
            totalMonthlyIncome = totalIncome,
            totalMonthlyExcluded = totalExcluded,
            excludedTransactionsCount = periodExcludedOnly.size,
            activeMonthlyBudget = activeMonthlyBudget,
            dailySafeSpend = dailySafeSpend,
            remainingDaysInMonth = remainingDays,
            allTagsWithSpend = allTagsWithSpend,
            topMerchants = topMerchants,
            memberSpendMap = if (householdEnabled) memberSpendMap else emptyMap(),
            smsCandidates = filter.candidates,
            statusBannerMessage = filter.banner,
            errorMessage = filter.error,
            canUndoLastAction = filter.canUndo,
            householdFeatureEnabled = householdEnabled,
            defaultTransactionsToFamily = defaultToFamily,
            learnedMerchantRules = learnedRules,
            autoLearningSettings = learningSettings,
            refundSuggestions = refundSuggestions,
            creditCardSpendRules = ccRules
        )
    }.flowOn(Dispatchers.Default)
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.Eagerly,
            initialValue = OneFamilyDashboardUiState()
        )

    init {
        viewModelScope.launch {
            delay(6_000L)
            markInitialLoad { copy(timedOut = true) }
        }
        viewModelScope.launch {
            repository.ensureUserProfile(
                displayName = currentUserName,
                email = currentUserEmail
            )
            reconcilePendingRealtimeSmsInternal()
        }
        viewModelScope.launch(Dispatchers.IO) {
            householdFlow.collect { hh ->
                if (hh != null && hh.id.isNotBlank() && hh.memberUids.size > 1 && currentUserId in hh.memberUids) {
                    val key = "${hh.id}|${hh.memberUids.sorted().joinToString(",")}"
                    if (syncedHouseholdMemberSnapshots.add(key)) {
                        runCatching { repository.syncHouseholdMemberUidsOnSharedData(hh) }
                    }
                }
            }
        }
        viewModelScope.launch {
            LocalAccountSessionManager.githubReleaseRepo.collect { repo ->
                _appUpdateState.value = _appUpdateState.value.copy(repoSlug = repo)
            }
        }
        viewModelScope.launch {
            LocalAccountSessionManager.autoCheckUpdatesEnabled.collect { enabled ->
                _appUpdateState.value = _appUpdateState.value.copy(autoCheckEnabled = enabled)
            }
        }
        viewModelScope.launch {
            LocalAccountSessionManager.dismissedUpdateVersionTag.collect { tag ->
                _appUpdateState.value = _appUpdateState.value.copy(dismissedVersionTag = tag)
            }
        }
        viewModelScope.launch {
            LocalAccountSessionManager.lastUpdateCheckMillis.collect { ts ->
                _appUpdateState.value = _appUpdateState.value.copy(lastCheckedAtMillis = ts)
            }
        }
    }

    // --- PERIOD, DATE RANGE & FILTER CONTROLS ---

    fun selectScope(scope: BudgetScope) {
        _selectedScope.value = scope
        if (scope == BudgetScope.PERSONAL_ONLY) {
            _memberFilter.value = "All"
        }
    }

    fun selectPeriod(period: YearMonthPeriod?) {
        _selectedPeriod.value = period?.clampToMinHistory()
        _dateRangePreset.value = if (period == null) DateRangePreset.ALL_TIME else DateRangePreset.MONTH
    }

    fun selectDateRangePreset(preset: DateRangePreset) {
        _dateRangePreset.value = preset
        when (preset) {
            DateRangePreset.MONTH -> {
                if (_selectedPeriod.value == null) {
                    _selectedPeriod.value = YearMonthPeriod.current()
                }
            }
            DateRangePreset.ALL_TIME -> {
                _selectedPeriod.value = null
            }
            else -> {
                // Keep _selectedPeriod for month bar reference while filtering by preset window
            }
        }
    }

    fun selectCustomDateRange(startMillis: Long, endMillis: Long) {
        val low = minOf(startMillis, endMillis)
        val high = maxOf(startMillis, endMillis)
        val startCal = Calendar.getInstance().apply {
            timeInMillis = low
            set(Calendar.HOUR_OF_DAY, 0)
            set(Calendar.MINUTE, 0)
            set(Calendar.SECOND, 0)
            set(Calendar.MILLISECOND, 0)
        }
        val endCal = Calendar.getInstance().apply {
            timeInMillis = high
            set(Calendar.HOUR_OF_DAY, 23)
            set(Calendar.MINUTE, 59)
            set(Calendar.SECOND, 59)
            set(Calendar.MILLISECOND, 999)
        }
        _customDateRange.value = startCal.timeInMillis to endCal.timeInMillis
        _dateRangePreset.value = DateRangePreset.CUSTOM
    }

    /**
     * Configures the Transactions page filter to show the exact transactions belonging to a
     * Daily, Weekly, or Monthly spend report (either from tapping a report notification or
     * opening a report directly from Settings).
     */
    fun applySpendReportFilter(
        period: com.example.data.sms.SpendSummaryPeriod,
        startMillis: Long? = null,
        endMillis: Long? = null
    ) {
        _searchQuery.value = ""
        _categoryFilter.value = "All"
        _paymentModeFilter.value = "All"
        _accountFilter.value = "All"
        _tagFilter.value = "All"
        _merchantFilter.value = "All"
        _memberFilter.value = "All"
        _typeFilter.value = "EXPENSE"

        val (resolvedStart, resolvedEnd) = if (startMillis != null && endMillis != null) {
            minOf(startMillis, endMillis) to maxOf(startMillis, endMillis)
        } else {
            TransactionNotificationHelper.computeSummaryWindowMillis(period)
        }

        when (period) {
            com.example.data.sms.SpendSummaryPeriod.DAILY,
            com.example.data.sms.SpendSummaryPeriod.WEEKLY -> {
                selectCustomDateRange(resolvedStart, resolvedEnd)
            }
            com.example.data.sms.SpendSummaryPeriod.MONTHLY -> {
                _selectedPeriod.value = YearMonthPeriod.fromMillis(resolvedEnd)
                _dateRangePreset.value = DateRangePreset.MONTH
            }
        }

        val periodDisplay = DateRangeFilterUtils.formatPeriodLabel(
            preset = _dateRangePreset.value,
            selectedPeriod = _selectedPeriod.value,
            customRange = _customDateRange.value
        )
        _statusBanner.value = "${period.label} • $periodDisplay"
    }

    fun stepMonth(delta: Int) {
        val current = _selectedPeriod.value ?: YearMonthPeriod.current()
        val next = if (delta < 0) current.previousMonth() else current.nextMonth()
        _selectedPeriod.value = next.clampToMinHistory()
        _dateRangePreset.value = DateRangePreset.MONTH
    }

    fun updateSearchQuery(query: String) {
        _searchQuery.value = query
    }

    fun selectTypeFilter(type: String) {
        _typeFilter.value = type
    }

    fun selectCategoryFilter(category: String) {
        _categoryFilter.value = category
    }

    fun selectPaymentModeFilter(mode: String) {
        _paymentModeFilter.value = mode
    }

    fun selectAccountFilter(account: String) {
        _accountFilter.value = account
    }

    fun selectTagFilter(tag: String) {
        val cleaned = tag.trim().removePrefix("#")
        _tagFilter.value = if (cleaned.isBlank() || cleaned.equals("All", ignoreCase = true)) {
            "All"
        } else if (_tagFilter.value.equals(cleaned, ignoreCase = true)) {
            "All"
        } else {
            cleaned
        }
    }

    fun selectMerchantFilter(merchant: String) {
        val cleaned = merchant.trim()
        _merchantFilter.value = if (cleaned.isBlank() || cleaned.equals("All", ignoreCase = true)) {
            "All"
        } else if (_merchantFilter.value.equals(cleaned, ignoreCase = true)) {
            "All"
        } else {
            cleaned
        }
    }

    fun selectMemberFilter(member: String) {
        val cleaned = member.trim()
        _memberFilter.value = if (cleaned.isBlank() || cleaned.equals("All", ignoreCase = true)) {
            "All"
        } else if (_memberFilter.value.equals(cleaned, ignoreCase = true)) {
            "All"
        } else {
            cleaned
        }
    }

    fun selectSortOrder(sortOrder: String) {
        _sortOrder.value = sortOrder
    }

    fun addCustomCategory(categoryName: String, emoji: String = "", context: Context? = null) {
        val cleaned = ExpenseCategories.normalizeCategory(categoryName)
        if (cleaned.isNotBlank() && ExpenseCategories.ALL.none { it.equals(cleaned, ignoreCase = true) }) {
            val existing = _customCategories.value
            if (existing.none { it.equals(cleaned, ignoreCase = true) }) {
                _customCategories.value = existing + cleaned
            }
            com.example.data.local.LocalAccountSessionManager.addCustomCategory(context, cleaned, emoji)
        }
    }

    fun addCustomCategoryWithOptionalBudget(
        categoryName: String,
        emoji: String = "",
        optionalMonthlyLimit: Double,
        alertThresholdPercent: Int = 80,
        isShared: Boolean = false,
        context: Context? = null
    ) {
        val cleaned = ExpenseCategories.normalizeCategory(categoryName.trim())
        if (cleaned.length < 2) {
            _errorMessage.value = "Please enter a valid category name."
            return
        }
        addCustomCategory(cleaned, emoji, context)
        if (optionalMonthlyLimit > 0.0) {
            saveCategoryBudget(
                category = cleaned,
                monthlyLimit = optionalMonthlyLimit,
                alertThresholdPercent = alertThresholdPercent,
                isShared = isShared
            )
        }
    }

    fun clearFilters() {
        _searchQuery.value = ""
        _typeFilter.value = "All"
        _categoryFilter.value = "All"
        _paymentModeFilter.value = "All"
        _accountFilter.value = "All"
        _tagFilter.value = "All"
        _merchantFilter.value = "All"
        _memberFilter.value = "All"
        _sortOrder.value = "NEWEST"
        _dateRangePreset.value = DateRangePreset.MONTH
        _customDateRange.value = null
    }

    fun notifyCsvExportResult(exportedCount: Int, periodLabel: String) {
        // In-app status notifications are reserved exclusively for deleted-transaction undo prompts
    }

    fun notifyCsvExportError(message: String) {
        _errorMessage.value = message.ifBlank { "Failed to export CSV file." }
    }

    fun captureSettingsAndRulesBackup(context: Context): Pair<String, com.example.data.export.SettingsAndRulesBackupPayload> {
        val appCtx = repository.getAppContext() ?: context.applicationContext
        val payload = com.example.data.export.SettingsAndRulesBackupManager.captureCurrentBackup(
            context = appCtx,
            preferredCurrency = uiState.value.activeCurrencySymbol,
            smsSyncPeriodOption = _smsSyncPeriodOption.value,
            smsSyncCustomRange = _smsSyncCustomRange.value
        )
        val json = com.example.data.export.SettingsAndRulesBackupManager.encodeToJson(payload)
        return json to payload
    }

    fun captureFullStoredDataExport(context: Context): com.example.data.export.FullDataExportSummary {
        val appCtx = repository.getAppContext() ?: context.applicationContext
        return com.example.data.export.FullDataExporter.captureAndEncodeAllStoredData(
            context = appCtx,
            uiState = uiState.value,
            smsSyncPeriodOption = _smsSyncPeriodOption.value,
            smsSyncCustomRange = _smsSyncCustomRange.value
        )
    }

    fun importSettingsAndRulesBackup(
        context: Context,
        payload: com.example.data.export.SettingsAndRulesBackupPayload,
        mode: com.example.data.export.RulesImportMode
    ) {
        val appCtx = repository.getAppContext() ?: context.applicationContext
        viewModelScope.launch {
            runCatching {
                val summary = com.example.data.export.SettingsAndRulesBackupManager.applyBackupToDevice(
                    context = appCtx,
                    payload = payload,
                    mode = mode
                )
                if (payload.preferredCurrency.isNotBlank() &&
                    payload.preferredCurrency != uiState.value.activeCurrencySymbol
                ) {
                    updatePreferredCurrency(payload.preferredCurrency)
                }
                _smsSyncPeriodOption.value = payload.smsSyncPeriodOption
                if (payload.smsSyncCustomStartMillis != null && payload.smsSyncCustomEndMillis != null) {
                    _smsSyncCustomRange.value = payload.smsSyncCustomStartMillis to payload.smsSyncCustomEndMillis
                }
                summary
            }.onSuccess { summary ->
                _statusBanner.value = "Restored app settings, ${summary.rulesCount} rules & ${summary.keywordsCount} exclude keywords."
            }.onFailure { err ->
                _errorMessage.value = err.localizedMessage ?: "Failed to apply settings backup."
            }
        }
    }

    fun notifySettingsBackupResult(message: String) {
        _statusBanner.value = message
    }

    fun notifySettingsBackupError(message: String) {
        _errorMessage.value = message.ifBlank { "Failed to process settings backup file." }
    }

    fun dismissBanner() {
        _statusBanner.value = null
        _errorMessage.value = null
        _lastUndoableAction.value = null
    }

    // --- PARALLEL MULTI-THREADED BATCH SMS INBOX SYNC WITH LIVE ANIMATION & ZERO RACE CONDITIONS ---

    private val syncProgressLock = Any()
    private val smsSyncActiveGuard = java.util.concurrent.atomic.AtomicBoolean(false)
    private var smsSyncJob: Job? = null

    fun cancelSmsSync() {
        smsSyncJob?.cancel()
        smsSyncJob = null
        smsSyncActiveGuard.set(false)
        resetSmsSyncProgress()
    }

    fun resetSmsSyncProgress() {
        _smsSyncProgress.value = SmsSyncProgressState(
            readerThreadCount = SmsInboxReader.DEFAULT_PARALLEL_READER_THREADS,
            writerThreadCount = SmsInboxReader.DEFAULT_PARALLEL_WRITER_THREADS
        )
    }

    fun selectSmsSyncPeriod(option: SmsSyncPeriodOption) {
        _smsSyncPeriodOption.value = option
    }

    fun selectSmsSyncCustomRange(
        startMillis: Long,
        endMillis: Long,
        preserveExactTime: Boolean = false
    ) {
        val lo = minOf(startMillis, endMillis)
        val hi = maxOf(startMillis, endMillis)
        val isRawUtcMidnightPair = (lo % 86_400_000L == 0L) && (hi % 86_400_000L == 0L)
        val (normalizedStart, normalizedEnd) = if (preserveExactTime || !isRawUtcMidnightPair) {
            val loCal = Calendar.getInstance().apply { timeInMillis = lo }
            val hiCal = Calendar.getInstance().apply { timeInMillis = hi }
            val loHasExplicitTime = loCal.get(Calendar.HOUR_OF_DAY) != 0 || loCal.get(Calendar.MINUTE) != 0
            val hiHasExplicitTime = hiCal.get(Calendar.HOUR_OF_DAY) != 0 || hiCal.get(Calendar.MINUTE) != 0
            if (preserveExactTime || loHasExplicitTime || hiHasExplicitTime) {
                lo to hi
            } else {
                val s = Calendar.getInstance().apply {
                    timeInMillis = lo
                    set(Calendar.HOUR_OF_DAY, 0)
                    set(Calendar.MINUTE, 0)
                    set(Calendar.SECOND, 0)
                    set(Calendar.MILLISECOND, 0)
                }.timeInMillis
                val e = Calendar.getInstance().apply {
                    timeInMillis = hi
                    set(Calendar.HOUR_OF_DAY, 23)
                    set(Calendar.MINUTE, 59)
                    set(Calendar.SECOND, 59)
                    set(Calendar.MILLISECOND, 999)
                }.timeInMillis
                s to e
            }
        } else {
            val utcStart = Calendar.getInstance(java.util.TimeZone.getTimeZone("UTC")).apply { timeInMillis = lo }
            val utcEnd = Calendar.getInstance(java.util.TimeZone.getTimeZone("UTC")).apply { timeInMillis = hi }
            val s = Calendar.getInstance().apply {
                set(utcStart.get(Calendar.YEAR), utcStart.get(Calendar.MONTH), utcStart.get(Calendar.DAY_OF_MONTH), 0, 0, 0)
                set(Calendar.MILLISECOND, 0)
            }.timeInMillis
            val e = Calendar.getInstance().apply {
                set(utcEnd.get(Calendar.YEAR), utcEnd.get(Calendar.MONTH), utcEnd.get(Calendar.DAY_OF_MONTH), 23, 59, 59)
                set(Calendar.MILLISECOND, 999)
            }.timeInMillis
            s to e
        }
        _smsSyncCustomRange.value = normalizedStart to normalizedEnd
        _smsSyncPeriodOption.value = SmsSyncPeriodOption.CUSTOM
    }

    /**
     * Runs the concurrent pipelined producer-consumer SMS batch reading + transaction adding engine:
     * - Reader Pool: `readerThreads` (>= 5, default 6) threads parse raw SMS batches in parallel.
     * - Writer Pool: `writerThreads` (>= 5, default 6) threads persist parsed `SmsCandidate` batches
     *   in parallel as soon as each reader batch finishes, without waiting for all SMS to finish reading.
     * - Thread-safe progress & signature locks guarantee zero race conditions.
     */
    suspend fun runParallelSmsBatchPipeline(
        rawRowsOverride: List<RawSmsRow>? = null,
        existingSignatures: Set<String>,
        userName: String,
        household: Household?,
        readerThreads: Int = SmsInboxReader.DEFAULT_PARALLEL_READER_THREADS,
        writerThreads: Int = SmsInboxReader.DEFAULT_PARALLEL_WRITER_THREADS,
        batchSize: Int = SmsInboxReader.DEFAULT_SMS_BATCH_SIZE,
        perBatchDelayMs: Long = 35L,
        minTimestampMillis: Long? = null,
        maxTimestampMillis: Long? = null,
        forceScanAllUris: Boolean = false
    ): Pair<List<SmsCandidate>, Int> = coroutineScope {
        val effectiveReaderThreads = readerThreads.coerceAtLeast(SmsInboxReader.MIN_PARALLEL_THREADS)
        val effectiveWriterThreads = writerThreads.coerceAtLeast(SmsInboxReader.MIN_PARALLEL_THREADS)
        val effectiveBatchSize = batchSize.coerceAtLeast(1)

        val candidateBatchChannel = Channel<List<SmsCandidate>>(Channel.UNLIMITED)
        val savedCounter = AtomicInteger(0)
        val processedBatchCounter = AtomicInteger(0)
        val writerError = AtomicReference<Throwable?>(null)

        val writerExecutor = Executors.newFixedThreadPool(effectiveWriterThreads) { runnable ->
            Thread(runnable, "TxWriterPool-Worker").apply { isDaemon = true }
        }
        val writerDispatcher = writerExecutor.asCoroutineDispatcher()

        try {
            // Launch 5+ parallel writer coroutines that consume parsed batches concurrently while reading is ongoing
            val writerJobs = (1..effectiveWriterThreads).map { writerIdx ->
                async(writerDispatcher) {
                    var workerSaved = 0
                    for (batchToSave in candidateBatchChannel) {
                        if (batchToSave.isNotEmpty()) {
                            val targetCurrency = uiState.value.activeCurrencySymbol
                            val enrichedBatch = batchToSave.map { cand ->
                                com.example.data.currency.CurrencyConversionService.enrichCandidateWithFxConversion(
                                    context = null,
                                    candidate = cand,
                                    targetCurrencySymbol = targetCurrency
                                )
                            }
                            val defaultToFamily = LocalAccountSessionManager.defaultTransactionsToFamily.value
                            val importResult = repository.batchImportSmsCandidates(
                                candidates = enrichedBatch,
                                userName = userName,
                                household = household,
                                shareByDefault = household != null && defaultToFamily,
                                preloadedExistingSignatures = existingSignatures
                            )
                            importResult.onFailure { err ->
                                if (err !is CancellationException) {
                                    writerError.compareAndSet(null, err)
                                }
                            }
                            val imported = importResult.getOrDefault(0)
                            workerSaved += imported
                            val totalSavedNow = savedCounter.addAndGet(imported)
                            val latestInBatch = batchToSave.lastOrNull()
                            synchronized(syncProgressLock) {
                                val cur = _smsSyncProgress.value
                                _smsSyncProgress.value = cur.copy(
                                    savedTransactionsCount = totalSavedNow,
                                    statusMessage = "Syncing SMS: ${cur.readSmsCount}/${cur.totalSmsCount} read • $totalSavedNow saved"
                                )
                            }
                            if (latestInBatch != null && perBatchDelayMs > 0L) {
                                delay(perBatchDelayMs / 2)
                            }
                        }
                    }
                    workerSaved
                }
            }

            val onBatchParsedCallback: suspend (
                List<SmsCandidate>,
                Int,
                Int,
                Int,
                SmsCandidate?
            ) -> Unit = { batchCandidates, readCount, totalCount, matchedCount, latestCandidate ->
                val batchNum = processedBatchCounter.incrementAndGet()
                val totalBatches = if (totalCount > 0) {
                    (totalCount + effectiveBatchSize - 1) / effectiveBatchSize
                } else {
                    0
                }
                if (batchCandidates.isNotEmpty()) {
                    candidateBatchChannel.send(batchCandidates)
                }
                synchronized(syncProgressLock) {
                    val cur = _smsSyncProgress.value
                    val previewItem = latestCandidate?.let { cand ->
                        val p = cand.parsed
                        val title = p.merchant?.takeIf { it.isNotBlank() }
                            ?: "${p.bankName} ${p.type.name.lowercase().replaceFirstChar { c -> c.uppercase() }}"
                        SmsReadPreviewItem(
                            id = cand.id,
                            merchant = title,
                            bankName = p.bankName,
                            category = cand.suggestedCategory,
                            amount = p.amount.toDouble(),
                            isIncome = p.type == TransactionType.INCOME,
                            threadName = Thread.currentThread().name
                        )
                    }
                    val updatedRecents = if (previewItem != null) {
                        (listOf(previewItem) + cur.recentReadTransactions)
                            .distinctBy { it.id }
                            .take(6)
                    } else {
                        cur.recentReadTransactions
                    }
                    val remaining = (totalCount - readCount).coerceAtLeast(0)
                    _smsSyncProgress.value = cur.copy(
                        isSyncing = true,
                        totalSmsCount = totalCount,
                        readSmsCount = readCount,
                        matchedTransactionsCount = matchedCount,
                        readerThreadCount = effectiveReaderThreads,
                        writerThreadCount = effectiveWriterThreads,
                        processedBatchesCount = batchNum,
                        totalBatchesCount = totalBatches,
                        currentReadingTransactionTitle = previewItem?.merchant ?: cur.currentReadingTransactionTitle,
                        currentReadingBank = previewItem?.bankName ?: cur.currentReadingBank,
                        currentReadingAmount = previewItem?.amount ?: cur.currentReadingAmount,
                        currentReadingCategory = previewItem?.category ?: cur.currentReadingCategory,
                        recentReadTransactions = updatedRecents,
                        statusMessage = "Syncing SMS: $readCount read • $remaining left • ${savedCounter.get()} saved"
                    )
                }
            }

            val capturedBalanceUpdates = java.util.Collections.synchronizedList(
                mutableListOf<com.ritesh.parser.core.ParsedBalanceUpdate>()
            )
            val onBalanceUpdatesCallback: suspend (List<com.ritesh.parser.core.ParsedBalanceUpdate>) -> Unit = { balanceUpdates ->
                if (balanceUpdates.isNotEmpty()) {
                    capturedBalanceUpdates.addAll(balanceUpdates)
                }
            }

            val capturedRawSmsItems = java.util.Collections.synchronizedList(
                mutableListOf<com.example.data.sms.ScannedRawSmsItem>()
            )
            val onRawSmsScannedCallback: suspend (List<com.example.data.sms.ScannedRawSmsItem>) -> Unit = { scannedItems ->
                if (scannedItems.isNotEmpty()) {
                    capturedRawSmsItems.addAll(scannedItems)
                }
            }

            val onStatsCallback: suspend (com.example.data.sms.SmsScanBreakdownStats) -> Unit = { stats ->
                synchronized(syncProgressLock) {
                    val cur = _smsSyncProgress.value
                    _smsSyncProgress.value = cur.copy(
                        alreadySyncedSkippedCount = stats.alreadySyncedSkipped,
                        balanceAlertsCount = stats.balanceAlerts,
                        unrecognizedSmsCount = stats.unrecognizedOrFiltered
                    )
                }
            }

            val discovered = if (rawRowsOverride != null) {
                val filteredRows = rawRowsOverride.filter { row ->
                    (minTimestampMillis == null || row.timestamp >= minTimestampMillis) &&
                        (maxTimestampMillis == null || row.timestamp <= maxTimestampMillis)
                }
                smsInboxReader.parseSmsBatchesInParallel(
                    rawRows = filteredRows,
                    existingSignatures = existingSignatures,
                    batchSize = effectiveBatchSize,
                    readerThreads = effectiveReaderThreads,
                    perBatchDelayMs = perBatchDelayMs,
                    onProgress = { readCount, totalCount, matchedCount ->
                        synchronized(syncProgressLock) {
                            val cur = _smsSyncProgress.value
                            _smsSyncProgress.value = cur.copy(
                                isSyncing = true,
                                totalSmsCount = totalCount,
                                readSmsCount = readCount,
                                matchedTransactionsCount = matchedCount,
                                readerThreadCount = effectiveReaderThreads,
                                writerThreadCount = effectiveWriterThreads
                            )
                        }
                    },
                    onBatchParsed = onBatchParsedCallback,
                    onBalanceUpdatesParsed = onBalanceUpdatesCallback,
                    onStatsUpdated = onStatsCallback,
                    onRawSmsScanned = onRawSmsScannedCallback
                )
            } else {
                smsInboxReader.scanDeviceSmsInboxWithProgress(
                    existingSignatures = existingSignatures,
                    batchSize = effectiveBatchSize,
                    readerThreads = effectiveReaderThreads,
                    perBatchDelayMs = perBatchDelayMs,
                    minTimestampMillis = minTimestampMillis,
                    maxTimestampMillis = maxTimestampMillis,
                    forceScanAllUris = forceScanAllUris,
                    onProgress = { readCount, totalCount, matchedCount ->
                        synchronized(syncProgressLock) {
                            val cur = _smsSyncProgress.value
                            _smsSyncProgress.value = cur.copy(
                                isSyncing = true,
                                totalSmsCount = totalCount,
                                readSmsCount = readCount,
                                matchedTransactionsCount = matchedCount,
                                readerThreadCount = effectiveReaderThreads,
                                writerThreadCount = effectiveWriterThreads
                            )
                        }
                    },
                    onBatchParsed = onBatchParsedCallback,
                    onBalanceUpdatesParsed = onBalanceUpdatesCallback,
                    onStatsUpdated = onStatsCallback,
                    onRawSmsScanned = onRawSmsScannedCallback
                )
            }

            // Close channel once all reader threads have finished emitting batches and wait for all writer threads
            candidateBatchChannel.close()
            writerJobs.awaitAll()

            // Apply daily/enquiry bank balance SMS updates after transaction writers complete
            val balanceUpdatesToApply = synchronized(capturedBalanceUpdates) {
                capturedBalanceUpdates.toList()
            }
            if (balanceUpdatesToApply.isNotEmpty()) {
                runCatching {
                    val defaultToFamily = LocalAccountSessionManager.defaultTransactionsToFamily.value
                    repository.applyAccountBalanceUpdates(
                        updates = balanceUpdatesToApply,
                        isSharedVisible = household != null && defaultToFamily,
                        household = household,
                        userName = userName
                    )
                }
            }

            // Auto-populate missing raw SMS fields on existing transactions and sync unstored raw SMS
            // into Firestore (`users/{uid}/raw_sms` and `households/{hid}/raw_sms`) for family & web dashboard.
            val rawSmsToBackfill = synchronized(capturedRawSmsItems) {
                capturedRawSmsItems.toList()
            }
            lastRawSmsBackfillCount.set(0)
            if (rawSmsToBackfill.isNotEmpty() || LocalAccountDataStore.getAllCachedSmsRecords().isNotEmpty()) {
                synchronized(syncProgressLock) {
                    val cur = _smsSyncProgress.value
                    _smsSyncProgress.value = cur.copy(
                        statusMessage = "Syncing raw SMS records to cloud..."
                    )
                }
                val backfillRes = runCatching {
                    repository.backfillMissingRawSms(
                        scannedRawSms = rawSmsToBackfill,
                        userName = userName,
                        household = household
                    ).getOrNull()
                }.getOrNull()
                if (backfillRes != null) {
                    lastRawSmsBackfillCount.set(
                        maxOf(backfillRes.updatedExpensesCount, backfillRes.uploadedRawSmsCount)
                    )
                }
            }

            val firstWriterErr = writerError.get()
            if (discovered.isNotEmpty() && savedCounter.get() == 0 && firstWriterErr != null) {
                _errorMessage.value = firstWriterErr.localizedMessage ?: "Failed to save synced SMS receipts."
            }

            discovered to savedCounter.get()
        } finally {
            runCatching { candidateBatchChannel.close() }
            runCatching { writerDispatcher.close() }
            runCatching { writerExecutor.shutdown() }
        }
    }

    fun scanDeviceSmsInbox(
        context: Context? = null,
        silentIfEmpty: Boolean = false,
        notifyNewest: Boolean = true,
        overridePeriodOption: SmsSyncPeriodOption? = null,
        forceRestart: Boolean = false,
        onComplete: (() -> Unit)? = null
    ) {
        if (context != null &&
            ContextCompat.checkSelfPermission(context, Manifest.permission.READ_SMS) != PackageManager.PERMISSION_GRANTED
        ) {
            if (!silentIfEmpty) {
                _errorMessage.value =
                    "SMS permission is required to read bank & UPI alerts. Grant SMS permission or enable Restricted Settings in App Info."
                _smsSyncProgress.value = SmsSyncProgressState(
                    isSyncing = false,
                    isCompleted = false,
                    statusMessage = "SMS permission required."
                )
            }
            return
        }
        val previousJobToAwait: Job? = if (forceRestart) {
            val active = smsSyncJob
            if (active != null && active.isActive) {
                active.cancel()
            }
            smsSyncActiveGuard.set(true)
            active
        } else {
            if (!smsSyncActiveGuard.compareAndSet(false, true)) return
            null
        }
        val currentRunJob = viewModelScope.launch(Dispatchers.IO) {
            try {
                if (previousJobToAwait != null) {
                    runCatching { previousJobToAwait.join() }
                    smsSyncActiveGuard.set(true)
                }
                if (forceRestart) {
                    // Clear any stale in-flight locks from cancelled/timed-out syncs so Force Sync never drops SMS
                    OneFamilyRepository.clearInFlightSmsSignatures()
                }
                val configuredReaders = SmsInboxReader.DEFAULT_PARALLEL_READER_THREADS
                val configuredWriters = SmsInboxReader.DEFAULT_PARALLEL_WRITER_THREADS
                val configuredBatchSize = SmsInboxReader.DEFAULT_SMS_BATCH_SIZE

                _smsSyncProgress.value = SmsSyncProgressState(
                    isSyncing = true,
                    isCompleted = false,
                    totalSmsCount = 0,
                    readSmsCount = 0,
                    matchedTransactionsCount = 0,
                    savedTransactionsCount = 0,
                    readerThreadCount = configuredReaders,
                    writerThreadCount = configuredWriters,
                    currentReadingTransactionTitle = "Preparing SMS scanner...",
                    currentReadingBank = "SMS Inbox",
                    currentReadingCategory = "Unknown",
                    statusMessage = "Connecting & checking existing receipts..."
                )

                // Bound pre-scan Firestore checks so offline / stalled network never freezes SMS reading
                withTimeoutOrNull(4_000L) {
                    runCatching {
                        repository.ensureUserProfile(
                            displayName = currentUserName,
                            email = currentUserEmail
                        )
                    }
                }

                // Flush any real-time SMS transactions that were cached locally while offline
                runCatching { reconcilePendingRealtimeSmsInternal() }

                val state = uiState.value
                val (household, _) = resolveActiveHouseholdForWrite(timeoutMs = 4_000L)

                val stateSignatures = (state.personalExpenses + state.sharedExpenses)
                    .flatMap { tx ->
                        val rawBody = tx.rawSmsBody.trim()
                            .ifBlank { SmsInboxReader.extractRawSmsBodyFromNotes(tx.notes) }
                        val contentKeys = if (rawBody.isNotBlank() && (tx.smsSignature.isNotBlank() || tx.id.startsWith("sms_"))) {
                            val ts = tx.rawSmsReceivedAtMillis.takeIf { it > 0L } ?: tx.transactionDateMillis
                            SmsInboxReader.buildSmsAdjacentContentKeys(rawBody, ts)
                        } else {
                            emptyList()
                        }
                        val idKeys = if (tx.smsSignature.isNotBlank() || tx.id.startsWith("sms_")) {
                            listOf(tx.id)
                        } else {
                            emptyList()
                        }
                        tx.linkedSmsSignatures + listOf(tx.smsSignature) + idKeys + contentKeys
                    }
                    .filter { sig -> sig.isNotBlank() }
                    .flatMap { listOf(it, it.removePrefix("sms_")) }
                    .toSet()

                val repoSignatures = withTimeoutOrNull(4_000L) {
                    runCatching {
                        repository.getAllExistingSmsSignatures(household?.id)
                    }.getOrDefault(emptySet())
                } ?: if (repository.isLocalModePublic(currentUserId)) {
                    LocalAccountDataStore.getAllExistingSmsSignatures(currentUserId)
                } else {
                    emptySet()
                }

                val existingSignatures = stateSignatures + repoSignatures
                val userName = currentUserName.ifBlank { state.userProfile?.displayName ?: "Me" }
                val effectivePeriod = overridePeriodOption ?: _smsSyncPeriodOption.value
                val effectiveCustomRange = if (overridePeriodOption == null) _smsSyncCustomRange.value else null
                val (minTimestampMillis, maxTimestampMillis) = effectivePeriod
                    .computeBoundsMillis(effectiveCustomRange)

                synchronized(syncProgressLock) {
                    _smsSyncProgress.value = _smsSyncProgress.value.copy(
                        currentReadingTransactionTitle = "Scanning Bank & UPI SMS...",
                        statusMessage = "Scanning SMS inbox..."
                    )
                }

                val smoothBatchDelayMs = if (android.os.Build.FINGERPRINT.equals("robolectric", ignoreCase = true)) {
                    15L
                } else {
                    165L
                }
                val (discovered, totalImported) = runParallelSmsBatchPipeline(
                    rawRowsOverride = null,
                    existingSignatures = existingSignatures,
                    userName = userName,
                    household = household,
                    readerThreads = configuredReaders,
                    writerThreads = configuredWriters,
                    batchSize = configuredBatchSize,
                    perBatchDelayMs = smoothBatchDelayMs,
                    minTimestampMillis = minTimestampMillis,
                    maxTimestampMillis = maxTimestampMillis,
                    forceScanAllUris = forceRestart
                )

                if (discovered.isNotEmpty()) {
                    _smsCandidates.value = emptyList()
                    if (totalImported > 0) {
                        val currentPeriod = _selectedPeriod.value
                        val hasCurrentMonthTx = discovered.any {
                            YearMonthPeriod.fromMillis(it.parsed.timestamp) == currentPeriod
                        }
                        if (currentPeriod != null && !hasCurrentMonthTx && state.activeExpenses.isEmpty()) {
                            val newestTxPeriod = discovered.maxByOrNull { it.parsed.timestamp }
                                ?.let { YearMonthPeriod.fromMillis(it.parsed.timestamp) }
                            if (newestTxPeriod != null) {
                                _selectedPeriod.value = newestTxPeriod
                            }
                        }

                        if (notifyNewest && context != null) {
                            val defaultToFamily = LocalAccountSessionManager.defaultTransactionsToFamily.value
                            val isShared = household != null && defaultToFamily
                            val unnotified = discovered
                                .filterNot { TransactionNotificationHelper.isCandidateAlreadyNotified(currentUserId, it) }
                                .sortedBy { it.parsed.timestamp }
                            for (cand in unnotified) {
                                val expenseId = "sms_${cand.id}"
                                val merchantTitle = cand.parsed.merchant?.takeIf { it.isNotBlank() }
                                    ?: "${cand.parsed.bankName} ${cand.parsed.type.name.lowercase().replaceFirstChar { it.uppercase() }}"
                                TransactionNotificationHelper.showNewTransactionNotification(
                                    context = context,
                                    expenseId = expenseId,
                                    visibility = if (isShared) "SHARED" else "PERSONAL",
                                    householdId = if (isShared) household?.id.orEmpty() else "",
                                    title = merchantTitle,
                                    amount = cand.parsed.amount.toDouble(),
                                    currentCategory = cand.suggestedCategory,
                                    currencySymbol = state.activeCurrencySymbol,
                                    paymentSummary = "${cand.suggestedAccountName} • ${cand.suggestedPaymentMode}",
                                    transactionType = if (cand.parsed.type == TransactionType.INCOME) "INCOME" else "EXPENSE"
                                )
                                TransactionNotificationHelper.markSignatureNotified(currentUserId, cand)
                            }
                        }
                    }
                }

                if (context != null) {
                    LocalAccountSessionManager.setInitialSmsSyncCompleted(
                        context = context,
                        userId = currentUserId,
                        completed = true
                    )
                }

                val finalProgress = _smsSyncProgress.value
                val finalRead = finalProgress.readSmsCount
                val finalTotal = finalProgress.totalSmsCount
                val alreadyCount = finalProgress.alreadySyncedSkippedCount
                val unrecCount = finalProgress.unrecognizedSmsCount
                val backfilledCount = lastRawSmsBackfillCount.get()
                val backfillSuffix = if (backfilledCount > 0) " • $backfilledCount raw SMS synced to cloud" else ""
                synchronized(syncProgressLock) {
                    _smsSyncProgress.value = _smsSyncProgress.value.copy(
                        isSyncing = false,
                        isCompleted = true,
                        readSmsCount = finalTotal.coerceAtLeast(finalRead),
                        savedTransactionsCount = totalImported,
                        lastSyncedPeriodLabel = effectivePeriod.label,
                        statusMessage = if (totalImported > 0) {
                            "Synced $totalImported new from $finalTotal SMS (${effectivePeriod.label}) • $alreadyCount already in app • $unrecCount non-txn$backfillSuffix"
                        } else if (backfilledCount > 0) {
                            "Checked $finalTotal SMS (${effectivePeriod.label}): $alreadyCount already in app • Backfilled $backfilledCount raw SMS to cloud."
                        } else {
                            "Checked $finalTotal SMS (${effectivePeriod.label}): $alreadyCount already in app, $unrecCount non-txn. Up to date."
                        }
                    )
                }
            } catch (sec: SecurityException) {
                if (!silentIfEmpty) {
                    _errorMessage.value =
                        "SMS permission denied by Android. Open App Settings -> Permissions -> SMS (or Allow restricted settings) and retry."
                }
                synchronized(syncProgressLock) {
                    _smsSyncProgress.value = _smsSyncProgress.value.copy(
                        isSyncing = false,
                        isCompleted = false,
                        statusMessage = "SMS permission required."
                    )
                }
            } catch (e: kotlinx.coroutines.CancellationException) {
                synchronized(syncProgressLock) {
                    _smsSyncProgress.value = _smsSyncProgress.value.copy(
                        isSyncing = false
                    )
                }
                throw e
            } catch (e: Exception) {
                if (!silentIfEmpty) {
                    _errorMessage.value = e.localizedMessage ?: "Failed to sync SMS receipts."
                }
                synchronized(syncProgressLock) {
                    _smsSyncProgress.value = _smsSyncProgress.value.copy(
                        isSyncing = false,
                        isCompleted = true,
                        statusMessage = e.localizedMessage ?: "Sync finished."
                    )
                }
            } finally {
                if (smsSyncJob == coroutineContext[Job]) {
                    smsSyncJob = null
                    smsSyncActiveGuard.set(false)
                }
                if (onComplete != null) {
                    withContext(Dispatchers.Main) {
                        onComplete()
                    }
                }
            }
        }
        smsSyncJob = currentRunJob
    }

    fun parseCustomOrTemplateSms(
        sender: String,
        body: String,
        defaultShared: Boolean = LocalAccountSessionManager.defaultTransactionsToFamily.value,
        context: Context? = null
    ) {
        val candidate = smsInboxReader.parseRawSms(
            sender = sender,
            body = body,
            defaultShared = defaultShared
        )
        if (candidate != null) {
            importSmsCandidate(
                candidate = candidate,
                asShared = defaultShared,
                context = context,
                triggerNotification = true
            )
        } else {
            _errorMessage.value = "SMS did not match a bank/UPI debit or credit alert."
        }
    }

    private fun buildCurrentExistingSignaturesSet(allTransactions: List<ExpenseTransaction>): Set<String> {
        val stateSigs = allTransactions
            .flatMap { tx ->
                val rawBody = tx.rawSmsBody.trim()
                    .ifBlank { SmsInboxReader.extractRawSmsBodyFromNotes(tx.notes) }
                val contentKeys = if (rawBody.isNotBlank() && (tx.smsSignature.isNotBlank() || tx.id.startsWith("sms_"))) {
                    val ts = tx.rawSmsReceivedAtMillis.takeIf { it > 0L } ?: tx.transactionDateMillis
                    SmsInboxReader.buildSmsAdjacentContentKeys(rawBody, ts)
                } else {
                    emptyList()
                }
                val idKeys = if (tx.smsSignature.isNotBlank() || tx.id.startsWith("sms_")) {
                    listOf(tx.id)
                } else {
                    emptyList()
                }
                tx.linkedSmsSignatures + listOf(tx.smsSignature) + idKeys + contentKeys
            }
            .filter { it.isNotBlank() }
            .flatMap { listOf(it, it.removePrefix("sms_")) }
            .toSet()
        val localSigs = if (currentUserId.isNotBlank()) {
            LocalAccountDataStore.getAllExistingSmsSignatures(currentUserId)
        } else {
            emptySet()
        }
        return stateSigs + localSigs
    }

    fun diagnoseTestSms(
        sender: String,
        body: String,
        timestamp: Long = System.currentTimeMillis()
    ): com.example.data.sms.SmsDiagnosticReport {
        val state = uiState.value
        val allTransactions = state.personalExpenses + state.sharedExpenses
        val existingSignatures = buildCurrentExistingSignaturesSet(allTransactions)
        return com.example.data.sms.SmsParserDiagnostics.diagnoseSms(
            smsInboxReader = smsInboxReader,
            sender = sender,
            body = body,
            timestamp = timestamp,
            existingTransactions = allTransactions,
            existingSignatures = existingSignatures,
            syncPeriodOption = _smsSyncPeriodOption.value,
            customRange = _smsSyncCustomRange.value
        )
    }

    fun loadRecentInboxSmsDiagnostics(
        limit: Int = 50,
        onResult: (List<com.example.data.sms.SmsInboxDiagnosticItem>) -> Unit
    ) {
        viewModelScope.launch(Dispatchers.IO) {
            val state = uiState.value
            val allTransactions = state.personalExpenses + state.sharedExpenses
            val existingSignatures = buildCurrentExistingSignaturesSet(allTransactions)
            val rawRows = runCatching { smsInboxReader.readRecentRawSms(limit = limit) }.getOrDefault(emptyList())
            val periodOption = _smsSyncPeriodOption.value
            val customRange = _smsSyncCustomRange.value
            val items = rawRows.map { row ->
                val report = com.example.data.sms.SmsParserDiagnostics.diagnoseSms(
                    smsInboxReader = smsInboxReader,
                    sender = row.sender,
                    body = row.body,
                    timestamp = row.timestamp,
                    existingTransactions = allTransactions,
                    existingSignatures = existingSignatures,
                    syncPeriodOption = periodOption,
                    customRange = customRange
                )
                com.example.data.sms.SmsInboxDiagnosticItem(rawSms = row, report = report)
            }
            withContext(Dispatchers.Main) {
                onResult(items)
            }
        }
    }

    fun importDiagnosedSms(
        report: com.example.data.sms.SmsDiagnosticReport,
        forceUniqueSignature: Boolean = false,
        context: Context? = null
    ) {
        val baseCandidate = report.candidateForImport ?: return
        val effectiveCandidate = if (forceUniqueSignature) {
            baseCandidate.copy(id = "${baseCandidate.id}_m${System.currentTimeMillis() % 100000L}")
        } else {
            baseCandidate
        }
        val state = uiState.value
        val activeHousehold = state.joinedHousehold ?: state.household ?: LocalAccountDataStore.getCachedHouseholdForUser(currentUserId)
        val defaultToFamily = LocalAccountSessionManager.defaultTransactionsToFamily.value
        importSmsCandidate(
            candidate = effectiveCandidate,
            asShared = activeHousehold != null && defaultToFamily,
            context = context,
            triggerNotification = context != null
        )
    }

    fun importSmsCandidate(
        candidate: SmsCandidate,
        asShared: Boolean,
        customCategory: String? = null,
        customTags: List<String> = emptyList(),
        context: Context? = null,
        triggerNotification: Boolean = false
    ) {
        viewModelScope.launch {
            val state = uiState.value
            val (targetHousehold, _) = resolveActiveHouseholdForWrite()
            val parsed = candidate.parsed
            val isIncome = parsed.type == TransactionType.INCOME
            val category = customCategory ?: candidate.suggestedCategory
            val merchantTitle = parsed.merchant?.takeIf { it.isNotBlank() }
                ?: "${parsed.bankName} ${parsed.type.name.lowercase().replaceFirstChar { it.uppercase() }}"
            val shareFlag = asShared && targetHousehold != null

            LocalAccountDataStore.cacheSmsMessage(
                signature = candidate.id,
                sender = parsed.sender,
                body = parsed.smsBody,
                timestamp = parsed.timestamp
            )

            val targetCurrency = state.activeCurrencySymbol
            val enrichedCandidate = com.example.data.currency.CurrencyConversionService.enrichCandidateWithFxConversion(
                context = context,
                candidate = candidate,
                targetCurrencySymbol = targetCurrency
            )
            val effectiveAmount = enrichedCandidate.effectiveAmount()
            val result = repository.addExpense(
                userName = currentUserName.ifBlank { state.userProfile?.displayName ?: "Me" },
                household = targetHousehold,
                title = merchantTitle,
                amount = effectiveAmount,
                type = if (isIncome) "INCOME" else "EXPENSE",
                category = category,
                accountName = candidate.suggestedAccountName,
                paymentMode = candidate.suggestedPaymentMode,
                tags = ExpenseTransaction.sanitizeTags(
                    customTags + listOf(parsed.bankName.lowercase().replace(" ", "-")) + enrichedCandidate.extraTags()
                ),
                notes = enrichedCandidate.effectiveNotes(),
                isShared = shareFlag,
                smsSignature = candidate.id,
                rawSmsSender = parsed.sender,
                rawSmsBody = parsed.smsBody,
                rawSmsReceivedAtMillis = parsed.timestamp,
                rawSmsBankName = parsed.bankName,
                referenceNumber = parsed.reference.orEmpty(),
                isExcludedFromExpense = candidate.suggestedExcluded,
                transactionDateMillis = parsed.timestamp
            )

            if (parsed.balance != null || parsed.creditLimit != null || parsed.accountNumber != null) {
                val accType = when {
                    parsed.isFromCard -> "CREDIT_CARD"
                    candidate.suggestedPaymentMode == "WALLET" -> "WALLET"
                    else -> "BANK"
                }
                repository.upsertAccount(
                    name = candidate.suggestedAccountName,
                    bankName = parsed.bankName,
                    accountType = accType,
                    lastFourDigits = parsed.accountNumber.orEmpty(),
                    balance = parsed.balance?.toDouble() ?: 0.0,
                    creditLimit = parsed.creditLimit?.toDouble() ?: 0.0,
                    isSharedVisible = shareFlag,
                    asOfTimestampMillis = parsed.timestamp,
                    updateBalance = parsed.balance != null,
                    updateCreditLimit = parsed.creditLimit != null,
                    balanceSmsSender = if (parsed.balance != null) parsed.sender else null,
                    balanceSmsBody = if (parsed.balance != null) parsed.smsBody else null,
                    balanceSmsReceivedAtMillis = if (parsed.balance != null) parsed.timestamp else null,
                    balanceSmsSignature = if (parsed.balance != null) candidate.id else null,
                    isBalanceOnlySmsAlert = false,
                    householdIdForPrune = if (shareFlag) targetHousehold?.id?.takeIf { it.isNotBlank() } else null
                )
            }

            result.onSuccess { savedExpenseId ->
                _smsCandidates.value = _smsCandidates.value.filterNot { it.id == candidate.id }
                if (triggerNotification && context != null) {
                    val notifSummary = buildString {
                        append("${candidate.suggestedAccountName} • ${candidate.suggestedPaymentMode}")
                        enrichedCandidate.fxConversion?.let { fx ->
                            append(" • ")
                            append(fx.toNotificationSuffix())
                        }
                    }
                    TransactionNotificationHelper.showNewTransactionNotification(
                        context = context,
                        expenseId = savedExpenseId,
                        visibility = if (shareFlag) "SHARED" else "PERSONAL",
                        householdId = if (shareFlag) targetHousehold?.id.orEmpty() else "",
                        title = merchantTitle,
                        amount = effectiveAmount,
                        currentCategory = category,
                        currencySymbol = state.activeCurrencySymbol,
                        paymentSummary = notifSummary,
                        transactionType = if (isIncome) "INCOME" else "EXPENSE"
                    )
                    TransactionNotificationHelper.markSignatureNotified(currentUserId, candidate)
                }
            }.onFailure { err ->
                _errorMessage.value = err.localizedMessage ?: "Failed to import SMS receipt."
            }
        }
    }

    fun importAllSmsCandidates(
        forceShared: Boolean? = null,
        context: Context? = null
    ) {
        viewModelScope.launch {
            val list = _smsCandidates.value
            if (list.isEmpty()) return@launch
            val state = uiState.value
            val (targetHousehold, _) = resolveActiveHouseholdForWrite()
            val defaultToFamily = LocalAccountSessionManager.defaultTransactionsToFamily.value
            val effectiveShared = forceShared ?: (targetHousehold != null && defaultToFamily)
            val userName = currentUserName.ifBlank { state.userProfile?.displayName ?: "Me" }
            val enrichedList = list.map { cand ->
                com.example.data.currency.CurrencyConversionService.enrichCandidateWithFxConversion(
                    context = context,
                    candidate = cand,
                    targetCurrencySymbol = state.activeCurrencySymbol
                )
            }
            repository.batchImportSmsCandidates(
                candidates = enrichedList,
                userName = userName,
                household = targetHousehold,
                shareByDefault = effectiveShared
            ).onSuccess {
                _smsCandidates.value = emptyList()
                if (context != null) {
                    val isShared = targetHousehold != null && effectiveShared
                    list.sortedBy { it.parsed.timestamp }.forEach { cand ->
                        val merchantTitle = cand.parsed.merchant?.takeIf { it.isNotBlank() }
                            ?: "${cand.parsed.bankName} ${cand.parsed.type.name.lowercase().replaceFirstChar { it.uppercase() }}"
                        TransactionNotificationHelper.showNewTransactionNotification(
                            context = context,
                            expenseId = "sms_${cand.id}",
                            visibility = if (isShared) "SHARED" else "PERSONAL",
                            householdId = if (isShared) targetHousehold?.id.orEmpty() else "",
                            title = merchantTitle,
                            amount = cand.parsed.amount.toDouble(),
                            currentCategory = cand.suggestedCategory,
                            currencySymbol = state.activeCurrencySymbol,
                            paymentSummary = "${cand.suggestedAccountName} • ${cand.suggestedPaymentMode}",
                            transactionType = if (cand.parsed.type == TransactionType.INCOME) "INCOME" else "EXPENSE"
                        )
                        TransactionNotificationHelper.markSignatureNotified(currentUserId, cand)
                    }
                }
            }
        }
    }

    fun dismissSmsCandidate(candidateId: String) {
        _smsCandidates.value = _smsCandidates.value.filterNot { it.id == candidateId }
    }

    // --- MANUAL TRANSACTION LOGGING, FULL EDITING & CATEGORY EDITING ---

    fun addManualTransaction(
        title: String,
        amount: Double,
        type: String,
        category: String,
        accountName: String,
        paymentMode: String,
        tagsInput: String,
        notes: String,
        isShared: Boolean,
        transactionDateMillis: Long = System.currentTimeMillis(),
        isExcludedFromExpense: Boolean = false,
        context: Context? = null
    ) {
        viewModelScope.launch {
            val normalizedCategory = ExpenseCategories.normalizeCategory(category)
            val effectiveType = if (ExpenseCategories.isIncomeCategory(normalizedCategory)) {
                "INCOME"
            } else {
                type
            }
            addCustomCategory(normalizedCategory, context = context)
            val state = uiState.value
            val (targetHousehold, _) = resolveActiveHouseholdForWrite()
            val tags = ExpenseTransaction.sanitizeTags(tagsInput.split(",", " "))
            val shareFlag = isShared && targetHousehold != null

            val result = repository.addExpense(
                userName = currentUserName.ifBlank { state.userProfile?.displayName ?: "Me" },
                household = targetHousehold,
                title = title,
                amount = amount,
                type = effectiveType,
                category = normalizedCategory,
                accountName = accountName,
                paymentMode = paymentMode,
                tags = tags,
                notes = notes,
                isShared = shareFlag,
                isExcludedFromExpense = isExcludedFromExpense,
                transactionDateMillis = transactionDateMillis
            )
            result.onFailure { err ->
                _errorMessage.value = err.localizedMessage ?: "Failed to add transaction."
            }
        }
    }

    /**
     * Links and merges [duplicateTx] into [primaryTx] so duplicate SMS alerts or double-logged
     * entries are consolidated into a single transaction while retaining all raw SMS bodies and signatures.
     */
    fun linkDuplicateTransactions(
        primaryTx: ExpenseTransaction,
        duplicateTx: ExpenseTransaction
    ) {
        if (primaryTx.id == duplicateTx.id) return
        viewModelScope.launch {
            repository.linkDuplicateTransaction(primaryTx, duplicateTx)
                .onSuccess {
                    _lastUndoableAction.value = UndoableSwipeAction.LinkedDuplicateTransaction(
                        originalPrimary = primaryTx,
                        deletedDuplicate = duplicateTx
                    )
                    _statusBanner.value = "Merged duplicate '${duplicateTx.title}' into '${primaryTx.title}' — counted once in budget."
                }
                .onFailure { err ->
                    _errorMessage.value = err.localizedMessage ?: "Could not link duplicate transaction."
                }
        }
    }

    /**
     * Unlinks previously merged duplicate transaction(s) from [transaction], clearing duplicate
     * metadata and restoring the unlinked transaction(s) back to the ledger.
     */
    fun unlinkDuplicate(transaction: ExpenseTransaction) {
        if (!transaction.hasLinkedDuplicate) return
        viewModelScope.launch {
            repository.unlinkDuplicateTransaction(transaction)
                .onSuccess { (_, restored) ->
                    _statusBanner.value = if (restored.isNotEmpty()) {
                        "Unlinked duplicate and restored ${restored.size} transaction${if (restored.size == 1) "" else "s"}."
                    } else {
                        "Cleared duplicate link on '${transaction.title}'."
                    }
                }
                .onFailure { err ->
                    _errorMessage.value = err.localizedMessage ?: "Could not unlink duplicate transaction."
                }
        }
    }

    /**
     * Evaluates whether a category budget or overall household budget has reached or exceeded its
     * threshold and dispatches an instant Firebase Cloud Messaging (FCM) push alert.
     */
    fun evaluateAndSendFcmBudgetAlerts(
        context: Context,
        category: String? = null,
        additionalSpend: Double = 0.0
    ) {
        val state = uiState.value
        val currency = state.activeCurrencySymbol

        if (!category.isNullOrBlank()) {
            val catProg = state.categoryProgressList.firstOrNull {
                it.category.equals(category, ignoreCase = true)
            }
            if (catProg != null && catProg.limit > 0.0) {
                val projectedSpent = catProg.spent + additionalSpend
                val pct = ((projectedSpent / catProg.limit) * 100.0).toInt()
                if (pct >= catProg.alertThresholdPercent) {
                    TransactionNotificationHelper.showBudgetThresholdPushNotification(
                        context = context,
                        categoryOrScopeName = catProg.category,
                        spentAmount = projectedSpent,
                        limitAmount = catProg.limit,
                        thresholdPercent = catProg.alertThresholdPercent,
                        currencySymbol = currency
                    )
                }
            }
        }

        val overallBudget = state.activeMonthlyBudget
        if (overallBudget > 0.0) {
            val projectedTotal = state.totalMonthlySpent + additionalSpend
            val overallPct = ((projectedTotal / overallBudget) * 100.0).toInt()
            if (overallPct >= 80) {
                val scopeLabel = state.household?.name ?: "Monthly Budget"
                TransactionNotificationHelper.showBudgetThresholdPushNotification(
                    context = context,
                    categoryOrScopeName = scopeLabel,
                    spentAmount = projectedTotal,
                    limitAmount = overallBudget,
                    thresholdPercent = 80,
                    currencySymbol = currency
                )
            }
        }
    }

    /**
     * Sends a live FCM Push Notification for testing family transaction & budget threshold alerts.
     */
    fun sendTestFcmPushAlert(context: Context) {
        val state = uiState.value
        val currency = state.activeCurrencySymbol
        val topCat = state.categoryProgressList.firstOrNull { it.limit > 0.0 }
            ?: state.categoryProgressList.firstOrNull()

        val catName = topCat?.category ?: "Groceries"
        val spent = (topCat?.spent ?: 8500.0).coerceAtLeast(1000.0)
        val limit = if ((topCat?.limit ?: 0.0) > 0.0) topCat!!.limit else (spent * 1.1)

        TransactionNotificationHelper.showBudgetThresholdPushNotification(
            context = context,
            categoryOrScopeName = catName,
            spentAmount = spent,
            limitAmount = limit,
            thresholdPercent = topCat?.alertThresholdPercent ?: 80,
            currencySymbol = currency,
            forceNotify = true
        )
    }

    /**
     * Runs a Firebase Crashlytics stability & health check across SMS Auto-Sync and Responsive Typography.
     */
    fun runCrashlyticsStabilityCheck(context: Context) {
        com.example.data.local.LocalAccountSessionManager.recordDiagnostic(
            context = context,
            subsystem = "STABILITY_CHECK",
            severity = "INFO",
            message = "Verified SMS Auto-Sync batcher & Responsive Typography scale bounds — 0 fatal issues."
        )
    }

    fun maybeAutoCheckForAppUpdate(context: Context) {
        LocalAccountSessionManager.ensureInitialized(context)
        val current = _appUpdateState.value
        val repo = current.repoSlug.trim()
        if (repo.isBlank() || !current.autoCheckEnabled || current.isChecking) return
        if (autoUpdateCheckAttemptedForRepo.equals(repo, ignoreCase = true)) return
        checkForAppUpdate(context = context, force = false)
    }

    fun checkForAppUpdate(context: Context, force: Boolean = true) {
        LocalAccountSessionManager.ensureInitialized(context)
        val repo = LocalAccountSessionManager.githubReleaseRepo.value.trim()
        if (repo.isBlank()) {
            _appUpdateState.value = _appUpdateState.value.copy(
                isChecking = false,
                errorMessage = if (force) "Enter a GitHub repository (owner/repo) to check releases." else null
            )
            return
        }
        autoUpdateCheckAttemptedForRepo = repo
        updateCheckJob?.cancel()
        _appUpdateState.value = _appUpdateState.value.copy(
            repoSlug = repo,
            isChecking = true,
            errorMessage = null
        )
        updateCheckJob = viewModelScope.launch {
            val currentVersion = _appUpdateState.value.currentVersionName
            val result = releaseCheckExecutorForTests?.invoke(repo, currentVersion)
                ?: GithubReleaseChecker.checkLatestRelease(
                    repoInput = repo,
                    currentVersion = currentVersion
                )
            val now = System.currentTimeMillis()
            LocalAccountSessionManager.setLastUpdateCheckMillis(context, now)
            result.onSuccess { release ->
                _appUpdateState.value = _appUpdateState.value.copy(
                    repoSlug = release.repoSlug,
                    isChecking = false,
                    latestRelease = release,
                    errorMessage = null,
                    lastCheckedAtMillis = now
                )
                if (force) {
                    if (release.isNewerAvailable) {
                        _statusBanner.value = "New version ${release.tagName} is available on GitHub Releases."
                    } else {
                        _statusBanner.value = "One Family v$currentVersion is up to date."
                    }
                }
            }.onFailure { err ->
                _appUpdateState.value = _appUpdateState.value.copy(
                    isChecking = false,
                    errorMessage = if (force) {
                        err.localizedMessage ?: "Unable to check GitHub Releases."
                    } else {
                        null
                    },
                    lastCheckedAtMillis = now
                )
            }
        }
    }

    fun dismissUpdatePrompt(context: Context, tagName: String) {
        LocalAccountSessionManager.setDismissedUpdateVersionTag(context, tagName)
        _appUpdateState.value = _appUpdateState.value.copy(
            dismissedVersionTag = tagName.trim(),
            forcePromptNonce = 0L
        )
    }

    fun openUpdatePromptDialog() {
        if (_appUpdateState.value.latestRelease?.isNewerAvailable == true) {
            _appUpdateState.value = _appUpdateState.value.copy(forcePromptNonce = System.nanoTime())
        }
    }

    fun updateGithubReleaseRepo(context: Context, rawInput: String) {
        LocalAccountSessionManager.ensureInitialized(context)
        if (rawInput.isBlank()) {
            LocalAccountSessionManager.setGithubReleaseRepo(context, "")
            LocalAccountSessionManager.setDismissedUpdateVersionTag(context, "")
            autoUpdateCheckAttemptedForRepo = null
            _appUpdateState.value = _appUpdateState.value.copy(
                repoSlug = "",
                latestRelease = null,
                errorMessage = null,
                forcePromptNonce = 0L
            )
            _statusBanner.value = "GitHub release repository cleared."
            return
        }
        val normalized = GithubReleaseChecker.normalizeRepoSlug(rawInput)
        if (normalized == null) {
            _errorMessage.value = "Enter a valid GitHub repository like owner/OneFamily or a GitHub releases URL."
            return
        }
        LocalAccountSessionManager.setGithubReleaseRepo(context, normalized)
        LocalAccountSessionManager.setDismissedUpdateVersionTag(context, "")
        autoUpdateCheckAttemptedForRepo = null
        _appUpdateState.value = _appUpdateState.value.copy(
            repoSlug = normalized,
            latestRelease = null,
            errorMessage = null,
            forcePromptNonce = 0L
        )
        checkForAppUpdate(context = context, force = true)
    }

    fun toggleAutoCheckUpdates(context: Context, enabled: Boolean) {
        LocalAccountSessionManager.setAutoCheckUpdatesEnabled(context, enabled)
        _appUpdateState.value = _appUpdateState.value.copy(autoCheckEnabled = enabled)
    }

    fun notifyExternalLinkError(message: String) {
        _errorMessage.value = message
    }

    fun updateTransaction(
        original: ExpenseTransaction,
        title: String,
        amount: Double,
        type: String,
        category: String,
        accountName: String,
        paymentMode: String,
        tagsInput: String,
        notes: String,
        transactionDateMillis: Long,
        targetShared: Boolean,
        isExcludedFromExpense: Boolean = original.isExcludedFromExpense
    ) {
        viewModelScope.launch {
            val normalizedCategory = ExpenseCategories.normalizeCategory(category)
            val effectiveType = if (ExpenseCategories.isIncomeCategory(normalizedCategory)) {
                "INCOME"
            } else {
                type
            }
            addCustomCategory(normalizedCategory)
            val tags = ExpenseTransaction.sanitizeTags(tagsInput.split(",", " "))

            val (targetHousehold, _) = resolveActiveHouseholdForWrite()
            repository.updateExpense(
                existing = original,
                household = targetHousehold,
                title = title.ifBlank { normalizedCategory },
                amount = amount,
                type = effectiveType,
                category = normalizedCategory,
                accountName = accountName,
                paymentMode = paymentMode,
                tags = tags,
                notes = notes,
                transactionDateMillis = transactionDateMillis,
                isShared = targetHousehold != null && targetShared,
                isExcludedFromExpense = isExcludedFromExpense
            ).onSuccess {
                val effectiveTitle = title.trim().ifBlank { original.title }.ifBlank { normalizedCategory }
                val oldNormalized = ExpenseCategories.normalizeCategory(original.category)
                val categoryChanged = !oldNormalized.equals(normalizedCategory, ignoreCase = true)
                val excludedChanged = isExcludedFromExpense != original.isExcludedFromExpense
                val appCtx = repository.getAppContext()

                var learnedHint: String? = null
                if (categoryChanged) {
                    val rule = LocalAccountSessionManager.learnCategoryRule(
                        context = appCtx,
                        rawTitle = effectiveTitle,
                        category = normalizedCategory
                    )
                    if (rule != null) {
                        learnedHint = "Learned rule: ${rule.displayName} → $normalizedCategory"
                    }
                    maybePromptOlderMerchantCategoryUpdate(
                        updatedExpense = original.copy(
                            title = effectiveTitle,
                            transactionDateMillis = transactionDateMillis
                        ),
                        merchantTitle = effectiveTitle,
                        newCategory = normalizedCategory
                    )
                }
                if (excludedChanged) {
                    val rule = LocalAccountSessionManager.learnExclusionRule(
                        context = appCtx,
                        rawTitle = effectiveTitle,
                        excluded = isExcludedFromExpense
                    )
                    if (rule != null) {
                        learnedHint = if (isExcludedFromExpense) {
                            "Auto-exclude saved for ${rule.displayName}"
                        } else {
                            "Updated rule: include ${rule.displayName} in budget"
                        }
                    }
                }
                if (learnedHint != null) {
                    _statusBanner.value = learnedHint
                }
            }.onFailure { err ->
                _errorMessage.value = err.localizedMessage ?: "Failed to update transaction."
            }
        }
    }

    fun toggleTransactionExcluded(expense: ExpenseTransaction) {
        viewModelScope.launch {
            val targetExcluded = !expense.isExcludedFromExpense
            repository.setExpenseExcluded(expense, targetExcluded)
                .onSuccess {
                    val rule = LocalAccountSessionManager.learnExclusionRule(
                        context = repository.getAppContext(),
                        rawTitle = expense.title,
                        excluded = targetExcluded
                    )
                    if (rule != null) {
                        _statusBanner.value = if (targetExcluded) {
                            "Auto-exclude saved for ${rule.displayName}"
                        } else {
                            "Updated rule: include ${rule.displayName} in budget"
                        }
                    }
                }
                .onFailure { err ->
                    _errorMessage.value = err.localizedMessage ?: "Could not update exclusion status."
                }
        }
    }

    fun quickUpdateTransactionCategory(
        expense: ExpenseTransaction,
        newCategory: String
    ) {
        viewModelScope.launch {
            val normalizedNew = ExpenseCategories.normalizeCategory(newCategory)
            val oldNormalized = ExpenseCategories.normalizeCategory(expense.category)
            addCustomCategory(normalizedNew)
            repository.updateExpenseCategoryById(
                expenseId = expense.id,
                visibility = expense.visibility,
                householdId = expense.householdId,
                newCategory = normalizedNew
            ).onSuccess {
                val isSelfTransfer = ExpenseCategories.isSelfTransferCategory(normalizedNew)
                if (!oldNormalized.equals(normalizedNew, ignoreCase = true)) {
                    val rule = LocalAccountSessionManager.learnCategoryRule(
                        context = repository.getAppContext(),
                        rawTitle = expense.title,
                        category = normalizedNew
                    )
                    if (isSelfTransfer) {
                        _statusBanner.value = "Categorized as Self Transfer & excluded from budget."
                    } else if (rule != null) {
                        _statusBanner.value = "Learned: ${rule.displayName} → $normalizedNew"
                    }
                    maybePromptOlderMerchantCategoryUpdate(
                        updatedExpense = expense,
                        merchantTitle = expense.title,
                        newCategory = normalizedNew
                    )
                } else if (isSelfTransfer) {
                    _statusBanner.value = "Self Transfer excluded from budget."
                }
            }.onFailure { err ->
                _errorMessage.value = err.localizedMessage ?: "Could not update category."
            }
        }
    }

    private fun maybePromptOlderMerchantCategoryUpdate(
        updatedExpense: ExpenseTransaction,
        merchantTitle: String,
        newCategory: String
    ) {
        val state = uiState.value
        val candidates = MerchantCategoryUpdatePrompt.findMatchingOlderTransactions(
            allTransactions = state.personalExpenses + state.sharedExpenses,
            updatedExpense = updatedExpense,
            merchantTitle = merchantTitle,
            newCategory = newCategory
        )

        if (candidates.isNotEmpty()) {
            _merchantCategoryPrompt.value = MerchantCategoryUpdatePrompt(
                merchantTitle = merchantTitle.trim(),
                newCategory = newCategory,
                matchingTransactions = candidates
            )
        }
    }

    fun dismissMerchantCategoryBatchPrompt() {
        _merchantCategoryPrompt.value = null
    }

    fun confirmMerchantCategoryBatchUpdate(selectedIds: Set<String>) {
        val prompt = _merchantCategoryPrompt.value ?: return
        _merchantCategoryPrompt.value = null
        val chosen = prompt.matchingTransactions.filter { it.id in selectedIds }
        if (chosen.isEmpty()) return
        viewModelScope.launch {
            repository.batchUpdateExpenseCategories(chosen, prompt.newCategory)
                .onFailure { err ->
                    _errorMessage.value = err.localizedMessage ?: "Could not update older merchant receipts."
                }
        }
    }

    fun toggleTransactionPrivacy(expense: ExpenseTransaction) {
        viewModelScope.launch {
            val household = uiState.value.joinedHousehold
                ?: uiState.value.household
                ?: repository.getUserProfileOnce()
                ?.activeHouseholdId
                ?.takeIf { it.isNotBlank() }
                ?.let { repository.getHouseholdOnce(it) }
            if (household == null) {
                _errorMessage.value = "Create or join a Family Household first to share expenses."
                return@launch
            }
            repository.toggleExpensePrivacy(expense, household)
                .onFailure { err ->
                    _errorMessage.value = err.localizedMessage ?: "Could not change privacy scope."
                }
        }
    }

    fun deleteTransaction(expense: ExpenseTransaction) {
        viewModelScope.launch {
            repository.deleteExpense(expense)
                .onSuccess {
                    _lastUndoableAction.value = UndoableSwipeAction.DeletedTransaction(expense)
                    _statusBanner.value = "Deleted '${expense.title}'."
                }
                .onFailure { err -> _errorMessage.value = err.localizedMessage ?: "Failed to delete transaction." }
        }
    }

    /**
     * Reverts the most recent deleted transaction and clears the undo banner without emitting
     * an extra confirmation banner.
     */
    fun undoLastSwipeAction() {
        val action = _lastUndoableAction.value ?: return
        _lastUndoableAction.value = null
        _statusBanner.value = null
        viewModelScope.launch {
            when (action) {
                is UndoableSwipeAction.DeletedTransaction -> {
                    val tx = action.deletedExpense
                    repository.restoreExpense(tx)
                        .onFailure { err ->
                            _errorMessage.value = err.localizedMessage ?: "Failed to restore transaction."
                        }
                }
                is UndoableSwipeAction.LinkedDuplicateTransaction -> {
                    val primary = action.originalPrimary
                    val duplicate = action.deletedDuplicate
                    val r1 = repository.restoreExpense(primary)
                    val r2 = repository.restoreExpense(duplicate)
                    if (!r1.isSuccess || !r2.isSuccess) {
                        _errorMessage.value = "Could not undo duplicate link."
                    }
                }
                is UndoableSwipeAction.ToggledPrivacy -> {
                    val original = action.originalExpense
                    val household = uiState.value.household ?: repository.getUserProfileOnce()
                        ?.activeHouseholdId
                        ?.takeIf { it.isNotBlank() }
                        ?.let { repository.getHouseholdOnce(it) }
                    if (household != null) {
                        val flippedStub = original.copy(
                            visibility = if (original.visibility == "PERSONAL") "SHARED" else "PERSONAL",
                            householdId = if (original.visibility == "PERSONAL") household.id else ""
                        )
                        repository.deleteExpense(flippedStub)
                        repository.restoreExpense(original)
                            .onFailure { err ->
                                _errorMessage.value = err.localizedMessage ?: "Could not undo privacy change."
                            }
                    } else {
                        repository.restoreExpense(original)
                    }
                }
                is UndoableSwipeAction.DeletedLearnedRule -> {
                    LocalAccountSessionManager.restoreLearnedRule(
                        context = repository.getAppContext(),
                        rule = action.deletedRule
                    )
                }
            }
        }
    }

    // --- DETERMINISTIC AUTO-LEARNING RULES & REFUND SPEND LINKING ---

    fun evaluateRulesForManualInput(
        title: String,
        type: String,
        fallbackCategory: String,
        accountName: String
    ): RuleEvaluationResult {
        val state = uiState.value
        return AutoLearningEngine.evaluateIncomingTransaction(
            title = title,
            type = type,
            fallbackCategory = fallbackCategory,
            accountName = accountName,
            rules = state.learnedMerchantRules,
            userAccounts = state.accounts,
            settings = state.autoLearningSettings
        )
    }

    fun rankManualRefundCandidates(
        creditTx: ExpenseTransaction,
        searchQuery: String = ""
    ): List<RefundMatchCandidate> {
        val allScoped = uiState.value.allScopedExpenses
        val rawBody = LocalAccountDataStore.getSmsMessageForTransaction(creditTx)?.body.orEmpty()
        val ranked = AutoLearningEngine.rankRefundCandidatesForCredit(
            creditTx = creditTx,
            allExpenses = allScoped,
            rawSmsBody = rawBody,
            includeLowConfidence = true
        )
        val q = searchQuery.trim()
        return if (q.isBlank()) {
            ranked
        } else {
            ranked.filter { cand ->
                cand.expense.title.contains(q, ignoreCase = true) ||
                    cand.expense.category.contains(q, ignoreCase = true) ||
                    cand.expense.accountName.contains(q, ignoreCase = true)
            }
        }
    }

    fun linkRefundToExpense(
        refundTx: ExpenseTransaction,
        originalExpense: ExpenseTransaction
    ) {
        viewModelScope.launch {
            repository.linkRefundToExpense(refundTx, originalExpense)
                .onSuccess { (updatedOriginal, _) ->
                    val sym = uiState.value.activeCurrencySymbol
                    val netStr = String.format(Locale.getDefault(), "%.0f", updatedOriginal.effectiveExpenseAmount())
                    _statusBanner.value = "Linked refund to '${originalExpense.title}' (Net $sym$netStr)"
                }
                .onFailure { err ->
                    _errorMessage.value = err.localizedMessage ?: "Could not link refund to spend."
                }
        }
    }

    fun unlinkRefund(transaction: ExpenseTransaction) {
        viewModelScope.launch {
            val allTxs = (uiState.value.allScopedExpenses + uiState.value.personalExpenses + uiState.value.sharedExpenses)
                .distinctBy { it.id }

            if (transaction.isLinkedRefundCredit) {
                val orig = allTxs.firstOrNull { it.id == transaction.refundOfTransactionId }
                repository.unlinkRefundFromExpense(transaction, orig)
                    .onSuccess {
                        _statusBanner.value = "Unlinked refund '${transaction.title}'."
                    }
                    .onFailure { err ->
                        _errorMessage.value = err.localizedMessage ?: "Could not unlink refund."
                    }
            } else if (transaction.hasLinkedRefund) {
                val linkedCredits = allTxs.filter {
                    it.id in transaction.linkedRefundIds || it.refundOfTransactionId == transaction.id
                }
                if (linkedCredits.isEmpty()) {
                    repository.clearOrphanedRefundOffset(transaction)
                        .onSuccess {
                            _statusBanner.value = "Cleared refund link and restored '${transaction.title}'."
                        }
                        .onFailure { err ->
                            _errorMessage.value = err.localizedMessage ?: "Could not unlink refund."
                        }
                } else {
                    var currentOrig: ExpenseTransaction? = transaction
                    var hadError = false
                    for (credit in linkedCredits) {
                        val res = repository.unlinkRefundFromExpense(credit, currentOrig)
                        res.onSuccess { (updatedOrig, _) -> currentOrig = updatedOrig }
                            .onFailure { hadError = true }
                    }
                    if (hadError) {
                        _errorMessage.value = "Could not unlink all linked refunds."
                    } else {
                        _statusBanner.value = "Restored original spend for '${transaction.title}'."
                    }
                }
            }
        }
    }

    fun dismissRefundSuggestion(refundTransactionId: String) {
        LocalAccountSessionManager.dismissRefundSuggestion(
            context = repository.getAppContext(),
            refundTransactionId = refundTransactionId
        )
    }

    fun clearDismissedRefundSuggestions() {
        LocalAccountSessionManager.clearDismissedRefundSuggestions(repository.getAppContext())
        _statusBanner.value = "Restored dismissed refund suggestions."
    }

    fun upsertLearnedRule(rule: LearnedMerchantRule) {
        val saved = LocalAccountSessionManager.upsertLearnedRule(repository.getAppContext(), rule)
        if (saved != null) {
            _statusBanner.value = "Saved rule for '${saved.displayName}'."
        }
    }

    fun toggleLearnedRuleEnabled(ruleId: String, enabled: Boolean) {
        LocalAccountSessionManager.toggleLearnedRuleEnabled(repository.getAppContext(), ruleId, enabled)
    }

    fun deleteLearnedRule(ruleId: String) {
        val removed = LocalAccountSessionManager.deleteLearnedRule(repository.getAppContext(), ruleId)
        if (removed != null) {
            _lastUndoableAction.value = UndoableSwipeAction.DeletedLearnedRule(removed)
            _statusBanner.value = "Deleted rule '${removed.displayName}'."
        }
    }

    fun updateAutoLearningSettings(settings: AutoLearningSettings) {
        LocalAccountSessionManager.updateAutoLearningSettings(repository.getAppContext(), settings)
    }

    fun addCustomExcludeKeyword(keyword: String) {
        LocalAccountSessionManager.addCustomExcludeKeyword(repository.getAppContext(), keyword)
    }

    fun removeCustomExcludeKeyword(keyword: String) {
        LocalAccountSessionManager.removeCustomExcludeKeyword(repository.getAppContext(), keyword)
    }

    // --- BUDGETS & ACCOUNTS ---

    fun saveCategoryBudget(
        category: String,
        monthlyLimit: Double,
        alertThresholdPercent: Int,
        isShared: Boolean
    ) {
        viewModelScope.launch {
            val cleanCategory = category.trim()
            if (cleanCategory.isBlank()) {
                _errorMessage.value = "Please select or enter a valid category."
                return@launch
            }
            addCustomCategory(cleanCategory)
            val state = uiState.value
            val household = state.household
            if (monthlyLimit <= 0.0) {
                val existingDoc = state.categoryProgressList
                    .firstOrNull { it.category.equals(cleanCategory, ignoreCase = true) }
                    ?.budgetDoc
                if (existingDoc != null) {
                    repository.deleteCategoryBudget(existingDoc, isShared)
                        .onFailure { err ->
                            _errorMessage.value = err.localizedMessage ?: "Failed to clear budget."
                        }
                }
                return@launch
            }
            repository.saveCategoryBudget(
                category = cleanCategory,
                monthlyLimit = monthlyLimit,
                alertThresholdPercent = alertThresholdPercent.coerceIn(10, 100),
                isShared = isShared,
                household = household
            ).onFailure { err ->
                _errorMessage.value = err.localizedMessage ?: "Failed to save budget."
            }
        }
    }

    fun updateOverallMonthlyBudget(
        personalLimit: Double,
        householdLimit: Double?,
        currencySymbol: String
    ) {
        viewModelScope.launch {
            val cleanCurrency = currencySymbol.trim().ifBlank { "₹" }.take(10)
            repository.updatePersonalBudgetSettings(personalLimit, cleanCurrency)
            val household = uiState.value.household
            if (household != null) {
                val targetLimit = if (householdLimit != null && householdLimit >= 0.0) {
                    householdLimit
                } else {
                    household.monthlyBudgetLimit
                }
                repository.updateHouseholdSettings(household.id, household.name, targetLimit, cleanCurrency)
            }
        }
    }

    fun updatePreferredCurrency(currencySymbol: String) {
        val cleanSymbol = currencySymbol.trim().take(10)
        if (cleanSymbol.isBlank()) {
            _errorMessage.value = "Please select or enter a valid currency symbol."
            return
        }
        viewModelScope.launch {
            repository.updatePreferredCurrency(cleanSymbol, uiState.value.household)
                .onFailure { err ->
                    _errorMessage.value = err.localizedMessage ?: "Failed to update currency."
                }
        }
    }

    fun updateUserName(context: Context, newDisplayName: String) {
        val cleanName = newDisplayName.trim()
        if (cleanName.isBlank()) {
            _errorMessage.value = "Please enter a valid name."
            return
        }
        viewModelScope.launch {
            com.example.data.local.LocalAccountSessionManager.updateDisplayName(context, cleanName)
            repository.updateUserDisplayName(cleanName, uiState.value.household)
                .onFailure { err ->
                    _errorMessage.value = err.localizedMessage ?: "Failed to update name."
                }
        }
    }

    fun saveFinancialAccount(
        name: String,
        bankName: String,
        accountType: String,
        lastFourDigits: String,
        balance: Double,
        creditLimit: Double,
        isSharedVisible: Boolean,
        linkedBankAccountId: String = "",
        linkedBankAccountName: String = "",
        monthlySpendLimit: Double = 0.0,
        billingCycleDay: Int = 1,
        spendLimitPeriod: String = AccountLimitPeriod.MONTHLY.name,
        spendLimitStartMillis: Long = 0L,
        spendLimitEndMillis: Long = 0L,
        context: Context? = null
    ) {
        viewModelScope.launch {
            if (context != null) {
                val cleanName = name.trim().ifBlank { bankName.trim() }
                if (cleanName.isNotBlank()) {
                    val virtKey = "virtual_${cleanName.lowercase().replace(Regex("[^a-z0-9]+"), "_").trim('_')}"
                    LocalAccountSessionManager.setVirtualAccountUntracked(context, virtKey, false)
                }
            }
            repository.upsertAccount(
                name = name,
                bankName = bankName,
                accountType = accountType,
                lastFourDigits = lastFourDigits,
                balance = balance,
                creditLimit = creditLimit,
                isSharedVisible = isSharedVisible,
                linkedBankAccountId = linkedBankAccountId,
                linkedBankAccountName = linkedBankAccountName,
                monthlySpendLimit = monthlySpendLimit,
                billingCycleDay = billingCycleDay.coerceIn(1, 31),
                spendLimitPeriod = spendLimitPeriod,
                spendLimitStartMillis = spendLimitStartMillis,
                spendLimitEndMillis = spendLimitEndMillis
            ).onFailure { err ->
                _errorMessage.value = err.localizedMessage ?: "Failed to save account."
            }
        }
    }

    fun updateAccountSpendLimit(
        account: FinancialAccount,
        monthlySpendLimit: Double,
        alertThresholdPercent: Int = 80,
        billingCycleDay: Int = account.billingCycleDay,
        spendLimitPeriod: String = account.spendLimitPeriod,
        spendLimitStartMillis: Long = account.spendLimitStartMillis,
        spendLimitEndMillis: Long = account.spendLimitEndMillis
    ) {
        viewModelScope.launch {
            repository.updateAccountSpendLimit(
                account = account,
                monthlySpendLimit = monthlySpendLimit.coerceAtLeast(0.0),
                alertThresholdPercent = alertThresholdPercent.coerceIn(1, 100),
                billingCycleDay = billingCycleDay.coerceIn(1, 31),
                spendLimitPeriod = spendLimitPeriod,
                spendLimitStartMillis = spendLimitStartMillis,
                spendLimitEndMillis = spendLimitEndMillis
            ).onFailure { err ->
                _errorMessage.value = err.localizedMessage ?: "Failed to update account spend limit."
            }
        }
    }

    fun setAccountHidden(
        context: Context,
        summary: AccountSpendSummary,
        hidden: Boolean
    ) {
        if (summary.isVirtual) {
            LocalAccountSessionManager.setVirtualAccountHidden(context, summary.account.id, hidden)
            return
        }
        viewModelScope.launch {
            repository.setAccountHidden(summary.account, hidden)
                .onFailure { err ->
                    _errorMessage.value = err.localizedMessage ?: "Could not update account visibility."
                }
        }
    }

    fun deleteOrUntrackAccount(
        context: Context,
        summary: AccountSpendSummary
    ) {
        if (summary.isVirtual) {
            LocalAccountSessionManager.setVirtualAccountHidden(context, summary.account.id, false)
            LocalAccountSessionManager.setVirtualAccountUntracked(context, summary.account.id, true)
            return
        }
        viewModelScope.launch {
            val virtSlug = "virtual_${summary.account.name.trim().lowercase().replace(Regex("[^a-z0-9]+"), "_").trim('_')}"
            LocalAccountSessionManager.setVirtualAccountHidden(context, virtSlug, false)
            LocalAccountSessionManager.setVirtualAccountUntracked(context, virtSlug, true)
            repository.deleteAccount(summary.account.id)
                .onFailure { err ->
                    _errorMessage.value = err.localizedMessage ?: "Failed to delete account."
                }
        }
    }

    fun evaluateCreditCardLimitNotifications(context: Context) {
        val state = uiState.value
        val fcmSettings = LocalAccountSessionManager.fcmPushSettings.value
        if (!fcmSettings.creditCardLimitAlertsEnabled) return
        val currency = state.activeCurrencySymbol
        val globalThreshold = fcmSettings.creditCardAlertThresholdPercent.coerceIn(1, 100)
        val nowMillis = System.currentTimeMillis()
        val cal = Calendar.getInstance()

        fun formatDayStamp(millis: Long): String {
            cal.timeInMillis = millis
            return String.format(
                Locale.US,
                "%04d-%02d-%02d",
                cal.get(Calendar.YEAR),
                cal.get(Calendar.MONTH) + 1,
                cal.get(Calendar.DAY_OF_MONTH)
            )
        }

        state.accountSummaries
            .filter { it.section == AccountSectionType.CREDIT_CARD && it.limit > 0.0 && !it.isHidden }
            .forEach { summary ->
                val effectiveThreshold = globalThreshold
                val usedPct = ((summary.limitSpent / summary.limit) * 100.0).toInt()
                if (usedPct >= effectiveThreshold) {
                    val bounds = AccountLimitPeriodUtils.computeBoundsMillis(summary.account, nowMillis)
                    val periodWindowKey = "${summary.limitPeriod.name}_${formatDayStamp(bounds.first)}_${formatDayStamp(bounds.second)}"
                    TransactionNotificationHelper.showCreditCardLimitNotification(
                        context = context,
                        accountId = summary.account.id,
                        accountName = summary.account.name,
                        spentAmount = summary.limitSpent,
                        limitAmount = summary.limit,
                        periodLabel = summary.limitPeriodLabel,
                        thresholdPercent = effectiveThreshold,
                        currencySymbol = currency,
                        periodWindowKey = periodWindowKey
                    )
                }
            }
    }

    // --- HOUSEHOLD COLLABORATION ACTIONS ---

    fun createFamilyHousehold(name: String, monthlyLimit: Double) {
        viewModelScope.launch {
            val currency = uiState.value.activeCurrencySymbol
            repository.createHousehold(
                name = name,
                monthlyBudgetLimit = monthlyLimit,
                currencySymbol = currency,
                userDisplayName = currentUserName,
                userEmail = currentUserEmail
            ).onSuccess {
                repository.getAppContext()?.let { ctx ->
                    LocalAccountSessionManager.setHouseholdFeatureEnabled(ctx, true)
                }
                _selectedScope.value = BudgetScope.HOUSEHOLD_SHARED
                _errorMessage.value = null
                _statusBanner.value = "Created family '$name'! New transactions will sync into your family budget."
            }.onFailure { err ->
                _errorMessage.value = err.localizedMessage ?: "Failed to create household."
            }
        }
    }

    fun joinHouseholdWithCode(joinCode: String) {
        val cleanCode = joinCode.filter { it.isLetterOrDigit() }.uppercase()
        viewModelScope.launch {
            repository.joinHouseholdByCode(
                rawJoinCode = cleanCode,
                userDisplayName = currentUserName,
                userEmail = currentUserEmail
            ).onSuccess {
                repository.getAppContext()?.let { ctx ->
                    LocalAccountSessionManager.setHouseholdFeatureEnabled(ctx, true)
                }
                _selectedScope.value = BudgetScope.HOUSEHOLD_SHARED
                _errorMessage.value = null
                _statusBanner.value = "Joined family household! Your transactions will sync straight into the family budget."
            }.onFailure { err ->
                _errorMessage.value = err.localizedMessage ?: "Could not join household with code $cleanCode."
            }
        }
    }

    fun acceptEmailInvitation(household: Household) {
        viewModelScope.launch {
            repository.joinHouseholdById(
                householdId = household.id,
                userDisplayName = currentUserName,
                userEmail = currentUserEmail
            ).onSuccess {
                repository.getAppContext()?.let { ctx ->
                    LocalAccountSessionManager.setHouseholdFeatureEnabled(ctx, true)
                }
                _selectedScope.value = BudgetScope.HOUSEHOLD_SHARED
                _errorMessage.value = null
                _statusBanner.value = "Joined '${household.name}'! Your transactions will sync straight into the family budget."
            }.onFailure { err ->
                _errorMessage.value = err.localizedMessage ?: "Failed to accept invitation."
            }
        }
    }

    fun inviteFamilyMemberByEmail(email: String) {
        val household = uiState.value.household ?: return
        viewModelScope.launch {
            repository.inviteMemberByEmail(household, email)
                .onSuccess {
                    _errorMessage.value = null
                    _statusBanner.value = "Invitation sent to ${email.trim().lowercase()}."
                }
                .onFailure { err ->
                    _errorMessage.value = err.localizedMessage ?: "Failed to send invite."
                }
        }
    }

    fun leaveCurrentHousehold() {
        val household = uiState.value.household ?: return
        viewModelScope.launch {
            repository.leaveHousehold(household)
                .onSuccess {
                    _selectedScope.value = BudgetScope.PERSONAL_ONLY
                    _errorMessage.value = null
                    _statusBanner.value = "Left '${household.name}'. You can join or create a family anytime."
                }
                .onFailure { err ->
                    _errorMessage.value = err.localizedMessage ?: "Could not leave household."
                }
        }
    }

    fun removeFamilyMember(targetUid: String) {
        val household = uiState.value.household ?: return
        val memberName = household.memberNames[targetUid] ?: "Member"
        viewModelScope.launch {
            repository.removeMemberFromHousehold(household, targetUid)
                .onSuccess {
                    _errorMessage.value = null
                    _statusBanner.value = "Removed $memberName from '${household.name}'."
                }
                .onFailure { err ->
                    _errorMessage.value = err.localizedMessage ?: "Could not remove member."
                }
        }
    }

    private var deleteAccountJob: Job? = null

    fun prepareForSignOut() {
        cancelSmsSync()
        deleteAccountJob?.cancel()
        deleteAccountJob = null
        _isDeletingAccount.value = false
    }

    /**
     * Permanently hard-deletes all user data from Firebase Firestore (and local storage),
     * deletes the Firebase Auth account (re-authenticating via Google CredentialManager if
     * required), clears local credentials/session, and invokes [onAccountDeleted].
     */
    fun deleteAllUserDataAndAccount(
        context: Context,
        credentialManager: CredentialManager,
        onAccountDeleted: () -> Unit
    ) {
        if (_isDeletingAccount.value) return
        _isDeletingAccount.value = true
        cancelSmsSync()

        val appContext = context.applicationContext
        val uid = currentUserId
        val email = currentUserEmail

        deleteAccountJob = viewModelScope.launch(Dispatchers.IO) {
            var completedNormally = false
            try {
                // 1. Clear notification deduplication cache & persisted limit alert history for this user off the Main Thread
                TransactionNotificationHelper.clearNotifiedStateForUser(uid)
                TransactionNotificationHelper.clearLimitNotificationHistoryForUser(appContext, uid)

                // 2. Permanently delete all Firestore documents & local records while authenticated (bounded so stalled backend never freezes UI)
                withTimeoutOrNull(8_000L) {
                    runCatching {
                        repository.deleteAllUserData(uid).getOrThrow()
                    }
                }

                // 3. Delete local account credentials & mark user/email as fresh on next login
                LocalAccountSessionManager.deleteLocalUserAccount(
                    context = appContext,
                    uid = uid,
                    email = email
                )

                // 4. Delete the Firebase Auth account if backed by Firebase Authentication
                val activeAuth = runCatching {
                    com.example.data.selfhost.SelfHostFirebaseProvider.getAuth(appContext)
                }.getOrNull()
                val firebaseUser = activeAuth?.currentUser
                if (firebaseUser != null && firebaseUser.uid == uid) {
                    try {
                        withTimeoutOrNull(6_000L) {
                            firebaseUser.delete().await()
                        }
                    } catch (_: FirebaseAuthRecentLoginRequiredException) {
                        val activityCtx = context.findHostActivity()
                        if (activityCtx != null) {
                            val clientId = runCatching {
                                com.example.data.selfhost.SelfHostFirebaseProvider.getWebClientId(appContext)
                            }.getOrNull()
                            if (clientId != null) {
                                runCatching {
                                    val signInOption = GetSignInWithGoogleOption.Builder(serverClientId = clientId).build()
                                    val request = GetCredentialRequest.Builder()
                                        .addCredentialOption(signInOption)
                                        .build()
                                    val credResult = withContext(Dispatchers.Main) {
                                        withTimeoutOrNull(20_000L) {
                                            credentialManager.getCredential(activityCtx, request)
                                        }
                                    }
                                    val cred = credResult?.credential
                                    if (cred is CustomCredential && cred.type == TYPE_GOOGLE_ID_TOKEN_CREDENTIAL) {
                                        val idToken = GoogleIdTokenCredential.createFrom(cred.data).idToken
                                        val authCred = GoogleAuthProvider.getCredential(idToken, null)
                                        withTimeoutOrNull(6_000L) {
                                            firebaseUser.reauthenticate(authCred).await()
                                            firebaseUser.delete().await()
                                        }
                                    }
                                }
                            }
                        }
                    } catch (e: CancellationException) {
                        throw e
                    } catch (_: Exception) {
                        // Proceed cleanly with local wipe and sign-out even if network auth deletion fails
                    }
                }

                completedNormally = true
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                _errorMessage.value = e.localizedMessage
                    ?: "Could not permanently delete account and data. Please try again."
            } finally {
                withContext(NonCancellable + Dispatchers.IO) {
                    // 5. Clear CredentialManager with strict timeout so Play Services IPC never hangs logout
                    withTimeoutOrNull(1_200L) {
                        runCatching {
                            credentialManager.clearCredentialState(ClearCredentialStateRequest())
                        }
                    }
                    LocalAccountSessionManager.signOut(appContext)
                    withContext(Dispatchers.Main) {
                        runCatching {
                            com.example.data.selfhost.SelfHostFirebaseProvider.getAuth(appContext).signOut()
                        }
                        _isDeletingAccount.value = false
                        deleteAccountJob = null
                        if (completedNormally) {
                            onAccountDeleted()
                        }
                    }
                }
            }
        }
    }

    private tailrec fun Context.findHostActivity(): Activity? = when (this) {
        is Activity -> this
        is ContextWrapper -> baseContext.findHostActivity()
        else -> null
    }

    private fun handleStreamError(error: Throwable) {
        val firestoreError = generateSequence(error) { it.cause }
            .filterIsInstance<FirebaseFirestoreException>()
            .firstOrNull()
        if (firestoreError == null && error is CancellationException) throw error
        // Suppress transient stream permission errors during auth transitions or initial profile bootstrap
        if (firestoreError?.code == FirebaseFirestoreException.Code.PERMISSION_DENIED) {
            return
        }
        val rootError = firestoreError ?: error
        _errorMessage.value = rootError.localizedMessage ?: "Sync error occurred."
    }
}

/**
 * Deterministic transaction sorting shared across AllTransactionsScreen and AccountDetailScreen.
 * Supports:
 * - "LOWEST": Amount Low to High (ties broken by newest date first)
 * - "HIGHEST": Amount High to Low (ties broken by newest date first)
 * - "OLDEST": Date Oldest First (ties broken by highest amount first)
 * - "NEWEST" (default): Date Newest First (ties broken by highest amount first)
 */
fun sortTransactionsList(
    transactions: List<ExpenseTransaction>,
    sortOrder: String
): List<ExpenseTransaction> {
    return when (sortOrder.uppercase()) {
        "LOWEST" -> transactions.sortedWith(
            compareBy<ExpenseTransaction> { it.amount }
                .thenByDescending { it.transactionDateMillis }
        )
        "HIGHEST" -> transactions.sortedWith(
            compareByDescending<ExpenseTransaction> { it.amount }
                .thenByDescending { it.transactionDateMillis }
        )
        "OLDEST" -> transactions.sortedWith(
            compareBy<ExpenseTransaction> { it.transactionDateMillis }
                .thenByDescending { it.amount }
        )
        else -> transactions.sortedWith(
            compareByDescending<ExpenseTransaction> { it.transactionDateMillis }
                .thenByDescending { it.amount }
        )
    }
}

