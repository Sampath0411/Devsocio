import { describe, it, expect, vi, afterEach } from 'vitest'
import { formatNum, timeAgo } from '../time.js'

describe('formatNum', () => {
  it('formats plain numbers', () => {
    expect(formatNum(0)).toBe('0')
    expect(formatNum(7)).toBe('7')
    expect(formatNum(999)).toBe('999')
    expect(formatNum(-42)).toBe('-42')
    expect(formatNum(12.4)).toBe('12')
  })

  it('formats thousands, millions, billions and trillions', () => {
    expect(formatNum(1000)).toBe('1k')
    expect(formatNum(1500)).toBe('1.5k')
    expect(formatNum(12345)).toBe('12.3k')
    expect(formatNum(1_000_000)).toBe('1M')
    expect(formatNum(2_000_000)).toBe('2M')
    expect(formatNum(1_250_000_000)).toBe('1.3B')
    expect(formatNum(1e12)).toBe('1T')
    expect(formatNum(-1500)).toBe('-1.5k')
  })

  it('guards missing, non-finite and corrupted values', () => {
    expect(formatNum(undefined)).toBe('0')
    expect(formatNum(null)).toBe('0')
    expect(formatNum(NaN)).toBe('0')
    expect(formatNum(Infinity)).toBe('0')
    expect(formatNum(-Infinity)).toBe('0')
    expect(formatNum('nope')).toBe('0')
  })
})

describe('timeAgo', () => {
  const NOW = new Date('2026-06-15T12:00:00.000Z').getTime()

  afterEach(() => {
    vi.useRealTimers()
  })

  it('returns empty string for nullish input', () => {
    expect(timeAgo(null)).toBe('')
    expect(timeAgo(undefined)).toBe('')
  })

  it('passes through string labels unchanged', () => {
    expect(timeAgo('now')).toBe('now')
    expect(timeAgo('2h')).toBe('2h')
  })

  it('handles Date instances', () => {
    vi.useFakeTimers()
    vi.setSystemTime(NOW)
    expect(timeAgo(new Date(NOW - 10 * 1000))).toBe('now')
    expect(timeAgo(new Date(NOW - 5 * 60 * 1000))).toBe('5m')
    expect(timeAgo(new Date(NOW - 3 * 60 * 60 * 1000))).toBe('3h')
    expect(timeAgo(new Date(NOW - 2 * 24 * 60 * 60 * 1000))).toBe('2d')
  })

  it('handles Firestore-like timestamps with toDate()', () => {
    vi.useFakeTimers()
    vi.setSystemTime(NOW)
    const ts = { toDate: () => new Date(NOW - 90 * 60 * 1000) }
    expect(timeAgo(ts)).toBe('1h')
  })

  it('handles {seconds} timestamp objects and epoch numbers', () => {
    vi.useFakeTimers()
    vi.setSystemTime(NOW)
    expect(timeAgo({ seconds: Math.floor((NOW - 44 * 1000) / 1000) })).toBe('now')
    expect(timeAgo({ seconds: Math.floor((NOW - 45 * 1000) / 1000) })).toBe('0m')
    expect(timeAgo(NOW - 60 * 1000)).toBe('1m')
  })

  it('treats future timestamps as "now"', () => {
    vi.useFakeTimers()
    vi.setSystemTime(NOW)
    expect(timeAgo(new Date(NOW + 60 * 60 * 1000))).toBe('now')
  })

  it('falls back to a locale date for posts older than a week', () => {
    vi.useFakeTimers()
    vi.setSystemTime(NOW)
    const old = new Date(NOW - 10 * 24 * 60 * 60 * 1000)
    expect(timeAgo(old)).toBe(old.toLocaleDateString())
  })

  it('returns empty string for unsupported shapes', () => {
    expect(timeAgo({})).toBe('')
    expect(timeAgo(true)).toBe('')
  })
})
