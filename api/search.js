// Vercel Serverless Function — Server-side search for posts.
// Replaces client-side O(N) filtering with indexed Firestore queries.
//
// SECURITY: Requires a valid Firebase ID token. Returns slim DTOs only so an
// attacker cannot use this endpoint to enumerate the full post corpus.

import {
  applyCors,
  getApp,
  rateLimit,
  requireAuth,
  sendError,
} from './_lib/secure.js'

const MAX_Q_LENGTH = 100
const MAX_RESULTS = 50
const DEFAULT_RESULTS = 20
const MAX_TOKENS = 10 // Firestore array-contains-any allows at most 10 values.

function tokenize(text) {
  if (!text) return []
  // Keep in sync with web `buildSearchTokens` (Unicode-aware, lowercased,
  // 2+ chars, deduped). Limit to 10 for array-contains-any.
  const matches = String(text).toLowerCase().match(/[\p{L}\p{N}_]{2,}/gu)
  return matches ? [...new Set(matches)].slice(0, MAX_TOKENS) : []
}

function slimPost(doc) {
  const d = doc.data() || {}
  return {
    id: doc.id,
    resultType: 'post',
    content: typeof d.content === 'string' ? d.content.slice(0, 280) : '',
    postType: d.type || 'Text',
    // `type` matches the post shape expected by PostCard (TYPE_META key);
    // `resultType` identifies the search result kind.
    type: d.type || 'Text',
    // Retained for compatibility with older clients that read `type_`.
    type_: d.type || 'Text',
    authorUsername: d.author?.username || '',
    authorDisplayName: d.author?.displayName || '',
    authorAvatar: d.author?.avatar || '',
    imageUrl: d.imageUrl || null,
    tags: Array.isArray(d.tags) ? d.tags.slice(0, 6) : [],
    likes: Number(d.likes) || 0,
    commentsCount: Number(d.commentsCount) || 0,
    createdAt: d.createdAt || null,
  }
}

export default async function handler(req, res) {
  if (applyCors(req, res, 'GET, OPTIONS')) return
  if (req.method !== 'GET') {
    sendError(res, 405, 'method_not_allowed', 'Method not allowed. Use GET.')
    return
  }

  try {
    if (!(await rateLimit(req, res, { key: 'search:ip', max: 60, windowMs: 60_000 }))) return
    const decoded = await requireAuth(req, res)
    if (!decoded) return
    if (!decoded.uid) {
      sendError(res, 401, 'invalid_token', 'Invalid token claims')
      return
    }
    if (!(await rateLimit(req, res, { key: 'search:uid', uid: decoded.uid, max: 60, windowMs: 60_000 }))) return

    const { q, limit = DEFAULT_RESULTS } = req.query || {}
    if (!q || typeof q !== 'string') {
      sendError(res, 400, 'missing_query', 'Query parameter "q" is required')
      return
    }
    if (q.length > MAX_Q_LENGTH) {
      sendError(res, 400, 'query_too_long', `Query too long (max ${MAX_Q_LENGTH} chars)`)
      return
    }

    const tokens = tokenize(q)
    if (tokens.length === 0) {
      res.status(200).json({ ok: true, results: [], count: 0, query: q })
      return
    }

    const numResults = Math.max(1, Math.min(Number(limit) || DEFAULT_RESULTS, MAX_RESULTS))

    // Requires composite index: posts(searchTokens ASC, createdAt DESC).
    // See firestore.indexes.json — deploy it before relying on this query.
    const postsSnap = await getApp().firestore().collection('posts')
      .where('searchTokens', 'array-contains-any', tokens)
      .orderBy('createdAt', 'desc')
      .limit(numResults * 2)
      .get()

    const seen = new Set()
    const results = []
    for (const doc of postsSnap.docs) {
      if (seen.has(doc.id)) continue
      seen.add(doc.id)
      results.push(slimPost(doc))
      if (results.length >= numResults) break
    }

    res.status(200).json({ ok: true, results, count: results.length, query: q })
  } catch (err) {
    console.error('Search error:', err?.message || err)
    sendError(res, 500, 'search_failed', 'Search failed')
  }
}
