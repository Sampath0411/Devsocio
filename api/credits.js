// Vercel Serverless Function — trusted credit earning, spending and rewards.
//
// SECURITY MODEL
//   - Caller identity comes only from a verified Firebase ID token.
//   - Amounts/costs and effects are server-defined. Clients can never write
//     credits, counters, or reward flags directly (enforced by Firestore rules
//     and by never trusting client-writable bookkeeping fields here).
//   - Every balance change + credit log write happens in one transaction.
//   - Optional idempotencyKey prevents double-charging on retries/double clicks.
//
// Vercel → Settings → Environment Variables:
//   FIREBASE_SERVICE_ACCOUNT = <full service-account JSON pasted as one value>
//   ALLOWED_ORIGIN           (optional) — comma-separated browser origins
//   UPSTASH_REDIS_REST_URL / UPSTASH_REDIS_REST_TOKEN (optional, free tier)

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
const TARGET_ID_RE = /^[A-Za-z0-9_\-]{1,100}$/
const IDEMPOTENCY_RE = /^[A-Za-z0-9_\-]{8,100}$/
const DAY_MS = 24 * 60 * 60 * 1000

// Server-defined spend actions. `invest_idea` is also handled by the dedicated
// `invest_idea` action (amount + idea atomically updated).
const SPEND_ACTIONS = {
  invest_idea: { cost: 50, description: 'Invested in idea' },
  redeem_featured: { cost: 200, description: 'Redeemed: Featured Post (24h)' },
  redeem_profile_boost: { cost: 150, description: 'Redeemed: Profile Boost (48h)' },
  redeem_verified_badge: { cost: 500, description: 'Redeemed: Verified Badge (manual review)' },
  redeem_ai_persona: { cost: 300, description: 'Redeemed: Custom AI Persona' },
  redeem_extra_credits: { cost: 80, description: 'Redeemed: +50 Credits' },
  redeem_theme: { cost: 100, description: 'Redeemed: Premium Theme' },
  redeem_top_dev: { cost: 1000, description: 'Redeemed: Top Dev Badge' },
}

function fail(status, code, message) {
  return Object.assign(new Error(message), { status, code, publicMessage: message })
}

function isObj(v) {
  return !!v && typeof v === 'object' && !Array.isArray(v)
}

function str(v, max = 200) {
  return typeof v === 'string' ? v.trim().slice(0, max) : ''
}

function ms(ts) {
  if (!ts) return 0
  if (typeof ts.toMillis === 'function') return ts.toMillis()
  if (typeof ts === 'number') return ts
  return 0
}

async function uidByUsername(db, rawUsername) {
  const username = str(rawUsername, 40).replace(/^@/, '').toLowerCase()
  if (!username) return null
  let snap = await db.collection('users').where('usernameLower', '==', username).limit(1).get()
  if (snap.empty) {
    snap = await db.collection('users').where('username', '==', username).limit(1).get()
  }
  return snap.empty ? null : snap.docs[0].id
}

function profileIsComplete(d) {
  return (
    str(d.displayName).length >= 2 &&
    str(d.bio).length >= 20 &&
    Array.isArray(d.techStack) &&
    d.techStack.length >= 2 &&
    !!d.avatar
  )
}

async function handleSpend(db, ref, uid, body) {
  const spendKey = body.spendKey
  const targetId = typeof body.targetId === 'string' && body.targetId ? body.targetId : null
  const idempotencyKey = typeof body.idempotencyKey === 'string' && body.idempotencyKey
    ? body.idempotencyKey
    : null

  if (spendKey === 'invest_idea') {
    return handleInvestIdea(db, ref, uid, targetId, idempotencyKey)
  }
  const rule = SPEND_ACTIONS[spendKey]
  if (!rule) throw fail(400, 'bad_request', 'Unknown spend action')
  if (targetId && !TARGET_ID_RE.test(targetId)) throw fail(400, 'bad_request', 'Invalid targetId')
  if (idempotencyKey && !IDEMPOTENCY_RE.test(idempotencyKey)) throw fail(400, 'bad_request', 'Invalid idempotencyKey')
  if (spendKey === 'redeem_featured' && !targetId) {
    throw fail(400, 'bad_request', 'Choose a post to feature')
  }

  const markerRef = idempotencyKey ? ref.collection('credit_spends').doc(idempotencyKey) : null
  const postRef = spendKey === 'redeem_featured' ? db.collection('posts').doc(targetId) : null

  const out = await db.runTransaction(async (tx) => {
    const userSnap = await tx.get(ref)
    if (!userSnap.exists) throw fail(404, 'profile_missing', 'Create your profile first')
    const d = userSnap.data() || {}

    if (markerRef) {
      const markerSnap = await tx.get(markerRef)
      if (markerSnap.exists && markerSnap.data()?.result) {
        return { ...markerSnap.data().result, duplicate: true }
      }
    }

    let postData = null
    if (postRef) {
      const postSnap = await tx.get(postRef)
      if (!postSnap.exists) throw fail(404, 'not_found', 'Post not found')
      postData = postSnap.data() || {}
      if (postData.authorUid !== uid) throw fail(403, 'forbidden', 'You can only feature your own post')
    }

    const balance = Number(d.credits) || 0
    if (balance < rule.cost) {
      throw fail(402, 'insufficient_funds', 'Not enough credits')
    }

    // Each effect is applied server-side in the same transaction as the debit.
    const userPatch = {}
    const postPatch = {}
    let netDelta = -rule.cost
    let effect = {}

    switch (spendKey) {
      case 'redeem_featured':
        postPatch.featuredUntil = admin.firestore.Timestamp.fromMillis(Date.now() + DAY_MS)
        effect = { featuredUntil: postPatch.featuredUntil.toMillis() }
        break
      case 'redeem_profile_boost':
        userPatch.boostUntil = admin.firestore.Timestamp.fromMillis(Date.now() + 2 * DAY_MS)
        effect = { boostUntil: userPatch.boostUntil.toMillis() }
        break
      case 'redeem_verified_badge':
        userPatch.verifiedRequested = true
        userPatch.verifiedRequestedAt = now()
        effect = { verifiedRequested: true }
        break
      case 'redeem_ai_persona':
        userPatch.aiPersonaUnlocked = true
        effect = { aiPersonaUnlocked: true }
        break
      case 'redeem_extra_credits':
        // Pay 80, receive 50 credits back — net -30.
        netDelta = -rule.cost + 50
        effect = { bonusCredits: 50 }
        break
      case 'redeem_theme':
        userPatch.premiumTheme = true
        effect = { premiumTheme: true }
        break
      case 'redeem_top_dev':
        userPatch.topDev = true
        effect = { topDev: true }
        break
      default:
        throw fail(400, 'bad_request', 'Unknown spend action')
    }

    tx.update(ref, { ...userPatch, credits: inc(netDelta), updatedAt: now() })
    if (Object.keys(postPatch).length) tx.update(postRef, postPatch)

    const logRef = ref.collection('credits_log').doc()
    tx.set(logRef, {
      amount: netDelta,
      type: 'spend',
      description: targetId ? `${rule.description} (${targetId})` : rule.description,
      spendKey,
      targetId: targetId || null,
      createdAt: now(),
    })

    const result = {
      credits: balance + netDelta,
      awarded: netDelta,
      spendKey,
      ...effect,
    }
    if (markerRef) {
      tx.set(markerRef, {
        spendKey,
        targetId: targetId || null,
        result,
        createdAt: now(),
      })
    }
    return result
  })

  return { ok: true, ...out }
}

async function handleInvestIdea(db, ref, uid, ideaId, idempotencyKey) {
  if (!ideaId || !TARGET_ID_RE.test(ideaId)) throw fail(400, 'bad_request', 'ideaId required')
  if (idempotencyKey && !IDEMPOTENCY_RE.test(idempotencyKey)) throw fail(400, 'bad_request', 'Invalid idempotencyKey')
  const ideaRef = db.collection('ideas').doc(ideaId)
  const markerRef = idempotencyKey ? ref.collection('credit_spends').doc(idempotencyKey) : null
  const cost = SPEND_ACTIONS.invest_idea.cost

  const out = await db.runTransaction(async (tx) => {
    const userSnap = await tx.get(ref)
    if (!userSnap.exists) throw fail(404, 'profile_missing', 'Create your profile first')
    const d = userSnap.data() || {}

    if (markerRef) {
      const markerSnap = await tx.get(markerRef)
      if (markerSnap.exists && markerSnap.data()?.result) {
        return { ...markerSnap.data().result, duplicate: true }
      }
    }

    const ideaSnap = await tx.get(ideaRef)
    if (!ideaSnap.exists) throw fail(404, 'not_found', 'Idea not found')
    const idea = ideaSnap.data() || {}

    const balance = Number(d.credits) || 0
    if (balance < cost) throw fail(402, 'insufficient_funds', 'Not enough credits')

    const investors = isObj(idea.investors) ? { ...idea.investors } : {}
    investors[uid] = (Number(investors[uid]) || 0) + cost
    const newInvested = (Number(idea.invested) || 0) + cost

    tx.update(ref, { credits: inc(-cost), updatedAt: now() })
    tx.update(ideaRef, { invested: newInvested, investors })
    const logRef = ref.collection('credits_log').doc()
    tx.set(logRef, {
      amount: -cost,
      type: 'spend',
      description: `Invested in idea (${ideaId})`,
      spendKey: 'invest_idea',
      targetId: ideaId,
      createdAt: now(),
    })

    const result = {
      credits: balance - cost,
      awarded: -cost,
      spendKey: 'invest_idea',
      ideaId,
      invested: newInvested,
    }
    if (markerRef) {
      tx.set(markerRef, { spendKey: 'invest_idea', targetId: ideaId, result, createdAt: now() })
    }
    return result
  })
  return { ok: true, ...out }
}

async function handleAcceptCollab(db, ref, uid, body) {
  const cid = typeof body.cid === 'string' ? body.cid : ''
  if (!cid || cid.length > 200 || cid.includes('/')) throw fail(400, 'bad_request', 'cid required')
  const convoRef = db.collection('conversations').doc(cid)
  const out = await db.runTransaction(async (tx) => {
    const userSnap = await tx.get(ref)
    if (!userSnap.exists) throw fail(404, 'profile_missing', 'Create your profile first')
    const d = userSnap.data() || {}
    const convoSnap = await tx.get(convoRef)
    if (!convoSnap.exists) throw fail(404, 'not_found', 'Conversation not found')
    const convo = convoSnap.data() || {}
    const members = Array.isArray(convo.members) ? convo.members : []
    if (!members.includes(uid)) throw fail(403, 'forbidden', 'Not a conversation member')
    if (!convo.isCollab) throw fail(400, 'bad_request', 'Not a collab request')
    if (convo.collabFrom === uid) throw fail(403, 'forbidden', 'You cannot accept your own collab request')
    if (convo.collabRewardPaid || convo.collabAccepted) {
      return { credits: Number(d.credits) || 0, awarded: 0, alreadyAccepted: true }
    }
    const balance = Number(d.credits) || 0
    tx.update(ref, { credits: inc(40), updatedAt: now() })
    tx.update(convoRef, {
      collabAccepted: true,
      collabAcceptedBy: uid,
      collabRewardPaid: true,
      collabAcceptedAt: now(),
    })
    const logRef = ref.collection('credits_log').doc()
    tx.set(logRef, {
      amount: 40,
      type: 'earn',
      description: 'Collab request accepted',
      createdAt: now(),
    })
    return { credits: balance + 40, awarded: 40, collabAccepted: true }
  })
  return { ok: true, ...out }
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

    const body = await readJson(req, res, { max: 8 * 1024 })
    if (!body) return
    if (!isObj(body)) {
      sendError(res, 400, 'bad_request', 'Body must be a JSON object')
      return
    }
    if (!(await rateLimit(req, res, { key: 'credits:uid', uid, max: 30, windowMs: 60_000 }))) return
    if (!(await rateLimit(req, res, { key: 'credits:ip', max: 90, windowMs: 60_000 }))) return

    const ref = db.collection('users').doc(uid)
    const action = body.action
    if (typeof action !== 'string') {
      sendError(res, 400, 'bad_request', 'Unknown credit action')
      return
    }

    // --- Daily login (+5, with streak tracking; 7-day streak = +100 bonus) ---
    if (action === 'daily_login') {
      const out = await db.runTransaction(async (tx) => {
        const snap = await tx.get(ref)
        if (!snap.exists) throw fail(404, 'profile_missing', 'Create your profile first')
        const d = snap.data() || {}
        const last = ms(d.lastDailyAt)
        const nowMs = Date.now()
        if (nowMs - last < 20 * 60 * 60 * 1000) {
          return { credits: Number(d.credits) || 0, awarded: 0, streak: Number(d.loginStreak) || 0, streakBonus: 0 }
        }
        const gapMs = last ? nowMs - last : Infinity
        const twoDaysMs = 2 * 24 * 60 * 60 * 1000
        const prevStreak = Number(d.loginStreak) || 0
        const newStreak = gapMs <= twoDaysMs ? prevStreak + 1 : 1
        let awarded = 5
        let streakBonus = 0
        if (newStreak % 7 === 0) { streakBonus = 100; awarded += 100 }
        tx.update(ref, {
          credits: inc(awarded),
          lastDailyAt: now(),
          loginStreak: newStreak,
          longestStreak: Math.max(newStreak, Number(d.longestStreak) || 0),
          updatedAt: now(),
        })
        const logRef = ref.collection('credits_log').doc()
        tx.set(logRef, {
          amount: awarded,
          type: 'earn',
          description: streakBonus ? 'Daily login +5 + 7-day streak bonus +100' : 'Daily login',
          createdAt: now(),
        })
        return { credits: (Number(d.credits) || 0) + awarded, awarded, streak: newStreak, streakBonus }
      })
      res.status(200).json({ ok: true, ...out })
      return
    }

    // --- Profile completion (+50, once, only when profile is actually complete) ---
    if (action === 'profile_complete') {
      const out = await db.runTransaction(async (tx) => {
        const snap = await tx.get(ref)
        if (!snap.exists) throw fail(404, 'profile_missing', 'Create your profile first')
        const d = snap.data() || {}
        if (d.profileBonusPaid) return { credits: Number(d.credits) || 0, awarded: 0, alreadyPaid: true }
        if (!profileIsComplete(d)) {
          return { credits: Number(d.credits) || 0, awarded: 0, reason: 'profile_incomplete' }
        }
        tx.update(ref, { credits: inc(50), profileBonusPaid: true, updatedAt: now() })
        const logRef = ref.collection('credits_log').doc()
        tx.set(logRef, {
          amount: 50,
          type: 'earn',
          description: 'Profile completion bonus',
          createdAt: now(),
        })
        return { credits: (Number(d.credits) || 0) + 50, awarded: 50 }
      })
      res.status(200).json({ ok: true, ...out })
      return
    }

    // --- Referral signup (+150 to both, once) ---
    if (action === 'referral_signup') {
      const preSnap = await ref.get()
      if (!preSnap.exists) throw fail(404, 'profile_missing', 'Create your profile first')
      const pre = preSnap.data() || {}
      if (pre.referralPaid || !pre.referredBy) {
        res.status(200).json({ ok: true, credits: Number(pre.credits) || 0, awarded: 0 })
        return
      }
      const refUid = await uidByUsername(db, pre.referredBy)
      if (!refUid || refUid === uid) {
        res.status(200).json({ ok: true, credits: Number(pre.credits) || 0, awarded: 0, reason: 'invalid_referral' })
        return
      }
      const refUserRef = db.collection('users').doc(refUid)
      const out = await db.runTransaction(async (tx) => {
        const snap = await tx.get(ref)
        if (!snap.exists) throw fail(404, 'profile_missing', 'Create your profile first')
        const d = snap.data() || {}
        if (d.referralPaid) return { credits: Number(d.credits) || 0, awarded: 0 }
        const referrerSnap = await tx.get(refUserRef)
        if (!referrerSnap.exists) {
          return { credits: Number(d.credits) || 0, awarded: 0, reason: 'invalid_referral' }
        }
        tx.update(ref, { credits: inc(150), referralPaid: true, updatedAt: now() })
        tx.set(ref.collection('credits_log').doc(), {
          amount: 150,
          type: 'earn',
          description: 'Referral signup bonus',
          createdAt: now(),
        })
        tx.update(refUserRef, { credits: inc(150), updatedAt: now() })
        tx.set(refUserRef.collection('credits_log').doc(), {
          amount: 150,
          type: 'earn',
          description: 'Referral signup bonus (referrer)',
          createdAt: now(),
        })
        return { credits: (Number(d.credits) || 0) + 150, awarded: 150 }
      })
      res.status(200).json({ ok: true, ...out })
      return
    }

    // --- Post reward (+30, once per user; requires a real post) + referrer bonus (+50, once) ---
    if (action === 'post_reward') {
      const preSnap = await ref.get()
      if (!preSnap.exists) throw fail(404, 'profile_missing', 'Create your profile first')
      const pd = preSnap.data() || {}
      if (pd.postRewardPaid) {
        res.status(200).json({ ok: true, credits: Number(pd.credits) || 0, awarded: 0 })
        return
      }
      const myPosts = await db.collection('posts').where('authorUid', '==', uid).limit(1).get()
      if (myPosts.empty) {
        res.status(200).json({ ok: true, credits: Number(pd.credits) || 0, awarded: 0, reason: 'no_post' })
        return
      }
      const refUid = pd.referredBy ? await uidByUsername(db, pd.referredBy) : null
      const validRefUid = refUid && refUid !== uid ? refUid : null
      const refUserRef = validRefUid ? db.collection('users').doc(validRefUid) : null
      const out = await db.runTransaction(async (tx) => {
        const snap = await tx.get(ref)
        if (!snap.exists) throw fail(404, 'profile_missing', 'Create your profile first')
        const d = snap.data() || {}
        if (d.postRewardPaid) return { credits: Number(d.credits) || 0, awarded: 0 }
        // Read the referrer BEFORE any writes (Firestore transactions require
        // all reads to happen before mutations).
        let referrerSnap = null
        if (refUserRef) referrerSnap = await tx.get(refUserRef)
        tx.update(ref, { credits: inc(30), postRewardPaid: true, updatedAt: now() })
        tx.set(ref.collection('credits_log').doc(), {
          amount: 30,
          type: 'earn',
          description: 'Post published',
          createdAt: now(),
        })
        let referrerBonus = 0
        if (refUserRef && referrerSnap?.exists && !referrerSnap.data()?.referralFirstPostPaid) {
          tx.update(refUserRef, { credits: inc(50), referralFirstPostPaid: true, updatedAt: now() })
          tx.set(refUserRef.collection('credits_log').doc(), {
            amount: 50,
            type: 'earn',
            description: 'Referral first post bonus',
            createdAt: now(),
          })
          referrerBonus = 50
        }
        return { credits: (Number(d.credits) || 0) + 30, awarded: 30, referrerBonus }
      })
      res.status(200).json({ ok: true, ...out })
      return
    }

    // --- Post milestones (once per post; verifies actual like documents) ---
    if (action === 'post_10_likes' || action === 'post_50_likes') {
      const threshold = action === 'post_10_likes' ? 10 : 50
      const flag = threshold === 10 ? 'milestone10Paid' : 'milestone50Paid'
      const reward = threshold === 10 ? 20 : 50
      const postId = body.postId
      if (typeof postId !== 'string' || !TARGET_ID_RE.test(postId)) {
        throw fail(400, 'bad_request', 'postId required')
      }
      const postRef = db.collection('posts').doc(postId)
      const postSnap = await postRef.get()
      if (!postSnap.exists) throw fail(404, 'not_found', 'Post not found')
      if (postSnap.data()?.authorUid !== uid) throw fail(403, 'forbidden', 'Only the author can claim milestone rewards')
      const likeCount = (await postRef.collection('likes').count().get()).data().count
      if (likeCount < threshold) {
        res.status(200).json({ ok: true, awarded: 0 })
        return
      }
      const out = await db.runTransaction(async (tx) => {
        const snap = await tx.get(ref)
        if (!snap.exists) throw fail(404, 'profile_missing', 'Create your profile first')
        const pSnap = await tx.get(postRef)
        if (!pSnap.exists) return { awarded: 0 }
        const p = pSnap.data() || {}
        if (p.authorUid !== uid || p[flag]) return { awarded: 0 }
        tx.update(postRef, { [flag]: true })
        tx.update(ref, { credits: inc(reward), updatedAt: now() })
        tx.set(ref.collection('credits_log').doc(), {
          amount: reward,
          type: 'earn',
          description: `Post hit ${threshold} likes`,
          createdAt: now(),
        })
        return { awarded: reward }
      })
      res.status(200).json({ ok: true, ...out })
      return
    }

    // --- Invest in an idea (debit + invested counter atomically) ---
    if (action === 'invest_idea') {
      const out = await handleInvestIdea(db, ref, uid, body.ideaId || body.targetId, body.idempotencyKey)
      res.status(200).json(out)
      return
    }

    // --- Accept a collab request (+40 to the accepting member, once) ---
    if (action === 'accept_collab') {
      const out = await handleAcceptCollab(db, ref, uid, body)
      res.status(200).json(out)
      return
    }

    // --- Spend credits on rewards (server applies the effect atomically) ---
    if (action === 'spend') {
      const out = await handleSpend(db, ref, uid, body)
      res.status(200).json(out)
      return
    }

    sendError(res, 400, 'bad_request', 'Unknown credit action')
  } catch (err) {
    if (err?.status && err.status < 500) {
      sendError(res, err.status, err.code || 'request_failed', err.publicMessage || 'Request failed')
      return
    }
    console.error('credits handler error:', err?.message || err)
    sendError(res, 500, 'internal_error', 'Credit request failed')
  }
}
