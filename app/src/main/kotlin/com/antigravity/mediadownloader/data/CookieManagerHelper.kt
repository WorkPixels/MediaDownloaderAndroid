package com.antigravity.mediadownloader.data

import android.content.Context
import android.net.Uri
import android.webkit.CookieManager
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File

object CookieManagerHelper {

    private const val COOKIES_FILENAME = "cookies.txt"

    private fun getCookieFile(context: Context): File =
        File(context.filesDir, COOKIES_FILENAME)

    fun hasCookies(context: Context): Boolean {
        val file = getCookieFile(context)
        return file.exists() && file.length() > 0L
    }

    fun getCookieFilePath(context: Context): String? {
        val file = getCookieFile(context)
        return if (file.exists() && file.length() > 0L) file.absolutePath else null
    }

    fun clearCookies(context: Context) {
        val file = getCookieFile(context)
        if (file.exists()) {
            file.delete()
        }
        try {
            val cm = CookieManager.getInstance()
            cm.removeAllCookies(null)
            cm.flush()
        } catch (_: Exception) {}
    }

    suspend fun importCookiesFromUri(context: Context, uri: Uri): Result<String> =
        withContext(Dispatchers.IO) {
            try {
                val content = context.contentResolver.openInputStream(uri)?.use { stream ->
                    stream.bufferedReader().readText()
                } ?: return@withContext Result.failure(IllegalStateException("Unable to open selected file."))

                if (content.isBlank()) {
                    return@withContext Result.failure(IllegalArgumentException("Selected cookies.txt file is empty."))
                }

                getCookieFile(context).writeText(content)
                Result.success("Imported cookies.txt (${content.lines().count { it.isNotBlank() && !it.startsWith("#") }} entries).")
            } catch (e: Exception) {
                Result.failure(e)
            }
        }

    suspend fun exportWebViewCookiesToFile(
        context: Context,
        extraUrls: List<String> = emptyList()
    ): Result<Int> {
        return try {
            val cookieMap = withContext(Dispatchers.Main) {
                val cm = CookieManager.getInstance()
                cm.flush()

                val baseUrls = listOf(
                    "https://www.reddit.com",
                    "https://reddit.com",
                    "https://m.reddit.com",
                    "https://sh.reddit.com",
                    "https://old.reddit.com",
                    "https://oauth.reddit.com"
                )
                val allUrls = (baseUrls + extraUrls.filter { it.startsWith("http") }).distinct()

                val map = linkedMapOf<String, String>()
                for (url in allUrls) {
                    val raw = cm.getCookie(url) ?: continue
                    for (pair in raw.split(";")) {
                        val idx = pair.indexOf('=')
                        if (idx > 0) {
                            val name = pair.substring(0, idx).trim()
                            val value = pair.substring(idx + 1).trim()
                            if (name.isNotEmpty()) {
                                map[name] = value
                            }
                        }
                    }
                }
                map
            }

            if (cookieMap.isEmpty()) {
                return Result.failure(
                    IllegalStateException("No Reddit cookies found yet. Please finish signing in first.")
                )
            }

            withContext(Dispatchers.IO) {
                // Expiry 1 year from now (epoch seconds)
                val expiry = (System.currentTimeMillis() / 1000L) + 31_536_000L
                val sb = StringBuilder()
                sb.append("# Netscape HTTP Cookie File\n")
                sb.append("# Exported from MediaDownloader WebView\n\n")
                for ((name, value) in cookieMap) {
                    sb.append(".reddit.com\tTRUE\t/\tTRUE\t$expiry\t$name\t$value\n")
                }

                getCookieFile(context).writeText(sb.toString())
            }
            Result.success(cookieMap.size)
        } catch (e: Exception) {
            Result.failure(e)
        }
    }
}
