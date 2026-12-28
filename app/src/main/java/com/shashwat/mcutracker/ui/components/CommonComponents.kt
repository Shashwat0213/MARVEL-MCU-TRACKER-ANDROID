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
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.AsyncImage
import com.shashwat.mcutracker.data.AppConfig
import com.shashwat.mcutracker.data.ReleaseTimer
import kotlinx.coroutines.delay
import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Locale

private val istFormatter = DateTimeFormatter
    .ofPattern("d MMMM yyyy", Locale.ENGLISH)
    .withZone(ZoneId.of("Asia/Kolkata"))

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
    val pulse by transition.animateFloat(
        initialValue = 0.85f,
        targetValue = 1.15f,
        animationSpec = infiniteRepeatable(tween(900), RepeatMode.Reverse),
        label = "p"
    )

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Color(0xFF050810)),
        contentAlignment = Alignment.Center
    ) {
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Box(contentAlignment = Alignment.Center, modifier = Modifier.size(160.dp)) {
                Canvas(modifier = Modifier.fillMaxSize()) {
                    val stroke = Stroke(width = 5f, cap = StrokeCap.Round)
                    rotate(angle1) {
                        drawArc(Color(0xFF00E5FF), 0f, 120f, false, style = stroke)
                        drawArc(Color(0x5500E5FF), 180f, 90f, false, style = stroke)
                    }
                    rotate(angle2) {
                        drawArc(
                            color = Color(0xFFA855F7),
                            startAngle = 40f,
                            sweepAngle = 110f,
                            useCenter = false,
                            topLeft = androidx.compose.ui.geometry.Offset(28f, 28f),
                            size = androidx.compose.ui.geometry.Size(size.width - 56f, size.height - 56f),
                            style = stroke
                        )
                    }
                }
                Text("⚡", fontSize = (42 * pulse).sp)
            }
            Spacer(Modifier.height(20.dp))
            Text(
                text = "MCU TRACKER",
                color = Color.White,
                fontSize = 18.sp,
                fontWeight = FontWeight.Black,
                letterSpacing = 4.sp
            )
        }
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

    val title = activeTimer?.title?.ifBlank { AppConfig.DEFAULT_COUNTDOWN_TITLE }
        ?: AppConfig.DEFAULT_COUNTDOWN_TITLE
    val kicker = activeTimer?.subtitle?.takeIf { it.isNotBlank() }?.uppercase()
        ?: if (activeTimer != null) "UPCOMING RELEASE" else AppConfig.DEFAULT_COUNTDOWN_KICKER
    val poster = AppConfig.safeUrl(activeTimer?.poster ?: AppConfig.DEFAULT_COUNTDOWN_POSTER)
    val dateLabel = if (targetMillis > 0L) {
        val d = istFormatter.format(Instant.ofEpochMilli(targetMillis)).uppercase()
        if (diff == 0L) "🎉 RELEASED • $d • IST" else "$d • INDIA TIME"
    } else {
        "TBA"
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
                    model = poster,
                    contentDescription = title,
                    contentScale = ContentScale.Crop,
                    modifier = Modifier
                        .size(width = 76.dp, height = 108.dp)
                        .clip(RoundedCornerShape(12.dp))
                        .border(1.dp, Color(0x4496FFB4), RoundedCornerShape(12.dp))
                )
                Spacer(Modifier.width(14.dp))
            }
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = "⚠ $kicker",
                    color = Color(0xFF9DFFBD),
                    fontSize = 10.sp,
                    fontWeight = FontWeight.Bold,
                    letterSpacing = 1.sp,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Spacer(Modifier.height(4.dp))
                Text(
                    text = title.uppercase(),
                    color = Color(0xFFE4FFE9),
                    fontSize = 18.sp,
                    fontWeight = FontWeight.Black,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )
                Spacer(Modifier.height(10.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    CountdownDigitBox(days.toString().padStart(3, '0'), "DAYS")
                    CountdownDigitBox(hours.toString().padStart(2, '0'), "HRS")
                    CountdownDigitBox(minutes.toString().padStart(2, '0'), "MIN")
                    CountdownDigitBox(seconds.toString().padStart(2, '0'), "SEC")
                }
                Spacer(Modifier.height(8.dp))
                Text(
                    text = dateLabel,
                    color = Color(0xFF7DFFAB),
                    fontSize = 10.sp,
                    fontWeight = FontWeight.Bold,
                    letterSpacing = 0.8.sp
                )
            }
        }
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
            .padding(horizontal = 8.dp, vertical = 6.dp)
    ) {
        Text(value, color = Color(0xFFD9FFE3), fontSize = 14.sp, fontWeight = FontWeight.Black)
        Text(label, color = Color(0x99DCFFE6), fontSize = 8.sp, fontWeight = FontWeight.Bold)
    }
}

@Composable
fun InitialAvatar(
    name: String,
    photoUrl: String = "",
    size: Int = 46,
    isCircle: Boolean = true
) {
    val shape = if (isCircle) CircleShape else RoundedCornerShape(14.dp)
    val safePhoto = AppConfig.safeUrl(photoUrl)
    Box(
        contentAlignment = Alignment.Center,
        modifier = Modifier
            .size(size.dp)
            .clip(shape)
            .background(
                Brush.linearGradient(
                    listOf(MaterialTheme.colorScheme.primary, MaterialTheme.colorScheme.secondary)
                )
            )
    ) {
        if (safePhoto.isNotBlank()) {
            AsyncImage(
                model = safePhoto,
                contentDescription = name,
                contentScale = ContentScale.Crop,
                modifier = Modifier.fillMaxSize()
            )
        } else {
            Text(
                text = name.trim().firstOrNull()?.uppercase() ?: "G",
                color = MaterialTheme.colorScheme.onPrimary,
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
    Column(modifier = Modifier.fillMaxWidth()) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Text(
                label,
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                fontWeight = FontWeight.Bold
            )
            Text(
                valueText,
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.primary,
                fontWeight = FontWeight.ExtraBold
            )
        }
        Spacer(Modifier.height(6.dp))
        LinearProgressIndicator(
            progress = { (percent.coerceIn(0, 100)) / 100f },
            modifier = Modifier
                .fillMaxWidth()
                .height(10.dp)
                .clip(RoundedCornerShape(99.dp)),
            color = MaterialTheme.colorScheme.primary,
            trackColor = MaterialTheme.colorScheme.outline.copy(alpha = 0.35f)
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
    Surface(
        modifier = modifier,
        shape = RoundedCornerShape(14.dp),
        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.7f),
        border = androidx.compose.foundation.BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.5f))
    ) {
        Column(
            modifier = Modifier.padding(vertical = 10.dp, horizontal = 8.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            if (emoji.isNotBlank()) {
                Text(emoji, fontSize = 14.sp)
            }
            Text(
                value,
                color = MaterialTheme.colorScheme.primary,
                fontWeight = FontWeight.Black,
                fontSize = 18.sp
            )
            Text(
                label.uppercase(),
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                fontSize = 9.sp,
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
            fontSize = 9.sp,
            fontWeight = FontWeight.ExtraBold,
            letterSpacing = 0.6.sp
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
            .background(if (active) activeColor.copy(alpha = 0.25f) else Color(0xAA000000))
            .border(1.dp, if (active) activeColor else Color(0x55FFFFFF), CircleShape)
            .clickable(onClick = onClick)
    ) {
        Text(text, fontSize = 14.sp)
    }
}
