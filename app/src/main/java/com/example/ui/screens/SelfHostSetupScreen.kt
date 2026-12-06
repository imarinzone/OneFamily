package com.example.ui.screens

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Cloud
import androidx.compose.material.icons.filled.CloudDone
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.ErrorOutline
import androidx.compose.material.icons.filled.Fingerprint
import androidx.compose.material.icons.filled.RestartAlt
import androidx.compose.material.icons.filled.UploadFile
import androidx.compose.material.icons.filled.VerifiedUser
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.R
import com.example.data.selfhost.AppSignatureInspector
import com.example.data.selfhost.FirebaseBackendMode
import com.example.data.selfhost.GoogleServicesJsonParser
import com.example.data.selfhost.SelfHostConnectionTestResult
import com.example.data.selfhost.SelfHostFirebaseConfig
import com.example.data.selfhost.SelfHostFirebaseProvider
import com.example.ui.components.SquircleIconBadge
import com.example.ui.theme.ReceiptMonoFontFamily
import com.example.ui.theme.rememberAppHapticPerformer
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SelfHostSetupScreen(
    onBack: () -> Unit,
    onBackendSwitched: (String) -> Unit
) {
    BackHandler(onBack = onBack)

    val context = LocalContext.current
    val coroutineScope = rememberCoroutineScope()
    val snackbarHostState = remember { SnackbarHostState() }
    val performHaptic = rememberAppHapticPerformer()

    val backendState by SelfHostFirebaseProvider.backendState.collectAsStateWithLifecycle()
    val signingInfo = remember(context) { AppSignatureInspector.getSigningInfo(context) }
    val initialSaved = remember(context) { SelfHostFirebaseProvider.getSavedCustomConfig(context) }

    var projectId by rememberSaveable { mutableStateOf(initialSaved.projectId) }
    var applicationId by rememberSaveable { mutableStateOf(initialSaved.applicationId) }
    var apiKey by rememberSaveable { mutableStateOf(initialSaved.apiKey) }
    var webClientId by rememberSaveable { mutableStateOf(initialSaved.webClientId) }
    var firestoreDatabaseId by rememberSaveable { mutableStateOf(initialSaved.firestoreDatabaseId) }
    var storageBucket by rememberSaveable { mutableStateOf(initialSaved.storageBucket) }

    var importWarnings by remember { mutableStateOf<List<String>>(emptyList()) }
    var importError by remember { mutableStateOf<String?>(null) }
    var isTestingConnection by remember { mutableStateOf(false) }
    var testResult by remember { mutableStateOf<SelfHostConnectionTestResult?>(null) }
    var showResetConfirmDialog by rememberSaveable { mutableStateOf(false) }

    val candidateConfig = SelfHostFirebaseConfig(
        enabled = true,
        projectId = projectId,
        applicationId = applicationId,
        apiKey = apiKey,
        webClientId = webClientId,
        firestoreDatabaseId = firestoreDatabaseId,
        storageBucket = storageBucket
    )

    val copyToClipboard: (String, String) -> Unit = { label, value ->
        performHaptic()
        val clipboard = context.getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager
        clipboard?.setPrimaryClip(ClipData.newPlainText(label, value))
        coroutineScope.launch {
            snackbarHostState.showSnackbar("Copied $label to clipboard")
        }
    }

    val jsonPickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri ->
        if (uri == null) return@rememberLauncherForActivityResult
        coroutineScope.launch {
            importError = null
            importWarnings = emptyList()
            testResult = null
            val rawJson = withContext(Dispatchers.IO) {
                runCatching {
                    context.contentResolver.openInputStream(uri)?.bufferedReader()?.use { it.readText() }
                        ?: error("Could not read the selected file.")
                }
            }
            rawJson.onFailure { err ->
                importError = err.localizedMessage ?: "Failed to read google-services.json."
            }.onSuccess { content ->
                GoogleServicesJsonParser.parse(
                    rawJson = content,
                    expectedPackageName = signingInfo.packageName,
                    existingDatabaseId = firestoreDatabaseId
                ).onSuccess { parsed ->
                    projectId = parsed.config.projectId
                    applicationId = parsed.config.applicationId
                    apiKey = parsed.config.apiKey
                    if (parsed.config.webClientId.isNotBlank()) {
                        webClientId = parsed.config.webClientId
                    }
                    storageBucket = parsed.config.storageBucket
                    importWarnings = parsed.warnings
                    snackbarHostState.showSnackbar(
                        "Imported Firebase project '${parsed.config.projectId}'. Enter your named Firestore database ID below."
                    )
                }.onFailure { err ->
                    importError = err.localizedMessage ?: "Could not parse google-services.json."
                }
            }
        }
    }

    if (showResetConfirmDialog) {
        AlertDialog(
            onDismissRequest = { showResetConfirmDialog = false },
            icon = {
                Icon(
                    imageVector = Icons.Default.RestartAlt,
                    contentDescription = "Reset Firebase Backend",
                    tint = MaterialTheme.colorScheme.error
                )
            },
            title = { Text("Reset to Default Firebase?", fontWeight = FontWeight.Bold) },
            text = {
                Text(
                    "This removes your custom in-app Firebase configuration and signs out of your current session so you can reconnect to the compiled default backend (or continue using Offline Local Mode)."
                )
            },
            confirmButton = {
                Button(
                    onClick = {
                        performHaptic()
                        showResetConfirmDialog = false
                        val restored = SelfHostFirebaseProvider.resetToDefault(context)
                        onBackendSwitched(
                            "Switched back to default backend (${restored.projectId.ifBlank { "default" }})"
                        )
                    },
                    colors = ButtonDefaults.buttonColors(
                        containerColor = MaterialTheme.colorScheme.error,
                        contentColor = MaterialTheme.colorScheme.onError
                    ),
                    modifier = Modifier.testTag("confirm_reset_self_host_button")
                ) {
                    Text("Reset", fontWeight = FontWeight.Bold)
                }
            },
            dismissButton = {
                TextButton(
                    onClick = { showResetConfirmDialog = false },
                    modifier = Modifier.testTag("cancel_reset_self_host_button")
                ) {
                    Text("Cancel")
                }
            },
            shape = RoundedCornerShape(28.dp)
        )
    }

    Scaffold(
        contentWindowInsets = WindowInsets.safeDrawing,
        containerColor = Color.Transparent,
        snackbarHost = { SnackbarHost(hostState = snackbarHostState) },
        topBar = {
            TopAppBar(
                title = {
                    Column {
                        Text(
                            text = stringResource(R.string.self_host_title),
                            style = MaterialTheme.typography.titleLarge,
                            fontWeight = FontWeight.Bold
                        )
                        Text(
                            text = "Bring Your Own Firebase Project",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                },
                navigationIcon = {
                    IconButton(
                        onClick = {
                            performHaptic()
                            onBack()
                        },
                        modifier = Modifier
                            .size(48.dp)
                            .testTag("self_host_back_button")
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                            contentDescription = "Back"
                        )
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = Color.Transparent
                )
            )
        }
    ) { innerPadding ->
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .navigationBarsPadding()
                .testTag("self_host_setup_list"),
            contentPadding = PaddingValues(horizontal = 16.dp, vertical = 10.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            // Active Backend Status Card
            item {
                val isCustomActive = backendState.isSelfHosted
                val cardBg = if (isCustomActive) {
                    MaterialTheme.colorScheme.primaryContainer
                } else {
                    MaterialTheme.colorScheme.surfaceContainerLow
                }
                val contentTint = if (isCustomActive) {
                    MaterialTheme.colorScheme.onPrimaryContainer
                } else {
                    MaterialTheme.colorScheme.onSurface
                }
                val modeBadge = when (backendState.mode) {
                    FirebaseBackendMode.IN_APP_CUSTOM -> "In-App Self-Hosted"
                    FirebaseBackendMode.BUILD_TIME_CUSTOM -> "Repo Self-Hosted Build"
                    FirebaseBackendMode.DEFAULT_BUNDLED -> "Default Cloud Backend"
                }

                Card(
                    modifier = Modifier
                        .fillMaxWidth()
                        .widthIn(max = 600.dp)
                        .testTag("self_host_status_card"),
                    shape = RoundedCornerShape(24.dp),
                    colors = CardDefaults.cardColors(containerColor = cardBg),
                    elevation = CardDefaults.cardElevation(defaultElevation = 0.dp)
                ) {
                    Column(
                        modifier = Modifier.padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            SquircleIconBadge(
                                icon = if (isCustomActive) Icons.Default.CloudDone else Icons.Default.Cloud,
                                tint = if (isCustomActive) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.primary,
                                containerColor = if (isCustomActive) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.primaryContainer,
                                contentDescription = modeBadge
                            )
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = modeBadge,
                                    style = MaterialTheme.typography.titleMedium,
                                    fontWeight = FontWeight.Bold,
                                    color = contentTint
                                )
                                Text(
                                    text = "Project: ${backendState.projectId.ifBlank { "Not configured" }}",
                                    style = MaterialTheme.typography.bodySmall.copy(fontFamily = ReceiptMonoFontFamily),
                                    color = contentTint.copy(alpha = 0.85f),
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                Text(
                                    text = "Firestore DB: ${backendState.firestoreDatabaseId.ifBlank { "Not configured" }}",
                                    style = MaterialTheme.typography.bodySmall.copy(fontFamily = ReceiptMonoFontFamily),
                                    color = contentTint.copy(alpha = 0.85f),
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }
                    }
                }
            }

            // Step 1: App Identity & Signing Fingerprints
            item {
                Card(
                    modifier = Modifier
                        .fillMaxWidth()
                        .widthIn(max = 600.dp)
                        .testTag("self_host_signing_info_card"),
                    shape = RoundedCornerShape(24.dp),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLow),
                    elevation = CardDefaults.cardElevation(defaultElevation = 0.dp)
                ) {
                    Column(
                        modifier = Modifier.padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            SquircleIconBadge(
                                icon = Icons.Default.Fingerprint,
                                tint = MaterialTheme.colorScheme.secondary,
                                containerColor = MaterialTheme.colorScheme.secondaryContainer,
                                contentDescription = "App Signing Fingerprints"
                            )
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = "1. Register APK in Firebase Console",
                                    style = MaterialTheme.typography.titleSmall,
                                    fontWeight = FontWeight.Bold
                                )
                                Text(
                                    text = "Add this Package Name and SHA-1 in Firebase Console → Project Settings → Android App, enable Google Sign-In, then download google-services.json.",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }

                        CopyableIdentityRow(
                            label = "Package Name",
                            value = signingInfo.packageName,
                            testTag = "copy_package_name_button",
                            onCopy = { copyToClipboard("Package Name", signingInfo.packageName) }
                        )
                        CopyableIdentityRow(
                            label = "SHA-1 Fingerprint (Required for Google Sign-In)",
                            value = signingInfo.sha1,
                            testTag = "copy_sha1_button",
                            onCopy = { copyToClipboard("SHA-1", signingInfo.sha1) }
                        )
                        CopyableIdentityRow(
                            label = "SHA-256 Fingerprint",
                            value = signingInfo.sha256,
                            testTag = "copy_sha256_button",
                            onCopy = { copyToClipboard("SHA-256", signingInfo.sha256) }
                        )
                    }
                }
            }

            // Step 2: Import google-services.json
            item {
                Card(
                    modifier = Modifier
                        .fillMaxWidth()
                        .widthIn(max = 600.dp)
                        .testTag("self_host_import_card"),
                    shape = RoundedCornerShape(24.dp),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLow),
                    elevation = CardDefaults.cardElevation(defaultElevation = 0.dp)
                ) {
                    Column(
                        modifier = Modifier.padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Text(
                            text = "2. Import google-services.json",
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.Bold
                        )
                        Text(
                            text = "Automatically fills your Project ID, Android App ID, API Key, and Google OAuth Web Client ID.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )

                        FilledTonalButton(
                            onClick = {
                                performHaptic()
                                jsonPickerLauncher.launch(arrayOf("application/json", "text/plain", "*/*"))
                            },
                            shape = RoundedCornerShape(16.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(48.dp)
                                .testTag("import_google_services_json_button")
                        ) {
                            Icon(
                                imageVector = Icons.Default.UploadFile,
                                contentDescription = null,
                                modifier = Modifier.size(18.dp)
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(
                                text = stringResource(R.string.self_host_import_json),
                                fontWeight = FontWeight.SemiBold
                            )
                        }

                        AnimatedVisibility(visible = importError != null) {
                            Surface(
                                color = MaterialTheme.colorScheme.errorContainer,
                                shape = RoundedCornerShape(14.dp),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Row(
                                    modifier = Modifier.padding(12.dp),
                                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                                    verticalAlignment = Alignment.Top
                                ) {
                                    Icon(
                                        imageVector = Icons.Default.ErrorOutline,
                                        contentDescription = "Import Error",
                                        tint = MaterialTheme.colorScheme.onErrorContainer,
                                        modifier = Modifier.size(18.dp)
                                    )
                                    Text(
                                        text = importError.orEmpty(),
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onErrorContainer
                                    )
                                }
                            }
                        }

                        AnimatedVisibility(visible = importWarnings.isNotEmpty()) {
                            Surface(
                                color = MaterialTheme.colorScheme.tertiaryContainer,
                                shape = RoundedCornerShape(14.dp),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Column(
                                    modifier = Modifier.padding(12.dp),
                                    verticalArrangement = Arrangement.spacedBy(6.dp)
                                ) {
                                    importWarnings.forEach { warning ->
                                        Row(
                                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                                            verticalAlignment = Alignment.Top
                                        ) {
                                            Icon(
                                                imageVector = Icons.Default.Warning,
                                                contentDescription = "Configuration Warning",
                                                tint = MaterialTheme.colorScheme.onTertiaryContainer,
                                                modifier = Modifier.size(18.dp)
                                            )
                                            Text(
                                                text = warning,
                                                style = MaterialTheme.typography.bodySmall,
                                                color = MaterialTheme.colorScheme.onTertiaryContainer
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }

            // Step 3: Custom Named Database & Firebase Fields
            item {
                Card(
                    modifier = Modifier
                        .fillMaxWidth()
                        .widthIn(max = 600.dp)
                        .testTag("self_host_form_card"),
                    shape = RoundedCornerShape(24.dp),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLow),
                    elevation = CardDefaults.cardElevation(defaultElevation = 0.dp)
                ) {
                    Column(
                        modifier = Modifier.padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Text(
                            text = "3. Named Firestore Database & Credentials",
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.Bold
                        )
                        Text(
                            text = "Enter the custom named Firestore Database ID you created in Firebase Console (and deployed firestore.rules to).",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )

                        OutlinedTextField(
                            value = firestoreDatabaseId,
                            onValueChange = {
                                firestoreDatabaseId = it.trim()
                                testResult = null
                            },
                            label = { Text("Custom Named Firestore Database ID *") },
                            placeholder = { Text("e.g. onefamily-prod") },
                            singleLine = true,
                            shape = RoundedCornerShape(16.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("self_host_database_id_input")
                        )

                        OutlinedTextField(
                            value = projectId,
                            onValueChange = {
                                projectId = it.trim()
                                testResult = null
                            },
                            label = { Text("Firebase Project ID *") },
                            placeholder = { Text("e.g. my-family-finance") },
                            singleLine = true,
                            shape = RoundedCornerShape(16.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("self_host_project_id_input")
                        )

                        OutlinedTextField(
                            value = applicationId,
                            onValueChange = {
                                applicationId = it.trim()
                                testResult = null
                            },
                            label = { Text("Android App ID (mobilesdk_app_id) *") },
                            placeholder = { Text("1:1234567890:android:abcdef123456") },
                            singleLine = true,
                            shape = RoundedCornerShape(16.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("self_host_app_id_input")
                        )

                        OutlinedTextField(
                            value = apiKey,
                            onValueChange = {
                                apiKey = it.trim()
                                testResult = null
                            },
                            label = { Text("Firebase API Key *") },
                            placeholder = { Text("AIzaSy...") },
                            singleLine = true,
                            shape = RoundedCornerShape(16.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("self_host_api_key_input")
                        )

                        OutlinedTextField(
                            value = webClientId,
                            onValueChange = {
                                webClientId = it.trim()
                                testResult = null
                            },
                            label = { Text("Google OAuth Web Client ID (type 3) *") },
                            placeholder = { Text("123456-abc.apps.googleusercontent.com") },
                            singleLine = true,
                            shape = RoundedCornerShape(16.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("self_host_web_client_id_input")
                        )
                    }
                }
            }

            // Step 4: Verify, Save & Reset
            item {
                Card(
                    modifier = Modifier
                        .fillMaxWidth()
                        .widthIn(max = 600.dp)
                        .testTag("self_host_actions_card"),
                    shape = RoundedCornerShape(24.dp),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLow),
                    elevation = CardDefaults.cardElevation(defaultElevation = 0.dp)
                ) {
                    Column(
                        modifier = Modifier.padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        AnimatedVisibility(visible = testResult != null) {
                            val result = testResult
                            if (result != null) {
                                val bg = if (result.success) {
                                    MaterialTheme.colorScheme.secondaryContainer
                                } else {
                                    MaterialTheme.colorScheme.errorContainer
                                }
                                val fg = if (result.success) {
                                    MaterialTheme.colorScheme.onSecondaryContainer
                                } else {
                                    MaterialTheme.colorScheme.onErrorContainer
                                }
                                Surface(
                                    color = bg,
                                    shape = RoundedCornerShape(16.dp),
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .testTag("self_host_test_result_banner")
                                ) {
                                    Column(
                                        modifier = Modifier.padding(12.dp),
                                        verticalArrangement = Arrangement.spacedBy(4.dp)
                                    ) {
                                        Row(
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                                        ) {
                                            Icon(
                                                imageVector = if (result.success) Icons.Default.CheckCircle else Icons.Default.ErrorOutline,
                                                contentDescription = result.title,
                                                tint = fg,
                                                modifier = Modifier.size(18.dp)
                                            )
                                            Text(
                                                text = result.title,
                                                style = MaterialTheme.typography.titleSmall,
                                                fontWeight = FontWeight.Bold,
                                                color = fg
                                            )
                                        }
                                        Text(
                                            text = result.message,
                                            style = MaterialTheme.typography.bodySmall,
                                            color = fg
                                        )
                                        if (!result.warning.isNullOrBlank()) {
                                            Text(
                                                text = result.warning,
                                                style = MaterialTheme.typography.bodySmall,
                                                fontWeight = FontWeight.SemiBold,
                                                color = fg
                                            )
                                        }
                                    }
                                }
                            }
                        }

                        FilledTonalButton(
                            onClick = {
                                performHaptic()
                                isTestingConnection = true
                                testResult = null
                                coroutineScope.launch {
                                    testResult = SelfHostFirebaseProvider.testConfiguration(context, candidateConfig)
                                    isTestingConnection = false
                                }
                            },
                            enabled = !isTestingConnection,
                            shape = RoundedCornerShape(16.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(48.dp)
                                .testTag("self_host_test_connection_button")
                        ) {
                            if (isTestingConnection) {
                                CircularProgressIndicator(
                                    modifier = Modifier.size(18.dp),
                                    strokeWidth = 2.dp
                                )
                                Spacer(modifier = Modifier.width(8.dp))
                                Text("Testing Firebase Connection...")
                            } else {
                                Icon(
                                    imageVector = Icons.Default.VerifiedUser,
                                    contentDescription = null,
                                    modifier = Modifier.size(18.dp)
                                )
                                Spacer(modifier = Modifier.width(8.dp))
                                Text(
                                    text = stringResource(R.string.self_host_test_connection),
                                    fontWeight = FontWeight.SemiBold
                                )
                            }
                        }

                        Button(
                            onClick = {
                                performHaptic()
                                val saveResult = SelfHostFirebaseProvider.saveCustomConfig(context, candidateConfig)
                                saveResult.onSuccess { active ->
                                    onBackendSwitched(
                                        "Switched to self-hosted Firebase '${active.projectId}' (${active.firestoreDatabaseId}). Sign in with Google to sync."
                                    )
                                }.onFailure { err ->
                                    testResult = SelfHostConnectionTestResult(
                                        success = false,
                                        title = "Cannot Save Configuration",
                                        message = err.localizedMessage ?: "Please fill in all required Firebase fields."
                                    )
                                }
                            },
                            enabled = !isTestingConnection,
                            shape = RoundedCornerShape(16.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(52.dp)
                                .testTag("self_host_save_switch_button")
                        ) {
                            Text(
                                text = stringResource(R.string.self_host_save_and_switch),
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.Bold
                            )
                        }

                        if (backendState.mode == FirebaseBackendMode.IN_APP_CUSTOM) {
                            OutlinedButton(
                                onClick = {
                                    performHaptic()
                                    showResetConfirmDialog = true
                                },
                                shape = RoundedCornerShape(16.dp),
                                border = BorderStroke(1.dp, MaterialTheme.colorScheme.error.copy(alpha = 0.55f)),
                                colors = ButtonDefaults.outlinedButtonColors(
                                    contentColor = MaterialTheme.colorScheme.error
                                ),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(48.dp)
                                    .testTag("self_host_reset_default_button")
                            ) {
                                Icon(
                                    imageVector = Icons.Default.RestartAlt,
                                    contentDescription = null,
                                    modifier = Modifier.size(18.dp)
                                )
                                Spacer(modifier = Modifier.width(8.dp))
                                Text(
                                    text = stringResource(R.string.self_host_reset_default),
                                    fontWeight = FontWeight.SemiBold
                                )
                            }
                        }
                    }
                }
            }

            item { Spacer(modifier = Modifier.height(16.dp)) }
        }
    }
}

@Composable
private fun CopyableIdentityRow(
    label: String,
    value: String,
    testTag: String,
    onCopy: () -> Unit
) {
    Surface(
        shape = RoundedCornerShape(14.dp),
        color = MaterialTheme.colorScheme.surfaceContainerHigh,
        modifier = Modifier.fillMaxWidth()
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(start = 12.dp, top = 8.dp, bottom = 8.dp, end = 4.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = label,
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Text(
                    text = value,
                    style = MaterialTheme.typography.bodySmall.copy(fontFamily = ReceiptMonoFontFamily),
                    fontWeight = FontWeight.SemiBold,
                    color = MaterialTheme.colorScheme.onSurface
                )
            }
            IconButton(
                onClick = onCopy,
                modifier = Modifier
                    .size(48.dp)
                    .testTag(testTag)
            ) {
                Icon(
                    imageVector = Icons.Default.ContentCopy,
                    contentDescription = "Copy $label",
                    tint = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.size(18.dp)
                )
            }
        }
    }
}
