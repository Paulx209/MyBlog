<script setup lang="ts">
import { BookOpen, Camera, Code2, Feather, Folder, PenLine, Sprout } from '@lucide/vue'
import { computed, onMounted, ref, watch } from 'vue'
import { RouterLink, useRoute, useRouter } from 'vue-router'

import { useReadingState } from '@/composables/useReadingState'
import { api, ApiError, type CategoryResponse, type PostSummaryResponse } from '@/services/api'
import { formatDate, postDate } from '@/services/format'

const route = useRoute()
const router = useRouter()
const categories = ref<CategoryResponse[]>([])
const posts = ref<PostSummaryResponse[]>([])
const loadingCategories = ref(true)
const loadingPosts = ref(false)
const categoriesError = ref('')
const postsError = ref('')
const { statusLabel } = useReadingState()
let postsRequestId = 0

const icons = [PenLine, Code2, Camera, Sprout, BookOpen, Feather, Folder]
const selectedSlug = computed(() => {
  const value = route.query.slug
  return typeof value === 'string' ? value : ''
})
const selectedCategory = computed(() => categories.value.find((item) => item.slug === selectedSlug.value) || null)

async function selectCategory(category: CategoryResponse) {
  await router.push({ path: '/categories', query: { slug: category.slug } })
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
      postsError.value = error instanceof ApiError ? error.message : '分类文章加载失败，请稍后重试。'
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
  <section class="public-page-head">
    <h2>分类</h2>
    <p v-if="loadingCategories">正在读取分类…</p>
    <p v-else>目前共计 {{ categories.length }} 个分类</p>
  </section>

  <div v-if="loadingCategories" class="public-empty is-loading" role="status">正在加载分类…</div>
  <div v-else-if="categoriesError" class="public-empty is-error" role="alert">
    <strong>分类暂时无法加载</strong>
    <span>{{ categoriesError }}</span>
    <button class="public-state-action" type="button" @click="loadCategories">重新加载</button>
  </div>
  <div v-else-if="categories.length === 0" class="public-empty is-empty">
    <strong>还没有分类</strong>
    <span>创建分类后，文章会在这里形成清晰的主题入口。</span>
  </div>
  <section v-else class="category-grid">
    <button
      v-for="(category, index) in categories"
      :key="category.id"
      type="button"
      class="category-tile"
      :class="{ active: category.slug === selectedSlug }"
      :aria-pressed="category.slug === selectedSlug"
      @click="selectCategory(category)"
    >
      <component :is="icons[index % icons.length]" :size="22" aria-hidden="true" />
      <strong>{{ category.name }}</strong>
      <span>{{ category.postCount }} 篇文章</span>
      <p>{{ category.description || '这个分类还没有描述。' }}</p>
    </button>
  </section>

  <section v-if="selectedSlug && !loadingCategories && !categoriesError" class="filtered-posts">
    <h3>{{ selectedCategory?.name || selectedSlug }}</h3>
    <p v-if="loadingPosts" class="public-empty compact is-loading" role="status">正在加载文章…</p>
    <div v-else-if="postsError" class="public-empty compact is-error" role="alert">
      <strong>分类文章暂时无法加载</strong>
      <span>{{ postsError }}</span>
      <button class="public-state-action compact" type="button" @click="loadPosts()">重新加载</button>
    </div>
    <p v-else-if="posts.length === 0" class="public-empty compact is-empty">这个分类下还没有已发布文章。</p>
    <template v-else>
      <RouterLink v-for="post in posts" :key="post.id" :to="`/posts/${post.slug}`">
        <span>{{ formatDate(postDate(post)) }}</span>
        <strong>{{ post.title }}</strong>
        <small v-if="statusLabel(post.slug)" class="reading-badge compact">{{ statusLabel(post.slug) }}</small>
      </RouterLink>
    </template>
  </section>
</template>
