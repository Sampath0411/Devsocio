// Vercel Serverless Function — server-side proxy for OpenRouter (PRD §4).
// The OpenRouter key lives ONLY here (server env), never in the client bundle.
// The client posts { messages, temperature, maxTokens } and gets { text } back.
//
// SECURITY:
//   - Requires a valid Firebase ID token (Bearer auth)
//   - Caps messages count, per-message size, total payload and raw body bytes
//   - Clamps temperature and maxTokens to prevent cost amplification
//   - Per-IP + per-UID rate limit (Upstash optional, in-memory fallback)
//   - Returns slim, stable error codes (no upstream detail leak)
//
// Vercel → Project → Settings → Environment Variables:
//   FIREBASE_SERVICE_ACCOUNT  (required)
//   OPENROUTER_API_KEY        (required)
//   OPENROUTER_MODEL          (optional)
//   ALLOWED_ORIGIN            (optional)

import {
  applyCors,
  getApp,
  rateLimit,
  readJson,
  requireAuth,
  sendError,
} from './_lib/secure.js'

const API_URL = 'https://openrouter.ai/api/v1/chat/completions'
const API_KEY = process.env.OPENROUTER_API_KEY || ''
const MODEL = process.env.OPENROUTER_MODEL || 'openai/gpt-oss-120b:free'

const MAX_MESSAGES = 50
const MAX_MESSAGE_BYTES = 4 * 1024
const MAX_TOTAL_BYTES = 32 * 1024
const MAX_TEMPERATURE = 2
const MAX_TOKENS = 2000
const REQUEST_TIMEOUT_MS = 30_000

// Free models are shared and often rate-limited (429); fall through these.
const FALLBACK_MODELS = [
  'openai/gpt-oss-120b:free',
  'openai/gpt-oss-20b:free',
  'google/gemma-4-31b-it:free',
  'meta-llama/llama-3.3-70b-instruct:free',
]

const sleep = (ms) => new Promise((r) => setTimeout(r, ms))

async function callModel(model, messages, temperature, maxTokens) {
  const controller = new AbortController()
  const timer = setTimeout(() => controller.abort(), REQUEST_TIMEOUT_MS)
  try {
    const res = await fetch(API_URL, {
      method: 'POST',
      headers: {
        Authorization: `Bearer ${API_KEY}`,
        'Content-Type': 'application/json',
        'HTTP-Referer': process.env.ALLOWED_ORIGIN?.split(',')[0]?.trim() || 'https://devsocio-8f0c0.web.app',
        'X-Title': 'DevSocio',
      },
      body: JSON.stringify({ model, temperature, max_tokens: maxTokens, messages }),
      signal: controller.signal,
    })
    if (!res.ok) {
      const err = new Error(`OpenRouter ${res.status}`)
      err.status = res.status
      throw err
    }
    const data = await res.json()
    const text = data?.choices?.[0]?.message?.content?.trim()
    if (!text) throw new Error('empty_response')
    return text
  } finally {
    clearTimeout(timer)
  }
}

export default async function handler(req, res) {
  if (applyCors(req, res, 'POST, OPTIONS')) return
  if (req.method !== 'POST') {
    sendError(res, 405, 'method_not_allowed', 'Use POST.')
    return
  }
  if (!API_KEY) {
    sendError(res, 500, 'misconfigured', 'AI is not configured on the server.')
    return
  }

  try {
    if (!(await rateLimit(req, res, { key: 'ai:ip', max: 30, windowMs: 60_000 }))) return

    const decoded = await requireAuth(req, res)
    if (!decoded) return
    if (!decoded.uid) {
      sendError(res, 401, 'unauthorized', 'Invalid token claims.')
      return
    }
    if (!(await rateLimit(req, res, { key: 'ai:uid', uid: decoded.uid, max: 60, windowMs: 60_000 }))) return

    const body = await readJson(req, res, { max: MAX_TOTAL_BYTES + 8 * 1024 })
    if (!body) return
    const { messages } = body
    let { temperature = 0.7, maxTokens = 500 } = body

    if (!Array.isArray(messages) || messages.length === 0) {
      sendError(res, 400, 'bad_request', 'messages[] is required.')
      return
    }
    if (messages.length > MAX_MESSAGES) {
      sendError(res, 400, 'bad_request', `Too many messages (max ${MAX_MESSAGES}).`)
      return
    }

    let totalBytes = 0
    for (const m of messages) {
      if (!m || typeof m !== 'object' || Array.isArray(m)) {
        sendError(res, 400, 'bad_request', 'Each message must be an object.')
        return
      }
      if (m.role !== 'user' && m.role !== 'system' && m.role !== 'assistant') {
        sendError(res, 400, 'bad_request', 'message.role must be user|system|assistant.')
        return
      }
      if (typeof m.content !== 'string') {
        sendError(res, 400, 'bad_request', 'message.content must be a string.')
        return
      }
      const bytes = Buffer.byteLength(m.content, 'utf8')
      if (bytes > MAX_MESSAGE_BYTES) {
        sendError(res, 400, 'bad_request', `Message too long (max ${MAX_MESSAGE_BYTES} bytes).`)
        return
      }
      totalBytes += bytes
      if (totalBytes > MAX_TOTAL_BYTES) {
        sendError(res, 400, 'bad_request', `Total messages too long (max ${MAX_TOTAL_BYTES} bytes).`)
        return
      }
    }

    const tNum = Number(temperature)
    temperature = Number.isFinite(tNum) ? Math.max(0, Math.min(MAX_TEMPERATURE, tNum)) : 0.7
    const mNum = Number(maxTokens)
    maxTokens = Number.isFinite(mNum) ? Math.max(1, Math.min(MAX_TOKENS, Math.round(mNum))) : 500

    // Only whitelisted roles/content are forwarded upstream.
    const safeMessages = messages.map((m) => ({ role: m.role, content: m.content }))
    const candidates = [MODEL, ...FALLBACK_MODELS.filter((m) => m !== MODEL)]
    for (const model of candidates) {
      for (let attempt = 0; attempt < 2; attempt++) {
        try {
          const text = await callModel(model, safeMessages, temperature, maxTokens)
          res.status(200).json({ ok: true, text })
          return
        } catch (err) {
          if ((err.status === 429 || err.status >= 500) && attempt === 0) {
            await sleep(1200)
            continue
          }
          break
        }
      }
    }
    sendError(res, 502, 'upstream_failed', 'All AI models are currently unavailable. Try again shortly.')
  } catch (err) {
    console.error('ai handler error:', err?.message || err)
    sendError(res, 500, 'internal_error', 'AI request failed.')
  }
}
