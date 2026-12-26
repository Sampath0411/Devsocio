package com.devsocio.devsocio.data

import com.devsocio.devsocio.core.AppError
import com.devsocio.devsocio.core.AppNotification
import com.devsocio.devsocio.core.Conversation
import com.devsocio.devsocio.core.CreditTx
import com.devsocio.devsocio.core.Idea
import com.devsocio.devsocio.core.Message
import com.devsocio.devsocio.core.ReplyRef
import com.devsocio.devsocio.core.Report
import com.devsocio.devsocio.core.Story
import com.devsocio.devsocio.core.clip
import com.devsocio.devsocio.core.convoId
import com.devsocio.devsocio.core.str
import com.devsocio.devsocio.core.toMapWithId
import com.devsocio.devsocio.core.validHttpsImageUrl
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.Query
import com.google.firebase.firestore.SetOptions
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.tasks.await
import org.json.JSONObject
import java.util.Calendar

private val NOTIFICATION_TYPES = setOf("like", "follow", "comment", "collab", "mention")
private val REPORT_TARGETS = setOf("post", "comment", "user", "idea", "story", "message")

class SocialRepository(
    private val db: FirebaseFirestore,
    private val auth: FirebaseAuth,
    private val credits: CreditsApi,
) {
    // ---------------- Notifications ----------------

    fun watchNotifications(uid: String): Flow<List<AppNotification>> = flow {
        db.collection("users").document(uid).collection("notifications")
            .orderBy("createdAt", Query.Direction.DESCENDING).limit(50)
            .snapshotsFlow().collect { snap ->
                emit(snap.documents.map { AppNotification.fromMap(it.id, it.data ?: emptyMap()) })
            }
    }.catch { emit(emptyList()) }

    fun watchUnreadCount(uid: String): Flow<Int> = flow {
        db.collection("users").document(uid).collection("notifications")
            .whereEqualTo("read", false).snapshotsFlow().collect { snap -> emit(snap.size()) }
    }.catch { emit(0) }

    suspend fun pushNotification(targetUid: String, notif: Map<String, Any?>) {
        val me = auth.currentUser ?: return
        if (targetUid.isEmpty() || targetUid == me.uid) return
        val type = notif["type"] as? String
        if (type == null || type !in NOTIFICATION_TYPES) return
        val text = clip((notif["text"]?.toString() ?: "").trim(), 280)
        if (text.isEmpty()) return
        val payload = LinkedHashMap<String, Any?>()
        payload["type"] = type
        payload["actorUid"] = me.uid
        payload["text"] = text
        payload["read"] = false
        payload["createdAt"] = FieldValue.serverTimestamp()
        @Suppress("UNCHECKED_CAST")
        (notif["actor"] as? Map<String, Any?>)?.let { payload["actor"] = it }
        (notif["postId"] as? String)?.takeIf { it.isNotEmpty() }?.let { payload["postId"] = it }
        (notif["convoId"] as? String)?.takeIf { it.isNotEmpty() }?.let { payload["convoId"] = it }
        try {
            db.collection("users").document(targetUid).collection("notifications").add(payload).await()
        } catch (_: Exception) {
            // Best-effort: notifications must never break the primary action.
        }
    }

    suspend fun markAllRead(uid: String, items: List<AppNotification>) {
        val unread = items.filter { !it.read }
        if (unread.isEmpty()) return
        val batch = db.batch()
        for (n in unread) {
            batch.update(db.collection("users").document(uid).collection("notifications").document(n.id), "read", true)
        }
        try { batch.commit().await() } catch (_: Exception) {}
    }

    // ---------------- Ideas ----------------

    fun watchIdeas(): Flow<List<Idea>> = flow {
        db.collection("ideas").orderBy("createdAt", Query.Direction.DESCENDING).limit(50)
            .snapshotsFlow().collect { snap ->
                emit(snap.documents.map { Idea.fromMap(it.id, it.data ?: emptyMap()) })
            }
    }.catch { emit(emptyList()) }

    suspend fun createIdea(idea: Map<String, Any?>): String {
        val authorUid = idea["authorUid"]?.toString() ?: ""
        if (authorUid.isEmpty()) throw IllegalArgumentException("Missing author")
        val body = (idea["body"] ?: idea["description"])?.toString()?.trim() ?: ""
        if (body.isEmpty()) throw IllegalArgumentException("Idea body is required")
        if (body.length >= 4000) throw IllegalArgumentException("Idea is too long (max 4000 characters)")
        val rawTitle = (idea["title"]?.toString() ?: "").trim()
        val derived = clip(body, 80)
        val title = clip(rawTitle.ifEmpty { derived }, 119)
        if (title.isEmpty()) throw IllegalArgumentException("Idea title is required")
        val data = LinkedHashMap<String, Any?>()
        data["authorUid"] = authorUid
        data["title"] = title
        data["body"] = body
        data["invested"] = 0
        data["comments"] = 0
        data["createdAt"] = FieldValue.serverTimestamp()
        @Suppress("UNCHECKED_CAST")
        (idea["author"] as? Map<String, Any?>)?.let { data["author"] = it }
        (idea["tags"] as? List<*>)?.let { tags -> data["tags"] = tags.mapNotNull { it as? String }.take(10) }
        (idea["aiScore"] as? Number)?.let { data["aiScore"] = it.toDouble().coerceIn(0.0, 10.0) }
        for (key in listOf("strengths", "weaknesses", "competitors")) {
            (idea[key] as? List<*>)?.let { list ->
                data[key] = list.mapNotNull { it as? String }.map { clip(it, 300) }.take(5)
            }
        }
        return db.collection("ideas").add(data).await().id
    }

    suspend fun deleteIdea(ideaId: String) {
        db.collection("ideas").document(ideaId).delete().await()
    }

    suspend fun investInIdea(ideaId: String, idempotencyKey: String? = null): JSONObject =
        credits.investIdea(ideaId, idempotencyKey)

    // ---------------- Stories ----------------

    suspend fun createStory(story: Map<String, Any?>): String {
        val authorUid = story["authorUid"]?.toString() ?: ""
        if (authorUid.isEmpty()) throw IllegalArgumentException("Missing author")
        val text = (story["text"] ?: story["content"])?.toString()?.trim() ?: ""
        if (text.isEmpty()) throw IllegalArgumentException("Story text is required")
        if (text.length > 500) throw IllegalArgumentException("Story is too long (max 500 characters)")
        val imageUrl = validHttpsImageUrl((story["imageUrl"] as? String) ?: "", 600)?.takeIf { it.isNotEmpty() }
        val data = LinkedHashMap<String, Any?>()
        data["authorUid"] = authorUid
        data["text"] = text
        data["imageUrl"] = imageUrl
        data["reactions"] = emptyMap<String, Any?>()
        data["viewers"] = emptyList<String>()
        data["createdAt"] = FieldValue.serverTimestamp()
        @Suppress("UNCHECKED_CAST")
        (story["author"] as? Map<String, Any?>)?.let { data["author"] = it }
        (story["background"] as? String)?.takeIf { it.length <= 64 }?.let { data["background"] = it }
        return db.collection("stories").add(data).await().id
    }

    fun watchStories(): Flow<List<Story>> = flow {
        db.collection("stories").orderBy("createdAt", Query.Direction.DESCENDING).limit(100)
            .snapshotsFlow().collect { snap ->
                val cutoff = System.currentTimeMillis() - 24 * 60 * 60 * 1000L
                emit(
                    snap.documents.map { Story.fromMap(it.id, it.data ?: emptyMap()) }
                        .filter { (it.createdAtMillis ?: System.currentTimeMillis()) >= cutoff },
                )
            }
    }.catch { emit(emptyList()) }

    suspend fun reactToStory(storyId: String, emoji: String, uid: String) {
        val safe = clip(emoji.trim(), 32)
        if (safe.isEmpty()) return
        db.collection("stories").document(storyId).update("reactions.$uid", safe).await()
    }

    suspend fun markStoryViewed(storyId: String, uid: String) {
        try {
            db.collection("stories").document(storyId).update("viewers", FieldValue.arrayUnion(uid)).await()
        } catch (_: Exception) {}
    }

    // ---------------- Reports / errors ----------------

    suspend fun reportContent(report: Map<String, Any?>) {
        val me = auth.currentUser ?: throw IllegalStateException("Please sign in to report content.")
        val targetType = report["targetType"] as? String
        if (targetType == null || targetType !in REPORT_TARGETS) throw IllegalArgumentException("Invalid report target")
        val targetId = clip((report["targetId"]?.toString() ?: "").trim(), 200)
        if (targetId.isEmpty()) throw IllegalArgumentException("Missing report target")
        val reason = clip((report["reason"]?.toString() ?: "").trim(), 499)
        if (reason.isEmpty()) throw IllegalArgumentException("Report reason is required")
        val details = clip((report["details"]?.toString() ?: "").trim(), 1000)
        db.collection("reports").add(
            mapOf(
                "reporterUid" to me.uid,
                "targetType" to targetType,
                "targetId" to targetId,
                "reason" to reason,
                "details" to details,
                "status" to "pending",
                "createdAt" to FieldValue.serverTimestamp(),
            ),
        ).await()
    }

    fun watchReports(): Flow<List<Report>> = flow {
        db.collection("reports").orderBy("createdAt", Query.Direction.DESCENDING).limit(100)
            .snapshotsFlow().collect { snap ->
                emit(snap.documents.map { Report.fromMap(it.id, it.data ?: emptyMap()) })
            }
    }.catch { emit(emptyList()) }

    suspend fun resolveReport(reportId: String, status: String) {
        db.collection("reports").document(reportId).update("status", status).await()
    }

    fun watchErrors(max: Int = 100): Flow<List<AppError>> = flow {
        db.collection("errors").orderBy("createdAt", Query.Direction.DESCENDING).limit(max.toLong())
            .snapshotsFlow().collect { snap ->
                emit(snap.documents.map { AppError.fromMap(it.id, it.data ?: emptyMap()) })
            }
    }.catch { emit(emptyList()) }

    suspend fun resolveError(errorId: String) {
        db.collection("errors").document(errorId).update("status", "resolved").await()
    }

    suspend fun logError(source: String, message: String, stack: String? = null, url: String? = null) {
        val s = clip(source.trim(), 63)
        val m = clip(message.trim(), 3999)
        if (s.isEmpty() || m.isEmpty()) return
        val me = auth.currentUser
        val payload = LinkedHashMap<String, Any?>()
        payload["source"] = s
        payload["message"] = m
        payload["status"] = "open"
        payload["createdAt"] = FieldValue.serverTimestamp()
        if (stack != null) payload["stack"] = clip(stack, 7999)
        if (url != null) payload["url"] = clip(url, 500)
        if (me != null) {
            payload["userUid"] = clip(me.uid, 128)
            me.email?.let { payload["userEmail"] = clip(it, 320) }
        }
        try { db.collection("errors").add(payload).await() } catch (_: Exception) {}
    }

    fun watchAdminDigest(): Flow<Map<String, Any?>?> = flow {
        db.collection("admin_digests").document("latest").snapshotFlow().collect { doc ->
            emit(if (doc.exists()) doc.data else null)
        }
    }.catch { emit(null) }

    fun watchCreditLog(uid: String): Flow<List<CreditTx>> = flow {
        db.collection("users").document(uid).collection("credits_log")
            .orderBy("createdAt", Query.Direction.DESCENDING).limit(50)
            .snapshotsFlow().collect { snap ->
                emit(snap.documents.map { CreditTx.fromMap(it.id, it.data ?: emptyMap()) })
            }
    }.catch { emit(emptyList()) }
}

// ---------------- Messages ----------------

class MessageRepository(
    private val db: FirebaseFirestore,
    private val social: SocialRepository,
    private val credits: CreditsApi,
) {
    private val convos get() = db.collection("conversations")

    fun watchConversations(uid: String): Flow<List<Conversation>> = flow {
        convos.whereArrayContains("members", uid).snapshotsFlow().collect { snap ->
            emit(
                snap.documents.map { Conversation.fromMap(it.id, it.data ?: emptyMap()) }
                    .filter { it.last.isNotEmpty() }
                    .sortedByDescending { it.updatedAtMillis ?: 0L },
            )
        }
    }.catch { emit(emptyList()) }

    fun watchConversation(cid: String): Flow<Conversation?> = flow {
        convos.document(cid).snapshotFlow().collect { doc ->
            emit(if (doc.exists()) Conversation.fromMap(doc.id, doc.data ?: emptyMap()) else null)
        }
    }.catch { emit(null) }

    fun watchThread(cid: String): Flow<List<Message>> = flow {
        emit(emptyList())
        convos.document(cid).collection("messages").orderBy("createdAt").limit(100)
            .snapshotsFlow().collect { snap ->
                emit(snap.documents.map { Message.fromMap(it.id, it.data ?: emptyMap()) })
            }
    }.catch { emit(emptyList()) }

    suspend fun markRead(meUid: String, otherUid: String) {
        if (meUid.isEmpty() || otherUid.isEmpty()) return
        try {
            convos.document(convoId(meUid, otherUid)).update("reads.$meUid", FieldValue.serverTimestamp()).await()
        } catch (_: Exception) {}
    }

    suspend fun setTyping(meUid: String, otherUid: String, typing: Boolean) {
        if (meUid.isEmpty() || otherUid.isEmpty()) return
        try {
            convos.document(convoId(meUid, otherUid)).update(
                "typing.$meUid",
                if (typing) System.currentTimeMillis() else 0L,
            ).await()
        } catch (_: Exception) {}
    }

    suspend fun sendMessage(
        meUid: String,
        otherUid: String,
        text: String,
        meta: Map<String, Any?> = emptyMap(),
        replyTo: Map<String, String>? = null,
    ): String {
        val body = text.trim()
        if (meUid.isEmpty() || otherUid.isEmpty() || meUid == otherUid) throw IllegalArgumentException("Invalid conversation")
        if (body.isEmpty()) throw IllegalArgumentException("Message is empty")
        if (body.length > 4000) throw IllegalArgumentException("Message is too long (max 4000 characters)")
        val cid = convoId(meUid, otherUid)
        val ref = convos.document(cid)
        val members = listOf(meUid, otherUid).sorted()
        var tagCollab = meta["isCollab"] == true
        if (tagCollab) {
            try {
                val existing = ref.get().await()
                if (existing.exists() && existing.data?.get("isCollab") == true) tagCollab = false
            } catch (_: Exception) {}
        }
        val convo = HashMap<String, Any?>()
        convo["members"] = members
        convo["last"] = body
        convo["lastFrom"] = meUid
        convo["updatedAt"] = FieldValue.serverTimestamp()
        if (tagCollab) {
            convo["isCollab"] = true
            convo["collabFrom"] = meUid
        }
        ref.set(convo, SetOptions.merge()).await()
        val msgData = HashMap<String, Any?>()
        msgData["from"] = meUid
        msgData["text"] = body
        msgData["reactions"] = emptyMap<String, Any?>()
        msgData["deleted"] = false
        msgData["createdAt"] = FieldValue.serverTimestamp()
        if (replyTo != null) {
            msgData["replyTo"] = mapOf(
                "from" to clip(replyTo["from"] ?: "", 128),
                "text" to clip(replyTo["text"] ?: "", 1000),
                "fromName" to clip(replyTo["fromName"] ?: "", 80),
            )
        }
        ref.collection("messages").add(msgData).await()
        return cid
    }

    suspend fun reactToMessage(cid: String, messageId: String, uid: String, emoji: String) {
        val msgRef = convos.document(cid).collection("messages").document(messageId)
        val safe = clip(emoji, 32)
        db.runTransaction { tx ->
            val snap = tx.get(msgRef)
            if (!snap.exists()) return@runTransaction null
            val reactions = LinkedHashMap<String, Any?>()
            (snap.data?.get("reactions") as? Map<*, *>)?.forEach { (k, v) -> if (k is String) reactions[k] = v }
            if (reactions[uid] == safe) reactions.remove(uid) else reactions[uid] = safe
            tx.update(msgRef, "reactions", reactions)
            null
        }.await()
    }

    suspend fun unsendMessage(cid: String, messageId: String) {
        convos.document(cid).collection("messages").document(messageId)
            .update(mapOf("deleted" to true, "text" to "")).await()
    }

    suspend fun deleteConversation(cid: String) {
        val msgs = convos.document(cid).collection("messages").get().await()
        val batch = db.batch()
        for (d in msgs.documents) batch.delete(d.reference)
        batch.delete(convos.document(cid))
        batch.commit().await()
    }

    suspend fun forwardMessage(me: com.devsocio.devsocio.core.AppUser, targetUid: String, text: String): String =
        sendMessage(me.uid, targetUid, "\u27A1\uFE0F $text")

    suspend fun requestCollab(me: com.devsocio.devsocio.core.AppUser, target: com.devsocio.devsocio.core.AppUser, context: String = ""): String? {
        if (me.uid == target.uid) return null
        val text = if (context.isNotEmpty()) "wants to collab on \"$context\"" else "wants to collab with you"
        val cid = sendMessage(me.uid, target.uid, text, meta = mapOf("isCollab" to true))
        social.pushNotification(
            target.uid,
            mapOf(
                "type" to "collab",
                "actorUid" to me.uid,
                "actor" to me.asAuthor.toMap(),
                "text" to "sent you a collab request",
                "convoId" to cid,
            ),
        )
        return cid
    }

    suspend fun acceptCollab(cid: String): JSONObject = credits.acceptCollab(cid)
}
