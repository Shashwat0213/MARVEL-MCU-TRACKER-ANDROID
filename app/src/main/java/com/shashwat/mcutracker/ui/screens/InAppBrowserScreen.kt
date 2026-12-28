package com.shashwat.mcutracker.ui.screens

import android.annotation.SuppressLint
import android.graphics.Bitmap
import android.net.Uri
import android.os.Message
import android.webkit.CookieManager
import android.webkit.URLUtil
import android.webkit.WebChromeClient
import android.webkit.WebResourceRequest
import android.webkit.WebSettings
import android.webkit.WebView
import android.webkit.WebViewClient
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ArrowBack
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.Refresh
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import com.shashwat.mcutracker.data.AppConfig
import com.shashwat.mcutracker.data.AppDownloader
import com.shashwat.mcutracker.data.ExternalLinkHelper
import com.shashwat.mcutracker.ui.theme.LocalHeroPalette
import com.shashwat.mcutracker.ui.theme.OrbitronFontFamily

/**
 * In-app WebView browser so movie download/watch links stay INSIDE the app.
 * Features:
 * - Back navigation through WebView history (then closes browser)
 * - Close & Refresh buttons + linear progress bar
 * - YouTube links automatically open in the original YouTube app
 * - DownloadListener wired to high-speed resumable AppDownloader (4x parallel chunks + Pause/Resume)
 */
@SuppressLint("SetJavaScriptEnabled")
@Composable
fun InAppBrowserScreen(
    initialTitle: String,
    initialUrl: String,
    onToast: (String) -> Unit,
    onOpenDownloads: () -> Unit = {},
    onClose: () -> Unit
) {
    val palette = LocalHeroPalette.current

    var webViewRef by remember { mutableStateOf<WebView?>(null) }
    var pageTitle by remember { mutableStateOf(initialTitle) }
    var currentUrl by remember { mutableStateOf(initialUrl) }
    var progress by remember { mutableIntStateOf(0) }
    var isLoading by remember { mutableStateOf(true) }

    val handleBack = {
        val wv = webViewRef
        if (wv != null && wv.canGoBack()) {
            wv.goBack()
        } else {
            onClose()
        }
    }

    BackHandler(onBack = handleBack)

    DisposableEffect(Unit) {
        onDispose {
            runCatching {
                webViewRef?.stopLoading()
                webViewRef?.destroy()
                webViewRef = null
            }
        }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(palette.bg)
            .statusBarsPadding()
            .navigationBarsPadding()
    ) {
        // Browser Toolbar
        Surface(color = palette.card, modifier = Modifier.fillMaxWidth()) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 4.dp, vertical = 6.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                IconButton(onClick = handleBack) {
                    Icon(Icons.AutoMirrored.Outlined.ArrowBack, contentDescription = "Back", tint = palette.text)
                }
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = pageTitle.ifBlank { "In-App Browser" },
                        color = palette.text,
                        fontFamily = OrbitronFontFamily,
                        fontSize = 12.sp,
                        fontWeight = FontWeight.Bold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = runCatching { Uri.parse(currentUrl).host ?: currentUrl }.getOrDefault(currentUrl),
                        color = palette.muted,
                        fontSize = 10.sp,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                IconButton(onClick = { webViewRef?.reload() }) {
                    Icon(Icons.Outlined.Refresh, contentDescription = "Reload", tint = palette.accent)
                }
                IconButton(onClick = onClose) {
                    Icon(Icons.Outlined.Close, contentDescription = "Close", tint = palette.text)
                }
            }
        }

        if (isLoading && progress in 0..99) {
            LinearProgressIndicator(
                progress = { (progress / 100f).coerceIn(0.05f, 1f) },
                color = palette.accent,
                trackColor = palette.card2,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(3.dp)
            )
        }

        AndroidView(
            modifier = Modifier
                .fillMaxSize()
                .weight(1f),
            factory = { ctx ->
                WebView(ctx).apply {
                    CookieManager.getInstance().setAcceptCookie(true)
                    CookieManager.getInstance().setAcceptThirdPartyCookies(this, true)

                    settings.apply {
                        javaScriptEnabled = true
                        domStorageEnabled = true
                        loadWithOverviewMode = true
                        useWideViewPort = true
                        builtInZoomControls = true
                        displayZoomControls = false
                        mediaPlaybackRequiresUserGesture = false
                        mixedContentMode = WebSettings.MIXED_CONTENT_COMPATIBILITY_MODE
                        allowFileAccess = false
                        setSupportMultipleWindows(true)
                    }

                    webChromeClient = object : WebChromeClient() {
                        override fun onProgressChanged(view: WebView?, newProgress: Int) {
                            progress = newProgress
                            isLoading = newProgress < 100
                        }

                        override fun onReceivedTitle(view: WebView?, title: String?) {
                            if (!title.isNullOrBlank()) pageTitle = title
                        }

                        // Handle legitimate target="_blank" download links inside the same WebView
                        override fun onCreateWindow(
                            view: WebView?,
                            isDialog: Boolean,
                            isUserGesture: Boolean,
                            resultMsg: Message?
                        ): Boolean {
                            if (!isUserGesture) return false
                            val hitTest = view?.hitTestResult
                            val targetUrl = hitTest?.extra.orEmpty()
                            val safe = AppConfig.safeUrl(targetUrl)
                            if (safe.isBlank()) return false
                            if (ExternalLinkHelper.isYouTubeUrl(safe)) {
                                ExternalLinkHelper.openYouTube(ctx, safe)
                            } else {
                                view?.loadUrl(safe)
                            }
                            return false
                        }
                    }

                    webViewClient = object : WebViewClient() {
                        override fun onPageStarted(view: WebView?, url: String?, favicon: Bitmap?) {
                            isLoading = true
                            if (!url.isNullOrBlank()) currentUrl = url
                        }

                        override fun onPageFinished(view: WebView?, url: String?) {
                            isLoading = false
                            progress = 100
                            if (!url.isNullOrBlank()) currentUrl = url
                        }

                        override fun shouldOverrideUrlLoading(view: WebView?, request: WebResourceRequest?): Boolean {
                            val target = request?.url?.toString().orEmpty()
                            val safe = AppConfig.safeUrl(target)
                            if (safe.isBlank()) {
                                // Block unsafe/non-http schemes (like intent:// ad hijacks) inside browser
                                return true
                            }
                            // Route YouTube links to original native YouTube app
                            if (ExternalLinkHelper.isYouTubeUrl(safe)) {
                                ExternalLinkHelper.openYouTube(ctx, safe)
                                return true
                            }
                            currentUrl = safe
                            return false // Keep download/watch navigation & redirects inside the in-app WebView
                        }
                    }

                    setDownloadListener { url, userAgent, contentDisposition, mimetype, _ ->
                        val safe = AppConfig.safeUrl(url)
                        if (safe.isBlank()) {
                            onToast("Unsupported download link.")
                            return@setDownloadListener
                        }
                        val cookies = runCatching { CookieManager.getInstance().getCookie(safe) }.getOrNull()
                        val guessed = URLUtil.guessFileName(safe, contentDisposition, mimetype)
                        val task = AppDownloader.enqueue(
                            context = ctx,
                            url = safe,
                            title = guessed.ifBlank { pageTitle },
                            contentDisposition = contentDisposition,
                            mimeType = mimetype,
                            cookies = cookies,
                            userAgent = userAgent,
                            referer = this.url
                        )
                        if (task != null) {
                            onToast("⚡ Fast download started: ${task.fileName}")
                            onOpenDownloads()
                        } else {
                            onToast("Could not start download.")
                        }
                    }

                    webViewRef = this
                    loadUrl(initialUrl)
                }
            }
        )
    }
}
