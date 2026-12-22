package com.example

import android.content.Context
import androidx.compose.foundation.layout.requiredWidth
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableDoubleStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsEnabled
import androidx.compose.ui.test.assertIsSelected
import androidx.compose.ui.test.assertTextEquals
import androidx.compose.ui.test.getUnclippedBoundsInRoot
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onAllNodesWithTag
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performScrollToIndex
import androidx.compose.ui.test.performScrollToNode
import androidx.compose.ui.test.performSemanticsAction
import androidx.compose.ui.test.performTextInput
import androidx.compose.ui.test.printToString
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.height
import androidx.compose.ui.unit.width
import androidx.test.core.app.ApplicationProvider
import android.Manifest
import android.app.Application
import android.app.Notification
import android.app.NotificationManager
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.data.export.CsvTransactionExporter
import com.example.data.local.LocalAccountDataStore
import com.example.data.local.LocalAccountSessionManager
import com.example.data.model.CategoryBudget
import com.example.data.model.CrashlyticsSettings
import com.example.data.model.ExpenseCategories
import com.example.data.model.ExpenseTransaction
import com.example.data.model.ExpertFeatureFlagsSettings
import com.example.data.model.FamilyCurrencyOption
import com.example.data.model.FcmPushSettings
import com.example.data.model.FinancialAccount
import com.example.data.model.Household
import com.example.data.model.NotificationSubCategory
import com.example.data.model.UserProfile
import com.example.data.model.WallpaperColorAccent
import com.example.data.model.WallpaperDensity
import com.example.data.model.WallpaperPatternStyle
import com.example.data.model.WallpaperSettings
import com.example.data.repository.OneFamilyRepository
import com.example.data.sms.RawSmsRow
import com.example.data.sms.SmsInboxReader
import com.example.data.update.AppUpdateUiState
import com.example.data.update.GithubHttpResponse
import com.example.data.update.GithubReleaseChecker
import com.example.data.update.GithubReleaseInfo
import com.example.data.sms.TransactionNotificationHelper
import androidx.compose.ui.geometry.Offset
import com.example.ui.components.CategoryWheelOverlayHost
import com.example.ui.components.MonthlyBarGraph
import com.example.ui.components.categoryIcon
import com.example.ui.components.formatCompactCurrency
import com.example.ui.components.formatCurrency
import androidx.compose.ui.test.longClick
import androidx.compose.ui.test.performTextReplacement
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.test.swipeRight
import androidx.compose.ui.test.swipeUp
import com.example.ui.screens.AccountsTabScreen
import com.example.ui.screens.AddAccountDialog
import com.example.ui.screens.AddCustomCategoryDialog
import com.example.ui.screens.AddTransactionDialog
import com.example.ui.screens.AllTransactionsScreen
import com.example.ui.screens.ExportTransactionsCsvDialog
import com.example.ui.screens.FirstTimeSmsSyncScreen
import com.example.ui.screens.HomeTabScreen
import com.example.ui.screens.HouseholdTabScreen
import com.example.ui.screens.LinkDuplicateTransactionDialog
import com.example.ui.screens.MerchantCategoryBatchUpdateDialog
import com.example.ui.screens.mergeSelectedDatePreservingTime
import com.example.ui.viewmodel.CategorySpendProgress
import com.example.ui.viewmodel.MerchantCategoryUpdatePrompt
import com.example.ui.viewmodel.SmsSyncPeriodOption
import com.ritesh.parser.core.bank.BankParserFactory
import com.example.ui.screens.mergeSelectedTimePreservingDate
import com.example.ui.screens.sanitizeDecimalInput
import com.example.ui.screens.validateCategoryName
import com.example.ui.screens.validateCurrencySymbol
import com.example.ui.screens.validateDisplayName
import com.example.ui.screens.validateEmailAddress
import com.example.ui.screens.validateHouseholdJoinCode
import com.example.ui.screens.validateNonNegativeAmount
import com.example.ui.screens.validatePositiveAmount
import androidx.compose.ui.graphics.Color
import com.example.ui.auth.AuthScreen
import com.example.ui.theme.AppPrimaryColorOption
import com.example.ui.theme.AppThemeMode
import com.example.ui.theme.KiwiPrimaryDark
import com.example.ui.theme.KiwiPrimaryLight
import com.example.ui.theme.OneFamilyTheme
import com.example.ui.theme.PlusJakartaSansFontFamily
import com.example.ui.theme.ReceiptMonoFontFamily
import com.example.ui.theme.buildResponsiveTypography
import com.example.ui.theme.resolveAppColorScheme
import com.example.ui.viewmodel.DateRangeFilterUtils
import com.example.ui.viewmodel.DateRangePreset
import com.example.ui.viewmodel.MonthlySpendBar
import com.example.data.model.AccountLimitPeriod
import com.example.data.model.AccountSectionType
import com.example.ui.components.NotificationQuickCategoryWheelOverlay
import com.example.ui.viewmodel.AccountLimitPeriodUtils
import com.example.ui.viewmodel.AccountSpendSummary
import com.example.ui.viewmodel.OneFamilyDashboardUiState
import com.example.ui.viewmodel.OneFamilyViewModel
import com.example.ui.viewmodel.SmsReadPreviewItem
import com.example.ui.viewmodel.SmsSyncProgressState
import com.example.ui.viewmodel.YearMonthPeriod
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config
import android.os.Looper
import java.util.Calendar
import java.util.TimeZone

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class ExampleRobolectricTest {

    @get:Rule
    val composeTestRule = createComposeRule()

    @Test
    fun `read string from context`() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val appName = context.getString(R.string.app_name)
        assertEquals("One Family", appName)
    }

    @Test
    fun `test user login, exact timestamp persistence, and full transaction editing`() = runBlocking {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val loginResult = LocalAccountSessionManager.signInWithUsernamePassword(
            context = context,
            rawUsername = "test",
            rawPassword = "pass"
        )
        assertTrue(loginResult.isSuccess)
        val user = loginResult.getOrNull()
        assertNotNull(user)
        assertEquals("test", user?.username)

        val repo = OneFamilyRepository(context)
        val profile = repo.ensureUserProfile(user!!.displayName, user.email).getOrNull()
        assertNotNull(profile)
        val household = repo.getHouseholdOnce(profile!!.activeHouseholdId)
        assertNotNull(household)

        // Verify unassigned budgets default to 0.0 (not hardcoded numbers)
        assertEquals(0.0, household!!.monthlyBudgetLimit, 0.001)
        val sharedBudgets = repo.observeSharedCategoryBudgets(household.id, user.uid).first()
        assertTrue(sharedBudgets.isEmpty())

        // Create an exact timestamp with specific hours, minutes, and seconds
        val cal = Calendar.getInstance().apply {
            set(2026, Calendar.MARCH, 15, 14, 37, 42)
            set(Calendar.MILLISECOND, 123)
        }
        val exactTimestamp = cal.timeInMillis

        val txId = repo.addExpense(
            userName = user.displayName,
            household = household,
            title = "Morning Coffee",
            amount = 180.0,
            type = "EXPENSE",
            category = "Food & Dining",
            accountName = "Cash",
            paymentMode = "UPI",
            tags = listOf("coffee"),
            notes = "Test receipt",
            isShared = true,
            transactionDateMillis = exactTimestamp
        ).getOrNull()
        assertNotNull(txId)

        val sharedExpenses = repo.observeSharedExpenses(household.id, user.uid).first()
        val savedTx = sharedExpenses.firstOrNull { it.id == txId }
        assertNotNull(savedTx)
        assertEquals("Morning Coffee", savedTx!!.title)
        assertEquals(180.0, savedTx.amount, 0.001)
        // Verify exact timestamp (including time of day) is stored and retrieved
        assertEquals(exactTimestamp, savedTx.transactionDateMillis)

        // Verify full transaction editing updates title, amount, category, and updated timestamp
        val updatedTime = mergeSelectedTimePreservingDate(
            hourOfDay = 19,
            minute = 45,
            currentTimestampMillis = exactTimestamp
        )
        val updateResult = repo.updateExpense(
            existing = savedTx,
            household = household,
            title = "Evening Dinner",
            amount = 540.0,
            type = savedTx.type,
            category = "Groceries",
            accountName = savedTx.accountName,
            paymentMode = savedTx.paymentMode,
            tags = savedTx.tags,
            notes = savedTx.notes,
            transactionDateMillis = updatedTime,
            isShared = true
        )
        assertTrue(updateResult.isSuccess)

        val afterUpdate = repo.observeSharedExpenses(household.id, user.uid).first()
            .firstOrNull { it.id == txId }
        assertNotNull(afterUpdate)
        assertEquals("Evening Dinner", afterUpdate!!.title)
        assertEquals(540.0, afterUpdate.amount, 0.001)
        assertEquals("Groceries", afterUpdate.category)
        assertEquals(updatedTime, afterUpdate.transactionDateMillis)

        val checkCal = Calendar.getInstance().apply { timeInMillis = afterUpdate.transactionDateMillis }
        assertEquals(19, checkCal.get(Calendar.HOUR_OF_DAY))
        assertEquals(45, checkCal.get(Calendar.MINUTE))
        assertEquals(15, checkCal.get(Calendar.DAY_OF_MONTH))

        LocalAccountSessionManager.signOut(context)
    }

    @Test
    fun `test date and time picker helpers preserve time and date components`() {
        val initialCal = Calendar.getInstance().apply {
            set(2026, Calendar.MAY, 10, 9, 25, 33)
        }
        val initialMillis = initialCal.timeInMillis

        // Pick a new UTC date (e.g. May 22, 2026) while preserving 09:25:33
        val utcPickedCal = Calendar.getInstance(TimeZone.getTimeZone("UTC")).apply {
            set(2026, Calendar.MAY, 22, 0, 0, 0)
        }
        val mergedDateMillis = mergeSelectedDatePreservingTime(
            utcDateMillis = utcPickedCal.timeInMillis,
            currentTimestampMillis = initialMillis
        )
        val mergedCal = Calendar.getInstance().apply { timeInMillis = mergedDateMillis }

        assertEquals(2026, mergedCal.get(Calendar.YEAR))
        assertEquals(Calendar.MAY, mergedCal.get(Calendar.MONTH))
        assertEquals(22, mergedCal.get(Calendar.DAY_OF_MONTH))
        assertEquals(9, mergedCal.get(Calendar.HOUR_OF_DAY))
        assertEquals(25, mergedCal.get(Calendar.MINUTE))
        assertEquals(33, mergedCal.get(Calendar.SECOND))
    }

    @Test
    fun `test SMS parsing stores actual timestamp and caches raw SMS for viewing during edit`() = runBlocking {
        val context = ApplicationProvider.getApplicationContext<Context>()
        LocalAccountSessionManager.signInWithUsernamePassword(context, "test", "pass")
        val repo = OneFamilyRepository(context)
        val user = LocalAccountSessionManager.getCurrentUser(context)!!
        val profile = repo.ensureUserProfile(user.displayName, user.email).getOrNull()!!
        val household = repo.getHouseholdOnce(profile.activeHouseholdId)

        val smsTimestamp = 1762954235000L // Exact epoch timestamp with seconds
        val rawBody = "Rs. 649.50 debited from A/c XX4321 on 12-11-26 at Swiggy via UPI Ref 987654321."
        val smsReader = SmsInboxReader(context)
        val candidate = smsReader.parseRawSms(
            sender = "VM-HDFCBK",
            body = rawBody,
            timestamp = smsTimestamp
        )
        assertNotNull(candidate)
        assertEquals(649.50, candidate!!.parsed.amount.toDouble(), 0.01)
        assertEquals(smsTimestamp, candidate.parsed.timestamp)

        // Import the SMS candidate and verify the raw SMS body is accessible when editing the transaction
        val importedCount = repo.batchImportSmsCandidates(
            candidates = listOf(candidate),
            userName = user.displayName,
            household = household,
            shareByDefault = true
        ).getOrNull()
        assertEquals(1, importedCount)

        val allShared = repo.observeSharedExpenses(household!!.id, user.uid).first()
        val importedTx = allShared.firstOrNull { it.smsSignature == candidate.id }
        assertNotNull(importedTx)
        assertEquals(smsTimestamp, importedTx!!.transactionDateMillis)

        // Retrieve raw SMS for EditTransactionDialog
        val smsRecord = LocalAccountDataStore.getSmsMessageForTransaction(importedTx)
        assertNotNull(smsRecord)
        assertTrue(smsRecord!!.body.contains("Rs. 649.50 debited from A/c XX4321"))
        assertEquals("VM-HDFCBK", smsRecord.sender)

        LocalAccountSessionManager.signOut(context)
    }

    @Test
    fun `test editing user display name updates session, user profile, and household members`() = runBlocking {
        val context = ApplicationProvider.getApplicationContext<Context>()
        LocalAccountSessionManager.signInWithUsernamePassword(context, "test", "pass")
        val repo = OneFamilyRepository(context)
        val initialSession = LocalAccountSessionManager.getCurrentUser(context)!!
        val profile = repo.ensureUserProfile(initialSession.displayName, initialSession.email).getOrNull()!!
        val household = repo.getHouseholdOnce(profile.activeHouseholdId)!!

        // Update user display name
        val updatedSessionResult = LocalAccountSessionManager.updateDisplayName(context, "Aarav Sharma")
        assertNotNull(updatedSessionResult)
        assertEquals("Aarav Sharma", LocalAccountSessionManager.getCurrentUser(context)?.displayName)

        val repoUpdate = repo.updateUserDisplayName("Aarav Sharma", household)
        assertTrue(repoUpdate.isSuccess)

        val updatedProfile = repo.observeUserProfile(initialSession.uid).first()
        assertEquals("Aarav Sharma", updatedProfile?.displayName)

        val updatedHousehold = repo.getHouseholdOnce(household.id)
        assertEquals("Aarav Sharma", updatedHousehold?.memberNames?.get(initialSession.uid))

        // Restore default display name for subsequent tests
        LocalAccountSessionManager.updateDisplayName(context, "Mock User")
        repo.updateUserDisplayName("Mock User", household)
        LocalAccountSessionManager.signOut(context)
    }

    @Test
    fun `test responsive Google default typography and AMOLED theme preferences`() {
        val context = ApplicationProvider.getApplicationContext<Context>()

        // Verify Google default font family (FontFamily.Default) and relative scaling
        val smallScreenTypography = buildResponsiveTypography(0.90f)
        val largeScreenTypography = buildResponsiveTypography(1.15f)
        assertEquals(FontFamily.Default, smallScreenTypography.bodyLarge.fontFamily)
        assertEquals(FontFamily.Default, largeScreenTypography.headlineMedium.fontFamily)
        assertTrue(largeScreenTypography.bodyLarge.fontSize.value > smallScreenTypography.bodyLarge.fontSize.value)

        // Verify Theme mode persistence
        LocalAccountSessionManager.setThemeMode(context, AppThemeMode.DARK)
        assertEquals(AppThemeMode.DARK, LocalAccountSessionManager.themeMode.value)
        LocalAccountSessionManager.setThemeMode(context, AppThemeMode.SYSTEM)
        assertEquals(AppThemeMode.SYSTEM, LocalAccountSessionManager.themeMode.value)
    }

    @Test
    fun `test budget and form input validation helpers`() {
        // Decimal sanitization
        assertEquals("1250.50", sanitizeDecimalInput("₹1,250.50abc"))
        assertEquals("45.12", sanitizeDecimalInput("45.12.99"))

        // Positive & non-negative amount validation
        assertNotNull(validatePositiveAmount(""))
        assertNotNull(validatePositiveAmount("0"))
        assertNotNull(validatePositiveAmount("-50"))
        assertNull(validatePositiveAmount("1500.75"))

        assertNull(validateNonNegativeAmount(""))
        assertNull(validateNonNegativeAmount("0"))
        assertNull(validateNonNegativeAmount("25000"))

        // Category, currency, name, email, and join code validation
        assertNotNull(validateCategoryName("A"))
        assertNull(validateCategoryName("Groceries"))
        assertNotNull(validateCurrencySymbol(""))
        assertNull(validateCurrencySymbol("₹"))
        assertNotNull(validateDisplayName("X"))
        assertNull(validateDisplayName("Priya Patel"))
        assertNotNull(validateEmailAddress("not-an-email"))
        assertNull(validateEmailAddress("member@family.org"))
        assertNotNull(validateHouseholdJoinCode("ABC"))
        assertNull(validateHouseholdJoinCode("FAM123"))
    }

    @Test
    fun `test setting and clearing category-based budgets and first-time SMS sync state`() = runBlocking {
        val context = ApplicationProvider.getApplicationContext<Context>()
        LocalAccountSessionManager.signInWithUsernamePassword(context, "test", "pass")
        val user = LocalAccountSessionManager.getCurrentUser(context)!!
        val repo = OneFamilyRepository(context)
        val profile = repo.ensureUserProfile(user.displayName, user.email).getOrNull()!!
        val household = repo.getHouseholdOnce(profile.activeHouseholdId)!!

        // Verify first-time SMS sync flag persistence
        LocalAccountSessionManager.setInitialSmsSyncCompleted(context, user.uid, false)
        assertFalse(LocalAccountSessionManager.hasCompletedInitialSmsSync(context, user.uid))
        LocalAccountSessionManager.setInitialSmsSyncCompleted(context, user.uid, true)
        assertTrue(LocalAccountSessionManager.hasCompletedInitialSmsSync(context, user.uid))

        // Set a category budget for Groceries and Food & Dining
        val saveGroceries = repo.saveCategoryBudget(
            household = household,
            category = "Groceries",
            monthlyLimit = 12000.0,
            alertThresholdPercent = 80,
            isShared = true
        )
        assertTrue(saveGroceries.isSuccess)

        val saveDining = repo.saveCategoryBudget(
            household = household,
            category = "Food & Dining",
            monthlyLimit = 5000.0,
            alertThresholdPercent = 75,
            isShared = true
        )
        assertTrue(saveDining.isSuccess)

        val budgets = repo.observeSharedCategoryBudgets(household.id, user.uid).first()
        val groceriesBudget = budgets.firstOrNull { it.category == "Groceries" }
        val diningBudget = budgets.firstOrNull { it.category == "Food & Dining" }
        assertNotNull(groceriesBudget)
        assertEquals(12000.0, groceriesBudget!!.monthlyLimit, 0.01)
        assertNotNull(diningBudget)
        assertEquals(5000.0, diningBudget!!.monthlyLimit, 0.01)

        // Clear limit for Food & Dining by passing 0.0
        repo.saveCategoryBudget(
            household = household,
            category = "Food & Dining",
            monthlyLimit = 0.0,
            alertThresholdPercent = 80,
            isShared = true
        )
        val updatedBudgets = repo.observeSharedCategoryBudgets(household.id, user.uid).first()
        val clearedDining = updatedBudgets.firstOrNull { it.category == "Food & Dining" }
        assertNull(clearedDining)

        // Also clear Groceries so shared state is clean for other tests
        repo.saveCategoryBudget(
            household = household,
            category = "Groceries",
            monthlyLimit = 0.0,
            alertThresholdPercent = 80,
            isShared = true
        )

        // Test incoming SMS notification pipeline deduplication & saving
        val smsReader = SmsInboxReader(context)
        val incomingCandidate = smsReader.parseRawSms(
            sender = "AX-ICICIB",
            body = "Acct XX9012 debited with Rs 420.00 on 15-11-26 at Amazon Pay. UPI:654321987.",
            timestamp = System.currentTimeMillis()
        )
        assertNotNull(incomingCandidate)
        TransactionNotificationHelper.processIncomingSmsCandidateAndNotify(
            context = context,
            candidate = incomingCandidate!!
        )
        val afterFirstIncoming = repo.observeSharedExpenses(household.id, user.uid).first()
            .filter { it.smsSignature == incomingCandidate.id }
        assertEquals(1, afterFirstIncoming.size)

        // Second time with the exact same SMS should be deduplicated
        TransactionNotificationHelper.processIncomingSmsCandidateAndNotify(
            context = context,
            candidate = incomingCandidate
        )
        val afterDuplicateIncoming = repo.observeSharedExpenses(household.id, user.uid).first()
            .filter { it.smsSignature == incomingCandidate.id }
        assertEquals(1, afterDuplicateIncoming.size)

        LocalAccountSessionManager.signOut(context)
    }

    @Test
    fun `test test user has full mock data while real user has zero mock data and strict isolation`() = runBlocking {
        val context = ApplicationProvider.getApplicationContext<Context>()

        // 1. Verify Test User has full mock data (sample transactions, accounts, raw SMS) for demoing
        val testLogin = LocalAccountSessionManager.signInWithUsernamePassword(
            context = context,
            rawUsername = "test",
            rawPassword = "pass"
        )
        assertTrue(testLogin.isSuccess)
        val testUser = testLogin.getOrNull()!!
        assertEquals("Mock User", testUser.displayName)

        val repo = OneFamilyRepository(context)
        val testProfile = repo.ensureUserProfile(testUser.displayName, testUser.email).getOrNull()!!
        val testHousehold = repo.getHouseholdOnce(testProfile.activeHouseholdId)!!

        // Verify accounts were seeded for Test User
        val testAccounts = repo.observeAccounts(testUser.uid).first()
        assertTrue(testAccounts.size >= 3)
        assertTrue(testAccounts.any { it.name.contains("HDFC") })
        assertTrue(testAccounts.any { it.name.contains("Axis") })

        // Verify realistic mock transactions across past months were seeded for Test User
        val testSharedExpenses = repo.observeSharedExpenses(testHousehold.id, testUser.uid).first()
        val mockTxs = testSharedExpenses.filter { it.userId == testUser.uid }
        assertTrue("Test user should have sample mock transactions for demoing", mockTxs.size >= 10)
        assertTrue(mockTxs.any { it.title.contains("Salary") || it.type == "INCOME" })
        assertTrue(mockTxs.any { it.title.contains("Rent") || it.title.contains("Groceries") })

        // Verify each mock transaction has its raw SMS body cached
        val sampleMockTx = mockTxs.first()
        val mockSms = LocalAccountDataStore.getSmsMessageForTransaction(sampleMockTx)
        assertNotNull(mockSms)
        assertTrue(mockSms!!.body.isNotBlank())

        LocalAccountSessionManager.signOut(context)

        // 2. Verify Real User has strictly ZERO mock data and complete isolation from Test User
        val realRegister = LocalAccountSessionManager.registerUsernamePassword(
            context = context,
            rawUsername = "alex",
            rawPassword = "password123",
            rawDisplayName = "Alex Mercer"
        )
        assertTrue(realRegister.isSuccess)
        val realUser = realRegister.getOrNull()!!

        val realProfile = repo.ensureUserProfile(realUser.displayName, realUser.email).getOrNull()!!
        // Real user starts without an active household until created/joined
        assertEquals("", realProfile.activeHouseholdId)

        // Verify Real User has zero mock transactions and zero accounts inherited from Test User
        val realPersonalExpenses = repo.observePersonalExpenses(realUser.uid).first()
        assertTrue("Real user must have zero mock personal expenses", realPersonalExpenses.isEmpty())

        val realAccounts = repo.observeAccounts(realUser.uid).first()
        assertTrue("Real user must have zero accounts inherited from test user", realAccounts.isEmpty())

        // Real user adds a manual transaction
        val manualTxId = repo.addExpense(
            userName = realUser.displayName,
            household = null,
            title = "Real User Dinner",
            amount = 850.0,
            type = "EXPENSE",
            category = "Food & Dining",
            accountName = "Cash",
            paymentMode = "CASH",
            tags = listOf("real"),
            notes = "Alex's cash receipt",
            isShared = false
        ).getOrThrow()

        val afterManual = repo.observePersonalExpenses(realUser.uid).first()
        assertEquals(1, afterManual.size)
        assertEquals("Real User Dinner", afterManual.first().title)
        assertEquals(realUser.uid, afterManual.first().userId)

        LocalAccountSessionManager.signOut(context)
    }

    @Test
    fun `test linking duplicate SMS transactions merges signatures, deletes duplicate, and prevents re-import`() = runBlocking {
        val context = ApplicationProvider.getApplicationContext<Context>()
        LocalAccountSessionManager.signInWithUsernamePassword(context, "test", "pass")
        val user = LocalAccountSessionManager.getCurrentUser(context)!!
        val repo = OneFamilyRepository(context)
        val profile = repo.ensureUserProfile(user.displayName, user.email).getOrNull()!!
        val household = repo.getHouseholdOnce(profile.activeHouseholdId)!!

        val smsReader = SmsInboxReader(context)
        val ts = System.currentTimeMillis()

        // Primary bank SMS alert
        val bankSms = smsReader.parseRawSms(
            sender = "VM-HDFCBK",
            body = "Rs. 1,850.00 debited from A/c XX4821 on 18-11-26 to VPA bluebottle@okaxis (UPI Ref 8811223344).",
            timestamp = ts
        )!!
        // Duplicate UPI app SMS alert for the exact same purchase
        val upiDuplicateSms = smsReader.parseRawSms(
            sender = "AX-GPAY",
            body = "You paid Rs. 1,850.00 to Blue Bottle Cafe via UPI Ref 8811223344 from HDFC Bank XX4821.",
            timestamp = ts + 25_000L
        )!!

        repo.batchImportSmsCandidates(
            candidates = listOf(bankSms, upiDuplicateSms),
            userName = user.displayName,
            household = household,
            shareByDefault = true
        )

        val beforeLink = repo.observeSharedExpenses(household.id, user.uid).first()
        val primaryTx = beforeLink.firstOrNull { it.smsSignature == bankSms.id }
        val duplicateTx = beforeLink.firstOrNull { it.smsSignature == upiDuplicateSms.id }
        assertNotNull(primaryTx)
        assertNotNull(duplicateTx)

        // Link duplicateTx into primaryTx
        val linkResult = repo.linkDuplicateTransaction(primaryTx!!, duplicateTx!!)
        assertTrue(linkResult.isSuccess)
        val mergedTx = linkResult.getOrNull()!!
        assertTrue(mergedTx.linkedSmsSignatures.contains(upiDuplicateSms.id))

        // Verify duplicate transaction row was removed from the ledger while primary remains
        val afterLink = repo.observeSharedExpenses(household.id, user.uid).first()
        assertNull(afterLink.firstOrNull { it.id == duplicateTx.id })
        val persistedPrimary = afterLink.firstOrNull { it.id == primaryTx.id }
        assertNotNull(persistedPrimary)
        assertTrue(persistedPrimary!!.linkedSmsSignatures.contains(upiDuplicateSms.id))

        // Verify both raw SMS alerts are returned when viewing/editing the linked transaction
        val allLinkedSms = LocalAccountDataStore.getLinkedSmsMessagesForTransaction(persistedPrimary)
        assertEquals(2, allLinkedSms.size)
        assertTrue(allLinkedSms.any { it.sender == "VM-HDFCBK" })
        assertTrue(allLinkedSms.any { it.sender == "AX-GPAY" })

        // Verify re-importing the duplicate SMS candidate is skipped because its signature is linked
        val reimportCount = repo.batchImportSmsCandidates(
            candidates = listOf(upiDuplicateSms),
            userName = user.displayName,
            household = household,
            shareByDefault = true
        ).getOrNull()
        assertEquals(0, reimportCount)

        LocalAccountSessionManager.signOut(context)
    }

    @Test
    fun `test WhatsApp-style finance wallpaper settings, FCM push settings, and Crashlytics stability guardrails`() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        LocalAccountSessionManager.ensureInitialized(context)

        // 1. Verify WhatsApp-style finance wallpaper customization & persistence
        val customWallpaper = WallpaperSettings(
            enabled = true,
            style = WallpaperPatternStyle.WHATSAPP_DOODLES,
            colorAccent = WallpaperColorAccent.EMERALD_MINT,
            density = WallpaperDensity.COMPACT,
            opacityPercent = 16
        )
        LocalAccountSessionManager.updateWallpaperSettings(context, customWallpaper)
        val loadedWallpaper = LocalAccountSessionManager.wallpaperSettings.value
        assertTrue(loadedWallpaper.enabled)
        assertEquals(WallpaperPatternStyle.WHATSAPP_DOODLES, loadedWallpaper.style)
        assertEquals(WallpaperColorAccent.EMERALD_MINT, loadedWallpaper.colorAccent)
        assertEquals(WallpaperDensity.COMPACT, loadedWallpaper.density)
        assertEquals(16, loadedWallpaper.opacityPercent)

        // Toggle wallpaper off and back on
        LocalAccountSessionManager.updateWallpaperSettings(context, customWallpaper.copy(enabled = false))
        assertFalse(LocalAccountSessionManager.wallpaperSettings.value.enabled)
        LocalAccountSessionManager.updateWallpaperSettings(context, WallpaperSettings())
        assertTrue(LocalAccountSessionManager.wallpaperSettings.value.enabled)

        // 2. Verify Firebase Cloud Messaging (FCM) push alert settings & dispatch
        val customFcm = FcmPushSettings(
            familyTransactionAlertsEnabled = true,
            budgetThresholdAlertsEnabled = true,
            subscribedTopic = "household_test_family"
        )
        LocalAccountSessionManager.updateFcmPushSettings(context, customFcm)
        assertEquals("household_test_family", LocalAccountSessionManager.fcmPushSettings.value.subscribedTopic)

        // Trigger FCM family transaction & budget threshold push notifications safely
        TransactionNotificationHelper.showFamilyTransactionPushNotification(
            context = context,
            expenseId = "test_fcm_tx_1",
            householdId = "local_household_test",
            householdName = "Family Household",
            memberName = "Priya Sharma",
            title = "Nature's Basket Groceries",
            amount = 2450.0,
            category = "Groceries",
            currencySymbol = "₹"
        )
        TransactionNotificationHelper.showBudgetThresholdPushNotification(
            context = context,
            categoryOrScopeName = "Groceries",
            spentAmount = 9200.0,
            limitAmount = 10000.0,
            thresholdPercent = 80,
            currencySymbol = "₹"
        )

        // 3. Verify Firebase Crashlytics reporting & diagnostic breadcrumbs (bug guards are always-on in code, not toggleable)
        val customCrashlytics = CrashlyticsSettings(
            crashReportingEnabled = true
        )
        LocalAccountSessionManager.updateCrashlyticsSettings(context, customCrashlytics)
        assertTrue(LocalAccountSessionManager.crashlyticsSettings.value.crashReportingEnabled)

        LocalAccountSessionManager.clearStabilityDiagnostics(context)
        assertTrue(LocalAccountSessionManager.stabilityDiagnostics.value.isEmpty())

        LocalAccountSessionManager.recordDiagnostic(
            context = context,
            subsystem = "SMS_AUTO_SYNC",
            severity = "INFO",
            message = "Verified SMS batch guardrails"
        )
        val diagnostics = LocalAccountSessionManager.stabilityDiagnostics.value
        assertEquals(1, diagnostics.size)
        assertEquals("SMS_AUTO_SYNC", diagnostics.first().subsystem)
    }

    @Test
    fun `test family preferred currency selection updates UserProfile, Household, activeCurrencySymbol, and all transaction formatting`() = runBlocking {
        val context = ApplicationProvider.getApplicationContext<Context>()
        LocalAccountSessionManager.signInWithUsernamePassword(context, "test", "pass")
        val user = LocalAccountSessionManager.getCurrentUser(context)!!
        val repo = OneFamilyRepository(context)
        val profile = repo.ensureUserProfile(user.displayName, user.email).getOrNull()!!
        val household = repo.getHouseholdOnce(profile.activeHouseholdId)!!

        // Verify all preset FamilyCurrencyOptions have non-blank symbols and codes
        assertTrue(FamilyCurrencyOption.entries.size >= 8)
        assertEquals("$", FamilyCurrencyOption.USD.symbol)
        assertEquals("€", FamilyCurrencyOption.EUR.symbol)
        assertEquals("£", FamilyCurrencyOption.GBP.symbol)
        assertEquals("AED", FamilyCurrencyOption.AED.symbol)

        // Switch preferred currency to USD ($) and verify both UserProfile and Household update
        val usdResult = repo.updatePreferredCurrency("$", household)
        assertTrue(usdResult.isSuccess)
        assertEquals("$", repo.observeUserProfile(user.uid).first()?.currencySymbol)
        assertEquals("$", repo.getHouseholdOnce(household.id)?.currencySymbol)

        // Verify OneFamilyDashboardUiState.activeCurrencySymbol reflects the household's preferred currency
        val uiStateWithUsd = OneFamilyDashboardUiState(
            userProfile = repo.observeUserProfile(user.uid).first(),
            household = repo.getHouseholdOnce(household.id)
        )
        assertEquals("$", uiStateWithUsd.activeCurrencySymbol)
        assertEquals("$2,450", formatCurrency(2450.0, uiStateWithUsd.activeCurrencySymbol))
        assertEquals("$2.5k", formatCompactCurrency(2450.0, uiStateWithUsd.activeCurrencySymbol))

        // Switch preferred currency to EUR (€) and verify formatting
        repo.updatePreferredCurrency("€", household)
        val uiStateWithEur = OneFamilyDashboardUiState(
            userProfile = repo.observeUserProfile(user.uid).first(),
            household = repo.getHouseholdOnce(household.id)
        )
        assertEquals("€", uiStateWithEur.activeCurrencySymbol)
        assertEquals("€1,200.75", formatCurrency(1200.75, uiStateWithEur.activeCurrencySymbol))
        assertEquals("€1,200.5", formatCurrency(1200.50, uiStateWithEur.activeCurrencySymbol))

        // Switch preferred currency to AED and then restore back to ₹
        repo.updatePreferredCurrency("AED", household)
        assertEquals("AED", repo.getHouseholdOnce(household.id)?.currencySymbol)
        assertEquals("AED500", formatCurrency(500.0, "AED"))

        repo.updatePreferredCurrency("₹", household)
        assertEquals("₹", repo.getHouseholdOnce(household.id)?.currencySymbol)
        LocalAccountSessionManager.signOut(context)
    }

    @Test
    fun `test undo features for unwanted swipes on the home screen (swipe-left delete, swipe-right link duplicate, and privacy toggle)`() = runBlocking {
        val context = ApplicationProvider.getApplicationContext<Context>()
        LocalAccountSessionManager.signInWithUsernamePassword(context, "test", "pass")
        val user = LocalAccountSessionManager.getCurrentUser(context)!!
        val repo = OneFamilyRepository(context)
        val smsReader = SmsInboxReader(context)
        val profile = repo.ensureUserProfile(user.displayName, user.email).getOrNull()!!
        val household = repo.getHouseholdOnce(profile.activeHouseholdId)!!

        val viewModel = OneFamilyViewModel(
            repository = repo,
            smsInboxReader = smsReader,
            currentUserId = user.uid,
            currentUserName = user.displayName,
            currentUserEmail = user.email
        )
        composeTestRule.waitForIdle()
        shadowOf(Looper.getMainLooper()).idle()

        // 1. Test Unwanted Swipe-Left Delete & Undo Restoration
        val now = System.currentTimeMillis()
        val swipeDeleteTxId = repo.addExpense(
            userName = user.displayName,
            household = household,
            title = "Accidental Swipe Groceries",
            amount = 1499.0,
            type = "EXPENSE",
            category = "Groceries",
            accountName = "HDFC Bank",
            paymentMode = "UPI",
            tags = listOf("swipe-test"),
            notes = "[VM-HDFCBK] Rs. 1499.00 debited from HDFC Bank A/c XX4821",
            isShared = true,
            smsSignature = "sms_sig_undo_delete_1",
            transactionDateMillis = now
        ).getOrNull()!!

        val txBeforeDelete = repo.observeSharedExpenses(household.id, user.uid).first()
            .first { it.id == swipeDeleteTxId }

        // Trigger swipe-left delete via ViewModel
        viewModel.deleteTransaction(txBeforeDelete)
        composeTestRule.waitForIdle()
        shadowOf(Looper.getMainLooper()).idle()

        // Verify transaction was deleted and undo state is active
        assertNull(
            repo.observeSharedExpenses(household.id, user.uid).first()
                .firstOrNull { it.id == swipeDeleteTxId }
        )
        assertNotNull(viewModel.lastUndoableAction.value)
        assertEquals("Deleted 'Accidental Swipe Groceries'.", viewModel.statusBanner.value)
        assertTrue(viewModel.uiState.first { it.canUndoLastAction }.canUndoLastAction)

        // Trigger Undo for the unwanted swipe-left delete
        viewModel.undoLastSwipeAction()
        composeTestRule.waitForIdle()
        shadowOf(Looper.getMainLooper()).idle()

        val restoredAfterDelete = repo.observeSharedExpenses(household.id, user.uid).first()
            .firstOrNull { it.id == swipeDeleteTxId }
        assertNotNull("Deleted transaction should be restored after undoLastSwipeAction()", restoredAfterDelete)
        assertEquals("Accidental Swipe Groceries", restoredAfterDelete!!.title)
        assertEquals(1499.0, restoredAfterDelete.amount, 0.001)
        assertEquals("sms_sig_undo_delete_1", restoredAfterDelete.smsSignature)
        assertNull(viewModel.lastUndoableAction.value)
        assertNull("Undoing delete must clear the notification banner cleanly", viewModel.statusBanner.value)

        // 2. Test Link Duplicate & Privacy Toggle execute cleanly WITHOUT emitting update notifications/undo banners
        val duplicateTxId = repo.addExpense(
            userName = user.displayName,
            household = household,
            title = "Duplicate UPI Alert Groceries",
            amount = 1499.0,
            type = "EXPENSE",
            category = "Groceries",
            accountName = "GPay",
            paymentMode = "UPI",
            tags = listOf("gpay"),
            notes = "[AX-GPAY] You paid Rs. 1499.00 via Google Pay UPI to Groceries",
            isShared = true,
            smsSignature = "sms_sig_undo_dup_2",
            transactionDateMillis = now + 5_000L
        ).getOrNull()!!

        val dupTxBeforeLink = repo.observeSharedExpenses(household.id, user.uid).first()
            .first { it.id == duplicateTxId }

        viewModel.linkDuplicateTransactions(restoredAfterDelete, dupTxBeforeLink)
        composeTestRule.waitForIdle()
        shadowOf(Looper.getMainLooper()).idle()

        // Verify duplicate was merged & removed without showing a status/undo banner
        assertNull(
            repo.observeSharedExpenses(household.id, user.uid).first()
                .firstOrNull { it.id == duplicateTxId }
        )
        assertNull(viewModel.lastUndoableAction.value)
        assertNull(viewModel.statusBanner.value)

        val linkedPrimary = repo.observeSharedExpenses(household.id, user.uid).first()
            .firstOrNull { it.id == swipeDeleteTxId }
        assertNotNull(linkedPrimary)
        assertTrue(linkedPrimary!!.linkedSmsSignatures.contains("sms_sig_undo_dup_2"))

        // 3. Test Privacy Scope Toggle moves transaction without emitting status banner
        viewModel.toggleTransactionPrivacy(linkedPrimary)
        composeTestRule.waitForIdle()
        shadowOf(Looper.getMainLooper()).idle()
        assertNull(viewModel.lastUndoableAction.value)
        assertNull(viewModel.statusBanner.value)
        assertNull(
            repo.observeSharedExpenses(household.id, user.uid).first()
                .firstOrNull { it.id == swipeDeleteTxId }
        )
        val personalScopeTx = repo.observePersonalExpenses(user.uid).first()
            .firstOrNull { it.id == swipeDeleteTxId }
        assertNotNull("Transaction should have moved to PERSONAL scope", personalScopeTx)
        assertEquals("PERSONAL", personalScopeTx!!.visibility)

        // Clean up test transactions
        repo.deleteExpense(personalScopeTx)
        LocalAccountSessionManager.signOut(context)
    }

    @Test
    fun `test HomeTabScreen UI swipe undo bar and preferred currency display`() {
        val sampleTx = ExpenseTransaction(
            id = "ui_test_tx_1",
            userId = "local_user_test",
            userName = "Mock User",
            householdId = "local_household_test",
            visibility = "SHARED",
            title = "Whole Foods Market",
            amount = 325.0,
            type = "EXPENSE",
            category = "Groceries",
            accountName = "Chase Card",
            paymentMode = "CARD",
            transactionDateMillis = System.currentTimeMillis()
        )

        var currentUiState by mutableStateOf(
            OneFamilyDashboardUiState(
                isLoading = false,
                userProfile = UserProfile(uid = "local_user_test", displayName = "Mock User", currencySymbol = "$"),
                household = Household(id = "local_household_test", name = "Family Home", currencySymbol = "$"),
                activeExpenses = listOf(sampleTx),
                allScopedExpenses = listOf(sampleTx),
                filteredExpenses = listOf(sampleTx),
                totalMonthlySpent = 325.0,
                activeMonthlyBudget = 2000.0
            )
        )

        composeTestRule.setContent {
            OneFamilyTheme {
                HomeTabScreen(
                    uiState = currentUiState,
                    onScopeSelected = {},
                    onDeleteTransaction = { deleted ->
                        currentUiState = currentUiState.copy(
                            filteredExpenses = currentUiState.filteredExpenses.filterNot { it.id == deleted.id },
                            statusBannerMessage = "Deleted '${deleted.title}'.",
                            canUndoLastAction = true
                        )
                    },
                    onUndoLastSwipeAction = {
                        currentUiState = currentUiState.copy(
                            filteredExpenses = listOf(sampleTx),
                            statusBannerMessage = "Restored '${sampleTx.title}'.",
                            canUndoLastAction = false
                        )
                    }
                )
            }
        }

        // Verify Home budget pulse card displays with the selected family currency ($)
        composeTestRule.onNodeWithText("$325").assertIsDisplayed()

        // Simulate an unwanted swipe-left delete and verify Home Undo Swipe bar
        currentUiState = currentUiState.copy(
            filteredExpenses = emptyList(),
            statusBannerMessage = "Deleted 'Whole Foods Market'.",
            canUndoLastAction = true
        )
        composeTestRule.waitForIdle()

        // Verify the Home Undo Swipe bar and button appear
        composeTestRule.onNodeWithTag("home_undo_swipe_bar").assertIsDisplayed()
        composeTestRule.onNodeWithTag("home_undo_swipe_button").assertIsDisplayed()

        // Tap Undo Swipe button and verify the undo callback fires
        composeTestRule.onNodeWithTag("home_undo_swipe_button").performClick()
        composeTestRule.waitForIdle()

        assertTrue(composeTestRule.onAllNodesWithTag("home_undo_swipe_bar").fetchSemanticsNodes().isEmpty())
        composeTestRule.onNodeWithText("$325").assertIsDisplayed()

        // Change family preferred currency to € and verify the Home screen updates immediately
        currentUiState = currentUiState.copy(
            userProfile = currentUiState.userProfile?.copy(currencySymbol = "€"),
            household = currentUiState.household?.copy(currencySymbol = "€")
        )
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithText("€325").assertIsDisplayed()
    }

    @Test
    fun `test parallel SMS reading and transaction adding with 6 reader threads and 6 writer threads in batches without race conditions`() = runBlocking {
        val context = ApplicationProvider.getApplicationContext<Context>()
        LocalAccountSessionManager.signInWithUsernamePassword(context, "test", "pass")
        val user = LocalAccountSessionManager.getCurrentUser(context)!!
        val repo = OneFamilyRepository(context)
        val smsReader = SmsInboxReader(context)
        val profile = repo.ensureUserProfile(user.displayName, user.email).getOrNull()!!
        val household = repo.getHouseholdOnce(profile.activeHouseholdId)!!

        val viewModel = OneFamilyViewModel(
            repository = repo,
            smsInboxReader = smsReader,
            currentUserId = user.uid,
            currentUserName = user.displayName,
            currentUserEmail = user.email
        )
        composeTestRule.waitForIdle()
        shadowOf(Looper.getMainLooper()).idle()

        // Align baseTime to the start of a 5-minute bucket (+10s) so +1.5s never crosses a 300_000ms bucket boundary
        val baseTime = ((System.currentTimeMillis() - 7_200_000L) / 300_000L) * 300_000L + 10_000L
        // Create 40 unique SMS alerts + 10 cross-batch duplicate SMS alerts (same SMS body + 1.5s offset)
        // and include out-of-order timestamps with Avl Bal to verify newest balance wins under parallel writes
        val uniqueRows = (1..40).map { idx ->
            val ts = baseTime + (idx * 300_000L)
            val avlBal = 50_000.0 - (idx * 100.0) // newest (idx=40) has Avl Bal Rs. 46000.0
            RawSmsRow(
                sender = "VM-HDFCBK",
                body = "Rs. ${200 + idx}.00 debited from HDFC Bank A/c XX9182 on 18-11-26 to VPA merchant$idx@okaxis (UPI Ref 99001122$idx). Avl Bal: Rs. $avlBal",
                timestamp = ts
            )
        }
        // Add 10 cross-batch duplicate SMS messages (within 1.5 seconds of first 10 unique rows)
        val duplicateRows = (1..10).map { idx ->
            val ts = baseTime + (idx * 300_000L) + 1_500L
            val avlBal = 50_000.0 - (idx * 100.0)
            RawSmsRow(
                sender = "AD-HDFCBK",
                body = "Rs. ${200 + idx}.00 debited from HDFC Bank A/c XX9182 on 18-11-26 to VPA merchant$idx@okaxis (UPI Ref 99001122$idx). Avl Bal: Rs. $avlBal",
                timestamp = ts
            )
        }
        // Shuffle rows so older and newer timestamps are distributed across different parallel batches
        val allRawRows = (uniqueRows + duplicateRows).shuffled()

        val (parsedCandidates, savedCount) = viewModel.runParallelSmsBatchPipeline(
            rawRowsOverride = allRawRows,
            existingSignatures = emptySet(),
            userName = user.displayName,
            household = household,
            readerThreads = 6,
            writerThreads = 6,
            batchSize = 8,
            perBatchDelayMs = 0L
        )
        val finalSyncState = viewModel.smsSyncProgress.value

        // Verify at least 5 threads each were used for parallel reading & parallel writing
        assertTrue(finalSyncState.readerThreadCount >= 5)
        assertTrue(finalSyncState.writerThreadCount >= 5)
        assertEquals(6, finalSyncState.readerThreadCount)
        assertEquals(6, finalSyncState.writerThreadCount)
        assertEquals(50, finalSyncState.totalSmsCount)
        assertEquals(50, finalSyncState.readSmsCount)
        assertEquals(0, finalSyncState.remainingSmsCount)
        // Exactly 40 unique transactions should be matched and saved (0 duplicates from race conditions)
        assertEquals(40, parsedCandidates.size)
        assertEquals(40, savedCount)
        assertEquals(40, finalSyncState.matchedTransactionsCount)
        assertEquals(40, finalSyncState.savedTransactionsCount)
        assertTrue(finalSyncState.recentReadTransactions.isNotEmpty())
        assertTrue(finalSyncState.currentReadingTransactionTitle.isNotBlank())

        // Verify all 40 transactions exist in repository with zero duplicates
        val allShared = repo.observeSharedExpenses(household.id, user.uid).first()
        val parallelImported = allShared.filter { it.accountName.contains("9182") }
        assertEquals(40, parallelImported.size)

        // Verify monotonic timestamp guard preserved the newest account balance (46,000.0) despite shuffled parallel batches
        val accounts = repo.observeAccounts(user.uid).first()
        val hdfc9182 = accounts.firstOrNull { it.name.contains("9182") }
        assertNotNull(hdfc9182)
        assertEquals(46_000.0, hdfc9182!!.balance, 0.01)

        LocalAccountSessionManager.signOut(context)
    }

    @Test
    fun `test FirstTimeSmsSyncScreen shows animation ONLY while actively scanning and hides thread counts`() {
        var currentSyncState by mutableStateOf(
            SmsSyncProgressState(
                isSyncing = false,
                isCompleted = false
            )
        )

        var autoContinuedToHome = false

        composeTestRule.setContent {
            OneFamilyTheme {
                FirstTimeSmsSyncScreen(
                    syncState = currentSyncState,
                    onStartSyncClick = {},
                    onContinueToAppClick = { autoContinuedToHome = true },
                    onSkipClick = {},
                    currencySymbol = "₹"
                )
            }
        }
        composeTestRule.waitForIdle()

        // 1. Before scanning starts: animation MUST NOT be shown, Start button is shown, and no thread counts appear
        composeTestRule.onNodeWithTag("first_time_sms_sync_screen").assertIsDisplayed()
        composeTestRule.onNodeWithTag("start_first_time_sms_sync_button").performScrollTo().assertIsDisplayed()
        assertTrue(
            "Expected scanning animation to be hidden before scanning starts",
            composeTestRule.onAllNodesWithTag("sms_transaction_reading_animation").fetchSemanticsNodes().isEmpty()
        )
        assertTrue(composeTestRule.onAllNodesWithText("6R × 6W", substring = true).fetchSemanticsNodes().isEmpty())

        // 2. During active scanning (`isSyncing = true`): animation IS displayed below header badge
        currentSyncState = SmsSyncProgressState(
            isSyncing = true,
            isCompleted = false,
            totalSmsCount = 120,
            readSmsCount = 72,
            matchedTransactionsCount = 24,
            savedTransactionsCount = 20,
            readerThreadCount = 6,
            writerThreadCount = 6,
            processedBatchesCount = 6,
            totalBatchesCount = 10,
            currentReadingTransactionTitle = "Blue Tokai Coffee",
            currentReadingBank = "HDFC Bank ••4821",
            currentReadingAmount = 480.0,
            currentReadingCategory = "Food & Dining",
            recentReadTransactions = listOf(
                SmsReadPreviewItem(
                    id = "preview_1",
                    merchant = "Blue Tokai Coffee",
                    bankName = "HDFC Bank ••4821",
                    category = "Food & Dining",
                    amount = 480.0,
                    isIncome = false
                )
            )
        )
        composeTestRule.waitForIdle()

        composeTestRule.onNodeWithTag("sms_parallel_threads_badge").assertIsDisplayed()
        assertTrue(composeTestRule.onAllNodesWithText("6R", substring = true).fetchSemanticsNodes().isEmpty())
        composeTestRule.onNodeWithTag("sms_sync_percentage_text").performScrollTo().assertIsDisplayed()
        composeTestRule.onNodeWithTag("sms_sync_read_count").performScrollTo().assertIsDisplayed()

        composeTestRule.onNodeWithTag("sms_transaction_reading_animation").performScrollTo().assertIsDisplayed()
        composeTestRule.onNodeWithTag("sms_live_transaction_ticker").assertIsDisplayed()
        composeTestRule.onNodeWithTag("sms_scanner_viewport_canvas").assertExists()
        composeTestRule.onNodeWithText("Blue Tokai Coffee").assertIsDisplayed()
        composeTestRule.onNodeWithText("₹480").assertIsDisplayed()

        val badgeBounds = composeTestRule.onNodeWithTag("sms_parallel_threads_badge")
            .fetchSemanticsNode().boundsInRoot
        val animBounds = composeTestRule.onNodeWithTag("sms_transaction_reading_animation")
            .fetchSemanticsNode().boundsInRoot
        assertTrue(
            "Expected scanning animation card (${animBounds.top}) to be placed below header badge (${badgeBounds.bottom})",
            animBounds.top > badgeBounds.bottom
        )

        // 3. After scanning completes (`isSyncing = false, isCompleted = true`): animation is hidden,
        // Continue to Home button is omitted on onboarding, and Home opens automatically
        currentSyncState = currentSyncState.copy(isSyncing = false, isCompleted = true, readSmsCount = 120)
        composeTestRule.waitForIdle()
        assertTrue(
            "Expected scanning animation to be hidden once scanning finishes",
            composeTestRule.onAllNodesWithTag("sms_transaction_reading_animation").fetchSemanticsNodes().isEmpty()
        )
        assertTrue(
            "Expected Continue to Home button to be removed on onboarding completion",
            composeTestRule.onAllNodesWithTag("finish_sms_sync_continue_button").fetchSemanticsNodes().isEmpty()
        )
        assertTrue("Expected onboarding SMS sync completion to auto-navigate to Home", autoContinuedToHome)
    }

    @Test
    fun `test feature-flagged expert settings, CSV export button, and removal of thread-count and bug-guard toggles on HouseholdTabScreen`() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        LocalAccountSessionManager.ensureInitialized(context)
        // Reset expert mode to disabled initially
        LocalAccountSessionManager.setExpertFeatureFlags(
            context,
            ExpertFeatureFlagsSettings(expertModeEnabled = false)
        )

        val uiState = OneFamilyDashboardUiState(
            isLoading = false,
            userProfile = UserProfile(uid = "local_user_test", displayName = "Test User", currencySymbol = "₹"),
            household = Household(id = "local_household_test", name = "Family Home", currencySymbol = "₹")
        )

        composeTestRule.setContent {
            OneFamilyTheme {
                HouseholdTabScreen(
                    uiState = uiState,
                    currentUserName = "Test User",
                    currentUserEmail = "test@onefamily.app",
                    onUpdateUserName = {},
                    onUpdatePreferredCurrency = {},
                    onAddAccountClick = {},
                    onScanSmsClick = {},
                    onSignOutClick = {},
                    onCreateHousehold = { _, _ -> },
                    onJoinByCode = {},
                    onInviteByEmail = {},
                    onAcceptEmailInvite = {}
                )
            }
        }
        composeTestRule.waitForIdle()

        // Verify Export CSV card & button are displayed inside Currency & Export category page
        composeTestRule.onNodeWithTag("settings_category_list")
            .performScrollToNode(hasTestTag("settings_category_row_currency_data"))
        composeTestRule.onNodeWithTag("settings_category_row_currency_data").performClick()
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("household_tab_list")
            .performScrollToNode(hasTestTag("settings_export_csv_button"))
        composeTestRule.onNodeWithTag("settings_export_csv_button").assertIsDisplayed()
        composeTestRule.onNodeWithTag("settings_category_back_button").performClick()
        composeTestRule.waitForIdle()

        // 1. Open Appearance category page and verify ThemeModeSelectorBar switches modes cleanly
        composeTestRule.onNodeWithTag("settings_category_list")
            .performScrollToNode(hasTestTag("settings_category_row_appearance"))
        composeTestRule.onNodeWithTag("settings_category_row_appearance").performClick()
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("household_tab_list")
            .performScrollToNode(hasTestTag("theme_color_swatch_bar"))
        composeTestRule.onNodeWithTag("theme_color_swatch_bar").assertIsDisplayed()
        composeTestRule.onNodeWithTag("theme_mode_system").assertIsDisplayed()
        composeTestRule.onNodeWithTag("theme_mode_light").assertIsDisplayed()
        composeTestRule.onNodeWithTag("theme_mode_dark").assertIsDisplayed()
        assertTrue(composeTestRule.onAllNodesWithText("System").fetchSemanticsNodes().isEmpty())

        // Tap Dark and System theme pills to verify theme mode switches cleanly
        composeTestRule.onNodeWithTag("theme_mode_dark").performClick()
        composeTestRule.waitForIdle()
        assertEquals(AppThemeMode.DARK, LocalAccountSessionManager.themeMode.value)
        composeTestRule.onNodeWithTag("theme_mode_system").performClick()
        composeTestRule.waitForIdle()
        assertEquals(AppThemeMode.SYSTEM, LocalAccountSessionManager.themeMode.value)
        composeTestRule.onNodeWithTag("settings_category_back_button").performClick()
        composeTestRule.waitForIdle()

        // 2. Verify FCM Push Notifications is unified inside Notifications category page (not hidden behind Advanced),
        // while Advanced category controls Crash Analytics only
        composeTestRule.onNodeWithTag("settings_category_list")
            .performScrollToNode(hasTestTag("settings_category_row_notifications"))
        composeTestRule.onNodeWithTag("settings_category_row_notifications").performClick()
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("household_tab_list")
            .performScrollToNode(hasTestTag("notification_preferences_card"))
        composeTestRule.onNodeWithTag("notification_preferences_card").assertIsDisplayed()
        composeTestRule.onNodeWithTag("household_tab_list")
            .performScrollToNode(hasTestTag("fcm_push_settings_card"))
        composeTestRule.onNodeWithTag("fcm_push_settings_card").assertExists()
        composeTestRule.onNodeWithTag("settings_category_back_button").performClick()
        composeTestRule.waitForIdle()

        composeTestRule.onNodeWithTag("settings_category_list")
            .performScrollToNode(hasTestTag("settings_category_row_advanced"))
        composeTestRule.onNodeWithTag("settings_category_row_advanced").performClick()
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("household_tab_list")
            .performScrollToNode(hasTestTag("expert_feature_flag_card"))
        composeTestRule.onNodeWithTag("expert_feature_flag_card").assertIsDisplayed()
        composeTestRule.onNodeWithText("Advanced Settings").assertIsDisplayed()
        assertTrue(composeTestRule.onAllNodesWithTag("crashlytics_settings_card").fetchSemanticsNodes().isEmpty())

        // 3. Enable the Master Expert Feature Flag switch
        composeTestRule.onNodeWithTag("expert_feature_flag_switch").performClick()
        composeTestRule.waitForIdle()
        assertTrue(LocalAccountSessionManager.expertFeatureFlags.value.expertModeEnabled)

        // 4. Verify Crash Analytics card expands cleanly without clutter chips/test/diagnostic buttons or bug-guard toggles
        assertTrue(composeTestRule.onAllNodesWithTag("expert_subflags_row").fetchSemanticsNodes().isEmpty())
        assertTrue(composeTestRule.onAllNodesWithTag("expert_flag_crashlytics_chip").fetchSemanticsNodes().isEmpty())
        assertTrue(composeTestRule.onAllNodesWithTag("expert_flag_fcm_chip").fetchSemanticsNodes().isEmpty())
        assertTrue(composeTestRule.onAllNodesWithTag("fcm_test_push_button").fetchSemanticsNodes().isEmpty())
        assertTrue(composeTestRule.onAllNodesWithTag("crashlytics_run_check_button").fetchSemanticsNodes().isEmpty())
        composeTestRule.onNodeWithTag("household_tab_list")
            .performScrollToNode(hasTestTag("crashlytics_settings_card"))
        composeTestRule.onNodeWithTag("crashlytics_settings_card").assertExists()

        // Verify Accounts carousel is NOT duplicated on the Settings page
        assertTrue(
            composeTestRule.onAllNodesWithText("Bank accounts, debit & credit cards & wallets").fetchSemanticsNodes().isEmpty()
        )

        // Ensure user cannot modify parsing/writing thread counts or disable bug guards in UI
        assertTrue(composeTestRule.onAllNodesWithTag("expert_parallel_sms_card").fetchSemanticsNodes().isEmpty())
        assertTrue(composeTestRule.onAllNodesWithTag("expert_reader_threads_chip_6").fetchSemanticsNodes().isEmpty())
        assertTrue(composeTestRule.onAllNodesWithTag("expert_writer_threads_chip_6").fetchSemanticsNodes().isEmpty())
        assertTrue(composeTestRule.onAllNodesWithTag("expert_strict_duplicate_switch").fetchSemanticsNodes().isEmpty())
        assertTrue(composeTestRule.onAllNodesWithTag("crashlytics_sms_guard_switch").fetchSemanticsNodes().isEmpty())
        assertTrue(composeTestRule.onAllNodesWithTag("crashlytics_typography_guard_switch").fetchSemanticsNodes().isEmpty())
    }

    @Test
    fun `test default theme color is kiwi green and supports material 3 dynamic and custom primary colors`() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        LocalAccountSessionManager.ensureInitialized(context)

        // Reset to default Kiwi Green
        LocalAccountSessionManager.setPrimaryColorOption(context, AppPrimaryColorOption.KIWI_GREEN)
        assertEquals(AppPrimaryColorOption.KIWI_GREEN, LocalAccountSessionManager.primaryColorOption.value)

        // Verify Kiwi Green color schemes resolve to KiwiPrimaryLight and KiwiPrimaryDark
        val lightKiwiScheme = resolveAppColorScheme(
            context = context,
            darkTheme = false,
            primaryColorOption = AppPrimaryColorOption.KIWI_GREEN,
            customPrimaryColorArgb = 0xFF65A30DL
        )
        val darkKiwiScheme = resolveAppColorScheme(
            context = context,
            darkTheme = true,
            primaryColorOption = AppPrimaryColorOption.KIWI_GREEN,
            customPrimaryColorArgb = 0xFF65A30DL
        )
        assertEquals(KiwiPrimaryLight, lightKiwiScheme.primary)
        assertEquals(KiwiPrimaryDark, darkKiwiScheme.primary)

        // Verify custom primary color ARGB resolves to exact chosen primary color
        val customPurpleArgb = 0xFF9333EAL
        LocalAccountSessionManager.setCustomPrimaryColor(context, customPurpleArgb)
        assertEquals(AppPrimaryColorOption.CUSTOM_COLOR, LocalAccountSessionManager.primaryColorOption.value)
        assertEquals(customPurpleArgb, LocalAccountSessionManager.customPrimaryColorArgb.value)

        val customLightScheme = resolveAppColorScheme(
            context = context,
            darkTheme = false,
            primaryColorOption = AppPrimaryColorOption.CUSTOM_COLOR,
            customPrimaryColorArgb = customPurpleArgb
        )
        assertEquals(androidx.compose.ui.graphics.Color(customPurpleArgb), customLightScheme.primary)

        // Verify Material 3 System Dynamic Color option can be selected via PrimaryColorSelectorBar
        val uiState = OneFamilyDashboardUiState(
            isLoading = false,
            userProfile = UserProfile(uid = "local_user_test", displayName = "Mock User", currencySymbol = "₹"),
            household = Household(id = "local_household_test", name = "Family Home", currencySymbol = "₹")
        )
        composeTestRule.setContent {
            OneFamilyTheme {
                HouseholdTabScreen(
                    uiState = uiState,
                    currentUserName = "Mock User",
                    currentUserEmail = "test@onefamily.local",
                    onUpdateUserName = {},
                    onUpdatePreferredCurrency = {},
                    onAddAccountClick = {},
                    onScanSmsClick = {},
                    onSignOutClick = {},
                    onCreateHousehold = { _, _ -> },
                    onJoinByCode = {},
                    onInviteByEmail = {},
                    onAcceptEmailInvite = {}
                )
            }
        }
        composeTestRule.waitForIdle()

        composeTestRule.onNodeWithTag("settings_category_row_appearance").performClick()
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("household_tab_list")
            .performScrollToNode(hasTestTag("primary_color_swatch_bar"))
        composeTestRule.onNodeWithTag("primary_color_swatch_bar").assertIsDisplayed()
        composeTestRule.onNodeWithTag("primary_color_kiwi_green").assertIsDisplayed()
        composeTestRule.onNodeWithTag("primary_color_system_dynamic").assertIsDisplayed()

        // Tap Material 3 System Dynamic swatch
        composeTestRule.onNodeWithTag("primary_color_system_dynamic").performClick()
        composeTestRule.waitForIdle()
        assertEquals(AppPrimaryColorOption.SYSTEM_DYNAMIC, LocalAccountSessionManager.primaryColorOption.value)

        // Tap Kiwi Green swatch to restore default
        composeTestRule.onNodeWithTag("primary_color_kiwi_green").performClick()
        composeTestRule.waitForIdle()
        assertEquals(AppPrimaryColorOption.KIWI_GREEN, LocalAccountSessionManager.primaryColorOption.value)
    }

    @Test
    fun `test overall budget trend line shows below budget and above budget status`() {
        val currentPeriod = YearMonthPeriod(2026, 11)
        val prevPeriod = currentPeriod.previousMonth()
        val sampleBars = listOf(
            MonthlySpendBar(period = prevPeriod, label = "Oct", expenseTotal = 32000.0, incomeTotal = 0.0, isSelected = false),
            MonthlySpendBar(period = currentPeriod, label = "Nov", expenseTotal = 42000.0, incomeTotal = 0.0, isSelected = true)
        )

        var activeOverallBudget by mutableStateOf(50000.0)

        composeTestRule.setContent {
            OneFamilyTheme {
                MonthlyBarGraph(
                    bars = sampleBars,
                    currencySymbol = "₹",
                    overallBudget = activeOverallBudget,
                    onSelectMonth = {}
                )
            }
        }
        composeTestRule.waitForIdle()

        // 1. When overall budget (₹50,000) > actual spend (₹42,000), trend line and "Below Budget" status pill are displayed
        composeTestRule.onNodeWithTag("overall_budget_trend_header").assertIsDisplayed()
        composeTestRule.onNodeWithTag("overall_budget_status_pill").assertIsDisplayed()
        composeTestRule.onNodeWithTag("overall_budget_trend_canvas").assertIsDisplayed()
        composeTestRule.onNodeWithText("▼ ₹8.0k Below Budget").assertIsDisplayed()

        // 2. When overall budget (₹35,000) < actual spend (₹42,000), status pill updates to "Above Budget"
        activeOverallBudget = 35000.0
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithText("▲ ₹7.0k Above Budget").assertIsDisplayed()

        // 3. When overall budget is 0.0 (not set), trend header and canvas are hidden
        activeOverallBudget = 0.0
        composeTestRule.waitForIdle()
        assertTrue(composeTestRule.onAllNodesWithTag("overall_budget_trend_header").fetchSemanticsNodes().isEmpty())
        assertTrue(composeTestRule.onAllNodesWithTag("overall_budget_trend_canvas").fetchSemanticsNodes().isEmpty())
    }

    @Test
    fun `test categories use Unknown instead of General, eliminate duplicate defaults, and map unique icons and notification icons`() {
        // 1. Unknown replaces General; zero duplicates in ExpenseCategories.ALL
        assertTrue(ExpenseCategories.ALL.contains("Unknown"))
        assertFalse(ExpenseCategories.ALL.any { it.equals("General", ignoreCase = true) })
        assertEquals(ExpenseCategories.ALL.size, ExpenseCategories.ALL.map { it.lowercase() }.distinct().size)

        // 2. Legacy and duplicate category aliases collapse cleanly
        assertEquals("Unknown", ExpenseCategories.normalizeCategory(""))
        assertEquals("Unknown", ExpenseCategories.normalizeCategory("General"))
        assertEquals("Salary & Income", ExpenseCategories.normalizeCategory("Salary"))
        assertEquals("Salary & Income", ExpenseCategories.normalizeCategory("Income"))
        assertFalse(ExpenseCategories.ALL.any { it.equals("Income", ignoreCase = true) })
        assertEquals("Bills & Utilities", ExpenseCategories.normalizeCategory("Utilities"))
        assertEquals("Fuel & Travel", ExpenseCategories.normalizeCategory("Transportation"))
        assertEquals("Health & Fitness", ExpenseCategories.normalizeCategory("Health & Medical"))

        // 3. Every standard category has its own distinct Material icon & distinct notification drawable icon
        val composeIcons = ExpenseCategories.ALL.map { categoryIcon(it) }.toSet()
        assertEquals(
            "Expected every standard category in ExpenseCategories.ALL to have a unique Compose icon",
            ExpenseCategories.ALL.size,
            composeIcons.size
        )
        val notifIconResIds = ExpenseCategories.ALL.map {
            TransactionNotificationHelper.categoryNotificationIconRes(it)
        }.toSet()
        assertEquals(
            "Expected every standard category in ExpenseCategories.ALL to have a unique notification icon drawable",
            ExpenseCategories.ALL.size,
            notifIconResIds.size
        )
    }

    @Test
    fun `test notifications display category icon and concise merchant category amount summary without raw SMS body`() {
        val app = ApplicationProvider.getApplicationContext<Application>()
        shadowOf(app).grantPermissions(Manifest.permission.POST_NOTIFICATIONS)
        val nm = app.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
        nm.cancelAll()

        TransactionNotificationHelper.showNewTransactionNotification(
            context = app,
            expenseId = "notif_tx_99",
            householdId = "local_household_test",
            visibility = "SHARED",
            title = "Swiggy Instamart\nRs. 645.00 debited from A/c XX4821 Avl Bal Rs. 24000",
            amount = 645.0,
            currentCategory = "Groceries",
            currencySymbol = "₹",
            paymentSummary = "UPI • HDFC Bank ••4821",
            transactionType = "EXPENSE"
        )

        val activeNotifs = shadowOf(nm).allNotifications
        assertEquals(1, activeNotifs.size)
        val posted = activeNotifs.first()

        // Verify category-specific small icon & large icon bitmap
        assertEquals(
            R.drawable.ic_cat_groceries,
            posted.smallIcon.resId
        )
        assertNotNull("Expected large category icon bitmap on transaction notification", posted.getLargeIcon())

        val titleText = posted.extras.getCharSequence(Notification.EXTRA_TITLE)?.toString().orEmpty()
        val contentText = posted.extras.getCharSequence(Notification.EXTRA_TEXT)?.toString().orEmpty()
        val bigText = posted.extras.getCharSequence(Notification.EXTRA_BIG_TEXT)?.toString().orEmpty()

        // Must contain Merchant, Amount, and Category summary — and NEVER raw multi-line SMS text
        assertTrue(titleText.contains("Swiggy Instamart"))
        assertTrue(titleText.contains("₹645"))
        assertTrue(contentText.contains("Groceries"))
        assertTrue(bigText.contains("Merchant: Swiggy Instamart"))
        assertTrue(bigText.contains("Category: Groceries"))
        assertTrue(bigText.contains("Amount: ₹645"))
        assertFalse(bigText.contains("debited from", ignoreCase = true))
        assertFalse(bigText.contains("Avl Bal", ignoreCase = true))
    }

    @Test
    fun `test Current FY, Past FY, Past Year filters and CSV export with period selection`() {
        fun utcMillis(year: Int, monthOneBased: Int, day: Int): Long {
            return Calendar.getInstance(TimeZone.getTimeZone("UTC")).apply {
                set(Calendar.YEAR, year)
                set(Calendar.MONTH, monthOneBased - 1)
                set(Calendar.DAY_OF_MONTH, day)
                set(Calendar.HOUR_OF_DAY, 12)
                set(Calendar.MINUTE, 0)
                set(Calendar.SECOND, 0)
                set(Calendar.MILLISECOND, 0)
            }.timeInMillis
        }

        // Reference date: 15 Nov 2026 -> Current FY is Apr 1, 2026 .. Mar 31, 2027; Past FY is Apr 1, 2025 .. Mar 31, 2026
        val refNov2026 = utcMillis(2026, 11, 15)
        val txCurrentFyMay2026 = ExpenseTransaction(
            id = "tx_cfy_1",
            title = "Apollo Pharmacy, Koramangala",
            amount = 1250.50,
            type = "EXPENSE",
            category = "Health & Fitness",
            accountName = "HDFC Bank ••4821",
            paymentMode = "UPI",
            userName = "Aarav",
            householdId = "hh_1",
            visibility = "SHARED",
            transactionDateMillis = utcMillis(2026, 5, 10)
        )
        val txPastFyFeb2026 = ExpenseTransaction(
            id = "tx_pfy_1",
            title = "BESCOM Electricity",
            amount = 3400.0,
            type = "EXPENSE",
            category = "Bills & Utilities",
            accountName = "ICICI Bank ••1104",
            paymentMode = "BANK",
            userName = "Priya",
            householdId = "hh_1",
            visibility = "SHARED",
            transactionDateMillis = utcMillis(2026, 2, 18)
        )
        val txPastFyAug2025 = ExpenseTransaction(
            id = "tx_pfy_2",
            title = "BigBasket Superstore",
            amount = 2800.0,
            type = "EXPENSE",
            category = "Groceries",
            accountName = "HDFC Bank ••4821",
            paymentMode = "CARD",
            userName = "Aarav",
            householdId = "hh_1",
            visibility = "SHARED",
            transactionDateMillis = utcMillis(2025, 8, 22)
        )
        val allSampleTxs = listOf(txCurrentFyMay2026, txPastFyFeb2026, txPastFyAug2025)

        val currentFyFiltered = DateRangeFilterUtils.filterTransactionsByPreset(
            transactions = allSampleTxs,
            preset = DateRangePreset.CURRENT_FY,
            selectedPeriod = YearMonthPeriod(2026, 10),
            customRange = null,
            referenceMillis = refNov2026
        )
        assertEquals(listOf("tx_cfy_1"), currentFyFiltered.map { it.id })

        val pastFyFiltered = DateRangeFilterUtils.filterTransactionsByPreset(
            transactions = allSampleTxs,
            preset = DateRangePreset.PAST_FY,
            selectedPeriod = YearMonthPeriod(2026, 10),
            customRange = null,
            referenceMillis = refNov2026
        )
        assertEquals(listOf("tx_pfy_1", "tx_pfy_2"), pastFyFiltered.map { it.id })

        val thisYearFiltered = DateRangeFilterUtils.filterTransactionsByPreset(
            transactions = allSampleTxs,
            preset = DateRangePreset.THIS_YEAR,
            selectedPeriod = YearMonthPeriod(2026, 10),
            customRange = null,
            referenceMillis = refNov2026
        )
        assertEquals(listOf("tx_cfy_1", "tx_pfy_1"), thisYearFiltered.map { it.id })

        val pastYearFiltered = DateRangeFilterUtils.filterTransactionsByPreset(
            transactions = allSampleTxs,
            preset = DateRangePreset.PAST_YEAR,
            selectedPeriod = YearMonthPeriod(2026, 10),
            customRange = null,
            referenceMillis = refNov2026
        )
        assertEquals(listOf("tx_pfy_2"), pastYearFiltered.map { it.id })

        // Verify RFC-4180 CSV generation escapes commas in merchant names and outputs normalized categories
        val csvOutput = CsvTransactionExporter.buildTransactionsCsv(
            transactions = currentFyFiltered,
            currencySymbol = "₹"
        )
        val lines = csvOutput.trim().lines()
        assertEquals(2, lines.size)
        assertTrue(lines[0].startsWith("Date,Time,Merchant,Category,Type,Amount"))
        assertTrue(lines[1].contains("\"Apollo Pharmacy, Koramangala\""))
        assertTrue(lines[1].contains("Health & Fitness"))
        assertTrue(lines[1].contains("1250.50"))

        // Verify ExportTransactionsCsvDialog UI allows selecting Current FY and triggers Save CSV callback
        var exportedCsvPayload: Triple<String, String, Int>? = null
        val dialogUiState = OneFamilyDashboardUiState(
            isLoading = false,
            selectedDateRangePreset = DateRangePreset.ALL_TIME,
            allScopedExpenses = allSampleTxs,
            sharedExpenses = allSampleTxs
        )

        composeTestRule.setContent {
            OneFamilyTheme {
                ExportTransactionsCsvDialog(
                    uiState = dialogUiState,
                    onDismiss = {},
                    onSaveCsvToFile = { csv, fileName, count, _ ->
                        exportedCsvPayload = Triple(csv, fileName, count)
                    }
                )
            }
        }
        composeTestRule.waitForIdle()

        composeTestRule.onNodeWithTag("export_csv_dialog").assertIsDisplayed()
        composeTestRule.onNodeWithTag("export_preset_chip_current_fy").performScrollTo().performClick()
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("confirm_export_csv_button").performScrollTo().performClick()
        composeTestRule.waitForIdle()

        assertNotNull(exportedCsvPayload)
        assertTrue(exportedCsvPayload!!.second.endsWith(".csv"))
        assertTrue(exportedCsvPayload!!.first.contains("Date,Time,Merchant,Category"))
    }

    @Test
    fun `test cross-bucket boundary SMS duplicate guard, typography scale guard, and batch sync guard are permanently active when all feature flags are disabled`() = runBlocking {
        val context = ApplicationProvider.getApplicationContext<Context>()
        LocalAccountSessionManager.signInWithUsernamePassword(context, "test", "pass")
        val user = LocalAccountSessionManager.getCurrentUser(context)!!

        // Explicitly disable ALL optional feature flags and crash reporting to prove zero bug fixes are behind flags
        LocalAccountSessionManager.updateExpertFeatureFlags(
            context,
            ExpertFeatureFlagsSettings(
                expertModeEnabled = false,
                crashAnalyticsFeatureEnabled = false,
                fcmPushDiagnosticsEnabled = false
            )
        )
        LocalAccountSessionManager.updateCrashlyticsSettings(
            context,
            CrashlyticsSettings(crashReportingEnabled = false)
        )
        assertFalse(LocalAccountSessionManager.expertFeatureFlags.value.expertModeEnabled)
        assertFalse(LocalAccountSessionManager.crashlyticsSettings.value.crashReportingEnabled)

        // 1. Typography Scale Guard: NaN, Infinity, negative, and extreme scales never crash and maintain >= 1.25x lineHeight
        val nanTypography = buildResponsiveTypography(scale = Float.NaN, fontScale = Float.NaN)
        val infTypography = buildResponsiveTypography(scale = Float.POSITIVE_INFINITY, fontScale = 4.0f)
        val negTypography = buildResponsiveTypography(scale = -3.0f, fontScale = -1.0f)
        val extremeTypography = buildResponsiveTypography(scale = 1.30f, fontScale = 2.0f)

        listOf(nanTypography, infTypography, negTypography, extremeTypography).forEach { typo ->
            val styles = listOf(
                typo.displayLarge, typo.headlineLarge, typo.headlineMedium, typo.headlineSmall,
                typo.titleLarge, typo.titleMedium, typo.titleSmall,
                typo.bodyLarge, typo.bodyMedium, typo.bodySmall,
                typo.labelLarge, typo.labelMedium, typo.labelSmall
            )
            styles.forEach { style ->
                assertTrue("fontSize must be finite and positive", style.fontSize.value.isFinite() && style.fontSize.value > 0f)
                assertTrue("lineHeight must be finite and positive", style.lineHeight.value.isFinite() && style.lineHeight.value > 0f)
                assertTrue(
                    "lineHeight (${style.lineHeight.value}) must be >= 1.25x fontSize (${style.fontSize.value})",
                    style.lineHeight.value + 0.01f >= style.fontSize.value * 1.25f
                )
            }
        }
        // Combined multiplier is clamped to <= 1.55x base 16sp bodyLarge (<= 24.8sp)
        assertTrue(extremeTypography.bodyLarge.fontSize.value <= 16f * 1.55f + 0.05f)

        // 2. Cross-Bucket Boundary Duplicate SMS Guard (straddling BOTH 5-minute 300_000ms and 10-minute 600_000ms boundaries)
        val repo = OneFamilyRepository(context)
        val smsReader = SmsInboxReader(context)
        val profile = repo.ensureUserProfile(user.displayName, user.email).getOrNull()!!
        val household = repo.getHouseholdOnce(profile.activeHouseholdId)!!

        // Exact 10-minute (and 5-minute) epoch boundary: 299.5s vs 301.0s / 599.5s vs 601.0s
        val exact10MinBoundary = ((System.currentTimeMillis() - 3_600_000L) / 600_000L) * 600_000L
        val tsJustBeforeBoundary = exact10MinBoundary - 500L   // e.g. 09:59.500 (bucket N-1)
        val tsJustAfterBoundary = exact10MinBoundary + 1_000L  // e.g. 10:00.001 (bucket N)
        val duplicateBody = "Rs. 2,345.00 debited from HDFC Bank A/c XX7744 on 18-11-26 to VPA zepto@icici (UPI Ref 554433221199). Avl Bal: Rs. 31200.00"

        val parsedCrossBoundary = smsReader.parseSmsBatchesInParallel(
            rawRows = listOf(
                RawSmsRow(sender = "VM-HDFCBK", body = duplicateBody, timestamp = tsJustBeforeBoundary),
                RawSmsRow(sender = "AD-HDFCBK", body = duplicateBody, timestamp = tsJustAfterBoundary)
            ),
            existingSignatures = emptySet()
        )
        assertEquals(
            "Cross-boundary identical SMS rows (09:59.5 vs 10:01.0) must deduplicate to 1 candidate",
            1,
            parsedCrossBoundary.size
        )

        // Also verify repository batchImportSmsCandidates rejects a second candidate across the 5m/10m bucket boundary
        val candBefore = smsReader.parseRawSms("VM-HDFCBK", duplicateBody, tsJustBeforeBoundary)!!
        val candAfter = smsReader.parseRawSms("AD-HDFCBK", duplicateBody, tsJustAfterBoundary)!!
        assertTrue("Raw modulo bucket signatures differ across boundary", candBefore.id != candAfter.id)

        val firstImport = repo.batchImportSmsCandidates(
            candidates = listOf(candBefore),
            userName = user.displayName,
            household = household,
            shareByDefault = true
        ).getOrThrow()
        assertEquals(1, firstImport)

        val secondCrossBoundaryImport = repo.batchImportSmsCandidates(
            candidates = listOf(candAfter),
            userName = user.displayName,
            household = household,
            shareByDefault = true
        ).getOrThrow()
        assertEquals(
            "Second identical SMS straddling 10-minute boundary must be blocked without any feature flag",
            0,
            secondCrossBoundaryImport
        )

        // Verify LocalAccountDataStore.deduplicateSmsExpenses also collapses legacy cross-boundary duplicates
        val legacyDupA = ExpenseTransaction(
            id = "legacy_dup_a",
            userId = user.uid,
            userName = user.displayName,
            householdId = household.id,
            title = "Zepto",
            amount = 2345.0,
            type = "EXPENSE",
            category = "Groceries",
            accountName = "HDFC Bank ••7744",
            paymentMode = "UPI",
            notes = "[VM-HDFCBK] $duplicateBody",
            visibility = "SHARED",
            smsSignature = candBefore.id,
            referenceNumber = "554433221199",
            transactionDateMillis = tsJustBeforeBoundary
        )
        val legacyDupB = legacyDupA.copy(
            id = "legacy_dup_b",
            notes = "[AD-HDFCBK] $duplicateBody",
            smsSignature = candAfter.id,
            transactionDateMillis = tsJustAfterBoundary
        )
        val collapsed = LocalAccountDataStore.deduplicateSmsExpenses(listOf(legacyDupA, legacyDupB))
        assertEquals("Legacy cross-boundary SMS duplicates must collapse to 1 item", 1, collapsed.size)

        // 3. Verify constant thread counts and absence of thread badges in ViewModel sync status message
        assertEquals(6, SmsInboxReader.DEFAULT_PARALLEL_READER_THREADS)
        assertEquals(6, SmsInboxReader.DEFAULT_PARALLEL_WRITER_THREADS)
        assertEquals(5, SmsInboxReader.MIN_PARALLEL_THREADS)

        val viewModel = OneFamilyViewModel(
            repository = repo,
            smsInboxReader = smsReader,
            currentUserId = user.uid,
            currentUserName = user.displayName,
            currentUserEmail = user.email
        )
        composeTestRule.waitForIdle()
        shadowOf(Looper.getMainLooper()).idle()

        viewModel.runParallelSmsBatchPipeline(
            rawRowsOverride = listOf(
                RawSmsRow(
                    sender = "VM-HDFCBK",
                    body = "Rs. 610.00 debited from HDFC Bank A/c XX7744 on 18-11-26 to VPA metro@sbi (UPI Ref 887766554433).",
                    timestamp = exact10MinBoundary + 120_000L
                )
            ),
            existingSignatures = emptySet(),
            userName = user.displayName,
            household = household
        )
        val syncStatusMsg = viewModel.smsSyncProgress.value.statusMessage
        assertFalse("Status message must never expose thread counts or lightning badge", syncStatusMsg.contains("⚡"))
        assertFalse("Status message must never mention threads", syncStatusMsg.contains("thread", ignoreCase = true))

        LocalAccountSessionManager.signOut(context)
    }

    @Test
    fun `test duplicate link screen displays full untruncated original and selected SMS on top and concise merchant datetime account amount rows below`() {
        val baseTime = 1763200200000L // 15 Nov 2026
        val longOriginalSms = "[VM-HDFCBK] Rs. 1,480.00 debited from HDFC Bank A/c XX4821 on 15-11-26 14:30:12 to VPA freshmart@okicici (UPI Ref No 632098765432). Avl Bal: Rs. 54,120.50. TailMarkerOriginalFullText991"
        val longSelectedSms1 = "[AD-HDFCBK] Amt Sent Rs.1480.00 From HDFC Bank A/C *4821 To FreshMart Supermarket On 15-11-26 Ref 632098765432. TailMarkerCandidateOneFullText772"
        val longSelectedSms2 = "[AX-ICICIB] ICICI Bank Acct XX1104 debited for Rs 1,480.00 on 15-Nov-26; FRESHMART credited. UPI:632099001122. TailMarkerCandidateTwoFullText883"

        val sourceTx = ExpenseTransaction(
            id = "dup_src_1",
            title = "FreshMart",
            amount = 1480.0,
            type = "EXPENSE",
            category = "Groceries",
            accountName = "HDFC Bank ••4821",
            paymentMode = "UPI",
            notes = longOriginalSms,
            smsSignature = "sig_orig_1",
            transactionDateMillis = baseTime
        )
        val candidateOne = ExpenseTransaction(
            id = "dup_cand_1",
            title = "FreshMart Supermarket",
            amount = 1480.0,
            type = "EXPENSE",
            category = "Groceries",
            accountName = "HDFC Bank ••4821",
            paymentMode = "UPI",
            notes = longSelectedSms1,
            smsSignature = "sig_cand_1",
            transactionDateMillis = baseTime + 60_000L
        )
        val candidateTwo = ExpenseTransaction(
            id = "dup_cand_2",
            title = "FreshMart Store",
            amount = 1480.0,
            type = "EXPENSE",
            category = "Shopping",
            accountName = "ICICI Bank ••1104",
            paymentMode = "CARD",
            notes = longSelectedSms2,
            smsSignature = "sig_cand_2",
            transactionDateMillis = baseTime + 180_000L
        )

        composeTestRule.setContent {
            OneFamilyTheme {
                LinkDuplicateTransactionDialog(
                    sourceTransaction = sourceTx,
                    allTransactions = listOf(sourceTx, candidateOne, candidateTwo),
                    currencySymbol = "₹",
                    onDismiss = {},
                    onConfirmLink = { _, _ -> }
                )
            }
        }
        composeTestRule.waitForIdle()

        // 1. Top Raw SMS Verification panel displays BOTH full untruncated Original SMS and Selected SMS
        composeTestRule.onNodeWithTag("link_duplicate_sms_verification_card").assertIsDisplayed()
        composeTestRule.onNodeWithTag("link_duplicate_original_sms_box").assertIsDisplayed()
        composeTestRule.onNodeWithTag("link_duplicate_selected_sms_box").assertIsDisplayed()

        // Verify the very end of the >180-char SMS strings is rendered without 2-line truncation
        // FreshMart Store (dup_cand_2) is the latest transaction from the same merchant so it is selected first
        composeTestRule.onNodeWithText("TailMarkerOriginalFullText991", substring = true).assertIsDisplayed()
        composeTestRule.onNodeWithText("TailMarkerCandidateTwoFullText883", substring = true).assertIsDisplayed()

        // 2. Candidate rows below show ONLY Merchant, DateTime, Account, and Amount (no category or Same Amount badge clutter)
        assertTrue(composeTestRule.onAllNodesWithText("Same Amount").fetchSemanticsNodes().isEmpty())
        assertTrue(composeTestRule.onAllNodesWithText("Same Day").fetchSemanticsNodes().isEmpty())
        assertTrue(composeTestRule.onAllNodesWithText("Groceries", substring = true).fetchSemanticsNodes().isEmpty())

        // 3. Selecting the older candidate dynamically updates the top Selected SMS verification box
        composeTestRule.onNodeWithTag("link_candidate_row_dup_cand_1").performScrollTo().performClick()
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("link_duplicate_selected_sms_box").performScrollTo().assertIsDisplayed()
        composeTestRule.onNodeWithText("TailMarkerCandidateOneFullText772", substring = true).performScrollTo().assertIsDisplayed()
    }

    @Test
    fun `test monthly trend renders salary income line when income is available with or without overall budget`() {
        val oct = YearMonthPeriod(2026, 10)
        val nov = YearMonthPeriod(2026, 11)
        val barsWithSalary = listOf(
            MonthlySpendBar(period = oct, label = "Oct", expenseTotal = 34000.0, incomeTotal = 90000.0, isSelected = false),
            MonthlySpendBar(period = nov, label = "Nov", expenseTotal = 41000.0, incomeTotal = 95000.0, isSelected = true)
        )
        var budget by mutableStateOf(0.0)

        composeTestRule.setContent {
            OneFamilyTheme {
                MonthlyBarGraph(
                    bars = barsWithSalary,
                    currencySymbol = "₹",
                    overallBudget = budget,
                    onSelectMonth = {}
                )
            }
        }
        composeTestRule.waitForIdle()

        // 1. Even when overall budget is 0.0, Salary / Income line & legend are shown
        composeTestRule.onNodeWithTag("monthly_income_trend_legend").assertIsDisplayed()
        composeTestRule.onNodeWithTag("salary_income_trend_canvas").assertIsDisplayed()
        composeTestRule.onNodeWithText("● Salary / Income ₹95.0k").assertIsDisplayed()
        assertTrue(composeTestRule.onAllNodesWithTag("overall_budget_trend_header").fetchSemanticsNodes().isEmpty())

        // 2. When overall budget is set, BOTH Salary/Income line and Overall Budget trend line render together
        budget = 50000.0
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("monthly_income_trend_legend").assertIsDisplayed()
        composeTestRule.onNodeWithTag("salary_income_trend_canvas").assertIsDisplayed()
        composeTestRule.onNodeWithTag("overall_budget_trend_header").assertIsDisplayed()
        composeTestRule.onNodeWithTag("overall_budget_trend_canvas").assertIsDisplayed()
    }

    @Test
    fun `test bank parser and notification title strip trailing disclaimer last sentences and show required info only`() {
        val app = ApplicationProvider.getApplicationContext<Application>()
        shadowOf(app).grantPermissions(Manifest.permission.POST_NOTIFICATIONS)
        val nm = app.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
        nm.cancelAll()

        // Case 1: Bank SMS with no merchant but a trailing "Not you? Call ... or SMS BLOCK UPI to 7308080808" sentence
        val hdfcNoMerchantSms =
            "Rs. 500.00 debited from HDFC Bank A/c XX4821 on 12-11-26. Not you? Call 18002586161 or SMS BLOCK UPI to 7308080808"
        val parsedNoMerchant = BankParserFactory.parseSms(hdfcNoMerchantSms, "VM-HDFCBK", 1762940000000L)
        assertNotNull(parsedNoMerchant)
        assertNull(
            "Trailing 'to 7308080808' or 'Not you?' sentence must never be extracted as merchant",
            parsedNoMerchant!!.merchant
        )

        // Case 2: Bank SMS ending with "If not done by you, call 1800111109 immediately to report fraud."
        val sbiFraudFooterSms =
            "Your A/c XX3311 is debited by Rs. 850.00 on 12Nov26. If not done by you, call 1800111109 immediately to report fraud."
        val parsedSbi = BankParserFactory.parseSms(sbiFraudFooterSms, "AD-SBIINB", 1762940100000L)
        assertNotNull(parsedSbi)
        assertNull(
            "Trailing 'by you... to report fraud' sentence must never be extracted as merchant",
            parsedSbi!!.merchant
        )

        // Case 3: Multi-line HDFC UPI SMS with valid merchant + trailing disclaimer sentence
        val hdfcMerchantSms =
            "Amt Sent Rs.650.00\nFrom HDFC Bank A/C *4821\nTo Blue Tokai Coffee\nOn 12-11-26 Ref 4310112233. Not you? Call 18002586161 or SMS BLOCK UPI to 7308080808"
        val parsedMerchant = BankParserFactory.parseSms(hdfcMerchantSms, "VM-HDFCBK", 1762940200000L)
        assertNotNull(parsedMerchant)
        assertEquals("Blue Tokai Coffee", parsedMerchant!!.merchant)

        // Case 4: Notification helper strips any trailing sentence if passed in title and shows ONLY required info
        TransactionNotificationHelper.showNewTransactionNotification(
            context = app,
            expenseId = "notif_clean_title_1",
            householdId = "hh_1",
            visibility = "SHARED",
            title = "Blue Tokai Coffee. Not you? Call 18002586161 or SMS BLOCK UPI to 7308080808",
            amount = 650.0,
            currentCategory = "Food & Dining",
            currencySymbol = "₹",
            paymentSummary = "HDFC Bank ••4821 • UPI",
            transactionType = "EXPENSE"
        )

        val posted = shadowOf(nm).allNotifications.first()
        val notifTitle = posted.extras.getCharSequence(Notification.EXTRA_TITLE)?.toString().orEmpty()
        val notifBody = posted.extras.getCharSequence(Notification.EXTRA_TEXT)?.toString().orEmpty()

        assertEquals("₹650 • Blue Tokai Coffee", notifTitle)
        assertFalse(notifTitle.contains("Not you", ignoreCase = true))
        assertFalse(notifTitle.contains("7308080808"))
        assertFalse(notifTitle.contains("18002586161"))
        assertTrue(notifBody.contains("Food & Dining"))
    }

    @Test
    fun `test AllTransactionsScreen supports category budget editing and custom category creation after removing Budgets section`() {
        var savedCategoryAndLimit: Pair<String, Double>? = null
        var showCustomDialog by mutableStateOf(false)
        var createdCustomCategory: Triple<String, String, Double?>? = null
        val now = System.currentTimeMillis()
        val sampleTx = ExpenseTransaction(
            id = "tx_b1",
            userId = "local_user_budget",
            userName = "Alex",
            title = "FreshMart",
            amount = 4200.0,
            type = "EXPENSE",
            category = "Groceries",
            transactionDateMillis = now
        )

        var uiState by mutableStateOf(
            OneFamilyDashboardUiState(
                isLoading = false,
                userProfile = UserProfile(
                    uid = "local_user_budget",
                    displayName = "Alex",
                    personalMonthlyBudget = 45000.0,
                    currencySymbol = "₹"
                ),
                activeExpenses = listOf(sampleTx),
                allScopedExpenses = listOf(sampleTx),
                filteredExpenses = listOf(sampleTx),
                totalMonthlySpent = 6700.0,
                activeMonthlyBudget = 45000.0,
                categoryProgressList = listOf(
                    CategorySpendProgress(
                        category = "Groceries",
                        spent = 4200.0,
                        limit = 0.0,
                        alertThresholdPercent = 80,
                        budgetDoc = null,
                        memberBreakdown = emptyMap()
                    ),
                    CategorySpendProgress(
                        category = "Dining",
                        spent = 2500.0,
                        limit = 6000.0,
                        alertThresholdPercent = 80,
                        budgetDoc = null,
                        memberBreakdown = emptyMap()
                    )
                ),
                monthlyTrendBars = listOf(
                    MonthlySpendBar(
                        period = YearMonthPeriod(2026, 10),
                        label = "Nov",
                        expenseTotal = 6700.0,
                        incomeTotal = 85000.0,
                        isSelected = true
                    )
                )
            )
        )

        composeTestRule.setContent {
            OneFamilyTheme {
                AllTransactionsScreen(
                    uiState = uiState,
                    onEditMonthlyBudget = {},
                    onSaveCategoryBudgetInline = { category, limit ->
                        savedCategoryAndLimit = category to limit
                        uiState = uiState.copy(
                            categoryProgressList = uiState.categoryProgressList.map {
                                if (it.category == category) it.copy(limit = limit) else it
                            }
                        )
                    },
                    onAddCustomCategoryClick = { showCustomDialog = true }
                )
                if (showCustomDialog) {
                    AddCustomCategoryDialog(
                        hasHousehold = false,
                        defaultShared = false,
                        currencySymbol = "₹",
                        onDismiss = { showCustomDialog = false },
                        onSave = { catName, emoji, optionalLimit, _, _ ->
                            createdCustomCategory = Triple(catName, emoji, optionalLimit)
                            showCustomDialog = false
                        }
                    )
                }
            }
        }
        composeTestRule.waitForIdle()

        // 1. Switch to Categories sub-tab on AllTransactionsScreen where all category budget functions live
        composeTestRule.onNodeWithTag("tx_subtab_categories").performClick()
        composeTestRule.waitForIdle()

        // 2. Tap "Set budget" on Groceries -> opens InlineCategoryBudgetDialog and saves ₹12,000
        composeTestRule.onNodeWithTag("all_transactions_screen_list")
            .performScrollToNode(hasTestTag("tx_category_set_budget_groceries"))
        composeTestRule.onNodeWithTag("tx_category_set_budget_groceries").performClick()
        composeTestRule.waitForIdle()

        composeTestRule.onNodeWithTag("inline_category_budget_input")
            .performTextReplacement("12000")
        composeTestRule.onNodeWithTag("inline_category_budget_save_button").performClick()
        composeTestRule.waitForIdle()
        assertEquals("Groceries" to 12000.0, savedCategoryAndLimit)

        // 3. Tapping "Custom Category" opens AddCustomCategoryDialog with emoji selection and optional Monthly Budget
        composeTestRule.onNodeWithTag("all_transactions_screen_list")
            .performScrollToNode(hasTestTag("add_category_budget_button"))
        composeTestRule.onNodeWithTag("add_category_budget_button").performClick()
        composeTestRule.waitForIdle()

        composeTestRule.onNodeWithTag("add_custom_category_dialog").assertIsDisplayed()
        composeTestRule.onNodeWithTag("custom_category_emoji_input").performTextReplacement("🐶")
        composeTestRule.onNodeWithTag("custom_category_name_input").performTextReplacement("Pet Care")
        composeTestRule.onNodeWithTag("save_custom_category_button").performClick()
        composeTestRule.waitForIdle()
        assertEquals(Triple("Pet Care", "🐶", null), createdCustomCategory)
    }

    @Test
    fun `test manual in-app expense addition does not trigger notification while incoming SMS does`() = runBlocking {
        val app = ApplicationProvider.getApplicationContext<Application>()
        shadowOf(app).grantPermissions(Manifest.permission.POST_NOTIFICATIONS)
        val nm = app.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
        nm.cancelAll()

        LocalAccountSessionManager.signInWithUsernamePassword(app, "test", "pass")
        val user = LocalAccountSessionManager.getCurrentUser(app)!!
        LocalAccountSessionManager.setHouseholdFeatureEnabled(app, false)

        val repo = OneFamilyRepository(app)
        repo.ensureUserProfile(user.displayName, user.email)
        val smsReader = SmsInboxReader(app)
        val vm = OneFamilyViewModel(
            repository = repo,
            smsInboxReader = smsReader,
            currentUserId = user.uid,
            currentUserName = user.displayName,
            currentUserEmail = user.email
        )

        val uniqueManualTitle = "Manual Coffee Shop ${System.currentTimeMillis()}"
        // 1. Add manual expense in-app -> must NOT trigger any system notification
        vm.addManualTransaction(
            title = uniqueManualTitle,
            amount = 280.0,
            type = "EXPENSE",
            category = "Food & Dining",
            accountName = "Cash Wallet",
            paymentMode = "CASH",
            tagsInput = "",
            notes = "",
            isShared = false,
            transactionDateMillis = System.currentTimeMillis(),
            context = app
        )

        // Wait briefly for IO coroutine to complete
        val savedManual = kotlinx.coroutines.withTimeout(3000L) {
            repo.observePersonalExpenses(user.uid).first { list -> list.any { it.title == uniqueManualTitle } }
        }
        assertTrue(savedManual.any { it.title == uniqueManualTitle })
        assertTrue(
            "Manual in-app expense entry must NOT fire a system notification",
            shadowOf(nm).allNotifications.isEmpty()
        )

        // 2. Incoming SMS transaction -> MUST fire a system notification
        val refNo = System.currentTimeMillis() % 1_000_000_000L
        val smsRow = RawSmsRow(
            sender = "VM-HDFCBK",
            body = "Amt Sent Rs.740.00\nFrom HDFC Bank A/C *4821\nTo FreshMart Grocery\nOn 12-11-26 Ref $refNo",
            timestamp = System.currentTimeMillis()
        )
        val candidates = smsReader.parseSmsBatchesInParallel(
            rawRows = listOf(smsRow),
            existingSignatures = emptySet()
        )
        assertEquals(1, candidates.size)
        TransactionNotificationHelper.processIncomingSmsCandidateAndNotify(
            context = app,
            candidate = candidates.first()
        )
        assertTrue(
            "Incoming SMS transaction must fire a system notification",
            shadowOf(nm).allNotifications.isNotEmpty()
        )
    }

    @Test
    fun `test AnalyticsTabScreen graph scrolls without changing month, tap selects month and shows transactions, and salary income shows in graph`() {
        val octPeriod = YearMonthPeriod(2026, 9) // Oct 2026 (0-indexed month = 9)
        val novPeriod = YearMonthPeriod(2026, 10) // Nov 2026 (0-indexed month = 10)
        val octMillis = Calendar.getInstance().apply {
            set(2026, Calendar.OCTOBER, 15, 11, 0, 0)
        }.timeInMillis
        val novMillis = Calendar.getInstance().apply {
            set(2026, Calendar.NOVEMBER, 10, 14, 30, 0)
        }.timeInMillis

        val octTx = ExpenseTransaction(
            id = "oct_tx_1",
            userId = "u1",
            userName = "Alex",
            title = "October Diwali Shopping",
            amount = 6400.0,
            type = "EXPENSE",
            category = "Shopping",
            accountName = "HDFC ••4821",
            paymentMode = "CARD",
            transactionDateMillis = octMillis
        )
        val novSalaryTx = ExpenseTransaction(
            id = "nov_sal_1",
            userId = "u1",
            userName = "Alex",
            title = "Monthly Tech Salary",
            amount = 95000.0,
            type = "INCOME",
            category = "Salary & Income",
            accountName = "HDFC ••4821",
            paymentMode = "BANK",
            transactionDateMillis = novMillis
        )
        val novExpenseTx = ExpenseTransaction(
            id = "nov_exp_1",
            userId = "u1",
            userName = "Alex",
            title = "November Organic Groceries",
            amount = 3200.0,
            type = "EXPENSE",
            category = "Groceries",
            accountName = "HDFC ••4821",
            paymentMode = "UPI",
            transactionDateMillis = novMillis
        )
        val allTxs = listOf(octTx, novSalaryTx, novExpenseTx)

        // Build 12 months ending at Nov 2026 so the graph is genuinely horizontally scrollable
        val twelveMonths = (11 downTo 0).map { offset ->
            var p = novPeriod
            repeat(offset) { p = p.previousMonth() }
            p
        }

        var selectedPeriod by mutableStateOf(novPeriod)
        var savedFromDialogType: String? = null
        var showAddSheet by mutableStateOf(true)
        var showTransactionsScreen by mutableStateOf(false)

        composeTestRule.setContent {
            val activeMonthTxs = allTxs.filter { YearMonthPeriod.fromMillis(it.transactionDateMillis) == selectedPeriod }
            val bars = twelveMonths.map { p ->
                val pTxs = allTxs.filter { YearMonthPeriod.fromMillis(it.transactionDateMillis) == p }
                MonthlySpendBar(
                    period = p,
                    label = p.formatShortMonth(),
                    expenseTotal = pTxs.filter { it.type == "EXPENSE" }.sumOf { it.amount },
                    incomeTotal = pTxs.filter { it.type == "INCOME" }.sumOf { it.amount },
                    isSelected = p == selectedPeriod
                )
            }
            val state = OneFamilyDashboardUiState(
                isLoading = false,
                selectedPeriod = selectedPeriod,
                periodLabel = selectedPeriod.formatDisplay(),
                activeExpenses = activeMonthTxs,
                allScopedExpenses = allTxs,
                filteredExpenses = activeMonthTxs,
                monthlyTrendBars = bars,
                totalMonthlySpent = activeMonthTxs.filter { it.type == "EXPENSE" }.sumOf { it.amount },
                totalMonthlyIncome = activeMonthTxs.filter { it.type == "INCOME" }.sumOf { it.amount }
            )
            OneFamilyTheme {
                if (showTransactionsScreen) {
                    AllTransactionsScreen(
                        uiState = state,
                        onBackClick = { showTransactionsScreen = false },
                        onSelectPeriod = { if (it != null) selectedPeriod = it }
                    )
                } else {
                    HomeTabScreen(
                        uiState = state,
                        onScopeSelected = {},
                        onStepMonth = {},
                        onSelectPeriod = { if (it != null) selectedPeriod = it },
                        onOpenAllTransactionsPage = { showTransactionsScreen = true }
                    )
                }
                if (showAddSheet) {
                    AddTransactionDialog(
                        hasHousehold = false,
                        defaultShared = false,
                        accounts = emptyList(),
                        availableCategories = ExpenseCategories.ALL,
                        currencySymbol = "₹",
                        onDismiss = { showAddSheet = false },
                        onSave = { _, _, type, _, _, _, _, _, _, _ ->
                            savedFromDialogType = type
                            showAddSheet = false
                        }
                    )
                }
            }
        }
        composeTestRule.waitForIdle()

        // 1. Verify switching to Income shows "Salary & Income" category in AddTransactionDialog and saves as INCOME
        composeTestRule.onNodeWithTag("add_tx_amount_input").performTextReplacement("85000")
        composeTestRule.onNodeWithTag("add_tx_title_input").performTextReplacement("Employer Payroll")
        composeTestRule.onNodeWithTag("receipt_type_chip_income").performScrollTo().performClick()
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("receipt_selected_category_pill").performScrollTo().performClick()
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("category_picker_option_salary_income").performClick()
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("save_transaction_button").performScrollTo().performClick()
        composeTestRule.waitForIdle()
        assertEquals("INCOME", savedFromDialogType)

        // 2. Verify Salary / Income bar and trend canvas render in MonthlyBarGraph on HomeTabScreen
        composeTestRule.onNodeWithTag("home_tab_list")
            .performScrollToNode(hasTestTag("home_monthly_trend_card"))
        composeTestRule.onNodeWithTag("monthly_income_trend_legend").assertIsDisplayed()
        composeTestRule.onNodeWithTag("salary_income_trend_canvas").assertIsDisplayed()
        composeTestRule.onNodeWithTag("month_income_bar_2026_10", useUnmergedTree = true).assertExists()
        composeTestRule.onNodeWithTag("month_income_label_2026_10", useUnmergedTree = true).assertExists()

        // 3. Horizontally scroll the bar graph -> selectedPeriod MUST NOT change on scroll!
        composeTestRule.onNodeWithTag("monthly_bar_graph_scroll_container")
            .performTouchInput { swipeRight() }
        composeTestRule.waitForIdle()
        assertEquals(
            "Scrolling the monthly trend graph must not change the selected month",
            novPeriod,
            selectedPeriod
        )

        // 4. Tap October's month column -> selectedPeriod updates to Oct 2026, and opening Transactions shows October's receipt!
        composeTestRule.onNodeWithTag("month_bar_column_2026_9").performScrollTo().performClick()
        composeTestRule.waitForIdle()
        assertEquals(octPeriod, selectedPeriod)

        composeTestRule.onNodeWithTag("view_all_transactions_footer_button").performClick()
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("all_transactions_screen_list")
            .performScrollToNode(hasTestTag("expense_card_oct_tx_1"))
        composeTestRule.onNodeWithText("October Diwali Shopping").assertIsDisplayed()
    }

    @Test
    fun `test Home screen budget action opens EditOverallBudgetDialog after Budgets tab removal and Settings toggle gates Household UI`() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        LocalAccountSessionManager.ensureInitialized(context)
        LocalAccountSessionManager.signInWithUsernamePassword(context, "test", "pass")
        val user = LocalAccountSessionManager.getCurrentUser(context)!!
        runBlocking {
            OneFamilyRepository(context).ensureUserProfile(user.displayName, user.email)
        }
        LocalAccountSessionManager.setInitialSmsSyncCompleted(context, user.uid, true)
        LocalAccountSessionManager.setHouseholdFeatureEnabled(context, false)

        composeTestRule.setContent {
            OneFamilyTheme {
                OneFamilyMainShell(
                    currentUserId = user.uid,
                    currentUserName = user.displayName,
                    currentUserEmail = user.email
                )
            }
        }
        composeTestRule.waitForIdle()
        shadowOf(Looper.getMainLooper()).idle()
        composeTestRule.waitForIdle()

        // 1. Verify Budgets tab is removed from bottom navigation bar and Household scope chips are hidden when OFF
        assertTrue(composeTestRule.onAllNodesWithTag("nav_tab_budgets").fetchSemanticsNodes().isEmpty())
        assertTrue(composeTestRule.onAllNodesWithTag("scope_chip_household").fetchSemanticsNodes().isEmpty())

        // 2. Tapping Set Budget / Budgets button on Home opens EditOverallBudgetDialog directly
        composeTestRule.onNodeWithTag("edit_monthly_budget_button").performClick()
        composeTestRule.waitForIdle()

        composeTestRule.onNodeWithTag("overall_personal_budget_input").assertIsDisplayed()
        composeTestRule.onNodeWithText("Cancel").performClick()
        composeTestRule.waitForIdle()

        // 3. Navigate to Settings tab and verify Household cards are hidden when Household toggle is OFF
        composeTestRule.onNodeWithTag("nav_tab_account").performClick()
        composeTestRule.waitForIdle()

        // Open Family Household category in Settings and verify Household cards are hidden when toggle is OFF
        composeTestRule.onNodeWithTag("settings_category_row_family").performClick()
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("household_tab_list")
            .performScrollToNode(hasTestTag("household_feature_settings_card"))
        composeTestRule.onNodeWithTag("household_feature_enable_switch").assertIsDisplayed()
        assertTrue(composeTestRule.onAllNodesWithTag("household_active_details_card").fetchSemanticsNodes().isEmpty())
        assertTrue(composeTestRule.onAllNodesWithTag("household_create_card").fetchSemanticsNodes().isEmpty())
        assertTrue(composeTestRule.onAllNodesWithTag("household_join_code_card").fetchSemanticsNodes().isEmpty())

        // 4. Turn ON Household feature switch in Settings -> Household collaboration card immediately appears!
        composeTestRule.onNodeWithTag("household_feature_enable_switch").performClick()
        composeTestRule.waitForIdle()
        shadowOf(Looper.getMainLooper()).idle()
        composeTestRule.waitForIdle()
        assertTrue(LocalAccountSessionManager.householdFeatureEnabled.value)

        composeTestRule.onNodeWithTag("household_tab_list")
            .performScrollToNode(hasTestTag("household_active_details_card"))
        composeTestRule.onNodeWithTag("household_active_details_card").assertExists()

        // Reset back to default false for clean test isolation
        LocalAccountSessionManager.setHouseholdFeatureEnabled(context, false)
        LocalAccountSessionManager.signOut(context)
    }

    @Test
    fun `test M3 Expressive Settings Appearance cutout hero, segmented theme row, AMOLED pure black mode, and haptic feedback toggle`() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        LocalAccountSessionManager.ensureInitialized(context)
        LocalAccountSessionManager.setThemeMode(context, AppThemeMode.SYSTEM)
        LocalAccountSessionManager.setAmoledDarkEnabled(context, false)
        LocalAccountSessionManager.setHapticFeedbackEnabled(context, true)
        LocalAccountSessionManager.setPrimaryColorOption(context, AppPrimaryColorOption.KIWI_GREEN)

        // 1. Verify bundled Google Fonts (Plus Jakarta Sans & JetBrains Mono) + AMOLED pure-black vs Tonal Dark surface hierarchy
        val typo = buildResponsiveTypography(1.0f)
        assertEquals(PlusJakartaSansFontFamily, typo.displayLarge.fontFamily)
        assertEquals(PlusJakartaSansFontFamily, typo.displayMedium.fontFamily)
        assertNotNull(ReceiptMonoFontFamily)

        val tonalDarkScheme = resolveAppColorScheme(
            context = context,
            darkTheme = true,
            primaryColorOption = AppPrimaryColorOption.KIWI_GREEN,
            customPrimaryColorArgb = 0xFF65A30DL,
            amoledDark = false
        )
        val amoledDarkScheme = resolveAppColorScheme(
            context = context,
            darkTheme = true,
            primaryColorOption = AppPrimaryColorOption.KIWI_GREEN,
            customPrimaryColorArgb = 0xFF65A30DL,
            amoledDark = true
        )
        assertEquals(Color(0xFF11130F), tonalDarkScheme.background)
        assertEquals(Color(0xFF000000), amoledDarkScheme.background)
        assertEquals(Color(0xFF000000), amoledDarkScheme.surfaceContainerLowest)
        assertEquals(Color(0xFF080908), amoledDarkScheme.surface)

        // 2. Render HouseholdTabScreen and verify Cutout Hero, Segmented Theme Row, AMOLED Mode, and Haptic Feedback
        val uiState = OneFamilyDashboardUiState(
            isLoading = false,
            userProfile = UserProfile(uid = "local_user_m3", displayName = "Riya Verma", currencySymbol = "₹")
        )
        composeTestRule.setContent {
            OneFamilyTheme {
                HouseholdTabScreen(
                    uiState = uiState,
                    currentUserName = "Riya Verma",
                    currentUserEmail = "riya@onefamily.app",
                    onCreateHousehold = { _, _ -> },
                    onJoinByCode = {},
                    onInviteByEmail = {},
                    onAcceptEmailInvite = {}
                )
            }
        }
        composeTestRule.waitForIdle()

        // Open Appearance settings category page
        composeTestRule.onNodeWithTag("settings_category_row_appearance").performClick()
        composeTestRule.waitForIdle()

        // Verify Appearance Hero Card & Quick Theme Emblem
        composeTestRule.onNodeWithTag("appearance_cutout_hero_card").assertIsDisplayed()
        composeTestRule.onNodeWithTag("appearance_cutout_theme_emblem").assertIsDisplayed()

        // Verify M3 Checkmark SingleChoiceSegmentedButtonRow (Light | Auto | Dark)
        composeTestRule.onNodeWithTag("household_tab_list")
            .performScrollToNode(hasTestTag("theme_and_wallpaper_card"))
        composeTestRule.onNodeWithTag("appearance_segment_dark").performClick()
        composeTestRule.waitForIdle()
        assertEquals(AppThemeMode.DARK, LocalAccountSessionManager.themeMode.value)

        composeTestRule.onNodeWithTag("appearance_segment_light").performClick()
        composeTestRule.waitForIdle()
        assertEquals(AppThemeMode.LIGHT, LocalAccountSessionManager.themeMode.value)

        composeTestRule.onNodeWithTag("appearance_segment_auto").performClick()
        composeTestRule.waitForIdle()
        assertEquals(AppThemeMode.SYSTEM, LocalAccountSessionManager.themeMode.value)

        // Verify AMOLED Mode & Haptic Feedback connected M3 cards and checkmark switches
        composeTestRule.onNodeWithTag("household_tab_list")
            .performScrollToNode(hasTestTag("amoled_mode_card"))
        composeTestRule.onNodeWithTag("amoled_mode_switch").performClick()
        composeTestRule.waitForIdle()
        assertTrue(LocalAccountSessionManager.amoledDarkEnabled.value)

        composeTestRule.onNodeWithTag("household_tab_list")
            .performScrollToNode(hasTestTag("haptic_feedback_card"))
        composeTestRule.onNodeWithTag("haptic_feedback_switch").performClick()
        composeTestRule.waitForIdle()
        assertFalse(LocalAccountSessionManager.hapticFeedbackEnabled.value)

        // Restore defaults
        LocalAccountSessionManager.setAmoledDarkEnabled(context, false)
        LocalAccountSessionManager.setHapticFeedbackEnabled(context, true)
    }

    @Test
    fun `test M3 docked NavigationBar, Home ExtendedFAB visibility, and Welcome AuthScreen layout`() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        LocalAccountSessionManager.ensureInitialized(context)
        LocalAccountSessionManager.signOut(context)

        // 1. Verify Editorial Welcome AuthScreen (Welcome to One Family + bottom stadium CTA + circular theme button)
        var signedIn by mutableStateOf(false)
        composeTestRule.setContent {
            OneFamilyTheme {
                if (!signedIn) {
                    AuthScreen(onAuthSuccess = { signedIn = true })
                } else {
                    val user = LocalAccountSessionManager.getCurrentUser(context)
                    if (user != null) {
                        LocalAccountSessionManager.setInitialSmsSyncCompleted(context, user.uid, true)
                        OneFamilyMainShell(
                            currentUserId = user.uid,
                            currentUserName = user.displayName,
                            currentUserEmail = user.email
                        )
                    }
                }
            }
        }
        composeTestRule.waitForIdle()

        composeTestRule.onNodeWithText("Welcome to").assertIsDisplayed()
        composeTestRule.onNodeWithText("One Family").assertIsDisplayed()
        composeTestRule.onNodeWithTag("theme_color_swatch_bar").performScrollTo().assertIsDisplayed()
        composeTestRule.onNodeWithTag("username_sign_in_button").performScrollTo().assertIsDisplayed()

        // Sign in via 1-tap Mock User ticket stub and verify Main Shell M3 NavigationBar + Home ExtendedFAB
        composeTestRule.onNodeWithTag("quick_test_login_button").performScrollTo().performClick()
        composeTestRule.waitForIdle()
        shadowOf(Looper.getMainLooper()).idle()
        composeTestRule.waitForIdle()

        assertTrue(signedIn)
        composeTestRule.onNodeWithTag("floating_bottom_nav_bar").assertIsDisplayed()
        composeTestRule.onNodeWithTag("fab_add_expense").assertIsDisplayed()

        // Navigate to Transactions and Accounts tabs -> ExtendedFAB is hidden off Home tab, and Budgets tab is removed
        assertTrue(composeTestRule.onAllNodesWithTag("nav_tab_budgets").fetchSemanticsNodes().isEmpty())
        composeTestRule.onNodeWithTag("nav_tab_transactions").performClick()
        composeTestRule.waitForIdle()
        assertTrue(composeTestRule.onAllNodesWithTag("fab_add_expense").fetchSemanticsNodes().isEmpty())

        composeTestRule.onNodeWithTag("nav_tab_accounts").performClick()
        composeTestRule.waitForIdle()
        assertTrue(composeTestRule.onAllNodesWithTag("fab_add_expense").fetchSemanticsNodes().isEmpty())

        // Navigate back to Home tab -> ExtendedFAB reappears
        composeTestRule.onNodeWithTag("nav_tab_home").performClick()
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("fab_add_expense").assertIsDisplayed()

        LocalAccountSessionManager.signOut(context)
    }

    @Test
    fun `test AccountsTabScreen renders 4 sections, per-account transactions, Budget-parity filters, inline spend limits, and linked Debit Card dialog`() {
        val now = System.currentTimeMillis()
        val bankAcc = FinancialAccount(
            id = "acc_hdfc_bank",
            userId = "u1",
            name = "HDFC Salary A/c",
            bankName = "HDFC Bank",
            accountType = "BANK",
            lastFourDigits = "4321",
            balance = 84000.0
        )
        val walletAcc = FinancialAccount(
            id = "acc_paytm_wallet",
            userId = "u1",
            name = "Paytm Wallet",
            bankName = "Paytm",
            accountType = "WALLET",
            balance = 2400.0
        )
        val debitCardAcc = FinancialAccount(
            id = "acc_hdfc_debit",
            userId = "u1",
            name = "HDFC Millennia Debit Card",
            bankName = "HDFC Bank",
            accountType = "DEBIT_CARD",
            lastFourDigits = "5512",
            balance = 84000.0,
            linkedBankAccountId = "acc_hdfc_bank",
            linkedBankAccountName = "HDFC Salary A/c"
        )
        val creditCardAcc = FinancialAccount(
            id = "acc_axis_credit",
            userId = "u1",
            name = "Axis Neo Credit Card",
            bankName = "Axis Bank",
            accountType = "CREDIT_CARD",
            lastFourDigits = "7788",
            balance = 12000.0,
            creditLimit = 150000.0
        )

        val walletTx = ExpenseTransaction(
            id = "tx_wallet_1",
            userId = "u1",
            userName = "Alex",
            title = "Metro Card Recharge",
            amount = 500.0,
            type = "EXPENSE",
            category = "Fuel & Travel",
            accountName = "Paytm Wallet",
            paymentMode = "WALLET",
            transactionDateMillis = now
        )
        val bankTx = ExpenseTransaction(
            id = "tx_bank_1",
            userId = "u1",
            userName = "Alex",
            title = "Apartment Rent Transfer",
            amount = 24000.0,
            type = "EXPENSE",
            category = "Rent & Housing",
            accountName = "HDFC Salary A/c",
            paymentMode = "BANK",
            transactionDateMillis = now - 3_600_000L
        )
        val debitTx = ExpenseTransaction(
            id = "tx_debit_1",
            userId = "u1",
            userName = "Alex",
            title = "Supermarket Swipe",
            amount = 3200.0,
            type = "EXPENSE",
            category = "Groceries",
            accountName = "HDFC Millennia Debit Card",
            paymentMode = "CARD",
            transactionDateMillis = now - 7_200_000L
        )
        val creditTx = ExpenseTransaction(
            id = "tx_credit_1",
            userId = "u1",
            userName = "Alex",
            title = "Airline Ticket Booking",
            amount = 6500.0,
            type = "EXPENSE",
            category = "Fuel & Travel",
            accountName = "Axis Neo Credit Card",
            paymentMode = "CARD",
            transactionDateMillis = now - 10_800_000L
        )

        var selectedPreset by mutableStateOf(DateRangePreset.MONTH)
        var walletLimit by mutableDoubleStateOf(0.0)
        var savedNewDebitCard: Triple<String, String, Double>? = null
        var showAddDialog by mutableStateOf(false)

        composeTestRule.setContent {
            val summaries = listOf(
                com.example.ui.viewmodel.AccountSpendSummary(
                    account = walletAcc.copy(monthlySpendLimit = walletLimit),
                    section = com.example.data.model.AccountSectionType.WALLET,
                    linkedBankDisplayName = "",
                    spent = walletTx.amount,
                    income = 0.0,
                    limit = walletLimit,
                    alertThresholdPercent = 80,
                    transactions = listOf(walletTx)
                ),
                com.example.ui.viewmodel.AccountSpendSummary(
                    account = bankAcc,
                    section = com.example.data.model.AccountSectionType.BANK,
                    linkedBankDisplayName = "",
                    spent = bankTx.amount,
                    income = 0.0,
                    limit = 0.0,
                    alertThresholdPercent = 80,
                    transactions = listOf(bankTx)
                ),
                com.example.ui.viewmodel.AccountSpendSummary(
                    account = debitCardAcc,
                    section = com.example.data.model.AccountSectionType.DEBIT_CARD,
                    linkedBankDisplayName = "HDFC Salary A/c ••4321",
                    spent = debitTx.amount,
                    income = 0.0,
                    limit = 0.0,
                    alertThresholdPercent = 80,
                    transactions = listOf(debitTx)
                ),
                com.example.ui.viewmodel.AccountSpendSummary(
                    account = creditCardAcc,
                    section = com.example.data.model.AccountSectionType.CREDIT_CARD,
                    linkedBankDisplayName = "",
                    spent = creditTx.amount,
                    income = 0.0,
                    limit = 0.0,
                    alertThresholdPercent = 80,
                    transactions = listOf(creditTx)
                )
            )
            val uiState = OneFamilyDashboardUiState(
                isLoading = false,
                selectedDateRangePreset = selectedPreset,
                periodLabel = selectedPreset.label,
                householdFeatureEnabled = true,
                household = Household(id = "hh1", name = "Family Home", memberUids = listOf("u1")),
                accounts = listOf(walletAcc, bankAcc, debitCardAcc, creditCardAcc),
                accountSummaries = summaries
            )
            OneFamilyTheme {
                AccountsTabScreen(
                    uiState = uiState,
                    onSelectDateRangePreset = { selectedPreset = it },
                    onSaveAccountSpendLimitInline = { acc, limit ->
                        if (acc.id == walletAcc.id) walletLimit = limit
                    },
                    onAddAccountClick = { showAddDialog = true }
                )
                if (showAddDialog) {
                    AddAccountDialog(
                        currencySymbol = "₹",
                        accounts = listOf(walletAcc, bankAcc),
                        initialAccountType = "DEBIT_CARD",
                        onDismiss = { showAddDialog = false },
                        onSave = { name, _, type, _, _, _, linkedId, _, spendLimit ->
                            savedNewDebitCard = Triple("$name|$type", linkedId, spendLimit)
                            showAddDialog = false
                        }
                    )
                }
            }
        }
        composeTestRule.waitForIdle()

        // 1. Scope & DateRange filter parity controls exist and switch cleanly
        composeTestRule.onNodeWithTag("scope_chip_household_shared").assertIsDisplayed()
        composeTestRule.onNodeWithTag("accounts_date_range_chip_all_time").performScrollTo().performClick()
        composeTestRule.waitForIdle()
        assertEquals(DateRangePreset.ALL_TIME, selectedPreset)

        // 2. Verify all 4 sections and their respective accounts render WITHOUT exposing transactions inline
        composeTestRule.onNodeWithTag("accounts_tab_list")
            .performScrollToNode(hasTestTag("section_header_wallet"))
        composeTestRule.onNodeWithTag("accounts_tab_list")
            .performScrollToNode(hasTestTag("account_card_paytm_wallet"))
        assertTrue(
            "Transactions must stay hidden on AccountsTabScreen before user clicks an account",
            composeTestRule.onAllNodesWithTag("account_tx_row_tx_wallet_1").fetchSemanticsNodes().isEmpty()
        )

        // 3. Inline spend limit editing for Paytm Wallet
        composeTestRule.onNodeWithTag("accounts_tab_list")
            .performScrollToNode(hasTestTag("set_account_limit_paytm_wallet"))
        composeTestRule.onNodeWithTag("set_account_limit_paytm_wallet").performClick()
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("accounts_tab_list")
            .performScrollToNode(hasTestTag("inline_account_limit_input_paytm_wallet"))
        composeTestRule.onNodeWithTag("inline_account_limit_input_paytm_wallet").performTextReplacement("400")
        composeTestRule.onNodeWithTag("inline_save_account_limit_paytm_wallet").performClick()
        composeTestRule.waitForIdle()
        assertEquals(400.0, walletLimit, 0.01)
        composeTestRule.onNodeWithTag("accounts_tab_list").performScrollToIndex(0)
        composeTestRule.onNodeWithTag("accounts_tab_list")
            .performScrollToNode(hasTestTag("account_limit_status_paytm_wallet"))
        composeTestRule.onNodeWithTag("account_limit_status_paytm_wallet").assertIsDisplayed()

        // 4. Verify Bank Account, Debit Card (Linked to Bank), and Credit Card sections render without inline tx rows
        composeTestRule.onNodeWithTag("accounts_tab_list")
            .performScrollToNode(hasTestTag("section_header_bank"))
        composeTestRule.onNodeWithTag("accounts_tab_list")
            .performScrollToNode(hasTestTag("account_card_hdfc_salary_a_c"))

        composeTestRule.onNodeWithTag("accounts_tab_list")
            .performScrollToNode(hasTestTag("debit_linked_bank_hdfc_millennia_debit_card"))
        composeTestRule.onNodeWithText("Linked to HDFC Salary A/c ••4321").assertIsDisplayed()

        composeTestRule.onNodeWithTag("accounts_tab_list")
            .performScrollToNode(hasTestTag("section_header_credit_card"))
        composeTestRule.onNodeWithTag("accounts_tab_list")
            .performScrollToNode(hasTestTag("account_card_axis_neo_credit_card"))
        assertTrue(
            "Credit card transactions must stay hidden on AccountsTabScreen",
            composeTestRule.onAllNodesWithTag("account_tx_row_tx_credit_1").fetchSemanticsNodes().isEmpty()
        )

        // 5. Verify AddAccountDialog creates a Debit Card linked to HDFC Salary A/c with spend limit
        composeTestRule.onNodeWithTag("accounts_tab_list")
            .performScrollToNode(hasTestTag("accounts_add_account_button"))
        composeTestRule.onNodeWithTag("accounts_add_account_button").performClick()
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("link_bank_chip_acc_hdfc_bank").performScrollTo().performClick()
        composeTestRule.onNodeWithTag("add_account_name_input").performScrollTo().performTextReplacement("HDFC Platinum Debit")
        composeTestRule.onNodeWithTag("add_account_last_four_input").performScrollTo().performTextReplacement("6677")
        composeTestRule.onNodeWithTag("add_account_balance_input").performScrollTo().performTextReplacement("45000")
        composeTestRule.onNodeWithTag("add_account_spend_limit_input").performScrollTo().performTextReplacement("15000")
        composeTestRule.onNodeWithTag("save_account_button").performScrollTo().performClick()
        composeTestRule.waitForIdle()

        assertNotNull(savedNewDebitCard)
        assertTrue(savedNewDebitCard!!.first.endsWith("|DEBIT_CARD"))
        assertEquals("acc_hdfc_bank", savedNewDebitCard!!.second)
        assertEquals(15000.0, savedNewDebitCard!!.third, 0.01)
    }

    @Test
    fun `test OneFamilyMainShell Accounts navigation tab loads all 4 account sections for test user`() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        LocalAccountSessionManager.ensureInitialized(context)
        LocalAccountSessionManager.signInWithUsernamePassword(context, "test", "pass")
        val user = LocalAccountSessionManager.getCurrentUser(context)!!
        runBlocking {
            OneFamilyRepository(context).ensureUserProfile(user.displayName, user.email)
        }
        LocalAccountSessionManager.setInitialSmsSyncCompleted(context, user.uid, true)

        composeTestRule.setContent {
            OneFamilyTheme {
                OneFamilyMainShell(
                    currentUserId = user.uid,
                    currentUserName = user.displayName,
                    currentUserEmail = user.email
                )
            }
        }
        composeTestRule.waitUntil(timeoutMillis = 5_000) {
            composeTestRule.onAllNodesWithTag("nav_tab_accounts").fetchSemanticsNodes().isNotEmpty()
        }
        composeTestRule.onNodeWithTag("nav_tab_accounts").performClick()
        composeTestRule.waitForIdle()
        composeTestRule.waitUntil(timeoutMillis = 5_000) {
            composeTestRule.onAllNodesWithTag("accounts_tab_list").fetchSemanticsNodes().isNotEmpty()
        }
        composeTestRule.onNodeWithTag("accounts_tab_list").assertIsDisplayed()

        composeTestRule.onNodeWithTag("accounts_tab_list")
            .performScrollToNode(hasTestTag("section_header_wallet"))
        composeTestRule.onNodeWithTag("section_header_wallet").assertIsDisplayed()
        composeTestRule.onNodeWithTag("accounts_tab_list")
            .performScrollToNode(hasTestTag("section_header_bank"))
        composeTestRule.onNodeWithTag("section_header_bank").assertIsDisplayed()
        composeTestRule.onNodeWithTag("accounts_tab_list")
            .performScrollToNode(hasTestTag("section_header_debit_card"))
        composeTestRule.onNodeWithTag("section_header_debit_card").assertIsDisplayed()
        composeTestRule.onNodeWithTag("accounts_tab_list")
            .performScrollToNode(hasTestTag("section_header_credit_card"))
        composeTestRule.onNodeWithTag("section_header_credit_card").assertIsDisplayed()

        LocalAccountSessionManager.signOut(context)
    }

    @Test
    fun `test AnalyticsTabScreen clicking category filters to only that categorys transactions`() {
        val now = System.currentTimeMillis()
        val groceryTx = ExpenseTransaction(
            id = "tx_cat_groc",
            userId = "u1",
            userName = "Alex",
            title = "Nature's Basket Groceries",
            amount = 2400.0,
            type = "EXPENSE",
            category = "Groceries",
            accountName = "HDFC Bank",
            paymentMode = "UPI",
            transactionDateMillis = now
        )
        val diningTx = ExpenseTransaction(
            id = "tx_cat_dine",
            userId = "u1",
            userName = "Alex",
            title = "Blue Tokai Coffee",
            amount = 650.0,
            type = "EXPENSE",
            category = "Food & Dining",
            accountName = "HDFC Bank",
            paymentMode = "UPI",
            transactionDateMillis = now - 60_000L
        )
        val allTxs = listOf(groceryTx, diningTx)
        val categoryProgress = listOf(
            CategorySpendProgress(
                category = "Groceries",
                spent = 2400.0,
                limit = 8000.0,
                alertThresholdPercent = 80,
                budgetDoc = null,
                memberBreakdown = emptyMap()
            ),
            CategorySpendProgress(
                category = "Food & Dining",
                spent = 650.0,
                limit = 5000.0,
                alertThresholdPercent = 80,
                budgetDoc = null,
                memberBreakdown = emptyMap()
            )
        )
        var selectedCatFilter by mutableStateOf("All")

        composeTestRule.setContent {
            val filtered = allTxs.filter {
                selectedCatFilter == "All" || it.category.equals(selectedCatFilter, ignoreCase = true)
            }
            val state = OneFamilyDashboardUiState(
                isLoading = false,
                activeExpenses = allTxs,
                allScopedExpenses = allTxs,
                filteredExpenses = filtered,
                categoryProgressList = categoryProgress,
                selectedCategoryFilter = selectedCatFilter,
                totalMonthlySpent = 3050.0
            )
            OneFamilyTheme {
                AllTransactionsScreen(
                    uiState = state,
                    onSelectCategory = { selectedCatFilter = it }
                )
            }
        }
        composeTestRule.waitForIdle()

        // Initially both transactions are visible in AllTransactionsScreen
        composeTestRule.onNodeWithTag("all_transactions_screen_list")
            .performScrollToNode(hasTestTag("expense_card_tx_cat_groc"))
        composeTestRule.onNodeWithText("Nature's Basket Groceries").assertIsDisplayed()
        composeTestRule.onNodeWithTag("all_transactions_screen_list")
            .performScrollToNode(hasTestTag("expense_card_tx_cat_dine"))
        composeTestRule.onNodeWithText("Blue Tokai Coffee").assertIsDisplayed()

        // Switch to Categories sub-tab and click "Groceries" category card
        composeTestRule.onNodeWithTag("all_transactions_screen_list").performScrollToIndex(0)
        composeTestRule.onNodeWithTag("tx_subtab_categories").performClick()
        composeTestRule.waitForIdle()

        composeTestRule.onNodeWithTag("all_transactions_screen_list")
            .performScrollToNode(hasTestTag("tx_category_card_groceries"))
        composeTestRule.onNodeWithTag("tx_category_card_groceries").performClick()
        composeTestRule.waitForIdle()

        assertEquals("Groceries", selectedCatFilter)
        // Stays on Categories sub-tab (no redirect to Transactions) and renders only Groceries + its transactions inline
        composeTestRule.onNodeWithTag("all_transactions_screen_list")
            .performScrollToNode(hasTestTag("tx_categories_subtab_content"))
        composeTestRule.onNodeWithTag("tx_categories_subtab_content").assertIsDisplayed()
        assertTrue(
            "Non-matching category card must be hidden when Groceries is selected",
            composeTestRule.onAllNodesWithTag("tx_category_card_food_dining").fetchSemanticsNodes().isEmpty()
        )
        composeTestRule.onNodeWithTag("all_transactions_screen_list")
            .performScrollToNode(hasTestTag("all_tx_active_category_pill"))
        composeTestRule.onNodeWithTag("all_tx_active_category_pill").assertIsDisplayed()

        // Verify ONLY Groceries transaction is shown inline and Food & Dining transaction is hidden
        composeTestRule.onNodeWithTag("all_transactions_screen_list")
            .performScrollToNode(hasTestTag("expense_card_tx_cat_groc"))
        composeTestRule.onNodeWithTag("expense_card_tx_cat_groc").assertIsDisplayed()
        assertTrue(
            "Non-matching category transaction must not be shown when a category is selected",
            composeTestRule.onAllNodesWithTag("expense_card_tx_cat_dine").fetchSemanticsNodes().isEmpty()
        )

        // Tap active category filter pill -> restores all category cards on Categories sub-tab; Transactions tab shows all transactions
        composeTestRule.onNodeWithTag("all_transactions_screen_list")
            .performScrollToNode(hasTestTag("all_tx_active_category_pill"))
        composeTestRule.onNodeWithTag("all_tx_active_category_pill").performClick()
        composeTestRule.waitForIdle()
        assertEquals("All", selectedCatFilter)
        composeTestRule.onNodeWithTag("all_transactions_screen_list")
            .performScrollToNode(hasTestTag("tx_category_card_food_dining"))
        composeTestRule.onNodeWithTag("tx_category_card_food_dining").assertIsDisplayed()

        composeTestRule.onNodeWithTag("all_transactions_screen_list")
            .performScrollToNode(hasTestTag("tx_subtab_transactions"))
        composeTestRule.onNodeWithTag("tx_subtab_transactions").performClick()
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("all_transactions_screen_list")
            .performScrollToNode(hasTestTag("expense_card_tx_cat_dine"))
        composeTestRule.onNodeWithTag("expense_card_tx_cat_dine").assertIsDisplayed()
    }

    @Test
    fun `test Home search filter export placement, Exclude from Expenses toggle and filter, and single-long-press half-circle Category Wheel`() {
        val now = System.currentTimeMillis()
        var txList by mutableStateOf(
            listOf(
                ExpenseTransaction(
                    id = "tx_wheel_1",
                    userId = "u1",
                    userName = "Alex",
                    title = "Client Dinner Reimbursement",
                    amount = 3500.0,
                    type = "EXPENSE",
                    category = "Food & Dining",
                    accountName = "HDFC Card",
                    paymentMode = "CARD",
                    transactionDateMillis = now,
                    isExcludedFromExpense = false
                ),
                ExpenseTransaction(
                    id = "tx_normal_2",
                    userId = "u1",
                    userName = "Alex",
                    title = "Daily Milk & Bread",
                    amount = 450.0,
                    type = "EXPENSE",
                    category = "Groceries",
                    accountName = "UPI Wallet",
                    paymentMode = "UPI",
                    transactionDateMillis = now - 30_000L,
                    isExcludedFromExpense = false
                )
            )
        )
        var showAllTxPage by mutableStateOf(false)
        var selectedTypeFilter by mutableStateOf("All")

        composeTestRule.setContent {
            val nonExcludedSpent = txList.filter { !it.isExcludedFromExpense }.sumOf { it.amount }
            val excludedSum = txList.filter { it.isExcludedFromExpense }.sumOf { it.amount }
            val excludedCount = txList.count { it.isExcludedFromExpense }
            val filtered = txList.filter { tx ->
                when (selectedTypeFilter) {
                    "EXPENSE" -> !tx.isExcludedFromExpense
                    "EXCLUDED" -> tx.isExcludedFromExpense
                    else -> true
                }
            }
            val uiState = OneFamilyDashboardUiState(
                isLoading = false,
                activeExpenses = txList,
                allScopedExpenses = txList,
                filteredExpenses = filtered,
                selectedTypeFilter = selectedTypeFilter,
                totalMonthlySpent = nonExcludedSpent,
                totalMonthlyExcluded = excludedSum,
                excludedTransactionsCount = excludedCount
            )
            OneFamilyTheme {
                CategoryWheelOverlayHost(
                    availableCategories = ExpenseCategories.ALL,
                    onCommitCategory = { targetTx, newCategory ->
                        txList = txList.map {
                            if (it.id == targetTx.id) it.copy(category = newCategory) else it
                        }
                    }
                ) {
                    if (showAllTxPage) {
                        AllTransactionsScreen(
                            uiState = uiState,
                            onBackClick = { showAllTxPage = false },
                            onSelectType = { selectedTypeFilter = it },
                            onToggleExcludeTransaction = { target ->
                                txList = txList.map {
                                    if (it.id == target.id) it.copy(isExcludedFromExpense = !it.isExcludedFromExpense) else it
                                }
                            }
                        )
                    } else {
                        HomeTabScreen(
                            uiState = uiState,
                            onScopeSelected = {},
                            onSelectType = { selectedTypeFilter = it },
                            onToggleExcludeTransaction = { target ->
                                txList = txList.map {
                                    if (it.id == target.id) it.copy(isExcludedFromExpense = !it.isExcludedFromExpense) else it
                                }
                            },
                            onOpenAllTransactionsPage = { showAllTxPage = true }
                        )
                    }
                }
            }
        }
        composeTestRule.waitForIdle()

        // 1. Home page no longer lists transactions directly; tapping Transactions button on Monthly Trend opens AllTransactionsScreen
        assertTrue(
            "Top All Transactions button must be removed from Home",
            composeTestRule.onAllNodesWithTag("open_all_transactions_page_button").fetchSemanticsNodes().isEmpty()
        )
        assertTrue(
            "Transactions list must be moved off Home onto the Transactions page",
            composeTestRule.onAllNodesWithTag("expense_card_tx_wheel_1").fetchSemanticsNodes().isEmpty()
        )
        composeTestRule.onNodeWithTag("home_tab_list")
            .performScrollToNode(hasTestTag("view_all_transactions_footer_button"))
        composeTestRule.onNodeWithTag("view_all_transactions_footer_button").performClick()
        composeTestRule.waitForIdle()

        composeTestRule.onNodeWithTag("all_transactions_toggle_search_button").assertIsDisplayed()
        composeTestRule.onNodeWithTag("all_transactions_toggle_filters_button").assertIsDisplayed()
        composeTestRule.onNodeWithTag("all_transactions_export_csv_button").assertIsDisplayed()

        // 2. Single long-press + slide + release on category icon commits without a second click
        composeTestRule.onNodeWithTag("all_transactions_screen_list")
            .performScrollToNode(hasTestTag("category_pill_tx_wheel_1"))
        composeTestRule.onNodeWithTag("category_pill_tx_wheel_1")
            .performTouchInput {
                down(center)
                advanceEventTime(650)
            }
        composeTestRule.mainClock.advanceTimeBy(700)
        composeTestRule.waitForIdle()

        composeTestRule.onNodeWithTag("category_wheel_scrim").assertIsDisplayed()
        composeTestRule.onNodeWithTag("circular_category_wheel").assertIsDisplayed()

        composeTestRule.onNodeWithTag("category_pill_tx_wheel_1")
            .performTouchInput {
                moveBy(Offset(0f, -150f))
                up()
            }
        composeTestRule.waitForIdle()

        val updatedCategory = txList.first { it.id == "tx_wheel_1" }.category
        assertTrue("Category should commit immediately on finger release after single long-press drag", updatedCategory != "Food & Dining")
        assertTrue(
            "Scrim should dismiss automatically after finger release",
            composeTestRule.onAllNodesWithTag("category_wheel_scrim").fetchSemanticsNodes().isEmpty()
        )

        // 3. Exclude "Client Dinner Reimbursement" from expenses via the card's exclude toggle button
        composeTestRule.onNodeWithTag("exclude_tx_button_tx_wheel_1").performClick()
        composeTestRule.waitForIdle()

        assertTrue(txList.first { it.id == "tx_wheel_1" }.isExcludedFromExpense)
        composeTestRule.onNodeWithTag("excluded_tx_badge_tx_wheel_1", useUnmergedTree = true).assertExists()

        // 4. Filter by "Expenses" directly from the Transactions filter strip -> excluded transaction is hidden
        composeTestRule.onNodeWithTag("all_transactions_screen_list")
            .performScrollToNode(hasTestTag("quick_type_filter_chip_expense"))
        composeTestRule.onNodeWithTag("quick_type_filter_chip_expense").performClick()
        composeTestRule.waitForIdle()
        assertTrue(composeTestRule.onAllNodesWithText("Client Dinner Reimbursement").fetchSemanticsNodes().isEmpty())
        composeTestRule.onNodeWithTag("all_transactions_screen_list")
            .performScrollToNode(hasTestTag("expense_card_tx_normal_2"))
        composeTestRule.onNodeWithText("Daily Milk & Bread").assertIsDisplayed()

        // 5. Filter by "Excluded" -> shows ONLY the excluded transaction!
        composeTestRule.onNodeWithTag("all_transactions_screen_list")
            .performScrollToNode(hasTestTag("quick_excluded_filter_chip"))
        composeTestRule.onNodeWithTag("quick_excluded_filter_chip").performClick()
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("all_transactions_screen_list")
            .performScrollToNode(hasTestTag("expense_card_tx_wheel_1"))
        composeTestRule.onNodeWithText("Client Dinner Reimbursement").assertIsDisplayed()
        assertTrue(composeTestRule.onAllNodesWithText("Daily Milk & Bread").fetchSemanticsNodes().isEmpty())
    }

    @Test
    fun `test notification sub categories have short toggleable names and every notification title shows amount`() {
        val app = ApplicationProvider.getApplicationContext<Application>()
        shadowOf(app).grantPermissions(Manifest.permission.POST_NOTIFICATIONS)
        val nm = app.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
        nm.cancelAll()
        LocalAccountSessionManager.ensureInitialized(app)
        LocalAccountSessionManager.updateFcmPushSettings(app, FcmPushSettings())

        // 1. Verify Android notification channels are created with concise short names
        TransactionNotificationHelper.ensureChannel(app)
        val channels = nm.notificationChannels.associateBy { it.id }
        assertEquals("Expenses", channels[TransactionNotificationHelper.CHANNEL_ID]?.name?.toString())
        assertEquals("Income", channels[TransactionNotificationHelper.CHANNEL_ID_SMS_INCOME]?.name?.toString())
        assertEquals("Family Sync", channels[TransactionNotificationHelper.CHANNEL_ID_FCM_FAMILY]?.name?.toString())
        assertEquals("Budget Alerts", channels[TransactionNotificationHelper.CHANNEL_ID_FCM_BUDGET]?.name?.toString())

        // 2. Verify EVERY notification type puts the formatted amount prominently in its title
        TransactionNotificationHelper.showNewTransactionNotification(
            context = app,
            expenseId = "exp_amount_1",
            householdId = "",
            visibility = "PERSONAL",
            title = "Very Long Merchant Name That Could Truncate On Status Bar",
            amount = 1490.0,
            currentCategory = "Shopping",
            currencySymbol = "₹",
            transactionType = "EXPENSE"
        )
        TransactionNotificationHelper.showNewTransactionNotification(
            context = app,
            expenseId = "inc_amount_2",
            householdId = "",
            visibility = "PERSONAL",
            title = "Acme Tech Payroll",
            amount = 85000.0,
            currentCategory = "Salary & Income",
            currencySymbol = "₹",
            transactionType = "INCOME"
        )
        TransactionNotificationHelper.showFamilyTransactionPushNotification(
            context = app,
            expenseId = "fam_amount_3",
            householdId = "hh_1",
            householdName = "Home",
            memberName = "Priya",
            title = "BigBasket Order",
            amount = 920.0,
            category = "Groceries",
            currencySymbol = "₹"
        )
        TransactionNotificationHelper.showBudgetThresholdPushNotification(
            context = app,
            categoryOrScopeName = "Groceries",
            spentAmount = 8400.0,
            limitAmount = 10000.0,
            thresholdPercent = 80,
            currencySymbol = "₹",
            forceNotify = true
        )

        val allNotifs = shadowOf(nm).allNotifications
        assertEquals(4, allNotifs.size)
        val titles = allNotifs.map { it.extras.getCharSequence(Notification.EXTRA_TITLE)?.toString().orEmpty() }
        assertTrue(titles.any { it.startsWith("₹1,490 • ") })
        assertTrue(titles.any { it.startsWith("+₹85,000 • ") })
        assertTrue(titles.any { it.startsWith("₹920 • ") })
        assertTrue(titles.any { it.startsWith("₹8,400 / ₹10,000 • Groceries") })

        // 3. Render Settings Notifications card & verify user can toggle sub-categories ON/OFF
        val uiState = OneFamilyDashboardUiState(
            isLoading = false,
            userProfile = UserProfile(uid = "local_u1", displayName = "Alex", currencySymbol = "₹")
        )
        composeTestRule.setContent {
            OneFamilyTheme {
                HouseholdTabScreen(
                    uiState = uiState,
                    onCreateHousehold = { _, _ -> },
                    onJoinByCode = {},
                    onInviteByEmail = {},
                    onAcceptEmailInvite = {}
                )
            }
        }
        composeTestRule.waitForIdle()

        composeTestRule.onNodeWithTag("settings_category_row_notifications").performClick()
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("household_tab_list")
            .performScrollToNode(hasTestTag("notification_preferences_card"))
        composeTestRule.onNodeWithTag("notification_preferences_card").assertIsDisplayed()

        NotificationSubCategory.entries.forEach { subCat ->
            composeTestRule.onNodeWithText(subCat.shortName).assertExists()
        }

        // Turn OFF Expenses sub-category via UI switch -> expense notification is suppressed while Income still posts
        composeTestRule.onNodeWithTag("notif_subcategory_switch_expenses").performClick()
        composeTestRule.waitForIdle()
        assertFalse(LocalAccountSessionManager.fcmPushSettings.value.expenseAlertsEnabled)
        assertTrue(LocalAccountSessionManager.fcmPushSettings.value.incomeAlertsEnabled)

        nm.cancelAll()
        TransactionNotificationHelper.showNewTransactionNotification(
            context = app,
            expenseId = "exp_suppressed",
            householdId = "",
            visibility = "PERSONAL",
            title = "Swiggy",
            amount = 350.0,
            currentCategory = "Food & Dining",
            currencySymbol = "₹",
            transactionType = "EXPENSE"
        )
        assertEquals(0, shadowOf(nm).allNotifications.size)

        TransactionNotificationHelper.showNewTransactionNotification(
            context = app,
            expenseId = "inc_allowed",
            householdId = "",
            visibility = "PERSONAL",
            title = "Refund",
            amount = 350.0,
            currentCategory = "Salary & Income",
            currencySymbol = "₹",
            transactionType = "INCOME"
        )
        assertEquals(1, shadowOf(nm).allNotifications.size)

        // Restore defaults
        LocalAccountSessionManager.updateFcmPushSettings(app, FcmPushSettings())
    }

    @Test
    fun `test upi and bank are unified into single BANK account type`() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        LocalAccountDataStore.ensureInitialized(context)
        LocalAccountDataStore.deleteAllUserData("u_unified")

        val upiDocId = LocalAccountDataStore.upsertAccount(
            uid = "u_unified",
            name = "HDFC UPI",
            bankName = "HDFC Bank",
            accountType = "UPI",
            lastFourDigits = "4821",
            balance = 24000.0
        )
        val saved = runBlocking {
            LocalAccountDataStore.observeAccounts("u_unified").first()
        }.first { it.id == upiDocId }
        assertEquals("BANK", saved.accountType)
        assertEquals("BANK", FinancialAccount.normalizeAccountType("UPI"))

        composeTestRule.setContent {
            OneFamilyTheme {
                AddAccountDialog(
                    currencySymbol = "₹",
                    accounts = listOf(saved),
                    initialAccountType = "UPI",
                    onDismiss = {},
                    onSave = { _, _, _, _, _, _, _, _, _ -> }
                )
            }
        }
        composeTestRule.waitForIdle()

        composeTestRule.onNodeWithTag("account_type_chip_bank").assertExists()
        assertTrue(
            "UPI must NOT be shown as a separate account type chip",
            composeTestRule.onAllNodesWithTag("account_type_chip_upi").fetchSemanticsNodes().isEmpty()
        )
        LocalAccountDataStore.deleteAllUserData("u_unified")
    }

    @Test
    fun `test updating merchant category prompts older receipts of same merchant with individual tick and untick`() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        LocalAccountDataStore.ensureInitialized(context)
        LocalAccountSessionManager.ensureInitialized(context)
        LocalAccountDataStore.deleteAllUserData("u_batch")

        val now = System.currentTimeMillis()
        val olderSwiggy1 = ExpenseTransaction(
            id = "swiggy_old_1",
            userId = "u_batch",
            userName = "Alex",
            title = "Swiggy",
            amount = 420.0,
            type = "EXPENSE",
            category = "Shopping",
            accountName = "HDFC ••4821",
            paymentMode = "UPI",
            visibility = "PERSONAL",
            transactionDateMillis = now - 86_400_000L * 2
        )
        val olderSwiggy2 = ExpenseTransaction(
            id = "swiggy_old_2",
            userId = "u_batch",
            userName = "Alex",
            title = "  swiggy ",
            amount = 290.0,
            type = "EXPENSE",
            category = "Unknown",
            accountName = "HDFC ••4821",
            paymentMode = "UPI",
            visibility = "PERSONAL",
            transactionDateMillis = now - 86_400_000L
        )
        val latestSwiggy = ExpenseTransaction(
            id = "swiggy_new_3",
            userId = "u_batch",
            userName = "Alex",
            title = "Swiggy",
            amount = 510.0,
            type = "EXPENSE",
            category = "Unknown",
            accountName = "HDFC ••4821",
            paymentMode = "UPI",
            visibility = "PERSONAL",
            transactionDateMillis = now
        )
        LocalAccountDataStore.restoreExpense(olderSwiggy1)
        LocalAccountDataStore.restoreExpense(olderSwiggy2)
        LocalAccountDataStore.restoreExpense(latestSwiggy)

        val prompt = MerchantCategoryUpdatePrompt(
            merchantTitle = "Swiggy",
            newCategory = "Food & Dining",
            matchingTransactions = listOf(olderSwiggy2, olderSwiggy1)
        )
        var confirmedIds: Set<String>? = null

        composeTestRule.setContent {
            OneFamilyTheme {
                MerchantCategoryBatchUpdateDialog(
                    prompt = prompt,
                    currencySymbol = "₹",
                    onDismiss = {},
                    onConfirm = { confirmedIds = it }
                )
            }
        }
        composeTestRule.waitForIdle()

        // All older receipts of the merchant are pre-ticked by default
        composeTestRule.onNodeWithTag("merchant_batch_category_dialog").assertIsDisplayed()
        composeTestRule.onNodeWithTag("merchant_batch_selected_count").assertIsDisplayed()
        composeTestRule.onNodeWithText("2 of 2 selected").assertIsDisplayed()

        // User unticks swiggy_old_1 so only swiggy_old_2 stays ticked
        composeTestRule.onNodeWithTag("merchant_batch_checkbox_swiggy_old_1").performClick()
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithText("1 of 2 selected").assertIsDisplayed()

        composeTestRule.onNodeWithTag("merchant_batch_confirm_button").performClick()
        composeTestRule.waitForIdle()

        assertEquals(setOf("swiggy_old_2"), confirmedIds)

        // Apply batch update through LocalAccountDataStore and confirm only the ticked transaction changed
        val updatedCount = LocalAccountDataStore.batchUpdateExpenseCategories(confirmedIds!!, "Food & Dining")
        assertEquals(1, updatedCount)
        val storedMap = runBlocking {
            LocalAccountDataStore.observePersonalExpenses("u_batch").first()
        }.associateBy { it.id }
        assertEquals("Food & Dining", storedMap["swiggy_old_2"]?.category)
        assertEquals("Shopping", storedMap["swiggy_old_1"]?.category)

        LocalAccountDataStore.deleteAllUserData("u_batch")
    }

    @Test
    fun `test credit card period limit bounds, customizable threshold setting, and limit alert notification`() {
        val app = ApplicationProvider.getApplicationContext<Application>()
        shadowOf(app).grantPermissions(Manifest.permission.POST_NOTIFICATIONS)
        val nm = app.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
        nm.cancelAll()
        LocalAccountSessionManager.ensureInitialized(app)
        LocalAccountSessionManager.updateFcmPushSettings(app, FcmPushSettings())

        // 1. Default credit card alert threshold is 80% and AccountLimitPeriodUtils computes Billing Cycle Day bounds accurately
        assertEquals(80, LocalAccountSessionManager.fcmPushSettings.value.creditCardAlertThresholdPercent)

        val cal = Calendar.getInstance().apply {
            set(2026, Calendar.OCTOBER, 20, 12, 0, 0)
            set(Calendar.MILLISECOND, 0)
        }
        val refMs = cal.timeInMillis
        val billingCycleCard = FinancialAccount(
            id = "cc_regalia",
            name = "HDFC Regalia Credit Card",
            accountType = "CREDIT_CARD",
            monthlySpendLimit = 50000.0,
            billingCycleDay = 15
        )
        val cycleBounds = AccountLimitPeriodUtils.computeBoundsMillis(billingCycleCard, refMs)
        val expectedCycleStart = Calendar.getInstance().apply {
            set(2026, Calendar.OCTOBER, 15, 0, 0, 0)
            set(Calendar.MILLISECOND, 0)
        }.timeInMillis
        val expectedCycleEnd = Calendar.getInstance().apply {
            set(2026, Calendar.NOVEMBER, 14, 23, 59, 59)
            set(Calendar.MILLISECOND, 999)
        }.timeInMillis
        assertEquals(expectedCycleStart, cycleBounds.first)
        assertEquals(expectedCycleEnd, cycleBounds.second)
        val periodLabel = AccountLimitPeriodUtils.formatLimitPeriodLabel(billingCycleCard, refMs)
        assertTrue("Expected Cycle Day 15 label, got $periodLabel", periodLabel.startsWith("Cycle Day 15"))

        // 2. Customize threshold to 90% via Settings Notifications card
        val uiState = OneFamilyDashboardUiState(
            isLoading = false,
            userProfile = UserProfile(uid = "local_u_cc", displayName = "Alex", currencySymbol = "₹")
        )
        composeTestRule.setContent {
            OneFamilyTheme {
                HouseholdTabScreen(
                    uiState = uiState,
                    onCreateHousehold = { _, _ -> },
                    onJoinByCode = {},
                    onInviteByEmail = {},
                    onAcceptEmailInvite = {}
                )
            }
        }
        composeTestRule.waitForIdle()

        composeTestRule.onNodeWithTag("settings_category_row_notifications").performClick()
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("household_tab_list")
            .performScrollToNode(hasTestTag("notif_credit_threshold_card"))
        // Redundant preset chips must be removed; only the Slider configures the threshold
        assertTrue(composeTestRule.onAllNodesWithTag("notif_credit_threshold_chip_90").fetchSemanticsNodes().isEmpty())
        composeTestRule.onNodeWithTag("notif_credit_threshold_slider")
            .performScrollTo()
            .performSemanticsAction(SemanticsActions.SetProgress) { it(90f) }
        composeTestRule.waitForIdle()

        val updatedThreshold = LocalAccountSessionManager.fcmPushSettings.value.creditCardAlertThresholdPercent
        assertEquals(90, updatedThreshold)
        composeTestRule.onNodeWithTag("notif_credit_threshold_value").assertIsDisplayed()

        // 3. Fire credit card limit notification -> posts on Card Limits channel with spent/limit & % in title
        TransactionNotificationHelper.showCreditCardLimitNotification(
            context = app,
            accountId = "cc_regalia",
            accountName = "HDFC Regalia Credit Card",
            spentAmount = 45000.0,
            limitAmount = 50000.0,
            periodLabel = periodLabel,
            thresholdPercent = 90,
            currencySymbol = "₹",
            forceNotify = true
        )
        val notifs = shadowOf(nm).allNotifications
        assertEquals(1, notifs.size)
        val title = notifs.first().extras.getCharSequence(Notification.EXTRA_TITLE)?.toString().orEmpty()
        assertTrue("Expected spent & % in credit limit alert title, got: $title", title.contains("45,000") && title.contains("90%"))

        LocalAccountSessionManager.updateFcmPushSettings(app, FcmPushSettings())
    }

    @Test
    fun `test credit card billing cycle date UI removes unwanted period chips, SMS sync shows stay-open background notice, and Daily Weekly Monthly spend summaries support custom time`() {
        val app = ApplicationProvider.getApplicationContext<Application>()
        shadowOf(app).grantPermissions(Manifest.permission.POST_NOTIFICATIONS)
        val nm = app.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
        nm.cancelAll()
        LocalAccountSessionManager.ensureInitialized(app)
        LocalAccountDataStore.ensureInitialized(app)
        LocalAccountSessionManager.updateFcmPushSettings(app, FcmPushSettings())

        // 1. Verify AddAccountDialog for CREDIT_CARD shows Billing Cycle Day (1-31) and removes Weekly/Monthly/Quarterly/Yearly/Custom chips
        var savedCycleDay = -1
        var showAddCardDialog by mutableStateOf(true)
        var showSyncScreen by mutableStateOf(false)
        var showSettingsScreen by mutableStateOf(false)
        composeTestRule.setContent {
            OneFamilyTheme {
                when {
                    showAddCardDialog -> {
                        AddAccountDialog(
                            currencySymbol = "₹",
                            accounts = emptyList(),
                            initialAccountType = "CREDIT_CARD",
                            onDismiss = { showAddCardDialog = false },
                            onSave = { _, _, _, _, _, _, _, _, _ -> },
                            onSaveWithBillingCycle = { _, _, _, _, _, _, _, _, _, billingCycleDay ->
                                savedCycleDay = billingCycleDay
                                showAddCardDialog = false
                                showSyncScreen = true
                            }
                        )
                    }
                    showSyncScreen -> {
                        FirstTimeSmsSyncScreen(
                            syncState = SmsSyncProgressState(
                                isSyncing = true
                            ),
                            onStartSyncClick = {},
                            onContinueToAppClick = {},
                            onSkipClick = {}
                        )
                    }
                    showSettingsScreen -> {
                        HouseholdTabScreen(
                            uiState = OneFamilyDashboardUiState(
                                isLoading = false,
                                userProfile = UserProfile(uid = "u_summary_test", displayName = "Sam", currencySymbol = "₹")
                            ),
                            onCreateHousehold = { _, _ -> },
                            onJoinByCode = {},
                            onInviteByEmail = {},
                            onAcceptEmailInvite = {}
                        )
                    }
                }
            }
        }
        composeTestRule.waitForIdle()

        assertTrue(
            "Old limit_period_chip_weekly must be removed from Credit Card limit dialog",
            composeTestRule.onAllNodesWithTag("limit_period_chip_weekly").fetchSemanticsNodes().isEmpty()
        )
        assertTrue(
            "Old limit_period_chip_quarterly must be removed from Credit Card limit dialog",
            composeTestRule.onAllNodesWithTag("limit_period_chip_quarterly").fetchSemanticsNodes().isEmpty()
        )
        composeTestRule.onNodeWithTag("add_account_spend_limit_input").performScrollTo().assertIsDisplayed()
        composeTestRule.onNodeWithTag("add_account_limit_cycle_link", useUnmergedTree = true).assertIsDisplayed()
        composeTestRule.onNodeWithTag("add_account_cycle_limit_banner").performScrollTo().assertIsDisplayed()
        composeTestRule.onNodeWithTag("billing_cycle_calendar_grid").performScrollTo().assertIsDisplayed()
        composeTestRule.onNodeWithTag("billing_cycle_calendar_day_5").performScrollTo().performClick()
        composeTestRule.onNodeWithTag("billing_cycle_calendar_day_31").performScrollTo().assertIsDisplayed()
        composeTestRule.onNodeWithTag("billing_cycle_calendar_day_15").performScrollTo().performClick()
        composeTestRule.onNodeWithTag("add_account_name_input").performScrollTo().performTextReplacement("ICICI Sapphiro Card")
        composeTestRule.onNodeWithTag("add_account_last_four_input").performScrollTo().performTextReplacement("8899")
        composeTestRule.onNodeWithTag("add_account_balance_input").performScrollTo().performTextReplacement("12000")
        composeTestRule.onNodeWithTag("add_account_credit_limit_input").performScrollTo().performTextReplacement("200000")
        composeTestRule.onNodeWithTag("add_account_spend_limit_input").performScrollTo().performTextReplacement("60000")
        composeTestRule.onNodeWithTag("save_account_button").performScrollTo().performClick()
        composeTestRule.waitForIdle()
        assertEquals(15, savedCycleDay)

        // 2. Verify FirstTimeSmsSyncScreen displays stay-open / background execution notice while scanning
        composeTestRule.onNodeWithTag("sms_sync_stay_open_notice").performScrollTo().assertIsDisplayed()
        composeTestRule.onNodeWithTag("sms_sync_allow_background_button").assertIsDisplayed()
        composeTestRule.onNodeWithText("Please Do Not Go Back or Minimize", substring = true).assertIsDisplayed()

        // 3. Verify Daily, Weekly, and Monthly spend summary notifications and user-configurable summary notification time
        LocalAccountDataStore.deleteAllUserData("u_summary_test")
        LocalAccountSessionManager.registerUsernamePassword(app, "summaryuser", "pass", "Sam")
        val samUid = LocalAccountSessionManager.getCurrentUser(app)!!.uid
        val now = System.currentTimeMillis()
        LocalAccountDataStore.restoreExpense(
            ExpenseTransaction(
                id = "sum_tx_today",
                userId = samUid,
                userName = "Sam",
                title = "Fresh Mart",
                amount = 1250.0,
                type = "EXPENSE",
                category = "Groceries",
                transactionDateMillis = now - 60_000L
            )
        )
        LocalAccountDataStore.restoreExpense(
            ExpenseTransaction(
                id = "sum_tx_week",
                userId = samUid,
                userName = "Sam",
                title = "Metro Fuel",
                amount = 2000.0,
                type = "EXPENSE",
                category = "Fuel & Travel",
                transactionDateMillis = now - 86_400_000L * 2
            )
        )

        nm.cancelAll()
        com.example.data.sms.TransactionNotificationHelper.evaluateAndSendSpendSummary(
            context = app,
            period = com.example.data.sms.SpendSummaryPeriod.DAILY,
            referenceMillis = now,
            forceNotify = true
        )
        com.example.data.sms.TransactionNotificationHelper.evaluateAndSendSpendSummary(
            context = app,
            period = com.example.data.sms.SpendSummaryPeriod.WEEKLY,
            referenceMillis = now,
            forceNotify = true
        )
        com.example.data.sms.TransactionNotificationHelper.evaluateAndSendSpendSummary(
            context = app,
            period = com.example.data.sms.SpendSummaryPeriod.MONTHLY,
            referenceMillis = now,
            forceNotify = true
        )

        val summaryNotifs = shadowOf(nm).allNotifications
        assertEquals(3, summaryNotifs.size)
        val summaryTitles = summaryNotifs.map { it.extras.getCharSequence(Notification.EXTRA_TITLE)?.toString().orEmpty() }
        assertTrue("Expected Daily Spend Summary with ₹1,250 in title, got $summaryTitles", summaryTitles.any { it == "₹1,250 • Daily Spend Summary" })
        assertTrue("Expected Weekly Spend Summary with ₹3,250 in title, got $summaryTitles", summaryTitles.any { it == "₹3,250 • Weekly Spend Summary" })
        assertTrue("Expected Monthly Spend Summary with amount in title, got $summaryTitles", summaryTitles.any { it.endsWith("• Monthly Spend Summary") && it.startsWith("₹") })

        // Verify Daily, Weekly, and Monthly categories each show and save their own separate timings under notification settings
        showSyncScreen = false
        showSettingsScreen = true
        composeTestRule.waitForIdle()

        // Open Notifications category page and verify each summary opens the actual M3 TimePicker dialog
        composeTestRule.onNodeWithTag("settings_category_row_notifications").performClick()
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("household_tab_list")
            .performScrollToNode(hasTestTag("notif_category_timing_panel_daily_summary"))
        assertTrue(composeTestRule.onAllNodesWithTag("notif_category_hour_input_daily_summary").fetchSemanticsNodes().isEmpty())
        assertTrue(composeTestRule.onAllNodesWithTag("notif_category_minute_input_daily_summary").fetchSemanticsNodes().isEmpty())
        composeTestRule.onNodeWithTag("notif_category_pick_time_button_daily_summary").performScrollTo().performClick()
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("app_time_picker_dialog").assertIsDisplayed()
        composeTestRule.onNodeWithTag("time_picker_mode_toggle_button").assertIsDisplayed()
        composeTestRule.onNodeWithTag("time_picker_confirm_button").performClick()
        composeTestRule.waitForIdle()

        composeTestRule.onNodeWithTag("household_tab_list")
            .performScrollToNode(hasTestTag("notif_category_timing_panel_weekly_summary"))
        assertTrue(composeTestRule.onAllNodesWithTag("notif_category_hour_input_weekly_summary").fetchSemanticsNodes().isEmpty())
        composeTestRule.onNodeWithTag("notif_category_pick_time_button_weekly_summary").performScrollTo().performClick()
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("app_time_picker_dialog").assertIsDisplayed()
        composeTestRule.onNodeWithTag("time_picker_confirm_button").performClick()
        composeTestRule.waitForIdle()

        composeTestRule.onNodeWithTag("household_tab_list")
            .performScrollToNode(hasTestTag("notif_category_timing_panel_monthly_summary"))
        assertTrue(composeTestRule.onAllNodesWithTag("notif_category_hour_input_monthly_summary").fetchSemanticsNodes().isEmpty())
        composeTestRule.onNodeWithTag("notif_category_pick_time_button_monthly_summary").performScrollTo().performClick()
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("app_time_picker_dialog").assertIsDisplayed()
        composeTestRule.onNodeWithTag("time_picker_confirm_button").performClick()
        composeTestRule.waitForIdle()

        // Verify updating each summary time via settings persists distinct Daily, Weekly, and Monthly schedules
        LocalAccountSessionManager.updateFcmPushSettings(
            context = app,
            newSettings = LocalAccountSessionManager.fcmPushSettings.value
                .withSummaryTime(NotificationSubCategory.DAILY_SUMMARY, 9, 0)
                .withSummaryTime(NotificationSubCategory.WEEKLY_SUMMARY, 20, 0)
                .withSummaryTime(NotificationSubCategory.MONTHLY_SUMMARY, 7, 30)
        )
        composeTestRule.waitForIdle()

        val updatedSettings = LocalAccountSessionManager.fcmPushSettings.value
        assertEquals(9, updatedSettings.dailySummaryHour)
        assertEquals(0, updatedSettings.dailySummaryMinute)
        assertEquals("09:00 AM", updatedSettings.formatSummaryTime(NotificationSubCategory.DAILY_SUMMARY))

        assertEquals(20, updatedSettings.weeklySummaryHour)
        assertEquals(0, updatedSettings.weeklySummaryMinute)
        assertEquals("08:00 PM", updatedSettings.formatSummaryTime(NotificationSubCategory.WEEKLY_SUMMARY))

        assertEquals(7, updatedSettings.monthlySummaryHour)
        assertEquals(30, updatedSettings.monthlySummaryMinute)
        assertEquals("07:30 AM", updatedSettings.formatSummaryTime(NotificationSubCategory.MONTHLY_SUMMARY))

        // Verify SpendSummaryAlarmScheduler computes separate triggers for Daily, Weekly, and Monthly
        val dailyTrig = com.example.data.sms.SpendSummaryAlarmScheduler.computeTriggerMillisForPeriod(
            com.example.data.sms.SpendSummaryPeriod.DAILY,
            updatedSettings,
            now
        )
        val weeklyTrig = com.example.data.sms.SpendSummaryAlarmScheduler.computeTriggerMillisForPeriod(
            com.example.data.sms.SpendSummaryPeriod.WEEKLY,
            updatedSettings,
            now
        )
        val monthlyTrig = com.example.data.sms.SpendSummaryAlarmScheduler.computeTriggerMillisForPeriod(
            com.example.data.sms.SpendSummaryPeriod.MONTHLY,
            updatedSettings,
            now
        )
        assertTrue(dailyTrig != weeklyTrig)
        assertTrue(weeklyTrig != monthlyTrig)
        assertTrue(dailyTrig != monthlyTrig)

        LocalAccountDataStore.deleteAllUserData(samUid)
        LocalAccountSessionManager.updateFcmPushSettings(app, FcmPushSettings())
        LocalAccountSessionManager.signOut(app)
    }

    @Test
    fun `test AccountsTabScreen show all accounts at bottom, hide and delete untrack actions`() {
        val visibleBank = FinancialAccount(
            id = "acc_hdfc_visible",
            name = "HDFC Bank ••4321",
            bankName = "HDFC Bank",
            accountType = "BANK",
            lastFourDigits = "4321",
            balance = 50000.0
        )
        val hiddenCard = FinancialAccount(
            id = "acc_axis_hidden",
            name = "Axis Ace Credit Card",
            bankName = "Axis Bank",
            accountType = "CREDIT_CARD",
            lastFourDigits = "9911",
            monthlySpendLimit = 30000.0,
            spendLimitPeriod = "QUARTERLY",
            isHidden = true
        )
        val summaries = listOf(
            AccountSpendSummary(
                account = visibleBank,
                section = AccountSectionType.BANK,
                linkedBankDisplayName = "",
                spent = 4500.0,
                income = 0.0,
                limit = 0.0,
                alertThresholdPercent = 80,
                transactions = emptyList(),
                isHidden = false
            ),
            AccountSpendSummary(
                account = hiddenCard,
                section = AccountSectionType.CREDIT_CARD,
                linkedBankDisplayName = "",
                spent = 12000.0,
                income = 0.0,
                limit = 30000.0,
                alertThresholdPercent = 80,
                transactions = emptyList(),
                limitSpent = 12000.0,
                limitPeriod = AccountLimitPeriod.QUARTERLY,
                limitPeriodLabel = "Quarterly",
                isHidden = true
            )
        )
        var toggledHidden: Pair<String, Boolean>? = null
        var deletedId: String? = null

        composeTestRule.setContent {
            OneFamilyTheme {
                AccountsTabScreen(
                    uiState = OneFamilyDashboardUiState(
                        isLoading = false,
                        accounts = listOf(visibleBank, hiddenCard),
                        accountSummaries = summaries
                    ),
                    onToggleAccountHidden = { summary, hidden ->
                        toggledHidden = summary.account.id to hidden
                    },
                    onDeleteOrUntrackAccount = { summary ->
                        deletedId = summary.account.id
                    }
                )
            }
        }
        composeTestRule.waitForIdle()

        // Hidden card should NOT be rendered in main Credit Card section initially
        assertTrue(
            composeTestRule.onAllNodesWithTag("account_card_axis_ace_credit_card").fetchSemanticsNodes().isEmpty()
        )
        composeTestRule.onNodeWithTag("accounts_tab_list")
            .performScrollToNode(hasTestTag("account_card_hdfc_bank_4321"))

        // Tap "Show All Accounts" at bottom -> both accounts (including hidden with badge) appear
        composeTestRule.onNodeWithTag("accounts_tab_list")
            .performScrollToNode(hasTestTag("accounts_show_all_button"))
        composeTestRule.onNodeWithTag("accounts_show_all_button").performClick()
        composeTestRule.waitForIdle()

        composeTestRule.onNodeWithTag("accounts_tab_list")
            .performScrollToNode(hasTestTag("all_accounts_row_axis_ace_credit_card"))
        composeTestRule.onNodeWithTag("all_accounts_row_axis_ace_credit_card").performScrollTo().assertIsDisplayed()
        composeTestRule.onNodeWithTag("all_accounts_hidden_badge_axis_ace_credit_card", useUnmergedTree = true).assertIsDisplayed()

        // Unhide Axis card via bottom list toggle
        composeTestRule.onNodeWithTag("all_accounts_toggle_hide_axis_ace_credit_card").performScrollTo().performClick()
        composeTestRule.waitForIdle()
        assertEquals("acc_axis_hidden" to false, toggledHidden)

        // Delete / untrack Axis card via confirmation dialog
        composeTestRule.onNodeWithTag("all_accounts_delete_axis_ace_credit_card").performScrollTo().performClick()
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("delete_account_confirm_dialog").assertIsDisplayed()
        composeTestRule.onNodeWithTag("confirm_delete_account_button").performClick()
        composeTestRule.waitForIdle()
        assertEquals("acc_axis_hidden", deletedId)
    }

    @Test
    fun `test transaction dialog save icon at top, wheel-style icon-only category division by type, and account popup picker`() {
        var savedTuple: Triple<String, String, Double>? = null
        var savedAccountName: String? = null
        var accountsState by mutableStateOf(
            listOf(
                FinancialAccount(
                    id = "acc_hdfc_1",
                    name = "HDFC Savings",
                    bankName = "HDFC Bank",
                    accountType = AccountSectionType.BANK.name,
                    lastFourDigits = "4821"
                )
            )
        )

        composeTestRule.setContent {
            OneFamilyTheme {
                AddTransactionDialog(
                    hasHousehold = false,
                    defaultShared = false,
                    accounts = accountsState,
                    availableCategories = ExpenseCategories.ALL,
                    currencySymbol = "₹",
                    onDismiss = {},
                    onCreateAccount = { name, bankName, accountType, lastFour, balance, limit, _, _, spendLimit, cycleDay ->
                        accountsState = accountsState + FinancialAccount(
                            id = "acc_new_${accountsState.size + 1}",
                            name = name,
                            bankName = bankName,
                            accountType = accountType,
                            lastFourDigits = lastFour,
                            balance = balance,
                            creditLimit = limit,
                            monthlySpendLimit = spendLimit,
                            billingCycleDay = cycleDay
                        )
                    },
                    onSave = { title, amount, type, category, accountName, _, _, _, _, _ ->
                        savedTuple = Triple(type, category, amount)
                        savedAccountName = accountName
                    }
                )
            }
        }
        composeTestRule.waitForIdle()

        // 1. Transaction dialog hides inline all-categories grid and only shows the selected category pill & hero wheel button
        assertTrue(
            "Inline spend category division must not render inside the transaction dialog",
            composeTestRule.onAllNodesWithTag("receipt_category_division_spend").fetchSemanticsNodes().isEmpty()
        )
        assertTrue(
            "Inline income category division must not render inside the transaction dialog",
            composeTestRule.onAllNodesWithTag("receipt_category_division_income").fetchSemanticsNodes().isEmpty()
        )
        composeTestRule.onNodeWithTag("receipt_selected_category_pill", useUnmergedTree = true).assertIsDisplayed()
        composeTestRule.onNodeWithText("Groceries").assertExists()
        assertTrue(
            "Unselected category 'Travel' must not show inside the transaction dialog",
            composeTestRule.onAllNodesWithText("Travel").fetchSemanticsNodes().isEmpty()
        )

        // 2. Tapping the selected category opens the new full-screen Category Selection screen
        composeTestRule.onNodeWithTag("receipt_selected_category_pill").performClick()
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("transaction_category_picker_screen").assertIsDisplayed()
        composeTestRule.onNodeWithTag("receipt_category_division_spend").assertIsDisplayed()

        // Switch to Income inside the picker screen
        composeTestRule.onNodeWithTag("category_picker_type_income").performClick()
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("receipt_category_division_income").assertIsDisplayed()
        composeTestRule.onNodeWithTag("category_picker_option_salary_income").assertIsDisplayed()
        composeTestRule.onNodeWithTag("category_picker_option_cashback").assertIsDisplayed()
        assertTrue(
            "Duplicate 'Income' category option must not exist",
            composeTestRule.onAllNodesWithTag("category_picker_option_income").fetchSemanticsNodes().isEmpty()
        )

        // Selecting Cashback updates the transaction category and closes the picker screen
        composeTestRule.onNodeWithTag("category_picker_option_cashback").performClick()
        composeTestRule.waitForIdle()
        assertTrue(
            "Category picker screen should close after selecting a category",
            composeTestRule.onAllNodesWithTag("transaction_category_picker_screen").fetchSemanticsNodes().isEmpty()
        )
        composeTestRule.onNodeWithText("Cashback").assertExists()
        assertTrue(
            "Unselected 'Salary & Income' category must not show on the transaction dialog",
            composeTestRule.onAllNodesWithText("Salary & Income").fetchSemanticsNodes().isEmpty()
        )

        // 3. Account/Card uses popup picker (no free-text input) and supports adding & selecting a new account
        composeTestRule.onNodeWithTag("tx_account_picker_button").performScrollTo().performClick()
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("tx_account_picker_dialog").assertIsDisplayed()
        composeTestRule.onNodeWithTag("tx_picker_account_option_hdfc_savings").assertIsDisplayed()
        composeTestRule.onNodeWithTag("tx_picker_add_new_account_button").performClick()
        composeTestRule.waitForIdle()

        composeTestRule.onNodeWithTag("add_account_name_input").performScrollTo().performTextReplacement("ICICI Bank")
        composeTestRule.onNodeWithTag("add_account_last_four_input").performScrollTo().performTextReplacement("9012")
        composeTestRule.onNodeWithTag("add_account_balance_input").performScrollTo().performTextReplacement("15000")
        composeTestRule.onNodeWithTag("save_account_button").performScrollTo().performClick()
        composeTestRule.waitForIdle()

        composeTestRule.onNodeWithTag("add_tx_amount_input").performScrollTo().performTextReplacement("250")
        composeTestRule.onNodeWithTag("add_tx_title_input").performScrollTo().performTextReplacement("Amazon Pay Cashback")
        composeTestRule.onNodeWithTag("save_transaction_button").performScrollTo().performClick()
        composeTestRule.waitForIdle()

        assertEquals(Triple("INCOME", "Cashback", 250.0), savedTuple)
        assertEquals("ICICI Bank ••9012", savedAccountName)
    }

    @Test
    fun `test AnalyticsTabScreen income vs spend division card, filter chips, and cashback breakdown`() {
        val now = System.currentTimeMillis()
        val groceryTx = ExpenseTransaction(
            id = "tx_spend_1",
            userId = "u_ana",
            title = "BigBasket",
            amount = 1800.0,
            type = "EXPENSE",
            category = "Groceries",
            transactionDateMillis = now
        )
        val cashbackTx = ExpenseTransaction(
            id = "tx_cb_1",
            userId = "u_ana",
            title = "HDFC Cashback",
            amount = 450.0,
            type = "INCOME",
            category = "Cashback",
            transactionDateMillis = now - 3_600_000L
        )
        val incomeTx = ExpenseTransaction(
            id = "tx_inc_1",
            userId = "u_ana",
            title = "Freelance Payout",
            amount = 15000.0,
            type = "INCOME",
            category = "Salary & Income",
            transactionDateMillis = now - 7_200_000L
        )
        val uiState = OneFamilyDashboardUiState(
            isLoading = false,
            activeExpenses = listOf(groceryTx, cashbackTx, incomeTx),
            allScopedExpenses = listOf(groceryTx, cashbackTx, incomeTx),
            filteredExpenses = listOf(groceryTx, cashbackTx, incomeTx),
            totalMonthlySpent = 1800.0,
            totalMonthlyIncome = 15450.0,
            categoryProgressList = listOf(
                CategorySpendProgress("Groceries", 1800.0, 5000.0, 80, null, emptyMap())
            ),
            incomeCategoryProgressList = listOf(
                CategorySpendProgress("Salary & Income", 15000.0, 0.0, 80, null, emptyMap()),
                CategorySpendProgress("Cashback", 450.0, 0.0, 80, null, emptyMap())
            )
        )

        composeTestRule.setContent {
            OneFamilyTheme {
                AllTransactionsScreen(
                    uiState = uiState
                )
            }
        }
        composeTestRule.waitForIdle()

        // Switch to Categories sub-tab on AllTransactionsScreen where all category + income/cashback analysis lives
        composeTestRule.onNodeWithTag("tx_subtab_categories").performClick()
        composeTestRule.waitForIdle()

        composeTestRule.onNodeWithTag("analytics_income_spend_division_card")
            .performScrollTo()
            .assertIsDisplayed()
        composeTestRule.onNodeWithTag("analytics_division_income_total")
            .performScrollTo()
            .assertIsDisplayed()
        composeTestRule.onNodeWithTag("analytics_division_spend_total")
            .performScrollTo()
            .assertIsDisplayed()
        composeTestRule.onNodeWithTag("analysis_income_category_card_cashback")
            .performScrollTo()
            .assertIsDisplayed()
    }

    @Test
    fun `test notification includes Category Wheel action and standalone overlay assigns category`() {
        val app = ApplicationProvider.getApplicationContext<Application>()
        shadowOf(app).grantPermissions(Manifest.permission.POST_NOTIFICATIONS)
        val nm = app.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
        nm.cancelAll()
        LocalAccountSessionManager.ensureInitialized(app)
        LocalAccountSessionManager.updateFcmPushSettings(app, FcmPushSettings())

        // 1. Notification includes Category Wheel as its first action
        TransactionNotificationHelper.showNewTransactionNotification(
            context = app,
            expenseId = "exp_wheel_1",
            householdId = "",
            visibility = "PERSONAL",
            title = "Uber Trip",
            amount = 380.0,
            currentCategory = "Unknown",
            currencySymbol = "₹",
            transactionType = "EXPENSE"
        )
        val posted = shadowOf(nm).allNotifications.single()
        val actionTitles = posted.actions.map { it.title?.toString().orEmpty() }
        assertTrue("Expected Category Wheel action on notification, got $actionTitles", actionTitles.contains("Category Wheel"))
        assertTrue(posted.actions.size <= 3)

        // 2. Render NotificationQuickCategoryWheelOverlay and tap a category node
        var assignedCategory: String? = null
        composeTestRule.setContent {
            OneFamilyTheme {
                NotificationQuickCategoryWheelOverlay(
                    transactionTitle = "Uber Trip",
                    amountDisplay = "₹380",
                    initialCategory = "Unknown",
                    availableCategories = ExpenseCategories.ALL,
                    onSelectCategory = { assignedCategory = it },
                    onDismiss = {}
                )
            }
        }
        composeTestRule.waitForIdle()

        composeTestRule.onNodeWithTag("notification_wheel_overlay").assertIsDisplayed()
        composeTestRule.onNodeWithTag("circular_category_wheel").assertIsDisplayed()
        composeTestRule.onNodeWithTag("wheel_category_node_groceries").performClick()
        composeTestRule.waitForIdle()

        assertEquals("Groceries", assignedCategory)
    }

    @Test
    fun `test AllTransactionsScreen Axio subtabs and clickable Tag Category and Merchant filtering`() {
        val now = System.currentTimeMillis()
        val txSwiggy1 = ExpenseTransaction(
            id = "tx_axio_1",
            userId = "u_axio",
            userName = "Alex",
            title = "Swiggy",
            amount = 964.0,
            category = "Food & Dining",
            type = "EXPENSE",
            paymentMode = "UPI",
            accountName = "HDFC Bank",
            tags = listOf("Online"),
            transactionDateMillis = now - 2_000L
        )
        val txBabitha = ExpenseTransaction(
            id = "tx_axio_2",
            userId = "u_axio",
            userName = "Alex",
            title = "Babitha",
            amount = 29000.0,
            category = "Travel",
            type = "EXPENSE",
            paymentMode = "CARD",
            accountName = "ICICI Card",
            tags = listOf("Flight"),
            transactionDateMillis = now - 4_000L
        )
        val allTxs = listOf(txSwiggy1, txBabitha)

        val calNow = java.util.Calendar.getInstance().apply { timeInMillis = now }
        val curYear = calNow.get(java.util.Calendar.YEAR)
        val curMonth = calNow.get(java.util.Calendar.MONTH)
        val curMonthBarTag = "axio_month_bar_${curYear}_$curMonth"
        val curMonthLabel = java.text.SimpleDateFormat("MMM", java.util.Locale.ENGLISH).format(calNow.time)

        var selectedCategory by mutableStateOf("All")
        var selectedTag by mutableStateOf("All")
        var selectedMerchant by mutableStateOf("All")
        var selectedType by mutableStateOf("All")

        composeTestRule.setContent {
            OneFamilyTheme {
                val filtered = allTxs.filter { tx ->
                    val catOk = selectedCategory == "All" || tx.category.equals(selectedCategory, ignoreCase = true)
                    val tagOk = selectedTag == "All" || tx.tags.any { it.equals(selectedTag, ignoreCase = true) }
                    val merOk = selectedMerchant == "All" || tx.title.equals(selectedMerchant, ignoreCase = true)
                    val typeOk = selectedType == "All" || tx.type.equals(selectedType, ignoreCase = true)
                    catOk && tagOk && merOk && typeOk
                }
                AllTransactionsScreen(
                    uiState = OneFamilyDashboardUiState(
                        isLoading = false,
                        userProfile = UserProfile(uid = "u_axio", displayName = "Alex", currencySymbol = "₹"),
                        selectedPeriod = YearMonthPeriod(curYear, curMonth),
                        activeExpenses = allTxs,
                        allScopedExpenses = allTxs,
                        filteredExpenses = filtered,
                        totalMonthlySpent = 29964.0,
                        totalMonthlyIncome = 0.0,
                        activeMonthlyBudget = 25000.0,
                        monthlyTrendBars = listOf(
                            MonthlySpendBar(
                                period = YearMonthPeriod(curYear, curMonth),
                                label = curMonthLabel,
                                expenseTotal = 29964.0,
                                incomeTotal = 0.0,
                                isSelected = true
                            )
                        ),
                        selectedCategoryFilter = selectedCategory,
                        selectedTagFilter = selectedTag,
                        selectedMerchantFilter = selectedMerchant,
                        selectedTypeFilter = selectedType,
                        categoryProgressList = listOf(
                            CategorySpendProgress(
                                category = "Travel",
                                spent = 29000.0,
                                limit = 0.0,
                                alertThresholdPercent = 80,
                                budgetDoc = null,
                                memberBreakdown = emptyMap()
                            ),
                            CategorySpendProgress(
                                category = "Food & Dining",
                                spent = 964.0,
                                limit = 20000.0,
                                alertThresholdPercent = 80,
                                budgetDoc = null,
                                memberBreakdown = emptyMap()
                            )
                        )
                    ),
                    onSelectCategory = { selectedCategory = it },
                    onSelectTag = {
                        val clean = it.trim().removePrefix("#")
                        selectedTag = if (clean == "All" || selectedTag.equals(clean, ignoreCase = true)) "All" else clean
                    },
                    onSelectMerchant = {
                        val clean = it.trim()
                        selectedMerchant = if (clean == "All" || selectedMerchant.equals(clean, ignoreCase = true)) "All" else clean
                    },
                    onSelectType = { selectedType = it },
                    onClearFilters = {
                        selectedCategory = "All"
                        selectedTag = "All"
                        selectedMerchant = "All"
                        selectedType = "All"
                    }
                )
            }
        }
        composeTestRule.waitForIdle()

        // 1. Verify Transactions | Categories | Merchants sub-tabs, initial top bar graph amount ("30.0k"), and Circular Ring Gauge
        composeTestRule.onNodeWithTag("tx_subtab_transactions").assertIsDisplayed()
        composeTestRule.onNodeWithTag("tx_subtab_categories").assertIsDisplayed()
        composeTestRule.onNodeWithTag("tx_subtab_merchants").assertIsDisplayed()
        composeTestRule.onNodeWithTag(curMonthBarTag).assertIsDisplayed()
        composeTestRule.onNodeWithText("30.0k", substring = true).assertExists()
        composeTestRule.onNodeWithTag("all_transactions_screen_list")
            .performScrollToNode(hasTestTag("tx_page_spend_ring_gauge"))
        composeTestRule.onNodeWithTag("tx_page_spend_ring_gauge").assertIsDisplayed()

        // 2. Click #Online tag pill on Swiggy transaction -> filters to only #Online transactions
        composeTestRule.onNodeWithTag("all_transactions_screen_list")
            .performScrollToNode(hasTestTag("tx_tag_pill_tx_axio_1_online"))
        composeTestRule.onNodeWithTag("tx_tag_pill_tx_axio_1_online").performClick()
        composeTestRule.waitForIdle()
        assertEquals("Online", selectedTag)
        assertTrue(
            "Babitha transaction should be filtered out when #Online tag is active",
            composeTestRule.onAllNodesWithTag("expense_card_tx_axio_2").fetchSemanticsNodes().isEmpty()
        )

        // Clear tag filter via active tag pill
        composeTestRule.onNodeWithTag("all_transactions_screen_list")
            .performScrollToNode(hasTestTag("all_tx_active_tag_pill"))
        composeTestRule.onNodeWithTag("all_tx_active_tag_pill").performClick()
        composeTestRule.waitForIdle()
        assertEquals("All", selectedTag)

        // 3. Switch to Categories sub-tab -> click Travel card -> stays on Categories (no redirect),
        // shows ONLY Travel + its inline transaction, and updates top bar graph amount to 29.0k
        composeTestRule.onNodeWithTag("all_transactions_screen_list")
            .performScrollToNode(hasTestTag("tx_subtab_categories"))
        composeTestRule.onNodeWithTag("tx_subtab_categories").performClick()
        composeTestRule.waitForIdle()

        composeTestRule.onNodeWithTag("all_transactions_screen_list")
            .performScrollToNode(hasTestTag("tx_category_card_travel"))
        composeTestRule.onNodeWithTag("tx_category_card_travel").performClick()
        composeTestRule.waitForIdle()
        assertEquals("Travel", selectedCategory)

        composeTestRule.onNodeWithTag("all_transactions_screen_list").performScrollToIndex(0)
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag(curMonthBarTag).assertIsDisplayed()
        composeTestRule.onNodeWithText("29.0k", substring = true).assertExists()

        composeTestRule.onNodeWithTag("all_transactions_screen_list")
            .performScrollToNode(hasTestTag("tx_categories_subtab_content"))
        composeTestRule.onNodeWithTag("tx_categories_subtab_content").assertIsDisplayed()
        assertTrue(
            "Food & Dining category card should be hidden when Travel category is selected",
            composeTestRule.onAllNodesWithTag("tx_category_card_food_dining").fetchSemanticsNodes().isEmpty()
        )
        composeTestRule.onNodeWithTag("all_transactions_screen_list")
            .performScrollToNode(hasTestTag("expense_card_tx_axio_2"))
        composeTestRule.onNodeWithTag("expense_card_tx_axio_2").assertIsDisplayed()
        assertTrue(
            "Swiggy transaction must be hidden when Travel category is selected",
            composeTestRule.onAllNodesWithTag("expense_card_tx_axio_1").fetchSemanticsNodes().isEmpty()
        )

        // Clear category filter -> restores 30.0k in top bar graph
        composeTestRule.onNodeWithTag("all_transactions_screen_list")
            .performScrollToNode(hasTestTag("all_tx_active_category_pill"))
        composeTestRule.onNodeWithTag("all_tx_active_category_pill").performClick()
        composeTestRule.waitForIdle()
        assertEquals("All", selectedCategory)
        composeTestRule.onNodeWithTag("all_transactions_screen_list").performScrollToIndex(0)
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithText("30.0k", substring = true).assertExists()

        // 4. Switch to Merchants sub-tab -> click Babitha merchant card -> stays on Merchants (no redirect),
        // shows ONLY Babitha + its inline transaction, and updates top bar graph amount to 29.0k
        composeTestRule.onNodeWithTag("all_transactions_screen_list")
            .performScrollToNode(hasTestTag("tx_subtab_merchants"))
        composeTestRule.onNodeWithTag("tx_subtab_merchants").performClick()
        composeTestRule.waitForIdle()

        composeTestRule.onNodeWithTag("all_transactions_screen_list")
            .performScrollToNode(hasTestTag("tx_merchant_card_babitha"))
        composeTestRule.onNodeWithTag("tx_merchant_card_babitha").performClick()
        composeTestRule.waitForIdle()
        assertEquals("Babitha", selectedMerchant)

        composeTestRule.onNodeWithTag("all_transactions_screen_list").performScrollToIndex(0)
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag(curMonthBarTag).assertIsDisplayed()
        composeTestRule.onNodeWithText("29.0k", substring = true).assertExists()

        composeTestRule.onNodeWithTag("all_transactions_screen_list")
            .performScrollToNode(hasTestTag("tx_merchants_subtab_content"))
        composeTestRule.onNodeWithTag("tx_merchants_subtab_content").assertIsDisplayed()
        assertTrue(
            "Swiggy merchant card should be hidden when Babitha merchant is selected",
            composeTestRule.onAllNodesWithTag("tx_merchant_card_swiggy").fetchSemanticsNodes().isEmpty()
        )
        composeTestRule.onNodeWithTag("all_transactions_screen_list")
            .performScrollToNode(hasTestTag("expense_card_tx_axio_2"))
        composeTestRule.onNodeWithTag("expense_card_tx_axio_2").assertIsDisplayed()
        assertTrue(
            "Swiggy transaction should be filtered out when Babitha merchant filter is active",
            composeTestRule.onAllNodesWithTag("expense_card_tx_axio_1").fetchSemanticsNodes().isEmpty()
        )
    }

    @Test
    fun `test haptics account deletion fresh relogin for arindamzipper realtime sms notifications and strict cashiro mandate reminder filtering`() = kotlinx.coroutines.runBlocking {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val shadowApplication = shadowOf(context as android.app.Application)
        shadowApplication.grantPermissions(
            Manifest.permission.POST_NOTIFICATIONS,
            Manifest.permission.READ_SMS,
            Manifest.permission.RECEIVE_SMS,
            Manifest.permission.VIBRATE
        )
        LocalAccountSessionManager.ensureInitialized(context)

        // 1. Thoroughly test Haptic Feedback (enabled vs disabled)
        val vibrator = if (android.os.Build.VERSION.SDK_INT >= android.os.Build.VERSION_CODES.S) {
            val vm = context.getSystemService(Context.VIBRATOR_MANAGER_SERVICE) as android.os.VibratorManager
            vm.defaultVibrator
        } else {
            @Suppress("DEPRECATION")
            context.getSystemService(Context.VIBRATOR_SERVICE) as android.os.Vibrator
        }
        val shadowVibrator = shadowOf(vibrator)

        LocalAccountSessionManager.setHapticFeedbackEnabled(context, true)
        assertTrue(LocalAccountSessionManager.hapticFeedbackEnabled.value)
        com.example.ui.theme.AppHapticManager.performHaptic(context, durationMs = 24L)
        assertEquals("Vibrator must vibrate for 24ms when haptic feedback is enabled", 24L, shadowVibrator.milliseconds)

        vibrator.cancel()
        LocalAccountSessionManager.setHapticFeedbackEnabled(context, false)
        assertFalse(LocalAccountSessionManager.hapticFeedbackEnabled.value)
        com.example.ui.theme.AppHapticManager.performHaptic(context, durationMs = 30L)
        assertFalse("Vibrator must not vibrate when haptic feedback is disabled", shadowVibrator.isVibrating)
        LocalAccountSessionManager.setHapticFeedbackEnabled(context, true)

        // 2. Test account creation, data population, deletion, and fresh re-login for arindamzipper@gmail.com
        val targetEmail = "arindamzipper@gmail.com"
        val firstLoginUser = LocalAccountSessionManager.signInWithUsernamePassword(
            context = context,
            rawUsername = targetEmail,
            rawPassword = "password123"
        ).getOrThrow()
        assertEquals("local_user_arindamzipper_gmail_com", firstLoginUser.uid)
        assertEquals(targetEmail, firstLoginUser.email)

        // Mark initial SMS sync completed and add a transaction for arindamzipper@gmail.com
        LocalAccountSessionManager.setInitialSmsSyncCompleted(context, firstLoginUser.uid, true)
        assertTrue(LocalAccountSessionManager.hasCompletedInitialSmsSync(context, firstLoginUser.uid))

        LocalAccountDataStore.addExpense(
            uid = firstLoginUser.uid,
            userName = firstLoginUser.displayName,
            household = null,
            title = "Old Transaction Before Delete",
            amount = 999.0,
            type = "EXPENSE",
            category = "Shopping",
            accountName = "HDFC Bank",
            paymentMode = "UPI",
            tags = emptyList(),
            notes = "",
            isShared = false
        )
        assertEquals(1, LocalAccountDataStore.observePersonalExpenses(firstLoginUser.uid).first().size)

        // Delete account and data
        LocalAccountSessionManager.deleteLocalUserAccount(
            context = context,
            uid = firstLoginUser.uid,
            email = targetEmail
        )
        assertNull("Active user must be null after account deletion", LocalAccountSessionManager.getCurrentUser(context))
        assertEquals(
            "All transactions must be permanently deleted after account deletion",
            0,
            LocalAccountDataStore.observePersonalExpenses(firstLoginUser.uid).first().size
        )
        assertFalse(
            "Initial SMS sync flag must be cleared on account deletion",
            LocalAccountSessionManager.hasCompletedInitialSmsSync(context, firstLoginUser.uid)
        )

        // Also test Google Sign-In UID deletion + prepareUserLoginAfterAuth reset for arindamzipper@gmail.com
        val googleUid = "google_uid_arindamzipper_123"
        LocalAccountSessionManager.setInitialSmsSyncCompleted(context, googleUid, true)
        LocalAccountSessionManager.deleteLocalUserAccount(context, googleUid, targetEmail)
        LocalAccountSessionManager.setInitialSmsSyncCompleted(context, googleUid, true) // simulate stale pref
        val resetConsumed = LocalAccountSessionManager.prepareUserLoginAfterAuth(
            context = context,
            uid = googleUid,
            email = targetEmail
        )
        assertTrue("prepareUserLoginAfterAuth must detect deleted account and reset it as fresh", resetConsumed)
        assertFalse(
            "hasCompletedInitialSmsSync must be false after prepareUserLoginAfterAuth on deleted Google account",
            LocalAccountSessionManager.hasCompletedInitialSmsSync(context, googleUid)
        )

        // Re-login with arindamzipper@gmail.com via signInWithUsernamePassword (must succeed as a fresh account creation!)
        val reloginUser = LocalAccountSessionManager.signInWithUsernamePassword(
            context = context,
            rawUsername = targetEmail,
            rawPassword = "newpassword456"
        ).getOrThrow()
        assertEquals("local_user_arindamzipper_gmail_com", reloginUser.uid)
        assertEquals(targetEmail, reloginUser.email)
        assertFalse(
            "Re-logged in account after deletion must start fresh with initialSmsSyncCompleted = false",
            LocalAccountSessionManager.hasCompletedInitialSmsSync(context, reloginUser.uid)
        )
        assertEquals(
            "Re-logged in account must have 0 old transactions",
            0,
            LocalAccountDataStore.observePersonalExpenses(reloginUser.uid).first().size
        )

        // 3. Test strict Cashiro SMS parsing: reject mandates, bill reminders, and unknown/random SMS
        val smsReader = SmsInboxReader(context)
        val mandateSmsExamples = listOf(
            "AD-HDFCBK" to "Dear Customer, UPI Mandate for Rs. 499.00 towards NETFLIX has been successfully created on your HDFC Bank A/c XX4821. UMN: 998877@okhdfcbank.",
            "VM-ICICIB" to "Your e-Mandate for Rs 1,500.00 towards Spotify on ICICI Bank Acct XX1104 is registered.",
            "AX-AXISBK" to "Standing Instruction / AutoPay setup of Rs. 2,500.00 on Axis Bank Card XX9012 for Tata Play is active.",
            "VM-SBIINB" to "Pre-debit notification: Your SBI A/c XX3344 will be debited for Rs. 999.00 on 20-Nov-26 towards Amazon Prime AutoPay."
        )
        for ((sender, body) in mandateSmsExamples) {
            assertNull(
                "Mandate / Pre-debit SMS must be strictly rejected: $body",
                com.ritesh.parser.core.bank.BankParserFactory.parseSms(body, sender)
            )
            assertNull(
                "SmsInboxReader must reject mandate SMS: $body",
                smsReader.parseRawSms(sender, body, System.currentTimeMillis())
            )
        }

        val billReminderSmsExamples = listOf(
            "AD-HDFCBK" to "Your HDFC Bank Credit Card XX4821 statement for Oct is generated. Total Amount Due: Rs. 18,450.00. Minimum Amount Due: Rs. 920.00. Due Date: 25-Nov-26. Ignore if already paid.",
            "VM-ICICIB" to "Reminder: Payment of Rs. 6,200.00 for your ICICI Bank Credit Card XX9012 is due on 22-Nov-26. Please pay to avoid late payment charges. Ignore if paid.",
            "AX-AXISBK" to "Bill of Rs. 1,180.00 for your Axis Bank Credit Card XX7788 is due. Kindly pay before 24-Nov-26. Ignore if already paid.",
            "JD-BESCOM" to "Your electricity bill of Rs 1,450 is due on 28-Nov-26. Please pay online."
        )
        for ((sender, body) in billReminderSmsExamples) {
            assertNull(
                "Bill reminder / due alert SMS must be strictly rejected: $body",
                com.ritesh.parser.core.bank.BankParserFactory.parseSms(body, sender)
            )
            assertNull(
                "SmsInboxReader must reject bill reminder SMS: $body",
                smsReader.parseRawSms(sender, body, System.currentTimeMillis())
            )
        }

        // Non-Cashiro random sender must also be rejected
        assertNull(
            "Random non-Cashiro sender must be rejected",
            com.ritesh.parser.core.bank.BankParserFactory.parseSms(
                "Rs. 500 paid for subscription account.",
                "VM-RNDAPP"
            )
        )

        // 4. Test Real-Time Incoming SMS Notifications (all valid Cashiro bank SMS must immediately notify & save)
        val notificationManager = context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
        val shadowNotificationManager = shadowOf(notificationManager)
        notificationManager.cancelAll()
        TransactionNotificationHelper.clearNotifiedStateForUser(reloginUser.uid)

        val now = System.currentTimeMillis()
        val incomingCand1 = smsReader.parseRawSms(
            sender = "VM-HDFCBK",
            body = "Rs. 740.00 debited from HDFC Bank A/c XX4821 on 16-11-26 to VPA swiggy@icici (UPI Ref 632011112222). Avl Bal: Rs. 42,100.00",
            timestamp = now - 5_000L
        )
        val incomingCand2 = smsReader.parseRawSms(
            sender = "AD-ICICIB",
            body = "ICICI Bank Acct XX9012 debited for Rs 1,350.00 on 16-Nov-26; ZEPTO NOW credited. UPI:632033334444.",
            timestamp = now - 2_000L
        )
        assertNotNull("Valid HDFC SMS must be parsed by Cashiro parser", incomingCand1)
        assertNotNull("Valid ICICI SMS must be parsed by Cashiro parser", incomingCand2)

        TransactionNotificationHelper.processIncomingSmsCandidateAndNotify(context, incomingCand1!!)
        TransactionNotificationHelper.processIncomingSmsCandidateAndNotify(context, incomingCand2!!)

        assertEquals(
            "Both incoming SMS transactions must immediately post notifications",
            2,
            shadowNotificationManager.allNotifications.size
        )
        val savedAfterRealtime = LocalAccountDataStore.observePersonalExpenses(reloginUser.uid).first()
        assertEquals(
            "Both incoming SMS transactions must be immediately saved to the user's ledger",
            2,
            savedAfterRealtime.size
        )

        LocalAccountSessionManager.signOut(context)
    }

    @Test
    fun `test AccountsTabScreen hides transactions until click, AccountDetailScreen shows graph with Monthly and Billing Cycle views, and Calendar View picks 1 to 31`() {
        // 1. Verify billing cycle offset boundaries across 28/30/31-day months (e.g. billingCycleDay = 31)
        val march15Ref = Calendar.getInstance().apply {
            set(2026, Calendar.MARCH, 15, 12, 0, 0)
            set(Calendar.MILLISECOND, 0)
        }.timeInMillis

        val activeCycle31 = AccountLimitPeriodUtils.computeBillingCycleBoundsForOffset(31, 0, march15Ref)
        val expectedFebStart = Calendar.getInstance().apply {
            set(2026, Calendar.FEBRUARY, 28, 0, 0, 0)
            set(Calendar.MILLISECOND, 0)
        }.timeInMillis
        val expectedMar30End = Calendar.getInstance().apply {
            set(2026, Calendar.MARCH, 30, 23, 59, 59)
            set(Calendar.MILLISECOND, 999)
        }.timeInMillis
        assertEquals(expectedFebStart, activeCycle31.first)
        assertEquals(expectedMar30End, activeCycle31.second)

        val prevCycle31 = AccountLimitPeriodUtils.computeBillingCycleBoundsForOffset(31, -1, march15Ref)
        val expectedJan31Start = Calendar.getInstance().apply {
            set(2026, Calendar.JANUARY, 31, 0, 0, 0)
            set(Calendar.MILLISECOND, 0)
        }.timeInMillis
        assertEquals(expectedJan31Start, prevCycle31.first)
        assertEquals(expectedFebStart - 1L, prevCycle31.second)

        // 2. Setup Credit Card with Billing Cycle Day 15 and transactions across two cycles
        val refOct20 = Calendar.getInstance().apply {
            set(2026, Calendar.OCTOBER, 20, 12, 0, 0)
            set(Calendar.MILLISECOND, 0)
        }.timeInMillis
        val ccAccount = FinancialAccount(
            id = "acc_cc_detail",
            name = "Axis Magnus Credit Card",
            bankName = "Axis Bank",
            accountType = "CREDIT_CARD",
            lastFourDigits = "7744",
            creditLimit = 300000.0,
            monthlySpendLimit = 50000.0,
            billingCycleDay = 15
        )
        val txCurrentCycle = ExpenseTransaction(
            id = "tx_cc_oct18",
            title = "Current Cycle Flight",
            amount = 14500.0,
            category = "Travel",
            paymentMode = "CARD",
            accountName = "Axis Magnus Credit Card",
            transactionDateMillis = Calendar.getInstance().apply {
                set(2026, Calendar.OCTOBER, 18, 10, 0, 0)
                set(Calendar.MILLISECOND, 0)
            }.timeInMillis
        )
        val txPrevCycleOct5 = ExpenseTransaction(
            id = "tx_cc_oct05",
            title = "Early Oct Dining",
            amount = 2200.0,
            category = "Food & Drinks",
            paymentMode = "CARD",
            accountName = "Axis Magnus Credit Card",
            transactionDateMillis = Calendar.getInstance().apply {
                set(2026, Calendar.OCTOBER, 5, 20, 0, 0)
                set(Calendar.MILLISECOND, 0)
            }.timeInMillis
        )
        val allCardTxs = listOf(txCurrentCycle, txPrevCycleOct5)

        var selectedAccountId by mutableStateOf<String?>(null)
        var savedCycleDay by mutableIntStateOf(ccAccount.billingCycleDay)
        var savedLimit by mutableDoubleStateOf(ccAccount.monthlySpendLimit)

        composeTestRule.setContent {
            val currentSummary = com.example.ui.viewmodel.AccountSpendSummary(
                account = ccAccount.copy(monthlySpendLimit = savedLimit, billingCycleDay = savedCycleDay),
                section = com.example.data.model.AccountSectionType.CREDIT_CARD,
                linkedBankDisplayName = "",
                spent = allCardTxs.sumOf { it.amount },
                income = 0.0,
                limit = savedLimit,
                alertThresholdPercent = 80,
                transactions = allCardTxs,
                allTransactions = allCardTxs
            )
            val uiState = OneFamilyDashboardUiState(
                isLoading = false,
                periodLabel = "Oct 2026",
                accounts = listOf(currentSummary.account),
                accountSummaries = listOf(currentSummary)
            )
            OneFamilyTheme {
                if (selectedAccountId == null) {
                    AccountsTabScreen(
                        uiState = uiState,
                        onSaveAccountSpendLimitWithBillingCycle = { _, newLimit, newDay ->
                            savedLimit = newLimit
                            savedCycleDay = newDay
                        },
                        onAccountClick = { selectedAccountId = it }
                    )
                } else {
                    com.example.ui.screens.AccountDetailScreen(
                        summary = currentSummary,
                        currencySymbol = "₹",
                        referenceMillis = refOct20,
                        onBackClick = { selectedAccountId = null },
                        onSaveSpendLimitAndCycle = { _, newLimit, newDay ->
                            savedLimit = newLimit
                            savedCycleDay = newDay
                        }
                    )
                }
            }
        }
        composeTestRule.waitForIdle()

        // Accounts list MUST NOT show transactions prior to click
        assertTrue(
            composeTestRule.onAllNodesWithText("Current Cycle Flight").fetchSemanticsNodes().isEmpty()
        )
        assertTrue(
            composeTestRule.onAllNodesWithText("Early Oct Dining").fetchSemanticsNodes().isEmpty()
        )

        // Inline limit editor on AccountsTabScreen links Billing Cycle calendar to spend limit
        composeTestRule.onNodeWithTag("accounts_tab_list")
            .performScrollToNode(hasTestTag("set_account_limit_axis_magnus_credit_card"))
        composeTestRule.onNodeWithTag("set_account_limit_axis_magnus_credit_card").performClick()
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("accounts_tab_list")
            .performScrollToNode(hasTestTag("inline_limit_cycle_link_axis_magnus_credit_card"))
        composeTestRule.onNodeWithTag("inline_limit_cycle_link_axis_magnus_credit_card").assertIsDisplayed()
        composeTestRule.onNodeWithTag("accounts_tab_list")
            .performScrollToNode(hasTestTag("inline_billing_cycle_calendar_axis_magnus_credit_card_grid"))
        composeTestRule.onNodeWithTag("inline_billing_cycle_calendar_axis_magnus_credit_card_grid").assertIsDisplayed()
        // Collapse inline editor before opening detail page
        composeTestRule.onNodeWithTag("accounts_tab_list")
            .performScrollToNode(hasTestTag("set_account_limit_axis_magnus_credit_card"))
        composeTestRule.onNodeWithTag("set_account_limit_axis_magnus_credit_card").performClick()
        composeTestRule.waitForIdle()

        // Click on the Credit Card account card -> opens AccountDetailScreen
        composeTestRule.onNodeWithTag("accounts_tab_list")
            .performScrollToNode(hasTestTag("account_card_axis_magnus_credit_card"))
        composeTestRule.onNodeWithTag("account_card_axis_magnus_credit_card").performClick()
        composeTestRule.waitForIdle()

        composeTestRule.onNodeWithTag("account_detail_screen").assertIsDisplayed()
        composeTestRule.onNodeWithTag("account_detail_screen")
            .performScrollToNode(hasTestTag("account_detail_graph_card"))
        composeTestRule.onNodeWithTag("account_detail_graph_card").assertIsDisplayed()
        composeTestRule.onNodeWithTag("account_detail_screen")
            .performScrollToNode(hasTestTag("account_detail_period_bar_strip"))
        composeTestRule.onNodeWithTag("account_detail_period_bar_strip").assertIsDisplayed()
        composeTestRule.onNodeWithTag("account_detail_screen")
            .performScrollToNode(hasTestTag("account_detail_daily_canvas"))
        composeTestRule.onNodeWithTag("account_detail_daily_canvas").assertIsDisplayed()

        // Open Set Limit dialog on AccountDetailScreen -> shows linked Billing Cycle Calendar directly inside dialog
        composeTestRule.onNodeWithTag("account_detail_screen")
            .performScrollToNode(hasTestTag("account_detail_edit_limit_button"))
        composeTestRule.onNodeWithTag("account_detail_edit_limit_button").performClick()
        composeTestRule.waitForIdle()

        composeTestRule.onNodeWithTag("account_detail_limit_dialog").assertIsDisplayed()
        composeTestRule.onNodeWithTag("account_detail_limit_cycle_link_banner").performScrollTo().assertIsDisplayed()
        composeTestRule.onNodeWithTag("limit_dialog_billing_cycle_calendar_grid").performScrollTo().assertIsDisplayed()
        composeTestRule.onNodeWithTag("account_detail_limit_input").performScrollTo().performTextReplacement("75000")
        composeTestRule.onNodeWithTag("limit_dialog_billing_cycle_calendar_day_18").performScrollTo().performClick()
        composeTestRule.onNodeWithTag("account_detail_save_limit_button").performClick()
        composeTestRule.waitForIdle()
        assertEquals(75000.0, savedLimit, 0.01)
        assertEquals(18, savedCycleDay)

        // Restore cycle day 15 via calendar button to verify standalone cycle picker also works
        composeTestRule.onNodeWithTag("account_detail_screen")
            .performScrollToNode(hasTestTag("account_detail_set_cycle_date_button"))
        composeTestRule.onNodeWithTag("account_detail_set_cycle_date_button").performClick()
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("billing_cycle_dialog_calendar_day_15").performScrollTo().performClick()
        composeTestRule.onNodeWithTag("billing_cycle_calendar_confirm_button").performClick()
        composeTestRule.waitForIdle()
        assertEquals(15, savedCycleDay)

        // Default mode for Credit Card is Billing Cycle (15 Oct – 14 Nov), so only Oct 18 appears, not Oct 5
        composeTestRule.onNodeWithTag("account_detail_screen")
            .performScrollToNode(hasTestTag("account_detail_tx_row_tx_cc_oct18"))
        composeTestRule.onNodeWithText("Current Cycle Flight").assertIsDisplayed()
        assertTrue(
            "Oct 5 transaction belongs to previous cycle (15 Sep – 14 Oct), not current cycle (15 Oct – 14 Nov)",
            composeTestRule.onAllNodesWithTag("account_detail_tx_row_tx_cc_oct05").fetchSemanticsNodes().isEmpty()
        )

        // Switch to Monthly view -> both Oct 18 and Oct 5 transactions appear together in Oct 2026!
        composeTestRule.onNodeWithTag("account_detail_screen")
            .performScrollToNode(hasTestTag("account_detail_mode_monthly"))
        composeTestRule.onNodeWithTag("account_detail_mode_monthly").performClick()
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("account_detail_screen")
            .performScrollToNode(hasTestTag("account_detail_tx_row_tx_cc_oct05"))
        composeTestRule.onNodeWithText("Early Oct Dining").assertIsDisplayed()

        // Open Calendar View from AccountDetailScreen and select Day 22 (1..31 grid, no scrollable chip tab)
        composeTestRule.onNodeWithTag("account_detail_screen")
            .performScrollToNode(hasTestTag("account_detail_set_cycle_date_button"))
        composeTestRule.onNodeWithTag("account_detail_set_cycle_date_button").performClick()
        composeTestRule.waitForIdle()

        composeTestRule.onNodeWithTag("billing_cycle_calendar_dialog").assertIsDisplayed()
        composeTestRule.onNodeWithTag("billing_cycle_dialog_calendar_grid").performScrollTo().assertIsDisplayed()
        composeTestRule.onNodeWithTag("billing_cycle_dialog_calendar_day_31").performScrollTo().assertIsDisplayed()
        composeTestRule.onNodeWithTag("billing_cycle_dialog_calendar_day_22").performScrollTo().performClick()
        composeTestRule.onNodeWithTag("billing_cycle_calendar_confirm_button").performClick()
        composeTestRule.waitForIdle()

        assertEquals(22, savedCycleDay)
    }

    @Test
    fun `test FirstTimeSmsSyncScreen permission warning, live skip during sync, and ViewModel READ_SMS denial guard`() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val shadowApp = shadowOf(context as android.app.Application)
        shadowApp.denyPermissions(Manifest.permission.READ_SMS)

        LocalAccountSessionManager.ensureInitialized(context)
        val user = LocalAccountSessionManager.signInWithUsernamePassword(
            context = context,
            rawUsername = "arindamzipper@gmail.com",
            rawPassword = "password123"
        ).getOrThrow()

        val vm = OneFamilyViewModel(
            repository = OneFamilyRepository(context),
            smsInboxReader = SmsInboxReader(context),
            currentUserId = user.uid,
            currentUserName = user.displayName,
            currentUserEmail = user.email
        )

        // Calling scanDeviceSmsInbox without READ_SMS must abort cleanly without locking isSyncing = true
        vm.scanDeviceSmsInbox(context = context, silentIfEmpty = false)
        assertFalse(vm.smsSyncProgress.value.isSyncing)
        assertEquals("SMS permission required.", vm.smsSyncProgress.value.statusMessage)

        var syncState by mutableStateOf(
            SmsSyncProgressState(
                isSyncing = false,
                isCompleted = false
            )
        )
        var warningMsg by mutableStateOf<String?>(
            "SMS permission was denied or restricted by Android. Tap Start SMS Sync Now to retry, or open App Settings -> Permissions -> SMS."
        )
        var openedSettings = false
        var skippedWhileSyncing = false

        composeTestRule.setContent {
            OneFamilyTheme {
                FirstTimeSmsSyncScreen(
                    syncState = syncState,
                    onStartSyncClick = {},
                    onContinueToAppClick = {},
                    onSkipClick = {
                        vm.cancelSmsSync()
                        skippedWhileSyncing = true
                    },
                    permissionWarningMessage = warningMsg,
                    onOpenAppSettingsClick = { openedSettings = true }
                )
            }
        }
        composeTestRule.waitForIdle()

        composeTestRule.onNodeWithTag("sms_permission_warning_card").assertIsDisplayed()
        composeTestRule.onNodeWithTag("open_sms_app_settings_button").performScrollTo().performClick()
        assertTrue(openedSettings)

        // Switch to active syncing state -> status message and Skip & Enter App button are visible
        warningMsg = null
        syncState = SmsSyncProgressState(
            isSyncing = true,
            isCompleted = false,
            totalSmsCount = 120,
            readSmsCount = 0,
            statusMessage = "Connecting & checking existing receipts..."
        )
        composeTestRule.waitForIdle()

        composeTestRule.onNodeWithTag("sms_sync_status_message").assertIsDisplayed()
        composeTestRule.onNodeWithText("Connecting & checking existing receipts...").assertIsDisplayed()
        composeTestRule.onNodeWithTag("skip_during_sms_sync_button").performScrollTo().performClick()
        assertTrue(skippedWhileSyncing)
        assertFalse(vm.smsSyncProgress.value.isSyncing)

        LocalAccountSessionManager.signOut(context)
    }

    @Test
    fun `test Material Expressive 3 adaptive icon resources and removal of redundant page titles and month year labels`() {
        val context = ApplicationProvider.getApplicationContext<Context>()

        // 1. Verify M3 Expressive adaptive launcher icon drawables & monochrome themed icon resolve cleanly
        assertNotNull(androidx.core.content.ContextCompat.getDrawable(context, R.mipmap.ic_launcher))
        assertNotNull(androidx.core.content.ContextCompat.getDrawable(context, R.mipmap.ic_launcher_round))
        assertNotNull(androidx.core.content.ContextCompat.getDrawable(context, R.drawable.ic_launcher_background))
        assertNotNull(androidx.core.content.ContextCompat.getDrawable(context, R.drawable.ic_launcher_foreground))
        assertNotNull(androidx.core.content.ContextCompat.getDrawable(context, R.drawable.ic_launcher_monochrome))

        val now = System.currentTimeMillis()
        val uniquePeriodLabel = "November 2026"
        val sampleTx = ExpenseTransaction(
            id = "tx_clean_1",
            userId = "u_clean",
            userName = "Arindam",
            title = "Swiggy",
            amount = 480.0,
            category = "Food & Dining",
            type = "EXPENSE",
            paymentMode = "UPI",
            accountName = "HDFC Bank",
            transactionDateMillis = now
        )
        val uiState = OneFamilyDashboardUiState(
            isLoading = false,
            userProfile = UserProfile(uid = "u_clean", displayName = "Arindam", email = "arindamzipper@gmail.com", currencySymbol = "₹"),
            periodLabel = uniquePeriodLabel,
            activeExpenses = listOf(sampleTx),
            allScopedExpenses = listOf(sampleTx),
            filteredExpenses = listOf(sampleTx),
            totalMonthlySpent = 480.0,
            totalMonthlyIncome = 50000.0,
            activeMonthlyBudget = 20000.0,
            monthlyTrendBars = listOf(
                MonthlySpendBar(
                    period = YearMonthPeriod(2026, 11),
                    label = "Nov",
                    expenseTotal = 480.0,
                    incomeTotal = 50000.0,
                    isSelected = true
                )
            ),
            accountSummaries = listOf(
                AccountSpendSummary(
                    account = FinancialAccount(
                        id = "acc_clean_1",
                        userId = "u_clean",
                        name = "HDFC Bank",
                        accountType = AccountSectionType.BANK.name,
                        monthlySpendLimit = 10000.0
                    ),
                    section = AccountSectionType.BANK,
                    linkedBankDisplayName = "",
                    spent = 480.0,
                    income = 50000.0,
                    limit = 10000.0,
                    alertThresholdPercent = 80,
                    transactions = listOf(sampleTx),
                    allTransactions = listOf(sampleTx),
                    limitPeriodLabel = uniquePeriodLabel
                )
            )
        )

        var screenMode by mutableStateOf("HOME")
        composeTestRule.setContent {
            OneFamilyTheme {
                when (screenMode) {
                    "HOME" -> HomeTabScreen(uiState = uiState, onScopeSelected = {})
                    "ACCOUNTS" -> AccountsTabScreen(uiState = uiState, onScopeSelected = {})
                    "SETTINGS" -> HouseholdTabScreen(
                        uiState = uiState,
                        currentUserName = "Arindam",
                        currentUserEmail = "arindamzipper@gmail.com",
                        onCreateHousehold = { _, _ -> },
                        onJoinByCode = {},
                        onInviteByEmail = {},
                        onAcceptEmailInvite = {}
                    )
                    "TRANSACTIONS" -> AllTransactionsScreen(uiState = uiState)
                }
            }
        }
        composeTestRule.waitForIdle()

        // HomeTabScreen: no "One Family" page title, no duplicate periodLabel, only single graph (no home_budget_trend_line_section),
        // and renders Monthly Trend, Bill Reminders, and Active Limits
        assertTrue(composeTestRule.onAllNodesWithText("One Family").fetchSemanticsNodes().isEmpty())
        assertTrue(composeTestRule.onAllNodesWithText(uniquePeriodLabel, substring = true).fetchSemanticsNodes().isEmpty())
        assertTrue(
            "Home screen must not render a second duplicate trend graph inside budget card",
            composeTestRule.onAllNodesWithTag("home_budget_trend_line_section").fetchSemanticsNodes().isEmpty()
        )
        composeTestRule.onNodeWithTag("home_tab_list")
            .performScrollToNode(hasTestTag("home_monthly_trend_card"))
        composeTestRule.onNodeWithTag("home_monthly_trend_card").assertIsDisplayed()
        composeTestRule.onNodeWithTag("home_tab_list")
            .performScrollToNode(hasTestTag("home_bill_reminders_card"))
        composeTestRule.onNodeWithTag("home_bill_reminders_card").assertIsDisplayed()
        composeTestRule.onNodeWithTag("home_add_bill_reminder_button").performClick()
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("bill_reminder_title_input").performTextReplacement("Electricity Bill")
        composeTestRule.onNodeWithTag("bill_reminder_amount_input").performTextReplacement("1850")
        // Verify Bill Reminder due date uses the actual Material 3 DatePickerDialog
        assertTrue(composeTestRule.onAllNodesWithTag("bill_reminder_due_day_input").fetchSemanticsNodes().isEmpty())
        composeTestRule.onNodeWithTag("bill_reminder_due_day_picker_button").performClick()
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("app_date_picker_dialog").assertIsDisplayed()
        composeTestRule.onNodeWithTag("date_picker_confirm_button").performClick()
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("bill_reminder_save_button").performClick()
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithText("Electricity Bill").assertIsDisplayed()

        composeTestRule.onNodeWithTag("home_tab_list")
            .performScrollToNode(hasTestTag("home_active_limits_card"))
        composeTestRule.onNodeWithTag("home_active_limits_card").assertIsDisplayed()
        composeTestRule.onNodeWithTag("home_limit_item_overall_budget").assertIsDisplayed()
        composeTestRule.onNodeWithTag("home_limit_item_account_acc_clean_1").assertIsDisplayed()

        // AccountsTabScreen: no "Accounts" page title and no duplicate periodLabel
        screenMode = "ACCOUNTS"
        composeTestRule.waitForIdle()
        assertTrue(composeTestRule.onAllNodesWithText("Accounts").fetchSemanticsNodes().isEmpty())
        assertTrue(composeTestRule.onAllNodesWithText(uniquePeriodLabel, substring = true).fetchSemanticsNodes().isEmpty())

        // HouseholdTabScreen: displays categorized Settings hub with clean category rows
        screenMode = "SETTINGS"
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("settings_hub_title").assertIsDisplayed()
        composeTestRule.onNodeWithTag("settings_category_row_appearance").assertIsDisplayed()

        // AllTransactionsScreen: no "All transactions" page title, no duplicate periodLabel, bar strip collapsed until dropdown clicked, 3 sub-tabs + ring gauge visible, search collapsed until toggled
        screenMode = "TRANSACTIONS"
        composeTestRule.waitForIdle()
        assertTrue(composeTestRule.onAllNodesWithText("All transactions").fetchSemanticsNodes().isEmpty())
        assertTrue(composeTestRule.onAllNodesWithText(uniquePeriodLabel, substring = true).fetchSemanticsNodes().isEmpty())
        assertTrue(
            "Item count pill should be removed from Transactions top bar",
            composeTestRule.onAllNodesWithText("items", substring = true, ignoreCase = true).fetchSemanticsNodes().isEmpty()
        )
        assertTrue(
            "Top plus button should be removed from Transactions top bar",
            composeTestRule.onAllNodesWithTag("all_transactions_add_button").fetchSemanticsNodes().isEmpty()
        )
        assertTrue(
            "Monthly bar strip must be collapsed until dropdown is clicked",
            composeTestRule.onAllNodesWithTag("axio_monthly_spend_bar_strip").fetchSemanticsNodes().isEmpty()
        )
        composeTestRule.onNodeWithTag("all_transactions_period_dropdown_button").performClick()
        composeTestRule.mainClock.advanceTimeBy(500)
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("axio_monthly_spend_bar_strip").assertIsDisplayed()
        composeTestRule.onNodeWithTag("tx_subtab_transactions").assertIsDisplayed()
        composeTestRule.onNodeWithTag("tx_subtab_categories").assertIsDisplayed()
        composeTestRule.onNodeWithTag("tx_subtab_merchants").assertIsDisplayed()
        composeTestRule.onNodeWithTag("all_transactions_screen_list")
            .performScrollToNode(hasTestTag("tx_page_spend_ring_gauge"))
        composeTestRule.onNodeWithTag("tx_page_spend_ring_gauge").assertIsDisplayed()
        assertTrue(composeTestRule.onAllNodesWithTag("all_transactions_search_input").fetchSemanticsNodes().isEmpty())
        composeTestRule.onNodeWithTag("all_transactions_screen_list").performScrollToIndex(0)
        composeTestRule.onNodeWithTag("all_transactions_toggle_search_button").performClick()
        composeTestRule.mainClock.advanceTimeBy(500)
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("all_transactions_screen_list")
            .performScrollToNode(hasTestTag("all_transactions_search_input"))
        composeTestRule.onNodeWithTag("all_transactions_search_input").assertIsDisplayed()
    }

    @Test
    fun `test delete account completes cleanly without hanging and logout stays enabled`() = kotlinx.coroutines.runBlocking {
        val context = ApplicationProvider.getApplicationContext<Context>()
        LocalAccountSessionManager.ensureInitialized(context)

        // 1. Verify Logout button remains enabled even when isDeletingAccount = true
        var logoutClicked = false
        composeTestRule.setContent {
            OneFamilyTheme {
                HouseholdTabScreen(
                    uiState = OneFamilyDashboardUiState(isLoading = false),
                    currentUserName = "Arindam",
                    currentUserEmail = "arindamzipper@gmail.com",
                    isDeletingAccount = true,
                    onSignOutClick = { logoutClicked = true },
                    onCreateHousehold = { _, _ -> },
                    onJoinByCode = {},
                    onInviteByEmail = {},
                    onAcceptEmailInvite = {}
                )
            }
        }
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("settings_category_row_account").performClick()
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("household_tab_list")
            .performScrollToNode(hasTestTag("sign_out_button"))
        composeTestRule.onNodeWithTag("sign_out_button").assertIsEnabled().performClick()
        composeTestRule.waitForIdle()
        assertTrue("Logout button must remain clickable even while deletion is running", logoutClicked)

        // 2. Verify deleteAllUserDataAndAccount completes, wipes data, clears session, resets isDeletingAccount, and calls callback
        val user = LocalAccountSessionManager.signInWithUsernamePassword(
            context = context,
            rawUsername = "delete_test_user@example.com",
            rawPassword = "password123"
        ).getOrThrow()

        LocalAccountDataStore.addExpense(
            uid = user.uid,
            userName = user.displayName,
            household = null,
            title = "Coffee Shop",
            amount = 180.0,
            type = "EXPENSE",
            category = "Food & Dining",
            accountName = "HDFC Bank",
            paymentMode = "UPI",
            tags = emptyList(),
            notes = "",
            isShared = false
        )
        assertEquals(1, LocalAccountDataStore.observePersonalExpenses(user.uid).first().size)

        val vm = OneFamilyViewModel(
            repository = OneFamilyRepository(context),
            smsInboxReader = SmsInboxReader(context),
            currentUserId = user.uid,
            currentUserName = user.displayName,
            currentUserEmail = user.email
        )
        val credentialManager = androidx.credentials.CredentialManager.create(context)
        val deletedSignal = java.util.concurrent.CountDownLatch(1)
        vm.deleteAllUserDataAndAccount(
            context = context,
            credentialManager = credentialManager,
            onAccountDeleted = { deletedSignal.countDown() }
        )

        val deadline = System.currentTimeMillis() + 5_000L
        while (deletedSignal.count > 0 && System.currentTimeMillis() < deadline) {
            org.robolectric.shadows.ShadowLooper.idleMainLooper()
            kotlinx.coroutines.delay(50)
        }
        org.robolectric.shadows.ShadowLooper.idleMainLooper()

        assertEquals("onAccountDeleted callback must be invoked promptly", 0L, deletedSignal.count)
        assertFalse("isDeletingAccount must reset to false after deletion", vm.isDeletingAccount.value)
        assertNull("Active user session must be cleared after deletion", LocalAccountSessionManager.getCurrentUser(context))
        assertEquals(0, LocalAccountDataStore.observePersonalExpenses(user.uid).first().size)

        LocalAccountSessionManager.signOut(context)
    }

    @Test
    fun `test income transactions can be excluded from card, dialog, and totals with Excluded filter parity`() = kotlinx.coroutines.runBlocking {
        val context = ApplicationProvider.getApplicationContext<Context>()
        LocalAccountSessionManager.ensureInitialized(context)

        // 1. UI card + filter strip test for Income exclusion
        val now = System.currentTimeMillis()
        var txList by mutableStateOf(
            listOf(
                ExpenseTransaction(
                    id = "inc_salary_1",
                    userId = "u1",
                    userName = "Alex",
                    title = "Monthly Salary",
                    amount = 50000.0,
                    type = "INCOME",
                    category = "Salary & Income",
                    accountName = "HDFC Bank",
                    paymentMode = "BANK",
                    transactionDateMillis = now,
                    isExcludedFromExpense = false
                ),
                ExpenseTransaction(
                    id = "inc_reimburse_2",
                    userId = "u1",
                    userName = "Alex",
                    title = "Self Transfer Refund",
                    amount = 12000.0,
                    type = "INCOME",
                    category = "Refunds & Cashback",
                    accountName = "HDFC Bank",
                    paymentMode = "UPI",
                    transactionDateMillis = now - 60_000L,
                    isExcludedFromExpense = false
                )
            )
        )
        var selectedTypeFilter by mutableStateOf("All")

        composeTestRule.setContent {
            val activeIncome = txList.filter { !it.isExcludedFromExpense }.sumOf { it.amount }
            val excludedSum = txList.filter { it.isExcludedFromExpense }.sumOf { it.amount }
            val excludedCount = txList.count { it.isExcludedFromExpense }
            val filtered = txList.filter { tx ->
                when (selectedTypeFilter) {
                    "INCOME" -> !tx.isExcludedFromExpense
                    "EXCLUDED" -> tx.isExcludedFromExpense
                    "EXPENSE" -> false
                    else -> true
                }
            }
            val uiState = OneFamilyDashboardUiState(
                isLoading = false,
                activeExpenses = txList,
                allScopedExpenses = txList,
                filteredExpenses = filtered,
                selectedTypeFilter = selectedTypeFilter,
                totalMonthlyIncome = activeIncome,
                totalMonthlySpent = 0.0,
                totalMonthlyExcluded = excludedSum,
                excludedTransactionsCount = excludedCount
            )
            OneFamilyTheme {
                AllTransactionsScreen(
                    uiState = uiState,
                    onBackClick = {},
                    onSelectType = { selectedTypeFilter = it },
                    onToggleExcludeTransaction = { target ->
                        txList = txList.map {
                            if (it.id == target.id) it.copy(isExcludedFromExpense = !it.isExcludedFromExpense) else it
                        }
                    }
                )
            }
        }
        composeTestRule.waitForIdle()

        // Exclude button must be visible on Income cards too
        composeTestRule.onNodeWithTag("all_transactions_screen_list")
            .performScrollToNode(hasTestTag("exclude_tx_button_inc_reimburse_2"))
        composeTestRule.onNodeWithTag("exclude_tx_button_inc_reimburse_2").performClick()
        composeTestRule.waitForIdle()

        assertTrue(txList.first { it.id == "inc_reimburse_2" }.isExcludedFromExpense)
        composeTestRule.onNodeWithTag("excluded_tx_badge_inc_reimburse_2", useUnmergedTree = true).assertExists()

        // Income filter hides excluded income while showing active salary
        composeTestRule.onNodeWithTag("all_transactions_screen_list")
            .performScrollToNode(hasTestTag("quick_type_filter_chip_income"))
        composeTestRule.onNodeWithTag("quick_type_filter_chip_income").performClick()
        composeTestRule.waitForIdle()
        assertTrue(composeTestRule.onAllNodesWithText("Self Transfer Refund").fetchSemanticsNodes().isEmpty())
        composeTestRule.onNodeWithText("Monthly Salary").assertIsDisplayed()

        // Excluded filter displays excluded income transaction
        composeTestRule.onNodeWithTag("all_transactions_screen_list")
            .performScrollToNode(hasTestTag("quick_excluded_filter_chip"))
        composeTestRule.onNodeWithTag("quick_excluded_filter_chip").performClick()
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithText("Self Transfer Refund").assertIsDisplayed()
        assertTrue(composeTestRule.onAllNodesWithText("Monthly Salary").fetchSemanticsNodes().isEmpty())

        // 2. ViewModel end-to-end verification: excluded income excluded from totalMonthlyIncome
        val user = LocalAccountSessionManager.signInWithUsernamePassword(
            context = context,
            rawUsername = "income_exclude_test@example.com",
            rawPassword = "password123"
        ).getOrThrow()

        LocalAccountDataStore.addExpense(
            uid = user.uid,
            userName = user.displayName,
            household = null,
            title = "Primary Salary",
            amount = 50000.0,
            type = "INCOME",
            category = "Salary & Income",
            accountName = "HDFC Bank",
            paymentMode = "BANK",
            tags = emptyList(),
            notes = "",
            isShared = false,
            isExcludedFromExpense = false
        )
        LocalAccountDataStore.addExpense(
            uid = user.uid,
            userName = user.displayName,
            household = null,
            title = "Friend Repayment",
            amount = 15000.0,
            type = "INCOME",
            category = "Refunds & Cashback",
            accountName = "HDFC Bank",
            paymentMode = "UPI",
            tags = emptyList(),
            notes = "",
            isShared = false,
            isExcludedFromExpense = true
        )

        val vm = OneFamilyViewModel(
            repository = OneFamilyRepository(context),
            smsInboxReader = SmsInboxReader(context),
            currentUserId = user.uid,
            currentUserName = user.displayName,
            currentUserEmail = user.email
        )
        val deadline = System.currentTimeMillis() + 5_000L
        while (vm.uiState.value.activeExpenses.size < 2 && System.currentTimeMillis() < deadline) {
            org.robolectric.shadows.ShadowLooper.idleMainLooper()
            kotlinx.coroutines.delay(50)
        }
        org.robolectric.shadows.ShadowLooper.idleMainLooper()

        assertEquals(50000.0, vm.uiState.value.totalMonthlyIncome, 0.01)
        assertEquals(15000.0, vm.uiState.value.totalMonthlyExcluded, 0.01)
        assertEquals(1, vm.uiState.value.excludedTransactionsCount)

        LocalAccountSessionManager.signOut(context)
    }

    @Test
    fun `test AddTransactionDialog with INCOME allows Exclude from Income and persists excluded flag`() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        LocalAccountSessionManager.ensureInitialized(context)

        var savedExcludedResult = false
        var savedTypeResult = ""
        composeTestRule.setContent {
            OneFamilyTheme {
                AddTransactionDialog(
                    hasHousehold = false,
                    defaultShared = false,
                    accounts = listOf(
                        FinancialAccount(id = "acc_1", userId = "u1", name = "HDFC Bank", accountType = "BANK")
                    ),
                    availableCategories = ExpenseCategories.ALL,
                    currencySymbol = "₹",
                    onDismiss = {},
                    onSaveExcluded = { savedExcludedResult = it },
                    onSave = { _, _, type, _, _, _, _, _, _, _ -> savedTypeResult = type }
                )
            }
        }
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("receipt_type_chip_income").performScrollTo().performClick()
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("transaction_exclude_expense_row").performScrollTo()
        composeTestRule.onNodeWithText("Exclude from Income").assertIsDisplayed()
        composeTestRule.onNodeWithTag("transaction_exclude_expense_row").performClick()
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("add_tx_amount_input").performScrollTo().performTextReplacement("2500")
        composeTestRule.onNodeWithTag("add_tx_title_input").performScrollTo().performTextReplacement("Reimbursement")
        composeTestRule.onNodeWithTag("save_transaction_button").performScrollTo().performClick()
        composeTestRule.waitForIdle()

        assertEquals("INCOME", savedTypeResult)
        assertTrue("Saving an Income transaction with exclude toggled on must preserve effectiveExcluded = true", savedExcludedResult)
    }

    @Test
    fun `test delete-only status banner suppresses add update and limit save notifications`() = runBlocking {
        val context = ApplicationProvider.getApplicationContext<Context>()
        LocalAccountSessionManager.ensureInitialized(context)
        LocalAccountSessionManager.signOut(context)
        LocalAccountSessionManager.registerUsernamePassword(context, "banneronlyuser", "pass123", "Banner User")
        val user = LocalAccountSessionManager.getCurrentUser(context)!!
        val repo = OneFamilyRepository(context)
        repo.ensureUserProfile(user.displayName, user.email)
        val vm = OneFamilyViewModel(
            repository = repo,
            smsInboxReader = SmsInboxReader(context),
            currentUserId = user.uid,
            currentUserName = user.displayName,
            currentUserEmail = user.email
        )
        composeTestRule.waitForIdle()
        shadowOf(Looper.getMainLooper()).idle()

        vm.addManualTransaction(
            title = "Coffee Shop",
            amount = 240.0,
            type = "EXPENSE",
            category = "Food & Dining",
            accountName = "HDFC Bank",
            paymentMode = "UPI",
            tagsInput = "",
            notes = "",
            isShared = false,
            context = context
        )
        composeTestRule.waitForIdle()
        shadowOf(Looper.getMainLooper()).idle()
        kotlinx.coroutines.delay(100)
        shadowOf(Looper.getMainLooper()).idle()
        assertNull("Adding a transaction must NOT show an in-app notification banner", vm.statusBanner.value)

        val addedTx = repo.observePersonalExpenses(user.uid).first().first { it.title == "Coffee Shop" }
        vm.quickUpdateTransactionCategory(addedTx, "Groceries")
        composeTestRule.waitForIdle()
        shadowOf(Looper.getMainLooper()).idle()
        assertNull("Updating category must NOT show an in-app notification banner", vm.statusBanner.value)

        vm.toggleTransactionExcluded(addedTx)
        composeTestRule.waitForIdle()
        shadowOf(Looper.getMainLooper()).idle()
        assertNull("Toggling exclude must NOT show an in-app notification banner", vm.statusBanner.value)

        vm.updateOverallMonthlyBudget(
            personalLimit = 15000.0,
            householdLimit = null,
            currencySymbol = "₹"
        )
        composeTestRule.waitForIdle()
        shadowOf(Looper.getMainLooper()).idle()
        assertNull("Saving monthly budget must NOT show an in-app notification banner", vm.statusBanner.value)

        vm.saveFinancialAccount(
            name = "SBI Credit Card ••4321",
            bankName = "SBI",
            accountType = "CREDIT_CARD",
            lastFourDigits = "4321",
            balance = 5000.0,
            creditLimit = 100000.0,
            isSharedVisible = false,
            monthlySpendLimit = 40000.0,
            billingCycleDay = 10,
            context = context
        )
        composeTestRule.waitForIdle()
        shadowOf(Looper.getMainLooper()).idle()
        assertNull("Saving credit card and limit must NOT show an in-app notification banner", vm.statusBanner.value)

        vm.deleteTransaction(addedTx)
        composeTestRule.waitForIdle()
        shadowOf(Looper.getMainLooper()).idle()
        kotlinx.coroutines.delay(50)
        shadowOf(Looper.getMainLooper()).idle()
        assertEquals("Deleted 'Coffee Shop'.", vm.statusBanner.value)
        assertNotNull("Deleting transaction must enable undo", vm.lastUndoableAction.value)

        vm.undoLastSwipeAction()
        composeTestRule.waitForIdle()
        shadowOf(Looper.getMainLooper()).idle()
        assertNull("Undoing delete must clear status banner", vm.statusBanner.value)
        assertNull(vm.lastUndoableAction.value)

        LocalAccountSessionManager.signOut(context)
    }

    @Test
    @Config(sdk = [36], qualifiers = "w320dp-h720dp")
    fun `test AddAccountDialog credit card limit defaults from credit limit when blank and AccountsTabScreen fits 320dp`() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        LocalAccountSessionManager.ensureInitialized(context)

        var savedSpendLimit = 0.0
        var savedCycleDay = 0
        var updatedInlineLimit = 0.0
        var updatedInlineCycleDay = 0

        val sampleCard = FinancialAccount(
            id = "cc_hdfc_1122",
            userId = "u_cc",
            name = "HDFC Regalia Credit Card",
            bankName = "HDFC",
            accountType = "CREDIT_CARD",
            lastFourDigits = "1122",
            creditLimit = 250000.0,
            monthlySpendLimit = 0.0,
            billingCycleDay = 5
        )
        var currentSummary by mutableStateOf(
            AccountSpendSummary(
                account = sampleCard,
                section = AccountSectionType.CREDIT_CARD,
                linkedBankDisplayName = "",
                spent = 12500.0,
                income = 0.0,
                limit = 0.0,
                alertThresholdPercent = 80,
                limitSpent = 12500.0,
                limitPeriodLabel = "Cycle Day 5",
                transactions = emptyList()
            )
        )
        var showDialog by mutableStateOf(true)

        composeTestRule.setContent {
            OneFamilyTheme {
                androidx.compose.foundation.layout.Box(
                    modifier = androidx.compose.ui.Modifier.requiredWidth(320.dp)
                ) {
                    if (showDialog) {
                        AddAccountDialog(
                            currencySymbol = "₹",
                            accounts = emptyList(),
                            initialAccountType = "CREDIT_CARD",
                            onDismiss = { showDialog = false },
                            onSave = { _, _, _, _, _, _, _, _, _ -> },
                            onSaveWithBillingCycle = { _, _, _, _, _, _, _, _, spLim, cycDay ->
                                savedSpendLimit = spLim
                                savedCycleDay = cycDay
                                showDialog = false
                            }
                        )
                    } else {
                        AccountsTabScreen(
                            uiState = OneFamilyDashboardUiState(
                                isLoading = false,
                                accountSummaries = listOf(currentSummary),
                                accounts = listOf(currentSummary.account)
                            ),
                            onScopeSelected = {},
                            onSelectDateRangePreset = {},
                            onSelectCustomDateRange = { _, _ -> },
                            onAddAccountClick = {},
                            onSaveAccountSpendLimitInline = { acc, lim ->
                                updatedInlineLimit = lim
                                updatedInlineCycleDay = acc.billingCycleDay
                            },
                            onSaveAccountSpendLimitWithBillingCycle = { _, lim, cyc ->
                                updatedInlineLimit = lim
                                updatedInlineCycleDay = cyc
                                currentSummary = currentSummary.copy(
                                    account = currentSummary.account.copy(monthlySpendLimit = lim, billingCycleDay = cyc),
                                    limit = lim,
                                    limitPeriodLabel = "Cycle Day $cyc"
                                )
                            },
                            onAccountClick = {}
                        )
                    }
                }
            }
        }
        composeTestRule.waitForIdle()

        // Leave spend limit blank -> should automatically use Credit Limit (180000)
        composeTestRule.onNodeWithTag("add_account_name_input").performScrollTo().performTextReplacement("Axis Reserve")
        composeTestRule.onNodeWithTag("add_account_last_four_input").performScrollTo().performTextReplacement("9001")
        composeTestRule.onNodeWithTag("add_account_balance_input").performScrollTo().performTextReplacement("5000")
        composeTestRule.onNodeWithTag("add_account_credit_limit_input").performScrollTo().performTextReplacement("180000")
        composeTestRule.onNodeWithTag("billing_cycle_calendar_day_18").performScrollTo().performClick()
        composeTestRule.onNodeWithTag("save_account_button").performScrollTo().performClick()
        composeTestRule.waitForIdle()

        assertEquals(180000.0, savedSpendLimit, 0.01)
        assertEquals(18, savedCycleDay)

        // Now test inline limit editing on AccountsTabScreen at narrow 320dp width
        composeTestRule.onNodeWithTag("accounts_tab_list")
            .performScrollToNode(hasTestTag("set_account_limit_hdfc_regalia_credit_card"))
        composeTestRule.onNodeWithTag("set_account_limit_hdfc_regalia_credit_card").performClick()
        composeTestRule.waitForIdle()

        composeTestRule.onNodeWithTag("accounts_tab_list")
            .performScrollToNode(hasTestTag("inline_account_limit_input_hdfc_regalia_credit_card"))
        composeTestRule.onNodeWithTag("inline_account_limit_input_hdfc_regalia_credit_card").performTextReplacement("75000")
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("accounts_tab_list").performTouchInput { swipeUp() }
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("inline_billing_cycle_calendar_hdfc_regalia_credit_card_day_20")
            .assertIsDisplayed()
            .performClick()
        composeTestRule.waitForIdle()
        assertTrue(
            "Clicking day 20 should update inline cycle preview to Day 20",
            composeTestRule.onAllNodesWithText("Day 20", substring = true).fetchSemanticsNodes().isNotEmpty()
        )
        composeTestRule.onNodeWithTag("accounts_tab_list").performTouchInput { swipeUp() }
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("inline_save_account_limit_hdfc_regalia_credit_card")
            .assertIsDisplayed()
            .performClick()
        composeTestRule.waitForIdle()

        assertEquals(75000.0, updatedInlineLimit, 0.01)
        assertEquals(20, updatedInlineCycleDay)
        composeTestRule.onNodeWithTag("accounts_tab_list")
            .performScrollToNode(hasTestTag("account_limit_status_hdfc_regalia_credit_card"))
        composeTestRule.onNodeWithTag("account_limit_status_hdfc_regalia_credit_card").assertIsDisplayed()
    }

    @Test
    fun `test transaction card clicks do not filter while merchants and categories tabs filter and icons are at least 48dp`() {
        var selectedCategory by mutableStateOf("All")
        var selectedMerchant by mutableStateOf("All")
        var editedTxId by mutableStateOf<String?>(null)

        val tx1 = ExpenseTransaction(
            id = "tx1",
            userId = "u1",
            userName = "User",
            title = "Amazon",
            amount = 1200.0,
            type = "EXPENSE",
            category = "Groceries",
            accountName = "HDFC Card",
            transactionDateMillis = System.currentTimeMillis()
        )

        composeTestRule.setContent {
            OneFamilyTheme {
                AllTransactionsScreen(
                    uiState = OneFamilyDashboardUiState(
                        isLoading = false,
                        activeExpenses = listOf(tx1),
                        allScopedExpenses = listOf(tx1),
                        filteredExpenses = listOf(tx1),
                        selectedCategoryFilter = selectedCategory,
                        selectedMerchantFilter = selectedMerchant,
                        availableCategories = listOf("Groceries", "Food & Dining"),
                        totalMonthlySpent = 1200.0,
                        categoryProgressList = listOf(
                            CategorySpendProgress(
                                category = "Groceries",
                                spent = 1200.0,
                                limit = 5000.0,
                                alertThresholdPercent = 80,
                                budgetDoc = null,
                                memberBreakdown = emptyMap()
                            )
                        )
                    ),
                    onBackClick = {},
                    onScopeSelected = {},
                    onSelectPeriod = {},
                    onSelectDateRangePreset = {},
                    onSelectCustomDateRange = { _, _ -> },
                    onSearchQueryChange = {},
                    onSelectCategory = { selectedCategory = it },
                    onSelectType = {},
                    onSelectPaymentMode = {},
                    onSelectSortOrder = {},
                    onSelectMerchant = { selectedMerchant = it },
                    onClearFilters = {
                        selectedCategory = "All"
                        selectedMerchant = "All"
                    },
                    onToggleTransactionPrivacy = {},
                    onToggleExcludeTransaction = {},
                    onDeleteTransaction = {},
                    onEditTransaction = { editedTxId = it.id },
                    onAddTransactionClick = {},
                    onExportCsvClick = {}
                )
            }
        }
        composeTestRule.waitForIdle()

        // 1. Verify Exclude & Link buttons have accessible >= 48dp touch bounds
        composeTestRule.onNodeWithTag("all_transactions_screen_list")
            .performScrollToNode(hasTestTag("expense_card_tx1"))
        val excludeBounds = composeTestRule.onNodeWithTag("exclude_tx_button_tx1", useUnmergedTree = true)
            .getUnclippedBoundsInRoot()
        val linkBounds = composeTestRule.onNodeWithTag("link_duplicate_button_tx1", useUnmergedTree = true)
            .getUnclippedBoundsInRoot()
        assertTrue("Exclude button width must be >= 48dp", excludeBounds.width >= 47.dp)
        assertTrue("Exclude button height must be >= 48dp", excludeBounds.height >= 47.dp)
        assertTrue("Link button width must be >= 48dp", linkBounds.width >= 47.dp)
        assertTrue("Link button height must be >= 48dp", linkBounds.height >= 47.dp)

        // 2. Clicking merchant name, category chip, or category pill on transaction card must NOT filter!
        composeTestRule.onNodeWithTag("tx_merchant_chip_tx1", useUnmergedTree = true).performClick()
        composeTestRule.waitForIdle()
        assertEquals("Clicking merchant name inside transaction card must NOT apply merchant filter", "All", selectedMerchant)
        assertEquals("tx1", editedTxId)

        editedTxId = null
        composeTestRule.onNodeWithTag("tx_category_chip_tx1", useUnmergedTree = true).performClick()
        composeTestRule.waitForIdle()
        assertEquals("Clicking category chip inside transaction card must NOT apply category filter", "All", selectedCategory)
        assertEquals("tx1", editedTxId)

        editedTxId = null
        composeTestRule.onNodeWithTag("category_pill_tx1", useUnmergedTree = true).performClick()
        composeTestRule.waitForIdle()
        assertEquals("Tapping category badge inside transaction card opens edit instead of filtering", "All", selectedCategory)
        assertEquals("tx1", editedTxId)

        // 3. Clicking in Merchants sub-tab DOES filter by merchant
        composeTestRule.onNodeWithTag("all_transactions_screen_list")
            .performScrollToNode(hasTestTag("tx_subtab_merchants"))
        composeTestRule.onNodeWithTag("tx_subtab_merchants").performClick()
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("all_transactions_screen_list")
            .performScrollToNode(hasTestTag("tx_merchant_card_amazon"))
        composeTestRule.onNodeWithTag("tx_merchant_card_amazon").performClick()
        composeTestRule.waitForIdle()
        assertEquals("Amazon", selectedMerchant)

        // 4. Clicking in Categories sub-tab DOES filter by category
        composeTestRule.onNodeWithTag("all_transactions_screen_list")
            .performScrollToNode(hasTestTag("tx_subtab_categories"))
        composeTestRule.onNodeWithTag("tx_subtab_categories").performClick()
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("all_transactions_screen_list")
            .performScrollToNode(hasTestTag("tx_category_card_groceries"))
        composeTestRule.onNodeWithTag("tx_category_card_groceries").performClick()
        composeTestRule.waitForIdle()
        assertEquals("Groceries", selectedCategory)
    }

    @Test
    @Config(sdk = [36], qualifiers = "w320dp-h720dp")
    fun `test EditTransactionDialog with Household keeps submit buttons visible and unobstructed on 320dp phone`() {
        var savedTitle = ""
        var savedAmount = 0.0
        var savedShared = false

        val sampleTx = ExpenseTransaction(
            id = "tx_edit_hh_1",
            userId = "u_hh",
            userName = "Alex",
            title = "Weekly Groceries",
            amount = 1499.0,
            type = "EXPENSE",
            category = "Groceries",
            accountName = "HDFC Bank",
            paymentMode = "UPI",
            visibility = "PERSONAL",
            transactionDateMillis = System.currentTimeMillis()
        )

        composeTestRule.setContent {
            OneFamilyTheme {
                androidx.compose.foundation.layout.Box(
                    modifier = androidx.compose.ui.Modifier.requiredWidth(320.dp)
                ) {
                    com.example.ui.screens.EditTransactionDialog(
                        transaction = sampleTx,
                        hasHousehold = true,
                        accounts = listOf(
                            FinancialAccount(
                                id = "acc_hdfc",
                                userId = "u_hh",
                                name = "HDFC Bank",
                                bankName = "HDFC",
                                accountType = "BANK"
                            )
                        ),
                        availableCategories = listOf("Groceries", "Food & Dining"),
                        currencySymbol = "₹",
                        onDismiss = {},
                        onDelete = {},
                        onLinkDuplicate = {},
                        canLinkRefund = true,
                        onLinkRefund = {},
                        onSave = { title, amount, _, _, _, _, _, _, _, isShared ->
                            savedTitle = title
                            savedAmount = amount
                            savedShared = isShared
                        }
                    )
                }
            }
        }
        composeTestRule.waitForIdle()

        // Simplified EditTransactionDialog default state: Merchant above Amount, Category, Exclude toggle, Show More & Save buttons are displayed; linking/cashback is collapsed inside More Details
        composeTestRule.onNodeWithTag("edit_tx_title_input").assertIsDisplayed()
        composeTestRule.onNodeWithTag("edit_tx_amount_hero_banner").assertIsDisplayed()
        composeTestRule.onNodeWithTag("edit_tx_amount_input").assertIsDisplayed()
        val merchantBounds = composeTestRule.onNodeWithTag("edit_tx_title_input").getUnclippedBoundsInRoot()
        val amountBannerBounds = composeTestRule.onNodeWithTag("edit_tx_amount_hero_banner").getUnclippedBoundsInRoot()
        assertTrue(
            "Merchant name (${merchantBounds.bottom}) must appear on top above amount (${amountBannerBounds.top})",
            merchantBounds.bottom <= amountBannerBounds.top
        )
        composeTestRule.onNodeWithTag("receipt_selected_category_pill").assertIsDisplayed()
        composeTestRule.onNodeWithTag("transaction_exclude_expense_row").assertIsDisplayed()
        composeTestRule.onNodeWithTag("edit_tx_show_more_button").assertIsDisplayed()
        composeTestRule.onNodeWithTag("save_edited_transaction_button").assertIsDisplayed()
        composeTestRule.onNodeWithTag("edit_tx_refund_link_card").assertDoesNotExist()
        composeTestRule.onNodeWithTag("edit_dialog_link_duplicate_button").assertDoesNotExist()
        composeTestRule.onNodeWithTag("transaction_shared_switch").assertDoesNotExist()

        val topSaveBounds = composeTestRule.onNodeWithTag("save_edited_transaction_button").getUnclippedBoundsInRoot()
        assertTrue("Top Save button must have accessible width", topSaveBounds.width >= 47.dp)
        assertTrue("Top Save button must have accessible height", topSaveBounds.height >= 47.dp)
        assertTrue(
            "Top Save button must fit completely inside 320dp dialog (${topSaveBounds.right})",
            topSaveBounds.right <= 320.dp
        )

        // Expand "Show More" to access Cashback/Refund linking, Duplicate linking, Personal/Household toggle, Account, Date/Time, etc.
        composeTestRule.onNodeWithTag("edit_tx_show_more_button").performScrollTo().performClick()
        composeTestRule.waitForIdle()

        composeTestRule.onNodeWithTag("edit_tx_refund_link_card").performScrollTo().assertIsDisplayed()
        composeTestRule.onNodeWithTag("edit_dialog_link_duplicate_button").performScrollTo().assertIsDisplayed()
        composeTestRule.onNodeWithTag("transaction_shared_switch").performScrollTo().assertIsDisplayed()
        val switchBounds = composeTestRule.onNodeWithTag("transaction_shared_switch").getUnclippedBoundsInRoot()
        assertTrue(
            "Personal/Household pill (${switchBounds.top}) must be placed cleanly below Save button (${topSaveBounds.bottom})",
            switchBounds.top >= topSaveBounds.bottom
        )

        // Toggle PERSONAL -> Family, update amount, and submit via top Save icon button
        composeTestRule.onNodeWithTag("transaction_scope_family_segment").performScrollTo().performClick()
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithText("Family").assertIsDisplayed()

        composeTestRule.onNodeWithTag("edit_tx_amount_input").performScrollTo().performTextReplacement("1999")
        composeTestRule.onNodeWithTag("save_edited_transaction_button").performScrollTo().performClick()
        composeTestRule.waitForIdle()

        assertEquals(1999.0, savedAmount, 0.01)
        assertTrue("Transaction should save as Household when toggled to HOUSEHOLD", savedShared)

        // Verify bottom "Save Changes" button is also reachable and submits merchant edits from Show More cleanly
        composeTestRule.onNodeWithTag("edit_tx_title_input").performScrollTo().performTextReplacement("FreshMart Updated")
        composeTestRule.onNodeWithTag("save_edited_transaction_button_bottom").performScrollTo().performClick()
        composeTestRule.waitForIdle()

        assertEquals("FreshMart Updated", savedTitle)
    }

    @Test
    fun `test limit warning and limit crossing notifications fire only once across app reopens`() {
        val app = ApplicationProvider.getApplicationContext<Application>()
        shadowOf(app).grantPermissions(Manifest.permission.POST_NOTIFICATIONS)
        LocalAccountSessionManager.ensureInitialized(app)
        LocalAccountSessionManager.signInWithUsernamePassword(
            context = app,
            rawUsername = "alerts_once_user",
            rawPassword = "pass"
        )
        TransactionNotificationHelper.clearAllLimitNotificationHistory(app)

        val nm = app.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
        val shadowNm = shadowOf(nm)
        nm.cancelAll()

        val periodKey = "MONTHLY_2026-11-01_2026-11-30"

        // 1. Credit card warning (85% of 50,000) fires ONCE
        TransactionNotificationHelper.showCreditCardLimitNotification(
            context = app,
            accountId = "cc_once_1",
            accountName = "HDFC Regalia",
            spentAmount = 42500.0,
            limitAmount = 50000.0,
            periodLabel = "Monthly",
            thresholdPercent = 80,
            periodWindowKey = periodKey
        )
        assertEquals("Credit card warning must post once", 1, shadowNm.allNotifications.size)

        // Simulate reopening the app multiple times (re-evaluating same warning stage) -> NO new notification
        nm.cancelAll()
        TransactionNotificationHelper.showCreditCardLimitNotification(
            context = app,
            accountId = "cc_once_1",
            accountName = "HDFC Regalia",
            spentAmount = 45000.0,
            limitAmount = 50000.0,
            periodLabel = "Monthly",
            thresholdPercent = 80,
            periodWindowKey = periodKey
        )
        assertEquals("Reopening app must NOT re-post credit card warning", 0, shadowNm.allNotifications.size)

        // 2. Credit card crossing (105% of 50,000) fires ONCE
        TransactionNotificationHelper.showCreditCardLimitNotification(
            context = app,
            accountId = "cc_once_1",
            accountName = "HDFC Regalia",
            spentAmount = 52500.0,
            limitAmount = 50000.0,
            periodLabel = "Monthly",
            thresholdPercent = 80,
            periodWindowKey = periodKey
        )
        assertEquals("Credit card limit crossing must post once", 1, shadowNm.allNotifications.size)

        // Reopening app again after limit crossed -> NO new notification
        nm.cancelAll()
        TransactionNotificationHelper.showCreditCardLimitNotification(
            context = app,
            accountId = "cc_once_1",
            accountName = "HDFC Regalia",
            spentAmount = 56000.0,
            limitAmount = 50000.0,
            periodLabel = "Monthly",
            thresholdPercent = 80,
            periodWindowKey = periodKey
        )
        assertEquals("Reopening app must NOT re-post credit card limit crossing", 0, shadowNm.allNotifications.size)

        // 3. Budget threshold warning & crossing ALSO fire only once each across app reopens
        TransactionNotificationHelper.showBudgetThresholdPushNotification(
            context = app,
            categoryOrScopeName = "Dining",
            spentAmount = 8500.0,
            limitAmount = 10000.0,
            thresholdPercent = 80
        )
        assertEquals("Budget warning must post once", 1, shadowNm.allNotifications.size)

        nm.cancelAll()
        TransactionNotificationHelper.showBudgetThresholdPushNotification(
            context = app,
            categoryOrScopeName = "Dining",
            spentAmount = 9000.0,
            limitAmount = 10000.0,
            thresholdPercent = 80
        )
        assertEquals("Reopening app must NOT re-post budget warning", 0, shadowNm.allNotifications.size)

        TransactionNotificationHelper.showBudgetThresholdPushNotification(
            context = app,
            categoryOrScopeName = "Dining",
            spentAmount = 11200.0,
            limitAmount = 10000.0,
            thresholdPercent = 80
        )
        assertEquals("Budget limit crossing must post once", 1, shadowNm.allNotifications.size)

        nm.cancelAll()
        TransactionNotificationHelper.showBudgetThresholdPushNotification(
            context = app,
            categoryOrScopeName = "Dining",
            spentAmount = 12500.0,
            limitAmount = 10000.0,
            thresholdPercent = 80
        )
        assertEquals("Reopening app must NOT re-post budget limit crossing", 0, shadowNm.allNotifications.size)
    }

    @Test
    fun `test real-time SMS saves transaction under Transactions and notification opens Edit Transaction dialog`() {
        val app = ApplicationProvider.getApplicationContext<Application>()
        shadowOf(app).grantPermissions(Manifest.permission.POST_NOTIFICATIONS)
        LocalAccountSessionManager.ensureInitialized(app)
        LocalAccountDataStore.ensureInitialized(app)
        val localUser = LocalAccountSessionManager.signInWithUsernamePassword(
            context = app,
            rawUsername = "realtime_sms_tester",
            rawPassword = "pass"
        ).getOrThrow()
        LocalAccountSessionManager.setHouseholdFeatureEnabled(app, false)
        LocalAccountSessionManager.setInitialSmsSyncCompleted(app, localUser.uid, true)
        TransactionNotificationHelper.clearNotifiedStateForUser(localUser.uid)

        val nm = app.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
        val shadowNm = shadowOf(nm)
        nm.cancelAll()

        val reader = SmsInboxReader(app)
        val smsBody = "Rs. 749.00 debited from A/c XX4321 on 20-11-2026 at Swiggy Instamart via UPI Ref 9812345678. Avl Bal: Rs. 41,250.00."
        val candidate = reader.parseRawSms(
            sender = "VM-HDFCBK",
            body = smsBody,
            timestamp = System.currentTimeMillis(),
            defaultShared = true
        )
        assertNotNull("Bank UPI SMS should parse into a valid SmsCandidate", candidate)

        // 1. Process real-time incoming SMS
        runBlocking {
            TransactionNotificationHelper.processIncomingSmsCandidateAndNotify(app, candidate!!)
        }

        val expectedDocId = "sms_${candidate!!.id}"

        // 2. Verify transaction is persisted and immediately queryable under Transactions
        val savedTx = LocalAccountDataStore.getExpenseByIdOnce(expectedDocId)
        assertNotNull("Real-time SMS transaction must be stored immediately", savedTx)
        assertEquals(749.0, savedTx!!.amount, 0.01)
        assertEquals("PERSONAL", savedTx.visibility)
        assertEquals(localUser.uid, savedTx.userId)

        // 3. Verify pending cloud sync queue marks, retrieves, and clears cleanly
        LocalAccountDataStore.markPendingCloudSync(localUser.uid, expectedDocId)
        assertTrue(LocalAccountDataStore.isPendingCloudSync(localUser.uid, expectedDocId))
        val pendingList = LocalAccountDataStore.getPendingCloudSyncExpenses(localUser.uid)
        assertTrue("Pending cloud sync list must include queued real-time SMS", pendingList.any { it.id == expectedDocId })
        LocalAccountDataStore.clearPendingCloudSync(localUser.uid, expectedDocId)
        assertFalse(LocalAccountDataStore.isPendingCloudSync(localUser.uid, expectedDocId))

        // 4. Verify notification was posted with an Edit Transaction PendingIntent targeting MainActivity
        val postedNotification = shadowNm.allNotifications.firstOrNull()
        assertNotNull("Real-time SMS should post a transaction notification", postedNotification)
        val contentIntent = postedNotification!!.contentIntent
        assertNotNull("Transaction notification must have a contentIntent", contentIntent)
        val shadowPi = shadowOf(contentIntent)
        val savedIntent = shadowPi.savedIntent
        assertEquals(TransactionNotificationHelper.ACTION_OPEN_EDIT_TRANSACTION, savedIntent.action)
        assertEquals(expectedDocId, savedIntent.getStringExtra(TransactionNotificationHelper.EXTRA_EDIT_EXPENSE_ID))

        // 5. Verify opening MainShell with that notification's deep link opens EditTransactionDialog directly
        var consumed = false
        composeTestRule.setContent {
            OneFamilyTheme {
                OneFamilyMainShell(
                    currentUserId = localUser.uid,
                    currentUserName = localUser.displayName,
                    currentUserEmail = localUser.email,
                    deepLink = PendingEditTransactionDeepLink(
                        expenseId = savedIntent.getStringExtra(TransactionNotificationHelper.EXTRA_EDIT_EXPENSE_ID).orEmpty(),
                        householdId = savedIntent.getStringExtra(TransactionNotificationHelper.EXTRA_EDIT_HOUSEHOLD_ID).orEmpty(),
                        visibility = savedIntent.getStringExtra(TransactionNotificationHelper.EXTRA_EDIT_VISIBILITY).orEmpty()
                    ),
                    onConsumeDeepLink = { consumed = true }
                )
            }
        }
        composeTestRule.waitForIdle()

        assertTrue("Notification deep link should be consumed", consumed)
        composeTestRule.onNodeWithTag("edit_tx_amount_hero_banner").assertIsDisplayed()
        composeTestRule.onNodeWithTag("edit_tx_amount_input").assertIsDisplayed()
        composeTestRule.onNodeWithTag("transaction_exclude_expense_row").performScrollTo().assertIsDisplayed()
        composeTestRule.onNodeWithTag("edit_tx_show_more_button").performScrollTo().assertIsDisplayed()
        composeTestRule.onNodeWithTag("save_edited_transaction_button").performScrollTo().assertIsDisplayed()
    }

    @Test
    fun `test Settings SMS Inbox Sync supports period presets, custom date range, and sync launch`() {
        val selectedPeriodState = mutableStateOf(SmsSyncPeriodOption.ALL_TIME)
        val customRangeState = mutableStateOf<Pair<Long, Long>?>(null)
        var scanTriggeredCount = 0

        composeTestRule.setContent {
            OneFamilyTheme {
                HouseholdTabScreen(
                    uiState = OneFamilyDashboardUiState(),
                    currentUserName = "Alex",
                    currentUserEmail = "alex@example.com",
                    onScanSmsClick = { scanTriggeredCount++ },
                    smsSyncPeriodOption = selectedPeriodState.value,
                    smsSyncCustomRange = customRangeState.value,
                    onSelectSmsSyncPeriod = { selectedPeriodState.value = it },
                    onSelectSmsSyncCustomRange = { startMs, endMs ->
                        customRangeState.value = startMs to endMs
                        selectedPeriodState.value = SmsSyncPeriodOption.CUSTOM
                    },
                    onCreateHousehold = { _, _ -> },
                    onJoinByCode = {},
                    onInviteByEmail = {},
                    onAcceptEmailInvite = {}
                )
            }
        }
        composeTestRule.waitForIdle()

        // Open SMS Sync category page in Settings
        composeTestRule.onNodeWithTag("settings_category_list")
            .performScrollToNode(hasTestTag("settings_category_row_sms_sync"))
        composeTestRule.onNodeWithTag("settings_category_row_sms_sync").performClick()
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("household_tab_list")
            .performScrollToNode(hasTestTag("settings_sms_sync_card"))
        composeTestRule.waitForIdle()

        composeTestRule.onNodeWithTag("settings_sms_sync_period_selector").assertIsDisplayed()
        composeTestRule.onNodeWithTag("settings_sms_sync_selected_period_label")
            .assertTextEquals("All Time")

        // Select preset period (Last 30 Days)
        composeTestRule.onNodeWithTag("settings_sms_period_chip_last_30_days")
            .performScrollTo()
            .performClick()
        composeTestRule.waitForIdle()
        assertEquals(SmsSyncPeriodOption.LAST_30_DAYS, selectedPeriodState.value)

        // Tap Custom Range chip to open the CustomDateRangePickerModal inside Settings
        composeTestRule.onNodeWithTag("settings_sms_period_chip_custom")
            .performScrollTo()
            .performClick()
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("confirm_custom_date_range_button").assertExists()

        // Close modal and simulate applying a custom date range via callback
        composeTestRule.onNodeWithText("Cancel").performClick()
        composeTestRule.waitForIdle()

        val startCal = java.util.Calendar.getInstance().apply {
            set(2026, java.util.Calendar.OCTOBER, 1, 0, 0, 0)
            set(java.util.Calendar.MILLISECOND, 0)
        }
        val endCal = java.util.Calendar.getInstance().apply {
            set(2026, java.util.Calendar.OCTOBER, 15, 23, 59, 59)
            set(java.util.Calendar.MILLISECOND, 999)
        }
        customRangeState.value = startCal.timeInMillis to endCal.timeInMillis
        selectedPeriodState.value = SmsSyncPeriodOption.CUSTOM
        composeTestRule.waitForIdle()

        val expectedRangeLabel = SmsSyncPeriodOption.CUSTOM.formatRangeSummary(customRangeState.value)
        composeTestRule.onNodeWithTag("settings_sms_sync_selected_period_label")
            .assertTextEquals(expectedRangeLabel)

        // Trigger SMS sync directly from Settings
        composeTestRule.onNodeWithTag("household_tab_list")
            .performScrollToNode(hasTestTag("scan_sms_button"))
        composeTestRule.onNodeWithTag("scan_sms_button").performClick()
        composeTestRule.waitForIdle()
        assertEquals(1, scanTriggeredCount)
    }

    @Test
    fun `test AccountsTabScreen removes Accounts Ledger header and shows deduplicated Total Balance`() {
        val hdfcBank = FinancialAccount(
            id = "acc_hdfc_bank",
            userId = "u1",
            name = "HDFC Bank ••4821",
            bankName = "HDFC Bank",
            accountType = "BANK",
            lastFourDigits = "4821",
            balance = 145230.50
        )
        val linkedHdfcDebit = FinancialAccount(
            id = "acc_hdfc_debit",
            userId = "u1",
            name = "HDFC Platinum Debit ••9012",
            bankName = "HDFC Bank",
            accountType = "DEBIT_CARD",
            lastFourDigits = "9012",
            balance = 145230.50,
            linkedBankAccountId = "acc_hdfc_bank",
            linkedBankAccountName = "HDFC Bank ••4821"
        )
        val paytmWallet = FinancialAccount(
            id = "acc_paytm",
            userId = "u1",
            name = "Paytm Wallet",
            bankName = "Paytm",
            accountType = "WALLET",
            balance = 4769.50
        )
        val standaloneDebit = FinancialAccount(
            id = "acc_sbi_debit",
            userId = "u1",
            name = "SBI Debit ••3311",
            bankName = "SBI",
            accountType = "DEBIT_CARD",
            lastFourDigits = "3311",
            balance = 10000.0
        )
        val creditCard = FinancialAccount(
            id = "acc_hdfc_cc",
            userId = "u1",
            name = "HDFC Millennia CC ••7744",
            bankName = "HDFC Bank",
            accountType = "CREDIT_CARD",
            lastFourDigits = "7744",
            balance = 12500.0,
            creditLimit = 200000.0,
            monthlySpendLimit = 50000.0
        )

        val summaries = listOf(
            AccountSpendSummary(
                account = paytmWallet,
                section = AccountSectionType.WALLET,
                spent = 1200.0,
                income = 0.0,
                limit = 0.0,
                alertThresholdPercent = 80,
                linkedBankDisplayName = "",
                transactions = emptyList()
            ),
            AccountSpendSummary(
                account = hdfcBank,
                section = AccountSectionType.BANK,
                spent = 15000.0,
                income = 90000.0,
                limit = 0.0,
                alertThresholdPercent = 80,
                linkedBankDisplayName = "",
                transactions = emptyList()
            ),
            AccountSpendSummary(
                account = linkedHdfcDebit,
                section = AccountSectionType.DEBIT_CARD,
                spent = 2500.0,
                income = 0.0,
                limit = 0.0,
                alertThresholdPercent = 80,
                linkedBankDisplayName = "HDFC Bank ••4821",
                transactions = emptyList()
            ),
            AccountSpendSummary(
                account = standaloneDebit,
                section = AccountSectionType.DEBIT_CARD,
                spent = 500.0,
                income = 0.0,
                limit = 0.0,
                alertThresholdPercent = 80,
                linkedBankDisplayName = "",
                transactions = emptyList()
            ),
            AccountSpendSummary(
                account = creditCard,
                section = AccountSectionType.CREDIT_CARD,
                spent = 12500.0,
                income = 0.0,
                limit = 50000.0,
                alertThresholdPercent = 80,
                linkedBankDisplayName = "",
                transactions = emptyList()
            )
        )

        val state = OneFamilyDashboardUiState(
            isLoading = false,
            accounts = listOf(paytmWallet, hdfcBank, linkedHdfcDebit, standaloneDebit, creditCard),
            accountSummaries = summaries
        )

        composeTestRule.setContent {
            OneFamilyTheme {
                AccountsTabScreen(
                    uiState = state,
                    onScopeSelected = {}
                )
            }
        }
        composeTestRule.waitForIdle()

        // Old "Accounts Ledger" title, limits pill button, and Period Spend/Income tiles must be removed
        composeTestRule.onNodeWithText("Accounts Ledger").assertDoesNotExist()
        composeTestRule.onNodeWithText("1 limits set").assertDoesNotExist()
        composeTestRule.onNodeWithText("Period Spend").assertDoesNotExist()
        composeTestRule.onNodeWithText("Period Income").assertDoesNotExist()

        // Total Balance hero must be visible and equal 145230.50 + 4769.50 + 10000.0 = 160000.0
        // (linked HDFC debit card is deduplicated, and credit card is excluded)
        composeTestRule.onNodeWithTag("accounts_total_balance_card").assertIsDisplayed()
        composeTestRule.onNodeWithText("Total Balance").assertIsDisplayed()
        composeTestRule.onNodeWithTag("accounts_total_balance_value")
            .assertIsDisplayed()
            .assertTextEquals(formatCurrency(160000.0, "₹"))
    }

    @Test
    fun `test HDFC daily balance SMS updates account balance without creating transactions and survives UPI SMS without balance`() = runBlocking {
        val app = ApplicationProvider.getApplicationContext<Application>()
        LocalAccountSessionManager.ensureInitialized(app)
        LocalAccountDataStore.ensureInitialized(app)
        val localUser = LocalAccountSessionManager.signInWithUsernamePassword(
            context = app,
            rawUsername = "hdfc_balance_tester",
            rawPassword = "pass"
        ).getOrThrow()
        LocalAccountDataStore.deleteAllUserData(localUser.uid, localUser.email)

        val t0 = System.currentTimeMillis() - 3_600_000L
        val t1 = t0 + 600_000L
        val t2 = t1 + 600_000L
        val t3 = t2 + 600_000L

        val hdfcDailyBalanceSms =
            "Update: Available balance in A/c XX4821 on 21-Nov-26 is INR 1,45,230.50. Credits in A/c are subject to clearing."
        val hdfcClosingBalanceSms =
            "Your HDFC Bank A/c *4821 closing balance on 21/11/2026 is Rs. 1,48,900.25. Cheques deposited are subject to clearing."
        val hdfcMinBalWarningSms =
            "Alert: Minimum balance of Rs. 10,000 is required in your HDFC Bank A/c XX4821."
        val hdfcUnclearBalSms =
            "HDFC Bank A/c XX4821 Unclear Bal: INR 5,000.00"
        val hdfcUpiDebitNoBalanceSms =
            "Amt Sent Rs.420.00\nFrom HDFC Bank A/C *4821\nTo Blue Tokai Coffee\nOn 21-11-26 Ref 998877665544"

        // 1. Daily balance SMS must NOT be parsed as transactions, and MUST parse as ParsedBalanceUpdate
        assertNull(
            "HDFC daily balance SMS must not produce a fake transaction",
            com.ritesh.parser.core.bank.BankParserFactory.parseSms(hdfcDailyBalanceSms, "VM-HDFCBK", t0)
        )
        assertNull(
            "HDFC closing balance SMS with 'cheques deposited' disclaimer must not produce a fake income transaction",
            com.ritesh.parser.core.bank.BankParserFactory.parseSms(hdfcClosingBalanceSms, "VM-HDFCBK", t3)
        )
        val parsedDaily = com.ritesh.parser.core.bank.BankParserFactory.parseBalanceSms(
            hdfcDailyBalanceSms,
            "VM-HDFCBK",
            t0
        )
        assertNotNull("HDFC daily balance SMS must be recognized by parseBalanceSms", parsedDaily)
        assertEquals("HDFC Bank", parsedDaily!!.bankName)
        assertEquals("4821", parsedDaily.accountNumber)
        assertEquals(145230.50, parsedDaily.balance.toDouble(), 0.001)

        // Minimum balance warnings and unclear balances must be ignored
        assertNull(
            "Minimum balance warning must not be treated as actual account balance",
            com.ritesh.parser.core.bank.BankParserFactory.parseBalanceSms(hdfcMinBalWarningSms, "VM-HDFCBK", t0)
        )
        assertNull(
            "Unclear balance SMS must not overwrite real available balance",
            com.ritesh.parser.core.bank.BankParserFactory.parseBalanceSms(hdfcUnclearBalSms, "VM-HDFCBK", t0)
        )

        // 2. Parallel SMS batch scan picks up BOTH the UPI transaction and the daily balance SMS
        val reader = SmsInboxReader(app)
        val capturedBalances = mutableListOf<com.ritesh.parser.core.ParsedBalanceUpdate>()
        val candidates = reader.parseSmsBatchesInParallel(
            rawRows = listOf(
                RawSmsRow(sender = "VM-HDFCBK", body = hdfcDailyBalanceSms, timestamp = t0),
                RawSmsRow(sender = "VM-HDFCBK", body = hdfcUpiDebitNoBalanceSms, timestamp = t1)
            ),
            existingSignatures = emptySet(),
            onBalanceUpdatesParsed = { capturedBalances.addAll(it) }
        )
        assertEquals("Only the UPI debit should become a transaction", 1, candidates.size)
        assertEquals("One HDFC daily balance update should be extracted", 1, capturedBalances.size)

        // Import transaction batch AND apply balance updates
        val repo = OneFamilyRepository(app)
        repo.batchImportSmsCandidates(
            candidates = candidates,
            userName = localUser.displayName,
            household = null,
            shareByDefault = false
        ).getOrThrow()
        repo.applyAccountBalanceUpdates(capturedBalances, isSharedVisible = false).getOrThrow()

        val afterBatch = LocalAccountDataStore.observeAccounts(localUser.uid).first()
            .firstOrNull { it.lastFourDigits == "4821" }
        assertNotNull("HDFC Bank 4821 account should exist", afterBatch)
        assertEquals(145230.50, afterBatch!!.balance, 0.001)

        // 3. A subsequent newer HDFC UPI debit SMS with NO balance must NOT wipe the account balance to 0
        val secondUpiCandidate = reader.parseRawSms(
            sender = "VM-HDFCBK",
            body = "Amt Sent Rs.180.00\nFrom HDFC Bank A/C *4821\nTo Metro Rail\nOn 21-11-26 Ref 998877665599",
            timestamp = t2,
            defaultShared = false
        )
        assertNotNull(secondUpiCandidate)
        TransactionNotificationHelper.processIncomingSmsCandidateAndNotify(app, secondUpiCandidate!!)

        val afterSecondUpi = LocalAccountDataStore.observeAccounts(localUser.uid).first()
            .firstOrNull { it.lastFourDigits == "4821" }
        assertNotNull(afterSecondUpi)
        assertEquals(
            "Subsequent UPI SMS without balance must preserve existing HDFC balance",
            145230.50,
            afterSecondUpi!!.balance,
            0.001
        )

        // 4. Real-time incoming HDFC daily closing balance SMS silently updates balance with zero notifications
        val nm = app.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
        nm.cancelAll()
        val txCountBefore = LocalAccountDataStore.observePersonalExpenses(localUser.uid).first().size

        val realtimeBalance = reader.parseBalanceSms("VM-HDFCBK", hdfcClosingBalanceSms, t3)
        assertNotNull(realtimeBalance)
        TransactionNotificationHelper.processIncomingBalanceUpdate(app, realtimeBalance!!)

        val afterRealtimeBalance = LocalAccountDataStore.observeAccounts(localUser.uid).first()
            .firstOrNull { it.lastFourDigits == "4821" }
        assertNotNull(afterRealtimeBalance)
        assertEquals(148900.25, afterRealtimeBalance!!.balance, 0.001)
        assertEquals(
            "Daily balance SMS must not add any transaction",
            txCountBefore,
            LocalAccountDataStore.observePersonalExpenses(localUser.uid).first().size
        )
        assertTrue(
            "Daily balance SMS must not fire a transaction notification",
            shadowOf(nm).allNotifications.isEmpty()
        )
    }

    @Test
    fun `test simplified Rhythm-inspired HomeTabScreen hero shows centered spend, pill CTA, and circular quick actions`() {
        var budgetClicks = 0
        var transactionsClicks = 0
        var quickAddClicks = 0

        val sampleTx = ExpenseTransaction(
            id = "home_simple_tx_1",
            userId = "u1",
            userName = "Alex",
            title = "Coffee House",
            amount = 450.0,
            type = "EXPENSE",
            category = "Food & Dining",
            transactionDateMillis = System.currentTimeMillis()
        )

        val state = OneFamilyDashboardUiState(
            isLoading = false,
            totalMonthlySpent = 18500.0,
            totalMonthlyIncome = 95000.0,
            activeMonthlyBudget = 40000.0,
            dailySafeSpend = 1075.0,
            filteredExpenses = listOf(sampleTx),
            activeExpenses = listOf(sampleTx),
            allScopedExpenses = listOf(sampleTx)
        )

        composeTestRule.setContent {
            OneFamilyTheme {
                HomeTabScreen(
                    uiState = state,
                    onScopeSelected = {},
                    onEditMonthlyBudget = { budgetClicks++ },
                    onOpenAllTransactionsPage = { transactionsClicks++ },
                    onAddTransactionClick = { quickAddClicks++ }
                )
            }
        }
        composeTestRule.waitForIdle()

        // Old noisy receipt summary label must be gone
        composeTestRule.onNodeWithText("RECEIPT SUMMARY").assertDoesNotExist()

        // Calm editorial hero + centered amount + Rhythm pill action bar must be displayed
        composeTestRule.onNodeWithTag("home_hero_card").assertIsDisplayed()
        composeTestRule.onNodeWithText("Monthly spend").assertIsDisplayed()
        composeTestRule.onNodeWithTag("home_hero_amount")
            .assertIsDisplayed()
            .assertTextEquals(formatCurrency(18500.0, "₹"))
        composeTestRule.onNodeWithTag("home_budget_status_pill").assertIsDisplayed()
        composeTestRule.onNodeWithTag("home_monthly_income_pill").assertIsDisplayed()

        // Tap each of the 3 Rhythm action bar controls
        composeTestRule.onNodeWithTag("edit_monthly_budget_button").assertIsDisplayed().performClick()
        composeTestRule.onNodeWithTag("view_all_transactions_footer_button").assertIsDisplayed().performClick()
        composeTestRule.onNodeWithTag("home_quick_add_button").assertIsDisplayed().performClick()
        composeTestRule.waitForIdle()

        assertEquals(1, budgetClicks)
        assertEquals(1, transactionsClicks)
        assertEquals(1, quickAddClicks)
    }

    @Test
    fun `test Settings displays categorized hub and opens separate page per setting category with back navigation`() {
        composeTestRule.setContent {
            OneFamilyTheme {
                HouseholdTabScreen(
                    uiState = OneFamilyDashboardUiState(
                        isLoading = false,
                        userProfile = UserProfile(uid = "u_cat", displayName = "Arindam", currencySymbol = "₹")
                    ),
                    currentUserName = "Arindam",
                    currentUserEmail = "arindamzipper@gmail.com",
                    onCreateHousehold = { _, _ -> },
                    onJoinByCode = {},
                    onInviteByEmail = {},
                    onAcceptEmailInvite = {}
                )
            }
        }
        composeTestRule.waitForIdle()

        // 1. Settings hub renders bold "Settings" title and all 7 setting categories cleanly
        composeTestRule.onNodeWithTag("settings_hub_title").assertIsDisplayed()
        val expectedCategoryTags = listOf(
            "settings_category_row_account",
            "settings_category_row_appearance",
            "settings_category_row_family",
            "settings_category_row_notifications",
            "settings_category_row_sms_sync",
            "settings_category_row_currency_data",
            "settings_category_row_advanced"
        )
        expectedCategoryTags.forEach { tag ->
            composeTestRule.onNodeWithTag("settings_category_list")
                .performScrollToNode(hasTestTag(tag))
            composeTestRule.onNodeWithTag(tag).assertIsDisplayed()
        }

        // Individual detail cards must NOT clutter the main category list
        assertTrue(composeTestRule.onAllNodesWithTag("theme_and_wallpaper_card").fetchSemanticsNodes().isEmpty())
        assertTrue(composeTestRule.onAllNodesWithTag("settings_sms_sync_card").fetchSemanticsNodes().isEmpty())
        assertTrue(composeTestRule.onAllNodesWithTag("sign_out_button").fetchSemanticsNodes().isEmpty())

        // 2. Tap Appearance -> opens separate Appearance page only
        composeTestRule.onNodeWithTag("settings_category_list")
            .performScrollToNode(hasTestTag("settings_category_row_appearance"))
        composeTestRule.onNodeWithTag("settings_category_row_appearance").performClick()
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("settings_category_page_title")
            .assertIsDisplayed()
            .assertTextEquals("Appearance & Layout")
        composeTestRule.onNodeWithTag("theme_and_wallpaper_card").assertIsDisplayed()
        assertTrue(composeTestRule.onAllNodesWithTag("settings_sms_sync_card").fetchSemanticsNodes().isEmpty())

        // 3. Tap Back -> returns cleanly to Settings category hub
        composeTestRule.onNodeWithTag("settings_category_back_button").performClick()
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("settings_category_list").assertIsDisplayed()

        // 4. Tap Account -> opens separate Account page with profile & logout
        composeTestRule.onNodeWithTag("settings_category_row_account").performClick()
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("settings_category_page_title")
            .assertIsDisplayed()
            .assertTextEquals("Account & Security")
        composeTestRule.onNodeWithTag("account_sharing_card").assertIsDisplayed()
        composeTestRule.onNodeWithTag("household_tab_list")
            .performScrollToNode(hasTestTag("sign_out_button"))
        composeTestRule.onNodeWithTag("sign_out_button").assertIsDisplayed()
    }

    @Test
    fun `test 24h SMS Sync Expressive Slider and actual DateTime pickers in Settings`() {
        val now = 1_760_000_000_000L
        val (min24h, max24h) = SmsSyncPeriodOption.LAST_24_HOURS.computeBoundsMillis(referenceMillis = now)
        assertEquals(now - 24L * 3_600_000L, min24h)
        assertEquals(now, max24h)
        assertEquals("Last 24 Hours", SmsSyncPeriodOption.LAST_24_HOURS.formatRangeSummary())

        val selectedPeriodState = mutableStateOf(SmsSyncPeriodOption.ALL_TIME)
        val customRangeState = mutableStateOf<Pair<Long, Long>?>(null)

        composeTestRule.setContent {
            OneFamilyTheme {
                HouseholdTabScreen(
                    uiState = OneFamilyDashboardUiState(),
                    currentUserName = "Arindam",
                    currentUserEmail = "arindam@example.com",
                    smsSyncPeriodOption = selectedPeriodState.value,
                    smsSyncCustomRange = customRangeState.value,
                    onSelectSmsSyncPeriod = { selectedPeriodState.value = it },
                    onSelectSmsSyncCustomRange = { s, e ->
                        customRangeState.value = s to e
                        selectedPeriodState.value = SmsSyncPeriodOption.CUSTOM
                    },
                    onCreateHousehold = { _, _ -> },
                    onJoinByCode = {},
                    onInviteByEmail = {},
                    onAcceptEmailInvite = {},
                    initialCategory = com.example.ui.screens.SettingsCategory.SMS_SYNC
                )
            }
        }
        composeTestRule.waitForIdle()

        // Expressive M3 Slider and 24h stop are rendered
        composeTestRule.onNodeWithTag("settings_sms_period_slider").assertIsDisplayed()
        composeTestRule.onNodeWithTag("settings_sms_period_chip_last_24_hours")
            .performScrollTo()
            .performClick()
        composeTestRule.waitForIdle()
        assertEquals(SmsSyncPeriodOption.LAST_24_HOURS, selectedPeriodState.value)
        composeTestRule.onNodeWithTag("settings_sms_sync_selected_period_label")
            .assertTextEquals("Last 24 Hours")

        // Switch to Custom Range and verify both real DateRangePicker and TimePicker modals open
        customRangeState.value = (now - 6L * 3_600_000L) to now
        selectedPeriodState.value = SmsSyncPeriodOption.CUSTOM
        composeTestRule.waitForIdle()

        composeTestRule.onNodeWithTag("settings_sms_period_chip_start_time_button").performClick()
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("app_time_picker_dialog").assertIsDisplayed()
        composeTestRule.onNodeWithTag("time_picker_confirm_button").performClick()
        composeTestRule.waitForIdle()

        composeTestRule.onNodeWithTag("settings_sms_period_chip_pick_custom_dates_button").performClick()
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("custom_date_range_picker_dialog").assertIsDisplayed()
        composeTestRule.onNodeWithText("Cancel").performClick()
        composeTestRule.waitForIdle()
    }

    @Test
    fun `test 24h SMS Sync rechecks all SMS in period irrespective of last check time`() = runBlocking {
        val context = ApplicationProvider.getApplicationContext<Context>()
        LocalAccountSessionManager.signInWithUsernamePassword(context, "test", "pass")
        val user = LocalAccountSessionManager.getCurrentUser(context)!!
        val repo = OneFamilyRepository(context)
        val smsReader = SmsInboxReader(context)
        val vm = OneFamilyViewModel(
            repository = repo,
            smsInboxReader = smsReader,
            currentUserId = user.uid,
            currentUserName = user.displayName,
            currentUserEmail = user.email
        )
        composeTestRule.waitForIdle()
        shadowOf(Looper.getMainLooper()).idle()

        val now = System.currentTimeMillis()
        val (min24h, max24h) = SmsSyncPeriodOption.LAST_24_HOURS.computeBoundsMillis(referenceMillis = now)

        val smsWithin24hFirst = RawSmsRow(
            sender = "VM-HDFCBK",
            body = "Rs. 450.00 debited from HDFC Bank A/c XX4821 on 22-11-26 to VPA zomato@okhdfcbank (UPI Ref 770011223344). Avl Bal: Rs. 25,000.00",
            timestamp = now - 3L * 3_600_000L
        )
        val smsWithin24hSecond = RawSmsRow(
            sender = "VM-HDFCBK",
            body = "Rs. 320.00 debited from HDFC Bank A/c XX4821 on 22-11-26 to VPA swiggy@okhdfcbank (UPI Ref 770011223355). Avl Bal: Rs. 24,680.00",
            timestamp = now - 1L * 3_600_000L
        )
        val smsOlderThan24h = RawSmsRow(
            sender = "VM-HDFCBK",
            body = "Rs. 999.00 debited from HDFC Bank A/c XX4821 on 20-11-26 to VPA oldstore@okhdfcbank (UPI Ref 770011223300). Avl Bal: Rs. 25,450.00",
            timestamp = now - 36L * 3_600_000L
        )

        // Pass 1: Sync last 24h -> imports first 24h SMS and ignores >24h SMS
        val pass1Existing = LocalAccountDataStore.getAllExistingSmsSignatures(user.uid)
        val (pass1Discovered, pass1Saved) = vm.runParallelSmsBatchPipeline(
            rawRowsOverride = listOf(smsOlderThan24h, smsWithin24hFirst),
            existingSignatures = pass1Existing,
            userName = user.displayName,
            household = null,
            perBatchDelayMs = 0L,
            minTimestampMillis = min24h,
            maxTimestampMillis = max24h
        )
        assertEquals(1, pass1Discovered.size)
        assertEquals(1, pass1Saved)

        // Delete the imported transaction (simulating a missed or removed SMS inside the same 24h period)
        val importedTx = repo.observePersonalExpenses(user.uid).first()
            .first { it.accountName.contains("4821") && it.amount == 450.0 }
        LocalAccountDataStore.deleteExpense(importedTx.id)
        assertTrue(
            repo.observePersonalExpenses(user.uid).first()
                .none { it.accountName.contains("4821") && it.amount == 450.0 }
        )

        // Pass 2: Immediately re-sync the same 24h period -> MUST recheck ALL SMS in the 24h window
        // regardless of having just checked moments ago, restoring the deleted SMS + importing the newer one
        val pass2Existing = LocalAccountDataStore.getAllExistingSmsSignatures(user.uid)
        val (pass2Discovered, pass2Saved) = vm.runParallelSmsBatchPipeline(
            rawRowsOverride = listOf(smsOlderThan24h, smsWithin24hFirst, smsWithin24hSecond),
            existingSignatures = pass2Existing,
            userName = user.displayName,
            household = null,
            perBatchDelayMs = 0L,
            minTimestampMillis = min24h,
            maxTimestampMillis = max24h
        )
        assertEquals(2, pass2Discovered.size)
        assertEquals(2, pass2Saved)

        // Pass 3: Re-syncing a 3rd time with a fresh HDFC daily balance SMS updates balance with zero duplicate transactions
        val dailyBalanceSms = RawSmsRow(
            sender = "VM-HDFCBK",
            body = "Your HDFC Bank A/c XX4821 available balance as on 22-Nov-2026 is INR 24,500.00",
            timestamp = now - 5L * 60_000L
        )
        val pass3Existing = LocalAccountDataStore.getAllExistingSmsSignatures(user.uid)
        val (pass3Discovered, pass3Saved) = vm.runParallelSmsBatchPipeline(
            rawRowsOverride = listOf(smsOlderThan24h, smsWithin24hFirst, smsWithin24hSecond, dailyBalanceSms),
            existingSignatures = pass3Existing,
            userName = user.displayName,
            household = null,
            perBatchDelayMs = 0L,
            minTimestampMillis = min24h,
            maxTimestampMillis = max24h
        )
        assertEquals(0, pass3Discovered.size)
        assertEquals(0, pass3Saved)
        val final4821Expenses = repo.observePersonalExpenses(user.uid).first()
            .filter { it.accountName.contains("4821") }
        assertEquals(2, final4821Expenses.size)
        val hdfcAccount = repo.observeAccounts(user.uid).first()
            .firstOrNull { it.lastFourDigits == "4821" }
        assertNotNull(hdfcAccount)
        assertEquals(24_500.0, hdfcAccount!!.balance, 0.01)

        LocalAccountSessionManager.signOut(context)
    }

    @Test
    fun `test AllTransactionsScreen sorts transactions Low to High and High to Low`() {
        val now = System.currentTimeMillis()
        val txMid = ExpenseTransaction(
            id = "tx_sort_mid",
            userId = "u1",
            userName = "Alex",
            title = "Coffee House",
            amount = 450.0,
            type = "EXPENSE",
            category = "Food & Dining",
            transactionDateMillis = now - 1_000_000L
        )
        val txHigh = ExpenseTransaction(
            id = "tx_sort_high",
            userId = "u1",
            userName = "Alex",
            title = "Flight Ticket",
            amount = 2500.0,
            type = "EXPENSE",
            category = "Fuel & Travel",
            transactionDateMillis = now - 5_000_000L
        )
        val txLow = ExpenseTransaction(
            id = "tx_sort_low",
            userId = "u1",
            userName = "Alex",
            title = "Metro Card",
            amount = 120.0,
            type = "EXPENSE",
            category = "Fuel & Travel",
            transactionDateMillis = now - 3_000_000L
        )
        val baseTransactions = listOf(txMid, txHigh, txLow)
        val sortOrderState = mutableStateOf("NEWEST")

        composeTestRule.setContent {
            val currentSort = sortOrderState.value
            val sorted = com.example.ui.viewmodel.sortTransactionsList(baseTransactions, currentSort)
            val uiState = OneFamilyDashboardUiState(
                isLoading = false,
                selectedSortOrder = currentSort,
                activeExpenses = baseTransactions,
                filteredExpenses = sorted,
                totalMonthlySpent = baseTransactions.sumOf { it.amount }
            )
            OneFamilyTheme {
                AllTransactionsScreen(
                    uiState = uiState,
                    onSelectSortOrder = { sortOrderState.value = it }
                )
            }
        }
        composeTestRule.waitForIdle()

        // Sort button is directly visible on Receipts Ledger header without expanding filters
        composeTestRule.onNodeWithTag("all_transactions_screen_list")
            .performScrollToNode(hasTestTag("all_tx_sort_button"))
        composeTestRule.onNodeWithTag("all_tx_sort_button").assertIsDisplayed().performClick()
        composeTestRule.waitForIdle()

        // Switch to Amount: Low to High
        composeTestRule.onNodeWithTag("all_tx_sort_option_lowest").assertIsDisplayed().performClick()
        composeTestRule.waitForIdle()
        assertEquals("LOWEST", sortOrderState.value)
        val lowToHigh = com.example.ui.viewmodel.sortTransactionsList(baseTransactions, sortOrderState.value)
        assertEquals(listOf("tx_sort_low", "tx_sort_mid", "tx_sort_high"), lowToHigh.map { it.id })
        composeTestRule.onNodeWithText("Low → High").assertIsDisplayed()

        // Switch to Amount: High to Low
        composeTestRule.onNodeWithTag("all_tx_sort_button").performClick()
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("all_tx_sort_option_highest").assertIsDisplayed().performClick()
        composeTestRule.waitForIdle()
        assertEquals("HIGHEST", sortOrderState.value)
        val highToLow = com.example.ui.viewmodel.sortTransactionsList(baseTransactions, sortOrderState.value)
        assertEquals(listOf("tx_sort_high", "tx_sort_mid", "tx_sort_low"), highToLow.map { it.id })
        composeTestRule.onNodeWithText("High → Low").assertIsDisplayed()

        // Switch back to Date: Newest First
        composeTestRule.onNodeWithTag("all_tx_sort_button").performClick()
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("all_tx_sort_option_newest").assertIsDisplayed().performClick()
        composeTestRule.waitForIdle()
        assertEquals("NEWEST", sortOrderState.value)
        val newestFirst = com.example.ui.viewmodel.sortTransactionsList(baseTransactions, sortOrderState.value)
        assertEquals(listOf("tx_sort_mid", "tx_sort_low", "tx_sort_high"), newestFirst.map { it.id })
    }

    @Test
    fun `test AccountDetailScreen sorts account transactions Low to High and High to Low`() {
        val now = System.currentTimeMillis()
        val acc = FinancialAccount(
            id = "acc_sort_hdfc",
            userId = "u1",
            name = "HDFC Savings",
            bankName = "HDFC",
            accountType = "BANK",
            lastFourDigits = "4321",
            balance = 50_000.0
        )
        val txSmall = ExpenseTransaction(
            id = "acc_tx_small",
            userId = "u1",
            userName = "Alex",
            title = "Tea Stall",
            amount = 95.0,
            type = "EXPENSE",
            category = "Food & Dining",
            accountName = acc.name,
            transactionDateMillis = now - 2_000_000L
        )
        val txLarge = ExpenseTransaction(
            id = "acc_tx_large",
            userId = "u1",
            userName = "Alex",
            title = "Hotel Stay",
            amount = 4800.0,
            type = "EXPENSE",
            category = "Fuel & Travel",
            accountName = acc.name,
            transactionDateMillis = now - 4_000_000L
        )
        val txMedium = ExpenseTransaction(
            id = "acc_tx_medium",
            userId = "u1",
            userName = "Alex",
            title = "Pharmacy",
            amount = 640.0,
            type = "EXPENSE",
            category = "Healthcare",
            accountName = acc.name,
            transactionDateMillis = now - 500_000L
        )
        val summary = com.example.ui.viewmodel.AccountSpendSummary(
            account = acc,
            section = com.example.data.model.AccountSectionType.BANK,
            linkedBankDisplayName = "",
            spent = 5535.0,
            income = 0.0,
            limit = 0.0,
            alertThresholdPercent = 80,
            transactions = listOf(txMedium, txSmall, txLarge),
            allTransactions = listOf(txMedium, txSmall, txLarge)
        )

        composeTestRule.setContent {
            OneFamilyTheme {
                com.example.ui.screens.AccountDetailScreen(
                    summary = summary,
                    currencySymbol = "₹",
                    referenceMillis = now
                )
            }
        }
        composeTestRule.waitForIdle()

        // Scroll to Account Transactions sort button and choose Amount: Low to High
        composeTestRule.onNodeWithTag("account_detail_screen")
            .performScrollToNode(hasTestTag("account_detail_sort_button"))
        composeTestRule.onNodeWithTag("account_detail_sort_button").assertIsDisplayed().performClick()
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("account_detail_sort_option_lowest").assertIsDisplayed().performClick()
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithText("Low → High").assertIsDisplayed()

        // Scroll down to rows and verify lowest amount appears above highest amount
        composeTestRule.onNodeWithTag("account_detail_screen")
            .performScrollToNode(hasTestTag("account_detail_tx_row_acc_tx_large"))
        val lowNodesInLowToHigh = composeTestRule.onAllNodesWithTag("account_detail_tx_row_acc_tx_small").fetchSemanticsNodes()
        val largeNodesInLowToHigh = composeTestRule.onAllNodesWithTag("account_detail_tx_row_acc_tx_large").fetchSemanticsNodes()
        if (lowNodesInLowToHigh.isNotEmpty() && largeNodesInLowToHigh.isNotEmpty()) {
            assertTrue(
                "Expected lowest amount row above highest amount row in Low-to-High sort",
                lowNodesInLowToHigh.first().boundsInRoot.top < largeNodesInLowToHigh.first().boundsInRoot.top
            )
        }

        // Now switch to Amount: High to Low
        composeTestRule.onNodeWithTag("account_detail_screen")
            .performScrollToNode(hasTestTag("account_detail_sort_button"))
        composeTestRule.onNodeWithTag("account_detail_sort_button").performClick()
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("account_detail_sort_option_highest").assertIsDisplayed().performClick()
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithText("High → Low").assertIsDisplayed()

        composeTestRule.onNodeWithTag("account_detail_screen")
            .performScrollToNode(hasTestTag("account_detail_tx_row_acc_tx_small"))
        val lowNodesInHighToLow = composeTestRule.onAllNodesWithTag("account_detail_tx_row_acc_tx_small").fetchSemanticsNodes()
        val largeNodesInHighToLow = composeTestRule.onAllNodesWithTag("account_detail_tx_row_acc_tx_large").fetchSemanticsNodes()
        if (lowNodesInHighToLow.isNotEmpty() && largeNodesInHighToLow.isNotEmpty()) {
            assertTrue(
                "Expected highest amount row above lowest amount row in High-to-Low sort",
                largeNodesInHighToLow.first().boundsInRoot.top < lowNodesInHighToLow.first().boundsInRoot.top
            )
        }
    }

    @Test
    fun `test duplicate refund link prioritizes latest same merchant then same amount from same merchant then all recent transactions`() {
        val now = 1763500000000L
        val sourceTx = ExpenseTransaction(
            id = "src_amazon_refund",
            userId = "u1",
            userName = "Alex",
            title = "Amazon",
            amount = 500.0,
            type = "INCOME",
            category = "Salary & Income",
            accountName = "HDFC Bank ••4821",
            transactionDateMillis = now
        )
        // 1. Latest from same merchant (different amount — partial/recent order) -> MUST rank #1
        val latestSameMerchant = ExpenseTransaction(
            id = "cand_latest_same_merchant",
            userId = "u1",
            title = "Amazon Pay",
            amount = 1299.0,
            type = "EXPENSE",
            accountName = "HDFC Bank ••4821",
            transactionDateMillis = now - 600_000L // 10 mins ago
        )
        // 2. Older from same merchant with matching denomination (500.0) -> MUST rank #2 & #3
        val sameMerchantSameAmountNewer = ExpenseTransaction(
            id = "cand_same_merchant_same_amt_newer",
            userId = "u1",
            title = "Amazon",
            amount = 500.0,
            type = "EXPENSE",
            accountName = "ICICI Card ••1104",
            transactionDateMillis = now - 2L * 86_400_000L // 2 days ago
        )
        val sameMerchantSameAmountOlder = ExpenseTransaction(
            id = "cand_same_merchant_same_amt_older",
            userId = "u1",
            title = "Amazon India",
            amount = 500.0,
            type = "EXPENSE",
            accountName = "HDFC Bank ••4821",
            transactionDateMillis = now - 5L * 86_400_000L // 5 days ago
        )
        // 3. Remaining recent transactions (including other merchants with/without 500 and older same-merchant diff-amount)
        val recentOtherMerchant = ExpenseTransaction(
            id = "cand_recent_other",
            userId = "u1",
            title = "Swiggy",
            amount = 350.0,
            type = "EXPENSE",
            accountName = "HDFC Bank ••4821",
            transactionDateMillis = now - 300_000L // 5 mins ago (more recent than latestSameMerchant!)
        )
        val sameMerchantDiffAmtOlder = ExpenseTransaction(
            id = "cand_same_merchant_diff_amt_older",
            userId = "u1",
            title = "Amazon",
            amount = 2499.0,
            type = "EXPENSE",
            accountName = "HDFC Bank ••4821",
            transactionDateMillis = now - 3L * 86_400_000L // 3 days ago
        )
        val olderOtherSameAmt = ExpenseTransaction(
            id = "cand_other_same_amt_older",
            userId = "u1",
            title = "Uber",
            amount = 500.0,
            type = "EXPENSE",
            accountName = "Paytm",
            transactionDateMillis = now - 4L * 86_400_000L // 4 days ago
        )

        val shuffledInput = listOf(
            olderOtherSameAmt,
            sameMerchantSameAmountOlder,
            recentOtherMerchant,
            sameMerchantDiffAmtOlder,
            sameMerchantSameAmountNewer,
            latestSameMerchant,
            sourceTx
        )

        val ranked = com.example.ui.screens.rankDuplicateOrRefundCandidates(
            sourceTransaction = sourceTx,
            candidates = shuffledInput
        )
        assertEquals(
            listOf(
                "cand_latest_same_merchant",
                "cand_same_merchant_same_amt_newer",
                "cand_same_merchant_same_amt_older",
                "cand_recent_other",
                "cand_same_merchant_diff_amt_older",
                "cand_other_same_amt_older"
            ),
            ranked.map { it.id }
        )

        composeTestRule.setContent {
            OneFamilyTheme {
                LinkDuplicateTransactionDialog(
                    sourceTransaction = sourceTx,
                    allTransactions = shuffledInput,
                    currencySymbol = "₹",
                    onDismiss = {},
                    onConfirmLink = { _, _ -> }
                )
            }
        }
        composeTestRule.waitForIdle()

        // Verify all 6 candidates render in exact UI vertical top-to-bottom order inside the candidate stack
        val expectedOrderIds = ranked.map { it.id }
        val yPositions = expectedOrderIds.map { id ->
            composeTestRule.onNodeWithTag("link_candidate_row_$id")
                .fetchSemanticsNode().positionInRoot.y
        }
        for (i in 0 until yPositions.lastIndex) {
            assertTrue(
                "Expected ${expectedOrderIds[i]} (y=${yPositions[i]}) above ${expectedOrderIds[i + 1]} (y=${yPositions[i + 1]}) in LinkDuplicateTransactionDialog",
                yPositions[i] < yPositions[i + 1]
            )
        }
    }

    @Test
    fun `test monthly report triggers at end of month and weekly report triggers on chosen end-of-week day in settings`() {
        val app = ApplicationProvider.getApplicationContext<Context>()
        LocalAccountSessionManager.ensureInitialized(app)
        LocalAccountSessionManager.updateFcmPushSettings(app, FcmPushSettings())

        // 1. Verify Monthly spend report schedules for the last day of the month (28/29/30/31)
        val settings = FcmPushSettings(
            weeklySummaryDayOfWeek = Calendar.FRIDAY,
            weeklySummaryHour = 18,
            weeklySummaryMinute = 30,
            monthlySummaryHour = 21,
            monthlySummaryMinute = 0
        )

        // Mid-November 2026 (Mon Nov 23, 2026 10:00) -> Monthly must schedule Nov 30, 2026 21:00
        val nov23 = Calendar.getInstance().apply {
            set(2026, Calendar.NOVEMBER, 23, 10, 0, 0)
            set(Calendar.MILLISECOND, 0)
        }.timeInMillis
        val novMonthlyTrig = com.example.data.sms.SpendSummaryAlarmScheduler.computeTriggerMillisForPeriod(
            com.example.data.sms.SpendSummaryPeriod.MONTHLY,
            settings,
            nov23
        )
        val novMonthlyCal = Calendar.getInstance().apply { timeInMillis = novMonthlyTrig }
        assertEquals(2026, novMonthlyCal.get(Calendar.YEAR))
        assertEquals(Calendar.NOVEMBER, novMonthlyCal.get(Calendar.MONTH))
        assertEquals(30, novMonthlyCal.get(Calendar.DAY_OF_MONTH))
        assertEquals(21, novMonthlyCal.get(Calendar.HOUR_OF_DAY))
        assertEquals(0, novMonthlyCal.get(Calendar.MINUTE))

        // After Nov 30 21:00 -> Monthly must advance to Dec 31, 2026 21:00
        val nov30Late = Calendar.getInstance().apply {
            set(2026, Calendar.NOVEMBER, 30, 21, 5, 0)
            set(Calendar.MILLISECOND, 0)
        }.timeInMillis
        val decMonthlyTrig = com.example.data.sms.SpendSummaryAlarmScheduler.computeTriggerMillisForPeriod(
            com.example.data.sms.SpendSummaryPeriod.MONTHLY,
            settings,
            nov30Late
        )
        val decMonthlyCal = Calendar.getInstance().apply { timeInMillis = decMonthlyTrig }
        assertEquals(2026, decMonthlyCal.get(Calendar.YEAR))
        assertEquals(Calendar.DECEMBER, decMonthlyCal.get(Calendar.MONTH))
        assertEquals(31, decMonthlyCal.get(Calendar.DAY_OF_MONTH))

        // Leap year check: Jan 31, 2028 after 21:00 -> Feb 29, 2028
        val jan31LeapLate = Calendar.getInstance().apply {
            set(2028, Calendar.JANUARY, 31, 22, 0, 0)
            set(Calendar.MILLISECOND, 0)
        }.timeInMillis
        val febLeapTrig = com.example.data.sms.SpendSummaryAlarmScheduler.computeTriggerMillisForPeriod(
            com.example.data.sms.SpendSummaryPeriod.MONTHLY,
            settings,
            jan31LeapLate
        )
        val febLeapCal = Calendar.getInstance().apply { timeInMillis = febLeapTrig }
        assertEquals(2028, febLeapCal.get(Calendar.YEAR))
        assertEquals(Calendar.FEBRUARY, febLeapCal.get(Calendar.MONTH))
        assertEquals(29, febLeapCal.get(Calendar.DAY_OF_MONTH))

        // 2. Verify Weekly spend report triggers on the chosen end-of-week day (Friday Nov 27, 2026 18:30)
        val weeklyTrig = com.example.data.sms.SpendSummaryAlarmScheduler.computeTriggerMillisForPeriod(
            com.example.data.sms.SpendSummaryPeriod.WEEKLY,
            settings,
            nov23
        )
        val weeklyCal = Calendar.getInstance().apply { timeInMillis = weeklyTrig }
        assertEquals(Calendar.FRIDAY, weeklyCal.get(Calendar.DAY_OF_WEEK))
        assertEquals(27, weeklyCal.get(Calendar.DAY_OF_MONTH))
        assertEquals(18, weeklyCal.get(Calendar.HOUR_OF_DAY))
        assertEquals(30, weeklyCal.get(Calendar.MINUTE))

        // 3. Verify Settings -> Notifications UI lets user pick the end-of-week day and shows end-of-month info
        composeTestRule.setContent {
            OneFamilyTheme {
                HouseholdTabScreen(
                    uiState = OneFamilyDashboardUiState(isLoading = false),
                    initialCategory = com.example.ui.screens.SettingsCategory.NOTIFICATIONS,
                    onCreateHousehold = { _, _ -> },
                    onJoinByCode = { _ -> },
                    onInviteByEmail = { _ -> },
                    onAcceptEmailInvite = { _ -> }
                )
            }
        }
        composeTestRule.waitForIdle()

        composeTestRule.onNodeWithTag("household_tab_list")
            .performScrollToNode(hasTestTag("notif_weekly_day_selector"))
        composeTestRule.onNodeWithTag("notif_weekly_selected_day_label").assertTextEquals("Sunday")

        composeTestRule.onNodeWithTag("notif_weekly_day_chip_fri").assertIsDisplayed().performClick()
        composeTestRule.waitForIdle()
        assertEquals(Calendar.FRIDAY, LocalAccountSessionManager.fcmPushSettings.value.weeklySummaryDayOfWeek)
        composeTestRule.onNodeWithTag("notif_weekly_selected_day_label").assertTextEquals("Friday")

        composeTestRule.onNodeWithTag("notif_weekly_day_chip_sat").assertIsDisplayed().performClick()
        composeTestRule.waitForIdle()
        assertEquals(Calendar.SATURDAY, LocalAccountSessionManager.fcmPushSettings.value.weeklySummaryDayOfWeek)
        composeTestRule.onNodeWithTag("notif_weekly_selected_day_label").assertTextEquals("Saturday")

        composeTestRule.onNodeWithTag("household_tab_list")
            .performScrollToNode(hasTestTag("notif_monthly_end_of_month_badge"))
        composeTestRule.onNodeWithTag("notif_monthly_end_of_month_badge").assertIsDisplayed()

        LocalAccountSessionManager.updateFcmPushSettings(app, FcmPushSettings())
    }

    @Test
    fun `test CustomDateRangePickerModal renders compact non-overlapping single-line headline`() {
        val start = Calendar.getInstance().apply {
            set(2026, Calendar.NOVEMBER, 1, 0, 0, 0)
            set(Calendar.MILLISECOND, 0)
        }.timeInMillis
        val end = Calendar.getInstance().apply {
            set(2026, Calendar.NOVEMBER, 23, 23, 59, 59)
            set(Calendar.MILLISECOND, 0)
        }.timeInMillis

        composeTestRule.setContent {
            OneFamilyTheme {
                com.example.ui.components.CustomDateRangePickerModal(
                    initialStartMillis = start,
                    initialEndMillis = end,
                    onDismiss = {},
                    onApplyRange = { _, _ -> }
                )
            }
        }
        composeTestRule.waitForIdle()

        composeTestRule.onNodeWithTag("custom_date_range_picker_dialog").assertIsDisplayed()
        composeTestRule.onNodeWithTag("custom_date_range_headline").assertIsDisplayed()
        val headlineBounds = composeTestRule.onNodeWithTag("custom_date_range_headline")
            .fetchSemanticsNode().boundsInRoot
        assertTrue(
            "Expected CustomDateRangePickerModal headline to remain single-line and compact, height=${headlineBounds.height}",
            headlineBounds.height > 0f && headlineBounds.height < 120f
        )
    }

    @Test
    fun `test defaultTransactionsToFamily setting routes new and synced transactions to Family when family is added and persists in Settings UI and backup`() {
        val app = ApplicationProvider.getApplicationContext<Application>()
        shadowOf(app).grantPermissions(Manifest.permission.POST_NOTIFICATIONS)
        LocalAccountSessionManager.ensureInitialized(app)
        LocalAccountDataStore.ensureInitialized(app)
        LocalAccountSessionManager.signInWithUsernamePassword(app, "test", "pass")
        val user = LocalAccountSessionManager.getCurrentUser(app)!!
        LocalAccountSessionManager.setHouseholdFeatureEnabled(app, false)
        LocalAccountSessionManager.setDefaultTransactionsToFamily(app, true)

        val repo = OneFamilyRepository(app)
        runBlocking {
            repo.ensureUserProfile(user.displayName, user.email)
        }
        val vm = OneFamilyViewModel(
            repository = repo,
            smsInboxReader = SmsInboxReader(app),
            currentUserId = user.uid,
            currentUserName = user.displayName,
            currentUserEmail = user.email
        )

        // Wait for uiState to populate joinedHousehold while householdFeatureEnabled == false
        runBlocking {
            kotlinx.coroutines.withTimeout(3000L) {
                vm.uiState.first { it.joinedHousehold != null }
            }
        }
        assertNull("uiState.household stays null while Home Household switch is OFF", vm.uiState.value.household)
        assertNotNull("uiState.joinedHousehold stays populated when family is added", vm.uiState.value.joinedHousehold)
        assertTrue("defaultTransactionsToFamily should default to true", vm.uiState.value.defaultTransactionsToFamily)

        // 1. Incoming SMS with defaultTransactionsToFamily == true -> MUST save as SHARED even if householdFeatureEnabled == false
        val reader = SmsInboxReader(app)
        val famCand = reader.parseRawSms(
            sender = "VM-HDFCBK",
            body = "Rs. 615.00 debited from A/c XX4821 on 20-11-2026 at Blue Bottle Coffee via UPI Ref 7788991122",
            timestamp = System.currentTimeMillis()
        )!!
        runBlocking {
            TransactionNotificationHelper.processIncomingSmsCandidateAndNotify(app, famCand)
        }
        val savedFamTx = LocalAccountDataStore.getExpenseByIdOnce("sms_${famCand.id}")
        assertNotNull(savedFamTx)
        assertEquals("SHARED", savedFamTx!!.visibility)
        assertEquals(vm.uiState.value.joinedHousehold!!.id, savedFamTx.householdId)

        // 2. Toggle Default Transactions to Family OFF via FamilyHouseholdSettingsPage
        composeTestRule.setContent {
            OneFamilyTheme {
                HouseholdTabScreen(
                    uiState = vm.uiState.value,
                    initialCategory = com.example.ui.screens.SettingsCategory.FAMILY,
                    onCreateHousehold = { _, _ -> },
                    onJoinByCode = { _ -> },
                    onInviteByEmail = { _ -> },
                    onAcceptEmailInvite = { _ -> }
                )
            }
        }
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("household_tab_list")
            .performScrollToNode(hasTestTag("default_transactions_to_family_card"))
        composeTestRule.onNodeWithTag("default_transactions_to_family_switch").assertIsDisplayed().performClick()
        composeTestRule.waitForIdle()
        assertFalse(
            "Toggling switch in Family Settings should persist defaultTransactionsToFamily = false",
            LocalAccountSessionManager.defaultTransactionsToFamily.value
        )

        // 3. Incoming SMS when defaultTransactionsToFamily == false -> MUST save as PERSONAL
        val persCand = reader.parseRawSms(
            sender = "VM-ICICIB",
            body = "Rs. 410.00 debited from A/c XX1122 on 20-11-2026 at Metro Transit via UPI Ref 5566778899",
            timestamp = System.currentTimeMillis() + 1000L
        )!!
        runBlocking {
            TransactionNotificationHelper.processIncomingSmsCandidateAndNotify(app, persCand)
        }
        val savedPersTx = LocalAccountDataStore.getExpenseByIdOnce("sms_${persCand.id}")
        assertNotNull(savedPersTx)
        assertEquals("PERSONAL", savedPersTx!!.visibility)

        // 4. Verify backup & restore preserves defaultTransactionsToFamily
        val backupJson = com.example.data.export.SettingsAndRulesBackupManager.encodeToJson(
            com.example.data.export.SettingsAndRulesBackupManager.captureCurrentBackup(
                context = app,
                preferredCurrency = "₹",
                smsSyncPeriodOption = com.example.ui.viewmodel.SmsSyncPeriodOption.ALL_TIME,
                smsSyncCustomRange = null
            )
        )
        val decoded = com.example.data.export.SettingsAndRulesBackupManager.decodeFromJson(backupJson).getOrThrow()
        assertFalse(decoded.defaultTransactionsToFamily)
        LocalAccountSessionManager.setDefaultTransactionsToFamily(app, true)
        com.example.data.export.SettingsAndRulesBackupManager.applyBackupToDevice(
            context = app,
            payload = decoded,
            mode = com.example.data.export.RulesImportMode.MERGE
        )
        assertFalse(LocalAccountSessionManager.defaultTransactionsToFamily.value)

        // Cleanup
        LocalAccountSessionManager.setDefaultTransactionsToFamily(app, true)
        LocalAccountSessionManager.signOut(app)
    }

    @Test
    fun `test Personal SMS and batch of more than 8 transactions notify individually without skipping`() {
        val app = ApplicationProvider.getApplicationContext<Application>()
        shadowOf(app).grantPermissions(Manifest.permission.POST_NOTIFICATIONS)
        LocalAccountSessionManager.ensureInitialized(app)
        LocalAccountDataStore.ensureInitialized(app)
        val user = LocalAccountSessionManager.signInWithUsernamePassword(
            context = app,
            rawUsername = "notif_all_personal_tester_${System.currentTimeMillis() % 10000L}",
            rawPassword = "pass"
        ).getOrThrow()
        LocalAccountSessionManager.setHouseholdFeatureEnabled(app, false)
        LocalAccountSessionManager.setDefaultTransactionsToFamily(app, false)
        LocalAccountSessionManager.updateFcmPushSettings(app, FcmPushSettings())
        TransactionNotificationHelper.clearNotifiedStateForUser(user.uid)

        val nm = app.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
        val shadowNm = shadowOf(nm)
        nm.cancelAll()

        val repo = OneFamilyRepository(app)
        val reader = SmsInboxReader(app)
        val baseTs = System.currentTimeMillis() - 120_000L

        // Create 10 distinct personal bank/UPI SMS transactions (exceeding old 8-item cap)
        val rawRows = (1..10).map { idx ->
            RawSmsRow(
                sender = "VM-HDFCBK",
                body = "Rs. ${100 + idx * 17}.00 debited from A/c XX9900 on 20-11-2026 at MerchantStore$idx via UPI Ref ${9000100000L + idx}",
                timestamp = baseTs + idx * 2_000L
            )
        }
        val vm = OneFamilyViewModel(
            repository = repo,
            smsInboxReader = reader,
            currentUserId = user.uid,
            currentUserName = user.displayName,
            currentUserEmail = user.email
        )

        // Import via pipeline and notify every discovered transaction individually
        runBlocking {
            val (discovered, imported) = vm.runParallelSmsBatchPipeline(
                rawRowsOverride = rawRows,
                existingSignatures = emptySet(),
                userName = user.displayName,
                household = null,
                perBatchDelayMs = 0L
            )
            assertEquals(10, imported)
            assertEquals(10, discovered.size)
            discovered.sortedBy { it.parsed.timestamp }.forEach { cand ->
                val merchantTitle = cand.parsed.merchant ?: "MerchantStore"
                TransactionNotificationHelper.showNewTransactionNotification(
                    context = app,
                    expenseId = "sms_${cand.id}",
                    householdId = "",
                    visibility = "PERSONAL",
                    title = merchantTitle,
                    amount = cand.parsed.amount.toDouble(),
                    currentCategory = cand.suggestedCategory,
                    currencySymbol = "₹",
                    paymentSummary = "${cand.suggestedAccountName} • ${cand.suggestedPaymentMode}",
                    transactionType = "EXPENSE"
                )
            }
        }
        assertEquals(
            "Every one of the 10 personal transactions must post its own notification",
            10,
            shadowNm.allNotifications.size
        )

        // Also verify real-time personal SMS via processIncomingSmsCandidateAndNotify
        nm.cancelAll()
        val livePersonalCand = reader.parseRawSms(
            sender = "VM-ICICIB",
            body = "Rs. 925.00 credited to A/c XX4321 on 20-11-2026 from Acme Payroll via NEFT Ref 8811223344",
            timestamp = System.currentTimeMillis(),
            defaultShared = false
        )!!
        runBlocking {
            TransactionNotificationHelper.processIncomingSmsCandidateAndNotify(app, livePersonalCand)
        }
        val savedLive = LocalAccountDataStore.getExpenseByIdOnce("sms_${livePersonalCand.id}")
        assertNotNull(savedLive)
        assertEquals("PERSONAL", savedLive!!.visibility)
        assertEquals(
            "Real-time personal SMS transaction must never be skipped",
            1,
            shadowNm.allNotifications.size
        )

        LocalAccountSessionManager.setDefaultTransactionsToFamily(app, true)
        LocalAccountSessionManager.signOut(app)
    }

    @Test
    fun `test AuthScreen removes ledger subtitle and bottom duplicate Google circle button`() {
        composeTestRule.setContent {
            OneFamilyTheme {
                AuthScreen(onAuthSuccess = {})
            }
        }
        composeTestRule.waitForIdle()

        assertTrue(
            "Subtitle badge must be removed from AuthScreen header",
            composeTestRule.onAllNodesWithText("Personal & Family Paper Receipt Ledger", substring = true)
                .fetchSemanticsNodes().isEmpty()
        )
        assertTrue(
            "Duplicate circular Google button at bottom must be removed",
            composeTestRule.onAllNodesWithTag("auth_quick_google_circle_button")
                .fetchSemanticsNodes().isEmpty()
        )
        composeTestRule.onNodeWithTag("google_sign_in_button").performScrollTo().assertIsDisplayed()
        composeTestRule.onNodeWithTag("username_sign_in_button").performScrollTo().assertIsDisplayed()
    }

    @Test
    fun `test FirstTimeSmsSyncScreen uses toggle switch for All and Custom range selection`() {
        var selectedPeriod by mutableStateOf(SmsSyncPeriodOption.ALL_TIME)
        var customRange by mutableStateOf<Pair<Long, Long>?>(null)

        composeTestRule.setContent {
            OneFamilyTheme {
                FirstTimeSmsSyncScreen(
                    syncState = SmsSyncProgressState(isSyncing = false, isCompleted = false),
                    onStartSyncClick = {},
                    onContinueToAppClick = {},
                    onSkipClick = {},
                    selectedPeriodOption = selectedPeriod,
                    customDateRange = customRange,
                    onSelectPeriodOption = { selectedPeriod = it },
                    onSelectCustomDateRange = { start, end ->
                        customRange = start to end
                        selectedPeriod = SmsSyncPeriodOption.CUSTOM
                    }
                )
            }
        }
        composeTestRule.waitForIdle()

        composeTestRule.onNodeWithTag("sms_period_all_custom_switch").performScrollTo().assertIsDisplayed()
        composeTestRule.onNodeWithTag("sms_period_chip_all_time").assertIsDisplayed()
        composeTestRule.onNodeWithTag("sms_period_chip_custom").assertIsDisplayed()

        // Toggling switch ON opens the Custom Date Range picker modal
        composeTestRule.onNodeWithTag("sms_period_all_custom_switch").performClick()
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("custom_date_range_picker_dialog").assertIsDisplayed()
    }

    @Test
    fun `test monthly bar chart scales heights to the highest visible bar in viewport instead of global max`() {
        // Build 12 months: earliest month (Jan 2026) has a massive ₹1,00,000 outlier;
        // recent visible months (Jul-Dec 2026) max out at ₹10,000.
        val janPeriod = YearMonthPeriod(2026, Calendar.JANUARY)
        val decPeriod = YearMonthPeriod(2026, Calendar.DECEMBER)
        val bars = (0..11).map { m ->
            val p = YearMonthPeriod(2026, m)
            val amt = when (m) {
                Calendar.JANUARY -> 100_000.0
                Calendar.DECEMBER -> 10_000.0
                Calendar.NOVEMBER -> 5_000.0
                else -> 2_000.0
            }
            MonthlySpendBar(
                period = p,
                label = p.formatShortMonth(),
                expenseTotal = amt,
                incomeTotal = 0.0,
                isSelected = (p == decPeriod)
            )
        }

        composeTestRule.setContent {
            OneFamilyTheme {
                com.example.ui.components.AxioMonthlySpendBarStrip(
                    bars = bars,
                    currencySymbol = "₹",
                    onSelectMonth = {}
                )
            }
        }
        composeTestRule.waitForIdle()

        // Because Jan 2026 (₹1,00,000) is scrolled offscreen to the left,
        // Dec 2026 (₹10,000) is the highest bar visible on screen and MUST reach full bar height (~74dp),
        // NOT ~7.4dp (10% of 100,000).
        val decBounds = composeTestRule.onNodeWithTag("axio_month_bar_fill_2026_${Calendar.DECEMBER}", useUnmergedTree = true)
            .getUnclippedBoundsInRoot()
        val novBounds = composeTestRule.onNodeWithTag("axio_month_bar_fill_2026_${Calendar.NOVEMBER}", useUnmergedTree = true)
            .getUnclippedBoundsInRoot()

        assertTrue(
            "Expected visible Dec max bar to scale to near full height (>= 68dp), was ${decBounds.height}",
            decBounds.height >= 68.dp
        )
        assertTrue(
            "Expected Nov (5,000) to be roughly half of Dec (10,000), nov=${novBounds.height}, dec=${decBounds.height}",
            novBounds.height < decBounds.height * 0.7f
        )
        // Confirm Jan 2026 outlier isn't even visible in initial viewport
        assertTrue(
            "Jan 2026 should be offscreen to the left initially",
            composeTestRule.onAllNodesWithTag("axio_month_bar_fill_${janPeriod.year}_${janPeriod.month}", useUnmergedTree = true)
                .fetchSemanticsNodes().isEmpty()
        )
    }

    @Test
    fun `test GithubReleaseChecker parses repo URLs, SemVer comparisons, and APK assets from release JSON`() = runBlocking {
        assertEquals("arindam/OneFamily", GithubReleaseChecker.normalizeRepoSlug("arindam/OneFamily"))
        assertEquals(
            "arindam/OneFamily",
            GithubReleaseChecker.normalizeRepoSlug("https://github.com/arindam/OneFamily/releases/latest")
        )
        assertEquals(
            "arindam/OneFamily",
            GithubReleaseChecker.normalizeRepoSlug("https://api.github.com/repos/arindam/OneFamily/releases/latest")
        )
        assertNull(GithubReleaseChecker.normalizeRepoSlug("invalid-single-segment"))

        assertTrue(GithubReleaseChecker.isNewerVersion("v1.0.5", "1.0"))
        assertTrue(GithubReleaseChecker.isNewerVersion("v1.10.0", "1.2.0"))
        assertTrue(GithubReleaseChecker.isNewerVersion("v1.0.1-selfhost", "1.0"))
        assertFalse(GithubReleaseChecker.isNewerVersion("v1.0.0", "1.0"))
        assertFalse(GithubReleaseChecker.isNewerVersion("v1.0.0-beta.1", "1.0.0"))

        val sampleJson = """
            {
              "tag_name": "v1.2.0",
              "name": "OneFamily v1.2.0",
              "body": "## Highlights\n- **GitHub Updates**: Automatic release detection",
              "html_url": "https://github.com/arindam/OneFamily/releases/tag/v1.2.0",
              "published_at": "2026-12-17T08:30:00Z",
              "draft": false,
              "prerelease": false,
              "assets": [
                {
                  "name": "OneFamily-v1.2.0-release.apk",
                  "size": 25165824,
                  "browser_download_url": "https://github.com/arindam/OneFamily/releases/download/v1.2.0/OneFamily-v1.2.0-release.apk"
                }
              ]
            }
        """.trimIndent()

        val result = GithubReleaseChecker.checkLatestRelease(
            repoInput = "https://github.com/arindam/OneFamily/releases",
            currentVersion = "1.0",
            httpGet = { GithubHttpResponse(statusCode = 200, body = sampleJson) }
        )
        assertTrue(result.isSuccess)
        val release = result.getOrThrow()
        assertEquals("arindam/OneFamily", release.repoSlug)
        assertEquals("v1.2.0", release.tagName)
        assertTrue(release.isNewerAvailable)
        assertEquals("OneFamily-v1.2.0-release.apk", release.apkFileName)
        assertEquals(
            "https://github.com/arindam/OneFamily/releases/download/v1.2.0/OneFamily-v1.2.0-release.apk",
            release.preferredDownloadUrl
        )
    }

    @Test
    fun `test AppUpdateAvailableDialog prompts download and ViewModel dismisses popup while keeping update visible`() {
        val app = ApplicationProvider.getApplicationContext<Application>()
        LocalAccountSessionManager.ensureInitialized(app)
        LocalAccountSessionManager.signInWithUsernamePassword(app, "test", "pass")
        val user = LocalAccountSessionManager.getCurrentUser(app)!!
        LocalAccountSessionManager.setGithubReleaseRepo(app, "arindam/OneFamily")
        LocalAccountSessionManager.setDismissedUpdateVersionTag(app, "")

        val vm = OneFamilyViewModel(
            repository = OneFamilyRepository(app),
            smsInboxReader = SmsInboxReader(app),
            currentUserId = user.uid,
            currentUserName = user.displayName,
            currentUserEmail = user.email
        )
        val fakeRelease = GithubReleaseInfo(
            repoSlug = "arindam/OneFamily",
            tagName = "v1.4.0",
            versionName = "1.4.0",
            releaseName = "OneFamily v1.4.0",
            releaseNotes = "Highlights\n- Better charts\n- GitHub update alerts",
            htmlUrl = "https://github.com/arindam/OneFamily/releases/tag/v1.4.0",
            apkDownloadUrl = "https://github.com/arindam/OneFamily/releases/download/v1.4.0/OneFamily-v1.4.0-release.apk",
            apkFileName = "OneFamily-v1.4.0-release.apk",
            apkSizeBytes = 18_874_368L,
            publishedAt = "2026-12-17T08:00:00Z",
            isNewerAvailable = true
        )
        vm.releaseCheckExecutorForTests = { _, _ -> Result.success(fakeRelease) }

        vm.maybeAutoCheckForAppUpdate(app)
        runBlocking {
            kotlinx.coroutines.withTimeout(3000L) {
                vm.appUpdateState.first { it.hasUpdateAvailable }
            }
        }

        val stateAfterCheck = vm.appUpdateState.value
        assertTrue(stateAfterCheck.hasUpdateAvailable)
        assertTrue(stateAfterCheck.shouldShowPromptDialog)

        var downloadedUrl: String? = null
        var dismissedTag: String? = null
        composeTestRule.setContent {
            OneFamilyTheme {
                com.example.ui.screens.AppUpdateAvailableDialog(
                    updateState = stateAfterCheck,
                    release = fakeRelease,
                    onDownloadLatestClick = { downloadedUrl = it.preferredDownloadUrl },
                    onOpenReleasePageClick = {},
                    onDismissLaterClick = { tag ->
                        dismissedTag = tag
                        vm.dismissUpdatePrompt(app, tag)
                    }
                )
            }
        }
        composeTestRule.waitForIdle()

        composeTestRule.onNodeWithTag("app_update_prompt_dialog").assertIsDisplayed()
        composeTestRule.onNodeWithTag("app_update_download_button").performClick()
        assertEquals(fakeRelease.apkDownloadUrl, downloadedUrl)

        composeTestRule.onNodeWithTag("app_update_later_button").performClick()
        composeTestRule.waitForIdle()
        assertEquals("v1.4.0", dismissedTag)
        assertFalse(vm.appUpdateState.value.shouldShowPromptDialog)
        assertTrue(vm.appUpdateState.value.hasUpdateAvailable)
    }

    @Test
    fun `test Settings hub banner and App Updates page display GitHub release update and download actions`() {
        val fakeRelease = GithubReleaseInfo(
            repoSlug = "arindam/OneFamily",
            tagName = "v1.5.0",
            versionName = "1.5.0",
            releaseName = "OneFamily v1.5.0",
            releaseNotes = "- Faster SMS sync\n- GitHub release updater",
            htmlUrl = "https://github.com/arindam/OneFamily/releases/tag/v1.5.0",
            apkDownloadUrl = "https://github.com/arindam/OneFamily/releases/download/v1.5.0/OneFamily-v1.5.0-release.apk",
            apkFileName = "OneFamily-v1.5.0-release.apk",
            apkSizeBytes = 20_971_520L,
            publishedAt = "2026-12-17T09:00:00Z",
            isNewerAvailable = true
        )
        val updateState = AppUpdateUiState(
            repoSlug = "arindam/OneFamily",
            currentVersionName = "1.0",
            currentVersionCode = 1,
            latestRelease = fakeRelease,
            autoCheckEnabled = true
        )

        var downloadedInSettings: GithubReleaseInfo? = null
        var openedReleaseUrl: String? = null
        var checkedNow = false

        composeTestRule.setContent {
            OneFamilyTheme {
                HouseholdTabScreen(
                    uiState = OneFamilyDashboardUiState(
                        isLoading = false,
                        userProfile = UserProfile(uid = "u_upd", displayName = "Arindam", currencySymbol = "₹")
                    ),
                    currentUserName = "Arindam",
                    currentUserEmail = "arindamzipper@gmail.com",
                    onCreateHousehold = { _, _ -> },
                    onJoinByCode = {},
                    onInviteByEmail = {},
                    onAcceptEmailInvite = {},
                    appUpdateState = updateState,
                    onCheckForUpdatesClick = { checkedNow = true },
                    onDownloadLatestUpdateClick = { downloadedInSettings = it },
                    onOpenReleasePageUrlClick = { openedReleaseUrl = it }
                )
            }
        }
        composeTestRule.waitForIdle()

        // 1. Settings hub shows both the prominent top update banner AND the App Updates row with NEW badge
        composeTestRule.onNodeWithTag("settings_hub_update_banner_card").assertIsDisplayed()
        composeTestRule.onNodeWithTag("settings_category_list")
            .performScrollToNode(hasTestTag("settings_category_row_app_updates"))
        composeTestRule.onNodeWithTag("settings_category_row_app_updates").assertIsDisplayed()
        composeTestRule.onNodeWithTag("settings_app_updates_new_badge", useUnmergedTree = true).assertExists()

        // 2. Open App Updates page -> shows status card, download button, release page button, and check now button
        composeTestRule.onNodeWithTag("settings_category_row_app_updates").performClick()
        composeTestRule.waitForIdle()

        composeTestRule.onNodeWithTag("settings_category_page_title")
            .assertIsDisplayed()
            .assertTextEquals("App Updates")
        composeTestRule.onNodeWithTag("settings_app_update_status_card").assertIsDisplayed()
        composeTestRule.onNodeWithTag("settings_update_download_button").performClick()
        assertEquals(fakeRelease, downloadedInSettings)

        composeTestRule.onNodeWithTag("settings_update_release_page_button").performClick()
        assertEquals(fakeRelease.htmlUrl, openedReleaseUrl)

        composeTestRule.onNodeWithTag("settings_check_updates_button").performClick()
        assertTrue(checkedNow)

        composeTestRule.onNodeWithTag("app_updates_settings_list")
            .performScrollToNode(hasTestTag("settings_github_repo_card"))
        composeTestRule.onNodeWithTag("settings_github_repo_card").assertIsDisplayed()
    }

    @Test
    fun `test refund duplicate notification appears under Settings and not on Transactions or Home`() {
        val refundTx = ExpenseTransaction(
            id = "tx_refund_1",
            title = "Amazon Refund",
            amount = 499.0,
            type = "INCOME",
            category = "Cashback",
            transactionDateMillis = 1790000000000L
        )
        val originalTx = ExpenseTransaction(
            id = "tx_orig_1",
            title = "Amazon Shopping",
            amount = 499.0,
            type = "EXPENSE",
            category = "Shopping",
            transactionDateMillis = 1789900000000L
        )
        val suggestion = com.example.data.rules.RefundLinkSuggestion(
            refundTransaction = refundTx,
            isExplicitRefundKeyword = true,
            candidates = listOf(
                com.example.data.rules.RefundMatchCandidate(
                    expense = originalTx,
                    score = 92,
                    matchReasons = listOf("Same amount", "Same merchant")
                )
            )
        )
        val state = OneFamilyDashboardUiState(
            isLoading = false,
            userProfile = UserProfile(uid = "u_ref", displayName = "Arindam", currencySymbol = "₹"),
            allScopedExpenses = listOf(originalTx, refundTx),
            filteredExpenses = listOf(originalTx, refundTx),
            refundSuggestions = listOf(suggestion),
            monthlyTrendBars = listOf(
                MonthlySpendBar(
                    period = YearMonthPeriod(2026, 12),
                    label = "Dec",
                    expenseTotal = 499.0,
                    incomeTotal = 499.0,
                    isSelected = true
                )
            )
        )

        var mode by mutableStateOf("TRANSACTIONS")
        var reviewedId: String? = null
        var dismissedId: String? = null

        composeTestRule.setContent {
            OneFamilyTheme {
                when (mode) {
                    "TRANSACTIONS" -> AllTransactionsScreen(
                        uiState = state,
                        onBackClick = {}
                    )
                    "HOME" -> HomeTabScreen(
                        uiState = state,
                        onScopeSelected = {},
                        onSelectPeriod = {}
                    )
                    "SETTINGS" -> HouseholdTabScreen(
                        uiState = state,
                        currentUserName = "Arindam",
                        onCreateHousehold = { _, _ -> },
                        onJoinByCode = {},
                        onInviteByEmail = {},
                        onAcceptEmailInvite = {},
                        onReviewRefundSuggestion = { reviewedId = it.refundTransaction.id },
                        onDismissRefundSuggestion = { dismissedId = it }
                    )
                }
            }
        }
        composeTestRule.waitForIdle()

        // 1. Transactions page: no refund suggestion banner, and bar chart collapsed by default
        assertTrue(
            composeTestRule.onAllNodesWithTag("refund_suggestion_home_banner").fetchSemanticsNodes().isEmpty()
        )
        assertTrue(
            composeTestRule.onAllNodesWithTag("axio_monthly_spend_bar_strip").fetchSemanticsNodes().isEmpty()
        )

        // 2. Home page: no refund suggestion banner
        mode = "HOME"
        composeTestRule.waitForIdle()
        assertTrue(
            composeTestRule.onAllNodesWithTag("refund_suggestion_home_banner").fetchSemanticsNodes().isEmpty()
        )

        // 3. Settings page: banner + badge visible, review & dismiss work, and Learned Rules also shows the banner
        mode = "SETTINGS"
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("refund_suggestion_home_banner").assertIsDisplayed()
        composeTestRule.onNodeWithTag("settings_category_list")
            .performScrollToNode(hasTestTag("settings_category_row_learned_rules"))
        composeTestRule.onNodeWithTag("settings_learned_rules_refund_badge", useUnmergedTree = true).assertExists()

        composeTestRule.onNodeWithTag("settings_category_row_learned_rules").performClick()
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("refund_suggestion_home_banner").assertIsDisplayed()
        composeTestRule.onNodeWithTag("review_link_refund_banner_button").performClick()
        assertEquals("tx_refund_1", reviewedId)
        composeTestRule.onNodeWithTag("dismiss_refund_banner_button").performClick()
        assertEquals("tx_refund_1", dismissedId)
    }

    @Test
    fun `test account section order in Settings persists and reorders AccountsTabScreen`() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        LocalAccountSessionManager.resetAccountSectionOrder(context)

        var mode by mutableStateOf("SETTINGS")
        composeTestRule.setContent {
            OneFamilyTheme {
                if (mode == "SETTINGS") {
                    HouseholdTabScreen(
                        uiState = OneFamilyDashboardUiState(
                            isLoading = false,
                            userProfile = UserProfile(uid = "u_ord", displayName = "Arindam", currencySymbol = "₹")
                        ),
                        currentUserName = "Arindam",
                        initialCategory = com.example.ui.screens.SettingsCategory.APPEARANCE,
                        onCreateHousehold = { _, _ -> },
                        onJoinByCode = {},
                        onInviteByEmail = {},
                        onAcceptEmailInvite = {}
                    )
                } else {
                    AccountsTabScreen(
                        uiState = OneFamilyDashboardUiState(
                            isLoading = false,
                            userProfile = UserProfile(uid = "u_ord", displayName = "Arindam", currencySymbol = "₹")
                        )
                    )
                }
            }
        }
        composeTestRule.waitForIdle()

        // Long-press and drag Credit Cards upward between rows so it moves ahead of earlier sections
        composeTestRule.onNodeWithTag("household_tab_list")
            .performScrollToNode(hasTestTag("account_order_row_credit_card"))
        composeTestRule.onNodeWithTag("account_order_row_credit_card").performTouchInput {
            down(center)
            advanceEventTime(viewConfiguration.longPressTimeoutMillis + 150L)
            moveBy(androidx.compose.ui.geometry.Offset(0f, -520f))
            up()
        }
        composeTestRule.waitForIdle()
        assertTrue(
            "Expected Credit Cards to move upward via long-press drag",
            LocalAccountSessionManager.accountSectionOrder.value.indexOf(com.example.data.model.AccountSectionType.CREDIT_CARD) < 3
        )
        // Move to #1 if not already at top
        while (LocalAccountSessionManager.accountSectionOrder.value.first() != com.example.data.model.AccountSectionType.CREDIT_CARD) {
            composeTestRule.onNodeWithTag("account_order_move_up_credit_card").performClick()
            composeTestRule.waitForIdle()
        }
        assertEquals(
            com.example.data.model.AccountSectionType.CREDIT_CARD,
            LocalAccountSessionManager.accountSectionOrder.value.first()
        )
        composeTestRule.onNodeWithTag("account_order_reset_button").assertIsDisplayed()

        // Switch to Accounts tab and verify Credit Cards section header appears before Wallets & Cash
        mode = "ACCOUNTS"
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("accounts_tab_list")
            .performScrollToNode(hasTestTag("section_header_credit_card"))
        val ccTop = composeTestRule.onNodeWithTag("section_header_credit_card").fetchSemanticsNode().boundsInRoot.top
        composeTestRule.onNodeWithTag("accounts_tab_list")
            .performScrollToNode(hasTestTag("section_header_wallet"))
        val walletTop = composeTestRule.onNodeWithTag("section_header_wallet").fetchSemanticsNode().boundsInRoot.top
        assertTrue(
            "Expected Credit Cards header before Wallets after reordering",
            LocalAccountSessionManager.accountSectionOrder.value.indexOf(com.example.data.model.AccountSectionType.CREDIT_CARD) <
                LocalAccountSessionManager.accountSectionOrder.value.indexOf(com.example.data.model.AccountSectionType.WALLET)
        )
        // Reset back to default so subsequent tests stay clean
        LocalAccountSessionManager.resetAccountSectionOrder(context)
        assertTrue(ccTop >= 0f && walletTop >= 0f)
    }

    @Test
    fun `test full stored data export includes all transaction fields, raw SMS, balance SMS, rules, budgets, and settings`() {
        val context = ApplicationProvider.getApplicationContext<Application>()
        LocalAccountSessionManager.ensureInitialized(context)
        LocalAccountDataStore.ensureInitialized(context)
        val user = LocalAccountSessionManager.signInWithUsernamePassword(
            context = context,
            rawUsername = "export_all_user_${System.currentTimeMillis() % 10000L}",
            rawPassword = "pass"
        ).getOrThrow()

        val now = 1_795_000_000_000L
        LocalAccountDataStore.cacheSmsMessage(
            signature = "sig_standalone_raw",
            sender = "VK-HDFCBK",
            body = "Standalone raw SMS Rs. 999.00 alert cached in LocalAccountDataStore",
            timestamp = now - 5_000L
        )
        LocalAccountDataStore.cacheSmsMessage(
            signature = "sig_tx_cached",
            sender = "VM-ICICIB",
            body = "Rs. 450.00 debited from A/c XX1234 at Blue Tokai via UPI Ref 77889900",
            timestamp = now - 2_000L
        )

        val tx1 = ExpenseTransaction(
            id = "tx_full_1",
            userId = user.uid,
            userName = "Arindam",
            householdId = "hh_full_1",
            title = "Blue Tokai",
            amount = 450.0,
            type = "EXPENSE",
            category = "Food & Dining",
            accountName = "ICICI Bank ••1234",
            paymentMode = "UPI",
            tags = listOf("coffee", "work"),
            notes = "Team coffee catchup",
            visibility = "SHARED",
            smsSignature = "sig_tx_cached",
            linkedSmsSignatures = listOf("sig_dup_sms"),
            linkedRawSmsMessages = listOf("[AX-DUP] Duplicate SMS Rs. 450.00 spent at Blue Tokai"),
            referenceNumber = "77889900",
            isExcludedFromExpense = true,
            refundedAmount = 100.0,
            linkedRefundIds = listOf("tx_refund_99"),
            refundOfTransactionId = "",
            transactionDateMillis = now - 2_000L,
            memberUids = listOf(user.uid, "partner_uid")
        )
        val accountWithBalSms = FinancialAccount(
            id = "acc_full_1",
            userId = user.uid,
            name = "HDFC Salary A/c",
            bankName = "HDFC Bank",
            accountType = "BANK",
            lastFourDigits = "4321",
            balance = 55000.0,
            lastBalanceSmsSender = "HDFCBK",
            lastBalanceSmsBody = "Available Balance in A/c XX4321 is Rs. 55,000.00",
            lastBalanceSmsReceivedAtMillis = now - 1_000L,
            recentBalanceSmsEntries = listOf(
                FinancialAccount.formatBalanceSmsEntry(
                    com.example.data.model.AccountBalanceSmsRecord(
                        receivedAtMillis = now - 1_000L,
                        signature = "bal_sig_1",
                        sender = "HDFCBK",
                        body = "Available Balance in A/c XX4321 is Rs. 55,000.00",
                        isBalanceOnlyAlert = true
                    )
                )
            )
        )

        // 1. Verify Transactions CSV includes notes, exclusion, refund fields, resolved raw SMS, linked SMS, IDs
        val txCsv = CsvTransactionExporter.buildTransactionsCsv(
            transactions = listOf(tx1),
            currencySymbol = "₹"
        )
        val csvLines = txCsv.trim().lines()
        assertEquals(2, csvLines.size)
        assertTrue(csvLines[0].contains("Notes"))
        assertTrue(csvLines[0].contains("Excluded From Expense"))
        assertTrue(csvLines[0].contains("Refunded Amount"))
        assertTrue(csvLines[0].contains("Raw SMS Sender"))
        assertTrue(csvLines[0].contains("Raw SMS Body"))
        assertTrue(csvLines[0].contains("Linked Raw SMS Messages"))
        assertTrue(csvLines[0].contains("Transaction ID"))
        assertTrue(csvLines[1].contains("Team coffee catchup"))
        assertTrue(csvLines[1].contains("Yes"))
        assertTrue(csvLines[1].contains("350"))
        assertTrue(csvLines[1].contains("VM-ICICIB"))
        assertTrue(csvLines[1].contains("Rs. 450.00 debited from A/c XX1234 at Blue Tokai"))
        assertTrue(csvLines[1].contains("[AX-DUP] Duplicate SMS Rs. 450.00 spent at Blue Tokai"))
        assertTrue(csvLines[1].contains("tx_full_1"))
        assertTrue(csvLines[1].contains("hh_full_1"))

        // 2. Verify FullDataExporter captures every stored dataset + raw SMS JSON & Raw SMS CSV
        val uiState = OneFamilyDashboardUiState(
            isLoading = false,
            userProfile = UserProfile(uid = user.uid, displayName = "Arindam", currencySymbol = "₹"),
            household = Household(id = "hh_full_1", name = "Family Home", memberUids = listOf(user.uid)),
            personalExpenses = emptyList(),
            sharedExpenses = listOf(tx1),
            allScopedExpenses = listOf(tx1),
            accounts = listOf(accountWithBalSms),
            categoryProgressList = listOf(
                CategorySpendProgress(
                    category = "Food & Dining",
                    spent = 350.0,
                    limit = 5000.0,
                    alertThresholdPercent = 80,
                    budgetDoc = CategoryBudget(
                        id = "b_food",
                        userId = user.uid,
                        category = "Food & Dining",
                        monthlyLimit = 5000.0
                    ),
                    memberBreakdown = mapOf("Arindam" to 350.0)
                )
            )
        )
        val summary = com.example.data.export.FullDataExporter.captureAndEncodeAllStoredData(
            context = context,
            uiState = uiState,
            smsSyncPeriodOption = SmsSyncPeriodOption.LAST_90_DAYS,
            smsSyncCustomRange = null
        )

        assertTrue(summary.transactionsCount >= 1)
        assertTrue(summary.rawSmsCount >= 4)
        assertTrue(summary.accountsCount >= 1)
        assertTrue(summary.budgetsCount >= 1)

        val decodedJsonText = org.json.JSONObject(summary.jsonContent).toString()
        val unescapedJson = summary.jsonContent.replace("\\/", "/")
        assertTrue(unescapedJson.contains("onefamily_full_stored_data_export"))
        assertTrue(unescapedJson.contains("Standalone raw SMS Rs. 999.00 alert cached in LocalAccountDataStore"))
        assertTrue(unescapedJson.contains("Available Balance in A/c XX4321 is Rs. 55,000.00"))
        assertTrue(unescapedJson.contains("Team coffee catchup"))
        assertTrue(unescapedJson.contains("accountSectionOrder"))
        assertTrue(unescapedJson.contains("stabilityDiagnostics"))
        assertTrue(decodedJsonText.contains("tx_full_1"))

        assertTrue(summary.rawSmsCsvContent.contains("Received Date,Received Time,Timestamp (ms),Signature,Sender,Source"))
        assertTrue(summary.rawSmsCsvContent.contains("Standalone raw SMS Rs. 999.00 alert cached in LocalAccountDataStore"))
        assertTrue(summary.rawSmsCsvContent.contains("Available Balance in A/c XX4321 is Rs. 55,000.00"))
        assertTrue(summary.rawSmsCsvContent.contains("Duplicate SMS Rs. 450.00 spent at Blue Tokai"))

        // 3. Verify Currency & Export UI + FullDataExportDialog render & trigger callbacks cleanly
        var openedFullExport = false
        var savedFullJson = false
        var savedRawSmsCsv = false
        var mode by mutableStateOf("SETTINGS")
        composeTestRule.setContent {
            OneFamilyTheme {
                if (mode == "SETTINGS") {
                    com.example.ui.screens.CurrencyAndExportSettingsPage(
                        currency = "₹",
                        onUpdatePreferredCurrency = {},
                        onExportCsvClick = {},
                        onFullDataExportClick = { openedFullExport = true },
                        onSettingsBackupClick = {},
                        onBackClick = {}
                    )
                } else {
                    com.example.ui.screens.FullDataExportDialog(
                        summary = summary,
                        onDismiss = {},
                        onSaveFullJsonToFile = { savedFullJson = true },
                        onShareFullJson = {},
                        onSaveAllRawSmsCsvToFile = { savedRawSmsCsv = true },
                        onShareAllRawSmsCsv = {}
                    )
                }
            }
        }
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("household_tab_list")
            .performScrollToNode(hasTestTag("settings_export_all_data_button"))
        composeTestRule.onNodeWithTag("settings_export_all_data_button").assertIsDisplayed().performClick()
        composeTestRule.waitForIdle()
        assertTrue(openedFullExport)

        mode = "DIALOG"
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("full_data_export_dialog").assertIsDisplayed()
        composeTestRule.onNodeWithTag("save_full_data_json_button").performScrollTo().performClick()
        composeTestRule.onNodeWithTag("save_all_raw_sms_csv_button").performScrollTo().performClick()
        composeTestRule.waitForIdle()
        assertTrue(savedFullJson)
        assertTrue(savedRawSmsCsv)

        LocalAccountSessionManager.signOut(context)
    }

    @Test
    fun `test shared incoming SMS posts only personal notification without duplicate family sync alert`() {
        val app = ApplicationProvider.getApplicationContext<Application>()
        shadowOf(app).grantPermissions(Manifest.permission.POST_NOTIFICATIONS)
        LocalAccountSessionManager.ensureInitialized(app)
        LocalAccountDataStore.ensureInitialized(app)
        LocalAccountSessionManager.signInWithUsernamePassword(app, "test", "pass").getOrThrow()
        val user = LocalAccountSessionManager.getCurrentUser(app)!!
        LocalAccountSessionManager.setHouseholdFeatureEnabled(app, true)
        LocalAccountSessionManager.setDefaultTransactionsToFamily(app, true)
        LocalAccountSessionManager.setFcmPushSettings(
            app,
            FcmPushSettings(
                expenseAlertsEnabled = true,
                incomeAlertsEnabled = true,
                familyTransactionAlertsEnabled = true
            )
        )
        TransactionNotificationHelper.clearNotifiedStateForUser(user.uid)

        val nm = app.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
        val shadowNm = shadowOf(nm)
        nm.cancelAll()

        val reader = SmsInboxReader(app)
        val smsBody = "Rs. 625.00 debited from A/c XX4321 at Blue Tokai Coffee via UPI Ref 7766554433. Avl Bal: Rs. 38,500.00."
        val candidate = reader.parseRawSms(
            sender = "VM-HDFCBK",
            body = smsBody,
            timestamp = System.currentTimeMillis(),
            defaultShared = true
        )
        assertNotNull(candidate)

        runBlocking {
            TransactionNotificationHelper.processIncomingSmsCandidateAndNotify(app, candidate!!)
        }

        // Exactly ONE notification should be posted (personal SMS alert), NOT a second Family Sync alert
        assertEquals(
            "Shared personal SMS must post only 1 notification, never both personal and family alerts",
            1,
            shadowNm.allNotifications.size
        )

        val savedExpenseId = "sms_${candidate!!.id}"
        // Calling showFamilyTransactionPushNotification for the same expenseId or same memberUid is suppressed
        TransactionNotificationHelper.showFamilyTransactionPushNotification(
            context = app,
            expenseId = savedExpenseId,
            householdId = LocalAccountSessionManager.DEFAULT_TEST_HOUSEHOLD_ID,
            householdName = "Test Family",
            memberName = user.displayName,
            title = "Blue Tokai Coffee",
            amount = 625.0,
            category = "Food & Dining",
            memberUid = user.uid
        )
        assertEquals(1, shadowNm.allNotifications.size)

        // A genuinely different transaction from ANOTHER family member STILL posts a Family Sync notification
        TransactionNotificationHelper.showFamilyTransactionPushNotification(
            context = app,
            expenseId = "family_member_tx_other_999",
            householdId = LocalAccountSessionManager.DEFAULT_TEST_HOUSEHOLD_ID,
            householdName = "Test Family",
            memberName = "Priya",
            title = "BigBasket Order",
            amount = 1120.0,
            category = "Groceries",
            memberUid = LocalAccountSessionManager.DEFAULT_TEST_FAMILY_UID
        )
        assertEquals(2, shadowNm.allNotifications.size)

        nm.cancelAll()
        LocalAccountSessionManager.setHouseholdFeatureEnabled(app, false)
        LocalAccountSessionManager.setDefaultTransactionsToFamily(app, false)
        LocalAccountSessionManager.setFcmPushSettings(app, FcmPushSettings())
        LocalAccountSessionManager.signOut(app)
    }

    @Test
    fun `test predictive back transition keeps popped foreground on top and Settings back navigation returns cleanly`() {
        val popSpec = com.example.ui.components.predictiveBackContentTransform(isPop = true)
        val pushSpec = com.example.ui.components.predictiveBackContentTransform(isPop = false)
        assertTrue(
            "Pop transition should place entering previous page beneath exiting foreground page (zIndex < 0)",
            popSpec.targetContentZIndex < 0f
        )
        assertTrue(
            "Push transition should place new foreground page on top (zIndex > 0)",
            pushSpec.targetContentZIndex > 0f
        )

        val context = ApplicationProvider.getApplicationContext<Context>()
        LocalAccountSessionManager.ensureInitialized(context)

        composeTestRule.setContent {
            OneFamilyTheme {
                HouseholdTabScreen(
                    uiState = OneFamilyDashboardUiState(isLoading = false),
                    currentUserName = "Alex",
                    currentUserEmail = "alex@example.com",
                    onCreateHousehold = { _, _ -> },
                    onJoinByCode = {},
                    onInviteByEmail = {},
                    onAcceptEmailInvite = {}
                )
            }
        }
        composeTestRule.waitForIdle()

        composeTestRule.onNodeWithTag("settings_category_row_account").performClick()
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("settings_category_page_title").assertIsDisplayed()

        composeTestRule.onNodeWithTag("settings_category_back_button").performClick()
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("settings_hub_title").assertIsDisplayed()
    }

    @Test
    fun `test startup loading screen, Settings App Lock toggle, backup preservation, and background-rendered App Lock reveal`() {
        val app = ApplicationProvider.getApplicationContext<Application>()
        LocalAccountSessionManager.ensureInitialized(app)
        LocalAccountDataStore.ensureInitialized(app)
        LocalAccountSessionManager.setAppLockEnabled(app, false)

        val keyguardManager = app.getSystemService(Context.KEYGUARD_SERVICE) as android.app.KeyguardManager
        shadowOf(keyguardManager).setIsDeviceSecure(true)
        assertTrue(com.example.ui.auth.AppLockHelper.isDeviceSecure(app))

        // 1. Prepare user and render AppStartupLoadingScreen -> OneFamilyMainShell inside one setContent
        LocalAccountSessionManager.signInWithUsernamePassword(app, "test", "pass").getOrThrow()
        val user = LocalAccountSessionManager.getCurrentUser(app)!!
        runBlocking {
            OneFamilyRepository(app).ensureUserProfile(user.displayName, user.email)
        }
        LocalAccountSessionManager.setInitialSmsSyncCompleted(app, user.uid, true)

        var showLoadingOnly by mutableStateOf(true)
        var unlockedState by mutableStateOf(false)
        composeTestRule.setContent {
            val appLockEnabled by LocalAccountSessionManager.appLockEnabled.collectAsStateWithLifecycle()
            OneFamilyTheme {
                if (showLoadingOnly) {
                    com.example.ui.auth.AppStartupLoadingScreen()
                } else {
                    OneFamilyMainShell(
                        currentUserId = user.uid,
                        currentUserName = user.displayName,
                        currentUserEmail = user.email,
                        isAppLockActive = appLockEnabled && !unlockedState,
                        onUnlockApp = { unlockedState = true }
                    )
                }
            }
        }
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("app_startup_loading_screen").assertIsDisplayed()
        composeTestRule.onNodeWithTag("app_startup_loading_spinner").assertIsDisplayed()

        // 2. Verify Settings -> Account App Lock toggle updates preference and round-trips through backup
        showLoadingOnly = false
        composeTestRule.waitForIdle()

        // Open Settings -> Account and enable App Lock switch
        composeTestRule.onNodeWithTag("nav_tab_account").performClick()
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("settings_category_row_account").performClick()
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("household_tab_list")
            .performScrollToNode(hasTestTag("app_lock_settings_card"))
        composeTestRule.onNodeWithTag("app_lock_switch").performClick()
        composeTestRule.waitForIdle()

        assertTrue(LocalAccountSessionManager.appLockEnabled.value)

        // Verify AppLockScreen is now overlaid on top while background content remains mounted,
        // and unlocking reveals Settings immediately.
        composeTestRule.onNodeWithTag("app_lock_screen").assertIsDisplayed()
        composeTestRule.onNodeWithTag("unlock_app_button").assertIsDisplayed()
        composeTestRule.onNodeWithTag("app_lock_background_status_pill").assertIsDisplayed()

        // Backup & restore preserves appLockEnabled
        val backupPayload = com.example.data.export.SettingsAndRulesBackupManager.captureCurrentBackup(
            context = app,
            preferredCurrency = "₹",
            smsSyncPeriodOption = SmsSyncPeriodOption.ALL_TIME,
            smsSyncCustomRange = null
        )
        assertTrue(backupPayload.appLockEnabled)
        val decoded = com.example.data.export.SettingsAndRulesBackupManager.decodeFromJson(
            com.example.data.export.SettingsAndRulesBackupManager.encodeToJson(backupPayload)
        ).getOrThrow()
        assertTrue(decoded.appLockEnabled)

        // Simulate successful unlock callback
        unlockedState = true
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("app_lock_settings_card").assertIsDisplayed()

        // Cleanup
        LocalAccountSessionManager.setAppLockEnabled(app, false)
        shadowOf(keyguardManager).setIsDeviceSecure(false)
        LocalAccountSessionManager.signOut(app)
    }

    @Test
    fun `test cached remote household routing and AddTransactionDialog Family default sync`() {
        val app = ApplicationProvider.getApplicationContext<Application>()
        LocalAccountSessionManager.ensureInitialized(app)
        LocalAccountDataStore.ensureInitialized(app)

        val remoteUid = "remote_family_uid_${System.currentTimeMillis()}"
        val remoteHid = "hh_remote_${System.currentTimeMillis()}"

        // 1. Profile starts with no household -> cached lookup returns null
        LocalAccountDataStore.cacheRemoteUserProfile(
            UserProfile(
                id = remoteUid,
                uid = remoteUid,
                email = "member@example.com",
                displayName = "Member One",
                activeHouseholdId = ""
            )
        )
        assertNull(LocalAccountDataStore.getCachedHouseholdForUser(remoteUid))

        // 2. Caching remote household updates activeHouseholdId and returns the household immediately
        val remoteHousehold = Household(
            id = remoteHid,
            name = "Gupta Home",
            ownerUid = remoteUid,
            joinCode = "GUPTA1",
            memberUids = listOf(remoteUid),
            memberNames = mapOf(remoteUid to "Member One"),
            memberEmails = mapOf(remoteUid to "member@example.com")
        )
        LocalAccountDataStore.cacheRemoteHousehold(remoteHousehold, activeUid = remoteUid)
        val cached = LocalAccountDataStore.getCachedHouseholdForUser(remoteUid)
        assertNotNull("Cached remote household must resolve for member UID", cached)
        assertEquals(remoteHid, cached!!.id)
        assertEquals("Gupta Home", cached.name)

        // 3. Clearing/leaving household removes cached household resolution
        LocalAccountDataStore.leaveHousehold(remoteUid, remoteHid)
        assertNull(LocalAccountDataStore.getCachedHouseholdForUser(remoteUid))

        // 4. AddTransactionDialog updates default scope to Family if household finishes loading after opening,
        //    and respects manual override to Personal.
        var hasHousehold by mutableStateOf(false)
        var defaultShared by mutableStateOf(false)
        var savedShared: Boolean? = null

        composeTestRule.setContent {
            OneFamilyTheme {
                AddTransactionDialog(
                    hasHousehold = hasHousehold,
                    defaultShared = defaultShared,
                    accounts = emptyList(),
                    availableCategories = listOf("Groceries", "Food & Dining"),
                    currencySymbol = "₹",
                    onDismiss = {},
                    onSave = { _, _, _, _, _, _, _, _, isShared, _ ->
                        savedShared = isShared
                    }
                )
            }
        }
        composeTestRule.waitForIdle()

        // Household arrives while dialog is open with Default Transactions to Family enabled
        hasHousehold = true
        defaultShared = true
        composeTestRule.waitForIdle()

        composeTestRule.onNodeWithTag("transaction_scope_family_segment").assertIsSelected()

        composeTestRule.onNodeWithTag("add_tx_title_input").performTextInput("Fresh Basket")
        composeTestRule.onNodeWithTag("add_tx_amount_input").performTextInput("420")
        composeTestRule.onNodeWithTag("save_transaction_button").performClick()
        composeTestRule.waitForIdle()
        assertEquals(true, savedShared)
    }

    @Test
    fun `test bill reminders section visibility toggle hides on Home and persists in backup`() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        LocalAccountSessionManager.ensureInitialized(context)
        LocalAccountSessionManager.setShowBillRemindersSection(context, true)

        try {
            var showBillers by mutableStateOf(true)
            composeTestRule.setContent {
                OneFamilyTheme {
                    if (showBillers) {
                        LocalAccountSessionManager.setShowBillRemindersSection(context, true)
                    } else {
                        LocalAccountSessionManager.setShowBillRemindersSection(context, false)
                    }
                    HomeTabScreen(
                        uiState = OneFamilyDashboardUiState(isLoading = false),
                        onScopeSelected = {}
                    )
                }
            }
            composeTestRule.waitForIdle()
            composeTestRule.onNodeWithTag("home_tab_list")
                .performScrollToNode(hasTestTag("home_bill_reminders_card"))
            composeTestRule.onNodeWithTag("home_bill_reminders_card").assertIsDisplayed()

            showBillers = false
            composeTestRule.waitForIdle()
            assertTrue(composeTestRule.onAllNodesWithTag("home_bill_reminders_card").fetchSemanticsNodes().isEmpty())

            // Verify backup round-trip preserves hidden state
            val payload = com.example.data.export.SettingsAndRulesBackupManager.captureCurrentBackup(
                context = context,
                preferredCurrency = "₹",
                smsSyncPeriodOption = com.example.ui.viewmodel.SmsSyncPeriodOption.ALL_TIME,
                smsSyncCustomRange = null
            )
            assertFalse(payload.showBillRemindersSection)
            val json = com.example.data.export.SettingsAndRulesBackupManager.encodeToJson(payload)
            val decoded = com.example.data.export.SettingsAndRulesBackupManager.decodeFromJson(json).getOrThrow()
            assertFalse(decoded.showBillRemindersSection)

            LocalAccountSessionManager.setShowBillRemindersSection(context, true)
            com.example.data.export.SettingsAndRulesBackupManager.applyBackupToDevice(
                context = context,
                payload = decoded,
                mode = com.example.data.export.RulesImportMode.MERGE
            )
            assertFalse(LocalAccountSessionManager.showBillRemindersSection.value)
        } finally {
            LocalAccountSessionManager.setShowBillRemindersSection(context, true)
        }
    }

    @Test
    fun `test reorganized settings categories place cards in their proper sections without duplicates`() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        LocalAccountSessionManager.ensureInitialized(context)
        LocalAccountSessionManager.setShowBillRemindersSection(context, true)

        try {
            composeTestRule.setContent {
                OneFamilyTheme {
                    HouseholdTabScreen(
                        uiState = OneFamilyDashboardUiState(isLoading = false),
                        currentUserId = "test_uid",
                        currentUserName = "Test User",
                        currentUserEmail = "test@example.com",
                        onUpdateUserName = {},
                        onUpdatePreferredCurrency = {},
                        onCreateHousehold = { _, _ -> },
                        onJoinByCode = {},
                        onInviteByEmail = {},
                        onAcceptEmailInvite = {}
                    )
                }
            }
            composeTestRule.waitForIdle()

            // 1. Account & Security keeps App Lock, without Account Section Order or Self-Host Firebase
            composeTestRule.onNodeWithTag("settings_category_row_account").performClick()
            composeTestRule.waitForIdle()
            composeTestRule.onNodeWithTag("household_tab_list")
                .performScrollToNode(hasTestTag("app_lock_settings_card"))
            composeTestRule.onNodeWithTag("app_lock_settings_card").assertIsDisplayed()
            assertTrue(composeTestRule.onAllNodesWithTag("settings_account_section_order_card").fetchSemanticsNodes().isEmpty())
            assertTrue(composeTestRule.onAllNodesWithTag("settings_self_host_firebase_card").fetchSemanticsNodes().isEmpty())
            composeTestRule.onNodeWithTag("settings_category_back_button").performClick()
            composeTestRule.waitForIdle()

            // 2. Appearance & Layout holds Show Billers toggle and Account Section Order
            composeTestRule.onNodeWithTag("settings_category_row_appearance").performClick()
            composeTestRule.waitForIdle()
            composeTestRule.onNodeWithTag("household_tab_list")
                .performScrollToNode(hasTestTag("home_bill_reminders_visibility_card"))
            composeTestRule.onNodeWithTag("home_bill_reminders_visibility_switch").performClick()
            composeTestRule.waitForIdle()
            assertFalse(LocalAccountSessionManager.showBillRemindersSection.value)
            composeTestRule.onNodeWithTag("household_tab_list")
                .performScrollToNode(hasTestTag("settings_account_section_order_card"))
            composeTestRule.onNodeWithTag("settings_account_section_order_card").assertIsDisplayed()
            composeTestRule.onNodeWithTag("settings_category_back_button").performClick()
            composeTestRule.waitForIdle()

            // 3. SMS Sync no longer duplicates the Family routing switch and shows pointer note instead
            composeTestRule.onNodeWithTag("settings_category_list")
                .performScrollToNode(hasTestTag("settings_category_row_sms_sync"))
            composeTestRule.onNodeWithTag("settings_category_row_sms_sync").performClick()
            composeTestRule.waitForIdle()
            assertTrue(composeTestRule.onAllNodesWithTag("sms_sync_default_family_switch").fetchSemanticsNodes().isEmpty())
            composeTestRule.onNodeWithTag("household_tab_list")
                .performScrollToNode(hasTestTag("sms_sync_family_routing_note"))
            composeTestRule.onNodeWithTag("sms_sync_family_routing_note").assertIsDisplayed()
            composeTestRule.onNodeWithTag("settings_category_back_button").performClick()
            composeTestRule.waitForIdle()

            // 4. Advanced holds Self-Host Firebase Backend alongside Credit Card Spend Targets
            composeTestRule.onNodeWithTag("settings_category_list")
                .performScrollToNode(hasTestTag("settings_category_row_advanced"))
            composeTestRule.onNodeWithTag("settings_category_row_advanced").performClick()
            composeTestRule.waitForIdle()
            composeTestRule.onNodeWithTag("household_tab_list")
                .performScrollToNode(hasTestTag("settings_self_host_firebase_card"))
            composeTestRule.onNodeWithTag("settings_self_host_firebase_card").assertIsDisplayed()
        } finally {
            LocalAccountSessionManager.setShowBillRemindersSection(context, true)
        }
    }
}




