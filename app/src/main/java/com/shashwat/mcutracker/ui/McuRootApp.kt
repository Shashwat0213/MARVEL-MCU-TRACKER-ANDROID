package com.shashwat.mcutracker.ui

import android.webkit.WebStorage
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Download
import androidx.compose.material.icons.outlined.Home
import androidx.compose.material.icons.outlined.Movie
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material3.Badge
import androidx.compose.material3.BadgedBox
import androidx.compose.material3.Icon
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationBarItemDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import coil.imageLoader
import com.shashwat.mcutracker.McuTrackerApp
import com.shashwat.mcutracker.data.AppDownloader
import com.shashwat.mcutracker.data.AppUpdateInfo
import com.shashwat.mcutracker.data.DownloadTracker
import com.shashwat.mcutracker.data.MainTab
import com.shashwat.mcutracker.data.MainUiStateFilterHelper
import com.shashwat.mcutracker.data.UpdateChecker
import com.shashwat.mcutracker.data.VideoPlayerTarget
import com.shashwat.mcutracker.ui.components.ArcSplashLoader
import com.shashwat.mcutracker.ui.components.UpdateAvailableDialog
import com.shashwat.mcutracker.ui.screens.AdminScreen
import com.shashwat.mcutracker.ui.screens.AuthScreen
import com.shashwat.mcutracker.ui.screens.DownloadsScreen
import com.shashwat.mcutracker.ui.screens.FeedbackModal
import com.shashwat.mcutracker.ui.screens.HomeTabScreen
import com.shashwat.mcutracker.ui.screens.InAppBrowserScreen
import com.shashwat.mcutracker.ui.screens.MovieDetailDialog
import com.shashwat.mcutracker.ui.screens.ResetTrackerDialog
import com.shashwat.mcutracker.ui.screens.SettingsTabScreen
import com.shashwat.mcutracker.ui.screens.SmoothCatalogScreen
import com.shashwat.mcutracker.ui.screens.VideoPlayerScreen
import com.shashwat.mcutracker.ui.state.MainViewModel
import com.shashwat.mcutracker.ui.theme.LocalHeroPalette
import com.shashwat.mcutracker.ui.theme.McuTrackerTheme
import com.shashwat.mcutracker.ui.theme.OrbitronFontFamily
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import java.io.File

@OptIn(coil.annotation.ExperimentalCoilApi::class)
@Composable
fun McuRootApp(
    vm: MainViewModel,
    onRequestNotificationPermission: () -> Unit = {}
) {
    val state by vm.state.collectAsStateWithLifecycle()
    val snackbarHostState = remember { SnackbarHostState() }
    val context = LocalContext.current
    val haptics = LocalHapticFeedback.current
    val scope = rememberCoroutineScope()
    val app = remember(context) { context.applicationContext as McuTrackerApp }

    var showResetConfirm by remember { mutableStateOf(false) }
    var legacyActiveCount by remember { mutableIntStateOf(0) }
    var availableUpdate by remember { mutableStateOf<AppUpdateInfo?>(null) }
    var checkingUpdate by remember { mutableStateOf(false) }
    var autoUpdateChecked by remember { mutableStateOf(false) }
    var videoTarget by remember { mutableStateOf<VideoPlayerTarget?>(null) }

    LaunchedEffect(Unit) { AppDownloader.init(context) }
    val appTasks by AppDownloader.tasks.collectAsState()
    val activeDownloadCount = remember(appTasks, legacyActiveCount) {
        appTasks.count { it.isActive } + legacyActiveCount
    }

    val filteredMovies = remember(
        state.movies,
        state.searchQuery,
        state.filter,
        state.activeCategoryFilter,
        state.sort,
        state.tracker
    ) {
        MainUiStateFilterHelper.compute(state)
    }

    var cacheSizeText by remember(state.currentTab) {
        mutableStateOf(formatCacheSize(context.cacheDir))
    }

    // Silent OTA update check once after boot
    LaunchedEffect(state.isBooting) {
        if (!state.isBooting && !autoUpdateChecked && !state.isOffline) {
            autoUpdateChecked = true
            delay(1500L)
            UpdateChecker.checkForUpdate(app.httpClient).onSuccess { info ->
                if (info != null) availableUpdate = info
            }
        }
    }

    // Lightweight background check for legacy DownloadManager active count
    LaunchedEffect(state.isBooting, state.browserTarget) {
        if (state.isBooting) return@LaunchedEffect
        while (true) {
            val all = DownloadTracker.queryAll(context)
            legacyActiveCount = all.count { it.isActive }
            delay(if (legacyActiveCount > 0) 1500L else 6000L)
        }
    }

    val triggerUpdateCheck: () -> Unit = {
        if (!checkingUpdate) {
            checkingUpdate = true
            scope.launch {
                val res = UpdateChecker.checkForUpdate(app.httpClient)
                checkingUpdate = false
                res.onSuccess { info ->
                    if (info != null) {
                        availableUpdate = info
                    } else {
                        vm.showToast("You're on the latest version (v${com.shashwat.mcutracker.BuildConfig.VERSION_NAME})!")
                    }
                }.onFailure { err ->
                    vm.showToast(err.message ?: "Could not check for updates.")
                }
            }
        }
    }

    LaunchedEffect(Unit) {
        vm.toasts.collect { msg ->
            snackbarHostState.showSnackbar(msg)
        }
    }

    McuTrackerTheme(heroTheme = state.heroTheme, lightMode = state.lightMode) {
        val palette = LocalHeroPalette.current
        val browserTarget = state.browserTarget
        val activeVideo = videoTarget

        when {
            state.isBooting -> {
                ArcSplashLoader()
            }
            activeVideo != null -> {
                Box(modifier = Modifier.fillMaxSize()) {
                    VideoPlayerScreen(
                        target = activeVideo,
                        onToast = vm::showToast,
                        onClose = { videoTarget = null }
                    )
                    SnackbarHost(
                        hostState = snackbarHostState,
                        modifier = Modifier.align(androidx.compose.ui.Alignment.BottomCenter)
                    )
                }
            }
            browserTarget != null -> {
                InAppBrowserScreen(
                    initialTitle = browserTarget.title,
                    initialUrl = browserTarget.url,
                    onToast = vm::showToast,
                    onOpenDownloads = {
                        vm.closeBrowser()
                        vm.closeMovie()
                        vm.setTab(MainTab.DOWNLOADS)
                    },
                    onClose = vm::closeBrowser
                )
            }
            state.showAuthScreen -> {
                Box(modifier = Modifier.fillMaxSize()) {
                    AuthScreen(
                        state = state,
                        onSignIn = vm::signIn,
                        onSignUp = vm::signUp,
                        onGoogleSignIn = { vm.signInWithGoogle(context) },
                        onForgotPassword = vm::sendPasswordReset,
                        onGuest = vm::continueAsGuest,
                        onClearError = vm::clearAuthError
                    )
                    SnackbarHost(
                        hostState = snackbarHostState,
                        modifier = Modifier.align(androidx.compose.ui.Alignment.BottomCenter)
                    )
                }
            }
            state.showAdmin && state.isAdmin -> {
                AdminScreen(
                    state = state,
                    vm = vm,
                    snackbarHostState = snackbarHostState,
                    onClose = vm::closeAdmin
                )
            }
            else -> {
                // Back button returns to Home tab before exiting the app
                BackHandler(enabled = state.currentTab != MainTab.HOME && state.selectedMovie == null && !state.showFeedback && !showResetConfirm) {
                    vm.setTab(MainTab.HOME)
                }

                Scaffold(
                    containerColor = palette.bg,
                    snackbarHost = { SnackbarHost(snackbarHostState) },
                    bottomBar = {
                        NavigationBar(
                            containerColor = palette.card,
                            contentColor = palette.text
                        ) {
                            MainTab.entries.forEach { tab ->
                                val selected = state.currentTab == tab
                                val icon = when (tab) {
                                    MainTab.HOME -> Icons.Outlined.Home
                                    MainTab.CATALOG -> Icons.Outlined.Movie
                                    MainTab.DOWNLOADS -> Icons.Outlined.Download
                                    MainTab.SETTINGS -> Icons.Outlined.Settings
                                }
                                NavigationBarItem(
                                    selected = selected,
                                    onClick = {
                                        if (!selected) {
                                            haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                            vm.setTab(tab)
                                        }
                                    },
                                    icon = {
                                        if (tab == MainTab.DOWNLOADS && activeDownloadCount > 0) {
                                            BadgedBox(
                                                badge = {
                                                    Badge(containerColor = Color(0xFF10B981), contentColor = Color.White) {
                                                        Text(activeDownloadCount.toString(), fontSize = 9.sp)
                                                    }
                                                }
                                            ) {
                                                Icon(icon, contentDescription = tab.label)
                                            }
                                        } else {
                                            Icon(icon, contentDescription = tab.label)
                                        }
                                    },
                                    label = {
                                        Text(
                                            tab.label,
                                            fontFamily = OrbitronFontFamily,
                                            fontSize = 9.sp,
                                            fontWeight = if (selected) FontWeight.Black else FontWeight.SemiBold,
                                            maxLines = 1
                                        )
                                    },
                                    colors = NavigationBarItemDefaults.colors(
                                        selectedIconColor = Color(0xFF05070D),
                                        selectedTextColor = palette.accent,
                                        unselectedIconColor = palette.muted,
                                        unselectedTextColor = palette.muted,
                                        indicatorColor = palette.accent
                                    )
                                )
                            }
                        }
                    }
                ) { innerPadding ->
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(innerPadding)
                    ) {
                        when (state.currentTab) {
                            MainTab.HOME -> HomeTabScreen(
                                state = state,
                                onToggleLightMode = vm::toggleLightMode,
                                onToggleSound = vm::toggleSound,
                                onOpenFeedback = vm::openFeedback,
                                onOpenLogin = vm::openSignInFromGuest,
                                onOpenAdmin = vm::openAdmin,
                                onSelectTheme = vm::setHeroTheme,
                                onSaveDisplayName = vm::saveDisplayName,
                                onOpenMovie = vm::openMovie,
                                onJumpToCatalog = { vm.setTab(MainTab.CATALOG) },
                                onRefresh = { vm.refreshCatalog(silent = false) }
                            )
                            MainTab.CATALOG -> SmoothCatalogScreen(
                                state = state,
                                filteredMovies = filteredMovies,
                                onSearch = vm::setSearch,
                                onFilter = vm::setFilter,
                                onCategoryFilter = vm::setCategoryFilter,
                                onSort = vm::setSort,
                                onRefresh = { vm.refreshCatalog(silent = false) },
                                onOpenMovie = vm::openMovie,
                                onToggleWatched = vm::toggleWatched,
                                onToggleFavorite = vm::toggleFavorite,
                                onToggleDropped = vm::toggleDropped
                            )
                            MainTab.DOWNLOADS -> DownloadsScreen(
                                onToast = vm::showToast,
                                onPlayVideo = { videoTarget = it }
                            )
                            MainTab.SETTINGS -> SettingsTabScreen(
                                state = state,
                                cacheSizeText = cacheSizeText,
                                onToggleNotifications = vm::toggleNotifications,
                                onRequestNotificationPermission = onRequestNotificationPermission,
                                onToggleSound = vm::toggleSound,
                                onToggleLightMode = vm::toggleLightMode,
                                onSelectTheme = vm::setHeroTheme,
                                onSyncNow = vm::pushTrackerNow,
                                onOpenFeedback = vm::openFeedback,
                                onResetTracker = { showResetConfirm = true },
                                onClearCache = {
                                    context.imageLoader.memoryCache?.clear()
                                    context.imageLoader.diskCache?.clear()
                                    runCatching { WebStorage.getInstance().deleteAllData() }
                                    cacheSizeText = formatCacheSize(context.cacheDir)
                                    vm.onCacheCleared()
                                },
                                onOpenAdmin = vm::openAdmin,
                                onOpenLogin = vm::openSignInFromGuest,
                                onLogout = vm::signOut,
                                checkingUpdate = checkingUpdate,
                                onCheckUpdates = triggerUpdateCheck
                            )
                        }
                    }
                }

                state.selectedMovie?.let { movie ->
                    MovieDetailDialog(
                        movie = movie,
                        watched = state.tracker.watched[movie.id] == true,
                        favorite = state.tracker.favorites[movie.id] == true,
                        dropped = state.tracker.dropped[movie.id] == true,
                        onToggleWatched = { vm.toggleWatched(movie.id) },
                        onToggleFavorite = { vm.toggleFavorite(movie.id) },
                        onToggleDropped = { vm.toggleDropped(movie.id) },
                        onOpenUrl = vm::openBrowser,
                        onDismiss = vm::closeMovie
                    )
                }

                if (state.showFeedback) {
                    FeedbackModal(
                        onSubmit = vm::submitFeedback,
                        onDismiss = vm::closeFeedback
                    )
                }

                if (showResetConfirm) {
                    ResetTrackerDialog(
                        isSignedIn = state.session != null,
                        onConfirm = {
                            vm.resetTracker()
                            showResetConfirm = false
                        },
                        onDismiss = { showResetConfirm = false }
                    )
                }

                availableUpdate?.let { info ->
                    UpdateAvailableDialog(
                        update = info,
                        onToast = vm::showToast,
                        onDismiss = { availableUpdate = null }
                    )
                }
            }
        }
    }
}

private fun formatCacheSize(dir: File?): String {
    if (dir == null || !dir.exists()) return "0 MB"
    val bytes = dir.walkTopDown().filter { it.isFile }.sumOf { it.length() }
    val mb = bytes / (1024.0 * 1024.0)
    return if (mb < 0.1) "0.0 MB" else String.format("%.1f MB", mb)
}
