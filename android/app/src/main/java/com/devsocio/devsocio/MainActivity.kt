package com.devsocio.devsocio

import android.content.Intent
import android.net.Uri
import android.os.Bundle
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.viewModels
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.ChatBubbleOutline
import androidx.compose.material.icons.outlined.DynamicFeed
import androidx.compose.material.icons.outlined.Explore
import androidx.compose.material.icons.outlined.Lightbulb
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.fragment.app.FragmentActivity
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.navigation.NavGraph.Companion.findStartDestination
import androidx.navigation.NavHostController
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import com.devsocio.devsocio.core.DevSocioTheme
import com.devsocio.devsocio.core.explodeTagToExplore
import com.devsocio.devsocio.core.paperColors
import com.devsocio.devsocio.core.resolveDeepLink
import com.devsocio.devsocio.ui.AppLockOverlay
import com.devsocio.devsocio.ui.WhatsNewDialog
import com.devsocio.devsocio.ui.screens.AdminScreen
import com.devsocio.devsocio.ui.screens.ChatScreen
import com.devsocio.devsocio.ui.screens.CreditsScreen
import com.devsocio.devsocio.ui.screens.EditProfileScreen
import com.devsocio.devsocio.ui.screens.ExploreScreen
import com.devsocio.devsocio.ui.screens.FeedScreen
import com.devsocio.devsocio.ui.screens.FollowListScreen
import com.devsocio.devsocio.ui.screens.IdeasScreen
import com.devsocio.devsocio.ui.screens.LandingScreen
import com.devsocio.devsocio.ui.screens.LoginScreen
import com.devsocio.devsocio.ui.screens.MessagesScreen
import com.devsocio.devsocio.ui.screens.NotificationsScreen
import com.devsocio.devsocio.ui.screens.OnboardingScreen
import com.devsocio.devsocio.ui.screens.PostDetailScreen
import com.devsocio.devsocio.ui.screens.ProfileScreen
import com.devsocio.devsocio.ui.screens.SettingsScreen
import com.devsocio.devsocio.ui.screens.SignupScreen
import com.devsocio.devsocio.ui.screens.SplashScreen
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive

class MainActivity : FragmentActivity() {
    private val vm: AppViewModel by viewModels()

    // Route waiting to be opened once the signed-in main graph is on screen.
    private var pendingDeepLink by mutableStateOf<String?>(null)

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        pendingDeepLink = parseDeepLink(intent)
        setContent {
            DevSocioRoot(
                vm = vm,
                pendingDeepLink = pendingDeepLink,
                onDeepLinkConsumed = { pendingDeepLink = null },
            )
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        parseDeepLink(intent)?.let { pendingDeepLink = it }
    }

    override fun onStart() {
        super.onStart()
        // Returning from the background locks the app immediately when app lock is on.
        vm.prefs.onAppForeground()
    }

    override fun onStop() {
        vm.prefs.onAppBackground()
        super.onStop()
    }
}

/** Maps an incoming VIEW intent to an in-app route, or null when the link isn't ours. */
internal fun parseDeepLink(intent: Intent?): String? {
    val uri: Uri = intent?.data ?: return null
    val route = resolveDeepLink(uri.scheme, uri.host, uri.pathSegments ?: emptyList()) ?: return null
    val slash = route.indexOf('/')
    return if (slash < 0) route else route.substring(0, slash) + "/" + Uri.encode(route.substring(slash + 1))
}

private data class BottomTab(val route: String, val label: String, val icon: ImageVector)

private val BOTTOM_TABS = listOf(
    BottomTab("feed", "Feed", Icons.Outlined.DynamicFeed),
    BottomTab("explore", "Explore", Icons.Outlined.Explore),
    BottomTab("ideas", "Ideas", Icons.Outlined.Lightbulb),
    BottomTab("messages", "Messages", Icons.Outlined.ChatBubbleOutline),
)

private val TAB_ROUTES = BOTTOM_TABS.map { it.route }.toSet()

@Composable
private fun DevSocioRoot(
    vm: AppViewModel,
    pendingDeepLink: String?,
    onDeepLinkConsumed: () -> Unit,
) {
    val c = paperColors()
    val themeMode by vm.themeMode.collectAsStateWithLifecycle()
    val lock by vm.lock.collectAsStateWithLifecycle()
    val authUser by vm.authUser.collectAsStateWithLifecycle()
    val profile by vm.profile.collectAsStateWithLifecycle()
    val profileLoaded by vm.profileLoaded.collectAsStateWithLifecycle()
    val changelogVisible by vm.changelogVisible.collectAsStateWithLifecycle()
    val dark = when (themeMode) {
        "dark" -> true
        "light" -> false
        else -> isSystemInDarkTheme()
    }

    DevSocioTheme(darkTheme = dark) {
        val palette = paperColors()
        // Inactivity auto-lock: any touch resets the idle timer.
        var lastTouch by remember { mutableLongStateOf(System.currentTimeMillis()) }
        LaunchedEffect(lock.enabled, lock.locked, lock.inactivityTimeout) {
            lastTouch = System.currentTimeMillis()
            if (lock.enabled && !lock.locked && lock.inactivityTimeout > 0) {
                while (isActive) {
                    delay(1000)
                    if (System.currentTimeMillis() - lastTouch >= lock.inactivityTimeout * 1000L) {
                        vm.prefs.lockNow()
                        break
                    }
                }
            }
        }
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(palette.bg)
                .pointerInput(Unit) {
                    awaitPointerEventScope {
                        while (true) {
                            awaitPointerEvent(PointerEventPass.Initial)
                            lastTouch = System.currentTimeMillis()
                        }
                    }
                },
        ) {
            val user = authUser
            when {
                user == null -> AuthNavHost(vm = vm)
                !profileLoaded -> SplashScreen()
                profile != null && !profile!!.onboardingDone -> OnboardingScreen(vm = vm)
                else -> MainNavHost(
                    vm = vm,
                    pendingDeepLink = pendingDeepLink,
                    onDeepLinkConsumed = onDeepLinkConsumed,
                )
            }

            if (changelogVisible) {
                WhatsNewDialog(onDismiss = { vm.dismissChangelog() })
            }

            if (lock.locked) {
                AppLockOverlay(
                    lock = lock,
                    prefs = vm.prefs,
                    onUnlocked = { vm.prefs.unlock() },
                )
            }
        }
    }
}

@Composable
private fun AuthNavHost(vm: AppViewModel) {
    val nav = rememberNavController()
    NavHost(navController = nav, startDestination = "landing") {
        composable("landing") {
            LandingScreen(
                onLogin = { nav.navigate("login") { launchSingleTop = true } },
                onSignup = { nav.navigate("signup") { launchSingleTop = true } },
            )
        }
        composable("login") {
            LoginScreen(
                vm = vm,
                onBack = { if (!nav.popBackStack()) nav.navigate("landing") { popUpTo("landing") { inclusive = true } } },
                onSignup = {
                    nav.navigate("signup") {
                        popUpTo("landing")
                        launchSingleTop = true
                    }
                },
            )
        }
        composable("signup") {
            SignupScreen(
                vm = vm,
                initialRef = "",
                onBack = { if (!nav.popBackStack()) nav.navigate("landing") { popUpTo("landing") { inclusive = true } } },
                onLogin = {
                    nav.navigate("login") {
                        popUpTo("landing")
                        launchSingleTop = true
                    }
                },
            )
        }
    }
}

@Composable
private fun MainNavHost(
    vm: AppViewModel,
    pendingDeepLink: String?,
    onDeepLinkConsumed: () -> Unit,
) {
    val c = paperColors()
    val nav = rememberNavController()
    val me by vm.profile.collectAsStateWithLifecycle()
    val conversations by vm.conversations.collectAsStateWithLifecycle()
    val backStackEntry by nav.currentBackStackEntryAsState()
    val currentRoute = backStackEntry?.destination?.route
    val showBottomBar = currentRoute in TAB_ROUTES

    val unreadChats = remember(conversations, me?.uid) {
        val uid = me?.uid ?: return@remember 0
        conversations.count { convo ->
            val read = convo.readAtMillis(uid)
            val updated = convo.updatedAtMillis
            read == null || (updated != null && updated > read)
        }
    }

    // Seed for Explore when a hashtag is tapped anywhere in the app.
    var exploreQuery by remember { mutableStateOf("") }
    var exploreNonce by remember { mutableIntStateOf(0) }

    fun openTab(route: String) {
        nav.navigate(route) {
            popUpTo(nav.graph.findStartDestination().id) { saveState = true }
            launchSingleTop = true
            restoreState = true
        }
    }

    val goProfile: (String) -> Unit = { username ->
        if (username.isNotBlank()) nav.navigate("profile/${Uri.encode(username.removePrefix("@"))}")
    }
    val goPost: (String) -> Unit = { postId ->
        if (postId.isNotBlank()) nav.navigate("post/${Uri.encode(postId)}")
    }
    val goChat: (String) -> Unit = { uid ->
        if (uid.isNotBlank() && uid != me?.uid) {
            nav.navigate("chat/${Uri.encode(uid)}") { launchSingleTop = true }
        }
    }
    val goHashtag: (String) -> Unit = { tag ->
        explodeTagToExplore(tag)?.let { q ->
            exploreQuery = q
            exploreNonce += 1
            openTab("explore")
        }
    }
    val goBack: () -> Unit = { if (!nav.popBackStack()) openTab("feed") }

    // Deep links: open as soon as the signed-in graph exists.
    LaunchedEffect(pendingDeepLink) {
        val target = pendingDeepLink
        if (!target.isNullOrBlank()) {
            nav.navigate(target) { launchSingleTop = true }
            onDeepLinkConsumed()
        }
    }

    BackHandler(enabled = showBottomBar && currentRoute != "feed") {
        openTab("feed")
    }

    Box(modifier = Modifier.fillMaxSize().background(c.bg)) {
        NavHost(
            navController = nav,
            startDestination = "feed",
            modifier = Modifier.fillMaxSize(),
        ) {
            composable("feed") {
                FeedScreen(
                    vm = vm,
                    onOpenNotifications = { nav.navigate("notifications") },
                    onOpenCredits = { nav.navigate("credits") },
                    onOpenPost = goPost,
                    onOpenProfile = goProfile,
                    onHashtag = goHashtag,
                )
            }
            composable("explore") {
                key(exploreNonce) {
                    ExploreScreen(
                        vm = vm,
                        initialQuery = exploreQuery,
                        onOpenProfile = goProfile,
                        onOpenPost = goPost,
                        onHashtag = { tag ->
                            explodeTagToExplore(tag)?.let { q ->
                                exploreQuery = q
                                exploreNonce += 1
                            }
                        },
                    )
                }
            }
            composable("ideas") {
                IdeasScreen(
                    vm = vm,
                    onOpenProfile = goProfile,
                    onOpenChat = goChat,
                )
            }
            composable("messages") {
                MessagesScreen(vm = vm, onOpenChat = goChat)
            }
            composable("post/{postId}") { entry ->
                val postId = entry.arguments?.getString("postId").orEmpty()
                PostDetailScreen(
                    vm = vm,
                    postId = postId,
                    onBack = goBack,
                    onOpenProfile = goProfile,
                    onHashtag = goHashtag,
                )
            }
            composable("profile/{username}") { entry ->
                val username = entry.arguments?.getString("username").orEmpty()
                ProfileScreen(
                    vm = vm,
                    username = username,
                    onBack = goBack,
                    onOpenSettings = { nav.navigate("settings") },
                    onEditProfile = { nav.navigate("edit-profile") },
                    onOpenChat = goChat,
                    onOpenFollowList = { uid, followers ->
                        nav.navigate(if (followers) "followers/${Uri.encode(uid)}" else "following/${Uri.encode(uid)}")
                    },
                    onOpenPost = goPost,
                    onOpenProfile = goProfile,
                    onHashtag = goHashtag,
                )
            }
            composable("edit-profile") {
                EditProfileScreen(vm = vm, onBack = goBack)
            }
            composable("followers/{uid}") { entry ->
                FollowListScreen(
                    vm = vm,
                    uid = entry.arguments?.getString("uid").orEmpty(),
                    followers = true,
                    onBack = goBack,
                    onOpenProfile = goProfile,
                )
            }
            composable("following/{uid}") { entry ->
                FollowListScreen(
                    vm = vm,
                    uid = entry.arguments?.getString("uid").orEmpty(),
                    followers = false,
                    onBack = goBack,
                    onOpenProfile = goProfile,
                )
            }
            composable("chat/{otherUid}") { entry ->
                val otherUid = entry.arguments?.getString("otherUid").orEmpty()
                ChatScreen(
                    vm = vm,
                    otherUid = otherUid,
                    onBack = goBack,
                    onOpenProfile = goProfile,
                    onOpenChat = { target ->
                        if (target.isNotBlank() && target != me?.uid) {
                            nav.navigate("chat/${Uri.encode(target)}") { launchSingleTop = true }
                        }
                    },
                )
            }
            composable("notifications") {
                NotificationsScreen(
                    vm = vm,
                    onBack = goBack,
                    onOpenPost = goPost,
                    onOpenChat = goChat,
                    onOpenProfile = goProfile,
                )
            }
            composable("credits") {
                CreditsScreen(vm = vm, onBack = goBack)
            }
            composable("settings") {
                SettingsScreen(
                    vm = vm,
                    onBack = goBack,
                    onOpenAdmin = { nav.navigate("admin") },
                    onOpenWhatsNew = { vm.openChangelog() },
                    onLoggedOut = { /* auth state change swaps the root to the auth graph */ },
                )
            }
            composable("admin") {
                AdminScreen(vm = vm, onBack = goBack)
            }
        }

        if (showBottomBar) {
            PaperBottomBar(
                currentRoute = currentRoute,
                unreadChats = unreadChats,
                onSelect = { route -> if (route != currentRoute) openTab(route) },
                modifier = Modifier.align(Alignment.BottomCenter),
            )
        }
    }
}

@Composable
private fun PaperBottomBar(
    currentRoute: String?,
    unreadChats: Int,
    onSelect: (String) -> Unit,
    modifier: Modifier = Modifier,
) {
    val c = paperColors()
    Column(
        modifier = modifier.fillMaxWidth().background(c.surface).navigationBarsPadding(),
    ) {
        Box(Modifier.fillMaxWidth().height(1.dp).background(c.border))
        Row(
            modifier = Modifier.fillMaxWidth().height(62.dp).padding(horizontal = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            BOTTOM_TABS.forEach { tab ->
                val selected = currentRoute == tab.route
                Column(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxHeight()
                        .clip(RoundedCornerShape(12.dp))
                        .clickable { onSelect(tab.route) }
                        .padding(vertical = 6.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.Center,
                ) {
                    Box(contentAlignment = Alignment.TopEnd) {
                        Box(
                            modifier = Modifier
                                .clip(RoundedCornerShape(10.dp))
                                .background(if (selected) c.cobaltTint else Color.Transparent)
                                .padding(horizontal = 14.dp, vertical = 3.dp),
                        ) {
                            Icon(
                                tab.icon,
                                contentDescription = tab.label,
                                tint = if (selected) c.cobalt else c.muted,
                                modifier = Modifier.size(22.dp),
                            )
                        }
                        if (tab.route == "messages" && unreadChats > 0) {
                            Box(
                                modifier = Modifier
                                    .offset(x = 8.dp, y = (-3).dp)
                                    .size(16.dp)
                                    .clip(CircleShape)
                                    .background(c.tangerine),
                                contentAlignment = Alignment.Center,
                            ) {
                                Text(
                                    if (unreadChats > 9) "9+" else "$unreadChats",
                                    color = Color.White,
                                    fontSize = 9.sp,
                                    fontWeight = FontWeight.Bold,
                                )
                            }
                        }
                    }
                    Spacer(Modifier.height(2.dp))
                    Text(
                        tab.label,
                        color = if (selected) c.cobalt else c.muted,
                        fontSize = 10.5.sp,
                        fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                    )
                }
            }
        }
    }
}
