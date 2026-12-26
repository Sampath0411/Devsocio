package com.devsocio.devsocio.data

import com.devsocio.devsocio.core.AppUser
import com.devsocio.devsocio.core.SocialFollowResult
import com.devsocio.devsocio.core.asMap
import com.devsocio.devsocio.core.str
import com.devsocio.devsocio.core.toMapWithId
import com.google.firebase.firestore.CollectionReference
import com.google.firebase.firestore.DocumentReference
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.Query
import com.google.firebase.firestore.QuerySnapshot
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.callbackFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.tasks.await

// ---------------- Snapshot flow helpers ----------------

fun Query.snapshotsFlow(): Flow<QuerySnapshot> = callbackFlow {
    val reg = addSnapshotListener { snap, err ->
        if (err != null) close(err) else if (snap != null) trySend(snap)
    }
    awaitClose { reg.remove() }
}

fun DocumentReference.snapshotFlow(): Flow<DocumentSnapshot> = callbackFlow {
    val reg = addSnapshotListener { snap, err ->
        if (err != null) close(err) else if (snap != null) trySend(snap)
    }
    awaitClose { reg.remove() }
}

// ---------------- Users ----------------

private val EDITABLE_PROFILE_FIELDS = setOf(
    "displayName", "displayNameLower", "username", "usernameLower", "bio", "avatar",
    "coverUrl", "banner", "techStack", "links", "projects", "openToCollab",
    "lookingForCofounder", "devLevel", "updatedAt", "lastLoginAt", "lastActiveAt",
    "onboardingDone", "provider", "fcmToken", "preferences",
)

private val EDITABLE_PREFERENCE_KEYS = setOf("showOnline", "allowDMs", "publicProfile", "emailNotifs")
private val ADMIN_FLAG_FIELDS = setOf("verified", "moderator", "banned")

class UserRepository(
    private val db: FirebaseFirestore,
    private val social: SocialApi,
    private val admin: AdminApi,
) {
    private val users get() = db.collection("users")

    fun watchProfile(uid: String): Flow<AppUser?> =
        users.document(uid).snapshotFlow().let { flow ->
            kotlinx.coroutines.flow.flow {
                flow.collect { snap ->
                    emit(if (snap.exists()) AppUser.fromMap(snap.toMapWithId()) else null)
                }
            }
        }.catch { emit(null) }

    fun watchUsers(max: Int = 200): Flow<List<AppUser>> = kotlinx.coroutines.flow.flow {
        users.limit(max.toLong()).snapshotsFlow().collect { snap ->
            emit(snap.documents.map { AppUser.fromMap(it.toMapWithId()) })
        }
    }.catch { emit(emptyList()) }

    suspend fun fetchByUsername(username: String): AppUser? {
        val clean = username.trim()
        val lower = users.whereEqualTo("usernameLower", clean.lowercase()).limit(1).get().await()
        val doc = lower.documents.firstOrNull()
        if (doc != null) return AppUser.fromMap(doc.toMapWithId())
        val legacy = users.whereEqualTo("username", clean).limit(1).get().await()
        return legacy.documents.firstOrNull()?.let { AppUser.fromMap(it.toMapWithId()) }
    }

    suspend fun fetchByUid(uid: String): AppUser? {
        val doc = users.document(uid).get().await()
        return if (doc.exists()) AppUser.fromMap(doc.toMapWithId()) else null
    }

    suspend fun updateProfile(uid: String, fields: Map<String, Any?>) {
        val clean = LinkedHashMap<String, Any?>()
        for ((key, value) in fields) {
            if (key == "preferences") {
                if (value is Map<*, *>) clean["preferences"] = value
                continue
            }
            if (key !in EDITABLE_PROFILE_FIELDS) continue
            clean[key] = value
        }
        if (clean.isEmpty()) return
        if (clean.containsKey("displayName") && !clean.containsKey("displayNameLower")) {
            clean["displayNameLower"] = clean["displayName"]?.toString()?.trim()?.lowercase() ?: ""
        }
        if (clean.containsKey("username") && !clean.containsKey("usernameLower")) {
            clean["usernameLower"] = clean["username"]?.toString()?.trim()?.lowercase() ?: ""
        }
        clean["updatedAt"] = FieldValue.serverTimestamp()
        users.document(uid).update(clean).await()
    }

    suspend fun setPreference(uid: String, key: String, value: Boolean) {
        if (key !in EDITABLE_PREFERENCE_KEYS) throw IllegalArgumentException("Unsupported preference")
        val ref = users.document(uid)
        db.runTransaction { tx ->
            val snap = tx.get(ref)
            val data = snap.data ?: emptyMap()
            val current = LinkedHashMap<String, Any?>()
            (data["preferences"] as? Map<*, *>)?.forEach { (k, v) -> if (k is String) current[k] = v }
            current[key] = value
            tx.update(ref, mapOf("preferences" to current, "updatedAt" to FieldValue.serverTimestamp()))
            null
        }.await()
    }

    suspend fun touchPresence(uid: String) = updateProfile(uid, mapOf("lastActiveAt" to FieldValue.serverTimestamp()))
    suspend fun markOnboardingDone(uid: String) = updateProfile(uid, mapOf("onboardingDone" to true))

    suspend fun adminSetFlag(uid: String, field: String, value: Boolean, reason: String? = null) {
        if (field !in ADMIN_FLAG_FIELDS) throw IllegalArgumentException("Unsupported admin flag")
        admin.setUserFlag(uid, field, value, reason)
    }

    suspend fun adminAdjustCredits(uid: String, delta: Int, reason: String? = null) =
        admin.changeCredits(uid, delta, reason)

    suspend fun adminSetCredits(uid: String, value: Int, reason: String? = null) =
        admin.setCredits(uid, value, reason)

    suspend fun followingUids(uid: String): List<String> = try {
        users.document(uid).collection("following").get().await().documents.map { it.id }
    } catch (_: Exception) { emptyList() }

    suspend fun followerUids(uid: String): List<String> = try {
        db.collectionGroup("following").whereEqualTo("uid", uid).get().await().documents
            .mapNotNull { it.reference.parent.parent?.id }
    } catch (_: Exception) { emptyList() }

    suspend fun usersByUids(uids: List<String>): List<AppUser> {
        val out = ArrayList<AppUser>()
        for (uid in uids) fetchByUid(uid)?.let { out.add(it) }
        return out
    }

    suspend fun setFollow(targetUid: String, following: Boolean): SocialFollowResult =
        social.follow(targetUid, following)

    fun watchMyFollowing(uid: String): Flow<Set<String>> = kotlinx.coroutines.flow.flow {
        users.document(uid).collection("following").snapshotsFlow().collect { snap ->
            emit(snap.documents.map { it.id }.toSet())
        }
    }.catch { emit(emptySet()) }

    suspend fun setSave(uid: String, postId: String, saved: Boolean) {
        val ref = users.document(uid).collection("saves").document(postId)
        if (saved) ref.set(mapOf("postId" to postId, "createdAt" to FieldValue.serverTimestamp())).await()
        else ref.delete().await()
    }

    fun watchMySaves(uid: String): Flow<Set<String>> = kotlinx.coroutines.flow.flow {
        users.document(uid).collection("saves").snapshotsFlow().collect { snap ->
            emit(snap.documents.map { it.id }.toSet())
        }
    }.catch { emit(emptySet()) }
}
