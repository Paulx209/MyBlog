<script setup lang="ts">
import { computed, onMounted, ref, watch } from 'vue'
import { RouterLink, useRoute, useRouter } from 'vue-router'

import { useReadingState } from '@/composables/useReadingState'
import { api, ApiError, type PostSummaryResponse, type TagResponse } from '@/services/api'
import { formatDate, postDate } from '@/services/format'

const route = useRoute()
const router = useRouter()
const tags = ref<TagResponse[]>([])
const posts = ref<PostSummaryResponse[]>([])
const loadingTags = ref(true)
const loadingPosts = ref(false)
const tagsError = ref('')
const postsError = ref('')
const { statusLabel } = useReadingState()
let postsRequestId = 0

const selectedSlug = computed(() => {
  const value = route.query.slug
  return typeof value === 'string' ? value : ''
})
const selectedTag = computed(() => tags.value.find((item) => item.slug === selectedSlug.value) || null)

async function selectTag(tag: TagResponse) {
  await router.push({ path: '/tags', query: { slug: tag.slug } })
}

async function loadTags() {
  loadingTags.value = true
  tagsError.value = ''
  try {
    tags.value = await api.publicTags()
  } catch (error: unknown) {
    tags.value = []
    tagsError.value = error instanceof ApiError ? error.message : '标签加载失败，请稍后重试。'
  } finally {
    loadingTags.value = false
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
    const result = await api.publicTagPosts(slug)
    if (requestId === postsRequestId) {
      posts.value = result
    }
  } catch (error: unknown) {
    if (requestId === postsRequestId) {
      posts.value = []
      postsError.value = error instanceof ApiError ? error.message : '标签文章加载失败，请稍后重试。'
    }
  } finally {
    if (requestId === postsRequestId) {
      loadingPosts.value = false
    }
  }
}

onMounted(() => {
  void loadTags()
})
watch(selectedSlug, (slug) => {
  void loadPosts(slug)
}, { immediate: true })
</script>

<template>
  <section class="public-page-head">
    <h2>标签</h2>
    <p v-if="loadingTags">正在读取标签…</p>
    <p v-else>目前共计 {{ tags.length }} 个标签</p>
  </section>

  <div v-if="loadingTags" class="public-empty is-loading" role="status">正在加载标签…</div>
  <div v-else-if="tagsError" class="public-empty is-error" role="alert">
    <strong>标签暂时无法加载</strong>
    <span>{{ tagsError }}</span>
    <button class="public-state-action" type="button" @click="loadTags">重新加载</button>
  </div>
  <div v-else-if="tags.length === 0" class="public-empty is-empty">
    <strong>还没有标签</strong>
    <span>给文章添加标签后，这里会形成更灵活的内容索引。</span>
  </div>
  <section v-else class="tag-cloud">
    <button
      v-for="tag in tags"
      :key="tag.id"
      type="button"
      :class="{ active: tag.slug === selectedSlug }"
      :aria-pressed="tag.slug === selectedSlug"
      @click="selectTag(tag)"
    >
      {{ tag.name }} <span>({{ tag.postCount }})</span>
    </button>
  </section>

  <section v-if="selectedSlug && !loadingTags && !tagsError" class="filtered-posts">
    <h3># {{ selectedTag?.name || selectedSlug }}</h3>
    <p v-if="loadingPosts" class="public-empty compact is-loading" role="status">正在加载文章…</p>
    <div v-else-if="postsError" class="public-empty compact is-error" role="alert">
      <strong>标签文章暂时无法加载</strong>
      <span>{{ postsError }}</span>
      <button class="public-state-action compact" type="button" @click="loadPosts()">重新加载</button>
    </div>
    <p v-else-if="posts.length === 0" class="public-empty compact is-empty">这个标签下还没有已发布文章。</p>
    <template v-else>
      <RouterLink v-for="post in posts" :key="post.id" :to="`/posts/${post.slug}`">
        <span>{{ formatDate(postDate(post)) }}</span>
        <strong>{{ post.title }}</strong>
        <small v-if="statusLabel(post.slug)" class="reading-badge compact">{{ statusLabel(post.slug) }}</small>
      </RouterLink>
    </template>
  </section>
</template>
