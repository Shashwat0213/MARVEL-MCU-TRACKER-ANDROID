package com.shashwat.mcutracker.data

import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.provider.Settings
import androidx.compose.runtime.Immutable
import com.shashwat.mcutracker.BuildConfig
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import okhttp3.OkHttpClient
import okhttp3.Request
import java.io.File

@Immutable
data class AppUpdateInfo(
    val versionName: String,
    val tagName: String,
    val title: String,
    val changelog: String,
    val apkUrl: String,
    val releasePageUrl: String
)

enum class InstallResult {
    STARTED,
    NEEDS_PERMISSION,
    FAILED
}

/**
 * Checks the official GitHub Releases API for newer versions of MCU Tracker and launches
 * Android's native in-place APK installer via FileProvider once downloaded.
 */
object UpdateChecker {
    private const val LATEST_RELEASE_API =
        "https://api.github.com/repos/Shashwat0213/MARVEL-MCU-TRACKER/releases/latest"
    private const val FALLBACK_APK_URL =
        "https://github.com/Shashwat0213/MARVEL-MCU-TRACKER-ANDROID/releases/download/debug-latest/marvel-mcu-tracker-debug.apk"

    private val json = Json { ignoreUnknownKeys = true }
    private val apkUrlRegex = Regex("""https://github\.com/[^\s\)\"'>]+\.apk""", RegexOption.IGNORE_CASE)
    private val badgeLineRegex = Regex("""^\s*\[!\[.*\]\(.*\)\]\(.*\)\s*$""")

    suspend fun checkForUpdate(
        client: OkHttpClient,
        currentVersion: String = BuildConfig.VERSION_NAME
    ): Result<AppUpdateInfo?> = withContext(Dispatchers.IO) {
        runCatching {
            val req = Request.Builder()
                .url(LATEST_RELEASE_API)
                .header("Accept", "application/vnd.github+json")
                .header("User-Agent", "MCU-Tracker-Android/${BuildConfig.VERSION_NAME}")
                .build()

            client.newCall(req).execute().use { resp ->
                if (!resp.isSuccessful) {
                    throw RuntimeException("Update check failed (HTTP ${resp.code})")
                }
                val raw = resp.body?.string().orEmpty()
                val obj = json.parseToJsonElement(raw).jsonObject
                val tag = obj["tag_name"]?.jsonPrimitive?.content.orEmpty().trim()
                val cleanRemote = tag.removePrefix("v").removePrefix("V").trim()
                if (cleanRemote.isBlank() || !isNewerVersion(cleanRemote, currentVersion)) {
                    return@runCatching null
                }

                val releaseName = obj["name"]?.jsonPrimitive?.content.orEmpty().ifBlank { "MCU Tracker v$cleanRemote" }
                val body = obj["body"]?.jsonPrimitive?.content.orEmpty()
                val htmlUrl = obj["html_url"]?.jsonPrimitive?.content.orEmpty()

                val assetApk = obj["assets"]?.jsonArray
                    ?.mapNotNull { it.jsonObject }
                    ?.firstOrNull { asset ->
                        asset["name"]?.jsonPrimitive?.content?.endsWith(".apk", ignoreCase = true) == true
                    }
                    ?.get("browser_download_url")?.jsonPrimitive?.content
                    ?.takeIf { AppConfig.safeUrl(it).isNotBlank() }

                val bodyApk = apkUrlRegex.find(body)?.value?.takeIf { AppConfig.safeUrl(it).isNotBlank() }
                val apkUrl = assetApk ?: bodyApk ?: FALLBACK_APK_URL

                AppUpdateInfo(
                    versionName = cleanRemote,
                    tagName = tag,
                    title = releaseName,
                    changelog = cleanChangelog(body),
                    apkUrl = apkUrl,
                    releasePageUrl = htmlUrl
                )
            }
        }
    }

    fun isNewerVersion(remote: String, current: String): Boolean {
        val rParts = remote.split(".", "-", "_").mapNotNull { it.toIntOrNull() }
        val cParts = current.split(".", "-", "_").mapNotNull { it.toIntOrNull() }
        if (rParts.isEmpty() || cParts.isEmpty()) return false
        val maxLen = maxOf(rParts.size, cParts.size)
        for (i in 0 until maxLen) {
            val r = rParts.getOrElse(i) { 0 }
            val c = cParts.getOrElse(i) { 0 }
            if (r != c) return r > c
        }
        return false
    }

    fun installApk(context: Context, apkFile: File): InstallResult {
        if (!apkFile.exists()) return InstallResult.FAILED
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val canInstall = runCatching { context.packageManager.canRequestPackageInstalls() }.getOrDefault(false)
            if (!canInstall) {
                runCatching {
                    val settingsIntent = Intent(
                        Settings.ACTION_MANAGE_UNKNOWN_APP_SOURCES,
                        Uri.parse("package:${context.packageName}")
                    ).apply {
                        addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                    }
                    context.startActivity(settingsIntent)
                }
                return InstallResult.NEEDS_PERMISSION
            }
        }
        return runCatching {
            val uri = AppDownloader.getFileUri(context, apkFile)
            val intent = Intent(Intent.ACTION_VIEW).apply {
                setDataAndType(uri, "application/vnd.android.package-archive")
                addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            context.startActivity(intent)
            InstallResult.STARTED
        }.getOrDefault(InstallResult.FAILED)
    }

    private fun cleanChangelog(markdown: String): String {
        val lines = markdown.lines()
            .filterNot { badgeLineRegex.matches(it) }
            .map { it.trim() }
            .filterNot { it.isBlank() || it == "---" }
            .take(12)
            .map { line ->
                line.removePrefix("### ")
                    .removePrefix("## ")
                    .removePrefix("# ")
                    .replace("**", "")
                    .replace("`", "")
            }
        return lines.joinToString("\n").ifBlank { "Bug fixes, speed improvements, and latest updates." }
    }
}
