package com.example.data.currency

import android.content.Context
import android.content.SharedPreferences
import com.example.data.model.FamilyCurrencyOption
import java.math.BigDecimal
import java.math.RoundingMode
import java.net.HttpURLConnection
import java.net.URL
import java.net.URLEncoder
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale
import java.util.TimeZone
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONObject

enum class FxNetworkPreference(val label: String) {
    AUTO("Auto"),
    MASTERCARD("Mastercard"),
    VISA("Visa");

    companion object {
        fun fromRaw(raw: String?): FxNetworkPreference {
            return entries.firstOrNull { it.name.equals(raw?.trim(), ignoreCase = true) } ?: AUTO
        }
    }
}

data class FxConversionResult(
    val originalAmount: Double,
    val originalCurrency: String,
    val convertedAmount: Double,
    val targetCurrency: String,
    val exchangeRate: Double,
    val provider: String,
    val rateDate: String,
    val transactionDateTimeUtc: String,
    val bankFeePercent: Double = 0.0
) {
    fun toNoteSummary(): String {
        val origFmt = String.format(Locale.US, "%.2f", originalAmount)
        val convFmt = String.format(Locale.US, "%.2f", convertedAmount)
        val rateFmt = String.format(Locale.US, "%.4f", exchangeRate)
        val feePart = if (bankFeePercent > 0.0) {
            " • Fee ${String.format(Locale.US, "%.1f", bankFeePercent)}%"
        } else {
            ""
        }
        return "[FX: $originalCurrency $origFmt → $targetCurrency $convFmt • Rate $rateFmt • $provider • $transactionDateTimeUtc$feePart]"
    }

    fun toNotificationSuffix(): String {
        val origFmt = String.format(Locale.US, "%.2f", originalAmount)
        return "From $originalCurrency $origFmt ($provider)"
    }
}

data class FxHttpResponse(
    val statusCode: Int,
    val body: String
)

fun interface FxHttpFetcher {
    fun get(url: String, headers: Map<String, String>): FxHttpResponse
}

/**
 * Converts foreign-currency SMS transactions into the user's selected currency using
 * Mastercard's and Visa's currency conversion calculator endpoints keyed by the exact
 * transaction date & time (UTC).
 *
 * Historical base rates (fee = 0) are cached locally in SharedPreferences by
 * `provider|FROM|TO|YYYY-MM-DD` so repeated scans never re-fetch unchanged dates.
 * No exchange rates are ever fabricated: if both card-network endpoints are unreachable,
 * conversion returns null so callers can keep the original amount and tag it as pending.
 */
object CurrencyConversionService {

    private const val PREFS_NAME = "onefamily_fx_rate_cache"
    private const val CONNECT_TIMEOUT_MS = 3_500
    private const val READ_TIMEOUT_MS = 4_000

    private val defaultHttpFetcher = FxHttpFetcher { urlString, headers ->
        var connection: HttpURLConnection? = null
        try {
            val url = URL(urlString)
            connection = (url.openConnection() as HttpURLConnection).apply {
                requestMethod = "GET"
                connectTimeout = CONNECT_TIMEOUT_MS
                readTimeout = READ_TIMEOUT_MS
                instanceFollowRedirects = true
                headers.forEach { (k, v) -> setRequestProperty(k, v) }
            }
            val code = connection.responseCode
            val stream = if (code in 200..299) connection.inputStream else connection.errorStream
            val body = stream?.bufferedReader()?.use { it.readText() }.orEmpty()
            FxHttpResponse(statusCode = code, body = body)
        } finally {
            connection?.disconnect()
        }
    }

    @Volatile
    private var httpFetcher: FxHttpFetcher = defaultHttpFetcher

    // In-memory rate cache for JVM tests and ultra-fast repeat lookups within the same session.
    private val memoryRateCache = java.util.concurrent.ConcurrentHashMap<String, Pair<Double, String>>()

    internal fun setHttpFetcherForTesting(fetcher: FxHttpFetcher?) {
        httpFetcher = fetcher ?: defaultHttpFetcher
    }

    internal fun clearCachesForTesting(context: Context? = null) {
        memoryRateCache.clear()
        if (context != null) {
            prefs(context).edit().clear().apply()
        }
    }

    private fun prefs(context: Context): SharedPreferences =
        context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)

    /**
     * Resolves a user currency symbol or ISO code (e.g., "₹", "$", "€", "AED", "S$")
     * to its standard 3-letter ISO 4217 code.
     */
    fun resolveIsoCurrencyCode(symbolOrCode: String?): String {
        val raw = symbolOrCode.orEmpty().trim()
        if (raw.isBlank()) return "INR"
        val upper = raw.uppercase(Locale.US).trimEnd('.')

        FamilyCurrencyOption.entries.firstOrNull {
            it.symbol.equals(raw, ignoreCase = true) || it.code.equals(upper, ignoreCase = true)
        }?.let { return it.code }

        return when (upper) {
            "₹", "RS", "INR" -> "INR"
            "$", "US$", "USD" -> "USD"
            "€", "EUR" -> "EUR"
            "£", "GBP" -> "GBP"
            "AED", "DHS" -> "AED"
            "S$", "SGD" -> "SGD"
            "A$", "AUD" -> "AUD"
            "C$", "CAD" -> "CAD"
            "HK$", "HKD" -> "HKD"
            "NZ$", "NZD" -> "NZD"
            "¥", "JPY" -> "JPY"
            "CNY", "RMB" -> "CNY"
            "₩", "KRW" -> "KRW"
            "₱", "PHP" -> "PHP"
            "₫", "VND" -> "VND"
            "฿", "THB" -> "THB"
            "₺", "TRY" -> "TRY"
            else -> if (upper.matches(Regex("^[A-Z]{3}$"))) upper else "INR"
        }
    }

    fun formatUtcIsoDate(timestampMillis: Long): String {
        val fmt = SimpleDateFormat("yyyy-MM-dd", Locale.US)
        fmt.timeZone = TimeZone.getTimeZone("UTC")
        return fmt.format(Date(timestampMillis))
    }

    fun formatUtcSlashDate(timestampMillis: Long): String {
        val fmt = SimpleDateFormat("MM/dd/yyyy", Locale.US)
        fmt.timeZone = TimeZone.getTimeZone("UTC")
        return fmt.format(Date(timestampMillis))
    }

    fun formatUtcDateTimeLabel(timestampMillis: Long): String {
        val fmt = SimpleDateFormat("yyyy-MM-dd HH:mm 'UTC'", Locale.US)
        fmt.timeZone = TimeZone.getTimeZone("UTC")
        return fmt.format(Date(timestampMillis))
    }

    fun buildMastercardUrl(
        fromCurrency: String,
        toCurrency: String,
        amount: Double,
        fxDateIso: String,
        bankFeePercent: Double = 0.0,
        host: String = "www.mastercard.com"
    ): String {
        val amtStr = String.format(Locale.US, "%.2f", amount)
        val feeStr = String.format(Locale.US, "%.2f", bankFeePercent.coerceAtLeast(0.0))
        return "https://$host/settlement/currencyrate/conversion-rate" +
            "?fxDate=${enc(fxDateIso)}" +
            "&transCurr=${enc(fromCurrency)}" +
            "&crdhldBillCurr=${enc(toCurrency)}" +
            "&bankFee=${enc(feeStr)}" +
            "&transAmt=${enc(amtStr)}"
    }

    fun buildVisaUrl(
        fromCurrency: String,
        toCurrency: String,
        amount: Double,
        fxDateSlash: String,
        bankFeePercent: Double = 0.0
    ): String {
        val amtStr = String.format(Locale.US, "%.2f", amount)
        val feeStr = String.format(Locale.US, "%.2f", bankFeePercent.coerceAtLeast(0.0))
        return "https://www.visa.com/cmsapi/fx/rates" +
            "?amount=${enc(amtStr)}" +
            "&fee=${enc(feeStr)}" +
            "&utcConvertedDate=${enc(fxDateSlash)}" +
            "&exchangedate=${enc(fxDateSlash)}" +
            "&fromCurr=${enc(fromCurrency)}" +
            "&toCurr=${enc(toCurrency)}"
    }

    fun resolveProviderOrder(
        smsBody: String,
        preference: FxNetworkPreference
    ): List<String> {
        val lower = smsBody.lowercase(Locale.US)
        return when (preference) {
            FxNetworkPreference.VISA -> listOf("Visa", "Mastercard")
            FxNetworkPreference.MASTERCARD -> listOf("Mastercard", "Visa")
            FxNetworkPreference.AUTO -> {
                when {
                    lower.contains("visa") && !lower.contains("mastercard") -> listOf("Visa", "Mastercard")
                    lower.contains("mastercard") || lower.contains("master card") -> listOf("Mastercard", "Visa")
                    else -> listOf("Mastercard", "Visa")
                }
            }
        }
    }

    /**
     * Converts [amount] in [fromCurrencyRaw] into [targetCurrencyRaw] using the card-network
     * rate published for [transactionTimestampMillis].
     * Returns `null` if currencies match, input is invalid, or neither Visa nor Mastercard responds.
     */
    suspend fun convert(
        context: Context? = null,
        amount: Double,
        fromCurrencyRaw: String,
        targetCurrencyRaw: String,
        transactionTimestampMillis: Long,
        smsBody: String = "",
        preference: FxNetworkPreference = FxNetworkPreference.AUTO,
        bankFeePercent: Double = 0.0
    ): FxConversionResult? = withContext(Dispatchers.IO) {
        if (amount <= 0.0) return@withContext null
        val fromIso = resolveIsoCurrencyCode(fromCurrencyRaw)
        val toIso = resolveIsoCurrencyCode(targetCurrencyRaw)
        if (fromIso.equals(toIso, ignoreCase = true)) return@withContext null

        val safeTs = if (transactionTimestampMillis > 0L) transactionTimestampMillis else System.currentTimeMillis()
        val fee = bankFeePercent.coerceIn(0.0, 15.0)
        val txDateIso = formatUtcIsoDate(safeTs)
        val txDateTimeUtc = formatUtcDateTimeLabel(safeTs)
        val providerOrder = resolveProviderOrder(smsBody, preference)

        for (provider in providerOrder) {
            val cacheKey = "$provider|$fromIso|$toIso|$txDateIso"
            val cached = readCachedRate(context, cacheKey)
            if (cached != null) {
                val (baseRate, cachedRateDate) = cached
                return@withContext buildResult(
                    originalAmount = amount,
                    fromIso = fromIso,
                    toIso = toIso,
                    baseRate = baseRate,
                    provider = provider,
                    rateDate = cachedRateDate,
                    transactionDateTimeUtc = txDateTimeUtc,
                    bankFeePercent = fee
                )
            }

            val fetched = when (provider) {
                "Mastercard" -> fetchMastercardBaseRate(fromIso, toIso, txDateIso)
                "Visa" -> fetchVisaBaseRate(fromIso, toIso, safeTs)
                else -> null
            }

            if (fetched != null && fetched.first > 0.0) {
                writeCachedRate(context, cacheKey, fetched.first, fetched.second)
                return@withContext buildResult(
                    originalAmount = amount,
                    fromIso = fromIso,
                    toIso = toIso,
                    baseRate = fetched.first,
                    provider = provider,
                    rateDate = fetched.second,
                    transactionDateTimeUtc = txDateTimeUtc,
                    bankFeePercent = fee
                )
            }
        }
        null
    }

    fun buildPendingNote(
        originalAmount: Double,
        originalCurrency: String,
        targetCurrency: String,
        transactionTimestampMillis: Long
    ): String {
        val fromIso = resolveIsoCurrencyCode(originalCurrency)
        val toIso = resolveIsoCurrencyCode(targetCurrency)
        val origFmt = String.format(Locale.US, "%.2f", originalAmount)
        val safeTs = if (transactionTimestampMillis > 0L) transactionTimestampMillis else System.currentTimeMillis()
        return "[FX Pending: $fromIso $origFmt → $toIso • rate unavailable • ${formatUtcDateTimeLabel(safeTs)}]"
    }

    /**
     * Enriches an [com.example.data.sms.SmsCandidate] with a Visa/Mastercard conversion when its
     * detected currency differs from the user's selected [targetCurrencySymbol] and auto-conversion
     * is enabled in [com.example.data.local.LocalAccountSessionManager].
     */
    suspend fun enrichCandidateWithFxConversion(
        context: Context?,
        candidate: com.example.data.sms.SmsCandidate,
        targetCurrencySymbol: String
    ): com.example.data.sms.SmsCandidate {
        val parsed = candidate.parsed
        val fromIso = resolveIsoCurrencyCode(parsed.currency)
        val toIso = resolveIsoCurrencyCode(targetCurrencySymbol)
        if (fromIso.equals(toIso, ignoreCase = true)) return candidate
        if (!com.example.data.local.LocalAccountSessionManager.fxAutoConvertEnabled.value) {
            return candidate
        }
        val preference = com.example.data.local.LocalAccountSessionManager.fxNetworkPreference.value
        val feePercent = com.example.data.local.LocalAccountSessionManager.fxBankFeePercent.value

        val result = convert(
            context = context,
            amount = parsed.amount.toDouble(),
            fromCurrencyRaw = fromIso,
            targetCurrencyRaw = toIso,
            transactionTimestampMillis = parsed.timestamp,
            smsBody = parsed.smsBody,
            preference = preference,
            bankFeePercent = feePercent
        )
        return if (result != null) {
            candidate.copy(
                fxConvertedAmount = result.convertedAmount,
                fxNote = result.toNoteSummary(),
                fxTag = "fx-converted",
                fxConversion = result
            )
        } else {
            candidate.copy(
                fxConvertedAmount = null,
                fxNote = buildPendingNote(
                    originalAmount = parsed.amount.toDouble(),
                    originalCurrency = fromIso,
                    targetCurrency = toIso,
                    transactionTimestampMillis = parsed.timestamp
                ),
                fxTag = "fx-pending",
                fxConversion = null
            )
        }
    }

    private fun buildResult(
        originalAmount: Double,
        fromIso: String,
        toIso: String,
        baseRate: Double,
        provider: String,
        rateDate: String,
        transactionDateTimeUtc: String,
        bankFeePercent: Double
    ): FxConversionResult {
        val effectiveRate = baseRate * (1.0 + bankFeePercent / 100.0)
        val converted = BigDecimal.valueOf(originalAmount)
            .multiply(BigDecimal.valueOf(effectiveRate))
            .setScale(2, RoundingMode.HALF_UP)
            .toDouble()
        return FxConversionResult(
            originalAmount = originalAmount,
            originalCurrency = fromIso,
            convertedAmount = converted,
            targetCurrency = toIso,
            exchangeRate = effectiveRate,
            provider = provider,
            rateDate = rateDate,
            transactionDateTimeUtc = transactionDateTimeUtc,
            bankFeePercent = bankFeePercent
        )
    }

    private fun fetchMastercardBaseRate(
        fromIso: String,
        toIso: String,
        txDateIso: String
    ): Pair<Double, String>? {
        val headers = mapOf(
            "User-Agent" to "Mozilla/5.0 (Android; OneFamily FX Client)",
            "Accept" to "application/json",
            "Referer" to "https://www.mastercard.us/en-us/personal/get-support/convert-currency.html"
        )
        val datesToTry = listOf(txDateIso, "0000-00-00")
        val hosts = listOf("www.mastercard.com", "www.mastercard.us")
        for (fxDate in datesToTry) {
            for (host in hosts) {
                val url = buildMastercardUrl(
                    fromCurrency = fromIso,
                    toCurrency = toIso,
                    amount = 1.0,
                    fxDateIso = fxDate,
                    bankFeePercent = 0.0,
                    host = host
                )
                val parsed = runCatching {
                    val response = httpFetcher.get(url, headers)
                    if (response.statusCode in 200..299 && response.body.isNotBlank()) {
                        parseMastercardResponse(response.body, fallbackDate = txDateIso)
                    } else {
                        null
                    }
                }.getOrNull()
                if (parsed != null && parsed.first > 0.0) return parsed
            }
        }
        return null
    }

    internal fun parseMastercardResponse(body: String, fallbackDate: String): Pair<Double, String>? {
        val root = JSONObject(body)
        val data = root.optJSONObject("data") ?: root
        if (data.has("errorCode") && !data.isNull("errorCode")) return null
        val rate = data.optDouble("conversionRate", Double.NaN)
        if (rate.isNaN() || rate <= 0.0) return null
        val rateDate = data.optString("fxDate", "").takeIf { it.isNotBlank() && it != "0000-00-00" }
            ?: fallbackDate
        return rate to rateDate
    }

    private fun fetchVisaBaseRate(
        fromIso: String,
        toIso: String,
        transactionTimestampMillis: Long
    ): Pair<Double, String>? {
        val headers = mapOf(
            "User-Agent" to "Mozilla/5.0 (Android; OneFamily FX Client)",
            "Accept" to "application/json, text/plain, */*",
            "Referer" to "https://usa.visa.com/support/consumer/travel-support/exchange-rate-calculator.html"
        )
        // Try exact transaction UTC date, then up to 2 prior days (handles unfinalized/weekend dates).
        for (dayOffset in 0..2) {
            val cal = Calendar.getInstance(TimeZone.getTimeZone("UTC")).apply {
                timeInMillis = transactionTimestampMillis
                add(Calendar.DAY_OF_YEAR, -dayOffset)
            }
            val slashDate = formatUtcSlashDate(cal.timeInMillis)
            val isoDate = formatUtcIsoDate(cal.timeInMillis)
            val url = buildVisaUrl(
                fromCurrency = fromIso,
                toCurrency = toIso,
                amount = 1.0,
                fxDateSlash = slashDate,
                bankFeePercent = 0.0
            )
            val parsed = runCatching {
                val response = httpFetcher.get(url, headers)
                if (response.statusCode in 200..299 && response.body.isNotBlank()) {
                    parseVisaResponse(response.body, fallbackDate = isoDate)
                } else {
                    null
                }
            }.getOrNull()
            if (parsed != null && parsed.first > 0.0) return parsed
        }
        return null
    }

    internal fun parseVisaResponse(body: String, fallbackDate: String): Pair<Double, String>? {
        val root = JSONObject(body)
        val rawRate = when {
            root.has("fxRateWithAdditionalFee") && !root.isNull("fxRateWithAdditionalFee") ->
                root.optString("fxRateWithAdditionalFee")
            root.has("conversionRate") && !root.isNull("conversionRate") ->
                root.optString("conversionRate")
            root.has("originalValues") && root.optJSONObject("originalValues")?.has("fxRateVisa") == true ->
                root.optJSONObject("originalValues")?.optString("fxRateVisa").orEmpty()
            root.has("convertedAmount") && !root.isNull("convertedAmount") ->
                root.optString("convertedAmount")
            else -> ""
        }.replace(",", "").trim()
        val rate = rawRate.toDoubleOrNull() ?: return null
        if (rate <= 0.0) return null
        val rateDate = root.optString("conversionDate", "").takeIf { it.isNotBlank() } ?: fallbackDate
        return rate to rateDate
    }

    private fun readCachedRate(context: Context?, key: String): Pair<Double, String>? {
        memoryRateCache[key]?.let { return it }
        if (context == null) return null
        val raw = prefs(context).getString(key, null) ?: return null
        val parts = raw.split("|")
        if (parts.size != 2) return null
        val rate = parts[0].toDoubleOrNull() ?: return null
        if (rate <= 0.0) return null
        val pair = rate to parts[1]
        memoryRateCache[key] = pair
        return pair
    }

    private fun writeCachedRate(context: Context?, key: String, rate: Double, rateDate: String) {
        memoryRateCache[key] = rate to rateDate
        if (context != null) {
            prefs(context).edit().putString(key, "$rate|$rateDate").apply()
        }
    }

    private fun enc(value: String): String = URLEncoder.encode(value, "UTF-8")
}
