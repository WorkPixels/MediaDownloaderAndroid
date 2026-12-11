# Media Downloader for Android (Jetpack Compose + yt-dlp + FFmpeg)

A native Android application built with Jetpack Compose that downloads videos, shorts, audio, and transcripts from YouTube, X.com (Twitter), Facebook, and other supported platforms.

---

## Features

- **Multi-Platform Support**: YouTube (videos & Shorts), X.com (Twitter), Facebook (`fb.watch`), Instagram, TikTok, Reddit, and hundreds more.
- **Embedded Engine**: Powered by `yt-dlp` running on an embedded Python runtime and native ARM/x86 `FFmpeg` binaries.
- **Android System "Share" Integration**: Watch any video on YouTube, X, or Facebook -> tap **Share** -> select **Media Downloader** to instantly load the URL.
- **Quality & Formats**:
  - **Best Available** (Highest quality video + audio muxed)
  - **1080p Full HD** (H.264 MP4 with AAC audio)
  - **720p HD** (Optimized H.264 profile for Twitter/X and maximum device compatibility)
  - **Audio Only** (320 kbps High-Quality MP3)
  - **Transcripts & Subtitles** (`.txt` clean text & `.srt` timecoded subtitles)
- **Precision Section Clipping**: Enter start and end timestamps (e.g. `00:15` to `01:30`) to extract and download only the clip without fetching the full video.
- **Real-Time Progress & Console**: Displays percent completed, ETA, download speed, and a scrollable live FFmpeg log console.
- **In-App yt-dlp Updater**: Tap the update icon in the top app bar to fetch the latest extractor definitions without needing to recompile the app.

---

## Project Structure

```
MediaDownloaderAndroid/
├── app/
│   ├── src/main/
│   │   ├── AndroidManifest.xml          # Permissions & Send Intent Filter
│   │   ├── kotlin/com/antigravity/mediadownloader/
│   │   │   ├── MediaApp.kt              # Initializes YoutubeDL & FFmpeg runtimes
│   │   │   ├── MainActivity.kt          # Entry point & intent receiver
│   │   │   ├── data/
│   │   │   │   ├── DownloadModel.kt     # Formats, metadata, and status models
│   │   │   │   └── DownloadRepository.kt # YoutubeDL & FFmpeg execution engine
│   │   │   └── ui/main/
│   │   │       ├── MainScreen.kt        # Jetpack Compose Dark Theme UI
│   │   │       └── MainScreenViewModel.kt # State management & progress flow
├── MediaDownloader.apk                   # Ready-to-install Android APK
├── Install-To-Phone.bat                 # 1-click ADB install to connected device
└── Build-APK.bat                        # 1-click rebuild script
```

---

## Installation to Device

### Method 1: 1-Click ADB Install (via USB)
1. Plug your Android phone into your PC with a USB cable.
2. Enable **USB Debugging** on your phone (*Settings > Developer Options > USB Debugging*).
3. Double-click [`Install-To-Phone.bat`](file:///C:/Users/kennd/.gemini/antigravity/scratch/MediaDownloaderAndroid/Install-To-Phone.bat). It will install and launch the app automatically.

### Method 2: Transfer APK Directly
1. Copy [`MediaDownloader.apk`](file:///C:/Users/kennd/.gemini/antigravity/scratch/MediaDownloaderAndroid/MediaDownloader.apk) to your phone (via USB cable, Google Drive, or local file sharing).
2. Tap the `.apk` on your phone to install (allow "Install from Unknown Sources" if prompted).
