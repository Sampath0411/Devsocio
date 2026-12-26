import { create } from 'zustand'
import {
  updateProfileDoc,
  setPostLike,
  setPostSave,
  setFollow,
  pushNotification,
} from '../lib/db'
import { spendCreditsRemote } from '../lib/credits'
import { errMessage } from '../lib/api'

// Fields the client is allowed to write to its own users/{uid} document.
// Must stay in sync with firestore.rules (privileged flags, credits and
// counters are intentionally absent — only server code writes those).
const PROFILE_WRITABLE = [
  'displayName', 'displayNameLower', 'bio', 'avatar', 'photoURL',
  'coverUrl', 'banner', 'techStack', 'links', 'projects', 'openToCollab',
  'lookingForCofounder', 'devLevel', 'username', 'usernameLower',
  'preferences', 'onboardingDone', 'fcmToken',
]

function pickWritable(fields) {
  const out = {}
  for (const key of PROFILE_WRITABLE) {
    if (fields && fields[key] !== undefined) out[key] = fields[key]
  }
  // Keep lowercase index fields consistent with their display fields.
  if (out.displayName !== undefined) {
    out.displayName = String(out.displayName).slice(0, 80)
    out.displayNameLower = out.displayName.toLowerCase()
  }
  if (out.username !== undefined) {
    out.username = String(out.username).slice(0, 32)
    out.usernameLower = out.username.toLowerCase()
  }
  if (out.bio !== undefined) out.bio = String(out.bio).slice(0, 500)
  if (out.avatar !== undefined) out.avatar = String(out.avatar || '').slice(0, 600)
  if (out.coverUrl !== undefined) out.coverUrl = String(out.coverUrl || '').slice(0, 600)
  if (out.banner !== undefined) out.banner = String(out.banner || '').slice(0, 600)
  if (out.techStack !== undefined) out.techStack = Array.isArray(out.techStack) ? out.techStack.slice(0, 20) : []
  if (out.links !== undefined) out.links = out.links && typeof out.links === 'object' ? out.links : {}
  if (out.projects !== undefined) out.projects = Array.isArray(out.projects) ? out.projects.slice(0, 100) : []
  return out
}

// Global state. Auth/profile/credits AND the social graph (likes/saves/follows)
// are backed by Firebase and kept in sync in real time via onAuthStateChanged +
// Firestore onSnapshot (wired up in App). The likes/saves/following maps are
// hydrated from per-user subscriptions; toggles write through optimistically.
export const useStore = create((set, get) => ({
  // ---- auth (driven by Firebase) ----
  authReady: false, // true once the first onAuthStateChanged has fired
  firebaseUser: null, // raw Firebase user
  user: null, // Firestore profile doc (users/{uid})
  isAdmin: false, // derived from the `admin: true` ID-token custom claim
  adminResolved: false, // true once the claim check for the current user completed
  postsLoaded: false, // true after the first feed snapshot (or error) arrives

  setAuthReady: (v) => set({ authReady: v }),
  setFirebaseUser: (u) => set({ firebaseUser: u }),
  setIsAdmin: (v) => set({ isAdmin: !!v }),
  setAdminResolved: (v) => set({ adminResolved: !!v }),
  setPostsLoaded: (v) => set({ postsLoaded: !!v }),
  setProfile: (p) => set({ user: p }),
  clearAuth: () => set({
    firebaseUser: null,
    user: null,
    isAdmin: false,
    adminResolved: false,
    postsLoaded: false,
    posts: [],
    users: [],
    likes: {},
    saved: {},
    following: {},
    _pendingLikes: {},
    _pendingFollows: {},
    _lastError: null,
  }),

  // ---- credits (PRD 5) — all writes go through /api/credits ----
  // The server uses the Admin SDK to atomically update Firestore and enforces
  // business rules (once-per-day daily bonus, balance check on spends, reward
  // effects). The profile onSnapshot subscription in App.jsx propagates the
  // authoritative balance back to this store automatically.
  addCredits: async (_amount) => { /* no-op: credits are server-authoritative */ },
  // Returns the server result object: { ok:true, credits, ...effect } or
  // { ok:false, code, message } (e.g. code 'insufficient_funds').
  spendCredits: async (spendKey, targetId, extra) => {
    try {
      return await spendCreditsRemote(spendKey, targetId, extra)
    } catch (err) {
      return { ok: false, code: err?.code || 'request_failed', message: errMessage(err, 'Could not redeem reward') }
    }
  },

  // Optimistically patch the profile, persist the whitelisted fields, and roll
  // back only the changed keys if the write fails. Returns true on success.
  saveProfileFields: async (fields) => {
    const clean = pickWritable(fields)
    if (!Object.keys(clean).length) return true
    const u = get().firebaseUser
    if (!u) {
      set({ _lastError: { kind: 'profile', message: 'Not signed in' } })
      return false
    }
    const prev = get().user
    set((s) => (s.user ? { user: { ...s.user, ...clean } } : {}))
    try {
      await updateProfileDoc(u.uid, clean)
      return true
    } catch (err) {
      // Roll back only the keys we touched, preserving any newer snapshot data.
      const keys = Object.keys(clean)
      set((s) => {
        if (!s.user) return {}
        const next = { ...s.user }
        for (const k of keys) {
          if (prev && Object.prototype.hasOwnProperty.call(prev, k)) next[k] = prev[k]
          else delete next[k]
        }
        return { user: next }
      })
      set({
        _lastError: {
          kind: 'profile',
          message: `Could not save profile changes: ${errMessage(err, 'permission denied')}`,
        },
      })
      return false
    }
  },

  // ---- feed (real-time from Firestore) ----
  posts: [],
  setPosts: (posts) => set({ posts }),
  addPostLocal: (post) => set((s) => ({ posts: [post, ...s.posts] })),

  // ---- directory of users (real-time from Firestore) ----
  users: [],
  setUsers: (users) => set({ users }),

  // ---- social graph (hydrated from Firestore subscriptions) ----
  likes: {}, // postId -> bool
  saved: {}, // postId -> bool
  following: {}, // uid -> bool
  setLikes: (likes) => set({ likes }),
  setSaved: (saved) => set({ saved }),
  setFollowing: (following) => set({ following }),

  // Like a post — optimistic flip, write-through, notify the author.
  // Debounced via a pending map to prevent race conditions on rapid double-clicks.
  _pendingLikes: {},
  toggleLike: (postId, authorUid) => {
    const u = get().firebaseUser
    if (!u) return
    if (get()._pendingLikes[postId]) return
    set((s) => ({ _pendingLikes: { ...s._pendingLikes, [postId]: true } }))
    const next = !get().likes[postId]
    set((s) => ({
      likes: { ...s.likes, [postId]: next },
    }))
    setPostLike(postId, u.uid, next)
      .then(() => {
        // Only send the notification AFTER the like is confirmed.
        if (next && authorUid && authorUid !== u.uid) {
          pushNotification(authorUid, {
            type: 'like',
            actorUid: u.uid,
            actor: minimalActor(get().user),
            text: 'liked your post',
            postId,
          }).catch(() => { /* notification is best-effort */ })
        }
      })
      .catch(() => {
        set((s) => ({ likes: { ...s.likes, [postId]: !next } }))
        set({ _lastError: { kind: 'like', message: 'Could not update like — try again' } })
      })
      .finally(() => {
        const p = { ...get()._pendingLikes }
        delete p[postId]
        set({ _pendingLikes: p })
      })
  },

  toggleSave: (postId) => {
    const u = get().firebaseUser
    if (!u) return
    const next = !get().saved[postId]
    set((s) => ({ saved: { ...s.saved, [postId]: next } }))
    setPostSave(u.uid, postId, next).catch(() => {
      set((s) => ({ saved: { ...s.saved, [postId]: !next } }))
      set({ _lastError: { kind: 'save', message: 'Could not update save — try again' } })
    })
  },

  _pendingFollows: {},
  toggleFollow: (uid) => {
    const u = get().firebaseUser
    if (!u) return
    if (uid === u.uid) return
    if (get()._pendingFollows[uid]) return
    set((s) => ({ _pendingFollows: { ...s._pendingFollows, [uid]: true } }))
    const next = !get().following[uid]
    set((s) => ({ following: { ...s.following, [uid]: next } }))
    setFollow(u.uid, uid, next)
      .then(() => {
        // Only notify after the follow is confirmed.
        if (next) {
          pushNotification(uid, {
            type: 'follow',
            actorUid: u.uid,
            actor: minimalActor(get().user),
            text: 'started following you',
          }).catch(() => { /* best-effort */ })
        }
      })
      .catch((err) => {
        set((s) => ({ following: { ...s.following, [uid]: !next } }))
        set({ _lastError: { kind: 'follow', message: errMessage(err, 'Could not update follow — try again') } })
      })
      .finally(() => {
        const p = { ...get()._pendingFollows }
        delete p[uid]
        set({ _pendingFollows: p })
      })
  },

  // ---- transient error channel ----
  // Components subscribe to this and surface a toast; App.jsx clears it after
  // showing. Decouples the store from the React toast context.
  _lastError: null,
  setLastError: (err) => set({ _lastError: err }),
  clearLastError: () => set({ _lastError: null }),
}))

// Trim a profile to the fields a notification needs to render an avatar + link.
function minimalActor(user) {
  if (!user) return null
  return {
    uid: user.uid,
    username: user.username,
    displayName: user.displayName,
    avatar: user.avatar,
  }
}
