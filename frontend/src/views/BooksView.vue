<script setup lang="ts">
import { nextTick, ref, shallowRef } from 'vue'
import BookCover from '@/components/BookCover.vue'
import { X } from '@lucide/vue'
import { books, type Book } from '@/config/books'

const dialog = ref<HTMLDialogElement>()
const current = shallowRef<Book>()
let trigger: HTMLButtonElement | null = null

async function openBook(book: Book, event: MouseEvent) {
  trigger = event.currentTarget as HTMLButtonElement
  current.value = book
  await nextTick()
  dialog.value?.showModal()
}

function tilt(event: PointerEvent) {
  if (event.pointerType !== 'mouse' || matchMedia('(prefers-reduced-motion: reduce)').matches) return
  const target = event.currentTarget as HTMLElement
  const rect = target.getBoundingClientRect()
  target.style.setProperty('--pitch', (0.5 - (event.clientY - rect.top) / rect.height) * 16 + 'deg')
  target.style.setProperty('--yaw', ((event.clientX - rect.left) / rect.width - .5) * 22 - 12 + 'deg')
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
      { opacity: 0, transform: 'perspective(800px) rotateY(-60deg) scale(.6)' },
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
      <button v-for="book in books" :key="book.title" type="button" class="binding"
        :aria-label="'查看《' + book.title + '》封面'" aria-haspopup="dialog"
        @click="openBook(book, $event)">
        <BookCover :book="book" />
      </button>
    </div>
    <dialog ref="dialog" class="book-dialog" :aria-label="current?.title" @click.self="putBack"
      @cancel.prevent="putBack" @close="closed">
      <button type="button" class="exhibit-close" aria-label="放回书架" @click="putBack">
        <X :size="20" />
      </button>
      <div v-if="current" class="exhibit" @pointermove="tilt" @pointerleave="resetTilt">
        <BookCover :book="current" />
      </div>
    </dialog>
  </section>
</template>
