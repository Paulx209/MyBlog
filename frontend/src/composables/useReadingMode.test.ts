import { afterEach, describe, expect, it } from 'vitest'

import { useReadingMode } from './useReadingMode'

const { readingMode, readingModeOptions, setReadingMode } = useReadingMode()

afterEach(() => {
  setReadingMode('default')
})

describe('useReadingMode', () => {
  it('exposes the native and rain-night modes in a stable order', () => {
    expect(readingModeOptions.map((mode) => mode.id)).toEqual(['default', 'rain-night'])
  })

  it('updates the shared reading mode', () => {
    setReadingMode('rain-night')

    expect(readingMode.value).toBe('rain-night')
  })
})
