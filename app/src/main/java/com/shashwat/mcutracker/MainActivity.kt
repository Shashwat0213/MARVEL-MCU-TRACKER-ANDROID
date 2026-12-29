package com.shashwat.mcutracker

import android.Manifest
import android.content.Context
import android.content.pm.PackageManager
import android.net.ConnectivityManager
import android.net.Network
import android.net.NetworkCapabilities
import android.net.NetworkRequest
import android.os.Build
import android.os.Bundle
import android.view.Display
import android.view.WindowManager
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.activity.viewModels
import androidx.core.content.ContextCompat
import androidx.core.splashscreen.SplashScreen.Companion.installSplashScreen
import com.shashwat.mcutracker.ui.McuRootApp
import com.shashwat.mcutracker.ui.state.MainViewModel

class MainActivity : ComponentActivity() {
    private val vm: MainViewModel by viewModels()
    private var connectivityManager: ConnectivityManager? = null
    private var networkCallback: ConnectivityManager.NetworkCallback? = null

    private val notifPermissionLauncher = registerForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { granted ->
        if (!granted) {
            vm.toggleNotifications(false)
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        val splash = installSplashScreen()
        splash.setKeepOnScreenCondition { false }
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        requestHighRefreshRate()
        registerNetworkMonitor()

        // Ask Android 13+ notification permission cleanly if enabled
        if (vm.state.value.notificationsEnabled) {
            requestNotificationPermissionIfNeeded()
        }

        handleIntent(intent)

        setContent {
            McuRootApp(
                vm = vm,
                onRequestNotificationPermission = ::requestNotificationPermissionIfNeeded
            )
        }
    }

    override fun onNewIntent(intent: android.content.Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        handleIntent(intent)
    }

    private fun handleIntent(intent: android.content.Intent?) {
        val openTab = intent?.getStringExtra(com.shashwat.mcutracker.data.DownloadService.EXTRA_OPEN_TAB)
        if (openTab == "downloads") {
            vm.setTab(com.shashwat.mcutracker.data.MainTab.DOWNLOADS)
        }
        val data = intent?.data ?: return
        val movieId = when {
            data.scheme == "mcutracker" && data.host == "movie" ->
                data.getQueryParameter("id")?.trim().orEmpty()
                    .ifBlank { data.lastPathSegment?.trim().orEmpty() }
            else -> data.getQueryParameter("movie")?.trim().orEmpty()
        }
        if (movieId.isNotBlank()) {
            vm.handleDeepLinkMovie(movieId)
        }
    }

    override fun onDestroy() {
        super.onDestroy()
        runCatching {
            networkCallback?.let { connectivityManager?.unregisterNetworkCallback(it) }
        }
    }

    private fun requestNotificationPermissionIfNeeded() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            val granted = ContextCompat.checkSelfPermission(
                this,
                Manifest.permission.POST_NOTIFICATIONS
            ) == PackageManager.PERMISSION_GRANTED
            if (!granted) {
                notifPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
            }
        }
    }

    private fun registerNetworkMonitor() {
        runCatching {
            val cm = getSystemService(Context.CONNECTIVITY_SERVICE) as ConnectivityManager
            connectivityManager = cm

            val active = cm.activeNetwork
            val caps = active?.let { cm.getNetworkCapabilities(it) }
            val hasNet = caps?.hasCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET) == true
            vm.setOffline(!hasNet)

            val callback = object : ConnectivityManager.NetworkCallback() {
                override fun onAvailable(network: Network) {
                    vm.setOffline(false)
                    vm.onNetworkReconnected()
                }

                override fun onLost(network: Network) {
                    vm.setOffline(true)
                }
            }
            networkCallback = callback
            val request = NetworkRequest.Builder()
                .addCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET)
                .build()
            cm.registerNetworkCallback(request, callback)
        }
    }

    /**
     * Request the highest supported refresh rate (90Hz / 120Hz / 144Hz) at current resolution
     * so scrolling and Compose animations feel silky smooth instead of locked at 60Hz.
     */
    private fun requestHighRefreshRate() {
        runCatching {
            val display: Display? = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
                display
            } else {
                @Suppress("DEPRECATION")
                windowManager.defaultDisplay
            }
            if (display != null && Build.VERSION.SDK_INT >= Build.VERSION_CODES.M) {
                val activeMode = display.mode
                val bestMode = display.supportedModes
                    .filter {
                        it.physicalWidth == activeMode.physicalWidth &&
                            it.physicalHeight == activeMode.physicalHeight
                    }
                    .maxByOrNull { it.refreshRate }
                if (bestMode != null && bestMode.refreshRate > 61f) {
                    val attrs = window.attributes
                    attrs.preferredDisplayModeId = bestMode.modeId
                    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                        attrs.layoutInDisplayCutoutMode =
                            WindowManager.LayoutParams.LAYOUT_IN_DISPLAY_CUTOUT_MODE_SHORT_EDGES
                    }
                    window.attributes = attrs
                }
            }
        }
    }
}
