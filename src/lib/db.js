// Firestore data layer: real-time profiles, credits, posts, social graph,
// comments, ideas, notifications and DMs. All reads return live data only —
// empty when a collection has no documents (no demo/mock fallback).
import {
  doc,
  getDoc,
  getDocs,
  setDoc,
  deleteDoc,
  onSnapshot,
  updateDoc,
  increment,
  collection,
  collectionGroup,
  addDoc,
  query,
  where,
  orderBy,
  limit,
  serverTimestamp,
  writeBatch,
  arrayUnion,
  runTransaction,
} from 'firebase/firestore'
import { db, auth } from '../firebase'
import { parseApiError } from './api'
import { checkContent } from './filter'
import {
  investIdeaRemote,
  acceptCollabRemote,
  syncPostsCountRemote,
} from './credits'

// ----------------------------------------------------------------------------
// Profiles & credits
// ----------------------------------------------------------------------------

// Live subscription to a user's profile doc (PRD §8.3 users collection).
// Emits `null` for missing docs so subscribers can distinguish "not loaded yet"
// from "user has no profile" and don't hang on first paint.
export function subscribeProfile(uid, onData, onError) {
  return onSnapshot(
    doc(db, 'users', uid),
    (snap) => onData(snap.exists() ? snap.data() : null),
    (err) => onError?.(err),
  )
}

// Credits and admin flag functions have been removed from client exports for security.
// These operations MUST go through the server-side API:
// - Credits: /api/credits (server-authoritative, uses Firebase Admin SDK)
// - User flags: /api/admin/setFlag (admin-only endpoint with email verification)
//
// The server-side equivalents are in:
// - functions/index.js (credits endpoint)
// - api/agent.js (admin actions via Copilot)

export async function updateProfileDoc(uid, fields) {
  await updateDoc(doc(db, 'users', uid), fields)
}

// ----------------------------------------------------------------------------
// Presence (PRD §3.7 "Online indicator"). A lightweight heartbeat stamps
// lastActiveAt on the user doc; a profile counts as online if seen recently.
// ----------------------------------------------------------------------------
const ONLINE_WINDOW_MS = 2 * 60 * 1000 // 2 minutes

export async function touchPresence(uid) {
  if (!uid) return
  await updateDoc(doc(db, 'users', uid), { lastActiveAt: serverTimestamp() }).catch(() => {})
}

export function isOnline(user) {
  const ts = user?.lastActiveAt
  if (!ts) return false
  const ms = ts.toMillis ? ts.toMillis() : (ts.seconds ? ts.seconds * 1000 : 0)
  return Date.now() - ms < ONLINE_WINDOW_MS
}

// One-shot fetch of a profile by username (used by /profile/:username).
export async function fetchProfileByUsername(username) {
  const q = query(collection(db, 'users'), where('username', '==', username), limit(1))
  const snap = await getDocs(q)
  return snap.empty ? null : snap.docs[0].data()
}

// Resolve a user to their uid from a uid, username, display name or email.
// Used by the Admin Copilot so an approved action never writes to a wrong/
// non-existent doc when the model passes a name instead of a real uid.
// All four indexed lookups run in parallel; the first match wins.
export async function findUserUid(idOrName) {
  const key = (idOrName || '').toString().trim()
  if (!key) return null
  const lower = key.toLowerCase()

  // 1) Direct uid lookup. Run in parallel with the indexed queries below.
  const [direct, byUsername, byEmail, byDisplay] = await Promise.all([
    getDoc(doc(db, 'users', key)).catch(() => null),
    fetchProfileByUsername(key).catch(() => null),
    getDocs(query(collection(db, 'users'), where('email', '==', lower), limit(1))).catch(() => null),
    getDocs(query(collection(db, 'users'), where('displayNameLower', '==', lower), limit(1))).catch(() => null),
  ])

  if (direct && direct.exists()) return key
  if (byUsername?.uid) return byUsername.uid
  if (byEmail && !byEmail.empty) return byEmail.docs[0].id
  if (byDisplay && !byDisplay.empty) return byDisplay.docs[0].id

  // 5) Fall back to usernameLower (requires composite index).
  const usernameLowerSnap = await getDocs(query(collection(db, 'users'), where('usernameLower', '==', lower), limit(1))).catch(() => null)
  if (usernameLowerSnap && !usernameLowerSnap.empty) return usernameLowerSnap.docs[0].id
  return null
}

// Live list of users (Explore, Suggested, Leaderboard, Admin). Returns REAL
// users only — no mock fallback — so search and Admin reflect actual accounts.
export function subscribeUsers(onData, max = 200) {
  try {
    return onSnapshot(
      query(collection(db, 'users'), limit(max)),
      (snap) => onData(snap.docs.map((d) => d.data())),
      () => onData([]),
    )
  } catch {
    onData([])
    return () => {}
  }
}

// ----------------------------------------------------------------------------
// Posts & feed
// ----------------------------------------------------------------------------

// Live feed — real posts only, newest first.
export function subscribePosts(onData) {
  try {
    const q = query(collection(db, 'posts'), orderBy('createdAt', 'desc'), limit(50))
    return onSnapshot(
      q,
      (snap) => onData(snap.docs.map((d) => ({ postId: d.id, ...d.data() }))),
      () => onData([]),
    )
  } catch {
    onData([])
    return () => {}
  }
}

// Live posts by one author (Profile → Posts tab). Uses the composite index
// posts(authorUid ASC, createdAt DESC) so older posts aren't hidden by the
// global 50-post feed window.
export function subscribeUserPosts(uid, onData, max = 50) {
  if (!uid) return () => {}
  try {
    const q = query(
      collection(db, 'posts'),
      where('authorUid', '==', uid),
      orderBy('createdAt', 'desc'),
      limit(max),
    )
    return onSnapshot(
      q,
      (snap) => onData(snap.docs.map((d) => ({ postId: d.id, ...d.data() }))),
      () => onData([]),
    )
  } catch {
    onData([])
    return () => {}
  }
}

// Build the searchTokens array (server- and client- side) so posts can be
// found by /api/search. Lower-cased, deduped, alphanumeric, 2+ chars.
export function buildSearchTokens(text = '') {
  if (!text) return []
  const matches = String(text).toLowerCase().match(/[a-z0-9_]{2,}/g) || []
  return [...new Set(matches)].slice(0, 20)
}

export async function createPost(post) {
  const searchTokens = buildSearchTokens(
    [post.content, post.code, (post.hashtags || []).join(' '), (post.tags || []).join(' '), post.type]
      .filter(Boolean)
      .join(' '),
  )
  // Counters must be 0 on create (enforced by rules); strip undefined values
  // because Firestore rejects undefined field values.
  const data = {
    ...post,
    imageUrl: post.imageUrl || null,
    hashtags: Array.isArray(post.hashtags) ? post.hashtags : [],
    likes: 0,
    commentsCount: 0,
    searchTokens,
    createdAt: serverTimestamp(),
  }
  if (!data.aiAnalysis) data.aiAnalysis = null
  Object.keys(data).forEach((k) => { if (data[k] === undefined) delete data[k] })
  const ref = await addDoc(collection(db, 'posts'), data)
  // Denormalised post count on the author's profile is server-maintained
  // (clients cannot write postsCount directly anymore).
  if (post.authorUid) syncPostsCountRemote().catch(() => {})
  return ref.id
}

// Parse #hashtags out of free text → unique, lower-cased, with leading '#'
// (PRD §8.2.1 "adds hashtags"; powers Explore/Trending).
export function parseHashtags(text = '') {
  const found = text.match(/#[\p{L}\p{N}_]+/gu) || []
  return [...new Set(found.map((h) => h.toLowerCase()))]
}

// Quote-repost (PRD §3.3.2 "Repost with comment"). Creates a new post that
// embeds a snapshot of the original so the feed can render the quoted card.
export async function repost(original, me, quote = '') {
  if (!me?.uid) throw new Error('Not signed in')
  const snapshot = {
    postId: original.postId,
    type: original.type,
    content: (original.content || '').slice(0, 280),
    author: original.author || null,
    imageUrl: original.imageUrl || null,
  }
  return createPost({
    authorUid: me.uid,
    author: { username: me.username, displayName: me.displayName, avatar: me.avatar },
    type: original.type || 'Opinion / Take',
    content: quote.trim(),
    hashtags: parseHashtags(quote),
    tags: me.techStack?.slice(0, 2) || [],
    repostOf: snapshot,
  })
}

// ----------------------------------------------------------------------------
// Likes — per-user doc under the post + an atomic counter on the post.
// Uses a transaction to ensure the like doc and counter stay in sync.
// Throws on error so callers (e.g. useStore) can roll back optimistic UI.
// ----------------------------------------------------------------------------
export async function setPostLike(postId, uid, liked) {
  const postRef = doc(db, 'posts', postId)
  const likeRef = doc(db, 'posts', postId, 'likes', uid)
  await runTransaction(db, async (tx) => {
    const likeSnap = await tx.get(likeRef)
    const postSnap = await tx.get(postRef)
    const alreadyLiked = likeSnap.exists()
    if (liked && !alreadyLiked) {
      tx.set(likeRef, { uid, createdAt: serverTimestamp() })
      tx.update(postRef, { likes: increment(1) })
    } else if (!liked && alreadyLiked) {
      tx.delete(likeRef)
      // Rules require the counter to change by exactly -1 and stay >= 0.
      const current = Number(postSnap.data()?.likes) || 0
      if (current > 0) tx.update(postRef, { likes: increment(-1) })
    }
    // Idempotent: if already liked and asked to like, do nothing.
  })
}

// Subscribe to *which* posts the current user has liked (postId -> true).
export function subscribeMyLikes(uid, onData) {
  try {
    return onSnapshot(
      query(collectionGroup(db, 'likes'), where('uid', '==', uid)),
      (snap) => {
        const map = {}
        snap.forEach((d) => {
          // d.ref.path = posts/{postId}/likes/{uid}
          // d.ref.parent = likes subcollection, d.ref.parent.parent = post doc
          const parent = d.ref.parent.parent
          // Only include entries where the grandparent is a post in the posts collection
          if (parent && parent.parent?.id === 'posts') {
            map[parent.id] = true
          }
        })
        onData(map)
      },
      () => onData({}),
    )
  } catch {
    onData({})
    return () => {}
  }
}

// ----------------------------------------------------------------------------
// Saves — bookmarks live under the user's own doc.
// ----------------------------------------------------------------------------
export async function setPostSave(uid, postId, saved) {
  const ref = doc(db, 'users', uid, 'saves', postId)
  if (saved) await setDoc(ref, { postId, createdAt: serverTimestamp() })
  else await deleteDoc(ref)
}

export function subscribeMySaves(uid, onData) {
  try {
    return onSnapshot(
      collection(db, 'users', uid, 'saves'),
      (snap) => {
        const map = {}
        snap.forEach((d) => { map[d.id] = true })
        onData(map)
      },
      () => onData({}),
    )
  } catch {
    onData({})
    return () => {}
  }
}

// ----------------------------------------------------------------------------
// Follows — edge doc + denormalised counters on both profiles.
// Uses a single transaction so the edge + counters stay consistent. Throws
// on error so the caller can roll back the optimistic UI.
// ----------------------------------------------------------------------------
export async function setFollow(meUid, targetUid, following) {
  if (!meUid || !targetUid) throw new Error('Missing uid')
  if (meUid === targetUid) throw new Error('Cannot follow yourself')
  const user = auth?.currentUser
  if (!user) throw new Error('Not signed in')
  const token = await user.getIdToken()
  const res = await fetch('/api/social', {
    method: 'POST',
    headers: { 'Content-Type': 'application/json', Authorization: `Bearer ${token}` },
    body: JSON.stringify({ action: 'follow', targetUid, following: !!following }),
  })
  const data = await res.json().catch(() => ({}))
  if (!res.ok) throw parseApiError(data, res.status, 'Could not update follow')
  return data // { ok, following, followingCount, followersCount }
}

export function subscribeMyFollowing(uid, onData) {
  try {
    return onSnapshot(
      collection(db, 'users', uid, 'following'),
      (snap) => {
        const map = {}
        snap.forEach((d) => { map[d.id] = true })
        onData(map)
      },
      () => onData({}),
    )
  } catch {
    onData({})
    return () => {}
  }
}

export async function fetchFollowingUids(uid) {
  const snap = await getDocs(collection(db, 'users', uid, 'following'))
  return snap.docs.map((d) => d.id)
}

export async function fetchFollowersUids(uid) {
  const q = query(collectionGroup(db, 'following'), where('uid', '==', uid))
  const snap = await getDocs(q)
  return snap.docs.map((d) => d.ref.parent.parent?.id).filter(Boolean)
}

// ----------------------------------------------------------------------------
// Comments — subcollection under each post, with a counter on the post.
// ----------------------------------------------------------------------------
export function subscribeComments(postId, onData) {
  try {
    return onSnapshot(
      query(collection(db, 'posts', postId, 'comments'), orderBy('createdAt', 'asc')),
      (snap) => onData(snap.docs.map((d) => ({ id: d.id, ...d.data() }))),
      () => onData([]),
    )
  } catch {
    onData([])
    return () => {}
  }
}

// Extract @usernames from comment text → array of lowercase handles (no @).
export function parseMentions(text = '') {
  const found = text.match(/@([a-zA-Z0-9_]+)/g) || []
  return [...new Set(found.map((m) => m.slice(1).toLowerCase()))]
}

export async function addComment(postId, comment) {
  const text = String(comment?.text ?? '').trim()
  if (!text) throw new Error('Comment is empty')
  if (text.length >= 2000) throw new Error('Comment is too long (max 2000 characters)')
  if (!checkContent(text).clean) throw new Error('Comment blocked — contains inappropriate language')
  const payload = {
    authorUid: comment?.authorUid,
    author: comment?.author,
    text,
    likesCount: 0,
    parentId: comment?.parentId ? String(comment.parentId).slice(0, 64) : null,
    createdAt: serverTimestamp(),
  }
  Object.keys(payload).forEach((k) => { if (payload[k] === undefined) delete payload[k] })
  const ref = await addDoc(collection(db, 'posts', postId, 'comments'), payload)
  // Rules allow a +1 bump of commentsCount only; best-effort keeps counter in sync.
  await updateDoc(doc(db, 'posts', postId), { commentsCount: increment(1) }).catch(() => {})
  return ref.id
}

// Comment likes — per-user doc under the comment + an atomic counter (PRD §5.1
// "Comment gets 5 likes +10"). Transactional so the like doc and counter can't
// drift; rules allow only a ±1 counter change.
export async function setCommentLike(postId, commentId, uid, liked) {
  const likeRef = doc(db, 'posts', postId, 'comments', commentId, 'likes', uid)
  const cRef = doc(db, 'posts', postId, 'comments', commentId)
  await runTransaction(db, async (tx) => {
    const likeSnap = await tx.get(likeRef)
    const commentSnap = await tx.get(cRef)
    const alreadyLiked = likeSnap.exists()
    if (liked && !alreadyLiked) {
      tx.set(likeRef, { uid, createdAt: serverTimestamp() })
      tx.update(cRef, { likesCount: increment(1) })
    } else if (!liked && alreadyLiked) {
      tx.delete(likeRef)
      const current = Number(commentSnap.data()?.likesCount) || 0
      if (current > 0) tx.update(cRef, { likesCount: increment(-1) })
    }
  })
}

// Which comments on a post the current user has liked (commentId -> true).
export function subscribeMyCommentLikes(postId, uid, onData) {
  try {
    return onSnapshot(
      query(collectionGroup(db, 'likes'), where('uid', '==', uid)),
      (snap) => {
        const map = {}
        snap.forEach((d) => {
          // d.ref.path = posts/{postId}/comments/{commentId}/likes/{uid}
          // d.ref.parent = likes subcollection
          // d.ref.parent.parent = comment doc
          // d.ref.parent.parent.parent = comments subcollection
          // d.ref.parent.parent.parent.parent = post doc
          const commentDoc = d.ref.parent.parent
          const commentsCol = commentDoc?.parent
          const postDoc = commentsCol?.parent
          // Only match comment likes (where grandparent of like is a comment doc
          // and the comment doc's parent collection is 'comments' whose parent is the post)
          if (postDoc && postDoc.id === postId && commentsCol?.id === 'comments') {
            map[commentDoc.id] = true
          }
        })
        onData(map)
      },
      () => onData({}),
    )
  } catch {
    onData({})
    return () => {}
  }
}

// ----------------------------------------------------------------------------
// Ideas board (PRD §3.6)
// ----------------------------------------------------------------------------
export function subscribeIdeas(onData) {
  try {
    return onSnapshot(
      query(collection(db, 'ideas'), orderBy('createdAt', 'desc'), limit(50)),
      (snap) => onData(snap.docs.map((d) => ({ ideaId: d.id, ...d.data() }))),
      () => onData([]),
    )
  } catch {
    onData([])
    return () => {}
  }
}

export async function createIdea(idea) {
  const ref = await addDoc(collection(db, 'ideas'), {
    invested: 0,
    comments: 0,
    ...idea,
    createdAt: serverTimestamp(),
  })
  return ref.id
}

// Delete an idea — allowed for the author (or admin) by the Firestore rules.
export async function deleteIdea(ideaId) {
  await deleteDoc(doc(db, 'ideas', ideaId))
}

// Server-authoritative investment: /api/credits action 'invest_idea' debits
// 50 credits and bumps the idea's invested total atomically.
export async function investInIdea(ideaId) {
  if (!ideaId) throw new Error('Missing idea id')
  return investIdeaRemote(ideaId)
}

// ----------------------------------------------------------------------------
// Notifications — per-user subcollection.
// ----------------------------------------------------------------------------
export function subscribeNotifications(uid, onData) {
  try {
    return onSnapshot(
      query(collection(db, 'users', uid, 'notifications'), orderBy('createdAt', 'desc'), limit(50)),
      (snap) => onData(snap.docs.map((d) => ({ id: d.id, ...d.data() }))),
      () => onData([]),
    )
  } catch {
    onData([])
    return () => {}
  }
}

// Fire-and-forget: notify a user of an action (like/follow/comment/collab).
// Only whitelisted notification fields can be written (enforced by rules too);
// actorUid must be the caller so notifications can't be spoofed.
const NOTIF_TYPES = ['like', 'follow', 'comment', 'collab', 'mention']
export async function pushNotification(targetUid, notif) {
  if (!targetUid || !notif) return
  const me = auth?.currentUser
  if (!me) return
  const actorUid = me.uid
  if (notif.actorUid && notif.actorUid !== actorUid) return
  if (!NOTIF_TYPES.includes(notif.type)) return
  if (targetUid === actorUid) return
  const payload = {
    type: notif.type,
    actorUid,
    text: String(notif.text || '').slice(0, 280),
    read: false,
    createdAt: serverTimestamp(),
  }
  if (notif.actor && typeof notif.actor === 'object') {
    payload.actor = {
      uid: actorUid,
      username: String(notif.actor.username || '').slice(0, 32),
      displayName: String(notif.actor.displayName || '').slice(0, 80),
      avatar: String(notif.actor.avatar || '').slice(0, 600),
    }
  }
  if (typeof notif.postId === 'string' && notif.postId) payload.postId = notif.postId.slice(0, 128)
  if (typeof notif.convoId === 'string' && notif.convoId) payload.convoId = notif.convoId.slice(0, 200)
  try {
    await addDoc(collection(db, 'users', targetUid, 'notifications'), payload)
  } catch {
    /* best-effort */
  }
}

// Live unread-notification count for the nav badge (PRD §3.8).
export function subscribeUnreadCount(uid, onData) {
  try {
    return onSnapshot(
      query(collection(db, 'users', uid, 'notifications'), where('read', '==', false)),
      (snap) => onData(snap.size),
      () => onData(0),
    )
  } catch {
    onData(0)
    return () => {}
  }
}

// Mark every unread notification as read (called when the page is opened).
export async function markAllNotificationsRead(uid, items) {
  const unread = (items || []).filter((n) => !n.read)
  if (!unread.length) return
  const batch = writeBatch(db)
  for (const n of unread) batch.update(doc(db, 'users', uid, 'notifications', n.id), { read: true })
  await batch.commit().catch(() => {})
}

// ----------------------------------------------------------------------------
// Direct messages — conversations keyed by sorted member pair.
// Canonical separator is '__' (shared with the Flutter app and legacy docs).
// ----------------------------------------------------------------------------
export const convoId = (a, b) => [a, b].sort().join('__')

export function subscribeConversations(uid, onData) {
  try {
    return onSnapshot(
      query(collection(db, 'conversations'), where('members', 'array-contains', uid)),
      (snap) => onData(snap.docs.map((d) => ({ id: d.id, ...d.data() }))),
      () => onData([]),
    )
  } catch {
    onData([])
    return () => {}
  }
}

export function subscribeThread(cid, onData) {
  try {
    return onSnapshot(
      query(collection(db, 'conversations', cid, 'messages'), orderBy('createdAt', 'asc'), limit(100)),
      (snap) => onData(snap.docs.map((d) => ({ id: d.id, ...d.data() }))),
      () => onData([]),
    )
  } catch {
    onData([])
    return () => {}
  }
}

// Mark a conversation as read for one member (own key only; rules enforce).
export async function markConvoRead(cid, uid) {
  if (!cid || !uid) return
  await updateDoc(doc(db, 'conversations', cid), {
    [`reads.${uid}`]: serverTimestamp(),
  }).catch(() => {})
}

// Typing indicator: stamp typing.<uid> with a timestamp; the peer treats it
// as "typing" if it's within the last few seconds.
export async function setTyping(cid, uid, isTyping) {
  if (!cid || !uid) return
  await updateDoc(doc(db, 'conversations', cid), {
    [`typing.${uid}`]: isTyping ? Date.now() : 0,
  }).catch(() => {})
}

export async function sendMessage(meUid, otherUid, text, meta = {}) {
  if (!meUid || !otherUid || meUid === otherUid) throw new Error('Invalid conversation')
  const body = String(text ?? '').trim()
  if (!body) throw new Error('Message is empty')
  if (body.length > 4000) throw new Error('Message is too long (max 4000 characters)')
  const cid = convoId(meUid, otherUid)
  const ref = doc(db, 'conversations', cid)
  // Members are always stored in sorted order so the preview update never
  // tries to reorder the members array (rules require it unchanged).
  const convo = {
    members: [meUid, otherUid].sort(),
    last: body,
    lastFrom: meUid,
    updatedAt: serverTimestamp(),
  }
  if (meta?.isCollab === true) {
    convo.isCollab = true
    convo.collabFrom = meUid
  }
  await setDoc(ref, convo, { merge: true })
  await addDoc(collection(db, 'conversations', cid, 'messages'), {
    from: meUid,
    text: body,
    createdAt: serverTimestamp(),
  })
  return cid
}

// Structured "Collab Request" (PRD §3.7 / §3.6). Opens a collab conversation
// and notifies the target so they can Accept (+40) from their inbox.
export async function requestCollab(me, target, context = '') {
  if (!me?.uid || !target?.uid || me.uid === target.uid) return null
  const text = context
    ? `wants to collab on "${context}"`
    : 'wants to collab with you'
  const cid = await sendMessage(me.uid, target.uid, text, { isCollab: true })
  await pushNotification(target.uid, {
    type: 'collab',
    actorUid: me.uid,
    actor: { uid: me.uid, username: me.username, displayName: me.displayName, avatar: me.avatar },
    text: 'sent you a collab request',
    convoId: cid,
  })
  return cid
}

// Accept a collab request: the server verifies membership + requester and
// credits the acceptor +40 once, atomically (collabAccepted/collabRewardPaid
// are server-only fields). Returns the server result.
export async function acceptCollab(cid) {
  if (!cid) throw new Error('Missing conversation id')
  return acceptCollabRemote(cid)
}

// ----------------------------------------------------------------------------
// Reports & moderation (PRD §7.4)
// ----------------------------------------------------------------------------
export async function reportContent(report) {
  const me = auth?.currentUser
  if (!me) throw new Error('Not signed in')
  const targetType = ['post', 'comment', 'user', 'idea', 'story', 'message'].includes(report?.targetType)
    ? report.targetType
    : 'post'
  const targetId = String(report?.targetId || '').slice(0, 200)
  const reason = String(report?.reason || '').trim().slice(0, 400)
  if (!targetId) throw new Error('Missing report target')
  if (!reason) throw new Error('Please choose a reason')
  const payload = {
    reporterUid: me.uid,
    targetType,
    targetId,
    reason,
    status: 'pending',
    createdAt: serverTimestamp(),
  }
  if (report?.details) payload.details = String(report.details).slice(0, 1000)
  await addDoc(collection(db, 'reports'), payload)
}

export function subscribeReports(onData) {
  try {
    return onSnapshot(
      query(collection(db, 'reports'), orderBy('createdAt', 'desc'), limit(100)),
      (snap) => onData(snap.docs.map((d) => ({ id: d.id, ...d.data() }))),
      () => onData([]),
    )
  } catch {
    onData([])
    return () => {}
  }
}

export async function resolveReport(reportId, status) {
  await updateDoc(doc(db, 'reports', reportId), { status })
}

// ----------------------------------------------------------------------------
// Error capture & monitoring (Admin Copilot)
// ----------------------------------------------------------------------------
// Best-effort: log a frontend error/crash so the admin (and the AI agent) can
// see it. De-duped client-side in main.jsx; rules let any signed-in user create
// but only the admin can read/resolve. Never throws.
export async function logError(entry) {
  try {
    const me = auth?.currentUser
    if (!me) return
    const payload = {
      source: (String(entry?.source || 'client').trim() || 'client').slice(0, 60),
      message: (String(entry?.message || 'Unknown error').trim() || 'Unknown error').slice(0, 3900),
      stack: String(entry?.stack || '').slice(0, 7000),
      url: String(entry?.url || '').slice(0, 500),
      userUid: me.uid.slice(0, 128),
      userEmail: String(me.email || entry?.userEmail || '').slice(0, 320),
      userAgent: String(entry?.userAgent || (typeof navigator !== 'undefined' ? navigator.userAgent : '')).slice(0, 300),
      status: 'open',
      createdAt: serverTimestamp(),
    }
    await addDoc(collection(db, 'errors'), payload)
  } catch { /* non-fatal — logging must never break the app */ }
}

// Admin: live list of captured errors (newest first).
export function subscribeErrors(onData, max = 100) {
  try {
    return onSnapshot(
      query(collection(db, 'errors'), orderBy('createdAt', 'desc'), limit(max)),
      (snap) => onData(snap.docs.map((d) => ({ id: d.id, ...d.data() }))),
      () => onData([]),
    )
  } catch {
    onData([])
    return () => {}
  }
}

// Admin: mark a captured error resolved.
export async function resolveError(errorId) {
  await updateDoc(doc(db, 'errors', errorId), { status: 'resolved' })
}

// Admin: live view of the latest monitoring digest written by the cron scan.
export function subscribeAdminDigest(onData) {
  try {
    return onSnapshot(
      doc(db, 'admin_digests', 'latest'),
      (snap) => onData(snap.exists() ? snap.data() : null),
      () => onData(null),
    )
  } catch {
    onData(null)
    return () => {}
  }
}

// Moderation: delete a post (author or admin/owner via rules). The author's
// postsCount is server-maintained; we ask the API to recount (best-effort).
export async function deletePost(postId) {
  const snap = await getDoc(doc(db, 'posts', postId)).catch(() => null)
  const authorUid = snap?.exists() ? snap.data().authorUid : null
  await deleteDoc(doc(db, 'posts', postId))
  if (authorUid) syncPostsCountRemote(authorUid).catch(() => {})
}

// ----------------------------------------------------------------------------
// Stories (PRD §3.4) — 24h disappearing posts.
// ----------------------------------------------------------------------------
const DAY_MS = 24 * 60 * 60 * 1000

export async function createStory(story) {
  const text = String(story?.text ?? '').trim()
  if (!text) throw new Error('Story is empty')
  if (text.length > 500) throw new Error('Story is too long (max 500 characters)')
  const payload = {
    authorUid: story.authorUid,
    author: story.author,
    text,
    reactions: {},
    viewers: [],
    createdAt: serverTimestamp(),
  }
  if (typeof story.imageUrl === 'string' && story.imageUrl) payload.imageUrl = story.imageUrl.slice(0, 600)
  if (typeof story.background === 'string' && story.background) payload.background = story.background.slice(0, 600)
  const ref = await addDoc(collection(db, 'stories'), payload)
  return ref.id
}

// Live stories from the last 24h (filtered client-side so no index needed).
export function subscribeStories(onData) {
  try {
    return onSnapshot(
      query(collection(db, 'stories'), orderBy('createdAt', 'desc'), limit(100)),
      (snap) => {
        const cutoff = Date.now() - DAY_MS
        const live = snap.docs
          .map((d) => ({ storyId: d.id, ...d.data() }))
          .filter((s) => {
            const ms = s.createdAt?.toMillis ? s.createdAt.toMillis() : Date.now()
            return ms >= cutoff
          })
        onData(live)
      },
      () => onData([]),
    )
  } catch {
    onData([])
    return () => {}
  }
}

export async function reactToStory(storyId, emoji, uid) {
  if (!storyId || !uid) return
  const e = String(emoji || '').slice(0, 16)
  if (!e) return
  await updateDoc(doc(db, 'stories', storyId), { [`reactions.${uid}`]: e })
}

// Story viewer list (PRD §3.4 "Story viewer list visible to poster").
export async function markStoryViewed(storyId, uid) {
  if (!storyId || !uid) return
  await updateDoc(doc(db, 'stories', storyId), { viewers: arrayUnion(uid) }).catch(() => {})
}

// ----------------------------------------------------------------------------
// Credit transaction log — subcollection on each user doc.
// ----------------------------------------------------------------------------

// Credit transaction log entries are written server-side (/api/credits) in
// the same transaction as the balance change; Firestore rules reject client
// writes to credits_log. Keep this as a documented no-op for compatibility.
export async function logCreditTx(_uid, _entry) {
  /* server-authoritative — no client write */
}

// Fetch credit log for the current user (last 50 entries).
export function subscribeCreditLog(uid, onData) {
  try {
    return onSnapshot(
      query(collection(db, 'users', uid, 'credits_log'), orderBy('createdAt', 'desc'), limit(50)),
      (snap) => onData(snap.docs.map((d) => ({ id: d.id, ...d.data() }))),
      () => onData([]),
    )
  } catch {
    onData([])
    return () => {}
  }
}

// Mark onboarding as complete for new users.
export async function markOnboardingDone(uid) {
  await updateDoc(doc(db, 'users', uid), { onboardingDone: true }).catch(() => {})
}

export { getDoc, doc }
