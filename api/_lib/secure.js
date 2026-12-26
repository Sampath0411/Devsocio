// Shared serverless helpers — used by every Vercel API handler.
// Centralises: CORS allow-listing, body-size limits, rate limiting (optional
// shared Upstash Redis from free-for.dev, with an in-memory fallback), and
// Firebase Admin auth wrappers.
//
// Optional environment variables (all have free tiers — see https://free-for.dev):
//   ALLOWED_ORIGIN                comma-separated browser origins allowed by CORS
//   UPSTASH_REDIS_REST_URL        Upstash Redis REST endpoint (free tier)
//   UPSTASH_REDIS_REST_TOKEN      Upstash Redis REST token
// When Upstash is not configured, rate limits are per-instance in memory.

import admin from 'firebase-admin'

// The owner account is protected from admin bans/demotions. Keep in sync with
// firestore.rules. Setting OWNER_UID in env is recommended but the safe default
// ensures protection is never silently disabled.
export const OWNER_UID = process.env.OWNER_UID || 'MQfcNaP1wwfe7v9ZOxwLtsbuRqn2'

// ---------- CORS ----------
const DEFAULT_ALLOWED = [
  'https://devsocio.app',
  'https://devsocio-8f0c0.web.app',
  'https://devsocio-8f0c0.firebaseapp.com',
  'https://devsocio.vercel.app',
  'https://devsocio-black.vercel.app',
]

function originAllowed(origin) {
  if (!origin) return false
  const configured = (process.env.ALLOWED_ORIGIN || '')
    .split(',')
    .map((s) => s.trim())
    .filter(Boolean)
  if (configured.includes(origin)) return true
  if (DEFAULT_ALLOWED.includes(origin)) return true
  // Vercel preview deployments for this project. Requires ALLOWED_ORIGIN to
  // opt in to previews explicitly (avoids trusting arbitrary *.vercel.app).
  if (configured.includes('*') && /^https:\/\/[a-z0-9-]+\.vercel\.app$/i.test(origin)) return true
  return false
}

// Set CORS headers and short-circuit OPTIONS preflights. Returns true when the
// response has already been sent and the caller should bail out.
export function applyCors(req, res, methods = 'POST, OPTIONS') {
  res.setHeader('Vary', 'Origin')
  const origin = req.headers.origin
  if (origin && originAllowed(origin)) {
    res.setHeader('Access-Control-Allow-Origin', origin)
    res.setHeader('Access-Control-Allow-Methods', methods)
    res.setHeader('Access-Control-Allow-Headers', 'Authorization, Content-Type')
    res.setHeader('Access-Control-Max-Age', '600')
  }
  if (req.method === 'OPTIONS') {
    res.status(204).end()
    return true
  }
  return false
}

// ---------- Envelope helpers ----------
export function sendError(res, status, code, message) {
  res.status(status).json({ ok: false, error: { code, message } })
}

// ---------- Rate limit ----------
// In-memory fallback (per process). Bounded so a flood of unique IPs cannot
// grow the Map without limit.
const BUCKETS = new Map()
const MAX_BUCKETS = 5000

function memoryHit(bucket, max, windowMs) {
  const now = Date.now()
  let arr = BUCKETS.get(bucket) || []
  arr = arr.filter((t) => now - t < windowMs)
  if (arr.length >= max) {
    BUCKETS.set(bucket, arr)
    return false
  }
  arr.push(now)
  // Re-insert to keep Map iteration order roughly LRU.
  BUCKETS.delete(bucket)
  BUCKETS.set(bucket, arr)
  if (BUCKETS.size > MAX_BUCKETS) {
    const oldest = BUCKETS.keys().next().value
    if (oldest !== undefined) BUCKETS.delete(oldest)
  }
  return true
}

async function upstashCount(bucket, windowMs) {
  const base = process.env.UPSTASH_REDIS_REST_URL
  const token = process.env.UPSTASH_REDIS_REST_TOKEN
  if (!base || !token) return null
  const headers = { Authorization: `Bearer ${token}`, 'Content-Type': 'application/json' }
  const doPipeline = async (commands) => {
    const r = await fetch(`${base.replace(/\/$/, '')}/pipeline`, {
      method: 'POST',
      headers,
      body: JSON.stringify(commands),
      signal: AbortSignal.timeout?.(4000),
    })
    if (!r.ok) throw new Error(`Upstash ${r.status}`)
    return r.json()
  }
  const [incr] = await doPipeline([['INCR', bucket]])
  const count = Number(incr?.result)
  if (!Number.isFinite(count)) throw new Error('Upstash invalid response')
  if (count === 1) {
    await doPipeline([['PEXPIRE', bucket, windowMs]])
  }
  return count
}

function ipOf(req) {
  // Prefer platform-trusted headers; fall back to the LAST x-forwarded-for hop
  // (appended by the proxy) so a client cannot choose its own bucket by
  // prepending fake IPs.
  const real = req.headers['x-real-ip']
  if (real) return String(real).trim()
  const vercel = req.headers['x-vercel-forwarded-for']
  if (vercel) return String(vercel).split(',')[0].trim()
  const fwd = req.headers['x-forwarded-for']
  if (fwd) {
    const parts = String(fwd).split(',').map((s) => s.trim()).filter(Boolean)
    if (parts.length) return parts[parts.length - 1]
  }
  return req.socket?.remoteAddress || 'unknown'
}

// Returns true when allowed; otherwise sends 429 and returns false.
export async function rateLimit(req, res, opts = {}) {
  const { key = 'global', max = 60, windowMs = 60_000, uid } = opts
  const id = uid || ipOf(req)
  const bucket = `devsocio:rl:${key}:${id}`
  let allowed
  try {
    const count = await upstashCount(bucket, windowMs)
    allowed = count == null ? memoryHit(bucket, max, windowMs) : count <= max
  } catch (err) {
    console.warn('rateLimit shared store unavailable, using memory fallback:', err?.message || err)
    allowed = memoryHit(bucket, max, windowMs)
  }
  if (!allowed) {
    res.setHeader('Retry-After', String(Math.max(1, Math.ceil(windowMs / 1000))))
    sendError(res, 429, 'rate_limited', 'Too many requests. Please try again shortly.')
    return false
  }
  return true
}

// ---------- Body size + JSON parsing ----------
// Vercel normally parses JSON into req.body; guard content-length and the size
// of the parsed object. Falls back to a capped stream read for other runtimes.
export async function readJson(req, res, opts = {}) {
  const max = opts.max || 64 * 1024
  const tooLarge = () => {
    sendError(res, 413, 'payload_too_large', `Body exceeds ${max} bytes`)
    return null
  }
  const contentLength = Number(req.headers['content-length'] || 0)
  if (contentLength && contentLength > max) return tooLarge()

  if (req.body !== undefined) {
    if (Buffer.isBuffer(req.body)) {
      if (req.body.length > max) return tooLarge()
      try { return JSON.parse(req.body.toString('utf8') || '{}') } catch {
        sendError(res, 400, 'bad_request', 'Body is not valid JSON')
        return null
      }
    }
    if (typeof req.body === 'string') {
      if (Buffer.byteLength(req.body, 'utf8') > max) return tooLarge()
      try { return JSON.parse(req.body || '{}') } catch {
        sendError(res, 400, 'bad_request', 'Body is not valid JSON')
        return null
      }
    }
    if (req.body && typeof req.body === 'object') {
      if (Buffer.byteLength(JSON.stringify(req.body), 'utf8') > max) return tooLarge()
      return req.body
    }
  }

  return new Promise((resolve) => {
    let size = 0
    let done = false
    const chunks = []
    req.on('data', (c) => {
      if (done) return
      const buf = Buffer.isBuffer(c) ? c : Buffer.from(c)
      size += buf.length
      if (size > max) {
        done = true
        r413(res, max)
        resolve(null)
        req.destroy?.()
        return
      }
      chunks.push(buf)
    })
    req.on('end', () => {
      if (done) return
      done = true
      const raw = Buffer.concat(chunks).toString('utf8') || '{}'
      try { resolve(JSON.parse(raw)) } catch {
        sendError(res, 400, 'bad_request', 'Body is not valid JSON')
        resolve(null)
      }
    })
    req.on('error', () => {
      if (done) return
      done = true
      sendError(res, 400, 'bad_request', 'Body read failed')
      resolve(null)
    })
  })
}

function r413(res, max) {
  if (!res.headersSent) sendError(res, 413, 'payload_too_large', `Body exceeds ${max} bytes`)
}

// ---------- Admin SDK bootstrap ----------
export function getApp() {
  if (admin.apps.length) return admin.app()
  const raw = process.env.FIREBASE_SERVICE_ACCOUNT
  if (!raw) throw new Error('FIREBASE_SERVICE_ACCOUNT is not configured')
  const cred = JSON.parse(raw)
  if (cred.private_key) cred.private_key = cred.private_key.replace(/\\n/g, '\n')
  return admin.initializeApp({ credential: admin.credential.cert(cred) })
}

// ---------- Auth helpers ----------
export async function requireAuth(req, res) {
  const authHeader = req.headers.authorization || ''
  const token = authHeader.startsWith('Bearer ') ? authHeader.slice(7).trim() : ''
  if (!token) {
    sendError(res, 401, 'unauthenticated', 'Missing auth token')
    return null
  }
  try {
    return await getApp().auth().verifyIdToken(token, true)
  } catch {
    sendError(res, 401, 'invalid_token', 'Invalid or expired token')
    return null
  }
}

export async function requireAdmin(req, res) {
  const decoded = await requireAuth(req, res)
  if (!decoded) return null
  if (decoded.admin !== true) {
    sendError(res, 403, 'forbidden', 'Admin claim required')
    return null
  }
  return decoded
}

export { ipOf }
