package com.devsocio.devsocio.core

import org.json.JSONObject
import java.security.MessageDigest
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.UUID
import kotlin.random.Random

/** Thrown for validation failures with a user-facing message. */
class AuthValidationException(override val message: String) : Exception(message)

/** Error thrown for failed API responses, carrying the server's envelope safely. */
class ApiException(
    val statusCode: Int,
    val code: String,
    override val message: String,
) : Exception(message)

/** Safely extracts a human-readable message from a response body (mirrors api_error.dart). */
fun apiExceptionFrom(
    statusCode: Int,
    body: String,
    fallback: String = "Request failed. Please try again.",
): ApiException {
    var message: String? = null
    var code: String? = null
    try {
        val map = JSONObject(body)
        val err = map.opt("error")
        if (err is JSONObject) {
            val m = err.optString("message", "").trim()
            if (m.isNotEmpty() && m != "null") message = m
            val c = err.optString("code", "").trim()
            if (c.isNotEmpty() && c != "null") code = c
        } else if (err is String && err.trim().isNotEmpty()) {
            message = err.trim()
        }
        if (message == null) {
            val m = map.optString("message", "").trim()
            if (m.isNotEmpty() && m != "null") message = m
        }
    } catch (_: Exception) {
        // Non-JSON body - ignore.
    }
    if (message == null) {
        message = when {
            statusCode == 401 -> "Your session expired. Please sign in again."
            statusCode == 403 -> "You do not have permission to do that."
            statusCode == 404 -> "Not found."
            statusCode == 429 -> "Too many requests. Please slow down and try again."
            statusCode >= 500 -> "Server error. Please try again shortly."
            else -> fallback
        }
    }
    return ApiException(statusCode, code ?: "request_failed", message ?: fallback)
}

/** Normalizes any thrown error into a user-safe string. */
fun friendlyError(error: Throwable, fallback: String = "Something went wrong."): String {
    if (error is ApiException) return error.message
    val s = (error.message ?: error.toString()).trim()
    if (s.isEmpty() || s == "null") return fallback
    if (s.startsWith("{") || s.startsWith("[")) return fallback
    if (s.startsWith("java.") || s.startsWith("kotlin.") || s.contains("Instance of")) return fallback
    return s
}

/** Friendly messages for FirebaseAuth error codes (Flutter + Android code names). */
fun authErrorMessage(code: String?, fallbackMessage: String? = null): String {
    val raw = (code ?: "").removePrefix("auth/")
    val key = raw.uppercase(Locale.US)
    val msg: String? = when (key) {
        "INVALID-EMAIL", "ERROR_INVALID_EMAIL" -> "That email looks invalid."
        "EMAIL-ALREADY-IN-USE", "ERROR_EMAIL_ALREADY_IN_USE" -> "An account already exists with that email."
        "WEAK-PASSWORD", "ERROR_WEAK_PASSWORD" -> "Password must be at least 8 characters."
        "INVALID-CREDENTIAL", "ERROR_INVALID_CREDENTIAL", "INVALID-LOGIN-CREDENTIALS", "ERROR_INVALID_LOGIN_CREDENTIALS" -> "Incorrect email or password."
        "USER-NOT-FOUND", "ERROR_USER_NOT_FOUND" -> "No account found with that email."
        "WRONG-PASSWORD", "ERROR_WRONG_PASSWORD" -> "Incorrect password."
        "MISSING-PASSWORD", "ERROR_MISSING_PASSWORD" -> "Please enter your password."
        "MISSING-EMAIL", "ERROR_MISSING_EMAIL" -> "Please enter your email."
        "POPUP-CLOSED-BY-USER", "ERROR_POPUP_CLOSED_BY_USER", "CANCELLED-POPUP-REQUEST", "ERROR_CANCELLED_POPUP_REQUEST" -> "Sign-in was cancelled."
        "CREDENTIAL-ALREADY-IN-USE", "ERROR_CREDENTIAL_ALREADY_IN_USE" -> "This account is already linked."
        "ACCOUNT-EXISTS-WITH-DIFFERENT-CREDENTIAL", "ERROR_ACCOUNT_EXISTS_WITH_DIFFERENT_CREDENTIAL" -> "An account already exists with this email using another sign-in method."
        "OPERATION-NOT-ALLOWED", "ERROR_OPERATION_NOT_ALLOWED" -> "This sign-in method isn't enabled yet."
        "UNAUTHORIZED-DOMAIN", "ERROR_UNAUTHORIZED_DOMAIN" -> "This domain isn't authorized for sign-in."
        "USER-DISABLED", "ERROR_USER_DISABLED" -> "This account has been disabled."
        "TOO-MANY-REQUESTS", "ERROR_TOO_MANY_REQUESTS" -> "Too many attempts - try again later."
        "NETWORK-REQUEST-FAILED", "ERROR_NETWORK_REQUEST_FAILED" -> "Network error - check your connection."
        "REQUIRES-RECENT-LOGIN", "ERROR_REQUIRES_RECENT_LOGIN" -> "Please sign in again to continue."
        else -> null
    }
    return msg ?: fallbackMessage?.takeIf { it.isNotBlank() } ?: "Something went wrong. Please try again."
}

// ---------------- Text parsing (mirrors post_repository.dart) ----------------

private val HASHTAG_REGEX = Regex("#[\\p{L}\\p{N}_]+")
private val MENTION_REGEX = Regex("@([a-zA-Z0-9_]+)")
private val TOKEN_REGEX = Regex("[a-z0-9_]{2,}")

/** Extract #hashtags -> unique, lower-cased, with leading '#'. */
fun parseHashtags(text: String): List<String> =
    HASHTAG_REGEX.findAll(text).map { it.value.lowercase(Locale.US) }.toSet().toList()

/** Extract @mentions -> unique lowercase handles (no @). */
fun parseMentions(text: String): List<String> =
    MENTION_REGEX.findAll(text).map { it.groupValues[1].lowercase(Locale.US) }.toSet().toList()

/** Same tokenizer as web + /api/search: lowercased alpha tokens (2+ chars), deduped, capped at 20. */
fun buildSearchTokens(text: String): List<String> {
    if (text.trim().isEmpty()) return emptyList()
    val seen = LinkedHashSet<String>()
    for (m in TOKEN_REGEX.findAll(text.lowercase(Locale.US))) {
        seen.add(m.value)
        if (seen.size >= 20) break
    }
    return seen.toList()
}

// ---------------- Validation ----------------

/** Returns an error message or null when valid (mirrors Flutter validateUsername). */
fun validateUsername(username: String): String? {
    val u = username.trim()
    if (u.isEmpty()) return "Username is required"
    if (u.length < 3) return "Username must be at least 3 characters"
    if (u.length > 24) return "Username must be at most 24 characters"
    if (!Regex("^[a-zA-Z0-9][a-zA-Z0-9_]*[a-zA-Z0-9]$").matches(u)) {
        return "Username: letters, numbers, underscores only. Must start/end with letter or number."
    }
    if (u.all { it.isDigit() }) return "Username cannot be only numbers"
    return null
}

fun validateDisplayName(displayName: String): String? {
    val d = displayName.trim()
    if (d.isEmpty()) return "Display name is required"
    if (d.length > 50) return "Display name must be at most 50 characters"
    return null
}

/** Normalizes a referral code/username: strips leading '@' and lowercases. */
fun normalizeReferredBy(raw: String?): String? {
    if (raw == null) return null
    var v = raw.trim()
    while (v.startsWith("@")) v = v.substring(1)
    v = v.lowercase(Locale.US)
    return v.ifEmpty { null }
}

/** Fallback username (3-24 chars, letters/digits/underscores), mirrors defaultUsername. */
fun defaultUsernameFor(email: String?, uid: String): String {
    val raw = (if (!email.isNullOrEmpty()) email else uid).substringBefore("@")
    var cleaned = raw.replace(Regex("[^a-zA-Z0-9_]"), "_")
    cleaned = cleaned.replace(Regex("^_+|_+$"), "")
    var base = if (cleaned.length > 20) cleaned.substring(0, 20) else cleaned
    if (base.isEmpty()) base = "dev"
    if (base.length < 3) base = base + "dev"
    return if (base.length > 24) base.substring(0, 24) else base
}

fun dicebearAvatar(seed: String): String =
    "https://api.dicebear.com/7.x/pixel-art/svg?seed=${java.net.URLEncoder.encode(seed, "UTF-8")}&backgroundColor=2743f0"

// ---------------- Images / URLs ----------------

/** Only https image URLs are allowed (rules cap length at 600 chars). */
fun validHttpsImageUrl(raw: String, maxLength: Int = 600): String? {
    val v = raw.trim()
    if (v.isEmpty()) return null
    if (v.length > maxLength) return ""
    return try {
        val uri = java.net.URI(v)
        if (!uri.scheme.equals("https", true) || uri.host.isNullOrEmpty()) "" else v
    } catch (_: Exception) {
        ""
    }
}

/** Sniff the real image type from magic bytes - never trust the extension. */
fun sniffImageMime(bytes: ByteArray): String? {
    fun at(i: Int): Int = bytes[i].toInt() and 0xFF
    if (bytes.size >= 3 && at(0) == 0xFF && at(1) == 0xD8 && at(2) == 0xFF) return "image/jpeg"
    if (bytes.size >= 8 && at(0) == 0x89 && at(1) == 0x50 && at(2) == 0x4E && at(3) == 0x47 &&
        at(4) == 0x0D && at(5) == 0x0A && at(6) == 0x1A && at(7) == 0x0A
    ) return "image/png"
    if (bytes.size >= 6) {
        val head = String(bytes, 0, 6, Charsets.US_ASCII)
        if (head == "GIF87a" || head == "GIF89a") return "image/gif"
    }
    if (bytes.size >= 12) {
        val riff = String(bytes, 0, 4, Charsets.US_ASCII)
        val webp = String(bytes, 8, 4, Charsets.US_ASCII)
        if (riff == "RIFF" && webp == "WEBP") return "image/webp"
    }
    return null
}

fun extensionForMime(mime: String): String = when (mime) {
    "image/jpeg" -> "jpg"
    "image/png" -> "png"
    "image/gif" -> "gif"
    "image/webp" -> "webp"
    else -> "jpg"
}

/** Tapping profile links: prepend https:// when needed; only http/https allowed. */
fun safeExternalUrl(raw: String): String? {
    val v = raw.trim()
    if (v.isEmpty()) return null
    // Reject non-web schemes outright (javascript:, data:, mailto:, ftp://, ...).
    val hasWebScheme = v.startsWith("http://", ignoreCase = true) || v.startsWith("https://", ignoreCase = true)
    val hasOtherScheme =
        Regex("^[a-z][a-z0-9+.\\-]*://", RegexOption.IGNORE_CASE).containsMatchIn(v) ||
            Regex("^(javascript|data|file|mailto|vbscript|blob|about):", RegexOption.IGNORE_CASE).containsMatchIn(v)
    if (!hasWebScheme && hasOtherScheme) return null
    val withScheme = if (v.startsWith("http://", ignoreCase = true) || v.startsWith("https://", ignoreCase = true)) v else "https://$v"
    return try {
        val uri = java.net.URI(withScheme)
        if ((uri.scheme == "https" || uri.scheme == "http") && !uri.host.isNullOrEmpty()) withScheme else null
    } catch (_: Exception) {
        null
    }
}

// ---------------- Time formatting ----------------

/** Compact relative time used across the app (e.g. "just now", "5m", "3h", "2d", "Mar 4"). */
fun timeAgo(millis: Long, now: Long = System.currentTimeMillis()): String {
    if (millis <= 0L) return ""
    val diff = now - millis
    if (diff < 0) return "now"
    val sec = diff / 1000
    val min = sec / 60
    val hr = min / 60
    val day = hr / 24
    return when {
        sec < 45 -> "just now"
        min < 60 -> "${min.coerceAtLeast(1)}m"
        hr < 24 -> "${hr}h"
        day < 7 -> "${day}d"
        day < 30 -> "${day / 7}w"
        else -> SimpleDateFormat("MMM d", Locale.US).format(Date(millis))
    }
}

fun timeAgoShort(millis: Long, now: Long = System.currentTimeMillis()): String {
    if (millis <= 0L) return ""
    val diff = (now - millis).coerceAtLeast(0)
    val min = diff / 60000
    val hr = min / 60
    val day = hr / 24
    return when {
        min < 1 -> "now"
        min < 60 -> "${min}m"
        hr < 24 -> "${hr}h"
        day < 7 -> "${day}d"
        else -> "${day / 7}w"
    }
}

/** Online when active within the last 2 minutes (mirrors web isOnline). */
fun isOnline(lastActiveAtMillis: Long?, now: Long = System.currentTimeMillis()): Boolean {
    if (lastActiveAtMillis == null || lastActiveAtMillis <= 0L) return false
    return now - lastActiveAtMillis < 2 * 60 * 1000
}

fun formatDate(millis: Long): String = SimpleDateFormat("MMM d, yyyy", Locale.US).format(Date(millis))

// ---------------- Misc pure helpers ----------------

fun convoId(a: String, b: String): String = listOf(a, b).sorted().joinToString("__")

fun otherUidOf(members: List<String>, me: String): String = members.firstOrNull { it != me } ?: me

/** True when typing (epoch ms) was written within the last 4 seconds. */
fun isTypingValue(value: Any?, now: Long = System.currentTimeMillis()): Boolean {
    val at = when (value) {
        is Number -> value.toLong()
        is Map<*, *> -> (value["at"] as? Number)?.toLong()
        else -> null
    } ?: return false
    return at > 0 && now - at < 4000
}

/** Collab banner logic: returns "initiator", "recipient" or null (no pending request). */
fun collabBannerRole(isCollab: Boolean, collabFrom: String?, collabAccepted: Boolean, lastFrom: String, myUid: String): String? {
    if (!isCollab || collabAccepted) return null
    val initiator = collabFrom ?: lastFrom
    return if (initiator == myUid) "initiator" else "recipient"
}

fun clip(s: String, max: Int): String = if (s.length > max) s.substring(0, max) else s

fun isStrongPassword(pw: String): Boolean = pw.length >= 8

fun newIdempotencyKey(prefix: String): String =
    "${prefix}_${System.currentTimeMillis()}_${Random.nextInt(1, Int.MAX_VALUE).toString(36)}_${UUID.randomUUID().toString().take(8)}"

/** SHA-256 hex digest used to store the app-lock PIN without keeping it in plain text. */
fun sha256Hex(input: String): String {
    val digest = MessageDigest.getInstance("SHA-256").digest(input.toByteArray(Charsets.UTF_8))
    return digest.joinToString("") { "%02x".format(it) }
}

/** Extracts the JSON object from an AI reply (handles ```json fences and surrounding prose). */
fun extractJsonObject(raw: String): JSONObject? {
    val fenced = Regex("```(?:json)?\\s*([\\s\\S]*?)```", RegexOption.IGNORE_CASE).find(raw)
    val candidate = (fenced?.groupValues?.get(1) ?: raw).trim()
    val start = candidate.indexOfFirst { it == '{' || it == '[' }
    if (start == -1) return null
    return try {
        JSONObject(candidate.substring(start))
    } catch (_: Exception) {
        null
    }
}

/** Mirrors AgentClient.describe - human description of a proposed admin action. */
fun describeAgentAction(name: String, args: JSONObject): String {
    return when (name) {
        "delete_post" -> "Delete post ${args.optString("postId")}"
        "resolve_report" -> "Mark report ${args.optString("reportId")} as \"${args.optString("status", "reviewed")}\""
        "set_user_flag" -> "${if (args.optBoolean("value", false)) "Grant" else "Remove"} \"${args.optString("field")}\" for user ${args.optString("uid")}"
        "change_credits" -> {
            val d = args.optInt("delta", 0)
            "${if (d >= 0) "Add" else "Remove"} ${kotlin.math.abs(d)} credits ${if (d >= 0) "to" else "from"} ${args.optString("uid")}"
        }
        "set_credits" -> "Set ${args.optString("uid")} credits to ${args.optInt("value", 0)}"
        "resolve_error" -> "Mark error ${args.optString("errorId")} resolved"
        else -> "$name $args"
    }
}

/** Extracts the first http(s) URL from text, trimming trailing punctuation. */
fun extractFirstUrl(text: String): String? {
    val m = Regex("https?://[^\\s<>\"'(){}|\\\\^`\\[\\]]+", RegexOption.IGNORE_CASE).find(text) ?: return null
    return m.value.replace(Regex("[.,;:!?)\\]$]+$"), "").takeIf { it.isNotBlank() }
}

/** Normalizes a hashtag into an Explore search query ("#tag"), or null when empty. */
fun explodeTagToExplore(tag: String): String? {
    val cleaned = tag.trim().removePrefix("#").trim()
    if (cleaned.isEmpty()) return null
    return "#" + cleaned.take(40)
}

/** True when a post matches an Explore query (exact hashtag, or text/type/author/token contains). */
fun postMatchesQuery(post: Post, query: String): Boolean {
    val q = query.trim().lowercase(Locale.US)
    if (q.isEmpty()) return true
    if (q.startsWith("#")) {
        val tag = q.removePrefix("#").trim()
        if (tag.isEmpty()) return true
        return post.hashtags.any { it.removePrefix("#").lowercase(Locale.US) == tag }
    }
    return post.content.lowercase(Locale.US).contains(q) ||
        post.type.lowercase(Locale.US).contains(q) ||
        post.author.displayName.lowercase(Locale.US).contains(q) ||
        post.author.username.lowercase(Locale.US).contains(q) ||
        post.hashtags.any { it.lowercase(Locale.US).contains(q) } ||
        post.searchTokens.any { it.lowercase(Locale.US).contains(q) }
}

/** Text shared from a post. */
fun buildPostShareText(type: String, content: String, postId: String): String {
    val clipped = if (content.length > 200) content.substring(0, 200) + "." else content
    return "$type: $clipped\n\nShared from DevSocio\n${Env.postUrl(postId)}"
}

/** Web hosts whose /post/{id} and /u/{username} links open inside the Android app. */
val DEEP_LINK_WEB_HOSTS: Set<String> = setOf("devsocio.app", "devsocio-black.vercel.app", "devsocio-8f0c0.web.app")

/**
 * Pure resolver for incoming links: devsocio://{post,profile,u,chat}/{id} and
 * https://{host}/post/{id} or /u/{username} (also /profile/{username}).
 * Returns an in-app route (post/{id}, profile/{username}, chat/{uid}) or null.
 */
fun resolveDeepLink(
    scheme: String?,
    host: String?,
    segments: List<String>,
    webHosts: Set<String> = DEEP_LINK_WEB_HOSTS,
): String? {
    val s = scheme?.lowercase() ?: return null
    val h = host?.lowercase() ?: return null
    val parts = segments.filter { it.isNotBlank() }
    if (s == "devsocio") {
        val id = parts.firstOrNull() ?: return null
        return when (h) {
            "post" -> "post/$id"
            "profile", "u" -> "profile/$id"
            "chat" -> "chat/$id"
            else -> null
        }
    }
    if (s == "https" || s == "http") {
        if (h !in webHosts) return null
        if (parts.size < 2) return null
        val second = parts[1]
        return when (parts[0].lowercase()) {
            "post" -> "post/$second"
            "u", "profile" -> "profile/$second"
            else -> null
        }
    }
    return null
}
