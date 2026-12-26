// Client helpers for the server-authoritative credit/social endpoints.
// The server defines amounts, costs and effects; the client only sends the
// action name and the caller's Firebase ID token. Nothing here trusts or
// writes balance/counter fields directly.
import { auth } from '../firebase'
import { parseApiError } from './api'

async function authedPost(url, body) {
  const user = auth?.currentUser
  if (!user) throw new Error('Not signed in')
  const token = await user.getIdToken()
  const res = await fetch(url, {
    method: 'POST',
    headers: { 'Content-Type': 'application/json', Authorization: `Bearer ${token}` },
    body: JSON.stringify(body),
  })
  const data = await res.json().catch(() => ({}))
  return { res, data }
}

// Earn credits via the trusted server (server defines amount + once-only rules).
export async function earnCredits(action, extra = {}) {
  const { res, data } = await authedPost('/api/credits', { action, ...extra })
  if (!res.ok) throw parseApiError(data, res.status, 'Credit request failed')
  return data // { ok, credits, awarded, ... }
}

// Claim a like milestone reward (post_10_likes | post_50_likes) for a post.
// Returns the server payload, or null when the claim did not succeed.
export async function claimPostMilestone(action, postId) {
  try {
    const { res, data } = await authedPost('/api/credits', { action, postId })
    return res.ok ? data : null
  } catch {
    return null
  }
}

// Spend credits on a server-defined reward. The server applies the effect
// (featuredUntil, boostUntil, verifiedRequested, aiPersonaUnlocked, ...) in the
// same transaction as the debit, so callers must NOT write profile fields.
// Resolves to { ok:false, code:'insufficient_funds', message } when the
// balance is too low; throws only on auth/network/other errors.
export async function spendCreditsRemote(spendKey, targetId, extra = {}) {
  const payload = { action: 'spend', spendKey, ...extra }
  if (targetId) payload.targetId = targetId
  const { res, data } = await authedPost('/api/credits', payload)
  if (!res.ok) {
    const err = parseApiError(data, res.status, 'Spend failed')
    if (res.status === 402 || err.code === 'insufficient_funds') {
      return { ok: false, code: 'insufficient_funds', message: err.message }
    }
    throw err
  }
  return data // { ok:true, credits, awarded, spendKey, ...effect }
}

// Invest 50 credits in an idea — debit and idea counter update are atomic
// server-side (/api/credits action 'invest_idea').
export async function investIdeaRemote(ideaId) {
  const { res, data } = await authedPost('/api/credits', { action: 'invest_idea', ideaId })
  if (!res.ok) {
    const err = parseApiError(data, res.status, 'Could not invest')
    if (res.status === 402 || err.code === 'insufficient_funds') {
      return { ok: false, code: 'insufficient_funds', message: err.message }
    }
    throw err
  }
  return data // { ok:true, credits, awarded:-50, invested, ideaId }
}

// Accept a collab request: marks it accepted and credits +40 once, server-side.
export async function acceptCollabRemote(cid) {
  const { res, data } = await authedPost('/api/credits', { action: 'accept_collab', cid })
  if (!res.ok) throw parseApiError(data, res.status, 'Could not accept collab')
  return data // { ok:true, credits, awarded, collabAccepted, alreadyAccepted? }
}

// Best-effort recount of the caller's posts (or another user if admin).
// Counters are server-maintained; clients cannot write postsCount directly.
export async function syncPostsCountRemote(targetUid) {
  try {
    const body = { action: 'sync_posts_count' }
    if (targetUid) body.targetUid = targetUid
    const { res, data } = await authedPost('/api/social', body)
    return res.ok ? data : null
  } catch {
    return null
  }
}
