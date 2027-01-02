package com.shashwat.mcutracker.data

import android.content.Context
import android.content.Intent
import android.net.Uri

import androidx.browser.customtabs.CustomTabColorSchemeParams
import androidx.browser.customtabs.CustomTabsIntent

/**
 * Helper to route:
 * - YouTube trailer URLs directly into the original native YouTube app
 * - Watch/streaming URLs into themed Chrome Custom Tabs (full Chrome codecs, DRM & no WebView ; wv block)
 * - External browser fallback when needed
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
        return openInBrowser(context, safe)
    }

    /**
     * Opens a streaming/watch URL inside Chrome Custom Tabs styled with the app's active hero theme.
     * Keeps users in the app experience with Back/Close toolbar while using Chrome's full video engine.
     */
    fun openInCustomTab(
        context: Context,
        url: String,
        toolbarColorArgb: Int,
        isLight: Boolean = false
    ): Boolean {
        val safe = AppConfig.safeUrl(url)
        if (safe.isBlank()) return false
        val uri = Uri.parse(safe)

        val opened = runCatching {
            val colors = CustomTabColorSchemeParams.Builder()
                .setToolbarColor(toolbarColorArgb)
                .setNavigationBarColor(toolbarColorArgb)
                .build()
            val scheme = if (isLight) {
                CustomTabsIntent.COLOR_SCHEME_LIGHT
            } else {
                CustomTabsIntent.COLOR_SCHEME_DARK
            }
            val customTabs = CustomTabsIntent.Builder()
                .setColorScheme(scheme)
                .setDefaultColorSchemeParams(colors)
                .setShowTitle(true)
                .setUrlBarHidingEnabled(true)
                .setShareState(CustomTabsIntent.SHARE_STATE_ON)
                .build()
            customTabs.intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            customTabs.launchUrl(context, uri)
            true
        }.getOrDefault(false)

        return if (opened) true else openInBrowser(context, safe)
    }

    fun openInBrowser(context: Context, url: String): Boolean {
        val safe = AppConfig.safeUrl(url)
        if (safe.isBlank()) return false
        return runCatching {
            val browserIntent = Intent(Intent.ACTION_VIEW, Uri.parse(safe)).apply {
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            context.startActivity(browserIntent)
            true
        }.getOrDefault(false)
    }
}
