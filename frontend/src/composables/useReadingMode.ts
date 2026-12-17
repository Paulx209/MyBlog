import { ref } from 'vue'

export type ReadingModeId = 'default' | 'rain-night'

const STORAGE_KEY = 'taoge-blog-reading-mode-v1'
const readingMode = ref<ReadingModeId>(readSavedMode())

export function useReadingMode() {
  return {
    readingMode,
    setReadingMode,
    toggleReadingMode,
  }
}

function toggleReadingMode() {
  setReadingMode(readingMode.value === 'rain-night' ? 'default' : 'rain-night')
}

function setReadingMode(mode: ReadingModeId) {
  readingMode.value = mode
  if (typeof window === 'undefined') {
    return
  }
  try {
    window.localStorage.setItem(STORAGE_KEY, mode)
  } catch {
    // Reading ambience remains usable when storage is unavailable.
  }
}

function readSavedMode(): ReadingModeId {
  if (typeof window === 'undefined') {
    return 'default'
  }
  try {
    const value = window.localStorage.getItem(STORAGE_KEY)
    return value === 'rain-night' ? value : 'default'
  } catch {
    return 'default'
  }
}
