<script setup lang="ts">
import { ArrowDown } from '@lucide/vue'
import { computed, onBeforeUnmount, onMounted, ref, shallowRef } from 'vue'

import DotSignature from '@/components/DotSignature.vue'
import type BootNotes from './BootNotes.vue'
import { activityName } from '@/services/authorCard'
import { NOTE_WINDOW_SIZE } from '@/services/shortNotes'
import type { PublicThemeMode } from '@/composables/usePublicTheme'
import { api, type PresenceStatusResponse, type ShortNoteResponse } from '@/services/api'

const props = defineProps<{
  siteName: string
  theme: PublicThemeMode
  accent: string
  presence: PresenceStatusResponse | null
  presenceUnavailable: boolean
  texture?: string | null
}>()

const emit = defineEmits<{
  enter: []
  refresh: []
}>()

const clock = new Intl.DateTimeFormat('zh-CN', { timeZone: 'Asia/Shanghai', hour: '2-digit', minute: '2-digit', hour12: false })
const time = ref(clock.format(new Date()))
const activity = computed(() => props.presence?.activities.find(item => !item.music))
const song = computed(() => props.presence?.online && props.presence.activities.find(item => item.music))
const presenceStateText = computed(() => {
  if (props.presenceUnavailable) {
    return '未知'
  }
  if (!props.presence) {
    return '连接中'
  }
  return props.presence.online ? '在线' : '离线'
})
const statusText = computed(() => {
  if (props.presenceUnavailable) {
    return '状态暂时不可用'
  }
  if (!props.presence) {
    return '正在连接作者状态'
  }

  if (!activity.value) {
    const recent = props.presence.activities.find(item => item.music)
    if (props.presence.online) return ''
    return recent ? '最近听过 ' + activityName(recent) : '最近没有公开活动'
  }
  return (props.presence.online ? '正在使用 ' : '最近使用 ') + activityName(activity.value)
})

const cover = ref<HTMLElement>()
const desktop = matchMedia('(min-width: 1024px) and (min-height: 540px)')
const wide = ref(desktop.matches)
const reader = shallowRef<{ component: typeof BootNotes, entries: ShortNoteResponse[] }>()
const loadingNotes = ref(wide.value)
let fallback: number
let requested = false
async function syncNotes() {
  wide.value = desktop.matches
  if (!wide.value || requested) return
  requested = true
  // Avoid flashing the old wordmark on a quick response, but keep it on slow connections.
  loadingNotes.value = true
  fallback = window.setTimeout(() => { loadingNotes.value = false }, 600)
  try {
    const [{ default: component }, page] = await Promise.all([import('./BootNotes.vue'), api.publicNotes()])
    if (page.items.length) reader.value = { component, entries: page.items.slice(0, NOTE_WINDOW_SIZE) }
  } catch {
    // The signature also serves as the cover when notes are unavailable.
  } finally {
    clearTimeout(fallback)
    loadingNotes.value = false
  }
}

let observer: IntersectionObserver
let timer: number
let visible = false
function sync() {
  clearInterval(timer)
  if (!visible || document.hidden) return
  time.value = clock.format(new Date())
  timer = window.setInterval(() => {
    time.value = clock.format(new Date())
    emit('refresh')
  }, 30000)
}
onMounted(() => {
  void syncNotes()
  desktop.addEventListener('change', syncNotes)
  observer = new IntersectionObserver(([entry]) => {
    visible = entry.intersectionRatio >= .01
    sync()
  }, { threshold: .01 })
  if (cover.value) observer.observe(cover.value)
  document.addEventListener('visibilitychange', sync)
})
onBeforeUnmount(() => {
  desktop.removeEventListener('change', syncNotes)
  clearTimeout(fallback)
  clearInterval(timer)
  observer.disconnect()
  document.removeEventListener('visibilitychange', sync)
})
</script>

<template>
  <section
    class="public-shell public-boot-cover"
    ref="cover"
    :class="{ 'boot-wide': wide, 'boot-reading': wide && reader }"
    :aria-label="wide ? 'etge 首页' : siteName"
  >
    <img v-if="texture" :key="texture" class="boot-texture" decoding="async" fetchpriority="low" :src="texture" alt="" @error="($event.target as HTMLImageElement).hidden = true" />
    <DotSignature :theme="theme" :accent="accent" :background-only="wide && (loadingNotes || !!reader)" />
    <component v-if="wide && reader" :is="reader.component" :entries="reader.entries" />
    <div class="public-boot-stage">
      <h1 v-if="!wide">{{ siteName }}</h1>
      <div
        class="public-boot-status"
        :class="{
          online: presence?.online,
          offline: presence ? !presence.online : false,
        }"
        aria-live="polite"
      >
        <span class="public-boot-status-dot" aria-hidden="true"></span>
        <span class="public-boot-presence-state">{{ presenceStateText }}</span>
        <strong v-if="statusText">{{ statusText }}</strong>
        <time>北京 {{ time }}</time>
      </div>
      <div v-if="song" class="boot-song">
        <span class="card-wave" aria-hidden="true"><i v-for="n in 5" :key="n"></i></span>
        {{ song.detail || '正在听音乐' }}
      </div>
    </div>
    <button class="public-boot-enter" type="button" @click="emit('enter')">
      <span>进入首页</span>
      <ArrowDown :size="17" aria-hidden="true" />
    </button>
  </section>
</template>
