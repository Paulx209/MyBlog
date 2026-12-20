<script setup lang="ts">
import {computed, onBeforeUnmount, onMounted, ref, watch} from 'vue'
import {clock, duration, labels, trailReader, type Trail, type Slot} from '@/services/activityTrail'

// Each of the 48 columns is one half-hour. The crest is proportional to recorded
// minutes, with a light wash of ASCII characters below it. No idle animation.
function paint(canvas: HTMLCanvasElement, slots: Slot[] | undefined, selected: number | null) {
  const width = canvas.clientWidth, height = canvas.clientHeight
  const ctx = canvas.getContext('2d')
  if (!ctx || !width || !height) return
  const scale = Math.min(devicePixelRatio || 1, 2)
  if (canvas.width !== Math.round(width * scale) || canvas.height !== Math.round(height * scale)) {
    canvas.width = Math.round(width * scale)
    canvas.height = Math.round(height * scale)
  }
  ctx.setTransform(scale, 0, 0, scale, 0, 0)
  ctx.clearRect(0, 0, width, height)
  const step = width / 48
  const base = height - 4
  const size = Math.min(10, step * 1.78, height * .17)
  const level = (minutes: number) => base - 5 - (base - 5 - size / 2) * minutes / 30
  ctx.font = '600 ' + size + 'px Consolas, monospace'
  ctx.textAlign = 'center'
  ctx.textBaseline = 'middle'
  ctx.fillStyle = getComputedStyle(canvas).color
  for (let i = 0; i < 48; i++) {
    const x = (i + .5) * step
    const minutes = slots?.[i].minutes || 0
    const highlight = i === selected
    ctx.globalAlpha = highlight ? 1 : .34
    ctx.fillRect(x - .8, base, 1.6, 1.6)
    if (highlight) {
      ctx.globalAlpha = .08
      ctx.fillRect(i * step, 0, step, base)
    }
    if (!minutes) continue
    const top = level(minutes)
    const next = slots?.[i+1]?.minutes
    // A dotted contour joins adjacent readings, stopping at every empty slot.
    if (next) {
      const rise = level(next) - top
      const dots = Math.ceil(Math.hypot(step, rise) / 3)
      ctx.globalAlpha = .46
      for (let k = 1; k < dots; k++) {
        ctx.fillRect(x + step * k / dots - .7, top + rise * k / dots - .7, 1.4, 1.4)
      }
    }
    const contrast = highlight ? 1 : selected == null ? .8 : .52
    ctx.globalAlpha = contrast
    ctx.fillText(highlight ? 'x' : '+', x, top)
    for (let j = 1, y = base - size; y > top + size * .52; j++, y -= size * .87) {
      const density = (base - y) / (base - top)
      const ink = '.::~+*x'
      const index = Math.round((ink.length - 1) * density * (.8 + .2 * Math.cos(i * 19 + j * 7)))
      ctx.globalAlpha = contrast * (.23 + .52 * density)
      ctx.fillText(ink[index], x, y)
    }
  }
  ctx.globalAlpha = 1
}

function describe(slot: Slot) {
  const day = slot.start < 0 ? '昨 ' : '今 '
  const period = day + clock(slot.start) + '–' + (slot.start < 0 && slot.start + 30 >= 0 ? '今 ' : '') + clock(slot.start + 30)
  const detail = Object.entries(slot.counts).sort((a,b) => b[1] - a[1])
    .map(([key, value]) => labels[key] + ' ' + value + ' 分').join(' · ')
  return {period, detail}
}


const canvas = ref<HTMLCanvasElement>()
const control = ref<HTMLInputElement>()
const trail = ref<Trail>()
const index = ref(47)
const active = ref(false)
const error = ref(false)
const selection = computed(() => {
  const slot = trail.value?.slots[index.value]
  if (!slot) return
  return {...describe(slot), total:slot.minutes ? '活跃 ' + duration(slot.minutes) : '暂无记录'}
})
const total = computed(() => {
  if (!trail.value) return error.value ? '足迹暂不可用' : '读取足迹中…'
  return trail.value.total ? '活跃 ' + duration(trail.value.total) : '暂无活动记录'
})
const read = trailReader()
let visible = false, busy = false
let timer: number | undefined
const cleanup = new AbortController()
function redraw() {
  if (canvas.value && visible) paint(canvas.value, trail.value?.slots, active.value ? index.value : null)
}
async function refresh() {
  clearTimeout(timer)
  if (busy || !visible || document.hidden || cleanup.signal.aborted) return
  busy = true
  try {
    trail.value = await read()
    error.value = false
  } catch {
    error.value = true
    trail.value = undefined
    active.value = false
  } finally {
    busy = false
    if (visible && !document.hidden && !cleanup.signal.aborted) timer = window.setTimeout(refresh,60000)
  }
  redraw()
}
function inspect(event: PointerEvent) {
  const input = control.value
  if (!input || !trail.value) return
  if (event.pointerType === 'touch' && event.type === 'pointerdown') input.focus({preventScroll:true})
  const rect = input.getBoundingClientRect()
  const col = Math.floor(48 * (event.clientX - rect.left) / rect.width)
  index.value = Math.max(0, Math.min(47, col))
  active.value = true
}
function leave(event: PointerEvent) {
  if (event.pointerType !== 'touch' && !control.value?.matches(':focus-visible')) active.value = false
}
watch([index,active],redraw)
const props = defineProps<{theme:string}>()
watch(() => props.theme, redraw, {flush:'post'})
onMounted(() => {
  const el = canvas.value!
  const size = new ResizeObserver(redraw)
  const visibility = new IntersectionObserver(([entry]) => {
    visible = entry.intersectionRatio > 0
    void refresh()
  }, {threshold:.01})
  size.observe(el)
  visibility.observe(el)
  document.addEventListener('visibilitychange',refresh,{signal:cleanup.signal})
  cleanup.signal.onabort = () => { size.disconnect(); visibility.disconnect(); clearTimeout(timer) }
})
onBeforeUnmount(() => cleanup.abort())
</script>

<template>
  <figure class="mountains" aria-label="北京时间近 24 小时的活动足迹">
    <figcaption>
      <span id="trail-period">{{ active && selection ? selection.period : '近 24 小时' }}</span>
      <span id="trail-total">{{ active && selection ? selection.total : total }}</span>
    </figcaption>
    <div class="trail-plot">
      <canvas id="terrain" ref="canvas" aria-hidden="true"></canvas>
      <input ref="control" v-model.number="index" type="range" min="0" max="47" step="1" :disabled="!trail"
        aria-label="按半小时查看活动足迹" aria-describedby="trail-help"
        :aria-valuetext="selection && [selection.period,selection.total,selection.detail].filter(Boolean).join('，')"
        @pointermove="inspect" @pointerdown="inspect" @pointerleave="leave" @pointercancel="control?.blur()"
        @focus="active=true" @blur="active=false" @keydown.esc="control?.blur()" />
    </div>
    <div class="journal-trail-axis" aria-hidden="true">
      <template v-if="trail"><span>昨 {{ clock(trail.end) }}</span><span>{{ clock(trail.end - 720) }}</span><span>今 {{ clock(trail.end) }}</span></template>
    </div>
    <span id="trail-help">每半小时一列，越高表示活动时间越长。用左右方向键查看各时段。</span>
    <div class="trail-detail">{{ active ? selection?.detail : '' }}</div>
  </figure>
</template>
