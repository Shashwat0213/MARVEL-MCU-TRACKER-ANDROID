package com.shashwat.mcutracker.ui

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Home
import androidx.compose.material.icons.outlined.Movie
import androidx.compose.material.icons.outlined.Person
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationBarItemDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.shashwat.mcutracker.data.MainTab
import com.shashwat.mcutracker.ui.components.ArcSplashLoader
import com.shashwat.mcutracker.ui.screens.AdminScreen
import com.shashwat.mcutracker.ui.screens.AuthScreen
import com.shashwat.mcutracker.ui.screens.CatalogScreen
import com.shashwat.mcutracker.ui.screens.HomeScreen
import com.shashwat.mcutracker.ui.screens.MovieDetailDialog
import com.shashwat.mcutracker.ui.screens.ProfileScreen
import com.shashwat.mcutracker.ui.state.MainViewModel
import com.shashwat.mcutracker.ui.theme.McuTrackerTheme

@Composable
fun McuRootApp(vm: MainViewModel) {
    val state by vm.state.collectAsStateWithLifecycle()
    val snackbarHostState = remember { SnackbarHostState() }

    LaunchedEffect(Unit) {
        vm.toasts.collect { msg ->
            snackbarHostState.showSnackbar(msg)
        }
    }

    McuTrackerTheme(heroTheme = state.heroTheme, lightMode = state.lightMode) {
        Box(modifier = Modifier.fillMaxSize()) {
            when {
                state.isBooting -> {
                    ArcSplashLoader()
                }
                state.showAuthScreen -> {
                    AuthScreen(
                        state = state,
                        onSignIn = vm::signIn,
                        onSignUp = vm::signUp,
                        onForgotPassword = vm::sendPasswordReset,
                        onGuest = vm::continueAsGuest,
                        onClearError = vm::clearAuthError
                    )
                    SnackbarHost(
                        hostState = snackbarHostState,
                        modifier = Modifier.align(androidx.compose.ui.Alignment.BottomCenter)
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
                    Scaffold(
                        snackbarHost = { SnackbarHost(snackbarHostState) },
                        bottomBar = {
                            NavigationBar(
                                containerColor = MaterialTheme.colorScheme.surface
                            ) {
                                MainTab.entries.forEach { tab ->
                                    val icon = when (tab) {
                                        MainTab.HOME -> Icons.Outlined.Home
                                        MainTab.CATALOG -> Icons.Outlined.Movie
                                        MainTab.PROFILE -> Icons.Outlined.Person
                                    }
                                    NavigationBarItem(
                                        selected = state.currentTab == tab,
                                        onClick = { vm.setTab(tab) },
                                        icon = { Icon(icon, contentDescription = tab.label) },
                                        label = { Text(tab.label, fontWeight = FontWeight.Bold) },
                                        colors = NavigationBarItemDefaults.colors(
                                            selectedIconColor = MaterialTheme.colorScheme.onPrimary,
                                            selectedTextColor = MaterialTheme.colorScheme.primary,
                                            indicatorColor = MaterialTheme.colorScheme.primary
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
                                MainTab.HOME -> HomeScreen(
                                    state = state,
                                    onSelectTheme = vm::setHeroTheme,
                                    onToggleLightMode = vm::toggleLightMode,
                                    onSaveDisplayName = vm::saveDisplayName,
                                    onOpenMovie = vm::openMovie,
                                    onJumpToCatalog = { vm.setTab(MainTab.CATALOG) }
                                )
                                MainTab.CATALOG -> CatalogScreen(
                                    state = state,
                                    onSearch = vm::setSearch,
                                    onFilter = vm::setFilter,
                                    onSort = vm::setSort,
                                    onRefresh = { vm.refreshCatalog(silent = false) },
                                    onOpenMovie = vm::openMovie,
                                    onToggleWatched = vm::toggleWatched,
                                    onToggleFavorite = vm::toggleFavorite,
                                    onToggleDropped = vm::toggleDropped
                                )
                                MainTab.PROFILE -> ProfileScreen(
                                    state = state,
                                    onSaveDisplayName = vm::saveDisplayName,
                                    onSelectTheme = vm::setHeroTheme,
                                    onToggleLightMode = vm::toggleLightMode,
                                    onSyncNow = vm::pushTrackerNow,
                                    onResetTracker = vm::resetTracker,
                                    onSubmitFeedback = vm::submitFeedback,
                                    onOpenAdmin = vm::openAdmin,
                                    onOpenSignIn = vm::openSignInFromGuest,
                                    onSignOut = vm::signOut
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
                            onDismiss = vm::closeMovie
                        )
                    }
                }
            }
        }
    }
}
