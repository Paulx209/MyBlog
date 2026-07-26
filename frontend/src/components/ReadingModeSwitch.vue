<script setup lang="ts">
import { CloudRain, SunMedium } from '@lucide/vue'

import { usePublicTheme } from '@/composables/usePublicTheme'
import { useReadingMode, type ReadingModeId } from '@/composables/useReadingMode'

withDefaults(defineProps<{
  compact?: boolean
}>(), {
  compact: false,
})

const { readingMode, readingModeOptions, setReadingMode } = useReadingMode()
const { setThemeMode } = usePublicTheme()

function chooseMode(mode: ReadingModeId) {
  setReadingMode(mode)
  if (mode === 'rain-night') {
    setThemeMode('dark')
  }
}
</script>

<template>
  <div class="reading-mode-control" :class="{ 'reading-mode-control--compact': compact }">
    <span class="reading-mode-label">阅读模式</span>
    <div class="reading-mode-switch" role="group" aria-label="阅读模式">
      <button
        v-for="mode in readingModeOptions"
        :key="mode.id"
        type="button"
        :class="{ active: readingMode === mode.id }"
        :aria-pressed="readingMode === mode.id"
        :title="mode.description"
        @click="chooseMode(mode.id)"
      >
        <CloudRain v-if="mode.id === 'rain-night'" :size="14" aria-hidden="true" />
        <SunMedium v-else :size="14" aria-hidden="true" />
        <span>{{ mode.label }}</span>
      </button>
    </div>
  </div>
</template>
