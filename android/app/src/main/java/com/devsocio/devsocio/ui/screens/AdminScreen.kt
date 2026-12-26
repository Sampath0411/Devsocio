@file:OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)

package com.devsocio.devsocio.ui.screens

import androidx.compose.foundation.background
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
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.Send
import androidx.compose.material.icons.outlined.Check
import androidx.compose.material.icons.outlined.DeleteOutline
import androidx.compose.material.icons.outlined.Gavel
import androidx.compose.material.icons.outlined.SmartToy
import androidx.compose.material.icons.outlined.WarningAmber
import androidx.compose.material3.AlertDialog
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
import androidx.compose.material3.TextButton
import androidx.compose.material3.TextField
import androidx.compose.material3.TextFieldDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateListOf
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
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.devsocio.devsocio.AppViewModel
import com.devsocio.devsocio.core.AgentAction
import com.devsocio.devsocio.core.AppError
import com.devsocio.devsocio.core.AppUser
import com.devsocio.devsocio.core.Report
import com.devsocio.devsocio.core.friendlyError
import com.devsocio.devsocio.core.paperColors
import com.devsocio.devsocio.core.timeAgo
import com.devsocio.devsocio.ui.AppTextField
import com.devsocio.devsocio.ui.Avatar
import com.devsocio.devsocio.ui.EmptyState
import com.devsocio.devsocio.ui.PaperCard
import com.devsocio.devsocio.ui.Pill
import com.devsocio.devsocio.ui.TopBar
import com.devsocio.devsocio.ui.toast
import kotlinx.coroutines.launch

@Composable
fun AdminScreen(vm: AppViewModel, onBack: () -> Unit) {
    val c = paperColors()
    val admin by vm.adminClaim.collectAsStateWithLifecycle()
    var tab by rememberSaveable { mutableIntStateOf(0) }

    Column(modifier = Modifier.fillMaxSize().background(c.bg)) {
        TopBar(title = "Admin", onBack = onBack)
        if (!admin) {
            EmptyState(
                icon = Icons.Outlined.WarningAmber,
                title = "Admins only.",
                subtitle = "This area requires the admin custom claim on your account.",
                modifier = Modifier.padding(top = 60.dp),
            )
            return@Column
        }

        val digest by remember { vm.container.socialRepository.watchAdminDigest() }
            .collectAsStateWithLifecycle(initialValue = null)
        digest?.let { d ->
            val healthy = d["health"] == "all clear"
            val bg = if (healthy) c.successTint else c.warningTint
            val fg = if (healthy) c.success else c.warning
            Box(modifier = Modifier.fillMaxWidth().background(bg).padding(horizontal = 14.dp, vertical = 8.dp), contentAlignment = Alignment.Center) {
                Text(
                    "Health: ${d["health"] ?: "unknown"} · errors(24h): ${d["errors24h"] ?: 0} · pending reports: ${d["pendingReports"] ?: 0}",
                    color = fg,
                    fontSize = 12.sp,
                    fontWeight = FontWeight.SemiBold,
                )
            }
        }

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
            listOf("Copilot", "Users", "Reports", "Errors").forEachIndexed { index, label ->
                Tab(
                    selected = tab == index,
                    onClick = { tab = index },
                    text = { Text(label, fontWeight = FontWeight.SemiBold, fontSize = 13.5.sp) },
                )
            }
        }

        when (tab) {
            0 -> CopilotTab(vm)
            1 -> UsersTab(vm)
            2 -> ReportsTab(vm)
            else -> ErrorsTab(vm)
        }
    }
}

// ---------------- Copilot ----------------

private data class ChatLine(val role: String, val content: String)

@Composable
private fun CopilotTab(vm: AppViewModel) {
    val c = paperColors()
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val history = remember { mutableStateListOf<ChatLine>() }
    val pending = remember { mutableStateListOf<AgentAction>() }
    var suggestions by remember { mutableStateOf<List<String>>(emptyList()) }
    var input by remember { mutableStateOf("") }
    var busy by remember { mutableStateOf(false) }
    val listState = rememberLazyListState()

    fun send(text: String) {
        val clean = text.trim()
        if (clean.isEmpty() || busy) return
        history.add(ChatLine("user", clean))
        input = ""
        suggestions = emptyList()
        busy = true
        scope.launch {
            try {
                val reply = vm.container.agentClient.ask(history.map { it.role to it.content })
                history.add(ChatLine("assistant", reply.reply))
                pending.clear()
                pending.addAll(reply.proposedActions)
                suggestions = reply.suggestions
            } catch (e: Exception) {
                history.add(ChatLine("assistant", friendlyError(e, "The Copilot is unavailable right now.")))
            } finally {
                busy = false
            }
        }
    }

    LaunchedEffect(history.size, pending.size) {
        val target = history.size + pending.size
        if (target > 0) listState.animateScrollToItem(target - 1)
    }

    Column(modifier = Modifier.fillMaxSize().imePadding()) {
        LazyColumn(
            state = listState,
            modifier = Modifier.weight(1f).fillMaxWidth(),
            contentPadding = PaddingValues(12.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            if (history.isEmpty()) {
                item {
                    Column(
                        modifier = Modifier.fillMaxWidth().padding(horizontal = 24.dp, vertical = 40.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                    ) {
                        Box(modifier = Modifier.size(56.dp).clip(CircleShape).background(c.cobaltTint), contentAlignment = Alignment.Center) {
                            Icon(Icons.Outlined.SmartToy, contentDescription = null, tint = c.cobalt, modifier = Modifier.size(30.dp))
                        }
                        Spacer(Modifier.height(12.dp))
                        Text("Admin Copilot", style = MaterialTheme.typography.titleLarge, color = c.ink)
                        Spacer(Modifier.height(6.dp))
                        Text(
                            "Ask it to investigate users, posts, reports and errors. It proposes moderation actions you approve here.",
                            color = c.muted,
                            fontSize = 13.sp,
                            lineHeight = 19.sp,
                            textAlign = androidx.compose.ui.text.style.TextAlign.Center,
                        )
                    }
                }
            }
            items(history.size) { i ->
                val m = history[i]
                val mine = m.role == "user"
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = if (mine) Arrangement.End else Arrangement.Start) {
                    Box(
                        modifier = Modifier.fillMaxWidth(0.84f).clip(RoundedCornerShape(14.dp))
                            .background(if (mine) c.cobalt else c.surface)
                            .then(if (!mine) Modifier.background(c.surface) else Modifier)
                            .padding(horizontal = 12.dp, vertical = 10.dp),
                    ) {
                        Text(m.content, color = if (mine) Color.White else c.ink, fontSize = 14.sp, lineHeight = 20.sp)
                    }
                }
            }
            items(pending.size) { i ->
                val action = pending[i]
                PaperCard(modifier = Modifier.padding(top = 2.dp), padding = PaddingValues(12.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Outlined.Gavel, contentDescription = null, tint = c.warning, modifier = Modifier.size(20.dp))
                        Spacer(Modifier.width(10.dp))
                        Text(
                            vm.container.agentClient.describe(action),
                            color = c.ink,
                            fontSize = 13.5.sp,
                            fontWeight = FontWeight.Medium,
                            modifier = Modifier.weight(1f),
                        )
                        Spacer(Modifier.width(8.dp))
                        Box(
                            modifier = Modifier.clip(RoundedCornerShape(10.dp)).background(c.warning).clickable {
                                scope.launch {
                                    try {
                                        val msg = vm.container.agentClient.execute(action)
                                        context.toast(msg)
                                        pending.remove(action)
                                    } catch (e: Exception) {
                                        context.toast(friendlyError(e, "Action failed."))
                                    }
                                }
                            }.padding(horizontal = 12.dp, vertical = 8.dp),
                        ) {
                            Text("Approve", color = Color.White, fontWeight = FontWeight.Bold, fontSize = 12.5.sp)
                        }
                    }
                }
            }
            if (busy) {
                item {
                    Row(modifier = Modifier.fillMaxWidth().padding(12.dp), horizontalArrangement = Arrangement.Center) {
                        CircularProgressIndicator(color = c.cobalt, strokeWidth = 2.5.dp, modifier = Modifier.size(24.dp))
                    }
                }
            }
        }

        if (suggestions.isNotEmpty()) {
            Row(
                modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()).padding(horizontal = 10.dp, vertical = 4.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                suggestions.forEach { s -> Pill(s, onClick = { if (!busy) send(s) }, tint = c.cobalt) }
            }
        }

        Row(
            modifier = Modifier.fillMaxWidth().background(c.bg).navigationBarsPadding().padding(horizontal = 12.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            TextField(
                value = input,
                onValueChange = { input = it },
                placeholder = { Text("Ask the Copilot.", color = c.muted, fontSize = 14.sp) },
                modifier = Modifier.weight(1f).clip(RoundedCornerShape(24.dp)),
                maxLines = 4,
                shape = RoundedCornerShape(24.dp),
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
                enabled = !busy,
            )
            IconButton(
                onClick = { send(input) },
                enabled = !busy && input.isNotBlank(),
                modifier = Modifier.size(46.dp).clip(CircleShape).background(if (!busy && input.isNotBlank()) c.cobalt else c.surface3),
            ) {
                Icon(Icons.AutoMirrored.Outlined.Send, contentDescription = "Send", tint = if (!busy && input.isNotBlank()) Color.White else c.muted, modifier = Modifier.size(20.dp))
            }
        }
    }
}

// ---------------- Users ----------------

@Composable
private fun UsersTab(vm: AppViewModel) {
    val c = paperColors()
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val users by vm.users.collectAsStateWithLifecycle()
    var setCreditsFor by remember { mutableStateOf<AppUser?>(null) }
    var setValue by remember { mutableStateOf("") }

    LazyColumn(modifier = Modifier.fillMaxSize(), contentPadding = PaddingValues(10.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        items(users, key = { it.uid }) { user ->
            var expanded by remember(user.uid) { mutableStateOf(false) }
            var busy by remember { mutableStateOf(false) }

            fun run(action: suspend () -> Unit) {
                if (busy) return
                busy = true
                scope.launch {
                    try {
                        action()
                    } catch (e: Exception) {
                        context.toast(friendlyError(e, "Action failed."))
                    } finally {
                        busy = false
                    }
                }
            }

            PaperCard(padding = PaddingValues(0.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth().clickable { expanded = !expanded }.padding(12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Avatar(url = user.avatar, name = user.displayName.ifEmpty { user.username }, size = 42.dp, founder = user.founder)
                    Spacer(Modifier.width(10.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(5.dp)) {
                            Text(
                                user.displayName.ifEmpty { user.username },
                                color = c.ink,
                                fontWeight = FontWeight.SemiBold,
                                fontSize = 14.sp,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.weight(1f, fill = false),
                            )
                            if (user.founder) Text("FOUNDER", color = c.tangerine, fontSize = 9.sp, fontWeight = FontWeight.Bold)
                            if (user.verified) Text("✓", color = c.cobalt, fontSize = 11.sp, fontWeight = FontWeight.Bold)
                            if (user.moderator) Text("MOD", color = c.success, fontSize = 9.sp, fontWeight = FontWeight.Bold)
                            if (user.banned) Text("BANNED", color = c.danger, fontSize = 9.sp, fontWeight = FontWeight.Bold)
                        }
                        Text("@${user.username} · ${user.credits} credits", color = c.muted, fontSize = 12.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    }
                    Text(if (expanded) "Hide" else "Manage", color = c.cobalt, fontSize = 12.sp, fontWeight = FontWeight.Bold)
                }
                if (expanded) {
                    Column(modifier = Modifier.fillMaxWidth().padding(start = 12.dp, end = 12.dp, bottom = 12.dp)) {
                        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            Pill(
                                "Verified",
                                selected = user.verified,
                                tint = c.cobalt,
                                onClick = { run { vm.container.userRepository.adminSetFlag(user.uid, "verified", !user.verified) } },
                            )
                            Pill(
                                "Moderator",
                                selected = user.moderator,
                                tint = c.success,
                                onClick = { run { vm.container.userRepository.adminSetFlag(user.uid, "moderator", !user.moderator) } },
                            )
                            if (!user.founder) {
                                Pill(
                                    "Banned",
                                    selected = user.banned,
                                    tint = c.danger,
                                    onClick = { run { vm.container.userRepository.adminSetFlag(user.uid, "banned", !user.banned) } },
                                )
                            }
                        }
                        Spacer(Modifier.height(10.dp))
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                            AdminSmallButton("+50") { run { vm.container.userRepository.adminAdjustCredits(user.uid, 50) } }
                            AdminSmallButton("-50") { run { vm.container.userRepository.adminAdjustCredits(user.uid, -50) } }
                            AdminSmallButton("Set…") {
                                setValue = user.credits.toString()
                                setCreditsFor = user
                            }
                        }
                    }
                }
            }
        }
    }

    setCreditsFor?.let { user ->
        AlertDialog(
            onDismissRequest = { setCreditsFor = null },
            containerColor = c.surface,
            shape = RoundedCornerShape(18.dp),
            title = { Text("Set credits", style = MaterialTheme.typography.headlineSmall, color = c.ink) },
            text = {
                Column {
                    Text("@${user.username} currently has ${user.credits} credits.", color = c.muted, fontSize = 13.sp)
                    Spacer(Modifier.height(10.dp))
                    AppTextField(
                        value = setValue,
                        onValueChange = { v -> setValue = v.filter { it.isDigit() }.take(9) },
                        label = "New credit balance",
                        keyboardType = KeyboardType.Number,
                    )
                }
            },
            confirmButton = {
                TextButton(onClick = {
                    val value = setValue.toIntOrNull() ?: 0
                    val target = user
                    setCreditsFor = null
                    scope.launch {
                        try {
                            vm.container.userRepository.adminSetCredits(target.uid, value)
                            context.toast("Credits set to $value.")
                        } catch (e: Exception) {
                            context.toast(friendlyError(e, "Could not set credits."))
                        }
                    }
                }) {
                    Text("Set", color = c.cobalt, fontWeight = FontWeight.Bold)
                }
            },
            dismissButton = {
                TextButton(onClick = { setCreditsFor = null }) {
                    Text("Cancel", color = c.muted, fontWeight = FontWeight.SemiBold)
                }
            },
        )
    }
}

@Composable
private fun AdminSmallButton(label: String, onClick: () -> Unit) {
    val c = paperColors()
    Box(
        modifier = Modifier.clip(RoundedCornerShape(9.dp)).background(c.surface2).clickable(onClick = onClick).padding(horizontal = 12.dp, vertical = 8.dp),
    ) {
        Text(label, color = c.ink, fontWeight = FontWeight.Bold, fontSize = 12.5.sp)
    }
}

// ---------------- Reports ----------------

@Composable
private fun ReportsTab(vm: AppViewModel) {
    val c = paperColors()
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val reports by remember { vm.container.socialRepository.watchReports() }
        .collectAsStateWithLifecycle(initialValue = emptyList())

    if (reports.isEmpty()) {
        EmptyState(
            icon = Icons.Outlined.Check,
            title = "No reports.",
            subtitle = "Reported posts, comments and users show up here for review.",
            modifier = Modifier.padding(top = 56.dp),
        )
        return
    }
    LazyColumn(modifier = Modifier.fillMaxSize(), contentPadding = PaddingValues(10.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        items(reports, key = { it.id }) { r: Report ->
            var busy by remember { mutableStateOf(false) }
            PaperCard(padding = PaddingValues(12.dp)) {
                Row(verticalAlignment = Alignment.Top) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text("${r.type.ifEmpty { "report" }} · ${r.reason}", color = c.ink, fontWeight = FontWeight.SemiBold, fontSize = 14.sp)
                        if (r.description.isNotBlank()) {
                            Spacer(Modifier.height(3.dp))
                            Text(r.description, color = c.muted, fontSize = 12.5.sp, lineHeight = 18.sp)
                        }
                        Spacer(Modifier.height(4.dp))
                        Text("target: ${r.targetId}", color = c.muted, fontSize = 11.5.sp, fontFamily = androidx.compose.ui.text.font.FontFamily.Monospace, maxLines = 1, overflow = TextOverflow.Ellipsis)
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            Text("status: ${r.status}", color = if (r.status == "pending") c.warning else c.success, fontSize = 11.5.sp, fontWeight = FontWeight.Bold)
                            r.createdAtMillis?.let { Text("· ${timeAgo(it)}", color = c.muted, fontSize = 11.5.sp) }
                        }
                    }
                    if (r.status == "pending") {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            IconButton(
                                enabled = !busy,
                                onClick = {
                                    busy = true
                                    scope.launch {
                                        try {
                                            if (r.type == "post") vm.container.postRepository.deletePost(r.targetId)
                                            vm.container.socialRepository.resolveReport(r.id, "removed")
                                            context.toast("Content removed.")
                                        } catch (e: Exception) {
                                            context.toast(friendlyError(e, "Action failed."))
                                        } finally {
                                            busy = false
                                        }
                                    }
                                },
                            ) {
                                Icon(Icons.Outlined.DeleteOutline, contentDescription = "Remove content", tint = c.danger)
                            }
                            IconButton(
                                enabled = !busy,
                                onClick = {
                                    busy = true
                                    scope.launch {
                                        try {
                                            vm.container.socialRepository.resolveReport(r.id, "reviewed")
                                            context.toast("Report marked reviewed.")
                                        } catch (e: Exception) {
                                            context.toast(friendlyError(e, "Action failed."))
                                        } finally {
                                            busy = false
                                        }
                                    }
                                },
                            ) {
                                Icon(Icons.Outlined.Check, contentDescription = "Mark reviewed", tint = c.success)
                            }
                        }
                    }
                }
            }
        }
    }
}

// ---------------- Errors ----------------

@Composable
private fun ErrorsTab(vm: AppViewModel) {
    val c = paperColors()
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val errors by remember { vm.container.socialRepository.watchErrors() }
        .collectAsStateWithLifecycle(initialValue = emptyList())

    if (errors.isEmpty()) {
        EmptyState(
            icon = Icons.Outlined.Check,
            title = "No errors captured.",
            subtitle = "Runtime errors logged by the web and Android apps show up here.",
            modifier = Modifier.padding(top = 56.dp),
        )
        return
    }
    LazyColumn(modifier = Modifier.fillMaxSize(), contentPadding = PaddingValues(10.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        items(errors, key = { it.id }) { e: AppError ->
            var busy by remember { mutableStateOf(false) }
            PaperCard(padding = PaddingValues(12.dp)) {
                Row(verticalAlignment = Alignment.Top) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            e.message.ifBlank { "(no message)" },
                            color = c.ink,
                            fontWeight = FontWeight.Medium,
                            fontSize = 13.5.sp,
                            lineHeight = 19.sp,
                            maxLines = 4,
                            overflow = TextOverflow.Ellipsis,
                        )
                        Spacer(Modifier.height(4.dp))
                        Text(
                            listOfNotNull(e.url.takeIf { it.isNotBlank() }, e.status, e.createdAtMillis?.let { timeAgo(it) }).joinToString(" · "),
                            color = c.muted,
                            fontSize = 11.5.sp,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                    if (e.status == "open") {
                        TextButton(
                            enabled = !busy,
                            onClick = {
                                busy = true
                                scope.launch {
                                    try {
                                        vm.container.socialRepository.resolveError(e.id)
                                        context.toast("Error marked resolved.")
                                    } catch (ex: Exception) {
                                        context.toast(friendlyError(ex, "Action failed."))
                                    } finally {
                                        busy = false
                                    }
                                }
                            },
                        ) {
                            Text("Resolve", color = c.cobalt, fontWeight = FontWeight.Bold, fontSize = 12.5.sp)
                        }
                    } else {
                        Text("resolved", color = c.success, fontSize = 11.5.sp, fontWeight = FontWeight.Bold, modifier = Modifier.padding(8.dp))
                    }
                }
            }
        }
    }
}
