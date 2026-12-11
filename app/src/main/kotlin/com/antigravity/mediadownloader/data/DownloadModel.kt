package com.antigravity.mediadownloader.data

enum class DownloadFormat(val displayName: String, val description: String) {
    BEST("Best Available", "Highest quality video + audio muxed (MP4)"),
    P1080("1080p Full HD", "H.264 MP4 with AAC audio"),
    P720("720p HD", "Optimized H.264 (X / Twitter compatible)"),
    AUDIO_MP3("Audio Only", "320 kbps High Quality MP3"),
    TRANSCRIPT_TXT("Transcript (.txt)", "Clean plain text subtitles"),
    TRANSCRIPT_SRT("Subtitles (.srt)", "Timecoded SRT subtitle file")
}

data class MediaMetadata(
    val title: String,
    val author: String,
    val thumbnailUrl: String?,
    val durationText: String?,
    val url: String,
    val platform: String
)

sealed interface DownloadStatus {
    object Idle : DownloadStatus
    data class FetchingInfo(val message: String = "Fetching video details...") : DownloadStatus
    data class InProgress(
        val progress: Float,
        val etaSeconds: Long,
        val speedText: String,
        val currentLog: String
    ) : DownloadStatus
    data class Success(val message: String, val filePath: String? = null) : DownloadStatus
    data class Error(val errorMessage: String) : DownloadStatus
}
