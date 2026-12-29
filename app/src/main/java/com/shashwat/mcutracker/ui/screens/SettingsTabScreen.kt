package com.shashwat.mcutracker.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.Login
import androidx.compose.material.icons.automirrored.outlined.Logout
import androidx.compose.material.icons.outlined.AdminPanelSettings
import androidx.compose.material.icons.outlined.CloudSync
import androidx.compose.material.icons.outlined.DeleteOutline
import androidx.compose.material.icons.outlined.DeleteSweep
import androidx.compose.material.icons.outlined.Feedback
import androidx.compose.material.icons.outlined.Share
import androidx.compose.material.icons.outlined.SystemUpdate
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import kotlinx.coroutines.launch
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.shashwat.mcutracker.BuildConfig
import com.shashwat.mcutracker.data.HeroThemeKey
import com.shashwat.mcutracker.ui.components.InitialAvatar
import com.shashwat.mcutracker.ui.components.StatusPill
import com.shashwat.mcutracker.ui.state.MainUiState
import com.shashwat.mcutracker.ui.theme.LocalHeroPalette
import com.shashwat.mcutracker.ui.theme.OrbitronFontFamily
import com.shashwat.mcutracker.ui.theme.heroPalette

/**
 * Dedicated native Settings bottom-tab screen matching website Orbitron font & hero colors.
 */
@Composable
fun SettingsTabScreen(
    state: MainUiState,
    cacheSizeText: String,
    onToggleNotifications: (Boolean) -> Unit,
    onRequestNotificationPermission: () -> Unit,
    onToggleSound: () -> Unit,
    onToggleLightMode: () -> Unit,
    onSelectTheme: (HeroThemeKey) -> Unit,
    onSyncNow: () -> Unit,
    onOpenFeedback: () -> Unit,
    onResetTracker: () -> Unit,
    onClearCache: () -> Unit,
    onOpenAdmin: () -> Unit,
    onOpenLogin: () -> Unit,
    onLogout: () -> Unit,
    checkingUpdate: Boolean = false,
    onCheckUpdates: () -> Unit = {}
) {
    val palette = LocalHeroPalette.current

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .background(palette.bg),
        contentPadding = PaddingValues(14.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item(key = "title") {
            Text(
                "⚙️ SETTINGS",
                color = palette.text,
                fontFamily = OrbitronFontFamily,
                fontSize = 19.sp,
                fontWeight = FontWeight.Black,
                letterSpacing = 1.sp,
                modifier = Modifier.padding(vertical = 4.dp)
            )
        }

        // Account Card
        item(key = "account") {
            Surface(
                shape = RoundedCornerShape(20.dp),
                color = palette.card,
                border = BorderStroke(1.dp, palette.border)
            ) {
                Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        InitialAvatar(
                            name = state.shownName,
                            photoUrl = state.session?.photoUrl.orEmpty(),
                            size = 56
                        )
                        Spacer(Modifier.width(12.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                state.shownName,
                                color = palette.text,
                                fontFamily = OrbitronFontFamily,
                                fontSize = 15.sp,
                                fontWeight = FontWeight.Black
                            )
                            Text(
                                state.session?.email ?: "Guest mode (local storage)",
                                color = palette.muted,
                                fontSize = 11.sp
                            )
                            Spacer(Modifier.height(4.dp))
                            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                val isErr = state.syncStatus.contains("error", ignoreCase = true) ||
                                    state.syncStatus.contains("failed", ignoreCase = true)
                                StatusPill(
                                    state.syncStatus.uppercase(),
                                    if (isErr) Color(0x33EF4444) else palette.glow,
                                    if (isErr) Color(0xFFFCA5A5) else palette.accent2
                                )
                                if (state.isAdmin) {
                                    StatusPill("ADMIN", Color(0x33F59E0B), Color(0xFFFBBF24))
                                }
                            }
                            if (state.syncErrorDetail.isNotBlank()) {
                                Spacer(Modifier.height(4.dp))
                                Text(
                                    state.syncErrorDetail,
                                    color = Color(0xFFFCA5A5),
                                    fontSize = 9.sp,
                                    lineHeight = 12.sp
                                )
                            }
                        }
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        if (state.session != null) {
                            OutlinedButton(
                                onClick = onSyncNow,
                                shape = RoundedCornerShape(10.dp),
                                border = BorderStroke(1.dp, palette.border),
                                modifier = Modifier.weight(1f)
                            ) {
                                Icon(Icons.Outlined.CloudSync, null, tint = palette.accent)
                                Spacer(Modifier.width(6.dp))
                                Text("Sync", color = palette.text, fontSize = 11.sp, fontWeight = FontWeight.Bold)
                            }
                            Button(
                                onClick = onLogout,
                                colors = ButtonDefaults.buttonColors(containerColor = Color(0xFFFF3D00), contentColor = Color.White),
                                shape = RoundedCornerShape(10.dp),
                                modifier = Modifier.weight(1f)
                            ) {
                                Icon(Icons.AutoMirrored.Outlined.Logout, null)
                                Spacer(Modifier.width(6.dp))
                                Text("Logout", fontSize = 11.sp, fontWeight = FontWeight.Bold)
                            }
                        } else {
                            Button(
                                onClick = onOpenLogin,
                                colors = ButtonDefaults.buttonColors(containerColor = palette.accent, contentColor = Color(0xFF05070D)),
                                shape = RoundedCornerShape(10.dp),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Icon(Icons.AutoMirrored.Outlined.Login, null)
                                Spacer(Modifier.width(6.dp))
                                Text("Sign In / Sync Account", fontWeight = FontWeight.ExtraBold)
                            }
                        }
                    }
                }
            }
        }

        // Admin Control Center
        if (state.isAdmin) {
            item(key = "admin") {
                Button(
                    onClick = onOpenAdmin,
                    shape = RoundedCornerShape(14.dp),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = Color(0xFFF59E0B),
                        contentColor = Color(0xFF0B0E14)
                    ),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(50.dp)
                ) {
                    Icon(Icons.Outlined.AdminPanelSettings, null)
                    Spacer(Modifier.width(8.dp))
                    Text("Open Master Admin", fontFamily = OrbitronFontFamily, fontWeight = FontWeight.Black, fontSize = 13.sp)
                }
            }
        }

        // Preferences
        item(key = "prefs") {
            Surface(
                shape = RoundedCornerShape(18.dp),
                color = palette.card,
                border = BorderStroke(1.dp, palette.border)
            ) {
                Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    Text(
                        "PREFERENCES",
                        color = palette.accent2,
                        fontFamily = OrbitronFontFamily,
                        fontSize = 10.sp,
                        fontWeight = FontWeight.ExtraBold,
                        letterSpacing = 1.2.sp
                    )
                    TabSettingToggle(
                        title = "Notifications",
                        subtitle = "New movie alerts, timer updates & downloads",
                        checked = state.notificationsEnabled,
                        onCheckedChange = { enable ->
                            onToggleNotifications(enable)
                            if (enable) onRequestNotificationPermission()
                        }
                    )
                    TabSettingToggle(
                        title = "Sound Effects",
                        subtitle = "Subtle UI click & success tones",
                        checked = state.soundEnabled,
                        onCheckedChange = { onToggleSound() }
                    )
                    TabSettingToggle(
                        title = "Light Mode",
                        subtitle = "Bright background keeping your hero color",
                        checked = state.lightMode,
                        onCheckedChange = { onToggleLightMode() }
                    )
                    HorizontalDivider(color = palette.border.copy(alpha = 0.4f))
                    val settingsContext = androidx.compose.ui.platform.LocalContext.current
                    val localStore = androidx.compose.runtime.remember(settingsContext) {
                        com.shashwat.mcutracker.data.LocalStore(settingsContext)
                    }
                    var selectedSaveLoc by androidx.compose.runtime.remember {
                        androidx.compose.runtime.mutableStateOf(localStore.downloadSaveLocation)
                    }
                    Text("Download Location", color = palette.text, fontWeight = FontWeight.Bold, fontSize = 12.sp)
                    Text(selectedSaveLoc.desc, color = palette.muted, fontSize = 10.sp)
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        com.shashwat.mcutracker.data.DownloadSaveLocation.entries.forEach { loc ->
                            val active = loc == selectedSaveLoc
                            Surface(
                                onClick = {
                                    selectedSaveLoc = loc
                                    localStore.downloadSaveLocation = loc
                                },
                                shape = RoundedCornerShape(10.dp),
                                color = if (active) palette.glow else palette.card2,
                                border = BorderStroke(if (active) 1.5.dp else 1.dp, if (active) palette.accent else palette.border),
                                modifier = Modifier.weight(1f)
                            ) {
                                Text(
                                    loc.label,
                                    color = if (active) palette.accent2 else palette.text,
                                    fontSize = 10.sp,
                                    fontWeight = FontWeight.Bold,
                                    textAlign = TextAlign.Center,
                                    modifier = Modifier.padding(horizontal = 6.dp, vertical = 8.dp)
                                )
                            }
                        }
                    }
                    HorizontalDivider(color = palette.border.copy(alpha = 0.4f))
                    Text("Hero Theme", color = palette.text, fontWeight = FontWeight.Bold, fontSize = 12.sp)
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(7.dp)) {
                        items(HeroThemeKey.entries, key = { it.name }) { theme ->
                            val selected = theme == state.heroTheme
                            val p = heroPalette(theme, state.lightMode)
                            Surface(
                                onClick = { onSelectTheme(theme) },
                                shape = RoundedCornerShape(10.dp),
                                color = if (selected) p.glow else palette.card2,
                                border = BorderStroke(if (selected) 1.5.dp else 1.dp, if (selected) p.accent else palette.border)
                            ) {
                                Text(
                                    "${theme.emoji} ${theme.displayName}",
                                    color = if (selected) p.accent2 else palette.text,
                                    fontSize = 10.sp,
                                    fontWeight = FontWeight.Bold,
                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 7.dp)
                                )
                            }
                        }
                    }
                }
            }
        }

        // Actions
        item(key = "actions") {
            Surface(
                shape = RoundedCornerShape(18.dp),
                color = palette.card,
                border = BorderStroke(1.dp, palette.border)
            ) {
                Column {
                    SettingsActionRow(
                        icon = Icons.Outlined.SystemUpdate,
                        title = if (checkingUpdate) "Checking for Updates…" else "Check for Updates",
                        subtitle = "Current version: v${BuildConfig.VERSION_NAME} • Tap to check latest release",
                        tint = palette.accent,
                        onClick = { if (!checkingUpdate) onCheckUpdates() }
                    )
                    HorizontalDivider(color = palette.border.copy(alpha = 0.35f))
                    val shareAppCtx = androidx.compose.ui.platform.LocalContext.current
                    SettingsActionRow(
                        icon = Icons.Outlined.Share,
                        title = "Share App Download Link",
                        subtitle = "Shares branded preview link for Android APK & Website",
                        tint = Color(0xFF10B981),
                        onClick = {
                            val msg = "⚡ Marvel MCU Tracker — Track every MCU movie, series & special in story order with real-time cloud sync!\n\n" +
                                "🤖 Download Android App (v${BuildConfig.VERSION_NAME}):\nhttps://shashwat0213.github.io/MARVEL-MCU-TRACKER/download.html\n\n" +
                                "🌐 Open Website:\nhttps://shashwat0213.github.io/MARVEL-MCU-TRACKER/"
                            runCatching {
                                val send = android.content.Intent(android.content.Intent.ACTION_SEND).apply {
                                    type = "text/plain"
                                    putExtra(android.content.Intent.EXTRA_TEXT, msg)
                                }
                                shareAppCtx.startActivity(android.content.Intent.createChooser(send, "Share MCU Tracker"))
                            }
                        }
                    )
                    HorizontalDivider(color = palette.border.copy(alpha = 0.35f))
                    SettingsActionRow(
                        icon = Icons.Outlined.Feedback,
                        title = "Send Feedback",
                        subtitle = "Request movies or report bugs",
                        onClick = onOpenFeedback
                    )
                    HorizontalDivider(color = palette.border.copy(alpha = 0.35f))
                    SettingsActionRow(
                        icon = Icons.Outlined.DeleteOutline,
                        title = "Clear Cache",
                        subtitle = "Cached posters & web data: $cacheSizeText",
                        onClick = onClearCache
                    )
                    HorizontalDivider(color = palette.border.copy(alpha = 0.35f))
                    val actionsContext = androidx.compose.ui.platform.LocalContext.current
                    val storageScope = androidx.compose.runtime.rememberCoroutineScope()
                    var appMovieBytes by remember { mutableLongStateOf(0L) }
                    var orphanBytesInSettings by remember { mutableLongStateOf(0L) }
                    var cleaningStorage by remember { mutableStateOf(false) }
                    androidx.compose.runtime.LaunchedEffect(Unit) {
                        appMovieBytes = kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.IO) {
                            com.shashwat.mcutracker.data.AppDownloader.getAppDownloadsDirSizeBytes(actionsContext)
                        }
                        orphanBytesInSettings = kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.IO) {
                            com.shashwat.mcutracker.data.AppDownloader.getOrphanedFilesInfo(actionsContext).second
                        }
                    }
                    SettingsActionRow(
                        icon = Icons.Outlined.DeleteOutline,
                        title = if (cleaningStorage) "Cleaning App Storage…" else "Clean Unused App Downloads",
                        subtitle = "Private movie data: ${com.shashwat.mcutracker.data.formatBytes(appMovieBytes)} • Unused leftover: ${com.shashwat.mcutracker.data.formatBytes(orphanBytesInSettings)}",
                        onClick = {
                            if (!cleaningStorage) {
                                cleaningStorage = true
                                storageScope.launch {
                                    val freed = com.shashwat.mcutracker.data.AppDownloader.cleanOrphanedFiles(actionsContext)
                                    appMovieBytes = kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.IO) {
                                        com.shashwat.mcutracker.data.AppDownloader.getAppDownloadsDirSizeBytes(actionsContext)
                                    }
                                    orphanBytesInSettings = 0L
                                    cleaningStorage = false
                                    android.widget.Toast.makeText(
                                        actionsContext,
                                        if (freed > 0L) "Freed ${com.shashwat.mcutracker.data.formatBytes(freed)} from app storage!"
                                        else "No unused leftover files found.",
                                        android.widget.Toast.LENGTH_SHORT
                                    ).show()
                                }
                            }
                        }
                    )
                    HorizontalDivider(color = palette.border.copy(alpha = 0.35f))
                    SettingsActionRow(
                        icon = Icons.Outlined.DeleteSweep,
                        title = "Reset Tracker",
                        subtitle = "Clear watched, favorites & dropped marks",
                        tint = Color(0xFFFF3D00),
                        onClick = onResetTracker
                    )
                }
            }
        }

        // Version Footer
        item(key = "version") {
            Text(
                "MCU Tracker v${BuildConfig.VERSION_NAME} (${BuildConfig.VERSION_CODE})\nPowered by Shashwat",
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

@Composable
private fun TabSettingToggle(
    title: String,
    subtitle: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit
) {
    val palette = LocalHeroPalette.current
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Column(modifier = Modifier.weight(1f).padding(end = 8.dp)) {
            Text(title, color = palette.text, fontWeight = FontWeight.Bold, fontSize = 13.sp)
            Text(subtitle, color = palette.muted, fontSize = 10.sp)
        }
        Switch(checked = checked, onCheckedChange = onCheckedChange)
    }
}

@Composable
private fun SettingsActionRow(
    icon: ImageVector,
    title: String,
    subtitle: String,
    tint: Color = LocalHeroPalette.current.text,
    onClick: () -> Unit
) {
    val palette = LocalHeroPalette.current
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .padding(horizontal = 16.dp, vertical = 14.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Icon(icon, null, tint = tint)
        Spacer(Modifier.width(12.dp))
        Column(modifier = Modifier.weight(1f)) {
            Text(title, color = tint, fontWeight = FontWeight.Bold, fontSize = 13.sp)
            Text(subtitle, color = palette.muted, fontSize = 10.sp)
        }
    }
}
