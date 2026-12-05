package com.example.data.sms

import com.example.data.local.LocalAccountDataStore
import com.example.data.model.ExpenseTransaction
import com.example.ui.viewmodel.SmsSyncPeriodOption
import com.ritesh.parser.core.ParsedBalanceUpdate
import com.ritesh.parser.core.ParsedTransaction
import com.ritesh.parser.core.TransactionType
import com.ritesh.parser.core.bank.BankParserFactory
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import kotlin.math.abs

enum class SmsDiagnosticVerdict(val label: String) {
    WILL_IMPORT("Will Import on Sync"),
    ALREADY_IN_APP("Skipped: Already in App"),
    OUTSIDE_SYNC_PERIOD("Skipped: Outside Sync Period"),
    BALANCE_ALERT_ONLY("Balance Update Only"),
    PARSER_SKIPPED("Skipped by Parser")
}

data class SmsDiagnosticReport(
    val sender: String,
    val normalizedSender: String,
    val body: String,
    val timestamp: Long,
    val verdict: SmsDiagnosticVerdict,
    // Stage 1: Bank Parser
    val matchedParserName: String?,
    val usedGenericFallback: Boolean,
    val parsedTransaction: ParsedTransaction?,
    val parsedBalanceUpdate: ParsedBalanceUpdate?,
    val parserFailureReason: String?,
    val extractedMerchant: String?,
    val resolvedAccountName: String?,
    val resolvedPaymentMode: String?,
    val fallbackCategory: String?,
    val resolvedCategory: String?,
    val matchedRuleName: String?,
    val autoExcluded: Boolean,
    val autoExclusionReason: String?,
    val generatedSignature: String?,
    // Stage 2: App Sync & Dedup Check
    val appSkipReason: String?,
    val appCheckSummary: String,
    val conflictingTransaction: ExpenseTransaction?,
    val canImportNow: Boolean,
    val candidateForImport: SmsCandidate?
)

data class SmsInboxDiagnosticItem(
    val rawSms: RawSmsRow,
    val report: SmsDiagnosticReport
)

object SmsParserDiagnostics {

    fun diagnoseSms(
        smsInboxReader: SmsInboxReader,
        sender: String,
        body: String,
        timestamp: Long,
        existingTransactions: List<ExpenseTransaction>,
        existingSignatures: Set<String>,
        syncPeriodOption: SmsSyncPeriodOption,
        customRange: Pair<Long, Long>?
    ): SmsDiagnosticReport {
        val cleanSender = sender.trim()
        val cleanBody = body.trim()
        val parserDiag = BankParserFactory.diagnoseSms(
            smsBody = cleanBody,
            sender = cleanSender,
            timestamp = timestamp
        )

        val parsed = parserDiag.parsedTransaction
        val balanceAlert = parserDiag.parsedBalanceUpdate

        if (parsed == null) {
            val verdict = if (balanceAlert != null) {
                SmsDiagnosticVerdict.BALANCE_ALERT_ONLY
            } else {
                SmsDiagnosticVerdict.PARSER_SKIPPED
            }
            val appSummary = if (balanceAlert != null) {
                "App updates ${BankParserFactory.formatBalanceAccountDisplayName(balanceAlert)} balance to ${balanceAlert.balance} without creating a transaction."
            } else {
                "Did not reach app sync because the bank parser rejected or could not parse this SMS."
            }
            return SmsDiagnosticReport(
                sender = cleanSender,
                normalizedSender = parserDiag.normalizedSender,
                body = cleanBody,
                timestamp = timestamp,
                verdict = verdict,
                matchedParserName = parserDiag.matchedParserName,
                usedGenericFallback = parserDiag.usedGenericFallback,
                parsedTransaction = null,
                parsedBalanceUpdate = balanceAlert,
                parserFailureReason = parserDiag.failureReason,
                extractedMerchant = null,
                resolvedAccountName = balanceAlert?.let { BankParserFactory.formatBalanceAccountDisplayName(it) },
                resolvedPaymentMode = null,
                fallbackCategory = null,
                resolvedCategory = null,
                matchedRuleName = null,
                autoExcluded = false,
                autoExclusionReason = null,
                generatedSignature = null,
                appSkipReason = null,
                appCheckSummary = appSummary,
                conflictingTransaction = null,
                canImportNow = false,
                candidateForImport = null
            )
        }

        val signature = parsed.generateTransactionId()
        val fallbackCategory = BankParserFactory.inferCategory(parsed)
        val suggestedAccount = BankParserFactory.formatAccountDisplayName(parsed)
        val suggestedMode = BankParserFactory.inferPaymentMode(parsed)
        val merchantTitle = parsed.merchant?.takeIf { it.isNotBlank() }
            ?: "${parsed.bankName} ${parsed.type.name.lowercase().replaceFirstChar { it.uppercase() }}"

        val eval = smsInboxReader.evaluateAutoLearningForSmsPreview(
            merchantTitle = merchantTitle,
            parsed = parsed,
            fallbackCategory = fallbackCategory,
            accountName = suggestedAccount
        )

        val candidate = SmsCandidate(
            id = signature,
            parsed = parsed,
            suggestedCategory = eval.resolvedCategory,
            suggestedAccountName = suggestedAccount,
            suggestedPaymentMode = suggestedMode,
            isSharedByDefault = true,
            suggestedExcluded = eval.shouldExclude,
            appliedRuleId = eval.matchedRule?.id,
            autoExclusionReason = eval.exclusionReason
        )

        // Stage 2A: Check SMS Sync Period date bounds
        val (minTs, maxTs) = syncPeriodOption.computeBoundsMillis(customRange)
        val outsideMin = minTs != null && timestamp < minTs
        val outsideMax = maxTs != null && timestamp > maxTs

        // Stage 2B: Check exact signature, linked duplicate signature, content keys, and sliding window
        val rawSig = signature.removePrefix("sms_")
        val contentKey = SmsInboxReader.buildSmsContentKey(cleanBody, timestamp)
        val adjacentKeys = SmsInboxReader.buildSmsAdjacentContentKeys(cleanBody, timestamp)
        val normalizedBody = SmsInboxReader.normalizeSmsBody(cleanBody)
        val txTypeStr = if (parsed.type == TransactionType.INCOME) "INCOME" else "EXPENSE"
        val candRefPart = parsed.reference.orEmpty().trim().uppercase(Locale.US)

        // Find any matching existing transaction for clear user attribution
        val exactMatchTx = existingTransactions.firstOrNull { tx ->
            tx.smsSignature.removePrefix("sms_") == rawSig ||
                tx.id.removePrefix("sms_") == rawSig
        }
        val linkedMatchTx = if (exactMatchTx == null) {
            existingTransactions.firstOrNull { tx ->
                tx.linkedSmsSignatures.any { it.removePrefix("sms_") == rawSig }
            }
        } else null

        val contentKeyMatchTx = if (exactMatchTx == null && linkedMatchTx == null) {
            existingTransactions.firstOrNull { tx ->
                val txRaw = SmsInboxReader.extractRawSmsBodyFromNotes(tx.notes)
                    .ifBlank { LocalAccountDataStore.getSmsMessageForTransaction(tx)?.body.orEmpty() }
                if (txRaw.isBlank()) {
                    false
                } else {
                    val txKeys = SmsInboxReader.buildSmsAdjacentContentKeys(txRaw, tx.transactionDateMillis)
                    contentKey in txKeys || adjacentKeys.any { it in txKeys }
                }
            }
        } else null

        val slidingWindowMatchTx = if (exactMatchTx == null && linkedMatchTx == null && contentKeyMatchTx == null && normalizedBody.length >= 15) {
            existingTransactions.firstOrNull { tx ->
                val txRaw = SmsInboxReader.normalizeSmsBody(
                    SmsInboxReader.extractRawSmsBodyFromNotes(tx.notes)
                        .ifBlank { LocalAccountDataStore.getSmsMessageForTransaction(tx)?.body.orEmpty() }
                )
                val txRefPart = tx.referenceNumber.trim().uppercase(Locale.US)
                txRaw == normalizedBody &&
                    tx.type == txTypeStr &&
                    abs(tx.amount - parsed.amount.toDouble()) < 0.01 &&
                    txRefPart == candRefPart &&
                    abs(tx.transactionDateMillis - timestamp) <= SmsInboxReader.SLIDING_DEDUP_WINDOW_MS
            }
        } else null

        val matchedInSignatureSetOnly = exactMatchTx == null &&
            linkedMatchTx == null &&
            contentKeyMatchTx == null &&
            slidingWindowMatchTx == null && (
                signature in existingSignatures ||
                    rawSig in existingSignatures ||
                    "sms_$rawSig" in existingSignatures ||
                    contentKey in existingSignatures ||
                    adjacentKeys.any { it in existingSignatures }
                )

        val dateFmt = SimpleDateFormat("dd MMM yyyy, hh:mm a", Locale.getDefault())
        val (verdict, skipReason, summary, conflictTx, canImport) = when {
            exactMatchTx != null -> Tuple5(
                SmsDiagnosticVerdict.ALREADY_IN_APP,
                "Already imported into your ledger (exact SMS signature match).",
                "Matched existing transaction \"${exactMatchTx.title}\" on ${dateFmt.format(Date(exactMatchTx.transactionDateMillis))}.",
                exactMatchTx,
                false
            )
            linkedMatchTx != null -> Tuple5(
                SmsDiagnosticVerdict.ALREADY_IN_APP,
                "Already linked as a duplicate SMS under an existing transaction.",
                "Linked to \"${linkedMatchTx.title}\" on ${dateFmt.format(Date(linkedMatchTx.transactionDateMillis))}.",
                linkedMatchTx,
                false
            )
            contentKeyMatchTx != null -> Tuple5(
                SmsDiagnosticVerdict.ALREADY_IN_APP,
                "Skipped as duplicate (identical SMS text within ±5 min window).",
                "Matched existing transaction \"${contentKeyMatchTx.title}\" on ${dateFmt.format(Date(contentKeyMatchTx.transactionDateMillis))}.",
                contentKeyMatchTx,
                true
            )
            slidingWindowMatchTx != null -> Tuple5(
                SmsDiagnosticVerdict.ALREADY_IN_APP,
                "Skipped by 2-minute sliding duplicate guard (same body, amount & reference).",
                "Matched existing transaction \"${slidingWindowMatchTx.title}\" on ${dateFmt.format(Date(slidingWindowMatchTx.transactionDateMillis))}.",
                slidingWindowMatchTx,
                true
            )
            matchedInSignatureSetOnly -> Tuple5(
                SmsDiagnosticVerdict.ALREADY_IN_APP,
                "Signature already exists in cloud/household synced records.",
                "This SMS signature is already recorded in synced transactions.",
                null,
                true
            )
            outsideMin || outsideMax -> Tuple5(
                SmsDiagnosticVerdict.OUTSIDE_SYNC_PERIOD,
                "SMS date (${dateFmt.format(Date(timestamp))}) is outside your selected Sync Period (${syncPeriodOption.formatRangeSummary(customRange)}).",
                "Change your SMS Sync Period to All Time or tap \"Force Full Re-Sync (All SMS)\" to include it.",
                null,
                true
            )
            else -> Tuple5(
                SmsDiagnosticVerdict.WILL_IMPORT,
                null,
                "Not yet in your ledger and within ${syncPeriodOption.label}. Sync will import this transaction.",
                null,
                true
            )
        }

        return SmsDiagnosticReport(
            sender = cleanSender,
            normalizedSender = parserDiag.normalizedSender,
            body = cleanBody,
            timestamp = timestamp,
            verdict = verdict,
            matchedParserName = parserDiag.matchedParserName,
            usedGenericFallback = parserDiag.usedGenericFallback,
            parsedTransaction = parsed,
            parsedBalanceUpdate = null,
            parserFailureReason = null,
            extractedMerchant = merchantTitle,
            resolvedAccountName = suggestedAccount,
            resolvedPaymentMode = suggestedMode,
            fallbackCategory = fallbackCategory,
            resolvedCategory = eval.resolvedCategory,
            matchedRuleName = eval.matchedRule?.displayName?.takeIf { it.isNotBlank() },
            autoExcluded = eval.shouldExclude,
            autoExclusionReason = eval.exclusionReason,
            generatedSignature = signature,
            appSkipReason = skipReason,
            appCheckSummary = summary,
            conflictingTransaction = conflictTx,
            canImportNow = canImport,
            candidateForImport = candidate
        )
    }

    private data class Tuple5<A, B, C, D, E>(
        val first: A,
        val second: B,
        val third: C,
        val fourth: D,
        val fifth: E
    )
}
