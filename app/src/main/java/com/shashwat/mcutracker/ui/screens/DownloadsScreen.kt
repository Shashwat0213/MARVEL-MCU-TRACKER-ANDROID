package com.shashwat.mcutracker.ui.screens

import android.net.Uri
import android.provider.OpenableColumns
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.CheckCircle
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.DeleteOutline
import androidx.compose.material.icons.outlined.Download
import androidx.compose.material.icons.outlined.ErrorOutline
import androidx.compose.material.icons.outlined.FolderOpen
import androidx.compose.material.icons.outlined.OpenInNew
import androidx.compose.material.icons.outlined.Pause
import androidx.compose.material.icons.outlined.PlayArrow
import androidx.compose.material.icons.outlined.Refresh
import androidx.compose.material.icons.outlined.SaveAlt
import androidx.compose.material.icons.outlined.SystemUpdate
import androidx.compose.material.icons.outlined.VideoLibrary
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.shashwat.mcutracker.data.AppDownloadTask
import com.shashwat.mcutracker.data.AppDownloader
import com.shashwat.mcutracker.data.DownloadEntry
import com.shashwat.mcutracker.data.DownloadMetrics
import com.shashwat.mcutracker.data.DownloadSaveLocation
import com.shashwat.mcutracker.data.DownloadTracker
import com.shashwat.mcutracker.data.InstallResult
import com.shashwat.mcutracker.data.LocalStore
import com.shashwat.mcutracker.data.UpdateChecker
import com.shashwat.mcutracker.data.VideoPlaybackHelper
import com.shashwat.mcutracker.data.VideoPlayerTarget
import com.shashwat.mcutracker.ui.components.StatusPill
import com.shashwat.mcutracker.ui.theme.LocalHeroPalette
import com.shashwat.mcutracker.ui.theme.OrbitronFontFamily
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File

/**
 * High-speed native Downloads Manager featuring:
 * - Multi-connection (up to 4x) live speed (MB/s) & ETA
 * - Save Location selector: App Only / Phone Storage (Download/MCU Tracker) / Both
 * - Real storage deletion, Move-to-Phone (frees app space), and orphaned file cleanup banner
 * - Built-in MX Player-style "Play in App" button for completed videos (+ External fallback)
 * - Local video picker icon (with real display name lookup)
 */
@Composable
fun DownloadsScreen(
    onToast: (String) -> Unit,
    onPlayVideo: (VideoPlayerTarget) -> Unit = {},
    onActiveCountChanged: (Int) -> Unit = {}
) {
    val palette = LocalHeroPalette.current
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val localStore = remember(context) { LocalStore(context) }

    var saveLocation by remember { mutableStateOf(localStore.downloadSaveLocation) }
    var exportingTaskId by remember { mutableStateOf<String?>(null) }
    var taskPendingDelete by remember { mutableStateOf<AppDownloadTask?>(null) }
    var taskPendingExport by remember { mutableStateOf<AppDownloadTask?>(null) }
    var orphanCount by remember { mutableIntStateOf(0) }
    var orphanBytes by remember { mutableLongStateOf(0L) }
    var cleaningOrphans by remember { mutableStateOf(false) }

    val localVideoPicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri: Uri? ->
        if (uri != null) {
            val realName = runCatching {
                context.contentResolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME), null, null, null)?.use { c ->
                    if (c.moveToFirst()) c.getString(0) else null
                }
            }.getOrNull()?.takeIf { it.isNotBlank() }
                ?: uri.lastPathSegment?.substringAfterLast('/')?.substringAfterLast(':')?.ifBlank { "Local Video" }
                ?: "Local Video"
            onPlayVideo(
                VideoPlayerTarget(
                    title = realName,
                    uriString = uri.toString(),
                    mimeType = context.contentResolver.getType(uri) ?: "video/*"
                )
            )
        }
    }

    LaunchedEffect(Unit) { AppDownloader.init(context) }
    val appTasks by AppDownloader.tasks.collectAsState()
    val metricsMap by AppDownloader.metrics.collectAsState()

    var legacyDownloads by remember { mutableStateOf<List<DownloadEntry>>(emptyList()) }
    var refreshKey by remember { mutableIntStateOf(0) }

    LaunchedEffect(refreshKey) {
        while (true) {
            legacyDownloads = DownloadTracker.queryAll(context)
            delay(if (legacyDownloads.any { it.isActive }) 1200L else 4000L)
        }
    }

    val activeAppTasks = remember(appTasks) { appTasks.filter { it.isActive || it.isPaused } }
    val finishedAppTasks = remember(appTasks) { appTasks.filter { !it.isActive && !it.isPaused } }
    val legacyActiveCount = remember(legacyDownloads) { legacyDownloads.count { it.isActive } }
    val totalActiveCount = appTasks.count { it.isActive } + legacyActiveCount

    LaunchedEffect(totalActiveCount) {
        onActiveCountChanged(totalActiveCount)
    }

    val hasAny = appTasks.isNotEmpty() || legacyDownloads.isNotEmpty()

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(palette.bg)
    ) {
        // Header
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 12.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column {
                Text(
                    "⬇️ DOWNLOADS",
                    color = palette.text,
                    fontFamily = OrbitronFontFamily,
                    fontSize = 19.sp,
                    fontWeight = FontWeight.Black,
                    letterSpacing = 1.sp
                )
                Text(
                    "${activeAppTasks.size + legacyActiveCount} active/paused • ${finishedAppTasks.size + legacyDownloads.count { !it.isActive }} saved",
                    color = palette.muted,
                    fontSize = 11.sp
                )
            }
            Row(verticalAlignment = Alignment.CenterVertically) {
                if (appTasks.any { it.isActive }) {
                    OutlinedButton(
                        onClick = {
                            AppDownloader.pauseAll(context)
                            onToast("Paused all active downloads")
                        },
                        shape = RoundedCornerShape(10.dp),
                        border = BorderStroke(1.dp, palette.border),
                        contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp)
                    ) {
                        Icon(Icons.Outlined.Pause, null, tint = palette.accent, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(4.dp))
                        Text("Pause All", color = palette.text, fontSize = 10.sp, fontWeight = FontWeight.Bold)
                    }
                }
                IconButton(onClick = { localVideoPicker.launch(arrayOf("video/*")) }) {
                    Icon(Icons.Outlined.VideoLibrary, contentDescription = "Play local video", tint = palette.accent2)
                }
                IconButton(onClick = { refreshKey++ }) {
                    Icon(Icons.Outlined.Refresh, contentDescription = "Refresh", tint = palette.accent)
                }
            }
        }

        // Quick Download Location Selector (App Only / Phone Storage / Both)
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 14.dp, vertical = 2.dp),
            verticalArrangement = Arrangement.spacedBy(5.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    "SAVE TO:",
                    color = palette.muted,
                    fontFamily = OrbitronFontFamily,
                    fontSize = 9.sp,
                    fontWeight = FontWeight.Bold
                )
                DownloadSaveLocation.entries.forEach { loc ->
                    val selected = loc == saveLocation
                    Surface(
                        onClick = {
                            saveLocation = loc
                            localStore.downloadSaveLocation = loc
                            onToast("Future downloads → ${loc.label}")
                        },
                        shape = RoundedCornerShape(99.dp),
                        color = if (selected) palette.glow else palette.card,
                        border = BorderStroke(if (selected) 1.5.dp else 1.dp, if (selected) palette.accent else palette.border),
                        modifier = Modifier.weight(1f)
                    ) {
                        Text(
                            loc.label,
                            color = if (selected) palette.accent2 else palette.muted,
                            fontSize = 10.sp,
                            fontWeight = FontWeight.Bold,
                            textAlign = TextAlign.Center,
                            maxLines = 1,
                            modifier = Modifier.padding(horizontal = 6.dp, vertical = 6.dp)
                        )
                    }
                }
            }
        }
        Spacer(Modifier.height(6.dp))

        // Scan for orphaned leftover files in private app storage (e.g. from pre-v1.5.1 deletes)
        LaunchedEffect(appTasks, refreshKey) {
            val (cnt, bytes) = withContext(Dispatchers.IO) {
                AppDownloader.getOrphanedFilesInfo(context)
            }
            orphanCount = cnt
            orphanBytes = bytes
        }

        if (orphanBytes > 1024L * 1024L) { // Show banner when >= 1 MB leftover
            Surface(
                shape = RoundedCornerShape(14.dp),
                color = Color(0x22F59E0B),
                border = BorderStroke(1.dp, Color(0x66F59E0B)),
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 14.dp, vertical = 4.dp)
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 12.dp, vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Column(modifier = Modifier.weight(1f).padding(end = 8.dp)) {
                        Text(
                            "${com.shashwat.mcutracker.data.formatBytes(orphanBytes)} unused leftover files",
                            color = Color(0xFFFBBF24),
                            fontFamily = OrbitronFontFamily,
                            fontSize = 10.sp,
                            fontWeight = FontWeight.Bold
                        )
                        Text(
                            "$orphanCount old file(s) stuck in app storage (Phone copies stay safe)",
                            color = palette.muted,
                            fontSize = 10.sp
                        )
                    }
                    Button(
                        onClick = {
                            if (!cleaningOrphans) {
                                cleaningOrphans = true
                                scope.launch {
                                    val freed = AppDownloader.cleanOrphanedFiles(context)
                                    cleaningOrphans = false
                                    orphanCount = 0
                                    orphanBytes = 0L
                                    onToast("Freed ${com.shashwat.mcutracker.data.formatBytes(freed)} from app storage!")
                                    refreshKey++
                                }
                            }
                        },
                        colors = ButtonDefaults.buttonColors(containerColor = Color(0xFFF59E0B), contentColor = Color(0xFF0B0E14)),
                        shape = RoundedCornerShape(10.dp),
                        contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp)
                    ) {
                        Text(
                            if (cleaningOrphans) "Cleaning…" else "Clean Now",
                            fontFamily = OrbitronFontFamily,
                            fontSize = 10.sp,
                            fontWeight = FontWeight.Black
                        )
                    }
                }
            }
        }

        if (!hasAny) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(32.dp),
                contentAlignment = Alignment.Center
            ) {
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Icon(
                        Icons.Outlined.Download,
                        contentDescription = null,
                        tint = palette.accent.copy(alpha = 0.7f),
                        modifier = Modifier.size(64.dp)
                    )
                    Spacer(Modifier.height(14.dp))
                    Text(
                        "No Downloads Yet",
                        color = palette.text,
                        fontFamily = OrbitronFontFamily,
                        fontSize = 16.sp,
                        fontWeight = FontWeight.Bold
                    )
                    Spacer(Modifier.height(6.dp))
                    Text(
                        "Open any movie from Catalog and tap Download. High-speed multi-connection downloads with Pause & Resume appear right here.",
                        color = palette.muted,
                        fontSize = 12.sp,
                        textAlign = TextAlign.Center,
                        lineHeight = 18.sp
                    )
                }
            }
        } else {
            LazyColumn(
                contentPadding = PaddingValues(horizontal = 14.dp, vertical = 8.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp),
                modifier = Modifier.fillMaxSize()
            ) {
                if (activeAppTasks.isNotEmpty()) {
                    item(key = "sec_app_active") {
                        Text(
                            "ACTIVE & PAUSED (${activeAppTasks.size})",
                            color = palette.accent2,
                            fontFamily = OrbitronFontFamily,
                            fontSize = 10.sp,
                            fontWeight = FontWeight.ExtraBold,
                            letterSpacing = 1.2.sp,
                            modifier = Modifier.padding(vertical = 4.dp)
                        )
                    }
                    items(activeAppTasks, key = { "app_${it.id}" }) { task ->
                        AppDownloadCard(
                            task = task,
                            metric = metricsMap[task.id],
                            onPause = {
                                AppDownloader.pause(context, task.id)
                                onToast("Paused ${task.title}")
                            },
                            onResume = {
                                AppDownloader.resume(context, task.id)
                                onToast("Resuming ${task.title}")
                            },
                            onOpen = {},
                            onRemove = {
                                AppDownloader.cancelAndRemove(context, task.id)
                                onToast("Cancelled ${task.title}")
                            }
                        )
                    }
                }

                if (finishedAppTasks.isNotEmpty()) {
                    item(key = "sec_app_done") {
                        Text(
                            "COMPLETED & HISTORY (${finishedAppTasks.size})",
                            color = palette.muted,
                            fontFamily = OrbitronFontFamily,
                            fontSize = 10.sp,
                            fontWeight = FontWeight.ExtraBold,
                            letterSpacing = 1.2.sp,
                            modifier = Modifier.padding(top = 8.dp, bottom = 4.dp)
                        )
                    }
                    items(finishedAppTasks, key = { "app_${it.id}" }) { task ->
                        val file = remember(task.savePath) { File(task.savePath) }
                        val hasLocal = file.exists()
                        val hasPublic = task.publicUri.isNotBlank()
                        val actualSize = remember(task.savePath, task.downloadedBytes) {
                            if (hasLocal) file.length() else task.downloadedBytes
                        }
                        val isVideo = remember(task.fileName, task.mimeType, task.savePath, actualSize, task.isAppUpdate) {
                            !task.isAppUpdate && VideoPlaybackHelper.isPlayableDownload(
                                fileName = task.fileName,
                                mimeType = task.mimeType,
                                localFilePath = if (hasLocal) task.savePath else "",
                                sizeBytes = actualSize
                            )
                        }
                        AppDownloadCard(
                            task = task,
                            metric = null,
                            isVideo = isVideo,
                            isExporting = exportingTaskId == task.id,
                            onPause = {},
                            onResume = {
                                AppDownloader.retry(context, task.id)
                                onToast("Retrying ${task.title}")
                            },
                            onSaveToPhone = {
                                if (exportingTaskId == null) {
                                    taskPendingExport = task
                                }
                            },
                            onOpen = {
                                if (task.isAppUpdate) {
                                    when (UpdateChecker.installApk(context, file)) {
                                        InstallResult.STARTED -> onToast("Opening installer…")
                                        InstallResult.NEEDS_PERMISSION -> onToast("Allow 'Install unknown apps', then tap Install APK again.")
                                        InstallResult.FAILED -> onToast("APK file not found.")
                                    }
                                } else if (isVideo && (hasLocal || hasPublic)) {
                                    val resolvedMime = VideoPlaybackHelper.resolveVideoMimeType(
                                        task.fileName,
                                        task.mimeType,
                                        if (hasLocal) task.savePath else ""
                                    )
                                    onPlayVideo(
                                        VideoPlayerTarget(
                                            title = task.title,
                                            uriString = if (hasLocal) Uri.fromFile(file).toString() else task.publicUri,
                                            mimeType = resolvedMime,
                                            localFilePath = if (hasLocal) task.savePath else ""
                                        )
                                    )
                                } else {
                                    val opened = AppDownloader.openFile(context, task)
                                    if (!opened) onToast("Could not open file. It may have been removed.")
                                }
                            },
                            onOpenExternal = {
                                val opened = AppDownloader.openFile(context, task)
                                if (!opened) onToast("No external player installed or file missing.")
                            },
                            onRemove = {
                                taskPendingDelete = task
                            }
                        )
                    }
                }

                if (legacyDownloads.isNotEmpty()) {
                    item(key = "sec_legacy") {
                        Text(
                            "EARLIER SYSTEM DOWNLOADS (${legacyDownloads.size})",
                            color = palette.muted,
                            fontFamily = OrbitronFontFamily,
                            fontSize = 10.sp,
                            fontWeight = FontWeight.ExtraBold,
                            letterSpacing = 1.2.sp,
                            modifier = Modifier.padding(top = 10.dp, bottom = 4.dp)
                        )
                    }
                    items(legacyDownloads, key = { "dm_${it.id}" }) { entry ->
                        val isVideo = remember(entry.title, entry.mimeType, entry.bytesTotal) {
                            VideoPlaybackHelper.isPlayableDownload(
                                fileName = entry.title,
                                mimeType = entry.mimeType,
                                sizeBytes = maxOf(entry.bytesTotal, entry.bytesDownloaded)
                            )
                        }
                        LegacyDownloadCard(
                            entry = entry,
                            isVideo = isVideo,
                            onOpen = {
                                if (isVideo && entry.localUri.isNotBlank()) {
                                    onPlayVideo(
                                        VideoPlayerTarget(
                                            title = entry.title,
                                            uriString = entry.localUri,
                                            mimeType = VideoPlaybackHelper.resolveVideoMimeType(entry.title, entry.mimeType)
                                        )
                                    )
                                } else {
                                    val opened = DownloadTracker.openFile(context, entry)
                                    if (!opened) onToast("Could not open file. It may have been moved or deleted.")
                                }
                            },
                            onOpenExternal = {
                                val opened = DownloadTracker.openFile(context, entry)
                                if (!opened) onToast("Could not open file. It may have been moved or deleted.")
                            },
                            onRemove = {
                                DownloadTracker.remove(context, entry.id)
                                onToast("Removed from downloads")
                                refreshKey++
                            }
                        )
                    }
                }
            }
        }
    }

    // Delete Confirmation Dialog — ensures app storage is ACTUALLY freed!
    taskPendingDelete?.let { target ->
        val sizeStr = com.shashwat.mcutracker.data.formatBytes(target.downloadedBytes.coerceAtLeast(0L))
        AlertDialog(
            onDismissRequest = { taskPendingDelete = null },
            containerColor = palette.card,
            titleContentColor = palette.text,
            title = {
                Text(
                    "Delete Download?",
                    fontFamily = OrbitronFontFamily,
                    fontSize = 15.sp,
                    fontWeight = FontWeight.Black
                )
            },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        target.title,
                        color = palette.text,
                        fontSize = 12.sp,
                        fontWeight = FontWeight.Bold
                    )
                    val msg = when {
                        target.savedToPhone && target.keptInApp ->
                            "This movie ($sizeStr) is saved in BOTH App storage and Phone Downloads. What do you want to delete?"
                        target.savedToPhone ->
                            "This movie is saved in Phone Downloads/MCU Tracker. Remove only from list or delete the phone file too?"
                        else ->
                            "This will permanently delete the file ($sizeStr) from app storage and free up space."
                    }
                    Text(msg, color = palette.muted, fontSize = 11.sp, lineHeight = 16.sp)
                    Spacer(Modifier.height(4.dp))
                    if (target.savedToPhone && target.keptInApp) {
                        Button(
                            onClick = {
                                AppDownloader.deleteAppCopyOnly(context, target.id)
                                taskPendingDelete = null
                                onToast("Freed $sizeStr from app storage! Phone copy stays safe.")
                                refreshKey++
                            },
                            colors = ButtonDefaults.buttonColors(containerColor = palette.accent, contentColor = Color(0xFF05070D)),
                            modifier = Modifier.fillMaxWidth()
                        ) { Text("Delete App Copy Only (Free $sizeStr)", fontSize = 11.sp, fontWeight = FontWeight.Bold) }
                        Button(
                            onClick = {
                                AppDownloader.cancelAndRemove(context, target.id, deleteCompletedFile = true, deletePublicFile = true)
                                taskPendingDelete = null
                                onToast("Deleted from App & Phone Downloads")
                                refreshKey++
                            },
                            colors = ButtonDefaults.buttonColors(containerColor = Color(0xFFFF3D00), contentColor = Color.White),
                            modifier = Modifier.fillMaxWidth()
                        ) { Text("Delete Both Copies", fontSize = 11.sp, fontWeight = FontWeight.Bold) }
                    } else if (target.savedToPhone) {
                        Button(
                            onClick = {
                                AppDownloader.cancelAndRemove(context, target.id, deleteCompletedFile = true, deletePublicFile = false)
                                taskPendingDelete = null
                                onToast("Removed from list (file stays in Download/MCU Tracker)")
                                refreshKey++
                            },
                            colors = ButtonDefaults.buttonColors(containerColor = palette.accent, contentColor = Color(0xFF05070D)),
                            modifier = Modifier.fillMaxWidth()
                        ) { Text("Remove from List Only", fontSize = 11.sp, fontWeight = FontWeight.Bold) }
                        Button(
                            onClick = {
                                AppDownloader.cancelAndRemove(context, target.id, deleteCompletedFile = true, deletePublicFile = true)
                                taskPendingDelete = null
                                onToast("Deleted movie from Phone Downloads")
                                refreshKey++
                            },
                            colors = ButtonDefaults.buttonColors(containerColor = Color(0xFFFF3D00), contentColor = Color.White),
                            modifier = Modifier.fillMaxWidth()
                        ) { Text("Also Delete from Phone ($sizeStr)", fontSize = 11.sp, fontWeight = FontWeight.Bold) }
                    } else {
                        Button(
                            onClick = {
                                AppDownloader.cancelAndRemove(context, target.id, deleteCompletedFile = true, deletePublicFile = false)
                                taskPendingDelete = null
                                onToast("Deleted! Freed $sizeStr from app storage.")
                                refreshKey++
                            },
                            colors = ButtonDefaults.buttonColors(containerColor = Color(0xFFFF3D00), contentColor = Color.White),
                            modifier = Modifier.fillMaxWidth()
                        ) { Text("Delete File (Free $sizeStr)", fontSize = 11.sp, fontWeight = FontWeight.Bold) }
                    }
                }
            },
            confirmButton = {},
            dismissButton = {
                TextButton(onClick = { taskPendingDelete = null }) { Text("Cancel", color = palette.muted) }
            }
        )
    }

    // Export Dialog — Move to Phone (Free App Space) vs Keep in Both
    taskPendingExport?.let { target ->
        val sizeStr = com.shashwat.mcutracker.data.formatBytes(target.downloadedBytes.coerceAtLeast(0L))
        AlertDialog(
            onDismissRequest = { taskPendingExport = null },
            containerColor = palette.card,
            titleContentColor = palette.text,
            title = {
                Text(
                    "Save to Phone Storage",
                    fontFamily = OrbitronFontFamily,
                    fontSize = 15.sp,
                    fontWeight = FontWeight.Black
                )
            },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        "Export '${target.title}' ($sizeStr) to Internal Storage / Download / MCU Tracker.",
                        color = palette.muted,
                        fontSize = 11.sp,
                        lineHeight = 16.sp
                    )
                    Button(
                        onClick = {
                            val id = target.id
                            val title = target.title
                            taskPendingExport = null
                            exportingTaskId = id
                            onToast("Moving $title to Phone Downloads…")
                            scope.launch {
                                val ok = AppDownloader.exportExistingToPhone(context, id, moveInsteadOfCopy = true)
                                exportingTaskId = null
                                if (ok) {
                                    onToast("Moved to Download/MCU Tracker! Freed $sizeStr from app.")
                                } else {
                                    onToast("Could not move to Phone Storage (check free space).")
                                }
                                refreshKey++
                            }
                        },
                        colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF10B981), contentColor = Color.White),
                        modifier = Modifier.fillMaxWidth()
                    ) { Text("Move to Phone (Free App Space)", fontSize = 11.sp, fontWeight = FontWeight.Bold) }
                    OutlinedButton(
                        onClick = {
                            val id = target.id
                            val title = target.title
                            taskPendingExport = null
                            exportingTaskId = id
                            onToast("Copying $title to Phone Downloads…")
                            scope.launch {
                                val ok = AppDownloader.exportExistingToPhone(context, id, moveInsteadOfCopy = false)
                                exportingTaskId = null
                                if (ok) {
                                    onToast("Saved copy in Download/MCU Tracker & App!")
                                } else {
                                    onToast("Could not copy to Phone Storage (check free space).")
                                }
                                refreshKey++
                            }
                        },
                        border = BorderStroke(1.dp, palette.border),
                        modifier = Modifier.fillMaxWidth()
                    ) { Text("Copy (Keep in Both)", color = palette.text, fontSize = 11.sp, fontWeight = FontWeight.Bold) }
                }
            },
            confirmButton = {},
            dismissButton = {
                TextButton(onClick = { taskPendingExport = null }) { Text("Cancel", color = palette.muted) }
            }
        )
    }
}

@Composable
private fun AppDownloadCard(
    task: AppDownloadTask,
    metric: DownloadMetrics?,
    isVideo: Boolean = false,
    isExporting: Boolean = false,
    onPause: () -> Unit,
    onResume: () -> Unit,
    onSaveToPhone: () -> Unit = {},
    onOpen: () -> Unit,
    onOpenExternal: () -> Unit = {},
    onRemove: () -> Unit
) {
    val palette = LocalHeroPalette.current
    val (pillBg, pillFg) = when {
        task.isCompleted -> Color(0x2610B981) to Color(0xFF34D399)
        task.isFailed -> Color(0x26EF4444) to Color(0xFFF87171)
        task.isPaused -> Color(0x26F59E0B) to Color(0xFFFBBF24)
        else -> palette.glow to palette.accent2
    }

    Surface(
        onClick = { if (task.isCompleted) onOpen() },
        shape = RoundedCornerShape(16.dp),
        color = palette.card,
        border = BorderStroke(
            1.dp,
            when {
                task.isActive -> palette.accent.copy(alpha = 0.7f)
                task.isPaused -> Color(0xFFF59E0B).copy(alpha = 0.5f)
                else -> palette.border
            }
        ),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(
                    imageVector = when {
                        task.isCompleted && task.isAppUpdate -> Icons.Outlined.SystemUpdate
                        task.isCompleted -> Icons.Outlined.CheckCircle
                        task.isFailed -> Icons.Outlined.ErrorOutline
                        task.isPaused -> Icons.Outlined.Pause
                        else -> Icons.Outlined.Download
                    },
                    contentDescription = null,
                    tint = pillFg,
                    modifier = Modifier.size(22.dp)
                )
                Spacer(Modifier.width(10.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = task.title,
                        color = palette.text,
                        fontFamily = OrbitronFontFamily,
                        fontSize = 12.sp,
                        fontWeight = FontWeight.Bold,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis
                    )
                    Spacer(Modifier.height(3.dp))
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        StatusPill(task.statusLabel.uppercase(), pillBg, pillFg)
                        if (task.isCompleted && !task.isAppUpdate) {
                            val storageBadge = when {
                                task.savedToPhone && task.keptInApp -> "APP + PHONE"
                                task.savedToPhone -> "PHONE"
                                else -> "APP"
                            }
                            StatusPill(storageBadge, Color(0x200EA5E9), Color(0xFF38BDF8))
                        } else if (task.supportsRanges && (task.isActive || task.isPaused)) {
                            StatusPill("RESUMABLE", Color(0x2010B981), Color(0xFF34D399))
                        }
                    }
                }
                IconButton(onClick = onRemove) {
                    Icon(
                        if (task.isActive || task.isPaused) Icons.Outlined.Close else Icons.Outlined.DeleteOutline,
                        contentDescription = if (task.isActive || task.isPaused) "Cancel" else "Remove",
                        tint = palette.muted
                    )
                }
            }

            if (task.isFailed && task.error.isNotBlank()) {
                Text(task.error, color = Color(0xFFF87171), fontSize = 10.sp, maxLines = 2)
            }

            if (task.isActive || task.isPaused) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    val leftLabel = buildString {
                        if (task.totalBytes > 0L) append("${task.progressPercent}%")
                        else if (task.isPaused) append("Paused")
                        else append("Connecting…")
                        if (task.isActive && !metric?.speedText.isNullOrBlank()) {
                            append(" • ${metric!!.speedText}")
                        }
                        if (task.isActive && !metric?.etaText.isNullOrBlank()) {
                            append(" • ${metric!!.etaText}")
                        }
                    }
                    Text(
                        text = leftLabel,
                        color = if (task.isPaused) Color(0xFFFBBF24) else palette.accent,
                        fontFamily = OrbitronFontFamily,
                        fontSize = 10.sp,
                        fontWeight = FontWeight.Black,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f)
                    )
                    Spacer(Modifier.width(8.dp))
                    Text(task.sizeText, color = palette.muted, fontSize = 10.sp)
                }
                if (task.totalBytes > 0L || task.isPaused) {
                    LinearProgressIndicator(
                        progress = { task.progressFraction },
                        color = if (task.isPaused) Color(0xFFF59E0B) else palette.accent,
                        trackColor = palette.card2,
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(8.dp)
                            .clip(RoundedCornerShape(99.dp))
                    )
                } else {
                    LinearProgressIndicator(
                        color = palette.accent,
                        trackColor = palette.card2,
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(8.dp)
                            .clip(RoundedCornerShape(99.dp))
                    )
                }

                // Pause / Resume controls
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    if (task.isActive) {
                        Button(
                            onClick = onPause,
                            colors = ButtonDefaults.buttonColors(
                                containerColor = Color(0xFFF59E0B),
                                contentColor = Color(0xFF0B0E14)
                            ),
                            shape = RoundedCornerShape(10.dp),
                            modifier = Modifier.weight(1f)
                        ) {
                            Icon(Icons.Outlined.Pause, null, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(6.dp))
                            Text("Pause", fontFamily = OrbitronFontFamily, fontSize = 11.sp, fontWeight = FontWeight.Bold)
                        }
                    } else {
                        Button(
                            onClick = onResume,
                            colors = ButtonDefaults.buttonColors(
                                containerColor = Color(0xFF10B981),
                                contentColor = Color.White
                            ),
                            shape = RoundedCornerShape(10.dp),
                            modifier = Modifier.weight(1f)
                        ) {
                            Icon(Icons.Outlined.PlayArrow, null, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(6.dp))
                            Text("Resume", fontFamily = OrbitronFontFamily, fontSize = 11.sp, fontWeight = FontWeight.Bold)
                        }
                    }
                    OutlinedButton(
                        onClick = onRemove,
                        shape = RoundedCornerShape(10.dp),
                        border = BorderStroke(1.dp, palette.border)
                    ) {
                        Text("Cancel", color = palette.muted, fontFamily = OrbitronFontFamily, fontSize = 11.sp, fontWeight = FontWeight.Bold)
                    }
                }
            } else if (task.isFailed) {
                Button(
                    onClick = onResume,
                    colors = ButtonDefaults.buttonColors(containerColor = palette.accent, contentColor = Color(0xFF05070D)),
                    shape = RoundedCornerShape(10.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Icon(Icons.Outlined.Refresh, null, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(6.dp))
                    Text("Retry Download", fontFamily = OrbitronFontFamily, fontSize = 11.sp, fontWeight = FontWeight.Bold)
                }
            } else if (task.isCompleted) {
                if (isVideo) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Button(
                            onClick = onOpen,
                            shape = RoundedCornerShape(10.dp),
                            colors = ButtonDefaults.buttonColors(
                                containerColor = palette.accent,
                                contentColor = Color(0xFF05070D)
                            ),
                            modifier = Modifier.weight(1f)
                        ) {
                            Icon(Icons.Outlined.PlayArrow, null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(4.dp))
                            Text(
                                "Play (${com.shashwat.mcutracker.data.formatBytes(task.downloadedBytes.coerceAtLeast(0L))})",
                                fontFamily = OrbitronFontFamily,
                                fontSize = 10.sp,
                                fontWeight = FontWeight.Black,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                        if (!task.savedToPhone && task.keptInApp) {
                            OutlinedButton(
                                onClick = { if (!isExporting) onSaveToPhone() },
                                shape = RoundedCornerShape(10.dp),
                                border = BorderStroke(1.dp, palette.accent.copy(alpha = 0.6f)),
                                contentPadding = PaddingValues(horizontal = 10.dp, vertical = 10.dp)
                            ) {
                                if (isExporting) {
                                    CircularProgressIndicator(
                                        color = palette.accent,
                                        strokeWidth = 2.dp,
                                        modifier = Modifier.size(16.dp)
                                    )
                                } else {
                                    Icon(
                                        Icons.Outlined.SaveAlt,
                                        contentDescription = "Save to Phone Downloads",
                                        tint = palette.accent,
                                        modifier = Modifier.size(18.dp)
                                    )
                                }
                            }
                        }
                        OutlinedButton(
                            onClick = onOpenExternal,
                            shape = RoundedCornerShape(10.dp),
                            border = BorderStroke(1.dp, palette.border),
                            contentPadding = PaddingValues(horizontal = 10.dp, vertical = 10.dp)
                        ) {
                            Icon(Icons.Outlined.OpenInNew, contentDescription = "Open external", tint = palette.text, modifier = Modifier.size(18.dp))
                        }
                    }
                } else {
                    Button(
                        onClick = onOpen,
                        shape = RoundedCornerShape(10.dp),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = Color(0xFF10B981),
                            contentColor = Color.White
                        ),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Icon(
                            if (task.isAppUpdate) Icons.Outlined.SystemUpdate else Icons.Outlined.FolderOpen,
                            null,
                            modifier = Modifier.size(16.dp)
                        )
                        Spacer(Modifier.width(6.dp))
                        Text(
                            if (task.isAppUpdate) "Install Update APK" else "Open File (${task.sizeText})",
                            fontFamily = OrbitronFontFamily,
                            fontSize = 11.sp,
                            fontWeight = FontWeight.Bold
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun LegacyDownloadCard(
    entry: DownloadEntry,
    isVideo: Boolean = false,
    onOpen: () -> Unit,
    onOpenExternal: () -> Unit = {},
    onRemove: () -> Unit
) {
    val palette = LocalHeroPalette.current
    val (pillBg, pillFg) = when {
        entry.isCompleted -> Color(0x2610B981) to Color(0xFF34D399)
        entry.isFailed -> Color(0x26EF4444) to Color(0xFFF87171)
        else -> palette.glow to palette.accent2
    }

    Surface(
        onClick = { if (entry.isCompleted) onOpen() },
        shape = RoundedCornerShape(16.dp),
        color = palette.card,
        border = BorderStroke(1.dp, palette.border),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(
                    imageVector = when {
                        entry.isCompleted -> Icons.Outlined.CheckCircle
                        entry.isFailed -> Icons.Outlined.ErrorOutline
                        else -> Icons.Outlined.Download
                    },
                    contentDescription = null,
                    tint = pillFg,
                    modifier = Modifier.size(22.dp)
                )
                Spacer(Modifier.width(10.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = entry.title,
                        color = palette.text,
                        fontFamily = OrbitronFontFamily,
                        fontSize = 12.sp,
                        fontWeight = FontWeight.Bold,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis
                    )
                    Spacer(Modifier.height(2.dp))
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        StatusPill(entry.statusLabel.uppercase(), pillBg, pillFg)
                        Text(entry.sizeText, color = palette.muted, fontSize = 10.sp)
                    }
                }
                IconButton(onClick = onRemove) {
                    Icon(
                        if (entry.isActive) Icons.Outlined.Close else Icons.Outlined.DeleteOutline,
                        contentDescription = if (entry.isActive) "Cancel" else "Remove",
                        tint = palette.muted
                    )
                }
            }

            if (entry.isCompleted) {
                if (isVideo) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Button(
                            onClick = onOpen,
                            shape = RoundedCornerShape(10.dp),
                            colors = ButtonDefaults.buttonColors(
                                containerColor = palette.accent,
                                contentColor = Color(0xFF05070D)
                            ),
                            modifier = Modifier.weight(1f)
                        ) {
                            Icon(Icons.Outlined.PlayArrow, null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(6.dp))
                            Text("Play in App", fontFamily = OrbitronFontFamily, fontSize = 11.sp, fontWeight = FontWeight.Black)
                        }
                        OutlinedButton(
                            onClick = onOpenExternal,
                            shape = RoundedCornerShape(10.dp),
                            border = BorderStroke(1.dp, palette.border),
                            contentPadding = PaddingValues(horizontal = 10.dp, vertical = 10.dp)
                        ) {
                            Icon(Icons.Outlined.OpenInNew, contentDescription = "Open external", tint = palette.text, modifier = Modifier.size(18.dp))
                        }
                    }
                } else {
                    Button(
                        onClick = onOpen,
                        shape = RoundedCornerShape(10.dp),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = Color(0xFF10B981),
                            contentColor = Color.White
                        ),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Icon(Icons.Outlined.FolderOpen, null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("Open File", fontFamily = OrbitronFontFamily, fontSize = 11.sp, fontWeight = FontWeight.Bold)
                    }
                }
            }
        }
    }
}
