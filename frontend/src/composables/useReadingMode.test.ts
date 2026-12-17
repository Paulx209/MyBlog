import { afterEach, beforeEach, describe, expect, it, vi } from 'vitest'

import { useReadingMode } from './useReadingMode'

const storage = new Map<string, string>()
const localStorage = {
  getItem: vi.fn((key: string) => storage.get(key) ?? null),
  setItem: vi.fn((key: string, value: string) => storage.set(key, value)),
}
const { readingMode, setReadingMode, toggleReadingMode } = useReadingMode()

beforeEach(() => {
  storage.clear()
  localStorage.getItem.mockClear()
  localStorage.setItem.mockClear()
  vi.stubGlobal('window', { localStorage })
})

afterEach(() => {
  setReadingMode('default')
  vi.unstubAllGlobals()
})

describe('useReadingMode', () => {
  it('toggles rain mode on and off', () => {
    toggleReadingMode()

    expect(readingMode.value).toBe('rain-night')

    toggleReadingMode()

    expect(readingMode.value).toBe('default')
  })

  it('persists the selected ambience without touching theme storage', () => {
    toggleReadingMode()

    expect(localStorage.setItem).toHaveBeenCalledWith('taoge-blog-reading-mode-v1', 'rain-night')
    expect([...storage.keys()]).toEqual(['taoge-blog-reading-mode-v1'])
  })
})
