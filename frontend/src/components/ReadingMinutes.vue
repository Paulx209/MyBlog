<script lang="ts">
// Summaries do not include word counts. Fetch only when a row nears the viewport,
// and retain just the estimate for this revision, never a copy of the article.
const estimates = new Map<string, number>()
</script>
<script setup lang="ts">
import { onMounted, onBeforeUnmount, ref } from 'vue'
import { api, type PostSummaryResponse } from '@/services/api'
import { minutesFor } from '@/services/journal'
const props = defineProps<{post:PostSummaryResponse}>()
const key = props.post.id + ':' + props.post.updatedAt
const minutes = ref(estimates.get(key))
const label = ref<HTMLElement>()
let observer: IntersectionObserver | undefined
onMounted(() => {
  if (minutes.value) return
  observer = new IntersectionObserver(async ([entry]) => {
    if (!entry.isIntersecting) return
    observer?.disconnect()
    try {
      const post = await api.publicPost(encodeURIComponent(props.post.slug))
      minutes.value = minutesFor(post.contentMarkdown)
      estimates.set(key, minutes.value)
    } catch { /* An unavailable estimate must not hide a published title. */ }
  }, {rootMargin:'160px'})
  observer.observe(label.value!)
})
onBeforeUnmount(() => observer?.disconnect())
</script>
<template><span ref="label" class="duration">{{ minutes ? minutes+' 分钟' : '' }}</span></template>
