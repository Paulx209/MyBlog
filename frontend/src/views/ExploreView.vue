<script setup lang="ts">
import { ArrowRight, X } from '@lucide/vue'
import { computed, nextTick, onMounted, ref, watch } from 'vue'
import { RouterLink, useRoute, useRouter } from 'vue-router'

import {
  api,
  ApiError,
  type CategoryResponse,
  type PostSummaryResponse,
} from '@/services/api'
import { formatDate, postDate } from '@/services/format'

const route = useRoute()
const router = useRouter()
const categories = ref<CategoryResponse[]>([])
const posts = ref<PostSummaryResponse[]>([])
const loadingCategories = ref(true)
const loadingPosts = ref(false)
const categoriesError = ref('')
const postsError = ref('')
const resultsRef = ref<HTMLElement | null>(null)
let postsRequestId = 0

const selectedSlug = computed(() => {
  if (route.query.type && route.query.type !== 'category') {
    return ''
  }
  const value = route.query.slug
  return typeof value === 'string' ? value : ''
})
const selectedName = computed(() => (
  categories.value.find((item) => item.slug === selectedSlug.value)?.name || selectedSlug.value
))

async function selectCategory(slug: string) {
  if (selectedSlug.value === slug) {
    await clearFilter()
    return
  }
  await router.push({ name: 'explore', query: { type: 'category', slug } })
  await nextTick()
  resultsRef.value?.scrollIntoView({
    behavior: window.matchMedia('(prefers-reduced-motion: reduce)').matches ? 'auto' : 'smooth',
    block: 'start',
  })
}

async function clearFilter() {
  await router.push({ name: 'explore' })
}

async function loadCategories() {
  loadingCategories.value = true
  categoriesError.value = ''
  try {
    categories.value = await api.publicCategories()
  } catch (error: unknown) {
    categories.value = []
    categoriesError.value = error instanceof ApiError ? error.message : '分类加载失败，请稍后重试。'
  } finally {
    loadingCategories.value = false
  }
}

async function loadPosts(slug = selectedSlug.value) {
  const requestId = ++postsRequestId
  if (!slug) {
    posts.value = []
    postsError.value = ''
    loadingPosts.value = false
    return
  }

  loadingPosts.value = true
  postsError.value = ''
  try {
    const result = await api.publicCategoryPosts(slug)
    if (requestId === postsRequestId) {
      posts.value = result
    }
  } catch (error: unknown) {
    if (requestId === postsRequestId) {
      posts.value = []
      postsError.value = error instanceof ApiError
        ? error.message
        : '分类文章加载失败，请稍后重试。'
    }
  } finally {
    if (requestId === postsRequestId) {
      loadingPosts.value = false
    }
  }
}

onMounted(() => {
  void loadCategories()
})
watch(selectedSlug, (slug) => {
  void loadPosts(slug)
}, { immediate: true })
</script>

<template>
  <div class="explore-page explore-page--simple">
    <header class="explore-simple-head">
      <h2 id="explore-title">探索</h2>
    </header>

    <section class="explore-simple-section" aria-labelledby="explore-categories-title">
      <header class="explore-simple-section-title">
        <h3 id="explore-categories-title">分类</h3>
      </header>

      <div v-if="loadingCategories" class="public-empty compact is-loading" role="status">正在读取分类…</div>
      <div v-else-if="categoriesError" class="public-empty compact is-error" role="alert">
        <strong>分类暂时无法加载</strong>
        <span>{{ categoriesError }}</span>
        <button class="public-state-action compact" type="button" @click="loadCategories">重新加载</button>
      </div>
      <div v-else-if="categories.length === 0" class="public-empty compact is-empty">
        还没有分类。
      </div>
      <div v-else class="explore-simple-categories">
        <button
          v-for="category in categories"
          :key="category.id"
          type="button"
          :class="{ active: selectedSlug === category.slug }"
          :aria-pressed="selectedSlug === category.slug"
          @click="selectCategory(category.slug)"
        >
          <strong>{{ category.name }}</strong>
          <small>{{ category.postCount }} 篇</small>
        </button>
      </div>
    </section>

    <section v-if="selectedSlug" ref="resultsRef" class="explore-simple-results" aria-live="polite">
      <header>
        <h3>{{ selectedName }}</h3>
        <button type="button" aria-label="清除当前筛选" title="清除筛选" @click="clearFilter">
          <X :size="17" aria-hidden="true" />
        </button>
      </header>

      <div v-if="loadingPosts" class="public-empty compact is-loading" role="status">正在加载文章…</div>
      <div v-else-if="postsError" class="public-empty compact is-error" role="alert">
        <strong>筛选结果暂时无法加载</strong>
        <span>{{ postsError }}</span>
        <button class="public-state-action compact" type="button" @click="loadPosts()">重新加载</button>
      </div>
      <div v-else-if="posts.length === 0" class="public-empty compact is-empty">
        这个分类下还没有已发布文章。
      </div>
      <div v-else class="explore-result-list">
        <RouterLink v-for="post in posts" :key="post.id" :to="`/posts/${post.slug}`" class="explore-result-row">
          <time>{{ formatDate(postDate(post)) }}</time>
          <span>
            <strong>{{ post.title }}</strong>
            <small>{{ post.category?.name || '未分类' }}</small>
          </span>
          <ArrowRight :size="15" aria-hidden="true" />
        </RouterLink>
      </div>
    </section>
  </div>
</template>
