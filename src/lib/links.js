// Detect a social platform from a pasted URL and extract a display handle.
// Returns { platform, url, handle }. Platform drives which icon to show.

// Match a hostname against a registrable domain, allowing subdomains but not
// lookalikes (e.g. github.com.evil.example or notgithub.com must not match).
const onDomain = (host, domain) => host === domain || host.endsWith(`.${domain}`)

export function detectLink(raw) {
  if (!raw) return null
  let url = raw.trim()
  if (!/^https?:\/\//i.test(url)) url = 'https://' + url
  let host = '', path = ''
  try {
    const u = new URL(url)
    host = u.hostname.replace(/^www\./, '').toLowerCase()
    path = u.pathname.replace(/^\/|\/$/g, '')
  } catch {
    return { platform: 'link', url, handle: raw }
  }
  const seg = path.split('/')[0] || ''
  if (onDomain(host, 'github.com')) return { platform: 'github', url, handle: seg || 'github' }
  if (onDomain(host, 'linkedin.com')) {
    // linkedin.com/in/<handle>, /company/<name>, /school/<name>
    const parts = path.split('/')
    const handle = (parts[0] === 'in' || parts[0] === 'company' || parts[0] === 'school')
      ? (parts[1] || 'linkedin')
      : (parts[0] || 'linkedin')
    return { platform: 'linkedin', url, handle }
  }
  if (onDomain(host, 'twitter.com') || onDomain(host, 'x.com')) return { platform: 'twitter', url, handle: seg || 'x' }
  if (onDomain(host, 'instagram.com')) return { platform: 'instagram', url, handle: seg || 'instagram' }
  if (onDomain(host, 'youtube.com') || onDomain(host, 'youtu.be')) return { platform: 'youtube', url, handle: seg || 'youtube' }
  if (onDomain(host, 'dev.to')) return { platform: 'devto', url, handle: seg || 'dev.to' }
  return { platform: 'portfolio', url, handle: host }
}

// Map of platform → label, for rendering.
export const PLATFORM_LABEL = {
  github: 'GitHub',
  linkedin: 'LinkedIn',
  twitter: 'X',
  instagram: 'Instagram',
  youtube: 'YouTube',
  devto: 'dev.to',
  portfolio: 'Website',
  link: 'Link',
}
