package com.example.data.local

import android.content.Context
import android.content.SharedPreferences
import android.os.Build
import com.example.data.model.BillReminder
import com.example.data.model.CategoryBudget
import com.example.data.model.CrashlyticsSettings
import com.example.data.model.CreditCardRuleKind
import com.example.data.model.CreditCardRulePeriod
import com.example.data.model.CreditCardSpendRule
import com.example.data.model.ExpertFeatureFlagsSettings
import com.example.data.model.ExpenseTransaction
import com.example.data.model.FcmPushSettings
import com.example.data.model.FinancialAccount
import com.example.data.model.Household
import com.example.data.model.StabilityDiagnosticEntry
import com.example.data.model.UserProfile
import com.example.data.model.WallpaperColorAccent
import com.example.data.model.WallpaperDensity
import com.example.data.model.WallpaperPatternStyle
import com.example.data.model.WallpaperSettings
import com.example.data.rules.AutoLearningSettings
import com.example.data.rules.LearnedMerchantRule
import com.example.data.rules.MerchantFingerprinter
import com.example.data.sms.SmsCandidate
import com.google.firebase.Timestamp
import com.ritesh.parser.core.TransactionType
import java.util.Calendar
import java.util.Date
import java.util.UUID
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.map
import com.example.ui.theme.AppPrimaryColorOption
import com.example.ui.theme.AppThemeMode
import org.json.JSONArray
import org.json.JSONObject

data class LocalAuthUser(
    val uid: String,
    val username: String,
    val displayName: String,
    val email: String
)

object LocalAccountSessionManager {
    private const val PREFS_NAME = "onefamily_local_auth_prefs"
    private const val KEY_ACTIVE_USER = "active_local_user_json"
    private const val KEY_CREDENTIALS_MAP = "registered_credentials_json"
    private const val KEY_THEME_MODE = "app_theme_mode"
    private const val KEY_PRIMARY_COLOR_OPTION = "app_primary_color_option"
    private const val KEY_CUSTOM_PRIMARY_COLOR_ARGB = "app_custom_primary_color_argb"
    private const val KEY_WALLPAPER_SETTINGS = "wallpaper_settings_json"
    private const val KEY_FCM_SETTINGS = "fcm_push_settings_json"
    private const val KEY_CRASHLYTICS_SETTINGS = "crashlytics_settings_json"
    private const val KEY_EXPERT_FEATURE_FLAGS = "expert_feature_flags_json"
    private const val KEY_STABILITY_DIAGNOSTICS = "stability_diagnostics_json"
    private const val KEY_HOUSEHOLD_FEATURE_ENABLED = "household_feature_enabled"
    private const val KEY_DEFAULT_TRANSACTIONS_TO_FAMILY = "default_transactions_to_family"
    private const val KEY_ACCOUNT_SECTION_ORDER = "account_section_order"
    private const val KEY_CUSTOM_CATEGORIES = "custom_categories_json"
    private const val KEY_CUSTOM_CATEGORY_EMOJIS = "custom_category_emojis_json"
    private const val KEY_AMOLED_DARK_ENABLED = "amoled_dark_enabled"
    private const val KEY_HAPTIC_FEEDBACK_ENABLED = "haptic_feedback_enabled"
    private const val KEY_HIDDEN_VIRTUAL_ACCOUNTS = "hidden_virtual_accounts_json"
    private const val KEY_UNTRACKED_VIRTUAL_ACCOUNTS = "untracked_virtual_accounts_json"
    private const val KEY_DELETED_RESET_KEYS = "deleted_account_reset_keys_json"
    private const val KEY_BILL_REMINDERS = "bill_reminders_json"
    private const val KEY_LEARNED_MERCHANT_RULES = "learned_merchant_rules_json"
    private const val KEY_AUTO_LEARNING_SETTINGS = "auto_learning_settings_json"
    private const val KEY_CREDIT_CARD_SPEND_RULES = "credit_card_spend_rules_json"
    private const val KEY_GITHUB_RELEASE_REPO = "github_release_repo"
    private const val KEY_AUTO_CHECK_UPDATES = "auto_check_updates_enabled"
    private const val KEY_DISMISSED_UPDATE_TAG = "dismissed_update_version_tag"
    private const val KEY_LAST_UPDATE_CHECK_MILLIS = "last_update_check_millis"
    private const val KEY_APP_LOCK_ENABLED = "app_lock_enabled"
    private const val KEY_SHOW_BILL_REMINDERS_SECTION = "show_bill_reminders_section"
    private const val KEY_FX_AUTO_CONVERT_ENABLED = "fx_auto_convert_enabled"
    private const val KEY_FX_NETWORK_PREFERENCE = "fx_network_preference"
    private const val KEY_FX_BANK_FEE_PERCENT = "fx_bank_fee_percent"

    const val DEFAULT_TEST_USERNAME = "test"
    const val DEFAULT_TEST_PASSWORD = "pass"
    const val DEFAULT_TEST_UID = "local_user_test"
    const val DEFAULT_TEST_DISPLAY_NAME = "Mock User"
    const val DEFAULT_TEST_EMAIL = "test@onefamily.local"

    const val DEFAULT_TEST_FAMILY_USERNAME = "family"
    const val DEFAULT_TEST_FAMILY_PASSWORD = "pass"
    const val DEFAULT_TEST_FAMILY_UID = "local_user_test_family"
    const val DEFAULT_TEST_FAMILY_DISPLAY_NAME = "Priya (Family)"
    const val DEFAULT_TEST_FAMILY_EMAIL = "family@onefamily.local"

    const val DEFAULT_TEST_HOUSEHOLD_ID = "local_household_test"

    fun isBuiltInTestUid(uid: String): Boolean =
        uid == DEFAULT_TEST_UID || uid == DEFAULT_TEST_FAMILY_UID

    fun isBuiltInTestUsername(username: String): Boolean {
        val norm = username.trim().lowercase()
        return norm == DEFAULT_TEST_USERNAME || norm == DEFAULT_TEST_FAMILY_USERNAME
    }

    fun builtInTestPrimaryUser(): LocalAuthUser = LocalAuthUser(
        uid = DEFAULT_TEST_UID,
        username = DEFAULT_TEST_USERNAME,
        displayName = DEFAULT_TEST_DISPLAY_NAME,
        email = DEFAULT_TEST_EMAIL
    )

    fun builtInTestFamilyUser(): LocalAuthUser = LocalAuthUser(
        uid = DEFAULT_TEST_FAMILY_UID,
        username = DEFAULT_TEST_FAMILY_USERNAME,
        displayName = DEFAULT_TEST_FAMILY_DISPLAY_NAME,
        email = DEFAULT_TEST_FAMILY_EMAIL
    )

    private val _activeUser = MutableStateFlow<LocalAuthUser?>(null)
    val activeUser: StateFlow<LocalAuthUser?> = _activeUser.asStateFlow()

    private val _themeMode = MutableStateFlow(AppThemeMode.SYSTEM)
    val themeMode: StateFlow<AppThemeMode> = _themeMode.asStateFlow()

    private val _primaryColorOption = MutableStateFlow(AppPrimaryColorOption.KIWI_GREEN)
    val primaryColorOption: StateFlow<AppPrimaryColorOption> = _primaryColorOption.asStateFlow()

    private val _customPrimaryColorArgb = MutableStateFlow(0xFF65A30DL)
    val customPrimaryColorArgb: StateFlow<Long> = _customPrimaryColorArgb.asStateFlow()

    private val _wallpaperSettings = MutableStateFlow(WallpaperSettings())
    val wallpaperSettings: StateFlow<WallpaperSettings> = _wallpaperSettings.asStateFlow()

    private val _fcmPushSettings = MutableStateFlow(FcmPushSettings())
    val fcmPushSettings: StateFlow<FcmPushSettings> = _fcmPushSettings.asStateFlow()

    private val _crashlyticsSettings = MutableStateFlow(CrashlyticsSettings())
    val crashlyticsSettings: StateFlow<CrashlyticsSettings> = _crashlyticsSettings.asStateFlow()

    private val _expertFeatureFlags = MutableStateFlow(ExpertFeatureFlagsSettings())
    val expertFeatureFlags: StateFlow<ExpertFeatureFlagsSettings> = _expertFeatureFlags.asStateFlow()

    private val _stabilityDiagnostics = MutableStateFlow<List<StabilityDiagnosticEntry>>(emptyList())
    val stabilityDiagnostics: StateFlow<List<StabilityDiagnosticEntry>> = _stabilityDiagnostics.asStateFlow()

    private val _householdFeatureEnabled = MutableStateFlow(false)
    val householdFeatureEnabled: StateFlow<Boolean> = _householdFeatureEnabled.asStateFlow()

    private val _defaultTransactionsToFamily = MutableStateFlow(true)
    val defaultTransactionsToFamily: StateFlow<Boolean> = _defaultTransactionsToFamily.asStateFlow()

    val DEFAULT_ACCOUNT_SECTION_ORDER: List<com.example.data.model.AccountSectionType> = listOf(
        com.example.data.model.AccountSectionType.WALLET,
        com.example.data.model.AccountSectionType.BANK,
        com.example.data.model.AccountSectionType.DEBIT_CARD,
        com.example.data.model.AccountSectionType.CREDIT_CARD
    )

    private val _accountSectionOrder = MutableStateFlow(DEFAULT_ACCOUNT_SECTION_ORDER)
    val accountSectionOrder: StateFlow<List<com.example.data.model.AccountSectionType>> =
        _accountSectionOrder.asStateFlow()

    private val _customCategories = MutableStateFlow<List<String>>(emptyList())
    val customCategories: StateFlow<List<String>> = _customCategories.asStateFlow()

    private val _customCategoryEmojis = MutableStateFlow<Map<String, String>>(emptyMap())
    val customCategoryEmojis: StateFlow<Map<String, String>> = _customCategoryEmojis.asStateFlow()

    private val _amoledDarkEnabled = MutableStateFlow(false)
    val amoledDarkEnabled: StateFlow<Boolean> = _amoledDarkEnabled.asStateFlow()

    private val _hapticFeedbackEnabled = MutableStateFlow(true)
    val hapticFeedbackEnabled: StateFlow<Boolean> = _hapticFeedbackEnabled.asStateFlow()

    private val _hiddenVirtualAccountIds = MutableStateFlow<Set<String>>(emptySet())
    val hiddenVirtualAccountIds: StateFlow<Set<String>> = _hiddenVirtualAccountIds.asStateFlow()

    private val _untrackedVirtualAccountIds = MutableStateFlow<Set<String>>(emptySet())
    val untrackedVirtualAccountIds: StateFlow<Set<String>> = _untrackedVirtualAccountIds.asStateFlow()

    private val _billReminders = MutableStateFlow<List<BillReminder>>(emptyList())
    val billReminders: StateFlow<List<BillReminder>> = _billReminders.asStateFlow()

    private val _learnedMerchantRules = MutableStateFlow<List<LearnedMerchantRule>>(emptyList())
    val learnedMerchantRules: StateFlow<List<LearnedMerchantRule>> = _learnedMerchantRules.asStateFlow()

    private val _autoLearningSettings = MutableStateFlow(AutoLearningSettings())
    val autoLearningSettings: StateFlow<AutoLearningSettings> = _autoLearningSettings.asStateFlow()

    private val _creditCardSpendRules = MutableStateFlow<List<CreditCardSpendRule>>(emptyList())
    val creditCardSpendRules: StateFlow<List<CreditCardSpendRule>> = _creditCardSpendRules.asStateFlow()

    private val _githubReleaseRepo = MutableStateFlow(
        com.example.data.update.GithubReleaseChecker.normalizeRepoSlug(com.example.BuildConfig.GITHUB_RELEASE_REPO).orEmpty()
    )
    val githubReleaseRepo: StateFlow<String> = _githubReleaseRepo.asStateFlow()

    private val _autoCheckUpdatesEnabled = MutableStateFlow(true)
    val autoCheckUpdatesEnabled: StateFlow<Boolean> = _autoCheckUpdatesEnabled.asStateFlow()

    private val _dismissedUpdateVersionTag = MutableStateFlow("")
    val dismissedUpdateVersionTag: StateFlow<String> = _dismissedUpdateVersionTag.asStateFlow()

    private val _lastUpdateCheckMillis = MutableStateFlow(0L)
    val lastUpdateCheckMillis: StateFlow<Long> = _lastUpdateCheckMillis.asStateFlow()

    private val _appLockEnabled = MutableStateFlow(false)
    val appLockEnabled: StateFlow<Boolean> = _appLockEnabled.asStateFlow()

    private val _showBillRemindersSection = MutableStateFlow(true)
    val showBillRemindersSection: StateFlow<Boolean> = _showBillRemindersSection.asStateFlow()

    private val _fxAutoConvertEnabled = MutableStateFlow(true)
    val fxAutoConvertEnabled: StateFlow<Boolean> = _fxAutoConvertEnabled.asStateFlow()

    private val _fxNetworkPreference = MutableStateFlow(com.example.data.currency.FxNetworkPreference.AUTO)
    val fxNetworkPreference: StateFlow<com.example.data.currency.FxNetworkPreference> = _fxNetworkPreference.asStateFlow()

    private val _fxBankFeePercent = MutableStateFlow(0.0)
    val fxBankFeePercent: StateFlow<Double> = _fxBankFeePercent.asStateFlow()

    private var initialized = false
    private var uncaughtHandlerInstalled = false

    fun isInitialized(): Boolean = initialized

    fun ensureInitialized(context: Context) {
        val prefs = prefs(context)
        seedBuiltInTestAccount(prefs)
        LocalAccountDataStore.ensureInitialized(context)
        installCrashlyticsUncaughtHandlerIfNeeded(context.applicationContext)
        if (initialized) return
        synchronized(this) {
            if (initialized) return
            val savedJson = prefs.getString(KEY_ACTIVE_USER, null)
            if (!savedJson.isNullOrBlank()) {
                _activeUser.value = parseUserJson(savedJson)
            }
            val savedTheme = prefs.getString(KEY_THEME_MODE, AppThemeMode.SYSTEM.name)
            _themeMode.value = runCatching { AppThemeMode.valueOf(savedTheme ?: "SYSTEM") }
                .getOrDefault(AppThemeMode.SYSTEM)
            val savedPrimaryOption = prefs.getString(KEY_PRIMARY_COLOR_OPTION, AppPrimaryColorOption.KIWI_GREEN.name)
            _primaryColorOption.value = runCatching {
                AppPrimaryColorOption.valueOf(savedPrimaryOption ?: AppPrimaryColorOption.KIWI_GREEN.name)
            }.getOrDefault(AppPrimaryColorOption.KIWI_GREEN)
            _customPrimaryColorArgb.value = prefs.getLong(KEY_CUSTOM_PRIMARY_COLOR_ARGB, 0xFF65A30DL)
            _wallpaperSettings.value = decodeWallpaperSettings(prefs.getString(KEY_WALLPAPER_SETTINGS, null))
            _fcmPushSettings.value = decodeFcmSettings(prefs.getString(KEY_FCM_SETTINGS, null))
            _crashlyticsSettings.value = decodeCrashlyticsSettings(prefs.getString(KEY_CRASHLYTICS_SETTINGS, null))
            _expertFeatureFlags.value = decodeExpertFeatureFlags(prefs.getString(KEY_EXPERT_FEATURE_FLAGS, null))
            _stabilityDiagnostics.value = decodeStabilityDiagnostics(prefs.getString(KEY_STABILITY_DIAGNOSTICS, null))
                .ifEmpty { seedInitialStabilityBreadcrumbs() }
            _householdFeatureEnabled.value = prefs.getBoolean(KEY_HOUSEHOLD_FEATURE_ENABLED, false)
            _defaultTransactionsToFamily.value = prefs.getBoolean(KEY_DEFAULT_TRANSACTIONS_TO_FAMILY, true)
            _accountSectionOrder.value = decodeAccountSectionOrder(prefs.getString(KEY_ACCOUNT_SECTION_ORDER, null))
            _customCategories.value = decodeCustomCategories(prefs.getString(KEY_CUSTOM_CATEGORIES, null))
            _customCategoryEmojis.value = decodeCustomCategoryEmojis(prefs.getString(KEY_CUSTOM_CATEGORY_EMOJIS, null))
            _amoledDarkEnabled.value = prefs.getBoolean(KEY_AMOLED_DARK_ENABLED, false)
            _hapticFeedbackEnabled.value = prefs.getBoolean(KEY_HAPTIC_FEEDBACK_ENABLED, true)
            _showBillRemindersSection.value = prefs.getBoolean(KEY_SHOW_BILL_REMINDERS_SECTION, true)
            _fxAutoConvertEnabled.value = prefs.getBoolean(KEY_FX_AUTO_CONVERT_ENABLED, true)
            _fxNetworkPreference.value = com.example.data.currency.FxNetworkPreference.fromRaw(
                prefs.getString(KEY_FX_NETWORK_PREFERENCE, null)
            )
            _fxBankFeePercent.value = prefs.getFloat(KEY_FX_BANK_FEE_PERCENT, 0f).toDouble().coerceIn(0.0, 15.0)
            _hiddenVirtualAccountIds.value = decodeStringSet(prefs.getString(KEY_HIDDEN_VIRTUAL_ACCOUNTS, null))
            _untrackedVirtualAccountIds.value = decodeStringSet(prefs.getString(KEY_UNTRACKED_VIRTUAL_ACCOUNTS, null))
            _billReminders.value = decodeBillReminders(prefs.getString(KEY_BILL_REMINDERS, null))
            _learnedMerchantRules.value = decodeLearnedMerchantRules(prefs.getString(KEY_LEARNED_MERCHANT_RULES, null))
            _autoLearningSettings.value = decodeAutoLearningSettings(prefs.getString(KEY_AUTO_LEARNING_SETTINGS, null))
            _creditCardSpendRules.value = decodeCreditCardSpendRules(prefs.getString(KEY_CREDIT_CARD_SPEND_RULES, null))
            val buildDefaultRepo = com.example.data.update.GithubReleaseChecker
                .normalizeRepoSlug(com.example.BuildConfig.GITHUB_RELEASE_REPO)
                .orEmpty()
            val storedRepo = if (prefs.contains(KEY_GITHUB_RELEASE_REPO)) {
                prefs.getString(KEY_GITHUB_RELEASE_REPO, "").orEmpty()
            } else {
                buildDefaultRepo
            }
            _githubReleaseRepo.value = storedRepo.ifBlank {
                if (!prefs.contains(KEY_GITHUB_RELEASE_REPO)) buildDefaultRepo else ""
            }
            _autoCheckUpdatesEnabled.value = prefs.getBoolean(KEY_AUTO_CHECK_UPDATES, true)
            _dismissedUpdateVersionTag.value = prefs.getString(KEY_DISMISSED_UPDATE_TAG, "").orEmpty()
            _lastUpdateCheckMillis.value = prefs.getLong(KEY_LAST_UPDATE_CHECK_MILLIS, 0L)
            _appLockEnabled.value = prefs.getBoolean(KEY_APP_LOCK_ENABLED, false)
            initialized = true

            // Auto-upgrade any already signed-in built-in mock user session so Mock Family data appears immediately
            _activeUser.value?.let { active ->
                if (isBuiltInTestUid(active.uid)) {
                    if (!_householdFeatureEnabled.value && !prefs.contains(KEY_HOUSEHOLD_FEATURE_ENABLED)) {
                        _householdFeatureEnabled.value = true
                        prefs.edit().putBoolean(KEY_HOUSEHOLD_FEATURE_ENABLED, true).apply()
                    }
                    LocalAccountDataStore.ensureDefaultDataForUser(context, active)
                }
            }
        }
    }

    fun learnCategoryRule(
        context: Context?,
        rawTitle: String,
        category: String
    ): LearnedMerchantRule? {
        if (context != null) ensureInitialized(context)
        val key = MerchantFingerprinter.normalizeMerchantKey(rawTitle)
        if (MerchantFingerprinter.isGenericMerchantKey(key)) return null
        val normalizedCat = com.example.data.model.ExpenseCategories.normalizeCategory(category)
        if (normalizedCat.equals("Unknown", ignoreCase = true)) return null
        val tokens = MerchantFingerprinter.extractSignificantTokens(rawTitle)
        val now = System.currentTimeMillis()
        val existing = _learnedMerchantRules.value.firstOrNull { it.merchantKey.equals(key, ignoreCase = true) }
        val updatedRule = if (existing != null) {
            existing.copy(
                matchTokens = (existing.matchTokens + tokens).distinct().take(6),
                sampleTitle = rawTitle.trim().take(120).ifBlank { existing.sampleTitle },
                learnedCategory = normalizedCat,
                isEnabled = true,
                updatedAtMillis = now
            )
        } else {
            LearnedMerchantRule(
                id = "rule_${UUID.randomUUID().toString().take(10)}",
                merchantKey = key,
                matchTokens = tokens,
                displayName = MerchantFingerprinter.displayLabel(rawTitle),
                sampleTitle = rawTitle.trim().take(120),
                learnedCategory = normalizedCat,
                autoExclude = false,
                explicitExcludeOverride = false,
                isEnabled = true,
                isUserCreated = false,
                hitCount = 0,
                updatedAtMillis = now
            )
        }
        val nextList = (_learnedMerchantRules.value.filterNot { it.id == updatedRule.id } + updatedRule)
            .sortedByDescending { it.updatedAtMillis }
        _learnedMerchantRules.value = nextList
        if (context != null) saveLearnedMerchantRules(context, nextList)
        return updatedRule
    }

    fun learnExclusionRule(
        context: Context?,
        rawTitle: String,
        excluded: Boolean
    ): LearnedMerchantRule? {
        if (context != null) ensureInitialized(context)
        val key = MerchantFingerprinter.normalizeMerchantKey(rawTitle)
        if (MerchantFingerprinter.isGenericMerchantKey(key)) return null
        val tokens = MerchantFingerprinter.extractSignificantTokens(rawTitle)
        val now = System.currentTimeMillis()
        val existing = _learnedMerchantRules.value.firstOrNull { it.merchantKey.equals(key, ignoreCase = true) }
        val updatedRule = if (existing != null) {
            existing.copy(
                matchTokens = (existing.matchTokens + tokens).distinct().take(6),
                sampleTitle = rawTitle.trim().take(120).ifBlank { existing.sampleTitle },
                autoExclude = excluded,
                explicitExcludeOverride = true,
                isEnabled = true,
                updatedAtMillis = now
            )
        } else {
            LearnedMerchantRule(
                id = "rule_${UUID.randomUUID().toString().take(10)}",
                merchantKey = key,
                matchTokens = tokens,
                displayName = MerchantFingerprinter.displayLabel(rawTitle),
                sampleTitle = rawTitle.trim().take(120),
                learnedCategory = "",
                autoExclude = excluded,
                explicitExcludeOverride = true,
                isEnabled = true,
                isUserCreated = false,
                hitCount = 0,
                updatedAtMillis = now
            )
        }
        val nextList = (_learnedMerchantRules.value.filterNot { it.id == updatedRule.id } + updatedRule)
            .sortedByDescending { it.updatedAtMillis }
        _learnedMerchantRules.value = nextList
        if (context != null) saveLearnedMerchantRules(context, nextList)
        return updatedRule
    }

    fun upsertLearnedRule(context: Context?, rule: LearnedMerchantRule): LearnedMerchantRule? {
        if (context != null) ensureInitialized(context)
        val rawName = rule.displayName.ifBlank { rule.merchantKey }.trim()
        val key = MerchantFingerprinter.normalizeMerchantKey(rawName)
        if (key.length < 2) return null
        val tokens = rule.matchTokens.ifEmpty { MerchantFingerprinter.extractSignificantTokens(rawName) }
        val cleanCategory = rule.learnedCategory.trim().takeIf { it.isNotBlank() }
            ?.let { com.example.data.model.ExpenseCategories.normalizeCategory(it) }
            .orEmpty()
        val finalRule = rule.copy(
            id = rule.id.ifBlank { "rule_${UUID.randomUUID().toString().take(10)}" },
            merchantKey = key,
            matchTokens = tokens,
            displayName = rawName.take(60),
            sampleTitle = rule.sampleTitle.ifBlank { rawName }.take(120),
            learnedCategory = cleanCategory,
            updatedAtMillis = System.currentTimeMillis()
        )
        val nextList = (_learnedMerchantRules.value.filterNot {
            it.id == finalRule.id || it.merchantKey.equals(finalRule.merchantKey, ignoreCase = true)
        } + finalRule).sortedByDescending { it.updatedAtMillis }
        _learnedMerchantRules.value = nextList
        if (context != null) saveLearnedMerchantRules(context, nextList)
        return finalRule
    }

    fun toggleLearnedRuleEnabled(context: Context?, ruleId: String, enabled: Boolean) {
        if (context != null) ensureInitialized(context)
        val nextList = _learnedMerchantRules.value.map { rule ->
            if (rule.id == ruleId) rule.copy(isEnabled = enabled, updatedAtMillis = System.currentTimeMillis()) else rule
        }
        _learnedMerchantRules.value = nextList
        if (context != null) saveLearnedMerchantRules(context, nextList)
    }

    fun deleteLearnedRule(context: Context?, ruleId: String): LearnedMerchantRule? {
        if (context != null) ensureInitialized(context)
        val removed = _learnedMerchantRules.value.firstOrNull { it.id == ruleId } ?: return null
        val nextList = _learnedMerchantRules.value.filterNot { it.id == ruleId }
        _learnedMerchantRules.value = nextList
        if (context != null) saveLearnedMerchantRules(context, nextList)
        return removed
    }

    fun restoreLearnedRule(context: Context?, rule: LearnedMerchantRule) {
        if (context != null) ensureInitialized(context)
        val nextList = (_learnedMerchantRules.value.filterNot { it.id == rule.id } + rule)
            .sortedByDescending { it.updatedAtMillis }
        _learnedMerchantRules.value = nextList
        if (context != null) saveLearnedMerchantRules(context, nextList)
    }

    fun recordRuleHit(context: Context?, ruleId: String) {
        if (ruleId.isBlank()) return
        val current = _learnedMerchantRules.value
        if (current.none { it.id == ruleId }) return
        val nextList = current.map { rule ->
            if (rule.id == ruleId) rule.copy(hitCount = rule.hitCount + 1) else rule
        }
        _learnedMerchantRules.value = nextList
        if (context != null) saveLearnedMerchantRules(context, nextList)
    }

    fun importLearnedMerchantRules(
        context: Context,
        importedRules: List<LearnedMerchantRule>,
        replaceExisting: Boolean
    ): Int {
        ensureInitialized(context)
        val cleanedImported = importedRules
            .filter { it.merchantKey.trim().length >= 2 }
            .distinctBy { it.merchantKey.trim().lowercase() }
        val nextList = if (replaceExisting) {
            cleanedImported
        } else {
            val byKey = LinkedHashMap<String, LearnedMerchantRule>()
            _learnedMerchantRules.value.forEach { existing ->
                byKey[existing.merchantKey.trim().lowercase()] = existing
            }
            cleanedImported.forEach { incoming ->
                byKey[incoming.merchantKey.trim().lowercase()] = incoming
            }
            byKey.values.toList()
        }.sortedByDescending { it.updatedAtMillis }
        _learnedMerchantRules.value = nextList
        saveLearnedMerchantRules(context, nextList)
        return cleanedImported.size
    }

    fun updateAutoLearningSettings(context: Context?, settings: AutoLearningSettings) {
        if (context != null) ensureInitialized(context)
        val normalized = settings.copy(
            customExcludeKeywords = settings.customExcludeKeywords
                .map { it.trim().take(40) }
                .filter { it.length >= 2 }
                .distinctBy { it.lowercase() }
                .take(40),
            dismissedRefundTransactionIds = settings.dismissedRefundTransactionIds
                .filter { it.isNotBlank() }
                .take(250)
                .toSet()
        )
        _autoLearningSettings.value = normalized
        if (context != null) saveAutoLearningSettings(context, normalized)
    }

    fun addCustomExcludeKeyword(context: Context?, keyword: String) {
        val clean = keyword.trim().take(40)
        if (clean.length < 2) return
        val cur = _autoLearningSettings.value
        updateAutoLearningSettings(context, cur.copy(customExcludeKeywords = cur.customExcludeKeywords + clean))
    }

    fun removeCustomExcludeKeyword(context: Context?, keyword: String) {
        val cur = _autoLearningSettings.value
        updateAutoLearningSettings(
            context,
            cur.copy(customExcludeKeywords = cur.customExcludeKeywords.filterNot { it.equals(keyword, ignoreCase = true) })
        )
    }

    fun dismissRefundSuggestion(context: Context?, refundTransactionId: String) {
        if (refundTransactionId.isBlank()) return
        val cur = _autoLearningSettings.value
        updateAutoLearningSettings(
            context,
            cur.copy(dismissedRefundTransactionIds = cur.dismissedRefundTransactionIds + refundTransactionId)
        )
    }

    fun clearDismissedRefundSuggestions(context: Context?) {
        val cur = _autoLearningSettings.value
        updateAutoLearningSettings(context, cur.copy(dismissedRefundTransactionIds = emptySet()))
    }

    private fun saveLearnedMerchantRules(context: Context, items: List<LearnedMerchantRule>) {
        val arr = JSONArray()
        items.forEach { r ->
            arr.put(
                JSONObject().apply {
                    put("id", r.id)
                    put("merchantKey", r.merchantKey)
                    put("matchTokens", JSONArray(r.matchTokens))
                    put("displayName", r.displayName)
                    put("sampleTitle", r.sampleTitle)
                    put("learnedCategory", r.learnedCategory)
                    put("autoExclude", r.autoExclude)
                    put("explicitExcludeOverride", r.explicitExcludeOverride)
                    put("isEnabled", r.isEnabled)
                    put("isUserCreated", r.isUserCreated)
                    put("hitCount", r.hitCount)
                    put("updatedAtMillis", r.updatedAtMillis)
                }
            )
        }
        prefs(context).edit().putString(KEY_LEARNED_MERCHANT_RULES, arr.toString()).apply()
    }

    private fun decodeLearnedMerchantRules(raw: String?): List<LearnedMerchantRule> = runCatching {
        if (raw.isNullOrBlank()) return emptyList()
        val arr = JSONArray(raw)
        buildList {
            for (i in 0 until arr.length()) {
                val o = arr.getJSONObject(i)
                val key = o.optString("merchantKey", "").trim()
                if (key.isNotBlank()) {
                    val tokens = buildList {
                        o.optJSONArray("matchTokens")?.let { a ->
                            for (j in 0 until a.length()) {
                                val t = a.optString(j, "").trim()
                                if (t.isNotBlank()) add(t)
                            }
                        }
                    }
                    add(
                        LearnedMerchantRule(
                            id = o.optString("id", "rule_$i"),
                            merchantKey = key,
                            matchTokens = tokens,
                            displayName = o.optString("displayName", MerchantFingerprinter.displayLabel(key)),
                            sampleTitle = o.optString("sampleTitle", key),
                            learnedCategory = o.optString("learnedCategory", ""),
                            autoExclude = o.optBoolean("autoExclude", false),
                            explicitExcludeOverride = o.optBoolean("explicitExcludeOverride", false),
                            isEnabled = o.optBoolean("isEnabled", true),
                            isUserCreated = o.optBoolean("isUserCreated", false),
                            hitCount = o.optInt("hitCount", 0),
                            updatedAtMillis = o.optLong("updatedAtMillis", System.currentTimeMillis())
                        )
                    )
                }
            }
        }.sortedByDescending { it.updatedAtMillis }
    }.getOrDefault(emptyList())

    private fun saveAutoLearningSettings(context: Context, settings: AutoLearningSettings) {
        val obj = JSONObject().apply {
            put("autoCategorizeEnabled", settings.autoCategorizeEnabled)
            put("autoExcludeMerchantsEnabled", settings.autoExcludeMerchantsEnabled)
            put("autoExcludeSelfTransfersEnabled", settings.autoExcludeSelfTransfersEnabled)
            put("autoExcludeCardBillsEnabled", settings.autoExcludeCardBillsEnabled)
            put("autoExcludeWalletTopUpsEnabled", settings.autoExcludeWalletTopUpsEnabled)
            put("refundSuggestionsEnabled", settings.refundSuggestionsEnabled)
            put("customExcludeKeywords", JSONArray(settings.customExcludeKeywords))
            put("dismissedRefundTransactionIds", JSONArray(settings.dismissedRefundTransactionIds.toList()))
        }
        prefs(context).edit().putString(KEY_AUTO_LEARNING_SETTINGS, obj.toString()).apply()
    }

    private fun decodeAutoLearningSettings(raw: String?): AutoLearningSettings = runCatching {
        if (raw.isNullOrBlank()) return AutoLearningSettings()
        val o = JSONObject(raw)
        val keywords = buildList {
            o.optJSONArray("customExcludeKeywords")?.let { a ->
                for (i in 0 until a.length()) {
                    val kw = a.optString(i, "").trim()
                    if (kw.isNotBlank()) add(kw)
                }
            }
        }
        val dismissed = buildSet {
            o.optJSONArray("dismissedRefundTransactionIds")?.let { a ->
                for (i in 0 until a.length()) {
                    val id = a.optString(i, "").trim()
                    if (id.isNotBlank()) add(id)
                }
            }
        }
        AutoLearningSettings(
            autoCategorizeEnabled = o.optBoolean("autoCategorizeEnabled", true),
            autoExcludeMerchantsEnabled = o.optBoolean("autoExcludeMerchantsEnabled", true),
            autoExcludeSelfTransfersEnabled = o.optBoolean("autoExcludeSelfTransfersEnabled", true),
            autoExcludeCardBillsEnabled = o.optBoolean("autoExcludeCardBillsEnabled", true),
            autoExcludeWalletTopUpsEnabled = o.optBoolean("autoExcludeWalletTopUpsEnabled", true),
            refundSuggestionsEnabled = o.optBoolean("refundSuggestionsEnabled", true),
            customExcludeKeywords = keywords,
            dismissedRefundTransactionIds = dismissed
        )
    }.getOrDefault(AutoLearningSettings())

    fun addOrUpdateBillReminder(context: Context, reminder: BillReminder) {
        ensureInitialized(context)
        val cleanTitle = reminder.title.trim().take(60)
        if (cleanTitle.isBlank()) return
        val id = reminder.id.ifBlank { "bill_${UUID.randomUUID().toString().take(8)}" }
        val normalized = reminder.copy(
            id = id,
            title = cleanTitle,
            merchantName = reminder.merchantName.trim().take(60),
            amount = reminder.amount.coerceAtLeast(0.0),
            dueDayOfMonth = reminder.dueDayOfMonth.coerceIn(1, 31),
            paidCycleKey = reminder.paidCycleKey.trim().take(16),
            linkedTransactionId = reminder.linkedTransactionId.trim().take(128),
            linkedTransactionTitle = reminder.linkedTransactionTitle.trim().take(150),
            linkedTransactionAmount = reminder.linkedTransactionAmount.coerceAtLeast(0.0),
            linkedTransactionDateMillis = reminder.linkedTransactionDateMillis.coerceAtLeast(0L),
            paidAtMillis = reminder.paidAtMillis.coerceAtLeast(0L)
        )
        val existing = _billReminders.value.filterNot { it.id == id }
        val updated = (existing + normalized).sortedBy { it.dueDayOfMonth }
        _billReminders.value = updated
        saveBillReminders(context, updated)
    }

    fun linkTransactionAndMarkBillPaid(
        context: Context,
        reminder: BillReminder,
        transaction: ExpenseTransaction,
        cycleKey: String
    ) {
        addOrUpdateBillReminder(
            context = context,
            reminder = reminder.copy(
                merchantName = reminder.merchantName.ifBlank { transaction.title.trim().take(60) },
                amount = if (reminder.amount > 0.0) reminder.amount else transaction.amount,
                isPaidCurrentCycle = true,
                paidCycleKey = cycleKey,
                linkedTransactionId = transaction.id,
                linkedTransactionTitle = transaction.title.trim().ifBlank { transaction.category }.take(150),
                linkedTransactionAmount = transaction.amount.coerceAtLeast(0.0),
                linkedTransactionDateMillis = transaction.transactionDateMillis.coerceAtLeast(0L),
                paidAtMillis = System.currentTimeMillis()
            )
        )
    }

    fun markBillPaidWithoutTransaction(
        context: Context,
        reminder: BillReminder,
        cycleKey: String
    ) {
        addOrUpdateBillReminder(
            context = context,
            reminder = reminder.copy(
                isPaidCurrentCycle = true,
                paidCycleKey = cycleKey,
                linkedTransactionId = "",
                linkedTransactionTitle = "",
                linkedTransactionAmount = 0.0,
                linkedTransactionDateMillis = 0L,
                paidAtMillis = System.currentTimeMillis()
            )
        )
    }

    fun markBillUnpaid(context: Context, reminderId: String) {
        ensureInitialized(context)
        val target = _billReminders.value.firstOrNull { it.id == reminderId } ?: return
        addOrUpdateBillReminder(
            context = context,
            reminder = target.copy(
                isPaidCurrentCycle = false,
                paidCycleKey = "",
                linkedTransactionId = "",
                linkedTransactionTitle = "",
                linkedTransactionAmount = 0.0,
                linkedTransactionDateMillis = 0L,
                paidAtMillis = 0L
            )
        )
    }

    fun deleteBillReminder(context: Context, reminderId: String) {
        ensureInitialized(context)
        val updated = _billReminders.value.filterNot { it.id == reminderId }
        _billReminders.value = updated
        saveBillReminders(context, updated)
    }

    fun importBillReminders(
        context: Context,
        importedReminders: List<BillReminder>,
        replaceExisting: Boolean
    ): Int {
        ensureInitialized(context)
        val cleaned = importedReminders.filter { it.title.isNotBlank() }
        val updated = if (replaceExisting) {
            cleaned
        } else {
            val byKey = LinkedHashMap<String, BillReminder>()
            _billReminders.value.forEach { r ->
                byKey["${r.title.trim().lowercase()}_${r.dueDayOfMonth}"] = r
            }
            cleaned.forEach { r ->
                byKey["${r.title.trim().lowercase()}_${r.dueDayOfMonth}"] = r
            }
            byKey.values.toList()
        }.sortedBy { it.dueDayOfMonth }
        _billReminders.value = updated
        saveBillReminders(context, updated)
        return cleaned.size
    }

    private fun saveBillReminders(context: Context, items: List<BillReminder>) {
        val arr = JSONArray()
        items.forEach { item ->
            arr.put(
                JSONObject().apply {
                    put("id", item.id)
                    put("title", item.title)
                    put("merchantName", item.merchantName)
                    put("amount", item.amount)
                    put("dueDayOfMonth", item.dueDayOfMonth.coerceIn(1, 31))
                    put("category", item.category)
                    put("accountName", item.accountName)
                    put("isPaidCurrentCycle", item.isPaidCurrentCycle)
                    put("paidCycleKey", item.paidCycleKey)
                    put("linkedTransactionId", item.linkedTransactionId)
                    put("linkedTransactionTitle", item.linkedTransactionTitle)
                    put("linkedTransactionAmount", item.linkedTransactionAmount)
                    put("linkedTransactionDateMillis", item.linkedTransactionDateMillis)
                    put("paidAtMillis", item.paidAtMillis)
                }
            )
        }
        prefs(context).edit().putString(KEY_BILL_REMINDERS, arr.toString()).apply()
    }

    private fun decodeBillReminders(raw: String?): List<BillReminder> = runCatching {
        if (raw.isNullOrBlank()) return emptyList()
        val arr = JSONArray(raw)
        buildList {
            for (i in 0 until arr.length()) {
                val o = arr.getJSONObject(i)
                val title = o.optString("title", "").trim()
                if (title.isNotBlank()) {
                    add(
                        BillReminder(
                            id = o.optString("id", "bill_$i"),
                            title = title,
                            merchantName = o.optString("merchantName", "").trim(),
                            amount = o.optDouble("amount", 0.0).coerceAtLeast(0.0),
                            dueDayOfMonth = o.optInt("dueDayOfMonth", 1).coerceIn(1, 31),
                            category = o.optString("category", "Bills & Utilities"),
                            accountName = o.optString("accountName", ""),
                            isPaidCurrentCycle = o.optBoolean("isPaidCurrentCycle", false),
                            paidCycleKey = o.optString("paidCycleKey", "").trim(),
                            linkedTransactionId = o.optString("linkedTransactionId", "").trim(),
                            linkedTransactionTitle = o.optString("linkedTransactionTitle", "").trim(),
                            linkedTransactionAmount = o.optDouble("linkedTransactionAmount", 0.0).coerceAtLeast(0.0),
                            linkedTransactionDateMillis = o.optLong("linkedTransactionDateMillis", 0L).coerceAtLeast(0L),
                            paidAtMillis = o.optLong("paidAtMillis", 0L).coerceAtLeast(0L)
                        )
                    )
                }
            }
        }
    }.getOrDefault(emptyList())

    fun upsertCreditCardSpendRule(context: Context?, rule: CreditCardSpendRule): CreditCardSpendRule? {
        if (context != null) ensureInitialized(context)
        if (rule.amount <= 0.0) return null
        val id = rule.id.ifBlank { "ccrule_${UUID.randomUUID().toString().take(10)}" }
        val normalized = rule.copy(
            id = id,
            accountId = rule.accountId.trim().take(128),
            accountName = rule.accountName.trim().take(100),
            label = rule.label.trim().take(80),
            amount = rule.amount.coerceAtLeast(0.0),
            startYear = rule.startYear.coerceIn(2000, 2100),
            startMonth = rule.startMonth.coerceIn(0, 12),
            startDay = rule.startDay.coerceIn(1, 31),
            quarter = rule.quarter.coerceIn(0, 4),
            durationMonths = rule.durationMonths.coerceIn(1, 24)
        )
        val updated = (_creditCardSpendRules.value.filterNot { it.id == id } + normalized)
        _creditCardSpendRules.value = updated
        if (context != null) saveCreditCardSpendRules(context, updated)
        return normalized
    }

    fun deleteCreditCardSpendRule(context: Context?, ruleId: String) {
        if (context != null) ensureInitialized(context)
        val updated = _creditCardSpendRules.value.filterNot { it.id == ruleId }
        _creditCardSpendRules.value = updated
        if (context != null) saveCreditCardSpendRules(context, updated)
    }

    fun toggleCreditCardSpendRuleEnabled(context: Context?, ruleId: String, enabled: Boolean) {
        if (context != null) ensureInitialized(context)
        val updated = _creditCardSpendRules.value.map { r ->
            if (r.id == ruleId) r.copy(isEnabled = enabled) else r
        }
        _creditCardSpendRules.value = updated
        if (context != null) saveCreditCardSpendRules(context, updated)
    }

    private fun saveCreditCardSpendRules(context: Context, items: List<CreditCardSpendRule>) {
        val arr = JSONArray()
        items.forEach { item ->
            arr.put(
                JSONObject().apply {
                    put("id", item.id)
                    put("accountId", item.accountId)
                    put("accountName", item.accountName)
                    put("label", item.label)
                    put("kind", item.kind.name)
                    put("amount", item.amount)
                    put("period", item.period.name)
                    put("startYear", item.startYear)
                    put("startMonth", item.startMonth)
                    put("startDay", item.startDay)
                    put("quarter", item.quarter)
                    put("durationMonths", item.durationMonths)
                    put("customStartMillis", item.customStartMillis)
                    put("customEndMillis", item.customEndMillis)
                    put("recurringYearly", item.recurringYearly)
                    put("isEnabled", item.isEnabled)
                }
            )
        }
        prefs(context).edit().putString(KEY_CREDIT_CARD_SPEND_RULES, arr.toString()).apply()
    }

    private fun decodeCreditCardSpendRules(raw: String?): List<CreditCardSpendRule> = runCatching {
        if (raw.isNullOrBlank()) return emptyList()
        val arr = JSONArray(raw)
        val fallbackYear = Calendar.getInstance().get(Calendar.YEAR)
        buildList {
            for (i in 0 until arr.length()) {
                val o = arr.getJSONObject(i)
                val amt = o.optDouble("amount", 0.0)
                if (amt > 0.0) {
                    add(
                        CreditCardSpendRule(
                            id = o.optString("id", "ccrule_$i"),
                            accountId = o.optString("accountId", ""),
                            accountName = o.optString("accountName", ""),
                            label = o.optString("label", ""),
                            kind = CreditCardRuleKind.fromRaw(o.optString("kind", "SPEND_TARGET")),
                            amount = amt,
                            period = CreditCardRulePeriod.fromRaw(o.optString("period", "YEARLY")),
                            startYear = o.optInt("startYear", fallbackYear).coerceIn(2000, 2100),
                            startMonth = o.optInt("startMonth", 1).coerceIn(0, 12),
                            startDay = o.optInt("startDay", 1).coerceIn(1, 31),
                            quarter = o.optInt("quarter", 0).coerceIn(0, 4),
                            durationMonths = o.optInt("durationMonths", 12).coerceIn(1, 24),
                            customStartMillis = o.optLong("customStartMillis", 0L),
                            customEndMillis = o.optLong("customEndMillis", 0L),
                            recurringYearly = o.optBoolean("recurringYearly", true),
                            isEnabled = o.optBoolean("isEnabled", true)
                        )
                    )
                }
            }
        }
    }.getOrDefault(emptyList())

    fun setVirtualAccountHidden(context: Context, virtualId: String, hidden: Boolean) {
        if (virtualId.isBlank()) return
        ensureInitialized(context)
        val updated = if (hidden) {
            _hiddenVirtualAccountIds.value + virtualId
        } else {
            _hiddenVirtualAccountIds.value - virtualId
        }
        _hiddenVirtualAccountIds.value = updated
        saveStringSet(context, KEY_HIDDEN_VIRTUAL_ACCOUNTS, updated)
    }

    fun setVirtualAccountUntracked(context: Context, virtualId: String, untracked: Boolean) {
        if (virtualId.isBlank()) return
        ensureInitialized(context)
        val updated = if (untracked) {
            _untrackedVirtualAccountIds.value + virtualId
        } else {
            _untrackedVirtualAccountIds.value - virtualId
        }
        _untrackedVirtualAccountIds.value = updated
        saveStringSet(context, KEY_UNTRACKED_VIRTUAL_ACCOUNTS, updated)
        if (untracked && virtualId in _hiddenVirtualAccountIds.value) {
            val cleanedHidden = _hiddenVirtualAccountIds.value - virtualId
            _hiddenVirtualAccountIds.value = cleanedHidden
            saveStringSet(context, KEY_HIDDEN_VIRTUAL_ACCOUNTS, cleanedHidden)
        }
    }

    private fun saveStringSet(context: Context, key: String, items: Set<String>) {
        val arr = JSONArray()
        items.forEach { arr.put(it) }
        prefs(context).edit().putString(key, arr.toString()).apply()
    }

    private fun decodeStringSet(raw: String?): Set<String> = runCatching {
        if (raw.isNullOrBlank()) return emptySet()
        val arr = JSONArray(raw)
        buildSet {
            for (i in 0 until arr.length()) {
                val item = arr.optString(i, "").trim()
                if (item.isNotBlank()) add(item)
            }
        }
    }.getOrDefault(emptySet())

    fun setHouseholdFeatureEnabled(context: Context, enabled: Boolean) {
        ensureInitialized(context)
        _householdFeatureEnabled.value = enabled
        prefs(context).edit().putBoolean(KEY_HOUSEHOLD_FEATURE_ENABLED, enabled).apply()
    }

    fun setDefaultTransactionsToFamily(context: Context, enabled: Boolean) {
        ensureInitialized(context)
        _defaultTransactionsToFamily.value = enabled
        prefs(context).edit().putBoolean(KEY_DEFAULT_TRANSACTIONS_TO_FAMILY, enabled).apply()
    }

    fun normalizeAccountSectionOrder(
        raw: List<com.example.data.model.AccountSectionType>
    ): List<com.example.data.model.AccountSectionType> {
        val unique = raw.distinct()
        val missing = DEFAULT_ACCOUNT_SECTION_ORDER.filterNot { it in unique }
        return unique + missing
    }

    private fun decodeAccountSectionOrder(raw: String?): List<com.example.data.model.AccountSectionType> {
        if (raw.isNullOrBlank()) return DEFAULT_ACCOUNT_SECTION_ORDER
        val parsed = raw.split(",")
            .mapNotNull { token ->
                val trimmed = token.trim()
                com.example.data.model.AccountSectionType.entries.firstOrNull {
                    it.name.equals(trimmed, ignoreCase = true)
                }
            }
        return normalizeAccountSectionOrder(parsed)
    }

    fun setAccountSectionOrder(
        context: Context,
        order: List<com.example.data.model.AccountSectionType>
    ) {
        ensureInitialized(context)
        val normalized = normalizeAccountSectionOrder(order)
        _accountSectionOrder.value = normalized
        prefs(context).edit()
            .putString(KEY_ACCOUNT_SECTION_ORDER, normalized.joinToString(",") { it.name })
            .apply()
    }

    fun moveAccountSection(
        context: Context,
        section: com.example.data.model.AccountSectionType,
        delta: Int
    ) {
        ensureInitialized(context)
        val current = _accountSectionOrder.value.toMutableList()
        val index = current.indexOf(section)
        if (index == -1) return
        val targetIndex = (index + delta).coerceIn(0, current.lastIndex)
        if (targetIndex == index) return
        current.removeAt(index)
        current.add(targetIndex, section)
        setAccountSectionOrder(context, current)
    }

    fun resetAccountSectionOrder(context: Context) {
        setAccountSectionOrder(context, DEFAULT_ACCOUNT_SECTION_ORDER)
    }

    fun setAmoledDarkEnabled(context: Context, enabled: Boolean) {
        ensureInitialized(context)
        _amoledDarkEnabled.value = enabled
        prefs(context).edit().putBoolean(KEY_AMOLED_DARK_ENABLED, enabled).apply()
    }

    fun setHapticFeedbackEnabled(context: Context, enabled: Boolean) {
        ensureInitialized(context)
        _hapticFeedbackEnabled.value = enabled
        prefs(context).edit().putBoolean(KEY_HAPTIC_FEEDBACK_ENABLED, enabled).apply()
    }

    fun setAppLockEnabled(context: Context, enabled: Boolean) {
        ensureInitialized(context)
        _appLockEnabled.value = enabled
        prefs(context).edit().putBoolean(KEY_APP_LOCK_ENABLED, enabled).apply()
    }

    fun setShowBillRemindersSection(context: Context, enabled: Boolean) {
        ensureInitialized(context)
        _showBillRemindersSection.value = enabled
        prefs(context).edit().putBoolean(KEY_SHOW_BILL_REMINDERS_SECTION, enabled).apply()
    }

    fun setFxAutoConvertEnabled(context: Context, enabled: Boolean) {
        ensureInitialized(context)
        _fxAutoConvertEnabled.value = enabled
        prefs(context).edit().putBoolean(KEY_FX_AUTO_CONVERT_ENABLED, enabled).apply()
    }

    fun setFxNetworkPreference(context: Context, preference: com.example.data.currency.FxNetworkPreference) {
        ensureInitialized(context)
        _fxNetworkPreference.value = preference
        prefs(context).edit().putString(KEY_FX_NETWORK_PREFERENCE, preference.name).apply()
    }

    fun setFxBankFeePercent(context: Context, feePercent: Double) {
        ensureInitialized(context)
        val clamped = feePercent.coerceIn(0.0, 15.0)
        _fxBankFeePercent.value = clamped
        prefs(context).edit().putFloat(KEY_FX_BANK_FEE_PERCENT, clamped.toFloat()).apply()
    }

    fun setGithubReleaseRepo(context: Context, repoInput: String): String {
        ensureInitialized(context)
        val normalized = if (repoInput.isBlank()) {
            ""
        } else {
            com.example.data.update.GithubReleaseChecker.normalizeRepoSlug(repoInput).orEmpty()
        }
        _githubReleaseRepo.value = normalized
        prefs(context).edit().putString(KEY_GITHUB_RELEASE_REPO, normalized).apply()
        return normalized
    }

    fun setAutoCheckUpdatesEnabled(context: Context, enabled: Boolean) {
        ensureInitialized(context)
        _autoCheckUpdatesEnabled.value = enabled
        prefs(context).edit().putBoolean(KEY_AUTO_CHECK_UPDATES, enabled).apply()
    }

    fun setDismissedUpdateVersionTag(context: Context, tagName: String) {
        ensureInitialized(context)
        val cleanTag = tagName.trim()
        _dismissedUpdateVersionTag.value = cleanTag
        prefs(context).edit().putString(KEY_DISMISSED_UPDATE_TAG, cleanTag).apply()
    }

    fun setLastUpdateCheckMillis(context: Context, timestampMillis: Long) {
        ensureInitialized(context)
        _lastUpdateCheckMillis.value = timestampMillis
        prefs(context).edit().putLong(KEY_LAST_UPDATE_CHECK_MILLIS, timestampMillis).apply()
    }

    fun extractFirstEmojiCluster(raw: String): String {
        val trimmed = raw.trim()
        if (trimmed.isBlank()) return ""
        val iterator = java.text.BreakIterator.getCharacterInstance()
        iterator.setText(trimmed)
        val start = iterator.first()
        val end = iterator.next()
        return if (start != java.text.BreakIterator.DONE && end != java.text.BreakIterator.DONE && end > start) {
            trimmed.substring(start, end)
        } else {
            trimmed.take(2)
        }
    }

    fun emojiForCategory(category: String): String? {
        val key = category.trim().lowercase()
        if (key.isBlank()) return null
        return _customCategoryEmojis.value[key]?.takeIf { it.isNotBlank() }
    }

    fun addCustomCategory(context: Context?, rawCategory: String, emoji: String = "") {
        val cleaned = rawCategory.trim()
        if (cleaned.length < 2) return
        if (context != null) ensureInitialized(context)
        val updated = (_customCategories.value + cleaned)
            .filter { it.isNotBlank() }
            .distinctBy { it.lowercase() }
        _customCategories.value = updated

        val cleanEmoji = extractFirstEmojiCluster(emoji)
        val updatedEmojis = if (cleanEmoji.isNotBlank()) {
            _customCategoryEmojis.value + (cleaned.lowercase() to cleanEmoji)
        } else {
            _customCategoryEmojis.value
        }
        if (cleanEmoji.isNotBlank()) {
            _customCategoryEmojis.value = updatedEmojis
        }

        if (context != null) {
            val arr = JSONArray()
            updated.forEach { arr.put(it) }
            val editor = prefs(context).edit().putString(KEY_CUSTOM_CATEGORIES, arr.toString())
            if (cleanEmoji.isNotBlank()) {
                val obj = JSONObject()
                updatedEmojis.forEach { (k, v) -> obj.put(k, v) }
                editor.putString(KEY_CUSTOM_CATEGORY_EMOJIS, obj.toString())
            }
            editor.apply()
        }
    }

    fun importCustomCategoriesAndEmojis(
        context: Context,
        categories: List<String>,
        emojis: Map<String, String>
    ): Int {
        ensureInitialized(context)
        val mergedCategories = (_customCategories.value + categories)
            .map { it.trim() }
            .filter { it.length >= 2 }
            .distinctBy { it.lowercase() }
        val mergedEmojis = buildMap {
            putAll(_customCategoryEmojis.value)
            emojis.forEach { (k, v) ->
                val cleanKey = k.trim().lowercase()
                val cleanVal = extractFirstEmojiCluster(v)
                if (cleanKey.isNotBlank() && cleanVal.isNotBlank()) {
                    put(cleanKey, cleanVal)
                }
            }
        }
        _customCategories.value = mergedCategories
        _customCategoryEmojis.value = mergedEmojis

        val arr = JSONArray()
        mergedCategories.forEach { arr.put(it) }
        val obj = JSONObject()
        mergedEmojis.forEach { (k, v) -> obj.put(k, v) }
        prefs(context).edit()
            .putString(KEY_CUSTOM_CATEGORIES, arr.toString())
            .putString(KEY_CUSTOM_CATEGORY_EMOJIS, obj.toString())
            .apply()
        return categories.size
    }

    private fun decodeCustomCategories(raw: String?): List<String> = runCatching {
        if (raw.isNullOrBlank()) return emptyList()
        val arr = JSONArray(raw)
        buildList {
            for (i in 0 until arr.length()) {
                val item = arr.optString(i, "").trim()
                if (item.isNotBlank()) add(item)
            }
        }.distinctBy { it.lowercase() }
    }.getOrDefault(emptyList())

    private fun decodeCustomCategoryEmojis(raw: String?): Map<String, String> = runCatching {
        if (raw.isNullOrBlank()) return emptyMap()
        val obj = JSONObject(raw)
        buildMap {
            val keys = obj.keys()
            while (keys.hasNext()) {
                val key = keys.next()
                val value = obj.optString(key, "").trim()
                if (key.isNotBlank() && value.isNotBlank()) {
                    put(key.trim().lowercase(), value)
                }
            }
        }
    }.getOrDefault(emptyMap())

    private fun seedInitialStabilityBreadcrumbs(): List<StabilityDiagnosticEntry> {
        val deviceLabel = "${Build.MANUFACTURER} ${Build.MODEL} (SDK ${Build.VERSION.SDK_INT})"
        return listOf(
            StabilityDiagnosticEntry(
                id = "diag_init_runtime",
                timestampMillis = System.currentTimeMillis() - 60_000L,
                subsystem = "RUNTIME_HEALTH",
                severity = "INFO",
                message = "Crashlytics runtime diagnostics initialized.",
                deviceModel = deviceLabel
            )
        )
    }

    private fun installCrashlyticsUncaughtHandlerIfNeeded(appContext: Context) {
        if (uncaughtHandlerInstalled) return
        if (Build.FINGERPRINT.equals("robolectric", ignoreCase = true)) return
        uncaughtHandlerInstalled = true
        val previousHandler = Thread.getDefaultUncaughtExceptionHandler()
        Thread.setDefaultUncaughtExceptionHandler { thread, throwable ->
            runCatching {
                if (_crashlyticsSettings.value.crashReportingEnabled) {
                    recordDiagnostic(
                        context = appContext,
                        subsystem = "RUNTIME_GUARD",
                        severity = "CRASH_PREVENTED",
                        message = "${throwable.javaClass.simpleName} on ${thread.name}: ${throwable.localizedMessage ?: "Unhandled error"}"
                    )
                }
            }
            previousHandler?.uncaughtException(thread, throwable)
        }
    }

    fun setWallpaperSettings(context: Context, settings: WallpaperSettings) {
        ensureInitialized(context)
        val clamped = settings.copy(opacityPercent = settings.opacityPercent.coerceIn(4, 28))
        _wallpaperSettings.value = clamped
        val obj = JSONObject().apply {
            put("enabled", clamped.enabled)
            put("style", clamped.style.name)
            put("colorAccent", clamped.colorAccent.name)
            put("density", clamped.density.name)
            put("opacityPercent", clamped.opacityPercent)
        }
        prefs(context).edit().putString(KEY_WALLPAPER_SETTINGS, obj.toString()).apply()
    }

    fun updateWallpaperSettings(context: Context, newSettings: WallpaperSettings) {
        setWallpaperSettings(context, newSettings)
    }

    fun setFcmPushSettings(context: Context, settings: FcmPushSettings) {
        ensureInitialized(context)
        val dailyH = settings.dailySummaryHour.coerceIn(0, 23)
        val dailyM = settings.dailySummaryMinute.coerceIn(0, 59)
        val clamped = settings.copy(
            creditCardAlertThresholdPercent = settings.creditCardAlertThresholdPercent.coerceIn(1, 100),
            dailySummaryHour = dailyH,
            dailySummaryMinute = dailyM,
            weeklySummaryHour = settings.weeklySummaryHour.coerceIn(0, 23),
            weeklySummaryMinute = settings.weeklySummaryMinute.coerceIn(0, 59),
            weeklySummaryDayOfWeek = settings.weeklySummaryDayOfWeek.coerceIn(
                java.util.Calendar.SUNDAY,
                java.util.Calendar.SATURDAY
            ),
            monthlySummaryHour = settings.monthlySummaryHour.coerceIn(0, 23),
            monthlySummaryMinute = settings.monthlySummaryMinute.coerceIn(0, 59),
            summaryNotificationHour = dailyH,
            summaryNotificationMinute = dailyM
        )
        _fcmPushSettings.value = clamped
        val obj = JSONObject().apply {
            put("expenseAlertsEnabled", clamped.expenseAlertsEnabled)
            put("incomeAlertsEnabled", clamped.incomeAlertsEnabled)
            put("familyTransactionAlertsEnabled", clamped.familyTransactionAlertsEnabled)
            put("budgetThresholdAlertsEnabled", clamped.budgetThresholdAlertsEnabled)
            put("creditCardLimitAlertsEnabled", clamped.creditCardLimitAlertsEnabled)
            put("creditCardAlertThresholdPercent", clamped.creditCardAlertThresholdPercent)
            put("dailySummaryEnabled", clamped.dailySummaryEnabled)
            put("weeklySummaryEnabled", clamped.weeklySummaryEnabled)
            put("monthlySummaryEnabled", clamped.monthlySummaryEnabled)
            put("dailySummaryHour", clamped.dailySummaryHour)
            put("dailySummaryMinute", clamped.dailySummaryMinute)
            put("weeklySummaryHour", clamped.weeklySummaryHour)
            put("weeklySummaryMinute", clamped.weeklySummaryMinute)
            put("weeklySummaryDayOfWeek", clamped.weeklySummaryDayOfWeek)
            put("monthlySummaryHour", clamped.monthlySummaryHour)
            put("monthlySummaryMinute", clamped.monthlySummaryMinute)
            put("summaryNotificationHour", clamped.summaryNotificationHour)
            put("summaryNotificationMinute", clamped.summaryNotificationMinute)
            put("subscribedTopic", clamped.subscribedTopic)
        }
        prefs(context).edit().putString(KEY_FCM_SETTINGS, obj.toString()).apply()
        runCatching {
            com.example.data.sms.SpendSummaryAlarmScheduler.scheduleNextSummaryAlarms(context.applicationContext)
        }
    }

    fun updateFcmPushSettings(context: Context, newSettings: FcmPushSettings) {
        setFcmPushSettings(context, newSettings)
    }

    fun setCrashlyticsSettings(context: Context, settings: CrashlyticsSettings) {
        ensureInitialized(context)
        _crashlyticsSettings.value = settings
        val obj = JSONObject().apply {
            put("crashReportingEnabled", settings.crashReportingEnabled)
        }
        prefs(context).edit().putString(KEY_CRASHLYTICS_SETTINGS, obj.toString()).apply()
    }

    fun updateCrashlyticsSettings(context: Context, newSettings: CrashlyticsSettings) {
        setCrashlyticsSettings(context, newSettings)
    }

    fun setExpertFeatureFlags(context: Context, settings: ExpertFeatureFlagsSettings) {
        ensureInitialized(context)
        _expertFeatureFlags.value = settings
        val obj = JSONObject().apply {
            put("expertModeEnabled", settings.expertModeEnabled)
            put("crashAnalyticsFeatureEnabled", settings.crashAnalyticsFeatureEnabled)
            put("fcmPushDiagnosticsEnabled", settings.fcmPushDiagnosticsEnabled)
        }
        prefs(context).edit().putString(KEY_EXPERT_FEATURE_FLAGS, obj.toString()).apply()
    }

    fun updateExpertFeatureFlags(context: Context, newSettings: ExpertFeatureFlagsSettings) {
        setExpertFeatureFlags(context, newSettings)
    }

    fun recordDiagnostic(
        context: Context?,
        subsystem: String,
        severity: String,
        message: String
    ) {
        if (!_crashlyticsSettings.value.crashReportingEnabled) return
        val deviceLabel = "${Build.MANUFACTURER} ${Build.MODEL} (SDK ${Build.VERSION.SDK_INT})"
        val entry = StabilityDiagnosticEntry(
            id = "diag_${UUID.randomUUID().toString().take(8)}",
            timestampMillis = System.currentTimeMillis(),
            subsystem = subsystem,
            severity = severity,
            message = message.take(240),
            deviceModel = deviceLabel
        )
        val updated = (listOf(entry) + _stabilityDiagnostics.value).take(40)
        _stabilityDiagnostics.value = updated
        if (context != null) {
            val arr = JSONArray()
            updated.forEach { item ->
                arr.put(
                    JSONObject().apply {
                        put("id", item.id)
                        put("timestampMillis", item.timestampMillis)
                        put("subsystem", item.subsystem)
                        put("severity", item.severity)
                        put("message", item.message)
                        put("deviceModel", item.deviceModel)
                    }
                )
            }
            prefs(context).edit().putString(KEY_STABILITY_DIAGNOSTICS, arr.toString()).apply()
        }
    }

    fun clearStabilityDiagnostics(context: Context) {
        ensureInitialized(context)
        _stabilityDiagnostics.value = emptyList()
        prefs(context).edit().remove(KEY_STABILITY_DIAGNOSTICS).apply()
    }

    private fun decodeWallpaperSettings(raw: String?): WallpaperSettings {
        if (raw.isNullOrBlank()) return WallpaperSettings()
        return runCatching {
            val o = JSONObject(raw)
            WallpaperSettings(
                enabled = o.optBoolean("enabled", true),
                style = runCatching {
                    WallpaperPatternStyle.valueOf(o.optString("style", WallpaperPatternStyle.WHATSAPP_DOODLES.name))
                }.getOrDefault(WallpaperPatternStyle.WHATSAPP_DOODLES),
                colorAccent = runCatching {
                    WallpaperColorAccent.valueOf(o.optString("colorAccent", WallpaperColorAccent.THEME_ADAPTIVE.name))
                }.getOrDefault(WallpaperColorAccent.THEME_ADAPTIVE),
                density = runCatching {
                    WallpaperDensity.valueOf(o.optString("density", WallpaperDensity.BALANCED.name))
                }.getOrDefault(WallpaperDensity.BALANCED),
                opacityPercent = o.optInt("opacityPercent", 11).coerceIn(4, 28)
            )
        }.getOrDefault(WallpaperSettings())
    }

    private fun decodeFcmSettings(raw: String?): FcmPushSettings {
        if (raw.isNullOrBlank()) return FcmPushSettings()
        return runCatching {
            val o = JSONObject(raw)
            val legacyHour = o.optInt("summaryNotificationHour", 20).coerceIn(0, 23)
            val legacyMinute = o.optInt("summaryNotificationMinute", 0).coerceIn(0, 59)
            val dailyHour = o.optInt("dailySummaryHour", legacyHour).coerceIn(0, 23)
            val dailyMinute = o.optInt("dailySummaryMinute", legacyMinute).coerceIn(0, 59)
            FcmPushSettings(
                expenseAlertsEnabled = o.optBoolean("expenseAlertsEnabled", true),
                incomeAlertsEnabled = o.optBoolean("incomeAlertsEnabled", true),
                familyTransactionAlertsEnabled = o.optBoolean("familyTransactionAlertsEnabled", true),
                budgetThresholdAlertsEnabled = o.optBoolean("budgetThresholdAlertsEnabled", true),
                creditCardLimitAlertsEnabled = o.optBoolean("creditCardLimitAlertsEnabled", true),
                creditCardAlertThresholdPercent = o.optInt("creditCardAlertThresholdPercent", 80).coerceIn(1, 100),
                dailySummaryEnabled = o.optBoolean("dailySummaryEnabled", true),
                weeklySummaryEnabled = o.optBoolean("weeklySummaryEnabled", true),
                monthlySummaryEnabled = o.optBoolean("monthlySummaryEnabled", true),
                dailySummaryHour = dailyHour,
                dailySummaryMinute = dailyMinute,
                weeklySummaryHour = o.optInt(
                    "weeklySummaryHour",
                    if (o.has("summaryNotificationHour")) legacyHour else 10
                ).coerceIn(0, 23),
                weeklySummaryMinute = o.optInt(
                    "weeklySummaryMinute",
                    if (o.has("summaryNotificationMinute")) legacyMinute else 0
                ).coerceIn(0, 59),
                weeklySummaryDayOfWeek = o.optInt(
                    "weeklySummaryDayOfWeek",
                    java.util.Calendar.SUNDAY
                ).coerceIn(java.util.Calendar.SUNDAY, java.util.Calendar.SATURDAY),
                monthlySummaryHour = o.optInt(
                    "monthlySummaryHour",
                    if (o.has("summaryNotificationHour")) legacyHour else 9
                ).coerceIn(0, 23),
                monthlySummaryMinute = o.optInt(
                    "monthlySummaryMinute",
                    if (o.has("summaryNotificationMinute")) legacyMinute else 0
                ).coerceIn(0, 59),
                summaryNotificationHour = dailyHour,
                summaryNotificationMinute = dailyMinute,
                subscribedTopic = o.optString("subscribedTopic", "household_shared")
            )
        }.getOrDefault(FcmPushSettings())
    }

    private fun decodeCrashlyticsSettings(raw: String?): CrashlyticsSettings {
        if (raw.isNullOrBlank()) return CrashlyticsSettings()
        return runCatching {
            val o = JSONObject(raw)
            CrashlyticsSettings(
                crashReportingEnabled = o.optBoolean("crashReportingEnabled", true)
            )
        }.getOrDefault(CrashlyticsSettings())
    }

    private fun decodeExpertFeatureFlags(raw: String?): ExpertFeatureFlagsSettings {
        if (raw.isNullOrBlank()) return ExpertFeatureFlagsSettings()
        return runCatching {
            val o = JSONObject(raw)
            ExpertFeatureFlagsSettings(
                expertModeEnabled = o.optBoolean("expertModeEnabled", false),
                crashAnalyticsFeatureEnabled = o.optBoolean("crashAnalyticsFeatureEnabled", true),
                fcmPushDiagnosticsEnabled = o.optBoolean("fcmPushDiagnosticsEnabled", true)
            )
        }.getOrDefault(ExpertFeatureFlagsSettings())
    }

    private fun decodeStabilityDiagnostics(raw: String?): List<StabilityDiagnosticEntry> {
        if (raw.isNullOrBlank()) return emptyList()
        return runCatching {
            val arr = JSONArray(raw)
            val list = mutableListOf<StabilityDiagnosticEntry>()
            for (i in 0 until arr.length()) {
                val o = arr.getJSONObject(i)
                list.add(
                    StabilityDiagnosticEntry(
                        id = o.optString("id", "diag_$i"),
                        timestampMillis = o.optLong("timestampMillis", System.currentTimeMillis()),
                        subsystem = o.optString("subsystem", "RUNTIME_GUARD"),
                        severity = o.optString("severity", "INFO"),
                        message = o.optString("message", ""),
                        deviceModel = o.optString("deviceModel", "Android Device")
                    )
                )
            }
            list
        }.getOrDefault(emptyList())
    }

    fun setThemeMode(context: Context, mode: AppThemeMode) {
        ensureInitialized(context)
        _themeMode.value = mode
        prefs(context).edit().putString(KEY_THEME_MODE, mode.name).apply()
    }

    fun setPrimaryColorOption(context: Context, option: AppPrimaryColorOption) {
        ensureInitialized(context)
        _primaryColorOption.value = option
        prefs(context).edit().putString(KEY_PRIMARY_COLOR_OPTION, option.name).apply()
    }

    fun setCustomPrimaryColor(context: Context, colorArgb: Long) {
        ensureInitialized(context)
        val normalizedArgb = colorArgb or 0xFF000000L
        _customPrimaryColorArgb.value = normalizedArgb
        _primaryColorOption.value = AppPrimaryColorOption.CUSTOM_COLOR
        prefs(context).edit()
            .putLong(KEY_CUSTOM_PRIMARY_COLOR_ARGB, normalizedArgb)
            .putString(KEY_PRIMARY_COLOR_OPTION, AppPrimaryColorOption.CUSTOM_COLOR.name)
            .apply()
    }

    fun setCustomPrimaryColorValueOnly(context: Context, colorArgb: Long) {
        ensureInitialized(context)
        val normalizedArgb = colorArgb or 0xFF000000L
        _customPrimaryColorArgb.value = normalizedArgb
        prefs(context).edit()
            .putLong(KEY_CUSTOM_PRIMARY_COLOR_ARGB, normalizedArgb)
            .apply()
    }

    fun cycleThemeMode(context: Context): AppThemeMode {
        ensureInitialized(context)
        val next = when (_themeMode.value) {
            AppThemeMode.SYSTEM -> AppThemeMode.LIGHT
            AppThemeMode.LIGHT -> AppThemeMode.DARK
            AppThemeMode.DARK -> AppThemeMode.SYSTEM
        }
        setThemeMode(context, next)
        return next
    }

    fun getCurrentUser(context: Context? = null): LocalAuthUser? {
        if (!initialized && context != null) {
            ensureInitialized(context)
        }
        return _activeUser.value
    }

    fun buildCleanLocalUid(rawUsername: String): String {
        val normalized = rawUsername.trim().lowercase()
        if (normalized == DEFAULT_TEST_USERNAME) return DEFAULT_TEST_UID
        if (normalized == DEFAULT_TEST_FAMILY_USERNAME) return DEFAULT_TEST_FAMILY_UID
        val sanitized = normalized
            .replace(Regex("[^a-z0-9_\\-]"), "_")
            .replace(Regex("_+"), "_")
            .trim('_')
            .ifBlank { "user" }
        return "local_user_$sanitized"
    }

    fun hasCompletedInitialSmsSync(context: Context, userId: String): Boolean {
        if (userId.isBlank()) return false
        ensureInitialized(context)
        return prefs(context).getBoolean("initial_sms_sync_done_$userId", false)
    }

    fun setInitialSmsSyncCompleted(context: Context, userId: String, completed: Boolean = true) {
        if (userId.isBlank()) return
        ensureInitialized(context)
        prefs(context).edit().putBoolean("initial_sms_sync_done_$userId", completed).apply()
    }

    fun getDeletedAccountResetKeysOnce(context: Context): List<String> {
        ensureInitialized(context)
        return decodeStringSet(prefs(context).getString(KEY_DELETED_RESET_KEYS, null)).sorted()
    }

    fun getInitialSmsSyncDoneMapOnce(context: Context): Map<String, Boolean> {
        ensureInitialized(context)
        val all = prefs(context).all
        return all.entries
            .filter { (key, _) -> key.startsWith("initial_sms_sync_done_") }
            .associate { (key, value) ->
                key.removePrefix("initial_sms_sync_done_") to ((value as? Boolean) ?: false)
            }
            .toSortedMap()
    }

    /**
     * Checks whether [uid] or [email] was previously deleted by the user. If so, consumes the
     * deletion marker, wipes any residual local state, and resets `initial_sms_sync_done_$uid`
     * to `false` so re-logging in is treated as a brand-new account creation.
     */
    fun prepareUserLoginAfterAuth(
        context: Context,
        uid: String,
        email: String = ""
    ): Boolean {
        if (uid.isBlank()) return false
        ensureInitialized(context)
        val p = prefs(context)
        val deletedKeys = decodeStringSet(p.getString(KEY_DELETED_RESET_KEYS, null)).toMutableSet()
        val cleanEmail = email.trim().lowercase()
        val legacyLocalUid = if (cleanEmail.isNotBlank()) "local_user_$cleanEmail" else ""
        val cleanLocalUid = if (cleanEmail.isNotBlank()) buildCleanLocalUid(cleanEmail) else ""

        val wasDeleted = uid in deletedKeys ||
            (cleanEmail.isNotBlank() && cleanEmail in deletedKeys) ||
            (legacyLocalUid.isNotBlank() && legacyLocalUid in deletedKeys) ||
            (cleanLocalUid.isNotBlank() && cleanLocalUid in deletedKeys)

        if (wasDeleted) {
            deletedKeys.remove(uid)
            if (cleanEmail.isNotBlank()) deletedKeys.remove(cleanEmail)
            if (legacyLocalUid.isNotBlank()) deletedKeys.remove(legacyLocalUid)
            if (cleanLocalUid.isNotBlank()) deletedKeys.remove(cleanLocalUid)
            saveStringSet(context, KEY_DELETED_RESET_KEYS, deletedKeys)

            LocalAccountDataStore.deleteAllUserData(uid, cleanEmail)
            p.edit()
                .putBoolean("initial_sms_sync_done_$uid", false)
                .apply()
            return true
        }
        return false
    }

    fun signInWithUsernamePassword(
        context: Context,
        rawUsername: String,
        rawPassword: String
    ): Result<LocalAuthUser> {
        ensureInitialized(context)
        val username = rawUsername.trim().lowercase()
        val password = rawPassword

        if (username.isBlank() || password.isBlank()) {
            return Result.failure(IllegalArgumentException("Please enter both username and password."))
        }

        val prefs = prefs(context)
        val accountsObj = getCredentialsMap(prefs)
        val record = accountsObj.optJSONObject(username)

        // If the account was deleted earlier or does not exist yet (e.g., relogin after account deletion),
        // treat sign-in as a fresh account creation automatically.
        val deletedKeys = decodeStringSet(prefs.getString(KEY_DELETED_RESET_KEYS, null))
        val cleanUidCandidate = buildCleanLocalUid(username)
        val wasDeletedAccount = !isBuiltInTestUsername(username) && (
            username in deletedKeys ||
                cleanUidCandidate in deletedKeys ||
                "local_user_$username" in deletedKeys
            )

        if (record == null || wasDeletedAccount) {
            if (!isBuiltInTestUsername(username)) {
                val inferredName = username.substringBefore("@")
                    .replace(Regex("[._\\-]+"), " ")
                    .trim()
                    .split(" ")
                    .filter { it.isNotBlank() }
                    .joinToString(" ") { part -> part.replaceFirstChar { it.uppercase() } }
                return registerUsernamePassword(
                    context = context,
                    rawUsername = rawUsername,
                    rawPassword = rawPassword,
                    rawDisplayName = inferredName
                )
            }
            return Result.failure(
                IllegalArgumentException("Username '$username' not found. Try 'test' / 'pass', 'family' / 'pass', or tap Create Account.")
            )
        }

        val storedPassword = record.optString("password", "")
        if (storedPassword != password) {
            return Result.failure(IllegalArgumentException("Incorrect password for '$username'."))
        }

        val defaultName = when (username) {
            DEFAULT_TEST_USERNAME -> DEFAULT_TEST_DISPLAY_NAME
            DEFAULT_TEST_FAMILY_USERNAME -> DEFAULT_TEST_FAMILY_DISPLAY_NAME
            else -> username.substringBefore("@").replaceFirstChar { it.uppercase() }
        }
        val storedName = record.optString("displayName", defaultName)
        val finalDisplayName = when {
            username == DEFAULT_TEST_USERNAME && (storedName == "Test User" || storedName.isBlank()) -> DEFAULT_TEST_DISPLAY_NAME
            username == DEFAULT_TEST_FAMILY_USERNAME && storedName.isBlank() -> DEFAULT_TEST_FAMILY_DISPLAY_NAME
            else -> storedName
        }
        val resolvedUid = when (username) {
            DEFAULT_TEST_USERNAME -> DEFAULT_TEST_UID
            DEFAULT_TEST_FAMILY_USERNAME -> DEFAULT_TEST_FAMILY_UID
            else -> {
                val rawStoredUid = record.optString("uid", "").trim()
                if (rawStoredUid.isBlank() || rawStoredUid.contains("@") || rawStoredUid.contains(".")) {
                    cleanUidCandidate
                } else {
                    rawStoredUid
                }
            }
        }
        val resolvedEmail = record.optString("email", "").takeIf { it.isNotBlank() }
            ?: when (username) {
                DEFAULT_TEST_USERNAME -> DEFAULT_TEST_EMAIL
                DEFAULT_TEST_FAMILY_USERNAME -> DEFAULT_TEST_FAMILY_EMAIL
                else -> if (username.contains("@")) username else "$username@onefamily.local"
            }

        if (record.optString("uid") != resolvedUid || record.optString("email") != resolvedEmail) {
            record.put("uid", resolvedUid)
            record.put("email", resolvedEmail)
            accountsObj.put(username, record)
            prefs.edit().putString(KEY_CREDENTIALS_MAP, accountsObj.toString()).apply()
        }

        val user = LocalAuthUser(
            uid = resolvedUid,
            username = username,
            displayName = finalDisplayName,
            email = resolvedEmail
        )
        prepareUserLoginAfterAuth(context, user.uid, user.email)
        setActiveUser(prefs, user)
        if (isBuiltInTestUid(user.uid)) {
            setHouseholdFeatureEnabled(context, true)
        }
        LocalAccountDataStore.ensureDefaultDataForUser(context, user)
        return Result.success(user)
    }

    fun registerUsernamePassword(
        context: Context,
        rawUsername: String,
        rawPassword: String,
        rawDisplayName: String = ""
    ): Result<LocalAuthUser> {
        ensureInitialized(context)
        val username = rawUsername.trim().lowercase()
        val password = rawPassword

        if (username.length < 2) {
            return Result.failure(IllegalArgumentException("Username must be at least 2 characters."))
        }
        if (password.isEmpty()) {
            return Result.failure(IllegalArgumentException("Please enter a password."))
        }

        val prefs = prefs(context)
        val accountsObj = getCredentialsMap(prefs)
        val uid = buildCleanLocalUid(username)
        val displayName = rawDisplayName.trim().ifBlank {
            when (username) {
                DEFAULT_TEST_USERNAME -> DEFAULT_TEST_DISPLAY_NAME
                DEFAULT_TEST_FAMILY_USERNAME -> DEFAULT_TEST_FAMILY_DISPLAY_NAME
                else -> username.substringBefore("@")
                    .replace(Regex("[._\\-]+"), " ")
                    .trim()
                    .replaceFirstChar { it.uppercase() }
                    .ifBlank { username.replaceFirstChar { it.uppercase() } }
            }
        }
        val email = if (username.contains("@")) username else "$username@onefamily.local"

        // If this is a non-test user registering (or re-registering after deleting their account),
        // guarantee a clean slate with initial SMS sync reset to false.
        if (!isBuiltInTestUsername(username)) {
            val deletedKeys = decodeStringSet(prefs.getString(KEY_DELETED_RESET_KEYS, null)).toMutableSet()
            deletedKeys.remove(uid)
            deletedKeys.remove("local_user_$username")
            deletedKeys.remove(username)
            deletedKeys.remove(email)
            saveStringSet(context, KEY_DELETED_RESET_KEYS, deletedKeys)

            LocalAccountDataStore.deleteAllUserData(uid, email)
            if ("local_user_$username" != uid) {
                LocalAccountDataStore.deleteAllUserData("local_user_$username", email)
            }
            prefs.edit()
                .putBoolean("initial_sms_sync_done_$uid", false)
                .remove("initial_sms_sync_done_local_user_$username")
                .apply()
        }

        val record = JSONObject().apply {
            put("uid", uid)
            put("username", username)
            put("password", password)
            put("displayName", displayName)
            put("email", email)
        }
        accountsObj.put(username, record)
        prefs.edit().putString(KEY_CREDENTIALS_MAP, accountsObj.toString()).apply()

        val user = LocalAuthUser(
            uid = uid,
            username = username,
            displayName = displayName,
            email = email
        )
        setActiveUser(prefs, user)
        LocalAccountDataStore.ensureDefaultDataForUser(context, user)
        return Result.success(user)
    }

    fun updateDisplayName(context: Context, newDisplayName: String) {
        ensureInitialized(context)
        val cleanName = newDisplayName.trim().ifBlank { return }
        val current = _activeUser.value ?: return
        val prefs = prefs(context)
        val updatedUser = current.copy(displayName = cleanName)
        setActiveUser(prefs, updatedUser)

        val accountsObj = getCredentialsMap(prefs)
        val record = accountsObj.optJSONObject(current.username)
        if (record != null) {
            record.put("displayName", cleanName)
            accountsObj.put(current.username, record)
            prefs.edit().putString(KEY_CREDENTIALS_MAP, accountsObj.toString()).apply()
        }
    }

    fun signOut(context: Context? = null) {
        _activeUser.value = null
        if (context != null) {
            prefs(context).edit().remove(KEY_ACTIVE_USER).apply()
        }
    }

    fun deleteLocalUserAccount(context: Context, uid: String, email: String = "") {
        ensureInitialized(context)
        val p = prefs(context)
        val cleanEmail = email.trim().lowercase()
            .ifBlank { _activeUser.value?.takeIf { it.uid == uid }?.email?.trim()?.lowercase().orEmpty() }
        val accountsObj = getCredentialsMap(p)
        val keysToRemove = mutableListOf<String>()
        val relatedUids = mutableSetOf(uid)
        if (cleanEmail.isNotBlank()) {
            relatedUids.add("local_user_$cleanEmail")
            relatedUids.add(buildCleanLocalUid(cleanEmail))
        }

        val iter = accountsObj.keys()
        while (iter.hasNext()) {
            val key = iter.next()
            if (isBuiltInTestUsername(key)) continue
            val rec = accountsObj.optJSONObject(key)
            val recUid = rec?.optString("uid").orEmpty()
            val recEmail = rec?.optString("email").orEmpty().trim().lowercase()
            if (recUid in relatedUids ||
                key.equals(cleanEmail, ignoreCase = true) ||
                (cleanEmail.isNotBlank() && recEmail == cleanEmail) ||
                key.equals(uid.removePrefix("local_user_"), ignoreCase = true)
            ) {
                keysToRemove.add(key)
                if (recUid.isNotBlank()) relatedUids.add(recUid)
            }
        }
        keysToRemove.forEach { accountsObj.remove(it) }

        val deletedKeys = decodeStringSet(p.getString(KEY_DELETED_RESET_KEYS, null)).toMutableSet()
        deletedKeys.addAll(relatedUids.filter { it.isNotBlank() && !isBuiltInTestUid(it) })
        if (cleanEmail.isNotBlank()) deletedKeys.add(cleanEmail)
        keysToRemove.forEach { deletedKeys.add(it.lowercase()) }
        saveStringSet(context, KEY_DELETED_RESET_KEYS, deletedKeys)

        val editor = p.edit()
            .putString(KEY_CREDENTIALS_MAP, accountsObj.toString())
        relatedUids.forEach { rUid ->
            if (rUid.isNotBlank()) {
                editor.remove("initial_sms_sync_done_$rUid")
            }
        }
        if (cleanEmail.isNotBlank()) {
            editor.remove("initial_sms_sync_done_$cleanEmail")
        }

        if (_activeUser.value == null || _activeUser.value?.uid in relatedUids) {
            _activeUser.value = null
            _customCategories.value = emptyList()
            _customCategoryEmojis.value = emptyMap()
            _hiddenVirtualAccountIds.value = emptySet()
            _untrackedVirtualAccountIds.value = emptySet()
            editor.remove(KEY_ACTIVE_USER)
                .remove(KEY_CUSTOM_CATEGORIES)
                .remove(KEY_CUSTOM_CATEGORY_EMOJIS)
                .remove(KEY_HIDDEN_VIRTUAL_ACCOUNTS)
                .remove(KEY_UNTRACKED_VIRTUAL_ACCOUNTS)
        }
        editor.apply()

        LocalAccountDataStore.deleteAllUserData(uid, cleanEmail)
    }

    private fun seedBuiltInTestAccount(prefs: SharedPreferences) {
        val accountsObj = getCredentialsMap(prefs)
        var changed = false
        val existingPrimary = accountsObj.optJSONObject(DEFAULT_TEST_USERNAME)
        if (existingPrimary == null || existingPrimary.optString("displayName") == "Test User") {
            val testRecord = JSONObject().apply {
                put("uid", DEFAULT_TEST_UID)
                put("username", DEFAULT_TEST_USERNAME)
                put("password", DEFAULT_TEST_PASSWORD)
                put("displayName", DEFAULT_TEST_DISPLAY_NAME)
                put("email", DEFAULT_TEST_EMAIL)
            }
            accountsObj.put(DEFAULT_TEST_USERNAME, testRecord)
            changed = true
        }
        val existingFamily = accountsObj.optJSONObject(DEFAULT_TEST_FAMILY_USERNAME)
        if (existingFamily == null) {
            val familyRecord = JSONObject().apply {
                put("uid", DEFAULT_TEST_FAMILY_UID)
                put("username", DEFAULT_TEST_FAMILY_USERNAME)
                put("password", DEFAULT_TEST_FAMILY_PASSWORD)
                put("displayName", DEFAULT_TEST_FAMILY_DISPLAY_NAME)
                put("email", DEFAULT_TEST_FAMILY_EMAIL)
            }
            accountsObj.put(DEFAULT_TEST_FAMILY_USERNAME, familyRecord)
            changed = true
        }
        if (changed) {
            prefs.edit().putString(KEY_CREDENTIALS_MAP, accountsObj.toString()).apply()
        }
    }

    private fun getCredentialsMap(prefs: SharedPreferences): JSONObject {
        val raw = prefs.getString(KEY_CREDENTIALS_MAP, null)
        return if (raw.isNullOrBlank()) JSONObject() else runCatching { JSONObject(raw) }.getOrDefault(JSONObject())
    }

    private fun setActiveUser(prefs: SharedPreferences, user: LocalAuthUser) {
        val obj = JSONObject().apply {
            put("uid", user.uid)
            put("username", user.username)
            put("displayName", user.displayName)
            put("email", user.email)
        }
        prefs.edit().putString(KEY_ACTIVE_USER, obj.toString()).apply()
        _activeUser.value = user
    }

    private fun parseUserJson(raw: String): LocalAuthUser? = runCatching {
        val obj = JSONObject(raw)
        val uid = obj.optString("uid", "")
        if (uid.isBlank()) return null
        val rawName = obj.optString("displayName", "Mock User")
        val finalName = if (uid == DEFAULT_TEST_UID && rawName == "Test User") "Mock User" else rawName
        LocalAuthUser(
            uid = uid,
            username = obj.optString("username", "test"),
            displayName = finalName,
            email = obj.optString("email", "test@onefamily.local")
        )
    }.getOrNull()

    private fun prefs(context: Context): SharedPreferences =
        context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
}

/**
 * Reactive local store for Username/Password accounts (such as `test` / `pass`) so all
 * Household & Personal expenses, SMS imports, Receipt edits, Budgets, and Accounts persist
 * locally without requiring Google Sign-In or Firebase Auth credentials.
 */
data class SmsRawRecord(
    val signature: String,
    val sender: String,
    val body: String,
    val timestamp: Long
)

object LocalAccountDataStore {
    private const val STORE_PREFS = "onefamily_local_data_store_prefs"
    private const val KEY_PROFILES = "profiles_json"
    private const val KEY_HOUSEHOLDS = "households_json"
    private const val KEY_EXPENSES = "expenses_json"
    private const val KEY_BUDGETS = "budgets_json"
    private const val KEY_ACCOUNTS = "accounts_json"
    private const val KEY_SMS_RAW_MAP = "sms_raw_map_json"
    private const val KEY_PENDING_CLOUD_SYNC = "pending_cloud_sync_keys"
    private const val KEY_LINKED_DUPLICATE_SNAPSHOTS = "linked_duplicate_snapshots_json"

    private val profilesFlow = MutableStateFlow<Map<String, UserProfile>>(emptyMap())
    private val householdsFlow = MutableStateFlow<Map<String, Household>>(emptyMap())
    private val expensesFlow = MutableStateFlow<List<ExpenseTransaction>>(emptyList())
    private val budgetsFlow = MutableStateFlow<List<CategoryBudget>>(emptyList())
    private val accountsFlow = MutableStateFlow<List<FinancialAccount>>(emptyList())
    private val smsRawMapFlow = MutableStateFlow<Map<String, SmsRawRecord>>(emptyMap())
    val smsRawMessages: StateFlow<Map<String, SmsRawRecord>> = smsRawMapFlow.asStateFlow()

    fun getAllCachedAccounts(): List<FinancialAccount> = accountsFlow.value

    fun getAllProfilesOnce(): List<UserProfile> = profilesFlow.value.values.toList()

    fun getAllHouseholdsOnce(): List<Household> = householdsFlow.value.values.toList()

    fun getAllExpensesOnce(): List<ExpenseTransaction> = expensesFlow.value

    fun getAllBudgetsOnce(): List<CategoryBudget> = budgetsFlow.value

    fun getPendingCloudSyncKeysOnce(): List<String> = synchronized(storeLock) {
        pendingCloudSyncKeys.sorted()
    }

    fun getAllLinkedDuplicateSnapshotsOnce(): Map<String, List<ExpenseTransaction>> = synchronized(storeLock) {
        linkedDuplicateSnapshots.mapValues { (_, list) -> list.toList() }
    }

    private val storeLock = Any()
    private val accountTimestampMap = mutableMapOf<String, Long>()
    private val accountBalanceTimestampMap = mutableMapOf<String, Long>()
    private val pendingCloudSyncKeys = mutableSetOf<String>()
    private val linkedDuplicateSnapshots = mutableMapOf<String, MutableList<ExpenseTransaction>>()

    private var appContext: Context? = null
    private var loaded = false

    fun isInitialized(): Boolean = loaded

    fun ensureInitialized(context: Context) {
        appContext = context.applicationContext
        if (loaded) return
        synchronized(storeLock) {
            if (loaded) return
            val p = prefs() ?: return
            profilesFlow.value = decodeProfiles(p.getString(KEY_PROFILES, null))
            householdsFlow.value = decodeHouseholds(p.getString(KEY_HOUSEHOLDS, null))
            val rawSmsMap = decodeSmsRawMap(p.getString(KEY_SMS_RAW_MAP, null))
            val cleanedSmsMap = rawSmsMap.filterValues { rec ->
                rec.body.isNotBlank() &&
                    !rec.sender.equals("Cash", ignoreCase = true) &&
                    !com.example.data.sms.SmsInboxReader.isSyntheticAutoParsedText(rec.body) &&
                    !com.ritesh.parser.core.bank.BankParser.isMandateOrBillReminderOrNonTransaction(rec.body)
            }
            smsRawMapFlow.value = cleanedSmsMap
            if (cleanedSmsMap.size != rawSmsMap.size) {
                saveSmsRawMap(cleanedSmsMap)
            }
            val rawExpenses = decodeExpenses(p.getString(KEY_EXPENSES, null))
            val validExpenses = rawExpenses
                .filter {
                    LocalAccountSessionManager.isBuiltInTestUid(it.userId) ||
                        (!it.id.startsWith("mock_tx_") && !it.id.startsWith("demo_"))
                }
                .map { sanitizeUnbackedSmsTransaction(it) }
            val dedupedExpenses = deduplicateSmsExpenses(validExpenses)
            expensesFlow.value = dedupedExpenses
            if (dedupedExpenses != rawExpenses) {
                saveExpenses(dedupedExpenses)
            }
            budgetsFlow.value = decodeBudgets(p.getString(KEY_BUDGETS, null))
            accountsFlow.value = decodeAccounts(p.getString(KEY_ACCOUNTS, null))
            pendingCloudSyncKeys.clear()
            p.getStringSet(KEY_PENDING_CLOUD_SYNC, emptySet())?.let { pendingCloudSyncKeys.addAll(it) }
            linkedDuplicateSnapshots.clear()
            decodeLinkedDuplicateSnapshots(p.getString(KEY_LINKED_DUPLICATE_SNAPSHOTS, null)).forEach { (k, v) ->
                linkedDuplicateSnapshots[k] = v.toMutableList()
            }
            loaded = true
        }
    }

    fun sanitizeUnbackedSmsTransaction(tx: ExpenseTransaction): ExpenseTransaction {
        val cleanedNotes = com.example.data.sms.SmsInboxReader.stripSyntheticAutoParsedNote(tx.notes)
        val wasSyntheticAutoParsed = cleanedNotes != tx.notes ||
            com.example.data.sms.SmsInboxReader.isSyntheticAutoParsedText(tx.notes)
        val isCashMockUnbacked = tx.id.startsWith("mock_tx_") &&
            tx.notes.trim().startsWith("[Cash]", ignoreCase = true)
        if (!wasSyntheticAutoParsed && !isCashMockUnbacked) {
            return tx
        }
        val finalNotes = if (isCashMockUnbacked) "" else cleanedNotes
        val explicitSig = tx.smsSignature.trim()
        val cachedSms = if (explicitSig.isNotBlank()) {
            (smsRawMapFlow.value[explicitSig] ?: smsRawMapFlow.value[explicitSig.removePrefix("sms_")])
                ?.takeIf {
                    it.body.isNotBlank() &&
                        !it.sender.equals("Cash", ignoreCase = true) &&
                        !com.example.data.sms.SmsInboxReader.isSyntheticAutoParsedText(it.body)
                }
        } else {
            null
        }
        val notesSmsBody = com.example.data.sms.SmsInboxReader.extractRawSmsBodyFromNotes(finalNotes)
        val hasGenuineSms = cachedSms != null ||
            (tx.rawSmsBody.isNotBlank() && !com.example.data.sms.SmsInboxReader.isSyntheticAutoParsedText(tx.rawSmsBody)) ||
            notesSmsBody.isNotBlank()
        val sanitizedTags = ExpenseTransaction.sanitizeTags(tx.tags)
        return if (hasGenuineSms) {
            tx.copy(notes = finalNotes, tags = sanitizedTags)
        } else {
            tx.copy(
                notes = finalNotes,
                smsSignature = "",
                tags = sanitizedTags
            )
        }
    }

    fun getSmsRecordBySignature(signature: String): SmsRawRecord? {
        val clean = signature.trim().removePrefix("sms_")
        if (clean.isBlank()) return null
        val map = smsRawMapFlow.value
        val rec = map[signature.trim()] ?: map[clean]
        return rec?.takeIf {
            it.body.isNotBlank() &&
                !it.sender.equals("Cash", ignoreCase = true) &&
                !com.example.data.sms.SmsInboxReader.isSyntheticAutoParsedText(it.body)
        }
    }

    fun getAllExistingSmsSignatures(uid: String): Set<String> = synchronized(storeLock) {
        if (uid.isBlank()) return emptySet()
        val map = smsRawMapFlow.value
        expensesFlow.value
            .filter {
                it.userId == uid || (
                    it.memberUids.contains(uid) &&
                        (LocalAccountSessionManager.isBuiltInTestUid(uid) || !LocalAccountSessionManager.isBuiltInTestUid(it.userId))
                    )
            }
            .flatMap { tx ->
                val rawBody = tx.rawSmsBody.trim()
                    .ifBlank { com.example.data.sms.SmsInboxReader.extractRawSmsBodyFromNotes(tx.notes) }
                val notesKeys = if (rawBody.isNotBlank() && (tx.smsSignature.isNotBlank() || tx.id.startsWith("sms_"))) {
                    val ts = tx.rawSmsReceivedAtMillis.takeIf { it > 0L } ?: tx.transactionDateMillis
                    com.example.data.sms.SmsInboxReader.buildSmsAdjacentContentKeys(rawBody, ts)
                } else {
                    emptyList()
                }
                val cachedKeys = (listOf(tx.smsSignature) + tx.linkedSmsSignatures)
                    .filter { it.isNotBlank() }
                    .mapNotNull { sig -> map[sig] ?: map[sig.removePrefix("sms_")] }
                    .flatMap { rec ->
                        com.example.data.sms.SmsInboxReader.buildSmsAdjacentContentKeys(rec.body, rec.timestamp)
                    }
                val docSig = if (tx.smsSignature.isNotBlank() || tx.id.startsWith("sms_")) listOf(tx.id) else emptyList()
                tx.linkedSmsSignatures + listOf(tx.smsSignature) + docSig + notesKeys + cachedKeys
            }
            .filter { it.isNotBlank() }
            .flatMap { listOf(it, it.removePrefix("sms_")) }
            .toSet()
    }

    /**
     * Ensures the exact same SMS message (same smsSignature, linked duplicate signature, or
     * identical normalized SMS body + amount + type within a true 10-minute sliding window,
     * with zero fixed-bucket boundary splits) never produces duplicate transactions in the ledger.
     */
    fun deduplicateSmsExpenses(list: List<ExpenseTransaction>): List<ExpenseTransaction> {
        if (list.isEmpty()) return list
        val sanitizedList = list.map { sanitizeUnbackedSmsTransaction(it) }
        if (sanitizedList.size <= 1) return sanitizedList
        val result = mutableListOf<ExpenseTransaction>()
        val seenSignatures = mutableSetOf<String>()
        val seenSlidingBodyTimestamps = mutableMapOf<String, MutableList<Long>>()

        // Synthetic mock entries are preserved only for the demo Test User; real users never get synthetic entries
        // Also filter out any SMS-backed entry whose raw SMS body is a mandate, bill reminder, or non-Cashiro SMS
        val cleaned = sanitizedList.filter { tx ->
            if (LocalAccountSessionManager.isBuiltInTestUid(tx.userId)) {
                true
            } else if (tx.id.startsWith("mock_tx_") || tx.id.startsWith("demo_")) {
                false
            } else if (tx.smsSignature.isNotBlank() || tx.id.startsWith("sms_")) {
                val rawBody = tx.rawSmsBody.trim()
                    .ifBlank { com.example.data.sms.SmsInboxReader.extractRawSmsBodyFromNotes(tx.notes) }
                    .ifBlank { getSmsRecordBySignature(tx.smsSignature.ifBlank { tx.id })?.body.orEmpty() }
                if (rawBody.isNotBlank()) {
                    !com.ritesh.parser.core.bank.BankParser.isMandateOrBillReminderOrNonTransaction(rawSmsBodyForCheck(rawBody))
                } else {
                    true
                }
            } else {
                true
            }
        }

        // Pre-seed all linkedSmsSignatures from kept primary transactions so linked duplicates never resurface
        cleaned.forEach { tx ->
            tx.linkedSmsSignatures.forEach { linked ->
                val cleanLinked = linked.trim().removePrefix("sms_")
                if (cleanLinked.isNotBlank()) {
                    seenSignatures.add(cleanLinked)
                }
            }
        }

        for (tx in cleaned) {
            val sig = tx.smsSignature.trim().removePrefix("sms_")
            val cleanDocId = tx.id.trim().removePrefix("sms_")
            if (sig.isNotBlank()) {
                if (sig in seenSignatures || cleanDocId in seenSignatures) continue
                val rawSmsText = com.example.data.sms.SmsInboxReader.normalizeSmsBody(
                    tx.rawSmsBody.trim()
                        .ifBlank { com.example.data.sms.SmsInboxReader.extractRawSmsBodyFromNotes(tx.notes) }
                )
                if (rawSmsText.length >= 15) {
                    val refPart = tx.referenceNumber.trim().uppercase(java.util.Locale.US)
                    val fpKey = "${tx.userId}|${tx.type}|${String.format(java.util.Locale.US, "%.2f", tx.amount)}|$refPart|$rawSmsText"
                    val timestamps = seenSlidingBodyTimestamps[fpKey]
                    if (timestamps != null && timestamps.any { prevTs ->
                            kotlin.math.abs(tx.transactionDateMillis - prevTs) <= com.example.data.sms.SmsInboxReader.SLIDING_DEDUP_WINDOW_MS
                        }
                    ) {
                        continue
                    }
                    seenSlidingBodyTimestamps.getOrPut(fpKey) { mutableListOf() }.add(tx.transactionDateMillis)
                }
                seenSignatures.add(sig)
                if (cleanDocId.isNotBlank()) seenSignatures.add(cleanDocId)
            }
            result.add(tx)
        }
        return result
    }

    private fun rawSmsBodyForCheck(raw: String): String = raw.trim()

    fun cacheSmsMessage(
        signature: String,
        sender: String,
        body: String,
        timestamp: Long,
        persistImmediately: Boolean = true
    ) {
        if (signature.isBlank() || body.isBlank()) return
        synchronized(storeLock) {
            val current = smsRawMapFlow.value.toMutableMap()
            current[signature] = SmsRawRecord(
                signature = signature,
                sender = sender,
                body = body,
                timestamp = timestamp
            )
            smsRawMapFlow.value = current
            if (persistImmediately) {
                saveSmsRawMap(current)
            }
        }
    }

    fun persistSmsRawCache() {
        synchronized(storeLock) {
            saveSmsRawMap(smsRawMapFlow.value)
        }
    }

    fun getAllCachedSmsRecords(): Map<String, SmsRawRecord> = smsRawMapFlow.value

    fun formatRawSmsEntry(sender: String, body: String): String {
        val cleanBody = body.trim().take(2000)
        if (cleanBody.isBlank()) return ""
        val cleanSender = sender.trim().ifBlank { "SMS" }.take(80)
        return "[$cleanSender] $cleanBody".take(2200)
    }

    fun parseFormattedRawSmsEntry(
        entry: String,
        fallbackSignature: String = "",
        fallbackTimestamp: Long = 0L
    ): SmsRawRecord? {
        val trimmed = entry.trim()
        if (trimmed.isBlank()) return null
        val sender: String
        val body: String
        if (trimmed.startsWith("[") && trimmed.contains("] ")) {
            sender = trimmed.substringAfter("[").substringBefore("] ").trim().ifBlank { "SMS" }
            body = trimmed.substringAfter("] ").trim()
        } else {
            sender = "SMS"
            body = trimmed
        }
        if (body.isBlank() ||
            sender.equals("Cash", ignoreCase = true) ||
            com.example.data.sms.SmsInboxReader.isSyntheticAutoParsedText(body)
        ) {
            return null
        }
        return SmsRawRecord(
            signature = fallbackSignature,
            sender = sender,
            body = body,
            timestamp = fallbackTimestamp
        )
    }

    fun getSmsMessageForTransaction(tx: ExpenseTransaction): SmsRawRecord? {
        val explicitSig = tx.smsSignature.trim()
        val docSmsSig = if (tx.id.startsWith("sms_")) tx.id.removePrefix("sms_").trim() else ""
        val lookupSig = explicitSig.ifBlank { docSmsSig }
        val cached = smsRawMapFlow.value[explicitSig]
            ?: (if (lookupSig.isNotBlank()) smsRawMapFlow.value[lookupSig] else null)
            ?: (if (lookupSig.isNotBlank()) smsRawMapFlow.value[lookupSig.removePrefix("sms_")] else null)
            ?: (if (tx.id.isNotBlank()) smsRawMapFlow.value[tx.id] else null)
        if (cached != null &&
            cached.body.isNotBlank() &&
            !cached.sender.equals("Cash", ignoreCase = true) &&
            !com.example.data.sms.SmsInboxReader.isSyntheticAutoParsedText(cached.body)
        ) {
            return cached
        }
        // Cloud-synced raw SMS fields stored directly on the Firestore ExpenseTransaction
        // (visible to all family members and external web dashboards).
        val cloudBody = tx.rawSmsBody.trim()
        val cloudSender = tx.rawSmsSender.trim().ifBlank { "SMS" }
        if (cloudBody.isNotBlank() &&
            !cloudSender.equals("Cash", ignoreCase = true) &&
            !com.example.data.sms.SmsInboxReader.isSyntheticAutoParsedText(cloudBody)
        ) {
            return SmsRawRecord(
                signature = lookupSig,
                sender = cloudSender,
                body = cloudBody,
                timestamp = tx.rawSmsReceivedAtMillis.takeIf { it > 0L } ?: tx.transactionDateMillis
            )
        }
        // Fallback ONLY if an actual `[SENDER] <rawSmsBody>` message was stored in notes
        val notes = tx.notes
            .substringBefore("\n[Linked Duplicate:")
            .substringBefore("[Linked Duplicate:")
            .trim()
        if (notes.startsWith("[") && notes.contains("] ")) {
            val sender = notes.substringAfter("[").substringBefore("] ").trim()
            val body = notes.substringAfter("] ").trim()
            if (sender.isNotBlank() &&
                !sender.equals("Cash", ignoreCase = true) &&
                body.isNotBlank() &&
                !com.example.data.sms.SmsInboxReader.isSyntheticAutoParsedText(body)
            ) {
                return SmsRawRecord(
                    signature = lookupSig,
                    sender = sender,
                    body = body,
                    timestamp = tx.transactionDateMillis
                )
            }
        }
        return null
    }

    fun getLinkedSmsMessagesForTransaction(tx: ExpenseTransaction): List<SmsRawRecord> {
        val result = mutableListOf<SmsRawRecord>()
        getSmsMessageForTransaction(tx)?.let { result.add(it) }
        val map = smsRawMapFlow.value
        tx.linkedSmsSignatures.forEach { linkedSig ->
            val cleanSig = linkedSig.removePrefix("sms_")
            val record = map[linkedSig] ?: map[cleanSig]
            if (record != null && result.none { it.signature == record.signature || it.body == record.body }) {
                result.add(record)
            }
        }
        tx.linkedRawSmsMessages.forEachIndexed { idx, entry ->
            val parsed = parseFormattedRawSmsEntry(
                entry = entry,
                fallbackSignature = tx.linkedSmsSignatures.getOrNull(idx).orEmpty(),
                fallbackTimestamp = tx.transactionDateMillis
            )
            if (parsed != null && result.none {
                    (parsed.signature.isNotBlank() && it.signature == parsed.signature) ||
                        it.body.trim() == parsed.body.trim()
                }
            ) {
                result.add(parsed)
            }
        }
        return result
    }

    fun backfillMissingRawSms(
        uid: String,
        scannedRawSms: List<com.example.data.sms.ScannedRawSmsItem>
    ): Int = synchronized(storeLock) {
        if (uid.isBlank() || scannedRawSms.isEmpty()) return 0
        val bySig = linkedMapOf<String, com.example.data.sms.ScannedRawSmsItem>()
        val byAmtType = mutableMapOf<String, MutableList<com.example.data.sms.ScannedRawSmsItem>>()
        scannedRawSms.forEach { item ->
            val cleanSig = item.signature.trim().removePrefix("sms_")
            if (cleanSig.isNotBlank()) {
                bySig.putIfAbsent(cleanSig, item)
                bySig.putIfAbsent("sms_$cleanSig", item)
                bySig.putIfAbsent(item.signature.trim(), item)
            }
            if (item.amount > 0.0 && item.type.isNotBlank()) {
                val key = "${item.type.uppercase(java.util.Locale.US)}|${String.format(java.util.Locale.US, "%.2f", item.amount)}"
                byAmtType.getOrPut(key) { mutableListOf() }.add(item)
            }
        }
        var updatedCount = 0
        val updatedExpenses = expensesFlow.value.map { tx ->
            if (tx.userId != uid || tx.rawSmsBody.isNotBlank()) return@map tx
            val cleanSig = tx.smsSignature.trim().removePrefix("sms_")
            val cleanId = tx.id.trim().removePrefix("sms_")
            val matched = bySig[tx.smsSignature.trim()]
                ?: (if (cleanSig.isNotBlank()) bySig[cleanSig] else null)
                ?: (if (tx.id.startsWith("sms_") && cleanId.isNotBlank()) bySig[cleanId] else null)
                ?: run {
                    val amtKey = "${tx.type.uppercase(java.util.Locale.US)}|${String.format(java.util.Locale.US, "%.2f", tx.amount)}"
                    val candidates = byAmtType[amtKey].orEmpty()
                    candidates.firstOrNull {
                        tx.referenceNumber.isNotBlank() &&
                            it.referenceNumber.equals(tx.referenceNumber.trim(), ignoreCase = true) &&
                            kotlin.math.abs(it.receivedAtMillis - tx.transactionDateMillis) <= 86_400_000L
                    } ?: candidates
                        .filter { kotlin.math.abs(it.receivedAtMillis - tx.transactionDateMillis) <= 300_000L }
                        .minByOrNull { kotlin.math.abs(it.receivedAtMillis - tx.transactionDateMillis) }
                }
            val cached = if (matched == null) getSmsMessageForTransaction(tx) else null
            val body = matched?.body?.trim()?.take(2000) ?: cached?.body?.trim()?.take(2000).orEmpty()
            if (body.isBlank()) return@map tx
            val sender = matched?.sender?.trim()?.ifBlank { "SMS" }?.take(100)
                ?: cached?.sender?.trim()?.ifBlank { "SMS" }?.take(100)
                ?: "SMS"
            val ts = matched?.receivedAtMillis?.takeIf { it > 0L }
                ?: cached?.timestamp?.takeIf { it > 0L }
                ?: tx.transactionDateMillis.coerceAtLeast(1L)
            updatedCount++
            tx.copy(
                rawSmsSender = sender,
                rawSmsBody = body,
                rawSmsReceivedAtMillis = ts,
                updatedAt = Timestamp.now()
            )
        }
        if (updatedCount > 0) {
            expensesFlow.value = updatedExpenses
            saveExpenses(updatedExpenses)
        }
        updatedCount
    }

    fun ensureDefaultDataForUser(context: Context, user: LocalAuthUser) {
        ensureInitialized(context)
        val currentProfiles = profilesFlow.value.toMutableMap()
        val currentHouseholds = householdsFlow.value.toMutableMap()

        // Pre-seed a shared 2-member household for the built-in mock accounts (`test` & `family`)
        // so Family Budget color badges, member filter pills, and Personal/Family toggling work immediately.
        val isTestUser = LocalAccountSessionManager.isBuiltInTestUid(user.uid)
        val defaultHouseholdId = if (isTestUser) LocalAccountSessionManager.DEFAULT_TEST_HOUSEHOLD_ID else ""
        val primaryMockUser = LocalAccountSessionManager.builtInTestPrimaryUser()
        val familyMockUser = LocalAccountSessionManager.builtInTestFamilyUser()

        if (isTestUser) {
            val allTestMemberUids = listOf(primaryMockUser.uid, familyMockUser.uid)
            val allTestMemberNames = mapOf(
                primaryMockUser.uid to primaryMockUser.displayName,
                familyMockUser.uid to familyMockUser.displayName
            )
            val allTestMemberEmails = mapOf(
                primaryMockUser.uid to primaryMockUser.email,
                familyMockUser.uid to familyMockUser.email
            )

            val existingHh = currentHouseholds[defaultHouseholdId]
            if (existingHh == null) {
                currentHouseholds[defaultHouseholdId] = Household(
                    id = defaultHouseholdId,
                    name = "Test Family Home",
                    ownerUid = primaryMockUser.uid,
                    joinCode = "TEST01",
                    memberUids = allTestMemberUids,
                    memberNames = allTestMemberNames,
                    memberEmails = allTestMemberEmails,
                    invitedEmails = emptyList(),
                    monthlyBudgetLimit = 0.0,
                    currencySymbol = "₹",
                    createdAt = Timestamp.now(),
                    updatedAt = Timestamp.now()
                )
                householdsFlow.value = currentHouseholds
                saveHouseholds(currentHouseholds)
            } else {
                // Upgrade existing mock household so Mock Family Member is automatically included
                val needsMemberUpgrade = familyMockUser.uid !in existingHh.memberUids ||
                    primaryMockUser.uid !in existingHh.memberUids ||
                    existingHh.memberNames[familyMockUser.uid].isNullOrBlank()
                val needsBudgetReset = existingHh.monthlyBudgetLimit == 75000.0
                if (needsMemberUpgrade || needsBudgetReset) {
                    currentHouseholds[defaultHouseholdId] = existingHh.copy(
                        memberUids = (existingHh.memberUids + allTestMemberUids).distinct(),
                        memberNames = allTestMemberNames + existingHh.memberNames,
                        memberEmails = allTestMemberEmails + existingHh.memberEmails,
                        monthlyBudgetLimit = if (needsBudgetReset) 0.0 else existingHh.monthlyBudgetLimit,
                        updatedAt = Timestamp.now()
                    )
                    householdsFlow.value = currentHouseholds
                    saveHouseholds(currentHouseholds)
                }
            }

            // Ensure profiles exist for both built-in mock users
            var profilesChanged = false
            listOf(primaryMockUser, familyMockUser).forEach { mockUser ->
                val existingProf = currentProfiles[mockUser.uid]
                if (existingProf == null) {
                    currentProfiles[mockUser.uid] = UserProfile(
                        id = mockUser.uid,
                        uid = mockUser.uid,
                        email = mockUser.email,
                        displayName = mockUser.displayName,
                        photoUrl = "",
                        activeHouseholdId = defaultHouseholdId,
                        personalMonthlyBudget = 0.0,
                        currencySymbol = "₹",
                        createdAt = Timestamp.now(),
                        updatedAt = Timestamp.now()
                    )
                    profilesChanged = true
                } else if (existingProf.activeHouseholdId.isBlank() || existingProf.personalMonthlyBudget == 35000.0) {
                    currentProfiles[mockUser.uid] = existingProf.copy(
                        activeHouseholdId = existingProf.activeHouseholdId.ifBlank { defaultHouseholdId },
                        personalMonthlyBudget = if (existingProf.personalMonthlyBudget == 35000.0) 0.0 else existingProf.personalMonthlyBudget,
                        updatedAt = Timestamp.now()
                    )
                    profilesChanged = true
                }
            }
            if (profilesChanged) {
                profilesFlow.value = currentProfiles
                saveProfiles(currentProfiles)
            }

            seedMockDataForTestUser(primaryMockUser, defaultHouseholdId)
            seedMockDataForFamilyUser(familyMockUser, defaultHouseholdId)
            return
        }

        if (!currentProfiles.containsKey(user.uid)) {
            currentProfiles[user.uid] = UserProfile(
                id = user.uid,
                uid = user.uid,
                email = user.email,
                displayName = user.displayName,
                photoUrl = "",
                activeHouseholdId = defaultHouseholdId,
                personalMonthlyBudget = 0.0,
                currencySymbol = "₹",
                createdAt = Timestamp.now(),
                updatedAt = Timestamp.now()
            )
            profilesFlow.value = currentProfiles
            saveProfiles(currentProfiles)
        } else if (currentProfiles[user.uid]?.personalMonthlyBudget == 35000.0) {
            val existingProf = currentProfiles[user.uid]!!
            currentProfiles[user.uid] = existingProf.copy(personalMonthlyBudget = 0.0)
            profilesFlow.value = currentProfiles
            saveProfiles(currentProfiles)
        }
    }

    private fun seedMockDataForTestUser(user: LocalAuthUser, householdId: String) {
        seedDefaultAccountsIfEmpty(user)
        val householdMemberUids = listOf(
            LocalAccountSessionManager.DEFAULT_TEST_UID,
            LocalAccountSessionManager.DEFAULT_TEST_FAMILY_UID
        )

        // Backfill memberUids on any previously seeded Mock User shared transactions so Mock Family sees them
        val existingExpenses = expensesFlow.value
        val needsMemberBackfill = existingExpenses.any {
            it.userId == user.uid &&
                it.householdId == householdId &&
                it.visibility == "SHARED" &&
                LocalAccountSessionManager.DEFAULT_TEST_FAMILY_UID !in it.memberUids
        }
        if (needsMemberBackfill) {
            val backfilled = existingExpenses.map { tx ->
                if (tx.userId == user.uid && tx.householdId == householdId && tx.visibility == "SHARED") {
                    tx.copy(memberUids = (tx.memberUids + householdMemberUids).distinct())
                } else {
                    tx
                }
            }
            expensesFlow.value = backfilled
            saveExpenses(backfilled)
        }

        // Seed realistic mock transactions across past 3 months for the primary Test/Demo user
        if (expensesFlow.value.none { it.userId == user.uid }) {
            val mockList = mutableListOf<ExpenseTransaction>()
            val rawMapUpdates = smsRawMapFlow.value.toMutableMap()

            data class MockItemDef(
                val monthOffset: Int,
                val dayOfMonth: Int,
                val hour: Int,
                val title: String,
                val amount: Double,
                val type: String,
                val category: String,
                val accountName: String,
                val paymentMode: String,
                val isShared: Boolean,
                val sender: String,
                val smsBody: String,
                val ref: String
            )

            val mockDefs = listOf(
                // Month 0 (Current Month)
                MockItemDef(0, 1, 10, "Infosys Tech Ltd Salary", 85000.0, "INCOME", "Salary & Income", "HDFC Salary A/c", "BANK", true, "VM-HDFCBK", "Rs. 85,000.00 credited to your A/c XX4321 on 01-11-2026 by INFOSYS TECH LTD SALARY NEFT Ref 9911223344. Avl Bal: Rs. 1,02,450.00.", "9911223344"),
                MockItemDef(0, 3, 11, "Apartment Rent", 24000.0, "EXPENSE", "Rent & Housing", "HDFC Salary A/c", "BANK", true, "VM-HDFCBK", "Rs. 24,000.00 debited from A/c XX4321 on 03-11-2026 to LANDLORD RENT via NEFT Ref 7766554433. Avl Bal: Rs. 78,450.00.", "7766554433"),
                MockItemDef(0, 5, 16, "Nature's Basket Groceries", 3450.0, "EXPENSE", "Groceries", "HDFC Salary A/c", "UPI", true, "VM-HDFCBK", "Rs. 3,450.00 debited from A/c XX4321 on 05-11-2026 at Nature's Basket via UPI Ref 8877665544. Avl Bal: Rs. 75,000.00.", "8877665544"),
                MockItemDef(0, 7, 9, "Blue Tokai Coffee Roasters", 380.0, "EXPENSE", "Food & Dining", "ICICI Savings A/c", "UPI", false, "VM-ICICIB", "Rs. 380.00 debited from A/c XX9012 on 07-11-2026 at Blue Tokai Coffee via UPI Ref 3344556677. Avl Bal: Rs. 35,220.00.", "3344556677"),
                MockItemDef(0, 9, 14, "Shell Petrol Pump", 2800.0, "EXPENSE", "Fuel & Travel", "Axis Neo Credit Card", "CARD", true, "AX-AXISBK", "Alert: Rs. 2,800.00 spent on Axis Card 7788 at Shell Petrol Pump on 09-11-2026. Avail Limit: Rs. 1,47,200.00.", "TX778809"),
                MockItemDef(0, 11, 18, "Apollo Pharmacy", 850.0, "EXPENSE", "Health & Fitness", "HDFC Salary A/c", "UPI", true, "VM-HDFCBK", "Rs. 850.00 debited from A/c XX4321 on 11-11-2026 at Apollo Pharmacy via UPI Ref 1122334455. Avl Bal: Rs. 74,150.00.", "1122334455"),
                MockItemDef(0, 13, 20, "Swiggy Gourmet Dinner", 1240.0, "EXPENSE", "Food & Dining", "HDFC Salary A/c", "UPI", true, "VM-HDFCBK", "Rs. 1,240.00 debited from A/c XX4321 on 13-11-2026 at Swiggy via UPI Ref 4433221100. Avl Bal: Rs. 72,910.00.", "4433221100"),
                MockItemDef(0, 15, 12, "Tata Power Electricity Bill", 2100.0, "EXPENSE", "Bills & Utilities", "ICICI Savings A/c", "UPI", true, "VM-ICICIB", "Rs. 2,100.00 debited from A/c XX9012 on 15-11-2026 to Tata Power Electricity Bill via UPI Ref 5566778899. Avl Bal: Rs. 33,120.00.", "5566778899"),
                MockItemDef(0, 17, 17, "Zara Clothing & Apparel", 4500.0, "EXPENSE", "Shopping", "Axis Neo Credit Card", "CARD", false, "AX-AXISBK", "Alert: Rs. 4,500.00 spent on Axis Card 7788 at Zara Clothing on 17-11-2026. Avail Limit: Rs. 1,42,700.00.", "TX778817"),
                MockItemDef(0, 19, 15, "Local Bakery Treat", 450.0, "EXPENSE", "Food & Dining", "Cash Pocket", "CASH", false, "", "", "CSH019"),

                // Month -1 (Previous Month)
                MockItemDef(-1, 1, 10, "Infosys Tech Ltd Salary", 85000.0, "INCOME", "Salary & Income", "HDFC Salary A/c", "BANK", true, "VM-HDFCBK", "Rs. 85,000.00 credited to your A/c XX4321 on 01-10-2026 by INFOSYS TECH LTD SALARY NEFT Ref 9900112233. Avl Bal: Rs. 98,200.00.", "9900112233"),
                MockItemDef(-1, 3, 11, "Apartment Rent", 24000.0, "EXPENSE", "Rent & Housing", "HDFC Salary A/c", "BANK", true, "VM-HDFCBK", "Rs. 24,000.00 debited from A/c XX4321 on 03-10-2026 to LANDLORD RENT via NEFT Ref 7755443322. Avl Bal: Rs. 74,200.00.", "7755443322"),
                MockItemDef(-1, 6, 17, "BigBasket Monthly Grocery", 4200.0, "EXPENSE", "Groceries", "HDFC Salary A/c", "UPI", true, "VM-HDFCBK", "Rs. 4,200.00 debited from A/c XX4321 on 06-10-2026 at BigBasket via UPI Ref 8844332211. Avl Bal: Rs. 70,000.00.", "8844332211"),
                MockItemDef(-1, 8, 9, "Starbucks Coffee", 450.0, "EXPENSE", "Food & Dining", "ICICI Savings A/c", "UPI", false, "VM-ICICIB", "Rs. 450.00 debited from A/c XX9012 on 08-10-2026 at Starbucks via UPI Ref 3322110099. Avl Bal: Rs. 36,000.00.", "3322110099"),
                MockItemDef(-1, 12, 14, "HPCL Fuel Station", 2500.0, "EXPENSE", "Fuel & Travel", "Axis Neo Credit Card", "CARD", true, "AX-AXISBK", "Alert: Rs. 2,500.00 spent on Axis Card 7788 at HPCL Fuel Station on 12-10-2026. Avail Limit: Rs. 1,47,500.00.", "TX778812"),
                MockItemDef(-1, 15, 20, "Swiggy Weekend Family Meal", 1650.0, "EXPENSE", "Food & Dining", "HDFC Salary A/c", "UPI", true, "VM-HDFCBK", "Rs. 1,650.00 debited from A/c XX4321 on 15-10-2026 at Swiggy via UPI Ref 4411009988. Avl Bal: Rs. 68,350.00.", "4411009988"),
                MockItemDef(-1, 18, 12, "Airtel Fiber Broadband Bill", 1180.0, "EXPENSE", "Bills & Utilities", "ICICI Savings A/c", "UPI", true, "VM-ICICIB", "Rs. 1,180.00 debited from A/c XX9012 on 18-10-2026 to Airtel Fiber Bill via UPI Ref 5544332211. Avl Bal: Rs. 34,820.00.", "5544332211"),
                MockItemDef(-1, 22, 19, "PVR Cinemas Movie Tickets", 1400.0, "EXPENSE", "Entertainment", "Axis Neo Credit Card", "CARD", false, "AX-AXISBK", "Alert: Rs. 1,400.00 spent on Axis Card 7788 at PVR Cinemas on 22-10-2026. Avail Limit: Rs. 1,46,100.00.", "TX778822"),

                // Month -2 (Two Months Ago)
                MockItemDef(-2, 1, 10, "Infosys Tech Ltd Salary", 85000.0, "INCOME", "Salary & Income", "HDFC Salary A/c", "BANK", true, "VM-HDFCBK", "Rs. 85,000.00 credited to your A/c XX4321 on 01-09-2026 by INFOSYS TECH LTD SALARY NEFT Ref 9988776655. Avl Bal: Rs. 92,000.00.", "9988776655"),
                MockItemDef(-2, 3, 11, "Apartment Rent", 24000.0, "EXPENSE", "Rent & Housing", "HDFC Salary A/c", "BANK", true, "VM-HDFCBK", "Rs. 24,000.00 debited from A/c XX4321 on 03-09-2026 to LANDLORD RENT via NEFT Ref 7744332211. Avl Bal: Rs. 68,000.00.", "7744332211"),
                MockItemDef(-2, 7, 16, "Spencer's Retail Groceries", 3900.0, "EXPENSE", "Groceries", "HDFC Salary A/c", "UPI", true, "VM-HDFCBK", "Rs. 3,900.00 debited from A/c XX4321 on 07-09-2026 at Spencers Retail via UPI Ref 8833221100. Avl Bal: Rs. 64,100.00.", "8833221100"),
                MockItemDef(-2, 11, 13, "City Fuel Station", 2400.0, "EXPENSE", "Fuel & Travel", "Axis Neo Credit Card", "CARD", true, "AX-AXISBK", "Alert: Rs. 2,400.00 spent on Axis Card 7788 at City Fuel Station on 11-09-2026. Avail Limit: Rs. 1,47,600.00.", "TX778811"),
                MockItemDef(-2, 16, 11, "Family Dental Clinic", 1500.0, "EXPENSE", "Health & Fitness", "HDFC Salary A/c", "UPI", true, "VM-HDFCBK", "Rs. 1,500.00 debited from A/c XX4321 on 16-09-2026 at Dental Care via UPI Ref 1100998877. Avl Bal: Rs. 62,600.00.", "1100998877"),
                MockItemDef(-2, 20, 20, "Barbeque Nation Family Dinner", 2800.0, "EXPENSE", "Food & Dining", "HDFC Salary A/c", "CARD", true, "VM-HDFCBK", "Rs. 2,800.00 spent on HDFC Debit Card XX4321 at Barbeque Nation on 20-09-2026. Avl Bal: Rs. 59,800.00.", "TX432120")
            )

            mockDefs.forEachIndexed { idx, def ->
                val cal = Calendar.getInstance().apply {
                    if (def.monthOffset != 0) {
                        add(Calendar.MONTH, def.monthOffset)
                    }
                    val maxDay = getActualMaximum(Calendar.DAY_OF_MONTH)
                    set(Calendar.DAY_OF_MONTH, def.dayOfMonth.coerceAtMost(maxDay))
                    set(Calendar.HOUR_OF_DAY, def.hour)
                    set(Calendar.MINUTE, 25)
                    set(Calendar.SECOND, 0)
                    set(Calendar.MILLISECOND, 0)
                }
                val txMillis = cal.timeInMillis
                val docId = "mock_tx_${idx + 1}"
                val hasSmsBacking = def.sender.isNotBlank() &&
                    !def.sender.equals("Cash", ignoreCase = true) &&
                    def.smsBody.isNotBlank()
                val sig = if (hasSmsBacking) "mock_sms_sig_${idx + 1}" else ""
                val targetHouseholdId = if (def.isShared) householdId else ""

                if (hasSmsBacking) {
                    rawMapUpdates[sig] = SmsRawRecord(
                        signature = sig,
                        sender = def.sender,
                        body = def.smsBody,
                        timestamp = txMillis
                    )
                }

                mockList.add(
                    ExpenseTransaction(
                        id = docId,
                        userId = user.uid,
                        userName = user.displayName,
                        householdId = targetHouseholdId,
                        title = def.title,
                        amount = def.amount,
                        type = def.type,
                        category = def.category,
                        accountName = def.accountName,
                        paymentMode = def.paymentMode,
                        tags = ExpenseTransaction.sanitizeTags(listOf(def.accountName.lowercase().replace(" ", "-"))),
                        notes = "",
                        visibility = if (def.isShared) "SHARED" else "PERSONAL",
                        smsSignature = sig,
                        referenceNumber = def.ref,
                        transactionDateMillis = txMillis,
                        memberUids = if (def.isShared) householdMemberUids else listOf(user.uid),
                        createdAt = Timestamp(Date(txMillis)),
                        updatedAt = Timestamp.now()
                    )
                )
            }

            smsRawMapFlow.value = rawMapUpdates
            saveSmsRawMap(rawMapUpdates)

            val updatedExpenses = (expensesFlow.value + mockList).sortedByDescending { it.transactionDateMillis }
            expensesFlow.value = updatedExpenses
            saveExpenses(updatedExpenses)
        }
    }

    private fun seedMockDataForFamilyUser(familyUser: LocalAuthUser, householdId: String) {
        seedDefaultFamilyAccountsIfEmpty(familyUser)

        if (expensesFlow.value.none { it.userId == familyUser.uid }) {
            val householdMemberUids = listOf(
                LocalAccountSessionManager.DEFAULT_TEST_UID,
                familyUser.uid
            )
            val mockList = mutableListOf<ExpenseTransaction>()
            val rawMapUpdates = smsRawMapFlow.value.toMutableMap()

            data class FamilyMockDef(
                val monthOffset: Int,
                val dayOfMonth: Int,
                val hour: Int,
                val title: String,
                val amount: Double,
                val type: String,
                val category: String,
                val accountName: String,
                val paymentMode: String,
                val isShared: Boolean,
                val sender: String,
                val smsBody: String,
                val ref: String
            )

            val familyDefs = listOf(
                // Month 0 (Current Month) — Shared Household + Personal
                FamilyMockDef(0, 2, 10, "TCS Monthly Salary", 78000.0, "INCOME", "Salary & Income", "SBI Savings A/c", "BANK", true, "VM-SBIBNK", "Rs. 78,000.00 credited to A/c XX6789 on 02-11-2026 by TCS SALARY NEFT Ref 6611223344. Avl Bal: Rs. 1,14,200.00.", "FAM9901"),
                FamilyMockDef(0, 4, 18, "Blinkit Fresh Groceries", 2180.0, "EXPENSE", "Groceries", "SBI Savings A/c", "UPI", true, "VM-SBIBNK", "Rs. 2,180.00 debited from A/c XX6789 on 04-11-2026 at Blinkit via UPI Ref 6622334455. Avl Bal: Rs. 1,12,020.00.", "FAM9902"),
                FamilyMockDef(0, 6, 13, "Zomato Weekend Family Brunch", 1860.0, "EXPENSE", "Food & Dining", "HDFC Regalia Card", "CARD", true, "VM-HDFCBK", "Alert: Rs. 1,860.00 spent on HDFC Regalia Card 3344 at Zomato on 06-11-2026. Avail Limit: Rs. 1,98,140.00.", "FAM9903"),
                FamilyMockDef(0, 8, 11, "JioFiber & Family OTT Bundle", 1499.0, "EXPENSE", "Bills & Utilities", "SBI Savings A/c", "UPI", true, "VM-SBIBNK", "Rs. 1,499.00 debited from A/c XX6789 on 08-11-2026 to JioFiber Broadband via UPI Ref 6633445566. Avl Bal: Rs. 1,10,521.00.", "FAM9904"),
                FamilyMockDef(0, 10, 16, "IKEA Home Kitchen Organizers", 3250.0, "EXPENSE", "Shopping", "HDFC Regalia Card", "CARD", true, "VM-HDFCBK", "Alert: Rs. 3,250.00 spent on HDFC Regalia Card 3344 at IKEA India on 10-11-2026. Avail Limit: Rs. 1,94,890.00.", "FAM9905"),
                FamilyMockDef(0, 12, 19, "MedPlus Family Health Pack", 940.0, "EXPENSE", "Health & Fitness", "SBI Savings A/c", "UPI", true, "VM-SBIBNK", "Rs. 940.00 debited from A/c XX6789 on 12-11-2026 at MedPlus Pharmacy via UPI Ref 6644556677. Avl Bal: Rs. 1,09,581.00.", "FAM9906"),
                FamilyMockDef(0, 14, 15, "IndianOil Highway Fuel", 2200.0, "EXPENSE", "Fuel & Travel", "HDFC Regalia Card", "CARD", true, "VM-HDFCBK", "Alert: Rs. 2,200.00 spent on HDFC Regalia Card 3344 at IndianOil on 14-11-2026. Avail Limit: Rs. 1,92,690.00.", "FAM9907"),
                FamilyMockDef(0, 16, 17, "Blinkit Cashback Reward", 180.0, "INCOME", "Cashback", "SBI Savings A/c", "UPI", true, "VM-SBIBNK", "Rs. 180.00 cashback credited to A/c XX6789 on 16-11-2026 from Blinkit Offer Ref 6655667788. Avl Bal: Rs. 1,09,761.00.", "FAM9908"),
                FamilyMockDef(0, 18, 12, "Nykaa Skincare Essentials", 1950.0, "EXPENSE", "Shopping", "HDFC Regalia Card", "CARD", false, "VM-HDFCBK", "Alert: Rs. 1,950.00 spent on HDFC Regalia Card 3344 at Nykaa on 18-11-2026.", "FAM9909"),
                FamilyMockDef(0, 20, 8, "Cult.fit Yoga Membership", 2400.0, "EXPENSE", "Health & Fitness", "SBI Savings A/c", "UPI", false, "VM-SBIBNK", "Rs. 2,400.00 debited from A/c XX6789 on 20-11-2026 to Cult.fit via UPI Ref 6677889900.", "FAM9910"),

                // Month -1 (Previous Month)
                FamilyMockDef(-1, 2, 10, "TCS Monthly Salary", 78000.0, "INCOME", "Salary & Income", "SBI Savings A/c", "BANK", true, "VM-SBIBNK", "Rs. 78,000.00 credited to A/c XX6789 on 02-10-2026 by TCS SALARY NEFT Ref 6511223344.", "FAM9801"),
                FamilyMockDef(-1, 5, 17, "DMart Monthly Pantry Haul", 3850.0, "EXPENSE", "Groceries", "SBI Savings A/c", "UPI", true, "VM-SBIBNK", "Rs. 3,850.00 debited from A/c XX6789 on 05-10-2026 at DMart via UPI Ref 6522334455.", "FAM9802"),
                FamilyMockDef(-1, 10, 20, "Mainland China Family Dinner", 2640.0, "EXPENSE", "Food & Dining", "HDFC Regalia Card", "CARD", true, "VM-HDFCBK", "Alert: Rs. 2,640.00 spent on HDFC Regalia Card 3344 at Mainland China on 10-10-2026.", "FAM9803"),
                FamilyMockDef(-1, 14, 11, "Society Maintenance & Water", 2800.0, "EXPENSE", "Bills & Utilities", "SBI Savings A/c", "UPI", true, "VM-SBIBNK", "Rs. 2,800.00 debited from A/c XX6789 on 14-10-2026 to Apartment Society via UPI Ref 6533445566.", "FAM9804"),
                FamilyMockDef(-1, 19, 16, "Decathlon Family Sports Gear", 2150.0, "EXPENSE", "Shopping", "HDFC Regalia Card", "CARD", true, "VM-HDFCBK", "Alert: Rs. 2,150.00 spent on HDFC Regalia Card 3344 at Decathlon on 19-10-2026.", "FAM9805"),
                FamilyMockDef(-1, 23, 18, "Kindle Store Books", 599.0, "EXPENSE", "Entertainment", "HDFC Regalia Card", "CARD", false, "VM-HDFCBK", "Alert: Rs. 599.00 spent on HDFC Regalia Card 3344 at Amazon Kindle on 23-10-2026.", "FAM9806"),

                // Month -2 (Two Months Ago)
                FamilyMockDef(-2, 2, 10, "TCS Monthly Salary", 78000.0, "INCOME", "Salary & Income", "SBI Savings A/c", "BANK", true, "VM-SBIBNK", "Rs. 78,000.00 credited to A/c XX6789 on 02-09-2026 by TCS SALARY NEFT Ref 6411223344.", "FAM9701"),
                FamilyMockDef(-2, 8, 17, "Reliance Fresh Produce", 3120.0, "EXPENSE", "Groceries", "SBI Savings A/c", "UPI", true, "VM-SBIBNK", "Rs. 3,120.00 debited from A/c XX6789 on 08-09-2026 at Reliance Fresh via UPI Ref 6422334455.", "FAM9702"),
                FamilyMockDef(-2, 15, 13, "Urban Company Deep Cleaning", 1899.0, "EXPENSE", "Bills & Utilities", "SBI Savings A/c", "UPI", true, "VM-SBIBNK", "Rs. 1,899.00 debited from A/c XX6789 on 15-09-2026 at Urban Company via UPI Ref 6433445566.", "FAM9703"),
                FamilyMockDef(-2, 21, 20, "Pizza Hut Family Movie Night", 1420.0, "EXPENSE", "Food & Dining", "HDFC Regalia Card", "CARD", true, "VM-HDFCBK", "Alert: Rs. 1,420.00 spent on HDFC Regalia Card 3344 at Pizza Hut on 21-09-2026.", "FAM9704")
            )

            familyDefs.forEachIndexed { idx, def ->
                val cal = Calendar.getInstance().apply {
                    if (def.monthOffset != 0) {
                        add(Calendar.MONTH, def.monthOffset)
                    }
                    val maxDay = getActualMaximum(Calendar.DAY_OF_MONTH)
                    set(Calendar.DAY_OF_MONTH, def.dayOfMonth.coerceAtMost(maxDay))
                    set(Calendar.HOUR_OF_DAY, def.hour)
                    set(Calendar.MINUTE, 15)
                    set(Calendar.SECOND, 0)
                    set(Calendar.MILLISECOND, 0)
                }
                val txMillis = cal.timeInMillis
                val docId = "mock_tx_family_${idx + 1}"
                val hasSmsBacking = def.sender.isNotBlank() && def.smsBody.isNotBlank()
                val sig = if (hasSmsBacking) "mock_sms_family_sig_${idx + 1}" else ""
                val targetHouseholdId = if (def.isShared) householdId else ""

                if (hasSmsBacking) {
                    rawMapUpdates[sig] = SmsRawRecord(
                        signature = sig,
                        sender = def.sender,
                        body = def.smsBody,
                        timestamp = txMillis
                    )
                }

                mockList.add(
                    ExpenseTransaction(
                        id = docId,
                        userId = familyUser.uid,
                        userName = familyUser.displayName,
                        householdId = targetHouseholdId,
                        title = def.title,
                        amount = def.amount,
                        type = def.type,
                        category = def.category,
                        accountName = def.accountName,
                        paymentMode = def.paymentMode,
                        tags = ExpenseTransaction.sanitizeTags(listOf(def.accountName.lowercase().replace(" ", "-"))),
                        notes = "",
                        visibility = if (def.isShared) "SHARED" else "PERSONAL",
                        smsSignature = sig,
                        referenceNumber = def.ref,
                        transactionDateMillis = txMillis,
                        memberUids = if (def.isShared) householdMemberUids else listOf(familyUser.uid),
                        createdAt = Timestamp(Date(txMillis)),
                        updatedAt = Timestamp.now()
                    )
                )
            }

            smsRawMapFlow.value = rawMapUpdates
            saveSmsRawMap(rawMapUpdates)

            val updatedExpenses = (expensesFlow.value + mockList).sortedByDescending { it.transactionDateMillis }
            expensesFlow.value = updatedExpenses
            saveExpenses(updatedExpenses)
        }
    }

    private fun seedDefaultAccountsIfEmpty(user: LocalAuthUser) {
        if (accountsFlow.value.none { it.userId == user.uid }) {
            val defaultAccounts = listOf(
                FinancialAccount(
                    id = "${user.uid}_hdfc_salary_4321",
                    userId = user.uid,
                    name = "HDFC Salary A/c",
                    bankName = "HDFC Bank",
                    accountType = "BANK",
                    lastFourDigits = "4321",
                    balance = 84250.0,
                    creditLimit = 0.0,
                    isSharedVisible = true
                ),
                FinancialAccount(
                    id = "${user.uid}_icici_savings_9012",
                    userId = user.uid,
                    name = "ICICI Savings A/c",
                    bankName = "ICICI Bank",
                    accountType = "BANK",
                    lastFourDigits = "9012",
                    balance = 35600.0,
                    creditLimit = 0.0,
                    isSharedVisible = true
                ),
                FinancialAccount(
                    id = "${user.uid}_axis_card_7788",
                    userId = user.uid,
                    name = "Axis Neo Credit Card",
                    bankName = "Axis Bank",
                    accountType = "CREDIT_CARD",
                    lastFourDigits = "7788",
                    balance = 14200.0,
                    creditLimit = 150000.0,
                    isSharedVisible = true
                ),
                FinancialAccount(
                    id = "${user.uid}_cash_wallet_0000",
                    userId = user.uid,
                    name = "Cash Pocket",
                    bankName = "Cash",
                    accountType = "CASH",
                    lastFourDigits = "0000",
                    balance = 5400.0,
                    creditLimit = 0.0,
                    isSharedVisible = true
                ),
                FinancialAccount(
                    id = "${user.uid}_paytm_wallet",
                    userId = user.uid,
                    name = "Paytm Wallet",
                    bankName = "Paytm",
                    accountType = "WALLET",
                    lastFourDigits = "",
                    balance = 2450.0,
                    creditLimit = 0.0,
                    isSharedVisible = true
                ),
                FinancialAccount(
                    id = "${user.uid}_hdfc_debit_5512",
                    userId = user.uid,
                    name = "HDFC Millennia Debit Card",
                    bankName = "HDFC Bank",
                    accountType = "DEBIT_CARD",
                    lastFourDigits = "5512",
                    balance = 84250.0,
                    creditLimit = 0.0,
                    linkedBankAccountId = "${user.uid}_hdfc_salary_4321",
                    linkedBankAccountName = "HDFC Salary A/c",
                    isSharedVisible = true
                )
            )
            val merged = accountsFlow.value + defaultAccounts
            accountsFlow.value = merged
            saveAccounts(merged)
        }
    }

    private fun seedDefaultFamilyAccountsIfEmpty(familyUser: LocalAuthUser) {
        if (accountsFlow.value.none { it.userId == familyUser.uid }) {
            val familyAccounts = listOf(
                FinancialAccount(
                    id = "${familyUser.uid}_sbi_savings_6789",
                    userId = familyUser.uid,
                    name = "SBI Savings A/c",
                    bankName = "State Bank of India",
                    accountType = "BANK",
                    lastFourDigits = "6789",
                    balance = 109761.0,
                    creditLimit = 0.0,
                    isSharedVisible = true
                ),
                FinancialAccount(
                    id = "${familyUser.uid}_hdfc_regalia_3344",
                    userId = familyUser.uid,
                    name = "HDFC Regalia Card",
                    bankName = "HDFC Bank",
                    accountType = "CREDIT_CARD",
                    lastFourDigits = "3344",
                    balance = 9260.0,
                    creditLimit = 200000.0,
                    isSharedVisible = true
                ),
                FinancialAccount(
                    id = "${familyUser.uid}_cash_wallet_0000",
                    userId = familyUser.uid,
                    name = "Cash Pocket",
                    bankName = "Cash",
                    accountType = "CASH",
                    lastFourDigits = "0000",
                    balance = 3800.0,
                    creditLimit = 0.0,
                    isSharedVisible = true
                )
            )
            val merged = accountsFlow.value + familyAccounts
            accountsFlow.value = merged
            saveAccounts(merged)
        }
    }

    // --- OBSERVERS ---

    fun observeUserProfile(userId: String): Flow<UserProfile?> =
        profilesFlow.map { it[userId] }

    fun getUserProfileOnce(userId: String): UserProfile? =
        profilesFlow.value[userId]

    fun observeHousehold(householdId: String): Flow<Household?> =
        householdsFlow.map { it[householdId] }

    fun getHouseholdOnce(householdId: String): Household? =
        householdsFlow.value[householdId]

    fun getCachedHouseholdForUser(uid: String): Household? {
        if (uid.isBlank()) return null
        val profile = profilesFlow.value[uid] ?: return null
        val hid = profile.activeHouseholdId
        if (hid.isBlank()) return null
        val household = householdsFlow.value[hid] ?: return null
        return if (household.memberUids.isEmpty() || uid in household.memberUids) {
            household
        } else {
            null
        }
    }

    fun cacheRemoteUserProfile(profile: UserProfile) = synchronized(storeLock) {
        val uid = profile.uid.ifBlank { profile.id }.trim()
        if (uid.isBlank()) return@synchronized
        val current = profilesFlow.value.toMutableMap()
        val existing = current[uid]
        val normalized = profile.copy(
            id = profile.id.ifBlank { uid },
            uid = uid,
            displayName = profile.displayName.ifBlank { existing?.displayName.orEmpty() },
            email = profile.email.ifBlank { existing?.email.orEmpty() },
            photoUrl = profile.photoUrl.ifBlank { existing?.photoUrl.orEmpty() },
            currencySymbol = profile.currencySymbol.ifBlank { existing?.currencySymbol ?: "₹" }
        )
        if (existing == null ||
            existing.activeHouseholdId != normalized.activeHouseholdId ||
            existing.displayName != normalized.displayName ||
            existing.email != normalized.email ||
            existing.personalMonthlyBudget != normalized.personalMonthlyBudget ||
            existing.currencySymbol != normalized.currencySymbol ||
            existing.photoUrl != normalized.photoUrl
        ) {
            current[uid] = normalized
            profilesFlow.value = current
            saveProfiles(current)
        }
    }

    fun cacheRemoteHousehold(household: Household, activeUid: String? = null) = synchronized(storeLock) {
        if (household.id.isBlank()) return@synchronized
        val hMap = householdsFlow.value.toMutableMap()
        val existing = hMap[household.id]
        if (existing == null ||
            existing.name != household.name ||
            existing.ownerUid != household.ownerUid ||
            existing.joinCode != household.joinCode ||
            existing.memberUids != household.memberUids ||
            existing.memberNames != household.memberNames ||
            existing.memberEmails != household.memberEmails ||
            existing.invitedEmails != household.invitedEmails ||
            existing.monthlyBudgetLimit != household.monthlyBudgetLimit ||
            existing.currencySymbol != household.currencySymbol
        ) {
            hMap[household.id] = household
            householdsFlow.value = hMap
            saveHouseholds(hMap)
        }
        val uid = activeUid?.trim().orEmpty()
        if (uid.isNotBlank() && (household.memberUids.isEmpty() || uid in household.memberUids)) {
            val pMap = profilesFlow.value.toMutableMap()
            val prof = pMap[uid]
            if (prof != null && prof.activeHouseholdId != household.id) {
                pMap[uid] = prof.copy(activeHouseholdId = household.id, updatedAt = Timestamp.now())
                profilesFlow.value = pMap
                saveProfiles(pMap)
            } else if (prof == null) {
                pMap[uid] = UserProfile(
                    id = uid,
                    uid = uid,
                    email = household.memberEmails[uid].orEmpty(),
                    displayName = household.memberNames[uid].orEmpty().ifBlank { "Family Member" },
                    activeHouseholdId = household.id,
                    currencySymbol = household.currencySymbol.ifBlank { "₹" },
                    createdAt = Timestamp.now(),
                    updatedAt = Timestamp.now()
                )
                profilesFlow.value = pMap
                saveProfiles(pMap)
            }
        }
    }

    fun observeEmailInvitedHouseholds(userEmail: String): Flow<List<Household>> {
        val norm = userEmail.trim().lowercase()
        return householdsFlow.map { map ->
            map.values.filter { h -> h.invitedEmails.any { it.equals(norm, ignoreCase = true) } }
        }
    }

    fun getExpenseByIdOnce(expenseId: String): ExpenseTransaction? {
        val target = expenseId.trim()
        if (target.isBlank()) return null
        val targetClean = target.removePrefix("sms_")
        return expensesFlow.value.firstOrNull { tx ->
            tx.id == target ||
                tx.id.removePrefix("sms_") == targetClean ||
                (tx.smsSignature.isNotBlank() && (
                    tx.smsSignature == target ||
                        tx.smsSignature.removePrefix("sms_") == targetClean
                    ))
        }
    }

    fun markPendingCloudSync(uid: String, expenseId: String) = synchronized(storeLock) {
        if (uid.isBlank() || expenseId.isBlank()) return@synchronized
        val key = "$uid|$expenseId"
        if (pendingCloudSyncKeys.add(key)) {
            prefs()?.edit()?.putStringSet(KEY_PENDING_CLOUD_SYNC, pendingCloudSyncKeys.toSet())?.apply()
        }
    }

    fun clearPendingCloudSync(uid: String, expenseId: String) = synchronized(storeLock) {
        if (uid.isBlank() || expenseId.isBlank()) return@synchronized
        val cleanId = expenseId.removePrefix("sms_")
        val removed = pendingCloudSyncKeys.removeAll { entry ->
            entry == "$uid|$expenseId" ||
                entry == "$uid|sms_$cleanId" ||
                entry == "$uid|$cleanId"
        }
        if (removed) {
            prefs()?.edit()?.putStringSet(KEY_PENDING_CLOUD_SYNC, pendingCloudSyncKeys.toSet())?.apply()
        }
    }

    fun isPendingCloudSync(uid: String, expenseId: String): Boolean = synchronized(storeLock) {
        if (uid.isBlank() || expenseId.isBlank()) return@synchronized false
        val cleanId = expenseId.removePrefix("sms_")
        pendingCloudSyncKeys.any { entry ->
            entry == "$uid|$expenseId" ||
                entry == "$uid|sms_$cleanId" ||
                entry == "$uid|$cleanId"
        }
    }

    fun getPendingCloudSyncExpenses(uid: String): List<ExpenseTransaction> = synchronized(storeLock) {
        if (uid.isBlank()) return@synchronized emptyList()
        val prefix = "$uid|"
        val pendingIds = pendingCloudSyncKeys
            .filter { it.startsWith(prefix) }
            .map { it.removePrefix(prefix) }
            .toSet()
        if (pendingIds.isEmpty()) return@synchronized emptyList()
        val pendingCleanIds = pendingIds.map { it.removePrefix("sms_") }.toSet()
        expensesFlow.value
            .filter { tx ->
                tx.userId == uid && (
                    tx.id in pendingIds ||
                        tx.id.removePrefix("sms_") in pendingCleanIds ||
                        (tx.smsSignature.isNotBlank() && tx.smsSignature.removePrefix("sms_") in pendingCleanIds)
                    )
            }
            .sortedBy { it.transactionDateMillis }
    }

    fun getExpensesForUserOrHouseholdOnce(userId: String, householdId: String): List<ExpenseTransaction> =
        expensesFlow.value.filter {
            it.userId == userId || (householdId.isNotBlank() && it.householdId == householdId)
        }

    fun observePersonalExpenses(userId: String): Flow<List<ExpenseTransaction>> =
        expensesFlow.map { list ->
            if (userId.isBlank()) {
                emptyList()
            } else {
                list.filter { it.userId == userId && it.visibility == "PERSONAL" }
                    .sortedByDescending { it.transactionDateMillis }
            }
        }

    fun observeSharedExpenses(householdId: String): Flow<List<ExpenseTransaction>> =
        expensesFlow.map { list ->
            if (householdId.isBlank()) {
                emptyList()
            } else {
                list.filter { it.householdId == householdId && it.visibility == "SHARED" }
                    .sortedByDescending { it.transactionDateMillis }
            }
        }

    fun observePersonalCategoryBudgets(userId: String): Flow<List<CategoryBudget>> =
        budgetsFlow.map { list ->
            if (userId.isBlank()) emptyList() else list.filter { it.userId == userId && it.householdId.isBlank() }
        }

    fun observeSharedCategoryBudgets(householdId: String): Flow<List<CategoryBudget>> =
        budgetsFlow.map { list ->
            if (householdId.isBlank()) emptyList() else list.filter { it.householdId == householdId }
        }

    fun observeAccounts(userId: String): Flow<List<FinancialAccount>> =
        accountsFlow.map { list ->
            if (userId.isBlank()) emptyList() else list.filter { it.userId == userId }
        }

    // --- MUTATIONS ---

    fun ensureUserProfile(
        uid: String,
        displayName: String,
        email: String,
        photoUrl: String = ""
    ): UserProfile {
        val current = profilesFlow.value.toMutableMap()
        val existing = current[uid]
        if (existing != null) return existing

        val defaultHid = if (LocalAccountSessionManager.isBuiltInTestUid(uid)) {
            LocalAccountSessionManager.DEFAULT_TEST_HOUSEHOLD_ID
        } else {
            ""
        }

        val created = UserProfile(
            id = uid,
            uid = uid,
            email = email,
            displayName = displayName.ifBlank { "Test User" },
            photoUrl = photoUrl,
            activeHouseholdId = defaultHid,
            personalMonthlyBudget = 0.0,
            currencySymbol = "₹",
            createdAt = Timestamp.now(),
            updatedAt = Timestamp.now()
        )
        current[uid] = created
        profilesFlow.value = current
        saveProfiles(current)
        return created
    }

    fun updatePersonalBudgetSettings(
        uid: String,
        personalMonthlyBudget: Double,
        currencySymbol: String
    ) {
        val cleanCurrency = currencySymbol.trim().ifBlank { "₹" }.take(10)
        val current = profilesFlow.value.toMutableMap()
        val existing = current[uid] ?: ensureUserProfile(uid, "Test User", "")
        val updatedProfile = existing.copy(
            personalMonthlyBudget = personalMonthlyBudget.coerceAtLeast(0.0),
            currencySymbol = cleanCurrency,
            updatedAt = Timestamp.now()
        )
        current[uid] = updatedProfile
        profilesFlow.value = current
        saveProfiles(current)

        val hid = updatedProfile.activeHouseholdId
        if (hid.isNotBlank()) {
            val hMap = householdsFlow.value.toMutableMap()
            val curHh = hMap[hid]
            if (curHh != null && curHh.currencySymbol != cleanCurrency) {
                hMap[hid] = curHh.copy(currencySymbol = cleanCurrency, updatedAt = Timestamp.now())
                householdsFlow.value = hMap
                saveHouseholds(hMap)
            }
        }
    }

    fun updatePreferredCurrency(
        uid: String,
        currencySymbol: String,
        household: Household?
    ) {
        val cleanCurrency = currencySymbol.trim().ifBlank { "₹" }.take(10)
        val current = profilesFlow.value.toMutableMap()
        val existing = current[uid] ?: ensureUserProfile(uid, "Test User", "")
        current[uid] = existing.copy(
            currencySymbol = cleanCurrency,
            updatedAt = Timestamp.now()
        )
        profilesFlow.value = current
        saveProfiles(current)

        val targetHouseholdId = household?.id?.ifBlank { existing.activeHouseholdId } ?: existing.activeHouseholdId
        if (targetHouseholdId.isNotBlank()) {
            val hMap = householdsFlow.value.toMutableMap()
            val curHh = hMap[targetHouseholdId]
            if (curHh != null) {
                hMap[targetHouseholdId] = curHh.copy(
                    currencySymbol = cleanCurrency,
                    updatedAt = Timestamp.now()
                )
                householdsFlow.value = hMap
                saveHouseholds(hMap)
            }
        }
    }

    fun updateUserDisplayName(
        uid: String,
        newDisplayName: String,
        household: Household?
    ) {
        val cleanName = newDisplayName.trim().ifBlank { return }.take(100)
        val currentProfiles = profilesFlow.value.toMutableMap()
        val existing = currentProfiles[uid] ?: ensureUserProfile(uid, cleanName, "")
        currentProfiles[uid] = existing.copy(
            displayName = cleanName,
            updatedAt = Timestamp.now()
        )
        profilesFlow.value = currentProfiles
        saveProfiles(currentProfiles)

        if (household != null) {
            val hMap = householdsFlow.value.toMutableMap()
            val curHh = hMap[household.id]
            if (curHh != null) {
                val updatedNames = curHh.memberNames.toMutableMap().apply {
                    put(uid, cleanName)
                }
                hMap[household.id] = curHh.copy(
                    memberNames = updatedNames,
                    updatedAt = Timestamp.now()
                )
                householdsFlow.value = hMap
                saveHouseholds(hMap)
            }
        }

        val updatedExpenses = expensesFlow.value.map { tx ->
            if (tx.userId == uid) tx.copy(userName = cleanName) else tx
        }
        expensesFlow.value = updatedExpenses
        saveExpenses(updatedExpenses)
    }

    fun createHousehold(
        uid: String,
        name: String,
        monthlyBudgetLimit: Double,
        currencySymbol: String,
        userDisplayName: String,
        userEmail: String
    ): Household {
        val chars = "ABCDEFGHJKLMNPQRSTUVWXYZ23456789"
        val joinCode = (1..6).map { chars.random() }.joinToString("")
        val hid = "local_hh_${UUID.randomUUID().toString().take(8)}"
        val cleanName = name.trim().ifBlank { "Our Family Budget" }.take(100)
        val cleanUser = userDisplayName.trim().ifBlank { "Member" }.take(100)
        val cleanEmail = userEmail.trim().lowercase().take(200)

        val household = Household(
            id = hid,
            name = cleanName,
            ownerUid = uid,
            joinCode = joinCode,
            memberUids = listOf(uid),
            memberNames = mapOf(uid to cleanUser),
            memberEmails = mapOf(uid to cleanEmail),
            invitedEmails = emptyList(),
            monthlyBudgetLimit = monthlyBudgetLimit.coerceAtLeast(0.0),
            currencySymbol = currencySymbol.ifBlank { "₹" }.take(10),
            createdAt = Timestamp.now(),
            updatedAt = Timestamp.now()
        )

        val hMap = householdsFlow.value.toMutableMap()
        hMap[hid] = household
        householdsFlow.value = hMap
        saveHouseholds(hMap)

        val pMap = profilesFlow.value.toMutableMap()
        val prof = pMap[uid] ?: ensureUserProfile(uid, cleanUser, cleanEmail)
        pMap[uid] = prof.copy(activeHouseholdId = hid, updatedAt = Timestamp.now())
        profilesFlow.value = pMap
        saveProfiles(pMap)

        return household
    }

    fun joinHouseholdByCode(
        uid: String,
        rawJoinCode: String,
        userDisplayName: String,
        userEmail: String
    ): String {
        val code = rawJoinCode.trim().uppercase()
        val match = householdsFlow.value.values.firstOrNull { it.joinCode.equals(code, ignoreCase = true) }
            ?: throw IllegalArgumentException("No household found with code $code.")
        return joinHouseholdById(uid, match.id, userDisplayName, userEmail)
    }

    fun joinHouseholdById(
        uid: String,
        householdId: String,
        userDisplayName: String,
        userEmail: String
    ): String {
        val hMap = householdsFlow.value.toMutableMap()
        val current = hMap[householdId] ?: throw IllegalArgumentException("Household no longer exists.")
        val updatedMembers = (current.memberUids + uid).distinct()
        val updatedNames = current.memberNames.toMutableMap().apply {
            put(uid, userDisplayName.ifBlank { "Family Member" })
        }
        val normEmail = userEmail.trim().lowercase()
        val updatedEmails = current.memberEmails.toMutableMap().apply {
            put(uid, normEmail)
        }
        val updatedInvites = current.invitedEmails.filterNot { it.equals(normEmail, ignoreCase = true) }

        hMap[householdId] = current.copy(
            memberUids = updatedMembers,
            memberNames = updatedNames,
            memberEmails = updatedEmails,
            invitedEmails = updatedInvites,
            updatedAt = Timestamp.now()
        )
        householdsFlow.value = hMap
        saveHouseholds(hMap)

        val pMap = profilesFlow.value.toMutableMap()
        val prof = pMap[uid] ?: ensureUserProfile(uid, userDisplayName, normEmail)
        pMap[uid] = prof.copy(activeHouseholdId = householdId, updatedAt = Timestamp.now())
        profilesFlow.value = pMap
        saveProfiles(pMap)

        return householdId
    }

    fun inviteMemberByEmail(household: Household, inviteeEmail: String) {
        val norm = inviteeEmail.trim().lowercase()
        require(norm.contains("@")) { "Enter a valid email address." }
        val hMap = householdsFlow.value.toMutableMap()
        val current = hMap[household.id] ?: household
        hMap[household.id] = current.copy(
            invitedEmails = (current.invitedEmails + norm).distinct(),
            updatedAt = Timestamp.now()
        )
        householdsFlow.value = hMap
        saveHouseholds(hMap)
    }

    fun updateHouseholdSettings(
        householdId: String,
        name: String,
        monthlyBudgetLimit: Double,
        currencySymbol: String? = null
    ) {
        val hMap = householdsFlow.value.toMutableMap()
        val current = hMap[householdId] ?: return
        val nextCurrency = currencySymbol?.trim()?.takeIf { it.isNotBlank() }?.take(10)
            ?: current.currencySymbol.ifBlank { "₹" }
        hMap[householdId] = current.copy(
            name = name.trim().ifBlank { "Family Budget" },
            monthlyBudgetLimit = monthlyBudgetLimit.coerceAtLeast(0.0),
            currencySymbol = nextCurrency,
            updatedAt = Timestamp.now()
        )
        householdsFlow.value = hMap
        saveHouseholds(hMap)
    }

    fun clearActiveHouseholdId(uid: String) {
        val pMap = profilesFlow.value.toMutableMap()
        val prof = pMap[uid] ?: return
        if (prof.activeHouseholdId.isNotEmpty()) {
            pMap[uid] = prof.copy(activeHouseholdId = "", updatedAt = Timestamp.now())
            profilesFlow.value = pMap
            saveProfiles(pMap)
        }
    }

    fun leaveHousehold(uid: String, householdId: String) {
        val hMap = householdsFlow.value.toMutableMap()
        val current = hMap[householdId]
        if (current != null) {
            val remaining = current.memberUids.filter { it.isNotBlank() && it != uid }
            if (remaining.isEmpty()) {
                hMap.remove(householdId)
            } else {
                val newOwner = if (current.ownerUid == uid) remaining.first() else current.ownerUid
                val removedEmail = current.memberEmails[uid].orEmpty()
                hMap[householdId] = current.copy(
                    ownerUid = newOwner,
                    memberUids = remaining,
                    memberNames = current.memberNames.filterKeys { it != uid },
                    memberEmails = current.memberEmails.filterKeys { it != uid },
                    invitedEmails = if (removedEmail.isNotBlank()) {
                        current.invitedEmails.filterNot { it.equals(removedEmail, ignoreCase = true) }
                    } else {
                        current.invitedEmails
                    },
                    updatedAt = Timestamp.now()
                )
            }
            householdsFlow.value = hMap
            saveHouseholds(hMap)
        }
        clearActiveHouseholdId(uid)
    }

    fun removeMemberFromHousehold(requesterUid: String, householdId: String, targetUid: String) {
        val hMap = householdsFlow.value.toMutableMap()
        val current = hMap[householdId] ?: throw IllegalArgumentException("Household no longer exists.")
        require(current.ownerUid == requesterUid) { "Only the family owner can remove members." }
        require(targetUid != requesterUid) { "Use Leave Family to remove yourself." }
        require(targetUid in current.memberUids) { "Member is not part of this family." }

        val remaining = current.memberUids.filter { it.isNotBlank() && it != targetUid }
        val removedEmail = current.memberEmails[targetUid].orEmpty()
        hMap[householdId] = current.copy(
            memberUids = remaining,
            memberNames = current.memberNames.filterKeys { it != targetUid },
            memberEmails = current.memberEmails.filterKeys { it != targetUid },
            invitedEmails = if (removedEmail.isNotBlank()) {
                current.invitedEmails.filterNot { it.equals(removedEmail, ignoreCase = true) }
            } else {
                current.invitedEmails
            },
            updatedAt = Timestamp.now()
        )
        householdsFlow.value = hMap
        saveHouseholds(hMap)
        clearActiveHouseholdId(targetUid)
    }

    fun addExpense(
        uid: String,
        userName: String,
        household: Household?,
        title: String,
        amount: Double,
        type: String,
        category: String,
        accountName: String,
        paymentMode: String,
        tags: List<String>,
        notes: String,
        isShared: Boolean,
        smsSignature: String = "",
        rawSmsSender: String = "",
        rawSmsBody: String = "",
        rawSmsReceivedAtMillis: Long = 0L,
        linkedRawSmsMessages: List<String> = emptyList(),
        referenceNumber: String = "",
        isExcludedFromExpense: Boolean = false,
        transactionDateMillis: Long = System.currentTimeMillis(),
        customDocId: String? = null
    ): String {
        val effectiveShared = isShared && household != null
        val targetHouseholdId = if (effectiveShared) household!!.id else ""
        val memberUids = if (effectiveShared) (household!!.memberUids + uid).distinct() else listOf(uid)
        val docId = if (!customDocId.isNullOrBlank()) customDocId else "local_tx_${UUID.randomUUID().toString().take(12)}"

        val cleanTags = ExpenseTransaction.sanitizeTags(tags)

        val cachedRec = if (rawSmsBody.isBlank() && smsSignature.isNotBlank()) {
            getSmsRecordBySignature(smsSignature)
        } else {
            null
        }
        val resolvedRawSender = rawSmsSender.trim().ifBlank { cachedRec?.sender.orEmpty() }.take(100)
        val resolvedRawBody = rawSmsBody.trim().ifBlank { cachedRec?.body.orEmpty() }.take(2000)
        val resolvedRawTs = when {
            rawSmsReceivedAtMillis > 0L -> rawSmsReceivedAtMillis
            cachedRec != null && cachedRec.timestamp > 0L -> cachedRec.timestamp
            resolvedRawBody.isNotBlank() -> transactionDateMillis.coerceAtLeast(0L)
            else -> 0L
        }

        val tx = ExpenseTransaction(
            id = docId,
            userId = uid,
            userName = userName.ifBlank { "Me" }.take(100),
            householdId = targetHouseholdId,
            title = title.trim().ifBlank { category }.take(150),
            amount = amount.coerceAtLeast(0.01),
            type = if (type == "INCOME") "INCOME" else "EXPENSE",
            category = com.example.data.model.ExpenseCategories.normalizeCategory(category),
            accountName = accountName.ifBlank { "Cash" }.take(100),
            paymentMode = if (paymentMode in setOf("UPI", "BANK", "CARD", "WALLET", "CASH")) paymentMode else "UPI",
            tags = cleanTags,
            notes = notes.trim().take(500),
            visibility = if (effectiveShared) "SHARED" else "PERSONAL",
            smsSignature = smsSignature.take(200),
            rawSmsSender = resolvedRawSender,
            rawSmsBody = resolvedRawBody,
            rawSmsReceivedAtMillis = resolvedRawTs,
            linkedRawSmsMessages = linkedRawSmsMessages.filter { it.isNotBlank() }.distinct().take(20),
            referenceNumber = referenceNumber.take(100),
            isExcludedFromExpense = isExcludedFromExpense,
            transactionDateMillis = transactionDateMillis,
            memberUids = memberUids,
            createdAt = Timestamp.now(),
            updatedAt = Timestamp.now()
        )

        synchronized(storeLock) {
            val withoutSameDocOrSig = expensesFlow.value.filterNot { existing ->
                existing.id == docId ||
                    (smsSignature.isNotBlank() && (
                        existing.smsSignature.removePrefix("sms_") == smsSignature.removePrefix("sms_") ||
                            existing.linkedSmsSignatures.any { it.removePrefix("sms_") == smsSignature.removePrefix("sms_") }
                        ))
            }
            val updated = deduplicateSmsExpenses(withoutSameDocOrSig + tx)
            expensesFlow.value = updated
            saveExpenses(updated)
        }
        return docId
    }

    fun batchImportSmsCandidates(
        uid: String,
        candidates: List<SmsCandidate>,
        userName: String,
        household: Household?,
        shareByDefault: Boolean = true
    ): Int = synchronized(storeLock) {
        if (candidates.isEmpty()) return 0
        val effectiveShared = shareByDefault && household != null
        val targetHouseholdId = if (effectiveShared) household!!.id else ""
        val memberUids = if (effectiveShared) (household!!.memberUids + uid).distinct() else listOf(uid)

        val sortedCandidates = candidates.sortedBy { it.parsed.timestamp }
        val currentMap = expensesFlow.value.associateBy { it.id }.toMutableMap()
        val alreadyLinkedSignatures = getAllExistingSmsSignatures(uid).toMutableSet()
        val existingBodyTimestamps = mutableMapOf<String, MutableList<Long>>()
        expensesFlow.value
            .filter { it.userId == uid && it.smsSignature.isNotBlank() }
            .forEach { existingTx ->
                val normBody = com.example.data.sms.SmsInboxReader.normalizeSmsBody(
                    com.example.data.sms.SmsInboxReader.extractRawSmsBodyFromNotes(existingTx.notes)
                )
                if (normBody.length >= 15) {
                    val refPart = existingTx.referenceNumber.trim().uppercase(java.util.Locale.US)
                    val key = "${existingTx.type}|${String.format(java.util.Locale.US, "%.2f", existingTx.amount)}|$refPart|$normBody"
                    existingBodyTimestamps.getOrPut(key) { mutableListOf() }.add(existingTx.transactionDateMillis)
                }
            }
        val accountsToUpsert = mutableMapOf<String, SmsCandidate>()
        val rawMapUpdates = smsRawMapFlow.value.toMutableMap()
        var importedCount = 0

        for (candidate in sortedCandidates) {
            val contentKey = com.example.data.sms.SmsInboxReader.buildSmsContentKey(
                body = candidate.parsed.smsBody,
                timestamp = candidate.parsed.timestamp
            )
            val adjacentKeys = com.example.data.sms.SmsInboxReader.buildSmsAdjacentContentKeys(
                body = candidate.parsed.smsBody,
                timestamp = candidate.parsed.timestamp
            )
            val normBody = com.example.data.sms.SmsInboxReader.normalizeSmsBody(candidate.parsed.smsBody)
            val txTypeStr = if (candidate.parsed.type == TransactionType.INCOME) "INCOME" else "EXPENSE"
            val candRefPart = candidate.parsed.reference.orEmpty().trim().uppercase(java.util.Locale.US)
            val bodyKey = if (normBody.length >= 15) {
                "$txTypeStr|${String.format(java.util.Locale.US, "%.2f", candidate.parsed.amount.toDouble())}|$candRefPart|$normBody"
            } else {
                ""
            }
            if (candidate.id in alreadyLinkedSignatures ||
                contentKey in alreadyLinkedSignatures ||
                adjacentKeys.any { it in alreadyLinkedSignatures }
            ) continue
            if (bodyKey.isNotEmpty() &&
                existingBodyTimestamps[bodyKey]?.any { prevTs ->
                    kotlin.math.abs(candidate.parsed.timestamp - prevTs) <= com.example.data.sms.SmsInboxReader.SLIDING_DEDUP_WINDOW_MS
                } == true
            ) continue

            alreadyLinkedSignatures.add(candidate.id)
            alreadyLinkedSignatures.add(contentKey)
            alreadyLinkedSignatures.addAll(adjacentKeys)
            if (bodyKey.isNotEmpty()) {
                existingBodyTimestamps.getOrPut(bodyKey) { mutableListOf() }.add(candidate.parsed.timestamp)
            }
            val parsed = candidate.parsed
            val isIncome = parsed.type == TransactionType.INCOME
            val category = com.example.data.model.ExpenseCategories.normalizeCategory(candidate.suggestedCategory)
            val merchantTitle = (parsed.merchant?.takeIf { it.isNotBlank() }
                ?: "${parsed.bankName} ${parsed.type.name.lowercase().replaceFirstChar { it.uppercase() }}").take(150)
            val docId = "sms_${candidate.id}"
            val tags = ExpenseTransaction.sanitizeTags(
                listOf(parsed.bankName.lowercase().replace(" ", "-").take(35)) + candidate.extraTags()
            )
            val paymentMode = if (candidate.suggestedPaymentMode in setOf("UPI", "BANK", "CARD", "WALLET", "CASH")) {
                candidate.suggestedPaymentMode
            } else {
                "UPI"
            }

            if (candidate.id.isNotBlank() && parsed.smsBody.isNotBlank()) {
                rawMapUpdates[candidate.id] = SmsRawRecord(
                    signature = candidate.id,
                    sender = parsed.sender,
                    body = parsed.smsBody,
                    timestamp = parsed.timestamp
                )
            }

            currentMap[docId] = ExpenseTransaction(
                id = docId,
                userId = uid,
                userName = userName.ifBlank { "Me" }.take(100),
                householdId = targetHouseholdId,
                title = merchantTitle,
                amount = candidate.effectiveAmount().coerceAtLeast(0.01),
                type = if (isIncome) "INCOME" else "EXPENSE",
                category = category,
                accountName = candidate.suggestedAccountName.ifBlank { parsed.bankName }.take(100),
                paymentMode = paymentMode,
                tags = tags,
                notes = candidate.effectiveNotes(),
                visibility = if (effectiveShared) "SHARED" else "PERSONAL",
                smsSignature = candidate.id.take(200),
                rawSmsSender = parsed.sender.trim().take(100),
                rawSmsBody = parsed.smsBody.trim().take(2000),
                rawSmsReceivedAtMillis = parsed.timestamp.coerceAtLeast(0L),
                referenceNumber = parsed.reference.orEmpty().take(100),
                isExcludedFromExpense = candidate.suggestedExcluded,
                transactionDateMillis = parsed.timestamp.coerceAtLeast(1L),
                memberUids = memberUids,
                createdAt = Timestamp.now(),
                updatedAt = Timestamp.now()
            )
            importedCount++

            if (parsed.balance != null || parsed.creditLimit != null || parsed.accountNumber != null) {
                val prevCandidate = accountsToUpsert[candidate.suggestedAccountName]
                val shouldReplace = when {
                    prevCandidate == null -> true
                    parsed.balance != null && prevCandidate.parsed.balance == null -> true
                    parsed.balance == null && prevCandidate.parsed.balance != null -> false
                    else -> parsed.timestamp >= prevCandidate.parsed.timestamp
                }
                if (shouldReplace) {
                    accountsToUpsert[candidate.suggestedAccountName] = candidate
                }
            }
        }

        if (rawMapUpdates.size != smsRawMapFlow.value.size) {
            smsRawMapFlow.value = rawMapUpdates
            saveSmsRawMap(rawMapUpdates)
        }

        val updatedList = deduplicateSmsExpenses(currentMap.values.toList())
        expensesFlow.value = updatedList
        saveExpenses(updatedList)

        for ((_, candidate) in accountsToUpsert) {
            val parsed = candidate.parsed
            val accType = when {
                parsed.isFromCard -> "CREDIT_CARD"
                candidate.suggestedPaymentMode == "WALLET" -> "WALLET"
                else -> "BANK"
            }
            upsertAccount(
                uid = uid,
                name = candidate.suggestedAccountName,
                bankName = parsed.bankName,
                accountType = accType,
                lastFourDigits = parsed.accountNumber.orEmpty(),
                balance = parsed.balance?.toDouble() ?: 0.0,
                creditLimit = parsed.creditLimit?.toDouble() ?: 0.0,
                isSharedVisible = effectiveShared,
                asOfTimestampMillis = parsed.timestamp,
                updateBalance = parsed.balance != null,
                updateCreditLimit = parsed.creditLimit != null,
                balanceSmsSender = if (parsed.balance != null) parsed.sender else null,
                balanceSmsBody = if (parsed.balance != null) parsed.smsBody else null,
                balanceSmsReceivedAtMillis = if (parsed.balance != null) parsed.timestamp else null,
                balanceSmsSignature = if (parsed.balance != null) candidate.id else null,
                isBalanceOnlySmsAlert = false
            )
        }

        return importedCount
    }

    fun updateExpense(
        uid: String,
        existing: ExpenseTransaction,
        household: Household?,
        title: String,
        amount: Double,
        type: String,
        category: String,
        accountName: String,
        paymentMode: String,
        tags: List<String>,
        notes: String,
        transactionDateMillis: Long,
        isShared: Boolean,
        isExcludedFromExpense: Boolean = existing.isExcludedFromExpense
    ) = synchronized(storeLock) {
        val wantShared = isShared && household != null
        val targetHouseholdId = if (wantShared) household!!.id else ""
        val memberUids = if (wantShared) (household!!.memberUids + uid).distinct() else listOf(uid)
        val cleanTags = ExpenseTransaction.sanitizeTags(tags)
        val validMode = if (paymentMode in setOf("UPI", "BANK", "CARD", "WALLET", "CASH")) paymentMode else "UPI"
        val validType = if (type == "INCOME") "INCOME" else "EXPENSE"

        val updatedTx = existing.copy(
            householdId = targetHouseholdId,
            title = title.trim().ifBlank { category }.take(150),
            amount = amount.coerceAtLeast(0.01),
            type = validType,
            category = com.example.data.model.ExpenseCategories.normalizeCategory(category),
            accountName = accountName.trim().ifBlank { "Cash" }.take(100),
            paymentMode = validMode,
            tags = cleanTags,
            notes = notes.trim().take(500),
            visibility = if (wantShared) "SHARED" else "PERSONAL",
            isExcludedFromExpense = isExcludedFromExpense,
            transactionDateMillis = transactionDateMillis.coerceAtLeast(1L),
            memberUids = memberUids,
            updatedAt = Timestamp.now()
        )

        val updatedList = expensesFlow.value.map { if (it.id == existing.id) updatedTx else it }
        expensesFlow.value = updatedList
        saveExpenses(updatedList)
    }

    fun setExpenseExcluded(expenseId: String, excluded: Boolean): ExpenseTransaction? = synchronized(storeLock) {
        var result: ExpenseTransaction? = null
        val updatedList = expensesFlow.value.map { tx ->
            if (tx.id == expenseId) {
                val updated = tx.copy(
                    isExcludedFromExpense = excluded,
                    updatedAt = Timestamp.now()
                )
                result = updated
                updated
            } else {
                tx
            }
        }
        expensesFlow.value = updatedList
        saveExpenses(updatedList)
        result
    }

    fun updateExpenseCategoryById(expenseId: String, newCategory: String) = synchronized(storeLock) {
        val normalizedCat = com.example.data.model.ExpenseCategories.normalizeCategory(newCategory)
        val isIncomeCategory = com.example.data.model.ExpenseCategories.isIncomeCategory(normalizedCat)
        val isSelfTransfer = com.example.data.model.ExpenseCategories.isSelfTransferCategory(normalizedCat)
        val updatedList = expensesFlow.value.map { tx ->
            if (tx.id == expenseId) {
                tx.copy(
                    category = normalizedCat,
                    type = if (isIncomeCategory) "INCOME" else tx.type,
                    isExcludedFromExpense = if (isSelfTransfer) true else tx.isExcludedFromExpense,
                    updatedAt = Timestamp.now()
                )
            } else {
                tx
            }
        }
        expensesFlow.value = updatedList
        saveExpenses(updatedList)
    }

    fun batchUpdateExpenseCategories(expenseIds: Set<String>, newCategory: String): Int = synchronized(storeLock) {
        if (expenseIds.isEmpty()) return 0
        val normalizedCat = com.example.data.model.ExpenseCategories.normalizeCategory(newCategory)
        val isIncomeCategory = com.example.data.model.ExpenseCategories.isIncomeCategory(normalizedCat)
        val isSelfTransfer = com.example.data.model.ExpenseCategories.isSelfTransferCategory(normalizedCat)
        var updatedCount = 0
        val updatedList = expensesFlow.value.map { tx ->
            if (tx.id in expenseIds) {
                updatedCount++
                tx.copy(
                    category = normalizedCat,
                    type = if (isIncomeCategory) "INCOME" else tx.type,
                    isExcludedFromExpense = if (isSelfTransfer) true else tx.isExcludedFromExpense,
                    updatedAt = Timestamp.now()
                )
            } else {
                tx
            }
        }
        if (updatedCount > 0) {
            expensesFlow.value = updatedList
            saveExpenses(updatedList)
        }
        return updatedCount
    }

    fun toggleExpensePrivacy(uid: String, expense: ExpenseTransaction, household: Household) = synchronized(storeLock) {
        val movingToShared = expense.visibility == "PERSONAL"
        val updatedTx = expense.copy(
            householdId = if (movingToShared) household.id else "",
            visibility = if (movingToShared) "SHARED" else "PERSONAL",
            memberUids = if (movingToShared) (household.memberUids + uid).distinct() else listOf(uid),
            updatedAt = Timestamp.now()
        )
        val updatedList = expensesFlow.value.map { if (it.id == expense.id) updatedTx else it }
        expensesFlow.value = updatedList
        saveExpenses(updatedList)
    }

    fun deleteExpense(expenseId: String) = synchronized(storeLock) {
        val updatedList = expensesFlow.value.filterNot { it.id == expenseId }
        expensesFlow.value = updatedList
        saveExpenses(updatedList)
    }

    /**
     * Restores an exact [ExpenseTransaction] (used when undoing an accidental swipe delete,
     * swipe duplicate link, or privacy toggle on the Home Screen).
     */
    fun restoreExpense(expense: ExpenseTransaction) = synchronized(storeLock) {
        val withoutId = expensesFlow.value.filterNot { it.id == expense.id }
        val updatedList = (withoutId + expense.copy(updatedAt = Timestamp.now()))
            .sortedByDescending { it.transactionDateMillis }
        expensesFlow.value = updatedList
        saveExpenses(updatedList)
    }

    /**
     * Links and merges [duplicateTx] into [primaryTx] so duplicate SMS alerts or double-logged
     * entries are consolidated into a single transaction while retaining all raw SMS bodies and signatures.
     */
    fun linkDuplicateTransaction(
        primaryTx: ExpenseTransaction,
        duplicateTx: ExpenseTransaction
    ): ExpenseTransaction = synchronized(storeLock) {
        require(primaryTx.id != duplicateTx.id) { "Cannot link a transaction to itself." }

        cacheLinkedDuplicateSnapshot(primaryTx.id, duplicateTx)

        // Ensure duplicate's raw SMS is cached under its signature or ID if present in notes
        getSmsMessageForTransaction(duplicateTx)?.let { dupSms ->
            val key = duplicateTx.smsSignature.ifBlank { duplicateTx.id }
            cacheSmsMessage(
                signature = key,
                sender = dupSms.sender,
                body = dupSms.body,
                timestamp = dupSms.timestamp
            )
        }

        val combinedSignatures = buildList {
            addAll(primaryTx.linkedSmsSignatures)
            if (duplicateTx.smsSignature.isNotBlank()) add(duplicateTx.smsSignature)
            if (duplicateTx.smsSignature.isNotBlank() || duplicateTx.id.startsWith("sms_")) {
                add(duplicateTx.id)
            }
            addAll(duplicateTx.linkedSmsSignatures)
        }.distinct()

        val combinedTags = ExpenseTransaction.sanitizeTags(primaryTx.tags + duplicateTx.tags + "linked-duplicate")

        val cleanedPrimaryNotes = com.example.data.sms.SmsInboxReader.stripSyntheticAutoParsedNote(primaryTx.notes)
        val linkNoteSuffix = "[Linked Duplicate: ${duplicateTx.title} • ${duplicateTx.accountName}]"
        val combinedNotes = if (cleanedPrimaryNotes.contains(linkNoteSuffix)) {
            cleanedPrimaryNotes
        } else if (cleanedPrimaryNotes.isBlank()) {
            linkNoteSuffix
        } else {
            "$cleanedPrimaryNotes\n$linkNoteSuffix"
        }.take(500)

        val combinedLinkedRawSms = buildList {
            addAll(primaryTx.linkedRawSmsMessages)
            getSmsMessageForTransaction(duplicateTx)?.let { dupSms ->
                val formatted = formatRawSmsEntry(dupSms.sender, dupSms.body)
                if (formatted.isNotBlank()) add(formatted)
            }
            addAll(duplicateTx.linkedRawSmsMessages)
        }.distinct().take(20)

        val mergedPrimary = primaryTx.copy(
            linkedSmsSignatures = combinedSignatures,
            linkedRawSmsMessages = combinedLinkedRawSms,
            tags = combinedTags,
            notes = combinedNotes,
            referenceNumber = primaryTx.referenceNumber.ifBlank { duplicateTx.referenceNumber },
            updatedAt = Timestamp.now()
        )

        val updatedList = expensesFlow.value
            .filterNot { it.id == duplicateTx.id }
            .map { if (it.id == primaryTx.id) mergedPrimary else it }

        expensesFlow.value = updatedList
        saveExpenses(updatedList)
        return mergedPrimary
    }

    /**
     * Persists a local snapshot of [duplicateTx] keyed by [primaryTxId] so that unlinking a
     * merged duplicate restores the exact original transaction (even across app restarts or cloud sync).
     */
    fun cacheLinkedDuplicateSnapshot(
        primaryTxId: String,
        duplicateTx: ExpenseTransaction
    ) = synchronized(storeLock) {
        if (primaryTxId.isBlank() || duplicateTx.id.isBlank()) return@synchronized
        val bucket = linkedDuplicateSnapshots.getOrPut(primaryTxId) { mutableListOf() }
        bucket.removeAll { it.id == duplicateTx.id }
        bucket.add(duplicateTx)
        saveLinkedDuplicateSnapshots()
    }

    /**
     * Removes duplicate-merge metadata (`linkedSmsSignatures`, `"linked-duplicate"` tag, and
     * `[Linked Duplicate: ...]` note lines) from [tx].
     */
    fun stripLinkedDuplicateArtifacts(tx: ExpenseTransaction): ExpenseTransaction {
        val cleanedTags = ExpenseTransaction.sanitizeTags(
            tx.tags.filterNot { it.equals("linked-duplicate", ignoreCase = true) }
        )
        val cleanedNotes = tx.notes
            .replace(Regex("""\[Linked Duplicate:[^\]]*]""", RegexOption.IGNORE_CASE), "")
            .lines()
            .map { it.trimEnd() }
            .filter { it.isNotBlank() }
            .joinToString("\n")
            .take(500)
        return tx.copy(
            linkedSmsSignatures = emptyList(),
            linkedRawSmsMessages = emptyList(),
            tags = cleanedTags,
            notes = cleanedNotes,
            updatedAt = Timestamp.now()
        )
    }

    /**
     * Pops cached duplicate snapshots for [primaryTx] or reconstructs them from linked raw SMS
     * records / `[Linked Duplicate: Title • Account]` note markers when snapshots aren't present
     * (e.g., duplicates merged before snapshot caching or on another device).
     */
    fun popOrReconstructLinkedDuplicates(primaryTx: ExpenseTransaction): List<ExpenseTransaction> = synchronized(storeLock) {
        val safeId = { raw: String ->
            raw.replace(Regex("[^a-zA-Z0-9_\\-]"), "_")
                .trim('_')
                .ifBlank { "restored_dup_${UUID.randomUUID().toString().replace("-", "").take(12)}" }
                .take(120)
        }

        // Tier 1: Exact cached snapshots saved when the duplicate was linked
        val cached = linkedDuplicateSnapshots.remove(primaryTx.id)?.toList().orEmpty()
        if (cached.isNotEmpty()) {
            saveLinkedDuplicateSnapshots()
            return@synchronized cached.map { snap ->
                snap.copy(
                    id = safeId(snap.id.ifBlank { "restored_dup_${UUID.randomUUID().toString().replace("-", "").take(12)}" }),
                    createdAt = null,
                    updatedAt = Timestamp.now()
                )
            }
        }

        // Tier 2: Re-parse linked raw SMS bodies (excluding primary's own SMS)
        val primarySmsBody = getSmsMessageForTransaction(primaryTx)?.body?.trim().orEmpty()
        val smsMap = smsRawMapFlow.value
        val candidateRawRecords = mutableListOf<SmsRawRecord>()
        primaryTx.linkedSmsSignatures.forEach { rawSig ->
            val cleanSig = rawSig.removePrefix("sms_")
            val rec = smsMap[rawSig] ?: smsMap[cleanSig]
            if (rec != null &&
                rec.body.trim() != primarySmsBody &&
                candidateRawRecords.none { it.signature == rec.signature || it.body == rec.body }
            ) {
                candidateRawRecords.add(rec)
            }
        }
        if (candidateRawRecords.isNotEmpty()) {
            val parsedList = candidateRawRecords.mapNotNull { rec ->
                val parsed = com.ritesh.parser.core.bank.BankParserFactory.parseSms(
                    smsBody = rec.body,
                    sender = rec.sender,
                    timestamp = rec.timestamp.takeIf { it > 0L } ?: primaryTx.transactionDateMillis
                )
                val sigKey = rec.signature.ifBlank { "dup_${rec.body.hashCode()}" }
                val restoredId = safeId("sms_$sigKey")
                if (parsed != null && parsed.amount.toDouble() > 0.0) {
                    val txType = if (parsed.type == TransactionType.INCOME) "INCOME" else "EXPENSE"
                    val accountLabel = com.ritesh.parser.core.bank.BankParserFactory.formatAccountDisplayName(parsed)
                        .ifBlank { primaryTx.accountName }
                    val paymentMode = com.ritesh.parser.core.bank.BankParserFactory.inferPaymentMode(parsed)
                    ExpenseTransaction(
                        id = if (restoredId == primaryTx.id) safeId("restored_$restoredId") else restoredId,
                        userId = primaryTx.userId,
                        userName = primaryTx.userName,
                        householdId = primaryTx.householdId,
                        title = parsed.merchant?.takeIf { it.isNotBlank() } ?: primaryTx.title,
                        amount = parsed.amount.toDouble(),
                        type = txType,
                        category = primaryTx.category,
                        accountName = accountLabel,
                        paymentMode = paymentMode,
                        tags = emptyList(),
                        notes = "",
                        visibility = primaryTx.visibility,
                        smsSignature = sigKey,
                        linkedSmsSignatures = emptyList(),
                        referenceNumber = parsed.reference.orEmpty(),
                        isExcludedFromExpense = false,
                        transactionDateMillis = rec.timestamp.takeIf { it > 0L } ?: primaryTx.transactionDateMillis,
                        memberUids = primaryTx.memberUids,
                        createdAt = null,
                        updatedAt = Timestamp.now()
                    )
                } else {
                    ExpenseTransaction(
                        id = if (restoredId == primaryTx.id) safeId("restored_$restoredId") else restoredId,
                        userId = primaryTx.userId,
                        userName = primaryTx.userName,
                        householdId = primaryTx.householdId,
                        title = primaryTx.title,
                        amount = primaryTx.amount,
                        type = primaryTx.type,
                        category = primaryTx.category,
                        accountName = primaryTx.accountName,
                        paymentMode = primaryTx.paymentMode,
                        tags = emptyList(),
                        notes = "",
                        visibility = primaryTx.visibility,
                        smsSignature = sigKey,
                        linkedSmsSignatures = emptyList(),
                        referenceNumber = "",
                        isExcludedFromExpense = primaryTx.isExcludedFromExpense,
                        transactionDateMillis = rec.timestamp.takeIf { it > 0L } ?: primaryTx.transactionDateMillis,
                        memberUids = primaryTx.memberUids,
                        createdAt = null,
                        updatedAt = Timestamp.now()
                    )
                }
            }
            if (parsedList.isNotEmpty()) return@synchronized parsedList
        }

        // Tier 3: Reconstruct from `[Linked Duplicate: Title • Account]` note markers
        val notePattern = Regex("""\[Linked Duplicate:\s*(.+?)\s*•\s*(.+?)]""", RegexOption.IGNORE_CASE)
        val noteMatches = notePattern.findAll(primaryTx.notes).toList()
        if (noteMatches.isNotEmpty()) {
            val cleanSigs = primaryTx.linkedSmsSignatures
                .filter { !it.startsWith("sms_") }
                .ifEmpty { primaryTx.linkedSmsSignatures }
            return@synchronized noteMatches.mapIndexed { idx, match ->
                val dupTitle = match.groupValues.getOrNull(1)?.trim().orEmpty().ifBlank { primaryTx.title }
                val dupAccount = match.groupValues.getOrNull(2)?.trim().orEmpty().ifBlank { primaryTx.accountName }
                val dupSig = cleanSigs.getOrNull(idx).orEmpty()
                val restoredId = safeId("restored_dup_${UUID.randomUUID().toString().replace("-", "").take(12)}")
                ExpenseTransaction(
                    id = restoredId,
                    userId = primaryTx.userId,
                    userName = primaryTx.userName,
                    householdId = primaryTx.householdId,
                    title = dupTitle.take(150),
                    amount = primaryTx.amount,
                    type = primaryTx.type,
                    category = primaryTx.category,
                    accountName = dupAccount.take(100),
                    paymentMode = primaryTx.paymentMode,
                    tags = emptyList(),
                    notes = "",
                    visibility = primaryTx.visibility,
                    smsSignature = dupSig.take(200),
                    linkedSmsSignatures = emptyList(),
                    referenceNumber = "",
                    isExcludedFromExpense = primaryTx.isExcludedFromExpense,
                    transactionDateMillis = primaryTx.transactionDateMillis,
                    memberUids = primaryTx.memberUids,
                    createdAt = null,
                    updatedAt = Timestamp.now()
                )
            }
        }

        emptyList()
    }

    /**
     * Unlinks previously merged duplicate transaction(s) from [primaryTx], clearing duplicate link
     * metadata on [primaryTx] and restoring each unlinked duplicate back into the transaction list.
     */
    fun unlinkDuplicateTransaction(
        primaryTx: ExpenseTransaction
    ): Pair<ExpenseTransaction, List<ExpenseTransaction>> = synchronized(storeLock) {
        val currentExpenses = expensesFlow.value
        val latestPrimary = currentExpenses.firstOrNull { it.id == primaryTx.id } ?: primaryTx
        val cleanedPrimary = stripLinkedDuplicateArtifacts(latestPrimary)
        val restoredDuplicates = popOrReconstructLinkedDuplicates(latestPrimary)
            .filter { it.id != cleanedPrimary.id }

        val restoredIds = restoredDuplicates.map { it.id }.toSet()
        val updatedList = (
            currentExpenses
                .filterNot { it.id in restoredIds }
                .map { if (it.id == cleanedPrimary.id) cleanedPrimary else it } +
                restoredDuplicates
            ).sortedByDescending { it.transactionDateMillis }

        expensesFlow.value = updatedList
        saveExpenses(updatedList)
        cleanedPrimary to restoredDuplicates
    }

    /**
     * Clears an orphaned refund offset on [originalExpense] when the linked refund credit no longer exists.
     */
    fun clearOrphanedRefundOffset(
        originalExpense: ExpenseTransaction
    ): ExpenseTransaction = synchronized(storeLock) {
        val currentExpenses = expensesFlow.value
        val latestOriginal = currentExpenses.firstOrNull { it.id == originalExpense.id } ?: originalExpense
        val cleaned = latestOriginal.copy(
            refundedAmount = 0.0,
            linkedRefundIds = emptyList(),
            updatedAt = Timestamp.now()
        )
        val updatedList = currentExpenses.map { if (it.id == cleaned.id) cleaned else it }
        expensesFlow.value = updatedList
        saveExpenses(updatedList)
        cleaned
    }

    /**
     * Links [refundTx] (a cashback or refund credit) to [originalExpense] so the original spend's
     * net amount is reduced by the refund amount and the refund credit is excluded from regular income.
     */
    fun linkRefundToExpense(
        refundTx: ExpenseTransaction,
        originalExpense: ExpenseTransaction
    ): Pair<ExpenseTransaction, ExpenseTransaction> = synchronized(storeLock) {
        require(refundTx.id != originalExpense.id) { "Cannot link a transaction to itself." }
        val currentExpenses = expensesFlow.value
        val latestOriginal = currentExpenses.firstOrNull { it.id == originalExpense.id } ?: originalExpense
        val latestRefund = currentExpenses.firstOrNull { it.id == refundTx.id } ?: refundTx

        val newRefundedAmount = (latestOriginal.refundedAmount + latestRefund.amount)
            .coerceIn(0.0, latestOriginal.amount)
        val newLinkedIds = (latestOriginal.linkedRefundIds + latestRefund.id).distinct().take(20)
        val updatedOriginal = latestOriginal.copy(
            refundedAmount = newRefundedAmount,
            linkedRefundIds = newLinkedIds,
            updatedAt = Timestamp.now()
        )
        val normalizedRefundCat = com.example.data.model.ExpenseCategories.normalizeCategory(latestRefund.category)
        val resolvedRefundCategory = if (
            normalizedRefundCat.equals("Unknown", ignoreCase = true) ||
            normalizedRefundCat.equals("Salary & Income", ignoreCase = true)
        ) {
            "Refund"
        } else {
            latestRefund.category
        }
        val updatedRefund = latestRefund.copy(
            category = resolvedRefundCategory,
            refundOfTransactionId = latestOriginal.id,
            isExcludedFromExpense = true,
            updatedAt = Timestamp.now()
        )
        val updatedList = currentExpenses.map { tx ->
            when (tx.id) {
                updatedOriginal.id -> updatedOriginal
                updatedRefund.id -> updatedRefund
                else -> tx
            }
        }
        expensesFlow.value = updatedList
        saveExpenses(updatedList)
        updatedOriginal to updatedRefund
    }

    /**
     * Unlinks a previously linked refund/cashback credit from its original expense, restoring the
     * original spend's full amount and re-including the credit in income totals.
     */
    fun unlinkRefundFromExpense(
        refundTx: ExpenseTransaction,
        originalExpense: ExpenseTransaction?
    ): Pair<ExpenseTransaction?, ExpenseTransaction> = synchronized(storeLock) {
        val currentExpenses = expensesFlow.value
        val latestRefund = currentExpenses.firstOrNull { it.id == refundTx.id } ?: refundTx
        val targetOriginalId = originalExpense?.id?.takeIf { it.isNotBlank() } ?: latestRefund.refundOfTransactionId
        val latestOriginal = currentExpenses.firstOrNull { it.id == targetOriginalId } ?: originalExpense

        val updatedOriginal = latestOriginal?.let { orig ->
            val remainingLinked = orig.linkedRefundIds.filterNot { it == latestRefund.id }
            val reducedRefunded = if (remainingLinked.isEmpty()) {
                0.0
            } else {
                (orig.refundedAmount - latestRefund.amount).coerceAtLeast(0.0)
            }
            orig.copy(
                refundedAmount = reducedRefunded,
                linkedRefundIds = remainingLinked,
                updatedAt = Timestamp.now()
            )
        }
        val updatedRefund = latestRefund.copy(
            refundOfTransactionId = "",
            isExcludedFromExpense = false,
            updatedAt = Timestamp.now()
        )

        val updatedList = currentExpenses.map { tx ->
            when {
                updatedOriginal != null && tx.id == updatedOriginal.id -> updatedOriginal
                tx.id == updatedRefund.id -> updatedRefund
                else -> tx
            }
        }
        expensesFlow.value = updatedList
        saveExpenses(updatedList)
        updatedOriginal to updatedRefund
    }

    fun saveCategoryBudget(
        uid: String,
        category: String,
        monthlyLimit: Double,
        alertThresholdPercent: Int,
        isShared: Boolean,
        household: Household?
    ): String = synchronized(storeLock) {
        val effectiveShared = isShared && household != null
        val normalizedCat = com.example.data.model.ExpenseCategories.normalizeCategory(category)
        val sanitizedId = normalizedCat.lowercase().replace(Regex("[^a-z0-9]+"), "_").trim('_').ifBlank { "unknown" }
        val docId = if (effectiveShared) "sh_${household!!.id}_$sanitizedId" else "pe_${uid}_$sanitizedId"
        if (monthlyLimit <= 0.0) {
            deleteCategoryBudget(docId)
            return docId
        }
        val memberUids = if (effectiveShared) (household!!.memberUids + uid).distinct() else listOf(uid)

        val budget = CategoryBudget(
            id = docId,
            userId = uid,
            householdId = if (effectiveShared) household!!.id else "",
            category = normalizedCat,
            monthlyLimit = monthlyLimit.coerceAtLeast(0.0),
            alertThresholdPercent = alertThresholdPercent.coerceIn(1, 100).toLong(),
            memberUids = memberUids,
            createdAt = Timestamp.now(),
            updatedAt = Timestamp.now()
        )

        val updated = budgetsFlow.value.filterNot { it.id == docId } + budget
        budgetsFlow.value = updated
        saveBudgets(updated)
        return docId
    }

    fun deleteCategoryBudget(budgetId: String) = synchronized(storeLock) {
        val updated = budgetsFlow.value.filterNot { it.id == budgetId }
        budgetsFlow.value = updated
        saveBudgets(updated)
    }

    fun pruneOlderBalanceSmsFromCache(signaturesToRemove: Collection<String>): Int = synchronized(storeLock) {
        if (signaturesToRemove.isEmpty()) return@synchronized 0
        val protectedTxSigs = expensesFlow.value.flatMap { tx ->
            buildList {
                if (tx.smsSignature.isNotBlank()) {
                    add(tx.smsSignature)
                    add(tx.smsSignature.removePrefix("sms_"))
                }
                tx.linkedSmsSignatures.forEach { lSig ->
                    if (lSig.isNotBlank()) {
                        add(lSig)
                        add(lSig.removePrefix("sms_"))
                    }
                }
            }
        }.toSet()

        val removeKeys = signaturesToRemove
            .flatMap { sig -> listOf(sig.trim(), sig.trim().removePrefix("sms_"), "sms_${sig.trim().removePrefix("sms_")}") }
            .filter { it.isNotBlank() && it !in protectedTxSigs && it.removePrefix("sms_") !in protectedTxSigs }
            .toSet()
        if (removeKeys.isEmpty()) return@synchronized 0

        val current = smsRawMapFlow.value
        val updated = current.filterKeys { key -> key !in removeKeys && key.removePrefix("sms_") !in removeKeys }
        val removedCount = current.size - updated.size
        if (removedCount > 0) {
            smsRawMapFlow.value = updated
            saveSmsRawMap(updated)
        }
        removedCount
    }

    fun upsertAccount(
        uid: String,
        name: String,
        bankName: String,
        accountType: String,
        lastFourDigits: String,
        balance: Double,
        creditLimit: Double = 0.0,
        isSharedVisible: Boolean = true,
        asOfTimestampMillis: Long = Long.MAX_VALUE,
        linkedBankAccountId: String? = null,
        linkedBankAccountName: String? = null,
        monthlySpendLimit: Double? = null,
        billingCycleDay: Int? = null,
        spendLimitPeriod: String? = null,
        spendLimitStartMillis: Long? = null,
        spendLimitEndMillis: Long? = null,
        alertThresholdPercent: Int? = null,
        isHidden: Boolean? = null,
        explicitId: String? = null,
        updateBalance: Boolean = true,
        updateCreditLimit: Boolean = true,
        balanceSmsSender: String? = null,
        balanceSmsBody: String? = null,
        balanceSmsReceivedAtMillis: Long? = null,
        balanceSmsSignature: String? = null,
        isBalanceOnlySmsAlert: Boolean = false
    ): String = synchronized(storeLock) {
        val validType = FinancialAccount.normalizeAccountType(accountType)
        val docKey = explicitId?.takeIf { it.isNotBlank() } ?: "${uid}_${bankName}_${validType}_${lastFourDigits}"
            .lowercase()
            .replace(Regex("[^a-z0-9]+"), "_")
            .trim('_')
            .take(64)
            .ifBlank { UUID.randomUUID().toString().take(16) }

        val hasIncomingBalanceSms = !balanceSmsBody.isNullOrBlank()
        val prevTimestamp = accountTimestampMap[docKey] ?: Long.MIN_VALUE
        val prevBalanceTs = accountBalanceTimestampMap[docKey] ?: Long.MIN_VALUE
        val canApplyBalance = updateBalance && (
            asOfTimestampMillis == Long.MAX_VALUE ||
                prevBalanceTs == Long.MIN_VALUE ||
                asOfTimestampMillis >= prevBalanceTs
            )
        if (asOfTimestampMillis != Long.MAX_VALUE &&
            prevTimestamp != Long.MAX_VALUE &&
            asOfTimestampMillis < prevTimestamp &&
            !canApplyBalance &&
            !hasIncomingBalanceSms
        ) {
            return docKey
        }
        if (asOfTimestampMillis != Long.MAX_VALUE && asOfTimestampMillis >= prevTimestamp) {
            accountTimestampMap[docKey] = asOfTimestampMillis
        }

        val virtSlug = "virtual_${name.trim().ifBlank { bankName }.lowercase().replace(Regex("[^a-z0-9]+"), "_").trim('_')}"
        val existing = accountsFlow.value.firstOrNull { it.id == docKey }
        val existingVirtual = if (existing == null && explicitId == null && virtSlug != docKey) {
            accountsFlow.value.firstOrNull { it.id == virtSlug }
        } else {
            null
        }
        val baseSource = existing ?: existingVirtual
        val resolvedBalance = if (canApplyBalance) {
            if (asOfTimestampMillis == Long.MAX_VALUE) {
                if (balance != 0.0) {
                    accountBalanceTimestampMap[docKey] = System.currentTimeMillis()
                }
            } else {
                accountBalanceTimestampMap[docKey] = asOfTimestampMillis
            }
            balance
        } else {
            baseSource?.balance ?: 0.0
        }
        val resolvedCreditLimit = if (updateCreditLimit) {
            creditLimit.coerceAtLeast(0.0)
        } else {
            (baseSource?.creditLimit ?: 0.0).coerceAtLeast(0.0)
        }
        val resolvedPeriod = com.example.data.model.AccountLimitPeriod.fromRaw(
            spendLimitPeriod ?: baseSource?.spendLimitPeriod
        ).name
        val resolvedCycleDay = (billingCycleDay ?: baseSource?.billingCycleDay ?: 1).coerceIn(1, 31)

        // Merge & retain ONLY the latest 3 balance raw SMS entries; unlink & prune older balance-only SMS
        val incomingBalanceRecords = if (hasIncomingBalanceSms) {
            val cleanBody = balanceSmsBody!!.trim().take(2000)
            val cleanSender = balanceSmsSender?.trim().orEmpty().ifBlank { "Bank SMS" }.take(100)
            val resolvedTs = (balanceSmsReceivedAtMillis ?: asOfTimestampMillis.takeIf { it != Long.MAX_VALUE } ?: System.currentTimeMillis()).coerceAtLeast(0L)
            val resolvedSig = balanceSmsSignature?.trim().orEmpty().ifBlank {
                com.example.data.sms.SmsInboxReader.buildSmsContentKey(cleanBody, resolvedTs)
            }
            listOf(
                com.example.data.model.AccountBalanceSmsRecord(
                    receivedAtMillis = resolvedTs,
                    signature = resolvedSig,
                    sender = cleanSender,
                    body = cleanBody,
                    isBalanceOnlyAlert = isBalanceOnlySmsAlert
                )
            )
        } else {
            emptyList()
        }
        val baseExistingEntries = baseSource?.recentBalanceSmsEntries.orEmpty().ifEmpty {
            val legacyBody = baseSource?.lastBalanceSmsBody.orEmpty().trim()
            if (legacyBody.isNotBlank()) {
                listOf(
                    FinancialAccount.formatBalanceSmsEntry(
                        com.example.data.model.AccountBalanceSmsRecord(
                            receivedAtMillis = baseSource?.lastBalanceSmsReceivedAtMillis ?: 0L,
                            signature = "",
                            sender = baseSource?.lastBalanceSmsSender.orEmpty().ifBlank { "Bank SMS" },
                            body = legacyBody,
                            isBalanceOnlyAlert = false
                        )
                    )
                )
            } else {
                emptyList()
            }
        }
        val (keptBalanceRecords, droppedBalanceRecords) = FinancialAccount.mergeAndPruneBalanceSms(
            existingEntries = baseExistingEntries,
            incomingRecords = incomingBalanceRecords
        )
        val droppedBalanceOnlySigs = droppedBalanceRecords
            .filter { it.isBalanceOnlyAlert && it.signature.isNotBlank() }
            .map { it.signature }
        if (droppedBalanceOnlySigs.isNotEmpty()) {
            pruneOlderBalanceSmsFromCache(droppedBalanceOnlySigs)
        }
        val formattedRecentEntries = keptBalanceRecords
            .map { FinancialAccount.formatBalanceSmsEntry(it) }
            .filter { it.isNotBlank() }
            .take(FinancialAccount.MAX_RECENT_BALANCE_SMS)
        val latestBalanceRecord = keptBalanceRecords.firstOrNull()
        val resolvedLastBalSender = latestBalanceRecord?.sender?.take(100)
            ?: baseSource?.lastBalanceSmsSender.orEmpty()
        val resolvedLastBalBody = latestBalanceRecord?.body?.take(2000)
            ?: baseSource?.lastBalanceSmsBody.orEmpty()
        val resolvedLastBalTs = latestBalanceRecord?.receivedAtMillis?.coerceAtLeast(0L)
            ?: baseSource?.lastBalanceSmsReceivedAtMillis?.coerceAtLeast(0L) ?: 0L

        val acc = FinancialAccount(
            id = docKey,
            userId = uid,
            name = name.trim().ifBlank { bankName }.take(100),
            bankName = bankName.trim().ifBlank { "Bank" }.take(100),
            accountType = validType,
            lastFourDigits = lastFourDigits.trim().take(10),
            balance = resolvedBalance,
            creditLimit = resolvedCreditLimit,
            linkedBankAccountId = (linkedBankAccountId ?: baseSource?.linkedBankAccountId ?: "").trim().take(128),
            linkedBankAccountName = (linkedBankAccountName ?: baseSource?.linkedBankAccountName ?: "").trim().take(100),
            monthlySpendLimit = (monthlySpendLimit ?: baseSource?.monthlySpendLimit ?: 0.0).coerceAtLeast(0.0),
            billingCycleDay = resolvedCycleDay,
            spendLimitPeriod = resolvedPeriod,
            spendLimitStartMillis = (spendLimitStartMillis ?: baseSource?.spendLimitStartMillis ?: 0L).coerceAtLeast(0L),
            spendLimitEndMillis = (spendLimitEndMillis ?: baseSource?.spendLimitEndMillis ?: 0L).coerceAtLeast(0L),
            alertThresholdPercent = (alertThresholdPercent?.toLong() ?: baseSource?.alertThresholdPercent ?: 80L).coerceIn(1L, 100L),
            isHidden = isHidden ?: baseSource?.isHidden ?: false,
            isSharedVisible = isSharedVisible,
            lastBalanceSmsSender = resolvedLastBalSender,
            lastBalanceSmsBody = resolvedLastBalBody,
            lastBalanceSmsReceivedAtMillis = resolvedLastBalTs,
            recentBalanceSmsEntries = formattedRecentEntries,
            createdAt = baseSource?.createdAt ?: Timestamp.now(),
            updatedAt = Timestamp.now()
        )

        val updated = accountsFlow.value.filterNot {
            it.id == docKey || (existingVirtual != null && it.id == existingVirtual.id)
        } + acc
        accountsFlow.value = updated
        saveAccounts(updated)
        return docKey
    }

    /**
     * Applies parsed daily/enquiry bank balance SMS updates (such as HDFC daily balance alerts)
     * directly onto matching existing accounts or creates/updates the corresponding bank account
     * without creating any synthetic transaction.
     */
    fun applyAccountBalanceUpdates(
        uid: String,
        updates: List<com.ritesh.parser.core.ParsedBalanceUpdate>,
        isSharedVisible: Boolean = true
    ): Int = synchronized(storeLock) {
        if (uid.isBlank() || updates.isEmpty()) return@synchronized 0
        var applied = 0
        for (update in updates.sortedBy { it.timestamp }) {
            val bankClean = update.bankName.trim().ifBlank { "Bank" }
            val digits = update.accountNumber?.trim().orEmpty()
            val accType = if (update.isFromCard) "CREDIT_CARD" else "BANK"
            val bankToken = bankClean
                .lowercase()
                .replace(Regex("[^a-z0-9\\s]+"), " ")
                .split(Regex("\\s+"))
                .firstOrNull { it.length >= 3 && it !in setOf("bank", "india", "the") }
                ?: bankClean.lowercase()

            val userAccounts = accountsFlow.value.filter { it.userId == uid }
            val matchedExisting = if (digits.isNotBlank()) {
                userAccounts
                    .filter { existing ->
                        val sameDigits = existing.lastFourDigits.equals(digits, ignoreCase = true) ||
                            (existing.lastFourDigits.length >= 4 && digits.length >= 4 &&
                                existing.lastFourDigits.takeLast(4).equals(digits.takeLast(4), ignoreCase = true))
                        val isCardMatch = if (update.isFromCard) {
                            FinancialAccount.normalizeAccountType(existing.accountType) == "CREDIT_CARD"
                        } else {
                            FinancialAccount.normalizeAccountType(existing.accountType) != "CREDIT_CARD"
                        }
                        val bankMatches = existing.bankName.contains(bankToken, ignoreCase = true) ||
                            existing.name.contains(bankToken, ignoreCase = true) ||
                            bankClean.contains(existing.bankName.trim(), ignoreCase = true)
                        sameDigits && isCardMatch && bankMatches
                    }
                    .sortedBy { if (FinancialAccount.normalizeAccountType(it.accountType) == accType) 0 else 1 }
                    .firstOrNull()
            } else {
                userAccounts.firstOrNull { existing ->
                    FinancialAccount.normalizeAccountType(existing.accountType) == accType &&
                        existing.lastFourDigits.isBlank() &&
                        (existing.bankName.equals(bankClean, ignoreCase = true) ||
                            existing.name.contains(bankToken, ignoreCase = true))
                }
            }

            val balSig = com.example.data.sms.SmsInboxReader.buildSmsContentKey(update.smsBody, update.timestamp)
            val isPureBalanceAlert = com.ritesh.parser.core.bank.BankParserFactory.parseSms(
                smsBody = update.smsBody,
                sender = update.sender,
                timestamp = update.timestamp
            ) == null
            upsertAccount(
                uid = uid,
                name = matchedExisting?.name ?: com.ritesh.parser.core.bank.BankParserFactory.formatBalanceAccountDisplayName(update),
                bankName = matchedExisting?.bankName?.ifBlank { bankClean } ?: bankClean,
                accountType = matchedExisting?.accountType ?: accType,
                lastFourDigits = matchedExisting?.lastFourDigits?.ifBlank { digits } ?: digits,
                balance = update.balance.toDouble(),
                creditLimit = update.creditLimit?.toDouble() ?: (matchedExisting?.creditLimit ?: 0.0),
                isSharedVisible = matchedExisting?.isSharedVisible ?: isSharedVisible,
                asOfTimestampMillis = update.timestamp,
                explicitId = matchedExisting?.id,
                updateBalance = true,
                updateCreditLimit = update.creditLimit != null,
                balanceSmsSender = update.sender,
                balanceSmsBody = update.smsBody,
                balanceSmsReceivedAtMillis = update.timestamp,
                balanceSmsSignature = balSig,
                isBalanceOnlySmsAlert = isPureBalanceAlert
            )
            applied++
        }
        applied
    }

    fun updateAccountSpendLimit(
        uid: String,
        account: FinancialAccount,
        monthlySpendLimit: Double,
        alertThresholdPercent: Int = 80,
        billingCycleDay: Int = account.billingCycleDay,
        spendLimitPeriod: String = account.spendLimitPeriod,
        spendLimitStartMillis: Long = account.spendLimitStartMillis,
        spendLimitEndMillis: Long = account.spendLimitEndMillis
    ) = synchronized(storeLock) {
        val existing = accountsFlow.value.firstOrNull { it.id == account.id }
        val sanitizedLimit = monthlySpendLimit.coerceAtLeast(0.0)
        val sanitizedThreshold = alertThresholdPercent.toLong().coerceIn(1L, 100L)
        val sanitizedCycleDay = billingCycleDay.coerceIn(1, 31)
        val normalizedPeriod = com.example.data.model.AccountLimitPeriod.fromRaw(spendLimitPeriod).name
        val cleanStart = spendLimitStartMillis.coerceAtLeast(0L)
        val cleanEnd = spendLimitEndMillis.coerceAtLeast(0L)
        if (existing != null) {
            val updatedAccount = existing.copy(
                monthlySpendLimit = sanitizedLimit,
                billingCycleDay = sanitizedCycleDay,
                spendLimitPeriod = normalizedPeriod,
                spendLimitStartMillis = cleanStart,
                spendLimitEndMillis = cleanEnd,
                alertThresholdPercent = sanitizedThreshold,
                updatedAt = Timestamp.now()
            )
            val updated = accountsFlow.value.map { if (it.id == existing.id) updatedAccount else it }
            accountsFlow.value = updated
            saveAccounts(updated)
        } else {
            upsertAccount(
                uid = uid,
                name = account.name,
                bankName = account.bankName.ifBlank { account.name },
                accountType = account.accountType,
                lastFourDigits = account.lastFourDigits,
                balance = account.balance,
                creditLimit = account.creditLimit,
                isSharedVisible = account.isSharedVisible,
                linkedBankAccountId = account.linkedBankAccountId,
                linkedBankAccountName = account.linkedBankAccountName,
                monthlySpendLimit = sanitizedLimit,
                billingCycleDay = sanitizedCycleDay,
                spendLimitPeriod = normalizedPeriod,
                spendLimitStartMillis = cleanStart,
                spendLimitEndMillis = cleanEnd,
                alertThresholdPercent = sanitizedThreshold.toInt(),
                isHidden = account.isHidden,
                explicitId = account.id.takeIf { it.isNotBlank() }
            )
        }
    }

    fun setAccountHidden(
        uid: String,
        account: FinancialAccount,
        hidden: Boolean
    ) = synchronized(storeLock) {
        val existing = accountsFlow.value.firstOrNull { it.id == account.id }
        if (existing != null) {
            val updatedAccount = existing.copy(isHidden = hidden, updatedAt = Timestamp.now())
            val updated = accountsFlow.value.map { if (it.id == existing.id) updatedAccount else it }
            accountsFlow.value = updated
            saveAccounts(updated)
        } else {
            upsertAccount(
                uid = uid,
                name = account.name,
                bankName = account.bankName.ifBlank { account.name },
                accountType = account.accountType,
                lastFourDigits = account.lastFourDigits,
                balance = account.balance,
                creditLimit = account.creditLimit,
                isSharedVisible = account.isSharedVisible,
                linkedBankAccountId = account.linkedBankAccountId,
                linkedBankAccountName = account.linkedBankAccountName,
                monthlySpendLimit = account.monthlySpendLimit,
                billingCycleDay = account.billingCycleDay,
                spendLimitPeriod = account.spendLimitPeriod,
                spendLimitStartMillis = account.spendLimitStartMillis,
                spendLimitEndMillis = account.spendLimitEndMillis,
                alertThresholdPercent = account.alertThresholdPercent.toInt(),
                isHidden = hidden,
                explicitId = account.id.takeIf { it.isNotBlank() }
            )
        }
    }

    fun deleteAccount(accountId: String) = synchronized(storeLock) {
        accountTimestampMap.remove(accountId)
        accountBalanceTimestampMap.remove(accountId)
        val updated = accountsFlow.value.filterNot { it.id == accountId }
        accountsFlow.value = updated
        saveAccounts(updated)
    }

    /**
     * Permanently hard-deletes all local records owned by [uid] or matching [email] (profile,
     * personal & authored shared expenses, budgets, accounts, cached SMS signatures, and sole-member
     * households, or removes [uid] from multi-member households).
     */
    fun deleteAllUserData(uid: String, email: String = "") = synchronized(storeLock) {
        if (uid.isBlank() && email.isBlank()) return@synchronized
        val cleanEmail = email.trim().lowercase()
        val targetUids = buildSet {
            if (uid.isNotBlank()) add(uid)
            if (cleanEmail.isNotBlank()) {
                add("local_user_$cleanEmail")
                add(LocalAccountSessionManager.buildCleanLocalUid(cleanEmail))
                profilesFlow.value.values
                    .filter { it.email.equals(cleanEmail, ignoreCase = true) }
                    .forEach { add(it.uid) }
            }
        }.filter { !LocalAccountSessionManager.isBuiltInTestUid(it) }.toSet()
        if (targetUids.isEmpty()) return@synchronized

        // 1. Collect signatures of user's deleted expenses so we purge their local SMS raw cache entries too
        val userExpenses = expensesFlow.value.filter { it.userId in targetUids }
        val sigsToPurge = userExpenses.flatMap { tx ->
            listOf(tx.smsSignature, tx.smsSignature.removePrefix("sms_"), tx.id, tx.id.removePrefix("sms_")) +
                tx.linkedSmsSignatures.flatMap { listOf(it, it.removePrefix("sms_")) }
        }.filter { it.isNotBlank() }.toSet()

        // 2. Households: hard-delete sole-member households; remove targetUids from multi-member households
        val hMap = householdsFlow.value.toMutableMap()
        val deletedHouseholdIds = mutableSetOf<String>()
        for ((hid, hh) in householdsFlow.value) {
            if (hh.memberUids.any { it in targetUids } || hh.ownerUid in targetUids) {
                val remaining = hh.memberUids.filter { it.isNotBlank() && it !in targetUids }
                if (remaining.isEmpty()) {
                    hMap.remove(hid)
                    deletedHouseholdIds.add(hid)
                } else {
                    val nextOwner = if (hh.ownerUid in targetUids) remaining.first() else hh.ownerUid
                    hMap[hid] = hh.copy(
                        ownerUid = nextOwner,
                        memberUids = remaining,
                        memberNames = hh.memberNames.filterKeys { it !in targetUids },
                        memberEmails = hh.memberEmails.filterKeys { it !in targetUids },
                        updatedAt = Timestamp.now()
                    )
                }
            }
        }
        householdsFlow.value = hMap
        saveHouseholds(hMap)

        // 3. Hard-delete expenses, budgets, accounts, profile, and SMS cache
        val remainingExpenses = expensesFlow.value.filterNot {
            it.userId in targetUids || (it.householdId.isNotBlank() && it.householdId in deletedHouseholdIds)
        }
        expensesFlow.value = remainingExpenses
        saveExpenses(remainingExpenses)
        if (pendingCloudSyncKeys.removeAll { entry -> targetUids.any { entry.startsWith("$it|") } }) {
            prefs()?.edit()?.putStringSet(KEY_PENDING_CLOUD_SYNC, pendingCloudSyncKeys.toSet())?.apply()
        }

        val remainingBudgets = budgetsFlow.value.filterNot {
            it.userId in targetUids || (it.householdId.isNotBlank() && it.householdId in deletedHouseholdIds)
        }
        budgetsFlow.value = remainingBudgets
        saveBudgets(remainingBudgets)

        val removedAccountIds = accountsFlow.value.filter { it.userId in targetUids }.map { it.id }.toSet()
        removedAccountIds.forEach {
            accountTimestampMap.remove(it)
            accountBalanceTimestampMap.remove(it)
        }
        val remainingAccounts = accountsFlow.value.filterNot { it.userId in targetUids }
        accountsFlow.value = remainingAccounts
        saveAccounts(remainingAccounts)

        val pMap = profilesFlow.value.toMutableMap()
        targetUids.forEach { pMap.remove(it) }
        profilesFlow.value = pMap
        saveProfiles(pMap)

        if (sigsToPurge.isNotEmpty()) {
            val updatedSmsMap = smsRawMapFlow.value.filterKeys { key ->
                key !in sigsToPurge && key.removePrefix("sms_") !in sigsToPurge
            }
            smsRawMapFlow.value = updatedSmsMap
            saveSmsRawMap(updatedSmsMap)
        }
    }

    // --- JSON SERIALIZATION HELPERS ---

    private fun prefs(): SharedPreferences? =
        appContext?.getSharedPreferences(STORE_PREFS, Context.MODE_PRIVATE)

    private fun saveProfiles(map: Map<String, UserProfile>) {
        val arr = JSONArray()
        map.values.forEach { p ->
            arr.put(
                JSONObject().apply {
                    put("id", p.id)
                    put("uid", p.uid)
                    put("email", p.email)
                    put("displayName", p.displayName)
                    put("photoUrl", p.photoUrl)
                    put("activeHouseholdId", p.activeHouseholdId)
                    put("personalMonthlyBudget", p.personalMonthlyBudget)
                    put("currencySymbol", p.currencySymbol)
                }
            )
        }
        prefs()?.edit()?.putString(KEY_PROFILES, arr.toString())?.apply()
    }

    private fun decodeProfiles(raw: String?): Map<String, UserProfile> {
        if (raw.isNullOrBlank()) return emptyMap()
        return runCatching {
            val arr = JSONArray(raw)
            val map = mutableMapOf<String, UserProfile>()
            for (i in 0 until arr.length()) {
                val o = arr.getJSONObject(i)
                val uid = o.optString("uid", "")
                if (uid.isNotBlank()) {
                    val rawPersonal = o.optDouble("personalMonthlyBudget", 0.0)
                    map[uid] = UserProfile(
                        id = o.optString("id", uid),
                        uid = uid,
                        email = o.optString("email", ""),
                        displayName = o.optString("displayName", "Test User"),
                        photoUrl = o.optString("photoUrl", ""),
                        activeHouseholdId = o.optString("activeHouseholdId", ""),
                        personalMonthlyBudget = if (rawPersonal == 35000.0) 0.0 else rawPersonal,
                        currencySymbol = o.optString("currencySymbol", "₹"),
                        createdAt = Timestamp.now(),
                        updatedAt = Timestamp.now()
                    )
                }
            }
            map
        }.getOrDefault(emptyMap())
    }

    private fun saveHouseholds(map: Map<String, Household>) {
        val arr = JSONArray()
        map.values.forEach { h ->
            arr.put(
                JSONObject().apply {
                    put("id", h.id)
                    put("name", h.name)
                    put("ownerUid", h.ownerUid)
                    put("joinCode", h.joinCode)
                    put("memberUids", JSONArray(h.memberUids))
                    put("memberNames", JSONObject(h.memberNames))
                    put("memberEmails", JSONObject(h.memberEmails))
                    put("invitedEmails", JSONArray(h.invitedEmails))
                    put("monthlyBudgetLimit", h.monthlyBudgetLimit)
                    put("currencySymbol", h.currencySymbol)
                }
            )
        }
        prefs()?.edit()?.putString(KEY_HOUSEHOLDS, arr.toString())?.apply()
    }

    private fun decodeHouseholds(raw: String?): Map<String, Household> {
        if (raw.isNullOrBlank()) return emptyMap()
        return runCatching {
            val arr = JSONArray(raw)
            val map = mutableMapOf<String, Household>()
            for (i in 0 until arr.length()) {
                val o = arr.getJSONObject(i)
                val id = o.optString("id", "")
                if (id.isNotBlank()) {
                    val memberUids = mutableListOf<String>()
                    o.optJSONArray("memberUids")?.let { a ->
                        for (j in 0 until a.length()) memberUids.add(a.optString(j))
                    }
                    val memberNames = mutableMapOf<String, String>()
                    o.optJSONObject("memberNames")?.let { m ->
                        m.keys().forEach { k -> memberNames[k] = m.optString(k) }
                    }
                    val memberEmails = mutableMapOf<String, String>()
                    o.optJSONObject("memberEmails")?.let { m ->
                        m.keys().forEach { k -> memberEmails[k] = m.optString(k) }
                    }
                    val invitedEmails = mutableListOf<String>()
                    o.optJSONArray("invitedEmails")?.let { a ->
                        for (j in 0 until a.length()) invitedEmails.add(a.optString(j))
                    }
                    val rawHhLimit = o.optDouble("monthlyBudgetLimit", 0.0)
                    map[id] = Household(
                        id = id,
                        name = o.optString("name", "Family Home"),
                        ownerUid = o.optString("ownerUid", ""),
                        joinCode = o.optString("joinCode", "TEST01"),
                        memberUids = memberUids,
                        memberNames = memberNames,
                        memberEmails = memberEmails,
                        invitedEmails = invitedEmails,
                        monthlyBudgetLimit = if (rawHhLimit == 75000.0) 0.0 else rawHhLimit,
                        currencySymbol = o.optString("currencySymbol", "₹"),
                        createdAt = Timestamp.now(),
                        updatedAt = Timestamp.now()
                    )
                }
            }
            map
        }.getOrDefault(emptyMap())
    }

    private fun expenseToJson(tx: ExpenseTransaction): JSONObject = JSONObject().apply {
        put("id", tx.id)
        put("userId", tx.userId)
        put("userName", tx.userName)
        put("householdId", tx.householdId)
        put("title", tx.title)
        put("amount", tx.amount)
        put("type", tx.type)
        put("category", tx.category)
        put("accountName", tx.accountName)
        put("paymentMode", tx.paymentMode)
        put("tags", JSONArray(tx.tags))
        put("notes", tx.notes)
        put("visibility", tx.visibility)
        put("smsSignature", tx.smsSignature)
        put("linkedSmsSignatures", JSONArray(tx.linkedSmsSignatures))
        put("rawSmsSender", tx.rawSmsSender)
        put("rawSmsBody", tx.rawSmsBody)
        put("rawSmsReceivedAtMillis", tx.rawSmsReceivedAtMillis)
        put("linkedRawSmsMessages", JSONArray(tx.linkedRawSmsMessages))
        put("referenceNumber", tx.referenceNumber)
        put("isExcludedFromExpense", tx.isExcludedFromExpense)
        put("refundedAmount", tx.refundedAmount)
        put("linkedRefundIds", JSONArray(tx.linkedRefundIds))
        put("refundOfTransactionId", tx.refundOfTransactionId)
        put("transactionDateMillis", tx.transactionDateMillis)
        put("memberUids", JSONArray(tx.memberUids))
    }

    private fun jsonToExpense(o: JSONObject): ExpenseTransaction {
        val tags = mutableListOf<String>()
        o.optJSONArray("tags")?.let { a ->
            for (j in 0 until a.length()) tags.add(a.optString(j))
        }
        val linkedSmsSignatures = mutableListOf<String>()
        o.optJSONArray("linkedSmsSignatures")?.let { a ->
            for (j in 0 until a.length()) linkedSmsSignatures.add(a.optString(j))
        }
        val linkedRawSmsMessages = mutableListOf<String>()
        o.optJSONArray("linkedRawSmsMessages")?.let { a ->
            for (j in 0 until a.length()) {
                val entry = a.optString(j, "").trim()
                if (entry.isNotBlank()) linkedRawSmsMessages.add(entry)
            }
        }
        val memberUids = mutableListOf<String>()
        o.optJSONArray("memberUids")?.let { a ->
            for (j in 0 until a.length()) memberUids.add(a.optString(j))
        }
        val linkedRefundIds = mutableListOf<String>()
        o.optJSONArray("linkedRefundIds")?.let { a ->
            for (j in 0 until a.length()) {
                val rid = a.optString(j, "").trim()
                if (rid.isNotBlank()) linkedRefundIds.add(rid)
            }
        }
        val dateMillis = o.optLong("transactionDateMillis", System.currentTimeMillis())
        return ExpenseTransaction(
            id = o.optString("id", ""),
            userId = o.optString("userId", ""),
            userName = o.optString("userName", "Me"),
            householdId = o.optString("householdId", ""),
            title = o.optString("title", ""),
            amount = o.optDouble("amount", 0.0),
            type = o.optString("type", "EXPENSE"),
            category = com.example.data.model.ExpenseCategories.normalizeCategory(o.optString("category", "Unknown")),
            accountName = o.optString("accountName", "Cash"),
            paymentMode = o.optString("paymentMode", "UPI"),
            tags = ExpenseTransaction.sanitizeTags(tags),
            notes = o.optString("notes", ""),
            visibility = o.optString("visibility", "PERSONAL"),
            smsSignature = o.optString("smsSignature", ""),
            linkedSmsSignatures = linkedSmsSignatures,
            rawSmsSender = o.optString("rawSmsSender", ""),
            rawSmsBody = o.optString("rawSmsBody", ""),
            rawSmsReceivedAtMillis = o.optLong("rawSmsReceivedAtMillis", 0L).coerceAtLeast(0L),
            linkedRawSmsMessages = linkedRawSmsMessages,
            referenceNumber = o.optString("referenceNumber", ""),
            isExcludedFromExpense = o.optBoolean("isExcludedFromExpense", false),
            refundedAmount = o.optDouble("refundedAmount", 0.0).coerceAtLeast(0.0),
            linkedRefundIds = linkedRefundIds,
            refundOfTransactionId = o.optString("refundOfTransactionId", ""),
            transactionDateMillis = dateMillis,
            memberUids = memberUids,
            createdAt = Timestamp(Date(dateMillis)),
            updatedAt = Timestamp.now()
        )
    }

    private fun saveLinkedDuplicateSnapshots() {
        val root = JSONObject()
        linkedDuplicateSnapshots.forEach { (primaryId, list) ->
            if (primaryId.isNotBlank() && list.isNotEmpty()) {
                val arr = JSONArray()
                list.forEach { arr.put(expenseToJson(it)) }
                root.put(primaryId, arr)
            }
        }
        prefs()?.edit()?.putString(KEY_LINKED_DUPLICATE_SNAPSHOTS, root.toString())?.apply()
    }

    private fun decodeLinkedDuplicateSnapshots(raw: String?): Map<String, List<ExpenseTransaction>> {
        if (raw.isNullOrBlank()) return emptyMap()
        return runCatching {
            val root = JSONObject(raw)
            val result = mutableMapOf<String, List<ExpenseTransaction>>()
            root.keys().forEach { primaryId ->
                val arr = root.optJSONArray(primaryId) ?: return@forEach
                val items = mutableListOf<ExpenseTransaction>()
                for (i in 0 until arr.length()) {
                    items.add(jsonToExpense(arr.getJSONObject(i)))
                }
                if (items.isNotEmpty()) result[primaryId] = items
            }
            result
        }.getOrDefault(emptyMap())
    }

    private fun saveExpenses(list: List<ExpenseTransaction>) {
        val arr = JSONArray()
        list.forEach { tx -> arr.put(expenseToJson(tx)) }
        prefs()?.edit()?.putString(KEY_EXPENSES, arr.toString())?.apply()
    }

    private fun decodeExpenses(raw: String?): List<ExpenseTransaction> {
        if (raw.isNullOrBlank()) return emptyList()
        return runCatching {
            val arr = JSONArray(raw)
            val list = mutableListOf<ExpenseTransaction>()
            for (i in 0 until arr.length()) {
                list.add(jsonToExpense(arr.getJSONObject(i)))
            }
            list
        }.getOrDefault(emptyList())
    }

    private fun saveBudgets(list: List<CategoryBudget>) {
        val arr = JSONArray()
        list.forEach { b ->
            arr.put(
                JSONObject().apply {
                    put("id", b.id)
                    put("userId", b.userId)
                    put("householdId", b.householdId)
                    put("category", b.category)
                    put("monthlyLimit", b.monthlyLimit)
                    put("alertThresholdPercent", b.alertThresholdPercent)
                    put("memberUids", JSONArray(b.memberUids))
                }
            )
        }
        prefs()?.edit()?.putString(KEY_BUDGETS, arr.toString())?.apply()
    }

    private fun decodeBudgets(raw: String?): List<CategoryBudget> {
        if (raw.isNullOrBlank()) return emptyList()
        return runCatching {
            val arr = JSONArray(raw)
            val list = mutableListOf<CategoryBudget>()
            for (i in 0 until arr.length()) {
                val o = arr.getJSONObject(i)
                val memberUids = mutableListOf<String>()
                o.optJSONArray("memberUids")?.let { a ->
                    for (j in 0 until a.length()) memberUids.add(a.optString(j))
                }
                list.add(
                    CategoryBudget(
                        id = o.optString("id", ""),
                        userId = o.optString("userId", ""),
                        householdId = o.optString("householdId", ""),
                        category = com.example.data.model.ExpenseCategories.normalizeCategory(o.optString("category", "Unknown")),
                        monthlyLimit = o.optDouble("monthlyLimit", 5000.0),
                        alertThresholdPercent = o.optLong("alertThresholdPercent", 80L),
                        memberUids = memberUids,
                        createdAt = Timestamp.now(),
                        updatedAt = Timestamp.now()
                    )
                )
            }
            list
        }.getOrDefault(emptyList())
    }

    private fun saveAccounts(list: List<FinancialAccount>) {
        val arr = JSONArray()
        list.forEach { a ->
            arr.put(
                JSONObject().apply {
                    put("id", a.id)
                    put("userId", a.userId)
                    put("name", a.name)
                    put("bankName", a.bankName)
                    put("accountType", a.accountType)
                    put("lastFourDigits", a.lastFourDigits)
                    put("balance", a.balance)
                    put("creditLimit", a.creditLimit)
                    put("linkedBankAccountId", a.linkedBankAccountId)
                    put("linkedBankAccountName", a.linkedBankAccountName)
                    put("monthlySpendLimit", a.monthlySpendLimit)
                    put("billingCycleDay", a.billingCycleDay.coerceIn(1, 31))
                    put("spendLimitPeriod", a.spendLimitPeriod)
                    put("spendLimitStartMillis", a.spendLimitStartMillis)
                    put("spendLimitEndMillis", a.spendLimitEndMillis)
                    put("alertThresholdPercent", a.alertThresholdPercent)
                    put("isHidden", a.isHidden)
                    put("isSharedVisible", a.isSharedVisible)
                    put("lastBalanceSmsSender", a.lastBalanceSmsSender)
                    put("lastBalanceSmsBody", a.lastBalanceSmsBody)
                    put("lastBalanceSmsReceivedAtMillis", a.lastBalanceSmsReceivedAtMillis)
                    put("recentBalanceSmsEntries", JSONArray(a.recentBalanceSmsEntries.take(FinancialAccount.MAX_RECENT_BALANCE_SMS)))
                }
            )
        }
        prefs()?.edit()?.putString(KEY_ACCOUNTS, arr.toString())?.apply()
    }

    private fun decodeAccounts(raw: String?): List<FinancialAccount> {
        if (raw.isNullOrBlank()) return emptyList()
        return runCatching {
            val arr = JSONArray(raw)
            val list = mutableListOf<FinancialAccount>()
            for (i in 0 until arr.length()) {
                val o = arr.getJSONObject(i)
                val recentBalArr = o.optJSONArray("recentBalanceSmsEntries")
                val recentBalList = buildList {
                    if (recentBalArr != null) {
                        for (j in 0 until recentBalArr.length()) {
                            val item = recentBalArr.optString(j, "")
                            if (item.isNotBlank()) add(item)
                        }
                    }
                }.take(FinancialAccount.MAX_RECENT_BALANCE_SMS)
                list.add(
                    FinancialAccount(
                        id = o.optString("id", ""),
                        userId = o.optString("userId", ""),
                        name = o.optString("name", "Bank"),
                        bankName = o.optString("bankName", "Bank"),
                        accountType = FinancialAccount.normalizeAccountType(o.optString("accountType", "BANK")),
                        lastFourDigits = o.optString("lastFourDigits", ""),
                        balance = o.optDouble("balance", 0.0),
                        creditLimit = o.optDouble("creditLimit", 0.0),
                        linkedBankAccountId = o.optString("linkedBankAccountId", ""),
                        linkedBankAccountName = o.optString("linkedBankAccountName", ""),
                        monthlySpendLimit = o.optDouble("monthlySpendLimit", 0.0),
                        billingCycleDay = o.optInt("billingCycleDay", 1).coerceIn(1, 31),
                        spendLimitPeriod = com.example.data.model.AccountLimitPeriod.fromRaw(
                            o.optString("spendLimitPeriod", "MONTHLY")
                        ).name,
                        spendLimitStartMillis = o.optLong("spendLimitStartMillis", 0L),
                        spendLimitEndMillis = o.optLong("spendLimitEndMillis", 0L),
                        alertThresholdPercent = o.optLong("alertThresholdPercent", 80L),
                        isHidden = o.optBoolean("isHidden", false),
                        isSharedVisible = o.optBoolean("isSharedVisible", true),
                        lastBalanceSmsSender = o.optString("lastBalanceSmsSender", ""),
                        lastBalanceSmsBody = o.optString("lastBalanceSmsBody", ""),
                        lastBalanceSmsReceivedAtMillis = o.optLong("lastBalanceSmsReceivedAtMillis", 0L),
                        recentBalanceSmsEntries = recentBalList,
                        createdAt = Timestamp.now(),
                        updatedAt = Timestamp.now()
                    )
                )
            }
            list
        }.getOrDefault(emptyList())
    }

    private fun saveSmsRawMap(map: Map<String, SmsRawRecord>) {
        val arr = JSONArray()
        // Keep up to the 800 most recent SMS bodies so SharedPreferences stays fast and compact
        map.values
            .sortedByDescending { it.timestamp }
            .take(800)
            .forEach { r ->
                arr.put(
                    JSONObject().apply {
                        put("signature", r.signature)
                        put("sender", r.sender)
                        put("body", r.body)
                        put("timestamp", r.timestamp)
                    }
                )
            }
        prefs()?.edit()?.putString(KEY_SMS_RAW_MAP, arr.toString())?.apply()
    }

    private fun decodeSmsRawMap(raw: String?): Map<String, SmsRawRecord> {
        if (raw.isNullOrBlank()) return emptyMap()
        return runCatching {
            val arr = JSONArray(raw)
            val map = mutableMapOf<String, SmsRawRecord>()
            for (i in 0 until arr.length()) {
                val o = arr.getJSONObject(i)
                val sig = o.optString("signature", "")
                val body = o.optString("body", "")
                if (sig.isNotBlank() && body.isNotBlank()) {
                    map[sig] = SmsRawRecord(
                        signature = sig,
                        sender = o.optString("sender", ""),
                        body = body,
                        timestamp = o.optLong("timestamp", 0L)
                    )
                }
            }
            map
        }.getOrDefault(emptyMap())
    }
}
