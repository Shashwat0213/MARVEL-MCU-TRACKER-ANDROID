package com.shashwat.mcutracker.data

import android.content.Context
import android.content.Intent
import android.net.Uri
import androidx.compose.runtime.Immutable
import java.io.File
import java.util.Locale

@Immutable
data class VideoPlayerTarget(
    val title: String,
    val uriString: String,
    val mimeType: String = "video/*",
    val localFilePath: String = ""
)

/**
 * Helpers for the built-in MX Player-style video player:
 * - Video file detection (extension + MIME)
 * - Persistent resume playback position (SharedPreferences)
 * - Time formatting (MM:SS / HH:MM:SS)
 * - External player fallback (MX / VLC / system default)
 */
object VideoPlaybackHelper {
    private const val PREFS_NAME = "mcu_video_positions"
    private val VIDEO_EXTENSIONS = setOf(
        "mp4", "mkv", "avi", "webm", "mov", "m4v", "3gp", "ts", "flv", "wmv", "mpeg", "mpg"
    )

    fun isVideoFile(fileNameOrUrl: String, mimeType: String? = null): Boolean {
        if (mimeType?.startsWith("video/", ignoreCase = true) == true) return true
        val clean = fileNameOrUrl.substringBefore('?').substringBefore('#')
        val ext = clean.substringAfterLast('.', "").lowercase(Locale.ROOT)
        return ext in VIDEO_EXTENSIONS
    }

    fun getSavedPosition(context: Context, key: String): Long {
        if (key.isBlank()) return 0L
        return runCatching {
            context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
                .getLong(positionKey(key), 0L)
                .coerceAtLeast(0L)
        }.getOrDefault(0L)
    }

    fun savePosition(context: Context, key: String, positionMs: Long, durationMs: Long) {
        if (key.isBlank() || durationMs <= 0L) return
        val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        val k = positionKey(key)
        // Reset saved position if movie is basically finished (>= 96%) or near start (< 5s)
        if (positionMs < 5_000L || positionMs.toDouble() / durationMs.toDouble() >= 0.96) {
            prefs.edit().remove(k).apply()
        } else {
            prefs.edit().putLong(k, positionMs).apply()
        }
    }

    fun formatDuration(ms: Long): String {
        val totalSec = (ms.coerceAtLeast(0L)) / 1000L
        val h = totalSec / 3600L
        val m = (totalSec % 3600L) / 60L
        val s = totalSec % 60L
        return if (h > 0L) {
            String.format(Locale.US, "%d:%02d:%02d", h, m, s)
        } else {
            String.format(Locale.US, "%02d:%02d", m, s)
        }
    }

    fun openExternal(context: Context, target: VideoPlayerTarget): Boolean {
        val uri: Uri = if (target.localFilePath.isNotBlank() && File(target.localFilePath).exists()) {
            runCatching { AppDownloader.getFileUri(context, File(target.localFilePath)) }.getOrNull()
                ?: Uri.parse(target.uriString)
        } else {
            Uri.parse(target.uriString)
        }
        return runCatching {
            val intent = Intent(Intent.ACTION_VIEW).apply {
                setDataAndType(uri, target.mimeType.ifBlank { "video/*" })
                addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            context.startActivity(intent)
            true
        }.getOrDefault(false)
    }

    private fun positionKey(raw: String): String = "pos_${raw.hashCode()}"
}
