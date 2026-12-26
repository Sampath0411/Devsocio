package com.devsocio.devsocio

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.devsocio.devsocio.core.AppLockState
import com.devsocio.devsocio.core.AppNotification
import com.devsocio.devsocio.core.AppUser
import com.devsocio.devsocio.core.Conversation
import com.devsocio.devsocio.core.CreditTx
import com.devsocio.devsocio.core.Idea
import com.devsocio.devsocio.core.Post
import com.devsocio.devsocio.core.Story
import com.google.firebase.auth.FirebaseUser
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.tasks.await

/**
 * Activity-scoped state holder. Streams are wired once per signed-in user and
 * exposed as StateFlows; screens call repositories directly for one-off actions.
 */
class AppViewModel(application: Application) : AndroidViewModel(application) {
    private val app: DevSocioApp get() = getApplication()
    val container get() = app.container
    val prefs get() = container.prefs

    val themeMode: StateFlow<String> = prefs.themeMode
    val lock: StateFlow<AppLockState> = prefs.lock

    private val _authUser = MutableStateFlow(container.auth.currentUser)
    val authUser: StateFlow<FirebaseUser?> = _authUser.asStateFlow()

    private val _profile = MutableStateFlow<AppUser?>(null)
    val profile: StateFlow<AppUser?> = _profile.asStateFlow()

    private val _profileLoaded = MutableStateFlow(false)
    val profileLoaded: StateFlow<Boolean> = _profileLoaded.asStateFlow()

    private val _adminClaim = MutableStateFlow(false)
    val adminClaim: StateFlow<Boolean> = _adminClaim.asStateFlow()
    private val _adminChecked = MutableStateFlow(false)
    val adminChecked: StateFlow<Boolean> = _adminChecked.asStateFlow()

    private val _users = MutableStateFlow<List<AppUser>>(emptyList())
    val users: StateFlow<List<AppUser>> = _users.asStateFlow()

    private val _feed = MutableStateFlow<List<Post>>(emptyList())
    val feed: StateFlow<List<Post>> = _feed.asStateFlow()

    private val _ideas = MutableStateFlow<List<Idea>>(emptyList())
    val ideas: StateFlow<List<Idea>> = _ideas.asStateFlow()

    private val _stories = MutableStateFlow<List<Story>>(emptyList())
    val stories: StateFlow<List<Story>> = _stories.asStateFlow()

    private val _notifications = MutableStateFlow<List<AppNotification>>(emptyList())
    val notifications: StateFlow<List<AppNotification>> = _notifications.asStateFlow()

    private val _unreadCount = MutableStateFlow(0)
    val unreadCount: StateFlow<Int> = _unreadCount.asStateFlow()

    private val _myFollowing = MutableStateFlow<Set<String>>(emptySet())
    val myFollowing: StateFlow<Set<String>> = _myFollowing.asStateFlow()

    private val _mySaves = MutableStateFlow<Set<String>>(emptySet())
    val mySaves: StateFlow<Set<String>> = _mySaves.asStateFlow()

    private val _myLikes = MutableStateFlow<Set<String>>(emptySet())
    val myLikes: StateFlow<Set<String>> = _myLikes.asStateFlow()

    private val _myCommentLikes = MutableStateFlow<Set<String>>(emptySet())
    val myCommentLikes: StateFlow<Set<String>> = _myCommentLikes.asStateFlow()

    private val _creditLog = MutableStateFlow<List<CreditTx>>(emptyList())
    val creditLog: StateFlow<List<CreditTx>> = _creditLog.asStateFlow()

    private val _conversations = MutableStateFlow<List<Conversation>>(emptyList())
    val conversations: StateFlow<List<Conversation>> = _conversations.asStateFlow()

    private val _changelogVisible = MutableStateFlow(false)
    val changelogVisible: StateFlow<Boolean> = _changelogVisible.asStateFlow()

    private var userJobs: Job? = null
    private var presenceJob: Job? = null
    private var changelogEvaluated = false

    private val authListener = com.google.firebase.auth.FirebaseAuth.AuthStateListener { auth ->
        val user = auth.currentUser
        if (user?.uid != _authUser.value?.uid) onUserChanged(user)
    }

    init {
        container.auth.addAuthStateListener(authListener)
        onUserChanged(container.auth.currentUser)
    }

    private fun onUserChanged(user: FirebaseUser?) {
        _authUser.value = user
        userJobs?.cancel()
        presenceJob?.cancel()
        changelogEvaluated = false
        _profile.value = null
        _profileLoaded.value = false
        _adminClaim.value = false
        _adminChecked.value = false
        _users.value = emptyList()
        _feed.value = emptyList()
        _ideas.value = emptyList()
        _stories.value = emptyList()
        _notifications.value = emptyList()
        _unreadCount.value = 0
        _myFollowing.value = emptySet()
        _mySaves.value = emptySet()
        _myLikes.value = emptySet()
        _myCommentLikes.value = emptySet()
        _creditLog.value = emptyList()
        _conversations.value = emptyList()
        _changelogVisible.value = false
        if (user == null) return
        val uid = user.uid
        val c = container
        userJobs = viewModelScope.launch {
            launch {
                c.userRepository.watchProfile(uid).collect { p ->
                    _profile.value = p
                    _profileLoaded.value = true
                    if (p != null && !changelogEvaluated) {
                        changelogEvaluated = true
                        if (prefs.shouldShowChangelog(BuildConfig.VERSION_CODE)) _changelogVisible.value = true
                    }
                }
            }
            launch { c.userRepository.watchUsers().collect { _users.value = it } }
            launch { c.postRepository.watchFeed().collect { _feed.value = it } }
            launch { c.socialRepository.watchIdeas().collect { _ideas.value = it } }
            launch { c.socialRepository.watchStories().collect { _stories.value = it } }
            launch { c.socialRepository.watchNotifications(uid).collect { _notifications.value = it } }
            launch { c.socialRepository.watchUnreadCount(uid).collect { _unreadCount.value = it } }
            launch { c.userRepository.watchMyFollowing(uid).collect { _myFollowing.value = it } }
            launch { c.userRepository.watchMySaves(uid).collect { _mySaves.value = it } }
            launch { c.postRepository.watchMyLikes(uid).collect { _myLikes.value = it } }
            launch { c.postRepository.watchMyCommentLikes(uid).collect { _myCommentLikes.value = it } }
            launch { c.socialRepository.watchCreditLog(uid).collect { _creditLog.value = it } }
            launch { c.messageRepository.watchConversations(uid).collect { _conversations.value = it } }
            launch { refreshAdminClaimInternal() }
        }
        presenceJob = viewModelScope.launch {
            while (isActive) {
                try { c.userRepository.touchPresence(uid) } catch (_: Exception) {}
                delay(60_000)
            }
        }
    }

    fun refreshAdminClaim() {
        viewModelScope.launch { refreshAdminClaimInternal() }
    }

    private suspend fun refreshAdminClaimInternal() {
        val user = container.auth.currentUser ?: run {
            _adminClaim.value = false
            _adminChecked.value = true
            return
        }
        var claims: org.json.JSONObject? = null
        try {
            claims = claimsFromJwt(user.getIdToken(true).await().token)
        } catch (_: Exception) {
            try { claims = claimsFromJwt(user.getIdToken(false).await().token) } catch (_: Exception) {}
        }
        // Admin access comes ONLY from the ID token's `admin` custom claim.
        _adminClaim.value = claims?.optBoolean("admin", false) == true
        _adminChecked.value = true
    }

    private fun claimsFromJwt(token: String?): org.json.JSONObject? {
        if (token.isNullOrBlank()) return null
        return try {
            val parts = token.split(".")
            if (parts.size < 2) return null
            val payload = android.util.Base64.decode(
                parts[1],
                android.util.Base64.URL_SAFE or android.util.Base64.NO_PADDING or android.util.Base64.NO_WRAP,
            )
            org.json.JSONObject(String(payload, Charsets.UTF_8))
        } catch (_: Exception) {
            null
        }
    }

    fun dismissChangelog() {
        _changelogVisible.value = false
        prefs.setLastSeenBuild(BuildConfig.VERSION_CODE)
    }

    fun openChangelog() {
        _changelogVisible.value = true
    }

    override fun onCleared() {
        container.auth.removeAuthStateListener(authListener)
        super.onCleared()
    }
}
