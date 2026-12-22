package com.example.data.export

import android.content.Context
import android.os.Build
import com.example.data.local.LocalAccountSessionManager
import com.example.data.model.BillReminder
import com.example.data.model.CrashlyticsSettings
import com.example.data.model.ExpenseCategories
import com.example.data.model.ExpertFeatureFlagsSettings
import com.example.data.model.FcmPushSettings
import com.example.data.model.WallpaperColorAccent
import com.example.data.model.WallpaperDensity
import com.example.data.model.WallpaperPatternStyle
import com.example.data.model.WallpaperSettings
import com.example.data.rules.AutoLearningSettings
import com.example.data.rules.LearnedMerchantRule
import com.example.data.rules.MerchantFingerprinter
import com.example.ui.theme.AppPrimaryColorOption
import com.example.ui.theme.AppThemeMode
import com.example.ui.viewmodel.SmsSyncPeriodOption
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale
import org.json.JSONArray
import org.json.JSONObject

enum class RulesImportMode(val label: String, val subtitle: String) {
    MERGE(
        label = "Merge with Existing",
        subtitle = "Apply settings & combine imported rules with any rules already on this phone"
    ),
    REPLACE(
        label = "Replace Existing Rules",
        subtitle = "Apply settings & replace local rules and reminders with this backup"
    )
}

data class SettingsAndRulesBackupPayload(
    val schemaVersion: Int = 1,
    val exportedAtMillis: Long = System.currentTimeMillis(),
    val deviceLabel: String = "",
    // Appearance & UX
    val themeMode: AppThemeMode = AppThemeMode.SYSTEM,
    val primaryColorOption: AppPrimaryColorOption = AppPrimaryColorOption.KIWI_GREEN,
    val customPrimaryColorArgb: Long = 0xFF65A30DL,
    val amoledDarkEnabled: Boolean = false,
    val hapticFeedbackEnabled: Boolean = true,
    val showBillRemindersSection: Boolean = true,
    val wallpaperSettings: WallpaperSettings = WallpaperSettings(),
    // General & Household & SMS Sync
    val preferredCurrency: String = "₹",
    val fxAutoConvertEnabled: Boolean = true,
    val fxNetworkPreference: String = "AUTO",
    val fxBankFeePercent: Double = 0.0,
    val householdFeatureEnabled: Boolean = false,
    val defaultTransactionsToFamily: Boolean = true,
    val appLockEnabled: Boolean = false,
    val accountSectionOrder: List<com.example.data.model.AccountSectionType> = com.example.data.local.LocalAccountSessionManager.DEFAULT_ACCOUNT_SECTION_ORDER,
    val smsSyncPeriodOption: SmsSyncPeriodOption = SmsSyncPeriodOption.ALL_TIME,
    val smsSyncCustomStartMillis: Long? = null,
    val smsSyncCustomEndMillis: Long? = null,
    // Notifications
    val fcmPushSettings: FcmPushSettings = FcmPushSettings(),
    // Categories & Emojis
    val customCategories: List<String> = emptyList(),
    val customCategoryEmojis: Map<String, String> = emptyMap(),
    // Auto-Learning Settings & All Rules
    val autoLearningSettings: AutoLearningSettings = AutoLearningSettings(),
    val learnedMerchantRules: List<LearnedMerchantRule> = emptyList(),
    // Bill Reminders
    val billReminders: List<BillReminder> = emptyList(),
    // Advanced
    val crashlyticsSettings: CrashlyticsSettings = CrashlyticsSettings(),
    val expertFeatureFlags: ExpertFeatureFlagsSettings = ExpertFeatureFlagsSettings()
)

data class SettingsBackupImportSummary(
    val rulesCount: Int,
    val keywordsCount: Int,
    val customCategoriesCount: Int,
    val billRemindersCount: Int,
    val preferredCurrency: String
)

/**
 * Portable JSON exporter & importer for all app settings and smart rules so users can
 * transfer their full app configuration to a new phone in one file (zero storage permissions).
 */
object SettingsAndRulesBackupManager {

    const val BACKUP_FORMAT_ID = "onefamily_settings_rules_backup"
    const val CURRENT_SCHEMA_VERSION = 1

    fun suggestBackupFileName(nowMillis: Long = System.currentTimeMillis()): String {
        val stamp = SimpleDateFormat("yyyy-MM-dd", Locale.US).format(Date(nowMillis))
        return "onefamily_setup_$stamp.json"
    }

    fun captureCurrentBackup(
        context: Context,
        preferredCurrency: String,
        smsSyncPeriodOption: SmsSyncPeriodOption,
        smsSyncCustomRange: Pair<Long, Long>?
    ): SettingsAndRulesBackupPayload {
        LocalAccountSessionManager.ensureInitialized(context)
        val deviceLabel = listOf(Build.MANUFACTURER, Build.MODEL)
            .map { it.orEmpty().trim() }
            .filter { it.isNotBlank() }
            .joinToString(" ")
            .ifBlank { "Android Device" }

        return SettingsAndRulesBackupPayload(
            schemaVersion = CURRENT_SCHEMA_VERSION,
            exportedAtMillis = System.currentTimeMillis(),
            deviceLabel = deviceLabel,
            themeMode = LocalAccountSessionManager.themeMode.value,
            primaryColorOption = LocalAccountSessionManager.primaryColorOption.value,
            customPrimaryColorArgb = LocalAccountSessionManager.customPrimaryColorArgb.value,
            amoledDarkEnabled = LocalAccountSessionManager.amoledDarkEnabled.value,
            hapticFeedbackEnabled = LocalAccountSessionManager.hapticFeedbackEnabled.value,
            showBillRemindersSection = LocalAccountSessionManager.showBillRemindersSection.value,
            wallpaperSettings = LocalAccountSessionManager.wallpaperSettings.value,
            preferredCurrency = preferredCurrency.trim().ifBlank { "₹" },
            fxAutoConvertEnabled = LocalAccountSessionManager.fxAutoConvertEnabled.value,
            fxNetworkPreference = LocalAccountSessionManager.fxNetworkPreference.value.name,
            fxBankFeePercent = LocalAccountSessionManager.fxBankFeePercent.value,
            householdFeatureEnabled = LocalAccountSessionManager.householdFeatureEnabled.value,
            defaultTransactionsToFamily = LocalAccountSessionManager.defaultTransactionsToFamily.value,
            appLockEnabled = LocalAccountSessionManager.appLockEnabled.value,
            accountSectionOrder = LocalAccountSessionManager.accountSectionOrder.value,
            smsSyncPeriodOption = smsSyncPeriodOption,
            smsSyncCustomStartMillis = smsSyncCustomRange?.first,
            smsSyncCustomEndMillis = smsSyncCustomRange?.second,
            fcmPushSettings = LocalAccountSessionManager.fcmPushSettings.value,
            customCategories = LocalAccountSessionManager.customCategories.value,
            customCategoryEmojis = LocalAccountSessionManager.customCategoryEmojis.value,
            autoLearningSettings = LocalAccountSessionManager.autoLearningSettings.value.copy(
                dismissedRefundTransactionIds = emptySet() // Transaction IDs are device/account specific
            ),
            learnedMerchantRules = LocalAccountSessionManager.learnedMerchantRules.value,
            billReminders = LocalAccountSessionManager.billReminders.value,
            crashlyticsSettings = LocalAccountSessionManager.crashlyticsSettings.value,
            expertFeatureFlags = LocalAccountSessionManager.expertFeatureFlags.value
        )
    }

    fun encodeToJson(payload: SettingsAndRulesBackupPayload): String {
        val root = JSONObject()
        root.put("format", BACKUP_FORMAT_ID)
        root.put("schemaVersion", payload.schemaVersion)
        root.put("exportedAtMillis", payload.exportedAtMillis)
        root.put("deviceLabel", payload.deviceLabel)

        root.put(
            "appearance",
            JSONObject().apply {
                put("themeMode", payload.themeMode.name)
                put("primaryColorOption", payload.primaryColorOption.name)
                put("customPrimaryColorArgb", payload.customPrimaryColorArgb)
                put("amoledDarkEnabled", payload.amoledDarkEnabled)
                put("hapticFeedbackEnabled", payload.hapticFeedbackEnabled)
                put("showBillRemindersSection", payload.showBillRemindersSection)
                put(
                    "wallpaper",
                    JSONObject().apply {
                        put("enabled", payload.wallpaperSettings.enabled)
                        put("style", payload.wallpaperSettings.style.name)
                        put("colorAccent", payload.wallpaperSettings.colorAccent.name)
                        put("density", payload.wallpaperSettings.density.name)
                        put("opacityPercent", payload.wallpaperSettings.opacityPercent)
                    }
                )
            }
        )

        root.put(
            "general",
            JSONObject().apply {
                put("preferredCurrency", payload.preferredCurrency)
                put("fxAutoConvertEnabled", payload.fxAutoConvertEnabled)
                put("fxNetworkPreference", payload.fxNetworkPreference)
                put("fxBankFeePercent", payload.fxBankFeePercent)
                put("householdFeatureEnabled", payload.householdFeatureEnabled)
                put("defaultTransactionsToFamily", payload.defaultTransactionsToFamily)
                put("appLockEnabled", payload.appLockEnabled)
                put(
                    "accountSectionOrder",
                    JSONArray(payload.accountSectionOrder.map { it.name })
                )
                put("smsSyncPeriodOption", payload.smsSyncPeriodOption.name)
                if (payload.smsSyncCustomStartMillis != null && payload.smsSyncCustomEndMillis != null) {
                    put("smsSyncCustomStartMillis", payload.smsSyncCustomStartMillis)
                    put("smsSyncCustomEndMillis", payload.smsSyncCustomEndMillis)
                }
            }
        )

        root.put(
            "notifications",
            JSONObject().apply {
                val n = payload.fcmPushSettings
                put("expenseAlertsEnabled", n.expenseAlertsEnabled)
                put("incomeAlertsEnabled", n.incomeAlertsEnabled)
                put("familyTransactionAlertsEnabled", n.familyTransactionAlertsEnabled)
                put("budgetThresholdAlertsEnabled", n.budgetThresholdAlertsEnabled)
                put("creditCardLimitAlertsEnabled", n.creditCardLimitAlertsEnabled)
                put("creditCardAlertThresholdPercent", n.creditCardAlertThresholdPercent)
                put("dailySummaryEnabled", n.dailySummaryEnabled)
                put("weeklySummaryEnabled", n.weeklySummaryEnabled)
                put("monthlySummaryEnabled", n.monthlySummaryEnabled)
                put("dailySummaryHour", n.dailySummaryHour)
                put("dailySummaryMinute", n.dailySummaryMinute)
                put("weeklySummaryHour", n.weeklySummaryHour)
                put("weeklySummaryMinute", n.weeklySummaryMinute)
                put("weeklySummaryDayOfWeek", n.weeklySummaryDayOfWeek)
                put("monthlySummaryHour", n.monthlySummaryHour)
                put("monthlySummaryMinute", n.monthlySummaryMinute)
                put("subscribedTopic", n.subscribedTopic)
            }
        )

        root.put("customCategories", JSONArray(payload.customCategories))
        root.put(
            "customCategoryEmojis",
            JSONObject().apply {
                payload.customCategoryEmojis.forEach { (k, v) ->
                    if (k.isNotBlank() && v.isNotBlank()) put(k, v)
                }
            }
        )

        root.put(
            "autoLearningSettings",
            JSONObject().apply {
                val s = payload.autoLearningSettings
                put("autoCategorizeEnabled", s.autoCategorizeEnabled)
                put("autoExcludeMerchantsEnabled", s.autoExcludeMerchantsEnabled)
                put("autoExcludeSelfTransfersEnabled", s.autoExcludeSelfTransfersEnabled)
                put("autoExcludeCardBillsEnabled", s.autoExcludeCardBillsEnabled)
                put("autoExcludeWalletTopUpsEnabled", s.autoExcludeWalletTopUpsEnabled)
                put("refundSuggestionsEnabled", s.refundSuggestionsEnabled)
                put("customExcludeKeywords", JSONArray(s.customExcludeKeywords))
            }
        )

        root.put(
            "learnedMerchantRules",
            JSONArray().apply {
                payload.learnedMerchantRules.forEach { r ->
                    put(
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
            }
        )

        root.put(
            "billReminders",
            JSONArray().apply {
                payload.billReminders.forEach { item ->
                    put(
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
            }
        )

        root.put(
            "advanced",
            JSONObject().apply {
                put("crashReportingEnabled", payload.crashlyticsSettings.crashReportingEnabled)
                put("expertModeEnabled", payload.expertFeatureFlags.expertModeEnabled)
                put("crashAnalyticsFeatureEnabled", payload.expertFeatureFlags.crashAnalyticsFeatureEnabled)
                put("fcmPushDiagnosticsEnabled", payload.expertFeatureFlags.fcmPushDiagnosticsEnabled)
            }
        )

        return root.toString(2)
    }

    fun decodeFromJson(rawJson: String): Result<SettingsAndRulesBackupPayload> = runCatching {
        val cleaned = rawJson.trim().removePrefix("\uFEFF")
        require(cleaned.startsWith("{")) { "Selected file is not a valid JSON backup." }
        val root = JSONObject(cleaned)

        val format = root.optString("format", "")
        val hasKnownSection = root.has("appearance") ||
            root.has("learnedMerchantRules") ||
            root.has("autoLearningSettings") ||
            root.has("general")
        require(format == BACKUP_FORMAT_ID || hasKnownSection) {
            "This file is not a recognized settings & rules backup."
        }

        val appObj = root.optJSONObject("appearance") ?: JSONObject()
        val wpObj = appObj.optJSONObject("wallpaper") ?: JSONObject()
        val wallpaper = WallpaperSettings(
            enabled = wpObj.optBoolean("enabled", true),
            style = runCatching {
                WallpaperPatternStyle.valueOf(wpObj.optString("style", WallpaperPatternStyle.WHATSAPP_DOODLES.name))
            }.getOrDefault(WallpaperPatternStyle.WHATSAPP_DOODLES),
            colorAccent = runCatching {
                WallpaperColorAccent.valueOf(wpObj.optString("colorAccent", WallpaperColorAccent.THEME_ADAPTIVE.name))
            }.getOrDefault(WallpaperColorAccent.THEME_ADAPTIVE),
            density = runCatching {
                WallpaperDensity.valueOf(wpObj.optString("density", WallpaperDensity.BALANCED.name))
            }.getOrDefault(WallpaperDensity.BALANCED),
            opacityPercent = wpObj.optInt("opacityPercent", 11).coerceIn(4, 28)
        )

        val genObj = root.optJSONObject("general") ?: JSONObject()
        val customStart = if (genObj.has("smsSyncCustomStartMillis")) genObj.optLong("smsSyncCustomStartMillis", -1L).takeIf { it > 0L } else null
        val customEnd = if (genObj.has("smsSyncCustomEndMillis")) genObj.optLong("smsSyncCustomEndMillis", -1L).takeIf { it > 0L } else null

        val notifObj = root.optJSONObject("notifications") ?: JSONObject()
        val dailyHour = notifObj.optInt("dailySummaryHour", 20).coerceIn(0, 23)
        val dailyMin = notifObj.optInt("dailySummaryMinute", 0).coerceIn(0, 59)
        val fcmSettings = FcmPushSettings(
            expenseAlertsEnabled = notifObj.optBoolean("expenseAlertsEnabled", true),
            incomeAlertsEnabled = notifObj.optBoolean("incomeAlertsEnabled", true),
            familyTransactionAlertsEnabled = notifObj.optBoolean("familyTransactionAlertsEnabled", true),
            budgetThresholdAlertsEnabled = notifObj.optBoolean("budgetThresholdAlertsEnabled", true),
            creditCardLimitAlertsEnabled = notifObj.optBoolean("creditCardLimitAlertsEnabled", true),
            creditCardAlertThresholdPercent = notifObj.optInt("creditCardAlertThresholdPercent", 80).coerceIn(1, 100),
            dailySummaryEnabled = notifObj.optBoolean("dailySummaryEnabled", true),
            weeklySummaryEnabled = notifObj.optBoolean("weeklySummaryEnabled", true),
            monthlySummaryEnabled = notifObj.optBoolean("monthlySummaryEnabled", true),
            dailySummaryHour = dailyHour,
            dailySummaryMinute = dailyMin,
            weeklySummaryHour = notifObj.optInt("weeklySummaryHour", 10).coerceIn(0, 23),
            weeklySummaryMinute = notifObj.optInt("weeklySummaryMinute", 0).coerceIn(0, 59),
            weeklySummaryDayOfWeek = notifObj.optInt("weeklySummaryDayOfWeek", Calendar.SUNDAY)
                .coerceIn(Calendar.SUNDAY, Calendar.SATURDAY),
            monthlySummaryHour = notifObj.optInt("monthlySummaryHour", 9).coerceIn(0, 23),
            monthlySummaryMinute = notifObj.optInt("monthlySummaryMinute", 0).coerceIn(0, 59),
            summaryNotificationHour = dailyHour,
            summaryNotificationMinute = dailyMin,
            subscribedTopic = notifObj.optString("subscribedTopic", "household_shared").ifBlank { "household_shared" }
        )

        val customCats = buildList {
            root.optJSONArray("customCategories")?.let { arr ->
                for (i in 0 until arr.length()) {
                    val cat = arr.optString(i, "").trim().take(60)
                    if (cat.length >= 2) add(ExpenseCategories.normalizeCategory(cat))
                }
            }
        }.distinctBy { it.lowercase() }

        val customEmojis = buildMap {
            root.optJSONObject("customCategoryEmojis")?.let { obj ->
                val keys = obj.keys()
                while (keys.hasNext()) {
                    val k = keys.next().trim().lowercase()
                    val v = obj.optString(k, "").trim()
                    if (k.isNotBlank() && v.isNotBlank()) put(k, v)
                }
            }
        }

        val learnObj = root.optJSONObject("autoLearningSettings") ?: JSONObject()
        val keywords = buildList {
            learnObj.optJSONArray("customExcludeKeywords")?.let { arr ->
                for (i in 0 until arr.length()) {
                    val kw = arr.optString(i, "").trim().take(40)
                    if (kw.length >= 2) add(kw)
                }
            }
        }.distinctBy { it.lowercase() }.take(40)

        val autoLearning = AutoLearningSettings(
            autoCategorizeEnabled = learnObj.optBoolean("autoCategorizeEnabled", true),
            autoExcludeMerchantsEnabled = learnObj.optBoolean("autoExcludeMerchantsEnabled", true),
            autoExcludeSelfTransfersEnabled = learnObj.optBoolean("autoExcludeSelfTransfersEnabled", true),
            autoExcludeCardBillsEnabled = learnObj.optBoolean("autoExcludeCardBillsEnabled", true),
            autoExcludeWalletTopUpsEnabled = learnObj.optBoolean("autoExcludeWalletTopUpsEnabled", true),
            refundSuggestionsEnabled = learnObj.optBoolean("refundSuggestionsEnabled", true),
            customExcludeKeywords = keywords,
            dismissedRefundTransactionIds = emptySet()
        )

        val rules = buildList {
            root.optJSONArray("learnedMerchantRules")?.let { arr ->
                for (i in 0 until arr.length()) {
                    val o = arr.optJSONObject(i) ?: continue
                    val rawKey = o.optString("merchantKey", "").trim()
                    val key = MerchantFingerprinter.normalizeMerchantKey(rawKey).ifBlank { rawKey }
                    if (key.length < 2) continue
                    val tokens = buildList {
                        o.optJSONArray("matchTokens")?.let { tArr ->
                            for (j in 0 until tArr.length()) {
                                val tok = tArr.optString(j, "").trim()
                                if (tok.isNotBlank()) add(tok)
                            }
                        }
                    }.ifEmpty { MerchantFingerprinter.extractSignificantTokens(key) }
                    val rawCat = o.optString("learnedCategory", "").trim()
                    val normCat = if (rawCat.isNotBlank()) ExpenseCategories.normalizeCategory(rawCat) else ""
                    add(
                        LearnedMerchantRule(
                            id = o.optString("id", "rule_imp_$i").ifBlank { "rule_imp_$i" },
                            merchantKey = key,
                            matchTokens = tokens,
                            displayName = o.optString("displayName", MerchantFingerprinter.displayLabel(key)).take(60),
                            sampleTitle = o.optString("sampleTitle", key).take(120),
                            learnedCategory = normCat,
                            autoExclude = o.optBoolean("autoExclude", false),
                            explicitExcludeOverride = o.optBoolean("explicitExcludeOverride", false),
                            isEnabled = o.optBoolean("isEnabled", true),
                            isUserCreated = o.optBoolean("isUserCreated", false),
                            hitCount = o.optInt("hitCount", 0).coerceAtLeast(0),
                            updatedAtMillis = o.optLong("updatedAtMillis", System.currentTimeMillis())
                        )
                    )
                }
            }
        }.distinctBy { it.merchantKey.lowercase() }

        val reminders = buildList {
            root.optJSONArray("billReminders")?.let { arr ->
                for (i in 0 until arr.length()) {
                    val o = arr.optJSONObject(i) ?: continue
                    val title = o.optString("title", "").trim().take(60)
                    if (title.isBlank()) continue
                    add(
                        BillReminder(
                            id = o.optString("id", "bill_imp_$i").ifBlank { "bill_imp_$i" },
                            title = title,
                            merchantName = o.optString("merchantName", "").trim().take(60),
                            amount = o.optDouble("amount", 0.0).coerceAtLeast(0.0),
                            dueDayOfMonth = o.optInt("dueDayOfMonth", 1).coerceIn(1, 31),
                            category = ExpenseCategories.normalizeCategory(
                                o.optString("category", "Bills & Utilities")
                            ),
                            accountName = o.optString("accountName", "").trim().take(60),
                            isPaidCurrentCycle = o.optBoolean("isPaidCurrentCycle", false),
                            paidCycleKey = o.optString("paidCycleKey", "").trim().take(16),
                            linkedTransactionId = o.optString("linkedTransactionId", "").trim().take(128),
                            linkedTransactionTitle = o.optString("linkedTransactionTitle", "").trim().take(150),
                            linkedTransactionAmount = o.optDouble("linkedTransactionAmount", 0.0).coerceAtLeast(0.0),
                            linkedTransactionDateMillis = o.optLong("linkedTransactionDateMillis", 0L).coerceAtLeast(0L),
                            paidAtMillis = o.optLong("paidAtMillis", 0L).coerceAtLeast(0L)
                        )
                    )
                }
            }
        }

        val advObj = root.optJSONObject("advanced") ?: JSONObject()

        SettingsAndRulesBackupPayload(
            schemaVersion = root.optInt("schemaVersion", CURRENT_SCHEMA_VERSION),
            exportedAtMillis = root.optLong("exportedAtMillis", System.currentTimeMillis()),
            deviceLabel = root.optString("deviceLabel", "Another Device"),
            themeMode = runCatching {
                AppThemeMode.valueOf(appObj.optString("themeMode", AppThemeMode.SYSTEM.name))
            }.getOrDefault(AppThemeMode.SYSTEM),
            primaryColorOption = runCatching {
                AppPrimaryColorOption.valueOf(
                    appObj.optString("primaryColorOption", AppPrimaryColorOption.KIWI_GREEN.name)
                )
            }.getOrDefault(AppPrimaryColorOption.KIWI_GREEN),
            customPrimaryColorArgb = appObj.optLong("customPrimaryColorArgb", 0xFF65A30DL),
            amoledDarkEnabled = appObj.optBoolean("amoledDarkEnabled", false),
            hapticFeedbackEnabled = appObj.optBoolean("hapticFeedbackEnabled", true),
            showBillRemindersSection = appObj.optBoolean("showBillRemindersSection", true),
            wallpaperSettings = wallpaper,
            preferredCurrency = genObj.optString("preferredCurrency", "₹").trim().take(6).ifBlank { "₹" },
            fxAutoConvertEnabled = genObj.optBoolean("fxAutoConvertEnabled", true),
            fxNetworkPreference = genObj.optString("fxNetworkPreference", "AUTO"),
            fxBankFeePercent = genObj.optDouble("fxBankFeePercent", 0.0).coerceIn(0.0, 15.0),
            householdFeatureEnabled = genObj.optBoolean("householdFeatureEnabled", false),
            defaultTransactionsToFamily = genObj.optBoolean("defaultTransactionsToFamily", true),
            appLockEnabled = genObj.optBoolean("appLockEnabled", false),
            accountSectionOrder = buildList<com.example.data.model.AccountSectionType> {
                genObj.optJSONArray("accountSectionOrder")?.let { arr ->
                    for (i in 0 until arr.length()) {
                        val rawType = arr.optString(i, "").trim()
                        com.example.data.model.AccountSectionType.entries
                            .firstOrNull { it.name.equals(rawType, ignoreCase = true) }
                            ?.let { add(it) }
                    }
                }
            }.let { parsed ->
                val defaults = LocalAccountSessionManager.DEFAULT_ACCOUNT_SECTION_ORDER
                (parsed + defaults).distinct()
            },
            smsSyncPeriodOption = runCatching {
                SmsSyncPeriodOption.valueOf(
                    genObj.optString("smsSyncPeriodOption", SmsSyncPeriodOption.ALL_TIME.name)
                )
            }.getOrDefault(SmsSyncPeriodOption.ALL_TIME),
            smsSyncCustomStartMillis = customStart,
            smsSyncCustomEndMillis = customEnd,
            fcmPushSettings = fcmSettings,
            customCategories = customCats,
            customCategoryEmojis = customEmojis,
            autoLearningSettings = autoLearning,
            learnedMerchantRules = rules,
            billReminders = reminders,
            crashlyticsSettings = CrashlyticsSettings(
                crashReportingEnabled = advObj.optBoolean("crashReportingEnabled", true)
            ),
            expertFeatureFlags = ExpertFeatureFlagsSettings(
                expertModeEnabled = advObj.optBoolean("expertModeEnabled", false),
                crashAnalyticsFeatureEnabled = advObj.optBoolean("crashAnalyticsFeatureEnabled", true),
                fcmPushDiagnosticsEnabled = advObj.optBoolean("fcmPushDiagnosticsEnabled", true)
            )
        )
    }

    fun applyBackupToDevice(
        context: Context,
        payload: SettingsAndRulesBackupPayload,
        mode: RulesImportMode
    ): SettingsBackupImportSummary {
        LocalAccountSessionManager.ensureInitialized(context)

        // 1. Appearance & Theme
        LocalAccountSessionManager.setThemeMode(context, payload.themeMode)
        if (payload.primaryColorOption == AppPrimaryColorOption.CUSTOM_COLOR) {
            LocalAccountSessionManager.setCustomPrimaryColor(context, payload.customPrimaryColorArgb)
        } else {
            LocalAccountSessionManager.setCustomPrimaryColorValueOnly(context, payload.customPrimaryColorArgb)
            LocalAccountSessionManager.setPrimaryColorOption(context, payload.primaryColorOption)
        }
        LocalAccountSessionManager.setAmoledDarkEnabled(context, payload.amoledDarkEnabled)
        LocalAccountSessionManager.setHapticFeedbackEnabled(context, payload.hapticFeedbackEnabled)
        LocalAccountSessionManager.setShowBillRemindersSection(context, payload.showBillRemindersSection)
        LocalAccountSessionManager.setWallpaperSettings(context, payload.wallpaperSettings)

        // 2. Household toggle, section order, Notifications & Advanced
        LocalAccountSessionManager.setFxAutoConvertEnabled(context, payload.fxAutoConvertEnabled)
        LocalAccountSessionManager.setFxNetworkPreference(
            context,
            com.example.data.currency.FxNetworkPreference.fromRaw(payload.fxNetworkPreference)
        )
        LocalAccountSessionManager.setFxBankFeePercent(context, payload.fxBankFeePercent)
        LocalAccountSessionManager.setHouseholdFeatureEnabled(context, payload.householdFeatureEnabled)
        LocalAccountSessionManager.setDefaultTransactionsToFamily(context, payload.defaultTransactionsToFamily)
        LocalAccountSessionManager.setAppLockEnabled(context, payload.appLockEnabled)
        LocalAccountSessionManager.setAccountSectionOrder(context, payload.accountSectionOrder)
        LocalAccountSessionManager.setFcmPushSettings(context, payload.fcmPushSettings)
        LocalAccountSessionManager.setCrashlyticsSettings(context, payload.crashlyticsSettings)
        LocalAccountSessionManager.setExpertFeatureFlags(context, payload.expertFeatureFlags)

        // 3. Custom Categories & Emojis
        val mergedCategoriesCount = LocalAccountSessionManager.importCustomCategoriesAndEmojis(
            context = context,
            categories = payload.customCategories,
            emojis = payload.customCategoryEmojis
        )

        // 4. Auto-Learning Settings (merge or replace custom exclude keywords while keeping local dismissed IDs)
        val currentAuto = LocalAccountSessionManager.autoLearningSettings.value
        val resolvedKeywords = if (mode == RulesImportMode.REPLACE) {
            payload.autoLearningSettings.customExcludeKeywords
        } else {
            (currentAuto.customExcludeKeywords + payload.autoLearningSettings.customExcludeKeywords)
                .distinctBy { it.lowercase() }
        }
        LocalAccountSessionManager.updateAutoLearningSettings(
            context = context,
            settings = payload.autoLearningSettings.copy(
                customExcludeKeywords = resolvedKeywords,
                dismissedRefundTransactionIds = currentAuto.dismissedRefundTransactionIds
            )
        )

        // 5. Learned & Custom Merchant Rules
        val appliedRulesCount = LocalAccountSessionManager.importLearnedMerchantRules(
            context = context,
            importedRules = payload.learnedMerchantRules,
            replaceExisting = mode == RulesImportMode.REPLACE
        )

        // 6. Bill Reminders
        val appliedRemindersCount = LocalAccountSessionManager.importBillReminders(
            context = context,
            importedReminders = payload.billReminders,
            replaceExisting = mode == RulesImportMode.REPLACE
        )

        return SettingsBackupImportSummary(
            rulesCount = appliedRulesCount,
            keywordsCount = resolvedKeywords.size,
            customCategoriesCount = mergedCategoriesCount,
            billRemindersCount = appliedRemindersCount,
            preferredCurrency = payload.preferredCurrency
        )
    }
}
