package com.devsocio.devsocio.ui.screens

import android.content.Intent
import android.net.Uri
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.AdminPanelSettings
import androidx.compose.material.icons.outlined.ChevronRight
import androidx.compose.material.icons.outlined.DeleteOutline
import androidx.compose.material.icons.outlined.Email
import androidx.compose.material.icons.outlined.Fingerprint
import androidx.compose.material.icons.outlined.Lock
import androidx.compose.material.icons.outlined.Logout
import androidx.compose.material.icons.outlined.NewReleases
import androidx.compose.material.icons.outlined.Notifications
import androidx.compose.material.icons.outlined.Person
import androidx.compose.material.icons.outlined.Public
import androidx.compose.material.icons.outlined.Timer
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.devsocio.devsocio.AppViewModel
import com.devsocio.devsocio.core.Constants
import com.devsocio.devsocio.core.friendlyError
import com.devsocio.devsocio.core.lockTimeoutLabel
import com.devsocio.devsocio.core.paperColors
import com.devsocio.devsocio.ui.AppSwitch
import com.devsocio.devsocio.ui.Hairline
import com.devsocio.devsocio.ui.PaperCard
import com.devsocio.devsocio.ui.Pill
import com.devsocio.devsocio.ui.PinSetupSheet
import com.devsocio.devsocio.ui.SectionLabel
import com.devsocio.devsocio.ui.TimeoutPickerSheet
import com.devsocio.devsocio.ui.TopBar
import com.devsocio.devsocio.ui.toast
import kotlinx.coroutines.launch

@Composable
fun SettingsScreen(
    vm: AppViewModel,
    onBack: () -> Unit,
    onOpenAdmin: () -> Unit,
    onOpenWhatsNew: () -> Unit,
    onLoggedOut: () -> Unit,
) {
    val c = paperColors()
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val me by vm.profile.collectAsStateWithLifecycle()
    val lock by vm.lock.collectAsStateWithLifecycle()
    val theme by vm.themeMode.collectAsStateWithLifecycle()
    val admin by vm.adminClaim.collectAsStateWithLifecycle()
    var showPinSetup by remember { mutableStateOf(false) }
    var showTimeout by remember { mutableStateOf(false) }
    var confirmLogout by remember { mutableStateOf(false) }

    fun setPref(key: String, value: Boolean) {
        val uid = me?.uid ?: return
        scope.launch {
            try {
                vm.container.userRepository.setPreference(uid, key, value)
            } catch (e: Exception) {
                context.toast(friendlyError(e, "Could not save preference."))
            }
        }
    }

    Column(modifier = Modifier.fillMaxSize().background(c.bg)) {
        TopBar(title = "Settings", onBack = onBack)
        val user = me
        if (user == null) {
            Box(Modifier.fillMaxSize())
        } else {
            LazyColumn(modifier = Modifier.fillMaxSize(), contentPadding = PaddingValues(horizontal = 16.dp, vertical = 12.dp)) {
                item {
                    SectionLabel("Account")
                    Spacer(Modifier.height(8.dp))
                    PaperCard(padding = PaddingValues(0.dp)) {
                        InfoRow(Icons.Outlined.Email, "Email", user.email.ifEmpty { "Not set" })
                        Hairline()
                        InfoRow(Icons.Outlined.Person, "Username", "@${user.username}")
                        Hairline()
                        InfoRow(Icons.Outlined.Lock, "Provider", user.provider.replaceFirstChar { it.uppercase() })
                    }
                    Spacer(Modifier.height(18.dp))

                    SectionLabel("Privacy")
                    Spacer(Modifier.height(8.dp))
                    PaperCard(padding = PaddingValues(0.dp)) {
                        SwitchRow("Show online status", user.prefBool("showOnline", true)) { setPref("showOnline", it) }
                        Hairline()
                        SwitchRow("Allow direct messages", user.prefBool("allowDMs", true)) { setPref("allowDMs", it) }
                        Hairline()
                        SwitchRow("Public profile", user.prefBool("publicProfile", true)) { setPref("publicProfile", it) }
                        Hairline()
                        SwitchRow("Email notifications", user.prefBool("emailNotifs", false)) { setPref("emailNotifs", it) }
                    }
                    Spacer(Modifier.height(18.dp))

                    SectionLabel("Appearance")
                    Spacer(Modifier.height(8.dp))
                    PaperCard(padding = PaddingValues(14.dp)) {
                        Text("Theme", color = c.ink, fontWeight = FontWeight.SemiBold, fontSize = 14.sp)
                        Spacer(Modifier.height(3.dp))
                        Text("Choose how DevSocio looks on this device.", color = c.muted, fontSize = 12.sp)
                        Spacer(Modifier.height(10.dp))
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            listOf("system" to "System", "light" to "Light", "dark" to "Dark").forEach { (mode, label) ->
                                Pill(label, selected = theme == mode, onClick = { vm.prefs.setThemeMode(mode) })
                            }
                        }
                    }
                    Spacer(Modifier.height(18.dp))

                    SectionLabel("App security")
                    Spacer(Modifier.height(8.dp))
                    PaperCard(padding = PaddingValues(0.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth().clickable {
                                if (lock.enabled) vm.prefs.toggleLock(false) else showPinSetup = true
                            }.padding(horizontal = 14.dp, vertical = 12.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Box(modifier = Modifier.size(36.dp).clip(RoundedCornerShape(10.dp)).background(c.cobaltTint), contentAlignment = Alignment.Center) {
                                Icon(Icons.Outlined.Lock, contentDescription = null, tint = c.cobalt, modifier = Modifier.size(18.dp))
                            }
                            Spacer(Modifier.width(12.dp))
                            Column(modifier = Modifier.weight(1f)) {
                                Text("App lock (PIN)", color = c.ink, fontWeight = FontWeight.SemiBold, fontSize = 14.sp)
                                Text(
                                    if (lock.enabled) "Locked with a 4-digit PIN${if (lock.biometricEnabled) " + fingerprint" else ""}" else "Require a PIN to open DevSocio",
                                    color = c.muted,
                                    fontSize = 12.sp,
                                )
                            }
                            AppSwitch(checked = lock.enabled, onCheckedChange = { enabled ->
                                if (enabled) showPinSetup = true else vm.prefs.toggleLock(false)
                            })
                        }
                        if (lock.enabled) {
                            Hairline()
                            Row(
                                modifier = Modifier.fillMaxWidth().padding(horizontal = 14.dp, vertical = 12.dp),
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Box(modifier = Modifier.size(36.dp).clip(RoundedCornerShape(10.dp)).background(c.cobaltTint), contentAlignment = Alignment.Center) {
                                    Icon(Icons.Outlined.Fingerprint, contentDescription = null, tint = c.cobalt, modifier = Modifier.size(19.dp))
                                }
                                Spacer(Modifier.width(12.dp))
                                Column(modifier = Modifier.weight(1f)) {
                                    Text("Fingerprint unlock", color = c.ink, fontWeight = FontWeight.SemiBold, fontSize = 14.sp)
                                    if (!lock.biometricAvailable) {
                                        Text("Not available on this device", color = c.muted, fontSize = 12.sp)
                                    } else if (!lock.biometricEnabled) {
                                        Text("Use your fingerprint to unlock", color = c.muted, fontSize = 12.sp)
                                    }
                                }
                                AppSwitch(
                                    checked = lock.biometricEnabled,
                                    onCheckedChange = { vm.prefs.setBiometricEnabled(it) },
                                    enabled = lock.biometricAvailable,
                                )
                            }
                            Hairline()
                            Row(
                                modifier = Modifier.fillMaxWidth().clickable { showTimeout = true }.padding(horizontal = 14.dp, vertical = 12.dp),
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Box(modifier = Modifier.size(36.dp).clip(RoundedCornerShape(10.dp)).background(c.surface2), contentAlignment = Alignment.Center) {
                                    Icon(Icons.Outlined.Timer, contentDescription = null, tint = c.muted, modifier = Modifier.size(19.dp))
                                }
                                Spacer(Modifier.width(12.dp))
                                Column(modifier = Modifier.weight(1f)) {
                                    Text("Auto-lock timeout", color = c.ink, fontWeight = FontWeight.SemiBold, fontSize = 14.sp)
                                    Text(lockTimeoutLabel(lock.inactivityTimeout), color = c.muted, fontSize = 12.sp)
                                }
                                Icon(Icons.Outlined.ChevronRight, contentDescription = null, tint = c.muted)
                            }
                        }
                    }
                    Spacer(Modifier.height(18.dp))

                    if (admin) {
                        SectionLabel("Admin")
                        Spacer(Modifier.height(8.dp))
                        PaperCard(padding = PaddingValues(0.dp)) {
                            Row(
                                modifier = Modifier.fillMaxWidth().clickable(onClick = onOpenAdmin).padding(horizontal = 14.dp, vertical = 12.dp),
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Box(modifier = Modifier.size(36.dp).clip(RoundedCornerShape(10.dp)).background(c.warningTint), contentAlignment = Alignment.Center) {
                                    Icon(Icons.Outlined.AdminPanelSettings, contentDescription = null, tint = c.warning, modifier = Modifier.size(19.dp))
                                }
                                Spacer(Modifier.width(12.dp))
                                Text("Admin panel", color = c.ink, fontWeight = FontWeight.SemiBold, fontSize = 14.sp, modifier = Modifier.weight(1f))
                                Icon(Icons.Outlined.ChevronRight, contentDescription = null, tint = c.muted)
                            }
                        }
                        Spacer(Modifier.height(18.dp))
                    }

                    SectionLabel("About")
                    Spacer(Modifier.height(8.dp))
                    PaperCard(padding = PaddingValues(0.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth().clickable(onClick = onOpenWhatsNew).padding(horizontal = 14.dp, vertical = 12.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Box(modifier = Modifier.size(36.dp).clip(RoundedCornerShape(10.dp)).background(c.cobaltTint), contentAlignment = Alignment.Center) {
                                Icon(Icons.Outlined.NewReleases, contentDescription = null, tint = c.cobalt, modifier = Modifier.size(19.dp))
                            }
                            Spacer(Modifier.width(12.dp))
                            Column(modifier = Modifier.weight(1f)) {
                                Text("What's new", color = c.ink, fontWeight = FontWeight.SemiBold, fontSize = 14.sp)
                                Text("See what changed in the latest update", color = c.muted, fontSize = 12.sp)
                            }
                            Icon(Icons.Outlined.ChevronRight, contentDescription = null, tint = c.muted)
                        }
                    }
                    Spacer(Modifier.height(18.dp))

                    SectionLabel("Account actions")
                    Spacer(Modifier.height(8.dp))
                    PaperCard(padding = PaddingValues(0.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth().clickable {
                                val uri = Uri.parse("mailto:${Constants.SUPPORT_EMAIL}?subject=Delete%20my%20DevSocio%20account%20(${user.username})")
                                try {
                                    context.startActivity(Intent(Intent.ACTION_SENDTO, uri))
                                } catch (_: Exception) {
                                    context.toast("No email app found. Email ${Constants.SUPPORT_EMAIL}")
                                }
                            }.padding(horizontal = 14.dp, vertical = 12.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Box(modifier = Modifier.size(36.dp).clip(RoundedCornerShape(10.dp)).background(c.dangerTint), contentAlignment = Alignment.Center) {
                                Icon(Icons.Outlined.DeleteOutline, contentDescription = null, tint = c.danger, modifier = Modifier.size(19.dp))
                            }
                            Spacer(Modifier.width(12.dp))
                            Column(modifier = Modifier.weight(1f)) {
                                Text("Request account deletion", color = c.ink, fontWeight = FontWeight.SemiBold, fontSize = 14.sp)
                                Text(Constants.SUPPORT_EMAIL, color = c.muted, fontSize = 12.sp)
                            }
                        }
                        Hairline()
                        Row(
                            modifier = Modifier.fillMaxWidth().clickable { confirmLogout = true }.padding(horizontal = 14.dp, vertical = 12.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Box(modifier = Modifier.size(36.dp).clip(RoundedCornerShape(10.dp)).background(c.dangerTint), contentAlignment = Alignment.Center) {
                                Icon(Icons.Outlined.Logout, contentDescription = null, tint = c.danger, modifier = Modifier.size(19.dp))
                            }
                            Spacer(Modifier.width(12.dp))
                            Text("Log out", color = c.danger, fontWeight = FontWeight.SemiBold, fontSize = 14.sp)
                        }
                    }
                    Spacer(Modifier.height(28.dp))
                    Text(
                        "DevSocio for Android · v${com.devsocio.devsocio.BuildConfig.VERSION_NAME}",
                        color = c.muted,
                        fontSize = 11.sp,
                        modifier = Modifier.fillMaxWidth(),
                        textAlign = androidx.compose.ui.text.style.TextAlign.Center,
                    )
                    Spacer(Modifier.height(20.dp))
                }
            }
        }
    }

    if (showPinSetup) {
        PinSetupSheet(
            prefs = vm.prefs,
            onDismiss = { showPinSetup = false },
            onSaved = {
                context.toast("App lock enabled.")
            },
        )
    }
    if (showTimeout) {
        TimeoutPickerSheet(prefs = vm.prefs, current = lock.inactivityTimeout, onDismiss = { showTimeout = false })
    }
    if (confirmLogout) {
        com.devsocio.devsocio.ui.ConfirmDialog(
            title = "Log out?",
            message = "You'll need to sign in again to use DevSocio.",
            confirmLabel = "Log out",
            destructive = true,
            onConfirm = {
                scope.launch {
                    try {
                        vm.container.authRepository.logout()
                        context.toast("Logged out.")
                        onLoggedOut()
                    } catch (e: Exception) {
                        context.toast(friendlyError(e, "Could not log out."))
                    }
                }
            },
            onDismiss = { confirmLogout = false },
        )
    }
}

@Composable
private fun InfoRow(icon: ImageVector, label: String, value: String) {
    val c = paperColors()
    Row(
        modifier = Modifier.fillMaxWidth().padding(horizontal = 14.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(icon, contentDescription = null, tint = c.muted, modifier = Modifier.size(19.dp))
        Spacer(Modifier.width(12.dp))
        Column(modifier = Modifier.weight(1f)) {
            Text(label, color = c.muted, fontSize = 11.5.sp)
            Text(value, color = c.ink, fontSize = 14.sp, fontWeight = FontWeight.Medium, maxLines = 1, overflow = TextOverflow.Ellipsis)
        }
    }
}

@Composable
private fun SwitchRow(label: String, checked: Boolean, onChange: (Boolean) -> Unit) {
    val c = paperColors()
    Row(
        modifier = Modifier.fillMaxWidth().padding(horizontal = 14.dp, vertical = 7.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(label, color = c.ink, fontSize = 14.sp, fontWeight = FontWeight.Medium, modifier = Modifier.weight(1f))
        AppSwitch(checked = checked, onCheckedChange = onChange)
    }
}
