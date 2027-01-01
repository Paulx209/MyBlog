<script setup lang="ts">
import { ChevronLeft, ChevronRight } from '@lucide/vue'
import { computed, onBeforeUnmount, onMounted } from 'vue'

import type { ShortNoteResponse } from '@/services/api'
import { noteLength, notePositions } from '@/services/shortNotes'

const props = defineProps<{
  entries: ShortNoteResponse[]
  index: number
  hasMore: boolean
  loading: boolean
  failed: boolean
}>()
const emit = defineEmits<{ select: [index: number] }>()
const current = computed(() => props.entries[props.index])
const positions = computed(() => notePositions(props.index, props.entries.length))
const canNext = computed(() => props.index + 1 < props.entries.length || props.hasMore)
const brief = computed(() => noteLength(current.value.content) <= 36 && !current.value.content.includes('\n'))

function move(step: number) {
  if (props.loading || (step < 0 ? props.index === 0 : !canNext.value)) return
  emit('select', props.index + step)
}

function onKey(event: KeyboardEvent) {
  if (event.defaultPrevented || event.altKey || event.ctrlKey || event.metaKey || event.shiftKey || event.isComposing) return
  if (event.key !== 'ArrowLeft' && event.key !== 'ArrowRight') return
  if (document.querySelector('dialog[open], [role="dialog"][aria-modal="true"]')) return
  if (event.target instanceof Element && event.target.closest('input, textarea, select, [contenteditable]')) return
  if (window.getSelection()?.type === 'Range') return
  move(event.key === 'ArrowLeft' ? -1 : 1)
}

let start: Touch | undefined
function touchStart(event: TouchEvent) {
  start = event.touches.length === 1 ? event.touches[0] : undefined
}
function touchEnd(event: TouchEvent) {
  const end = event.changedTouches[0]
  if (!start || !end || start.identifier !== end.identifier || window.getSelection()?.type === 'Range') return
  const distance = start.clientX - end.clientX
  if (Math.abs(distance) > 54 && Math.abs(distance) > 2 * Math.abs(start.clientY - end.clientY)) {
    move(distance > 0 ? 1 : -1)
  }
  start = undefined
}

onMounted(() => window.addEventListener('keydown', onKey))
onBeforeUnmount(() => window.removeEventListener('keydown', onKey))
</script>

<template>
  <div class="focus-reader">
    <div class="folio">
      <time :datetime="current.publishedAt">
        {{ current.publishedAt.slice(0, 10).replaceAll('-', ' · ') }}
        <span>{{ current.publishedAt.slice(11, 16) }}</span>
      </time>
      <div class="positions" aria-hidden="true">
        <span v-for="i in positions" :key="entries[i].id" :class="{ active: i === index }"/>
      </div>
      <p v-if="loading" role="status">正在读取小记…</p>
      <p v-else-if="failed" role="alert">小记暂时无法加载。<button type="button" @click="move(1)">重试</button></p>
    </div>

    <button v-if="index > 0" class="edge previous" type="button" :disabled="loading"
      aria-label="阅读前一则" aria-keyshortcuts="ArrowLeft" @click="move(-1)">
      <ChevronLeft :size="20" aria-hidden="true"/>
    </button>
    <div class="reading-space" @touchstart.passive="touchStart" @touchend.passive="touchEnd">
      <article :class="{ brief }" aria-live="polite" aria-atomic="true">
        <span class="visually-hidden">第 {{ index + 1 }} 则</span>
        <p :key="current.id">{{ current.content }}</p>
      </article>
    </div>
    <button v-if="canNext" class="edge next" type="button" :disabled="loading"
      aria-label="阅读后一则" aria-keyshortcuts="ArrowRight" @click="move(1)">
      <ChevronRight :size="20" aria-hidden="true"/>
    </button>
  </div>
</template>

<style scoped>
.focus-reader {
  min-height: calc(100svh - var(--notes-bar));
  display: grid;
  grid-template-columns: 44px minmax(0, 1fr) 44px;
  grid-template-rows: auto 1fr;
  align-items: center;
  padding-block: clamp(38px, 8svh, 94px) clamp(64px, 16svh, 160px);
  text-align: center;
}
.folio {
  grid-area: 1 / 1 / 2 / -1;
  color: var(--soft);
  font-size: 13px;
}
.folio time {
  display: block;
  color: var(--note-time);
  font: 13px/22px var(--mono);
  letter-spacing: .08em;
}
.folio time span { margin-left: .9em; }
.positions {
  display: flex;
  align-items: center;
  justify-content: center;
  gap: 12px;
  height: 44px;
}
.positions span {
  width: 5px;
  height: 5px;
  border-radius: 5px;
  background: color-mix(in srgb, var(--soft) 45%, transparent);
}
.positions .active { width: 20px; height: 4px; background: var(--note-mark); }
.reading-space {
  grid-area: 2 / 2;
  align-self: stretch;
  display: grid;
  place-items: center;
  min-width: 0;
  padding-block: 32px;
  touch-action: pan-y pinch-zoom;
}
article {
  width: min(100%, 610px);
  min-width: 0;
  color: var(--fg);
  white-space: pre-wrap;
  overflow-wrap: anywhere;
  font-size: 18px;
  line-height: 1.95;
  text-align: left;
}
.brief {
  text-align: center;
  text-wrap: balance;
  font: 500 clamp(23px, 2.2vw, 32px)/1.85 'Noto Serif SC', 'Songti SC', SimSun, serif;
  letter-spacing: .07em;
}
.edge {
  grid-row: 2;
  display: grid;
  place-items: center;
  width: 44px;
  height: 44px;
  color: var(--soft);
}
.edge:hover { color: var(--fg); }
.previous { grid-column: 1; justify-self: start; margin-left: -12px; }
.next { grid-column: -2; justify-self: end; margin-right: -12px; }
[role=alert] { color: var(--note-error); }
[role=alert] button { min-height: 44px; text-decoration: underline; }
@media (max-width: 860px) {
  .reading-space { grid-column: 1 / -1; }
  .edge { grid-row: 1; align-self: start; margin-top: -11px; }
}
@media (max-width: 650px) {
  .focus-reader { padding-block: 36px 14svh; }
  .folio time { font-size: 12px; }
  article:not(.brief) { font-size: 16px; }
}
@media (max-height: 540px) {
  .focus-reader { padding-block: 18px 40px; }
  .reading-space { padding-block: 22px; }
}
@media (prefers-reduced-motion: no-preference) {
  article p { animation: turn 220ms ease-out; }
  @keyframes turn { from { opacity: 0; transform: translateY(4px); } }
}
</style>
