<script setup lang="ts">
import { computed } from 'vue'
import type { VisitorOverview } from '@/services/api'

const props = defineProps<{ hours: VisitorOverview['hours'] }>()
const weekdays = ['一','二','三','四','五','六','日']
const cells = computed(() => {
  const grid = Array.from({ length: 7 }, () => Array<number>(24).fill(0))
  for (const point of props.hours) grid[point.weekday][point.hour] = point.views
  return grid
})
const peak = computed(() => Math.max(1, ...props.hours.map(row => row.views)))
</script>
<template>
  <section class="v-panel">
    <div class="v-heading"><h2>访问时段</h2><small>北京时间 · 浏览量</small></div>
    <div class="heat">
      <div v-for="(row,i) in cells" :key="i" class="heat-row">
        <small>周{{ weekdays[i] }}</small>
        <span v-for="(count,h) in row" :key="h" :title="'周'+weekdays[i]+' '+h+' 时 · '+count+' 次浏览'"
          :style="{ backgroundColor: count ? 'rgba(40,111,77,'+(.20+.8*count/peak)+')' : undefined }"/>
      </div>
      <div class="heat-row"><small v-for="n in 6" :key="n" :style="{gridColumn: 2+(n-1)*4+' / span 4'}">{{ ((n-1)*4).toString().padStart(2,'0') }}:00</small></div>
    </div>
  </section>
</template>
<style scoped>
.heat { display:grid;gap:4px;margin-top:22px }
.heat-row { display:grid;grid-template-columns:32px repeat(24,minmax(0,1fr));gap:clamp(2px,.35vw,6px);align-items:center }
.heat-row span { background:#eef2ec;height:20px;border-radius:3px }
.heat-row small { font-size:11px }
@media(max-width:500px){ .heat-row {grid-template-columns:26px repeat(24,minmax(0,1fr))} .heat-row small{ font-size:10px } }
</style>
