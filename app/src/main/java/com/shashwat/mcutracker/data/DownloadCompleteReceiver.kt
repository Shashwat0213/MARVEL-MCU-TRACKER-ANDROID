package com.shashwat.mcutracker.data

import android.app.DownloadManager
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent

/**
 * Fires a custom "Download completed!" notification that opens the downloaded file when tapped,
 * matching the user's request for a polished native Android download experience.
 */
class DownloadCompleteReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        if (intent.action != DownloadManager.ACTION_DOWNLOAD_COMPLETE) return
        val downloadId = intent.getLongExtra(DownloadManager.EXTRA_DOWNLOAD_ID, -1L)
        if (downloadId <= 0L) return

        val dm = context.getSystemService(Context.DOWNLOAD_SERVICE) as? DownloadManager ?: return
        val query = DownloadManager.Query().setFilterById(downloadId)
        dm.query(query)?.use { cursor ->
            if (!cursor.moveToFirst()) return
            val statusIdx = cursor.getColumnIndex(DownloadManager.COLUMN_STATUS)
            val status = if (statusIdx >= 0) cursor.getInt(statusIdx) else -1
            val titleIdx = cursor.getColumnIndex(DownloadManager.COLUMN_TITLE)
            val title = if (titleIdx >= 0) cursor.getString(titleIdx).orEmpty() else "Movie file"
            val mimeIdx = cursor.getColumnIndex(DownloadManager.COLUMN_MEDIA_TYPE)
            val mimeType = if (mimeIdx >= 0) cursor.getString(mimeIdx) else null

            if (status == DownloadManager.STATUS_SUCCESSFUL) {
                val fileUri = runCatching { dm.getUriForDownloadedFile(downloadId) }.getOrNull()
                NotificationHelper.showDownloadComplete(
                    context = context,
                    title = title.ifBlank { "File" },
                    fileUri = fileUri,
                    mimeType = mimeType,
                    notificationId = (2000 + (downloadId % 1000)).toInt()
                )
            } else if (status == DownloadManager.STATUS_FAILED) {
                NotificationHelper.showUpdateNotification(
                    context = context,
                    title = "Download failed",
                    message = "$title could not be downloaded. Please try the link again.",
                    id = (3000 + (downloadId % 1000)).toInt()
                )
            }
        }
    }
}
