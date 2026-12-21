package com.example

import android.Manifest
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.provider.Settings
import android.provider.Telephony
import androidx.activity.ComponentActivity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.EnterTransition
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ReceiptLong
import androidx.compose.material.icons.automirrored.outlined.ReceiptLong
import androidx.compose.material.icons.filled.AccountBalance
import androidx.compose.material.icons.filled.AccountBalanceWallet
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.outlined.AccountBalance
import androidx.compose.material.icons.outlined.AccountBalanceWallet
import androidx.compose.material.icons.outlined.Home
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material3.ExtendedFloatingActionButton
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationBarItemDefaults
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.NavigationRailItemDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import androidx.credentials.CredentialManager
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.ViewModelProvider.AndroidViewModelFactory.Companion.APPLICATION_KEY
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.example.data.local.LocalAccountSessionManager
import com.example.data.model.BudgetScope
import com.example.data.model.ExpenseCategories
import com.example.data.model.ExpenseTransaction
import com.example.data.repository.OneFamilyRepository
import com.example.data.sms.SmsInboxContentObserver
import com.example.data.sms.SmsInboxReader
import com.example.data.sms.TransactionNotificationHelper
import com.example.ui.auth.AppLockScreen
import com.example.ui.auth.AppStartupLoadingScreen
import com.example.ui.auth.AuthScreen
import com.example.ui.auth.signOut
import com.example.ui.components.AppDecoratedBackground
import com.example.ui.components.CategoryWheelOverlayHost
import com.example.ui.components.MonthPeriodSelectorBar
import com.example.ui.components.PredictiveBackSurface
import com.example.ui.components.predictiveBackContentTransform
import com.example.ui.screens.AccountDetailScreen
import com.example.ui.screens.AccountsTabScreen
import com.example.ui.screens.AddAccountDialog
import com.example.ui.screens.AddCategoryBudgetDialog
import com.example.ui.screens.AddCustomCategoryDialog
import com.example.ui.screens.AddTransactionDialog
import com.example.ui.screens.AllTransactionsScreen
import com.example.ui.screens.EditOverallBudgetDialog
import com.example.ui.screens.EditTransactionDialog
import com.example.ui.screens.ExportTransactionsCsvDialog
import com.example.ui.screens.FirstTimeSmsSyncScreen
import com.example.ui.screens.HomeTabScreen
import com.example.ui.screens.HouseholdTabScreen
import com.example.ui.components.formatCurrency
import com.example.ui.screens.LinkDuplicateTransactionDialog
import com.example.ui.screens.LinkRefundToSpendDialog
import com.example.ui.screens.MerchantCategoryBatchUpdateDialog
import com.example.ui.screens.QuickCategoryPickerDialog
import com.example.data.selfhost.SelfHostFirebaseProvider
import com.example.ui.screens.SelfHostSetupScreen
import com.example.ui.theme.LocalAppDimens
import com.example.ui.theme.OneFamilyTheme
import com.example.ui.theme.rememberAppHapticPerformer
import com.example.ui.viewmodel.CategorySpendProgress
import com.example.ui.viewmodel.DateRangePreset
import com.example.ui.viewmodel.OneFamilyViewModel
import com.example.ui.viewmodel.YearMonthPeriod
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.FirebaseUser
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.callbackFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

data class PendingEditTransactionDeepLink(
    val expenseId: String,
    val householdId: String = "",
    val visibility: String = "",
    val nonce: Long = System.nanoTime()
)

data class PendingSpendReportDeepLink(
    val period: com.example.data.sms.SpendSummaryPeriod,
    val startMillis: Long? = null,
    val endMillis: Long? = null,
    val nonce: Long = System.nanoTime()
)

class MainActivity : ComponentActivity() {
    private val pendingNotificationDeepLink = MutableStateFlow<PendingEditTransactionDeepLink?>(null)
    private val pendingSpendReportDeepLink = MutableStateFlow<PendingSpendReportDeepLink?>(null)

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        extractNotificationDeepLink(intent)
        enableEdgeToEdge()
        setContent {
            val deepLink by pendingNotificationDeepLink.collectAsStateWithLifecycle()
            val spendReportDeepLink by pendingSpendReportDeepLink.collectAsStateWithLifecycle()
            val themeMode by LocalAccountSessionManager.themeMode.collectAsStateWithLifecycle()
            OneFamilyTheme(themeMode = themeMode) {
                Surface(
                    modifier = Modifier.fillMaxSize(),
                    color = MaterialTheme.colorScheme.background
                ) {
                    AppDecoratedBackground(modifier = Modifier.fillMaxSize()) {
                        AppNavigation(
                            deepLink = deepLink,
                            onConsumeDeepLink = { pendingNotificationDeepLink.value = null },
                            spendReportDeepLink = spendReportDeepLink,
                            onConsumeSpendReportDeepLink = { pendingSpendReportDeepLink.value = null }
                        )
                    }
                }
            }
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        extractNotificationDeepLink(intent)
    }

    private fun extractNotificationDeepLink(intent: Intent?) {
        if (intent == null) return
        val fromExtra = intent.getStringExtra(TransactionNotificationHelper.EXTRA_EDIT_EXPENSE_ID)?.trim().orEmpty()
        val fromUri = intent.data?.takeIf {
            it.scheme.equals("onefamily", ignoreCase = true) &&
                it.host.equals("edit-transaction", ignoreCase = true)
        }?.lastPathSegment?.trim().orEmpty()
        val expenseId = fromExtra.ifBlank { fromUri }
        if (expenseId.isNotBlank()) {
            pendingNotificationDeepLink.value = PendingEditTransactionDeepLink(
                expenseId = expenseId,
                householdId = intent.getStringExtra(TransactionNotificationHelper.EXTRA_EDIT_HOUSEHOLD_ID).orEmpty(),
                visibility = intent.getStringExtra(TransactionNotificationHelper.EXTRA_EDIT_VISIBILITY).orEmpty()
            )
            return
        }

        val reportPeriodRaw = intent.getStringExtra(TransactionNotificationHelper.EXTRA_REPORT_PERIOD)?.trim().orEmpty()
            .ifBlank {
                intent.data?.takeIf {
                    it.scheme.equals("onefamily", ignoreCase = true) &&
                        it.host.equals("spend-report", ignoreCase = true)
                }?.lastPathSegment?.trim().orEmpty()
            }
        if (reportPeriodRaw.isNotBlank()) {
            val period = com.example.data.sms.SpendSummaryPeriod.entries.firstOrNull {
                it.name.equals(reportPeriodRaw, ignoreCase = true)
            }
            if (period != null) {
                val startExtra = intent.getLongExtra(TransactionNotificationHelper.EXTRA_REPORT_START_MILLIS, -1L)
                val endExtra = intent.getLongExtra(TransactionNotificationHelper.EXTRA_REPORT_END_MILLIS, -1L)
                pendingSpendReportDeepLink.value = PendingSpendReportDeepLink(
                    period = period,
                    startMillis = startExtra.takeIf { it > 0L },
                    endMillis = endExtra.takeIf { it > 0L }
                )
            }
        }
    }
}

internal fun FirebaseAuth.authStateFlow(): Flow<FirebaseUser?> = callbackFlow {
    val listener = FirebaseAuth.AuthStateListener { auth ->
        trySend(auth.currentUser)
    }
    addAuthStateListener(listener)
    awaitClose { removeAuthStateListener(listener) }
}

@Composable
fun AppNavigation(
    auth: FirebaseAuth? = null,
    deepLink: PendingEditTransactionDeepLink? = null,
    onConsumeDeepLink: () -> Unit = {},
    spendReportDeepLink: PendingSpendReportDeepLink? = null,
    onConsumeSpendReportDeepLink: () -> Unit = {}
) {
    val context = LocalContext.current
    var isAppBootstrapped by remember {
        mutableStateOf(
            LocalAccountSessionManager.isInitialized() &&
                com.example.data.local.LocalAccountDataStore.isInitialized()
        )
    }
    LaunchedEffect(Unit) {
        val appCtx = context.applicationContext
        if (!isAppBootstrapped) {
            withContext(Dispatchers.IO) {
                SelfHostFirebaseProvider.ensureInitialized(appCtx)
                LocalAccountSessionManager.ensureInitialized(appCtx)
                com.example.data.local.LocalAccountDataStore.ensureInitialized(appCtx)
                TransactionNotificationHelper.ensureChannel(appCtx)
                com.example.data.sms.SpendSummaryAlarmScheduler.scheduleNextSummaryAlarms(appCtx)
            }
            isAppBootstrapped = true
        } else {
            withContext(Dispatchers.IO) {
                TransactionNotificationHelper.ensureChannel(appCtx)
                com.example.data.sms.SpendSummaryAlarmScheduler.scheduleNextSummaryAlarms(appCtx)
            }
        }
    }

    if (!isAppBootstrapped) {
        AppStartupLoadingScreen()
        return
    }

    val backendState by SelfHostFirebaseProvider.backendState.collectAsStateWithLifecycle()
    val activeAuth = remember(auth, backendState.generation) {
        auth ?: SelfHostFirebaseProvider.getAuth(context)
    }
    val authStateStream = remember(activeAuth) { activeAuth.authStateFlow() }
    val flowUser by authStateStream.collectAsStateWithLifecycle(initialValue = activeAuth.currentUser)
    val localUser by LocalAccountSessionManager.activeUser.collectAsStateWithLifecycle()
    val appLockEnabled by LocalAccountSessionManager.appLockEnabled.collectAsStateWithLifecycle()
    var directUser by remember(activeAuth) { mutableStateOf(activeAuth.currentUser) }
    var showSelfHostSetup by rememberSaveable { mutableStateOf(false) }
    var authStatusBanner by rememberSaveable { mutableStateOf<String?>(null) }

    LaunchedEffect(flowUser) {
        directUser = flowUser
    }
    val firebaseUser = flowUser ?: directUser

    val activeUid = localUser?.uid ?: firebaseUser?.uid
    val activeName = localUser?.displayName
        ?: firebaseUser?.displayName
        ?: firebaseUser?.email?.substringBefore("@")
        ?: "Member"
    val activeEmail = localUser?.email ?: firebaseUser?.email.orEmpty()
    var isAppUnlocked by rememberSaveable(activeUid) { mutableStateOf(false) }

    if (showSelfHostSetup) {
        SelfHostSetupScreen(
            onBack = { showSelfHostSetup = false },
            onBackendSwitched = { statusMsg ->
                isAppUnlocked = false
                LocalAccountSessionManager.signOut(context)
                runCatching { SelfHostFirebaseProvider.getAuth(context).signOut() }
                directUser = null
                authStatusBanner = statusMsg
                showSelfHostSetup = false
            }
        )
        return
    }

    AnimatedContent(
        targetState = activeUid,
        transitionSpec = {
            predictiveBackContentTransform(isPop = targetState == null && initialState != null)
        },
        label = "app_auth_shell_transition"
    ) { resolvedUid ->
        if (resolvedUid == null) {
            AuthScreen(
                onAuthSuccess = {
                    authStatusBanner = null
                    directUser = activeAuth.currentUser
                },
                onOpenSelfHostSetup = { showSelfHostSetup = true },
                statusBannerMessage = authStatusBanner
            )
        } else {
            OneFamilyMainShell(
                currentUserId = resolvedUid,
                currentUserName = activeName,
                currentUserEmail = activeEmail,
                backendGeneration = backendState.generation,
                deepLink = deepLink,
                onConsumeDeepLink = onConsumeDeepLink,
                spendReportDeepLink = spendReportDeepLink,
                onConsumeSpendReportDeepLink = onConsumeSpendReportDeepLink,
                isAppLockActive = appLockEnabled && !isAppUnlocked,
                onUnlockApp = { isAppUnlocked = true },
                onOpenSelfHostSetup = { showSelfHostSetup = true },
                onSignOut = {
                    isAppUnlocked = false
                    LocalAccountSessionManager.signOut(context)
                    runCatching { activeAuth.signOut() }
                    directUser = null
                }
            )
        }
    }
}

enum class OneFamilyNavTab(
    val label: String,
    val selectedIcon: ImageVector,
    val unselectedIcon: ImageVector
) {
    HOME("Home", Icons.Filled.Home, Icons.Outlined.Home),
    TRANSACTIONS("Transactions", Icons.AutoMirrored.Filled.ReceiptLong, Icons.AutoMirrored.Outlined.ReceiptLong),
    ACCOUNTS("Accounts", Icons.Filled.AccountBalance, Icons.Outlined.AccountBalance),
    ACCOUNT("Settings", Icons.Filled.Settings, Icons.Outlined.Settings);

    val icon: ImageVector
        get() = selectedIcon
}

private sealed interface ShellOverlayRoute {
    data object MainPager : ShellOverlayRoute
    data object AllTransactionsOverlay : ShellOverlayRoute
    data class AccountDetail(val accountId: String) : ShellOverlayRoute
}

@Composable
fun OneFamilyMainShell(
    currentUserId: String,
    currentUserName: String,
    currentUserEmail: String,
    backendGeneration: Long = 0L,
    deepLink: PendingEditTransactionDeepLink? = null,
    onConsumeDeepLink: () -> Unit = {},
    spendReportDeepLink: PendingSpendReportDeepLink? = null,
    onConsumeSpendReportDeepLink: () -> Unit = {},
    isAppLockActive: Boolean = false,
    onUnlockApp: () -> Unit = {},
    onOpenSelfHostSetup: () -> Unit = {},
    onSignOut: () -> Unit = {}
) {
    val dimens = LocalAppDimens.current
    val context = LocalContext.current
    val coroutineScope = rememberCoroutineScope()
    val credentialManager = remember { CredentialManager.create(context) }
    val performHaptic = rememberAppHapticPerformer()

    val viewModel: OneFamilyViewModel = viewModel(
        key = "${currentUserId}_$backendGeneration",
        factory = viewModelFactory {
            initializer {
                val app = checkNotNull(this[APPLICATION_KEY]) {
                    "APPLICATION_KEY missing from CreationExtras"
                }
                OneFamilyViewModel(
                    repository = OneFamilyRepository(app),
                    smsInboxReader = SmsInboxReader(app),
                    currentUserId = currentUserId,
                    currentUserName = currentUserName,
                    currentUserEmail = currentUserEmail
                )
            }
        }
    )

    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val appUpdateState by viewModel.appUpdateState.collectAsStateWithLifecycle()
    val smsSyncProgress by viewModel.smsSyncProgress.collectAsStateWithLifecycle()
    val smsSyncPeriodOption by viewModel.smsSyncPeriodOption.collectAsStateWithLifecycle()
    val smsSyncCustomRange by viewModel.smsSyncCustomRange.collectAsStateWithLifecycle()
    val isDeletingAccount by viewModel.isDeletingAccount.collectAsStateWithLifecycle()
    val merchantCategoryPrompt by viewModel.merchantCategoryPrompt.collectAsStateWithLifecycle()
    val fcmPushSettings by LocalAccountSessionManager.fcmPushSettings.collectAsStateWithLifecycle()
    val tabs = OneFamilyNavTab.entries
    val pagerState = rememberPagerState(initialPage = 0, pageCount = { tabs.size })
    val currentTab = tabs[pagerState.currentPage]

    val launchExternalUpdateUrl: (String) -> Unit = { url ->
        val trimmed = url.trim()
        if (trimmed.startsWith("https://", ignoreCase = true) || trimmed.startsWith("http://", ignoreCase = true)) {
            val viewIntent = Intent(Intent.ACTION_VIEW, Uri.parse(trimmed)).apply {
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            runCatching { context.startActivity(viewIntent) }
                .onFailure {
                    viewModel.notifyExternalLinkError("Unable to open browser for GitHub release download.")
                }
        }
    }

    val wasResetAsFreshAccount = remember(currentUserId, currentUserEmail) {
        LocalAccountSessionManager.prepareUserLoginAfterAuth(
            context = context,
            uid = currentUserId,
            email = currentUserEmail
        )
    }
    var showSmsSyncScreen by rememberSaveable(currentUserId) {
        mutableStateOf(
            wasResetAsFreshAccount ||
                !LocalAccountSessionManager.hasCompletedInitialSmsSync(context, currentUserId)
        )
    }
    LaunchedEffect(currentUserId, wasResetAsFreshAccount) {
        if (wasResetAsFreshAccount || !LocalAccountSessionManager.hasCompletedInitialSmsSync(context, currentUserId)) {
            showSmsSyncScreen = true
        }
    }
    LaunchedEffect(showSmsSyncScreen, appUpdateState.repoSlug, appUpdateState.autoCheckEnabled) {
        if (!showSmsSyncScreen && appUpdateState.autoCheckEnabled && appUpdateState.repoSlug.isNotBlank()) {
            viewModel.maybeAutoCheckForAppUpdate(context)
        }
    }
    var hasReadSmsPermission by remember {
        mutableStateOf(
            ContextCompat.checkSelfPermission(
                context,
                Manifest.permission.READ_SMS
            ) == PackageManager.PERMISSION_GRANTED
        )
    }
    var smsPermissionWarning by remember { mutableStateOf<String?>(null) }

    var showAllTransactionsPage by rememberSaveable { mutableStateOf(false) }
    var selectedAccountDetailId by rememberSaveable { mutableStateOf<String?>(null) }
    var showAddTransactionDialog by rememberSaveable { mutableStateOf(false) }
    var showAddAccountDialog by rememberSaveable { mutableStateOf(false) }
    var addAccountInitialType by rememberSaveable { mutableStateOf("BANK") }
    var showEditOverallBudgetDialog by rememberSaveable { mutableStateOf(false) }
    var showAddCustomCategoryDialog by rememberSaveable { mutableStateOf(false) }
    var showExportCsvDialog by rememberSaveable { mutableStateOf(false) }
    var pendingCsvExport by remember { mutableStateOf<Triple<String, Int, String>?>(null) }
    var showFullDataExportDialog by rememberSaveable { mutableStateOf(false) }
    var showSettingsBackupDialog by rememberSaveable { mutableStateOf(false) }
    var showTestSmsParserDialog by rememberSaveable { mutableStateOf(false) }
    var pendingForceFullSmsResync by rememberSaveable { mutableStateOf(false) }
    var pendingFullDataJsonExport by remember { mutableStateOf<Pair<String, String>?>(null) }
    var pendingSettingsBackupExport by remember { mutableStateOf<Pair<String, Int>?>(null) }
    var pendingImportedSettingsBackup by remember {
        mutableStateOf<com.example.data.export.SettingsAndRulesBackupPayload?>(null)
    }
    var editingCategoryBudget by remember { mutableStateOf<Pair<Boolean, CategorySpendProgress?>>(false to null) }
    var editingTransaction by remember { mutableStateOf<ExpenseTransaction?>(null) }
    var quickCategoryTransaction by remember { mutableStateOf<ExpenseTransaction?>(null) }
    var linkingDuplicateTransaction by remember { mutableStateOf<ExpenseTransaction?>(null) }
    var linkingRefundTransaction by remember { mutableStateOf<ExpenseTransaction?>(null) }

    val createCsvDocumentLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument("text/csv")
    ) { uri ->
        val payload = pendingCsvExport
        pendingCsvExport = null
        if (uri != null && payload != null) {
            runCatching {
                context.contentResolver.openOutputStream(uri)?.use { stream ->
                    stream.write(payload.first.toByteArray(Charsets.UTF_8))
                    stream.flush()
                } ?: error("Unable to open destination file stream.")
            }.onSuccess {
                viewModel.notifyCsvExportResult(
                    exportedCount = payload.second,
                    periodLabel = payload.third
                )
            }.onFailure { err ->
                viewModel.notifyCsvExportError(err.localizedMessage ?: "Failed to save CSV file.")
            }
        }
    }

    val createFullDataJsonLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument("application/json")
    ) { uri ->
        val payload = pendingFullDataJsonExport
        pendingFullDataJsonExport = null
        if (uri != null && payload != null) {
            runCatching {
                context.contentResolver.openOutputStream(uri)?.use { stream ->
                    stream.write(payload.first.toByteArray(Charsets.UTF_8))
                    stream.flush()
                } ?: error("Unable to open destination file stream.")
            }.onSuccess {
                viewModel.notifySettingsBackupResult(payload.second)
            }.onFailure { err ->
                viewModel.notifySettingsBackupError(
                    err.localizedMessage ?: "Failed to save full data export."
                )
            }
        }
    }

    val createSettingsBackupLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument("application/json")
    ) { uri ->
        val payload = pendingSettingsBackupExport
        pendingSettingsBackupExport = null
        if (uri != null && payload != null) {
            runCatching {
                context.contentResolver.openOutputStream(uri)?.use { stream ->
                    stream.write(payload.first.toByteArray(Charsets.UTF_8))
                    stream.flush()
                } ?: error("Unable to open destination file stream.")
            }.onSuccess {
                viewModel.notifySettingsBackupResult(
                    "Exported settings & ${payload.second} rules to JSON file."
                )
            }.onFailure { err ->
                viewModel.notifySettingsBackupError(
                    err.localizedMessage ?: "Failed to save settings backup file."
                )
            }
        }
    }

    val openSettingsBackupLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri ->
        if (uri != null) {
            runCatching {
                val rawText = context.contentResolver.openInputStream(uri)?.bufferedReader(Charsets.UTF_8)?.use {
                    it.readText()
                } ?: error("Unable to read selected file.")
                com.example.data.export.SettingsAndRulesBackupManager.decodeFromJson(rawText).getOrThrow()
            }.onSuccess { decoded ->
                pendingImportedSettingsBackup = decoded
            }.onFailure { err ->
                viewModel.notifySettingsBackupError(
                    err.localizedMessage ?: "Selected file is not a valid settings & rules backup."
                )
            }
        }
    }

    LaunchedEffect(deepLink, uiState.personalExpenses, uiState.sharedExpenses) {
        if (deepLink != null && deepLink.expenseId.isNotBlank()) {
            val match = viewModel.resolveTransactionById(
                expenseId = deepLink.expenseId,
                householdId = deepLink.householdId,
                visibility = deepLink.visibility
            )
            if (match != null) {
                showAddTransactionDialog = false
                quickCategoryTransaction = null
                linkingDuplicateTransaction = null
                linkingRefundTransaction = null
                if (LocalAccountSessionManager.hasCompletedInitialSmsSync(context, currentUserId)) {
                    showSmsSyncScreen = false
                }
                editingTransaction = match
                onConsumeDeepLink()
            }
        }
    }

    LaunchedEffect(spendReportDeepLink) {
        val report = spendReportDeepLink ?: return@LaunchedEffect
        showAddTransactionDialog = false
        quickCategoryTransaction = null
        linkingDuplicateTransaction = null
        linkingRefundTransaction = null
        editingTransaction = null
        selectedAccountDetailId = null
        showAllTransactionsPage = false
        if (LocalAccountSessionManager.hasCompletedInitialSmsSync(context, currentUserId)) {
            showSmsSyncScreen = false
        }
        viewModel.applySpendReportFilter(
            period = report.period,
            startMillis = report.startMillis,
            endMillis = report.endMillis
        )
        pagerState.animateScrollToPage(
            page = OneFamilyNavTab.TRANSACTIONS.ordinal,
            animationSpec = spring(
                dampingRatio = Spring.DampingRatioNoBouncy,
                stiffness = Spring.StiffnessMediumLow
            )
        )
        onConsumeSpendReportDeepLink()
    }

    LaunchedEffect(
        uiState.accountSummaries,
        fcmPushSettings.creditCardAlertThresholdPercent,
        fcmPushSettings.creditCardLimitAlertsEnabled
    ) {
        viewModel.evaluateCreditCardLimitNotifications(context)
    }

    val notificationPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { _ -> }

    val permissionsLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestMultiplePermissions()
    ) { grantMap ->
        val readSmsGranted = grantMap[Manifest.permission.READ_SMS] == true ||
            ContextCompat.checkSelfPermission(context, Manifest.permission.READ_SMS) == PackageManager.PERMISSION_GRANTED
        hasReadSmsPermission = readSmsGranted
        if (readSmsGranted) {
            smsPermissionWarning = null
            showSmsSyncScreen = true
            val runFullAllTime = pendingForceFullSmsResync
            pendingForceFullSmsResync = false
            viewModel.scanDeviceSmsInbox(
                context = context,
                silentIfEmpty = false,
                notifyNewest = true,
                overridePeriodOption = if (runFullAllTime) com.example.ui.viewmodel.SmsSyncPeriodOption.ALL_TIME else null,
                forceRestart = true
            )
        } else {
            pendingForceFullSmsResync = false
            smsPermissionWarning =
                "SMS permission was denied or restricted by Android. Tap Start SMS Sync Now to retry, or open App Settings -> Permissions -> SMS (on Android 13+, tap 3-dots in App Info -> Allow restricted settings)."
        }
    }

    DisposableEffect(context, currentUserId, hasReadSmsPermission) {
        val observer = if (hasReadSmsPermission) {
            runCatching {
                val obs = SmsInboxContentObserver(
                    context = context.applicationContext
                )
                context.contentResolver.registerContentObserver(
                    Telephony.Sms.CONTENT_URI,
                    true,
                    obs
                )
                obs
            }.getOrNull()
        } else {
            null
        }
        onDispose {
            if (observer != null) {
                runCatching { context.contentResolver.unregisterContentObserver(observer) }
            }
        }
    }

    val lifecycleOwner = LocalLifecycleOwner.current
    DisposableEffect(lifecycleOwner, currentUserId, hasReadSmsPermission, showSmsSyncScreen) {
        val lifecycleObserver = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) {
                viewModel.reconcilePendingRealtimeSms()
                val granted = ContextCompat.checkSelfPermission(
                    context,
                    Manifest.permission.READ_SMS
                ) == PackageManager.PERMISSION_GRANTED
                hasReadSmsPermission = granted
                if (granted && !showSmsSyncScreen && LocalAccountSessionManager.hasCompletedInitialSmsSync(context, currentUserId)) {
                    viewModel.scanDeviceSmsInbox(
                        context = context,
                        silentIfEmpty = true,
                        notifyNewest = true,
                        overridePeriodOption = com.example.ui.viewmodel.SmsSyncPeriodOption.LAST_30_DAYS
                    )
                }
            }
        }
        lifecycleOwner.lifecycle.addObserver(lifecycleObserver)
        onDispose {
            lifecycleOwner.lifecycle.removeObserver(lifecycleObserver)
        }
    }

    val startOrRequestSmsSync = {
        val hasReadSms = ContextCompat.checkSelfPermission(
            context,
            Manifest.permission.READ_SMS
        ) == PackageManager.PERMISSION_GRANTED
        hasReadSmsPermission = hasReadSms
        if (hasReadSms) {
            smsPermissionWarning = null
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
                ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED
            ) {
                notificationPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
            }
            viewModel.scanDeviceSmsInbox(
                context = context,
                silentIfEmpty = false,
                notifyNewest = true,
                forceRestart = true
            )
        } else {
            val perms = buildList {
                add(Manifest.permission.READ_SMS)
                add(Manifest.permission.RECEIVE_SMS)
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                    add(Manifest.permission.POST_NOTIFICATIONS)
                }
            }
            permissionsLauncher.launch(perms.toTypedArray())
        }
    }

    var smsSyncOpenedFromSettings by rememberSaveable { mutableStateOf(false) }

    val triggerSmsSync = {
        smsSyncOpenedFromSettings = true
        pendingForceFullSmsResync = false
        viewModel.resetSmsSyncProgress()
        showSmsSyncScreen = true
        startOrRequestSmsSync()
    }

    val triggerForceFullSmsSync = {
        smsSyncOpenedFromSettings = true
        viewModel.resetSmsSyncProgress()
        showSmsSyncScreen = true
        val hasReadSms = ContextCompat.checkSelfPermission(
            context,
            Manifest.permission.READ_SMS
        ) == PackageManager.PERMISSION_GRANTED
        hasReadSmsPermission = hasReadSms
        if (hasReadSms) {
            smsPermissionWarning = null
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
                ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED
            ) {
                notificationPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
            }
            pendingForceFullSmsResync = false
            viewModel.scanDeviceSmsInbox(
                context = context,
                silentIfEmpty = false,
                notifyNewest = true,
                overridePeriodOption = com.example.ui.viewmodel.SmsSyncPeriodOption.ALL_TIME,
                forceRestart = true
            )
        } else {
            pendingForceFullSmsResync = true
            val perms = buildList {
                add(Manifest.permission.READ_SMS)
                add(Manifest.permission.RECEIVE_SMS)
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                    add(Manifest.permission.POST_NOTIFICATIONS)
                }
            }
            permissionsLauncher.launch(perms.toTypedArray())
        }
    }

    val navigateToTab: (OneFamilyNavTab) -> Unit = { tab ->
        performHaptic()
        showAllTransactionsPage = false
        selectedAccountDetailId = null
        coroutineScope.launch {
            pagerState.animateScrollToPage(
                page = tab.ordinal,
                animationSpec = spring(
                    dampingRatio = Spring.DampingRatioNoBouncy,
                    stiffness = Spring.StiffnessMediumLow
                )
            )
        }
    }

    val currency = uiState.activeCurrencySymbol

    Box(modifier = Modifier.fillMaxSize()) {
        AnimatedContent(
            targetState = showSmsSyncScreen,
            transitionSpec = {
                predictiveBackContentTransform(isPop = !targetState)
            },
            label = "sms_sync_dashboard_transition"
        ) { isSyncScreenVisible ->
        if (isSyncScreenVisible) {
            FirstTimeSmsSyncScreen(
                syncState = smsSyncProgress,
                onStartSyncClick = startOrRequestSmsSync,
                onContinueToAppClick = {
                    LocalAccountSessionManager.setInitialSmsSyncCompleted(context, currentUserId, true)
                    viewModel.resetSmsSyncProgress()
                    val wasFromSettings = smsSyncOpenedFromSettings
                    smsSyncOpenedFromSettings = false
                    showSmsSyncScreen = false
                    if (!wasFromSettings) {
                        showAllTransactionsPage = false
                        selectedAccountDetailId = null
                        coroutineScope.launch {
                            pagerState.scrollToPage(OneFamilyNavTab.HOME.ordinal)
                        }
                    }
                },
                onSkipClick = {
                    viewModel.cancelSmsSync()
                    LocalAccountSessionManager.setInitialSmsSyncCompleted(context, currentUserId, true)
                    smsSyncOpenedFromSettings = false
                    showSmsSyncScreen = false
                },
                currencySymbol = currency,
                selectedPeriodOption = smsSyncPeriodOption,
                customDateRange = smsSyncCustomRange,
                onSelectPeriodOption = { viewModel.selectSmsSyncPeriod(it) },
                onSelectCustomDateRange = { startMs, endMs ->
                    viewModel.selectSmsSyncCustomRange(startMs, endMs)
                },
                permissionWarningMessage = smsPermissionWarning,
                onOpenAppSettingsClick = {
                    val intent = Intent(
                        Settings.ACTION_APPLICATION_DETAILS_SETTINGS,
                        Uri.fromParts("package", context.packageName, null)
                    ).apply {
                        addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                    }
                    runCatching { context.startActivity(intent) }
                },
                isFromSettings = smsSyncOpenedFromSettings,
                onSyncAnotherPeriodClick = if (smsSyncOpenedFromSettings) {
                    { viewModel.resetSmsSyncProgress() }
                } else {
                    null
                },
                activeHousehold = uiState.household,
                pendingEmailInvites = uiState.pendingEmailInvites,
                familyErrorMessage = uiState.errorMessage,
                onJoinFamilyByCode = { code -> viewModel.joinHouseholdWithCode(code) },
                onCreateFamily = { name, limit -> viewModel.createFamilyHousehold(name, limit) },
                onAcceptEmailInvite = { invite -> viewModel.acceptEmailInvitation(invite) },
                onLeaveFamily = { viewModel.leaveCurrentHousehold() }
            )
        } else {
            CategoryWheelOverlayHost(
                availableCategories = uiState.availableCategories,
                onCommitCategory = { tx, newCategory ->
                    viewModel.quickUpdateTransactionCategory(tx, newCategory)
                }
            ) {
                BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
                val isWideScreen = maxWidth >= 600.dp

                val topDateSelector: @Composable () -> Unit = {
                    val isDateBarApplicable = selectedAccountDetailId == null && (
                        showAllTransactionsPage ||
                            currentTab == OneFamilyNavTab.HOME ||
                            currentTab == OneFamilyNavTab.TRANSACTIONS ||
                            currentTab == OneFamilyNavTab.ACCOUNTS
                        )
                    AnimatedVisibility(
                        visible = isDateBarApplicable,
                        enter = slideInVertically(
                            spring(dampingRatio = Spring.DampingRatioNoBouncy, stiffness = Spring.StiffnessMediumLow)
                        ) { -it } + fadeIn(),
                        exit = slideOutVertically(
                            spring(dampingRatio = Spring.DampingRatioNoBouncy, stiffness = Spring.StiffnessMedium)
                        ) { -it } + fadeOut()
                    ) {
                        Surface(
                            modifier = Modifier
                                .fillMaxWidth()
                                .statusBarsPadding()
                                .padding(vertical = dimens.itemSpacing * 0.35f),
                            color = Color.Transparent
                        ) {
                            MonthPeriodSelectorBar(
                                selectedPeriod = uiState.selectedPeriod,
                                periodLabel = uiState.periodLabel,
                                onStepMonth = { viewModel.stepMonth(it) },
                                onSelectCurrentMonth = { viewModel.selectPeriod(YearMonthPeriod.current()) },
                                onToggleAllTime = {
                                    if (uiState.selectedDateRangePreset == DateRangePreset.ALL_TIME) {
                                        viewModel.selectDateRangePreset(DateRangePreset.MONTH)
                                    } else {
                                        viewModel.selectDateRangePreset(DateRangePreset.ALL_TIME)
                                    }
                                },
                                selectedDateRangePreset = uiState.selectedDateRangePreset,
                                onSelectDateRangePreset = { viewModel.selectDateRangePreset(it) },
                                onSelectMonthPeriod = { viewModel.selectPeriod(it) },
                                customStartDateMillis = uiState.customStartDateMillis,
                                customEndDateMillis = uiState.customEndDateMillis,
                                onSelectCustomDateRange = { s, e -> viewModel.selectCustomDateRange(s, e) },
                                showDateRangeChips = false
                            )
                        }
                    }
                }

                val activeDetailAccount = selectedAccountDetailId?.let { id ->
                    uiState.accountSummaries.firstOrNull { it.account.id == id }
                }
                LaunchedEffect(selectedAccountDetailId, activeDetailAccount) {
                    if (selectedAccountDetailId != null && activeDetailAccount == null && !uiState.isLoading) {
                        selectedAccountDetailId = null
                    }
                }

                val activeOverlayRoute: ShellOverlayRoute = when {
                    activeDetailAccount != null -> ShellOverlayRoute.AccountDetail(activeDetailAccount.account.id)
                    showAllTransactionsPage -> ShellOverlayRoute.AllTransactionsOverlay
                    else -> ShellOverlayRoute.MainPager
                }

                val pagerContent: @Composable (Modifier) -> Unit = { pagerModifier ->
                    AnimatedContent(
                        targetState = activeOverlayRoute,
                        transitionSpec = {
                            val isPop = targetState == ShellOverlayRoute.MainPager ||
                                (initialState is ShellOverlayRoute.AccountDetail && targetState == ShellOverlayRoute.AllTransactionsOverlay)
                            predictiveBackContentTransform(isPop = isPop)
                        },
                        modifier = pagerModifier,
                        label = "shell_predictive_back_navigation"
                    ) { route ->
                        when (route) {
                            is ShellOverlayRoute.AccountDetail -> {
                                val detailSummary = uiState.accountSummaries.firstOrNull { it.account.id == route.accountId }
                                    ?: activeDetailAccount
                                if (detailSummary != null) {
                                    PredictiveBackSurface(
                                        enabled = true,
                                        onBack = { selectedAccountDetailId = null },
                                        modifier = Modifier.fillMaxSize(),
                                        opaqueBackdrop = true
                                    ) {
                                        AccountDetailScreen(
                                            summary = detailSummary,
                                            currencySymbol = uiState.activeCurrencySymbol,
                                            availableCategories = uiState.availableCategories,
                                            onBackClick = { selectedAccountDetailId = null },
                                            onSaveSpendLimitAndCycle = { account, monthlyLimit, billingCycleDay ->
                                                viewModel.updateAccountSpendLimit(
                                                    account = account,
                                                    monthlySpendLimit = monthlyLimit,
                                                    billingCycleDay = billingCycleDay
                                                )
                                            },
                                            onToggleAccountHidden = { summary, hidden ->
                                                viewModel.setAccountHidden(context, summary, hidden)
                                            },
                                            onDeleteOrUntrackAccount = { summary ->
                                                viewModel.deleteOrUntrackAccount(context, summary)
                                                selectedAccountDetailId = null
                                            },
                                            onEditTransaction = { editingTransaction = it },
                                            onQuickChangeCategory = { quickCategoryTransaction = it },
                                            onToggleExcludeTransaction = { viewModel.toggleTransactionExcluded(it) },
                                            onLinkDuplicateTransaction = { linkingDuplicateTransaction = it },
                                            onUnlinkDuplicateTransaction = { viewModel.unlinkDuplicate(it) },
                                            onLinkRefundTransaction = { linkingRefundTransaction = it },
                                            onUnlinkRefundTransaction = { viewModel.unlinkRefund(it) },
                                            onDeleteTransaction = { viewModel.deleteTransaction(it) }
                                        )
                                    }
                                }
                            }

                            ShellOverlayRoute.AllTransactionsOverlay -> {
                                PredictiveBackSurface(
                                    enabled = true,
                                    onBack = { showAllTransactionsPage = false },
                                    modifier = Modifier.fillMaxSize(),
                                    opaqueBackdrop = true
                                ) {
                                    AllTransactionsScreen(
                                        uiState = uiState,
                                        onBackClick = { showAllTransactionsPage = false },
                                        onScopeSelected = { viewModel.selectScope(it) },
                                        onSelectPeriod = { viewModel.selectPeriod(it) },
                                        onSelectDateRangePreset = { viewModel.selectDateRangePreset(it) },
                                        onSelectCustomDateRange = { s, e -> viewModel.selectCustomDateRange(s, e) },
                                        onSearchQueryChange = { viewModel.updateSearchQuery(it) },
                                        onSelectType = { viewModel.selectTypeFilter(it) },
                                        onSelectCategory = { viewModel.selectCategoryFilter(it) },
                                        onSelectPaymentMode = { viewModel.selectPaymentModeFilter(it) },
                                        onSelectAccount = { viewModel.selectAccountFilter(it) },
                                        onSelectTag = { viewModel.selectTagFilter(it) },
                                        onSelectMerchant = { viewModel.selectMerchantFilter(it) },
                                        onSelectMember = { viewModel.selectMemberFilter(it) },
                                        onSelectSortOrder = { viewModel.selectSortOrder(it) },
                                        onClearFilters = { viewModel.clearFilters() },
                                        onExportCsvClick = { showExportCsvDialog = true },
                                        onAddTransactionClick = { showAddTransactionDialog = true },
                                        onEditMonthlyBudget = { showEditOverallBudgetDialog = true },
                                        onAddCustomCategoryClick = { showAddCustomCategoryDialog = true },
                                        onSaveCategoryBudgetInline = { category, limit ->
                                            viewModel.saveCategoryBudget(
                                                category = category,
                                                monthlyLimit = limit,
                                                alertThresholdPercent = 80,
                                                isShared = uiState.householdFeatureEnabled &&
                                                    uiState.selectedScope == BudgetScope.HOUSEHOLD_SHARED &&
                                                    uiState.household != null
                                            )
                                        },
                                        onEditTransaction = { editingTransaction = it },
                                        onQuickChangeCategory = { quickCategoryTransaction = it },
                                        onToggleTransactionPrivacy = { viewModel.toggleTransactionPrivacy(it) },
                                        onToggleExcludeTransaction = { viewModel.toggleTransactionExcluded(it) },
                                        onLinkDuplicateTransaction = { linkingDuplicateTransaction = it },
                                        onUnlinkDuplicateTransaction = { viewModel.unlinkDuplicate(it) },
                                        onDeleteTransaction = { viewModel.deleteTransaction(it) },
                                        onUndoLastSwipeAction = { viewModel.undoLastSwipeAction() },
                                        onReviewRefundSuggestion = { suggestion ->
                                            linkingRefundTransaction = suggestion.refundTransaction
                                        },
                                        onDismissRefundSuggestion = { txId ->
                                            viewModel.dismissRefundSuggestion(txId)
                                        },
                                        onLinkRefundTransaction = { tx ->
                                            linkingRefundTransaction = tx
                                        },
                                        onUnlinkRefundTransaction = { tx ->
                                            viewModel.unlinkRefund(tx)
                                        }
                                    )
                                }
                            }

                            ShellOverlayRoute.MainPager -> {
                                PredictiveBackSurface(
                                    enabled = currentTab != OneFamilyNavTab.HOME,
                                    onBack = { navigateToTab(OneFamilyNavTab.HOME) },
                                    modifier = Modifier.fillMaxSize()
                                ) {
                                    HorizontalPager(
                                        state = pagerState,
                                        modifier = Modifier.fillMaxSize()
                                    ) { pageIndex ->
                                        Box(
                                            modifier = Modifier
                                                .fillMaxSize()
                                    .graphicsLayer {
                                        val pageOffset = ((pagerState.currentPage - pageIndex) + pagerState.currentPageOffsetFraction)
                                        val absOffset = kotlin.math.abs(pageOffset).coerceIn(0f, 1f)
                                        alpha = 1f - absOffset * 0.16f
                                        val scale = 1f - absOffset * 0.025f
                                        scaleX = scale
                                        scaleY = scale
                                    }
                            ) {
                                when (tabs[pageIndex]) {
                                    OneFamilyNavTab.HOME -> HomeTabScreen(
                                        uiState = uiState,
                                        onScopeSelected = { viewModel.selectScope(it) },
                                        onStepMonth = { viewModel.stepMonth(it) },
                                        onSelectPeriod = { viewModel.selectPeriod(it) },
                                        onSelectDateRangePreset = { viewModel.selectDateRangePreset(it) },
                                        onSelectCustomDateRange = { s, e -> viewModel.selectCustomDateRange(s, e) },
                                        onEditMonthlyBudget = { showEditOverallBudgetDialog = true },
                                        onAccountClick = { clickedAccountId ->
                                            selectedAccountDetailId = clickedAccountId
                                        },
                                        onNavigateToAccounts = { navigateToTab(OneFamilyNavTab.ACCOUNTS) },
                                        onSearchQueryChange = { viewModel.updateSearchQuery(it) },
                                        onSelectType = { viewModel.selectTypeFilter(it) },
                                        onSelectCategory = { viewModel.selectCategoryFilter(it) },
                                        onSelectPaymentMode = { viewModel.selectPaymentModeFilter(it) },
                                        onSelectAccount = { viewModel.selectAccountFilter(it) },
                                        onSelectTag = { viewModel.selectTagFilter(it) },
                                        onSelectMerchant = { viewModel.selectMerchantFilter(it) },
                                        onSelectMember = { viewModel.selectMemberFilter(it) },
                                        onSelectSortOrder = { viewModel.selectSortOrder(it) },
                                        onClearFilters = { viewModel.clearFilters() },
                                        onScanSmsClick = triggerSmsSync,
                                        onExportCsvClick = { showExportCsvDialog = true },
                                        onAddTransactionClick = { showAddTransactionDialog = true },
                                        onAcceptEmailInvite = { viewModel.acceptEmailInvitation(it) },
                                        onEditTransaction = { editingTransaction = it },
                                        onQuickChangeCategory = { quickCategoryTransaction = it },
                                        onToggleTransactionPrivacy = { viewModel.toggleTransactionPrivacy(it) },
                                        onToggleExcludeTransaction = { viewModel.toggleTransactionExcluded(it) },
                                        onDeleteTransaction = { viewModel.deleteTransaction(it) },
                                        onLinkDuplicateTransaction = { linkingDuplicateTransaction = it },
                                        onUndoLastSwipeAction = { viewModel.undoLastSwipeAction() },
                                        onOpenAllTransactionsPage = { navigateToTab(OneFamilyNavTab.TRANSACTIONS) },
                                        onSaveCategoryBudgetInline = { category, limit ->
                                            viewModel.saveCategoryBudget(
                                                category = category,
                                                monthlyLimit = limit,
                                                alertThresholdPercent = 80,
                                                isShared = uiState.householdFeatureEnabled &&
                                                    uiState.selectedScope == BudgetScope.HOUSEHOLD_SHARED &&
                                                    uiState.household != null
                                            )
                                        },
                                        onReviewRefundSuggestion = { suggestion ->
                                            linkingRefundTransaction = suggestion.refundTransaction
                                        },
                                        onDismissRefundSuggestion = { txId ->
                                            viewModel.dismissRefundSuggestion(txId)
                                        }
                                    )

                                    OneFamilyNavTab.TRANSACTIONS -> AllTransactionsScreen(
                                        uiState = uiState,
                                        onBackClick = { navigateToTab(OneFamilyNavTab.HOME) },
                                        onScopeSelected = { viewModel.selectScope(it) },
                                        onSelectPeriod = { viewModel.selectPeriod(it) },
                                        onSelectDateRangePreset = { viewModel.selectDateRangePreset(it) },
                                        onSelectCustomDateRange = { s, e -> viewModel.selectCustomDateRange(s, e) },
                                        onSearchQueryChange = { viewModel.updateSearchQuery(it) },
                                        onSelectType = { viewModel.selectTypeFilter(it) },
                                        onSelectCategory = { viewModel.selectCategoryFilter(it) },
                                        onSelectPaymentMode = { viewModel.selectPaymentModeFilter(it) },
                                        onSelectAccount = { viewModel.selectAccountFilter(it) },
                                        onSelectTag = { viewModel.selectTagFilter(it) },
                                        onSelectMerchant = { viewModel.selectMerchantFilter(it) },
                                        onSelectMember = { viewModel.selectMemberFilter(it) },
                                        onSelectSortOrder = { viewModel.selectSortOrder(it) },
                                        onClearFilters = { viewModel.clearFilters() },
                                        onExportCsvClick = { showExportCsvDialog = true },
                                        onAddTransactionClick = { showAddTransactionDialog = true },
                                        onEditMonthlyBudget = { showEditOverallBudgetDialog = true },
                                        onAddCustomCategoryClick = { showAddCustomCategoryDialog = true },
                                        onSaveCategoryBudgetInline = { category, limit ->
                                            viewModel.saveCategoryBudget(
                                                category = category,
                                                monthlyLimit = limit,
                                                alertThresholdPercent = 80,
                                                isShared = uiState.householdFeatureEnabled &&
                                                    uiState.selectedScope == BudgetScope.HOUSEHOLD_SHARED &&
                                                    uiState.household != null
                                            )
                                        },
                                        onEditTransaction = { editingTransaction = it },
                                        onQuickChangeCategory = { quickCategoryTransaction = it },
                                        onToggleTransactionPrivacy = { viewModel.toggleTransactionPrivacy(it) },
                                        onToggleExcludeTransaction = { viewModel.toggleTransactionExcluded(it) },
                                        onLinkDuplicateTransaction = { linkingDuplicateTransaction = it },
                                        onUnlinkDuplicateTransaction = { viewModel.unlinkDuplicate(it) },
                                        onDeleteTransaction = { viewModel.deleteTransaction(it) },
                                        onUndoLastSwipeAction = { viewModel.undoLastSwipeAction() },
                                        onReviewRefundSuggestion = { suggestion ->
                                            linkingRefundTransaction = suggestion.refundTransaction
                                        },
                                        onDismissRefundSuggestion = { txId ->
                                            viewModel.dismissRefundSuggestion(txId)
                                        },
                                        onLinkRefundTransaction = { tx ->
                                            linkingRefundTransaction = tx
                                        },
                                        onUnlinkRefundTransaction = { tx ->
                                            viewModel.unlinkRefund(tx)
                                        }
                                    )

                                    OneFamilyNavTab.ACCOUNTS -> AccountsTabScreen(
                                        uiState = uiState,
                                        onScopeSelected = { viewModel.selectScope(it) },
                                        onSelectDateRangePreset = { viewModel.selectDateRangePreset(it) },
                                        onSelectCustomDateRange = { s, e -> viewModel.selectCustomDateRange(s, e) },
                                        onSearchQueryChange = { viewModel.updateSearchQuery(it) },
                                        onSelectType = { viewModel.selectTypeFilter(it) },
                                        onClearFilters = { viewModel.clearFilters() },
                                        onSaveAccountSpendLimitInline = { account, monthlyLimit ->
                                            viewModel.updateAccountSpendLimit(account, monthlyLimit)
                                        },
                                        onSaveAccountSpendLimitWithBillingCycle = { account, monthlyLimit, billingCycleDay ->
                                            viewModel.updateAccountSpendLimit(
                                                account = account,
                                                monthlySpendLimit = monthlyLimit,
                                                billingCycleDay = billingCycleDay
                                            )
                                        },
                                        onSaveAccountSpendLimitWithPeriod = { account, monthlyLimit, period, startMillis, endMillis ->
                                            viewModel.updateAccountSpendLimit(
                                                account = account,
                                                monthlySpendLimit = monthlyLimit,
                                                billingCycleDay = account.billingCycleDay,
                                                spendLimitPeriod = period,
                                                spendLimitStartMillis = startMillis,
                                                spendLimitEndMillis = endMillis
                                            )
                                        },
                                        onToggleAccountHidden = { summary, hidden ->
                                            viewModel.setAccountHidden(context, summary, hidden)
                                        },
                                        onDeleteOrUntrackAccount = { summary ->
                                            viewModel.deleteOrUntrackAccount(context, summary)
                                        },
                                        onAddAccountClick = { initialType ->
                                            addAccountInitialType = initialType
                                            showAddAccountDialog = true
                                        },
                                        onAccountClick = { clickedAccountId ->
                                            selectedAccountDetailId = clickedAccountId
                                        },
                                        onEditTransaction = { editingTransaction = it },
                                        onQuickChangeCategory = { quickCategoryTransaction = it }
                                    )

                                    OneFamilyNavTab.ACCOUNT -> HouseholdTabScreen(
                                        uiState = uiState,
                                        currentUserId = currentUserId,
                                        currentUserName = currentUserName,
                                        currentUserEmail = currentUserEmail,
                                        onUpdateUserName = { newName ->
                                            viewModel.updateUserName(context, newName)
                                        },
                                        onUpdatePreferredCurrency = { newCurrency ->
                                            viewModel.updatePreferredCurrency(newCurrency)
                                        },
                                        onAddAccountClick = {
                                            addAccountInitialType = "BANK"
                                            showAddAccountDialog = true
                                        },
                                        onScanSmsClick = triggerSmsSync,
                                        onForceFullSmsResyncClick = triggerForceFullSmsSync,
                                        onOpenTestSmsParserClick = { showTestSmsParserDialog = true },
                                        smsSyncProgress = smsSyncProgress,
                                        smsSyncPeriodOption = smsSyncPeriodOption,
                                        smsSyncCustomRange = smsSyncCustomRange,
                                        onSelectSmsSyncPeriod = { viewModel.selectSmsSyncPeriod(it) },
                                        onSelectSmsSyncCustomRange = { startMs, endMs ->
                                            viewModel.selectSmsSyncCustomRange(startMs, endMs)
                                        },
                                        onExportCsvClick = { showExportCsvDialog = true },
                                        onFullDataExportClick = { showFullDataExportDialog = true },
                                        onSettingsBackupClick = { showSettingsBackupDialog = true },
                                        onSendTestFcmAlertClick = {
                                            viewModel.sendTestFcmPushAlert(context)
                                        },
                                        onRunStabilityCheckClick = {
                                            viewModel.runCrashlyticsStabilityCheck(context)
                                        },
                                        onOpenSelfHostSetupClick = onOpenSelfHostSetup,
                                        onSignOutClick = {
                                            viewModel.prepareForSignOut()
                                            signOut(
                                                context = context,
                                                credentialManager = credentialManager,
                                                onSignOutComplete = onSignOut,
                                                scope = coroutineScope
                                            )
                                        },
                                        isDeletingAccount = isDeletingAccount,
                                        onDeleteAccountAndDataClick = {
                                            viewModel.deleteAllUserDataAndAccount(
                                                context = context,
                                                credentialManager = credentialManager,
                                                onAccountDeleted = onSignOut
                                            )
                                        },
                                        onCreateHousehold = { name, limit ->
                                            viewModel.createFamilyHousehold(name, limit)
                                        },
                                        onJoinByCode = { code ->
                                            viewModel.joinHouseholdWithCode(code)
                                        },
                                        onInviteByEmail = { email ->
                                            viewModel.inviteFamilyMemberByEmail(email)
                                        },
                                        onAcceptEmailInvite = { household ->
                                            viewModel.acceptEmailInvitation(household)
                                        },
                                        onLeaveHousehold = {
                                            viewModel.leaveCurrentHousehold()
                                        },
                                        onRemoveMember = { memberUid ->
                                            viewModel.removeFamilyMember(memberUid)
                                        },
                                        onOpenSpendReport = { period ->
                                            viewModel.applySpendReportFilter(period)
                                            navigateToTab(OneFamilyNavTab.TRANSACTIONS)
                                        },
                                        onUpdateAutoLearningSettings = { settings ->
                                            viewModel.updateAutoLearningSettings(settings)
                                        },
                                        onUpsertLearnedRule = { rule ->
                                            viewModel.upsertLearnedRule(rule)
                                        },
                                        onToggleLearnedRuleEnabled = { ruleId, enabled ->
                                            viewModel.toggleLearnedRuleEnabled(ruleId, enabled)
                                        },
                                        onDeleteLearnedRule = { ruleId ->
                                            viewModel.deleteLearnedRule(ruleId)
                                        },
                                        onAddCustomExcludeKeyword = { kw ->
                                            viewModel.addCustomExcludeKeyword(kw)
                                        },
                                        onRemoveCustomExcludeKeyword = { kw ->
                                            viewModel.removeCustomExcludeKeyword(kw)
                                        },
                                        onClearDismissedRefunds = {
                                            viewModel.clearDismissedRefundSuggestions()
                                        },
                                        onReviewRefundSuggestion = { suggestion ->
                                            linkingRefundTransaction = suggestion.refundTransaction
                                        },
                                        onDismissRefundSuggestion = { txId ->
                                            viewModel.dismissRefundSuggestion(txId)
                                        },
                                        appUpdateState = appUpdateState,
                                        onCheckForUpdatesClick = {
                                            viewModel.checkForAppUpdate(context, force = true)
                                        },
                                        onDownloadLatestUpdateClick = { release ->
                                            launchExternalUpdateUrl(release.preferredDownloadUrl)
                                        },
                                        onOpenReleasePageUrlClick = { url ->
                                            launchExternalUpdateUrl(url)
                                        },
                                        onSaveGithubReleaseRepoClick = { repoInput ->
                                            viewModel.updateGithubReleaseRepo(context, repoInput)
                                        },
                                        onToggleAutoCheckUpdatesClick = { enabled ->
                                            viewModel.toggleAutoCheckUpdates(context, enabled)
                                        }
                                    )
                                }
                            }
                        }
                                }
                            }
                        }
                    }
                }

                val bannerMsg = uiState.errorMessage ?: uiState.statusBannerMessage
                val isBannerErr = uiState.errorMessage != null

                if (isWideScreen) {
                    Row(modifier = Modifier.fillMaxSize()) {
                        M3DockedNavigationRail(
                            tabs = tabs,
                            selectedTab = currentTab,
                            showAddButton = currentTab == OneFamilyNavTab.HOME,
                            onSelectTab = navigateToTab,
                            onAddClick = {
                                performHaptic()
                                showAddTransactionDialog = true
                            }
                        )
                        Scaffold(
                            modifier = Modifier.weight(1f),
                            contentWindowInsets = WindowInsets.safeDrawing,
                            containerColor = Color.Transparent,
                            topBar = topDateSelector,
                            bottomBar = {
                                ContextualFloatingStatusPill(
                                    message = bannerMsg,
                                    isError = isBannerErr,
                                    canUndo = uiState.canUndoLastAction && !isBannerErr,
                                    onUndo = { viewModel.undoLastSwipeAction() },
                                    onDismiss = { viewModel.dismissBanner() },
                                    modifier = Modifier.navigationBarsPadding()
                                )
                            }
                        ) { innerPadding ->
                            pagerContent(
                                Modifier
                                    .fillMaxSize()
                                    .padding(innerPadding)
                            )
                        }
                    }
                } else {
                    Scaffold(
                        contentWindowInsets = WindowInsets.safeDrawing,
                        containerColor = Color.Transparent,
                        topBar = topDateSelector,
                        floatingActionButton = {
                            AnimatedVisibility(
                                visible = currentTab == OneFamilyNavTab.HOME || showAllTransactionsPage,
                                enter = scaleIn(
                                    spring(dampingRatio = Spring.DampingRatioMediumBouncy, stiffness = Spring.StiffnessMedium)
                                ) + fadeIn(),
                                exit = scaleOut(
                                    spring(dampingRatio = Spring.DampingRatioNoBouncy, stiffness = Spring.StiffnessMedium)
                                ) + fadeOut()
                            ) {
                                ExtendedFloatingActionButton(
                                    onClick = {
                                        performHaptic()
                                        showAddTransactionDialog = true
                                    },
                                    icon = {
                                        Icon(
                                            imageVector = Icons.Filled.Add,
                                            contentDescription = "Add Receipt"
                                        )
                                    },
                                    text = {
                                        Text(
                                            text = "Add Receipt",
                                            style = MaterialTheme.typography.labelLarge,
                                            fontWeight = FontWeight.Bold
                                        )
                                    },
                                    shape = RoundedCornerShape(20.dp),
                                    containerColor = MaterialTheme.colorScheme.primaryContainer,
                                    contentColor = MaterialTheme.colorScheme.onPrimaryContainer,
                                    modifier = Modifier.testTag("fab_add_expense")
                                )
                            }
                        },
                        bottomBar = {
                            Column(modifier = Modifier.fillMaxWidth()) {
                                ContextualFloatingStatusPill(
                                    message = bannerMsg,
                                    isError = isBannerErr,
                                    canUndo = uiState.canUndoLastAction && !isBannerErr,
                                    onUndo = { viewModel.undoLastSwipeAction() },
                                    onDismiss = { viewModel.dismissBanner() }
                                )
                                M3DockedNavigationBar(
                                    tabs = tabs,
                                    selectedTab = currentTab,
                                    onSelectTab = navigateToTab
                                )
                            }
                        }
                    ) { innerPadding ->
                        pagerContent(
                            Modifier
                                .fillMaxSize()
                                .padding(innerPadding)
                        )
                    }
                }
            }
            }
        }
    }

        var hasRenderedLoadedFrame by remember(currentUserId, backendGeneration) {
            mutableStateOf(false)
        }
        LaunchedEffect(uiState.isLoading) {
            if (!uiState.isLoading && !hasRenderedLoadedFrame) {
                withFrameNanos { }
                hasRenderedLoadedFrame = true
            }
        }
        val showDataLoadingOverlay = !showSmsSyncScreen && (!hasRenderedLoadedFrame || uiState.isLoading)
        AnimatedVisibility(
            visible = showDataLoadingOverlay,
            enter = EnterTransition.None,
            exit = fadeOut(animationSpec = tween(durationMillis = 220))
        ) {
            AppDecoratedBackground(
                modifier = Modifier
                    .fillMaxSize()
                    .clickable(
                        interactionSource = remember { MutableInteractionSource() },
                        indication = null,
                        onClick = {}
                    )
            ) {
                AppStartupLoadingScreen(
                    message = "Loading your accounts & transactions..."
                )
            }
        }

        AnimatedVisibility(
            visible = isAppLockActive,
            enter = fadeIn(animationSpec = tween(durationMillis = 160)),
            exit = fadeOut(animationSpec = tween(durationMillis = 220))
        ) {
            AppDecoratedBackground(modifier = Modifier.fillMaxSize()) {
                AppLockScreen(
                    userDisplayName = uiState.userProfile?.displayName?.takeIf { it.isNotBlank() }
                        ?: currentUserName,
                    isBackgroundDataReady = !uiState.isLoading,
                    onUnlocked = onUnlockApp,
                    onSignOutClick = {
                        viewModel.prepareForSignOut()
                        signOut(
                            context = context,
                            credentialManager = credentialManager,
                            onSignOutComplete = onSignOut,
                            scope = coroutineScope
                        )
                    }
                )
            }
        }
    }

    val activeHasHousehold = uiState.householdFeatureEnabled && uiState.household != null
    val hasAddedHousehold = uiState.joinedHousehold != null || activeHasHousehold
    val defaultSharedNewTx = hasAddedHousehold && uiState.defaultTransactionsToFamily

    if (showAddTransactionDialog) {
        var pendingAddExcluded by remember { mutableStateOf(false) }
        AddTransactionDialog(
            hasHousehold = hasAddedHousehold,
            defaultShared = defaultSharedNewTx,
            accounts = uiState.accounts,
            availableCategories = uiState.availableCategories,
            currencySymbol = currency,
            onDismiss = { showAddTransactionDialog = false },
            onCreateAccount = { name, bankName, accountType, lastFour, balance, creditLimit, linkedBankId, linkedBankName, spendLimit, billingCycleDay ->
                viewModel.saveFinancialAccount(
                    name = name,
                    bankName = bankName,
                    accountType = accountType,
                    lastFourDigits = lastFour,
                    balance = balance,
                    creditLimit = creditLimit,
                    isSharedVisible = true,
                    linkedBankAccountId = linkedBankId,
                    linkedBankAccountName = linkedBankName,
                    monthlySpendLimit = spendLimit,
                    billingCycleDay = billingCycleDay,
                    context = context
                )
            },
            onEvaluateLearnedRules = { title, type, fallbackCat, accName ->
                viewModel.evaluateRulesForManualInput(
                    title = title,
                    type = type,
                    fallbackCategory = fallbackCat,
                    accountName = accName
                )
            },
            onSaveExcluded = { pendingAddExcluded = it },
            onSave = { title, amount, type, category, accountName, paymentMode, tagsInput, notes, isShared, txDateMillis ->
                viewModel.addManualTransaction(
                    title = title,
                    amount = amount,
                    type = type,
                    category = category,
                    accountName = accountName,
                    paymentMode = paymentMode,
                    tagsInput = tagsInput,
                    notes = notes,
                    isShared = isShared,
                    transactionDateMillis = txDateMillis,
                    isExcludedFromExpense = pendingAddExcluded,
                    context = context
                )
                showAddTransactionDialog = false
            }
        )
    }

    if (editingTransaction != null) {
        val txToEdit = editingTransaction!!
        var pendingEditExcluded by remember(txToEdit.id) { mutableStateOf(txToEdit.isExcludedFromExpense) }
        val isIncomeEdit = txToEdit.type.equals("INCOME", ignoreCase = true) ||
            ExpenseCategories.isIncomeCategory(txToEdit.category)
        val refundOriginTitle = remember(txToEdit.id, txToEdit.refundOfTransactionId, uiState.allScopedExpenses) {
            if (txToEdit.refundOfTransactionId.isNotBlank()) {
                uiState.allScopedExpenses.firstOrNull { it.id == txToEdit.refundOfTransactionId }?.title
            } else {
                null
            }
        }
        val refundSummaryLabel = when {
            txToEdit.isLinkedRefundCredit -> if (!refundOriginTitle.isNullOrBlank()) {
                "Linked to '$refundOriginTitle' · Reduces original spend"
            } else {
                "Linked to an original spend · Reduces budget total"
            }
            !isIncomeEdit && txToEdit.hasLinkedRefund -> {
                "Reduced by ${formatCurrency(txToEdit.refundedAmount, currency)} (Net ${formatCurrency(txToEdit.effectiveExpenseAmount(), currency)})"
            }
            else -> null
        }
        val duplicateSummaryLabel = if (txToEdit.hasLinkedDuplicate) {
            if (txToEdit.linkedSmsSignatures.isNotEmpty()) {
                "${txToEdit.linkedSmsSignatures.size + 1} alerts merged · Unlink to restore separate entries"
            } else {
                "Merged duplicate · Unlink to restore separate entry"
            }
        } else {
            null
        }
        val canLinkAsRefund = isIncomeEdit && !txToEdit.isLinkedRefundCredit

        EditTransactionDialog(
            transaction = txToEdit,
            hasHousehold = hasAddedHousehold,
            accounts = uiState.accounts,
            availableCategories = uiState.availableCategories,
            currencySymbol = currency,
            onDismiss = { editingTransaction = null },
            onDelete = {
                viewModel.deleteTransaction(txToEdit)
                editingTransaction = null
            },
            onLinkDuplicate = {
                editingTransaction = null
                linkingDuplicateTransaction = txToEdit
            },
            duplicateSummaryLabel = duplicateSummaryLabel,
            onUnlinkDuplicate = if (txToEdit.hasLinkedDuplicate) {
                {
                    viewModel.unlinkDuplicate(txToEdit)
                    editingTransaction = null
                }
            } else {
                null
            },
            refundSummaryLabel = refundSummaryLabel,
            canLinkRefund = canLinkAsRefund,
            onLinkRefund = if (canLinkAsRefund) {
                {
                    editingTransaction = null
                    linkingRefundTransaction = txToEdit
                }
            } else {
                null
            },
            onUnlinkRefund = if (txToEdit.isLinkedRefundCredit || txToEdit.hasLinkedRefund) {
                {
                    viewModel.unlinkRefund(txToEdit)
                    editingTransaction = null
                }
            } else {
                null
            },
            onCreateAccount = { name, bankName, accountType, lastFour, balance, creditLimit, linkedBankId, linkedBankName, spendLimit, billingCycleDay ->
                viewModel.saveFinancialAccount(
                    name = name,
                    bankName = bankName,
                    accountType = accountType,
                    lastFourDigits = lastFour,
                    balance = balance,
                    creditLimit = creditLimit,
                    isSharedVisible = true,
                    linkedBankAccountId = linkedBankId,
                    linkedBankAccountName = linkedBankName,
                    monthlySpendLimit = spendLimit,
                    billingCycleDay = billingCycleDay,
                    context = context
                )
            },
            onSaveExcluded = { pendingEditExcluded = it },
            onSave = { title, amount, type, category, accountName, paymentMode, tagsInput, notes, txDateMillis, targetShared ->
                viewModel.updateTransaction(
                    original = txToEdit,
                    title = title,
                    amount = amount,
                    type = type,
                    category = category,
                    accountName = accountName,
                    paymentMode = paymentMode,
                    tagsInput = tagsInput,
                    notes = notes,
                    transactionDateMillis = txDateMillis,
                    targetShared = targetShared,
                    isExcludedFromExpense = pendingEditExcluded
                )
                editingTransaction = null
            }
        )
    }

    if (linkingRefundTransaction != null) {
        val refundTx = linkingRefundTransaction!!
        LinkRefundToSpendDialog(
            refundTx = refundTx,
            currencySymbol = currency,
            rankCandidates = { query ->
                viewModel.rankManualRefundCandidates(refundTx, query)
            },
            onConfirmLink = { chosenExpense ->
                viewModel.linkRefundToExpense(refundTx, chosenExpense)
                linkingRefundTransaction = null
            },
            onDismissAsNotRefund = {
                viewModel.dismissRefundSuggestion(refundTx.id)
                linkingRefundTransaction = null
            },
            onDismiss = { linkingRefundTransaction = null }
        )
    }

    if (linkingDuplicateTransaction != null) {
        val sourceTx = linkingDuplicateTransaction!!
        LinkDuplicateTransactionDialog(
            sourceTransaction = sourceTx,
            allTransactions = uiState.allScopedExpenses,
            currencySymbol = currency,
            onDismiss = { linkingDuplicateTransaction = null },
            onConfirmLink = { primaryTx, duplicateTx ->
                viewModel.linkDuplicateTransactions(primaryTx, duplicateTx)
                linkingDuplicateTransaction = null
            },
            onConfirmLinkRefund = { refundTx, originalExpense ->
                viewModel.linkRefundToExpense(refundTx, originalExpense)
                linkingDuplicateTransaction = null
            },
            onUnlinkDuplicate = { tx ->
                viewModel.unlinkDuplicate(tx)
                linkingDuplicateTransaction = null
            },
            onUnlinkRefund = { tx ->
                viewModel.unlinkRefund(tx)
                linkingDuplicateTransaction = null
            }
        )
    }

    if (quickCategoryTransaction != null) {
        val txForCat = quickCategoryTransaction!!
        QuickCategoryPickerDialog(
            transaction = txForCat,
            availableCategories = uiState.availableCategories,
            onDismiss = { quickCategoryTransaction = null },
            onSelectCategory = { newCat ->
                viewModel.quickUpdateTransactionCategory(txForCat, newCat)
                quickCategoryTransaction = null
            },
            onOpenFullEditor = {
                quickCategoryTransaction = null
                editingTransaction = txForCat
            }
        )
    }

    if (editingCategoryBudget.first) {
        AddCategoryBudgetDialog(
            initialProgress = editingCategoryBudget.second,
            hasHousehold = activeHasHousehold,
            defaultShared = activeHasHousehold && uiState.selectedScope != BudgetScope.PERSONAL_ONLY,
            currencySymbol = currency,
            onDismiss = { editingCategoryBudget = false to null },
            onSave = { category, limit, alertPct, isShared ->
                viewModel.saveCategoryBudget(category, limit, alertPct, isShared)
                editingCategoryBudget = false to null
            }
        )
    }

    if (showAddCustomCategoryDialog) {
        AddCustomCategoryDialog(
            hasHousehold = activeHasHousehold,
            defaultShared = activeHasHousehold && uiState.selectedScope != BudgetScope.PERSONAL_ONLY,
            currencySymbol = currency,
            onDismiss = { showAddCustomCategoryDialog = false },
            onSave = { categoryName, emoji, optionalLimit, alertPct, isShared ->
                viewModel.addCustomCategoryWithOptionalBudget(
                    categoryName = categoryName,
                    emoji = emoji,
                    optionalMonthlyLimit = optionalLimit ?: 0.0,
                    alertThresholdPercent = alertPct,
                    isShared = isShared,
                    context = context
                )
                showAddCustomCategoryDialog = false
            }
        )
    }

    if (showEditOverallBudgetDialog) {
        EditOverallBudgetDialog(
            personalBudget = uiState.userProfile?.personalMonthlyBudget ?: 0.0,
            householdBudget = if (uiState.householdFeatureEnabled) uiState.household?.monthlyBudgetLimit else null,
            currencySymbol = currency,
            onDismiss = { showEditOverallBudgetDialog = false },
            onSave = { pLimit, hLimit, curr ->
                viewModel.updateOverallMonthlyBudget(pLimit, hLimit, curr)
                showEditOverallBudgetDialog = false
            }
        )
    }

    if (showAddAccountDialog) {
        AddAccountDialog(
            currencySymbol = currency,
            accounts = uiState.accounts,
            initialAccountType = addAccountInitialType,
            onDismiss = { showAddAccountDialog = false },
            onSaveWithBillingCycle = { name, bankName, accountType, lastFour, balance, creditLimit, linkedBankId, linkedBankName, spendLimit, billingCycleDay ->
                viewModel.saveFinancialAccount(
                    name = name,
                    bankName = bankName,
                    accountType = accountType,
                    lastFourDigits = lastFour,
                    balance = balance,
                    creditLimit = creditLimit,
                    isSharedVisible = true,
                    linkedBankAccountId = linkedBankId,
                    linkedBankAccountName = linkedBankName,
                    monthlySpendLimit = spendLimit,
                    billingCycleDay = billingCycleDay,
                    context = context
                )
                showAddAccountDialog = false
            }
        )
    }

    if (showExportCsvDialog) {
        ExportTransactionsCsvDialog(
            uiState = uiState,
            onDismiss = { showExportCsvDialog = false },
            onSaveCsvToFile = { csvContent, suggestedFileName, count, periodLabel ->
                pendingCsvExport = Triple(csvContent, count, periodLabel)
                showExportCsvDialog = false
                runCatching {
                    createCsvDocumentLauncher.launch(suggestedFileName)
                }.onFailure { err ->
                    pendingCsvExport = null
                    viewModel.notifyCsvExportError(err.localizedMessage ?: "Unable to open file picker.")
                }
            },
            onShareCsv = { csvContent, suggestedFileName, count, periodLabel ->
                showExportCsvDialog = false
                runCatching {
                    val shareIntent = Intent(Intent.ACTION_SEND).apply {
                        type = "text/csv"
                        putExtra(Intent.EXTRA_SUBJECT, suggestedFileName)
                        putExtra(Intent.EXTRA_TEXT, csvContent)
                    }
                    context.startActivity(Intent.createChooser(shareIntent, "Export CSV ($periodLabel)"))
                    viewModel.notifyCsvExportResult(count, periodLabel)
                }.onFailure { err ->
                    viewModel.notifyCsvExportError(err.localizedMessage ?: "Unable to share CSV.")
                }
            }
        )
    }

    if (showFullDataExportDialog) {
        val fullExportSummary = remember(
            uiState.sharedExpenses,
            uiState.personalExpenses,
            uiState.accounts,
            uiState.categoryProgressList,
            uiState.learnedMerchantRules,
            smsSyncPeriodOption,
            smsSyncCustomRange
        ) {
            viewModel.captureFullStoredDataExport(context)
        }
        com.example.ui.screens.FullDataExportDialog(
            summary = fullExportSummary,
            onDismiss = { showFullDataExportDialog = false },
            onSaveFullJsonToFile = {
                val fresh = viewModel.captureFullStoredDataExport(context)
                val suggestedName = com.example.data.export.FullDataExporter.suggestFullJsonFileName()
                val doneMsg = "Saved all data (${fresh.transactionsCount} tx, ${fresh.rawSmsCount} raw SMS, ${fresh.accountsCount} accounts)."
                pendingFullDataJsonExport = fresh.jsonContent to doneMsg
                showFullDataExportDialog = false
                runCatching {
                    createFullDataJsonLauncher.launch(suggestedName)
                }.onFailure { err ->
                    pendingFullDataJsonExport = null
                    viewModel.notifySettingsBackupError(err.localizedMessage ?: "Unable to open file picker.")
                }
            },
            onShareFullJson = {
                val fresh = viewModel.captureFullStoredDataExport(context)
                val suggestedName = com.example.data.export.FullDataExporter.suggestFullJsonFileName()
                showFullDataExportDialog = false
                runCatching {
                    val shareIntent = Intent(Intent.ACTION_SEND).apply {
                        type = "application/json"
                        putExtra(Intent.EXTRA_SUBJECT, suggestedName)
                        putExtra(Intent.EXTRA_TEXT, fresh.jsonContent)
                    }
                    context.startActivity(
                        Intent.createChooser(shareIntent, "Export All Stored Data")
                    )
                    viewModel.notifySettingsBackupResult(
                        "Shared all stored data (${fresh.transactionsCount} tx & ${fresh.rawSmsCount} raw SMS)."
                    )
                }.onFailure { err ->
                    viewModel.notifySettingsBackupError(err.localizedMessage ?: "Unable to share exported data.")
                }
            },
            onSaveAllRawSmsCsvToFile = {
                val fresh = viewModel.captureFullStoredDataExport(context)
                val suggestedName = com.example.data.export.CsvTransactionExporter.suggestRawSmsCsvFileName()
                pendingCsvExport = Triple(fresh.rawSmsCsvContent, fresh.rawSmsCount, "All Raw SMS")
                showFullDataExportDialog = false
                runCatching {
                    createCsvDocumentLauncher.launch(suggestedName)
                }.onFailure { err ->
                    pendingCsvExport = null
                    viewModel.notifyCsvExportError(err.localizedMessage ?: "Unable to open file picker.")
                }
            },
            onShareAllRawSmsCsv = {
                val fresh = viewModel.captureFullStoredDataExport(context)
                val suggestedName = com.example.data.export.CsvTransactionExporter.suggestRawSmsCsvFileName()
                showFullDataExportDialog = false
                runCatching {
                    val shareIntent = Intent(Intent.ACTION_SEND).apply {
                        type = "text/csv"
                        putExtra(Intent.EXTRA_SUBJECT, suggestedName)
                        putExtra(Intent.EXTRA_TEXT, fresh.rawSmsCsvContent)
                    }
                    context.startActivity(
                        Intent.createChooser(shareIntent, "Export All Raw SMS (CSV)")
                    )
                    viewModel.notifySettingsBackupResult("Shared ${fresh.rawSmsCount} stored raw SMS records.")
                }.onFailure { err ->
                    viewModel.notifyCsvExportError(err.localizedMessage ?: "Unable to share raw SMS CSV.")
                }
            }
        )
    }

    if (showSettingsBackupDialog) {
        val (_, backupPayload) = remember(
            uiState.activeCurrencySymbol,
            uiState.learnedMerchantRules,
            uiState.autoLearningSettings,
            smsSyncPeriodOption,
            smsSyncCustomRange
        ) {
            viewModel.captureSettingsAndRulesBackup(context)
        }
        com.example.ui.screens.SettingsAndRulesBackupDialog(
            previewPayload = backupPayload,
            onDismiss = { showSettingsBackupDialog = false },
            onSaveBackupToFile = {
                val (freshJson, freshPayload) = viewModel.captureSettingsAndRulesBackup(context)
                val suggestedName = com.example.data.export.SettingsAndRulesBackupManager.suggestBackupFileName()
                pendingSettingsBackupExport = freshJson to freshPayload.learnedMerchantRules.size
                showSettingsBackupDialog = false
                runCatching {
                    createSettingsBackupLauncher.launch(suggestedName)
                }.onFailure { err ->
                    pendingSettingsBackupExport = null
                    viewModel.notifySettingsBackupError(
                        err.localizedMessage ?: "Unable to open file picker."
                    )
                }
            },
            onShareBackup = {
                val (freshJson, freshPayload) = viewModel.captureSettingsAndRulesBackup(context)
                val suggestedName = com.example.data.export.SettingsAndRulesBackupManager.suggestBackupFileName()
                showSettingsBackupDialog = false
                runCatching {
                    val shareIntent = Intent(Intent.ACTION_SEND).apply {
                        type = "application/json"
                        putExtra(Intent.EXTRA_SUBJECT, suggestedName)
                        putExtra(Intent.EXTRA_TEXT, freshJson)
                    }
                    context.startActivity(
                        Intent.createChooser(shareIntent, "Share Settings & Rules Backup")
                    )
                    viewModel.notifySettingsBackupResult(
                        "Shared settings & ${freshPayload.learnedMerchantRules.size} rules."
                    )
                }.onFailure { err ->
                    viewModel.notifySettingsBackupError(
                        err.localizedMessage ?: "Unable to share settings backup."
                    )
                }
            },
            onImportBackupFromFile = {
                showSettingsBackupDialog = false
                runCatching {
                    openSettingsBackupLauncher.launch(arrayOf("application/json", "text/plain", "*/*"))
                }.onFailure { err ->
                    viewModel.notifySettingsBackupError(
                        err.localizedMessage ?: "Unable to open file selector."
                    )
                }
            }
        )
    }

    if (showTestSmsParserDialog) {
        com.example.ui.screens.TestSmsParserDialog(
            currencySymbol = currency,
            hasReadSmsPermission = hasReadSmsPermission,
            onDiagnoseSms = { sender, body, ts ->
                viewModel.diagnoseTestSms(sender = sender, body = body, timestamp = ts)
            },
            onLoadRecentInboxSms = { onLoaded ->
                viewModel.loadRecentInboxSmsDiagnostics(limit = 50, onResult = onLoaded)
            },
            onImportDiagnosedSms = { report, forceUnique ->
                viewModel.importDiagnosedSms(
                    report = report,
                    forceUniqueSignature = forceUnique,
                    context = context
                )
            },
            onDismiss = { showTestSmsParserDialog = false }
        )
    }

    val importedBackupToConfirm = pendingImportedSettingsBackup
    if (importedBackupToConfirm != null) {
        com.example.ui.screens.ImportSettingsBackupPreviewDialog(
            payload = importedBackupToConfirm,
            onDismiss = { pendingImportedSettingsBackup = null },
            onConfirmImport = { mode ->
                viewModel.importSettingsAndRulesBackup(context, importedBackupToConfirm, mode)
                pendingImportedSettingsBackup = null
            }
        )
    }

    val activeMerchantPrompt = merchantCategoryPrompt
    if (activeMerchantPrompt != null) {
        MerchantCategoryBatchUpdateDialog(
            prompt = activeMerchantPrompt,
            currencySymbol = currency,
            onDismiss = { viewModel.dismissMerchantCategoryBatchPrompt() },
            onConfirm = { selectedIds ->
                viewModel.confirmMerchantCategoryBatchUpdate(selectedIds)
            }
        )
    }

    val updatePromptRelease = appUpdateState.latestRelease
    if (!showSmsSyncScreen && appUpdateState.shouldShowPromptDialog && updatePromptRelease != null) {
        com.example.ui.screens.AppUpdateAvailableDialog(
            updateState = appUpdateState,
            release = updatePromptRelease,
            onDownloadLatestClick = { rel ->
                launchExternalUpdateUrl(rel.preferredDownloadUrl)
                viewModel.dismissUpdatePrompt(context, rel.tagName)
            },
            onOpenReleasePageClick = { rel ->
                launchExternalUpdateUrl(rel.htmlUrl)
                viewModel.dismissUpdatePrompt(context, rel.tagName)
            },
            onDismissLaterClick = { tag ->
                viewModel.dismissUpdatePrompt(context, tag)
            }
        )
    }
}

/**
 * Floating contextual Undo / Status pill hovering right above the docked M3 NavigationBar
 * (inspired by Screenshot 2 & Screenshot 3's floating mini contextual bar).
 */
@Composable
private fun ContextualFloatingStatusPill(
    message: String?,
    isError: Boolean,
    canUndo: Boolean,
    onUndo: () -> Unit,
    onDismiss: () -> Unit,
    modifier: Modifier = Modifier
) {
    val dimens = LocalAppDimens.current
    val performHaptic = rememberAppHapticPerformer()
    AnimatedVisibility(
        visible = message != null,
        enter = slideInVertically(
            spring(dampingRatio = Spring.DampingRatioMediumBouncy, stiffness = Spring.StiffnessMediumLow)
        ) { it / 2 } + fadeIn(),
        exit = slideOutVertically(
            spring(dampingRatio = Spring.DampingRatioNoBouncy, stiffness = Spring.StiffnessMedium)
        ) { it / 2 } + fadeOut()
    ) {
        if (message != null) {
            Surface(
                modifier = modifier
                    .fillMaxWidth()
                    .padding(horizontal = dimens.horizontalPadding, vertical = 6.dp)
                    .testTag("status_banner_surface"),
                shape = RoundedCornerShape(22.dp),
                color = if (isError) {
                    MaterialTheme.colorScheme.errorContainer
                } else {
                    MaterialTheme.colorScheme.tertiaryContainer
                },
                tonalElevation = 4.dp
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text(
                        text = message,
                        style = MaterialTheme.typography.bodySmall,
                        fontWeight = FontWeight.Medium,
                        color = if (isError) {
                            MaterialTheme.colorScheme.onErrorContainer
                        } else {
                            MaterialTheme.colorScheme.onTertiaryContainer
                        },
                        modifier = Modifier.weight(1f)
                    )
                    if (canUndo) {
                        Spacer(modifier = Modifier.width(6.dp))
                        TextButton(
                            onClick = {
                                performHaptic()
                                onUndo()
                            },
                            modifier = Modifier.testTag("undo_swipe_action_button")
                        ) {
                            Text(
                                text = "UNDO",
                                style = MaterialTheme.typography.labelLarge,
                                fontWeight = FontWeight.ExtraBold,
                                color = MaterialTheme.colorScheme.onTertiaryContainer
                            )
                        }
                    }
                    IconButton(
                        onClick = {
                            performHaptic()
                            onDismiss()
                        },
                        modifier = Modifier
                            .size(48.dp)
                            .testTag("dismiss_banner_button")
                    ) {
                        Icon(
                            imageVector = Icons.Filled.Close,
                            contentDescription = "Dismiss",
                            tint = if (isError) {
                                MaterialTheme.colorScheme.onErrorContainer
                            } else {
                                MaterialTheme.colorScheme.onTertiaryContainer
                            },
                            modifier = Modifier.size(20.dp)
                        )
                    }
                }
            }
        }
    }
}

/**
 * Rounded 28dp top-corner docked M3 NavigationBar with stadium active indicator pills,
 * Filled selected icons, Outlined unselected icons, and crisp labels.
 */
@Composable
private fun M3DockedNavigationBar(
    tabs: List<OneFamilyNavTab>,
    selectedTab: OneFamilyNavTab,
    onSelectTab: (OneFamilyNavTab) -> Unit,
    modifier: Modifier = Modifier
) {
    Surface(
        modifier = modifier
            .fillMaxWidth()
            .testTag("floating_bottom_nav_bar"),
        shape = RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp),
        color = MaterialTheme.colorScheme.surfaceContainer,
        tonalElevation = 2.dp
    ) {
        NavigationBar(
            containerColor = Color.Transparent,
            tonalElevation = 0.dp
        ) {
            tabs.forEach { tab ->
                val isSelected = selectedTab == tab
                NavigationBarItem(
                    selected = isSelected,
                    onClick = { onSelectTab(tab) },
                    icon = {
                        Icon(
                            imageVector = if (isSelected) tab.selectedIcon else tab.unselectedIcon,
                            contentDescription = tab.label
                        )
                    },
                    label = {
                        Text(
                            text = tab.label,
                            style = MaterialTheme.typography.labelMedium,
                            fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium
                        )
                    },
                    colors = NavigationBarItemDefaults.colors(
                        selectedIconColor = MaterialTheme.colorScheme.onSecondaryContainer,
                        selectedTextColor = MaterialTheme.colorScheme.onSurface,
                        indicatorColor = MaterialTheme.colorScheme.secondaryContainer,
                        unselectedIconColor = MaterialTheme.colorScheme.onSurfaceVariant,
                        unselectedTextColor = MaterialTheme.colorScheme.onSurfaceVariant
                    ),
                    modifier = Modifier.testTag("nav_tab_${tab.name.lowercase()}")
                )
            }
        }
    }
}

/**
 * Adaptive Material 3 NavigationRail for tablets and unfolded foldables (>= 600.dp).
 */
@Composable
private fun M3DockedNavigationRail(
    tabs: List<OneFamilyNavTab>,
    selectedTab: OneFamilyNavTab,
    showAddButton: Boolean,
    onSelectTab: (OneFamilyNavTab) -> Unit,
    onAddClick: () -> Unit
) {
    NavigationRail(
        containerColor = MaterialTheme.colorScheme.surfaceContainer,
        modifier = Modifier
            .fillMaxHeight()
            .statusBarsPadding()
            .testTag("floating_bottom_nav_bar"),
        header = {
            AnimatedVisibility(visible = showAddButton) {
                FloatingActionButton(
                    onClick = onAddClick,
                    shape = RoundedCornerShape(18.dp),
                    containerColor = MaterialTheme.colorScheme.primaryContainer,
                    contentColor = MaterialTheme.colorScheme.onPrimaryContainer,
                    modifier = Modifier
                        .padding(vertical = 8.dp)
                        .testTag("fab_add_expense")
                ) {
                    Icon(
                        imageVector = Icons.Filled.Add,
                        contentDescription = "Add Receipt"
                    )
                }
            }
        }
    ) {
        Spacer(modifier = Modifier.weight(1f))
        tabs.forEach { tab ->
            val isSelected = selectedTab == tab
            NavigationRailItem(
                selected = isSelected,
                onClick = { onSelectTab(tab) },
                icon = {
                    Icon(
                        imageVector = if (isSelected) tab.selectedIcon else tab.unselectedIcon,
                        contentDescription = tab.label
                    )
                },
                label = {
                    Text(
                        text = tab.label,
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium
                    )
                },
                colors = NavigationRailItemDefaults.colors(
                    selectedIconColor = MaterialTheme.colorScheme.onSecondaryContainer,
                    selectedTextColor = MaterialTheme.colorScheme.onSurface,
                    indicatorColor = MaterialTheme.colorScheme.secondaryContainer,
                    unselectedIconColor = MaterialTheme.colorScheme.onSurfaceVariant,
                    unselectedTextColor = MaterialTheme.colorScheme.onSurfaceVariant
                ),
                modifier = Modifier.testTag("nav_tab_${tab.name.lowercase()}")
            )
        }
        Spacer(modifier = Modifier.weight(1f))
    }
}
