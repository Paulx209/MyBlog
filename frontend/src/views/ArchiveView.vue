<script setup lang="ts">
import { onMounted, ref } from 'vue'
import { RouterLink } from 'vue-router'

import { useReadingState } from '@/composables/useReadingState'
import { api, ApiError, type ArchiveYearResponse } from '@/services/api'
import { formatDate, postDate } from '@/services/format'

const archive = ref<ArchiveYearResponse[]>([])
const loading = ref(true)
const errorMessage = ref('')
const { statusLabel } = useReadingState()

async function loadArchive() {
  loading.value = true
  errorMessage.value = ''
  try {
    archive.value = await api.archive()
  } catch (error: unknown) {
    archive.value = []
    errorMessage.value = error instanceof ApiError ? error.message : '归档加载失败，请稍后重试。'
  } finally {
    loading.value = false
  }
}

onMounted(() => {
  void loadArchive()
})
</script>

<template>
  <section class="public-page-head">
    <h2>归档</h2>
    <p>记录成长、沉淀思考。</p>
  </section>

  <div v-if="loading" class="public-empty is-loading" role="status">正在加载归档…</div>
  <div v-else-if="errorMessage" class="public-empty is-error" role="alert">
    <strong>归档暂时无法加载</strong>
    <span>{{ errorMessage }}</span>
    <button class="public-state-action" type="button" @click="loadArchive">重新加载</button>
  </div>
  <div v-else-if="archive.length === 0" class="public-empty is-empty">
    <strong>归档还是空的</strong>
    <span>发布文章后，这里会按年份自动整理。</span>
  </div>
  <section v-else class="archive-timeline">
    <div v-for="year in archive" :key="year.year" class="archive-year">
      <h3>{{ year.year }}</h3>
      <RouterLink v-for="post in year.posts" :key="post.id" :to="`/posts/${post.slug}`" class="archive-row">
        <time>{{ formatDate(postDate(post)) }}</time>
        <span>{{ post.title }}</span>
        <small v-if="statusLabel(post.slug)" class="reading-badge compact">{{ statusLabel(post.slug) }}</small>
      </RouterLink>
    </div>
  </section>
</template>
