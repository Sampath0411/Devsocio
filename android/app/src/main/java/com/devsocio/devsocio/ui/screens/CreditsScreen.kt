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
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.TrendingUp
import androidx.compose.material.icons.outlined.AddCircleOutline
import androidx.compose.material.icons.outlined.ContentCopy
import androidx.compose.material.icons.outlined.LocalFireDepartment
import androidx.compose.material.icons.outlined.MonetizationOn
import androidx.compose.material.icons.outlined.RemoveCircleOutline
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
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
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.devsocio.devsocio.AppViewModel
import com.devsocio.devsocio.core.Env
import com.devsocio.devsocio.core.REWARDS
import com.devsocio.devsocio.core.friendlyError
import com.devsocio.devsocio.core.paperColors
import com.devsocio.devsocio.core.timeAgo
import com.devsocio.devsocio.ui.Avatar
import com.devsocio.devsocio.ui.PaperCard
import com.devsocio.devsocio.ui.PrimaryButton
import com.devsocio.devsocio.ui.SectionLabel
import com.devsocio.devsocio.ui.TopBar
import com.devsocio.devsocio.ui.toast
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import java.util.Random

@Composable
fun CreditsScreen(vm: AppViewModel, onBack: () -> Unit) {
    val c = paperColors()
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val clipboard = LocalClipboardManager.current
    val me by vm.profile.collectAsStateWithLifecycle()
    val log by vm.creditLog.collectAsStateWithLifecycle()
    val users by vm.users.collectAsStateWithLifecycle()
    var claiming by remember { mutableStateOf(false) }
    var redeemingKey by remember { mutableStateOf<String?>(null) }
    var spendingKey by remember { mutableStateOf<String?>(null) }

    val leaderboard = remember(users) { users.sortedByDescending { it.credits }.take(5) }

    Column(modifier = Modifier.fillMaxSize().background(c.bg)) {
        TopBar(title = "Credits", onBack = onBack)
        val user = me
        if (user == null) {
            Box(Modifier.fillMaxSize())
        } else {
            LazyColumn(modifier = Modifier.fillMaxSize(), contentPadding = PaddingValues(horizontal = 16.dp, vertical = 14.dp)) {
                item {
                    // Balance card
                    Column(
                        modifier = Modifier.fillMaxWidth().clip(RoundedCornerShape(18.dp)).background(c.ink).padding(20.dp),
                    ) {
                        Text("YOUR BALANCE", color = Color(0xFFB9B4AA), fontFamily = FontFamily.Monospace, fontSize = 11.sp, letterSpacing = 1.2.sp, fontWeight = FontWeight.Bold)
                        Spacer(Modifier.height(8.dp))
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(Icons.Outlined.MonetizationOn, contentDescription = null, tint = Color(0xFFFFC24B), modifier = Modifier.size(30.dp))
                            Spacer(Modifier.width(8.dp))
                            Text("${user.credits}", color = Color.White, fontFamily = FontFamily.Serif, fontWeight = FontWeight.Bold, fontSize = 42.sp)
                            Spacer(Modifier.width(8.dp))
                            Text("credits", color = Color(0xFFB9B4AA), fontSize = 14.sp, modifier = Modifier.padding(top = 16.dp))
                        }
                        if (user.loginStreak > 0) {
                            Spacer(Modifier.height(6.dp))
                            Row(
                                modifier = Modifier.clip(RoundedCornerShape(50)).background(Color.White.copy(alpha = 0.1f)).padding(horizontal = 10.dp, vertical = 5.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(5.dp),
                            ) {
                                Icon(Icons.Outlined.LocalFireDepartment, contentDescription = null, tint = Color(0xFFFF7A52), modifier = Modifier.size(14.dp))
                                Text("${user.loginStreak}-day streak", color = Color.White, fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
                            }
                        }
                        Spacer(Modifier.height(16.dp))
                        PrimaryButton(
                            text = if (claiming) "Claiming..." else "Claim daily bonus",
                            onClick = {
                                if (claiming) return@PrimaryButton
                                claiming = true
                                scope.launch {
                                    try {
                                        val awarded = vm.container.creditsApi.dailyLogin().optInt("awarded", 0)
                                        context.toast(
                                            if (awarded > 0) "Daily bonus: +$awarded credits!" else "Already claimed today - come back tomorrow.",
                                        )
                                    } catch (e: Exception) {
                                        context.toast(friendlyError(e, "Could not claim right now."))
                                    } finally {
                                        claiming = false
                                    }
                                }
                            },
                            modifier = Modifier.fillMaxWidth(),
                            loading = claiming,
                        )
                    }
                    Spacer(Modifier.height(20.dp))

                    // Referral
                    SectionLabel("Refer & earn")
                    Spacer(Modifier.height(8.dp))
                    PaperCard(padding = PaddingValues(14.dp)) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text("Your referral code", color = c.ink, fontWeight = FontWeight.SemiBold, fontSize = 14.sp)
                                Spacer(Modifier.height(2.dp))
                                Text(user.username, color = c.cobalt, fontWeight = FontWeight.Bold, fontFamily = FontFamily.Monospace, fontSize = 15.sp)
                                Spacer(Modifier.height(4.dp))
                                Text("Earn credits when friends join with your code.", color = c.muted, fontSize = 12.sp, lineHeight = 17.sp)
                            }
                            IconButton(onClick = {
                                val link = Env.signupUrl(user.username)
                                val text = "Join me on DevSocio! Use code: ${user.username}\n$link"
                                clipboard.setText(AnnotatedString(text))
                                context.toast("Referral link copied!")
                            }) {
                                Icon(Icons.Outlined.ContentCopy, contentDescription = "Copy referral link", tint = c.cobalt)
                            }
                        }
                    }
                    Spacer(Modifier.height(20.dp))

                    // Rewards shop
                    SectionLabel("Rewards shop")
                    Spacer(Modifier.height(8.dp))
                }

                itemsIndexed(REWARDS, key = { _, r -> r.spendKey }) { _, reward ->
                    PaperCard(modifier = Modifier.padding(bottom = 8.dp), padding = PaddingValues(12.dp)) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Box(
                                modifier = Modifier.size(40.dp).clip(RoundedCornerShape(10.dp)).background(c.cobaltTint),
                                contentAlignment = Alignment.Center,
                            ) {
                                Icon(reward.icon, contentDescription = null, tint = c.cobalt, modifier = Modifier.size(20.dp))
                            }
                            Spacer(Modifier.width(12.dp))
                            Column(modifier = Modifier.weight(1f)) {
                                Text(reward.title, color = c.ink, fontWeight = FontWeight.SemiBold, fontSize = 14.sp)
                                Text(reward.description, color = c.muted, fontSize = 12.sp, lineHeight = 16.sp)
                            }
                            Spacer(Modifier.width(8.dp))
                            val busy = redeemingKey == reward.spendKey
                            val enabled = redeemingKey == null && !claiming
                            Box(
                                modifier = Modifier.clip(RoundedCornerShape(10.dp))
                                    .background(if (reward.cost <= user.credits) c.cobalt else c.surface3)
                                    .clickable(enabled = enabled) {
                                        if (redeemingKey != null) return@clickable
                                        if (user.credits < reward.cost) {
                                            context.toast("Not enough credits.")
                                            return@clickable
                                        }
                                        redeemingKey = reward.spendKey
                                        scope.launch {
                                            try {
                                                var targetId: String? = null
                                                if (reward.spendKey == "redeem_featured") {
                                                    val posts = vm.container.postRepository.watchUserPosts(user.uid).first()
                                                    if (posts.isEmpty()) {
                                                        context.toast("Create a post first to feature it.")
                                                        return@launch
                                                    }
                                                    targetId = posts.first().postId
                                                }
                                                spendingKey = reward.spendKey
                                                val idem = "redeem_${reward.spendKey}_${System.currentTimeMillis()}_${Random().nextInt(Int.MAX_VALUE).toString(36)}"
                                                vm.container.creditsApi.spend(reward.spendKey, targetId = targetId, idempotencyKey = idem)
                                                context.toast("Redeemed: ${reward.title}")
                                            } catch (e: Exception) {
                                                context.toast(friendlyError(e, "Could not redeem right now."))
                                            } finally {
                                                redeemingKey = null
                                                spendingKey = null
                                            }
                                        }
                                    }
                                    .padding(horizontal = 12.dp, vertical = 9.dp),
                                contentAlignment = Alignment.Center,
                            ) {
                                if (busy) {
                                    CircularProgressIndicator(modifier = Modifier.size(16.dp), color = Color.White, strokeWidth = 2.dp)
                                } else {
                                    Text("${reward.cost}", color = if (reward.cost <= user.credits) Color.White else c.muted, fontWeight = FontWeight.Bold, fontSize = 13.sp)
                                }
                            }
                        }
                    }
                }

                item {
                    Spacer(Modifier.height(12.dp))
                    SectionLabel("Weekly leaderboard")
                    Spacer(Modifier.height(8.dp))
                }
                itemsIndexed(leaderboard, key = { _, u -> u.uid }) { index, u ->
                    val rank = index + 1
                    PaperCard(modifier = Modifier.padding(bottom = 6.dp), padding = PaddingValues(horizontal = 12.dp, vertical = 9.dp)) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Box(
                                modifier = Modifier.size(30.dp).clip(CircleShape).background(if (rank <= 3) c.warningTint else c.surface2),
                                contentAlignment = Alignment.Center,
                            ) {
                                Text("$rank", color = if (rank <= 3) c.warning else c.ink, fontWeight = FontWeight.Bold, fontSize = 13.sp)
                            }
                            Spacer(Modifier.width(10.dp))
                            Avatar(url = u.avatar, name = u.displayName.ifEmpty { u.username }, size = 28.dp)
                            Spacer(Modifier.width(8.dp))
                            Text(
                                u.displayName.ifEmpty { u.username },
                                color = c.ink,
                                fontWeight = if (u.uid == user.uid) FontWeight.Bold else FontWeight.Medium,
                                fontSize = 13.5.sp,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.weight(1f),
                            )
                            Text("${u.credits} cr", color = c.warning, fontWeight = FontWeight.Bold, fontSize = 13.sp)
                        }
                    }
                }

                item {
                    Spacer(Modifier.height(12.dp))
                    SectionLabel("Transaction history")
                    Spacer(Modifier.height(8.dp))
                    if (log.isEmpty()) {
                        Text("No transactions yet.", color = c.muted, fontSize = 13.sp, modifier = Modifier.padding(vertical = 8.dp))
                    }
                }
                itemsIndexed(log, key = { _, t -> t.id }) { _, tx ->
                    Row(
                        modifier = Modifier.fillMaxWidth().padding(vertical = 7.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Icon(
                            if (tx.amount >= 0) Icons.Outlined.AddCircleOutline else Icons.Outlined.RemoveCircleOutline,
                            contentDescription = null,
                            tint = if (tx.amount >= 0) c.success else c.danger,
                            modifier = Modifier.size(20.dp),
                        )
                        Spacer(Modifier.width(10.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text(tx.description.ifEmpty { if (tx.amount >= 0) "Credits earned" else "Credits spent" }, color = c.ink, fontSize = 13.5.sp, maxLines = 2, overflow = TextOverflow.Ellipsis)
                            tx.createdAtMillis?.let { Text(timeAgo(it), color = c.muted, fontSize = 11.sp) }
                        }
                        Spacer(Modifier.width(8.dp))
                        Text(
                            (if (tx.amount >= 0) "+" else "") + tx.amount,
                            color = if (tx.amount >= 0) c.success else c.danger,
                            fontWeight = FontWeight.Bold,
                            fontSize = 13.5.sp,
                        )
                    }
                }
                item { Spacer(Modifier.height(24.dp)) }
            }
        }
    }
}
