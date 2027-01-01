<script setup lang="ts">
import { nextTick, onBeforeUnmount, onMounted, ref, watch } from 'vue'

import type { ShortNoteResponse } from '@/services/api'
import { noteLength, notePreviewLines } from '@/services/shortNotes'
import NoteText from './NoteText.vue'

const props = defineProps<{ note: ShortNoteResponse }>()
const body = ref<HTMLDivElement>()
const preview = ref(0)
const expanded = ref(false)
let observer: ResizeObserver | undefined

function measure() {
  const el = body.value
  if (!el) return
  // scrollHeight includes the lines hidden by the clamp.
  const lines = Math.round(el.scrollHeight / parseFloat(getComputedStyle(el).lineHeight))
  preview.value = notePreviewLines(noteLength(props.note.content), lines, matchMedia('(max-width: 650px)').matches)
  if (!preview.value) expanded.value = false
}

onMounted(() => {
  if (!body.value) return
  measure()
  observer = new ResizeObserver(measure)
  observer.observe(body.value)
})
watch(() => props.note.content, measure, { flush: 'post' })
onBeforeUnmount(() => observer?.disconnect())

async function toggle() {
  expanded.value = !expanded.value
  await nextTick()
  const el = body.value
  if (el && !expanded.value && el.getBoundingClientRect().top < 0) {
    el.scrollIntoView({ block: 'start' })
  }
}
</script>

<template>
  <div ref="body" class="note-body" :id="'note-body-' + note.id"
    :class="{ clipped: preview && !expanded }" :style="{ '--preview': preview }">
    <NoteText :content="note.content" />
  </div>
  <button v-if="preview" type="button" class="fold" :aria-expanded="expanded"
    :aria-controls="'note-body-' + note.id" @click="toggle">{{ expanded ? '收起' : '展开全文' }}</button>
</template>

<style scoped>
.note-body {
  font-size: 18px;
  line-height: 1.9;
  letter-spacing: .01em;
  scroll-margin-top: 28px;
}
.clipped {
  display: -webkit-box;
  -webkit-box-orient: vertical;
  -webkit-line-clamp: var(--preview);
  overflow: hidden;
}
.fold {
  display: block;
  margin-bottom: -6px;
  min-height: 40px;
  font-size: 14px;
  color: var(--accent);
}
.fold:hover { text-decoration: underline; text-underline-offset: 5px; }
@media (max-width: 650px) {
  .note-body { font-size: 16px; }
}
</style>
