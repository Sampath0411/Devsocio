// Client bridge to the Admin Copilot backend (api/agent.js) and to the
// admin-only server endpoints (api/adminCredits.js).
//
// askAgent() sends the chat history (with the admin's Firebase ID token) and
// gets back the assistant reply plus any *proposed actions*. Proposed actions
// are NOT executed by the server — the UI asks the admin to approve each one,
// then executeAction() performs it. Flag and credit changes are routed to the
// server-side admin endpoint (which uses the Admin SDK and verifies the
// `admin: true` custom claim). Other actions (delete post, resolve report,
// resolve error) use the client Firestore SDK because the Firestore rules
// allow them when the caller is the admin.
import { auth } from '../firebase'
import {
  deletePost, resolveReport, resolveError, findUserUid,
} from './db'
import { parseApiError } from './api'

async function adminRequest(body) {
  const user = auth.currentUser
  if (!user) throw new Error('Not signed in')
  const token = await user.getIdToken()
  const res = await fetch('/api/adminCredits', {
    method: 'POST',
    headers: { 'Content-Type': 'application/json', Authorization: `Bearer ${token}` },
    body: JSON.stringify(body),
  })
  const data = await res.json().catch(() => ({}))
  if (!res.ok) {
    const err = parseApiError(data, res.status, 'Admin request failed')
    throw new Error(`${err.code}: ${err.message}`)
  }
  return data
}

// `admin` is accepted for backwards compatibility but ignored: the server
// loads the admin's profile from Firestore and verifies the custom claim.
export async function askAgent(messages, _admin) {
  const user = auth.currentUser
  if (!user) throw new Error('Not signed in')
  const token = await user.getIdToken()
  const res = await fetch('/api/agent', {
    method: 'POST',
    headers: { 'Content-Type': 'application/json', Authorization: `Bearer ${token}` },
    body: JSON.stringify({
      messages: (messages || []).map((m) => ({ role: m.role, content: m.content })),
    }),
  })
  const data = await res.json().catch(() => ({}))
  if (!res.ok) {
    const err = parseApiError(data, res.status, 'Agent request failed')
    throw new Error(err.message)
  }
  return {
    reply: data.reply || '(no response)',
    proposedActions: data.proposedActions || [],
    suggestions: Array.isArray(data.suggestions) ? data.suggestions : [],
    toolTrace: data.toolTrace || [],
  }
}

// Human-readable label for a proposed action (shown on the confirm card).
export function describeAction(a) {
  const { name, args = {} } = a
  switch (name) {
    case 'delete_post': return `Delete post ${args.postId}${args.reason ? ` — ${args.reason}` : ''}`
    case 'resolve_report': return `Mark report ${args.reportId} as "${args.status}"${args.reason ? ` — ${args.reason}` : ''}`
    case 'set_user_flag': return `${args.value ? 'Grant' : 'Remove'} "${args.field}" ${args.value ? 'to' : 'from'} user ${args.uid}${args.reason ? ` — ${args.reason}` : ''}`
    case 'change_credits': return `${args.delta >= 0 ? 'Add' : 'Remove'} ${Math.abs(args.delta)} credits ${args.delta >= 0 ? 'to' : 'from'} user ${args.uid}${args.reason ? ` — ${args.reason}` : ''}`
    case 'set_credits': return `Set user ${args.uid} credits to ${args.value}${args.reason ? ` — ${args.reason}` : ''}`
    case 'resolve_error': return `Mark error ${args.errorId} resolved`
    default: return `${name} ${JSON.stringify(args)}`
  }
}

// Resolve the user an action targets; throws a clear error if not found so we
// never silently write to a wrong or non-existent document.
async function requireUid(idOrName) {
  const uid = await findUserUid(idOrName)
  if (!uid) throw new Error(`Couldn't find a user matching "${idOrName}". Ask the Copilot to look the user up first.`)
  return uid
}

// Execute an admin-approved action. Returns a short confirmation string.
// Owner protections (never ban/demote the owner) are enforced server-side in
// /api/adminCredits and in Firestore rules, not in client code.
export async function executeAction(a) {
  const { name, args = {} } = a
  switch (name) {
    case 'delete_post': {
      if (!args.postId) throw new Error('No postId provided.')
      await deletePost(args.postId)
      return `Deleted post ${args.postId}.`
    }
    case 'resolve_report': {
      if (!args.reportId) throw new Error('No reportId provided.')
      await resolveReport(args.reportId, args.status || 'reviewed')
      return `Report ${args.reportId} marked ${args.status || 'reviewed'}.`
    }
    case 'set_user_flag': {
      const uid = await requireUid(args.uid)
      // Route through the server endpoint (Admin SDK, custom-claim checked;
      // the server rejects bans/demotions of the owner account).
      await adminRequest({
        action: 'setUserFlag',
        uid,
        field: args.field,
        value: !!args.value,
        reason: args.reason,
      })
      return `${args.field} ${args.value ? 'granted to' : 'removed from'} ${uid}.`
    }
    case 'change_credits': {
      const uid = await requireUid(args.uid)
      const delta = Number(args.delta)
      if (!Number.isFinite(delta) || !Number.isInteger(delta)) throw new Error('Invalid credit amount (must be an integer).')
      if (Math.abs(delta) > 1_000_000) throw new Error('Credit delta too large (max 1,000,000).')
      await adminRequest({ action: 'changeCredits', uid, delta, reason: args.reason })
      return `${delta >= 0 ? '+' : ''}${delta} credits → ${uid}.`
    }
    case 'set_credits': {
      const uid = await requireUid(args.uid)
      const value = Number(args.value)
      if (!Number.isFinite(value) || value < 0 || value > 1e8) throw new Error('Invalid credit value (0 to 100,000,000).')
      await adminRequest({ action: 'setCredits', uid, value, reason: args.reason })
      return `Set ${uid} credits to ${value}.`
    }
    case 'resolve_error': {
      if (!args.errorId) throw new Error('No errorId provided.')
      await resolveError(args.errorId)
      return `Error ${args.errorId} resolved.`
    }
    default:
      throw new Error(`Unknown action: ${name}`)
  }
}
