import { computed, ref } from 'vue'
import type { CSSProperties } from 'vue'

export type PublicThemeMode = 'light' | 'dark'

export interface AccentPreset {
  id: string
  label: string
  color: string
}

const STORAGE_KEY = 'timothy-blog-public-theme'
const DEFAULT_ACCENT = '#638b62'

export const accentPresets: AccentPreset[] = [
  { id: 'forest', label: '松绿', color: '#638b62' },
  { id: 'ink', label: '湖蓝', color: '#4f75a8' },
  { id: 'amber', label: '琥珀', color: '#b98638' },
  { id: 'rose', label: '玫瑰', color: '#b66472' },
  { id: 'violet', label: '藤紫', color: '#7a68a8' },
]

interface SavedTheme {
  mode?: PublicThemeMode
  accentId?: string
  customAccent?: string
}

const saved = readSavedTheme()
const themeMode = ref<PublicThemeMode>(saved.mode || preferredSystemMode())
const selectedAccentId = ref(saved.accentId && isKnownAccent(saved.accentId) ? saved.accentId : 'forest')
const customAccentInput = ref(normalizeHex(saved.customAccent || DEFAULT_ACCENT) || DEFAULT_ACCENT)
const articleCoverAccent = ref('')
let initialized = false

const selectedAccentColor = computed(() => {
  if (selectedAccentId.value === 'custom') {
    return usableAccent(customAccentInput.value)
  }
  return accentPresets.find((preset) => preset.id === selectedAccentId.value)?.color || DEFAULT_ACCENT
})

const publicThemeStyle = computed<CSSProperties>(() => {
  const accent = usableAccent(selectedAccentColor.value)
  const coverAccent = usableAccent(articleCoverAccent.value || accent)
  const softOpacity = themeMode.value === 'dark' ? 0.18 : 0.14
  const strongerSoftOpacity = themeMode.value === 'dark' ? 0.28 : 0.22

  return {
    '--public-accent': accent,
    '--public-accent-strong': themeMode.value === 'dark' ? mix(accent, '#ffffff', 0.22) : mix(accent, '#000000', 0.18),
    '--public-accent-soft': rgba(accent, softOpacity),
    '--public-accent-wash': rgba(accent, strongerSoftOpacity),
    '--public-accent-border': rgba(accent, themeMode.value === 'dark' ? 0.38 : 0.28),
    '--public-focus': rgba(accent, 0.24),
    '--article-cover-accent': coverAccent,
    '--article-cover-soft': rgba(coverAccent, themeMode.value === 'dark' ? 0.2 : 0.16),
  } as CSSProperties
})

export function usePublicTheme() {
  ensureInitialized()
  syncDocumentTheme(themeMode.value)

  return {
    accentPresets,
    themeMode,
    selectedAccentId,
    customAccentInput,
    publicThemeStyle,
    toggleThemeMode,
    setThemeMode,
    setAccentPreset,
    setCustomAccent,
    setArticleCoverAccent,
    resetArticleCoverAccent,
  }
}

export async function extractImageAccent(src: string): Promise<string | null> {
  if (!src || typeof window === 'undefined') {
    return null
  }

  return new Promise((resolve) => {
    const image = new Image()
    image.crossOrigin = 'anonymous'
    image.onload = () => {
      try {
        const size = 36
        const canvas = document.createElement('canvas')
        canvas.width = size
        canvas.height = size
        const context = canvas.getContext('2d', { willReadFrequently: true })
        if (!context) {
          resolve(null)
          return
        }
        context.drawImage(image, 0, 0, size, size)
        const pixels = context.getImageData(0, 0, size, size).data
        let red = 0
        let green = 0
        let blue = 0
        let weightTotal = 0

        for (let index = 0; index < pixels.length; index += 4) {
          const alpha = pixels[index + 3]
          if (alpha < 180) {
            continue
          }
          const r = pixels[index]
          const g = pixels[index + 1]
          const b = pixels[index + 2]
          const max = Math.max(r, g, b)
          const min = Math.min(r, g, b)
          const luminanceValue = luminance(r, g, b)
          if (luminanceValue > 0.92 || luminanceValue < 0.08) {
            continue
          }
          const saturationWeight = 1 + (max - min) / 255
          red += r * saturationWeight
          green += g * saturationWeight
          blue += b * saturationWeight
          weightTotal += saturationWeight
        }

        if (weightTotal === 0) {
          resolve(null)
          return
        }

        resolve(usableAccent(rgbToHex(
          Math.round(red / weightTotal),
          Math.round(green / weightTotal),
          Math.round(blue / weightTotal),
        )))
      } catch {
        resolve(null)
      }
    }
    image.onerror = () => resolve(null)
    image.src = src
  })
}

function ensureInitialized() {
  if (initialized) {
    return
  }
  initialized = true

  if (typeof window !== 'undefined') {
    const media = window.matchMedia('(prefers-color-scheme: dark)')
    const listener = (event: MediaQueryListEvent) => {
      if (!readSavedTheme().mode) {
        themeMode.value = event.matches ? 'dark' : 'light'
        syncDocumentTheme(themeMode.value)
      }
    }
    media.addEventListener?.('change', listener)
  }

}

function toggleThemeMode() {
  themeMode.value = themeMode.value === 'dark' ? 'light' : 'dark'
  syncDocumentTheme(themeMode.value)
  persistTheme()
}

function setThemeMode(mode: PublicThemeMode) {
  themeMode.value = mode
  syncDocumentTheme(themeMode.value)
  persistTheme()
}

function setAccentPreset(id: string) {
  if (isKnownAccent(id)) {
    selectedAccentId.value = id
    persistTheme()
  }
}

function setCustomAccent(value: string) {
  const normalized = normalizeHex(value)
  if (!normalized) {
    return
  }
  customAccentInput.value = normalized
  selectedAccentId.value = 'custom'
  persistTheme()
}

function setArticleCoverAccent(value: string | null) {
  articleCoverAccent.value = normalizeHex(value || '') || ''
}

function resetArticleCoverAccent() {
  articleCoverAccent.value = ''
}

function persistTheme() {
  if (typeof window === 'undefined') {
    return
  }
  const payload: SavedTheme = {
    mode: themeMode.value,
    accentId: selectedAccentId.value,
    customAccent: customAccentInput.value,
  }
  try {
    window.localStorage.setItem(STORAGE_KEY, JSON.stringify(payload))
  } catch {
    // Theme changes still apply when storage is unavailable.
  }
}

function syncDocumentTheme(mode: PublicThemeMode) {
  if (typeof document === 'undefined') {
    return
  }
  document.documentElement.dataset.publicTheme = mode
  document.documentElement.style.colorScheme = mode
  document.querySelector<HTMLMetaElement>('#public-theme-color')?.setAttribute(
    'content',
    mode === 'dark' ? '#10140f' : '#f6f7f4',
  )
}

function readSavedTheme(): SavedTheme {
  if (typeof window === 'undefined') {
    return {}
  }
  try {
    const raw = window.localStorage.getItem(STORAGE_KEY)
    return raw ? JSON.parse(raw) as SavedTheme : {}
  } catch {
    return {}
  }
}

function preferredSystemMode(): PublicThemeMode {
  if (typeof window === 'undefined') {
    return 'light'
  }
  return window.matchMedia('(prefers-color-scheme: dark)').matches ? 'dark' : 'light'
}

function isKnownAccent(id: string) {
  return id === 'custom' || accentPresets.some((preset) => preset.id === id)
}

function normalizeHex(value: string) {
  const match = value.trim().match(/^#?([0-9a-fA-F]{6})$/)
  return match ? `#${match[1].toLowerCase()}` : ''
}

function usableAccent(value: string) {
  const normalized = normalizeHex(value) || DEFAULT_ACCENT
  const rgb = hexToRgb(normalized)
  const valueLuminance = luminance(rgb.r, rgb.g, rgb.b)
  if (valueLuminance > 0.82) {
    return mix(normalized, '#000000', 0.46)
  }
  if (valueLuminance < 0.18) {
    return mix(normalized, '#ffffff', 0.38)
  }
  return normalized
}

function hexToRgb(hex: string) {
  const normalized = normalizeHex(hex) || DEFAULT_ACCENT
  return {
    r: Number.parseInt(normalized.slice(1, 3), 16),
    g: Number.parseInt(normalized.slice(3, 5), 16),
    b: Number.parseInt(normalized.slice(5, 7), 16),
  }
}

function rgbToHex(red: number, green: number, blue: number) {
  return `#${[red, green, blue]
    .map((value) => value.toString(16).padStart(2, '0'))
    .join('')}`
}

function mix(left: string, right: string, weight: number) {
  const a = hexToRgb(left)
  const b = hexToRgb(right)
  return rgbToHex(
    Math.round(a.r * (1 - weight) + b.r * weight),
    Math.round(a.g * (1 - weight) + b.g * weight),
    Math.round(a.b * (1 - weight) + b.b * weight),
  )
}

function rgba(hex: string, alpha: number) {
  const rgb = hexToRgb(hex)
  return `rgba(${rgb.r}, ${rgb.g}, ${rgb.b}, ${alpha})`
}

function luminance(red: number, green: number, blue: number) {
  return (0.2126 * red + 0.7152 * green + 0.0722 * blue) / 255
}
