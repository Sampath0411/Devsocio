// URL validation helpers for user-supplied image/link fields.
// Prevents javascript:, data: and CSS-injection payloads from reaching
// <img src>, href or style attributes.

export function isSafeHttpUrl(raw) {
  if (typeof raw !== 'string') return false
  const v = raw.trim()
  if (!v) return false
  try {
    const u = new URL(v)
    return u.protocol === 'https:' || u.protocol === 'http:'
  } catch {
    return false
  }
}

// Images must be https:// URLs (avatars, covers, post images, project links).
export function isSafeImageUrl(raw) {
  if (typeof raw !== 'string') return false
  const v = raw.trim()
  if (!v) return false
  try {
    const u = new URL(v)
    return u.protocol === 'https:' && !!u.hostname
  } catch {
    return false
  }
}

// Build a safe CSS `url("...")` value, or '' when the URL is not http(s).
export function cssImageUrl(raw) {
  if (typeof raw !== 'string') return ''
  const v = raw.trim()
  if (!v) return ''
  try {
    const u = new URL(v)
    if (u.protocol !== 'https:' && u.protocol !== 'http:') return ''
    const safe = u.href.replace(/["\\()\s]/g, (c) => (c === '(' ? '%28' : c === ')' ? '%29' : encodeURIComponent(c)))
    return `url("${safe}")`
  } catch {
    return ''
  }
}

export function safeGradient(raw) {
  if (typeof raw !== 'string') return ''
  const v = raw.trim()
  if (/url\s*\(/i.test(v)) return ''
  if (!/^linear-gradient\([#0-9a-zA-Z,\s.%()]+\)$/.test(v)) return ''
  return v
}

// Normalize an external link to http(s); returns null for unsafe schemes.
export function normalizeHttpUrl(raw) {
  if (typeof raw !== 'string') return null
  let v = raw.trim()
  if (!v) return null
  // Reject whitespace and CSS/HTML delimiter characters outright (e.g. `url(...)` payloads).
  if (/[\s()"'\\<>]/.test(v)) return null
  if (!/^[a-z][a-z0-9+.-]*:/i.test(v)) v = `https://${v}`
  try {
    const u = new URL(v)
    if (u.protocol !== 'https:' && u.protocol !== 'http:') return null
    return u.href
  } catch {
    return null
  }
}
