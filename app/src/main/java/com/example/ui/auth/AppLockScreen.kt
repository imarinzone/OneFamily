package com.example.ui.auth

import android.app.Activity
import android.app.KeyguardManager
import android.content.Context
import android.content.Intent
import android.hardware.biometrics.BiometricManager
import android.hardware.biometrics.BiometricPrompt
import android.os.Build
import android.os.CancellationSignal
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AccountBalanceWallet
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Fingerprint
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.outlined.LockOpen
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import com.example.ui.theme.LocalAppDimens
import com.example.ui.theme.rememberAppHapticPerformer

object AppLockHelper {

    fun isDeviceSecure(context: Context): Boolean {
        val keyguardManager = context.getSystemService(Context.KEYGUARD_SERVICE) as? KeyguardManager
        val keyguardSecure = keyguardManager?.isDeviceSecure == true
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
            val biometricManager = context.getSystemService(BiometricManager::class.java)
            if (biometricManager != null) {
                val allowed = BiometricManager.Authenticators.BIOMETRIC_STRONG or
                    BiometricManager.Authenticators.BIOMETRIC_WEAK or
                    BiometricManager.Authenticators.DEVICE_CREDENTIAL
                val status = runCatching { biometricManager.canAuthenticate(allowed) }.getOrNull()
                if (status == BiometricManager.BIOMETRIC_SUCCESS) return true
            }
        }
        return keyguardSecure
    }

    @Suppress("DEPRECATION")
    fun createConfirmCredentialIntent(
        context: Context,
        title: String,
        subtitle: String
    ): Intent? {
        val keyguardManager = context.getSystemService(Context.KEYGUARD_SERVICE) as? KeyguardManager
        return runCatching {
            keyguardManager?.createConfirmDeviceCredentialIntent(title, subtitle)
        }.getOrNull()
    }

    fun canUseBiometricPrompt(context: Context): Boolean {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.Q) return false
        val biometricManager = context.getSystemService(BiometricManager::class.java) ?: return false
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
            val allowed = BiometricManager.Authenticators.BIOMETRIC_STRONG or
                BiometricManager.Authenticators.BIOMETRIC_WEAK or
                BiometricManager.Authenticators.DEVICE_CREDENTIAL
            runCatching { biometricManager.canAuthenticate(allowed) == BiometricManager.BIOMETRIC_SUCCESS }
                .getOrDefault(false)
        } else {
            runCatching { biometricManager.canAuthenticate() == BiometricManager.BIOMETRIC_SUCCESS }
                .getOrDefault(false)
        }
    }

    @Suppress("DEPRECATION")
    fun launchBiometricOrCredentialPrompt(
        context: Context,
        title: String,
        subtitle: String,
        cancellationSignal: CancellationSignal,
        onLaunchKeyguardIntent: (Intent) -> Unit,
        onAuthenticated: () -> Unit,
        onCancelledOrError: (String) -> Unit
    ) {
        if (!isDeviceSecure(context)) {
            onAuthenticated()
            return
        }

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q && canUseBiometricPrompt(context)) {
            val promptAttempt = runCatching {
                val builder = BiometricPrompt.Builder(context)
                    .setTitle(title)
                    .setSubtitle(subtitle)
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
                    builder.setAllowedAuthenticators(
                        BiometricManager.Authenticators.BIOMETRIC_STRONG or
                            BiometricManager.Authenticators.BIOMETRIC_WEAK or
                            BiometricManager.Authenticators.DEVICE_CREDENTIAL
                    )
                } else {
                    builder.setDeviceCredentialAllowed(true)
                }
                val callback = object : BiometricPrompt.AuthenticationCallback() {
                    override fun onAuthenticationSucceeded(result: BiometricPrompt.AuthenticationResult?) {
                        onAuthenticated()
                    }

                    override fun onAuthenticationError(errorCode: Int, errString: CharSequence?) {
                        if (errorCode == BiometricPrompt.BIOMETRIC_ERROR_NO_DEVICE_CREDENTIAL) {
                            onAuthenticated()
                            return
                        }
                        val msg = errString?.toString()?.takeIf { it.isNotBlank() }
                            ?: "Authentication cancelled. Tap below to unlock."
                        onCancelledOrError(msg)
                    }

                    override fun onAuthenticationFailed() {
                        onCancelledOrError("Fingerprint or credential not recognized. Try again.")
                    }
                }
                builder.build().authenticate(
                    cancellationSignal,
                    ContextCompat.getMainExecutor(context),
                    callback
                )
            }
            if (promptAttempt.isSuccess) return
        }

        val confirmIntent = createConfirmCredentialIntent(context, title, subtitle)
        if (confirmIntent != null) {
            onLaunchKeyguardIntent(confirmIntent)
        } else {
            onCancelledOrError("Device screen lock prompt unavailable on this device.")
        }
    }
}

@Composable
fun AppStartupLoadingScreen(
    message: String = "Preparing your ledger...",
    modifier: Modifier = Modifier
) {
    val dimens = LocalAppDimens.current
    Box(
        modifier = modifier
            .fillMaxSize()
            .statusBarsPadding()
            .navigationBarsPadding()
            .padding(horizontal = dimens.horizontalPadding)
            .testTag("app_startup_loading_screen"),
        contentAlignment = Alignment.Center
    ) {
        Card(
            modifier = Modifier
                .widthIn(max = 360.dp)
                .fillMaxWidth(),
            shape = RoundedCornerShape(32.dp),
            colors = CardDefaults.cardColors(
                containerColor = MaterialTheme.colorScheme.surfaceContainerLow
            ),
            elevation = CardDefaults.cardElevation(defaultElevation = 0.dp)
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 28.dp, vertical = 32.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(16.dp)
            ) {
                Surface(
                    shape = RoundedCornerShape(24.dp),
                    color = MaterialTheme.colorScheme.primaryContainer,
                    contentColor = MaterialTheme.colorScheme.onPrimaryContainer,
                    modifier = Modifier.size(68.dp)
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(
                            imageVector = Icons.Filled.AccountBalanceWallet,
                            contentDescription = "One Family",
                            modifier = Modifier.size(34.dp)
                        )
                    }
                }

                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Text(
                        text = "One Family",
                        style = MaterialTheme.typography.headlineSmall,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    Text(
                        text = message,
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        textAlign = TextAlign.Center
                    )
                }

                CircularProgressIndicator(
                    modifier = Modifier
                        .size(28.dp)
                        .testTag("app_startup_loading_spinner"),
                    strokeWidth = 3.dp,
                    color = MaterialTheme.colorScheme.primary
                )
            }
        }
    }
}

@Composable
fun AppLockScreen(
    userDisplayName: String,
    isBackgroundDataReady: Boolean,
    onUnlocked: () -> Unit,
    onSignOutClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val dimens = LocalAppDimens.current
    val performHaptic = rememberAppHapticPerformer()
    val isRobolectric = remember {
        Build.FINGERPRINT.equals("robolectric", ignoreCase = true)
    }
    val deviceSecure = remember(context) { AppLockHelper.isDeviceSecure(context) }

    var authError by remember { mutableStateOf<String?>(null) }
    var isAuthenticating by remember { mutableStateOf(false) }
    val activeCancellationSignal = remember { mutableStateOf<CancellationSignal?>(null) }

    DisposableEffect(Unit) {
        onDispose {
            runCatching { activeCancellationSignal.value?.cancel() }
        }
    }

    val confirmCredentialLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.StartActivityForResult()
    ) { result ->
        isAuthenticating = false
        if (result.resultCode == Activity.RESULT_OK) {
            authError = null
            onUnlocked()
        } else {
            authError = "Device PIN or pattern verification was cancelled."
        }
    }

    val triggerUnlock: () -> Unit = {
        if (!deviceSecure) {
            authError = null
            onUnlocked()
        } else {
            authError = null
            isAuthenticating = true
            runCatching { activeCancellationSignal.value?.cancel() }
            val signal = CancellationSignal()
            activeCancellationSignal.value = signal
            AppLockHelper.launchBiometricOrCredentialPrompt(
                context = context,
                title = "Unlock One Family",
                subtitle = "Confirm with your fingerprint or device PIN",
                cancellationSignal = signal,
                onLaunchKeyguardIntent = { intent ->
                    runCatching { confirmCredentialLauncher.launch(intent) }
                        .onFailure {
                            isAuthenticating = false
                            authError = "Unable to open device lock screen."
                        }
                },
                onAuthenticated = {
                    isAuthenticating = false
                    authError = null
                    onUnlocked()
                },
                onCancelledOrError = { errMsg ->
                    isAuthenticating = false
                    authError = errMsg
                }
            )
        }
    }

    LaunchedEffect(Unit) {
        if (!isRobolectric) {
            if (!deviceSecure) {
                onUnlocked()
            } else {
                triggerUnlock()
            }
        }
    }

    Box(
        modifier = modifier
            .fillMaxSize()
            .statusBarsPadding()
            .navigationBarsPadding()
            .padding(horizontal = dimens.horizontalPadding)
            .testTag("app_lock_screen"),
        contentAlignment = Alignment.Center
    ) {
        Card(
            modifier = Modifier
                .widthIn(max = 420.dp)
                .fillMaxWidth(),
            shape = RoundedCornerShape(32.dp),
            colors = CardDefaults.cardColors(
                containerColor = MaterialTheme.colorScheme.surfaceContainerLow
            ),
            elevation = CardDefaults.cardElevation(defaultElevation = 0.dp)
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 24.dp, vertical = 28.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(16.dp)
            ) {
                Surface(
                    shape = CircleShape,
                    color = MaterialTheme.colorScheme.primaryContainer,
                    contentColor = MaterialTheme.colorScheme.onPrimaryContainer,
                    modifier = Modifier.size(72.dp)
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(
                            imageVector = if (deviceSecure) Icons.Filled.Fingerprint else Icons.Filled.Lock,
                            contentDescription = "App Lock",
                            modifier = Modifier.size(38.dp)
                        )
                    }
                }

                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Text(
                        text = "One Family is Locked",
                        style = MaterialTheme.typography.headlineSmall,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.onSurface,
                        textAlign = TextAlign.Center
                    )
                    Text(
                        text = if (userDisplayName.isNotBlank()) {
                            "Use fingerprint or device PIN to open $userDisplayName's ledger"
                        } else {
                            "Use fingerprint or device PIN to continue"
                        },
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        textAlign = TextAlign.Center
                    )
                }

                Surface(
                    shape = RoundedCornerShape(50),
                    color = if (isBackgroundDataReady) {
                        MaterialTheme.colorScheme.secondaryContainer
                    } else {
                        MaterialTheme.colorScheme.surfaceContainerHigh
                    },
                    modifier = Modifier.testTag("app_lock_background_status_pill")
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 14.dp, vertical = 8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        if (isBackgroundDataReady) {
                            Icon(
                                imageVector = Icons.Filled.CheckCircle,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.size(16.dp)
                            )
                            Text(
                                text = "Data ready in background",
                                style = MaterialTheme.typography.labelMedium,
                                fontWeight = FontWeight.SemiBold,
                                color = MaterialTheme.colorScheme.onSecondaryContainer,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        } else {
                            CircularProgressIndicator(
                                modifier = Modifier.size(14.dp),
                                strokeWidth = 2.dp,
                                color = MaterialTheme.colorScheme.primary
                            )
                            Text(
                                text = "Loading your accounts in background...",
                                style = MaterialTheme.typography.labelMedium,
                                fontWeight = FontWeight.Medium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                }

                AnimatedVisibility(
                    visible = !authError.isNullOrBlank(),
                    enter = fadeIn(),
                    exit = fadeOut()
                ) {
                    Text(
                        text = authError.orEmpty(),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.error,
                        textAlign = TextAlign.Center,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("app_lock_error_text")
                    )
                }

                Button(
                    onClick = {
                        performHaptic()
                        triggerUnlock()
                    },
                    enabled = !isAuthenticating,
                    shape = RoundedCornerShape(18.dp),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = MaterialTheme.colorScheme.primary,
                        contentColor = MaterialTheme.colorScheme.onPrimary
                    ),
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = 52.dp)
                        .testTag("unlock_app_button")
                ) {
                    Icon(
                        imageVector = if (deviceSecure) Icons.Filled.Fingerprint else Icons.Outlined.LockOpen,
                        contentDescription = null,
                        modifier = Modifier.size(20.dp)
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        text = when {
                            isAuthenticating -> "Waiting for verification..."
                            !deviceSecure -> "Continue to App"
                            else -> "Unlock with Fingerprint or PIN"
                        },
                        style = MaterialTheme.typography.labelLarge,
                        fontWeight = FontWeight.SemiBold
                    )
                }

                TextButton(
                    onClick = {
                        performHaptic()
                        onSignOutClick()
                    },
                    modifier = Modifier
                        .heightIn(min = 48.dp)
                        .testTag("app_lock_sign_out_button")
                ) {
                    Text("Sign out or switch account")
                }
            }
        }
    }
}
