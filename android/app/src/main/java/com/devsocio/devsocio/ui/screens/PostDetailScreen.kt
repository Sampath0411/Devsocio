package com.devsocio.devsocio.ui.screens

import androidx.compose.foundation.background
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
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.Send
import androidx.compose.material.icons.outlined.ChatBubbleOutline
import androidx.compose.material.icons.outlined.Favorite
import androidx.compose.material.icons.outlined.FavoriteBorder
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.devsocio.devsocio.AppViewModel
import com.devsocio.devsocio.core.AppUser
import com.devsocio.devsocio.core.Comment
import com.devsocio.devsocio.core.Post
import com.devsocio.devsocio.core.friendlyError
import com.devsocio.devsocio.core.parseMentions
import com.devsocio.devsocio.core.paperColors
import com.devsocio.devsocio.core.timeAgo
import com.devsocio.devsocio.ui.AppTextField
import com.devsocio.devsocio.ui.Avatar
import com.devsocio.devsocio.ui.EmptyState
import com.devsocio.devsocio.ui.Hairline
import com.devsocio.devsocio.ui.LinkifiedText
import com.devsocio.devsocio.ui.PostCard
import com.devsocio.devsocio.ui.SectionLabel
import com.devsocio.devsocio.ui.TopBar
import com.devsocio.devsocio.ui.toast
import kotlinx.coroutines.launch

private sealed interface PostUiState {
    data object Loading : PostUiState
    data object Missing : PostUiState
    data class Loaded(val post: Post) : PostUiState
}

@Composable
fun PostDetailScreen(
    vm: AppViewModel,
    postId: String,
    onBack: () -> Unit,
    onOpenProfile: (String) -> Unit,
    onHashtag: (String) -> Unit,
) {
    val c = paperColors()
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val container = vm.container
    val state by produceState<PostUiState>(initialValue = PostUiState.Loading, postId) {
        container.postRepository.watchPost(postId).collect { post ->
            value = if (post == null) PostUiState.Missing else PostUiState.Loaded(post)
        }
    }
    val comments by remember(postId) { container.postRepository.watchComments(postId) }
        .collectAsStateWithLifecycle(initialValue = emptyList())
    val me by vm.profile.collectAsStateWithLifecycle()
    val users by vm.users.collectAsStateWithLifecycle()
    var commentText by remember { mutableStateOf("") }
    var sending by remember { mutableStateOf(false) }

    fun sendComment(post: Post) {
        val user = me ?: return
        val text = commentText.trim()
        if (text.isEmpty()) return
        if (text.length >= 2000) {
            context.toast("Comment is too long (max 2000 characters).")
            return
        }
        if (user.banned) {
            context.toast("Your account cannot comment.")
            return
        }
        sending = true
        scope.launch {
            try {
                container.postRepository.addComment(
                    post.postId,
                    mapOf("authorUid" to user.uid, "author" to user.asAuthor.toMap(), "text" to text),
                )
                commentText = ""
                if (post.authorUid != user.uid) {
                    container.socialRepository.pushNotification(
                        post.authorUid,
                        mapOf(
                            "type" to "comment",
                            "actorUid" to user.uid,
                            "actor" to user.asAuthor.toMap(),
                            "text" to "commented on your post",
                            "postId" to post.postId,
                        ),
                    )
                }
                val notified = HashSet<String>()
                for (handle in parseMentions(text)) {
                    val hit = users.firstOrNull { it.username.lowercase() == handle } ?: continue
                    if (hit.uid != user.uid && hit.uid != post.authorUid && notified.add(hit.uid)) {
                        container.socialRepository.pushNotification(
                            hit.uid,
                            mapOf(
                                "type" to "mention",
                                "actorUid" to user.uid,
                                "actor" to user.asAuthor.toMap(),
                                "text" to "mentioned you in a comment",
                                "postId" to post.postId,
                            ),
                        )
                    }
                }
            } catch (e: Exception) {
                context.toast(friendlyError(e, "Could not post comment."))
            } finally {
                sending = false
            }
        }
    }

    Column(modifier = Modifier.fillMaxSize().background(c.bg).imePadding()) {
        TopBar(title = "Post", onBack = onBack)
        when (val s = state) {
            PostUiState.Loading -> Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                CircularProgressIndicator(color = c.cobalt, strokeWidth = 2.5.dp, modifier = Modifier.size(28.dp))
            }
            PostUiState.Missing -> EmptyState(
                icon = Icons.Outlined.ChatBubbleOutline,
                title = "This post no longer exists.",
                subtitle = "It may have been deleted by its author or a moderator.",
                modifier = Modifier.padding(top = 64.dp),
            )
            is PostUiState.Loaded -> {
                val post = s.post
                LazyColumn(modifier = Modifier.weight(1f).fillMaxWidth(), contentPadding = PaddingValues(bottom = 16.dp)) {
                    item {
                        PostCard(
                            vm = vm,
                            post = post,
                            onOpenPost = {},
                            onOpenProfile = onOpenProfile,
                            onHashtag = onHashtag,
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                        )
                    }
                    item {
                        Spacer(Modifier.height(2.dp))
                        Hairline()
                        Row(
                            modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 14.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            SectionLabel("Comments")
                            Spacer(Modifier.width(6.dp))
                            Text("${comments.size}", color = c.muted, fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
                        }
                    }
                    if (comments.isEmpty()) {
                        item {
                            EmptyState(
                                icon = Icons.Outlined.ChatBubbleOutline,
                                title = "No comments yet",
                                subtitle = "Start the conversation. Be useful, be kind.",
                                modifier = Modifier.padding(vertical = 22.dp),
                            )
                        }
                    } else {
                        items(comments, key = { it.id }) { comment ->
                            CommentTile(
                                vm = vm,
                                postId = postId,
                                comment = comment,
                                onOpenProfile = onOpenProfile,
                            )
                        }
                    }
                }
                Hairline()
                Row(
                    modifier = Modifier.fillMaxWidth().background(c.bg).navigationBarsPadding().padding(horizontal = 12.dp, vertical = 8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    AppTextField(
                        value = commentText,
                        onValueChange = { if (it.length <= 2000) commentText = it },
                        label = "Add a comment... use @mentions",
                        modifier = Modifier.weight(1f),
                        enabled = !sending,
                    )
                    IconButton(
                        onClick = { sendComment(post) },
                        enabled = !sending && commentText.isNotBlank(),
                        modifier = Modifier.size(46.dp).clip(RoundedCornerShape(12.dp)).background(if (commentText.isNotBlank() && !sending) c.cobalt else c.surface3),
                    ) {
                        if (sending) CircularProgressIndicator(modifier = Modifier.size(18.dp), color = Color.White, strokeWidth = 2.dp)
                        else Icon(Icons.AutoMirrored.Outlined.Send, contentDescription = "Send comment", tint = if (commentText.isNotBlank()) Color.White else c.muted)
                    }
                }
            }
        }
    }
}

@Composable
private fun CommentTile(vm: AppViewModel, postId: String, comment: Comment, onOpenProfile: (String) -> Unit) {
    val c = paperColors()
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val me by vm.profile.collectAsStateWithLifecycle()
    val likedIds by vm.myCommentLikes.collectAsStateWithLifecycle()
    val liked = comment.id in likedIds
    var busy by remember { mutableStateOf(false) }

    Row(modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 8.dp)) {
        Avatar(
            url = comment.author.avatar,
            name = comment.author.displayName.ifEmpty { comment.author.username },
            size = 36.dp,
            onClick = { if (comment.author.username.isNotEmpty()) onOpenProfile(comment.author.username) },
        )
        Spacer(Modifier.width(10.dp))
        Column(modifier = Modifier.weight(1f)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    comment.author.displayName.ifEmpty { comment.author.username.ifEmpty { "Developer" } },
                    color = c.ink,
                    fontWeight = FontWeight.SemiBold,
                    fontSize = 13.sp,
                    maxLines = 1,
                )
                comment.createdAtMillis?.let {
                    Text(" · ${timeAgo(it)}", color = c.muted, fontSize = 11.sp)
                }
            }
            Spacer(Modifier.height(3.dp))
            LinkifiedText(
                text = comment.text,
                style = MaterialTheme.typography.bodyMedium,
                onMention = { handle -> onOpenProfile(handle) },
            )
            Spacer(Modifier.height(4.dp))
            Row(
                modifier = Modifier.clip(RoundedCornerShape(8.dp)).clickable(enabled = me != null && !busy) {
                    val user = me ?: return@clickable
                    busy = true
                    scope.launch {
                        try {
                            vm.container.postRepository.setCommentLike(postId, comment.id, user.uid, !liked)
                        } catch (e: Exception) {
                            context.toast(friendlyError(e, "Could not update like."))
                        } finally {
                            busy = false
                        }
                    }
                }.padding(vertical = 4.dp, horizontal = 4.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(4.dp),
            ) {
                Icon(
                    if (liked) Icons.Outlined.Favorite else Icons.Outlined.FavoriteBorder,
                    contentDescription = "Like comment",
                    tint = if (liked) c.danger else c.muted,
                    modifier = Modifier.size(15.dp),
                )
                Text("${comment.likesCount}", color = if (liked) c.danger else c.muted, fontSize = 11.sp, fontWeight = FontWeight.SemiBold)
            }
        }
    }
}
