<script setup lang="ts">
import { computed } from 'vue'
import { Bot, CodeXml, Disc3, Globe, MessageCircle, Monitor, Send, Wifi, WifiOff } from '@lucide/vue'
import type { PresenceStatusResponse } from '@/services/api'
import { activityName, durationText } from '@/services/authorCard'

const props = defineProps<{ status: PresenceStatusResponse | null, error: string }>()
const current = computed(() => props.status?.activities.find(item => !item.music))
const song = computed(() => props.status?.activities.find(item => item.music))
const musicUrl = computed(() => 'https://music.163.com/#/search/m/?s=' + encodeURIComponent(song.value?.detail || ''))
const artist = computed(() => song.value?.detail?.split(' - ').slice(1).join(' - '))
const online = computed(() => props.status?.online)
const state = computed(() => props.error ? '未知' : !props.status ? '连接中' : online.value ? '在线' : '离线')
const app = computed(() => current.value?.type || '')
const ide: Record<string, string> = { IDEA: 'IJ', WEBSTORM: 'WS', PYCHARM: 'PC' }
const icons: Record<string, typeof Monitor> = {
  CODEX: Bot, CHATGPT: Bot, BROWSER: Globe, EDGE: Globe, WECHAT: MessageCircle, FEISHU: Send, CURSOR: CodeXml,
}
const seen = computed(() => {
  const value = props.status?.lastSeenAt
  if (!value) return ''
  const date = new Date(/(?:Z|[+-]\d\d:\d\d)$/.test(value) ? value : value + '+08:00')
  if (!Number.isFinite(date.getTime())) return ''
  const gap = Math.max(0, Math.floor((Date.now() - date.getTime()) / 60000))
  if (gap < 1) return '刚刚活跃'
  if (gap < 60) return gap + ' 分钟前活跃'
  if (gap < 1440) return Math.floor(gap / 60) + ' 小时前活跃'
  return value.slice(5, 10).replace('-', '/') + ' 活跃'
})
const duration = computed(() => {
  if (!online.value) return seen.value
  return durationText(current.value?.durationMinutes) || props.status?.lastSeenAt?.slice(11, 16) || ''
})
</script>

<template>
  <aside v-if="current || !song" class="card-activity" aria-label="作者状态" aria-live="polite">
    <div class="card-signal" :class="{ 'is-online': online }">
      <Wifi v-if="online" :size="17" aria-hidden="true" />
      <WifiOff v-else :size="17" aria-hidden="true" />
      {{ state }}
    </div>
    <div v-if="error || !status || !current" class="card-now">
      {{ error || (!status ? '正在获取作者状态' : online ? '暂未公开当前活动' : '最近没有公开活动') }}
    </div>
    <div v-else class="card-now">
      <svg v-if="['WINDOWS_TERMINAL', 'POWERSHELL', 'CMD', 'TERMINAL'].includes(app)" width="22" height="20" viewBox="0 0 24 22" aria-hidden="true">
        <rect x="1" y="1" width="22" height="20" rx="3.5" :fill="app === 'POWERSHELL' ? '#2767b3' : '#303740'" />
        <path d="M5.5 6.5 10 11l-4.5 4.5M12 15.5h6" stroke="white" stroke-width="1.9" fill="none" />
      </svg>
      <span v-else-if="ide[app]" class="card-ide" :class="app" aria-hidden="true">{{ ide[app] }}</span>
      <svg v-else-if="app === 'VSCODE'" width="22" height="22" viewBox="0 0 24 24" aria-hidden="true">
        <path d="M17 1 23 4V20L17 23 6 14 2 17 0 15 4 12 0 9 2 7 6 10ZM17 7 10 12 17 17Z" fill="#2297e5" fill-rule="evenodd" />
      </svg>
      <span v-else-if="app === 'CHROME'" class="card-chrome" aria-hidden="true"></span>
      <component v-else :is="icons[app] || Monitor" :size="19" aria-hidden="true" />
      <span>{{ online ? '正在使用' : '最近使用' }} <strong>{{ activityName(current) }}</strong></span>
    </div>
    <small v-if="duration && !error">{{ duration }}</small>
  </aside>
  <a v-if="song" class="card-record" :class="{ solo: !current }" :href="musicUrl" target="_blank" rel="noreferrer"
    title="在网易云音乐中搜索">
    <img v-if="song.artwork" :src="'data:image/jpeg;base64,' + song.artwork" alt="" width="44" height="44" />
    <Disc3 v-else :size="38" aria-hidden="true" />
    <span>
      <small><b v-if="!current" :class="{ 'is-live': online }">{{ state }} · </b>{{ online ? '正在听' : '最近听过' }}{{ artist ? ' · ' + artist : '' }}</small>
      <strong>{{ song.detail?.split(' - ')[0] || '音乐' }}</strong>
    </span>
    <span v-if="online" class="card-wave" aria-hidden="true"><i v-for="i in 5" :key="i"></i></span>
    <small v-else>{{ seen }}</small>
  </a>
</template>
