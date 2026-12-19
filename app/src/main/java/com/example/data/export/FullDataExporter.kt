package com.example.data.export

import android.content.Context
import android.os.Build
import com.example.data.local.LocalAccountDataStore
import com.example.data.local.LocalAccountSessionManager
import com.example.data.model.CategoryBudget
import com.example.data.model.CreditCardSpendRule
import com.example.data.model.ExpenseTransaction
import com.example.data.model.FinancialAccount
import com.example.data.model.Household
import com.example.data.model.UserProfile
import com.example.ui.viewmodel.OneFamilyDashboardUiState
import com.example.ui.viewmodel.SmsSyncPeriodOption
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import org.json.JSONArray
import org.json.JSONObject

data class FullDataExportSummary(
    val jsonContent: String,
    val rawSmsCsvContent: String,
    val transactionsCount: Int,
    val rawSmsCount: Int,
    val accountsCount: Int,
    val budgetsCount: Int,
    val creditCardRulesCount: Int,
    val billRemindersCount: Int,
    val learnedRulesCount: Int,
    val linkedDuplicateSnapshotsCount: Int,
    val stabilityDiagnosticsCount: Int
)

/**
 * Exports every piece of persisted app data — including all transactions (and their raw/linked SMS),
 * standalone cached SMS records, accounts + balance SMS alerts, category budgets, households, user profiles,
 * credit card spend rules, bill reminders, learned merchant rules, custom categories, virtual account states,
 * diagnostics, and all settings/preferences — into a complete JSON archive and/or raw SMS CSV.
 * Local authentication passwords are never exported.
 */
object FullDataExporter {

    const val FULL_EXPORT_FORMAT_ID = "onefamily_full_stored_data_export"
    const val CURRENT_SCHEMA_VERSION = 1

    fun suggestFullJsonFileName(nowMillis: Long = System.currentTimeMillis()): String {
        val stamp = SimpleDateFormat("yyyy-MM-dd", Locale.US).format(Date(nowMillis))
        return "onefamily_all_stored_data_$stamp.json"
    }

    fun captureAndEncodeAllStoredData(
        context: Context,
        uiState: OneFamilyDashboardUiState,
        smsSyncPeriodOption: SmsSyncPeriodOption,
        smsSyncCustomRange: Pair<Long, Long>?
    ): FullDataExportSummary {
        val appCtx = context.applicationContext
        LocalAccountSessionManager.ensureInitialized(appCtx)
        LocalAccountDataStore.ensureInitialized(appCtx)

        val settingsPayload = SettingsAndRulesBackupManager.captureCurrentBackup(
            context = appCtx,
            preferredCurrency = uiState.activeCurrencySymbol,
            smsSyncPeriodOption = smsSyncPeriodOption,
            smsSyncCustomRange = smsSyncCustomRange
        )
        val settingsJson = JSONObject(SettingsAndRulesBackupManager.encodeToJson(settingsPayload))

        val allTransactions = mergeDistinctTransactions(
            uiState.sharedExpenses,
            uiState.personalExpenses,
            uiState.allScopedExpenses,
            LocalAccountDataStore.getAllExpensesOnce()
        )
        val allAccounts = mergeDistinctAccounts(
            uiState.accounts,
            LocalAccountDataStore.getAllCachedAccounts()
        )
        val allBudgets = mergeDistinctBudgets(
            uiState.categoryProgressList.mapNotNull { it.budgetDoc },
            LocalAccountDataStore.getAllBudgetsOnce()
        )
        val allHouseholds = buildList {
            uiState.household?.let { add(it) }
            uiState.joinedHousehold?.let { add(it) }
            addAll(LocalAccountDataStore.getAllHouseholdsOnce())
        }.filter { it.id.isNotBlank() }.distinctBy { it.id }

        val allProfiles = buildList {
            uiState.userProfile?.let { add(it) }
            addAll(LocalAccountDataStore.getAllProfilesOnce())
        }.filter { it.uid.isNotBlank() }.distinctBy { it.uid }

        val cachedSmsMap = LocalAccountDataStore.getAllCachedSmsRecords()
        val linkedDuplicateSnapshots = LocalAccountDataStore.getAllLinkedDuplicateSnapshotsOnce()
        val allRawSmsRows = CsvTransactionExporter.collectAllStoredRawSmsRows(
            transactions = allTransactions,
            cachedSmsMap = cachedSmsMap,
            accounts = allAccounts,
            linkedDuplicateSnapshots = linkedDuplicateSnapshots
        )
        val rawSmsCsvContent = CsvTransactionExporter.buildRawSmsCsv(allRawSmsRows)

        val creditCardRules = LocalAccountSessionManager.creditCardSpendRules.value
        val activeUser = LocalAccountSessionManager.activeUser.value
        val autoLearningRaw = LocalAccountSessionManager.autoLearningSettings.value
        val diagnostics = LocalAccountSessionManager.stabilityDiagnostics.value

        val root = JSONObject().apply {
            put("format", FULL_EXPORT_FORMAT_ID)
            put("schemaVersion", CURRENT_SCHEMA_VERSION)
            put("exportedAtMillis", System.currentTimeMillis())
            put(
                "deviceLabel",
                listOf(Build.MANUFACTURER, Build.MODEL)
                    .map { it.orEmpty().trim() }
                    .filter { it.isNotBlank() }
                    .joinToString(" ")
                    .ifBlank { "Android Device" }
            )

            put(
                "activeSessionSummary",
                JSONObject().apply {
                    put("uid", activeUser?.uid.orEmpty())
                    put("username", activeUser?.username.orEmpty())
                    put("displayName", activeUser?.displayName.orEmpty())
                    put("email", activeUser?.email.orEmpty())
                }
            )

            put(
                "profiles",
                JSONArray().apply {
                    allProfiles.forEach { put(profileToJson(it)) }
                }
            )

            put(
                "households",
                JSONArray().apply {
                    allHouseholds.forEach { put(householdToJson(it)) }
                }
            )

            put(
                "transactions",
                JSONArray().apply {
                    allTransactions.forEach { tx ->
                        put(transactionToJson(tx))
                    }
                }
            )

            put(
                "rawSmsMessages",
                JSONArray().apply {
                    allRawSmsRows.forEach { row ->
                        put(
                            JSONObject().apply {
                                put("signature", row.signature)
                                put("sender", row.sender)
                                put("body", row.body)
                                put("receivedAtMillis", row.receivedAtMillis)
                                put("source", row.source)
                                put("linkedTransactionId", row.linkedTransactionId)
                                put("linkedAccountName", row.linkedAccountName)
                            }
                        )
                    }
                }
            )

            put(
                "smsRawCacheMap",
                JSONArray().apply {
                    cachedSmsMap.values
                        .sortedByDescending { it.timestamp }
                        .forEach { rec ->
                            put(
                                JSONObject().apply {
                                    put("signature", rec.signature)
                                    put("sender", rec.sender)
                                    put("body", rec.body)
                                    put("timestamp", rec.timestamp)
                                }
                            )
                        }
                }
            )

            put(
                "linkedDuplicateSnapshots",
                JSONObject().apply {
                    linkedDuplicateSnapshots.forEach { (primaryId, snapshots) ->
                        put(
                            primaryId,
                            JSONArray().apply {
                                snapshots.forEach { put(transactionToJson(it)) }
                            }
                        )
                    }
                }
            )

            put(
                "accounts",
                JSONArray().apply {
                    allAccounts.forEach { put(accountToJson(it)) }
                }
            )

            put(
                "virtualAccountVisibility",
                JSONObject().apply {
                    put("hiddenVirtualAccountIds", JSONArray(LocalAccountSessionManager.hiddenVirtualAccountIds.value.sorted()))
                    put("untrackedVirtualAccountIds", JSONArray(LocalAccountSessionManager.untrackedVirtualAccountIds.value.sorted()))
                }
            )

            put(
                "categoryBudgets",
                JSONArray().apply {
                    allBudgets.forEach { put(budgetToJson(it)) }
                }
            )

            put(
                "creditCardSpendRules",
                JSONArray().apply {
                    creditCardRules.forEach { put(creditCardRuleToJson(it)) }
                }
            )

            put("dismissedRefundTransactionIds", JSONArray(autoLearningRaw.dismissedRefundTransactionIds.sorted()))
            put("pendingCloudSyncKeys", JSONArray(LocalAccountDataStore.getPendingCloudSyncKeysOnce()))
            put("deletedAccountResetKeys", JSONArray(LocalAccountSessionManager.getDeletedAccountResetKeysOnce(appCtx)))
            put(
                "initialSmsSyncDoneByUser",
                JSONObject().apply {
                    LocalAccountSessionManager.getInitialSmsSyncDoneMapOnce(appCtx).forEach { (uid, done) ->
                        put(uid, done)
                    }
                }
            )

            put(
                "appUpdates",
                JSONObject().apply {
                    put("githubReleaseRepo", LocalAccountSessionManager.githubReleaseRepo.value)
                    put("autoCheckUpdatesEnabled", LocalAccountSessionManager.autoCheckUpdatesEnabled.value)
                    put("dismissedUpdateVersionTag", LocalAccountSessionManager.dismissedUpdateVersionTag.value)
                    put("lastUpdateCheckMillis", LocalAccountSessionManager.lastUpdateCheckMillis.value)
                }
            )

            put(
                "stabilityDiagnostics",
                JSONArray().apply {
                    diagnostics.forEach { entry ->
                        put(
                            JSONObject().apply {
                                put("id", entry.id)
                                put("timestampMillis", entry.timestampMillis)
                                put("subsystem", entry.subsystem)
                                put("severity", entry.severity)
                                put("message", entry.message)
                                put("deviceModel", entry.deviceModel)
                            }
                        )
                    }
                }
            )

            put("settingsAndRules", settingsJson)
        }

        return FullDataExportSummary(
            jsonContent = root.toString(2),
            rawSmsCsvContent = rawSmsCsvContent,
            transactionsCount = allTransactions.size,
            rawSmsCount = allRawSmsRows.size,
            accountsCount = allAccounts.size,
            budgetsCount = allBudgets.size,
            creditCardRulesCount = creditCardRules.size,
            billRemindersCount = settingsPayload.billReminders.size,
            learnedRulesCount = settingsPayload.learnedMerchantRules.size,
            linkedDuplicateSnapshotsCount = linkedDuplicateSnapshots.values.sumOf { it.size },
            stabilityDiagnosticsCount = diagnostics.size
        )
    }

    private fun mergeDistinctTransactions(vararg lists: List<ExpenseTransaction>): List<ExpenseTransaction> {
        val byId = linkedMapOf<String, ExpenseTransaction>()
        lists.forEach { list ->
            list.forEach { tx ->
                val key = tx.id.ifBlank { "${tx.userId}|${tx.transactionDateMillis}|${tx.amount}|${tx.title}" }
                val prev = byId[key]
                if (prev == null || (tx.rawSmsBody.isNotBlank() && prev.rawSmsBody.isBlank())) {
                    byId[key] = tx
                }
            }
        }
        return byId.values.sortedByDescending { it.transactionDateMillis }
    }

    private fun mergeDistinctAccounts(vararg lists: List<FinancialAccount>): List<FinancialAccount> {
        val byId = linkedMapOf<String, FinancialAccount>()
        lists.forEach { list ->
            list.forEach { acc ->
                val key = acc.id.ifBlank { "${acc.userId}|${acc.name}|${acc.lastFourDigits}" }
                byId.putIfAbsent(key, acc)
            }
        }
        return byId.values.toList()
    }

    private fun mergeDistinctBudgets(vararg lists: List<CategoryBudget>): List<CategoryBudget> {
        val byId = linkedMapOf<String, CategoryBudget>()
        lists.forEach { list ->
            list.forEach { b ->
                val key = b.id.ifBlank { "${b.userId}|${b.householdId}|${b.category}" }
                byId.putIfAbsent(key, b)
            }
        }
        return byId.values.toList()
    }

    private fun profileToJson(p: UserProfile): JSONObject = JSONObject().apply {
        put("id", p.id)
        put("uid", p.uid)
        put("email", p.email)
        put("displayName", p.displayName)
        put("photoUrl", p.photoUrl)
        put("activeHouseholdId", p.activeHouseholdId)
        put("personalMonthlyBudget", p.personalMonthlyBudget)
        put("currencySymbol", p.currencySymbol)
    }

    private fun householdToJson(h: Household): JSONObject = JSONObject().apply {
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

    private fun transactionToJson(tx: ExpenseTransaction): JSONObject {
        val resolvedSms = LocalAccountDataStore.getSmsMessageForTransaction(tx)
        val resolvedLinkedSms = LocalAccountDataStore.getLinkedSmsMessagesForTransaction(tx)
        return JSONObject().apply {
            put("id", tx.id)
            put("userId", tx.userId)
            put("userName", tx.userName)
            put("householdId", tx.householdId)
            put("title", tx.title)
            put("amount", tx.amount)
            put("effectiveExpenseAmount", tx.effectiveExpenseAmount())
            put("type", tx.type)
            put("category", tx.category)
            put("accountName", tx.accountName)
            put("paymentMode", tx.paymentMode)
            put("tags", JSONArray(tx.tags))
            put("notes", tx.notes)
            put("visibility", tx.visibility)
            put("smsSignature", tx.smsSignature.ifBlank { resolvedSms?.signature.orEmpty() })
            put("linkedSmsSignatures", JSONArray(tx.linkedSmsSignatures))
            put("rawSmsSender", tx.rawSmsSender.ifBlank { resolvedSms?.sender.orEmpty() })
            put("rawSmsBody", tx.rawSmsBody.ifBlank { resolvedSms?.body.orEmpty() })
            put(
                "rawSmsReceivedAtMillis",
                tx.rawSmsReceivedAtMillis.takeIf { it > 0L } ?: resolvedSms?.timestamp ?: 0L
            )
            put(
                "linkedRawSmsMessages",
                JSONArray(
                    (tx.linkedRawSmsMessages + resolvedLinkedSms.map { "[${it.sender}] ${it.body}" })
                        .filter { it.isNotBlank() }
                        .distinct()
                )
            )
            put("referenceNumber", tx.referenceNumber)
            put("isExcludedFromExpense", tx.isExcludedFromExpense)
            put("refundedAmount", tx.refundedAmount)
            put("linkedRefundIds", JSONArray(tx.linkedRefundIds))
            put("refundOfTransactionId", tx.refundOfTransactionId)
            put("transactionDateMillis", tx.transactionDateMillis)
            put("memberUids", JSONArray(tx.memberUids))
        }
    }

    private fun accountToJson(a: FinancialAccount): JSONObject = JSONObject().apply {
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
        put("billingCycleDay", a.billingCycleDay)
        put("spendLimitPeriod", a.spendLimitPeriod)
        put("spendLimitStartMillis", a.spendLimitStartMillis)
        put("spendLimitEndMillis", a.spendLimitEndMillis)
        put("alertThresholdPercent", a.alertThresholdPercent)
        put("isHidden", a.isHidden)
        put("isSharedVisible", a.isSharedVisible)
        put("lastBalanceSmsSender", a.lastBalanceSmsSender)
        put("lastBalanceSmsBody", a.lastBalanceSmsBody)
        put("lastBalanceSmsReceivedAtMillis", a.lastBalanceSmsReceivedAtMillis)
        put("recentBalanceSmsEntries", JSONArray(a.recentBalanceSmsEntries))
    }

    private fun budgetToJson(b: CategoryBudget): JSONObject = JSONObject().apply {
        put("id", b.id)
        put("userId", b.userId)
        put("householdId", b.householdId)
        put("category", b.category)
        put("monthlyLimit", b.monthlyLimit)
        put("alertThresholdPercent", b.alertThresholdPercent)
        put("memberUids", JSONArray(b.memberUids))
    }

    private fun creditCardRuleToJson(r: CreditCardSpendRule): JSONObject = JSONObject().apply {
        put("id", r.id)
        put("accountId", r.accountId)
        put("accountName", r.accountName)
        put("label", r.label)
        put("kind", r.kind.name)
        put("amount", r.amount)
        put("period", r.period.name)
        put("startYear", r.startYear)
        put("startMonth", r.startMonth)
        put("startDay", r.startDay)
        put("quarter", r.quarter)
        put("durationMonths", r.durationMonths)
        put("customStartMillis", r.customStartMillis)
        put("customEndMillis", r.customEndMillis)
        put("recurringYearly", r.recurringYearly)
        put("isEnabled", r.isEnabled)
    }
}
