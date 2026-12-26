// Vercel Serverless Function — DevSocio 24/7 monitor (run by Vercel Cron).
//
// This is the "always-on" piece. Vercel can't keep a process running forever,
// so instead a cron schedule (see vercel.json → "crons") hits this endpoint on
// an interval. Each run scans the last 24h of captured errors and the pending
// moderation queue, then writes a compact snapshot to admin_digests/latest.
// The Admin Copilot reads that snapshot via its get_digest tool, and the Admin
// page shows it directly.
//
// Vercel → Settings → Environment Variables:
//   FIREBASE_SERVICE_ACCOUNT = <service-account JSON>
//   CRON_SECRET              = <random string>   (optional but recommended)
//
// Vercel automatically sends "Authorization: Bearer $CRON_SECRET" on cron
// invocations when CRON_SECRET is set, so we can reject any public calls.

import admin from 'firebase-admin'
import { timingSafeEqual } from 'crypto'

function getApp() {
  if (admin.apps.length) return admin.app()
  const raw = process.env.FIREBASE_SERVICE_ACCOUNT
  if (!raw) throw new Error('FIREBASE_SERVICE_ACCOUNT is not configured')
  const cred = JSON.parse(raw)
  if (cred.private_key) cred.private_key = cred.private_key.replace(/\\n/g, '\n')
  return admin.initializeApp({ credential: admin.credential.cert(cred) })
}

const DAY_MS = 24 * 60 * 60 * 1000

export default async function handler(req, res) {
  // CRON_SECRET is REQUIRED. Fail closed if not set so a public deploy without
  // the secret cannot be triggered by anyone on the internet.
  const secret = process.env.CRON_SECRET
  if (!secret) {
    console.error('monitor: CRON_SECRET is not configured; refusing to run.')
    res.status(503).json({ ok: false, error: { code: 'server_misconfigured', message: 'CRON_SECRET not configured' } })
    return
  }
  // Constant-time comparison to avoid timing attacks (defense in depth).
  const auth = req.headers.authorization || ''
  const provided = auth.replace(/^Bearer /, '')
  let equal = false
  try {
    const a = Buffer.from(provided, 'utf8')
    const b = Buffer.from(secret, 'utf8')
    equal = a.length === b.length && timingSafeEqual(a, b)
  } catch {
    equal = false
  }
  if (!equal) {
    res.status(401).json({ ok: false, error: { code: 'unauthenticated', message: 'Unauthorized' } })
    return
  }

  try {
    const app = getApp()
    const db = app.firestore()
    const cutoff = admin.firestore.Timestamp.fromMillis(Date.now() - DAY_MS)
    // Track reads that failed so a degraded digest is never reported as
    // "all clear" when Firestore could not actually be queried.
    const degraded = []

    // --- Recent errors (last 24h) ---
    let errors = []
    try {
      const errSnap = await db.collection('errors')
        .where('createdAt', '>=', cutoff)
        .orderBy('createdAt', 'desc')
        .limit(200)
        .get()
      errors = errSnap.docs.map((d) => d.data())
    } catch (e) {
      degraded.push('errors')
      console.error('monitor: errors query failed:', e?.message || e)
    }
    const openErrors = errors.filter((e) => (e.status || 'open') === 'open')

    // Group identical messages so the digest shows patterns, not noise.
    const byMessage = {}
    for (const e of openErrors) {
      const key = (e.message || 'Unknown error').slice(0, 140)
      byMessage[key] = (byMessage[key] || 0) + 1
    }
    const topErrors = Object.entries(byMessage)
      .sort((a, b) => b[1] - a[1])
      .slice(0, 8)
      .map(([message, count]) => ({ message, count }))

    // --- Pending reports (exact count via aggregation; no 200-doc cap) ---
    let pendingReports = null
    try {
      const repCount = await db.collection('reports')
        .where('status', '==', 'pending')
        .count()
        .get()
      pendingReports = repCount.data().count
    } catch (e) {
      degraded.push('reports')
      console.error('monitor: reports count failed:', e?.message || e)
    }

    // --- Totals ---
    const [users, posts] = await Promise.all([
      db.collection('users').count().get().then((s) => s.data().count).catch((e) => {
        degraded.push('users')
        console.error('monitor: users count failed:', e?.message || e)
        return null
      }),
      db.collection('posts').count().get().then((s) => s.data().count).catch((e) => {
        degraded.push('posts')
        console.error('monitor: posts count failed:', e?.message || e)
        return null
      }),
    ])

    const complete = degraded.length === 0
    const health = !complete
      ? 'degraded'
      : openErrors.length === 0 && pendingReports === 0
        ? 'all clear'
        : 'needs attention'

    const digest = {
      generatedAt: admin.firestore.FieldValue.serverTimestamp(),
      windowHours: 24,
      totals: { users, posts },
      errors24h: degraded.includes('errors') ? null : errors.length,
      openErrors: degraded.includes('errors') ? null : openErrors.length,
      topErrors,
      pendingReports,
      degraded,
      health,
    }

    await db.collection('admin_digests').doc('latest').set(digest, { merge: true })

    res.status(200).json({ ok: true, ...digest, generatedAt: 'server-timestamp' })
  } catch (err) {
    // Never leak internal error details to the caller — log server-side only.
    console.error('monitor: run failed:', err?.message || err)
    res.status(500).json({ ok: false, error: { code: 'monitor_failed', message: 'Monitor run failed' } })
  }
}
