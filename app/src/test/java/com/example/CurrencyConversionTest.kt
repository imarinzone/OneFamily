package com.example

import android.content.Context
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performScrollToNode
import androidx.test.core.app.ApplicationProvider
import com.example.data.currency.CurrencyConversionService
import com.example.data.currency.FxHttpResponse
import com.example.data.currency.FxNetworkPreference
import com.example.data.export.RulesImportMode
import com.example.data.export.SettingsAndRulesBackupManager
import com.example.data.local.LocalAccountSessionManager
import com.example.data.sms.SmsCandidate
import com.example.ui.screens.CurrencyAndExportSettingsPage
import com.example.ui.theme.OneFamilyTheme
import com.example.ui.viewmodel.SmsSyncPeriodOption
import com.ritesh.parser.core.CompiledPatterns
import com.ritesh.parser.core.ParsedTransaction
import com.ritesh.parser.core.TransactionType
import com.ritesh.parser.core.bank.BankParserFactory
import java.math.BigDecimal
import java.util.Calendar
import java.util.TimeZone
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class CurrencyConversionTest {

    @get:Rule
    val composeTestRule = createComposeRule()

    private lateinit var context: Context

    @Before
    fun setUp() {
        context = ApplicationProvider.getApplicationContext()
        LocalAccountSessionManager.ensureInitialized(context)
        LocalAccountSessionManager.setFxAutoConvertEnabled(context, true)
        LocalAccountSessionManager.setFxNetworkPreference(context, FxNetworkPreference.AUTO)
        LocalAccountSessionManager.setFxBankFeePercent(context, 0.0)
        CurrencyConversionService.clearCachesForTesting(context)
    }

    @After
    fun tearDown() {
        CurrencyConversionService.setHttpFetcherForTesting(null)
        CurrencyConversionService.clearCachesForTesting(context)
        LocalAccountSessionManager.setFxAutoConvertEnabled(context, true)
        LocalAccountSessionManager.setFxNetworkPreference(context, FxNetworkPreference.AUTO)
        LocalAccountSessionManager.setFxBankFeePercent(context, 0.0)
    }

    private fun utcMillis(year: Int, month1Based: Int, day: Int, hour: Int, minute: Int): Long {
        return Calendar.getInstance(TimeZone.getTimeZone("UTC")).apply {
            clear()
            set(year, month1Based - 1, day, hour, minute, 0)
        }.timeInMillis
    }

    @Test
    fun `detects foreign currencies and ignores INR balance clauses`() {
        val cases = listOf(
            "Spent USD 25.00 on HDFC Visa Card xx1234 at OPENAI on 15-Nov-26. Avl Limit Rs. 50,000.00" to (25.0 to "USD"),
            "Your ICICI card xx4321 charged \$19.99 at NETFLIX. Avl Bal INR 1,20,000.00" to (19.99 to "USD"),
            "Paid €45.00 via Axis Mastercard xx9988 at ZARA BERLIN. Avl Limit Rs. 80,000" to (45.0 to "EUR"),
            "Txn of 12.50 GBP made on SBI Card xx5544 at TESCO LONDON. Avl Lmt Rs 40000" to (12.50 to "GBP"),
            "AED 150.00 spent on Kotak Card xx7788 at DUBAI MALL. Avl Bal Rs. 25,000.00" to (150.0 to "AED"),
            "Debited S\$ 30.00 from HDFC Card xx1122 at GRAB SG. Avl Limit Rs. 95,000.00" to (30.0 to "SGD")
        )

        for ((sms, expected) in cases) {
            val extracted = CompiledPatterns.extractAmountAndCurrency(sms)
            assertNotNull("Expected amount+currency for: $sms", extracted)
            assertEquals("Wrong amount for: $sms", expected.first, extracted!!.first.toDouble(), 0.001)
            assertEquals("Wrong currency for: $sms", expected.second, extracted.second)

            val parsed = BankParserFactory.parseSms(sms, "AX-HDFCBK", utcMillis(2026, 11, 15, 10, 30))
            if (parsed != null) {
                assertEquals("Parser currency mismatch for: $sms", expected.second, parsed.currency)
                assertEquals("Parser amount mismatch for: $sms", expected.first, parsed.amount.toDouble(), 0.001)
            }
        }
    }

    @Test
    fun `queries Mastercard with UTC date, applies bank fee, and caches base rate`() = runBlocking {
        val txTs = utcMillis(2026, 11, 15, 23, 45)
        val requestedUrls = mutableListOf<String>()

        CurrencyConversionService.setHttpFetcherForTesting { url, _ ->
            requestedUrls.add(url)
            FxHttpResponse(
                statusCode = 200,
                body = """{"data":{"conversionRate":84.14,"fxDate":"2026-11-15","transCurr":"USD","crdhldBillCurr":"INR"}}"""
            )
        }

        val first = CurrencyConversionService.convert(
            context = context,
            amount = 25.0,
            fromCurrencyRaw = "USD",
            targetCurrencyRaw = "₹",
            transactionTimestampMillis = txTs,
            smsBody = "Spent USD 25.00 on Mastercard xx1234 at OPENAI",
            preference = FxNetworkPreference.AUTO,
            bankFeePercent = 2.0
        )

        assertNotNull(first)
        assertEquals("Mastercard", first!!.provider)
        assertEquals("USD", first.originalCurrency)
        assertEquals("INR", first.targetCurrency)
        assertEquals("2026-11-15 23:45 UTC", first.transactionDateTimeUtc)
        // 25 * 84.14 * 1.02 = 2145.57
        assertEquals(2145.57, first.convertedAmount, 0.001)
        assertEquals(1, requestedUrls.size)
        assertTrue(requestedUrls.first().contains("fxDate=2026-11-15"))
        assertTrue(requestedUrls.first().contains("transCurr=USD"))
        assertTrue(requestedUrls.first().contains("crdhldBillCurr=INR"))
        assertTrue(requestedUrls.first().contains("bankFee=0.00"))

        // Second lookup on the same date/pair with a DIFFERENT bank fee reuses cache (no extra HTTP call)
        val cachedSecond = CurrencyConversionService.convert(
            context = context,
            amount = 10.0,
            fromCurrencyRaw = "USD",
            targetCurrencyRaw = "INR",
            transactionTimestampMillis = txTs,
            smsBody = "Spent USD 10.00 on Mastercard xx1234",
            preference = FxNetworkPreference.AUTO,
            bankFeePercent = 0.0
        )
        assertNotNull(cachedSecond)
        assertEquals(841.40, cachedSecond!!.convertedAmount, 0.001)
        assertEquals("Expected cached rate to avoid extra network call", 1, requestedUrls.size)
    }

    @Test
    fun `auto prefers Visa for Visa SMS and falls back to Mastercard when Visa fails`() = runBlocking {
        val txTs = utcMillis(2026, 12, 2, 14, 10)
        val requestedUrls = mutableListOf<String>()

        CurrencyConversionService.setHttpFetcherForTesting { url, _ ->
            requestedUrls.add(url)
            if (url.contains("visa.com")) {
                FxHttpResponse(
                    statusCode = 200,
                    body = """{"fxRateWithAdditionalFee":"90.25","conversionDate":"2026-12-02"}"""
                )
            } else {
                FxHttpResponse(statusCode = 500, body = "")
            }
        }

        val visaResult = CurrencyConversionService.convert(
            context = context,
            amount = 10.0,
            fromCurrencyRaw = "€",
            targetCurrencyRaw = "₹",
            transactionTimestampMillis = txTs,
            smsBody = "EUR 10.00 spent on HDFC Visa card xx5678",
            preference = FxNetworkPreference.AUTO
        )
        assertNotNull(visaResult)
        assertEquals("Visa", visaResult!!.provider)
        assertEquals(902.50, visaResult.convertedAmount, 0.001)
        assertTrue(requestedUrls.first().contains("visa.com/cmsapi/fx/rates"))
        assertTrue(requestedUrls.first().contains("utcConvertedDate=12%2F02%2F2026"))
        assertTrue(requestedUrls.first().contains("exchangedate=12%2F02%2F2026"))
        assertTrue(requestedUrls.first().contains("fromCurr=EUR"))
        assertTrue(requestedUrls.first().contains("toCurr=INR"))

        // Now simulate Visa failing and verify fallback to Mastercard
        CurrencyConversionService.clearCachesForTesting(context)
        val fallbackUrls = mutableListOf<String>()
        CurrencyConversionService.setHttpFetcherForTesting { url, _ ->
            fallbackUrls.add(url)
            if (url.contains("visa.com")) {
                FxHttpResponse(statusCode = 403, body = "forbidden")
            } else {
                FxHttpResponse(statusCode = 200, body = """{"data":{"conversionRate":90.50,"fxDate":"2026-12-02"}}""")
            }
        }

        val fallbackResult = CurrencyConversionService.convert(
            context = context,
            amount = 10.0,
            fromCurrencyRaw = "EUR",
            targetCurrencyRaw = "INR",
            transactionTimestampMillis = txTs,
            smsBody = "EUR 10.00 spent on Visa card xx5678",
            preference = FxNetworkPreference.VISA
        )
        assertNotNull(fallbackResult)
        assertEquals("Mastercard", fallbackResult!!.provider)
        assertEquals(905.00, fallbackResult.convertedAmount, 0.001)
        assertTrue(fallbackUrls.any { it.contains("visa.com") })
        assertTrue(fallbackUrls.any { it.contains("mastercard.com") })
    }

    @Test
    fun `offline failure returns null and tags candidate as fx-pending without fabricating rate`() = runBlocking {
        CurrencyConversionService.setHttpFetcherForTesting { _, _ ->
            FxHttpResponse(statusCode = 503, body = "unavailable")
        }

        val parsed = ParsedTransaction(
            amount = BigDecimal("19.99"),
            type = TransactionType.EXPENSE,
            merchant = "OPENAI",
            reference = "REF1",
            accountNumber = "1234",
            balance = null,
            smsBody = "USD 19.99 spent on Visa xx1234 at OPENAI",
            sender = "HDFCBK",
            timestamp = utcMillis(2026, 12, 22, 15, 44),
            bankName = "HDFC Bank",
            currency = "USD"
        )
        val candidate = SmsCandidate(
            id = "fx_test_1",
            parsed = parsed,
            suggestedCategory = "Shopping",
            suggestedAccountName = "HDFC Bank",
            suggestedPaymentMode = "Credit Card"
        )

        val enriched = CurrencyConversionService.enrichCandidateWithFxConversion(
            context = context,
            candidate = candidate,
            targetCurrencySymbol = "₹"
        )

        assertNull(enriched.fxConvertedAmount)
        assertEquals(19.99, enriched.effectiveAmount(), 0.001)
        assertEquals("fx-pending", enriched.fxTag)
        assertTrue(enriched.effectiveNotes().contains("FX Pending"))
        assertTrue(enriched.effectiveNotes().contains("2026-12-22 15:44 UTC"))
    }

    @Test
    fun `settings backup round-trip preserves FX preferences`() {
        LocalAccountSessionManager.setFxAutoConvertEnabled(context, false)
        LocalAccountSessionManager.setFxNetworkPreference(context, FxNetworkPreference.VISA)
        LocalAccountSessionManager.setFxBankFeePercent(context, 3.5)

        val payload = SettingsAndRulesBackupManager.captureCurrentBackup(
            context = context,
            preferredCurrency = "₹",
            smsSyncPeriodOption = SmsSyncPeriodOption.ALL_TIME,
            smsSyncCustomRange = null
        )
        assertFalse(payload.fxAutoConvertEnabled)
        assertEquals("VISA", payload.fxNetworkPreference)
        assertEquals(3.5, payload.fxBankFeePercent, 0.001)

        val json = SettingsAndRulesBackupManager.encodeToJson(payload)
        val decoded = SettingsAndRulesBackupManager.decodeFromJson(json).getOrThrow()
        assertFalse(decoded.fxAutoConvertEnabled)
        assertEquals("VISA", decoded.fxNetworkPreference)
        assertEquals(3.5, decoded.fxBankFeePercent, 0.001)

        // Reset and restore from backup
        LocalAccountSessionManager.setFxAutoConvertEnabled(context, true)
        LocalAccountSessionManager.setFxNetworkPreference(context, FxNetworkPreference.MASTERCARD)
        LocalAccountSessionManager.setFxBankFeePercent(context, 0.0)

        SettingsAndRulesBackupManager.applyBackupToDevice(
            context = context,
            payload = decoded,
            mode = RulesImportMode.MERGE
        )

        assertFalse(LocalAccountSessionManager.fxAutoConvertEnabled.value)
        assertEquals(FxNetworkPreference.VISA, LocalAccountSessionManager.fxNetworkPreference.value)
        assertEquals(3.5, LocalAccountSessionManager.fxBankFeePercent.value, 0.001)
    }

    @Test
    fun `CurrencyAndExportSettingsPage displays and updates FX controls`() {
        composeTestRule.setContent {
            OneFamilyTheme {
                CurrencyAndExportSettingsPage(
                    currency = "₹",
                    onUpdatePreferredCurrency = {},
                    onExportCsvClick = {},
                    onFullDataExportClick = {},
                    onSettingsBackupClick = {},
                    onBackClick = {}
                )
            }
        }
        composeTestRule.waitForIdle()

        composeTestRule.onNodeWithTag("household_tab_list")
            .performScrollToNode(hasTestTag("fx_conversion_settings_card"))
        composeTestRule.onNodeWithTag("fx_conversion_settings_card").assertIsDisplayed()
        composeTestRule.onNodeWithTag("fx_network_chip_visa").performScrollTo().assertIsDisplayed().performClick()
        composeTestRule.onNodeWithTag("fx_fee_chip_2").performScrollTo().assertIsDisplayed().performClick()
        composeTestRule.waitForIdle()

        assertEquals(FxNetworkPreference.VISA, LocalAccountSessionManager.fxNetworkPreference.value)
        assertEquals(2.0, LocalAccountSessionManager.fxBankFeePercent.value, 0.001)

        composeTestRule.onNodeWithTag("fx_auto_convert_switch").performScrollTo().performClick()
        composeTestRule.waitForIdle()
        assertFalse(LocalAccountSessionManager.fxAutoConvertEnabled.value)
    }
}
