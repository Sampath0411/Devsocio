// Vercel Serverless Function — small server-authoritative social mutations.
// Follow/unfollow and post counters must be transactional and cannot be safely
// expressed with client-writable Firestore rules.
//
// Actions (POST JSON, Bearer Firebase ID token):
//   { action: 'follow', targetUid, following: true|false }
//   { action: 'sync_posts_count' [, targetUid] }   (admin may target another user)

import admin from 'firebase-admin'
import {
  applyCors,
  getApp,
  rateLimit,
  readJson,
  requireAuth,
  sendError,
} from './_lib/secure.js'

const inc = (n) => admin.firestore.FieldValue.increment(n)
const now = () => admin.firestore.FieldValue.serverTimestamp()
const UID_RE = /^[A-Za-z0-9_-]{1,128}$/

function fail(status, code, message) {
  return Object.assign(new Error(message), { status, code, publicMessage: message })
}

export default async function handler(req, res) {
  if (applyCors(req, res, 'POST, OPTIONS')) return
  if (req.method !== 'POST') {
    sendError(res, 405, 'method_not_allowed', 'Use POST')
    return
  }

  try {
    const app = getApp()
    const db = app.firestore()

    const decoded = await requireAuth(req, res)
    if (!decoded) return
    const uid = decoded.uid

    const body = await readJson(req, res, { max: 4 * 1024 })
    if (!body) return
    if (!(await rateLimit(req, res, { key: 'social:uid', uid, max: 90, windowMs: 60_000 }))) return

    const action = body.action

    if (action === 'follow') {
      const targetUid = typeof body.targetUid === 'string' ? body.targetUid : ''
      if (!UID_RE.test(targetUid)) throw fail(400, 'bad_request', 'Invalid targetUid')
      if (targetUid === uid) throw fail(400, 'bad_request', 'Cannot follow yourself')
      if (typeof body.following !== 'boolean') throw fail(400, 'bad_request', 'following must be a boolean')

      const meRef = db.collection('users').doc(uid)
      const targetRef = db.collection('users').doc(targetUid)
      const edgeRef = meRef.collection('following').doc(targetUid)

      const out = await db.runTransaction(async (tx) => {
        const meSnap = await tx.get(meRef)
        const targetSnap = await tx.get(targetRef)
        const edgeSnap = await tx.get(edgeRef)
        if (!meSnap.exists) throw fail(404, 'profile_missing', 'Create your profile first')
        if (!targetSnap.exists) throw fail(404, 'not_found', 'User not found')

        const already = edgeSnap.exists
        const me = meSnap.data() || {}
        const target = targetSnap.data() || {}
        const myFollowing = Math.max(0, Number(me.followingCount) || 0)
        const theirFollowers = Math.max(0, Number(target.followersCount) || 0)

        if (body.following && !already) {
          tx.set(edgeRef, { uid: targetUid, createdAt: now() })
          tx.update(meRef, { followingCount: myFollowing + 1, updatedAt: now() })
          tx.update(targetRef, { followersCount: theirFollowers + 1, updatedAt: now() })
          return { following: true, followingCount: myFollowing + 1, followersCount: theirFollowers + 1 }
        }
        if (!body.following && already) {
          tx.delete(edgeRef)
          const nextMine = Math.max(0, myFollowing - 1)
          const nextTheirs = Math.max(0, theirFollowers - 1)
          tx.update(meRef, { followingCount: nextMine, updatedAt: now() })
          tx.update(targetRef, { followersCount: nextTheirs, updatedAt: now() })
          return { following: false, followingCount: nextMine, followersCount: nextTheirs }
        }
        // Idempotent no-op.
        return { following: already, followingCount: myFollowing, followersCount: theirFollowers }
      })

      res.status(200).json({ ok: true, ...out })
      return
    }

    if (action === 'sync_posts_count') {
      const targetUid = typeof body.targetUid === 'string' && body.targetUid ? body.targetUid : uid
      if (!UID_RE.test(targetUid)) throw fail(400, 'bad_request', 'Invalid targetUid')
      if (targetUid !== uid && decoded.admin !== true) throw fail(403, 'forbidden', 'Admin claim required')
      const targetRef = db.collection('users').doc(targetUid)
      const count = (await db.collection('posts').where('authorUid', '==', targetUid).count().get()).data().count
      const snap = await targetRef.get()
      if (!snap.exists) throw fail(404, 'not_found', 'User not found')
      await targetRef.update({ postsCount: count, updatedAt: now() })
      res.status(200).json({ ok: true, postsCount: count })
      return
    }

    sendError(res, 400, 'bad_request', 'Unknown social action')
  } catch (err) {
    if (err?.status && err.status < 500) {
      sendError(res, err.status, err.code || 'request_failed', err.publicMessage || 'Request failed')
      return
    }
    console.error('social handler error:', err?.message || err)
    sendError(res, 500, 'internal_error', 'Social request failed')
  }
}
