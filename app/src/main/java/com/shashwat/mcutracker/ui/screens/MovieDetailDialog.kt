package com.shashwat.mcutracker.ui.screens

import android.content.Intent
import android.net.Uri
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.Download
import androidx.compose.material.icons.outlined.OpenInBrowser
import androidx.compose.material.icons.outlined.PlayArrow
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import coil.compose.AsyncImage
import com.shashwat.mcutracker.data.AppConfig
import com.shashwat.mcutracker.data.Movie
import com.shashwat.mcutracker.ui.components.StatusPill

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun MovieDetailDialog(
    movie: Movie,
    watched: Boolean,
    favorite: Boolean,
    dropped: Boolean,
    onToggleWatched: () -> Unit,
    onToggleFavorite: () -> Unit,
    onToggleDropped: () -> Unit,
    onDismiss: () -> Unit
) {
    val context = LocalContext.current
    val openExternal: (String) -> Unit = { raw ->
        val safe = AppConfig.safeUrl(raw)
        if (safe.isNotBlank()) {
            runCatching {
                context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(safe)))
            }
        }
    }

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Surface(
            shape = RoundedCornerShape(24.dp),
            color = MaterialTheme.colorScheme.surface,
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.6f)),
            modifier = Modifier
                .fillMaxWidth(0.94f)
                .padding(vertical = 24.dp)
        ) {
            Column(modifier = Modifier.verticalScroll(rememberScrollState())) {
                // Backdrop header
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(190.dp)
                        .background(MaterialTheme.colorScheme.surfaceVariant)
                ) {
                    val bannerUrl = AppConfig.safeUrl(movie.backdrop.ifBlank { movie.poster })
                    if (bannerUrl.isNotBlank()) {
                        AsyncImage(
                            model = bannerUrl,
                            contentDescription = movie.title,
                            contentScale = ContentScale.Crop,
                            modifier = Modifier.fillMaxSize()
                        )
                    }
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .background(
                                Brush.verticalGradient(
                                    listOf(Color(0x55000000), Color(0xEE0A0D14))
                                )
                            )
                    )
                    IconButton(
                        onClick = onDismiss,
                        modifier = Modifier
                            .align(Alignment.TopEnd)
                            .padding(10.dp)
                            .clip(CircleShape)
                            .background(Color(0x99000000))
                    ) {
                        Icon(Icons.Outlined.Close, contentDescription = "Close", tint = Color.White)
                    }

                    Row(
                        modifier = Modifier
                            .align(Alignment.BottomStart)
                            .padding(14.dp),
                        verticalAlignment = Alignment.Bottom
                    ) {
                        AsyncImage(
                            model = AppConfig.safeUrl(movie.poster),
                            contentDescription = movie.title,
                            contentScale = ContentScale.Crop,
                            modifier = Modifier
                                .size(width = 78.dp, height = 114.dp)
                                .clip(RoundedCornerShape(12.dp))
                                .background(Color(0xFF1E293B))
                        )
                        Spacer(Modifier.width(12.dp))
                        Column {
                            StatusPill(
                                text = movie.typeBadge,
                                containerColor = MaterialTheme.colorScheme.primary.copy(alpha = 0.28f),
                                contentColor = Color.White
                            )
                            Spacer(Modifier.height(6.dp))
                            Text(
                                movie.title,
                                color = Color.White,
                                fontSize = 19.sp,
                                fontWeight = FontWeight.Black,
                                lineHeight = 22.sp
                            )
                            if (movie.hasAssignedSlot) {
                                Text(
                                    "Timeline Slot #${movie.timelineSlot} • ${movie.importance}",
                                    color = Color(0xFFCBD5E1),
                                    fontSize = 11.sp
                                )
                            }
                        }
                    }
                }

                Column(
                    modifier = Modifier.padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    // Metadata chips
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        if (movie.releaseDate.isNotBlank()) {
                            MetaChip("📅 ${movie.releaseDate}")
                        } else if (movie.year != null) {
                            MetaChip("📅 ${movie.year}")
                        }
                        if (movie.rating > 0) MetaChip("★ ${"%.1f".format(movie.rating)} / 10")
                        if (movie.phase.isNotBlank()) MetaChip("🎬 ${movie.phase}")
                        movie.runtime?.let { MetaChip("⏱ ${it} min") }
                    }

                    // Tracker actions
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Button(
                            onClick = onToggleWatched,
                            colors = ButtonDefaults.buttonColors(
                                containerColor = if (watched) Color(0xFF16A34A) else MaterialTheme.colorScheme.primary,
                                contentColor = if (watched) Color.White else MaterialTheme.colorScheme.onPrimary
                            ),
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier.weight(1f)
                        ) {
                            Text(if (watched) "✓ Watched" else "Mark Watched", fontSize = 12.sp, fontWeight = FontWeight.Bold)
                        }
                        OutlinedButton(
                            onClick = onToggleFavorite,
                            shape = RoundedCornerShape(12.dp),
                            border = BorderStroke(1.dp, if (favorite) Color(0xFFEF4444) else MaterialTheme.colorScheme.outline)
                        ) {
                            Text(if (favorite) "❤️" else "🤍")
                        }
                        OutlinedButton(
                            onClick = onToggleDropped,
                            shape = RoundedCornerShape(12.dp),
                            border = BorderStroke(1.dp, if (dropped) Color(0xFFF59E0B) else MaterialTheme.colorScheme.outline)
                        ) {
                            Text(if (dropped) "Dropped" else "Drop", fontSize = 12.sp)
                        }
                    }

                    // External links
                    val trailer = AppConfig.safeUrl(movie.trailer)
                    val watch = AppConfig.safeUrl(movie.watchUrl)
                    val download = AppConfig.safeUrl(movie.downloadUrl)
                    if (trailer.isNotBlank() || watch.isNotBlank() || download.isNotBlank()) {
                        FlowRow(
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            if (trailer.isNotBlank()) {
                                OutlinedButton(onClick = { openExternal(trailer) }, shape = RoundedCornerShape(12.dp)) {
                                    Icon(Icons.Outlined.PlayArrow, null, modifier = Modifier.size(16.dp))
                                    Spacer(Modifier.width(4.dp))
                                    Text("Trailer", fontSize = 12.sp)
                                }
                            }
                            if (watch.isNotBlank()) {
                                OutlinedButton(onClick = { openExternal(watch) }, shape = RoundedCornerShape(12.dp)) {
                                    Icon(Icons.Outlined.OpenInBrowser, null, modifier = Modifier.size(16.dp))
                                    Spacer(Modifier.width(4.dp))
                                    Text("Watch Now", fontSize = 12.sp)
                                }
                            }
                            if (download.isNotBlank()) {
                                OutlinedButton(onClick = { openExternal(download) }, shape = RoundedCornerShape(12.dp)) {
                                    Icon(Icons.Outlined.Download, null, modifier = Modifier.size(16.dp))
                                    Spacer(Modifier.width(4.dp))
                                    Text("Download", fontSize = 12.sp)
                                }
                            }
                        }
                    }

                    // Overview
                    if (movie.description.isNotBlank()) {
                        Text(
                            "OVERVIEW",
                            fontSize = 11.sp,
                            fontWeight = FontWeight.ExtraBold,
                            letterSpacing = 0.8.sp,
                            color = MaterialTheme.colorScheme.primary
                        )
                        Text(
                            movie.description,
                            fontSize = 13.sp,
                            lineHeight = 19.sp,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                    }

                    // Genres
                    if (movie.genreList.isNotEmpty()) {
                        FlowRow(
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                            verticalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            movie.genreList.forEach { genre ->
                                StatusPill(
                                    text = genre.uppercase(),
                                    containerColor = MaterialTheme.colorScheme.surfaceVariant,
                                    contentColor = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                    }

                    // Cast
                    if (movie.cast.isNotBlank()) {
                        Text(
                            "CAST",
                            fontSize = 11.sp,
                            fontWeight = FontWeight.ExtraBold,
                            letterSpacing = 0.8.sp,
                            color = MaterialTheme.colorScheme.primary
                        )
                        Text(
                            movie.cast,
                            fontSize = 12.sp,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun MetaChip(text: String) {
    Surface(
        shape = RoundedCornerShape(99.dp),
        color = MaterialTheme.colorScheme.surfaceVariant
    ) {
        Text(
            text = text,
            fontSize = 11.sp,
            fontWeight = FontWeight.Bold,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp)
        )
    }
}
