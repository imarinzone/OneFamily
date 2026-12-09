package com.example.data.model

import com.google.firebase.Timestamp
import com.google.firebase.firestore.DocumentId
import com.google.firebase.firestore.IgnoreExtraProperties
import com.google.firebase.firestore.PropertyName
import com.google.firebase.firestore.ServerTimestamp

@IgnoreExtraProperties
data class UserProfile(
    @DocumentId val id: String = "",
    val uid: String = "",
    val email: String = "",
    val displayName: String = "",
    val photoUrl: String = "",
    val activeHouseholdId: String = "",
    val personalMonthlyBudget: Double = 0.0,
    val currencySymbol: String = "₹",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@IgnoreExtraProperties
data class ExpenseTransaction(
    @DocumentId val id: String = "",
    val userId: String = "",
    val userName: String = "",
    val householdId: String = "",
    val title: String = "",
    val amount: Double = 0.0,
    val type: String = "EXPENSE", // EXPENSE | INCOME
    val category: String = "Unknown",
    val accountName: String = "Cash",
    val paymentMode: String = "UPI", // UPI | BANK | CARD | WALLET | CASH
    val tags: List<String> = emptyList(),
    val notes: String = "",
    val visibility: String = "SHARED", // SHARED | PERSONAL
    val smsSignature: String = "",
    val linkedSmsSignatures: List<String> = emptyList(),
    val rawSmsSender: String = "",
    val rawSmsBody: String = "",
    val rawSmsReceivedAtMillis: Long = 0L,
    val linkedRawSmsMessages: List<String> = emptyList(),
    val referenceNumber: String = "",
    @get:PropertyName("isExcludedFromExpense")
    val isExcludedFromExpense: Boolean = false,
    val refundedAmount: Double = 0.0,
    val linkedRefundIds: List<String> = emptyList(),
    val refundOfTransactionId: String = "",
    val transactionDateMillis: Long = System.currentTimeMillis(),
    val memberUids: List<String> = emptyList(),
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
) {
    /**
     * Effective net expense amount after subtracting any linked cashback or refund offsets.
     * Always >= 0.0; income transactions return their full amount.
     */
    fun effectiveExpenseAmount(): Double {
        if (type.equals("INCOME", ignoreCase = true) || ExpenseCategories.isIncomeCategory(category)) {
            return amount.coerceAtLeast(0.0)
        }
        return (amount - refundedAmount.coerceAtLeast(0.0)).coerceAtLeast(0.0)
    }

    val hasLinkedRefund: Boolean
        get() = refundedAmount > 0.005 || linkedRefundIds.isNotEmpty()

    val isLinkedRefundCredit: Boolean
        get() = refundOfTransactionId.isNotBlank()

    val hasLinkedDuplicate: Boolean
        get() = linkedSmsSignatures.isNotEmpty() ||
            linkedRawSmsMessages.isNotEmpty() ||
            tags.any { it.equals("linked-duplicate", ignoreCase = true) } ||
            notes.contains("[Linked Duplicate:", ignoreCase = true)

    companion object {
        private val IGNORED_SYSTEM_TAGS = setOf(
            "sms-auto",
            "sms_auto",
            "mock-data",
            "mock_data",
            "mock-sample",
            "mock_sample",
            "mock-family",
            "mock_family"
        )

        fun isIgnoredSystemTag(rawTag: String): Boolean {
            val normalized = rawTag.trim().removePrefix("#").lowercase()
            return normalized in IGNORED_SYSTEM_TAGS
        }

        fun sanitizeTags(
            tags: Iterable<String>,
            maxTags: Int = 10,
            maxTagLength: Int = 40
        ): List<String> {
            return tags
                .map { it.trim().removePrefix("#").take(maxTagLength) }
                .filter { it.isNotBlank() && !isIgnoredSystemTag(it) }
                .distinctBy { it.lowercase() }
                .take(maxTags)
        }
    }
}

@IgnoreExtraProperties
data class RawSmsMessage(
    @DocumentId val id: String = "",
    val userId: String = "",
    val userName: String = "",
    val householdId: String = "",
    val smsSignature: String = "",
    val sender: String = "",
    val body: String = "",
    val receivedAtMillis: Long = 0L,
    val linkedTransactionId: String = "",
    val smsCategory: String = "TRANSACTION", // TRANSACTION | BALANCE | OTHER
    val bankName: String = "",
    val visibility: String = "SHARED", // SHARED | PERSONAL
    val memberUids: List<String> = emptyList(),
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@IgnoreExtraProperties
data class CategoryBudget(
    @DocumentId val id: String = "",
    val userId: String = "",
    val householdId: String = "",
    val category: String = "",
    val monthlyLimit: Double = 0.0,
    val alertThresholdPercent: Long = 80L,
    val memberUids: List<String> = emptyList(),
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

enum class AccountLimitPeriod(val label: String) {
    MONTHLY("Monthly"),
    WEEKLY("Weekly"),
    QUARTERLY("Quarterly"),
    YEARLY("Yearly"),
    CUSTOM("Custom");

    companion object {
        fun fromRaw(raw: String?): AccountLimitPeriod {
            return entries.firstOrNull { it.name.equals(raw?.trim(), ignoreCase = true) } ?: MONTHLY
        }
    }
}

enum class CreditCardRuleKind(val label: String) {
    SPEND_TARGET("Spend Target"),
    SPEND_LIMIT("Spend Limit");

    companion object {
        fun fromRaw(raw: String?): CreditCardRuleKind {
            return entries.firstOrNull { it.name.equals(raw?.trim(), ignoreCase = true) } ?: SPEND_TARGET
        }
    }
}

enum class CreditCardRulePeriod(val label: String, val shortLabel: String) {
    YEARLY("Yearly", "Year"),
    QUARTERLY("Quarterly", "Quarter"),
    HALF_YEARLY("Half-Yearly", "6 Mo"),
    MONTHLY("Monthly", "Month"),
    CUSTOM("Custom", "Custom");

    companion object {
        fun fromRaw(raw: String?): CreditCardRulePeriod {
            return entries.firstOrNull { it.name.equals(raw?.trim(), ignoreCase = true) } ?: YEARLY
        }
    }
}

data class CreditCardSpendRule(
    val id: String = "",
    val accountId: String = "",
    val accountName: String = "",
    val label: String = "",
    val kind: CreditCardRuleKind = CreditCardRuleKind.SPEND_TARGET,
    val amount: Double = 0.0,
    val period: CreditCardRulePeriod = CreditCardRulePeriod.YEARLY,
    val startYear: Int = java.util.Calendar.getInstance().get(java.util.Calendar.YEAR),
    val startMonth: Int = 1,       // 0 = Auto current month (for MONTHLY), 1..12 = Jan..Dec
    val startDay: Int = 1,         // 1..31
    val quarter: Int = 0,          // 0 = Auto current quarter/half, 1..4 for QUARTERLY, 1..2 for HALF_YEARLY
    val durationMonths: Int = 12,  // Used for CUSTOM period when no explicit start/end millis set
    val customStartMillis: Long = 0L,
    val customEndMillis: Long = 0L,
    val recurringYearly: Boolean = true,
    val isEnabled: Boolean = true
)

data class CreditCardRuleProgress(
    val rule: CreditCardSpendRule,
    val spent: Double,
    val periodLabel: String,
    val dateRangeLabel: String,
    val windowStartMillis: Long,
    val windowEndMillis: Long
) {
    val progressFraction: Float
        get() = if (rule.amount > 0.0) (spent / rule.amount).toFloat().coerceAtLeast(0f) else 0f

    val percentage: Int
        get() = if (rule.amount > 0.0) ((spent / rule.amount) * 100.0).toInt() else 0

    val remaining: Double
        get() = (rule.amount - spent).coerceAtLeast(0.0)

    val overAmount: Double
        get() = (spent - rule.amount).coerceAtLeast(0.0)

    val isTargetReached: Boolean
        get() = rule.kind == CreditCardRuleKind.SPEND_TARGET && rule.amount > 0.0 && spent >= rule.amount

    val isLimitExceeded: Boolean
        get() = rule.kind == CreditCardRuleKind.SPEND_LIMIT && rule.amount > 0.0 && spent >= rule.amount

    val isLimitWarning: Boolean
        get() = rule.kind == CreditCardRuleKind.SPEND_LIMIT && rule.amount > 0.0 && percentage >= 80 && !isLimitExceeded
}

data class AccountBalanceSmsRecord(
    val receivedAtMillis: Long = 0L,
    val signature: String = "",
    val sender: String = "",
    val body: String = "",
    val isBalanceOnlyAlert: Boolean = false
)

@IgnoreExtraProperties
data class FinancialAccount(
    @DocumentId val id: String = "",
    val userId: String = "",
    val name: String = "",
    val bankName: String = "",
    val accountType: String = "BANK", // BANK | DEBIT_CARD | CREDIT_CARD | WALLET | CASH (UPI normalized to BANK)
    val lastFourDigits: String = "",
    val balance: Double = 0.0,
    val creditLimit: Double = 0.0,
    val linkedBankAccountId: String = "",
    val linkedBankAccountName: String = "",
    val monthlySpendLimit: Double = 0.0,
    val billingCycleDay: Int = 1,
    val spendLimitPeriod: String = "MONTHLY",
    val spendLimitStartMillis: Long = 0L,
    val spendLimitEndMillis: Long = 0L,
    val alertThresholdPercent: Long = 80L,
    @get:PropertyName("isHidden")
    val isHidden: Boolean = false,
    val isSharedVisible: Boolean = true,
    val lastBalanceSmsSender: String = "",
    val lastBalanceSmsBody: String = "",
    val lastBalanceSmsReceivedAtMillis: Long = 0L,
    val recentBalanceSmsEntries: List<String> = emptyList(),
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
) {
    fun parsedRecentBalanceSms(): List<AccountBalanceSmsRecord> {
        val parsed = recentBalanceSmsEntries
            .mapNotNull { parseBalanceSmsEntry(it) }
            .sortedByDescending { it.receivedAtMillis }
            .take(MAX_RECENT_BALANCE_SMS)
        if (parsed.isNotEmpty()) return parsed
        val cleanBody = lastBalanceSmsBody.trim()
        if (cleanBody.isBlank()) return emptyList()
        return listOf(
            AccountBalanceSmsRecord(
                receivedAtMillis = lastBalanceSmsReceivedAtMillis.coerceAtLeast(0L),
                signature = "",
                sender = lastBalanceSmsSender.ifBlank { "Bank SMS" },
                body = cleanBody,
                isBalanceOnlyAlert = false
            )
        )
    }

    companion object {
        const val MAX_RECENT_BALANCE_SMS = 3
        private const val ENTRY_DELIM = "\u001F"

        fun normalizeAccountType(raw: String): String {
            val upper = raw.trim().uppercase()
            return when (upper) {
                "BANK", "UPI" -> "BANK"
                "DEBIT_CARD", "CREDIT_CARD", "WALLET", "CASH" -> upper
                else -> "BANK"
            }
        }

        fun formatBalanceSmsEntry(record: AccountBalanceSmsRecord): String {
            val cleanBody = record.body.trim().replace(ENTRY_DELIM, " ").take(2000)
            if (cleanBody.isBlank()) return ""
            val cleanSender = record.sender.trim().ifBlank { "Bank SMS" }.replace(ENTRY_DELIM, " ").take(100)
            val cleanSig = record.signature.trim().replace(ENTRY_DELIM, "_").take(160)
            val ts = record.receivedAtMillis.coerceAtLeast(0L)
            val alertFlag = if (record.isBalanceOnlyAlert) "B" else "T"
            return listOf(ts.toString(), alertFlag, cleanSig, cleanSender, cleanBody)
                .joinToString(ENTRY_DELIM)
                .take(2300)
        }

        fun parseBalanceSmsEntry(raw: String): AccountBalanceSmsRecord? {
            val trimmed = raw.trim()
            if (trimmed.isBlank()) return null
            val parts = trimmed.split(ENTRY_DELIM, limit = 5)
            return if (parts.size == 5) {
                val ts = parts[0].toLongOrNull()?.coerceAtLeast(0L) ?: 0L
                val isBalanceOnly = parts[1].equals("B", ignoreCase = true)
                val sig = parts[2].trim()
                val sender = parts[3].trim().ifBlank { "Bank SMS" }
                val body = parts[4].trim()
                if (body.isBlank()) null else AccountBalanceSmsRecord(
                    receivedAtMillis = ts,
                    signature = sig,
                    sender = sender,
                    body = body,
                    isBalanceOnlyAlert = isBalanceOnly
                )
            } else {
                // Fallback for plain text or "sender\nbody" format
                val lines = trimmed.split("\n", limit = 2)
                if (lines.size == 2 && lines[0].length <= 100 && lines[1].isNotBlank()) {
                    AccountBalanceSmsRecord(
                        receivedAtMillis = 0L,
                        signature = "",
                        sender = lines[0].trim(),
                        body = lines[1].trim(),
                        isBalanceOnlyAlert = false
                    )
                } else {
                    AccountBalanceSmsRecord(
                        receivedAtMillis = 0L,
                        signature = "",
                        sender = "Bank SMS",
                        body = trimmed,
                        isBalanceOnlyAlert = false
                    )
                }
            }
        }

        /**
         * Merges existing and incoming balance SMS records for an account, deduplicates,
         * sorts newest-first, retains ONLY the latest [MAX_RECENT_BALANCE_SMS] (3),
         * and returns Pair(keptLatest3, droppedOlderRecords).
         */
        fun mergeAndPruneBalanceSms(
            existingEntries: List<String>,
            incomingRecords: List<AccountBalanceSmsRecord>
        ): Pair<List<AccountBalanceSmsRecord>, List<AccountBalanceSmsRecord>> {
            val existingParsed = existingEntries.mapNotNull { parseBalanceSmsEntry(it) }
            val combined = (existingParsed + incomingRecords)
                .filter { it.body.isNotBlank() }
                .sortedByDescending { it.receivedAtMillis }

            val deduped = mutableListOf<AccountBalanceSmsRecord>()
            for (item in combined) {
                val normBody = item.body.trim().replace(Regex("\\s+"), " ").lowercase()
                val alreadyPresent = deduped.any { prev ->
                    (item.signature.isNotBlank() && prev.signature.isNotBlank() &&
                        prev.signature.removePrefix("sms_").equals(item.signature.removePrefix("sms_"), ignoreCase = true)) ||
                        (prev.body.trim().replace(Regex("\\s+"), " ").lowercase() == normBody &&
                            kotlin.math.abs(prev.receivedAtMillis - item.receivedAtMillis) <= 120_000L)
                }
                if (!alreadyPresent) {
                    deduped.add(item)
                }
            }
            val kept = deduped.take(MAX_RECENT_BALANCE_SMS)
            val dropped = deduped.drop(MAX_RECENT_BALANCE_SMS)
            return kept to dropped
        }
    }
}

enum class AccountSectionType(val title: String) {
    WALLET("Wallets & Cash"),
    BANK("Bank Accounts"),
    DEBIT_CARD("Debit Cards (Linked to Bank)"),
    CREDIT_CARD("Credit Cards");

    companion object {
        fun fromAccount(account: FinancialAccount): AccountSectionType {
            val normalizedType = account.accountType.trim().uppercase()
            return when {
                normalizedType == "DEBIT_CARD" -> DEBIT_CARD
                normalizedType == "CREDIT_CARD" -> CREDIT_CARD
                normalizedType == "WALLET" || normalizedType == "CASH" -> WALLET
                normalizedType == "BANK" || normalizedType == "UPI" -> BANK
                account.creditLimit > 0.0 -> CREDIT_CARD
                account.linkedBankAccountId.isNotBlank() || account.linkedBankAccountName.isNotBlank() -> DEBIT_CARD
                else -> BANK
            }
        }
    }
}

@IgnoreExtraProperties
data class Household(
    @DocumentId val id: String = "",
    val name: String = "",
    val ownerUid: String = "",
    val joinCode: String = "",
    val memberUids: List<String> = emptyList(),
    val memberNames: Map<String, String> = emptyMap(),
    val memberEmails: Map<String, String> = emptyMap(),
    val invitedEmails: List<String> = emptyList(),
    val monthlyBudgetLimit: Double = 0.0,
    val currencySymbol: String = "₹",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@IgnoreExtraProperties
data class HouseholdCodeIndex(
    @DocumentId val id: String = "",
    val joinCode: String = "",
    val householdId: String = "",
    val householdName: String = "",
    val ownerUid: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

enum class BudgetScope(val label: String) {
    HOUSEHOLD_SHARED("Household"),
    PERSONAL_ONLY("Personal")
}

enum class FamilyCurrencyOption(
    val symbol: String,
    val code: String,
    val displayName: String
) {
    INR("₹", "INR", "Indian Rupee (₹)"),
    USD("$", "USD", "US Dollar ($)"),
    EUR("€", "EUR", "Euro (€)"),
    GBP("£", "GBP", "British Pound (£)"),
    AED("AED", "AED", "UAE Dirham (AED)"),
    SGD("S$", "SGD", "Singapore Dollar (S$)"),
    JPY("¥", "JPY", "Japanese Yen (¥)"),
    CAD("C$", "CAD", "Canadian Dollar (C$)"),
    AUD("A$", "AUD", "Australian Dollar (A$)")
}

enum class WallpaperPatternStyle(val label: String) {
    WHATSAPP_DOODLES("Finance Doodles"),
    FINANCE_ICONS_AND_EMOJIS("Icons & Emojis"),
    MINIMAL_GEOMETRIC("Minimal Ledger")
}

enum class WallpaperColorAccent(val label: String) {
    THEME_ADAPTIVE("Theme Adaptive"),
    EMERALD_MINT("Emerald Mint"),
    ROYAL_GOLD("Royal Gold"),
    OCEAN_SLATE("Ocean Cyan"),
    WARM_CORAL("Warm Coral")
}

enum class WallpaperDensity(val label: String, val stepMultiplier: Float) {
    COMPACT("Dense", 0.78f),
    BALANCED("Balanced", 1.0f),
    AIRY("Spacious", 1.32f)
}

data class WallpaperSettings(
    val enabled: Boolean = true,
    val style: WallpaperPatternStyle = WallpaperPatternStyle.WHATSAPP_DOODLES,
    val colorAccent: WallpaperColorAccent = WallpaperColorAccent.THEME_ADAPTIVE,
    val density: WallpaperDensity = WallpaperDensity.BALANCED,
    val opacityPercent: Int = 11
)

enum class NotificationSubCategory(
    val shortName: String,
    val description: String
) {
    EXPENSES("Expenses", "Bank & UPI debit SMS alerts"),
    INCOME("Income", "Salary, cashback & credit SMS alerts"),
    FAMILY_SYNC("Family Sync", "Shared expenses added by family"),
    BUDGET_LIMITS("Budget Alerts", "Category & monthly budget warnings"),
    CREDIT_CARD_LIMIT("Card Limits", "Credit card spend limit threshold warnings"),
    DAILY_SUMMARY("Daily Summary", "Daily total spend recap at your scheduled time"),
    WEEKLY_SUMMARY("Weekly Summary", "End-of-week spend report on your chosen day"),
    MONTHLY_SUMMARY("Monthly Summary", "End-of-month spend report on the last day of the month");

    fun isSpendSummaryCategory(): Boolean =
        this == DAILY_SUMMARY || this == WEEKLY_SUMMARY || this == MONTHLY_SUMMARY
}

data class FcmPushSettings(
    val expenseAlertsEnabled: Boolean = true,
    val incomeAlertsEnabled: Boolean = true,
    val familyTransactionAlertsEnabled: Boolean = true,
    val budgetThresholdAlertsEnabled: Boolean = true,
    val creditCardLimitAlertsEnabled: Boolean = true,
    val creditCardAlertThresholdPercent: Int = 80,
    val dailySummaryEnabled: Boolean = true,
    val weeklySummaryEnabled: Boolean = true,
    val monthlySummaryEnabled: Boolean = true,
    val dailySummaryHour: Int = 20,
    val dailySummaryMinute: Int = 0,
    val weeklySummaryHour: Int = 10,
    val weeklySummaryMinute: Int = 0,
    val weeklySummaryDayOfWeek: Int = java.util.Calendar.SUNDAY,
    val monthlySummaryHour: Int = 9,
    val monthlySummaryMinute: Int = 0,
    val summaryNotificationHour: Int = dailySummaryHour,
    val summaryNotificationMinute: Int = dailySummaryMinute,
    val subscribedTopic: String = "household_shared"
) {
    fun isSubCategoryEnabled(subCategory: NotificationSubCategory): Boolean = when (subCategory) {
        NotificationSubCategory.EXPENSES -> expenseAlertsEnabled
        NotificationSubCategory.INCOME -> incomeAlertsEnabled
        NotificationSubCategory.FAMILY_SYNC -> familyTransactionAlertsEnabled
        NotificationSubCategory.BUDGET_LIMITS -> budgetThresholdAlertsEnabled
        NotificationSubCategory.CREDIT_CARD_LIMIT -> creditCardLimitAlertsEnabled
        NotificationSubCategory.DAILY_SUMMARY -> dailySummaryEnabled
        NotificationSubCategory.WEEKLY_SUMMARY -> weeklySummaryEnabled
        NotificationSubCategory.MONTHLY_SUMMARY -> monthlySummaryEnabled
    }

    fun withSubCategoryEnabled(
        subCategory: NotificationSubCategory,
        enabled: Boolean
    ): FcmPushSettings = when (subCategory) {
        NotificationSubCategory.EXPENSES -> copy(expenseAlertsEnabled = enabled)
        NotificationSubCategory.INCOME -> copy(incomeAlertsEnabled = enabled)
        NotificationSubCategory.FAMILY_SYNC -> copy(familyTransactionAlertsEnabled = enabled)
        NotificationSubCategory.BUDGET_LIMITS -> copy(budgetThresholdAlertsEnabled = enabled)
        NotificationSubCategory.CREDIT_CARD_LIMIT -> copy(creditCardLimitAlertsEnabled = enabled)
        NotificationSubCategory.DAILY_SUMMARY -> copy(dailySummaryEnabled = enabled)
        NotificationSubCategory.WEEKLY_SUMMARY -> copy(weeklySummaryEnabled = enabled)
        NotificationSubCategory.MONTHLY_SUMMARY -> copy(monthlySummaryEnabled = enabled)
    }

    fun getSummaryTime(subCategory: NotificationSubCategory): Pair<Int, Int> = when (subCategory) {
        NotificationSubCategory.DAILY_SUMMARY -> dailySummaryHour.coerceIn(0, 23) to dailySummaryMinute.coerceIn(0, 59)
        NotificationSubCategory.WEEKLY_SUMMARY -> weeklySummaryHour.coerceIn(0, 23) to weeklySummaryMinute.coerceIn(0, 59)
        NotificationSubCategory.MONTHLY_SUMMARY -> monthlySummaryHour.coerceIn(0, 23) to monthlySummaryMinute.coerceIn(0, 59)
        else -> summaryNotificationHour.coerceIn(0, 23) to summaryNotificationMinute.coerceIn(0, 59)
    }

    fun withSummaryTime(
        subCategory: NotificationSubCategory,
        hour: Int,
        minute: Int
    ): FcmPushSettings {
        val h = hour.coerceIn(0, 23)
        val m = minute.coerceIn(0, 59)
        return when (subCategory) {
            NotificationSubCategory.DAILY_SUMMARY -> copy(
                dailySummaryHour = h,
                dailySummaryMinute = m,
                summaryNotificationHour = h,
                summaryNotificationMinute = m
            )
            NotificationSubCategory.WEEKLY_SUMMARY -> copy(
                weeklySummaryHour = h,
                weeklySummaryMinute = m
            )
            NotificationSubCategory.MONTHLY_SUMMARY -> copy(
                monthlySummaryHour = h,
                monthlySummaryMinute = m
            )
            else -> copy(
                summaryNotificationHour = h,
                summaryNotificationMinute = m
            )
        }
    }

    fun withWeeklySummaryDayOfWeek(dayOfWeek: Int): FcmPushSettings {
        val validDay = dayOfWeek.coerceIn(java.util.Calendar.SUNDAY, java.util.Calendar.SATURDAY)
        return copy(weeklySummaryDayOfWeek = validDay)
    }

    fun formatWeeklySummaryDayOfWeek(): String =
        formatDayOfWeekFull(weeklySummaryDayOfWeek)

    fun formatWeeklySummaryDayShort(): String =
        formatDayOfWeekShort(weeklySummaryDayOfWeek)

    fun formatSummaryTime(subCategory: NotificationSubCategory): String {
        val (h, m) = getSummaryTime(subCategory)
        return formatClock12Hour(h, m)
    }

    fun formatSummaryTime(): String = formatClock12Hour(
        dailySummaryHour.coerceIn(0, 23),
        dailySummaryMinute.coerceIn(0, 59)
    )

    companion object {
        val WEEKLY_DAY_OPTIONS: List<Triple<Int, String, String>> = listOf(
            Triple(java.util.Calendar.MONDAY, "Mon", "Monday"),
            Triple(java.util.Calendar.TUESDAY, "Tue", "Tuesday"),
            Triple(java.util.Calendar.WEDNESDAY, "Wed", "Wednesday"),
            Triple(java.util.Calendar.THURSDAY, "Thu", "Thursday"),
            Triple(java.util.Calendar.FRIDAY, "Fri", "Friday"),
            Triple(java.util.Calendar.SATURDAY, "Sat", "Saturday"),
            Triple(java.util.Calendar.SUNDAY, "Sun", "Sunday")
        )

        fun formatDayOfWeekFull(dayOfWeek: Int): String = when (dayOfWeek) {
            java.util.Calendar.MONDAY -> "Monday"
            java.util.Calendar.TUESDAY -> "Tuesday"
            java.util.Calendar.WEDNESDAY -> "Wednesday"
            java.util.Calendar.THURSDAY -> "Thursday"
            java.util.Calendar.FRIDAY -> "Friday"
            java.util.Calendar.SATURDAY -> "Saturday"
            else -> "Sunday"
        }

        fun formatDayOfWeekShort(dayOfWeek: Int): String = when (dayOfWeek) {
            java.util.Calendar.MONDAY -> "Mon"
            java.util.Calendar.TUESDAY -> "Tue"
            java.util.Calendar.WEDNESDAY -> "Wed"
            java.util.Calendar.THURSDAY -> "Thu"
            java.util.Calendar.FRIDAY -> "Fri"
            java.util.Calendar.SATURDAY -> "Sat"
            else -> "Sun"
        }

        fun formatClock12Hour(hour: Int, minute: Int): String {
            val h = hour.coerceIn(0, 23)
            val m = minute.coerceIn(0, 59)
            val amPm = if (h >= 12) "PM" else "AM"
            val hour12 = when {
                h == 0 -> 12
                h > 12 -> h - 12
                else -> h
            }
            return String.format(java.util.Locale.US, "%02d:%02d %s", hour12, m, amPm)
        }
    }
}

data class CrashlyticsSettings(
    val crashReportingEnabled: Boolean = true
)

data class ExpertFeatureFlagsSettings(
    val expertModeEnabled: Boolean = false,
    val crashAnalyticsFeatureEnabled: Boolean = true,
    val fcmPushDiagnosticsEnabled: Boolean = true
)

data class StabilityDiagnosticEntry(
    val id: String,
    val timestampMillis: Long,
    val subsystem: String, // "SMS_AUTO_SYNC" | "RESPONSIVE_TYPOGRAPHY" | "RUNTIME_GUARD" | "DUPLICATE_LINKER"
    val severity: String,  // "INFO" | "WARN" | "NON_FATAL" | "CRASH_PREVENTED"
    val message: String,
    val deviceModel: String
)

data class BillReminder(
    val id: String = "",
    val title: String = "",
    val merchantName: String = "",
    val amount: Double = 0.0,
    val dueDayOfMonth: Int = 1,
    val category: String = "Bills & Utilities",
    val accountName: String = "",
    val isPaidCurrentCycle: Boolean = false,
    val paidCycleKey: String = "",
    val linkedTransactionId: String = "",
    val linkedTransactionTitle: String = "",
    val linkedTransactionAmount: Double = 0.0,
    val linkedTransactionDateMillis: Long = 0L,
    val paidAtMillis: Long = 0L
) {
    fun isPaidForCycle(cycleKey: String): Boolean {
        return when {
            paidCycleKey.isNotBlank() -> paidCycleKey.equals(cycleKey, ignoreCase = true)
            else -> isPaidCurrentCycle
        }
    }
}

object ExpenseCategories {
    val INCOME_CATEGORIES = listOf(
        "Salary & Income",
        "Cashback",
        "Refund"
    )

    val EXPENSE_ONLY = listOf(
        "Groceries",
        "Food & Dining",
        "Rent & Housing",
        "Bills & Utilities",
        "Fuel & Travel",
        "Shopping",
        "Health & Fitness",
        "Entertainment",
        "Investments",
        "Self Transfer",
        "Unknown"
    )

    val ALL = listOf(
        "Groceries",
        "Food & Dining",
        "Rent & Housing",
        "Bills & Utilities",
        "Fuel & Travel",
        "Shopping",
        "Health & Fitness",
        "Entertainment",
        "Investments",
        "Self Transfer",
        "Salary & Income",
        "Cashback",
        "Refund",
        "Unknown"
    )

    fun isIncomeCategory(category: String): Boolean {
        val norm = normalizeCategory(category)
        return INCOME_CATEGORIES.any { it.equals(norm, ignoreCase = true) }
    }

    fun isSelfTransferCategory(category: String): Boolean {
        val norm = normalizeCategory(category)
        return norm.equals("Self Transfer", ignoreCase = true)
    }

    /**
     * Normalizes category names so legacy "General", blank strings, and duplicate default aliases
     * ("Salary", "Income", "Utilities", "Transportation", "Health & Medical") resolve to their single
     * canonical category in [ALL], while preserving genuine custom user categories.
     */
    fun normalizeCategory(raw: String): String {
        val cleaned = raw.trim().take(60)
        if (cleaned.isBlank()) return "Unknown"
        return when (cleaned.lowercase()) {
            "general", "unknown", "uncategorized", "other", "misc", "miscellaneous" -> "Unknown"
            "salary", "salary & income", "payroll", "income", "other income", "interest", "dividend" -> "Salary & Income"
            "cashback", "cash back", "reward", "rewards" -> "Cashback"
            "refund", "refunded", "return", "return credit", "reversal", "chargeback" -> "Refund"
            "self transfer", "self-transfer", "self trf", "own account", "own account transfer", "internal transfer" -> "Self Transfer"
            "utilities", "bills", "bills & utilities" -> "Bills & Utilities"
            "transportation", "transport", "fuel", "travel", "fuel & travel" -> "Fuel & Travel"
            "health & medical", "medical", "health", "fitness", "health & fitness" -> "Health & Fitness"
            "food", "dining", "food & dining" -> "Food & Dining"
            "rent", "housing", "rent & housing" -> "Rent & Housing"
            "groceries", "grocery" -> "Groceries"
            "shopping" -> "Shopping"
            "entertainment" -> "Entertainment"
            "investment", "investments" -> "Investments"
            else -> ALL.firstOrNull { it.equals(cleaned, ignoreCase = true) } ?: cleaned
        }
    }
}
