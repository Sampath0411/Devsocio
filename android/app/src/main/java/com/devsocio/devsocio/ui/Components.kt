package com.devsocio.devsocio.ui

import android.content.Context
import android.content.Intent
import android.net.Uri
import android.widget.Toast
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.ClickableText
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ArrowBack
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.ErrorOutline
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import coil.compose.SubcomposeAsyncImage
import coil.request.ImageRequest
import com.devsocio.devsocio.AppViewModel
import com.devsocio.devsocio.core.AppUser
import com.devsocio.devsocio.core.PostType
import com.devsocio.devsocio.core.paperColors
import com.devsocio.devsocio.core.safeExternalUrl
import java.util.Locale

val LocalAppViewModel = androidx.compose.runtime.staticCompositionLocalOf<AppViewModel> {
    error("AppViewModel was not provided")
}

fun Context.toast(message: String) {
    Toast.makeText(this, message, Toast.LENGTH_SHORT).show()
}

fun openExternal(context: Context, raw: String) {
    val url = safeExternalUrl(raw) ?: run {
        context.toast("That link doesn't look valid.")
        return
    }
    try {
        context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(url)))
    } catch (_: Exception) {
        context.toast("No app can open that link.")
    }
}

fun shareText(context: Context, text: String) {
    try {
        val intent = Intent(Intent.ACTION_SEND).apply {
            type = "text/plain"
            putExtra(Intent.EXTRA_TEXT, text)
        }
        context.startActivity(Intent.createChooser(intent, "Share"))
    } catch (_: Exception) {
        context.toast("Sharing isn't available.")
    }
}

@Composable
fun AppLogo(modifier: Modifier = Modifier, size: Int = 30) {
    val c = paperColors()
    Box(
        modifier = modifier.size(size.dp).clip(RoundedCornerShape((size * 0.28f).dp)).background(c.cobalt),
        contentAlignment = Alignment.Center,
    ) {
        Text(
            "</>",
            color = Color.White,
            fontFamily = FontFamily.Monospace,
            fontWeight = FontWeight.Bold,
            fontSize = (size * 0.36f).sp,
        )
    }
}

@Composable
fun Avatar(
    url: String?,
    name: String,
    size: Dp = 40.dp,
    founder: Boolean = false,
    online: Boolean? = null,
    onClick: (() -> Unit)? = null,
) {
    val c = paperColors()
    val initial = name.trim().take(1).uppercase(Locale.US).ifEmpty { "D" }
    val baseModifier = if (onClick != null) Modifier.clip(CircleShape).clickable(onClick = onClick) else Modifier
    Box(modifier = baseModifier.then(if (founder) Modifier.border(2.dp, Brush.sweepGradient(listOf(c.cobalt, c.tangerine, c.cobalt)), CircleShape).padding(3.dp) else Modifier)) {
        Box(
            modifier = Modifier.size(size).clip(CircleShape).background(c.cobaltTint),
            contentAlignment = Alignment.Center,
        ) {
            if (url.isNullOrBlank()) {
                Text(initial, color = c.cobalt, fontWeight = FontWeight.Bold, fontSize = (size.value * 0.4f).sp)
            } else {
                val context = LocalContext.current
                SubcomposeAsyncImage(
                    model = ImageRequest.Builder(context).data(url).crossfade(true).build(),
                    contentDescription = "$name avatar",
                    contentScale = ContentScale.Crop,
                    modifier = Modifier.fillMaxSize(),
                    loading = {
                        Box(Modifier.fillMaxSize().background(c.cobaltTint), contentAlignment = Alignment.Center) {
                            Text(initial, color = c.cobalt, fontWeight = FontWeight.Bold, fontSize = (size.value * 0.4f).sp)
                        }
                    },
                    error = {
                        Box(Modifier.fillMaxSize().background(c.cobaltTint), contentAlignment = Alignment.Center) {
                            Text(initial, color = c.cobalt, fontWeight = FontWeight.Bold, fontSize = (size.value * 0.4f).sp)
                        }
                    },
                )
            }
        }
        if (online == true) {
            Box(
                modifier = Modifier
                    .align(Alignment.BottomEnd)
                    .size((size.value * 0.28f).coerceAtLeast(9f).dp)
                    .clip(CircleShape)
                    .background(c.surface)
                    .padding(1.5.dp)
                    .clip(CircleShape)
                    .background(Color(0xFF22A55B)),
            )
        }
    }
}

@Composable
fun PaperCard(
    modifier: Modifier = Modifier,
    padding: PaddingValues = PaddingValues(16.dp),
    onClick: (() -> Unit)? = null,
    content: @Composable ColumnScope.() -> Unit,
) {
    val c = paperColors()
    val shape = RoundedCornerShape(16.dp)
    Column(
        modifier = modifier
            .fillMaxWidth()
            .clip(shape)
            .background(c.surface)
            .border(1.dp, c.border, shape)
            .then(if (onClick != null) Modifier.clickable(onClick = onClick) else Modifier)
            .padding(padding),
        content = content,
    )
}

@Composable
fun PrimaryButton(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    loading: Boolean = false,
    icon: ImageVector? = null,
) {
    val c = paperColors()
    Button(
        onClick = onClick,
        enabled = enabled && !loading,
        modifier = modifier.height(48.dp),
        shape = RoundedCornerShape(12.dp),
        colors = ButtonDefaults.buttonColors(containerColor = c.cobalt, contentColor = Color.White, disabledContainerColor = c.cobalt.copy(alpha = 0.35f), disabledContentColor = Color.White.copy(alpha = 0.8f)),
        contentPadding = PaddingValues(horizontal = 18.dp),
    ) {
        if (loading) {
            CircularProgressIndicator(modifier = Modifier.size(18.dp), color = Color.White, strokeWidth = 2.dp)
        } else if (icon != null) {
            Icon(icon, contentDescription = null, modifier = Modifier.size(18.dp))
        }
        if (loading || icon != null) Spacer(Modifier.width(8.dp))
        Text(text, fontWeight = FontWeight.SemiBold, fontSize = 14.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
    }
}

@Composable
fun SecondaryButton(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    icon: ImageVector? = null,
) {
    val c = paperColors()
    OutlinedButton(
        onClick = onClick,
        enabled = enabled,
        modifier = modifier.height(44.dp),
        shape = RoundedCornerShape(12.dp),
        border = BorderStroke(1.dp, c.border),
        colors = ButtonDefaults.outlinedButtonColors(containerColor = c.surface, contentColor = c.ink),
        contentPadding = PaddingValues(horizontal = 14.dp),
    ) {
        if (icon != null) {
            Icon(icon, contentDescription = null, modifier = Modifier.size(17.dp), tint = c.ink)
            Spacer(Modifier.width(6.dp))
        }
        Text(text, fontWeight = FontWeight.SemiBold, fontSize = 13.sp, maxLines = 1)
    }
}

@Composable
fun GhostButton(text: String, onClick: () -> Unit, modifier: Modifier = Modifier, enabled: Boolean = true, color: Color? = null) {
    val c = paperColors()
    TextButton(onClick = onClick, enabled = enabled, modifier = modifier, shape = RoundedCornerShape(10.dp)) {
        Text(text, color = color ?: c.cobalt, fontWeight = FontWeight.SemiBold, fontSize = 13.sp)
    }
}

@Composable
fun Pill(
    text: String,
    selected: Boolean = false,
    onClick: (() -> Unit)? = null,
    modifier: Modifier = Modifier,
    tint: Color? = null,
) {
    val c = paperColors()
    val bg = if (selected) c.ink else (tint?.copy(alpha = 0.12f) ?: c.surface2)
    val fg = if (selected) c.surface else (tint ?: c.inkSoft)
    Surface(
        modifier = modifier.then(if (onClick != null) Modifier.clip(RoundedCornerShape(50)).clickable(onClick = onClick) else Modifier),
        shape = RoundedCornerShape(50),
        color = bg,
    ) {
        Text(
            text,
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 7.dp),
            color = fg,
            fontSize = 12.sp,
            fontWeight = FontWeight.SemiBold,
            maxLines = 1,
        )
    }
}

@Composable
fun TypeBadge(type: PostType, modifier: Modifier = Modifier) {
    Surface(modifier = modifier, shape = RoundedCornerShape(50), color = type.tint.copy(alpha = 0.12f)) {
        Row(
            modifier = Modifier.padding(horizontal = 9.dp, vertical = 4.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(4.dp),
        ) {
            Icon(type.icon, contentDescription = null, tint = type.tint, modifier = Modifier.size(12.dp))
            Text(type.label, color = type.tint, fontSize = 11.sp, fontWeight = FontWeight.Bold, maxLines = 1)
        }
    }
}

@Composable
fun TopBar(
    title: String,
    onBack: (() -> Unit)? = null,
    subtitle: String? = null,
    actions: @Composable RowScope.() -> Unit = {},
) {
    val c = paperColors()
    Column(modifier = Modifier.fillMaxWidth().background(c.bg).statusBarsPadding()) {
        Row(
            modifier = Modifier.fillMaxWidth().height(56.dp).padding(horizontal = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            if (onBack != null) {
                IconButton(onClick = onBack) {
                    Icon(Icons.AutoMirrored.Outlined.ArrowBack, contentDescription = "Back", tint = c.ink)
                }
            } else {
                Spacer(Modifier.width(8.dp))
            }
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    title,
                    style = MaterialTheme.typography.headlineSmall,
                    color = c.ink,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                if (subtitle != null) {
                    Text(subtitle, color = c.muted, fontSize = 12.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                }
            }
            actions()
        }
        Box(Modifier.fillMaxWidth().height(1.dp).background(c.border))
    }
}

@Composable
fun SectionLabel(text: String, modifier: Modifier = Modifier) {
    Text(
        text.uppercase(Locale.US),
        modifier = modifier,
        color = paperColors().muted,
        fontFamily = FontFamily.Monospace,
        fontSize = 11.sp,
        fontWeight = FontWeight.Bold,
        letterSpacing = 1.2.sp,
    )
}

@Composable
fun EmptyState(icon: ImageVector, title: String, subtitle: String, modifier: Modifier = Modifier) {
    val c = paperColors()
    Column(
        modifier = modifier.fillMaxWidth().padding(horizontal = 28.dp, vertical = 48.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Box(
            modifier = Modifier.size(60.dp).clip(CircleShape).background(c.surface2),
            contentAlignment = Alignment.Center,
        ) {
            Icon(icon, contentDescription = null, tint = c.muted, modifier = Modifier.size(28.dp))
        }
        Spacer(Modifier.height(14.dp))
        Text(title, style = MaterialTheme.typography.titleMedium, color = c.ink, textAlign = TextAlign.Center)
        Spacer(Modifier.height(6.dp))
        Text(subtitle, color = c.muted, fontSize = 13.sp, textAlign = TextAlign.Center, lineHeight = 19.sp)
    }
}

@Composable
fun LoadingState(modifier: Modifier = Modifier) {
    Box(modifier = modifier.fillMaxWidth().padding(40.dp), contentAlignment = Alignment.Center) {
        CircularProgressIndicator(color = paperColors().cobalt, strokeWidth = 2.5.dp, modifier = Modifier.size(28.dp))
    }
}

@Composable
fun ErrorBanner(message: String, modifier: Modifier = Modifier, onRetry: (() -> Unit)? = null) {
    val c = paperColors()
    Surface(modifier = modifier.fillMaxWidth(), color = c.dangerTint, shape = RoundedCornerShape(12.dp)) {
        Row(
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Icon(Icons.Outlined.ErrorOutline, contentDescription = null, tint = c.danger, modifier = Modifier.size(18.dp))
            Text(message, color = c.danger, fontSize = 13.sp, modifier = Modifier.weight(1f))
            if (onRetry != null) {
                TextButton(onClick = onRetry, contentPadding = PaddingValues(horizontal = 8.dp)) {
                    Text("Retry", color = c.danger, fontWeight = FontWeight.Bold, fontSize = 12.sp)
                }
            }
        }
    }
}

@Composable
fun UserRow(
    user: AppUser,
    modifier: Modifier = Modifier,
    subtitle: String? = null,
    thirdLine: String? = null,
    onClick: (() -> Unit)? = null,
    trailing: @Composable () -> Unit = {},
) {
    val c = paperColors()
    Row(
        modifier = modifier.fillMaxWidth().then(if (onClick != null) Modifier.clickable(onClick = onClick) else Modifier).padding(horizontal = 16.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Avatar(url = user.avatar, name = user.displayName.ifEmpty { user.username }, size = 44.dp, founder = user.founder, online = user.isOnline())
        Spacer(Modifier.width(12.dp))
        Column(modifier = Modifier.weight(1f)) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                Text(user.displayName.ifEmpty { user.username }, color = c.ink, fontWeight = FontWeight.SemiBold, fontSize = 14.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                if (user.verified) Text("✓", color = c.cobalt, fontSize = 12.sp, fontWeight = FontWeight.Bold)
                if (user.founder) Text("FOUNDER", color = c.tangerine, fontFamily = FontFamily.Monospace, fontSize = 9.sp, fontWeight = FontWeight.Bold)
            }
            Text(subtitle ?: "@${user.username} · ${user.devLevel}", color = c.muted, fontSize = 12.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
            if (!thirdLine.isNullOrEmpty()) {
                Text(thirdLine, color = c.muted, fontSize = 11.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
            }
        }
        Spacer(Modifier.width(8.dp))
        trailing()
    }
}

@Composable
fun Hairline(modifier: Modifier = Modifier) {
    Box(modifier.fillMaxWidth().height(1.dp).background(paperColors().border))
}

/**
 * Text with tappable URLs, #hashtags and @mentions.
 */
@Composable
fun LinkifiedText(
    text: String,
    modifier: Modifier = Modifier,
    style: TextStyle = TextStyle(fontSize = 15.sp, lineHeight = 22.sp),
    maxLines: Int = Int.MAX_VALUE,
    onHashtag: ((String) -> Unit)? = null,
    onMention: ((String) -> Unit)? = null,
) {
    val c = paperColors()
    val urlRegex = Regex("""https?://[^\s]+""")
    val tagRegex = Regex("""#[\p{L}\p{N}_]+""")
    val mentionRegex = Regex("""@[a-zA-Z0-9_]+""")
    val annotated = buildAnnotatedString {
        append(text)
        val occupied = ArrayList<IntRange>()
        fun overlaps(r: IntRange) = occupied.any { it.first <= r.last && r.first <= it.last }
        for (m in urlRegex.findAll(text)) {
            val r = m.range
            if (!overlaps(r)) {
                occupied.add(r)
                addStyle(SpanStyle(color = c.cobalt, fontWeight = FontWeight.Medium), r.first, r.last + 1)
                addStringAnnotation("url", m.value.trimEnd('.', ',', ')'), r.first, r.last + 1)
            }
        }
        for (m in tagRegex.findAll(text)) {
            val r = m.range
            if (!overlaps(r)) {
                occupied.add(r)
                addStyle(SpanStyle(color = c.cobalt, fontWeight = FontWeight.SemiBold), r.first, r.last + 1)
                addStringAnnotation("hashtag", m.value.lowercase(Locale.US), r.first, r.last + 1)
            }
        }
        for (m in mentionRegex.findAll(text)) {
            val r = m.range
            if (!overlaps(r)) {
                occupied.add(r)
                addStyle(SpanStyle(color = c.cobalt, fontWeight = FontWeight.SemiBold), r.first, r.last + 1)
                addStringAnnotation("mention", m.value.substring(1).lowercase(Locale.US), r.first, r.last + 1)
            }
        }
    }
    val context = LocalContext.current
    ClickableText(
        text = annotated,
        modifier = modifier,
        style = style.copy(color = c.ink),
        maxLines = maxLines,
        onClick = { offset ->
            val url = annotated.getStringAnnotations("url", offset, offset).firstOrNull()
            val tag = annotated.getStringAnnotations("hashtag", offset, offset).firstOrNull()
            val mention = annotated.getStringAnnotations("mention", offset, offset).firstOrNull()
            when {
                url != null -> openExternal(context, url.item)
                tag != null && onHashtag != null -> onHashtag(tag.item)
                mention != null && onMention != null -> onMention(mention.item)
            }
        },
    )
}

@Composable
fun ConfirmDialog(
    title: String,
    message: String,
    confirmLabel: String = "Confirm",
    destructive: Boolean = false,
    onConfirm: () -> Unit,
    onDismiss: () -> Unit,
) {
    val c = paperColors()
    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = c.surface,
        shape = RoundedCornerShape(18.dp),
        title = { Text(title, style = MaterialTheme.typography.headlineSmall, color = c.ink) },
        text = { Text(message, color = c.muted, fontSize = 14.sp, lineHeight = 20.sp) },
        confirmButton = {
            TextButton(onClick = { onConfirm(); onDismiss() }) {
                Text(confirmLabel, color = if (destructive) c.danger else c.cobalt, fontWeight = FontWeight.Bold)
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cancel", color = c.muted, fontWeight = FontWeight.SemiBold) }
        },
    )
}

@Composable
fun AppTextField(
    value: String,
    onValueChange: (String) -> Unit,
    label: String,
    modifier: Modifier = Modifier,
    leadingIcon: ImageVector? = null,
    trailingIcon: @Composable (() -> Unit)? = null,
    isPassword: Boolean = false,
    keyboardType: androidx.compose.ui.text.input.KeyboardType = androidx.compose.ui.text.input.KeyboardType.Text,
    singleLine: Boolean = true,
    minLines: Int = 1,
    enabled: Boolean = true,
    supportingText: String? = null,
) {
    val c = paperColors()
    OutlinedTextField(
        value = value,
        onValueChange = onValueChange,
        modifier = modifier.fillMaxWidth(),
        label = { Text(label, fontSize = 13.sp) },
        leadingIcon = leadingIcon?.let { { Icon(it, contentDescription = null, modifier = Modifier.size(19.dp)) } },
        trailingIcon = trailingIcon,
        singleLine = singleLine,
        minLines = minLines,
        enabled = enabled,
        isError = supportingText != null,
        supportingText = supportingText?.let { { Text(it, fontSize = 11.sp) } },
        visualTransformation = if (isPassword) androidx.compose.ui.text.input.PasswordVisualTransformation() else androidx.compose.ui.text.input.VisualTransformation.None,
        keyboardOptions = androidx.compose.foundation.text.KeyboardOptions(keyboardType = keyboardType),
        shape = RoundedCornerShape(12.dp),
        textStyle = TextStyle(fontSize = 14.sp, color = c.ink),
        colors = androidx.compose.material3.OutlinedTextFieldDefaults.colors(
            focusedBorderColor = c.cobalt,
            unfocusedBorderColor = c.border,
            disabledBorderColor = c.border,
            errorBorderColor = c.danger,
            focusedContainerColor = c.surface,
            unfocusedContainerColor = c.surface,
            disabledContainerColor = c.surface2,
            cursorColor = c.cobalt,
            focusedTextColor = c.ink,
            unfocusedTextColor = c.ink,
            disabledTextColor = c.muted,
            focusedLabelColor = c.cobalt,
            unfocusedLabelColor = c.muted,
            errorLabelColor = c.danger,
            focusedLeadingIconColor = c.muted,
            unfocusedLeadingIconColor = c.muted,
            focusedTrailingIconColor = c.muted,
            unfocusedTrailingIconColor = c.muted,
            errorSupportingTextColor = c.danger,
        ),
    )
}

@Composable
fun AppSwitch(checked: Boolean, onCheckedChange: (Boolean) -> Unit, enabled: Boolean = true) {
    val c = paperColors()
    androidx.compose.material3.Switch(
        checked = checked,
        onCheckedChange = onCheckedChange,
        enabled = enabled,
        colors = androidx.compose.material3.SwitchDefaults.colors(
            checkedThumbColor = Color.White,
            checkedTrackColor = c.cobalt,
            uncheckedThumbColor = c.surface,
            uncheckedTrackColor = c.surface3,
            uncheckedBorderColor = c.border,
            disabledCheckedTrackColor = c.cobalt.copy(alpha = 0.4f),
        ),
    )
}

@Composable
fun FullScreenImage(url: String, onDismiss: () -> Unit) {
    Dialog(onDismissRequest = onDismiss, properties = DialogProperties(usePlatformDefaultWidth = false)) {
        Box(modifier = Modifier.fillMaxSize().background(Color(0xF0000000)), contentAlignment = Alignment.Center) {
            SubcomposeAsyncImage(
                model = url,
                contentDescription = "Image",
                contentScale = ContentScale.Fit,
                modifier = Modifier.fillMaxSize().padding(12.dp),
                loading = { LoadingState() },
                error = { Text("Couldn't load image", color = Color.White) },
            )
            IconButton(onClick = onDismiss, modifier = Modifier.align(Alignment.TopEnd).statusBarsPadding().padding(8.dp)) {
                Icon(Icons.Outlined.Close, contentDescription = "Close", tint = Color.White)
            }
        }
    }
}
