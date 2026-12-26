import { describe, it, expect } from 'vitest'
import {
  isSafeHttpUrl,
  isSafeImageUrl,
  cssImageUrl,
  safeGradient,
  normalizeHttpUrl,
} from '../url.js'

describe('isSafeHttpUrl', () => {
  it('accepts http and https URLs', () => {
    expect(isSafeHttpUrl('https://example.com')).toBe(true)
    expect(isSafeHttpUrl('http://example.com/path?q=1')).toBe(true)
    expect(isSafeHttpUrl('  https://example.com  ')).toBe(true)
  })

  it('rejects dangerous schemes and non-strings', () => {
    expect(isSafeHttpUrl('javascript:alert(1)')).toBe(false)
    expect(isSafeHttpUrl('data:text/html,<script>alert(1)</script>')).toBe(false)
    expect(isSafeHttpUrl('vbscript:msgbox(1)')).toBe(false)
    expect(isSafeHttpUrl('file:///etc/passwd')).toBe(false)
    expect(isSafeHttpUrl('ftp://example.com')).toBe(false)
    expect(isSafeHttpUrl('url(https://example.com/x.png)')).toBe(false)
    expect(isSafeHttpUrl('')).toBe(false)
    expect(isSafeHttpUrl('   ')).toBe(false)
    expect(isSafeHttpUrl(null)).toBe(false)
    expect(isSafeHttpUrl(undefined)).toBe(false)
    expect(isSafeHttpUrl(123)).toBe(false)
  })

  it('rejects relative and malformed URLs', () => {
    expect(isSafeHttpUrl('/relative/path')).toBe(false)
    expect(isSafeHttpUrl('not a url')).toBe(false)
  })
})

describe('isSafeImageUrl', () => {
  it('accepts https URLs with a hostname', () => {
    expect(isSafeImageUrl('https://cdn.example.com/a.png')).toBe(true)
    expect(isSafeImageUrl('https://api.dicebear.com/7.x/pixel-art/svg?seed=a')).toBe(true)
  })

  it('rejects http, javascript:, data: and CSS payloads', () => {
    expect(isSafeImageUrl('http://cdn.example.com/a.png')).toBe(false)
    expect(isSafeImageUrl('javascript:alert(1)')).toBe(false)
    expect(isSafeImageUrl('data:image/svg+xml,<svg onload=alert(1)>')).toBe(false)
    expect(isSafeImageUrl('url(https://example.com/x.png)')).toBe(false)
    expect(isSafeImageUrl('https://')).toBe(false)
    expect(isSafeImageUrl('')).toBe(false)
    expect(isSafeImageUrl(null)).toBe(false)
  })
})

describe('cssImageUrl', () => {
  it('wraps a safe https URL in url("...")', () => {
    expect(cssImageUrl('https://cdn.example.com/a.png')).toBe('url("https://cdn.example.com/a.png")')
  })

  it('encodes quotes, parens, backslashes and whitespace in the href', () => {
    const out = cssImageUrl('https://example.com/a b"c(d)\\e.png')
    expect(out.startsWith('url("')).toBe(true)
    expect(out.endsWith('")')).toBe(true)
    // The inner value must not contain raw quotes/parens/backslashes/spaces.
    const inner = out.slice(5, -2)
    expect(/["\\()\s]/.test(inner)).toBe(false)
    expect(inner).toContain('%20')
  })

  it('rejects dangerous or invalid inputs', () => {
    expect(cssImageUrl('javascript:alert(1)')).toBe('')
    expect(cssImageUrl('data:image/png;base64,AAAA')).toBe('')
    expect(cssImageUrl('url(https://example.com/x)')).toBe('')
    expect(cssImageUrl('')).toBe('')
    expect(cssImageUrl('  ')).toBe('')
    expect(cssImageUrl(null)).toBe('')
    expect(cssImageUrl(42)).toBe('')
  })
})

describe('safeGradient', () => {
  it('accepts simple linear-gradient strings', () => {
    const g = 'linear-gradient(135deg, #2743F0 0%, #161513 100%)'
    expect(safeGradient(g)).toBe(g)
    expect(safeGradient('linear-gradient(135deg, #EDF0FE, #E9E4DA)')).toBe('linear-gradient(135deg, #EDF0FE, #E9E4DA)')
    expect(safeGradient('  linear-gradient(to right, rgb(1, 2, 3), rgba(1,2,3,0.5))  ')).toBe('linear-gradient(to right, rgb(1, 2, 3), rgba(1,2,3,0.5))')
  })

  it('rejects url() injection and other CSS payloads', () => {
    expect(safeGradient('linear-gradient(red, url(https://evil.example/x.png))')).toBe('')
    expect(safeGradient('url(javascript:alert(1))')).toBe('')
    expect(safeGradient('linear-gradient(red); background: url(evil)')).toBe('')
    expect(safeGradient('radial-gradient(red, blue)')).toBe('')
    expect(safeGradient('expression(alert(1))')).toBe('')
    expect(safeGradient('linear-gradient(red, blue) url(https://x)')).toBe('')
  })

  it('rejects non-strings and empty values', () => {
    expect(safeGradient('')).toBe('')
    expect(safeGradient(null)).toBe('')
    expect(safeGradient(undefined)).toBe('')
    expect(safeGradient(123)).toBe('')
  })
})

describe('normalizeHttpUrl', () => {
  it('returns href for safe URLs', () => {
    expect(normalizeHttpUrl('https://example.com')).toBe('https://example.com/')
    expect(normalizeHttpUrl('http://example.com/a')).toBe('http://example.com/a')
  })

  it('prepends https:// when no scheme is present', () => {
    expect(normalizeHttpUrl('example.com/foo')).toBe('https://example.com/foo')
    expect(normalizeHttpUrl('github.com/user')).toBe('https://github.com/user')
  })

  it('rejects dangerous schemes', () => {
    expect(normalizeHttpUrl('javascript:alert(1)')).toBeNull()
    expect(normalizeHttpUrl('data:text/html,hi')).toBeNull()
    expect(normalizeHttpUrl('vbscript:msgbox(1)')).toBeNull()
    expect(normalizeHttpUrl('file:///c:/x')).toBeNull()
    expect(normalizeHttpUrl('ftp://example.com')).toBeNull()
    expect(normalizeHttpUrl('url(https://example.com)')).toBeNull()
  })

  it('rejects empty / non-string values', () => {
    expect(normalizeHttpUrl('')).toBeNull()
    expect(normalizeHttpUrl('   ')).toBeNull()
    expect(normalizeHttpUrl(null)).toBeNull()
    expect(normalizeHttpUrl(undefined)).toBeNull()
  })
})
