package com.shashwat.mcutracker.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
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
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.CheckCircle
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.DeleteOutline
import androidx.compose.material.icons.outlined.Download
import androidx.compose.material.icons.outlined.ErrorOutline
import androidx.compose.material.icons.outlined.FolderOpen
import androidx.compose.material.icons.outlined.Refresh
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.shashwat.mcutracker.data.DownloadEntry
import com.shashwat.mcutracker.data.DownloadTracker
import com.shashwat.mcutracker.ui.components.StatusPill
import com.shashwat.mcutracker.ui.theme.LocalHeroPalette
import com.shashwat.mcutracker.ui.theme.OrbitronFontFamily
import kotlinx.coroutines.delay

/**
 * Native Android in-app Downloads Manager showing live progress bars, MB downloaded / total,
 * status badges, cancel/remove actions, and tap-to-open for completed files.
 */
@Composable
fun DownloadsScreen(
    onToast: (String) -> Unit,
    onActiveCountChanged: (Int) -> Unit = {}
) {
    val palette = LocalHeroPalette.current
    val context = LocalContext.current
    var downloads by remember { mutableStateOf<List<DownloadEntry>>(emptyList()) }
    var refreshKey by remember { mutableIntStateOf(0) }

    LaunchedEffect(refreshKey) {
        while (true) {
            val fresh = DownloadTracker.queryAll(context)
            downloads = fresh
            val activeCount = fresh.count { it.isActive }
            onActiveCountChanged(activeCount)
            delay(if (activeCount > 0) 800L else 2500L)
        }
    }

    val activeList = remember(downloads) { downloads.filter { it.isActive } }
    val completedList = remember(downloads) { downloads.filter { !it.isActive } }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(palette.bg)
    ) {
        // Header
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 14.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column {
                Text(
                    "⬇️ DOWNLOADS",
                    color = palette.text,
                    fontFamily = OrbitronFontFamily,
                    fontSize = 19.sp,
                    fontWeight = FontWeight.Black,
                    letterSpacing = 1.sp
                )
                Text(
                    "${activeList.size} active • ${completedList.size} saved",
                    color = palette.muted,
                    fontSize = 11.sp
                )
            }
            IconButton(onClick = { refreshKey++ }) {
                Icon(Icons.Outlined.Refresh, contentDescription = "Refresh", tint = palette.accent)
            }
        }

        if (downloads.isEmpty()) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(32.dp),
                contentAlignment = Alignment.Center
            ) {
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Icon(
                        Icons.Outlined.Download,
                        contentDescription = null,
                        tint = palette.accent.copy(alpha = 0.7f),
                        modifier = Modifier.size(64.dp)
                    )
                    Spacer(Modifier.height(14.dp))
                    Text(
                        "No Downloads Yet",
                        color = palette.text,
                        fontFamily = OrbitronFontFamily,
                        fontSize = 16.sp,
                        fontWeight = FontWeight.Bold
                    )
                    Spacer(Modifier.height(6.dp))
                    Text(
                        "Open any movie from Catalog and tap Download. Live progress and saved files will appear right here.",
                        color = palette.muted,
                        fontSize = 12.sp,
                        textAlign = TextAlign.Center,
                        lineHeight = 18.sp
                    )
                }
            }
        } else {
            LazyColumn(
                contentPadding = PaddingValues(horizontal = 14.dp, vertical = 8.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp),
                modifier = Modifier.fillMaxSize()
            ) {
                if (activeList.isNotEmpty()) {
                    item(key = "sec_active") {
                        Text(
                            "IN PROGRESS (${activeList.size})",
                            color = palette.accent2,
                            fontFamily = OrbitronFontFamily,
                            fontSize = 10.sp,
                            fontWeight = FontWeight.ExtraBold,
                            letterSpacing = 1.2.sp,
                            modifier = Modifier.padding(vertical = 4.dp)
                        )
                    }
                    items(activeList, key = { it.id }) { entry ->
                        DownloadCard(
                            entry = entry,
                            onOpen = {},
                            onRemove = {
                                DownloadTracker.remove(context, entry.id)
                                onToast("Cancelled ${entry.title}")
                                refreshKey++
                            }
                        )
                    }
                }

                if (completedList.isNotEmpty()) {
                    item(key = "sec_done") {
                        Text(
                            "HISTORY (${completedList.size})",
                            color = palette.muted,
                            fontFamily = OrbitronFontFamily,
                            fontSize = 10.sp,
                            fontWeight = FontWeight.ExtraBold,
                            letterSpacing = 1.2.sp,
                            modifier = Modifier.padding(top = 8.dp, bottom = 4.dp)
                        )
                    }
                    items(completedList, key = { it.id }) { entry ->
                        DownloadCard(
                            entry = entry,
                            onOpen = {
                                val opened = DownloadTracker.openFile(context, entry)
                                if (!opened) onToast("Could not open file. It may have been moved or deleted.")
                            },
                            onRemove = {
                                DownloadTracker.remove(context, entry.id)
                                onToast("Removed from downloads")
                                refreshKey++
                            }
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun DownloadCard(
    entry: DownloadEntry,
    onOpen: () -> Unit,
    onRemove: () -> Unit
) {
    val palette = LocalHeroPalette.current
    val (pillBg, pillFg) = when {
        entry.isCompleted -> Color(0x2610B981) to Color(0xFF34D399)
        entry.isFailed -> Color(0x26EF4444) to Color(0xFFF87171)
        else -> palette.glow to palette.accent2
    }

    Surface(
        onClick = { if (entry.isCompleted) onOpen() },
        shape = RoundedCornerShape(16.dp),
        color = palette.card,
        border = BorderStroke(1.dp, if (entry.isActive) palette.accent.copy(alpha = 0.6f) else palette.border),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(
                    imageVector = when {
                        entry.isCompleted -> Icons.Outlined.CheckCircle
                        entry.isFailed -> Icons.Outlined.ErrorOutline
                        else -> Icons.Outlined.Download
                    },
                    contentDescription = null,
                    tint = pillFg,
                    modifier = Modifier.size(22.dp)
                )
                Spacer(Modifier.width(10.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = entry.title,
                        color = palette.text,
                        fontFamily = OrbitronFontFamily,
                        fontSize = 12.sp,
                        fontWeight = FontWeight.Bold,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis
                    )
                    Spacer(Modifier.height(2.dp))
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        StatusPill(entry.statusLabel.uppercase(), pillBg, pillFg)
                        Text(entry.sizeText, color = palette.muted, fontSize = 10.sp)
                    }
                }
                IconButton(onClick = onRemove) {
                    Icon(
                        if (entry.isActive) Icons.Outlined.Close else Icons.Outlined.DeleteOutline,
                        contentDescription = if (entry.isActive) "Cancel" else "Remove",
                        tint = palette.muted
                    )
                }
            }

            if (entry.isActive) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text(
                        text = if (entry.bytesTotal > 0L) "${entry.progressPercent}%" else "Connecting…",
                        color = palette.accent,
                        fontFamily = OrbitronFontFamily,
                        fontSize = 11.sp,
                        fontWeight = FontWeight.Black
                    )
                    Text(entry.sizeText, color = palette.muted, fontSize = 10.sp)
                }
                if (entry.bytesTotal > 0L) {
                    LinearProgressIndicator(
                        progress = { entry.progressFraction },
                        color = palette.accent,
                        trackColor = palette.card2,
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(8.dp)
                            .clip(RoundedCornerShape(99.dp))
                    )
                } else {
                    LinearProgressIndicator(
                        color = palette.accent,
                        trackColor = palette.card2,
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(8.dp)
                            .clip(RoundedCornerShape(99.dp))
                    )
                }
            } else if (entry.isCompleted) {
                Button(
                    onClick = onOpen,
                    shape = RoundedCornerShape(10.dp),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = Color(0xFF10B981),
                        contentColor = Color.White
                    ),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Icon(Icons.Outlined.FolderOpen, null, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(6.dp))
                    Text("Open File", fontFamily = OrbitronFontFamily, fontSize = 11.sp, fontWeight = FontWeight.Bold)
                }
            }
        }
    }
}
