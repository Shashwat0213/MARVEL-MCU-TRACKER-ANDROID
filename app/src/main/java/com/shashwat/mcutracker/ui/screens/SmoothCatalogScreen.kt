package com.shashwat.mcutracker.ui.screens

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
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
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.grid.rememberLazyGridState
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Clear
import androidx.compose.material.icons.outlined.KeyboardArrowUp
import androidx.compose.material.icons.outlined.Refresh
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material3.Button
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CheckboxDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.pulltorefresh.PullToRefreshBox
import androidx.compose.runtime.Composable
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.AsyncImage
import coil.request.ImageRequest
import coil.size.Precision
import coil.size.Scale
import com.shashwat.mcutracker.data.AppConfig
import com.shashwat.mcutracker.data.Movie
import com.shashwat.mcutracker.data.MovieFilter
import com.shashwat.mcutracker.data.MovieSort
import com.shashwat.mcutracker.ui.state.MainUiState
import com.shashwat.mcutracker.ui.theme.LocalHeroPalette
import com.shashwat.mcutracker.ui.theme.OrbitronFontFamily
import kotlinx.coroutines.launch

/**
 * Ultra-smooth 90/120Hz Catalog screen:
 * - Zero FlowRow inside cards (single-pass Row layouts only!)
 * - Zero alpha() offscreen GPU layers (uses color dimming instead!)
 * - Downsampled Coil requests (Scale.FILL + Precision.INEXACT)
 * - Haptic feedback on toggles & Scroll-to-Top FAB
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SmoothCatalogScreen(
    state: MainUiState,
    filteredMovies: List<Movie>,
    onSearch: (String) -> Unit,
    onFilter: (MovieFilter) -> Unit,
    onCategoryFilter: (String?) -> Unit = {},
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
    var sortMenuOpen by remember { mutableStateOf(false) }

    val showScrollTop by remember {
        derivedStateOf { gridState.firstVisibleItemIndex >= 4 }
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(palette.bg)
    ) {
        Column(modifier = Modifier.fillMaxSize()) {
            // Compact sticky top controls
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(palette.bg)
                    .padding(horizontal = 12.dp, vertical = 10.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    OutlinedTextField(
                        value = state.searchQuery,
                        onValueChange = onSearch,
                        placeholder = { Text("Search title, cast, phase…", fontSize = 11.sp, maxLines = 1) },
                        leadingIcon = { Icon(Icons.Outlined.Search, null, tint = palette.accent) },
                        trailingIcon = {
                            if (state.searchQuery.isNotEmpty()) {
                                IconButton(onClick = { onSearch("") }) {
                                    Icon(Icons.Outlined.Clear, contentDescription = "Clear", tint = palette.muted)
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
                        modifier = Modifier.weight(1f)
                    )
                    Box {
                        Surface(
                            onClick = { sortMenuOpen = true },
                            shape = RoundedCornerShape(12.dp),
                            color = palette.card,
                            border = BorderStroke(1.dp, palette.border)
                        ) {
                            Text(
                                text = "Sort ▾",
                                color = palette.accent,
                                fontFamily = OrbitronFontFamily,
                                fontSize = 10.sp,
                                fontWeight = FontWeight.Bold,
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 14.dp)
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

                // Compact filter chips row (Unwatched surfaced right after All + PRE-MCU + dynamic custom categories)
                LazyRow(horizontalArrangement = Arrangement.spacedBy(7.dp)) {
                    items(MovieFilter.entries, key = { it.name }) { filter ->
                        val selected = state.activeCategoryFilter == null && filter == state.filter
                        Surface(
                            onClick = { onFilter(filter) },
                            shape = RoundedCornerShape(10.dp),
                            color = if (selected) palette.accent else palette.card,
                            border = BorderStroke(1.dp, if (selected) Color.Transparent else palette.border)
                        ) {
                            Text(
                                text = filterLabel(filter),
                                color = if (selected) Color(0xFF05070D) else palette.muted,
                                fontSize = 10.sp,
                                fontWeight = FontWeight.Bold,
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 7.dp)
                            )
                        }
                    }
                    val extraCats = state.customCategories.filterNot { it.equals("pre-mcu", ignoreCase = true) }
                    items(extraCats, key = { "cat_$it" }) { cat ->
                        val selected = state.activeCategoryFilter.equals(cat, ignoreCase = true)
                        Surface(
                            onClick = { onCategoryFilter(if (selected) null else cat) },
                            shape = RoundedCornerShape(10.dp),
                            color = if (selected) palette.accent else palette.card,
                            border = BorderStroke(1.dp, if (selected) Color.Transparent else palette.border)
                        ) {
                            Text(
                                text = "🏷️ $cat",
                                color = if (selected) Color(0xFF05070D) else palette.muted,
                                fontSize = 10.sp,
                                fontWeight = FontWeight.Bold,
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 7.dp)
                            )
                        }
                    }
                }

                // Slim progress strip
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        "${filteredMovies.size} titles • ${state.sort.label}",
                        color = palette.muted,
                        fontSize = 10.sp,
                        fontWeight = FontWeight.Bold
                    )
                    Text(
                        "${state.watchedCount}/${state.activeTotal} (${state.progressPercent}%)",
                        color = palette.accent,
                        fontFamily = OrbitronFontFamily,
                        fontSize = 10.sp,
                        fontWeight = FontWeight.Bold
                    )
                }
                LinearProgressIndicator(
                    progress = { state.progressPercent / 100f },
                    color = palette.accent,
                    trackColor = palette.card2,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(5.dp)
                        .clip(RoundedCornerShape(99.dp))
                )
            }

            PullToRefreshBox(
                isRefreshing = state.isLoadingMovies,
                onRefresh = onRefresh,
                modifier = Modifier.fillMaxSize()
            ) {
                when {
                    state.moviesError != null && state.movies.isEmpty() -> {
                        Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                            Column(
                                horizontalAlignment = Alignment.CenterHorizontally,
                                modifier = Modifier.padding(24.dp)
                            ) {
                                Text("⚠️", fontSize = 36.sp)
                                Spacer(Modifier.height(8.dp))
                                Text(
                                    state.moviesError,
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
                    state.isLoadingMovies && state.movies.isEmpty() -> {
                        Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                            CircularProgressIndicator(color = palette.accent)
                        }
                    }
                    filteredMovies.isEmpty() -> {
                        Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                            Text("No movies match your filter.", color = palette.muted, fontSize = 13.sp)
                        }
                    }
                    else -> {
                        LazyVerticalGrid(
                            state = gridState,
                            columns = GridCells.Fixed(2),
                            contentPadding = PaddingValues(start = 12.dp, end = 12.dp, top = 4.dp, bottom = 84.dp),
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                            verticalArrangement = Arrangement.spacedBy(10.dp),
                            modifier = Modifier.fillMaxSize()
                        ) {
                            items(
                                items = filteredMovies,
                                key = { it.id },
                                contentType = { "movie" }
                            ) { movie ->
                                FastMovieCard(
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
                }
            }
        }

        // Smooth Scroll-to-Top FAB
        AnimatedVisibility(
            visible = showScrollTop,
            enter = fadeIn(),
            exit = fadeOut(),
            modifier = Modifier
                .align(Alignment.BottomEnd)
                .padding(16.dp)
        ) {
            FloatingActionButton(
                onClick = { scope.launch { gridState.animateScrollToItem(0) } },
                containerColor = palette.accent,
                contentColor = Color(0xFF05070D),
                shape = CircleShape,
                modifier = Modifier.size(46.dp)
            ) {
                Icon(Icons.Outlined.KeyboardArrowUp, contentDescription = "Scroll to top")
            }
        }
    }
}

private fun filterLabel(filter: MovieFilter): String = when (filter) {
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

@Composable
private fun FastMovieCard(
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
    val haptics = LocalHapticFeedback.current
    val posterUrl = remember(movie.poster) { AppConfig.safeUrl(movie.poster) }

    val imageRequest = remember(posterUrl) {
        ImageRequest.Builder(context)
            .data(posterUrl)
            .size(320, 460)
            .scale(Scale.FILL)
            .precision(Precision.INEXACT)
            .memoryCacheKey("fast_${movie.id}")
            .build()
    }

    val borderColor = when {
        dropped -> Color(0xFFFF3D00)
        watched -> palette.success
        else -> palette.border
    }

    Surface(
        onClick = onClick,
        shape = RoundedCornerShape(16.dp),
        color = if (dropped) palette.card.copy(alpha = 0.72f) else palette.card,
        border = BorderStroke(if (watched || dropped) 1.3.dp else 1.dp, borderColor),
        modifier = Modifier.fillMaxWidth()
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
                if (dropped) {
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .background(Color(0x55000000))
                    )
                }

                // Phase pill (top-left)
                Box(
                    modifier = Modifier
                        .align(Alignment.TopStart)
                        .padding(7.dp)
                        .clip(RoundedCornerShape(7.dp))
                        .background(Color(0xCC05070D))
                        .padding(horizontal = 6.dp, vertical = 3.dp)
                ) {
                    Text(
                        text = if (movie.hasAssignedSlot) "#${movie.timelineSlot}" else movie.phase.take(7),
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
                        .padding(top = 7.dp, end = 7.dp)
                        .size(32.dp)
                        .clip(CircleShape)
                        .background(if (favorite) Color(0xDDFF3D00) else Color(0xB8000000))
                        .clickable {
                            haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                            onToggleFavorite()
                        }
                ) {
                    Text(if (favorite) "❤️" else "♡", fontSize = 13.sp, color = Color.White)
                }

                // Drop button (below favorite)
                Box(
                    contentAlignment = Alignment.Center,
                    modifier = Modifier
                        .align(Alignment.TopEnd)
                        .padding(top = 44.dp, end = 7.dp)
                        .size(32.dp)
                        .clip(CircleShape)
                        .background(if (dropped) Color(0xDDFF3D00) else Color(0xB8000000))
                        .clickable {
                            haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                            onToggleDropped()
                        }
                ) {
                    Text("🗑️", fontSize = 12.sp)
                }
            }

            Column(
                modifier = Modifier.padding(horizontal = 9.dp, vertical = 8.dp),
                verticalArrangement = Arrangement.spacedBy(5.dp)
            ) {
                Text(
                    text = movie.title,
                    color = if (watched) palette.muted else palette.text,
                    fontFamily = OrbitronFontFamily,
                    fontSize = 10.sp,
                    fontWeight = FontWeight.Bold,
                    lineHeight = 13.sp,
                    maxLines = 2,
                    minLines = 2,
                    overflow = TextOverflow.Ellipsis,
                    textDecoration = if (watched) TextDecoration.LineThrough else TextDecoration.None
                )

                // Single-pass metadata row (fast — no FlowRow double measure!)
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = movie.year?.toString() ?: "TBA",
                        color = palette.muted,
                        fontSize = 9.sp,
                        maxLines = 1
                    )
                    Text(
                        text = if (movie.rating > 0) "⭐ ${"%.1f".format(movie.rating)}" else "⭐ TBA",
                        color = palette.gold,
                        fontSize = 9.sp,
                        fontWeight = FontWeight.Bold,
                        maxLines = 1
                    )
                }

                // Bottom watch checkbox row matching website
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable {
                            haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                            onToggleWatched()
                        },
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Checkbox(
                        checked = watched,
                        onCheckedChange = {
                            haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                            onToggleWatched()
                        },
                        colors = CheckboxDefaults.colors(
                            checkedColor = palette.accent,
                            checkmarkColor = Color(0xFF05070D),
                            uncheckedColor = palette.muted
                        ),
                        modifier = Modifier.size(20.dp)
                    )
                    Spacer(Modifier.width(6.dp))
                    Text(
                        text = if (watched) "Watched" else "Mark watched",
                        color = if (watched) palette.success else palette.muted,
                        fontSize = 9.sp,
                        fontWeight = if (watched) FontWeight.Bold else FontWeight.Normal,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
        }
    }
}
