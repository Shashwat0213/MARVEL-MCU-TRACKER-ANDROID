package com.shashwat.mcutracker.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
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
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.shashwat.mcutracker.BuildConfig
import com.shashwat.mcutracker.ui.components.InitialAvatar
import com.shashwat.mcutracker.ui.state.MainUiState
import com.shashwat.mcutracker.ui.theme.LocalHeroPalette
import com.shashwat.mcutracker.ui.theme.OrbitronFontFamily

@Composable
fun FeedbackModal(
    onSubmit: (String, () -> Unit) -> Unit,
    onDismiss: () -> Unit
) {
    val palette = LocalHeroPalette.current
    var text by remember { mutableStateOf("") }
    var sending by remember { mutableStateOf(false) }
    BackHandler(onBack = { if (!sending) onDismiss() })

    Dialog(onDismissRequest = { if (!sending) onDismiss() }) {
        Surface(
            shape = RoundedCornerShape(20.dp),
            color = palette.card,
            border = BorderStroke(1.dp, palette.border),
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(modifier = Modifier.padding(20.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Text(
                    "Send Feedback",
                    color = palette.text,
                    fontFamily = OrbitronFontFamily,
                    fontSize = 18.sp,
                    fontWeight = FontWeight.Black
                )
                OutlinedTextField(
                    value = text,
                    onValueChange = { text = it.take(2000) },
                    placeholder = { Text("Tell us what you think...") },
                    minLines = 4,
                    maxLines = 7,
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedBorderColor = palette.accent,
                        unfocusedBorderColor = palette.border,
                        focusedTextColor = palette.text,
                        unfocusedTextColor = palette.text
                    ),
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier.fillMaxWidth()
                )
                Button(
                    enabled = text.isNotBlank() && !sending,
                    onClick = {
                        sending = true
                        onSubmit(text) {
                            sending = false
                            onDismiss()
                        }
                    },
                    shape = RoundedCornerShape(12.dp),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = palette.accent,
                        contentColor = Color(0xFF05070D)
                    ),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(if (sending) "Sending..." else "Submit Feedback", fontWeight = FontWeight.ExtraBold)
                }
                OutlinedButton(
                    enabled = !sending,
                    onClick = onDismiss,
                    shape = RoundedCornerShape(12.dp),
                    border = BorderStroke(1.dp, palette.border),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text("Cancel", color = palette.text)
                }
            }
        }
    }
}

@Composable
fun SettingsModal(
    state: MainUiState,
    cacheSizeText: String,
    onToggleNotifications: (Boolean) -> Unit,
    onToggleSound: () -> Unit,
    onToggleLightMode: () -> Unit,
    onClearCache: () -> Unit,
    onRequestNotificationPermission: () -> Unit,
    onOpenLogin: () -> Unit,
    onLogout: () -> Unit,
    onOpenAdmin: () -> Unit,
    onDismiss: () -> Unit
) {
    val palette = LocalHeroPalette.current
    BackHandler(onBack = onDismiss)

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Surface(
            shape = RoundedCornerShape(20.dp),
            color = palette.card,
            border = BorderStroke(1.dp, palette.border),
            modifier = Modifier.fillMaxWidth(0.92f)
        ) {
            Column(
                modifier = Modifier.padding(20.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        "⚙️ Settings",
                        color = palette.text,
                        fontFamily = OrbitronFontFamily,
                        fontSize = 18.sp,
                        fontWeight = FontWeight.Black
                    )
                    TextButton(onClick = onDismiss) {
                        Text("Close", color = palette.accent, fontWeight = FontWeight.Bold)
                    }
                }

                // Account Info
                Surface(
                    shape = RoundedCornerShape(14.dp),
                    color = palette.card2,
                    border = BorderStroke(1.dp, palette.border.copy(alpha = 0.6f))
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(12.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        InitialAvatar(
                            name = state.shownName,
                            photoUrl = state.session?.photoUrl.orEmpty(),
                            size = 44
                        )
                        Spacer(Modifier.width(12.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text(state.shownName, color = palette.text, fontWeight = FontWeight.Bold, fontSize = 14.sp)
                            Text(
                                state.session?.email ?: "Guest mode (local storage)",
                                color = palette.muted,
                                fontSize = 11.sp
                            )
                            Text(
                                "Sync: ${state.syncStatus}",
                                color = palette.accent2,
                                fontSize = 10.sp,
                                fontWeight = FontWeight.Bold
                            )
                        }
                    }
                }

                // Toggles
                SettingToggleRow(
                    title = "Notifications",
                    subtitle = "New movie alerts, updates & download status",
                    checked = state.notificationsEnabled,
                    onCheckedChange = { enable ->
                        onToggleNotifications(enable)
                        if (enable) onRequestNotificationPermission()
                    }
                )
                SettingToggleRow(
                    title = "Sound Effects",
                    subtitle = "UI click and success tones",
                    checked = state.soundEnabled,
                    onCheckedChange = { onToggleSound() }
                )
                SettingToggleRow(
                    title = "Light Mode",
                    subtitle = "Keeps your active hero accent color",
                    checked = state.lightMode,
                    onCheckedChange = { onToggleLightMode() }
                )

                HorizontalDivider(color = palette.border.copy(alpha = 0.5f))

                // Cache & Version
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column {
                        Text("Cache Storage", color = palette.text, fontWeight = FontWeight.Bold, fontSize = 13.sp)
                        Text(cacheSizeText, color = palette.muted, fontSize = 11.sp)
                    }
                    OutlinedButton(
                        onClick = onClearCache,
                        shape = RoundedCornerShape(10.dp),
                        border = BorderStroke(1.dp, palette.border)
                    ) {
                        Text("Clear Cache", color = palette.text, fontSize = 11.sp, fontWeight = FontWeight.Bold)
                    }
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text("App Version", color = palette.muted, fontSize = 12.sp)
                    Text("v${BuildConfig.VERSION_NAME} (${BuildConfig.VERSION_CODE})", color = palette.text, fontFamily = OrbitronFontFamily, fontSize = 11.sp, fontWeight = FontWeight.Bold)
                }

                if (state.isAdmin) {
                    Button(
                        onClick = {
                            onDismiss()
                            onOpenAdmin()
                        },
                        colors = ButtonDefaults.buttonColors(containerColor = Color(0xFFF59E0B), contentColor = Color(0xFF0B0E14)),
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text("🛡️ Open Master Admin", fontWeight = FontWeight.Black)
                    }
                }

                if (state.session != null) {
                    Button(
                        onClick = {
                            onDismiss()
                            onLogout()
                        },
                        colors = ButtonDefaults.buttonColors(containerColor = Color(0xFFFF3D00), contentColor = Color.White),
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text("Logout", fontWeight = FontWeight.ExtraBold)
                    }
                } else {
                    Button(
                        onClick = {
                            onDismiss()
                            onOpenLogin()
                        },
                        colors = ButtonDefaults.buttonColors(containerColor = palette.accent, contentColor = Color(0xFF05070D)),
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text("Sign In / Sync Account", fontWeight = FontWeight.ExtraBold)
                    }
                }
            }
        }
    }
}

@Composable
private fun SettingToggleRow(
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
fun ResetTrackerDialog(
    isSignedIn: Boolean,
    onConfirm: () -> Unit,
    onDismiss: () -> Unit
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Reset Tracker?") },
        text = {
            Text("Reset all watched, favorites, and dropped${if (isSignedIn) " on this device and cloud" else ""}? This cannot be undone.")
        },
        confirmButton = {
            Button(
                colors = ButtonDefaults.buttonColors(containerColor = Color(0xFFFF3D00)),
                onClick = onConfirm
            ) { Text("Reset") }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cancel") }
        }
    )
}
