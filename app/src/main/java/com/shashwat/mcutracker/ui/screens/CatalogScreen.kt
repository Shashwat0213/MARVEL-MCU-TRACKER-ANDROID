package com.shashwat.mcutracker.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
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
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.Sort
import androidx.compose.material.icons.outlined.Clear
import androidx.compose.material.icons.outlined.Refresh
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.pulltorefresh.PullToRefreshBox
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.AsyncImage
import com.shashwat.mcutracker.data.AppConfig
import com.shashwat.mcutracker.data.Movie
import com.shashwat.mcutracker.data.MovieFilter
import com.shashwat.mcutracker.data.MovieSort
import com.shashwat.mcutracker.ui.components.ClickableBadgeButton
import com.shashwat.mcutracker.ui.components.StatusPill
import com.shashwat.mcutracker.ui.state.MainUiState

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun CatalogScreen(
    state: MainUiState,
    onSearch: (String) -> Unit,
    onFilter: (MovieFilter) -> Unit,
    onSort: (MovieSort) -> Unit,
    onRefresh: () -> Unit,
    onOpenMovie: (Movie) -> Unit,
    onToggleWatched: (String) -> Unit,
    onToggleFavorite: (String) -> Unit,
    onToggleDropped: (String) -> Unit
) {
    var sortMenuOpen by remember { mutableStateOf(false) }
    val filtered = state.filteredMovies

    Column(modifier = Modifier.fillMaxSize()) {
        // Search + Sort + Refresh
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 14.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            OutlinedTextField(
                value = state.searchQuery,
                onValueChange = onSearch,
                placeholder = { Text("Search movies, cast, phase…", maxLines = 1, overflow = TextOverflow.Ellipsis) },
                leadingIcon = { Icon(Icons.Outlined.Search, null) },
                trailingIcon = {
                    if (state.searchQuery.isNotEmpty()) {
                        IconButton(onClick = { onSearch("") }) {
                            Icon(Icons.Outlined.Clear, contentDescription = "Clear")
                        }
                    }
                },
                singleLine = true,
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier.weight(1f)
            )
            Box {
                Surface(
                    onClick = { sortMenuOpen = true },
                    shape = RoundedCornerShape(14.dp),
                    color = MaterialTheme.colorScheme.surface,
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.6f))
                ) {
                    Icon(
                        Icons.AutoMirrored.Outlined.Sort,
                        contentDescription = "Sort",
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.padding(14.dp)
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

        // Filter Chips
        LazyRow(
            contentPadding = PaddingValues(horizontal = 14.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            items(MovieFilter.entries) { filter ->
                val selected = filter == state.filter
                FilterChip(
                    selected = selected,
                    onClick = { onFilter(filter) },
                    label = { Text(filter.label, fontWeight = FontWeight.Bold, fontSize = 12.sp) },
                    colors = FilterChipDefaults.filterChipColors(
                        selectedContainerColor = MaterialTheme.colorScheme.primary,
                        selectedLabelColor = MaterialTheme.colorScheme.onPrimary
                    )
                )
            }
        }

        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 6.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                "${filtered.size} titles • ${state.sort.label}",
                fontSize = 11.sp,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Text(
                "Refresh",
                fontSize = 11.sp,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.primary,
                modifier = Modifier.clickable(onClick = onRefresh)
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
                            Text("Offline / Error", fontWeight = FontWeight.Black, fontSize = 18.sp)
                            Spacer(Modifier.height(6.dp))
                            Text(state.moviesError, color = MaterialTheme.colorScheme.onSurfaceVariant, fontSize = 13.sp)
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
                        CircularProgressIndicator()
                    }
                }
                filtered.isEmpty() -> {
                    Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                        Column(horizontalAlignment = Alignment.CenterHorizontally) {
                            Text("No matching titles", fontWeight = FontWeight.Bold, fontSize = 16.sp)
                            Spacer(Modifier.height(4.dp))
                            Text("Try another search or filter.", color = MaterialTheme.colorScheme.onSurfaceVariant, fontSize = 12.sp)
                        }
                    }
                }
                else -> {
                    LazyVerticalGrid(
                        columns = GridCells.Fixed(2),
                        contentPadding = PaddingValues(14.dp),
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp),
                        modifier = Modifier.fillMaxSize()
                    ) {
                        items(filtered, key = { it.id }) { movie ->
                            MovieGridCard(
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
}

@Composable
private fun MovieGridCard(
    movie: Movie,
    watched: Boolean,
    favorite: Boolean,
    dropped: Boolean,
    onClick: () -> Unit,
    onToggleWatched: () -> Unit,
    onToggleFavorite: () -> Unit,
    onToggleDropped: () -> Unit
) {
    Surface(
        onClick = onClick,
        shape = RoundedCornerShape(18.dp),
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(
            width = if (watched) 1.5.dp else 1.dp,
            color = when {
                watched -> Color(0xAA22C55E)
                dropped -> Color(0x88EF4444)
                else -> MaterialTheme.colorScheme.outline.copy(alpha = 0.45f)
            }
        ),
        modifier = Modifier
            .fillMaxWidth()
            .alpha(if (dropped) 0.65f else 1f)
    ) {
        Column {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .aspectRatio(0.68f)
                    .background(MaterialTheme.colorScheme.surfaceVariant)
            ) {
                AsyncImage(
                    model = AppConfig.safeUrl(movie.poster),
                    contentDescription = movie.title,
                    contentScale = ContentScale.Crop,
                    modifier = Modifier.fillMaxSize()
                )
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(
                            Brush.verticalGradient(
                                listOf(Color(0x99000000), Color.Transparent, Color(0xDD000000))
                            )
                        )
                )

                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(8.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.Top
                ) {
                    StatusPill(
                        text = if (movie.hasAssignedSlot) "#${movie.timelineSlot}" else movie.phase.take(8).uppercase(),
                        containerColor = Color(0xBB000000),
                        contentColor = Color.White
                    )
                    if (movie.rating > 0) {
                        StatusPill(
                            text = "★ ${"%.1f".format(movie.rating)}",
                            containerColor = Color(0xCC000000),
                            contentColor = Color(0xFFFBBF24)
                        )
                    }
                }

                Column(
                    modifier = Modifier
                        .align(Alignment.BottomStart)
                        .fillMaxWidth()
                        .padding(8.dp)
                ) {
                    StatusPill(
                        text = movie.typeBadge,
                        containerColor = Color(0xAA000000),
                        contentColor = Color(0xFFE2E8F0)
                    )
                    Spacer(Modifier.height(6.dp))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        ClickableBadgeButton(
                            text = if (watched) "✅" else "○",
                            active = watched,
                            activeColor = Color(0xFF22C55E),
                            onClick = onToggleWatched
                        )
                        ClickableBadgeButton(
                            text = if (favorite) "❤️" else "🤍",
                            active = favorite,
                            activeColor = Color(0xFFEF4444),
                            onClick = onToggleFavorite
                        )
                        ClickableBadgeButton(
                            text = if (dropped) "🚫" else "✕",
                            active = dropped,
                            activeColor = Color(0xFFF59E0B),
                            onClick = onToggleDropped
                        )
                    }
                }
            }

            Column(modifier = Modifier.padding(10.dp)) {
                Text(
                    movie.title,
                    fontWeight = FontWeight.ExtraBold,
                    fontSize = 13.sp,
                    maxLines = 2,
                    minLines = 2,
                    lineHeight = 16.sp,
                    overflow = TextOverflow.Ellipsis
                )
                Spacer(Modifier.height(2.dp))
                Text(
                    listOfNotNull(movie.year?.toString(), movie.phase.takeIf { it.isNotBlank() }).joinToString(" • "),
                    fontSize = 11.sp,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
    }
}
