@file:OptIn(ExperimentalMaterial3Api::class)

package com.devsocio.devsocio.ui

import android.content.Context
import android.content.ContextWrapper
import androidx.biometric.BiometricManager
import androidx.biometric.BiometricPrompt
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
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.Backspace
import androidx.compose.material.icons.outlined.Fingerprint
import androidx.compose.material.icons.outlined.Lock
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.ContextCompat
import androidx.fragment.app.FragmentActivity
import com.devsocio.devsocio.core.AppLockState
import com.devsocio.devsocio.core.Changelog
import com.devsocio.devsocio.core.ChangelogKind
import com.devsocio.devsocio.core.Constants
import com.devsocio.devsocio.core.LocalPrefs
import com.devsocio.devsocio.core.lockTimeoutLabel
import com.devsocio.devsocio.core.paperColors
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

/** Walks the ContextWrapper chain to find the hosting FragmentActivity (needed by BiometricPrompt). */
fun Context.findFragmentActivity(): FragmentActivity? {
    var ctx: Context? = this
    while (ctx is ContextWrapper) {
        if (ctx is FragmentActivity) return ctx
        ctx = ctx.baseContext
    }
    return null
}

fun showBiometricPrompt(activity: FragmentActivity, onSuccess: () -> Unit, onError: (String) -> Unit) {
    try {
        val executor = ContextCompat.getMainExecutor(activity)
        val prompt = BiometricPrompt(
            activity,
            executor,
            object : BiometricPrompt.AuthenticationCallback() {
                override fun onAuthenticationSucceeded(result: BiometricPrompt.AuthenticationResult) {
                    onSuccess()
                }

                override fun onAuthenticationError(errorCode: Int, errString: CharSequence) {
                    onError(errString.toString())
                }
            },
        )
        val info = BiometricPrompt.PromptInfo.Builder()
            .setTitle("Unlock DevSocio")
            .setSubtitle("Confirm your fingerprint to unlock the app")
            .setNegativeButtonText("Use PIN")
            .setAllowedAuthenticators(
                BiometricManager.Authenticators.BIOMETRIC_STRONG or BiometricManager.Authenticators.BIOMETRIC_WEAK,
            )
            .build()
        prompt.authenticate(info)
    } catch (e: Exception) {
        onError(e.message ?: "Biometric unlock unavailable")
    }
}

/**
 * Full-screen lock shown above everything while lock.locked is true.
 * 4-digit PIN pad + optional fingerprint button.
 */
@Composable
fun AppLockOverlay(
    lock: AppLockState,
    prefs: LocalPrefs,
    onUnlocked: () -> Unit,
) {
    val c = paperColors()
    val context = LocalContext.current
    val activity = context.findFragmentActivity()
    var pin by remember { mutableStateOf("") }
    var error by remember { mutableStateOf<String?>(null) }
    var bioBusy by remember { mutableStateOf(false) }

    fun tryBiometric(auto: Boolean) {
        if (bioBusy || activity == null || !lock.biometricEnabled) return
        bioBusy = true
        showBiometricPrompt(
            activity = activity,
            onSuccess = {
                bioBusy = false
                onUnlocked()
            },
            onError = { msg ->
                bioBusy = false
                if (!auto && !msg.contains("cancel", ignoreCase = true) && !msg.contains("Use PIN", ignoreCase = true)) {
                    error = msg
                }
            },
        )
    }

    LaunchedEffect(lock.locked, lock.biometricEnabled) {
        if (lock.locked && lock.biometricEnabled) {
            delay(350)
            tryBiometric(auto = true)
        }
    }

    fun submit(digit: String) {
        if (pin.length >= 4) return
        error = null
        val next = pin + digit
        if (next.length == 4) {
            if (prefs.verifyPin(next)) {
                onUnlocked()
            } else {
                error = "Incorrect PIN. Try again."
                pin = ""
            }
        } else {
            pin = next
        }
    }

    Column(
        modifier = Modifier.fillMaxSize().background(c.bg).statusBarsPadding().navigationBarsPadding().padding(horizontal = 28.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Spacer(Modifier.height(52.dp))
        Box(
            modifier = Modifier.size(62.dp).clip(RoundedCornerShape(18.dp)).background(c.cobalt),
            contentAlignment = Alignment.Center,
        ) {
            Icon(Icons.Outlined.Lock, contentDescription = null, tint = Color.White, modifier = Modifier.size(30.dp))
        }
        Spacer(Modifier.height(18.dp))
        Text("DevSocio is locked", style = MaterialTheme.typography.headlineMedium, color = c.ink)
        Spacer(Modifier.height(6.dp))
        Text(
            if (lock.biometricEnabled) "Enter your PIN or use your fingerprint." else "Enter your 4-digit PIN to continue.",
            color = c.muted,
            fontSize = 13.5.sp,
            textAlign = TextAlign.Center,
        )
        Spacer(Modifier.height(28.dp))

        // PIN dots
        Row(horizontalArrangement = Arrangement.spacedBy(16.dp)) {
            for (i in 0 until 4) {
                Box(
                    modifier = Modifier.size(16.dp).clip(CircleShape)
                        .background(if (i < pin.length) c.cobalt else Color.Transparent)
                        .border(1.5.dp, if (error != null) c.danger else if (i < pin.length) c.cobalt else c.muted, CircleShape),
                )
            }
        }
        Spacer(Modifier.height(12.dp))
        Text(
            error ?: " ",
            color = c.danger,
            fontSize = 12.5.sp,
            fontWeight = FontWeight.SemiBold,
            modifier = Modifier.height(20.dp),
        )
        Spacer(Modifier.height(18.dp))

        // Keypad
        val rows = listOf(listOf("1", "2", "3"), listOf("4", "5", "6"), listOf("7", "8", "9"), listOf("bio", "0", "back"))
        Column(verticalArrangement = Arrangement.spacedBy(14.dp)) {
            rows.forEach { row ->
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceEvenly,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    row.forEach { key ->
                        when (key) {
                            "bio" -> {
                                if (lock.biometricEnabled) {
                                    Box(
                                        modifier = Modifier.size(68.dp).clip(CircleShape).background(c.cobaltTint).clickable { tryBiometric(auto = false) },
                                        contentAlignment = Alignment.Center,
                                    ) {
                                        Icon(Icons.Outlined.Fingerprint, contentDescription = "Unlock with fingerprint", tint = c.cobalt, modifier = Modifier.size(30.dp))
                                    }
                                } else {
                                    Spacer(Modifier.size(68.dp))
                                }
                            }
                            "back" -> {
                                Box(
                                    modifier = Modifier.size(68.dp).clip(CircleShape).clickable { pin = pin.dropLast(1); error = null },
                                    contentAlignment = Alignment.Center,
                                ) {
                                    Icon(Icons.AutoMirrored.Outlined.Backspace, contentDescription = "Delete digit", tint = c.muted, modifier = Modifier.size(24.dp))
                                }
                            }
                            else -> {
                                Box(
                                    modifier = Modifier.size(68.dp).clip(CircleShape).background(c.surface).border(1.dp, c.border, CircleShape)
                                        .clickable { submit(key) },
                                    contentAlignment = Alignment.Center,
                                ) {
                                    Text(key, color = c.ink, fontSize = 24.sp, fontWeight = FontWeight.SemiBold)
                                }
                            }
                        }
                    }
                }
            }
        }
        Spacer(Modifier.weight(1f))
        Text(
            "Protected by DevSocio app lock",
            color = c.muted,
            fontSize = 11.sp,
            fontFamily = FontFamily.Monospace,
            modifier = Modifier.padding(bottom = 14.dp),
        )
    }
}

/** Bottom sheet to set a new 4-digit PIN (enables the lock immediately when saved). */
@Composable
fun PinSetupSheet(prefs: LocalPrefs, onDismiss: () -> Unit, onSaved: () -> Unit) {
    val c = paperColors()
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    var pin by remember { mutableStateOf("") }
    var confirm by remember { mutableStateOf("") }
    var error by remember { mutableStateOf<String?>(null) }

    fun digitsOnly(v: String) = v.filter { it.isDigit() }.take(4)

    ModalBottomSheet(onDismissRequest = onDismiss, sheetState = sheetState, containerColor = c.surface) {
        Column(modifier = Modifier.fillMaxWidth().verticalScroll(rememberScrollState()).padding(horizontal = 22.dp).padding(bottom = 26.dp).imePadding()) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Box(modifier = Modifier.size(36.dp).clip(RoundedCornerShape(10.dp)).background(c.cobalt), contentAlignment = Alignment.Center) {
                    Icon(Icons.Outlined.Lock, contentDescription = null, tint = Color.White, modifier = Modifier.size(19.dp))
                }
                Spacer(Modifier.width(12.dp))
                Text("Set app PIN", style = MaterialTheme.typography.headlineMedium, color = c.ink)
            }
            Spacer(Modifier.height(8.dp))
            Text("Choose a 4-digit PIN to lock the app. You can also unlock with your fingerprint if available.", color = c.muted, fontSize = 13.sp, lineHeight = 19.sp)
            Spacer(Modifier.height(18.dp))
            AppTextField(
                value = pin,
                onValueChange = { pin = digitsOnly(it); error = null },
                label = "Enter PIN",
                leadingIcon = Icons.Outlined.Lock,
                keyboardType = androidx.compose.ui.text.input.KeyboardType.NumberPassword,
                isPassword = true,
                supportingText = null,
            )
            Spacer(Modifier.height(10.dp))
            AppTextField(
                value = confirm,
                onValueChange = { confirm = digitsOnly(it); error = null },
                label = "Confirm PIN",
                leadingIcon = Icons.Outlined.Lock,
                keyboardType = androidx.compose.ui.text.input.KeyboardType.NumberPassword,
                isPassword = true,
                supportingText = error,
            )
            Spacer(Modifier.height(18.dp))
            PrimaryButton(
                text = "Enable app lock",
                onClick = {
                    error = when {
                        pin.length != 4 -> "Enter exactly 4 digits"
                        confirm != pin -> "PINs do not match"
                        else -> null
                    }
                    if (error != null) return@PrimaryButton
                    prefs.setPin(pin)
                    onSaved()
                    onDismiss()
                },
                modifier = Modifier.fillMaxWidth(),
            )
        }
    }
}

/** Bottom sheet to choose the inactivity auto-lock timeout. */
@Composable
fun TimeoutPickerSheet(prefs: LocalPrefs, current: Int, onDismiss: () -> Unit) {
    val c = paperColors()
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    ModalBottomSheet(onDismissRequest = onDismiss, sheetState = sheetState, containerColor = c.surface) {
        Column(modifier = Modifier.fillMaxWidth().padding(horizontal = 22.dp).padding(bottom = 26.dp)) {
            Text("Auto-lock timeout", style = MaterialTheme.typography.headlineMedium, color = c.ink)
            Spacer(Modifier.height(4.dp))
            Text("Lock the app after a period of inactivity while it's open.", color = c.muted, fontSize = 13.sp)
            Spacer(Modifier.height(12.dp))
            Constants.LOCK_TIMEOUT_OPTIONS.forEach { seconds ->
                val selected = seconds == current
                Row(
                    modifier = Modifier.fillMaxWidth().clip(RoundedCornerShape(12.dp))
                        .background(if (selected) c.cobaltTint else Color.Transparent)
                        .clickable {
                            prefs.setInactivityTimeout(seconds)
                            onDismiss()
                        }
                        .padding(horizontal = 12.dp, vertical = 12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Box(
                        modifier = Modifier.size(20.dp).clip(CircleShape).border(2.dp, if (selected) c.cobalt else c.muted, CircleShape),
                        contentAlignment = Alignment.Center,
                    ) {
                        if (selected) Box(Modifier.size(10.dp).clip(CircleShape).background(c.cobalt))
                    }
                    Spacer(Modifier.width(12.dp))
                    Column {
                        Text(lockTimeoutLabel(seconds), color = c.ink, fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium, fontSize = 14.sp)
                        Text(
                            if (seconds == 0) "App stays unlocked until you leave it" else "Lock after ${lockTimeoutLabel(seconds)} of inactivity",
                            color = c.muted,
                            fontSize = 12.sp,
                        )
                    }
                }
            }
        }
    }
}

/** What's New dialog shown after an app update. */
@Composable
fun WhatsNewDialog(onDismiss: () -> Unit) {
    val c = paperColors()
    androidx.compose.material3.AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = c.surface,
        shape = RoundedCornerShape(20.dp),
        title = {
            Column {
                SectionLabel("Changelog")
                Spacer(Modifier.height(6.dp))
                Text("What's New", style = MaterialTheme.typography.headlineMedium, color = c.ink)
                Spacer(Modifier.height(2.dp))
                Text("Version ${Changelog.CURRENT_VERSION}", color = c.muted, fontSize = 12.sp, fontFamily = FontFamily.Monospace)
            }
        },
        text = {
            Column(modifier = Modifier.verticalScroll(rememberScrollState())) {
                Changelog.entries.forEachIndexed { idx, entry ->
                    if (idx > 0) Spacer(Modifier.height(18.dp))
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text("v${entry.version}", color = c.ink, fontWeight = FontWeight.Bold, fontSize = 14.sp)
                        Text(entry.date, color = c.muted, fontSize = 12.sp)
                    }
                    Spacer(Modifier.height(8.dp))
                    entry.items.forEach { item ->
                        Row(modifier = Modifier.padding(bottom = 8.dp), verticalAlignment = Alignment.Top) {
                            val (label, tint) = when (item.kind) {
                                ChangelogKind.NEW -> "NEW" to c.cobalt
                                ChangelogKind.IMPROVED -> "IMPROVED" to c.success
                                ChangelogKind.FIXED -> "FIXED" to c.tangerine
                            }
                            Box(
                                modifier = Modifier.padding(top = 2.dp).clip(RoundedCornerShape(5.dp)).background(tint.copy(alpha = 0.13f)).padding(horizontal = 6.dp, vertical = 2.dp),
                            ) {
                                Text(label, color = tint, fontFamily = FontFamily.Monospace, fontSize = 8.5.sp, fontWeight = FontWeight.Bold)
                            }
                            Spacer(Modifier.width(8.dp))
                            Text(item.text, color = c.inkSoft, fontSize = 13.sp, lineHeight = 18.sp, modifier = Modifier.weight(1f))
                        }
                    }
                }
            }
        },
        confirmButton = {
            androidx.compose.material3.TextButton(onClick = onDismiss) {
                Text("Let's go", color = c.cobalt, fontWeight = FontWeight.Bold)
            }
        },
    )
}
