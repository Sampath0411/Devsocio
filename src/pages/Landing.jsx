import { useEffect, useRef, useState } from 'react'
import { Link } from 'react-router-dom'
import { motion, useInView } from 'framer-motion'
import { POST_TYPES } from '../data/mock'
import { TYPE_META } from '../components/postTypes'
import DevSocioLogo from '../components/Logo'
import {
  Code2, Bot, Coins, Lightbulb, Rocket,
  Shield, ArrowRight, Check, Heart, Handshake,
  GithubMark, Zap, Star, Users, Download, Loader2, ExternalLink, Sparkles, MessageCircle,
} from '../components/icons'

// Animation helpers
const fadeUp = (delay = 0) => ({
  initial: { opacity: 0, y: 24 },
  whileInView: { opacity: 1, y: 0 },
  viewport: { once: true },
  transition: { duration: 0.5, delay, ease: [0.25, 0.46, 0.45, 0.94] },
})

// Animated counter hook
function useCounter(end, duration = 2) {
  const [count, setCount] = useState(0)
  const ref = useRef(null)
  const inView = useInView(ref, { once: true })

  useEffect(() => {
    if (!inView) return
    let start = 0
    const step = end / (duration * 60)
    const timer = setInterval(() => {
      start += step
      if (start >= end) { setCount(end); clearInterval(timer) }
      else setCount(Math.floor(start))
    }, 1000 / 60)
    return () => clearInterval(timer)
  }, [inView, end, duration])

  return { count, ref }
}

// Soft paper backdrop: hairline grid + a restrained cobalt wash.
function HeroBackground() {
  return (
    <div className="pointer-events-none absolute inset-0 overflow-hidden" aria-hidden="true">
      <div className="absolute inset-0 bg-grid opacity-70 [mask-image:radial-gradient(ellipse_at_top,black,transparent_72%)]" />
      <div
        className="absolute left-1/2 top-0 h-[520px] w-[900px] max-w-[140vw] -translate-x-1/2 opacity-70"
        style={{ background: 'radial-gradient(ellipse, rgba(39,67,240,0.12) 0%, transparent 68%)' }}
      />
      <div
        className="absolute -right-24 top-24 h-72 w-72 rounded-full opacity-50"
        style={{ background: 'radial-gradient(closest-side, rgba(255,90,43,0.14), transparent)' }}
      />
      <span className="absolute left-[6%] top-[14%] hidden font-mono text-xs text-primary/30 select-none lg:block">const</span>
      <span className="absolute right-[8%] top-[10%] hidden font-mono text-xs text-accent/40 select-none lg:block">npm i</span>
      <span className="absolute bottom-[16%] left-[10%] hidden font-mono text-xs text-text-muted/50 select-none lg:block">git push</span>
      <span className="absolute bottom-[22%] right-[12%] hidden font-mono text-xs text-primary/30 select-none lg:block">=&gt;</span>
    </div>
  )
}

// APK download button with 3-second countdown
function DownloadApkButton({ className = '' }) {
  const [countdown, setCountdown] = useState(null) // null | 3 | 2 | 1
  const APK_URL = 'https://github.com/Sampath0411/Devsocio/releases/download/Devsocio/Devsocio.apk'

  const handleDownload = () => {
    if (countdown !== null) return // already running
    setCountdown(3)
  }

  useEffect(() => {
    if (countdown === null) return
    if (countdown <= 0) {
      // Open the link
      window.open(APK_URL, '_blank', 'noopener,noreferrer')
      setCountdown(null)
      return
    }
    const timer = setTimeout(() => setCountdown((c) => c - 1), 1000)
    return () => clearTimeout(timer)
  }, [countdown])

  return (
    <motion.button
      onClick={handleDownload}
      whileHover={countdown === null ? { scale: 1.02 } : {}}
      whileTap={countdown === null ? { scale: 0.98 } : {}}
      disabled={countdown !== null}
      className={`btn inline-flex items-center gap-2 rounded-btn border border-success/35 bg-success-tint px-6 py-2.5 text-sm font-bold text-success transition-all hover:border-success/60 disabled:opacity-80 disabled:cursor-wait ${className}`}
    >
      {countdown === null ? (
        <>
          <Download size={16} />
          Download APK (Android)
        </>
      ) : (
        <>
          <Loader2 size={16} className="animate-spin" />
          Starting in {countdown}…
        </>
      )}
    </motion.button>
  )
}

// Download popup — shows app info + download CTA
function DownloadPopup({ open, onClose }) {
  const ref = useRef(null)

  // Close on outside click
  useEffect(() => {
    if (!open) return
    const handler = (e) => {
      if (ref.current && !ref.current.contains(e.target)) onClose()
    }
    document.addEventListener('mousedown', handler)
    return () => document.removeEventListener('mousedown', handler)
  }, [open, onClose])

  if (!open) return null

  return (
    <motion.div
      ref={ref}
      role="dialog"
      aria-label="Download the DevSocio app"
      initial={{ opacity: 0, y: 8, scale: 0.96 }}
      animate={{ opacity: 1, y: 0, scale: 1 }}
      exit={{ opacity: 0, y: 8, scale: 0.96 }}
      transition={{ duration: 0.2, ease: 'easeOut' }}
      className="absolute right-0 top-full z-50 mt-2 w-72 sm:w-80 rounded-card border border-border bg-surface p-5 shadow-lift"
    >
      {/* Close */}
      <button
        onClick={onClose}
        className="absolute right-3 top-3 grid h-7 w-7 place-items-center rounded-full text-text-muted hover:bg-surface-2 hover:text-text-primary transition-colors"
        aria-label="Close"
      >
        <span className="text-base leading-none">×</span>
      </button>

      {/* Header */}
      <div className="flex items-center gap-3 mb-3">
        <div className="grid h-10 w-10 shrink-0 place-items-center rounded-xl bg-primary text-white">
          <Download size={18} />
        </div>
        <div>
          <p className="font-display text-sm font-bold text-text-primary">DevSocio App</p>
          <p className="text-xs text-text-muted">Android APK</p>
        </div>
      </div>

      {/* Info */}
      <div className="space-y-1.5 text-xs text-text-secondary">
        <p className="flex items-center gap-1.5">
          <span className="text-success">✓</span> Latest stable release
        </p>
        <p className="flex items-center gap-1.5">
          <span className="text-success">✓</span> No ads · No tracking
        </p>
        <p className="flex items-center gap-1.5">
          <span className="text-success">✓</span> Works offline for saved posts
        </p>
        <p className="flex items-center gap-1.5">
          <span className="text-success">✓</span> Push notifications for collabs
        </p>
      </div>

      {/* Download CTA */}
      <div className="mt-4">
        <DownloadApkButton className="w-full justify-center" />
      </div>

      {/* Google Play link */}
      <a
        href="https://play.google.com/store/apps/details?id=com.devsocio.app"
        target="_blank"
        rel="noopener noreferrer"
        className="mt-3 flex w-full items-center justify-center gap-2 rounded-btn border border-border bg-bg px-4 py-2.5 text-sm font-semibold text-text-primary transition-all hover:border-primary/40 hover:bg-surface-2"
      >
        <svg width="16" height="16" viewBox="0 0 24 24" fill="currentColor" aria-hidden="true">
          <path d="M3.609 1.814L13.792 12 3.61 22.186a.996.996 0 0 1-.61-.92V2.734a1 1 0 0 1 .609-.92zm10.89 10.893l2.302 2.302-10.937 6.333 8.635-8.635zm3.199-3.198l2.807 1.626a1 1 0 0 1 0 1.73l-2.808 1.626L15.206 12l2.492-2.491zM5.864 2.658L16.8 8.99l-2.302 2.302-8.634-8.634z" />
        </svg>
        Get it on Google Play
        <ExternalLink size={12} className="text-text-muted" />
      </a>

      <p className="mt-2 text-center text-xs text-text-muted">
        ~15 MB · Requires Android 8+
      </p>
    </motion.div>
  )
}

// Animated stat counter
function StatCard({ value, suffix = '', label, delay }) {
  const numeric = parseInt(value.replace(/[^0-9]/g, ''))
  const { count, ref } = useCounter(numeric)
  return (
    <motion.div {...fadeUp(delay)} ref={ref} className="px-2 py-4 text-center sm:text-left">
      <p className="font-display text-3xl font-extrabold tracking-tight text-text-primary sm:text-4xl">
        {count.toLocaleString()}<span className="text-primary">{suffix}</span>
      </p>
      <p className="mt-1 text-xs font-medium text-text-muted">{label}</p>
    </motion.div>
  )
}

// Decorative product preview in the hero — a sample post card (static, not interactive).
function HeroPreview() {
  const avatar = 'https://api.dicebear.com/7.x/pixel-art/svg?seed=mayabuilds&backgroundColor=EDF0FE'
  return (
    <motion.div
      initial={{ opacity: 0, y: 28 }}
      animate={{ opacity: 1, y: 0 }}
      transition={{ duration: 0.6, delay: 0.18, ease: [0.25, 0.46, 0.45, 0.94] }}
      className="relative mx-auto w-full max-w-md"
      aria-hidden="true"
    >
      <div className="absolute -inset-3 -z-10 rounded-[28px] bg-primary/[0.07]" />
      <div className="post-card space-y-3 !shadow-lift">
        <div className="flex items-center gap-3">
          <img src={avatar} alt="" width={40} height={40} className="h-10 w-10 rounded-full bg-surface-2 object-cover" />
          <div className="min-w-0 flex-1">
            <p className="truncate text-sm font-semibold text-text-primary">Maya Chen</p>
            <p className="truncate text-xs text-text-muted">@mayabuilds · 2h</p>
          </div>
          <span className="pill border border-primary/25 bg-primary-tint text-primary">
            <Code2 size={12} /> Code Snippet
          </span>
        </div>

        <p className="text-sm leading-relaxed text-text-secondary">
          Shipped optimistic likes with Firestore today — 40 lines, zero jank.
        </p>

        <pre className="overflow-x-auto rounded-input bg-ink p-3.5 font-mono text-[12px] leading-relaxed text-paper">
          <code>{`const toggleLike = async (id) => {
  setLiked((s) => ({ ...s, [id]: !s[id] }))
  await updateDoc(doc(db, 'posts', id), { likes: inc(1) })
}`}</code>
        </pre>

        <div className="rounded-input border border-primary/20 bg-primary-tint/60 p-3">
          <p className="flex items-center gap-1.5 text-[11px] font-semibold text-primary">
            <Sparkles size={12} /> AI Analysis
          </p>
          <p className="mt-1 text-xs leading-relaxed text-text-secondary">
            Clean optimistic update; consider rolling back the local state in a catch block.
          </p>
        </div>

        <div className="flex items-center gap-4 border-t border-border pt-2.5 text-xs font-medium text-text-muted">
          <span className="flex items-center gap-1.5 text-accent"><Heart size={15} fill="currentColor" /> 128</span>
          <span className="flex items-center gap-1.5"><MessageCircle size={15} /> 24</span>
          <span className="ml-auto pill border border-success/30 bg-success-tint text-success">+10 credits</span>
        </div>
      </div>

      {/* Floating chips */}
      <div className="absolute -right-3 -top-4 hidden rounded-card border border-border bg-surface px-3 py-2 text-xs font-semibold text-text-primary shadow-card sm:flex sm:items-center sm:gap-1.5">
        <span className="grid h-6 w-6 place-items-center rounded-full bg-accent-tint text-accent-dark"><Coins size={13} /></span>
        Earn while you build
      </div>
      <div className="absolute -bottom-5 -left-3 hidden rounded-card border border-border bg-surface px-3 py-2 text-xs font-semibold text-text-primary shadow-card sm:flex sm:items-center sm:gap-1.5">
        <span className="grid h-6 w-6 place-items-center rounded-full bg-primary-tint text-primary"><Handshake size={13} /></span>
        Collab request accepted
      </div>
    </motion.div>
  )
}

const FEATURES = [
  {
    icon: Code2,
    title: 'Code-First Feed',
    desc: 'Share code snippets with syntax highlighting, project demos, technical opinions, and dev memes — all in a feed designed for how developers actually communicate.',
    color: '#2743F0',
    span: 'lg:col-span-4',
    large: true,
  },
  {
    icon: Bot,
    title: 'AI-Powered Feedback',
    desc: 'Every post gets instant AI analysis: code quality scores, readability metrics, market viability for startup ideas, and constructive suggestions.',
    color: '#6D28D9',
    span: 'lg:col-span-2',
  },
  {
    icon: Coins,
    title: 'Earn While You Build',
    desc: 'Credits system rewards quality contributions. Ship code, get likes, hit milestones, refer friends — all earn real platform credits.',
    color: '#B45309',
    span: 'lg:col-span-2',
  },
  {
    icon: Lightbulb,
    title: 'Ideas → MVP Pipeline',
    desc: 'Drop startup ideas on the Ideas Board. Get AI market scoring, find technical co-founders, and receive investment from the community.',
    color: '#D9410F',
    span: 'lg:col-span-2',
  },
  {
    icon: Handshake,
    title: 'Smart Collaboration',
    desc: 'AI-powered collab matching finds developers with complementary skills. Open a collab request, and earn bonus credits when you build together.',
    color: '#0B7A45',
    span: 'lg:col-span-2',
  },
  {
    icon: Shield,
    title: 'Built for Developers',
    desc: 'Markdown support, code block syntax highlighting, GitHub integration, tech stack tags, developer levels — everything you expect, nothing you don\'t.',
    color: '#0F766E',
    span: 'lg:col-span-6',
    wide: true,
  },
]

const HOW_IT_WORKS = [
  { step: '01', title: 'Create your dev profile', desc: 'Showcase your tech stack, GitHub repos, dev level, and portfolio — not a generic resume.' },
  { step: '02', title: 'Share & get AI feedback', desc: 'Post code, projects, ideas, or opinions. AI analyzes every post for quality, humor, and market fit.' },
  { step: '03', title: 'Connect & collaborate', desc: 'AI matches you with complementary developers. Open collab requests and build together.' },
  { step: '04', title: 'Earn credits & grow', desc: 'Quality contributions earn credits. Unlock premium features, climb the leaderboard, get highlighted.' },
]

const TESTIMONIALS = [
  { name: 'Priya S.', role: 'Full-Stack Developer', text: 'DevSocio replaced LinkedIn and GitHub for me. I found my co-founder through the Ideas Board. The AI feedback on my React code actually helped me ship faster.' },
  { name: 'Alex M.', role: 'CS Student & Builder', text: 'As a student, the credits system is genius. I earn by sharing my learning journey, and the community is incredibly supportive. Way better than Twitter for devs.' },
  { name: 'Jordan K.', role: 'Senior Backend Engineer', text: 'Finally a social platform that speaks dev. Code blocks with proper syntax highlighting, AI code reviews, and zero corporate fluff. This is where I hang out now.' },
]

const FOOTER_PRODUCT = [
  { to: '/feed', label: 'Feed' },
  { to: '/explore', label: 'Explore' },
  { to: '/ideas', label: 'Ideas Board' },
  { to: '/credits', label: 'Credits' },
]

export default function Landing() {
  const [showDownload, setShowDownload] = useState(false)

  return (
    <div className="min-h-screen overflow-x-clip bg-bg text-text-primary">

      {/* ── HEADER ── */}
      <header className="sticky top-0 z-40 border-b border-border bg-bg">
        <div className="mx-auto flex h-16 max-w-7xl items-center justify-between gap-4 px-5">
          <Link to="/" aria-label="DevSocio home">
            <DevSocioLogo size="md" />
          </Link>

          <nav className="hidden items-center gap-7 text-sm font-medium text-text-secondary md:flex" aria-label="Landing">
            <a href="#features" className="hover:text-primary transition-colors">Features</a>
            <a href="#how-it-works" className="hover:text-primary transition-colors">How It Works</a>
            <a href="#community" className="hover:text-primary transition-colors">Community</a>
          </nav>

          <div className="flex items-center gap-2 sm:gap-3">
            {/* Download button + popup */}
            <div className="relative">
              <button
                onClick={() => setShowDownload((v) => !v)}
                className="hidden items-center gap-1.5 rounded-btn px-2.5 py-2 text-sm font-medium text-text-secondary hover:bg-surface-2 hover:text-primary sm:inline-flex transition-colors"
                aria-label="Download app"
                aria-haspopup="dialog"
                aria-expanded={showDownload}
              >
                <Download size={14} />
                Download
              </button>
              <DownloadPopup open={showDownload} onClose={() => setShowDownload(false)} />
            </div>
            <Link
              to="/login"
              className="hidden rounded-btn px-2.5 py-2 text-sm font-medium text-text-secondary hover:bg-surface-2 hover:text-primary transition-colors sm:inline-flex"
            >
              Log in
            </Link>
            <motion.div whileHover={{ scale: 1.03 }} whileTap={{ scale: 0.97 }}>
              <Link to="/signup" className="btn-primary !px-5 !py-2 text-sm">
                Join Free
              </Link>
            </motion.div>
          </div>
        </div>
      </header>

      <main>
        {/* ── HERO ── */}
        <section className="relative mx-auto max-w-7xl px-5 pb-16 pt-14 sm:pt-20">
          <HeroBackground />

          <div className="relative grid items-center gap-14 lg:grid-cols-[1.05fr_0.95fr] lg:gap-10">
            <div className="text-center lg:text-left">
              {/* Live badge */}
              <motion.div
                initial={{ opacity: 0, y: 12 }}
                animate={{ opacity: 1, y: 0 }}
                className="inline-flex items-center gap-2 rounded-full border border-border bg-surface px-3.5 py-1.5 text-xs font-semibold text-text-secondary shadow-card"
              >
                <span className="relative flex h-2 w-2">
                  <span className="absolute inline-flex h-full w-full animate-ping rounded-full bg-success opacity-60" />
                  <span className="relative inline-flex h-2 w-2 rounded-full bg-success" />
                </span>
                Now in Public Beta — Join developers worldwide
              </motion.div>

              {/* Main headline */}
              <h1 className="mt-6 font-display text-[2.6rem] font-extrabold leading-[1.04] tracking-tight text-text-primary sm:text-6xl lg:text-[4.1rem]">
                The social network for{' '}
                <span className="relative inline-block text-primary">
                  <span className="ink-underline">developers</span>
                </span>{' '}
                who ship.
              </h1>

              {/* Subtitle */}
              <motion.p
                initial={{ opacity: 0, y: 20 }}
                animate={{ opacity: 1, y: 0 }}
                transition={{ delay: 0.14, duration: 0.5 }}
                className="mx-auto mt-6 max-w-xl text-base leading-relaxed text-text-secondary sm:text-lg lg:mx-0"
              >
                Share your code, get AI-powered feedback, find collaborators,
                and earn credits — all on a platform that actually understands{' '}
                <span className="font-mono text-sm text-primary">developers</span>.
              </motion.p>

              {/* CTAs */}
              <motion.div
                initial={{ opacity: 0, y: 20 }}
                animate={{ opacity: 1, y: 0 }}
                transition={{ delay: 0.2, duration: 0.5 }}
                className="mt-9 flex flex-col items-center gap-3 sm:flex-row sm:justify-center lg:justify-start"
              >
                <motion.div whileHover={{ scale: 1.02 }} whileTap={{ scale: 0.98 }}>
                  <Link
                    to="/signup"
                    className="btn-primary !px-7 !py-3.5 text-base"
                  >
                    <Rocket size={18} /> Join DevSocio — It's Free
                  </Link>
                </motion.div>
                <motion.div whileHover={{ scale: 1.02 }} whileTap={{ scale: 0.98 }}>
                  <Link
                    to="/login"
                    className="btn-ghost !px-7 !py-3.5 text-base group"
                  >
                    Sign in <ArrowRight size={16} className="group-hover:translate-x-1 transition-transform" />
                  </Link>
                </motion.div>
              </motion.div>

              {/* Social proof avatars */}
              <motion.div
                initial={{ opacity: 0 }}
                animate={{ opacity: 1 }}
                transition={{ delay: 0.3 }}
                className="mt-9 flex flex-col items-center gap-3 sm:flex-row sm:justify-center lg:justify-start"
              >
                <div className="flex -space-x-2.5">
                  {[
                    'https://api.dicebear.com/7.x/pixel-art/svg?seed=dev1&backgroundColor=EDF0FE',
                    'https://api.dicebear.com/7.x/pixel-art/svg?seed=dev2&backgroundColor=E9E4DA',
                    'https://api.dicebear.com/7.x/pixel-art/svg?seed=dev3&backgroundColor=FFF0EA',
                    'https://api.dicebear.com/7.x/pixel-art/svg?seed=dev4&backgroundColor=E6F4EC',
                    'https://api.dicebear.com/7.x/pixel-art/svg?seed=dev5&backgroundColor=EDF0FE',
                  ].map((url, i) => (
                    <img
                      key={i}
                      src={url}
                      alt=""
                      className="h-9 w-9 rounded-full border-2 border-bg bg-surface-2 object-cover"
                    />
                  ))}
                </div>
                <p className="text-sm text-text-muted">
                  <span className="font-bold text-text-primary">1,200+</span> developers already building in public
                </p>
              </motion.div>
            </div>

            <HeroPreview />
          </div>
        </section>

        {/* ── STATS ── */}
        <section className="border-y border-border bg-surface">
          <div className="mx-auto grid max-w-6xl grid-cols-2 gap-x-4 divide-x divide-border px-5 py-4 sm:grid-cols-4">
            <StatCard value="1200" suffix="+" label="Active Developers" delay={0} />
            <StatCard value="3500" suffix="+" label="Posts Shared" delay={0.05} />
            <StatCard value="850" suffix="+" label="Startup Ideas" delay={0.1} />
            <StatCard value="98" suffix="%" label="Positive Feedback" delay={0.15} />
          </div>
        </section>

        {/* ── FEATURES (bento grid) ── */}
        <section id="features" className="mx-auto max-w-7xl scroll-mt-20 px-5 py-20">
          <motion.div {...fadeUp()} className="mx-auto max-w-2xl text-center">
            <span className="section-badge">
              <Zap size={12} /> Why DevSocio
            </span>
            <h2 className="mt-5 font-display text-3xl font-extrabold tracking-tight text-text-primary sm:text-4xl">
              Everything you need to{' '}
              <span className="ink-underline">build in public</span>
            </h2>
            <p className="mt-3 text-text-secondary">
              From day-one portfolio building to finding your next co-founder — we've got you covered.
            </p>
          </motion.div>

          <div className="mt-12 grid gap-4 sm:grid-cols-2 lg:grid-cols-6">
            {FEATURES.map((f, i) => (
              <motion.div
                key={f.title}
                {...fadeUp(i * 0.06)}
                whileHover={{ y: -3 }}
                className={`card flex flex-col transition-all duration-300 hover:border-primary/30 hover:shadow-card-hover ${f.span} ${
                  f.wide ? 'sm:flex-row sm:items-center sm:gap-6' : ''
                }`}
              >
                <div className={f.wide ? 'flex items-center gap-4 sm:w-1/2' : ''}>
                  <span
                    className="grid h-12 w-12 shrink-0 place-items-center rounded-xl"
                    style={{
                      background: `${f.color}14`,
                      border: `1px solid ${f.color}30`,
                      color: f.color,
                    }}
                  >
                    <f.icon size={22} />
                  </span>
                  <h3 className={`font-display text-lg font-bold text-text-primary ${f.wide ? 'sm:mt-0' : 'mt-4'}`}>{f.title}</h3>
                </div>
                <p className={`text-sm leading-relaxed text-text-secondary ${f.wide ? 'mt-2 sm:mt-0 sm:flex-1' : 'mt-2 flex-1'}`}>
                  {f.desc}
                </p>
                {f.large && (
                  <div className="mt-4 flex flex-wrap gap-1.5">
                    {['Code Snippet', 'Project Showcase', 'Dev Meme', 'Question / Help'].map((t) => (
                      <span key={t} className="pill border border-border bg-surface-2 text-text-secondary">{t}</span>
                    ))}
                  </div>
                )}
                <div
                  className="mt-4 h-0.5 w-8 rounded-full transition-all duration-500 group-hover:w-full"
                  style={{ background: f.color }}
                />
              </motion.div>
            ))}
          </div>
        </section>

        {/* ── HOW IT WORKS ── */}
        <section id="how-it-works" className="scroll-mt-20 border-y border-border bg-surface">
          <div className="mx-auto max-w-7xl px-5 py-20">
            <motion.div {...fadeUp()} className="mx-auto max-w-2xl text-center">
              <span className="section-badge">
                <Star size={12} /> How It Works
              </span>
              <h2 className="mt-5 font-display text-3xl font-extrabold tracking-tight text-text-primary sm:text-4xl">
                Start shipping in <span className="ink-underline">four steps</span>
              </h2>
            </motion.div>

            <div className="mt-12 grid gap-8 sm:grid-cols-2 lg:grid-cols-4 lg:gap-4">
              {HOW_IT_WORKS.map((h, i) => (
                <motion.div
                  key={h.step}
                  {...fadeUp(i * 0.08)}
                  className="relative rounded-card border border-border bg-bg p-6"
                >
                  <div className="flex items-center justify-between">
                    <span className="font-display text-4xl font-extrabold tracking-tight text-primary/30">
                      {h.step}
                    </span>
                    {i < HOW_IT_WORKS.length - 1 && (
                      <ArrowRight size={18} className="hidden text-border lg:block" aria-hidden="true" />
                    )}
                  </div>
                  <h3 className="mt-4 font-display text-base font-bold text-text-primary">{h.title}</h3>
                  <p className="mt-2 text-sm leading-relaxed text-text-secondary">{h.desc}</p>
                </motion.div>
              ))}
            </div>
          </div>
        </section>

        {/* ── POST TYPES SHOWCASE ── */}
        <section className="mx-auto max-w-7xl px-5 py-20">
          <motion.div {...fadeUp()} className="mx-auto max-w-2xl text-center">
            <h2 className="font-display text-3xl font-extrabold tracking-tight text-text-primary sm:text-4xl">
              Six ways to post.{' '}
              <span className="ink-underline">AI superpowers</span> on every one.
            </h2>
            <p className="mt-3 text-text-secondary">
              Each post type gets its own AI analysis — code quality, humor score, market viability, or readability.
            </p>
          </motion.div>

          <div className="mt-12 grid gap-3 sm:grid-cols-2 lg:grid-cols-3">
            {POST_TYPES.map((p, i) => {
              const { Icon, tint } = TYPE_META[p.type]
              return (
                <motion.div
                  key={p.type}
                  {...fadeUp(i * 0.05)}
                  whileHover={{ y: -2 }}
                  className="card flex items-start gap-3 transition-all duration-200 hover:border-primary/30"
                >
                  <span
                    className="grid h-10 w-10 shrink-0 place-items-center rounded-xl"
                    style={{ backgroundColor: `${tint}14`, color: tint, border: `1px solid ${tint}30` }}
                  >
                    <Icon size={20} />
                  </span>
                  <div>
                    <p className="font-semibold text-sm text-text-primary">{p.type}</p>
                    <p className="text-xs text-text-muted mt-0.5">{p.ai}</p>
                  </div>
                  <ArrowRight size={14} className="ml-auto mt-1 shrink-0 text-text-muted" aria-hidden="true" />
                </motion.div>
              )
            })}
          </div>
        </section>

        {/* ── TESTIMONIALS ── */}
        <section id="community" className="scroll-mt-20 border-y border-border bg-surface">
          <div className="mx-auto max-w-7xl px-5 py-20">
            <motion.div {...fadeUp()} className="mx-auto max-w-2xl text-center">
              <span className="section-badge">
                <Heart size={12} /> Developer Love
              </span>
              <h2 className="mt-5 font-display text-3xl font-extrabold tracking-tight text-text-primary sm:text-4xl">
                What developers are <span className="ink-underline">saying</span>
              </h2>
            </motion.div>

            <div className="mt-12 grid gap-4 sm:grid-cols-2 lg:grid-cols-3">
              {TESTIMONIALS.map((t, i) => (
                <motion.figure
                  key={t.name}
                  {...fadeUp(i * 0.08)}
                  whileHover={{ y: -3 }}
                  className="card flex flex-col transition-all duration-300 hover:border-primary/30"
                >
                  <div className="mb-4 flex gap-1 text-accent" aria-label="5 out of 5 stars">
                    {[...Array(5)].map((_, j) => (
                      <Star key={j} size={13} fill="currentColor" strokeWidth={0} />
                    ))}
                  </div>
                  <blockquote className="flex-1 text-sm leading-relaxed text-text-secondary">
                    “{t.text}”
                  </blockquote>
                  <figcaption className="mt-5 flex items-center gap-3 border-t border-border pt-4">
                    <div className="grid h-9 w-9 shrink-0 place-items-center rounded-full bg-ink text-xs font-bold text-paper">
                      {t.name[0]}
                    </div>
                    <div>
                      <p className="text-sm font-bold text-text-primary">{t.name}</p>
                      <p className="text-xs text-text-muted">{t.role}</p>
                    </div>
                  </figcaption>
                </motion.figure>
              ))}
            </div>
          </div>
        </section>

        {/* ── CTA BOTTOM ── */}
        <section className="mx-auto max-w-5xl px-5 py-20">
          <motion.div
            {...fadeUp()}
            className="relative overflow-hidden rounded-card bg-ink px-6 py-12 text-center text-paper sm:p-16"
          >
            {/* Decorative rings */}
            <div className="pointer-events-none absolute -right-20 -top-20 h-64 w-64 rounded-full border border-white/10" aria-hidden="true" />
            <div className="pointer-events-none absolute -bottom-28 -left-28 h-80 w-80 rounded-full border border-primary/30" aria-hidden="true" />
            <div
              className="pointer-events-none absolute inset-0 opacity-70"
              style={{ background: 'radial-gradient(ellipse at 80% 0%, rgba(39,67,240,0.35), transparent 60%)' }}
              aria-hidden="true"
            />

            <div className="relative">
              <span className="section-badge mb-4 inline-flex">
                <Users size={12} /> Join the community
              </span>
              <h2 className="font-display text-3xl font-extrabold tracking-tight text-paper sm:text-5xl">
                Ready to build in public?
              </h2>
              <p className="mx-auto mt-4 max-w-lg text-base leading-relaxed text-white/70">
                Join with a referral and you both get{' '}
                <span className="font-bold text-white">+150 credits</span> instantly.
                No credit card. No corporate BS. Just devs building together.
              </p>

              <div className="mt-9 flex flex-col items-center justify-center gap-3 sm:flex-row">
                <motion.div whileHover={{ scale: 1.03 }} whileTap={{ scale: 0.97 }}>
                  <Link
                    to="/signup"
                    className="btn-primary !px-7 !py-3.5 text-base"
                  >
                    <Rocket size={18} /> Get Started Free
                  </Link>
                </motion.div>
                <motion.div whileHover={{ scale: 1.03 }} whileTap={{ scale: 0.97 }}>
                  <Link
                    to="/explore"
                    className="btn inline-flex items-center gap-2 rounded-btn border border-white/25 px-7 py-3.5 text-base font-semibold text-paper hover:bg-white/10 transition-colors"
                  >
                    Explore Community <ArrowRight size={16} />
                  </Link>
                </motion.div>
              </div>

              {/* Mobile ready badge + download */}
              <div className="mt-9 flex flex-col items-center gap-3">
                <div className="inline-flex items-center gap-2.5 rounded-full border border-white/15 bg-white/5 px-4 py-2 text-sm text-paper">
                  <span className="relative flex h-2 w-2">
                    <span className="absolute inline-flex h-full w-full animate-ping rounded-full bg-success opacity-60" />
                    <span className="relative inline-flex h-2 w-2 rounded-full bg-success" />
                  </span>
                  Mobile version ready — download APK
                </div>
                <DownloadApkButton className="!border-white/20 !bg-white/5 !text-paper hover:!bg-white/10" />
              </div>

              <p className="mt-6 text-xs text-white/60">
                <Check size={12} className="inline mr-1 text-primary-soft" />
                No credit card required ·{' '}
                <Check size={12} className="inline mr-1 text-primary-soft" />
                Free forever tier ·{' '}
                <Check size={12} className="inline mr-1 text-primary-soft" />
                Cancel anytime
              </p>
            </div>
          </motion.div>
        </section>
      </main>

      {/* ── FOOTER ── */}
      <footer className="border-t border-border bg-surface">
        <div className="mx-auto max-w-7xl px-5 py-14">
          <div className="grid gap-10 sm:grid-cols-2 lg:grid-cols-4">
            <div className="sm:col-span-2 lg:col-span-2">
              <DevSocioLogo size="md" />
              <p className="mt-4 max-w-xs text-xs leading-relaxed text-text-muted">
                Where developers live online. Share builds, find collaborators, get AI feedback — the social platform built for the global dev community.
              </p>
              <a
                href="https://github.com/Sampath0411/Devsocio"
                target="_blank"
                rel="noreferrer"
                className="mt-4 inline-flex items-center gap-2 text-xs font-medium text-text-secondary hover:text-primary transition-colors"
              >
                <GithubMark size={16} /> View on GitHub
              </a>
            </div>

            <div>
              <h4 className="text-xs font-bold uppercase tracking-wider text-text-muted">Product</h4>
              <div className="mt-4 space-y-2.5">
                {FOOTER_PRODUCT.map((l) => (
                  <Link key={l.to} to={l.to} className="block text-sm text-text-secondary hover:text-primary transition-colors">
                    {l.label}
                  </Link>
                ))}
              </div>
            </div>

            <div>
              <h4 className="text-xs font-bold uppercase tracking-wider text-text-muted">Explore</h4>
              <div className="mt-4 space-y-2.5">
                <a href="#features" className="block text-sm text-text-secondary hover:text-primary transition-colors">Features</a>
                <a href="#how-it-works" className="block text-sm text-text-secondary hover:text-primary transition-colors">How it works</a>
                <a href="#community" className="block text-sm text-text-secondary hover:text-primary transition-colors">Community</a>
                <a
                  href="https://play.google.com/store/apps/details?id=com.devsocio.app"
                  target="_blank"
                  rel="noreferrer"
                  className="block text-sm text-text-secondary hover:text-primary transition-colors"
                >
                  Android app
                </a>
              </div>
            </div>
          </div>

          <div className="mt-12 flex flex-col items-center justify-between gap-4 border-t border-border pt-6 sm:flex-row">
            <p className="text-xs text-text-muted">
              © {new Date().getFullYear()} DevSocio. Built by developers, for developers.
            </p>
            <div className="flex items-center gap-2">
              <span className="live-dot" aria-hidden="true" />
              <span className="text-xs text-text-muted">All systems operational</span>
            </div>
          </div>
        </div>
      </footer>
    </div>
  )
}
