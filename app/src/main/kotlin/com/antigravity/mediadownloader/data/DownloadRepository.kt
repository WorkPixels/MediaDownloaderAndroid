package com.antigravity.mediadownloader.data

import android.content.ContentValues
import android.content.Context
import android.media.MediaScannerConnection
import android.os.Build
import android.os.Environment
import android.provider.MediaStore
import com.yausername.youtubedl_android.YoutubeDL
import com.yausername.youtubedl_android.YoutubeDLRequest
import com.yausername.youtubedl_android.mapper.VideoInfo
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File

class DownloadRepository {

    suspend fun fetchMediaInfo(
        url: String,
        cookiesFilePath: String? = null
    ): Result<MediaMetadata> = withContext(Dispatchers.IO) {
        try {
            val request = YoutubeDLRequest(url)
            if (!cookiesFilePath.isNullOrBlank()) {
                request.addOption("--cookies", cookiesFilePath)
            }
            val videoInfo: VideoInfo = YoutubeDL.getInstance().getInfo(request)
            val platform = detectPlatform(url)
            val durationSec = videoInfo.duration
            val durationStr = if (durationSec > 0) {
                val mins = durationSec / 60
                val secs = durationSec % 60
                String.format("%02d:%02d", mins, secs)
            } else null

            Result.success(
                MediaMetadata(
                    title = videoInfo.title ?: "Media File",
                    author = videoInfo.uploader ?: "Unknown Creator",
                    thumbnailUrl = videoInfo.thumbnail,
                    durationText = durationStr,
                    url = url,
                    platform = platform
                )
            )
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    suspend fun downloadMedia(
        context: Context,
        url: String,
        format: DownloadFormat,
        clipStart: String?,
        clipEnd: String?,
        processId: String,
        cookiesFilePath: String? = null,
        onProgress: (progress: Float, eta: Long, line: String) -> Unit
    ): Result<String> = withContext(Dispatchers.IO) {
        val stagingDir = File(context.cacheDir, "dl_staging/$processId").apply { mkdirs() }
        try {
            val request = YoutubeDLRequest(url)
            request.addOption("-o", "${stagingDir.absolutePath}/%(title).80s [%(id)s].%(ext)s")
            request.addOption("--windows-filenames")
            request.addOption("--trim-filenames", "80")
            request.addOption("--no-mtime")
            request.addOption("--force-overwrites")
            if (!cookiesFilePath.isNullOrBlank()) {
                request.addOption("--cookies", cookiesFilePath)
            }

            when (format) {
                DownloadFormat.BEST -> {
                    request.addOption("-f", "bestvideo[vcodec^=avc1][ext=mp4]+bestaudio[ext=m4a]/bestvideo[ext=mp4]+bestaudio[ext=m4a]/bestvideo+bestaudio/best")
                    request.addOption("--merge-output-format", "mp4")
                    request.addOption("--postprocessor-args", "Merger:-c:v libx264 -preset veryfast -crf 20 -c:a aac -b:a 192k -pix_fmt yuv420p -movflags +faststart")
                }
                DownloadFormat.P1080 -> {
                    request.addOption("-S", "vcodec:h264,res:1080,acodec:m4a")
                    request.addOption("--merge-output-format", "mp4")
                    request.addOption("--postprocessor-args", "Merger:-c:v libx264 -preset veryfast -crf 20 -c:a aac -b:a 192k -pix_fmt yuv420p -movflags +faststart")
                }
                DownloadFormat.P720 -> {
                    request.addOption("-S", "vcodec:h264,res:720,acodec:m4a")
                    request.addOption("--merge-output-format", "mp4")
                    request.addOption("--postprocessor-args", "Merger:-c:v libx264 -preset veryfast -crf 20 -c:a aac -b:a 192k -pix_fmt yuv420p -movflags +faststart")
                }
                DownloadFormat.AUDIO_MP3 -> {
                    request.addOption("-x")
                    request.addOption("--audio-format", "mp3")
                    request.addOption("--audio-quality", "320K")
                }
                DownloadFormat.TRANSCRIPT_TXT -> {
                    request.addOption("--write-subs")
                    request.addOption("--write-auto-subs")
                    request.addOption("--sub-lang", "en.*,en")
                    request.addOption("--sub-format", "vtt")
                    request.addOption("--skip-download")
                }
                DownloadFormat.TRANSCRIPT_SRT -> {
                    request.addOption("--write-subs")
                    request.addOption("--write-auto-subs")
                    request.addOption("--sub-lang", "en.*,en")
                    request.addOption("--sub-format", "srt")
                    request.addOption("--skip-download")
                }
            }

            // Optional Section Clipping
            if (!clipStart.isNullOrBlank() && !clipEnd.isNullOrBlank()) {
                request.addOption("--download-sections", "*$clipStart-$clipEnd")
                request.addOption("--force-keyframes-at-cuts")
            }

            val response = YoutubeDL.getInstance().execute(request, processId) { progress, eta, line ->
                onProgress(progress, eta, line)
            }

            if (response.exitCode != 0) {
                val errMsg = response.err.ifBlank { "yt-dlp failed (exit code ${response.exitCode})" }
                return@withContext Result.failure(IllegalStateException(errMsg))
            }

            val outputFiles = stagingDir.listFiles()?.filter {
                it.isFile &&
                    it.length() > 0 &&
                    !it.name.endsWith(".part") &&
                    !it.name.endsWith(".ytdl") &&
                    !it.name.endsWith(".tmp")
            } ?: emptyList()

            if (outputFiles.isEmpty()) {
                return@withContext Result.failure(
                    IllegalStateException("No output file was created. Check the Activity Log for errors.")
                )
            }

            val savedNames = mutableListOf<String>()
            for (file in outputFiles) {
                saveFileToPublicDownloads(context, file)
                savedNames.add(file.name)
            }

            Result.success("Saved to Downloads: ${savedNames.joinToString(", ")}")
        } catch (e: Exception) {
            Result.failure(e)
        } finally {
            stagingDir.deleteRecursively()
        }
    }

    private fun saveFileToPublicDownloads(context: Context, sourceFile: File) {
        val ext = sourceFile.extension.lowercase()
        val mimeType = when (ext) {
            "mp4" -> "video/mp4"
            "mp3" -> "audio/mpeg"
            "m4a" -> "audio/mp4"
            "srt" -> "application/x-subrip"
            "vtt" -> "text/vtt"
            "txt" -> "text/plain"
            else -> "application/octet-stream"
        }

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            val values = ContentValues().apply {
                put(MediaStore.Downloads.DISPLAY_NAME, sourceFile.name)
                put(MediaStore.Downloads.MIME_TYPE, mimeType)
                put(MediaStore.Downloads.RELATIVE_PATH, Environment.DIRECTORY_DOWNLOADS)
                put(MediaStore.Downloads.IS_PENDING, 1)
            }
            val resolver = context.contentResolver
            val uri = resolver.insert(MediaStore.Downloads.EXTERNAL_CONTENT_URI, values)
                ?: throw IllegalStateException("Failed to create MediaStore entry for ${sourceFile.name}")
            try {
                resolver.openOutputStream(uri)?.use { out ->
                    sourceFile.inputStream().use { input ->
                        input.copyTo(out)
                    }
                } ?: throw IllegalStateException("Failed to open output stream for ${sourceFile.name}")
                values.clear()
                values.put(MediaStore.Downloads.IS_PENDING, 0)
                resolver.update(uri, values, null, null)
            } catch (e: Exception) {
                resolver.delete(uri, null, null)
                throw e
            }
        } else {
            @Suppress("DEPRECATION")
            val downloadDir = Environment.getExternalStoragePublicDirectory(Environment.DIRECTORY_DOWNLOADS)
            if (!downloadDir.exists()) downloadDir.mkdirs()
            val destFile = File(downloadDir, sourceFile.name)
            sourceFile.copyTo(destFile, overwrite = true)
            MediaScannerConnection.scanFile(context, arrayOf(destFile.absolutePath), arrayOf(mimeType), null)
        }
    }

    suspend fun updateEngine(context: Context): Result<String> = withContext(Dispatchers.IO) {
        try {
            val status = YoutubeDL.getInstance().updateYoutubeDL(context, YoutubeDL.UpdateChannel._STABLE)
            Result.success("yt-dlp updated: ${status?.name ?: "Current"}")
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    fun detectPlatform(url: String): String {
        val lower = url.lowercase()
        return when {
            lower.contains("youtube.com") || lower.contains("youtu.be") -> "YouTube"
            lower.contains("twitter.com") || lower.contains("x.com") -> "X (Twitter)"
            lower.contains("facebook.com") || lower.contains("fb.watch") -> "Facebook"
            lower.contains("instagram.com") -> "Instagram"
            lower.contains("tiktok.com") -> "TikTok"
            lower.contains("reddit.com") || lower.contains("redd.it") -> "Reddit"
            else -> "Web Media"
        }
    }
}
