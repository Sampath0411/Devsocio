import { useEffect, useState } from 'react'
import { AnimatePresence, motion } from 'framer-motion'
import { Link, useNavigate } from 'react-router-dom'
import { useStore } from '../store/useStore'
import { useToast } from '../components/Toast'
import { Avatar, StackPill, AIBadge, AILoader, EmptyState, FounderBadge, FounderName } from '../components/ui'
import { subscribeIdeas, createIdea, requestCollab, deleteIdea } from '../lib/db'
import { isFounder } from '../lib/auth'
import { checkContent } from '../lib/filter'
import { scoreIdea } from '../lib/ai'
import { errMessage } from '../lib/api'
import { timeAgo } from '../lib/time'
import { Coins, MessageCircle, Handshake, Lightbulb, Check, Circle, Trash2, Crown } from '../components/icons'

const SORTS = ['Newest', 'Most Invested', 'AI Score', 'Most Discussed']

function ScoreRing({ score }) {
  const n = Number(score)
  const valid = Number.isFinite(n)
  const safe = valid ? Math.max(0, Math.min(10, n)) : 0
  const pct = safe * 10
  return (
    <div
      className="grid h-14 w-14 shrink-0 place-items-center rounded-full text-sm font-bold"
      style={{ background: `conic-gradient(#FCA311 ${pct}%, #1A2B4E ${pct}%)` }}
    >
      <span
        className="grid h-11 w-11 place-items-center rounded-full text-primary font-extrabold"
        style={{ background: '#0D1628' }}
      >
        {valid ? safe.toFixed(1) : '—'}
      </span>
    </div>
  )
}

export function IdeaCard({ idea, onInvest, onCollab }) {
  const strengths = idea.strengths || []
  const weaknesses = idea.weaknesses || []
  const competitors = idea.competitors || []
  const toast = useToast()
  const firebaseUser = useStore((s) => s.firebaseUser)
  const isAdmin = useStore((s) => s.isAdmin)
  const users = useStore((s) => s.users)
  const authorUid = idea.authorUid || idea.author?.uid
  const authorUser = users.find((u) => u.uid === authorUid || u.username === idea.author?.username)
  const authorFounder = isFounder(authorUser)
  const canDelete = !!firebaseUser && (firebaseUser.uid === authorUid || isAdmin)

  const removeIdea = async () => {
    try {
      await deleteIdea(idea.ideaId)
      toast('Idea deleted', { tone: 'success' })
    } catch {
      toast('Could not delete idea', { tone: 'warning' })
    }
  }

  return (
    <motion.div
      initial={{ opacity: 0, y: 16 }}
      animate={{ opacity: 1, y: 0 }}
      whileHover={{ y: -2 }}
      className="post-card space-y-3"
    >
      <div className="flex items-start gap-3">
        <Link to={`/profile/${idea.author?.username}`}>
          <Avatar src={idea.author?.avatar} alt={idea.author?.displayName} size={40} founder={authorFounder} />
        </Link>
        <div className="flex-1">
          <h3 className="font-display text-lg font-bold leading-tight">{idea.title}</h3>
          <p className="flex items-center gap-1 text-xs text-text-muted">
            by{' '}
            {authorFounder
              ? <FounderName>@{idea.author?.username}</FounderName>
              : <>@{idea.author?.username}</>}
            {authorFounder && <Crown size={11} fill="currentColor" className="text-[#FFD66B]" />}
            {authorFounder && <FounderBadge />}
            <span>· {timeAgo(idea.createdAt) || 'now'}</span>
          </p>
        </div>
        {canDelete && (
          <button onClick={removeIdea} title="Delete idea"
            className="grid h-8 w-8 place-items-center rounded-input border border-border text-text-muted hover:border-danger hover:text-danger">
            <Trash2 size={14} />
          </button>
        )}
        <ScoreRing score={idea.aiScore} />
      </div>

      <p className="text-sm text-text-primary">{idea.body}</p>
      <div className="flex flex-wrap gap-1.5">{(idea.tags || []).map((t) => <StackPill key={t} name={t} />)}</div>

      <div className="rounded-card border border-primary/25 bg-primary/[0.06] p-3 text-sm">
        <AIBadge>AI Idea Analysis</AIBadge>
        <div className="mt-2 grid gap-3 sm:grid-cols-2">
          <div>
            <p className="mb-1 text-xs font-semibold text-success">Strengths</p>
            <ul className="space-y-1 text-text-muted">
              {strengths.map((s) => (
                <li key={s} className="flex items-start gap-1.5"><Check size={13} className="mt-0.5 shrink-0 text-success" /> {s}</li>
              ))}
            </ul>
          </div>
          <div>
            <p className="mb-1 text-xs font-semibold text-danger">Weaknesses</p>
            <ul className="space-y-1 text-text-muted">
              {weaknesses.map((w) => (
                <li key={w} className="flex items-start gap-1.5"><Circle size={6} fill="currentColor" strokeWidth={0} className="mt-1.5 shrink-0 text-danger" /> {w}</li>
              ))}
            </ul>
          </div>
        </div>
        {competitors.length > 0 && (
          <p className="mt-2 text-xs text-text-muted">
            <span className="font-semibold text-text-primary">Similar:</span> {competitors.join(', ')}
          </p>
        )}
      </div>

      <div className="flex items-center gap-4 border-t border-border pt-3 text-sm">
        <span className="flex items-center gap-1.5 font-bold text-primary">
          <Coins size={15} /> {idea.invested || 0}
        </span>
        <span className="flex items-center gap-1.5 text-text-muted">
          <MessageCircle size={15} /> {idea.comments || 0}
        </span>
        <button onClick={onInvest} className="btn-ghost ml-auto !py-1.5 !px-3 text-xs">
          <Coins size={14} /> Invest 50
        </button>
        <button onClick={onCollab} className="btn-primary !py-1.5 !px-3 text-xs">
          <Handshake size={14} /> Collab
        </button>
      </div>
    </motion.div>
  )
}

export default function Ideas() {
  const toast = useToast()
  const navigate = useNavigate()
  const user = useStore((s) => s.user)
  const spendCredits = useStore((s) => s.spendCredits)
  const [ideas, setIdeas] = useState([])
  const [sort, setSort] = useState('AI Score')
  const [draft, setDraft] = useState('')
  const [analyzing, setAnalyzing] = useState(false)
  const [investing, setInvesting] = useState(false)

  useEffect(() => {
    const unsub = subscribeIdeas(setIdeas)
    return () => unsub && unsub()
  }, [])

  const collab = async (idea) => {
    if (!idea.author?.uid || idea.author.uid === user?.uid) return
    try {
      await requestCollab(user, idea.author, idea.title)
      toast(`Collab request sent for "${idea.title}"`, { tone: 'success', icon: Handshake })
      navigate(`/messages/${idea.author.uid}`)
    } catch {
      toast('Could not send collab request', { tone: 'warning' })
    }
  }

  const sorted = [...ideas].sort((a, b) => {
    if (sort === 'AI Score') return (b.aiScore || 0) - (a.aiScore || 0)
    if (sort === 'Most Invested') return (b.invested || 0) - (a.invested || 0)
    if (sort === 'Most Discussed') return (b.comments || 0) - (a.comments || 0)
    return 0
  })

  const invest = async (idea) => {
    if (investing) return
    setInvesting(true)
    try {
      // Atomic server-side: debit 50 credits + bump idea.invested together.
      const res = await spendCredits('invest_idea', idea.ideaId)
      if (!res?.ok) {
        if (res?.code === 'insufficient_funds') toast('Not enough credits to invest', { tone: 'warning' })
        else toast(res?.message || 'Could not invest — try again', { tone: 'warning' })
        return
      }
      toast(`Invested 50 credits in "${idea.title}"`, { icon: Coins })
    } finally {
      setInvesting(false)
    }
  }

  // Post an idea: real AI score + strengths/weaknesses, then persist to Firestore.
  const analyze = async () => {
    const body = draft.trim()
    if (!body || analyzing) return
    if (body.length >= 4000) {
      toast('Idea is too long (max 4000 characters)', { tone: 'warning' })
      return
    }
    if (!checkContent(body).clean) {
      toast('Idea blocked — contains inappropriate language', { tone: 'warning' })
      return
    }
    if (!user?.uid) return
    setAnalyzing(true)
    try {
      const ai = await scoreIdea(body)
      const title = body.split(/[.\n]/)[0].slice(0, 100).trim() || 'New idea'
      await createIdea({
        title,
        body,
        author: {
          uid: user.uid,
          username: user.username,
          displayName: user.displayName,
          avatar: user.avatar,
        },
        authorUid: user.uid,
        aiScore: Number(Math.max(0, Math.min(10, Number(ai.score) || 0)).toFixed(1)),
        strengths: ai.strengths,
        weaknesses: ai.weaknesses,
        competitors: ai.competitors,
        tags: user.techStack?.slice(0, 2) || [],
      })
      setDraft('')
      toast('Idea posted — AI score generated!', { icon: Lightbulb })
    } catch (err) {
      toast(`Could not post idea: ${errMessage(err, 'AI scoring failed — try again')}`, { tone: 'warning' })
    } finally {
      setAnalyzing(false)
    }
  }

  return (
    <div className="mx-auto w-full max-w-2xl">
      <h1 className="mb-1 font-display text-xl font-bold">Ideas Board</h1>
      <p className="mb-4 text-sm text-text-muted">Drop an idea, get an instant AI market score, find a co-founder.</p>

      <div className="card mb-5 space-y-3">
        <textarea className="input min-h-[80px] resize-none" placeholder="Describe your startup or project idea…"
          maxLength={4000} value={draft} onChange={(e) => setDraft(e.target.value)} />
        <div className="flex items-center justify-between">
          {analyzing ? <AILoader label="Scoring your idea…" /> : <span className="text-xs text-text-muted">AI gives market score + 3 strengths + 3 weaknesses</span>}
          <button onClick={analyze} disabled={!draft.trim() || analyzing} className="btn-primary !py-2">
            <Lightbulb size={15} /> Post Idea
          </button>
        </div>
      </div>

      <div className="mb-4 flex flex-wrap gap-2">
        {SORTS.map((s) => (
          <button key={s} onClick={() => setSort(s)}
            className={`pill border transition-all ${
              sort === s
                ? 'border-primary bg-primary/15 text-primary shadow-glow-sm'
                : 'border-border text-text-muted hover:border-primary/40 hover:text-white'
            }`}>
            {s}
          </button>
        ))}
      </div>

      <div className="space-y-4">
        <AnimatePresence>
          {sorted.map((idea) => (
            <IdeaCard key={idea.ideaId} idea={idea} onInvest={() => invest(idea)} onCollab={() => collab(idea)} />
          ))}
        </AnimatePresence>
        {sorted.length === 0 && (
          <EmptyState icon={Lightbulb} title="No ideas yet — post the first one above and get an instant AI score." />
        )}
      </div>
    </div>
  )
}
