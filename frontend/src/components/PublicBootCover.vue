<script setup lang="ts">
import { ArrowDown } from '@lucide/vue'
import { computed, onBeforeUnmount, onMounted, ref } from 'vue'

import DotSignature from '@/components/DotSignature.vue'
import { activityName } from '@/services/authorCard'
import type { PublicThemeMode } from '@/composables/usePublicTheme'
import type { PresenceStatusResponse } from '@/services/api'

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
  observer = new IntersectionObserver(([entry]) => {
    visible = entry.intersectionRatio >= .01
    sync()
  }, { threshold: .01 })
  if (cover.value) observer.observe(cover.value)
  document.addEventListener('visibilitychange', sync)
})
onBeforeUnmount(() => {
  clearInterval(timer)
  observer.disconnect()
  document.removeEventListener('visibilitychange', sync)
})
</script>

<template>
  <section
    class="public-shell public-boot-cover"
    ref="cover"
    aria-labelledby="public-boot-title"
  >
    <img v-if="texture" :key="texture" class="boot-texture" decoding="async" fetchpriority="low" :src="texture" alt="" @error="($event.target as HTMLImageElement).hidden = true" />
    <DotSignature :theme="theme" :accent="accent" />
    <div class="public-boot-stage">
      <h1 id="public-boot-title">{{ siteName }}</h1>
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
