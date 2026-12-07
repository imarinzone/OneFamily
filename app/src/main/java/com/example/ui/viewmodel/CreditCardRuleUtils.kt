package com.example.ui.viewmodel

import com.example.data.model.CreditCardRuleKind
import com.example.data.model.CreditCardRulePeriod
import com.example.data.model.CreditCardRuleProgress
import com.example.data.model.CreditCardSpendRule
import com.example.data.model.ExpenseCategories
import com.example.data.model.ExpenseTransaction
import com.example.data.model.FinancialAccount
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Locale

object CreditCardRulePeriodUtils {

    data class ResolvedRuleWindow(
        val startMillis: Long,
        val endMillis: Long,
        val periodLabel: String,
        val dateRangeLabel: String
    )

    val MONTH_SHORT_NAMES = listOf(
        "Jan", "Feb", "Mar", "Apr", "May", "Jun",
        "Jul", "Aug", "Sep", "Oct", "Nov", "Dec"
    )

    fun matchesAccount(rule: CreditCardSpendRule, account: FinancialAccount): Boolean {
        if (rule.accountId.isNotBlank() && rule.accountId.equals(account.id, ignoreCase = true)) {
            return true
        }
        val ruleName = rule.accountName.trim().lowercase()
        val accName = account.name.trim().lowercase()
        if (ruleName.isNotBlank() && accName.isNotBlank() && ruleName == accName) {
            return true
        }
        if (account.lastFourDigits.length == 4 &&
            ruleName.contains(account.lastFourDigits) &&
            account.bankName.isNotBlank() &&
            ruleName.contains(account.bankName.trim().lowercase())
        ) {
            return true
        }
        return false
    }

    fun resolveWindow(
        rule: CreditCardSpendRule,
        referenceMillis: Long = System.currentTimeMillis()
    ): ResolvedRuleWindow {
        val nowCal = Calendar.getInstance().apply { timeInMillis = referenceMillis }
        val nowYear = nowCal.get(Calendar.YEAR)
        val nowMonth = nowCal.get(Calendar.MONTH) + 1 // 1..12
        val baseStartYear = rule.startYear.coerceIn(2000, 2100)
        val recurringSuffix = if (rule.recurringYearly) {
            if (baseStartYear < nowYear) " · Yearly since $baseStartYear" else " · Recurring Yearly"
        } else {
            ""
        }

        val (startMs, endMs, shortScope) = when (rule.period) {
            CreditCardRulePeriod.YEARLY -> {
                val anchorMonth = rule.startMonth.coerceIn(1, 12)
                val anchorDay = rule.startDay.coerceIn(1, 28)
                val activeYear = if (rule.recurringYearly) {
                    if (anchorMonth > 1 && nowMonth < anchorMonth && nowYear - 1 >= baseStartYear) {
                        nowYear - 1
                    } else {
                        maxOf(baseStartYear, nowYear)
                    }
                } else {
                    baseStartYear
                }
                val startCal = startOfDayCalendar(activeYear, anchorMonth, anchorDay)
                val endCal = (startCal.clone() as Calendar).apply {
                    add(Calendar.YEAR, 1)
                    add(Calendar.MILLISECOND, -1)
                }
                val scopeLabel = if (anchorMonth == 1 && anchorDay == 1) {
                    "$activeYear"
                } else {
                    "${MONTH_SHORT_NAMES[anchorMonth - 1]} $activeYear – ${MONTH_SHORT_NAMES[(anchorMonth + 10) % 12]} ${activeYear + 1}"
                }
                Triple(startCal.timeInMillis, endCal.timeInMillis, scopeLabel)
            }

            CreditCardRulePeriod.QUARTERLY -> {
                val activeYear = if (rule.recurringYearly) maxOf(baseStartYear, nowYear) else baseStartYear
                val effectiveQuarter = if (rule.quarter in 1..4) {
                    rule.quarter
                } else {
                    ((nowMonth - 1) / 3) + 1
                }
                val qStartMonth = (effectiveQuarter - 1) * 3 + 1
                val startCal = startOfDayCalendar(activeYear, qStartMonth, 1)
                val endCal = (startCal.clone() as Calendar).apply {
                    add(Calendar.MONTH, 3)
                    add(Calendar.MILLISECOND, -1)
                }
                val autoTag = if (rule.quarter == 0) "Q$effectiveQuarter $activeYear (Auto)" else "Q$effectiveQuarter $activeYear"
                Triple(startCal.timeInMillis, endCal.timeInMillis, autoTag)
            }

            CreditCardRulePeriod.HALF_YEARLY -> {
                val activeYear = if (rule.recurringYearly) maxOf(baseStartYear, nowYear) else baseStartYear
                val effectiveHalf = if (rule.quarter in 1..2) {
                    rule.quarter
                } else {
                    if (nowMonth <= 6) 1 else 2
                }
                val hStartMonth = if (effectiveHalf == 1) 1 else 7
                val startCal = startOfDayCalendar(activeYear, hStartMonth, 1)
                val endCal = (startCal.clone() as Calendar).apply {
                    add(Calendar.MONTH, 6)
                    add(Calendar.MILLISECOND, -1)
                }
                val autoTag = if (rule.quarter == 0) "H$effectiveHalf $activeYear (Auto)" else "H$effectiveHalf $activeYear"
                Triple(startCal.timeInMillis, endCal.timeInMillis, autoTag)
            }

            CreditCardRulePeriod.MONTHLY -> {
                val activeYear = if (rule.recurringYearly) maxOf(baseStartYear, nowYear) else baseStartYear
                val effectiveMonth = if (rule.startMonth in 1..12) rule.startMonth else nowMonth
                val startCal = startOfDayCalendar(activeYear, effectiveMonth, 1)
                val endCal = (startCal.clone() as Calendar).apply {
                    add(Calendar.MONTH, 1)
                    add(Calendar.MILLISECOND, -1)
                }
                val monthLabel = "${MONTH_SHORT_NAMES[effectiveMonth - 1]} $activeYear" +
                    if (rule.startMonth == 0) " (Auto)" else ""
                Triple(startCal.timeInMillis, endCal.timeInMillis, monthLabel)
            }

            CreditCardRulePeriod.CUSTOM -> {
                if (rule.customStartMillis > 0L && rule.customEndMillis >= rule.customStartMillis) {
                    val baseStart = Calendar.getInstance().apply { timeInMillis = rule.customStartMillis }
                    val baseEnd = Calendar.getInstance().apply { timeInMillis = rule.customEndMillis }
                    val yearDelta = if (rule.recurringYearly) {
                        val baseYr = baseStart.get(Calendar.YEAR)
                        (maxOf(baseStartYear, nowYear) - baseYr).coerceAtLeast(0)
                    } else {
                        0
                    }
                    val startCal = (baseStart.clone() as Calendar).apply {
                        if (yearDelta != 0) add(Calendar.YEAR, yearDelta)
                        set(Calendar.HOUR_OF_DAY, 0)
                        set(Calendar.MINUTE, 0)
                        set(Calendar.SECOND, 0)
                        set(Calendar.MILLISECOND, 0)
                    }
                    val endCal = (baseEnd.clone() as Calendar).apply {
                        if (yearDelta != 0) add(Calendar.YEAR, yearDelta)
                        set(Calendar.HOUR_OF_DAY, 23)
                        set(Calendar.MINUTE, 59)
                        set(Calendar.SECOND, 59)
                        set(Calendar.MILLISECOND, 999)
                    }
                    Triple(startCal.timeInMillis, endCal.timeInMillis, "Custom")
                } else {
                    val anchorMonth = rule.startMonth.coerceIn(1, 12)
                    val anchorDay = rule.startDay.coerceIn(1, 28)
                    val spanMonths = rule.durationMonths.coerceIn(1, 24)
                    val activeYear = if (rule.recurringYearly) {
                        if (nowMonth < anchorMonth && nowYear - 1 >= baseStartYear) {
                            val prevStart = startOfDayCalendar(nowYear - 1, anchorMonth, anchorDay)
                            val prevEnd = (prevStart.clone() as Calendar).apply {
                                add(Calendar.MONTH, spanMonths)
                                add(Calendar.MILLISECOND, -1)
                            }
                            if (referenceMillis in prevStart.timeInMillis..prevEnd.timeInMillis) {
                                nowYear - 1
                            } else {
                                maxOf(baseStartYear, nowYear)
                            }
                        } else {
                            maxOf(baseStartYear, nowYear)
                        }
                    } else {
                        baseStartYear
                    }
                    val startCal = startOfDayCalendar(activeYear, anchorMonth, anchorDay)
                    val endCal = (startCal.clone() as Calendar).apply {
                        add(Calendar.MONTH, spanMonths)
                        add(Calendar.MILLISECOND, -1)
                    }
                    val spanLabel = if (spanMonths == 1) {
                        "${MONTH_SHORT_NAMES[anchorMonth - 1]} $activeYear"
                    } else {
                        "${spanMonths}mo from ${MONTH_SHORT_NAMES[anchorMonth - 1]} $activeYear"
                    }
                    Triple(startCal.timeInMillis, endCal.timeInMillis, spanLabel)
                }
            }
        }

        val fmt = SimpleDateFormat("dd MMM yyyy", Locale.getDefault())
        val rangeText = "${fmt.format(startMs)} – ${fmt.format(endMs)}"
        return ResolvedRuleWindow(
            startMillis = startMs,
            endMillis = endMs,
            periodLabel = "$shortScope$recurringSuffix",
            dateRangeLabel = rangeText
        )
    }

    fun evaluateRulesForAccount(
        account: FinancialAccount,
        allRules: List<CreditCardSpendRule>,
        accountTransactions: List<ExpenseTransaction>,
        referenceMillis: Long = System.currentTimeMillis()
    ): List<CreditCardRuleProgress> {
        val matchingRules = allRules.filter { it.isEnabled && it.amount > 0.0 && matchesAccount(it, account) }
        if (matchingRules.isEmpty()) return emptyList()
        return matchingRules.map { rule ->
            evaluateSingleRule(rule, accountTransactions, referenceMillis)
        }.sortedWith(
            compareBy<CreditCardRuleProgress> { if (it.rule.kind == CreditCardRuleKind.SPEND_TARGET) 0 else 1 }
                .thenBy { it.rule.period.ordinal }
        )
    }

    fun evaluateSingleRule(
        rule: CreditCardSpendRule,
        accountTransactions: List<ExpenseTransaction>,
        referenceMillis: Long = System.currentTimeMillis()
    ): CreditCardRuleProgress {
        val window = resolveWindow(rule, referenceMillis)
        val spent = accountTransactions
            .filter { tx ->
                !tx.isExcludedFromExpense &&
                    !tx.type.equals("INCOME", ignoreCase = true) &&
                    !ExpenseCategories.isIncomeCategory(tx.category) &&
                    tx.transactionDateMillis in window.startMillis..window.endMillis
            }
            .sumOf { it.effectiveExpenseAmount() }
        return CreditCardRuleProgress(
            rule = rule,
            spent = spent,
            periodLabel = window.periodLabel,
            dateRangeLabel = window.dateRangeLabel,
            windowStartMillis = window.startMillis,
            windowEndMillis = window.endMillis
        )
    }

    fun defaultRuleLabel(
        kind: CreditCardRuleKind,
        period: CreditCardRulePeriod,
        quarter: Int = 0,
        startMonth: Int = 1
    ): String {
        val suffix = if (kind == CreditCardRuleKind.SPEND_TARGET) "Target" else "Limit"
        return when (period) {
            CreditCardRulePeriod.YEARLY -> "Annual Spend $suffix"
            CreditCardRulePeriod.QUARTERLY -> if (quarter in 1..4) "Q$quarter Spend $suffix" else "Quarterly Spend $suffix"
            CreditCardRulePeriod.HALF_YEARLY -> if (quarter in 1..2) "H$quarter Spend $suffix" else "Half-Yearly $suffix"
            CreditCardRulePeriod.MONTHLY -> if (startMonth in 1..12) "${MONTH_SHORT_NAMES[startMonth - 1]} Spend $suffix" else "Monthly Spend $suffix"
            CreditCardRulePeriod.CUSTOM -> "Custom Spend $suffix"
        }
    }

    private fun startOfDayCalendar(year: Int, month1Based: Int, dayOfMonth: Int): Calendar {
        return Calendar.getInstance().apply {
            set(Calendar.YEAR, year)
            set(Calendar.MONTH, (month1Based - 1).coerceIn(0, 11))
            val maxDay = getActualMaximum(Calendar.DAY_OF_MONTH)
            set(Calendar.DAY_OF_MONTH, dayOfMonth.coerceIn(1, maxDay))
            set(Calendar.HOUR_OF_DAY, 0)
            set(Calendar.MINUTE, 0)
            set(Calendar.SECOND, 0)
            set(Calendar.MILLISECOND, 0)
        }
    }
}
