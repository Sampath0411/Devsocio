package com.devsocio.devsocio.data

import android.content.Context
import androidx.credentials.CredentialManager
import androidx.credentials.CustomCredential
import androidx.credentials.GetCredentialRequest
import androidx.credentials.exceptions.GetCredentialCancellationException
import androidx.credentials.exceptions.GetCredentialException
import com.devsocio.devsocio.core.AuthValidationException
import com.devsocio.devsocio.core.Constants
import com.devsocio.devsocio.core.Env
import com.devsocio.devsocio.core.defaultUsernameFor
import com.devsocio.devsocio.core.dicebearAvatar
import com.devsocio.devsocio.core.normalizeReferredBy
import com.devsocio.devsocio.core.validateDisplayName
import com.devsocio.devsocio.core.validateUsername
import com.google.android.libraries.identity.googleid.GetGoogleIdOption
import com.google.android.libraries.identity.googleid.GoogleIdTokenCredential
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.FirebaseAuthException
import com.google.firebase.auth.GoogleAuthProvider
import com.google.firebase.auth.UserProfileChangeRequest
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.SetOptions
import kotlinx.coroutines.tasks.await

/** Mirrors Flutter AuthRepository (web-compatible default profile + whitelists). */
class AuthRepository(
    private val context: Context,
    private val auth: FirebaseAuth,
    private val db: FirebaseFirestore,
) {
    val currentUser get() = auth.currentUser

    private fun providerOf(user: com.google.firebase.auth.FirebaseUser): String {
        val id = user.providerData.firstOrNull()?.providerId ?: ""
        return when {
            id.contains("google") -> "google"
            id.contains("github") -> "github"
            else -> "email"
        }
    }

    private fun defaultProfile(user: com.google.firebase.auth.FirebaseUser, extra: Map<String, Any?>): Map<String, Any?> {
        val email = (user.email ?: "").lowercase()
        val base = defaultUsernameFor(user.email, user.uid)
        val username = ((extra["username"] as? String) ?: base).trim()
        val rawDisplay = ((extra["displayName"] as? String) ?: user.displayName ?: base).trim()
        val displayName = when {
            rawDisplay.length > 80 -> rawDisplay.substring(0, 80)
            rawDisplay.isEmpty() -> base
            else -> rawDisplay
        }
        val rawBio = (extra["bio"] as? String) ?: "New on DevSocio - building things in public."
        val bio = rawBio.take(500)
        val isOwner = user.uid == Constants.OWNER_UID
        val map = LinkedHashMap<String, Any?>()
        map["uid"] = user.uid
        map["username"] = username
        map["usernameLower"] = username.lowercase()
        map["displayName"] = displayName
        map["displayNameLower"] = displayName.lowercase()
        map["email"] = email
        map["avatar"] = user.photoUrl?.toString() ?: dicebearAvatar(username)
        map["bio"] = bio
        map["coverUrl"] = ""
        map["banner"] = ""
        map["devLevel"] = extra["devLevel"] ?: "Builder"
        map["techStack"] = extra["techStack"] ?: listOf("React")
        map["provider"] = providerOf(user)
        map["referredBy"] = normalizeReferredBy(extra["referredBy"] as? String)
        map["credits"] = 100
        map["followersCount"] = 0
        map["followingCount"] = 0
        map["postsCount"] = 0
        map["openToCollab"] = true
        map["lookingForCofounder"] = false
        map["links"] = emptyMap<String, Any?>()
        map["projects"] = emptyList<Any?>()
        map["verified"] = isOwner
        map["founder"] = isOwner
        if (isOwner) map["moderator"] = true
        map["topDev"] = false
        map["premiumTheme"] = null
        map["banned"] = false
        map["onboardingDone"] = false
        map["createdAt"] = FieldValue.serverTimestamp()
        return map
    }

    suspend fun assertUsernameAvailable(username: String) {
        val snap = db.collection("users")
            .whereEqualTo("usernameLower", username.trim().lowercase())
            .limit(1).get().await()
        if (!snap.isEmpty) throw AuthValidationException("That username is already taken.")
    }

    /** Create profile if absent; stamp last login. Returns true when newly created. */
    suspend fun ensureProfile(user: com.google.firebase.auth.FirebaseUser, extra: Map<String, Any?> = emptyMap()): Boolean {
        val ref = db.collection("users").document(user.uid)
        val snap = ref.get().await()
        if (!snap.exists()) {
            ref.set(defaultProfile(user, extra)).await()
            return true
        }
        val patch = HashMap<String, Any?>()
        patch["lastLoginAt"] = FieldValue.serverTimestamp()
        if (snap.data?.get("provider") == null) patch["provider"] = providerOf(user)
        if (user.uid == Constants.OWNER_UID) {
            patch["verified"] = true
            patch["founder"] = true
            patch["moderator"] = true
            patch["banned"] = false
        }
        ref.update(patch).await()
        return false
    }

    suspend fun emailSignup(
        email: String,
        password: String,
        username: String,
        displayName: String,
        devLevel: String,
        techStack: List<String>,
        referredBy: String?,
    ): com.google.firebase.auth.FirebaseUser {
        val cleanUsername = username.trim()
        val cleanDisplay = displayName.trim()
        validateUsername(cleanUsername)?.let { throw AuthValidationException(it) }
        validateDisplayName(cleanDisplay)?.let { throw AuthValidationException(it) }
        if (password.length < 8) throw AuthValidationException("Password must be at least 8 characters.")
        try {
            assertUsernameAvailable(cleanUsername)
        } catch (e: AuthValidationException) {
            throw e
        } catch (_: Exception) {
            // Network/rules error: continue; duplicate checks still apply server-side.
        }
        val cred = auth.createUserWithEmailAndPassword(email.trim(), password).await()
        val user = cred.user ?: throw AuthValidationException("Could not create your account. Please try again.")
        try {
            user.updateProfile(UserProfileChangeRequest.Builder().setDisplayName(cleanDisplay).build()).await()
            ensureProfile(
                user,
                mapOf(
                    "username" to cleanUsername,
                    "displayName" to cleanDisplay,
                    "devLevel" to devLevel,
                    "techStack" to techStack,
                    "referredBy" to normalizeReferredBy(referredBy),
                ),
            )
        } catch (e: Exception) {
            try {
                user.delete().await()
            } catch (_: Exception) {
                try { auth.signOut() } catch (_: Exception) {}
            }
            if (e is com.google.firebase.firestore.FirebaseFirestoreException && e.message?.lowercase()?.contains("permission") == true) {
                throw AuthValidationException("Could not create your profile. Please try again.")
            }
            throw e
        }
        return user
    }

    suspend fun emailLogin(email: String, password: String): com.google.firebase.auth.FirebaseUser {
        val cred = auth.signInWithEmailAndPassword(email.trim(), password).await()
        val user = cred.user ?: throw AuthValidationException("Sign in failed. Please try again.")
        ensureProfile(user)
        return user
    }

    suspend fun googleLogin(extra: Map<String, Any?>? = null): com.google.firebase.auth.FirebaseUser {
        val manager = CredentialManager.create(context)
        val option = GetGoogleIdOption.Builder()
            .setServerClientId(Env.googleWebClientId)
            .setFilterByAuthorizedAccounts(false)
            .setAutoSelectEnabled(false)
            .build()
        val request = GetCredentialRequest.Builder().addCredentialOption(option).build()
        val response = try {
            manager.getCredential(context, request)
        } catch (_: GetCredentialCancellationException) {
            throw AuthValidationException("Sign-in was cancelled.")
        } catch (_: GetCredentialException) {
            throw AuthValidationException("Google sign-in failed. Please try again.")
        }
        val credential = response.credential
        val idToken = when {
            credential is CustomCredential && credential.type == GoogleIdTokenCredential.TYPE_GOOGLE_ID_TOKEN_CREDENTIAL -> {
                try {
                    GoogleIdTokenCredential.createFrom(credential.data).idToken
                } catch (_: Exception) {
                    throw AuthValidationException("Google sign-in failed. Please try again.")
                }
            }
            else -> throw AuthValidationException("Google sign-in failed. Please try again.")
        }
        val firebaseCred = GoogleAuthProvider.getCredential(idToken, null)
        val cred = auth.signInWithCredential(firebaseCred).await()
        val user = cred.user ?: throw AuthValidationException("Sign in failed. Please try again.")
        ensureProfile(user, extra ?: emptyMap())
        return user
    }

    suspend fun resetPassword(email: String) {
        auth.sendPasswordResetEmail(email.trim()).await()
    }

    suspend fun logout() {
        try { auth.signOut() } catch (_: Exception) {}
    }
}

/** Friendly auth error mapper shared by login/signup screens. */
fun authErrorMessageFor(error: Throwable): String {
    if (error is AuthValidationException) return error.message
    if (error is FirebaseAuthException) {
        val friendly = com.devsocio.devsocio.core.authErrorMessage(error.errorCode, error.message)
        return friendly
    }
    if (error is com.google.firebase.firestore.FirebaseFirestoreException) {
        return error.message?.takeIf { it.isNotBlank() && !it.startsWith("{") } ?: "Something went wrong. Please try again."
    }
    val msg = error.message?.trim().orEmpty()
    return if (msg.isNotEmpty() && !msg.startsWith("java.") && !msg.startsWith("kotlin.") && !msg.startsWith("{")) msg
    else "Something went wrong. Please try again."
}
