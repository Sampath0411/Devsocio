import { useEffect, useState } from 'react'
import { useStore } from '../store/useStore'
import { useToast } from '../components/Toast'
import { Avatar } from '../components/ui'
import { earnCredits } from '../lib/credits'
import { errMessage } from '../lib/api'
import { subscribeCreditLog } from '../lib/db'
import { formatNum } from '../lib/time'
import { REWARDS, EARN_RULES } from '../data/mock'
import {
  Coins, Copy, Check, Gift, Trophy, Plus,
  Pin, Rocket, BadgeCheck, Bot, Zap, Palette, Crown,
} from '../components/icons'

const REWARD_ICONS = { Pin, Rocket, BadgeCheck, Bot, Zap, Palette, Crown }

// Whether a reward is already active/owned, based on server-applied profile
// fields (the client never writes these itself).
function isOwned(r, user, now) {
  if (!user) return false
  switch (r.spendKey) {
    case 'redeem_profile_boost':
      return !!(user.boostUntil && (user.boostUntil.toMillis ? user.boostUntil.toMillis() : Number(user.boostUntil))) && (user.boostUntil.toMillis ? user.boostUntil.toMillis() : Number(user.boostUntil)) > now
    case 'redeem_verified_badge':
      return user.verified === true || user.verifiedRequested === true
    case 'redeem_ai_persona':
      return user.aiPersonaUnlocked === true
    case 'redeem_theme':
      return user.premiumTheme === true
    case 'redeem_top_dev':
      return user.topDev === true
    default:
      return false
  }
}

export default function Credits() {
  const user = useStore((s) => s.user)
  const users = useStore((s) => s.users)
  const posts = useStore((s) => s.posts)
  const spendCredits = useStore((s) => s.spendCredits)
  const toast = useToast()
  const [copied, setCopied] = useState(false)
  const [tab, setTab] = useState('overview') // 'overview' | 'history'
  const [log, setLog] = useState([])
  const [redeeming, setRedeeming] = useState('')
  const [claimingDaily, setClaimingDaily] = useState(false)

  // Subscribe to credit transaction log (written server-side alongside each
  // balance change).
  useEffect(() => {
    if (!user?.uid) return
    return subscribeCreditLog(user.uid, setLog)
  }, [user?.uid])

  // Live leaderboard from the user directory, ranked by total credits.
  const leaderboard = [...users]
    .sort((a, b) => (b.credits || 0) - (a.credits || 0))
    .slice(0, 5)
    .map((u, i) => ({ rank: i + 1, user: u, credits: u.credits || 0 }))

  const origin = typeof window !== 'undefined' ? window.location.origin : ''
  const refLink = `${origin}/signup?ref=${encodeURIComponent(user?.username || 'you')}`

  const copy = () => {
    navigator.clipboard?.writeText(refLink).catch(() => {})
    setCopied(true)
    setTimeout(() => setCopied(false), 1800)
    toast('Referral link copied!', { icon: Copy })
  }

  // Redeem via the trusted server: it checks the balance, debits credits and
  // applies the reward effect atomically. The client never writes profile
  // fields for rewards — the live profile snapshot reflects the result.
  const redeem = async (r) => {
    if (redeeming) return
    const now = Date.now()
    if (r.spendKey !== 'redeem_extra_credits' && isOwned(r, user, now)) {
      toast(`You already own ${r.name}`, { tone: 'warning' })
      return
    }
    let targetId
    if (r.spendKey === 'redeem_featured') {
      const mine = (posts || []).filter((p) => p.authorUid === user?.uid)
      if (!mine.length) {
        toast('Create a post first — then you can feature it', { tone: 'warning' })
        return
      }
      targetId = mine[0].postId
    }
    setRedeeming(r.id)
    try {
      const idempotencyKey = `redeem_${r.id}_${Date.now()}_${Math.random().toString(36).slice(2, 10)}`
      const res = await spendCredits(r.spendKey, targetId, { idempotencyKey })
      if (!res?.ok) {
        if (res?.code === 'insufficient_funds') {
          toast('Not enough credits', { tone: 'warning' })
        } else {
          toast(res?.message || 'Could not redeem reward', { tone: 'warning' })
        }
        return
      }
      toast(`Redeemed: ${r.name}${res.duplicate ? ' (already applied)' : ' — unlocked!'}`, { tone: 'success' })
    } catch (err) {
      toast(errMessage(err, 'Could not redeem reward'), { tone: 'warning' })
    } finally {
      setRedeeming('')
    }
  }

  // Daily login bonus via the trusted server (server enforces once-per-day).
  const dailyLogin = async () => {
    if (claimingDaily) return
    setClaimingDaily(true)
    try {
      const { awarded, streak, streakBonus } = await earnCredits('daily_login')
      if (!awarded) {
        toast('Already claimed today! Come back tomorrow.', { tone: 'warning' })
        return
      }
      if (streakBonus) {
        toast(`🔥 ${streak}-day streak! +${awarded} credits`, { tone: 'success', icon: Coins })
      } else {
        toast(`+${awarded} daily credits — ${streak} day streak 🔥`, { icon: Coins })
      }
    } catch (err) {
      toast(errMessage(err, 'Could not claim daily bonus — try again'), { tone: 'warning' })
    } finally {
      setClaimingDaily(false)
    }
  }

  const now = Date.now()

  return (
    <div className="mx-auto w-full max-w-3xl">
      <div className="mb-5 flex items-center justify-between">
        <h1 className="font-display text-xl font-bold text-white">Credits Dashboard</h1>
        <div className="flex gap-1 rounded-xl border border-border p-1" style={{ background: 'rgba(20,33,61,0.6)' }}>
          <button
            onClick={() => setTab('overview')}
            className={`rounded-input px-4 py-1.5 text-sm font-semibold transition-all ${
              tab === 'overview' ? 'bg-primary text-black shadow-glow-sm' : 'text-text-muted hover:text-white'
            }`}>
            Overview
          </button>
          <button
            onClick={() => setTab('history')}
            className={`rounded-input px-4 py-1.5 text-sm font-semibold transition-all ${
              tab === 'history' ? 'bg-primary text-black shadow-glow-sm' : 'text-text-muted hover:text-white'
            }`}>
            History
          </button>
        </div>
      </div>

      {/* Balance card */}
      <div
        className="mb-5 overflow-hidden rounded-2xl border border-primary/25 p-5"
        style={{ background: 'linear-gradient(135deg, rgba(252,163,17,0.1) 0%, rgba(20,33,61,0.95) 100%)' }}
      >
        <div className="flex items-center justify-between">
          <div>
            <p className="text-sm text-text-muted">Your balance</p>
            <p className="flex items-center gap-2 font-display text-5xl font-extrabold text-primary mt-1">
              <Coins size={34} />
              <span title={String(user?.credits ?? 0)}>{formatNum(user?.credits ?? 0)}</span>
            </p>
            <p className="mt-1 text-xs text-text-muted">credits available to spend</p>
          </div>
          <div className="flex flex-col items-end gap-2">
            <button onClick={dailyLogin} disabled={claimingDaily} className="btn-ghost text-sm disabled:opacity-60">
              <Plus size={14} /> {claimingDaily ? 'Claiming…' : 'Claim daily (+5)'}
            </button>
            {(user?.loginStreak || 0) > 0 && (
              <p className="text-right text-xs text-text-muted">
                🔥 {user.loginStreak}-day streak
                {user.loginStreak % 7 === 0
                  ? ' — 7-day bonus earned!'
                  : ` — ${7 - (user.loginStreak % 7)} days to +100 bonus`}
              </p>
            )}
          </div>
        </div>
      </div>

      {tab === 'history' ? (
        <div className="card">
          <h2 className="mb-3 flex items-center gap-2 font-display text-sm font-bold text-white">
            <span className="h-1 w-4 rounded-full bg-primary" /> Transaction History
          </h2>
          <div className="space-y-2">
            {log.length === 0
              ? <p className="py-6 text-center text-sm text-text-muted">No transactions yet.</p>
              : log.map((tx) => (
                <div key={tx.id} className="flex items-center justify-between rounded-input border border-border px-3 py-2.5 text-sm"
                  style={{ background: 'rgba(13,22,40,0.5)' }}>
                  <span className="text-text-muted">{tx.description}</span>
                  <span className={tx.amount > 0 ? 'font-bold text-success' : 'font-bold text-danger'}>
                    {tx.amount > 0 ? '+' : ''}{tx.amount}
                  </span>
                </div>
              ))
            }
          </div>
        </div>
      ) : (
        <>
          <div className="card mb-5">
            <h2 className="mb-1 flex items-center gap-1.5 font-display text-sm font-bold"><Gift size={15} /> Refer &amp; Earn</h2>
            <p className="mb-3 text-xs text-text-muted">
              Share your link — you both get <b className="text-warning">+150 credits</b> on signup,
              plus <b className="text-warning">+50</b> when they make their first post.
            </p>
            <div className="flex gap-2">
              <input className="input font-mono text-xs" readOnly value={refLink} />
              <button onClick={copy} className="btn-primary shrink-0">
                {copied ? <><Check size={15} /> Copied</> : <><Copy size={15} /> Copy</>}
              </button>
            </div>
          </div>

          <div className="grid gap-5 md:grid-cols-2">
            <div className="card">
              <h2 className="mb-4 flex items-center gap-2 font-display text-sm font-bold text-white">
                <span className="h-1 w-4 rounded-full bg-primary" /> Earn Credits
              </h2>
              <ul className="space-y-2.5 text-sm">
                {EARN_RULES.map((r) => (
                  <li key={r.action} className="flex items-center justify-between">
                    <span className="text-text-muted">{r.action}</span>
                    <span className="font-bold text-primary">+{r.amount}</span>
                  </li>
                ))}
              </ul>
            </div>

            <div className="card">
              <h2 className="mb-1 flex items-center gap-2 font-display text-sm font-bold text-white">
                <Trophy size={14} className="text-primary" /> Top Developers
              </h2>
              <p className="mb-3 text-[11px] text-text-muted">Ranked by total credits</p>
              <ol className="space-y-3">
                {leaderboard.length === 0 && <li className="text-xs text-text-muted">No developers yet.</li>}
                {leaderboard.map((row) => (
                  <li key={row.user.uid || row.rank} className="flex items-center gap-2 text-sm">
                    <span className={`w-5 text-center text-xs font-bold ${
                      row.rank <= 3 ? 'text-primary' : 'text-text-muted'
                    }`}>
                      {row.rank === 1 ? '🥇' : row.rank === 2 ? '🥈' : row.rank === 3 ? '🥉' : row.rank}
                    </span>
                    <Avatar src={row.user.avatar} alt={row.user.displayName} size={28} />
                    <span className="flex-1 truncate text-text-secondary">{row.user.displayName}</span>
                    <span className="flex items-center gap-1 text-xs font-bold text-primary">
                      <Coins size={12} /> {formatNum(row.credits)}
                    </span>
                  </li>
                ))}
              </ol>
            </div>
          </div>

          <h2 className="mb-3 mt-6 flex items-center gap-2 font-display text-sm font-bold text-white">
            <span className="h-1 w-4 rounded-full bg-primary" /> Rewards Shop
          </h2>
          <div className="grid gap-3 sm:grid-cols-2 lg:grid-cols-3">
            {REWARDS.map((r) => {
              const Icon = REWARD_ICONS[r.icon] || Coins
              const affordable = (user?.credits ?? 0) >= r.cost
              const owned = isOwned(r, user, now)
              const busy = redeeming === r.id
              return (
                <div key={r.id} className="card flex flex-col group transition-all hover:border-primary/30">
                  <span
                    className="grid h-11 w-11 place-items-center rounded-xl"
                    style={{ background: 'rgba(252,163,17,0.1)', border: '1px solid rgba(252,163,17,0.2)' }}
                  >
                    <Icon size={20} className="text-primary" />
                  </span>
                  <p className="mt-3 font-bold text-white text-sm">{r.name}</p>
                  <p className="flex-1 text-xs text-text-muted mt-1">{r.desc}</p>
                  <button
                    onClick={() => redeem(r)}
                    disabled={!affordable || owned || !!redeeming}
                    className={`mt-4 ${
                      owned ? 'btn-ghost opacity-60 cursor-default' : affordable ? 'btn-primary' : 'btn-ghost'
                    } w-full justify-center text-xs`}
                  >
                    <Coins size={13} />
                    {owned ? 'Owned' : busy ? 'Redeeming…' : `${r.cost} credits`}
                  </button>
                </div>
              )
            })}
          </div>
        </>
      )}
    </div>
  )
}
