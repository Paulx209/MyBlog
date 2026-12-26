<script setup lang="ts">
import { computed, onMounted, onUnmounted, ref } from 'vue'
import { ArrowLeft } from '@lucide/vue'
import { api } from '@/services/api'
import { deskLayers, recentDesk } from '@/services/desk'
import ActivityIcon from './ActivityIcon.vue'
import NowDesk from './NowDesk.vue'

defineEmits<{ close: [] }>()
const back = ref<HTMLButtonElement>()
const desk = ref<ReturnType<typeof recentDesk>>()
const unavailable = ref(false)
const heading = computed(() => unavailable.value ? '暂时无法获取活动' : !desk.value ? '正在连接…'
  : !desk.value.online ? '暂时离线' : desk.value.items.length ? '近 5 分钟' : '暂无公开活动')
const controller = new AbortController()
let timer: number
let pending = false
async function refresh() {
  if (pending || document.hidden || controller.signal.aborted) return
  clearTimeout(timer)
  pending = true
  try {
    const { data, now } = await api.publicDesk(controller.signal)
    desk.value = recentDesk(data, now)
    unavailable.value = false
  } catch {
    desk.value = undefined
    unavailable.value = true
  } finally {
    pending = false
    if (!controller.signal.aborted) timer = window.setTimeout(refresh, 5000)
  }
}
onMounted(() => {
  back.value?.focus({ preventScroll: true })
  document.addEventListener('visibilitychange', refresh)
  void refresh()
})
onUnmounted(() => {
  controller.abort()
  clearTimeout(timer)
  document.removeEventListener('visibilitychange', refresh)
})
</script>

<template>
  <section class="card-desk" aria-label="最近活动">
    <NowDesk :online="desk?.online" :layers="desk?.layers ?? deskLayers([])" :unavailable="unavailable" />
    <strong role="status">{{ heading }}<span v-if="desk && desk.items.length > 3"> · {{ desk.items.length }} 项</span></strong>
    <ul v-if="desk?.items.length" tabindex="0" aria-label="应用和最近活跃时间">
      <li v-for="item in desk.items" :key="item.type">
        <ActivityIcon :activity="item" />
        <span>{{ item.label }}</span>
        <time :datetime="item.lastActiveAt">{{ item.time }}</time>
      </li>
    </ul>
    <button ref="back" type="button" @click="$emit('close')">
      <ArrowLeft :size="15" aria-hidden="true" />返回名片
    </button>
  </section>
</template>

<style scoped>
.card-desk {
  --accent: var(--public-accent-strong);
  --muted-ink: var(--quiet);
  position: absolute;
  inset: 0;
  display: flex;
  flex-direction: column;
  align-items: center;
  justify-content: center;
  gap: 8px;
  color: var(--public-text);
  font-size: 14px;
}
.card-desk .desk { width: min(190px, 66%); flex: none; max-height: 32%; }
.card-desk strong { font-size: 13px; color: var(--ink); }
.card-desk ul {
  margin: 0;
  padding: 0 6px;
  width: min(100%, 315px);
  min-height: 0;
  overflow-y: auto;
  overscroll-behavior: contain;
  scrollbar-width: thin;
}
.card-desk li {
  display: grid;
  align-items: center;
  grid-template-columns: 20px minmax(0, 1fr) auto;
  gap: 10px;
  min-height: 34px;
  padding: 4px 0;
  overflow-wrap: anywhere;
}
.card-desk .activity-icon { font-size: 19px; }
.card-desk time { font: 13px Consolas, monospace; color: var(--quiet); }
.card-desk button {
  display: flex;
  align-items: center;
  gap: 6px;
  min-height: 36px;
  padding: 0 12px;
  font-size: 13px;
  color: var(--ink);
  cursor: pointer;
}
.card-desk button:hover { background: var(--wash); border-radius: 18px; }
:global(html[data-public-theme="dark"] .card-desk) { --mono-icon-filter: invert(1); }
</style>
