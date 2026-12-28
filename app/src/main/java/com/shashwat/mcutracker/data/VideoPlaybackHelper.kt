package com.shashwat.mcutracker.data

import android.content.Context
import android.content.Intent
import android.net.Uri
import androidx.compose.runtime.Immutable
import java.io.File
import java.io.FileInputStream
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
 * - Reliable video file detection via extension, MIME, file header magic bytes (fixes .bin movies!),
 *   and large-file fallback
 * - Exact container MIME & extension sniffing (MKV / MP4 / AVI / FLV / TS)
 * - Persistent resume playback position (SharedPreferences)
 * - Time formatting (MM:SS / HH:MM:SS)
 * - External player fallback (MX / VLC / system default) with corrected video MIME
 */
object VideoPlaybackHelper {
    private const val PREFS_NAME = "mcu_video_positions"
    private const val LARGE_MEDIA_FALLBACK_BYTES = 50L * 1024L * 1024L // 50 MB

    private val VIDEO_EXTENSIONS = setOf(
        "mp4", "mkv", "avi", "webm", "mov", "m4v", "3gp", "ts", "flv", "wmv", "mpeg", "mpg"
    )
    private val NON_VIDEO_EXTENSIONS = setOf(
        "apk", "zip", "rar", "7z", "tar", "gz", "pdf", "doc", "docx", "txt", "json", "srt", "vtt", "ass", "ssa",
        "jpg", "jpeg", "png", "webp", "gif", "mp3", "m4a", "flac", "wav", "ogg", "aac"
    )

    fun isVideoFile(fileNameOrUrl: String, mimeType: String? = null): Boolean {
        if (mimeType?.startsWith("video/", ignoreCase = true) == true) return true
        val clean = fileNameOrUrl.substringBefore('?').substringBefore('#')
        val ext = clean.substringAfterLast('.', "").lowercase(Locale.ROOT)
        return ext in VIDEO_EXTENSIONS
    }

    /**
     * Smart check for completed downloads: handles movies mislabeled as `.bin` / `application/octet-stream`
     * by checking the actual file header magic bytes (EBML/MKV, ftyp/MP4, RIFF/AVI, FLV, TS) and falling
     * back to treating non-archive/non-APK files >= 50 MB as playable video.
     */
    fun isPlayableDownload(
        fileName: String,
        mimeType: String?,
        localFilePath: String = "",
        sizeBytes: Long = 0L
    ): Boolean {
        val clean = fileName.substringBefore('?').substringBefore('#')
        val ext = clean.substringAfterLast('.', "").lowercase(Locale.ROOT)
        if (ext in NON_VIDEO_EXTENSIONS) return false
        if (isVideoFile(fileName, mimeType)) return true

        // Sniff actual file header bytes (handles .bin movies instantly!)
        if (localFilePath.isNotBlank()) {
            val sniffed = sniffContainer(File(localFilePath))
            if (sniffed != null) return true
        }

        // Safe fallback: a huge `.bin` or extensionless download (like 2.44 GB movie) is video
        return sizeBytes >= LARGE_MEDIA_FALLBACK_BYTES
    }

    /**
     * Detects actual video container from first 16-376 bytes of a file.
     * Returns Pair(extensionWithoutDot, mimeType) or null if unknown.
     */
    fun sniffContainer(file: File): Pair<String, String>? {
        if (!file.exists() || !file.isFile || file.length() < 12L) return null
        return runCatching {
            val header = ByteArray(380)
            val read = FileInputStream(file).use { it.read(header) }
            if (read < 12) return null

            // MKV / WebM (EBML header: 1A 45 DF A3)
            if (header[0] == 0x1A.toByte() && header[1] == 0x45.toByte() &&
                header[2] == 0xDF.toByte() && header[3] == 0xA3.toByte()
            ) {
                val headStr = String(header, 0, minOf(read, 64), Charsets.ISO_8859_1).lowercase(Locale.ROOT)
                return if (headStr.contains("webm")) "webm" to "video/webm" else "mkv" to "video/x-matroska"
            }

            // MP4 / MOV / M4V / 3GP ("ftyp" at offset 4..7)
            if (header[4] == 'f'.code.toByte() && header[5] == 't'.code.toByte() &&
                header[6] == 'y'.code.toByte() && header[7] == 'p'.code.toByte()
            ) {
                val brand = String(header, 8, minOf(4, read - 8), Charsets.ISO_8859_1).lowercase(Locale.ROOT)
                return when {
                    brand.startsWith("qt") -> "mov" to "video/quicktime"
                    brand.startsWith("3g") -> "3gp" to "video/3gpp"
                    else -> "mp4" to "video/mp4"
                }
            }

            // AVI ("RIFF" .... "AVI ")
            if (header[0] == 'R'.code.toByte() && header[1] == 'I'.code.toByte() &&
                header[2] == 'F'.code.toByte() && header[3] == 'F'.code.toByte() &&
                header[8] == 'A'.code.toByte() && header[9] == 'V'.code.toByte() &&
                header[10] == 'I'.code.toByte() && header[11] == ' '.code.toByte()
            ) {
                return "avi" to "video/x-msvideo"
            }

            // FLV ("FLV")
            if (header[0] == 'F'.code.toByte() && header[1] == 'L'.code.toByte() &&
                header[2] == 'V'.code.toByte()
            ) {
                return "flv" to "video/x-flv"
            }

            // MPEG-TS (0x47 sync byte every 188 bytes)
            if (read >= 377 && header[0] == 0x47.toByte() &&
                header[188] == 0x47.toByte() && header[376] == 0x47.toByte()
            ) {
                return "ts" to "video/mp2t"
            }

            // MPEG-PS (00 00 01 BA / B3)
            if (header[0] == 0x00.toByte() && header[1] == 0x00.toByte() &&
                header[2] == 0x01.toByte() &&
                (header[3] == 0xBA.toByte() || header[3] == 0xB3.toByte())
            ) {
                return "mpg" to "video/mpeg"
            }

            null
        }.getOrNull()
    }

    fun resolveVideoMimeType(fileName: String, rawMime: String?, localFilePath: String = ""): String {
        if (localFilePath.isNotBlank()) {
            sniffContainer(File(localFilePath))?.second?.let { return it }
        }
        if (rawMime?.startsWith("video/", ignoreCase = true) == true) return rawMime
        val ext = fileName.substringBefore('?').substringAfterLast('.', "").lowercase(Locale.ROOT)
        return when (ext) {
            "mkv" -> "video/x-matroska"
            "mp4", "m4v" -> "video/mp4"
            "webm" -> "video/webm"
            "avi" -> "video/x-msvideo"
            "mov" -> "video/quicktime"
            "3gp" -> "video/3gpp"
            "ts" -> "video/mp2t"
            else -> "video/*"
        }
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
        val file = if (target.localFilePath.isNotBlank()) File(target.localFilePath) else null
        val uri: Uri = if (file != null && file.exists()) {
            runCatching { AppDownloader.getFileUri(context, file) }.getOrNull()
                ?: Uri.parse(target.uriString)
        } else {
            Uri.parse(target.uriString)
        }
        val safeMime = resolveVideoMimeType(target.title, target.mimeType, target.localFilePath)
        return runCatching {
            val intent = Intent(Intent.ACTION_VIEW).apply {
                setDataAndType(uri, safeMime)
                addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            context.startActivity(intent)
            true
        }.getOrDefault(false)
    }

    private fun positionKey(raw: String): String = "pos_${raw.hashCode()}"
}
