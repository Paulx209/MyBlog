import { afterEach, beforeEach, describe, expect, it, vi } from 'vitest'
import { album, clearAlbum, localOnly, visit } from './keepsakes'

describe('private postcard collection', () => {
  const at = (time: string) => new Date('2026-12-17T' + time + ':00+08:00')
  beforeEach(() => {
    let value: string | null = null
    vi.stubGlobal('localStorage', {
      setItem: (_: string, v: string) => { value = v },
      getItem: () => value,
      removeItem: () => { value = null },
    })
    clearAlbum()
  })
  afterEach(() => vi.unstubAllGlobals())

  it.each([
    ['04:59', 'night'], ['05:00', 'dawn'], ['07:59', 'dawn'], ['08:00', 'day'],
    ['16:59', 'day'], ['17:00', 'dusk'], ['18:59', 'dusk'], ['19:00', 'night'],
  ])('selects the Beijing scene at %s', (time, scene) => {
    expect(visit('wave', at(time)).scene).toBe(scene)
    expect(album().cards).toEqual({ [scene]: '2026-12-17' })
  })

  it('separates music and code from offline history, with no private content retained', () => {
    const activities = [
      { type: 'IDEA', label: 'IDEA', music: false },
      { type: 'MUSIC', label: 'music', music: true, detail: 'secret track' },
    ]
    const presence = { online: false, viewerCount: 1, activities }
    expect(visit('wave', at('20:00'), presence).earned).toEqual(['hello'])
    const live = { ...presence, online: true }
    expect(visit('wave', at('23:00'), live).earned).toEqual(['night', 'music', 'code'])
    expect(visit('wave', at('23:01'), live).earned).toEqual([])
    expect(JSON.stringify(album())).not.toMatch(/secret track|IDEA/)
  })

  it('counts distinct visits and completed reads, caps history and clears it', () => {
    for (let id = 1; id <= 7; id++) {
      const date = new Date(Date.UTC(2026, 11, id))
      visit('read', date, null, id)
      visit('read', date, null, id)
    }
    expect(album().awards).toEqual({ again: '2026-12-03', read: '2026-12-05' })
    expect(album().reads).toHaveLength(5)
    expect(album().dates).toHaveLength(3)
    clearAlbum()
    expect(album().awards).toEqual({})
  })

  it('recovers from malformed data and denied storage', () => {
    localStorage.setItem('etge-keepsakes-v1', '{broken')
    expect(album().dates).toEqual([])
    vi.stubGlobal('localStorage', undefined)
    visit('wave', at('12:00'))
    expect(localOnly()).toBe(true)
    expect(album().cards.day).toBe('2026-12-17')
  })
})
