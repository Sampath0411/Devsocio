@file:OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)

package com.devsocio.devsocio.ui.screens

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
import androidx.compose.foundation.layout.imePadding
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
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.outlined.AutoAwesome
import androidx.compose.material.icons.outlined.CheckCircle
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.DeleteOutline
import androidx.compose.material.icons.outlined.Lightbulb
import androidx.compose.material.icons.outlined.Sort
import androidx.compose.material.icons.outlined.TrendingUp
import androidx.compose.material.icons.outlined.WarningAmber
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.devsocio.devsocio.AppViewModel
import com.devsocio.devsocio.core.Idea
import com.devsocio.devsocio.core.IdeaScore
import com.devsocio.devsocio.core.friendlyError
import com.devsocio.devsocio.core.paperColors
import com.devsocio.devsocio.core.timeAgo
import com.devsocio.devsocio.ui.AppTextField
import com.devsocio.devsocio.ui.Avatar
import com.devsocio.devsocio.ui.EmptyState
import com.devsocio.devsocio.ui.PaperCard
import com.devsocio.devsocio.ui.Pill
import com.devsocio.devsocio.ui.PrimaryButton
import com.devsocio.devsocio.ui.SecondaryButton
import com.devsocio.devsocio.ui.SectionLabel
import com.devsocio.devsocio.ui.ConfirmDialog
import com.devsocio.devsocio.ui.toast
import kotlinx.coroutines.launch

private enum class IdeaSort(val label: String) {
    NEWEST("Newest"), INVESTED("Most invested"), SCORE("AI score")
}

@Composable
fun IdeasScreen(
    vm: AppViewModel,
    onOpenProfile: (String) -> Unit,
    onOpenChat: (String) -> Unit,
) {
    val c = paperColors()
    val ideas by vm.ideas.collectAsStateWithLifecycle()
    val me by vm.profile.collectAsStateWithLifecycle()
    val admin by vm.adminClaim.collectAsStateWithLifecycle()
    var sort by remember { mutableStateOf(IdeaSort.NEWEST) }
    var sortOpen by remember { mutableStateOf(false) }
    var showNew by remember { mutableStateOf(false) }

    val sorted = remember(ideas, sort) {
        when (sort) {
            IdeaSort.NEWEST -> ideas.sortedByDescending { it.createdAtMillis ?: 0L }
            IdeaSort.INVESTED -> ideas.sortedByDescending { it.invested }
            IdeaSort.SCORE -> ideas.sortedByDescending { it.aiScore ?: 0.0 }
        }
    }

    Column(modifier = Modifier.fillMaxSize().background(c.bg)) {
        Column(modifier = Modifier.fillMaxWidth().background(c.bg).statusBarsPadding()) {
            Row(
                modifier = Modifier.fillMaxWidth().height(58.dp).padding(horizontal = 16.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Box(modifier = Modifier.size(32.dp).clip(RoundedCornerShape(9.dp)).background(c.warning), contentAlignment = Alignment.Center) {
                    Icon(Icons.Outlined.Lightbulb, contentDescription = null, tint = Color.White, modifier = Modifier.size(18.dp))
                }
                Spacer(Modifier.width(10.dp))
                Text("Ideas", style = MaterialTheme.typography.headlineSmall, color = c.ink)
                Spacer(Modifier.weight(1f))
                Box {
                    IconButton(onClick = { sortOpen = true }) {
                        Icon(Icons.Outlined.Sort, contentDescription = "Sort ideas", tint = c.ink)
                    }
                    DropdownMenu(expanded = sortOpen, onDismissRequest = { sortOpen = false }, containerColor = c.surface) {
                        IdeaSort.entries.forEach { s ->
                            DropdownMenuItem(
                                text = {
                                    Text(
                                        s.label,
                                        color = if (s == sort) c.cobalt else c.ink,
                                        fontWeight = if (s == sort) FontWeight.Bold else FontWeight.Normal,
                                        fontSize = 14.sp,
                                    )
                                },
                                onClick = { sort = s; sortOpen = false },
                            )
                        }
                    }
                }
            }
            Row(modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 4.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                SectionLabel("${sorted.size} ideas")
                Spacer(Modifier.weight(1f))
                SectionLabel("Sorted: ${sort.label}")
            }
            Spacer(Modifier.height(8.dp))
            Box(Modifier.fillMaxWidth().height(1.dp).background(c.border))
        }

        Box(modifier = Modifier.weight(1f).fillMaxWidth()) {
            if (sorted.isEmpty()) {
                EmptyState(
                    icon = Icons.Outlined.Lightbulb,
                    title = "No ideas yet",
                    subtitle = "Share the first idea and get an AI market score.",
                    modifier = Modifier.padding(top = 60.dp),
                )
            } else {
                LazyColumn(modifier = Modifier.fillMaxSize(), contentPadding = PaddingValues(top = 6.dp, bottom = 96.dp)) {
                    items(sorted, key = { it.ideaId }) { idea ->
                        IdeaCard(
                            vm = vm,
                            idea = idea,
                            meUid = me?.uid,
                            admin = admin,
                            onOpenProfile = onOpenProfile,
                            onOpenChat = onOpenChat,
                        )
                    }
                }
            }
            if (me != null) {
                FloatingActionButton(
                    onClick = { showNew = true },
                    containerColor = c.cobalt,
                    contentColor = Color.White,
                    shape = RoundedCornerShape(16.dp),
                    modifier = Modifier.align(Alignment.BottomEnd).padding(18.dp),
                ) {
                    Row(modifier = Modifier.padding(horizontal = 16.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Icon(Icons.Filled.Add, contentDescription = "New idea")
                        Text("New idea", fontWeight = FontWeight.Bold, fontSize = 14.sp)
                    }
                }
            }
        }
    }

    if (showNew) {
        NewIdeaSheet(vm = vm, onDismiss = { showNew = false })
    }
}

@Composable
private fun IdeaCard(
    vm: AppViewModel,
    idea: Idea,
    meUid: String?,
    admin: Boolean,
    onOpenProfile: (String) -> Unit,
    onOpenChat: (String) -> Unit,
) {
    val c = paperColors()
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val me by vm.profile.collectAsStateWithLifecycle()
    val isMine = meUid != null && meUid == idea.authorUid
    val canDelete = isMine || admin
    var busy by remember { mutableStateOf(false) }
    var confirmDelete by remember { mutableStateOf(false) }

    PaperCard(
        modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
        padding = PaddingValues(14.dp),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Avatar(
                url = idea.author.avatar,
                name = idea.author.displayName.ifEmpty { idea.author.username },
                size = 38.dp,
                onClick = { if (idea.author.username.isNotEmpty()) onOpenProfile(idea.author.username) },
            )
            Spacer(Modifier.width(10.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    idea.author.displayName.ifEmpty { idea.author.username.ifEmpty { "Developer" } },
                    color = c.ink,
                    fontWeight = FontWeight.SemiBold,
                    fontSize = 14.sp,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text("@${idea.author.username}", color = c.muted, fontSize = 12.sp, maxLines = 1)
                    idea.createdAtMillis?.let { Text(" · ${timeAgo(it)}", color = c.muted, fontSize = 12.sp) }
                }
            }
            if (canDelete) {
                IconButton(
                    onClick = { confirmDelete = true },
                    modifier = Modifier.size(34.dp),
                ) {
                    Icon(Icons.Outlined.DeleteOutline, contentDescription = "Delete idea", tint = c.muted, modifier = Modifier.size(18.dp))
                }
            }
            idea.aiScore?.let { score -> ScoreRing(score) }
        }
        Spacer(Modifier.height(10.dp))
        if (idea.title.isNotEmpty() && idea.body.isNotEmpty() && idea.title != idea.body.take(idea.title.length)) {
            Text(idea.title, color = c.ink, fontWeight = FontWeight.Bold, fontSize = 15.sp, lineHeight = 21.sp)
            Spacer(Modifier.height(4.dp))
        }
        Text(idea.description, color = c.inkSoft, fontSize = 14.sp, lineHeight = 21.sp)
        if (idea.strengths.isNotEmpty() || idea.weaknesses.isNotEmpty()) {
            Spacer(Modifier.height(10.dp))
            AnalysisBox(IdeaScore(idea.aiScore ?: 0.0, idea.strengths, idea.weaknesses, idea.competitors))
        }
        Spacer(Modifier.height(10.dp))
        Row(verticalAlignment = Alignment.CenterVertically) {
            Icon(Icons.Outlined.TrendingUp, contentDescription = null, tint = c.tangerine, modifier = Modifier.size(16.dp))
            Spacer(Modifier.width(4.dp))
            Text("${idea.invested} invested", color = c.muted, fontSize = 13.sp)
            Spacer(Modifier.weight(1f))
            if (!isMine && me != null) {
                TextButton(
                    onClick = {
                        val user = me ?: return@TextButton
                        if (busy) return@TextButton
                        busy = true
                        scope.launch {
                            try {
                                val target = vm.container.userRepository.fetchByUid(idea.authorUid)
                                if (target == null) {
                                    context.toast("Could not find that developer.")
                                    return@launch
                                }
                                val cid = vm.container.messageRepository.requestCollab(user, target, idea.description)
                                if (cid != null) {
                                    context.toast("Collab request sent!")
                                    onOpenChat(idea.authorUid)
                                }
                            } catch (e: Exception) {
                                context.toast(friendlyError(e, "Could not send collab request."))
                            } finally {
                                busy = false
                            }
                        }
                    },
                    enabled = !busy,
                ) {
                    Text("Collab", color = c.cobalt, fontWeight = FontWeight.Bold, fontSize = 13.sp)
                }
                Spacer(Modifier.width(4.dp))
                PrimaryButton(
                    text = "Invest 50",
                    onClick = {
                        val user = me ?: return@PrimaryButton
                        if (user.credits < 50) {
                            context.toast("Need 50 credits to invest.")
                            return@PrimaryButton
                        }
                        busy = true
                        scope.launch {
                            try {
                                vm.container.creditsApi.investIdea(idea.ideaId)
                                context.toast("Invested 50 credits")
                            } catch (e: Exception) {
                                context.toast(friendlyError(e, "Could not invest right now."))
                            } finally {
                                busy = false
                            }
                        }
                    },
                    enabled = !busy,
                    modifier = Modifier.height(40.dp),
                )
            }
        }
    }

    if (confirmDelete) {
        ConfirmDialog(
            title = "Delete idea?",
            message = "This will permanently remove this idea from the board.",
            confirmLabel = "Delete",
            destructive = true,
            onConfirm = {
                scope.launch {
                    try {
                        vm.container.socialRepository.deleteIdea(idea.ideaId)
                        context.toast("Idea deleted.")
                    } catch (e: Exception) {
                        context.toast(friendlyError(e, "Could not delete idea."))
                    }
                }
            },
            onDismiss = { confirmDelete = false },
        )
    }
}

@Composable
private fun ScoreRing(score: Double) {
    val color = when {
        score >= 7.0 -> Color(0xFF0B7A45)
        score >= 4.0 -> Color(0xFFB45309)
        else -> Color(0xFFC8322B)
    }
    Box(
        modifier = Modifier.size(44.dp).clip(CircleShape).background(color),
        contentAlignment = Alignment.Center,
    ) {
        Text(String.format(java.util.Locale.US, "%.1f", score), color = Color.White, fontWeight = FontWeight.Bold, fontSize = 13.sp)
    }
}

@Composable
private fun AnalysisBox(score: IdeaScore) {
    val c = paperColors()
    Column(
        modifier = Modifier.fillMaxWidth().clip(RoundedCornerShape(12.dp)).background(c.cobaltTint).border(1.dp, c.cobalt.copy(alpha = 0.2f), RoundedCornerShape(12.dp)).padding(12.dp),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            Icon(Icons.Outlined.AutoAwesome, contentDescription = null, tint = c.cobalt, modifier = Modifier.size(14.dp))
            Text(
                "AI market score: ${String.format(java.util.Locale.US, "%.1f", score.score)}/10",
                color = c.ink,
                fontWeight = FontWeight.Bold,
                fontSize = 13.sp,
            )
        }
        score.strengths.forEach { s ->
            Row(modifier = Modifier.padding(top = 5.dp), verticalAlignment = Alignment.Top) {
                Icon(Icons.Outlined.CheckCircle, contentDescription = null, tint = Color(0xFF0B7A45), modifier = Modifier.size(14.dp))
                Spacer(Modifier.width(6.dp))
                Text(s, color = c.inkSoft, fontSize = 12.sp, lineHeight = 17.sp)
            }
        }
        score.weaknesses.forEach { w ->
            Row(modifier = Modifier.padding(top = 5.dp), verticalAlignment = Alignment.Top) {
                Icon(Icons.Outlined.WarningAmber, contentDescription = null, tint = c.warning, modifier = Modifier.size(14.dp))
                Spacer(Modifier.width(6.dp))
                Text(w, color = c.inkSoft, fontSize = 12.sp, lineHeight = 17.sp)
            }
        }
        if (score.competitors.isNotEmpty()) {
            Spacer(Modifier.height(6.dp))
            Text("Competitors: ${score.competitors.joinToString(", ")}", color = c.muted, fontSize = 12.sp, lineHeight = 17.sp)
        }
    }
}

@Composable
private fun NewIdeaSheet(vm: AppViewModel, onDismiss: () -> Unit) {
    val c = paperColors()
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val me by vm.profile.collectAsStateWithLifecycle()
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    var body by remember { mutableStateOf("") }
    var score by remember { mutableStateOf<IdeaScore?>(null) }
    var analyzing by remember { mutableStateOf(false) }
    var posting by remember { mutableStateOf(false) }

    ModalBottomSheet(onDismissRequest = onDismiss, sheetState = sheetState, containerColor = c.surface) {
        Column(
            modifier = Modifier.fillMaxWidth().verticalScroll(rememberScrollState()).padding(horizontal = 20.dp).padding(bottom = 24.dp).imePadding(),
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Box(modifier = Modifier.size(34.dp).clip(RoundedCornerShape(10.dp)).background(c.warning.copy(alpha = 0.15f)), contentAlignment = Alignment.Center) {
                    Icon(Icons.Outlined.Lightbulb, contentDescription = null, tint = c.warning, modifier = Modifier.size(19.dp))
                }
                Spacer(Modifier.width(10.dp))
                Text("Share an idea", style = MaterialTheme.typography.headlineMedium, color = c.ink)
                Spacer(Modifier.weight(1f))
                IconButton(onClick = onDismiss) {
                    Icon(Icons.Outlined.Close, contentDescription = "Close", tint = c.muted)
                }
            }
            Spacer(Modifier.height(12.dp))
            AppTextField(
                value = body,
                onValueChange = { if (it.length <= 3999) body = it },
                label = "Describe your startup or project idea...",
                singleLine = false,
                minLines = 4,
                supportingText = if (body.length > 3500) "${body.length}/3999" else null,
                enabled = !posting,
            )
            score?.let {
                Spacer(Modifier.height(12.dp))
                AnalysisBox(it)
            }
            Spacer(Modifier.height(14.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp), verticalAlignment = Alignment.CenterVertically) {
                SecondaryButton(
                    text = if (analyzing) "Analyzing..." else "Analyze",
                    onClick = {
                        val text = body.trim()
                        if (text.isEmpty() || analyzing) return@SecondaryButton
                        analyzing = true
                        scope.launch {
                            try {
                                score = vm.container.aiClient.scoreIdea(text)
                            } catch (_: Exception) {
                                context.toast("AI unavailable.")
                            } finally {
                                analyzing = false
                            }
                        }
                    },
                    modifier = Modifier.weight(1f),
                    enabled = !analyzing && !posting,
                    icon = Icons.Outlined.AutoAwesome,
                )
                PrimaryButton(
                    text = "Post idea",
                    onClick = {
                        val user = me ?: return@PrimaryButton
                        val text = body.trim()
                        if (text.isEmpty()) {
                            context.toast("Write your idea first.")
                            return@PrimaryButton
                        }
                        posting = true
                        scope.launch {
                            try {
                                val input = LinkedHashMap<String, Any?>()
                                input["body"] = text
                                input["authorUid"] = user.uid
                                input["author"] = user.asAuthor.toMap()
                                score?.let { s ->
                                    input["aiScore"] = s.score
                                    input["strengths"] = s.strengths
                                    input["weaknesses"] = s.weaknesses
                                    input["competitors"] = s.competitors
                                }
                                vm.container.socialRepository.createIdea(input)
                                context.toast("Idea posted!")
                                onDismiss()
                            } catch (e: Exception) {
                                context.toast(friendlyError(e, "Could not post idea."))
                                posting = false
                            }
                        }
                    },
                    modifier = Modifier.weight(1f),
                    loading = posting,
                    enabled = !posting && !analyzing,
                )
            }
        }
    }
}
