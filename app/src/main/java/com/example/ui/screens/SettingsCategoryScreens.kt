package com.example.ui.screens

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateContentSize
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectDragGesturesAfterLongPress
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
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
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.automirrored.filled.Logout
import androidx.compose.material.icons.automirrored.filled.ReceiptLong
import androidx.compose.material.icons.filled.AccountBalance
import androidx.compose.material.icons.filled.AccountBalanceWallet
import androidx.compose.material.icons.filled.Apps
import androidx.compose.material.icons.filled.Bolt
import androidx.compose.material.icons.filled.BugReport
import androidx.compose.material.icons.filled.CalendarMonth
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.CreditCard
import androidx.compose.material.icons.filled.CurrencyExchange
import androidx.compose.material.icons.filled.DeleteForever
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.DragIndicator
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Fingerprint
import androidx.compose.material.icons.filled.GridOn
import androidx.compose.material.icons.filled.Groups
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material.icons.filled.KeyboardArrowUp
import androidx.compose.material.icons.filled.NotificationsActive
import androidx.compose.material.icons.filled.Palette
import androidx.compose.material.icons.filled.PersonAdd
import androidx.compose.material.icons.filled.PhoneAndroid
import androidx.compose.material.icons.filled.QrCode2
import androidx.compose.material.icons.filled.QrCodeScanner
import androidx.compose.material.icons.filled.Rule
import androidx.compose.material.icons.filled.Schedule
import androidx.compose.material.icons.filled.Shield
import androidx.compose.material.icons.filled.Storage
import androidx.compose.material.icons.filled.SwapVert
import androidx.compose.material.icons.filled.Sync
import androidx.compose.material.icons.filled.SystemUpdate
import androidx.compose.material.icons.filled.Verified
import androidx.compose.material.icons.filled.Window
import androidx.compose.material.icons.outlined.AccountCircle
import androidx.compose.material.icons.outlined.DarkMode
import androidx.compose.material.icons.outlined.Download
import androidx.compose.material.icons.outlined.Groups
import androidx.compose.material.icons.outlined.Notifications
import androidx.compose.material.icons.outlined.Palette
import androidx.compose.material.icons.outlined.Person
import androidx.compose.material.icons.outlined.PersonRemove
import androidx.compose.material.icons.outlined.Tune
import androidx.compose.material.icons.outlined.Vibration
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.ClipboardManager
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.zIndex
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.data.local.LocalAccountSessionManager
import com.example.data.model.AccountSectionType
import com.example.data.model.CrashlyticsSettings
import com.example.data.model.CreditCardRuleProgress
import com.example.data.model.CreditCardSpendRule
import com.example.data.model.ExpertFeatureFlagsSettings
import com.example.data.model.FamilyCurrencyOption
import com.example.data.model.FcmPushSettings
import com.example.data.model.Household
import com.example.data.model.NotificationSubCategory
import com.example.data.model.WallpaperColorAccent
import com.example.data.model.WallpaperDensity
import com.example.data.model.WallpaperPatternStyle
import com.example.data.model.WallpaperSettings
import com.example.data.rules.RefundLinkSuggestion
import com.example.data.update.AppUpdateUiState
import com.example.data.update.GithubReleaseInfo
import com.example.ui.components.AddEditCreditCardRuleDialog
import com.example.ui.components.AppTimePickerDialog
import com.example.ui.components.CreditCardAdvancedRulesCard
import com.example.ui.components.ExpressiveCutoutAppearanceHeroCard
import com.example.ui.components.FamilyInviteQrDialog
import com.example.ui.components.FamilyQrScannerDialog
import com.example.ui.components.FinanceWallpaperPreviewBanner
import com.example.ui.components.M3CheckmarkSwitch
import com.example.ui.components.MasterFeatureToggleBanner
import com.example.ui.components.PrimaryColorSelectorBar
import com.example.ui.components.ReceiptDashedDividerLine
import com.example.ui.components.ReceiptTicketCard
import com.example.ui.components.SmsSyncPeriodExpressiveSlider
import com.example.ui.components.SquircleIconBadge
import com.example.ui.components.ThemeModeSelectorBar
import com.example.ui.components.formatCurrency
import com.example.ui.theme.AppPrimaryColorOption
import com.example.ui.theme.AppThemeMode
import com.example.ui.theme.HouseholdBadgeIndigo
import com.example.ui.theme.LocalAppDimens
import com.example.ui.theme.ReceiptMonoFontFamily
import com.example.ui.theme.groupedCardShape
import com.example.ui.theme.rememberAppHapticPerformer
import com.example.ui.viewmodel.AccountSpendSummary
import com.example.ui.viewmodel.CreditCardRulePeriodUtils
import com.example.ui.viewmodel.OneFamilyDashboardUiState
import com.example.ui.viewmodel.SmsSyncPeriodOption
import kotlin.math.roundToInt

enum class SettingsCategory(
    val title: String,
    val icon: ImageVector
) {
    ACCOUNT("Account & Security", Icons.Outlined.AccountCircle),
    APPEARANCE("Appearance & Layout", Icons.Outlined.Palette),
    FAMILY("Family Household", Icons.Outlined.Groups),
    NOTIFICATIONS("Notifications", Icons.Outlined.Notifications),
    SMS_SYNC("SMS Sync", Icons.Default.Sync),
    LEARNED_RULES("Learned Rules", Icons.Default.Rule),
    CURRENCY_DATA("Currency & Export", Icons.Default.CurrencyExchange),
    ADVANCED("Advanced", Icons.Outlined.Tune),
    APP_UPDATES("App Updates", Icons.Default.SystemUpdate)
}

@Composable
internal fun SettingsCategoryListPage(
    displayName: String,
    currentUserEmail: String,
    isDarkActive: Boolean,
    householdFeatureEnabled: Boolean,
    activeHouseholdName: String?,
    joinedHouseholdName: String? = activeHouseholdName,
    defaultTransactionsToFamily: Boolean = true,
    smsSyncPeriodOption: SmsSyncPeriodOption,
    smsSyncCustomRange: Pair<Long, Long>?,
    currency: String,
    expertModeEnabled: Boolean,
    learnedRulesCount: Int = 0,
    selfTransfersAutoExcluded: Boolean = true,
    refundSuggestions: List<RefundLinkSuggestion> = emptyList(),
    onReviewRefundSuggestion: (RefundLinkSuggestion) -> Unit = {},
    onDismissRefundSuggestion: (String) -> Unit = {},
    appUpdateState: AppUpdateUiState = AppUpdateUiState(),
    onDownloadLatestUpdateClick: (GithubReleaseInfo) -> Unit = {},
    onSelectCategory: (SettingsCategory) -> Unit
) {
    val dimens = LocalAppDimens.current
    val performHaptic = rememberAppHapticPerformer()
    val categories = SettingsCategory.entries
    val appLockEnabled by LocalAccountSessionManager.appLockEnabled.collectAsStateWithLifecycle()
    val showBillRemindersSection by LocalAccountSessionManager.showBillRemindersSection.collectAsStateWithLifecycle()

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .testTag("settings_category_list"),
        contentPadding = PaddingValues(top = 10.dp, bottom = 36.dp),
        verticalArrangement = Arrangement.spacedBy(0.dp)
    ) {
        item {
            Text(
                text = "Settings",
                style = MaterialTheme.typography.headlineLarge,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.onSurface,
                modifier = Modifier
                    .padding(horizontal = dimens.horizontalPadding)
                    .padding(top = 6.dp, bottom = 18.dp)
                    .testTag("settings_hub_title")
            )
        }

        if (appUpdateState.hasUpdateAvailable) {
            item {
                SettingsHubUpdateBannerCard(
                    updateState = appUpdateState,
                    onOpenUpdatesSettings = { onSelectCategory(SettingsCategory.APP_UPDATES) },
                    onDownloadLatestClick = onDownloadLatestUpdateClick
                )
            }
        }

        if (refundSuggestions.isNotEmpty()) {
            item(key = "settings_hub_refund_suggestion_banner") {
                RefundSuggestionHomeBanner(
                    suggestions = refundSuggestions,
                    currencySymbol = currency,
                    onReviewAndLink = onReviewRefundSuggestion,
                    onDismissSuggestion = onDismissRefundSuggestion,
                    modifier = Modifier
                        .padding(horizontal = dimens.horizontalPadding)
                        .padding(bottom = 12.dp)
                )
            }
        }

        itemsIndexed(categories, key = { _, category -> category.name }) { index, category ->
            val subtitle = when (category) {
                SettingsCategory.ACCOUNT -> buildString {
                    if (currentUserEmail.isNotBlank()) {
                        append("$displayName · $currentUserEmail")
                    } else {
                        append("Profile, App Lock, sign out & delete")
                    }
                    if (appLockEnabled) {
                        append(" · App Lock on")
                    }
                }
                SettingsCategory.APPEARANCE -> buildString {
                    append(if (isDarkActive) "Dark theme" else "Light theme")
                    append(", wallpaper, billers & account order")
                    if (!showBillRemindersSection) {
                        append(" · Billers hidden")
                    }
                }
                SettingsCategory.FAMILY -> {
                    val displayHouseholdName = activeHouseholdName?.takeIf { it.isNotBlank() }
                        ?: joinedHouseholdName?.takeIf { it.isNotBlank() }
                    if (!displayHouseholdName.isNullOrBlank()) {
                        if (defaultTransactionsToFamily) {
                            "$displayHouseholdName · New transactions default to Family"
                        } else {
                            "$displayHouseholdName · New transactions default to Personal"
                        }
                    } else {
                        "Shared family ledger, invites, and defaults"
                    }
                }
                SettingsCategory.NOTIFICATIONS -> "Alerts, summary timings, and limit threshold"
                SettingsCategory.SMS_SYNC -> "${smsSyncPeriodOption.formatRangeSummary(smsSyncCustomRange)} · Bank & UPI receipts"
                SettingsCategory.LEARNED_RULES -> buildString {
                    if (refundSuggestions.isNotEmpty()) {
                        append("${refundSuggestions.size} refund/duplicate ${if (refundSuggestions.size == 1) "alert" else "alerts"} to review")
                    } else if (learnedRulesCount > 0) {
                        append("$learnedRulesCount merchant ${if (learnedRulesCount == 1) "rule" else "rules"}")
                        if (selfTransfersAutoExcluded) append(" · Self-transfers auto-excluded")
                    } else if (selfTransfersAutoExcluded) {
                        append("Auto-categorize, self-transfers & refund matching")
                    } else {
                        append("Auto-categorize, auto-exclude & refund rules")
                    }
                }
                SettingsCategory.CURRENCY_DATA -> "Preferred currency ($currency), full data & raw SMS export"
                SettingsCategory.ADVANCED -> if (expertModeEnabled) {
                    "Card targets, self-hosted backend & diagnostics on"
                } else {
                    "Card spend targets, self-hosted backend & diagnostics"
                }
                SettingsCategory.APP_UPDATES -> {
                    val release = appUpdateState.latestRelease
                    when {
                        release != null && release.isNewerAvailable ->
                            "New ${release.tagName} available · Installed v${appUpdateState.currentVersionName}"
                        release != null ->
                            "v${appUpdateState.currentVersionName} · Up to date (${release.repoSlug})"
                        appUpdateState.repoSlug.isNotBlank() ->
                            "v${appUpdateState.currentVersionName} · GitHub: ${appUpdateState.repoSlug}"
                        else ->
                            "v${appUpdateState.currentVersionName} · Check GitHub Releases"
                    }
                }
            }

            Card(
                onClick = {
                    performHaptic()
                    onSelectCategory(category)
                },
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = dimens.horizontalPadding, vertical = 1.5.dp)
                    .testTag("settings_category_row_${category.name.lowercase()}"),
                shape = groupedCardShape(index = index, count = categories.size),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLow),
                elevation = CardDefaults.cardElevation(defaultElevation = 0.dp)
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = 76.dp)
                        .padding(horizontal = 16.dp, vertical = 15.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(16.dp)
                ) {
                    Surface(
                        shape = CircleShape,
                        color = MaterialTheme.colorScheme.primaryContainer,
                        contentColor = MaterialTheme.colorScheme.onPrimaryContainer,
                        modifier = Modifier.size(46.dp)
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Icon(
                                imageVector = category.icon,
                                contentDescription = category.title,
                                modifier = Modifier.size(22.dp)
                            )
                        }
                    }

                    Column(
                        modifier = Modifier.weight(1f),
                        verticalArrangement = Arrangement.spacedBy(2.dp)
                    ) {
                        Text(
                            text = category.title,
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.SemiBold,
                            color = MaterialTheme.colorScheme.onSurface,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Text(
                            text = subtitle,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }

                    if (category == SettingsCategory.APP_UPDATES && appUpdateState.hasUpdateAvailable) {
                        Surface(
                            shape = RoundedCornerShape(50),
                            color = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.testTag("settings_app_updates_new_badge")
                        ) {
                            Text(
                                text = "NEW",
                                style = MaterialTheme.typography.labelSmall,
                                fontWeight = FontWeight.ExtraBold,
                                color = MaterialTheme.colorScheme.onPrimary,
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                            )
                        }
                    }

                    if (category == SettingsCategory.LEARNED_RULES && refundSuggestions.isNotEmpty()) {
                        Surface(
                            shape = RoundedCornerShape(50),
                            color = MaterialTheme.colorScheme.tertiary,
                            modifier = Modifier.testTag("settings_learned_rules_refund_badge")
                        ) {
                            Text(
                                text = "${refundSuggestions.size}",
                                style = MaterialTheme.typography.labelSmall,
                                fontWeight = FontWeight.ExtraBold,
                                color = MaterialTheme.colorScheme.onTertiary,
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                            )
                        }
                    }

                    Icon(
                        imageVector = Icons.AutoMirrored.Filled.KeyboardArrowRight,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.55f),
                        modifier = Modifier.size(20.dp)
                    )
                }
            }
        }
    }
}

@Composable
internal fun SettingsCategoryDetailHeader(
    title: String,
    onBackClick: () -> Unit
) {
    val performHaptic = rememberAppHapticPerformer()
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 8.dp, vertical = 6.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        IconButton(
            onClick = {
                performHaptic()
                onBackClick()
            },
            modifier = Modifier
                .size(48.dp)
                .testTag("settings_category_back_button")
        ) {
            Icon(
                imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                contentDescription = "Back to Settings",
                tint = MaterialTheme.colorScheme.onSurface
            )
        }
        Spacer(modifier = Modifier.width(4.dp))
        Text(
            text = title,
            style = MaterialTheme.typography.headlineSmall,
            fontWeight = FontWeight.Bold,
            color = MaterialTheme.colorScheme.onSurface,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.testTag("settings_category_page_title")
        )
    }
}

@Composable
internal fun AccountSettingsPage(
    displayName: String,
    currentUserEmail: String,
    onUpdateUserName: (String) -> Unit,
    onSignOutClick: () -> Unit,
    isDeletingAccount: Boolean,
    onRequestDeleteAccount: () -> Unit,
    onBackClick: () -> Unit
) {
    val dimens = LocalAppDimens.current
    val context = LocalContext.current
    val performHaptic = rememberAppHapticPerformer()
    val appLockEnabled by LocalAccountSessionManager.appLockEnabled.collectAsStateWithLifecycle()
    val isDeviceSecure = remember(context) { com.example.ui.auth.AppLockHelper.isDeviceSecure(context) }
    var appLockUnavailableHint by remember { mutableStateOf<String?>(null) }
    var editableUserName by remember(displayName) { mutableStateOf(displayName) }

    Column(modifier = Modifier.fillMaxSize()) {
        SettingsCategoryDetailHeader(title = SettingsCategory.ACCOUNT.title, onBackClick = onBackClick)
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .testTag("household_tab_list"),
            contentPadding = PaddingValues(top = 6.dp, bottom = 36.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            // Profile & User Info
            item {
                Card(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = dimens.horizontalPadding)
                        .testTag("account_sharing_card"),
                    shape = RoundedCornerShape(24.dp),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLow),
                    elevation = CardDefaults.cardElevation(defaultElevation = 0.dp)
                ) {
                    Column(
                        modifier = Modifier.padding(dimens.cardPadding),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            SquircleIconBadge(
                                icon = Icons.Outlined.Person,
                                tint = MaterialTheme.colorScheme.primary,
                                containerColor = MaterialTheme.colorScheme.primaryContainer,
                                contentDescription = "Profile"
                            )
                            Spacer(modifier = Modifier.width(12.dp))
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = "Profile & User Info",
                                    style = MaterialTheme.typography.titleMedium,
                                    fontWeight = FontWeight.Bold
                                )
                                Text(
                                    text = if (currentUserEmail.isNotBlank()) "$displayName • $currentUserEmail" else displayName,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }

                        val userNameError = validateDisplayName(editableUserName)
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            OutlinedTextField(
                                value = editableUserName,
                                onValueChange = { editableUserName = it.take(60) },
                                leadingIcon = {
                                    Icon(
                                        imageVector = Icons.Default.Edit,
                                        contentDescription = null,
                                        modifier = Modifier.size(18.dp)
                                    )
                                },
                                isError = userNameError != null,
                                supportingText = userNameError?.let { err -> { Text(err) } },
                                singleLine = true,
                                shape = RoundedCornerShape(16.dp),
                                modifier = Modifier
                                    .weight(1f)
                                    .testTag("edit_user_name_input")
                            )
                            Button(
                                onClick = {
                                    if (validateDisplayName(editableUserName) == null) {
                                        performHaptic()
                                        onUpdateUserName(editableUserName.trim())
                                    }
                                },
                                enabled = userNameError == null && editableUserName.trim() != displayName,
                                shape = CircleShape,
                                contentPadding = PaddingValues(0.dp),
                                modifier = Modifier
                                    .size(48.dp)
                                    .testTag("save_user_name_button")
                            ) {
                                Icon(
                                    imageVector = Icons.Default.Check,
                                    contentDescription = "Save Name",
                                    modifier = Modifier.size(20.dp)
                                )
                            }
                        }
                    }
                }
            }

            // App Lock (Fingerprint / Device PIN) Card
            item {
                Card(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = dimens.horizontalPadding)
                        .testTag("app_lock_settings_card"),
                    shape = RoundedCornerShape(24.dp),
                    colors = CardDefaults.cardColors(
                        containerColor = if (appLockEnabled) {
                            MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.55f)
                        } else {
                            MaterialTheme.colorScheme.surfaceContainerLow
                        }
                    ),
                    elevation = CardDefaults.cardElevation(defaultElevation = 0.dp)
                ) {
                    Column(
                        modifier = Modifier.padding(dimens.cardPadding),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            SquircleIconBadge(
                                icon = Icons.Default.Fingerprint,
                                tint = MaterialTheme.colorScheme.primary,
                                containerColor = MaterialTheme.colorScheme.primaryContainer,
                                contentDescription = "App Lock"
                            )
                            Column(
                                modifier = Modifier.weight(1f),
                                verticalArrangement = Arrangement.spacedBy(2.dp)
                            ) {
                                Text(
                                    text = "App Lock (Fingerprint / PIN)",
                                    style = MaterialTheme.typography.titleMedium,
                                    fontWeight = FontWeight.Bold
                                )
                                Text(
                                    text = when {
                                        appLockEnabled -> "Protected with device fingerprint or PIN when opening"
                                        isDeviceSecure -> "Require device fingerprint or PIN on app launch"
                                        else -> "Set a screen lock (PIN, pattern, or fingerprint) in Android Settings first"
                                    },
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                            M3CheckmarkSwitch(
                                checked = appLockEnabled,
                                onCheckedChange = { enable ->
                                    performHaptic()
                                    if (enable && !com.example.ui.auth.AppLockHelper.isDeviceSecure(context)) {
                                        appLockUnavailableHint = "Please set up a Fingerprint, Pattern, or PIN screen lock in Android Settings first."
                                    } else {
                                        appLockUnavailableHint = null
                                        LocalAccountSessionManager.setAppLockEnabled(context, enable)
                                    }
                                },
                                modifier = Modifier.testTag("app_lock_switch")
                            )
                        }
                        if (!appLockUnavailableHint.isNullOrBlank()) {
                            Text(
                                text = appLockUnavailableHint.orEmpty(),
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.error,
                                modifier = Modifier.testTag("app_lock_unavailable_hint")
                            )
                        }
                    }
                }
            }

            // Logout Card
            item {
                Card(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = dimens.horizontalPadding),
                    shape = RoundedCornerShape(24.dp),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLow),
                    elevation = CardDefaults.cardElevation(defaultElevation = 0.dp)
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(dimens.cardPadding),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier.weight(1f)
                        ) {
                            SquircleIconBadge(
                                icon = Icons.AutoMirrored.Filled.Logout,
                                tint = MaterialTheme.colorScheme.error,
                                containerColor = MaterialTheme.colorScheme.errorContainer
                            )
                            Spacer(modifier = Modifier.width(12.dp))
                            Column {
                                Text(
                                    text = "Logout",
                                    style = MaterialTheme.typography.titleMedium,
                                    fontWeight = FontWeight.Bold
                                )
                                Text(
                                    text = "Sign out of this account on device",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }

                        Button(
                            onClick = {
                                performHaptic()
                                onSignOutClick()
                            },
                            colors = ButtonDefaults.buttonColors(
                                containerColor = MaterialTheme.colorScheme.secondaryContainer,
                                contentColor = MaterialTheme.colorScheme.onSecondaryContainer
                            ),
                            shape = RoundedCornerShape(50),
                            modifier = Modifier.testTag("sign_out_button")
                        ) {
                            Icon(
                                imageVector = Icons.AutoMirrored.Filled.Logout,
                                contentDescription = "Sign Out",
                                modifier = Modifier.size(16.dp)
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Text("Logout")
                        }
                    }
                }
            }

            // Delete Account & All Data Card
            item {
                Card(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = dimens.horizontalPadding)
                        .border(
                            width = 1.dp,
                            color = MaterialTheme.colorScheme.error.copy(alpha = 0.32f),
                            shape = RoundedCornerShape(24.dp)
                        ),
                    shape = RoundedCornerShape(24.dp),
                    colors = CardDefaults.cardColors(
                        containerColor = MaterialTheme.colorScheme.errorContainer.copy(alpha = 0.24f)
                    ),
                    elevation = CardDefaults.cardElevation(defaultElevation = 0.dp)
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(dimens.cardPadding),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier.weight(1f)
                        ) {
                            SquircleIconBadge(
                                icon = Icons.Default.DeleteForever,
                                tint = MaterialTheme.colorScheme.error,
                                containerColor = MaterialTheme.colorScheme.errorContainer
                            )
                            Spacer(modifier = Modifier.width(12.dp))
                            Column(modifier = Modifier.padding(end = 8.dp)) {
                                Text(
                                    text = "Delete Account & Data",
                                    style = MaterialTheme.typography.titleMedium,
                                    fontWeight = FontWeight.Bold,
                                    color = MaterialTheme.colorScheme.error
                                )
                                Text(
                                    text = "Permanently erase all Firebase & local data and remove account",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }

                        Button(
                            onClick = {
                                performHaptic()
                                onRequestDeleteAccount()
                            },
                            enabled = !isDeletingAccount,
                            colors = ButtonDefaults.buttonColors(
                                containerColor = MaterialTheme.colorScheme.error,
                                contentColor = MaterialTheme.colorScheme.onError
                            ),
                            shape = RoundedCornerShape(50),
                            modifier = Modifier.testTag("delete_account_and_data_button")
                        ) {
                            if (isDeletingAccount) {
                                CircularProgressIndicator(
                                    modifier = Modifier.size(16.dp),
                                    strokeWidth = 2.dp,
                                    color = MaterialTheme.colorScheme.onError
                                )
                                Spacer(modifier = Modifier.width(6.dp))
                                Text("Deleting...")
                            } else {
                                Icon(
                                    imageVector = Icons.Default.DeleteForever,
                                    contentDescription = "Delete Account and All Data",
                                    modifier = Modifier.size(16.dp)
                                )
                                Spacer(modifier = Modifier.width(6.dp))
                                Text("Delete")
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
internal fun AppearanceSettingsPage(
    isDarkActive: Boolean,
    currentThemeMode: AppThemeMode,
    currentPrimaryOption: AppPrimaryColorOption,
    customPrimaryColorArgb: Long,
    amoledDarkEnabled: Boolean,
    hapticFeedbackEnabled: Boolean,
    wallpaperSettings: WallpaperSettings,
    onBackClick: () -> Unit
) {
    val dimens = LocalAppDimens.current
    val context = LocalContext.current
    val performHaptic = rememberAppHapticPerformer()

    Column(modifier = Modifier.fillMaxSize()) {
        SettingsCategoryDetailHeader(title = SettingsCategory.APPEARANCE.title, onBackClick = onBackClick)
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .testTag("household_tab_list"),
            contentPadding = PaddingValues(top = 6.dp, bottom = 36.dp),
            verticalArrangement = Arrangement.spacedBy(0.dp)
        ) {
            item {
                ExpressiveCutoutAppearanceHeroCard(
                    isDarkActive = isDarkActive,
                    amoledEnabled = amoledDarkEnabled,
                    onToggleQuickTheme = {
                        val next = if (isDarkActive) AppThemeMode.LIGHT else AppThemeMode.DARK
                        LocalAccountSessionManager.setThemeMode(context, next)
                    },
                    modifier = Modifier
                        .padding(horizontal = dimens.horizontalPadding)
                        .padding(bottom = 12.dp)
                )
            }

            // Visual Style Card 1 of 3: App Theme, Primary Palette & Finance Wallpaper
            item {
                Card(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = dimens.horizontalPadding, vertical = 1.5.dp)
                        .testTag("theme_and_wallpaper_card"),
                    shape = groupedCardShape(index = 0, count = 3),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLow),
                    elevation = CardDefaults.cardElevation(defaultElevation = 0.dp)
                ) {
                    Column(
                        modifier = Modifier.padding(dimens.cardPadding),
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(12.dp),
                                modifier = Modifier.weight(1f)
                            ) {
                                SquircleIconBadge(
                                    icon = Icons.Outlined.Palette,
                                    tint = MaterialTheme.colorScheme.primary,
                                    containerColor = MaterialTheme.colorScheme.primaryContainer
                                )
                                Column {
                                    Text(
                                        text = "App Theme & Wallpaper",
                                        style = MaterialTheme.typography.titleMedium,
                                        fontWeight = FontWeight.Bold
                                    )
                                    Text(
                                        text = "Light, dark, and accent style",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                            }
                            M3CheckmarkSwitch(
                                checked = wallpaperSettings.enabled,
                                onCheckedChange = { enabled ->
                                    LocalAccountSessionManager.updateWallpaperSettings(
                                        context = context,
                                        newSettings = wallpaperSettings.copy(enabled = enabled)
                                    )
                                },
                                modifier = Modifier.testTag("wallpaper_enable_switch")
                            )
                        }

                        ThemeModeSelectorBar(
                            currentMode = currentThemeMode,
                            onSelectMode = {
                                performHaptic()
                                LocalAccountSessionManager.setThemeMode(context, it)
                            }
                        )

                        PrimaryColorSelectorBar(
                            selectedOption = currentPrimaryOption,
                            customPrimaryColorArgb = customPrimaryColorArgb,
                            onSelectOption = {
                                performHaptic()
                                LocalAccountSessionManager.setPrimaryColorOption(context, it)
                            },
                            onSelectCustomColorArgb = {
                                performHaptic()
                                LocalAccountSessionManager.setCustomPrimaryColor(context, it)
                            }
                        )

                        ReceiptDashedDividerLine()

                        FinanceWallpaperPreviewBanner(settings = wallpaperSettings)

                        AnimatedVisibility(visible = wallpaperSettings.enabled) {
                            Column(
                                modifier = Modifier.fillMaxWidth(),
                                verticalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceEvenly,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    WallpaperPatternStyle.entries.forEach { style ->
                                        val symbol = when (style) {
                                            WallpaperPatternStyle.WHATSAPP_DOODLES -> "💳 🧾"
                                            WallpaperPatternStyle.FINANCE_ICONS_AND_EMOJIS -> "💰 📊"
                                            WallpaperPatternStyle.MINIMAL_GEOMETRIC -> "❖ ◇"
                                        }
                                        FilterChip(
                                            selected = wallpaperSettings.style == style,
                                            onClick = {
                                                performHaptic()
                                                LocalAccountSessionManager.updateWallpaperSettings(
                                                    context = context,
                                                    newSettings = wallpaperSettings.copy(style = style)
                                                )
                                            },
                                            label = {
                                                Text(
                                                    text = symbol,
                                                    style = MaterialTheme.typography.titleSmall,
                                                    fontWeight = FontWeight.Bold
                                                )
                                            },
                                            modifier = Modifier.testTag("wallpaper_style_chip_${style.name.lowercase()}")
                                        )
                                    }
                                }

                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(vertical = 2.dp),
                                    horizontalArrangement = Arrangement.SpaceEvenly,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    WallpaperColorAccent.entries.forEach { accent ->
                                        val isSelected = wallpaperSettings.colorAccent == accent
                                        val swatchColor = when (accent) {
                                            WallpaperColorAccent.THEME_ADAPTIVE -> MaterialTheme.colorScheme.primary
                                            WallpaperColorAccent.EMERALD_MINT -> Color(0xFF10B981)
                                            WallpaperColorAccent.ROYAL_GOLD -> Color(0xFFF59E0B)
                                            WallpaperColorAccent.OCEAN_SLATE -> Color(0xFF0EA5E9)
                                            WallpaperColorAccent.WARM_CORAL -> Color(0xFFFF5A5F)
                                        }
                                        Box(
                                            modifier = Modifier
                                                .size(44.dp)
                                                .clip(CircleShape)
                                                .background(swatchColor.copy(alpha = if (isSelected) 1f else 0.72f))
                                                .border(
                                                    width = if (isSelected) 3.dp else 1.dp,
                                                    color = if (isSelected) MaterialTheme.colorScheme.onSurface else MaterialTheme.colorScheme.outline.copy(alpha = 0.35f),
                                                    shape = CircleShape
                                                )
                                                .clickable {
                                                    performHaptic()
                                                    LocalAccountSessionManager.updateWallpaperSettings(
                                                        context = context,
                                                        newSettings = wallpaperSettings.copy(colorAccent = accent)
                                                    )
                                                }
                                                .testTag("wallpaper_accent_chip_${accent.name.lowercase()}"),
                                            contentAlignment = Alignment.Center
                                        ) {
                                            if (isSelected) {
                                                Icon(
                                                    imageVector = Icons.Default.Check,
                                                    contentDescription = accent.label,
                                                    tint = Color.White,
                                                    modifier = Modifier.size(18.dp)
                                                )
                                            }
                                        }
                                    }
                                }

                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceEvenly,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    WallpaperDensity.entries.forEach { density ->
                                        val densityIcon = when (density) {
                                            WallpaperDensity.COMPACT -> Icons.Default.Apps
                                            WallpaperDensity.BALANCED -> Icons.Default.GridOn
                                            WallpaperDensity.AIRY -> Icons.Default.Window
                                        }
                                        FilterChip(
                                            selected = wallpaperSettings.density == density,
                                            onClick = {
                                                performHaptic()
                                                LocalAccountSessionManager.updateWallpaperSettings(
                                                    context = context,
                                                    newSettings = wallpaperSettings.copy(density = density)
                                                )
                                            },
                                            label = {
                                                Icon(
                                                    imageVector = densityIcon,
                                                    contentDescription = density.label,
                                                    modifier = Modifier.size(18.dp)
                                                )
                                            },
                                            modifier = Modifier.testTag("wallpaper_density_chip_${density.name.lowercase()}")
                                        )
                                    }
                                }

                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    Icon(
                                        imageVector = Icons.Default.Palette,
                                        contentDescription = null,
                                        tint = MaterialTheme.colorScheme.primary,
                                        modifier = Modifier.size(18.dp)
                                    )
                                    Slider(
                                        value = wallpaperSettings.opacityPercent.toFloat(),
                                        onValueChange = { newVal ->
                                            LocalAccountSessionManager.updateWallpaperSettings(
                                                context = context,
                                                newSettings = wallpaperSettings.copy(opacityPercent = newVal.roundToInt().coerceIn(4, 28))
                                            )
                                        },
                                        valueRange = 4f..28f,
                                        modifier = Modifier
                                            .weight(1f)
                                            .testTag("wallpaper_opacity_slider")
                                    )
                                    Text(
                                        text = "${wallpaperSettings.opacityPercent}%",
                                        style = MaterialTheme.typography.labelMedium.copy(fontFamily = ReceiptMonoFontFamily),
                                        fontWeight = FontWeight.Bold,
                                        color = MaterialTheme.colorScheme.primary
                                    )
                                }
                            }
                        }
                    }
                }
            }

            // Visual Style Card 2 of 3: AMOLED Mode
            item {
                Card(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = dimens.horizontalPadding, vertical = 1.5.dp)
                        .testTag("amoled_mode_card"),
                    shape = groupedCardShape(index = 1, count = 3),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLow),
                    elevation = CardDefaults.cardElevation(defaultElevation = 0.dp)
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(dimens.cardPadding),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(12.dp),
                            modifier = Modifier.weight(1f)
                        ) {
                            SquircleIconBadge(
                                icon = Icons.Outlined.DarkMode,
                                tint = MaterialTheme.colorScheme.secondary,
                                containerColor = MaterialTheme.colorScheme.secondaryContainer
                            )
                            Column {
                                Text(
                                    text = "AMOLED Mode",
                                    style = MaterialTheme.typography.titleMedium,
                                    fontWeight = FontWeight.Bold
                                )
                                Text(
                                    text = "Pure black background for OLED screens",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                        Spacer(modifier = Modifier.width(8.dp))
                        M3CheckmarkSwitch(
                            checked = amoledDarkEnabled,
                            onCheckedChange = { enabled ->
                                LocalAccountSessionManager.setAmoledDarkEnabled(context, enabled)
                            },
                            modifier = Modifier.testTag("amoled_mode_switch")
                        )
                    }
                }
            }

            // Visual Style Card 3 of 3: Haptic Feedback
            item {
                Card(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = dimens.horizontalPadding, vertical = 1.5.dp)
                        .testTag("haptic_feedback_card"),
                    shape = groupedCardShape(index = 2, count = 3),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLow),
                    elevation = CardDefaults.cardElevation(defaultElevation = 0.dp)
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(dimens.cardPadding),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(12.dp),
                            modifier = Modifier.weight(1f)
                        ) {
                            SquircleIconBadge(
                                icon = Icons.Outlined.Vibration,
                                tint = MaterialTheme.colorScheme.tertiary,
                                containerColor = MaterialTheme.colorScheme.tertiaryContainer
                            )
                            Column {
                                Text(
                                    text = "Haptic Feedback",
                                    style = MaterialTheme.typography.titleMedium,
                                    fontWeight = FontWeight.Bold
                                )
                                Text(
                                    text = "Subtle vibrations on gestures & switches",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                        Spacer(modifier = Modifier.width(8.dp))
                        M3CheckmarkSwitch(
                            checked = hapticFeedbackEnabled,
                            onCheckedChange = { enabled ->
                                LocalAccountSessionManager.setHapticFeedbackEnabled(context, enabled)
                            },
                            modifier = Modifier.testTag("haptic_feedback_switch")
                        )
                    }
                }
            }

            // Layout Section Header
            item {
                Text(
                    text = "HOME & ACCOUNTS LAYOUT",
                    style = MaterialTheme.typography.labelMedium,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.primary,
                    modifier = Modifier
                        .padding(horizontal = dimens.horizontalPadding)
                        .padding(top = 18.dp, bottom = 6.dp)
                )
            }

            // Bill Reminders / Billers Visibility Toggle Card
            item {
                val showBillRemindersSection by LocalAccountSessionManager.showBillRemindersSection.collectAsStateWithLifecycle()
                Card(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = dimens.horizontalPadding)
                        .padding(bottom = 12.dp)
                        .testTag("home_bill_reminders_visibility_card"),
                    shape = RoundedCornerShape(24.dp),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLow),
                    elevation = CardDefaults.cardElevation(defaultElevation = 0.dp)
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(dimens.cardPadding),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(12.dp),
                            modifier = Modifier.weight(1f)
                        ) {
                            SquircleIconBadge(
                                icon = Icons.AutoMirrored.Filled.ReceiptLong,
                                tint = MaterialTheme.colorScheme.primary,
                                containerColor = MaterialTheme.colorScheme.primaryContainer,
                                contentDescription = "Show Billers Section"
                            )
                            Column {
                                Text(
                                    text = "Show Billers on Home",
                                    style = MaterialTheme.typography.titleMedium,
                                    fontWeight = FontWeight.Bold
                                )
                                Text(
                                    text = if (showBillRemindersSection) {
                                        "Upcoming bills & card due dates are shown on Home"
                                    } else {
                                        "Bill reminders section is hidden from Home"
                                    },
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                        Spacer(modifier = Modifier.width(8.dp))
                        M3CheckmarkSwitch(
                            checked = showBillRemindersSection,
                            onCheckedChange = { enabled ->
                                performHaptic()
                                LocalAccountSessionManager.setShowBillRemindersSection(context, enabled)
                            },
                            modifier = Modifier.testTag("home_bill_reminders_visibility_switch")
                        )
                    }
                }
            }

            // Account Section Display Order Card (Moved here from Account)
            item {
                AccountSectionOrderCard(
                    modifier = Modifier.padding(horizontal = dimens.horizontalPadding)
                )
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun FamilyHouseholdSettingsPage(
    uiState: OneFamilyDashboardUiState,
    currentUserId: String,
    currency: String,
    householdFeatureEnabled: Boolean,
    clipboardManager: ClipboardManager,
    onCreateHousehold: (String, Double) -> Unit,
    onJoinByCode: (String) -> Unit,
    onInviteByEmail: (String) -> Unit,
    onAcceptEmailInvite: (Household) -> Unit,
    onLeaveHousehold: () -> Unit,
    onRemoveMember: (String) -> Unit,
    onBackClick: () -> Unit
) {
    val dimens = LocalAppDimens.current
    val context = LocalContext.current
    val performHaptic = rememberAppHapticPerformer()
    val defaultTransactionsToFamily by LocalAccountSessionManager.defaultTransactionsToFamily.collectAsStateWithLifecycle()

    var newHouseholdName by remember { mutableStateOf("Our Family Home") }
    var newHouseholdLimit by remember { mutableStateOf("") }
    var joinCodeInput by remember { mutableStateOf("") }
    var inviteEmailInput by remember { mutableStateOf("") }
    var setupModeIsCreate by remember { mutableStateOf(false) }
    var showQrScannerDialog by remember { mutableStateOf(false) }
    var showFamilyQrDialog by remember { mutableStateOf(false) }
    var autoOpenQrAfterCreate by remember { mutableStateOf(false) }
    var showLeaveHouseholdDialog by remember { mutableStateOf(false) }
    var memberPendingRemoval by remember { mutableStateOf<Pair<String, String>?>(null) }

    LaunchedEffect(uiState.household?.id, autoOpenQrAfterCreate) {
        if (autoOpenQrAfterCreate && uiState.household != null) {
            showFamilyQrDialog = true
            autoOpenQrAfterCreate = false
        }
    }

    if (showQrScannerDialog) {
        FamilyQrScannerDialog(
            onCodeScanned = { scannedCode ->
                showQrScannerDialog = false
                joinCodeInput = scannedCode
                onJoinByCode(scannedCode)
            },
            onDismiss = { showQrScannerDialog = false }
        )
    }

    if (showFamilyQrDialog && uiState.household != null) {
        FamilyInviteQrDialog(
            household = uiState.household,
            onDismiss = { showFamilyQrDialog = false }
        )
    }

    if (showLeaveHouseholdDialog && uiState.household != null) {
        val activeHousehold = uiState.household
        val isSoleMember = activeHousehold.memberUids.size <= 1
        AlertDialog(
            onDismissRequest = { showLeaveHouseholdDialog = false },
            title = { Text(if (isSoleMember) "Leave & Delete Family?" else "Leave Family?") },
            text = {
                Text(
                    if (isSoleMember) {
                        "You are the only member in '${activeHousehold.name}'. Leaving will delete this family group. You can join or create another family anytime."
                    } else {
                        "Leave '${activeHousehold.name}'? Your personal ledger remains intact, and you can rejoin or join another family anytime."
                    }
                )
            },
            confirmButton = {
                Button(
                    onClick = {
                        performHaptic()
                        showLeaveHouseholdDialog = false
                        onLeaveHousehold()
                    },
                    colors = ButtonDefaults.buttonColors(
                        containerColor = MaterialTheme.colorScheme.error,
                        contentColor = MaterialTheme.colorScheme.onError
                    ),
                    modifier = Modifier.testTag("confirm_leave_family_button")
                ) {
                    Text(if (isSoleMember) "Leave & Delete" else "Leave Family")
                }
            },
            dismissButton = {
                TextButton(onClick = { showLeaveHouseholdDialog = false }) {
                    Text("Cancel")
                }
            }
        )
    }

    val pendingRemoval = memberPendingRemoval
    if (pendingRemoval != null && uiState.household != null) {
        val (targetUid, targetName) = pendingRemoval
        AlertDialog(
            onDismissRequest = { memberPendingRemoval = null },
            title = { Text("Remove Member?") },
            text = {
                Text("Remove $targetName from '${uiState.household.name}'? They will no longer see or sync into this shared family budget.")
            },
            confirmButton = {
                Button(
                    onClick = {
                        performHaptic()
                        memberPendingRemoval = null
                        onRemoveMember(targetUid)
                    },
                    colors = ButtonDefaults.buttonColors(
                        containerColor = MaterialTheme.colorScheme.error,
                        contentColor = MaterialTheme.colorScheme.onError
                    ),
                    modifier = Modifier.testTag("confirm_remove_member_button")
                ) {
                    Text("Remove")
                }
            },
            dismissButton = {
                TextButton(onClick = { memberPendingRemoval = null }) {
                    Text("Cancel")
                }
            }
        )
    }

    Column(modifier = Modifier.fillMaxSize()) {
        SettingsCategoryDetailHeader(title = SettingsCategory.FAMILY.title, onBackClick = onBackClick)
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .testTag("household_tab_list"),
            contentPadding = PaddingValues(top = 6.dp, bottom = 36.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            item {
                MasterFeatureToggleBanner(
                    title = "Family Household",
                    subtitle = "Show shared family switcher & budgets on Home",
                    checked = householdFeatureEnabled,
                    onCheckedChange = { enabled ->
                        LocalAccountSessionManager.setHouseholdFeatureEnabled(context, enabled)
                    },
                    leadingIcon = Icons.Outlined.Groups,
                    switchTestTag = "household_feature_enable_switch",
                    modifier = Modifier
                        .padding(horizontal = dimens.horizontalPadding)
                        .testTag("household_feature_settings_card")
                )
            }

            item {
                val joinedName = uiState.joinedHousehold?.name ?: uiState.household?.name
                MasterFeatureToggleBanner(
                    title = "Default Transactions to Family",
                    subtitle = if (!joinedName.isNullOrBlank()) {
                        "Save new & synced transactions to '$joinedName' automatically"
                    } else {
                        "Save new & synced transactions to Family automatically once a family is added"
                    },
                    checked = defaultTransactionsToFamily,
                    onCheckedChange = { enabled ->
                        LocalAccountSessionManager.setDefaultTransactionsToFamily(context, enabled)
                    },
                    leadingIcon = Icons.Default.Groups,
                    switchTestTag = "default_transactions_to_family_switch",
                    modifier = Modifier
                        .padding(horizontal = dimens.horizontalPadding)
                        .testTag("default_transactions_to_family_card")
                )
            }

            if (householdFeatureEnabled) {
                val household = uiState.household

                if (household == null) {
                if (uiState.pendingEmailInvites.isNotEmpty()) {
                    item {
                        Card(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = dimens.horizontalPadding),
                            shape = RoundedCornerShape(24.dp),
                            colors = CardDefaults.cardColors(
                                containerColor = MaterialTheme.colorScheme.tertiaryContainer
                            )
                        ) {
                            Column(
                                modifier = Modifier.padding(dimens.cardPadding),
                                verticalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                Text(
                                    text = "Pending Family Invitations",
                                    style = MaterialTheme.typography.labelMedium,
                                    fontWeight = FontWeight.Bold,
                                    color = MaterialTheme.colorScheme.onTertiaryContainer
                                )
                                uiState.pendingEmailInvites.forEach { inv ->
                                    Row(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .padding(vertical = 4.dp),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Text(
                                            text = inv.name,
                                            style = MaterialTheme.typography.titleMedium,
                                            fontWeight = FontWeight.Bold,
                                            modifier = Modifier.weight(1f)
                                        )
                                        Button(
                                            onClick = {
                                                performHaptic()
                                                onAcceptEmailInvite(inv)
                                            },
                                            shape = RoundedCornerShape(50)
                                        ) {
                                            Text("Join")
                                        }
                                    }
                                }
                            }
                        }
                    }
                }

                item {
                    Box(modifier = Modifier.padding(horizontal = dimens.horizontalPadding)) {
                        ReceiptTicketCard(
                            containerColor = MaterialTheme.colorScheme.surfaceContainerLow,
                            contentColor = MaterialTheme.colorScheme.onSurface
                        ) {
                            Column(
                                modifier = Modifier
                                    .padding(dimens.cardPadding)
                                    .testTag("household_setup_card"),
                                verticalArrangement = Arrangement.spacedBy(12.dp)
                            ) {
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    SquircleIconBadge(
                                        icon = Icons.Default.Groups,
                                        tint = MaterialTheme.colorScheme.primary,
                                        containerColor = MaterialTheme.colorScheme.primaryContainer,
                                        size = 42.dp,
                                        iconSize = 22.dp
                                    )
                                    Spacer(modifier = Modifier.width(12.dp))
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(
                                            text = "Join or Create Family",
                                            style = MaterialTheme.typography.titleLarge,
                                            fontWeight = FontWeight.Bold
                                        )
                                        Text(
                                            text = "Scan an existing Family QR or create your own QR code to invite family.",
                                            style = MaterialTheme.typography.bodySmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    }
                                }

                                SingleChoiceSegmentedButtonRow(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .testTag("settings_family_mode_switcher")
                                ) {
                                    val modes = listOf(
                                        false to "Scan / Join QR",
                                        true to "Create Family QR"
                                    )
                                    modes.forEachIndexed { idx, (isCreate, label) ->
                                        val selected = setupModeIsCreate == isCreate
                                        SegmentedButton(
                                            selected = selected,
                                            onClick = {
                                                performHaptic()
                                                setupModeIsCreate = isCreate
                                            },
                                            shape = SegmentedButtonDefaults.itemShape(index = idx, count = modes.size),
                                            icon = {
                                                SegmentedButtonDefaults.Icon(active = selected) {
                                                    Icon(
                                                        imageVector = if (isCreate) Icons.Default.QrCode2 else Icons.Default.QrCodeScanner,
                                                        contentDescription = null,
                                                        modifier = Modifier.size(SegmentedButtonDefaults.IconSize)
                                                    )
                                                }
                                            },
                                            modifier = Modifier.testTag(
                                                if (isCreate) "settings_mode_create_tab" else "settings_mode_join_tab"
                                            )
                                        ) {
                                            Text(
                                                text = label,
                                                style = MaterialTheme.typography.labelLarge,
                                                fontWeight = FontWeight.Bold,
                                                maxLines = 1
                                            )
                                        }
                                    }
                                }

                                ReceiptDashedDividerLine()

                                if (!setupModeIsCreate) {
                                    Column(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .testTag("household_join_code_card"),
                                        verticalArrangement = Arrangement.spacedBy(10.dp)
                                    ) {
                                        Button(
                                            onClick = {
                                                performHaptic()
                                                showQrScannerDialog = true
                                            },
                                            shape = RoundedCornerShape(50),
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .height(48.dp)
                                                .testTag("settings_scan_family_qr_button")
                                        ) {
                                            Icon(
                                                imageVector = Icons.Default.QrCodeScanner,
                                                contentDescription = null,
                                                modifier = Modifier.size(18.dp)
                                            )
                                            Spacer(modifier = Modifier.width(8.dp))
                                            Text("Scan Family QR Code", fontWeight = FontWeight.Bold)
                                        }

                                        val joinCodeError = if (joinCodeInput.isNotEmpty()) {
                                            validateHouseholdJoinCode(joinCodeInput)
                                        } else {
                                            null
                                        }
                                        OutlinedTextField(
                                            value = joinCodeInput,
                                            onValueChange = {
                                                joinCodeInput = it.filter { ch -> ch.isLetterOrDigit() }.uppercase().take(6)
                                            },
                                            label = { Text("Or 6-Character Invite Code") },
                                            isError = joinCodeError != null,
                                            supportingText = joinCodeError?.let { err -> { Text(err) } },
                                            singleLine = true,
                                            shape = RoundedCornerShape(16.dp),
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .testTag("join_household_code_input")
                                        )

                                        FilledTonalButton(
                                            onClick = {
                                                if (validateHouseholdJoinCode(joinCodeInput) == null) {
                                                    performHaptic()
                                                    onJoinByCode(joinCodeInput.trim())
                                                }
                                            },
                                            enabled = validateHouseholdJoinCode(joinCodeInput) == null,
                                            shape = RoundedCornerShape(50),
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .height(48.dp)
                                                .testTag("join_household_submit_button")
                                        ) {
                                            Text("Join with Code", fontWeight = FontWeight.SemiBold)
                                        }
                                    }
                                } else {
                                    Column(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .testTag("household_create_card"),
                                        verticalArrangement = Arrangement.spacedBy(8.dp)
                                    ) {
                                        val hhNameError = validateDisplayName(newHouseholdName)
                                        val hhLimitError = validateNonNegativeAmount(newHouseholdLimit)
                                        OutlinedTextField(
                                            value = newHouseholdName,
                                            onValueChange = { newHouseholdName = it.take(60) },
                                            label = { Text("Household Name") },
                                            isError = hhNameError != null,
                                            supportingText = hhNameError?.let { err -> { Text(err) } },
                                            singleLine = true,
                                            shape = RoundedCornerShape(16.dp),
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .testTag("create_household_name_input")
                                        )
                                        OutlinedTextField(
                                            value = newHouseholdLimit,
                                            onValueChange = { newHouseholdLimit = sanitizeDecimalInput(it) },
                                            label = { Text("Monthly Budget ($currency)") },
                                            placeholder = { Text("Optional") },
                                            isError = hhLimitError != null,
                                            supportingText = hhLimitError?.let { err -> { Text(err) } },
                                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                                            singleLine = true,
                                            shape = RoundedCornerShape(16.dp),
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .testTag("create_household_limit_input")
                                        )
                                        Spacer(modifier = Modifier.height(2.dp))
                                        Button(
                                            onClick = {
                                                if (hhNameError == null && hhLimitError == null) {
                                                    performHaptic()
                                                    val limit = newHouseholdLimit.trim().toDoubleOrNull() ?: 0.0
                                                    autoOpenQrAfterCreate = true
                                                    onCreateHousehold(newHouseholdName.trim(), limit)
                                                }
                                            },
                                            enabled = hhNameError == null && hhLimitError == null,
                                            shape = RoundedCornerShape(50),
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .height(48.dp)
                                                .testTag("create_household_submit_button")
                                        ) {
                                            Icon(
                                                imageVector = Icons.Default.QrCode2,
                                                contentDescription = null,
                                                modifier = Modifier.size(18.dp)
                                            )
                                            Spacer(modifier = Modifier.width(8.dp))
                                            Text("Create Family & Generate QR", fontWeight = FontWeight.Bold)
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            } else {
                item {
                    Box(modifier = Modifier.padding(horizontal = dimens.horizontalPadding)) {
                        ReceiptTicketCard(
                            containerColor = MaterialTheme.colorScheme.surfaceContainerLow,
                            contentColor = MaterialTheme.colorScheme.onSurface
                        ) {
                            Column(
                                modifier = Modifier
                                    .padding(dimens.cardPadding)
                                    .testTag("household_active_details_card")
                            ) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.SpaceBetween
                                ) {
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        modifier = Modifier.weight(1f)
                                    ) {
                                        Icon(
                                            imageVector = Icons.Default.Verified,
                                            contentDescription = null,
                                            tint = MaterialTheme.colorScheme.primary
                                        )
                                        Spacer(modifier = Modifier.width(8.dp))
                                        Text(
                                            text = household.name,
                                            style = MaterialTheme.typography.titleLarge,
                                            fontWeight = FontWeight.Bold,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                    }
                                    if (household.monthlyBudgetLimit > 0.0) {
                                        Text(
                                            text = formatCurrency(household.monthlyBudgetLimit, currency),
                                            style = MaterialTheme.typography.titleMedium.copy(fontFamily = ReceiptMonoFontFamily),
                                            fontWeight = FontWeight.Bold,
                                            color = MaterialTheme.colorScheme.primary
                                        )
                                    }
                                }

                                ReceiptDashedDividerLine()

                                Surface(
                                    shape = RoundedCornerShape(16.dp),
                                    color = MaterialTheme.colorScheme.primaryContainer
                                ) {
                                    Row(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .padding(horizontal = 16.dp, vertical = 10.dp),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Text(
                                            text = household.joinCode,
                                            style = MaterialTheme.typography.headlineSmall.copy(fontFamily = ReceiptMonoFontFamily),
                                            color = MaterialTheme.colorScheme.onPrimaryContainer,
                                            fontWeight = FontWeight.Bold
                                        )
                                        Row(
                                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                                            verticalAlignment = Alignment.CenterVertically
                                        ) {
                                            FilledTonalButton(
                                                onClick = {
                                                    performHaptic()
                                                    showFamilyQrDialog = true
                                                },
                                                shape = RoundedCornerShape(50),
                                                contentPadding = PaddingValues(horizontal = 12.dp, vertical = 8.dp),
                                                modifier = Modifier.testTag("show_family_qr_button")
                                            ) {
                                                Icon(Icons.Default.QrCode2, contentDescription = null, modifier = Modifier.size(16.dp))
                                                Spacer(modifier = Modifier.width(5.dp))
                                                Text("QR")
                                            }
                                            OutlinedButton(
                                                onClick = {
                                                    performHaptic()
                                                    clipboardManager.setText(AnnotatedString(household.joinCode))
                                                },
                                                shape = RoundedCornerShape(50),
                                                contentPadding = PaddingValues(horizontal = 12.dp, vertical = 8.dp),
                                                modifier = Modifier.testTag("copy_join_code_button")
                                            ) {
                                                Icon(Icons.Default.ContentCopy, contentDescription = null, modifier = Modifier.size(16.dp))
                                                Spacer(modifier = Modifier.width(5.dp))
                                                Text("Copy")
                                            }
                                        }
                                    }
                                }

                                Spacer(modifier = Modifier.height(10.dp))

                                val inviteEmailError = if (inviteEmailInput.isNotEmpty()) {
                                    validateEmailAddress(inviteEmailInput)
                                } else {
                                    null
                                }
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    verticalAlignment = Alignment.Top,
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    OutlinedTextField(
                                        value = inviteEmailInput,
                                        onValueChange = { inviteEmailInput = it.trim().take(120) },
                                        label = { Text("Email Address") },
                                        isError = inviteEmailError != null,
                                        supportingText = inviteEmailError?.let { err -> { Text(err) } },
                                        leadingIcon = {
                                            Icon(Icons.Default.PersonAdd, contentDescription = null)
                                        },
                                        singleLine = true,
                                        shape = RoundedCornerShape(16.dp),
                                        modifier = Modifier
                                            .weight(1f)
                                            .testTag("invite_member_email_input")
                                    )
                                    Button(
                                        onClick = {
                                            if (validateEmailAddress(inviteEmailInput) == null) {
                                                performHaptic()
                                                onInviteByEmail(inviteEmailInput.trim())
                                                inviteEmailInput = ""
                                            }
                                        },
                                        enabled = validateEmailAddress(inviteEmailInput) == null,
                                        shape = RoundedCornerShape(16.dp),
                                        modifier = Modifier
                                            .height(54.dp)
                                            .testTag("send_email_invite_button")
                                    ) {
                                        Text("Invite")
                                    }
                                }
                            }
                        }
                    }
                }

                item {
                    Card(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = dimens.horizontalPadding)
                            .testTag("household_members_card"),
                        shape = RoundedCornerShape(24.dp),
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLow),
                        elevation = CardDefaults.cardElevation(defaultElevation = 0.dp)
                    ) {
                        Column(modifier = Modifier.padding(dimens.cardPadding)) {
                            val isCurrentUserOwner = household.ownerUid == currentUserId
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    text = "Members (${household.memberUids.size})",
                                    style = MaterialTheme.typography.titleMedium,
                                    fontWeight = FontWeight.Bold
                                )
                                if (isCurrentUserOwner && household.memberUids.size > 1) {
                                    Text(
                                        text = "Tap icon to remove",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                            }
                            Spacer(modifier = Modifier.height(8.dp))
                            household.memberUids.forEach { uid ->
                                val name = household.memberNames[uid] ?: "Member"
                                val isOwner = uid == household.ownerUid
                                val isSelf = uid == currentUserId
                                val memberSharedSpend = uiState.sharedExpenses
                                    .filter { it.userId == uid && !it.type.equals("INCOME", ignoreCase = true) }
                                    .sumOf { it.amount }

                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(vertical = 6.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.SpaceBetween
                                ) {
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        modifier = Modifier.weight(1f)
                                    ) {
                                        Box(
                                            modifier = Modifier
                                                .size(40.dp)
                                                .clip(RoundedCornerShape(14.dp))
                                                .background(HouseholdBadgeIndigo.copy(alpha = 0.16f)),
                                            contentAlignment = Alignment.Center
                                        ) {
                                            Text(
                                                text = name.take(1).uppercase(),
                                                style = MaterialTheme.typography.titleSmall,
                                                color = HouseholdBadgeIndigo,
                                                fontWeight = FontWeight.Bold
                                            )
                                        }
                                        Spacer(modifier = Modifier.width(12.dp))
                                        Column(modifier = Modifier.weight(1f)) {
                                            Row(
                                                verticalAlignment = Alignment.CenterVertically,
                                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                                            ) {
                                                Text(
                                                    text = name,
                                                    style = MaterialTheme.typography.titleSmall,
                                                    fontWeight = FontWeight.SemiBold,
                                                    maxLines = 1,
                                                    overflow = TextOverflow.Ellipsis,
                                                    modifier = Modifier.weight(1f, fill = false)
                                                )
                                                if (isOwner) {
                                                    Surface(
                                                        shape = RoundedCornerShape(50),
                                                        color = MaterialTheme.colorScheme.primaryContainer
                                                    ) {
                                                        Text(
                                                            text = "Owner",
                                                            style = MaterialTheme.typography.labelSmall,
                                                            color = MaterialTheme.colorScheme.onPrimaryContainer,
                                                            fontWeight = FontWeight.Bold,
                                                            modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                                                        )
                                                    }
                                                }
                                                if (isSelf) {
                                                    Surface(
                                                        shape = RoundedCornerShape(50),
                                                        color = MaterialTheme.colorScheme.secondaryContainer
                                                    ) {
                                                        Text(
                                                            text = "You",
                                                            style = MaterialTheme.typography.labelSmall,
                                                            color = MaterialTheme.colorScheme.onSecondaryContainer,
                                                            fontWeight = FontWeight.SemiBold,
                                                            modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                                                        )
                                                    }
                                                }
                                            }
                                            Text(
                                                text = formatCurrency(memberSharedSpend, currency),
                                                style = MaterialTheme.typography.bodySmall.copy(fontFamily = ReceiptMonoFontFamily),
                                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                                fontWeight = FontWeight.Medium
                                            )
                                        }
                                    }
                                    if (isCurrentUserOwner && !isSelf) {
                                        IconButton(
                                            onClick = {
                                                performHaptic()
                                                memberPendingRemoval = uid to name
                                            },
                                            modifier = Modifier.testTag("remove_member_${uid}_button")
                                        ) {
                                            Icon(
                                                imageVector = Icons.Outlined.PersonRemove,
                                                contentDescription = "Remove $name from family",
                                                tint = MaterialTheme.colorScheme.error
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }
                }

                item {
                    Card(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = dimens.horizontalPadding)
                            .testTag("household_leave_card"),
                        shape = RoundedCornerShape(24.dp),
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLow),
                        elevation = CardDefaults.cardElevation(defaultElevation = 0.dp)
                    ) {
                        Column(
                            modifier = Modifier.padding(dimens.cardPadding),
                            verticalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            val isSoleMember = household.memberUids.size <= 1
                            Text(
                                text = "Family Membership",
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.Bold
                            )
                            Text(
                                text = if (isSoleMember) {
                                    "Leave and delete this family group so you can scan a different Family QR or use personal mode only."
                                } else {
                                    "Leave '${household.name}' to return to personal mode or join a different family."
                                },
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            OutlinedButton(
                                onClick = {
                                    performHaptic()
                                    showLeaveHouseholdDialog = true
                                },
                                shape = RoundedCornerShape(50),
                                colors = ButtonDefaults.outlinedButtonColors(
                                    contentColor = MaterialTheme.colorScheme.error
                                ),
                                border = BorderStroke(1.dp, MaterialTheme.colorScheme.error.copy(alpha = 0.6f)),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(48.dp)
                                    .testTag("leave_family_button")
                            ) {
                                Icon(
                                    imageVector = Icons.AutoMirrored.Filled.Logout,
                                    contentDescription = null,
                                    modifier = Modifier.size(18.dp)
                                )
                                Spacer(modifier = Modifier.width(8.dp))
                                Text(
                                    text = if (isSoleMember) "Leave & Delete Family" else "Leave Family",
                                    fontWeight = FontWeight.SemiBold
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

@Composable
internal fun NotificationsSettingsPage(
    fcmPushSettings: FcmPushSettings,
    onBackClick: () -> Unit,
    onOpenSpendReport: (com.example.data.sms.SpendSummaryPeriod) -> Unit = {}
) {
    val dimens = LocalAppDimens.current
    val context = LocalContext.current
    val performHaptic = rememberAppHapticPerformer()

    Column(modifier = Modifier.fillMaxSize()) {
        SettingsCategoryDetailHeader(title = SettingsCategory.NOTIFICATIONS.title, onBackClick = onBackClick)
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .testTag("household_tab_list"),
            contentPadding = PaddingValues(top = 6.dp, bottom = 36.dp),
            verticalArrangement = Arrangement.spacedBy(0.dp)
        ) {
            // Card 1 of 6: Instant Transaction & Limit Alerts
            item {
                Card(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = dimens.horizontalPadding, vertical = 1.5.dp)
                        .testTag("notification_preferences_card"),
                    shape = groupedCardShape(index = 0, count = 6),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLow),
                    elevation = CardDefaults.cardElevation(defaultElevation = 0.dp)
                ) {
                    Column(
                        modifier = Modifier.padding(dimens.cardPadding),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            SquircleIconBadge(
                                icon = Icons.Default.NotificationsActive,
                                tint = MaterialTheme.colorScheme.primary,
                                containerColor = MaterialTheme.colorScheme.primaryContainer,
                                contentDescription = "Notifications"
                            )
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = "Notifications",
                                    style = MaterialTheme.typography.titleMedium,
                                    fontWeight = FontWeight.Bold
                                )
                                Text(
                                    text = "Alerts, spend report schedules & push sync",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    maxLines = 2,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }

                        val instantAlertCategories = listOf(
                            NotificationSubCategory.EXPENSES,
                            NotificationSubCategory.INCOME,
                            NotificationSubCategory.CREDIT_CARD_LIMIT
                        )
                        instantAlertCategories.forEach { subCategory ->
                            val isEnabled = fcmPushSettings.isSubCategoryEnabled(subCategory)
                            val subTag = subCategory.name.lowercase()
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(14.dp))
                                    .clickable {
                                        performHaptic()
                                        LocalAccountSessionManager.updateFcmPushSettings(
                                            context = context,
                                            newSettings = fcmPushSettings.withSubCategoryEnabled(subCategory, !isEnabled)
                                        )
                                    }
                                    .padding(horizontal = 4.dp, vertical = 4.dp)
                                    .testTag("notif_subcategory_row_$subTag"),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Column(
                                    modifier = Modifier
                                        .weight(1f)
                                        .padding(end = 8.dp),
                                    verticalArrangement = Arrangement.spacedBy(1.dp)
                                ) {
                                    Text(
                                        text = subCategory.shortName,
                                        style = MaterialTheme.typography.titleSmall,
                                        fontWeight = FontWeight.SemiBold,
                                        color = MaterialTheme.colorScheme.onSurface
                                    )
                                    Text(
                                        text = subCategory.description,
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                                M3CheckmarkSwitch(
                                    checked = isEnabled,
                                    onCheckedChange = { checked ->
                                        performHaptic()
                                        LocalAccountSessionManager.updateFcmPushSettings(
                                            context = context,
                                            newSettings = fcmPushSettings.withSubCategoryEnabled(subCategory, checked)
                                        )
                                    },
                                    modifier = Modifier.testTag("notif_subcategory_switch_$subTag")
                                )
                            }
                        }
                    }
                }
            }

            // Cards 2–4 of 6: Daily, Weekly (with End-of-Week Day), and Monthly (End-of-Month) Spend Reports
            val summaryCategories = listOf(
                NotificationSubCategory.DAILY_SUMMARY,
                NotificationSubCategory.WEEKLY_SUMMARY,
                NotificationSubCategory.MONTHLY_SUMMARY
            )
            summaryCategories.forEachIndexed { summaryIdx, subCategory ->
                item(key = "notif_summary_${subCategory.name}") {
                    val isEnabled = fcmPushSettings.isSubCategoryEnabled(subCategory)
                    val subTag = subCategory.name.lowercase()
                    val (curHour, curMinute) = fcmPushSettings.getSummaryTime(subCategory)
                    var showSummaryTimePicker by remember(subCategory) { mutableStateOf(false) }
                    val scheduleSubtitle = when (subCategory) {
                        NotificationSubCategory.WEEKLY_SUMMARY ->
                            "Every ${fcmPushSettings.formatWeeklySummaryDayOfWeek()} (end of week)"
                        NotificationSubCategory.MONTHLY_SUMMARY ->
                            "End of every month (last calendar day)"
                        else -> "Daily • Tap to open time picker"
                    }

                    Card(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = dimens.horizontalPadding, vertical = 1.5.dp),
                        shape = groupedCardShape(index = summaryIdx + 1, count = 6),
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLow),
                        elevation = CardDefaults.cardElevation(defaultElevation = 0.dp)
                    ) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(dimens.cardPadding),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(14.dp))
                                    .clickable {
                                        performHaptic()
                                        LocalAccountSessionManager.updateFcmPushSettings(
                                            context = context,
                                            newSettings = fcmPushSettings.withSubCategoryEnabled(subCategory, !isEnabled)
                                        )
                                    }
                                    .padding(horizontal = 4.dp, vertical = 4.dp)
                                    .testTag("notif_subcategory_row_$subTag"),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Column(
                                    modifier = Modifier
                                        .weight(1f)
                                        .padding(end = 8.dp),
                                    verticalArrangement = Arrangement.spacedBy(1.dp)
                                ) {
                                    Text(
                                        text = subCategory.shortName,
                                        style = MaterialTheme.typography.titleSmall,
                                        fontWeight = FontWeight.SemiBold,
                                        color = MaterialTheme.colorScheme.onSurface
                                    )
                                    Text(
                                        text = subCategory.description,
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                                M3CheckmarkSwitch(
                                    checked = isEnabled,
                                    onCheckedChange = { checked ->
                                        performHaptic()
                                        LocalAccountSessionManager.updateFcmPushSettings(
                                            context = context,
                                            newSettings = fcmPushSettings.withSubCategoryEnabled(subCategory, checked)
                                        )
                                    },
                                    modifier = Modifier.testTag("notif_subcategory_switch_$subTag")
                                )
                            }

                            Surface(
                                shape = RoundedCornerShape(16.dp),
                                color = MaterialTheme.colorScheme.surfaceContainer,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .heightIn(min = 52.dp)
                                    .testTag("notif_category_timing_panel_$subTag")
                            ) {
                                Column(
                                    modifier = Modifier.fillMaxWidth(),
                                    verticalArrangement = Arrangement.spacedBy(4.dp)
                                ) {
                                    Row(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .clip(RoundedCornerShape(16.dp))
                                            .clickable {
                                                performHaptic()
                                                showSummaryTimePicker = true
                                            }
                                            .padding(horizontal = 12.dp, vertical = 10.dp)
                                            .testTag("notif_category_pick_time_button_$subTag"),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Row(
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                                            modifier = Modifier.weight(1f)
                                        ) {
                                            Icon(
                                                imageVector = Icons.Default.Schedule,
                                                contentDescription = "Scheduled notification time",
                                                tint = MaterialTheme.colorScheme.primary,
                                                modifier = Modifier.size(18.dp)
                                            )
                                            Column(verticalArrangement = Arrangement.spacedBy(1.dp)) {
                                                Text(
                                                    text = "Scheduled Time",
                                                    style = MaterialTheme.typography.labelMedium,
                                                    fontWeight = FontWeight.SemiBold,
                                                    color = MaterialTheme.colorScheme.onSurface
                                                )
                                                Text(
                                                    text = scheduleSubtitle,
                                                    style = MaterialTheme.typography.labelSmall,
                                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                                    maxLines = 2,
                                                    overflow = TextOverflow.Ellipsis
                                                )
                                            }
                                        }
                                        Spacer(modifier = Modifier.width(8.dp))
                                        Surface(
                                            shape = RoundedCornerShape(50),
                                            color = MaterialTheme.colorScheme.primaryContainer
                                        ) {
                                            Row(
                                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                                                verticalAlignment = Alignment.CenterVertically,
                                                horizontalArrangement = Arrangement.spacedBy(4.dp)
                                            ) {
                                                Text(
                                                    text = fcmPushSettings.formatSummaryTime(subCategory),
                                                    style = MaterialTheme.typography.labelSmall.copy(
                                                        fontFamily = ReceiptMonoFontFamily
                                                    ),
                                                    fontWeight = FontWeight.Bold,
                                                    color = MaterialTheme.colorScheme.onPrimaryContainer,
                                                    modifier = Modifier.testTag("notif_category_time_value_$subTag")
                                                )
                                                Icon(
                                                    imageVector = Icons.Default.Edit,
                                                    contentDescription = "Change scheduled time",
                                                    tint = MaterialTheme.colorScheme.onPrimaryContainer,
                                                    modifier = Modifier.size(13.dp)
                                                )
                                            }
                                        }
                                    }

                                    if (subCategory == NotificationSubCategory.WEEKLY_SUMMARY) {
                                        Column(
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .padding(start = 12.dp, end = 12.dp, bottom = 10.dp)
                                                .testTag("notif_weekly_day_selector"),
                                            verticalArrangement = Arrangement.spacedBy(6.dp)
                                        ) {
                                            Row(
                                                modifier = Modifier.fillMaxWidth(),
                                                horizontalArrangement = Arrangement.SpaceBetween,
                                                verticalAlignment = Alignment.CenterVertically
                                            ) {
                                                Text(
                                                    text = "End-of-Week Day",
                                                    style = MaterialTheme.typography.labelSmall,
                                                    fontWeight = FontWeight.SemiBold,
                                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                                )
                                                Text(
                                                    text = fcmPushSettings.formatWeeklySummaryDayOfWeek(),
                                                    style = MaterialTheme.typography.labelSmall,
                                                    fontWeight = FontWeight.Bold,
                                                    color = MaterialTheme.colorScheme.primary,
                                                    modifier = Modifier.testTag("notif_weekly_selected_day_label")
                                                )
                                            }
                                            @OptIn(ExperimentalLayoutApi::class)
                                            FlowRow(
                                                modifier = Modifier.fillMaxWidth(),
                                                horizontalArrangement = Arrangement.spacedBy(6.dp),
                                                verticalArrangement = Arrangement.spacedBy(6.dp)
                                            ) {
                                                FcmPushSettings.WEEKLY_DAY_OPTIONS.forEach { (calDay, shortLabel, _) ->
                                                    val selectedDay = fcmPushSettings.weeklySummaryDayOfWeek == calDay
                                                    Surface(
                                                        onClick = {
                                                            performHaptic()
                                                            LocalAccountSessionManager.updateFcmPushSettings(
                                                                context = context,
                                                                newSettings = fcmPushSettings.withWeeklySummaryDayOfWeek(calDay)
                                                            )
                                                        },
                                                        shape = RoundedCornerShape(50),
                                                        color = if (selectedDay) {
                                                            MaterialTheme.colorScheme.primary
                                                        } else {
                                                            MaterialTheme.colorScheme.surfaceContainerHigh
                                                        },
                                                        contentColor = if (selectedDay) {
                                                            MaterialTheme.colorScheme.onPrimary
                                                        } else {
                                                            MaterialTheme.colorScheme.onSurfaceVariant
                                                        },
                                                        modifier = Modifier
                                                            .heightIn(min = 38.dp)
                                                            .testTag("notif_weekly_day_chip_${shortLabel.lowercase()}")
                                                    ) {
                                                        Box(
                                                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                                                            contentAlignment = Alignment.Center
                                                        ) {
                                                            Text(
                                                                text = shortLabel,
                                                                style = MaterialTheme.typography.labelSmall,
                                                                fontWeight = if (selectedDay) FontWeight.Bold else FontWeight.Medium,
                                                                maxLines = 1
                                                            )
                                                        }
                                                    }
                                                }
                                            }
                                        }
                                    }

                                    if (subCategory == NotificationSubCategory.MONTHLY_SUMMARY) {
                                        Row(
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .padding(start = 12.dp, end = 12.dp, bottom = 10.dp)
                                                .testTag("notif_monthly_end_of_month_badge"),
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                                        ) {
                                            Icon(
                                                imageVector = Icons.Default.CalendarMonth,
                                                contentDescription = null,
                                                tint = MaterialTheme.colorScheme.primary,
                                                modifier = Modifier.size(14.dp)
                                            )
                                            Text(
                                                text = "Auto-adjusts for 28, 29, 30, or 31-day months",
                                                style = MaterialTheme.typography.labelSmall,
                                                color = MaterialTheme.colorScheme.onSurfaceVariant
                                            )
                                        }
                                    }
                                }
                            }

                            val reportPeriod = when (subCategory) {
                                NotificationSubCategory.DAILY_SUMMARY -> com.example.data.sms.SpendSummaryPeriod.DAILY
                                NotificationSubCategory.WEEKLY_SUMMARY -> com.example.data.sms.SpendSummaryPeriod.WEEKLY
                                else -> com.example.data.sms.SpendSummaryPeriod.MONTHLY
                            }
                            val reportButtonLabel = when (subCategory) {
                                NotificationSubCategory.DAILY_SUMMARY -> "View Daily Report"
                                NotificationSubCategory.WEEKLY_SUMMARY -> "View Weekly Report"
                                else -> "View Monthly Report"
                            }
                            Surface(
                                onClick = {
                                    performHaptic()
                                    onOpenSpendReport(reportPeriod)
                                },
                                shape = RoundedCornerShape(14.dp),
                                color = MaterialTheme.colorScheme.secondaryContainer,
                                contentColor = MaterialTheme.colorScheme.onSecondaryContainer,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .heightIn(min = 48.dp)
                                    .testTag("notif_view_report_$subTag")
                            ) {
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(horizontal = 14.dp, vertical = 10.dp),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                                    ) {
                                        Icon(
                                            imageVector = Icons.AutoMirrored.Filled.ReceiptLong,
                                            contentDescription = reportButtonLabel,
                                            modifier = Modifier.size(18.dp)
                                        )
                                        Text(
                                            text = reportButtonLabel,
                                            style = MaterialTheme.typography.labelLarge,
                                            fontWeight = FontWeight.SemiBold
                                        )
                                    }
                                    Icon(
                                        imageVector = Icons.AutoMirrored.Filled.KeyboardArrowRight,
                                        contentDescription = null,
                                        modifier = Modifier.size(18.dp)
                                    )
                                }
                            }

                            if (showSummaryTimePicker) {
                                AppTimePickerDialog(
                                    initialHour = curHour,
                                    initialMinute = curMinute,
                                    title = "${subCategory.shortName} Time",
                                    is24Hour = false,
                                    onDismiss = { showSummaryTimePicker = false },
                                    onConfirmTime = { pickedHour, pickedMinute ->
                                        performHaptic()
                                        LocalAccountSessionManager.updateFcmPushSettings(
                                            context = context,
                                            newSettings = fcmPushSettings.withSummaryTime(
                                                subCategory = subCategory,
                                                hour = pickedHour,
                                                minute = pickedMinute
                                            )
                                        )
                                    }
                                )
                            }
                        }
                    }
                }
            }

            // Card 5 of 6: FCM Push Notifications
            item {
                val fcmPushNotifCategories = listOf(
                    NotificationSubCategory.FAMILY_SYNC,
                    NotificationSubCategory.BUDGET_LIMITS
                )
                Card(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = dimens.horizontalPadding, vertical = 1.5.dp)
                        .testTag("fcm_push_settings_card"),
                    shape = groupedCardShape(index = 4, count = 6),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLow),
                    elevation = CardDefaults.cardElevation(defaultElevation = 0.dp)
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(dimens.cardPadding),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                            modifier = Modifier.padding(horizontal = 4.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Default.NotificationsActive,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.size(16.dp)
                            )
                            Text(
                                text = "FCM Push Notifications",
                                style = MaterialTheme.typography.labelLarge,
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.primary
                            )
                        }

                        fcmPushNotifCategories.forEach { subCategory ->
                            val isEnabled = fcmPushSettings.isSubCategoryEnabled(subCategory)
                            val subTag = subCategory.name.lowercase()
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(14.dp))
                                    .clickable {
                                        performHaptic()
                                        LocalAccountSessionManager.updateFcmPushSettings(
                                            context = context,
                                            newSettings = fcmPushSettings.withSubCategoryEnabled(subCategory, !isEnabled)
                                        )
                                    }
                                    .padding(horizontal = 4.dp, vertical = 4.dp)
                                    .testTag("notif_subcategory_row_$subTag"),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Column(
                                    modifier = Modifier
                                        .weight(1f)
                                        .padding(end = 8.dp),
                                    verticalArrangement = Arrangement.spacedBy(1.dp)
                                ) {
                                    Text(
                                        text = subCategory.shortName,
                                        style = MaterialTheme.typography.titleSmall,
                                        fontWeight = FontWeight.SemiBold,
                                        color = MaterialTheme.colorScheme.onSurface
                                    )
                                    Text(
                                        text = subCategory.description,
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                                M3CheckmarkSwitch(
                                    checked = isEnabled,
                                    onCheckedChange = { checked ->
                                        performHaptic()
                                        LocalAccountSessionManager.updateFcmPushSettings(
                                            context = context,
                                            newSettings = fcmPushSettings.withSubCategoryEnabled(subCategory, checked)
                                        )
                                    },
                                    modifier = Modifier.testTag("notif_subcategory_switch_$subTag")
                                )
                            }
                        }
                    }
                }
            }

            // Card 6 of 6: Card Limit Alert Threshold
            item {
                Card(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = dimens.horizontalPadding, vertical = 1.5.dp)
                        .testTag("notif_credit_threshold_card"),
                    shape = groupedCardShape(index = 5, count = 6),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLow),
                    elevation = CardDefaults.cardElevation(defaultElevation = 0.dp)
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(dimens.cardPadding)
                            .testTag("notif_credit_threshold_section"),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = "Card Limit Alert Threshold",
                                    style = MaterialTheme.typography.titleSmall,
                                    fontWeight = FontWeight.SemiBold
                                )
                                Text(
                                    text = "Alert when a card reaches this % of its spend limit",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                            Surface(
                                shape = RoundedCornerShape(50),
                                color = MaterialTheme.colorScheme.primaryContainer
                            ) {
                                Text(
                                    text = "${fcmPushSettings.creditCardAlertThresholdPercent}%",
                                    style = MaterialTheme.typography.labelMedium.copy(fontFamily = ReceiptMonoFontFamily),
                                    fontWeight = FontWeight.Bold,
                                    color = MaterialTheme.colorScheme.onPrimaryContainer,
                                    modifier = Modifier
                                        .padding(horizontal = 10.dp, vertical = 4.dp)
                                        .testTag("notif_credit_threshold_value")
                                )
                            }
                        }

                        Slider(
                            value = fcmPushSettings.creditCardAlertThresholdPercent.toFloat().coerceIn(50f, 100f),
                            onValueChange = { raw ->
                                val rounded = (raw / 5f).roundToInt() * 5
                                LocalAccountSessionManager.updateFcmPushSettings(
                                    context = context,
                                    newSettings = fcmPushSettings.copy(creditCardAlertThresholdPercent = rounded.coerceIn(50, 100))
                                )
                            },
                            valueRange = 50f..100f,
                            steps = 9,
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("notif_credit_threshold_slider")
                        )
                    }
                }
            }
        }
    }
}

@Composable
internal fun SmsSyncSettingsPage(
    smsSyncPeriodOption: SmsSyncPeriodOption,
    smsSyncCustomRange: Pair<Long, Long>?,
    smsSyncProgress: com.example.ui.viewmodel.SmsSyncProgressState = com.example.ui.viewmodel.SmsSyncProgressState(),
    joinedHouseholdName: String? = null,
    onSelectSmsSyncPeriod: (SmsSyncPeriodOption) -> Unit,
    onSelectSmsSyncCustomRange: ((Long, Long) -> Unit)? = null,
    onOpenCustomRangePicker: () -> Unit,
    onScanSmsClick: () -> Unit,
    onForceFullResyncClick: () -> Unit = onScanSmsClick,
    onOpenTestSmsParserClick: () -> Unit = {},
    onBackClick: () -> Unit
) {
    val dimens = LocalAppDimens.current
    val context = LocalContext.current
    val performHaptic = rememberAppHapticPerformer()
    val defaultTransactionsToFamily by LocalAccountSessionManager.defaultTransactionsToFamily.collectAsStateWithLifecycle()

    Column(modifier = Modifier.fillMaxSize()) {
        SettingsCategoryDetailHeader(title = SettingsCategory.SMS_SYNC.title, onBackClick = onBackClick)
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .testTag("household_tab_list"),
            contentPadding = PaddingValues(top = 6.dp, bottom = 36.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            item {
                Card(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = dimens.horizontalPadding)
                        .testTag("settings_sms_sync_card"),
                    shape = RoundedCornerShape(24.dp),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLow),
                    elevation = CardDefaults.cardElevation(defaultElevation = 0.dp)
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
                            horizontalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            SquircleIconBadge(
                                icon = Icons.Default.Sync,
                                tint = MaterialTheme.colorScheme.primary,
                                containerColor = MaterialTheme.colorScheme.primaryContainer,
                                contentDescription = "SMS Sync"
                            )
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = "SMS Inbox Sync",
                                    style = MaterialTheme.typography.titleMedium,
                                    fontWeight = FontWeight.Bold,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                                ) {
                                    Icon(
                                        imageVector = Icons.Default.Bolt,
                                        contentDescription = null,
                                        tint = MaterialTheme.colorScheme.secondary,
                                        modifier = Modifier.size(14.dp)
                                    )
                                    Text(
                                        text = "Auto-detect Bank & UPI SMS receipts",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        maxLines = 2,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                            }
                        }

                        SmsSyncPeriodExpressiveSlider(
                            selectedPeriod = smsSyncPeriodOption,
                            customRange = smsSyncCustomRange,
                            onSelectPeriod = onSelectSmsSyncPeriod,
                            onOpenCustomRangePicker = onOpenCustomRangePicker,
                            onUpdateCustomRange = onSelectSmsSyncCustomRange,
                            containerTag = "settings_sms_sync_period_selector",
                            selectedLabelTag = "settings_sms_sync_selected_period_label",
                            sliderTag = "settings_sms_period_slider",
                            chipTagPrefix = "settings_sms_period_chip"
                        )
                    }
                }
            }

            item {
                Surface(
                    shape = RoundedCornerShape(18.dp),
                    color = MaterialTheme.colorScheme.surfaceContainerLow,
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = dimens.horizontalPadding)
                        .testTag("sms_sync_family_routing_note")
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 14.dp, vertical = 12.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Default.Groups,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(18.dp)
                        )
                        Text(
                            text = if (!joinedHouseholdName.isNullOrBlank()) {
                                if (defaultTransactionsToFamily) {
                                    "Synced SMS default to '$joinedHouseholdName'. Change this in Family Household."
                                } else {
                                    "Synced SMS default to Personal. Change this in Family Household."
                                }
                            } else {
                                "Manage default Personal vs. Family routing in Family Household settings."
                            },
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }

            item {
                Card(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = dimens.horizontalPadding),
                    shape = RoundedCornerShape(24.dp),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLow),
                    elevation = CardDefaults.cardElevation(defaultElevation = 0.dp)
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(dimens.cardPadding),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Button(
                            onClick = {
                                performHaptic()
                                onScanSmsClick()
                            },
                            shape = RoundedCornerShape(50),
                            modifier = Modifier
                                .fillMaxWidth()
                                .heightIn(min = 48.dp)
                                .testTag("scan_sms_button")
                        ) {
                            Icon(
                                imageVector = Icons.Default.Sync,
                                contentDescription = null,
                                modifier = Modifier.size(18.dp)
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(
                                text = "Sync SMS Now (${smsSyncPeriodOption.shortLabel})",
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.Bold,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }

                        OutlinedButton(
                            onClick = {
                                performHaptic()
                                onForceFullResyncClick()
                            },
                            shape = RoundedCornerShape(50),
                            modifier = Modifier
                                .fillMaxWidth()
                                .heightIn(min = 48.dp)
                                .testTag("force_full_sms_resync_button")
                        ) {
                            Icon(
                                imageVector = Icons.Default.Bolt,
                                contentDescription = null,
                                modifier = Modifier.size(18.dp)
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(
                                text = "Force Full Re-Sync (All SMS)",
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.SemiBold,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }

                        Text(
                            text = "Force Full Re-Sync resets pending sync locks and scans every inbox message across all dates without duplicating existing entries.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )

                        if (smsSyncProgress.isCompleted && smsSyncProgress.totalSmsCount > 0) {
                            Surface(
                                shape = RoundedCornerShape(16.dp),
                                color = MaterialTheme.colorScheme.surfaceContainer,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .testTag("last_sms_sync_breakdown_card")
                            ) {
                                Column(
                                    modifier = Modifier.padding(12.dp),
                                    verticalArrangement = Arrangement.spacedBy(4.dp)
                                ) {
                                    Text(
                                        text = "Last Sync Summary (${smsSyncProgress.lastSyncedPeriodLabel.ifBlank { smsSyncPeriodOption.label }})",
                                        style = MaterialTheme.typography.labelMedium,
                                        fontWeight = FontWeight.Bold,
                                        color = MaterialTheme.colorScheme.primary
                                    )
                                    Text(
                                        text = "Scanned: ${smsSyncProgress.totalSmsCount}  •  New: ${smsSyncProgress.savedTransactionsCount}  •  Already in app: ${smsSyncProgress.alreadySyncedSkippedCount}",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurface
                                    )
                                    Text(
                                        text = "Balance alerts: ${smsSyncProgress.balanceAlertsCount}  •  Non-transaction / ignored: ${smsSyncProgress.unrecognizedSmsCount}",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                            }
                        }
                    }
                }
            }

            // Test SMS Parser & Skip Debugger Card
            item {
                Card(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = dimens.horizontalPadding)
                        .testTag("settings_test_sms_parser_card"),
                    shape = RoundedCornerShape(24.dp),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLow),
                    elevation = CardDefaults.cardElevation(defaultElevation = 0.dp)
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
                            horizontalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            SquircleIconBadge(
                                icon = Icons.Default.BugReport,
                                tint = MaterialTheme.colorScheme.tertiary,
                                containerColor = MaterialTheme.colorScheme.tertiaryContainer,
                                contentDescription = "Test SMS Parser"
                            )
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = "Test SMS Parser",
                                    style = MaterialTheme.typography.titleMedium,
                                    fontWeight = FontWeight.Bold,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                Text(
                                    text = "Paste an SMS or inspect your inbox to see if the bank parser failed or the app skipped it",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }

                        FilledTonalButton(
                            onClick = {
                                performHaptic()
                                onOpenTestSmsParserClick()
                            },
                            shape = RoundedCornerShape(50),
                            modifier = Modifier
                                .fillMaxWidth()
                                .heightIn(min = 48.dp)
                                .testTag("open_test_sms_parser_button")
                        ) {
                            Icon(
                                imageVector = Icons.Default.BugReport,
                                contentDescription = null,
                                modifier = Modifier.size(18.dp)
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(
                                text = "Open Test SMS Parser",
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.Bold
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
internal fun CurrencyAndExportSettingsPage(
    currency: String,
    onUpdatePreferredCurrency: (String) -> Unit,
    onExportCsvClick: () -> Unit,
    onFullDataExportClick: () -> Unit = {},
    onSettingsBackupClick: () -> Unit = {},
    onBackClick: () -> Unit
) {
    val dimens = LocalAppDimens.current
    val context = LocalContext.current
    val performHaptic = rememberAppHapticPerformer()
    var customCurrencyInput by remember(currency) { mutableStateOf(currency) }

    Column(modifier = Modifier.fillMaxSize()) {
        SettingsCategoryDetailHeader(title = SettingsCategory.CURRENCY_DATA.title, onBackClick = onBackClick)
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .testTag("household_tab_list"),
            contentPadding = PaddingValues(top = 6.dp, bottom = 36.dp),
            verticalArrangement = Arrangement.spacedBy(0.dp)
        ) {
            // Card 1 of 5: Preferred Currency
            item {
                Card(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = dimens.horizontalPadding, vertical = 1.5.dp)
                        .testTag("family_currency_settings_card"),
                    shape = groupedCardShape(index = 0, count = 5),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLow),
                    elevation = CardDefaults.cardElevation(defaultElevation = 0.dp)
                ) {
                    Column(
                        modifier = Modifier.padding(dimens.cardPadding),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Row(
                                modifier = Modifier.weight(1f),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(12.dp)
                            ) {
                                SquircleIconBadge(
                                    icon = Icons.Default.CurrencyExchange,
                                    tint = MaterialTheme.colorScheme.primary,
                                    containerColor = MaterialTheme.colorScheme.primaryContainer,
                                    contentDescription = "Currency"
                                )
                                Text(
                                    text = "Preferred Currency",
                                    style = MaterialTheme.typography.titleMedium,
                                    fontWeight = FontWeight.Bold,
                                    maxLines = 2,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                            Spacer(modifier = Modifier.width(8.dp))

                            Surface(
                                shape = RoundedCornerShape(50),
                                color = MaterialTheme.colorScheme.primaryContainer,
                                modifier = Modifier.testTag("active_currency_badge")
                            ) {
                                Text(
                                    text = currency,
                                    style = MaterialTheme.typography.titleMedium.copy(fontFamily = ReceiptMonoFontFamily),
                                    fontWeight = FontWeight.ExtraBold,
                                    color = MaterialTheme.colorScheme.onPrimaryContainer,
                                    modifier = Modifier.padding(horizontal = 14.dp, vertical = 5.dp)
                                )
                            }
                        }

                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .horizontalScroll(rememberScrollState()),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            FamilyCurrencyOption.entries.forEach { option ->
                                val isSelected = currency == option.symbol
                                FilterChip(
                                    selected = isSelected,
                                    onClick = {
                                        performHaptic()
                                        customCurrencyInput = option.symbol
                                        onUpdatePreferredCurrency(option.symbol)
                                    },
                                    label = {
                                        Text(
                                            text = option.symbol,
                                            style = MaterialTheme.typography.labelLarge.copy(fontFamily = ReceiptMonoFontFamily),
                                            fontWeight = FontWeight.ExtraBold
                                        )
                                    },
                                    modifier = Modifier.testTag("currency_chip_${option.code.lowercase()}")
                                )
                            }
                        }

                        val currencyError = validateCurrencySymbol(customCurrencyInput)
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            OutlinedTextField(
                                value = customCurrencyInput,
                                onValueChange = { customCurrencyInput = it.take(6) },
                                leadingIcon = {
                                    Icon(
                                        imageVector = Icons.Default.CurrencyExchange,
                                        contentDescription = null,
                                        modifier = Modifier.size(18.dp)
                                    )
                                },
                                placeholder = { Text("₹ $ € £") },
                                isError = currencyError != null,
                                supportingText = currencyError?.let { err -> { Text(err) } },
                                singleLine = true,
                                shape = RoundedCornerShape(16.dp),
                                modifier = Modifier
                                    .weight(1f)
                                    .testTag("custom_currency_input")
                            )
                            Button(
                                onClick = {
                                    if (validateCurrencySymbol(customCurrencyInput) == null) {
                                        performHaptic()
                                        onUpdatePreferredCurrency(customCurrencyInput.trim())
                                    }
                                },
                                enabled = currencyError == null && customCurrencyInput.trim() != currency,
                                shape = CircleShape,
                                contentPadding = PaddingValues(0.dp),
                                modifier = Modifier
                                    .size(48.dp)
                                    .testTag("save_custom_currency_button")
                            ) {
                                Icon(
                                    imageVector = Icons.Default.Check,
                                    contentDescription = "Apply Currency",
                                    modifier = Modifier.size(20.dp)
                                )
                            }
                        }
                    }
                }
            }

            // Card 2 of 5: Foreign Currency SMS Conversion (Visa / Mastercard)
            item {
                val fxAutoConvert by LocalAccountSessionManager.fxAutoConvertEnabled.collectAsStateWithLifecycle()
                val fxNetworkPref by LocalAccountSessionManager.fxNetworkPreference.collectAsStateWithLifecycle()
                val fxBankFee by LocalAccountSessionManager.fxBankFeePercent.collectAsStateWithLifecycle()

                Card(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = dimens.horizontalPadding, vertical = 1.5.dp)
                        .testTag("fx_conversion_settings_card"),
                    shape = groupedCardShape(index = 1, count = 5),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLow),
                    elevation = CardDefaults.cardElevation(defaultElevation = 0.dp)
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(dimens.cardPadding),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Row(
                                modifier = Modifier.weight(1f),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(12.dp)
                            ) {
                                SquircleIconBadge(
                                    icon = Icons.Default.CurrencyExchange,
                                    tint = MaterialTheme.colorScheme.secondary,
                                    containerColor = MaterialTheme.colorScheme.secondaryContainer,
                                    contentDescription = "Foreign Currency Conversion"
                                )
                                Column {
                                    Text(
                                        text = "Auto-Convert Foreign SMS",
                                        style = MaterialTheme.typography.titleMedium,
                                        fontWeight = FontWeight.Bold
                                    )
                                    Text(
                                        text = "Convert using Mastercard or Visa rates by transaction date & time",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                            }
                            Spacer(modifier = Modifier.width(8.dp))
                            M3CheckmarkSwitch(
                                checked = fxAutoConvert,
                                onCheckedChange = { enabled ->
                                    performHaptic()
                                    LocalAccountSessionManager.setFxAutoConvertEnabled(context, enabled)
                                },
                                modifier = Modifier.testTag("fx_auto_convert_switch")
                            )
                        }

                        AnimatedVisibility(visible = fxAutoConvert) {
                            Column(
                                modifier = Modifier.fillMaxWidth(),
                                verticalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Text(
                                    text = "Rate Network Priority",
                                    style = MaterialTheme.typography.labelMedium,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .horizontalScroll(rememberScrollState()),
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    com.example.data.currency.FxNetworkPreference.entries.forEach { pref ->
                                        FilterChip(
                                            selected = fxNetworkPref == pref,
                                            onClick = {
                                                performHaptic()
                                                LocalAccountSessionManager.setFxNetworkPreference(context, pref)
                                            },
                                            label = { Text(pref.label) },
                                            modifier = Modifier.testTag("fx_network_chip_${pref.name.lowercase()}")
                                        )
                                    }
                                }

                                Text(
                                    text = "Bank Forex Markup Fee",
                                    style = MaterialTheme.typography.labelMedium,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                                val feeOptions = listOf(0.0, 1.0, 2.0, 3.5)
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .horizontalScroll(rememberScrollState()),
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    feeOptions.forEach { fee ->
                                        val label = if (fee == 0.0) "0%" else "${fee.toString().removeSuffix(".0")}%"
                                        FilterChip(
                                            selected = kotlin.math.abs(fxBankFee - fee) < 0.05,
                                            onClick = {
                                                performHaptic()
                                                LocalAccountSessionManager.setFxBankFeePercent(context, fee)
                                            },
                                            label = { Text(label) },
                                            modifier = Modifier.testTag("fx_fee_chip_${label.replace("%", "").replace(".", "_")}")
                                        )
                                    }
                                }

                                Text(
                                    text = "Rates are cached per date on device. If offline or a rate is unavailable, the original amount is saved as pending.",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                    }
                }
            }

            // Card 3 of 5: Export All Stored Data (Complete JSON + Raw SMS CSV)
            item {
                Card(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = dimens.horizontalPadding, vertical = 1.5.dp)
                        .testTag("full_data_export_settings_card"),
                    shape = groupedCardShape(index = 2, count = 5),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLow),
                    elevation = CardDefaults.cardElevation(defaultElevation = 0.dp)
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(dimens.cardPadding),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(12.dp),
                            modifier = Modifier.weight(1f)
                        ) {
                            SquircleIconBadge(
                                icon = Icons.Default.Storage,
                                tint = MaterialTheme.colorScheme.tertiary,
                                containerColor = MaterialTheme.colorScheme.tertiaryContainer,
                                contentDescription = "Export All Stored Data"
                            )
                            Column {
                                Text(
                                    text = "Export All Stored Data",
                                    style = MaterialTheme.typography.titleMedium,
                                    fontWeight = FontWeight.Bold
                                )
                                Text(
                                    text = "Every record: transactions, raw SMS, accounts, budgets & rules",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }

                        Spacer(modifier = Modifier.width(8.dp))

                        FilledTonalButton(
                            onClick = {
                                performHaptic()
                                onFullDataExportClick()
                            },
                            shape = RoundedCornerShape(50),
                            modifier = Modifier.testTag("settings_export_all_data_button")
                        ) {
                            Icon(
                                imageVector = Icons.Default.Storage,
                                contentDescription = "Export All Stored Data",
                                modifier = Modifier.size(16.dp)
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Text("All Data")
                        }
                    }
                }
            }

            // Card 4 of 5: Export Transactions (CSV)
            item {
                Card(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = dimens.horizontalPadding, vertical = 1.5.dp)
                        .testTag("export_csv_settings_card"),
                    shape = groupedCardShape(index = 3, count = 5),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLow),
                    elevation = CardDefaults.cardElevation(defaultElevation = 0.dp)
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(dimens.cardPadding),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(12.dp),
                            modifier = Modifier.weight(1f)
                        ) {
                            SquircleIconBadge(
                                icon = Icons.Outlined.Download,
                                tint = MaterialTheme.colorScheme.secondary,
                                containerColor = MaterialTheme.colorScheme.secondaryContainer,
                                contentDescription = "Export CSV"
                            )
                            Column {
                                Text(
                                    text = "Export Transactions (CSV)",
                                    style = MaterialTheme.typography.titleMedium,
                                    fontWeight = FontWeight.Bold
                                )
                                Text(
                                    text = "Includes all fields, notes, refund links & raw SMS by range",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }

                        Spacer(modifier = Modifier.width(8.dp))

                        FilledTonalButton(
                            onClick = {
                                performHaptic()
                                onExportCsvClick()
                            },
                            shape = RoundedCornerShape(50),
                            modifier = Modifier.testTag("settings_export_csv_button")
                        ) {
                            Icon(
                                imageVector = Icons.Default.Download,
                                contentDescription = "Export CSV",
                                modifier = Modifier.size(16.dp)
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Text("CSV")
                        }
                    }
                }
            }

            // Card 5 of 5: Transfer Settings & Rules (New Phone Setup)
            item {
                Card(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = dimens.horizontalPadding, vertical = 1.5.dp)
                        .testTag("settings_rules_backup_card"),
                    shape = groupedCardShape(index = 4, count = 5),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLow),
                    elevation = CardDefaults.cardElevation(defaultElevation = 0.dp)
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(dimens.cardPadding),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(12.dp),
                            modifier = Modifier.weight(1f)
                        ) {
                            SquircleIconBadge(
                                icon = Icons.Default.PhoneAndroid,
                                tint = MaterialTheme.colorScheme.primary,
                                containerColor = MaterialTheme.colorScheme.primaryContainer,
                                contentDescription = "Transfer Settings and Rules"
                            )
                            Column {
                                Text(
                                    text = "Settings & Rules Backup",
                                    style = MaterialTheme.typography.titleMedium,
                                    fontWeight = FontWeight.Bold
                                )
                                Text(
                                    text = "Export or import all settings & rules for another phone",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }

                        Spacer(modifier = Modifier.width(8.dp))

                        FilledTonalButton(
                            onClick = {
                                performHaptic()
                                onSettingsBackupClick()
                            },
                            shape = RoundedCornerShape(50),
                            modifier = Modifier.testTag("settings_transfer_backup_button")
                        ) {
                            Icon(
                                imageVector = Icons.Default.PhoneAndroid,
                                contentDescription = "Transfer Settings and Rules",
                                modifier = Modifier.size(16.dp)
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Text("Backup")
                        }
                    }
                }
            }
        }
    }
}

@Composable
internal fun AdvancedSettingsPage(
    expertFeatureFlags: ExpertFeatureFlagsSettings,
    crashlyticsSettings: CrashlyticsSettings,
    @Suppress("UNUSED_PARAMETER") accountSummaries: List<AccountSpendSummary> = emptyList(),
    @Suppress("UNUSED_PARAMETER") currency: String = "₹",
    creditCardSpendRules: List<CreditCardSpendRule> = emptyList(),
    onOpenSelfHostSetupClick: () -> Unit = {},
    onBackClick: () -> Unit
) {
    val dimens = LocalAppDimens.current
    val context = LocalContext.current
    val performHaptic = rememberAppHapticPerformer()
    val backendState by com.example.data.selfhost.SelfHostFirebaseProvider.backendState.collectAsStateWithLifecycle()

    Column(modifier = Modifier.fillMaxSize()) {
        SettingsCategoryDetailHeader(title = SettingsCategory.ADVANCED.title, onBackClick = onBackClick)
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .testTag("household_tab_list"),
            contentPadding = PaddingValues(top = 6.dp, bottom = 36.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            item {
                Card(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = dimens.horizontalPadding)
                        .animateContentSize(spring(dampingRatio = Spring.DampingRatioNoBouncy, stiffness = Spring.StiffnessMediumLow))
                        .testTag("expert_feature_flag_card"),
                    shape = RoundedCornerShape(24.dp),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLow),
                    elevation = CardDefaults.cardElevation(defaultElevation = 0.dp)
                ) {
                    Column(
                        modifier = Modifier.padding(dimens.cardPadding),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(12.dp),
                                modifier = Modifier.weight(1f)
                            ) {
                                SquircleIconBadge(
                                    icon = Icons.Outlined.Tune,
                                    tint = MaterialTheme.colorScheme.tertiary,
                                    containerColor = MaterialTheme.colorScheme.tertiaryContainer,
                                    contentDescription = "Credit Card Targets & Advanced Mode"
                                )
                                Column {
                                    Text(
                                        text = "Credit Card Spend Targets",
                                        style = MaterialTheme.typography.titleMedium,
                                        fontWeight = FontWeight.Bold
                                    )
                                    Text(
                                        text = "Enable yearly spend targets & custom limits on credit cards in the Accounts page",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                            }

                            M3CheckmarkSwitch(
                                checked = expertFeatureFlags.expertModeEnabled,
                                onCheckedChange = { enabled ->
                                    LocalAccountSessionManager.updateExpertFeatureFlags(
                                        context = context,
                                        newSettings = expertFeatureFlags.copy(expertModeEnabled = enabled)
                                    )
                                },
                                modifier = Modifier.testTag("expert_feature_flag_switch")
                            )
                        }

                        AnimatedVisibility(visible = expertFeatureFlags.expertModeEnabled) {
                            Column(
                                modifier = Modifier.fillMaxWidth(),
                                verticalArrangement = Arrangement.spacedBy(12.dp)
                            ) {
                                ReceiptDashedDividerLine()

                                Surface(
                                    shape = RoundedCornerShape(18.dp),
                                    color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.45f),
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .testTag("cc_targets_enabled_info_card")
                                ) {
                                    Column(
                                        modifier = Modifier.padding(14.dp),
                                        verticalArrangement = Arrangement.spacedBy(4.dp)
                                    ) {
                                        Text(
                                            text = if (creditCardSpendRules.isNotEmpty()) {
                                                "Enabled • ${creditCardSpendRules.size} active rule${if (creditCardSpendRules.size == 1) "" else "s"}"
                                            } else {
                                                "Enabled for Credit Card Accounts"
                                            },
                                            style = MaterialTheme.typography.titleSmall,
                                            fontWeight = FontWeight.Bold,
                                            color = MaterialTheme.colorScheme.onPrimaryContainer
                                        )
                                        Text(
                                            text = "Open the Accounts page and use the Spend Target button on any Credit Card to add or edit recurring yearly targets and custom period limits.",
                                            style = MaterialTheme.typography.bodySmall,
                                            color = MaterialTheme.colorScheme.onPrimaryContainer.copy(alpha = 0.85f)
                                        )
                                    }
                                }

                                Surface(
                                    shape = RoundedCornerShape(18.dp),
                                    color = MaterialTheme.colorScheme.surfaceContainer,
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .testTag("crashlytics_settings_card")
                                ) {
                                    Column(
                                        modifier = Modifier.padding(14.dp),
                                        verticalArrangement = Arrangement.spacedBy(8.dp)
                                    ) {
                                        Row(
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                                        ) {
                                            Icon(
                                                imageVector = Icons.Default.Shield,
                                                contentDescription = "Crashlytics Reporting",
                                                tint = MaterialTheme.colorScheme.tertiary,
                                                modifier = Modifier.size(18.dp)
                                            )
                                            Text(
                                                text = "Crash Analytics",
                                                style = MaterialTheme.typography.titleSmall,
                                                fontWeight = FontWeight.Bold
                                            )
                                        }

                                        Row(
                                            modifier = Modifier.fillMaxWidth(),
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.SpaceBetween
                                        ) {
                                            Row(
                                                verticalAlignment = Alignment.CenterVertically,
                                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                                modifier = Modifier.weight(1f)
                                            ) {
                                                Icon(
                                                    imageVector = Icons.Default.BugReport,
                                                    contentDescription = null,
                                                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                                    modifier = Modifier.size(18.dp)
                                                )
                                                Text(
                                                    text = "Crashlytics Crash Reporting",
                                                    style = MaterialTheme.typography.bodySmall
                                                )
                                            }
                                            M3CheckmarkSwitch(
                                                checked = crashlyticsSettings.crashReportingEnabled,
                                                onCheckedChange = { enabled ->
                                                    LocalAccountSessionManager.updateCrashlyticsSettings(
                                                        context = context,
                                                        newSettings = crashlyticsSettings.copy(crashReportingEnabled = enabled)
                                                    )
                                                },
                                                modifier = Modifier.testTag("crashlytics_enabled_switch")
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }
            // Self-Host Firebase Backend Card (Moved here from Account)
            item {
                val modeTitle = when (backendState.mode) {
                    com.example.data.selfhost.FirebaseBackendMode.IN_APP_CUSTOM -> "In-App Self-Hosted Firebase"
                    com.example.data.selfhost.FirebaseBackendMode.BUILD_TIME_CUSTOM -> "Self-Hosted Build Firebase"
                    com.example.data.selfhost.FirebaseBackendMode.DEFAULT_BUNDLED -> "Default Cloud Firebase"
                }
                Card(
                    onClick = {
                        performHaptic()
                        onOpenSelfHostSetupClick()
                    },
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = dimens.horizontalPadding)
                        .testTag("settings_self_host_firebase_card"),
                    shape = RoundedCornerShape(24.dp),
                    colors = CardDefaults.cardColors(
                        containerColor = if (backendState.isSelfHosted) {
                            MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.65f)
                        } else {
                            MaterialTheme.colorScheme.surfaceContainerLow
                        }
                    ),
                    elevation = CardDefaults.cardElevation(defaultElevation = 0.dp)
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(dimens.cardPadding),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        SquircleIconBadge(
                            icon = Icons.Default.Shield,
                            tint = MaterialTheme.colorScheme.primary,
                            containerColor = MaterialTheme.colorScheme.primaryContainer,
                            contentDescription = "Self-Host Firebase"
                        )
                        Column(
                            modifier = Modifier.weight(1f),
                            verticalArrangement = Arrangement.spacedBy(2.dp)
                        ) {
                            Text(
                                text = "Self-Host Firebase Backend",
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.Bold
                            )
                            Text(
                                text = "$modeTitle · ${backendState.projectId.ifBlank { "default" }} (${backendState.firestoreDatabaseId.ifBlank { "db" }})",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 2,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.KeyboardArrowRight,
                            contentDescription = "Configure Self-Hosting",
                            tint = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }
        }
    }
}

@Composable
internal fun AccountSectionOrderCard(
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val dimens = LocalAppDimens.current
    val density = LocalDensity.current
    val performHaptic = rememberAppHapticPerformer()
    val sectionOrder by LocalAccountSessionManager.accountSectionOrder.collectAsStateWithLifecycle()
    val currentSectionOrder by rememberUpdatedState(sectionOrder)
    val isDefaultOrder = sectionOrder == LocalAccountSessionManager.DEFAULT_ACCOUNT_SECTION_ORDER

    var draggedSection by remember { mutableStateOf<AccountSectionType?>(null) }
    var dragOffsetY by remember { mutableFloatStateOf(0f) }
    var rowHeightsPx by remember { mutableStateOf<Map<AccountSectionType, Int>>(emptyMap()) }
    val rowSpacingPx = with(density) { 6.dp.toPx() }
    val defaultRowHeightPx = with(density) { 56.dp.toPx() }

    Card(
        modifier = modifier
            .fillMaxWidth()
            .testTag("settings_account_section_order_card"),
        shape = RoundedCornerShape(24.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLow),
        elevation = CardDefaults.cardElevation(defaultElevation = 0.dp)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(dimens.cardPadding),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                SquircleIconBadge(
                    icon = Icons.Default.SwapVert,
                    tint = MaterialTheme.colorScheme.primary,
                    containerColor = MaterialTheme.colorScheme.primaryContainer,
                    contentDescription = "Account Section Order"
                )
                Column(
                    modifier = Modifier.weight(1f),
                    verticalArrangement = Arrangement.spacedBy(2.dp)
                ) {
                    Text(
                        text = "Account Section Order",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold
                    )
                    Text(
                        text = "Long-press & drag a section between rows to reorder",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                if (!isDefaultOrder) {
                    TextButton(
                        onClick = {
                            performHaptic()
                            LocalAccountSessionManager.resetAccountSectionOrder(context)
                        },
                        modifier = Modifier.testTag("account_order_reset_button")
                    ) {
                        Text("Reset")
                    }
                }
            }

            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                sectionOrder.forEachIndexed { index, section ->
                    val tagSuffix = section.name.lowercase()
                    val isDragging = draggedSection == section
                    val sectionIcon = when (section) {
                        AccountSectionType.WALLET -> Icons.Default.AccountBalanceWallet
                        AccountSectionType.BANK -> Icons.Default.AccountBalance
                        AccountSectionType.DEBIT_CARD,
                        AccountSectionType.CREDIT_CARD -> Icons.Default.CreditCard
                    }
                    Surface(
                        shape = RoundedCornerShape(16.dp),
                        color = if (isDragging) {
                            MaterialTheme.colorScheme.primaryContainer
                        } else {
                            MaterialTheme.colorScheme.surfaceContainerHigh
                        },
                        border = if (isDragging) {
                            BorderStroke(1.5.dp, MaterialTheme.colorScheme.primary)
                        } else {
                            null
                        },
                        shadowElevation = if (isDragging) 8.dp else 0.dp,
                        modifier = Modifier
                            .fillMaxWidth()
                            .zIndex(if (isDragging) 1f else 0f)
                            .onSizeChanged { size ->
                                if (rowHeightsPx[section] != size.height && size.height > 0) {
                                    rowHeightsPx = rowHeightsPx + (section to size.height)
                                }
                            }
                            .graphicsLayer {
                                if (isDragging) {
                                    translationY = dragOffsetY
                                    scaleX = 1.02f
                                    scaleY = 1.02f
                                }
                            }
                            .pointerInput(section) {
                                detectDragGesturesAfterLongPress(
                                    onDragStart = {
                                        performHaptic()
                                        draggedSection = section
                                        dragOffsetY = 0f
                                    },
                                    onDragEnd = {
                                        draggedSection = null
                                        dragOffsetY = 0f
                                    },
                                    onDragCancel = {
                                        draggedSection = null
                                        dragOffsetY = 0f
                                    },
                                    onDrag = { change, dragAmount ->
                                        change.consume()
                                        dragOffsetY += dragAmount.y
                                        val liveOrder = currentSectionOrder
                                        val currentIdx = liveOrder.indexOf(section)
                                        if (currentIdx == -1) return@detectDragGesturesAfterLongPress

                                        val currentH = (rowHeightsPx[section]?.toFloat() ?: defaultRowHeightPx) + rowSpacingPx
                                        if (dragOffsetY > currentH * 0.55f && currentIdx < liveOrder.lastIndex) {
                                            val neighbor = liveOrder[currentIdx + 1]
                                            val step = (rowHeightsPx[neighbor]?.toFloat() ?: defaultRowHeightPx) + rowSpacingPx
                                            LocalAccountSessionManager.moveAccountSection(context, section, 1)
                                            dragOffsetY -= step
                                            performHaptic()
                                        } else if (dragOffsetY < -currentH * 0.55f && currentIdx > 0) {
                                            val neighbor = liveOrder[currentIdx - 1]
                                            val step = (rowHeightsPx[neighbor]?.toFloat() ?: defaultRowHeightPx) + rowSpacingPx
                                            LocalAccountSessionManager.moveAccountSection(context, section, -1)
                                            dragOffsetY += step
                                            performHaptic()
                                        }
                                    }
                                )
                            }
                            .testTag("account_order_row_$tagSuffix")
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(start = 10.dp, end = 4.dp, top = 4.dp, bottom = 4.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Default.DragIndicator,
                                contentDescription = "Long press and drag to reorder ${section.title}",
                                tint = if (isDragging) {
                                    MaterialTheme.colorScheme.onPrimaryContainer
                                } else {
                                    MaterialTheme.colorScheme.onSurfaceVariant
                                },
                                modifier = Modifier.size(20.dp)
                            )
                            Surface(
                                shape = CircleShape,
                                color = MaterialTheme.colorScheme.primaryContainer,
                                modifier = Modifier.size(26.dp)
                            ) {
                                Box(contentAlignment = Alignment.Center) {
                                    Text(
                                        text = "${index + 1}",
                                        style = MaterialTheme.typography.labelMedium,
                                        fontWeight = FontWeight.Bold,
                                        color = MaterialTheme.colorScheme.onPrimaryContainer
                                    )
                                }
                            }
                            Icon(
                                imageVector = sectionIcon,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.size(20.dp)
                            )
                            Text(
                                text = section.title,
                                style = MaterialTheme.typography.bodyMedium,
                                fontWeight = FontWeight.SemiBold,
                                color = if (isDragging) {
                                    MaterialTheme.colorScheme.onPrimaryContainer
                                } else {
                                    MaterialTheme.colorScheme.onSurface
                                },
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.weight(1f)
                            )
                            IconButton(
                                onClick = {
                                    performHaptic()
                                    LocalAccountSessionManager.moveAccountSection(context, section, -1)
                                },
                                enabled = index > 0,
                                modifier = Modifier.testTag("account_order_move_up_$tagSuffix")
                            ) {
                                Icon(
                                    imageVector = Icons.Default.KeyboardArrowUp,
                                    contentDescription = "Move ${section.title} up"
                                )
                            }
                            IconButton(
                                onClick = {
                                    performHaptic()
                                    LocalAccountSessionManager.moveAccountSection(context, section, 1)
                                },
                                enabled = index < sectionOrder.lastIndex,
                                modifier = Modifier.testTag("account_order_move_down_$tagSuffix")
                            ) {
                                Icon(
                                    imageVector = Icons.Default.KeyboardArrowDown,
                                    contentDescription = "Move ${section.title} down"
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

