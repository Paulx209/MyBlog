<script setup lang="ts">
import { computed } from 'vue'
import type { VisitorBucket } from '@/services/api'

const props = defineProps<{ regions: VisitorBucket[] }>()
// A schematic grid, not administrative boundaries.
const layout = [
  '· · · · · · · · · 黑龙江',
  '· · · · · · · · · 吉林',
  '新疆 · · 甘肃 · 内蒙古 · 北京 · 辽宁',
  '· 青海 · 宁夏 陕西 山西 河北 天津 山东 ·',
  '西藏 · 四川 · · 河南 · 安徽 江苏 ·',
  '· · · 重庆 湖北 · 江西 浙江 上海 ·',
  '· 云南 贵州 · 湖南 · 福建 · · ·',
  '· · · 广西 · 广东 · · 台湾 ·',
  '· · · · 海南 澳门 香港 · · ·',
]
const cells = computed(() => layout.flatMap((row,y) => row.split(' ').map((name,x) => {
  const count = props.regions.find(r => r.name.startsWith(name))?.count ?? 0
  return { name, x, y, count }
})).filter(c => c.name !== '·'))
const peak = computed(() => Math.max(1,...cells.value.map(c=>c.count)))
</script>
<template>
  <section class="v-panel">
    <div class="v-heading"><h2>国内来访</h2><small>地区方格示意 · 来访次数</small></div>
    <div class="tiles">
      <span v-for="c in cells" :key="c.name" :title="c.name+' · '+c.count+' 次来访'"
        :style="{gridColumn:c.x+1,gridRow:c.y+1,backgroundColor:c.count?'rgba(41,112,76,'+(.18+.82*c.count/peak)+')':'',
          color: c.count/peak>.47?'white':''}">
        {{ c.name }}<b v-if="c.count">{{ c.count }}</b>
      </span>
    </div>
    <p v-if="!cells.some(c=>c.count)">所选日期还没有可定位到省份的来访</p>
  </section>
</template>
<style scoped>
.tiles {display:grid;grid-template-columns:repeat(10,minmax(0,1fr));gap:3px;max-width:560px;margin:12px auto;font-size:11px}
.tiles span {display:grid;place-content:center;text-align:center;min-height:37px;border-radius:6px;background:#eff3ef;color:#48614f}
p { text-align:center;font-size:12px;color:var(--v-muted) }
@media(max-width:540px){.tiles{gap:2px;font-size:10px}.tiles span{line-height:1.2;border-radius:4px}}
</style>
