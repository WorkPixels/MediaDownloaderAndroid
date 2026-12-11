package com.antigravity.mediadownloader.ui.main

import android.app.Application
import android.net.Uri
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.antigravity.mediadownloader.BuildConfig
import com.antigravity.mediadownloader.data.AppUpdater
import com.antigravity.mediadownloader.data.CookieManagerHelper
import com.antigravity.mediadownloader.data.DownloadFormat
import com.antigravity.mediadownloader.data.DownloadRepository
import com.antigravity.mediadownloader.data.DownloadStatus
import com.antigravity.mediadownloader.data.MediaMetadata
import com.antigravity.mediadownloader.data.UpdateCheckResult
import com.yausername.youtubedl_android.YoutubeDL
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.UUID

sealed interface UpdateUiState {
    data object Idle : UpdateUiState
    data object Checking : UpdateUiState
    data class Available(val info: UpdateCheckResult.UpdateAvailable) : UpdateUiState
    data class Downloading(val progress: Float) : UpdateUiState
    data class UpToDate(val version: String) : UpdateUiState
    data class Error(val message: String) : UpdateUiState
}

data class MainUiState(
    val url: String = "",
    val detectedPlatform: String = "",
    val metadata: MediaMetadata? = null,
    val selectedFormat: DownloadFormat = DownloadFormat.BEST,
    val isClippingEnabled: Boolean = false,
    val clipStart: String = "",
    val clipEnd: String = "",
    val downloadStatus: DownloadStatus = DownloadStatus.Idle,
    val progress: Float = 0f,
    val logMessages: List<String> = emptyList(),
    val isEngineUpdating: Boolean = false,
    val hasCookies: Boolean = false,
    val updateRepo: String = "",
    val updateUiState: UpdateUiState = UpdateUiState.Idle,
    val currentAppVersion: String = BuildConfig.VERSION_NAME
)

class MainScreenViewModel @JvmOverloads constructor(
    application: Application,
    private val repository: DownloadRepository = DownloadRepository()
) : AndroidViewModel(application) {

    private val _uiState = MutableStateFlow(MainUiState())
    val uiState: StateFlow<MainUiState> = _uiState.asStateFlow()

    private var activeJob: Job? = null
    private var activeProcessId: String? = null
    private val timeFormat = SimpleDateFormat("HH:mm:ss", Locale.getDefault())

    init {
        val app = getApplication<Application>()
        _uiState.update {
            it.copy(
                hasCookies = CookieManagerHelper.hasCookies(app),
                updateRepo = AppUpdater.getSavedRepo(app)
            )
        }
        addLog("Media Downloader v${BuildConfig.VERSION_NAME} ready. Engine: yt-dlp + FFmpeg")
    }

    fun onUrlChanged(newUrl: String) {
        val trimmed = newUrl.trim()
        val platform = repository.detectPlatform(trimmed)
        _uiState.update {
            it.copy(
                url = trimmed,
                detectedPlatform = platform,
                metadata = if (trimmed.isEmpty()) null else it.metadata
            )
        }
        if (trimmed.startsWith("http://") || trimmed.startsWith("https://")) {
            fetchMetadata(trimmed)
        }
    }

    fun clearUrl() {
        _uiState.update {
            it.copy(
                url = "",
                detectedPlatform = "",
                metadata = null,
                downloadStatus = DownloadStatus.Idle,
                progress = 0f
            )
        }
        addLog("URL cleared.")
    }

    fun setFormat(format: DownloadFormat) {
        _uiState.update { it.copy(selectedFormat = format) }
        addLog("Selected format: ${format.displayName}")
    }

    fun setClippingEnabled(enabled: Boolean) {
        _uiState.update { it.copy(isClippingEnabled = enabled) }
    }

    fun setClipStart(start: String) {
        _uiState.update { it.copy(clipStart = start) }
    }

    fun setClipEnd(end: String) {
        _uiState.update { it.copy(clipEnd = end) }
    }

    fun fetchMetadata(url: String = _uiState.value.url) {
        if (url.isBlank()) return
        viewModelScope.launch {
            _uiState.update { it.copy(downloadStatus = DownloadStatus.FetchingInfo("Fetching video info...")) }
            addLog("Fetching metadata for: $url")
            val cookiesPath = CookieManagerHelper.getCookieFilePath(getApplication())
            val result = repository.fetchMediaInfo(url, cookiesPath)
            result.onSuccess { meta ->
                _uiState.update {
                    it.copy(
                        metadata = meta,
                        downloadStatus = DownloadStatus.Idle
                    )
                }
                addLog("Loaded: ${meta.title} (${meta.author})")
            }.onFailure { err ->
                _uiState.update { it.copy(downloadStatus = DownloadStatus.Idle) }
                addLog("Could not pre-fetch metadata: ${err.localizedMessage ?: "Unknown error"}")
            }
        }
    }

    fun startDownload() {
        val state = _uiState.value
        if (state.url.isBlank()) {
            addLog("Error: No URL provided.")
            return
        }

        activeJob?.cancel()
        val processId = UUID.randomUUID().toString()
        activeProcessId = processId

        activeJob = viewModelScope.launch {
            _uiState.update {
                it.copy(
                    downloadStatus = DownloadStatus.InProgress(0f, 0, "", "Starting download..."),
                    progress = 0f
                )
            }
            addLog("Starting download: ${state.selectedFormat.displayName}")

            val cookiesPath = CookieManagerHelper.getCookieFilePath(getApplication())
            val result = repository.downloadMedia(
                context = getApplication(),
                url = state.url,
                format = state.selectedFormat,
                clipStart = if (state.isClippingEnabled) state.clipStart else null,
                clipEnd = if (state.isClippingEnabled) state.clipEnd else null,
                processId = processId,
                cookiesFilePath = cookiesPath,
                onProgress = { prog, eta, line ->
                    _uiState.update {
                        it.copy(
                            progress = prog / 100f,
                            downloadStatus = DownloadStatus.InProgress(
                                progress = prog,
                                etaSeconds = eta,
                                speedText = "",
                                currentLog = line
                            )
                        )
                    }
                    if (line.isNotBlank()) {
                        addLog(line)
                    }
                }
            )

            result.onSuccess { msg ->
                _uiState.update {
                    it.copy(
                        downloadStatus = DownloadStatus.Success(msg),
                        progress = 1f
                    )
                }
                addLog(msg)
            }.onFailure { err ->
                _uiState.update {
                    it.copy(
                        downloadStatus = DownloadStatus.Error(err.localizedMessage ?: "Download failed"),
                        progress = 0f
                    )
                }
                addLog("Download Error: ${err.localizedMessage}")
            }
        }
    }

    fun cancelDownload() {
        activeProcessId?.let { id ->
            try {
                YoutubeDL.getInstance().destroyProcessById(id)
            } catch (ignored: Exception) {}
        }
        activeJob?.cancel()
        activeJob = null
        _uiState.update {
            it.copy(
                downloadStatus = DownloadStatus.Idle,
                progress = 0f
            )
        }
        addLog("Download cancelled by user.")
    }

    fun updateEngine() {
        viewModelScope.launch {
            _uiState.update { it.copy(isEngineUpdating = true) }
            addLog("Checking for yt-dlp updates...")
            val res = repository.updateEngine(getApplication())
            res.onSuccess { msg ->
                addLog(msg)
            }.onFailure { err ->
                addLog("Update check failed: ${err.localizedMessage}")
            }
            _uiState.update { it.copy(isEngineUpdating = false) }
        }
    }

    fun clearLogs() {
        _uiState.update { it.copy(logMessages = emptyList()) }
    }

    fun saveWebViewCookies(
        currentUrl: String? = null,
        onResult: (Boolean, String) -> Unit = { _, _ -> }
    ) {
        viewModelScope.launch {
            val app = getApplication<Application>()
            val res = CookieManagerHelper.exportWebViewCookiesToFile(app, listOfNotNull(currentUrl))
            res.onSuccess { count ->
                _uiState.update { it.copy(hasCookies = true) }
                val msg = "Saved $count Reddit cookies."
                addLog("$msg Ready for authenticated downloads.")
                onResult(true, msg)
            }.onFailure { err ->
                val msg = err.localizedMessage ?: "Could not save cookies."
                addLog("Cookie save failed: $msg")
                onResult(false, msg)
            }
        }
    }

    fun importCookies(uri: Uri) {
        viewModelScope.launch {
            val app = getApplication<Application>()
            val res = CookieManagerHelper.importCookiesFromUri(app, uri)
            res.onSuccess { msg ->
                _uiState.update { it.copy(hasCookies = CookieManagerHelper.hasCookies(app)) }
                addLog(msg)
            }.onFailure { err ->
                addLog("Cookie import failed: ${err.localizedMessage}")
            }
        }
    }

    fun clearCookies() {
        val app = getApplication<Application>()
        CookieManagerHelper.clearCookies(app)
        _uiState.update { it.copy(hasCookies = false) }
        addLog("Cleared saved cookies.")
    }

    fun setUpdateRepo(repo: String) {
        _uiState.update { it.copy(updateRepo = repo) }
        AppUpdater.saveRepo(getApplication(), repo)
    }

    fun checkForAppUpdate() {
        val repo = _uiState.value.updateRepo.trim()
        AppUpdater.saveRepo(getApplication(), repo)
        viewModelScope.launch {
            _uiState.update { it.copy(updateUiState = UpdateUiState.Checking) }
            addLog("Checking GitHub Releases ($repo) for app updates...")
            when (val res = AppUpdater.checkForUpdate(repo, BuildConfig.VERSION_NAME)) {
                is UpdateCheckResult.UpdateAvailable -> {
                    _uiState.update { it.copy(updateUiState = UpdateUiState.Available(res)) }
                    addLog("Update available: ${res.latestVersion} (${res.apkName})")
                }
                is UpdateCheckResult.UpToDate -> {
                    _uiState.update { it.copy(updateUiState = UpdateUiState.UpToDate(res.currentVersion)) }
                    addLog("App is up to date (v${res.currentVersion}).")
                }
                is UpdateCheckResult.Error -> {
                    _uiState.update { it.copy(updateUiState = UpdateUiState.Error(res.message)) }
                    addLog("Update check failed: ${res.message}")
                }
            }
        }
    }

    fun downloadAndInstallAppUpdate() {
        val state = _uiState.value.updateUiState
        val available = (state as? UpdateUiState.Available)?.info ?: return
        val app = getApplication<Application>()
        viewModelScope.launch {
            _uiState.update { it.copy(updateUiState = UpdateUiState.Downloading(0f)) }
            addLog("Downloading update ${available.latestVersion}...")
            val dlRes = AppUpdater.downloadApk(app, available.apkDownloadUrl) { prog ->
                _uiState.update { it.copy(updateUiState = UpdateUiState.Downloading(prog)) }
            }
            dlRes.onSuccess { apkFile ->
                addLog("Update downloaded. Launching Android installer...")
                val installRes = AppUpdater.installApk(app, apkFile)
                installRes.onSuccess {
                    _uiState.update { it.copy(updateUiState = UpdateUiState.Available(available)) }
                }.onFailure { err ->
                    _uiState.update {
                        it.copy(updateUiState = UpdateUiState.Error(err.localizedMessage ?: "Install failed"))
                    }
                    addLog("Install notice: ${err.localizedMessage}")
                }
            }.onFailure { err ->
                _uiState.update {
                    it.copy(updateUiState = UpdateUiState.Error(err.localizedMessage ?: "Download failed"))
                }
                addLog("Update download failed: ${err.localizedMessage}")
            }
        }
    }

    private fun addLog(message: String) {
        val timestamp = timeFormat.format(Date())
        _uiState.update {
            val list = it.logMessages.takeLast(100).toMutableList()
            list.add("[$timestamp] $message")
            it.copy(logMessages = list)
        }
    }
}
