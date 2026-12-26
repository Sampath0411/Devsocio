// @vitest-environment jsdom
import { describe, it, expect } from 'vitest'
import { clean, cleanCode } from '../sanitize.js'

describe('clean', () => {
  it('keeps plain text intact', () => {
    expect(clean('Hello, world!')).toBe('Hello, world!')
    expect(clean('Code & coffee <3')).toBe('Code &amp; coffee &lt;3')
  })

  it('strips script and HTML tags', () => {
    expect(clean('<script>alert("xss")</script>Hi')).toBe('Hi')
    expect(clean('<img src=x onerror=alert(1)>text')).toBe('text')
    expect(clean('<b>bold</b>')).toBe('bold')
  })

  it('neutralizes javascript: URIs inside attributes/hrefs', () => {
    const out = clean('<a href="javascript:alert(1)">click</a>')
    expect(out).toBe('click')
  })

  it('returns empty string for nullish / empty input', () => {
    expect(clean('')).toBe('')
    expect(clean(null)).toBe('')
    expect(clean(undefined)).toBe('')
  })

  it('escapes entities so markup cannot re-form after decoding', () => {
    const out = clean('&lt;script&gt;alert(1)&lt;/script&gt;')
    expect(out).not.toContain('<script>')
  })
})

describe('cleanCode', () => {
  it('keeps code characters while stripping tags', () => {
    expect(cleanCode('const x = a < b && c > d')).toBe('const x = a &lt; b &amp;&amp; c &gt; d')
    expect(cleanCode('<script>evil()</script>safe()')).toBe('safe()')
    expect(cleanCode('')).toBe('')
    expect(cleanCode(null)).toBe('')
  })
})
