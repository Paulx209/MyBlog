import { ref } from 'vue'

export type ReadingModeId = 'default' | 'rain-night'

export interface ReadingModeOption {
  id: ReadingModeId
  label: string
  description: string
}

const STORAGE_KEY = 'taoge-blog-reading-mode-v1'

export const readingModeOptions = [
  {
    id: 'default',
    label: '原生',
    description: '沿用当前主题，保留最安静的阅读环境',
  },
  {
    id: 'rain-night',
    label: '雨夜',
    description: '进入低照度的玻璃雨夜氛围',
  },
] as const satisfies readonly ReadingModeOption[]

const readingMode = ref<ReadingModeId>(readSavedMode())

export function useReadingMode() {
  return {
    readingMode,
    readingModeOptions,
    setReadingMode,
  }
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
