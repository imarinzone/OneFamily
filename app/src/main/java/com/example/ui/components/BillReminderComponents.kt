package com.example.ui.components

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateContentSize
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Undo
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.CheckCircleOutline
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.ExpandLess
import androidx.compose.material.icons.filled.ExpandMore
import androidx.compose.material.icons.filled.Link
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.model.BillReminder
import com.example.data.model.ExpenseTransaction
import com.example.ui.theme.BudgetDangerCoral
import com.example.ui.theme.BudgetSafeGreen
import com.example.ui.theme.LocalAppDimens
import com.example.ui.theme.ReceiptMonoFontFamily
import com.example.ui.theme.rememberAppHapticPerformer
import com.example.ui.viewmodel.AccountLimitPeriodUtils
import com.example.ui.viewmodel.AccountSpendSummary
import com.example.ui.viewmodel.BillReminderMatcher
import com.example.ui.viewmodel.BillTransactionMatch
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale

private fun formatBillShortDate(timestampMillis: Long): String {
    if (timestampMillis <= 0L) return ""
    return SimpleDateFormat("dd MMM", Locale.getDefault()).format(Date(timestampMillis))
}

@Composable
fun BillRemindersHomeCard(
    creditCardReminders: List<AccountSpendSummary>,
    savedBillReminders: List<BillReminder>,
    allScopedExpenses: List<ExpenseTransaction>,
    currency: String,
    onAccountClick: (String) -> Unit,
    onOpenAllTransactionsPage: () -> Unit,
    onAddBillClick: () -> Unit,
    onLinkTransactionAndMarkPaid: (BillReminder, ExpenseTransaction, String) -> Unit,
    onMarkBillPaidWithoutTransaction: (BillReminder, String) -> Unit,
    onMarkBillUnpaid: (String) -> Unit,
    onDeleteBillReminder: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    val dimens = LocalAppDimens.current
    val performHaptic = rememberAppHapticPerformer()

    val currentCycleKey = remember { BillReminderMatcher.currentCycleKey() }
    val todayDay = remember { Calendar.getInstance().get(Calendar.DAY_OF_MONTH) }

    val paidBillReminders = remember(savedBillReminders, currentCycleKey) {
        savedBillReminders
            .filter { it.isPaidForCycle(currentCycleKey) }
            .sortedByDescending { it.paidAtMillis.takeIf { ts -> ts > 0L } ?: it.linkedTransactionDateMillis }
    }
    val unpaidBillReminders = remember(savedBillReminders, currentCycleKey) {
        savedBillReminders.filterNot { it.isPaidForCycle(currentCycleKey) }
    }
    val alreadyLinkedTxIds = remember(paidBillReminders) {
        paidBillReminders.mapNotNull { it.linkedTransactionId.takeIf { id -> id.isNotBlank() } }.toSet()
    }

    val matchesByBillId = remember(unpaidBillReminders, allScopedExpenses, alreadyLinkedTxIds) {
        unpaidBillReminders.associate { bill ->
            bill.id to BillReminderMatcher.findMatchingTransactionsForBill(
                bill = bill,
                expenses = allScopedExpenses,
                alreadyLinkedTransactionIds = alreadyLinkedTxIds
            )
        }
    }

    // Auto-detected recurring Bills & Utilities / Rent expenses not covered by any saved (paid or unpaid) bill
    val autoDetectedBillExpenses = remember(allScopedExpenses, savedBillReminders, alreadyLinkedTxIds) {
        allScopedExpenses
            .filter { tx ->
                !tx.isExcludedFromExpense &&
                    !tx.type.equals("INCOME", ignoreCase = true) &&
                    tx.id !in alreadyLinkedTxIds && (
                    tx.category.equals("Bills & Utilities", ignoreCase = true) ||
                        tx.category.equals("Rent & Housing", ignoreCase = true)
                    ) &&
                    !BillReminderMatcher.matchesSavedBillTitleOrMerchant(tx, savedBillReminders)
            }
            .sortedByDescending { it.transactionDateMillis }
            .distinctBy { it.title.trim().lowercase() }
            .take(4)
    }

    var showPaidBillsSection by rememberSaveable { mutableStateOf(false) }
    var linkingDialogBill by remember { mutableStateOf<BillReminder?>(null) }

    val upcomingCount = creditCardReminders.size + unpaidBillReminders.size + autoDetectedBillExpenses.size

    Surface(
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = dimens.horizontalPadding)
            .padding(bottom = 12.dp)
            .animateContentSize(animationSpec = spring(stiffness = Spring.StiffnessMediumLow))
            .testTag("home_bill_reminders_card"),
        shape = RoundedCornerShape(28.dp),
        color = MaterialTheme.colorScheme.surfaceContainerLow
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(dimens.cardPadding),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier.weight(1f)
                ) {
                    Text(
                        text = "Bill Reminders",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.onSurface,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    if (paidBillReminders.isNotEmpty()) {
                        Surface(
                            onClick = {
                                performHaptic()
                                showPaidBillsSection = !showPaidBillsSection
                            },
                            shape = RoundedCornerShape(50),
                            color = BudgetSafeGreen.copy(alpha = 0.14f),
                            modifier = Modifier.testTag("home_paid_bills_count_badge")
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(4.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Default.CheckCircle,
                                    contentDescription = null,
                                    tint = BudgetSafeGreen,
                                    modifier = Modifier.size(13.dp)
                                )
                                Text(
                                    text = "${paidBillReminders.size} paid",
                                    style = MaterialTheme.typography.labelSmall,
                                    fontWeight = FontWeight.Bold,
                                    color = BudgetSafeGreen,
                                    maxLines = 1
                                )
                            }
                        }
                    }
                }
                FilledTonalButton(
                    onClick = {
                        performHaptic()
                        onAddBillClick()
                    },
                    shape = RoundedCornerShape(50),
                    contentPadding = PaddingValues(horizontal = 14.dp, vertical = 0.dp),
                    modifier = Modifier
                        .heightIn(min = 48.dp)
                        .testTag("home_add_bill_reminder_button")
                ) {
                    Icon(
                        imageVector = Icons.Default.Add,
                        contentDescription = "Add Bill Reminder",
                        modifier = Modifier.size(16.dp)
                    )
                    Spacer(modifier = Modifier.width(4.dp))
                    Text(
                        text = "Add",
                        style = MaterialTheme.typography.labelMedium,
                        fontWeight = FontWeight.SemiBold,
                        maxLines = 1
                    )
                }
            }

            if (upcomingCount == 0) {
                if (paidBillReminders.isNotEmpty()) {
                    Surface(
                        shape = RoundedCornerShape(16.dp),
                        color = BudgetSafeGreen.copy(alpha = 0.10f),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("home_all_bills_paid_banner")
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 12.dp, vertical = 10.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Default.CheckCircle,
                                contentDescription = null,
                                tint = BudgetSafeGreen,
                                modifier = Modifier.size(18.dp)
                            )
                            Text(
                                text = "All upcoming bills are paid for this month",
                                style = MaterialTheme.typography.bodySmall,
                                fontWeight = FontWeight.SemiBold,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                        }
                    }
                } else {
                    Text(
                        text = "No upcoming bills",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(vertical = 4.dp)
                    )
                }
            } else {
                var renderedBillRows = 0

                // A. Credit Card Billing Cycle Reminders
                creditCardReminders.forEach { summary ->
                    if (renderedBillRows > 0) {
                        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.45f))
                    }
                    renderedBillRows++
                    val acc = summary.account
                    val cycleDay = acc.billingCycleDay.coerceIn(1, 31)
                    val cycleRange = remember(cycleDay) {
                        AccountLimitPeriodUtils.formatBillingCycleRange(cycleDay)
                    }
                    val safeAccId = acc.id.ifBlank { acc.name }.lowercase().replace(Regex("[^a-z0-9]+"), "_")
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(14.dp))
                            .clickable {
                                performHaptic()
                                onAccountClick(acc.id)
                            }
                            .padding(vertical = 8.dp)
                            .testTag("home_bill_reminder_item_$safeAccId"),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = acc.name,
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.SemiBold,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Text(
                                text = "Cycle Day $cycleDay · $cycleRange",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(
                            text = formatCurrency(summary.spent, currency),
                            style = MaterialTheme.typography.titleSmall.copy(fontFamily = ReceiptMonoFontFamily),
                            fontWeight = FontWeight.Bold,
                            color = if (summary.isOverLimit) BudgetDangerCoral else MaterialTheme.colorScheme.onSurface
                        )
                    }
                }

                // B. Unpaid Custom Bill Reminders (with auto-match linking strip)
                unpaidBillReminders.forEach { reminder ->
                    if (renderedBillRows > 0) {
                        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.45f))
                    }
                    renderedBillRows++
                    val safeRemId = reminder.id.lowercase().replace(Regex("[^a-z0-9]+"), "_")
                    val daysDiff = if (reminder.dueDayOfMonth >= todayDay) {
                        reminder.dueDayOfMonth - todayDay
                    } else {
                        (30 - todayDay) + reminder.dueDayOfMonth
                    }
                    val matches = matchesByBillId[reminder.id].orEmpty()
                    val bestMatch = matches.firstOrNull()

                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("home_bill_reminder_item_$safeRemId"),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(14.dp))
                                .clickable {
                                    performHaptic()
                                    linkingDialogBill = reminder
                                }
                                .padding(vertical = 4.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = reminder.title,
                                    style = MaterialTheme.typography.titleSmall,
                                    fontWeight = FontWeight.SemiBold,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                val merchantSubtitle = reminder.merchantName
                                    .takeIf { it.isNotBlank() && !it.equals(reminder.title, ignoreCase = true) }
                                val dueLabel = if (daysDiff == 0) {
                                    "Due today · Day ${reminder.dueDayOfMonth}"
                                } else {
                                    "Due Day ${reminder.dueDayOfMonth} · in ${daysDiff}d"
                                }
                                Text(
                                    text = if (merchantSubtitle != null) "$merchantSubtitle · $dueLabel" else dueLabel,
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                if (reminder.amount > 0.0) {
                                    Text(
                                        text = formatCurrency(reminder.amount, currency),
                                        style = MaterialTheme.typography.titleSmall.copy(fontFamily = ReceiptMonoFontFamily),
                                        fontWeight = FontWeight.Bold,
                                        color = MaterialTheme.colorScheme.onSurface
                                    )
                                }
                                IconButton(
                                    onClick = {
                                        performHaptic()
                                        linkingDialogBill = reminder
                                    },
                                    modifier = Modifier
                                        .minimumInteractiveComponentSize()
                                        .size(48.dp)
                                        .testTag("home_mark_paid_bill_$safeRemId")
                                ) {
                                    Icon(
                                        imageVector = if (bestMatch != null) Icons.Default.Link else Icons.Default.CheckCircleOutline,
                                        contentDescription = "Link transaction or mark bill paid",
                                        tint = if (bestMatch != null) BudgetSafeGreen else MaterialTheme.colorScheme.primary,
                                        modifier = Modifier.size(20.dp)
                                    )
                                }
                                IconButton(
                                    onClick = {
                                        performHaptic()
                                        onDeleteBillReminder(reminder.id)
                                    },
                                    modifier = Modifier
                                        .minimumInteractiveComponentSize()
                                        .size(48.dp)
                                        .testTag("home_delete_bill_reminder_$safeRemId")
                                ) {
                                    Icon(
                                        imageVector = Icons.Default.DeleteOutline,
                                        contentDescription = "Delete Bill Reminder",
                                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                        modifier = Modifier.size(20.dp)
                                    )
                                }
                            }
                        }

                        if (bestMatch != null) {
                            BillTransactionMatchBanner(
                                match = bestMatch,
                                currency = currency,
                                extraMatchCount = (matches.size - 1).coerceAtLeast(0),
                                buttonTestTag = "home_link_match_bill_$safeRemId",
                                onLinkAndMarkDone = {
                                    performHaptic()
                                    onLinkTransactionAndMarkPaid(reminder, bestMatch.transaction, currentCycleKey)
                                },
                                onChooseOther = {
                                    performHaptic()
                                    linkingDialogBill = reminder
                                }
                            )
                        }
                    }
                }

                // C. Auto-Detected Recurring Bills & Utilities
                autoDetectedBillExpenses.forEach { billTx ->
                    if (renderedBillRows > 0) {
                        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.45f))
                    }
                    renderedBillRows++
                    val billDay = remember(billTx.transactionDateMillis) {
                        Calendar.getInstance().apply {
                            timeInMillis = billTx.transactionDateMillis
                        }.get(Calendar.DAY_OF_MONTH)
                    }
                    val transientBill = remember(billTx, billDay) {
                        BillReminder(
                            id = "",
                            title = billTx.title.trim().take(60),
                            merchantName = billTx.title.trim().take(60),
                            amount = billTx.amount,
                            dueDayOfMonth = billDay.coerceIn(1, 31),
                            category = billTx.category,
                            accountName = billTx.accountName
                        )
                    }
                    val autoMatches = remember(transientBill, allScopedExpenses, alreadyLinkedTxIds) {
                        BillReminderMatcher.findMatchingTransactionsForBill(
                            bill = transientBill,
                            expenses = allScopedExpenses,
                            alreadyLinkedTransactionIds = alreadyLinkedTxIds
                        )
                    }
                    val bestAutoMatch = autoMatches.firstOrNull()
                    val safeBillId = billTx.id.lowercase().replace(Regex("[^a-z0-9]+"), "_")

                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("home_bill_reminder_item_$safeBillId"),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(14.dp))
                                .clickable {
                                    performHaptic()
                                    if (bestAutoMatch != null) {
                                        linkingDialogBill = transientBill
                                    } else {
                                        onOpenAllTransactionsPage()
                                    }
                                }
                                .padding(vertical = 6.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = billTx.title,
                                    style = MaterialTheme.typography.titleSmall,
                                    fontWeight = FontWeight.SemiBold,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                Text(
                                    text = "${billTx.category} · Day $billDay",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Text(
                                    text = formatCurrency(billTx.amount, currency),
                                    style = MaterialTheme.typography.titleSmall.copy(fontFamily = ReceiptMonoFontFamily),
                                    fontWeight = FontWeight.Bold,
                                    color = MaterialTheme.colorScheme.onSurface
                                )
                                IconButton(
                                    onClick = {
                                        performHaptic()
                                        linkingDialogBill = transientBill
                                    },
                                    modifier = Modifier
                                        .minimumInteractiveComponentSize()
                                        .size(48.dp)
                                        .testTag("home_mark_paid_auto_bill_$safeBillId")
                                ) {
                                    Icon(
                                        imageVector = if (bestAutoMatch != null) Icons.Default.Link else Icons.Default.CheckCircleOutline,
                                        contentDescription = "Link transaction or mark recurring bill paid",
                                        tint = if (bestAutoMatch != null) BudgetSafeGreen else MaterialTheme.colorScheme.onSurfaceVariant,
                                        modifier = Modifier.size(20.dp)
                                    )
                                }
                            }
                        }

                        if (bestAutoMatch != null) {
                            BillTransactionMatchBanner(
                                match = bestAutoMatch,
                                currency = currency,
                                extraMatchCount = (autoMatches.size - 1).coerceAtLeast(0),
                                buttonTestTag = "home_link_match_auto_bill_$safeBillId",
                                onLinkAndMarkDone = {
                                    performHaptic()
                                    onLinkTransactionAndMarkPaid(transientBill, bestAutoMatch.transaction, currentCycleKey)
                                },
                                onChooseOther = {
                                    performHaptic()
                                    linkingDialogBill = transientBill
                                }
                            )
                        }
                    }
                }
            }

            // D. Paid Bills Collapsible Section
            if (paidBillReminders.isNotEmpty()) {
                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f))
                Surface(
                    onClick = {
                        performHaptic()
                        showPaidBillsSection = !showPaidBillsSection
                    },
                    shape = RoundedCornerShape(16.dp),
                    color = MaterialTheme.colorScheme.surfaceContainer,
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = 48.dp)
                        .testTag("home_paid_bills_toggle")
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 12.dp, vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Default.CheckCircle,
                                contentDescription = null,
                                tint = BudgetSafeGreen,
                                modifier = Modifier.size(18.dp)
                            )
                            Text(
                                text = "Paid Bills (${paidBillReminders.size})",
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.SemiBold,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                        }
                        Icon(
                            imageVector = if (showPaidBillsSection) Icons.Default.ExpandLess else Icons.Default.ExpandMore,
                            contentDescription = if (showPaidBillsSection) "Hide paid bills" else "Show paid bills",
                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.size(20.dp)
                        )
                    }
                }

                AnimatedVisibility(visible = showPaidBillsSection) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(top = 4.dp)
                            .testTag("home_paid_bills_list"),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        paidBillReminders.forEachIndexed { idx, paidBill ->
                            if (idx > 0) {
                                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.35f))
                            }
                            val safePaidId = paidBill.id.lowercase().replace(Regex("[^a-z0-9]+"), "_")
                            val linkedDateLabel = formatBillShortDate(paidBill.linkedTransactionDateMillis)
                            val displayAmount = paidBill.linkedTransactionAmount
                                .takeIf { it > 0.0 }
                                ?: paidBill.amount

                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(vertical = 4.dp)
                                    .testTag("home_paid_bill_item_$safePaidId"),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                                    modifier = Modifier.weight(1f)
                                ) {
                                    Surface(
                                        shape = CircleShape,
                                        color = BudgetSafeGreen.copy(alpha = 0.16f),
                                        modifier = Modifier.size(28.dp)
                                    ) {
                                        Box(contentAlignment = Alignment.Center) {
                                            Icon(
                                                imageVector = Icons.Default.Check,
                                                contentDescription = "Paid",
                                                tint = BudgetSafeGreen,
                                                modifier = Modifier.size(16.dp)
                                            )
                                        }
                                    }
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(
                                            text = paidBill.title,
                                            style = MaterialTheme.typography.titleSmall,
                                            fontWeight = FontWeight.Medium,
                                            color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.78f),
                                            textDecoration = TextDecoration.LineThrough,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                        val receiptSummary = if (paidBill.linkedTransactionId.isNotBlank()) {
                                            buildString {
                                                append("Linked: ")
                                                append(paidBill.linkedTransactionTitle.ifBlank { paidBill.title })
                                                if (linkedDateLabel.isNotBlank()) {
                                                    append(" · ")
                                                    append(linkedDateLabel)
                                                }
                                            }
                                        } else {
                                            "Marked paid · Day ${paidBill.dueDayOfMonth}"
                                        }
                                        Row(
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.spacedBy(4.dp)
                                        ) {
                                            if (paidBill.linkedTransactionId.isNotBlank()) {
                                                Icon(
                                                    imageVector = Icons.Default.Link,
                                                    contentDescription = null,
                                                    tint = BudgetSafeGreen,
                                                    modifier = Modifier.size(12.dp)
                                                )
                                            }
                                            Text(
                                                text = receiptSummary,
                                                style = MaterialTheme.typography.labelSmall,
                                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis
                                            )
                                        }
                                    }
                                }
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    if (displayAmount > 0.0) {
                                        Text(
                                            text = formatCurrency(displayAmount, currency),
                                            style = MaterialTheme.typography.labelLarge.copy(fontFamily = ReceiptMonoFontFamily),
                                            fontWeight = FontWeight.SemiBold,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    }
                                    IconButton(
                                        onClick = {
                                            performHaptic()
                                            onMarkBillUnpaid(paidBill.id)
                                        },
                                        modifier = Modifier
                                            .minimumInteractiveComponentSize()
                                            .size(48.dp)
                                            .testTag("home_unpay_bill_$safePaidId")
                                    ) {
                                        Icon(
                                            imageVector = Icons.AutoMirrored.Filled.Undo,
                                            contentDescription = "Mark bill unpaid",
                                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                            modifier = Modifier.size(18.dp)
                                        )
                                    }
                                    IconButton(
                                        onClick = {
                                            performHaptic()
                                            onDeleteBillReminder(paidBill.id)
                                        },
                                        modifier = Modifier
                                            .minimumInteractiveComponentSize()
                                            .size(48.dp)
                                            .testTag("home_delete_paid_bill_$safePaidId")
                                    ) {
                                        Icon(
                                            imageVector = Icons.Default.DeleteOutline,
                                            contentDescription = "Delete paid bill reminder",
                                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                            modifier = Modifier.size(18.dp)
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

    linkingDialogBill?.let { targetBill ->
        val exactMatches = remember(targetBill, allScopedExpenses, alreadyLinkedTxIds) {
            BillReminderMatcher.findMatchingTransactionsForBill(
                bill = targetBill,
                expenses = allScopedExpenses,
                alreadyLinkedTransactionIds = alreadyLinkedTxIds
            )
        }
        val exactIds = remember(exactMatches, alreadyLinkedTxIds) {
            alreadyLinkedTxIds + exactMatches.map { it.transaction.id }
        }
        val otherCandidates = remember(targetBill, allScopedExpenses, exactIds) {
            BillReminderMatcher.findRecentCycleCandidatesForBill(
                bill = targetBill,
                expenses = allScopedExpenses,
                excludeTransactionIds = exactIds
            )
        }
        LinkBillTransactionDialog(
            bill = targetBill,
            exactMatches = exactMatches,
            otherCandidates = otherCandidates,
            currency = currency,
            onDismiss = { linkingDialogBill = null },
            onLinkTransaction = { tx ->
                onLinkTransactionAndMarkPaid(targetBill, tx, currentCycleKey)
                linkingDialogBill = null
            },
            onMarkPaidWithoutTransaction = {
                onMarkBillPaidWithoutTransaction(targetBill, currentCycleKey)
                linkingDialogBill = null
            }
        )
    }
}

@Composable
private fun BillTransactionMatchBanner(
    match: BillTransactionMatch,
    currency: String,
    extraMatchCount: Int,
    buttonTestTag: String,
    onLinkAndMarkDone: () -> Unit,
    onChooseOther: () -> Unit
) {
    val tx = match.transaction
    val dateLabel = remember(tx.transactionDateMillis) { formatBillShortDate(tx.transactionDateMillis) }
    Surface(
        shape = RoundedCornerShape(16.dp),
        color = BudgetSafeGreen.copy(alpha = 0.11f),
        border = BorderStroke(1.dp, BudgetSafeGreen.copy(alpha = 0.30f)),
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(16.dp))
            .clickable { onChooseOther() }
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(start = 10.dp, end = 8.dp, top = 6.dp, bottom = 6.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Icon(
                imageVector = Icons.Default.Link,
                contentDescription = null,
                tint = BudgetSafeGreen,
                modifier = Modifier.size(16.dp)
            )
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = "Matched: ${tx.title}",
                    style = MaterialTheme.typography.labelMedium,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.onSurface,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                val suffix = if (extraMatchCount > 0) " · +$extraMatchCount more" else ""
                Text(
                    text = "${formatCurrency(tx.amount, currency)} · $dateLabel$suffix",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
            Button(
                onClick = onLinkAndMarkDone,
                shape = RoundedCornerShape(50),
                colors = ButtonDefaults.buttonColors(
                    containerColor = BudgetSafeGreen,
                    contentColor = MaterialTheme.colorScheme.surface
                ),
                contentPadding = PaddingValues(horizontal = 12.dp, vertical = 0.dp),
                modifier = Modifier
                    .heightIn(min = 48.dp)
                    .testTag(buttonTestTag)
            ) {
                Icon(
                    imageVector = Icons.Default.Check,
                    contentDescription = null,
                    modifier = Modifier.size(15.dp)
                )
                Spacer(modifier = Modifier.width(4.dp))
                Text(
                    text = "Link & Done",
                    style = MaterialTheme.typography.labelSmall,
                    fontWeight = FontWeight.Bold,
                    maxLines = 1
                )
            }
        }
    }
}

@Composable
fun LinkBillTransactionDialog(
    bill: BillReminder,
    exactMatches: List<BillTransactionMatch>,
    otherCandidates: List<ExpenseTransaction>,
    currency: String,
    onDismiss: () -> Unit,
    onLinkTransaction: (ExpenseTransaction) -> Unit,
    onMarkPaidWithoutTransaction: () -> Unit
) {
    val performHaptic = rememberAppHapticPerformer()

    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text(
                    text = "Mark Bill Paid",
                    style = MaterialTheme.typography.titleLarge,
                    fontWeight = FontWeight.Bold
                )
                val amountPart = if (bill.amount > 0.0) " · ${formatCurrency(bill.amount, currency)}" else ""
                Text(
                    text = "${bill.title}$amountPart · Day ${bill.dueDayOfMonth}",
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        },
        text = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(max = 380.dp)
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                if (exactMatches.isNotEmpty()) {
                    Text(
                        text = "Matching Transactions",
                        style = MaterialTheme.typography.labelLarge,
                        fontWeight = FontWeight.Bold,
                        color = BudgetSafeGreen
                    )
                    exactMatches.forEach { match ->
                        val tx = match.transaction
                        val dateLabel = formatBillShortDate(tx.transactionDateMillis)
                        val safeTxId = tx.id.lowercase().replace(Regex("[^a-z0-9]+"), "_")
                        Surface(
                            onClick = {
                                performHaptic()
                                onLinkTransaction(tx)
                            },
                            shape = RoundedCornerShape(16.dp),
                            color = BudgetSafeGreen.copy(alpha = 0.12f),
                            border = BorderStroke(1.dp, BudgetSafeGreen.copy(alpha = 0.35f)),
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("bill_link_exact_match_$safeTxId")
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 12.dp, vertical = 10.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = tx.title,
                                        style = MaterialTheme.typography.titleSmall,
                                        fontWeight = FontWeight.Bold,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                    Text(
                                        text = "${match.matchReason} · $dateLabel · ${tx.accountName}",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                                Spacer(modifier = Modifier.width(8.dp))
                                Text(
                                    text = formatCurrency(tx.amount, currency),
                                    style = MaterialTheme.typography.titleSmall.copy(fontFamily = ReceiptMonoFontFamily),
                                    fontWeight = FontWeight.Bold,
                                    color = BudgetSafeGreen
                                )
                            }
                        }
                    }
                } else {
                    Surface(
                        shape = RoundedCornerShape(14.dp),
                        color = MaterialTheme.colorScheme.surfaceContainerHigh,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text(
                            text = "No exact amount & merchant match found this month. Pick a transaction below or mark paid directly.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.padding(12.dp)
                        )
                    }
                }

                if (otherCandidates.isNotEmpty()) {
                    Text(
                        text = if (exactMatches.isNotEmpty()) "Other Recent Transactions" else "Recent Transactions This Month",
                        style = MaterialTheme.typography.labelLarge,
                        fontWeight = FontWeight.SemiBold,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    otherCandidates.take(6).forEach { tx ->
                        val dateLabel = formatBillShortDate(tx.transactionDateMillis)
                        val safeTxId = tx.id.lowercase().replace(Regex("[^a-z0-9]+"), "_")
                        Surface(
                            onClick = {
                                performHaptic()
                                onLinkTransaction(tx)
                            },
                            shape = RoundedCornerShape(14.dp),
                            color = MaterialTheme.colorScheme.surfaceContainer,
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("bill_link_candidate_$safeTxId")
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 12.dp, vertical = 10.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = tx.title,
                                        style = MaterialTheme.typography.bodyMedium,
                                        fontWeight = FontWeight.SemiBold,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                    Text(
                                        text = "$dateLabel · ${tx.accountName}",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                                Spacer(modifier = Modifier.width(8.dp))
                                Text(
                                    text = formatCurrency(tx.amount, currency),
                                    style = MaterialTheme.typography.labelLarge.copy(fontFamily = ReceiptMonoFontFamily),
                                    fontWeight = FontWeight.Bold,
                                    color = MaterialTheme.colorScheme.onSurface
                                )
                            }
                        }
                    }
                }
            }
        },
        confirmButton = {
            OutlinedButton(
                onClick = {
                    performHaptic()
                    onMarkPaidWithoutTransaction()
                },
                shape = RoundedCornerShape(50),
                modifier = Modifier.testTag("bill_mark_paid_without_tx_button")
            ) {
                Icon(
                    imageVector = Icons.Default.Check,
                    contentDescription = null,
                    modifier = Modifier.size(16.dp)
                )
                Spacer(modifier = Modifier.width(4.dp))
                Text("Mark Done")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("Cancel")
            }
        }
    )
}
