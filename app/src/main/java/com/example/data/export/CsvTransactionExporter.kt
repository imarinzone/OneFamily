package com.example.data.export

import com.example.data.local.LocalAccountDataStore
import com.example.data.local.SmsRawRecord
import com.example.data.model.ExpenseCategories
import com.example.data.model.ExpenseTransaction
import com.example.data.model.FinancialAccount
import com.example.ui.viewmodel.DateRangeFilterUtils
import com.example.ui.viewmodel.DateRangePreset
import com.example.ui.viewmodel.YearMonthPeriod
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

enum class CsvExportScope(val label: String) {
    CURRENT_VIEW("Current Scope"),
    ALL_TRANSACTIONS("Family + Personal")
}

data class StoredRawSmsExportRow(
    val signature: String,
    val sender: String,
    val body: String,
    val receivedAtMillis: Long,
    val source: String,
    val linkedTransactionId: String = "",
    val linkedAccountName: String = ""
)

object CsvTransactionExporter {

    private val CSV_COLUMNS = listOf(
        "Date",
        "Time",
        "Merchant",
        "Category",
        "Type",
        "Amount",
        "Currency",
        "Payment Mode",
        "Account",
        "Scope",
        "Member",
        "Reference",
        "Tags",
        "Notes",
        "Excluded From Expense",
        "Net Expense Amount",
        "Refunded Amount",
        "Refund Of Transaction ID",
        "Linked Refund IDs",
        "Raw SMS Sender",
        "Raw SMS Body",
        "Raw SMS Received At",
        "SMS Signature",
        "Linked SMS Signatures",
        "Linked Raw SMS Messages",
        "Transaction ID",
        "Timestamp (ms)",
        "User ID",
        "Household ID",
        "Member UIDs"
    )

    private val RAW_SMS_CSV_COLUMNS = listOf(
        "Received Date",
        "Received Time",
        "Timestamp (ms)",
        "Signature",
        "Sender",
        "Source",
        "Linked Transaction ID",
        "Linked Account",
        "Raw SMS Body"
    )

    fun filterTransactionsForExport(
        transactions: List<ExpenseTransaction>,
        preset: DateRangePreset,
        selectedPeriod: YearMonthPeriod? = YearMonthPeriod.current(),
        customRange: Pair<Long, Long>? = null,
        referenceMillis: Long = System.currentTimeMillis()
    ): List<ExpenseTransaction> {
        return DateRangeFilterUtils.filterTransactionsByPreset(
            transactions = transactions,
            preset = preset,
            selectedPeriod = selectedPeriod,
            customRange = customRange,
            referenceMillis = referenceMillis
        ).sortedByDescending { it.transactionDateMillis }
    }

    fun buildTransactionsCsv(
        transactions: List<ExpenseTransaction>,
        currencySymbol: String = "₹",
        rawSmsLookup: (ExpenseTransaction) -> SmsRawRecord? = { tx ->
            LocalAccountDataStore.getSmsMessageForTransaction(tx)
        },
        linkedSmsLookup: (ExpenseTransaction) -> List<SmsRawRecord> = { tx ->
            LocalAccountDataStore.getLinkedSmsMessagesForTransaction(tx)
        }
    ): String {
        val dateFormat = SimpleDateFormat("yyyy-MM-dd", Locale.US)
        val timeFormat = SimpleDateFormat("HH:mm:ss", Locale.US)
        val isoDateTimeFormat = SimpleDateFormat("yyyy-MM-dd HH:mm:ss", Locale.US)
        val sb = StringBuilder()

        sb.append(CSV_COLUMNS.joinToString(",") { escapeCsvField(it) }).append("\n")

        transactions
            .sortedByDescending { it.transactionDateMillis }
            .forEach { tx ->
                val txDate = Date(tx.transactionDateMillis)
                val normalizedCategory = ExpenseCategories.normalizeCategory(tx.category)
                val cleanAmount = formatAmount(tx.amount)
                val cleanNetAmount = formatAmount(
                    if (tx.type.equals("EXPENSE", ignoreCase = true)) tx.effectiveExpenseAmount() else tx.amount
                )
                val cleanRefundedAmount = if (tx.refundedAmount > 0.0) formatAmount(tx.refundedAmount) else "0"
                val scopeLabel = if (tx.visibility.equals("SHARED", ignoreCase = true) && tx.householdId.isNotBlank()) {
                    "Household"
                } else {
                    "Personal"
                }

                val cachedPrimarySms = rawSmsLookup(tx)
                val rawSmsSender = tx.rawSmsSender.trim().ifBlank { cachedPrimarySms?.sender.orEmpty().trim() }
                val rawSmsBody = tx.rawSmsBody.trim().ifBlank { cachedPrimarySms?.body.orEmpty().trim() }
                val rawSmsTs = when {
                    tx.rawSmsReceivedAtMillis > 0L -> tx.rawSmsReceivedAtMillis
                    cachedPrimarySms != null && cachedPrimarySms.timestamp > 0L -> cachedPrimarySms.timestamp
                    else -> 0L
                }
                val rawSmsDateStr = if (rawSmsTs > 0L) isoDateTimeFormat.format(Date(rawSmsTs)) else ""
                val resolvedSmsSig = tx.smsSignature.trim().ifBlank { cachedPrimarySms?.signature.orEmpty().trim() }

                val resolvedLinkedMessages = buildList {
                    tx.linkedRawSmsMessages.forEach { msg ->
                        val cleanMsg = msg.trim()
                        if (cleanMsg.isNotBlank()) add(cleanMsg)
                    }
                    linkedSmsLookup(tx).forEach { rec ->
                        val recBody = rec.body.trim()
                        if (recBody.isNotBlank() && recBody != rawSmsBody) {
                            val formatted = "[${rec.sender.trim().ifBlank { "SMS" }}] $recBody"
                            if (none { it == formatted || it.contains(recBody) }) {
                                add(formatted)
                            }
                        }
                    }
                }.distinct()

                val row = listOf(
                    dateFormat.format(txDate),
                    timeFormat.format(txDate),
                    tx.title.ifBlank { normalizedCategory },
                    normalizedCategory,
                    tx.type,
                    cleanAmount,
                    currencySymbol,
                    tx.paymentMode,
                    tx.accountName,
                    scopeLabel,
                    tx.userName.ifBlank { "Me" },
                    tx.referenceNumber,
                    ExpenseTransaction.sanitizeTags(tx.tags).joinToString("; "),
                    tx.notes,
                    if (tx.isExcludedFromExpense) "Yes" else "No",
                    cleanNetAmount,
                    cleanRefundedAmount,
                    tx.refundOfTransactionId,
                    tx.linkedRefundIds.joinToString("; "),
                    rawSmsSender,
                    rawSmsBody,
                    rawSmsDateStr,
                    resolvedSmsSig,
                    tx.linkedSmsSignatures.joinToString("; "),
                    resolvedLinkedMessages.joinToString(" | "),
                    tx.id,
                    tx.transactionDateMillis.toString(),
                    tx.userId,
                    tx.householdId,
                    tx.memberUids.joinToString("; ")
                )
                sb.append(row.joinToString(",") { escapeCsvField(it) }).append("\n")
            }

        return sb.toString()
    }

    /**
     * Collects EVERY stored raw SMS record across the local SMS raw cache, transactions,
     * linked duplicates, and account balance SMS alerts, deduplicated by content + signature.
     */
    fun collectAllStoredRawSmsRows(
        transactions: List<ExpenseTransaction>,
        cachedSmsMap: Map<String, SmsRawRecord> = LocalAccountDataStore.getAllCachedSmsRecords(),
        accounts: List<FinancialAccount> = LocalAccountDataStore.getAllCachedAccounts(),
        linkedDuplicateSnapshots: Map<String, List<ExpenseTransaction>> = LocalAccountDataStore.getAllLinkedDuplicateSnapshotsOnce()
    ): List<StoredRawSmsExportRow> {
        val rowsByKey = linkedMapOf<String, StoredRawSmsExportRow>()

        fun putRow(row: StoredRawSmsExportRow) {
            val cleanBody = row.body.trim()
            if (cleanBody.isBlank()) return
            val sigClean = row.signature.trim().removePrefix("sms_")
            val dedupKey = if (sigClean.isNotBlank()) {
                "sig:$sigClean"
            } else {
                "body:${row.sender.trim().lowercase(Locale.US)}|${cleanBody.lowercase(Locale.US)}|${row.receivedAtMillis}"
            }
            val existing = rowsByKey[dedupKey]
            if (existing == null) {
                rowsByKey[dedupKey] = row.copy(
                    signature = row.signature.trim(),
                    sender = row.sender.trim().ifBlank { "SMS" },
                    body = cleanBody
                )
            } else {
                rowsByKey[dedupKey] = existing.copy(
                    linkedTransactionId = existing.linkedTransactionId.ifBlank { row.linkedTransactionId },
                    linkedAccountName = existing.linkedAccountName.ifBlank { row.linkedAccountName },
                    receivedAtMillis = maxOf(existing.receivedAtMillis, row.receivedAtMillis)
                )
            }
        }

        // 1. Standalone / cached raw SMS records (map keyed by signature)
        val txBySig = mutableMapOf<String, ExpenseTransaction>()
        transactions.forEach { tx ->
            if (tx.smsSignature.isNotBlank()) {
                txBySig.putIfAbsent(tx.smsSignature.trim().removePrefix("sms_"), tx)
            }
            tx.linkedSmsSignatures.forEach { lsig ->
                if (lsig.isNotBlank()) {
                    txBySig.putIfAbsent(lsig.trim().removePrefix("sms_"), tx)
                }
            }
        }
        cachedSmsMap.values.forEach { rec ->
            val matchedTx = txBySig[rec.signature.trim().removePrefix("sms_")]
            putRow(
                StoredRawSmsExportRow(
                    signature = rec.signature,
                    sender = rec.sender,
                    body = rec.body,
                    receivedAtMillis = rec.timestamp,
                    source = "SMS Cache",
                    linkedTransactionId = matchedTx?.id.orEmpty(),
                    linkedAccountName = matchedTx?.accountName.orEmpty()
                )
            )
        }

        // 2. Primary & linked raw SMS stored on transactions & linked duplicate snapshots
        val allTxs = (transactions + linkedDuplicateSnapshots.values.flatten()).distinctBy { it.id + "|" + it.smsSignature + "|" + it.rawSmsBody }
        allTxs.forEach { tx ->
            val resolved = LocalAccountDataStore.getSmsMessageForTransaction(tx)
            val body = tx.rawSmsBody.trim().ifBlank { resolved?.body.orEmpty().trim() }
            if (body.isNotBlank()) {
                putRow(
                    StoredRawSmsExportRow(
                        signature = tx.smsSignature.ifBlank { resolved?.signature.orEmpty() },
                        sender = tx.rawSmsSender.ifBlank { resolved?.sender.orEmpty() },
                        body = body,
                        receivedAtMillis = tx.rawSmsReceivedAtMillis.takeIf { it > 0L }
                            ?: resolved?.timestamp?.takeIf { it > 0L }
                            ?: tx.transactionDateMillis,
                        source = "Transaction",
                        linkedTransactionId = tx.id,
                        linkedAccountName = tx.accountName
                    )
                )
            }
            tx.linkedRawSmsMessages.forEachIndexed { idx, entry ->
                val parsed = LocalAccountDataStore.parseFormattedRawSmsEntry(
                    entry = entry,
                    fallbackSignature = tx.linkedSmsSignatures.getOrNull(idx).orEmpty(),
                    fallbackTimestamp = tx.transactionDateMillis
                )
                if (parsed != null) {
                    putRow(
                        StoredRawSmsExportRow(
                            signature = parsed.signature,
                            sender = parsed.sender,
                            body = parsed.body,
                            receivedAtMillis = parsed.timestamp,
                            source = "Linked Duplicate SMS",
                            linkedTransactionId = tx.id,
                            linkedAccountName = tx.accountName
                        )
                    )
                }
            }
        }

        // 3. Raw balance SMS stored on accounts (lastBalanceSms* + recentBalanceSmsEntries)
        accounts.forEach { acc ->
            acc.parsedRecentBalanceSms().forEach { bal ->
                putRow(
                    StoredRawSmsExportRow(
                        signature = bal.signature,
                        sender = bal.sender,
                        body = bal.body,
                        receivedAtMillis = bal.receivedAtMillis,
                        source = if (bal.isBalanceOnlyAlert) "Balance Alert SMS" else "Account Balance SMS",
                        linkedTransactionId = "",
                        linkedAccountName = acc.name
                    )
                )
            }
            if (acc.lastBalanceSmsBody.isNotBlank()) {
                putRow(
                    StoredRawSmsExportRow(
                        signature = "",
                        sender = acc.lastBalanceSmsSender,
                        body = acc.lastBalanceSmsBody,
                        receivedAtMillis = acc.lastBalanceSmsReceivedAtMillis,
                        source = "Account Balance SMS",
                        linkedTransactionId = "",
                        linkedAccountName = acc.name
                    )
                )
            }
        }

        return rowsByKey.values.sortedByDescending { it.receivedAtMillis }
    }

    fun buildRawSmsCsv(rows: List<StoredRawSmsExportRow>): String {
        val dateFormat = SimpleDateFormat("yyyy-MM-dd", Locale.US)
        val timeFormat = SimpleDateFormat("HH:mm:ss", Locale.US)
        val sb = StringBuilder()
        sb.append(RAW_SMS_CSV_COLUMNS.joinToString(",") { escapeCsvField(it) }).append("\n")
        rows.sortedByDescending { it.receivedAtMillis }.forEach { row ->
            val dateStr = if (row.receivedAtMillis > 0L) dateFormat.format(Date(row.receivedAtMillis)) else ""
            val timeStr = if (row.receivedAtMillis > 0L) timeFormat.format(Date(row.receivedAtMillis)) else ""
            val fields = listOf(
                dateStr,
                timeStr,
                row.receivedAtMillis.toString(),
                row.signature,
                row.sender,
                row.source,
                row.linkedTransactionId,
                row.linkedAccountName,
                row.body
            )
            sb.append(fields.joinToString(",") { escapeCsvField(it) }).append("\n")
        }
        return sb.toString()
    }

    fun suggestRawSmsCsvFileName(nowMillis: Long = System.currentTimeMillis()): String {
        val stamp = SimpleDateFormat("yyyy-MM-dd", Locale.US).format(Date(nowMillis))
        return "onefamily_raw_sms_$stamp.csv"
    }

    fun suggestCsvFileName(
        preset: DateRangePreset,
        selectedPeriod: YearMonthPeriod? = YearMonthPeriod.current(),
        customRange: Pair<Long, Long>? = null,
        referenceMillis: Long = System.currentTimeMillis()
    ): String {
        val label = DateRangeFilterUtils.formatPeriodLabel(
            preset = preset,
            selectedPeriod = selectedPeriod,
            customRange = customRange,
            referenceMillis = referenceMillis
        )
        val slug = label
            .lowercase(Locale.US)
            .replace(Regex("[^a-z0-9]+"), "_")
            .trim('_')
            .ifBlank { "all_time" }
        return "onefamily_transactions_$slug.csv"
    }

    private fun formatAmount(amount: Double): String {
        return if (amount % 1.0 == 0.0) {
            amount.toLong().toString()
        } else {
            String.format(Locale.US, "%.2f", amount)
        }
    }

    internal fun escapeCsvField(value: String): String {
        val cleaned = value.replace("\r\n", " ").replace("\n", " ").replace("\r", " ").trim()
        val needsQuotes = cleaned.contains(',') || cleaned.contains('"')
        return if (needsQuotes) {
            "\"${cleaned.replace("\"", "\"\"")}\""
        } else {
            cleaned
        }
    }
}
