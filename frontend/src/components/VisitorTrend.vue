<script setup lang="ts">
import { computed, ref } from 'vue'
import type { VisitorOverview } from '@/services/api'
import { trendDays } from '@/services/visitorAnalytics'

const props = defineProps<{ data: VisitorOverview }>()
const days = computed(() => trendDays(props.data))
const peak = computed(() => Math.ceil(Math.max(4, ...days.value.map(d => d.views)) / 4) * 4)
const selected = ref<number>()
const point = computed(() => days.value[selected.value ?? -1])
const x = (i: number) => days.value.length === 1 ? 500 : 1000 * i / (days.value.length - 1)
const y = (n: number) => 160 - n / peak.value * 160
const lines = computed(() => (['views', 'visitors'] as const).map(key => ({
  key, points: days.value.map((d,i) => x(i) + ',' + y(d[key])).join(' '),
})))
const labels = computed(() => {
  const n = days.value.length
  const step = Math.ceil((n - 1) / 5) || 1
  return days.value.map((day,i) => ({ date: day.date.slice(-5), i }))
    .filter(({ i }) => i === n-1 || (i % step === 0 && n-1-i >= step * .6))
})
function hover(event: PointerEvent) {
  if (!(event.currentTarget instanceof HTMLElement)) return
  const rect = event.currentTarget.getBoundingClientRect()
  selected.value = Math.max(0, Math.min(days.value.length-1,
    Math.round((event.clientX-rect.left) / rect.width * (days.value.length-1))))
}
function move(by: number) {
  selected.value = Math.max(0, Math.min(days.value.length-1, (selected.value ?? days.value.length-1) + by))
}
</script>
<template>
  <section class="v-panel">
    <div class="v-heading"><h2>访问趋势</h2><div class="legend"><span>浏览量</span><span>访客数</span></div></div>
    <div v-if="data.totals.views" class="plot" tabindex="0" role="group" aria-label="访问趋势，左右键查看各时段"
      @pointermove="hover" @pointerdown="hover" @pointerleave="selected = undefined"
      @focus="selected = days.length-1" @blur="selected = undefined"
      @keydown.left.prevent="move(-1)" @keydown.right.prevent="move(1)">
      <div v-for="n in 5" :key="n" class="rule" :style="{top: (n-1)*25+'%'}"><span>{{ peak*(5-n)/4 }}</span></div>
      <svg viewBox="0 0 1000 160" preserveAspectRatio="none" aria-hidden="true">
        <defs><linearGradient id="visitors-fill" x1="0" y1="0" x2="0" y2="1"><stop stop-color="#56886c" stop-opacity=".21"/><stop offset="1" stop-color="#56886c" stop-opacity=".015"/></linearGradient></defs>
        <polygon v-if="days.length>1" :points="'0,160 '+lines[0].points+' 1000,160'" fill="url(#visitors-fill)" />
        <polyline v-for="line in lines" :key="line.key" :points="line.points" fill="none"
          :stroke="line.key==='views'?'#347358':'#bf792c'" stroke-linecap="round" stroke-linejoin="round"
          stroke-width="2.5" vector-effect="non-scaling-stroke"/>
      </svg>
      <template v-for="(day,i) in days" :key="day.date">
        <template v-if="days.length<=10 || i===selected">
          <i v-for="line in lines" :key="line.key" :class="line.key" :style="{left:x(i)/10+'%',top:y(day[line.key])/1.6+'%'}"/>
        </template>
      </template>
      <small v-for="label in labels" :key="label.i" :style="{left:x(label.i)/10+'%'}">{{ label.date }}</small>
      <div v-if="point && selected!==undefined" class="tip" aria-live="polite" :style="{left:'clamp(0px, calc('+x(selected)/10+'% - 64px), 100% - 132px)'}">
        {{ point.date }}<br>浏览 {{ point.views }} · 访客 {{ point.visitors }}
      </div>
    </div>
    <p v-else class="v-empty">所选日期还没有访问记录</p>
  </section>
</template>
<style scoped>
.legend { display:flex; gap:16px; font-size:12px; color:var(--v-muted) }
.legend span::before { content:""; display:inline-block; width:8px;height:8px;margin-right:6px;border-radius:50%;background:#347358 }
.legend span+span::before { background:#bf792c }
.plot { height:172px; position:relative;margin:29px 16px 33px 38px; cursor:crosshair }
.plot svg { position:absolute;inset:0;width:100%;height:100%;overflow:visible }
.rule { position:absolute;width:100%;border-top:1px dashed #e4e9e3 }
.rule span,small { position:absolute;font:11px/1.2 Consolas,monospace;color:var(--v-muted) }
.rule span { right:calc(100% + 9px);transform:translateY(-50%) }
small { top:calc(100% + 11px);transform:translateX(-50%);white-space:nowrap }
i { position:absolute;width:8px;height:8px;background:white;border-radius:50%;border:2px solid #347358;transform:translate(-50%,-50%) }
i.visitors { border-color:#bf792c }
.tip { position:absolute;top:10px;border-radius:9px;background:#233f31;color:white;padding:8px 12px;font-size:12px;line-height:1.8;pointer-events:none }
@media (max-width: 560px) { small:nth-of-type(even):not(:last-of-type){display:none} .legend{gap:8px} }
</style>
