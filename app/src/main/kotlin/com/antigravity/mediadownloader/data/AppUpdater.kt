package com.antigravity.mediadownloader.data

import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.provider.Settings
import androidx.core.content.FileProvider
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONObject
import java.io.File
import java.io.FileOutputStream
import java.net.HttpURLConnection
import java.net.URL

sealed interface UpdateCheckResult {
    data class UpdateAvailable(
        val latestVersion: String,
        val releaseNotes: String,
        val apkDownloadUrl: String,
        val apkName: String
    ) : UpdateCheckResult

    data class UpToDate(val currentVersion: String) : UpdateCheckResult
    data class Error(val message: String) : UpdateCheckResult
}

object AppUpdater {

    const val DEFAULT_GITHUB_REPO = "WorkPixels/MediaDownloaderAndroid"
    private const val PREFS_NAME = "app_updater_prefs"
    private const val KEY_GITHUB_REPO = "github_repo"
    private val REPO_REGEX = Regex("^[A-Za-z0-9_.-]+/[A-Za-z0-9_.-]+$")

    fun getSavedRepo(context: Context): String {
        val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        return prefs.getString(KEY_GITHUB_REPO, DEFAULT_GITHUB_REPO)
            .takeUnless { it.isNullOrBlank() }
            ?: DEFAULT_GITHUB_REPO
    }

    fun saveRepo(context: Context, repo: String) {
        context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .edit()
            .putString(KEY_GITHUB_REPO, repo.trim())
            .apply()
    }

    suspend fun checkForUpdate(repo: String, currentVersion: String): UpdateCheckResult =
        withContext(Dispatchers.IO) {
            val trimmedRepo = repo.trim()
            if (!REPO_REGEX.matches(trimmedRepo)) {
                return@withContext UpdateCheckResult.Error("Enter a valid GitHub repo (e.g. owner/repo).")
            }

            var conn: HttpURLConnection? = null
            try {
                val url = URL("https://api.github.com/repos/$trimmedRepo/releases/latest")
                conn = (url.openConnection() as HttpURLConnection).apply {
                    requestMethod = "GET"
                    connectTimeout = 10_000
                    readTimeout = 10_000
                    setRequestProperty("Accept", "application/vnd.github+json")
                    setRequestProperty("User-Agent", "MediaDownloaderAndroid")
                }

                val code = conn.responseCode
                if (code == 404) {
                    return@withContext UpdateCheckResult.Error("Repository or published release not found ($trimmedRepo).")
                }
                if (code !in 200..299) {
                    return@withContext UpdateCheckResult.Error("GitHub API returned HTTP $code.")
                }

                val bodyText = conn.inputStream.bufferedReader().use { it.readText() }
                val json = JSONObject(bodyText)
                val tagName = json.optString("tag_name", "").trim()
                val releaseNotes = json.optString("body", "").trim()
                val assets = json.optJSONArray("assets")

                var apkUrl: String? = null
                var apkName: String? = null
                if (assets != null) {
                    for (i in 0 until assets.length()) {
                        val asset = assets.getJSONObject(i)
                        val name = asset.optString("name", "")
                        if (name.endsWith(".apk", ignoreCase = true)) {
                            apkUrl = asset.optString("browser_download_url", "")
                            apkName = name
                            break
                        }
                    }
                }

                if (tagName.isEmpty()) {
                    return@withContext UpdateCheckResult.Error("Latest release has no version tag.")
                }

                if (compareVersions(tagName, currentVersion) > 0) {
                    if (apkUrl.isNullOrBlank() || apkName.isNullOrBlank()) {
                        return@withContext UpdateCheckResult.Error("Release $tagName found, but no .apk asset is attached.")
                    }
                    UpdateCheckResult.UpdateAvailable(
                        latestVersion = tagName,
                        releaseNotes = releaseNotes.ifBlank { "No release notes provided." },
                        apkDownloadUrl = apkUrl,
                        apkName = apkName
                    )
                } else {
                    UpdateCheckResult.UpToDate(currentVersion)
                }
            } catch (e: Exception) {
                UpdateCheckResult.Error(e.localizedMessage ?: "Failed to check for updates.")
            } finally {
                conn?.disconnect()
            }
        }

    suspend fun downloadApk(
        context: Context,
        downloadUrl: String,
        onProgress: (Float) -> Unit
    ): Result<File> = withContext(Dispatchers.IO) {
        var conn: HttpURLConnection? = null
        try {
            val updatesDir = File(context.cacheDir, "updates").apply { mkdirs() }
            val outFile = File(updatesDir, "update.apk")

            var currentUrl = URL(downloadUrl)
            var redirects = 0
            while (redirects < 5) {
                conn = (currentUrl.openConnection() as HttpURLConnection).apply {
                    instanceFollowRedirects = false
                    connectTimeout = 15_000
                    readTimeout = 30_000
                    setRequestProperty("User-Agent", "MediaDownloaderAndroid")
                }
                val status = conn.responseCode
                if (status in 300..399) {
                    val loc = conn.getHeaderField("Location")
                    conn.disconnect()
                    if (loc.isNullOrBlank()) break
                    currentUrl = URL(currentUrl, loc)
                    redirects++
                } else {
                    break
                }
            }

            val finalConn = conn ?: return@withContext Result.failure(IllegalStateException("Connection failed"))
            if (finalConn.responseCode !in 200..299) {
                return@withContext Result.failure(IllegalStateException("Download failed with HTTP ${finalConn.responseCode}"))
            }

            val totalBytes = finalConn.contentLengthLong
            var downloaded = 0L
            finalConn.inputStream.use { input ->
                FileOutputStream(outFile).use { output ->
                    val buf = ByteArray(8192)
                    var read: Int
                    while (input.read(buf).also { read = it } != -1) {
                        output.write(buf, 0, read)
                        downloaded += read
                        if (totalBytes > 0) {
                            onProgress((downloaded.toFloat() / totalBytes.toFloat()).coerceIn(0f, 1f))
                        }
                    }
                }
            }
            onProgress(1f)
            Result.success(outFile)
        } catch (e: Exception) {
            Result.failure(e)
        } finally {
            conn?.disconnect()
        }
    }

    fun installApk(context: Context, apkFile: File): Result<Unit> {
        return try {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O &&
                !context.packageManager.canRequestPackageInstalls()
            ) {
                val permIntent = Intent(
                    Settings.ACTION_MANAGE_UNKNOWN_APP_SOURCES,
                    Uri.parse("package:${context.packageName}")
                ).apply {
                    addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                }
                context.startActivity(permIntent)
                return Result.failure(
                    IllegalStateException("Please allow 'Install unknown apps' for Media Downloader, then tap Download & Install again.")
                )
            }

            val apkUri = FileProvider.getUriForFile(
                context,
                "${context.packageName}.fileprovider",
                apkFile
            )
            val installIntent = Intent(Intent.ACTION_VIEW).apply {
                setDataAndType(apkUri, "application/vnd.android.package-archive")
                addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            context.startActivity(installIntent)
            Result.success(Unit)
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    internal fun compareVersions(latestRaw: String, currentRaw: String): Int {
        val latestParts = normalizeVersion(latestRaw)
        val currentParts = normalizeVersion(currentRaw)
        val maxLen = maxOf(latestParts.size, currentParts.size)
        for (i in 0 until maxLen) {
            val l = latestParts.getOrElse(i) { 0 }
            val c = currentParts.getOrElse(i) { 0 }
            if (l != c) return l.compareTo(c)
        }
        return 0
    }

    private fun normalizeVersion(raw: String): List<Int> {
        val cleaned = raw.trim().removePrefix("v").removePrefix("V")
        return cleaned.split(".", "-", "_")
            .mapNotNull { it.takeWhile { ch -> ch.isDigit() }.toIntOrNull() }
    }
}
