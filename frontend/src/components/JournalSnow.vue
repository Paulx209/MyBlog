<script setup lang="ts">
import {onMounted, onBeforeUnmount, ref, watch} from 'vue'
const key = 'journalSnow'
const reduced = matchMedia('(prefers-reduced-motion: reduce)')

function preference() {
  if (reduced.matches) return false
  try { return localStorage.getItem(key) !== 'off' } catch { return true }
}

// Stagger the starting positions. CSS animates only transforms, without a
// full-screen canvas or a timer running in the background.
function flakes(count: number) {
  const batch = document.createDocumentFragment()
  for (let i = 0; i < count; i++) {
    const flake = document.createElement('i')
    const depth = Math.random()
    const seconds = innerHeight / (23 + 32 * depth)
    const x = (i + Math.random()) / count
    const size = 1 + depth * 1.65
    if (i % 11 === 3) {
      flake.innerHTML = '<svg><use href="#snowflake"/></svg>'
      flake.style.width = (size + 5) + 'px'
    } else {
      flake.style.width = size + 'px'
    }
    flake.style.left = x * 100 + '%'
    flake.style.opacity = String((.24 + .42 * depth) * (.62 + .38 * Math.abs(2 * x - 1)))
    flake.style.setProperty('--breeze', (Math.random() - .5) * 86 + 'px')
    flake.style.animationDuration = seconds + 's'
    flake.style.animationDelay = -Math.random() * seconds + 's'
    batch.append(flake)
  }
  return batch
}


const sky = ref<HTMLElement>()
const enabled = ref(preference())
function fitSnow() {
  if (!sky.value) return
  if (!enabled.value) { sky.value.replaceChildren(); return }
  const count = Math.min(110, Math.max(22, Math.round(innerWidth * innerHeight / 15600)))
  if (Math.abs(count - sky.value.childElementCount) > count * .25) sky.value.replaceChildren(flakes(count))
}
function toggle() {
  enabled.value = !enabled.value
  try { localStorage.setItem(key, enabled.value ? 'on' : 'off') } catch {}
}
const abort = new AbortController()
watch(enabled, fitSnow)
onMounted(() => {
  const options = {signal:abort.signal}
  const sync = () => {enabled.value = preference()}
  window.addEventListener('resize',fitSnow,options)
  document.addEventListener('visibilitychange',() => sky.value?.classList.toggle('paused',document.hidden),options)
  reduced.addEventListener('change',sync,options)
  window.addEventListener('storage', event => {if (!event.key || event.key === key) sync()},options)
  fitSnow()
})
onBeforeUnmount(() => abort.abort())
</script>

<template>
  <div class="snowfall" aria-hidden="true" ref="sky"></div>
  <button class="snow-toggle" type="button" :aria-pressed="enabled" :aria-label="enabled ? '停止飘雪' : '瑞雪纷飞'" @click="toggle">
    <svg aria-hidden="true"><use href="#snowflake"/></svg><span>{{ enabled ? '停止飘雪' : '瑞雪纷飞' }}</span>
  </button>
</template>
