@file:OptIn(ExperimentalLayoutApi::class)

package com.devsocio.devsocio.ui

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
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.AutoAwesome
import androidx.compose.material.icons.outlined.Bookmark
import androidx.compose.material.icons.outlined.BookmarkBorder
import androidx.compose.material.icons.outlined.ChatBubbleOutline
import androidx.compose.material.icons.outlined.ContentCopy
import androidx.compose.material.icons.outlined.DeleteOutline
import androidx.compose.material.icons.outlined.Favorite
import androidx.compose.material.icons.outlined.FavoriteBorder
import androidx.compose.material.icons.outlined.Flag
import androidx.compose.material.icons.outlined.Link
import androidx.compose.material.icons.outlined.MoreHoriz
import androidx.compose.material.icons.outlined.Repeat
import androidx.compose.material.icons.outlined.Share
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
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
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import coil.compose.SubcomposeAsyncImage
import com.devsocio.devsocio.AppViewModel
import com.devsocio.devsocio.core.Post
import com.devsocio.devsocio.core.buildPostShareText
import com.devsocio.devsocio.core.extractFirstUrl
import com.devsocio.devsocio.core.friendlyError
import com.devsocio.devsocio.core.paperColors
import com.devsocio.devsocio.core.postTypeFor
import com.devsocio.devsocio.core.timeAgo
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

@Composable
fun LinkPreviewCard(text: String, modifier: Modifier = Modifier) {
    val c = paperColors()
    val context = LocalContext.current
    val vm = LocalAppViewModel.current
    val url = remember(text) { extractFirstUrl(text) } ?: return
    var preview by remember(url) { mutableStateOf<com.devsocio.devsocio.core.LinkPreviewData?>(null) }
    var loading by remember(url) { mutableStateOf(true) }
    LaunchedEffect(url) {
        loading = true
        delay(600)
        preview = vm.container.linkPreviewClient.fetch(url)
        loading = false
    }
    val data = preview
    if (loading) {
        Row(
            modifier = modifier.fillMaxWidth().padding(top = 8.dp).clip(RoundedCornerShape(12.dp)).background(c.surface2).padding(14.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            CircularProgressIndicator(modifier = Modifier.size(16.dp), color = c.muted, strokeWidth = 2.dp)
            Text("Loading link preview...", color = c.muted, fontSize = 12.sp)
        }
        return
    }
    if (data == null || !data.hasData) return
    Column(
        modifier = modifier.fillMaxWidth().padding(top = 10.dp).clip(RoundedCornerShape(14.dp)).background(c.surface2)
            .border(1.dp, c.border, RoundedCornerShape(14.dp)).clickable { openExternal(context, url) },
    ) {
        if (!data.imageUrl.isNullOrEmpty()) {
            SubcomposeAsyncImage(
                model = data.imageUrl,
                contentDescription = null,
                contentScale = ContentScale.Crop,
                modifier = Modifier.fillMaxWidth().height(150.dp),
                loading = { Box(Modifier.fillMaxWidth().height(150.dp).background(c.surface3)) },
                error = { Box(Modifier.fillMaxWidth().height(150.dp).background(c.surface3)) },
            )
        }
        Column(modifier = Modifier.padding(12.dp)) {
            if (!data.title.isNullOrEmpty()) {
                Text(data.title, color = c.ink, fontWeight = FontWeight.SemiBold, fontSize = 14.sp, maxLines = 2, overflow = TextOverflow.Ellipsis, lineHeight = 19.sp)
            }
            if (!data.description.isNullOrEmpty()) {
                Spacer(Modifier.height(4.dp))
                Text(data.description, color = c.muted, fontSize = 12.sp, maxLines = 2, overflow = TextOverflow.Ellipsis, lineHeight = 17.sp)
            }
            Spacer(Modifier.height(8.dp))
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                Icon(Icons.Outlined.Link, contentDescription = null, tint = c.tangerine, modifier = Modifier.size(12.dp))
                Text(data.siteName ?: url, color = c.tangerine, fontSize = 11.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
            }
        }
    }
}

@Composable
private fun ActionItem(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    label: String? = null,
    tint: Color,
    onClick: (() -> Unit)?,
) {
    Row(
        modifier = Modifier.clip(RoundedCornerShape(8.dp)).then(if (onClick != null) Modifier.clickable(onClick = onClick) else Modifier).padding(horizontal = 8.dp, vertical = 6.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(icon, contentDescription = label, tint = tint, modifier = Modifier.size(19.dp))
        if (label != null) {
            Spacer(Modifier.width(4.dp))
            Text(label, color = tint, fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
        }
    }
}

@Composable
fun PostCard(
    vm: AppViewModel,
    post: Post,
    onOpenPost: () -> Unit,
    onOpenProfile: (String) -> Unit,
    onHashtag: ((String) -> Unit)? = null,
    modifier: Modifier = Modifier,
) {
    val c = paperColors()
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val clipboard = LocalClipboardManager.current

    val me by vm.profile.collectAsStateWithLifecycle()
    val myLikes by vm.myLikes.collectAsStateWithLifecycle()
    val mySaves by vm.mySaves.collectAsStateWithLifecycle()
    val following by vm.myFollowing.collectAsStateWithLifecycle()
    val admin by vm.adminClaim.collectAsStateWithLifecycle()

    val liked = post.postId in myLikes
    val saved = post.postId in mySaves
    val isFollowing = post.authorUid in following
    val isMine = me?.uid == post.authorUid
    val canModerate = isMine || admin
    val pt = postTypeFor(post.type)

    var menuOpen by remember { mutableStateOf(false) }
    var showImage by remember { mutableStateOf(false) }
    var showDelete by remember { mutableStateOf(false) }
    var showReport by remember { mutableStateOf(false) }
    var aiLoading by remember { mutableStateOf(false) }
    var aiResult by remember(post.postId) { mutableStateOf<String?>(null) }

    fun toast(msg: String) = context.toast(msg)

    fun toggleLike() {
        val user = me ?: return
        scope.launch {
            try {
                vm.container.postRepository.setLike(post.postId, user.uid, !liked)
                if (!liked && post.authorUid != user.uid) {
                    vm.container.socialRepository.pushNotification(
                        post.authorUid,
                        mapOf(
                            "type" to "like",
                            "actorUid" to user.uid,
                            "actor" to user.asAuthor.toMap(),
                            "text" to "liked your post",
                            "postId" to post.postId,
                        ),
                    )
                }
            } catch (e: Exception) {
                toast(friendlyError(e, "Could not update like."))
            }
        }
    }

    fun analyze() {
        if (aiLoading) return
        aiLoading = true
        scope.launch {
            try {
                aiResult = vm.container.aiClient.analyzePost(post.type, post.content)
            } catch (_: Exception) {
                toast("AI is unavailable right now.")
            } finally {
                aiLoading = false
            }
        }
    }

    PaperCard(modifier = modifier, padding = PaddingValues(14.dp)) {
        // Header
        Row(verticalAlignment = Alignment.CenterVertically) {
            Avatar(
                url = post.author.avatar,
                name = post.author.displayName.ifEmpty { post.author.username },
                size = 42.dp,
                onClick = { if (post.author.username.isNotEmpty()) onOpenProfile(post.author.username) },
            )
            Spacer(Modifier.width(10.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    post.author.displayName.ifEmpty { post.author.username.ifEmpty { "Developer" } },
                    color = c.ink,
                    fontWeight = FontWeight.Bold,
                    fontSize = 14.sp,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text("@${post.author.username}", color = c.muted, fontSize = 12.sp, maxLines = 1)
                    post.createdAtMillis?.let { millis ->
                        Text(" · ${timeAgo(millis)}", color = c.muted, fontSize = 12.sp)
                    }
                }
            }
            if (me != null && !isMine && !isFollowing) {
                TextButton(
                    onClick = {
                        val user = me ?: return@TextButton
                        scope.launch {
                            try {
                                val res = vm.container.userRepository.setFollow(post.authorUid, true)
                                if (res.following) {
                                    vm.container.socialRepository.pushNotification(
                                        post.authorUid,
                                        mapOf(
                                            "type" to "follow",
                                            "actorUid" to user.uid,
                                            "actor" to user.asAuthor.toMap(),
                                            "text" to "started following you",
                                        ),
                                    )
                                }
                            } catch (e: Exception) {
                                toast(friendlyError(e, "Could not follow right now."))
                            }
                        }
                    },
                    contentPadding = PaddingValues(horizontal = 8.dp),
                ) {
                    Text("Follow", color = c.cobalt, fontWeight = FontWeight.Bold, fontSize = 13.sp)
                }
            }
            Box {
                IconButton(onClick = { menuOpen = true }, modifier = Modifier.size(36.dp)) {
                    Icon(Icons.Outlined.MoreHoriz, contentDescription = "More options", tint = c.muted)
                }
                DropdownMenu(expanded = menuOpen, onDismissRequest = { menuOpen = false }, containerColor = c.surface) {
                    DropdownMenuItem(
                        text = { Text("Share", color = c.ink, fontSize = 14.sp) },
                        leadingIcon = { Icon(Icons.Outlined.Share, contentDescription = null, tint = c.muted, modifier = Modifier.size(19.dp)) },
                        onClick = {
                            menuOpen = false
                            shareText(context, "${buildPostShareText(post.type, post.content, post.postId)}")
                        },
                    )
                    DropdownMenuItem(
                        text = { Text("Copy text", color = c.ink, fontSize = 14.sp) },
                        leadingIcon = { Icon(Icons.Outlined.ContentCopy, contentDescription = null, tint = c.muted, modifier = Modifier.size(19.dp)) },
                        onClick = {
                            menuOpen = false
                            clipboard.setText(AnnotatedString(post.content))
                            toast("Copied to clipboard.")
                        },
                    )
                    if (me != null && !isMine) {
                        DropdownMenuItem(
                            text = { Text("Report", color = c.ink, fontSize = 14.sp) },
                            leadingIcon = { Icon(Icons.Outlined.Flag, contentDescription = null, tint = c.muted, modifier = Modifier.size(19.dp)) },
                            onClick = {
                                menuOpen = false
                                showReport = true
                            },
                        )
                    }
                    if (canModerate) {
                        DropdownMenuItem(
                            text = { Text("Delete", color = c.danger, fontSize = 14.sp) },
                            leadingIcon = { Icon(Icons.Outlined.DeleteOutline, contentDescription = null, tint = c.danger, modifier = Modifier.size(19.dp)) },
                            onClick = {
                                menuOpen = false
                                showDelete = true
                            },
                        )
                    }
                }
            }
        }

        Spacer(Modifier.height(10.dp))
        TypeBadge(pt)
        Spacer(Modifier.height(10.dp))

        // Content
        if (post.type == "Code Snippet" && post.content.isNotEmpty()) {
            Column(
                modifier = Modifier.fillMaxWidth().clip(RoundedCornerShape(12.dp)).background(Color(0xFF17161A)).padding(12.dp),
            ) {
                if (!post.language.isNullOrBlank()) {
                    Text(
                        post.language.uppercase(),
                        color = Color(0xFF9DA7B8),
                        fontFamily = FontFamily.Monospace,
                        fontSize = 10.sp,
                        fontWeight = FontWeight.Bold,
                        letterSpacing = 1.sp,
                        modifier = Modifier.padding(bottom = 8.dp),
                    )
                }
                Text(
                    post.content,
                    color = Color(0xFFEDEBE4),
                    fontFamily = FontFamily.Monospace,
                    fontSize = 12.5.sp,
                    lineHeight = 19.sp,
                    modifier = Modifier.horizontalScroll(rememberScrollState()),
                )
            }
        } else if (post.content.isNotEmpty()) {
            LinkifiedText(
                text = post.content,
                style = MaterialTheme.typography.bodyLarge,
                onHashtag = onHashtag,
                onMention = { handle -> onOpenProfile(handle) },
            )
        }
        if (post.content.isNotEmpty()) LinkPreviewCard(post.content)

        // Quoted repost
        post.repostOf?.let { repost ->
            Spacer(Modifier.height(10.dp))
            Column(
                modifier = Modifier.fillMaxWidth().clip(RoundedCornerShape(12.dp)).background(c.surface2).border(1.dp, c.border, RoundedCornerShape(12.dp)).padding(11.dp),
            ) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                    Icon(Icons.Outlined.Repeat, contentDescription = null, tint = c.muted, modifier = Modifier.size(13.dp))
                    Text(
                        "@${repost.author?.username ?: "unknown"}",
                        color = c.muted,
                        fontSize = 12.sp,
                        fontWeight = FontWeight.SemiBold,
                    )
                }
                Spacer(Modifier.height(4.dp))
                Text(repost.content, color = c.inkSoft, fontSize = 13.5.sp, maxLines = 4, overflow = TextOverflow.Ellipsis, lineHeight = 19.sp)
            }
        }

        // Image
        if (!post.imageUrl.isNullOrEmpty()) {
            Spacer(Modifier.height(10.dp))
            SubcomposeAsyncImage(
                model = post.imageUrl,
                contentDescription = "Post image",
                contentScale = ContentScale.Crop,
                modifier = Modifier.fillMaxWidth().height(210.dp).clip(RoundedCornerShape(14.dp)).clickable { showImage = true },
                loading = { Box(Modifier.fillMaxWidth().height(210.dp).background(c.surface2), contentAlignment = Alignment.Center) { CircularProgressIndicator(modifier = Modifier.size(22.dp), color = c.muted, strokeWidth = 2.dp) } },
                error = { Box(Modifier.fillMaxWidth().height(210.dp).background(c.surface2), contentAlignment = Alignment.Center) { Text("Couldn't load image", color = c.muted, fontSize = 12.sp) } },
            )
        }

        // Hashtags
        if (post.hashtags.isNotEmpty()) {
            Spacer(Modifier.height(10.dp))
            Row(modifier = Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                post.hashtags.forEach { h ->
                    Text(
                        h,
                        color = c.tangerine,
                        fontSize = 13.sp,
                        fontWeight = FontWeight.SemiBold,
                        modifier = Modifier.then(if (onHashtag != null) Modifier.clip(RoundedCornerShape(6.dp)).clickable { onHashtag(h) } else Modifier),
                    )
                }
            }
        }

        // AI result
        val result = aiResult
        if (result != null) {
            Spacer(Modifier.height(10.dp))
            Row(
                modifier = Modifier.fillMaxWidth().clip(RoundedCornerShape(12.dp)).background(c.cobaltTint).border(1.dp, c.cobalt.copy(alpha = 0.25f), RoundedCornerShape(12.dp)).padding(11.dp),
            ) {
                Icon(Icons.Outlined.AutoAwesome, contentDescription = null, tint = c.cobalt, modifier = Modifier.size(17.dp))
                Spacer(Modifier.width(8.dp))
                Text(result, color = c.ink, fontSize = 13.sp, lineHeight = 19.sp, modifier = Modifier.weight(1f))
            }
        }

        Spacer(Modifier.height(8.dp))
        // Actions
        Row(verticalAlignment = Alignment.CenterVertically) {
            ActionItem(
                icon = if (liked) Icons.Outlined.Favorite else Icons.Outlined.FavoriteBorder,
                label = "${post.likes}",
                tint = if (liked) c.danger else c.muted,
                onClick = if (me != null) ({ toggleLike() }) else null,
            )
            Spacer(Modifier.width(4.dp))
            ActionItem(Icons.Outlined.ChatBubbleOutline, "${post.commentsCount}", c.muted, onOpenPost)
            Spacer(Modifier.width(4.dp))
            ActionItem(
                icon = Icons.Outlined.AutoAwesome,
                label = if (aiLoading) "..." else "AI",
                tint = c.cobalt,
                onClick = if (aiLoading) null else ({ analyze() }),
            )
            Spacer(Modifier.weight(1f))
            ActionItem(
                icon = if (saved) Icons.Outlined.Bookmark else Icons.Outlined.BookmarkBorder,
                tint = if (saved) c.warning else c.muted,
                onClick = if (me != null) ({
                    val user = me ?: return@ActionItem
                    scope.launch {
                        try {
                            vm.container.userRepository.setSave(user.uid, post.postId, !saved)
                        } catch (e: Exception) {
                            toast(friendlyError(e, "Could not update saved posts."))
                        }
                    }
                }) else null,
            )
        }
    }

    if (showImage && !post.imageUrl.isNullOrEmpty()) {
        FullScreenImage(url = post.imageUrl!!, onDismiss = { showImage = false })
    }
    if (showDelete) {
        ConfirmDialog(
            title = "Delete post?",
            message = "This will permanently remove this post. This can't be undone.",
            confirmLabel = "Delete",
            destructive = true,
            onConfirm = {
                scope.launch {
                    try {
                        vm.container.postRepository.deletePost(post.postId)
                        toast("Post deleted.")
                    } catch (e: Exception) {
                        toast(friendlyError(e, "Could not delete post."))
                    }
                }
            },
            onDismiss = { showDelete = false },
        )
    }
    if (showReport) {
        ConfirmDialog(
            title = "Report this post?",
            message = "Reports are reviewed by moderators. Submit this post for review?",
            confirmLabel = "Report",
            onConfirm = {
                scope.launch {
                    try {
                        vm.container.socialRepository.reportContent(
                            mapOf(
                                "targetType" to "post",
                                "targetId" to post.postId,
                                "reason" to "Reported post",
                                "details" to "Reported from the feed",
                            ),
                        )
                        toast("Report submitted. Thanks.")
                    } catch (e: Exception) {
                        toast(friendlyError(e, "Could not submit report."))
                    }
                }
            },
            onDismiss = { showReport = false },
        )
    }
}
