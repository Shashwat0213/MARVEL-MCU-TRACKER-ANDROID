package com.shashwat.mcutracker.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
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
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.AsyncImage
import coil.request.ImageRequest
import coil.size.Precision
import coil.size.Scale
import com.shashwat.mcutracker.data.AppConfig
import com.shashwat.mcutracker.data.HeroThemeKey
import com.shashwat.mcutracker.data.Movie
import com.shashwat.mcutracker.ui.components.CountdownBanner
import com.shashwat.mcutracker.ui.components.InitialAvatar
import com.shashwat.mcutracker.ui.state.MainUiState
import com.shashwat.mcutracker.ui.theme.LocalHeroPalette
import com.shashwat.mcutracker.ui.theme.OrbitronFontFamily
import com.shashwat.mcutracker.ui.theme.heroPalette

/**
 * Clean native Home tab preserving website's Orbitron font, glowing colors, hero banner,
 * live Doomsday countdown, 7 themes + poster strip, V3 dashboard & Recommended Next card.
 * Settings lives cleanly in its own bottom nav tab (removed from header).
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun HomeTabScreen(
    state: MainUiState,
    onToggleLightMode: () -> Unit,
    onToggleSound: () -> Unit,
    onOpenFeedback: () -> Unit,
    onOpenLogin: () -> Unit,
    onOpenAdmin: () -> Unit,
    onSelectTheme: (HeroThemeKey) -> Unit,
    onSaveDisplayName: (String) -> Unit,
    onOpenMovie: (Movie) -> Unit,
    onJumpToCatalog: () -> Unit,
    onRefresh: () -> Unit
) {
    val palette = LocalHeroPalette.current
    var nameInput by remember { mutableStateOf("") }

    PullToRefreshBox(
        isRefreshing = state.isLoadingMovies,
        onRefresh = onRefresh,
        modifier = Modifier
            .fillMaxSize()
            .background(palette.bg)
    ) {
        LazyColumn(
            contentPadding = PaddingValues(horizontal = 14.dp, vertical = 14.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp),
            modifier = Modifier.fillMaxSize()
        ) {
            if (state.isOffline) {
                item(key = "offline") {
                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = Color(0xCC7F1D1D),
                        border = BorderStroke(1.dp, Color(0xFFEF4444))
                    ) {
                        Text(
                            text = "📡 Offline mode — showing cached catalog. Changes sync automatically when online.",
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

            // 1. Brand Header (no cluttered Settings icon here!)
            item(key = "header") {
                Column(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        Text(
                            text = "⚡ MARVEL MCU TRACKER",
                            color = palette.text,
                            fontFamily = OrbitronFontFamily,
                            fontSize = 20.sp,
                            fontWeight = FontWeight.Black,
                            letterSpacing = 1.sp,
                            textAlign = TextAlign.Center
                        )
                        Spacer(Modifier.height(3.dp))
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

                    Row(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        QuickPillBtn(if (state.lightMode) "☀️ Light" else "🌙 Dark", onToggleLightMode)
                        QuickPillBtn(if (state.soundEnabled) "🔊 Sound" else "🔇 Mute", onToggleSound)
                        QuickPillBtn("💬 Feedback", onOpenFeedback)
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
                                    fontSize = 10.sp,
                                    fontWeight = FontWeight.ExtraBold,
                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 7.dp)
                                )
                            }
                        } else if (state.session == null) {
                            Surface(
                                onClick = onOpenLogin,
                                shape = RoundedCornerShape(10.dp),
                                color = palette.accent
                            ) {
                                Text(
                                    "👤 Login",
                                    color = Color(0xFF05070D),
                                    fontSize = 10.sp,
                                    fontWeight = FontWeight.ExtraBold,
                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 7.dp)
                                )
                            }
                        }
                    }
                }
            }

            // 2. Hero Card
            item(key = "hero") {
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
                                fontSize = 8.sp,
                                fontWeight = FontWeight.ExtraBold,
                                letterSpacing = 1.5.sp
                            )
                            Text(
                                "Your MCU. Your Timeline.",
                                color = palette.text,
                                fontFamily = OrbitronFontFamily,
                                fontSize = 23.sp,
                                fontWeight = FontWeight.Black,
                                lineHeight = 27.sp
                            )
                            Text(
                                "Track every movie, discover what to watch next, and keep your progress synced in real time.",
                                color = palette.muted,
                                fontSize = 12.sp,
                                lineHeight = 17.sp
                            )
                            Spacer(Modifier.height(2.dp))
                            Button(
                                onClick = onJumpToCatalog,
                                shape = RoundedCornerShape(999.dp),
                                colors = ButtonDefaults.buttonColors(
                                    containerColor = palette.accent,
                                    contentColor = Color(0xFF05070D)
                                )
                            ) {
                                Text(
                                    "🎬 Explore Movies",
                                    fontFamily = OrbitronFontFamily,
                                    fontWeight = FontWeight.ExtraBold,
                                    fontSize = 12.sp
                                )
                            }
                        }
                    }
                }
            }

            // 3. Countdown Banner
            item(key = "countdown") {
                CountdownBanner(
                    activeTimer = state.activeCountdownTimer,
                    hideDefault = state.hideDefaultTimer
                )
            }

            // 4. V3 Dashboard Card
            item(key = "dashboard") {
                Surface(
                    shape = RoundedCornerShape(20.dp),
                    color = palette.card,
                    border = BorderStroke(1.dp, palette.border.copy(alpha = 0.7f))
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
                                    letterSpacing = 1.2.sp
                                )
                                Spacer(Modifier.height(4.dp))
                                Text(
                                    "Welcome back, ${state.shownName} ⚡",
                                    color = palette.text,
                                    fontFamily = OrbitronFontFamily,
                                    fontSize = 15.sp,
                                    fontWeight = FontWeight.Black,
                                    maxLines = 2,
                                    overflow = TextOverflow.Ellipsis
                                )
                                Text(
                                    "Status: ${state.syncStatus}",
                                    color = palette.accent2,
                                    fontSize = 10.sp,
                                    fontWeight = FontWeight.Bold
                                )
                            }
                            Spacer(Modifier.width(10.dp))
                            InitialAvatar(
                                name = state.shownName,
                                photoUrl = state.session?.photoUrl.orEmpty(),
                                size = 50,
                                isCircle = false
                            )
                        }

                        Spacer(Modifier.height(12.dp))
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            DashMiniStat(state.watchedCount.toString(), "WATCHED", Modifier.weight(1f))
                            DashMiniStat(state.favoriteCount.toString(), "FAVORITES", Modifier.weight(1f))
                            DashMiniStat(state.remainingCount.toString(), "REMAINING", Modifier.weight(1f))
                        }

                        Spacer(Modifier.height(12.dp))
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Text("MCU Journey", color = palette.muted, fontSize = 10.sp, fontWeight = FontWeight.Bold)
                            Text(
                                "${state.progressPercent}% (${state.watchedCount}/${state.activeTotal})",
                                color = palette.accent2,
                                fontFamily = OrbitronFontFamily,
                                fontSize = 10.sp,
                                fontWeight = FontWeight.Bold
                            )
                        }
                        Spacer(Modifier.height(5.dp))
                        LinearProgressIndicator(
                            progress = { state.progressPercent / 100f },
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(9.dp)
                                .clip(RoundedCornerShape(99.dp)),
                            color = palette.accent,
                            trackColor = palette.card2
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
            }

            // 5. Recommended Next Card
            item(key = "recommended") {
                val next = state.recommendedNext
                val context = LocalContext.current
                Surface(
                    onClick = { next?.let(onOpenMovie) },
                    shape = RoundedCornerShape(20.dp),
                    color = palette.card,
                    border = BorderStroke(1.dp, palette.accent.copy(alpha = 0.45f))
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
                        if (next == null) {
                            Text(
                                if (state.movies.isEmpty()) "Loading catalog…" else "All caught up 🎉",
                                color = palette.text,
                                fontWeight = FontWeight.Bold,
                                fontSize = 14.sp
                            )
                        } else {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(12.dp)
                            ) {
                                val pUrl = AppConfig.safeUrl(next.poster)
                                if (pUrl.isNotBlank()) {
                                    AsyncImage(
                                        model = remember(pUrl) {
                                            ImageRequest.Builder(context)
                                                .data(pUrl)
                                                .size(180, 260)
                                                .scale(Scale.FILL)
                                                .precision(Precision.INEXACT)
                                                .build()
                                        },
                                        contentDescription = next.title,
                                        contentScale = ContentScale.Crop,
                                        modifier = Modifier
                                            .size(width = 64.dp, height = 92.dp)
                                            .clip(RoundedCornerShape(10.dp))
                                            .border(1.dp, palette.border, RoundedCornerShape(10.dp))
                                    )
                                }
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        next.title,
                                        color = palette.text,
                                        fontFamily = OrbitronFontFamily,
                                        fontSize = 14.sp,
                                        fontWeight = FontWeight.Bold,
                                        maxLines = 2
                                    )
                                    Spacer(Modifier.height(4.dp))
                                    Text(
                                        listOfNotNull(
                                            next.phase.takeIf { it.isNotBlank() },
                                            next.year?.toString()
                                        ).joinToString(" • "),
                                        color = palette.muted,
                                        fontSize = 11.sp
                                    )
                                }
                            }
                        }
                    }
                }
            }

            // 6. Theme Switcher + Poster Strip
            item(key = "themes") {
                val active = state.heroTheme
                val context = LocalContext.current
                Surface(
                    shape = RoundedCornerShape(18.dp),
                    color = palette.card,
                    border = BorderStroke(1.dp, palette.border.copy(alpha = 0.6f))
                ) {
                    Column(
                        modifier = Modifier.padding(12.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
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
                                    color = if (selected) p.glow else palette.card2,
                                    border = BorderStroke(
                                        if (selected) 1.5.dp else 1.dp,
                                        if (selected) p.accent else palette.border
                                    )
                                ) {
                                    Text(
                                        "${theme.emoji} ${theme.displayName}",
                                        color = if (selected) p.accent2 else palette.text,
                                        fontSize = 11.sp,
                                        fontWeight = FontWeight.Bold,
                                        modifier = Modifier.padding(horizontal = 11.dp, vertical = 7.dp)
                                    )
                                }
                            }
                        }
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            AsyncImage(
                                model = remember(active.posterUrl) {
                                    ImageRequest.Builder(context)
                                        .data(active.posterUrl)
                                        .size(140, 200)
                                        .scale(Scale.FILL)
                                        .precision(Precision.INEXACT)
                                        .build()
                                },
                                contentDescription = active.posterTitle,
                                contentScale = ContentScale.Crop,
                                modifier = Modifier
                                    .size(width = 48.dp, height = 68.dp)
                                    .clip(RoundedCornerShape(8.dp))
                                    .border(1.dp, palette.border, RoundedCornerShape(8.dp))
                            )
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    active.posterTitle,
                                    color = palette.text,
                                    fontFamily = OrbitronFontFamily,
                                    fontSize = 12.sp,
                                    fontWeight = FontWeight.Bold
                                )
                                Text(active.posterSubtitle, color = palette.muted, fontSize = 10.sp)
                            }
                        }
                    }
                }
            }

            item(key = "footer") {
                Text(
                    "© 2026 Marvel Inspired MCU Tracker — Powered by Shashwat",
                    color = palette.muted,
                    fontFamily = OrbitronFontFamily,
                    fontSize = 9.sp,
                    textAlign = TextAlign.Center,
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(vertical = 10.dp)
                )
            }
        }
    }
}

@Composable
private fun QuickPillBtn(label: String, onClick: () -> Unit) {
    val palette = LocalHeroPalette.current
    Surface(
        onClick = onClick,
        shape = RoundedCornerShape(10.dp),
        color = palette.card,
        border = BorderStroke(1.dp, palette.border)
    ) {
        Text(
            text = label,
            color = palette.text,
            fontSize = 10.sp,
            fontWeight = FontWeight.Bold,
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 7.dp)
        )
    }
}

@Composable
private fun DashMiniStat(value: String, label: String, modifier: Modifier = Modifier) {
    val palette = LocalHeroPalette.current
    Column(
        modifier = modifier
            .clip(RoundedCornerShape(12.dp))
            .background(palette.card2)
            .border(1.dp, palette.border.copy(alpha = 0.5f), RoundedCornerShape(12.dp))
            .padding(10.dp)
    ) {
        Text(
            value,
            color = palette.accent2,
            fontFamily = OrbitronFontFamily,
            fontSize = 16.sp,
            fontWeight = FontWeight.Black
        )
        Text(
            label,
            color = palette.muted,
            fontSize = 8.sp,
            fontWeight = FontWeight.Bold,
            letterSpacing = 0.8.sp
        )
    }
}
