import { useEffect, useState } from 'react'
import { Link } from 'react-router-dom'
import { useStore } from '../store/useStore'
import { Avatar, EmptyState } from '../components/ui'
import { subscribeNotifications, markAllNotificationsRead } from '../lib/db'
import { timeAgo } from '../lib/time'
import { Heart, UserPlus, Handshake, MessageCircle, Coins, Bell, AtSign } from '../components/icons'

// Tints tuned for AA contrast on the light paper surfaces.
const ICON = {
  like: { Icon: Heart, color: '#D9410F' },
  follow: { Icon: UserPlus, color: '#2743F0' },
  collab: { Icon: Handshake, color: '#0B7A45' },
  comment: { Icon: MessageCircle, color: '#1A5FC4' },
  mention: { Icon: AtSign, color: '#6D28D9' },
  credits: { Icon: Coins, color: '#B45309' },
}

export default function Notifications() {
  const firebaseUser = useStore((s) => s.firebaseUser)
  const [items, setItems] = useState([])

  useEffect(() => {
    if (!firebaseUser) return
    return subscribeNotifications(firebaseUser.uid, setItems)
  }, [firebaseUser])

  // Clear the unread badge once the user is looking at the list.
  useEffect(() => {
    if (firebaseUser && items.some((n) => !n.read)) {
      markAllNotificationsRead(firebaseUser.uid, items)
    }
  }, [firebaseUser, items])

  return (
    <div className="mx-auto w-full max-w-2xl">
      <div className="mb-5 flex items-end justify-between">
        <div>
          <h1 className="font-display text-2xl font-bold text-text-primary">Notifications</h1>
          <p className="mt-0.5 text-xs text-text-muted">Likes, follows, comments &amp; mentions</p>
        </div>
        {items.length > 0 && (
          <span className="pill border border-border bg-surface text-text-secondary">
            {items.length} total
          </span>
        )}
      </div>
      {items.length === 0 ? (
        <EmptyState icon={Bell} title="No notifications yet — likes, follows and comments show up here." />
      ) : (
        <div className="overflow-hidden rounded-card border border-border bg-surface shadow-card divide-y divide-border">
          {items.map((n) => {
            const meta = ICON[n.type] || ICON.like
            const Icon = meta.Icon
            return (
              <div
                key={n.id}
                className={`flex items-center gap-3 px-4 py-3.5 transition-colors hover:bg-surface-2/60 ${
                  !n.read ? 'border-l-2 border-l-primary bg-primary-tint/40' : ''
                }`}
              >
                <span
                  className="grid h-9 w-9 shrink-0 place-items-center rounded-full"
                  style={{ backgroundColor: `${meta.color}18`, color: meta.color }}
                >
                  <Icon size={15} />
                </span>
                {n.actor && <Avatar src={n.actor.avatar} alt={n.actor.displayName} size={36} />}
                <p className="flex-1 text-sm">
                  {n.actor && (
                    n.actor.username ? (
                      <Link
                        to={`/profile/${n.actor.username}`}
                        className="font-bold text-text-primary hover:text-primary transition-colors"
                      >
                        {n.actor.displayName}{' '}
                      </Link>
                    ) : (
                      <span className="font-bold text-text-primary">{n.actor.displayName || 'Developer'} </span>
                    )
                  )}
                  <span className={n.actor ? 'text-text-muted' : 'text-text-secondary'}>{n.text}</span>
                </p>
                {(n.time || n.createdAt) && (
                  <span className="shrink-0 text-xs text-text-muted">
                    {n.time || timeAgo(n.createdAt)}
                  </span>
                )}
                {!n.read && (
                  <span className="h-2 w-2 shrink-0 rounded-full bg-primary" />
                )}
              </div>
            )
          })}
        </div>
      )}
    </div>
  )
}
