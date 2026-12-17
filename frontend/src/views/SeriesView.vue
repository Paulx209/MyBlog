<script setup lang="ts">
import { ArrowRight, BookOpen, RefreshCw } from '@lucide/vue'
import { onMounted, ref } from 'vue'
import { RouterLink } from 'vue-router'

import { api, type SeriesSummaryResponse } from '@/services/api'
import { formatFullDate } from '@/services/format'

const seriesList = ref<SeriesSummaryResponse[]>([])
const loading = ref(true)
const errorMessage = ref('')

function statusLabel(series: SeriesSummaryResponse) {
  return series.progressStatus === 'COMPLETED' ? '已完结' : '连载中'
}

async function loadSeries() {
  loading.value = true
  errorMessage.value = ''
  try {
    seriesList.value = await api.publicSeriesList()
  } catch (error) {
    seriesList.value = []
    errorMessage.value = error instanceof Error ? error.message : '专栏暂时无法加载'
  } finally {
    loading.value = false
  }
}

onMounted(loadSeries)
</script>

<template>
  <section class="series-page" aria-labelledby="series-page-title">
    <header class="series-page-head">
      <span aria-hidden="true"><BookOpen :size="17" /></span>
      <div>
        <h2 id="series-page-title">专栏</h2>
        <p>按章节，把一个问题慢慢讲完整。</p>
      </div>
    </header>

    <div v-if="loading" class="public-empty is-loading" role="status">正在整理专栏目录…</div>
    <div v-else-if="errorMessage" class="public-empty is-error" role="alert">
      <strong>专栏暂时无法加载</strong>
      <span>{{ errorMessage }}</span>
      <button class="public-state-action" type="button" @click="loadSeries">
        <RefreshCw :size="14" aria-hidden="true" />
        重新加载
      </button>
    </div>
    <div v-else-if="seriesList.length === 0" class="series-empty-state">
      <span class="series-empty-spine" aria-hidden="true"></span>
      <strong>第一辑正在整理</strong>
      <p>等文章形成完整脉络后，会在这里按章节展开。</p>
    </div>

    <div v-else class="series-ledger">
      <RouterLink
        v-for="(series, index) in seriesList"
        :key="series.id"
        :to="`/series/${series.slug}`"
        class="series-ledger-row"
      >
        <span class="series-ledger-number">{{ String(index + 1).padStart(2, '0') }}</span>
        <span class="series-ledger-node" aria-hidden="true"></span>
        <span class="series-ledger-copy">
          <span class="series-ledger-meta">
            <span>{{ statusLabel(series) }}</span>
            <time v-if="series.updatedAt" :datetime="series.updatedAt">更新于 {{ formatFullDate(series.updatedAt) }}</time>
          </span>
          <strong>{{ series.title }}</strong>
          <small v-if="series.description">{{ series.description }}</small>
        </span>
        <span class="series-ledger-count">
          <span>{{ series.chapterCount }} 章</span>
          <small>查看目录</small>
        </span>
        <ArrowRight :size="17" aria-hidden="true" />
      </RouterLink>
    </div>
  </section>
</template>
