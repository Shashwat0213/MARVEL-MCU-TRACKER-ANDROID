package com.shashwat.mcutracker.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.CheckCircle
import androidx.compose.material.icons.outlined.SystemUpdate
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.shashwat.mcutracker.BuildConfig
import com.shashwat.mcutracker.data.AppDownloadStatus
import com.shashwat.mcutracker.data.AppDownloader
import com.shashwat.mcutracker.data.AppUpdateInfo
import com.shashwat.mcutracker.data.InstallResult
import com.shashwat.mcutracker.data.UpdateChecker
import com.shashwat.mcutracker.ui.theme.LocalHeroPalette
import com.shashwat.mcutracker.ui.theme.OrbitronFontFamily
import java.io.File

/**
 * In-app "Update Now" dialog matching MCU Tracker's Orbitron & hero theme styling.
 * Downloads the APK using the high-speed AppDownloader and launches Android's native installer.
 */
@Composable
fun UpdateAvailableDialog(
    update: AppUpdateInfo,
    onToast: (String) -> Unit,
    onDismiss: () -> Unit
) {
    val palette = LocalHeroPalette.current
    val context = LocalContext.current
    val tasks by AppDownloader.tasks.collectAsState()
    val metrics by AppDownloader.metrics.collectAsState()

    var activeTaskId by remember { mutableStateOf<String?>(null) }
    var autoInstallLaunched by remember { mutableStateOf(false) }

    val task = remember(tasks, activeTaskId, update.apkUrl) {
        tasks.firstOrNull { it.id == activeTaskId }
            ?: tasks.firstOrNull { it.isAppUpdate && it.url == update.apkUrl && !it.isFailed }
    }
    val metric = task?.let { metrics[it.id] }

    // Auto-launch Android package installer once the update APK finishes downloading
    LaunchedEffect(task?.status) {
        if (task?.status == AppDownloadStatus.COMPLETED && !autoInstallLaunched && activeTaskId != null) {
            autoInstallLaunched = true
            when (UpdateChecker.installApk(context, File(task.savePath))) {
                InstallResult.STARTED -> onToast("Opening installer for v${update.versionName}…")
                InstallResult.NEEDS_PERMISSION -> onToast("Allow 'Install unknown apps' for MCU Tracker, then tap Install Now.")
                InstallResult.FAILED -> onToast("Could not open update APK. Check Downloads tab.")
            }
        }
    }

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Surface(
            shape = RoundedCornerShape(22.dp),
            color = palette.card,
            border = BorderStroke(1.dp, palette.accent.copy(alpha = 0.7f)),
            modifier = Modifier
                .fillMaxWidth(0.9f)
                .padding(16.dp)
        ) {
            Column(
                modifier = Modifier.padding(20.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(
                        imageVector = if (task?.isCompleted == true) Icons.Outlined.CheckCircle else Icons.Outlined.SystemUpdate,
                        contentDescription = null,
                        tint = if (task?.isCompleted == true) Color(0xFF34D399) else palette.accent,
                        modifier = Modifier.size(30.dp)
                    )
                    Spacer(Modifier.width(12.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            "UPDATE AVAILABLE",
                            color = palette.accent2,
                            fontFamily = OrbitronFontFamily,
                            fontSize = 11.sp,
                            fontWeight = FontWeight.ExtraBold,
                            letterSpacing = 1.2.sp
                        )
                        Text(
                            "v${BuildConfig.VERSION_NAME} → v${update.versionName}",
                            color = palette.text,
                            fontFamily = OrbitronFontFamily,
                            fontSize = 16.sp,
                            fontWeight = FontWeight.Black
                        )
                    }
                }

                // Release notes box
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(max = 180.dp)
                        .clip(RoundedCornerShape(12.dp))
                        .background(palette.card2)
                        .verticalScroll(rememberScrollState())
                        .padding(12.dp)
                ) {
                    Text(
                        text = update.changelog,
                        color = palette.text,
                        fontSize = 12.sp,
                        lineHeight = 18.sp
                    )
                }

                // Live download progress bar when downloading
                if (task != null && (task.isActive || task.isPaused)) {
                    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            val label = buildString {
                                if (task.isPaused) append("Paused")
                                else if (task.totalBytes > 0L) append("${task.progressPercent}%")
                                else append("Connecting…")
                                if (!metric?.speedText.isNullOrBlank() && task.isActive) {
                                    append(" • ${metric!!.speedText}")
                                }
                            }
                            Text(
                                label,
                                color = palette.accent,
                                fontFamily = OrbitronFontFamily,
                                fontSize = 11.sp,
                                fontWeight = FontWeight.Bold
                            )
                            Text(task.sizeText, color = palette.muted, fontSize = 10.sp)
                        }
                        if (task.totalBytes > 0L) {
                            LinearProgressIndicator(
                                progress = { task.progressFraction },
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
                    }
                }

                // Action buttons
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    OutlinedButton(
                        onClick = onDismiss,
                        shape = RoundedCornerShape(12.dp),
                        border = BorderStroke(1.dp, palette.border),
                        modifier = Modifier.weight(1f)
                    ) {
                        Text(
                            if (task?.isActive == true) "Hide" else "Later",
                            color = palette.text,
                            fontFamily = OrbitronFontFamily,
                            fontSize = 11.sp,
                            fontWeight = FontWeight.Bold
                        )
                    }

                    when {
                        task?.isCompleted == true -> {
                            Button(
                                onClick = {
                                    when (UpdateChecker.installApk(context, File(task.savePath))) {
                                        InstallResult.STARTED -> onToast("Opening installer…")
                                        InstallResult.NEEDS_PERMISSION -> onToast("Allow 'Install unknown apps', then tap Install Now again.")
                                        InstallResult.FAILED -> onToast("APK file missing. Tap Update Now to re-download.")
                                    }
                                },
                                colors = ButtonDefaults.buttonColors(
                                    containerColor = Color(0xFF10B981),
                                    contentColor = Color.White
                                ),
                                shape = RoundedCornerShape(12.dp),
                                modifier = Modifier.weight(1.3f)
                            ) {
                                Text("Install Now", fontFamily = OrbitronFontFamily, fontSize = 11.sp, fontWeight = FontWeight.Black)
                            }
                        }
                        task?.isActive == true -> {
                            Button(
                                onClick = { AppDownloader.pause(context, task.id) },
                                colors = ButtonDefaults.buttonColors(
                                    containerColor = Color(0xFFF59E0B),
                                    contentColor = Color(0xFF0B0E14)
                                ),
                                shape = RoundedCornerShape(12.dp),
                                modifier = Modifier.weight(1.3f)
                            ) {
                                Text("Pause", fontFamily = OrbitronFontFamily, fontSize = 11.sp, fontWeight = FontWeight.Black)
                            }
                        }
                        task?.isPaused == true -> {
                            Button(
                                onClick = {
                                    activeTaskId = task.id
                                    AppDownloader.resume(context, task.id)
                                },
                                colors = ButtonDefaults.buttonColors(
                                    containerColor = palette.accent,
                                    contentColor = Color(0xFF05070D)
                                ),
                                shape = RoundedCornerShape(12.dp),
                                modifier = Modifier.weight(1.3f)
                            ) {
                                Text("Resume", fontFamily = OrbitronFontFamily, fontSize = 11.sp, fontWeight = FontWeight.Black)
                            }
                        }
                        else -> {
                            Button(
                                onClick = {
                                    autoInstallLaunched = false
                                    val started = AppDownloader.enqueue(
                                        context = context,
                                        url = update.apkUrl,
                                        title = "MCU Tracker v${update.versionName}.apk",
                                        mimeType = "application/vnd.android.package-archive",
                                        isAppUpdate = true
                                    )
                                    if (started != null) {
                                        activeTaskId = started.id
                                        onToast("Downloading update v${update.versionName}…")
                                    } else {
                                        onToast("Could not start update download.")
                                    }
                                },
                                colors = ButtonDefaults.buttonColors(
                                    containerColor = Color(0xFF10B981),
                                    contentColor = Color.White
                                ),
                                shape = RoundedCornerShape(12.dp),
                                modifier = Modifier.weight(1.3f)
                            ) {
                                Text("Update Now", fontFamily = OrbitronFontFamily, fontSize = 11.sp, fontWeight = FontWeight.Black)
                            }
                        }
                    }
                }
            }
        }
    }
}
