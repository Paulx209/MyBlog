<script setup lang="ts">
import { ArrowLeft, ArrowRight, BookOpen, CheckCircle2, RefreshCw } from '@lucide/vue'
import { computed, onBeforeUnmount, ref, watch } from 'vue'
import { RouterLink, useRoute } from 'vue-router'

import ReadingCup from '@/components/ReadingCup.vue'
import { useReadingState } from '@/composables/useReadingState'
import { DEFAULT_SITE_PROFILE } from '@/config/site'
import { api, ApiError, type SeriesChapterResponse, type SeriesDetailResponse } from '@/services/api'
import { formatFullDate, postDate } from '@/services/format'
import { setPageMeta } from '@/services/seo'

const route = useRoute()
const series = ref<SeriesDetailResponse | null>(null)
const loading = ref(true)
const missing = ref(false)
const errorMessage = ref('')
let loadRequestId = 0
let loadController: AbortController | null = null
const { allReadingStates, isRead, progressFor } = useReadingState()

const readCount = computed(() => series.value?.chapters.filter((chapter) => isRead(chapter.post.slug)).length || 0)
const overallProgress = computed(() => {
  const chapters = series.value?.chapters || []
  if (chapters.length === 0) {
    return 0
  }
  return Math.round(chapters.reduce((sum, chapter) => sum + progressFor(chapter.post.slug), 0) / chapters.length)
})
const continueChapter = computed(() => {
  const chapters = series.value?.chapters || []
  const started = chapters
    .filter((chapter) => {
      const state = allReadingStates.value[chapter.post.slug]
      return state && state.progress > 0 && !state.read
    })
    .sort((left, right) => {
      const leftTime = Date.parse(allReadingStates.value[left.post.slug]?.updatedAt || '') || 0
      const rightTime = Date.parse(allReadingStates.value[right.post.slug]?.updatedAt || '') || 0
      return rightTime - leftTime
    })
  return started[0] || chapters.find((chapter) => !isRead(chapter.post.slug)) || chapters[0] || null
})
const continueLabel = computed(() => {
  if (overallProgress.value >= 100) {
    return '重新阅读'
  }
  return overallProgress.value > 0 ? '继续阅读' : '开始阅读'
})

function statusLabel() {
  return series.value?.progressStatus === 'COMPLETED' ? '已完结' : '连载中'
}

function chapterState(chapter: SeriesChapterResponse) {
  const progress = progressFor(chapter.post.slug)
  if (isRead(chapter.post.slug)) {
    return '已读'
  }
  if (progress > 0) {
    return `读到 ${progress}%`
  }
  return '未开始'
}

async function loadSeries() {
  const slug = String(route.params.slug || '')
  const requestId = ++loadRequestId
  loadController?.abort()
  const controller = new AbortController()
  loadController = controller
  loading.value = true
  missing.value = false
  errorMessage.value = ''
  try {
    const [data, profile] = await Promise.all([
      api.publicSeries(slug, controller.signal),
      api.publicSiteProfile().catch(() => null),
    ])
    if (controller.signal.aborted || requestId !== loadRequestId || slug !== String(route.params.slug || '')) {
      return
    }
    series.value = data
    setPageMeta({
      title: `${data.title} - ${profile?.siteName || DEFAULT_SITE_PROFILE.siteName}`,
      description: data.description || `${data.title}，共 ${data.chapterCount} 章。`,
    })
  } catch (error) {
    if (controller.signal.aborted || requestId !== loadRequestId) {
      return
    }
    series.value = null
    if (error instanceof ApiError && error.status === 404) {
      missing.value = true
    } else {
      errorMessage.value = error instanceof Error ? error.message : '专栏暂时无法加载'
    }
  } finally {
    if (requestId === loadRequestId) {
      loading.value = false
    }
    if (loadController === controller) {
      loadController = null
    }
  }
}

watch(() => route.params.slug, loadSeries, { immediate: true })

onBeforeUnmount(() => {
  loadRequestId += 1
  loadController?.abort()
})
</script>

<template>
  <section class="series-detail-page" aria-labelledby="series-detail-title">
    <div v-if="loading" class="public-empty is-loading" role="status">正在展开章节…</div>
    <div v-else-if="errorMessage" class="public-empty is-error" role="alert">
      <strong>专栏暂时无法打开</strong>
      <span>{{ errorMessage }}</span>
      <button class="public-state-action" type="button" @click="loadSeries">
        <RefreshCw :size="14" aria-hidden="true" />
        重试
      </button>
    </div>
    <div v-else-if="missing || !series" class="public-empty is-empty">
      <strong>没有找到这个专栏</strong>
      <span>它可能尚未发布，或者目录地址已经变化。</span>
      <RouterLink class="public-state-action" to="/series">返回专栏</RouterLink>
    </div>

    <template v-else>
      <RouterLink class="series-detail-back" to="/series">
        <ArrowLeft :size="15" aria-hidden="true" />
        全部专栏
      </RouterLink>

      <header class="series-detail-head">
        <div class="series-detail-heading-copy">
          <span class="series-detail-kicker"><BookOpen :size="15" aria-hidden="true" /> {{ statusLabel() }}</span>
          <h2 id="series-detail-title">{{ series.title }}</h2>
          <p v-if="series.description">{{ series.description }}</p>
          <div class="series-detail-actions">
            <RouterLink
              v-if="continueChapter"
              class="series-start-link"
              :to="{
                name: 'post-detail',
                params: { slug: continueChapter.post.slug },
                query: progressFor(continueChapter.post.slug) > 0 ? { resume: '1' } : {},
              }"
            >
              {{ continueLabel }}
              <ArrowRight :size="16" aria-hidden="true" />
            </RouterLink>
            <span>{{ readCount }} / {{ series.chapterCount }} 章已读</span>
          </div>
        </div>
        <div class="series-detail-progress" :style="{ '--series-progress': `${overallProgress}%` }">
          <strong>{{ overallProgress }}%</strong>
          <span>阅读进度</span>
        </div>
      </header>

      <ol class="series-chapter-list">
        <li v-for="chapter in series.chapters" :key="chapter.post.id">
          <RouterLink :to="`/posts/${chapter.post.slug}`" class="series-chapter-row">
            <span class="series-chapter-number">{{ String(chapter.number).padStart(2, '0') }}</span>
            <span class="series-chapter-line" aria-hidden="true"></span>
            <span class="series-chapter-copy">
              <small>
                <span>{{ chapter.post.category?.name || '未分类' }}</span>
                <time :datetime="postDate(chapter.post) || undefined">{{ formatFullDate(postDate(chapter.post)) }}</time>
              </small>
              <strong>{{ chapter.post.title }}</strong>
            </span>
            <span class="series-chapter-reading">
              <ReadingCup :progress="progressFor(chapter.post.slug)" size="compact" />
              <small :class="{ complete: isRead(chapter.post.slug) }">
                <CheckCircle2 v-if="isRead(chapter.post.slug)" :size="13" aria-hidden="true" />
                {{ chapterState(chapter) }}
              </small>
            </span>
            <ArrowRight :size="16" aria-hidden="true" />
          </RouterLink>
        </li>
      </ol>
    </template>
  </section>
</template>
