package com.example.ui.screens

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.CalendarMonth
import androidx.compose.material.icons.filled.ChevronLeft
import androidx.compose.material.icons.filled.ChevronRight
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.ExpandLess
import androidx.compose.material.icons.filled.ExpandMore
import androidx.compose.material.icons.filled.Link
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material.icons.filled.Sms
import androidx.compose.material.icons.filled.Tune
import androidx.compose.material.icons.filled.Visibility
import androidx.compose.material.icons.filled.VisibilityOff
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.data.local.LocalAccountSessionManager
import com.example.data.model.AccountSectionType
import com.example.data.model.CreditCardSpendRule
import com.example.data.model.ExpenseCategories
import com.example.data.model.ExpenseTransaction
import com.example.data.model.FinancialAccount
import com.example.ui.components.AddEditCreditCardRuleDialog
import com.example.ui.components.BillingCycleCalendarDialog
import com.example.ui.components.BillingCycleCalendarGrid
import com.example.ui.components.CircularTonalIconButton
import com.example.ui.components.CreditCardAdvancedRulesCard
import com.example.ui.components.ExpenseTransactionItemCard
import com.example.ui.components.LiquidTankCardOverlay
import com.example.ui.components.PerforatedSectionHeader
import com.example.ui.components.SquircleIconBadge
import com.example.ui.components.TransactionSortSelectorButton
import com.example.ui.components.formatCompactCurrency
import com.example.ui.components.formatCurrency
import com.example.ui.theme.BudgetDangerCoral
import com.example.ui.theme.BudgetSafeGreen
import com.example.ui.theme.BudgetWarnAmber
import com.example.ui.theme.LocalAppDimens
import com.example.ui.theme.ReceiptMonoFontFamily
import com.example.ui.theme.groupedCardShape
import com.example.ui.theme.rememberAppHapticPerformer
import com.example.ui.viewmodel.AccountLimitPeriodUtils
import com.example.ui.viewmodel.AccountSpendSummary
import com.example.ui.viewmodel.YearMonthPeriod
import com.example.ui.viewmodel.sortTransactionsList

enum class AccountDetailPeriodMode {
    MONTHLY,
    BILLING_CYCLE
}

private data class AccountGraphBar(
    val key: String,
    val label: String,
    val subLabel: String = "",
    val spent: Double,
    val income: Double,
    val isSelected: Boolean,
    val onClick: () -> Unit
)

/**
 * Dedicated Account Detail Screen opened when a user clicks an account card on AccountsTabScreen.
 * Features:
 * - Period mode switcher: Calendar Monthly OR Credit Card / Account Billing Cycle (based on billingCycleDay 1..31)
 * - 6-period interactive Spend Trend Bar Chart + Daily Spend Sparkline Bars inside the active period
 * - Calendar View picker dialog (1..31) to customize the monthly billing cycle date
 * - All transactions for that account filtered to the selected Month or Billing Cycle period
 */
@Composable
fun AccountDetailScreen(
    summary: AccountSpendSummary,
    currencySymbol: String,
    availableCategories: List<String> = ExpenseCategories.ALL,
    referenceMillis: Long = System.currentTimeMillis(),
    onBackClick: () -> Unit = {},
    onSaveSpendLimitAndCycle: (account: FinancialAccount, monthlyLimit: Double, billingCycleDay: Int) -> Unit = { _, _, _ -> },
    onToggleAccountHidden: (AccountSpendSummary, Boolean) -> Unit = { _, _ -> },
    onDeleteOrUntrackAccount: (AccountSpendSummary) -> Unit = {},
    onEditTransaction: (ExpenseTransaction) -> Unit = {},
    onQuickChangeCategory: (ExpenseTransaction) -> Unit = {},
    onToggleExcludeTransaction: (ExpenseTransaction) -> Unit = {},
    onLinkDuplicateTransaction: (ExpenseTransaction) -> Unit = {},
    onUnlinkDuplicateTransaction: (ExpenseTransaction) -> Unit = {},
    onLinkRefundTransaction: (ExpenseTransaction) -> Unit = {},
    onUnlinkRefundTransaction: (ExpenseTransaction) -> Unit = {},
    onDeleteTransaction: (ExpenseTransaction) -> Unit = {}
) {
    val dimens = LocalAppDimens.current
    val performHaptic = rememberAppHapticPerformer()
    val account = summary.account
    val isCreditCard = summary.section == AccountSectionType.CREDIT_CARD
    val hasBillingCycleMode = isCreditCard || account.billingCycleDay > 1

    var periodMode by rememberSaveable(account.id) {
        mutableStateOf(
            if (isCreditCard || account.billingCycleDay > 1) {
                AccountDetailPeriodMode.BILLING_CYCLE
            } else {
                AccountDetailPeriodMode.MONTHLY
            }
        )
    }
    var selectedMonthOffset by rememberSaveable(account.id) { mutableIntStateOf(0) }
    var selectedCycleOffset by rememberSaveable(account.id) { mutableIntStateOf(0) }
    var selectedTypeFilter by rememberSaveable(account.id) { mutableStateOf("All") }
    var selectedSortOrder by rememberSaveable(account.id) { mutableStateOf("NEWEST") }

    val context = LocalContext.current
    val expertFeatureFlags by LocalAccountSessionManager.expertFeatureFlags.collectAsStateWithLifecycle()
    var showCycleCalendarDialog by remember { mutableStateOf(false) }
    var showLimitEditDialog by remember { mutableStateOf(false) }
    var showDeleteDialog by remember { mutableStateOf(false) }
    var showAddEditCcRuleDialog by remember { mutableStateOf(false) }
    var editingCcRule by remember { mutableStateOf<CreditCardSpendRule?>(null) }

    val historyTransactions = remember(summary.allTransactions, summary.transactions) {
        (if (summary.allTransactions.isNotEmpty()) summary.allTransactions else summary.transactions)
            .sortedByDescending { it.transactionDateMillis }
    }

    val currentMonthPeriod = remember(referenceMillis) { YearMonthPeriod.fromMillis(referenceMillis) }
    val minMonthOffset = remember(currentMonthPeriod) {
        ((YearMonthPeriod.MIN_HISTORY_YEAR - currentMonthPeriod.year) * 12 +
            (java.util.Calendar.JANUARY - currentMonthPeriod.month)).coerceAtMost(0)
    }
    val anchorCycleYearMonth = remember(account.billingCycleDay, referenceMillis) {
        AccountLimitPeriodUtils.computeBillingCycleStartYearMonth(
            billingCycleDay = account.billingCycleDay,
            referenceMillis = referenceMillis
        )
    }
    val minCycleOffset = remember(anchorCycleYearMonth) {
        val (anchorYear, anchorMonth) = anchorCycleYearMonth
        ((YearMonthPeriod.MIN_HISTORY_YEAR - anchorYear) * 12 +
            (java.util.Calendar.JANUARY - anchorMonth)).coerceAtMost(0)
    }
    fun shiftMonthPeriod(base: YearMonthPeriod, offset: Int): YearMonthPeriod {
        val totalMonths = (base.year * 12 + base.month + offset)
            .coerceAtLeast(YearMonthPeriod.MIN_HISTORY_YEAR * 12 + java.util.Calendar.JANUARY)
        val year = totalMonths / 12
        val month = totalMonths % 12
        return YearMonthPeriod(year = year, month = month)
    }

    val activePeriodBounds = remember(
        periodMode,
        selectedMonthOffset,
        selectedCycleOffset,
        account.billingCycleDay,
        referenceMillis
    ) {
        if (periodMode == AccountDetailPeriodMode.BILLING_CYCLE) {
            AccountLimitPeriodUtils.computeBillingCycleBoundsForOffset(
                billingCycleDay = account.billingCycleDay,
                cycleOffset = selectedCycleOffset,
                referenceMillis = referenceMillis
            )
        } else {
            val targetYm = shiftMonthPeriod(currentMonthPeriod, selectedMonthOffset)
            com.example.ui.viewmodel.DateRangeFilterUtils.computeBoundsMillis(
                preset = com.example.ui.viewmodel.DateRangePreset.MONTH,
                selectedPeriod = targetYm,
                referenceMillis = referenceMillis
            ) ?: (0L to Long.MAX_VALUE)
        }
    }

    val activePeriodTitle = remember(
        periodMode,
        selectedMonthOffset,
        selectedCycleOffset,
        account.billingCycleDay,
        referenceMillis
    ) {
        if (periodMode == AccountDetailPeriodMode.BILLING_CYCLE) {
            AccountLimitPeriodUtils.formatBillingCycleRange(
                billingCycleDay = account.billingCycleDay,
                cycleOffset = selectedCycleOffset,
                referenceMillis = referenceMillis,
                includeYear = true
            )
        } else {
            shiftMonthPeriod(currentMonthPeriod, selectedMonthOffset).formatDisplay()
        }
    }

    fun isIncomeTx(tx: ExpenseTransaction): Boolean =
        tx.type.equals("INCOME", ignoreCase = true) || ExpenseCategories.isIncomeCategory(tx.category)

    val periodTransactions = remember(historyTransactions, activePeriodBounds) {
        historyTransactions.filter { tx ->
            tx.transactionDateMillis in activePeriodBounds.first..activePeriodBounds.second
        }
    }

    val filteredPeriodTransactions = remember(periodTransactions, selectedTypeFilter, selectedSortOrder) {
        val typeFiltered = when (selectedTypeFilter.uppercase()) {
            "EXPENSE" -> periodTransactions.filter { !isIncomeTx(it) && !it.isExcludedFromExpense }
            "INCOME" -> periodTransactions.filter { isIncomeTx(it) && !it.isExcludedFromExpense }
            "EXCLUDED" -> periodTransactions.filter { it.isExcludedFromExpense }
            else -> periodTransactions
        }
        sortTransactionsList(typeFiltered, selectedSortOrder)
    }

    val periodSpent = remember(periodTransactions) {
        periodTransactions.filter { !isIncomeTx(it) && !it.isExcludedFromExpense }.sumOf { it.effectiveExpenseAmount() }
    }
    val periodIncome = remember(periodTransactions) {
        periodTransactions.filter { isIncomeTx(it) && !it.isExcludedFromExpense }.sumOf { it.amount }
    }
    val excludedCount = remember(periodTransactions) {
        periodTransactions.count { it.isExcludedFromExpense }
    }
    val currentCycleBounds = remember(account.billingCycleDay, referenceMillis) {
        AccountLimitPeriodUtils.computeBillingCycleBoundsForOffset(
            billingCycleDay = account.billingCycleDay,
            cycleOffset = 0,
            referenceMillis = referenceMillis
        )
    }
    val currentCycleSpent = remember(historyTransactions, currentCycleBounds) {
        historyTransactions
            .filter { tx ->
                tx.transactionDateMillis in currentCycleBounds.first..currentCycleBounds.second &&
                    !isIncomeTx(tx) &&
                    !tx.isExcludedFromExpense
            }
            .sumOf { it.effectiveExpenseAmount() }
    }
    val currentCycleRangeTitle = remember(account.billingCycleDay, referenceMillis) {
        AccountLimitPeriodUtils.formatBillingCycleRange(
            billingCycleDay = account.billingCycleDay,
            cycleOffset = 0,
            referenceMillis = referenceMillis,
            includeYear = false
        )
    }

    // Build full bar series from Jan 2000 (smooth LazyRow) for BOTH Monthly and Billing Cycle modes
    val graphBars = remember(
        historyTransactions,
        periodMode,
        selectedMonthOffset,
        selectedCycleOffset,
        account.billingCycleDay,
        referenceMillis,
        minMonthOffset,
        minCycleOffset,
        anchorCycleYearMonth
    ) {
        if (periodMode == AccountDetailPeriodMode.BILLING_CYCLE) {
            val cycleDay = account.billingCycleDay.coerceIn(1, 31)
            val (anchorYear, anchorMonth) = anchorCycleYearMonth
            val spentByCycleYm = HashMap<YearMonthPeriod, Double>()
            val incomeByCycleYm = HashMap<YearMonthPeriod, Double>()
            historyTransactions.forEach { tx ->
                if (tx.isExcludedFromExpense) return@forEach
                val (cy, cm) = AccountLimitPeriodUtils.computeBillingCycleStartYearMonth(
                    billingCycleDay = cycleDay,
                    referenceMillis = tx.transactionDateMillis
                )
                val cym = YearMonthPeriod(year = cy, month = cm)
                if (cym < YearMonthPeriod.MIN_HISTORY_PERIOD) return@forEach
                if (isIncomeTx(tx)) {
                    incomeByCycleYm[cym] = (incomeByCycleYm[cym] ?: 0.0) + tx.amount
                } else {
                    spentByCycleYm[cym] = (spentByCycleYm[cym] ?: 0.0) + tx.effectiveExpenseAmount()
                }
            }
            val endOffset = maxOf(0, selectedCycleOffset)
            val clampedSelectedOffset = selectedCycleOffset.coerceAtLeast(minCycleOffset)
            val anchorTotalMonths = anchorYear * 12 + anchorMonth
            val result = ArrayList<AccountGraphBar>((endOffset - minCycleOffset + 1).coerceAtLeast(1))
            for (off in minCycleOffset..endOffset) {
                val totalMonths = anchorTotalMonths + off
                val cYear = totalMonths / 12
                val cMonth = totalMonths % 12
                val cym = YearMonthPeriod(year = cYear, month = cMonth)
                val effDay = minOf(cycleDay, daysInCalendarMonth(cYear, cMonth))
                val shortYr = if (cMonth == java.util.Calendar.JANUARY || off == clampedSelectedOffset) {
                    cYear.toString()
                } else {
                    "'%02d".format(cYear % 100)
                }
                result.add(
                    AccountGraphBar(
                        key = "cycle_${cYear}_${cMonth}",
                        label = "%02d %s".format(effDay, cym.formatShortMonth()),
                        subLabel = shortYr,
                        spent = spentByCycleYm[cym] ?: 0.0,
                        income = incomeByCycleYm[cym] ?: 0.0,
                        isSelected = off == clampedSelectedOffset,
                        onClick = { selectedCycleOffset = off }
                    )
                )
            }
            result
        } else {
            val spentByYm = HashMap<YearMonthPeriod, Double>()
            val incomeByYm = HashMap<YearMonthPeriod, Double>()
            historyTransactions.forEach { tx ->
                if (tx.isExcludedFromExpense) return@forEach
                val ym = YearMonthPeriod.fromMillis(tx.transactionDateMillis)
                if (ym < YearMonthPeriod.MIN_HISTORY_PERIOD) return@forEach
                if (isIncomeTx(tx)) {
                    incomeByYm[ym] = (incomeByYm[ym] ?: 0.0) + tx.amount
                } else {
                    spentByYm[ym] = (spentByYm[ym] ?: 0.0) + tx.effectiveExpenseAmount()
                }
            }
            val endOffset = maxOf(0, selectedMonthOffset)
            val clampedSelectedOffset = selectedMonthOffset.coerceAtLeast(minMonthOffset)
            val result = ArrayList<AccountGraphBar>((endOffset - minMonthOffset + 1).coerceAtLeast(1))
            for (off in minMonthOffset..endOffset) {
                val ym = shiftMonthPeriod(currentMonthPeriod, off)
                val shortYr = if (ym.month == java.util.Calendar.JANUARY || off == clampedSelectedOffset) {
                    ym.year.toString()
                } else {
                    "'%02d".format(ym.year % 100)
                }
                result.add(
                    AccountGraphBar(
                        key = "month_${ym.year}_${ym.month}",
                        label = ym.formatShortMonth(),
                        subLabel = shortYr,
                        spent = spentByYm[ym] ?: 0.0,
                        income = incomeByYm[ym] ?: 0.0,
                        isSelected = off == clampedSelectedOffset,
                        onClick = { selectedMonthOffset = off }
                    )
                )
            }
            result
        }
    }

    // Daily spend buckets inside the active period for the inline Canvas bar chart
    val dailySpendValues = remember(periodTransactions, activePeriodBounds) {
        val spanDays = (((activePeriodBounds.second - activePeriodBounds.first) / 86_400_000L).toInt() + 1)
            .coerceIn(1, 31)
        val buckets = DoubleArray(spanDays)
        periodTransactions
            .filter { !isIncomeTx(it) && !it.isExcludedFromExpense }
            .forEach { tx ->
                val dayIndex = ((tx.transactionDateMillis - activePeriodBounds.first) / 86_400_000L)
                    .toInt()
                    .coerceIn(0, spanDays - 1)
                buckets[dayIndex] += tx.effectiveExpenseAmount()
            }
        buckets.toList()
    }

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .statusBarsPadding()
            .testTag("account_detail_screen"),
        contentPadding = PaddingValues(bottom = 36.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        // 1. Top App Bar
        item {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 12.dp, vertical = 8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                CircularTonalIconButton(
                    icon = Icons.AutoMirrored.Filled.ArrowBack,
                    contentDescription = "Back to Accounts",
                    onClick = onBackClick,
                    modifier = Modifier.testTag("account_detail_back_button")
                )
                Spacer(modifier = Modifier.width(10.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = account.name,
                        style = MaterialTheme.typography.titleLarge,
                        fontWeight = FontWeight.Bold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.testTag("account_detail_title")
                    )
                    val subtitle = buildList {
                        add(summary.section.title)
                        if (account.lastFourDigits.isNotBlank()) add("••${account.lastFourDigits}")
                        if (summary.linkedBankDisplayName.isNotBlank()) add("Linked ${summary.linkedBankDisplayName}")
                    }.joinToString(" • ")
                    Text(
                        text = subtitle,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                if (isCreditCard || hasBillingCycleMode) {
                    CircularTonalIconButton(
                        icon = Icons.Default.CalendarMonth,
                        contentDescription = "Set Billing Cycle Date",
                        onClick = { showCycleCalendarDialog = true },
                        modifier = Modifier.testTag("account_detail_cycle_calendar_icon_button")
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                }
                var menuExpanded by remember { mutableStateOf(false) }
                Box {
                    IconButton(
                        onClick = {
                            performHaptic()
                            menuExpanded = true
                        },
                        modifier = Modifier.testTag("account_detail_menu_button")
                    ) {
                        Icon(Icons.Default.MoreVert, contentDescription = "Account Actions")
                    }
                    DropdownMenu(
                        expanded = menuExpanded,
                        onDismissRequest = { menuExpanded = false }
                    ) {
                        DropdownMenuItem(
                            text = { Text(if (isCreditCard) "Edit Limit & Billing Cycle" else "Edit Spend Limit") },
                            leadingIcon = { Icon(Icons.Default.Edit, contentDescription = null) },
                            onClick = {
                                menuExpanded = false
                                showLimitEditDialog = true
                            }
                        )
                        if (isCreditCard) {
                            DropdownMenuItem(
                                text = { Text("Change Cycle Date (Day ${account.billingCycleDay})") },
                                leadingIcon = { Icon(Icons.Default.CalendarMonth, contentDescription = null) },
                                onClick = {
                                    menuExpanded = false
                                    showCycleCalendarDialog = true
                                }
                            )
                        }
                        DropdownMenuItem(
                            text = { Text(if (summary.isHidden) "Show Account" else "Hide Account") },
                            leadingIcon = {
                                Icon(
                                    imageVector = if (summary.isHidden) Icons.Default.Visibility else Icons.Default.VisibilityOff,
                                    contentDescription = null
                                )
                            },
                            onClick = {
                                menuExpanded = false
                                onToggleAccountHidden(summary, !summary.isHidden)
                            }
                        )
                        DropdownMenuItem(
                            text = { Text("Delete / Untrack", color = MaterialTheme.colorScheme.error) },
                            leadingIcon = {
                                Icon(
                                    imageVector = Icons.Default.DeleteOutline,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.error
                                )
                            },
                            onClick = {
                                menuExpanded = false
                                showDeleteDialog = true
                            }
                        )
                    }
                }
            }
        }

        // 1B. Prominent Account Balance Hero & Last Linked Balance Raw SMS (latest 3 kept)
        val recentBalanceSms = account.parsedRecentBalanceSms()
        if (account.balance != 0.0 || recentBalanceSms.isNotEmpty() || !isCreditCard) {
            item(key = "account_detail_balance_hero_card") {
                var smsHistoryExpanded by rememberSaveable(account.id) { mutableStateOf(false) }
                Card(
                    shape = RoundedCornerShape(24.dp),
                    colors = CardDefaults.cardColors(
                        containerColor = MaterialTheme.colorScheme.surfaceContainerLow
                    ),
                    elevation = CardDefaults.cardElevation(defaultElevation = 0.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = dimens.horizontalPadding)
                        .testTag("account_detail_balance_hero")
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = if (isCreditCard) "Available Limit / Balance" else "Available Balance",
                                style = MaterialTheme.typography.labelLarge,
                                fontWeight = FontWeight.SemiBold,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            val updatedMillis = account.lastBalanceSmsReceivedAtMillis
                                .takeIf { it > 0L }
                                ?: recentBalanceSms.firstOrNull()?.receivedAtMillis
                                ?: 0L
                            if (updatedMillis > 0L) {
                                Text(
                                    text = formatAccountSmsDateTime(updatedMillis),
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                        Text(
                            text = formatCurrency(account.balance, currencySymbol),
                            style = MaterialTheme.typography.headlineMedium.copy(
                                fontFamily = ReceiptMonoFontFamily
                            ),
                            fontWeight = FontWeight.ExtraBold,
                            color = MaterialTheme.colorScheme.onSurface,
                            maxLines = 1,
                            softWrap = false,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.testTag("account_detail_balance_amount")
                        )

                        if (recentBalanceSms.isNotEmpty()) {
                            val latestSms = recentBalanceSms.first()
                            Surface(
                                shape = RoundedCornerShape(16.dp),
                                color = MaterialTheme.colorScheme.surfaceContainerLowest,
                                border = BorderStroke(
                                    1.dp,
                                    MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.65f)
                                ),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(16.dp))
                                    .clickable {
                                        performHaptic()
                                        smsHistoryExpanded = !smsHistoryExpanded
                                    }
                                    .testTag("account_detail_last_balance_sms")
                            ) {
                                Column(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(12.dp),
                                    verticalArrangement = Arrangement.spacedBy(6.dp)
                                ) {
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.SpaceBetween
                                    ) {
                                        Row(
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                                            modifier = Modifier.weight(1f)
                                        ) {
                                            Icon(
                                                imageVector = Icons.Default.Sms,
                                                contentDescription = "Last balance raw SMS",
                                                tint = MaterialTheme.colorScheme.primary,
                                                modifier = Modifier.size(16.dp)
                                            )
                                            Text(
                                                text = buildString {
                                                    append("Last Balance SMS")
                                                    if (latestSms.sender.isNotBlank()) {
                                                        append(" • ${latestSms.sender}")
                                                    }
                                                },
                                                style = MaterialTheme.typography.labelSmall,
                                                fontWeight = FontWeight.Bold,
                                                color = MaterialTheme.colorScheme.primary,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis
                                            )
                                        }
                                        Row(
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.spacedBy(4.dp)
                                        ) {
                                            Surface(
                                                shape = RoundedCornerShape(50),
                                                color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.7f)
                                            ) {
                                                Text(
                                                    text = "${recentBalanceSms.size}/3 kept",
                                                    style = MaterialTheme.typography.labelSmall.copy(fontFamily = ReceiptMonoFontFamily),
                                                    fontWeight = FontWeight.Bold,
                                                    color = MaterialTheme.colorScheme.onPrimaryContainer,
                                                    modifier = Modifier.padding(horizontal = 7.dp, vertical = 1.dp)
                                                )
                                            }
                                            if (recentBalanceSms.size > 1) {
                                                Icon(
                                                    imageVector = if (smsHistoryExpanded) Icons.Default.ExpandLess else Icons.Default.ExpandMore,
                                                    contentDescription = if (smsHistoryExpanded) "Hide earlier balance SMS" else "Show earlier balance SMS",
                                                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                                    modifier = Modifier.size(18.dp)
                                                )
                                            }
                                        }
                                    }

                                    Text(
                                        text = latestSms.body,
                                        style = MaterialTheme.typography.bodySmall.copy(fontFamily = ReceiptMonoFontFamily),
                                        color = MaterialTheme.colorScheme.onSurface
                                    )

                                    AnimatedVisibility(visible = smsHistoryExpanded && recentBalanceSms.size > 1) {
                                        Column(
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .padding(top = 4.dp),
                                            verticalArrangement = Arrangement.spacedBy(6.dp)
                                        ) {
                                            Text(
                                                text = "Previous Linked Balance SMS (older auto-deleted)",
                                                style = MaterialTheme.typography.labelSmall,
                                                fontWeight = FontWeight.SemiBold,
                                                color = MaterialTheme.colorScheme.onSurfaceVariant
                                            )
                                            recentBalanceSms.drop(1).forEachIndexed { idx, older ->
                                                Surface(
                                                    shape = RoundedCornerShape(12.dp),
                                                    color = MaterialTheme.colorScheme.surfaceContainerLow,
                                                    modifier = Modifier.fillMaxWidth()
                                                ) {
                                                    Column(
                                                        modifier = Modifier.padding(10.dp),
                                                        verticalArrangement = Arrangement.spacedBy(3.dp)
                                                    ) {
                                                        Row(
                                                            modifier = Modifier.fillMaxWidth(),
                                                            horizontalArrangement = Arrangement.SpaceBetween,
                                                            verticalAlignment = Alignment.CenterVertically
                                                        ) {
                                                            Text(
                                                                text = buildString {
                                                                    append("#${idx + 2}")
                                                                    if (older.sender.isNotBlank()) append(" • ${older.sender}")
                                                                },
                                                                style = MaterialTheme.typography.labelSmall,
                                                                fontWeight = FontWeight.SemiBold,
                                                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                                                maxLines = 1,
                                                                overflow = TextOverflow.Ellipsis,
                                                                modifier = Modifier.weight(1f)
                                                            )
                                                            if (older.receivedAtMillis > 0L) {
                                                                Text(
                                                                    text = formatAccountSmsDateTime(older.receivedAtMillis),
                                                                    style = MaterialTheme.typography.labelSmall,
                                                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                                                )
                                                            }
                                                        }
                                                        Text(
                                                            text = older.body,
                                                            style = MaterialTheme.typography.bodySmall.copy(fontFamily = ReceiptMonoFontFamily),
                                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                                        )
                                                    }
                                                }
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }

        // 2. Period Mode Switcher (Monthly vs Account Cycle) + Period Stepper + Calendar Cycle Trigger
        item {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = dimens.horizontalPadding),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                if (hasBillingCycleMode) {
                    SingleChoiceSegmentedButtonRow(
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("account_detail_period_mode_switcher")
                    ) {
                        SegmentedButton(
                            selected = periodMode == AccountDetailPeriodMode.BILLING_CYCLE,
                            onClick = {
                                performHaptic()
                                periodMode = AccountDetailPeriodMode.BILLING_CYCLE
                            },
                            shape = SegmentedButtonDefaults.itemShape(index = 0, count = 2),
                            modifier = Modifier.testTag("account_detail_mode_billing_cycle")
                        ) {
                            Text(
                                text = "Billing Cycle (Day ${account.billingCycleDay})",
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                        SegmentedButton(
                            selected = periodMode == AccountDetailPeriodMode.MONTHLY,
                            onClick = {
                                performHaptic()
                                periodMode = AccountDetailPeriodMode.MONTHLY
                            },
                            shape = SegmentedButtonDefaults.itemShape(index = 1, count = 2),
                            modifier = Modifier.testTag("account_detail_mode_monthly")
                        ) {
                            Text(
                                text = "Monthly",
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                }

                Surface(
                    shape = RoundedCornerShape(20.dp),
                    color = MaterialTheme.colorScheme.surfaceContainerLow,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 8.dp, vertical = 6.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        val canStepPrevious = if (periodMode == AccountDetailPeriodMode.BILLING_CYCLE) {
                            selectedCycleOffset > minCycleOffset
                        } else {
                            selectedMonthOffset > minMonthOffset
                        }
                        IconButton(
                            onClick = {
                                performHaptic()
                                if (periodMode == AccountDetailPeriodMode.BILLING_CYCLE) {
                                    selectedCycleOffset = (selectedCycleOffset - 1).coerceAtLeast(minCycleOffset)
                                } else {
                                    selectedMonthOffset = (selectedMonthOffset - 1).coerceAtLeast(minMonthOffset)
                                }
                            },
                            enabled = canStepPrevious,
                            modifier = Modifier.testTag("account_detail_prev_period_button")
                        ) {
                            Icon(Icons.Default.ChevronLeft, contentDescription = "Previous Period")
                        }
                        Column(
                            horizontalAlignment = Alignment.CenterHorizontally,
                            modifier = Modifier.weight(1f)
                        ) {
                            Text(
                                text = activePeriodTitle,
                                style = MaterialTheme.typography.titleSmall.copy(fontFamily = ReceiptMonoFontFamily),
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.onSurface,
                                modifier = Modifier.testTag("account_detail_period_label")
                            )
                            Text(
                                text = if (periodMode == AccountDetailPeriodMode.BILLING_CYCLE) {
                                    "Monthly Cycle • Starts Day ${account.billingCycleDay}"
                                } else {
                                    "Calendar Month View"
                                },
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        IconButton(
                            onClick = {
                                performHaptic()
                                if (periodMode == AccountDetailPeriodMode.BILLING_CYCLE) {
                                    selectedCycleOffset += 1
                                } else {
                                    selectedMonthOffset += 1
                                }
                            },
                            modifier = Modifier.testTag("account_detail_next_period_button")
                        ) {
                            Icon(Icons.Default.ChevronRight, contentDescription = "Next Period")
                        }
                    }
                }

                if (isCreditCard) {
                    FilledTonalButton(
                        onClick = {
                            performHaptic()
                            showCycleCalendarDialog = true
                        },
                        shape = RoundedCornerShape(50),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("account_detail_set_cycle_date_button")
                    ) {
                        Icon(
                            imageVector = Icons.Default.CalendarMonth,
                            contentDescription = null,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(
                            text = "Cycle Date: Day ${account.billingCycleDay} • Change",
                            fontWeight = FontWeight.SemiBold,
                            textAlign = TextAlign.Center,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
            }
        }

        // 3. Interactive Account Graph Card (6-Period Trend Strip + Daily Activity Bars + Limit Tracker)
        item {
            val effectiveCardLimitSpent = if (isCreditCard && periodMode == AccountDetailPeriodMode.MONTHLY) {
                currentCycleSpent
            } else {
                periodSpent
            }
            val effectiveCardLimitPct = if (summary.limit > 0.0) {
                ((effectiveCardLimitSpent / summary.limit) * 100.0).toInt()
            } else {
                0
            }
            Card(
                shape = RoundedCornerShape(24.dp),
                colors = CardDefaults.cardColors(
                    containerColor = MaterialTheme.colorScheme.surfaceContainerLow
                ),
                elevation = CardDefaults.cardElevation(defaultElevation = 0.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = dimens.horizontalPadding)
                    .testTag("account_detail_graph_card")
            ) {
                Box(modifier = Modifier.fillMaxWidth()) {
                    if (summary.limit > 0.0) {
                        LiquidTankCardOverlay(
                            fillFraction = (effectiveCardLimitSpent / summary.limit).toFloat().coerceIn(0f, 1f),
                            isOverLimit = effectiveCardLimitSpent >= summary.limit,
                            isNearAlert = effectiveCardLimitPct >= summary.alertThresholdPercent,
                            modifier = Modifier
                                .matchParentSize()
                                .testTag("account_detail_liquid_tank")
                        )
                    }
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "Account Spend Graph",
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.Bold
                            )
                            Text(
                                text = if (periodMode == AccountDetailPeriodMode.BILLING_CYCLE) {
                                    "Billing cycles from Jan 2000 • scroll & tap bar"
                                } else {
                                    "Monthly from Jan 2000 • scroll & tap bar"
                                },
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 2,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                        Spacer(modifier = Modifier.width(8.dp))
                        FilledTonalButton(
                            onClick = {
                                performHaptic()
                                showLimitEditDialog = true
                            },
                            shape = RoundedCornerShape(50),
                            modifier = Modifier.testTag("account_detail_edit_limit_button")
                        ) {
                            Icon(
                                imageVector = if (summary.limit > 0.0) Icons.Default.Edit else Icons.Default.Add,
                                contentDescription = null,
                                modifier = Modifier.size(16.dp)
                            )
                            Spacer(modifier = Modifier.width(4.dp))
                            Text(
                                text = if (summary.limit > 0.0) {
                                    formatCurrency(summary.limit, currencySymbol)
                                } else if (isCreditCard) {
                                    "Set Cycle Limit"
                                } else {
                                    "Set Limit"
                                },
                                style = MaterialTheme.typography.labelMedium
                            )
                        }
                    }

                    // Smooth LazyRow Interactive Period Bar Strip (supports Jan 2000..present smoothly in both modes)
                    val selectedBarIdx = remember(graphBars) {
                        graphBars.indexOfFirst { it.isSelected }.takeIf { it >= 0 }
                            ?: (graphBars.size - 1).coerceAtLeast(0)
                    }
                    val selectedBarKey = graphBars.getOrNull(selectedBarIdx)?.key
                    val barListState = rememberLazyListState(
                        initialFirstVisibleItemIndex = (selectedBarIdx - 4).coerceAtLeast(0)
                    )
                    var lastScrolledBarKey by remember(periodMode) { mutableStateOf<String?>(null) }
                    val visibleMaxBarSpend by remember(graphBars, selectedBarIdx) {
                        derivedStateOf {
                            val visibleItems = barListState.layoutInfo.visibleItemsInfo
                            val visibleBars = if (visibleItems.isNotEmpty()) {
                                visibleItems.mapNotNull { info -> graphBars.getOrNull(info.index) }
                            } else {
                                val startIdx = (selectedBarIdx - 4).coerceAtLeast(0)
                                val endIdx = (startIdx + 6).coerceAtMost(graphBars.size)
                                if (startIdx < endIdx) graphBars.subList(startIdx, endIdx) else graphBars
                            }.ifEmpty { graphBars }
                            (visibleBars.maxOfOrNull { it.spent } ?: 1.0).coerceAtLeast(1.0)
                        }
                    }
                    val animatedMaxBarSpend by animateFloatAsState(
                        targetValue = visibleMaxBarSpend.toFloat(),
                        animationSpec = spring(
                            dampingRatio = Spring.DampingRatioNoBouncy,
                            stiffness = Spring.StiffnessMediumLow
                        ),
                        label = "account_detail_bar_visible_max"
                    )
                    val maxBarSpend = animatedMaxBarSpend.toDouble().coerceAtLeast(1.0)
                    LaunchedEffect(periodMode, selectedBarKey, graphBars.size) {
                        if (graphBars.isEmpty()) return@LaunchedEffect
                        if (lastScrolledBarKey == null) {
                            barListState.scrollToItem((selectedBarIdx - 4).coerceAtLeast(0))
                            lastScrolledBarKey = selectedBarKey
                        } else if (selectedBarKey != lastScrolledBarKey) {
                            val visibleIndices = barListState.layoutInfo.visibleItemsInfo.map { it.index }
                            if (selectedBarIdx !in visibleIndices) {
                                barListState.animateScrollToItem((selectedBarIdx - 2).coerceAtLeast(0))
                            }
                            lastScrolledBarKey = selectedBarKey
                        }
                    }
                    LazyRow(
                        state = barListState,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("account_detail_period_bar_strip"),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.Bottom
                    ) {
                        itemsIndexed(
                            items = graphBars,
                            key = { _, bar -> bar.key }
                        ) { _, bar ->
                            val frac = (bar.spent / maxBarSpend).toFloat().coerceIn(0.08f, 1f)
                            val barHeight = (72.dp * frac).coerceAtLeast(10.dp)
                            val compactAmount = if (bar.spent > 0.0) {
                                formatCompactCurrency(bar.spent, currencySymbol)
                            } else {
                                "${currencySymbol}0"
                            }
                            Column(
                                modifier = Modifier
                                    .width(62.dp)
                                    .height(if (bar.subLabel.isNotBlank()) 138.dp else 126.dp)
                                    .clip(RoundedCornerShape(14.dp))
                                    .background(
                                        if (bar.isSelected) {
                                            MaterialTheme.colorScheme.surfaceContainerHigh
                                        } else {
                                            Color.Transparent
                                        }
                                    )
                                    .clickable {
                                        performHaptic()
                                        bar.onClick()
                                    }
                                    .padding(horizontal = 4.dp, vertical = 8.dp)
                                    .testTag("account_graph_bar_${bar.key}"),
                                horizontalAlignment = Alignment.CenterHorizontally,
                                verticalArrangement = Arrangement.Bottom
                            ) {
                                Text(
                                    text = compactAmount,
                                    style = MaterialTheme.typography.labelSmall.copy(fontFamily = ReceiptMonoFontFamily),
                                    fontWeight = if (bar.isSelected) FontWeight.Bold else FontWeight.Medium,
                                    color = if (bar.isSelected) {
                                        MaterialTheme.colorScheme.onSurface
                                    } else {
                                        MaterialTheme.colorScheme.onSurfaceVariant
                                    },
                                    maxLines = 1
                                )
                                Spacer(modifier = Modifier.height(6.dp))
                                Box(
                                    modifier = Modifier
                                        .width(16.dp)
                                        .height(barHeight)
                                        .clip(RoundedCornerShape(50))
                                        .background(
                                            if (bar.isSelected) {
                                                MaterialTheme.colorScheme.primary
                                            } else {
                                                MaterialTheme.colorScheme.primary.copy(alpha = 0.55f)
                                            }
                                        )
                                )
                                Spacer(modifier = Modifier.height(6.dp))
                                Text(
                                    text = bar.label,
                                    style = MaterialTheme.typography.labelSmall,
                                    fontWeight = if (bar.isSelected) FontWeight.Bold else FontWeight.Medium,
                                    color = if (bar.isSelected) {
                                        MaterialTheme.colorScheme.onSurface
                                    } else {
                                        MaterialTheme.colorScheme.onSurfaceVariant
                                    },
                                    maxLines = 1
                                )
                                if (bar.subLabel.isNotBlank()) {
                                    Text(
                                        text = bar.subLabel,
                                        style = MaterialTheme.typography.labelSmall.copy(fontFamily = ReceiptMonoFontFamily),
                                        fontWeight = if (bar.isSelected || bar.subLabel.length == 4) FontWeight.Bold else FontWeight.Normal,
                                        color = if (bar.isSelected || bar.subLabel.length == 4) {
                                            MaterialTheme.colorScheme.primary
                                        } else {
                                            MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.72f)
                                        },
                                        maxLines = 1
                                    )
                                }
                            }
                        }
                    }

                    // Daily Spend Curve/Bars for the Selected Period
                    val maxDaily = remember(dailySpendValues) {
                        (dailySpendValues.maxOrNull() ?: 1.0).coerceAtLeast(1.0)
                    }
                    val primaryColor = MaterialTheme.colorScheme.primary
                    val trackColor = MaterialTheme.colorScheme.surfaceContainerHighest
                    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        Text(
                            text = "Daily Activity in $activePeriodTitle",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Canvas(
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(46.dp)
                                .testTag("account_detail_daily_canvas")
                        ) {
                            val count = dailySpendValues.size.coerceAtLeast(1)
                            val slotWidth = size.width / count.toFloat()
                            val barW = (slotWidth * 0.58f).coerceAtLeast(3f)
                            dailySpendValues.forEachIndexed { idx, amt ->
                                val ratio = (amt / maxDaily).toFloat().coerceIn(0f, 1f)
                                val h = if (amt > 0.0) (size.height * ratio).coerceAtLeast(6f) else 4f
                                val x = idx * slotWidth + (slotWidth - barW) / 2f
                                val y = size.height - h
                                drawRoundRect(
                                    color = if (amt > 0.0) primaryColor else trackColor,
                                    topLeft = Offset(x, y),
                                    size = Size(barW, h),
                                    cornerRadius = CornerRadius(barW / 2f, barW / 2f)
                                )
                            }
                        }
                    }

                    // Period Summary Metrics Row
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        MetricTile(
                            label = "Spent",
                            value = formatCurrency(periodSpent, currencySymbol),
                            valueColor = MaterialTheme.colorScheme.onSurface,
                            modifier = Modifier.weight(1f)
                        )
                        MetricTile(
                            label = "Income",
                            value = formatCurrency(periodIncome, currencySymbol),
                            valueColor = BudgetSafeGreen,
                            modifier = Modifier.weight(1f)
                        )
                        MetricTile(
                            label = "Txns",
                            value = "${periodTransactions.size}",
                            valueColor = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.weight(0.75f)
                        )
                    }

                    if (summary.limit > 0.0) {
                        val effectiveLimitSpent = if (isCreditCard && periodMode == AccountDetailPeriodMode.MONTHLY) {
                            currentCycleSpent
                        } else {
                            periodSpent
                        }
                        val pct = ((effectiveLimitSpent / summary.limit) * 100.0).toInt()
                        val barColor = when {
                            effectiveLimitSpent >= summary.limit -> BudgetDangerCoral
                            pct >= summary.alertThresholdPercent -> BudgetWarnAmber
                            else -> BudgetSafeGreen
                        }
                        val diff = summary.limit - effectiveLimitSpent
                        val limitScopeSuffix = if (isCreditCard) {
                            val cycleRange = if (periodMode == AccountDetailPeriodMode.BILLING_CYCLE) {
                                activePeriodTitle
                            } else {
                                currentCycleRangeTitle
                            }
                            " • Cycle Day ${account.billingCycleDay} ($cycleRange)"
                        } else {
                            ""
                        }
                        @OptIn(ExperimentalLayoutApi::class)
                        FlowRow(
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("account_detail_limit_status"),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            Text(
                                text = "$pct% of ${formatCurrency(summary.limit, currencySymbol)} limit$limitScopeSuffix",
                                style = MaterialTheme.typography.labelSmall.copy(fontFamily = ReceiptMonoFontFamily),
                                color = barColor,
                                fontWeight = FontWeight.SemiBold,
                                maxLines = 2,
                                overflow = TextOverflow.Ellipsis
                            )
                            Text(
                                text = if (diff >= 0.0) {
                                    "${formatCurrency(diff, currencySymbol)} left"
                                } else {
                                    "Over by ${formatCurrency(-diff, currencySymbol)}"
                                },
                                style = MaterialTheme.typography.labelSmall.copy(fontFamily = ReceiptMonoFontFamily),
                                color = if (diff >= 0.0) MaterialTheme.colorScheme.onSurfaceVariant else barColor,
                                fontWeight = FontWeight.Medium,
                                maxLines = 1
                            )
                        }
                    }
                }
                }
            }
        }

        // 3B. Advanced Settings: Credit Card Spend Targets & Additional Limits (enabled via Advanced Settings)
        if (isCreditCard && expertFeatureFlags.expertModeEnabled) {
            item(key = "cc_advanced_targets_section") {
                Box(modifier = Modifier.padding(horizontal = dimens.horizontalPadding)) {
                    CreditCardAdvancedRulesCard(
                        title = "Spend Targets & Extra Limits",
                        subtitle = "Recurring annual milestones & custom period limits",
                        rulesProgress = summary.creditCardRulesProgress,
                        currencySymbol = currencySymbol,
                        showCardNameOnItems = false,
                        onAddRuleClick = {
                            editingCcRule = null
                            showAddEditCcRuleDialog = true
                        },
                        onEditRule = { rule ->
                            editingCcRule = rule
                            showAddEditCcRuleDialog = true
                        },
                        onDeleteRule = { rule ->
                            LocalAccountSessionManager.deleteCreditCardSpendRule(context, rule.id)
                        }
                    )
                }
            }
        }

        // 4. Filter Chips + Transactions List Header
        item {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = dimens.horizontalPadding),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    listOf(
                        "All" to "All (${periodTransactions.size})",
                        "EXPENSE" to "Expenses",
                        "INCOME" to "Income",
                        "EXCLUDED" to if (excludedCount > 0) "Excluded ($excludedCount)" else "Excluded"
                    ).forEach { (key, label) ->
                        FilterChip(
                            selected = selectedTypeFilter.equals(key, ignoreCase = true),
                            onClick = {
                                performHaptic()
                                selectedTypeFilter = key
                            },
                            label = { Text(label) },
                            modifier = Modifier.testTag("account_detail_type_chip_${key.lowercase()}")
                        )
                    }
                }
                PerforatedSectionHeader(
                    title = "Account Transactions",
                    countBadge = "${filteredPeriodTransactions.size}",
                    trailingContent = {
                        TransactionSortSelectorButton(
                            selectedSortOrder = selectedSortOrder,
                            onSelectSortOrder = { selectedSortOrder = it },
                            testTagPrefix = "account_detail_sort"
                        )
                    }
                )
            }
        }

        // 5. All Transactions for That Account in Active Period
        if (filteredPeriodTransactions.isEmpty()) {
            item {
                Surface(
                    shape = RoundedCornerShape(24.dp),
                    color = MaterialTheme.colorScheme.surfaceContainerLow,
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = dimens.horizontalPadding)
                        .testTag("account_detail_empty_transactions")
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(20.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Text(
                            text = "No transactions in $activePeriodTitle",
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.SemiBold,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        Text(
                            text = "Switch between Monthly and Billing Cycle or use the arrows above to browse earlier activity.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }
        } else {
            itemsIndexed(
                items = filteredPeriodTransactions,
                key = { _, tx -> "acc_detail_tx_${tx.id}" }
            ) { idx, tx ->
                Box(
                    modifier = Modifier
                        .padding(horizontal = dimens.horizontalPadding)
                        .testTag("account_detail_tx_row_${tx.id}")
                ) {
                    ExpenseTransactionItemCard(
                        expense = tx,
                        currencySymbol = currencySymbol,
                        onToggleExcludeTransaction = { onToggleExcludeTransaction(tx) },
                        onLinkDuplicate = { onLinkDuplicateTransaction(tx) },
                        onUnlinkDuplicate = if (tx.hasLinkedDuplicate) {
                            { onUnlinkDuplicateTransaction(tx) }
                        } else {
                            null
                        },
                        onLinkRefund = { onLinkRefundTransaction(tx) },
                        onUnlinkRefund = if (tx.hasLinkedRefund || tx.isLinkedRefundCredit) {
                            { onUnlinkRefundTransaction(tx) }
                        } else {
                            null
                        },
                        onDelete = { onDeleteTransaction(tx) },
                        onEditTransaction = { onEditTransaction(tx) },
                        onQuickChangeCategory = { onQuickChangeCategory(tx) },
                        availableCategories = availableCategories,
                        shape = groupedCardShape(index = idx, count = filteredPeriodTransactions.size),
                        containerColor = MaterialTheme.colorScheme.surfaceContainerLow
                    )
                }
            }
        }
    }

    if (showCycleCalendarDialog) {
        BillingCycleCalendarDialog(
            initialDay = account.billingCycleDay,
            accountName = account.name,
            referenceMillis = referenceMillis,
            onDismiss = { showCycleCalendarDialog = false },
            onConfirmDay = { newDay ->
                onSaveSpendLimitAndCycle(account, summary.limit, newDay)
                selectedCycleOffset = 0
                periodMode = AccountDetailPeriodMode.BILLING_CYCLE
                showCycleCalendarDialog = false
            }
        )
    }

    if (showLimitEditDialog) {
        var limitText by rememberSaveable(account.id, showLimitEditDialog) {
            mutableStateOf(
                if (summary.limit > 0.0) {
                    if (summary.limit % 1.0 == 0.0) summary.limit.toLong().toString() else summary.limit.toString()
                } else {
                    ""
                }
            )
        }
        var pickedCycleDay by rememberSaveable(account.id, showLimitEditDialog) {
            mutableIntStateOf(account.billingCycleDay.coerceIn(1, 31))
        }
        val cycleRangePreview = remember(pickedCycleDay, referenceMillis) {
            AccountLimitPeriodUtils.formatBillingCycleRange(
                billingCycleDay = pickedCycleDay,
                cycleOffset = 0,
                referenceMillis = referenceMillis,
                includeYear = false
            )
        }
        AlertDialog(
            onDismissRequest = { showLimitEditDialog = false },
            shape = RoundedCornerShape(28.dp),
            containerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
            modifier = Modifier.testTag("account_detail_limit_dialog"),
            title = {
                Column {
                    Text(
                        text = if (isCreditCard) "Credit Card Limit & Billing Cycle" else "Account Spend Limit",
                        fontWeight = FontWeight.Bold
                    )
                    if (isCreditCard) {
                        Text(
                            text = account.name,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            },
            text = {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    OutlinedTextField(
                        value = limitText,
                        onValueChange = { raw -> limitText = raw.filter { it.isDigit() || it == '.' } },
                        label = {
                            Text(if (isCreditCard) "Billing Cycle Limit ($currencySymbol)" else "Limit ($currencySymbol)")
                        },
                        placeholder = { Text("0 to clear") },
                        supportingText = if (isCreditCard) {
                            { Text("Linked to Day $pickedCycleDay cycle ($cycleRangePreview)") }
                        } else {
                            null
                        },
                        keyboardOptions = KeyboardOptions(
                            keyboardType = KeyboardType.Decimal,
                            imeAction = ImeAction.Done
                        ),
                        keyboardActions = KeyboardActions(
                            onDone = {
                                val parsed = limitText.trim().toDoubleOrNull() ?: 0.0
                                onSaveSpendLimitAndCycle(account, parsed, pickedCycleDay)
                                if (isCreditCard && pickedCycleDay != account.billingCycleDay) {
                                    selectedCycleOffset = 0
                                }
                                showLimitEditDialog = false
                            }
                        ),
                        singleLine = true,
                        shape = RoundedCornerShape(16.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("account_detail_limit_input")
                    )
                    if (isCreditCard) {
                        Surface(
                            shape = RoundedCornerShape(14.dp),
                            color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.65f),
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("account_detail_limit_cycle_link_banner")
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Default.Link,
                                    contentDescription = "Billing Cycle Linked to Limit",
                                    tint = MaterialTheme.colorScheme.primary,
                                    modifier = Modifier.size(16.dp)
                                )
                                Text(
                                    text = "Limit tracks spend across Billing Cycle Day $pickedCycleDay ($cycleRangePreview)",
                                    style = MaterialTheme.typography.labelSmall,
                                    fontWeight = FontWeight.SemiBold,
                                    color = MaterialTheme.colorScheme.onSurface
                                )
                            }
                        }
                        BillingCycleCalendarGrid(
                            selectedDay = pickedCycleDay,
                            onSelectDay = { pickedCycleDay = it },
                            referenceMillis = referenceMillis,
                            tagPrefix = "limit_dialog_billing_cycle_calendar"
                        )
                        if (expertFeatureFlags.expertModeEnabled) {
                            OutlinedButton(
                                onClick = {
                                    performHaptic()
                                    showLimitEditDialog = false
                                    editingCcRule = null
                                    showAddEditCcRuleDialog = true
                                },
                                shape = RoundedCornerShape(50),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .testTag("limit_dialog_open_advanced_targets_button")
                            ) {
                                Icon(
                                    imageVector = Icons.Default.Tune,
                                    contentDescription = null,
                                    modifier = Modifier.size(16.dp)
                                )
                                Spacer(modifier = Modifier.width(6.dp))
                                Text("Spend Targets & Extra Limits")
                            }
                        }
                    }
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        performHaptic()
                        val parsed = limitText.trim().toDoubleOrNull() ?: 0.0
                        onSaveSpendLimitAndCycle(account, parsed, pickedCycleDay)
                        if (isCreditCard && pickedCycleDay != account.billingCycleDay) {
                            selectedCycleOffset = 0
                        }
                        showLimitEditDialog = false
                    },
                    shape = RoundedCornerShape(50),
                    modifier = Modifier.testTag("account_detail_save_limit_button")
                ) {
                    Text(if (isCreditCard) "Save Limit & Cycle" else "Save")
                }
            },
            dismissButton = {
                TextButton(onClick = { showLimitEditDialog = false }) { Text("Cancel") }
            }
        )
    }

    if (showDeleteDialog) {
        AlertDialog(
            onDismissRequest = { showDeleteDialog = false },
            shape = RoundedCornerShape(28.dp),
            containerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
            title = { Text("Delete / Untrack Account?", fontWeight = FontWeight.Bold) },
            text = {
                Text("Remove ${account.name} from tracked accounts? Existing transactions stay intact.")
            },
            confirmButton = {
                Button(
                    onClick = {
                        performHaptic()
                        onDeleteOrUntrackAccount(summary)
                        showDeleteDialog = false
                        onBackClick()
                    },
                    shape = RoundedCornerShape(50)
                ) {
                    Text("Delete / Untrack")
                }
            },
            dismissButton = {
                TextButton(onClick = { showDeleteDialog = false }) { Text("Cancel") }
            }
        )
    }

    if (showAddEditCcRuleDialog) {
        AddEditCreditCardRuleDialog(
            currencySymbol = currencySymbol,
            creditCardAccounts = listOf(account),
            lockedAccount = account,
            editingRule = editingCcRule,
            onDismiss = {
                showAddEditCcRuleDialog = false
                editingCcRule = null
            },
            onSave = { savedRule ->
                LocalAccountSessionManager.upsertCreditCardSpendRule(context, savedRule)
                showAddEditCcRuleDialog = false
                editingCcRule = null
            }
        )
    }
}

@Composable
private fun MetricTile(
    label: String,
    value: String,
    valueColor: Color,
    modifier: Modifier = Modifier
) {
    Surface(
        shape = RoundedCornerShape(16.dp),
        color = MaterialTheme.colorScheme.surfaceContainerLowest,
        modifier = modifier
    ) {
        Column(
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(2.dp)
        ) {
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Text(
                text = value,
                style = MaterialTheme.typography.titleSmall.copy(fontFamily = ReceiptMonoFontFamily),
                fontWeight = FontWeight.Bold,
                color = valueColor,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

private fun daysInCalendarMonth(year: Int, zeroBasedMonth: Int): Int = when (zeroBasedMonth) {
    java.util.Calendar.FEBRUARY -> if ((year % 4 == 0 && year % 100 != 0) || (year % 400 == 0)) 29 else 28
    java.util.Calendar.APRIL,
    java.util.Calendar.JUNE,
    java.util.Calendar.SEPTEMBER,
    java.util.Calendar.NOVEMBER -> 30
    else -> 31
}
