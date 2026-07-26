<script setup lang="ts">
import { Bookmark, LayoutGrid, Sprout } from '@lucide/vue'
import { computed, onMounted, ref } from 'vue'
import { RouterLink, useRoute, useRouter } from 'vue-router'

import ReadingCup from '@/components/ReadingCup.vue'
import { useReadingState } from '@/composables/useReadingState'
import { api, ApiError, type PostSummaryResponse } from '@/services/api'
import { coverFor, formatDate, postDate } from '@/services/format'

type HomeViewMode = 'cards' | 'timeline'

const route = useRoute()
const router = useRouter()
const posts = ref<PostSummaryResponse[]>([])
const loading = ref(true)
const errorMessage = ref('')
const { isRead, isSaved, progressFor } = useReadingState()

const viewMode = computed<HomeViewMode>(() => route.query.view === 'timeline' ? 'timeline' : 'cards')
const timelineYears = computed(() => {
  const grouped = new Map<number, PostSummaryResponse[]>()

  posts.value.forEach((post) => {
    const value = postDate(post)
    const date = value ? new Date(value) : null
    const year = date && !Number.isNaN(date.getTime()) ? date.getFullYear() : 0
    const yearPosts = grouped.get(year) || []
    yearPosts.push(post)
    grouped.set(year, yearPosts)
  })

  return Array.from(grouped.entries())
    .sort(([left], [right]) => right - left)
    .map(([year, yearPosts]) => ({ year, posts: yearPosts }))
})

function postTrail(post: PostSummaryResponse) {
  const labels = [post.category?.name || '未分类']
  labels.push(...post.tags.slice(0, 2).map((tag) => `#${tag.name}`))
  return labels.join(' · ')
}

async function selectView(mode: HomeViewMode) {
  const query = { ...route.query }
  if (mode === 'timeline') {
    query.view = 'timeline'
  } else {
    delete query.view
  }
  await router.push({ name: 'home', query })
}

async function loadPosts() {
  loading.value = true
  errorMessage.value = ''
  try {
    posts.value = await api.publicPosts()
  } catch (error: unknown) {
    posts.value = []
    errorMessage.value = error instanceof ApiError ? error.message : '文章加载失败，请稍后重试。'
  } finally {
    loading.value = false
  }
}

onMounted(() => {
  void loadPosts()
})
</script>

<template>
  <section class="public-section home-article-hub" aria-labelledby="home-articles-title">
    <header class="home-article-heading">
      <div class="home-article-heading-copy">
        <h2 id="home-articles-title">所有文章</h2>
      </div>

      <div class="home-view-switch" role="group" aria-label="文章浏览方式">
        <button
          type="button"
          :class="{ active: viewMode === 'cards' }"
          :aria-pressed="viewMode === 'cards'"
          aria-label="卡片浏览"
          title="卡片浏览"
          @click="selectView('cards')"
        >
          <LayoutGrid :size="15" aria-hidden="true" />
        </button>
        <button
          type="button"
          :class="{ active: viewMode === 'timeline' }"
          :aria-pressed="viewMode === 'timeline'"
          aria-label="时间线浏览"
          title="时间线浏览"
          @click="selectView('timeline')"
        >
          <Sprout :size="15" aria-hidden="true" />
        </button>
      </div>
    </header>

    <div v-if="loading" class="public-empty is-loading" role="status">正在整理文章…</div>
    <div v-else-if="errorMessage" class="public-empty is-error" role="alert">
      <strong>文章暂时无法加载</strong>
      <span>{{ errorMessage }}</span>
      <button class="public-state-action" type="button" @click="loadPosts">重新加载</button>
    </div>
    <div v-else-if="posts.length === 0" class="public-empty is-empty">
      <strong>新内容正在路上</strong>
      <span>暂时还没有已发布文章。</span>
    </div>

    <Transition v-else name="home-view" mode="out-in">
      <div v-if="viewMode === 'cards'" key="cards" class="post-list home-card-list">
        <RouterLink
          v-for="post in posts"
          :key="post.id"
          class="post-list-item"
          :class="{ 'is-read': isRead(post.slug) }"
          :to="`/posts/${post.slug}`"
        >
          <span class="home-card-cover">
            <img :src="coverFor(post)" alt="" width="168" height="108" loading="lazy" decoding="async" />
          </span>
          <div class="home-card-copy">
            <h3>{{ post.title }}</h3>
            <span class="home-card-meta">
              <time :datetime="postDate(post) || undefined">{{ formatDate(postDate(post)) }}</time>
              <span>{{ postTrail(post) }}</span>
            </span>
          </div>
          <span class="home-card-reading-visual">
            <ReadingCup :progress="progressFor(post.slug)" size="compact" />
            <span v-if="isSaved(post.slug)" class="home-reading-saved-mark" aria-label="已加入稍后读" title="已加入稍后读">
              <Bookmark :size="12" aria-hidden="true" />
            </span>
          </span>
        </RouterLink>
      </div>

      <section v-else key="timeline" class="home-vine-timeline" aria-label="文章时间线">
        <svg class="home-vine-stem" viewBox="0 0 44 100" preserveAspectRatio="none" aria-hidden="true">
          <path d="M23 0 C7 14 38 27 21 43 C5 58 39 73 22 100" vector-effect="non-scaling-stroke" />
          <path class="home-vine-stem-highlight" d="M27 0 C11 14 42 27 25 43 C9 58 43 73 26 100" vector-effect="non-scaling-stroke" />
        </svg>

        <div v-for="year in timelineYears" :key="year.year" class="home-vine-year">
          <header class="home-vine-year-heading">
            <span class="home-vine-year-node" aria-hidden="true"><Sprout :size="15" /></span>
            <h3>{{ year.year || '未注明' }}</h3>
            <small>{{ year.posts.length }} 篇</small>
          </header>

          <div class="home-vine-entries">
            <RouterLink
              v-for="post in year.posts"
              :key="post.id"
              class="home-vine-entry"
              :to="`/posts/${post.slug}`"
            >
              <span class="home-vine-leaf" aria-hidden="true"></span>
              <time>{{ formatDate(postDate(post)) }}</time>
              <span class="home-vine-entry-copy">
                <strong>{{ post.title }}</strong>
                <small>{{ postTrail(post) }}</small>
              </span>
              <span class="home-card-reading-visual">
                <ReadingCup :progress="progressFor(post.slug)" size="compact" />
                <span v-if="isSaved(post.slug)" class="home-reading-saved-mark" aria-label="已加入稍后读" title="已加入稍后读">
                  <Bookmark :size="12" aria-hidden="true" />
                </span>
              </span>
            </RouterLink>
          </div>
        </div>
      </section>
    </Transition>
  </section>
</template>
