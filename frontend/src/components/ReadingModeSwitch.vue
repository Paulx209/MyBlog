<script setup lang="ts">
import { computed } from 'vue'

import { useReadingMode } from '@/composables/useReadingMode'

const { readingMode, toggleReadingMode } = useReadingMode()
const rainEnabled = computed(() => readingMode.value === 'rain-night')
const accessibleLabel = computed(() => rainEnabled.value ? '关闭 rain mode' : '开启 rain mode')
</script>

<template>
  <div class="reading-mode-control">
    <button
      type="button"
      class="reading-mode-toggle"
      :class="{ active: rainEnabled }"
      :aria-label="accessibleLabel"
      :aria-pressed="rainEnabled"
      :title="accessibleLabel"
      @click="toggleReadingMode"
    >
      <span class="reading-mode-toggle-track" aria-hidden="true">
        <span></span>
      </span>
    </button>
    <span class="reading-mode-label">rain mode</span>
  </div>
</template>
