import { useMemo, useState } from 'react'
import { Link, useSearchParams } from 'react-router-dom'
import { useStore } from '../store/useStore'
import PostCard from '../components/PostCard'
import { Avatar, LevelBadge, StackPill, EmptyState } from '../components/ui'
import { Search, Handshake, Rocket, TrendingUp } from '../components/icons'

const FILTERS = ['All', 'Open to Collab', 'Looking for Co-founder', 'Beginner-friendly', 'Trending']

// Tally hashtags across real posts → top trending tags.
function trendingFrom(posts) {
  const counts = {}
  for (const p of posts) for (const h of p.hashtags || []) counts[h] = (counts[h] || 0) + 1
  return Object.entries(counts)
    .sort((a, b) => b[1] - a[1])
    .slice(0, 8)
    .map(([tag, n]) => ({ tag, posts: n }))
}

function postMatches(p, needle) {
  if (!needle) return true
  if ((p.content || '').toLowerCase().includes(needle)) return true
  if ((p.code || '').toLowerCase().includes(needle)) return true
  if ((p.author?.displayName || '').toLowerCase().includes(needle)) return true
  if ((p.author?.username || '').toLowerCase().includes(needle)) return true
  if ((p.hashtags || []).some((h) => h.toLowerCase().includes(needle))) return true
  if ((p.tags || []).some((t) => String(t).toLowerCase().includes(needle))) return true
  return false
}

export default function Explore() {
  const following = useStore((s) => s.following)
  const toggleFollow = useStore((s) => s.toggleFollow)
  const users = useStore((s) => s.users)
  const posts = useStore((s) => s.posts)
  const me = useStore((s) => s.user)
  const [params] = useSearchParams()
  const [q, setQ] = useState(params.get('q') || '')
  const [filter, setFilter] = useState('All')
  const [tagFilter, setTagFilter] = useState(params.get('tag') || '')

  const trending = useMemo(() => trendingFrom(posts), [posts])
  const myStack = me?.techStack || []

  // Show everyone except yourself; rank by shared stack when no query.
  const people = useMemo(() => {
    const list = users.filter((u) => u.uid !== me?.uid)
    if (!myStack.length) return list
    return [...list].sort((a, b) => {
      const score = (u) => (u.techStack || []).filter((s) => myStack.includes(s)).length
      return score(b) - score(a)
    })
  }, [users, me?.uid, myStack.join('|')])

  // Honest "Top Developer": highest credits among real users (only if > 0).
  const topDev = useMemo(() => {
    const best = [...people].sort((a, b) => (b.credits || 0) - (a.credits || 0))[0]
    return best && (best.credits || 0) > 0 ? best : null
  }, [people])

  const needle = q.trim().toLowerCase()

  const filteredPeople = useMemo(() => people.filter((u) => {
    const stack = u.techStack || []
    const matchQ = !needle ||
      u.username?.toLowerCase().includes(needle) ||
      u.displayName?.toLowerCase().includes(needle) ||
      u.bio?.toLowerCase().includes(needle) ||
      stack.some((s) => String(s).toLowerCase().includes(needle))
    const matchF = filter === 'All' ||
      (filter === 'Open to Collab' && u.openToCollab) ||
      (filter === 'Looking for Co-founder' && u.lookingForCofounder) ||
      (filter === 'Beginner-friendly' && u.devLevel === 'Beginner')
    return matchQ && matchF
  }), [people, needle, filter])

  // Post results: for a query, a hashtag filter, or the Trending tab.
  const showPosts = !!needle || !!tagFilter || filter === 'Trending' || filter === 'All'
  const filteredPosts = useMemo(() => {
    let list = [...posts]
    if (tagFilter) {
      const tag = tagFilter.toLowerCase()
      list = list.filter((p) => (p.hashtags || []).some((h) => h.toLowerCase() === tag))
    }
    if (needle) list = list.filter((p) => postMatches(p, needle))
    if (filter === 'Trending') {
      list = list.filter((p) => (p.likes || 0) > 0 || (p.commentsCount || 0) > 0)
      list.sort((a, b) => {
        const score = (p) => (p.likes || 0) * 2 + (p.commentsCount || 0)
        return score(b) - score(a)
      })
    }
    if (list.length > 30) list = list.slice(0, 30)
    return list
  }, [posts, tagFilter, needle, filter])

  const clearFilters = () => { setQ(''); setFilter('All'); setTagFilter('') }

  return (
    <div className="mx-auto w-full max-w-3xl">
      <h1 className="mb-4 font-display text-xl font-bold">Explore</h1>

      <div className="relative mb-3">
        <Search size={16} className="pointer-events-none absolute left-3 top-1/2 -translate-y-1/2 text-text-muted" />
        <input className="input pl-9" placeholder="Search devs, posts, stacks, or #hashtags…"
          value={q} onChange={(e) => setQ(e.target.value)} />
      </div>

      <div className="mb-5 flex flex-wrap gap-2">
        {FILTERS.map((f) => (
          <button key={f} onClick={() => setFilter(f)}
            className={`pill border transition-all ${
              filter === f
                ? 'border-primary bg-primary/15 text-primary shadow-glow-sm'
                : 'border-border text-text-muted hover:border-primary/40 hover:text-text-primary'
            }`}>
            {f}
          </button>
        ))}
        {tagFilter && (
          <button onClick={() => setTagFilter('')}
            className="pill border border-primary bg-primary/15 text-primary">
            {tagFilter} ✕
          </button>
        )}
      </div>

      {topDev && !needle && filter === 'All' && !tagFilter && (
        <div className="card mb-5 flex items-center gap-4 border-primary/30 bg-primary-tint/60">
          <Avatar src={topDev.avatar} alt={topDev.displayName} size={56} ring />
          <div className="flex-1">
            <span className="pill border border-primary/40 text-primary">Top Developer by credits</span>
            <Link to={`/profile/${topDev.username}`} className="mt-1 block font-bold text-text-primary hover:text-primary">
              {topDev.displayName}
            </Link>
            <p className="text-xs text-text-muted line-clamp-2">{topDev.bio}</p>
          </div>
        </div>
      )}

      {filter !== 'Trending' && (
        <>
          <div className="mb-3 flex items-center gap-2">
            <h2 className="font-display text-sm font-bold">Developers</h2>
          </div>

          {filteredPeople.length === 0 ? (
            <EmptyState icon={Search} title="No devs found — try a different stack or keyword"
              cta="Clear Filters" onCta={clearFilters} />
          ) : (
            <div className="grid gap-3 sm:grid-cols-2">
              {filteredPeople.slice(0, 40).map((u) => (
                <div key={u.uid} className="post-card">
                  <div className="flex items-start gap-3">
                    <Link to={`/profile/${u.username}`}>
                      <Avatar src={u.avatar} alt={u.displayName} size={48} />
                    </Link>
                    <div className="min-w-0 flex-1">
                      <Link to={`/profile/${u.username}`} className="font-bold text-text-primary hover:text-primary transition-colors">{u.displayName}</Link>
                      <p className="truncate text-xs text-text-muted">@{u.username}</p>
                    </div>
                    <button onClick={() => toggleFollow(u.uid)}
                      className={`pill border text-xs font-bold transition-all ${
                        following[u.uid]
                          ? 'border-success/50 text-success bg-success/10'
                          : 'border-primary/50 text-primary hover:bg-primary/10'
                      }`}>
                      {following[u.uid] ? 'Following' : '+ Follow'}
                    </button>
                  </div>
                  <p className="mt-2 line-clamp-2 text-sm text-text-muted">{u.bio}</p>
                  <div className="mt-3 flex flex-wrap items-center gap-1.5">
                    <LevelBadge level={u.devLevel} />
                    {(u.techStack || []).slice(0, 3).map((s) => <StackPill key={s} name={s} />)}
                  </div>
                  <div className="mt-2 flex gap-2">
                    {u.openToCollab && <span className="pill border border-success/40 bg-success-tint text-success"><Handshake size={11} /> Open to Collab</span>}
                    {u.lookingForCofounder && <span className="pill border border-primary/40 bg-primary/10 text-primary"><Rocket size={11} /> Co-founder</span>}
                  </div>
                </div>
              ))}
            </div>
          )}
        </>
      )}

      {trending.length > 0 && (
        <div className="card mt-5">
          <h2 className="mb-3 flex items-center gap-2 font-display text-sm font-bold text-text-primary">
            <span className="h-1 w-4 rounded-full bg-primary" />
            Trending Hashtags
          </h2>
          <div className="flex flex-wrap gap-2">
            {trending.map((h) => (
              <button key={h.tag}
                onClick={() => setTagFilter((cur) => (cur === h.tag ? '' : h.tag))}
                className={`pill border transition-colors ${
                  tagFilter === h.tag
                    ? 'border-primary bg-primary/20 text-primary'
                    : 'border-primary/30 bg-primary-tint text-primary hover:bg-primary/15'
                }`}>
                {h.tag} <span className="text-primary/60 ml-1">{h.posts}</span>
              </button>
            ))}
          </div>
        </div>
      )}

      {showPosts && (
        <div className="mt-6">
          <h2 className="mb-3 flex items-center gap-2 font-display text-sm font-bold text-text-primary">
            {filter === 'Trending'
              ? <><TrendingUp size={14} className="text-primary" /> Trending Posts</>
              : <>Posts{tagFilter ? ` tagged ${tagFilter}` : ''}{needle ? ` matching “${q.trim()}”` : ''}</>}
          </h2>
          {filteredPosts.length === 0 ? (
            <p className="rounded-card border border-border p-6 text-center text-sm text-text-muted">
              {filter === 'Trending' ? 'No trending posts yet — like or comment on posts to surface them.' : 'No posts match your search.'}
            </p>
          ) : (
            <div className="space-y-4">
              {filteredPosts.map((p) => <PostCard key={p.postId} post={p} />)}
            </div>
          )}
        </div>
      )}
    </div>
  )
}
