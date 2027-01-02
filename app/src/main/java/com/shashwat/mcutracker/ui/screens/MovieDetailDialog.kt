package com.shashwat.mcutracker.ui.screens

import androidx.activity.compose.BackHandler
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
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import coil.compose.AsyncImage
import com.shashwat.mcutracker.data.AppConfig
import com.shashwat.mcutracker.data.Movie
import com.shashwat.mcutracker.ui.components.StatusPill
import com.shashwat.mcutracker.ui.theme.LocalHeroPalette
import com.shashwat.mcutracker.ui.theme.OrbitronFontFamily

/**
 * Movie Details Modal matching website index.html #movieModal.
 * Note: Download / Watch / Trailer links route through onOpenUrl (in-app WebView browser)
 * instead of jumping out to Chrome.
 */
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
    onOpenUrl: (title: String, url: String) -> Unit,
    onDismiss: () -> Unit
) {
    val palette = LocalHeroPalette.current
    BackHandler(onBack = onDismiss)

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Surface(
            shape = RoundedCornerShape(22.dp),
            color = palette.card,
            border = BorderStroke(1.dp, palette.border),
            modifier = Modifier
                .fillMaxWidth(0.94f)
                .padding(vertical = 24.dp)
        ) {
            Column(modifier = Modifier.verticalScroll(rememberScrollState())) {
                // Backdrop header
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(195.dp)
                        .background(palette.card2)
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
                                    listOf(
                                        Color(0x55000000),
                                        if (palette.isLight) Color(0xEEFFFFFF) else Color(0xEE0A0D14)
                                    )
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
                                .size(width = 76.dp, height = 112.dp)
                                .clip(RoundedCornerShape(12.dp))
                                .background(palette.card2)
                        )
                        Spacer(Modifier.width(12.dp))
                        Column {
                            StatusPill(
                                text = movie.typeBadge,
                                containerColor = palette.accent.copy(alpha = 0.25f),
                                contentColor = if (palette.isLight) palette.text else Color.White
                            )
                            Spacer(Modifier.height(6.dp))
                            Text(
                                movie.title,
                                color = palette.text,
                                fontFamily = OrbitronFontFamily,
                                fontSize = 18.sp,
                                fontWeight = FontWeight.Black,
                                lineHeight = 22.sp
                            )
                        }
                    }
                }

                Column(
                    modifier = Modifier.padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    // Metadata matching movies.js
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        ModalMetaChip("📅 ${movie.releaseDate.ifBlank { movie.year?.toString() ?: "TBA" }}")
                        ModalMetaChip("⭐ ${if (movie.rating > 0) "%.1f".format(movie.rating) else "TBA"}")
                        ModalMetaChip("⚡ ${movie.phase.ifBlank { "MCU" }}")
                        movie.runtime?.let { ModalMetaChip("⏱️ $it min") }
                    }

                    Text(
                        movie.description.ifBlank { "Movie details are not available yet." },
                        fontSize = 12.sp,
                        lineHeight = 18.sp,
                        color = palette.text
                    )

                    if (movie.genreList.isNotEmpty()) {
                        FlowRow(
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                            verticalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            movie.genreList.forEach { genre ->
                                StatusPill(
                                    text = genre,
                                    containerColor = palette.card2,
                                    contentColor = palette.muted
                                )
                            }
                        }
                    }

                    if (movie.cast.isNotBlank()) {
                        Text(
                            "Cast: ${movie.cast}",
                            fontSize = 11.sp,
                            color = palette.muted
                        )
                    }

                    HorizontalDivider(color = palette.border.copy(alpha = 0.5f))

                    // Clean, fixed professional button layout (zero jumping on state toggles):
                    // Row 1 (Primary Media):   [ ▶ Watch Now ]  |  [ ⬇ Download ]
                    // Row 2 (Trailer & Track): [ ▶ Trailer ]    |  [ ✓ Mark Watched / Watched ]
                    // Row 3 (Secondary):       [ ♡ Favorite ]   |  [ 🗑️ Drop ]  |  [ 📤 Share ]
                    val trailer = AppConfig.safeUrl(movie.trailer)
                    val watch = AppConfig.safeUrl(movie.watchUrl)
                    val download = AppConfig.safeUrl(movie.downloadUrl)
                    val context = androidx.compose.ui.platform.LocalContext.current
                    val toolbarColorInt = androidx.compose.ui.graphics.Color(
                        palette.card.red,
                        palette.card.green,
                        palette.card.blue,
                        palette.card.alpha
                    ).let { c ->
                        android.graphics.Color.argb(
                            (c.alpha * 255).toInt(),
                            (c.red * 255).toInt(),
                            (c.green * 255).toInt(),
                            (c.blue * 255).toInt()
                        )
                    }

                    Column(
                        modifier = Modifier.fillMaxWidth(),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        if (watch.isNotBlank() || download.isNotBlank()) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                if (watch.isNotBlank()) {
                                    Button(
                                        onClick = {
                                            val opened = com.shashwat.mcutracker.data.ExternalLinkHelper.openInCustomTab(
                                                context = context,
                                                url = watch,
                                                toolbarColorArgb = toolbarColorInt,
                                                isLight = palette.isLight
                                            )
                                            if (!opened) onOpenUrl("${movie.title} — Watch", watch)
                                        },
                                        colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF0284C7), contentColor = Color.White),
                                        shape = RoundedCornerShape(12.dp),
                                        contentPadding = androidx.compose.foundation.layout.PaddingValues(horizontal = 10.dp, vertical = 0.dp),
                                        modifier = Modifier.weight(1f).height(44.dp)
                                    ) {
                                        Text(
                                            "▶ Watch Now",
                                            fontSize = 11.sp,
                                            fontWeight = FontWeight.Bold,
                                            maxLines = 1,
                                            overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis
                                        )
                                    }
                                }
                                if (download.isNotBlank()) {
                                    Button(
                                        onClick = { onOpenUrl("${movie.title} — Download", download) },
                                        colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF10B981), contentColor = Color.White),
                                        shape = RoundedCornerShape(12.dp),
                                        contentPadding = androidx.compose.foundation.layout.PaddingValues(horizontal = 10.dp, vertical = 0.dp),
                                        modifier = Modifier.weight(1f).height(44.dp)
                                    ) {
                                        Text(
                                            "⬇ Download",
                                            fontSize = 11.sp,
                                            fontWeight = FontWeight.Bold,
                                            maxLines = 1,
                                            overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis
                                        )
                                    }
                                }
                            }
                        }

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            if (trailer.isNotBlank()) {
                                Button(
                                    onClick = {
                                        if (com.shashwat.mcutracker.data.ExternalLinkHelper.isYouTubeUrl(trailer)) {
                                            val opened = com.shashwat.mcutracker.data.ExternalLinkHelper.openYouTube(context, trailer)
                                            if (!opened) onOpenUrl("${movie.title} — Trailer", trailer)
                                        } else {
                                            onOpenUrl("${movie.title} — Trailer", trailer)
                                        }
                                    },
                                    colors = ButtonDefaults.buttonColors(containerColor = Color(0xFFDC2626), contentColor = Color.White),
                                    shape = RoundedCornerShape(12.dp),
                                    contentPadding = androidx.compose.foundation.layout.PaddingValues(horizontal = 10.dp, vertical = 0.dp),
                                    modifier = Modifier.weight(1f).height(42.dp)
                                ) {
                                    Text(
                                        "▶ Trailer",
                                        fontSize = 11.sp,
                                        fontWeight = FontWeight.Bold,
                                        maxLines = 1,
                                        overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis
                                    )
                                }
                            }
                            Button(
                                onClick = onToggleWatched,
                                colors = ButtonDefaults.buttonColors(
                                    containerColor = if (watched) Color(0xFF16A34A) else palette.accent,
                                    contentColor = if (watched) Color.White else Color(0xFF05070D)
                                ),
                                shape = RoundedCornerShape(12.dp),
                                contentPadding = androidx.compose.foundation.layout.PaddingValues(horizontal = 10.dp, vertical = 0.dp),
                                modifier = Modifier.weight(1f).height(42.dp)
                            ) {
                                Text(
                                    if (watched) "✓ Watched" else "✓ Mark Watched",
                                    fontSize = 11.sp,
                                    fontWeight = FontWeight.Bold,
                                    maxLines = 1,
                                    overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis
                                )
                            }
                        }

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Button(
                                onClick = onToggleFavorite,
                                colors = ButtonDefaults.buttonColors(
                                    containerColor = if (favorite) Color(0xFFDB2777) else palette.card2,
                                    contentColor = if (favorite) Color.White else palette.text
                                ),
                                border = BorderStroke(1.dp, if (favorite) Color.Transparent else palette.border),
                                shape = RoundedCornerShape(12.dp),
                                contentPadding = androidx.compose.foundation.layout.PaddingValues(horizontal = 6.dp, vertical = 0.dp),
                                modifier = Modifier.weight(1f).height(40.dp)
                            ) {
                                Text(
                                    if (favorite) "❤️ Saved" else "♡ Favorite",
                                    fontSize = 10.sp,
                                    fontWeight = FontWeight.Bold,
                                    maxLines = 1,
                                    overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis
                                )
                            }

                            Button(
                                onClick = onToggleDropped,
                                colors = ButtonDefaults.buttonColors(
                                    containerColor = if (dropped) Color(0xFF18345B) else Color(0xFFFF3D00),
                                    contentColor = Color.White
                                ),
                                shape = RoundedCornerShape(12.dp),
                                contentPadding = androidx.compose.foundation.layout.PaddingValues(horizontal = 6.dp, vertical = 0.dp),
                                modifier = Modifier.weight(1f).height(40.dp)
                            ) {
                                Text(
                                    if (dropped) "↩ Restore" else "🗑️ Drop",
                                    fontSize = 10.sp,
                                    fontWeight = FontWeight.Bold,
                                    maxLines = 1,
                                    overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis
                                )
                            }

                            Button(
                                onClick = {
                                    val encodedId = java.net.URLEncoder.encode(movie.id, "UTF-8")
                                    val deepUrl = "https://shashwat0213.github.io/MARVEL-MCU-TRACKER/?movie=$encodedId"
                                    val text = buildString {
                                        append("⚡ ${movie.title}")
                                        movie.year?.let { append(" ($it)") }
                                        if (movie.phase.isNotBlank()) append("\n${movie.phase}")
                                        if (movie.rating > 0) append(" • ⭐ ${"%.1f".format(movie.rating)}/10")
                                        append("\n\nOpen in MCU Tracker:\n$deepUrl")
                                    }
                                    runCatching {
                                        val send = android.content.Intent(android.content.Intent.ACTION_SEND).apply {
                                            type = "text/plain"
                                            putExtra(android.content.Intent.EXTRA_TEXT, text)
                                        }
                                        context.startActivity(android.content.Intent.createChooser(send, "Share ${movie.title}"))
                                    }
                                },
                                colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF2563EB), contentColor = Color.White),
                                shape = RoundedCornerShape(12.dp),
                                contentPadding = androidx.compose.foundation.layout.PaddingValues(horizontal = 6.dp, vertical = 0.dp),
                                modifier = Modifier.weight(1f).height(40.dp)
                            ) {
                                Text(
                                    "📤 Share",
                                    fontSize = 10.sp,
                                    fontWeight = FontWeight.Bold,
                                    maxLines = 1,
                                    overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun ModalMetaChip(text: String) {
    val palette = LocalHeroPalette.current
    Surface(
        shape = RoundedCornerShape(99.dp),
        color = palette.card2,
        border = BorderStroke(1.dp, palette.border.copy(alpha = 0.6f))
    ) {
        Text(
            text = text,
            fontSize = 10.sp,
            fontWeight = FontWeight.Bold,
            color = palette.muted,
            modifier = Modifier.padding(horizontal = 9.dp, vertical = 5.dp)
        )
    }
}
