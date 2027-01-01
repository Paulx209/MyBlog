<script setup lang="ts">
import { ref } from 'vue'
import { analyticsEnabled, browserOptOut, setAnalytics } from '@/services/visitTracking'

const enabled = ref(analyticsEnabled())
const locked = browserOptOut()
function toggle() {
  setAnalytics(!enabled.value)
  enabled.value = analyticsEnabled()
}
</script>

<template>
  <details class="visit-privacy">
    <summary>访问统计说明</summary>
    <p>本站用随机浏览器编号统计访问。管理者可查看访问时间、IP 和大致地区、设备和浏览器、本站浏览路径、来源与外链域名、页面停留和滚动进度。明细默认保留 90 天。</p>
    <p v-if="locked">已遵循浏览器的隐私偏好，访客分析已关闭。</p>
    <button v-else type="button" @click="toggle">{{ enabled ? '关闭此浏览器的访客分析' : '开启此浏览器的访客分析' }}</button>
  </details>
</template>

<style scoped>
.visit-privacy { padding: 14px 20px; font-size: 12px; color: #647362; text-align: center; }
summary { cursor: pointer; display: inline-block; }
p { max-width: 34em; margin: 10px auto; text-align: left; line-height: 1.8; }
button { cursor: pointer; color: inherit; text-decoration: underline; background: none; border: 0; font: inherit; }
:global(html[data-public-theme="dark"] .visit-privacy) { color: #b4bfb0; background: #192019; }
</style>
