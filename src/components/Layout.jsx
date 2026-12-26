import { useEffect, useRef, useState } from 'react'
import { NavLink, Link, useNavigate } from 'react-router-dom'
import { motion, AnimatePresence } from 'framer-motion'
import { useStore } from '../store/useStore'
import { useToast } from './Toast'
import { logout as fbLogout } from '../lib/auth'
import { subscribeUnreadCount } from '../lib/db'
import { formatNum } from '../lib/time'
import { Avatar } from './ui'
import DevSocioLogo from './Logo'
import {
  Home, Compass, Lightbulb, Mail, Bell, Search, Plus,
  User, Coins, Settings, LogOut, ShieldAlert, UserPlus, ChevronDown, PenSquare,
} from './icons'

// Live unread-notifications count for the signed-in user. A single
// subscription is shared by the desktop sidebar, top bar and mobile nav
// so the query isn't duplicated.
let unreadSub = null
let unreadUid = null
let unreadValue = 0
const unreadListeners = new Set()
function useUnreadCount() {
  const firebaseUser = useStore((s) => s.firebaseUser)
  const [n, setN] = useState(unreadValue)
  useEffect(() => {
    const uid = firebaseUser?.uid
    if (!uid) { setN(0); return undefined }
    const listener = (v) => setN(v)
    unreadListeners.add(listener)
    if (unreadUid !== uid) {
      unreadSub?.()
      unreadUid = uid
      unreadValue = 0
      unreadSub = subscribeUnreadCount(uid, (v) => {
        unreadValue = v
        for (const fn of unreadListeners) fn(v)
      })
    } else {
      setN(unreadValue)
    }
    return () => { unreadListeners.delete(listener) }
  }, [firebaseUser])
  return n
}

// Cobalt notification badge
function Badge({ n }) {
  if (!n) return null
  return (
    <motion.span
      initial={{ scale: 0 }}
      animate={{ scale: 1 }}
      className="absolute -right-2 -top-1.5 grid h-4 min-w-[16px] place-items-center rounded-full bg-accent px-1 text-[9px] font-bold leading-none text-white ring-2 ring-surface"
    >
      {n > 9 ? '9+' : n}
    </motion.span>
  )
}

// Primary nav items
const NAV = [
  { to: '/feed', label: 'Home', Icon: Home },
  { to: '/explore', label: 'Explore', Icon: Compass },
  { to: '/ideas', label: 'Ideas', Icon: Lightbulb },
  { to: '/messages', label: 'Messages', Icon: Mail },
  { to: '/notifications', label: 'Notifications', Icon: Bell },
]

// Avatar button + dropdown
function ProfileMenu() {
  const { user, firebaseUser, clearAuth, isAdmin } = useStore()
  const toast = useToast()
  const navigate = useNavigate()
  const [open, setOpen] = useState(false)
  const ref = useRef(null)

  useEffect(() => {
    const onDoc = (e) => ref.current && !ref.current.contains(e.target) && setOpen(false)
    document.addEventListener('mousedown', onDoc)
    return () => document.removeEventListener('mousedown', onDoc)
  }, [])

  const doLogout = async () => {
    try { await fbLogout() } catch { /* ignore */ }
    clearAuth()
    toast('Logged out', { tone: 'success', icon: LogOut })
    navigate('/')
  }

  if (!user) return null

  const item = 'flex w-full items-center gap-2.5 rounded-input px-2.5 py-2 text-sm text-text-secondary hover:bg-surface-2 hover:text-text-primary transition-colors'

  return (
    <div className="relative" ref={ref}>
      <button
        onClick={() => setOpen((o) => !o)}
        aria-label="Account menu"
        aria-haspopup="menu"
        aria-expanded={open}
        className="flex min-h-[44px] items-center gap-2 rounded-pill border border-border bg-surface p-1 pr-2.5 transition-all duration-200 hover:border-primary/40 hover:shadow-card"
      >
        <Avatar src={user.avatar} alt={user.displayName} size={32} />
        <span className="hidden max-w-[96px] truncate text-sm font-semibold text-text-primary md:block">
          {user.displayName}
        </span>
        <ChevronDown size={14} className={`hidden text-text-muted transition-transform md:block ${open ? 'rotate-180' : ''}`} />
      </button>

      <AnimatePresence>
        {open && (
          <motion.div
            initial={{ opacity: 0, y: -8, scale: 0.96 }}
            animate={{ opacity: 1, y: 0, scale: 1 }}
            exit={{ opacity: 0, y: -8, scale: 0.96 }}
            transition={{ type: 'spring', stiffness: 400, damping: 30 }}
            role="menu"
            className="absolute right-0 z-50 mt-2 w-64 rounded-card border border-border bg-surface p-1.5 shadow-lift"
          >
            {/* Profile header */}
            <Link
              to={`/profile/${user.username}`}
              onClick={() => setOpen(false)}
              className="flex items-center gap-3 rounded-input p-2.5 hover:bg-surface-2 transition-colors"
            >
              <Avatar src={user.avatar} alt={user.displayName} size={44} />
              <div className="min-w-0">
                <p className="truncate text-sm font-bold text-text-primary">{user.displayName}</p>
                <p className="truncate text-xs text-text-muted">@{user.username}</p>
              </div>
            </Link>

            {/* Credits chip */}
            <Link
              to="/credits"
              onClick={() => setOpen(false)}
              className="my-1.5 flex items-center justify-between rounded-input border border-primary/15 bg-primary-tint px-3 py-2 transition-all hover:border-primary/40"
            >
              <span className="flex items-center gap-2 text-sm font-semibold text-primary">
                <Coins size={16} /> Credits
              </span>
              <span className="text-sm font-bold text-primary">{formatNum(user.credits)}</span>
            </Link>

            <div className="my-1.5 h-px bg-border" />

            <Link to={`/profile/${user.username}`} onClick={() => setOpen(false)} className={item}>
              <User size={16} /> Profile
            </Link>
            <Link to="/profile/edit" onClick={() => setOpen(false)} className={item}>
              <UserPlus size={16} /> Edit profile
            </Link>
            <Link to="/settings" onClick={() => setOpen(false)} className={item}>
              <Settings size={16} /> Settings
            </Link>
            {isAdmin && (
              <Link to="/admin" onClick={() => setOpen(false)} className={item}>
                <ShieldAlert size={16} /> Admin panel
              </Link>
            )}

            <div className="my-1.5 h-px bg-border" />

            <button onClick={doLogout} className={`${item} hover:!bg-danger-tint hover:!text-danger`}>
              <LogOut size={16} /> Log out
            </button>
            <p className="truncate px-2.5 pb-1 pt-1 text-[10px] text-text-muted">
              {firebaseUser?.email || 'signed in'}
            </p>
          </motion.div>
        )}
      </AnimatePresence>
    </div>
  )
}

// ── Desktop sidebar ──
function Sidebar({ unread }) {
  const navigate = useNavigate()
  const user = useStore((s) => s.user)
  return (
    <aside className="fixed inset-y-0 left-0 z-40 hidden w-sidebar flex-col border-r border-border bg-surface lg:flex">
      <div className="px-5 pb-2 pt-6">
        <Link to="/feed" aria-label="DevSocio home" className="inline-flex">
          <DevSocioLogo size="md" />
        </Link>
      </div>

      <nav className="mt-4 flex-1 space-y-1 overflow-y-auto px-3" aria-label="Primary">
        {NAV.map((n) => (
          <NavLink
            key={n.to}
            to={n.to}
            className={({ isActive }) =>
              `group flex items-center gap-3 rounded-input px-3 py-2.5 text-sm font-medium transition-all duration-200 ${
                isActive
                  ? 'bg-primary-tint text-primary'
                  : 'text-text-secondary hover:bg-surface-2 hover:text-text-primary'
              }`
            }
          >
            {({ isActive }) => (
              <>
                <span className="relative">
                  <n.Icon size={19} strokeWidth={isActive ? 2.4 : 2} />
                  {n.to === '/notifications' && <Badge n={unread} />}
                </span>
                <span>{n.label}</span>
                {isActive && <span className="ml-auto h-1.5 w-1.5 rounded-full bg-primary" aria-hidden="true" />}
              </>
            )}
          </NavLink>
        ))}
      </nav>

      <div className="space-y-3 border-t border-border p-4">
        <button
          onClick={() => navigate('/feed?create=1')}
          className="btn-primary w-full"
        >
          <PenSquare size={16} /> Create post
        </button>

        <Link
          to="/credits"
          className="flex items-center justify-between rounded-input border border-border bg-surface-2/60 px-3 py-2.5 transition-colors hover:border-primary/30 hover:bg-primary-tint"
        >
          <span className="flex items-center gap-2 text-sm font-semibold text-text-primary">
            <span className="grid h-7 w-7 place-items-center rounded-full bg-primary/10 text-primary">
              <Coins size={14} />
            </span>
            Credits
          </span>
          <span className="text-sm font-bold text-primary">{formatNum(user?.credits ?? 0)}</span>
        </Link>

        <p className="px-1 text-[11px] leading-relaxed text-text-muted">
          Where developers live online.
        </p>
      </div>
    </aside>
  )
}

function TopNav() {
  const navigate = useNavigate()
  const [search, setSearch] = useState('')

  const runSearch = (e) => {
    e.preventDefault()
    navigate(`/explore?q=${encodeURIComponent(search.trim())}`)
  }

  return (
    <header className="sticky top-0 z-30 border-b border-border bg-bg">
      <div className="mx-auto flex h-16 max-w-6xl items-center gap-3 px-4 sm:px-6">
        {/* Logo — mobile / tablet only (desktop has the sidebar) */}
        <Link to="/feed" aria-label="DevSocio home" className="lg:hidden">
          <DevSocioLogo size="sm" />
        </Link>

        {/* Search (≥ sm) */}
        <form onSubmit={runSearch} role="search" className="relative hidden flex-1 sm:block sm:max-w-sm lg:ml-0">
          <Search
            size={15}
            className="pointer-events-none absolute left-3 top-1/2 -translate-y-1/2 text-text-muted"
          />
          <input
            className="input py-2 pl-9 pr-4 text-sm"
            placeholder="Search devs, stacks, #tags…"
            aria-label="Search DevSocio"
            value={search}
            onChange={(e) => setSearch(e.target.value)}
          />
        </form>

        <div className="ml-auto flex items-center gap-2">
          {/* Search icon (mobile) */}
          <Link
            to="/explore"
            aria-label="Search"
            className="grid h-11 w-11 place-items-center rounded-input text-text-secondary hover:bg-surface-2 hover:text-text-primary sm:hidden transition-colors"
          >
            <Search size={20} />
          </Link>

          <button
            onClick={() => navigate('/feed?create=1')}
            className="btn-primary hidden !px-4 !py-2 sm:inline-flex"
          >
            <Plus size={16} /> <span>Create</span>
          </button>

          <ProfileMenu />
        </div>
      </div>
    </header>
  )
}

// Right rail — suggested devs, trending, leaderboard
function RightPanel() {
  const { following, toggleFollow, users, posts, user: me } = useStore()
  const people = users.filter((u) => u.uid !== me?.uid)
  const leaderboard = [...users]
    .sort((a, b) => (b.credits || 0) - (a.credits || 0))
    .slice(0, 5)
    .map((u, i) => ({ rank: i + 1, user: u, credits: u.credits || 0 }))

  const trendCounts = {}
  for (const p of posts) for (const h of p.hashtags || []) trendCounts[h] = (trendCounts[h] || 0) + 1
  const trending = Object.entries(trendCounts)
    .sort((a, b) => b[1] - a[1])
    .slice(0, 5)
    .map(([tag, n]) => ({ tag, posts: n }))

  const heading = 'mb-3 flex items-center gap-2 text-sm font-bold text-text-primary'

  return (
    <aside className="sticky top-[88px] hidden h-fit w-72 shrink-0 space-y-4 xl:block" aria-label="Discover">
      {people.length > 0 && (
        <div className="card">
          <h3 className={heading}>
            <span className="h-1 w-4 rounded-full bg-primary" aria-hidden="true" />
            Suggested for you
          </h3>
          <div className="space-y-3">
            {people.slice(0, 3).map((u) => (
              <div key={u.uid} className="flex items-center gap-2.5">
                <Link to={`/profile/${u.username}`} aria-label={`${u.displayName} profile`}>
                  <Avatar src={u.avatar} alt={u.displayName} size={36} />
                </Link>
                <div className="min-w-0 flex-1">
                  <Link
                    to={`/profile/${u.username}`}
                    className="block truncate text-sm font-semibold text-text-primary hover:text-primary transition-colors"
                  >
                    {u.displayName}
                  </Link>
                  <p className="truncate text-xs text-text-muted">
                    {(u.techStack || []).slice(0, 2).join(' · ')}
                  </p>
                </div>
                <button
                  onClick={() => toggleFollow(u.uid)}
                  className={`pill border px-3 py-1.5 text-xs transition-all ${
                    following[u.uid]
                      ? 'border-success/30 bg-success-tint text-success'
                      : 'border-primary/30 bg-primary-tint text-primary hover:border-primary/60'
                  }`}
                >
                  {following[u.uid] ? 'Following' : 'Follow'}
                </button>
              </div>
            ))}
          </div>
        </div>
      )}

      {trending.length > 0 && (
        <div className="card">
          <h3 className={heading}>
            <span className="h-1 w-4 rounded-full bg-accent" aria-hidden="true" />
            Trending
          </h3>
          <ul className="space-y-2.5">
            {trending.map((h, i) => (
              <li key={h.tag} className="flex items-center justify-between gap-2 text-sm">
                <Link
                  to={`/explore?tag=${encodeURIComponent(h.tag)}`}
                  className="flex min-w-0 items-center gap-2"
                >
                  <span className="w-4 shrink-0 text-xs font-bold text-text-muted">{i + 1}</span>
                  <span className="truncate font-medium text-primary hover:text-primary-dark transition-colors">
                    {h.tag}
                  </span>
                </Link>
                <span className="shrink-0 text-xs text-text-muted">{h.posts} posts</span>
              </li>
            ))}
          </ul>
        </div>
      )}

      {leaderboard.length > 0 && (
        <div className="card">
          <h3 className={heading}>
            <span className="h-1 w-4 rounded-full bg-primary" aria-hidden="true" />
            Leaderboard
          </h3>
          <ol className="space-y-2.5">
            {leaderboard.map((row) => (
              <li key={row.rank} className="flex items-center gap-2 text-sm">
                <span className={`w-5 shrink-0 text-center text-xs font-bold ${row.rank <= 3 ? 'text-primary' : 'text-text-muted'}`}>
                  {row.rank === 1 ? '🥇' : row.rank === 2 ? '🥈' : row.rank === 3 ? '🥉' : row.rank}
                </span>
                <Avatar src={row.user.avatar} alt={row.user.displayName} size={26} />
                <span className="flex-1 truncate text-text-secondary">{row.user.displayName}</span>
                <span className="flex shrink-0 items-center gap-1 text-xs font-bold text-primary">
                  <Coins size={11} /> {formatNum(row.credits)}
                </span>
              </li>
            ))}
          </ol>
        </div>
      )}
    </aside>
  )
}

// Bottom tab bar — mobile & tablet only
function BottomNav({ unread }) {
  const navigate = useNavigate()
  return (
    <>
      {/* Floating create button */}
      <motion.button
        whileTap={{ scale: 0.92 }}
        onClick={() => navigate('/feed?create=1')}
        aria-label="Create post"
        className="fixed bottom-[76px] right-4 z-40 grid h-12 w-12 place-items-center rounded-full bg-primary text-white shadow-lift lg:hidden"
      >
        <Plus size={22} strokeWidth={2.5} />
      </motion.button>

      <nav
        className="fixed inset-x-0 bottom-0 z-40 border-t border-border bg-surface lg:hidden"
        style={{ paddingBottom: 'env(safe-area-inset-bottom)' }}
        aria-label="Mobile"
      >
        <div className="mx-auto flex max-w-md items-stretch justify-around">
          {NAV.map((n) => (
            <NavLink
              key={n.to}
              to={n.to}
              aria-label={n.label}
              className={({ isActive }) =>
                `flex min-h-[56px] flex-1 flex-col items-center justify-center gap-1 px-1 py-2 text-[11px] font-medium transition-colors duration-200 ${
                  isActive ? 'text-primary' : 'text-text-muted hover:text-text-primary'
                }`
              }
            >
              {({ isActive }) => (
                <>
                  <span className="relative">
                    <n.Icon size={21} strokeWidth={isActive ? 2.4 : 2} />
                    {n.to === '/notifications' && <Badge n={unread} />}
                  </span>
                  <span className="truncate">{n.label}</span>
                  <span className={`h-1 w-1 rounded-full ${isActive ? 'bg-primary' : 'bg-transparent'}`} aria-hidden="true" />
                </>
              )}
            </NavLink>
          ))}
        </div>
      </nav>
    </>
  )
}

export default function Layout({ children, wide }) {
  const unread = useUnreadCount()
  return (
    <div className="min-h-screen bg-bg">
      <Sidebar unread={unread} />
      <div className="lg:pl-sidebar">
        <TopNav />
        <div className="mx-auto flex max-w-6xl gap-6 px-4 pb-28 pt-6 sm:px-6 lg:pb-10">
          <main className="min-w-0 flex-1">{children}</main>
          {!wide && <RightPanel />}
        </div>
      </div>
      <BottomNav unread={unread} />
    </div>
  )
}
