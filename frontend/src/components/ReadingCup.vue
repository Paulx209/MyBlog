<script setup lang="ts">
import { computed, useId } from 'vue'

type ReadingCupSize = 'compact' | 'rail'

const props = withDefaults(defineProps<{
  progress: number
  size?: ReadingCupSize
  pouring?: boolean
  showValue?: boolean
}>(), {
  size: 'compact',
  pouring: false,
  showValue: false,
})

const componentId = useId().replace(/:/g, '')
const clipId = `reading-cup-clip-${componentId}`
const normalizedProgress = computed(() => {
  if (!Number.isFinite(props.progress)) {
    return 0
  }
  return Math.min(100, Math.max(0, Math.round(props.progress)))
})
const waterTransform = computed(() => `translateY(${100 - normalizedProgress.value}%)`)
const progressLabel = computed(() => (
  normalizedProgress.value >= 95
    ? '文章已读完，阅读杯已满'
    : `文章阅读进度 ${normalizedProgress.value}%`
))
</script>

<template>
  <span
    class="reading-cup"
    :class="[
      `reading-cup--${size}`,
      {
        'is-pouring': pouring,
        'is-full': normalizedProgress >= 95,
        'is-empty': normalizedProgress === 0,
      },
    ]"
    role="progressbar"
    aria-label="文章阅读进度"
    aria-valuemin="0"
    aria-valuemax="100"
    :aria-valuenow="normalizedProgress"
    :aria-valuetext="progressLabel"
    :title="progressLabel"
  >
    <svg class="reading-cup-art" viewBox="0 0 100 128" aria-hidden="true">
      <defs>
        <clipPath :id="clipId">
          <path d="M24 35 H76 L70 105 Q69 113 60 113 H40 Q31 113 30 105 Z" />
        </clipPath>
      </defs>

      <path class="reading-cup-stream" d="M50 1 V34" pathLength="34" />
      <path class="reading-cup-glass" d="M21 31 H79 L73 106 Q72 118 60 118 H40 Q28 118 27 106 Z" />

      <g :clip-path="`url(#${clipId})`">
        <g class="reading-cup-water" :style="{ transform: waterTransform }">
          <rect class="reading-cup-water-body" x="20" y="36" width="60" height="82" />
          <path class="reading-cup-water-surface" d="M18 37 C27 31 35 43 44 37 S61 31 70 37 S87 43 92 36 V45 H18 Z" />
          <circle class="reading-cup-bubble bubble-one" cx="39" cy="72" r="2.4" />
          <circle class="reading-cup-bubble bubble-two" cx="59" cy="89" r="1.8" />
          <circle class="reading-cup-bubble bubble-three" cx="49" cy="103" r="1.4" />
        </g>
      </g>

      <path class="reading-cup-handle" d="M77 49 H84 Q94 49 94 61 Q94 78 75 80" />
      <path class="reading-cup-outline" d="M21 31 H79 L73 106 Q72 118 60 118 H40 Q28 118 27 106 Z" />
      <path class="reading-cup-rim" d="M20 31 Q50 25 80 31 Q50 37 20 31 Z" />
      <path class="reading-cup-complete" d="M76 25 Q83 17 90 21 Q88 29 79 31 Q81 25 87 22 Q82 23 76 25 Z" />
    </svg>
    <strong v-if="showValue" class="reading-cup-value">{{ normalizedProgress }}%</strong>
  </span>
</template>
