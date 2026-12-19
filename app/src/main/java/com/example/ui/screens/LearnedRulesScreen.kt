package com.example.ui.screens

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateContentSize
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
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
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.CompareArrows
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.AutoFixHigh
import androidx.compose.material.icons.filled.Block
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Link
import androidx.compose.material.icons.filled.LinkOff
import androidx.compose.material.icons.filled.PhoneAndroid
import androidx.compose.material.icons.filled.Rule
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.outlined.AccountBalanceWallet
import androidx.compose.material.icons.outlined.CreditCard
import androidx.compose.material.icons.outlined.Label
import androidx.compose.material.icons.outlined.Savings
import androidx.compose.material.icons.outlined.SyncAlt
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.InputChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.example.data.model.ExpenseCategories
import com.example.data.model.ExpenseTransaction
import com.example.data.rules.AutoLearningSettings
import com.example.data.rules.LearnedMerchantRule
import com.example.data.rules.MerchantFingerprinter
import com.example.data.rules.RefundLinkSuggestion
import com.example.data.rules.RefundMatchCandidate
import com.example.ui.components.M3CheckmarkSwitch
import com.example.ui.components.ReceiptDashedDividerLine
import com.example.ui.components.formatCurrency
import com.example.ui.theme.LocalAppDimens
import com.example.ui.theme.ReceiptMonoFontFamily
import com.example.ui.theme.groupedCardShape
import com.example.ui.theme.rememberAppHapticPerformer
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

private enum class LearnedRuleFilterTab(val label: String) {
    ALL("All"),
    CATEGORIES("Categories"),
    AUTO_EXCLUDE("Auto-Exclude"),
    SELF_TRANSFERS("Self-Transfers")
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun LearnedRulesSettingsPage(
    rules: List<LearnedMerchantRule>,
    settings: AutoLearningSettings,
    availableCategories: List<String>,
    refundSuggestions: List<RefundLinkSuggestion> = emptyList(),
    currencySymbol: String = "₹",
    onReviewRefundSuggestion: (RefundLinkSuggestion) -> Unit = {},
    onDismissRefundSuggestion: (String) -> Unit = {},
    onUpdateSettings: (AutoLearningSettings) -> Unit,
    onUpsertRule: (LearnedMerchantRule) -> Unit,
    onToggleRuleEnabled: (String, Boolean) -> Unit,
    onDeleteRule: (String) -> Unit,
    onAddCustomExcludeKeyword: (String) -> Unit,
    onRemoveCustomExcludeKeyword: (String) -> Unit,
    onClearDismissedRefunds: () -> Unit,
    onSettingsBackupClick: () -> Unit = {},
    onBackClick: () -> Unit
) {
    val dimens = LocalAppDimens.current
    val performHaptic = rememberAppHapticPerformer()

    var selectedTab by remember { mutableStateOf(LearnedRuleFilterTab.ALL) }
    var searchQuery by remember { mutableStateOf("") }
    var editingRule by remember { mutableStateOf<LearnedMerchantRule?>(null) }
    var showCreateRuleDialog by remember { mutableStateOf(false) }
    var newKeywordInput by remember { mutableStateOf("") }

    val filteredRules = remember(rules, selectedTab, searchQuery) {
        val q = searchQuery.trim()
        rules.filter { rule ->
            val matchesTab = when (selectedTab) {
                LearnedRuleFilterTab.ALL -> true
                LearnedRuleFilterTab.CATEGORIES -> rule.learnedCategory.isNotBlank()
                LearnedRuleFilterTab.AUTO_EXCLUDE -> rule.autoExclude
                LearnedRuleFilterTab.SELF_TRANSFERS -> false
            }
            val matchesQuery = q.isBlank() ||
                rule.displayName.contains(q, ignoreCase = true) ||
                rule.merchantKey.contains(q, ignoreCase = true) ||
                rule.sampleTitle.contains(q, ignoreCase = true) ||
                rule.learnedCategory.contains(q, ignoreCase = true)
            matchesTab && matchesQuery
        }
    }

    if (showCreateRuleDialog || editingRule != null) {
        EditLearnedRuleDialog(
            initialRule = editingRule,
            availableCategories = availableCategories,
            onDismiss = {
                showCreateRuleDialog = false
                editingRule = null
            },
            onSave = { savedRule ->
                onUpsertRule(savedRule)
                showCreateRuleDialog = false
                editingRule = null
            }
        )
    }

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .testTag("learned_rules_settings_page"),
        contentPadding = PaddingValues(top = 6.dp, bottom = 48.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        item {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(end = dimens.horizontalPadding),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Box(modifier = Modifier.weight(1f)) {
                    SettingsCategoryDetailHeader(
                        title = "Learned Rules",
                        onBackClick = onBackClick
                    )
                }
                IconButton(
                    onClick = {
                        performHaptic()
                        onSettingsBackupClick()
                    },
                    modifier = Modifier
                        .minimumInteractiveComponentSize()
                        .testTag("learned_rules_backup_button")
                ) {
                    Icon(
                        imageVector = Icons.Default.PhoneAndroid,
                        contentDescription = "Export or import settings and rules",
                        tint = MaterialTheme.colorScheme.primary
                    )
                }
                Spacer(modifier = Modifier.width(4.dp))
                FilledTonalButton(
                    onClick = {
                        performHaptic()
                        showCreateRuleDialog = true
                    },
                    shape = CircleShape,
                    contentPadding = PaddingValues(horizontal = 14.dp, vertical = 8.dp),
                    modifier = Modifier
                        .minimumInteractiveComponentSize()
                        .testTag("add_learned_rule_button")
                ) {
                    Icon(
                        imageVector = Icons.Default.Add,
                        contentDescription = "Add custom rule",
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("Add Rule", style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.SemiBold)
                }
            }
        }

        if (refundSuggestions.isNotEmpty()) {
            item(key = "settings_learned_rules_refund_banner") {
                RefundSuggestionHomeBanner(
                    suggestions = refundSuggestions,
                    currencySymbol = currencySymbol,
                    onReviewAndLink = onReviewRefundSuggestion,
                    onDismissSuggestion = onDismissRefundSuggestion,
                    modifier = Modifier.padding(horizontal = dimens.horizontalPadding)
                )
            }
        }

        // Subtitle + Zero-AI badge
        item {
            Surface(
                shape = RoundedCornerShape(20.dp),
                color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.55f),
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = dimens.horizontalPadding)
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 16.dp, vertical = 14.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Surface(
                        shape = CircleShape,
                        color = MaterialTheme.colorScheme.primary,
                        contentColor = MaterialTheme.colorScheme.onPrimary,
                        modifier = Modifier.size(40.dp)
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Icon(
                                imageVector = Icons.Default.Rule,
                                contentDescription = null,
                                modifier = Modifier.size(20.dp)
                            )
                        }
                    }
                    Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                        Text(
                            text = "On-Device Rule Memory",
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        Text(
                            text = "100% deterministic — no AI. Automatically learns categories & exclusions from your edits and asks before linking refunds.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }
        }

        // Master Automation Controls Card
        item {
            Card(
                shape = RoundedCornerShape(24.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLow),
                elevation = CardDefaults.cardElevation(defaultElevation = 0.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = dimens.horizontalPadding)
                    .testTag("auto_learning_controls_card")
            ) {
                Column(modifier = Modifier.padding(horizontal = 16.dp, vertical = 12.dp)) {
                    Text(
                        text = "AUTOMATION CONTROLS",
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.padding(bottom = 6.dp)
                    )
                    RuleToggleRow(
                        icon = Icons.Outlined.Label,
                        title = "Auto-apply learned categories",
                        subtitle = "Assigns your remembered category to new SMS & entries",
                        checked = settings.autoCategorizeEnabled,
                        testTag = "toggle_auto_categorize",
                        onCheckedChange = {
                            performHaptic()
                            onUpdateSettings(settings.copy(autoCategorizeEnabled = it))
                        }
                    )
                    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.45f))
                    RuleToggleRow(
                        icon = Icons.Default.Block,
                        title = "Auto-exclude learned merchants",
                        subtitle = "Excludes new receipts from merchants you excluded before",
                        checked = settings.autoExcludeMerchantsEnabled,
                        testTag = "toggle_auto_exclude_merchants",
                        onCheckedChange = {
                            performHaptic()
                            onUpdateSettings(settings.copy(autoExcludeMerchantsEnabled = it))
                        }
                    )
                    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.45f))
                    RuleToggleRow(
                        icon = Icons.Default.Link,
                        title = "Suggest cashback & refund links",
                        subtitle = "Always asks before linking a credit to reduce original spend",
                        checked = settings.refundSuggestionsEnabled,
                        testTag = "toggle_refund_suggestions",
                        onCheckedChange = {
                            performHaptic()
                            onUpdateSettings(settings.copy(refundSuggestionsEnabled = it))
                        }
                    )
                    if (settings.dismissedRefundTransactionIds.isNotEmpty()) {
                        Spacer(modifier = Modifier.height(6.dp))
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.End
                        ) {
                            TextButton(
                                onClick = {
                                    performHaptic()
                                    onClearDismissedRefunds()
                                },
                                modifier = Modifier.testTag("restore_dismissed_refunds_button")
                            ) {
                                Text(
                                    text = "Restore ${settings.dismissedRefundTransactionIds.size} dismissed refund suggestions",
                                    style = MaterialTheme.typography.labelMedium
                                )
                            }
                        }
                    }
                }
            }
        }

        // Filter Tabs
        item {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState())
                    .padding(horizontal = dimens.horizontalPadding),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                LearnedRuleFilterTab.entries.forEach { tab ->
                    val countSuffix = when (tab) {
                        LearnedRuleFilterTab.ALL -> " (${rules.size})"
                        LearnedRuleFilterTab.CATEGORIES -> " (${rules.count { it.learnedCategory.isNotBlank() }})"
                        LearnedRuleFilterTab.AUTO_EXCLUDE -> " (${rules.count { it.autoExclude }})"
                        LearnedRuleFilterTab.SELF_TRANSFERS -> ""
                    }
                    FilterChip(
                        selected = selectedTab == tab,
                        onClick = {
                            performHaptic()
                            selectedTab = tab
                        },
                        label = {
                            Text(
                                text = "${tab.label}$countSuffix",
                                fontWeight = if (selectedTab == tab) FontWeight.SemiBold else FontWeight.Normal
                            )
                        },
                        leadingIcon = if (selectedTab == tab) {
                            {
                                Icon(
                                    imageVector = Icons.Default.Check,
                                    contentDescription = null,
                                    modifier = Modifier.size(16.dp)
                                )
                            }
                        } else null,
                        colors = FilterChipDefaults.filterChipColors(
                            selectedContainerColor = MaterialTheme.colorScheme.secondaryContainer,
                            selectedLabelColor = MaterialTheme.colorScheme.onSecondaryContainer
                        ),
                        modifier = Modifier.testTag("learned_rules_tab_${tab.name.lowercase()}")
                    )
                }
            }
        }

        // Search input (for merchant rules tabs)
        if (selectedTab != LearnedRuleFilterTab.SELF_TRANSFERS && rules.isNotEmpty()) {
            item {
                OutlinedTextField(
                    value = searchQuery,
                    onValueChange = { searchQuery = it },
                    placeholder = { Text("Search merchant or category…") },
                    leadingIcon = { Icon(Icons.Default.Search, contentDescription = null) },
                    trailingIcon = {
                        if (searchQuery.isNotBlank()) {
                            IconButton(onClick = { searchQuery = "" }) {
                                Icon(Icons.Default.Close, contentDescription = "Clear search")
                            }
                        }
                    },
                    singleLine = true,
                    shape = RoundedCornerShape(18.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = dimens.horizontalPadding)
                        .testTag("learned_rules_search_input")
                )
            }
        }

        // Merchant Rules Section
        if (selectedTab != LearnedRuleFilterTab.SELF_TRANSFERS) {
            if (filteredRules.isEmpty()) {
                item {
                    Card(
                        shape = RoundedCornerShape(24.dp),
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLow),
                        elevation = CardDefaults.cardElevation(defaultElevation = 0.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = dimens.horizontalPadding)
                            .testTag("learned_rules_empty_state")
                    ) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 24.dp, vertical = 28.dp),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Surface(
                                shape = CircleShape,
                                color = MaterialTheme.colorScheme.secondaryContainer,
                                modifier = Modifier.size(56.dp)
                            ) {
                                Box(contentAlignment = Alignment.Center) {
                                    Icon(
                                        imageVector = Icons.Default.AutoFixHigh,
                                        contentDescription = null,
                                        tint = MaterialTheme.colorScheme.onSecondaryContainer,
                                        modifier = Modifier.size(26.dp)
                                    )
                                }
                            }
                            Text(
                                text = if (searchQuery.isNotBlank()) "No matching rules" else "No learned merchant rules yet",
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.SemiBold,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                            Text(
                                text = if (searchQuery.isNotBlank()) {
                                    "Try another merchant keyword or tap Add Rule to create one."
                                } else {
                                    "Change any transaction's category or toggle Exclude from Budget and One Family will automatically remember it here."
                                },
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }
            } else {
                itemsIndexed(filteredRules, key = { _, r -> r.id }) { index, rule ->
                    LearnedRuleCardRow(
                        rule = rule,
                        shape = groupedCardShape(index = index, count = filteredRules.size),
                        onEdit = {
                            performHaptic()
                            editingRule = rule
                        },
                        onToggleEnabled = { enabled ->
                            performHaptic()
                            onToggleRuleEnabled(rule.id, enabled)
                        },
                        onDelete = {
                            performHaptic()
                            onDeleteRule(rule.id)
                        },
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = dimens.horizontalPadding)
                    )
                }
            }
        }

        // Self-Transfer & Custom Exclude Patterns Section
        if (selectedTab == LearnedRuleFilterTab.ALL || selectedTab == LearnedRuleFilterTab.SELF_TRANSFERS) {
            item {
                Card(
                    shape = RoundedCornerShape(24.dp),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLow),
                    elevation = CardDefaults.cardElevation(defaultElevation = 0.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = dimens.horizontalPadding)
                        .testTag("self_transfer_patterns_card")
                ) {
                    Column(
                        modifier = Modifier.padding(horizontal = 16.dp, vertical = 14.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Text(
                            text = "SELF-TRANSFER & CARD BILL AUTO-EXCLUDE",
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.primary
                        )
                        RuleToggleRow(
                            icon = Icons.Outlined.CreditCard,
                            title = "Credit card bill payments",
                            subtitle = "Matches CRED, CC Bill, Card Payment, Autopay CC",
                            checked = settings.autoExcludeCardBillsEnabled,
                            testTag = "toggle_exclude_card_bills",
                            onCheckedChange = {
                                performHaptic()
                                onUpdateSettings(settings.copy(autoExcludeCardBillsEnabled = it))
                            }
                        )
                        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.45f))
                        RuleToggleRow(
                            icon = Icons.Outlined.SyncAlt,
                            title = "Own-account & self transfers",
                            subtitle = "Matches Self Transfer, Own A/c, and transfers to your saved account digits",
                            checked = settings.autoExcludeSelfTransfersEnabled,
                            testTag = "toggle_exclude_self_transfers",
                            onCheckedChange = {
                                performHaptic()
                                onUpdateSettings(settings.copy(autoExcludeSelfTransfersEnabled = it))
                            }
                        )
                        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.45f))
                        RuleToggleRow(
                            icon = Icons.Outlined.AccountBalanceWallet,
                            title = "Wallet self top-ups",
                            subtitle = "Matches Add Money to Wallet, Amazon Pay Load, Wallet Top-Up",
                            checked = settings.autoExcludeWalletTopUpsEnabled,
                            testTag = "toggle_exclude_wallet_topups",
                            onCheckedChange = {
                                performHaptic()
                                onUpdateSettings(settings.copy(autoExcludeWalletTopUpsEnabled = it))
                            }
                        )

                        Spacer(modifier = Modifier.height(4.dp))
                        ReceiptDashedDividerLine()
                        Spacer(modifier = Modifier.height(4.dp))

                        Text(
                            text = "Custom Exclude Keywords",
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.SemiBold,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        Text(
                            text = "Any incoming SMS or receipt matching these words is automatically excluded from budget totals.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )

                        if (settings.customExcludeKeywords.isNotEmpty()) {
                            FlowRow(
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                verticalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                settings.customExcludeKeywords.forEach { kw ->
                                    InputChip(
                                        selected = true,
                                        onClick = {
                                            performHaptic()
                                            onRemoveCustomExcludeKeyword(kw)
                                        },
                                        label = { Text(kw) },
                                        trailingIcon = {
                                            Icon(
                                                imageVector = Icons.Default.Close,
                                                contentDescription = "Remove keyword $kw",
                                                modifier = Modifier.size(16.dp)
                                            )
                                        },
                                        modifier = Modifier.testTag("custom_exclude_chip_${kw.lowercase().replace(" ", "_")}")
                                    )
                                }
                            }
                        }

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            OutlinedTextField(
                                value = newKeywordInput,
                                onValueChange = { newKeywordInput = it },
                                placeholder = { Text("e.g. Rent Split, SIP, Reimburse") },
                                singleLine = true,
                                shape = RoundedCornerShape(16.dp),
                                modifier = Modifier
                                    .weight(1f)
                                    .testTag("custom_exclude_keyword_input")
                            )
                            FilledTonalButton(
                                onClick = {
                                    val clean = newKeywordInput.trim()
                                    if (clean.length >= 2) {
                                        performHaptic()
                                        onAddCustomExcludeKeyword(clean)
                                        newKeywordInput = ""
                                    }
                                },
                                enabled = newKeywordInput.trim().length >= 2,
                                shape = RoundedCornerShape(16.dp),
                                modifier = Modifier
                                    .heightIn(min = 52.dp)
                                    .testTag("add_custom_exclude_keyword_button")
                            ) {
                                Text("Add", fontWeight = FontWeight.SemiBold)
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun RuleToggleRow(
    icon: ImageVector,
    title: String,
    subtitle: String,
    checked: Boolean,
    testTag: String,
    onCheckedChange: (Boolean) -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable { onCheckedChange(!checked) }
            .padding(vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Surface(
            shape = RoundedCornerShape(14.dp),
            color = MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.7f),
            contentColor = MaterialTheme.colorScheme.onSecondaryContainer,
            modifier = Modifier.size(40.dp)
        ) {
            Box(contentAlignment = Alignment.Center) {
                Icon(imageVector = icon, contentDescription = null, modifier = Modifier.size(20.dp))
            }
        }
        Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Text(
                text = title,
                style = MaterialTheme.typography.bodyLarge,
                fontWeight = FontWeight.SemiBold,
                color = MaterialTheme.colorScheme.onSurface
            )
            Text(
                text = subtitle,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
        M3CheckmarkSwitch(
            checked = checked,
            onCheckedChange = onCheckedChange,
            modifier = Modifier.testTag(testTag)
        )
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun LearnedRuleCardRow(
    rule: LearnedMerchantRule,
    shape: RoundedCornerShape,
    onEdit: () -> Unit,
    onToggleEnabled: (Boolean) -> Unit,
    onDelete: () -> Unit,
    modifier: Modifier = Modifier
) {
    val contentAlpha = if (rule.isEnabled) 1f else 0.55f
    Card(
        onClick = onEdit,
        shape = shape,
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLow),
        elevation = CardDefaults.cardElevation(defaultElevation = 0.dp),
        modifier = modifier.testTag("learned_rule_card_${rule.id}")
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 14.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Surface(
                    shape = RoundedCornerShape(14.dp),
                    color = if (rule.autoExclude) {
                        MaterialTheme.colorScheme.tertiaryContainer
                    } else {
                        MaterialTheme.colorScheme.primaryContainer
                    },
                    contentColor = if (rule.autoExclude) {
                        MaterialTheme.colorScheme.onTertiaryContainer
                    } else {
                        MaterialTheme.colorScheme.onPrimaryContainer
                    },
                    modifier = Modifier.size(44.dp)
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(
                            imageVector = if (rule.autoExclude && rule.learnedCategory.isBlank()) {
                                Icons.Default.Block
                            } else {
                                Icons.Default.Rule
                            },
                            contentDescription = rule.displayName,
                            modifier = Modifier.size(20.dp)
                        )
                    }
                }

                Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    Text(
                        text = rule.displayName.ifBlank { MerchantFingerprinter.displayLabel(rule.merchantKey) },
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.SemiBold,
                        color = MaterialTheme.colorScheme.onSurface.copy(alpha = contentAlpha),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = buildString {
                            append("Matches: \"${rule.merchantKey}\"")
                            if (rule.hitCount > 0) append(" · Applied ${rule.hitCount}×")
                        },
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = contentAlpha),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }

                M3CheckmarkSwitch(
                    checked = rule.isEnabled,
                    onCheckedChange = onToggleEnabled,
                    modifier = Modifier.testTag("learned_rule_toggle_${rule.id}")
                )
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                FlowRow(
                    modifier = Modifier.weight(1f),
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    if (rule.learnedCategory.isNotBlank()) {
                        Surface(
                            shape = CircleShape,
                            color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.85f)
                        ) {
                            Text(
                                text = rule.learnedCategory,
                                style = MaterialTheme.typography.labelSmall,
                                fontWeight = FontWeight.SemiBold,
                                color = MaterialTheme.colorScheme.onPrimaryContainer,
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                            )
                        }
                    }
                    if (rule.autoExclude) {
                        Surface(
                            shape = CircleShape,
                            color = MaterialTheme.colorScheme.tertiaryContainer.copy(alpha = 0.85f)
                        ) {
                            Text(
                                text = "Auto-Exclude",
                                style = MaterialTheme.typography.labelSmall,
                                fontWeight = FontWeight.SemiBold,
                                color = MaterialTheme.colorScheme.onTertiaryContainer,
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                            )
                        }
                    }
                    if (!rule.autoExclude && rule.explicitExcludeOverride) {
                        Surface(
                            shape = CircleShape,
                            color = MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.75f)
                        ) {
                            Text(
                                text = "Always Include",
                                style = MaterialTheme.typography.labelSmall,
                                fontWeight = FontWeight.Medium,
                                color = MaterialTheme.colorScheme.onSecondaryContainer,
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                            )
                        }
                    }
                }

                Row(horizontalArrangement = Arrangement.spacedBy(2.dp)) {
                    IconButton(
                        onClick = onEdit,
                        modifier = Modifier
                            .size(40.dp)
                            .testTag("edit_learned_rule_${rule.id}")
                    ) {
                        Icon(
                            imageVector = Icons.Default.Edit,
                            contentDescription = "Edit rule ${rule.displayName}",
                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.size(18.dp)
                        )
                    }
                    IconButton(
                        onClick = onDelete,
                        modifier = Modifier
                            .size(40.dp)
                            .testTag("delete_learned_rule_${rule.id}")
                    ) {
                        Icon(
                            imageVector = Icons.Default.DeleteOutline,
                            contentDescription = "Delete rule ${rule.displayName}",
                            tint = MaterialTheme.colorScheme.error,
                            modifier = Modifier.size(18.dp)
                        )
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun EditLearnedRuleDialog(
    initialRule: LearnedMerchantRule?,
    availableCategories: List<String>,
    onDismiss: () -> Unit,
    onSave: (LearnedMerchantRule) -> Unit
) {
    val performHaptic = rememberAppHapticPerformer()
    var merchantInput by remember(initialRule) {
        mutableStateOf(initialRule?.displayName ?: "")
    }
    var selectedCategory by remember(initialRule) {
        mutableStateOf(initialRule?.learnedCategory ?: "")
    }
    var autoExclude by remember(initialRule) {
        mutableStateOf(initialRule?.autoExclude ?: false)
    }

    val normalizedPreview = remember(merchantInput) {
        MerchantFingerprinter.normalizeMerchantKey(merchantInput)
    }
    val canSave = normalizedPreview.length >= 2 && (selectedCategory.isNotBlank() || autoExclude)

    val categories = remember(availableCategories) {
        (availableCategories.ifEmpty { ExpenseCategories.ALL })
            .filterNot { it.equals("Unknown", ignoreCase = true) }
            .distinctBy { it.lowercase() }
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        shape = RoundedCornerShape(28.dp),
        title = {
            Text(
                text = if (initialRule == null) "Add Learned Rule" else "Edit Learned Rule",
                style = MaterialTheme.typography.titleLarge,
                fontWeight = FontWeight.Bold
            )
        },
        text = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                OutlinedTextField(
                    value = merchantInput,
                    onValueChange = { merchantInput = it },
                    label = { Text("Merchant or Keyword") },
                    placeholder = { Text("e.g. Swiggy, CRED, Uber") },
                    singleLine = true,
                    shape = RoundedCornerShape(16.dp),
                    supportingText = {
                        if (normalizedPreview.isNotBlank()) {
                            Text("Fingerprint: \"$normalizedPreview\"")
                        }
                    },
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("rule_dialog_merchant_input")
                )

                Text(
                    text = "Auto-assign Category (optional)",
                    style = MaterialTheme.typography.labelLarge,
                    fontWeight = FontWeight.SemiBold,
                    color = MaterialTheme.colorScheme.onSurface
                )

                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    FilterChip(
                        selected = selectedCategory.isBlank(),
                        onClick = {
                            performHaptic()
                            selectedCategory = ""
                        },
                        label = { Text("None") }
                    )
                    categories.forEach { cat ->
                        FilterChip(
                            selected = selectedCategory.equals(cat, ignoreCase = true),
                            onClick = {
                                performHaptic()
                                selectedCategory = cat
                            },
                            label = { Text(cat) }
                        )
                    }
                }

                Surface(
                    shape = RoundedCornerShape(16.dp),
                    color = MaterialTheme.colorScheme.surfaceContainerHigh,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable {
                                performHaptic()
                                autoExclude = !autoExclude
                            }
                            .padding(horizontal = 14.dp, vertical = 12.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "Auto-exclude from budget",
                                style = MaterialTheme.typography.bodyMedium,
                                fontWeight = FontWeight.SemiBold
                            )
                            Text(
                                text = "New transactions from this merchant won't count toward spending limits",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        M3CheckmarkSwitch(
                            checked = autoExclude,
                            onCheckedChange = {
                                performHaptic()
                                autoExclude = it
                            },
                            modifier = Modifier.testTag("rule_dialog_exclude_switch")
                        )
                    }
                }
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    performHaptic()
                    val base = initialRule ?: LearnedMerchantRule(isUserCreated = true)
                    onSave(
                        base.copy(
                            displayName = merchantInput.trim(),
                            merchantKey = normalizedPreview,
                            matchTokens = MerchantFingerprinter.extractSignificantTokens(merchantInput),
                            learnedCategory = selectedCategory,
                            autoExclude = autoExclude,
                            explicitExcludeOverride = true,
                            isEnabled = true
                        )
                    )
                },
                enabled = canSave,
                modifier = Modifier.testTag("rule_dialog_save_button")
            ) {
                Text("Save Rule", fontWeight = FontWeight.SemiBold)
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("Cancel")
            }
        }
    )
}

/**
 * Non-intrusive M3 Expressive banner on Home alerting the user that an incoming cashback or refund
 * credit matches a recent spend and offering a 1-tap Review & Link confirmation sheet.
 */
@Composable
fun RefundSuggestionHomeBanner(
    suggestions: List<RefundLinkSuggestion>,
    currencySymbol: String,
    onReviewAndLink: (RefundLinkSuggestion) -> Unit,
    onDismissSuggestion: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    val first = suggestions.firstOrNull() ?: return
    val topMatch = first.topCandidate ?: return
    val performHaptic = rememberAppHapticPerformer()
    val refundTx = first.refundTransaction
    val origExpense = topMatch.expense
    val projectedNet = (origExpense.effectiveExpenseAmount() - refundTx.amount).coerceAtLeast(0.0)

    Card(
        shape = RoundedCornerShape(24.dp),
        colors = CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.tertiaryContainer.copy(alpha = 0.72f)
        ),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.tertiary.copy(alpha = 0.30f)),
        elevation = CardDefaults.cardElevation(defaultElevation = 0.dp),
        modifier = modifier
            .fillMaxWidth()
            .animateContentSize(animationSpec = spring(stiffness = Spring.StiffnessMediumLow))
            .testTag("refund_suggestion_home_banner")
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 14.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Surface(
                    shape = CircleShape,
                    color = MaterialTheme.colorScheme.tertiary,
                    contentColor = MaterialTheme.colorScheme.onTertiary,
                    modifier = Modifier.size(38.dp)
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(
                            imageVector = Icons.Outlined.Savings,
                            contentDescription = "Refund suggestion",
                            modifier = Modifier.size(20.dp)
                        )
                    }
                }
                Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Text(
                            text = if (first.isExplicitRefundKeyword) "Cashback / Refund Detected" else "Possible Refund Match",
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.onTertiaryContainer
                        )
                        if (suggestions.size > 1) {
                            Surface(
                                shape = CircleShape,
                                color = MaterialTheme.colorScheme.tertiary.copy(alpha = 0.18f)
                            ) {
                                Text(
                                    text = "+${suggestions.size - 1} more",
                                    style = MaterialTheme.typography.labelSmall,
                                    fontWeight = FontWeight.Bold,
                                    color = MaterialTheme.colorScheme.onTertiaryContainer,
                                    modifier = Modifier.padding(horizontal = 7.dp, vertical = 2.dp)
                                )
                            }
                        }
                    }
                    Text(
                        text = "${refundTx.title} (+${formatCurrency(refundTx.amount, currencySymbol)}) looks like a refund for ${origExpense.title}",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onTertiaryContainer.copy(alpha = 0.88f),
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                IconButton(
                    onClick = {
                        performHaptic()
                        onDismissSuggestion(refundTx.id)
                    },
                    modifier = Modifier
                        .minimumInteractiveComponentSize()
                        .testTag("dismiss_refund_banner_button")
                ) {
                    Icon(
                        imageVector = Icons.Default.Close,
                        contentDescription = "Dismiss refund suggestion",
                        tint = MaterialTheme.colorScheme.onTertiaryContainer,
                        modifier = Modifier.size(18.dp)
                    )
                }
            }

            // Net spend reduction preview + match reason pills
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Surface(
                    shape = RoundedCornerShape(10.dp),
                    color = MaterialTheme.colorScheme.surface.copy(alpha = 0.75f)
                ) {
                    Text(
                        text = "Spend ${formatCurrency(origExpense.effectiveExpenseAmount(), currencySymbol)} → ${formatCurrency(projectedNet, currencySymbol)}",
                        style = MaterialTheme.typography.labelSmall.copy(fontFamily = ReceiptMonoFontFamily),
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.onSurface,
                        modifier = Modifier.padding(horizontal = 9.dp, vertical = 4.dp)
                    )
                }
                topMatch.matchReasons.take(2).forEach { reason ->
                    Surface(
                        shape = RoundedCornerShape(10.dp),
                        color = MaterialTheme.colorScheme.tertiary.copy(alpha = 0.14f)
                    ) {
                        Text(
                            text = reason,
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onTertiaryContainer,
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                        )
                    }
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Button(
                    onClick = {
                        performHaptic()
                        onReviewAndLink(first)
                    },
                    shape = CircleShape,
                    modifier = Modifier
                        .weight(1f)
                        .minimumInteractiveComponentSize()
                        .testTag("review_link_refund_banner_button")
                ) {
                    Icon(
                        imageVector = Icons.Default.Link,
                        contentDescription = null,
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("Review & Link Spend", fontWeight = FontWeight.SemiBold)
                }
                OutlinedButton(
                    onClick = {
                        performHaptic()
                        onDismissSuggestion(refundTx.id)
                    },
                    shape = CircleShape,
                    modifier = Modifier
                        .minimumInteractiveComponentSize()
                        .testTag("not_a_refund_banner_button")
                ) {
                    Text("Not a Refund")
                }
            }
        }
    }
}

/**
 * Dedicated M3 Expressive dialog/sheet for linking a cashback or refund credit to an original
 * expense, reducing the original expense's net budget impact cleanly without deleting history.
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun LinkRefundToSpendDialog(
    refundTx: ExpenseTransaction,
    currencySymbol: String,
    rankCandidates: (String) -> List<RefundMatchCandidate>,
    onConfirmLink: (ExpenseTransaction) -> Unit,
    onDismissAsNotRefund: () -> Unit,
    onDismiss: () -> Unit
) {
    val performHaptic = rememberAppHapticPerformer()
    var searchQuery by remember(refundTx.id) { mutableStateOf("") }
    val candidates = remember(refundTx.id, searchQuery) { rankCandidates(searchQuery) }
    var selectedExpenseId by remember(refundTx.id, candidates) {
        mutableStateOf(candidates.firstOrNull()?.expense?.id)
    }
    val selectedCandidate = candidates.firstOrNull { it.expense.id == selectedExpenseId }
    val dateFmt = remember { SimpleDateFormat("dd MMM yyyy", Locale.getDefault()) }

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Surface(
            shape = RoundedCornerShape(28.dp),
            color = MaterialTheme.colorScheme.surfaceContainerHigh,
            tonalElevation = 6.dp,
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 24.dp)
                .testTag("link_refund_to_spend_dialog")
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 20.dp, vertical = 20.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                // Header
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Surface(
                        shape = CircleShape,
                        color = MaterialTheme.colorScheme.tertiaryContainer,
                        contentColor = MaterialTheme.colorScheme.onTertiaryContainer,
                        modifier = Modifier.size(42.dp)
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Icon(
                                imageVector = Icons.AutoMirrored.Filled.CompareArrows,
                                contentDescription = null,
                                modifier = Modifier.size(22.dp)
                            )
                        }
                    }
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "Link Cashback / Refund",
                            style = MaterialTheme.typography.titleLarge,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        Text(
                            text = "Reduces original spend across budgets & limits",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    IconButton(onClick = onDismiss) {
                        Icon(Icons.Default.Close, contentDescription = "Close")
                    }
                }

                // Incoming Refund Receipt Slip
                Surface(
                    shape = RoundedCornerShape(18.dp),
                    color = MaterialTheme.colorScheme.surfaceContainerLowest,
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.6f)),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 14.dp, vertical = 12.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                            Text(
                                text = "INCOMING CREDIT",
                                style = MaterialTheme.typography.labelSmall,
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.tertiary
                            )
                            Text(
                                text = refundTx.title,
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.Bold,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Text(
                                text = "${refundTx.accountName} · ${dateFmt.format(Date(refundTx.transactionDateMillis))}",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                        Text(
                            text = "+${formatCurrency(refundTx.amount, currencySymbol)}",
                            style = MaterialTheme.typography.titleMedium.copy(fontFamily = ReceiptMonoFontFamily),
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.tertiary
                        )
                    }
                }

                // Search original spend
                OutlinedTextField(
                    value = searchQuery,
                    onValueChange = { searchQuery = it },
                    placeholder = { Text("Search original spend by merchant or category…") },
                    leadingIcon = { Icon(Icons.Default.Search, contentDescription = null) },
                    trailingIcon = {
                        if (searchQuery.isNotBlank()) {
                            IconButton(onClick = { searchQuery = "" }) {
                                Icon(Icons.Default.Close, contentDescription = "Clear search")
                            }
                        }
                    },
                    singleLine = true,
                    shape = RoundedCornerShape(16.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("link_refund_search_input")
                )

                Text(
                    text = if (searchQuery.isBlank()) "SUGGESTED ORIGINAL SPENDS" else "MATCHING SPENDS",
                    style = MaterialTheme.typography.labelSmall,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.primary
                )

                if (candidates.isEmpty()) {
                    Surface(
                        shape = RoundedCornerShape(18.dp),
                        color = MaterialTheme.colorScheme.surfaceContainerLow,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text(
                            text = "No matching expenses found with remaining spend >= ${formatCurrency(refundTx.amount, currencySymbol)}.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.padding(16.dp)
                        )
                    }
                } else {
                    LazyColumn(
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(max = 280.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        itemsIndexed(candidates, key = { _, c -> c.expense.id }) { _, candidate ->
                            val exp = candidate.expense
                            val isSelected = exp.id == selectedExpenseId
                            val currentNet = exp.effectiveExpenseAmount()
                            val projectedNet = (currentNet - refundTx.amount).coerceAtLeast(0.0)

                            Surface(
                                onClick = {
                                    performHaptic()
                                    selectedExpenseId = exp.id
                                },
                                shape = RoundedCornerShape(18.dp),
                                color = if (isSelected) {
                                    MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.72f)
                                } else {
                                    MaterialTheme.colorScheme.surfaceContainerLow
                                },
                                border = if (isSelected) {
                                    BorderStroke(1.5.dp, MaterialTheme.colorScheme.primary)
                                } else {
                                    BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.4f))
                                },
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .testTag("refund_candidate_row_${exp.id}")
                            ) {
                                Column(
                                    modifier = Modifier.padding(horizontal = 14.dp, vertical = 12.dp),
                                    verticalArrangement = Arrangement.spacedBy(6.dp)
                                ) {
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.SpaceBetween
                                    ) {
                                        Column(modifier = Modifier.weight(1f)) {
                                            Text(
                                                text = exp.title,
                                                style = MaterialTheme.typography.titleSmall,
                                                fontWeight = FontWeight.SemiBold,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis
                                            )
                                            Text(
                                                text = "${exp.category} · ${dateFmt.format(Date(exp.transactionDateMillis))}",
                                                style = MaterialTheme.typography.bodySmall,
                                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis
                                            )
                                        }
                                        Column(horizontalAlignment = Alignment.End) {
                                            Text(
                                                text = formatCurrency(currentNet, currencySymbol),
                                                style = MaterialTheme.typography.labelSmall.copy(
                                                    fontFamily = ReceiptMonoFontFamily,
                                                    textDecoration = TextDecoration.LineThrough
                                                ),
                                                color = MaterialTheme.colorScheme.onSurfaceVariant
                                            )
                                            Text(
                                                text = "Net ${formatCurrency(projectedNet, currencySymbol)}",
                                                style = MaterialTheme.typography.titleSmall.copy(fontFamily = ReceiptMonoFontFamily),
                                                fontWeight = FontWeight.Bold,
                                                color = MaterialTheme.colorScheme.primary
                                            )
                                        }
                                    }
                                    if (candidate.matchReasons.isNotEmpty()) {
                                        FlowRow(
                                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                                            verticalArrangement = Arrangement.spacedBy(4.dp)
                                        ) {
                                            candidate.matchReasons.forEach { reason ->
                                                Surface(
                                                    shape = CircleShape,
                                                    color = MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.75f)
                                                ) {
                                                    Text(
                                                        text = reason,
                                                        style = MaterialTheme.typography.labelSmall,
                                                        color = MaterialTheme.colorScheme.onSecondaryContainer,
                                                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp)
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

                // Actions
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    OutlinedButton(
                        onClick = {
                            performHaptic()
                            onDismissAsNotRefund()
                        },
                        shape = CircleShape,
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .testTag("link_refund_not_a_refund_button")
                    ) {
                        Text("Not a Refund")
                    }
                    Button(
                        onClick = {
                            val chosen = selectedCandidate?.expense ?: return@Button
                            performHaptic()
                            onConfirmLink(chosen)
                        },
                        enabled = selectedCandidate != null,
                        shape = CircleShape,
                        modifier = Modifier
                            .weight(1f)
                            .minimumInteractiveComponentSize()
                            .testTag("confirm_link_refund_button")
                    ) {
                        Icon(
                            imageVector = Icons.Default.Link,
                            contentDescription = null,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("Link & Reduce Spend", fontWeight = FontWeight.SemiBold)
                    }
                }
            }
        }
    }
}
