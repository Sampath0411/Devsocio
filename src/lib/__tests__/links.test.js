import { describe, it, expect } from 'vitest'
import { detectLink, PLATFORM_LABEL } from '../links.js'

describe('detectLink', () => {
  it('returns null for empty input', () => {
    expect(detectLink('')).toBeNull()
    expect(detectLink(null)).toBeNull()
    expect(detectLink(undefined)).toBeNull()
  })

  it('detects GitHub profiles and repos', () => {
    expect(detectLink('https://github.com/torvalds')).toEqual({
      platform: 'github',
      url: 'https://github.com/torvalds',
      handle: 'torvalds',
    })
    expect(detectLink('github.com/vercel/next.js')).toMatchObject({
      platform: 'github',
      handle: 'vercel',
    })
    expect(detectLink('https://www.github.com/')).toMatchObject({
      platform: 'github',
      handle: 'github',
    })
  })

  it('detects LinkedIn profiles, companies and schools', () => {
    expect(detectLink('https://www.linkedin.com/in/jane-doe/')).toMatchObject({
      platform: 'linkedin',
      handle: 'jane-doe',
    })
    expect(detectLink('https://linkedin.com/company/acme')).toMatchObject({
      platform: 'linkedin',
      handle: 'acme',
    })
    expect(detectLink('https://linkedin.com/school/mit')).toMatchObject({
      platform: 'linkedin',
      handle: 'mit',
    })
    expect(detectLink('https://linkedin.com/feed')).toMatchObject({
      platform: 'linkedin',
      handle: 'feed',
    })
    expect(detectLink('https://linkedin.com/')).toMatchObject({
      platform: 'linkedin',
      handle: 'linkedin',
    })
  })

  it('detects X / Twitter, Instagram, YouTube and dev.to', () => {
    expect(detectLink('https://twitter.com/devsocio')).toMatchObject({
      platform: 'twitter',
      handle: 'devsocio',
    })
    expect(detectLink('https://x.com/devsocio')).toMatchObject({ platform: 'twitter', handle: 'devsocio' })
    expect(detectLink('https://www.instagram.com/builder/')).toMatchObject({
      platform: 'instagram',
      handle: 'builder',
    })
    expect(detectLink('https://youtube.com/@channel')).toMatchObject({
      platform: 'youtube',
      handle: '@channel',
    })
    expect(detectLink('https://youtu.be/abc123')).toMatchObject({
      platform: 'youtube',
      handle: 'abc123',
    })
    expect(detectLink('https://dev.to/someone')).toMatchObject({
      platform: 'devto',
      handle: 'someone',
    })
  })

  it('falls back to portfolio host for other sites', () => {
    expect(detectLink('https://janedoe.dev/projects')).toMatchObject({
      platform: 'portfolio',
      handle: 'janedoe.dev',
    })
    expect(detectLink('example.com')).toMatchObject({
      platform: 'portfolio',
      handle: 'example.com',
    })
  })

  it('does not treat lookalike hosts as known platforms', () => {
    expect(detectLink('https://notgithub.com/user')).toMatchObject({ platform: 'portfolio', handle: 'notgithub.com' })
    expect(detectLink('https://github.com.evil.example/user')).toMatchObject({ platform: 'portfolio', handle: 'github.com.evil.example' })
    expect(detectLink('https://x.com.evil.example/user')).toMatchObject({ platform: 'portfolio' })
    expect(detectLink('https://dev.to.evil.example/user')).toMatchObject({ platform: 'portfolio' })
  })

  it('keeps the raw value as handle when URL parsing fails', () => {
    const out = detectLink('http://[bad')
    expect(out).toEqual({ platform: 'link', url: 'http://[bad', handle: 'http://[bad' })
  })

  it('exposes labels for every platform it can return', () => {
    for (const p of ['github', 'linkedin', 'twitter', 'instagram', 'youtube', 'devto', 'portfolio', 'link']) {
      expect(typeof PLATFORM_LABEL[p]).toBe('string')
      expect(PLATFORM_LABEL[p].length).toBeGreaterThan(0)
    }
  })
})
