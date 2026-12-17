<script setup lang="ts">
import { computed, onMounted, onUnmounted, ref, watch } from 'vue'
import { Cloud, CloudFog, CloudLightning, CloudRain, CloudSnow, Moon, Sun } from '@lucide/vue'
import { api } from '@/services/api'
import { cardSky, weatherLabel } from '@/services/authorCard'

const emit = defineEmits<{ skyChange: [sky: ReturnType<typeof cardSky>] }>()
const props = defineProps<{ beijing: boolean }>()
const now = ref(new Date())
const local = ref(false)
const weather = ref<Awaited<ReturnType<typeof api.beijingWeather>>>(null)
// The landscape always follows Beijing, even when the visitor switches clock zones.
watch([() => now.value.getUTCHours(), weather], () => {
  emit('skyChange', cardSky(now.value, weather.value))
})
const forecast = computed(() => weather.value && weatherLabel(weather.value.code))
const format = computed(() => new Intl.DateTimeFormat('zh-CN', {
  hour: '2-digit', minute: '2-digit', second: '2-digit', hour12: false,
  timeZone: local.value ? undefined : 'Asia/Shanghai',
}))
const time = computed(() => format.value.format(now.value))
const icon = computed(() => {
  if (!local.value && forecast.value) {
    if (forecast.value === '雷雨') return CloudLightning
    if (forecast.value.includes('雪')) return CloudSnow
    if (forecast.value.includes('雨')) return CloudRain
    if (forecast.value === '雾') return CloudFog
    if (forecast.value !== '晴') return Cloud
    return weather.value?.day ? Sun : Moon
  }
  const hour = Number(time.value.slice(0, 2))
  return hour >= 6 && hour < 18 ? Sun : Moon
})
const controller = new AbortController()
async function updateWeather() {
  if (props.beijing) weather.value = await api.beijingWeather(controller.signal).catch(() => null)
}
let tick: number
let refresh: number
onMounted(() => {
  void updateWeather()
  tick = window.setInterval(() => { now.value = new Date() }, 1000)
  refresh = window.setInterval(updateWeather, 900000)
})
onUnmounted(() => {
  controller.abort()
  clearInterval(tick)
  clearInterval(refresh)
})
</script>

<template>
  <div class="card-clock">
    <button type="button" :title="local ? '切换为北京时间' : '切换为你的当地时间'" @click="local = !local">
      <component :is="icon" :size="17" aria-hidden="true" />
      <span>{{ local ? '当地时间' : '北京' }}</span>
      <time>{{ time }}</time>
    </button>
    <a v-if="!local && beijing && weather" href="https://open-meteo.com/" target="_blank" rel="noreferrer" title="天气数据来自 Open-Meteo">
      {{ weather.degrees }}°C {{ forecast }}
    </a>
  </div>
</template>
