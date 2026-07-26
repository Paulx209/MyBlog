import { computed, ref } from 'vue'

const STORAGE_KEY = 'my-blog-reading-state-v1'
const READ_THRESHOLD = 95

export interface ReadingStateEntry {
  slug: string
  saved: boolean
  read: boolean
  progress: number
  updatedAt: string
}

const readingStates = ref<Record<string, ReadingStateEntry>>({})
let loaded = false
let storageListenerBound = false
let lifecycleListenerBound = false
let persistTimer: number | null = null

function localStorageOrNull() {
  if (typeof window === 'undefined') {
    return null
  }
  try {
    return window.localStorage
  } catch {
    return null
  }
}

function clampProgress(progress: number) {
  if (!Number.isFinite(progress)) {
    return 0
  }
  return Math.min(100, Math.max(0, Math.round(progress)))
}

function normalizeEntry(slug: string, value?: Partial<ReadingStateEntry>): ReadingStateEntry {
  const progress = clampProgress(value?.progress ?? 0)
  const read = Boolean(value?.read) || progress >= READ_THRESHOLD

  return {
    slug,
    saved: Boolean(value?.saved),
    read,
    progress: read ? 100 : progress,
    updatedAt: value?.updatedAt || new Date().toISOString(),
  }
}

function loadFromStorage() {
  const storage = localStorageOrNull()
  if (!storage) {
    return
  }

  try {
    const raw = storage.getItem(STORAGE_KEY)
    const parsed = raw ? (JSON.parse(raw) as Record<string, Partial<ReadingStateEntry>>) : {}
    readingStates.value = Object.fromEntries(
      Object.entries(parsed)
        .filter(([slug]) => slug.trim().length > 0)
        .map(([slug, entry]) => [slug, normalizeEntry(slug, entry)]),
    )
  } catch {
    readingStates.value = {}
  }
}

function persistToStorage() {
  if (persistTimer !== null) {
    window.clearTimeout(persistTimer)
    persistTimer = null
  }
  const storage = localStorageOrNull()
  if (!storage) {
    return
  }

  try {
    storage.setItem(STORAGE_KEY, JSON.stringify(readingStates.value))
  } catch {
    // Reading progress is an enhancement; private mode or a full quota must not break reading.
  }
}

function schedulePersistence() {
  if (typeof window === 'undefined') {
    return
  }
  if (persistTimer !== null) {
    window.clearTimeout(persistTimer)
  }
  persistTimer = window.setTimeout(persistToStorage, 600)
}

function ensureLoaded() {
  if (!loaded) {
    loadFromStorage()
    loaded = true
  }

  if (localStorageOrNull() && !storageListenerBound) {
    window.addEventListener('storage', (event) => {
      if (event.key === STORAGE_KEY) {
        loadFromStorage()
      }
    })
    storageListenerBound = true
  }

  if (typeof window !== 'undefined' && !lifecycleListenerBound) {
    window.addEventListener('pagehide', persistToStorage)
    document.addEventListener('visibilitychange', () => {
      if (document.visibilityState === 'hidden') {
        persistToStorage()
      }
    })
    lifecycleListenerBound = true
  }
}

function setEntry(slug: string, patch: Partial<ReadingStateEntry>) {
  const normalizedSlug = slug.trim()
  if (!normalizedSlug) {
    return null
  }

  const current = readingStates.value[normalizedSlug] || normalizeEntry(normalizedSlug)
  const next = normalizeEntry(normalizedSlug, {
    ...current,
    ...patch,
    updatedAt: new Date().toISOString(),
  })
  if (
    current.saved === next.saved
    && current.read === next.read
    && current.progress === next.progress
  ) {
    return current
  }
  readingStates.value = {
    ...readingStates.value,
    [normalizedSlug]: next,
  }
  schedulePersistence()
  return next
}

export function useReadingState() {
  ensureLoaded()

  const allReadingStates = computed(() => readingStates.value)

  function stateFor(slug: string) {
    return readingStates.value[slug] || normalizeEntry(slug)
  }

  function progressFor(slug: string) {
    return stateFor(slug).progress
  }

  function isSaved(slug: string) {
    return stateFor(slug).saved
  }

  function isRead(slug: string) {
    return stateFor(slug).read
  }

  function statusLabel(slug: string) {
    const entry = stateFor(slug)
    if (entry.read) {
      return '已读'
    }
    if (entry.saved) {
      return '稍后读'
    }
    if (entry.progress >= 5) {
      return `读到 ${entry.progress}%`
    }
    return ''
  }

  function updateProgress(slug: string, progress: number) {
    const current = stateFor(slug)
    const nextProgress = Math.max(current.progress, clampProgress(progress))
    return setEntry(slug, {
      saved: current.saved,
      read: current.read || nextProgress >= READ_THRESHOLD,
      progress: nextProgress,
    })
  }

  function toggleSaved(slug: string) {
    const current = stateFor(slug)
    return setEntry(slug, {
      saved: !current.saved,
      read: current.read,
      progress: current.progress,
    })
  }

  function markRead(slug: string) {
    const current = stateFor(slug)
    return setEntry(slug, {
      saved: current.saved,
      read: true,
      progress: 100,
    })
  }

  return {
    allReadingStates,
    stateFor,
    progressFor,
    isSaved,
    isRead,
    statusLabel,
    updateProgress,
    toggleSaved,
    markRead,
  }
}
