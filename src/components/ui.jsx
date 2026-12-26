import { motion } from 'framer-motion'
import { STACK_COLORS, DEV_LEVELS } from '../data/mock'
import { PLATFORM_LABEL } from '../lib/links'
import { isFounder } from '../lib/auth'
import { isSafeImageUrl } from '../lib/url'
import { Heart, Sparkles, Circle, BadgeCheck, Shield, GithubMark, Link2, Crown } from './icons'

// ---------- Social links row (icon auto-detected from the URL) ----------
const PLATFORM_ICON = {
  github: GithubMark,
  // lucide doesn't ship brand glyphs for all of these, so use a link glyph
  // tinted per-platform; GitHub keeps its brand mark.
}
// Tints are tuned to stay AA-readable as text on white/paper.
const PLATFORM_COLOR = {
  github: '#161513', linkedin: '#0A66C2', twitter: '#0C7ABF',
  instagram: '#C2185B', youtube: '#CC0000', devto: '#57534E', portfolio: '#0F766E', link: '#0F766E',
}

// SECURITY: Only allow safe URL schemes to prevent javascript: / data: XSS.
function isSafeUrl(url) {
  if (!url) return false
  try {
    const parsed = new URL(url)
    return ['http:', 'https:'].includes(parsed.protocol)
  } catch {
    return false
  }
}

export function SocialLinks({ links }) {
  const entries = Object.values(links || {}).filter((l) => l && l.url && isSafeUrl(l.url))
  if (!entries.length) return null
  return (
    <div className="mt-3 flex flex-wrap items-center gap-2">
      {entries.map((l) => {
        const Icon = PLATFORM_ICON[l.platform] || Link2
        const color = PLATFORM_COLOR[l.platform] || '#0F766E'
        return (
          <a key={l.platform + l.url} href={l.url} target="_blank" rel="noopener noreferrer"
            className="pill border border-border bg-surface transition-colors hover:border-primary/40 hover:bg-primary-tint"
            style={{ color }}
            title={PLATFORM_LABEL[l.platform] || 'Link'}>
            <Icon size={13} /> {l.handle || PLATFORM_LABEL[l.platform]}
          </a>
        )
      })}
    </div>
  )
}

// ---------- Verified tick (cobalt) + moderator badge (PRD §5.2 / §7.4) ----------
export function VerifiedTick({ size = 16 }) {
  return (
    <span title="Verified" className="inline-grid place-items-center align-middle" style={{ color: '#2743F0' }}>
      <BadgeCheck size={size} fill="currentColor" stroke="#FFFFFF" strokeWidth={2.2} />
    </span>
  )
}

export function ModBadge() {
  return (
    <span className="pill border border-success/30 bg-success-tint text-success" title="Moderator">
      <Shield size={11} /> Mod
    </span>
  )
}

// ---------- Founder / Owner badge — the platform owner, shown to everyone ----------
export function FounderBadge({ size = 11 }) {
  return (
    <span
      className="pill border font-semibold"
      style={{
        color: '#B45309',
        borderColor: 'rgba(180,83,9,0.28)',
        background: 'linear-gradient(90deg, rgba(255,90,43,0.14), rgba(180,83,9,0.10))',
      }}
      title="Founder · DevSocio Owner"
    >
      <Crown size={size} fill="currentColor" /> Founder
    </span>
  )
}

// A warm gradient treatment for the owner's display name (readable on paper).
export function FounderName({ children, className = '' }) {
  return (
    <span
      className={`bg-clip-text font-bold text-transparent ${className}`}
      style={{ backgroundImage: 'linear-gradient(90deg,#D9410F,#B45309)' }}
    >
      {children}
    </span>
  )
}

// Name + inline badges, reused across cards/profile. The owner gets a warm
// name, a crown, and the Founder badge so every user can recognise them.
export function NameWithBadges({ user, className = '' }) {
  const founder = isFounder(user)
  return (
    <span className={`inline-flex items-center gap-1 ${className}`}>
      {founder ? <FounderName>{user?.displayName}</FounderName> : user?.displayName}
      {founder && <Crown size={14} fill="currentColor" className="text-accent" />}
      {user?.verified && <VerifiedTick size={15} />}
      {user?.moderator && !founder && <Shield size={13} className="text-success" />}
    </span>
  )
}

// ---------- Tech-stack pill (PRD §3.2.1) ----------
export function StackPill({ name }) {
  const color = STACK_COLORS[name] || '#57534E'
  return (
    <span
      className="pill border"
      style={{ color, borderColor: `${color}2e`, backgroundColor: `${color}0f` }}
    >
      {name}
    </span>
  )
}

// ---------- Dev-level badge (PRD §3.2.1) ----------
export function LevelBadge({ level }) {
  const l = DEV_LEVELS[level] || DEV_LEVELS.Builder
  return (
    <span
      className="pill border font-semibold"
      style={{ color: l.color, borderColor: `${l.color}33`, backgroundColor: `${l.color}10` }}
    >
      <Circle size={7} fill="currentColor" strokeWidth={0} />
      {level}
    </span>
  )
}

// ---------- AI Generated badge (PRD §4.3) ----------
export function AIBadge({ children }) {
  return (
    <span className="pill border border-primary/20 bg-primary-tint text-primary">
      <Sparkles size={11} />
      {children || 'AI Analysis'}
    </span>
  )
}

export function Avatar({ src, alt, size = 40, ring, founder }) {
  const fallback = `https://api.dicebear.com/7.x/pixel-art/svg?seed=${encodeURIComponent(alt || 'default')}&backgroundColor=EDF0FE`
  const img = (
    <img
      src={isSafeImageUrl(src) ? src : fallback}
      alt={alt}
      width={size}
      height={size}
      style={{ width: size, height: size }}
      className={`rounded-full bg-surface-2 object-cover shrink-0 ${
        ring ? 'ring-2 ring-primary ring-offset-2 ring-offset-bg' : ''
      }`}
      onError={(e) => { e.target.src = fallback }}
    />
  )
  // Owner gets a warm gradient ring around the avatar, visible to everyone.
  if (founder) {
    return (
      <span
        className="inline-grid shrink-0 place-items-center rounded-full p-[2px]"
        style={{ background: 'linear-gradient(135deg,#FF5A2B,#B45309)' }}
      >
        {img}
      </span>
    )
  }
  return img
}

// ---------- Loaders (PRD §6.5) ----------

// §6.5.5 — infinite scroll: 3 bouncing dots
export function BouncingDots() {
  return (
    <div className="flex items-center justify-center gap-1.5 py-6">
      {[0, 1, 2].map((i) => (
        <span
          key={i}
          className="h-2 w-2 rounded-full bg-primary/70 animate-bounce-dot"
          style={{ animationDelay: `${i * 0.16}s` }}
        />
      ))}
    </div>
  )
}

// §6.5.2 — feed skeleton card
export function PostSkeleton() {
  return (
    <div className="card space-y-3">
      <div className="flex items-center gap-3">
        <div className="skeleton h-11 w-11 rounded-full" />
        <div className="flex-1 space-y-2">
          <div className="skeleton h-3 w-32" />
          <div className="skeleton h-2.5 w-20" />
        </div>
      </div>
      <div className="skeleton h-3 w-full" />
      <div className="skeleton h-3 w-4/5" />
      <div className="skeleton h-40 w-full rounded-card" />
    </div>
  )
}

// §6.5.3 — AI processing loader: pulsing cobalt ring
export function AILoader({ label = 'Thinking…' }) {
  return (
    <div className="flex items-center gap-2.5 text-sm text-text-muted">
      <span className="relative flex h-5 w-5 items-center justify-center">
        <span className="absolute h-5 w-5 rounded-full bg-primary/30 animate-pulse-ring" />
        <span className="h-2.5 w-2.5 rounded-full bg-primary" />
      </span>
      {label}
    </div>
  )
}

// ---------- Heart like button w/ particle burst (PRD §6.6) ----------
export function LikeButton({ liked, count, onToggle }) {
  return (
    <button
      onClick={onToggle}
      className={`group relative flex min-h-[36px] items-center gap-1.5 rounded-input px-2.5 py-1.5 transition-all ${
        liked ? 'text-accent bg-accent-tint' : 'text-text-muted hover:text-accent hover:bg-surface-2'
      }`}
      aria-pressed={liked}
      aria-label="Like"
    >
      <span className="relative">
        <motion.span
          key={liked ? 'on' : 'off'}
          initial={{ scale: 1 }}
          animate={liked ? { scale: [1, 1.4, 1] } : { scale: 1 }}
          transition={{ duration: 0.35 }}
          className="block"
        >
          <Heart size={18} fill={liked ? 'currentColor' : 'none'} />
        </motion.span>
        {liked && (
          <span className="pointer-events-none absolute inset-0">
            {[...Array(5)].map((_, i) => (
              <span
                key={i}
                className="absolute left-1/2 top-0 animate-float-up text-accent"
                style={{ transform: `translateX(${(i - 2) * 7}px)`, animationDelay: `${i * 40}ms` }}
              >
                <Heart size={8} fill="currentColor" />
              </span>
            ))}
          </span>
        )}
      </span>
      <span className="text-sm tabular-nums font-medium">{count}</span>
    </button>
  )
}

// ---------- Empty state (PRD §6.7) ----------
export function EmptyState({ icon: Icon, title, cta, onCta }) {
  return (
    <div className="flex flex-col items-center gap-3 rounded-card border border-dashed border-border bg-surface/60 px-6 py-14 text-center">
      {Icon && (
        <div className="mb-1 grid h-14 w-14 place-items-center rounded-2xl border border-primary/15 bg-primary-tint">
          <Icon size={24} className="text-primary" />
        </div>
      )}
      <p className="max-w-xs text-sm font-medium text-text-muted">{title}</p>
      {cta && (
        <button className="btn-primary mt-1" onClick={onCta}>
          {cta}
        </button>
      )}
    </div>
  )
}

// Decorative gradient block used as stand-in for legacy gradient posts.
export function GradientBlock({ variant = 'gradient-sky', label }) {
  const gradients = {
    'gradient-sky': 'linear-gradient(135deg, #2743F0 0%, #1C33C7 55%, #FF5A2B 100%)',
    'gradient-meme': 'linear-gradient(135deg, #FF5A2B 0%, #B45309 100%)',
    'gradient-default': 'linear-gradient(135deg, #161513 0%, #2743F0 100%)',
  }
  return (
    <div
      className="flex h-52 w-full items-center justify-center rounded-card text-sm font-semibold tracking-wide text-white"
      style={{ background: gradients[variant] || gradients['gradient-default'] }}
    >
      {label}
    </div>
  )
}
