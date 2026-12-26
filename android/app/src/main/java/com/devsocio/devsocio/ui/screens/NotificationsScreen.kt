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
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.AlternateEmail
import androidx.compose.material.icons.outlined.Bolt
import androidx.compose.material.icons.outlined.ChatBubbleOutline
import androidx.compose.material.icons.outlined.Favorite
import androidx.compose.material.icons.outlined.Handshake
import androidx.compose.material.icons.outlined.NotificationsNone
import androidx.compose.material.icons.outlined.PersonAdd
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.devsocio.devsocio.AppViewModel
import com.devsocio.devsocio.core.AppNotification
import com.devsocio.devsocio.core.paperColors
import com.devsocio.devsocio.core.timeAgo
import com.devsocio.devsocio.ui.Avatar
import com.devsocio.devsocio.ui.EmptyState
import com.devsocio.devsocio.ui.PaperCard
import com.devsocio.devsocio.ui.TopBar

@Composable
fun NotificationsScreen(
    vm: AppViewModel,
    onBack: () -> Unit,
    onOpenPost: (String) -> Unit,
    onOpenChat: (String) -> Unit,
    onOpenProfile: (String) -> Unit,
) {
    val c = paperColors()
    val me by vm.profile.collectAsStateWithLifecycle()
    val notifs by vm.notifications.collectAsStateWithLifecycle()
    var marked by remember { mutableStateOf(false) }

    LaunchedEffect(notifs, me?.uid) {
        val uid = me?.uid
        if (!marked && uid != null && notifs.isNotEmpty()) {
            marked = true
            vm.container.socialRepository.markAllRead(uid, notifs)
        }
    }

    Column(modifier = Modifier.fillMaxSize().background(c.bg)) {
        TopBar(title = "Activity", onBack = onBack)
        if (notifs.isEmpty()) {
            EmptyState(
                icon = Icons.Outlined.NotificationsNone,
                title = "No activity yet",
                subtitle = "Likes, follows, comments and collabs show up here.",
                modifier = Modifier.padding(top = 56.dp),
            )
        } else {
            LazyColumn(modifier = Modifier.fillMaxSize(), contentPadding = PaddingValues(top = 8.dp, bottom = 28.dp)) {
                items(notifs, key = { it.id }) { n ->
                    PaperCard(
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 3.dp),
                        padding = PaddingValues(0.dp),
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth()
                                .background(if (n.read) Color.Transparent else c.cobalt.copy(alpha = 0.045f))
                                .clickable {
                                    when {
                                        n.postId != null -> onOpenPost(n.postId!!)
                                        n.convoId != null -> onOpenChat(n.actorUid)
                                        n.actor.username.isNotEmpty() -> onOpenProfile(n.actor.username)
                                    }
                                }
                                .padding(horizontal = 12.dp, vertical = 11.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Box {
                                Avatar(
                                    url = n.actor.avatar,
                                    name = n.actor.displayName.ifEmpty { n.actor.username },
                                    size = 44.dp,
                                )
                                Box(
                                    modifier = Modifier.align(Alignment.BottomEnd).size(19.dp).clip(CircleShape).background(c.surface),
                                    contentAlignment = Alignment.Center,
                                ) {
                                    Box(
                                        modifier = Modifier.size(17.dp).clip(CircleShape).background(notifColor(n.type, c)),
                                        contentAlignment = Alignment.Center,
                                    ) {
                                        Icon(notifIcon(n.type), contentDescription = null, tint = Color.White, modifier = Modifier.size(10.dp))
                                    }
                                }
                            }
                            Spacer(Modifier.width(12.dp))
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    buildString {
                                        append(n.actor.displayName.ifEmpty { n.actor.username.ifEmpty { "Someone" } })
                                        if (n.actor.username.isNotEmpty()) append(" @${n.actor.username}")
                                    },
                                    color = c.ink,
                                    fontSize = 11.5.sp,
                                    fontWeight = FontWeight.SemiBold,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                                Text(
                                    n.text.ifEmpty { n.type },
                                    color = c.inkSoft,
                                    fontSize = 13.5.sp,
                                    lineHeight = 18.sp,
                                    maxLines = 2,
                                    overflow = TextOverflow.Ellipsis,
                                )
                            }
                            n.createdAtMillis?.let {
                                Spacer(Modifier.width(8.dp))
                                Text(timeAgo(it), color = c.muted, fontSize = 11.sp)
                            }
                        }
                    }
                }
            }
        }
    }
}

private fun notifIcon(type: String) = when (type) {
    "like" -> Icons.Outlined.Favorite
    "follow" -> Icons.Outlined.PersonAdd
    "comment" -> Icons.Outlined.ChatBubbleOutline
    "mention" -> Icons.Outlined.AlternateEmail
    "collab" -> Icons.Outlined.Handshake
    "credits" -> Icons.Outlined.Bolt
    else -> Icons.Outlined.NotificationsNone
}

private fun notifColor(type: String, c: com.devsocio.devsocio.core.PaperColors) = when (type) {
    "like" -> c.danger
    "collab" -> Color(0xFF0B7A45)
    "credits" -> c.warning
    "follow" -> c.tangerine
    "comment" -> c.cobalt
    "mention" -> c.tangerine
    else -> c.cobalt
}
