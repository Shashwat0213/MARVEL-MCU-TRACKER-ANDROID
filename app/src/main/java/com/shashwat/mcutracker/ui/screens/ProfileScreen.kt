package com.shashwat.mcutracker.ui.screens

import androidx.compose.foundation.BorderStroke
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
import androidx.compose.material.icons.outlined.DarkMode
import androidx.compose.material.icons.outlined.DeleteSweep
import androidx.compose.material.icons.outlined.Edit
import androidx.compose.material.icons.outlined.Feedback
import androidx.compose.material.icons.outlined.LightMode
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.shashwat.mcutracker.data.HeroThemeKey
import com.shashwat.mcutracker.ui.components.InitialAvatar
import com.shashwat.mcutracker.ui.components.StatTile
import com.shashwat.mcutracker.ui.components.StatusPill
import com.shashwat.mcutracker.ui.state.MainUiState
import com.shashwat.mcutracker.ui.theme.heroPalette

@Composable
fun ProfileScreen(
    state: MainUiState,
    onSaveDisplayName: (String) -> Unit,
    onSelectTheme: (HeroThemeKey) -> Unit,
    onToggleLightMode: () -> Unit,
    onSyncNow: () -> Unit,
    onResetTracker: () -> Unit,
    onSubmitFeedback: (String, () -> Unit) -> Unit,
    onOpenAdmin: () -> Unit,
    onOpenSignIn: () -> Unit,
    onSignOut: () -> Unit
) {
    var showRenameDialog by remember { mutableStateOf(false) }
    var showResetDialog by remember { mutableStateOf(false) }
    var showFeedbackDialog by remember { mutableStateOf(false) }

    if (showRenameDialog) {
        var nameInput by remember(state.shownName) { mutableStateOf(state.shownName) }
        AlertDialog(
            onDismissRequest = { showRenameDialog = false },
            title = { Text("Edit Display Name") },
            text = {
                OutlinedTextField(
                    value = nameInput,
                    onValueChange = { nameInput = it.take(24) },
                    label = { Text("Display Name") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
            },
            confirmButton = {
                Button(onClick = {
                    onSaveDisplayName(nameInput)
                    showRenameDialog = false
                }) { Text("Save") }
            },
            dismissButton = {
                TextButton(onClick = { showRenameDialog = false }) { Text("Cancel") }
            }
        )
    }

    if (showResetDialog) {
        AlertDialog(
            onDismissRequest = { showResetDialog = false },
            title = { Text("Reset Tracker?") },
            text = { Text("This clears all watched, favorite, and dropped statuses on this device${if (state.session != null) " and your cloud account" else ""}.") },
            confirmButton = {
                Button(
                    onClick = {
                        onResetTracker()
                        showResetDialog = false
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.error)
                ) { Text("Reset") }
            },
            dismissButton = {
                TextButton(onClick = { showResetDialog = false }) { Text("Cancel") }
            }
        )
    }

    if (showFeedbackDialog) {
        var msg by remember { mutableStateOf("") }
        var sending by remember { mutableStateOf(false) }
        AlertDialog(
            onDismissRequest = { if (!sending) showFeedbackDialog = false },
            title = { Text("Send Feedback") },
            text = {
                OutlinedTextField(
                    value = msg,
                    onValueChange = { msg = it.take(2000) },
                    label = { Text("Bug report, movie request or idea…") },
                    minLines = 3,
                    maxLines = 6,
                    modifier = Modifier.fillMaxWidth()
                )
            },
            confirmButton = {
                Button(
                    enabled = msg.isNotBlank() && !sending,
                    onClick = {
                        sending = true
                        onSubmitFeedback(msg) {
                            sending = false
                            showFeedbackDialog = false
                        }
                    }
                ) { Text(if (sending) "Sending…" else "Send") }
            },
            dismissButton = {
                TextButton(enabled = !sending, onClick = { showFeedbackDialog = false }) { Text("Cancel") }
            }
        )
    }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        // Identity card
        item {
            Surface(
                shape = RoundedCornerShape(22.dp),
                color = MaterialTheme.colorScheme.surface,
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.5f))
            ) {
                Column(modifier = Modifier.padding(18.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        InitialAvatar(
                            name = state.shownName,
                            photoUrl = state.session?.photoUrl.orEmpty(),
                            size = 62
                        )
                        Spacer(Modifier.width(14.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text(state.shownName, fontSize = 20.sp, fontWeight = FontWeight.Black)
                            Text(
                                state.session?.email ?: "Guest Mode (Local Storage)",
                                fontSize = 12.sp,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            Spacer(Modifier.height(6.dp))
                            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                StatusPill(
                                    text = if (state.session != null) state.syncStatus.uppercase() else "LOCAL ONLY",
                                    containerColor = MaterialTheme.colorScheme.primary.copy(alpha = 0.16f),
                                    contentColor = MaterialTheme.colorScheme.primary
                                )
                                if (state.isAdmin) {
                                    StatusPill(
                                        text = "ADMIN",
                                        containerColor = Color(0x33F59E0B),
                                        contentColor = Color(0xFFFBBF24)
                                    )
                                }
                            }
                        }
                    }

                    Spacer(Modifier.height(14.dp))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        StatTile("", state.watchedCount.toString(), "Watched", Modifier.weight(1f))
                        StatTile("", state.favoriteCount.toString(), "Favorites", Modifier.weight(1f))
                        StatTile("", state.droppedCount.toString(), "Dropped", Modifier.weight(1f))
                    }

                    Spacer(Modifier.height(12.dp))
                    OutlinedButton(
                        onClick = { showRenameDialog = true },
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Icon(Icons.Outlined.Edit, null)
                        Spacer(Modifier.width(8.dp))
                        Text("Edit Display Name")
                    }
                }
            }
        }

        // Admin Control Center button (Admin only)
        if (state.isAdmin) {
            item {
                Button(
                    onClick = onOpenAdmin,
                    shape = RoundedCornerShape(16.dp),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = Color(0xFFF59E0B),
                        contentColor = Color(0xFF0B0E14)
                    ),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(54.dp)
                ) {
                    Icon(Icons.Outlined.AdminPanelSettings, null)
                    Spacer(Modifier.width(8.dp))
                    Text("Open Admin Control Center", fontWeight = FontWeight.Black, fontSize = 15.sp)
                }
            }
        }

        // Appearance card
        item {
            Surface(
                shape = RoundedCornerShape(20.dp),
                color = MaterialTheme.colorScheme.surface,
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.5f))
            ) {
                Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    Text(
                        "APPEARANCE",
                        fontSize = 11.sp,
                        fontWeight = FontWeight.ExtraBold,
                        letterSpacing = 1.sp,
                        color = MaterialTheme.colorScheme.primary
                    )
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(
                                if (state.lightMode) Icons.Outlined.LightMode else Icons.Outlined.DarkMode,
                                null,
                                tint = MaterialTheme.colorScheme.primary
                            )
                            Spacer(Modifier.width(10.dp))
                            Column {
                                Text("Light Mode", fontWeight = FontWeight.Bold, fontSize = 14.sp)
                                Text(
                                    if (state.lightMode) "Bright UI with hero accents" else "Dark cinematic UI",
                                    fontSize = 11.sp,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                        Switch(checked = state.lightMode, onCheckedChange = { onToggleLightMode() })
                    }
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        items(HeroThemeKey.entries) { theme ->
                            val selected = theme == state.heroTheme
                            val p = heroPalette(theme)
                            Surface(
                                onClick = { onSelectTheme(theme) },
                                shape = RoundedCornerShape(12.dp),
                                color = if (selected) p.primary.copy(alpha = 0.22f) else MaterialTheme.colorScheme.surfaceVariant,
                                border = BorderStroke(
                                    if (selected) 2.dp else 1.dp,
                                    if (selected) p.primary else Color.Transparent
                                )
                            ) {
                                Text(
                                    "${theme.emoji} ${theme.displayName}",
                                    fontWeight = FontWeight.Bold,
                                    fontSize = 12.sp,
                                    color = if (selected) p.primary else MaterialTheme.colorScheme.onSurface,
                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp)
                                )
                            }
                        }
                    }
                }
            }
        }

        // Actions card
        item {
            Surface(
                shape = RoundedCornerShape(20.dp),
                color = MaterialTheme.colorScheme.surface,
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.5f))
            ) {
                Column {
                    if (state.session != null) {
                        ProfileActionRow(
                            icon = Icons.Outlined.CloudSync,
                            title = "Sync Cloud Now",
                            subtitle = "Status: ${state.syncStatus}",
                            onClick = onSyncNow
                        )
                        HorizontalDivider(color = MaterialTheme.colorScheme.outline.copy(alpha = 0.3f))
                    }
                    ProfileActionRow(
                        icon = Icons.Outlined.Feedback,
                        title = "Send Feedback",
                        subtitle = "Suggest movies, report bugs or timers",
                        onClick = { showFeedbackDialog = true }
                    )
                    HorizontalDivider(color = MaterialTheme.colorScheme.outline.copy(alpha = 0.3f))
                    ProfileActionRow(
                        icon = Icons.Outlined.DeleteSweep,
                        title = "Reset Tracker",
                        subtitle = "Clear watched, favorite & dropped marks",
                        tint = MaterialTheme.colorScheme.error,
                        onClick = { showResetDialog = true }
                    )
                    HorizontalDivider(color = MaterialTheme.colorScheme.outline.copy(alpha = 0.3f))
                    if (state.session != null) {
                        ProfileActionRow(
                            icon = Icons.AutoMirrored.Outlined.Logout,
                            title = "Sign Out",
                            subtitle = "Switch account or continue as guest",
                            tint = MaterialTheme.colorScheme.error,
                            onClick = onSignOut
                        )
                    } else {
                        ProfileActionRow(
                            icon = Icons.AutoMirrored.Outlined.Login,
                            title = "Sign In / Create Account",
                            subtitle = "Sync progress across web & Android",
                            tint = MaterialTheme.colorScheme.primary,
                            onClick = onOpenSignIn
                        )
                    }
                }
            }
        }

        item { Spacer(Modifier.height(12.dp)) }
    }
}

@Composable
private fun ProfileActionRow(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    title: String,
    subtitle: String,
    tint: Color = MaterialTheme.colorScheme.onSurface,
    onClick: () -> Unit
) {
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
            Text(title, fontWeight = FontWeight.Bold, fontSize = 14.sp, color = tint)
            Text(subtitle, fontSize = 11.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}
