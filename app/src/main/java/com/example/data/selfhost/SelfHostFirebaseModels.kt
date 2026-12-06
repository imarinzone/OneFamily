package com.example.data.selfhost

/**
 * Runtime Bring-Your-Own-Firebase configuration saved locally on the device.
 * When [enabled] is true and [isComplete] is true, [SelfHostFirebaseProvider] routes
 * FirebaseAuth, FirebaseFirestore (using [firestoreDatabaseId]), and Credential Manager's
 * Google Sign-In [webClientId] through a dedicated named FirebaseApp instance.
 */
data class SelfHostFirebaseConfig(
    val enabled: Boolean = false,
    val projectId: String = "",
    val applicationId: String = "",
    val apiKey: String = "",
    val webClientId: String = "",
    val firestoreDatabaseId: String = "",
    val storageBucket: String = ""
) {
    fun normalized(): SelfHostFirebaseConfig = copy(
        projectId = projectId.trim(),
        applicationId = applicationId.trim(),
        apiKey = apiKey.trim(),
        webClientId = webClientId.trim(),
        firestoreDatabaseId = firestoreDatabaseId.trim(),
        storageBucket = storageBucket.trim()
    )

    fun isComplete(): Boolean {
        val clean = normalized()
        return clean.projectId.isNotBlank() &&
            clean.applicationId.isNotBlank() &&
            clean.apiKey.isNotBlank() &&
            clean.webClientId.isNotBlank() &&
            clean.firestoreDatabaseId.isNotBlank()
    }
}

enum class FirebaseBackendMode {
    DEFAULT_BUNDLED,
    BUILD_TIME_CUSTOM,
    IN_APP_CUSTOM
}

data class ActiveFirebaseBackend(
    val mode: FirebaseBackendMode,
    val projectId: String,
    val firestoreDatabaseId: String,
    val webClientId: String,
    val generation: Long = 0L
) {
    val isSelfHosted: Boolean
        get() = mode != FirebaseBackendMode.DEFAULT_BUNDLED
}

data class AppSigningInfo(
    val packageName: String,
    val sha1: String,
    val sha256: String
)

data class ParsedGoogleServicesResult(
    val config: SelfHostFirebaseConfig,
    val matchedPackageName: Boolean,
    val foundPackageNames: List<String>,
    val warnings: List<String>
)

data class SelfHostConnectionTestResult(
    val success: Boolean,
    val title: String,
    val message: String,
    val warning: String? = null
)
