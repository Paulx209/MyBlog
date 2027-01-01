<script setup lang="ts">
import type { VisitorBucket } from '@/services/api'
import { pageLabel } from '@/services/visitorAnalytics'
defineProps<{ title: string, items: VisitorBucket[], limit?: number }>()
</script>
<template>
  <section class="v-panel">
    <div class="v-heading"><h2>{{ title }}</h2><small>次数</small></div>
    <ol v-if="items.length">
      <li v-for="b in items.slice(0,limit || 8)" :key="b.name">
        <span :title="b.name">{{ pageLabel(b.name) }}</span>
        <strong>{{ b.count.toLocaleString() }}</strong>
        <div><i :style="{ width: b.count / items[0].count * 100 + '%' }"/></div>
      </li>
    </ol>
    <p class="v-empty" v-else>暂无记录</p>
  </section>
</template>
<style scoped>
ol { list-style:none; padding:0; margin:20px 0 0; display:grid; gap:16px }
li { display:grid; grid-template-columns:minmax(0,1fr) auto; gap:7px 12px; font-size:13px }
span { overflow:hidden;text-overflow:ellipsis;white-space:nowrap }
div:has(> i) { grid-column:1/-1;height:5px;border-radius:6px;background:#edf1ed }
i { display:block;height:100%;border-radius:inherit;background:#76a48b }
li:first-child i { background:var(--v-green) }
</style>
