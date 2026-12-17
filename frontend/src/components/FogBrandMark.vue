<script setup lang="ts">
import { computed, nextTick, onBeforeUnmount, onMounted, ref, watch, type CSSProperties } from 'vue'

import type { PublicThemeMode } from '@/composables/usePublicTheme'

const props = defineProps<{
  label: string
  theme: PublicThemeMode
}>()

const PROFILE_FOG_SESSION_KEY = 'taoge-blog-brand-fog-cleared-v1'
const GRID_COLUMNS = 12
const GRID_ROWS = 4
const COMPLETE_RATIO = 0.58

const rootRef = ref<HTMLElement | null>(null)
const canvasRef = ref<HTMLCanvasElement | null>(null)
const fogCleared = ref(hasClearedFog())
const passiveFog = ref(false)
const cursorVisible = ref(false)
const cursorX = ref(0)
const cursorY = ref(0)

const cursorStyle = computed<CSSProperties>(() => ({
  left: `${cursorX.value}px`,
  top: `${cursorY.value}px`,
}))

let context: CanvasRenderingContext2D | null = null
let resizeObserver: ResizeObserver | null = null
let motionPreference: MediaQueryList | null = null
let activePointerId: number | null = null
let passiveTimer: number | undefined
let pixelRatio = 1
const clearedCells = new Set<string>()

function prefersReducedMotion() {
  return typeof window !== 'undefined' && window.matchMedia('(prefers-reduced-motion: reduce)').matches
}

function hasClearedFog() {
  if (typeof window === 'undefined') {
    return true
  }
  try {
    return window.sessionStorage.getItem(PROFILE_FOG_SESSION_KEY) === '1'
  } catch {
    return false
  }
}

function rememberClearedFog() {
  try {
    window.sessionStorage.setItem(PROFILE_FOG_SESSION_KEY, '1')
  } catch {
    // The brand remains readable when session storage is unavailable.
  }
}

function configureFog() {
  const canvas = canvasRef.value
  if (!canvas || fogCleared.value || motionPreference?.matches) {
    return
  }

  const rect = canvas.getBoundingClientRect()
  if (rect.width <= 0 || rect.height <= 0) {
    return
  }

  pixelRatio = Math.min(window.devicePixelRatio || 1, 1.5)
  canvas.width = Math.round(rect.width * pixelRatio)
  canvas.height = Math.round(rect.height * pixelRatio)
  context = canvas.getContext('2d')
  clearedCells.clear()
  drawFog(rect.width, rect.height)
}

function drawFog(width: number, height: number) {
  if (!context) {
    return
  }

  context.setTransform(1, 0, 0, 1, 0, 0)
  context.clearRect(0, 0, width * pixelRatio, height * pixelRatio)
  context.setTransform(pixelRatio, 0, 0, pixelRatio, 0, 0)

  const dark = props.theme === 'dark'
  const fogGradient = context.createLinearGradient(0, 0, width, height)
  fogGradient.addColorStop(0, dark ? 'rgba(214, 226, 216, 0.42)' : 'rgba(233, 238, 231, 0.72)')
  fogGradient.addColorStop(0.48, dark ? 'rgba(176, 195, 181, 0.34)' : 'rgba(218, 227, 216, 0.62)')
  fogGradient.addColorStop(1, dark ? 'rgba(224, 233, 225, 0.38)' : 'rgba(242, 244, 239, 0.66)')
  context.fillStyle = fogGradient
  context.fillRect(0, 0, width, height)

  const hazeCount = Math.max(18, Math.round(width / 4))
  for (let index = 0; index < hazeCount; index += 1) {
    const x = Math.random() * width
    const y = Math.random() * height
    const radius = 0.7 + Math.random() * 2.2
    context.beginPath()
    context.arc(x, y, radius, 0, Math.PI * 2)
    context.fillStyle = dark
      ? `rgba(240, 247, 241, ${0.06 + Math.random() * 0.1})`
      : `rgba(255, 255, 255, ${0.1 + Math.random() * 0.18})`
    context.fill()
  }

  const beadCount = Math.max(5, Math.round(width / 26))
  for (let index = 0; index < beadCount; index += 1) {
    const x = 6 + Math.random() * Math.max(width - 12, 1)
    const y = 5 + Math.random() * Math.max(height - 10, 1)
    const radius = 1 + Math.random() * 1.7
    context.beginPath()
    context.arc(x, y, radius, 0, Math.PI * 2)
    context.fillStyle = dark
      ? 'rgba(246, 252, 248, 0.22)'
      : 'rgba(116, 139, 119, 0.18)'
    context.fill()
  }
}

function updateCursor(event: PointerEvent) {
  const root = rootRef.value
  if (!root) {
    return
  }
  const rect = root.getBoundingClientRect()
  cursorX.value = event.clientX - rect.left
  cursorY.value = event.clientY - rect.top
}

function markCoveredCells(x: number, y: number, width: number, height: number, radius: number) {
  for (let row = 0; row < GRID_ROWS; row += 1) {
    for (let column = 0; column < GRID_COLUMNS; column += 1) {
      const cellX = ((column + 0.5) / GRID_COLUMNS) * width
      const cellY = ((row + 0.5) / GRID_ROWS) * height
      if (Math.hypot(cellX - x, cellY - y) <= radius * 1.12) {
        clearedCells.add(`${column}:${row}`)
      }
    }
  }

  if (clearedCells.size / (GRID_COLUMNS * GRID_ROWS) >= COMPLETE_RATIO) {
    completeFog()
  }
}

function eraseFog(event: PointerEvent) {
  const canvas = canvasRef.value
  if (!canvas || !context || fogCleared.value) {
    return
  }

  const rect = canvas.getBoundingClientRect()
  const x = event.clientX - rect.left
  const y = event.clientY - rect.top
  const radius = Math.max(18, Math.min(28, rect.width * 0.15))
  const brush = context.createRadialGradient(x, y, radius * 0.18, x, y, radius)
  brush.addColorStop(0, 'rgba(0, 0, 0, 0.98)')
  brush.addColorStop(0.62, 'rgba(0, 0, 0, 0.76)')
  brush.addColorStop(1, 'rgba(0, 0, 0, 0)')

  context.save()
  context.globalCompositeOperation = 'destination-out'
  context.fillStyle = brush
  context.beginPath()
  context.arc(x, y, radius, 0, Math.PI * 2)
  context.fill()
  context.restore()
  markCoveredCells(x, y, rect.width, rect.height, radius)
}

function completeFog() {
  window.clearTimeout(passiveTimer)
  fogCleared.value = true
  cursorVisible.value = false
  activePointerId = null
  rememberClearedFog()
}

function scheduleFogLifecycle() {
  window.clearTimeout(passiveTimer)
  passiveFog.value = false
  if (fogCleared.value || motionPreference?.matches) {
    return
  }

  passiveTimer = window.setTimeout(() => {
    passiveFog.value = true
  }, 2200)
}

function observeSize() {
  if (!resizeObserver) {
    resizeObserver = new ResizeObserver(configureFog)
  }
  if (rootRef.value) {
    resizeObserver.observe(rootRef.value)
  }
}

function handlePointerEnter(event: PointerEvent) {
  passiveFog.value = false
  if (event.pointerType === 'mouse' && !fogCleared.value) {
    cursorVisible.value = true
    updateCursor(event)
  }
}

function handlePointerDown(event: PointerEvent) {
  if (fogCleared.value) {
    return
  }
  activePointerId = event.pointerId
  try {
    rootRef.value?.setPointerCapture?.(event.pointerId)
  } catch {
    // The pointer may already be cancelled; erasing still works without capture.
  }
  cursorVisible.value = true
  updateCursor(event)
  eraseFog(event)
}

function handlePointerMove(event: PointerEvent) {
  if (fogCleared.value) {
    return
  }
  updateCursor(event)
  if (event.pointerType === 'mouse') {
    cursorVisible.value = true
    eraseFog(event)
    return
  }
  if (activePointerId === event.pointerId) {
    cursorVisible.value = true
    eraseFog(event)
  }
}

function handlePointerEnd(event: PointerEvent) {
  if (activePointerId === event.pointerId) {
    activePointerId = null
  }
  if (event.pointerType !== 'mouse') {
    cursorVisible.value = false
  }
}

function handlePointerLeave(event: PointerEvent) {
  if (event.pointerType === 'mouse') {
    cursorVisible.value = false
  }
}

function handleMotionChange(event: MediaQueryListEvent) {
  if (event.matches) {
    window.clearTimeout(passiveTimer)
    fogCleared.value = true
    cursorVisible.value = false
  } else if (!hasClearedFog()) {
    fogCleared.value = false
    observeSize()
    void nextTick(configureFog)
    scheduleFogLifecycle()
  }
}

watch(
  () => [props.label, props.theme],
  () => {
    if (!fogCleared.value) {
      void nextTick(configureFog)
    }
  },
)

onMounted(() => {
  motionPreference = window.matchMedia('(prefers-reduced-motion: reduce)')
  motionPreference.addEventListener?.('change', handleMotionChange)
  if (motionPreference.matches) {
    fogCleared.value = true
    return
  }
  observeSize()
  void nextTick(configureFog)
  scheduleFogLifecycle()
})

onBeforeUnmount(() => {
  window.clearTimeout(passiveTimer)
  resizeObserver?.disconnect()
  motionPreference?.removeEventListener?.('change', handleMotionChange)
})
</script>

<template>
  <h1
    ref="rootRef"
    class="fog-brand-mark"
    :class="{
      'is-cleared': fogCleared,
      'is-passive': passiveFog && !fogCleared,
      'has-cursor': cursorVisible && !fogCleared,
    }"
    :aria-label="label"
    @pointerenter="handlePointerEnter"
    @pointerdown="handlePointerDown"
    @pointermove="handlePointerMove"
    @pointerup="handlePointerEnd"
    @pointercancel="handlePointerEnd"
    @pointerleave="handlePointerLeave"
  >
    <span class="fog-brand-text">{{ label }}</span>
    <canvas v-if="!fogCleared" ref="canvasRef" aria-hidden="true"></canvas>
    <i v-if="!fogCleared" class="fog-brand-cursor" :style="cursorStyle" aria-hidden="true"></i>
  </h1>
</template>
