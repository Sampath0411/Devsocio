import { describe, it, expect } from 'vitest'
import { checkContent } from '../filter.js'

describe('checkContent', () => {
  it('accepts clean text', () => {
    expect(checkContent('Just shipped a new feature with React and Vite!')).toEqual({ clean: true, word: null })
    expect(checkContent('')).toEqual({ clean: true, word: null })
    expect(checkContent()).toEqual({ clean: true, word: null })
  })

  it('flags profanity and reports the offending word', () => {
    const res = checkContent('This is shit code')
    expect(res.clean).toBe(false)
    expect(typeof res.word).toBe('string')
    expect(res.word.toLowerCase()).toBe('shit')
  })

  it('fails open on non-string input rather than throwing', () => {
    expect(() => checkContent(12345)).not.toThrow()
    expect(checkContent(null)).toEqual({ clean: true, word: null })
  })
})
