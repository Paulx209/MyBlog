<script setup lang="ts">
import { nextTick, ref, shallowRef } from 'vue'
import { X } from '@lucide/vue'
import { books, type Book } from '@/config/books'

const dialog = ref<HTMLDialogElement>()
const current = shallowRef<Book>()
const broken = ref(false)
let trigger: HTMLButtonElement | null = null
const colors = (book: Book) => ({ '--cloth': book.color, '--type': book.ink, '--foil': book.foil })

async function openBook(book: Book, event: MouseEvent) {
  trigger = event.currentTarget as HTMLButtonElement
  current.value = book
  broken.value = false
  await nextTick()
  dialog.value?.showModal()
}

function tilt(event: PointerEvent) {
  if (event.pointerType !== 'mouse' || matchMedia('(prefers-reduced-motion: reduce)').matches) return
  const target = event.currentTarget as HTMLElement
  const rect = target.getBoundingClientRect()
  target.style.setProperty('--pitch', (0.5 - (event.clientY - rect.top) / rect.height) * 16 + 'deg')
  target.style.setProperty('--yaw', ((event.clientX - rect.left) / rect.width - .5) * 26 + 14 + 'deg')
}

function resetTilt(event: PointerEvent) {
  const target = event.currentTarget as HTMLElement
  target.style.removeProperty('--pitch')
  target.style.removeProperty('--yaw')
}

async function putBack() {
  const exhibit = dialog.value?.querySelector('.exhibit')
  if (exhibit && !matchMedia('(prefers-reduced-motion: reduce)').matches) {
    const animation = exhibit.animate([
      { opacity: 1, transform: 'rotateY(0) scale(1)' },
      { opacity: 0, transform: 'perspective(800px) rotateY(75deg) scale(.6)' },
    ], { duration: 230, easing: 'ease-in', fill: 'forwards' })
    await animation.finished.catch(() => undefined)
  }
  dialog.value?.close()
}
function closed() {
  current.value = undefined
  trigger?.focus({ preventScroll: true })
}
</script>

<template>
  <section class="public-section library" aria-labelledby="shelf-title">
    <header><h2 id="shelf-title">书架</h2><span>{{ books.length }} 册</span></header>
    <div class="library-case">
      <button v-for="(book, index) in books" :key="book.title" type="button" class="binding"
        :style="{ ...colors(book), '--height': book.height, '--thickness': book.width }"
        :aria-label="'查看《' + book.title + '》封面'" aria-haspopup="dialog"
        @click="openBook(book, $event)">
        <span class="book-spine" :class="{ embossed: index % 3 !== 1 }">
          <span class="binding-title">{{ book.title }}</span>
          <span class="binding-mark" aria-hidden="true">{{ ['✳','◈','✦','⦿'][index % 4] }}</span>
          <small>{{ String(index + 1).padStart(2, '0') }}</small>
        </span>
      </button>
    </div>
    <dialog ref="dialog" class="book-dialog" :aria-label="current?.title" @click.self="putBack" @cancel.prevent="putBack" @close="closed">
      <button type="button" class="exhibit-close" aria-label="放回书架" @click="putBack"><X :size="20" /></button>
      <div v-if="current" class="exhibit" :style="colors(current)" @pointermove="tilt"
        @pointerleave="resetTilt">
        <div class="book-object">
          <div class="book-front">
            <img v-if="current.cover && !broken" :src="current.cover" :alt="current.title" @error="broken = true" />
            <template v-else>
              <small>ETGE &nbsp; / &nbsp; {{ String(books.indexOf(current) + 1).padStart(2, '0') }}</small>
              <h3>{{ current.title }}</h3>
              <span>{{ current.author }}</span>
              <svg viewBox="0 0 240 150" fill="none" stroke="var(--foil)" stroke-width="1.3" aria-hidden="true">
                <g :transform="'rotate(' + books.indexOf(current) * 17 + ' 120 75)'">
                  <rect v-for="i in 24" :key="i" :x="i * 4 - 6" y="13" width="134" height="128"
                    :rx="i * 2" :transform="'rotate(' + i * 3 + ' 120 75)'" />
                </g>
              </svg>
            </template>
          </div>
          <div class="book-edge"></div>
          <div class="book-paper"></div>
        </div>
      </div>
    </dialog>
  </section>
</template>
