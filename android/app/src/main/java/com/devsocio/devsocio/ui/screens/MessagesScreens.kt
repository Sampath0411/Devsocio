@file:OptIn(ExperimentalMaterial3Api::class, ExperimentalFoundationApi::class)

package com.devsocio.devsocio.ui.screens

import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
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
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ArrowBack
import androidx.compose.material.icons.automirrored.outlined.Send
import androidx.compose.material.icons.outlined.ChatBubbleOutline
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.DeleteOutline
import androidx.compose.material.icons.outlined.Forum
import androidx.compose.material.icons.outlined.Handshake
import androidx.compose.material.icons.outlined.NotInterested
import androidx.compose.material.icons.outlined.Reply
import androidx.compose.material.icons.outlined.Forward
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Text
import androidx.compose.material3.TextField
import androidx.compose.material3.TextFieldDefaults
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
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
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.devsocio.devsocio.AppViewModel
import com.devsocio.devsocio.core.AppUser
import com.devsocio.devsocio.core.Constants
import com.devsocio.devsocio.core.Conversation
import com.devsocio.devsocio.core.Message
import com.devsocio.devsocio.core.ReplyRef
import com.devsocio.devsocio.core.convoId
import com.devsocio.devsocio.core.friendlyError
import com.devsocio.devsocio.core.paperColors
import com.devsocio.devsocio.core.timeAgo
import com.devsocio.devsocio.ui.AppTextField
import com.devsocio.devsocio.ui.Avatar
import com.devsocio.devsocio.ui.ConfirmDialog
import com.devsocio.devsocio.ui.EmptyState
import com.devsocio.devsocio.ui.PaperCard
import com.devsocio.devsocio.ui.UserRow
import com.devsocio.devsocio.ui.toast
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

// ---------------- Conversation list ----------------

@Composable
fun MessagesScreen(vm: AppViewModel, onOpenChat: (String) -> Unit) {
    val c = paperColors()
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val me by vm.profile.collectAsStateWithLifecycle()
    val conversations by vm.conversations.collectAsStateWithLifecycle()
    val users by vm.users.collectAsStateWithLifecycle()
    var pendingDelete by remember { mutableStateOf<Conversation?>(null) }

    Column(modifier = Modifier.fillMaxSize().background(c.bg)) {
        Column(modifier = Modifier.fillMaxWidth().background(c.bg).statusBarsPadding()) {
            Row(
                modifier = Modifier.fillMaxWidth().height(58.dp).padding(horizontal = 16.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Box(modifier = Modifier.size(32.dp).clip(RoundedCornerShape(9.dp)).background(c.cobalt), contentAlignment = Alignment.Center) {
                    Icon(Icons.Outlined.ChatBubbleOutline, contentDescription = null, tint = Color.White, modifier = Modifier.size(17.dp))
                }
                Spacer(Modifier.width(10.dp))
                Text("Messages", style = MaterialTheme.typography.headlineSmall, color = c.ink)
            }
            Box(Modifier.fillMaxWidth().height(1.dp).background(c.border))
        }

        val user = me
        if (user == null) {
            Box(Modifier.fillMaxSize())
        } else if (conversations.isEmpty()) {
            EmptyState(
                icon = Icons.Outlined.Forum,
                title = "No conversations yet",
                subtitle = "Message a developer from their profile to start chatting.",
                modifier = Modifier.padding(top = 56.dp),
            )
        } else {
            LazyColumn(modifier = Modifier.fillMaxSize(), contentPadding = PaddingValues(top = 6.dp, bottom = 96.dp)) {
                items(conversations, key = { it.id }) { convo ->
                    val otherUid = convo.otherUid(user.uid)
                    val other = users.firstOrNull { it.uid == otherUid }
                    val readAt = convo.readAtMillis(user.uid)
                    val updatedAt = convo.updatedAtMillis
                    val unread = readAt == null || (updatedAt != null && readAt != null && updatedAt > readAt)
                    PaperCard(
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 4.dp),
                        padding = PaddingValues(0.dp),
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth().combinedClickable(
                                onClick = { onOpenChat(otherUid) },
                                onLongClick = { pendingDelete = convo },
                            ).padding(horizontal = 12.dp, vertical = 10.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Avatar(
                                url = other?.avatar ?: "",
                                name = other?.displayName?.ifEmpty { other.username } ?: "?",
                                size = 48.dp,
                                online = other?.isOnline(),
                            )
                            Spacer(Modifier.width(12.dp))
                            Column(modifier = Modifier.weight(1f)) {
                                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                    Text(
                                        other?.displayName?.ifEmpty { other.username } ?: "...",
                                        color = if (unread) c.cobalt else c.ink,
                                        fontWeight = if (unread) FontWeight.Bold else FontWeight.SemiBold,
                                        fontSize = 14.5.sp,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                        modifier = Modifier.weight(1f, fill = false),
                                    )
                                    if (convo.isCollab) {
                                        Icon(Icons.Outlined.Handshake, contentDescription = "Collab", tint = Color(0xFF0B7A45), modifier = Modifier.size(14.dp))
                                    }
                                }
                                Spacer(Modifier.height(2.dp))
                                Text(
                                    (if (convo.lastFrom == user.uid) "You: " else "") + convo.last,
                                    color = c.muted,
                                    fontSize = 13.sp,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                            }
                            updatedAt?.let {
                                Spacer(Modifier.width(8.dp))
                                Text(timeAgo(it), color = c.muted, fontSize = 11.sp)
                            }
                        }
                    }
                }
            }
        }
    }

    pendingDelete?.let { convo ->
        ConfirmDialog(
            title = "Delete conversation?",
            message = "This removes the whole conversation from your inbox.",
            confirmLabel = "Delete",
            destructive = true,
            onConfirm = {
                scope.launch {
                    try {
                        vm.container.messageRepository.deleteConversation(convo.id)
                        context.toast("Conversation deleted.")
                    } catch (e: Exception) {
                        context.toast(friendlyError(e, "Could not delete conversation."))
                    }
                }
            },
            onDismiss = { pendingDelete = null },
        )
    }
}

// ---------------- Chat ----------------

@Composable
fun ChatScreen(
    vm: AppViewModel,
    otherUid: String,
    onBack: () -> Unit,
    onOpenProfile: (String) -> Unit,
    onOpenChat: (String) -> Unit,
) {
    val c = paperColors()
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val me by vm.profile.collectAsStateWithLifecycle()
    val myUid = me?.uid ?: ""
    val cid = remember(myUid, otherUid) { convoId(myUid, otherUid) }

    var other by remember(otherUid) { mutableStateOf<AppUser?>(null) }
    LaunchedEffect(otherUid) {
        other = try { vm.container.userRepository.fetchByUid(otherUid) } catch (_: Exception) { null }
    }

    val thread by remember(cid) { vm.container.messageRepository.watchThread(cid) }
        .collectAsStateWithLifecycle(initialValue = emptyList())
    val convo by remember(cid) { vm.container.messageRepository.watchConversation(cid) }
        .collectAsStateWithLifecycle(initialValue = null)

    var input by remember { mutableStateOf("") }
    var replyTo by remember { mutableStateOf<Message?>(null) }
    var sending by remember { mutableStateOf(false) }
    var menuFor by remember { mutableStateOf<Message?>(null) }
    var forwardFor by remember { mutableStateOf<Message?>(null) }
    var unsendFor by remember { mutableStateOf<Message?>(null) }
    var typingNow by remember { mutableStateOf(false) }
    val listState = rememberLazyListState()

    // Mark conversation read whenever new messages arrive.
    LaunchedEffect(thread.size, cid, myUid) {
        if (myUid.isNotEmpty() && otherUid.isNotEmpty() && myUid != otherUid) {
            vm.container.messageRepository.markRead(myUid, otherUid)
        }
    }
    // Keep the latest message in view.
    LaunchedEffect(thread.size) {
        if (thread.isNotEmpty()) listState.animateScrollToItem(thread.lastIndex)
    }
    // Typing flag clears after 3s without keystrokes.
    LaunchedEffect(typingNow, input) {
        if (typingNow) {
            delay(3000)
            typingNow = false
            if (myUid.isNotEmpty()) vm.container.messageRepository.setTyping(myUid, otherUid, false)
        }
    }

    fun send() {
        val text = input.trim()
        if (text.isEmpty()) return
        if (myUid.isEmpty()) {
            context.toast("Still signing in - try again in a moment.")
            return
        }
        if (myUid == otherUid) {
            context.toast("You can't message yourself.")
            return
        }
        val reply = replyTo?.takeIf { !it.deleted }
        val replyMeta = reply?.let {
            ReplyRef(
                from = it.from,
                text = if (it.text.length > 80) it.text.take(80) + "." else it.text,
                fromName = if (it.from == myUid) "You" else "Other",
            ).toMap()
        }
        val previous = text
        input = ""
        replyTo = null
        sending = true
        scope.launch {
            try {
                vm.container.messageRepository.sendMessage(myUid, otherUid, previous, replyTo = replyMeta)
                vm.container.messageRepository.setTyping(myUid, otherUid, false)
                typingNow = false
            } catch (e: Exception) {
                input = previous
                replyTo = reply
                context.toast(friendlyError(e, "Could not send message."))
            } finally {
                sending = false
            }
        }
    }

    Column(modifier = Modifier.fillMaxSize().background(c.bg).imePadding()) {
        // Header
        Column(modifier = Modifier.fillMaxWidth().background(c.bg).statusBarsPadding()) {
            Row(
                modifier = Modifier.fillMaxWidth().height(58.dp).padding(horizontal = 6.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                IconButton(onClick = onBack) {
                    Icon(Icons.AutoMirrored.Outlined.ArrowBack, contentDescription = "Back", tint = c.ink)
                }
                val u = other
                Avatar(
                    url = u?.avatar ?: "",
                    name = u?.displayName?.ifEmpty { u.username } ?: "?",
                    size = 36.dp,
                    online = u?.isOnline(),
                    onClick = { if (u != null && u.username.isNotEmpty()) onOpenProfile(u.username) },
                )
                Spacer(Modifier.width(10.dp))
                Column(
                    modifier = Modifier.weight(1f).clip(RoundedCornerShape(8.dp)).clickable(enabled = other != null) {
                        if (other != null) onOpenProfile(other!!.username)
                    },
                ) {
                    Text(
                        u?.displayName?.ifEmpty { u.username } ?: "...",
                        color = c.ink,
                        fontWeight = FontWeight.SemiBold,
                        fontSize = 15.sp,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                    Text(
                        if (u?.isOnline() == true) "Active now" else "Offline",
                        color = if (u?.isOnline() == true) Color(0xFF0B7A45) else c.muted,
                        fontSize = 11.sp,
                    )
                }
            }
            Box(Modifier.fillMaxWidth().height(1.dp).background(c.border))
        }

        // Messages
        Box(modifier = Modifier.weight(1f).fillMaxWidth()) {
            if (thread.isEmpty()) {
                EmptyState(
                    icon = Icons.Outlined.ChatBubbleOutline,
                    title = "Say hi",
                    subtitle = "Start the conversation with ${other?.displayName?.ifEmpty { other?.username ?: "them" } ?: "them"}.",
                    modifier = Modifier.align(Alignment.Center),
                )
            } else {
                LazyColumn(
                    state = listState,
                    modifier = Modifier.fillMaxSize(),
                    contentPadding = PaddingValues(horizontal = 12.dp, vertical = 10.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    items(thread, key = { it.id }) { m ->
                        val mine = m.from == myUid
                        MessageBubble(
                            message = m,
                            mine = mine,
                            myUid = myUid,
                            onLongPress = { if (!m.deleted) menuFor = m },
                        )
                    }
                }
            }
        }

        // Typing indicator
        val otherConvo = convo
        if (otherConvo != null && otherConvo.isTyping(otherUid)) {
            Row(modifier = Modifier.fillMaxWidth().padding(start = 18.dp, bottom = 6.dp)) {
                SurfacePill("typing...")
            }
        }

        // Collab banner
        if (otherConvo != null && otherConvo.isCollab && !otherConvo.collabAccepted) {
            val iAmInitiator = if (otherConvo.collabFrom != null) otherConvo.collabFrom == myUid else otherConvo.lastFrom == myUid
            CollabBanner(cid = cid, iAmInitiator = iAmInitiator, vm = vm)
        }

        // Reply preview
        replyTo?.let { r ->
            if (!r.deleted) {
                Row(
                    modifier = Modifier.fillMaxWidth().background(c.surface2).padding(horizontal = 14.dp, vertical = 8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Box(Modifier.width(3.dp).height(32.dp).clip(RoundedCornerShape(2.dp)).background(c.cobalt))
                    Spacer(Modifier.width(10.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Text(if (r.from == myUid) "You" else "Other", color = c.cobalt, fontSize = 11.sp, fontWeight = FontWeight.Bold)
                        Text(r.text, color = c.muted, fontSize = 12.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    }
                    IconButton(onClick = { replyTo = null }, modifier = Modifier.size(32.dp)) {
                        Icon(Icons.Outlined.Close, contentDescription = "Cancel reply", tint = c.muted, modifier = Modifier.size(18.dp))
                    }
                }
            }
        }

        // Composer
        Row(
            modifier = Modifier.fillMaxWidth().background(c.bg).navigationBarsPadding().padding(horizontal = 10.dp, vertical = 8.dp),
            verticalAlignment = Alignment.Bottom,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            TextField(
                value = input,
                onValueChange = {
                    if (it.length <= 4000) {
                        input = it
                        if (myUid.isNotEmpty() && it.isNotEmpty()) {
                            if (!typingNow) {
                                typingNow = true
                                scope.launch { vm.container.messageRepository.setTyping(myUid, otherUid, true) }
                            }
                        }
                    }
                },
                modifier = Modifier.weight(1f).clip(RoundedCornerShape(22.dp)),
                placeholder = { Text("Message...", color = c.muted, fontSize = 14.sp) },
                maxLines = 4,
                shape = RoundedCornerShape(22.dp),
                colors = TextFieldDefaults.colors(
                    focusedContainerColor = c.surface,
                    unfocusedContainerColor = c.surface,
                    disabledContainerColor = c.surface2,
                    focusedIndicatorColor = Color.Transparent,
                    unfocusedIndicatorColor = Color.Transparent,
                    disabledIndicatorColor = Color.Transparent,
                    cursorColor = c.cobalt,
                    focusedTextColor = c.ink,
                    unfocusedTextColor = c.ink,
                ),
                enabled = !sending,
            )
            IconButton(
                onClick = { send() },
                enabled = input.isNotBlank() && !sending,
                modifier = Modifier.size(46.dp).clip(CircleShape).background(if (input.isNotBlank() && !sending) c.cobalt else c.surface3),
            ) {
                if (sending) CircularProgressIndicator(modifier = Modifier.size(18.dp), color = Color.White, strokeWidth = 2.dp)
                else Icon(Icons.AutoMirrored.Outlined.Send, contentDescription = "Send", tint = if (input.isNotBlank()) Color.White else c.muted, modifier = Modifier.size(20.dp))
            }
        }
    }

    // Message context sheet
    menuFor?.let { m ->
        MessageMenuSheet(
            mine = m.from == myUid,
            onDismiss = { menuFor = null },
            onReact = { emoji ->
                menuFor = null
                if (myUid.isNotEmpty()) {
                    scope.launch {
                        try {
                            vm.container.messageRepository.reactToMessage(cid, m.id, myUid, emoji)
                        } catch (e: Exception) {
                            context.toast(friendlyError(e, "Could not react."))
                        }
                    }
                }
            },
            onReply = {
                replyTo = m
                menuFor = null
            },
            onForward = {
                menuFor = null
                forwardFor = m
            },
            onUnsend = if (m.from == myUid) ({
                menuFor = null
                unsendFor = m
            }) else null,
        )
    }

    // Forward picker
    forwardFor?.let { m ->
        val users by vm.users.collectAsStateWithLifecycle()
        val candidates = remember(users, myUid) { users.filter { it.uid != myUid }.take(30) }
        ForwardPickerSheet(
            users = candidates,
            onDismiss = { forwardFor = null },
            onPick = { target ->
                forwardFor = null
                val user = me
                if (user != null) {
                    scope.launch {
                        try {
                            vm.container.messageRepository.forwardMessage(user, target.uid, m.text)
                            context.toast("Forwarded to ${target.displayName.ifEmpty { target.username }}")
                        } catch (e: Exception) {
                            context.toast(friendlyError(e, "Could not forward."))
                        }
                    }
                }
            },
        )
    }

    // Unsend confirm
    unsendFor?.let { m ->
        ConfirmDialog(
            title = "Unsend message?",
            message = "This removes the message for both you and the other person.",
            confirmLabel = "Unsend",
            destructive = true,
            onConfirm = {
                scope.launch {
                    try {
                        vm.container.messageRepository.unsendMessage(cid, m.id)
                    } catch (e: Exception) {
                        context.toast(friendlyError(e, "Could not unsend."))
                    }
                }
            },
            onDismiss = { unsendFor = null },
        )
    }
}

@Composable
private fun SurfacePill(text: String) {
    val c = paperColors()
    Box(modifier = Modifier.clip(RoundedCornerShape(18.dp)).background(c.surface2).padding(horizontal = 14.dp, vertical = 8.dp)) {
        Text(text, color = c.muted, fontSize = 12.sp, fontStyle = FontStyle.Italic)
    }
}

@Composable
private fun CollabBanner(cid: String, iAmInitiator: Boolean, vm: AppViewModel) {
    val c = paperColors()
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var accepting by remember { mutableStateOf(false) }

    if (iAmInitiator) {
        Box(modifier = Modifier.fillMaxWidth().background(c.surface2).padding(10.dp), contentAlignment = Alignment.Center) {
            Text("Collab request sent - awaiting response.", color = c.muted, fontSize = 13.sp)
        }
        return
    }
    Row(
        modifier = Modifier.fillMaxWidth().background(Color(0xFF0B7A45).copy(alpha = 0.12f)).padding(horizontal = 12.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        Icon(Icons.Outlined.Handshake, contentDescription = null, tint = Color(0xFF0B7A45), modifier = Modifier.size(18.dp))
        Text("Collab request", color = c.ink, fontSize = 13.sp, fontWeight = FontWeight.SemiBold, modifier = Modifier.weight(1f))
        Box(
            modifier = Modifier.clip(RoundedCornerShape(10.dp)).background(Color(0xFF0B7A45)).clickable(enabled = !accepting) {
                accepting = true
                scope.launch {
                    try {
                        vm.container.messageRepository.acceptCollab(cid)
                        context.toast("Collab accepted - +40 credits")
                    } catch (e: Exception) {
                        context.toast(friendlyError(e, "Could not accept the collab request."))
                    } finally {
                        accepting = false
                    }
                }
            }.padding(horizontal = 16.dp, vertical = 8.dp),
        ) {
            if (accepting) CircularProgressIndicator(modifier = Modifier.size(16.dp), color = Color.White, strokeWidth = 2.dp)
            else Text("Accept", color = Color.White, fontWeight = FontWeight.Bold, fontSize = 13.sp)
        }
    }
}

@Composable
private fun MessageBubble(message: Message, mine: Boolean, myUid: String, onLongPress: () -> Unit) {
    val c = paperColors()
    Column(
        modifier = Modifier.fillMaxWidth(),
        horizontalAlignment = if (mine) Alignment.End else Alignment.Start,
    ) {
        if (message.deleted) {
            Row(
                modifier = Modifier.clip(RoundedCornerShape(14.dp)).background(c.surface2.copy(alpha = 0.6f)).padding(horizontal = 12.dp, vertical = 8.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                Icon(Icons.Outlined.NotInterested, contentDescription = null, tint = c.muted, modifier = Modifier.size(14.dp))
                Text(
                    if (mine) "You unsent this message" else "Message unsent",
                    color = c.muted,
                    fontSize = 12.sp,
                    fontStyle = FontStyle.Italic,
                )
            }
            return@Column
        }
        val bubbleColor = if (mine) c.cobalt else c.surface
        val textColor = if (mine) Color.White else c.ink
        Column(
            modifier = Modifier.widthIn(max = 290.dp).clip(RoundedCornerShape(16.dp)).background(bubbleColor)
                .then(if (!mine) Modifier.background(c.surface) else Modifier)
                .combinedClickable(onClick = {}, onLongClick = onLongPress)
                .padding(horizontal = 13.dp, vertical = 9.dp),
        ) {
            message.replyTo?.let { r ->
                Column(
                    modifier = Modifier.fillMaxWidth().padding(bottom = 6.dp).clip(RoundedCornerShape(8.dp))
                        .background((if (mine) Color.White else c.cobalt).copy(alpha = 0.12f))
                        .padding(horizontal = 8.dp, vertical = 6.dp),
                ) {
                    Text(
                        r.fromName.ifEmpty { "Reply" },
                        color = if (mine) Color.White.copy(alpha = 0.8f) else c.cobalt,
                        fontSize = 11.sp,
                        fontWeight = FontWeight.Bold,
                    )
                    Text(
                        r.text,
                        color = if (mine) Color.White.copy(alpha = 0.75f) else c.muted,
                        fontSize = 12.sp,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }
            Text(message.text, color = textColor, fontSize = 14.5.sp, lineHeight = 20.sp)
        }
        if (message.reactions.isNotEmpty()) {
            val grouped = message.reactions.values.filter { it.isNotBlank() }.groupingBy { it }.eachCount().entries.take(3)
            Row(modifier = Modifier.padding(top = 2.dp), horizontalArrangement = Arrangement.spacedBy(3.dp)) {
                grouped.forEach { (emoji, count) ->
                    Row(
                        modifier = Modifier.clip(RoundedCornerShape(50)).background(c.surface2).padding(horizontal = 6.dp, vertical = 2.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(2.dp),
                    ) {
                        Text(emoji, fontSize = 11.sp)
                        if (count > 1) Text("$count", color = c.muted, fontSize = 10.sp, fontWeight = FontWeight.Bold)
                    }
                }
            }
        }
        message.createdAtMillis?.let { millis ->
            Text(
                timeAgo(millis),
                color = c.muted,
                fontSize = 10.sp,
                modifier = Modifier.padding(top = 2.dp, start = 4.dp, end = 4.dp),
            )
        }
    }
}

@Composable
private fun MessageMenuSheet(
    mine: Boolean,
    onDismiss: () -> Unit,
    onReact: (String) -> Unit,
    onReply: () -> Unit,
    onForward: () -> Unit,
    onUnsend: (() -> Unit)?,
) {
    val c = paperColors()
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    ModalBottomSheet(onDismissRequest = onDismiss, sheetState = sheetState, containerColor = c.surface) {
        Column(modifier = Modifier.fillMaxWidth().padding(horizontal = 20.dp).padding(bottom = 24.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth().padding(vertical = 6.dp),
                horizontalArrangement = Arrangement.SpaceEvenly,
            ) {
                Constants.CHAT_REACTIONS.forEach { emoji ->
                    Box(
                        modifier = Modifier.size(46.dp).clip(CircleShape).background(c.surface2).clickable { onReact(emoji) },
                        contentAlignment = Alignment.Center,
                    ) {
                        Text(emoji, fontSize = 22.sp)
                    }
                }
            }
            Spacer(Modifier.height(8.dp))
            MenuRow(Icons.Outlined.Reply, "Reply", c.cobalt, onReply)
            MenuRow(Icons.Outlined.Forward, "Forward", c.cobalt, onForward)
            if (mine && onUnsend != null) {
                MenuRow(Icons.Outlined.DeleteOutline, "Unsend", c.danger, onUnsend)
            }
        }
    }
}

@Composable
private fun MenuRow(icon: androidx.compose.ui.graphics.vector.ImageVector, label: String, tint: Color, onClick: () -> Unit) {
    val c = paperColors()
    Row(
        modifier = Modifier.fillMaxWidth().clip(RoundedCornerShape(10.dp)).clickable(onClick = onClick).padding(horizontal = 8.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Icon(icon, contentDescription = null, tint = tint, modifier = Modifier.size(20.dp))
        Text(label, color = if (tint == c.danger) c.danger else c.ink, fontSize = 15.sp, fontWeight = FontWeight.SemiBold)
    }
}

@Composable
private fun ForwardPickerSheet(users: List<AppUser>, onDismiss: () -> Unit, onPick: (AppUser) -> Unit) {
    val c = paperColors()
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    ModalBottomSheet(onDismissRequest = onDismiss, sheetState = sheetState, containerColor = c.surface) {
        Column(modifier = Modifier.fillMaxWidth().padding(bottom = 18.dp)) {
            Text(
                "Forward to",
                style = MaterialTheme.typography.headlineSmall,
                color = c.ink,
                modifier = Modifier.padding(horizontal = 20.dp, vertical = 10.dp),
            )
            if (users.isEmpty()) {
                Text("No other developers yet.", color = c.muted, fontSize = 13.sp, modifier = Modifier.padding(20.dp))
            } else {
                LazyColumn(modifier = Modifier.height(420.dp)) {
                    items(users, key = { it.uid }) { u ->
                        UserRow(
                            user = u,
                            subtitle = "@${u.username}",
                            onClick = { onPick(u) },
                        )
                    }
                }
            }
        }
    }
}
