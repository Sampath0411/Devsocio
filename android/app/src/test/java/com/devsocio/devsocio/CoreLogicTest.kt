package com.devsocio.devsocio

import com.devsocio.devsocio.core.ApiException
import com.devsocio.devsocio.core.apiExceptionFrom
import com.devsocio.devsocio.core.authErrorMessage
import com.devsocio.devsocio.core.buildPostShareText
import com.devsocio.devsocio.core.buildSearchTokens
import com.devsocio.devsocio.core.collabBannerRole
import com.devsocio.devsocio.core.convoId
import com.devsocio.devsocio.core.defaultUsernameFor
import com.devsocio.devsocio.core.describeAgentAction
import com.devsocio.devsocio.core.dicebearAvatar
import com.devsocio.devsocio.core.explodeTagToExplore
import com.devsocio.devsocio.core.extensionForMime
import com.devsocio.devsocio.core.extractFirstUrl
import com.devsocio.devsocio.core.extractJsonObject
import com.devsocio.devsocio.core.friendlyError
import com.devsocio.devsocio.core.isOnline
import com.devsocio.devsocio.core.isStrongPassword
import com.devsocio.devsocio.core.isTypingValue
import com.devsocio.devsocio.core.normalizeReferredBy
import com.devsocio.devsocio.core.otherUidOf
import com.devsocio.devsocio.core.parseHashtags
import com.devsocio.devsocio.core.parseMentions
import com.devsocio.devsocio.core.postMatchesQuery
import com.devsocio.devsocio.core.resolveDeepLink
import com.devsocio.devsocio.core.safeExternalUrl
import com.devsocio.devsocio.core.sha256Hex
import com.devsocio.devsocio.core.sniffImageMime
import com.devsocio.devsocio.core.timeAgo
import com.devsocio.devsocio.core.validHttpsImageUrl
import com.devsocio.devsocio.core.validateDisplayName
import com.devsocio.devsocio.core.validateUsername
import org.json.JSONObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class CoreLogicTest {

    // ---------------- Text parsing ----------------

    @Test
    fun hashtagsAreLowercasedAndDeduped() {
        val tags = parseHashtags("Building #Kotlin and #kotlin with #Jetpack_Compose! #100DaysOfCode")
        assertEquals(listOf("#kotlin", "#jetpack_compose", "#100daysofcode"), tags)
    }

    @Test
    fun mentionsAreLowercasedAndDeduped() {
        assertEquals(listOf("alice", "bob_1"), parseMentions("Hi @Alice and @bob_1, cc @ALICE"))
    }

    @Test
    fun searchTokensSkipShortWordsAndCapAt20() {
        assertEquals(listOf("react", "native", "app"), buildSearchTokens("React a native app"))
        val many = (1..30).joinToString(" ") { "word$it" }
        assertEquals(20, buildSearchTokens(many).size)
        assertTrue(buildSearchTokens("   ").isEmpty())
    }

    // ---------------- Validation ----------------

    @Test
    fun usernameValidationRules() {
        assertNull(validateUsername("sampath_04"))
        assertEquals("Username is required", validateUsername("  "))
        assertNotNull(validateUsername("ab"))
        assertNotNull(validateUsername("a".repeat(25)))
        assertNotNull(validateUsername("_starts"))
        assertNotNull(validateUsername("ends_"))
        assertNotNull(validateUsername("12345"))
        assertNotNull(validateUsername("has space"))
    }

    @Test
    fun displayNameValidationRules() {
        assertNull(validateDisplayName("Sampath"))
        assertNotNull(validateDisplayName("   "))
        assertNotNull(validateDisplayName("x".repeat(51)))
    }

    @Test
    fun referralNormalizationStripsAtAndLowercases() {
        assertNull(normalizeReferredBy(null))
        assertNull(normalizeReferredBy("  @@ "))
        assertEquals("sampath", normalizeReferredBy("@@Sampath "))
    }

    @Test
    fun defaultUsernameIsSafeFallback() {
        assertEquals("sampathlox", defaultUsernameFor("sampathlox@gmail.com", "uid123"))
        assertEquals("adev", defaultUsernameFor("a@b.com", "uid"))
        val fromUid = defaultUsernameFor(null, "abc-def!ghijklmnopqrstuvwxyz123456")
        assertTrue(fromUid.length in 3..24)
        assertTrue(fromUid.all { it.isLetterOrDigit() || it == '_' })
    }

    @Test
    fun dicebearAvatarEncodesSeed() {
        val url = dicebearAvatar("a b")
        assertTrue(url.startsWith("https://api.dicebear.com/"))
        assertTrue(url.contains("seed=a+b"))
    }

    @Test
    fun strongPasswordRequiresEightChars() {
        assertFalse(isStrongPassword("1234567"))
        assertTrue(isStrongPassword("12345678"))
    }

    // ---------------- Errors ----------------

    @Test
    fun apiExceptionReadsNestedEnvelope() {
        val e = apiExceptionFrom(403, """{"error":{"code":"forbidden","message":"Admins only"}}""")
        assertEquals(403, e.statusCode)
        assertEquals("forbidden", e.code)
        assertEquals("Admins only", e.message)
    }

    @Test
    fun apiExceptionReadsStringErrorAndPlainMessage() {
        val a = apiExceptionFrom(400, """{"error":"Bad input"}""")
        assertEquals("Bad input", a.message)
        assertEquals("request_failed", a.code)
        val b = apiExceptionFrom(500, """{"message":"Database down"}""")
        assertEquals("Database down", b.message)
    }

    @Test
    fun apiExceptionFallsBackByStatusWhenBodyIsNotJson() {
        assertEquals("Your session expired. Please sign in again.", apiExceptionFrom(401, "<html>").message)
        assertEquals("You do not have permission to do that.", apiExceptionFrom(403, "").message)
        assertEquals("Not found.", apiExceptionFrom(404, "").message)
        assertEquals("Too many requests. Please slow down and try again.", apiExceptionFrom(429, "").message)
        assertEquals("Server error. Please try again shortly.", apiExceptionFrom(503, "").message)
        assertEquals("Fallback", apiExceptionFrom(418, "oops", fallback = "Fallback").message)
    }

    @Test
    fun friendlyErrorNeverLeaksRawJsonOrClassNames() {
        assertEquals("Admins only", friendlyError(ApiException(403, "forbidden", "Admins only"), "Fallback"))
        assertEquals("Fallback", friendlyError(IllegalStateException("{raw: json}"), "Fallback"))
        assertEquals("Fallback", friendlyError(RuntimeException("java.lang.NullPointerException"), "Fallback"))
        assertEquals("Fallback", friendlyError(RuntimeException(""), "Fallback"))
        assertEquals("Network unavailable", friendlyError(RuntimeException("Network unavailable"), "Fallback"))
    }

    @Test
    fun authErrorsMapAndroidAndFlutterCodes() {
        assertEquals("That email looks invalid.", authErrorMessage("ERROR_INVALID_EMAIL"))
        assertEquals("Incorrect email or password.", authErrorMessage("auth/invalid-credential"))
        assertEquals("An account already exists with that email.", authErrorMessage("ERROR_EMAIL_ALREADY_IN_USE"))
        assertEquals("Too many attempts - try again later.", authErrorMessage("ERROR_TOO_MANY_REQUESTS"))
        assertEquals("Network error - check your connection.", authErrorMessage("ERROR_NETWORK_REQUEST_FAILED"))
        assertEquals("Custom fallback", authErrorMessage("auth/unknown-thing", "Custom fallback"))
        assertEquals("Something went wrong. Please try again.", authErrorMessage(null))
    }

    // ---------------- Images / URLs ----------------

    @Test
    fun imageUrlRequiresHttpsAndLengthLimit() {
        assertEquals("https://cdn.example.com/a.png", validHttpsImageUrl("  https://cdn.example.com/a.png "))
        assertNull(validHttpsImageUrl(""))
        assertEquals("", validHttpsImageUrl("http://cdn.example.com/a.png"))
        assertEquals("", validHttpsImageUrl("https://x.test/" + "a".repeat(700)))
        assertEquals("", validHttpsImageUrl("javascript:alert(1)"))
        assertEquals("", validHttpsImageUrl("not a url"))
    }

    @Test
    fun magicBytesSniffImageTypes() {
        assertEquals("image/jpeg", sniffImageMime(byteArrayOf(0xFF.toByte(), 0xD8.toByte(), 0xFF.toByte(), 0x00)))
        assertEquals(
            "image/png",
            sniffImageMime(byteArrayOf(0x89.toByte(), 0x50, 0x4E, 0x47, 0x0D, 0x0A, 0x1A, 0x0A, 0x00)),
        )
        assertEquals("image/gif", sniffImageMime("GIF89a....".toByteArray()))
        assertEquals("image/webp", sniffImageMime("RIFF\u0000\u0000\u0000\u0000WEBP".toByteArray()))
        assertNull(sniffImageMime("hello world".toByteArray()))
        assertNull(sniffImageMime(byteArrayOf()))
    }

    @Test
    fun extensionForMimeFallsBackToJpg() {
        assertEquals("jpg", extensionForMime("image/jpeg"))
        assertEquals("png", extensionForMime("image/png"))
        assertEquals("gif", extensionForMime("image/gif"))
        assertEquals("webp", extensionForMime("image/webp"))
        assertEquals("jpg", extensionForMime("application/pdf"))
    }

    @Test
    fun externalUrlOnlyAllowsHttpAndHttps() {
        assertEquals("https://github.com/Sampath0411", safeExternalUrl("github.com/Sampath0411"))
        assertEquals("http://example.com", safeExternalUrl("http://example.com"))
        assertNull(safeExternalUrl("javascript:alert(1)"))
        assertNull(safeExternalUrl("ftp://example.com"))
        assertNull(safeExternalUrl("   "))
        assertNull(safeExternalUrl("mailto:someone@example.com"))
    }

    @Test
    fun extractFirstUrlTrimsTrailingPunctuation() {
        assertEquals(
            "https://example.com/demo",
            extractFirstUrl("Check out https://example.com/demo, then share it."),
        )
        assertNull(extractFirstUrl("no links here"))
        assertEquals("https://a.test/x", extractFirstUrl("(https://a.test/x)"))
    }

    // ---------------- Time & presence ----------------

    @Test
    fun timeAgoLabels() {
        val now = 1_800_000_000_000L
        assertEquals("", timeAgo(0L, now))
        assertEquals("just now", timeAgo(now - 10_000, now))
        assertEquals("5m", timeAgo(now - 5 * 60_000, now))
        assertEquals("3h", timeAgo(now - 3 * 3_600_000, now))
        assertEquals("2d", timeAgo(now - 2 * 86_400_000, now))
        assertEquals("2w", timeAgo(now - 15 * 86_400_000, now))
        assertTrue(timeAgo(now - 60L * 86_400_000, now).isNotEmpty())
    }

    @Test
    fun onlineWindowIsTwoMinutes() {
        val now = 1_800_000_000_000L
        assertTrue(isOnline(now - 60_000, now))
        assertFalse(isOnline(now - 2 * 60_000, now))
        assertFalse(isOnline(null, now))
        assertFalse(isOnline(0L, now))
    }

    // ---------------- Chat helpers ----------------

    @Test
    fun convoIdIsSortedAndSeparatedByDoubleUnderscore() {
        assertEquals("a__b", convoId("b", "a"))
        assertEquals("a__b", convoId("a", "b"))
        assertEquals("u1__u2", convoId("u1", "u2"))
    }

    @Test
    fun otherUidPicksTheOtherMember() {
        assertEquals("b", otherUidOf(listOf("a", "b"), "a"))
        assertEquals("a", otherUidOf(listOf("a"), "a"))
    }

    @Test
    fun typingValuesExpireAfterFourSeconds() {
        val now = 1_800_000_000_000L
        assertTrue(isTypingValue(now - 1000, now))
        assertTrue(isTypingValue(mapOf("at" to (now - 3999)), now))
        assertFalse(isTypingValue(now - 4000, now))
        assertFalse(isTypingValue(null, now))
        assertFalse(isTypingValue("nope", now))
    }

    @Test
    fun collabBannerRoles() {
        assertNull(collabBannerRole(false, null, false, "a", "a"))
        assertNull(collabBannerRole(true, "a", true, "a", "a"))
        assertEquals("initiator", collabBannerRole(true, "a", false, "a", "a"))
        assertEquals("recipient", collabBannerRole(true, "a", false, "b", "b"))
        // Legacy conversations without collabFrom fall back to lastFrom.
        assertEquals("initiator", collabBannerRole(true, null, false, "a", "a"))
    }

    // ---------------- Security / misc ----------------

    @Test
    fun sha256HexKnownVector() {
        assertEquals("03ac674216f3e15c761ee1a5e255f067953623c8b388b4459e13f978d7c846f4", sha256Hex("1234"))
        assertEquals(64, sha256Hex("anything").length)
    }

    @Test
    fun extractJsonObjectHandlesFencesAndProse() {
        val fenced = extractJsonObject("Here you go:\n```json\n{\"score\": 7.5, \"strengths\": [\"a\"]}\n```\nThanks")
        assertNotNull(fenced)
        assertEquals(7.5, fenced!!.getDouble("score"), 0.0001)

        val prose = extractJsonObject("Sure! {\"ok\":true} hope that helps")
        assertNotNull(prose)
        assertTrue(prose!!.getBoolean("ok"))

        assertNull(extractJsonObject("no json here"))
        assertNull(extractJsonObject("{broken json"))
    }

    @Test
    fun describeAgentActionCoversAllTools() {
        assertEquals("Delete post p1", describeAgentAction("delete_post", JSONObject("""{"postId":"p1"}""")))
        assertEquals(
            "Mark report r1 as \"reviewed\"",
            describeAgentAction("resolve_report", JSONObject("""{"reportId":"r1","status":"reviewed"}""")),
        )
        assertEquals(
            "Grant \"verified\" for user u1",
            describeAgentAction("set_user_flag", JSONObject("""{"field":"verified","value":true,"uid":"u1"}""")),
        )
        assertEquals(
            "Remove \"banned\" for user u1",
            describeAgentAction("set_user_flag", JSONObject("""{"field":"banned","value":false,"uid":"u1"}""")),
        )
        assertEquals(
            "Add 50 credits to u1",
            describeAgentAction("change_credits", JSONObject("""{"uid":"u1","delta":50}""")),
        )
        assertEquals(
            "Remove 20 credits from u1",
            describeAgentAction("change_credits", JSONObject("""{"uid":"u1","delta":-20}""")),
        )
        assertEquals(
            "Set u1 credits to 300",
            describeAgentAction("set_credits", JSONObject("""{"uid":"u1","value":300}""")),
        )
        assertEquals(
            "Mark error e1 resolved",
            describeAgentAction("resolve_error", JSONObject("""{"errorId":"e1"}""")),
        )
        assertTrue(describeAgentAction("unknown_tool", JSONObject("""{"a":1}""")).startsWith("unknown_tool"))
    }

    @Test
    fun postShareTextClipsLongContentAndIncludesLink() {
        val short = buildPostShareText("Code Snippet", "println(1)", "abc123")
        assertTrue(short.contains("Code Snippet: println(1)"))
        assertTrue(short.contains("/post/abc123"))
        assertTrue(short.contains("Shared from DevSocio"))

        val long = buildPostShareText("Opinion / Take", "x".repeat(250), "p9")
        assertTrue(long.contains("x".repeat(200) + "."))
        assertFalse(long.contains("x".repeat(201)))
    }

    @Test
    fun hashtagToExploreQuery() {
        assertEquals("#kotlin", explodeTagToExplore("kotlin"))
        assertEquals("#Kotlin", explodeTagToExplore("  #Kotlin "))
        assertNull(explodeTagToExplore("  #  "))
        assertEquals("#" + "a".repeat(40), explodeTagToExplore("a".repeat(60)))
    }

    @Test
    fun deepLinksResolveToInAppRoutes() {
        assertEquals("post/abc123", resolveDeepLink("devsocio", "post", listOf("abc123")))
        assertEquals("profile/sampath", resolveDeepLink("devsocio", "profile", listOf("sampath")))
        assertEquals("profile/sampath", resolveDeepLink("devsocio", "u", listOf("sampath")))
        assertEquals("chat/uid42", resolveDeepLink("devsocio", "chat", listOf("uid42")))
        assertEquals("post/p1", resolveDeepLink("https", "devsocio.app", listOf("post", "p1", "extra")))
        assertEquals("profile/me", resolveDeepLink("https", "devsocio-black.vercel.app", listOf("u", "me")))
        assertEquals("profile/me", resolveDeepLink("http", "devsocio-8f0c0.web.app", listOf("profile", "me")))
        assertNull(resolveDeepLink(null, "post", listOf("x")))
        assertNull(resolveDeepLink("devsocio", "post", emptyList()))
        assertNull(resolveDeepLink("devsocio", "settings", listOf("x")))
        assertNull(resolveDeepLink("https", "evil.example.com", listOf("post", "p1")))
        assertNull(resolveDeepLink("https", "devsocio.app", listOf("post")))
        assertNull(resolveDeepLink("https", "devsocio.app", listOf("admin", "x")))
        assertNull(resolveDeepLink("javascript", "post", listOf("x")))
    }

    @Test
    fun postQueryMatchesHashtagsTextAndAuthor() {
        val post = com.devsocio.devsocio.core.Post(
            postId = "p1",
            type = "Code Snippet",
            content = "Building a Compose app with #Kotlin",
            author = com.devsocio.devsocio.core.AuthorRef(uid = "u1", username = "sampath", displayName = "Sampath Saran"),
            hashtags = listOf("#kotlin", "#compose"),
            searchTokens = listOf("building", "compose", "app"),
        )
        assertTrue(postMatchesQuery(post, ""))
        assertTrue(postMatchesQuery(post, "  #kotlin "))
        assertTrue(postMatchesQuery(post, "#KOTLIN"))
        assertTrue(postMatchesQuery(post, "#compose"))
        assertFalse(postMatchesQuery(post, "#react"))
        assertFalse(postMatchesQuery(post, "#kot"))
        assertTrue(postMatchesQuery(post, "sampath"))
        assertTrue(postMatchesQuery(post, "Snippet"))
        assertTrue(postMatchesQuery(post, "compose app"))
        assertFalse(postMatchesQuery(post, "python"))
        assertTrue(postMatchesQuery(post, "#"))
    }
}
