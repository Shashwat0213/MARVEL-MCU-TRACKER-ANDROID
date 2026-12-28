package com.shashwat.mcutracker.data

import android.app.DownloadManager
import android.content.Context
import android.content.Intent
import android.net.Uri
import androidx.compose.runtime.Immutable
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

@Immutable
data class DownloadEntry(
    val id: Long,
    val title: String,
    val uri: String,
    val localUri: String,
    val mimeType: String,
    val status: Int,
    val reason: Int,
    val bytesDownloaded: Long,
    val bytesTotal: Long,
    val lastModifiedMs: Long
) {
    val isActive: Boolean
        get() = status == DownloadManager.STATUS_RUNNING ||
            status == DownloadManager.STATUS_PENDING ||
            status == DownloadManager.STATUS_PAUSED

    val isCompleted: Boolean
        get() = status == DownloadManager.STATUS_SUCCESSFUL

    val isFailed: Boolean
        get() = status == DownloadManager.STATUS_FAILED

    val progressFraction: Float
        get() = if (bytesTotal > 0L) (bytesDownloaded.toFloat() / bytesTotal.toFloat()).coerceIn(0f, 1f) else 0f

    val progressPercent: Int
        get() = (progressFraction * 100f).toInt().coerceIn(0, 100)

    val statusLabel: String
        get() = when (status) {
            DownloadManager.STATUS_RUNNING -> "Downloading"
            DownloadManager.STATUS_PENDING -> "Queued"
            DownloadManager.STATUS_PAUSED -> "Paused"
            DownloadManager.STATUS_SUCCESSFUL -> "Completed"
            DownloadManager.STATUS_FAILED -> "Failed"
            else -> "Unknown"
        }

    val sizeText: String
        get() = when {
            bytesTotal > 0L -> "${formatBytes(bytesDownloaded)} / ${formatBytes(bytesTotal)}"
            bytesDownloaded > 0L -> formatBytes(bytesDownloaded)
            else -> "Starting…"
        }

    private fun formatBytes(bytes: Long): String {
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
}

/**
 * Tracks all files queued through Android DownloadManager so the Downloads tab shows
 * live progress bars, MB downloaded / total, status, cancel/remove, and tap-to-open.
 */
object DownloadTracker {
    suspend fun queryAll(context: Context): List<DownloadEntry> = withContext(Dispatchers.IO) {
        val dm = context.getSystemService(Context.DOWNLOAD_SERVICE) as? DownloadManager
            ?: return@withContext emptyList()
        val list = mutableListOf<DownloadEntry>()
        runCatching {
            val query = DownloadManager.Query()
            dm.query(query)?.use { c ->
                val idCol = c.getColumnIndex(DownloadManager.COLUMN_ID)
                val titleCol = c.getColumnIndex(DownloadManager.COLUMN_TITLE)
                val uriCol = c.getColumnIndex(DownloadManager.COLUMN_URI)
                val localUriCol = c.getColumnIndex(DownloadManager.COLUMN_LOCAL_URI)
                val mimeCol = c.getColumnIndex(DownloadManager.COLUMN_MEDIA_TYPE)
                val statusCol = c.getColumnIndex(DownloadManager.COLUMN_STATUS)
                val reasonCol = c.getColumnIndex(DownloadManager.COLUMN_REASON)
                val downCol = c.getColumnIndex(DownloadManager.COLUMN_BYTES_DOWNLOADED_SO_FAR)
                val totalCol = c.getColumnIndex(DownloadManager.COLUMN_TOTAL_SIZE_BYTES)
                val modCol = c.getColumnIndex(DownloadManager.COLUMN_LAST_MODIFIED_TIMESTAMP)

                while (c.moveToNext()) {
                    list.add(
                        DownloadEntry(
                            id = if (idCol >= 0) c.getLong(idCol) else -1L,
                            title = if (titleCol >= 0) c.getString(titleCol).orEmpty().ifBlank { "Movie download" } else "Movie download",
                            uri = if (uriCol >= 0) c.getString(uriCol).orEmpty() else "",
                            localUri = if (localUriCol >= 0) c.getString(localUriCol).orEmpty() else "",
                            mimeType = if (mimeCol >= 0) c.getString(mimeCol).orEmpty() else "",
                            status = if (statusCol >= 0) c.getInt(statusCol) else -1,
                            reason = if (reasonCol >= 0) c.getInt(reasonCol) else 0,
                            bytesDownloaded = if (downCol >= 0) c.getLong(downCol).coerceAtLeast(0L) else 0L,
                            bytesTotal = if (totalCol >= 0) c.getLong(totalCol) else -1L,
                            lastModifiedMs = if (modCol >= 0) c.getLong(modCol) else 0L
                        )
                    )
                }
            }
        }
        list.sortedByDescending { it.lastModifiedMs }
    }

    fun remove(context: Context, downloadId: Long) {
        val dm = context.getSystemService(Context.DOWNLOAD_SERVICE) as? DownloadManager ?: return
        runCatching { dm.remove(downloadId) }
    }

    fun openFile(context: Context, entry: DownloadEntry): Boolean {
        val dm = context.getSystemService(Context.DOWNLOAD_SERVICE) as? DownloadManager ?: return false
        val uri: Uri = runCatching { dm.getUriForDownloadedFile(entry.id) }.getOrNull()
            ?: entry.localUri.takeIf { it.isNotBlank() }?.let { Uri.parse(it) }
            ?: return false
        return runCatching {
            val intent = Intent(Intent.ACTION_VIEW).apply {
                setDataAndType(uri, entry.mimeType.takeIf { it.isNotBlank() } ?: "*/*")
                addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            context.startActivity(intent)
            true
        }.getOrDefault(false)
    }
}
