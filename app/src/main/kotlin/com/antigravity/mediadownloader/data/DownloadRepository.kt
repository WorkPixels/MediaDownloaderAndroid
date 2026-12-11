package com.antigravity.mediadownloader.data

import android.content.Context
import android.os.Environment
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
        url: String,
        format: DownloadFormat,
        clipStart: String?,
        clipEnd: String?,
        processId: String,
        cookiesFilePath: String? = null,
        onProgress: (progress: Float, eta: Long, line: String) -> Unit
    ): Result<String> = withContext(Dispatchers.IO) {
        try {
            val downloadDir = Environment.getExternalStoragePublicDirectory(Environment.DIRECTORY_DOWNLOADS)
            if (!downloadDir.exists()) {
                downloadDir.mkdirs()
            }

            val request = YoutubeDLRequest(url)
            request.addOption("-o", "${downloadDir.absolutePath}/%(title).80s [%(id)s].%(ext)s")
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

            Result.success("Download completed successfully! Saved to Downloads folder.")
        } catch (e: Exception) {
            Result.failure(e)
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
