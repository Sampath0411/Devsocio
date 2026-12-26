package com.devsocio.devsocio.core

import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.AutoAwesome
import androidx.compose.material.icons.outlined.Bolt
import androidx.compose.material.icons.outlined.Code
import androidx.compose.material.icons.outlined.HelpOutline
import androidx.compose.material.icons.outlined.Lightbulb
import androidx.compose.material.icons.outlined.LocalFireDepartment
import androidx.compose.material.icons.outlined.Palette
import androidx.compose.material.icons.outlined.PushPin
import androidx.compose.material.icons.outlined.RocketLaunch
import androidx.compose.material.icons.outlined.SentimentVerySatisfied
import androidx.compose.material.icons.outlined.TrendingUp
import androidx.compose.material.icons.outlined.Verified
import androidx.compose.material.icons.outlined.WorkspacePremium
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import com.devsocio.devsocio.BuildConfig

/**
 * Runtime configuration. Defaults point at the live Vercel deployment; override
 * per build with -PAPI_BASE=... / env vars (see app/build.gradle.kts).
 */
object Env {
    val apiBase: String = BuildConfig.API_BASE.trimEnd('/')
    val webBaseUrl: String = BuildConfig.WEB_BASE_URL.trimEnd('/')
    val cloudinaryCloud: String = BuildConfig.CLOUDINARY_CLOUD
    val cloudinaryPreset: String = BuildConfig.CLOUDINARY_PRESET
    val googleWebClientId: String = BuildConfig.GOOGLE_WEB_CLIENT_ID
    val githubRepoUrl: String = BuildConfig.GITHUB_REPO_URL

    val cloudinaryEnabled: Boolean get() = cloudinaryCloud.isNotEmpty() && cloudinaryPreset.isNotEmpty()

    val creditsUrl: String get() = "$apiBase/api/credits"
    val socialUrl: String get() = "$apiBase/api/social"
    val adminCreditsUrl: String get() = "$apiBase/api/adminCredits"
    val aiUrl: String get() = "$apiBase/api/ai"
    val agentUrl: String get() = "$apiBase/api/agent"

    fun postUrl(postId: String) = "$webBaseUrl/post/$postId"
    fun profileUrl(username: String) = "$webBaseUrl/u/$username"
    fun signupUrl(ref: String) = "$webBaseUrl/signup?ref=$ref"
}

object Constants {
    const val SUPPORT_EMAIL = "support@devsocio.app"
    const val OWNER_UID = "MQfcNaP1wwfe7v9ZOxwLtsbuRqn2"

    /** Reaction emojis for stories (mirrors Flutter kStoryReactions). */
    val STORY_REACTIONS = listOf("\uD83D\uDE80", "\uD83D\uDC80", "\uD83D\uDD25", "\uD83E\uDD2F", "\uD83D\uDC7E", "\u2705")

    /** Reaction emojis for chat messages (mirrors Flutter _kReactionEmojis). */
    val CHAT_REACTIONS = listOf("\u2764\uFE0F", "\uD83D\uDE02", "\uD83D\uDD25", "\uD83D\uDE2E", "\uD83D\uDE22", "\uD83D\uDE4F")

    val DEV_LEVELS = listOf("Builder", "Maker", "Founder")

    val TECH_STACK_OPTIONS = listOf(
        "React", "Vue", "Angular", "Svelte", "Next.js", "Node.js", "Express",
        "Python", "Django", "Flask", "FastAPI", "TypeScript", "JavaScript",
        "Go", "Rust", "Java", "Kotlin", "Swift", "Flutter", "Dart",
        "C++", "C#", ".NET", "Ruby", "Rails", "PHP", "Laravel",
        "PostgreSQL", "MongoDB", "Firebase", "Supabase", "GraphQL",
        "Docker", "Kubernetes", "AWS", "GCP", "TailwindCSS", "Figma",
    )

    val LOCK_TIMEOUT_OPTIONS = listOf(0, 15, 30, 60, 120, 300)

    const val MAX_UPLOAD_BYTES = 5 * 1024 * 1024
}

data class PostType(val label: String, val icon: ImageVector, val tint: Color)

val POST_TYPES = listOf(
    PostType("Code Snippet", Icons.Outlined.Code, Paper.Cobalt),
    PostType("Project Showcase", Icons.Outlined.RocketLaunch, Paper.Tangerine),
    PostType("Idea Post", Icons.Outlined.Lightbulb, Paper.Warning),
    PostType("Dev Meme", Icons.Outlined.SentimentVerySatisfied, Paper.Danger),
    PostType("Question / Help", Icons.Outlined.HelpOutline, Paper.Success),
    PostType("Opinion / Take", Icons.Outlined.LocalFireDepartment, Paper.Tangerine),
)

fun postTypeFor(label: String): PostType = POST_TYPES.firstOrNull { it.label == label } ?: POST_TYPES[0]

data class Reward(
    val spendKey: String,
    val title: String,
    val description: String,
    val cost: Int,
    val icon: ImageVector,
)

/** Credit shop items. Costs/effects are enforced server-side in /api/credits. */
val REWARDS = listOf(
    Reward("redeem_featured", "Featured Post", "Feature one of your posts for 24h", 200, Icons.Outlined.PushPin),
    Reward("redeem_profile_boost", "Profile Boost", "Boosted placement for 48h", 150, Icons.Outlined.TrendingUp),
    Reward("redeem_verified_badge", "Verified Badge", "Requests manual review for a verified badge", 500, Icons.Outlined.Verified),
    Reward("redeem_ai_persona", "Custom AI Persona", "Unlock a custom AI persona for your profile", 300, Icons.Outlined.AutoAwesome),
    Reward("redeem_extra_credits", "Extra Credits", "Exchange 80 credits for 50 credits back (net -30)", 80, Icons.Outlined.Bolt),
    Reward("redeem_theme", "Profile Theme", "Unlock premium profile themes", 100, Icons.Outlined.Palette),
    Reward("redeem_top_dev", "Top Dev Badge", "Permanent Top Dev badge on your profile", 1000, Icons.Outlined.WorkspacePremium),
)

fun lockTimeoutLabel(seconds: Int): String = when (seconds) {
    0 -> "Never"
    15 -> "15 seconds"
    30 -> "30 seconds"
    60 -> "1 minute"
    120 -> "2 minutes"
    300 -> "5 minutes"
    else -> "Never"
}
