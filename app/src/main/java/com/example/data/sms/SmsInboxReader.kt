package com.example.data.sms

import android.content.Context
import android.net.Uri
import android.provider.Telephony
import com.example.data.local.LocalAccountDataStore
import com.example.data.local.LocalAccountSessionManager
import com.example.data.rules.AutoLearningEngine
import com.ritesh.parser.core.ParsedBalanceUpdate
import com.ritesh.parser.core.ParsedTransaction
import com.ritesh.parser.core.TransactionType
import com.ritesh.parser.core.bank.BankParserFactory
import java.util.Locale
import java.util.concurrent.Executors
import java.util.concurrent.atomic.AtomicInteger
import kotlin.math.abs
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.asCoroutineDispatcher
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.Semaphore
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.sync.withPermit
import kotlinx.coroutines.withContext

data class SmsCandidate(
    val id: String,
    val parsed: ParsedTransaction,
    val suggestedCategory: String,
    val suggestedAccountName: String,
    val suggestedPaymentMode: String,
    val isSharedByDefault: Boolean = true,
    val suggestedExcluded: Boolean = false,
    val appliedRuleId: String? = null,
    val autoExclusionReason: String? = null,
    val fxConvertedAmount: Double? = null,
    val fxNote: String? = null,
    val fxTag: String? = null,
    val fxConversion: com.example.data.currency.FxConversionResult? = null
) {
    fun effectiveAmount(): Double = fxConvertedAmount ?: parsed.amount.toDouble()
    fun extraTags(): List<String> = listOfNotNull(fxTag?.takeIf { it.isNotBlank() })
    fun effectiveNotes(): String = fxNote.orEmpty().take(500)
}

data class RawSmsRow(
    val sender: String,
    val body: String,
    val timestamp: Long
)

data class SmsScanBreakdownStats(
    val totalRead: Int = 0,
    val newlyMatched: Int = 0,
    val alreadySyncedSkipped: Int = 0,
    val balanceAlerts: Int = 0,
    val unrecognizedOrFiltered: Int = 0
)

data class ScannedRawSmsItem(
    val signature: String,
    val sender: String,
    val body: String,
    val receivedAtMillis: Long,
    val smsCategory: String = "TRANSACTION", // TRANSACTION | BALANCE | OTHER
    val bankName: String = "",
    val amount: Double = 0.0,
    val type: String = "",
    val referenceNumber: String = "",
    val accountKey: String = ""
)

class SmsInboxReader(private val context: Context) {

    /**
     * Parses a list of [RawSmsRow] items in parallel batches using a dedicated fixed thread pool
     * of constant size ([DEFAULT_PARALLEL_READER_THREADS]).
     *
     * Thread-Safety & Race-Condition Prevention (Always Active):
     * - `signatureLock` atomically guards `seenSignatures` and sliding-window `seenBodyTimestamps`
     *   (`±10 minutes`) so identical SMS messages — even straddling a 5-minute boundary — can never
     *   produce duplicate candidates across parallel reader threads.
     * - `progressMutex` serializes `onProgress` and `onBatchParsed` callbacks so `readCount` and
     *   `matchedCount` are strictly monotonic and downstream writer threads receive clean batches.
     */
    suspend fun parseSmsBatchesInParallel(
        rawRows: List<RawSmsRow>,
        existingSignatures: Set<String>,
        batchSize: Int = DEFAULT_SMS_BATCH_SIZE,
        readerThreads: Int = DEFAULT_PARALLEL_READER_THREADS,
        perBatchDelayMs: Long = 35L,
        onProgress: suspend (readCount: Int, totalCount: Int, matchedCount: Int) -> Unit = { _, _, _ -> },
        onBatchParsed: suspend (
            batchCandidates: List<SmsCandidate>,
            readCount: Int,
            totalCount: Int,
            matchedCount: Int,
            latestCandidate: SmsCandidate?
        ) -> Unit = { _, _, _, _, _ -> },
        onBalanceUpdatesParsed: suspend (List<ParsedBalanceUpdate>) -> Unit = {},
        onStatsUpdated: suspend (SmsScanBreakdownStats) -> Unit = {},
        onRawSmsScanned: suspend (List<ScannedRawSmsItem>) -> Unit = {}
    ): List<SmsCandidate> {
        val totalCount = rawRows.size
        if (totalCount == 0) {
            onProgress(0, 0, 0)
            onStatsUpdated(SmsScanBreakdownStats())
            return emptyList()
        }

        val effectiveThreads = readerThreads.coerceIn(MIN_PARALLEL_THREADS, DEFAULT_PARALLEL_READER_THREADS)
        val effectiveBatchSize = batchSize.coerceAtLeast(1)
        val signatureLock = Any()
        val progressMutex = Mutex()
        val seenSignatures = existingSignatures.toMutableSet()
        val seenBodyTimestamps = mutableMapOf<String, MutableList<Long>>()
        val allCandidates = mutableListOf<SmsCandidate>()
        val scannedRawSmsBySignature = linkedMapOf<String, ScannedRawSmsItem>()
        val balanceUpdatesByAccount = mutableMapOf<String, MutableList<ParsedBalanceUpdate>>()
        val balanceOnlyRawByAccount = mutableMapOf<String, MutableList<ScannedRawSmsItem>>()
        val readCounter = AtomicInteger(0)
        val matchedCounter = AtomicInteger(0)
        val alreadySyncedCounter = AtomicInteger(0)
        val balanceAlertCounter = AtomicInteger(0)
        val unrecognizedCounter = AtomicInteger(0)
        var maxReportedRead = 0
        var maxReportedMatched = 0

        onProgress(0, totalCount, 0)

        val batches = rawRows.chunked(effectiveBatchSize)
        val readerExecutor = Executors.newFixedThreadPool(effectiveThreads) { runnable ->
            Thread(runnable, "SmsReaderPool-Worker").apply { isDaemon = true }
        }
        val readerDispatcher = readerExecutor.asCoroutineDispatcher()
        val concurrencySemaphore = Semaphore(effectiveThreads)

        try {
            coroutineScope {
                val deferredBatches = batches.mapIndexed { batchIndex, batchRows ->
                    async(readerDispatcher) {
                        concurrencySemaphore.withPermit {
                            val batchCandidates = mutableListOf<SmsCandidate>()
                            var batchReadCount = 0

                            for (row in batchRows) {
                                batchReadCount++
                                runCatching {
                                    val sender = row.sender
                                    val body = row.body
                                    val timestamp = row.timestamp

                                    if (sender.isNotBlank() && body.isNotBlank()) {
                                        val parsed = BankParserFactory.parseSms(
                                            smsBody = body,
                                            sender = sender,
                                            timestamp = timestamp
                                        )
                                        if (parsed != null) {
                                            val signature = parsed.generateTransactionId()
                                            val contentKey = buildSmsContentKey(body, timestamp)
                                            val adjacentKeys = buildSmsAdjacentContentKeys(body, timestamp)
                                            val normalizedBody = normalizeSmsBody(body)
                                            val refPart = parsed.reference.orEmpty().trim().uppercase(Locale.US)
                                            val bodyIdentityKey = if (normalizedBody.length >= 15) {
                                                "${parsed.type.name}|${String.format(Locale.US, "%.2f", parsed.amount.toDouble())}|$refPart|$normalizedBody"
                                            } else {
                                                ""
                                            }

                                            LocalAccountDataStore.cacheSmsMessage(
                                                signature = signature,
                                                sender = sender,
                                                body = body,
                                                timestamp = timestamp,
                                                persistImmediately = false
                                            )

                                            synchronized(signatureLock) {
                                                scannedRawSmsBySignature.putIfAbsent(
                                                    signature,
                                                    ScannedRawSmsItem(
                                                        signature = signature,
                                                        sender = sender,
                                                        body = body,
                                                        receivedAtMillis = timestamp,
                                                        smsCategory = "TRANSACTION",
                                                        bankName = parsed.bankName,
                                                        amount = parsed.amount.toDouble(),
                                                        type = if (parsed.type == TransactionType.INCOME) "INCOME" else "EXPENSE",
                                                        referenceNumber = parsed.reference.orEmpty()
                                                    )
                                                )
                                            }

                                            val acceptedCandidate: SmsCandidate? = synchronized(signatureLock) {
                                                val alreadySeenBySigOrKey = signature in seenSignatures ||
                                                    contentKey in seenSignatures ||
                                                    adjacentKeys.any { it in seenSignatures }
                                                val alreadySeenBySlidingWindow = if (!alreadySeenBySigOrKey && bodyIdentityKey.isNotEmpty()) {
                                                    seenBodyTimestamps[bodyIdentityKey]?.any { prevTs ->
                                                        abs(timestamp - prevTs) <= SLIDING_DEDUP_WINDOW_MS
                                                    } == true
                                                } else {
                                                    false
                                                }

                                                if (!alreadySeenBySigOrKey && !alreadySeenBySlidingWindow) {
                                                    seenSignatures.add(signature)
                                                    seenSignatures.add(contentKey)
                                                    seenSignatures.addAll(adjacentKeys)
                                                    if (bodyIdentityKey.isNotEmpty()) {
                                                        seenBodyTimestamps.getOrPut(bodyIdentityKey) { mutableListOf() }.add(timestamp)
                                                    }
                                                    val fallbackCategory = BankParserFactory.inferCategory(parsed)
                                                    val suggestedAccount = BankParserFactory.formatAccountDisplayName(parsed)
                                                    val merchantTitle = parsed.merchant?.takeIf { it.isNotBlank() }
                                                        ?: "${parsed.bankName} ${parsed.type.name.lowercase().replaceFirstChar { it.uppercase() }}"
                                                    val eval = evaluateAutoLearningForSms(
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
                                                        suggestedPaymentMode = BankParserFactory.inferPaymentMode(parsed),
                                                        isSharedByDefault = LocalAccountSessionManager.defaultTransactionsToFamily.value,
                                                        suggestedExcluded = eval.shouldExclude,
                                                        appliedRuleId = eval.matchedRule?.id,
                                                        autoExclusionReason = eval.exclusionReason
                                                    )
                                                    allCandidates.add(candidate)
                                                    candidate
                                                } else {
                                                    alreadySyncedCounter.incrementAndGet()
                                                    null
                                                }
                                            }

                                            if (parsed.balance != null) {
                                                val balUpdate = ParsedBalanceUpdate(
                                                    bankName = parsed.bankName,
                                                    accountNumber = parsed.accountNumber,
                                                    balance = parsed.balance,
                                                    creditLimit = parsed.creditLimit,
                                                    isFromCard = parsed.isFromCard,
                                                    smsBody = parsed.smsBody,
                                                    sender = parsed.sender,
                                                    timestamp = parsed.timestamp,
                                                    currency = parsed.currency
                                                )
                                                val balKey = "${balUpdate.bankName.lowercase()}|${balUpdate.isFromCard}|${balUpdate.accountNumber.orEmpty()}"
                                                synchronized(signatureLock) {
                                                    balanceUpdatesByAccount.getOrPut(balKey) { mutableListOf() }.add(balUpdate)
                                                }
                                            }

                                            if (acceptedCandidate != null) {
                                                batchCandidates.add(acceptedCandidate)
                                            }
                                        } else {
                                            // Also parse balance-only bank alerts (e.g. HDFC daily balance SMS)
                                            val balUpdate = BankParserFactory.parseBalanceSms(
                                                smsBody = body,
                                                sender = sender,
                                                timestamp = timestamp
                                            )
                                            if (balUpdate != null) {
                                                balanceAlertCounter.incrementAndGet()
                                                val balSig = buildSmsContentKey(body, timestamp)
                                                val balKey = "${balUpdate.bankName.lowercase()}|${balUpdate.isFromCard}|${balUpdate.accountNumber.orEmpty()}"
                                                synchronized(signatureLock) {
                                                    balanceOnlyRawByAccount.getOrPut(balKey) { mutableListOf() }.add(
                                                        ScannedRawSmsItem(
                                                            signature = balSig,
                                                            sender = sender,
                                                            body = body,
                                                            receivedAtMillis = timestamp,
                                                            smsCategory = "BALANCE",
                                                            bankName = balUpdate.bankName,
                                                            accountKey = balKey
                                                        )
                                                    )
                                                    balanceUpdatesByAccount.getOrPut(balKey) { mutableListOf() }.add(balUpdate)
                                                }
                                            } else {
                                                unrecognizedCounter.incrementAndGet()
                                            }
                                        }
                                    }
                                }.onFailure { rowErr ->
                                    com.example.data.local.LocalAccountSessionManager.recordDiagnostic(
                                        context = context,
                                        subsystem = "SMS_AUTO_SYNC",
                                        severity = "NON_FATAL",
                                        message = "Guarded SMS batch #$batchIndex row: ${rowErr.javaClass.simpleName}"
                                    )
                                }
                            }

                            val currentReadRaw = readCounter.addAndGet(batchReadCount).coerceAtMost(totalCount)
                            val currentMatchedRaw = matchedCounter.addAndGet(batchCandidates.size)
                            val latestCandidate = batchCandidates.lastOrNull()

                            progressMutex.withLock {
                                if (currentReadRaw > maxReportedRead) maxReportedRead = currentReadRaw
                                if (currentMatchedRaw > maxReportedMatched) maxReportedMatched = currentMatchedRaw
                                val monotonicRead = maxReportedRead
                                val monotonicMatched = maxReportedMatched

                                onProgress(monotonicRead, totalCount, monotonicMatched)
                                onBatchParsed(
                                    batchCandidates,
                                    monotonicRead,
                                    totalCount,
                                    monotonicMatched,
                                    latestCandidate
                                )
                                onStatsUpdated(
                                    SmsScanBreakdownStats(
                                        totalRead = monotonicRead,
                                        newlyMatched = monotonicMatched,
                                        alreadySyncedSkipped = alreadySyncedCounter.get(),
                                        balanceAlerts = balanceAlertCounter.get(),
                                        unrecognizedOrFiltered = unrecognizedCounter.get()
                                    )
                                )
                                if (perBatchDelayMs > 0L && monotonicRead < totalCount) {
                                    delay(perBatchDelayMs)
                                }
                            }
                            batchCandidates
                        }
                    }
                }
                deferredBatches.awaitAll()
            }
        } finally {
            runCatching { readerDispatcher.close() }
            runCatching { readerExecutor.shutdown() }
        }

        LocalAccountDataStore.persistSmsRawCache()
        onStatsUpdated(
            SmsScanBreakdownStats(
                totalRead = totalCount,
                newlyMatched = matchedCounter.get(),
                alreadySyncedSkipped = alreadySyncedCounter.get(),
                balanceAlerts = balanceAlertCounter.get(),
                unrecognizedOrFiltered = unrecognizedCounter.get()
            )
        )
        val droppedOlderBalanceSignatures = mutableListOf<String>()
        val collectedBalanceUpdates = synchronized(signatureLock) {
            val maxPerAccount = com.example.data.model.FinancialAccount.MAX_RECENT_BALANCE_SMS
            val keptBalanceUpdates = mutableListOf<ParsedBalanceUpdate>()
            for ((_, updatesList) in balanceUpdatesByAccount) {
                val deduped = updatesList
                    .sortedByDescending { it.timestamp }
                    .distinctBy { "${it.timestamp / 60_000L}|${it.smsBody.trim().replace(Regex("\\s+"), " ").lowercase()}" }
                keptBalanceUpdates.addAll(deduped.take(maxPerAccount))
            }
            for ((_, rawBalList) in balanceOnlyRawByAccount) {
                val dedupedRaw = rawBalList
                    .sortedByDescending { it.receivedAtMillis }
                    .distinctBy { "${it.receivedAtMillis / 60_000L}|${it.body.trim().replace(Regex("\\s+"), " ").lowercase()}" }
                dedupedRaw.take(maxPerAccount).forEach { item ->
                    scannedRawSmsBySignature.putIfAbsent(item.signature, item)
                }
                dedupedRaw.drop(maxPerAccount).forEach { older ->
                    if (older.signature.isNotBlank()) {
                        droppedOlderBalanceSignatures.add(older.signature)
                    }
                }
            }
            keptBalanceUpdates.sortedBy { it.timestamp }
        }
        if (droppedOlderBalanceSignatures.isNotEmpty()) {
            LocalAccountDataStore.pruneOlderBalanceSmsFromCache(droppedOlderBalanceSignatures)
        }
        if (collectedBalanceUpdates.isNotEmpty()) {
            onBalanceUpdatesParsed(collectedBalanceUpdates)
        }
        val collectedRawSms = synchronized(signatureLock) {
            scannedRawSmsBySignature.values.sortedBy { it.receivedAtMillis }
        }
        if (collectedRawSms.isNotEmpty()) {
            onRawSmsScanned(collectedRawSms)
        }
        return synchronized(signatureLock) {
            allCandidates.sortedBy { it.parsed.timestamp }
        }
    }

    /**
     * Reads SMS messages from the phone (`content://sms/inbox` and fallback `content://sms`)
     * and processes them in parallel batches across [DEFAULT_PARALLEL_READER_THREADS] threads,
     * streaming each parsed batch via `onBatchParsed` so transaction writer threads can save them
     * concurrently without waiting for the entire inbox scan to finish.
     */
    suspend fun scanDeviceSmsInboxWithProgress(
        existingSignatures: Set<String>,
        maxMessages: Int = Int.MAX_VALUE,
        minTimestampMillis: Long? = null,
        maxTimestampMillis: Long? = null,
        forceScanAllUris: Boolean = false,
        batchSize: Int = DEFAULT_SMS_BATCH_SIZE,
        readerThreads: Int = DEFAULT_PARALLEL_READER_THREADS,
        perBatchDelayMs: Long = 45L,
        onProgress: suspend (readCount: Int, totalCount: Int, matchedCount: Int) -> Unit = { _, _, _ -> },
        onBatchParsed: suspend (
            batchCandidates: List<SmsCandidate>,
            readCount: Int,
            totalCount: Int,
            matchedCount: Int,
            latestCandidate: SmsCandidate?
        ) -> Unit = { _, _, _, _, _ -> },
        onBalanceUpdatesParsed: suspend (List<ParsedBalanceUpdate>) -> Unit = {},
        onStatsUpdated: suspend (SmsScanBreakdownStats) -> Unit = {},
        onRawSmsScanned: suspend (List<ScannedRawSmsItem>) -> Unit = {}
    ): List<SmsCandidate> = withContext(Dispatchers.IO) {
        val rawRows = mutableListOf<RawSmsRow>()
        val seenRawKeys = mutableSetOf<String>()

        val urisToTry = listOf(
            Telephony.Sms.Inbox.CONTENT_URI,
            Telephony.Sms.CONTENT_URI
        )

        val projection = arrayOf(
            Telephony.Sms.ADDRESS,
            Telephony.Sms.BODY,
            Telephony.Sms.DATE,
            Telephony.Sms.TYPE
        )

        var processedAnyUri = false
        var hadSecurityException = false
        var securityError: SecurityException? = null
        for (uri: Uri in urisToTry) {
            if (processedAnyUri && !forceScanAllUris) break
            try {
                val (selection, selectionArgs) = buildTimestampAwareSelection(
                    includeInboxTypeFilter = (uri == Telephony.Sms.CONTENT_URI),
                    minTimestampMillis = minTimestampMillis,
                    maxTimestampMillis = maxTimestampMillis
                )
                context.contentResolver.query(
                    uri,
                    projection,
                    selection,
                    selectionArgs,
                    "${Telephony.Sms.DATE} ASC"
                )?.use { cursor ->
                    val addressIdx = cursor.getColumnIndex(Telephony.Sms.ADDRESS)
                    val bodyIdx = cursor.getColumnIndex(Telephony.Sms.BODY)
                    val dateIdx = cursor.getColumnIndex(Telephony.Sms.DATE)
                    val typeIdx = cursor.getColumnIndex(Telephony.Sms.TYPE)

                    if (addressIdx < 0 || bodyIdx < 0 || dateIdx < 0) return@use

                    val rawTotal = cursor.count.coerceAtLeast(0)
                    val effectiveTotal = rawTotal.coerceAtMost(maxMessages)
                    if (effectiveTotal == 0) return@use

                    processedAnyUri = true
                    onProgress(0, effectiveTotal.coerceAtLeast(rawRows.size), 0)
                    var cursorRead = 0
                    while (cursor.moveToNext() && cursorRead < effectiveTotal) {
                        cursorRead++
                        val isInboxMsg = if (uri == Telephony.Sms.CONTENT_URI && typeIdx >= 0) {
                            cursor.getInt(typeIdx) == Telephony.Sms.MESSAGE_TYPE_INBOX
                        } else {
                            true
                        }
                        if (isInboxMsg) {
                            runCatching {
                                val sender = cursor.getString(addressIdx).orEmpty()
                                val body = cursor.getString(bodyIdx).orEmpty()
                                val timestamp = normalizeProviderTimestamp(cursor.getLong(dateIdx))
                                val withinRange = (minTimestampMillis == null || timestamp >= minTimestampMillis) &&
                                    (maxTimestampMillis == null || timestamp <= maxTimestampMillis)
                                val key = "$sender|$timestamp|${body.trim()}"
                                if (withinRange && sender.isNotBlank() && body.isNotBlank() && seenRawKeys.add(key)) {
                                    rawRows.add(RawSmsRow(sender = sender, body = body, timestamp = timestamp))
                                }
                            }
                        }
                    }
                }
            } catch (sec: SecurityException) {
                hadSecurityException = true
                if (securityError == null) securityError = sec
            } catch (e: Exception) {
                com.example.data.local.LocalAccountSessionManager.recordDiagnostic(
                    context = context,
                    subsystem = "SMS_AUTO_SYNC",
                    severity = "NON_FATAL",
                    message = "Guarded SMS provider query on $uri: ${e.javaClass.simpleName}"
                )
            }
        }

        if (hadSecurityException && !processedAnyUri && rawRows.isEmpty()) {
            throw securityError ?: SecurityException("READ_SMS permission denied by system.")
        }

        rawRows.sortBy { it.timestamp }
        parseSmsBatchesInParallel(
            rawRows = rawRows,
            existingSignatures = existingSignatures,
            batchSize = batchSize,
            readerThreads = readerThreads.coerceIn(MIN_PARALLEL_THREADS, DEFAULT_PARALLEL_READER_THREADS),
            perBatchDelayMs = perBatchDelayMs,
            onProgress = onProgress,
            onBatchParsed = onBatchParsed,
            onBalanceUpdatesParsed = onBalanceUpdatesParsed,
            onStatsUpdated = onStatsUpdated,
            onRawSmsScanned = onRawSmsScanned
        )
    }

    /**
     * Reads the most recent raw inbox SMS messages (newest first) for the in-app Test SMS Parser
     * inspector so users can inspect real SMS from their phone and see why each was parsed or skipped.
     */
    suspend fun readRecentRawSms(limit: Int = 50): List<RawSmsRow> = withContext(Dispatchers.IO) {
        val rows = mutableListOf<RawSmsRow>()
        val seenKeys = mutableSetOf<String>()
        val projection = arrayOf(
            Telephony.Sms.ADDRESS,
            Telephony.Sms.BODY,
            Telephony.Sms.DATE,
            Telephony.Sms.TYPE
        )
        val urisToTry = listOf(
            Telephony.Sms.Inbox.CONTENT_URI,
            Telephony.Sms.CONTENT_URI
        )
        for (uri in urisToTry) {
            if (rows.size >= limit) break
            runCatching {
                val selection = if (uri == Telephony.Sms.CONTENT_URI) {
                    "${Telephony.Sms.TYPE} = ?"
                } else {
                    null
                }
                val args = if (uri == Telephony.Sms.CONTENT_URI) {
                    arrayOf(Telephony.Sms.MESSAGE_TYPE_INBOX.toString())
                } else {
                    null
                }
                context.contentResolver.query(
                    uri,
                    projection,
                    selection,
                    args,
                    "${Telephony.Sms.DATE} DESC"
                )?.use { cursor ->
                    val addressIdx = cursor.getColumnIndex(Telephony.Sms.ADDRESS)
                    val bodyIdx = cursor.getColumnIndex(Telephony.Sms.BODY)
                    val dateIdx = cursor.getColumnIndex(Telephony.Sms.DATE)
                    if (addressIdx < 0 || bodyIdx < 0 || dateIdx < 0) return@use
                    while (cursor.moveToNext() && rows.size < limit) {
                        val sender = cursor.getString(addressIdx).orEmpty().trim()
                        val body = cursor.getString(bodyIdx).orEmpty().trim()
                        val ts = normalizeProviderTimestamp(cursor.getLong(dateIdx))
                        val key = "$sender|$ts|$body"
                        if (sender.isNotBlank() && body.isNotBlank() && seenKeys.add(key)) {
                            rows.add(RawSmsRow(sender = sender, body = body, timestamp = ts))
                        }
                    }
                }
            }
        }
        rows.sortedByDescending { it.timestamp }
    }

    /**
     * Synchronous helper for quick small queries or unit tests.
     */
    fun scanDeviceSmsInbox(
        existingSignatures: Set<String>,
        maxMessages: Int = Int.MAX_VALUE,
        minTimestampMillis: Long? = null,
        maxTimestampMillis: Long? = null
    ): List<SmsCandidate> {
        val candidates = mutableListOf<SmsCandidate>()
        val seenSignatures = existingSignatures.toMutableSet()
        val seenBodyTimestamps = mutableMapOf<String, MutableList<Long>>()

        val urisToTry = listOf(
            Telephony.Sms.Inbox.CONTENT_URI,
            Telephony.Sms.CONTENT_URI
        )

        val projection = arrayOf(
            Telephony.Sms.ADDRESS,
            Telephony.Sms.BODY,
            Telephony.Sms.DATE,
            Telephony.Sms.TYPE
        )

        var processedAnyUri = false
        for (uri: Uri in urisToTry) {
            if (processedAnyUri) break
            try {
                val (selection, selectionArgs) = buildTimestampAwareSelection(
                    includeInboxTypeFilter = (uri == Telephony.Sms.CONTENT_URI),
                    minTimestampMillis = minTimestampMillis,
                    maxTimestampMillis = maxTimestampMillis
                )
                context.contentResolver.query(
                    uri,
                    projection,
                    selection,
                    selectionArgs,
                    "${Telephony.Sms.DATE} ASC"
                )?.use { cursor ->
                    val addressIdx = cursor.getColumnIndex(Telephony.Sms.ADDRESS)
                    val bodyIdx = cursor.getColumnIndex(Telephony.Sms.BODY)
                    val dateIdx = cursor.getColumnIndex(Telephony.Sms.DATE)
                    val typeIdx = cursor.getColumnIndex(Telephony.Sms.TYPE)

                    if (addressIdx < 0 || bodyIdx < 0 || dateIdx < 0) return@use
                    if (cursor.count > 0) processedAnyUri = true

                    var count = 0
                    while (cursor.moveToNext() && count < maxMessages) {
                        if (uri == Telephony.Sms.CONTENT_URI && typeIdx >= 0) {
                            val msgType = cursor.getInt(typeIdx)
                            if (msgType != Telephony.Sms.MESSAGE_TYPE_INBOX) continue
                        }

                        val sender = cursor.getString(addressIdx).orEmpty()
                        val body = cursor.getString(bodyIdx).orEmpty()
                        val timestamp = normalizeProviderTimestamp(cursor.getLong(dateIdx))
                        val withinRange = (minTimestampMillis == null || timestamp >= minTimestampMillis) &&
                            (maxTimestampMillis == null || timestamp <= maxTimestampMillis)

                        if (!withinRange || sender.isBlank() || body.isBlank()) continue
                        count++

                        val parsed = BankParserFactory.parseSms(
                            smsBody = body,
                            sender = sender,
                            timestamp = timestamp
                        ) ?: continue

                        val signature = parsed.generateTransactionId()
                        val contentKey = buildSmsContentKey(body, timestamp)
                        val adjacentKeys = buildSmsAdjacentContentKeys(body, timestamp)
                        val normalizedBody = normalizeSmsBody(body)
                        val refPart = parsed.reference.orEmpty().trim().uppercase(Locale.US)
                        val bodyIdentityKey = if (normalizedBody.length >= 15) {
                            "${parsed.type.name}|${String.format(Locale.US, "%.2f", parsed.amount.toDouble())}|$refPart|$normalizedBody"
                        } else {
                            ""
                        }

                        LocalAccountDataStore.cacheSmsMessage(
                            signature = signature,
                            sender = sender,
                            body = body,
                            timestamp = timestamp,
                            persistImmediately = false
                        )
                        if (signature in seenSignatures ||
                            contentKey in seenSignatures ||
                            adjacentKeys.any { it in seenSignatures }
                        ) continue

                        if (bodyIdentityKey.isNotEmpty() &&
                            seenBodyTimestamps[bodyIdentityKey]?.any { abs(timestamp - it) <= SLIDING_DEDUP_WINDOW_MS } == true
                        ) continue

                        seenSignatures.add(signature)
                        seenSignatures.add(contentKey)
                        seenSignatures.addAll(adjacentKeys)
                        if (bodyIdentityKey.isNotEmpty()) {
                            seenBodyTimestamps.getOrPut(bodyIdentityKey) { mutableListOf() }.add(timestamp)
                        }

                        val fallbackCategory = BankParserFactory.inferCategory(parsed)
                        val suggestedAccount = BankParserFactory.formatAccountDisplayName(parsed)
                        val merchantTitle = parsed.merchant?.takeIf { it.isNotBlank() }
                            ?: "${parsed.bankName} ${parsed.type.name.lowercase().replaceFirstChar { it.uppercase() }}"
                        val eval = evaluateAutoLearningForSms(
                            merchantTitle = merchantTitle,
                            parsed = parsed,
                            fallbackCategory = fallbackCategory,
                            accountName = suggestedAccount
                        )

                        candidates.add(
                            SmsCandidate(
                                id = signature,
                                parsed = parsed,
                                suggestedCategory = eval.resolvedCategory,
                                suggestedAccountName = suggestedAccount,
                                suggestedPaymentMode = BankParserFactory.inferPaymentMode(parsed),
                                isSharedByDefault = LocalAccountSessionManager.defaultTransactionsToFamily.value,
                                suggestedExcluded = eval.shouldExclude,
                                appliedRuleId = eval.matchedRule?.id,
                                autoExclusionReason = eval.exclusionReason
                            )
                        )
                    }
                    LocalAccountDataStore.persistSmsRawCache()
                }
                if (candidates.isNotEmpty()) break
            } catch (_: SecurityException) {
            } catch (_: Exception) {
            }
        }

        return candidates.sortedBy { it.parsed.timestamp }
    }

    /**
     * Parses a single SMS message string using Cashiro's `BankParserFactory`.
     */
    fun parseRawSms(
        sender: String,
        body: String,
        timestamp: Long = System.currentTimeMillis(),
        defaultShared: Boolean? = null
    ): SmsCandidate? {
        val parsed = BankParserFactory.parseSms(
            smsBody = body,
            sender = sender,
            timestamp = timestamp
        ) ?: return null

        val signature = parsed.generateTransactionId()
        LocalAccountDataStore.cacheSmsMessage(
            signature = signature,
            sender = sender,
            body = body,
            timestamp = timestamp
        )
        val fallbackCategory = BankParserFactory.inferCategory(parsed)
        val suggestedAccount = BankParserFactory.formatAccountDisplayName(parsed)
        val merchantTitle = parsed.merchant?.takeIf { it.isNotBlank() }
            ?: "${parsed.bankName} ${parsed.type.name.lowercase().replaceFirstChar { it.uppercase() }}"
        val eval = evaluateAutoLearningForSms(
            merchantTitle = merchantTitle,
            parsed = parsed,
            fallbackCategory = fallbackCategory,
            accountName = suggestedAccount
        )
        val isShared = defaultShared ?: LocalAccountSessionManager.defaultTransactionsToFamily.value

        return SmsCandidate(
            id = signature,
            parsed = parsed,
            suggestedCategory = eval.resolvedCategory,
            suggestedAccountName = suggestedAccount,
            suggestedPaymentMode = BankParserFactory.inferPaymentMode(parsed),
            isSharedByDefault = isShared,
            suggestedExcluded = eval.shouldExclude,
            appliedRuleId = eval.matchedRule?.id,
            autoExclusionReason = eval.exclusionReason
        )
    }

    fun evaluateAutoLearningForSmsPreview(
        merchantTitle: String,
        parsed: ParsedTransaction,
        fallbackCategory: String,
        accountName: String
    ): com.example.data.rules.RuleEvaluationResult {
        LocalAccountSessionManager.ensureInitialized(context.applicationContext)
        val rules = LocalAccountSessionManager.learnedMerchantRules.value
        val settings = LocalAccountSessionManager.autoLearningSettings.value
        val accounts = LocalAccountDataStore.getAllCachedAccounts()
        val txType = if (parsed.type == TransactionType.INCOME) "INCOME" else "EXPENSE"
        return AutoLearningEngine.evaluateIncomingTransaction(
            title = merchantTitle,
            type = txType,
            fallbackCategory = fallbackCategory,
            rawSmsBody = parsed.smsBody,
            accountName = accountName,
            rules = rules,
            userAccounts = accounts,
            settings = settings
        )
    }

    private fun evaluateAutoLearningForSms(
        merchantTitle: String,
        parsed: ParsedTransaction,
        fallbackCategory: String,
        accountName: String
    ): com.example.data.rules.RuleEvaluationResult {
        val result = evaluateAutoLearningForSmsPreview(
            merchantTitle = merchantTitle,
            parsed = parsed,
            fallbackCategory = fallbackCategory,
            accountName = accountName
        )
        if ((result.appliedCategoryFromRule || result.appliedExcludeFromRule) && result.matchedRule != null) {
            LocalAccountSessionManager.recordRuleHit(context.applicationContext, result.matchedRule.id)
        }
        return result
    }

    /**
     * Parses a balance-only bank SMS (such as HDFC Bank's daily available/total balance alert).
     */
    fun parseBalanceSms(
        sender: String,
        body: String,
        timestamp: Long = System.currentTimeMillis()
    ): ParsedBalanceUpdate? {
        return BankParserFactory.parseBalanceSms(
            smsBody = body,
            sender = sender,
            timestamp = timestamp
        )
    }

    companion object {
        const val MIN_PARALLEL_THREADS = 5
        const val DEFAULT_PARALLEL_READER_THREADS = 6
        const val DEFAULT_PARALLEL_WRITER_THREADS = 6
        const val DEFAULT_SMS_BATCH_SIZE = 12
        const val SLIDING_DEDUP_WINDOW_MS = 120_000L
        private const val BOUNDARY_GRACE_MS = 90_000L

        fun normalizeProviderTimestamp(rawTs: Long): Long {
            return if (rawTs in 1_000_000_000L..9_999_999_999L) rawTs * 1000L else rawTs
        }

        /**
         * Builds a SQL `WHERE` clause that handles both standard 13-digit millisecond timestamps AND
         * OEM/SIM 10-digit second timestamps so rows stored in seconds are never dropped at SQL level.
         */
        fun buildTimestampAwareSelection(
            includeInboxTypeFilter: Boolean,
            minTimestampMillis: Long?,
            maxTimestampMillis: Long?
        ): Pair<String?, Array<String>?> {
            val clauses = mutableListOf<String>()
            val args = mutableListOf<String>()
            if (includeInboxTypeFilter) {
                clauses.add("${Telephony.Sms.TYPE} = ?")
                args.add(Telephony.Sms.MESSAGE_TYPE_INBOX.toString())
            }
            if (minTimestampMillis != null && maxTimestampMillis != null) {
                val minSec = (minTimestampMillis / 1000L).coerceAtLeast(0L)
                val maxSec = (maxTimestampMillis / 1000L) + 1L
                clauses.add("((${Telephony.Sms.DATE} >= ? AND ${Telephony.Sms.DATE} <= ?) OR (${Telephony.Sms.DATE} >= ? AND ${Telephony.Sms.DATE} <= ?))")
                args.add(minTimestampMillis.toString())
                args.add(maxTimestampMillis.toString())
                args.add(minSec.toString())
                args.add(maxSec.toString())
            } else if (minTimestampMillis != null) {
                val minSec = (minTimestampMillis / 1000L).coerceAtLeast(0L)
                clauses.add("(${Telephony.Sms.DATE} >= ? OR (${Telephony.Sms.DATE} >= ? AND ${Telephony.Sms.DATE} <= 9999999999))")
                args.add(minTimestampMillis.toString())
                args.add(minSec.toString())
            } else if (maxTimestampMillis != null) {
                val maxSec = (maxTimestampMillis / 1000L) + 1L
                clauses.add("(${Telephony.Sms.DATE} <= ? OR (${Telephony.Sms.DATE} >= 1000000000 AND ${Telephony.Sms.DATE} <= ?))")
                args.add(maxTimestampMillis.toString())
                args.add(maxSec.toString())
            }
            val selection = clauses.takeIf { it.isNotEmpty() }?.joinToString(" AND ")
            val selectionArgs = args.takeIf { it.isNotEmpty() }?.toTypedArray()
            return selection to selectionArgs
        }

        fun normalizeSmsBody(body: String): String =
            body.trim().replace(Regex("\\s+"), " ").lowercase(Locale.US)

        private val SYNTHETIC_AUTO_PARSED_REGEX = Regex(
            pattern = "^(?:\\[[^\\]]*\\]\\s*)?auto[-\\s]?parsed\\s+from\\b.*$",
            options = setOf(RegexOption.IGNORE_CASE, RegexOption.DOT_MATCHES_ALL)
        )

        fun isSyntheticAutoParsedText(text: String): Boolean {
            val trimmed = text.trim()
            if (trimmed.isEmpty()) return false
            val withoutLink = trimmed
                .substringBefore("\n[Linked Duplicate:")
                .substringBefore("[Linked Duplicate:")
                .trim()
            return SYNTHETIC_AUTO_PARSED_REGEX.matches(withoutLink)
        }

        fun stripSyntheticAutoParsedNote(notes: String): String {
            if (notes.isBlank()) return ""
            val hasLinkedSuffix = notes.contains("[Linked Duplicate:")
            val linkedSuffix = if (hasLinkedSuffix) {
                "[Linked Duplicate:" + notes.substringAfter("[Linked Duplicate:")
            } else {
                ""
            }
            val basePart = notes
                .substringBefore("\n[Linked Duplicate:")
                .substringBefore("[Linked Duplicate:")
                .trim()
            return if (SYNTHETIC_AUTO_PARSED_REGEX.matches(basePart)) {
                linkedSuffix.trim()
            } else {
                notes
            }
        }

        /**
         * Strips both synthetic `"Auto-parsed from ..."` placeholders and legacy embedded raw SMS
         * strings (`"[SENDER] <smsBody>"`) from the editable `notes` field, since linked SMS
         * messages are already shown in the dedicated Linked SMS section of transaction details.
         */
        fun stripEmbeddedSmsFromNotes(notes: String): String {
            val cleaned = stripSyntheticAutoParsedNote(notes).trim()
            if (cleaned.isEmpty()) return ""
            val hasLinkedSuffix = cleaned.contains("[Linked Duplicate:")
            val linkedSuffix = if (hasLinkedSuffix) {
                "[Linked Duplicate:" + cleaned.substringAfter("[Linked Duplicate:")
            } else {
                ""
            }
            val basePart = cleaned
                .substringBefore("\n[Linked Duplicate:")
                .substringBefore("[Linked Duplicate:")
                .trim()
            val isEmbeddedSms = basePart.startsWith("[") &&
                basePart.contains("] ") &&
                extractRawSmsBodyFromNotes(basePart).isNotBlank()
            return if (isEmbeddedSms) {
                linkedSuffix.trim()
            } else {
                cleaned
            }
        }

        /**
         * Extracts the original raw SMS body from a transaction `notes` field ONLY when it carries
         * an explicit `[SENDER] <rawSmsBody>` prefix from a real SMS message (excluding Cash or
         * legacy `"Auto-parsed from <merchant>"` placeholders), stripping any appended
         * `\n[Linked Duplicate: ...]` metadata suffix.
         */
        fun extractRawSmsBodyFromNotes(notes: String): String {
            val withoutLinkSuffix = notes
                .substringBefore("\n[Linked Duplicate:")
                .substringBefore("[Linked Duplicate:")
                .trim()
            if (!withoutLinkSuffix.startsWith("[") || !withoutLinkSuffix.contains("] ")) {
                return ""
            }
            val sender = withoutLinkSuffix.substringAfter("[").substringBefore("] ").trim()
            val body = withoutLinkSuffix.substringAfter("] ").trim()
            if (sender.isBlank() || sender.equals("Cash", ignoreCase = true) || body.isBlank()) {
                return ""
            }
            if (isSyntheticAutoParsedText(body)) {
                return ""
            }
            return body
        }

        fun buildSmsContentKey(body: String, timestamp: Long): String {
            val cleanBody = normalizeSmsBody(body)
            val window = timestamp / 300_000L
            return "sms_content_${window}_${cleanBody.hashCode()}"
        }

        /**
         * Emits content keys for the current 5-minute window AND any adjacent 5-minute window
         * within ±90 seconds so SMSC vs content-provider arrival timestamps straddling a 5-minute
         * boundary (e.g. 04:59.5 vs 05:01.0) always match as duplicates.
         */
        fun buildSmsAdjacentContentKeys(body: String, timestamp: Long): List<String> {
            val cleanBody = normalizeSmsBody(body)
            if (cleanBody.isBlank()) return emptyList()
            val hash = cleanBody.hashCode()
            val wCenter = timestamp / 300_000L
            val wBefore = (timestamp - BOUNDARY_GRACE_MS).coerceAtLeast(0L) / 300_000L
            val wAfter = (timestamp + BOUNDARY_GRACE_MS) / 300_000L
            return setOf(wBefore, wCenter, wAfter).map { w -> "sms_content_${w}_$hash" }
        }
    }
}
