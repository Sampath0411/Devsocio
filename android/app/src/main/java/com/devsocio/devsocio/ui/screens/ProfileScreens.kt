@file:OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)

package com.devsocio.devsocio.ui.screens

import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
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
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ArrowBack
import androidx.compose.material.icons.outlined.AlternateEmail
import androidx.compose.material.icons.outlined.AutoAwesome
import androidx.compose.material.icons.outlined.BusinessCenter
import androidx.compose.material.icons.outlined.ChatBubbleOutline
import androidx.compose.material.icons.outlined.Code
import androidx.compose.material.icons.outlined.Edit
import androidx.compose.material.icons.outlined.Lightbulb
import androidx.compose.material.icons.outlined.Link
import androidx.compose.material.icons.outlined.PeopleOutline
import androidx.compose.material.icons.outlined.PersonAdd
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material.icons.outlined.Star
import androidx.compose.material.icons.outlined.TrendingUp
import androidx.compose.material.icons.outlined.Upload
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Tab
import androidx.compose.material3.TabRow
import androidx.compose.material3.TabRowDefaults
import androidx.compose.material3.TabRowDefaults.tabIndicatorOffset
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.devsocio.devsocio.AppViewModel
import com.devsocio.devsocio.core.AppUser
import com.devsocio.devsocio.core.Constants
import com.devsocio.devsocio.core.GithubRepo
import com.devsocio.devsocio.core.Idea
import com.devsocio.devsocio.core.Post
import com.devsocio.devsocio.core.friendlyError
import com.devsocio.devsocio.core.paperColors
import com.devsocio.devsocio.core.safeExternalUrl
import com.devsocio.devsocio.ui.AppLogo
import com.devsocio.devsocio.ui.AppSwitch
import com.devsocio.devsocio.ui.AppTextField
import com.devsocio.devsocio.ui.Avatar
import com.devsocio.devsocio.ui.EmptyState
import com.devsocio.devsocio.ui.PaperCard
import com.devsocio.devsocio.ui.Pill
import com.devsocio.devsocio.ui.PostCard
import com.devsocio.devsocio.ui.PrimaryButton
import com.devsocio.devsocio.ui.SecondaryButton
import com.devsocio.devsocio.ui.SectionLabel
import com.devsocio.devsocio.ui.TopBar
import com.devsocio.devsocio.ui.UserRow
import com.devsocio.devsocio.ui.openExternal
import com.devsocio.devsocio.ui.toast
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

// ---------------- Profile ----------------

@Composable
fun ProfileScreen(
    vm: AppViewModel,
    username: String,
    onBack: () -> Unit,
    onOpenSettings: () -> Unit,
    onEditProfile: () -> Unit,
    onOpenChat: (String) -> Unit,
    onOpenFollowList: (String, Boolean) -> Unit,
    onOpenPost: (String) -> Unit,
    onOpenProfile: (String) -> Unit,
    onHashtag: (String) -> Unit,
) {
    val c = paperColors()
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val me by vm.profile.collectAsStateWithLifecycle()
    val users by vm.users.collectAsStateWithLifecycle()
    val following by vm.myFollowing.collectAsStateWithLifecycle()
    val admin by vm.adminClaim.collectAsStateWithLifecycle()

    val clean = username.removePrefix("@")
    val liveMatch = users.firstOrNull { it.username.equals(clean, ignoreCase = true) }
    var fetched by remember(clean) { mutableStateOf<AppUser?>(null) }
    var fetchDone by remember(clean) { mutableStateOf(false) }
    LaunchedEffect(clean) {
        fetchDone = false
        fetched = try { vm.container.userRepository.fetchByUsername(clean) } catch (_: Exception) { null }
        fetchDone = true
    }
    val user: AppUser? = when {
        me != null && (me?.username.equals(clean, ignoreCase = true) || me?.uid == liveMatch?.uid) -> me
        liveMatch != null -> liveMatch
        else -> fetched
    }

    // If the username changed (e.g. navigated to another profile), refetch.
    LaunchedEffect(clean, liveMatch?.uid) {
        if (liveMatch == null && fetched?.username?.equals(clean, ignoreCase = true) != true) {
            fetched = try { vm.container.userRepository.fetchByUsername(clean) } catch (_: Exception) { null }
        }
    }

    val posts by remember(user?.uid) { vm.container.postRepository.watchUserPosts(user?.uid ?: "__none__") }
        .collectAsStateWithLifecycle(initialValue = emptyList())
    val ideas by vm.ideas.collectAsStateWithLifecycle()
    var tab by rememberSaveable { mutableIntStateOf(0) }

    Column(modifier = Modifier.fillMaxSize().background(c.bg)) {
        // Top bar
        Column(modifier = Modifier.fillMaxWidth().background(c.bg).statusBarsPadding()) {
            Row(
                modifier = Modifier.fillMaxWidth().height(56.dp).padding(horizontal = 6.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                IconButton(onClick = onBack) {
                    Icon(Icons.AutoMirrored.Outlined.ArrowBack, contentDescription = "Back", tint = c.ink)
                }
                Text(
                    "@${user?.username ?: clean}",
                    style = MaterialTheme.typography.headlineSmall,
                    color = c.ink,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f),
                )
            }
            Box(Modifier.fillMaxWidth().height(1.dp).background(c.border))
        }

        val u = user
        if (u == null) {
            if (fetchDone) {
                EmptyState(
                    icon = Icons.Outlined.PeopleOutline,
                    title = "User not found.",
                    subtitle = "Check the username or search developers in Explore.",
                    modifier = Modifier.padding(top = 60.dp),
                )
            } else {
                Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                    CircularProgressIndicator(color = c.cobalt, strokeWidth = 2.5.dp, modifier = Modifier.size(28.dp))
                }
            }
            return@Column
        }

        val isMine = me?.uid == u.uid
        val isFollowing = u.uid in following
        var followBusy by remember { mutableStateOf(false) }

        LazyColumn(modifier = Modifier.fillMaxSize(), contentPadding = PaddingValues(bottom = 96.dp)) {
            item {
                Column(modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 16.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Avatar(
                            url = u.avatar,
                            name = u.displayName.ifEmpty { u.username },
                            size = 84.dp,
                            founder = u.founder,
                            online = u.isOnline(),
                        )
                        Spacer(Modifier.width(12.dp))
                        Row(modifier = Modifier.weight(1f), horizontalArrangement = Arrangement.SpaceEvenly) {
                            Stat("Posts", u.postsCount) {}
                            Stat("Followers", u.followersCount) { onOpenFollowList(u.uid, true) }
                            Stat("Following", u.followingCount) { onOpenFollowList(u.uid, false) }
                        }
                    }
                    Spacer(Modifier.height(14.dp))
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        Text(
                            u.displayName.ifEmpty { u.username },
                            style = MaterialTheme.typography.headlineSmall,
                            color = c.ink,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f, fill = false),
                        )
                        if (u.verified) Badge("✓ Verified", c.cobalt)
                        if (u.founder) Badge("FOUNDER", c.tangerine)
                        if (u.topDev) Badge("TOP DEV", c.warning)
                        if (u.moderator) Badge("MOD", c.success)
                    }
                    Spacer(Modifier.height(4.dp))
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text("@${u.username}", color = c.muted, fontSize = 13.sp)
                        Box(modifier = Modifier.clip(RoundedCornerShape(50)).background(c.cobaltTint).padding(horizontal = 8.dp, vertical = 2.dp)) {
                            Text(u.devLevel, color = c.cobalt, fontSize = 11.sp, fontWeight = FontWeight.Bold)
                        }
                    }
                    if (u.bio.isNotBlank()) {
                        Spacer(Modifier.height(10.dp))
                        Text(u.bio, color = c.inkSoft, fontSize = 14.sp, lineHeight = 21.sp)
                    }
                    if (u.techStack.isNotEmpty()) {
                        Spacer(Modifier.height(12.dp))
                        FlowRow(horizontalArrangement = Arrangement.spacedBy(7.dp), verticalArrangement = Arrangement.spacedBy(7.dp)) {
                            u.techStack.forEach { tech -> Pill(tech) }
                        }
                    }
                    if (u.links.isNotEmpty()) {
                        Spacer(Modifier.height(12.dp))
                        Row(modifier = Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            u.links.forEach { (platform, value) ->
                                val raw = value?.toString().orEmpty()
                                if (raw.isNotBlank()) {
                                    Row(
                                        modifier = Modifier.clip(RoundedCornerShape(10.dp)).background(c.surface2)
                                            .clickable { openExternal(context, raw) }
                                            .padding(horizontal = 10.dp, vertical = 7.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(5.dp),
                                    ) {
                                        Icon(linkIcon(platform), contentDescription = platform, tint = c.inkSoft, modifier = Modifier.size(15.dp))
                                        Text(platform.replaceFirstChar { it.uppercase() }, color = c.inkSoft, fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
                                    }
                                }
                            }
                        }
                    }
                    Spacer(Modifier.height(16.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                        if (isMine) {
                            PrimaryButton(
                                text = "Edit profile",
                                onClick = onEditProfile,
                                modifier = Modifier.weight(1f),
                                icon = Icons.Outlined.Edit,
                            )
                            Box(
                                modifier = Modifier.size(48.dp).clip(RoundedCornerShape(12.dp)).background(c.surface).border(1.dp, c.border, RoundedCornerShape(12.dp)).clickable(onClick = onOpenSettings),
                                contentAlignment = Alignment.Center,
                            ) {
                                Icon(Icons.Outlined.Settings, contentDescription = "Settings", tint = c.ink)
                            }
                        } else {
                            PrimaryButton(
                                text = if (isFollowing) "Following" else "Follow",
                                onClick = {
                                    val my = me ?: return@PrimaryButton
                                    if (followBusy) return@PrimaryButton
                                    followBusy = true
                                    scope.launch {
                                        try {
                                            val res = vm.container.userRepository.setFollow(u.uid, !isFollowing)
                                            if (res.following) {
                                                vm.container.socialRepository.pushNotification(
                                                    u.uid,
                                                    mapOf(
                                                        "type" to "follow",
                                                        "actorUid" to my.uid,
                                                        "actor" to my.asAuthor.toMap(),
                                                        "text" to "started following you",
                                                    ),
                                                )
                                            }
                                        } catch (e: Exception) {
                                            context.toast(friendlyError(e, "Could not update follow."))
                                        } finally {
                                            followBusy = false
                                        }
                                    }
                                },
                                modifier = Modifier.weight(1f),
                                enabled = !followBusy,
                                icon = if (isFollowing) null else Icons.Outlined.PersonAdd,
                            )
                            SecondaryButton(
                                text = "Message",
                                onClick = {
                                    if (u.uid == me?.uid) context.toast("You can't message yourself.")
                                    else onOpenChat(u.uid)
                                },
                                modifier = Modifier.weight(1f),
                                icon = Icons.Outlined.ChatBubbleOutline,
                            )
                        }
                    }
                }
            }

            // GitHub showcase
            val githubUrl = (u.links["github"] as? String).orEmpty().trimEnd('/')
            val githubUser = githubUrl.substringAfterLast('/', "")
            if (githubUser.isNotEmpty() && githubUrl.contains("github.com", ignoreCase = true)) {
                item {
                    GithubShowcase(vm = vm, username = githubUser)
                }
            }

            // Tabs
            item {
                TabRow(
                    selectedTabIndex = tab,
                    containerColor = c.bg,
                    contentColor = c.cobalt,
                    indicator = { positions ->
                        if (tab < positions.size) {
                            TabRowDefaults.SecondaryIndicator(
                                modifier = Modifier.tabIndicatorOffset(positions[tab]),
                                color = c.cobalt,
                                height = 2.dp,
                            )
                        }
                    },
                    divider = { Box(Modifier.fillMaxWidth().height(1.dp).background(c.border)) },
                ) {
                    Tab(selected = tab == 0, onClick = { tab = 0 }, text = { Text("Posts", fontWeight = FontWeight.SemiBold, fontSize = 14.sp) })
                    Tab(selected = tab == 1, onClick = { tab = 1 }, text = { Text("Ideas", fontWeight = FontWeight.SemiBold, fontSize = 14.sp) })
                }
            }

            if (tab == 0) {
                if (posts.isEmpty()) {
                    item {
                        EmptyState(
                            icon = Icons.Outlined.Code,
                            title = "No posts yet.",
                            subtitle = if (isMine) "Create your first post from the Feed." else "Nothing shared yet.",
                            modifier = Modifier.padding(vertical = 24.dp),
                        )
                    }
                } else {
                    items(posts, key = { it.postId }) { post ->
                        PostCard(
                            vm = vm,
                            post = post,
                            onOpenPost = { onOpenPost(post.postId) },
                            onOpenProfile = onOpenProfile,
                            onHashtag = onHashtag,
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 5.dp),
                        )
                    }
                }
            } else {
                val mineIdeas = ideas.filter { it.authorUid == u.uid }
                if (mineIdeas.isEmpty()) {
                    item {
                        EmptyState(
                            icon = Icons.Outlined.Lightbulb,
                            title = "No ideas yet.",
                            subtitle = "Ideas shared on the Idea Board show up here.",
                            modifier = Modifier.padding(vertical = 24.dp),
                        )
                    }
                } else {
                    items(mineIdeas, key = { it.ideaId }) { idea ->
                        ProfileIdeaCard(idea)
                    }
                }
            }
        }
    }
}

@Composable
private fun Stat(label: String, value: Int, onClick: () -> Unit) {
    val c = paperColors()
    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        modifier = Modifier.clip(RoundedCornerShape(10.dp)).clickable(onClick = onClick).padding(horizontal = 8.dp, vertical = 6.dp),
    ) {
        Text("$value", color = c.ink, fontWeight = FontWeight.Bold, fontSize = 18.sp)
        Text(label, color = c.muted, fontSize = 12.sp)
    }
}

@Composable
private fun Badge(text: String, color: Color) {
    Box(
        modifier = Modifier.clip(RoundedCornerShape(50)).background(color.copy(alpha = 0.13f)).padding(horizontal = 7.dp, vertical = 2.dp),
    ) {
        Text(text, color = color, fontSize = 9.5.sp, fontWeight = FontWeight.Bold, fontFamily = FontFamily.Monospace, maxLines = 1)
    }
}

private fun linkIcon(platform: String): ImageVector = when (platform.lowercase()) {
    "github" -> Icons.Outlined.Code
    "linkedin" -> Icons.Outlined.BusinessCenter
    "twitter", "x" -> Icons.Outlined.AlternateEmail
    "portfolio", "website" -> Icons.Outlined.Link
    else -> Icons.Outlined.Link
}

@Composable
private fun GithubShowcase(vm: AppViewModel, username: String) {
    val c = paperColors()
    val context = LocalContext.current
    var repos by remember(username) { mutableStateOf<List<GithubRepo>?>(null) }
    LaunchedEffect(username) {
        repos = vm.container.githubClient.topRepos(username, 6)
    }
    val list = repos ?: return
    if (list.isEmpty()) return
    Column(modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp).padding(bottom = 14.dp)) {
        SectionLabel("Featured repos")
        Spacer(Modifier.height(8.dp))
        list.forEach { repo ->
            PaperCard(
                modifier = Modifier.padding(bottom = 8.dp),
                padding = PaddingValues(12.dp),
                onClick = {
                    val url = repo.htmlUrl.ifEmpty { "https://github.com/$username/${repo.name}" }
                    openExternal(context, url)
                },
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(Icons.Outlined.Code, contentDescription = null, tint = c.cobalt, modifier = Modifier.size(17.dp))
                    Spacer(Modifier.width(8.dp))
                    Text(repo.name, color = c.ink, fontWeight = FontWeight.Bold, fontSize = 14.sp, maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.weight(1f))
                    Icon(Icons.Outlined.Star, contentDescription = "Stars", tint = c.warning, modifier = Modifier.size(14.dp))
                    Spacer(Modifier.width(3.dp))
                    Text("${repo.stars}", color = c.muted, fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
                }
                if (repo.description.isNotBlank()) {
                    Spacer(Modifier.height(5.dp))
                    Text(repo.description, color = c.muted, fontSize = 12.5.sp, maxLines = 2, overflow = TextOverflow.Ellipsis, lineHeight = 17.sp)
                }
                if (repo.language.isNotBlank()) {
                    Spacer(Modifier.height(5.dp))
                    Text(repo.language, color = c.tangerine, fontSize = 11.sp, fontWeight = FontWeight.SemiBold)
                }
            }
        }
    }
}

@Composable
private fun ProfileIdeaCard(idea: Idea) {
    val c = paperColors()
    PaperCard(modifier = Modifier.padding(horizontal = 12.dp, vertical = 5.dp), padding = PaddingValues(14.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Icon(Icons.Outlined.Lightbulb, contentDescription = null, tint = c.warning, modifier = Modifier.size(17.dp))
            Spacer(Modifier.width(8.dp))
            Text(idea.title.ifEmpty { idea.description.take(60) }, color = c.ink, fontWeight = FontWeight.Bold, fontSize = 14.sp, maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.weight(1f))
            idea.aiScore?.let { Text("${String.format(java.util.Locale.US, "%.1f", it)}/10", color = c.cobalt, fontWeight = FontWeight.Bold, fontSize = 12.sp) }
        }
        if (idea.body.isNotEmpty() && idea.body != idea.title) {
            Spacer(Modifier.height(6.dp))
            Text(idea.body, color = c.inkSoft, fontSize = 13.5.sp, lineHeight = 19.sp, maxLines = 4, overflow = TextOverflow.Ellipsis)
        }
        Spacer(Modifier.height(8.dp))
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
            Icon(Icons.Outlined.TrendingUp, contentDescription = null, tint = c.tangerine, modifier = Modifier.size(14.dp))
            Text("${idea.invested} invested", color = c.muted, fontSize = 12.sp)
        }
    }
}

// ---------------- Edit profile ----------------

@Composable
fun EditProfileScreen(vm: AppViewModel, onBack: () -> Unit) {
    val c = paperColors()
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val me by vm.profile.collectAsStateWithLifecycle()

    var hydrated by remember { mutableStateOf(false) }
    var displayName by rememberSaveable { mutableStateOf("") }
    var bio by rememberSaveable { mutableStateOf("") }
    var avatar by rememberSaveable { mutableStateOf("") }
    var devLevel by rememberSaveable { mutableStateOf("Builder") }
    var stack by remember { mutableStateOf(setOf<String>()) }
    var openToCollab by rememberSaveable { mutableStateOf(false) }
    var lookingForCofounder by rememberSaveable { mutableStateOf(false) }
    var github by rememberSaveable { mutableStateOf("") }
    var linkedin by rememberSaveable { mutableStateOf("") }
    var twitter by rememberSaveable { mutableStateOf("") }
    var portfolio by rememberSaveable { mutableStateOf("") }
    var saving by remember { mutableStateOf(false) }
    var aiLoading by remember { mutableStateOf(false) }
    var uploading by remember { mutableStateOf(false) }

    LaunchedEffect(me?.uid) {
        val u = me ?: return@LaunchedEffect
        if (!hydrated) {
            hydrated = true
            displayName = u.displayName
            bio = u.bio
            avatar = u.avatar
            devLevel = u.devLevel.ifEmpty { "Builder" }
            stack = u.techStack.toSet()
            openToCollab = u.openToCollab
            lookingForCofounder = u.lookingForCofounder
            github = (u.links["github"] as? String).orEmpty()
            linkedin = (u.links["linkedin"] as? String).orEmpty()
            twitter = (u.links["twitter"] as? String).orEmpty()
            portfolio = (u.links["portfolio"] as? String).orEmpty()
        }
    }

    val picker = rememberLauncherForActivityResult(ActivityResultContracts.GetContent()) { uri: Uri? ->
        if (uri != null) {
            scope.launch {
                uploading = true
                try {
                    val bytes = withContext(Dispatchers.IO) {
                        context.contentResolver.openInputStream(uri)?.use { it.readBytes() } ?: ByteArray(0)
                    }
                    avatar = vm.container.uploadClient.uploadBytes(bytes)
                    context.toast("Avatar uploaded.")
                } catch (e: Exception) {
                    context.toast(friendlyError(e, "Upload failed."))
                } finally {
                    uploading = false
                }
            }
        }
    }

    fun save() {
        val u = me ?: return
        if (saving) return
        saving = true
        scope.launch {
            try {
                val links = LinkedHashMap<String, Any>()
                if (github.trim().isNotEmpty()) links["github"] = github.trim()
                if (linkedin.trim().isNotEmpty()) links["linkedin"] = linkedin.trim()
                if (twitter.trim().isNotEmpty()) links["twitter"] = twitter.trim()
                if (portfolio.trim().isNotEmpty()) links["portfolio"] = portfolio.trim()
                vm.container.userRepository.updateProfile(
                    u.uid,
                    mapOf(
                        "displayName" to displayName.trim().ifEmpty { u.username },
                        "bio" to bio.trim(),
                        "avatar" to avatar.trim(),
                        "devLevel" to devLevel,
                        "techStack" to stack.toList(),
                        "openToCollab" to openToCollab,
                        "lookingForCofounder" to lookingForCofounder,
                        "links" to links,
                    ),
                )
                vm.container.creditsApi.tryCall { vm.container.creditsApi.profileComplete() }
                context.toast("Profile saved.")
                onBack()
            } catch (e: Exception) {
                context.toast(friendlyError(e, "Save failed."))
            } finally {
                saving = false
            }
        }
    }

    Column(modifier = Modifier.fillMaxSize().background(c.bg)) {
        TopBar(
            title = "Edit profile",
            onBack = onBack,
            actions = {
                PrimaryButton(
                    text = if (saving) "Saving..." else "Save",
                    onClick = { save() },
                    enabled = !saving && me != null,
                    modifier = Modifier.padding(end = 10.dp).height(40.dp),
                )
            },
        )
        Column(modifier = Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(horizontal = 18.dp).padding(top = 14.dp, bottom = 40.dp)) {
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.Center) {
                Box(contentAlignment = Alignment.BottomEnd) {
                    Avatar(url = avatar, name = displayName.ifEmpty { "D" }, size = 88.dp, onClick = {
                        if (uploading) return@Avatar
                        if (!vm.container.uploadClient.enabled) {
                            context.toast("Upload not configured - paste an image URL.")
                        } else {
                            picker.launch("image/*")
                        }
                    })
                    Box(
                        modifier = Modifier.size(28.dp).clip(CircleShape).background(c.cobalt).border(2.dp, c.bg, CircleShape).clickable {
                            if (uploading) return@clickable
                            if (!vm.container.uploadClient.enabled) {
                                context.toast("Upload not configured - paste an image URL.")
                            } else {
                                picker.launch("image/*")
                            }
                        },
                        contentAlignment = Alignment.Center,
                    ) {
                        if (uploading) CircularProgressIndicator(modifier = Modifier.size(14.dp), color = Color.White, strokeWidth = 2.dp)
                        else Icon(Icons.Outlined.Upload, contentDescription = "Change avatar", tint = Color.White, modifier = Modifier.size(14.dp))
                    }
                }
            }
            Spacer(Modifier.height(18.dp))
            AppTextField(value = avatar, onValueChange = { avatar = it }, label = "Avatar URL", supportingText = if (uploading) "Uploading..." else null)
            Spacer(Modifier.height(10.dp))
            AppTextField(value = displayName, onValueChange = { if (it.length <= 50) displayName = it }, label = "Display name")
            Spacer(Modifier.height(14.dp))
            Row(verticalAlignment = Alignment.CenterVertically) {
                SectionLabel("Bio")
                Spacer(Modifier.weight(1f))
                if (aiLoading) {
                    CircularProgressIndicator(modifier = Modifier.size(16.dp), color = c.cobalt, strokeWidth = 2.dp)
                } else {
                    Row(
                        modifier = Modifier.clip(RoundedCornerShape(8.dp)).clickable {
                            aiLoading = true
                            scope.launch {
                                try {
                                    bio = vm.container.aiClient.generateBio(stack.toList(), devLevel, lookingForCofounder)
                                } catch (_: Exception) {
                                    context.toast("AI unavailable.")
                                } finally {
                                    aiLoading = false
                                }
                            }
                        }.padding(horizontal = 6.dp, vertical = 4.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(5.dp),
                    ) {
                        Icon(Icons.Outlined.AutoAwesome, contentDescription = null, tint = c.cobalt, modifier = Modifier.size(14.dp))
                        Text("Generate", color = c.cobalt, fontWeight = FontWeight.Bold, fontSize = 12.sp)
                    }
                }
            }
            Spacer(Modifier.height(6.dp))
            AppTextField(
                value = bio,
                onValueChange = { if (it.length <= 160) bio = it },
                label = "Tell devs who you are",
                singleLine = false,
                minLines = 3,
                supportingText = "${bio.length}/160",
            )
            Spacer(Modifier.height(16.dp))
            SectionLabel("Dev level")
            Spacer(Modifier.height(8.dp))
            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Constants.DEV_LEVELS.forEach { lvl -> Pill(lvl, selected = devLevel == lvl, onClick = { devLevel = lvl }) }
            }
            Spacer(Modifier.height(16.dp))
            SectionLabel("Tech stack (${stack.size})")
            Spacer(Modifier.height(8.dp))
            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Constants.TECH_STACK_OPTIONS.forEach { tech ->
                    Pill(tech, selected = tech in stack, onClick = { stack = if (tech in stack) stack - tech else stack + tech })
                }
            }
            Spacer(Modifier.height(16.dp))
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
            Spacer(Modifier.height(16.dp))
            SectionLabel("Social links")
            Spacer(Modifier.height(8.dp))
            AppTextField(value = github, onValueChange = { github = it }, label = "GitHub", leadingIcon = Icons.Outlined.Code)
            Spacer(Modifier.height(8.dp))
            AppTextField(value = linkedin, onValueChange = { linkedin = it }, label = "LinkedIn", leadingIcon = Icons.Outlined.BusinessCenter)
            Spacer(Modifier.height(8.dp))
            AppTextField(value = twitter, onValueChange = { twitter = it }, label = "Twitter / X", leadingIcon = Icons.Outlined.AlternateEmail)
            Spacer(Modifier.height(8.dp))
            AppTextField(value = portfolio, onValueChange = { portfolio = it }, label = "Portfolio", leadingIcon = Icons.Outlined.Link)
            Spacer(Modifier.height(24.dp))
            PrimaryButton(
                text = if (saving) "Saving..." else "Save profile",
                onClick = { save() },
                modifier = Modifier.fillMaxWidth().padding(bottom = 20.dp),
                loading = saving,
                enabled = !saving && me != null,
            )
        }
    }
}

// ---------------- Follow list ----------------

@Composable
fun FollowListScreen(
    vm: AppViewModel,
    uid: String,
    followers: Boolean,
    onBack: () -> Unit,
    onOpenProfile: (String) -> Unit,
) {
    val c = paperColors()
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val me by vm.profile.collectAsStateWithLifecycle()
    val following by vm.myFollowing.collectAsStateWithLifecycle()
    val state by produceState<Pair<Boolean, List<AppUser>>>(initialValue = false to emptyList(), uid, followers) {
        val repo = vm.container.userRepository
        val ids = if (followers) repo.followerUids(uid) else repo.followingUids(uid)
        val list = repo.usersByUids(ids)
        value = true to list
    }
    val (loaded, users) = state

    Column(modifier = Modifier.fillMaxSize().background(c.bg)) {
        TopBar(title = if (followers) "Followers" else "Following", onBack = onBack)
        if (!loaded) {
            Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                CircularProgressIndicator(color = c.cobalt, strokeWidth = 2.5.dp, modifier = Modifier.size(28.dp))
            }
        } else if (users.isEmpty()) {
            EmptyState(
                icon = Icons.Outlined.PeopleOutline,
                title = if (followers) "No followers yet." else "Not following anyone yet.",
                subtitle = "Developers you connect with show up here.",
                modifier = Modifier.padding(top = 56.dp),
            )
        } else {
            LazyColumn(modifier = Modifier.fillMaxSize(), contentPadding = PaddingValues(top = 6.dp, bottom = 24.dp)) {
                items(users, key = { it.uid }) { user ->
                    val isFollowing = user.uid in following
                    val isMe = me?.uid == user.uid
                    var busy by remember { mutableStateOf(false) }
                    UserRow(
                        user = user,
                        subtitle = "@${user.username}",
                        onClick = { if (user.username.isNotEmpty()) onOpenProfile(user.username) },
                        trailing = {
                            if (!isMe) {
                                val primary = !isFollowing
                                Box(
                                    modifier = Modifier.clip(RoundedCornerShape(50))
                                        .background(if (primary) c.cobalt else c.surface2)
                                        .clickable(enabled = !busy) {
                                            val my = me ?: return@clickable
                                            busy = true
                                            scope.launch {
                                                try {
                                                    val res = vm.container.userRepository.setFollow(user.uid, !isFollowing)
                                                    if (res.following) {
                                                        vm.container.socialRepository.pushNotification(
                                                            user.uid,
                                                            mapOf(
                                                                "type" to "follow",
                                                                "actorUid" to my.uid,
                                                                "actor" to my.asAuthor.toMap(),
                                                                "text" to "started following you",
                                                            ),
                                                        )
                                                    }
                                                } catch (e: Exception) {
                                                    context.toast(friendlyError(e, "Could not update follow."))
                                                } finally {
                                                    busy = false
                                                }
                                            }
                                        }.padding(horizontal = 12.dp, vertical = 7.dp),
                                ) {
                                    Text(
                                        if (isFollowing) "Following" else "Follow",
                                        color = if (primary) Color.White else c.ink,
                                        fontSize = 12.sp,
                                        fontWeight = FontWeight.Bold,
                                    )
                                }
                            }
                        },
                    )
                }
            }
        }
    }
}
