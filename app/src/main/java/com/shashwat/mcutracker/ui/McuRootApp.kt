package com.shashwat.mcutracker.ui

import android.webkit.WebStorage
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import coil.imageLoader
import com.shashwat.mcutracker.data.MainUiStateFilterHelper
import com.shashwat.mcutracker.ui.components.ArcSplashLoader
import com.shashwat.mcutracker.ui.screens.AdminScreen
import com.shashwat.mcutracker.ui.screens.AuthScreen
import com.shashwat.mcutracker.ui.screens.FeedbackModal
import com.shashwat.mcutracker.ui.screens.InAppBrowserScreen
import com.shashwat.mcutracker.ui.screens.MovieDetailDialog
import com.shashwat.mcutracker.ui.screens.ResetTrackerDialog
import com.shashwat.mcutracker.ui.screens.SettingsModal
import com.shashwat.mcutracker.ui.screens.WebsiteHomeScreen
import com.shashwat.mcutracker.ui.state.MainViewModel
import com.shashwat.mcutracker.ui.theme.McuTrackerTheme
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
    var showResetConfirm by remember { mutableStateOf(false) }

    val filteredMovies = remember(
        state.movies,
        state.searchQuery,
        state.filter,
        state.sort,
        state.tracker
    ) {
        MainUiStateFilterHelper.compute(state)
    }

    var cacheSizeText by remember(state.showSettings) {
        mutableStateOf(formatCacheSize(context.cacheDir))
    }

    LaunchedEffect(Unit) {
        vm.toasts.collect { msg ->
            snackbarHostState.showSnackbar(msg)
        }
    }

    McuTrackerTheme(heroTheme = state.heroTheme, lightMode = state.lightMode) {
        Box(modifier = Modifier.fillMaxSize()) {
            val browserTarget = state.browserTarget
            when {
                state.isBooting -> {
                    ArcSplashLoader()
                }
                browserTarget != null -> {
                    InAppBrowserScreen(
                        initialTitle = browserTarget.title,
                        initialUrl = browserTarget.url,
                        onToast = vm::showToast,
                        onClose = vm::closeBrowser
                    )
                }
                state.showAuthScreen -> {
                    AuthScreen(
                        state = state,
                        onSignIn = vm::signIn,
                        onSignUp = vm::signUp,
                        onGoogleSignIn = { vm.signInWithGoogle(context) },
                        onForgotPassword = vm::sendPasswordReset,
                        onGuest = vm::continueAsGuest,
                        onClearError = vm::clearAuthError
                    )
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
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .statusBarsPadding()
                            .navigationBarsPadding()
                    ) {
                        WebsiteHomeScreen(
                            state = state,
                            filteredMovies = filteredMovies,
                            onToggleLightMode = vm::toggleLightMode,
                            onToggleSound = vm::toggleSound,
                            onResetTracker = { showResetConfirm = true },
                            onOpenSettings = vm::openSettings,
                            onOpenFeedback = vm::openFeedback,
                            onOpenLogin = vm::openSignInFromGuest,
                            onLogout = vm::signOut,
                            onOpenAdmin = vm::openAdmin,
                            onSelectTheme = vm::setHeroTheme,
                            onSaveDisplayName = vm::saveDisplayName,
                            onSearch = vm::setSearch,
                            onFilter = vm::setFilter,
                            onSort = vm::setSort,
                            onRefresh = { vm.refreshCatalog(silent = false) },
                            onOpenMovie = vm::openMovie,
                            onToggleWatched = vm::toggleWatched,
                            onToggleFavorite = vm::toggleFavorite,
                            onToggleDropped = vm::toggleDropped
                        )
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

                    if (state.showSettings) {
                        SettingsModal(
                            state = state,
                            cacheSizeText = cacheSizeText,
                            onToggleNotifications = vm::toggleNotifications,
                            onToggleSound = vm::toggleSound,
                            onToggleLightMode = vm::toggleLightMode,
                            onClearCache = {
                                context.imageLoader.memoryCache?.clear()
                                context.imageLoader.diskCache?.clear()
                                runCatching { WebStorage.getInstance().deleteAllData() }
                                cacheSizeText = formatCacheSize(context.cacheDir)
                                vm.onCacheCleared()
                            },
                            onRequestNotificationPermission = onRequestNotificationPermission,
                            onOpenLogin = vm::openSignInFromGuest,
                            onLogout = vm::signOut,
                            onOpenAdmin = vm::openAdmin,
                            onDismiss = vm::closeSettings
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
                }
            }

            if (!(state.showAdmin && state.isAdmin)) {
                SnackbarHost(
                    hostState = snackbarHostState,
                    modifier = Modifier
                        .align(Alignment.BottomCenter)
                        .navigationBarsPadding()
                        .padding(bottom = 12.dp)
                )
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
