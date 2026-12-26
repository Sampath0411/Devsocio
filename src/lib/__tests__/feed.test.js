import { describe, it, expect, vi, afterEach } from 'vitest'
import { scorePost, sortFeed } from '../feed.js'

const NOW = new Date('2026-06-15T12:00:00.000Z').getTime()

const post = (overrides = {}) => ({
  id: Math.random().toString(36).slice(2),
  authorUid: 'author-1',
  createdAt: { toMillis: () => NOW },
  likes: 0,
  tags: [],
  hashtags: [],
  ...overrides,
})

describe('scorePost', () => {
  afterEach(() => {
    vi.useRealTimers()
  })

  it('gives a brand new post the full recency score', () => {
    vi.useFakeTimers()
    vi.setSystemTime(NOW)
    expect(scorePost(post(), 'me')).toBe(100)
  })

  it('decays recency by 2 points per hour and clamps at 0', () => {
    vi.useFakeTimers()
    vi.setSystemTime(NOW)
    expect(scorePost(post({ createdAt: { toMillis: () => NOW - 10 * 3600 * 1000 } }), 'me')).toBe(80)
    expect(scorePost(post({ createdAt: { toMillis: () => NOW - 500 * 3600 * 1000 } }), 'me')).toBe(0)
  })

  it('adds +200 for followed authors', () => {
    vi.useFakeTimers()
    vi.setSystemTime(NOW)
    expect(scorePost(post({ authorUid: 'followed' }), 'me', { followed: true })).toBe(300)
    expect(scorePost(post({ authorUid: 'other' }), 'me', { followed: true })).toBe(100)
  })

  it('adds +50 when a tag or hashtag matches the user stack (case-insensitive)', () => {
    vi.useFakeTimers()
    vi.setSystemTime(NOW)
    expect(scorePost(post({ tags: ['React'] }), 'me', {}, ['react'])).toBe(150)
    expect(scorePost(post({ hashtags: ['#TypeScript'] }), 'me', {}, ['typescript'])).toBe(150)
    expect(scorePost(post({ tags: ['go'] }), 'me', {}, ['rust'])).toBe(100)
  })

  it('adds +75 for a trending post (10+ likes, under an hour old)', () => {
    vi.useFakeTimers()
    vi.setSystemTime(NOW)
    const fresh = post({ likes: 12, createdAt: { toMillis: () => NOW - 30 * 60 * 1000 } })
    expect(scorePost(fresh, 'me')).toBe(100 - 1 + 75)
    const old = post({ likes: 12, createdAt: { toMillis: () => NOW - 2 * 3600 * 1000 } })
    expect(scorePost(old, 'me')).toBe(100 - 4)
    const quiet = post({ likes: 9, createdAt: { toMillis: () => NOW - 30 * 60 * 1000 } })
    expect(scorePost(quiet, 'me')).toBe(99)
  })

  it('deprioritizes own posts by 30 without going negative', () => {
    vi.useFakeTimers()
    vi.setSystemTime(NOW)
    const mine = post({ authorUid: 'me' })
    expect(scorePost(mine, 'me')).toBe(70)
    const ancientMine = post({ authorUid: 'me', createdAt: { toMillis: () => NOW - 999 * 3600 * 1000 } })
    expect(scorePost(ancientMine, 'me')).toBe(0)
  })

  it('handles posts without a usable createdAt using current time', () => {
    vi.useFakeTimers()
    vi.setSystemTime(NOW)
    expect(scorePost({ authorUid: 'x' }, 'me')).toBe(100)
  })
})

describe('sortFeed', () => {
  afterEach(() => {
    vi.useRealTimers()
  })

  it('orders posts by descending score and does not mutate the input', () => {
    vi.useFakeTimers()
    vi.setSystemTime(NOW)
    const old = post({ id: 'old', authorUid: 'a', createdAt: { toMillis: () => NOW - 20 * 3600 * 1000 } })
    const followed = post({ id: 'followed', authorUid: 'b' })
    const mine = post({ id: 'mine', authorUid: 'me' })
    const input = [old, mine, followed]
    const sorted = sortFeed(input, 'me', { b: true }, [])
    expect(sorted.map((p) => p.id)).toEqual(['followed', 'mine', 'old'])
    expect(input.map((p) => p.id)).toEqual(['old', 'mine', 'followed'])
    expect(sorted).not.toBe(input)
  })

  it('returns an empty array for empty input', () => {
    expect(sortFeed([], 'me', {}, [])).toEqual([])
  })
})
