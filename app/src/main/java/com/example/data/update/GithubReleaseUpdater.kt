package com.example.data.update

import com.example.BuildConfig
import java.io.BufferedReader
import java.io.InputStreamReader
import java.net.HttpURLConnection
import java.net.URL
import java.text.SimpleDateFormat
import java.util.Locale
import java.util.TimeZone
import kotlin.math.max
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject

data class GithubReleaseInfo(
    val repoSlug: String,
    val tagName: String,
    val versionName: String,
    val releaseName: String,
    val releaseNotes: String,
    val htmlUrl: String,
    val apkDownloadUrl: String? = null,
    val apkFileName: String? = null,
    val apkSizeBytes: Long = 0L,
    val publishedAt: String = "",
    val isPrerelease: Boolean = false,
    val isNewerAvailable: Boolean = false
) {
    val preferredDownloadUrl: String
        get() = apkDownloadUrl?.takeIf { it.isNotBlank() } ?: htmlUrl
}

data class AppUpdateUiState(
    val repoSlug: String = "",
    val currentVersionName: String = BuildConfig.VERSION_NAME,
    val currentVersionCode: Int = BuildConfig.VERSION_CODE,
    val isChecking: Boolean = false,
    val latestRelease: GithubReleaseInfo? = null,
    val errorMessage: String? = null,
    val lastCheckedAtMillis: Long = 0L,
    val autoCheckEnabled: Boolean = true,
    val dismissedVersionTag: String = "",
    val forcePromptNonce: Long = 0L
) {
    val hasUpdateAvailable: Boolean
        get() = latestRelease?.isNewerAvailable == true

    val shouldShowPromptDialog: Boolean
        get() {
            val release = latestRelease ?: return false
            if (!release.isNewerAvailable) return false
            return forcePromptNonce > 0L || !release.tagName.equals(dismissedVersionTag, ignoreCase = true)
        }
}

data class GithubHttpResponse(
    val statusCode: Int,
    val body: String
)

object GithubReleaseChecker {
    private val slugSegmentRegex = Regex("^[A-Za-z0-9._-]+$")
    private val prereleaseQualifiers = setOf("alpha", "a", "beta", "b", "rc", "pre", "preview", "dev", "snapshot")

    fun normalizeRepoSlug(rawInput: String?): String? {
        val trimmed = rawInput?.trim().orEmpty()
        if (trimmed.isBlank()) return null

        var candidate = trimmed
            .removePrefix("https://")
            .removePrefix("http://")
            .trim()

        candidate = when {
            candidate.startsWith("github.com/", ignoreCase = true) ->
                candidate.substring("github.com/".length)
            candidate.startsWith("www.github.com/", ignoreCase = true) ->
                candidate.substring("www.github.com/".length)
            candidate.startsWith("api.github.com/repos/", ignoreCase = true) ->
                candidate.substring("api.github.com/repos/".length)
            else -> candidate
        }.trim('/')

        val parts = candidate.split("/").filter { it.isNotBlank() }
        if (parts.size < 2) return null

        val owner = parts[0].trim()
        val repo = parts[1].trim().removeSuffix(".git")
        if (owner.isBlank() || repo.isBlank()) return null
        if (!slugSegmentRegex.matches(owner) || !slugSegmentRegex.matches(repo)) return null
        if (owner == "." || owner == ".." || repo == "." || repo == "..") return null

        return "$owner/$repo"
    }

    fun buildReleasesPageUrl(repoSlug: String): String {
        val cleanSlug = normalizeRepoSlug(repoSlug) ?: return ""
        return "https://github.com/$cleanSlug/releases"
    }

    fun buildLatestReleaseApiUrl(repoSlug: String): String {
        val cleanSlug = normalizeRepoSlug(repoSlug) ?: return ""
        return "https://api.github.com/repos/$cleanSlug/releases/latest"
    }

    fun buildRecentReleasesApiUrl(repoSlug: String): String {
        val cleanSlug = normalizeRepoSlug(repoSlug) ?: return ""
        return "https://api.github.com/repos/$cleanSlug/releases?per_page=5"
    }

    fun stripVersionPrefix(raw: String): String =
        raw.trim().removePrefix("v").removePrefix("V").trim()

    fun compareVersions(remoteRaw: String, localRaw: String): Int {
        val remoteCleaned = stripVersionPrefix(remoteRaw)
        val localCleaned = stripVersionPrefix(localRaw)
        if (remoteCleaned.isBlank()) return -1
        if (localCleaned.isBlank()) return 1

        val (remoteCore, remoteSuffix) = splitVersionCoreAndSuffix(remoteCleaned)
        val (localCore, localSuffix) = splitVersionCoreAndSuffix(localCleaned)

        val remoteNums = parseNumericSegments(remoteCore)
        val localNums = parseNumericSegments(localCore)
        if (remoteNums.isEmpty() || localNums.isEmpty()) {
            return remoteCleaned.compareTo(localCleaned, ignoreCase = true)
        }

        val maxLen = max(remoteNums.size, localNums.size)
        for (i in 0 until maxLen) {
            val r = remoteNums.getOrElse(i) { 0 }
            val l = localNums.getOrElse(i) { 0 }
            if (r != l) return r.compareTo(l)
        }

        val remoteIsPre = isPreReleaseSuffix(remoteSuffix)
        val localIsPre = isPreReleaseSuffix(localSuffix)
        return when {
            !remoteIsPre && localIsPre -> 1
            remoteIsPre && !localIsPre -> -1
            remoteIsPre && localIsPre -> comparePreReleaseSuffix(remoteSuffix, localSuffix)
            else -> 0
        }
    }

    fun isNewerVersion(remoteVersion: String, currentVersion: String = BuildConfig.VERSION_NAME): Boolean =
        compareVersions(remoteVersion, currentVersion) > 0

    private fun splitVersionCoreAndSuffix(version: String): Pair<String, String> {
        val clean = version.substringBefore('+')
        val dashIdx = clean.indexOf('-')
        return if (dashIdx >= 0) {
            clean.substring(0, dashIdx) to clean.substring(dashIdx + 1)
        } else {
            clean to ""
        }
    }

    private fun parseNumericSegments(core: String): List<Int> {
        if (core.isBlank()) return emptyList()
        return core.split('.').mapNotNull { segment ->
            val digits = segment.takeWhile { it.isDigit() }
            digits.toIntOrNull()
        }
    }

    private fun isPreReleaseSuffix(suffix: String): Boolean {
        if (suffix.isBlank()) return false
        val tokens = suffix.lowercase(Locale.ROOT).split('.', '-', '_')
        return tokens.any { token ->
            val alpha = token.takeWhile { it.isLetter() }
            alpha in prereleaseQualifiers
        }
    }

    private fun comparePreReleaseSuffix(a: String, b: String): Int {
        val partsA = a.lowercase(Locale.ROOT).split('.', '-', '_')
        val partsB = b.lowercase(Locale.ROOT).split('.', '-', '_')
        val maxLen = max(partsA.size, partsB.size)
        for (i in 0 until maxLen) {
            val pa = partsA.getOrNull(i) ?: ""
            val pb = partsB.getOrNull(i) ?: ""
            val na = pa.toIntOrNull()
            val nb = pb.toIntOrNull()
            val cmp = if (na != null && nb != null) na.compareTo(nb) else pa.compareTo(pb)
            if (cmp != 0) return cmp
        }
        return 0
    }

    fun parseReleaseJson(
        jsonBody: String,
        repoSlug: String,
        currentVersion: String = BuildConfig.VERSION_NAME
    ): GithubReleaseInfo? {
        val trimmed = jsonBody.trim()
        if (trimmed.isBlank()) return null

        val releaseObj: JSONObject = if (trimmed.startsWith("[")) {
            val arr = runCatching { JSONArray(trimmed) }.getOrNull() ?: return null
            var picked: JSONObject? = null
            for (i in 0 until arr.length()) {
                val candidate = arr.optJSONObject(i) ?: continue
                if (!candidate.optBoolean("draft", false)) {
                    picked = candidate
                    break
                }
            }
            picked ?: return null
        } else {
            val obj = runCatching { JSONObject(trimmed) }.getOrNull() ?: return null
            if (obj.optBoolean("draft", false)) return null
            obj
        }

        val tagName = releaseObj.optString("tag_name", "").trim()
        if (tagName.isBlank()) return null
        val releaseName = releaseObj.optString("name", "").trim().ifBlank { tagName }
        val rawBody = releaseObj.optString("body", "").trim()
        val htmlUrl = releaseObj.optString("html_url", "").trim().ifBlank {
            "https://github.com/$repoSlug/releases/tag/$tagName"
        }
        val publishedAt = releaseObj.optString("published_at", "").trim()
        val isPrerelease = releaseObj.optBoolean("prerelease", false)

        val assetsArray = releaseObj.optJSONArray("assets")
        var bestApkUrl: String? = null
        var bestApkName: String? = null
        var bestApkSize = 0L
        if (assetsArray != null) {
            for (i in 0 until assetsArray.length()) {
                val asset = assetsArray.optJSONObject(i) ?: continue
                val assetName = asset.optString("name", "").trim()
                val downloadUrl = asset.optString("browser_download_url", "").trim()
                if (assetName.endsWith(".apk", ignoreCase = true) &&
                    downloadUrl.startsWith("https://", ignoreCase = true)
                ) {
                    val isReleaseApk = assetName.contains("release", ignoreCase = true)
                    if (bestApkUrl == null || isReleaseApk) {
                        bestApkUrl = downloadUrl
                        bestApkName = assetName
                        bestApkSize = asset.optLong("size", 0L).coerceAtLeast(0L)
                        if (isReleaseApk) break
                    }
                }
            }
        }

        val cleanVersion = stripVersionPrefix(tagName)
        return GithubReleaseInfo(
            repoSlug = repoSlug,
            tagName = tagName,
            versionName = cleanVersion,
            releaseName = releaseName,
            releaseNotes = formatReleaseNotesForDisplay(rawBody),
            htmlUrl = htmlUrl,
            apkDownloadUrl = bestApkUrl,
            apkFileName = bestApkName,
            apkSizeBytes = bestApkSize,
            publishedAt = publishedAt,
            isPrerelease = isPrerelease,
            isNewerAvailable = isNewerVersion(tagName, currentVersion)
        )
    }

    fun formatReleaseNotesForDisplay(rawMarkdown: String): String {
        if (rawMarkdown.isBlank()) return ""
        return rawMarkdown
            .lines()
            .map { line ->
                line.trimEnd()
                    .replace(Regex("^#{1,6}\\s+"), "")
                    .replace("**", "")
                    .replace("__", "")
                    .replace("`", "")
            }
            .joinToString("\n")
            .replace(Regex("\n{3,}"), "\n\n")
            .trim()
    }

    fun formatFileSize(bytes: Long): String {
        if (bytes <= 0L) return ""
        val mb = bytes / (1024.0 * 1024.0)
        return if (mb >= 1.0) {
            String.format(Locale.US, "%.1f MB", mb)
        } else {
            val kb = (bytes / 1024.0).coerceAtLeast(1.0)
            String.format(Locale.US, "%.0f KB", kb)
        }
    }

    fun formatPublishedDate(isoTimestamp: String): String {
        if (isoTimestamp.isBlank()) return ""
        val parsers = listOf(
            "yyyy-MM-dd'T'HH:mm:ss'Z'",
            "yyyy-MM-dd'T'HH:mm:ssX"
        )
        for (pattern in parsers) {
            val parsed = runCatching {
                SimpleDateFormat(pattern, Locale.US).apply {
                    timeZone = TimeZone.getTimeZone("UTC")
                }.parse(isoTimestamp)
            }.getOrNull()
            if (parsed != null) {
                return SimpleDateFormat("dd MMM yyyy", Locale.getDefault()).format(parsed)
            }
        }
        return isoTimestamp.substringBefore('T')
    }

    suspend fun checkLatestRelease(
        repoInput: String,
        currentVersion: String = BuildConfig.VERSION_NAME,
        httpGet: (suspend (String) -> GithubHttpResponse)? = null
    ): Result<GithubReleaseInfo> = withContext(Dispatchers.IO) {
        val slug = normalizeRepoSlug(repoInput)
            ?: return@withContext Result.failure(
                IllegalArgumentException("Enter a valid GitHub repository (e.g. owner/OneFamily).")
            )

        val fetcher = httpGet ?: { url -> performHttpGet(url) }

        val latestResp = runCatching { fetcher(buildLatestReleaseApiUrl(slug)) }
            .getOrElse { err ->
                return@withContext Result.failure(
                    IllegalStateException(err.localizedMessage ?: "Unable to reach GitHub Releases.")
                )
            }

        when {
            latestResp.statusCode in 200..299 -> {
                val parsed = parseReleaseJson(latestResp.body, slug, currentVersion)
                    ?: return@withContext Result.failure(
                        IllegalStateException("Could not read release details from GitHub.")
                    )
                Result.success(parsed)
            }
            latestResp.statusCode == 404 -> {
                // Fallback to /releases in case only prereleases exist on the repository
                val listResp = runCatching { fetcher(buildRecentReleasesApiUrl(slug)) }.getOrNull()
                if (listResp != null && listResp.statusCode in 200..299) {
                    val fallbackParsed = parseReleaseJson(listResp.body, slug, currentVersion)
                    if (fallbackParsed != null) {
                        return@withContext Result.success(fallbackParsed)
                    }
                }
                Result.failure(
                    IllegalStateException("No published GitHub releases found for $slug yet.")
                )
            }
            latestResp.statusCode == 403 || latestResp.statusCode == 429 -> {
                Result.failure(
                    IllegalStateException("GitHub API rate limit reached. Open the GitHub Release page directly or try again shortly.")
                )
            }
            else -> {
                Result.failure(
                    IllegalStateException("GitHub returned HTTP ${latestResp.statusCode} for $slug.")
                )
            }
        }
    }

    private fun performHttpGet(urlString: String): GithubHttpResponse {
        val connection = (URL(urlString).openConnection() as HttpURLConnection).apply {
            requestMethod = "GET"
            connectTimeout = 8_000
            readTimeout = 8_000
            instanceFollowRedirects = true
            setRequestProperty("Accept", "application/vnd.github+json")
            setRequestProperty("X-GitHub-Api-Version", "2022-11-28")
            setRequestProperty("User-Agent", "OneFamily-Android/${BuildConfig.VERSION_NAME}")
        }
        return try {
            val code = connection.responseCode
            val stream = if (code in 200..299) connection.inputStream else connection.errorStream
            val body = stream?.use { input ->
                BufferedReader(InputStreamReader(input, Charsets.UTF_8)).readText()
            }.orEmpty()
            GithubHttpResponse(statusCode = code, body = body)
        } finally {
            connection.disconnect()
        }
    }
}
