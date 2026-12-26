<script setup lang="ts">
import { computed } from 'vue'
import type { deskLayers } from '@/services/desk'

const props = defineProps<{
  online: boolean | undefined
  layers: ReturnType<typeof deskLayers>
  unavailable: boolean
}>()

const screen = computed(() => {
  if (props.unavailable) return 'error'
  if (props.online === undefined) return 'loading'
  if (!props.online) return 'sleep'
  return 'awake'
})
</script>

<template>
  <svg class="desk" viewBox="0 0 112 62" aria-hidden="true" shape-rendering="crispEdges" fill="#373d32">
    <path fill="var(--ink)" opacity=".11"
      d="M8 49h94v2h-7v2H83v3h8v2H77v2H32v-2h-6v-2h9v-3H16v-2H8zM3 50h3v1H3zm102 0h4v1h-4z" />

    <!-- Terracotta pot and leaves -->
    <path d="M19 36v-4h-5v-2h-3v-3H9v-6h5v1h3v2h2v-6h2v-3h4v2h1v8h-2v3h-2v3h2v-3h3v-2h6v5h-2v2h-3v2h-6v2z" />
    <path fill="#648151" d="M20 30h-5v-2h-3v-2h-1v-3h3v1h3v2h2v2h1zm1-4v-7h1v-2h2v7h-2v2zm3 7v-2h2v-2h2v-1h3v2h-2v2h-2v1z" />
    <path fill="#b0c37a" d="M11 23h3v1h2v1h-3v-1h-2zm10-4h1v-2h2v2h-1v3h-2zm5 10h2v-1h3v1h-3v1h-2z" />
    <path d="M12 36h17v5h-2v6h-1v3H15v-3h-1v-6h-2z" />
    <path fill="#bb7454" d="M13 37h15v3H13zm3 4h10v5h-1v3h-8v-3h-1z" />
    <path fill="#f2b87d" d="M13 37h11v2H13zm3 5h6v6h-5v-2h-1z" />

    <!-- Case, inset display and drive -->
    <path d="M36 4h39v1h2v2h1v39h-2v2h-2v3H37v-3h-2v-2h-1V6h2z" />
    <path fill="#a69c84" d="M36 6h39v1h1v38h-2v1H36zm3 42h33v2H39z" />
    <path fill="#ece3c9" d="M36 6h36v1h1v36h-1v1H36z" />
    <path fill="#fff8e4" d="M36 6h36v2H38v35h-2z" />
    <path fill="#bcb39a" d="M40 10h29v1h1v1h1v20h-1v2H39v-2h-1V12h2z" />
    <path fill="#fff8e4" d="M40 33h29v-1h1V13h1v20h-1v2H40z" />
    <path d="M42 12h25v1h2v18h-2v1H42v-1h-2V13h2z" />
    <path :fill="screen === 'awake' ? '#395244' : '#3f4943'" d="M43 14h22v1h2v14h-2v1H43v-1h-1V15h1z" />
    <path fill="#fff" opacity=".1" d="M43 15h7v1h-5v1h-1v4h-1z" />
    <path d="M55 38h15v2H55zm-15-1h5v4h-5z" />
    <path :fill="screen === 'awake' ? '#a8e696' : '#c59465'" d="M41 38h3v2h-3z" />
    <path fill="#8e856e" d="M75 14h1v8h-1zm0 10h1v8h-1zM41 48h1v2h-1zm2 0h1v2h-1zm2 0h1v2h-1z" />

    <g fill="#bef29f">
      <g v-if="screen === 'awake'">
        <g v-if="layers.coding" class="prompt" :transform="layers.browsing ? 'translate(44 19)' : 'translate(48 17)'">
          <path d="M0 0h2v2h2v2h2v2H4v2H2v2H0V7h2V6h1V4H2V3H0z" />
          <path class="cursor" d="M7 8h5v2H7z" />
        </g>
        <g v-if="layers.browsing" class="smile"
          :transform="layers.coding ? 'translate(55 16)' : 'translate(48 17) scale(1.25)'">
          <path d="M0 0h2v3H0zm7 0h2v3H7zM0 5h2v1h5V5h2v2H7v1H2V7H0z" />
        </g>
        <path v-if="!layers.coding && !layers.browsing && !layers.music" d="M49 20h2v4h-2zm9 0h2v4h-2z" />
        <path v-if="layers.music && !layers.coding && !layers.browsing" class="note"
          d="M51 18h5v-1h5v9h-1v1h-4v-3h1v-1h2v-3h-6v7h-1v1h-4v-3h1v-1h2z" />
      </g>
      <path v-else-if="screen === 'sleep'" fill="#a4b5a1"
        d="M47 22h5v2h-1v1h-1v1h2v1h-5v-2h1v-1h1v-1h-2zm8-5h7v2h-1v1h-1v1h-1v1h3v2h-7v-2h1v-1h1v-1h1v-1h-3z" />
      <path v-else-if="screen === 'error'" fill="#f6bd8b" d="M51 17h7v1h1v4h-2v1h-1v1h-3v-2h2v-1h2v-2h-5v2h-2v-3h1zm2 9h3v2h-3z" />
      <path v-else-if="screen === 'loading'" d="M48 22h3v2h-3zm5 0h3v2h-3zm5 0h3v2h-3z" />
    </g>
    <g v-if="screen === 'awake' && layers.music" class="melody" fill="var(--accent)">
      <path class="note" d="M86 11h2v1h2v1h2v2h-2v-1h-2v6h-1v1h-4v-3h1v-1h2z" />
      <path class="note" fill="#c37c48" d="M98 6h5V5h4v8h-1v1h-3v-3h2V8h-5v7h-1v1h-3v-3h2z" />
    </g>

    <!-- Keyboard, coiled mouse lead and mug -->
    <path d="M36 51h36v2h1v2h1v4H34v-4h1v-2h1z" />
    <path fill="#fff6dc" d="M37 52h34v2h1v2h-1v1H36v-2h1z" />
    <path fill="#988f79" d="M36 57h36v1H36zm3-2h5v1h-5zm7 0h16v1H46zm18 0h5v1h-5z" />
    <path stroke="#988f79" stroke-dasharray="2 1" d="M39 53.5h30" />
    <path d="M76 45h6v1h1v3h-1v2h3v1h1v2h1v3H76v-3h1v-2h1v-1h3v-2h1v-2h-6z" />
    <path fill="#eee3c7" d="M79 52h2v2h1v-2h2v2h1v2h-7v-2h1z" />
    <path fill-rule="evenodd" d="M86 38h13v2h4v1h1v5h-1v1h-5v2h-1v1h-9v-1h-1v-2h-1zm13 4v3h3v-3z" />
    <path fill="#b66548" d="M87 39h11v7h-1v2h-1v1h-7v-1h-1v-2h-1z" />
    <path fill="#ea9469" d="M87 39h11v1H87zm1 2h6v7h-5v-2h-1z" />
    <path fill="#ffd5a1" d="M89 41h1v4h-1z" />
    <path v-if="screen === 'awake'" class="steam" fill="var(--muted-ink)" opacity=".55"
      d="M89 35v-3h-1v-3h1v-2h1v3h-1v1h2v4zm6-1v-4h-1v-4h1v-2h1v3h-1v2h2v5z" />
  </svg>
</template>

<style scoped>
.desk {
  display: block;
  width: min(336px, 76vw);
  height: auto;
}
@media (prefers-reduced-motion: no-preference) {
  .note { animation: bounce 1.35s steps(3, end) infinite; }
  .note:nth-child(2) { animation-delay: -.68s; }
  .cursor { animation: blink 1.4s steps(2, jump-none) infinite; }
  .steam { animation: drift 3.6s ease-in-out infinite; }
}
@keyframes bounce {
  50% { transform: translateY(-3px); }
}
@keyframes blink {
  to { opacity: .18; }
}
@keyframes drift {
  50% { transform: translateY(-2px); opacity: .28; }
}
</style>
