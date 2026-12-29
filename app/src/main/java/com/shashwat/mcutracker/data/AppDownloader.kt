package com.shashwat.mcutracker.data

import android.content.ContentValues
import android.content.Context
import android.content.Intent
import android.media.MediaScannerConnection
import android.net.Uri
import android.os.Build
import android.os.Environment
import android.provider.MediaStore
import android.webkit.MimeTypeMap
import android.webkit.URLUtil
import androidx.compose.runtime.Immutable
import androidx.core.content.FileProvider
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlinx.serialization.Serializable
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import okhttp3.Call
import okhttp3.ConnectionPool
import okhttp3.Dispatcher
import okhttp3.OkHttpClient
import okhttp3.Protocol
import okhttp3.Request
import okhttp3.Response
import java.io.File
import java.io.FileInputStream
import java.io.FileOutputStream
import java.io.RandomAccessFile
import java.nio.ByteBuffer
import java.nio.channels.FileChannel
import java.util.UUID
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.TimeUnit
import java.util.concurrent.atomic.AtomicLong

@Serializable
enum class AppDownloadStatus {
    QUEUED,
    DOWNLOADING,
    PAUSED,
    COMPLETED,
    FAILED,
    CANCELLED
}

@Immutable
@Serializable
data class AppDownloadTask(
    val id: String,
    val title: String,
    val url: String,
    val resolvedUrl: String = "",
    val fileName: String,
    val mimeType: String = "application/octet-stream",
    val cookies: String = "",
    val userAgent: String = "",
    val referer: String = "",
    val savePath: String,
    val tempPath: String,
    val publicUri: String = "",
    val savedToPhone: Boolean = false,
    val keptInApp: Boolean = true,
    val totalBytes: Long = -1L,
    val downloadedBytes: Long = 0L,
    val supportsRanges: Boolean = false,
    val chunkCount: Int = 1,
    val chunkDone: List<Long> = emptyList(),
    val status: AppDownloadStatus = AppDownloadStatus.QUEUED,
    val error: String = "",
    val isAppUpdate: Boolean = false,
    val createdAtMs: Long = System.currentTimeMillis(),
    val updatedAtMs: Long = System.currentTimeMillis()
) {
    val isActive: Boolean
        get() = status == AppDownloadStatus.DOWNLOADING || status == AppDownloadStatus.QUEUED

    val isPaused: Boolean
        get() = status == AppDownloadStatus.PAUSED

    val isCompleted: Boolean
        get() = status == AppDownloadStatus.COMPLETED

    val isFailed: Boolean
        get() = status == AppDownloadStatus.FAILED || status == AppDownloadStatus.CANCELLED

    val progressFraction: Float
        get() = if (totalBytes > 0L) (downloadedBytes.toFloat() / totalBytes.toFloat()).coerceIn(0f, 1f) else 0f

    val progressPercent: Int
        get() = (progressFraction * 100f).toInt().coerceIn(0, 100)

    val statusLabel: String
        get() = when (status) {
            AppDownloadStatus.QUEUED -> "Queued"
            AppDownloadStatus.DOWNLOADING -> if (chunkCount > 1) "Fast ${chunkCount}x" else "Downloading"
            AppDownloadStatus.PAUSED -> "Paused"
            AppDownloadStatus.COMPLETED -> "Completed"
            AppDownloadStatus.FAILED -> "Failed"
            AppDownloadStatus.CANCELLED -> "Cancelled"
        }

    val sizeText: String
        get() = when {
            totalBytes > 0L -> "${formatBytes(downloadedBytes)} / ${formatBytes(totalBytes)}"
            downloadedBytes > 0L -> formatBytes(downloadedBytes)
            else -> "Connecting…"
        }
}

@Immutable
data class DownloadMetrics(
    val speedBytesPerSec: Long = 0L,
    val etaSeconds: Long = -1L
) {
    val speedText: String
        get() = if (speedBytesPerSec > 0L) "${formatBytes(speedBytesPerSec)}/s" else ""

    val etaText: String
        get() {
            if (etaSeconds < 0L) return ""
            val h = etaSeconds / 3600L
            val m = (etaSeconds % 3600L) / 60L
            val s = etaSeconds % 60L
            return when {
                h > 0 -> "${h}h ${m}m left"
                m > 0 -> "${m}m ${s}s left"
                else -> "${s}s left"
            }
        }
}

internal fun formatBytes(bytes: Long): String {
    val kb = 1024.0
    val mb = kb * 1024.0
    val gb = mb * 1024.0
    return when {
        bytes >= gb -> String.format("%.2f GB", bytes / gb)
        bytes >= mb -> String.format("%.1f MB", bytes / mb)
        bytes >= kb -> String.format("%.0f KB", bytes / kb)
        else -> "$bytes B"
    }
}

/**
 * Max-speed resumable multi-connection downloader (up to 8 parallel HTTP Range chunks)
 * writing directly into a single temp file via positional FileChannel writes:
 * - Zero extra disk space and instant finish (rename only, no merge wait)
 * - Auto-fallback (8 -> 4 -> 2 -> 1) when a host rate-limits parallel connections
 * - True Pause / Resume across app restarts with persisted per-chunk byte offsets
 * - Live speed (MB/s) & ETA metrics exposed via StateFlow
 */
object AppDownloader {
    private const val PREFS_NAME = "mcu_downloader_prefs"
    private const val KEY_TASKS = "tasks_v1"
    private const val MIN_MULTI_CHUNK_BYTES = 2L * 1024L * 1024L // 2 MB -> 4x
    private const val MIN_TURBO_CHUNK_BYTES = 10L * 1024L * 1024L // 10 MB -> 8x
    private const val MAX_CHUNKS = 8
    private const val BUFFER_SIZE = 256 * 1024
    private const val DEFAULT_UA =
        "Mozilla/5.0 (Linux; Android 14; Mobile) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/126.0.0.0 Mobile Safari/537.36"

    private val json = Json { ignoreUnknownKeys = true }
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    private val client: OkHttpClient by lazy {
        val dispatcher = Dispatcher().apply {
            maxRequests = 32
            maxRequestsPerHost = 16
        }
        OkHttpClient.Builder()
            .dispatcher(dispatcher)
            .protocols(listOf(Protocol.HTTP_2, Protocol.HTTP_1_1))
            .connectionPool(ConnectionPool(16, 3, TimeUnit.MINUTES))
            .connectTimeout(25, TimeUnit.SECONDS)
            .readTimeout(60, TimeUnit.SECONDS)
            .writeTimeout(30, TimeUnit.SECONDS)
            .retryOnConnectionFailure(true)
            .followRedirects(true)
            .followSslRedirects(true)
            .build()
    }

    private val _tasks = MutableStateFlow<List<AppDownloadTask>>(emptyList())
    val tasks: StateFlow<List<AppDownloadTask>> = _tasks.asStateFlow()

    private val _metrics = MutableStateFlow<Map<String, DownloadMetrics>>(emptyMap())
    val metrics: StateFlow<Map<String, DownloadMetrics>> = _metrics.asStateFlow()

    private val activeJobs = ConcurrentHashMap<String, Job>()
    private val activeCalls = ConcurrentHashMap<String, MutableList<Call>>()
    private val stateLock = Any()

    @Volatile
    private var initialized = false
    private lateinit var appContext: Context

    fun init(context: Context) {
        if (initialized) return
        synchronized(this) {
            if (initialized) return
            appContext = context.applicationContext
            val restored = loadTasks().map { task ->
                if (task.status == AppDownloadStatus.DOWNLOADING || task.status == AppDownloadStatus.QUEUED) {
                    task.copy(status = AppDownloadStatus.PAUSED, updatedAtMs = System.currentTimeMillis())
                } else {
                    task
                }
            }
            _tasks.value = restored
            saveTasksLocked(restored)
            initialized = true
            // Auto-repair any already-downloaded .bin movie files (e.g. from v1.3.0) so they have proper video MIME & extension
            scope.launch { repairMislabeledCompletedVideos() }
        }
    }

    private fun repairMislabeledCompletedVideos() {
        val candidates = _tasks.value.filter {
            it.isCompleted && !it.isAppUpdate &&
                (it.fileName.endsWith(".bin", ignoreCase = true) ||
                    it.mimeType.isBlank() ||
                    it.mimeType == "application/octet-stream")
        }
        if (candidates.isEmpty()) return
        for (task in candidates) {
            val file = File(task.savePath)
            if (!file.exists()) continue
            val sniffed = VideoPlaybackHelper.sniffContainer(file) ?: continue
            val (ext, videoMime) = sniffed
            val newName = if (task.fileName.endsWith(".bin", ignoreCase = true)) {
                val base = task.fileName.dropLast(4).trimEnd('.', ' ')
                makeUniqueFileName(file.parentFile ?: continue, "$base.$ext")
            } else {
                task.fileName
            }
            val newFile = File(file.parentFile, newName)
            val finalFile = if (newFile.absolutePath != file.absolutePath && file.renameTo(newFile)) newFile else file
            val newTitle = if (task.title.endsWith(".bin", ignoreCase = true)) {
                task.title.dropLast(4).trimEnd('.', ' ') + ".$ext"
            } else {
                task.title
            }
            updateTask(task.id, persist = true) {
                it.copy(
                    fileName = finalFile.name,
                    title = newTitle,
                    savePath = finalFile.absolutePath,
                    mimeType = videoMime
                )
            }
        }
    }

    fun enqueue(
        context: Context,
        url: String,
        title: String? = null,
        contentDisposition: String? = null,
        mimeType: String? = null,
        cookies: String? = null,
        userAgent: String? = null,
        referer: String? = null,
        isAppUpdate: Boolean = false
    ): AppDownloadTask? {
        init(context)
        val safeUrl = AppConfig.safeUrl(url)
        if (safeUrl.isBlank()) return null

        // Avoid duplicate active/paused download for the exact same URL
        val existing = _tasks.value.firstOrNull {
            it.url == safeUrl && (it.isActive || it.isPaused)
        }
        if (existing != null) {
            if (existing.isPaused) resume(context, existing.id)
            return existing
        }

        val dir = downloadDirectory(context)
        if (!dir.exists()) dir.mkdirs()

        val guessed = sanitizeFileName(
            URLUtil.guessFileName(safeUrl, contentDisposition, mimeType)
                .ifBlank { if (isAppUpdate) "mcu-tracker-update.apk" else "mcu-download-${System.currentTimeMillis()}" }
        )
        val finalName = makeUniqueFileName(dir, guessed)
        val saveFile = File(dir, finalName)
        val tempFile = File(dir, "$finalName.part")
        val resolvedMime = resolveMimeType(finalName, mimeType)

        val task = AppDownloadTask(
            id = UUID.randomUUID().toString(),
            title = title?.trim().orEmpty().ifBlank { finalName },
            url = safeUrl,
            fileName = finalName,
            mimeType = resolvedMime,
            cookies = cookies.orEmpty(),
            userAgent = userAgent?.trim().orEmpty().ifBlank { DEFAULT_UA },
            referer = referer.orEmpty(),
            savePath = saveFile.absolutePath,
            tempPath = tempFile.absolutePath,
            status = AppDownloadStatus.QUEUED,
            isAppUpdate = isAppUpdate
        )

        synchronized(stateLock) {
            val updated = listOf(task) + _tasks.value
            _tasks.value = updated
            saveTasksLocked(updated)
        }

        startTask(task.id)
        return task
    }

    fun pause(context: Context, taskId: String) {
        init(context)
        val job = activeJobs.remove(taskId)
        cancelCalls(taskId)
        job?.cancel()
        updateTask(taskId) {
            if (it.status == AppDownloadStatus.DOWNLOADING || it.status == AppDownloadStatus.QUEUED) {
                it.copy(status = AppDownloadStatus.PAUSED, error = "", updatedAtMs = System.currentTimeMillis())
            } else {
                it
            }
        }
        clearMetric(taskId)
        DownloadService.notifyStateChanged(appContext)
    }

    fun pauseAll(context: Context) {
        init(context)
        _tasks.value.filter { it.isActive }.forEach { pause(context, it.id) }
    }

    fun resume(context: Context, taskId: String) {
        init(context)
        val task = _tasks.value.firstOrNull { it.id == taskId } ?: return
        if (task.isCompleted || task.isActive) return
        updateTask(taskId) {
            it.copy(status = AppDownloadStatus.QUEUED, error = "", updatedAtMs = System.currentTimeMillis())
        }
        startTask(taskId)
    }

    fun retry(context: Context, taskId: String) = resume(context, taskId)

    fun cancelAndRemove(
        context: Context,
        taskId: String,
        deleteCompletedFile: Boolean = true,
        deletePublicFile: Boolean = false
    ) {
        init(context)
        val job = activeJobs.remove(taskId)
        cancelCalls(taskId)
        job?.cancel()

        val removed = synchronized(stateLock) {
            val target = _tasks.value.firstOrNull { it.id == taskId }
            val updated = _tasks.value.filterNot { it.id == taskId }
            _tasks.value = updated
            saveTasksLocked(updated)
            target
        }
        clearMetric(taskId)

        if (removed != null) {
            runCatching { File(removed.tempPath).delete() }
            if (deleteCompletedFile || !removed.isCompleted) {
                runCatching { File(removed.savePath).delete() }
            }
            if (deletePublicFile && removed.publicUri.isNotBlank()) {
                runCatching {
                    context.contentResolver.delete(Uri.parse(removed.publicUri), null, null)
                }
            }
        }
        DownloadService.notifyStateChanged(appContext)
    }

    /**
     * Deletes ONLY the duplicate internal app copy for a movie already saved in Phone Downloads.
     * Public Download/MCU Tracker copy remains completely safe.
     */
    fun deleteAppCopyOnly(context: Context, taskId: String): Boolean {
        init(context)
        val task = getTask(taskId) ?: return false
        if (!task.savedToPhone) return false
        val file = File(task.savePath)
        val deleted = if (file.exists()) runCatching { file.delete() }.getOrDefault(false) else true
        if (deleted) {
            updateTask(taskId, persist = true) { it.copy(keptInApp = false) }
        }
        return deleted
    }

    /**
     * Total bytes currently stored inside the app's private Downloads folders.
     */
    fun getAppDownloadsDirSizeBytes(context: Context): Long {
        val dirs = listOfNotNull(
            context.getExternalFilesDir(Environment.DIRECTORY_DOWNLOADS),
            File(context.filesDir, "downloads")
        )
        return dirs.filter { it.exists() }.sumOf { dir ->
            dir.walkTopDown().filter { it.isFile }.sumOf { it.length() }
        }
    }

    /**
     * Finds leftover/orphaned files in app private Downloads folders that aren't referenced by any
     * active, paused, or completed task (e.g. old deleted movies from before v1.5.1).
     */
    fun getOrphanedFilesInfo(context: Context): Pair<Int, Long> {
        init(context)
        val referencedPaths = _tasks.value.flatMap { task ->
            listOfNotNull(
                task.savePath.takeIf { it.isNotBlank() && (task.keptInApp || !task.isCompleted) }?.let { runCatching { File(it).canonicalPath }.getOrNull() },
                task.tempPath.takeIf { it.isNotBlank() && !task.isCompleted }?.let { runCatching { File(it).canonicalPath }.getOrNull() }
            )
        }.toSet()

        val dirs = listOfNotNull(
            context.getExternalFilesDir(Environment.DIRECTORY_DOWNLOADS),
            File(context.filesDir, "downloads")
        )
        var count = 0
        var total = 0L
        dirs.filter { it.exists() }.forEach { dir ->
            dir.walkTopDown().filter { it.isFile }.forEach { f ->
                val canon = runCatching { f.canonicalPath }.getOrNull() ?: f.absolutePath
                if (canon !in referencedPaths) {
                    count++
                    total += f.length()
                }
            }
        }
        return count to total
    }

    /**
     * Safely deletes all orphaned files not referenced by any current download task.
     * Never touches Phone Storage (Download/MCU Tracker) or active downloads.
     */
    suspend fun cleanOrphanedFiles(context: Context): Long = withContext(Dispatchers.IO) {
        init(context)
        val referencedPaths = _tasks.value.flatMap { task ->
            listOfNotNull(
                task.savePath.takeIf { it.isNotBlank() && (task.keptInApp || !task.isCompleted) }?.let { runCatching { File(it).canonicalPath }.getOrNull() },
                task.tempPath.takeIf { it.isNotBlank() && !task.isCompleted }?.let { runCatching { File(it).canonicalPath }.getOrNull() }
            )
        }.toSet()

        val dirs = listOfNotNull(
            context.getExternalFilesDir(Environment.DIRECTORY_DOWNLOADS),
            File(context.filesDir, "downloads")
        )
        var freed = 0L
        dirs.filter { it.exists() }.forEach { dir ->
            dir.walkTopDown().filter { it.isFile }.forEach { f ->
                val canon = runCatching { f.canonicalPath }.getOrNull() ?: f.absolutePath
                if (canon !in referencedPaths) {
                    val size = f.length()
                    if (runCatching { f.delete() }.getOrDefault(false)) {
                        freed += size
                    }
                }
            }
        }
        freed
    }

    fun openFile(context: Context, task: AppDownloadTask): Boolean {
        val localFile = File(task.savePath)
        val hasLocal = localFile.exists()
        val hasPublic = task.publicUri.isNotBlank()
        if (!hasLocal && !hasPublic) return false

        val size = if (hasLocal) localFile.length() else task.downloadedBytes
        val effectiveMime = if (!task.isAppUpdate &&
            VideoPlaybackHelper.isPlayableDownload(task.fileName, task.mimeType, if (hasLocal) task.savePath else "", size)
        ) {
            VideoPlaybackHelper.resolveVideoMimeType(task.fileName, task.mimeType, if (hasLocal) task.savePath else "")
        } else {
            task.mimeType.ifBlank { "*/*" }
        }

        return runCatching {
            val uri = if (hasPublic) Uri.parse(task.publicUri) else getFileUri(context, localFile)
            val intent = Intent(Intent.ACTION_VIEW).apply {
                setDataAndType(uri, effectiveMime)
                addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            context.startActivity(intent)
            true
        }.getOrDefault(false)
    }

    /**
     * Exports an already-completed in-app movie/file to public Internal Storage/Download/MCU Tracker/.
     * When moveInsteadOfCopy == true, deletes the duplicate internal app copy right after verifying export!
     */
    suspend fun exportExistingToPhone(
        context: Context,
        taskId: String,
        moveInsteadOfCopy: Boolean = true
    ): Boolean = withContext(Dispatchers.IO) {
        init(context)
        val task = getTask(taskId) ?: return@withContext false
        if (!task.isCompleted) return@withContext false
        if (task.savedToPhone) {
            if (moveInsteadOfCopy && task.keptInApp) {
                deleteAppCopyOnly(context, taskId)
            }
            return@withContext true
        }
        val file = File(task.savePath)
        if (!file.exists()) return@withContext false

        val mime = if (VideoPlaybackHelper.isPlayableDownload(task.fileName, task.mimeType, task.savePath, file.length())) {
            VideoPlaybackHelper.resolveVideoMimeType(task.fileName, task.mimeType, task.savePath)
        } else {
            task.mimeType
        }
        val exportedUri = exportToPublicDownloads(context, file, task.fileName, mime) ?: return@withContext false
        val deletedInternal = if (moveInsteadOfCopy) {
            runCatching { file.delete() }.getOrDefault(false)
        } else {
            false
        }
        updateTask(taskId, persist = true) {
            it.copy(
                publicUri = exportedUri.toString(),
                savedToPhone = true,
                keptInApp = !deletedInternal,
                mimeType = mime
            )
        }
        true
    }

    private fun exportToPublicDownloads(
        context: Context,
        sourceFile: File,
        displayName: String,
        mimeType: String
    ): Uri? {
        if (!sourceFile.exists() || !sourceFile.isFile) return null
        val safeMime = mimeType.ifBlank { "application/octet-stream" }
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            runCatching {
                val resolver = context.contentResolver
                val values = ContentValues().apply {
                    put(MediaStore.Downloads.DISPLAY_NAME, displayName)
                    put(MediaStore.Downloads.MIME_TYPE, safeMime)
                    put(MediaStore.Downloads.RELATIVE_PATH, "${Environment.DIRECTORY_DOWNLOADS}/MCU Tracker")
                    put(MediaStore.Downloads.IS_PENDING, 1)
                }
                val itemUri = resolver.insert(MediaStore.Downloads.EXTERNAL_CONTENT_URI, values)
                    ?: return@runCatching null
                try {
                    resolver.openOutputStream(itemUri)?.use { out ->
                        FileInputStream(sourceFile).use { input ->
                            val buf = ByteArray(128 * 1024)
                            while (true) {
                                val n = input.read(buf)
                                if (n == -1) break
                                out.write(buf, 0, n)
                            }
                            out.flush()
                        }
                    } ?: throw RuntimeException("Could not open MediaStore stream")
                    val doneValues = ContentValues().apply { put(MediaStore.Downloads.IS_PENDING, 0) }
                    resolver.update(itemUri, doneValues, null, null)
                    itemUri
                } catch (e: Exception) {
                    runCatching { resolver.delete(itemUri, null, null) }
                    throw e
                }
            }.getOrNull()
        } else {
            runCatching {
                @Suppress("DEPRECATION")
                val pubDir = File(
                    Environment.getExternalStoragePublicDirectory(Environment.DIRECTORY_DOWNLOADS),
                    "MCU Tracker"
                )
                if (!pubDir.exists()) pubDir.mkdirs()
                val unique = makeUniqueFileName(pubDir, displayName)
                val dest = File(pubDir, unique)
                FileInputStream(sourceFile).use { input ->
                    FileOutputStream(dest).use { out ->
                        val buf = ByteArray(128 * 1024)
                        while (true) {
                            val n = input.read(buf)
                            if (n == -1) break
                            out.write(buf, 0, n)
                        }
                        out.flush()
                    }
                }
                MediaScannerConnection.scanFile(
                    context,
                    arrayOf(dest.absolutePath),
                    arrayOf(safeMime),
                    null
                )
                getFileUri(context, dest)
            }.getOrNull()
        }
    }

    fun getFileUri(context: Context, file: File): Uri {
        return FileProvider.getUriForFile(
            context,
            "${context.packageName}.fileprovider",
            file
        )
    }

    fun getTask(taskId: String): AppDownloadTask? = _tasks.value.firstOrNull { it.id == taskId }

    fun activeCount(): Int = _tasks.value.count { it.isActive }

    private fun startTask(taskId: String) {
        if (activeJobs.containsKey(taskId)) return
        DownloadService.start(appContext)

        val job = scope.launch {
            try {
                executeDownload(taskId)
            } catch (_: CancellationException) {
                // Expected on Pause/Cancel
            } catch (e: Exception) {
                updateTask(taskId) {
                    if (it.status != AppDownloadStatus.PAUSED && it.status != AppDownloadStatus.CANCELLED) {
                        it.copy(
                            status = AppDownloadStatus.FAILED,
                            error = e.message?.take(140) ?: "Download failed",
                            updatedAtMs = System.currentTimeMillis()
                        )
                    } else it
                }
            } finally {
                activeJobs.remove(taskId)
                cancelCalls(taskId)
                clearMetric(taskId)
                DownloadService.notifyStateChanged(appContext)
            }
        }
        activeJobs[taskId] = job
    }

    private suspend fun executeDownload(taskId: String) {
        var task = getTask(taskId) ?: return
        updateTask(taskId) {
            it.copy(status = AppDownloadStatus.DOWNLOADING, error = "", updatedAtMs = System.currentTimeMillis())
        }
        task = getTask(taskId) ?: return

        val tempFile = File(task.tempPath)
        tempFile.parentFile?.mkdirs()

        // Step 1: Probe host if we don't know total size or resume plan yet
        val canResumeExisting = task.supportsRanges &&
            task.totalBytes > 0L &&
            task.chunkDone.isNotEmpty() &&
            tempFile.exists()

        if (!canResumeExisting) {
            val probe = probeServer(task)
            val resolvedUrl = probe.finalUrl.ifBlank { task.url }
            val improvedName = if (probe.suggestedName != null && isGenericName(task.fileName)) {
                val dir = tempFile.parentFile ?: downloadDirectory(appContext)
                makeUniqueFileName(dir, sanitizeFileName(probe.suggestedName))
            } else {
                task.fileName
            }
            val improvedSave = File(tempFile.parentFile, improvedName)
            val improvedTemp = File(tempFile.parentFile, "$improvedName.part")
            val improvedMime = resolveMimeType(improvedName, probe.mimeType ?: task.mimeType)

            val chunkCount = when {
                probe.supportsRanges && probe.totalBytes >= MIN_TURBO_CHUNK_BYTES -> MAX_CHUNKS
                probe.supportsRanges && probe.totalBytes >= MIN_MULTI_CHUNK_BYTES -> 4
                else -> 1
            }

            // Reset temp file on fresh download plan
            if (tempFile.exists()) tempFile.delete()
            if (improvedTemp.exists()) improvedTemp.delete()

            val initialChunks = List(chunkCount) { 0L }
            updateTask(taskId) {
                it.copy(
                    resolvedUrl = resolvedUrl,
                    fileName = improvedName,
                    title = if (isGenericName(it.title)) improvedName else it.title,
                    savePath = improvedSave.absolutePath,
                    tempPath = improvedTemp.absolutePath,
                    mimeType = improvedMime,
                    totalBytes = probe.totalBytes,
                    downloadedBytes = 0L,
                    supportsRanges = probe.supportsRanges,
                    chunkCount = chunkCount,
                    chunkDone = initialChunks,
                    updatedAtMs = System.currentTimeMillis()
                )
            }
            task = getTask(taskId) ?: return
        }

        val activeTemp = File(task.tempPath)
        val total = task.totalBytes
        var count = task.chunkCount.coerceAtLeast(1)

        if (task.supportsRanges && total > 0L && count > 1) {
            while (true) {
                // Ensure file is pre-sized for positional parallel writes
                RandomAccessFile(activeTemp, "rw").use { raf ->
                    if (raf.length() != total) raf.setLength(total)
                }
                val currentTask = getTask(taskId) ?: return
                if (currentTask.status != AppDownloadStatus.DOWNLOADING) return
                try {
                    downloadMultiChunk(currentTask, activeTemp)
                    break
                } catch (ce: CancellationException) {
                    throw ce
                } catch (e: Exception) {
                    val statusNow = getTask(taskId)?.status
                    if (statusNow != AppDownloadStatus.DOWNLOADING) return
                    val msg = e.message.orEmpty()
                    val shouldStepDown = msg.contains("429") || msg.contains("503") || msg.contains("403") || msg.contains("416")
                    if (!shouldStepDown || count <= 1) throw e
                    count = when {
                        count >= 8 -> 4
                        count >= 4 -> 2
                        else -> 1
                    }
                    // Restart cleanly at lower concurrency
                    if (activeTemp.exists()) activeTemp.delete()
                    updateTask(taskId, persist = true) {
                        it.copy(
                            chunkCount = count,
                            chunkDone = List(count) { 0L },
                            downloadedBytes = 0L,
                            updatedAtMs = System.currentTimeMillis()
                        )
                    }
                    if (count <= 1) {
                        val fallbackTask = getTask(taskId) ?: return
                        downloadSingleStream(fallbackTask, activeTemp)
                        break
                    }
                }
            }
        } else {
            downloadSingleStream(task, activeTemp)
        }

        // Verify download completed (not paused/cancelled mid-flight)
        val latest = getTask(taskId) ?: return
        if (latest.status != AppDownloadStatus.DOWNLOADING) return

        var finalFile = File(latest.savePath)
        if (finalFile.exists()) finalFile.delete()
        val renamed = activeTemp.renameTo(finalFile)
        if (!renamed) {
            activeTemp.copyTo(finalFile, overwrite = true)
            activeTemp.delete()
        }

        // If host mislabeled the file as .bin / octet-stream, auto-rename to real video container (.mkv / .mp4 / .avi)
        var finalName = latest.fileName
        var finalTitle = latest.title
        var finalMime = latest.mimeType
        if (!latest.isAppUpdate &&
            (finalName.endsWith(".bin", ignoreCase = true) ||
                finalMime.isBlank() ||
                finalMime == "application/octet-stream")
        ) {
            val sniffed = VideoPlaybackHelper.sniffContainer(finalFile)
            if (sniffed != null) {
                val (ext, videoMime) = sniffed
                finalMime = videoMime
                if (finalName.endsWith(".bin", ignoreCase = true)) {
                    val base = finalName.dropLast(4).trimEnd('.', ' ')
                    val candidateName = makeUniqueFileName(finalFile.parentFile ?: finalFile, "$base.$ext")
                    val targetRenamed = File(finalFile.parentFile, candidateName)
                    if (finalFile.renameTo(targetRenamed)) {
                        finalFile = targetRenamed
                        finalName = candidateName
                        if (finalTitle.endsWith(".bin", ignoreCase = true)) {
                            finalTitle = finalTitle.dropLast(4).trimEnd('.', ' ') + ".$ext"
                        }
                    }
                }
            }
        }

        val finalSize = finalFile.length()
        val resolvedMime = if (!latest.isAppUpdate &&
            VideoPlaybackHelper.isPlayableDownload(finalName, finalMime, finalFile.absolutePath, finalSize)
        ) {
            VideoPlaybackHelper.resolveVideoMimeType(finalName, finalMime, finalFile.absolutePath)
        } else {
            finalMime
        }

        // Apply user's Download Save Location preference (App Only / Phone Storage / Both)
        var publicUriStr = ""
        var savedToPhone = false
        var keptInApp = true
        if (!latest.isAppUpdate) {
            val prefLocation = LocalStore(appContext).downloadSaveLocation
            if (prefLocation == DownloadSaveLocation.PHONE_STORAGE || prefLocation == DownloadSaveLocation.BOTH) {
                val exported = exportToPublicDownloads(appContext, finalFile, finalName, resolvedMime)
                if (exported != null) {
                    publicUriStr = exported.toString()
                    savedToPhone = true
                    if (prefLocation == DownloadSaveLocation.PHONE_STORAGE) {
                        // Delete private copy only after public MediaStore export succeeded
                        if (runCatching { finalFile.delete() }.getOrDefault(false)) {
                            keptInApp = false
                        }
                    }
                }
            }
        }

        updateTask(taskId) {
            it.copy(
                fileName = finalName,
                title = finalTitle,
                savePath = finalFile.absolutePath,
                publicUri = publicUriStr,
                savedToPhone = savedToPhone,
                keptInApp = keptInApp,
                mimeType = resolvedMime,
                status = AppDownloadStatus.COMPLETED,
                downloadedBytes = finalSize,
                totalBytes = if (it.totalBytes > 0L) it.totalBytes else finalSize,
                error = "",
                updatedAtMs = System.currentTimeMillis()
            )
        }

        val completed = getTask(taskId) ?: return
        val fileUri = if (publicUriStr.isNotBlank()) {
            Uri.parse(publicUriStr)
        } else {
            runCatching { getFileUri(appContext, finalFile) }.getOrNull()
        }
        val notifId = 20000 + (taskId.hashCode() and 0x7FFF)
        if (!completed.isAppUpdate) {
            NotificationHelper.showDownloadComplete(
                context = appContext,
                title = completed.title,
                fileUri = fileUri,
                mimeType = resolvedMime,
                notificationId = notifId
            )
        }
    }

    private suspend fun downloadMultiChunk(task: AppDownloadTask, tempFile: File) = coroutineScope {
        val total = task.totalBytes
        val count = task.chunkCount
        val chunkSize = total / count
        val perChunkDone = Array(count) { i ->
            AtomicLong(task.chunkDone.getOrElse(i) { 0L })
        }
        val totalDone = AtomicLong(perChunkDone.sumOf { it.get() })

        // Background reporter for smooth UI progress & speed/ETA
        val reporter = launch {
            var lastBytes = totalDone.get()
            var lastTime = System.currentTimeMillis()
            var lastPersistTime = lastTime
            var smoothSpeed = 0.0
            while (isActive) {
                kotlinx.coroutines.delay(450L)
                val now = System.currentTimeMillis()
                val cur = totalDone.get()
                val dt = ((now - lastTime) / 1000.0).coerceAtLeast(0.1)
                val instantSpeed = ((cur - lastBytes).coerceAtLeast(0L)) / dt
                smoothSpeed = if (smoothSpeed == 0.0) instantSpeed else (smoothSpeed * 0.65 + instantSpeed * 0.35)
                val remaining = (total - cur).coerceAtLeast(0L)
                val eta = if (smoothSpeed > 1024.0) (remaining / smoothSpeed).toLong() else -1L

                val shouldPersist = (now - lastPersistTime >= 1500L || cur == total)
                updateMetric(task.id, DownloadMetrics(smoothSpeed.toLong(), eta))
                updateTask(task.id, persist = shouldPersist) {
                    it.copy(
                        downloadedBytes = cur,
                        chunkDone = perChunkDone.map { c -> c.get() },
                        updatedAtMs = now
                    )
                }
                if (shouldPersist) lastPersistTime = now
                lastBytes = cur
                lastTime = now
            }
        }

        val raf = RandomAccessFile(tempFile, "rw")
        val channel: FileChannel = raf.channel
        try {
            val targetUrl = task.resolvedUrl.ifBlank { task.url }
            val jobs = (0 until count).map { idx ->
                async(Dispatchers.IO) {
                    val start = idx * chunkSize
                    val end = if (idx == count - 1) total - 1 else (start + chunkSize - 1)
                    val expectedLen = end - start + 1
                    var done = perChunkDone[idx].get().coerceIn(0L, expectedLen)
                    if (done >= expectedLen) return@async

                    val reqStart = start + done
                    val req = buildRequest(task, targetUrl)
                        .header("Range", "bytes=$reqStart-$end")
                        .build()

                    val call = client.newCall(req)
                    registerCall(task.id, call)
                    try {
                        call.execute().use { resp ->
                            if (resp.code == 416 && done > 0L) {
                                // Range out of sync — restart just this chunk
                                done = 0L
                                perChunkDone[idx].set(0L)
                                totalDone.set(perChunkDone.sumOf { it.get() })
                                val retryReq = buildRequest(task, targetUrl)
                                    .header("Range", "bytes=$start-$end")
                                    .build()
                                val retryCall = client.newCall(retryReq)
                                registerCall(task.id, retryCall)
                                retryCall.execute().use { r2 ->
                                    if (!r2.isSuccessful) throw RuntimeException("HTTP ${r2.code} on chunk $idx")
                                    streamIntoChannel(r2, channel, start, expectedLen, idx, perChunkDone, totalDone)
                                }
                            } else if (resp.code == 206 || (resp.code == 200 && reqStart == 0L)) {
                                streamIntoChannel(resp, channel, reqStart, expectedLen - done, idx, perChunkDone, totalDone)
                            } else {
                                throw RuntimeException("Server returned HTTP ${resp.code}")
                            }
                        }
                    } finally {
                        unregisterCall(task.id, call)
                    }
                }
            }
            jobs.awaitAll()
            // Persist exact final chunk progress
            updateTask(task.id, persist = true) {
                it.copy(
                    downloadedBytes = totalDone.get(),
                    chunkDone = perChunkDone.map { c -> c.get() },
                    updatedAtMs = System.currentTimeMillis()
                )
            }
        } finally {
            reporter.cancel()
            runCatching { channel.force(false) }
            runCatching { channel.close() }
            runCatching { raf.close() }
        }
    }

    private fun streamIntoChannel(
        response: Response,
        channel: FileChannel,
        startPos: Long,
        maxBytesToWrite: Long,
        chunkIndex: Int,
        perChunkDone: Array<AtomicLong>,
        totalDone: AtomicLong
    ) {
        val body = response.body ?: throw RuntimeException("Empty response body")
        val input = body.byteStream()
        val buf = ByteArray(BUFFER_SIZE)
        var pos = startPos
        var writtenForCall = 0L

        while (writtenForCall < maxBytesToWrite) {
            val remaining = maxBytesToWrite - writtenForCall
            val readLen = minOf(buf.size.toLong(), remaining).toInt()
            val n = input.read(buf, 0, readLen)
            if (n == -1) break
            val bb = ByteBuffer.wrap(buf, 0, n)
            while (bb.hasRemaining()) {
                val wrote = channel.write(bb, pos)
                pos += wrote
            }
            writtenForCall += n
            perChunkDone[chunkIndex].addAndGet(n.toLong())
            totalDone.addAndGet(n.toLong())
        }
    }

    private suspend fun downloadSingleStream(task: AppDownloadTask, tempFile: File) = coroutineScope {
        val targetUrl = task.resolvedUrl.ifBlank { task.url }
        var alreadyDone = if (task.supportsRanges && tempFile.exists()) tempFile.length() else 0L
        if (!task.supportsRanges && tempFile.exists()) {
            tempFile.delete()
            alreadyDone = 0L
        }

        val reqBuilder = buildRequest(task, targetUrl)
        if (alreadyDone > 0L) {
            reqBuilder.header("Range", "bytes=$alreadyDone-")
        }

        val call = client.newCall(reqBuilder.build())
        registerCall(task.id, call)

        val totalAtomic = AtomicLong(task.totalBytes)
        val doneAtomic = AtomicLong(alreadyDone)

        val reporter = launch {
            var lastBytes = doneAtomic.get()
            var lastTime = System.currentTimeMillis()
            var lastPersistTime = lastTime
            var smoothSpeed = 0.0
            while (isActive) {
                kotlinx.coroutines.delay(450L)
                val now = System.currentTimeMillis()
                val cur = doneAtomic.get()
                val tot = totalAtomic.get()
                val dt = ((now - lastTime) / 1000.0).coerceAtLeast(0.1)
                val instantSpeed = ((cur - lastBytes).coerceAtLeast(0L)) / dt
                smoothSpeed = if (smoothSpeed == 0.0) instantSpeed else (smoothSpeed * 0.65 + instantSpeed * 0.35)
                val remaining = if (tot > 0L) (tot - cur).coerceAtLeast(0L) else -1L
                val eta = if (remaining >= 0L && smoothSpeed > 1024.0) (remaining / smoothSpeed).toLong() else -1L

                val shouldPersist = (now - lastPersistTime >= 1500L || (tot > 0L && cur >= tot))
                updateMetric(task.id, DownloadMetrics(smoothSpeed.toLong(), eta))
                updateTask(task.id, persist = shouldPersist) {
                    it.copy(
                        downloadedBytes = cur,
                        totalBytes = tot,
                        chunkDone = listOf(cur),
                        updatedAtMs = now
                    )
                }
                if (shouldPersist) lastPersistTime = now
                lastBytes = cur
                lastTime = now
            }
        }

        try {
            call.execute().use { resp ->
                if (!resp.isSuccessful && resp.code != 416) {
                    throw RuntimeException("Server returned HTTP ${resp.code}")
                }
                val append = (resp.code == 206 && alreadyDone > 0L)
                if (!append) {
                    alreadyDone = 0L
                    doneAtomic.set(0L)
                    val len = resp.body?.contentLength() ?: -1L
                    if (len > 0L) totalAtomic.set(len)
                }
                val body = resp.body ?: throw RuntimeException("Empty response body")
                java.io.FileOutputStream(tempFile, append).use { out ->
                    val buf = ByteArray(BUFFER_SIZE)
                    val input = body.byteStream()
                    while (true) {
                        val n = input.read(buf)
                        if (n == -1) break
                        out.write(buf, 0, n)
                        doneAtomic.addAndGet(n.toLong())
                    }
                    out.flush()
                }
            }
            updateTask(task.id, persist = true) {
                it.copy(
                    downloadedBytes = doneAtomic.get(),
                    totalBytes = if (totalAtomic.get() > 0L) totalAtomic.get() else doneAtomic.get(),
                    chunkDone = listOf(doneAtomic.get()),
                    updatedAtMs = System.currentTimeMillis()
                )
            }
        } finally {
            reporter.cancel()
            unregisterCall(task.id, call)
        }
    }

    private data class ProbeResult(
        val finalUrl: String,
        val totalBytes: Long,
        val supportsRanges: Boolean,
        val suggestedName: String?,
        val mimeType: String?
    )

    private fun probeServer(task: AppDownloadTask): ProbeResult {
        val req = buildRequest(task, task.url)
            .header("Range", "bytes=0-0")
            .build()
        val call = client.newCall(req)
        registerCall(task.id, call)
        return try {
            call.execute().use { resp ->
                val finalUrl = resp.request.url.toString()
                val disposition = resp.header("Content-Disposition")
                val cType = resp.header("Content-Type")?.substringBefore(";")?.trim()
                val guessed = parseContentDispositionFileName(disposition)
                    ?: disposition?.let { URLUtil.guessFileName(finalUrl, it, cType) }
                when (resp.code) {
                    206 -> {
                        val contentRange = resp.header("Content-Range").orEmpty()
                        val total = contentRange.substringAfter("/", "").toLongOrNull() ?: -1L
                        ProbeResult(finalUrl, total, total > 0L, guessed, cType)
                    }
                    200 -> {
                        val accept = resp.header("Accept-Ranges").orEmpty()
                        val total = resp.header("Content-Length")?.toLongOrNull() ?: -1L
                        ProbeResult(
                            finalUrl,
                            total,
                            accept.contains("bytes", ignoreCase = true) && total > 0L,
                            guessed,
                            cType
                        )
                    }
                    else -> ProbeResult(finalUrl, -1L, false, guessed, cType)
                }
            }
        } catch (_: Exception) {
            ProbeResult(task.url, -1L, false, null, null)
        } finally {
            unregisterCall(task.id, call)
        }
    }

    private fun buildRequest(task: AppDownloadTask, url: String): Request.Builder {
        val b = Request.Builder().url(url)
        b.header("User-Agent", task.userAgent.ifBlank { DEFAULT_UA })
        if (task.cookies.isNotBlank()) b.header("Cookie", task.cookies)
        if (task.referer.isNotBlank()) b.header("Referer", task.referer)
        return b
    }

    private fun registerCall(taskId: String, call: Call) {
        activeCalls.computeIfAbsent(taskId) { mutableListOf() }.let { list ->
            synchronized(list) { list.add(call) }
        }
    }

    private fun unregisterCall(taskId: String, call: Call) {
        activeCalls[taskId]?.let { list ->
            synchronized(list) { list.remove(call) }
        }
    }

    private fun cancelCalls(taskId: String) {
        val list = activeCalls.remove(taskId) ?: return
        synchronized(list) {
            list.forEach { runCatching { it.cancel() } }
            list.clear()
        }
    }

    private fun updateTask(taskId: String, persist: Boolean = true, transform: (AppDownloadTask) -> AppDownloadTask) {
        synchronized(stateLock) {
            val updated = _tasks.value.map { if (it.id == taskId) transform(it) else it }
            _tasks.value = updated
            if (persist) saveTasksLocked(updated)
        }
    }

    private fun updateMetric(taskId: String, metric: DownloadMetrics) {
        _metrics.value = _metrics.value + (taskId to metric)
    }

    private fun clearMetric(taskId: String) {
        if (_metrics.value.containsKey(taskId)) {
            _metrics.value = _metrics.value - taskId
        }
    }

    private fun downloadDirectory(context: Context): File {
        val ext = context.getExternalFilesDir(Environment.DIRECTORY_DOWNLOADS)
        val base = ext ?: File(context.filesDir, "downloads")
        return File(base, "MCU Tracker")
    }

    private fun sanitizeFileName(raw: String): String {
        return raw.replace(Regex("[\\\\/:*?\"<>|]+"), "_")
            .trim()
            .take(120)
            .ifBlank { "mcu-download-${System.currentTimeMillis()}" }
    }

    private fun makeUniqueFileName(dir: File, fileName: String): String {
        if (!File(dir, fileName).exists() && !File(dir, "$fileName.part").exists()) return fileName
        val dot = fileName.lastIndexOf('.')
        val base = if (dot > 0) fileName.substring(0, dot) else fileName
        val ext = if (dot > 0) fileName.substring(dot) else ""
        var i = 1
        while (i < 500) {
            val candidate = "$base ($i)$ext"
            if (!File(dir, candidate).exists() && !File(dir, "$candidate.part").exists()) return candidate
            i++
        }
        return "${base}_${System.currentTimeMillis()}$ext"
    }

    private fun isGenericName(name: String): Boolean {
        val low = name.lowercase()
        return low.isBlank() ||
            low.startsWith("download") ||
            low.startsWith("file") ||
            low.endsWith(".bin")
    }

    private fun resolveMimeType(fileName: String, rawMime: String?): String {
        val ext = fileName.substringAfterLast('.', "").lowercase()
        if (ext == "apk") return "application/vnd.android.package-archive"
        if (!rawMime.isNullOrBlank() && rawMime != "application/octet-stream") return rawMime
        val guessed = MimeTypeMap.getSingleton().getMimeTypeFromExtension(ext)
        return guessed ?: "application/octet-stream"
    }

    private fun saveTasksLocked(list: List<AppDownloadTask>) {
        runCatching {
            val prefs = appContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            prefs.edit().putString(KEY_TASKS, json.encodeToString(list.take(100))).apply()
        }
    }

    private fun parseContentDispositionFileName(disposition: String?): String? {
        if (disposition.isNullOrBlank()) return null
        // 1. Prefer RFC 5987 filename*=UTF-8''...
        val extMatch = Regex("""filename\*\s*=\s*(?:UTF-8''|utf-8''|[^']*''\s*)?([^;\r\n]+)""", RegexOption.IGNORE_CASE)
            .find(disposition)
        if (extMatch != null) {
            val raw = extMatch.groupValues[1].trim().trim('"', '\'')
            val decoded = runCatching { java.net.URLDecoder.decode(raw, "UTF-8") }.getOrDefault(raw)
            if (decoded.isNotBlank()) return decoded
        }
        // 2. Fallback to filename="..." or filename=...
        val stdMatch = Regex("""filename\s*=\s*(?:"([^"]+)"|([^;\r\n]+))""", RegexOption.IGNORE_CASE)
            .find(disposition)
        if (stdMatch != null) {
            val raw = (stdMatch.groupValues[1].ifBlank { stdMatch.groupValues[2] }).trim().trim('"', '\'')
            if (raw.isNotBlank()) return raw
        }
        return null
    }

    private fun loadTasks(): List<AppDownloadTask> {
        return runCatching {
            val prefs = appContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            val raw = prefs.getString(KEY_TASKS, null) ?: return emptyList()
            json.decodeFromString<List<AppDownloadTask>>(raw)
        }.getOrDefault(emptyList())
    }
}
