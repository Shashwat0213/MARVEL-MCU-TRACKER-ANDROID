package com.shashwat.mcutracker.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.grid.rememberLazyGridState
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Clear
import androidx.compose.material.icons.outlined.Refresh
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CheckboxDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.pulltorefresh.PullToRefreshBox
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.AsyncImage
import coil.request.ImageRequest
import com.shashwat.mcutracker.data.AppConfig
import com.shashwat.mcutracker.data.HeroThemeKey
import com.shashwat.mcutracker.data.Movie
import com.shashwat.mcutracker.data.MovieFilter
import com.shashwat.mcutracker.data.MovieSort
import com.shashwat.mcutracker.ui.components.AnimatedGridBackground
import com.shashwat.mcutracker.ui.components.CountdownBanner
import com.shashwat.mcutracker.ui.components.InitialAvatar
import com.shashwat.mcutracker.ui.state.MainUiState
import com.shashwat.mcutracker.ui.theme.LocalHeroPalette
import com.shashwat.mcutracker.ui.theme.OrbitronFontFamily
import com.shashwat.mcutracker.ui.theme.heroPalette
import kotlinx.coroutines.launch

/**
 * Single-page scrollable layout matching the website (MARVEL-MCU-TRACKER/index.html) verbatim:
 * Header -> Hero -> Doomsday Countdown -> Theme Switcher -> Poster Strip -> V3 Dashboard ->
 * Catalog Panel (Search, 4 Stats, Progress, Filters+Sort, 2-col Movie Cards) -> Footer.
 *
 * Uses a single LazyVerticalGrid with GridItemSpan(2) headers for true virtualized 90/120fps scrolling.
 */
@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun WebsiteHomeScreen(
    state: MainUiState,
    filteredMovies: List<Movie>,
    onToggleLightMode: () -> Unit,
    onToggleSound: () -> Unit,
    onResetTracker: () -> Unit,
    onOpenSettings: () -> Unit,
    onOpenFeedback: () -> Unit,
    onOpenLogin: () -> Unit,
    onLogout: () -> Unit,
    onOpenAdmin: () -> Unit,
    onSelectTheme: (HeroThemeKey) -> Unit,
    onSaveDisplayName: (String) -> Unit,
    onSearch: (String) -> Unit,
    onFilter: (MovieFilter) -> Unit,
    onSort: (MovieSort) -> Unit,
    onRefresh: () -> Unit,
    onOpenMovie: (Movie) -> Unit,
    onToggleWatched: (String) -> Unit,
    onToggleFavorite: (String) -> Unit,
    onToggleDropped: (String) -> Unit
) {
    val palette = LocalHeroPalette.current
    val gridState = rememberLazyGridState()
    val scope = rememberCoroutineScope()
    var nameInput by remember { mutableStateOf("") }
    var sortMenuOpen by remember { mutableStateOf(false) }

    Box(modifier = Modifier.fillMaxSize()) {
        AnimatedGridBackground()

        PullToRefreshBox(
            isRefreshing = state.isLoadingMovies,
            onRefresh = onRefresh,
            modifier = Modifier.fillMaxSize()
        ) {
            LazyVerticalGrid(
                state = gridState,
                columns = GridCells.Fixed(2),
                contentPadding = PaddingValues(horizontal = 12.dp, vertical = 14.dp),
                horizontalArrangement = Arrangement.spacedBy(12.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp),
                modifier = Modifier.fillMaxSize()
            ) {
                // 0. Offline status banner
                if (state.isOffline) {
                    item(span = { GridItemSpan(2) }, key = "offline_banner", contentType = "banner") {
                        Surface(
                            shape = RoundedCornerShape(12.dp),
                            color = Color(0xCC7F1D1D),
                            border = BorderStroke(1.dp, Color(0xFFEF4444))
                        ) {
                            Text(
                                text = "📡 Offline mode — showing cached catalog. Changes will sync when back online.",
                                color = Color(0xFFFECACA),
                                fontSize = 11.sp,
                                fontWeight = FontWeight.Bold,
                                textAlign = TextAlign.Center,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 12.dp, vertical = 8.dp)
                            )
                        }
                    }
                }

                // 1. Header (Logo + Buttons Box + Auth Bar)
                item(span = { GridItemSpan(2) }, key = "header", contentType = "header") {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(top = 6.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Column(horizontalAlignment = Alignment.CenterHorizontally) {
                            Text(
                                text = "⚡ MARVEL MCU TRACKER",
                                color = if (palette.isLight) Color(0xFF0F172A) else palette.text,
                                fontFamily = OrbitronFontFamily,
                                fontSize = 20.sp,
                                fontWeight = FontWeight.Black,
                                letterSpacing = 1.sp,
                                textAlign = TextAlign.Center
                            )
                            Spacer(Modifier.height(4.dp))
                            Text(
                                text = "POWERED BY SHASHWAT",
                                color = palette.accent,
                                fontFamily = OrbitronFontFamily,
                                fontSize = 9.sp,
                                fontWeight = FontWeight.Bold,
                                letterSpacing = 4.sp,
                                textAlign = TextAlign.Center
                            )
                        }

                        // Header toolbar box matching .header-buttons-box
                        Surface(
                            shape = RoundedCornerShape(16.dp),
                            color = if (palette.isLight) Color(0xE6FFFFFF) else Color(0xB80D1422),
                            border = BorderStroke(1.dp, palette.border)
                        ) {
                            FlowRow(
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp),
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                verticalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                WebsiteTopButton(
                                    label = if (state.lightMode) "☀️ Light" else "🌙 Dark",
                                    onClick = onToggleLightMode
                                )
                                WebsiteTopButton(
                                    label = if (state.soundEnabled) "🔊 Sound" else "🔇 Muted",
                                    onClick = onToggleSound
                                )
                                WebsiteTopButton(
                                    label = "🔄 Reset",
                                    isDanger = true,
                                    onClick = onResetTracker
                                )
                                WebsiteTopButton(
                                    label = "⚙️ Settings",
                                    onClick = onOpenSettings
                                )
                            }
                        }

                        // Auth bar matching #authBar
                        Surface(
                            shape = RoundedCornerShape(16.dp),
                            color = if (palette.isLight) Color(0xE6FFFFFF) else Color(0xB80D1422),
                            border = BorderStroke(1.dp, palette.border)
                        ) {
                            FlowRow(
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp),
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                verticalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                if (state.session != null || state.isGuest) {
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                                        modifier = Modifier
                                            .clip(RoundedCornerShape(999.dp))
                                            .background(if (palette.isLight) Color(0xFFF1F5F9) else palette.card)
                                            .border(1.dp, palette.border, RoundedCornerShape(999.dp))
                                            .padding(start = 6.dp, end = 6.dp, top = 4.dp, bottom = 4.dp)
                                    ) {
                                        InitialAvatar(
                                            name = state.shownName,
                                            photoUrl = state.session?.photoUrl.orEmpty(),
                                            size = 26
                                        )
                                        Text(
                                            text = state.shownName,
                                            color = palette.text,
                                            fontSize = 11.sp,
                                            fontWeight = FontWeight.Bold,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                        WebsiteTopButton(
                                            label = if (state.session != null) "Logout" else "Login",
                                            onClick = if (state.session != null) onLogout else onOpenLogin
                                        )
                                    }
                                } else {
                                    Surface(
                                        onClick = onOpenLogin,
                                        shape = RoundedCornerShape(10.dp),
                                        color = palette.accent
                                    ) {
                                        Text(
                                            "👤 Login",
                                            color = Color(0xFF05070D),
                                            fontSize = 11.sp,
                                            fontWeight = FontWeight.ExtraBold,
                                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp)
                                        )
                                    }
                                }

                                if (state.isAdmin) {
                                    Surface(
                                        onClick = onOpenAdmin,
                                        shape = RoundedCornerShape(10.dp),
                                        color = Color(0x33F59E0B),
                                        border = BorderStroke(1.dp, Color(0xFFF59E0B))
                                    ) {
                                        Text(
                                            "🛡️ Admin",
                                            color = Color(0xFFFBBF24),
                                            fontSize = 11.sp,
                                            fontWeight = FontWeight.ExtraBold,
                                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp)
                                        )
                                    }
                                }

                                WebsiteTopButton(label = "💬 Feedback", onClick = onOpenFeedback)
                            }
                        }
                    }
                }

                // 2. Premium Hero Section
                item(span = { GridItemSpan(2) }, key = "hero", contentType = "hero") {
                    Surface(
                        shape = RoundedCornerShape(22.dp),
                        color = Color.Transparent,
                        border = BorderStroke(1.dp, palette.border)
                    ) {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .background(
                                    if (palette.isLight) {
                                        Brush.linearGradient(listOf(Color.White, Color(0xFFE0F2FE)))
                                    } else {
                                        Brush.linearGradient(listOf(palette.card, palette.bg2))
                                    }
                                )
                                .padding(18.dp)
                        ) {
                            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                Text(
                                    "MARVEL INSPIRED • PERSONAL WATCH TRACKER",
                                    color = palette.accent2,
                                    fontFamily = OrbitronFontFamily,
                                    fontSize = 9.sp,
                                    fontWeight = FontWeight.ExtraBold,
                                    letterSpacing = 1.6.sp
                                )
                                Text(
                                    "Your MCU. Your Timeline.",
                                    color = palette.text,
                                    fontFamily = OrbitronFontFamily,
                                    fontSize = 24.sp,
                                    fontWeight = FontWeight.Black,
                                    lineHeight = 28.sp
                                )
                                Text(
                                    "Track every movie, discover what to watch next, manage favorites, and keep your progress in one cinematic dashboard.",
                                    color = palette.muted,
                                    fontSize = 12.sp,
                                    lineHeight = 17.sp
                                )
                                Spacer(Modifier.height(4.dp))
                                Button(
                                    onClick = {
                                        scope.launch {
                                            // Catalog header index is ~6 (or 7 when offline banner shown)
                                            val target = if (state.isOffline) 7 else 6
                                            gridState.animateScrollToItem(target.coerceAtMost(gridState.layoutInfo.totalItemsCount - 1).coerceAtLeast(0))
                                        }
                                    },
                                    shape = RoundedCornerShape(999.dp),
                                    colors = ButtonDefaults.buttonColors(
                                        containerColor = palette.accent,
                                        contentColor = Color(0xFF05070D)
                                    )
                                ) {
                                    Text("🎬 Explore Movies", fontFamily = OrbitronFontFamily, fontWeight = FontWeight.ExtraBold, fontSize = 12.sp)
                                }
                            }
                        }
                    }
                }

                // 3. Doomsday / Custom Timer Countdown
                item(span = { GridItemSpan(2) }, key = "countdown", contentType = "countdown") {
                    CountdownBanner(
                        activeTimer = state.activeCountdownTimer,
                        hideDefault = state.hideDefaultTimer
                    )
                }

                // 4. Theme Switcher (7 exact pills)
                item(span = { GridItemSpan(2) }, key = "themes", contentType = "themes") {
                    Surface(
                        shape = RoundedCornerShape(16.dp),
                        color = if (palette.isLight) Color.White else Color(0x09FFFFFF),
                        border = BorderStroke(1.dp, if (palette.isLight) palette.border else Color(0x1AFFFFFF))
                    ) {
                        Column(
                            modifier = Modifier.padding(10.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Text(
                                "THEME:",
                                color = palette.muted,
                                fontFamily = OrbitronFontFamily,
                                fontSize = 10.sp,
                                fontWeight = FontWeight.ExtraBold,
                                letterSpacing = 1.2.sp
                            )
                            LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                items(HeroThemeKey.entries, key = { it.name }) { theme ->
                                    val selected = theme == state.heroTheme
                                    val p = heroPalette(theme, state.lightMode)
                                    Surface(
                                        onClick = { onSelectTheme(theme) },
                                        shape = RoundedCornerShape(999.dp),
                                        color = if (selected) p.glow else if (palette.isLight) Color(0xFFF8FAFC) else Color(0x0DFFFFFF),
                                        border = BorderStroke(
                                            if (selected) 1.5.dp else 1.dp,
                                            if (selected) p.accent else if (palette.isLight) palette.border else Color(0x1FFFFFFF)
                                        )
                                    ) {
                                        Text(
                                            text = "${theme.emoji} ${theme.displayName}",
                                            color = if (selected) p.accent2 else palette.text,
                                            fontSize = 11.sp,
                                            fontWeight = FontWeight.Bold,
                                            modifier = Modifier.padding(horizontal = 11.dp, vertical = 7.dp)
                                        )
                                    }
                                }
                            }
                        }
                    }
                }

                // 5. Theme Poster Strip
                item(span = { GridItemSpan(2) }, key = "theme_poster_strip", contentType = "strip") {
                    val active = state.heroTheme
                    val context = LocalContext.current
                    Surface(
                        shape = RoundedCornerShape(18.dp),
                        color = if (palette.isLight) Color.White else Color(0x09FFFFFF),
                        border = BorderStroke(1.dp, if (palette.isLight) palette.border else Color(0x1AFFFFFF))
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(10.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            AsyncImage(
                                model = remember(active.posterUrl) {
                                    ImageRequest.Builder(context)
                                        .data(active.posterUrl)
                                        .size(160, 230)
                                        .build()
                                },
                                contentDescription = active.posterTitle,
                                contentScale = ContentScale.Crop,
                                modifier = Modifier
                                    .size(width = 56.dp, height = 80.dp)
                                    .clip(RoundedCornerShape(10.dp))
                                    .border(1.dp, Color(0x26FFFFFF), RoundedCornerShape(10.dp))
                            )
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    active.displayName,
                                    color = palette.text,
                                    fontFamily = OrbitronFontFamily,
                                    fontSize = 13.sp,
                                    fontWeight = FontWeight.ExtraBold
                                )
                                Text(
                                    active.posterSubtitle,
                                    color = palette.muted,
                                    fontSize = 10.sp
                                )
                            }
                            Surface(
                                shape = RoundedCornerShape(999.dp),
                                color = Color.Transparent,
                                border = BorderStroke(1.dp, palette.accent)
                            ) {
                                Text(
                                    "CINEMATIC THEME",
                                    color = palette.accent2,
                                    fontFamily = OrbitronFontFamily,
                                    fontSize = 8.sp,
                                    fontWeight = FontWeight.ExtraBold,
                                    modifier = Modifier.padding(horizontal = 9.dp, vertical = 6.dp)
                                )
                            }
                        }
                    }
                }

                // 6. V3 Dashboard (Profile card + Recommended Next card)
                item(span = { GridItemSpan(2) }, key = "v3_dashboard", contentType = "dashboard") {
                    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                        // Profile Card
                        Surface(
                            shape = RoundedCornerShape(20.dp),
                            color = if (palette.isLight) Color.White else palette.card,
                            border = BorderStroke(1.dp, if (palette.isLight) palette.border else Color(0x1AFFFFFF))
                        ) {
                            Column(modifier = Modifier.padding(16.dp)) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.SpaceBetween
                                ) {
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(
                                            "PERSONAL MCU COMMAND CENTER",
                                            color = palette.muted,
                                            fontFamily = OrbitronFontFamily,
                                            fontSize = 8.sp,
                                            letterSpacing = 1.3.sp
                                        )
                                        Spacer(Modifier.height(4.dp))
                                        Text(
                                            "Welcome back, ${state.shownName} ⚡",
                                            color = palette.text,
                                            fontFamily = OrbitronFontFamily,
                                            fontSize = 16.sp,
                                            fontWeight = FontWeight.Black,
                                            maxLines = 2,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                        Text(
                                            "Your cinematic journey and progress. • ${state.syncStatus}",
                                            color = palette.muted,
                                            fontSize = 11.sp
                                        )
                                    }
                                    Spacer(Modifier.width(10.dp))
                                    InitialAvatar(
                                        name = state.shownName,
                                        photoUrl = state.session?.photoUrl.orEmpty(),
                                        size = 54,
                                        isCircle = false
                                    )
                                }

                                Spacer(Modifier.height(14.dp))
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    MiniStatBox(state.watchedCount.toString(), "WATCHED", Modifier.weight(1f))
                                    MiniStatBox(state.favoriteCount.toString(), "FAVORITES", Modifier.weight(1f))
                                    MiniStatBox(state.remainingCount.toString(), "REMAINING", Modifier.weight(1f))
                                }

                                Spacer(Modifier.height(12.dp))
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween
                                ) {
                                    Text("MCU Journey", color = palette.muted, fontSize = 10.sp, fontWeight = FontWeight.Bold)
                                    Text("${state.progressPercent}%", color = palette.accent2, fontFamily = OrbitronFontFamily, fontSize = 10.sp, fontWeight = FontWeight.Bold)
                                }
                                Spacer(Modifier.height(5.dp))
                                LinearProgressIndicator(
                                    progress = { state.progressPercent / 100f },
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .height(9.dp)
                                        .clip(RoundedCornerShape(99.dp)),
                                    color = palette.accent,
                                    trackColor = if (palette.isLight) Color(0xFFE2E8F0) else Color(0x14FFFFFF)
                                )

                                Spacer(Modifier.height(12.dp))
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    OutlinedTextField(
                                        value = nameInput,
                                        onValueChange = { nameInput = it.take(24) },
                                        placeholder = { Text("Your display name", fontSize = 11.sp) },
                                        singleLine = true,
                                        shape = RoundedCornerShape(10.dp),
                                        colors = OutlinedTextFieldDefaults.colors(
                                            focusedBorderColor = palette.accent,
                                            unfocusedBorderColor = palette.border,
                                            focusedTextColor = palette.text,
                                            unfocusedTextColor = palette.text
                                        ),
                                        modifier = Modifier.weight(1f)
                                    )
                                    Button(
                                        onClick = {
                                            if (nameInput.isNotBlank()) {
                                                onSaveDisplayName(nameInput)
                                                nameInput = ""
                                            }
                                        },
                                        shape = RoundedCornerShape(10.dp),
                                        colors = ButtonDefaults.buttonColors(
                                            containerColor = palette.accent,
                                            contentColor = Color(0xFF05070D)
                                        )
                                    ) {
                                        Text("Save", fontWeight = FontWeight.ExtraBold, fontSize = 12.sp)
                                    }
                                }
                            }
                        }

                        // Recommended Next Card
                        Surface(
                            onClick = { state.recommendedNext?.let(onOpenMovie) },
                            shape = RoundedCornerShape(20.dp),
                            color = if (palette.isLight) Color.White else palette.card,
                            border = BorderStroke(1.dp, if (palette.isLight) palette.border else Color(0x1AFFFFFF))
                        ) {
                            Column(modifier = Modifier.padding(16.dp)) {
                                Text(
                                    "RECOMMENDED NEXT",
                                    color = palette.accent2,
                                    fontFamily = OrbitronFontFamily,
                                    fontSize = 9.sp,
                                    fontWeight = FontWeight.ExtraBold,
                                    letterSpacing = 1.4.sp
                                )
                                Spacer(Modifier.height(10.dp))
                                val next = state.recommendedNext
                                if (next == null) {
                                    Text(
                                        if (state.movies.isEmpty()) {
                                            if (state.moviesError != null) "Unavailable offline" else "No movies yet"
                                        } else {
                                            "All caught up 🎉"
                                        },
                                        color = palette.text,
                                        fontWeight = FontWeight.Bold,
                                        fontSize = 14.sp
                                    )
                                    Text(
                                        if (state.movies.isEmpty()) "Reconnect to load the catalog" else "You've finished everything on your list",
                                        color = palette.muted,
                                        fontSize = 11.sp
                                    )
                                } else {
                                    val context = LocalContext.current
                                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                                        val pUrl = AppConfig.safeUrl(next.poster)
                                        if (pUrl.isNotBlank()) {
                                            AsyncImage(
                                                model = remember(pUrl) {
                                                    ImageRequest.Builder(context)
                                                        .data(pUrl)
                                                        .size(190, 270)
                                                        .build()
                                                },
                                                contentDescription = next.title,
                                                contentScale = ContentScale.Crop,
                                                modifier = Modifier
                                                    .size(width = 64.dp, height = 92.dp)
                                                    .clip(RoundedCornerShape(10.dp))
                                                    .border(1.dp, Color(0x1FFFFFFF), RoundedCornerShape(10.dp))
                                            )
                                        }
                                        Column(modifier = Modifier.weight(1f)) {
                                            Text(next.title, color = palette.text, fontFamily = OrbitronFontFamily, fontSize = 14.sp, fontWeight = FontWeight.Bold, maxLines = 2)
                                            Spacer(Modifier.height(4.dp))
                                            Text(
                                                listOfNotNull(
                                                    next.phase.takeIf { it.isNotBlank() },
                                                    next.year?.toString()
                                                ).joinToString(" • ").ifBlank { "Your next unwatched movie" },
                                                color = palette.muted,
                                                fontSize = 11.sp
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }
                }

                // 7. Catalog Panel Header (Search + 4 Stats + Progress + Filter Bar + Sort)
                item(span = { GridItemSpan(2) }, key = "catalog_panel_header", contentType = "catalog_header") {
                    Surface(
                        shape = RoundedCornerShape(22.dp),
                        color = if (palette.isLight) Color.White else palette.card.copy(alpha = 0.94f),
                        border = BorderStroke(1.dp, palette.border)
                    ) {
                        Column(
                            modifier = Modifier.padding(14.dp),
                            verticalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            OutlinedTextField(
                                value = state.searchQuery,
                                onValueChange = onSearch,
                                placeholder = { Text("Search title, cast, genre, phase, year...", fontSize = 12.sp, maxLines = 1, overflow = TextOverflow.Ellipsis) },
                                leadingIcon = { Icon(Icons.Outlined.Search, null, tint = palette.accent) },
                                trailingIcon = {
                                    if (state.searchQuery.isNotEmpty()) {
                                        IconButton(onClick = { onSearch("") }) {
                                            Icon(Icons.Outlined.Clear, contentDescription = "Clear")
                                        }
                                    }
                                },
                                singleLine = true,
                                shape = RoundedCornerShape(14.dp),
                                colors = OutlinedTextFieldDefaults.colors(
                                    focusedBorderColor = palette.accent,
                                    unfocusedBorderColor = palette.border,
                                    focusedTextColor = palette.text,
                                    unfocusedTextColor = palette.text
                                ),
                                modifier = Modifier.fillMaxWidth()
                            )

                            // 4 Stat cards matching #movieCatalog .stats
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                CatalogStatBox("🎬", state.totalCount.toString(), "Total", Modifier.weight(1f))
                                CatalogStatBox("✅", state.watchedCount.toString(), "Watched", Modifier.weight(1f))
                                CatalogStatBox("⏳", state.remainingCount.toString(), "Remaining", Modifier.weight(1f))
                                CatalogStatBox("⭐", state.favoriteCount.toString(), "Favorites", Modifier.weight(1f))
                            }

                            // MCU Watch Progress
                            val progressLabel = if (state.droppedCount > 0) {
                                "${state.watchedCount}/${state.activeTotal} (${state.progressPercent}%) • ${state.droppedCount} dropped"
                            } else {
                                "${state.watchedCount}/${state.totalCount} (${state.progressPercent}%)"
                            }
                            Column {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween
                                ) {
                                    Text("MCU WATCH PROGRESS", color = palette.muted, fontFamily = OrbitronFontFamily, fontSize = 9.sp, fontWeight = FontWeight.Bold)
                                    Text(progressLabel, color = palette.accent, fontFamily = OrbitronFontFamily, fontSize = 9.sp, fontWeight = FontWeight.Bold)
                                }
                                Spacer(Modifier.height(6.dp))
                                LinearProgressIndicator(
                                    progress = { state.progressPercent / 100f },
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .height(13.dp)
                                        .clip(RoundedCornerShape(20.dp))
                                        .border(1.dp, palette.border, RoundedCornerShape(20.dp)),
                                    color = palette.accent,
                                    trackColor = if (palette.isLight) Color(0xFFE2E8F0) else Color(0xFF17263E)
                                )
                            }

                            // Filter bar + Sort dropdown
                            LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                items(MovieFilter.entries, key = { it.name }) { filter ->
                                    val selected = filter == state.filter
                                    Surface(
                                        onClick = { onFilter(filter) },
                                        shape = RoundedCornerShape(12.dp),
                                        color = if (selected) palette.accent else if (palette.isLight) Color(0xFFF1F5F9) else palette.card2,
                                        border = BorderStroke(1.dp, if (selected) Color.Transparent else palette.border)
                                    ) {
                                        Text(
                                            text = filterEmojiLabel(filter),
                                            color = if (selected) Color(0xFF05070D) else palette.muted,
                                            fontSize = 11.sp,
                                            fontWeight = FontWeight.Bold,
                                            modifier = Modifier.padding(horizontal = 11.dp, vertical = 8.dp)
                                        )
                                    }
                                }
                            }

                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    "${filteredMovies.size} titles",
                                    color = palette.muted,
                                    fontSize = 11.sp,
                                    fontWeight = FontWeight.Bold
                                )
                                Box {
                                    Surface(
                                        onClick = { sortMenuOpen = true },
                                        shape = RoundedCornerShape(10.dp),
                                        color = if (palette.isLight) Color(0xFFF1F5F9) else palette.card2,
                                        border = BorderStroke(1.dp, palette.border)
                                    ) {
                                        Text(
                                            text = "Sort: ${state.sort.label} ▾",
                                            color = palette.text,
                                            fontSize = 11.sp,
                                            fontWeight = FontWeight.Bold,
                                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp)
                                        )
                                    }
                                    DropdownMenu(
                                        expanded = sortMenuOpen,
                                        onDismissRequest = { sortMenuOpen = false }
                                    ) {
                                        MovieSort.entries.forEach { sort ->
                                            DropdownMenuItem(
                                                text = {
                                                    Text(
                                                        if (sort == state.sort) "✓ ${sort.label}" else sort.label,
                                                        fontWeight = if (sort == state.sort) FontWeight.Bold else FontWeight.Normal
                                                    )
                                                },
                                                onClick = {
                                                    onSort(sort)
                                                    sortMenuOpen = false
                                                }
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }
                }

                // 8. Movie Grid or Empty / Loading / Error states
                when {
                    state.moviesError != null && state.movies.isEmpty() -> {
                        item(span = { GridItemSpan(2) }, key = "error_state", contentType = "state") {
                            Surface(
                                shape = RoundedCornerShape(16.dp),
                                color = palette.card.copy(alpha = 0.85f),
                                border = BorderStroke(1.dp, palette.border)
                            ) {
                                Column(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(32.dp),
                                    horizontalAlignment = Alignment.CenterHorizontally
                                ) {
                                    Text("⚠️", fontSize = 36.sp)
                                    Spacer(Modifier.height(8.dp))
                                    Text(
                                        state.moviesError?.takeIf { it.isNotBlank() }
                                            ?: "Could not load movies. Please check your connection and try again.",
                                        color = palette.muted,
                                        fontSize = 12.sp,
                                        textAlign = TextAlign.Center
                                    )
                                    Spacer(Modifier.height(14.dp))
                                    Button(onClick = onRefresh) {
                                        Icon(Icons.Outlined.Refresh, null)
                                        Spacer(Modifier.width(6.dp))
                                        Text("Retry")
                                    }
                                }
                            }
                        }
                    }
                    state.isLoadingMovies && state.movies.isEmpty() -> {
                        item(span = { GridItemSpan(2) }, key = "loading_state", contentType = "state") {
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(vertical = 48.dp),
                                contentAlignment = Alignment.Center
                            ) {
                                CircularProgressIndicator(color = palette.accent)
                            }
                        }
                    }
                    filteredMovies.isEmpty() -> {
                        item(span = { GridItemSpan(2) }, key = "empty_state", contentType = "state") {
                            Surface(
                                shape = RoundedCornerShape(16.dp),
                                color = palette.card.copy(alpha = 0.7f),
                                border = BorderStroke(1.dp, palette.border)
                            ) {
                                Column(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(36.dp),
                                    horizontalAlignment = Alignment.CenterHorizontally
                                ) {
                                    Text("🎬", fontSize = 36.sp)
                                    Spacer(Modifier.height(8.dp))
                                    Text(
                                        if (state.movies.isEmpty()) "No movies yet. Admin can add from the admin panel."
                                        else "No movies match your filter.",
                                        color = palette.muted,
                                        fontSize = 13.sp,
                                        textAlign = TextAlign.Center
                                    )
                                }
                            }
                        }
                    }
                    else -> {
                        items(
                            items = filteredMovies,
                            key = { it.id },
                            contentType = { "movie_card" }
                        ) { movie ->
                            WebsiteMovieCard(
                                movie = movie,
                                watched = state.tracker.watched[movie.id] == true,
                                favorite = state.tracker.favorites[movie.id] == true,
                                dropped = state.tracker.dropped[movie.id] == true,
                                onClick = { onOpenMovie(movie) },
                                onToggleWatched = { onToggleWatched(movie.id) },
                                onToggleFavorite = { onToggleFavorite(movie.id) },
                                onToggleDropped = { onToggleDropped(movie.id) }
                            )
                        }
                    }
                }

                // 9. Footer matching website index.html
                item(span = { GridItemSpan(2) }, key = "footer", contentType = "footer") {
                    Text(
                        text = "© 2026 Marvel Inspired MCU Tracker — Powered by Shashwat",
                        color = palette.muted,
                        fontFamily = OrbitronFontFamily,
                        fontSize = 10.sp,
                        textAlign = TextAlign.Center,
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(top = 18.dp, bottom = 26.dp)
                    )
                }
            }
        }
    }
}

@Composable
private fun WebsiteTopButton(
    label: String,
    isDanger: Boolean = false,
    onClick: () -> Unit
) {
    val palette = LocalHeroPalette.current
    Surface(
        onClick = onClick,
        shape = RoundedCornerShape(10.dp),
        color = when {
            isDanger -> Color(0x26FF3D00)
            palette.isLight -> Color(0x0A0F172A)
            else -> Color(0x0DFFFFFF)
        },
        border = BorderStroke(1.dp, if (isDanger) Color(0xFFFF3D00) else palette.border)
    ) {
        Text(
            text = label,
            color = if (isDanger) Color(0xFFFF3D00) else palette.text,
            fontSize = 10.sp,
            fontWeight = FontWeight.Bold,
            modifier = Modifier.padding(horizontal = 11.dp, vertical = 8.dp)
        )
    }
}

@Composable
private fun MiniStatBox(value: String, label: String, modifier: Modifier = Modifier) {
    val palette = LocalHeroPalette.current
    Column(
        modifier = modifier
            .clip(RoundedCornerShape(12.dp))
            .background(if (palette.isLight) Color(0xFFF1F5F9) else Color(0x0BFFFFFF))
            .border(1.dp, if (palette.isLight) Color(0xFFE2E8F0) else Color(0x12FFFFFF), RoundedCornerShape(12.dp))
            .padding(10.dp)
    ) {
        Text(value, color = palette.accent2, fontFamily = OrbitronFontFamily, fontSize = 16.sp, fontWeight = FontWeight.Black)
        Text(label, color = palette.muted, fontSize = 8.sp, fontWeight = FontWeight.Bold, letterSpacing = 0.8.sp)
    }
}

@Composable
private fun CatalogStatBox(emoji: String, value: String, label: String, modifier: Modifier = Modifier) {
    val palette = LocalHeroPalette.current
    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        modifier = modifier
            .clip(RoundedCornerShape(12.dp))
            .background(if (palette.isLight) Color(0xFFF8FAFC) else palette.card2)
            .border(1.dp, palette.border.copy(alpha = 0.6f), RoundedCornerShape(12.dp))
            .padding(vertical = 8.dp, horizontal = 4.dp)
    ) {
        Text(emoji, fontSize = 13.sp)
        Text(value, color = palette.accent, fontFamily = OrbitronFontFamily, fontSize = 15.sp, fontWeight = FontWeight.Black)
        Text(label.uppercase(), color = palette.muted, fontSize = 7.sp, fontWeight = FontWeight.Bold, maxLines = 1)
    }
}

private fun filterEmojiLabel(filter: MovieFilter): String = when (filter) {
    MovieFilter.ALL -> "🎬 All"
    MovieFilter.UNWATCHED -> "⏳ Unwatched"
    MovieFilter.WATCHED -> "✅ Watched"
    MovieFilter.FAVORITES -> "❤️ Favorites"
    MovieFilter.MOVIE -> "🎬 Movies"
    MovieFilter.SERIES -> "📺 Series"
    MovieFilter.SPECIAL -> "⭐ Specials"
    MovieFilter.PRE_MCU -> "🛡️ PRE-MCU"
    MovieFilter.DROPPED -> "🗑️ Dropped"
}

/**
 * Movie card matching website movies.js + css/style.css verbatim:
 * Poster + phase badge top-left + favorite top-right + drop button below favorite +
 * title (strikethrough when watched) + type/importance badge + meta chips + Mark as watched checkbox row.
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun WebsiteMovieCard(
    movie: Movie,
    watched: Boolean,
    favorite: Boolean,
    dropped: Boolean,
    onClick: () -> Unit,
    onToggleWatched: () -> Unit,
    onToggleFavorite: () -> Unit,
    onToggleDropped: () -> Unit
) {
    val palette = LocalHeroPalette.current
    val context = LocalContext.current
    val posterUrl = AppConfig.safeUrl(movie.poster)

    val imageRequest = remember(posterUrl) {
        ImageRequest.Builder(context)
            .data(posterUrl)
            .size(380, 560)
            .memoryCacheKey("poster_${movie.id}")
            .build()
    }

    Surface(
        onClick = onClick,
        shape = RoundedCornerShape(17.dp),
        color = palette.card,
        border = BorderStroke(
            width = if (watched || dropped) 1.4.dp else 1.dp,
            color = when {
                dropped -> Color(0xFFFF3D00)
                watched -> palette.success
                else -> palette.border
            }
        ),
        modifier = Modifier
            .fillMaxWidth()
            .alpha(if (dropped) 0.72f else 1f)
    ) {
        Column {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .aspectRatio(0.70f)
                    .background(palette.card2)
            ) {
                AsyncImage(
                    model = imageRequest,
                    contentDescription = movie.title,
                    contentScale = ContentScale.Crop,
                    modifier = Modifier.fillMaxSize()
                )
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(
                            Brush.verticalGradient(
                                listOf(Color.Transparent, Color.Transparent, Color(0xEC05070D))
                            )
                        )
                )

                // Phase badge (top-left)
                Box(
                    modifier = Modifier
                        .align(Alignment.TopStart)
                        .padding(8.dp)
                        .clip(RoundedCornerShape(8.dp))
                        .background(Color(0xB8000000))
                        .border(1.dp, palette.accent.copy(alpha = 0.45f), RoundedCornerShape(8.dp))
                        .padding(horizontal = 7.dp, vertical = 4.dp)
                ) {
                    Text(
                        text = movie.phase.ifBlank { "MCU" },
                        color = palette.accent,
                        fontFamily = OrbitronFontFamily,
                        fontSize = 8.sp,
                        fontWeight = FontWeight.Bold,
                        maxLines = 1
                    )
                }

                // Favorite button (top-right)
                Box(
                    contentAlignment = Alignment.Center,
                    modifier = Modifier
                        .align(Alignment.TopEnd)
                        .padding(top = 8.dp, end = 8.dp)
                        .size(34.dp)
                        .clip(CircleShape)
                        .background(if (favorite) Color(0xCCFF3D00) else Color(0xB3000000))
                        .border(1.dp, Color(0x28FFFFFF), CircleShape)
                        .clickable(onClick = onToggleFavorite)
                ) {
                    Text(if (favorite) "❤️" else "♡", fontSize = 14.sp, color = Color.White)
                }

                // Drop button (below favorite, matching website .drop-btn top:55px right:10px)
                Box(
                    contentAlignment = Alignment.Center,
                    modifier = Modifier
                        .align(Alignment.TopEnd)
                        .padding(top = 48.dp, end = 8.dp)
                        .size(34.dp)
                        .clip(CircleShape)
                        .background(if (dropped) Color(0xCCFF3D00) else Color(0xB3000000))
                        .border(1.dp, if (dropped) Color(0xFFFF3D00) else Color(0x28FFFFFF), CircleShape)
                        .clickable(onClick = onToggleDropped)
                ) {
                    Text("🗑️", fontSize = 13.sp)
                }
            }

            Column(
                modifier = Modifier.padding(10.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Text(
                    text = movie.title.ifBlank { movie.id },
                    color = palette.text,
                    fontFamily = OrbitronFontFamily,
                    fontSize = 11.sp,
                    fontWeight = FontWeight.Bold,
                    lineHeight = 14.sp,
                    maxLines = 2,
                    minLines = 2,
                    overflow = TextOverflow.Ellipsis,
                    textDecoration = if (watched) TextDecoration.LineThrough else TextDecoration.None,
                    modifier = Modifier.alpha(if (watched) 0.6f else 1f)
                )

                // Type + Importance pill
                val typeText = buildString {
                    append(movie.typeBadge)
                    if (movie.importance.isNotBlank()) {
                        append(" • ")
                        append(movie.importance.uppercase())
                    }
                }
                Box(
                    modifier = Modifier
                        .clip(RoundedCornerShape(999.dp))
                        .border(1.dp, palette.border, RoundedCornerShape(999.dp))
                        .padding(horizontal = 6.dp, vertical = 3.dp)
                ) {
                    Text(
                        text = typeText,
                        color = palette.muted,
                        fontSize = 7.sp,
                        fontWeight = FontWeight.ExtraBold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }

                // Meta tags matching website .movie-meta
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(4.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    CardMetaPill("📅 ${movie.releaseDate.ifBlank { movie.year?.toString() ?: "TBA" }}", palette.muted)
                    CardMetaPill(
                        if (movie.rating > 0) "⭐ ${"%.1f".format(movie.rating)}" else "⭐ TBA",
                        palette.gold
                    )
                    if (movie.hasAssignedSlot) {
                        CardMetaPill("🎬 Slot ${movie.timelineSlot}", palette.muted)
                    }
                }

                HorizontalDivider(color = palette.border.copy(alpha = 0.4f))

                // Bottom Mark as watched checkbox row matching website .watch-row
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable(onClick = onToggleWatched),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier.weight(1f)
                    ) {
                        Checkbox(
                            checked = watched,
                            onCheckedChange = { onToggleWatched() },
                            colors = CheckboxDefaults.colors(
                                checkedColor = palette.accent,
                                checkmarkColor = Color(0xFF05070D),
                                uncheckedColor = palette.muted
                            ),
                            modifier = Modifier.size(20.dp)
                        )
                        Spacer(Modifier.width(6.dp))
                        Text(
                            text = if (watched) "Watched" else "Mark as watched",
                            color = if (watched) palette.success else palette.muted,
                            fontSize = 9.sp,
                            fontWeight = if (watched) FontWeight.Bold else FontWeight.Normal,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                    Text(if (favorite) "❤️" else "♡", fontSize = 11.sp)
                }
            }
        }
    }
}

@Composable
private fun CardMetaPill(text: String, textColor: Color) {
    val palette = LocalHeroPalette.current
    Box(
        modifier = Modifier
            .clip(RoundedCornerShape(6.dp))
            .background(if (palette.isLight) Color(0xFFF1F5F9) else Color(0xFF101C30))
            .border(1.dp, if (palette.isLight) palette.border else Color(0xFF1C3557), RoundedCornerShape(6.dp))
            .padding(horizontal = 5.dp, vertical = 3.dp)
    ) {
        Text(text, color = textColor, fontSize = 7.sp, maxLines = 1)
    }
}
