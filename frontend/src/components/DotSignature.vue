<script setup lang="ts">
import { onBeforeUnmount, onMounted, ref, watch } from 'vue'
import { createDotRenderer, WAVE_INTERVAL_MS } from '@/services/dotSignature'

const props = defineProps<{ theme: string, accent: string, backgroundOnly?: boolean }>()
const surface = ref<HTMLCanvasElement>()
const motion = matchMedia('(prefers-reduced-motion: reduce)')
let frame = 0
let last = 0
let color = ''
let visible = true
let observer: IntersectionObserver
let resize: ResizeObserver
let draw: ReturnType<typeof createDotRenderer>
const pointer = { x: 0, y: 0, weight: 0, active: false }
let moved = false

function move(event: PointerEvent) {
  if (motion.matches || event.pointerType !== 'mouse') return
  pointer.x = event.offsetX
  pointer.y = event.offsetY
  pointer.active = true
  moved = true
}

function tick(now: number) {
  const elapsed = Math.max(0, now - last)
  if (elapsed >= WAVE_INTERVAL_MS || moved || pointer.weight !== Number(pointer.active)) {
    const target = pointer.active ? 1 : 0
    pointer.weight += (target - pointer.weight) * (1 - Math.exp(-elapsed / 55))
    if (Math.abs(target - pointer.weight) < .005) pointer.weight = target
    draw?.(now, color, pointer, props.backgroundOnly)
    last = now
    moved = false
  }
  frame = requestAnimationFrame(tick)
}

function sync() {
  cancelAnimationFrame(frame)
  const canvas = surface.value
  if (!visible || document.hidden || !canvas || !draw) return
  color = getComputedStyle(canvas).color
  const still = motion.matches || !document.hasFocus()
  if (still) {
    pointer.weight = 0
    pointer.active = false
  }
  last = performance.now()
  draw(still ? 0 : last, color, pointer, props.backgroundOnly)
  if (!still) frame = requestAnimationFrame(tick)
}

watch(() => [props.theme, props.accent, props.backgroundOnly], sync, { flush: 'post' })
onMounted(() => {
  const canvas = surface.value!
  resize = new ResizeObserver(() => {
    draw = createDotRenderer(canvas, canvas.clientWidth, canvas.clientHeight)
    sync()
  })
  resize.observe(canvas)
  observer = new IntersectionObserver(([entry]) => {
    const inView = entry.intersectionRatio >= .01
    if (visible === inView) return
    visible = inView
    sync()
  }, { threshold: .01 })
  observer.observe(canvas)
  motion.addEventListener('change', sync)
  document.addEventListener('visibilitychange', sync)
  window.addEventListener('focus', sync)
  window.addEventListener('blur', sync)
})
onBeforeUnmount(() => {
  cancelAnimationFrame(frame)
  resize.disconnect()
  observer.disconnect()
  motion.removeEventListener('change', sync)
  document.removeEventListener('visibilitychange', sync)
  window.removeEventListener('focus', sync)
  window.removeEventListener('blur', sync)
})
</script>

<template>
  <canvas ref="surface" class="dot-signature" role="img" aria-label="etge" :aria-hidden="backgroundOnly"
    @pointermove="move" @pointerleave="pointer.active = false">etge</canvas>
</template>
