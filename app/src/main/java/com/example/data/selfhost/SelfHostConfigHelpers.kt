package com.example.data.selfhost

import android.content.Context
import android.content.pm.PackageManager
import android.os.Build
import java.security.MessageDigest
import org.json.JSONObject

/**
 * Inspects the installed APK's live package name and signing certificate SHA-1 / SHA-256
 * fingerprints so self-hosters can paste them directly into Firebase Console for Google Sign-In.
 */
object AppSignatureInspector {
    fun getSigningInfo(context: Context): AppSigningInfo {
        val packageName = context.packageName
        val certBytes = runCatching { extractFirstSignatureBytes(context, packageName) }.getOrNull()
        if (certBytes == null) {
            return AppSigningInfo(
                packageName = packageName,
                sha1 = "Unavailable on this runtime",
                sha256 = "Unavailable on this runtime"
            )
        }
        return AppSigningInfo(
            packageName = packageName,
            sha1 = digestHex(certBytes, "SHA-1"),
            sha256 = digestHex(certBytes, "SHA-256")
        )
    }

    @Suppress("DEPRECATION")
    private fun extractFirstSignatureBytes(context: Context, packageName: String): ByteArray? {
        val pm = context.packageManager
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
            val info = pm.getPackageInfo(packageName, PackageManager.GET_SIGNING_CERTIFICATES)
            val signingInfo = info.signingInfo ?: return null
            val signatures = if (signingInfo.hasMultipleSigners()) {
                signingInfo.apkContentsSigners
            } else {
                signingInfo.signingCertificateHistory
            }
            signatures?.firstOrNull()?.toByteArray()
        } else {
            val info = pm.getPackageInfo(packageName, PackageManager.GET_SIGNATURES)
            info.signatures?.firstOrNull()?.toByteArray()
        }
    }

    private fun digestHex(bytes: ByteArray, algorithm: String): String {
        val digest = MessageDigest.getInstance(algorithm).digest(bytes)
        return digest.joinToString(":") { byte ->
            "%02X".format(byte.toInt() and 0xFF)
        }
    }
}

/**
 * Parses a standard Firebase `google-services.json` file into a [SelfHostFirebaseConfig]
 * without requiring external dependencies or storage permissions.
 */
object GoogleServicesJsonParser {
    fun parse(
        rawJson: String,
        expectedPackageName: String,
        existingDatabaseId: String = ""
    ): Result<ParsedGoogleServicesResult> = runCatching {
        val trimmed = rawJson.trim()
        require(trimmed.startsWith("{")) {
            "Selected file is not a valid JSON file."
        }
        val root = JSONObject(trimmed)
        val projectInfo = root.optJSONObject("project_info")
            ?: error("Missing 'project_info' block. Make sure you selected google-services.json from Firebase Console.")

        val projectId = projectInfo.optString("project_id", "").trim()
        val storageBucket = projectInfo.optString("storage_bucket", "").trim()
        require(projectId.isNotBlank()) {
            "Missing 'project_info.project_id' in google-services.json."
        }

        val clients = root.optJSONArray("client")
            ?: error("Missing 'client' array in google-services.json.")
        require(clients.length() > 0) {
            "No Android app entries found inside google-services.json."
        }

        val foundPackages = mutableListOf<String>()
        var matchedClient: JSONObject? = null
        for (i in 0 until clients.length()) {
            val clientObj = clients.optJSONObject(i) ?: continue
            val pkg = clientObj.optJSONObject("client_info")
                ?.optJSONObject("android_client_info")
                ?.optString("package_name", "")
                ?.trim()
                .orEmpty()
            if (pkg.isNotBlank()) {
                foundPackages += pkg
            }
            if (pkg.equals(expectedPackageName, ignoreCase = false)) {
                matchedClient = clientObj
                break
            }
        }

        val warnings = mutableListOf<String>()
        val matchedPackageName = matchedClient != null
        val selectedClient = matchedClient ?: clients.getJSONObject(0)
        if (!matchedPackageName) {
            val foundLabel = foundPackages.joinToString(", ").ifBlank { "unknown" }
            warnings += "Package name mismatch: this APK uses '$expectedPackageName', but google-services.json lists '$foundLabel'. Register '$expectedPackageName' in Firebase Console for Google Sign-In to succeed."
        }

        val appId = selectedClient.optJSONObject("client_info")
            ?.optString("mobilesdk_app_id", "")
            ?.trim()
            .orEmpty()
        require(appId.isNotBlank()) {
            "Missing 'mobilesdk_app_id' in google-services.json."
        }

        val apiKey = selectedClient.optJSONArray("api_key")
            ?.optJSONObject(0)
            ?.optString("current_key", "")
            ?.trim()
            .orEmpty()
        require(apiKey.isNotBlank()) {
            "Missing 'api_key[0].current_key' in google-services.json."
        }

        var webClientId = extractType3OAuthClientId(selectedClient.optJSONArray("oauth_client"))
        if (webClientId.isBlank()) {
            val otherClients = selectedClient.optJSONObject("services")
                ?.optJSONObject("appinvite_service")
                ?.optJSONArray("other_platform_oauth_client")
            webClientId = extractType3OAuthClientId(otherClients)
        }
        if (webClientId.isBlank()) {
            warnings += "No Web OAuth Client ID (client_type: 3) was found. Enable Google Sign-In in Firebase Console → Authentication → Sign-in method, add your SHA-1 fingerprint, then re-download google-services.json or paste the Web Client ID manually."
        }

        ParsedGoogleServicesResult(
            config = SelfHostFirebaseConfig(
                enabled = true,
                projectId = projectId,
                applicationId = appId,
                apiKey = apiKey,
                webClientId = webClientId,
                firestoreDatabaseId = existingDatabaseId.trim(),
                storageBucket = storageBucket
            ),
            matchedPackageName = matchedPackageName,
            foundPackageNames = foundPackages,
            warnings = warnings
        )
    }

    private fun extractType3OAuthClientId(array: org.json.JSONArray?): String {
        if (array == null) return ""
        for (i in 0 until array.length()) {
            val item = array.optJSONObject(i) ?: continue
            if (item.optInt("client_type", -1) == 3) {
                val id = item.optString("client_id", "").trim()
                if (id.isNotBlank()) return id
            }
        }
        return ""
    }
}

/**
 * Local device-only persistence for runtime Bring-Your-Own-Firebase configuration.
 */
object SelfHostConfigStore {
    private const val PREFS_NAME = "one_family_self_host_firebase_prefs"
    private const val KEY_ENABLED = "enabled"
    private const val KEY_PROJECT_ID = "project_id"
    private const val KEY_APPLICATION_ID = "application_id"
    private const val KEY_API_KEY = "api_key"
    private const val KEY_WEB_CLIENT_ID = "web_client_id"
    private const val KEY_FIRESTORE_DATABASE_ID = "firestore_database_id"
    private const val KEY_STORAGE_BUCKET = "storage_bucket"

    fun load(context: Context): SelfHostFirebaseConfig {
        val prefs = context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        return SelfHostFirebaseConfig(
            enabled = prefs.getBoolean(KEY_ENABLED, false),
            projectId = prefs.getString(KEY_PROJECT_ID, "").orEmpty(),
            applicationId = prefs.getString(KEY_APPLICATION_ID, "").orEmpty(),
            apiKey = prefs.getString(KEY_API_KEY, "").orEmpty(),
            webClientId = prefs.getString(KEY_WEB_CLIENT_ID, "").orEmpty(),
            firestoreDatabaseId = prefs.getString(KEY_FIRESTORE_DATABASE_ID, "").orEmpty(),
            storageBucket = prefs.getString(KEY_STORAGE_BUCKET, "").orEmpty()
        ).normalized()
    }

    fun save(context: Context, config: SelfHostFirebaseConfig) {
        val clean = config.normalized()
        context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .edit()
            .putBoolean(KEY_ENABLED, clean.enabled)
            .putString(KEY_PROJECT_ID, clean.projectId)
            .putString(KEY_APPLICATION_ID, clean.applicationId)
            .putString(KEY_API_KEY, clean.apiKey)
            .putString(KEY_WEB_CLIENT_ID, clean.webClientId)
            .putString(KEY_FIRESTORE_DATABASE_ID, clean.firestoreDatabaseId)
            .putString(KEY_STORAGE_BUCKET, clean.storageBucket)
            .apply()
    }

    fun clear(context: Context) {
        context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .edit()
            .clear()
            .apply()
    }
}
