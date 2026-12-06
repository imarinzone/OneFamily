package com.example.data.selfhost

import android.content.Context
import android.util.Log
import com.example.BuildConfig
import com.example.R
import com.google.firebase.FirebaseApp
import com.google.firebase.FirebaseOptions
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.FirebaseFirestoreException
import com.google.firebase.firestore.Source
import java.util.concurrent.atomic.AtomicLong
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.tasks.await
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeout

/**
 * Centralized provider that resolves the active [FirebaseApp], [FirebaseAuth],
 * named [FirebaseFirestore] database, and Google Sign-In Web Client ID.
 *
 * Resolution priority:
 * 1. In-App Runtime Self-Host Config (saved via Settings or Sign-In screen) -> named FirebaseApp
 * 2. Build-Time Repo Self-Host Config (`google-services.json` + `BuildConfig.FIRESTORE_DATABASE_ID`)
 * 3. Bundled AI Studio Default (`google-services.json` + `R.string.firestore_database_id`)
 */
object SelfHostFirebaseProvider {
    private const val TAG = "SelfHostFirebase"
    private const val CUSTOM_FIREBASE_APP_NAME = "one_family_self_host_custom"
    private const val PROBE_FIREBASE_APP_NAME = "one_family_self_host_probe"

    private val lock = Any()
    private val generationCounter = AtomicLong(0L)

    @Volatile
    private var appContext: Context? = null

    @Volatile
    private var cachedCustomConfig: SelfHostFirebaseConfig = SelfHostFirebaseConfig()

    private val _backendState = MutableStateFlow(
        ActiveFirebaseBackend(
            mode = FirebaseBackendMode.DEFAULT_BUNDLED,
            projectId = "",
            firestoreDatabaseId = "",
            webClientId = "",
            generation = 0L
        )
    )
    val backendState: StateFlow<ActiveFirebaseBackend> = _backendState.asStateFlow()

    fun ensureInitialized(context: Context) {
        val ctx = context.applicationContext
        synchronized(lock) {
            if (appContext == null) {
                appContext = ctx
                cachedCustomConfig = SelfHostConfigStore.load(ctx)
                _backendState.value = buildActiveBackendSnapshot(ctx, cachedCustomConfig, generationCounter.get())
            }
        }
    }

    fun getSavedCustomConfig(context: Context): SelfHostFirebaseConfig {
        ensureInitialized(context)
        return cachedCustomConfig
    }

    fun getCompiledFirestoreDatabaseId(context: Context): String {
        val buildOverride = BuildConfig.FIRESTORE_DATABASE_ID.trim()
        if (buildOverride.isNotBlank()) return buildOverride
        return runCatching { context.applicationContext.getString(R.string.firestore_database_id).trim() }
            .getOrDefault("")
    }

    fun getCompiledWebClientId(context: Context): String {
        return runCatching { context.applicationContext.getString(R.string.default_web_client_id).trim() }
            .getOrDefault("")
    }

    fun getCompiledProjectId(context: Context): String {
        return runCatching {
            val defaultApp = FirebaseApp.getApps(context.applicationContext)
                .firstOrNull { it.name == FirebaseApp.DEFAULT_APP_NAME }
                ?: FirebaseApp.getInstance()
            defaultApp.options.projectId.orEmpty()
        }.getOrDefault("")
    }

    fun getActiveFirestoreDatabaseId(context: Context): String {
        ensureInitialized(context)
        val custom = cachedCustomConfig
        if (custom.enabled && custom.isComplete()) {
            return custom.firestoreDatabaseId
        }
        return getCompiledFirestoreDatabaseId(context)
    }

    fun getWebClientId(context: Context): String? {
        ensureInitialized(context)
        val custom = cachedCustomConfig
        if (custom.enabled && custom.webClientId.isNotBlank()) {
            return custom.webClientId
        }
        return getCompiledWebClientId(context).takeIf { it.isNotBlank() }
    }

    fun getActiveFirebaseApp(context: Context): FirebaseApp {
        ensureInitialized(context)
        val ctx = context.applicationContext
        val custom = cachedCustomConfig
        if (custom.enabled && custom.isComplete()) {
            return getOrCreateCustomFirebaseApp(ctx, custom)
        }
        return FirebaseApp.getInstance()
    }

    fun getAuth(context: Context? = null): FirebaseAuth {
        val resolvedContext = context?.applicationContext ?: appContext
        if (resolvedContext != null) {
            return FirebaseAuth.getInstance(getActiveFirebaseApp(resolvedContext))
        }
        return FirebaseAuth.getInstance()
    }

    fun getFirestore(context: Context): FirebaseFirestore {
        val app = getActiveFirebaseApp(context)
        val dbId = getActiveFirestoreDatabaseId(context)
        require(dbId.isNotBlank()) {
            "Firestore named database ID is blank. Configure FIRESTORE_DATABASE_ID or enter it in Self-Host Setup."
        }
        return FirebaseFirestore.getInstance(app, dbId)
    }

    fun validateConfig(config: SelfHostFirebaseConfig): List<String> {
        val clean = config.normalized()
        val errors = mutableListOf<String>()
        if (clean.projectId.isBlank()) {
            errors += "Firebase Project ID is required."
        } else if (!clean.projectId.matches(Regex("^[a-z0-9-]+$"))) {
            errors += "Project ID should contain only lowercase letters, numbers, and hyphens."
        }
        if (clean.applicationId.isBlank()) {
            errors += "Firebase Android App ID (mobilesdk_app_id) is required."
        } else if (!clean.applicationId.contains(":android:")) {
            errors += "Android App ID usually looks like 1:1234567890:android:abcdef123456."
        }
        if (clean.apiKey.isBlank()) {
            errors += "Firebase API Key is required."
        }
        if (clean.webClientId.isBlank()) {
            errors += "Google OAuth Web Client ID (client_type: 3) is required for Google Sign-In."
        } else if (!clean.webClientId.endsWith(".apps.googleusercontent.com")) {
            errors += "Web Client ID should end with .apps.googleusercontent.com."
        }
        if (clean.firestoreDatabaseId.isBlank()) {
            errors += "Custom Named Firestore Database ID is required."
        } else if (clean.firestoreDatabaseId.equals("(default)", ignoreCase = true)) {
            errors += "Please enter your custom named Firestore Database ID (for example: onefamily-prod)."
        } else if (!clean.firestoreDatabaseId.matches(Regex("^[a-z0-9][a-z0-9-]{2,62}[a-z0-9]$"))) {
            errors += "Firestore Database ID must be 4–64 chars using lowercase letters, numbers, and hyphens."
        }
        return errors
    }

    fun saveCustomConfig(context: Context, rawConfig: SelfHostFirebaseConfig): Result<ActiveFirebaseBackend> {
        val ctx = context.applicationContext
        ensureInitialized(ctx)
        val clean = rawConfig.normalized().copy(enabled = true)
        val validationErrors = validateConfig(clean)
        if (validationErrors.isNotEmpty()) {
            return Result.failure(IllegalArgumentException(validationErrors.first()))
        }

        return runCatching {
            synchronized(lock) {
                // Sign out cleanly from whichever Firebase backend was previously active.
                runCatching { getAuth(ctx).signOut() }

                // Delete any previous custom FirebaseApp so new options take effect immediately.
                deleteNamedFirebaseAppIfExists(ctx, CUSTOM_FIREBASE_APP_NAME)

                // Initialize and verify the new named FirebaseApp before persisting.
                val customApp = createNamedFirebaseApp(ctx, CUSTOM_FIREBASE_APP_NAME, clean)
                FirebaseFirestore.getInstance(customApp, clean.firestoreDatabaseId)
                FirebaseAuth.getInstance(customApp)

                SelfHostConfigStore.save(ctx, clean)
                cachedCustomConfig = clean
                val nextGen = generationCounter.incrementAndGet()
                val snapshot = buildActiveBackendSnapshot(ctx, clean, nextGen)
                _backendState.value = snapshot
                snapshot
            }
        }
    }

    fun resetToDefault(context: Context): ActiveFirebaseBackend {
        val ctx = context.applicationContext
        ensureInitialized(ctx)
        return synchronized(lock) {
            runCatching { getAuth(ctx).signOut() }
            deleteNamedFirebaseAppIfExists(ctx, CUSTOM_FIREBASE_APP_NAME)
            SelfHostConfigStore.clear(ctx)
            cachedCustomConfig = SelfHostFirebaseConfig(enabled = false)
            val nextGen = generationCounter.incrementAndGet()
            val snapshot = buildActiveBackendSnapshot(ctx, cachedCustomConfig, nextGen)
            _backendState.value = snapshot
            snapshot
        }
    }

    /**
     * Probes the candidate self-hosted Firebase project and custom named Firestore database
     * in an isolated temporary [FirebaseApp] without disturbing the current session.
     *
     * Because One Family's zero-trust `firestore.rules` deny unauthenticated reads,
     * receiving `PERMISSION_DENIED` from the server confirms that the project ID, API key,
     * named database ID, and zero-trust rules are all live and reachable.
     */
    suspend fun testConfiguration(
        context: Context,
        rawConfig: SelfHostFirebaseConfig
    ): SelfHostConnectionTestResult = withContext(Dispatchers.IO) {
        val ctx = context.applicationContext
        val clean = rawConfig.normalized().copy(enabled = true)
        val validationErrors = validateConfig(clean)
        if (validationErrors.isNotEmpty()) {
            return@withContext SelfHostConnectionTestResult(
                success = false,
                title = "Invalid Configuration",
                message = validationErrors.joinToString("\n")
            )
        }

        var probeApp: FirebaseApp? = null
        try {
            synchronized(lock) {
                deleteNamedFirebaseAppIfExists(ctx, PROBE_FIREBASE_APP_NAME)
                probeApp = createNamedFirebaseApp(ctx, PROBE_FIREBASE_APP_NAME, clean)
            }
            val activeProbe = checkNotNull(probeApp)
            val probeDb = FirebaseFirestore.getInstance(activeProbe, clean.firestoreDatabaseId)
            FirebaseAuth.getInstance(activeProbe)

            withTimeout(8_000L) {
                probeDb.collection("households").limit(1).get(Source.SERVER).await()
            }

            SelfHostConnectionTestResult(
                success = true,
                title = "Connected to '${clean.firestoreDatabaseId}'",
                message = "Firebase project '${clean.projectId}' and database '${clean.firestoreDatabaseId}' are reachable.",
                warning = "Your database allowed an unauthenticated read. Make sure you deploy One Family's zero-trust firestore.rules to '${clean.firestoreDatabaseId}' before storing real financial data."
            )
        } catch (err: Exception) {
            val firestoreErr = generateSequence<Throwable>(err) { it.cause }
                .filterIsInstance<FirebaseFirestoreException>()
                .firstOrNull()
            when (firestoreErr?.code) {
                FirebaseFirestoreException.Code.PERMISSION_DENIED -> {
                    SelfHostConnectionTestResult(
                        success = true,
                        title = "Ready & Protected by Rules",
                        message = "Verified connection to project '${clean.projectId}' and named database '${clean.firestoreDatabaseId}'. Zero-trust security rules are active—tap Save & Switch, then sign in with Google."
                    )
                }
                FirebaseFirestoreException.Code.NOT_FOUND -> {
                    SelfHostConnectionTestResult(
                        success = false,
                        title = "Named Database Not Found",
                        message = "Connected to project '${clean.projectId}', but Firestore database '${clean.firestoreDatabaseId}' does not exist yet. Create this exact named database in Firebase Console → Firestore Database first."
                    )
                }
                FirebaseFirestoreException.Code.UNAVAILABLE,
                FirebaseFirestoreException.Code.DEADLINE_EXCEEDED -> {
                    SelfHostConnectionTestResult(
                        success = false,
                        title = "Could Not Reach Firebase",
                        message = "Network timeout or unreachable project '${clean.projectId}'. Check your internet connection, Project ID, and API Key."
                    )
                }
                else -> {
                    Log.w(TAG, "Self-host probe failed", err)
                    SelfHostConnectionTestResult(
                        success = false,
                        title = "Connection Check Failed",
                        message = firestoreErr?.localizedMessage
                            ?: err.localizedMessage
                            ?: "Could not verify Firebase configuration."
                    )
                }
            }
        } finally {
            synchronized(lock) {
                runCatching { probeApp?.delete() }
                deleteNamedFirebaseAppIfExists(ctx, PROBE_FIREBASE_APP_NAME)
            }
        }
    }

    private fun getOrCreateCustomFirebaseApp(
        context: Context,
        config: SelfHostFirebaseConfig
    ): FirebaseApp {
        synchronized(lock) {
            val existing = FirebaseApp.getApps(context)
                .firstOrNull { it.name == CUSTOM_FIREBASE_APP_NAME }
            if (existing != null) {
                val opts = existing.options
                val same = opts.projectId == config.projectId &&
                    opts.applicationId == config.applicationId &&
                    opts.apiKey == config.apiKey
                if (same) return existing
                runCatching { existing.delete() }
            }
            return createNamedFirebaseApp(context, CUSTOM_FIREBASE_APP_NAME, config)
        }
    }

    private fun createNamedFirebaseApp(
        context: Context,
        name: String,
        config: SelfHostFirebaseConfig
    ): FirebaseApp {
        val builder = FirebaseOptions.Builder()
            .setProjectId(config.projectId)
            .setApplicationId(config.applicationId)
            .setApiKey(config.apiKey)
        if (config.storageBucket.isNotBlank()) {
            builder.setStorageBucket(config.storageBucket)
        }
        return FirebaseApp.initializeApp(context, builder.build(), name)
    }

    private fun deleteNamedFirebaseAppIfExists(context: Context, name: String) {
        val existing = FirebaseApp.getApps(context).firstOrNull { it.name == name }
        if (existing != null) {
            runCatching { existing.delete() }
        }
    }

    private fun buildActiveBackendSnapshot(
        context: Context,
        custom: SelfHostFirebaseConfig,
        generation: Long
    ): ActiveFirebaseBackend {
        if (custom.enabled && custom.isComplete()) {
            return ActiveFirebaseBackend(
                mode = FirebaseBackendMode.IN_APP_CUSTOM,
                projectId = custom.projectId,
                firestoreDatabaseId = custom.firestoreDatabaseId,
                webClientId = custom.webClientId,
                generation = generation
            )
        }
        val buildTimeDb = BuildConfig.FIRESTORE_DATABASE_ID.trim()
        val compiledDb = getCompiledFirestoreDatabaseId(context)
        val compiledProject = getCompiledProjectId(context)
        val compiledWebClient = getCompiledWebClientId(context)
        return ActiveFirebaseBackend(
            mode = if (buildTimeDb.isNotBlank()) {
                FirebaseBackendMode.BUILD_TIME_CUSTOM
            } else {
                FirebaseBackendMode.DEFAULT_BUNDLED
            },
            projectId = compiledProject,
            firestoreDatabaseId = compiledDb,
            webClientId = compiledWebClient,
            generation = generation
        )
    }
}
