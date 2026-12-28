package com.shashwat.mcutracker.data

import android.content.Context
import android.content.Intent
import android.net.Uri

/**
 * Helper to route YouTube trailer URLs directly into the original native YouTube app
 * (falling back gracefully to the system browser if YouTube isn't installed).
 */
object ExternalLinkHelper {
    private const val YOUTUBE_PACKAGE = "com.google.android.youtube"

    fun isYouTubeUrl(url: String?): Boolean {
        val safe = AppConfig.safeUrl(url)
        if (safe.isBlank()) return false
        val host = runCatching { Uri.parse(safe).host?.lowercase().orEmpty() }.getOrDefault("")
        return host == "youtube.com" ||
            host == "www.youtube.com" ||
            host == "m.youtube.com" ||
            host == "music.youtube.com" ||
            host == "youtu.be" ||
            host == "www.youtu.be"
    }

    fun openYouTube(context: Context, url: String): Boolean {
        val safe = AppConfig.safeUrl(url)
        if (safe.isBlank()) return false
        val uri = Uri.parse(safe)

        // 1. Try launching original YouTube app directly
        val nativeOpened = runCatching {
            val ytIntent = Intent(Intent.ACTION_VIEW, uri).apply {
                setPackage(YOUTUBE_PACKAGE)
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            context.startActivity(ytIntent)
            true
        }.getOrDefault(false)
        if (nativeOpened) return true

        // 2. Fallback to system browser / chooser
        return runCatching {
            val browserIntent = Intent(Intent.ACTION_VIEW, uri).apply {
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            context.startActivity(browserIntent)
            true
        }.getOrDefault(false)
    }
}
