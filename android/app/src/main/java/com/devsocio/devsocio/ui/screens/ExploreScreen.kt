package com.devsocio.devsocio.ui.screens

import androidx.compose.foundation.background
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
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.Explore
import androidx.compose.material.icons.outlined.PersonSearch
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material.icons.outlined.TrendingUp
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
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
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.devsocio.devsocio.AppViewModel
import com.devsocio.devsocio.core.AppUser
import com.devsocio.devsocio.core.Post
import com.devsocio.devsocio.core.friendlyError
import com.devsocio.devsocio.core.paperColors
import com.devsocio.devsocio.core.postMatchesQuery
import com.devsocio.devsocio.ui.AppTextField
import com.devsocio.devsocio.ui.EmptyState
import com.devsocio.devsocio.ui.PaperCard
import com.devsocio.devsocio.ui.Pill
import com.devsocio.devsocio.ui.PostCard
import com.devsocio.devsocio.ui.SectionLabel
import com.devsocio.devsocio.ui.UserRow
import com.devsocio.devsocio.ui.toast
import kotlinx.coroutines.launch

private enum class ExploreFilter(val label: String) {
    ALL("All"), COLLAB("Open to collab"), COFOUNDER("Co-founder"), BUILDERS("Builders"), TRENDING("Trending")
}

@Composable
fun ExploreScreen(
    vm: AppViewModel,
    initialQuery: String = "",
    onOpenProfile: (String) -> Unit,
    onOpenPost: (String) -> Unit,
    onHashtag: (String) -> Unit,
) {
    val c = paperColors()
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val users by vm.users.collectAsStateWithLifecycle()
    val feed by vm.feed.collectAsStateWithLifecycle()
    val me by vm.profile.collectAsStateWithLifecycle()
    val following by vm.myFollowing.collectAsStateWithLifecycle()
    var query by rememberSaveable(initialQuery) { mutableStateOf(initialQuery) }
    var filter by remember { mutableStateOf(ExploreFilter.ALL) }

    val tagCounts = remember(feed) {
        val counts = HashMap<String, Int>()
        feed.forEach { p -> p.hashtags.forEach { h -> counts[h] = (counts[h] ?: 0) + 1 } }
        counts.entries.sortedByDescending { it.value }
    }

    val results = remember(users, me?.uid, query, filter) {
        val q = query.trim().lowercase()
        val filtered = users.asSequence()
            .filter { it.uid != me?.uid }
            .filter {
                q.isEmpty() || it.username.lowercase().contains(q) || it.displayName.lowercase().contains(q) ||
                    it.bio.lowercase().contains(q) || it.techStack.any { t -> t.lowercase().contains(q) }
            }
            .filter {
                when (filter) {
                    ExploreFilter.ALL -> true
                    ExploreFilter.COLLAB -> it.openToCollab
                    ExploreFilter.COFOUNDER -> it.lookingForCofounder
                    ExploreFilter.BUILDERS -> it.devLevel == "Builder"
                    ExploreFilter.TRENDING -> true
                }
            }.toList()
        if (filter == ExploreFilter.TRENDING) filtered.sortedByDescending { it.followersCount } else filtered
    }

    val postsVisible = query.isNotBlank() || filter == ExploreFilter.TRENDING
    val postResults = remember(feed, users, query, filter, postsVisible) {
        if (!postsVisible) emptyList()
        else {
            val userByUid = users.associateBy { it.uid }
            feed.asSequence()
                .filter { postMatchesQuery(it, query) }
                .filter { post ->
                    when (filter) {
                        ExploreFilter.ALL -> true
                        ExploreFilter.COLLAB -> userByUid[post.authorUid]?.openToCollab == true
                        ExploreFilter.COFOUNDER -> userByUid[post.authorUid]?.lookingForCofounder == true
                        ExploreFilter.BUILDERS -> userByUid[post.authorUid]?.devLevel == "Builder"
                        ExploreFilter.TRENDING -> true
                    }
                }
                .sortedByDescending { it.createdAtMillis ?: 0L }
                .take(if (query.isBlank()) 10 else 25)
                .toList()
        }
    }

    Column(modifier = Modifier.fillMaxSize().background(c.bg)) {
        Column(modifier = Modifier.fillMaxWidth().background(c.bg).statusBarsPadding()) {
            Row(
                modifier = Modifier.fillMaxWidth().height(58.dp).padding(horizontal = 16.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Box(modifier = Modifier.size(32.dp).clip(RoundedCornerShape(9.dp)).background(c.cobalt), contentAlignment = Alignment.Center) {
                    Icon(Icons.Outlined.Explore, contentDescription = null, tint = Color.White, modifier = Modifier.size(18.dp))
                }
                Spacer(Modifier.width(10.dp))
                Text("Explore", style = MaterialTheme.typography.headlineSmall, color = c.ink)
            }
            Box(Modifier.fillMaxWidth().height(1.dp).background(c.border))
        }

        LazyColumn(modifier = Modifier.fillMaxSize(), contentPadding = PaddingValues(bottom = 90.dp)) {
            item {
                Column(modifier = Modifier.padding(horizontal = 16.dp, vertical = 12.dp)) {
                    AppTextField(
                        value = query,
                        onValueChange = { query = it },
                        label = "Search devs, stacks, #tags",
                        leadingIcon = Icons.Outlined.Search,
                        trailingIcon = {
                            if (query.isNotEmpty()) {
                                IconButton(onClick = { query = "" }) {
                                    Icon(Icons.Outlined.Close, contentDescription = "Clear search", tint = c.muted)
                                }
                            }
                        },
                    )
                }
            }
            item {
                LazyRow(
                    contentPadding = PaddingValues(horizontal = 16.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    items(ExploreFilter.entries.toList()) { f ->
                        Pill(f.label, selected = filter == f, onClick = { filter = f })
                    }
                }
                Spacer(Modifier.height(6.dp))
            }
            if (trendingVisible(tagCounts, query)) {
                item {
                    Column(modifier = Modifier.padding(horizontal = 16.dp, vertical = 10.dp)) {
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            Icon(Icons.Outlined.TrendingUp, contentDescription = null, tint = c.tangerine, modifier = Modifier.size(16.dp))
                            SectionLabel("Trending tags")
                        }
                        Spacer(Modifier.height(8.dp))
                        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            tagCounts.take(10).forEach { entry ->
                                Pill("#${entry.key.removePrefix("#")} ${entry.value}", tint = c.tangerine, onClick = { query = entry.key })
                            }
                        }
                    }
                }
            }
            if (results.isNotEmpty()) {
                item {
                    Row(
                        modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        SectionLabel(if (query.isBlank()) "Suggested developers" else "Developers")
                        Spacer(Modifier.width(6.dp))
                        Text("${results.size}", color = c.muted, fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
                    }
                }
                items(results, key = { "u-${it.uid}" }) { user ->
                    UserTile(
                        vm = vm,
                        user = user,
                        isFollowing = user.uid in following,
                        onOpenProfile = onOpenProfile,
                        onFollowError = { context.toast(it) },
                    )
                }
            } else if (!postsVisible) {
                item {
                    EmptyState(
                        icon = Icons.Outlined.PersonSearch,
                        title = "No developers found.",
                        subtitle = "Try a different name, stack or filter.",
                    )
                }
            }
            if (postsVisible) {
                item {
                    Row(
                        modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        SectionLabel(if (filter == ExploreFilter.TRENDING && query.isBlank()) "Trending posts" else "Posts")
                        Spacer(Modifier.width(6.dp))
                        Text("${postResults.size}", color = c.muted, fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
                    }
                }
                if (postResults.isEmpty()) {
                    item {
                        EmptyState(
                            icon = Icons.Outlined.Search,
                            title = "No posts found.",
                            subtitle = "Try a different keyword or #tag.",
                        )
                    }
                } else {
                    items(postResults, key = { "p-${it.postId}" }) { post ->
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
        }
    }
}

private fun trendingVisible(tags: List<Map.Entry<String, Int>>, query: String): Boolean = tags.isNotEmpty() && query.isEmpty()

@Composable
private fun UserTile(
    vm: AppViewModel,
    user: AppUser,
    isFollowing: Boolean,
    onOpenProfile: (String) -> Unit,
    onFollowError: (String) -> Unit,
) {
    val c = paperColors()
    val scope = rememberCoroutineScope()
    val me by vm.profile.collectAsStateWithLifecycle()
    var busy by remember { mutableStateOf(false) }
    Column {
        UserRow(
            user = user,
            subtitle = "@${user.username} · ${user.devLevel}",
            thirdLine = user.techStack.take(3).joinToString(" · ").ifEmpty { null },
            onClick = { if (user.username.isNotEmpty()) onOpenProfile(user.username) },
            trailing = {
                if (me?.uid != user.uid) {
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
                                        onFollowError(friendlyError(e, "Could not update follow."))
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
        PaperCard(modifier = Modifier.padding(horizontal = 16.dp).height(1.dp), padding = PaddingValues(0.dp)) { }
        Box(Modifier.padding(horizontal = 16.dp).fillMaxWidth().height(1.dp).background(c.border.copy(alpha = 0.6f)))
    }
}
