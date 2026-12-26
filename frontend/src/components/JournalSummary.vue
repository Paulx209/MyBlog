<script setup lang="ts">
import { computed, ref, watchPostEffect } from 'vue'
import type { PostSummaryResponse } from '@/services/api'
import { summaryVersions } from '@/services/journal'

const props = defineProps<{ post: PostSummaryResponse }>()
const versions = computed(() => summaryVersions(props.post))
const line = ref<HTMLElement>()

// Reading time can arrive after the first render and change the available width.
watchPostEffect((cleanup) => {
  const el = line.value
  const options = versions.value
  if (!el || options.length < 2) return
  const observer = new ResizeObserver(() => {
    for (const text of options) {
      if (el.textContent !== text) el.textContent = text
      if (el.scrollWidth <= el.clientWidth) break
    }
  })
  observer.observe(el)
  cleanup(() => observer.disconnect())
})
</script>

<template>
  <p v-if="versions.length" ref="line" class="journal-summary" :title="versions[0]">{{ versions[0] }}</p>
</template>
