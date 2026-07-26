<script setup lang="ts">
import { ArrowDown } from '@lucide/vue'
import { computed, onBeforeUnmount, onMounted, ref, watch } from 'vue'

import FogBrandMark from '@/components/FogBrandMark.vue'
import type { PublicThemeMode } from '@/composables/usePublicTheme'
import type { PresenceStatusResponse } from '@/services/api'

const props = defineProps<{
  siteName: string
  theme: PublicThemeMode
  backgroundImageUrl?: string | null
  presence: PresenceStatusResponse | null
  presenceUnavailable: boolean
  entered: boolean
}>()

const emit = defineEmits<{
  enter: []
}>()

const backgroundFailed = ref(false)
const backgroundLoaded = ref(false)
const revealed = ref(false)
let revealFrame = 0
const backgroundImageSrc = computed(() => {
  const value = props.backgroundImageUrl?.trim() || ''
  return value && !backgroundFailed.value ? value : ''
})
const activity = computed(() => props.presence?.activities[0] || null)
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

  const current = activity.value
  if (!current) {
    return props.presence.online ? '在线，暂未公开当前活动' : '最近没有公开活动'
  }
  if (current.music) {
    const listeningTarget = current.detail || '音乐'
    return props.presence.online ? `正在听 ${listeningTarget}` : `最近听过 ${listeningTarget}`
  }
  const applicationName = current.label.replace(/^(?:作者)?正在使用[\s：]*/, '').trim()
  if (!applicationName) {
    return props.presence.online ? '正在处理手头的事情' : '最近处理过一些事情'
  }
  return props.presence.online ? `正在使用 ${applicationName}` : `最近使用 ${applicationName}`
})
const statusTime = computed(() => {
  const value = props.presence?.online ? props.presence.lastSeenAt : null
  if (!value) {
    return ''
  }
  const timestamp = Date.parse(value)
  if (Number.isNaN(timestamp)) {
    return ''
  }
  return new Intl.DateTimeFormat('zh-CN', {
    hour: '2-digit',
    minute: '2-digit',
    hour12: false,
  }).format(new Date(timestamp))
})

function handleBackgroundError() {
  backgroundLoaded.value = false
  backgroundFailed.value = true
}

watch(() => props.backgroundImageUrl, () => {
  backgroundFailed.value = false
  backgroundLoaded.value = false
})

onMounted(() => {
  revealFrame = window.requestAnimationFrame(() => {
    revealed.value = true
  })
})

onBeforeUnmount(() => {
  if (revealFrame) {
    window.cancelAnimationFrame(revealFrame)
  }
})
</script>

<template>
  <section
    class="public-shell public-boot-cover"
    :class="{ 'is-entered': entered, 'is-revealed': revealed }"
    aria-labelledby="public-boot-title"
  >
    <img
      v-if="backgroundImageSrc"
      class="public-boot-image"
      :class="{ 'is-loaded': backgroundLoaded }"
      :src="backgroundImageSrc"
      alt=""
      aria-hidden="true"
      width="1774"
      height="887"
      decoding="async"
      fetchpriority="auto"
      @load="backgroundLoaded = true"
      @error="handleBackgroundError"
    />
    <div v-if="backgroundImageSrc" class="public-boot-image-shade" aria-hidden="true"></div>

    <div class="public-boot-stage">
      <FogBrandMark
        id="public-boot-title"
        :label="siteName"
        :theme="theme"
        context="boot"
      />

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
        <span class="public-boot-status-separator" aria-hidden="true">·</span>
        <strong>{{ statusText }}</strong>
        <time v-if="statusTime && presence?.lastSeenAt" :datetime="presence.lastSeenAt">· {{ statusTime }}</time>
      </div>
    </div>

    <button class="public-boot-enter" type="button" @click="emit('enter')">
      <span>进入首页</span>
      <ArrowDown :size="17" aria-hidden="true" />
    </button>
  </section>
</template>
