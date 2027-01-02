<script setup lang="ts">
import { computed } from 'vue'
import { renderNoteMarkdown } from '@/services/noteMarkdown'

const props = defineProps<{ content: string, keepWords?: boolean }>()
const html = computed(() => renderNoteMarkdown(props.content, props.keepWords))
</script>

<template>
  <div class="note-text" v-html="html" />
</template>

<style scoped>
.note-text {
  white-space: pre-wrap;
  overflow-wrap: anywhere;
}
.note-text :deep(p), .note-text :deep(blockquote) { margin: 0; }
.note-text :deep(blockquote) {
  border-inline-start: 2px solid color-mix(in srgb, var(--accent) 55%, transparent);
  padding-inline-start: .9em;
  color: var(--fg);
  text-align: left;
}
.note-text :deep(strong) { color: var(--ink); font-weight: 700; }
.note-text :deep(em) { font-style: italic; }
.note-text :deep(code) {
  font: .88em/1.4 var(--mono);
  background: var(--wash);
  border-radius: 4px;
  padding: .12em .32em;
  letter-spacing: 0;
  box-decoration-break: clone;
}
.note-text :deep(a) {
  color: var(--accent);
  text-decoration: underline;
  text-decoration-thickness: 1px;
  text-underline-offset: .2em;
}
.note-text :deep(a:hover) { text-decoration-thickness: 2px; }
</style>
