// Compact number formatting: 1000 -> "1k", 1500 -> "1.5k", 2_000_000 -> "2M".
// Guards against corrupted/huge values so the UI never shows "1e+158".
// Missing / non-finite values format as "0" so template strings are never blank.
export function formatNum(value) {
  if (value === undefined || value === null) return '0'
  let n = Number(value)
  if (!Number.isFinite(n)) return '0'
  const sign = n < 0 ? '-' : ''
  n = Math.abs(n)
  const trim = (x) => x.toFixed(1).replace(/\.0$/, '')
  if (n >= 1e12) return sign + trim(n / 1e12) + 'T'
  if (n >= 1e9) return sign + trim(n / 1e9) + 'B'
  if (n >= 1e6) return sign + trim(n / 1e6) + 'M'
  if (n >= 1e3) return sign + trim(n / 1e3) + 'k'
  return sign + Math.round(n).toString()
}

// Format any timestamp shape into a short relative label ("now", "5m", "2h").
// Handles Firestore Timestamp ({seconds,nanoseconds} or .toDate()), Date,
// numeric epoch, ISO string, or our legacy mock strings ("2h") — and null.
export function timeAgo(value) {
  if (value == null) return ''
  if (typeof value === 'string') return value // already a label (e.g. "now", "2h")

  let date
  if (typeof value.toDate === 'function') date = value.toDate()
  else if (typeof value.seconds === 'number') date = new Date(value.seconds * 1000)
  else if (value instanceof Date) date = value
  else if (typeof value === 'number') date = new Date(value)
  else return ''

  // Guard against future timestamps (clock skew or corrupted data)
  const diff = Date.now() - date.getTime()
  if (diff < 0) return 'now' // future timestamp, treat as "now"
  const secs = Math.floor(diff / 1000)
  if (secs < 45) return 'now'
  const mins = Math.floor(secs / 60)
  if (mins < 60) return `${mins}m`
  const hrs = Math.floor(mins / 60)
  if (hrs < 24) return `${hrs}h`
  const days = Math.floor(hrs / 24)
  if (days < 7) return `${days}d`
  return date.toLocaleDateString()
}
