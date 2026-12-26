package com.devsocio.devsocio.data

import com.devsocio.devsocio.core.AppUser
import com.devsocio.devsocio.core.Comment
import com.devsocio.devsocio.core.Post
import com.devsocio.devsocio.core.RepostSnapshot
import com.devsocio.devsocio.core.asMap
import com.devsocio.devsocio.core.buildSearchTokens
import com.devsocio.devsocio.core.parseHashtags
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.Query
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.tasks.await

class PostRepository(
    private val db: FirebaseFirestore,
    private val social: SocialApi,
) {
    private val posts get() = db.collection("posts")

    fun watchFeed(): Flow<List<Post>> = flow {
        posts.orderBy("createdAt", Query.Direction.DESCENDING).limit(50).snapshotsFlow().collect { snap ->
            emit(snap.documents.map { Post.fromMap(it.id, it.data ?: emptyMap()) })
        }
    }.catch { emit(emptyList()) }

    fun watchUserPosts(uid: String): Flow<List<Post>> = flow {
        posts.whereEqualTo("authorUid", uid).orderBy("createdAt", Query.Direction.DESCENDING).limit(50)
            .snapshotsFlow().collect { snap ->
                emit(snap.documents.map { Post.fromMap(it.id, it.data ?: emptyMap()) })
            }
    }.catch { emit(emptyList()) }

    fun watchPost(postId: String): Flow<Post?> = flow {
        posts.document(postId).snapshotFlow().collect { doc ->
            emit(if (doc.exists()) Post.fromMap(doc.id, doc.data ?: emptyMap()) else null)
        }
    }.catch { emit(null) }

    suspend fun createPost(input: Map<String, Any?>): String {
        val content = input["content"]?.toString() ?: ""
        val type = input["type"]?.toString() ?: ""
        @Suppress("UNCHECKED_CAST")
        val hashtags: List<String> = (input["hashtags"] as? List<*>)?.mapNotNull { it as? String }
            ?: parseHashtags(content)
        val tags: List<String> = (input["tags"] as? List<*>)?.mapNotNull { it as? String } ?: emptyList()
        val imageUrl = (input["imageUrl"] as? String)?.trim()?.takeIf { it.startsWith("https://") && it.length <= 600 }
        val code = input["code"] as? String
        val tokens = buildSearchTokens(
            listOf(content, code ?: "", hashtags.joinToString(" "), tags.joinToString(" "), type).joinToString(" "),
        )
        val data = LinkedHashMap<String, Any?>()
        data["authorUid"] = input["authorUid"]
        data["author"] = input["author"]
        data["type"] = type
        data["content"] = content
        data["imageUrl"] = imageUrl
        data["hashtags"] = hashtags
        data["tags"] = tags
        data["searchTokens"] = tokens
        data["likes"] = 0
        data["commentsCount"] = 0
        data["createdAt"] = FieldValue.serverTimestamp()
        if (!code.isNullOrEmpty()) data["code"] = code
        val language = input["language"] as? String
        if (!language.isNullOrEmpty()) data["language"] = language
        @Suppress("UNCHECKED_CAST")
        val repost = input["repostOf"] as? Map<String, Any?>
        if (repost != null) data["repostOf"] = repost
        val ai = input["aiAnalysis"]
        if (ai != null) data["aiAnalysis"] = ai
        val ref = posts.add(data).await()
        val authorUid = input["authorUid"] as? String
        if (authorUid != null) social.trySyncPostsCount(authorUid)
        return ref.id
    }

    suspend fun repost(original: Post, me: AppUser, quote: String): String {
        val snapshot = mapOf(
            "postId" to original.postId,
            "type" to original.type,
            "content" to if (original.content.length > 280) original.content.substring(0, 280) else original.content,
            "author" to original.author.toMap(),
            "imageUrl" to original.imageUrl,
        )
        return createPost(
            mapOf(
                "authorUid" to me.uid,
                "author" to me.asAuthor.toMap(),
                "type" to original.type,
                "content" to quote.trim(),
                "hashtags" to parseHashtags(quote),
                "tags" to me.techStack.take(2),
                "repostOf" to snapshot,
            ),
        )
    }

    suspend fun deletePost(postId: String) {
        val ref = posts.document(postId)
        val snap = ref.get().await()
        val authorUid = snap.data?.get("authorUid") as? String
        ref.delete().await()
        if (authorUid != null) social.trySyncPostsCount(authorUid)
    }

    suspend fun setLike(postId: String, uid: String, liked: Boolean) {
        val postRef = posts.document(postId)
        val likeRef = postRef.collection("likes").document(uid)
        db.runTransaction { tx ->
            val likeSnap = tx.get(likeRef)
            val postSnap = tx.get(postRef)
            if (!postSnap.exists()) return@runTransaction null
            val exists = likeSnap.exists()
            if (liked && !exists) {
                tx.set(likeRef, mapOf("uid" to uid, "createdAt" to FieldValue.serverTimestamp()))
                tx.update(postRef, "likes", FieldValue.increment(1))
            } else if (!liked && exists) {
                tx.delete(likeRef)
                val current = (postSnap.data?.get("likes") as? Number)?.toInt() ?: 0
                if (current > 0) tx.update(postRef, "likes", current - 1)
            }
            null
        }.await()
    }

    fun watchMyLikes(uid: String): Flow<Set<String>> = flow {
        db.collectionGroup("likes").whereEqualTo("uid", uid).snapshotsFlow().collect { snap ->
            val ids = HashSet<String>()
            for (d in snap.documents) {
                val post = d.reference.parent.parent
                if (post != null && post.parent.id == "posts") ids.add(post.id)
            }
            emit(ids)
        }
    }.catch { emit(HashSet()) }

    fun watchComments(postId: String): Flow<List<Comment>> = flow {
        posts.document(postId).collection("comments").orderBy("createdAt").snapshotsFlow().collect { snap ->
            emit(snap.documents.map { Comment.fromMap(it.id, it.data ?: emptyMap()) })
        }
    }.catch { emit(emptyList()) }

    suspend fun addComment(postId: String, comment: Map<String, Any?>): String {
        val text = (comment["text"]?.toString() ?: "").trim()
        if (text.isEmpty()) throw IllegalArgumentException("Comment text is required")
        if (text.length >= 2000) throw IllegalArgumentException("Comment is too long (max 2000 characters)")
        val data = hashMapOf<String, Any?>(
            "authorUid" to comment["authorUid"],
            "author" to comment["author"],
            "text" to text,
            "likesCount" to 0,
            "createdAt" to FieldValue.serverTimestamp(),
        )
        val parentId = comment["parentId"] as? String
        if (!parentId.isNullOrEmpty()) data["parentId"] = parentId
        val ref = posts.document(postId).collection("comments").add(data).await()
        try {
            posts.document(postId).update("commentsCount", FieldValue.increment(1)).await()
        } catch (_: Exception) { /* best effort */ }
        return ref.id
    }

    suspend fun setCommentLike(postId: String, commentId: String, uid: String, liked: Boolean) {
        val cRef = posts.document(postId).collection("comments").document(commentId)
        val likeRef = cRef.collection("likes").document(uid)
        db.runTransaction { tx ->
            val likeSnap = tx.get(likeRef)
            val cSnap = tx.get(cRef)
            if (!cSnap.exists()) return@runTransaction null
            val exists = likeSnap.exists()
            if (liked && !exists) {
                tx.set(likeRef, mapOf("uid" to uid, "createdAt" to FieldValue.serverTimestamp()))
                tx.update(cRef, "likesCount", FieldValue.increment(1))
            } else if (!liked && exists) {
                tx.delete(likeRef)
                val current = (cSnap.data?.get("likesCount") as? Number)?.toInt() ?: 0
                if (current > 0) tx.update(cRef, "likesCount", current - 1)
            }
            null
        }.await()
    }

    fun watchMyCommentLikes(uid: String): Flow<Set<String>> = flow {
        db.collectionGroup("likes").whereEqualTo("uid", uid).snapshotsFlow().collect { snap ->
            val ids = HashSet<String>()
            for (d in snap.documents) {
                val comment = d.reference.parent.parent
                if (comment != null && comment.parent.id == "comments") ids.add(comment.id)
            }
            emit(ids)
        }
    }.catch { emit(HashSet()) }
}
