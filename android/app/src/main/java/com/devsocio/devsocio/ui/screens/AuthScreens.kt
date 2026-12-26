@file:OptIn(ExperimentalLayoutApi::class)

package com.devsocio.devsocio.ui.screens

import android.util.Patterns
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.AlternateEmail
import androidx.compose.material.icons.outlined.AutoAwesome
import androidx.compose.material.icons.outlined.Badge
import androidx.compose.material.icons.outlined.CardGiftcard
import androidx.compose.material.icons.outlined.CheckCircle
import androidx.compose.material.icons.outlined.Code
import androidx.compose.material.icons.outlined.Groups
import androidx.compose.material.icons.outlined.Lock
import androidx.compose.material.icons.automirrored.outlined.ArrowBack
import androidx.compose.material.icons.outlined.MailOutline
import androidx.compose.material.icons.outlined.Visibility
import androidx.compose.material.icons.outlined.VisibilityOff
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.devsocio.devsocio.AppViewModel
import com.devsocio.devsocio.core.AppUser
import com.devsocio.devsocio.core.Constants
import com.devsocio.devsocio.core.POST_TYPES
import com.devsocio.devsocio.core.paperColors
import com.devsocio.devsocio.core.validateDisplayName
import com.devsocio.devsocio.core.validateUsername
import com.devsocio.devsocio.data.authErrorMessageFor
import com.devsocio.devsocio.ui.AppLogo
import com.devsocio.devsocio.ui.AppSwitch
import com.devsocio.devsocio.ui.AppTextField
import com.devsocio.devsocio.ui.Avatar
import com.devsocio.devsocio.ui.PaperCard
import com.devsocio.devsocio.ui.Pill
import com.devsocio.devsocio.ui.PrimaryButton
import com.devsocio.devsocio.ui.SecondaryButton
import com.devsocio.devsocio.ui.SectionLabel
import com.devsocio.devsocio.ui.TypeBadge
import com.devsocio.devsocio.ui.toast
import kotlinx.coroutines.launch

// ---------------- Splash ----------------

@Composable
fun SplashScreen() {
    val c = paperColors()
    Box(modifier = Modifier.fillMaxSize().background(c.bg), contentAlignment = Alignment.Center) {
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            AppLogo(size = 64)
            Spacer(Modifier.height(18.dp))
            Text("DevSocio", style = MaterialTheme.typography.displayMedium, color = c.ink)
            Spacer(Modifier.height(4.dp))
            Text("Where Developers Live Online", color = c.muted, fontSize = 13.sp, letterSpacing = 0.4.sp)
            Spacer(Modifier.height(28.dp))
            CircularProgressIndicator(color = c.cobalt, strokeWidth = 2.5.dp, modifier = Modifier.size(26.dp))
        }
    }
}

// ---------------- Landing ----------------

@Composable
fun LandingScreen(onLogin: () -> Unit, onSignup: () -> Unit) {
    val c = paperColors()
    Column(
        modifier = Modifier.fillMaxSize().background(c.bg).statusBarsPadding().verticalScroll(rememberScrollState()),
    ) {
        // Top bar
        Row(
            modifier = Modifier.fillMaxWidth().padding(horizontal = 22.dp, vertical = 16.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            AppLogo(size = 32)
            Spacer(Modifier.width(10.dp))
            Text("DevSocio", fontWeight = FontWeight.Bold, fontSize = 19.sp, color = c.ink)
            Spacer(Modifier.weight(1f))
            Text(
                "Log in",
                modifier = Modifier.clip(RoundedCornerShape(10.dp)).clickable(onClick = onLogin).padding(horizontal = 12.dp, vertical = 8.dp),
                color = c.ink,
                fontWeight = FontWeight.SemiBold,
                fontSize = 14.sp,
            )
        }

        Column(modifier = Modifier.padding(horizontal = 22.dp)) {
            Spacer(Modifier.height(22.dp))
            SectionLabel("The social network for developers")
            Spacer(Modifier.height(14.dp))
            Text(
                "Where Developers\nLive Online",
                style = MaterialTheme.typography.displayLarge,
                color = c.ink,
                lineHeight = 48.sp,
            )
            Spacer(Modifier.height(18.dp))
            Text(
                "The social platform built exclusively for developers. Showcase projects, share ideas, find collaborators - without the corporate noise.",
                color = c.muted,
                fontSize = 15.sp,
                lineHeight = 23.sp,
            )
            Spacer(Modifier.height(26.dp))
            PrimaryButton(
                text = "Get started - it's free",
                onClick = onSignup,
                modifier = Modifier.fillMaxWidth(),
                icon = Icons.Outlined.AutoAwesome,
            )
            Spacer(Modifier.height(10.dp))
            SecondaryButton(
                text = "I already have an account",
                onClick = onLogin,
                modifier = Modifier.fillMaxWidth(),
            )

            Spacer(Modifier.height(34.dp))
            PaperCard(padding = PaddingValues(18.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Icon(Icons.Outlined.Code, contentDescription = null, tint = c.cobalt, modifier = Modifier.size(18.dp))
                    Text("Six ways to post", fontWeight = FontWeight.Bold, fontSize = 15.sp, color = c.ink)
                }
                Spacer(Modifier.height(12.dp))
                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    POST_TYPES.forEach { type -> TypeBadge(type) }
                }
                Spacer(Modifier.height(14.dp))
                Text(
                    "Share code snippets, project showcases, ideas, questions, memes and takes. Earn credits for posting, get AI feedback, and find your next co-founder.",
                    color = c.muted,
                    fontSize = 13.sp,
                    lineHeight = 19.sp,
                )
            }

            Spacer(Modifier.height(14.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                FeatureTile(Icons.Outlined.Code, "Share your work", "Code, projects, ideas and memes.", Modifier.weight(1f))
                FeatureTile(Icons.Outlined.Groups, "Find collaborators", "Follow devs, DM, start a collab.", Modifier.weight(1f))
            }
            Spacer(Modifier.height(12.dp))
            PaperCard(padding = PaddingValues(16.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    Icon(Icons.Outlined.AutoAwesome, contentDescription = null, tint = c.tangerine, modifier = Modifier.size(22.dp))
                    Column {
                        Text("AI-powered insights", fontWeight = FontWeight.SemiBold, color = c.ink, fontSize = 14.sp)
                        Text("Analyze posts, score ideas and get a bio that sounds like you.", color = c.muted, fontSize = 12.sp)
                    }
                }
            }
            Spacer(Modifier.height(28.dp))
            Text(
                "Built for developers who build in public.",
                modifier = Modifier.fillMaxWidth(),
                color = c.muted,
                fontSize = 12.sp,
                fontFamily = FontFamily.Monospace,
                textAlign = TextAlign.Center,
            )
            Spacer(Modifier.height(24.dp))
        }
    }
}

@Composable
private fun FeatureTile(icon: androidx.compose.ui.graphics.vector.ImageVector, title: String, body: String, modifier: Modifier = Modifier) {
    val c = paperColors()
    PaperCard(modifier = modifier, padding = PaddingValues(14.dp)) {
        Icon(icon, contentDescription = null, tint = c.cobalt, modifier = Modifier.size(20.dp))
        Spacer(Modifier.height(10.dp))
        Text(title, color = c.ink, fontWeight = FontWeight.SemiBold, fontSize = 13.sp)
        Spacer(Modifier.height(4.dp))
        Text(body, color = c.muted, fontSize = 11.5.sp, lineHeight = 16.sp)
    }
}

// ---------------- Login ----------------

@Composable
fun LoginScreen(vm: AppViewModel, onBack: () -> Unit, onSignup: () -> Unit) {
    val c = paperColors()
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var email by rememberSaveable { mutableStateOf("") }
    var password by rememberSaveable { mutableStateOf("") }
    var showPassword by remember { mutableStateOf(false) }
    var loading by remember { mutableStateOf(false) }
    var googleLoading by remember { mutableStateOf(false) }
    var emailError by remember { mutableStateOf<String?>(null) }
    var passwordError by remember { mutableStateOf<String?>(null) }

    Column(
        modifier = Modifier.fillMaxSize().background(c.bg).statusBarsPadding().verticalScroll(rememberScrollState()).padding(horizontal = 22.dp),
    ) {
        Spacer(Modifier.height(8.dp))
        Row(modifier = Modifier.fillMaxWidth()) {
            IconButton(onClick = onBack) {
                Icon(Icons.AutoMirrored.Outlined.ArrowBack, contentDescription = "Back", tint = c.ink)
            }
        }
        Text("Welcome back", style = MaterialTheme.typography.displayMedium, color = c.ink)
        Spacer(Modifier.height(6.dp))
        Text("Log in to your DevSocio account", color = c.muted, fontSize = 14.sp)
        Spacer(Modifier.height(26.dp))

        AppTextField(
            value = email,
            onValueChange = { email = it; emailError = null },
            label = "Email",
            leadingIcon = Icons.Outlined.MailOutline,
            keyboardType = KeyboardType.Email,
            supportingText = emailError,
            enabled = !loading,
        )
        Spacer(Modifier.height(10.dp))
        AppTextField(
            value = password,
            onValueChange = { password = it; passwordError = null },
            label = "Password",
            leadingIcon = Icons.Outlined.Lock,
            isPassword = !showPassword,
            supportingText = passwordError,
            enabled = !loading,
            trailingIcon = {
                IconButton(onClick = { showPassword = !showPassword }) {
                    Icon(
                        if (showPassword) Icons.Outlined.VisibilityOff else Icons.Outlined.Visibility,
                        contentDescription = if (showPassword) "Hide password" else "Show password",
                        tint = c.muted,
                    )
                }
            },
        )
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
            androidx.compose.material3.TextButton(onClick = {
                if (!Patterns.EMAIL_ADDRESS.matcher(email.trim()).matches()) {
                    context.toast("Enter your email first.")
                } else {
                    scope.launch {
                        try {
                            vm.container.authRepository.resetPassword(email)
                            context.toast("Password reset email sent.")
                        } catch (e: Exception) {
                            context.toast(authErrorMessageFor(e))
                        }
                    }
                }
            }) {
                Text("Forgot password?", color = c.cobalt, fontSize = 13.sp, fontWeight = FontWeight.SemiBold)
            }
        }
        Spacer(Modifier.height(4.dp))
        PrimaryButton(
            text = "Log in",
            onClick = {
                val e = email.trim()
                emailError = if (!Patterns.EMAIL_ADDRESS.matcher(e).matches()) "Enter a valid email" else null
                passwordError = if (password.isEmpty()) "Enter your password" else null
                if (emailError != null || passwordError != null) return@PrimaryButton
                loading = true
                scope.launch {
                    try {
                        vm.container.authRepository.emailLogin(e, password)
                    } catch (err: Exception) {
                        context.toast(authErrorMessageFor(err))
                        loading = false
                    }
                }
            },
            modifier = Modifier.fillMaxWidth(),
            loading = loading,
            enabled = !googleLoading,
        )
        Spacer(Modifier.height(18.dp))
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            Box(Modifier.weight(1f).height(1.dp).background(c.border))
            Text("or", color = c.muted, fontSize = 12.sp)
            Box(Modifier.weight(1f).height(1.dp).background(c.border))
        }
        Spacer(Modifier.height(18.dp))
        SecondaryButton(
            text = "Continue with Google",
            onClick = {
                googleLoading = true
                scope.launch {
                    try {
                        vm.container.authRepository.googleLogin()
                    } catch (err: Exception) {
                        context.toast(authErrorMessageFor(err))
                        googleLoading = false
                    }
                }
            },
            modifier = Modifier.fillMaxWidth(),
            enabled = !loading && !googleLoading,
        )
        Spacer(Modifier.height(26.dp))
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.Center, verticalAlignment = Alignment.CenterVertically) {
            Text("Don't have an account? ", color = c.muted, fontSize = 13.sp)
            Text(
                "Sign up",
                modifier = Modifier.clip(RoundedCornerShape(6.dp)).clickable(onClick = onSignup).padding(4.dp),
                color = c.cobalt,
                fontWeight = FontWeight.Bold,
                fontSize = 13.sp,
            )
        }
        Spacer(Modifier.height(24.dp))
    }
}

// ---------------- Signup ----------------

@Composable
fun SignupScreen(vm: AppViewModel, initialRef: String, onBack: () -> Unit, onLogin: () -> Unit) {
    val c = paperColors()
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var displayName by rememberSaveable { mutableStateOf("") }
    var username by rememberSaveable { mutableStateOf("") }
    var email by rememberSaveable { mutableStateOf("") }
    var password by rememberSaveable { mutableStateOf("") }
    var showPassword by remember { mutableStateOf(false) }
    var referral by rememberSaveable(initialRef) { mutableStateOf(initialRef) }
    var devLevel by rememberSaveable { mutableStateOf("Builder") }
    var stack by remember { mutableStateOf(setOf("React")) }
    var loading by remember { mutableStateOf(false) }
    var googleLoading by remember { mutableStateOf(false) }
    var usernameError by remember { mutableStateOf<String?>(null) }
    var displayError by remember { mutableStateOf<String?>(null) }
    var emailError by remember { mutableStateOf<String?>(null) }
    var passwordError by remember { mutableStateOf<String?>(null) }

    Column(
        modifier = Modifier.fillMaxSize().background(c.bg).statusBarsPadding().verticalScroll(rememberScrollState()).padding(horizontal = 22.dp),
    ) {
        Spacer(Modifier.height(8.dp))
        Row(modifier = Modifier.fillMaxWidth()) {
            IconButton(onClick = onBack) {
                Icon(Icons.AutoMirrored.Outlined.ArrowBack, contentDescription = "Back", tint = c.ink)
            }
        }
        Text("Create your account", style = MaterialTheme.typography.displayMedium, color = c.ink)
        Spacer(Modifier.height(6.dp))
        Text("Join the developer community - +100 credits to start", color = c.muted, fontSize = 14.sp)
        Spacer(Modifier.height(22.dp))

        AppTextField(
            value = displayName,
            onValueChange = { displayName = it; displayError = null },
            label = "Display name",
            leadingIcon = Icons.Outlined.Badge,
            supportingText = displayError,
            enabled = !loading,
        )
        Spacer(Modifier.height(8.dp))
        AppTextField(
            value = username,
            onValueChange = { username = it; usernameError = null },
            label = "Username (handle)",
            leadingIcon = Icons.Outlined.AlternateEmail,
            supportingText = usernameError,
            enabled = !loading,
        )
        Spacer(Modifier.height(8.dp))
        AppTextField(
            value = email,
            onValueChange = { email = it; emailError = null },
            label = "Email",
            leadingIcon = Icons.Outlined.MailOutline,
            keyboardType = KeyboardType.Email,
            supportingText = emailError,
            enabled = !loading,
        )
        Spacer(Modifier.height(8.dp))
        AppTextField(
            value = password,
            onValueChange = { password = it; passwordError = null },
            label = "Password (min 8 chars)",
            leadingIcon = Icons.Outlined.Lock,
            isPassword = !showPassword,
            supportingText = passwordError,
            enabled = !loading,
            trailingIcon = {
                IconButton(onClick = { showPassword = !showPassword }) {
                    Icon(if (showPassword) Icons.Outlined.VisibilityOff else Icons.Outlined.Visibility, contentDescription = "Toggle password", tint = c.muted)
                }
            },
        )
        Spacer(Modifier.height(14.dp))
        SectionLabel("Dev level")
        Spacer(Modifier.height(8.dp))
        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Constants.DEV_LEVELS.forEach { lvl ->
                Pill(lvl, selected = devLevel == lvl, onClick = { devLevel = lvl })
            }
        }
        Spacer(Modifier.height(16.dp))
        SectionLabel("Tech stack (${stack.size})")
        Spacer(Modifier.height(8.dp))
        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Constants.TECH_STACK_OPTIONS.forEach { tech ->
                Pill(
                    tech,
                    selected = tech in stack,
                    onClick = { stack = if (tech in stack) stack - tech else stack + tech },
                )
            }
        }
        Spacer(Modifier.height(16.dp))
        AppTextField(
            value = referral,
            onValueChange = { referral = it },
            label = "Referral code (optional)",
            leadingIcon = Icons.Outlined.CardGiftcard,
            enabled = !loading,
        )
        Spacer(Modifier.height(20.dp))
        PrimaryButton(
            text = "Create account",
            onClick = {
                val cleanUsername = username.trim().removePrefix("@")
                val cleanDisplay = displayName.trim().ifEmpty { cleanUsername }
                val cleanEmail = email.trim()
                usernameError = validateUsername(cleanUsername)
                displayError = validateDisplayName(cleanDisplay)
                emailError = if (!Patterns.EMAIL_ADDRESS.matcher(cleanEmail).matches()) "Enter a valid email" else null
                passwordError = if (password.length < 8) "At least 8 characters" else null
                if (usernameError != null || displayError != null || emailError != null || passwordError != null) return@PrimaryButton
                if (stack.isEmpty()) {
                    context.toast("Pick at least one tech.")
                    return@PrimaryButton
                }
                val referredBy = referral.trim().replace("@", "").ifEmpty { null }
                loading = true
                scope.launch {
                    try {
                        vm.container.authRepository.emailSignup(
                            email = cleanEmail,
                            password = password,
                            username = cleanUsername,
                            displayName = cleanDisplay,
                            devLevel = devLevel,
                            techStack = stack.toList(),
                            referredBy = referredBy,
                        )
                        if (referredBy != null) {
                            vm.container.creditsApi.tryCall { vm.container.creditsApi.referralSignup() }
                        }
                    } catch (err: Exception) {
                        context.toast(authErrorMessageFor(err))
                        loading = false
                    }
                }
            },
            modifier = Modifier.fillMaxWidth(),
            loading = loading,
            enabled = !googleLoading,
        )
        Spacer(Modifier.height(12.dp))
        SecondaryButton(
            text = "Continue with Google",
            onClick = {
                googleLoading = true
                scope.launch {
                    try {
                        vm.container.authRepository.googleLogin()
                    } catch (err: Exception) {
                        context.toast(authErrorMessageFor(err))
                        googleLoading = false
                    }
                }
            },
            modifier = Modifier.fillMaxWidth(),
            enabled = !loading && !googleLoading,
        )
        Spacer(Modifier.height(18.dp))
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.Center, verticalAlignment = Alignment.CenterVertically) {
            Text("Already have an account? ", color = c.muted, fontSize = 13.sp)
            Text(
                "Log in",
                modifier = Modifier.clip(RoundedCornerShape(6.dp)).clickable(onClick = onLogin).padding(4.dp),
                color = c.cobalt,
                fontWeight = FontWeight.Bold,
                fontSize = 13.sp,
            )
        }
        Spacer(Modifier.height(12.dp))
        Text(
            "By creating an account you agree to be a decent human in the community.",
            modifier = Modifier.fillMaxWidth(),
            color = c.muted,
            fontSize = 11.sp,
            textAlign = TextAlign.Center,
        )
        Spacer(Modifier.height(24.dp))
    }
}

// ---------------- Onboarding ----------------

@Composable
fun OnboardingScreen(vm: AppViewModel) {
    val c = paperColors()
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val profile by vm.profile.collectAsStateWithLifecycle()
    val users by vm.users.collectAsStateWithLifecycle()

    var step by rememberSaveable { mutableIntStateOf(0) }
    var stack by remember { mutableStateOf(emptySet<String>()) }
    var devLevel by rememberSaveable { mutableStateOf("Builder") }
    var openToCollab by rememberSaveable { mutableStateOf(true) }
    var lookingForCofounder by rememberSaveable { mutableStateOf(false) }
    var followUids by remember { mutableStateOf(emptySet<String>()) }
    var saving by remember { mutableStateOf(false) }
    var prefilled by remember { mutableStateOf(false) }

    LaunchedEffect(profile?.uid) {
        val me = profile ?: return@LaunchedEffect
        if (!prefilled) {
            prefilled = true
            if (me.techStack.isNotEmpty()) stack = me.techStack.toSet()
            if (me.devLevel in Constants.DEV_LEVELS) devLevel = me.devLevel
            openToCollab = me.openToCollab
            lookingForCofounder = me.lookingForCofounder
        }
    }

    val me = profile
    val suggestions = remember(users, me?.uid) {
        users.filter { it.uid != me?.uid && !it.banned }.sortedByDescending { it.credits }.take(10)
    }
    val totalDevelopers = (users.size - 1).coerceAtLeast(0)

    fun finish() {
        val current = me ?: return
        saving = true
        scope.launch {
            try {
                vm.container.userRepository.updateProfile(
                    current.uid,
                    mapOf(
                        "techStack" to stack.toList(),
                        "devLevel" to devLevel,
                        "openToCollab" to openToCollab,
                        "lookingForCofounder" to lookingForCofounder,
                    ),
                )
                for (targetUid in followUids) {
                    try {
                        vm.container.userRepository.setFollow(targetUid, true)
                        vm.container.socialRepository.pushNotification(
                            targetUid,
                            mapOf(
                                "type" to "follow",
                                "actorUid" to current.uid,
                                "actor" to current.asAuthor.toMap(),
                                "text" to "started following you",
                            ),
                        )
                    } catch (_: Exception) { /* continue following others */ }
                }
                vm.container.userRepository.markOnboardingDone(current.uid)
                context.toast("Welcome to DevSocio! \uD83C\uDF89")
            } catch (e: Exception) {
                context.toast(com.devsocio.devsocio.core.friendlyError(e, "Could not save profile."))
            } finally {
                saving = false
            }
        }
    }

    Column(modifier = Modifier.fillMaxSize().background(c.bg).statusBarsPadding()) {
        // Progress
        Row(modifier = Modifier.fillMaxWidth().padding(horizontal = 22.dp, vertical = 14.dp), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            for (i in 0 until 4) {
                Box(
                    modifier = Modifier.weight(1f).height(4.dp).clip(RoundedCornerShape(2.dp)).background(if (i <= step) c.cobalt else c.surface3),
                )
            }
        }
        Column(modifier = Modifier.weight(1f).verticalScroll(rememberScrollState()).padding(horizontal = 22.dp)) {
            SectionLabel("Step ${step + 1} of 4")
            Spacer(Modifier.height(8.dp))
            Text(
                when (step) {
                    0 -> "Welcome to DevSocio"
                    1 -> "Your tech stack"
                    2 -> "Your developer level"
                    else -> "Who to follow"
                },
                style = MaterialTheme.typography.displayMedium,
                color = c.ink,
            )
            Spacer(Modifier.height(8.dp))
            Text(
                when (step) {
                    0 -> "Let's set up your profile in a few quick steps."
                    1 -> "Select the technologies you work with."
                    2 -> "Tell us about your experience level."
                    else -> "Follow some developers to get started."
                },
                color = c.muted,
                fontSize = 14.sp,
                lineHeight = 20.sp,
            )
            Spacer(Modifier.height(22.dp))

            when (step) {
                0 -> {
                    Box(
                        modifier = Modifier.fillMaxWidth().clip(RoundedCornerShape(18.dp)).background(c.ink).padding(22.dp),
                    ) {
                        Column {
                            AppLogo(size = 42)
                            Spacer(Modifier.height(14.dp))
                            Text(
                                "You've joined $totalDevelopers developers building the future.",
                                color = Color.White,
                                fontFamily = FontFamily.Serif,
                                fontWeight = FontWeight.Bold,
                                fontSize = 22.sp,
                                lineHeight = 28.sp,
                            )
                            Spacer(Modifier.height(6.dp))
                            Text("Post code, ship projects, find your people.", color = Color(0xFFB9B4AA), fontSize = 13.sp)
                        }
                    }
                    Spacer(Modifier.height(16.dp))
                    OnboardFeature(Icons.Outlined.Code, "Share your work", "Post code, projects, memes, and ideas.")
                    OnboardFeature(Icons.Outlined.Groups, "Connect with devs", "Find collaborators, co-founders, and friends.")
                    OnboardFeature(Icons.Outlined.AutoAwesome, "AI-powered insights", "Get AI feedback on posts and ideas.")
                }
                1 -> {
                    Text("Pick your tools (${stack.size} selected)", color = c.ink, fontWeight = FontWeight.SemiBold, fontSize = 14.sp)
                    Spacer(Modifier.height(12.dp))
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Constants.TECH_STACK_OPTIONS.forEach { tech ->
                            Pill(tech, selected = tech in stack, onClick = { stack = if (tech in stack) stack - tech else stack + tech })
                        }
                    }
                }
                2 -> {
                    Text("Experience level", color = c.ink, fontWeight = FontWeight.SemiBold, fontSize = 14.sp)
                    Spacer(Modifier.height(10.dp))
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Constants.DEV_LEVELS.forEach { lvl -> Pill(lvl, selected = devLevel == lvl, onClick = { devLevel = lvl }) }
                    }
                    Spacer(Modifier.height(24.dp))
                    SectionLabel("Preferences")
                    Spacer(Modifier.height(10.dp))
                    PaperCard(padding = PaddingValues(14.dp)) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Column(Modifier.weight(1f)) {
                                Text("Open to collaborate", color = c.ink, fontWeight = FontWeight.SemiBold, fontSize = 14.sp)
                                Text("Let others know you're looking to work together", color = c.muted, fontSize = 12.sp)
                            }
                            AppSwitch(openToCollab, { openToCollab = it })
                        }
                        Spacer(Modifier.height(12.dp))
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Column(Modifier.weight(1f)) {
                                Text("Looking for a co-founder", color = c.ink, fontWeight = FontWeight.SemiBold, fontSize = 14.sp)
                                Text("Show that you want to start something new", color = c.muted, fontSize = 12.sp)
                            }
                            AppSwitch(lookingForCofounder, { lookingForCofounder = it })
                        }
                    }
                }
                else -> {
                    Text("Suggested developers (${followUids.size} followed)", color = c.ink, fontWeight = FontWeight.SemiBold, fontSize = 14.sp)
                    Spacer(Modifier.height(10.dp))
                    if (suggestions.isEmpty()) {
                        PaperCard { Text("No suggestions yet. You can find developers in Explore.", color = c.muted, fontSize = 13.sp) }
                    } else {
                        PaperCard(padding = PaddingValues(vertical = 4.dp)) {
                            suggestions.forEach { u ->
                                val following = u.uid in followUids
                                Row(
                                    modifier = Modifier.fillMaxWidth().clickable { followUids = if (following) followUids - u.uid else followUids + u.uid }.padding(horizontal = 12.dp, vertical = 10.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                ) {
                                    Avatar(u.avatar, u.displayName.ifEmpty { u.username }, size = 42.dp, founder = u.founder)
                                    Spacer(Modifier.width(10.dp))
                                    Column(Modifier.weight(1f)) {
                                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(5.dp)) {
                                            Text(u.displayName.ifEmpty { u.username }, color = c.ink, fontWeight = FontWeight.SemiBold, fontSize = 14.sp, maxLines = 1)
                                            if (u.verified) Text("✓", color = c.cobalt, fontSize = 11.sp, fontWeight = FontWeight.Bold)
                                        }
                                        Text("@${u.username} · ${u.devLevel}", color = c.muted, fontSize = 12.sp, maxLines = 1)
                                        if (u.techStack.isNotEmpty()) {
                                            Text(u.techStack.take(3).joinToString(" · "), color = c.muted, fontSize = 11.sp, maxLines = 1)
                                        }
                                    }
                                    if (following) {
                                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                                            Icon(Icons.Outlined.CheckCircle, contentDescription = "Following", tint = c.cobalt, modifier = Modifier.size(20.dp))
                                            Text("Following", color = c.cobalt, fontWeight = FontWeight.SemiBold, fontSize = 12.sp)
                                        }
                                    } else {
                                        Text("+ Follow", color = c.cobalt, fontWeight = FontWeight.Bold, fontSize = 12.sp)

                                    }
                                }
                            }
                        }
                        if (totalDevelopers > suggestions.size) {
                            Spacer(Modifier.height(10.dp))
                            Text(
                                "+ ${totalDevelopers - suggestions.size} more developers in Explore",
                                color = c.muted,
                                fontSize = 12.sp,
                                modifier = Modifier.fillMaxWidth(),
                                textAlign = TextAlign.Center,
                            )
                        }
                    }
                }
            }
            Spacer(Modifier.height(28.dp))
        }

        Row(
            modifier = Modifier.fillMaxWidth().padding(horizontal = 22.dp, vertical = 14.dp),
            horizontalArrangement = Arrangement.spacedBy(10.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            if (step > 0) {
                SecondaryButton("Back", onClick = { step -= 1 }, modifier = Modifier.weight(1f), enabled = !saving)
            }
            PrimaryButton(
                text = if (step >= 3) "Get started \uD83D\uDE80" else "Continue",
                onClick = {
                    if (step == 1 && stack.isEmpty()) {
                        context.toast("Pick at least one tech.")
                    } else if (step >= 3) {
                        finish()
                    } else {
                        step += 1
                    }
                },
                modifier = Modifier.weight(if (step > 0) 1.4f else 1f),
                loading = saving,
            )
        }
    }
}

@Composable
private fun OnboardFeature(icon: androidx.compose.ui.graphics.vector.ImageVector, title: String, subtitle: String) {
    val c = paperColors()
    PaperCard(modifier = Modifier.padding(bottom = 10.dp), padding = PaddingValues(14.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            Box(modifier = Modifier.size(38.dp).clip(CircleShape).background(c.cobaltTint), contentAlignment = Alignment.Center) {
                Icon(icon, contentDescription = null, tint = c.cobalt, modifier = Modifier.size(19.dp))
            }
            Column(Modifier.weight(1f)) {
                Text(title, color = c.ink, fontWeight = FontWeight.SemiBold, fontSize = 14.sp)
                Text(subtitle, color = c.muted, fontSize = 12.sp, lineHeight = 17.sp)
            }
        }
    }
}
