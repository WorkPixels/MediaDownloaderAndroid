package com.antigravity.mediadownloader.ui.main

import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Clear
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.CloudDownload
import androidx.compose.material.icons.filled.ContentPaste
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.ExpandLess
import androidx.compose.material.icons.filled.ExpandMore
import androidx.compose.material.icons.filled.Login
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.SystemUpdate
import androidx.compose.material.icons.filled.UploadFile
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExposedDropdownMenuBox
import androidx.compose.material3.ExposedDropdownMenuDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import coil.compose.AsyncImage
import com.antigravity.mediadownloader.data.DownloadFormat
import com.antigravity.mediadownloader.data.DownloadStatus
import com.antigravity.mediadownloader.data.MediaMetadata

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun MainScreen(
    viewModel: MainScreenViewModel = viewModel(),
    initialUrl: String? = null
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val context = LocalContext.current
    val clipboardManager = LocalClipboardManager.current
    val scrollState = rememberScrollState()

    var showRedditLogin by remember { mutableStateOf(false) }
    var showRemoteUpdateDialog by remember { mutableStateOf(false) }

    val cookieFilePicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri ->
        if (uri != null) {
            viewModel.importCookies(uri)
            Toast.makeText(context, "Importing cookies.txt...", Toast.LENGTH_SHORT).show()
        }
    }

    if (showRedditLogin) {
        RedditLoginDialog(
            onSaveCookies = { currentUrl, onResult ->
                viewModel.saveWebViewCookies(currentUrl, onResult)
            },
            onDismiss = { showRedditLogin = false }
        )
    }

    if (showRemoteUpdateDialog) {
        RemoteUpdateDialog(
            currentVersion = uiState.currentAppVersion,
            repo = uiState.updateRepo,
            updateUiState = uiState.updateUiState,
            onRepoChange = { viewModel.setUpdateRepo(it) },
            onCheck = { viewModel.checkForAppUpdate() },
            onDownloadAndInstall = { viewModel.downloadAndInstallAppUpdate() },
            onDismiss = { showRemoteUpdateDialog = false }
        )
    }

    LaunchedEffect(initialUrl) {
        if (!initialUrl.isNullOrBlank()) {
            viewModel.onUrlChanged(initialUrl)
        }
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = {
                    Column {
                        Text(
                            text = "Media Downloader",
                            style = MaterialTheme.typography.titleLarge.copy(
                                fontWeight = FontWeight.Bold,
                                color = Color(0xFF67B7F7)
                            )
                        )
                        Text(
                            text = "YouTube, X, Facebook, Reddit & Web",
                            style = MaterialTheme.typography.labelSmall.copy(color = Color(0xFF90A4AE))
                        )
                    }
                },
                actions = {
                    IconButton(onClick = { showRemoteUpdateDialog = true }) {
                        Icon(
                            imageVector = Icons.Default.CloudDownload,
                            contentDescription = "Remote App Update",
                            tint = Color(0xFF81C784)
                        )
                    }
                    IconButton(
                        onClick = { viewModel.updateEngine() },
                        enabled = !uiState.isEngineUpdating
                    ) {
                        if (uiState.isEngineUpdating) {
                            CircularProgressIndicator(
                                modifier = Modifier.size(20.dp),
                                strokeWidth = 2.dp,
                                color = Color(0xFF67B7F7)
                            )
                        } else {
                            Icon(
                                imageVector = Icons.Default.SystemUpdate,
                                contentDescription = "Update yt-dlp",
                                tint = Color(0xFF67B7F7)
                            )
                        }
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = Color(0xFF10141F)
                )
            )
        },
        containerColor = Color(0xFF0B0E14)
    ) { innerPadding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .verticalScroll(scrollState)
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            // URL Input Card
            UrlInputCard(
                url = uiState.url,
                platform = uiState.detectedPlatform,
                onUrlChange = { viewModel.onUrlChanged(it) },
                onPaste = {
                    clipboardManager.getText()?.text?.let { clipText ->
                        viewModel.onUrlChanged(clipText)
                    }
                },
                onClear = { viewModel.clearUrl() },
                onFetch = { viewModel.fetchMetadata() }
            )

            // Video Preview Card
            uiState.metadata?.let { meta ->
                MediaPreviewCard(metadata = meta)
            }

            // Quality & Format Card
            FormatSelectionCard(
                selectedFormat = uiState.selectedFormat,
                onFormatSelected = { viewModel.setFormat(it) }
            )

            // Reddit / Cookies Authentication Card
            CookiesAuthCard(
                hasCookies = uiState.hasCookies,
                onSignInReddit = { showRedditLogin = true },
                onImportCookiesFile = { cookieFilePicker.launch(arrayOf("text/plain", "*/*")) },
                onClearCookies = { viewModel.clearCookies() }
            )

            // Optional Section Clipping Card
            ClippingCard(
                enabled = uiState.isClippingEnabled,
                start = uiState.clipStart,
                end = uiState.clipEnd,
                onToggle = { viewModel.setClippingEnabled(it) },
                onStartChange = { viewModel.setClipStart(it) },
                onEndChange = { viewModel.setClipEnd(it) }
            )

            // Progress & Download Action Bar
            DownloadStatusBar(
                status = uiState.downloadStatus,
                progress = uiState.progress,
                onStart = { viewModel.startDownload() },
                onCancel = { viewModel.cancelDownload() }
            )

            // App & Engine Updates Card
            AppUpdatesCard(
                currentVersion = uiState.currentAppVersion,
                isEngineUpdating = uiState.isEngineUpdating,
                onOpenRemoteUpdate = { showRemoteUpdateDialog = true },
                onUpdateEngine = { viewModel.updateEngine() }
            )

            // Activity / FFmpeg Log Console
            LogConsoleCard(
                logs = uiState.logMessages,
                onClear = { viewModel.clearLogs() }
            )
        }
    }
}

@Composable
fun UrlInputCard(
    url: String,
    platform: String,
    onUrlChange: (String) -> Unit,
    onPaste: () -> Unit,
    onClear: () -> Unit,
    onFetch: () -> Unit
) {
    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(12.dp),
        colors = CardDefaults.cardColors(containerColor = Color(0xFF151B27))
    ) {
        Column(modifier = Modifier.padding(14.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "Video or Audio Link:",
                    style = MaterialTheme.typography.labelMedium.copy(
                        color = Color(0xFFE0E0E0),
                        fontWeight = FontWeight.SemiBold
                    )
                )
                if (platform.isNotBlank()) {
                    val badgeBg = if (platform == "Reddit") Color(0xFFFF4500) else Color(0xFF1E2838)
                    val badgeFg = if (platform == "Reddit") Color.White else Color(0xFF81D4FA)
                    Surface(
                        shape = RoundedCornerShape(6.dp),
                        color = badgeBg
                    ) {
                        Text(
                            text = platform,
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp),
                            style = MaterialTheme.typography.labelSmall.copy(
                                color = badgeFg,
                                fontWeight = FontWeight.Bold
                            )
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.height(8.dp))

            OutlinedTextField(
                value = url,
                onValueChange = onUrlChange,
                modifier = Modifier.fillMaxWidth(),
                placeholder = { Text("https://youtube.com/watch?v=... or X or FB", color = Color(0xFF78909C)) },
                singleLine = true,
                shape = RoundedCornerShape(8.dp),
                colors = OutlinedTextFieldDefaults.colors(
                    focusedContainerColor = Color(0xFF1A2233),
                    unfocusedContainerColor = Color(0xFF1A2233),
                    focusedTextColor = Color.White,
                    unfocusedTextColor = Color.White,
                    focusedBorderColor = Color(0xFF67B7F7),
                    unfocusedBorderColor = Color(0xFF2E3B52)
                ),
                trailingIcon = {
                    Row {
                        if (url.isNotEmpty()) {
                            IconButton(onClick = onClear) {
                                Icon(Icons.Default.Clear, contentDescription = "Clear", tint = Color(0xFFB0BEC5))
                            }
                        }
                        IconButton(onClick = onPaste) {
                            Icon(Icons.Default.ContentPaste, contentDescription = "Paste", tint = Color(0xFF67B7F7))
                        }
                    }
                }
            )

            Spacer(modifier = Modifier.height(10.dp))

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.End
            ) {
                OutlinedButton(
                    onClick = onFetch,
                    shape = RoundedCornerShape(8.dp),
                    colors = ButtonDefaults.outlinedButtonColors(contentColor = Color(0xFF67B7F7))
                ) {
                    Icon(Icons.Default.Search, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("Inspect / Preview", fontSize = 13.sp)
                }
            }
        }
    }
}

@Composable
fun MediaPreviewCard(metadata: MediaMetadata) {
    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(12.dp),
        colors = CardDefaults.cardColors(containerColor = Color(0xFF161F2E))
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(12.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            metadata.thumbnailUrl?.let { thumb ->
                AsyncImage(
                    model = thumb,
                    contentDescription = "Thumbnail",
                    modifier = Modifier
                        .size(width = 110.dp, height = 75.dp)
                        .clip(RoundedCornerShape(8.dp)),
                    contentScale = ContentScale.Crop
                )
                Spacer(modifier = Modifier.width(12.dp))
            }

            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = metadata.title,
                    style = MaterialTheme.typography.bodyMedium.copy(
                        color = Color.White,
                        fontWeight = FontWeight.Bold
                    ),
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )
                Spacer(modifier = Modifier.height(4.dp))
                Text(
                    text = metadata.author,
                    style = MaterialTheme.typography.labelSmall.copy(color = Color(0xFF90A4AE)),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                metadata.durationText?.let { dur ->
                    Spacer(modifier = Modifier.height(2.dp))
                    Text(
                        text = "Length: $dur",
                        style = MaterialTheme.typography.labelSmall.copy(color = Color(0xFF81C784))
                    )
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun FormatSelectionCard(
    selectedFormat: DownloadFormat,
    onFormatSelected: (DownloadFormat) -> Unit
) {
    var expanded by remember { mutableStateOf(false) }

    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(12.dp),
        colors = CardDefaults.cardColors(containerColor = Color(0xFF151B27))
    ) {
        Column(modifier = Modifier.padding(14.dp)) {
            Text(
                text = "Download Format & Quality:",
                style = MaterialTheme.typography.labelMedium.copy(
                    color = Color(0xFFE0E0E0),
                    fontWeight = FontWeight.SemiBold
                )
            )

            Spacer(modifier = Modifier.height(8.dp))

            ExposedDropdownMenuBox(
                expanded = expanded,
                onExpandedChange = { expanded = !expanded }
            ) {
                OutlinedTextField(
                    value = "${selectedFormat.displayName} — ${selectedFormat.description}",
                    onValueChange = {},
                    readOnly = true,
                    modifier = Modifier
                        .fillMaxWidth()
                        .menuAnchor(),
                    trailingIcon = { ExposedDropdownMenuDefaults.TrailingIcon(expanded = expanded) },
                    shape = RoundedCornerShape(8.dp),
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedContainerColor = Color(0xFF1A2233),
                        unfocusedContainerColor = Color(0xFF1A2233),
                        focusedTextColor = Color.White,
                        unfocusedTextColor = Color.White,
                        focusedBorderColor = Color(0xFF67B7F7),
                        unfocusedBorderColor = Color(0xFF2E3B52)
                    )
                )

                ExposedDropdownMenu(
                    expanded = expanded,
                    onDismissRequest = { expanded = false },
                    modifier = Modifier.background(Color(0xFF1E2838))
                ) {
                    DownloadFormat.values().forEach { format ->
                        DropdownMenuItem(
                            text = {
                                Column {
                                    Text(
                                        text = format.displayName,
                                        style = MaterialTheme.typography.bodyMedium.copy(
                                            color = Color.White,
                                            fontWeight = FontWeight.Bold
                                        )
                                    )
                                    Text(
                                        text = format.description,
                                        style = MaterialTheme.typography.labelSmall.copy(
                                            color = Color(0xFF90A4AE)
                                        )
                                    )
                                }
                            },
                            onClick = {
                                onFormatSelected(format)
                                expanded = false
                            }
                        )
                    }
                }
            }
        }
    }
}

@Composable
fun ClippingCard(
    enabled: Boolean,
    start: String,
    end: String,
    onToggle: (Boolean) -> Unit,
    onStartChange: (String) -> Unit,
    onEndChange: (String) -> Unit
) {
    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(12.dp),
        colors = CardDefaults.cardColors(containerColor = Color(0xFF151B27))
    ) {
        Column(modifier = Modifier.padding(14.dp)) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable { onToggle(!enabled) },
                verticalAlignment = Alignment.CenterVertically
            ) {
                Checkbox(checked = enabled, onCheckedChange = onToggle)
                Spacer(modifier = Modifier.width(8.dp))
                Column {
                    Text(
                        text = "Clip Specific Section (FFmpeg Precision Cut)",
                        style = MaterialTheme.typography.bodyMedium.copy(
                            color = Color.White,
                            fontWeight = FontWeight.SemiBold
                        )
                    )
                    Text(
                        text = "Download only selected seconds or minutes",
                        style = MaterialTheme.typography.labelSmall.copy(color = Color(0xFF90A4AE))
                    )
                }
            }

            AnimatedVisibility(visible = enabled) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(top = 10.dp),
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    OutlinedTextField(
                        value = start,
                        onValueChange = onStartChange,
                        modifier = Modifier.weight(1f),
                        label = { Text("Start (e.g. 00:30)", color = Color(0xFF90A4AE)) },
                        singleLine = true,
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedContainerColor = Color(0xFF1A2233),
                            unfocusedContainerColor = Color(0xFF1A2233),
                            focusedTextColor = Color.White,
                            unfocusedTextColor = Color.White
                        )
                    )
                    OutlinedTextField(
                        value = end,
                        onValueChange = onEndChange,
                        modifier = Modifier.weight(1f),
                        label = { Text("End (e.g. 01:45)", color = Color(0xFF90A4AE)) },
                        singleLine = true,
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedContainerColor = Color(0xFF1A2233),
                            unfocusedContainerColor = Color(0xFF1A2233),
                            focusedTextColor = Color.White,
                            unfocusedTextColor = Color.White
                        )
                    )
                }
            }
        }
    }
}

@Composable
fun DownloadStatusBar(
    status: DownloadStatus,
    progress: Float,
    onStart: () -> Unit,
    onCancel: () -> Unit
) {
    val isDownloading = status is DownloadStatus.InProgress

    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(12.dp),
        colors = CardDefaults.cardColors(containerColor = Color(0xFF151B27))
    ) {
        Column(modifier = Modifier.padding(14.dp)) {
            // Status text & percent
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = when (status) {
                        is DownloadStatus.Idle -> "Ready to download"
                        is DownloadStatus.FetchingInfo -> status.message
                        is DownloadStatus.InProgress -> "Downloading..."
                        is DownloadStatus.Success -> "Download Finished!"
                        is DownloadStatus.Error -> "Error: ${status.errorMessage}"
                    },
                    style = MaterialTheme.typography.bodyMedium.copy(
                        color = when (status) {
                            is DownloadStatus.Success -> Color(0xFF81C784)
                            is DownloadStatus.Error -> Color(0xFFE57373)
                            is DownloadStatus.InProgress -> Color(0xFF67B7F7)
                            else -> Color(0xFFB0BEC5)
                        },
                        fontWeight = FontWeight.SemiBold
                    ),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f)
                )

                if (isDownloading) {
                    Text(
                        text = "${(progress * 100).toInt()}%",
                        style = MaterialTheme.typography.bodyMedium.copy(
                            color = Color(0xFF67B7F7),
                            fontWeight = FontWeight.Bold
                        )
                    )
                }
            }

            Spacer(modifier = Modifier.height(8.dp))

            LinearProgressIndicator(
                progress = { progress },
                modifier = Modifier
                    .fillMaxWidth()
                    .height(6.dp)
                    .clip(RoundedCornerShape(3.dp)),
                color = Color(0xFF67B7F7),
                trackColor = Color(0xFF1E2838)
            )

            Spacer(modifier = Modifier.height(14.dp))

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Button(
                    onClick = onStart,
                    enabled = !isDownloading,
                    modifier = Modifier.weight(1f),
                    shape = RoundedCornerShape(8.dp),
                    colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF2E7D32))
                ) {
                    Icon(Icons.Default.Download, contentDescription = null)
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("Start Download", fontWeight = FontWeight.Bold)
                }

                if (isDownloading) {
                    Button(
                        onClick = onCancel,
                        shape = RoundedCornerShape(8.dp),
                        colors = ButtonDefaults.buttonColors(containerColor = Color(0xFFC62828))
                    ) {
                        Icon(Icons.Default.Close, contentDescription = null)
                        Spacer(modifier = Modifier.width(4.dp))
                        Text("Cancel")
                    }
                }
            }
        }
    }
}

@Composable
fun LogConsoleCard(
    logs: List<String>,
    onClear: () -> Unit
) {
    var expanded by remember { mutableStateOf(true) }
    val listState = rememberLazyListState()

    LaunchedEffect(logs.size) {
        if (logs.isNotEmpty()) {
            listState.animateScrollToItem(logs.size - 1)
        }
    }

    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(12.dp),
        colors = CardDefaults.cardColors(containerColor = Color(0xFF0F131C))
    ) {
        Column(modifier = Modifier.padding(12.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.clickable { expanded = !expanded }
                ) {
                    Icon(
                        imageVector = if (expanded) Icons.Default.ExpandLess else Icons.Default.ExpandMore,
                        contentDescription = null,
                        tint = Color(0xFF90A4AE),
                        modifier = Modifier.size(20.dp)
                    )
                    Spacer(modifier = Modifier.width(4.dp))
                    Text(
                        text = "Activity & FFmpeg Console (${logs.size})",
                        style = MaterialTheme.typography.labelMedium.copy(
                            color = Color(0xFFB0BEC5),
                            fontWeight = FontWeight.SemiBold
                        )
                    )
                }

                Text(
                    text = "Clear",
                    style = MaterialTheme.typography.labelSmall.copy(color = Color(0xFF67B7F7)),
                    modifier = Modifier
                        .clickable { onClear() }
                        .padding(4.dp)
                )
            }

            AnimatedVisibility(visible = expanded) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(160.dp)
                        .padding(top = 8.dp)
                        .background(Color(0xFF07090D), RoundedCornerShape(6.dp))
                        .border(1.dp, Color(0xFF1E2838), RoundedCornerShape(6.dp))
                        .padding(8.dp)
                ) {
                    LazyColumn(
                        state = listState,
                        modifier = Modifier.fillMaxSize()
                    ) {
                        items(logs) { log ->
                            Text(
                                text = log,
                                style = MaterialTheme.typography.bodySmall.copy(
                                    fontFamily = FontFamily.Monospace,
                                    fontSize = 11.sp,
                                    color = if (log.contains("Error", ignoreCase = true)) Color(0xFFEF5350)
                                    else if (log.contains("Loaded", ignoreCase = true) || log.contains("Finished", ignoreCase = true)) Color(0xFF81C784)
                                    else Color(0xFFB0BEC5)
                                )
                            )
                        }
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun CookiesAuthCard(
    hasCookies: Boolean,
    onSignInReddit: () -> Unit,
    onImportCookiesFile: () -> Unit,
    onClearCookies: () -> Unit
) {
    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(12.dp),
        colors = CardDefaults.cardColors(containerColor = Color(0xFF151B27))
    ) {
        Column(modifier = Modifier.padding(14.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "Reddit / Private Cookies:",
                    style = MaterialTheme.typography.labelMedium.copy(
                        color = Color(0xFFE0E0E0),
                        fontWeight = FontWeight.SemiBold
                    )
                )
                Surface(
                    shape = RoundedCornerShape(6.dp),
                    color = if (hasCookies) Color(0xFF1B3B2B) else Color(0xFF262E3D)
                ) {
                    Text(
                        text = if (hasCookies) "Cookies Active" else "Not Set",
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp),
                        style = MaterialTheme.typography.labelSmall.copy(
                            color = if (hasCookies) Color(0xFF81C784) else Color(0xFF90A4AE),
                            fontWeight = FontWeight.Bold
                        )
                    )
                }
            }

            Spacer(modifier = Modifier.height(10.dp))

            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Button(
                    onClick = onSignInReddit,
                    shape = RoundedCornerShape(8.dp),
                    colors = ButtonDefaults.buttonColors(containerColor = Color(0xFFFF4500))
                ) {
                    Icon(Icons.Default.Login, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("Sign in to Reddit", color = Color.White, fontSize = 13.sp)
                }

                OutlinedButton(
                    onClick = onImportCookiesFile,
                    shape = RoundedCornerShape(8.dp),
                    colors = ButtonDefaults.outlinedButtonColors(contentColor = Color(0xFF67B7F7))
                ) {
                    Icon(Icons.Default.UploadFile, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("Import cookies.txt", fontSize = 13.sp)
                }

                if (hasCookies) {
                    OutlinedButton(
                        onClick = onClearCookies,
                        shape = RoundedCornerShape(8.dp),
                        colors = ButtonDefaults.outlinedButtonColors(contentColor = Color(0xFFEF5350))
                    ) {
                        Icon(Icons.Default.Close, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(modifier = Modifier.width(4.dp))
                        Text("Clear", fontSize = 13.sp)
                    }
                }
            }
        }
    }
}

@Composable
fun RemoteUpdateDialog(
    currentVersion: String,
    repo: String,
    updateUiState: UpdateUiState,
    onRepoChange: (String) -> Unit,
    onCheck: () -> Unit,
    onDownloadAndInstall: () -> Unit,
    onDismiss: () -> Unit
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = Color(0xFF151B27),
        titleContentColor = Color.White,
        textContentColor = Color(0xFFE0E0E0),
        title = {
            Column {
                Text("Remote App Update", fontWeight = FontWeight.Bold)
                Text(
                    text = "Installed: v$currentVersion",
                    style = MaterialTheme.typography.labelSmall.copy(color = Color(0xFF90A4AE))
                )
            }
        },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text(
                    text = "GitHub Repository (owner/repo):",
                    style = MaterialTheme.typography.labelMedium
                )
                OutlinedTextField(
                    value = repo,
                    onValueChange = onRepoChange,
                    placeholder = { Text("username/MediaDownloaderAndroid", color = Color(0xFF78909C)) },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedContainerColor = Color(0xFF1A2233),
                        unfocusedContainerColor = Color(0xFF1A2233),
                        focusedTextColor = Color.White,
                        unfocusedTextColor = Color.White
                    )
                )

                when (updateUiState) {
                    is UpdateUiState.Idle -> Unit
                    is UpdateUiState.Checking -> {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            CircularProgressIndicator(modifier = Modifier.size(18.dp), strokeWidth = 2.dp)
                            Spacer(modifier = Modifier.width(8.dp))
                            Text("Checking GitHub Releases...", fontSize = 13.sp)
                        }
                    }
                    is UpdateUiState.UpToDate -> {
                        Text(
                            text = "You are on the latest version (v${updateUiState.version}).",
                            color = Color(0xFF81C784),
                            fontSize = 13.sp
                        )
                    }
                    is UpdateUiState.Available -> {
                        Text(
                            text = "New version available: ${updateUiState.info.latestVersion}",
                            color = Color(0xFF81C784),
                            fontWeight = FontWeight.Bold,
                            fontSize = 14.sp
                        )
                        Text(
                            text = updateUiState.info.releaseNotes,
                            color = Color(0xFFB0BEC5),
                            fontSize = 12.sp,
                            maxLines = 4,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                    is UpdateUiState.Downloading -> {
                        Text("Downloading APK... ${(updateUiState.progress * 100).toInt()}%", fontSize = 13.sp)
                        LinearProgressIndicator(
                            progress = { updateUiState.progress },
                            modifier = Modifier.fillMaxWidth()
                        )
                    }
                    is UpdateUiState.Error -> {
                        Text(
                            text = updateUiState.message,
                            color = Color(0xFFEF5350),
                            fontSize = 13.sp
                        )
                    }
                }
            }
        },
        confirmButton = {
            if (updateUiState is UpdateUiState.Available) {
                Button(
                    onClick = onDownloadAndInstall,
                    colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF81C784))
                ) {
                    Text("Download & Install", color = Color(0xFF0B0E14), fontWeight = FontWeight.Bold)
                }
            } else {
                Button(
                    onClick = onCheck,
                    enabled = updateUiState !is UpdateUiState.Checking && updateUiState !is UpdateUiState.Downloading
                ) {
                    Text("Check for Update")
                }
            }
        },
        dismissButton = {
            OutlinedButton(onClick = onDismiss) {
                Text("Close", color = Color(0xFFB0BEC5))
            }
        }
    )
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun AppUpdatesCard(
    currentVersion: String,
    isEngineUpdating: Boolean,
    onOpenRemoteUpdate: () -> Unit,
    onUpdateEngine: () -> Unit
) {
    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(12.dp),
        colors = CardDefaults.cardColors(containerColor = Color(0xFF151B27))
    ) {
        Column(modifier = Modifier.padding(14.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "App & Engine Updates:",
                    style = MaterialTheme.typography.labelMedium.copy(
                        color = Color(0xFFE0E0E0),
                        fontWeight = FontWeight.SemiBold
                    )
                )
                Surface(
                    shape = RoundedCornerShape(6.dp),
                    color = Color(0xFF1E2838)
                ) {
                    Text(
                        text = "v$currentVersion",
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp),
                        style = MaterialTheme.typography.labelSmall.copy(
                            color = Color(0xFF81C784),
                            fontWeight = FontWeight.Bold
                        )
                    )
                }
            }

            Spacer(modifier = Modifier.height(10.dp))

            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Button(
                    onClick = onOpenRemoteUpdate,
                    shape = RoundedCornerShape(8.dp),
                    colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF81C784))
                ) {
                    Icon(
                        Icons.Default.CloudDownload,
                        contentDescription = null,
                        tint = Color(0xFF0B0E14),
                        modifier = Modifier.size(16.dp)
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(
                        text = "Remote App Update",
                        color = Color(0xFF0B0E14),
                        fontWeight = FontWeight.Bold,
                        fontSize = 13.sp
                    )
                }

                OutlinedButton(
                    onClick = onUpdateEngine,
                    enabled = !isEngineUpdating,
                    shape = RoundedCornerShape(8.dp),
                    colors = ButtonDefaults.outlinedButtonColors(contentColor = Color(0xFF67B7F7))
                ) {
                    Icon(Icons.Default.SystemUpdate, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(
                        text = if (isEngineUpdating) "Updating yt-dlp..." else "Update yt-dlp",
                        fontSize = 13.sp
                    )
                }
            }
        }
    }
}
