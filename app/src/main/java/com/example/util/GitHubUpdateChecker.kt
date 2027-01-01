package com.example.util

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.Request
import org.json.JSONObject
import java.util.concurrent.TimeUnit

data class GitHubReleaseInfo(
    val currentVersion: String,
    val latestTag: String,
    val isUpdateAvailable: Boolean,
    val releaseUrl: String,
    val releaseNotes: String,
    val sha256Hint: String? = null
)

/**
 * Checks GitHub Releases only when explicitly triggered by the user.
 * Works safely offline without affecting local database, documents, or PIN.
 * Opens the verified HTTPS release page in the browser (no dynamic APK code loading).
 */
object GitHubUpdateChecker {

    private val repoRegex = Regex("""^[A-Za-z0-9_.-]+/[A-Za-z0-9_.-]+$""")
    private val sha256Regex = Regex("""(?i)\b[a-f0-9]{64}\b""")

    private val client by lazy {
        OkHttpClient.Builder()
            .connectTimeout(8, TimeUnit.SECONDS)
            .readTimeout(8, TimeUnit.SECONDS)
            .build()
    }

    suspend fun checkLatestRelease(repoSlug: String, currentVersion: String): Result<GitHubReleaseInfo> =
        withContext(Dispatchers.IO) {
            try {
                val clean = repoSlug.trim()
                if (!repoRegex.matches(clean)) {
                    return@withContext Result.failure(IllegalArgumentException("Enter repo as owner/repo"))
                }
                val url = "https://api.github.com/repos/$clean/releases/latest"
                val request = Request.Builder()
                    .url(url)
                    .header("Accept", "application/vnd.github+json")
                    .header("User-Agent", "NepaliFamilyDocuments/$currentVersion")
                    .build()

                client.newCall(request).execute().use { response ->
                    if (!response.isSuccessful) {
                        return@withContext Result.failure(Exception("HTTP ${response.code}"))
                    }
                    val body = response.body?.string().orEmpty()
                    val json = JSONObject(body)
                    val tag = json.optString("tag_name", currentVersion)
                    val htmlUrl = json.optString("html_url", "")
                    var apkUrl: String? = null
                    val assets = json.optJSONArray("assets")
                    if (assets != null) {
                        for (i in 0 until assets.length()) {
                            val asset = assets.optJSONObject(i) ?: continue
                            val assetName = asset.optString("name", "")
                            val dl = asset.optString("browser_download_url", "")
                            if (assetName.endsWith(".apk", ignoreCase = true) && dl.startsWith("https://github.com/")) {
                                apkUrl = dl
                                break
                            }
                        }
                    }
                    val safeUrl = apkUrl
                        ?: if (htmlUrl.startsWith("https://github.com/")) htmlUrl else "https://github.com/$clean/releases"
                    val notes = json.optString("body", "")
                    val shaHint = sha256Regex.find(notes)?.value
                    val isNewer = compareVersions(tag.removePrefix("v").removePrefix("V"), currentVersion.removePrefix("v")) > 0

                    Result.success(
                        GitHubReleaseInfo(
                            currentVersion = currentVersion,
                            latestTag = tag,
                            isUpdateAvailable = isNewer,
                            releaseUrl = safeUrl,
                            releaseNotes = notes.take(400),
                            sha256Hint = shaHint
                        )
                    )
                }
            } catch (e: Exception) {
                Result.failure(e)
            }
        }

    fun compareVersions(remote: String, local: String): Int {
        val rParts = remote.split(".").map { it.filter { ch -> ch.isDigit() }.toIntOrNull() ?: 0 }
        val lParts = local.split(".").map { it.filter { ch -> ch.isDigit() }.toIntOrNull() ?: 0 }
        val maxLen = maxOf(rParts.size, lParts.size)
        for (i in 0 until maxLen) {
            val r = rParts.getOrElse(i) { 0 }
            val l = lParts.getOrElse(i) { 0 }
            if (r != l) return r - l
        }
        return 0
    }
}
