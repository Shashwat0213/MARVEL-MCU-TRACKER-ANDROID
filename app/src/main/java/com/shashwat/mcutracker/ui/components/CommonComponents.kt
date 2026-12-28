package com.shashwat.mcutracker.ui.components

import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.AsyncImage
import coil.request.ImageRequest
import com.shashwat.mcutracker.data.AppConfig
import com.shashwat.mcutracker.data.ReleaseTimer
import com.shashwat.mcutracker.ui.theme.LocalHeroPalette
import com.shashwat.mcutracker.ui.theme.OrbitronFontFamily
import kotlinx.coroutines.delay
import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Locale

private val istFormatter = DateTimeFormatter
    .ofPattern("d MMMM yyyy", Locale.ENGLISH)
    .withZone(ZoneId.of("Asia/Kolkata"))

/**
 * Subtle GPU-friendly grid background matching website css/style.css body::before.
 */
@Composable
fun AnimatedGridBackground(modifier: Modifier = Modifier) {
    val palette = LocalHeroPalette.current
    val gridColor = palette.gridLine
    val bg = palette.bg
    Canvas(modifier = modifier.fillMaxSize().background(bg)) {
        val step = 40.dp.toPx()
        var x = 0f
        while (x < size.width) {
            drawLine(gridColor, Offset(x, 0f), Offset(x, size.height), strokeWidth = 1f)
            x += step
        }
        var y = 0f
        while (y < size.height) {
            drawLine(gridColor, Offset(0f, y), Offset(size.width, y), strokeWidth = 1f)
            y += step
        }
    }
}

/**
 * 3-ring spinning arc loader matching website index.html #mcuLoader exactly.
 */
@Composable
fun ArcSplashLoader() {
    val transition = rememberInfiniteTransition(label = "arc")
    val angle1 by transition.animateFloat(
        initialValue = 0f,
        targetValue = 360f,
        animationSpec = infiniteRepeatable(tween(1800, easing = LinearEasing)),
        label = "a1"
    )
    val angle2 by transition.animateFloat(
        initialValue = 360f,
        targetValue = 0f,
        animationSpec = infiniteRepeatable(tween(1300, easing = LinearEasing)),
        label = "a2"
    )
    val angle3 by transition.animateFloat(
        initialValue = 0f,
        targetValue = 360f,
        animationSpec = infiniteRepeatable(tween(2200, easing = LinearEasing)),
        label = "a3"
    )
    val pulse by transition.animateFloat(
        initialValue = 0.92f,
        targetValue = 1.12f,
        animationSpec = infiniteRepeatable(tween(600), RepeatMode.Reverse),
        label = "p"
    )

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Color(0xFF050810)),
        contentAlignment = Alignment.Center
    ) {
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Box(contentAlignment = Alignment.Center, modifier = Modifier.size(180.dp)) {
                Canvas(modifier = Modifier.fillMaxSize()) {
                    val stroke = Stroke(width = 5f, cap = StrokeCap.Round)
                    rotate(angle1) {
                        drawArc(Color(0xFF00E5FF), -90f, 110f, false, style = stroke)
                        drawArc(Color(0x4D00E5FF), 20f, 70f, false, style = stroke)
                    }
                    rotate(angle2) {
                        val inset = 20.dp.toPx()
                        drawArc(
                            color = Color(0xFFA855F7),
                            startAngle = -90f,
                            sweepAngle = 105f,
                            useCenter = false,
                            topLeft = Offset(inset, inset),
                            size = Size(size.width - inset * 2, size.height - inset * 2),
                            style = stroke
                        )
                        drawArc(
                            color = Color(0x4DA855F7),
                            startAngle = 110f,
                            sweepAngle = 70f,
                            useCenter = false,
                            topLeft = Offset(inset, inset),
                            size = Size(size.width - inset * 2, size.height - inset * 2),
                            style = stroke
                        )
                    }
                    rotate(angle3) {
                        val inset = 40.dp.toPx()
                        drawArc(
                            color = Color(0xFFFFD700),
                            startAngle = 90f,
                            sweepAngle = 105f,
                            useCenter = false,
                            topLeft = Offset(inset, inset),
                            size = Size(size.width - inset * 2, size.height - inset * 2),
                            style = stroke
                        )
                        drawArc(
                            color = Color(0x4DFFD700),
                            startAngle = -30f,
                            sweepAngle = 60f,
                            useCenter = false,
                            topLeft = Offset(inset, inset),
                            size = Size(size.width - inset * 2, size.height - inset * 2),
                            style = stroke
                        )
                    }
                }
                Text("⚡", fontSize = (46 * pulse).sp)
            }
            Spacer(Modifier.height(26.dp))
            Text(
                text = "MCU TRACKER",
                color = Color.White,
                fontFamily = OrbitronFontFamily,
                fontSize = 18.sp,
                fontWeight = FontWeight.Black,
                letterSpacing = 5.sp
            )
        }
    }
}

/**
 * Exact 4-color Google "G" badge drawn on Canvas (zero external drawable needed).
 */
@Composable
fun GoogleGIcon(modifier: Modifier = Modifier.size(20.dp)) {
    Canvas(modifier = modifier) {
        val stroke = size.width * 0.19f
        val inset = stroke / 2f
        val arcSize = Size(size.width - stroke, size.height - stroke)
        val topLeft = Offset(inset, inset)
        drawArc(Color(0xFF4285F4), -12f, 62f, false, topLeft, arcSize, style = Stroke(stroke, cap = StrokeCap.Butt))
        drawArc(Color(0xFF34A853), 50f, 100f, false, topLeft, arcSize, style = Stroke(stroke, cap = StrokeCap.Butt))
        drawArc(Color(0xFFFBBC05), 150f, 60f, false, topLeft, arcSize, style = Stroke(stroke, cap = StrokeCap.Butt))
        drawArc(Color(0xFFEA4335), 210f, 110f, false, topLeft, arcSize, style = Stroke(stroke, cap = StrokeCap.Butt))
        drawLine(
            color = Color(0xFF4285F4),
            start = Offset(size.width * 0.50f, size.height * 0.50f),
            end = Offset(size.width * 0.96f, size.height * 0.50f),
            strokeWidth = stroke
        )
    }
}

@Composable
fun CountdownBanner(
    activeTimer: ReleaseTimer?,
    hideDefault: Boolean
) {
    if (activeTimer == null && hideDefault) return

    val targetIso = activeTimer?.targetDate?.ifBlank { AppConfig.DEFAULT_COUNTDOWN_ISO }
        ?: AppConfig.DEFAULT_COUNTDOWN_ISO
    val targetMillis = remember(targetIso) {
        runCatching { Instant.parse(targetIso).toEpochMilli() }.getOrDefault(0L)
    }

    val title = activeTimer?.title?.ifBlank { AppConfig.DEFAULT_COUNTDOWN_TITLE }
        ?: AppConfig.DEFAULT_COUNTDOWN_TITLE
    val kicker = activeTimer?.subtitle?.takeIf { it.isNotBlank() }?.uppercase()
        ?: if (activeTimer != null) "UPCOMING RELEASE" else AppConfig.DEFAULT_COUNTDOWN_KICKER
    val poster = AppConfig.safeUrl(activeTimer?.poster ?: AppConfig.DEFAULT_COUNTDOWN_POSTER)
    val baseDateLabel = remember(targetMillis) {
        if (targetMillis > 0L) istFormatter.format(Instant.ofEpochMilli(targetMillis)).uppercase() + " • INDIA TIME" else "TBA"
    }

    val context = LocalContext.current
    val posterRequest = remember(poster) {
        ImageRequest.Builder(context)
            .data(poster)
            .size(220, 320)
            .memoryCacheKey("countdown_$poster")
            .build()
    }

    Box(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(20.dp))
            .background(
                Brush.linearGradient(
                    listOf(Color(0xFF050A07), Color(0xFF102014), Color(0xFF030704))
                )
            )
            .border(1.dp, Color(0x5564FF96), RoundedCornerShape(20.dp))
            .padding(14.dp)
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            if (poster.isNotBlank()) {
                AsyncImage(
                    model = posterRequest,
                    contentDescription = title,
                    contentScale = ContentScale.Crop,
                    modifier = Modifier
                        .size(width = 80.dp, height = 114.dp)
                        .clip(RoundedCornerShape(12.dp))
                        .border(1.dp, Color(0x4496FFB4), RoundedCornerShape(12.dp))
                )
                Spacer(Modifier.width(14.dp))
            }
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = "⚠ $kicker",
                    color = Color(0xFF9DFFBD),
                    fontFamily = OrbitronFontFamily,
                    fontSize = 9.sp,
                    fontWeight = FontWeight.Bold,
                    letterSpacing = 1.sp,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Spacer(Modifier.height(4.dp))
                Text(
                    text = title.uppercase(),
                    color = Color(0xFFE4FFE9),
                    fontFamily = OrbitronFontFamily,
                    fontSize = 16.sp,
                    fontWeight = FontWeight.Black,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = "Live countdown to release. IST.",
                    color = Color(0xB3DCFFE6),
                    fontSize = 10.sp,
                    maxLines = 1
                )
                Spacer(Modifier.height(8.dp))
                // Isolated ticking scope so ONLY the 4 digits + date recompose every second (120fps friendly!)
                CountdownDigits(targetMillis = targetMillis, baseDateLabel = baseDateLabel)
            }
        }
    }
}

@Composable
private fun CountdownDigits(targetMillis: Long, baseDateLabel: String) {
    var now by remember { mutableLongStateOf(System.currentTimeMillis()) }
    LaunchedEffect(targetMillis) {
        while (true) {
            now = System.currentTimeMillis()
            delay(1000L)
        }
    }

    val diff = (targetMillis - now).coerceAtLeast(0L)
    val days = diff / 86_400_000L
    val hours = (diff % 86_400_000L) / 3_600_000L
    val minutes = (diff % 3_600_000L) / 60_000L
    val seconds = (diff % 60_000L) / 1_000L
    val dateLabel = if (targetMillis > 0L && diff == 0L) "🎉 RELEASED • $baseDateLabel" else baseDateLabel

    Column {
        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            CountdownDigitBox(days.toString().padStart(3, '0'), "DAYS")
            CountdownDigitBox(hours.toString().padStart(2, '0'), "HOURS")
            CountdownDigitBox(minutes.toString().padStart(2, '0'), "MINUTES")
            CountdownDigitBox(seconds.toString().padStart(2, '0'), "SECONDS")
        }
        Spacer(Modifier.height(7.dp))
        Text(
            text = dateLabel,
            color = Color(0xFF7DFFAB),
            fontFamily = OrbitronFontFamily,
            fontSize = 9.sp,
            fontWeight = FontWeight.Bold,
            letterSpacing = 0.7.sp
        )
    }
}

@Composable
private fun CountdownDigitBox(value: String, label: String) {
    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        modifier = Modifier
            .clip(RoundedCornerShape(8.dp))
            .background(Color(0x55000000))
            .border(1.dp, Color(0x3364FF96), RoundedCornerShape(8.dp))
            .padding(horizontal = 7.dp, vertical = 5.dp)
    ) {
        Text(
            value,
            color = Color(0xFFD9FFE3),
            fontFamily = OrbitronFontFamily,
            fontSize = 13.sp,
            fontWeight = FontWeight.Black
        )
        Text(
            label,
            color = Color(0x99DCFFE6),
            fontSize = 7.sp,
            fontWeight = FontWeight.Bold
        )
    }
}

@Composable
fun InitialAvatar(
    name: String,
    photoUrl: String = "",
    size: Int = 46,
    isCircle: Boolean = true
) {
    val palette = LocalHeroPalette.current
    val shape = if (isCircle) CircleShape else RoundedCornerShape(16.dp)
    val safePhoto = AppConfig.safeUrl(photoUrl)
    val context = LocalContext.current
    Box(
        contentAlignment = Alignment.Center,
        modifier = Modifier
            .size(size.dp)
            .clip(shape)
            .background(Brush.linearGradient(listOf(palette.accent, palette.secondary)))
    ) {
        if (safePhoto.isNotBlank()) {
            AsyncImage(
                model = remember(safePhoto, size) {
                    ImageRequest.Builder(context)
                        .data(safePhoto)
                        .size(size * 3)
                        .build()
                },
                contentDescription = name,
                contentScale = ContentScale.Crop,
                modifier = Modifier.fillMaxSize()
            )
        } else {
            Text(
                text = name.trim().firstOrNull()?.uppercase() ?: "G",
                color = Color.White,
                fontFamily = OrbitronFontFamily,
                fontWeight = FontWeight.Black,
                fontSize = (size * 0.42f).sp
            )
        }
    }
}

@Composable
fun McuProgressBar(
    percent: Int,
    label: String,
    valueText: String
) {
    val palette = LocalHeroPalette.current
    Column(modifier = Modifier.fillMaxWidth()) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Text(
                label,
                style = MaterialTheme.typography.labelMedium,
                color = palette.muted,
                fontWeight = FontWeight.Bold
            )
            Text(
                valueText,
                style = MaterialTheme.typography.labelMedium,
                color = palette.accent,
                fontWeight = FontWeight.ExtraBold
            )
        }
        Spacer(Modifier.height(6.dp))
        LinearProgressIndicator(
            progress = { (percent.coerceIn(0, 100)) / 100f },
            modifier = Modifier
                .fillMaxWidth()
                .height(11.dp)
                .clip(RoundedCornerShape(99.dp)),
            color = palette.accent,
            trackColor = palette.border.copy(alpha = 0.4f)
        )
    }
}

@Composable
fun StatTile(
    emoji: String,
    value: String,
    label: String,
    modifier: Modifier = Modifier
) {
    val palette = LocalHeroPalette.current
    Surface(
        modifier = modifier,
        shape = RoundedCornerShape(14.dp),
        color = palette.card2.copy(alpha = 0.85f),
        border = androidx.compose.foundation.BorderStroke(1.dp, palette.border.copy(alpha = 0.6f))
    ) {
        Column(
            modifier = Modifier.padding(vertical = 10.dp, horizontal = 6.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            if (emoji.isNotBlank()) {
                Text(emoji, fontSize = 14.sp)
            }
            Text(
                value,
                color = palette.accent2,
                fontFamily = OrbitronFontFamily,
                fontWeight = FontWeight.Black,
                fontSize = 17.sp
            )
            Text(
                label.uppercase(),
                color = palette.muted,
                fontSize = 8.sp,
                fontWeight = FontWeight.Bold,
                letterSpacing = 0.6.sp,
                maxLines = 1
            )
        }
    }
}

@Composable
fun StatusPill(text: String, containerColor: Color, contentColor: Color) {
    Box(
        modifier = Modifier
            .clip(RoundedCornerShape(99.dp))
            .background(containerColor)
            .padding(horizontal = 8.dp, vertical = 3.dp)
    ) {
        Text(
            text = text,
            color = contentColor,
            fontSize = 8.sp,
            fontWeight = FontWeight.ExtraBold,
            letterSpacing = 0.5.sp
        )
    }
}

@Composable
fun ClickableBadgeButton(
    text: String,
    active: Boolean,
    activeColor: Color = MaterialTheme.colorScheme.primary,
    onClick: () -> Unit
) {
    Box(
        contentAlignment = Alignment.Center,
        modifier = Modifier
            .size(34.dp)
            .clip(CircleShape)
            .background(if (active) activeColor.copy(alpha = 0.30f) else Color(0xB3000000))
            .border(1.dp, if (active) activeColor else Color(0x33FFFFFF), CircleShape)
            .clickable(onClick = onClick)
    ) {
        Text(text, fontSize = 14.sp)
    }
}
