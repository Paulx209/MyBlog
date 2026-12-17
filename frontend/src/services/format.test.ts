import { describe, expect, it } from 'vitest'

import { articleCoverUrl, coverFor } from './format'

describe('article covers', () => {
  it('uses the same default for missing, null and blank covers', () => {
    const expected = 'https://etge209.bj.bcebos.com/blog-images/blog-covers/v1/007.webp'
    expect(coverFor({ id: 6 })).toBe(expected)
    for (const coverUrl of [null, '', '   ']) {
      expect(coverFor({ id: 6, coverUrl })).toBe(expected)
    }
  })

  it('covers a full cycle exactly once, including the wrap at 50', () => {
    const covers = Array.from({ length: 50 }, (_, index) => coverFor({ id: index + 2 }))
    expect(new Set(covers).size).toBe(50)
    expect(articleCoverUrl({ id: 49 })).toMatch(/\/050\.webp$/)
    expect(articleCoverUrl({ id: 50 })).toMatch(/\/001\.webp$/)
    expect(articleCoverUrl({ id: 52 })).toBe(covers[0])
  })

  it('respects custom covers and existing Unsplash thumbnail settings', () => {
    expect(coverFor({ id: 6, coverUrl: ' /uploads/custom.png ' })).toBe('/uploads/custom.png')
    const url = 'https://example.org/custom.webp?size=large'
    expect(coverFor({ id: 6, coverUrl: url })).toBe(url)
    const thumbnail = new URL(coverFor({ id: 6, coverUrl: 'https://images.unsplash.com/photo-123' }))
    expect(thumbnail.searchParams.get('w')).toBe('480')
    expect(thumbnail.searchParams.get('q')).toBe('76')
  })
})
