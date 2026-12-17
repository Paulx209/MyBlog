<script setup lang="ts">
import type { Sticker } from '@/services/keepsakes'

defineProps<{ id: Sticker }>()
</script>

<template>
  <svg aria-hidden="true" viewBox="0 0 64 64" stroke="#342c33" stroke-width="2.4" stroke-linejoin="round" stroke-linecap="round">
    <g v-if="id === 'hello'">
      <path fill="#da7045" d="M15 31h34v22H15z"/>
      <path stroke="#ffe3a6" d="M21 40v11m7-11v11m8-11v11m7-11v11"/>
      <path fill="#39737c" stroke="#ffecb5" d="M32 9Q26 16 16 19Q32 24 48 19Q38 16 32 9ZM32 21Q25 27 13 29Q32 34 51 29Q39 27 32 21ZM32 31Q24 36 9 39Q32 44 55 39Q40 36 32 31Z"/>
      <path stroke="#ffecb5" d="M32 6v4M10 53h44"/>
    </g>
    <g v-else-if="id === 'night'">
      <path fill="#ffe2a6" d="M46 8a13 13 0 1 0 10 19A15 15 0 0 1 46 8Z"/>
      <path fill="#f9bf7c" d="M10 38 12 18 24 28Q32 26 39 29L51 20 53 41C53 60 10 59 10 38Z"/>
      <path fill="none" d="M19 39q3 4 7 0m11 0q3 4 7 0M30 44l2 1 2-1M5 41l10 2M6 48l9-2m33-3 10-2m-10 5 10 2"/>
    </g>
    <g v-else-if="id === 'dawn' || id === 'dusk'">
      <circle cx="32" :cy="id === 'dawn' ? 28 : 36" r="16" :fill="id === 'dawn' ? '#ffdf75' : '#ff9666'"/>
      <path stroke="#ffeab4" d="M32 5v5M11 12l4 4m34 0 4-4M5 31h5m44 0h5"/>
      <path fill="#6cb097" d="M4 45 20 30l10 10 10-6 19 11-9 9H16Z"/>
      <path stroke="#ffebbc" d="M22 45h19m-15 5h11"/>
    </g>
    <g v-else-if="id === 'music'">
      <circle cx="32" cy="32" r="24" fill="#30303a" stroke="#feebba"/>
      <circle cx="32" cy="32" r="12" fill="#ed795d"/>
      <circle cx="32" cy="32" r="3" fill="#fef6c0"/>
      <path stroke="#e9d5b8" fill="none" d="M14 30q2-12 14-15m22 19q-2 12-14 15"/>
    </g>
    <g v-else-if="id === 'code'">
      <rect x="8" y="12" width="48" height="39" rx="6" fill="#273845"/>
      <path fill="#ffcd75" d="M8 23v-5q0-6 6-6h36q6 0 6 6v5Z"/>
      <path d="M14 18h1m4 0h1m4 0h1"/>
      <path stroke="#a8e9bf" fill="none" d="m25 31-7 6 7 6m14-12 7 6-7 6m-9 1 4-14"/>
    </g>
    <g v-else-if="id === 'read'">
      <path fill="#ffe3ba" d="M6 15q12-3 26 5 14-8 26-5v33q-15-3-26 5-11-8-26-5Z"/>
      <path fill="none" d="M32 20v33M13 25l12 2m-12 6 12 2m-12 6 12 2"/>
      <path fill="#eb7746" d="M41 16v21l5-5 4 4V14Z"/>
    </g>
    <g v-else>
      <path fill="#ffdda4" d="M7 17h50v34H7Z"/>
      <path fill="#faad79" d="M7 17l25 21 25-21Z"/>
      <path fill="#e86564" d="M32 42Q15 28 26 26q4-1 6 3 2-4 6-3 11 2-6 16Z"/>
    </g>
  </svg>
</template>
