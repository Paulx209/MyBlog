<script setup lang="ts">
import { ref } from 'vue'
import type { Book } from '@/config/books'

defineProps<{ book: Book }>()
const broken = ref(false)
</script>

<template>
  <span class="book-object" :style="{ aspectRatio: book.width + '/' + book.height, '--depth': book.thickness + '%' }">
    <span class="book-paper" aria-hidden="true"></span>
    <span class="book-front">
      <img v-if="!broken" :src="book.cover" :alt="book.title" :width="book.width" :height="book.height"
        draggable="false" @error="broken = true" />
      <span v-else class="book-fallback"><strong>{{ book.title }}</strong>{{ book.author }}</span>
    </span>
  </span>
</template>
