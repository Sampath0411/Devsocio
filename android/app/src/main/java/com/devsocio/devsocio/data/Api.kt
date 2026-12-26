package com.devsocio.devsocio.data

import com.devsocio.devsocio.core.AgentAction
import com.devsocio.devsocio.core.AgentReply
import com.devsocio.devsocio.core.ApiException
import com.devsocio.devsocio.core.Env
import com.devsocio.devsocio.core.GithubRepo
import com.devsocio.devsocio.core.IdeaScore
import com.devsocio.devsocio.core.LinkPreviewData
import com.devsocio.devsocio.core.SocialFollowResult
import com.devsocio.devsocio.core.apiExceptionFrom
import com.devsocio.devsocio.core.asMap
import com.devsocio.devsocio.core.clip
import com.devsocio.devsocio.core.describeAgentAction
import com.devsocio.devsocio.core.extensionForMime
import com.devsocio.devsocio.core.extractJsonObject
import com.devsocio.devsocio.core.sniffImageMime
import com.google.firebase.auth.FirebaseAuth
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.MultipartBody
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import org.json.JSONArray
import org.json.JSONObject
import java.io.IOException
import java.net.URI
import java.util.concurrent.TimeUnit

// ---------------- Credits / Social / Admin ----------------

class CreditsApi(private val http: HttpApi) {
    private suspend fun post(body: JSONObject): JSONObject =
        http.postJson(Env.creditsUrl, body, timeoutSeconds = 25, fallback = "Credit request failed. Please try again.")

    suspend fun dailyLogin(): JSONObject = post(JSONObject().put("action", "daily_login"))
    suspend fun profileComplete(): JSONObject = post(JSONObject().put("action", "profile_complete"))
    suspend fun referralSignup(): JSONObject = post(JSONObject().put("action", "referral_signup"))
    suspend fun postReward(): JSONObject = post(JSONObject().put("action", "post_reward"))
    suspend fun post10Likes(postId: String): JSONObject =
        post(JSONObject().put("action", "post_10_likes").put("postId", postId))
    suspend fun post50Likes(postId: String): JSONObject =
        post(JSONObject().put("action", "post_50_likes").put("postId", postId))

    suspend fun investIdea(ideaId: String, idempotencyKey: String? = null): JSONObject {
        val body = JSONObject().put("action", "invest_idea").put("ideaId", ideaId)
        if (!idempotencyKey.isNullOrEmpty()) body.put("idempotencyKey", idempotencyKey)
        return post(body)
    }

    suspend fun acceptCollab(cid: String): JSONObject =
        post(JSONObject().put("action", "accept_collab").put("cid", cid))

    suspend fun spend(spendKey: String, targetId: String? = null, idempotencyKey: String? = null): JSONObject {
        val body = JSONObject().put("action", "spend").put("spendKey", spendKey)
        if (!targetId.isNullOrEmpty()) body.put("targetId", targetId)
        if (!idempotencyKey.isNullOrEmpty()) body.put("idempotencyKey", idempotencyKey)
        return post(body)
    }

    /** Best-effort wrapper - non-critical reward calls never block UX. */
    suspend fun tryCall(block: suspend () -> JSONObject): JSONObject? = try {
        block()
    } catch (_: Exception) {
        null
    }
}

class SocialApi(private val http: HttpApi) {
    private suspend fun post(body: JSONObject): JSONObject =
        http.postJson(Env.socialUrl, body, timeoutSeconds = 20)

    suspend fun follow(targetUid: String, following: Boolean): SocialFollowResult {
        val json = post(JSONObject().put("action", "follow").put("targetUid", targetUid).put("following", following))
        return SocialFollowResult(
            following = json.optBoolean("following", false),
            followingCount = json.optInt("followingCount", 0),
            followersCount = json.optInt("followersCount", 0),
        )
    }

    suspend fun syncPostsCount(targetUid: String? = null): Int {
        val body = JSONObject().put("action", "sync_posts_count")
        if (!targetUid.isNullOrEmpty()) body.put("targetUid", targetUid)
        return post(body).optInt("postsCount", 0)
    }

    suspend fun trySyncPostsCount(targetUid: String? = null) {
        try {
            syncPostsCount(targetUid)
        } catch (_: Exception) {
            // Non-critical: counter catches up on the next sync.
        }
    }
}

class AdminApi(private val http: HttpApi) {
    private suspend fun post(body: JSONObject): JSONObject =
        http.postJson(Env.adminCreditsUrl, body, timeoutSeconds = 25, fallback = "Admin request failed. Please try again.")

    suspend fun setUserFlag(uid: String, field: String, value: Boolean, reason: String? = null) {
        val body = JSONObject().put("action", "setUserFlag").put("uid", uid).put("field", field).put("value", value)
        if (!reason.isNullOrEmpty()) body.put("reason", reason)
        post(body)
    }

    suspend fun changeCredits(uid: String, delta: Int, reason: String? = null) {
        val body = JSONObject().put("action", "changeCredits").put("uid", uid).put("delta", delta)
        if (!reason.isNullOrEmpty()) body.put("reason", reason)
        post(body)
    }

    suspend fun setCredits(uid: String, value: Int, reason: String? = null) {
        val body = JSONObject().put("action", "setCredits").put("uid", uid).put("value", value.coerceAtLeast(0))
        if (!reason.isNullOrEmpty()) body.put("reason", reason)
        post(body)
    }
}

// ---------------- AI ----------------

class AiClient(private val http: HttpApi) {
    private suspend fun chat(messages: List<Pair<String, String>>, temperature: Double, maxTokens: Int): String {
        val arr = JSONArray()
        for ((role, content) in messages) arr.put(JSONObject().put("role", role).put("content", content))
        val body = JSONObject().put("messages", arr).put("temperature", temperature).put("maxTokens", maxTokens)
        val data = http.postJson(Env.aiUrl, body, timeoutSeconds = 30, fallback = "AI is unavailable right now. Please try again.")
        val text = data.optString("text", "")
        if (text.isEmpty()) {
            throw ApiException(500, "empty_ai_response", "AI returned an empty response. Please try again.")
        }
        return text
    }

    suspend fun analyzePost(type: String, content: String): String {
        val directive = when (type) {
            "Code Snippet" -> "Explain in ONE sentence what this code does and why it is useful."
            "Project Showcase" -> "Rate the project concept out of 10 and give ONE concrete next step."
            "Idea Post" -> "Give a market score out of 10, then ONE strength and ONE risk."
            "Dev Meme" -> "Rate the humor out of 10 in ONE witty line."
            "Question / Help" -> "Give ONE concise first-pass answer or debugging direction."
            "Opinion / Take" -> "Offer ONE thoughtful counter-argument."
            else -> "Give one short, useful insight."
        }
        return chat(
            listOf(
                "system" to "You are DevSocio AI, a sharp, friendly assistant for developers. Reply with a single short line (max 30 words). No preamble, no markdown.",
                "user" to "Post type: $type\n$directive\n\nPost:\n\"\"\"$content\"\"\"",
            ),
            temperature = 0.6,
            maxTokens = 120,
        )
    }

    suspend fun scoreIdea(text: String): IdeaScore {
        val raw = chat(
            listOf(
                "system" to "You are DevSocio AI, a startup analyst. Score the idea and respond ONLY with minified JSON of shape: {\"score\":number 0-10 one decimal,\"strengths\":[3 short strings],\"weaknesses\":[3 short strings],\"competitors\":[2-3 real product names]}. No prose.",
                "user" to "Idea:\n\"\"\"$text\"\"\"",
            ),
            temperature = 0.5,
            maxTokens = 400,
        )
        val obj = extractJsonObject(raw)
            ?: throw ApiException(500, "bad_ai_response", "AI returned an unexpected response. Please try again.")
        fun strings(key: String): List<String> {
            val a = obj.optJSONArray(key) ?: return emptyList()
            val out = ArrayList<String>()
            for (i in 0 until a.length()) {
                if (out.size >= 3) break
                val s = a.optString(i, "")
                if (s.isNotBlank()) out.add(s)
            }
            return out
        }
        return IdeaScore(
            score = obj.optDouble("score", 0.0).let { if (it.isNaN()) 0.0 else it }.coerceIn(0.0, 10.0),
            strengths = strings("strengths"),
            weaknesses = strings("weaknesses"),
            competitors = strings("competitors"),
        )
    }

    suspend fun generateBio(techStack: List<String>, devLevel: String, lookingForCofounder: Boolean): String {
        val text = chat(
            listOf(
                "system" to "You write punchy developer bios for a dev social network. Max 160 characters, first person, no hashtags, no quotes, one line.",
                "user" to "Level: $devLevel. Stack: ${if (techStack.isEmpty()) "generalist" else techStack.joinToString(", ")}. ${if (lookingForCofounder) "Looking for a co-founder." else "Open to collaborations."}",
            ),
            temperature = 0.9,
            maxTokens = 90,
        )
        val cleaned = text.trim().trim('"', '\'')
        return clip(cleaned, 160)
    }
}

// ---------------- Admin Copilot ----------------

class AgentClient(
    private val http: HttpApi,
    private val social: SocialRepository,
    private val users: UserRepository,
    private val posts: PostRepository,
) {
    suspend fun ask(messages: List<Pair<String, String>>): AgentReply {
        val clean = JSONArray()
        for ((role, content) in messages) {
            if (role != "user" && role != "assistant") continue
            val c = content.trim()
            if (c.isEmpty()) continue
            clean.put(JSONObject().put("role", role).put("content", clip(c, 4000)))
        }
        val data = http.postJson(
            Env.agentUrl,
            JSONObject().put("messages", clean),
            timeoutSeconds = 90,
            fallback = "Agent request failed. Please try again.",
            requireOkEnvelope = false,
        )
        val actions = ArrayList<AgentAction>()
        val proposed = data.optJSONArray("proposedActions")
        if (proposed != null) {
            for (i in 0 until proposed.length()) {
                val o = proposed.optJSONObject(i) ?: continue
                actions.add(AgentAction(o.optString("name", ""), o.optJSONObject("args") ?: JSONObject()))
            }
        }
        val suggestions = ArrayList<String>()
        val sug = data.optJSONArray("suggestions")
        if (sug != null) {
            for (i in 0 until sug.length()) {
                val s = sug.optString(i, "")
                if (s.isNotBlank()) suggestions.add(s)
            }
        }
        return AgentReply(data.optString("reply", "(no response)"), actions, suggestions)
    }

    fun describe(action: AgentAction): String = describeAgentAction(action.name, action.args)

    suspend fun execute(action: AgentAction): String {
        val args = action.args
        return when (action.name) {
            "delete_post" -> {
                posts.deletePost(args.optString("postId"))
                "Post deleted."
            }
            "resolve_report" -> {
                social.resolveReport(args.optString("reportId"), args.optString("status", "reviewed"))
                "Report resolved."
            }
            "set_user_flag" -> {
                val uid = resolveUid(args.optString("uid"))
                users.adminSetFlag(uid, args.optString("field"), args.optBoolean("value", false))
                "Flag updated."
            }
            "change_credits" -> {
                val uid = resolveUid(args.optString("uid"))
                users.adminAdjustCredits(uid, args.optInt("delta", 0))
                "Credits changed."
            }
            "set_credits" -> {
                val uid = resolveUid(args.optString("uid"))
                users.adminSetCredits(uid, args.optInt("value", 0))
                "Credits set."
            }
            "resolve_error" -> {
                social.resolveError(args.optString("errorId"))
                "Error resolved."
            }
            else -> throw IllegalStateException("Unknown action: ${action.name}")
        }
    }

    private suspend fun resolveUid(idOrName: String): String {
        val key = idOrName.trim()
        if (key.isEmpty()) throw IllegalStateException("No user specified.")
        if (users.fetchByUid(key) != null) return key
        val byName = users.fetchByUsername(key)
        if (byName != null) return byName.uid
        throw IllegalStateException("Could not find user \"$idOrName\". Ask the Copilot to look them up first.")
    }
}

// ---------------- Uploads ----------------

class UploadClient(private val client: OkHttpClient) {
    val enabled: Boolean get() = Env.cloudinaryEnabled

    suspend fun uploadBytes(bytes: ByteArray): String = withContext(Dispatchers.IO) {
        if (!enabled) throw IllegalStateException("Image uploads are not configured - paste an image URL.")
        if (bytes.isEmpty()) throw IllegalStateException("Empty image.")
        if (bytes.size > MAX_UPLOAD_BYTES) throw IllegalStateException("Image is too large (max 5 MB). Pick a smaller photo.")
        val mime = sniffImageMime(bytes)
            ?: throw IllegalStateException("Unsupported image type. Use JPEG, PNG, WebP or GIF.")
        val safeName = "upload.${extensionForMime(mime)}"
        val body = MultipartBody.Builder()
            .setType(MultipartBody.FORM)
            .addFormDataPart("upload_preset", Env.cloudinaryPreset)
            .addFormDataPart("file", safeName, bytes.toRequestBody(mime.toMediaType()))
            .build()
        val request = Request.Builder()
            .url("https://api.cloudinary.com/v1_1/${Env.cloudinaryCloud}/image/upload")
            .post(body)
            .build()
        val raw: String
        val code: Int
        try {
            client.newBuilder().callTimeout(30, TimeUnit.SECONDS).build().newCall(request).execute().use { res ->
                code = res.code
                raw = res.body?.string() ?: ""
            }
        } catch (_: Exception) {
            throw IllegalStateException("Upload failed - check your connection and try again.")
        }
        val json = try { JSONObject(raw) } catch (_: Exception) { null }
        if (code !in 200..299) {
            val msg = json?.optJSONObject("error")?.optString("message")
            throw IllegalStateException(if (!msg.isNullOrEmpty()) msg else "Upload failed ($code).")
        }
        val url = json?.optString("secure_url", "") ?: ""
        if (!url.startsWith("https://")) throw IllegalStateException("Upload did not return an image URL.")
        url
    }

    companion object {
        const val MAX_UPLOAD_BYTES = 5 * 1024 * 1024
    }
}

// ---------------- Link previews ----------------

class LinkPreviewClient(private val client: OkHttpClient) {
    private val cache = HashMap<String, LinkPreviewData>()
    private val pending = HashMap<String, kotlinx.coroutines.CompletableDeferred<LinkPreviewData>>()

    suspend fun fetch(url: String): LinkPreviewData {
        val clean = cleanUrl(url) ?: return LinkPreviewData(url)
        cache[clean]?.let { return it }
        pending[clean]?.let { return it.await() }
        val deferred = kotlinx.coroutines.CompletableDeferred<LinkPreviewData>()
        pending[clean] = deferred
        val result = doFetch(clean)
        cache[clean] = result
        pending.remove(clean)
        deferred.complete(result)
        return result
    }

    private suspend fun doFetch(url: String): LinkPreviewData = withContext(Dispatchers.IO) {
        try {
            val request = Request.Builder()
                .url(url)
                .header("User-Agent", "Mozilla/5.0 (compatible; DevSocioBot/1.0; +https://devsocio.app)")
                .header("Accept", "text/html,application/xhtml+xml")
                .build()
            val fetched = client.newBuilder().callTimeout(5, TimeUnit.SECONDS).build().newCall(request).execute()
            fetched.use { res ->
                if (res.code != 200) return@withContext LinkPreviewData(url)
                val bytes = res.body?.byteStream()?.let { input ->
                    val out = java.io.ByteArrayOutputStream()
                    val buf = ByteArray(8192)
                    var total = 0
                    while (total < MAX_BYTES) {
                        val n = input.read(buf, 0, minOf(buf.size, MAX_BYTES - total))
                        if (n <= 0) break
                        out.write(buf, 0, n)
                        total += n
                    }
                    out.toByteArray()
                } ?: ByteArray(0)
                val body = String(bytes, Charsets.UTF_8)
                val title = extractMeta(body, "og:title")
                    ?: extractMeta(body, "twitter:title")
                    ?: extractTitle(body)
                val description = extractMeta(body, "og:description")
                    ?: extractMeta(body, "twitter:description")
                    ?: extractMetaName(body, "description")
                val imageUrl = resolveUrl(extractMeta(body, "og:image") ?: extractMeta(body, "twitter:image"), url)
                val siteName = extractMeta(body, "og:site_name")
                LinkPreviewData(url, title, description, imageUrl, siteName)
            }
        } catch (_: Exception) {
            LinkPreviewData(url)
        }
    }

    private fun extractMeta(html: String, property: String): String? {
        val p = Regex.escape(property)
        val r1 = Regex("""<meta\s[^>]*?(?:property|name)=["']$p["']\s[^>]*?content=["']([^"']+)["']""", setOf(RegexOption.IGNORE_CASE, RegexOption.DOT_MATCHES_ALL))
        r1.find(html)?.let { return decodeEntities(it.groupValues[1]) }
        val r2 = Regex("""<meta\s[^>]*?content=["']([^"']+)["']\s[^>]*?(?:property|name)=["']$p["']""", setOf(RegexOption.IGNORE_CASE, RegexOption.DOT_MATCHES_ALL))
        r2.find(html)?.let { return decodeEntities(it.groupValues[1]) }
        return null
    }

    private fun extractTitle(html: String): String? =
        Regex("""<title[^>]*>([^<]+)</title>""", RegexOption.IGNORE_CASE).find(html)?.let { decodeEntities(it.groupValues[1]) }

    private fun extractMetaName(html: String, name: String): String? {
        val r = Regex("""<meta\s[^>]*?name=["']$name["'][^>]*?content=["']([^"']+)["']""", setOf(RegexOption.IGNORE_CASE, RegexOption.DOT_MATCHES_ALL))
        return r.find(html)?.let { decodeEntities(it.groupValues[1]) }
    }

    private fun resolveUrl(imageUrl: String?, pageUrl: String): String? {
        if (imageUrl.isNullOrEmpty()) return null
        if (imageUrl.startsWith("http://") || imageUrl.startsWith("https://")) return imageUrl
        return try {
            URI(pageUrl).resolve(imageUrl).toString()
        } catch (_: Exception) {
            imageUrl
        }
    }

    private fun decodeEntities(text: String): String = text
        .replace("&amp;", "&").replace("&lt;", "<").replace("&gt;", ">")
        .replace("&quot;", "\"").replace("&#39;", "'").replace("&#x27;", "'").replace("&#x2F;", "/")

    private fun cleanUrl(url: String): String? {
        var clean = url.trim()
        if (clean.isEmpty()) return null
        if (!clean.startsWith("http://") && !clean.startsWith("https://")) clean = "https://$clean"
        return try {
            val uri = URI(clean)
            if (uri.host.isNullOrEmpty() || !uri.host.contains(".")) null else uri.toString()
        } catch (_: Exception) {
            null
        }
    }

    companion object {
        const val MAX_BYTES = 640 * 1024
    }
}

// ---------------- GitHub ----------------

class GithubClient(private val client: OkHttpClient) {
    private val cache = HashMap<String, List<GithubRepo>>()

    suspend fun topRepos(username: String, limit: Int = 6): List<GithubRepo> = withContext(Dispatchers.IO) {
        if (username.isEmpty()) return@withContext emptyList()
        cache[username]?.let { return@withContext it }
        try {
            val request = Request.Builder()
                .url("https://api.github.com/users/$username/repos?sort=updated&per_page=100")
                .header("Accept", "application/vnd.github+json")
                .header("User-Agent", "DevSocio-Android")
                .build()
            client.newCall(request).execute().use { res ->
                if (res.code != 200) return@withContext emptyList()
                val arr = JSONArray(res.body?.string() ?: "[]")
                val list = ArrayList<GithubRepo>()
                for (i in 0 until arr.length()) {
                    val o = arr.optJSONObject(i) ?: continue
                    list.add(
                        GithubRepo(
                            name = o.optString("name", ""),
                            description = o.optString("description", ""),
                            stars = o.optInt("stargazers_count", 0),
                            language = o.optString("language", ""),
                            htmlUrl = o.optString("html_url", ""),
                        ),
                    )
                }
                val top = list.sortedByDescending { it.stars }.take(limit)
                cache[username] = top
                top
            }
        } catch (_: Exception) {
            emptyList()
        }
    }
}
