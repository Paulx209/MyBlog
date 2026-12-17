<script setup lang="ts">
import { computed, onUnmounted, ref, watch } from 'vue'
import { ChevronLeft, ChevronRight } from '@lucide/vue'
import { api, type ActivityCategory, type ActivityDay } from '@/services/api'

const props = defineProps<{ active: boolean }>()
const offset = ref(0)
const day = ref<ActivityDay>()
const dayError = ref(false)
const selectedSlot = ref<number>()
const labels: Record<ActivityCategory, string> = { code: '编程', browse: '浏览', chat: '沟通', other: '其他' }
const categories = Object.keys(labels) as ActivityCategory[]
const totals = computed(() => categories.map(category => ({
  category, minutes: (day.value?.spans || []).filter(span => span.category === category)
    .reduce((sum, span) => sum + span.end - span.start, 0),
})))
const minutes = computed(() => totals.value.reduce((sum, entry) => sum + entry.minutes, 0))
const slot = computed(() => {
  if (selectedSlot.value === undefined) return ''
  const from = selectedSlot.value * 30
  const active = new Set(day.value?.spans.filter(s => s.start < from + 30 && s.end > from).map(s => labels[s.category]))
  return clock(from) + '–' + clock(from + 30) + ' · ' + ([...active].join(' / ') || '暂无记录')
})
function clock(n: number) {
  return String(Math.floor(n / 60)).padStart(2, '0') + ':' + (n % 60 ? '30' : '00')
}
function duration(n: number) {
  return (n >= 60 ? Math.floor(n / 60) + 'h ' : '') + (n % 60 || !n ? n % 60 + 'min' : '')
}
function inspectSlot(e: PointerEvent) {
  const rect = (e.currentTarget as HTMLElement).getBoundingClientRect()
  selectedSlot.value = Math.min(47, Math.max(0, Math.floor(48 * (e.clientX - rect.left) / rect.width)))
}
let sequence = 0
let timer: number | undefined
async function loadDay() {
  const id = ++sequence
  try {
    const result = await api.activityDay(offset.value)
    if (id === sequence) {
      day.value = result
      dayError.value = false
    }
  } catch {
    if (id === sequence) dayError.value = true
  }
}
watch([() => props.active, offset], ([active], previous) => {
  window.clearInterval(timer)
  selectedSlot.value = undefined
  if (!active) return
  if (previous?.[1] !== offset.value) day.value = undefined
  void loadDay()
  timer = window.setInterval(loadDay, 60000)
}, { immediate: true })
onUnmounted(() => { sequence++; window.clearInterval(timer) })
</script>

<template>
  <section class="card-journal card-trail" aria-label="最近七天的活动">
    <header>
      <h3>{{ offset ? day?.date.slice(5).replace('-', '/') : '今日' }}足迹</h3>
      <div>
        <button type="button" :disabled="offset === 6" aria-label="前一天" @click="offset++"><ChevronLeft :size="16" /></button>
        <button type="button" :disabled="offset === 0" aria-label="后一天" @click="offset--"><ChevronRight :size="16" /></button>
      </div>
    </header>
    <p aria-live="polite">{{ dayError ? '足迹暂时不可用' : !day ? '读取中…' : slot || (minutes ? '活跃约 ' + duration(minutes) + ' · 北京时间' : '这一天还没有活动记录') }}</p>
    <div class="trail-track" @pointermove="inspectSlot" @pointerdown="inspectSlot" @pointerleave="selectedSlot = undefined">
      <i v-for="span in day?.spans" :key="span.start" :class="span.category"
        :style="{ left: span.start / 14.4 + '%', width: (span.end - span.start) / 14.4 + '%' }"></i>
      <input type="range" min="0" max="47" :value="selectedSlot ?? 0" aria-label="按半小时查看活动"
        :aria-valuetext="slot" @input="selectedSlot = ($event.target as HTMLInputElement).valueAsNumber"
        @focus="selectedSlot ??= 0" @blur="selectedSlot = undefined" />
      <b v-if="selectedSlot !== undefined" :style="{ left: selectedSlot / .48 + '%' }"></b>
    </div>
    <div class="trail-axis"><span v-for="tick in ['00','06','12','18','24']" :key="tick">{{ tick }}</span></div>
    <div class="trail-key">
      <span v-for="entry in totals" :key="entry.category">
        <i :class="entry.category"></i>{{ labels[entry.category] }} {{ duration(entry.minutes) }}
      </span>
    </div>
  </section>
</template>
