package com.example.ui.components

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateContentSize
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.CreditCard
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Flag
import androidx.compose.material.icons.filled.Remove
import androidx.compose.material.icons.filled.Repeat
import androidx.compose.material.icons.filled.Shield
import androidx.compose.material.icons.filled.Tune
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import com.example.data.model.CreditCardRuleKind
import com.example.data.model.CreditCardRulePeriod
import com.example.data.model.CreditCardRuleProgress
import com.example.data.model.CreditCardSpendRule
import com.example.data.model.FinancialAccount
import com.example.ui.screens.AnimatedModalSheetContainer
import com.example.ui.theme.BudgetDangerCoral
import com.example.ui.theme.BudgetSafeGreen
import com.example.ui.theme.BudgetWarnAmber
import com.example.ui.theme.LocalAppDimens
import com.example.ui.theme.ReceiptMonoFontFamily
import com.example.ui.theme.rememberAppHapticPerformer
import com.example.ui.viewmodel.CreditCardRulePeriodUtils
import java.util.Calendar

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun CreditCardRuleProgressItem(
    progress: CreditCardRuleProgress,
    currencySymbol: String,
    showCardName: Boolean = false,
    onEditClick: () -> Unit,
    onDeleteClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val rule = progress.rule
    val isTarget = rule.kind == CreditCardRuleKind.SPEND_TARGET
    val accentColor = when {
        isTarget && progress.isTargetReached -> BudgetSafeGreen
        isTarget -> MaterialTheme.colorScheme.primary
        progress.isLimitExceeded -> BudgetDangerCoral
        progress.isLimitWarning -> BudgetWarnAmber
        else -> BudgetSafeGreen
    }
    val badgeBg = when {
        isTarget && progress.isTargetReached -> BudgetSafeGreen.copy(alpha = 0.16f)
        isTarget -> MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.72f)
        progress.isLimitExceeded -> BudgetDangerCoral.copy(alpha = 0.16f)
        progress.isLimitWarning -> BudgetWarnAmber.copy(alpha = 0.18f)
        else -> MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.72f)
    }
    val displayTitle = rule.label.ifBlank {
        CreditCardRulePeriodUtils.defaultRuleLabel(
            kind = rule.kind,
            period = rule.period,
            quarter = rule.quarter,
            startMonth = rule.startMonth
        )
    }

    Surface(
        shape = RoundedCornerShape(18.dp),
        color = MaterialTheme.colorScheme.surfaceContainer,
        border = BorderStroke(
            1.dp,
            if (isTarget && progress.isTargetReached) {
                BudgetSafeGreen.copy(alpha = 0.45f)
            } else if (progress.isLimitExceeded) {
                BudgetDangerCoral.copy(alpha = 0.45f)
            } else {
                MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.4f)
            }
        ),
        modifier = modifier
            .fillMaxWidth()
            .testTag("cc_rule_progress_card_${rule.id}")
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.Top,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Column(
                    modifier = Modifier.weight(1f),
                    verticalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        Surface(
                            shape = RoundedCornerShape(50),
                            color = badgeBg
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(4.dp)
                            ) {
                                Icon(
                                    imageVector = when {
                                        isTarget && progress.isTargetReached -> Icons.Default.CheckCircle
                                        isTarget -> Icons.Default.Flag
                                        else -> Icons.Default.Shield
                                    },
                                    contentDescription = null,
                                    tint = accentColor,
                                    modifier = Modifier.size(13.dp)
                                )
                                Text(
                                    text = if (isTarget && progress.isTargetReached) {
                                        "Target Reached"
                                    } else {
                                        rule.kind.label
                                    },
                                    style = MaterialTheme.typography.labelSmall,
                                    fontWeight = FontWeight.Bold,
                                    color = accentColor
                                )
                            }
                        }
                        if (showCardName && rule.accountName.isNotBlank()) {
                            Surface(
                                shape = RoundedCornerShape(50),
                                color = MaterialTheme.colorScheme.surfaceContainerHigh
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                                ) {
                                    Icon(
                                        imageVector = Icons.Default.CreditCard,
                                        contentDescription = null,
                                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                        modifier = Modifier.size(12.dp)
                                    )
                                    Text(
                                        text = rule.accountName,
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                            }
                        }
                    }

                    Text(
                        text = displayTitle,
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.onSurface,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = "${progress.periodLabel} • ${progress.dateRangeLabel}",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis
                    )
                }

                Row(verticalAlignment = Alignment.CenterVertically) {
                    IconButton(
                        onClick = onEditClick,
                        modifier = Modifier.testTag("cc_rule_edit_${rule.id}")
                    ) {
                        Icon(
                            imageVector = Icons.Default.Edit,
                            contentDescription = "Edit $displayTitle",
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(18.dp)
                        )
                    }
                    IconButton(
                        onClick = onDeleteClick,
                        modifier = Modifier.testTag("cc_rule_delete_${rule.id}")
                    ) {
                        Icon(
                            imageVector = Icons.Default.DeleteOutline,
                            contentDescription = "Delete $displayTitle",
                            tint = MaterialTheme.colorScheme.error,
                            modifier = Modifier.size(18.dp)
                        )
                    }
                }
            }

            LinearProgressIndicator(
                progress = { progress.progressFraction.coerceIn(0f, 1f) },
                color = accentColor,
                trackColor = MaterialTheme.colorScheme.surfaceContainerHighest,
                strokeCap = StrokeCap.Round,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(8.dp)
                    .clip(RoundedCornerShape(50))
            )

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "${formatCurrency(progress.spent, currencySymbol)} / ${formatCurrency(rule.amount, currencySymbol)} (${progress.percentage}%)",
                    style = MaterialTheme.typography.labelSmall.copy(fontFamily = ReceiptMonoFontFamily),
                    fontWeight = FontWeight.Bold,
                    color = accentColor,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f)
                )
                Spacer(modifier = Modifier.width(8.dp))
                Text(
                    text = when {
                        isTarget && progress.isTargetReached ->
                            "Met (+${formatCompactCurrency(progress.overAmount, currencySymbol)})"
                        isTarget ->
                            "${formatCompactCurrency(progress.remaining, currencySymbol)} to go"
                        progress.isLimitExceeded ->
                            "Over by ${formatCompactCurrency(progress.overAmount, currencySymbol)}"
                        else ->
                            "${formatCompactCurrency(progress.remaining, currencySymbol)} left"
                    },
                    style = MaterialTheme.typography.labelSmall.copy(fontFamily = ReceiptMonoFontFamily),
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    fontWeight = FontWeight.SemiBold,
                    maxLines = 1
                )
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun CompactCreditCardRulesStrip(
    rulesProgress: List<CreditCardRuleProgress>,
    currencySymbol: String,
    modifier: Modifier = Modifier,
    onRuleClick: ((CreditCardSpendRule) -> Unit)? = null
) {
    if (rulesProgress.isEmpty()) return
    FlowRow(
        modifier = modifier
            .fillMaxWidth()
            .testTag("cc_rules_compact_strip"),
        horizontalArrangement = Arrangement.spacedBy(6.dp),
        verticalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        rulesProgress.forEach { progress ->
            val isTarget = progress.rule.kind == CreditCardRuleKind.SPEND_TARGET
            val tint = when {
                isTarget && progress.isTargetReached -> BudgetSafeGreen
                isTarget -> MaterialTheme.colorScheme.primary
                progress.isLimitExceeded -> BudgetDangerCoral
                progress.isLimitWarning -> BudgetWarnAmber
                else -> MaterialTheme.colorScheme.secondary
            }
            val label = progress.rule.label.ifBlank {
                "${progress.rule.period.shortLabel} ${if (isTarget) "Target" else "Limit"}"
            }
            Surface(
                shape = RoundedCornerShape(50),
                color = tint.copy(alpha = 0.12f),
                border = BorderStroke(1.dp, tint.copy(alpha = 0.28f)),
                modifier = if (onRuleClick != null) {
                    Modifier
                        .clip(RoundedCornerShape(50))
                        .clickable { onRuleClick(progress.rule) }
                } else {
                    Modifier
                }
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 9.dp, vertical = 5.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    Icon(
                        imageVector = if (isTarget) Icons.Default.Flag else Icons.Default.Shield,
                        contentDescription = null,
                        tint = tint,
                        modifier = Modifier.size(12.dp)
                    )
                    Text(
                        text = "$label: ${progress.percentage}% (${formatCompactCurrency(progress.spent, currencySymbol)}/${formatCompactCurrency(progress.rule.amount, currencySymbol)})",
                        style = MaterialTheme.typography.labelSmall.copy(fontFamily = ReceiptMonoFontFamily),
                        fontWeight = FontWeight.SemiBold,
                        color = tint,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
        }
    }
}

@Composable
fun CreditCardAdvancedRulesCard(
    title: String = "Credit Card Spend Targets & Limits",
    subtitle: String = "Recurring annual milestones & custom year, quarter, or month limits",
    rulesProgress: List<CreditCardRuleProgress>,
    currencySymbol: String,
    showCardNameOnItems: Boolean = false,
    onAddRuleClick: () -> Unit,
    onEditRule: (CreditCardSpendRule) -> Unit,
    onDeleteRule: (CreditCardSpendRule) -> Unit,
    modifier: Modifier = Modifier
) {
    val dimens = LocalAppDimens.current
    val performHaptic = rememberAppHapticPerformer()

    Card(
        shape = RoundedCornerShape(24.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLow),
        elevation = CardDefaults.cardElevation(defaultElevation = 0.dp),
        modifier = modifier
            .fillMaxWidth()
            .animateContentSize(spring(dampingRatio = Spring.DampingRatioNoBouncy, stiffness = Spring.StiffnessMediumLow))
            .testTag("cc_advanced_rules_card")
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(dimens.cardPadding),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    modifier = Modifier.weight(1f)
                ) {
                    SquircleIconBadge(
                        icon = Icons.Default.Flag,
                        tint = MaterialTheme.colorScheme.primary,
                        containerColor = MaterialTheme.colorScheme.primaryContainer,
                        contentDescription = "Credit Card Targets"
                    )
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = title,
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        Text(
                            text = subtitle,
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
                Spacer(modifier = Modifier.width(8.dp))
                FilledTonalButton(
                    onClick = {
                        performHaptic()
                        onAddRuleClick()
                    },
                    shape = RoundedCornerShape(50),
                    contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp),
                    modifier = Modifier
                        .heightIn(min = 40.dp)
                        .testTag("cc_advanced_rules_add_button")
                ) {
                    Icon(
                        imageVector = Icons.Default.Add,
                        contentDescription = "Add Target or Limit",
                        modifier = Modifier.size(16.dp)
                    )
                    Spacer(modifier = Modifier.width(4.dp))
                    Text("Add", style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.Bold)
                }
            }

            if (rulesProgress.isEmpty()) {
                Surface(
                    shape = RoundedCornerShape(16.dp),
                    color = MaterialTheme.colorScheme.surfaceContainer,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(
                        text = "No spend targets or extra limits yet. Tap Add to set a recurring yearly spend target (just pick the starting year) or an additional quarter, month, or custom period limit.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(12.dp)
                    )
                }
            } else {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    rulesProgress.forEach { progress ->
                        CreditCardRuleProgressItem(
                            progress = progress,
                            currencySymbol = currencySymbol,
                            showCardName = showCardNameOnItems,
                            onEditClick = { onEditRule(progress.rule) },
                            onDeleteClick = { onDeleteRule(progress.rule) }
                        )
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun AddEditCreditCardRuleDialog(
    currencySymbol: String,
    creditCardAccounts: List<FinancialAccount>,
    lockedAccount: FinancialAccount? = null,
    editingRule: CreditCardSpendRule? = null,
    onDismiss: () -> Unit,
    onSave: (CreditCardSpendRule) -> Unit
) {
    val dimens = LocalAppDimens.current
    val performHaptic = rememberAppHapticPerformer()
    val currentYear = remember { Calendar.getInstance().get(Calendar.YEAR) }

    val selectableCards = remember(creditCardAccounts, lockedAccount) {
        if (lockedAccount != null) listOf(lockedAccount) else creditCardAccounts
    }

    var selectedAccountId by remember(editingRule, lockedAccount, selectableCards) {
        mutableStateOf(
            lockedAccount?.id
                ?: editingRule?.accountId?.takeIf { it.isNotBlank() }
                ?: selectableCards.firstOrNull()?.id.orEmpty()
        )
    }
    var selectedAccountName by remember(editingRule, lockedAccount, selectableCards) {
        mutableStateOf(
            lockedAccount?.name
                ?: editingRule?.accountName?.takeIf { it.isNotBlank() }
                ?: selectableCards.firstOrNull()?.name.orEmpty()
        )
    }
    var kind by remember(editingRule) {
        mutableStateOf(editingRule?.kind ?: CreditCardRuleKind.SPEND_TARGET)
    }
    var period by remember(editingRule) {
        mutableStateOf(editingRule?.period ?: CreditCardRulePeriod.YEARLY)
    }
    var amountText by remember(editingRule) {
        mutableStateOf(
            editingRule?.amount?.takeIf { it > 0.0 }?.let { amt ->
                if (amt % 1.0 == 0.0) amt.toLong().toString() else amt.toString()
            }.orEmpty()
        )
    }
    var labelText by remember(editingRule) {
        mutableStateOf(editingRule?.label.orEmpty())
    }
    var startYear by remember(editingRule) {
        mutableIntStateOf((editingRule?.startYear ?: currentYear).coerceIn(2000, 2100))
    }
    var startYearText by remember(editingRule) {
        mutableStateOf(((editingRule?.startYear ?: currentYear).coerceIn(2000, 2100)).toString())
    }
    var startMonth by remember(editingRule) {
        mutableIntStateOf(editingRule?.startMonth ?: 1)
    }
    var quarter by remember(editingRule) {
        mutableIntStateOf(editingRule?.quarter ?: 0)
    }
    var durationMonths by remember(editingRule) {
        mutableIntStateOf((editingRule?.durationMonths ?: 3).coerceIn(1, 24))
    }
    var recurringYearly by remember(editingRule) {
        mutableStateOf(editingRule?.recurringYearly ?: true)
    }
    var showOptionalAnchorMonth by remember(editingRule) {
        mutableStateOf((editingRule?.period == CreditCardRulePeriod.YEARLY) && (editingRule.startMonth > 1))
    }
    var attemptedSave by remember { mutableStateOf(false) }

    val parsedAmount = amountText.trim().toDoubleOrNull() ?: 0.0
    val amountError = if (attemptedSave && parsedAmount <= 0.0) "Enter an amount greater than 0." else null
    val parsedYear = startYearText.trim().toIntOrNull()?.takeIf { it in 2000..2100 } ?: startYear
    val yearError = if (attemptedSave && startYearText.trim().toIntOrNull()?.let { it in 2000..2100 } != true) {
        "Enter a valid 4-digit year (2000–2100)."
    } else {
        null
    }

    val previewRule = remember(
        selectedAccountId,
        selectedAccountName,
        labelText,
        kind,
        parsedAmount,
        period,
        parsedYear,
        startMonth,
        quarter,
        durationMonths,
        recurringYearly
    ) {
        CreditCardSpendRule(
            id = editingRule?.id.orEmpty(),
            accountId = selectedAccountId,
            accountName = selectedAccountName,
            label = labelText.trim(),
            kind = kind,
            amount = parsedAmount.coerceAtLeast(1.0),
            period = period,
            startYear = parsedYear,
            startMonth = when (period) {
                CreditCardRulePeriod.YEARLY -> if (showOptionalAnchorMonth) startMonth.coerceIn(1, 12) else 1
                CreditCardRulePeriod.MONTHLY -> startMonth.coerceIn(0, 12)
                CreditCardRulePeriod.CUSTOM -> startMonth.coerceIn(1, 12)
                else -> 1
            },
            quarter = when (period) {
                CreditCardRulePeriod.QUARTERLY -> quarter.coerceIn(0, 4)
                CreditCardRulePeriod.HALF_YEARLY -> quarter.coerceIn(0, 2)
                else -> 0
            },
            durationMonths = if (period == CreditCardRulePeriod.CUSTOM) durationMonths.coerceIn(1, 24) else 12,
            recurringYearly = recurringYearly,
            isEnabled = true
        )
    }
    val previewWindow = remember(previewRule) {
        CreditCardRulePeriodUtils.resolveWindow(previewRule)
    }

    Dialog(onDismissRequest = onDismiss) {
        AnimatedModalSheetContainer {
            Surface(
                shape = RoundedCornerShape(28.dp),
                color = MaterialTheme.colorScheme.surfaceContainerHigh,
                tonalElevation = 6.dp,
                modifier = Modifier.testTag("add_edit_cc_rule_dialog")
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(dimens.cardPadding)
                        .verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        SquircleIconBadge(
                            icon = if (kind == CreditCardRuleKind.SPEND_TARGET) Icons.Default.Flag else Icons.Default.Shield,
                            tint = MaterialTheme.colorScheme.primary,
                            containerColor = MaterialTheme.colorScheme.primaryContainer,
                            contentDescription = "Credit Card Spend Rule"
                        )
                        Column {
                            Text(
                                text = if (editingRule != null) "Edit Card Target / Limit" else "Add Card Target / Limit",
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.Bold
                            )
                            Text(
                                text = lockedAccount?.name ?: "Advanced Credit Card Rule",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }

                    // Card picker if opened from Settings -> Advanced with multiple cards
                    if (lockedAccount == null && selectableCards.isNotEmpty()) {
                        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            Text(
                                text = "Credit Card",
                                style = MaterialTheme.typography.labelMedium,
                                fontWeight = FontWeight.SemiBold,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .horizontalScroll(rememberScrollState()),
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                selectableCards.forEach { card ->
                                    val chosen = selectedAccountId == card.id ||
                                        (selectedAccountId.isBlank() && selectedAccountName == card.name)
                                    FilterChip(
                                        selected = chosen,
                                        onClick = {
                                            performHaptic()
                                            selectedAccountId = card.id
                                            selectedAccountName = card.name
                                        },
                                        leadingIcon = if (chosen) {
                                            { Icon(Icons.Default.Check, null, modifier = Modifier.size(14.dp)) }
                                        } else null,
                                        label = { Text(card.name, maxLines = 1, overflow = TextOverflow.Ellipsis) },
                                        shape = RoundedCornerShape(50),
                                        modifier = Modifier.testTag("cc_rule_card_chip_${card.id}")
                                    )
                                }
                            }
                        }
                    }

                    // Rule Kind Switcher: Spend Target vs Additional Limit
                    SingleChoiceSegmentedButtonRow(
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("cc_rule_kind_segmented")
                    ) {
                        CreditCardRuleKind.entries.forEachIndexed { idx, option ->
                            SegmentedButton(
                                selected = kind == option,
                                onClick = {
                                    performHaptic()
                                    kind = option
                                },
                                shape = SegmentedButtonDefaults.itemShape(idx, CreditCardRuleKind.entries.size),
                                modifier = Modifier.testTag("cc_rule_kind_${option.name.lowercase()}")
                            ) {
                                Text(option.label, maxLines = 1)
                            }
                        }
                    }

                    // Amount Field
                    OutlinedTextField(
                        value = amountText,
                        onValueChange = { raw ->
                            amountText = raw.filter { it.isDigit() || it == '.' }.take(12)
                        },
                        label = {
                            Text(
                                if (kind == CreditCardRuleKind.SPEND_TARGET) {
                                    "Target Spend Amount ($currencySymbol)"
                                } else {
                                    "Additional Spend Limit ($currencySymbol)"
                                }
                            )
                        },
                        placeholder = { Text(if (kind == CreditCardRuleKind.SPEND_TARGET) "e.g. 200000" else "e.g. 50000") },
                        textStyle = MaterialTheme.typography.bodyLarge.copy(
                            fontFamily = ReceiptMonoFontFamily,
                            fontWeight = FontWeight.Bold
                        ),
                        isError = amountError != null,
                        supportingText = amountError?.let { err -> { Text(err) } },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                        singleLine = true,
                        shape = RoundedCornerShape(16.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("cc_rule_amount_input")
                    )

                    // Period Selector
                    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Text(
                            text = "Period",
                            style = MaterialTheme.typography.labelMedium,
                            fontWeight = FontWeight.SemiBold,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        FlowRow(
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                            verticalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            CreditCardRulePeriod.entries.forEach { p ->
                                val selected = period == p
                                FilterChip(
                                    selected = selected,
                                    onClick = {
                                        performHaptic()
                                        period = p
                                        if (p == CreditCardRulePeriod.MONTHLY && startMonth !in 0..12) {
                                            startMonth = 0
                                        } else if (p == CreditCardRulePeriod.CUSTOM && startMonth == 0) {
                                            startMonth = 1
                                        }
                                    },
                                    label = { Text(p.label) },
                                    shape = RoundedCornerShape(50),
                                    modifier = Modifier.testTag("cc_rule_period_${p.name.lowercase()}")
                                )
                            }
                        }
                    }

                    // Recurring Yearly Toggle
                    Surface(
                        shape = RoundedCornerShape(16.dp),
                        color = MaterialTheme.colorScheme.surfaceContainer,
                        modifier = Modifier.fillMaxWidth()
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
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                modifier = Modifier.weight(1f)
                            ) {
                                Icon(
                                    imageVector = Icons.Default.Repeat,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.primary,
                                    modifier = Modifier.size(18.dp)
                                )
                                Column {
                                    Text(
                                        text = "Recurring Every Year",
                                        style = MaterialTheme.typography.labelLarge,
                                        fontWeight = FontWeight.SemiBold
                                    )
                                    Text(
                                        text = "Repeats automatically each year from starting year",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                            }
                            M3CheckmarkSwitch(
                                checked = recurringYearly,
                                onCheckedChange = { recurringYearly = it },
                                modifier = Modifier.testTag("cc_rule_recurring_switch")
                            )
                        }
                    }

                    // Starting Year Picker (Stepper + Editable Field + Quick Chips)
                    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Text(
                            text = if (recurringYearly) "Starting Year" else "Target Year",
                            style = MaterialTheme.typography.labelMedium,
                            fontWeight = FontWeight.SemiBold,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            IconButton(
                                onClick = {
                                    performHaptic()
                                    val next = (parsedYear - 1).coerceIn(2000, 2100)
                                    startYear = next
                                    startYearText = next.toString()
                                },
                                modifier = Modifier.testTag("cc_rule_year_minus")
                            ) {
                                Icon(Icons.Default.Remove, contentDescription = "Previous Year")
                            }
                            OutlinedTextField(
                                value = startYearText,
                                onValueChange = { raw ->
                                    val clean = raw.filter { it.isDigit() }.take(4)
                                    startYearText = clean
                                    clean.toIntOrNull()?.takeIf { it in 2000..2100 }?.let { startYear = it }
                                },
                                label = { Text(if (recurringYearly) "Start Year" else "Year") },
                                textStyle = MaterialTheme.typography.bodyLarge.copy(
                                    fontFamily = ReceiptMonoFontFamily,
                                    fontWeight = FontWeight.Bold
                                ),
                                isError = yearError != null,
                                supportingText = yearError?.let { err -> { Text(err) } },
                                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                                singleLine = true,
                                shape = RoundedCornerShape(14.dp),
                                modifier = Modifier
                                    .weight(1f)
                                    .testTag("cc_rule_start_year_input")
                            )
                            IconButton(
                                onClick = {
                                    performHaptic()
                                    val next = (parsedYear + 1).coerceIn(2000, 2100)
                                    startYear = next
                                    startYearText = next.toString()
                                },
                                modifier = Modifier.testTag("cc_rule_year_plus")
                            ) {
                                Icon(Icons.Default.Add, contentDescription = "Next Year")
                            }
                        }
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .horizontalScroll(rememberScrollState()),
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            listOf(currentYear - 1, currentYear, currentYear + 1).forEach { yr ->
                                FilterChip(
                                    selected = parsedYear == yr,
                                    onClick = {
                                        performHaptic()
                                        startYear = yr
                                        startYearText = yr.toString()
                                    },
                                    label = { Text(yr.toString()) },
                                    shape = RoundedCornerShape(50),
                                    modifier = Modifier.testTag("cc_rule_quick_year_$yr")
                                )
                            }
                        }
                    }

                    // Period-specific controls
                    when (period) {
                        CreditCardRulePeriod.YEARLY -> {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Text(
                                    text = "Custom Anniversary Start Month (Optional)",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    modifier = Modifier.weight(1f)
                                )
                                TextButton(onClick = { showOptionalAnchorMonth = !showOptionalAnchorMonth }) {
                                    Text(if (showOptionalAnchorMonth) "Use Jan–Dec" else "Set Month")
                                }
                            }
                            AnimatedVisibility(visible = showOptionalAnchorMonth) {
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .horizontalScroll(rememberScrollState()),
                                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                                ) {
                                    CreditCardRulePeriodUtils.MONTH_SHORT_NAMES.forEachIndexed { idx, name ->
                                        val m = idx + 1
                                        FilterChip(
                                            selected = startMonth == m,
                                            onClick = {
                                                performHaptic()
                                                startMonth = m
                                            },
                                            label = { Text(name) },
                                            shape = RoundedCornerShape(50)
                                        )
                                    }
                                }
                            }
                        }

                        CreditCardRulePeriod.QUARTERLY -> {
                            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                Text(
                                    text = "Quarter",
                                    style = MaterialTheme.typography.labelMedium,
                                    fontWeight = FontWeight.SemiBold,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                                FlowRow(
                                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                                    verticalArrangement = Arrangement.spacedBy(6.dp)
                                ) {
                                    listOf(
                                        0 to "Auto Active Quarter",
                                        1 to "Q1 (Jan–Mar)",
                                        2 to "Q2 (Apr–Jun)",
                                        3 to "Q3 (Jul–Sep)",
                                        4 to "Q4 (Oct–Dec)"
                                    ).forEach { (qVal, qLabel) ->
                                        FilterChip(
                                            selected = quarter == qVal,
                                            onClick = {
                                                performHaptic()
                                                quarter = qVal
                                            },
                                            label = { Text(qLabel) },
                                            shape = RoundedCornerShape(50),
                                            modifier = Modifier.testTag("cc_rule_quarter_$qVal")
                                        )
                                    }
                                }
                            }
                        }

                        CreditCardRulePeriod.HALF_YEARLY -> {
                            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                Text(
                                    text = "Half-Year Window",
                                    style = MaterialTheme.typography.labelMedium,
                                    fontWeight = FontWeight.SemiBold,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                                FlowRow(
                                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                                    verticalArrangement = Arrangement.spacedBy(6.dp)
                                ) {
                                    listOf(
                                        0 to "Auto Active Half",
                                        1 to "H1 (Jan–Jun)",
                                        2 to "H2 (Jul–Dec)"
                                    ).forEach { (hVal, hLabel) ->
                                        FilterChip(
                                            selected = quarter == hVal,
                                            onClick = {
                                                performHaptic()
                                                quarter = hVal
                                            },
                                            label = { Text(hLabel) },
                                            shape = RoundedCornerShape(50)
                                        )
                                    }
                                }
                            }
                        }

                        CreditCardRulePeriod.MONTHLY -> {
                            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                Text(
                                    text = "Month",
                                    style = MaterialTheme.typography.labelMedium,
                                    fontWeight = FontWeight.SemiBold,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .horizontalScroll(rememberScrollState()),
                                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                                ) {
                                    FilterChip(
                                        selected = startMonth == 0,
                                        onClick = {
                                            performHaptic()
                                            startMonth = 0
                                        },
                                        label = { Text("Auto Every Month") },
                                        shape = RoundedCornerShape(50)
                                    )
                                    CreditCardRulePeriodUtils.MONTH_SHORT_NAMES.forEachIndexed { idx, name ->
                                        val m = idx + 1
                                        FilterChip(
                                            selected = startMonth == m,
                                            onClick = {
                                                performHaptic()
                                                startMonth = m
                                            },
                                            label = { Text(name) },
                                            shape = RoundedCornerShape(50)
                                        )
                                    }
                                }
                            }
                        }

                        CreditCardRulePeriod.CUSTOM -> {
                            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                Text(
                                    text = "Custom Start Month",
                                    style = MaterialTheme.typography.labelMedium,
                                    fontWeight = FontWeight.SemiBold,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .horizontalScroll(rememberScrollState()),
                                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                                ) {
                                    CreditCardRulePeriodUtils.MONTH_SHORT_NAMES.forEachIndexed { idx, name ->
                                        val m = idx + 1
                                        FilterChip(
                                            selected = startMonth == m,
                                            onClick = {
                                                performHaptic()
                                                startMonth = m
                                            },
                                            label = { Text(name) },
                                            shape = RoundedCornerShape(50)
                                        )
                                    }
                                }
                                Text(
                                    text = "Duration (Months)",
                                    style = MaterialTheme.typography.labelMedium,
                                    fontWeight = FontWeight.SemiBold,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                                FlowRow(
                                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                                    verticalArrangement = Arrangement.spacedBy(6.dp)
                                ) {
                                    listOf(1, 2, 3, 4, 6, 9, 12).forEach { months ->
                                        FilterChip(
                                            selected = durationMonths == months,
                                            onClick = {
                                                performHaptic()
                                                durationMonths = months
                                            },
                                            label = { Text(if (months == 1) "1 Mo" else "$months Mo") },
                                            shape = RoundedCornerShape(50),
                                            modifier = Modifier.testTag("cc_rule_custom_months_$months")
                                        )
                                    }
                                }
                            }
                        }
                    }

                    // Optional Label
                    OutlinedTextField(
                        value = labelText,
                        onValueChange = { labelText = it.take(80) },
                        label = { Text("Label (Optional)") },
                        placeholder = {
                            Text(
                                if (kind == CreditCardRuleKind.SPEND_TARGET) {
                                    "e.g. Annual Fee Waiver, Milestone Bonus"
                                } else {
                                    "e.g. Q4 Cap, Travel Spend Cap"
                                }
                            )
                        },
                        singleLine = true,
                        shape = RoundedCornerShape(16.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("cc_rule_label_input")
                    )

                    // Live Active Period Preview
                    Surface(
                        shape = RoundedCornerShape(14.dp),
                        color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.6f),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("cc_rule_window_preview")
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 9.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Default.Tune,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.size(16.dp)
                            )
                            Column {
                                Text(
                                    text = previewWindow.periodLabel,
                                    style = MaterialTheme.typography.labelMedium,
                                    fontWeight = FontWeight.Bold,
                                    color = MaterialTheme.colorScheme.onPrimaryContainer
                                )
                                Text(
                                    text = "Tracks: ${previewWindow.dateRangeLabel}",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onPrimaryContainer.copy(alpha = 0.85f)
                                )
                            }
                        }
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.End,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        TextButton(onClick = onDismiss) { Text("Cancel") }
                        Spacer(modifier = Modifier.width(8.dp))
                        Button(
                            onClick = {
                                attemptedSave = true
                                val validAmt = amountText.trim().toDoubleOrNull() ?: 0.0
                                val validYr = startYearText.trim().toIntOrNull()?.takeIf { it in 2000..2100 }
                                if (validAmt > 0.0 && validYr != null) {
                                    performHaptic()
                                    onSave(previewRule.copy(amount = validAmt, startYear = validYr))
                                }
                            },
                            shape = RoundedCornerShape(50),
                            modifier = Modifier.testTag("cc_rule_save_button")
                        ) {
                            Text(if (editingRule != null) "Update" else "Save")
                        }
                    }
                }
            }
        }
    }
}
