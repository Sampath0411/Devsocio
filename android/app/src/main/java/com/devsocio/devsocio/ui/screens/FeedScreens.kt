@file:OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)

package com.devsocio.devsocio.ui.screens

import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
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
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material.icons.outlined.AutoAwesome
import androidx.compose.material.icons.outlined.ChevronLeft
import androidx.compose.material.icons.outlined.ChevronRight
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.CloudOff
import androidx.compose.material.icons.outlined.DynamicFeed
import androidx.compose.material.icons.outlined.Image
import androidx.compose.material.icons.outlined.MonetizationOn
import androidx.compose.material.icons.outlined.Notifications
import androidx.compose.material.icons.outlined.Upload
import androidx.compose.material3.Badge
import androidx.compose.material3.BadgedBox
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import coil.compose.SubcomposeAsyncImage
import com.devsocio.devsocio.AppViewModel
import com.devsocio.devsocio.core.Constants
import com.devsocio.devsocio.core.POST_TYPES
import com.devsocio.devsocio.core.Story
import com.devsocio.devsocio.core.friendlyError
import com.devsocio.devsocio.core.parseHashtags
import com.devsocio.devsocio.core.paperColors
import com.devsocio.devsocio.core.timeAgo
import com.devsocio.devsocio.core.validHttpsImageUrl
import com.devsocio.devsocio.ui.AppLogo
import com.devsocio.devsocio.ui.AppTextField
import com.devsocio.devsocio.ui.Avatar
import com.devsocio.devsocio.ui.EmptyState
import com.devsocio.devsocio.ui.PaperCard
import com.devsocio.devsocio.ui.Pill
import com.devsocio.devsocio.ui.PostCard
import com.devsocio.devsocio.ui.PrimaryButton
import com.devsocio.devsocio.ui.SecondaryButton
import com.devsocio.devsocio.ui.SectionLabel
import com.devsocio.devsocio.ui.toast
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

@Composable
fun FeedScreen(
    vm: AppViewModel,
    onOpenNotifications: () -> Unit,
    onOpenCredits: () -> Unit,
    onOpenPost: (String) -> Unit,
    onOpenProfile: (String) -> Unit,
    onHashtag: (String) -> Unit,
) {
    val c = paperColors()
    val context = LocalContext.current
    val feed by vm.feed.collectAsStateWithLifecycle()
    val me by vm.profile.collectAsStateWithLifecycle()
    val unread by vm.unreadCount.collectAsStateWithLifecycle()
    var showCreate by remember { mutableStateOf(false) }
    var storyViewer by remember { mutableStateOf<List<Story>?>(null) }
    var showStorySheet by remember { mutableStateOf(false) }

    Column(modifier = Modifier.fillMaxSize().background(c.bg)) {
        // Header
        Column(modifier = Modifier.fillMaxWidth().background(c.bg).statusBarsPadding()) {
            Row(
                modifier = Modifier.fillMaxWidth().height(58.dp).padding(horizontal = 16.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Row(
                    modifier = Modifier
                        .clip(RoundedCornerShape(10.dp))
                        .clickable(enabled = me?.username?.isNotEmpty() == true) {
                            me?.username?.takeIf { it.isNotEmpty() }?.let(onOpenProfile)
                        }
                        .padding(end = 8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    AppLogo(size = 32)
                    Spacer(Modifier.width(9.dp))
                    Column {
                        Text("DevSocio", fontWeight = FontWeight.Bold, fontSize = 20.sp, color = c.ink, letterSpacing = (-0.3).sp)
                        Text("build in public", color = c.muted, fontSize = 10.5.sp, fontFamily = FontFamily.Monospace)
                    }
                }
                Spacer(Modifier.weight(1f))
                IconButton(onClick = onOpenNotifications) {
                    BadgedBox(badge = {
                        if (unread > 0) {
                            Badge(containerColor = c.tangerine, contentColor = Color.White) {
                                Text(if (unread > 99) "99+" else "$unread", fontSize = 9.sp)
                            }
                        }
                    }) {
                        Icon(Icons.Outlined.Notifications, contentDescription = "Activity", tint = c.ink)
                    }
                }
                IconButton(onClick = onOpenCredits) {
                    Icon(Icons.Outlined.MonetizationOn, contentDescription = "Credits", tint = c.warning)
                }
            }
            Box(Modifier.fillMaxWidth().height(1.dp).background(c.border))
        }

        Box(modifier = Modifier.weight(1f).fillMaxWidth()) {
            LazyColumn(modifier = Modifier.fillMaxSize(), contentPadding = PaddingValues(bottom = 96.dp)) {
                item {
                    StoriesBar(
                        vm = vm,
                        onAddStory = { showStorySheet = true },
                        onOpenStories = { storyViewer = it },
                    )
                    Box(Modifier.fillMaxWidth().height(1.dp).background(c.border))
                }
                if (feed.isEmpty()) {
                    item {
                        EmptyState(
                            icon = Icons.Outlined.DynamicFeed,
                            title = "Your feed is empty",
                            subtitle = "Be the first to post, or follow some developers from Explore.",
                            modifier = Modifier.padding(top = 48.dp),
                        )
                    }
                } else {
                    items(feed, key = { it.postId }) { post ->
                        PostCard(
                            vm = vm,
                            post = post,
                            onOpenPost = { onOpenPost(post.postId) },
                            onOpenProfile = onOpenProfile,
                            onHashtag = onHashtag,
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
                        )
                    }
                }
            }
            if (me != null) {
                FloatingActionButton(
                    onClick = { showCreate = true },
                    containerColor = c.cobalt,
                    contentColor = Color.White,
                    shape = RoundedCornerShape(16.dp),
                    modifier = Modifier.align(Alignment.BottomEnd).padding(18.dp),
                ) {
                    Icon(Icons.Filled.Add, contentDescription = "Create post")
                }
            }
        }
    }

    if (showCreate) {
        val user = me
        if (user != null) {
            CreatePostSheet(vm = vm, onDismiss = { showCreate = false })
        } else {
            showCreate = false
        }
    }
    if (showStorySheet) {
        NewStorySheet(vm = vm, onDismiss = { showStorySheet = false })
    }
    storyViewer?.let { list ->
        StoryViewerDialog(stories = list, vm = vm, onDismiss = { storyViewer = null })
    }
}

// ---------------- Stories ----------------

@Composable
private fun StoriesBar(vm: AppViewModel, onAddStory: () -> Unit, onOpenStories: (List<Story>) -> Unit) {
    val c = paperColors()
    val me by vm.profile.collectAsStateWithLifecycle()
    val stories by vm.stories.collectAsStateWithLifecycle()
    val groups = remember(stories) { stories.groupBy { it.authorUid }.values.toList() }
    LazyRow(
        modifier = Modifier.fillMaxWidth().padding(vertical = 10.dp),
        contentPadding = PaddingValues(horizontal = 12.dp),
        horizontalArrangement = Arrangement.spacedBy(4.dp),
    ) {
        if (me != null) {
            item {
                StoryBubble(
                    avatar = me?.avatar ?: "",
                    name = me?.displayName ?: "You",
                    label = "Your story",
                    isAdd = true,
                    onClick = onAddStory,
                )
            }
        }
        items(groups) { group ->
            val first = group.first()
            StoryBubble(
                avatar = first.author.avatar,
                name = first.author.displayName.ifEmpty { first.author.username },
                label = first.author.username,
                isAdd = false,
                onClick = { onOpenStories(group) },
            )
        }
    }
}

@Composable
private fun StoryBubble(avatar: String, name: String, label: String, isAdd: Boolean, onClick: () -> Unit) {
    val c = paperColors()
    Column(
        modifier = Modifier.width(72.dp).clip(RoundedCornerShape(12.dp)).clickable(onClick = onClick).padding(vertical = 2.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Box {
            Box(
                modifier = Modifier.border(2.dp, if (isAdd) c.border else c.cobalt.copy(alpha = 0.55f), CircleShape).padding(3.dp),
            ) {
                Avatar(url = avatar, name = name, size = 54.dp)
            }
            if (isAdd) {
                Box(
                    modifier = Modifier.align(Alignment.BottomEnd).size(20.dp).clip(CircleShape).background(c.cobalt).border(2.dp, c.bg, CircleShape),
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(Icons.Outlined.Add, contentDescription = "Add story", tint = Color.White, modifier = Modifier.size(12.dp))
                }
            }
        }
        Spacer(Modifier.height(5.dp))
        Text(label, color = c.inkSoft, fontSize = 11.sp, maxLines = 1, overflow = TextOverflow.Ellipsis, textAlign = TextAlign.Center)
    }
}

@Composable
private fun NewStorySheet(vm: AppViewModel, onDismiss: () -> Unit) {
    val c = paperColors()
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val me by vm.profile.collectAsStateWithLifecycle()
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    var text by remember { mutableStateOf("") }
    var posting by remember { mutableStateOf(false) }

    ModalBottomSheet(onDismissRequest = onDismiss, sheetState = sheetState, containerColor = c.surface) {
        Column(modifier = Modifier.fillMaxWidth().padding(horizontal = 20.dp).padding(bottom = 22.dp).imePadding()) {
            Text("New story", style = MaterialTheme.typography.headlineMedium, color = c.ink)
            Spacer(Modifier.height(4.dp))
            Text("Disappears in 24 hours", color = c.muted, fontSize = 13.sp)
            Spacer(Modifier.height(16.dp))
            AppTextField(
                value = text,
                onValueChange = { if (it.length <= 500) text = it },
                label = "What are you building?",
                singleLine = false,
                minLines = 3,
                supportingText = if (text.length > 450) "${text.length}/500" else null,
            )
            Spacer(Modifier.height(14.dp))
            PrimaryButton(
                text = "Share story",
                onClick = {
                    val user = me ?: return@PrimaryButton
                    val clean = text.trim()
                    if (clean.isEmpty()) {
                        context.toast("Write something first.")
                        return@PrimaryButton
                    }
                    posting = true
                    scope.launch {
                        try {
                            vm.container.socialRepository.createStory(
                                mapOf(
                                    "authorUid" to user.uid,
                                    "author" to user.asAuthor.toMap(),
                                    "text" to clean,
                                    "imageUrl" to null,
                                ),
                            )
                            context.toast("Story shared!")
                            onDismiss()
                        } catch (e: Exception) {
                            context.toast(friendlyError(e, "Could not share story."))
                        } finally {
                            posting = false
                        }
                    }
                },
                modifier = Modifier.fillMaxWidth(),
                loading = posting,
            )
        }
    }
}

@Composable
private fun StoryViewerDialog(stories: List<Story>, vm: AppViewModel, onDismiss: () -> Unit) {
    if (stories.isEmpty()) {
        onDismiss()
        return
    }
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val me by vm.profile.collectAsStateWithLifecycle()
    var index by remember { mutableIntStateOf(0) }
    var progress by remember { mutableFloatStateOf(0f) }
    val story = stories.getOrNull(index.coerceIn(0, stories.lastIndex)) ?: return

    LaunchedEffect(index) {
        progress = 0f
        vm.profile.value?.let { user ->
            vm.container.socialRepository.markStoryViewed(story.storyId, user.uid)
        }
        while (progress < 1f) {
            delay(50)
            progress = (progress + 0.01f).coerceAtMost(1f)
        }
        if (index + 1 < stories.size) index += 1 else onDismiss()
    }

    Dialog(onDismissRequest = onDismiss, properties = DialogProperties(usePlatformDefaultWidth = false)) {
        Box(modifier = Modifier.fillMaxSize().background(Color(0xFF0E0D0C))) {
            Column(modifier = Modifier.fillMaxSize().statusBarsPadding().navigationBarsPadding()) {
                // Progress segments
                Row(
                    modifier = Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 8.dp),
                    horizontalArrangement = Arrangement.spacedBy(4.dp),
                ) {
                    stories.forEachIndexed { i, _ ->
                        Box(modifier = Modifier.weight(1f).height(3.dp).clip(RoundedCornerShape(2.dp)).background(Color.White.copy(alpha = 0.25f))) {
                            val fraction = when {
                                i < index -> 1f
                                i == index -> progress
                                else -> 0f
                            }
                            Box(modifier = Modifier.fillMaxWidth(fraction).height(3.dp).background(Color.White))
                        }
                    }
                }
                // Header
                Row(
                    modifier = Modifier.fillMaxWidth().padding(horizontal = 14.dp, vertical = 4.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Avatar(url = story.author.avatar, name = story.author.username, size = 34.dp)
                    Spacer(Modifier.width(9.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Text(story.author.displayName.ifEmpty { story.author.username }, color = Color.White, fontWeight = FontWeight.Bold, fontSize = 13.sp)
                        Row {
                            Text("@${story.author.username}", color = Color.White.copy(alpha = 0.65f), fontSize = 11.sp)
                            story.createdAtMillis?.let { Text(" · ${timeAgo(it)}", color = Color.White.copy(alpha = 0.65f), fontSize = 11.sp) }
                        }
                    }
                    IconButton(onClick = onDismiss) {
                        Icon(Icons.Outlined.Close, contentDescription = "Close story", tint = Color.White)
                    }
                }
                // Body
                val gradients = listOf(
                    listOf(Color(0xFF2743F0), Color(0xFF121A5C)),
                    listOf(Color(0xFFFF5A2B), Color(0xFF8A2410)),
                    listOf(Color(0xFF161513), Color(0xFF2743F0)),
                    listOf(Color(0xFF0B7A45), Color(0xFF0B3B4A)),
                )
                val gradient = gradients[(story.storyId.hashCode().let { if (it < 0) -it else it }) % gradients.size]
                Box(
                    modifier = Modifier.weight(1f).fillMaxWidth().padding(horizontal = 16.dp, vertical = 10.dp).clip(RoundedCornerShape(22.dp)).background(Brush.linearGradient(gradient)),
                    contentAlignment = Alignment.Center,
                ) {
                    if (!story.imageUrl.isNullOrEmpty()) {
                        SubcomposeAsyncImage(
                            model = story.imageUrl,
                            contentDescription = "Story image",
                            contentScale = ContentScale.Crop,
                            modifier = Modifier.fillMaxSize(),
                            loading = {},
                            error = {},
                        )
                    }
                    if (story.text.isNotBlank()) {
                        Box(modifier = Modifier.fillMaxSize().background(Color.Black.copy(alpha = if (!story.imageUrl.isNullOrEmpty()) 0.35f else 0f)).padding(24.dp), contentAlignment = Alignment.Center) {
                            Text(
                                story.text,
                                color = Color.White,
                                fontFamily = FontFamily.Serif,
                                fontWeight = FontWeight.Bold,
                                fontSize = 26.sp,
                                lineHeight = 34.sp,
                                textAlign = TextAlign.Center,
                            )
                        }
                    }
                }
                // Reactions + navigation
                Row(
                    modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 6.dp),
                    horizontalArrangement = Arrangement.Center,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Constants.STORY_REACTIONS.forEach { emoji ->
                        Box(
                            modifier = Modifier.padding(horizontal = 3.dp).size(42.dp).clip(CircleShape).background(Color.White.copy(alpha = 0.12f)).clickable {
                                val uid = me?.uid ?: return@clickable
                                scope.launch {
                                    try {
                                        vm.container.socialRepository.reactToStory(story.storyId, emoji, uid)
                                        context.toast("Reaction sent")
                                    } catch (_: Exception) {
                                        context.toast("Could not send reaction.")
                                    }
                                }
                            },
                            contentAlignment = Alignment.Center,
                        ) {
                            Text(emoji, fontSize = 20.sp)
                        }
                    }
                }
                Row(
                    modifier = Modifier.fillMaxWidth().padding(horizontal = 18.dp).padding(bottom = 10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text("${story.viewers.size} views", color = Color.White.copy(alpha = 0.5f), fontSize = 11.sp)
                    Spacer(Modifier.weight(1f))
                    IconButton(onClick = { if (index > 0) index -= 1 }, enabled = index > 0) {
                        Icon(Icons.Outlined.ChevronLeft, contentDescription = "Previous", tint = Color.White.copy(alpha = if (index > 0) 0.9f else 0.3f))
                    }
                    IconButton(onClick = { if (index + 1 < stories.size) index += 1 else onDismiss() }) {
                        Icon(Icons.Outlined.ChevronRight, contentDescription = "Next", tint = Color.White.copy(alpha = 0.9f))
                    }
                }
            }
        }
    }
}

// ---------------- Create post ----------------

@Composable
private fun CreatePostSheet(vm: AppViewModel, onDismiss: () -> Unit) {
    val c = paperColors()
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val me by vm.profile.collectAsStateWithLifecycle()
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)

    var type by remember { mutableStateOf(POST_TYPES.first().label) }
    var content by remember { mutableStateOf("") }
    var imageUrl by remember { mutableStateOf("") }
    var aiPreview by remember { mutableStateOf<String?>(null) }
    var aiLoading by remember { mutableStateOf(false) }
    var posting by remember { mutableStateOf(false) }
    var uploading by remember { mutableStateOf(false) }

    val picker = rememberLauncherForActivityResult(ActivityResultContracts.GetContent()) { uri: Uri? ->
        if (uri != null) {
            scope.launch {
                uploading = true
                try {
                    val bytes = withContext(Dispatchers.IO) {
                        context.contentResolver.openInputStream(uri)?.use { it.readBytes() } ?: ByteArray(0)
                    }
                    imageUrl = vm.container.uploadClient.uploadBytes(bytes)
                    context.toast("Image uploaded.")
                } catch (e: Exception) {
                    context.toast(friendlyError(e, "Upload failed."))
                } finally {
                    uploading = false
                }
            }
        }
    }

    ModalBottomSheet(onDismissRequest = onDismiss, sheetState = sheetState, containerColor = c.surface) {
        Column(
            modifier = Modifier.fillMaxWidth().verticalScroll(rememberScrollState()).padding(horizontal = 20.dp).padding(bottom = 24.dp).imePadding(),
        ) {
            Text("Create post", style = MaterialTheme.typography.headlineMedium, color = c.ink)
            Spacer(Modifier.height(4.dp))
            Text("Pick a format and share what you're building.", color = c.muted, fontSize = 13.sp)
            Spacer(Modifier.height(14.dp))
            SectionLabel("Post type")
            Spacer(Modifier.height(8.dp))
            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                POST_TYPES.forEach { t ->
                    Pill(t.label, selected = type == t.label, onClick = { type = t.label }, tint = t.tint)
                }
            }
            Spacer(Modifier.height(14.dp))
            AppTextField(
                value = content,
                onValueChange = { if (it.length <= 5000) content = it },
                label = if (type == "Code Snippet") "Paste your code" else "Share code, a project, an idea... use #hashtags",
                singleLine = false,
                minLines = 5,
                supportingText = if (content.length > 4000) "${content.length}/5000" else null,
                enabled = !posting,
            )
            Spacer(Modifier.height(10.dp))
            AppTextField(
                value = imageUrl,
                onValueChange = { imageUrl = it },
                label = "Image URL (optional)",
                leadingIcon = Icons.Outlined.Image,
                enabled = !posting && !uploading,
                supportingText = if (uploading) "Uploading image..." else null,
                trailingIcon = {
                    IconButton(
                        onClick = {
                            if (!vm.container.uploadClient.enabled) {
                                context.toast("Image upload not configured - paste an image URL below.")
                            } else {
                                picker.launch("image/*")
                            }
                        },
                        enabled = !uploading && !posting,
                    ) {
                        if (uploading) CircularProgressIndicator(modifier = Modifier.size(18.dp), color = c.cobalt, strokeWidth = 2.dp)
                        else Icon(Icons.Outlined.Upload, contentDescription = "Upload image", tint = if (vm.container.uploadClient.enabled) c.cobalt else c.muted)
                    }
                },
            )
            val preview = aiPreview
            if (preview != null) {
                Spacer(Modifier.height(10.dp))
                Row(
                    modifier = Modifier.fillMaxWidth().clip(RoundedCornerShape(12.dp)).background(c.cobaltTint).border(1.dp, c.cobalt.copy(alpha = 0.25f), RoundedCornerShape(12.dp)).padding(12.dp),
                ) {
                    Icon(Icons.Outlined.AutoAwesome, contentDescription = null, tint = c.cobalt, modifier = Modifier.size(17.dp))
                    Spacer(Modifier.width(8.dp))
                    Text(preview, color = c.ink, fontSize = 13.sp, lineHeight = 19.sp, modifier = Modifier.weight(1f))
                }
            }
            Spacer(Modifier.height(14.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp), verticalAlignment = Alignment.CenterVertically) {
                SecondaryButton(
                    text = if (aiLoading) "Thinking..." else "Preview AI",
                    onClick = {
                        val text = content.trim()
                        if (text.isEmpty()) {
                            context.toast("Write something first.")
                            return@SecondaryButton
                        }
                        aiLoading = true
                        scope.launch {
                            try {
                                aiPreview = vm.container.aiClient.analyzePost(type, text)
                            } catch (_: Exception) {
                                context.toast("AI unavailable.")
                            } finally {
                                aiLoading = false
                            }
                        }
                    },
                    modifier = Modifier.weight(1f),
                    enabled = !aiLoading && !posting,
                    icon = Icons.Outlined.AutoAwesome,
                )
                PrimaryButton(
                    text = if (posting) "Posting..." else "Post",
                    onClick = {
                        val user = me ?: return@PrimaryButton
                        val text = content.trim()
                        if (text.isEmpty()) {
                            context.toast("Write something first.")
                            return@PrimaryButton
                        }
                        if (text.length > 5000) {
                            context.toast("Post is too long (max 5000 characters).")
                            return@PrimaryButton
                        }
                        if (user.banned) {
                            context.toast("Your account cannot post.")
                            return@PrimaryButton
                        }
                        val checked = validHttpsImageUrl(imageUrl, 600)
                        if (checked == "") {
                            context.toast("Image URL must be a valid https:// link.")
                            return@PrimaryButton
                        }
                        posting = true
                        scope.launch {
                            try {
                                vm.container.postRepository.createPost(
                                    mapOf(
                                        "type" to type,
                                        "content" to text,
                                        "authorUid" to user.uid,
                                        "author" to user.asAuthor.toMap(),
                                        "imageUrl" to checked,
                                        "tags" to user.techStack.take(2),
                                        "hashtags" to parseHashtags(text),
                                    ),
                                )
                                var awarded = 0
                                try {
                                    awarded = vm.container.creditsApi.postReward().optInt("awarded", 0)
                                } catch (_: Exception) { /* reward is best-effort */ }
                                context.toast(if (awarded > 0) "Posted! +$awarded credits" else "Posted!")
                                onDismiss()
                            } catch (e: Exception) {
                                context.toast(friendlyError(e, "Failed to post."))
                            } finally {
                                posting = false
                            }
                        }
                    },
                    modifier = Modifier.weight(1f),
                    loading = posting,
                    enabled = !posting && !uploading,
                )
            }
        }
    }
}
