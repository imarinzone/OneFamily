package com.example.ui.screens

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.example.data.local.LocalAccountSessionManager
import com.example.data.model.ExpenseCategories
import com.example.ui.components.CategoryBadgeGlyph
import com.example.ui.components.rememberCustomCategoryEmojis
import com.example.ui.theme.LocalAppDimens
import com.example.ui.theme.categoryAccentColor
import com.example.ui.theme.rememberAppHapticPerformer

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun TransactionCategorySelectionScreen(
    selectedCategory: String,
    initialType: String,
    spendCategories: List<String>,
    incomeCategories: List<String>,
    onSelectCategory: (category: String, resolvedType: String) -> Unit,
    onDismiss: () -> Unit
) {
    val context = LocalContext.current
    val dimens = LocalAppDimens.current
    val performHaptic = rememberAppHapticPerformer()
    val customEmojis = rememberCustomCategoryEmojis()

    var activeType by remember(initialType) {
        mutableStateOf(if (initialType.equals("INCOME", ignoreCase = true)) "INCOME" else "EXPENSE")
    }
    var searchQuery by remember { mutableStateOf("") }
    var showCustomCreator by remember { mutableStateOf(false) }
    var customName by remember { mutableStateOf("") }
    var customEmoji by remember { mutableStateOf("") }
    var customAttemptedSave by remember { mutableStateOf(false) }

    val baseCategories = if (activeType == "INCOME") incomeCategories else spendCategories
    val normalizedCategories = remember(baseCategories, selectedCategory, activeType) {
        val currentMatchesDivision =
            (activeType == "INCOME") == ExpenseCategories.isIncomeCategory(selectedCategory)
        val extra = if (currentMatchesDivision && selectedCategory.isNotBlank()) listOf(selectedCategory) else emptyList()
        (baseCategories + extra)
            .map { ExpenseCategories.normalizeCategory(it) }
            .filter { it.isNotBlank() }
            .distinctBy { it.lowercase() }
    }
    val filteredCategories = remember(normalizedCategories, searchQuery) {
        val q = searchQuery.trim()
        if (q.isBlank()) normalizedCategories
        else normalizedCategories.filter { it.contains(q, ignoreCase = true) }
    }
    val hasExactMatch = remember(normalizedCategories, searchQuery) {
        val q = searchQuery.trim()
        q.isNotBlank() && normalizedCategories.any { it.equals(q, ignoreCase = true) }
    }
    val divisionTag = if (activeType == "INCOME") {
        "receipt_category_division_income"
    } else {
        "receipt_category_division_spend"
    }
    val customError = if (customAttemptedSave || customName.isNotEmpty()) {
        validateCategoryName(customName)
    } else {
        null
    }

    val saveAndSelectCustom: (String, String) -> Unit = { rawName, emoji ->
        val trimmed = rawName.trim()
        val error = validateCategoryName(trimmed)
        if (error == null) {
            performHaptic()
            val normalized = ExpenseCategories.normalizeCategory(trimmed)
            if (emoji.isNotBlank()) {
                LocalAccountSessionManager.addCustomCategory(
                    context = context,
                    rawCategory = normalized,
                    emoji = emoji
                )
            }
            val resolvedType = when {
                ExpenseCategories.isSelfTransferCategory(normalized) -> "EXPENSE"
                ExpenseCategories.isIncomeCategory(normalized) -> "INCOME"
                else -> activeType
            }
            onSelectCategory(normalized, resolvedType)
        } else {
            customAttemptedSave = true
        }
    }

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(
            usePlatformDefaultWidth = false,
            decorFitsSystemWindows = false
        )
    ) {
        Surface(
            modifier = Modifier
                .fillMaxSize()
                .testTag("transaction_category_picker_screen"),
            color = MaterialTheme.colorScheme.surface
        ) {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .statusBarsPadding()
                    .navigationBarsPadding()
                    .imePadding()
            ) {
                // Top Bar
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 8.dp, vertical = 6.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    IconButton(
                        onClick = {
                            performHaptic()
                            onDismiss()
                        },
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .testTag("category_picker_back_button")
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                            contentDescription = "Back",
                            tint = MaterialTheme.colorScheme.onSurface
                        )
                    }
                    Text(
                        text = "Select Category",
                        style = MaterialTheme.typography.titleLarge,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.onSurface,
                        modifier = Modifier
                            .weight(1f)
                            .padding(horizontal = 4.dp),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    FilledTonalButton(
                        onClick = {
                            performHaptic()
                            showCustomCreator = !showCustomCreator
                            if (showCustomCreator && customName.isBlank() && searchQuery.isNotBlank() && !hasExactMatch) {
                                customName = searchQuery.trim().take(40)
                            }
                        },
                        shape = CircleShape,
                        contentPadding = PaddingValues(horizontal = 14.dp, vertical = 8.dp),
                        modifier = Modifier
                            .heightIn(min = 48.dp)
                            .padding(end = 4.dp)
                            .testTag("category_picker_custom_toggle_button")
                    ) {
                        Icon(
                            imageVector = if (showCustomCreator) Icons.Default.Close else Icons.Default.Add,
                            contentDescription = null,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(modifier = Modifier.width(4.dp))
                        Text(
                            text = if (showCustomCreator) "Close" else "Custom",
                            fontWeight = FontWeight.SemiBold
                        )
                    }
                }

                // Expense / Income Division Switcher
                SingleChoiceSegmentedButtonRow(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = dimens.horizontalPadding)
                        .padding(top = 4.dp, bottom = 12.dp)
                ) {
                    SegmentedButton(
                        selected = activeType == "EXPENSE",
                        onClick = {
                            performHaptic()
                            activeType = "EXPENSE"
                        },
                        shape = SegmentedButtonDefaults.itemShape(index = 0, count = 2),
                        modifier = Modifier
                            .heightIn(min = 48.dp)
                            .testTag("category_picker_type_expense")
                    ) {
                        Text("Expense", fontWeight = FontWeight.SemiBold)
                    }
                    SegmentedButton(
                        selected = activeType == "INCOME",
                        onClick = {
                            performHaptic()
                            activeType = "INCOME"
                        },
                        shape = SegmentedButtonDefaults.itemShape(index = 1, count = 2),
                        modifier = Modifier
                            .heightIn(min = 48.dp)
                            .testTag("category_picker_type_income")
                    ) {
                        Text("Income", fontWeight = FontWeight.SemiBold)
                    }
                }

                // Search Field
                OutlinedTextField(
                    value = searchQuery,
                    onValueChange = { searchQuery = it.take(40) },
                    placeholder = { Text("Search categories...") },
                    leadingIcon = {
                        Icon(
                            imageVector = Icons.Default.Search,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    },
                    trailingIcon = {
                        if (searchQuery.isNotEmpty()) {
                            IconButton(
                                onClick = { searchQuery = "" },
                                modifier = Modifier.minimumInteractiveComponentSize()
                            ) {
                                Icon(
                                    imageVector = Icons.Default.Close,
                                    contentDescription = "Clear search"
                                )
                            }
                        }
                    },
                    singleLine = true,
                    shape = RoundedCornerShape(16.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = dimens.horizontalPadding)
                        .padding(bottom = 10.dp)
                        .testTag("category_picker_search_input")
                )

                // Expandable Custom Category Creator
                AnimatedVisibility(
                    visible = showCustomCreator,
                    enter = expandVertically() + fadeIn(),
                    exit = shrinkVertically() + fadeOut()
                ) {
                    Card(
                        shape = RoundedCornerShape(20.dp),
                        colors = CardDefaults.cardColors(
                            containerColor = MaterialTheme.colorScheme.surfaceContainerHigh
                        ),
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = dimens.horizontalPadding)
                            .padding(bottom = 12.dp)
                    ) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(14.dp),
                            verticalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Text(
                                text = "New Custom Category",
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                verticalAlignment = Alignment.Top
                            ) {
                                OutlinedTextField(
                                    value = customEmoji,
                                    onValueChange = {
                                        customEmoji = LocalAccountSessionManager.extractFirstEmojiCluster(it)
                                    },
                                    label = { Text("Emoji") },
                                    placeholder = { Text("✨") },
                                    singleLine = true,
                                    textStyle = MaterialTheme.typography.titleMedium.copy(textAlign = TextAlign.Center),
                                    shape = RoundedCornerShape(14.dp),
                                    modifier = Modifier
                                        .width(80.dp)
                                        .testTag("category_picker_custom_emoji_input")
                                )
                                OutlinedTextField(
                                    value = customName,
                                    onValueChange = { customName = it.take(40) },
                                    label = { Text("Category name") },
                                    isError = customError != null,
                                    supportingText = customError?.let { err -> { Text(err) } },
                                    singleLine = true,
                                    shape = RoundedCornerShape(14.dp),
                                    modifier = Modifier
                                        .weight(1f)
                                        .testTag("category_picker_custom_name_input")
                                )
                            }
                            Button(
                                onClick = { saveAndSelectCustom(customName, customEmoji) },
                                enabled = customName.trim().isNotEmpty(),
                                shape = CircleShape,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .heightIn(min = 48.dp)
                                    .testTag("category_picker_custom_save_button")
                            ) {
                                Icon(
                                    imageVector = Icons.Default.Add,
                                    contentDescription = null,
                                    modifier = Modifier.size(18.dp)
                                )
                                Spacer(modifier = Modifier.width(6.dp))
                                Text("Add & Select", fontWeight = FontWeight.SemiBold)
                            }
                        }
                    }
                }

                // Quick add action when search query doesn't match an existing category
                if (searchQuery.trim().isNotBlank() && !hasExactMatch && !showCustomCreator) {
                    Surface(
                        onClick = {
                            saveAndSelectCustom(searchQuery, customEmoji)
                        },
                        shape = RoundedCornerShape(16.dp),
                        color = MaterialTheme.colorScheme.primaryContainer,
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = dimens.horizontalPadding)
                            .padding(bottom = 10.dp)
                            .heightIn(min = 48.dp)
                            .testTag("category_picker_quick_add_search_button")
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 14.dp, vertical = 12.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Default.Add,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.onPrimaryContainer
                            )
                            Text(
                                text = "Add \"${searchQuery.trim()}\" as custom category",
                                style = MaterialTheme.typography.labelLarge,
                                fontWeight = FontWeight.SemiBold,
                                color = MaterialTheme.colorScheme.onPrimaryContainer,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                }

                // Category Grid
                LazyVerticalGrid(
                    columns = GridCells.Adaptive(minSize = 104.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .weight(1f)
                        .testTag(divisionTag),
                    contentPadding = PaddingValues(
                        start = dimens.horizontalPadding,
                        end = dimens.horizontalPadding,
                        top = 4.dp,
                        bottom = 28.dp
                    ),
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    items(filteredCategories, key = { it.lowercase() }) { cat ->
                        val isSelected = selectedCategory.equals(cat, ignoreCase = true)
                        val accent = categoryAccentColor(cat)
                        val emoji = customEmojis[cat.trim().lowercase()]
                        val catChipTag = cat.lowercase().replace(Regex("[^a-z0-9]+"), "_").trim('_')

                        Surface(
                            shape = RoundedCornerShape(20.dp),
                            color = if (isSelected) {
                                accent.copy(alpha = 0.14f)
                            } else {
                                MaterialTheme.colorScheme.surfaceContainerLow
                            },
                            border = BorderStroke(
                                width = if (isSelected) 2.dp else 1.dp,
                                color = if (isSelected) {
                                    accent
                                } else {
                                    MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.45f)
                                }
                            ),
                            modifier = Modifier
                                .fillMaxWidth()
                                .heightIn(min = 98.dp)
                                .clip(RoundedCornerShape(20.dp))
                                .clickable {
                                    performHaptic()
                                    val resolvedType = when {
                                        ExpenseCategories.isSelfTransferCategory(cat) -> "EXPENSE"
                                        ExpenseCategories.isIncomeCategory(cat) -> "INCOME"
                                        else -> activeType
                                    }
                                    onSelectCategory(cat, resolvedType)
                                }
                                .testTag("category_picker_option_$catChipTag")
                        ) {
                            Box(modifier = Modifier.fillMaxSize()) {
                                if (isSelected) {
                                    Icon(
                                        imageVector = Icons.Default.CheckCircle,
                                        contentDescription = "Selected",
                                        tint = accent,
                                        modifier = Modifier
                                            .align(Alignment.TopEnd)
                                            .padding(8.dp)
                                            .size(18.dp)
                                    )
                                }
                                Column(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .align(Alignment.Center)
                                        .padding(horizontal = 8.dp, vertical = 14.dp),
                                    horizontalAlignment = Alignment.CenterHorizontally,
                                    verticalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    Box(
                                        modifier = Modifier
                                            .size(46.dp)
                                            .clip(CircleShape)
                                            .background(if (isSelected) accent else accent.copy(alpha = 0.14f)),
                                        contentAlignment = Alignment.Center
                                    ) {
                                        CategoryBadgeGlyph(
                                            category = cat,
                                            tint = if (isSelected) Color.White else accent,
                                            iconSize = 24.dp,
                                            customEmoji = emoji,
                                            contentDescription = null
                                        )
                                    }
                                    Text(
                                        text = cat,
                                        style = MaterialTheme.typography.labelMedium,
                                        fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium,
                                        color = if (isSelected) accent else MaterialTheme.colorScheme.onSurface,
                                        textAlign = TextAlign.Center,
                                        maxLines = 2,
                                        overflow = TextOverflow.Ellipsis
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
