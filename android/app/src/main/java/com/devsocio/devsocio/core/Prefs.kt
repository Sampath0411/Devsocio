package com.devsocio.devsocio.core

import android.content.Context
import androidx.biometric.BiometricManager
import androidx.biometric.BiometricManager.Authenticators.BIOMETRIC_STRONG
import androidx.biometric.BiometricManager.Authenticators.BIOMETRIC_WEAK
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

/** App lock state (mirrors Flutter AppLockState). */
data class AppLockState(
    val enabled: Boolean = false,
    val locked: Boolean = false,
    val biometricAvailable: Boolean = false,
    val biometricEnabled: Boolean = false,
    val inactivityTimeout: Int = 0,
)

/**
 * Local device preferences stored in SharedPreferences: appearance, app lock
 * (PIN hash + biometric flag + inactivity timeout) and changelog bookkeeping.
 * Nothing here is synced to Firestore.
 */
class LocalPrefs(context: Context) {
    private val prefs = context.applicationContext.getSharedPreferences("devsocio_prefs", Context.MODE_PRIVATE)
    private val biometricAvailable: Boolean = run {
        val result = BiometricManager.from(context.applicationContext)
            .canAuthenticate(BIOMETRIC_STRONG or BIOMETRIC_WEAK)
        result == BiometricManager.BIOMETRIC_SUCCESS
    }

    private val _themeMode = MutableStateFlow(prefs.getString(KEY_THEME, "system") ?: "system")
    val themeMode: StateFlow<String> = _themeMode.asStateFlow()

    private val _lock = MutableStateFlow(readLock())
    val lock: StateFlow<AppLockState> = _lock.asStateFlow()

    // Last time the app went to the background (for the inactivity auto-lock).
    private var backgroundAt: Long = 0L

    private fun readLock(): AppLockState {
        val enabled = prefs.getBoolean(KEY_LOCK_ENABLED, false)
        return AppLockState(
            enabled = enabled,
            locked = enabled && prefs.getBoolean(KEY_LOCK_LOCKED, true),
            biometricAvailable = biometricAvailable,
            biometricEnabled = prefs.getBoolean(KEY_BIOMETRIC, false),
            inactivityTimeout = prefs.getInt(KEY_TIMEOUT, 0),
        )
    }

    private fun persist(state: AppLockState) {
        prefs.edit()
            .putBoolean(KEY_LOCK_ENABLED, state.enabled)
            .putBoolean(KEY_LOCK_LOCKED, state.locked)
            .putBoolean(KEY_BIOMETRIC, state.biometricEnabled)
            .putInt(KEY_TIMEOUT, state.inactivityTimeout)
            .apply()
        _lock.value = state
    }

    // ---------------- Appearance ----------------

    fun setThemeMode(mode: String) {
        if (mode !in setOf("system", "light", "dark")) return
        prefs.edit().putString(KEY_THEME, mode).apply()
        _themeMode.value = mode
    }

    // ---------------- App lock ----------------

    fun setPin(pin: String) {
        prefs.edit().putString(KEY_PIN_HASH, sha256Hex(pin)).apply()
        val cur = _lock.value
        persist(cur.copy(enabled = true, locked = true, biometricEnabled = biometricAvailable))
    }

    fun toggleLock(enabled: Boolean) {
        val cur = _lock.value
        if (!enabled) {
            prefs.edit().remove(KEY_PIN_HASH).apply()
            persist(cur.copy(enabled = false, locked = false, biometricEnabled = false))
        } else if (prefs.getString(KEY_PIN_HASH, null) != null) {
            persist(cur.copy(enabled = true, locked = true))
        }
    }

    fun setBiometricEnabled(enabled: Boolean) {
        val cur = _lock.value
        persist(cur.copy(biometricEnabled = enabled && biometricAvailable))
    }

    fun setInactivityTimeout(seconds: Int) {
        val cur = _lock.value
        persist(cur.copy(inactivityTimeout = seconds))
    }

    fun lockNow() {
        val cur = _lock.value
        if (cur.enabled) persist(cur.copy(locked = true))
    }

    fun unlock() {
        val cur = _lock.value
        if (cur.locked) persist(cur.copy(locked = false))
    }

    fun verifyPin(pin: String): Boolean {
        val stored = prefs.getString(KEY_PIN_HASH, null) ?: return false
        return stored == sha256Hex(pin)
    }

    /** Called when the app goes to the background (onStop). */
    fun onAppBackground(now: Long = System.currentTimeMillis()) {
        backgroundAt = now
    }

    /** Called when the app returns to the foreground (onStart). */
    fun onAppForeground(now: Long = System.currentTimeMillis()) {
        // While the app spends time in the background it is locked on return.
        if (backgroundAt > 0L) lockNow()
        backgroundAt = 0L
    }

    // ---------------- Changelog ----------------

    fun lastSeenBuild(): Int = prefs.getInt(KEY_LAST_BUILD, -1)

    fun shouldShowChangelog(currentBuild: Int): Boolean {
        val last = lastSeenBuild()
        return last == -1 || last < currentBuild
    }

    fun setLastSeenBuild(build: Int) {
        prefs.edit().putInt(KEY_LAST_BUILD, build).apply()
    }

    companion object {
        private const val KEY_THEME = "theme_mode"
        private const val KEY_PIN_HASH = "lock_pin_hash"
        private const val KEY_LOCK_ENABLED = "lock_enabled"
        private const val KEY_LOCK_LOCKED = "lock_locked"
        private const val KEY_BIOMETRIC = "lock_biometric"
        private const val KEY_TIMEOUT = "lock_timeout"
        private const val KEY_LAST_BUILD = "last_seen_build_number"
    }
}

// ---------------- Changelog ----------------

enum class ChangelogKind(val label: String) { NEW("NEW"), IMPROVED("IMPROVED"), FIXED("FIXED") }

data class ChangelogItem(val kind: ChangelogKind, val text: String)

data class ChangelogEntry(val version: String, val date: String, val items: List<ChangelogItem>)

object Changelog {
    const val CURRENT_VERSION = "2.0.1"

    val entries: List<ChangelogEntry> = listOf(
        ChangelogEntry(
            version = "2.0.1",
            date = "December 2026",
            items = listOf(
                ChangelogItem(ChangelogKind.FIXED, "Fixed a crash that closed the app as soon as feed posts loaded after signing in"),
            ),
        ),
        ChangelogEntry(
            version = "2.0.0",
            date = "December 2026",
            items = listOf(
                ChangelogItem(ChangelogKind.NEW, "Completely rebuilt as a native Android app with Jetpack Compose"),
                ChangelogItem(ChangelogKind.NEW, "New 'Paper & Ink' editorial design system across web and Android"),
                ChangelogItem(ChangelogKind.NEW, "GitHub Actions CI builds the Android APK and verifies the web app on every push"),
                ChangelogItem(ChangelogKind.IMPROVED, "Faster feeds, smoother chat, and native image uploads"),
                ChangelogItem(ChangelogKind.IMPROVED, "Stories, ideas, credits, AI tools and the admin Copilot are all available natively"),
                ChangelogItem(ChangelogKind.FIXED, "Share, deep links, app lock and auto-lock timeout behaviour"),
            ),
        ),
        ChangelogEntry(
            version = "1.0.0",
            date = "June 2026",
            items = listOf(
                ChangelogItem(ChangelogKind.NEW, "In-app AI - analyze posts, score ideas, and generate bios"),
                ChangelogItem(ChangelogKind.NEW, "Admin AI Copilot - investigate users, moderate content, and manage credits"),
                ChangelogItem(ChangelogKind.NEW, "Stories, direct messages, collab requests and the credits rewards shop"),
                ChangelogItem(ChangelogKind.NEW, "What's New changelog - see what changed after every update"),
                ChangelogItem(ChangelogKind.FIXED, "Firestore permission errors on cold start"),
            ),
        ),
    )
}
