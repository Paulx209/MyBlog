<script setup lang="ts">
import { ArrowUpRight, MoveLeft, MoveRight } from '@lucide/vue'
import { computed, onBeforeUnmount, onMounted, ref, watch } from 'vue'
import NoteText from './NoteText.vue'
import type { ShortNoteResponse } from '@/services/api'
import { createLensMap } from '@/services/dotSignature'
import { isBriefNote, noteArrowStep } from '@/services/shortNotes'

const props = defineProps<{ entries: ShortNoteResponse[] }>()
const index = ref(0)
const current = computed(() => props.entries[index.value])
const folio = (n: number) => String(n).padStart(2, '0')
const brief = computed(() => isBriefNote(current.value.content))
const destination = computed(() => ({ name: 'notes', query: { note: current.value.id } }))
const space = ref<HTMLElement>()
const body = ref<HTMLElement>()
const clipped = ref(false)
const lens = ref<SVGFEImageElement>()
const lensMap = createLensMap()
const motion = matchMedia('(prefers-reduced-motion: no-preference)')
let resize: ResizeObserver

function measure() {
  const area = space.value
  const text = body.value
  if (!area || !text) return
  const height = parseFloat(getComputedStyle(text).lineHeight)
  const lines = Math.min(5, Math.max(1, Math.floor(area.clientHeight / height)))
  text.style.setProperty('--lines', String(lines))
  const preview = text.querySelector('.note-text')
  clipped.value = !!preview && preview.scrollHeight > preview.clientHeight + 1
}

function move(step: number) {
  const next = index.value + step
  if (props.entries[next]) index.value = next
}

function onKey(event: KeyboardEvent) {
  const step = noteArrowStep(event)
  if (step && space.value && space.value.getBoundingClientRect().top >= 0) move(step)
}

function hover(event: PointerEvent) {
  if (!body.value || !lens.value || !motion.matches || event.pointerType !== 'mouse') return
  const box = body.value.getBoundingClientRect()
  const x = event.clientX - box.left
  const y = event.clientY - box.top
  body.value.style.setProperty('--x', x + 'px')
  body.value.style.setProperty('--y', y + 'px')
  lens.value.setAttribute('x', String(x - 140))
  lens.value.setAttribute('y', String(y - 140))
}

watch(index, measure, { flush: 'post' })
onMounted(() => {
  measure()
  resize = new ResizeObserver(measure)
  if (space.value) resize.observe(space.value)
  window.addEventListener('keydown', onKey)
})
onBeforeUnmount(() => {
  resize.disconnect()
  window.removeEventListener('keydown', onKey)
})
</script>

<template>
  <section class="boot-notes" aria-label="最近的小记">
    <svg v-if="lensMap" width="0" height="0" aria-hidden="true" style="position: absolute">
      <filter id="note-lens" color-interpolation-filters="sRGB">
        <feFlood flood-color="#808080" result="neutral" />
        <feImage ref="lens" :href="lensMap" x="-300" width="280" height="280" />
        <feMerge result="field"><feMergeNode in="neutral" /><feMergeNode /></feMerge>
        <feDisplacementMap in="SourceGraphic" in2="field" xChannelSelector="R" yChannelSelector="G" scale="12" />
      </filter>
    </svg>
    <div ref="space" class="space">
      <article ref="body" :class="{ brief }" aria-live="polite" aria-atomic="true" @pointermove="hover">
        <span class="visually-hidden">第 {{ index + 1 }} 则，共 {{ entries.length }} 则</span>
        <NoteText :key="current.id" :content="current.content" keep-words />
      </article>
    </div>
    <footer>
      <RouterLink class="byline" :to="destination" title="打开这则小记">
        <span class="seal">小记</span>
        <time :datetime="current.publishedAt">
          {{ current.publishedAt.slice(0, 10).replaceAll('-', '.') }}
          <span>{{ current.publishedAt.slice(11, 16) }}</span>
        </time>
      </RouterLink>
      <span class="rule" aria-hidden="true" />
      <RouterLink v-if="clipped" class="more" :to="destination">
        阅读全文 <ArrowUpRight :size="15" aria-hidden="true" />
      </RouterLink>
      <div v-if="entries.length > 1" class="turn" role="group" aria-label="小记翻页">
        <button :disabled="index === 0" class="previous" aria-label="阅读前一则" aria-keyshortcuts="ArrowLeft"
          type="button" @click="move(-1)"><MoveLeft :size="26" :stroke-width="1.3" /></button>
        <span class="count" aria-hidden="true">
          <strong>{{ folio(index + 1) }}</strong> / <span>{{ folio(entries.length) }}</span>
        </span>
        <button :disabled="index + 1 === entries.length" class="next" aria-label="阅读后一则" aria-keyshortcuts="ArrowRight"
          type="button" @click="move(1)"><MoveRight :size="26" :stroke-width="1.3" /></button>
      </div>
    </footer>
  </section>
</template>

<style scoped>
.boot-notes {
  --fg: var(--public-heading);
  --ink: color-mix(in srgb, var(--public-accent-strong) 74%, var(--public-heading));
  --muted: color-mix(in srgb, var(--public-heading) 35%, var(--public-muted));
  --accent: var(--ink);
  --mono: 'Cascadia Mono', Consolas, monospace;
  position: absolute;
  top: 46%;
  left: 50%;
  transform: translate(-50%, -50%);
  width: min(65vw, 27.4em);
  font-size: clamp(24px, min(2.08vw, 3.5svh), 36px);
  pointer-events: none;
}
.space {
  display: grid;
  align-items: center;
  height: min(9.55em, 35svh);
}
article {
  --dots: radial-gradient(circle, #000 .96px, #000a 1.48px);
  position: relative;
  pointer-events: auto;
  min-width: 0;
  color: color-mix(in srgb, var(--public-heading) 92%, var(--public-accent));
  font: 600 1em/1.88 'Noto Serif SC', 'Songti SC', 'Source Han Serif SC', SimSun, serif;
  letter-spacing: .045em;
}
article::before {
  content: '“' / '';
  position: absolute;
  bottom: 100%;
  left: -.035em;
  height: .68em;
  font: 700 clamp(88px, 13svh, 132px)/1 Georgia, 'Times New Roman', serif;
  color: color-mix(in srgb, var(--public-heading) 40%, var(--public-accent));
  mask-image: radial-gradient(circle, black 1.4px, transparent 1.94px);
  mask-size: 4px 4px;
  pointer-events: none;
}
.brief {
  font-size: clamp(32px, min(3.25vw, 5svh), 58px);
  line-height: 1.7;
  letter-spacing: .065em;
}
article :deep(.note-text) {
  display: -webkit-box;
  -webkit-box-orient: vertical;
  -webkit-line-clamp: var(--lines, 4);
  overflow: hidden;
  text-wrap: pretty;
  mask-image: var(--dots);
  mask-size: 3px 3px;
}
.brief :deep(.note-text) { text-wrap: balance; }
article :deep(.note-text span) { white-space: nowrap; }
article :deep(.note-text :is(strong, em, code)) {
  color: inherit;
  font: inherit;
  letter-spacing: inherit;
  background: none;
  padding: 0;
}
article :deep(.note-text strong) { word-break: keep-all; }
footer, .byline, .turn, .more, .count {
  display: flex;
  align-items: center;
}
footer {
  margin-top: clamp(8px, 1.7svh, 22px);
  gap: clamp(16px, 1.5vw, 28px);
  font: 14px/1.5 var(--mono);
  letter-spacing: .045em;
}
a, button { pointer-events: auto; }
.byline { gap: 1.3em; min-height: 44px; }
.seal {
  padding: 5px 4px 5px 6px;
  transform: rotate(-3deg);
  border: 1px solid #ac3d2c;
  border-radius: 4px 3px 5px 3px;
  box-shadow: inset 0 0 0 1px #fff7e7;
  color: #fff7e7;
  background: #ac3d2c;
  font: 700 19px/1 STKaiti, KaiTi, 'Kaiti SC', 'Noto Serif SC', serif;
  letter-spacing: .09em;
}
time { color: var(--muted); }
time span { margin-left: .55em; }
.rule { height: 1px; flex: 1; background: var(--public-line-strong); }
.turn { gap: 9px; margin-right: -10px; }
.count { gap: 10px; font-size: 15px; color: var(--public-muted); }
.count strong { color: var(--public-heading); font-weight: 600; }
.count span { color: var(--muted); }
button {
  display: grid;
  place-items: center;
  width: 44px;
  height: 44px;
  padding: 0;
  border: 0;
  background: transparent;
  color: var(--public-text);
}
button:disabled { opacity: .32; cursor: default; }
button:enabled:hover, .byline:hover time { color: var(--public-accent-strong); }
.more { gap: 4px; min-height: 44px; font-family: 'Microsoft YaHei', sans-serif; }
.more:hover { text-decoration: underline; text-underline-offset: 4px; }
@media (max-width: 1200px), (max-height: 710px) {
  article { --dots: radial-gradient(circle, #000 .96px, #000c 1.48px); }
}
@media (prefers-reduced-motion: no-preference) and (forced-colors: none) {
  button svg, .seal { transition: transform .18s ease-out; }
  .previous:enabled:hover svg { transform: translateX(-4px); }
  .next:enabled:hover svg { transform: translateX(4px); }
  .byline:hover .seal { transform: rotate(0); }
  article :deep(.note-text) { animation: gather .38s ease-out; }
  article:hover:not(:active) { filter: url(#note-lens); }
  article:hover :deep(.note-text) {
    mask-image: radial-gradient(circle at var(--x, -200px) var(--y, -200px), black 32px, transparent 150px), var(--dots);
    mask-size: 100% 100%, 3px 3px;
  }
  @keyframes gather {
    from { opacity: .12; transform: translateY(5px); mask-position: 4px 7px; }
  }
}
@media (forced-colors: active) {
  article :deep(.note-text) { mask: none; }
}
</style>
