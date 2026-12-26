package com.devsocio.devsocio.core

import com.google.firebase.Timestamp
import com.google.firebase.firestore.DocumentSnapshot

// ---------------- Map / snapshot readers ----------------

fun Any?.asMap(): Map<String, Any?>? = when (this) {
    is Map<*, *> -> {
        @Suppress("UNCHECKED_CAST")
        this as Map<String, Any?>
    }
    else -> null
}

fun Map<String, Any?>.str(key: String, default: String = ""): String = (this[key] as? String) ?: default

fun Map<String, Any?>.num(key: String, default: Long = 0L): Long = (this[key] as? Number)?.toLong() ?: default

fun Map<String, Any?>.dbl(key: String): Double? = (this[key] as? Number)?.toDouble()

fun Map<String, Any?>.flag(key: String, default: Boolean = false): Boolean = (this[key] as? Boolean) ?: default

fun Map<String, Any?>.strList(key: String): List<String> = (this[key] as? List<*>)?.mapNotNull { it as? String } ?: emptyList()

fun Map<String, Any?>.obj(key: String): Map<String, Any?>? = this[key].asMap()

fun tsToMillis(v: Any?): Long? = when (v) {
    is Timestamp -> v.toDate().time
    is java.util.Date -> v.time
    is Number -> v.toLong()
    is String -> v.toLongOrNull()
    else -> null
}

fun DocumentSnapshot.toMapWithId(): Map<String, Any?> {
    val base = LinkedHashMap<String, Any?>()
    data?.let { base.putAll(it) }
    base["uid"] = id
    return base
}

// ---------------- Models ----------------

data class AuthorRef(
    val uid: String = "",
    val username: String = "",
    val displayName: String = "",
    val avatar: String = "",
) {
    fun toMap(): Map<String, Any> = mapOf(
        "uid" to uid, "username" to username, "displayName" to displayName, "avatar" to avatar,
    )

    companion object {
        fun fromMap(m: Any?): AuthorRef {
            val map = m.asMap() ?: return AuthorRef()
            return AuthorRef(
                uid = map.str("uid"),
                username = map.str("username"),
                displayName = map.str("displayName"),
                avatar = map.str("avatar"),
            )
        }
    }
}

/** users/{uid} - full profile doc. */
data class AppUser(
    val uid: String = "",
    val username: String = "",
    val displayName: String = "",
    val email: String = "",
    val bio: String = "",
    val avatar: String = "",
    val devLevel: String = "Builder",
    val techStack: List<String> = emptyList(),
    val openToCollab: Boolean = false,
    val lookingForCofounder: Boolean = false,
    val links: Map<String, Any?> = emptyMap(),
    val credits: Int = 0,
    val followersCount: Int = 0,
    val followingCount: Int = 0,
    val postsCount: Int = 0,
    val verified: Boolean = false,
    val moderator: Boolean = false,
    val banned: Boolean = false,
    val founder: Boolean = false,
    val topDev: Boolean = false,
    val provider: String = "email",
    val referredBy: String? = null,
    val loginStreak: Int = 0,
    val longestStreak: Int = 0,
    val onboardingDone: Boolean = false,
    val preferences: Map<String, Any?> = emptyMap(),
    val lastActiveAt: Any? = null,
    val premiumTheme: String? = null,
    val raw: Map<String, Any?> = emptyMap(),
) {
    val lastActiveAtMillis: Long? get() = tsToMillis(lastActiveAt)
    fun isOnline(now: Long = System.currentTimeMillis()): Boolean =
        com.devsocio.devsocio.core.isOnline(lastActiveAtMillis, now)

    /** Founder badge is DISPLAY ONLY - admin gating uses the ID token claim only. */
    val hasFounderBadge: Boolean get() = founder

    fun prefBool(key: String, fallback: Boolean): Boolean = (preferences[key] as? Boolean) ?: fallback

    val asAuthor: AuthorRef get() = AuthorRef(uid, username, displayName, avatar)

    companion object {
        fun fromMap(m: Map<String, Any?>): AppUser = AppUser(
            uid = m.str("uid"),
            username = m.str("username"),
            displayName = m.str("displayName"),
            email = m.str("email"),
            bio = m.str("bio"),
            avatar = m.str("avatar"),
            devLevel = m.str("devLevel", "Builder"),
            techStack = m.strList("techStack"),
            openToCollab = m.flag("openToCollab"),
            lookingForCofounder = m.flag("lookingForCofounder"),
            links = m.obj("links") ?: emptyMap(),
            credits = m.num("credits").toInt(),
            followersCount = m.num("followersCount").toInt(),
            followingCount = m.num("followingCount").toInt(),
            postsCount = m.num("postsCount").toInt(),
            verified = m.flag("verified"),
            moderator = m.flag("moderator"),
            banned = m.flag("banned"),
            founder = m.flag("founder"),
            topDev = m.flag("topDev"),
            provider = m.str("provider", "email"),
            referredBy = m["referredBy"] as? String,
            loginStreak = m.num("loginStreak").toInt(),
            longestStreak = m.num("longestStreak").toInt(),
            onboardingDone = m.flag("onboardingDone"),
            preferences = m.obj("preferences") ?: emptyMap(),
            lastActiveAt = m["lastActiveAt"],
            premiumTheme = m["premiumTheme"] as? String,
            raw = m,
        )
    }
}

data class RepostSnapshot(
    val postId: String = "",
    val type: String = "",
    val content: String = "",
    val author: AuthorRef? = null,
    val imageUrl: String? = null,
) {
    companion object {
        fun fromMap(m: Map<String, Any?>): RepostSnapshot = RepostSnapshot(
            postId = m.str("postId"),
            type = m.str("type"),
            content = m.str("content"),
            author = m["author"]?.let { AuthorRef.fromMap(it) },
            imageUrl = m["imageUrl"] as? String,
        )
    }
}

/** posts/{postId} */
data class Post(
    val postId: String = "",
    val type: String = "Opinion / Take",
    val content: String = "",
    val authorUid: String = "",
    val author: AuthorRef = AuthorRef(),
    val imageUrl: String? = null,
    val tags: List<String> = emptyList(),
    val hashtags: List<String> = emptyList(),
    val searchTokens: List<String> = emptyList(),
    val likes: Int = 0,
    val commentsCount: Int = 0,
    val repostOf: RepostSnapshot? = null,
    val createdAt: Any? = null,
    val code: String? = null,
    val language: String? = null,
) {
    val createdAtMillis: Long? get() = tsToMillis(createdAt)

    companion object {
        fun fromMap(id: String, m: Map<String, Any?>): Post = Post(
            postId = id,
            type = m.str("type", "Opinion / Take"),
            content = m.str("content"),
            authorUid = m.str("authorUid"),
            author = AuthorRef.fromMap(m["author"]),
            imageUrl = m["imageUrl"] as? String,
            tags = m.strList("tags"),
            hashtags = m.strList("hashtags"),
            searchTokens = m.strList("searchTokens"),
            likes = m.num("likes").toInt(),
            commentsCount = m.num("commentsCount").toInt(),
            repostOf = m.obj("repostOf")?.let { RepostSnapshot.fromMap(it) },
            createdAt = m["createdAt"],
            code = m["code"] as? String,
            language = m["language"] as? String,
        )
    }
}

/** posts/{postId}/comments/{commentId} */
data class Comment(
    val id: String = "",
    val authorUid: String = "",
    val author: AuthorRef = AuthorRef(),
    val text: String = "",
    val likesCount: Int = 0,
    val parentId: String? = null,
    val createdAt: Any? = null,
) {
    val createdAtMillis: Long? get() = tsToMillis(createdAt)

    companion object {
        fun fromMap(id: String, m: Map<String, Any?>): Comment {
            // Prefer canonical `text`; fall back to legacy `content` docs.
            val text = (m["text"] as? String) ?: (m["content"] as? String) ?: ""
            return Comment(
                id = id,
                authorUid = m.str("authorUid"),
                author = AuthorRef.fromMap(m["author"]),
                text = text,
                likesCount = m.num("likesCount").toInt(),
                parentId = m["parentId"] as? String,
                createdAt = m["createdAt"],
            )
        }
    }
}

/** ideas/{ideaId} */
data class Idea(
    val ideaId: String = "",
    val title: String = "",
    val body: String = "",
    val tags: List<String> = emptyList(),
    val authorUid: String = "",
    val author: AuthorRef = AuthorRef(),
    val invested: Int = 0,
    val comments: Int = 0,
    val aiScore: Double? = null,
    val strengths: List<String> = emptyList(),
    val weaknesses: List<String> = emptyList(),
    val competitors: List<String> = emptyList(),
    val createdAt: Any? = null,
) {
    /** Legacy alias for older docs that stored a single `description`. */
    val description: String get() = if (body.isNotEmpty()) body else title
    val createdAtMillis: Long? get() = tsToMillis(createdAt)

    companion object {
        fun fromMap(id: String, m: Map<String, Any?>): Idea = Idea(
            ideaId = id,
            title = m.str("title"),
            body = (m["body"] as? String) ?: (m["description"] as? String) ?: "",
            tags = m.strList("tags"),
            authorUid = m.str("authorUid"),
            author = AuthorRef.fromMap(m["author"]),
            invested = m.num("invested").toInt(),
            comments = m.num("comments").toInt(),
            aiScore = m.dbl("aiScore"),
            strengths = m.strList("strengths"),
            weaknesses = m.strList("weaknesses"),
            competitors = m.strList("competitors"),
            createdAt = m["createdAt"],
        )
    }
}

/** conversations/{cid} where cid = sorted member pair joined by '__'. */
data class Conversation(
    val id: String = "",
    val members: List<String> = emptyList(),
    val last: String = "",
    val lastFrom: String = "",
    val isCollab: Boolean = false,
    val collabFrom: String? = null,
    val collabAccepted: Boolean = false,
    val typing: Map<String, Any?> = emptyMap(),
    val reads: Map<String, Any?> = emptyMap(),
    val updatedAt: Any? = null,
) {
    val updatedAtMillis: Long? get() = tsToMillis(updatedAt)
    fun otherUid(me: String): String = otherUidOf(members, me)
    fun canAcceptCollab(me: String): Boolean = isCollab && collabFrom != null && collabFrom != me && !collabAccepted
    fun isTyping(uid: String, now: Long = System.currentTimeMillis()): Boolean = isTypingValue(typing[uid], now)
    fun readAtMillis(uid: String): Long? = tsToMillis(reads[uid])

    companion object {
        fun fromMap(id: String, m: Map<String, Any?>): Conversation = Conversation(
            id = id,
            members = m.strList("members"),
            last = m.str("last"),
            lastFrom = m.str("lastFrom"),
            isCollab = m.flag("isCollab"),
            collabFrom = m["collabFrom"] as? String,
            collabAccepted = m.flag("collabAccepted"),
            typing = m.obj("typing") ?: emptyMap(),
            reads = m.obj("reads") ?: m.obj("read") ?: emptyMap(),
            updatedAt = m["updatedAt"],
        )
    }
}

data class ReplyRef(val from: String = "", val text: String = "", val fromName: String = "") {
    fun toMap(): Map<String, String> = mapOf("from" to from, "text" to text, "fromName" to fromName)

    companion object {
        fun fromMap(m: Map<String, Any?>): ReplyRef =
            ReplyRef(m.str("from"), m.str("text"), m.str("fromName"))
    }
}

/** conversations/{cid}/messages/{messageId} */
data class Message(
    val id: String = "",
    val from: String = "",
    val text: String = "",
    val deleted: Boolean = false,
    val reactions: Map<String, String> = emptyMap(),
    val replyTo: ReplyRef? = null,
    val createdAt: Any? = null,
) {
    val createdAtMillis: Long? get() = tsToMillis(createdAt)

    companion object {
        fun fromMap(id: String, m: Map<String, Any?>): Message {
            val reactions = (m["reactions"].asMap() ?: emptyMap()).mapValues { it.value?.toString() ?: "" }
            return Message(
                id = id,
                from = m.str("from"),
                text = m.str("text"),
                deleted = m.flag("deleted"),
                reactions = reactions,
                replyTo = m.obj("replyTo")?.let { ReplyRef.fromMap(it) },
                createdAt = m["createdAt"],
            )
        }
    }
}

/** stories/{storyId} - 24h ephemeral. */
data class Story(
    val storyId: String = "",
    val authorUid: String = "",
    val author: AuthorRef = AuthorRef(),
    val imageUrl: String? = null,
    val text: String = "",
    val reactions: Map<String, Any?> = emptyMap(),
    val viewers: List<String> = emptyList(),
    val background: String? = null,
    val createdAt: Any? = null,
) {
    val createdAtMillis: Long? get() = tsToMillis(createdAt)

    companion object {
        fun fromMap(id: String, m: Map<String, Any?>): Story = Story(
            storyId = id,
            authorUid = m.str("authorUid"),
            author = AuthorRef.fromMap(m["author"]),
            imageUrl = m["imageUrl"] as? String,
            text = (m["text"] as? String) ?: (m["content"] as? String) ?: "",
            reactions = m.obj("reactions") ?: emptyMap(),
            viewers = m.strList("viewers"),
            background = m["background"] as? String,
            createdAt = m["createdAt"],
        )
    }
}

/** users/{uid}/notifications/{notifId} */
data class AppNotification(
    val id: String = "",
    val type: String = "",
    val read: Boolean = false,
    val actorUid: String = "",
    val actor: AuthorRef = AuthorRef(),
    val text: String = "",
    val postId: String? = null,
    val convoId: String? = null,
    val createdAt: Any? = null,
) {
    val createdAtMillis: Long? get() = tsToMillis(createdAt)

    companion object {
        fun fromMap(id: String, m: Map<String, Any?>): AppNotification = AppNotification(
            id = id,
            type = m.str("type"),
            read = m.flag("read"),
            actorUid = m.str("actorUid"),
            actor = AuthorRef.fromMap(m["actor"]),
            text = m.str("text"),
            postId = m["postId"] as? String,
            convoId = m["convoId"] as? String,
            createdAt = m["createdAt"],
        )
    }
}

/** users/{uid}/credits_log/{logId} */
data class CreditTx(
    val id: String = "",
    val amount: Int = 0,
    val type: String = "earn",
    val description: String = "",
    val createdAt: Any? = null,
) {
    val createdAtMillis: Long? get() = tsToMillis(createdAt)

    companion object {
        fun fromMap(id: String, m: Map<String, Any?>): CreditTx = CreditTx(
            id = id,
            amount = m.num("amount").toInt(),
            type = m.str("type", "earn"),
            description = m.str("description"),
            createdAt = m["createdAt"],
        )
    }
}

/** reports/{reportId} */
data class Report(
    val id: String = "",
    val status: String = "pending",
    val reporterUid: String = "",
    val type: String = "",
    val targetId: String = "",
    val reason: String = "",
    val description: String = "",
    val createdAt: Any? = null,
) {
    val createdAtMillis: Long? get() = tsToMillis(createdAt)

    companion object {
        fun fromMap(id: String, m: Map<String, Any?>): Report = Report(
            id = id,
            status = m.str("status", "pending"),
            reporterUid = m.str("reporterUid"),
            type = (m["targetType"] as? String) ?: (m["type"] as? String) ?: "",
            targetId = m.str("targetId"),
            reason = m.str("reason"),
            description = (m["details"] as? String) ?: (m["description"] as? String) ?: "",
            createdAt = m["createdAt"],
        )
    }
}

/** errors/{errorId} */
data class AppError(
    val id: String = "",
    val status: String = "open",
    val message: String = "",
    val stack: String = "",
    val url: String = "",
    val createdAt: Any? = null,
) {
    val createdAtMillis: Long? get() = tsToMillis(createdAt)

    companion object {
        fun fromMap(id: String, m: Map<String, Any?>): AppError = AppError(
            id = id,
            status = m.str("status", "open"),
            message = m.str("message"),
            stack = m.str("stack"),
            url = m.str("url"),
            createdAt = m["createdAt"],
        )
    }
}

data class IdeaScore(
    val score: Double = 0.0,
    val strengths: List<String> = emptyList(),
    val weaknesses: List<String> = emptyList(),
    val competitors: List<String> = emptyList(),
)

data class GithubRepo(
    val name: String = "",
    val description: String = "",
    val stars: Int = 0,
    val language: String = "",
    val htmlUrl: String = "",
)

data class SocialFollowResult(
    val following: Boolean,
    val followingCount: Int,
    val followersCount: Int,
)

data class AgentAction(val name: String, val args: org.json.JSONObject)

data class AgentReply(
    val reply: String,
    val proposedActions: List<AgentAction>,
    val suggestions: List<String>,
)

data class LinkPreviewData(
    val url: String,
    val title: String? = null,
    val description: String? = null,
    val imageUrl: String? = null,
    val siteName: String? = null,
) {
    val hasData: Boolean get() = title != null || description != null || imageUrl != null
}
