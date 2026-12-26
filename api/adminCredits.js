// Vercel Serverless Function — Admin-only credits and user flag management.
// Actions: setUserFlag, changeCredits, setCredits.
//
// SECURITY:
//   1. Valid Firebase ID token
//   2. Custom claim `admin: true` (set via Admin SDK; never by email)
//   3. Owner account is protected from all admin mutations (OWNER_UID).
//
// Vercel → Settings → Environment Variables:
//   FIREBASE_SERVICE_ACCOUNT = <service-account JSON>
//   OWNER_UID                = <owner Firebase UID> (safe default in _lib/secure)
//   ALLOWED_ORIGIN           (optional) — comma-separated allowed origins

import admin from 'firebase-admin'
import {
  OWNER_UID,
  applyCors,
  getApp,
  rateLimit,
  readJson,
  requireAdmin,
  sendError,
} from './_lib/secure.js'

const db = () => getApp().firestore()

// Firebase UIDs are usually 28 chars alphanumeric; allow custom UIDs safely.
const UID_RE = /^[A-Za-z0-9_-]{6,128}$/

function fail(status, code, message) {
  return Object.assign(new Error(message), { status, code, publicMessage: message })
}

function validateUid(uid) {
  if (typeof uid !== 'string' || !UID_RE.test(uid)) throw fail(400, 'bad_request', 'Invalid uid format')
  if (uid === OWNER_UID) throw fail(403, 'forbidden', 'Refusing to operate on the owner account')
  return uid
}

function validateDelta(delta) {
  const num = Number(delta)
  if (typeof delta !== 'number' && typeof delta !== 'string') throw fail(400, 'bad_request', 'Invalid delta value')
  if (!Number.isInteger(num) || Math.abs(num) > 1000000) {
    throw fail(400, 'bad_request', 'Invalid delta value (integer between -1000000 and 1000000)')
  }
  return num
}

function validateValue(value) {
  if (typeof value !== 'number' && typeof value !== 'string') throw fail(400, 'bad_request', 'Invalid credit value')
  const num = Number(value)
  if (!Number.isFinite(num) || num < 0 || num > 100000000) {
    throw fail(400, 'bad_request', 'Invalid value (non-negative number ≤ 1e8)')
  }
  return Math.round(num)
}

function validateField(field) {
  if (!['verified', 'moderator', 'banned'].includes(field)) {
    throw fail(400, 'bad_request', 'Invalid field name (allowed: verified, moderator, banned)')
  }
  return field
}

function validateReason(reason) {
  if (reason === undefined || reason === null) return null
  if (typeof reason !== 'string') throw fail(400, 'bad_request', 'reason must be a string')
  return reason.trim().slice(0, 200)
}

function validateStrictBoolean(value) {
  if (typeof value !== 'boolean') throw fail(400, 'bad_request', 'value must be a boolean')
  return value
}

export default async function handler(req, res) {
  if (applyCors(req, res, 'POST, OPTIONS')) return
  if (req.method !== 'POST') {
    sendError(res, 405, 'method_not_allowed', 'Use POST')
    return
  }

  try {
    const decoded = await requireAdmin(req, res)
    if (!decoded) return

    if (!(await rateLimit(req, res, { key: 'adminCredits:uid', uid: decoded.uid, max: 60, windowMs: 60_000 }))) return

    const body = await readJson(req, res, { max: 8 * 1024 })
    if (!body) return
    const { action, uid, field, value, delta, reason } = body

    switch (action) {
      case 'setUserFlag': {
        if (!uid || !field) throw fail(400, 'bad_request', 'uid and field are required')
        validateUid(uid)
        validateField(field)
        const boolValue = validateStrictBoolean(value)
        validateReason(reason)

        await db().collection('users').doc(uid).update({
          [field]: boolValue,
          updatedAt: admin.firestore.FieldValue.serverTimestamp(),
        })
        // Immediately invalidate existing sessions for a banned account.
        if (field === 'banned' && boolValue) {
          await getApp().auth().revokeRefreshTokens(uid).catch(() => {})
        }
        res.status(200).json({ ok: true, message: `Set ${field}=${boolValue} for user ${uid}` })
        return
      }

      case 'changeCredits': {
        if (!uid || delta === undefined) throw fail(400, 'bad_request', 'uid and delta are required')
        validateUid(uid)
        const validDelta = validateDelta(delta)
        const cleanReason = validateReason(reason)

        const userRef = db().collection('users').doc(uid)
        let result
        await db().runTransaction(async (tx) => {
          const snap = await tx.get(userRef)
          if (!snap.exists) throw fail(404, 'not_found', 'User not found')
          const currentCredits = Number(snap.data()?.credits) || 0
          const newCredits = currentCredits + validDelta
          if (newCredits < 0) {
            console.warn(`admin changeCredits: user ${uid} would go negative`)
          }
          tx.update(userRef, {
            credits: newCredits,
            updatedAt: admin.firestore.FieldValue.serverTimestamp(),
          })
          const logRef = userRef.collection('credits_log').doc()
          tx.set(logRef, {
            amount: validDelta,
            type: validDelta >= 0 ? 'earn' : 'spend',
            description: cleanReason || `Admin adjustment: ${validDelta >= 0 ? '+' : ''}${validDelta}`,
            createdAt: admin.firestore.FieldValue.serverTimestamp(),
            actor: 'admin',
          })
          result = { currentCredits, newCredits }
        })
        res.status(200).json({ ok: true, message: `Credits changed for user ${uid}`, ...result })
        return
      }

      case 'setCredits': {
        if (!uid || value === undefined) throw fail(400, 'bad_request', 'uid and value are required')
        validateUid(uid)
        const validValue = validateValue(value)
        const cleanReason = validateReason(reason)

        const userRef = db().collection('users').doc(uid)
        let result
        await db().runTransaction(async (tx) => {
          const snap = await tx.get(userRef)
          if (!snap.exists) throw fail(404, 'not_found', 'User not found')
          const currentCredits = Number(snap.data()?.credits) || 0
          tx.update(userRef, {
            credits: validValue,
            updatedAt: admin.firestore.FieldValue.serverTimestamp(),
          })
          const logRef = userRef.collection('credits_log').doc()
          tx.set(logRef, {
            amount: validValue - currentCredits,
            type: validValue >= currentCredits ? 'earn' : 'spend',
            description: cleanReason || `Admin set balance to ${validValue}`,
            createdAt: admin.firestore.FieldValue.serverTimestamp(),
            actor: 'admin',
          })
          result = { currentCredits, newCredits: validValue }
        })
        res.status(200).json({ ok: true, message: `Credits set to ${validValue} for user ${uid}`, ...result })
        return
      }

      default:
        throw fail(400, 'bad_request', 'Unknown action. Valid: setUserFlag, changeCredits, setCredits')
    }
  } catch (err) {
    if (err?.status && err.status < 500) {
      sendError(res, err.status, err.code || 'bad_request', err.publicMessage || 'Request failed')
      return
    }
    console.error('adminCredits error:', err?.message || err)
    sendError(res, 500, 'internal_error', 'Admin request failed')
  }
}
